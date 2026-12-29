package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.AvailableAvatars
import com.example.data.local.LessonProgressEntity
import com.example.data.local.MistakeEntity
import com.example.data.local.UserProfileEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class FirestoreSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun sanitizeAvatarId(raw: String): String =
        if (AvailableAvatars.any { it.id == raw }) raw else "parrot"

    private fun sanitizeName(raw: String): String =
        raw.trim().ifEmpty { "दोस्त" }.take(60)

    suspend fun fetchUserBundle(): Result<Triple<RemoteUserProgress?, List<RemoteLessonProgress>, List<RemoteMistakeRecord>>> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val userRef = db.collection("users").document(uid)
        return try {
            val profileSnap = userRef.get().await()
            val profile = if (profileSnap.exists()) {
                profileSnap.toObject(
                    RemoteUserProgress::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
            } else null

            val lessonsSnap = userRef.collection("lessonProgress").get().await()
            val lessons = lessonsSnap.toObjects(
                RemoteLessonProgress::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )

            val mistakesSnap = userRef.collection("mistakes").get().await()
            val mistakes = mistakesSnap.toObjects(
                RemoteMistakeRecord::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )

            Result.success(Triple(profile, lessons, mistakes))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun pushUserProfile(profile: UserProfileEntity): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docRef = db.collection("users").document(uid)
        return try {
            val existing = docRef.get().await()
            val safeName = sanitizeName(profile.displayName)
            val safeAvatar = sanitizeAvatarId(profile.avatarId)
            val safeXp = profile.totalXp.coerceIn(0, 1_000_000).toLong()
            val safeStreak = profile.streakDays.coerceIn(0, 10_000).toLong()
            val safeLastDay = profile.lastPracticeDay.take(20)
            val safeRate = profile.speechRate.toDouble().coerceIn(0.5, 1.5)
            val safeGoal = profile.dailyGoalXp.coerceIn(10, 200).toLong()

            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "avatarId" to safeAvatar,
                        "totalXp" to safeXp,
                        "streakDays" to safeStreak,
                        "lastPracticeDay" to safeLastDay,
                        "soundEnabled" to profile.soundEnabled,
                        "speechRate" to safeRate,
                        "dailyGoalXp" to safeGoal,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "avatarId" to safeAvatar,
                        "totalXp" to safeXp,
                        "streakDays" to safeStreak,
                        "lastPracticeDay" to safeLastDay,
                        "soundEnabled" to profile.soundEnabled,
                        "speechRate" to safeRate,
                        "dailyGoalXp" to safeGoal,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun pushLessonProgress(entity: LessonProgressEntity): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val safeLessonId = entity.lessonId
        val docRef = db.collection("users").document(uid)
            .collection("lessonProgress").document(safeLessonId)
        return try {
            val existing = docRef.get().await()
            val safeScore = entity.bestScorePercent.coerceIn(0, 100).toLong()
            val safeStars = entity.stars.coerceIn(0, 3).toLong()
            val safeAttempts = entity.attempts.coerceIn(0, 10_000).toLong()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "bestScorePercent" to safeScore,
                        "stars" to safeStars,
                        "passed" to entity.passed,
                        "attempts" to safeAttempts,
                        "completedOnce" to entity.completedOnce,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "lessonId" to safeLessonId,
                        "bestScorePercent" to safeScore,
                        "stars" to safeStars,
                        "passed" to entity.passed,
                        "attempts" to safeAttempts,
                        "completedOnce" to entity.completedOnce,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun pushMistake(entity: MistakeEntity): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docRef = db.collection("users").document(uid)
            .collection("mistakes").document(entity.questionId)
        return try {
            val existing = docRef.get().await()
            val safeMiss = entity.missCount.coerceIn(1, 1000).toLong()
            val safeAnswer = entity.lastUserAnswer.take(200)
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "missCount" to safeMiss,
                        "lastUserAnswer" to safeAnswer,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "questionId" to entity.questionId,
                        "lessonId" to entity.lessonId,
                        "missCount" to safeMiss,
                        "lastUserAnswer" to safeAnswer,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteMistake(questionId: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docRef = db.collection("users").document(uid)
            .collection("mistakes").document(questionId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserData(): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val userRef = db.collection("users").document(uid)
        return try {
            val lessons = userRef.collection("lessonProgress").get().await()
            lessons.documents.forEach { it.reference.delete().await() }
            val mistakes = userRef.collection("mistakes").get().await()
            mistakes.documents.forEach { it.reference.delete().await() }
            userRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, userRef.path)
            Result.failure(e)
        }
    }
}
