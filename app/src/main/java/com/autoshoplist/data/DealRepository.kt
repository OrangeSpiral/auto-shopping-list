package com.autoshoplist.data

import android.content.Context
import com.autoshoplist.data.source.Http
import com.autoshoplist.data.source.IkiParser
import com.autoshoplist.data.source.MaximaParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/** What the app knows about this week's deals, as saved on the phone. */
data class DealSnapshot(
    val deals: List<Deal> = emptyList(),
    /** Epoch millis of the last successful download, per store. */
    val updatedAt: Map<Store, Long> = emptyMap(),
) {
    fun forStore(store: Store) = deals.filter { it.store == store }
}

data class RefreshResult(
    val snapshot: DealSnapshot,
    /** Stores whose offers changed to a new set (a new week's deals arrived). */
    val storesWithNewDeals: Set<Store>,
    val errors: Map<Store, String>,
    val prices: PriceHistory = PriceHistory(),
)

/** Downloads deals from both stores and keeps the latest copy in a file on the phone. */
class DealRepository(
    private val file: File,
    private val fetchIki: () -> String = { Http.get(IkiParser.FEED_URL, "application/json") },
    private val fetchMaxima: () -> String = { Http.get(MaximaParser.PAGE_URL, "text/html") },
    private val clock: () -> Long = System::currentTimeMillis,
    private val today: () -> LocalDate = LocalDate::now,
    private val prices: PriceHistoryStore = PriceHistoryStore(File(file.parentFile, "prices.json")),
) {
    constructor(context: Context) : this(File(context.filesDir, "deals.json"))

    private val mutex = Mutex()

    fun load(): DealSnapshot {
        if (!file.exists()) return DealSnapshot()
        return runCatching {
            val root = JSONObject(file.readText())
            val updated = root.optJSONObject("updatedAt")
            DealSnapshot(
                deals = DealJson.listFromJson(root.optJSONArray("deals")),
                updatedAt = Store.entries.mapNotNull { s ->
                    updated?.optLong(s.name, 0L)?.takeIf { it > 0 }?.let { s to it }
                }.toMap(),
            )
        }.getOrDefault(DealSnapshot())
    }

    fun loadPrices(): PriceHistory = prices.load()

    suspend fun refresh(): RefreshResult = mutex.withLock {
        withContext(Dispatchers.IO) {
            val previous = load()
            val day = today()
            val results: Map<Store, Result<List<Deal>>> = coroutineScope {
                val iki = async { runCatching { IkiParser.parse(fetchIki()) } }
                val maxima = async { runCatching { MaximaParser.parse(fetchMaxima(), day) } }
                mapOf(Store.IKI to iki.await(), Store.MAXIMA to maxima.await())
            }

            val deals = mutableListOf<Deal>()
            val updatedAt = previous.updatedAt.toMutableMap()
            val errors = mutableMapOf<Store, String>()
            val newDeals = mutableSetOf<Store>()
            for (store in Store.entries) {
                val fetched = results.getValue(store).getOrNull()
                if (fetched != null && fetched.isNotEmpty()) {
                    deals += fetched
                    updatedAt[store] = clock()
                    if (isNewSet(previous.forStore(store), fetched)) newDeals += store
                } else {
                    deals += previous.forStore(store)
                    errors[store] = results.getValue(store).exceptionOrNull()?.message ?: "No deals found"
                }
            }

            val snapshot = DealSnapshot(deals, updatedAt)
            save(snapshot)
            // Only what was really downloaded just now; older copies were saved when they were new.
            val before = prices.load()
            val history = before.record(deals.filter { it.store !in errors }, day)
            // The deals themselves matter more than their history, e.g. when the phone's storage is full.
            if (history != before) runCatching { prices.save(history) }
            RefreshResult(snapshot, newDeals, errors, history)
        }
    }

    private fun save(snapshot: DealSnapshot) {
        val root = JSONObject()
        root.put("deals", DealJson.listToJson(snapshot.deals))
        root.put("updatedAt", JSONObject().apply { snapshot.updatedAt.forEach { (s, t) -> put(s.name, t) } })
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(root.toString())
        if (!tmp.renameTo(file)) {
            file.writeText(root.toString())
            tmp.delete()
        }
    }

    companion object {
        /** True when most of the fetched offers were not there before, i.e. the weekly offers changed. */
        fun isNewSet(old: List<Deal>, new: List<Deal>): Boolean {
            if (new.isEmpty()) return false
            if (old.isEmpty()) return true
            val oldIds = old.mapTo(HashSet()) { it.id }
            val unseen = new.count { it.id !in oldIds }
            return unseen * 2 >= new.size
        }
    }
}
