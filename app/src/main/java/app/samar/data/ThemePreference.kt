package app.samar.data

import android.content.Context
import id.hahostudio.compose.HahoThemeId

enum class ThemeMode { System, Light, Dark }

/** samar's own colour theme: the one it starts in, shown first in Settings. */
val SAMAR_THEME = HahoThemeId.Cobalt

/** Remembers the light/dark mode and colour theme choice from Settings on the device. */
class ThemePreference(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun load(): ThemeMode =
        prefs.getString(KEY_MODE, null)
            ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.System

    fun save(mode: ThemeMode) {
        prefs.edit().putString(KEY_MODE, mode.name).apply()
    }

    fun loadTheme(): HahoThemeId =
        HahoThemeId.fromId(prefs.getString(KEY_COLOURS, null), default = SAMAR_THEME)

    fun saveTheme(theme: HahoThemeId) {
        prefs.edit().putString(KEY_COLOURS, theme.id).apply()
    }

    private companion object {
        const val KEY_MODE = "theme"
        const val KEY_COLOURS = "colours"
    }
}
