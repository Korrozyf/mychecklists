package io.github.korrozyf.mychecklists.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import io.github.korrozyf.mychecklists.data.Settings
import io.github.korrozyf.mychecklists.data.ThemeMode

private val LightColors = lightColorScheme(
    primary = Color(0xFF2E6A4F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB1F1CF),
    onPrimaryContainer = Color(0xFF002113),
    secondary = Color(0xFF4D6357),
    secondaryContainer = Color(0xFFCFE9D8),
    tertiary = Color(0xFF3D6373),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF95D5B3),
    onPrimary = Color(0xFF003824),
    primaryContainer = Color(0xFF105138),
    onPrimaryContainer = Color(0xFFB1F1CF),
    secondary = Color(0xFFB3CCBD),
    secondaryContainer = Color(0xFF354B40),
    tertiary = Color(0xFFA5CCDF),
)

@Composable
fun isAppInDarkTheme(settings: Settings): Boolean = when (settings.theme) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun MyChecklistsTheme(settings: Settings, content: @Composable () -> Unit) {
    val dark = isAppInDarkTheme(settings)
    val context = LocalContext.current
    val colors = when {
        settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colors, content = content)
}
