package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class RemoteUserProgress(
    val userId: String = "",
    val displayName: String = "दोस्त",
    val avatarId: String = "parrot",
    val totalXp: Long = 0L,
    val streakDays: Long = 0L,
    val lastPracticeDay: String = "",
    val soundEnabled: Boolean = true,
    val speechRate: Double = 0.9,
    val dailyGoalXp: Long = 30L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RemoteLessonProgress(
    val lessonId: String = "",
    val bestScorePercent: Long = 0L,
    val stars: Long = 0L,
    val passed: Boolean = false,
    val attempts: Long = 0L,
    val completedOnce: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RemoteMistakeRecord(
    val questionId: String = "",
    val lessonId: String = "",
    val missCount: Long = 1L,
    val lastUserAnswer: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
