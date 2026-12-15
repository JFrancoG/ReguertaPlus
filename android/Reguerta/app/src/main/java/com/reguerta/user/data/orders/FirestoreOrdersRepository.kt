package com.reguerta.user.data.orders

import com.google.android.gms.tasks.Tasks
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.reguerta.user.data.firestore.ReguertaFirestoreCollection
import com.reguerta.user.data.firestore.ReguertaFirestoreEnvironment
import com.reguerta.user.data.firestore.ReguertaFirestorePath
import com.reguerta.user.domain.orders.OrderSummaryGroup
import com.reguerta.user.domain.orders.OrderSummaryLine
import com.reguerta.user.domain.orders.OrderSummarySnapshot
import com.reguerta.user.domain.orders.OrdersRepository
import com.reguerta.user.domain.orders.ReceivedOrderBulkWeightUnit
import com.reguerta.user.domain.orders.ReceivedOrderLineRecord
import com.reguerta.user.domain.orders.ReceivedOrderProducerStatus
import com.reguerta.user.domain.orders.ReceivedOrderStatusWriteResult
import com.reguerta.user.domain.orders.ReceivedOrdersMemberGroup
import com.reguerta.user.domain.orders.ReceivedOrdersMemberLine
import com.reguerta.user.domain.orders.ReceivedOrdersProductRow
import com.reguerta.user.domain.orders.ReceivedOrdersSnapshot
import com.reguerta.user.domain.orders.isValidIsoWeekKey
import com.reguerta.user.domain.orders.receivedOrderSaleUnitKey
import com.reguerta.user.domain.orders.resolveOrderSummaryTotal
import com.reguerta.user.domain.orders.toReceivedOrderStatusWriteResult
import com.reguerta.user.domain.products.ProductContainerOption
import com.reguerta.user.domain.products.ProductMeasureOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Date
import java.util.Locale

private val OrderOwnerFieldNames = listOf("userId", "memberId")

