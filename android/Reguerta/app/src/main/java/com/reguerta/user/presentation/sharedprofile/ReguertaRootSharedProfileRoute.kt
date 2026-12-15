package com.reguerta.user.presentation.sharedprofile

import com.reguerta.user.presentation.root.ReguertaImagePickerField
import com.reguerta.user.presentation.root.SharedProfileDeletionResult
import com.reguerta.user.presentation.root.SharedProfileDraft
import com.reguerta.user.presentation.root.normalized
import com.reguerta.user.presentation.root.toDraft

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.reguerta.user.R
import com.reguerta.user.domain.access.Member
import com.reguerta.user.domain.profiles.SharedProfile
import com.reguerta.user.ui.components.ReguertaMessageCard
import com.reguerta.user.ui.components.auth.ReguertaButton
import com.reguerta.user.ui.components.auth.ReguertaButtonVariant
import com.reguerta.user.ui.components.auth.ReguertaDialog
import com.reguerta.user.ui.components.auth.ReguertaDialogAction
import com.reguerta.user.ui.components.auth.ReguertaDialogType
import com.reguerta.user.ui.components.auth.ReguertaInputField
import com.reguerta.user.ui.theme.ReguertaThemeTokens
import kotlinx.coroutines.Job

@Composable
internal fun SharedProfileRoute(
    currentMember: Member?,
    sessionEpoch: Long,
    members: List<Member>,
    profiles: List<SharedProfile>,
    draft: SharedProfileDraft,
    isLoading: Boolean,
    isSaving: Boolean,
    isUploadingImage: Boolean,
    isDeleting: Boolean,
    onLoad: (onLoaded: () -> Unit, onFailure: () -> Boolean) -> Job?,
    onDraftChanged: (SharedProfileDraft) -> Unit,
    onPickImage: (Uri, onFailure: () -> Boolean) -> Unit,
    onClearImage: () -> Unit,
    onSave: (onFailure: () -> Boolean, onSuccess: () -> Boolean) -> Unit,
    onDelete: (memberId: String, sessionEpoch: Long, onResult: (SharedProfileDeletionResult) -> Boolean) -> Unit,
    onTitleChanged: (String?) -> Unit = {},
    onDetailActionsChanged: (SharedProfileDetailActions?) -> Unit = {},
) {
    val member = currentMember ?: return
    var selectedProfileUserId by rememberSaveable(member.id, sessionEpoch) { mutableStateOf<String?>(null) }
    var carouselStartProfileUserId by rememberSaveable(member.id, sessionEpoch) { mutableStateOf<String?>(null) }
    var isEditingOwnProfile by rememberSaveable(member.id, sessionEpoch) { mutableStateOf(false) }
    var isProfileSavedDialogVisible by rememberSaveable(member.id, sessionEpoch) { mutableStateOf(false) }
    var isProfileDeletedDialogVisible by remember(member.id, sessionEpoch) { mutableStateOf(false) }
    val routeVisit = remember(member.id, sessionEpoch) { SharedProfileVisit() }
    var awaitingEntryLoadStart by remember(routeVisit) { mutableStateOf(true) }
    var hasLoadedProfiles by remember(routeVisit) { mutableStateOf(false) }
    var isProfileLoadFailureVisible by remember(routeVisit) { mutableStateOf(false) }
    val markProfilesLoaded: () -> Unit = { if (routeVisit.isActive) hasLoadedProfiles = true }
    val sortedProfiles = profiles.sortedBy {
        members.firstOrNull { memberItem -> memberItem.id == it.userId }?.displayName ?: it.userId
    }
    val ownProfile = profiles.firstOrNull { it.userId == member.id }
    val normalizedDraft = draft.normalized()
    val savedDraft = ownProfile?.toDraft()?.normalized() ?: SharedProfileDraft()
    val hasProfileChanges = normalizedDraft != savedDraft
    val selectedProfile = sortedProfiles.firstOrNull { it.userId == selectedProfileUserId }
    val isOwnSelectedProfile = selectedProfile?.userId == member.id
    val editorTitle = stringResource(
        if (ownProfile != null) {
            R.string.profile_shared_editor_title_edit
        } else {
            R.string.profile_shared_editor_title_create
        },
    )
    val selectedProfileTitle = selectedProfile?.let { profile ->
        sharedProfileDisplayName(
            profile = profile,
            member = members.firstOrNull { it.id == profile.userId },
        )
    }

    LaunchedEffect(isEditingOwnProfile, selectedProfileTitle, editorTitle) {
        onTitleChanged(
            when {
                isEditingOwnProfile -> editorTitle
                selectedProfileTitle != null -> selectedProfileTitle
                else -> null
            },
        )
    }

    DisposableEffect(Unit) {
        onDispose { onTitleChanged(null) }
    }

    DisposableEffect(routeVisit) {
        onDispose { routeVisit.isActive = false }
    }

    LaunchedEffect(routeVisit) {
        onLoad(markProfilesLoaded) {
            if (routeVisit.isActive && !isEditingOwnProfile &&
                selectedProfileUserId == null && carouselStartProfileUserId == null &&
                !isProfileSavedDialogVisible && !isProfileDeletedDialogVisible
            ) {
                isProfileLoadFailureVisible = true
                true
            } else {
                false
            }
        }?.join()
        awaitingEntryLoadStart = false
    }

    LaunchedEffect(routeVisit, isLoading) {
        // Once loading is visible, the shared loading state also covers replacement reads.
        if (isLoading) awaitingEntryLoadStart = false
    }

    BackHandler(enabled = isEditingOwnProfile || selectedProfileUserId != null || carouselStartProfileUserId != null) {
        when {
            isEditingOwnProfile -> isEditingOwnProfile = false
            selectedProfileUserId != null -> selectedProfileUserId = null
            carouselStartProfileUserId != null -> carouselStartProfileUserId = null
        }
    }

    if (!isEditingOwnProfile && selectedProfileUserId == member.id) {
        val detailVisit = remember(member.id, sessionEpoch) { SharedProfileVisit() }
        var deleteRequest by remember(detailVisit, isOwnSelectedProfile) { mutableStateOf<Any?>(null) }
        var isDeleteFailureVisible by remember(detailVisit, isOwnSelectedProfile) { mutableStateOf(false) }
        val isOwnDetailVisible by rememberUpdatedState(isOwnSelectedProfile)
        val canAct by rememberUpdatedState(isOwnSelectedProfile && !isSaving && !isUploadingImage && !isDeleting)
        fun isCurrentDetail(): Boolean =
            detailVisit.isActive && selectedProfileUserId == member.id && !isEditingOwnProfile
        fun hasAvailableDetailActions(): Boolean =
            canAct && deleteRequest == null && !isDeleteFailureVisible

        DisposableEffect(detailVisit) {
            onDispose { detailVisit.isActive = false }
        }
        if (isOwnSelectedProfile) {
            val toolbarEnabled = hasAvailableDetailActions()
            DisposableEffect(detailVisit, toolbarEnabled) {
                onDetailActionsChanged(
                    SharedProfileDetailActions(
                        enabled = toolbarEnabled,
                        onEdit = {
                            if (isCurrentDetail() && hasAvailableDetailActions()) isEditingOwnProfile = true
                        },
                        onRequestDelete = {
                            if (isCurrentDetail() && hasAvailableDetailActions()) deleteRequest = Any()
                        },
                    ),
                )
                onDispose { onDetailActionsChanged(null) }
            }
        }
        deleteRequest?.let { request ->
            val dismiss = { if (deleteRequest === request) deleteRequest = null }
            ReguertaDialog(
                type = ReguertaDialogType.ERROR,
                title = stringResource(R.string.profile_shared_delete_dialog_title),
                message = stringResource(R.string.profile_shared_delete_dialog_message),
                primaryAction = ReguertaDialogAction(
                    label = stringResource(R.string.profile_shared_delete_confirm),
                    enabled = canAct,
                    onClick = {
                        if (isCurrentDetail() && canAct && deleteRequest === request) {
                            deleteRequest = null
                            onDelete(member.id, sessionEpoch) { result ->
                                when {
                                    !isCurrentDetail() -> false
                                    result == SharedProfileDeletionResult.DELETED -> {
                                        selectedProfileUserId = null
                                        carouselStartProfileUserId = null
                                        isProfileDeletedDialogVisible = true
                                        true
                                    }
                                    isOwnDetailVisible -> {
                                        isDeleteFailureVisible = true
                                        true
                                    }
                                    else -> false
                                }
                            }
                        }
                    },
                ),
                secondaryAction = ReguertaDialogAction(
                    label = stringResource(R.string.common_action_cancel),
                    onClick = dismiss,
                ),
                equalWidthActionsAtStandardTextSize = true,
                onDismissRequest = dismiss,
            )
        }
        if (isOwnSelectedProfile && isDeleteFailureVisible) {
            SharedProfileStatusDialog(SharedProfileConfirmation.DELETE_FAILED) { isDeleteFailureVisible = false }
        }
    }

    when {
        isEditingOwnProfile -> {
            val editorVisit = remember(member.id, sessionEpoch) { SharedProfileVisit() }
            var editorFailure by remember(editorVisit) { mutableStateOf<SharedProfileConfirmation?>(null) }
            fun isCurrentEditor(): Boolean = editorVisit.isActive && isEditingOwnProfile
            fun showEditorFailure(failure: SharedProfileConfirmation): Boolean {
                if (!isCurrentEditor()) return false
                editorFailure = failure
                return true
            }
            DisposableEffect(editorVisit) {
                onDispose { editorVisit.isActive = false }
            }
            val familyNamesLabel = stringResource(R.string.profile_shared_family_names_label)
            val aboutLabel = stringResource(R.string.profile_shared_about_label)
            val spacing = ReguertaThemeTokens.spacing
            @OptIn(ExperimentalLayoutApi::class)
            val isKeyboardVisible = WindowInsets.isImeVisible
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.xl),
                ) {
                    ReguertaInputField(
                        label = familyNamesLabel,
                        value = draft.familyNames,
                        onValueChange = { onDraftChanged(draft.copy(familyNames = it)) },
                        uppercaseLabel = false,
                        compactValueHeight = 32.dp,
                        inputAccessibilityLabel = familyNamesLabel,
                    )
                    ReguertaImagePickerField(
                        imageUrl = draft.photoUrl,
                        isUploading = isUploadingImage,
                        onPickImage = { uri ->
                            if (isCurrentEditor() && editorFailure == null) {
                                onPickImage(uri) { showEditorFailure(SharedProfileConfirmation.UPLOAD_FAILED) }
                            }
                        },
                        onClearImage = onClearImage,
                        placeholderIcon = Icons.Default.Person,
                        usesIconControls = true,
                        previewSize = 160,
                        previewContentScale = ContentScale.Fit,
                        controlSize = 48,
                        equalWidthSourceActionsAtStandardTextSize = true,
                        centersControlsBelowImage = true,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        Text(
                            text = aboutLabel,
                            modifier = Modifier.semantics { hideFromAccessibility() },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        OutlinedTextField(
                            value = draft.about,
                            onValueChange = { onDraftChanged(draft.copy(about = it)) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = aboutLabel },
                            textStyle = MaterialTheme.typography.bodyLarge,
                            minLines = 3,
                            maxLines = Int.MAX_VALUE,
                        )
                    }
                }

                if (!isKeyboardVisible) {
                    ReguertaButton(
                        label = stringResource(
                            if (isSaving) {
                                R.string.profile_shared_action_saving
                            } else if (ownProfile != null) {
                                R.string.profile_shared_action_save
                            } else {
                                R.string.profile_shared_action_create
                            },
                        ),
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .navigationBarsPadding()
                            .padding(start = 28.dp, end = 28.dp, bottom = spacing.xs),
                        variant = ReguertaButtonVariant.PRIMARY,
                        onClick = {
                            onSave({ showEditorFailure(SharedProfileConfirmation.SAVE_FAILED) }) {
                                if (isCurrentEditor()) {
                                    isEditingOwnProfile = false
                                    selectedProfileUserId = null
                                    carouselStartProfileUserId = null
                                    isProfileSavedDialogVisible = true
                                    onLoad(markProfilesLoaded) { false }
                                    true
                                } else {
                                    false
                                }
                            }
                        },
                        enabled = hasProfileChanges && !isSaving && !isUploadingImage && editorFailure == null,
                        loading = isSaving,
                    )
                }
            }
            editorFailure?.let { failure ->
                SharedProfileStatusDialog(failure) { editorFailure = null }
            }
        }

        selectedProfile != null -> {
            SharedProfileDetailView(
                profile = selectedProfile,
                member = members.firstOrNull { it.id == selectedProfile.userId },
            )
        }

        carouselStartProfileUserId != null -> {
            SharedProfileCarouselView(
                profiles = sortedProfiles,
                members = members,
                startUserId = carouselStartProfileUserId,
                onProfileClick = { profileUserId -> selectedProfileUserId = profileUserId },
            )
        }

        else -> {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    Text(
                        text = stringResource(R.string.profile_shared_hub_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (isLoading) {
                            Text(
                                text = stringResource(R.string.profile_shared_loading),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        } else if (sortedProfiles.isEmpty() && hasLoadedProfiles) {
                            ReguertaMessageCard(stringResource(R.string.profile_shared_empty))
                        } else {
                            sortedProfiles.forEach { profile ->
                                SharedProfileListRow(
                                    profile = profile,
                                    member = members.firstOrNull { it.id == profile.userId },
                                    onClick = { carouselStartProfileUserId = profile.userId },
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(128.dp))
                }

                ReguertaButton(
                    label = stringResource(R.string.profile_shared_action_view_my_profile),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = 28.dp, end = 28.dp, bottom = 8.dp),
                    variant = ReguertaButtonVariant.PRIMARY,
                    enabled = !awaitingEntryLoadStart && !isLoading,
                    onClick = {
                        selectedProfileUserId = null
                        carouselStartProfileUserId = null
                        isEditingOwnProfile = true
                    },
                )
            }
            if (isProfileLoadFailureVisible) {
                SharedProfileStatusDialog(SharedProfileConfirmation.LOAD_FAILED) { isProfileLoadFailureVisible = false }
            }
        }
    }

    val profileConfirmation = when {
        isProfileDeletedDialogVisible -> SharedProfileConfirmation.DELETED
        isProfileSavedDialogVisible -> SharedProfileConfirmation.SAVED
        else -> null
    }
    profileConfirmation?.let { confirmation ->
        SharedProfileStatusDialog(confirmation) {
            if (confirmation == SharedProfileConfirmation.DELETED) isProfileDeletedDialogVisible = false
            else isProfileSavedDialogVisible = false
        }
    }
}

