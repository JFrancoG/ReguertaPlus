package com.reguerta.user.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

// Semantic color tokens aligned with iOS Color Sets.
val ColorActionPrimaryDefaultLight = Color(0xFF3D681E)
val ColorActionPrimaryDefaultDark = Color(0xFF6DA239)

val ColorActionOnPrimaryLight = Color(0xFFF2F8E1)
val ColorActionOnPrimaryDark = Color(0xFF0F1D0D)
val ColorTextFullButton = Color(0xFF2B3809)

val ColorSurfacePrimaryDefaultLight = Color(0xFFF2F8E1)
val ColorSurfacePrimaryDefaultDark = Color(0xFF0F1D0D)

val ColorSurfaceSecondaryDefaultLight = Color(0xFFDDE5C0)
val ColorSurfaceSecondaryDefaultDark = Color(0xFF1A2B1B)

val ColorTextPrimaryDefaultLight = Color(0xFF2A3B2A)
val ColorTextPrimaryDefaultDark = Color(0xFFD1E1D1)

val ColorBorderSubtleLight = Color(0xFFB9C8A2)
val ColorBorderSubtleDark = Color(0xFF37513B)

val ColorFeedbackErrorDefaultLight = Color(0xFF8D3434)
val ColorFeedbackErrorDefaultDark = Color(0xFFF48787)

val ColorFeedbackWarningDefaultLight = Color(0xFF843800)
val ColorFeedbackWarningDefaultDark = Color(0xFFFFAA70)

val ColorDialogBackLight = Color(0x66938E8E)
val ColorDialogBackDark = Color(0x21FEFFFF)

val ColorSlimShadowLight = Color(0x33000000)
val ColorSlimShadowDark = Color(0x33FFFFFF)

internal val ColorScheme.disabledActionContainerColor: Color
    get() = outline.copy(alpha = 0.5f).compositeOver(surfaceContainerHigh)