class FirestoreOrdersRepository(
    private val firestore: FirebaseFirestore,
    environment: ReguertaFirestoreEnvironment? = null,
) : OrdersRepository {
    private val firestorePath = ReguertaFirestorePath(environment = environment)

    private val ordersPath: String
        get() = firestorePath.collectionPath(ReguertaFirestoreCollection.ORDERS)

    private val orderLinesPath: String
        get() = firestorePath.collectionPath(ReguertaFirestoreCollection.ORDER_LINES)

    override suspend fun orderHistoryWeekKeys(currentMemberId: String?): List<String> = withContext(Dispatchers.IO) {
        val memberId = currentMemberId?.trim()?.takeIf(String::isNotBlank) ?: return@withContext emptyList()
        val weekKeys = linkedSetOf<String>()

        OrderOwnerFieldNames.forEach { fieldName ->
            val ordersSnapshot = Tasks.await(
                firestore.collection(ordersPath)
                    .whereEqualTo(fieldName, memberId)
                    .get(),
            )
            ordersSnapshot.documents.forEach { document ->
                orderHistoryWeekKey(document.data.orEmpty(), document.id)?.let(weekKeys::add)
            }

            val linesSnapshot = Tasks.await(
                firestore.collection(orderLinesPath)
                    .whereEqualTo(fieldName, memberId)
                    .get(),
            )
            linesSnapshot.documents.forEach { document ->
                orderHistoryWeekKey(document.data.orEmpty(), document.id)?.let(weekKeys::add)
            }
        }
        weekKeys.sorted()
    }

    override suspend fun orderSummarySnapshot(
        currentMemberId: String?,
        weekKey: String,
    ): OrderSummarySnapshot? = withContext(Dispatchers.IO) {
        val memberId = currentMemberId?.trim()?.takeIf(String::isNotBlank) ?: return@withContext null
        val normalizedWeekKey = weekKey.trim().takeIf(String::isValidIsoWeekKey) ?: return@withContext null
        val deterministicOrderId = "${memberId}_$normalizedWeekKey"
        val orderDocuments = fetchMemberOrderDocuments(
            memberId = memberId,
            weekKey = normalizedWeekKey,
        )
        val candidateOrderIds = (listOf(deterministicOrderId) + orderDocuments.keys)
            .map(String::trim)
            .filter(String::isNotBlank)
            .distinct()
        val lineDocuments = fetchMemberOrderLineDocuments(
            memberId = memberId,
            weekKey = normalizedWeekKey,
            candidateOrderIds = candidateOrderIds,
        )
        val groups = buildOrderSummaryGroups(lineDocuments.values.map(::orderSummaryLine))
        if (groups.isEmpty()) {
            null
        } else {
            val documentedTotals = orderDocuments.values.mapNotNull { payload ->
                (payload["total"] as? Number)?.toDouble()
            }
            val total = resolveOrderSummaryTotal(
                documentedTotals = documentedTotals,
                calculatedSubtotal = groups.sumOf(OrderSummaryGroup::subtotal),
            )
            OrderSummarySnapshot(
                weekKey = normalizedWeekKey,
                groups = groups,
                total = total,
            )
        }
    }

    override suspend fun receivedOrdersHistoryWeekKeys(producerId: String?): List<String> = withContext(Dispatchers.IO) {
        val resolvedProducerId = producerId?.trim()?.takeIf(String::isNotBlank) ?: return@withContext emptyList()
        val weekKeys = linkedSetOf<String>()

        val snapshot = Tasks.await(
            firestore.collection(orderLinesPath)
                .whereEqualTo("vendorId", resolvedProducerId)
                .get(),
        )
        snapshot.documents.forEach { document ->
            val weekKey = (document.data.orEmpty()["weekKey"] as? String)?.trim()
            if (!weekKey.isNullOrBlank() && weekKey.isValidIsoWeekKey()) {
                weekKeys += weekKey
            }
        }
        weekKeys.sorted()
    }

    override suspend fun receivedOrdersSnapshot(
        producerId: String?,
        weekKey: String,
        markUnreadAsRead: Boolean,
    ): ReceivedOrdersSnapshot? = withContext(Dispatchers.IO) {
        val resolvedProducerId = producerId?.trim()?.takeIf(String::isNotBlank) ?: return@withContext null
        val normalizedWeekKey = weekKey.trim().takeIf(String::isValidIsoWeekKey) ?: return@withContext null
        val lines = fetchReceivedOrderLinesForProducer(
            producerId = resolvedProducerId,
            weekKey = normalizedWeekKey,
        )
        if (lines.isEmpty()) return@withContext null

        var statusesByOrderId = fetchReceivedOrderStatusesByOrderId(
            orderIds = lines.map(ReceivedOrderLineRecord::orderId).distinct(),
            producerId = resolvedProducerId,
        )
        if (markUnreadAsRead) {
            val unreadOrderIds = statusesByOrderId
                .filterValues { status -> status == ReceivedOrderProducerStatus.UNREAD }
                .keys
                .toList()
            if (unreadOrderIds.isNotEmpty()) {
                val refreshedStatuses = refreshUnreadOrderStatuses(
                    orderIds = unreadOrderIds,
                    producerId = resolvedProducerId,
                )
                statusesByOrderId = statusesByOrderId + refreshedStatuses
            }
        }
        buildReceivedOrdersSnapshot(lines, statusesByOrderId)
    }

    override suspend fun updateReceivedOrderProducerStatus(
        orderId: String,
        producerId: String,
        status: ReceivedOrderProducerStatus,
        nowMillis: Long,
    ): ReceivedOrderStatusWriteResult = withContext(Dispatchers.IO) {
        var lastFailure = ReceivedOrderStatusWriteResult.FAILURE
        try {
            val orderReference = firestore.document("$ordersPath/$orderId")
            val timestamp = Timestamp(Date(nowMillis))
            if (status == ReceivedOrderProducerStatus.DELIVERED) {
                Tasks.await(
                    firestore.runTransaction { transaction ->
                        val existingOrder = transaction.get(orderReference).data.orEmpty()
                        val fields = producerStatusUpdateFields(producerId, status, timestamp, existingOrder)
                        transaction.update(orderReference, fields)
                    },
                )
            } else {
                val fields = producerStatusUpdateFields(producerId, status, timestamp)
                Tasks.await(orderReference.update(fields))
            }
            return@withContext ReceivedOrderStatusWriteResult.SUCCESS
        } catch (throwable: Throwable) {
            lastFailure = throwable.toReceivedOrderStatusWriteResult()
        }
        lastFailure
    }

    private fun fetchMemberOrderDocuments(
        memberId: String,
        weekKey: String,
    ): Map<String, Map<String, Any>> {
        val orderDocuments = linkedMapOf<String, Map<String, Any>>()

        OrderOwnerFieldNames.forEach { ownerFieldName ->
            val weekOrdersSnapshot = Tasks.await(
                firestore.collection(ordersPath)
                    .whereEqualTo(ownerFieldName, memberId)
                    .whereEqualTo("weekKey", weekKey)
                    .get(),
            )
            weekOrdersSnapshot.documents.forEach { document ->
                orderDocuments[document.id] = document.data.orEmpty()
            }
        }
        return orderDocuments
    }

    private fun fetchMemberOrderLineDocuments(
        memberId: String,
        weekKey: String,
        candidateOrderIds: List<String>,
    ): Map<String, Map<String, Any>> {
        val lineDocuments = linkedMapOf<String, Map<String, Any>>()
        candidateOrderIds.forEach { orderId ->
            OrderOwnerFieldNames.forEach { ownerFieldName ->
                val linesSnapshot = Tasks.await(
                    firestore.collection(orderLinesPath)
                        .whereEqualTo("orderId", orderId)
                        .whereEqualTo(ownerFieldName, memberId)
                        .get(),
                )
                linesSnapshot.documents.forEach { document ->
                    lineDocuments[document.id] = document.data.orEmpty()
                }
            }
        }

        OrderOwnerFieldNames.forEach { ownerFieldName ->
            val weekLinesSnapshot = Tasks.await(
                firestore.collection(orderLinesPath)
                    .whereEqualTo(ownerFieldName, memberId)
                    .whereEqualTo("weekKey", weekKey)
                    .get(),
            )
            weekLinesSnapshot.documents.forEach { document ->
                lineDocuments[document.id] = document.data.orEmpty()
            }
        }
        return lineDocuments
    }

    private fun fetchReceivedOrderLinesForProducer(
        producerId: String,
        weekKey: String,
    ): List<ReceivedOrderLineRecord> {
        val dedupedByKey = linkedMapOf<String, ReceivedOrderLineRecord>()

        val snapshot = Tasks.await(
            firestore.collection(orderLinesPath)
                .whereEqualTo("vendorId", producerId)
                .whereEqualTo("weekKey", weekKey)
                .get(),
        )
        snapshot.documents.forEach { document ->
            val payload = document.data.orEmpty()
            receivedOrderLineRecord(payload, fallbackDocumentId = document.id)?.let { line ->
                dedupedByKey[line.dedupKey] = line
            }
        }

        return dedupedByKey.values.sortedWith(
            compareBy(
                { it.consumerDisplayName.lowercase(Locale.ROOT) },
                { it.productName.lowercase(Locale.ROOT) },
            ),
        )
    }

    private fun fetchReceivedOrderStatusesByOrderId(
        orderIds: List<String>,
        producerId: String,
    ): Map<String, ReceivedOrderProducerStatus> {
        if (orderIds.isEmpty()) return emptyMap()

        val statusesByOrderId = mutableMapOf<String, ReceivedOrderProducerStatus>()
        orderIds.distinct().forEach { orderId ->
            val document = Tasks.await(firestore.document("$ordersPath/$orderId").get())
            if (document.exists()) {
                statusesByOrderId[document.id] = document.data.orEmpty().readProducerStatusForVendor(producerId)
            }
        }
        return statusesByOrderId
    }

    private fun refreshUnreadOrderStatuses(
        orderIds: List<String>,
        producerId: String,
    ): Map<String, ReceivedOrderProducerStatus> = buildMap {
        orderIds.distinct().forEach { orderId ->
            val orderReference = firestore.document("$ordersPath/$orderId")
            val refreshedStatus = runCatching {
                Tasks.await(
                    firestore.runTransaction { transaction ->
                        val payload = transaction.get(orderReference).data ?: return@runTransaction null
                        val currentStatus = payload.readProducerStatusForVendor(producerId)
                        // A newer preparation or delivery on another device must survive automatic read marking.
                        if (currentStatus == ReceivedOrderProducerStatus.UNREAD) {
                            val readStatus = ReceivedOrderProducerStatus.READ
                            val fields = producerStatusUpdateFields(producerId, readStatus, Timestamp.now())
                            transaction.update(orderReference, fields)
                            readStatus
                        } else {
                            currentStatus
                        }
                    },
                )
            }.getOrNull()
            if (refreshedStatus != null) {
                put(orderId, refreshedStatus)
            }
        }
    }
}

