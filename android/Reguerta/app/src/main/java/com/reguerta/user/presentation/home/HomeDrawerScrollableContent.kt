package com.reguerta.user.presentation.home

import android.animation.ValueAnimator
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import coil3.compose.AsyncImage
import com.reguerta.user.R
import com.reguerta.user.domain.access.Member
import com.reguerta.user.domain.profiles.SharedProfile

private enum class DrawerContentSlot { Labels, Avatar, Options }

private data class DrawerIdentity(val name: String, val email: String)

private data class DrawerIdentityTypography(val name: TextStyle, val email: TextStyle)

private val DrawerIdentitySpacing = 4.dp

@Composable
internal fun HomeDrawerScrollableContent(
    member: Member?,
    sharedProfile: SharedProfile?,
    isOpen: Boolean,
    modifier: Modifier = Modifier,
    options: @Composable () -> Unit,
) {
    val scroll = rememberScrollState()
    var optionsHeight by remember { mutableIntStateOf(0) }
    LaunchedEffect(isOpen, member?.id) { if (isOpen) scroll.scrollTo(0) }
    val identity = member?.let {
        DrawerIdentity(sharedProfile?.familyNames?.takeIf(String::isNotBlank) ?: it.displayName, it.normalizedEmail)
    }
    val typography = MaterialTheme.typography
    val expandedTypography = DrawerIdentityTypography(
        name = typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
        email = typography.bodyMedium.copy(textAlign = TextAlign.Center),
    )
    val compactTypography = DrawerIdentityTypography(
        name = typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Start),
        email = typography.bodySmall.copy(textAlign = TextAlign.Start),
    )
    val textMeasurer = rememberTextMeasurer()

    SubcomposeLayout(modifier.clipToBounds()) { constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val expandedAvatar = 72.dp.roundToPx().coerceAtMost(width)
        val compactAvatar = 44.dp.roundToPx().coerceAtMost(width)
        val verticalGap = 8.dp.roundToPx()
        val compactLabelStart = (compactAvatar + 12.dp.roundToPx()).coerceAtMost(width)
        val labelSpacing = DrawerIdentitySpacing.roundToPx()
        val expandedLabels = textMeasurer.identityHeight(identity, expandedTypography, width, labelSpacing)
        val compactLabels = textMeasurer.identityHeight(identity, compactTypography, width - compactLabelStart, labelSpacing)
        // Keep at least one option reachable in a short window, including at a large text size.
        val maxPinnedHeight = (height - 48.dp.roundToPx()).coerceAtLeast(0)
        val compactHeight = maxOf(compactAvatar, compactLabels)
        val canPinProfile = compactHeight <= maxPinnedHeight
        val expandedHeight = expandedAvatar + verticalGap + expandedLabels
        val pinnedHeight = if (canPinProfile) minOf(compactHeight, expandedHeight) else 0
        val collapseDistance = expandedHeight - pinnedHeight

        // Measure the options without the spacer. Eligibility must survive shrinking the header.
        val overflow = expandedHeight + optionsHeight - height
        val canScroll = overflow > 0
        val trailingSpace = if (canScroll) (collapseDistance - overflow).coerceAtLeast(0) else 0
        val menu = subcompose(DrawerContentSlot.Options) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll, enabled = canScroll)) {
                Spacer(Modifier.height(collapseDistance.toDp()))
                Column(Modifier.fillMaxWidth().onSizeChanged { optionsHeight = it.height }) { options() }
                if (trailingSpace > 0) Spacer(Modifier.height(trailingSpace.toDp()))
            }
        }.single().measure(Constraints.fixed(width, height - pinnedHeight))
        val collapsedPixels = if (canScroll) scroll.value.coerceIn(0, collapseDistance) else 0
        // Move the avatar out of the way before the shrinking header can obscure the centered labels.
        val handoffDistance = minOf(collapseDistance, expandedAvatar - compactAvatar).coerceAtLeast(1)
        val avatarProgress = when {
            !canPinProfile || collapsedPixels == 0 -> 0f
            !ValueAnimator.areAnimatorsEnabled() -> 1f
            else -> (collapsedPixels.toFloat() / handoffDistance).coerceAtMost(1f)
        }
        val isCompact = avatarProgress == 1f
        val avatarSize = lerp(expandedAvatar, compactAvatar, avatarProgress)
        val avatar = subcompose(DrawerContentSlot.Avatar) { HomeDrawerAvatar(sharedProfile) }
            .single().measure(Constraints.fixed(avatarSize, avatarSize))
        val labels = subcompose(DrawerContentSlot.Labels) {
            DrawerProfileLabels(identity, if (isCompact) compactTypography else expandedTypography, isCompact)
        }.single().measure(Constraints(maxWidth = if (isCompact) width - compactLabelStart else width))

        layout(width, height) {
            val headerHeight = expandedHeight - collapsedPixels
            val avatarY = when {
                isCompact -> ((pinnedHeight - avatarSize) / 2).coerceAtLeast(0)
                canPinProfile -> 0
                else -> -collapsedPixels
            }
            val avatarX = lerp((width - expandedAvatar) / 2, 0, avatarProgress)
            avatar.placeRelative(avatarX, avatarY)
            if (isCompact) {
                labels.placeRelative(compactLabelStart, ((pinnedHeight - labels.height) / 2).coerceAtLeast(0))
            } else {
                labels.placeRelative((width - labels.width) / 2, headerHeight - labels.height)
            }
            menu.placeRelative(0, pinnedHeight)
        }
    }
}

@Composable
private fun DrawerProfileLabels(
    identity: DrawerIdentity?,
    typography: DrawerIdentityTypography,
    compact: Boolean,
) {
    Column(
        horizontalAlignment = if (compact) Alignment.Start else Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(DrawerIdentitySpacing),
    ) {
        if (identity != null) {
            Text(identity.name, style = typography.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(identity.email, style = typography.email, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun TextMeasurer.identityHeight(
    identity: DrawerIdentity?,
    typography: DrawerIdentityTypography,
    width: Int,
    spacing: Int,
): Int {
    if (identity == null) return 0
    val constraints = Constraints(maxWidth = width)
    val name = measure(
        identity.name, typography.name, overflow = TextOverflow.Ellipsis, maxLines = 2, constraints = constraints,
    ).size.height
    val email = measure(
        identity.email, typography.email, overflow = TextOverflow.Ellipsis, maxLines = 2, constraints = constraints,
    ).size.height
    return name + spacing + email
}

@Composable
private fun HomeDrawerAvatar(sharedProfile: SharedProfile?) {
    val photoUrl = sharedProfile?.photoUrl?.takeIf(String::isNotBlank)
    val description = stringResource(R.string.home_shell_profile_placeholder)
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.36f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (photoUrl != null) {
            AsyncImage(
                model = photoUrl,
                contentDescription = description,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Image(
                painter = painterResource(R.drawable.reguerta_logo),
                contentDescription = description,
                modifier = Modifier.fillMaxSize(0.75f),
                contentScale = ContentScale.Fit,
            )
        }
    }
}
