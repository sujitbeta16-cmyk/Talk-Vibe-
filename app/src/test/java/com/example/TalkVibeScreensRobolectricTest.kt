package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.AnswerMatcher
import com.example.data.LessonCompletionResult
import com.example.data.LessonJsonLoader
import com.example.data.QuestionType
import com.example.data.SyncStatus
import com.example.data.TalkVibeRepository
import com.example.data.local.MistakeEntity
import com.example.data.local.UserProfileEntity
import com.example.ui.AnswerFeedbackKind
import com.example.ui.LessonSessionState
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LessonScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MistakesScreen
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ResultScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.TalkVibeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TalkVibeScreensRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `lessons json has 10 lessons x 10 questions and all 6 types`() {
        val lessons = LessonJsonLoader(context).loadLessons()
        assertEquals(10, lessons.size)
        val idRegex = Regex("^[a-zA-Z0-9_\\-]+$")
        val seenIds = mutableSetOf<String>()
        val seenTypes = mutableSetOf<QuestionType>()
        lessons.forEach { lesson ->
            assertTrue("Invalid lesson id: ${lesson.id}", idRegex.matches(lesson.id))
            assertEquals("Lesson ${lesson.id} should have 10 questions", 10, lesson.questions.size)
            lesson.questions.forEach { q ->
                assertTrue("Invalid question id: ${q.id}", idRegex.matches(q.id))
                assertTrue("Duplicate question id: ${q.id}", seenIds.add(q.id))
                seenTypes.add(q.type)
            }
        }
        assertEquals(QuestionType.entries.toSet(), seenTypes)
    }

    @Test
    fun `answer matcher and streak computation work correctly`() {
        val lessons = LessonJsonLoader(context).loadLessons()
        val translateQ = lessons.first().questions.first { it.type == QuestionType.TRANSLATE }
        assertTrue(AnswerMatcher.isCorrectText(translateQ, "how are you?"))
        assertTrue(AnswerMatcher.isCorrectText(translateQ, "  HOW   are you "))
        assertFalse(AnswerMatcher.isCorrectText(translateQ, "good night"))

        val speakQ = lessons.first().questions.first { it.type == QuestionType.SPEAK }
        assertTrue(AnswerMatcher.isCorrectSpeech(speakQ, listOf("good morning friend")))
        assertFalse(AnswerMatcher.isCorrectSpeech(speakQ, listOf("goodbye")))

        val today = TalkVibeRepository.todayIso()
        assertEquals(1, TalkVibeRepository.computeUpdatedStreak("", 0, today))
        assertEquals(3, TalkVibeRepository.computeUpdatedStreak(today, 3, today))
        assertEquals(4, TalkVibeRepository.computeUpdatedStreak(TalkVibeRepository.yesterdayIso(), 3, today))
    }

    @Test
    fun `splash screen displays brand and tagline`() {
        composeRule.setContent {
            TalkVibeTheme {
                SplashScreen(onFinished = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("TalkVibe").assertIsDisplayed()
    }

    @Test
    fun `login screen renders google, guest, and privacy actions`() {
        var guestClicked = false
        var privacyClicked = false

        composeRule.setContent {
            TalkVibeTheme {
                LoginScreen(
                    isSigningIn = false,
                    errorMessage = null,
                    onGoogleSignIn = {},
                    onContinueAsGuest = { guestClicked = true },
                    onOpenPrivacyPolicy = { privacyClicked = true },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("guest_mode_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("login_privacy_button").performScrollTo().performClick()
        assertTrue(guestClicked)
        assertTrue(privacyClicked)
    }

    @Test
    fun `login screen hides google button when firebase is missing`() {
        var guestClicked = false
        composeRule.setContent {
            TalkVibeTheme {
                LoginScreen(
                    isSigningIn = false,
                    errorMessage = null,
                    showGoogleSignIn = false,
                    onGoogleSignIn = {},
                    onContinueAsGuest = { guestClicked = true },
                    onOpenPrivacyPolicy = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("google_sign_in_button").assertDoesNotExist()
        composeRule.onNodeWithTag("guest_mode_button").performScrollTo().performClick()
        assertTrue(guestClicked)
    }

    @Test
    fun `home screen displays greeting and lesson path`() {
        val lessons = LessonJsonLoader(context).loadLessons()
        composeRule.setContent {
            TalkVibeTheme {
                HomeScreen(
                    profile = UserProfileEntity(displayName = "आरव", totalXp = 120, streakDays = 4),
                    lessons = lessons,
                    progressMap = emptyMap(),
                    syncStatus = SyncStatus.OFFLINE,
                    isLessonUnlocked = { it == 1 },
                    onLessonClick = {},
                    onProfileClick = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("नमस्ते, आरव!").assertIsDisplayed()
        composeRule.onNodeWithText("120 XP").assertIsDisplayed()
        composeRule.onNodeWithTag("lesson_card_greetings").assertIsDisplayed()
        assertEquals("पिछले पाठ में 70% अंक पाकर इसे खोलें", context.getString(R.string.home_lesson_locked_hint))
        assertEquals(
            "अगला पाठ खोलने के लिए कम से कम 70% अंक चाहिए। एक बार फिर कोशिश करें!",
            context.getString(R.string.result_retry_sub),
        )
        assertEquals("सर्वश्रेष्ठ: 80%", context.getString(R.string.home_lesson_best_score, 80))
    }

    @Test
    fun `lesson screen supports mcq selection and check`() {
        val lessons = LessonJsonLoader(context).loadLessons()
        val mcq = lessons.first().questions.first { it.type == QuestionType.MCQ }
        var submittedChoice: String? = null

        composeRule.setContent {
            TalkVibeTheme {
                LessonScreen(
                    session = LessonSessionState(
                        titleHi = "अभिवादन",
                        lessonId = "greetings",
                        isMistakeRevision = false,
                        questions = listOf(mcq),
                        currentIndex = 0,
                        feedbackKind = AnswerFeedbackKind.NONE,
                    ),
                    autoSpeakEnabled = false,
                    speechRate = 0.9f,
                    ttsManager = null,
                    onSubmitChoice = { submittedChoice = it },
                    onSubmitText = {},
                    onSubmitMatchComplete = {},
                    onSubmitSpeechCandidates = {},
                    onSkipSpeaking = {},
                    onNextOrFinish = {},
                    onExitConfirmed = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("option_0").performClick()
        composeRule.onNodeWithTag("lesson_check_button").performClick()
        assertEquals(mcq.options.first(), submittedChoice)
    }

    @Test
    fun `lesson screen allows skipping speaking question`() {
        val lessons = LessonJsonLoader(context).loadLessons()
        val speak = lessons.first().questions.first { it.type == QuestionType.SPEAK }
        var skipped = false

        composeRule.setContent {
            TalkVibeTheme {
                LessonScreen(
                    session = LessonSessionState(
                        titleHi = "अभिवादन",
                        lessonId = "greetings",
                        isMistakeRevision = false,
                        questions = listOf(speak),
                        currentIndex = 0,
                        feedbackKind = AnswerFeedbackKind.NONE,
                    ),
                    autoSpeakEnabled = false,
                    speechRate = 0.9f,
                    ttsManager = null,
                    onSubmitChoice = {},
                    onSubmitText = {},
                    onSubmitMatchComplete = {},
                    onSubmitSpeechCandidates = {},
                    onSkipSpeaking = { skipped = true },
                    onNextOrFinish = {},
                    onExitConfirmed = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("skip_speaking_button").performScrollTo().performClick()
        assertTrue(skipped)
    }

    @Test
    fun `result screen shows score and next lesson button`() {
        composeRule.setContent {
            TalkVibeTheme {
                ResultScreen(
                    result = LessonCompletionResult(
                        lessonId = "greetings",
                        scorePercent = 80,
                        correctCount = 8,
                        totalCount = 10,
                        xpEarned = 50,
                        passed = true,
                        newlyUnlockedLessonTitle = "अपना परिचय",
                    ),
                    wrongCount = 2,
                    nextLessonId = "self_intro",
                    onOpenNextLesson = {},
                    onRetryLesson = {},
                    onReviewMistakes = {},
                    onGoHome = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("result_next_lesson_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("result_review_mistakes_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `mistakes screen shows practice button for saved mistakes`() {
        val lessons = LessonJsonLoader(context).loadLessons()
        val sampleQ = lessons.first().questions.first()
        composeRule.setContent {
            TalkVibeTheme {
                MistakesScreen(
                    mistakes = listOf(
                        MistakeEntity(questionId = sampleQ.id, lessonId = "greetings", missCount = 2)
                    ),
                    questionLookup = { sampleQ },
                    onStartRevision = {},
                    onRemoveMistake = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mistakes_practice_button").assertIsDisplayed()
    }

    @Test
    fun `profile screen renders user details and delete action`() {
        composeRule.setContent {
            TalkVibeTheme {
                ProfileScreen(
                    profile = UserProfileEntity(displayName = "रिया", totalXp = 250, streakDays = 5),
                    completedLessons = 3,
                    totalLessons = 10,
                    isCloudSignedIn = false,
                    userEmail = null,
                    syncStatus = SyncStatus.OFFLINE,
                    onUpdateName = {},
                    onUpdateAvatar = {},
                    onSyncNow = {},
                    onLinkGoogle = {},
                    onLogout = {},
                    onDeleteAccountConfirmed = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("रिया").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_delete_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `settings screen renders toggles and privacy link`() {
        composeRule.setContent {
            TalkVibeTheme {
                SettingsScreen(
                    profile = UserProfileEntity(),
                    onToggleSound = {},
                    onSelectSpeed = {},
                    onSelectDailyGoal = {},
                    onToggleDarkMode = {},
                    onOpenPrivacyPolicy = {},
                    onResetProgressConfirmed = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_sound_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_privacy_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `profile screen shows reauth prompt when deleting google account`() {
        composeRule.setContent {
            TalkVibeTheme {
                ProfileScreen(
                    profile = UserProfileEntity(displayName = "आरव", totalXp = 300, streakDays = 7),
                    completedLessons = 4,
                    totalLessons = 10,
                    isCloudSignedIn = true,
                    userEmail = "aarav@example.com",
                    syncStatus = SyncStatus.SYNCED,
                    onUpdateName = {},
                    onUpdateAvatar = {},
                    onSyncNow = {},
                    onLinkGoogle = {},
                    onLogout = {},
                    onDeleteAccountConfirmed = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_delete_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Google से पुष्टि करें और हटाएँ").assertIsDisplayed()
    }

    @Test
    fun `privacy policy screen renders back button`() {
        composeRule.setContent {
            TalkVibeTheme {
                PrivacyPolicyScreen(onBack = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("privacy_back_button").assertIsDisplayed()
    }
}

