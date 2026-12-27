package com.fortytwoquirks.prisms.domain

import kotlinx.serialization.Serializable

@Serializable
enum class SmsCategory(val label: String) {
    PERSONAL("Personal"),
    TRANSACTIONS("Transactions"),
    PROMOTIONS("Promotions"),
    BLOCKED("Blocked")
}

@Serializable
enum class ReminderType(val label: String) {
    BILL("Bill"),
    TRAVEL("Travel"),
    MOVIE("Movie"),
    APPOINTMENT("Appointment"),
    DELIVERY("Delivery"),
    CUSTOM("Custom")
}

@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED Black")
}

@Serializable
enum class AccentTheme(val label: String) {
    SKY("Sky"),
    EMERALD("Emerald"),
    VIOLET("Violet"),
    AMBER("Amber"),
    ROSE("Rose"),
    TEAL("Teal")
}

@Serializable
enum class FontSizeOption(val label: String, val scale: Float) {
    SMALL("Small", 0.88f),
    NORMAL("Default", 1.0f),
    LARGE("Large", 1.15f),
    EXTRA_LARGE("XL", 1.30f)
}

@Serializable
enum class SwipeAction(val label: String) {
    TAB_CHANGE("Switch Tab"),
    DELETE("Delete"),
    ARCHIVE("Archive"),
    CHANGE_CATEGORY("Change Type"),
    TOGGLE_STAR("Star / Unstar"),
    MARK_READ("Mark Read"),
    NONE("Off")
}

@Serializable
data class AutoCleanRules(
    val promoDays: Int = 30,
    val otpDays: Int = 3,
    val blockedDays: Int = 7
)

@Serializable
enum class LaunchFolder(val label: String) {
    LAST_RECEIVED("Last Received"),
    PERSONAL("Personal"),
    TRANSACTIONS("Transactions"),
    PROMOTIONS("Promotions")
}

@Serializable
enum class TimeFormatOption(val label: String) {
    SYSTEM("System"),
    HOUR_12("12-hour"),
    HOUR_24("24-hour")
}

@Serializable
data class NotificationPreferences(
    // Message type toggles
    val notifyPersonal: Boolean = true,
    val notifyOtp: Boolean = true,
    val notifyTransactions: Boolean = true,
    val notifyPromotions: Boolean = false,
    val notifyReminders: Boolean = true,
    val notifyScheduledStatus: Boolean = true,
    // Smart rich card formatting for transactional SMS & reminders
    val smartNotifications: Boolean = true,
    // Action button toggles inside notifications
    val actionCopyOtp: Boolean = true,
    val actionDeleteOtp: Boolean = true,
    val actionReply: Boolean = true,
    val actionQuickReplyPills: Boolean = true,
    val actionMarkRead: Boolean = true,
    val actionBlock: Boolean = true,
    val actionCall: Boolean = true,
    val actionRemindLater: Boolean = true
)

val DEFAULT_QUICK_REPLY_PILLS = listOf(
    "OK",
    "Thanks!",
    "On my way",
    "Call you later",
    "Sure!",
    "Sounds good",
    "I'll get back to you"
)

object SignatureFormatter {
    fun appendIfEnabled(body: String, enabled: Boolean, signature: String): String {
        val trimmedBody = body.trim()
        val trimmedSig = signature.trim()
        if (!enabled || trimmedSig.isEmpty() || trimmedBody.isEmpty()) return trimmedBody
        return if (trimmedBody.endsWith(trimmedSig)) trimmedBody else "$trimmedBody\n$trimmedSig"
    }
}

enum class SmsSendStatus {
    NORMAL,
    SENDING,
    FAILED
}

data class SimSlotInfo(
    val subscriptionId: Int,
    val slotIndex: Int,
    val displayName: String,
    val carrierName: String,
    val iconTint: Int = 0
)

data class SmsMessageModel(
    val id: Long,
    val threadId: Long,
    val address: String,
    val displayName: String,
    val body: String,
    val timestamp: Long,
    val isIncoming: Boolean,
    val isRead: Boolean,
    val category: SmsCategory,
    val isStarred: Boolean = false,
    val isOtp: Boolean = false,
    val otpCode: String? = null,
    val reminderType: ReminderType? = null,
    val sendStatus: SmsSendStatus = SmsSendStatus.NORMAL,
    val subscriptionId: Int? = null
)

data class SmsThreadSummary(
    val threadId: Long,
    val address: String,
    val displayName: String,
    val latestBody: String,
    val latestTimestamp: Long,
    val unreadCount: Int,
    val messageCount: Int,
    val category: SmsCategory,
    val isStarred: Boolean,
    val hasOtp: Boolean,
    val lastOtp: String?,
    val reminderType: ReminderType? = null,
    val lastSubscriptionId: Int? = null
)

data class ParsedReminder(
    val title: String,
    val details: String,
    val type: ReminderType,
    val dueAtMillis: Long,
    val amountText: String? = null,
    val referenceCode: String? = null
)

data class ClassificationResult(
    val category: SmsCategory,
    val isOtp: Boolean,
    val otpCode: String?,
    val parsedReminder: ParsedReminder?,
    val reasons: List<String> = emptyList()
)
