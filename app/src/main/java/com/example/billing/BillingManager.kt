package com.example.billing

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ProProductUi(
    val productId: String,
    val title: String,
    val description: String,
    val formattedPrice: String,
    val billingPeriodLabel: String,
    val isSubscription: Boolean,
    val productDetails: ProductDetails?,
    val offerToken: String?
)

data class BillingUiState(
    val isConnected: Boolean = false,
    val isLoading: Boolean = false,
    val isProActive: Boolean = false,
    val activePlanId: String? = null,
    val isAutoRenewing: Boolean = false,
    val products: List<ProProductUi> = defaultPlaceholderCatalog(),
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    companion object {
        const val PRODUCT_PRO_MONTHLY = "studymate_pro_monthly"
        const val PRODUCT_PRO_YEARLY = "studymate_pro_yearly"
        const val PRODUCT_PRO_LIFETIME = "studymate_pro_lifetime"

        fun defaultPlaceholderCatalog(): List<ProProductUi> = listOf(
            ProProductUi(
                productId = PRODUCT_PRO_MONTHLY,
                title = "StudyMate Pro Monthly",
                description = "Flexible monthly subscription billed via Google Play.",
                formattedPrice = "Check Play Store",
                billingPeriodLabel = "Monthly",
                isSubscription = true,
                productDetails = null,
                offerToken = null
            ),
            ProProductUi(
                productId = PRODUCT_PRO_YEARLY,
                title = "StudyMate Pro Yearly",
                description = "Full academic year coverage billed annually via Google Play.",
                formattedPrice = "Check Play Store",
                billingPeriodLabel = "Yearly",
                isSubscription = true,
                productDetails = null,
                offerToken = null
            ),
            ProProductUi(
                productId = PRODUCT_PRO_LIFETIME,
                title = "StudyMate Pro Lifetime",
                description = "One-time unlock of all StudyMate Pro tools.",
                formattedPrice = "Check Play Store",
                billingPeriodLabel = "One-time",
                isSubscription = false,
                productDetails = null,
                offerToken = null
            )
        )
    }
}

/**
 * Genuine Google Play Billing implementation for StudyMate Pro.
 * Never fakes purchases or unlocks Pro without a verified Google Play entitlement.
 */
class BillingManager(private val context: Context) : PurchasesUpdatedListener {

    private val _state = MutableStateFlow(BillingUiState())
    val state: StateFlow<BillingUiState> = _state.asStateFlow()

