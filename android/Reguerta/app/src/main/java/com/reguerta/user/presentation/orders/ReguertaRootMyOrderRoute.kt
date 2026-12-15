package com.reguerta.user.presentation.orders

import com.reguerta.user.presentation.formatting.toEuroCurrencyText
import com.reguerta.user.presentation.formatting.toQuantityText
import com.reguerta.user.presentation.shifts.toWeekKey
import com.reguerta.user.presentation.root.normalized
import com.reguerta.user.presentation.root.toIsoWeekStartDate

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.annotation.VisibleForTesting
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.reguerta.user.R
import com.reguerta.user.data.firestore.ReguertaFirestoreCollection
import com.reguerta.user.data.firestore.ReguertaFirestoreEnvironment
import com.reguerta.user.data.firestore.ReguertaFirestorePath
import com.reguerta.user.data.orders.readUnscopedProducerStatus
import com.reguerta.user.data.orders.skipsEcoBasketPickupAtOrder
import com.reguerta.user.data.products.decodeProductDocument
import com.reguerta.user.data.products.ecoBasketPriceSchedule
import com.reguerta.user.data.firestore.ReguertaRuntimeEnvironment
import com.reguerta.user.domain.access.Member
import com.reguerta.user.domain.access.isProducer
import com.reguerta.user.domain.calendar.DeliveryCalendarOverride
import com.reguerta.user.domain.calendar.DeliveryCalendarZoneId
import com.reguerta.user.domain.calendar.DeliveryWeekday
import com.reguerta.user.domain.commitments.SeasonalCommitment
import com.reguerta.user.domain.products.Product
import com.reguerta.user.ui.components.ReguertaScreenTitle
import com.reguerta.user.domain.products.ProductPricingMode
import com.reguerta.user.domain.products.ProductStockMode
import com.reguerta.user.domain.products.effectiveWeightStep
import com.reguerta.user.domain.products.maximumSelectionCount
import com.reguerta.user.domain.products.minimumSelectionCount
import com.reguerta.user.domain.products.selectedQuantity
import com.reguerta.user.domain.orders.resolveOrderSummaryTotal
import com.reguerta.user.presentation.root.buildDeliveryCalendarOverride
import com.reguerta.user.ui.components.auth.ReguertaDialog
import com.reguerta.user.ui.components.auth.ReguertaDialogAction
import com.reguerta.user.ui.components.auth.ReguertaDialogType
import com.reguerta.user.ui.components.auth.ReguertaButton
import com.reguerta.user.ui.components.auth.ReguertaListActionIconButton
import com.reguerta.user.ui.components.auth.ReguertaListItemCard
import com.reguerta.user.ui.theme.ReguertaThemeTokens
import java.text.Normalizer
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.Date
import java.util.Locale
import kotlin.math.floor
import kotlin.math.max
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.json.JSONObject

private const val CommonPurchasesGroupId = "__my_order_reguerta_common_purchases__"
private const val MyOrderCartAnimationMillis = 400
private const val MyOrderCartPrefsName = "reguerta_my_order_cart"
private const val MyOrderCartQuantitiesSuffix = ".quantities"
private const val MyOrderCartOptionsSuffix = ".eco_options"
private const val MyOrderConfirmedQuantitiesSuffix = ".confirmed_quantities"
private const val MyOrderConfirmedOptionsSuffix = ".confirmed_eco_options"
private val CatalogWhitespaceRegex = "[\\p{Z}\\s]+".toRegex()
private val DiacriticMarksRegex = "\\p{Mn}+".toRegex()
private val MyOrderOwnerFieldNames = listOf("userId", "memberId")

private enum class MyOrderProducerStatus(val wireValue: String) {
    UNREAD("unread"),
    READ("read"),
    PREPARED("prepared"),
    DELIVERED("delivered"),
    ;

    companion object {
        fun fromWireValue(rawValue: String?): MyOrderProducerStatus {
            val normalized = rawValue?.trim()?.lowercase(Locale.ROOT)
            return entries.firstOrNull { status -> status.wireValue == normalized } ?: UNREAD
        }
    }
}

private data class MyOrderProducerGroup(
    val vendorId: String,
    val companyName: String,
    val products: List<Product>,
    val isCommittedEcoBasketProducer: Boolean,
    val isCommonPurchasesGroup: Boolean,
) {
    val sortPriority: Int
        get() = when {
            isCommittedEcoBasketProducer -> 0
            isCommonPurchasesGroup -> 1
            else -> 2
        }
}

private sealed interface MyOrderCheckoutDialogState {
    data class MissingCommitments(val productNames: List<String>) : MyOrderCheckoutDialogState

    data class ExceededCommitments(val productNames: List<String>) : MyOrderCheckoutDialogState

    data class IncompatibleCommitments(val productNames: List<String>) : MyOrderCheckoutDialogState

    data object EcoBasketPriceMismatch : MyOrderCheckoutDialogState
    data object EcoBasketPriceChanged : MyOrderCheckoutDialogState
    data object OrderWindowClosed : MyOrderCheckoutDialogState

    data object SubmitFailed : MyOrderCheckoutDialogState

    data class ReadyToSubmit(
        val total: Double,
        val noPickupEcoBaskets: Int,
    ) : MyOrderCheckoutDialogState
}

internal data class MyOrderCartSnapshot(
    val selectedQuantities: Map<String, Int>,
    val selectedEcoBasketOptions: Map<String, String>,
) {
    fun hasSameSelectionAs(other: MyOrderCartSnapshot): Boolean =
        selectedQuantities == other.selectedQuantities && selectedQuantities.keys.all { productId ->
            val option = selectedEcoBasketOptions[productId] ?: EcoBasketOptionPickup
            val otherOption = other.selectedEcoBasketOptions[productId] ?: EcoBasketOptionPickup
            option == otherOption
        }
}

private data class MyOrderConfirmedLine(
    val product: Product,
    val unitsSelected: Int,
    val quantityAtOrder: Double,
    val subtotal: Double,
    val skipsEcoBasketPickup: Boolean,
)

private data class MyOrderConfirmedGroup(
    val vendorId: String,
    val companyName: String,
    val producerStatus: MyOrderProducerStatus,
    val lines: List<MyOrderConfirmedLine>,
    val subtotal: Double,
)

private data class MyOrderProducerStatusSnapshot(
    val byVendor: Map<String, MyOrderProducerStatus>,
    val legacyStatus: MyOrderProducerStatus,
)

private data class MyOrderPreviousOrderLine(
    val vendorId: String,
    val companyName: String,
    val productId: String,
    val productName: String,
    val packagingLine: String,
    val quantityLabel: String,
    val subtotal: Double,
    val savedPrice: Double?,
    val skipsEcoBasketPickup: Boolean,
)

private data class MyOrderPreviousOrderGroup(
    val vendorId: String,
    val companyName: String,
    val lines: List<MyOrderPreviousOrderLine>,
    val subtotal: Double,
)

private data class MyOrderPreviousOrderSnapshot(
    val weekKey: String,
    val groups: List<MyOrderPreviousOrderGroup>,
    val total: Double,
)

private sealed interface MyOrderPreviousOrderState {
    data object Loading : MyOrderPreviousOrderState

    data class Loaded(val snapshot: MyOrderPreviousOrderSnapshot) : MyOrderPreviousOrderState

    data object Empty : MyOrderPreviousOrderState

    data object Error : MyOrderPreviousOrderState
}

