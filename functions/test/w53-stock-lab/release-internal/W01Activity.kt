package com.reguerta.user

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.core.view.WindowCompat
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.reguerta.user.domain.access.Member
import com.reguerta.user.domain.products.Product
import com.reguerta.user.domain.products.ProductStockMode
import com.reguerta.user.presentation.home.HomeRoute
import com.reguerta.user.presentation.root.SessionMode
import com.reguerta.user.ui.theme.AppAppearance
import com.reguerta.user.ui.theme.ReguertaTheme
import com.google.firebase.firestore.FirebaseFirestore
import com.reguerta.user.data.access.AuthenticatedFirebaseFunctionsClient
import com.reguerta.user.data.access.FirebaseAuthorizedMemberResolver
import com.reguerta.user.data.access.FirestoreMemberRepository
import com.reguerta.user.data.products.FirestoreProductRepository
import com.reguerta.user.domain.access.AccessResolutionResult
import com.reguerta.user.domain.access.MemberRole
import com.reguerta.user.domain.access.ResolveAuthorizedSessionUseCase
import com.reguerta.user.presentation.auth.LoginRoute
import com.reguerta.user.presentation.orders.currentIsoWeekProducerParity
import com.reguerta.user.presentation.orders.matchesCurrentProducerWeek
import com.reguerta.user.presentation.orders.RejectedCart
import com.reguerta.user.presentation.products.isVisibleForOrdering
import com.reguerta.user.presentation.root.SessionUiState
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.reguerta.user.data.access.FirebaseAuthSessionProvider
import com.reguerta.user.data.firestore.ReguertaFirestoreEnvironment
import com.reguerta.user.data.firestore.ReguertaRuntimeEnvironment
import com.reguerta.user.domain.access.AuthSessionRefreshResult
import com.reguerta.user.domain.access.AuthSignInResult
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import com.reguerta.user.presentation.root.MyOrderFreshnessUiState
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.util.UUID
import javax.net.ssl.HttpsURLConnection

// Only the USB shell can provision this internal APK. Never return credentials.
class TrialInput : ContentProvider() {
    override fun onCreate() = true
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        check(Binder.getCallingUid() == 2000 && mode == "w" && uri.path == "/login")
        val dir = requireNotNull(context).noBackupFilesDir
        val file = File(dir, "login")
        check(!File(dir, "order").exists() && file.createNewFile())
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_WRITE_ONLY)
    }
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}

class MainActivity : ComponentActivity() {
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val provider by lazy { FirebaseAuthSessionProvider(auth) }
    private val record by lazy { File(noBackupFilesDir, "order") }
    private var message by mutableStateOf("Preparando sesión…")
    private var ready by mutableStateOf<JSONObject?>(null)
    private var status by mutableStateOf("")

