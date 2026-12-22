package com.autoshoplist.prefs

import com.autoshoplist.data.Deal

/** Why a deal is shown; the screens put it into words. */
sealed interface Reason {
    data class Keyword(val word: String) : Reason
    data object LikedCategory : Reason
    data object SimilarToLiked : Reason
    data object OftenLikedCategory : Reason
    data object OnList : Reason
}

data class ScoredDeal(val deal: Deal, val score: Double, val reason: Reason?)

/**
 * Decides how interesting each deal is for the user and learns from thumbs up / thumbs down.
 *
 * Score parts:
 *  - category the user likes: +3 (hidden categories are left out)
 *  - a "always show" keyword matches: +5 (a "never show" keyword leaves the deal out)
 *  - learned category weight: −3…+3
 *  - learned word weights (brands, product names): −6…+6 in total
 *  - discount size: up to +2.5
 * Deals scoring at least [FOR_YOU_THRESHOLD] appear in "For you". Deals in a liked category or
 * matching a keyword always do, unless the user gave that product a thumbs down.
 * Thumbs belong to the product, so they still count when it returns with another discount.
 * Deals that are left out are never suggested, but [everything] still has them.
 */
object Ranker {

    const val FOR_YOU_THRESHOLD = 3.0
    const val CATEGORY_LIKE_BONUS = 3.0
    const val KEYWORD_BONUS = 5.0
    const val LIKED_BONUS = 100.0
    private const val HIDDEN_PENALTY = 50.0
    private const val DISLIKED_PENALTY = 100.0

    private const val CATEGORY_STEP = 0.6
    private const val STEM_STEP = 2.0
    private const val CATEGORY_LIMIT = 3.0
    private const val STEM_LIMIT = 6.0
    private const val STEM_TOTAL_LIMIT = 6.0

    private val stemCache = java.util.concurrent.ConcurrentHashMap<String, Set<String>>()

    fun stemsOf(deal: Deal): Set<String> {
        val text = deal.title + " " + deal.details
        if (stemCache.size > 5_000) stemCache.clear()
        return stemCache.getOrPut(text) { TextNorm.stems(text) }
    }

    /** Null means the deal must not be suggested. */
    fun score(deal: Deal, prefs: Preferences): ScoredDeal? =
        if (prefs.isDisliked(deal) || isHidden(deal, prefs)) null else rate(deal, prefs)

    /** In a hidden category or matching a "never show" keyword; a thumbs up is stronger than both. */
    private fun isHidden(deal: Deal, prefs: Preferences): Boolean {
        if (prefs.isLiked(deal)) return false
        if (prefs.choiceFor(deal.category) == CategoryChoice.HIDE) return true
        val stems = stemsOf(deal)
        return prefs.hideKeywords.any { TextNorm.matches(it, stems) }
    }

    private fun rate(deal: Deal, prefs: Preferences): ScoredDeal {
        val choice = prefs.choiceFor(deal.category)
        val stems = stemsOf(deal)
        val liked = prefs.isLiked(deal)

        var score = 0.0
        var reason: Reason? = null

        val keyword = prefs.likeKeywords.firstOrNull { TextNorm.matches(it, stems) }
        if (keyword != null) {
            score += KEYWORD_BONUS
            reason = Reason.Keyword(keyword)
        }
        if (choice == CategoryChoice.LIKE) {
            score += CATEGORY_LIKE_BONUS
            if (reason == null) reason = Reason.LikedCategory
        }

        val learnedCategory = prefs.learnedCategories[deal.category] ?: 0.0
        score += learnedCategory

        var stemScore = 0.0
        var bestStem: Pair<String, Double>? = null
        for (s in stems) {
            val w = prefs.learnedStems[s] ?: continue
            stemScore += w
            if (w > 0 && (bestStem == null || w > bestStem.second)) bestStem = s to w
        }
        stemScore = stemScore.coerceIn(-STEM_TOTAL_LIMIT, STEM_TOTAL_LIMIT)
        score += stemScore
        if (reason == null && bestStem != null && stemScore >= 1.0) reason = Reason.SimilarToLiked
        if (reason == null && learnedCategory >= 1.0) reason = Reason.OftenLikedCategory

        score += discountBonus(deal)
        // What the user chose explicitly (a liked category or keyword) always stays in "For you";
        // learning only changes the order there. A single 👎 removes just that one product.
        if (keyword != null || choice == CategoryChoice.LIKE) score = maxOf(score, FOR_YOU_THRESHOLD)
        if (liked) {
            score += LIKED_BONUS
            reason = Reason.OnList
        }
        return ScoredDeal(deal, score, reason)
    }

