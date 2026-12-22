package com.sultanfixrs.lingualite.data.local

import com.sultanfixrs.lingualite.data.BillingCatalog
import com.sultanfixrs.lingualite.data.SubscriptionPlan

class SrsRepository(private val dao: SrsCardDao) {
    fun observeDueCount(nowEpochMs: Long = System.currentTimeMillis()) =
        dao.observeDueCount(nowEpochMs)

    fun observeDueCards(nowEpochMs: Long = System.currentTimeMillis(), limit: Int = 15) =
        dao.observeDueCards(nowEpochMs, limit)

    suspend fun seedInitialCardsIfEmpty(nowEpochMs: Long = System.currentTimeMillis()) {
        if (dao.countAll() > 0) return
        val seed = listOf(
            SrsCardEntity("es_1", "es", "Hola", "Halo", "/ˈo.la/", dueEpochMs = nowEpochMs),
            SrsCardEntity("es_2", "es", "Buenos días", "Selamat pagi", "/ˈbwe.nos ˈdi.as/", dueEpochMs = nowEpochMs),
            SrsCardEntity("es_3", "es", "¿Cuánto cuesta?", "Berapa harganya?", "/ˈkwan.to ˈkwesta/", dueEpochMs = nowEpochMs),
            SrsCardEntity("es_4", "es", "Gracias", "Terima kasih", "/ˈɡɾa.θjas/", dueEpochMs = nowEpochMs)
        )
        dao.insertAllIgnore(seed)
    }

    suspend fun submitReview(card: SrsCardEntity, quality: Int) {
        dao.update(SrsScheduler.review(card, quality))
    }

    fun availablePlans(): List<SubscriptionPlan> = BillingCatalog.plans
}
