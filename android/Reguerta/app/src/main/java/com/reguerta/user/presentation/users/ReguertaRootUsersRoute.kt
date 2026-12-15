package com.reguerta.user.presentation.users

import com.reguerta.user.presentation.root.MemberDraft

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.reguerta.user.R
import com.reguerta.user.domain.access.Member
import com.reguerta.user.domain.access.MemberRole
import com.reguerta.user.domain.access.canManageMembers
import com.reguerta.user.ui.components.auth.ReguertaButton
import com.reguerta.user.ui.components.auth.ReguertaButtonVariant
import com.reguerta.user.ui.components.auth.ReguertaDeleteListActionButton
import com.reguerta.user.ui.components.auth.ReguertaDialog
import com.reguerta.user.ui.components.auth.ReguertaDialogAction
import com.reguerta.user.ui.components.auth.ReguertaDialogType
import com.reguerta.user.ui.components.auth.ReguertaEditListActionButton
import com.reguerta.user.ui.components.auth.ReguertaFloatingActionButton
import com.reguerta.user.ui.components.auth.ReguertaInputField
import com.reguerta.user.ui.components.auth.ReguertaListItemCard
import com.reguerta.user.ui.theme.ReguertaThemeTokens
import kotlinx.coroutines.delay

internal fun usersEditorTitleRes(isEditorOpen: Boolean, editingMemberId: String?): Int =
    when {
        !isEditorOpen -> R.string.users_list_title
        editingMemberId == null -> R.string.users_editor_title_create
        else -> R.string.users_editor_title_edit
    }

internal fun MemberDraft.withProducerSelection(isSelected: Boolean): MemberDraft =
    if (isSelected) {
        copy(isProducer = true)
    } else {
        copy(
            isProducer = false,
            isCommonPurchaseManager = false,
            companyName = "",
        )
    }

internal fun MemberDraft.withCommonPurchaseManagerSelection(
    isSelected: Boolean,
    commonPurchasesCompanyName: String,
): MemberDraft =
    if (isSelected) {
        copy(
            isCommonPurchaseManager = true,
            isProducer = true,
            companyName = commonPurchasesCompanyName,
        )
    } else {
        copy(isCommonPurchaseManager = false)
    }

