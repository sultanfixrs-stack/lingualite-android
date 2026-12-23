package com.sultanfixrs.lingualite.billing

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

    private val _lastMessage = MutableStateFlow<String?>(null)
    val lastMessage: StateFlow<String?> = _lastMessage.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private var onPurchaseAcknowledged: (() -> Unit)? = null

    private val billingClient: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .build()

    fun clearError() { _lastError.value = null }
    fun clearMessage() { _lastMessage.value = null }

    suspend fun connectAndRefresh(): Boolean {
        _isLoading.value = true
        return try {
            val connected = ensureConnected()
            if (connected) {
                querySubscriptions()
                refreshPurchases(showEmptyMessage = false)
            }
            connected
        } finally {
            _isLoading.value = false
        }
    }

    private suspend fun ensureConnected(): Boolean = suspendCancellableCoroutine { cont ->
        if (billingClient.isReady) {
            cont.resume(true)
            return@suspendCancellableCoroutine
        }
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (!cont.isActive) return
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    _lastError.value = null
                    cont.resume(true)
                } else {
                    _lastError.value = result.debugMessage.ifBlank {
                        "Billing setup gagal (kode ${result.responseCode})"
                    }
                    cont.resume(false)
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

        val (billingResult, detailsList) = suspendCancellableCoroutine { cont ->
            billingClient.queryProductDetailsAsync(params) { result, details ->
                if (cont.isActive) cont.resume(result to details.productDetailsList)
            }
        }

        if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
            val map = detailsList.associateBy { it.productId }
            _productDetails.value = map
            if (map.isNotEmpty()) _lastError.value = null
        } else {
            _lastError.value = billingResult.debugMessage.ifBlank {
                "Gagal memuat produk (kode ${billingResult.responseCode})"
            }
        }
    }

    suspend fun refreshPurchases(showEmptyMessage: Boolean = true) {
        _isLoading.value = true
        try {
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
                val activePurchases = purchases.filter {
                    it.purchaseState == Purchase.PurchaseState.PURCHASED
                }
                val active = activePurchases.isNotEmpty()
                _isSubscriber.value = active
                _lastError.value = null

                activePurchases.filter { !it.isAcknowledged }.forEach { acknowledgePurchase(it) }

                if (showEmptyMessage) {
                    _lastMessage.value = if (active) {
                        "Langganan aktif berhasil dipulihkan."
                    } else {
                        "Tidak ada langganan aktif ditemukan untuk akun ini."
                    }
                }
            } else {
                _lastError.value = billingResult.debugMessage.ifBlank {
                    "Gagal memulihkan pembelian (kode ${billingResult.responseCode})"
                }
            }
        } finally {
            _isLoading.value = false
        }
    }

    fun launchSubscriptionFlow(
        activity: Activity,
        productId: String,
        onSuccess: () -> Unit = {}
    ): Boolean {
        val details = _productDetails.value[productId]
        if (details == null) {
            _lastError.value = "Produk $productId belum tersedia di Play Console."
            return false
        }
        val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken
        if (offerToken.isNullOrBlank()) {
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
        return if (response.responseCode == BillingClient.BillingResponseCode.OK) {
            _lastError.value = null
            true
        } else {
            _lastError.value = response.debugMessage.ifBlank {
                "Gagal membuka pembayaran (kode ${response.responseCode})"
            }
            false
        }
    }

    private fun acknowledgePurchase(purchase: Purchase) {
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        billingClient.acknowledgePurchase(params) { result ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                _isSubscriber.value = true
                _lastMessage.value = "Pembelian terkonfirmasi."
                onPurchaseAcknowledged?.invoke()
            } else {
                _lastError.value = result.debugMessage.ifBlank {
                    "Konfirmasi pembelian gagal (kode ${result.responseCode})"
                }
            }
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            val active = purchases.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
            if (active.isNotEmpty()) {
                _isSubscriber.value = true
                _lastError.value = null
                active.filter { !it.isAcknowledged }.forEach { acknowledgePurchase(it) }
                onPurchaseAcknowledged?.invoke()
            }
        } else if (billingResult.responseCode == BillingClient.BillingResponseCode.USER_CANCELED) {
            _lastMessage.value = "Pembelian dibatalkan."
        } else {
            _lastError.value = billingResult.debugMessage.ifBlank {
                "Error transaksi (kode ${billingResult.responseCode})"
            }
        }
    }

    fun endConnection() {
        billingClient.endConnection()
    }
}