@Composable
private fun SharedProfileStatusDialog(confirmation: SharedProfileConfirmation, onDismiss: () -> Unit) {
    ReguertaDialog(
        type = confirmation.type,
        title = stringResource(confirmation.titleRes),
        message = stringResource(confirmation.messageRes),
        primaryAction = ReguertaDialogAction(
            label = stringResource(R.string.common_action_accept),
            onClick = onDismiss,
        ),
        onDismissRequest = onDismiss,
    )
}

private enum class SharedProfileConfirmation(
    @param:StringRes val titleRes: Int,
    @param:StringRes val messageRes: Int,
    val type: ReguertaDialogType = ReguertaDialogType.INFO,
) {
    SAVED(R.string.profile_shared_saved_dialog_title, R.string.profile_shared_saved_dialog_message),
    DELETED(R.string.profile_shared_deleted_dialog_title, R.string.feedback_shared_profile_deleted),
    LOAD_FAILED(
        R.string.feedback_load_error_title,
        R.string.feedback_unable_load_data,
        ReguertaDialogType.ERROR,
    ),
    SAVE_FAILED(
        R.string.profile_shared_save_failed_dialog_title,
        R.string.feedback_unable_save_changes,
        ReguertaDialogType.ERROR,
    ),
    UPLOAD_FAILED(
        R.string.profile_shared_upload_failed_dialog_title,
        R.string.feedback_shared_profile_image_upload_failed,
        ReguertaDialogType.ERROR,
    ),
    DELETE_FAILED(
        R.string.profile_shared_delete_failed_dialog_title,
        R.string.feedback_shared_profile_delete_failed,
        ReguertaDialogType.ERROR,
    ),
}

