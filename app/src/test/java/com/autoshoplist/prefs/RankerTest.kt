package com.autoshoplist.prefs

import com.autoshoplist.data.Category
import com.autoshoplist.data.Deal
import com.autoshoplist.data.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RankerTest {

    private fun deal(id: String, title: String, category: Category, discount: Int? = null, details: String = "") =
        Deal(id = id, store = Store.IKI, title = title, details = details, category = category, discountPercent = discount)

    private val milk = deal("1", "Pienas DVARO", Category.DAIRY_EGGS, 20, "2,5 % rieb., 1 l")
    private val milk2 = deal("2", "Pienas ROKIŠKIO", Category.DAIRY_EGGS, 10)
    private val shampoo = deal("3", "Šampūnas NIVEA", Category.COSMETICS, 30)
    private val flowers = deal("4", "Skintos gėlės", Category.PLANTS, 40)
    private val butter = deal("5", "Sviestas ŠEIMININKĖS", Category.DAIRY_EGGS, 15)
    private val butter2 = deal("6", "Sviestas ROKIŠKIO", Category.DAIRY_EGGS, 15)
    private val beer = deal("7", "Alus ŠVYTURYS", Category.DRINKS, 25)
    private val all = listOf(milk, milk2, shampoo, flowers, butter, butter2, beer)

    @Test
    fun likedCategoriesComeFirstAndHiddenOnesDisappear() {
        val prefs = Preferences(
            categoryChoices = mapOf(
                Category.DAIRY_EGGS to CategoryChoice.LIKE,
                Category.COSMETICS to CategoryChoice.LIKE,
                Category.PLANTS to CategoryChoice.HIDE,
            ),
        )
        val forYou = Ranker.forYou(all, prefs).map { it.deal.id }.toSet()
        assertEquals(setOf("1", "2", "3", "5", "6"), forYou)
        assertNull(Ranker.score(flowers, prefs))
        assertFalse(Ranker.rankAll(all, prefs).any { it.deal.id == "4" })
    }

    @Test
    fun keywordsShowAndHide() {
        val prefs = Preferences(likeKeywords = listOf("pieno"), hideKeywords = listOf("alus"))
        val forYou = Ranker.forYou(all, prefs).map { it.deal.id }
        assertTrue("1" in forYou && "2" in forYou)
        assertNull(Ranker.score(beer, prefs))
        assertEquals(Reason.Keyword("pieno"), Ranker.score(milk, prefs)!!.reason)
    }

    @Test
    fun likingADealRaisesSimilarDeals() {
        val start = Preferences()
        assertFalse(Ranker.forYou(all, start).any { it.deal.id == "6" })

        val learned = Ranker.toggleLike(start, butter)
        assertTrue(learned.isLiked(butter))
        val before = Ranker.score(butter2, start)!!.score
        val after = Ranker.score(butter2, learned)!!.score
        assertTrue("liking 'Sviestas' should raise another 'Sviestas' ($before → $after)", after > before)
        // Only its place in the lists changes; "For you" holds just the liked one.
        assertEquals(listOf("5", "6"), Ranker.rankAll(all, learned).take(2).map { it.deal.id })
        assertEquals(listOf("5"), Ranker.forYou(all, learned).map { it.deal.id })
    }

    @Test
    fun aLikeBringsNothingElseIntoForYou() {
        val oil = deal("20", "Alyvuogių aliejui CRETAN HARVEST", Category.PANTRY, 50, "Įvairių rūšių")
        val deals = listOf(
            oil,
            deal("21", "Ypač grynas alyvuogių aliejus SPARTA GROVES", Category.PANTRY, 30),
            deal("22", "Alyvuogės ITLV", Category.PANTRY, 50),
            deal("23", "Saulėgrąžų aliejui NATURA", Category.PANTRY, 50),
            deal("24", "MALSENA kvietiniai miltai 550 D", Category.PANTRY, 29),
        )
        fun forYou(prefs: Preferences) = Ranker.forYou(deals, prefs).map { it.deal.id }.toSet()
        var prefs = Ranker.toggleLike(Preferences(), oil)
        assertEquals(setOf("IKI:alyvuogiu aliejui cretan harvest"), prefs.likedProducts)
        assertEquals(setOf("20"), forYou(prefs))
        // Not even after many likes in that category.
        listOf("Druska", "Cukrus", "Ryžiai", "Makaronai", "Actas").forEachIndexed { i, title ->
            prefs = Ranker.toggleLike(prefs, deal("p$i", title, Category.PANTRY))
        }
        assertEquals(setOf("20"), forYou(prefs))
        // The rest can still be found and rated; choosing the category or a word brings it in.
        assertEquals(deals.size, Ranker.rankAll(deals, prefs).size)
        assertEquals(deals.size, forYou(prefs.copy(categoryChoices = mapOf(Category.PANTRY to CategoryChoice.LIKE))).size)
        assertEquals(setOf("20", "21", "23"), forYou(prefs.copy(likeKeywords = listOf("aliejus"))))
    }

    @Test
    fun dislikingHidesTheDealAndLowersItsCategory() {
        val prefs = Ranker.toggleDislike(Preferences(), flowers)
        assertNull(Ranker.score(flowers, prefs))
        val other = deal("8", "Vazoninės gėlės", Category.PLANTS, 40)
        assertTrue(Ranker.score(other, prefs)!!.score < Ranker.score(other, Preferences())!!.score)
    }

    @Test
    fun oneDislikeDoesNotEmptyALikedCategory() {
        val liked = Preferences(categoryChoices = mapOf(Category.DAIRY_EGGS to CategoryChoice.LIKE))
        val lowDiscountMilk = deal("9", "Pienas ŽEMAITIJOS", Category.DAIRY_EGGS, null)
        assertTrue(Ranker.forYou(listOf(lowDiscountMilk), liked).isNotEmpty())
        var prefs = liked
        repeat(3) { i -> prefs = Ranker.toggleDislike(prefs, milk.copy(id = "d$i", title = "Pienas DVARO $i")) }
        assertEquals(listOf("9"), Ranker.forYou(listOf(lowDiscountMilk), prefs).map { it.deal.id })
        // ...but it now ranks below an untouched liked-category deal.
        assertTrue(Ranker.score(lowDiscountMilk, prefs)!!.score <= Ranker.score(shampoo.copy(category = Category.DAIRY_EGGS), prefs)!!.score)
    }

    @Test
    fun togglingTwiceUndoesTheLearning() {
        val start = Preferences(learnedStems = mapOf("pien" to 1.5))
        val back = Ranker.toggleLike(Ranker.toggleLike(start, milk), milk)
        assertEquals(start.learnedStems, back.learnedStems)
        assertEquals(start.learnedCategories, back.learnedCategories)
        assertTrue(back.likedProducts.isEmpty())

        val back2 = Ranker.toggleDislike(Ranker.toggleDislike(start, milk), milk)
        assertEquals(start.learnedStems, back2.learnedStems)
        assertTrue(back2.dislikedProducts.isEmpty())
    }

    @Test
    fun likeAfterDislikeMovesTheDeal() {
        val disliked = Ranker.toggleDislike(Preferences(), milk)
        val liked = Ranker.toggleLike(disliked, milk)
        assertTrue(liked.isLiked(milk))
        assertFalse(liked.isDisliked(milk))
        assertNotNull(Ranker.score(milk, liked))
    }

    @Test
    fun likedDealStaysVisibleEvenInHiddenCategory() {
        val prefs = Ranker.toggleLike(Preferences(), flowers)
            .copy(categoryChoices = mapOf(Category.PLANTS to CategoryChoice.HIDE))
        assertNotNull(Ranker.score(flowers, prefs))
    }

    @Test
    fun learningIsBounded() {
        var prefs = Preferences()
        repeat(50) { i -> prefs = Ranker.toggleLike(prefs, milk.copy(id = "m$i", title = "Pienas DVARO $i")) }
        assertTrue(prefs.learnedCategories.getValue(Category.DAIRY_EGGS) <= 3.0)
        assertTrue(prefs.learnedStems.values.all { it <= 6.0 })
    }

    @Test
    fun biggerDiscountRanksHigherWhenAllElseIsEqual() {
        val prefs = Preferences(categoryChoices = mapOf(Category.DAIRY_EGGS to CategoryChoice.LIKE))
        val ranked = Ranker.rankAll(listOf(milk2, milk), prefs).map { it.deal.id }
        assertEquals(listOf("1", "2"), ranked)
    }

    @Test
    fun dislikingSeveralDealsAtOnceMatchesDislikingThemOneByOne() {
        val prefs = Preferences(likedProducts = setOf(shampoo.productKey))
        val bulk = Ranker.dislikeAll(prefs, listOf(beer, flowers))
        val oneByOne = Ranker.toggleDislike(Ranker.toggleDislike(prefs, beer), flowers)
        assertEquals(oneByOne, bulk)
        assertEquals(setOf(beer.productKey, flowers.productKey), bulk.dislikedProducts)
        assertFalse(Ranker.rankAll(all, bulk).any { it.deal.id == "7" || it.deal.id == "4" })
        // Already disliked deals are not toggled back.
        assertEquals(bulk, Ranker.dislikeAll(bulk, listOf(beer)))
    }

    @Test
    fun likingSeveralDealsAtOnceAddsThemAllToMyList() {
        val bulk = Ranker.likeAll(Preferences(), listOf(milk, butter))
        assertEquals(setOf(milk.productKey, butter.productKey), bulk.likedProducts)
        assertEquals(bulk, Ranker.likeAll(bulk, listOf(milk)))
    }

    @Test
    fun rateBelongsToTheProductNotToTheWeeklyOffer() {
        val nextWeek = milk.copy(id = "99", title = "PIENAS Dvaro", details = "1 l, 1,29 Eur/l", discountPercent = 10)
        val liked = Ranker.toggleLike(Preferences(), milk).pruneIds(setOf("99"))
        assertTrue(liked.isLiked(nextWeek))
        val disliked = Ranker.toggleDislike(Preferences(), milk).pruneIds(setOf("99"))
        assertNull(Ranker.score(nextWeek, disliked))
        // A different product, or the same name in the other store, is rated on its own.
        assertFalse(liked.isRated(milk2))
        assertFalse(liked.isRated(nextWeek.copy(store = Store.MAXIMA)))
    }

    @Test
    fun selectingTwoOffersOfOneProductRatesItOnce() {
        val twin = milk.copy(id = "98")
        assertEquals(Ranker.toggleLike(Preferences(), milk), Ranker.likeAll(Preferences(), listOf(milk, twin)))
        assertEquals(Ranker.toggleDislike(Preferences(), milk), Ranker.dislikeAll(Preferences(), listOf(milk, twin)))
    }
}