internal fun producerStatusUpdateFields(
    producerId: String,
    status: ReceivedOrderProducerStatus,
    timestamp: Timestamp,
    existingOrder: Map<String, Any> = emptyMap(),
): Map<String, Any> = buildMap {
    put("producerStatusesByVendor.$producerId", status.wireValue)
    put("updatedAt", timestamp)
    if (status == ReceivedOrderProducerStatus.DELIVERED) {
        // Keep the legacy state and its original writer together so other vendors retain their fallback.
        put("producerStatusDeliveryUpdatedBy", producerId)
        if (
            existingOrder["producerStatusUpdatedBy"] == producerId &&
            existingOrder.scopedProducerStatus(producerId) == null
        ) {
            put("producerStatusLegacyGlobalActor", producerId)
        }
    } else {
        put("producerStatus", status.wireValue)
        put("producerStatusUpdatedBy", producerId)
    }
}

private fun orderHistoryWeekKey(payload: Map<String, Any>, documentId: String): String? {
    val payloadWeekKey = (payload["weekKey"] as? String)?.trim()
    if (!payloadWeekKey.isNullOrBlank() && payloadWeekKey.isValidIsoWeekKey()) {
        return payloadWeekKey
    }
    return documentId.split("_").lastOrNull(String::isValidIsoWeekKey)
}

