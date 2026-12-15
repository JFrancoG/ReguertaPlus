package com.reguerta.user.data.products

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Source
import com.reguerta.user.data.access.AuthenticatedFirebaseFunctionsClient
import com.reguerta.user.data.access.AuthenticatedFunctionException
import com.reguerta.user.data.access.functionErrorCode
import com.reguerta.user.data.access.requireFirebaseCredentialProjectAndUid
import com.reguerta.user.data.firestore.ReguertaFirestoreCollection
import com.reguerta.user.data.firestore.ReguertaFirestoreEnvironment
import com.reguerta.user.data.firestore.ReguertaFirestorePath
import com.reguerta.user.data.firestore.ReguertaRuntimeEnvironment
import com.reguerta.user.domain.orders.toIsoWeekStartDate
import com.reguerta.user.domain.products.EcoBasketPriceSchedule
import com.reguerta.user.domain.products.EcoBasketPricingAdminSession
import com.reguerta.user.domain.products.EcoBasketPricingErrorReason
import com.reguerta.user.domain.products.EcoBasketPricingException
import com.reguerta.user.domain.products.EcoBasketPricingRepository
import com.reguerta.user.domain.products.EcoBasketPricingWeek
import com.reguerta.user.domain.products.MaxEcoBasketPriceCents
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put

internal class FirebaseEcoBasketPricingRepository(
    private val firestore: FirebaseFirestore,
    private val functions: AuthenticatedFirebaseFunctionsClient,
    private val currentSdkUid: () -> String?,
) : EcoBasketPricingRepository {
    override suspend fun getSchedule(): EcoBasketPriceSchedule? =
        readEcoBasketPriceSchedule(firestore, ReguertaRuntimeEnvironment.currentFirestoreEnvironment())

    override suspend fun getEligibleWeeks(session: EcoBasketPricingAdminSession): List<EcoBasketPricingWeek> =
        requestWeeks("context", session)

    override suspend fun schedule(
        session: EcoBasketPricingAdminSession,
        weekKey: String,
        priceCents: Long,
    ): List<EcoBasketPricingWeek> = requestWeeks("schedule", session, weekKey, priceCents)

    private suspend fun requestWeeks(
        action: String,
        session: EcoBasketPricingAdminSession,
        weekKey: String? = null,
        priceCents: Long? = null,
    ): List<EcoBasketPricingWeek> {
        val response = try {
            functions.postAuthorized(
                functionName = "ecocestaPriceSchedule",
                body = buildJsonObject {
                    put("environment", session.environment)
                    put("action", action)
                    if (weekKey != null && priceCents != null) {
                        put("weekKey", weekKey)
                        put("priceCents", priceCents)
                    }
                },
                validateAuthorization = {
                    session.requireCurrent()
                    check(currentSdkUid() == session.uid)
                    check(ReguertaRuntimeEnvironment.currentFirestoreEnvironment().wireValue == session.environment)
                },
                validateCredential = { projectId, token -> requireFirebaseCredentialProjectAndUid(projectId, token, session.uid) },
            )
        } catch (error: AuthenticatedFunctionException) {
            val reason = when (error.functionErrorCode()) {
                "ecocesta_week_open" -> EcoBasketPricingErrorReason.WEEK_OPEN
                "ecocesta_legacy_price_conflict" -> EcoBasketPricingErrorReason.LEGACY_CONFLICT
                else -> throw error
            }
            throw EcoBasketPricingException(reason)
        }
        check(response["ok"]?.jsonPrimitive?.contentOrNull == "true")
        return checkNotNull(response["weeks"]).jsonArray.map { value ->
            val week = value.jsonObject
            val key = checkNotNull(week["weekKey"]?.jsonPrimitive?.contentOrNull)
            check(key.toIsoWeekStartDate() != null)
            val opensAt = checkNotNull(week["ordersOpenAtMillis"]).jsonPrimitive.long
            val effective = week["priceCents"]?.takeUnless { it == JsonNull }?.jsonPrimitive?.long
            val scheduled = week["scheduledPriceCents"]?.takeUnless { it == JsonNull }?.jsonPrimitive?.long
            check(opensAt > 0 && (effective == null || effective in 1..MaxEcoBasketPriceCents))
            check(scheduled == null || scheduled in 1..MaxEcoBasketPriceCents)
            EcoBasketPricingWeek(key, opensAt, effective, scheduled)
        }.sortedBy(EcoBasketPricingWeek::weekKey)
    }
}

internal suspend fun readEcoBasketPriceSchedule(
    firestore: FirebaseFirestore,
    environment: ReguertaFirestoreEnvironment,
): EcoBasketPriceSchedule? {
    val path = ReguertaFirestorePath(environment)
    val snapshot = firestore.document(path.documentPath(ReguertaFirestoreCollection.ECO_BASKET_PRICING, "schedule"))
        .get(Source.SERVER).await()
    return snapshot.ecoBasketPriceSchedule()
}

internal fun DocumentSnapshot.ecoBasketPriceSchedule(): EcoBasketPriceSchedule? {
    if (!exists()) return null
    val data = checkNotNull(data)
    check(data["schemaVersion"] == 1L)
    val baseline = data["baselinePriceCents"]?.let { it as Long }
    val changes = (data["changes"] as Map<*, *>).entries.associate { (key, cents) ->
        key as String to cents as Long
    }
    return EcoBasketPriceSchedule(baseline, changes)
}
