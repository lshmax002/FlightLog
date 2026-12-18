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
            // Re-encrypt outside the SQLite transaction so writes never stall concurrent taps.
            val prepared = ArrayList<Triple<String, FlightEntryEntity, FlightEntry>>(items.size)
            for ((oldEntity, entry) in items) {
                if (!CryptoManager.needsUpgrade(oldEntity.encryptedPayload)) continue
                val upgraded = runCatching { encryptEntry(entry) }.getOrNull() ?: continue
                prepared.add(Triple(oldEntity.encryptedPayload, upgraded, entry))
            }
            if (prepared.isEmpty()) return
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
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Deferred v1->v2 encryption upgrade failed", e)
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
            val entity = encryptEntry(entry)
            dao.upsert(entity)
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
                val entity = encryptEntry(entry)
                dao.upsert(entity)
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
            val entity = encryptEntry(updated)
            dao.upsert(entity)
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
            val entity = encryptEntry(updated)
            dao.upsert(entity)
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
                val entitiesToSave = ArrayList<FlightEntryEntity>(uniqueIds.size)
                val cachePairs = ArrayList<Pair<FlightEntryEntity, FlightEntry>>(uniqueIds.size)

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
                        entitiesToSave.add(entity)
                        cachePairs.add(entity to updated)
                    }
                }

                if (entitiesToSave.isNotEmpty()) {
                    database.withTransaction {
                        for (chunk in entitiesToSave.chunked(SQLITE_BIND_CHUNK)) {
                            dao.upsertAll(chunk)
                        }
                    }
                    for ((entity, entry) in cachePairs) {
                        decryptCache[entry.id] = CachedEntry(entity.encryptedPayload, entry)
                    }
                }
                Result.success(entitiesToSave.size)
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
                val entity = encryptEntry(entry)
                dao.upsert(entity)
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

    private fun encryptEntry(entry: FlightEntry): FlightEntryEntity {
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
        val encrypted = CryptoManager.encrypt(appContext, json.toString(), aadContext = entry.id)
        return FlightEntryEntity(id = entry.id, encryptedPayload = encrypted, schemaVersion = 1)
    }

    private fun decryptEntity(entity: FlightEntryEntity): FlightEntry? {
        val plain = CryptoManager.decrypt(appContext, entity.encryptedPayload, aadContext = entity.id) ?: return null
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
