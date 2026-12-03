package app.lastcall.android.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val LastCallRed = Color(0xFFE5484D)

private val LightColors = lightColorScheme(
    primary = LastCallRed,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD8),
    onPrimaryContainer = Color(0xFF410006),
    secondary = Color(0xFF775654),
    background = Color(0xFFFFFBFF),
    surface = Color(0xFFFFFBFF),
    surfaceVariant = Color(0xFFF5DDDB),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF8A8C),
    onPrimary = Color(0xFF68000F),
    primaryContainer = Color(0xFF93101E),
    onPrimaryContainer = Color(0xFFFFDAD8),
    secondary = Color(0xFFE7BDB9),
    background = Color(0xFF201A1A),
    surface = Color(0xFF201A1A),
    surfaceVariant = Color(0xFF534342),
)

@Composable
fun LastCallTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content
    )
}
