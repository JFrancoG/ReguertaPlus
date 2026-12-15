package com.reguerta.user.presentation.products

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.reguerta.user.R
import com.reguerta.user.domain.access.Member
import com.reguerta.user.domain.access.isProducer
import com.reguerta.user.domain.products.Product
import com.reguerta.user.domain.products.ProductContainerOption
import com.reguerta.user.presentation.root.ProductCatalogLoadState
import com.reguerta.user.presentation.root.ProductDraft
import com.reguerta.user.presentation.root.canManageSessionProductCatalog
import com.reguerta.user.ui.components.ReguertaMessageCard
import com.reguerta.user.ui.components.auth.ReguertaButton
import com.reguerta.user.ui.components.auth.ReguertaButtonVariant
import com.reguerta.user.ui.components.auth.ReguertaDialog
import com.reguerta.user.ui.components.auth.ReguertaDialogAction
import com.reguerta.user.ui.components.auth.ReguertaDialogType
import com.reguerta.user.ui.components.auth.archiveActionButtonColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException

private class ProductArchiveTarget(val productId: String)

private class ProductSaveNotice(val productId: String, val isCreation: Boolean)

private class ProductImageUploadNotice(val revision: Long, val failed: Boolean)

@Composable
fun ProductsRoute(
    currentMember: Member?,
    sessionEpoch: Long,
    products: List<Product>,
    draft: ProductDraft,
    editingProductId: String?,
    editorRevision: Long,
    loadState: ProductCatalogLoadState,
    isSaving: Boolean,
    isUploadingImage: Boolean,
    onRefresh: () -> Unit,
    onDraftChanged: (ProductDraft) -> Unit,
    onCreateProduct: () -> Unit,
    onEditProduct: (String) -> Unit,
    onPickImage: (Uri, onFailure: (Long) -> Unit, onSuccess: (Long) -> Unit) -> Unit,
    onClearImage: () -> Unit,
    onCancelEditor: () -> Unit,
    onSaveProduct: (onFailure: () -> Unit, onSuccess: (String) -> Unit) -> Unit,
    onArchiveProduct: (String, onFailure: () -> Unit, onSuccess: () -> Unit) -> Unit,
    onLoadEcoBasketPrice: (suspend () -> Double?)? = null,
) {
    val activeProducts = remember(products) { products.filterNot { it.archived } }
    val archivedProducts = remember(products) { products.filter { it.archived } }
    val isEditing = isProductEditorOpen(editingProductId)
    val canManageEcoBasket = currentMember?.isProducer == true && currentMember.producerParity != null
    val canManageCommonPurchase = currentMember?.let { member ->
        member.isCommonPurchaseManager && !member.isProducer
    } == true
    val memberId = currentMember?.id
    val canManageArchive = currentMember?.canManageSessionProductCatalog == true
    val needsEcoBasketPrice = canManageEcoBasket && if (isEditing) {
        ProductContainerOption.matching(draft.packContainerName) == ProductContainerOption.ECO_BASKET
    } else {
        activeProducts.any(Product::isEcoBasket)
    }
    var agreedEcoBasketPrice by remember(memberId, sessionEpoch, editingProductId) { mutableStateOf<Double?>(null) }
    var isLoadingEcoBasketPrice by remember(memberId, sessionEpoch, editingProductId) { mutableStateOf(false) }
    var ecoBasketPriceRead by remember(memberId, sessionEpoch, editingProductId) { mutableIntStateOf(0) }
    val loadEcoBasketPrice by rememberUpdatedState(onLoadEcoBasketPrice)
    LaunchedEffect(needsEcoBasketPrice, memberId, sessionEpoch, editingProductId, ecoBasketPriceRead) {
        if (!needsEcoBasketPrice) return@LaunchedEffect
        isLoadingEcoBasketPrice = true
        agreedEcoBasketPrice = try {
            loadEcoBasketPrice?.invoke()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            null
        } finally {
            isLoadingEcoBasketPrice = false
        }
    }
    var highlightedProductId by rememberSaveable(memberId, sessionEpoch) { mutableStateOf<String?>(null) }
    var saveNotice by remember(memberId, sessionEpoch, canManageArchive) { mutableStateOf<ProductSaveNotice?>(null) }
    var productToRevealId by remember(memberId, sessionEpoch, canManageArchive) { mutableStateOf<String?>(null) }
    var pendingArchive by remember(memberId, sessionEpoch) { mutableStateOf<ProductArchiveTarget?>(null) }
    fun canArchive(product: Product) = canManageArchive && product.vendorId == memberId

    val archiveTarget = pendingArchive
    val archiveProduct = archiveTarget?.takeUnless { isEditing }?.let { target ->
        activeProducts.firstOrNull { product -> product.id == target.productId && canArchive(product) }
    }
    val confirmableArchiveTarget by rememberUpdatedState(archiveTarget.takeIf { archiveProduct != null && !isSaving })

    LaunchedEffect(archiveTarget, archiveProduct?.id) {
        if (archiveTarget != null && archiveProduct == null && pendingArchive === archiveTarget) {
            pendingArchive = null
        }
    }

    LaunchedEffect(highlightedProductId) {
        val productId = highlightedProductId ?: return@LaunchedEffect
        delay(1_600)
        if (highlightedProductId == productId) {
            highlightedProductId = null
        }
    }

    if (isEditing) {
        LaunchedEffect(Unit) {
            saveNotice = null
            productToRevealId = null
        }
        var showSaveFailure by remember(memberId, sessionEpoch, editingProductId) { mutableStateOf(false) }
        var imageUploadNotice by remember(memberId, sessionEpoch, editingProductId) {
            mutableStateOf<ProductImageUploadNotice?>(null)
        }
        ProductEditorRoute(
            draft = draft,
            editingProductId = editingProductId,
            canManageEcoBasket = canManageEcoBasket,
            canManageCommonPurchase = canManageCommonPurchase,
            isSaving = isSaving,
            isUploadingImage = isUploadingImage,
            onDraftChanged = onDraftChanged,
            onPickImage = { sourceUri ->
                onPickImage(
                    sourceUri,
                    { revision -> imageUploadNotice = ProductImageUploadNotice(revision, failed = true) },
                    { revision -> imageUploadNotice = ProductImageUploadNotice(revision, failed = false) },
                )
            },
            onClearImage = onClearImage,
            onSave = {
                onSaveProduct({ showSaveFailure = true }) { savedProductId ->
                    highlightedProductId = null
                    saveNotice = ProductSaveNotice(savedProductId, isCreation = editingProductId == "")
                    onCancelEditor()
                }
            },
            agreedEcoBasketPrice = agreedEcoBasketPrice,
            isLoadingEcoBasketPrice = isLoadingEcoBasketPrice,
            onRetryEcoBasketPrice = { ecoBasketPriceRead += 1 },
        )
        val uploadNotice = imageUploadNotice?.takeIf { it.revision == editorRevision }
        if (showSaveFailure) {
            ProductErrorDialog(
                title = stringResource(R.string.feedback_unable_save_changes),
                message = stringResource(R.string.products_save_failure_dialog_message),
                onDismiss = { showSaveFailure = false },
            )
        } else if (uploadNotice != null) {
            val title = if (uploadNotice.failed) {
                R.string.products_image_upload_failed_dialog_title
            } else {
                R.string.products_image_uploaded_dialog_title
            }
            val message = if (uploadNotice.failed) {
                R.string.products_image_upload_failed_dialog_message
            } else {
                R.string.products_image_uploaded_dialog_message
            }
            ReguertaDialog(
                type = if (uploadNotice.failed) ReguertaDialogType.ERROR else ReguertaDialogType.INFO,
                title = stringResource(title),
                message = stringResource(message),
                primaryAction = ReguertaDialogAction(
                    label = stringResource(R.string.common_action_accept),
                    onClick = { if (imageUploadNotice === uploadNotice) imageUploadNotice = null },
                ),
            )
        }
        return
    }

    var showArchiveFailure by remember(memberId, sessionEpoch, canManageArchive) { mutableStateOf(false) }
    var catalogHeight by remember { mutableIntStateOf(0) }
    var footerHeight by remember { mutableIntStateOf(0) }
    val trailingSpace = maxOf(128.dp, with(LocalDensity.current) { footerHeight.toDp() })

    @Composable
    fun CatalogProductRow(product: Product) {
        key(product.id) {
            val revealModifier = if (productToRevealId == product.id) {
                Modifier.revealProductCard(catalogHeight, footerHeight) {
                    if (productToRevealId == product.id) {
                        highlightedProductId = product.id
                        productToRevealId = null
                    }
                }
            } else {
                Modifier
            }
            ProductListItem(
                product = product,
                isHighlighted = highlightedProductId == product.id,
                onEdit = { onEditProduct(product.id) },
                onArchive = if (!product.archived && canArchive(product)) {
                    { pendingArchive = ProductArchiveTarget(product.id) }
                } else {
                    null
                },
                modifier = revealModifier,
            )
        }
    }

    Box(
        modifier = Modifier.fillMaxSize().onSizeChanged { catalogHeight = it.height },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (loadState) {
                ProductCatalogLoadState.LOADING -> ReguertaMessageCard(stringResource(R.string.products_loading))
                ProductCatalogLoadState.FAILED -> ReguertaMessageCard(stringResource(R.string.products_load_failed)) {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        ReguertaButton(
                            label = stringResource(R.string.products_retry),
                            onClick = onRefresh,
                            modifier = Modifier.widthIn(min = maxWidth / 2),
                            fullWidth = LocalDensity.current.fontScale >= 1.3f,
                        )
                    }
                }
                ProductCatalogLoadState.LOADED -> if (activeProducts.isEmpty()) {
                    ReguertaMessageCard(stringResource(R.string.products_empty_state))
                }
                ProductCatalogLoadState.IDLE -> Unit
            }

            if (loadState != ProductCatalogLoadState.LOADING) {
                activeProducts.forEach { product ->
                    val effective = agreedEcoBasketPrice?.takeIf { product.isEcoBasket }
                    CatalogProductRow(if (effective == null) product else product.copy(price = effective))
                }

                if (archivedProducts.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.products_archived_section_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    archivedProducts.forEach { CatalogProductRow(it) }
                }
            }

            Spacer(modifier = Modifier.height(trailingSpace))
        }

        ReguertaButton(
            label = stringResource(R.string.products_create_action),
            onClick = onCreateProduct,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { footerHeight = it.height }
                .navigationBarsPadding()
                .padding(start = 28.dp, end = 28.dp, bottom = 8.dp),
            variant = ReguertaButtonVariant.PRIMARY,
        )
    }

    val notice = saveNotice
    if (notice != null) {
        val title = if (notice.isCreation) {
            R.string.products_created_dialog_title
        } else {
            R.string.products_updated_dialog_title
        }
        val message = if (notice.isCreation) {
            R.string.products_created_dialog_message
        } else {
            R.string.products_updated_dialog_message
        }
        ReguertaDialog(
            type = ReguertaDialogType.INFO,
            title = stringResource(title),
            message = stringResource(message),
            primaryAction = ReguertaDialogAction(
                label = stringResource(R.string.common_action_accept),
                onClick = {
                    if (saveNotice === notice) {
                        saveNotice = null
                        productToRevealId = notice.productId
                    }
                },
            ),
        )
    } else if (showArchiveFailure) {
        ProductErrorDialog(
            title = stringResource(R.string.products_archive_failure_dialog_title),
            message = stringResource(R.string.products_archive_failure_dialog_message),
            onDismiss = { showArchiveFailure = false },
        )
    } else if (archiveTarget != null && archiveProduct != null) {
        val dismiss = {
            if (pendingArchive === archiveTarget) pendingArchive = null
        }
        ReguertaDialog(
            type = ReguertaDialogType.ERROR,
            title = stringResource(R.string.products_archive_dialog_title),
            message = stringResource(R.string.products_archive_dialog_message, archiveProduct.name),
            primaryAction = ReguertaDialogAction(
                label = stringResource(R.string.products_archive_action),
                enabled = !isSaving,
                onClick = {
                    if (pendingArchive === archiveTarget && confirmableArchiveTarget === archiveTarget) {
                        pendingArchive = null
                        onArchiveProduct(archiveTarget.productId, { showArchiveFailure = true }) {
                            highlightedProductId = archiveTarget.productId
                        }
                    }
                },
            ),
            secondaryAction = ReguertaDialogAction(
                label = stringResource(R.string.common_action_cancel),
                onClick = dismiss,
            ),
            equalWidthActionsAtStandardTextSize = true,
            primaryActionColors = archiveActionButtonColors(),
            onDismissRequest = dismiss,
        )
    }
}

