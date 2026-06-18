package com.powerstrokelive.app.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.*
import com.powerstrokelive.app.shared.preferences.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Repository for managing Google Play Billing subscriptions
 *
 * Handles:
 * - BillingClient initialization and connection
 * - Querying available products (monthly and yearly subscriptions)
 * - Launching purchase flows
 * - Acknowledging purchases
 * - Client-side purchase validation
 * - Syncing purchase state with PreferencesRepository
 */
class BillingRepository(
    private val context: Context,
    private val preferencesRepository: PreferencesRepository,
    private val coroutineScope: CoroutineScope
) {

    companion object {
        private const val TAG = "BillingRepository"

        // Product IDs for subscriptions
        const val PRODUCT_ID_MONTHLY = "powerstroke_pro_monthly"
        const val PRODUCT_ID_YEARLY = "powerstroke_pro_yearly"
    }

    // State flows for reactive UI
    private val _isPurchased = MutableStateFlow(false)
    val isPurchased: StateFlow<Boolean> = _isPurchased.asStateFlow()

    private val _products = MutableStateFlow<List<ProductDetails>>(emptyList())
    val products: StateFlow<List<ProductDetails>> = _products.asStateFlow()

    private val _connectionState = MutableStateFlow(BillingConnectionState.DISCONNECTED)
    val connectionState: StateFlow<BillingConnectionState> = _connectionState.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    // BillingClient instance
    private val billingClient: BillingClient = BillingClient.newBuilder(context)
        .setListener { billingResult, purchases ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
                coroutineScope.launch {
                    handlePurchases(purchases)
                }
            } else if (billingResult.responseCode == BillingClient.BillingResponseCode.USER_CANCELED) {
                Log.d(TAG, "User canceled purchase")
            } else {
                Log.e(TAG, "Purchase failed: ${billingResult.debugMessage}")
                _error.value = "Purchase failed: ${billingResult.debugMessage}"
            }
        }
        .enablePendingPurchases()
        .build()

    init {
        connectToBilling()
    }

    /**
     * Connect to Google Play Billing service
     */
    private fun connectToBilling() {
        if (billingClient.isReady) {
            Log.d(TAG, "BillingClient already connected")
            return
        }

        _connectionState.value = BillingConnectionState.CONNECTING

        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    Log.d(TAG, "BillingClient connected successfully")
                    _connectionState.value = BillingConnectionState.CONNECTED

                    // Query available products and existing purchases
                    coroutineScope.launch {
                        queryProducts()
                        queryPurchases()
                    }
                } else {
                    Log.e(TAG, "BillingClient connection failed: ${billingResult.debugMessage}")
                    _connectionState.value = BillingConnectionState.ERROR
                    _error.value = "Billing connection failed: ${billingResult.debugMessage}"
                }
            }

            override fun onBillingServiceDisconnected() {
                Log.d(TAG, "BillingClient disconnected")
                _connectionState.value = BillingConnectionState.DISCONNECTED

                // Retry connection after a delay
                coroutineScope.launch {
                    kotlinx.coroutines.delay(3000)
                    connectToBilling()
                }
            }
        })
    }

    /**
     * Query available subscription products
     */
    private suspend fun queryProducts() = withContext(Dispatchers.IO) {
        val productList = listOf(
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PRODUCT_ID_MONTHLY)
                .setProductType(BillingClient.ProductType.SUBS)
                .build(),
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PRODUCT_ID_YEARLY)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        )

        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        val result = billingClient.queryProductDetails(params)

        if (result.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
            val productDetails = result.productDetailsList ?: emptyList()
            Log.d(TAG, "Queried ${productDetails.size} products")
            _products.value = productDetails
        } else {
            Log.e(TAG, "Failed to query products: ${result.billingResult.debugMessage}")
            _error.value = "Failed to load products: ${result.billingResult.debugMessage}"
        }
    }

    /**
     * Query existing purchases and sync with preferences
     */
    suspend fun queryPurchases() = withContext(Dispatchers.IO) {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()

        val result = billingClient.queryPurchasesAsync(params)

        if (result.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
            val purchases = result.purchasesList
            Log.d(TAG, "Found ${purchases.size} existing purchases")
            handlePurchases(purchases)
        } else {
            Log.e(TAG, "Failed to query purchases: ${result.billingResult.debugMessage}")
        }
    }

    /**
     * Handle purchase verification and acknowledgement
     */
    private suspend fun handlePurchases(purchases: List<Purchase>) {
        var hasActivePurchase = false

        for (purchase in purchases) {
            if (purchase.products.contains(PRODUCT_ID_MONTHLY) ||
                purchase.products.contains(PRODUCT_ID_YEARLY)) {

                // Verify purchase state
                if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                    hasActivePurchase = true

                    // Acknowledge purchase if not already acknowledged
                    if (!purchase.isAcknowledged) {
                        acknowledgePurchase(purchase)
                    }
                }
            }
        }

        // Update state and sync with preferences
        _isPurchased.value = hasActivePurchase
        preferencesRepository.setProUser(hasActivePurchase)

        Log.d(TAG, "Pro user status: $hasActivePurchase")
    }

    /**
     * Acknowledge a purchase
     */
    private suspend fun acknowledgePurchase(purchase: Purchase) = withContext(Dispatchers.IO) {
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()

        val result = billingClient.acknowledgePurchase(params)

        if (result.responseCode == BillingClient.BillingResponseCode.OK) {
            Log.d(TAG, "Purchase acknowledged successfully")
        } else {
            Log.e(TAG, "Failed to acknowledge purchase: ${result.debugMessage}")
        }
    }

    /**
     * Launch purchase flow for a subscription
     */
    fun launchPurchaseFlow(activity: Activity, productDetails: ProductDetails) {
        val offerToken = productDetails.subscriptionOfferDetails?.firstOrNull()?.offerToken

        if (offerToken == null) {
            Log.e(TAG, "No offer token found for product")
            _error.value = "Product not available for purchase"
            return
        }

        val productDetailsParamsList = listOf(
            BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(productDetails)
                .setOfferToken(offerToken)
                .build()
        )

        val billingFlowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(productDetailsParamsList)
            .build()

        val billingResult = billingClient.launchBillingFlow(activity, billingFlowParams)

        if (billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
            Log.e(TAG, "Failed to launch billing flow: ${billingResult.debugMessage}")
            _error.value = "Failed to start purchase: ${billingResult.debugMessage}"
        }
    }

    /**
     * Restore purchases (query existing purchases and sync)
     */
    suspend fun restorePurchases() {
        Log.d(TAG, "Restoring purchases...")
        queryPurchases()
    }

    /**
     * Clear error state
     */
    fun clearError() {
        _error.value = null
    }

    /**
     * Clean up billing client
     */
    fun endConnection() {
        if (billingClient.isReady) {
            billingClient.endConnection()
            _connectionState.value = BillingConnectionState.DISCONNECTED
            Log.d(TAG, "BillingClient connection ended")
        }
    }
}

/**
 * Enum representing billing connection states
 */
enum class BillingConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}
