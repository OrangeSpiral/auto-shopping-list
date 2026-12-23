package com.autoshoplist.ui

import com.autoshoplist.data.Category
import com.autoshoplist.data.Deal
import com.autoshoplist.data.DealSnapshot
import com.autoshoplist.data.Store
import com.autoshoplist.prefs.CategoryChoice
import com.autoshoplist.prefs.OwnItem
import com.autoshoplist.prefs.Preferences
import org.junit.Assert.assertEquals
import org.junit.Test

class ListsTest {

    private fun deal(id: String, title: String, category: Category) =
        Deal(id = id, store = Store.IKI, title = title, details = "", category = category, discountPercent = 20)

    private val snapshot = DealSnapshot(
        deals = listOf(
            deal("liked", "Pienas DVARO", Category.DAIRY_EGGS),
            deal("disliked", "Alus ŠVYTURYS", Category.DRINKS),
            deal("open1", "Sviestas ROKIŠKIO", Category.DAIRY_EGGS),
            deal("open2", "Šampūnas NIVEA", Category.COSMETICS),
            deal("hidden", "Skintos gėlės", Category.PLANTS),
        ),
    )

    @Test
    fun toRateHoldsOnlyDealsWithoutLikeOrDislike() {
        val prefs = Preferences(
            likedProducts = setOf(snapshot.deals[0].productKey),
            dislikedProducts = setOf(snapshot.deals[1].productKey),
            categoryChoices = mapOf(Category.PLANTS to CategoryChoice.HIDE),
        )
        val lists = MainViewModel.buildLists(snapshot, prefs, store = null, query = "")
        assertEquals(setOf("open1", "open2"), lists.toRate.map { it.deal.id }.toSet())
        assertEquals(listOf("liked"), lists.myList.map { it.deal.id })
    }

    @Test
    fun allShowsEveryDealWithDislikedOnesLast() {
        val prefs = Preferences(
            likedProducts = setOf(snapshot.deals[0].productKey),
            dislikedProducts = setOf(snapshot.deals[1].productKey),
            categoryChoices = mapOf(Category.PLANTS to CategoryChoice.HIDE),
            hideKeywords = listOf("šampūnas"),
        )
        val lists = MainViewModel.buildLists(snapshot, prefs, store = null, query = "")
        val all = lists.all.map { it.deal.id }
        assertEquals(snapshot.deals.map { it.id }.toSet(), all.toSet())
        assertEquals("liked", all.first())
        assertEquals("disliked", all.last())
        assertEquals(listOf("open1"), lists.toRate.map { it.deal.id })
        assertEquals(emptySet<String>(), lists.forYou.map { it.deal.id }.toSet() intersect setOf("disliked", "hidden", "open2"))

        val search = MainViewModel.buildLists(snapshot, prefs, store = null, query = "alus")
        assertEquals(listOf("disliked"), search.all.map { it.deal.id })
    }

    @Test
    fun searchFindsOnlyTheTypedWording() {
        val deals = DealSnapshot(
            deals = listOf(
                deal("milk", "Pienas DVARO", Category.DAIRY_EGGS),
                deal("buns", "Pieniškos bandelės", Category.BAKERY),
                deal("goat", "Ožkų pieno sūris", Category.DAIRY_EGGS),
                deal("oat", "Avižų gėrimas", Category.DRINKS).copy(details = "ne pienas, 1 l"),
            ),
        )
        fun search(query: String) =
            MainViewModel.buildLists(deals, Preferences(), store = null, query = query).all.map { it.deal.id }.toSet()
        assertEquals(setOf("milk", "oat"), search("pienas"))
        assertEquals(setOf("milk"), search("dvaro PIENAS "))
        assertEquals(setOf("goat"), search("suris"))
        assertEquals(setOf("buns"), search("pieniškos"))
        assertEquals(4, search("  ").size)
        assertEquals(emptySet<String>(), search("ienas"))
    }

