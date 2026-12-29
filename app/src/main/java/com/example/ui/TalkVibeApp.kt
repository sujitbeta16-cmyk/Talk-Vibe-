package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.audio.TtsManager
import com.example.auth.ReauthResult
import com.example.auth.attemptAutoSignIn
import com.example.auth.deleteAuthAccountSafely
import com.example.auth.getFirestoreDatabaseId
import com.example.auth.isFirebaseConfigured
import com.example.auth.onGoogleSignInClicked
import com.example.auth.reauthenticateWithGoogle
import com.example.auth.signOutCleanly
import com.example.data.LessonJsonLoader
import com.example.data.TalkVibeRepository
import com.example.data.local.TalkVibeDatabase
import com.example.data.remote.FirestoreSyncRepository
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
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

const val ROUTE_SPLASH = "splash"
const val ROUTE_LOGIN = "login"
const val ROUTE_HOME = "home"
const val ROUTE_MISTAKES = "mistakes"
const val ROUTE_PROFILE = "profile"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_LESSON = "lesson"
const val ROUTE_RESULT = "result"
const val ROUTE_PRIVACY = "privacy"

private data class MainTab(
    val route: String,
    val labelRes: Int,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector,
    val tag: String,
)

private val MainTabs = listOf(
    MainTab(ROUTE_HOME, R.string.nav_home, Icons.Rounded.AutoStories, Icons.Outlined.AutoStories, "tab_home"),
    MainTab(ROUTE_MISTAKES, R.string.nav_mistakes, Icons.Rounded.Replay, Icons.Outlined.Replay, "tab_mistakes"),
    MainTab(ROUTE_PROFILE, R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person, "tab_profile"),
    MainTab(ROUTE_SETTINGS, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "tab_settings"),
)

