package com.sultanfixrs.lingualite.data

data class SubscriptionPlan(
    val sku: String,
    val label: String,
    val priceHint: String,
    val badge: String
)

object BillingCatalog {
    val plans = listOf(
        SubscriptionPlan("sub_monthly_lite", "Bulanan Hemat", "Mulai Rp12 rb/bln", "Fleksibel"),
        SubscriptionPlan("sub_yearly_lite", "Tahunan Super Hemat", "Mulai Rp79 rb/thn", "Paling Hemat")
    )
}

data class LearningUiState(
    val stepIndex: Int = 0,
    val goal: String = "Belajar untuk perjalanan",
    val streakGoalDays: Int = 7,
    val hearts: Int = 5,
    val isSubscriber: Boolean = false,
    val dueReviews: Int = 4
)