private fun buildOrderSummaryGroups(lines: List<OrderSummaryLine>): List<OrderSummaryGroup> =
    lines.groupBy { line -> line.vendorId to line.companyName }
        .map { (groupKey, groupedLines) ->
            val sortedLines = groupedLines.sortedBy { it.productName.lowercase(Locale.getDefault()) }
            OrderSummaryGroup(
                vendorId = groupKey.first,
                companyName = groupKey.second,
                lines = sortedLines,
                subtotal = sortedLines.sumOf(OrderSummaryLine::subtotal),
            )
        }
        .sortedBy { it.companyName.lowercase(Locale.getDefault()) }

private fun orderSummaryLine(payload: Map<String, Any>): OrderSummaryLine {
    val vendorId = (payload["vendorId"] as? String)?.trim().orEmpty().ifBlank { "__vendor_unknown__" }
    val companyName = (payload["companyName"] as? String)?.trim().orEmpty().ifBlank { vendorId }
    val productName = (payload["productName"] as? String)?.trim().orEmpty().ifBlank { "Producto" }
    val quantity = (payload["quantity"] as? Number)?.toDouble() ?: 0.0
    val subtotal = (payload["subtotal"] as? Number)?.toDouble()
        ?: quantity * ((payload["priceAtOrder"] as? Number)?.toDouble() ?: 0.0)
    val unitName = (payload["unitName"] as? String)?.trim().orEmpty().ifBlank { "ud." }
    return OrderSummaryLine(
        id = "$vendorId|$productName",
        vendorId = vendorId,
        companyName = companyName,
        productName = productName,
        packagingLine = orderPackagingLine(payload),
        quantityLabel = orderQuantityLabel(
            quantity = quantity,
            pricingMode = (payload["pricingModeAtOrder"] as? String)?.trim(),
            unitName = unitName,
            unitAbbreviation = (payload["unitAbbreviation"] as? String)?.trim(),
        ),
        subtotal = subtotal,
        skipsEcoBasketPickup = payload.skipsEcoBasketPickupAtOrder(),
    )
}