@Composable
private fun Modifier.revealProductCard(
    catalogHeight: Int,
    footerHeight: Int,
    onRevealed: () -> Unit,
): Modifier {
    val requester = remember { BringIntoViewRequester() }
    var cardSize by remember { mutableStateOf(IntSize.Zero) }
    val currentOnRevealed by rememberUpdatedState(onRevealed)
    LaunchedEffect(cardSize, catalogHeight, footerHeight) {
        val visibleHeight = catalogHeight - footerHeight
        if (cardSize == IntSize.Zero || visibleHeight <= 0 || footerHeight == 0) return@LaunchedEffect
        // Extend the requested bounds so the card clears the floating add button.
        val bottom = minOf(cardSize.height, visibleHeight) + footerHeight
        requester.bringIntoView(Rect(0f, 0f, cardSize.width.toFloat(), bottom.toFloat()))
        currentOnRevealed()
    }
    return bringIntoViewRequester(requester).onGloballyPositioned { cardSize = it.size }
}

@Composable
private fun ProductErrorDialog(title: String, message: String, onDismiss: () -> Unit) {
    ReguertaDialog(
        type = ReguertaDialogType.ERROR,
        title = title,
        message = message,
        primaryAction = ReguertaDialogAction(
            label = stringResource(R.string.common_action_close),
            onClick = onDismiss,
        ),
        onDismissRequest = onDismiss,
    )
}
