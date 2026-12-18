package io.github.korrozyf.mychecklists.util

import android.content.Context
import android.content.res.Configuration
import io.github.korrozyf.mychecklists.data.AppSettings
import java.util.Locale

/**
 * Context using the language chosen in the app. Activities get it from AppCompat; widgets and
 * notifications run outside an activity and need this explicit wrapper.
 */
fun Context.localized(): Context {
    val locale = Locale.forLanguageTag(AppSettings.storedLanguage(this))
    val config = Configuration(resources.configuration)
    config.setLocale(locale)
    return createConfigurationContext(config)
}

fun Context.appLocale(): Locale = Locale.forLanguageTag(AppSettings.storedLanguage(this))