private class SharedProfileVisit {
    var isActive = true
}

internal data class SharedProfileDetailActions(
    val enabled: Boolean,
    val onEdit: () -> Unit,
    val onRequestDelete: () -> Unit,
)

@Composable
internal fun SharedProfileDetailToolbar(actions: SharedProfileDetailActions) {
    Row {
        IconButton(onClick = actions.onEdit, enabled = actions.enabled) {
            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.profile_shared_action_edit))
        }
        IconButton(onClick = actions.onRequestDelete, enabled = actions.enabled) {
            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.profile_shared_action_delete))
        }
    }
}

@Composable
private fun SharedProfileCarouselView(
    profiles: List<SharedProfile>,
    members: List<Member>,
    startUserId: String?,
    onProfileClick: (String) -> Unit,
) {
    val startIndex = profiles.indexOfFirst { it.userId == startUserId }.coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = startIndex)
    val profileIdsKey = profiles.joinToString(separator = "|") { it.userId }

    LaunchedEffect(startUserId, profileIdsKey) {
        val targetIndex = profiles.indexOfFirst { it.userId == startUserId }
        if (targetIndex >= 0) {
            listState.animateScrollToItem(targetIndex)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.profile_shared_community_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )

        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(
                items = profiles,
                key = { profile -> profile.userId },
            ) { profile ->
                SharedProfileCarouselCard(
                    profile = profile,
                    member = members.firstOrNull { it.id == profile.userId },
                    onClick = { onProfileClick(profile.userId) },
                )
            }
        }
    }
}

