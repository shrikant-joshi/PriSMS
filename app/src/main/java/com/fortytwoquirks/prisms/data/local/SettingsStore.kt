package com.fortytwoquirks.prisms.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.fortytwoquirks.prisms.domain.AccentTheme
import com.fortytwoquirks.prisms.domain.AutoCleanRules
import com.fortytwoquirks.prisms.domain.DEFAULT_QUICK_REPLY_PILLS
import com.fortytwoquirks.prisms.domain.FontSizeOption
import com.fortytwoquirks.prisms.domain.LaunchFolder
import com.fortytwoquirks.prisms.domain.NotificationPreferences
import com.fortytwoquirks.prisms.domain.SwipeAction
import com.fortytwoquirks.prisms.domain.ThemeMode
import com.fortytwoquirks.prisms.domain.TimeFormatOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "prisms_prefs")

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.AMOLED,
    val accentTheme: AccentTheme = AccentTheme.SKY,
    val fontSize: FontSizeOption = FontSizeOption.NORMAL,
    val timeFormat: TimeFormatOption = TimeFormatOption.SYSTEM,
    val launchFolder: LaunchFolder = LaunchFolder.PERSONAL,
    val signatureEnabled: Boolean = false,
    val signatureText: String = "",
    val quickReplyPills: List<String> = DEFAULT_QUICK_REPLY_PILLS,
    val notificationPrefs: NotificationPreferences = NotificationPreferences(),
    val autoCleanRules: AutoCleanRules = AutoCleanRules(),
    val silencePromotions: Boolean = true,
    val autoCreateReminders: Boolean = true,
    val swapMenuBars: Boolean = false,
    val leftSwipeAction: SwipeAction = SwipeAction.TAB_CHANGE,
    val rightSwipeAction: SwipeAction = SwipeAction.TAB_CHANGE,
    val edgeTabSwipeEnabled: Boolean = true,
    val edgeStripWidthDp: Int = 20,
    val archivedThreadIds: Set<Long> = emptySet(),
    val markedUnreadThreadIds: Set<Long> = emptySet(),
    val unreadNudgeIntervalHours: Int = 0,
    val unreadNudgeIncludePersonal: Boolean = false,
    val lastCleanupMillis: Long = 0L,
    val lastBackupMillis: Long = 0L,
    val driveBackupEnabled: Boolean = false
)