internal fun Map<String, Any?>.skipsEcoBasketPickupAtOrder(): Boolean {
    val option = if (containsKey("ecoBasketOptionAtOrder")) this["ecoBasketOptionAtOrder"] else this["ecoBasketOption"]
    return option == "no_pickup"
}

private fun orderPackagingLine(payload: Map<String, Any>): String {
    val containerName = (payload["packContainerName"] as? String)?.trim()?.takeIf(String::isNotBlank)
    val containerQuantity = (payload["packContainerQty"] as? Number)?.toDouble()
    val containerLabel = listOfNotNull(
        containerQuantity
            ?.takeUnless { it.isOrderApproximatelyOne() }
            ?.toOrderUiDecimal(),
        containerName,
    ).joinToString(separator = " ")
    val unitName = (payload["unitName"] as? String)?.trim().orEmpty()
    val unitPlural = (payload["unitPlural"] as? String)?.trim().orEmpty().ifBlank { unitName }
    val unitQuantity = (payload["unitQty"] as? Number)?.toDouble() ?: 1.0
    val unit = (payload["unitAbbreviation"] as? String)?.trim()?.takeIf(String::isNotBlank)
        ?: if (unitQuantity.isOrderApproximatelyOne()) unitName else unitPlural
    return listOf(containerLabel, unitQuantity.toOrderUiDecimal(), unit)
        .filter(String::isNotBlank)
        .joinToString(separator = " ")
}

private fun orderQuantityLabel(
    quantity: Double,
    pricingMode: String?,
    unitName: String,
    unitAbbreviation: String?,
): String {
    if (pricingMode.equals("weight", ignoreCase = true)) {
        val unit = unitAbbreviation?.takeIf(String::isNotBlank) ?: unitName
        return "${quantity.toOrderUiDecimal()} $unit"
    }
    return if (quantity == 1.0) "1 ud." else "${quantity.toOrderUiDecimal()} uds."
}

private fun Double.toOrderUiDecimal(): String {
    if (this % 1.0 == 0.0) return toLong().toString()
    return String.format(Locale.US, "%.2f", this).trimEnd('0').trimEnd('.')
}

private fun Double.isOrderApproximatelyOne(): Boolean =
    kotlin.math.abs(this - 1.0) < 0.0001

