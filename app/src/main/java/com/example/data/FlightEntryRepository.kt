package com.example.data

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.example.model.BatchEntryUpdate
import com.example.model.BatchFieldUpdate
import com.example.model.EntryConstraints
import com.example.model.EntryDraft
import com.example.model.FlightEntry
import com.example.model.MoodTag
import com.example.widget.FlightWidgetUpdater
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

class FlightEntryRepository(context: Context) {
    private val appContext = context.applicationContext
    private val database = FlightDatabase.getInstance(appContext)
    private val dao = database.flightEntryDao()

    fun observeEntries(): Flow<List<FlightEntry>> = dao.observeAll()
        .map { entities -> decryptSnapshot(entities) }
        .flowOn(Dispatchers.IO)

    suspend fun getAllOnce(): List<FlightEntry> = withContext(Dispatchers.IO) {
        decryptSnapshot(dao.getAllOnce())
    }

    private fun decryptSnapshot(entities: List<FlightEntryEntity>): List<FlightEntry> {
        if (entities.isEmpty()) {
            decryptCache.clear()
            return emptyList()
        }
        val activeIds = HashSet<String>(entities.size * 2)
        val result = ArrayList<FlightEntry>(entities.size)
        var legacyToUpgrade: ArrayList<Pair<FlightEntryEntity, FlightEntry>>? = null
        for (entity in entities) {
            activeIds.add(entity.id)
            val cached = decryptCache[entity.id]
            val entry = if (cached != null && cached.payload == entity.encryptedPayload) {
                cached.entry
            } else {
                decryptEntity(entity)?.also {
                    decryptCache[entity.id] = CachedEntry(entity.encryptedPayload, it)
                }
            }
            if (entry != null) {
                result.add(entry)
                if (CryptoManager.needsUpgrade(entity.encryptedPayload)) {
                    val list = legacyToUpgrade ?: ArrayList<Pair<FlightEntryEntity, FlightEntry>>().also {
                        legacyToUpgrade = it
                    }
                    list.add(entity to entry)
                }
            }
        }
        val pendingUpgrade = legacyToUpgrade
        if (pendingUpgrade != null && migrationRunning.compareAndSet(false, true)) {
            migrationScope.launch {
                try {
                    upgradeLegacyEntities(pendingUpgrade)
                } finally {
                    migrationRunning.set(false)
                }
            }
        }
        if (decryptCache.size > activeIds.size) {
            decryptCache.keys.retainAll(activeIds)
        }
        result.sortByDescending { it.occurredAtMillis }
        return result
    }

