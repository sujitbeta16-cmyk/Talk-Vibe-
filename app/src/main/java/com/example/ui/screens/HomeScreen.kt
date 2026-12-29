package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Lesson
import com.example.data.SyncStatus
import com.example.data.TalkVibeRepository
import com.example.data.local.LessonProgressEntity
import com.example.data.local.UserProfileEntity
import com.example.ui.components.AvatarBadge
import com.example.ui.components.StarRow
import com.example.ui.components.StreakPill
import com.example.ui.components.SyncBadge
import com.example.ui.components.XpPill
import com.example.ui.components.lessonIcon
import com.example.ui.theme.LockedSlate
import com.example.ui.theme.NunitoFontFamily
import com.example.ui.theme.SuccessGreen

@Composable
fun HomeScreen(
    profile: UserProfileEntity,
    lessons: List<Lesson>,
    progressMap: Map<String, LessonProgressEntity>,
    syncStatus: SyncStatus,
    isLessonUnlocked: (Int) -> Boolean,
    onLessonClick: (Lesson) -> Unit,
    onProfileClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = TalkVibeRepository.todayIso()
    val todayXp = if (profile.todayDate == today) profile.todayXp else 0
    val goalProgress by animateFloatAsState(
        targetValue = (todayXp.toFloat() / profile.dailyGoalXp.coerceAtLeast(10).toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(500),
        label = "goal_progress",
    )
    val completedCount = progressMap.values.count { it.passed }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AvatarBadge(
                                avatarId = profile.avatarId,
                                size = 54.dp,
                                onClick = onProfileClick,
                                modifier = Modifier.testTag("home_avatar_button"),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.home_greeting, profile.displayName),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.home_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            SyncBadge(
                                label = when (syncStatus) {
                                    SyncStatus.SYNCED -> stringResource(R.string.home_sync_synced)
                                    SyncStatus.SYNCING -> stringResource(R.string.home_sync_syncing)
                                    else -> stringResource(R.string.home_sync_offline)
                                },
                                isSynced = syncStatus == SyncStatus.SYNCED,
                                isSyncing = syncStatus == SyncStatus.SYNCING,
                            )
                        }

                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            XpPill(xp = profile.totalXp)
                            StreakPill(streakDays = profile.streakDays)
                            Spacer(Modifier.weight(1f))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "$completedCount / ${lessons.size} पूरे",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.home_daily_goal, todayXp, profile.dailyGoalXp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${(goalProgress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = NunitoFontFamily),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { goalProgress },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(50)),
                        )
                    }
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.home_path_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            itemsIndexed(lessons, key = { _, lesson -> lesson.id }) { index, lesson ->
                val progress = progressMap[lesson.id]
                val unlocked = isLessonUnlocked(lesson.order)
                val alignRight = index % 2 == 1
                LessonPathNodeRow(
                    lesson = lesson,
                    progress = progress,
                    unlocked = unlocked,
                    alignNodeRight = alignRight,
                    showConnectorBelow = index < lessons.lastIndex,
                    nextNodeRight = (index + 1) % 2 == 1,
                    onClick = { if (unlocked) onLessonClick(lesson) },
                )
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun LessonPathNodeRow(
    lesson: Lesson,
    progress: LessonProgressEntity?,
    unlocked: Boolean,
    alignNodeRight: Boolean,
    showConnectorBelow: Boolean,
    nextNodeRight: Boolean,
    onClick: () -> Unit,
) {
    val passed = progress?.passed == true
    val nodeBgColor = when {
        passed -> SuccessGreen
        unlocked -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val nodeFgColor = when {
        passed || unlocked -> Color.White
        else -> LockedSlate
    }
    val connectorColor = if (passed) {
        SuccessGreen.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        if (showConnectorBelow) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .align(Alignment.BottomCenter)
                    .offset(y = 26.dp),
            ) {
                val startX = if (alignNodeRight) size.width - 42.dp.toPx() else 42.dp.toPx()
                val endX = if (nextNodeRight) size.width - 42.dp.toPx() else 42.dp.toPx()
                drawLine(
                    color = connectorColor,
                    start = Offset(startX, 0f),
                    end = Offset(endX, size.height),
                    strokeWidth = 6.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 12f), 0f),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("lesson_card_${lesson.id}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!alignNodeRight) {
                LessonCircleNode(
                    order = lesson.order,
                    iconKey = lesson.iconKey,
                    bgColor = nodeBgColor,
                    fgColor = nodeFgColor,
                    unlocked = unlocked,
                    passed = passed,
                    onClick = onClick,
                )
            }

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (unlocked) {
                        MaterialTheme.colorScheme.surface
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f)
                    },
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = if (unlocked) 2.5.dp else 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .border(
                        width = if (unlocked && !passed) 1.5.dp else 0.dp,
                        color = if (unlocked && !passed) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else Color.Transparent,
                        shape = RoundedCornerShape(22.dp),
                    )
                    .clickable(enabled = unlocked, onClick = onClick),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${lesson.order}. ${lesson.titleHi}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (passed) {
                            StarRow(stars = progress.stars, iconSize = 16.dp)
                        } else if (!unlocked) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "बंद पाठ",
                                tint = LockedSlate,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Text(
                                    text = "+${lesson.xpReward} XP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = lesson.titleEn,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = NunitoFontFamily),
                        color = if (unlocked) MaterialTheme.colorScheme.primary else LockedSlate,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (unlocked) lesson.descriptionHi else stringResource(R.string.home_lesson_locked_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (unlocked) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (progress != null && progress.attempts > 0) {
                                    stringResource(R.string.home_lesson_best_score, progress.bestScorePercent)
                                } else {
                                    "10 सवाल"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (passed) SuccessGreen.copy(alpha = 0.14f) else MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = if (passed) Icons.Rounded.Replay else Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = if (passed) SuccessGreen else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (passed) stringResource(R.string.home_lesson_replay) else stringResource(R.string.home_lesson_start),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (passed) SuccessGreen else MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (alignNodeRight) {
                LessonCircleNode(
                    order = lesson.order,
                    iconKey = lesson.iconKey,
                    bgColor = nodeBgColor,
                    fgColor = nodeFgColor,
                    unlocked = unlocked,
                    passed = passed,
                    onClick = onClick,
                )
            }
        }
    }
}

@Composable
private fun LessonCircleNode(
    order: Int,
    iconKey: String,
    bgColor: Color,
    fgColor: Color,
    unlocked: Boolean,
    passed: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = bgColor,
        shadowElevation = if (unlocked) 4.dp else 0.dp,
        modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .border(
                width = 3.dp,
                color = if (passed) Color(0xFFD8F5E5) else Color.White,
                shape = CircleShape,
            )
            .clickable(enabled = unlocked, onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (unlocked) lessonIcon(iconKey) else Icons.Rounded.Lock,
                contentDescription = "पाठ $order",
                tint = fgColor,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}
