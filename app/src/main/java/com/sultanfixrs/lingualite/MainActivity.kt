package com.sultanfixrs.lingualite

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sultanfixrs.lingualite.billing.BillingManager
import com.sultanfixrs.lingualite.data.SubscriptionPlan
import com.sultanfixrs.lingualite.data.local.LinguaDatabase
import com.sultanfixrs.lingualite.data.local.SrsCardEntity
import com.sultanfixrs.lingualite.data.local.SrsRepository
import com.sultanfixrs.lingualite.ui.theme.LinguaTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var billingManager: BillingManager
    private lateinit var repository: SrsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val db = LinguaDatabase.getInstance(applicationContext)
        repository = SrsRepository(db.srsCardDao(), applicationContext)
        billingManager = BillingManager(this)

        setContent {
            LinguaTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    LinguaLiteHomeScreen(
                        activity = this,
                        repository = repository,
                        billingManager = billingManager
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        if (::billingManager.isInitialized) {
            billingManager.endConnection()
        }
        super.onDestroy()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LinguaLiteHomeScreen(
    activity: ComponentActivity,
    repository: SrsRepository,
    billingManager: BillingManager
) {
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current

    val dueCards by repository.observeDueCards(limit = 10).collectAsState(initial = emptyList())
    val dueCount by repository.observeDueCount().collectAsState(initial = 0)
    val isSubscriber by billingManager.isSubscriber.collectAsState()
    val productDetails by billingManager.productDetails.collectAsState()
    val billingError by billingManager.lastError.collectAsState()
    val billingMessage by billingManager.lastMessage.collectAsState()
    val isBillingLoading by billingManager.isLoading.collectAsState()

    LaunchedEffect(billingError) {
        billingError?.let { msg ->
            Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
            billingManager.clearError()
        }
    }
    LaunchedEffect(billingMessage) {
        billingMessage?.let { msg ->
            Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()
            billingManager.clearMessage()
        }
    }

    var showPaywall by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf("srs") }
    var revealedCardId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        repository.seedInitialCardsIfEmpty()
        billingManager.connectAndRefresh()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scope.launch {
                    billingManager.refreshPurchases()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("LinguaLite") },
                actions = {
                    OutlinedButton(
                        onClick = { showPaywall = true },
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text(if (isSubscriber) "Lite Aktif" else "Paket Lite")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedTab == "srs",
                    onClick = { selectedTab = "srs" },
                    label = { Text("Review SRS ($dueCount)") }
                )
                FilterChip(
                    selected = selectedTab == "status",
                    onClick = { selectedTab = "status" },
                    label = { Text("Status & Akses") }
                )
            }

            if (billingError != null) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Text(
                        text = billingError ?: "",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            if (selectedTab == "srs") {
                if (dueCards.isEmpty()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Semua kartu jatuh tempo selesai", fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Kembali lagi sesuai jadwal SM-2 Lite untuk menjaga retensi.")
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { selectedTab = "status" }) {
                                    Text("Cek Status & Akses")
                                }
                                Button(onClick = { showPaywall = true }) {
                                    Text("Lihat Paket Lite")
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(dueCards, key = { it.id }) { card ->
                            SrsReviewCard(
                                card = card,
                                revealed = revealedCardId == card.id,
                                onReveal = { revealedCardId = card.id },
                                onGrade = { quality ->
                                    scope.launch {
                                        repository.submitReview(card, quality)
                                        if (revealedCardId == card.id) revealedCardId = null
                                    }
                                }
                            )
                        }
                    }
                }
            } else {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isSubscriber) "Status: Langganan Lite Aktif" else "Status: Mode Gratis (Tanpa Hati/Paywall Agresif)",
                            fontWeight = FontWeight.SemiBold
                        )
                        Text("Produk dimuat dari Play Console: ${productDetails.keys.joinToString().ifBlank { "belum ada / offline" }}")
                        Text("Database lokal: Room (lingualite.db) • Offline-first")
                        Button(onClick = { showPaywall = true }) {
                            Text("Lihat Opsi Langganan Fleksibel")
                        }
                    }
                }
            }
        }

        if (showPaywall) {
            ModalBottomSheet(onDismissRequest = { showPaywall = false }) {
                FlexiblePaywallSheet(
                    plans = repository.availablePlans(),
                    livePrices = productDetails.mapValues { (_, details) ->
                        details.subscriptionOfferDetails
                            ?.firstOrNull()
                            ?.pricingPhases
                            ?.pricingPhaseList
                            ?.firstOrNull()
                            ?.formattedPrice
                    },
                    isSubscriber = isSubscriber,
                    onSelectPlan = { plan ->
                        scope.launch {
                            if (!productDetails.containsKey(plan.sku)) {
                                billingManager.querySubscriptions()
                            }
                            billingManager.launchSubscriptionFlow(
                                activity = activity,
                                productId = plan.sku
                            ) {
                                showPaywall = false
                            }
                        }
                    },
                    isLoading = isBillingLoading,
                    onRestore = {
                        scope.launch {
                            billingManager.connectAndRefresh()
                            billingManager.refreshPurchases(showEmptyMessage = true)
                        }
                    },
                    onDismiss = { showPaywall = false }
                )
            }
        }
    }
}

@Composable
private fun SrsReviewCard(
    card: SrsCardEntity,
    revealed: Boolean,
    onReveal: () -> Unit,
    onGrade: (Int) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = card.term, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(text = card.ipaHint, style = MaterialTheme.typography.bodyMedium)

            if (revealed) {
                Text(text = "Arti: ${card.meaning}", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(onClick = { onGrade(0) }, modifier = Modifier.weight(1f)) { Text("Lupa") }
                    OutlinedButton(onClick = { onGrade(1) }, modifier = Modifier.weight(1f)) { Text("Ragu") }
                    Button(onClick = { onGrade(2) }, modifier = Modifier.weight(1f)) { Text("Ingat") }
                    Button(onClick = { onGrade(3) }, modifier = Modifier.weight(1f)) { Text("Mudah") }
                }
            } else {
                Button(onClick = onReveal) {
                    Text("Tampilkan Arti")
                }
            }
        }
    }
}

@Composable
private fun FlexiblePaywallSheet(
    plans: List<SubscriptionPlan>,
    livePrices: Map<String, String?>,
    isSubscriber: Boolean,
    onSelectPlan: (SubscriptionPlan) -> Unit,
    isLoading: Boolean = false,
    onRestore: () -> Unit,
    onDismiss: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Langganan LinguaLite", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            text = if (isSubscriber) "Akun Anda sudah aktif." else "Tanpa sistem nyawa/hearts. Pilih paket sesuai kebutuhan.",
            style = MaterialTheme.typography.bodyMedium
        )

        plans.forEach { plan ->
            val displayPrice = livePrices[plan.sku] ?: plan.priceHint
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(plan.label, fontWeight = FontWeight.SemiBold)
                        Text("$displayPrice • ${plan.badge}", style = MaterialTheme.typography.bodySmall)
                    }
                    Button(onClick = { onSelectPlan(plan) }, enabled = !isLoading) {
                        Text(if (isSubscriber) "Kelola" else "Pilih")
                    }
                }
            }
        }

        OutlinedButton(onClick = onRestore, enabled = !isLoading, modifier = Modifier.fillMaxWidth()) {
            Text(if (isLoading) "Memeriksa..." else "Pulihkan Pembelian (Restore)")
        }
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text("Tutup / Lanjut Mode Gratis")
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

