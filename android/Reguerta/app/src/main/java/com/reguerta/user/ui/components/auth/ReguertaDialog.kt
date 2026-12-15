package com.reguerta.user.ui.components.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.reguerta.user.ui.theme.ReguertaThemeTokens

enum class ReguertaDialogType {
    INFO,
    ERROR,
}

data class ReguertaDialogAction(
    val label: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val modifier: Modifier = Modifier,
)

@Composable
fun ReguertaDialog(
    type: ReguertaDialogType,
    title: String,
    message: String?,
    primaryAction: ReguertaDialogAction,
    secondaryAction: ReguertaDialogAction? = null,
    dismissible: Boolean = secondaryAction != null,
    equalWidthActionsAtStandardTextSize: Boolean = false,
    primaryActionColors: ButtonColors? = null,
    onDismissRequest: () -> Unit = {},
) {
    val spacing = ReguertaThemeTokens.spacing
    val dialogTitleStyle = MaterialTheme.typography.headlineMedium.copy(
        fontSize = 24.sp,
        lineHeight = 30.sp,
    )
    val dialogBodyStyle = MaterialTheme.typography.bodyMedium.copy(
        fontSize = 17.sp,
        lineHeight = 24.sp,
    )
    val accentColor = if (type == ReguertaDialogType.ERROR) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }
    val primaryActionTextColor = if (type == ReguertaDialogType.ERROR) {
        MaterialTheme.colorScheme.onError
    } else {
        MaterialTheme.colorScheme.onPrimary
    }
    val dialogShape = RoundedCornerShape(26.dp)
    val dialogTextSecondary = MaterialTheme.colorScheme.onSurfaceVariant
    val density = LocalDensity.current
    val maxDialogHeight = with(density) {
        LocalWindowInfo.current.containerSize.height.toDp() * 0.9f
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnClickOutside = dismissible,
            dismissOnBackPress = dismissible,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .widthIn(max = 336.dp)
                    .heightIn(max = maxDialogHeight),
                shape = dialogShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                tonalElevation = 0.dp,
                shadowElevation = 8.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.xxl, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(weight = 1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.lg),
                    ) {
                        DialogIcon(type = type, accentColor = accentColor)

                        Text(
                            text = title,
                            modifier = Modifier.semantics { heading() },
                            style = dialogTitleStyle,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )

                        if (message != null) {
                            Text(
                                text = message,
                                style = dialogBodyStyle,
                                modifier = Modifier.padding(bottom = spacing.sm),
                                color = dialogTextSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    DialogActions(
                        primaryAction = primaryAction,
                        secondaryAction = secondaryAction,
                        accentColor = accentColor,
                        primaryContentColor = primaryActionTextColor,
                        primaryActionColors = primaryActionColors,
                        equalWidthActionsAtStandardTextSize = equalWidthActionsAtStandardTextSize,
                        modifier = Modifier.padding(top = spacing.lg),
                    )
                }
            }
        }
    }
}

@Composable
private fun DialogActions(
    primaryAction: ReguertaDialogAction,
    secondaryAction: ReguertaDialogAction?,
    accentColor: Color,
    primaryContentColor: Color,
    primaryActionColors: ButtonColors?,
    equalWidthActionsAtStandardTextSize: Boolean,
    modifier: Modifier = Modifier,
) {
    if (secondaryAction == null) {
        DialogActionButton(
            action = primaryAction,
            modifier = modifier,
            accentColor = accentColor,
            primaryContentColor = primaryContentColor,
            isPrimary = true,
            primaryColors = primaryActionColors,
        )
        return
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val actionLayout = resolveReguertaDialogActionLayout(
            availableWidthDp = maxWidth.value,
            fontScale = LocalDensity.current.fontScale,
            primaryLabelLength = primaryAction.label.length,
            secondaryLabelLength = secondaryAction.label.length,
            equalWidthActionsAtStandardTextSize = equalWidthActionsAtStandardTextSize,
        )
        when (actionLayout) {
            ReguertaDialogActionLayout.Horizontal -> Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DialogActionButton(
                    action = secondaryAction,
                    accentColor = accentColor,
                    primaryContentColor = primaryContentColor,
                    isPrimary = false,
                    modifier = Modifier.weight(1f),
                    compact = equalWidthActionsAtStandardTextSize,
                )
                DialogActionButton(
                    action = primaryAction,
                    accentColor = accentColor,
                    primaryContentColor = primaryContentColor,
                    isPrimary = true,
                    primaryColors = primaryActionColors,
                    modifier = Modifier.weight(1f),
                    compact = equalWidthActionsAtStandardTextSize,
                )
            }

            ReguertaDialogActionLayout.Stacked -> Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DialogActionButton(
                    action = secondaryAction,
                    accentColor = accentColor,
                    primaryContentColor = primaryContentColor,
                    isPrimary = false,
                )
                DialogActionButton(
                    action = primaryAction,
                    accentColor = accentColor,
                    primaryContentColor = primaryContentColor,
                    isPrimary = true,
                    primaryColors = primaryActionColors,
                )
            }
        }
    }
}