@Composable
internal fun UsersRoute(
    currentMember: Member?,
    sessionEpoch: Long,
    members: List<Member>,
    draft: MemberDraft,
    isEditorOpen: Boolean,
    editingMemberId: String?,
    onDraftChanged: (MemberDraft) -> Unit,
    onEditorStateChanged: (isOpen: Boolean, editingMemberId: String?) -> Unit,
    onSaveMemberDraft: (
        String?,
        onDuplicateEmail: (() -> Unit)?,
        onSaveFailure: (() -> Unit)?,
        onSuccess: (String) -> Unit,
    ) -> Unit,
    onDismissDirectoryLoadFailure: (() -> Unit)?,
    onToggleActive: (
        String,
        onSaveFailure: () -> Unit,
        onSuccess: (String) -> Unit,
    ) -> Unit,
) {
    val canManageMembers = currentMember?.canManageMembers == true
    val sortedMembers = remember(members) { members.sortedBy { it.displayName.lowercase() } }
    val commonPurchasesCompanyName = stringResource(R.string.users_editor_common_purchase_company_name)
    val directoryScrollState = key(sessionEpoch, currentMember?.id) { rememberScrollState() }
    var pendingToggleActiveMemberId by rememberSaveable(
        sessionEpoch, currentMember?.id, currentMember?.roles, currentMember?.isActive, isEditorOpen,
    ) { mutableStateOf<String?>(null) }
    var accessFeedback by remember(
        sessionEpoch, currentMember?.id, currentMember?.roles, currentMember?.isActive, isEditorOpen,
    ) { mutableStateOf<MemberAccessFeedback?>(null) }
    var savedMemberToRevealId by remember(sessionEpoch, currentMember?.id, currentMember?.roles, currentMember?.isActive) {
        mutableStateOf<String?>(null)
    }
    var highlightedSavedMemberId by remember(sessionEpoch, currentMember?.id, currentMember?.roles, currentMember?.isActive) {
        mutableStateOf<String?>(null)
    }
    val accessUpdate = accessFeedback as? MemberAccessFeedback.Updated
    val highlightedMemberId = accessUpdate?.memberId ?: highlightedSavedMemberId

    LaunchedEffect(isEditorOpen, accessUpdate, highlightedSavedMemberId) {
        if (isEditorOpen) {
            savedMemberToRevealId = null
        } else {
            if (highlightedMemberId == null) return@LaunchedEffect
            delay(1_600)
        }
        highlightedSavedMemberId = null
        if (accessFeedback === accessUpdate) accessFeedback = null
    }

    if (isEditorOpen && canManageMembers) {
        var showsDuplicateEmail by remember(sessionEpoch, currentMember.id, editingMemberId, draft.email) {
            mutableStateOf(false)
        }
        var showsSaveFailure by remember(sessionEpoch, currentMember.id, editingMemberId, draft) {
            mutableStateOf(false)
        }
        val reportDuplicateEmail: (() -> Unit)? = if (editingMemberId == null) {
            { showsDuplicateEmail = true }
        } else {
            null
        }
        val reportSaveFailure = { showsSaveFailure = true }
        UsersEditorForm(
            draft = draft,
            editingMember = sortedMembers.firstOrNull { it.id == editingMemberId },
            onDraftChanged = onDraftChanged,
            onSave = {
                if (!showsDuplicateEmail && !showsSaveFailure) {
                    onSaveMemberDraft(editingMemberId, reportDuplicateEmail, reportSaveFailure) { savedMemberId ->
                        savedMemberToRevealId = savedMemberId
                        onEditorStateChanged(false, null)
                    }
                }
            },
        )
        if (showsDuplicateEmail) {
            ReguertaDialog(
                type = ReguertaDialogType.ERROR,
                title = stringResource(R.string.auth_error_email_already_in_use),
                message = stringResource(R.string.users_editor_duplicate_email_message),
                primaryAction = ReguertaDialogAction(
                    label = stringResource(R.string.common_action_close),
                    onClick = { showsDuplicateEmail = false },
                ),
            )
        }
        if (showsSaveFailure) UsersSaveFailureDialog(onClose = { showsSaveFailure = false })
    } else {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(ReguertaThemeTokens.spacing.xs),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(directoryScrollState),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (sortedMembers.isEmpty()) {
                    Card {
                        Text(
                            text = stringResource(R.string.users_list_empty_state),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                        )
                    }
                } else {
                    sortedMembers.forEach { listedMember ->
                        key(listedMember.id) {
                            UserListItem(
                                member = listedMember,
                                showAdminActions = canManageMembers,
                                isHighlighted = highlightedMemberId == listedMember.id,
                                onRevealed = if (savedMemberToRevealId == listedMember.id) {
                                    {
                                        highlightedSavedMemberId = listedMember.id
                                        savedMemberToRevealId = null
                                    }
                                } else {
                                    null
                                },
                                onEdit = {
                                    val editingDraft = listedMember.toDraft().let { memberDraft ->
                                        if (memberDraft.isCommonPurchaseManager) {
                                            memberDraft.withCommonPurchaseManagerSelection(
                                                isSelected = true,
                                                commonPurchasesCompanyName = commonPurchasesCompanyName,
                                            )
                                        } else {
                                            memberDraft
                                        }
                                    }
                                    onDraftChanged(editingDraft)
                                    onEditorStateChanged(true, listedMember.id)
                                },
                                onToggleActive = {
                                    pendingToggleActiveMemberId = listedMember.id
                                },
                            )
                        }
                    }
                }
            }

            if (canManageMembers) {
                ReguertaFloatingActionButton(
                    label = stringResource(R.string.users_create_action),
                    textStyle = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center),
                    onClick = {
                        onDraftChanged(MemberDraft())
                        onEditorStateChanged(true, null)
                    },
                )
            }
        }
    }

    val showsAccessSaveFailure = accessFeedback == MemberAccessFeedback.Failed
    if (showsAccessSaveFailure && canManageMembers && !isEditorOpen) {
        UsersSaveFailureDialog(onClose = { accessFeedback = null })
    }
    pendingToggleActiveMemberId?.takeIf { canManageMembers && !isEditorOpen && !showsAccessSaveFailure }?.let { memberId ->
        val target = sortedMembers.firstOrNull { it.id == memberId }
        if (target != null) {
            val isDeactivateAction = target.isActive
            ReguertaDialog(
                type = if (isDeactivateAction) ReguertaDialogType.ERROR else ReguertaDialogType.INFO,
                title = stringResource(
                    if (isDeactivateAction) {
                        R.string.users_toggle_active_dialog_title_deactivate
                    } else {
                        R.string.users_toggle_active_dialog_title_activate
                    },
                ),
                message = stringResource(
                    if (isDeactivateAction) {
                        R.string.users_toggle_active_dialog_message_deactivate
                    } else {
                        R.string.users_toggle_active_dialog_message_activate
                    },
                    target.displayName,
                ),
                primaryAction = ReguertaDialogAction(
                    label = stringResource(R.string.common_action_accept),
                    onClick = {
                        pendingToggleActiveMemberId = null
                        savedMemberToRevealId = null
                        highlightedSavedMemberId = null
                        accessFeedback = null
                        onToggleActive(
                            memberId,
                            { accessFeedback = MemberAccessFeedback.Failed },
                            { savedMemberId -> accessFeedback = MemberAccessFeedback.Updated(savedMemberId) },
                        )
                    },
                ),
                secondaryAction = ReguertaDialogAction(
                    label = stringResource(R.string.common_action_cancel),
                    onClick = {
                        pendingToggleActiveMemberId = null
                    },
                ),
                equalWidthActionsAtStandardTextSize = true,
                onDismissRequest = {
                    pendingToggleActiveMemberId = null
                },
            )
        } else {
            pendingToggleActiveMemberId = null
        }
    }

    if (canManageMembers && !isEditorOpen && !showsAccessSaveFailure &&
        pendingToggleActiveMemberId == null && onDismissDirectoryLoadFailure != null
    ) {
        ReguertaDialog(
            type = ReguertaDialogType.ERROR,
            title = stringResource(R.string.feedback_load_error_title),
            message = stringResource(R.string.feedback_unable_load_data),
            primaryAction = ReguertaDialogAction(
                label = stringResource(R.string.common_action_close),
                onClick = onDismissDirectoryLoadFailure,
            ),
        )
    }
}

