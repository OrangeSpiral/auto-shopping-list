package com.autoshoplist.data

import com.autoshoplist.prefs.Preferences
import com.autoshoplist.prefs.CategoryChoice
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.time.LocalDate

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
            imageUrl = "https://x/y.png", url = "https://x", validFrom = today, validTo = today.plusDays(1),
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
            likedIds = setOf("iki-1"),
            dislikedIds = setOf("iki-2"),
            checkedIds = setOf("iki-1"),
            notificationsEnabled = false,
        )
        assertEquals(prefs, Preferences.fromJson(JSONObject(prefs.toJson().toString())))
        assertEquals(Preferences(), Preferences.fromJson(JSONObject("{}")))
    }

    @Test
    fun pruningForgetsDealsThatAreGone() {
        val prefs = Preferences(likedIds = setOf("a", "b"), dislikedIds = setOf("c"), checkedIds = setOf("a"))
        val pruned = prefs.pruneIds(setOf("a"))
        assertEquals(setOf("a"), pruned.likedIds)
        assertTrue(pruned.dislikedIds.isEmpty())
        assertEquals(setOf("a"), pruned.checkedIds)
    }
}
