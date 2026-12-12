package com.example.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Play Console Product IDs registered under package `com.aistudio.focusforest.urlfep`.
 * Once matching in-app product IDs are published in Google Play Console -> Monetize -> In-app products,
 * [PlayBillingManager] fetches live localized pricing and launches Play Billing sheets cleanly.
 */
object PlayConsoleProducts {
    const val PRODUCT_PRO_YEARLY = "foxus_pro_yearly"
    const val PRODUCT_PRO_MONTHLY = "foxus_pro_monthly"
    const val PRODUCT_PRO_SANCTUARY = "foxus_pro_sanctuary"
    const val PRODUCT_PEACOCK_VIP = "foxus_peacock_vip"
    const val PRODUCT_ALL_TREES_BUNDLE = "foxus_all_trees_bundle"

    val SUBS_PRODUCT_IDS = listOf(
        PRODUCT_PRO_YEARLY,
        PRODUCT_PRO_MONTHLY
    )

    val INAPP_PRODUCT_IDS = listOf(
        PRODUCT_PRO_SANCTUARY,
        PRODUCT_PEACOCK_VIP,
        PRODUCT_ALL_TREES_BUNDLE
    )
}

data class VerifiedPlayPurchase(
    val productId: String,
    val purchaseToken: String,
    val orderId: String,
    val purchaseTimeMs: Long
)

data class PlayBillingState(
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val isRestoring: Boolean = false,
    val isPendingPurchase: Boolean = false,
    val availableProducts: List<ProductDetails> = emptyList(),
    val ownedProductIds: Set<String> = emptySet(),
    val latestVerifiedReceipt: VerifiedPlayPurchase? = null,
    val lastBillingError: String? = null,
    val statusLabel: String = "Play Console Ready",
    val detailMessage: String = "Configured with Google Play Billing Library"
)

/**
 * Production Google Play Billing v7 manager wired to Google Play Console.
 * Strictly grants purchases only on verified [Purchase.PurchaseState.PURCHASED] responses
 * with acknowledgement; never fabricates purchases or unlocks if Play Console products are unset.
 */
