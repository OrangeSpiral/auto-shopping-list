package com.autoshoplist.ui

import com.autoshoplist.data.Category
import com.autoshoplist.data.Deal
import com.autoshoplist.data.DealSnapshot
import com.autoshoplist.data.Store
import com.autoshoplist.prefs.CategoryChoice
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
    fun everythingIsToRateAtTheStart() {
        val lists = MainViewModel.buildLists(snapshot, Preferences(), store = null, query = "")
        assertEquals(snapshot.deals.size, lists.toRate.size)
    }
}
