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
import com.example.util.AppDispatchers
import com.example.widget.FlightWidgetUpdater
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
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
        .flowOn(AppDispatchers.io)
        .map { entities -> decryptSnapshot(entities) }
        .flowOn(AppDispatchers.cpu)

    suspend fun getAllOnce(): List<FlightEntry> {
        val entities = withContext(AppDispatchers.io) { dao.getAllOnce() }
        return decryptSnapshot(entities)
    }

    private suspend fun decryptSnapshot(entities: List<FlightEntryEntity>): List<FlightEntry> =
        withContext(AppDispatchers.cpu) {
            if (entities.isEmpty()) {
                decryptCache.clear()
                return@withContext emptyList()
            }
            val activeIds = HashSet<String>(entities.size * 2)
            val result = ArrayList<FlightEntry>(entities.size)
            var cacheMisses: ArrayList<FlightEntryEntity>? = null
            var legacyToUpgrade: ArrayList<Pair<FlightEntryEntity, FlightEntry>>? = null

            for (entity in entities) {
                activeIds.add(entity.id)
                val cached = decryptCache[entity.id]
                if (cached != null && cached.payload == entity.encryptedPayload) {
                    val entry = cached.entry
                    result.add(entry)
                    if (CryptoManager.needsUpgrade(entity.encryptedPayload)) {
                        val list = legacyToUpgrade ?: ArrayList<Pair<FlightEntryEntity, FlightEntry>>().also {
                            legacyToUpgrade = it
                        }
                        list.add(entity to entry)
                    }
                } else {
                    val misses = cacheMisses ?: ArrayList<FlightEntryEntity>().also { cacheMisses = it }
                    misses.add(entity)
                }
            }

            val misses = cacheMisses
            if (misses != null && misses.isNotEmpty()) {
                // Pre-warm L1/L2 master keys once so parallel workers never block on key vault locks.
                runCatching {
                    CryptoKeyVault.getOrCreateLayer2Key(appContext)
                    CryptoKeyVault.getOrCreateLayer1Key(appContext)
                }
                val decryptedMisses = AppDispatchers.parallelMapChunked(
                    items = misses,
                    parallelThreshold = PARALLEL_CRYPTO_THRESHOLD,
                    dispatcher = AppDispatchers.cpu
                ) { entity ->
                    entity to decryptEntity(entity)
                }
                for ((entity, entry) in decryptedMisses) {
                    if (entry != null) {
                        decryptCache[entity.id] = CachedEntry(entity.encryptedPayload, entry)
                        result.add(entry)
                        if (CryptoManager.needsUpgrade(entity.encryptedPayload)) {
                            val list = legacyToUpgrade ?: ArrayList<Pair<FlightEntryEntity, FlightEntry>>().also {
                                legacyToUpgrade = it
                            }
                            list.add(entity to entry)
                        }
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
            var isSortedDesc = true
            for (i in 1 until result.size) {
                if (result[i].occurredAtMillis > result[i - 1].occurredAtMillis) {
                    isSortedDesc = false
                    break
                }
            }
            if (!isSortedDesc) {
                result.sortByDescending { it.occurredAtMillis }
            }
            result
        }

    private suspend fun upgradeLegacyEntities(items: List<Pair<FlightEntryEntity, FlightEntry>>) {
        try {
            CryptoKeyVault.rotationMutex.withLock {
                // Pre-warm L1/L2 keys before fanning out encryption across CPU cores.
                CryptoKeyVault.getOrCreateLayer2Key(appContext)
                CryptoKeyVault.getOrCreateLayer1Key(appContext)
                val candidates = items.filter { CryptoManager.needsUpgrade(it.first.encryptedPayload) }
                if (candidates.isEmpty()) return@withLock

                // Re-encrypt in parallel off SQLite transaction locks so writes never stall concurrent taps.
                val prepared = AppDispatchers.parallelMapChunked(
                    items = candidates,
                    parallelThreshold = PARALLEL_CRYPTO_THRESHOLD,
                    dispatcher = AppDispatchers.cpu
                ) { (oldEntity, entry) ->
                    val upgraded = runCatching { encryptEntry(entry) }.getOrNull() ?: return@parallelMapChunked null
                    Triple(oldEntity.encryptedPayload, upgraded, entry)
                }.filterNotNull()

                if (prepared.isEmpty()) return@withLock
                withContext(AppDispatchers.io) {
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
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Deferred encryption upgrade to v3 failed", e)
        }
    }

    /**
     * Atomically derives a brand-new Layer 1 key from the user's 6-digit [newPin],
     * decrypts every local record, preference blob, and widget snapshot using the old key
     * across all available CPU cores, re-encrypts everything under the new key (keeping Layer 2
     * double encryption intact), commits the new key, and zero-wipes the retired old key.
     */
    suspend fun rotateAllDataToNewPin(
        newPin: String,
        prefsRepo: PreferencesRepository
    ): Result<Int> = withContext(AppDispatchers.io) {
        if (newPin.length != EntryConstraints.PIN_LENGTH || !newPin.all { it.isDigit() }) {
            return@withContext Result.failure(IllegalArgumentException("PIN must be 6 digits"))
        }
        CryptoKeyVault.rotationMutex.withLock {
            var rotation: PendingPinRotation? = null
            var committed = false
            try {
                // Step 1: Stretch the new 6-digit PIN into a fresh 256-bit Layer 1 key on CPU workers.
                val pending = withContext(AppDispatchers.cpu) {
                    CryptoKeyVault.beginPinRotation(appContext, newPin)
                }
                rotation = pending
                val oldKeySnapshotCopy = pending.oldKeySnapshot?.copyOf()

                // Step 2: Fetch Room rows on IO, then decrypt & re-encrypt in parallel across CPU cores.
                val allEntities = dao.getAllOnce()
                CryptoKeyVault.getOrCreateLayer2Key(appContext)
                val rotationItems = AppDispatchers.parallelMapChunked(
                    items = allEntities,
                    parallelThreshold = 4,
                    dispatcher = AppDispatchers.cpu
                ) { entity ->
                    val decrypted = decryptEntity(entity, pending.oldKeySnapshot)
                    if (decrypted == null) {
                        if (!CryptoManager.needsUpgrade(entity.encryptedPayload)) {
                            throw IllegalStateException("Failed to decrypt existing v3 record during key rotation")
                        }
                        Log.w(TAG, "Skipping unreadable legacy record during PIN rotation: ${entity.id}")
                        null
                    } else {
                        val reencrypted = encryptEntry(decrypted, pending.newKey)
                        reencrypted to decrypted
                    }
                }.filterNotNull()

                val rotatedEntities = ArrayList<FlightEntryEntity>(rotationItems.size)
                val cachePairs = ArrayList<Pair<FlightEntryEntity, FlightEntry>>(rotationItems.size)
                for (pair in rotationItems) {
                    rotatedEntities.add(pair.first)
                    cachePairs.add(pair)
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

    suspend fun quickAdd(refreshWidgets: Boolean = true): Result<String> = withContext(AppDispatchers.io) {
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
        withContext(AppDispatchers.io) {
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
    ): Result<Unit> = withContext(AppDispatchers.io) {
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
    suspend fun toggleFavorite(entryId: String): Result<Boolean> = withContext(AppDispatchers.io) {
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

    /** Updates whether an entry is hidden from the home screen's Recent Records list without affecting History or widgets. */
    suspend fun setHiddenFromRecent(entryId: String, hidden: Boolean): Result<Boolean> =
        withContext(AppDispatchers.io) {
            try {
                require(entryId.isNotBlank()) { "Entry ID must not be blank" }
                val existing = loadDecryptedById(entryId)
                    ?: throw IllegalStateException("Entry not found or unreadable")
                if (existing.hiddenFromRecent == hidden) {
                    return@withContext Result.success(hidden)
                }
                val updated = existing.copy(
                    hiddenFromRecent = hidden,
                    updatedAtMillis = System.currentTimeMillis()
                )
                val entity = CryptoKeyVault.rotationMutex.withLock {
                    encryptEntry(updated).also { dao.upsert(it) }
                }
                decryptCache[updated.id] = CachedEntry(entity.encryptedPayload, updated)
                Result.success(hidden)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update hiddenFromRecent", e)
                Result.failure(e)
            }
        }

    /** Restores all entries currently hidden from Recent Records back to visible in parallel. */
    suspend fun unhideAllFromRecent(): Result<Int> = withContext(AppDispatchers.io) {
        try {
            val now = System.currentTimeMillis()
            val updatedPairs = CryptoKeyVault.rotationMutex.withLock {
                CryptoKeyVault.getOrCreateLayer2Key(appContext)
                CryptoKeyVault.getOrCreateLayer1Key(appContext)
                val allEntities = dao.getAllOnce()
                val pairs = AppDispatchers.parallelMapChunked(
                    items = allEntities,
                    parallelThreshold = PARALLEL_CRYPTO_THRESHOLD,
                    dispatcher = AppDispatchers.cpu
                ) { row ->
                    val cached = decryptCache[row.id]
                    val existing = if (cached != null && cached.payload == row.encryptedPayload) {
                        cached.entry
                    } else {
                        decryptEntity(row)
                    } ?: return@parallelMapChunked null
                    if (!existing.hiddenFromRecent) return@parallelMapChunked null
                    val updated = existing.copy(
                        hiddenFromRecent = false,
                        updatedAtMillis = now
                    )
                    encryptEntry(updated) to updated
                }.filterNotNull()

                if (pairs.isNotEmpty()) {
                    val toSave = pairs.map { it.first }
                    database.withTransaction {
                        for (chunk in toSave.chunked(SQLITE_BIND_CHUNK)) {
                            dao.upsertAll(chunk)
                        }
                    }
                }
                pairs
            }
            for ((entity, entry) in updatedPairs) {
                decryptCache[entry.id] = CachedEntry(entity.encryptedPayload, entry)
            }
            Result.success(updatedPairs.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to unhide all recent entries", e)
            Result.failure(e)
        }
    }

    /** Restores specific selected entries hidden from Recent Records back to visible in parallel. */
    suspend fun unhideFromRecent(entryIds: Collection<String>): Result<Int> = withContext(AppDispatchers.io) {
        try {
            val uniqueIds = entryIds.filter { it.isNotBlank() }.distinct()
            if (uniqueIds.isEmpty()) return@withContext Result.success(0)
            val now = System.currentTimeMillis()
            val updatedPairs = CryptoKeyVault.rotationMutex.withLock {
                CryptoKeyVault.getOrCreateLayer2Key(appContext)
                CryptoKeyVault.getOrCreateLayer1Key(appContext)
                val fetchedRows = ArrayList<FlightEntryEntity>(uniqueIds.size)
                for (chunk in uniqueIds.chunked(SQLITE_BIND_CHUNK)) {
                    fetchedRows.addAll(dao.getByIdsOnce(chunk))
                }
                val pairs = AppDispatchers.parallelMapChunked(
                    items = fetchedRows,
                    parallelThreshold = 4,
                    dispatcher = AppDispatchers.cpu
                ) { row ->
                    val cached = decryptCache[row.id]
                    val existing = if (cached != null && cached.payload == row.encryptedPayload) {
                        cached.entry
                    } else {
                        decryptEntity(row)
                    } ?: return@parallelMapChunked null
                    if (!existing.hiddenFromRecent) return@parallelMapChunked null
                    val updated = existing.copy(
                        hiddenFromRecent = false,
                        updatedAtMillis = now
                    )
                    encryptEntry(updated) to updated
                }.filterNotNull()

                if (pairs.isNotEmpty()) {
                    val toSave = pairs.map { it.first }
                    database.withTransaction {
                        for (chunk in toSave.chunked(SQLITE_BIND_CHUNK)) {
                            dao.upsertAll(chunk)
                        }
                    }
                }
                pairs
            }
            for ((entity, entry) in updatedPairs) {
                decryptCache[entry.id] = CachedEntry(entity.encryptedPayload, entry)
            }
            Result.success(updatedPairs.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to unhide selected recent entries", e)
            Result.failure(e)
        }
    }

    /** Atomically applies selected field updates across multiple entries using multi-core crypto. */
    suspend fun batchUpdate(ids: Collection<String>, update: BatchEntryUpdate): Result<Int> =
        withContext(AppDispatchers.io) {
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
                    CryptoKeyVault.getOrCreateLayer2Key(appContext)
                    CryptoKeyVault.getOrCreateLayer1Key(appContext)
                    val fetchedRows = ArrayList<FlightEntryEntity>(uniqueIds.size)
                    for (chunk in uniqueIds.chunked(SQLITE_BIND_CHUNK)) {
                        fetchedRows.addAll(dao.getByIdsOnce(chunk))
                    }
                    val pairs = AppDispatchers.parallelMapChunked(
                        items = fetchedRows,
                        parallelThreshold = 4,
                        dispatcher = AppDispatchers.cpu
                    ) { row ->
                        val cached = decryptCache[row.id]
                        val existing = if (cached != null && cached.payload == row.encryptedPayload) {
                            cached.entry
                        } else {
                            decryptEntity(row)
                        } ?: return@parallelMapChunked null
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
                        entity to updated
                    }.filterNotNull()

                    val toSave = pairs.map { it.first }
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
        withContext(AppDispatchers.io) {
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
        withContext(AppDispatchers.io) {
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
        withContext(AppDispatchers.io) {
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

    suspend fun deleteAll(): Result<Unit> = withContext(AppDispatchers.io) {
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
            if (entry.hiddenFromRecent) put("hiddenFromRecent", true)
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
                isFavorite = json.optBoolean("isFavorite", false),
                hiddenFromRecent = json.optBoolean("hiddenFromRecent", false)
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
        private const val PARALLEL_CRYPTO_THRESHOLD = 6
        private val decryptCache = ConcurrentHashMap<String, CachedEntry>()
        private val migrationScope = CoroutineScope(SupervisorJob() + AppDispatchers.cpu)
        private val migrationRunning = AtomicBoolean(false)
    }
}
