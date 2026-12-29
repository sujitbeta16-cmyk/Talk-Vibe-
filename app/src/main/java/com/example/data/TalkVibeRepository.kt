package com.example.data

import com.example.data.local.LessonProgressEntity
import com.example.data.local.MistakeEntity
import com.example.data.local.TalkVibeDatabase
import com.example.data.local.UserProfileEntity
import com.example.data.remote.FirestoreSyncRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class LessonCompletionResult(
    val lessonId: String,
    val scorePercent: Int,
    val correctCount: Int,
    val totalCount: Int,
    val xpEarned: Int,
    val passed: Boolean,
    val newlyUnlockedLessonTitle: String?,
)

class TalkVibeRepository(
    private val database: TalkVibeDatabase,
    private val remoteSync: FirestoreSyncRepository?,
    val lessons: List<Lesson>,
) {
    private val profileDao = database.userProfileDao()
    private val progressDao = database.lessonProgressDao()
    private val mistakeDao = database.mistakeDao()

    val profileFlow: Flow<UserProfileEntity> = profileDao.observeProfile().map {
        it ?: UserProfileEntity()
    }

    val lessonProgressFlow: Flow<Map<String, LessonProgressEntity>> =
        progressDao.observeAll().map { list -> list.associateBy { it.lessonId } }

    val mistakesFlow: Flow<List<MistakeEntity>> = mistakeDao.observeAll()

    fun getLessonById(lessonId: String): Lesson? = lessons.firstOrNull { it.id == lessonId }

    fun getQuestionById(questionId: String): Question? =
        lessons.asSequence().flatMap { it.questions.asSequence() }.firstOrNull { it.id == questionId }

    fun isLessonUnlocked(lessonOrder: Int, progressMap: Map<String, LessonProgressEntity>): Boolean {
        if (lessonOrder <= 1) return true
        val prevLesson = lessons.firstOrNull { it.order == lessonOrder - 1 } ?: return true
        return progressMap[prevLesson.id]?.passed == true
    }

    suspend fun ensureProfileExists(defaultName: String = "दोस्त", guestMode: Boolean = false) {
        val existing = profileDao.getProfileOnce()
        if (existing == null) {
            profileDao.upsertProfile(
                UserProfileEntity(
                    displayName = defaultName.trim().ifEmpty { "दोस्त" }.take(60),
                    guestModeActive = guestMode,
                    todayDate = todayIso(),
                )
            )
        } else if (guestMode && !existing.guestModeActive) {
            profileDao.upsertProfile(existing.copy(guestModeActive = true))
        }
    }

    suspend fun setGuestMode(enabled: Boolean) {
        val current = profileDao.getProfileOnce() ?: UserProfileEntity()
        profileDao.upsertProfile(current.copy(guestModeActive = enabled))
    }

    suspend fun updateDisplayName(name: String, isCloudUser: Boolean) {
        val safe = name.trim().ifEmpty { "दोस्त" }.take(60)
        val updated = (profileDao.getProfileOnce() ?: UserProfileEntity()).copy(displayName = safe)
        profileDao.upsertProfile(updated)
        if (isCloudUser) remoteSync?.pushUserProfile(updated)
    }

    suspend fun updateAvatar(avatarId: String, isCloudUser: Boolean) {
        val updated = (profileDao.getProfileOnce() ?: UserProfileEntity()).copy(avatarId = avatarId)
        profileDao.upsertProfile(updated)
        if (isCloudUser) remoteSync?.pushUserProfile(updated)
    }

    suspend fun updateSettings(
        soundEnabled: Boolean? = null,
        speechRate: Float? = null,
        dailyGoalXp: Int? = null,
        darkMode: Boolean? = null,
        isCloudUser: Boolean,
    ) {
        val current = profileDao.getProfileOnce() ?: UserProfileEntity()
        val updated = current.copy(
            soundEnabled = soundEnabled ?: current.soundEnabled,
            speechRate = (speechRate ?: current.speechRate).coerceIn(0.5f, 1.5f),
            dailyGoalXp = (dailyGoalXp ?: current.dailyGoalXp).coerceIn(10, 200),
            darkMode = darkMode ?: current.darkMode,
        )
        profileDao.upsertProfile(updated)
        if (isCloudUser) remoteSync?.pushUserProfile(updated)
    }

    suspend fun recordMistake(
        question: Question,
        userAnswer: String,
        isCloudUser: Boolean,
    ) {
        val existing = mistakeDao.getById(question.id)
        val updated = MistakeEntity(
            questionId = question.id,
            lessonId = question.lessonId,
            missCount = ((existing?.missCount ?: 0) + 1).coerceAtMost(1000),
            lastUserAnswer = userAnswer.take(200),
            updatedAtMillis = System.currentTimeMillis(),
        )
        mistakeDao.upsert(updated)
        if (isCloudUser) remoteSync?.pushMistake(updated)
    }

    suspend fun resolveMistake(questionId: String, isCloudUser: Boolean) {
        mistakeDao.deleteById(questionId)
        if (isCloudUser) remoteSync?.deleteMistake(questionId)
    }

    suspend fun completeLesson(
        lesson: Lesson,
        correctCount: Int,
        totalCount: Int,
        isCloudUser: Boolean,
    ): LessonCompletionResult {
        val safeTotal = totalCount.coerceAtLeast(1)
        val safeCorrect = correctCount.coerceIn(0, safeTotal)
        val scorePercent = ((safeCorrect * 100.0) / safeTotal).toInt().coerceIn(0, 100)
        val passed = scorePercent >= PASS_THRESHOLD_PERCENT
        val stars = when {
            scorePercent >= 90 -> 3
            scorePercent >= 80 -> 2
            scorePercent >= PASS_THRESHOLD_PERCENT -> 1
            else -> 0
        }

        val prev = progressDao.getById(lesson.id)
        val wasPassed = prev?.passed == true
        val xpEarned = if (passed && !wasPassed) {
            lesson.xpReward
        } else {
            (safeCorrect * 3).coerceAtLeast(5)
        }

        val newProgress = LessonProgressEntity(
            lessonId = lesson.id,
            bestScorePercent = maxOf(prev?.bestScorePercent ?: 0, scorePercent),
            stars = maxOf(prev?.stars ?: 0, stars),
            passed = wasPassed || passed,
            attempts = ((prev?.attempts ?: 0) + 1).coerceAtMost(10_000),
            completedOnce = true,
            updatedAtMillis = System.currentTimeMillis(),
        )
        progressDao.upsert(newProgress)

        val currentProfile = profileDao.getProfileOnce() ?: UserProfileEntity()
        val today = todayIso()
        val newTodayXp = if (currentProfile.todayDate == today) {
            currentProfile.todayXp + xpEarned
        } else {
            xpEarned
        }
        val newStreak = computeUpdatedStreak(currentProfile.lastPracticeDay, currentProfile.streakDays, today)
        val updatedProfile = currentProfile.copy(
            totalXp = (currentProfile.totalXp + xpEarned).coerceAtMost(1_000_000),
            todayXp = newTodayXp,
            todayDate = today,
            streakDays = newStreak,
            lastPracticeDay = today,
        )
        profileDao.upsertProfile(updatedProfile)

        if (isCloudUser) {
            remoteSync?.pushLessonProgress(newProgress)
            remoteSync?.pushUserProfile(updatedProfile)
        }

        val newlyUnlocked = if (passed && !wasPassed) {
            lessons.firstOrNull { it.order == lesson.order + 1 }?.titleHi
        } else {
            null
        }

        return LessonCompletionResult(
            lessonId = lesson.id,
            scorePercent = scorePercent,
            correctCount = safeCorrect,
            totalCount = safeTotal,
            xpEarned = xpEarned,
            passed = passed,
            newlyUnlockedLessonTitle = newlyUnlocked,
        )
    }

    suspend fun syncWithCloud(): Result<Unit> {
        val remote = remoteSync ?: return Result.failure(IllegalStateException("Cloud sync unavailable"))
        return try {
            val bundle = remote.fetchUserBundle().getOrThrow()
            val (remoteProfile, remoteLessons, remoteMistakes) = bundle

            val localProfile = profileDao.getProfileOnce() ?: UserProfileEntity()
            val mergedProfile = if (remoteProfile != null) {
                localProfile.copy(
                    displayName = if (localProfile.displayName == "दोस्त" && remoteProfile.displayName.isNotBlank()) {
                        remoteProfile.displayName
                    } else {
                        localProfile.displayName
                    },
                    avatarId = remoteProfile.avatarId.ifBlank { localProfile.avatarId },
                    totalXp = maxOf(localProfile.totalXp, remoteProfile.totalXp.toInt()),
                    streakDays = maxOf(localProfile.streakDays, remoteProfile.streakDays.toInt()),
                    lastPracticeDay = maxOf(localProfile.lastPracticeDay, remoteProfile.lastPracticeDay),
                    soundEnabled = remoteProfile.soundEnabled,
                    speechRate = remoteProfile.speechRate.toFloat().coerceIn(0.5f, 1.5f),
                    dailyGoalXp = remoteProfile.dailyGoalXp.toInt().coerceIn(10, 200),
                    lastSyncedMillis = System.currentTimeMillis(),
                )
            } else {
                localProfile.copy(lastSyncedMillis = System.currentTimeMillis())
            }
            profileDao.upsertProfile(mergedProfile)
            remote.pushUserProfile(mergedProfile).getOrThrow()

            val localLessons = progressDao.getAllOnce().associateBy { it.lessonId }.toMutableMap()
            remoteLessons.forEach { r ->
                val cur = localLessons[r.lessonId]
                val merged = LessonProgressEntity(
                    lessonId = r.lessonId,
                    bestScorePercent = maxOf(cur?.bestScorePercent ?: 0, r.bestScorePercent.toInt()),
                    stars = maxOf(cur?.stars ?: 0, r.stars.toInt()),
                    passed = (cur?.passed == true) || r.passed,
                    attempts = maxOf(cur?.attempts ?: 0, r.attempts.toInt()),
                    completedOnce = (cur?.completedOnce == true) || r.completedOnce,
                    updatedAtMillis = System.currentTimeMillis(),
                )
                localLessons[r.lessonId] = merged
            }
            progressDao.upsertAll(localLessons.values.toList())
            localLessons.values.forEach { remote.pushLessonProgress(it) }

            val localMistakes = mistakeDao.getAllOnce().associateBy { it.questionId }.toMutableMap()
            remoteMistakes.forEach { r ->
                val cur = localMistakes[r.questionId]
                localMistakes[r.questionId] = MistakeEntity(
                    questionId = r.questionId,
                    lessonId = r.lessonId,
                    missCount = maxOf(cur?.missCount ?: 0, r.missCount.toInt()),
                    lastUserAnswer = cur?.lastUserAnswer ?: r.lastUserAnswer,
                    updatedAtMillis = System.currentTimeMillis(),
                )
            }
            mistakeDao.upsertAll(localMistakes.values.toList())
            localMistakes.values.forEach { remote.pushMistake(it) }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun clearAllLocalData() {
        mistakeDao.clearAll()
        progressDao.clearAll()
        profileDao.clearProfile()
        profileDao.upsertProfile(UserProfileEntity(todayDate = todayIso()))
    }

    suspend fun deleteCloudAndLocalData(isCloudUser: Boolean) {
        if (isCloudUser) {
            remoteSync?.deleteAllUserData()
        }
        mistakeDao.clearAll()
        progressDao.clearAll()
        profileDao.clearProfile()
    }

    companion object {
        const val PASS_THRESHOLD_PERCENT = 70

        fun todayIso(date: Date = Date()): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)

        fun yesterdayIso(): String {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -1)
            return todayIso(cal.time)
        }

        fun computeUpdatedStreak(lastDay: String, currentStreak: Int, today: String): Int =
            when {
                lastDay == today -> maxOf(1, currentStreak)
                lastDay == yesterdayIso() -> currentStreak + 1
                else -> 1
            }
    }
}
