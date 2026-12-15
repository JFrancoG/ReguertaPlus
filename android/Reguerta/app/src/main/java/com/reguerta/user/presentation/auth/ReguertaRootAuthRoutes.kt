package com.reguerta.user.presentation.auth

import com.reguerta.user.presentation.root.SessionUiState

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.reguerta.user.R
import com.reguerta.user.ui.components.ReguertaScreenHeader
import com.reguerta.user.ui.components.auth.ReguertaButton
import com.reguerta.user.ui.components.auth.ReguertaButtonVariant
import com.reguerta.user.ui.components.auth.ReguertaDialog
import com.reguerta.user.ui.components.auth.ReguertaDialogAction
import com.reguerta.user.ui.components.auth.ReguertaDialogType
import com.reguerta.user.ui.components.auth.ReguertaFlatButton
import com.reguerta.user.ui.theme.LocalReguertaDarkTheme
import com.reguerta.user.ui.theme.ReguertaAdaptive
import com.reguerta.user.ui.theme.ReguertaThemeTokens
@Composable
internal fun WelcomeRoute(
    onContinue: () -> Unit,
    onOpenRegister: () -> Unit,
) {
    val adaptiveProfile = ReguertaAdaptive.profile
    val spacing = ReguertaThemeTokens.spacing
    val typeScale = adaptiveProfile.typographyScale
    val controlScale = adaptiveProfile.tokenScale.controls
    val logo = if (LocalReguertaDarkTheme.current) R.drawable.reguerta_logo else R.drawable.reguerta_welcome_logo_light
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val compactHeight = maxHeight < 760.dp || maxWidth < 390.dp
        val logoWidth = if (compactHeight) 0.57f else 0.63f
        val buttonWidth = if (compactHeight) maxWidth * 0.84f else maxWidth * 0.88f
        val topSpacing = if (compactHeight) (26f * controlScale).dp else (52f * controlScale).dp
        val bottomSpacing = if (compactHeight) (6f * controlScale).dp else (10f * controlScale).dp
        val titleToLogoWeight = if (compactHeight) 0.12f else 0.26f
        val middleSectionWeight = if (compactHeight) 0.62f else 0.9f
        val prefixStyle = if (compactHeight) {
            MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Normal,
                fontSize = (20f * typeScale).sp,
                lineHeight = (26f * typeScale).sp,
            )
        } else {
            MaterialTheme.typography.displayLarge.copy(
                fontWeight = FontWeight.Normal,
                fontSize = (24f * typeScale).sp,
                lineHeight = (30f * typeScale).sp,
            )
        }
        val brandStyle = if (compactHeight) {
            MaterialTheme.typography.displayLarge.copy(
                fontSize = (42f * typeScale).sp,
                lineHeight = (46f * typeScale).sp,
            )
        } else {
            MaterialTheme.typography.displayLarge.copy(
                fontSize = (52f * typeScale).sp,
                lineHeight = (58f * typeScale).sp,
            )
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(topSpacing))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.welcome_title_prefix),
                    style = prefixStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.welcome_title_brand),
                    style = brandStyle,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = spacing.sm),
                )
            }

            Spacer(modifier = Modifier.weight(titleToLogoWeight))

            Image(
                painter = painterResource(id = logo),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier
                    .fillMaxWidth(logoWidth)
                    .aspectRatio(1f),
                contentScale = ContentScale.Fit,
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(middleSectionWeight),
                contentAlignment = Alignment.Center,
            ) {
                ReguertaButton(
                    label = stringResource(R.string.welcome_cta_enter),
                    onClick = onContinue,
                    variant = ReguertaButtonVariant.PRIMARY,
                    fullWidth = false,
                    modifier = Modifier.width(buttonWidth),
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.welcome_not_registered),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                ReguertaFlatButton(
                    label = stringResource(R.string.welcome_link_register),
                    onClick = onOpenRegister,
                    textStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal),
                )
            }

            Spacer(modifier = Modifier.height(bottomSpacing))
        }
    }
}