internal fun buildReceivedOrdersSnapshot(
    lines: List<ReceivedOrderLineRecord>,
    statusesByOrderId: Map<String, ReceivedOrderProducerStatus>,
): ReceivedOrdersSnapshot {
    val byProductRows = lines.toReceivedOrdersProductRows()
    val linesToPrepare = lines.filterNot(ReceivedOrderLineRecord::skipsEcoBasketPickup)
    val preparationProductRows = if (linesToPrepare.size == lines.size) {
        byProductRows
    } else {
        linesToPrepare.toReceivedOrdersProductRows()
    }

    val byMemberGroups = lines.groupBy { line ->
        "${line.consumerId}|${line.consumerDisplayName}"
    }.mapNotNull { (key, grouped) ->
        val first = grouped.firstOrNull() ?: return@mapNotNull null
        val memberLines = grouped.map { line ->
            val bulkQuantityKg = line.bulkQuantityKg
            val bulkUnit = ProductMeasureOption.KILOGRAM.abbreviation.takeIf { bulkQuantityKg != null }
            ReceivedOrdersMemberLine(
                id = "${line.orderId}|${line.productId}",
                productName = line.productName,
                packagingLine = if (bulkQuantityKg != null) ProductContainerOption.BULK.singular else line.packagingLine,
                quantity = bulkQuantityKg ?: line.orderedQuantity,
                quantityUnitSingular = bulkUnit ?: line.quantityUnitSingular,
                quantityUnitPlural = bulkUnit ?: line.quantityUnitPlural,
                subtotal = line.subtotal,
                isBulkWeight = bulkQuantityKg != null,
                skipsEcoBasketPickup = line.skipsEcoBasketPickup,
            )
        }.sortedBy { it.productName.lowercase(Locale.ROOT) }
        ReceivedOrdersMemberGroup(
            id = key,
            orderId = first.orderId,
            consumerDisplayName = first.consumerDisplayName,
            producerStatus = statusesByOrderId[first.orderId] ?: ReceivedOrderProducerStatus.UNREAD,
            lines = memberLines,
            total = memberLines.sumOf(ReceivedOrdersMemberLine::subtotal),
        )
    }.sortedBy { it.consumerDisplayName.lowercase(Locale.ROOT) }

    return ReceivedOrdersSnapshot(
        byProductRows = byProductRows,
        byMemberGroups = byMemberGroups,
        generalTotal = lines.sumOf(ReceivedOrderLineRecord::subtotal),
        preparationProductRows = preparationProductRows,
    )
}

private fun List<ReceivedOrderLineRecord>.toReceivedOrdersProductRows(): List<ReceivedOrdersProductRow> =
    groupBy { line ->
        line.productId to receivedOrderSaleUnitKey(
            line.quantityUnitSingular,
            line.packagingLine,
            line.measureQuantityPerUnit,
            line.packageContainerQuantity,
            line.bulkQuantityKg != null,
        )
    }
        .values.map { grouped -> grouped.toReceivedOrdersProductRow(isBulkWeight = grouped.first().bulkQuantityKg != null) }
        .sortedWith(compareBy({ it.productName.lowercase(Locale.ROOT) }, { it.isBulkWeight }, { it.id }))

private fun List<ReceivedOrderLineRecord>.toReceivedOrdersProductRow(isBulkWeight: Boolean): ReceivedOrdersProductRow {
    val first = first()
    val bulkUnit = ProductMeasureOption.KILOGRAM.abbreviation.takeIf { isBulkWeight }
    return ReceivedOrdersProductRow(
        productId = first.productId,
        productName = first.productName,
        productImageUrl = first.productImageUrl,
        packagingLine = if (isBulkWeight) ProductContainerOption.BULK.singular else first.packagingLine,
        totalQuantity = if (isBulkWeight) sumOf { requireNotNull(it.bulkQuantityKg) } else sumOf { it.orderedQuantity },
        quantityUnitSingular = bulkUnit ?: first.quantityUnitSingular,
        quantityUnitPlural = bulkUnit ?: first.quantityUnitPlural,
        isBulkWeight = isBulkWeight,
        packageMeasure = first.measureQuantityPerUnit,
        packageContainerQuantity = first.packageContainerQuantity,
    )
}

internal fun Map<String, Any>.readProducerStatusForVendor(producerId: String): ReceivedOrderProducerStatus {
    return ReceivedOrderProducerStatus.fromWireValue(scopedProducerStatus(producerId) ?: readUnscopedProducerStatus())
}