    @Test
    fun typingFindsOnlyWordsThatBeginWithIt() {
        val deals = DealSnapshot(
            deals = listOf(
                deal("cola", "Gazuotas gėrimas COCA-COLA, FANTA, SPRITE", Category.DRINKS),
                deal("details", "Rinkinys SANTA MARIA", Category.PANTRY).copy(details = "Prieskoniai, 3 rūšių"),
                deal("later", "Malti prieskoniai", Category.PANTRY),
                deal("first", "Prieskoniams SANTA MARIA", Category.PANTRY),
            ),
        )
        // Even a liked product comes after those whose name begins with the typed text.
        val prefs = Preferences(likedProducts = setOf(deals.deals[2].productKey), ownItems = listOf(OwnItem("Pri"), OwnItem("Prieskoniai")))
        fun suggested(text: String) = MainViewModel.suggestions(deals, prefs, store = null, text = text).map { it.deal.id }
        assertEquals(listOf("first", "later", "details"), suggested("pri"))
        assertEquals(listOf("cola"), suggested("SPRI"))
        assertEquals(listOf("cola"), suggested("fan spri"))
        assertEquals(listOf("first", "details"), suggested("santa pri"))
        val lists = MainViewModel.buildLists(deals, prefs, store = null, query = "pri")
        assertEquals(listOf("first", "later", "details"), lists.all.map { it.deal.id })
        assertEquals(setOf("later"), lists.ownItemDeals.getValue("Pri"))
    }

    @Test
    fun ownItemsCountOnlyLikedDealsButSuggestionsShowAll() {
        val deals = DealSnapshot(
            deals = listOf(
                deal("rye", "Ruginė duona", Category.BAKERY),
                deal("white", "Balta duona", Category.BAKERY),
                deal("toast", "Skrudinta duona", Category.BAKERY),
                deal("milk", "Pienas DVARO", Category.DAIRY_EGGS),
            ),
        )
        val prefs = Preferences(
            likedProducts = setOf(deals.deals[0].productKey),
            dislikedProducts = setOf(deals.deals[1].productKey),
            ownItems = listOf(OwnItem("Duona, 2 vnt."), OwnItem("Pienas"), OwnItem("🍞")),
        )
        val lists = MainViewModel.buildLists(deals, prefs, store = null, query = "")
        assertEquals(mapOf("Duona, 2 vnt." to setOf("rye"), "Pienas" to emptySet(), "🍞" to emptySet()), lists.ownItemDeals)
        assertEquals(emptySet<String>(), MainViewModel.buildLists(deals, prefs, Store.MAXIMA, "").ownItemDeals.getValue("Duona, 2 vnt."))

        fun suggested(text: String) = MainViewModel.suggestions(deals, prefs, store = null, text = text).map { it.deal.id }.toSet()
        assertEquals(setOf("rye", "white", "toast"), suggested("duona"))
        assertEquals(emptySet<String>(), suggested("du"))
        assertEquals(emptySet<String>(), suggested("bananai"))
    }

    @Test
    fun pigintuvasIsAGroupOfItsOwnUnlessSearching() {
        val deals = snapshot.copy(deals = snapshot.deals.map { if (it.id == "disliked" || it.id == "open1") it.copy(pigintuvas = "-40%") else it })
        val prefs = Preferences(dislikedProducts = setOf(deals.deals[1].productKey))
        fun lists(store: Store?, query: String) = MainViewModel.buildLists(deals, prefs, store, query)
        assertEquals(listOf("open1", "disliked"), lists(null, "").pigintuvas.map { it.deal.id })
        assertEquals(deals.deals.size, lists(null, "").all.size)
        assertEquals(emptyList<String>(), lists(Store.MAXIMA, "").pigintuvas.map { it.deal.id })
        assertEquals(emptyList<String>(), lists(null, "alus").pigintuvas.map { it.deal.id })
        assertEquals(listOf("disliked"), lists(null, "alus").all.map { it.deal.id })
    }

    @Test
    fun everythingIsToRateAtTheStart() {
        val lists = MainViewModel.buildLists(snapshot, Preferences(), store = null, query = "")
        assertEquals(snapshot.deals.size, lists.toRate.size)
    }
}
