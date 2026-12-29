package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AnswerMatcher
import com.example.data.Lesson
import com.example.data.LessonCompletionResult
import com.example.data.Question
import com.example.data.SyncStatus
import com.example.data.TalkVibeRepository
import com.example.data.local.LessonProgressEntity
import com.example.data.local.MistakeEntity
import com.example.data.local.UserProfileEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AnswerFeedbackKind {
    NONE,
    CORRECT,
    WRONG,
    SKIPPED,
}

data class LessonSessionState(
    val titleHi: String,
    val lessonId: String?, // null when practicing mixed mistakes
    val isMistakeRevision: Boolean,
    val questions: List<Question>,
    val currentIndex: Int = 0,
    val correctCount: Int = 0,
    val wrongQuestionsInRun: List<Question> = emptyList(),
    val feedbackKind: AnswerFeedbackKind = AnswerFeedbackKind.NONE,
    val feedbackDetail: String = "",
    val isFinished: Boolean = false,
) {
    val currentQuestion: Question?
        get() = questions.getOrNull(currentIndex)
    val isLastQuestion: Boolean
        get() = currentIndex >= questions.lastIndex
    val progressFraction: Float
        get() = if (questions.isEmpty()) 0f else ((currentIndex + if (feedbackKind != AnswerFeedbackKind.NONE) 1 else 0).toFloat() / questions.size.toFloat()).coerceIn(0f, 1f)
}