    private suspend fun upgradeLegacyEntities(items: List<Pair<FlightEntryEntity, FlightEntry>>) {
        try {
            CryptoKeyVault.rotationMutex.withLock {
                // Re-encrypt outside the SQLite transaction so writes never stall concurrent taps.
                val prepared = ArrayList<Triple<String, FlightEntryEntity, FlightEntry>>(items.size)
                for ((oldEntity, entry) in items) {
                    if (!CryptoManager.needsUpgrade(oldEntity.encryptedPayload)) continue
                    val upgraded = runCatching { encryptEntry(entry) }.getOrNull() ?: continue
                    prepared.add(Triple(oldEntity.encryptedPayload, upgraded, entry))
                }
                if (prepared.isEmpty()) return@withLock
                for (chunk in prepared.chunked(SQLITE_BIND_CHUNK)) {
                    val ids = chunk.map { it.second.id }
                    val applied = ArrayList<Pair<FlightEntryEntity, FlightEntry>>(chunk.size)
                    database.withTransaction {
                        val liveById = dao.getByIdsOnce(ids).associateBy { it.id }
                        val toWrite = ArrayList<FlightEntryEntity>(chunk.size)
                        for ((oldPayload, upgraded, entry) in chunk) {
                            val live = liveById[upgraded.id]
                            if (live != null && live.encryptedPayload == oldPayload) {
                                toWrite.add(upgraded)
                                applied.add(upgraded to entry)
                            }
                        }
                        if (toWrite.isNotEmpty()) {
                            dao.upsertAll(toWrite)
                        }
                    }
                    for ((upgraded, entry) in applied) {
                        decryptCache[entry.id] = CachedEntry(upgraded.encryptedPayload, entry)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Deferred encryption upgrade to v3 failed", e)
        }
    }

    /**
     * Atomically derives a brand-new Layer 1 key from the user's 6-digit [newPin],
     * decrypts every local record, preference blob, and widget snapshot using the old key,
     * re-encrypts everything under the new key (keeping Layer 2 double encryption intact),
     * commits the new key, and zero-wipes the retired old key.
     */
    suspend fun rotateAllDataToNewPin(
        newPin: String,
        prefsRepo: PreferencesRepository
    ): Result<Int> = withContext(Dispatchers.IO) {
        if (newPin.length != EntryConstraints.PIN_LENGTH || !newPin.all { it.isDigit() }) {
            return@withContext Result.failure(IllegalArgumentException("PIN must be 6 digits"))
        }
        CryptoKeyVault.rotationMutex.withLock {
            var rotation: PendingPinRotation? = null
            var committed = false
            try {
                // Step 1: Stretch the new 6-digit PIN into a fresh 256-bit Layer 1 key off main thread.
                val pending = CryptoKeyVault.beginPinRotation(appContext, newPin)
                rotation = pending
                val oldKeySnapshotCopy = pending.oldKeySnapshot?.copyOf()

                // Step 2: Decrypt all Room rows with old key (or legacy v1/v2) and re-encrypt with new key.
                val allEntities = dao.getAllOnce()
                val rotatedEntities = ArrayList<FlightEntryEntity>(allEntities.size)
                val cachePairs = ArrayList<Pair<FlightEntryEntity, FlightEntry>>(allEntities.size)
                for (entity in allEntities) {
                    val decrypted = decryptEntity(entity, pending.oldKeySnapshot)
                    if (decrypted == null) {
                        if (!CryptoManager.needsUpgrade(entity.encryptedPayload)) {
                            throw IllegalStateException("Failed to decrypt existing v3 record during key rotation")
                        }
                        Log.w(TAG, "Skipping unreadable legacy record during PIN rotation: ${entity.id}")
                        continue
                    }
                    val reencrypted = encryptEntry(decrypted, pending.newKey)
                    rotatedEntities.add(reencrypted)
                    cachePairs.add(reencrypted to decrypted)
                }

                // Step 3: Atomically swap all Room rows inside a single SQLite transaction.
                if (rotatedEntities.isNotEmpty()) {
                    database.withTransaction {
                        for (chunk in rotatedEntities.chunked(SQLITE_BIND_CHUNK)) {
                            dao.upsertAll(chunk)
                        }
                    }
                }

                // Step 4: Re-encrypt DataStore preferences blob under the new key.
                prefsRepo.reencryptPrefsForRotation(pending.oldKeySnapshot, pending.newKey)

                // Step 5: Promote the new Layer 1 key & wipe the retired old key in CryptoKeyVault.
                // Capture newKey copy solely to finish the race-free widget snapshot migration right after.
                val newKeyCopy = pending.newKey.copyOf()
                try {
                    CryptoKeyVault.commitPinRotation(appContext, pending)
                    committed = true

                    // Step 6: Re-encrypt widget snapshot (handles any snapshot written just before commit).
                    runCatching {
                        FlightWidgetUpdater.reencryptSnapshotForRotation(appContext, oldKeySnapshotCopy, newKeyCopy)
                    }
                } finally {
                    newKeyCopy.fill(0)
                    oldKeySnapshotCopy?.fill(0)
                }

                // Step 7: Update in-memory decrypt cache to match the new ciphertexts.
                for ((entity, entry) in cachePairs) {
                    decryptCache[entry.id] = CachedEntry(entity.encryptedPayload, entry)
                }

                // Step 8: Persist lock-gate verifier hash with its own independent salt.
                prefsRepo.setPinMetadata(newPin)

                Result.success(rotatedEntities.size)
            } catch (e: CancellationException) {
                if (!committed) rotation?.let { CryptoKeyVault.abortPinRotation(it) }
                throw e
            } catch (e: Exception) {
                if (!committed) rotation?.let { CryptoKeyVault.abortPinRotation(it) }
                Log.e(TAG, "Atomic PIN key rotation failed", e)
                Result.failure(e)
            }
        }
    }

    suspend fun quickAdd(refreshWidgets: Boolean = true): Result<String> = withContext(Dispatchers.IO) {
        try {
            val now = System.currentTimeMillis()
            val entry = FlightEntry(
                id = UUID.randomUUID().toString(),
                occurredAtMillis = now,
                createdAtMillis = now,
                updatedAtMillis = now
            )
            val entity = CryptoKeyVault.rotationMutex.withLock {
                encryptEntry(entry).also { dao.upsert(it) }
            }
            decryptCache[entry.id] = CachedEntry(entity.encryptedPayload, entry)
            if (refreshWidgets) {
                FlightWidgetUpdater.refreshAll(appContext)
            }
            Result.success(entry.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to quickAdd entry", e)
            Result.failure(e)
        }
    }

    suspend fun addDetailed(draft: EntryDraft, refreshWidgets: Boolean = true): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                validateDraft(draft)
                val now = System.currentTimeMillis()
                val occurred = if (draft.useServerTimestamp || draft.occurredAtMillis > now) {
                    now
                } else {
                    draft.occurredAtMillis
                }
                val entry = FlightEntry(
                    id = UUID.randomUUID().toString(),
                    occurredAtMillis = occurred,
                    createdAtMillis = now,
                    updatedAtMillis = now,
                    durationMinutes = draft.durationMinutes,
                    durationMillis = draft.durationMillis,
                    mood = MoodTag.toRaw(draft.moods),
                    intensity = draft.intensity,
                    note = draft.note?.trim()?.takeIf { it.isNotEmpty() },
                    isFavorite = draft.isFavorite
                )
                val entity = CryptoKeyVault.rotationMutex.withLock {
                    encryptEntry(entry).also { dao.upsert(it) }
                }
                decryptCache[entry.id] = CachedEntry(entity.encryptedPayload, entry)
                if (refreshWidgets) {
                    FlightWidgetUpdater.refreshAll(appContext)
                }
                Result.success(entry.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to addDetailed entry", e)
                Result.failure(e)
            }
        }

    suspend fun updateEntry(
        entryId: String,
        draft: EntryDraft,
        occurredAtChanged: Boolean,
        refreshWidgets: Boolean = true
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            require(entryId.isNotBlank()) { "Entry ID must not be blank" }
            validateDraft(draft)
            val existing = loadDecryptedById(entryId)
                ?: throw IllegalStateException("Entry not found or unreadable")
            val now = System.currentTimeMillis()
            val updatedOccurred = if (occurredAtChanged) {
                draft.occurredAtMillis.coerceAtMost(now)
            } else {
                existing.occurredAtMillis
            }
            val updated = existing.copy(
                occurredAtMillis = updatedOccurred,
                updatedAtMillis = now,
                durationMinutes = draft.durationMinutes,
                durationMillis = draft.durationMillis,
                mood = MoodTag.toRaw(draft.moods),
                intensity = draft.intensity,
                note = draft.note?.trim()?.takeIf { it.isNotEmpty() },
                isFavorite = draft.isFavorite
            )
            val entity = CryptoKeyVault.rotationMutex.withLock {
                encryptEntry(updated).also { dao.upsert(it) }
            }
            decryptCache[updated.id] = CachedEntry(entity.encryptedPayload, updated)
            if (refreshWidgets && occurredAtChanged) {
                FlightWidgetUpdater.refreshAll(appContext)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update entry", e)
            Result.failure(e)
        }
    }

    /** Toggles favorite flag on a single entry without touching widget counts. */
    suspend fun toggleFavorite(entryId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            require(entryId.isNotBlank()) { "Entry ID must not be blank" }
            val existing = loadDecryptedById(entryId)
                ?: throw IllegalStateException("Entry not found or unreadable")
            val nextFav = !existing.isFavorite
            val updated = existing.copy(
                isFavorite = nextFav,
                updatedAtMillis = System.currentTimeMillis()
            )
            val entity = CryptoKeyVault.rotationMutex.withLock {
                encryptEntry(updated).also { dao.upsert(it) }
            }
            decryptCache[updated.id] = CachedEntry(entity.encryptedPayload, updated)
            Result.success(nextFav)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to toggle favorite", e)
            Result.failure(e)
        }
    }

    /** Atomically applies selected field updates across multiple entries. */
    suspend fun batchUpdate(ids: Collection<String>, update: BatchEntryUpdate): Result<Int> =
        withContext(Dispatchers.IO) {
            try {
                if (ids.isEmpty() || !update.hasAnyChange) return@withContext Result.success(0)
                if (update.intensity is BatchFieldUpdate.Set) {
                    update.intensity.value?.let {
                        require(it in EntryConstraints.MIN_INTENSITY..EntryConstraints.MAX_INTENSITY) {
                            "Intensity out of bounds"
                        }
                    }
                }
                val normalizedNote = if (update.note is BatchFieldUpdate.Set) {
                    val trimmed = update.note.value?.trim().orEmpty()
                    require(trimmed.length <= EntryConstraints.MAX_NOTE_LENGTH) {
                        "Note exceeds maximum length"
                    }
                    trimmed.takeIf { it.isNotEmpty() }
                } else null

                val now = System.currentTimeMillis()
                val uniqueIds = ids.filter { it.isNotBlank() }.distinct()
                val updatedPairList = CryptoKeyVault.rotationMutex.withLock {
                    val toSave = ArrayList<FlightEntryEntity>(uniqueIds.size)
                    val pairs = ArrayList<Pair<FlightEntryEntity, FlightEntry>>(uniqueIds.size)
                    for (chunk in uniqueIds.chunked(SQLITE_BIND_CHUNK)) {
                        val rows = dao.getByIdsOnce(chunk)
                        for (row in rows) {
                            val cached = decryptCache[row.id]
                            val existing = if (cached != null && cached.payload == row.encryptedPayload) {
                                cached.entry
                            } else {
                                decryptEntity(row)
                            } ?: continue
                            val updated = existing.copy(
                                updatedAtMillis = now,
                                mood = when (val m = update.mood) {
                                    BatchFieldUpdate.Unchanged -> existing.mood
                                    is BatchFieldUpdate.Set -> MoodTag.toRaw(m.value)
                                },
                                intensity = when (val i = update.intensity) {
                                    BatchFieldUpdate.Unchanged -> existing.intensity
                                    is BatchFieldUpdate.Set -> i.value
                                },
                                isFavorite = when (val f = update.isFavorite) {
                                    BatchFieldUpdate.Unchanged -> existing.isFavorite
                                    is BatchFieldUpdate.Set -> f.value
                                },
                                note = when (update.note) {
                                    BatchFieldUpdate.Unchanged -> existing.note
                                    is BatchFieldUpdate.Set -> normalizedNote
                                }
                            )
                            val entity = encryptEntry(updated)
                            toSave.add(entity)
                            pairs.add(entity to updated)
                        }
                    }
                    if (toSave.isNotEmpty()) {
                        database.withTransaction {
                            for (chunk in toSave.chunked(SQLITE_BIND_CHUNK)) {
                                dao.upsertAll(chunk)
                            }
                        }
                    }
                    pairs
                }
                for ((entity, entry) in updatedPairList) {
                    decryptCache[entry.id] = CachedEntry(entity.encryptedPayload, entry)
                }
                Result.success(updatedPairList.size)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to batchUpdate entries", e)
                Result.failure(e)
            }
        }

    /** Restores a previously deleted entry verbatim (used for swipe-delete undo). */
    suspend fun restoreEntry(entry: FlightEntry, refreshWidgets: Boolean = true): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                require(entry.id.isNotBlank()) { "Entry ID must not be blank" }
                val entity = CryptoKeyVault.rotationMutex.withLock {
                    encryptEntry(entry).also { dao.upsert(it) }
                }
                decryptCache[entry.id] = CachedEntry(entity.encryptedPayload, entry)
                if (refreshWidgets) {
                    FlightWidgetUpdater.refreshAll(appContext)
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to restore entry", e)
                Result.failure(e)
            }
        }

    suspend fun deleteEntry(entryId: String, refreshWidgets: Boolean = true): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                require(entryId.isNotBlank()) { "Entry ID must not be blank" }
                dao.deleteById(entryId)
                decryptCache.remove(entryId)
                if (refreshWidgets) {
                    FlightWidgetUpdater.refreshAll(appContext)
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to delete entry", e)
                Result.failure(e)
            }
        }

