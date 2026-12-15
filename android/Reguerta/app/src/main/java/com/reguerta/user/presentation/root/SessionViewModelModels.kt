package com.reguerta.user.presentation.root

import androidx.annotation.StringRes
import com.reguerta.user.domain.access.AuthPrincipal
import com.reguerta.user.domain.access.Member
import com.reguerta.user.domain.access.UnauthorizedReason
import com.reguerta.user.domain.calendar.DeliveryCalendarOverride
import com.reguerta.user.domain.calendar.DeliveryWeekday
import com.reguerta.user.domain.bylaws.BylawsAssistantCapability
import com.reguerta.user.domain.commitments.SeasonalCommitment
import com.reguerta.user.domain.news.NewsArticle
import com.reguerta.user.domain.notifications.NotificationAudience
import com.reguerta.user.domain.notifications.NotificationEvent
import com.reguerta.user.domain.notifications.ShiftNotificationDetail
import com.reguerta.user.domain.profiles.SharedProfile
import com.reguerta.user.domain.products.CommonPurchaseType
import com.reguerta.user.domain.products.Product
import com.reguerta.user.domain.products.ProductStockMode
import com.reguerta.user.domain.shifts.ShiftAssignment
import com.reguerta.user.domain.shifts.ShiftPlanningCandidate
import com.reguerta.user.domain.shifts.ShiftPlanningRequestObservation
import com.reguerta.user.domain.shifts.ShiftSwapCandidate
import com.reguerta.user.domain.shifts.ShiftSwapRequest
import com.reguerta.user.domain.shifts.ShiftSwapRequestStatus
import com.reguerta.user.domain.shifts.ShiftSwapResponseStatus

data class MemberDraft(
    val displayName: String = "",
    val email: String = "",
    val companyName: String = "",
    val phoneNumber: String = "",
    val isMember: Boolean = true,
    val isProducer: Boolean = false,
    val isAdmin: Boolean = false,
    val isCommonPurchaseManager: Boolean = false,
    val isActive: Boolean = true,
) {
    internal val hasNameAndEmail: Boolean
        get() = displayName.isNotBlank() && email.isNotBlank()

    internal val hasRequiredCompanyName: Boolean
        get() = !isProducer || companyName.isNotBlank()

    internal val hasRequiredFieldsForCreation: Boolean
        get() = hasNameAndEmail && hasRequiredCompanyName
}

data class NewsDraft(
    val title: String = "",
    val body: String = "",
    val urlImage: String = "",
    val active: Boolean = true,
) {
    internal val hasRequiredFields: Boolean
        get() = title.isNotBlank() && body.isNotBlank()
}

internal data class NewsVisibilityRequest(
    val newsId: String,
    val sessionEpoch: Long,
    val editorRevision: Long,
    val expectedActive: Boolean,
    val fromEditor: Boolean = true,
) {
    fun matchesOrigin(state: SessionUiState): Boolean =
        state.sessionEpoch == sessionEpoch &&
            state.newsEditorRevision == editorRevision &&
            (!fromEditor || state.editingNewsId == newsId)

    fun matchesSavedArticle(state: SessionUiState): Boolean =
        state.newsFeed.any { article -> article.id == newsId && article.active == expectedActive }
}

internal enum class NewsVisibilityOutcome {
    ARCHIVED,
    RESTORED,
    ARCHIVE_FAILED,
    RESTORE_FAILED,
}

data class NewsSaveResult(
    val newsId: String,
    val isNew: Boolean,
    val confirmationIdentity: EditorConfirmationIdentity,
)

data class NotificationSendResult(
    val confirmationIdentity: EditorConfirmationIdentity,
)

enum class BylawsAnswerNoticeKind {
    NO_ANSWER,
    UNUSABLE_GENERATION,
    GENERATION_FAILURE,
}

data class BylawsAnswerNotice(
    val requestId: Long,
    val sessionEpoch: Long,
    val kind: BylawsAnswerNoticeKind,
)

