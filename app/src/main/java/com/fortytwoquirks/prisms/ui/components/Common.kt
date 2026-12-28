package com.fortytwoquirks.prisms.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fortytwoquirks.prisms.domain.AvatarLabelHelper
import com.fortytwoquirks.prisms.domain.ReminderType
import com.fortytwoquirks.prisms.domain.SmsCategory
import com.fortytwoquirks.prisms.ui.theme.AppPalette
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.absoluteValue

import androidx.compose.runtime.staticCompositionLocalOf

val LocalUse24HourFormat = staticCompositionLocalOf { false }

@Composable
fun formatRelativeTime(timestampMillis: Long): String =
    formatRelativeTime(timestampMillis, use24Hour = LocalUse24HourFormat.current)

fun formatRelativeTime(timestampMillis: Long, use24Hour: Boolean): String {
    if (timestampMillis <= 0L) return ""
    val zone = ZoneId.systemDefault()
    val dt = Instant.ofEpochMilli(timestampMillis).atZone(zone)
    val today = LocalDate.now(zone)
    val msgDate = dt.toLocalDate()
    val timePattern = if (use24Hour) "HH:mm" else "hh:mm a"
    return when {
        msgDate == today -> dt.format(DateTimeFormatter.ofPattern(timePattern, Locale.getDefault()))
        msgDate == today.minusDays(1) -> "Yesterday"
        msgDate.year == today.year -> dt.format(DateTimeFormatter.ofPattern("dd MMM", Locale.getDefault()))
        else -> dt.format(DateTimeFormatter.ofPattern("dd/MM/yy", Locale.getDefault()))
    }
}

@Composable
fun formatFullDateTime(timestampMillis: Long): String =
    formatFullDateTime(timestampMillis, use24Hour = LocalUse24HourFormat.current)

fun formatFullDateTime(timestampMillis: Long, use24Hour: Boolean): String {
    if (timestampMillis <= 0L) return "Never"
    val dt = Instant.ofEpochMilli(timestampMillis).atZone(ZoneId.systemDefault())
    val pattern = if (use24Hour) "dd MMM yyyy, HH:mm" else "dd MMM yyyy, hh:mm a"
    return dt.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
}

fun categoryColor(category: SmsCategory): Color = when (category) {
    SmsCategory.PERSONAL -> AppPalette.Sky
    SmsCategory.TRANSACTIONS -> AppPalette.Emerald
    SmsCategory.PROMOTIONS -> AppPalette.Amber
    SmsCategory.BLOCKED -> AppPalette.Rose
}

fun reminderColor(type: ReminderType): Color = when (type) {
    ReminderType.BILL -> AppPalette.Amber
    ReminderType.TRAVEL -> AppPalette.Sky
    ReminderType.MOVIE -> AppPalette.Violet
    ReminderType.APPOINTMENT -> AppPalette.Emerald
    ReminderType.DELIVERY -> AppPalette.Teal
    ReminderType.CUSTOM -> Color(0xFF818CF8)
}

fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}

@Composable
fun SenderAvatar(
    name: String,
    size: Dp = 40.dp,
    accentOverride: Color? = null,
    isUnread: Boolean = false
) {
    val palette = listOf(
        Color(0xFF0EA5E9),
        Color(0xFF10B981),
        Color(0xFFF59E0B),
        Color(0xFF8B5CF6),
        Color(0xFFEC4899),
        Color(0xFF14B8A6)
    )
    val label = AvatarLabelHelper.compute(name)
    val bg = accentOverride ?: palette[name.hashCode().absoluteValue % palette.size]

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bg.copy(alpha = if (isUnread) 0.28f else 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (isUnread) bg else bg.copy(alpha = 0.85f),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold
        )
    }
}

@Composable
fun CompactTag(
    label: String,
    color: Color,
    onClick: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(5.dp),
        color = color.copy(alpha = 0.16f),
        modifier = if (onClick != null) {
            Modifier
                .clip(RoundedCornerShape(5.dp))
                .clickable(onClick = onClick)
        } else {
            Modifier
        }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(14.dp))
                Button(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}
