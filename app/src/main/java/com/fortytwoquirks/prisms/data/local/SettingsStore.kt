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
import com.fortytwoquirks.prisms.domain.FontSizeOption
import com.fortytwoquirks.prisms.domain.SwipeAction
import com.fortytwoquirks.prisms.domain.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "prisms_prefs")

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.AMOLED,
    val accentTheme: AccentTheme = AccentTheme.SKY,
    val fontSize: FontSizeOption = FontSizeOption.NORMAL,
    val autoCleanRules: AutoCleanRules = AutoCleanRules(),
    val silencePromotions: Boolean = true,
    val autoCreateReminders: Boolean = true,
    val swapMenuBars: Boolean = false,
    val leftSwipeAction: SwipeAction = SwipeAction.TAB_CHANGE,
    val rightSwipeAction: SwipeAction = SwipeAction.TAB_CHANGE,
    val edgeTabSwipeEnabled: Boolean = true,
    val edgeStripWidthDp: Int = 20,
    val archivedThreadIds: Set<Long> = emptySet(),
    val lastCleanupMillis: Long = 0L,
    val lastBackupMillis: Long = 0L,
    val driveBackupEnabled: Boolean = false
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val FONT_SIZE = stringPreferencesKey("font_size")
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
        val LAST_CLEANUP_MS = longPreferencesKey("last_cleanup_ms")
        val LAST_BACKUP_MS = longPreferencesKey("last_backup_ms")
        val DRIVE_BACKUP_ENABLED = booleanPreferencesKey("drive_backup_enabled")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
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
            autoCleanRules = AutoCleanRules(
                promoDays = prefs[Keys.PROMO_CLEAN_DAYS] ?: 30,
                otpDays = prefs[Keys.OTP_CLEAN_DAYS] ?: 3,
                blockedDays = prefs[Keys.BLOCKED_CLEAN_DAYS] ?: 7
            ),
            silencePromotions = prefs[Keys.SILENCE_PROMOS] ?: true,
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

    suspend fun setAutoCleanRules(rules: AutoCleanRules) {
        context.dataStore.edit {
            it[Keys.PROMO_CLEAN_DAYS] = rules.promoDays
            it[Keys.OTP_CLEAN_DAYS] = rules.otpDays
            it[Keys.BLOCKED_CLEAN_DAYS] = rules.blockedDays
        }
    }

    suspend fun setSilencePromotions(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SILENCE_PROMOS] = enabled }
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
