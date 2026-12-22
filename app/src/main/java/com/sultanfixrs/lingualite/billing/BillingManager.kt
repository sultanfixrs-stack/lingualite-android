package com.sultanfixrs.lingualite.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class BillingManager(
    context: Context,
    private val productIds: List<String> = listOf("sub_monthly_lite", "sub_yearly_lite")
) : PurchasesUpdatedListener {

    private val _isSubscriber = MutableStateFlow(false)
    val isSubscriber: StateFlow<Boolean> = _isSubscriber.asStateFlow()

    private val _productDetails = MutableStateFlow<Map<String, ProductDetails>>(emptyMap())
    val productDetails: StateFlow<Map<String, ProductDetails>> = _productDetails.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private var onPurchaseAcknowledged: (() -> Unit)? = null

    private val billingClient: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(
            com.android.billingclient.api.PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .build()

    suspend fun connectAndRefresh(): Boolean {
        val connected = ensureConnected()
        if (connected) {
            querySubscriptions()
            refreshPurchases()
        }
        return connected
    }

    private suspend fun ensureConnected(): Boolean = suspendCancellableCoroutine { cont ->
        if (billingClient.isReady) {
            cont.resume(true)
            return@suspendCancellableCoroutine
        }
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (cont.isActive) {
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        _lastError.value = null
                        cont.resume(true)
                    } else {
                        _lastError.value = result.debugMessage.ifBlank { "Billing setup failed (${result.responseCode})" }
                        cont.resume(false)
                    }
                }
            }

            override fun onBillingServiceDisconnected() {
                if (cont.isActive) cont.resume(false)
            }
        })
    }

    suspend fun querySubscriptions() {
        if (!ensureConnected()) return
        val products = productIds.map { id ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(id)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(products)
            .build()

        val result = suspendCancellableCoroutine { cont ->
            billingClient.queryProductDetailsAsync(params) { billingResult, detailsResult ->
                if (cont.isActive) cont.resume(billingResult to detailsResult.productDetailsList)
            }
        }

        val (billingResult, detailsList) = result
        if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
            _productDetails.value = detailsList.associateBy { it.productId }
        } else {
            _lastError.value = billingResult.debugMessage.ifBlank { "Query failed (${billingResult.responseCode})" }
        }
    }

    suspend fun refreshPurchases() {
        if (!ensureConnected()) return
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()

        val (billingResult, purchases) = suspendCancellableCoroutine { cont ->
            billingClient.queryPurchasesAsync(params) { result, list ->
                if (cont.isActive) cont.resume(result to list)
            }
        }

        if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
            val active = purchases.any { purchase ->
                purchase.purchaseState == Purchase.PurchaseState.PURCHASED
            }
            _isSubscriber.value = active
            purchases.filter {
                it.purchaseState == Purchase.PurchaseState.PURCHASED && !it.isAcknowledged
            }.forEach { acknowledgePurchase(it) }
        }
    }

    fun launchSubscriptionFlow(
        activity: Activity,
        productId: String,
        onSuccess: () -> Unit = {}
    ): Boolean {
        val details = _productDetails.value[productId] ?: run {
            _lastError.value = "Produk $productId belum tersedia di Play Console."
            return false
        }
        val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken ?: run {
            _lastError.value = "Offer token tidak ditemukan untuk $productId."
            return false
        }
        onPurchaseAcknowledged = onSuccess

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .setOfferToken(offerToken)
                        .build()
                )
            )
            .build()

        val response = billingClient.launchBillingFlow(activity, flowParams)
        return response.responseCode == BillingClient.BillingResponseCode.OK
    }

    private fun acknowledgePurchase(purchase: Purchase) {
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        billingClient.acknowledgePurchase(params) { result ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                _isSubscriber.value = true
                onPurchaseAcknowledged?.invoke()
            }
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            val hasPurchased = purchases.any { it.purchaseState == Purchase.PurchaseState.PURCHASED }
            if (hasPurchased) {
                _isSubscriber.value = true
                purchases.filter {
                    it.purchaseState == Purchase.PurchaseState.PURCHASED && !it.isAcknowledged
                }.forEach { acknowledgePurchase(it) }
                onPurchaseAcknowledged?.invoke()
            }
        } else if (billingResult.responseCode != BillingClient.BillingResponseCode.USER_CANCELED) {
            _lastError.value = billingResult.debugMessage.ifBlank { "Purchase error (${billingResult.responseCode})" }
        }
    }

    fun endConnection() {
        billingClient.endConnection()
    }
}
