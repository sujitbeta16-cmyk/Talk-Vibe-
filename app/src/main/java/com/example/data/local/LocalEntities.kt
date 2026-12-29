package com.example.data.local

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
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val displayName: String = "दोस्त",
    val avatarId: String = "parrot",
    val totalXp: Int = 0,
    val todayXp: Int = 0,
    val todayDate: String = "",
    val streakDays: Int = 0,
    val lastPracticeDay: String = "",
    val soundEnabled: Boolean = true,
    val speechRate: Float = 0.9f,
    val dailyGoalXp: Int = 30,
    val darkMode: Boolean = false,
    val guestModeActive: Boolean = false,
    val lastSyncedMillis: Long = 0L,
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}

@Entity(tableName = "lesson_progress")
data class LessonProgressEntity(
    @PrimaryKey val lessonId: String,
    val bestScorePercent: Int = 0,
    val stars: Int = 0,
    val passed: Boolean = false,
    val attempts: Int = 0,
    val completedOnce: Boolean = false,
    val updatedAtMillis: Long = 0L,
)

@Entity(tableName = "mistakes")
data class MistakeEntity(
    @PrimaryKey val questionId: String,
    val lessonId: String,
    val missCount: Int = 1,
    val lastUserAnswer: String = "",
    val updatedAtMillis: Long = 0L,
)

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getProfileOnce(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    @Query("DELETE FROM user_profile")
    suspend fun clearProfile()
}

@Dao
interface LessonProgressDao {
    @Query("SELECT * FROM lesson_progress")
    fun observeAll(): Flow<List<LessonProgressEntity>>

    @Query("SELECT * FROM lesson_progress")
    suspend fun getAllOnce(): List<LessonProgressEntity>

    @Query("SELECT * FROM lesson_progress WHERE lessonId = :lessonId")
    suspend fun getById(lessonId: String): LessonProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(progress: LessonProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(list: List<LessonProgressEntity>)

    @Query("DELETE FROM lesson_progress")
    suspend fun clearAll()
}

@Dao
interface MistakeDao {
    @Query("SELECT * FROM mistakes ORDER BY updatedAtMillis DESC")
    fun observeAll(): Flow<List<MistakeEntity>>

    @Query("SELECT * FROM mistakes ORDER BY updatedAtMillis DESC")
    suspend fun getAllOnce(): List<MistakeEntity>

    @Query("SELECT * FROM mistakes WHERE questionId = :questionId")
    suspend fun getById(questionId: String): MistakeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(mistake: MistakeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(list: List<MistakeEntity>)

    @Query("DELETE FROM mistakes WHERE questionId = :questionId")
    suspend fun deleteById(questionId: String)

    @Query("DELETE FROM mistakes")
    suspend fun clearAll()
}

@Database(
    entities = [UserProfileEntity::class, LessonProgressEntity::class, MistakeEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class TalkVibeDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun lessonProgressDao(): LessonProgressDao
    abstract fun mistakeDao(): MistakeDao

    companion object {
        @Volatile
        private var INSTANCE: TalkVibeDatabase? = null

        fun getInstance(context: Context): TalkVibeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TalkVibeDatabase::class.java,
                    "talkvibe_offline.db",
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