@Composable
internal fun LoginRoute(
    state: SessionUiState,
    onSignIn: (password: String, onRejectedCredentials: (String) -> Unit) -> Boolean,
    onDismissLoginVerificationNotice: (Long) -> Unit,
    onDismissLoginFailureNotice: (Long) -> Unit,
    onBack: () -> Unit,
    onOpenRecover: () -> Unit,
    onEmailChanged: (String) -> Unit,
    onPasswordEdited: () -> Unit,
) {
    val spacing = ReguertaThemeTokens.spacing
    Column(
        modifier = Modifier.fillMaxSize(),
    ) {
        ReguertaScreenHeader(
            title = stringResource(R.string.login_title),
            navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
            navigationContentDescription = stringResource(R.string.common_action_back),
            onNavigationClick = onBack,
        )

        Spacer(modifier = Modifier.height(spacing.md))

        SignInCard(
            state = state,
            onSignIn = onSignIn,
            onOpenRecover = onOpenRecover,
            onEmailChanged = onEmailChanged,
            onPasswordEdited = onPasswordEdited,
            modifier = Modifier.fillMaxSize(),
        )

        state.loginVerificationNoticeId?.let { noticeId ->
            val dismissNotice = { onDismissLoginVerificationNotice(noticeId) }
            ReguertaDialog(
                type = ReguertaDialogType.INFO,
                title = stringResource(R.string.login_verification_resent_title),
                message = stringResource(R.string.login_verification_resent_message),
                primaryAction = ReguertaDialogAction(
                    label = stringResource(R.string.common_action_accept),
                    onClick = dismissNotice,
                ),
                dismissible = true,
                onDismissRequest = dismissNotice,
            )
        }
        state.loginFailureNotice?.let { notice ->
            val dismissNotice = { onDismissLoginFailureNotice(notice.id) }
            ReguertaDialog(
                type = ReguertaDialogType.ERROR,
                title = stringResource(notice.titleRes),
                message = stringResource(notice.messageRes),
                primaryAction = ReguertaDialogAction(
                    label = stringResource(R.string.common_action_accept),
                    onClick = dismissNotice,
                ),
                dismissible = true,
                onDismissRequest = dismissNotice,
            )
        }
    }
}

@Composable
internal fun RegisterRoute(
    state: SessionUiState,
    onSignUp: (password: String, repeatedPassword: String) -> Boolean,
    onDismissRegisterSuccessDialog: () -> Unit,
    onEmailChanged: (String) -> Unit,
    onPasswordEdited: () -> Unit,
    onRepeatPasswordEdited: () -> Unit,
    onBack: () -> Unit,
) {
    val spacing = ReguertaThemeTokens.spacing
    Column(
        modifier = Modifier.fillMaxSize(),
    ) {
        ReguertaScreenHeader(
            title = stringResource(R.string.register_title),
            navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
            navigationContentDescription = stringResource(R.string.common_action_back),
            onNavigationClick = onBack,
        )
        Spacer(modifier = Modifier.height(spacing.md))

        SignUpCard(
            state = state,
            onSignUp = onSignUp,
            onEmailChanged = onEmailChanged,
            onPasswordEdited = onPasswordEdited,
            onRepeatPasswordEdited = onRepeatPasswordEdited,
            modifier = Modifier.fillMaxSize(),
        )

        if (state.showRegisterSuccessDialog) {
            ReguertaDialog(
                type = ReguertaDialogType.INFO,
                title = stringResource(R.string.register_success_dialog_title),
                message = stringResource(R.string.register_success_dialog_message),
                primaryAction = ReguertaDialogAction(
                    label = stringResource(R.string.common_action_accept),
                    onClick = onDismissRegisterSuccessDialog,
                ),
                dismissible = true,
                onDismissRequest = onDismissRegisterSuccessDialog,
            )
        }
    }
}

@Composable
internal fun RecoverPasswordRoute(
    state: SessionUiState,
    onEmailChanged: (String) -> Unit,
    onSendReset: () -> Unit,
    onDismissNetworkFailure: () -> Unit,
    onResetEmailDialogAccepted: () -> Unit,
    onBack: () -> Unit,
) {
    val spacing = ReguertaThemeTokens.spacing
    Column(
        modifier = Modifier.fillMaxSize(),
    ) {
        ReguertaScreenHeader(
            title = stringResource(R.string.recover_title),
            navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
            navigationContentDescription = stringResource(R.string.common_action_back),
            onNavigationClick = onBack,
        )
        Spacer(modifier = Modifier.height(spacing.md))

        RecoverPasswordCard(
            state = state,
            onEmailChanged = onEmailChanged,
            onSendReset = onSendReset,
            modifier = Modifier.fillMaxSize(),
        )

        if (state.showRecoverSuccessDialog) {
            ReguertaDialog(
                type = ReguertaDialogType.INFO,
                title = stringResource(R.string.recover_success_dialog_title),
                message = stringResource(R.string.recover_success_dialog_message),
                primaryAction = ReguertaDialogAction(
                    label = stringResource(R.string.common_action_accept),
                    onClick = onResetEmailDialogAccepted,
                ),
                onDismissRequest = onResetEmailDialogAccepted,
            )
        } else if (state.showRecoverNetworkFailureDialog) {
            ReguertaDialog(
                type = ReguertaDialogType.ERROR,
                title = stringResource(R.string.recover_network_failure_dialog_title),
                message = stringResource(R.string.auth_error_network),
                primaryAction = ReguertaDialogAction(
                    label = stringResource(R.string.common_action_accept),
                    onClick = onDismissNetworkFailure,
                ),
                dismissible = true,
                onDismissRequest = onDismissNetworkFailure,
            )
        }
    }
}