class PlayBillingManager(
    context: Context,
    private val scope: CoroutineScope,
    private val onVerifiedProductOwned: (productId: String) -> Unit = {}
) : PurchasesUpdatedListener {

    private val appContext = context.applicationContext
    private val _billingState = MutableStateFlow(PlayBillingState())
    val billingState: StateFlow<PlayBillingState> = _billingState.asStateFlow()

    @Volatile
    private var billingClient: BillingClient? = null
    private val processedTokens = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    init {
        // Defer Play Store IPC connection past cold-start first frame so app launches without lag
        scope.launch(Dispatchers.IO) {
            delay(1800L)
            connect()
        }
    }

    fun connect() {
        val current = billingClient
        if (current?.isReady == true) {
            refreshCatalogAndPurchases(current)
            return
        }
        _billingState.value = _billingState.value.copy(
            isConnecting = true,
            statusLabel = "Connecting to Play Store..."
        )
        try {
            val client = BillingClient.newBuilder(appContext)
                .setListener(this)
                .enablePendingPurchases(
                    PendingPurchasesParams.newBuilder()
                        .enableOneTimeProducts()
                        .enablePrepaidPlans()
                        .build()
                )
                .build()
            billingClient = client
            client.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        _billingState.value = _billingState.value.copy(
                            isConnected = true,
                            isConnecting = false,
                            statusLabel = "Connected to Google Play",
                            detailMessage = "Ready for Play Console In-App Products"
                        )
                        refreshCatalogAndPurchases(client)
                    } else {
                        _billingState.value = _billingState.value.copy(
                            isConnected = false,
                            isConnecting = false,
                            statusLabel = "Play Store unavailable (Code ${billingResult.responseCode})",
                            detailMessage = billingResult.debugMessage.ifBlank {
                                "Ensure Google Play Store is signed in and app is published to Internal Testing"
                            }
                        )
                    }
                }

                override fun onBillingServiceDisconnected() {
                    _billingState.value = _billingState.value.copy(
                        isConnected = false,
                        isConnecting = false,
                        statusLabel = "Play Billing disconnected"
                    )
                }
            })
        } catch (e: Exception) {
            _billingState.value = _billingState.value.copy(
                isConnected = false,
                isConnecting = false,
                statusLabel = "Play Billing standby",
                detailMessage = e.localizedMessage ?: "Play Services unavailable in current environment"
            )
        }
    }

    private fun refreshCatalogAndPurchases(client: BillingClient) {
        if (!client.isReady) return

        // 1. Query configured Play Console one-time products + subscriptions
        val inAppList = PlayConsoleProducts.INAPP_PRODUCT_IDS.map { productId ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(productId)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        val subsList = PlayConsoleProducts.SUBS_PRODUCT_IDS.map { productId ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(productId)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        }

        val collectedDetails = java.util.Collections.synchronizedList(mutableListOf<ProductDetails>())

        client.queryProductDetailsAsync(
            QueryProductDetailsParams.newBuilder().setProductList(inAppList).build()
        ) { result, detailsList ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                collectedDetails.addAll(detailsList)
            }
            client.queryProductDetailsAsync(
                QueryProductDetailsParams.newBuilder().setProductList(subsList).build()
            ) { subResult, subDetailsList ->
                if (subResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    collectedDetails.addAll(subDetailsList)
                }
                val finalList = collectedDetails.distinctBy { it.productId }
                val msg = if (finalList.isEmpty()) {
                    "App must be uploaded to Play Console Internal Testing with SKUs (foxus_pro_yearly, foxus_pro_monthly, foxus_pro_sanctuary) before Google Play sheet can open."
                } else {
                    "Connected • ${finalList.size} Play Store product(s) active"
                }
                _billingState.value = _billingState.value.copy(
                    availableProducts = finalList,
                    detailMessage = msg
                )
            }
        }

        // 2. Restore any verified owned Play Console purchases (INAPP & SUBS)
        listOf(BillingClient.ProductType.INAPP, BillingClient.ProductType.SUBS).forEach { type ->
            client.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder().setProductType(type).build()
            ) { result, purchasesList ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    handleVerifiedPurchases(client, purchasesList)
                }
            }
        }
    }

    fun clearBillingError() {
        _billingState.value = _billingState.value.copy(lastBillingError = null)
    }

    fun restorePurchases(onResult: (restored: Boolean, message: String) -> Unit = { _, _ -> }) {
        val client = billingClient
        if (client == null || !client.isReady) {
            connect()
            onResult(false, "Connecting to Google Play Store. Please tap Restore Purchases again in a moment.")
            return
        }
        _billingState.value = _billingState.value.copy(isRestoring = true, lastBillingError = null)
        var restoredAny = false
        var remaining = 2
        val lock = Any()

        listOf(BillingClient.ProductType.INAPP, BillingClient.ProductType.SUBS).forEach { type ->
            client.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder().setProductType(type).build()
            ) { result, purchasesList ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    if (purchasesList.any { it.purchaseState == Purchase.PurchaseState.PURCHASED }) {
                        restoredAny = true
                    }
                    handleVerifiedPurchases(client, purchasesList)
                }
                val done = synchronized(lock) {
                    remaining -= 1
                    remaining <= 0
                }
                if (done) {
                    _billingState.value = _billingState.value.copy(isRestoring = false)
                    val msg = if (restoredAny || _billingState.value.ownedProductIds.isNotEmpty()) {
                        "Verified purchases restored from Google Play."
                    } else {
                        "No active Google Play purchases found on this Google account."
                    }
                    onResult(restoredAny || _billingState.value.ownedProductIds.isNotEmpty(), msg)
                }
            }
        }
    }

    fun launchPurchaseForPlan(activity: Activity, isYearly: Boolean): Pair<Boolean, String> {
        val client = billingClient
        if (client == null || !client.isReady) {
            connect()
            return false to "Google Play Store is connecting. Try again or pay via Direct UPI below."
        }
        val preferredId = if (isYearly) PlayConsoleProducts.PRODUCT_PRO_YEARLY else PlayConsoleProducts.PRODUCT_PRO_MONTHLY
        val product = _billingState.value.availableProducts.firstOrNull { it.productId == preferredId }
            ?: _billingState.value.availableProducts.firstOrNull { it.productId == PlayConsoleProducts.PRODUCT_PRO_SANCTUARY }
            ?: _billingState.value.availableProducts.firstOrNull()
        if (product == null) {
            return false to "Play Console subscription SKUs (${PlayConsoleProducts.PRODUCT_PRO_YEARLY}, ${PlayConsoleProducts.PRODUCT_PRO_MONTHLY}) must be active on Play Console."
        }
        val launched = launchPurchaseFlow(activity, product)
        return if (launched) true to "Opening Google Play checkout..." else false to (_billingState.value.lastBillingError ?: "Unable to open Google Play Billing sheet.")
    }

    fun launchPurchaseFlow(activity: Activity, productDetails: ProductDetails): Boolean {
        val client = billingClient ?: return false
        if (!client.isReady) return false
        clearBillingError()
        val paramBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(productDetails)
        if (productDetails.productType == BillingClient.ProductType.SUBS) {
            val selectedOffer = productDetails.subscriptionOfferDetails
                ?.firstOrNull { offer -> !offer.offerToken.isNullOrBlank() }
            val offerToken = selectedOffer?.offerToken
            if (offerToken.isNullOrBlank()) {
                _billingState.value = _billingState.value.copy(
                    lastBillingError = "Subscription base plan / offer token missing in Play Console for ${productDetails.productId}."
                )
                return false
            }
            paramBuilder.setOfferToken(offerToken)
        }
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(paramBuilder.build()))
            .build()
        val result = client.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _billingState.value = _billingState.value.copy(
                lastBillingError = mapBillingResponseMessage(result)
            )
            return false
        }
        return true
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        val client = billingClient
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                if (purchases != null && client != null) {
                    _billingState.value = _billingState.value.copy(lastBillingError = null)
                    handleVerifiedPurchases(client, purchases)
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _billingState.value = _billingState.value.copy(
                    statusLabel = "Purchase cancelled",
                    lastBillingError = "Checkout cancelled. You were not charged."
                )
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                _billingState.value = _billingState.value.copy(
                    statusLabel = "Restoring existing purchase...",
                    lastBillingError = null
                )
                restorePurchases()
            }
            else -> {
                val errorText = mapBillingResponseMessage(billingResult)
                _billingState.value = _billingState.value.copy(
                    statusLabel = "Billing failed (${billingResult.responseCode})",
                    lastBillingError = errorText
                )
            }
        }
    }

    private fun mapBillingResponseMessage(billingResult: BillingResult): String {
        val rawDebug = billingResult.debugMessage.trim()
        return when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.USER_CANCELED ->
                "Purchase cancelled."
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
            BillingClient.BillingResponseCode.NETWORK_ERROR,
            BillingClient.BillingResponseCode.SERVICE_DISCONNECTED ->
                "Google Play network unavailable. Check your connection and retry."
            BillingClient.BillingResponseCode.BILLING_UNAVAILABLE ->
                "Google Play Billing unavailable on this device/Play Store account."
            BillingClient.BillingResponseCode.ITEM_UNAVAILABLE ->
                "Subscription product not found or inactive in Google Play Console for this country/track."
            BillingClient.BillingResponseCode.DEVELOPER_ERROR ->
                "Play Console billing configuration incomplete: verify package signing, Internal Testing track & License Tester email."
            BillingClient.BillingResponseCode.ERROR ->
                if (rawDebug.contains("declin", ignoreCase = true)) {
                    "Transaction declined by payment provider. Check bank/UPI/card limits or try another payment method."
                } else {
                    rawDebug.ifBlank { "Transaction declined or rejected by Google Play. Verify payment method or License Tester setup." }
                }
            else -> rawDebug.ifBlank { "Play Billing error (code ${billingResult.responseCode})." }
        }
    }

    private fun handleVerifiedPurchases(client: BillingClient, purchases: List<Purchase>) {
        val verifiedIds = _billingState.value.ownedProductIds.toMutableSet()
        var hasPending = false
        var latestReceipt = _billingState.value.latestVerifiedReceipt

        purchases.forEach { purchase ->
            when (purchase.purchaseState) {
                Purchase.PurchaseState.PURCHASED -> {
                    val token = purchase.purchaseToken
                    val isNewToken = token.isNotBlank() && processedTokens.add(token)
                    purchase.products.forEach { productId ->
                        verifiedIds.add(productId)
                        if (isNewToken) {
                            latestReceipt = VerifiedPlayPurchase(
                                productId = productId,
                                purchaseToken = token,
                                orderId = purchase.orderId.orEmpty(),
                                purchaseTimeMs = purchase.purchaseTime
                            )
                            onVerifiedProductOwned(productId)
                        }
                    }
                    if (!purchase.isAcknowledged && token.isNotBlank()) {
                        val ackParams = AcknowledgePurchaseParams.newBuilder()
                            .setPurchaseToken(token)
                            .build()
                        client.acknowledgePurchase(ackParams) { ackResult ->
                            if (ackResult.responseCode != BillingClient.BillingResponseCode.OK) {
                                processedTokens.remove(token)
                            }
                        }
                    }
                }
                Purchase.PurchaseState.PENDING -> {
                    hasPending = true
                }
                else -> {}
            }
        }
        _billingState.value = _billingState.value.copy(
            ownedProductIds = verifiedIds,
            isPendingPurchase = hasPending,
            latestVerifiedReceipt = latestReceipt,
            statusLabel = when {
                verifiedIds.isNotEmpty() -> "Google Play PRO Active"
                hasPending -> "Purchase Pending Confirmation"
                else -> _billingState.value.statusLabel
            }
        )
    }
}