    private var credentials by mutableStateOf<JSONObject?>(null)
    private var rejected by mutableStateOf(false)
    private var confirmedBasket by mutableStateOf<String?>(null)
    private lateinit var member: Member
    private var members = emptyList<Member>()
    private var catalog = emptyList<Product>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        check(!BuildConfig.DEBUG && packageName == "com.reguerta.user.w01rc")
        check(ReguertaRuntimeEnvironment.baseFirestoreEnvironment == ReguertaFirestoreEnvironment.DEVELOP)
        check(FirebaseApp.getInstance().options.projectId == "reguerta-9f27f")
        enableEdgeToEdge(
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
        )
        setContent {
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightNavigationBars = !dark
                controller.isAppearanceLightStatusBars = !dark
            }
            ReguertaTheme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize()) {
                    val insets = if (ready != null && !locked) Modifier else Modifier.navigationBarsPadding()
                    Column(insets.statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (ready != null && !locked) {
                            Text(
                                "W01 · DEVELOP · Cambiar tema",
                                modifier = Modifier.clickable { dark = !dark }.padding(vertical = 5.dp),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        } else {
                            Text("W01 · DEVELOP", style = MaterialTheme.typography.labelSmall)
                        }
                        confirmedBasket?.let {
                            Confirmation(it)
                            return@Column
                        }
                        if (rejected) {
                            Text(status)
                            RejectedCart("Manzana de ensayo")
                            return@Column
                        }
                        credentials?.let { login ->
                            val account = login.getString("email")
                            var email by remember { mutableStateOf(account) }
                            LoginRoute(
                                state = SessionUiState(emailInput = email),
                                onSignIn = { password ->
                                    if (credentials != null && account == email) {
                                        credentials = null
                                        runTrial { signIn(login, password) }
                                        true
                                    } else false
                                },
                                onBack = {}, onOpenRecover = {}, onEmailChanged = { email = it }, onPasswordEdited = {},
                            )
                        }
                        if (message.isNotBlank()) Text(message)
                        if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.labelSmall)
                        if (!locked) ready?.let { Home(it) }
                    }
                }
            }
        }
        runTrial { start() }
    }

    @Composable
    private fun Confirmation(basket: String) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val colors = MaterialTheme.colorScheme
            Text("Compra confirmada", style = MaterialTheme.typography.headlineSmall, color = colors.onSurface)
            Surface(color = colors.primary, contentColor = colors.onPrimary, shape = MaterialTheme.shapes.large) {
                Text("17,00 €", Modifier.padding(20.dp), style = MaterialTheme.typography.headlineLarge)
            }
            Text("1 manzana · 2 peras", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            Text(basket, style = MaterialTheme.typography.titleMedium, color = colors.onSurface, textAlign = TextAlign.Center)
            HorizontalDivider()
            Text(status, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface, textAlign = TextAlign.Center)
        }
    }

    private var locked by mutableStateOf(false)
    private var dark by mutableStateOf(false)
    private lateinit var authorized: SessionMode.Authorized
    private val expected = linkedMapOf("newfarmapple" to 1, "w01pear" to 2, "w01basket" to 1)

    @Composable
    private fun Home(order: JSONObject) {
        val apple = remember {
            Product("newfarmapple", "farm", "00 · Ensayo", "Manzana de ensayo", "", null, 2.5,
                unitName = "unidad", unitAbbreviation = "ud", unitPlural = "unidades", unitQty = 1.0,
                packContainerName = null, packContainerAbbreviation = null, packContainerPlural = null,
                packContainerQty = null, isAvailable = true, stockMode = ProductStockMode.FINITE, stockQty = 1.0,
                isEcoBasket = false, isCommonPurchase = false, commonPurchaseType = null, archived = false,
                createdAtMillis = 0, updatedAtMillis = 0)
        }
        val pear = apple.copy(id = "w01pear", name = "Pera de ensayo", price = 1.25, stockQty = 2.0)
        val grape = apple.copy(id = "w01visual", name = "Uva de ensayo", price = 1.0)
        val basket = apple.copy(id = "w01basket", name = "Ecocesta de ensayo", price = 12.0, isEcoBasket = true)
        val state = remember { SessionUiState() }
        var generation by remember { mutableLongStateOf(0L) }
        // The signed-in catalog is a fixed snapshot for this isolated round.
        fun isCurrent() = auth.currentUser?.uid == authorized.principal.uid && catalog.isNotEmpty()
        HomeRoute(
            modifier = Modifier.fillMaxSize(),
            mode = authorized,
            appAppearance = if (dark) AppAppearance.DARK else AppAppearance.LIGHT,
            myOrderFreshnessState = MyOrderFreshnessUiState.Ready,
            myOrderFreshnessGeneration = generation,
            myOrderFreshnessReceiptIsCurrent = isCurrent(),
            draft = state.memberDraft,
            latestNews = state.latestNews,
            newsFeed = state.newsFeed,
            newsDraft = state.newsDraft,
            newsEditorRevision = state.newsEditorRevision,
            newsDraftRevision = state.newsDraftRevision,
            pendingNewsDeletionId = state.pendingNewsDeletionId,
            newsDeletionRequestRevision = state.newsDeletionRequestRevision,
            notificationFeedItems = state.notificationFeedItems,
            notificationShiftDetail = state.notificationShiftDetail,
            loadingNotificationDetailEventId = state.loadingNotificationDetailEventId,
            hasUnreadNotifications = state.hasUnreadNotifications,
            notificationDraft = state.notificationDraft,
            notificationEditorRevision = state.notificationEditorRevision,
            notificationDraftRevision = state.notificationDraftRevision,
            productsFeed = state.productsFeed,
            myOrderProductsFeed = listOf(apple, pear, basket, grape) + catalog,
            myOrderSeasonalCommitmentsFeed = state.myOrderSeasonalCommitmentsFeed,
            productDraft = state.productDraft,
            sharedProfiles = state.sharedProfiles,
            sharedProfileDraft = state.sharedProfileDraft,
            shiftsFeed = state.shiftsFeed,
            deliveryCalendarOverrides = state.deliveryCalendarOverrides,
            defaultDeliveryDayOfWeek = state.defaultDeliveryDayOfWeek,
            shiftSwapRequests = state.shiftSwapRequests,
            dismissedShiftSwapRequestIds = state.dismissedShiftSwapRequestIds,
            acknowledgedShiftSwapCreates = state.acknowledgedShiftSwapCreates,
            shiftSwapDraft = state.shiftSwapDraft,
            bylawsQueryInput = state.bylawsQueryInput,
            bylawsAssistantCapability = state.bylawsAssistantCapability,
            bylawsAnswerResult = state.bylawsAnswerResult,
            nextDeliveryShift = state.nextDeliveryShift,
            nextMarketShift = state.nextMarketShift,
            editingProductId = state.editingProductId,
            editingNewsId = state.editingNewsId,
            isLoadingNews = state.isLoadingNews,
            isSavingNews = state.isSavingNews,
            isUploadingNewsImage = state.isUploadingNewsImage,
            isLoadingNotifications = state.isLoadingNotifications,
            isSendingNotification = state.isSendingNotification,
            showPushNotificationPermissionDialog = state.showPushNotificationPermissionDialog,
            pendingShiftNotificationPush = null,
            isLoadingProducts = state.isLoadingProducts,
            isLoadingMyOrderProducts = state.isLoadingMyOrderProducts,
            isSavingProduct = state.isSavingProduct,
            isUploadingProductImage = state.isUploadingProductImage,
            isUpdatingProducerCatalogVisibility = state.isUpdatingProducerCatalogVisibility,
            isLoadingSharedProfiles = state.isLoadingSharedProfiles,
            isSavingSharedProfile = state.isSavingSharedProfile,
            isUploadingSharedProfileImage = state.isUploadingSharedProfileImage,
            isDeletingSharedProfile = state.isDeletingSharedProfile,
            isLoadingShifts = state.isLoadingShifts,
            isLoadingDeliveryCalendar = state.isLoadingDeliveryCalendar,
            isSavingDeliveryCalendar = state.isSavingDeliveryCalendar,
            isSubmittingShiftPlanningRequest = state.isSubmittingShiftPlanningRequest,
            shiftPlanningObservation = state.shiftPlanningObservation,
            shiftPlanningCandidate = state.shiftPlanningCandidate,
            isLoadingShiftPlanningCandidate = state.isLoadingShiftPlanningCandidate,
            isRefreshingShiftsAfterActivation = state.isRefreshingShiftsAfterActivation,
            isSavingShiftSwapRequest = state.isSavingShiftSwapRequest,
            isUpdatingShiftSwapRequest = state.isUpdatingShiftSwapRequest,
            isAskingBylaws = state.isAskingBylaws,
            nowOverrideMillis = 1799496000000L,
            onAppAppearanceChanged = {},
            onDraftChanged = {},
            onNewsDraftChanged = {},
            onNotificationDraftChanged = {},
            onProductDraftChanged = {},
            onSharedProfileDraftChanged = {},
            onShiftSwapDraftChanged = {},
            onBylawsQueryChanged = {},
            onToggleAdmin = {},
            onToggleActive = {},
            onCreateMember = {},
            onSaveMemberDraft = { _, _ -> },
            onStartCreatingNews = {},
            onStartCreatingNotification = {},
            onPrepareNotificationsRoute = {},
            onConsumeShiftNotificationPush = {},
            onOpenNotificationDetail = {},
            onPrepareBylawsRoute = {},
            onCancelBylawsConsultation = {},
            onMarkVisibleNotificationsReadOnExit = {},
            onDismissPushNotificationPermissionDialog = {},
            onOpenPushNotificationSettings = {},
            onStartCreatingProduct = {},
            onStartEditingNews = {},
            onStartEditingProduct = {},
            onUploadProductImageFromUri = {},
            onClearProductImage = {},
            onUploadNewsImageFromUri = {},
            onClearNewsImage = {},
            onUploadSharedProfileImageFromUri = {},
            onClearSharedProfileImage = {},
            onSaveNews = {},
            onSaveProduct = {},
            onSetProducerCatalogVisibility = { _, _ -> },
            onSendNotification = {},
            onRequestDeleteNews = {},
            onClearNewsDeletionRequest = {},
            onDeleteNews = { _, _, _ -> },
            onArchiveProduct = { _, _ -> },
            onRefreshNews = {},
            onRefreshProducts = {},
            onRefreshMyOrderProducts = {},
            onRefreshSharedProfiles = {},
            onRefreshMembers = {},
            onRefreshShifts = {},
            onRefreshDeliveryCalendar = {},
            onClearNewsEditor = {},
            onClearNotificationEditor = {},
            onClearNewsEditorIfCurrent = { false },
            onClearNotificationEditorIfCurrent = { false },
            onClearProductEditor = {},
            onStartCreatingShiftSwap = {},
            onClearShiftSwapDraft = {},
            onSaveShiftSwapRequest = {},
            onAcceptShiftSwapRequest = { _, _ -> },
            onRejectShiftSwapRequest = { _, _ -> },
            onCancelShiftSwapRequest = {},
            onConfirmShiftSwapRequest = { _, _ -> },
            onAskBylawsQuestion = {},
            onPrepareBylawsModel = {},
            onClearBylawsResult = {},
            onDismissShiftSwapActivity = {},
            onSaveSharedProfile = {},
            onDeleteSharedProfile = {},
            onSaveDeliveryCalendarOverride = { _, _, _, _ -> },
            onSubmitShiftPlanningRequest = { _, _, _ -> },
            onStageShiftPlanningPreview = {},
            onRetryMyOrderFreshness = { if (isCurrent()) ++generation else null },
            onValidateMyOrderFreshnessReceipt = { it == generation && isCurrent() },
            onOpenProducts = {},
            onOpenShifts = {},
            onImpersonateMember = {},
            onClearImpersonation = {},
            onSetNowOverrideMillis = {},
            onShiftNowByDays = {},
            isDevelopImpersonationEnabled = false,
            onSignOut = {},
            installedVersion = "W01",
            trialSubmit = { week, cart ->
                if ("w01visual" in cart.selectedQuantities) {
                    message = "Retira la uva de ensayo antes de finalizar."
                } else if (week != "2027-W01" || cart.selectedQuantities != expected ||
                    cart.selectedEcoBasketOptions != mapOf(basket.id to order.getString("eco"))) {
                    val option = if (order.getString("eco") == "no_pickup") "No recoger" else "Recoger"
                    message = "Añade una manzana, dos peras y una ecocesta con «$option»"
                } else if (!locked) {
                    locked = true
                    runTrial {
                        check(member.authUid == auth.currentUser?.uid)
                        val rows = JSONArray()
                        expected.keys.forEach { id ->
                            rows.put(JSONObject().put("product", id).put("units", cart.selectedQuantities.getValue(id)))
                        }
                        submit(order.put("dark", dark).put("cycle", week).put("cart", rows))
                    }
                }
            },
        )
    }

    private fun runTrial(block: suspend () -> Unit) {
        lifecycleScope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                message = "$message · Operación detenida"
                status = failure.javaClass.simpleName
            }
        }
    }

    private suspend fun start() {
        if (record.exists()) {
            val order = withContext(Dispatchers.IO) { JSONObject(record.readText()) }
            dark = order.optBoolean("dark", order.getString("eco") == "no_pickup")
            message = "Recuperando tu compra…"
            val result = provider.refreshCurrentSession()
            check(result is AuthSessionRefreshResult.Active && result.principal.uid == order.getString("uid"))
            check(order.getString("cycle") == "2027-W01" && order.getString("eco") in setOf("pickup", "no_pickup"))
            val rows = order.getJSONArray("cart")
            check(rows.length() == expected.size && auth.currentUser?.isEmailVerified == true)
            expected.entries.forEachIndexed { index, (id, count) ->
                check(rows.getJSONObject(index).getString("product") == id && rows.getJSONObject(index).getInt("units") == count)
            }
            locked = true
            request(order, true)
            return
        }
        val login = withContext(Dispatchers.IO) {
            val file = File(noBackupFilesDir, "login")
            val body = file.readText()
            check(file.delete())
            JSONObject(body)
        }
        dark = login.optBoolean("dark", login.optString("eco") == "no_pickup")
        val uid = login.getString("uid")
        val trial = login.getString("trial")
        check(uid.matches(Regex("[A-Za-z0-9_-]{1,100}")) && trial.matches(Regex("trial-[a-f0-9]{32}")))
        credentials = login
    }

    private suspend fun signIn(login: JSONObject, password: String) {
        val uid = login.getString("uid")
        val trial = login.getString("trial")
        message = "Verificando sesión…"
        val result = provider.signIn(login.getString("email"), password)
        if (result !is AuthSignInResult.Success || result.principal.uid != uid) {
            provider.signOut()
            credentials = login
            return
        }
        check(auth.currentUser?.isEmailVerified == true)
        message = "Autorizando socio…"
        val db = FirebaseFirestore.getInstance()
        val repo = FirestoreMemberRepository(db, ReguertaFirestoreEnvironment.DEVELOP)
        val client = AuthenticatedFirebaseFunctionsClient.create(auth, FirebaseApp.getInstance())
        val resolver = FirebaseAuthorizedMemberResolver(client) { "develop" }
        val access = ResolveAuthorizedSessionUseCase(repo, resolver)(result.principal)
        check(access is AccessResolutionResult.Authorized && access.environment == "develop")
        member = access.member
        check(member.id == login.getString("member") && MemberRole.MEMBER in member.roles)
        message = "Leyendo catálogo…"
        members = repo.getMembersVisibleTo(member)
        val byId = members.associateBy { it.id }
        val parity = currentIsoWeekProducerParity(1799496000000L)
        val products = FirestoreProductRepository(db, ReguertaFirestoreEnvironment.DEVELOP).getAllProducts()
        check(products.none { it.id in expected || it.id == "w01visual" })
        catalog = products.filter {
            it.isVisibleInOrdering && byId[it.vendorId].isVisibleForOrdering() && it.matchesCurrentProducerWeek(byId, parity)
        }
        check(catalog.isNotEmpty() && members.isNotEmpty() && auth.currentUser?.uid == uid)
        val choice = login.optString("eco", "pickup")
        check(choice in setOf("pickup", "no_pickup"))
        authorized = SessionMode.Authorized(result.principal, member, member, members)
        ready = JSONObject().put("dark", dark).put("eco", choice).put("trial", trial).put("uid", uid).put("cartId", UUID.randomUUID().toString())
        message = ""
    }

    private suspend fun submit(order: JSONObject) {
        withContext(Dispatchers.IO) {
            val staging = File(noBackupFilesDir, "order.tmp")
            staging.outputStream().use { out ->
                out.write(order.toString().toByteArray())
                out.fd.sync()
            }
            check(!record.exists() && staging.renameTo(record))
        }
        message = "Enviando compra…"
        request(order, false)
    }

    private suspend fun request(order: JSONObject, lookup: Boolean) {
        val route = if (lookup) "lookupW01Develop" else "checkoutW01Develop"
        val payload = JSONObject().put("trial", order.getString("trial")).put("cartId", order.getString("cartId"))
        if (!lookup) payload.put("cart", order.getJSONArray("cart")).put("eco", order.getString("eco"))
        while (true) {
            val current = checkNotNull(auth.currentUser)
            check(current.uid == order.getString("uid") && current.isEmailVerified)
            val token = checkNotNull(current.getIdToken(true).await().token)
            check(auth.currentUser?.uid == current.uid)
            val (code, response) = withContext(Dispatchers.IO) {
                val url = URL("https://europe-west1-reguerta-9f27f.cloudfunctions.net/" + route)
                val connection = url.openConnection() as HttpsURLConnection
                try {
                    connection.instanceFollowRedirects = false
                    connection.useCaches = false
                    connection.requestMethod = "POST"
                    connection.connectTimeout = 15000
                    connection.readTimeout = 25000
                    connection.setRequestProperty("Authorization", "Bearer " + token)
                    connection.setRequestProperty("Content-Type", "application/json")
                    connection.doOutput = true
                    connection.outputStream.use { it.write(payload.toString().toByteArray()) }
                    val statusCode = connection.responseCode
                    statusCode to if (statusCode == 200) connection.inputStream.bufferedReader().use { it.readText() } else ""
                } finally {
                    connection.disconnect()
                }
            }
            status = route + " · " + code + " · " + order.getString("cartId").takeLast(8)
            check(auth.currentUser?.uid == current.uid)
            if (code == 202) {
                message = "Compra pendiente de confirmación"
                if (!lookup) return
                delay(4000)
                continue
            }
            check(lookup && code == 200)
            val result = JSONObject(response)
            check(result.getString("trial") == order.getString("trial") &&
                result.getString("cartId") == order.getString("cartId") &&
                result.getString("buyer") == "buyerandroid" && result.getString("cycle") == "2027-W01")
            val waiver = order.getString("eco") == "no_pickup"
            check(result.getString("eco") == order.getString("eco"))
            check(result.getString("recipe") == if (waiver) "w01-waiver-v1" else "w01-pickup-v1")
            check(result.getString("totalCents") == if (result.getString("outcome") == "accepted") "1700" else "0")
            val basket = if (waiver) "Ecocesta sin recoger · 12,00 € incluidos" else "1 ecocesta"
            message = when (result.getString("outcome")) {
                "accepted" -> "Compra confirmada · 17,00 € · 1 manzana, 2 peras · $basket"
                "sold-out" -> {
                    rejected = true
                    ready = null
                    ""
                }
                else -> error("Sin confirmar")
            }
            provider.signOut()
            check(auth.currentUser == null)
            withContext(Dispatchers.IO) { check(record.delete()) }
            status += " · sesión cerrada"
            if (!rejected) confirmedBasket = basket
            return
        }
    }
}