internal enum class ReguertaDialogActionLayout {
    Horizontal,
    Stacked,
}

internal fun resolveReguertaDialogActionLayout(
    availableWidthDp: Float,
    fontScale: Float,
    primaryLabelLength: Int,
    secondaryLabelLength: Int,
    equalWidthActionsAtStandardTextSize: Boolean = false,
): ReguertaDialogActionLayout {
    if (fontScale >= 1.3f) return ReguertaDialogActionLayout.Stacked
    if (equalWidthActionsAtStandardTextSize) return ReguertaDialogActionLayout.Horizontal

    val longestLabelLength = maxOf(primaryLabelLength, secondaryLabelLength)
    val estimatedLabelWidthDp = longestLabelLength * 11f * fontScale + 32f
    val availableWidthPerButtonDp = (availableWidthDp - 12f) / 2f
    return if (
        availableWidthDp < 280f ||
        estimatedLabelWidthDp > availableWidthPerButtonDp
    ) {
        ReguertaDialogActionLayout.Stacked
    } else {
        ReguertaDialogActionLayout.Horizontal
    }
}

@Composable
private fun DialogActionButton(
    action: ReguertaDialogAction,
    accentColor: Color,
    primaryContentColor: Color,
    isPrimary: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    primaryColors: ButtonColors? = null,
) {
    val secondaryContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    val disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val disabledContentColor = MaterialTheme.colorScheme.onSurface
    val shape = RoundedCornerShape(999.dp)
    val textStyle = if (compact) {
        MaterialTheme.typography.titleMedium
    } else {
        MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, lineHeight = 28.sp)
    }
    val contentPadding = PaddingValues(
        horizontal = if (compact) ReguertaThemeTokens.spacing.sm else 16.dp,
        vertical = 10.dp,
    )
    val buttonModifier = modifier
        .then(action.modifier)
        .fillMaxWidth()
        .defaultMinSize(minHeight = 58.dp)

    if (isPrimary) {
        Button(
            onClick = action.onClick,
            modifier = buttonModifier,
            enabled = action.enabled,
            shape = shape,
            colors = primaryColors ?: ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = primaryContentColor,
                disabledContainerColor = disabledContainerColor,
                disabledContentColor = disabledContentColor,
            ),
            contentPadding = contentPadding,
        ) {
            Text(text = action.label, style = textStyle, textAlign = TextAlign.Center)
        }
    } else {
        OutlinedButton(
            onClick = action.onClick,
            modifier = buttonModifier,
            enabled = action.enabled,
            shape = shape,
            border = BorderStroke(1.5.dp, if (action.enabled) accentColor else disabledContentColor),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = secondaryContainerColor,
                contentColor = accentColor,
                disabledContainerColor = disabledContainerColor,
                disabledContentColor = disabledContentColor,
            ),
            contentPadding = contentPadding,
        ) {
            Text(text = action.label, style = textStyle, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun DialogIcon(
    type: ReguertaDialogType,
    accentColor: Color,
) {
    val icon = if (type == ReguertaDialogType.ERROR) {
        Icons.Filled.Error
    } else {
        Icons.Filled.Info
    }
    val contentDescription = if (type == ReguertaDialogType.ERROR) "Error" else null

    Box(
        modifier = Modifier
            .size(104.dp)
            .background(accentColor.copy(alpha = 0.22f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(48.dp),
            tint = accentColor,
        )
    }
}
