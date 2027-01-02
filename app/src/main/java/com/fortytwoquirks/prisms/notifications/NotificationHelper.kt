package com.fortytwoquirks.prisms.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.CalendarContract
import android.text.format.DateFormat
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.fortytwoquirks.prisms.MainActivity
import com.fortytwoquirks.prisms.R
import com.fortytwoquirks.prisms.data.local.ReminderEntity
import com.fortytwoquirks.prisms.domain.DEFAULT_QUICK_REPLY_PILLS
import com.fortytwoquirks.prisms.domain.NotificationKind
import com.fortytwoquirks.prisms.domain.NotificationPreferences
import com.fortytwoquirks.prisms.domain.ParsedReminder
import com.fortytwoquirks.prisms.domain.ReminderType
import com.fortytwoquirks.prisms.domain.SmartNotificationSummary
import com.fortytwoquirks.prisms.domain.SmsCategory
import com.fortytwoquirks.prisms.domain.SmsClassifier
import com.fortytwoquirks.prisms.domain.TimeFormatOption
import com.fortytwoquirks.prisms.domain.TransactionSummaryExtractor
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object NotificationHelper {

    const val CHANNEL_PERSONAL = "personal_messages"
    const val CHANNEL_OTP = "otp_messages"
    const val CHANNEL_TRANSACTIONS = "transaction_messages"
    const val CHANNEL_PROMOTIONS = "promotional_messages"
    const val CHANNEL_REMINDERS = "reminders_channel"
    const val CHANNEL_SCHEDULED = "scheduled_status_channel"
    const val CHANNEL_UNREAD_NUDGE = "unread_nudge_channel"

    private const val NOTIF_ID_UNREAD_NUDGE = 910_001
    private const val NOTIF_KIND_SMS = "sms"

    const val ACTION_EXPAND_NOTIFICATION = "com.fortytwoquirks.prisms.ACTION_EXPAND_NOTIFICATION"
    const val ACTION_COPY_OTP = "com.fortytwoquirks.prisms.ACTION_COPY_OTP"
    const val ACTION_COPY_VALUE = "com.fortytwoquirks.prisms.ACTION_COPY_VALUE"
    const val ACTION_DELETE_SMS = "com.fortytwoquirks.prisms.ACTION_DELETE_SMS"
    const val ACTION_MARK_READ = "com.fortytwoquirks.prisms.ACTION_MARK_READ"
    const val ACTION_STAR_SMS = "com.fortytwoquirks.prisms.ACTION_STAR_SMS"
    const val ACTION_BLOCK_SENDER = "com.fortytwoquirks.prisms.ACTION_BLOCK_SENDER"
    const val ACTION_QUICK_REPLY = "com.fortytwoquirks.prisms.ACTION_QUICK_REPLY"
    const val ACTION_REMIND_LATER = "com.fortytwoquirks.prisms.ACTION_REMIND_LATER"
    const val ACTION_SNOOZE_REMINDER = "com.fortytwoquirks.prisms.ACTION_SNOOZE_REMINDER"
    const val ACTION_COMPLETE_REMINDER = "com.fortytwoquirks.prisms.ACTION_COMPLETE_REMINDER"

    const val EXTRA_NOTIF_KIND = "extra_notif_kind"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    const val EXTRA_SMS_ID = "extra_sms_id"
    const val EXTRA_THREAD_ID = "extra_thread_id"
    const val EXTRA_ADDRESS = "extra_address"
    const val EXTRA_DISPLAY_NAME = "extra_display_name"
    const val EXTRA_BODY = "extra_body"
    const val EXTRA_CATEGORY = "extra_category"
    const val EXTRA_OTP_CODE = "extra_otp_code"
    const val EXTRA_COPY_VALUE = "extra_copy_value"
    const val EXTRA_COPY_LABEL = "extra_copy_label"
    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_REMIND_AT_MILLIS = "extra_remind_at_millis"
    const val EXTRA_REMIND_LABEL = "extra_remind_label"
    const val EXTRA_SAMPLE_PRESET = "extra_sample_preset"
    const val EXTRA_OPEN_TAB = "extra_open_tab"
    const val EXTRA_OPEN_UNREAD = "extra_open_unread"
    const val KEY_QUICK_REPLY = "key_quick_reply"

    private data class InlineAction(
        val iconRes: Int,
        val bgRes: Int,
        val fgColorRes: Int,
        val contentDescription: String,
        val pendingIntent: PendingIntent
    )

    private data class BottomPill(
        val label: String,
        val bgRes: Int,
        val fgColorRes: Int,
        val pendingIntent: PendingIntent
    )

    fun resolveUse24Hour(context: Context, timeFormat: TimeFormatOption): Boolean = when (timeFormat) {
        TimeFormatOption.HOUR_24 -> true
        TimeFormatOption.HOUR_12 -> false
        TimeFormatOption.SYSTEM -> DateFormat.is24HourFormat(context)
    }

    private fun nextMorning9amMillis(zoneId: ZoneId = ZoneId.systemDefault()): Long =
        LocalDate.now(zoneId).plusDays(1).atTime(LocalTime.of(9, 0)).atZone(zoneId).toInstant().toEpochMilli()

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(NotificationManager::class.java) ?: return
        val channels = listOf(
            NotificationChannel(
                CHANNEL_OTP,
                context.getString(R.string.channel_otp),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Instant OTP alerts with Copy & Delete actions"
            },
            NotificationChannel(
                CHANNEL_PERSONAL,
                context.getString(R.string.channel_personal),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Personal messages from contacts and individuals"
            },
            NotificationChannel(
                CHANNEL_TRANSACTIONS,
                context.getString(R.string.channel_transactions),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Bank alerts, bookings, deliveries, and updates"
            },
            NotificationChannel(
                CHANNEL_PROMOTIONS,
                context.getString(R.string.channel_promotions),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Low-priority promotional messages"
                setSound(null, null)
                enableVibration(false)
            },
            NotificationChannel(
                CHANNEL_REMINDERS,
                context.getString(R.string.channel_reminders),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Bill due dates, travel, movies, and custom reminders"
            },
            NotificationChannel(
                CHANNEL_SCHEDULED,
                context.getString(R.string.channel_scheduled),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Delivery status for scheduled SMS"
            },
            NotificationChannel(
                CHANNEL_UNREAD_NUDGE,
                context.getString(R.string.channel_unread_nudge),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Periodic summary nudges for unread conversations"
            }
        )
        mgr.createNotificationChannels(channels)
    }

    fun isUnreadNudgeActive(context: Context): Boolean {
        val mgr = context.getSystemService(NotificationManager::class.java) ?: return false
        return runCatching {
            mgr.activeNotifications.any { it.id == NOTIF_ID_UNREAD_NUDGE }
        }.getOrDefault(false)
    }

    fun cancelSmsNotificationsForThread(context: Context, threadId: Long) {
        if (threadId <= 0L) return
        cancelSmsNotificationsForThreads(context, setOf(threadId))
    }

    fun cancelSmsNotificationsForThreads(context: Context, threadIds: Collection<Long>) {
        val targetIds = threadIds.filter { it > 0L }.toSet()
        if (targetIds.isEmpty()) return
        val mgr = context.getSystemService(NotificationManager::class.java) ?: return
        runCatching {
            mgr.activeNotifications
                .filter { sbn ->
                    val extras = sbn.notification?.extras ?: return@filter false
                    extras.getString(EXTRA_NOTIF_KIND) == NOTIF_KIND_SMS &&
                        extras.getLong(EXTRA_THREAD_ID, -1L) in targetIds
                }
                .forEach { sbn -> mgr.cancel(sbn.tag, sbn.id) }
        }
    }

    fun cancelAllSmsNotifications(context: Context) {
        val mgr = context.getSystemService(NotificationManager::class.java) ?: return
        runCatching {
            mgr.activeNotifications
                .filter { sbn ->
                    sbn.notification?.extras?.getString(EXTRA_NOTIF_KIND) == NOTIF_KIND_SMS
                }
                .forEach { sbn -> mgr.cancel(sbn.tag, sbn.id) }
        }
    }

    fun cancelUnreadNudge(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIF_ID_UNREAD_NUDGE)
        }
    }

    fun showUnreadNudgeNotification(
        context: Context,
        senderNames: List<String>,
        totalCount: Int,
        silent: Boolean = false
    ): Boolean {
        if (totalCount <= 0 || !canPostNotifications(context)) {
            if (totalCount <= 0) cancelUnreadNudge(context)
            return false
        }
        createChannels(context)

        val title = if (totalCount == 1) {
            "1 unread message waiting"
        } else {
            "$totalCount unread messages waiting"
        }
        val cleanNames = senderNames.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val body = when {
            cleanNames.isEmpty() -> "Tap to view your unread conversations."
            cleanNames.size <= 3 -> cleanNames.joinToString(", ")
            else -> "${cleanNames.take(2).joinToString(", ")}, +${cleanNames.size - 2} more"
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_UNREAD, true)
        }
        val pendingOpen = PendingIntent.getActivity(
            context,
            NOTIF_ID_UNREAD_NUDGE,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_UNREAD_NUDGE)
            .setSmallIcon(R.drawable.ic_stat_sms)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingOpen)
            .setAutoCancel(true)
            .setSilent(silent)
            .setOnlyAlertOnce(silent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setNumber(totalCount)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_UNREAD_NUDGE, notif)
            true
        }.getOrDefault(false)
    }

    fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun isPhoneSender(address: String): Boolean = SmsClassifier.isPhoneNumberSender(address)

    private fun broadcastPending(
        context: Context,
        requestCode: Int,
        intent: Intent
    ): PendingIntent = PendingIntent.getBroadcast(
        context,
        requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun calendarPending(
        context: Context,
        requestCode: Int,
        title: String,
        startMillis: Long,
        location: String?,
        description: String
    ): PendingIntent {
        val calIntent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, startMillis + TimeUnit.HOURS.toMillis(1))
            if (!location.isNullOrBlank()) putExtra(CalendarContract.Events.EVENT_LOCATION, location)
            putExtra(CalendarContract.Events.DESCRIPTION, description.take(280))
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            calIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun sharePending(
        context: Context,
        requestCode: Int,
        text: String
    ): PendingIntent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, "Share via").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            chooser,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun dialPending(
        context: Context,
        requestCode: Int,
        number: String
    ): PendingIntent {
        val dialIntent = Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:$number")).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            dialIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun showIncomingSmsNotification(
        context: Context,
        smsId: Long,
        threadId: Long,
        address: String,
        displayName: String,
        body: String,
        category: SmsCategory,
        otpCode: String?,
        parsedReminder: ParsedReminder? = null,
        prefs: NotificationPreferences = NotificationPreferences(),
        quickReplyPills: List<String> = DEFAULT_QUICK_REPLY_PILLS,
        use24Hour: Boolean = false,
        isExpandedStep: Boolean = false,
        overrideNotificationId: Int? = null
    ) {
        if (!canPostNotifications(context)) return
        if (category == SmsCategory.BLOCKED) return

        val isOtp = !otpCode.isNullOrBlank()
        if (isOtp && !prefs.notifyOtp) return
        if (!isOtp) {
            when (category) {
                SmsCategory.PERSONAL -> if (!prefs.notifyPersonal) return
                SmsCategory.TRANSACTIONS -> if (!prefs.notifyTransactions) return
                SmsCategory.PROMOTIONS -> if (!prefs.notifyPromotions) return
                SmsCategory.BLOCKED -> return
            }
        }

        createChannels(context)
        val notificationId = overrideNotificationId
            ?: ((smsId xor (threadId shl 8)).toInt() and 0x0FFFFFFF).coerceAtLeast(100)
        val appName = context.getString(R.string.app_name)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_THREAD_ID, threadId)
            putExtra(EXTRA_SMS_ID, smsId)
            putExtra(EXTRA_ADDRESS, address)
        }
        val openPending = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val expandPending = broadcastPending(
            context,
            notificationId + 20,
            Intent(context, com.fortytwoquirks.prisms.receiver.NotificationActionReceiver::class.java).apply {
                action = ACTION_EXPAND_NOTIFICATION
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(EXTRA_SMS_ID, smsId)
                putExtra(EXTRA_THREAD_ID, threadId)
                putExtra(EXTRA_ADDRESS, address)
                putExtra(EXTRA_DISPLAY_NAME, displayName)
                putExtra(EXTRA_BODY, body)
                putExtra(EXTRA_CATEGORY, category.name)
                if (!otpCode.isNullOrBlank()) putExtra(EXTRA_OTP_CODE, otpCode)
            }
        )

        val channelId = when {
            isOtp -> CHANNEL_OTP
            category == SmsCategory.PERSONAL -> CHANNEL_PERSONAL
            category == SmsCategory.TRANSACTIONS -> CHANNEL_TRANSACTIONS
            else -> CHANNEL_PROMOTIONS
        }

        val smartSummary = if (prefs.smartNotifications) {
            TransactionSummaryExtractor.extract(
                address = address,
                displayName = displayName,
                body = body,
                category = category,
                otpCode = otpCode,
                parsedReminder = parsedReminder,
                use24Hour = use24Hour
            )
        } else {
            null
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_sms)
            .setAutoCancel(true)
            .setSilent(isExpandedStep)
            .setOnlyAlertOnce(isExpandedStep)
            .setWhen(System.currentTimeMillis())
            .setContentIntent(openPending)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .addExtras(
                Bundle().apply {
                    putString(EXTRA_NOTIF_KIND, NOTIF_KIND_SMS)
                    putLong(EXTRA_THREAD_ID, threadId)
                    putLong(EXTRA_SMS_ID, smsId)
                }
            )
            .setPriority(
                if (isOtp || category == SmsCategory.PERSONAL) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )

        fun makeMarkReadPending(): PendingIntent = broadcastPending(
            context,
            notificationId + 4,
            Intent(context, com.fortytwoquirks.prisms.receiver.NotificationActionReceiver::class.java).apply {
                action = ACTION_MARK_READ
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(EXTRA_SMS_ID, smsId)
                putExtra(EXTRA_THREAD_ID, threadId)
            }
        )

        fun makeDeletePending(): PendingIntent = broadcastPending(
            context,
            notificationId + 2,
            Intent(context, com.fortytwoquirks.prisms.receiver.NotificationActionReceiver::class.java).apply {
                action = ACTION_DELETE_SMS
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(EXTRA_SMS_ID, smsId)
                putExtra(EXTRA_THREAD_ID, threadId)
            }
        )

        fun makeRemindPending(reqOffset: Int, dueAtMillis: Long, label: String): PendingIntent = broadcastPending(
            context,
            notificationId + reqOffset,
            Intent(context, com.fortytwoquirks.prisms.receiver.NotificationActionReceiver::class.java).apply {
                action = ACTION_REMIND_LATER
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(EXTRA_SMS_ID, smsId)
                putExtra(EXTRA_THREAD_ID, threadId)
                putExtra(EXTRA_ADDRESS, address)
                putExtra(EXTRA_DISPLAY_NAME, displayName)
                putExtra(EXTRA_BODY, body)
                putExtra(EXTRA_REMIND_AT_MILLIS, dueAtMillis)
                putExtra(EXTRA_REMIND_LABEL, label)
            }
        )

        fun makeCopyValuePending(value: String, label: String): PendingIntent = broadcastPending(
            context,
            notificationId + 11,
            Intent(context, com.fortytwoquirks.prisms.receiver.NotificationActionReceiver::class.java).apply {
                action = ACTION_COPY_VALUE
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(EXTRA_COPY_VALUE, value)
                putExtra(EXTRA_COPY_LABEL, label)
            }
        )

        fun makeStarPending(): PendingIntent = broadcastPending(
            context,
            notificationId + 12,
            Intent(context, com.fortytwoquirks.prisms.receiver.NotificationActionReceiver::class.java).apply {
                action = ACTION_STAR_SMS
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(EXTRA_SMS_ID, smsId)
            }
        )

        fun makeCopyOtpPending(): PendingIntent = broadcastPending(
            context,
            notificationId + 1,
            Intent(context, com.fortytwoquirks.prisms.receiver.NotificationActionReceiver::class.java).apply {
                action = ACTION_COPY_OTP
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(EXTRA_OTP_CODE, otpCode)
                putExtra(EXTRA_SMS_ID, smsId)
                putExtra(EXTRA_THREAD_ID, threadId)
            }
        )

        val now = System.currentTimeMillis()
        val tomorrow9 = nextMorning9amMillis()

        // Smart transactional card path: uniform justified 3-slot pill bar INSIDE the card
        // (Slot 1 = Mark Read, Slot 2 = contextual reminder/snooze, Slot 3 = Delete).
        // Zero native addAction() calls so there is never a duplicate button row.
        if (smartSummary != null) {
            val collapsedInline = mutableListOf<InlineAction>()
            val expandedInline = mutableListOf<InlineAction>()
            var slot2Pill: BottomPill? = null

            when (smartSummary.kind) {
                NotificationKind.OTP -> {
                    if (prefs.actionCopyOtp && !otpCode.isNullOrBlank()) {
                        val copyBtn = InlineAction(
                            iconRes = R.drawable.ic_notif_copy,
                            bgRes = R.drawable.notif_btn_sky,
                            fgColorRes = R.color.notif_sky_fg,
                            contentDescription = "Copy OTP",
                            pendingIntent = makeCopyOtpPending()
                        )
                        collapsedInline += copyBtn
                        expandedInline += copyBtn
                    }
                    // Collapsed OTP offers 1-tap Delete inline; expanded moves Delete to Slot 3 for muscle memory
                    if (prefs.actionDeleteOtp) {
                        collapsedInline += InlineAction(
                            iconRes = R.drawable.ic_notif_delete,
                            bgRes = R.drawable.notif_btn_rose,
                            fgColorRes = R.color.notif_rose_fg,
                            contentDescription = "Delete OTP",
                            pendingIntent = makeDeletePending()
                        )
                    }
                    slot2Pill = null
                }

                NotificationKind.DEBIT,
                NotificationKind.CREDIT -> {
                    val copyVal = smartSummary.primaryCopyValue
                    val copyLabel = smartSummary.primaryCopyLabel ?: "Amount"
                    if (!copyVal.isNullOrBlank()) {
                        val (bg, fg) = buttonStyleFor(smartSummary)
                        val btn = InlineAction(R.drawable.ic_notif_copy, bg, fg, "Copy $copyLabel", makeCopyValuePending(copyVal, copyLabel))
                        collapsedInline += btn
                        expandedInline += btn
                    }
                    val shareText = smartSummary.shareText
                    if (!shareText.isNullOrBlank()) {
                        val shareBtn = InlineAction(
                            R.drawable.ic_notif_share,
                            R.drawable.notif_btn_sky,
                            R.color.notif_sky_fg,
                            "Share summary",
                            sharePending(context, notificationId + 17, shareText)
                        )
                        collapsedInline += shareBtn
                        expandedInline += shareBtn
                    } else if (smsId > 0) {
                        val starBtn = InlineAction(R.drawable.ic_notif_star, R.drawable.notif_btn_amber, R.color.notif_amber_fg, "Star message", makeStarPending())
                        collapsedInline += starBtn
                        expandedInline += starBtn
                    }
                    if (prefs.actionRemindLater) {
                        slot2Pill = BottomPill("Remind +1h", R.drawable.notif_btn_sky, R.color.notif_sky_fg, makeRemindPending(6, now + TimeUnit.HOURS.toMillis(1), "1 hour"))
                    }
                }

                NotificationKind.BALANCE -> {
                    val copyVal = smartSummary.primaryCopyValue
                    val copyLabel = smartSummary.primaryCopyLabel ?: "Balance"
                    if (!copyVal.isNullOrBlank()) {
                        val (bg, fg) = buttonStyleFor(smartSummary)
                        val btn = InlineAction(R.drawable.ic_notif_copy, bg, fg, "Copy $copyLabel", makeCopyValuePending(copyVal, copyLabel))
                        collapsedInline += btn
                        expandedInline += btn
                    }
                    if (smsId > 0) {
                        val starBtn = InlineAction(R.drawable.ic_notif_star, R.drawable.notif_btn_amber, R.color.notif_amber_fg, "Star message", makeStarPending())
                        collapsedInline += starBtn
                        expandedInline += starBtn
                    }
                    if (prefs.actionRemindLater) {
                        slot2Pill = BottomPill("Remind +1h", R.drawable.notif_btn_sky, R.color.notif_sky_fg, makeRemindPending(6, now + TimeUnit.HOURS.toMillis(1), "1 hour"))
                    }
                }

                NotificationKind.BILL_DUE -> {
                    val copyVal = smartSummary.primaryCopyValue
                    if (!copyVal.isNullOrBlank()) {
                        val btn = InlineAction(R.drawable.ic_notif_copy, R.drawable.notif_btn_amber, R.color.notif_amber_fg, "Copy amount", makeCopyValuePending(copyVal, "Amount"))
                        collapsedInline += btn
                        expandedInline += btn
                    }
                    val dueMs = smartSummary.eventStartMillis
                    if (dueMs != null && dueMs > now - TimeUnit.HOURS.toMillis(6)) {
                        val calBtn = InlineAction(
                            R.drawable.ic_notif_calendar,
                            R.drawable.notif_btn_teal,
                            R.color.notif_teal_fg,
                            "Add to Calendar",
                            calendarPending(context, notificationId + 13, smartSummary.eventTitle ?: smartSummary.headline, dueMs, null, body)
                        )
                        collapsedInline += calBtn
                        expandedInline += calBtn
                    }
                    if (prefs.actionRemindLater) {
                        slot2Pill = if (dueMs != null && dueMs > tomorrow9 + TimeUnit.HOURS.toMillis(12)) {
                            BottomPill("Due day", R.drawable.notif_btn_amber, R.color.notif_amber_fg, makeRemindPending(15, dueMs, "Due day"))
                        } else {
                            BottomPill("Tomorrow", R.drawable.notif_btn_amber, R.color.notif_amber_fg, makeRemindPending(14, tomorrow9, "Tomorrow 9 AM"))
                        }
                    }
                }

                NotificationKind.TRAVEL -> {
                    val copyVal = smartSummary.primaryCopyValue
                    if (!copyVal.isNullOrBlank()) {
                        val btn = InlineAction(R.drawable.ic_notif_copy, R.drawable.notif_btn_sky, R.color.notif_sky_fg, "Copy ${smartSummary.primaryCopyLabel ?: "PNR"}", makeCopyValuePending(copyVal, smartSummary.primaryCopyLabel ?: "PNR"))
                        collapsedInline += btn
                        expandedInline += btn
                    }
                    val startMs = smartSummary.eventStartMillis
                    if (startMs != null && startMs > now - TimeUnit.HOURS.toMillis(6)) {
                        val calBtn = InlineAction(
                            R.drawable.ic_notif_calendar,
                            R.drawable.notif_btn_teal,
                            R.color.notif_teal_fg,
                            "Add to Calendar",
                            calendarPending(context, notificationId + 13, smartSummary.eventTitle ?: smartSummary.headline, startMs, smartSummary.eventLocation, body)
                        )
                        collapsedInline += calBtn
                        expandedInline += calBtn
                    }
                    if (prefs.actionRemindLater) {
                        val twoHoursBefore = startMs?.minus(TimeUnit.HOURS.toMillis(2))
                        slot2Pill = if (twoHoursBefore != null && twoHoursBefore > now + TimeUnit.MINUTES.toMillis(15)) {
                            BottomPill("Remind 2h", R.drawable.notif_btn_sky, R.color.notif_sky_fg, makeRemindPending(16, twoHoursBefore, "2h before"))
                        } else {
                            BottomPill("Remind +1h", R.drawable.notif_btn_sky, R.color.notif_sky_fg, makeRemindPending(6, now + TimeUnit.HOURS.toMillis(1), "1 hour"))
                        }
                    }
                }

                NotificationKind.TRANSACTION -> {
                    if (smartSummary.badgeLabel == "PAID") {
                        val copyVal = smartSummary.primaryCopyValue
                        if (!copyVal.isNullOrBlank()) {
                            val btn = InlineAction(R.drawable.ic_notif_copy, R.drawable.notif_btn_emerald, R.color.notif_emerald_fg, "Copy amount", makeCopyValuePending(copyVal, "Amount"))
                            collapsedInline += btn
                            expandedInline += btn
                        }
                    }
                    if (smsId > 0) {
                        val starBtn = InlineAction(R.drawable.ic_notif_star, R.drawable.notif_btn_amber, R.color.notif_amber_fg, "Star message", makeStarPending())
                        collapsedInline += starBtn
                        expandedInline += starBtn
                    }
                    if (prefs.actionRemindLater) {
                        slot2Pill = BottomPill("Remind +1h", R.drawable.notif_btn_sky, R.color.notif_sky_fg, makeRemindPending(6, now + TimeUnit.HOURS.toMillis(1), "1 hour"))
                    }
                }

                NotificationKind.MOVIE -> {
                    val startMs = smartSummary.eventStartMillis
                    if (startMs != null && startMs > now - TimeUnit.HOURS.toMillis(6)) {
                        val calBtn = InlineAction(
                            R.drawable.ic_notif_calendar,
                            R.drawable.notif_btn_teal,
                            R.color.notif_teal_fg,
                            "Add to Calendar",
                            calendarPending(context, notificationId + 13, smartSummary.eventTitle ?: smartSummary.headline, startMs, smartSummary.eventLocation, body)
                        )
                        collapsedInline += calBtn
                        expandedInline += calBtn
                    }
                    val shareText = smartSummary.shareText
                    if (!shareText.isNullOrBlank()) {
                        val shareBtn = InlineAction(
                            R.drawable.ic_notif_share,
                            R.drawable.notif_btn_sky,
                            R.color.notif_sky_fg,
                            "Share movie details",
                            sharePending(context, notificationId + 17, shareText)
                        )
                        collapsedInline += shareBtn
                        expandedInline += shareBtn
                    } else if (smsId > 0) {
                        val starBtn = InlineAction(R.drawable.ic_notif_star, R.drawable.notif_btn_amber, R.color.notif_amber_fg, "Star message", makeStarPending())
                        collapsedInline += starBtn
                        expandedInline += starBtn
                    }
                    if (prefs.actionRemindLater) {
                        val twoHoursBefore = startMs?.minus(TimeUnit.HOURS.toMillis(2))
                        slot2Pill = if (twoHoursBefore != null && twoHoursBefore > now + TimeUnit.MINUTES.toMillis(15)) {
                            BottomPill("Remind 2h", R.drawable.notif_btn_sky, R.color.notif_sky_fg, makeRemindPending(16, twoHoursBefore, "2h before"))
                        } else {
                            BottomPill("Remind +1h", R.drawable.notif_btn_sky, R.color.notif_sky_fg, makeRemindPending(6, now + TimeUnit.HOURS.toMillis(1), "1 hour"))
                        }
                    }
                }

                NotificationKind.DELIVERY -> {
                    val delOtp = smartSummary.primaryCopyValue
                    if (!delOtp.isNullOrBlank()) {
                        val copyBtn = InlineAction(
                            R.drawable.ic_notif_copy,
                            R.drawable.notif_btn_teal,
                            R.color.notif_teal_fg,
                            "Copy OTP",
                            makeCopyValuePending(delOtp, "Delivery OTP")
                        )
                        collapsedInline += copyBtn
                        expandedInline += copyBtn
                    }
                    val dialNum = smartSummary.dialNumber
                    if (!dialNum.isNullOrBlank() && prefs.actionCall) {
                        val callBtn = InlineAction(
                            R.drawable.ic_notif_call,
                            R.drawable.notif_btn_emerald,
                            R.color.notif_emerald_fg,
                            "Call delivery contact",
                            dialPending(context, notificationId + 18, dialNum)
                        )
                        collapsedInline += callBtn
                        expandedInline += callBtn
                    } else if (collapsedInline.isEmpty() && smsId > 0) {
                        val starBtn = InlineAction(R.drawable.ic_notif_star, R.drawable.notif_btn_amber, R.color.notif_amber_fg, "Star message", makeStarPending())
                        collapsedInline += starBtn
                        expandedInline += starBtn
                    }
                    if (prefs.actionRemindLater) {
                        slot2Pill = BottomPill("Remind +1h", R.drawable.notif_btn_sky, R.color.notif_sky_fg, makeRemindPending(6, now + TimeUnit.HOURS.toMillis(1), "1 hour"))
                    }
                }

                NotificationKind.APPOINTMENT -> {
                    val startMs = smartSummary.eventStartMillis
                    if (startMs != null && startMs > now - TimeUnit.HOURS.toMillis(6)) {
                        val calBtn = InlineAction(
                            R.drawable.ic_notif_calendar,
                            R.drawable.notif_btn_teal,
                            R.color.notif_teal_fg,
                            "Add to Calendar",
                            calendarPending(context, notificationId + 13, smartSummary.eventTitle ?: smartSummary.headline, startMs, smartSummary.eventLocation, body)
                        )
                        collapsedInline += calBtn
                        expandedInline += calBtn
                    }
                    val dialNum = smartSummary.dialNumber
                    if (!dialNum.isNullOrBlank() && prefs.actionCall) {
                        val callBtn = InlineAction(
                            R.drawable.ic_notif_call,
                            R.drawable.notif_btn_emerald,
                            R.color.notif_emerald_fg,
                            "Call",
                            dialPending(context, notificationId + 18, dialNum)
                        )
                        collapsedInline += callBtn
                        expandedInline += callBtn
                    } else if (smsId > 0) {
                        val starBtn = InlineAction(R.drawable.ic_notif_star, R.drawable.notif_btn_amber, R.color.notif_amber_fg, "Star message", makeStarPending())
                        collapsedInline += starBtn
                        expandedInline += starBtn
                    }
                    if (prefs.actionRemindLater) {
                        val twoHoursBefore = startMs?.minus(TimeUnit.HOURS.toMillis(2))
                        slot2Pill = if (twoHoursBefore != null && twoHoursBefore > now + TimeUnit.MINUTES.toMillis(15)) {
                            BottomPill("Remind 2h", R.drawable.notif_btn_sky, R.color.notif_sky_fg, makeRemindPending(16, twoHoursBefore, "2h before"))
                        } else {
                            BottomPill("Remind +1h", R.drawable.notif_btn_sky, R.color.notif_sky_fg, makeRemindPending(6, now + TimeUnit.HOURS.toMillis(1), "1 hour"))
                        }
                    }
                }

                NotificationKind.REMINDER -> {
                    if (smsId > 0) {
                        val starBtn = InlineAction(R.drawable.ic_notif_star, R.drawable.notif_btn_amber, R.color.notif_amber_fg, "Star message", makeStarPending())
                        collapsedInline += starBtn
                        expandedInline += starBtn
                    }
                    if (prefs.actionRemindLater) {
                        slot2Pill = BottomPill("Remind +1h", R.drawable.notif_btn_sky, R.color.notif_sky_fg, makeRemindPending(6, now + TimeUnit.HOURS.toMillis(1), "1 hour"))
                    }
                }
            }

            val slot1Pill = if (prefs.actionMarkRead) {
                BottomPill("Mark Read", R.drawable.notif_btn_slate, R.color.notif_slate_fg, makeMarkReadPending())
            } else {
                null
            }
            val allowDelete = if (isOtp) prefs.actionDeleteOtp else true
            val slot3Pill = if (allowDelete) {
                BottomPill("Delete", R.drawable.notif_btn_rose, R.color.notif_rose_fg, makeDeletePending())
            } else {
                null
            }

            applySmartStyle(
                context = context,
                builder = builder,
                summary = smartSummary,
                hintText = if (isExpandedStep) "Tap again to open in $appName" else "Tap to show full message",
                collapsedInlineActions = collapsedInline,
                expandedInlineActions = expandedInline,
                bottomPills = listOf(slot1Pill, slot2Pill, slot3Pill),
                fullBodyText = body,
                showFullBody = isExpandedStep,
                rootClickPending = if (isExpandedStep) openPending else expandPending
            )
        } else {
            // Standard Android notification style (Personal chats with RemoteInput, Promotions, or Smart Cards off)
            // Keep exact same muscle-memory order: Mark Read (first) • [Middle] • Delete (last)
            builder
                .setContentTitle(if (isOtp) "OTP: $otpCode • $displayName" else displayName)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))

            if (prefs.actionMarkRead) {
                builder.addAction(0, "Mark Read", makeMarkReadPending())
            }

            val isPhoneNumber = isPhoneSender(address)
            when {
                isOtp && prefs.actionCopyOtp -> {
                    builder.addAction(0, "Copy $otpCode", makeCopyOtpPending())
                }
                category == SmsCategory.PERSONAL && isPhoneNumber && prefs.actionReply -> {
                    val remoteInputBuilder = RemoteInput.Builder(KEY_QUICK_REPLY)
                        .setLabel("Reply to $displayName...")
                    if (prefs.actionQuickReplyPills) {
                        val choices = quickReplyPills
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .take(3)
                            .toTypedArray<CharSequence>()
                        if (choices.isNotEmpty()) {
                            remoteInputBuilder.setChoices(choices)
                        }
                    }
                    val replyIntent = Intent(context, com.fortytwoquirks.prisms.receiver.NotificationActionReceiver::class.java).apply {
                        action = ACTION_QUICK_REPLY
                        putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                        putExtra(EXTRA_ADDRESS, address)
                        putExtra(EXTRA_THREAD_ID, threadId)
                    }
                    val replyFlags = PendingIntent.FLAG_UPDATE_CURRENT or
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                    val replyPending = PendingIntent.getBroadcast(context, notificationId + 3, replyIntent, replyFlags)
                    builder.addAction(
                        NotificationCompat.Action.Builder(0, "Reply", replyPending)
                            .addRemoteInput(remoteInputBuilder.build())
                            .build()
                    )
                }
                category == SmsCategory.PROMOTIONS && prefs.actionBlock -> {
                    val blockPending = broadcastPending(
                        context,
                        notificationId + 5,
                        Intent(context, com.fortytwoquirks.prisms.receiver.NotificationActionReceiver::class.java).apply {
                            action = ACTION_BLOCK_SENDER
                            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                            putExtra(EXTRA_ADDRESS, address)
                        }
                    )
                    builder.addAction(0, "Block", blockPending)
                }
                prefs.actionRemindLater -> {
                    builder.addAction(0, "Remind +1h", makeRemindPending(6, now + TimeUnit.HOURS.toMillis(1), "1 hour"))
                }
            }

            val allowDelete = if (isOtp) prefs.actionDeleteOtp else true
            if (allowDelete) {
                builder.addAction(0, "Delete", makeDeletePending())
            }
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }

    fun showReminderNotification(
        context: Context,
        reminder: ReminderEntity,
        enabled: Boolean = true,
        smartNotifications: Boolean = true,
        use24Hour: Boolean = false,
        isExpandedStep: Boolean = false,
        overrideNotificationId: Int? = null
    ) {
        if (!enabled || !canPostNotifications(context)) return
        createChannels(context)
        val notificationId = overrideNotificationId ?: (50000 + reminder.id).toInt()
        val appName = context.getString(R.string.app_name)
        val hasSourceSms = reminder.sourceSmsId != null || !reminder.sourceAddress.isNullOrBlank()
        val fullDetails = reminder.details.ifBlank { reminder.title }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            if (hasSourceSms) {
                reminder.sourceSmsId?.let { putExtra(EXTRA_SMS_ID, it) }
                reminder.sourceAddress?.let { putExtra(EXTRA_ADDRESS, it) }
            } else {
                putExtra(EXTRA_OPEN_TAB, "REMINDERS")
            }
        }
        val openPending = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val expandPending = broadcastPending(
            context,
            notificationId + 20,
            Intent(context, com.fortytwoquirks.prisms.receiver.NotificationActionReceiver::class.java).apply {
                action = ACTION_EXPAND_NOTIFICATION
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(EXTRA_REMINDER_ID, reminder.id)
            }
        )

        val completePending = broadcastPending(
            context,
            notificationId + 1,
            Intent(context, com.fortytwoquirks.prisms.receiver.NotificationActionReceiver::class.java).apply {
                action = ACTION_COMPLETE_REMINDER
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(EXTRA_REMINDER_ID, reminder.id)
            }
        )

        fun snoozePending(reqOffset: Int, dueAtMillis: Long, label: String): PendingIntent = broadcastPending(
            context,
            notificationId + reqOffset,
            Intent(context, com.fortytwoquirks.prisms.receiver.NotificationActionReceiver::class.java).apply {
                action = ACTION_SNOOZE_REMINDER
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(EXTRA_REMINDER_ID, reminder.id)
                putExtra(EXTRA_REMIND_AT_MILLIS, dueAtMillis)
                putExtra(EXTRA_REMIND_LABEL, label)
            }
        )

        val now = System.currentTimeMillis()
        val builder = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_stat_sms)
            .setAutoCancel(true)
            .setSilent(isExpandedStep)
            .setOnlyAlertOnce(isExpandedStep)
            .setWhen(now)
            .setContentIntent(openPending)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)

        if (smartNotifications) {
            val summary = TransactionSummaryExtractor.fromReminder(
                title = reminder.title,
                details = reminder.details,
                type = reminder.type,
                dueAtMillis = reminder.dueAtMillis,
                amountText = reminder.amountText,
                referenceCode = reminder.referenceCode,
                sourceAddress = reminder.sourceAddress,
                use24Hour = use24Hour
            )
            val inlineActions = buildList {
                add(InlineAction(R.drawable.ic_notif_check, R.drawable.notif_btn_emerald, R.color.notif_emerald_fg, "Mark Done", completePending))
                if (hasSourceSms) {
                    add(InlineAction(R.drawable.ic_notif_open, R.drawable.notif_btn_sky, R.color.notif_sky_fg, "Open SMS", openPending))
                }
            }
            val pills = listOf<BottomPill?>(
                BottomPill("Snooze 15m", R.drawable.notif_btn_slate, R.color.notif_slate_fg, snoozePending(2, now + TimeUnit.MINUTES.toMillis(15), "15 min")),
                BottomPill("Snooze 1h", R.drawable.notif_btn_sky, R.color.notif_sky_fg, snoozePending(3, now + TimeUnit.HOURS.toMillis(1), "1 hour")),
                BottomPill("Tomorrow", R.drawable.notif_btn_amber, R.color.notif_amber_fg, snoozePending(4, nextMorning9amMillis(), "Tomorrow 9 AM"))
            )
            applySmartStyle(
                context = context,
                builder = builder,
                summary = summary,
                hintText = when {
                    isExpandedStep && hasSourceSms -> "Tap again to open SMS in $appName"
                    isExpandedStep -> "Tap again to open Reminders"
                    else -> "Tap to show full details"
                },
                collapsedInlineActions = inlineActions,
                expandedInlineActions = inlineActions,
                bottomPills = pills,
                fullBodyText = fullDetails,
                showFullBody = isExpandedStep,
                rootClickPending = if (isExpandedStep) openPending else expandPending
            )
        } else {
            builder
                .setContentTitle("${reminder.type.label}: ${reminder.title}")
                .setContentText(reminder.details)
                .setStyle(NotificationCompat.BigTextStyle().bigText(fullDetails))
                .addAction(0, "Mark Done", completePending)
                .addAction(0, "Snooze 1h", snoozePending(3, now + TimeUnit.HOURS.toMillis(1), "1 hour"))
                .addAction(0, "Tomorrow", snoozePending(4, nextMorning9amMillis(), "Tomorrow 9 AM"))
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }

    fun showScheduledStatusNotification(
        context: Context,
        recipient: String,
        success: Boolean,
        detail: String,
        enabled: Boolean = true
    ) {
        if (!enabled || !canPostNotifications(context)) return
        createChannels(context)
        val notificationId = (60000 + (System.currentTimeMillis() % 10000)).toInt()
        val notification = NotificationCompat.Builder(context, CHANNEL_SCHEDULED)
            .setSmallIcon(R.drawable.ic_stat_sms)
            .setContentTitle(if (success) "Scheduled SMS sent to $recipient" else "Scheduled SMS failed ($recipient)")
            .setContentText(detail)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    /**
     * Posts a live preview notification in the shade matching the exact uniform
     * 3-slot pill bar and right-side inline buttons for device verification.
     */
    fun showSampleSmartNotification(
        context: Context,
        sample: SampleNotificationPreset,
        use24Hour: Boolean,
        isExpandedStep: Boolean = false,
        overrideNotificationId: Int? = null
    ): Boolean {
        if (!canPostNotifications(context)) return false
        createChannels(context)
        val notificationId = overrideNotificationId ?: (70000 + sample.ordinal)
        val appName = context.getString(R.string.app_name)
        val summary = buildSampleSummary(sample, use24Hour) ?: return false

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        val openPending = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val expandPending = broadcastPending(
            context,
            notificationId + 20,
            Intent(context, com.fortytwoquirks.prisms.receiver.NotificationActionReceiver::class.java).apply {
                action = ACTION_EXPAND_NOTIFICATION
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                putExtra(EXTRA_SAMPLE_PRESET, sample.name)
            }
        )

        val channelId = if (sample == SampleNotificationPreset.OTP) CHANNEL_OTP else CHANNEL_TRANSACTIONS
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_sms)
            .setAutoCancel(true)
            .setSilent(isExpandedStep)
            .setOnlyAlertOnce(isExpandedStep)
            .setWhen(System.currentTimeMillis())
            .setContentIntent(openPending)
            .setPriority(if (sample == SampleNotificationPreset.OTP) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)

        val sampleCopyPending = summary.primaryCopyValue?.let { value ->
            broadcastPending(
                context,
                notificationId + 100,
                Intent(context, com.fortytwoquirks.prisms.receiver.NotificationActionReceiver::class.java).apply {
                    action = if (sample == SampleNotificationPreset.OTP) ACTION_COPY_OTP else ACTION_COPY_VALUE
                    putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                    putExtra(EXTRA_OTP_CODE, value)
                    putExtra(EXTRA_COPY_VALUE, value)
                    putExtra(EXTRA_COPY_LABEL, summary.primaryCopyLabel ?: "Value")
                }
            )
        }

        val sampleDismissPending = broadcastPending(
            context,
            notificationId + 101,
            Intent(context, com.fortytwoquirks.prisms.receiver.NotificationActionReceiver::class.java).apply {
                action = ACTION_MARK_READ
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            }
        )

        val (btnBg, btnFg) = buttonStyleFor(summary)
        val collapsedInline: List<InlineAction>
        val expandedInline: List<InlineAction>

        when (sample) {
            SampleNotificationPreset.OTP -> {
                val copyBtn = sampleCopyPending?.let {
                    InlineAction(R.drawable.ic_notif_copy, R.drawable.notif_btn_sky, R.color.notif_sky_fg, "Copy OTP", it)
                }
                collapsedInline = listOfNotNull(
                    copyBtn,
                    InlineAction(R.drawable.ic_notif_delete, R.drawable.notif_btn_rose, R.color.notif_rose_fg, "Delete (sample)", sampleDismissPending)
                )
                expandedInline = listOfNotNull(copyBtn)
            }
            SampleNotificationPreset.DEBIT,
            SampleNotificationPreset.CREDIT -> {
                val list = listOfNotNull(
                    sampleCopyPending?.let {
                        InlineAction(R.drawable.ic_notif_copy, btnBg, btnFg, "Copy ${summary.primaryCopyLabel ?: "Amount"}", it)
                    },
                    summary.shareText?.let { text ->
                        InlineAction(R.drawable.ic_notif_share, R.drawable.notif_btn_sky, R.color.notif_sky_fg, "Share summary", sharePending(context, notificationId + 103, text))
                    }
                )
                collapsedInline = list
                expandedInline = list
            }
            SampleNotificationPreset.BALANCE -> {
                val list = listOfNotNull(
                    sampleCopyPending?.let {
                        InlineAction(R.drawable.ic_notif_copy, btnBg, btnFg, "Copy ${summary.primaryCopyLabel ?: "Balance"}", it)
                    },
                    InlineAction(R.drawable.ic_notif_star, R.drawable.notif_btn_amber, R.color.notif_amber_fg, "Star (sample)", sampleDismissPending)
                )
                collapsedInline = list
                expandedInline = list
            }
            SampleNotificationPreset.BILL -> {
                val list = listOfNotNull(
                    sampleCopyPending?.let {
                        InlineAction(R.drawable.ic_notif_copy, R.drawable.notif_btn_amber, R.color.notif_amber_fg, "Copy amount", it)
                    },
                    summary.eventStartMillis?.let { startMs ->
                        InlineAction(
                            R.drawable.ic_notif_calendar,
                            R.drawable.notif_btn_teal,
                            R.color.notif_teal_fg,
                            "Add to Calendar",
                            calendarPending(context, notificationId + 102, summary.eventTitle ?: summary.headline, startMs, null, summary.subtitle)
                        )
                    }
                )
                collapsedInline = list
                expandedInline = list
            }
            SampleNotificationPreset.TRAVEL -> {
                val list = listOfNotNull(
                    sampleCopyPending?.let {
                        InlineAction(R.drawable.ic_notif_copy, R.drawable.notif_btn_sky, R.color.notif_sky_fg, "Copy PNR", it)
                    },
                    summary.eventStartMillis?.let { startMs ->
                        InlineAction(
                            R.drawable.ic_notif_calendar,
                            R.drawable.notif_btn_teal,
                            R.color.notif_teal_fg,
                            "Add to Calendar",
                            calendarPending(context, notificationId + 102, summary.eventTitle ?: summary.headline, startMs, summary.eventLocation, summary.subtitle)
                        )
                    }
                )
                collapsedInline = list
                expandedInline = list
            }
            SampleNotificationPreset.MOVIE -> {
                val list = listOfNotNull(
                    summary.eventStartMillis?.let { startMs ->
                        InlineAction(
                            R.drawable.ic_notif_calendar,
                            R.drawable.notif_btn_teal,
                            R.color.notif_teal_fg,
                            "Add to Calendar",
                            calendarPending(context, notificationId + 102, summary.eventTitle ?: summary.headline, startMs, summary.eventLocation, summary.subtitle)
                        )
                    },
                    summary.shareText?.let { text ->
                        InlineAction(R.drawable.ic_notif_share, R.drawable.notif_btn_sky, R.color.notif_sky_fg, "Share movie details", sharePending(context, notificationId + 103, text))
                    }
                )
                collapsedInline = list
                expandedInline = list
            }
            SampleNotificationPreset.DELIVERY -> {
                val list = listOfNotNull(
                    sampleCopyPending?.let {
                        InlineAction(R.drawable.ic_notif_copy, R.drawable.notif_btn_teal, R.color.notif_teal_fg, "Copy OTP", it)
                    },
                    summary.dialNumber?.let { num ->
                        InlineAction(R.drawable.ic_notif_call, R.drawable.notif_btn_emerald, R.color.notif_emerald_fg, "Call delivery", dialPending(context, notificationId + 104, num))
                    }
                )
                collapsedInline = list
                expandedInline = list
            }
            SampleNotificationPreset.APPOINTMENT -> {
                val list = listOfNotNull(
                    summary.eventStartMillis?.let { startMs ->
                        InlineAction(
                            R.drawable.ic_notif_calendar,
                            R.drawable.notif_btn_teal,
                            R.color.notif_teal_fg,
                            "Add to Calendar",
                            calendarPending(context, notificationId + 102, summary.eventTitle ?: summary.headline, startMs, null, summary.subtitle)
                        )
                    },
                    summary.dialNumber?.let { num ->
                        InlineAction(R.drawable.ic_notif_call, R.drawable.notif_btn_emerald, R.color.notif_emerald_fg, "Call", dialPending(context, notificationId + 104, num))
                    }
                )
                collapsedInline = list
                expandedInline = list
            }
        }

        val middlePill: BottomPill? = when (sample) {
            SampleNotificationPreset.OTP -> null
            SampleNotificationPreset.BILL -> BottomPill("Due day", R.drawable.notif_btn_amber, R.color.notif_amber_fg, sampleDismissPending)
            SampleNotificationPreset.TRAVEL,
            SampleNotificationPreset.MOVIE,
            SampleNotificationPreset.APPOINTMENT -> BottomPill("Remind 2h", R.drawable.notif_btn_sky, R.color.notif_sky_fg, sampleDismissPending)
            else -> BottomPill("Remind +1h", R.drawable.notif_btn_sky, R.color.notif_sky_fg, sampleDismissPending)
        }

        val bottomPills = listOf<BottomPill?>(
            BottomPill("Mark Read", R.drawable.notif_btn_slate, R.color.notif_slate_fg, sampleDismissPending),
            middlePill,
            BottomPill("Delete", R.drawable.notif_btn_rose, R.color.notif_rose_fg, sampleDismissPending)
        )

        applySmartStyle(
            context = context,
            builder = builder,
            summary = summary,
            hintText = if (isExpandedStep) {
                "Sample preview • Tap again to open $appName"
            } else {
                "Sample preview • Tap to show full message"
            },
            collapsedInlineActions = collapsedInline,
            expandedInlineActions = expandedInline,
            bottomPills = bottomPills,
            fullBodyText = sampleBody(sample),
            showFullBody = isExpandedStep,
            rootClickPending = if (isExpandedStep) openPending else expandPending
        )

        return runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            true
        }.getOrDefault(false)
    }

    enum class SampleNotificationPreset(val label: String) {
        OTP("OTP"),
        DEBIT("Debit"),
        CREDIT("Credit"),
        BALANCE("Balance"),
        BILL("Bill"),
        TRAVEL("Travel"),
        MOVIE("Movie"),
        DELIVERY("Delivery"),
        APPOINTMENT("Appt")
    }

    fun sampleBody(preset: SampleNotificationPreset): String = when (preset) {
        SampleNotificationPreset.OTP -> "Your OTP for HDFC Bank NetBanking login is 482913. Do not share this OTP with anyone. Valid for 10 mins."
        SampleNotificationPreset.DEBIT -> "INR 2,450.00 debited from A/C XX9012 via UPI to Zomato on 25-12-26. UPI Ref 436190823412. Avl Bal: INR 48,120.50."
        SampleNotificationPreset.CREDIT -> "Your A/c XX1234 is credited with INR 85,000.00 on 25-Dec-26 by NEFT from ACME Corp. UTR HDFCN26123456. Avl Bal: INR 1,12,450.00."
        SampleNotificationPreset.BALANCE -> "Available balance in your HDFC Bank A/c XX1234 as on 25 Dec is INR 1,24,500.00. Download app to view statement."
        SampleNotificationPreset.BILL -> "Your Airtel broadband bill of Rs. 1,178 is due on 05 Jan 2027."
        SampleNotificationPreset.TRAVEL -> "PNR 4521897634 Train No 12952 confirmed for 29 Dec 2026 at 16:55 from MMCT to NDLS. Coach B4 Seat 22."
        SampleNotificationPreset.MOVIE -> "Movie ticket confirmed! BookMyShow showtime on 30 Dec at 07:30 PM, PVR Orion Mall, Seat F12."
        SampleNotificationPreset.DELIVERY -> "Your Amazon package is out for delivery today by 6 PM. Share OTP 4821 with agent at 9820011223."
        SampleNotificationPreset.APPOINTMENT -> "Reminder: Appointment with Dr. Nair confirmed for 30 Dec at 11:00 AM. Call 080-45678901 to reschedule."
    }

    fun buildSampleSummary(
        preset: SampleNotificationPreset,
        use24Hour: Boolean = false
    ): SmartNotificationSummary? {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val body = sampleBody(preset)
        return when (preset) {
            SampleNotificationPreset.OTP -> TransactionSummaryExtractor.extract(
                address = "VK-HDFCBK-S",
                displayName = "VK-HDFCBK-S",
                body = body,
                category = SmsCategory.TRANSACTIONS,
                otpCode = "482913",
                referenceTimeMillis = now,
                zoneId = zone,
                use24Hour = use24Hour
            )
            SampleNotificationPreset.DEBIT -> TransactionSummaryExtractor.extract(
                address = "AD-ICICIB-T",
                displayName = "AD-ICICIB-T",
                body = body,
                category = SmsCategory.TRANSACTIONS,
                otpCode = null,
                referenceTimeMillis = now,
                zoneId = zone,
                use24Hour = use24Hour
            )
            SampleNotificationPreset.CREDIT -> TransactionSummaryExtractor.extract(
                address = "VK-HDFCBK-T",
                displayName = "VK-HDFCBK-T",
                body = body,
                category = SmsCategory.TRANSACTIONS,
                otpCode = null,
                referenceTimeMillis = now,
                zoneId = zone,
                use24Hour = use24Hour
            )
            SampleNotificationPreset.BALANCE -> TransactionSummaryExtractor.extract(
                address = "AD-HDFCBK-S",
                displayName = "AD-HDFCBK-S",
                body = body,
                category = SmsCategory.TRANSACTIONS,
                otpCode = null,
                referenceTimeMillis = now,
                zoneId = zone,
                use24Hour = use24Hour
            )
            SampleNotificationPreset.BILL -> TransactionSummaryExtractor.fromReminder(
                title = "AIRTEL bill due (₹1,178)",
                details = body,
                type = ReminderType.BILL,
                dueAtMillis = now + TimeUnit.DAYS.toMillis(3),
                amountText = "₹1,178",
                referenceCode = null,
                sourceAddress = "JM-AIRTEL-S",
                zoneId = zone,
                use24Hour = use24Hour
            )
            SampleNotificationPreset.TRAVEL -> TransactionSummaryExtractor.extract(
                address = "AX-IRCTCI-T",
                displayName = "AX-IRCTCI-T",
                body = body,
                category = SmsCategory.TRANSACTIONS,
                otpCode = null,
                referenceTimeMillis = now,
                zoneId = zone,
                use24Hour = use24Hour
            )
            SampleNotificationPreset.MOVIE -> TransactionSummaryExtractor.extract(
                address = "BG-BMSHOW-S",
                displayName = "BG-BMSHOW-S",
                body = body,
                category = SmsCategory.TRANSACTIONS,
                otpCode = null,
                referenceTimeMillis = now,
                zoneId = zone,
                use24Hour = use24Hour
            )
            SampleNotificationPreset.DELIVERY -> TransactionSummaryExtractor.extract(
                address = "VM-AMAZON-S",
                displayName = "VM-AMAZON-S",
                body = body,
                category = SmsCategory.TRANSACTIONS,
                otpCode = "4821",
                referenceTimeMillis = now,
                zoneId = zone,
                use24Hour = use24Hour
            )
            SampleNotificationPreset.APPOINTMENT -> TransactionSummaryExtractor.extract(
                address = "VK-APOLLO-S",
                displayName = "VK-APOLLO-S",
                body = body,
                category = SmsCategory.TRANSACTIONS,
                otpCode = null,
                referenceTimeMillis = now,
                zoneId = zone,
                use24Hour = use24Hour
            )
        }
    }

    private fun applyInlineActions(
        context: Context,
        views: RemoteViews,
        inlineActions: List<InlineAction>
    ) {
        val visible = inlineActions.take(2)
        if (visible.isEmpty()) {
            views.setViewVisibility(R.id.notif_inline_actions, View.GONE)
            return
        }
        views.setViewVisibility(R.id.notif_inline_actions, View.VISIBLE)
        val buttonIds = listOf(R.id.notif_action_1, R.id.notif_action_2)
        buttonIds.forEachIndexed { idx, viewId ->
            val act = visible.getOrNull(idx)
            if (act != null) {
                views.setViewVisibility(viewId, View.VISIBLE)
                views.setImageViewResource(viewId, act.iconRes)
                views.setInt(viewId, "setBackgroundResource", act.bgRes)
                views.setInt(viewId, "setColorFilter", ContextCompat.getColor(context, act.fgColorRes))
                views.setContentDescription(viewId, act.contentDescription)
                views.setOnClickPendingIntent(viewId, act.pendingIntent)
            } else {
                views.setViewVisibility(viewId, View.GONE)
            }
        }
    }

    private fun applyBottomPills(
        context: Context,
        views: RemoteViews,
        pills: List<BottomPill?>
    ) {
        if (pills.all { it == null }) {
            views.setViewVisibility(R.id.notif_pill_bar, View.GONE)
            return
        }
        views.setViewVisibility(R.id.notif_pill_bar, View.VISIBLE)
        val ids = listOf(R.id.notif_pill_1, R.id.notif_pill_2, R.id.notif_pill_3)
        ids.forEachIndexed { idx, viewId ->
            val pill = pills.getOrNull(idx)
            if (pill != null) {
                views.setViewVisibility(viewId, View.VISIBLE)
                views.setTextViewText(viewId, pill.label)
                views.setInt(viewId, "setBackgroundResource", pill.bgRes)
                views.setTextColor(viewId, ContextCompat.getColor(context, pill.fgColorRes))
                views.setOnClickPendingIntent(viewId, pill.pendingIntent)
            } else {
                // Keep exact slot width reserved so Slot 1 (Mark Read) & Slot 3 (Delete) never shift
                views.setViewVisibility(viewId, View.INVISIBLE)
            }
        }
    }

    private fun applySmartStyle(
        context: Context,
        builder: NotificationCompat.Builder,
        summary: SmartNotificationSummary,
        hintText: String,
        collapsedInlineActions: List<InlineAction> = emptyList(),
        expandedInlineActions: List<InlineAction> = collapsedInlineActions,
        bottomPills: List<BottomPill?> = emptyList(),
        fullBodyText: String = summary.fallbackText,
        showFullBody: Boolean = false,
        rootClickPending: PendingIntent? = null
    ) {
        val (badgeBgRes, badgeFgRes) = badgeStyleFor(summary)
        val badgeFgColor = ContextCompat.getColor(context, badgeFgRes)
        val headlineColor = when (summary.kind) {
            NotificationKind.DEBIT -> ContextCompat.getColor(context, R.color.notif_debit_headline)
            NotificationKind.CREDIT -> ContextCompat.getColor(context, R.color.notif_credit_headline)
            else -> ContextCompat.getColor(context, R.color.notif_text_primary)
        }
        val subtleColor = ContextCompat.getColor(context, R.color.notif_text_subtle)

        val collapsed = RemoteViews(context.packageName, R.layout.notif_transaction_collapsed).apply {
            if (rootClickPending != null) {
                setOnClickPendingIntent(R.id.notif_root, rootClickPending)
            }
            setTextViewText(R.id.notif_badge, summary.badgeLabel)
            setInt(R.id.notif_badge, "setBackgroundResource", badgeBgRes)
            setTextColor(R.id.notif_badge, badgeFgColor)
            setTextViewText(R.id.notif_sender, summary.senderLabel)

            if (showFullBody && fullBodyText.isNotBlank()) {
                setViewVisibility(R.id.notif_suffix, View.GONE)
                setViewVisibility(R.id.notif_collapsed_metrics, View.GONE)
                setViewVisibility(R.id.notif_collapsed_full_body, View.VISIBLE)
                setTextViewText(R.id.notif_collapsed_full_body, fullBodyText)
            } else {
                setViewVisibility(R.id.notif_collapsed_full_body, View.GONE)
                setViewVisibility(R.id.notif_collapsed_metrics, View.VISIBLE)

                if (!summary.headlineSuffix.isNullOrBlank()) {
                    setTextViewText(R.id.notif_suffix, summary.headlineSuffix)
                    setViewVisibility(R.id.notif_suffix, View.VISIBLE)
                } else {
                    setViewVisibility(R.id.notif_suffix, View.GONE)
                }

                if (summary.isMonospaceHeadline) {
                    setViewVisibility(R.id.notif_headline, View.GONE)
                    setViewVisibility(R.id.notif_headline_otp, View.VISIBLE)
                    setTextViewText(R.id.notif_headline_otp, summary.headline)
                } else {
                    setViewVisibility(R.id.notif_headline_otp, View.GONE)
                    setViewVisibility(R.id.notif_headline, View.VISIBLE)
                    setTextViewText(R.id.notif_headline, summary.headline)
                    setTextColor(R.id.notif_headline, headlineColor)
                }

                setTextViewText(R.id.notif_subtitle, summary.subtitle)
            }
            applyInlineActions(context, this, collapsedInlineActions)
        }

        val expanded = RemoteViews(context.packageName, R.layout.notif_transaction_expanded).apply {
            if (rootClickPending != null) {
                setOnClickPendingIntent(R.id.notif_root, rootClickPending)
            }
            setTextViewText(R.id.notif_badge, summary.badgeLabel)
            setInt(R.id.notif_badge, "setBackgroundResource", badgeBgRes)
            setTextColor(R.id.notif_badge, badgeFgColor)
            setTextViewText(R.id.notif_sender, summary.senderLabel)

            if (summary.isMonospaceHeadline) {
                setViewVisibility(R.id.notif_headline, View.GONE)
                setViewVisibility(R.id.notif_headline_otp, View.VISIBLE)
                setTextViewText(R.id.notif_headline_otp, summary.headline)
            } else {
                setViewVisibility(R.id.notif_headline_otp, View.GONE)
                setViewVisibility(R.id.notif_headline, View.VISIBLE)
                setTextViewText(R.id.notif_headline, summary.headline)
                setTextColor(R.id.notif_headline, headlineColor)
            }

            if (!summary.headlineSuffix.isNullOrBlank()) {
                setTextViewText(R.id.notif_suffix, summary.headlineSuffix)
                setViewVisibility(R.id.notif_suffix, View.VISIBLE)
                setTextColor(
                    R.id.notif_suffix,
                    if (summary.kind == NotificationKind.BILL_DUE) badgeFgColor else subtleColor
                )
            } else {
                setViewVisibility(R.id.notif_suffix, View.GONE)
            }

            applyInlineActions(context, this, expandedInlineActions)

            val rowTriples = listOf(
                Triple(R.id.notif_row_1, R.id.notif_row_1_label, R.id.notif_row_1_value),
                Triple(R.id.notif_row_2, R.id.notif_row_2_label, R.id.notif_row_2_value),
                Triple(R.id.notif_row_3, R.id.notif_row_3_label, R.id.notif_row_3_value),
                Triple(R.id.notif_row_4, R.id.notif_row_4_label, R.id.notif_row_4_value)
            )
            if (showFullBody && fullBodyText.isNotBlank()) {
                setViewVisibility(R.id.notif_divider, View.VISIBLE)
                rowTriples.forEach { (containerId, _, _) ->
                    setViewVisibility(containerId, View.GONE)
                }
                setViewVisibility(R.id.notif_full_body, View.VISIBLE)
                setTextViewText(R.id.notif_full_body, fullBodyText)
            } else {
                setViewVisibility(R.id.notif_full_body, View.GONE)
                // Keep up to 3 detail rows when bottom pill bar is visible so total height stays comfortable
                val maxRows = if (bottomPills.any { it != null }) 3 else 4
                val rows = summary.detailRows.take(maxRows)
                setViewVisibility(R.id.notif_divider, if (rows.isNotEmpty()) View.VISIBLE else View.GONE)
                rowTriples.forEachIndexed { idx, (containerId, labelId, valueId) ->
                    if (idx < rows.size) {
                        setViewVisibility(containerId, View.VISIBLE)
                        setTextViewText(labelId, rows[idx].first)
                        setTextViewText(valueId, rows[idx].second)
                    } else {
                        setViewVisibility(containerId, View.GONE)
                    }
                }
            }
            setTextViewText(R.id.notif_hint, hintText)
            applyBottomPills(context, this, bottomPills)
        }

        builder
            .setContentTitle(summary.fallbackTitle)
            .setContentText(if (showFullBody) fullBodyText else summary.fallbackText)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(collapsed)
            .setCustomBigContentView(expanded)
    }

    private fun badgeStyleFor(summary: SmartNotificationSummary): Pair<Int, Int> = when (summary.kind) {
        NotificationKind.OTP -> R.drawable.notif_pill_sky to R.color.notif_sky_fg
        NotificationKind.DEBIT -> R.drawable.notif_pill_rose to R.color.notif_rose_fg
        NotificationKind.CREDIT -> R.drawable.notif_pill_emerald to R.color.notif_emerald_fg
        NotificationKind.BALANCE -> R.drawable.notif_pill_teal to R.color.notif_teal_fg
        NotificationKind.BILL_DUE -> R.drawable.notif_pill_amber to R.color.notif_amber_fg
        NotificationKind.TRAVEL -> R.drawable.notif_pill_sky to R.color.notif_sky_fg
        NotificationKind.MOVIE -> R.drawable.notif_pill_violet to R.color.notif_violet_fg
        NotificationKind.DELIVERY -> R.drawable.notif_pill_teal to R.color.notif_teal_fg
        NotificationKind.APPOINTMENT, NotificationKind.REMINDER -> R.drawable.notif_pill_emerald to R.color.notif_emerald_fg
        NotificationKind.TRANSACTION -> if (summary.badgeLabel == "PAID") {
            R.drawable.notif_pill_emerald to R.color.notif_emerald_fg
        } else {
            R.drawable.notif_pill_slate to R.color.notif_slate_fg
        }
    }

    private fun buttonStyleFor(summary: SmartNotificationSummary): Pair<Int, Int> = when (summary.kind) {
        NotificationKind.OTP -> R.drawable.notif_btn_sky to R.color.notif_sky_fg
        NotificationKind.DEBIT -> R.drawable.notif_btn_rose to R.color.notif_rose_fg
        NotificationKind.CREDIT -> R.drawable.notif_btn_emerald to R.color.notif_emerald_fg
        NotificationKind.BALANCE -> R.drawable.notif_btn_teal to R.color.notif_teal_fg
        NotificationKind.BILL_DUE -> R.drawable.notif_btn_amber to R.color.notif_amber_fg
        NotificationKind.TRAVEL -> R.drawable.notif_btn_sky to R.color.notif_sky_fg
        else -> R.drawable.notif_btn_slate to R.color.notif_slate_fg
    }
}