class SettingsStore(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val FONT_SIZE = stringPreferencesKey("font_size")
        val TIME_FORMAT = stringPreferencesKey("time_format")
        val LAUNCH_FOLDER = stringPreferencesKey("launch_folder")
        val SIGNATURE_ENABLED = booleanPreferencesKey("signature_enabled")
        val SIGNATURE_TEXT = stringPreferencesKey("signature_text")
        val QUICK_REPLY_PILLS = stringPreferencesKey("quick_reply_pills_json")
        val NOTIFICATION_PREFS = stringPreferencesKey("notification_prefs_json")
        val PROMO_CLEAN_DAYS = intPreferencesKey("promo_clean_days")
        val OTP_CLEAN_DAYS = intPreferencesKey("otp_clean_days")
        val BLOCKED_CLEAN_DAYS = intPreferencesKey("blocked_clean_days")
        val SILENCE_PROMOS = booleanPreferencesKey("silence_promos")
        val AUTO_REMINDERS = booleanPreferencesKey("auto_reminders")
        val SWAP_MENU_BARS = booleanPreferencesKey("swap_menu_bars")
        val LEFT_SWIPE = stringPreferencesKey("left_swipe_action")
        val RIGHT_SWIPE = stringPreferencesKey("right_swipe_action")
        val EDGE_TAB_SWIPE = booleanPreferencesKey("edge_tab_swipe_enabled")
        val EDGE_STRIP_DP = intPreferencesKey("edge_strip_width_dp")
        val ARCHIVED_THREADS = stringSetPreferencesKey("archived_thread_ids")
        val MARKED_UNREAD_THREADS = stringSetPreferencesKey("marked_unread_thread_ids")
        val UNREAD_NUDGE_INTERVAL_HOURS = intPreferencesKey("unread_nudge_interval_hours")
        val UNREAD_NUDGE_INCLUDE_PERSONAL = booleanPreferencesKey("unread_nudge_include_personal")
        val LAST_CLEANUP_MS = longPreferencesKey("last_cleanup_ms")
        val LAST_BACKUP_MS = longPreferencesKey("last_backup_ms")
        val DRIVE_BACKUP_ENABLED = booleanPreferencesKey("drive_backup_enabled")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val legacySilencePromos = prefs[Keys.SILENCE_PROMOS] ?: true
        val notifPrefs = prefs[Keys.NOTIFICATION_PREFS]?.let { raw ->
            runCatching { json.decodeFromString<NotificationPreferences>(raw) }.getOrNull()
        } ?: NotificationPreferences(notifyPromotions = !legacySilencePromos)

        val quickPills = prefs[Keys.QUICK_REPLY_PILLS]?.let { raw ->
            runCatching { json.decodeFromString<List<String>>(raw) }
                .getOrNull()
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
        }?.takeIf { it.isNotEmpty() } ?: DEFAULT_QUICK_REPLY_PILLS

        AppSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrDefault(ThemeMode.AMOLED)
            } ?: ThemeMode.AMOLED,
            accentTheme = prefs[Keys.ACCENT_THEME]?.let {
                runCatching { AccentTheme.valueOf(it) }.getOrDefault(AccentTheme.SKY)
            } ?: AccentTheme.SKY,
            fontSize = prefs[Keys.FONT_SIZE]?.let {
                runCatching { FontSizeOption.valueOf(it) }.getOrDefault(FontSizeOption.NORMAL)
            } ?: FontSizeOption.NORMAL,
            timeFormat = prefs[Keys.TIME_FORMAT]?.let {
                runCatching { TimeFormatOption.valueOf(it) }.getOrDefault(TimeFormatOption.SYSTEM)
            } ?: TimeFormatOption.SYSTEM,
            launchFolder = prefs[Keys.LAUNCH_FOLDER]?.let {
                runCatching { LaunchFolder.valueOf(it) }.getOrDefault(LaunchFolder.PERSONAL)
            } ?: LaunchFolder.PERSONAL,
            signatureEnabled = prefs[Keys.SIGNATURE_ENABLED] ?: false,
            signatureText = prefs[Keys.SIGNATURE_TEXT].orEmpty(),
            quickReplyPills = quickPills,
            notificationPrefs = notifPrefs,
            autoCleanRules = AutoCleanRules(
                promoDays = prefs[Keys.PROMO_CLEAN_DAYS] ?: 30,
                otpDays = prefs[Keys.OTP_CLEAN_DAYS] ?: 3,
                blockedDays = prefs[Keys.BLOCKED_CLEAN_DAYS] ?: 7
            ),
            silencePromotions = !notifPrefs.notifyPromotions,
            autoCreateReminders = prefs[Keys.AUTO_REMINDERS] ?: true,
            swapMenuBars = prefs[Keys.SWAP_MENU_BARS] ?: false,
            leftSwipeAction = prefs[Keys.LEFT_SWIPE]?.let {
                runCatching { SwipeAction.valueOf(it) }.getOrDefault(SwipeAction.TAB_CHANGE)
            } ?: SwipeAction.TAB_CHANGE,
            rightSwipeAction = prefs[Keys.RIGHT_SWIPE]?.let {
                runCatching { SwipeAction.valueOf(it) }.getOrDefault(SwipeAction.TAB_CHANGE)
            } ?: SwipeAction.TAB_CHANGE,
            edgeTabSwipeEnabled = prefs[Keys.EDGE_TAB_SWIPE] ?: true,
            edgeStripWidthDp = prefs[Keys.EDGE_STRIP_DP] ?: 20,
            archivedThreadIds = prefs[Keys.ARCHIVED_THREADS]
                ?.mapNotNull { it.toLongOrNull() }
                ?.toSet()
                ?: emptySet(),
            markedUnreadThreadIds = prefs[Keys.MARKED_UNREAD_THREADS]
                ?.mapNotNull { it.toLongOrNull() }
                ?.toSet()
                ?: emptySet(),
            unreadNudgeIntervalHours = prefs[Keys.UNREAD_NUDGE_INTERVAL_HOURS] ?: 0,
            unreadNudgeIncludePersonal = prefs[Keys.UNREAD_NUDGE_INCLUDE_PERSONAL] ?: false,
            lastCleanupMillis = prefs[Keys.LAST_CLEANUP_MS] ?: 0L,
            lastBackupMillis = prefs[Keys.LAST_BACKUP_MS] ?: 0L,
            driveBackupEnabled = prefs[Keys.DRIVE_BACKUP_ENABLED] ?: false
        )
    }

    suspend fun getSnapshot(): AppSettings = settingsFlow.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentTheme(accent: AccentTheme) {
        context.dataStore.edit { it[Keys.ACCENT_THEME] = accent.name }
    }

    suspend fun setFontSize(size: FontSizeOption) {
        context.dataStore.edit { it[Keys.FONT_SIZE] = size.name }
    }

    suspend fun setTimeFormat(format: TimeFormatOption) {
        context.dataStore.edit { it[Keys.TIME_FORMAT] = format.name }
    }

    suspend fun setLaunchFolder(folder: LaunchFolder) {
        context.dataStore.edit { it[Keys.LAUNCH_FOLDER] = folder.name }
    }

    suspend fun setSignature(enabled: Boolean, text: String) {
        context.dataStore.edit {
            it[Keys.SIGNATURE_ENABLED] = enabled
            it[Keys.SIGNATURE_TEXT] = text
        }
    }

    suspend fun setQuickReplyPills(pills: List<String>) {
        val cleaned = pills.map { it.trim() }.filter { it.isNotEmpty() }
        context.dataStore.edit {
            it[Keys.QUICK_REPLY_PILLS] = json.encodeToString(cleaned.ifEmpty { DEFAULT_QUICK_REPLY_PILLS })
        }
    }

    suspend fun setNotificationPreferences(prefs: NotificationPreferences) {
        context.dataStore.edit {
            it[Keys.NOTIFICATION_PREFS] = json.encodeToString(prefs)
            it[Keys.SILENCE_PROMOS] = !prefs.notifyPromotions
        }
    }

    suspend fun setSwapMenuBars(swapped: Boolean) {
        context.dataStore.edit { it[Keys.SWAP_MENU_BARS] = swapped }
    }

    suspend fun setLeftSwipeAction(action: SwipeAction) {
        context.dataStore.edit { it[Keys.LEFT_SWIPE] = action.name }
    }

    suspend fun setRightSwipeAction(action: SwipeAction) {
        context.dataStore.edit { it[Keys.RIGHT_SWIPE] = action.name }
    }

    suspend fun setEdgeTabSwipeEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.EDGE_TAB_SWIPE] = enabled }
    }

    suspend fun setEdgeStripWidthDp(widthDp: Int) {
        context.dataStore.edit { it[Keys.EDGE_STRIP_DP] = widthDp }
    }

    suspend fun setThreadArchived(threadId: Long, archived: Boolean) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.ARCHIVED_THREADS]?.toMutableSet() ?: mutableSetOf()
            if (archived) current.add(threadId.toString()) else current.remove(threadId.toString())
            prefs[Keys.ARCHIVED_THREADS] = current
        }
    }

    suspend fun setArchivedThreadIds(ids: Set<Long>) {
        context.dataStore.edit { it[Keys.ARCHIVED_THREADS] = ids.map { id -> id.toString() }.toSet() }
    }

    suspend fun setThreadMarkedUnread(threadId: Long, markedUnread: Boolean) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.MARKED_UNREAD_THREADS]?.toMutableSet() ?: mutableSetOf()
            if (markedUnread) current.add(threadId.toString()) else current.remove(threadId.toString())
            prefs[Keys.MARKED_UNREAD_THREADS] = current
        }
    }

    suspend fun clearMarkedUnreadThreads(threadIds: Set<Long>) {
        if (threadIds.isEmpty()) return
        val toRemove = threadIds.map { it.toString() }.toSet()
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.MARKED_UNREAD_THREADS]?.toMutableSet() ?: return@edit
            if (current.removeAll(toRemove)) {
                prefs[Keys.MARKED_UNREAD_THREADS] = current
            }
        }
    }

    suspend fun setUnreadNudgeIntervalHours(hours: Int) {
        context.dataStore.edit { it[Keys.UNREAD_NUDGE_INTERVAL_HOURS] = hours.coerceAtLeast(0) }
    }

    suspend fun setUnreadNudgeIncludePersonal(include: Boolean) {
        context.dataStore.edit { it[Keys.UNREAD_NUDGE_INCLUDE_PERSONAL] = include }
    }

    suspend fun setAutoCleanRules(rules: AutoCleanRules) {
        context.dataStore.edit {
            it[Keys.PROMO_CLEAN_DAYS] = rules.promoDays
            it[Keys.OTP_CLEAN_DAYS] = rules.otpDays
            it[Keys.BLOCKED_CLEAN_DAYS] = rules.blockedDays
        }
    }

    suspend fun setSilencePromotions(enabled: Boolean) {
        val current = getSnapshot().notificationPrefs
        setNotificationPreferences(current.copy(notifyPromotions = !enabled))
    }

    suspend fun setAutoCreateReminders(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_REMINDERS] = enabled }
    }

    suspend fun setLastCleanupMillis(millis: Long) {
        context.dataStore.edit { it[Keys.LAST_CLEANUP_MS] = millis }
    }

    suspend fun setLastBackupMillis(millis: Long) {
        context.dataStore.edit { it[Keys.LAST_BACKUP_MS] = millis }
    }

    suspend fun setDriveBackupEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DRIVE_BACKUP_ENABLED] = enabled }
    }
}
