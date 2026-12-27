package br.com.cestinha.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode {
    DARK, LIGHT;

    companion object {
        fun from(value: String?): ThemeMode = if (value == "light") LIGHT else DARK
    }
}

/** Reminder leads (minutes before tip-off) offered in Settings for "Marcar pra assistir". */
val REMINDER_LEAD_OPTIONS = listOf(15, 30, 60, 120)

class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val _theme = MutableStateFlow(ThemeMode.from(prefs.getString(KEY_THEME, null)))
    val theme: StateFlow<ThemeMode> = _theme.asStateFlow()
    private val _reminderLead = MutableStateFlow(normalizeLead(prefs.getInt(KEY_LEAD, 30)))
    val reminderLead: StateFlow<Int> = _reminderLead.asStateFlow()

    fun setTheme(mode: ThemeMode) {
        _theme.value = mode
        prefs.edit().putString(KEY_THEME, mode.name.lowercase()).apply()
    }

    fun setReminderLead(minutes: Int) {
        val value = normalizeLead(minutes)
        _reminderLead.value = value
        prefs.edit().putInt(KEY_LEAD, value).apply()
    }

    companion object {
        const val PREFS = "cestinha_settings"
        const val KEY_THEME = "theme"
        const val KEY_LEAD = "reminder_lead_minutes"

        fun normalizeLead(minutes: Int): Int = if (minutes in REMINDER_LEAD_OPTIONS) minutes else 30

        fun themeOf(context: Context): ThemeMode = ThemeMode.from(
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_THEME, null)
        )

        fun reminderLeadOf(context: Context): Int = normalizeLead(
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_LEAD, 30)
        )
    }
}