class TalkVibeViewModel(
    private val repository: TalkVibeRepository,
    val isCloudSignedIn: Boolean,
    initialDisplayName: String = "दोस्त",
) : ViewModel() {

    val lessons: List<Lesson> = repository.lessons

    val profile: StateFlow<UserProfileEntity> = repository.profileFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserProfileEntity())

    val lessonProgress: StateFlow<Map<String, LessonProgressEntity>> = repository.lessonProgressFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val mistakes: StateFlow<List<MistakeEntity>> = repository.mistakesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _syncStatus = MutableStateFlow(if (isCloudSignedIn) SyncStatus.SYNCING else SyncStatus.OFFLINE)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private val _session = MutableStateFlow<LessonSessionState?>(null)
    val session: StateFlow<LessonSessionState?> = _session.asStateFlow()

    private val _lastResult = MutableStateFlow<LessonCompletionResult?>(null)
    val lastResult: StateFlow<LessonCompletionResult?> = _lastResult.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureProfileExists(
                defaultName = initialDisplayName,
                guestMode = !isCloudSignedIn,
            )
            if (isCloudSignedIn) {
                triggerCloudSync()
            }
        }
    }

    fun isLessonUnlocked(lessonOrder: Int, progressMap: Map<String, LessonProgressEntity>): Boolean =
        repository.isLessonUnlocked(lessonOrder, progressMap)

    fun getQuestionById(questionId: String): Question? =
        repository.getQuestionById(questionId)

    fun getLessonById(lessonId: String): Lesson? =
        repository.getLessonById(lessonId)

    fun startLesson(lessonId: String): Boolean {
        val lesson = repository.getLessonById(lessonId) ?: return false
        _lastResult.value = null
        _session.value = LessonSessionState(
            titleHi = lesson.titleHi,
            lessonId = lesson.id,
            isMistakeRevision = false,
            questions = lesson.questions,
        )
        return true
    }

    fun startMistakeRevision(mistakeItems: List<MistakeEntity>): Boolean {
        val questions = mistakeItems.mapNotNull { repository.getQuestionById(it.questionId) }
        if (questions.isEmpty()) return false
        _lastResult.value = null
        _session.value = LessonSessionState(
            titleHi = "गलतियों का अभ्यास",
            lessonId = null,
            isMistakeRevision = true,
            questions = questions,
        )
        return true
    }

    fun submitTextAnswer(userInput: String) {
        val current = _session.value ?: return
        val q = current.currentQuestion ?: return
        if (current.feedbackKind != AnswerFeedbackKind.NONE) return

        val isCorrect = AnswerMatcher.isCorrectText(q, userInput)
        handleAnswerEvaluated(current, q, isCorrect, userInput.trim(), skipped = false)
    }

    fun submitChoiceAnswer(selected: String) {
        val current = _session.value ?: return
        val q = current.currentQuestion ?: return
        if (current.feedbackKind != AnswerFeedbackKind.NONE) return

        val isCorrect = AnswerMatcher.normalize(selected) == AnswerMatcher.normalize(q.answer)
        handleAnswerEvaluated(current, q, isCorrect, selected, skipped = false)
    }

    fun submitMatchComplete(mistakesMade: Int) {
        val current = _session.value ?: return
        val q = current.currentQuestion ?: return
        if (current.feedbackKind != AnswerFeedbackKind.NONE) return

        val isCorrect = mistakesMade <= 1
        handleAnswerEvaluated(
            current,
            q,
            isCorrect,
            if (isCorrect) "matched" else "$mistakesMade mismatches",
            skipped = false,
        )
    }

    fun submitSpeechCandidates(candidates: List<String>) {
        val current = _session.value ?: return
        val q = current.currentQuestion ?: return
        if (current.feedbackKind != AnswerFeedbackKind.NONE) return

        val isCorrect = AnswerMatcher.isCorrectSpeech(q, candidates)
        val heard = candidates.firstOrNull().orEmpty()
        handleAnswerEvaluated(current, q, isCorrect, heard, skipped = false)
    }

    fun skipSpeakingQuestion() {
        val current = _session.value ?: return
        val q = current.currentQuestion ?: return
        if (current.feedbackKind != AnswerFeedbackKind.NONE) return

        _session.update {
            it?.copy(
                feedbackKind = AnswerFeedbackKind.SKIPPED,
                feedbackDetail = q.answer,
                // Keep progress encouraging: skipping a speaking prompt does not punish kids with a mistake record.
                correctCount = it.correctCount + 1,
            )
        }
    }

    private fun handleAnswerEvaluated(
        current: LessonSessionState,
        question: Question,
        isCorrect: Boolean,
        rawAnswer: String,
        skipped: Boolean,
    ) {
        _session.update { state ->
            state?.copy(
                correctCount = state.correctCount + if (isCorrect) 1 else 0,
                wrongQuestionsInRun = if (!isCorrect && !skipped) state.wrongQuestionsInRun + question else state.wrongQuestionsInRun,
                feedbackKind = if (isCorrect) AnswerFeedbackKind.CORRECT else AnswerFeedbackKind.WRONG,
                feedbackDetail = question.answer,
            )
        }

        viewModelScope.launch {
            if (isCorrect) {
                if (current.isMistakeRevision) {
                    repository.resolveMistake(question.id, isCloudSignedIn)
                }
            } else if (!skipped) {
                repository.recordMistake(question, rawAnswer, isCloudSignedIn)
            }
        }
    }

    fun advanceOrFinish(onFinished: () -> Unit) {
        val current = _session.value ?: return
        if (!current.isLastQuestion) {
            _session.update {
                it?.copy(
                    currentIndex = it.currentIndex + 1,
                    feedbackKind = AnswerFeedbackKind.NONE,
                    feedbackDetail = "",
                )
            }
        } else {
            viewModelScope.launch {
                val result = if (!current.isMistakeRevision && current.lessonId != null) {
                    val lesson = repository.getLessonById(current.lessonId)
                    if (lesson != null) {
                        repository.completeLesson(
                            lesson = lesson,
                            correctCount = current.correctCount,
                            totalCount = current.questions.size,
                            isCloudUser = isCloudSignedIn,
                        )
                    } else null
                } else {
                    val total = current.questions.size.coerceAtLeast(1)
                    val percent = ((current.correctCount * 100.0) / total).toInt().coerceIn(0, 100)
                    LessonCompletionResult(
                        lessonId = "",
                        scorePercent = percent,
                        correctCount = current.correctCount,
                        totalCount = total,
                        xpEarned = (current.correctCount * 4).coerceAtLeast(5),
                        passed = percent >= TalkVibeRepository.PASS_THRESHOLD_PERCENT,
                        newlyUnlockedLessonTitle = null,
                    )
                }
                _lastResult.value = result
                _session.update { it?.copy(isFinished = true) }
                onFinished()
            }
        }
    }

    fun clearSession() {
        _session.value = null
    }

    fun enterGuestMode() {
        viewModelScope.launch {
            repository.setGuestMode(true)
        }
    }

    fun updateDisplayName(name: String) {
        viewModelScope.launch {
            repository.updateDisplayName(name, isCloudSignedIn)
            _statusMessage.value = "नाम सेव हो गया!"
        }
    }

    fun updateAvatar(avatarId: String) {
        viewModelScope.launch {
            repository.updateAvatar(avatarId, isCloudSignedIn)
        }
    }

    fun updateSoundEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings(soundEnabled = enabled, isCloudUser = isCloudSignedIn)
        }
    }

    fun updateSpeechRate(rate: Float) {
        viewModelScope.launch {
            repository.updateSettings(speechRate = rate, isCloudUser = isCloudSignedIn)
        }
    }

    fun updateDailyGoal(goalXp: Int) {
        viewModelScope.launch {
            repository.updateSettings(dailyGoalXp = goalXp, isCloudUser = isCloudSignedIn)
        }
    }

    fun updateDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings(darkMode = enabled, isCloudUser = isCloudSignedIn)
        }
    }

    fun removeMistake(questionId: String) {
        viewModelScope.launch {
            repository.resolveMistake(questionId, isCloudSignedIn)
        }
    }

    fun triggerCloudSync() {
        if (!isCloudSignedIn) {
            _syncStatus.value = SyncStatus.OFFLINE
            return
        }
        viewModelScope.launch {
            _syncStatus.value = SyncStatus.SYNCING
            val result = repository.syncWithCloud()
            _syncStatus.value = if (result.isSuccess) SyncStatus.SYNCED else SyncStatus.ERROR
        }
    }

    fun resetLocalProgress() {
        viewModelScope.launch {
            repository.clearAllLocalData()
            _statusMessage.value = "लोकल प्रोग्रेस रीसेट हो गया।"
        }
    }

    suspend fun wipeDataForDeleteAccount() {
        repository.deleteCloudAndLocalData(isCloudSignedIn)
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}
