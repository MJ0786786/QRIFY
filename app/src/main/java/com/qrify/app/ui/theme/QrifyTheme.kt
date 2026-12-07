package com.qrify.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.graphics.Color
import com.qrify.app.data.QrifyViewModel

private val LightColors = lightColorScheme(
    primary = Color(0xFF111827), onPrimary = Color.White,
    secondary = Color(0xFF485365), onSecondary = Color.White,
    background = Color(0xFFF8F9FB), onBackground = Color(0xFF15171A),
    surface = Color.White, onSurface = Color(0xFF15171A),
    surfaceVariant = Color(0xFFF0F2F5), onSurfaceVariant = Color(0xFF596273),
    outline = Color(0xFFE1E4E8), error = Color(0xFFB42318)
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFFF4F6F8), onPrimary = Color(0xFF111827),
    secondary = Color(0xFFC3CAD4), onSecondary = Color(0xFF171A20),
    background = Color(0xFF101216), onBackground = Color(0xFFF4F5F7),
    surface = Color(0xFF171A20), onSurface = Color(0xFFF4F5F7),
    surfaceVariant = Color(0xFF242832), onSurfaceVariant = Color(0xFFBCC3CD),
    outline = Color(0xFF343A45), error = Color(0xFFFFB4AB)
)

@Composable
fun QrifyTheme(viewModel: QrifyViewModel, content: @Composable () -> Unit) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val view = LocalView.current
    val dark = when (prefs.theme) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }
    val colors = if (dark) DarkColors else LightColors
    SideEffect {
        val window = (view.context as? android.app.Activity)?.window
        if (window != null) {
            window.statusBarColor = colors.background.toArgb()
            window.navigationBarColor = colors.background.toArgb()
            val bars = WindowInsetsControllerCompat(window, view)
            bars.isAppearanceLightStatusBars = !dark
            bars.isAppearanceLightNavigationBars = !dark
            WindowCompat.setDecorFitsSystemWindows(window, true)
        }
    }
    MaterialTheme(colorScheme = colors, content = content)
}
