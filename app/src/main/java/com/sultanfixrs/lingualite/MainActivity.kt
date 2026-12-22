package com.sultanfixrs.lingualite

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sultanfixrs.lingualite.data.BillingCatalog
import com.sultanfixrs.lingualite.data.LearningUiState
import com.sultanfixrs.lingualite.ui.theme.LinguaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LinguaTheme {
                var state by remember { mutableStateOf(LearningUiState()) }
                var screen by remember { mutableStateOf("onboarding") }

                Surface(modifier = Modifier.fillMaxSize()) {
                    when (screen) {
                        "onboarding" -> OnboardingScreen(
                            state = state,
                            onSelectGoal = { state = state.copy(goal = it) },
                            onSelectStreak = { state = state.copy(streakGoalDays = it) },
                            onFinish = { screen = "home" }
                        )
                        "home" -> HomeScreen(
                            state = state,
                            onQuickReview = {
                                state = state.copy(dueReviews = (state.dueReviews - 1).coerceAtLeast(0))
                            },
                            onMistake = {
                                if (!state.isSubscriber) {
                                    state = state.copy(hearts = (state.hearts - 1).coerceAtLeast(0))
                                }
                            },
                            onOpenPlans = { screen = "plans" }
                        )
                        "plans" -> PlansScreen(
                            onBack = { screen = "home" },
                            onActivateDemo = {
                                state = state.copy(isSubscriber = true, hearts = 5)
                                screen = "home"
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingScreen(
    state: LearningUiState,
    onSelectGoal: (String) -> Unit,
    onSelectStreak: (Int) -> Unit,
    onFinish: () -> Unit
) {
    Column(modifier = Modifier.padding(20.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("LinguaLite", style = MaterialTheme.typography.headlineMedium)
        Text("Onboarding ringkas tanpa layar persetujuan ganda.")
        listOf("Belajar untuk perjalanan", "Karier & pendidikan", "Latihan harian").forEach { g ->
            FilterChip(
                selected = state.goal == g,
                onClick = { onSelectGoal(g) },
                label = { Text(g) }
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(7, 14, 30).forEach { d ->
                FilterChip(
                    selected = state.streakGoalDays == d,
                    onClick = { onSelectStreak(d) },
                    label = { Text("$d Hari") }
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Button(onClick = onFinish, modifier = Modifier.fillMaxWidth()) {
            Text("Mulai Belajar")
        }
    }
}

@Composable
private fun HomeScreen(
    state: LearningUiState,
    onQuickReview: () -> Unit,
    onMistake: () -> Unit,
    onOpenPlans: () -> Unit
) {
    Column(modifier = Modifier.padding(20.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Target: ${state.goal} (${state.streakGoalDays}d)", style = MaterialTheme.typography.titleMedium)
        Text("Status: ${if (state.isSubscriber) "Lite Pass Aktif" else "Gratis • Hearts ${state.hearts}/5"}")
        Text("Antrean SRS: ${state.dueReviews} kartu")
        Button(onClick = onQuickReview, modifier = Modifier.fillMaxWidth()) {
            Text("Ulasan Cepat 60 Detik (Tanpa Potong Heart)")
        }
        OutlinedButton(onClick = onMistake, modifier = Modifier.fillMaxWidth()) {
            Text("Simulasi Salah Kuis")
        }
        Button(onClick = onOpenPlans, modifier = Modifier.fillMaxWidth()) {
            Text("Lihat Langganan Terjangkau")
        }
    }
}

@Composable
private fun PlansScreen(onBack: () -> Unit, onActivateDemo: () -> Unit) {
    Column(modifier = Modifier.padding(20.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Langganan Terjangkau", style = MaterialTheme.typography.headlineSmall)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(BillingCatalog.plans) { plan ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("${plan.label} (${plan.badge})", style = MaterialTheme.typography.titleMedium)
                        Text(plan.priceHint)
                        Text("SKU Play Console: ${plan.sku}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        Button(onClick = onActivateDemo, modifier = Modifier.fillMaxWidth()) {
            Text("Simulasi Aktivasi (Ganti ke BillingClient 8.x)")
        }
        TextButton(onClick = onBack) { Text("Kembali") }
    }
}
