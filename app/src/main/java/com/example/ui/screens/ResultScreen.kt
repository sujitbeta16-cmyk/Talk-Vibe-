package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LessonCompletionResult
import com.example.ui.components.MascotImage
import com.example.ui.components.PrimaryVibeButton
import com.example.ui.components.StarRow
import com.example.ui.theme.BalooFontFamily
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen

@Composable
fun ResultScreen(
    result: LessonCompletionResult,
    wrongCount: Int,
    nextLessonId: String?,
    onOpenNextLesson: (String) -> Unit,
    onRetryLesson: () -> Unit,
    onReviewMistakes: () -> Unit,
    onGoHome: () -> Unit,
) {
    val stars = when {
        result.scorePercent >= 90 -> 3
        result.scorePercent >= 80 -> 2
        result.passed -> 1
        else -> 0
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            MascotImage(
                drawableRes = R.drawable.img_result_celebration_1798495032680,
                contentDescription = "पाठ पूरा होने की बधाई",
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(28.dp)),
            )

            Spacer(Modifier.height(18.dp))
            StarRow(stars = stars, iconSize = 40.dp)
            Spacer(Modifier.height(10.dp))

            Text(
                text = if (result.passed) {
                    stringResource(R.string.result_passed_title)
                } else {
                    stringResource(R.string.result_retry_title)
                },
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (result.passed) {
                    result.newlyUnlockedLessonTitle?.let {
                        "नया पाठ अनलॉक हुआ: $it"
                    } ?: stringResource(R.string.result_passed_sub)
                } else {
                    stringResource(R.string.result_retry_sub)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ResultStatCard(
                    label = stringResource(R.string.result_score_label),
                    value = "${result.correctCount}/${result.totalCount}",
                    modifier = Modifier.weight(1f),
                )
                ResultStatCard(
                    label = stringResource(R.string.result_accuracy_label),
                    value = "${result.scorePercent}%",
                    modifier = Modifier.weight(1f),
                )
                ResultStatCard(
                    label = stringResource(R.string.result_xp_earned),
                    value = "+${result.xpEarned}",
                    modifier = Modifier.weight(1f),
                )
            }

            if (result.passed && result.newlyUnlockedLessonTitle != null) {
                Spacer(Modifier.height(16.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SuccessContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "बधाई हो! “${result.newlyUnlockedLessonTitle}” अब सीखने के लिए तैयार है।",
                        color = SuccessGreen,
                        style = MaterialTheme.typography.titleSmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            if (result.passed && nextLessonId != null) {
                PrimaryVibeButton(
                    text = stringResource(R.string.result_next_lesson_button),
                    onClick = { onOpenNextLesson(nextLessonId) },
                    modifier = Modifier.testTag("result_next_lesson_button"),
                )
                Spacer(Modifier.height(10.dp))
            } else if (result.lessonId.isNotEmpty()) {
                PrimaryVibeButton(
                    text = stringResource(R.string.result_retry_button),
                    onClick = onRetryLesson,
                    modifier = Modifier.testTag("result_retry_button"),
                )
                Spacer(Modifier.height(10.dp))
            }

            if (wrongCount > 0) {
                OutlinedButton(
                    onClick = onReviewMistakes,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("result_review_mistakes_button"),
                ) {
                    Text(
                        text = stringResource(R.string.result_review_mistakes_button, wrongCount),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Spacer(Modifier.height(10.dp))
            }

            if (result.passed && result.lessonId.isNotEmpty() && nextLessonId != null) {
                OutlinedButton(
                    onClick = onRetryLesson,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                ) {
                    Text(
                        text = stringResource(R.string.result_retry_button),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Spacer(Modifier.height(10.dp))
            }

            OutlinedButton(
                onClick = onGoHome,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("result_home_button"),
            ) {
                Text(
                    text = stringResource(R.string.result_home_button),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun ResultStatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = BalooFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