@Composable
fun TalkVibeAppRoot(
    skipSplashForTest: Boolean = false,
    initialGuestModeForTest: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val firebaseAvailable = remember(context) { isFirebaseConfigured(context) }

    val authInstance: FirebaseAuth? = remember(firebaseAvailable) {
        if (firebaseAvailable) {
            try {
                Firebase.auth
            } catch (_: Exception) {
                null
            }
        } else null
    }

    var currentUser by remember { mutableStateOf<FirebaseUser?>(authInstance?.currentUser) }
    var guestMode by remember { mutableStateOf(initialGuestModeForTest) }
    var splashDone by remember { mutableStateOf(skipSplashForTest) }
    var isSigningIn by remember { mutableStateOf(false) }
    var loginError by remember { mutableStateOf<String?>(null) }

    val credentialManager = remember(context) {
        try {
            CredentialManager.create(context)
        } catch (_: Exception) {
            null
        }
    }

    DisposableEffect(authInstance) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        authInstance?.addAuthStateListener(listener)
        onDispose {
            authInstance?.removeAuthStateListener(listener)
        }
    }

    // Attempt silent auto sign-in when Firebase is available and splash finishes
    LaunchedEffect(splashDone, authInstance) {
        if (splashDone && authInstance != null && currentUser == null && !guestMode && credentialManager != null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { user ->
                    currentUser = user
                    guestMode = false
                },
                onUnauthenticated = {},
                scope = scope,
            )
        }
    }

    val ttsManager = remember(context) { TtsManager(context) }
    DisposableEffect(ttsManager) {
        onDispose { ttsManager.shutdown() }
    }

    val sessionKey = currentUser?.uid ?: if (guestMode) "guest_offline" else "unauthenticated"
    val isAuthenticatedOrGuest = currentUser != null || guestMode

    if (!splashDone) {
        TalkVibeTheme {
            SplashScreen(onFinished = { splashDone = true })
        }
        return
    }

    if (!isAuthenticatedOrGuest) {
        TalkVibeTheme {
            val loginNav = rememberNavController()
            NavHost(navController = loginNav, startDestination = ROUTE_LOGIN) {
                composable(ROUTE_LOGIN) {
                    LoginScreen(
                        isSigningIn = isSigningIn,
                        errorMessage = loginError,
                        showGoogleSignIn = firebaseAvailable,
                        onGoogleSignIn = {
                            if (credentialManager == null || authInstance == null) {
                                loginError = "Google साइन इन उपलब्ध नहीं है। कृपया मेहमान मोड चुनें।"
                                return@LoginScreen
                            }
                            isSigningIn = true
                            loginError = null
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = { user ->
                                    isSigningIn = false
                                    currentUser = user
                                    guestMode = false
                                },
                                onAuthError = { msg ->
                                    isSigningIn = false
                                    loginError = msg
                                },
                                onAuthCancelled = {
                                    isSigningIn = false
                                    loginError = "साइन इन रद्द कर दिया गया।"
                                },
                                scope = scope,
                            )
                        },
                        onContinueAsGuest = {
                            loginError = null
                            guestMode = true
                        },
                        onOpenPrivacyPolicy = {
                            loginNav.navigate(ROUTE_PRIVACY)
                        },
                    )
                }
                composable(ROUTE_PRIVACY) {
                    PrivacyPolicyScreen(onBack = { loginNav.popBackStack() })
                }
            }
        }
        return
    }

    // Key entire signed-in/guest workspace by uid / guest key so switching accounts recreates ViewModel cleanly
    key(sessionKey) {
        val isCloudUser = currentUser != null
        val displayFallback = currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "दोस्त"
        val userEmail = currentUser?.email

        val viewModel: TalkVibeViewModel = viewModel(
            key = sessionKey,
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY])
                    val db = TalkVibeDatabase.getInstance(app)
                    val lessons = LessonJsonLoader(app).loadLessons()
                    val remote = if (isCloudUser) {
                        try {
                            val databaseId = getFirestoreDatabaseId(app)
                            if (databaseId != null) {
                                FirestoreSyncRepository(FirebaseFirestore.getInstance(databaseId))
                            } else null
                        } catch (_: Exception) {
                            null
                        }
                    } else null
                    val repo = TalkVibeRepository(db, remote, lessons)
                    TalkVibeViewModel(
                        repository = repo,
                        isCloudSignedIn = isCloudUser && remote != null,
                        initialDisplayName = displayFallback,
                    )
                }
            },
        )

        val profile by viewModel.profile.collectAsStateWithLifecycle()
        val progressMap by viewModel.lessonProgress.collectAsStateWithLifecycle()
        val mistakes by viewModel.mistakes.collectAsStateWithLifecycle()
        val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
        val session by viewModel.session.collectAsStateWithLifecycle()
        val lastResult by viewModel.lastResult.collectAsStateWithLifecycle()
        val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

        val snackbarHostState = remember { SnackbarHostState() }
        var isDeletingAccount by remember { mutableStateOf(false) }
        LaunchedEffect(statusMessage) {
            val msg = statusMessage ?: return@LaunchedEffect
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }

        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_HOME
        val showChrome = currentRoute in MainTabs.map { it.route }

        TalkVibeTheme(darkTheme = profile.darkMode) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Row(modifier = Modifier.fillMaxSize()) {
                    if (showChrome && useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            MainTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(ROUTE_HOME) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        TabIconWithBadge(tab, selected, mistakes.size)
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.tag),
                                )
                            }
                        }
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f),
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (showChrome && !useRail) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                ) {
                                    MainTabs.forEach { tab ->
                                        val selected = currentRoute == tab.route
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = {
                                                navController.navigate(tab.route) {
                                                    popUpTo(ROUTE_HOME) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            icon = {
                                                TabIconWithBadge(tab, selected, mistakes.size)
                                            },
                                            label = { Text(stringResource(tab.labelRes)) },
                                            modifier = Modifier.testTag(tab.tag),
                                        )
                                    }
                                }
                            }
                        },
                    ) { innerPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_HOME,
                            modifier = Modifier.padding(innerPadding),
                        ) {
                            composable(ROUTE_HOME) {
                                HomeScreen(
                                    profile = profile,
                                    lessons = viewModel.lessons,
                                    progressMap = progressMap,
                                    syncStatus = syncStatus,
                                    isLessonUnlocked = { order -> viewModel.isLessonUnlocked(order, progressMap) },
                                    onLessonClick = { lesson ->
                                        if (viewModel.startLesson(lesson.id)) {
                                            navController.navigate(ROUTE_LESSON)
                                        }
                                    },
                                    onProfileClick = {
                                        navController.navigate(ROUTE_PROFILE) {
                                            launchSingleTop = true
                                        }
                                    },
                                )
                            }
                            composable(ROUTE_MISTAKES) {
                                MistakesScreen(
                                    mistakes = mistakes,
                                    questionLookup = viewModel::getQuestionById,
                                    onStartRevision = { list ->
                                        if (viewModel.startMistakeRevision(list)) {
                                            navController.navigate(ROUTE_LESSON)
                                        }
                                    },
                                    onRemoveMistake = viewModel::removeMistake,
                                )
                            }
                            composable(ROUTE_PROFILE) {
                                ProfileScreen(
                                    profile = profile,
                                    completedLessons = progressMap.values.count { it.passed },
                                    totalLessons = viewModel.lessons.size,
                                    isCloudSignedIn = viewModel.isCloudSignedIn,
                                    userEmail = userEmail,
                                    syncStatus = syncStatus,
                                    onUpdateName = viewModel::updateDisplayName,
                                    onUpdateAvatar = viewModel::updateAvatar,
                                    onSyncNow = viewModel::triggerCloudSync,
                                    onLinkGoogle = {
                                        if (credentialManager != null && authInstance != null) {
                                            onGoogleSignInClicked(
                                                context = context,
                                                credentialManager = credentialManager,
                                                onAuthSuccess = { user ->
                                                    currentUser = user
                                                    guestMode = false
                                                },
                                                onAuthError = { msg ->
                                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                                },
                                                onAuthCancelled = {},
                                                scope = scope,
                                            )
                                        } else {
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Google साइन इन उपलब्ध नहीं है।")
                                            }
                                        }
                                    },
                                    onLogout = {
                                        scope.launch {
                                            if (isCloudUser && credentialManager != null) {
                                                signOutCleanly(credentialManager)
                                            }
                                            currentUser = null
                                            guestMode = false
                                        }
                                    },
                                    isDeleting = isDeletingAccount,
                                    showGoogleLink = firebaseAvailable,
                                    onDeleteAccountConfirmed = {
                                        val user = currentUser
                                        scope.launch {
                                            isDeletingAccount = true
                                            try {
                                                if (isCloudUser && user != null) {
                                                    if (credentialManager == null) {
                                                        snackbarHostState.showSnackbar("Google पुष्टि उपलब्ध नहीं है।")
                                                        return@launch
                                                    }
                                                    when (val reauth = reauthenticateWithGoogle(context, credentialManager, user)) {
                                                        ReauthResult.Success -> {
                                                            // Wipe cloud + local records while authenticated, then delete Firebase Auth user.
                                                            viewModel.wipeDataForDeleteAccount()
                                                            val authDelete = deleteAuthAccountSafely()
                                                            if (authDelete.isFailure) {
                                                                snackbarHostState.showSnackbar(
                                                                    context.getString(R.string.profile_delete_failed)
                                                                )
                                                                return@launch
                                                            }
                                                            signOutCleanly(credentialManager)
                                                            currentUser = null
                                                            guestMode = false
                                                        }
                                                        ReauthResult.Cancelled -> {
                                                            snackbarHostState.showSnackbar(
                                                                context.getString(R.string.profile_delete_cancelled)
                                                            )
                                                        }
                                                        is ReauthResult.Error -> {
                                                            snackbarHostState.showSnackbar(reauth.message)
                                                        }
                                                    }
                                                } else {
                                                    viewModel.wipeDataForDeleteAccount()
                                                    currentUser = null
                                                    guestMode = false
                                                }
                                            } finally {
                                                isDeletingAccount = false
                                            }
                                        }
                                    },
                                )
                            }
                            composable(ROUTE_SETTINGS) {
                                SettingsScreen(
                                    profile = profile,
                                    onToggleSound = viewModel::updateSoundEnabled,
                                    onSelectSpeed = viewModel::updateSpeechRate,
                                    onSelectDailyGoal = viewModel::updateDailyGoal,
                                    onToggleDarkMode = viewModel::updateDarkMode,
                                    onOpenPrivacyPolicy = { navController.navigate(ROUTE_PRIVACY) },
                                    onResetProgressConfirmed = viewModel::resetLocalProgress,
                                )
                            }
                            composable(ROUTE_PRIVACY) {
                                PrivacyPolicyScreen(onBack = { navController.popBackStack() })
                            }
                            composable(ROUTE_LESSON) {
                                val activeSession = session
                                if (activeSession != null && !activeSession.isFinished) {
                                    LessonScreen(
                                        session = activeSession,
                                        autoSpeakEnabled = profile.soundEnabled,
                                        speechRate = profile.speechRate,
                                        ttsManager = ttsManager,
                                        onSubmitChoice = viewModel::submitChoiceAnswer,
                                        onSubmitText = viewModel::submitTextAnswer,
                                        onSubmitMatchComplete = viewModel::submitMatchComplete,
                                        onSubmitSpeechCandidates = viewModel::submitSpeechCandidates,
                                        onSkipSpeaking = viewModel::skipSpeakingQuestion,
                                        onNextOrFinish = {
                                            viewModel.advanceOrFinish {
                                                navController.navigate(ROUTE_RESULT) {
                                                    popUpTo(ROUTE_LESSON) { inclusive = true }
                                                }
                                            }
                                        },
                                        onExitConfirmed = {
                                            viewModel.clearSession()
                                            navController.popBackStack(ROUTE_HOME, inclusive = false)
                                        },
                                    )
                                }
                            }
                            composable(ROUTE_RESULT) {
                                val res = lastResult
                                val wrongRun = session?.wrongQuestionsInRun.orEmpty()
                                val nextLesson = res?.lessonId?.let { id ->
                                    val curOrder = viewModel.getLessonById(id)?.order ?: 0
                                    viewModel.lessons.firstOrNull { it.order == curOrder + 1 }
                                }
                                if (res != null) {
                                    ResultScreen(
                                        result = res,
                                        wrongCount = wrongRun.size,
                                        nextLessonId = nextLesson?.id,
                                        onOpenNextLesson = { nextId ->
                                            if (viewModel.startLesson(nextId)) {
                                                navController.navigate(ROUTE_LESSON) {
                                                    popUpTo(ROUTE_RESULT) { inclusive = true }
                                                }
                                            }
                                        },
                                        onRetryLesson = {
                                            if (res.lessonId.isNotEmpty() && viewModel.startLesson(res.lessonId)) {
                                                navController.navigate(ROUTE_LESSON) {
                                                    popUpTo(ROUTE_RESULT) { inclusive = true }
                                                }
                                            }
                                        },
                                        onReviewMistakes = {
                                            viewModel.clearSession()
                                            navController.navigate(ROUTE_MISTAKES) {
                                                popUpTo(ROUTE_HOME) { inclusive = false }
                                            }
                                        },
                                        onGoHome = {
                                            viewModel.clearSession()
                                            navController.popBackStack(ROUTE_HOME, inclusive = false)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIconWithBadge(tab: MainTab, selected: Boolean, mistakeCount: Int) {
    val icon = if (selected) tab.activeIcon else tab.inactiveIcon
    if (tab.route == ROUTE_MISTAKES && mistakeCount > 0) {
        BadgedBox(badge = { Badge { Text(mistakeCount.coerceAtMost(99).toString()) } }) {
            Icon(imageVector = icon, contentDescription = stringResource(tab.labelRes))
        }
    } else {
        Icon(imageVector = icon, contentDescription = stringResource(tab.labelRes))
    }
}