private sealed interface MemberAccessFeedback {
    class Updated(val memberId: String) : MemberAccessFeedback
    data object Failed : MemberAccessFeedback
}

@Composable
private fun UsersSaveFailureDialog(onClose: () -> Unit) {
    ReguertaDialog(
        type = ReguertaDialogType.ERROR,
        title = stringResource(R.string.users_editor_save_failure_title),
        message = stringResource(R.string.feedback_unable_save_changes),
        primaryAction = ReguertaDialogAction(
            label = stringResource(R.string.common_action_close),
            onClick = onClose,
        ),
    )
}

@Composable
private fun UsersEditorForm(
    draft: MemberDraft,
    editingMember: Member?,
    onDraftChanged: (MemberDraft) -> Unit,
    onSave: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()
    val spacing = ReguertaThemeTokens.spacing
    val isEditing = editingMember != null
    val commonPurchasesCompanyName = stringResource(R.string.users_editor_common_purchase_company_name)

    val formFields: @Composable ColumnScope.() -> Unit = {
        UsersEditorInput(
            labelRes = R.string.common_input_email_label,
            value = draft.email,
            onValueChange = { onDraftChanged(draft.copy(email = it)) },
            readOnly = isEditing,
            keyboardType = KeyboardType.Email,
        )
        UsersEditorInput(
            labelRes = R.string.admin_input_display_name_label,
            value = draft.displayName,
            onValueChange = { onDraftChanged(draft.copy(displayName = it)) },
        )
        UsersEditorInput(
            labelRes = R.string.users_editor_phone_label,
            value = draft.phoneNumber,
            onValueChange = { onDraftChanged(draft.copy(phoneNumber = it)) },
            keyboardType = KeyboardType.Phone,
        )

        if (draft.isProducer) {
            UsersEditorInput(
                labelRes = R.string.users_editor_company_name_label,
                value = draft.companyName,
                onValueChange = { onDraftChanged(draft.copy(companyName = it)) },
                readOnly = draft.isCommonPurchaseManager,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            if (draft.isProducer) {
                RoleSwitchRow(
                    checked = draft.isCommonPurchaseManager,
                    label = stringResource(R.string.users_editor_common_purchase_manager_label),
                    onCheckedChange = {
                        onDraftChanged(
                            draft.withCommonPurchaseManagerSelection(
                                isSelected = it,
                                commonPurchasesCompanyName = commonPurchasesCompanyName,
                            ),
                        )
                    },
                )
            }

            RoleSwitchRow(
                checked = draft.isProducer,
                label = stringResource(R.string.users_editor_producer_label),
                onCheckedChange = { onDraftChanged(draft.withProducerSelection(it)) },
            )

            RoleSwitchRow(
                checked = draft.isAdmin,
                label = stringResource(R.string.users_editor_admin_label),
                onCheckedChange = { onDraftChanged(draft.copy(isAdmin = it)) },
            )
        }
    }

    val submitButton: @Composable (Modifier) -> Unit = { modifier ->
        ReguertaButton(
            label = stringResource(
                if (isEditing) {
                    R.string.users_editor_save_action_update
                } else {
                    R.string.users_editor_save_action_create
                },
            ),
            modifier = modifier,
            variant = ReguertaButtonVariant.PRIMARY,
            enabled = isEditing || draft.hasRequiredFieldsForCreation,
            onClick = {
                focusManager.clearFocus(force = true)
                onSave()
            },
        )
    }

    if (isEditing) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = { submitButton(Modifier.padding(bottom = 32.dp)) },
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(bottom = padding.calculateBottomPadding() + spacing.sm),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                content = formFields,
            )
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                content = formFields,
            )
            submitButton(Modifier.padding(top = 20.dp, bottom = 32.dp))
        }
    }
}