data class EditorConfirmationIdentity(
    val editorGeneration: Long,
    val draftRevision: Long,
)

data class NotificationDraft(
    val title: String = "",
    val body: String = "",
    val audience: NotificationAudience = NotificationAudience.ALL,
) {
    internal val hasRequiredFields: Boolean
        get() = title.isNotBlank() && body.isNotBlank()
}

data class NotificationFeedItem(
    val notification: NotificationEvent,
    val isRead: Boolean,
)

data class SharedProfileDraft(
    val familyNames: String = "",
    val photoUrl: String = "",
    val about: String = "",
)

internal enum class SharedProfileDeletionResult { DELETED, FAILED }

data class ProductDraft(
    val name: String = "",
    val description: String = "",
    val productImageUrl: String = "",
    val price: String = "",
    val unitName: String = "",
    val unitAbbreviation: String = "",
    val unitPlural: String = "",
    val unitQty: String = "1",
    val packContainerName: String = "",
    val packContainerAbbreviation: String = "",
    val packContainerPlural: String = "",
    val packContainerQty: String = "1",
    val weightStep: String = "0.5",
    val minWeight: String = "0.5",
    val maxWeight: String = "3",
    val isAvailable: Boolean = true,
    val stockMode: ProductStockMode = ProductStockMode.FINITE,
    val stockQty: String = "0",
    val isEcoBasket: Boolean = false,
    val isCommonPurchase: Boolean = false,
    val commonPurchaseType: CommonPurchaseType? = null,
)

data class ShiftSwapDraft(
    val shiftId: String = "",
    val reason: String = "",
)

data class ShiftSwapAvailabilityCheck(
    val requestId: String,
    val candidate: ShiftSwapCandidate,
    val expectedStatus: ShiftSwapResponseStatus,
) {
    internal fun matches(requestId: String, candidate: ShiftSwapCandidate): Boolean =
        this.requestId == requestId && this.candidate == candidate

    internal fun isConfirmedBy(request: ShiftSwapRequest): Boolean =
        request.id == requestId && request.status == ShiftSwapRequestStatus.OPEN &&
            recordedStatus(request) == expectedStatus

    internal fun isResolvedBy(request: ShiftSwapRequest): Boolean =
        request.id == requestId && (request.status != ShiftSwapRequestStatus.OPEN || recordedStatus(request) != null)

    private fun recordedStatus(request: ShiftSwapRequest): ShiftSwapResponseStatus? =
        request.responses.firstOrNull { it.userId == candidate.userId && it.shiftId == candidate.shiftId }?.status
}

sealed interface ShiftSwapTarget {
    data class Offer(val requestId: String, val candidate: ShiftSwapCandidate) : ShiftSwapTarget
    data class MemberOnRequest(val requestId: String, val memberId: String) : ShiftSwapTarget
    data class PassedRequestedShift(val requestId: String) : ShiftSwapTarget
}

data class ShiftSwapApplication(val requestId: String, val candidate: ShiftSwapCandidate)

enum class AcknowledgedShiftSwapReadback { CANCELLATION, RESPONSE }

data class ShiftSwapResponseInFlight(
    val requestId: String,
    val candidate: ShiftSwapCandidate,
    val status: ShiftSwapResponseStatus,
)

data class ShiftSwapCreateRejection(
    val id: Long,
    val code: String? = null,
)

data class ShiftSwapSubmission(
    val receiptId: Long,
    val draft: ShiftSwapDraft,
    val status: ShiftSwapSubmissionStatus,
)

enum class ShiftSwapSubmissionStatus {
    SENDING,
    UNCONFIRMED,
    CHECKING,
    FOUND,
    NOT_FOUND,
    CHECK_FAILED,
}

data class BylawsCitation(
    val articleNumber: Int?,
    val title: String,
    val pageStart: Int,
    val pageEnd: Int,
    val excerpt: String,
)

