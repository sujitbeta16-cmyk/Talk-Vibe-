package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.audio.SpeechInputHelper
import com.example.audio.SpeechState
import com.example.audio.TtsManager
import com.example.data.Question
import com.example.data.QuestionType
import com.example.ui.AnswerFeedbackKind
import com.example.ui.LessonSessionState
import com.example.ui.components.PrimaryVibeButton
import com.example.ui.theme.ErrorBerry
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.NunitoFontFamily
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen

@Composable
fun LessonScreen(
    session: LessonSessionState,
    autoSpeakEnabled: Boolean,
    speechRate: Float,
    ttsManager: TtsManager?,
    onSubmitChoice: (String) -> Unit,
    onSubmitText: (String) -> Unit,
    onSubmitMatchComplete: (Int) -> Unit,
    onSubmitSpeechCandidates: (List<String>) -> Unit,
    onSkipSpeaking: () -> Unit,
    onNextOrFinish: () -> Unit,
    onExitConfirmed: () -> Unit,
) {
    val context = LocalContext.current
    val question = session.currentQuestion ?: return
    val speechHelper = remember(context) { SpeechInputHelper(context) }

    var showExitDialog by remember { mutableStateOf(false) }
    var selectedOption by remember(question.id) { mutableStateOf<String?>(null) }
    var typedAnswer by remember(question.id) { mutableStateOf("") }
    var speechState by remember(question.id) { mutableStateOf<SpeechState>(SpeechState.Idle) }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            speechHelper.startListening { newState ->
                speechState = newState
                if (newState is SpeechState.Result) {
                    onSubmitSpeechCandidates(newState.candidates)
                }
            }
        } else {
            speechState = SpeechState.Error("माइक अनुमति नहीं मिली। आप इस सवाल को छोड़ सकते हैं।")
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            speechHelper.stopListening()
            ttsManager?.stop()
        }
    }

    // Auto-speak for listen and speak prompts (and gently when enabled)
    LaunchedEffect(question.id) {
        speechHelper.stopListening()
        speechState = SpeechState.Idle
        if (autoSpeakEnabled && question.speechText != null &&
            (question.type == QuestionType.LISTEN || question.type == QuestionType.SPEAK)
        ) {
            ttsManager?.speak(question.speechText, speechRate)
        }
    }

    BackHandler {
        showExitDialog = true
    }

    val animatedProgress by animateFloatAsState(
        targetValue = session.progressFraction,
        animationSpec = tween(350),
        label = "lesson_progress",
    )

    val typeLabel = when (question.type) {
        QuestionType.MCQ -> stringResource(R.string.type_mcq)
        QuestionType.MATCH -> stringResource(R.string.type_match)
        QuestionType.TRANSLATE -> stringResource(R.string.type_translate)
        QuestionType.FILL -> stringResource(R.string.type_fill)
        QuestionType.LISTEN -> stringResource(R.string.type_listen)
        QuestionType.SPEAK -> stringResource(R.string.type_speak)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Top Bar with Close + Progress
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { showExitDialog = true },
                modifier = Modifier.testTag("lesson_close_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "पाठ बंद करें",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50)),
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = "${session.currentIndex + 1}/${session.questions.size}",
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = NunitoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 10.dp),
            )
        }

        // Scrollable Question Content
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = typeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                Text(
                    text = session.titleHi,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = question.promptHi,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )

            // Audio playback helper card for LISTEN / SPEAK / optional hint audio
            if (question.speechText != null &&
                (question.type == QuestionType.LISTEN || question.type == QuestionType.SPEAK)
            ) {
                AudioPromptCard(
                    showSentence = question.type == QuestionType.SPEAK,
                    sentence = question.speechText,
                    onPlayNormal = { ttsManager?.speak(question.speechText, speechRate) },
                    onPlaySlow = { ttsManager?.speak(question.speechText, (speechRate - 0.25f).coerceAtLeast(0.55f)) },
                )
            }

            // Question Body by Type
            when (question.type) {
                QuestionType.MCQ, QuestionType.FILL -> {
                    if (question.sentenceTemplate != null) {
                        val preview = question.sentenceTemplate.replace("____", selectedOption ?: "______")
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = preview,
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = NunitoFontFamily),
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(18.dp),
                            )
                        }
                    }
                    question.options.forEachIndexed { idx, opt ->
                        val isSelected = selectedOption == opt
                        val isAnswered = session.feedbackKind != AnswerFeedbackKind.NONE
                        val isCorrectOption = opt.equals(question.answer, ignoreCase = true)
                        val borderColor = when {
                            isAnswered && isCorrectOption -> SuccessGreen
                            isAnswered && isSelected && !isCorrectOption -> ErrorBerry
                            isSelected -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }
                        val bgColor = when {
                            isAnswered && isCorrectOption -> SuccessContainer
                            isAnswered && isSelected && !isCorrectOption -> ErrorContainer
                            isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            else -> MaterialTheme.colorScheme.surface
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = bgColor,
                            border = BorderStroke(if (isSelected || (isAnswered && isCorrectOption)) 2.dp else 1.2.dp, borderColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable(enabled = !isAnswered) {
                                    selectedOption = opt
                                    if (question.type == QuestionType.MCQ) {
                                        ttsManager?.speak(opt, speechRate)
                                    }
                                }
                                .testTag("option_$idx"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = opt,
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = NunitoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                if (isAnswered && isCorrectOption) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "सही उत्तर",
                                        tint = SuccessGreen,
                                    )
                                } else if (isAnswered && isSelected && !isCorrectOption) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = "गलत उत्तर",
                                        tint = ErrorBerry,
                                    )
                                }
                            }
                        }
                    }
                }

                QuestionType.TRANSLATE, QuestionType.LISTEN -> {
                    OutlinedTextField(
                        value = typedAnswer,
                        onValueChange = { typedAnswer = it },
                        enabled = session.feedbackKind == AnswerFeedbackKind.NONE,
                        label = { Text(stringResource(R.string.lesson_input_hint)) },
                        singleLine = false,
                        minLines = 2,
                        shape = RoundedCornerShape(20.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (typedAnswer.isNotBlank()) onSubmitText(typedAnswer)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lesson_text_input"),
                    )
                }

                QuestionType.MATCH -> {
                    MatchPairsBoard(
                        question = question,
                        enabled = session.feedbackKind == AnswerFeedbackKind.NONE,
                        onAllMatched = onSubmitMatchComplete,
                        onSpeakEnglish = { ttsManager?.speak(it, speechRate) },
                    )
                }

                QuestionType.SPEAK -> {
                    SpeakPromptSection(
                        speechAvailable = speechHelper.isAvailable(),
                        hasMicPermission = hasMicPermission,
                        speechState = speechState,
                        enabled = session.feedbackKind == AnswerFeedbackKind.NONE,
                        onTapMic = {
                            if (speechState is SpeechState.Listening) {
                                speechHelper.stopListening()
                                speechState = SpeechState.Idle
                            } else if (!hasMicPermission) {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else {
                                speechHelper.startListening { newState ->
                                    speechState = newState
                                    if (newState is SpeechState.Result) {
                                        onSubmitSpeechCandidates(newState.candidates)
                                    }
                                }
                            }
                        },
                        onSkip = {
                            speechHelper.stopListening()
                            onSkipSpeaking()
                        },
                    )
                }
            }

            // Helpful Hindi Hint
            if (question.hintHi != null && session.feedbackKind == AnswerFeedbackKind.NONE) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lightbulb,
                            contentDescription = "संकेत",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "संकेत: ${question.hintHi}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        // Bottom Feedback / Action Bar
        AnimatedVisibility(
            visible = session.feedbackKind != AnswerFeedbackKind.NONE,
            enter = fadeIn() + slideInVertically { it / 2 },
        ) {
            val isCorrect = session.feedbackKind == AnswerFeedbackKind.CORRECT
            val isSkipped = session.feedbackKind == AnswerFeedbackKind.SKIPPED
            val bg = when {
                isCorrect -> SuccessContainer
                isSkipped -> MaterialTheme.colorScheme.secondaryContainer
                else -> ErrorContainer
            }
            val fg = when {
                isCorrect -> SuccessGreen
                isSkipped -> MaterialTheme.colorScheme.onSecondaryContainer
                else -> ErrorBerry
            }
            Surface(
                color = bg,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(26.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = when {
                                isCorrect -> stringResource(R.string.lesson_feedback_correct)
                                isSkipped -> stringResource(R.string.lesson_feedback_skipped)
                                else -> stringResource(R.string.lesson_feedback_wrong)
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = fg,
                        )
                    }
                    if (!isCorrect && session.feedbackDetail.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = session.feedbackDetail,
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = NunitoFontFamily),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    PrimaryVibeButton(
                        text = if (session.isLastQuestion) {
                            stringResource(R.string.lesson_finish_button)
                        } else {
                            stringResource(R.string.lesson_next_button)
                        },
                        containerColor = if (isCorrect) SuccessGreen else MaterialTheme.colorScheme.primary,
                        onClick = onNextOrFinish,
                        modifier = Modifier.testTag("lesson_next_button"),
                    )
                }
            }
        }

        if (session.feedbackKind == AnswerFeedbackKind.NONE &&
            question.type != QuestionType.MATCH &&
            question.type != QuestionType.SPEAK
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
            ) {
                Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                    val canCheck = when (question.type) {
                        QuestionType.MCQ, QuestionType.FILL -> selectedOption != null
                        QuestionType.TRANSLATE, QuestionType.LISTEN -> typedAnswer.isNotBlank()
                        else -> false
                    }
                    PrimaryVibeButton(
                        text = stringResource(R.string.lesson_check_button),
                        enabled = canCheck,
                        onClick = {
                            when (question.type) {
                                QuestionType.MCQ, QuestionType.FILL -> selectedOption?.let(onSubmitChoice)
                                QuestionType.TRANSLATE, QuestionType.LISTEN -> onSubmitText(typedAnswer)
                                else -> Unit
                            }
                        },
                        modifier = Modifier.testTag("lesson_check_button"),
                    )
                }
            }
        }
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text(stringResource(R.string.lesson_exit_title)) },
            text = { Text(stringResource(R.string.lesson_exit_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExitDialog = false
                        onExitConfirmed()
                    },
                ) {
                    Text(stringResource(R.string.lesson_exit_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) {
                    Text(stringResource(R.string.lesson_exit_stay))
                }
            },
        )
    }
}

