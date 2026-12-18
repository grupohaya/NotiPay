package pe.notipay.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// Modernize Dark Color Scheme
private val ModernizeDarkColorScheme =
        darkColorScheme(
                primary = ModernizePrimary,
                onPrimary = Color.White,
                primaryContainer = ModernizePrimaryVariant,
                onPrimaryContainer = ModernizePrimaryLight,
                secondary = ModernizeSecondary,
                onSecondary = Color.White,
                secondaryContainer = ModernizeSecondaryVariant,
                onSecondaryContainer = ModernizeSecondaryLight,
                tertiary = ModernizeAccent2,
                onTertiary = Color.White,
                tertiaryContainer = ModernizeAccent3,
                onTertiaryContainer = Color.White,
                error = ModernizeError,
                onError = Color.White,
                errorContainer = ModernizeErrorLight,
                onErrorContainer = ModernizeTextPrimary,
                background = ModernizeBackgroundDark,
                onBackground = ModernizeTextPrimaryDark,
                surface = ModernizeSurfaceDark,
                onSurface = ModernizeTextPrimaryDark,
                surfaceVariant = ModernizeDividerDark,
                onSurfaceVariant = ModernizeTextSecondaryDark,
                outline = ModernizeBorderColorDark,
                outlineVariant = ModernizeDividerDark,
                inverseSurface = ModernizeSurface,
                inverseOnSurface = ModernizeTextPrimary,
                inversePrimary = ModernizePrimaryVariant,
                surfaceTint = ModernizePrimary,
                scrim = Color.Black
        )

// Modernize Light Color Scheme
private val ModernizeLightColorScheme =
        lightColorScheme(
                primary = ModernizePrimary,
                onPrimary = Color.White,
                primaryContainer = ModernizePrimaryLight,
                onPrimaryContainer = ModernizePrimaryVariant,
                secondary = ModernizeSecondary,
                onSecondary = Color.White,
                secondaryContainer = ModernizeSecondaryLight,
                onSecondaryContainer = ModernizeSecondaryVariant,
                tertiary = ModernizeAccent2,
                onTertiary = Color.White,
                tertiaryContainer = ModernizeAccent3,
                onTertiaryContainer = Color.White,
                error = ModernizeError,
                onError = Color.White,
                errorContainer = ModernizeErrorLight,
                onErrorContainer = ModernizeTextPrimary,
                background = ModernizeBackground,
                onBackground = ModernizeTextPrimary,
                surface = ModernizeSurface,
                onSurface = ModernizeTextPrimary,
                surfaceVariant = ModernizeDivider,
                onSurfaceVariant = ModernizeTextSecondary,
                outline = ModernizeBorderColor,
                outlineVariant = ModernizeDivider,
                inverseSurface = ModernizeSurfaceDark,
                inverseOnSurface = ModernizeTextPrimaryDark,
                inversePrimary = ModernizePrimaryLight,
                surfaceTint = ModernizePrimary,
                scrim = Color.Black
        )

@Composable
fun NotiPayTheme(
        darkTheme: Boolean = isSystemInDarkTheme(),
        // Dynamic color is available on Android 12+
        dynamicColor: Boolean = false, // Disabled by default to use Modernize colors
        content: @Composable () -> Unit
) {
    val colorScheme =
            when {
                dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                    val context = LocalContext.current
                    if (darkTheme) dynamicDarkColorScheme(context)
                    else dynamicLightColorScheme(context)
                }
                darkTheme -> ModernizeDarkColorScheme
                else -> ModernizeLightColorScheme
            }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = ModernizeShapes,
            content = content
    )
}
