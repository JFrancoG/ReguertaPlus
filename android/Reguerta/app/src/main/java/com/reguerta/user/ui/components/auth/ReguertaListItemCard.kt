package com.reguerta.user.ui.components.auth

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val ReguertaListActionButtonSize = 44.dp

@Composable
fun ReguertaListItemCard(
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false,
    containerColor: Color? = null,
    outlineHighlightOnly: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val emphasizeSurface = isHighlighted && !outlineHighlightOnly
    val highlightAlpha by animateFloatAsState(
        targetValue = if (isHighlighted) 0.9f else 0f,
        label = "listItemHighlightBorderAlpha",
    )
    val animatedContainerColor by animateColorAsState(
        targetValue = containerColor
            ?: MaterialTheme.colorScheme.primary.copy(alpha = if (emphasizeSurface) 0.22f else 0.15f),
        label = "listItemContainerColor",
    )
    val shadowElevation by animateDpAsState(
        targetValue = if (emphasizeSurface) 10.dp else 0.dp,
        label = "listItemShadowElevation",
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(shadowElevation, shape = shape, clip = false),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = animatedContainerColor),
        border = BorderStroke(
            width = if (outlineHighlightOnly) 2.dp else 3.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = highlightAlpha),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            content = content,
        )
    }
}

@Composable
fun ReguertaListActionIconButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = ReguertaListActionButtonSize,
    enabled: Boolean = true,
    backgroundSize: Dp? = null,
) {
    val shape = RoundedCornerShape(12.dp)
    val backgroundColor = if (enabled) containerColor else containerColor.copy(alpha = 0.45f)
    val buttonModifier = if (backgroundSize == null) {
        modifier.size(size).clip(shape).background(backgroundColor)
    } else {
        modifier.minimumInteractiveComponentSize().size(size)
    }

    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = buttonModifier,
    ) {
        val backgroundModifier = backgroundSize?.let { Modifier.size(it).background(backgroundColor, shape) }
        Box(
            modifier = backgroundModifier ?: Modifier,
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = contentColor,
            )
        }
    }
}

@Composable
fun ReguertaEditListActionButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = ReguertaListActionButtonSize,
    enabled: Boolean = true,
) {
    ReguertaListActionIconButton(
        icon = Icons.Default.Edit,
        contentDescription = contentDescription,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        onClick = onClick,
        modifier = modifier,
        size = size,
        enabled = enabled,
    )
}

@Composable
fun ReguertaDeleteListActionButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = ReguertaListActionButtonSize,
    enabled: Boolean = true,
) {
    ReguertaListActionIconButton(
        icon = Icons.Default.Delete,
        contentDescription = contentDescription,
        containerColor = MaterialTheme.colorScheme.error,
        contentColor = MaterialTheme.colorScheme.onError,
        onClick = onClick,
        modifier = modifier,
        size = size,
        enabled = enabled,
    )
}