internal fun Map<String, Any>.readUnscopedProducerStatus(): String? {
    val lastWriter = this["producerStatusUpdatedBy"] as? String
    // A legacy field written by a scoped producer is a mirror of that producer, not an order-wide status.
    val isScopedMirror = lastWriter != null && scopedProducerStatus(lastWriter) != null &&
        this["producerStatusLegacyGlobalActor"] != lastWriter
    return if (isScopedMirror) {
        null
    } else {
        this["producerStatus"] as? String
    }
}

private fun Map<String, Any>.scopedProducerStatus(producerId: String): String? =
    (this["producerStatusesByVendor"] as? Map<*, *>)?.get(producerId) as? String

internal fun receivedOrderLineRecord(
    payload: Map<String, Any?>,
    fallbackDocumentId: String,
): ReceivedOrderLineRecord? {
    val orderId = (payload["orderId"] as? String)?.trim().orEmpty().ifBlank { fallbackDocumentId }
    val consumerId = (payload["userId"] as? String)?.trim().orEmpty().ifBlank { "__consumer_unknown__" }
    val consumerDisplayName = (payload["consumerDisplayName"] as? String)?.trim().orEmpty()
        .ifBlank { consumerId }
    val productId = (payload["productId"] as? String)?.trim().orEmpty().ifBlank { fallbackDocumentId }
    val productName = (payload["productName"] as? String)?.trim().orEmpty().ifBlank { "Producto" }
    val companyName = (payload["companyName"] as? String)?.trim().orEmpty().ifBlank { "Productor" }
    val quantity = payload["quantity"].receivedOrderNumber()?.takeIf { it > 0.0 } ?: return null
    val priceAtOrder = payload["priceAtOrder"].receivedOrderNumber()
    if (payload.containsKey("priceAtOrder") && (priceAtOrder == null || priceAtOrder < 0.0)) return null
    val explicitSubtotal = payload["subtotal"].receivedOrderNumber()
    if (payload.containsKey("subtotal") && explicitSubtotal == null) return null
    val subtotal = explicitSubtotal ?: quantity * (priceAtOrder ?: 0.0)
    if (!subtotal.isFinite() || subtotal < 0.0) return null
    val containerName = payload.text("packContainerName")
    val quantityUnitSingular = containerName ?: payload.text("unitName") ?: "ud."
    val defaultPlural = if (containerName == null) {
        payload.text("unitPlural")
    } else {
        ProductContainerOption.matching(containerName)?.plural
    }
    val quantityUnitPlural = payload.text("packContainerPlural") ?: defaultPlural ?: quantityUnitSingular
    val measureQuantityPerUnit = receivedOrdersMeasureQuantityPerUnitFromPayload(payload)
    val packageContainerQuantity = payload["packContainerQty"].receivedOrderNumber()?.takeIf { it > 0.0 } ?: 1.0
    val pricingMode = (payload["pricingModeAtOrder"] as? String)?.trim()
    val isWeightPricing = pricingMode.equals("weight", ignoreCase = true)

    return ReceivedOrderLineRecord(
        id = "${orderId}_${productId}_$consumerId",
        orderId = orderId,
        consumerId = consumerId,
        consumerDisplayName = consumerDisplayName,
        productId = productId,
        productName = productName,
        productImageUrl = (payload["productImageUrl"] as? String)?.trim().orEmpty().ifBlank { null },
        companyName = companyName,
        packagingLine = receivedOrdersPackagingLineFromPayload(
            payload, measureQuantityPerUnit, packageContainerQuantity, quantityUnitPlural,
        ),
        quantity = quantity,
        quantityUnitSingular = quantityUnitSingular,
        quantityUnitPlural = quantityUnitPlural,
        measureQuantityPerUnit = measureQuantityPerUnit,
        packageContainerQuantity = packageContainerQuantity,
        isWeightPricing = isWeightPricing,
        subtotal = subtotal,
        bulkWeightUnit = if (isWeightPricing) payload.receivedOrderBulkWeightUnit() else null,
        skipsEcoBasketPickup = payload.skipsEcoBasketPickupAtOrder(),
    )
}