@Composable
private fun UsersEditorInput(
    @StringRes labelRes: Int,
    value: String,
    onValueChange: (String) -> Unit,
    readOnly: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val label = stringResource(labelRes)
    ReguertaInputField(
        label = label,
        value = value,
        onValueChange = onValueChange,
        readOnly = readOnly,
        keyboardType = keyboardType,
        showClearAction = !readOnly && value.isNotEmpty(),
        uppercaseLabel = false,
        compactValueHeight = 32.dp,
        inputAccessibilityLabel = label,
    )
}

@Composable
private fun UserListItem(
    member: Member,
    showAdminActions: Boolean,
    isHighlighted: Boolean,
    onRevealed: (() -> Unit)?,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit,
) {
    val revealModifier = if (onRevealed == null) {
        Modifier
    } else {
        val requester = remember { BringIntoViewRequester() }
        var isPlaced by remember { mutableStateOf(false) }
        LaunchedEffect(isPlaced) {
            if (isPlaced) {
                requester.bringIntoView()
                onRevealed()
            }
        }
        Modifier
            .bringIntoViewRequester(requester)
            .onGloballyPositioned { isPlaced = true }
    }
    ReguertaListItemCard(modifier = revealModifier, isHighlighted = isHighlighted, outlineHighlightOnly = true) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = member.displayName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = member.normalizedEmail,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (member.roles.contains(MemberRole.PRODUCER)) {
                val companyName = member.companyName?.takeIf { it.isNotBlank() }
                    ?: stringResource(R.string.users_card_company_name_missing)
                val producerLine = stringResource(R.string.users_card_producer_company_format, companyName)
                Text(
                    text = producerLine,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Normal,
                        fontStyle = FontStyle.Italic,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            if (member.roles.contains(MemberRole.ADMIN)) {
                Text(
                    text = stringResource(R.string.users_card_admin_label),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            if (showAdminActions) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ReguertaEditListActionButton(
                        contentDescription = stringResource(R.string.users_card_action_edit),
                        onClick = onEdit,
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    ReguertaDeleteListActionButton(
                        contentDescription = stringResource(
                            if (member.isActive) {
                                R.string.users_card_action_deactivate
                            } else {
                                R.string.users_card_action_restore_access
                            },
                        ),
                        onClick = onToggleActive,
                    )
                }
            }
        }
    }
}

@Composable
private fun RoleSwitchRow(
    checked: Boolean,
    label: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f).semantics { hideFromAccessibility() },
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}

private fun Member.toDraft(): MemberDraft {
    return MemberDraft(
        displayName = displayName,
        email = normalizedEmail,
        companyName = companyName.orEmpty(),
        phoneNumber = phoneNumber.orEmpty(),
        isMember = roles.contains(MemberRole.MEMBER),
        isProducer = roles.contains(MemberRole.PRODUCER),
        isAdmin = roles.contains(MemberRole.ADMIN),
        isCommonPurchaseManager = isCommonPurchaseManager,
        isActive = isActive,
    )
}
