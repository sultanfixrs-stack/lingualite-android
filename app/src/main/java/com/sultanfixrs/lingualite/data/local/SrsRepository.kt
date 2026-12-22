package com.sultanfixrs.lingualite.data.local

import android.content.Context
import com.sultanfixrs.lingualite.data.BillingCatalog
import com.sultanfixrs.lingualite.data.SubscriptionPlan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

class SrsRepository(
    private val dao: SrsCardDao,
    private val appContext: Context? = null
) {
    fun observeDueCount(nowEpochMs: Long = System.currentTimeMillis()) =
        dao.observeDueCount(nowEpochMs)

    fun observeDueCards(nowEpochMs: Long = System.currentTimeMillis(), limit: Int = 15) =
        dao.observeDueCards(nowEpochMs, limit)

    suspend fun seedInitialCardsIfEmpty(nowEpochMs: Long = System.currentTimeMillis()) =
        withContext(Dispatchers.IO) {
            if (dao.countAll() > 0) return@withContext
            val cards = loadCardsFromAssets(nowEpochMs).ifEmpty {
                defaultSeedCards(nowEpochMs)
            }
            dao.insertAllIgnore(cards)
        }

    private fun loadCardsFromAssets(nowEpochMs: Long): List<SrsCardEntity> {
        val ctx = appContext ?: return emptyList()
        return runCatching {
            val json = ctx.assets.open("curriculum/es_seed.json")
                .bufferedReader()
                .use { it.readText() }
            val array = JSONArray(json)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val id = obj.optString("id").trim()
                    val term = obj.optString("term").trim()
                    val meaning = obj.optString("meaning").trim()
                    if (id.isNotEmpty() && term.isNotEmpty() && meaning.isNotEmpty()) {
                        add(
                            SrsCardEntity(
                                id = id,
                                languageCode = obj.optString("languageCode", "es").trim().ifEmpty { "es" },
                                term = term,
                                meaning = meaning,
                                ipaHint = obj.optString("ipaHint", "").trim(),
                                dueEpochMs = nowEpochMs
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun defaultSeedCards(nowEpochMs: Long): List<SrsCardEntity> = listOf(
        SrsCardEntity("es_1", "es", "Hola", "Halo", "/ˈo.la/", dueEpochMs = nowEpochMs),
        SrsCardEntity("es_2", "es", "Buenos días", "Selamat pagi", "/ˈbwe.nos ˈdi.as/", dueEpochMs = nowEpochMs),
        SrsCardEntity("es_3", "es", "¿Cuánto cuesta?", "Berapa harganya?", "/ˈkwan.to ˈkwesta/", dueEpochMs = nowEpochMs),
        SrsCardEntity("es_4", "es", "Gracias", "Terima kasih", "/ˈɡɾa.θjas/", dueEpochMs = nowEpochMs)
    )

    suspend fun submitReview(card: SrsCardEntity, quality: Int) {
        dao.update(SrsScheduler.review(card, quality))
    }

    fun availablePlans(): List<SubscriptionPlan> = BillingCatalog.plans
}