data class BylawsEvidenceDiagnostic(
    val chunkId: String,
    val score: Float,
)

data class BylawsAnswerDiagnostics(
    val modelId: String?,
    val inputTokenCount: Int,
    val evidence: List<BylawsEvidenceDiagnostic>,
)

data class BylawsAnswerResult(
    val answer: String,
    val citations: List<BylawsCitation>,
    val diagnostics: BylawsAnswerDiagnostics,
)

sealed interface SessionMode {
    data object SignedOut : SessionMode

    data class Authorized(
        val principal: AuthPrincipal,
        val authenticatedMember: Member,
        val member: Member,
        val members: List<Member>,
    ) : SessionMode

    data class Unauthorized(
        val email: String,
        val reason: UnauthorizedReason,
    ) : SessionMode
}

data class CriticalDataRefreshConsumerReceipt(
    val mode: SessionMode.Authorized,
    val myOrderProductsFeed: List<Product>,
    val myOrderSeasonalCommitmentsFeed: List<SeasonalCommitment>,
)

internal fun SessionUiState.criticalDataRefreshConsumerReceipt(): CriticalDataRefreshConsumerReceipt? {
    val authorizedMode = mode as? SessionMode.Authorized ?: return null
    return CriticalDataRefreshConsumerReceipt(
        mode = authorizedMode.copy(members = authorizedMode.members.toList()),
        myOrderProductsFeed = myOrderProductsFeed.toList(),
        myOrderSeasonalCommitmentsFeed = myOrderSeasonalCommitmentsFeed.toList(),
    )
}

internal fun SessionUiState.matchesCriticalDataRefreshConsumerReceipt(
    receipt: CriticalDataRefreshConsumerReceipt,
): Boolean = mode == receipt.mode &&
    myOrderProductsFeed == receipt.myOrderProductsFeed &&
    myOrderSeasonalCommitmentsFeed == receipt.myOrderSeasonalCommitmentsFeed

enum class NotificationInboxLoadState {
    IDLE,
    LOADING,
    LOADED,
    FAILED,
}

enum class ProductCatalogLoadState {
    IDLE,
    LOADING,
    LOADED,
    FAILED,
}

data class LoginFailureNotice(
    val id: Long,
    @param:StringRes val titleRes: Int,
    @param:StringRes val messageRes: Int,
)