@Composable
private fun SharedProfileCarouselCard(
    profile: SharedProfile,
    member: Member?,
    onClick: () -> Unit,
) {
    val sharedName = sharedProfileDisplayName(profile, member)

    Column(
        modifier = Modifier
            .width(300.dp)
            .height(430.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = sharedName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )

        SharedProfileAvatar(
            profile = profile,
            contentDescription = null,
            size = 184,
            shape = RoundedCornerShape(8.dp),
        )

        if (profile.about.isNotBlank()) {
            Text(
                text = profile.about,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SharedProfileListRow(
    profile: SharedProfile,
    member: Member?,
    onClick: () -> Unit,
) {
    val sharedName = sharedProfileDisplayName(profile, member)
    val spacing = ReguertaThemeTokens.spacing

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SharedProfileAvatar(
            profile = profile,
            contentDescription = null,
            size = 56,
            shape = RoundedCornerShape(8.dp),
        )
        Text(
            text = sharedName,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SharedProfileDetailView(
    profile: SharedProfile,
    member: Member?,
) {
    val sharedName = sharedProfileDisplayName(profile, member)
    var imageInfo by remember(profile.photoUrl) { mutableStateOf<SharedProfileImageInfo?>(null) }
    val hasPhoto = !profile.photoUrl.isNullOrBlank()
    val usesPortraitLayout = hasPhoto && imageInfo?.isPortrait == true

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (hasPhoto && usesPortraitLayout) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top,
            ) {
                SharedProfileDetailPhoto(
                    profile = profile,
                    contentDescription = sharedName,
                    modifier = Modifier
                        .width(132.dp)
                        .aspectRatio(imageInfo?.aspectRatio ?: 0.7f),
                    onImageInfo = { imageInfo = it },
                )
                SharedProfileDetailDescription(
                    about = profile.about,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            if (hasPhoto) {
                SharedProfileDetailPhoto(
                    profile = profile,
                    contentDescription = sharedName,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(imageInfo?.aspectRatio ?: 1.6f),
                    onImageInfo = { imageInfo = it },
                )
            }
            SharedProfileDetailDescription(
                about = profile.about,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
private fun SharedProfileDetailPhoto(
    profile: SharedProfile,
    contentDescription: String?,
    modifier: Modifier,
    onImageInfo: (SharedProfileImageInfo) -> Unit,
) {
    AsyncImage(
        model = profile.photoUrl,
        contentDescription = contentDescription,
        modifier = modifier.clip(RoundedCornerShape(8.dp)),
        contentScale = ContentScale.Fit,
        onSuccess = { state ->
            val image = state.result.image
            if (image.width > 0 && image.height > 0) {
                onImageInfo(
                    SharedProfileImageInfo(
                        aspectRatio = image.width.toFloat() / image.height.toFloat(),
                    ),
                )
            }
        },
    )
}

@Composable
private fun SharedProfileDetailDescription(
    about: String,
    modifier: Modifier = Modifier,
) {
    if (about.isNotBlank()) {
        Text(
            text = about,
            style = MaterialTheme.typography.bodyMedium,
            modifier = modifier,
        )
    }
}

@Composable
private fun SharedProfileAvatar(
    profile: SharedProfile,
    contentDescription: String?,
    size: Int,
    shape: Shape = CircleShape,
) {
    if (!profile.photoUrl.isNullOrBlank()) {
        AsyncImage(
            model = profile.photoUrl,
            contentDescription = contentDescription,
            modifier = Modifier
                .size(size.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentScale = ContentScale.Fit,
        )
    } else {
        Box(
            modifier = Modifier
                .size(size.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

private data class SharedProfileImageInfo(
    val aspectRatio: Float,
) {
    val isPortrait: Boolean
        get() = aspectRatio < 1f
}

private fun sharedProfileDisplayName(
    profile: SharedProfile,
    member: Member?,
): String = profile.familyNames.takeIf { it.isNotBlank() } ?: member?.displayName ?: profile.userId