@Composable
private fun AudioPromptCard(
    showSentence: Boolean,
    sentence: String,
    onPlayNormal: () -> Unit,
    onPlaySlow: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (showSentence) {
                Text(
                    text = sentence,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = NunitoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onPlayNormal,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("tts_listen_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.lesson_listen_button))
                }
                OutlinedButton(
                    onClick = onPlaySlow,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("tts_slow_button"),
                ) {
                    Icon(Icons.Rounded.SlowMotionVideo, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.lesson_listen_slow))
                }
            }
        }
    }
}

@Composable
private fun MatchPairsBoard(
    question: Question,
    enabled: Boolean,
    onAllMatched: (Int) -> Unit,
    onSpeakEnglish: (String) -> Unit,
) {
    val hindiItems = remember(question.id) { question.pairs.map { it.hi } }
    val englishItems = remember(question.id) { question.pairs.map { it.en }.shuffled() }
    val answerMap = remember(question.id) { question.pairs.associate { it.hi to it.en } }

    var selectedHi by remember(question.id) { mutableStateOf<String?>(null) }
    var selectedEn by remember(question.id) { mutableStateOf<String?>(null) }
    val matchedHi = remember(question.id) { mutableStateListOf<String>() }
    val matchedEn = remember(question.id) { mutableStateListOf<String>() }
    var mistakesMade by remember(question.id) { mutableIntStateOf(0) }
    var wrongFlash by remember(question.id) { mutableStateOf(false) }

    LaunchedEffect(selectedHi, selectedEn) {
        val hi = selectedHi
        val en = selectedEn
        if (hi != null && en != null) {
            if (answerMap[hi] == en) {
                matchedHi.add(hi)
                matchedEn.add(en)
                wrongFlash = false
                if (matchedHi.size == question.pairs.size) {
                    onAllMatched(mistakesMade)
                }
            } else {
                mistakesMade += 1
                wrongFlash = true
            }
            selectedHi = null
            selectedEn = null
        }
    }

    Text(
        text = stringResource(R.string.lesson_match_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (wrongFlash) {
        Text(
            text = "सही जोड़ी नहीं थी — फिर से कोशिश करें!",
            style = MaterialTheme.typography.labelMedium,
            color = ErrorBerry,
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            hindiItems.forEach { hi ->
                val isMatched = hi in matchedHi
                val isSelected = selectedHi == hi
                MatchTile(
                    text = hi,
                    isHindi = true,
                    isMatched = isMatched,
                    isSelected = isSelected,
                    enabled = enabled && !isMatched,
                    onClick = {
                        wrongFlash = false
                        selectedHi = hi
                    },
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            englishItems.forEach { en ->
                val isMatched = en in matchedEn
                val isSelected = selectedEn == en
                MatchTile(
                    text = en,
                    isHindi = false,
                    isMatched = isMatched,
                    isSelected = isSelected,
                    enabled = enabled && !isMatched,
                    onClick = {
                        wrongFlash = false
                        onSpeakEnglish(en)
                        selectedEn = en
                    },
                )
            }
        }
    }
}

@Composable
private fun MatchTile(
    text: String,
    isHindi: Boolean,
    isMatched: Boolean,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val bg = when {
        isMatched -> SuccessContainer
        isSelected -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val border = when {
        isMatched -> SuccessGreen
        isSelected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = BorderStroke(if (isSelected || isMatched) 2.dp else 1.2.dp, border),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = if (isHindi) {
                    MaterialTheme.typography.titleSmall
                } else {
                    MaterialTheme.typography.titleSmall.copy(fontFamily = NunitoFontFamily)
                },
                color = if (isMatched) SuccessGreen else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SpeakPromptSection(
    speechAvailable: Boolean,
    hasMicPermission: Boolean,
    speechState: SpeechState,
    enabled: Boolean,
    onTapMic: () -> Unit,
    onSkip: () -> Unit,
) {
    val isListening = speechState is SpeechState.Listening
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!speechAvailable) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.lesson_speak_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(14.dp),
                )
            }
        } else if (!hasMicPermission) {
            Text(
                text = stringResource(R.string.lesson_speak_permission_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        if (speechAvailable) {
            Surface(
                shape = CircleShape,
                color = if (isListening) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .clickable(enabled = enabled, onClick = onTapMic)
                    .testTag("speak_mic_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = stringResource(R.string.lesson_speak_button),
                        tint = Color.White,
                        modifier = Modifier.size(38.dp),
                    )
                }
            }
            Text(
                text = when {
                    isListening -> stringResource(R.string.lesson_speak_listening)
                    !hasMicPermission -> stringResource(R.string.lesson_speak_permission_btn)
                    else -> stringResource(R.string.lesson_speak_button)
                },
                style = MaterialTheme.typography.labelLarge,
                color = if (isListening) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
            )
        }

        when (speechState) {
            is SpeechState.Result -> {
                Text(
                    text = stringResource(R.string.lesson_speak_heard, speechState.candidates.firstOrNull().orEmpty()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
            }
            is SpeechState.Error -> {
                Text(
                    text = speechState.messageHi,
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorBerry,
                    textAlign = TextAlign.Center,
                )
            }
            else -> Unit
        }

        OutlinedButton(
            onClick = onSkip,
            enabled = enabled,
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("skip_speaking_button"),
        ) {
            Text(stringResource(R.string.lesson_skip_speak))
        }
    }
}