data class SessionUiState(
    val sessionEpoch: Long = 0L,
    val sessionEnvironment: String? = null,
    val emailInput: String = "",
    @param:StringRes val emailErrorRes: Int? = null,
    @param:StringRes val passwordErrorRes: Int? = null,
    val isAuthenticating: Boolean = false,
    val loginFormRevision: Long = 0L,
    val loginVerificationNoticeId: Long? = null,
    val loginFailureNotice: LoginFailureNotice? = null,
    val isLoginRetryBlockedDuringCleanup: Boolean = false,
    val registerEmailInput: String = "",
    @param:StringRes val registerEmailErrorRes: Int? = null,
    @param:StringRes val registerPasswordErrorRes: Int? = null,
    @param:StringRes val registerRepeatPasswordErrorRes: Int? = null,
    val isRegistering: Boolean = false,
    val registerFormRevision: Long = 0L,
    val showRegisterSuccessDialog: Boolean = false,
    val recoverEmailInput: String = "",
    @param:StringRes val recoverEmailErrorRes: Int? = null,
    val isRecoveringPassword: Boolean = false,
    val recoverFormRevision: Long = 0L,
    val showRecoverSuccessDialog: Boolean = false,
    val showRecoverNetworkFailureDialog: Boolean = false,
    val showSessionExpiredDialog: Boolean = false,
    val showUnauthorizedDialog: Boolean = false,
    val mode: SessionMode = SessionMode.SignedOut,
    val memberDraft: MemberDraft = MemberDraft(),
    val myOrderFreshnessState: MyOrderFreshnessUiState = MyOrderFreshnessUiState.Idle,
    val myOrderFreshnessGeneration: Long? = null,
    val myOrderFreshnessConsumerReceipt: CriticalDataRefreshConsumerReceipt? = null,
    val latestNews: List<NewsArticle> = emptyList(),
    val newsFeed: List<NewsArticle> = emptyList(),
    val newsDraft: NewsDraft = NewsDraft(),
    val newsEditorRevision: Long = 0L,
    val newsDraftRevision: Long = 0L,
    val newsImageRevision: Long = 0L,
    val pendingNewsDeletionId: String? = null,
    val newsDeletionRequestRevision: Long = 0L,
    val newsDeletionEditorRevision: Long? = null,
    val notificationsFeed: List<NotificationEvent> = emptyList(),
    val notificationShiftDetail: ShiftNotificationDetail? = null,
    val loadingNotificationDetailEventId: String? = null,
    val notificationDetailFailureToken: Long? = null,
    val readNotificationIds: Set<String> = emptySet(),
    val pendingNotificationAcknowledgements: List<NotificationEvent> = emptyList(),
    val pendingReadNotificationIds: Set<String> = emptySet(),
    val notificationReadRevision: Long = 0L,
    val notificationDraft: NotificationDraft = NotificationDraft(),
    val notificationEditorRevision: Long = 0L,
    val notificationDraftRevision: Long = 0L,
    val productsFeed: List<Product> = emptyList(),
    val myOrderProductsFeed: List<Product> = emptyList(),
    val myOrderSeasonalCommitmentsFeed: List<SeasonalCommitment> = emptyList(),
    val productDraft: ProductDraft = ProductDraft(),
    val sharedProfiles: List<SharedProfile> = emptyList(),
    val sharedProfileDraft: SharedProfileDraft = SharedProfileDraft(),
    val sharedProfileEditorRevision: Long = 0L,
    val sharedProfilesRevision: Long = 0L,
    val shiftsFeed: List<ShiftAssignment> = emptyList(),
    val deliveryCalendarOverrides: List<DeliveryCalendarOverride> = emptyList(),
    val deliveryCalendarReadRevision: Long = 0L,
    val defaultDeliveryDayOfWeek: DeliveryWeekday? = null,
    val shiftSwapRequests: List<ShiftSwapRequest> = emptyList(),
    val dismissedShiftSwapRequestIds: Set<String> = emptySet(),
    val acknowledgedShiftSwapRequestIds: Set<String> = emptySet(),
    val shiftSwapReadbackFailures: Map<String, AcknowledgedShiftSwapReadback> = emptyMap(),
    val pendingShiftSwapAvailabilityChecks: Set<ShiftSwapAvailabilityCheck> = emptySet(),
    val ineligibleShiftSwapTargets: Set<ShiftSwapTarget> = emptySet(),
    val closedShiftSwapRequestIds: Set<String> = emptySet(),
    val pendingShiftSwapApplicationChecks: Set<String> = emptySet(),
    val acknowledgedShiftSwapCreates: Map<String, String> = emptyMap(),
    val shiftSwapSubmissions: Map<String, ShiftSwapSubmission> = emptyMap(),
    val shiftSwapDraft: ShiftSwapDraft = ShiftSwapDraft(),
    val shiftSwapEditorRevision: Long = 0L,
    val shiftSwapCreateRejection: ShiftSwapCreateRejection? = null,
    val bylawsQueryInput: String = "",
    val bylawsAssistantCapability: BylawsAssistantCapability = BylawsAssistantCapability.Checking,
    val bylawsAnswerResult: BylawsAnswerResult? = null,
    val bylawsAnswerNotice: BylawsAnswerNotice? = null,
    val nextDeliveryShift: ShiftAssignment? = null,
    val nextMarketShift: ShiftAssignment? = null,
    val editingProductId: String? = null,
    val pendingNewProductId: String? = null,
    val productEditorRevision: Long = 0L,
    val editingNewsId: String? = null,
    val isLoadingNews: Boolean = false,
    val newsReadRevision: Long = 0L,
    val isSavingNews: Boolean = false,
    val isDeletingNews: Boolean = false,
    val isUploadingNewsImage: Boolean = false,
    val isLoadingNotifications: Boolean = false,
    val notificationInboxLoadState: NotificationInboxLoadState = NotificationInboxLoadState.IDLE,
    val isSendingNotification: Boolean = false,
    val isPushNotificationPermissionActive: Boolean = true,
    val showPushNotificationPermissionDialog: Boolean = false,
    val productCatalogLoadState: ProductCatalogLoadState = ProductCatalogLoadState.IDLE,
    val isLoadingMyOrderProducts: Boolean = false,
    val isSavingProduct: Boolean = false,
    val isUploadingProductImage: Boolean = false,
    val producerCatalogVisibilityUpdateEpoch: Long? = null,
    val isLoadingSharedProfiles: Boolean = false,
    val isSavingSharedProfile: Boolean = false,
    val isUploadingSharedProfileImage: Boolean = false,
    val isDeletingSharedProfile: Boolean = false,
    val isLoadingShifts: Boolean = false,
    val hasShiftsLoadFailure: Boolean = false,
    val isLoadingDeliveryCalendar: Boolean = false,
    val isSavingDeliveryCalendar: Boolean = false,
    val isSubmittingShiftPlanningRequest: Boolean = false,
    val activeShiftPlanningPreviewRequestId: String? = null,
    val shiftPlanningObservation: ShiftPlanningRequestObservation? = null,
    val shiftPlanningCandidate: ShiftPlanningCandidate? = null,
    val isLoadingShiftPlanningCandidate: Boolean = false,
    val isRefreshingShiftsAfterActivation: Boolean = false,
    val updatedShiftBoardActivationRequestId: String? = null,
    val isUpdatingShiftSwapRequest: Boolean = false,
    val cancellingShiftSwapRequestId: String? = null,
    val confirmingShiftSwapApplication: ShiftSwapApplication? = null,
    val sendingShiftSwapResponse: ShiftSwapResponseInFlight? = null,
    val isAskingBylaws: Boolean = false,
    val nowOverrideMillis: Long? = null,
) {
    val isUpdatingProducerCatalogVisibility: Boolean
        get() = producerCatalogVisibilityUpdateEpoch == sessionEpoch

    val isSavingShiftSwapRequest: Boolean
        get() = shiftSwapSubmissions.values.any { it.status == ShiftSwapSubmissionStatus.SENDING }

    val shiftSwapReadbackFailure: AcknowledgedShiftSwapReadback?
        get() = when {
            shiftSwapReadbackFailures.containsValue(AcknowledgedShiftSwapReadback.CANCELLATION) ->
                AcknowledgedShiftSwapReadback.CANCELLATION
            shiftSwapReadbackFailures.containsValue(AcknowledgedShiftSwapReadback.RESPONSE) ->
                AcknowledgedShiftSwapReadback.RESPONSE
            else -> null
        }

    val notificationFeedItems: List<NotificationFeedItem>
        get() = notificationsFeed.map { notification ->
            NotificationFeedItem(
                notification = notification,
                isRead = readNotificationIds.contains(notification.id),
            )
        }

    val hasUnreadNotifications: Boolean
        get() = notificationsFeed.any { notification -> !readNotificationIds.contains(notification.id) }
}

sealed interface SessionUiEvent {
    data class ShowMessage(@param:StringRes val messageRes: Int) : SessionUiEvent
    data object OpenPushNotificationSettings : SessionUiEvent
}

sealed interface MyOrderFreshnessUiState {
    data object Idle : MyOrderFreshnessUiState

    data object Checking : MyOrderFreshnessUiState

    data object Ready : MyOrderFreshnessUiState

    data object TimedOut : MyOrderFreshnessUiState

    data object Unavailable : MyOrderFreshnessUiState
}
