package com.reguerta.user.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

internal val LocalReguertaDarkTheme = compositionLocalOf { false }

private val DarkColorScheme = darkColorScheme(
    primary = ColorActionPrimaryDefaultDark,
    onPrimary = ColorActionOnPrimaryDark,
    secondary = ColorSurfaceSecondaryDefaultDark,
    tertiary = ColorFeedbackWarningDefaultDark,
    background = ColorSurfacePrimaryDefaultDark,
    surface = ColorSurfacePrimaryDefaultDark,
    onBackground = ColorTextPrimaryDefaultDark,
    onSurface = ColorTextPrimaryDefaultDark,
    error = ColorFeedbackErrorDefaultDark,
    onError = ColorActionOnPrimaryDark,
    outline = ColorBorderSubtleDark,
    scrim = ColorDialogBackDark,
)

private val LightColorScheme = lightColorScheme(
    primary = ColorActionPrimaryDefaultLight,
    onPrimary = ColorActionOnPrimaryLight,
    secondary = ColorSurfaceSecondaryDefaultLight,
    tertiary = ColorFeedbackWarningDefaultLight,
    background = ColorSurfacePrimaryDefaultLight,
    surface = ColorSurfacePrimaryDefaultLight,
    onBackground = ColorTextPrimaryDefaultLight,
    onSurface = ColorTextPrimaryDefaultLight,
    error = ColorFeedbackErrorDefaultLight,
    onError = ColorActionOnPrimaryLight,
    outline = ColorBorderSubtleLight,
    scrim = ColorDialogBackLight,
)

@Composable
fun ReguertaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Keep explicit app branding by default; can be enabled if product decides.
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val adaptiveProfile = rememberReguertaAdaptiveProfile()
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val tokens = remember(adaptiveProfile) {
        ReguertaTokens().scaled(adaptiveProfile.tokenScale)
    }
    val typography = remember(adaptiveProfile.typographyScale) {
        reguertaTypography(scale = adaptiveProfile.typographyScale)
    }

    CompositionLocalProvider(
        LocalReguertaTokens provides tokens,
        LocalReguertaAdaptiveProfile provides adaptiveProfile,
        LocalReguertaDarkTheme provides darkTheme,
    ) {
        MaterialTheme(
            colorScheme = colorScheme.withSemanticSurfaceDefaults(),
            typography = typography,
            content = content,
        )
    }
}

private fun ColorScheme.withSemanticSurfaceDefaults(): ColorScheme =
    copy(
        surfaceVariant = secondary,
        onSurfaceVariant = onSurface,
        surfaceContainer = surface,
        surfaceContainerHigh = secondary,
        surfaceContainerLowest = surface,
    )
