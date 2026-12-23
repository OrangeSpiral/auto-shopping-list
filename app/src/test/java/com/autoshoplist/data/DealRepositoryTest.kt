package com.autoshoplist.data

import com.autoshoplist.prefs.CategoryChoice
import com.autoshoplist.prefs.Preferences
import com.autoshoplist.prefs.PreferencesStore
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DealRepositoryTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val today = LocalDate.of(2026, 12, 13)

    private fun ikiFeed(vararg ids: Int) = JSONObject().put(
        "weekly",
        org.json.JSONArray(ids.map { JSONObject().put("promo_id", it).put("title", "Prekė $it").put("meta_price", "1.00") }),
    ).toString()

    private fun maximaPage(vararg ids: String) = ids.joinToString("") {
        """<div data-controller="offerCard" data-offerCard-offer-id="$it"><h4>Prekė $it</h4></div>"""
    }

    @Test
    fun refreshSavesBothStoresAndReloads() = runBlocking {
        val file = tmp.newFile("deals.json").also { it.delete() }
        val repo = DealRepository(file, { ikiFeed(1, 2) }, { maximaPage("a", "b", "c") }, { 1000L }, { today })
        val result = repo.refresh()
        assertEquals(5, result.snapshot.deals.size)
        assertEquals(setOf(Store.IKI, Store.MAXIMA), result.storesWithNewDeals)
        assertTrue(result.errors.isEmpty())

        val reloaded = DealRepository(file).load()
        assertEquals(result.snapshot.deals, reloaded.deals)
        assertEquals(1000L, reloaded.updatedAt[Store.IKI])
    }

    @Test
    fun aFailingStoreKeepsItsLastDeals() = runBlocking {
        val file = tmp.newFile("deals.json").also { it.delete() }
        DealRepository(file, { ikiFeed(1, 2) }, { maximaPage("a") }, { 1000L }, { today }).refresh()

        val failing = DealRepository(file, { throw IOException("offline") }, { maximaPage("a") }, { 2000L }, { today })
        val result = failing.refresh()
        assertEquals(setOf(Store.IKI), result.errors.keys)
        assertEquals(2, result.snapshot.forStore(Store.IKI).size)
        assertEquals(1000L, result.snapshot.updatedAt[Store.IKI])
        assertEquals(2000L, result.snapshot.updatedAt[Store.MAXIMA])
        assertTrue(result.storesWithNewDeals.isEmpty())
    }

    @Test
    fun pricesAreSavedWithEveryDownload() = runBlocking {
        fun feed(price: String, details: String) = JSONObject().put(
            "weekly",
            org.json.JSONArray(listOf(JSONObject().put("promo_id", 1).put("title", "Majonezas").put("description", details).put("meta_price", price))),
        ).toString()
        val file = File(tmp.root, "deals.json")
        suspend fun refresh(day: LocalDate, iki: () -> String) =
            DealRepository(file, iki, { maximaPage("a") }, { 1000L }, { day }).refresh()

        refresh(today) { feed("3.79", "855 ml") }
        refresh(today.plusWeeks(2)) { feed("1.99", "300 ml") }
        // Without a connection the old copy of the deals is not counted as a new sighting.
        refresh(today.plusWeeks(3)) { throw IOException("offline") }
        val last = refresh(today.plusWeeks(4)) { feed("4.29", "855 ml") }

        val saved = DealRepository(file).loadPrices()
        assertEquals(last.prices, saved)
        assertEquals(today, saved.since)
        val big = last.snapshot.forStore(Store.IKI).single()
        assertEquals(listOf(3.79, 4.29), saved.products.getValue(big.priceKey!!).map { it.value })
        assertEquals(listOf(today.plusWeeks(2)), saved.products.getValue(big.copy(details = "300 ml").priceKey!!).map { it.to })
    }

    @Test
    fun newWeekIsDetected() {
        val old = (1..10).map { Deal("iki-$it", Store.IKI, "x") }
        val sameWeekPlusWeekend = old + (11..13).map { Deal("iki-$it", Store.IKI, "x") }
        val nextWeek = (20..30).map { Deal("iki-$it", Store.IKI, "x") }
        assertFalse(DealRepository.isNewSet(old, sameWeekPlusWeekend))
        assertTrue(DealRepository.isNewSet(old, nextWeek))
        assertTrue(DealRepository.isNewSet(emptyList(), nextWeek))
        assertFalse(DealRepository.isNewSet(old, emptyList()))
    }

    @Test
    fun dealJsonRoundTrip() {
        val deal = Deal(
            id = "maxima-1", store = Store.MAXIMA, title = "Sūris", details = "200 g", category = Category.DAIRY_EGGS,
            price = 1.99, oldPrice = 2.49, discountPercent = 20, offerLabel = "1+1", unitPrice = "1 kg – 9,95 €",
            imageUrl = "https://x/y.png", url = "https://x", validFrom = today, validTo = today.plusDays(1), pigintuvas = "5,99",
        )
        assertEquals(deal, DealJson.fromJson(DealJson.toJson(deal)))
        val minimal = Deal("iki-1", Store.IKI, "Duona")
        assertEquals(minimal, DealJson.fromJson(DealJson.toJson(minimal)))
    }

    @Test
    fun preferencesJsonRoundTrip() {
        val prefs = Preferences(
            onboarded = true,
            categoryChoices = mapOf(Category.DAIRY_EGGS to CategoryChoice.LIKE, Category.PLANTS to CategoryChoice.HIDE),
            likeKeywords = listOf("pienas"),
            hideKeywords = listOf("gėlės"),
            learnedCategories = mapOf(Category.SWEETS to 1.2),
            learnedStems = mapOf("nutell" to 1.5),
            likedProducts = setOf("IKI:pienas"),
            dislikedProducts = setOf("IKI:alus"),
            oldLikedIds = setOf("iki-1"),
            oldDislikedIds = setOf("iki-2"),
            checkedIds = setOf("iki-1"),
        )
        assertEquals(prefs, Preferences.fromJson(JSONObject(prefs.toJson().toString())))
        assertEquals(Preferences(), Preferences.fromJson(JSONObject("{}")))
    }

    @Test
    fun pruningForgetsTicksButKeepsRatings() {
        val prefs = Preferences(likedProducts = setOf("IKI:a"), dislikedProducts = setOf("IKI:c"), checkedIds = setOf("a", "b"))
        assertEquals(prefs.copy(checkedIds = setOf("a")), prefs.pruneIds(setOf("a")))
    }

    @Test
    fun ratingsSavedByOlderVersionsBecomeProductRatings() {
        val dir = Files.createTempDirectory("prefs").toFile()
        val file = File(dir, "preferences.json")
        val old = """{"version":1,"onboarded":true,"categoryChoices":{"PLANTS":"HIDE"},"likeKeywords":["pienas"],
            "learnedCategories":{"SWEETS":1.2},"learnedStems":{"nutell":2},
            "likedIds":["1","2"],"dislikedIds":["3","gone"],"checkedIds":["1"]}"""
        file.writeText(old)
        fun deal(id: String, title: String) = Deal(id = id, store = Store.IKI, title = title)
        val saved = listOf(deal("1", "Pienas DVARO"), deal("2", "Šampūnas NIVEA"), deal("3", "Alus"), deal("4", "Duona"))

        val store = PreferencesStore(file)
        val loaded = store.load()
        val converted = loaded.ratingsByProduct(saved)
        assertEquals(saved.take(2), saved.filter(converted::isLiked))
        assertEquals(listOf(saved[2]), saved.filter(converted::isDisliked))
        // A rating whose deal is not known yet waits; nothing is thrown away.
        assertEquals(setOf("gone"), converted.oldDislikedIds)
        // Everything else is untouched.
        assertEquals(
            loaded,
            converted.copy(
                likedProducts = emptySet(), dislikedProducts = emptySet(),
                oldLikedIds = loaded.oldLikedIds, oldDislikedIds = loaded.oldDislikedIds,
            ),
        )
        store.save(converted)
        assertEquals(converted, store.load())
        assertEquals(converted, converted.ratingsByProduct(saved))
        assertEquals(old, File(dir, "preferences-v1.json").readText())
        dir.deleteRecursively()
    }
}