    private fun discountBonus(deal: Deal): Double {
        val pct = deal.effectiveDiscount ?: if (deal.offerLabel?.contains("+") == true) 50 else 0
        return (pct / 20.0).coerceIn(0.0, 2.5)
    }

    private val bestFirst = compareByDescending<ScoredDeal> { it.score }.thenBy { it.deal.title }

    /** All deals that may be suggested, best first. */
    fun rankAll(deals: List<Deal>, prefs: Preferences): List<ScoredDeal> =
        deals.mapNotNull { score(it, prefs) }.sortedWith(bestFirst)

    /** Every deal, best first; hidden ones come after the rest and disliked ones last. */
    fun everything(deals: List<Deal>, prefs: Preferences): List<ScoredDeal> =
        deals.map { deal ->
            val penalty = when {
                prefs.isDisliked(deal) -> DISLIKED_PENALTY
                isHidden(deal, prefs) -> HIDDEN_PENALTY
                else -> 0.0
            }
            val rated = rate(deal, prefs)
            if (penalty == 0.0) rated else rated.copy(score = rated.score - penalty, reason = null)
        }.sortedWith(bestFirst)

    /** The personal list: deals that clear the threshold. */
    fun forYou(deals: List<Deal>, prefs: Preferences): List<ScoredDeal> =
        rankAll(deals, prefs).filter { it.score >= FOR_YOU_THRESHOLD }

    /** Thumbs up. Pressing it again undoes it. */
    fun toggleLike(prefs: Preferences, deal: Deal): Preferences =
        if (prefs.isLiked(deal)) {
            learn(prefs, deal, -1.0).copy(likedProducts = prefs.likedProducts - deal.productKey, checkedIds = prefs.checkedIds - deal.id)
        } else {
            val base = if (prefs.isDisliked(deal)) learn(prefs, deal, +1.0) else prefs
            learn(base, deal, +1.0).copy(
                likedProducts = prefs.likedProducts + deal.productKey,
                dislikedProducts = prefs.dislikedProducts - deal.productKey,
            )
        }

    /** Thumbs down: stops suggesting the deal and lowers similar ones. Pressing it again undoes it. */
    fun toggleDislike(prefs: Preferences, deal: Deal): Preferences =
        if (prefs.isDisliked(deal)) {
            learn(prefs, deal, +1.0).copy(dislikedProducts = prefs.dislikedProducts - deal.productKey)
        } else {
            val base = if (prefs.isLiked(deal)) learn(prefs, deal, -1.0) else prefs
            learn(base, deal, -1.0).copy(
                dislikedProducts = prefs.dislikedProducts + deal.productKey,
                likedProducts = prefs.likedProducts - deal.productKey,
                checkedIds = prefs.checkedIds - deal.id,
            )
        }

    /** 👎 for several deals at once (deals already disliked are left as they are). */
    fun dislikeAll(prefs: Preferences, deals: List<Deal>): Preferences =
        deals.filterNot(prefs::isDisliked).distinctBy { it.productKey }.fold(prefs) { p, deal -> toggleDislike(p, deal) }

    /** 👍 for several deals at once (deals already liked are left as they are). */
    fun likeAll(prefs: Preferences, deals: List<Deal>): Preferences =
        deals.filterNot(prefs::isLiked).distinctBy { it.productKey }.fold(prefs) { p, deal -> toggleLike(p, deal) }

    private fun learn(prefs: Preferences, deal: Deal, direction: Double): Preferences {
        val categories = prefs.learnedCategories.toMutableMap()
        val c = ((categories[deal.category] ?: 0.0) + direction * CATEGORY_STEP).coerceIn(-CATEGORY_LIMIT, CATEGORY_LIMIT)
        if (c == 0.0) categories.remove(deal.category) else categories[deal.category] = round(c)

        val stems = prefs.learnedStems.toMutableMap()
        for (s in stemsOf(deal)) {
            val v = ((stems[s] ?: 0.0) + direction * STEM_STEP).coerceIn(-STEM_LIMIT, STEM_LIMIT)
            if (round(v) == 0.0) stems.remove(s) else stems[s] = round(v)
        }
        return prefs.copy(learnedCategories = categories, learnedStems = stems)
    }

    private fun round(v: Double) = Math.round(v * 100) / 100.0
}
