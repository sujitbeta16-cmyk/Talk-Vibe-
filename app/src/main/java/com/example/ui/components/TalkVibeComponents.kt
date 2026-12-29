package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Diversity3
import androidx.compose.material.icons.rounded.EmojiNature
import androidx.compose.material.icons.rounded.Filter1
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.BalooFontFamily
import com.example.ui.theme.CoralTertiary
import com.example.ui.theme.MarigoldBright
import com.example.ui.theme.StarGold
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TealPrimary

@Composable
fun MascotImage(
    drawableRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(drawableRes)
    } else {
        null
    }
    AsyncImage(
        model = drawableRes,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = contentScale,
        modifier = modifier,
    )
}

fun lessonIcon(iconKey: String): ImageVector = when (iconKey) {
    "wave" -> Icons.Rounded.WavingHand
    "badge" -> Icons.Rounded.Badge
    "family" -> Icons.Rounded.Diversity3
    "food" -> Icons.Rounded.Restaurant
    "numbers" -> Icons.Rounded.Filter1
    "palette" -> Icons.Rounded.Palette
    "sun" -> Icons.Rounded.WbSunny
    "bag" -> Icons.Rounded.ShoppingBag
    "question" -> Icons.Rounded.HelpOutline
    "chat" -> Icons.AutoMirrored.Rounded.Chat
    else -> Icons.AutoMirrored.Rounded.MenuBook
}

@Composable
fun AvatarBadge(
    avatarId: String,
    size: Dp = 56.dp,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val (bgColor, iconTint, icon) = when (avatarId) {
        "tiger" -> Triple(Color(0xFFFFE5B8), Color(0xFFB55D00), Icons.Rounded.Pets)
        "lotus" -> Triple(Color(0xFFFFD8E4), Color(0xFFB3255B), Icons.Rounded.EmojiNature)
        "kite" -> Triple(Color(0xFFCDEEF7), Color(0xFF0A668A), Icons.Rounded.Flight)
        "star" -> Triple(Color(0xFFFFF2B8), Color(0xFFA86F00), Icons.Rounded.Star)
        "elephant" -> Triple(Color(0xFFDFE8FF), Color(0xFF284B9E), Icons.Rounded.AutoAwesome)
        else -> Triple(Color(0xFFCBEFEF), TealPrimary, Icons.Rounded.WavingHand)
    }

    val clickModifier = if (onClick != null) {
        Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
    } else Modifier

    Box(
        modifier = modifier
            .size(size)
            .then(clickModifier)
            .background(bgColor, CircleShape)
            .border(
                width = if (selected) 3.dp else 1.5.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.8f),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (avatarId == "parrot") {
            MascotImage(
                drawableRes = R.drawable.img_mascot_guide_1798495032806,
                contentDescription = "तोता अवतार",
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = avatarId,
                tint = iconTint,
                modifier = Modifier.size(size * 0.52f),
            )
        }
    }
}

@Composable
fun XpPill(xp: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.secondaryContainer,
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.height(34.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Spacer(Modifier.width(10.dp))
            Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = "XP",
                tint = MarigoldBright,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "$xp XP",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = BalooFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Spacer(Modifier.width(12.dp))
        }
    }
}

@Composable
fun StreakPill(streakDays: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.height(34.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Spacer(Modifier.width(10.dp))
            Icon(
                imageVector = Icons.Rounded.LocalFireDepartment,
                contentDescription = "स्ट्रीक",
                tint = CoralTertiary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "$streakDays दिन",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = BalooFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Spacer(Modifier.width(12.dp))
        }
    }
}

@Composable
fun StarRow(stars: Int, iconSize: Dp = 18.dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (i in 1..3) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                tint = if (i <= stars) StarGold else MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable
fun PrimaryVibeButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 3.dp,
            pressedElevation = 1.dp,
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
fun SyncBadge(label: String, isSynced: Boolean, isSyncing: Boolean) {
    val bgColor = when {
        isSynced -> SuccessGreen.copy(alpha = 0.14f)
        isSyncing -> MarigoldBright.copy(alpha = 0.16f)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fgColor = when {
        isSynced -> SuccessGreen
        isSyncing -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = RoundedCornerShape(50), color = bgColor) {
        Row(
            modifier = Modifier.height(28.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(fgColor, CircleShape),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fgColor,
            )
            Spacer(Modifier.width(10.dp))
        }
    }
}
