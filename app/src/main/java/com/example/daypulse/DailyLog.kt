package com.example.daypulse

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "daily_logs")
data class DailyLog(
    @PrimaryKey val dateKey: String, // Format: "YYYY-MM-DD"
    val habitsCsv: String = "",      // e.g. "Workout,Read"
    val tagsCsv: String = "",        // e.g. "Headache,Great Mood"
    val note: String = ""
)

@Dao
interface DailyLogDao {
    @Query("SELECT * FROM daily_logs WHERE dateKey = :dateKey LIMIT 1")
    fun getLogFlow(dateKey: String): Flow<DailyLog?>

    @Query("SELECT * FROM daily_logs WHERE dateKey LIKE :monthPrefix || '%'")
    fun getLogsForMonth(monthPrefix: String): Flow<List<DailyLog>>

    @Query("""
        SELECT * FROM daily_logs 
        WHERE note LIKE '%' || :query || '%' 
           OR habitsCsv LIKE '%' || :query || '%' 
           OR tagsCsv LIKE '%' || :query || '%' 
        ORDER BY dateKey DESC
    """)
    fun searchLogs(query: String): Flow<List<DailyLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveLog(log: DailyLog)

    @Query("SELECT * FROM daily_logs ORDER BY dateKey ASC")
    suspend fun getAllLogsOnce(): List<DailyLog>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveLogs(logs: List<DailyLog>)
}

@Database(entities = [DailyLog::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun logDao(): DailyLogDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null
        fun get(context: Context): AppDatabase = INSTANCE ?: synchronized(this) {
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "daypulse.db"
            ).build().also { INSTANCE = it }
        }
    }
}