private fun Map<String, Any?>.receivedOrderBulkWeightUnit(): ReceivedOrderBulkWeightUnit? {
    val containerName = this["packContainerName"] as? String ?: return null
    if (ProductContainerOption.matching(containerName) != ProductContainerOption.BULK) return null

    val abbreviation = text("unitAbbreviation") ?: text("packContainerAbbreviation")
    return listOf(abbreviation, text("unitName"), text("unitPlural")).firstNotNullOfOrNull { label ->
        val unit = label?.lowercase(Locale.ROOT)?.takeWhile { !it.isWhitespace() }?.trim('.')
        when (unit) {
            "kg", "kilo", "kilos", "kilogramo", "kilogramos", "kilogram", "kilograms" ->
                ReceivedOrderBulkWeightUnit.KILOGRAMS
            "g", "gr", "gramo", "gramos", "gram", "grams" -> ReceivedOrderBulkWeightUnit.GRAMS
            else -> null
        }
    }
}

private fun receivedOrdersPackagingLineFromPayload(
    payload: Map<String, Any?>,
    quantity: Double,
    packageContainerQuantity: Double,
    containerPlural: String,
): String {
    val containerName = payload.text("packContainerName")
    val hasStoredMeasure = payload["unitQty"].receivedOrderNumber()?.let { it > 0.0 } == true
    val containerLabel = if (containerName != null && packageContainerQuantity > 1.0 && hasStoredMeasure) {
        "${packageContainerQuantity.toReceivedUiDecimal()} $containerPlural"
    } else {
        containerName ?: payload.text("unitName").orEmpty()
    }
    val unitName = payload.text("unitName").orEmpty()
    val unitPlural = payload.text("unitPlural") ?: unitName
    val unitLabel = receivedOrdersMeasureLabel(
        quantity = quantity,
        singular = unitName,
        plural = unitPlural,
        abbreviation = (payload["unitAbbreviation"] as? String)?.takeIf(String::isNotBlank)
            ?: (payload["packContainerAbbreviation"] as? String)?.takeIf(String::isNotBlank),
        prefersAbbreviation = false,
    )

    return listOf(containerLabel, unitLabel)
        .filter(String::isNotBlank)
        .joinToString(separator = " ")
}

private fun receivedOrdersMeasureQuantityPerUnitFromPayload(payload: Map<String, Any?>): Double =
    (payload["unitQty"].receivedOrderNumber() ?: payload["packContainerQty"].receivedOrderNumber())
        ?.takeIf { it > 0.0 } ?: 1.0

private fun Any?.receivedOrderNumber(): Double? = when (this) {
    is Number -> toDouble()
    is String -> trim().replace(',', '.').toDoubleOrNull()
    else -> null
}?.takeIf(Double::isFinite)

private fun Map<String, Any?>.text(field: String): String? =
    (this[field] as? String)?.trim()?.takeIf(String::isNotEmpty)

private fun receivedOrdersMeasureLabel(
    quantity: Double,
    singular: String,
    plural: String,
    abbreviation: String?,
    prefersAbbreviation: Boolean,
): String {
    val numberAwareUnit = if (receivedOrdersIsApproximatelyOne(quantity)) singular else plural
    val unit = if (prefersAbbreviation && !abbreviation.isNullOrBlank()) {
        abbreviation
    } else {
        numberAwareUnit
    }
    return listOf(quantity.toReceivedUiDecimal(), unit)
        .filter(String::isNotBlank)
        .joinToString(separator = " ")
}

private fun Double.toReceivedUiDecimal(): String {
    if (this % 1.0 == 0.0) {
        return toLong().toString()
    }
    return String.format(Locale.US, "%.2f", this)
        .trimEnd('0')
        .trimEnd('.')
}

private fun receivedOrdersIsApproximatelyOne(value: Double): Boolean =
    kotlin.math.abs(value - 1.0) < 0.0001
