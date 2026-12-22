package com.autoshoplist.prefs

import com.autoshoplist.data.Category
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnItemsTest {

    private fun names(items: List<OwnItem>) = items.map { it.name }

    @Test
    fun newItemsComeFirstWithACapitalLetter() {
        val items = OwnItems.add(OwnItems.add(emptyList(), "duona"), "  šiukšlių   maišai, 35 l ")
        assertEquals(listOf("Šiukšlių maišai, 35 l", "Duona"), names(items))
        assertEquals(items, OwnItems.add(items, "   "))
    }

    @Test
    fun sameItemIsNotAddedTwice() {
        val items = listOf(OwnItem("Pienas"), OwnItem("Duona", checked = true))
        assertEquals(listOf(OwnItem("Duona"), OwnItem("Pienas")), OwnItems.add(items, "DUONA"))
    }

    @Test
    fun undoPutsOnlyTheRemovedItemsBack() {
        val before = listOf(OwnItem("Pienas"), OwnItem("Duona", checked = true), OwnItem("Kava"))
        val now = OwnItems.add(before.filterNot { it.checked }, "Ryžiai")
        val undone = OwnItems.putBack(now, before, setOf("Duona"))
        assertEquals(setOf("Pienas", "Duona", "Kava", "Ryžiai"), names(undone).toSet())
        assertEquals(4, undone.size)
        assertTrue(undone.first { it.name == "Duona" }.checked)
        assertEquals(undone, OwnItems.putBack(undone, before, setOf("Duona")))
        // An item removed separately stays removed.
        assertEquals(listOf("Duona"), names(OwnItems.putBack(emptyList(), before, setOf("Duona"))))
    }

    @Test
    fun amountsAreNotSearchedFor() {
        assertEquals("pienas", OwnItems.searchWords("Pienas, 2 vnt."))
        assertEquals("siuksliu maisai", OwnItems.searchWords("Šiukšlių maišai, 35 l"))
        assertNull(OwnItems.searchWords("2 kg"))
        assertNull(OwnItems.searchWords("🍞"))
    }

    @Test
    fun itemsAreSavedNextToTheRatings() {
        val prefs = Preferences(
            onboarded = true,
            likedProducts = setOf("iki|pienas"),
            dislikedProducts = setOf("iki|alus"),
            categoryChoices = mapOf(Category.PLANTS to CategoryChoice.HIDE),
            checkedIds = setOf("1"),
            ownItems = listOf(OwnItem("Duona", checked = true), OwnItem("Kava")),
        )
        assertEquals(prefs, Preferences.fromJson(JSONObject(prefs.toJson().toString())))
        assertEquals(prefs.ownItems, prefs.pruneIds(emptySet()).ownItems)
    }

    @Test
    fun dataSavedBeforeOwnItemsExistedStillLoads() {
        val prefs = Preferences(onboarded = true, likedProducts = setOf("a"), dislikedProducts = setOf("b"), learnedStems = mapOf("pien" to 2.0))
        val old = JSONObject(prefs.toJson().toString()).apply { remove("ownItems") }
        assertEquals(prefs, Preferences.fromJson(old))
    }
}