internal data class MyOrderConsultaWindow(
    val isConsultaPhase: Boolean,
    val previousWeekKey: String,
    val isOrderWindowOpen: Boolean,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MyOrderRoute(
    modifier: Modifier = Modifier,
    currentMember: Member?,
    members: List<Member>,
    catalogProducts: List<Product>,
    seasonalCommitments: List<SeasonalCommitment>,
    defaultDeliveryDayOfWeek: DeliveryWeekday?,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
    nowOverrideMillis: Long?,
    isLoading: Boolean,
    cartOpenRequests: Int,
    routeEntryRequests: Int,
    sessionEpoch: Long,
    onRefresh: () -> Unit,
    onCartUnitsChange: (Int) -> Unit,
    onReadOnlyModeChange: (Boolean) -> Unit = {},
    onCartVisibilityChange: (Boolean) -> Unit = {},
    onReturnToConfirmedOrderActionChange: ((() -> Boolean)?) -> Unit = {},
    onCheckoutSuccessAcknowledge: () -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedQuantities by rememberSaveable { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var selectedEcoBasketOptions by rememberSaveable { mutableStateOf<Map<String, String>>(emptyMap()) }
    var confirmedQuantities by rememberSaveable { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var confirmedEcoBasketOptions by rememberSaveable { mutableStateOf<Map<String, String>>(emptyMap()) }
    var isCartVisible by rememberSaveable { mutableStateOf(false) }
    var isSubmittingCheckout by remember { mutableStateOf(false) }
    var checkoutDialogState by remember { mutableStateOf<MyOrderCheckoutDialogState?>(null) }
    var isViewingConfirmedOrder by rememberSaveable { mutableStateOf(false) }
    var previousOrderState by remember(currentMember?.id) {
        mutableStateOf<MyOrderPreviousOrderState>(MyOrderPreviousOrderState.Loading)
    }
    var confirmedProducerStatusesByVendor by remember { mutableStateOf<Map<String, MyOrderProducerStatus>>(emptyMap()) }
    var confirmedLegacyProducerStatus by remember { mutableStateOf(MyOrderProducerStatus.UNREAD) }
    val effectiveNowMillis = remember(nowOverrideMillis) { nowOverrideMillis ?: System.currentTimeMillis() }
    val currentWeekKey = remember(effectiveNowMillis) { effectiveNowMillis.toWeekKey(DeliveryCalendarZoneId) }
    val consultaWindow = remember(defaultDeliveryDayOfWeek, deliveryCalendarOverrides, effectiveNowMillis) {
        resolveMyOrderConsultaWindow(
            defaultDeliveryDayOfWeek = defaultDeliveryDayOfWeek,
            deliveryCalendarOverrides = deliveryCalendarOverrides,
            now = Instant.ofEpochMilli(effectiveNowMillis),
        )
    }
    val isConsultaPhase = consultaWindow.isConsultaPhase
    val cartStorageKey = remember(currentMember?.id, currentWeekKey) {
        "member_${currentMember?.id.orEmpty()}_week_$currentWeekKey"
    }
    var hasRestoredCartState by remember(cartStorageKey) { mutableStateOf(false) }

    val normalizedQuery = remember(searchQuery) { searchQuery.searchNormalized() }
    val currentWeekParity = remember(effectiveNowMillis) { currentIsoWeekProducerParity(nowMillis = effectiveNowMillis) }
    val committedProducerId = remember(currentMember, members) {
        currentMember?.committedEcoBasketProducerId(members = members)
    }
    val commonPurchasesGroupName = stringResource(R.string.my_order_common_purchases_group_name)

    val products = remember(catalogProducts, previousOrderState, currentWeekKey) {
        val savedLines = (previousOrderState as? MyOrderPreviousOrderState.Loaded)?.snapshot
            ?.takeIf { it.weekKey == currentWeekKey }
            ?.groups?.flatMap { it.lines }?.groupBy(MyOrderPreviousOrderLine::productId).orEmpty()
        catalogProducts.map { product ->
            val savedPrice = savedLines[product.id]?.map { it.savedPrice }?.distinct()?.singleOrNull()
                ?.takeIf { product.isEcoBasket }
            if (savedPrice == null) product else product.copy(price = savedPrice)
        }
    }

    val groupedProducts = remember(products, normalizedQuery, committedProducerId, commonPurchasesGroupName) {
        val filteredProducts = products.filter { product ->
            normalizedQuery.isBlank() || product.matchesOrderSearchQuery(normalizedQuery)
        }
        buildMyOrderProducerGroups(
            products = filteredProducts,
            committedEcoBasketProducerId = committedProducerId,
            commonPurchasesGroupName = commonPurchasesGroupName,
        )
    }
    val seasonalCommitmentLimitsByProductId = remember(products, seasonalCommitments) {
        seasonalCommitmentUnitLimitsByProductId(
            products = products,
            seasonalCommitments = seasonalCommitments,
        )
    }
    val selectedProducts = remember(products, selectedQuantities) {
        products.filter { product -> selectedQuantities[product.id].orZero > 0 }
    }
    val confirmedOrderGroups = remember(
        selectedProducts,
        selectedQuantities,
        confirmedEcoBasketOptions,
        confirmedProducerStatusesByVendor,
        confirmedLegacyProducerStatus,
    ) {
        buildMyOrderConfirmedGroups(
            selectedProducts = selectedProducts,
            selectedQuantities = selectedQuantities,
            confirmedEcoBasketOptions = confirmedEcoBasketOptions,
            producerStatusesByVendor = confirmedProducerStatusesByVendor,
            fallbackStatus = confirmedLegacyProducerStatus,
        )
    }
    val selectedUnits = remember(selectedQuantities) {
        selectedQuantities.values.sum()
    }
    LaunchedEffect(selectedUnits) {
        onCartUnitsChange(selectedUnits)
    }
    val hasConfirmedOrder = remember(confirmedQuantities) {
        confirmedQuantities.isNotEmpty()
    }
    val hasPendingConfirmedEdits by remember {
        derivedStateOf {
            confirmedQuantities.isNotEmpty() &&
                !MyOrderCartSnapshot(selectedQuantities, selectedEcoBasketOptions)
                    .hasSameSelectionAs(MyOrderCartSnapshot(confirmedQuantities, confirmedEcoBasketOptions))
        }
    }
    val isReadOnlyConfirmedView = remember(
        hasConfirmedOrder,
        hasPendingConfirmedEdits,
        isViewingConfirmedOrder,
    ) {
        hasConfirmedOrder && !hasPendingConfirmedEdits && isViewingConfirmedOrder
    }
    val displayedOrderWeekKey = if (isConsultaPhase) {
        consultaWindow.previousWeekKey
    } else {
        currentWeekKey
    }
    val shouldShowDatabaseOrderSummary = isConsultaPhase ||
        (!hasConfirmedOrder && previousOrderState is MyOrderPreviousOrderState.Loaded)
    val isReadOnlyMode = isReadOnlyConfirmedView || shouldShowDatabaseOrderSummary
    val navigationContext = cartStorageKey to sessionEpoch
    val currentNavigationContext by rememberUpdatedState(navigationContext)
    val isOrderConsultation by rememberUpdatedState(isConsultaPhase)
    val isOrderLoading by rememberUpdatedState(isLoading)
    val publishReturnAction by rememberUpdatedState(onReturnToConfirmedOrderActionChange)

    fun persistLocalDraft() {
        persistMyOrderCartSnapshot(
            context = context,
            storageKey = cartStorageKey,
            selectedQuantities = selectedQuantities,
            selectedEcoBasketOptions = selectedEcoBasketOptions,
            keepEmptyDraft = confirmedQuantities.isNotEmpty(),
        )
    }

    fun isEditingConfirmedOrder(): Boolean =
        navigationContext == currentNavigationContext && hasRestoredCartState &&
            !isOrderConsultation && !isOrderLoading && !isViewingConfirmedOrder &&
            !isSubmittingCheckout && checkoutDialogState == null && confirmedQuantities.isNotEmpty()

    fun returnToConfirmedOrder(): Boolean {
        if (!isEditingConfirmedOrder()) return false
        if (hasPendingConfirmedEdits) {
            // Leaving immediately after an edit can cancel its route-scoped persistence effect.
            persistLocalDraft()
            return false
        }
        isCartVisible = false
        isViewingConfirmedOrder = true
        return true
    }

    DisposableEffect(navigationContext) {
        publishReturnAction(::returnToConfirmedOrder)
        onDispose { publishReturnAction(null) }
    }
    BackHandler(enabled = isEditingConfirmedOrder() && !hasPendingConfirmedEdits) {
        returnToConfirmedOrder()
    }

    LaunchedEffect(isReadOnlyMode) {
        onReadOnlyModeChange(isReadOnlyMode)
    }
    LaunchedEffect(isCartVisible) {
        onCartVisibilityChange(isCartVisible)
    }
    LaunchedEffect(routeEntryRequests) {
        isCartVisible = false
    }
    LaunchedEffect(cartOpenRequests) {
        if (cartOpenRequests > 0 && selectedUnits > 0 && !isReadOnlyMode) {
            isCartVisible = !isCartVisible
        }
    }
    val finalizeActionLabel = stringResource(R.string.my_order_finalize_action)
    val canSubmitOrder = !isSubmittingCheckout &&
        !isReadOnlyMode &&
        consultaWindow.isOrderWindowOpen &&
        selectedUnits > 0 &&
        (!hasConfirmedOrder || hasPendingConfirmedEdits)
    val cartTotal = remember(selectedProducts, selectedQuantities) {
        selectedProducts.sumOf { product ->
            product.selectedQuantity(selectedQuantities[product.id].orZero) * product.price
        }
    }
    val noPickupEcoBasketUnits = remember(products, selectedQuantities, selectedEcoBasketOptions) {
        countNoPickupEcoBasketUnits(
            products = products,
            selectedQuantities = selectedQuantities,
            selectedEcoBasketOptions = selectedEcoBasketOptions,
        )
    }
    LaunchedEffect(cartStorageKey) {
        val cartSnapshot = readMyOrderCartSnapshot(
            context = context,
            storageKey = cartStorageKey,
        )
        val confirmedSnapshot = readMyOrderConfirmedSnapshot(
            context = context,
            storageKey = cartStorageKey,
        )
        confirmedQuantities = confirmedSnapshot.selectedQuantities
        confirmedEcoBasketOptions = confirmedSnapshot.selectedEcoBasketOptions
        val initialSelectionSnapshot = cartSnapshot ?: confirmedSnapshot
        val isSelectionEqualToConfirmed = initialSelectionSnapshot.hasSameSelectionAs(confirmedSnapshot)
        isViewingConfirmedOrder = confirmedSnapshot.selectedQuantities.isNotEmpty() && isSelectionEqualToConfirmed
        selectedQuantities = initialSelectionSnapshot.selectedQuantities
        selectedEcoBasketOptions = initialSelectionSnapshot.selectedEcoBasketOptions
        if (initialSelectionSnapshot.selectedQuantities.isEmpty()) {
            isCartVisible = false
        } else if (isViewingConfirmedOrder) {
            isCartVisible = false
        }
        if (confirmedSnapshot.selectedQuantities.isEmpty()) {
            confirmedProducerStatusesByVendor = emptyMap()
            confirmedLegacyProducerStatus = MyOrderProducerStatus.UNREAD
        }
        hasRestoredCartState = true
    }
    LaunchedEffect(currentMember?.id, currentWeekKey, hasConfirmedOrder, isConsultaPhase) {
        val memberId = currentMember?.id?.takeIf(String::isNotBlank)
        if (isConsultaPhase || !hasConfirmedOrder || memberId == null) {
            confirmedProducerStatusesByVendor = emptyMap()
            confirmedLegacyProducerStatus = MyOrderProducerStatus.UNREAD
            return@LaunchedEffect
        }
        val statusSnapshot = loadMyOrderProducerStatuses(
            memberId = memberId,
            weekKey = currentWeekKey,
        )
        confirmedProducerStatusesByVendor = statusSnapshot.byVendor
        confirmedLegacyProducerStatus = statusSnapshot.legacyStatus
    }
    LaunchedEffect(
        cartStorageKey,
        hasRestoredCartState,
        selectedQuantities,
        selectedEcoBasketOptions,
        hasConfirmedOrder,
    ) {
        if (hasRestoredCartState) persistLocalDraft()
    }
    LaunchedEffect(displayedOrderWeekKey, currentMember?.id) {
        previousOrderState = MyOrderPreviousOrderState.Loading
        previousOrderState = loadMyOrderPreviousOrderState(
            currentMember = currentMember,
            previousWeekKey = displayedOrderWeekKey,
        )
    }
    LaunchedEffect(
        products,
        seasonalCommitmentLimitsByProductId,
        hasRestoredCartState,
        isViewingConfirmedOrder,
        isSubmittingCheckout,
    ) {
        if (!hasRestoredCartState || isViewingConfirmedOrder || isSubmittingCheckout) return@LaunchedEffect
        val sanitizedSelection = sanitizeMyOrderSelection(
            products = products,
            selectedQuantities = selectedQuantities,
            selectedEcoBasketOptions = selectedEcoBasketOptions,
            seasonalCommitmentLimitsByProductId = seasonalCommitmentLimitsByProductId,
        )

        if (sanitizedSelection.selectedQuantities != selectedQuantities) {
            selectedQuantities = sanitizedSelection.selectedQuantities
        }
        if (sanitizedSelection.selectedEcoBasketOptions != selectedEcoBasketOptions) {
            selectedEcoBasketOptions = sanitizedSelection.selectedEcoBasketOptions
        }
        if (sanitizedSelection.selectedQuantities.isEmpty()) {
            isCartVisible = false
        }
    }

    val decreaseProduct: (Product) -> Unit = { product ->
        if (!isReadOnlyMode && !isSubmittingCheckout) {
            val currentQty = selectedQuantities[product.id].orZero
            if (currentQty > 0) {
                val updatedQuantities = if (currentQty <= product.minimumSelectionCount) {
                    selectedQuantities - product.id
                } else {
                    selectedQuantities + (product.id to (currentQty - 1))
                }
                selectedQuantities = updatedQuantities
                if (product.isEcoBasket && updatedQuantities[product.id].orZero == 0) {
                    selectedEcoBasketOptions = selectedEcoBasketOptions - product.id
                }
                if (updatedQuantities.isEmpty()) {
                    isCartVisible = false
                }
            }
        }
    }

    val increaseProduct: (Product) -> Unit = { product ->
        if (!isReadOnlyMode && !isSubmittingCheckout) {
            val currentQty = selectedQuantities[product.id].orZero
            if (
                canIncrease(
                    product = product,
                    currentQuantity = currentQty,
                    commitmentLimit = seasonalCommitmentLimitsByProductId[product.id],
                )
            ) {
                val nextQuantity = if (currentQty == 0) product.minimumSelectionCount else currentQty + 1
                selectedQuantities = selectedQuantities + (product.id to nextQuantity)
                if (product.isEcoBasket && selectedEcoBasketOptions[product.id] == null) {
                    selectedEcoBasketOptions = selectedEcoBasketOptions + (product.id to EcoBasketOptionPickup)
                }
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val cartPanelWidth = maxWidth
        val cartPanelOffsetX by animateDpAsState(
            targetValue = if (isCartVisible) 0.dp else cartPanelWidth + 24.dp,
            animationSpec = tween(durationMillis = MyOrderCartAnimationMillis),
            label = "my_order_cart_offset",
        )
        val producerHeaderEdgeInset = ReguertaThemeTokens.spacing.lg

        Box(modifier = Modifier.fillMaxSize()) {
            if (isReadOnlyMode) {
                if (shouldShowDatabaseOrderSummary) {
                    MyOrderPreviousOrderSummary(
                        state = previousOrderState,
                        onRefresh = {
                            coroutineScope.launch {
                                previousOrderState = MyOrderPreviousOrderState.Loading
                                previousOrderState = loadMyOrderPreviousOrderState(
                                    currentMember = currentMember,
                                    previousWeekKey = displayedOrderWeekKey,
                                )
                            }
                        },
                    )
                } else {
                    MyOrderConfirmedSummary(
                        groups = confirmedOrderGroups,
                        total = cartTotal,
                        onEdit = { isViewingConfirmedOrder = false },
                    )
                }
            } else if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(42.dp),
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 4.dp,
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    MyOrderHeader()

                    @OptIn(ExperimentalLayoutApi::class)
                    val searchOverlaysCatalog = !WindowInsets.isImeVisible && groupedProducts.isNotEmpty()
                    val spacing = ReguertaThemeTokens.spacing
                    // The home shell already leaves 16 dp below the route.
                    val searchNavigationInset = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)
                        .exclude(WindowInsets(bottom = 16.dp))
                    Scaffold(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        bottomBar = {
                            if (!isCartVisible) {
                                MyOrderSearchBar(
                                    searchQuery = searchQuery,
                                    onSearchQueryChange = { searchQuery = it },
                                    overlaysCatalog = searchOverlaysCatalog,
                                    modifier = Modifier.windowInsetsPadding(searchNavigationInset).padding(
                                        top = if (searchOverlaysCatalog) 0.dp else spacing.sm,
                                        bottom = spacing.sm,
                                    ),
                                )
                            }
                        },
                    ) { footerPadding ->
                        val footerHeight = footerPadding.calculateBottomPadding()
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().padding(
                                top = 12.dp,
                                bottom = if (searchOverlaysCatalog) 0.dp else footerHeight,
                            ),
                            contentPadding = PaddingValues(
                                top = 4.dp,
                                bottom = 12.dp + if (searchOverlaysCatalog) footerHeight else 0.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (groupedProducts.isEmpty()) {
                                item {
                                    val noSearchMatches = normalizedQuery.isNotBlank() && products.isNotEmpty()
                                    MyOrderNotice(
                                        message = stringResource(
                                            if (noSearchMatches) R.string.my_order_products_no_search_matches
                                            else R.string.my_order_products_empty,
                                        ),
                                    ) {
                                        if (!noSearchMatches) {
                                            TextButton(onClick = onRefresh) {
                                                Text(text = stringResource(R.string.products_refresh_action))
                                            }
                                        }
                                    }
                                }
                            } else {
                                groupedProducts.forEach { group ->
                                    stickyHeader(key = "header_${group.vendorId}") {
                                        ProducerGroupHeader(
                                            group = group,
                                            modifier = Modifier
                                                .requiredWidth(
                                                    cartPanelWidth + producerHeaderEdgeInset + producerHeaderEdgeInset,
                                                )
                                                .offset(x = -producerHeaderEdgeInset),
                                        )
                                    }
                                    items(
                                        items = group.products,
                                        key = Product::id,
                                    ) { product ->
                                        MyOrderProductCard(
                                            product = product,
                                            quantity = selectedQuantities[product.id].orZero,
                                            commitmentLimit = seasonalCommitmentLimitsByProductId[product.id],
                                            isEditable = !isReadOnlyMode && !isSubmittingCheckout,
                                            onIncrease = { increaseProduct(product) },
                                            onDecrease = { decreaseProduct(product) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (isCartVisible) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.24f))
                            .clickable { isCartVisible = false },
                    )
                }

                Surface(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(cartPanelWidth)
                        .offset(x = cartPanelOffsetX),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(start = 16.dp, top = 0.dp, end = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.my_order_total_format,
                                        cartTotal.toEuroCurrencyText(),
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                )
                            }

                            if (selectedProducts.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.my_order_cart_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(ReguertaThemeTokens.spacing.sm),
                                ) {
                                    items(
                                        items = selectedProducts,
                                        key = Product::id,
                                    ) { product ->
                                        SelectedProductCard(
                                            product = product,
                                            quantity = selectedQuantities[product.id].orZero,
                                            commitmentLimit = seasonalCommitmentLimitsByProductId[product.id],
                                            ecoBasketOption = selectedEcoBasketOptions[product.id],
                                            isEditable = !isReadOnlyConfirmedView && !isSubmittingCheckout,
                                            onIncrease = { increaseProduct(product) },
                                            onDecrease = { decreaseProduct(product) },
                                            onEcoBasketOptionChange = { selectedOption ->
                                                if (!isReadOnlyConfirmedView && !isSubmittingCheckout) {
                                                    selectedEcoBasketOptions =
                                                        selectedEcoBasketOptions + (product.id to selectedOption)
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }

                    if (!isReadOnlyMode) {
                        ReguertaButton(
                            label = finalizeActionLabel,
                            onClick = checkoutClick@{
                                if (isSubmittingCheckout) return@checkoutClick
                                if (!isCheckoutOpenForWeek(
                                        currentWeekKey, defaultDeliveryDayOfWeek, deliveryCalendarOverrides,
                                        nowOverrideMillis ?: System.currentTimeMillis(),
                                    )
                                ) {
                                    checkoutDialogState = MyOrderCheckoutDialogState.OrderWindowClosed
                                    return@checkoutClick
                                }
                                val validationResult = validateMyOrderCheckout(
                                    currentMember = currentMember,
                                    members = members,
                                    products = catalogProducts,
                                    seasonalCommitments = seasonalCommitments,
                                    selectedQuantities = selectedQuantities,
                                    selectedEcoBasketOptions = selectedEcoBasketOptions,
                                    currentWeekParity = currentWeekParity,
                                )
                                checkoutDialogState = when {
                                    validationResult.hasEcoBasketPriceMismatch -> {
                                        MyOrderCheckoutDialogState.EcoBasketPriceMismatch
                                    }

                                    validationResult.incompatibleCommitmentProductNames.isNotEmpty() -> {
                                        MyOrderCheckoutDialogState.IncompatibleCommitments(
                                            validationResult.incompatibleCommitmentProductNames,
                                        )
                                    }

                                    validationResult.missingCommitmentProductNames.isNotEmpty() -> {
                                        MyOrderCheckoutDialogState.MissingCommitments(
                                            validationResult.missingCommitmentProductNames,
                                        )
                                    }

                                    validationResult.exceededCommitmentProductNames.isNotEmpty() -> {
                                        MyOrderCheckoutDialogState.ExceededCommitments(
                                            validationResult.exceededCommitmentProductNames,
                                        )
                                    }

                                    else -> {
                                        null
                                    }
                                }
                                if (checkoutDialogState != null) {
                                    return@checkoutClick
                                }

                                val submittedOrder = MyOrderCartSnapshot(selectedQuantities, selectedEcoBasketOptions)
                                val submittedTotal = cartTotal
                                val submittedNoPickupUnits = noPickupEcoBasketUnits
                                isSubmittingCheckout = true
                                coroutineScope.launch {
                                    val result = submitCheckoutOrderToFirestore(
                                        currentMember = currentMember,
                                        weekKey = currentWeekKey,
                                        products = products,
                                        selectedQuantities = submittedOrder.selectedQuantities,
                                        selectedEcoBasketOptions = submittedOrder.selectedEcoBasketOptions,
                                        defaultDeliveryDayOfWeek = defaultDeliveryDayOfWeek,
                                        deliveryCalendarOverrides = deliveryCalendarOverrides,
                                        nowMillisProvider = { nowOverrideMillis ?: System.currentTimeMillis() },
                                    )
                                    isSubmittingCheckout = false
                                    if (result != MyOrderCheckoutSubmission.SAVED) {
                                        checkoutDialogState = when (result) {
                                            MyOrderCheckoutSubmission.PRICE_CHANGED -> MyOrderCheckoutDialogState.EcoBasketPriceChanged
                                            MyOrderCheckoutSubmission.WINDOW_CLOSED -> MyOrderCheckoutDialogState.OrderWindowClosed
                                            else -> MyOrderCheckoutDialogState.SubmitFailed
                                        }
                                        return@launch
                                    }

                                    persistMyOrderConfirmedSnapshot(
                                        context = context,
                                        storageKey = cartStorageKey,
                                        selectedQuantities = submittedOrder.selectedQuantities,
                                        selectedEcoBasketOptions = submittedOrder.selectedEcoBasketOptions,
                                    )
                                    confirmedQuantities = submittedOrder.selectedQuantities
                                    confirmedEcoBasketOptions = submittedOrder.selectedEcoBasketOptions
                                    isViewingConfirmedOrder = true
                                    checkoutDialogState = MyOrderCheckoutDialogState.ReadyToSubmit(
                                        total = submittedTotal,
                                        noPickupEcoBaskets = submittedNoPickupUnits,
                                    )
                                }
                            },
                            enabled = canSubmitOrder,
                            loading = isSubmittingCheckout,
                            modifier = Modifier
                                .navigationBarsPadding()
                                .padding(start = 28.dp, end = 28.dp, bottom = 8.dp),
                        )
                    }
                }
            }
        }
    }

    checkoutDialogState?.let { dialogState ->
        when (dialogState) {
            is MyOrderCheckoutDialogState.MissingCommitments -> {
                ReguertaDialog(
                    type = ReguertaDialogType.ERROR,
                    title = stringResource(R.string.my_order_checkout_error_title),
                    message = stringResource(
                        R.string.my_order_checkout_error_message,
                        dialogState.productNames.joinToString(separator = ", "),
                    ),
                    primaryAction = ReguertaDialogAction(
                        label = stringResource(R.string.common_action_accept),
                        onClick = { checkoutDialogState = null },
                    ),
                    onDismissRequest = { checkoutDialogState = null },
                )
            }

            is MyOrderCheckoutDialogState.ExceededCommitments -> {
                ReguertaDialog(
                    type = ReguertaDialogType.ERROR,
                    title = stringResource(R.string.my_order_checkout_exceeded_title),
                    message = stringResource(
                        R.string.my_order_checkout_exceeded_message,
                        dialogState.productNames.joinToString(separator = ", "),
                    ),
                    primaryAction = ReguertaDialogAction(
                        label = stringResource(R.string.common_action_accept),
                        onClick = { checkoutDialogState = null },
                    ),
                    onDismissRequest = { checkoutDialogState = null },
                )
            }

            is MyOrderCheckoutDialogState.IncompatibleCommitments -> {
                ReguertaDialog(
                    type = ReguertaDialogType.ERROR,
                    title = stringResource(R.string.my_order_checkout_incompatible_title),
                    message = stringResource(
                        R.string.my_order_checkout_incompatible_message,
                        dialogState.productNames.joinToString(separator = ", "),
                    ),
                    primaryAction = ReguertaDialogAction(
                        label = stringResource(R.string.common_action_accept),
                        onClick = { checkoutDialogState = null },
                    ),
                    onDismissRequest = { checkoutDialogState = null },
                )
            }

            is MyOrderCheckoutDialogState.ReadyToSubmit -> {
                ReguertaDialog(
                    type = ReguertaDialogType.INFO,
                    title = stringResource(R.string.my_order_checkout_success_title),
                    message = if (dialogState.noPickupEcoBaskets > 0) {
                        stringResource(
                            R.string.my_order_checkout_success_message_with_no_pickup,
                            dialogState.total.toEuroCurrencyText(),
                        )
                    } else {
                        stringResource(
                            R.string.my_order_checkout_success_message,
                            dialogState.total.toEuroCurrencyText(),
                        )
                    },
                    primaryAction = ReguertaDialogAction(
                        label = stringResource(R.string.common_action_accept),
                        onClick = {
                            checkoutDialogState = null
                            isCartVisible = false
                            onCheckoutSuccessAcknowledge()
                        },
                    ),
                    dismissible = false,
                )
            }

            is MyOrderCheckoutDialogState.SubmitFailed -> {
                ReguertaDialog(
                    type = ReguertaDialogType.ERROR,
                    title = stringResource(R.string.my_order_checkout_submit_error_title),
                    message = stringResource(R.string.my_order_checkout_submit_error_message),
                    primaryAction = ReguertaDialogAction(
                        label = stringResource(R.string.common_action_accept),
                        onClick = { checkoutDialogState = null },
                    ),
                    onDismissRequest = { checkoutDialogState = null },
                )
            }

            MyOrderCheckoutDialogState.EcoBasketPriceChanged -> {
                ReguertaDialog(
                    type = ReguertaDialogType.INFO,
                    title = stringResource(R.string.my_order_eco_basket_price_changed_title),
                    message = stringResource(R.string.my_order_eco_basket_price_changed_message),
                    primaryAction = ReguertaDialogAction(
                        label = stringResource(R.string.common_action_accept),
                        onClick = {
                            checkoutDialogState = null
                            onRefresh()
                            coroutineScope.launch {
                                previousOrderState = loadMyOrderPreviousOrderState(currentMember, displayedOrderWeekKey)
                            }
                        },
                    ),
                )
            }

            MyOrderCheckoutDialogState.OrderWindowClosed -> {
                ReguertaDialog(
                    type = ReguertaDialogType.INFO,
                    title = stringResource(R.string.my_order_window_closed_title),
                    message = stringResource(R.string.my_order_window_closed_message),
                    primaryAction = ReguertaDialogAction(
                        label = stringResource(R.string.common_action_accept),
                        onClick = { checkoutDialogState = null },
                    ),
                )
            }

            is MyOrderCheckoutDialogState.EcoBasketPriceMismatch -> {
                ReguertaDialog(
                    type = ReguertaDialogType.ERROR,
                    title = stringResource(R.string.my_order_checkout_eco_price_error_title),
                    message = stringResource(R.string.my_order_checkout_eco_price_error_message),
                    primaryAction = ReguertaDialogAction(
                        label = stringResource(R.string.common_action_accept),
                        onClick = { checkoutDialogState = null },
                    ),
                    onDismissRequest = { checkoutDialogState = null },
                )
            }
        }
    }
}
}


@Composable
private fun MyOrderHeader() {
    ReguertaScreenTitle(title = stringResource(R.string.my_order_list_title))
}

@Composable
private fun MyOrderConfirmedSummary(
    groups: List<MyOrderConfirmedGroup>,
    total: Double,
    onEdit: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ReguertaButton(
                    label = stringResource(R.string.my_order_edit_confirmed_action),
                    onClick = onEdit,
                    fullWidth = false,
                )
                Text(
                    text = stringResource(R.string.my_order_editable_until_sunday_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (groups.isEmpty()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.my_order_cart_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(
                        items = groups,
                        key = MyOrderConfirmedGroup::vendorId,
                    ) { group ->
                        MyOrderConfirmedProducerCard(group = group)
                    }
                }
            }
        }

        MyOrderSummaryTotalBar(
            text = stringResource(
                R.string.my_order_confirmed_total_sum_format,
                total.toEuroCurrencyText(),
            ),
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun MyOrderConfirmedProducerCard(group: MyOrderConfirmedGroup) {
    val locale = LocalLocale.current.platformLocale
    val noPickupNote = stringResource(R.string.my_order_no_eco_basket_pickup_note)
    PersonalOrderSummaryProducerCard(
        companyName = group.companyName,
        statusLabel = group.producerStatus.statusLabel(),
        lines = group.lines.map { line ->
            PersonalOrderSummaryLineUi(
                productName = line.product.name,
                packagingLine = line.product.packagingLine(locale),
                quantityLabel = confirmedLineQuantityLabel(line = line),
                subtotal = line.subtotal,
                note = noPickupNote.takeIf { line.skipsEcoBasketPickup },
            )
        },
        subtotal = group.subtotal,
    )
}

@Composable
internal fun MyOrderNotice(
    message: String,
    detail: String? = null,
    messageStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    action: @Composable () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val spacing = ReguertaThemeTokens.spacing
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ReguertaThemeTokens.radius.md),
        color = colors.surface,
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.outline),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(text = message, style = messageStyle)
            if (detail != null) {
                Text(text = detail, style = MaterialTheme.typography.bodyLarge)
            }
            action()
        }
    }
}

@Composable
internal fun MyOrderRetryNotice(
    message: String,
    onRetry: () -> Unit,
    detail: String? = null,
    @StringRes retryLabelRes: Int = R.string.my_order_previous_retry,
) {
    MyOrderNotice(message = message, detail = detail) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().padding(top = ReguertaThemeTokens.spacing.sm),
            contentAlignment = Alignment.Center,
        ) {
            ReguertaButton(
                label = stringResource(retryLabelRes),
                onClick = onRetry,
                modifier = Modifier.widthIn(min = maxWidth / 2),
                fullWidth = false,
            )
        }
    }
}

@Composable
private fun MyOrderPreviousOrderSummary(
    state: MyOrderPreviousOrderState,
    onRefresh: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ReguertaScreenTitle(title = stringResource(R.string.my_order_previous_title))
            when (state) {
                MyOrderPreviousOrderState.Loading -> {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.2.dp)
                            Text(
                                text = stringResource(R.string.my_order_previous_loading),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }

                MyOrderPreviousOrderState.Empty -> {
                    MyOrderNotice(message = stringResource(R.string.my_order_previous_empty))
                }

                MyOrderPreviousOrderState.Error -> {
                    MyOrderRetryNotice(
                        message = stringResource(R.string.my_order_previous_error),
                        onRetry = onRefresh,
                    )
                }

                is MyOrderPreviousOrderState.Loaded -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(
                            items = state.snapshot.groups,
                            key = MyOrderPreviousOrderGroup::vendorId,
                        ) { group ->
                            MyOrderPreviousProducerCard(group = group)
                        }
                    }
                }
            }
        }

        if (state is MyOrderPreviousOrderState.Loaded) {
            MyOrderSummaryTotalBar(
                text = stringResource(
                    R.string.my_order_confirmed_total_sum_format,
                    state.snapshot.total.toEuroCurrencyText(),
                ),
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun MyOrderSummaryTotalBar(
    text: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .navigationBarsPadding()
            .padding(bottom = 12.dp),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.primary,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.32f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

@Composable
private fun MyOrderPreviousProducerCard(group: MyOrderPreviousOrderGroup) {
    val locale = LocalConfiguration.current.locales[0]
    val singleQuantityLabel = stringResource(R.string.my_order_quantity_single)
    val pluralQuantityFormat = stringResource(R.string.my_order_quantity_plural_format)
    val noPickupNote = stringResource(R.string.my_order_no_eco_basket_pickup_note)
    PersonalOrderSummaryProducerCard(
        companyName = group.companyName,
        lines = group.lines.map { line ->
            PersonalOrderSummaryLineUi(
                productName = line.productName,
                packagingLine = line.packagingLine,
                quantityLabel = localizedGenericOrderHistoryQuantityLabel(
                    rawLabel = line.quantityLabel,
                    locale = locale,
                    singleLabel = singleQuantityLabel,
                    pluralFormat = pluralQuantityFormat,
                ),
                subtotal = line.subtotal,
                note = noPickupNote.takeIf { line.skipsEcoBasketPickup },
            )
        },
        subtotal = group.subtotal,
    )
}

@Composable
private fun MyOrderProducerDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.24f))
            .height(1.dp),
    )
}

@Composable
private fun ProducerGroupHeader(
    group: MyOrderProducerGroup,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    Row(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = group.companyName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        if (group.isCommittedEcoBasketProducer) {
            Spacer(modifier = Modifier.width(8.dp))
            BadgeChip(title = stringResource(R.string.my_order_products_badge_committed_eco_producer))
        }
        if (group.isCommonPurchasesGroup) {
            Spacer(modifier = Modifier.width(8.dp))
            BadgeChip(title = stringResource(R.string.my_order_products_badge_common_purchase))
        }
    }
}

@Composable
private fun BadgeChip(title: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MyOrderProductCard(
    product: Product,
    quantity: Int,
    commitmentLimit: Int?,
    isEditable: Boolean,
    onIncrease: () -> Unit,
    onDecrease: () -> Unit,
) {
    val canIncrease = canIncrease(
        product = product,
        currentQuantity = quantity,
        commitmentLimit = commitmentLimit,
    )
    val packagingLine = product.packagingLine(LocalLocale.current.platformLocale)
    val description = product.description.trim()
    val repeatsPackaging = description.replace(CatalogWhitespaceRegex, " ")
        .equals(packagingLine.replace(CatalogWhitespaceRegex, " "), ignoreCase = true)

    ReguertaListItemCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                ProductImage(
                    product = product,
                    modifier = Modifier.align(Alignment.TopStart),
                )
                QuantityControls(
                    product = product,
                    quantity = quantity,
                    canIncrease = isEditable && canIncrease,
                    onIncrease = onIncrease,
                    onDecrease = onDecrease,
                    isEditable = isEditable,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }

            Text(
                text = product.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )

            if (description.isNotEmpty() && !repeatsPackaging) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (packagingLine.isNotEmpty()) {
                Text(
                    text = packagingLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(
                        if (product.pricingMode == ProductPricingMode.WEIGHT) {
                            R.string.my_order_price_per_kg_format
                        } else {
                            R.string.my_order_price_per_unit_format
                        },
                        product.price.toEuroCurrencyText(),
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.weight(1f))
                stockLabel(product)?.let { stockLabel ->
                    Text(
                        text = stockLabel.text,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = stockLabel.color,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProductImage(
    product: Product,
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
) {
    val unavailableProductPainter = painterResource(R.drawable.product_no_available)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (product.productImageUrl.isNullOrBlank()) {
            Image(
                painter = unavailableProductPainter,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            AsyncImage(
                model = product.productImageUrl,
                contentDescription = product.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                error = unavailableProductPainter,
                fallback = unavailableProductPainter,
            )
        }
    }
}

@Composable
private fun QuantityControls(
    product: Product,
    quantity: Int,
    canIncrease: Boolean,
    onIncrease: () -> Unit,
    onDecrease: () -> Unit,
    isEditable: Boolean,
    modifier: Modifier = Modifier,
    compactActions: Boolean = false,
) {
    if (!isEditable) {
        if (quantity > 0) {
            val quantityText = product.quantitySelectionText(quantity)
            Text(
                text = quantityText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = modifier,
            )
        }
        return
    }
    if (quantity == 0) {
        Button(
            onClick = onIncrease,
            enabled = canIncrease,
            modifier = modifier.height(44.dp),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        ) {
            Text(
                text = stringResource(R.string.my_order_add_action),
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Default.ShoppingCart,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
        }
    } else {
        val quantityLabel: @Composable () -> Unit = {
            Text(
                text = product.quantitySelectionText(quantity),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        val actions: @Composable () -> Unit = {
            QuantityActionButton(
                icon = if (quantity <= product.minimumSelectionCount) Icons.Default.Delete else Icons.Default.Remove,
                contentDescription = stringResource(R.string.my_order_decrease_action),
                onClick = onDecrease,
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
                compact = compactActions,
            )
            QuantityActionButton(
                icon = Icons.Default.Add,
                contentDescription = stringResource(R.string.my_order_increase_action),
                onClick = onIncrease,
                enabled = canIncrease,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                compact = compactActions,
            )
        }
        if (compactActions) {
            FlowRow(
                modifier = modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(ReguertaThemeTokens.spacing.xs),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                quantityLabel()
                Row { actions() }
            }
        } else {
            Row(
                modifier = modifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                quantityLabel()
                actions()
            }
        }
    }
}

@Composable
private fun QuantityActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    compact: Boolean,
    enabled: Boolean = true,
) {
    ReguertaListActionIconButton(
        icon = icon,
        contentDescription = contentDescription,
        containerColor = containerColor,
        contentColor = contentColor,
        enabled = enabled,
        onClick = onClick,
        modifier = if (compact) Modifier.size(48.dp) else Modifier,
        backgroundSize = if (compact) 38.dp else null,
    )
}

@Composable
private fun SelectedProductCard(
    product: Product,
    quantity: Int,
    commitmentLimit: Int?,
    ecoBasketOption: String?,
    isEditable: Boolean,
    onIncrease: () -> Unit,
    onDecrease: () -> Unit,
    onEcoBasketOptionChange: (String) -> Unit,
) {
    val spacing = ReguertaThemeTokens.spacing
    ReguertaListItemCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ProductImage(product = product, size = 64.dp)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(
                            if (product.pricingMode == ProductPricingMode.WEIGHT) {
                                R.string.my_order_price_per_kg_format
                            } else {
                                R.string.my_order_price_per_unit_format
                            },
                            product.price.toEuroCurrencyText(),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    QuantityControls(
                        product = product,
                        quantity = quantity,
                        canIncrease = isEditable && canIncrease(
                            product = product,
                            currentQuantity = quantity,
                            commitmentLimit = commitmentLimit,
                        ),
                        onIncrease = onIncrease,
                        onDecrease = onDecrease,
                        isEditable = isEditable,
                        modifier = Modifier.align(Alignment.End),
                        compactActions = true,
                    )
                }
            }

            if (product.isEcoBasket && quantity > 0) {
                EcoBasketNoPickupSwitch(
                    cannotPickUp = ecoBasketOption == EcoBasketOptionNoPickup,
                    enabled = isEditable,
                    onCannotPickUpChange = { cannotPickUp ->
                        onEcoBasketOptionChange(if (cannotPickUp) EcoBasketOptionNoPickup else EcoBasketOptionPickup)
                    },
                )
            }
        }
    }
}

@Composable
private fun EcoBasketNoPickupSwitch(
    cannotPickUp: Boolean,
    enabled: Boolean,
    onCannotPickUpChange: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(
                value = cannotPickUp,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCannotPickUpChange,
            ),
        horizontalArrangement = Arrangement.spacedBy(ReguertaThemeTokens.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.my_order_eco_basket_cannot_pick_up),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
        )
        Switch(
            checked = cannotPickUp,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                uncheckedThumbColor = colors.onSurfaceVariant,
                uncheckedTrackColor = colors.surfaceVariant,
                uncheckedBorderColor = colors.onSurfaceVariant,
            ),
        )
    }
}

@Composable
private fun MyOrderSearchBar(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    overlaysCatalog: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = if (overlaysCatalog) colors.surface.copy(alpha = 0.83f) else colors.surface,
        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.70f)),
        shadowElevation = ReguertaThemeTokens.elevation.level2,
        shape = RoundedCornerShape(percent = 50),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            BasicTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier.weight(1f),
                decorationBox = { innerTextField ->
                    if (searchQuery.isBlank()) {
                        Text(
                            text = stringResource(R.string.my_order_products_search_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    innerTextField()
                },
            )
            if (searchQuery.isNotBlank()) {
                IconButton(
                    onClick = { onSearchQueryChange("") },
                    modifier = Modifier.size(24.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.common_action_clear),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun buildMyOrderProducerGroups(
    products: List<Product>,
    committedEcoBasketProducerId: String?,
    commonPurchasesGroupName: String,
): List<MyOrderProducerGroup> {
    val commonPurchases = products.filter(Product::isCommonPurchase)
    val regularProducts = products.filterNot(Product::isCommonPurchase)

    val groups = regularProducts.groupBy { product -> product.vendorId to product.companyName }
        .map { (groupKey, groupedProducts) ->
            val sortedProducts = groupedProducts.sortedBy { product ->
                product.name.lowercase(Locale.getDefault())
            }
            MyOrderProducerGroup(
                vendorId = groupKey.first,
                companyName = groupKey.second,
                products = sortedProducts,
                isCommittedEcoBasketProducer = committedEcoBasketProducerId == groupKey.first &&
                    groupedProducts.any(Product::isEcoBasket),
                isCommonPurchasesGroup = false,
            )
        }
        .toMutableList()

    if (commonPurchases.isNotEmpty()) {
        groups += MyOrderProducerGroup(
            vendorId = CommonPurchasesGroupId,
            companyName = commonPurchasesGroupName,
            products = commonPurchases.sortedBy { product ->
                product.name.lowercase(Locale.getDefault())
            },
            isCommittedEcoBasketProducer = false,
            isCommonPurchasesGroup = true,
        )
    }

    return groups.sortedWith(
        compareBy<MyOrderProducerGroup> { it.sortPriority }
            .thenBy { it.companyName.lowercase(Locale.getDefault()) },
    )
}

private fun buildMyOrderConfirmedGroups(
    selectedProducts: List<Product>,
    selectedQuantities: Map<String, Int>,
    confirmedEcoBasketOptions: Map<String, String>,
    producerStatusesByVendor: Map<String, MyOrderProducerStatus>,
    fallbackStatus: MyOrderProducerStatus,
): List<MyOrderConfirmedGroup> {
    val lines = selectedProducts.mapNotNull { product ->
        val unitsSelected = selectedQuantities[product.id].orZero
        if (unitsSelected <= 0) {
            null
        } else {
            val quantityAtOrder = product.selectedQuantity(unitsSelected)
            MyOrderConfirmedLine(
                product = product,
                unitsSelected = unitsSelected,
                quantityAtOrder = quantityAtOrder,
                subtotal = quantityAtOrder * product.price,
                skipsEcoBasketPickup = product.isEcoBasket && confirmedEcoBasketOptions[product.id] == EcoBasketOptionNoPickup,
            )
        }
    }

    return lines
        .groupBy { line -> line.product.vendorId to line.product.companyName }
        .map { (groupKey, groupedLines) ->
            val sortedLines = groupedLines.sortedBy { line ->
                line.product.name.lowercase(Locale.getDefault())
            }
            MyOrderConfirmedGroup(
                vendorId = groupKey.first,
                companyName = groupKey.second,
                producerStatus = producerStatusesByVendor[groupKey.first] ?: fallbackStatus,
                lines = sortedLines,
                subtotal = sortedLines.sumOf(MyOrderConfirmedLine::subtotal),
            )
        }
        .sortedBy { group -> group.companyName.lowercase(Locale.getDefault()) }
}

private fun Product.matchesOrderSearchQuery(normalizedQuery: String): Boolean {
    if (normalizedQuery.isBlank()) {
        return true
    }
    return name.searchNormalized().contains(normalizedQuery) ||
        description.searchNormalized().contains(normalizedQuery) ||
        companyName.searchNormalized().contains(normalizedQuery)
}

internal fun Product.packagingLine(locale: Locale = Locale.getDefault()): String {
    val containerLabel = packContainerName
        ?.trim()
        ?.takeIf(String::isNotEmpty)
        ?.let { containerName ->
            val quantity = packContainerQty?.takeIf { it.isFinite() && it > 1.0 }
            if (quantity == null) {
                containerName
            } else {
                val plural = packContainerPlural?.trim()?.takeIf(String::isNotEmpty) ?: containerName
                "${quantity.toQuantityText(locale)} $plural"
            }
        }
    val measureLabel = listOfNotNull(
        unitAbbreviation,
        if (unitQty.isApproximatelyOne()) unitName else unitPlural,
        unitName,
    ).firstOrNull(String::isNotBlank)?.trim()
    val measure = measureLabel?.let { label -> "${unitQty.toQuantityText(locale)} $label" }

    return listOfNotNull(containerLabel, measure).joinToString(separator = " ")
}

private fun finiteStockLimit(product: Product): Int? {
    if (product.stockMode != ProductStockMode.FINITE) {
        return null
    }
    val stock = max(0.0, product.stockQty ?: 0.0)
    return if (product.pricingMode == ProductPricingMode.WEIGHT) {
        floor(stock / product.effectiveWeightStep).toInt()
    } else {
        floor(stock).toInt()
    }
}

internal fun sanitizeMyOrderSelection(
    products: List<Product>,
    selectedQuantities: Map<String, Int>,
    selectedEcoBasketOptions: Map<String, String>,
    seasonalCommitmentLimitsByProductId: Map<String, Int>,
): MyOrderCartSnapshot {
    if (products.isEmpty()) {
        return MyOrderCartSnapshot(
            selectedQuantities = selectedQuantities,
            selectedEcoBasketOptions = selectedEcoBasketOptions,
        )
    }

    val productsById = products.associateBy(Product::id)
    val sanitizedQuantities = selectedQuantities.mapNotNull { (productId, qty) ->
        val product = productsById[productId] ?: return@mapNotNull null
        val finiteLimit = finiteStockLimit(product)
        val commitmentLimit = seasonalCommitmentLimitsByProductId[productId]
        val minimumQuantity = product.minimumSelectionCount
        val normalizedQuantity = qty.coerceAtLeast(minimumQuantity)
        val allowedByCommitment = commitmentLimit?.let { normalizedQuantity.coerceAtMost(it) }
            ?: normalizedQuantity
        val allowedByWeight = product.maximumSelectionCount?.let { allowedByCommitment.coerceAtMost(it) }
            ?: allowedByCommitment
        val allowedQty = finiteLimit?.let { allowedByWeight.coerceAtMost(it) } ?: allowedByWeight
        if (allowedQty > 0) productId to allowedQty else null
    }.toMap()
    val sanitizedOptions = sanitizedQuantities.mapNotNull { (productId, qty) ->
        if (qty <= 0) return@mapNotNull null
        val product = productsById[productId] ?: return@mapNotNull null
        if (!product.isEcoBasket) return@mapNotNull null
        val option = selectedEcoBasketOptions[productId]
            ?.takeIf { value ->
                value == EcoBasketOptionPickup || value == EcoBasketOptionNoPickup
            }
            ?: EcoBasketOptionPickup
        productId to option
    }.toMap()

    return MyOrderCartSnapshot(
        selectedQuantities = sanitizedQuantities,
        selectedEcoBasketOptions = sanitizedOptions,
    )
}

private fun canIncrease(
    product: Product,
    currentQuantity: Int,
    commitmentLimit: Int? = null,
): Boolean {
    if (commitmentLimit != null && currentQuantity >= commitmentLimit) {
        return false
    }
    if (product.maximumSelectionCount?.let { currentQuantity >= it } == true) {
        return false
    }
    val finiteLimit = finiteStockLimit(product) ?: return true
    return currentQuantity < finiteLimit
}

@Composable
private fun Product.quantitySelectionText(selectionCount: Int): String =
    if (pricingMode == ProductPricingMode.WEIGHT) {
        "${selectedQuantity(selectionCount).toUiDecimal()} kg"
    } else if (selectionCount == 1) {
        stringResource(R.string.my_order_quantity_single)
    } else {
        stringResource(R.string.my_order_quantity_plural_format, selectionCount)
    }

private data class MyOrderStockLabel(
    val text: String,
    val color: Color,
)

@Composable
private fun stockLabel(product: Product): MyOrderStockLabel? {
    if (product.stockMode != ProductStockMode.FINITE) {
        return null
    }
    val stock = max(0.0, product.stockQty ?: 0.0)
    if (stock <= 0.0) {
        return MyOrderStockLabel(
            text = stringResource(R.string.my_order_stock_sold_out),
            color = MaterialTheme.colorScheme.error,
        )
    }
    if (stock >= 20.0) {
        return null
    }
    return MyOrderStockLabel(
        text = stringResource(
            R.string.my_order_stock_remaining_format,
            stock.toUiDecimal(),
        ),
        color = MaterialTheme.colorScheme.tertiary,
    )
}

@Composable
private fun confirmedLineQuantityLabel(line: MyOrderConfirmedLine): String =
    if (line.product.pricingMode == ProductPricingMode.WEIGHT) {
        stringResource(
            R.string.my_order_quantity_weight_format,
            line.quantityAtOrder.toUiDecimal(),
            line.product.unitAbbreviation ?: line.product.unitName,
        )
    } else if (line.unitsSelected == 1) {
        stringResource(R.string.my_order_quantity_single)
    } else {
        stringResource(R.string.my_order_quantity_plural_format, line.unitsSelected)
    }

@Composable
private fun MyOrderProducerStatus.statusLabel(): String =
    when (this) {
        MyOrderProducerStatus.UNREAD -> stringResource(R.string.received_orders_status_pending)
        MyOrderProducerStatus.READ -> stringResource(R.string.received_orders_status_pending)
        MyOrderProducerStatus.PREPARED -> stringResource(R.string.received_orders_status_prepared)
        MyOrderProducerStatus.DELIVERED -> stringResource(R.string.received_orders_status_delivered)
    }

private fun String.searchNormalized(): String =
    Normalizer.normalize(trim(), Normalizer.Form.NFD)
        .replace(DiacriticMarksRegex, "")
        .lowercase(Locale.getDefault())

private fun Double.toUiDecimal(): String =
    toQuantityText()

private fun Double.isApproximatelyOne(): Boolean =
    kotlin.math.abs(this - 1.0) < 0.0001

private fun countNoPickupEcoBasketUnits(
    products: List<Product>,
    selectedQuantities: Map<String, Int>,
    selectedEcoBasketOptions: Map<String, String>,
): Int = products
    .asSequence()
    .filter(Product::isEcoBasket)
    .sumOf { product ->
        if (selectedEcoBasketOptions[product.id] == EcoBasketOptionNoPickup) {
            selectedQuantities[product.id].orZero
        } else {
            0
        }
    }

private fun Member.committedEcoBasketProducerId(members: List<Member>): String? {
    val parity = ecoCommitmentParity ?: return null
    return members.firstOrNull { producer ->
            producer.id != id &&
            producer.isProducer &&
            producer.isActive &&
            producer.producerParity == parity
    }?.id
}

private suspend fun loadMyOrderPreviousOrderState(
    currentMember: Member?,
    previousWeekKey: String,
): MyOrderPreviousOrderState = runCatching {
    fetchPreviousWeekOrderSnapshot(
        currentMember = currentMember,
        previousWeekKey = previousWeekKey,
    )
}.fold(
    onSuccess = { snapshot ->
        when {
            snapshot == null -> MyOrderPreviousOrderState.Empty
            snapshot.groups.isEmpty() -> MyOrderPreviousOrderState.Empty
            else -> MyOrderPreviousOrderState.Loaded(snapshot)
        }
    },
    onFailure = { MyOrderPreviousOrderState.Error },
)

private suspend fun loadMyOrderProducerStatuses(
    memberId: String,
    weekKey: String,
    firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    environment: ReguertaFirestoreEnvironment = ReguertaRuntimeEnvironment.currentFirestoreEnvironment(),
): MyOrderProducerStatusSnapshot = withContext(Dispatchers.IO) {
    val path = ReguertaFirestorePath(environment = environment)
    val ordersPath = path.collectionPath(ReguertaFirestoreCollection.ORDERS)
    val unreadStatus = MyOrderProducerStatusSnapshot(
        byVendor = emptyMap(),
        legacyStatus = MyOrderProducerStatus.UNREAD,
    )

    runCatching {
        val orderDocuments = linkedMapOf<String, com.google.firebase.firestore.DocumentSnapshot>()
        MyOrderOwnerFieldNames.forEach { ownerFieldName ->
            Tasks.await(
                firestore.collection(ordersPath)
                    .whereEqualTo(ownerFieldName, memberId)
                    .whereEqualTo("weekKey", weekKey)
                    .limit(2)
                    .get(),
            ).documents.forEach { document ->
                orderDocuments[document.id] = document
            }
        }
        val orderId = resolveUniqueExistingMyOrderId(orderDocuments.keys)
            ?: return@runCatching unreadStatus
        val payload = orderDocuments.getValue(orderId).data.orEmpty()
        MyOrderProducerStatusSnapshot(
            byVendor = payload.readProducerStatusesByVendor(),
            legacyStatus = MyOrderProducerStatus.fromWireValue(payload.readUnscopedProducerStatus()),
        )
    }.getOrDefault(unreadStatus)
}

internal fun resolveMyOrderConsultaWindow(
    defaultDeliveryDayOfWeek: DeliveryWeekday?,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
    now: Instant = Instant.now(),
): MyOrderConsultaWindow {
    val currentWeekKey = now.atZone(DeliveryCalendarZoneId).toLocalDate().toIsoWeekKey()
    val weekStart = checkNotNull(currentWeekKey.toIsoWeekStartDate())
    val calendar = deliveryCalendarOverrides.firstOrNull { it.weekKey == currentWeekKey }
        ?: checkNotNull(buildDeliveryCalendarOverride(
            weekKey = currentWeekKey,
            weekday = defaultDeliveryDayOfWeek ?: DeliveryWeekday.WEDNESDAY,
            updatedByUserId = "",
            updatedAtMillis = 0,
        ))
    return MyOrderConsultaWindow(
        isConsultaPhase = now.toEpochMilli() < calendar.ordersBlockedDateMillis,
        previousWeekKey = weekStart.minusWeeks(1).toIsoWeekKey(),
        isOrderWindowOpen = now.toEpochMilli() in calendar.ordersOpenAtMillis..calendar.ordersCloseAtMillis,
    )
}

private fun isCheckoutOpenForWeek(
    weekKey: String,
    defaultDeliveryDayOfWeek: DeliveryWeekday?,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
    nowMillis: Long,
): Boolean = weekKey == nowMillis.toWeekKey(DeliveryCalendarZoneId) &&
    resolveMyOrderConsultaWindow(
        defaultDeliveryDayOfWeek, deliveryCalendarOverrides, Instant.ofEpochMilli(nowMillis),
    ).isOrderWindowOpen

private suspend fun fetchPreviousWeekOrderSnapshot(
    currentMember: Member?,
    previousWeekKey: String,
    firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    environment: ReguertaFirestoreEnvironment = ReguertaRuntimeEnvironment.currentFirestoreEnvironment(),
): MyOrderPreviousOrderSnapshot? = withContext(Dispatchers.IO) {
    val member = currentMember ?: return@withContext null
    val deterministicOrderId = "${member.id}_$previousWeekKey"
    val path = ReguertaFirestorePath(environment = environment)
    val readTargets = listOf(
        path.collectionPath(ReguertaFirestoreCollection.ORDERS) to
            path.collectionPath(ReguertaFirestoreCollection.ORDER_LINES),
    ).distinct()

    var hadSuccessfulRead = false
    var lastFailure: Throwable? = null

    readTargets.forEach { (ordersPath, orderLinesPath) ->
        runCatching {
            val orderDocuments = linkedMapOf<String, Map<String, Any>>()
            MyOrderOwnerFieldNames.forEach { ownerFieldName ->
                Tasks.await(
                    firestore.collection(ordersPath)
                        .whereEqualTo(ownerFieldName, member.id)
                        .whereEqualTo("weekKey", previousWeekKey)
                        .get(),
                ).documents.forEach { document ->
                    document.data?.let { payload ->
                        orderDocuments[document.id] = payload
                    }
                }
            }

            val candidateOrderIds = (listOf(deterministicOrderId) + orderDocuments.keys)
                .map(String::trim)
                .filter(String::isNotBlank)
                .distinct()

            val lineDocuments = linkedMapOf<String, Map<String, Any>>()
            candidateOrderIds.forEach { orderId ->
                MyOrderOwnerFieldNames.forEach { ownerFieldName ->
                    Tasks.await(
                        firestore.collection(orderLinesPath)
                            .whereEqualTo("orderId", orderId)
                            .whereEqualTo(ownerFieldName, member.id)
                            .get(),
                    ).documents.forEach { document ->
                        document.data?.let { payload ->
                            lineDocuments[document.id] = payload
                        }
                    }
                }
            }
            MyOrderOwnerFieldNames.forEach { ownerFieldName ->
                Tasks.await(
                    firestore.collection(orderLinesPath)
                        .whereEqualTo(ownerFieldName, member.id)
                        .whereEqualTo("weekKey", previousWeekKey)
                        .get(),
                ).documents.forEach { document ->
                    document.data?.let { payload ->
                        lineDocuments[document.id] = payload
                    }
                }
            }

            hadSuccessfulRead = true
            val groups = lineDocuments.values
                .map { payload ->
                    payload.toMyOrderPreviousLine()
                }
                .groupBy { line -> line.vendorId to line.companyName }
                .map { (groupKey, lines) ->
                    val sortedLines = lines.sortedBy { line ->
                        line.productName.lowercase(Locale.getDefault())
                    }
                    MyOrderPreviousOrderGroup(
                        vendorId = groupKey.first,
                        companyName = groupKey.second,
                        lines = sortedLines,
                        subtotal = sortedLines.sumOf(MyOrderPreviousOrderLine::subtotal),
                    )
                }
                .sortedBy { group -> group.companyName.lowercase(Locale.getDefault()) }
            if (groups.isEmpty()) {
                null
            } else {
                val documentedTotals = orderDocuments.values.mapNotNull { payload ->
                    (payload["total"] as? Number)?.toDouble()
                }
                val total = resolveOrderSummaryTotal(
                    documentedTotals = documentedTotals,
                    calculatedSubtotal = groups.sumOf(MyOrderPreviousOrderGroup::subtotal),
                )
                MyOrderPreviousOrderSnapshot(
                    weekKey = previousWeekKey,
                    groups = groups,
                    total = total,
                )
            }
        }.onSuccess { snapshot ->
            if (snapshot != null) {
                return@withContext snapshot
            }
        }.onFailure { error ->
            lastFailure = error
        }
    }

    if (!hadSuccessfulRead && lastFailure != null) {
        throw lastFailure
    }

    null
}

private fun Map<String, Any>.toMyOrderPreviousLine(): MyOrderPreviousOrderLine {
    val vendorId = (this["vendorId"] as? String)?.trim().orEmpty()
        .ifBlank { "__vendor_unknown__" }
    val companyName = (this["companyName"] as? String)?.trim().orEmpty()
        .ifBlank { vendorId }
    val productName = (this["productName"] as? String)?.trim().orEmpty()
        .ifBlank { this["productId"]?.toString().orEmpty().ifBlank { "Producto" } }
    val unitName = (this["unitName"] as? String)?.trim().orEmpty().ifBlank { "ud." }
    val quantity = (this["quantity"] as? Number)?.toDouble() ?: 0.0
    val subtotal = (this["subtotal"] as? Number)?.toDouble()
        ?: quantity * ((this["priceAtOrder"] as? Number)?.toDouble() ?: 0.0)

    return MyOrderPreviousOrderLine(
        vendorId = vendorId,
        companyName = companyName,
        productId = (this["productId"] as? String)?.trim().orEmpty(),
        productName = productName,
        packagingLine = packagingLineFromOrderLinePayload(this),
        quantityLabel = quantityLabelFromOrderLinePayload(
            quantity = quantity,
            pricingMode = (this["pricingModeAtOrder"] as? String)?.trim(),
            unitName = unitName,
            unitAbbreviation = (this["unitAbbreviation"] as? String)?.trim(),
        ),
        subtotal = subtotal,
        savedPrice = savedOrderUnitPrice(),
        skipsEcoBasketPickup = skipsEcoBasketPickupAtOrder(),
    )
}

private fun Map<String, Any>.readProducerStatusesByVendor(): Map<String, MyOrderProducerStatus> {
    val rawMap = this["producerStatusesByVendor"] as? Map<*, *> ?: return emptyMap()
    return rawMap.entries.mapNotNull { (key, value) ->
        val vendorId = (key as? String)?.trim().orEmpty()
        if (vendorId.isBlank()) {
            null
        } else {
            vendorId to MyOrderProducerStatus.fromWireValue(value as? String)
        }
    }.toMap()
}

private fun packagingLineFromOrderLinePayload(payload: Map<String, Any>): String {
    val containerName = (payload["packContainerName"] as? String)
        ?.takeIf(String::isNotBlank)
    val containerQuantity = (payload["packContainerQty"] as? Number)?.toDouble()
    val containerLabel = listOfNotNull(
        containerQuantity
            ?.takeUnless { it.isApproximatelyOne() }
            ?.toUiDecimal(),
        containerName,
    ).joinToString(separator = " ")
    val measureQuantity = ((payload["unitQty"] as? Number)?.toDouble() ?: 1.0).toUiDecimal()
    val fallbackUnitName = (payload["unitName"] as? String).orEmpty()
    val fallbackUnitPlural = (payload["unitPlural"] as? String).orEmpty().ifBlank { fallbackUnitName }
    val unitQuantity = (payload["unitQty"] as? Number)?.toDouble() ?: 1.0
    val unitLabel = (payload["unitAbbreviation"] as? String)?.takeIf(String::isNotBlank)
        ?: if (unitQuantity.isApproximatelyOne()) fallbackUnitName else fallbackUnitPlural

    return listOf(containerLabel, measureQuantity, unitLabel)
        .filter { value -> value.isNotBlank() }
        .joinToString(separator = " ")
}

private fun quantityLabelFromOrderLinePayload(
    quantity: Double,
    pricingMode: String?,
    unitName: String,
    unitAbbreviation: String?,
): String {
    if (pricingMode.equals("weight", ignoreCase = true)) {
        val labelUnit = unitAbbreviation?.takeIf(String::isNotBlank)
            ?: unitName.ifBlank { "kg" }
        return "${quantity.toUiDecimal()} $labelUnit"
    }
    return if (quantity == 1.0) {
        "1 ud."
    } else {
        "${quantity.toUiDecimal()} uds."
    }
}

private fun LocalDate.toIsoWeekKey(): String {
    val week = get(WeekFields.ISO.weekOfWeekBasedYear())
    val year = get(WeekFields.ISO.weekBasedYear())
    return String.format(Locale.US, "%04d-W%02d", year, week)
}

private fun readMyOrderCartSnapshot(
    context: Context,
    storageKey: String,
): MyOrderCartSnapshot? {
    val preferences = context.getSharedPreferences(MyOrderCartPrefsName, Context.MODE_PRIVATE)
    val quantitiesKey = "$storageKey$MyOrderCartQuantitiesSuffix"
    val optionsKey = "$storageKey$MyOrderCartOptionsSuffix"

    val quantityPayload = runCatching { preferences.getString(quantitiesKey, null) }.getOrNull() ?: return null
    val restoredQuantities = runCatching {
        val quantities = JSONObject(quantityPayload)
        quantities.keys().asSequence().mapNotNull { productId ->
            quantities.optInt(productId).takeIf { it > 0 }?.let { productId to it }
        }.toMap()
    }.getOrNull() ?: return null

    val restoredOptions = runCatching {
        val raw = preferences.getString(optionsKey, null).orEmpty()
        if (raw.isBlank()) {
            emptyMap()
        } else {
            val objectPayload = JSONObject(raw)
            objectPayload.keys().asSequence()
                .mapNotNull { productId ->
                    val option = objectPayload.optString(productId, "")
                    if (option == EcoBasketOptionPickup || option == EcoBasketOptionNoPickup) {
                        productId to option
                    } else {
                        null
                    }
                }
                .toMap()
        }
    }.getOrDefault(emptyMap())

    return MyOrderCartSnapshot(
        selectedQuantities = restoredQuantities,
        selectedEcoBasketOptions = restoredOptions,
    )
}

private fun persistMyOrderCartSnapshot(
    context: Context,
    storageKey: String,
    selectedQuantities: Map<String, Int>,
    selectedEcoBasketOptions: Map<String, String>,
    keepEmptyDraft: Boolean,
) {
    val preferences = context.getSharedPreferences(MyOrderCartPrefsName, Context.MODE_PRIVATE)
    val quantitiesKey = "$storageKey$MyOrderCartQuantitiesSuffix"
    val optionsKey = "$storageKey$MyOrderCartOptionsSuffix"

    val normalizedQuantities = selectedQuantities
        .filterValues { quantity -> quantity > 0 }
    val normalizedOptions = selectedEcoBasketOptions
        .filterKeys { productId -> normalizedQuantities[productId].orZero > 0 }
        .filterValues { option -> option == EcoBasketOptionPickup || option == EcoBasketOptionNoPickup }

    preferences.edit().apply {
        // An explicitly emptied order draft differs from an absent draft.
        if (normalizedQuantities.isEmpty() && !keepEmptyDraft) {
            remove(quantitiesKey)
        } else {
            val quantitiesPayload = JSONObject().apply {
                normalizedQuantities.forEach { (productId, quantity) ->
                    put(productId, quantity)
                }
            }
            putString(quantitiesKey, quantitiesPayload.toString())
        }

        if (normalizedOptions.isEmpty()) {
            remove(optionsKey)
        } else {
            val optionsPayload = JSONObject().apply {
                normalizedOptions.forEach { (productId, option) ->
                    put(productId, option)
                }
            }
            putString(optionsKey, optionsPayload.toString())
        }
    }.apply()
}

private fun readMyOrderConfirmedSnapshot(
    context: Context,
    storageKey: String,
): MyOrderCartSnapshot {
    val preferences = context.getSharedPreferences(MyOrderCartPrefsName, Context.MODE_PRIVATE)
    val quantitiesKey = "$storageKey$MyOrderConfirmedQuantitiesSuffix"
    val optionsKey = "$storageKey$MyOrderConfirmedOptionsSuffix"

    val restoredQuantities = runCatching {
        val raw = preferences.getString(quantitiesKey, null).orEmpty()
        if (raw.isBlank()) {
            emptyMap()
        } else {
            val objectPayload = JSONObject(raw)
            objectPayload.keys().asSequence()
                .mapNotNull { productId ->
                    val quantity = objectPayload.optInt(productId, 0)
                    if (quantity > 0) {
                        productId to quantity
                    } else {
                        null
                    }
                }
                .toMap()
        }
    }.getOrDefault(emptyMap())

    val restoredOptions = runCatching {
        val raw = preferences.getString(optionsKey, null).orEmpty()
        if (raw.isBlank()) {
            emptyMap()
        } else {
            val objectPayload = JSONObject(raw)
            objectPayload.keys().asSequence()
                .mapNotNull { productId ->
                    val option = objectPayload.optString(productId, "")
                    if (option == EcoBasketOptionPickup || option == EcoBasketOptionNoPickup) {
                        productId to option
                    } else {
                        null
                    }
                }
                .toMap()
        }
    }.getOrDefault(emptyMap())

    return MyOrderCartSnapshot(
        selectedQuantities = restoredQuantities,
        selectedEcoBasketOptions = restoredOptions,
    )
}

private fun persistMyOrderConfirmedSnapshot(
    context: Context,
    storageKey: String,
    selectedQuantities: Map<String, Int>,
    selectedEcoBasketOptions: Map<String, String>,
) {
    val preferences = context.getSharedPreferences(MyOrderCartPrefsName, Context.MODE_PRIVATE)
    val quantitiesKey = "$storageKey$MyOrderConfirmedQuantitiesSuffix"
    val optionsKey = "$storageKey$MyOrderConfirmedOptionsSuffix"

    val normalizedQuantities = selectedQuantities
        .filterValues { quantity -> quantity > 0 }
    val normalizedOptions = selectedEcoBasketOptions
        .filterKeys { productId -> normalizedQuantities[productId].orZero > 0 }
        .filterValues { option -> option == EcoBasketOptionPickup || option == EcoBasketOptionNoPickup }

    preferences.edit().apply {
        if (normalizedQuantities.isEmpty()) {
            remove(quantitiesKey)
        } else {
            val quantitiesPayload = JSONObject().apply {
                normalizedQuantities.forEach { (productId, quantity) ->
                    put(productId, quantity)
                }
            }
            putString(quantitiesKey, quantitiesPayload.toString())
        }

        if (normalizedOptions.isEmpty()) {
            remove(optionsKey)
        } else {
            val optionsPayload = JSONObject().apply {
                normalizedOptions.forEach { (productId, option) ->
                    put(productId, option)
                }
            }
            putString(optionsKey, optionsPayload.toString())
        }
    }.apply()
}

private data class MyOrderCheckoutLineSnapshot(
    val product: Product,
    val unitsSelected: Int,
    val quantityAtOrder: Double,
    val subtotal: Double,
    val ecoBasketOption: String?,
)

@VisibleForTesting
internal fun resolveUniqueExistingMyOrderId(existingOrderIds: Collection<String>): String? =
    existingOrderIds
        .map(String::trim)
        .filter(String::isNotBlank)
        .distinct()
        .singleOrNull()

@VisibleForTesting
internal fun resolveMyOrderCheckoutOrderId(
    deterministicOrderId: String,
    existingOrderIds: Collection<String>,
): String? {
    val normalizedExistingOrderIds = existingOrderIds
        .map(String::trim)
        .filter(String::isNotBlank)
        .distinct()

    return when (normalizedExistingOrderIds.size) {
        0 -> deterministicOrderId
        1 -> normalizedExistingOrderIds.single()
        else -> null
    }
}

internal enum class MyOrderCheckoutSubmission { SAVED, PRICE_CHANGED, WINDOW_CLOSED, FAILED }

@VisibleForTesting
internal suspend fun submitCheckoutOrderToFirestore(
    currentMember: Member?,
    weekKey: String,
    products: List<Product>,
    selectedQuantities: Map<String, Int>,
    selectedEcoBasketOptions: Map<String, String>,
    firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    environment: ReguertaFirestoreEnvironment = ReguertaRuntimeEnvironment.currentFirestoreEnvironment(),
    defaultDeliveryDayOfWeek: DeliveryWeekday? = null,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride> = emptyList(),
    nowMillisProvider: () -> Long = System::currentTimeMillis,
): MyOrderCheckoutSubmission = withContext(Dispatchers.IO) {
    try {
        val member = currentMember ?: return@withContext MyOrderCheckoutSubmission.FAILED
        val lineSnapshots = products.mapNotNull { product ->
            val units = selectedQuantities[product.id].orZero
            if (units <= 0) return@mapNotNull null
            val quantity = product.selectedQuantity(units)
            MyOrderCheckoutLineSnapshot(
                product = product,
                unitsSelected = units,
                quantityAtOrder = quantity,
                subtotal = quantity * product.price,
                ecoBasketOption = ecoBasketOptionAtCheckout(product.isEcoBasket, selectedEcoBasketOptions[product.id]),
            )
        }
        if (lineSnapshots.isEmpty()) return@withContext MyOrderCheckoutSubmission.FAILED

        fun isStillOpen() = isCheckoutOpenForWeek(
            weekKey, defaultDeliveryDayOfWeek, deliveryCalendarOverrides, nowMillisProvider(),
        )
        if (!isStillOpen()) return@withContext MyOrderCheckoutSubmission.WINDOW_CLOSED

        val path = ReguertaFirestorePath(environment = environment)
        val ordersPath = path.collectionPath(ReguertaFirestoreCollection.ORDERS)
        val orderLinesPath = path.collectionPath(ReguertaFirestoreCollection.ORDER_LINES)
        val productsPath = path.collectionPath(ReguertaFirestoreCollection.PRODUCTS)
        val deterministicOrderId = "${member.id}_$weekKey"
        val currentOrderDocuments = linkedMapOf<String, DocumentSnapshot>()
        MyOrderOwnerFieldNames.forEach { ownerFieldName ->
            Tasks.await(
                firestore.collection(ordersPath)
                    .whereEqualTo(ownerFieldName, member.id)
                    .whereEqualTo("weekKey", weekKey)
                    .get(Source.SERVER),
            ).documents.forEach { document ->
                currentOrderDocuments[document.id] = document
            }
        }
        val effectiveOrderId = resolveMyOrderCheckoutOrderId(
            deterministicOrderId = deterministicOrderId,
            existingOrderIds = currentOrderDocuments.keys,
        ) ?: return@withContext MyOrderCheckoutSubmission.FAILED
        val currentOrder = currentOrderDocuments[effectiveOrderId]
        val orderReference = currentOrder?.reference ?: firestore.document("$ordersPath/$effectiveOrderId")
        val existingLineDocuments = linkedMapOf<String, DocumentSnapshot>()
        MyOrderOwnerFieldNames.forEach { ownerFieldName ->
            Tasks.await(
                firestore.collection(orderLinesPath)
                    .whereEqualTo("orderId", effectiveOrderId)
                    .whereEqualTo(ownerFieldName, member.id)
                    .get(Source.SERVER),
            ).documents.forEach { document ->
                existingLineDocuments[document.id] = document
            }
        }
        if (!isStillOpen()) return@withContext MyOrderCheckoutSubmission.WINDOW_CLOSED

        fun writeOrder(
            previousOrder: DocumentSnapshot?,
            previousLines: Collection<DocumentSnapshot>,
            setDocument: (DocumentReference, Map<String, Any?>) -> Unit,
            deleteDocument: (DocumentReference) -> Unit,
        ) {
            val nowTimestamp = Timestamp(Date(nowMillisProvider()))
            val createdAtTimestamp = previousOrder?.getTimestamp("createdAt") ?: nowTimestamp
            val deliveryDateTimestamp = previousOrder?.getTimestamp("deliveryDate") ?: nowTimestamp
            val weekNumber = weekKey.substringAfter("-W").toInt()
            val total = lineSnapshots.sumOf { it.subtotal }
            val totalsByVendor = lineSnapshots.groupBy { it.product.vendorId }
                .mapValues { (_, lines) -> lines.sumOf(MyOrderCheckoutLineSnapshot::subtotal) }
            setDocument(
                orderReference,
                mapOf(
                    "userId" to member.id,
                    "consumerDisplayName" to member.displayName,
                    "week" to weekNumber,
                    "weekKey" to weekKey,
                    "deliveryDate" to deliveryDateTimestamp,
                    "consumerStatus" to "confirmado",
                    "total" to total,
                    "totalsByVendor" to totalsByVendor,
                    "isAutoGenerated" to false,
                    "createdAt" to createdAtTimestamp,
                    "updatedAt" to nowTimestamp,
                    "confirmedAt" to nowTimestamp,
                ),
            )

            previousLines.forEach { lineDocument -> deleteDocument(lineDocument.reference) }
            lineSnapshots.forEach { line ->
                val documentId = "${effectiveOrderId}_${line.product.id}"
                val orderLineReference = firestore.document("$orderLinesPath/$documentId")
                setDocument(
                    orderLineReference,
                    mapOf(
                        "orderId" to effectiveOrderId,
                        "userId" to member.id,
                        "productId" to line.product.id,
                        "vendorId" to line.product.vendorId,
                        "consumerDisplayName" to member.displayName,
                        "companyName" to line.product.companyName,
                        "productName" to line.product.name,
                        "productImageUrl" to line.product.productImageUrl,
                        "quantity" to line.quantityAtOrder,
                        "priceAtOrder" to line.product.price,
                        "subtotal" to line.subtotal,
                        "pricingModeAtOrder" to line.product.pricingMode.wireValue(),
                        "unitName" to line.product.unitName,
                        "unitAbbreviation" to line.product.unitAbbreviation,
                        "unitPlural" to line.product.unitPlural,
                        "unitQty" to line.product.unitQty,
                        "packContainerName" to line.product.packContainerName,
                        "packContainerAbbreviation" to line.product.packContainerAbbreviation,
                        "packContainerPlural" to line.product.packContainerPlural,
                        "packContainerQty" to line.product.packContainerQty,
                        "ecoBasketOptionAtOrder" to line.ecoBasketOption,
                        "week" to weekNumber,
                        "weekKey" to weekKey,
                        "createdAt" to nowTimestamp,
                        "updatedAt" to nowTimestamp,
                    ),
                )
            }
        }

        val basketLines = lineSnapshots.filter { it.product.isEcoBasket }
        if (basketLines.isEmpty()) {
            val batch = firestore.batch()
            writeOrder(
                currentOrder, existingLineDocuments.values,
                { reference, fields -> batch.set(reference, fields, SetOptions.merge()) },
                { reference -> batch.delete(reference) },
            )
            Tasks.await(batch.commit())
        } else {
            val scheduleReference = firestore.document(path.documentPath(ReguertaFirestoreCollection.ECO_BASKET_PRICING, "schedule"))
            val result = Tasks.await(
                firestore.runTransaction { transaction ->
                    // Read only known owned orders and lines. Strict Rules may deny a get of a missing order.
                    val confirmedOrder = currentOrder?.let { transaction.get(it.reference) }
                    val confirmedLines = existingLineDocuments.values.map { transaction.get(it.reference) }
                    val schedule = transaction.get(scheduleReference).ecoBasketPriceSchedule()
                    if (!isStillOpen()) return@runTransaction MyOrderCheckoutSubmission.WINDOW_CLOSED
                    if (confirmedOrder?.data != currentOrder?.data || confirmedLines.any { !it.exists() }) {
                        return@runTransaction MyOrderCheckoutSubmission.FAILED
                    }
                    val paidPricesByProduct = confirmedLines.mapNotNull { document ->
                        val productId = document.get("productId") as? String ?: return@mapNotNull null
                        productId to document.data.orEmpty().savedOrderUnitPrice()
                    }.groupBy({ it.first }, { it.second })
                    if (basketLines.any { line ->
                            val paidPrices = paidPricesByProduct[line.product.id].orEmpty()
                            val legacyListingPrice = if (schedule == null && paidPrices.isEmpty()) {
                                val listing = transaction.get(firestore.document("$productsPath/${line.product.id}"))
                                listing.data?.let { fields ->
                                    runCatching { decodeProductDocument(listing.id, fields) }.getOrNull()
                                }?.takeIf { product ->
                                    product.isEcoBasket && product.isVisibleInOrdering && product.vendorId == line.product.vendorId
                                }?.price
                            } else {
                                null
                            }
                            !ecoBasketQuoteMatches(
                                shownPrice = line.product.price,
                                previousLinePrices = paidPrices,
                                priceSchedule = schedule,
                                weekKey = weekKey,
                                legacyListingPrice = legacyListingPrice,
                            )
                        }
                    ) {
                        return@runTransaction MyOrderCheckoutSubmission.PRICE_CHANGED
                    }
                    if (!isStillOpen()) return@runTransaction MyOrderCheckoutSubmission.WINDOW_CLOSED
                    writeOrder(
                        confirmedOrder, confirmedLines,
                        { reference, fields -> transaction.set(reference, fields, SetOptions.merge()) },
                        { reference -> transaction.delete(reference) },
                    )
                    MyOrderCheckoutSubmission.SAVED
                },
            )
            if (result != MyOrderCheckoutSubmission.SAVED) return@withContext result
        }
        if (Tasks.await(orderReference.get(Source.SERVER)).exists()) {
            MyOrderCheckoutSubmission.SAVED
        } else {
            MyOrderCheckoutSubmission.FAILED
        }
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        MyOrderCheckoutSubmission.FAILED
    }
}

private fun ProductPricingMode.wireValue(): String =
    when (this) {
        ProductPricingMode.WEIGHT -> "weight"
        ProductPricingMode.FIXED -> "fixed"
    }

private val Int?.orZero: Int
    get() = this ?: 0