    private val billingClient: BillingClient = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .enablePrepaidPlans()
                .build()
        )
        .enableAutoServiceReconnection()
        .build()

    fun connectAndRefresh() {
        if (billingClient.isReady) {
            queryCatalogAndEntitlements()
            return
        }
        _state.update { it.copy(isLoading = true, errorMessage = null) }
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    _state.update { it.copy(isConnected = true, isLoading = false, errorMessage = null) }
                    queryCatalogAndEntitlements()
                } else {
                    _state.update {
                        it.copy(
                            isConnected = false,
                            isLoading = false,
                            errorMessage = "Google Play Billing unavailable (${result.debugMessage.ifBlank { "code ${result.responseCode}" }}). Offline features continue working normally."
                        )
                    }
                }
            }

            override fun onBillingServiceDisconnected() {
                _state.update { it.copy(isConnected = false) }
            }
        })
    }

    fun queryCatalogAndEntitlements() {
        if (!billingClient.isReady) {
            connectAndRefresh()
            return
        }
        _state.update { it.copy(isLoading = true, errorMessage = null) }
        querySubscriptionProducts()
        queryInAppProducts()
        restorePurchases(userInitiated = false)
    }

    private fun querySubscriptionProducts() {
        val subsList = listOf(
            BillingUiState.PRODUCT_PRO_MONTHLY,
            BillingUiState.PRODUCT_PRO_YEARLY
        ).map { id ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(id)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder().setProductList(subsList).build()
        billingClient.queryProductDetailsAsync(params) { result, queryResult ->
            val detailsList = queryResult.productDetailsList
            if (result.responseCode == BillingClient.BillingResponseCode.OK && detailsList.isNotEmpty()) {
                mergeProductDetails(detailsList, isSubs = true)
            }
            _state.update { it.copy(isLoading = false) }
        }
    }

    private fun queryInAppProducts() {
        val inAppList = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(BillingUiState.PRODUCT_PRO_LIFETIME)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        )
        val params = QueryProductDetailsParams.newBuilder().setProductList(inAppList).build()
        billingClient.queryProductDetailsAsync(params) { result, queryResult ->
            val detailsList = queryResult.productDetailsList
            if (result.responseCode == BillingClient.BillingResponseCode.OK && detailsList.isNotEmpty()) {
                mergeProductDetails(detailsList, isSubs = false)
            }
            _state.update { it.copy(isLoading = false) }
        }
    }

    private fun mergeProductDetails(detailsList: List<ProductDetails>, isSubs: Boolean) {
        _state.update { current ->
            val updated = current.products.map { item ->
                val match = detailsList.firstOrNull { it.productId == item.productId }
                if (match != null) {
                    if (isSubs) {
                        val offer = match.subscriptionOfferDetails?.firstOrNull()
                        val phase = offer?.pricingPhases?.pricingPhaseList?.firstOrNull()
                        item.copy(
                            title = match.name.ifBlank { item.title },
                            description = match.description.ifBlank { item.description },
                            formattedPrice = phase?.formattedPrice ?: item.formattedPrice,
                            productDetails = match,
                            offerToken = offer?.offerToken
                        )
                    } else {
                        item.copy(
                            title = match.name.ifBlank { item.title },
                            description = match.description.ifBlank { item.description },
                            formattedPrice = match.oneTimePurchaseOfferDetails?.formattedPrice ?: item.formattedPrice,
                            productDetails = match,
                            offerToken = null
                        )
                    }
                } else {
                    item
                }
            }
            current.copy(products = updated)
        }
    }

    fun launchPurchase(activity: Activity, product: ProProductUi) {
        if (!billingClient.isReady) {
            _state.update { it.copy(errorMessage = "Google Play Billing is not connected. Connect to Google Play to purchase StudyMate Pro.") }
            return
        }
        val details = product.productDetails
        if (details == null) {
            _state.update {
                it.copy(
                    errorMessage = "Product '${product.productId}' is not yet published in Google Play Console for this package. Configure it in Play Console to complete purchases."
                )
            }
            return
        }
        val productParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
        if (product.isSubscription && product.offerToken != null) {
            productParamsBuilder.setOfferToken(product.offerToken)
        }
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParamsBuilder.build()))
            .build()

        val result = billingClient.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _state.update {
                it.copy(errorMessage = "Could not start purchase flow: ${result.debugMessage.ifBlank { "Error ${result.responseCode}" }}")
            }
        }
    }

    fun restorePurchases(userInitiated: Boolean = true) {
        if (!billingClient.isReady) {
            if (userInitiated) {
                _state.update { it.copy(errorMessage = "Google Play Billing is unavailable offline. Reconnect to restore purchases.") }
            }
            return
        }
        var foundActive = false
        var activePlan: String? = null
        var autoRenew = false

        val subsParams = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        billingClient.queryPurchasesAsync(subsParams) { subsResult, subsPurchases ->
            if (subsResult.responseCode == BillingClient.BillingResponseCode.OK) {
                val validSub = subsPurchases.firstOrNull { it.purchaseState == Purchase.PurchaseState.PURCHASED }
                if (validSub != null) {
                    foundActive = true
                    activePlan = validSub.products.firstOrNull()
                    autoRenew = validSub.isAutoRenewing
                    acknowledgeIfNeeded(validSub)
                }
            }
            val inAppParams = QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
            billingClient.queryPurchasesAsync(inAppParams) { inAppResult, inAppPurchases ->
                if (inAppResult.responseCode == BillingClient.BillingResponseCode.OK && !foundActive) {
                    val validLifetime = inAppPurchases.firstOrNull {
                        it.purchaseState == Purchase.PurchaseState.PURCHASED &&
                            it.products.contains(BillingUiState.PRODUCT_PRO_LIFETIME)
                    }
                    if (validLifetime != null) {
                        foundActive = true
                        activePlan = BillingUiState.PRODUCT_PRO_LIFETIME
                        autoRenew = false
                        acknowledgeIfNeeded(validLifetime)
                    }
                }
                _state.update {
                    it.copy(
                        isProActive = foundActive,
                        activePlanId = activePlan,
                        isAutoRenewing = autoRenew,
                        statusMessage = when {
                            !userInitiated -> it.statusMessage
                            foundActive -> "StudyMate Pro entitlement verified and restored."
                            else -> "No active StudyMate Pro purchases found on this Google Play account."
                        },
                        errorMessage = null
                    )
                }
            }
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                purchases?.forEach { purchase ->
                    if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                        acknowledgeIfNeeded(purchase)
                        _state.update {
                            it.copy(
                                isProActive = true,
                                activePlanId = purchase.products.firstOrNull(),
                                isAutoRenewing = purchase.isAutoRenewing,
                                statusMessage = "Welcome to StudyMate Pro! Your entitlement is now active.",
                                errorMessage = null
                            )
                        }
                    } else if (purchase.purchaseState == Purchase.PurchaseState.PENDING) {
                        _state.update {
                            it.copy(
                                statusMessage = "Purchase is pending approval. Pro features unlock automatically once confirmed by Google Play.",
                                errorMessage = null
                            )
                        }
                    }
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _state.update { it.copy(statusMessage = "Purchase cancelled.", errorMessage = null) }
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                restorePurchases(userInitiated = true)
            }
            else -> {
                _state.update {
                    it.copy(errorMessage = "Billing error: ${result.debugMessage.ifBlank { "Code ${result.responseCode}" }}")
                }
            }
        }
    }

    private fun acknowledgeIfNeeded(purchase: Purchase) {
        if (!purchase.isAcknowledged) {
            val params = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            billingClient.acknowledgePurchase(params) { /* Acknowledged */ }
        }
    }

    fun openPlaySubscriptionManagement(context: Context) {
        val url = "https://play.google.com/store/account/subscriptions?package=${context.packageName}"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun clearMessages() {
        _state.update { it.copy(statusMessage = null, errorMessage = null) }
    }
}