    suspend fun deleteEntries(ids: Collection<String>, refreshWidgets: Boolean = true): Result<Int> =
        withContext(Dispatchers.IO) {
            try {
                val uniqueIds = ids.filter { it.isNotBlank() }.distinct()
                if (uniqueIds.isEmpty()) return@withContext Result.success(0)
                database.withTransaction {
                    for (chunk in uniqueIds.chunked(SQLITE_BIND_CHUNK)) {
                        dao.deleteByIds(chunk)
                    }
                }
                for (id in uniqueIds) {
                    decryptCache.remove(id)
                }
                if (refreshWidgets) {
                    FlightWidgetUpdater.refreshAll(appContext)
                }
                Result.success(uniqueIds.size)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to deleteEntries", e)
                Result.failure(e)
            }
        }

    suspend fun deleteAll(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            dao.deleteAll()
            decryptCache.clear()
            FlightWidgetUpdater.refreshAll(appContext)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to clear all entries", e)
            Result.failure(e)
        }
    }

    private suspend fun loadDecryptedById(entryId: String): FlightEntry? {
        val existingEntity = dao.getByIdOnce(entryId) ?: return null
        val cached = decryptCache[entryId]
        if (cached != null && cached.payload == existingEntity.encryptedPayload) {
            return cached.entry
        }
        return decryptEntity(existingEntity)?.also {
            decryptCache[entryId] = CachedEntry(existingEntity.encryptedPayload, it)
        }
    }

    private fun encryptEntry(entry: FlightEntry, explicitLayer1Key: ByteArray? = null): FlightEntryEntity {
        val json = JSONObject().apply {
            put("occurredAtMillis", entry.occurredAtMillis)
            put("createdAtMillis", entry.createdAtMillis)
            put("updatedAtMillis", entry.updatedAtMillis)
            entry.durationMinutes?.let { put("durationMinutes", it) }
            entry.durationMillis?.let { put("durationMillis", it) }
            entry.mood?.let { put("mood", it) }
            entry.intensity?.let { put("intensity", it) }
            entry.note?.let { put("note", it) }
            if (entry.isFavorite) put("isFavorite", true)
        }
        val encrypted = if (explicitLayer1Key != null) {
            CryptoManager.encryptWithKey(appContext, explicitLayer1Key, json.toString(), aadContext = entry.id)
        } else {
            CryptoManager.encrypt(appContext, json.toString(), aadContext = entry.id)
        }
        return FlightEntryEntity(id = entry.id, encryptedPayload = encrypted, schemaVersion = 1)
    }

    private fun decryptEntity(entity: FlightEntryEntity, explicitLayer1Key: ByteArray? = null): FlightEntry? {
        val plain = if (explicitLayer1Key != null) {
            CryptoManager.decryptWithKey(appContext, explicitLayer1Key, entity.encryptedPayload, aadContext = entity.id)
        } else {
            CryptoManager.decrypt(appContext, entity.encryptedPayload, aadContext = entity.id)
        } ?: return null
        return try {
            val json = JSONObject(plain)
            val occurred = json.getLong("occurredAtMillis")
            val created = json.optLong("createdAtMillis", occurred)
            val updated = json.optLong("updatedAtMillis", created)
            FlightEntry(
                id = entity.id,
                occurredAtMillis = occurred,
                createdAtMillis = created,
                updatedAtMillis = updated,
                durationMinutes = if (json.has("durationMinutes") && !json.isNull("durationMinutes")) {
                    json.getInt("durationMinutes")
                } else null,
                durationMillis = if (json.has("durationMillis") && !json.isNull("durationMillis")) {
                    json.getLong("durationMillis")
                } else null,
                mood = if (json.has("mood") && !json.isNull("mood")) {
                    json.getString("mood")
                } else null,
                intensity = if (json.has("intensity") && !json.isNull("intensity")) {
                    json.getInt("intensity")
                } else null,
                note = if (json.has("note") && !json.isNull("note")) {
                    json.getString("note")
                } else null,
                isFavorite = json.optBoolean("isFavorite", false)
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun validateDraft(draft: EntryDraft) {
        val now = System.currentTimeMillis()
        if (!draft.useServerTimestamp && draft.occurredAtMillis > now + 60_000L) {
            throw IllegalArgumentException("Occurred timestamp cannot be in the future")
        }
        draft.durationMinutes?.let {
            require(it in EntryConstraints.MIN_DURATION_MINUTES..EntryConstraints.MAX_DURATION_MINUTES) {
                "Duration out of bounds"
            }
        }
        draft.durationMillis?.let {
            val maxMs = EntryConstraints.MAX_DURATION_MINUTES.toLong() * 60_000L
            require(it in 0L..maxMs) {
                "Duration millis out of bounds"
            }
        }
        draft.intensity?.let {
            require(it in EntryConstraints.MIN_INTENSITY..EntryConstraints.MAX_INTENSITY) {
                "Intensity out of bounds"
            }
        }
        val trimmed = draft.note?.trim().orEmpty()
        require(trimmed.length <= EntryConstraints.MAX_NOTE_LENGTH) {
            "Note exceeds maximum length"
        }
    }

    private data class CachedEntry(val payload: String, val entry: FlightEntry)

    companion object {
        private const val TAG = "FlightEntryRepository"
        private const val SQLITE_BIND_CHUNK = 500
        private val decryptCache = ConcurrentHashMap<String, CachedEntry>()
        private val migrationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val migrationRunning = AtomicBoolean(false)
    }
}
