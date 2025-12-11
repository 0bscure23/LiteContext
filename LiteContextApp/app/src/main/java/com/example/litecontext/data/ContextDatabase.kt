package com.example.litecontext.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "context_logs")
data class ContextLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long,
    val packageName: String,
    val textContent: String
)

@Dao
interface ContextDao {
    @Insert
    suspend fun insert(log: ContextLog)

    @Query("SELECT * FROM context_logs ORDER BY timestamp DESC LIMIT 100")
    fun getRecentLogs(): Flow<List<ContextLog>>

    @Query("DELETE FROM context_logs WHERE timestamp < :threshold")
    suspend fun deleteOldLogs(threshold: Long)
}

@Database(entities = [ContextLog::class], version = 1, exportSchema = false)
abstract class ContextDatabase : RoomDatabase() {
    abstract fun contextDao(): ContextDao

    companion object {
        @Volatile
        private var INSTANCE: ContextDatabase? = null

        fun getDatabase(context: Context): ContextDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    ContextDatabase::class.java,
                    "context_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
