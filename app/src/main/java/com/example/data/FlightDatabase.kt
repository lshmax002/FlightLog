package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.util.AppDispatchers
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "flight_entries")
data class FlightEntryEntity(
    @PrimaryKey val id: String,
    val encryptedPayload: String,
    val schemaVersion: Int = 1
)

@Dao
interface FlightEntryDao {
    @Query("SELECT * FROM flight_entries")
    fun observeAll(): Flow<List<FlightEntryEntity>>

    @Query("SELECT * FROM flight_entries")
    suspend fun getAllOnce(): List<FlightEntryEntity>

    @Query("SELECT * FROM flight_entries WHERE id = :id LIMIT 1")
    suspend fun getByIdOnce(id: String): FlightEntryEntity?

    @Query("SELECT * FROM flight_entries WHERE id IN (:ids)")
    suspend fun getByIdsOnce(ids: List<String>): List<FlightEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FlightEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<FlightEntryEntity>)

    @Query("DELETE FROM flight_entries WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM flight_entries WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM flight_entries")
    suspend fun deleteAll()
}

@Database(entities = [FlightEntryEntity::class], version = 1, exportSchema = false)
abstract class FlightDatabase : RoomDatabase() {
    abstract fun flightEntryDao(): FlightEntryDao

    companion object {
        private const val DB_NAME = "flight_log_encrypted.db"

        @Volatile
        private var instance: FlightDatabase? = null

        fun getInstance(context: Context): FlightDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FlightDatabase::class.java,
                    DB_NAME
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .setQueryExecutor(AppDispatchers.ioExecutor)
                    .setTransactionExecutor(AppDispatchers.ioExecutor)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
