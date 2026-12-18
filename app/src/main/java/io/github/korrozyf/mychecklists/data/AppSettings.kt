package io.github.korrozyf.mychecklists.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    /** "en" or "fr". English is the default, whatever the language of the phone. */
    val language: String = DEFAULT_LANGUAGE,
) {
    companion object {
        const val DEFAULT_LANGUAGE = "en"
        val SUPPORTED_LANGUAGES = listOf("en", "fr")
    }
}

/** Small user preferences kept in SharedPreferences. */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    private fun read() = Settings(
        theme = runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME, null) ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM),
        dynamicColor = prefs.getBoolean(KEY_DYNAMIC, true),
        language = languageOf(prefs.getString(KEY_LANGUAGE, null)),
    )

    fun setTheme(theme: ThemeMode) = update { it.copy(theme = theme) }
    fun setDynamicColor(enabled: Boolean) = update { it.copy(dynamicColor = enabled) }
    fun setLanguage(language: String) = update { it.copy(language = languageOf(language)) }

    private fun update(transform: (Settings) -> Settings) {
        val s = transform(_settings.value)
        prefs.edit()
            .putString(KEY_THEME, s.theme.name)
            .putBoolean(KEY_DYNAMIC, s.dynamicColor)
            .putString(KEY_LANGUAGE, s.language)
            .apply()
        _settings.value = s
    }

    companion object {
        private const val PREFS = "settings"
        private const val KEY_THEME = "theme"
        private const val KEY_DYNAMIC = "dynamic_color"
        private const val KEY_LANGUAGE = "language"

        fun languageOf(tag: String?): String {
            val lang = tag?.substringBefore('-')?.lowercase()
            return if (lang in Settings.SUPPORTED_LANGUAGES) lang!! else Settings.DEFAULT_LANGUAGE
        }

        /** Reads the language without instantiating the settings holder (widgets, notifications). */
        fun storedLanguage(context: Context): String =
            languageOf(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LANGUAGE, null))
    }
}
