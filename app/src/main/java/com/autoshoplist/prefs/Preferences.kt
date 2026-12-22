package com.autoshoplist.prefs

import com.autoshoplist.data.Category
import com.autoshoplist.data.Deal
import org.json.JSONArray
import org.json.JSONObject

enum class CategoryChoice { LIKE, NEUTRAL, HIDE }

/** Everything the app has been told or has learned about what the user wants. */
data class Preferences(
    val onboarded: Boolean = false,
    val categoryChoices: Map<Category, CategoryChoice> = emptyMap(),
    /** Words that should always surface a deal, e.g. "pienas", "kava". */
    val likeKeywords: List<String> = emptyList(),
    /** Words that should always hide a deal, e.g. "gėlės". */
    val hideKeywords: List<String> = emptyList(),
    /** Learned from thumbs up/down: per category and per word stem. */
    val learnedCategories: Map<Category, Double> = emptyMap(),
    val learnedStems: Map<String, Double> = emptyMap(),
    /** Products ([Deal.productKey]) given a thumbs up; whichever are on offer make up "My list". */
    val likedProducts: Set<String> = emptySet(),
    /** Products given a thumbs down (never suggested, also in later weeks; still among all deals). */
    val dislikedProducts: Set<String> = emptySet(),
    /** Ratings from versions before 1.5.0, saved per deal id. [ratingsByProduct] turns them into products. */
    val oldLikedIds: Set<String> = emptySet(),
    val oldDislikedIds: Set<String> = emptySet(),
    /** Deal ids (this week's offers only) ticked off in "My list" while shopping. */
    val checkedIds: Set<String> = emptySet(),
    /** What the user typed onto "My list". */
    val ownItems: List<OwnItem> = emptyList(),
) {
    fun choiceFor(category: Category): CategoryChoice = categoryChoices[category] ?: CategoryChoice.NEUTRAL

    fun isLiked(deal: Deal): Boolean = deal.productKey in likedProducts
    fun isDisliked(deal: Deal): Boolean = deal.productKey in dislikedProducts
    fun isRated(deal: Deal): Boolean = isLiked(deal) || isDisliked(deal)

    /** Converts old per-deal ratings for which the deal is in [deals]; the rest are kept as they are. */
    fun ratingsByProduct(deals: List<Deal>): Preferences {
        if (oldLikedIds.isEmpty() && oldDislikedIds.isEmpty()) return this
        val liked = deals.filter { it.id in oldLikedIds }
        val disliked = deals.filter { it.id in oldDislikedIds }
        // If two deals with the same name were rated differently, the thumbs up wins so nothing liked is hidden.
        val newLiked = likedProducts + liked.map { it.productKey }
        return copy(
            likedProducts = newLiked,
            dislikedProducts = dislikedProducts + disliked.map { it.productKey } - newLiked,
            oldLikedIds = oldLikedIds - liked.map { it.id }.toSet(),
            oldDislikedIds = oldDislikedIds - disliked.map { it.id }.toSet(),
        )
    }

    /** Drops ticks of offers that ended. Ratings are per product and are kept. */
    fun pruneIds(currentIds: Set<String>): Preferences = copy(checkedIds = checkedIds.intersect(currentIds))

    fun toJson(): JSONObject = JSONObject().apply {
        put("version", VERSION)
        put("onboarded", onboarded)
        put("categoryChoices", JSONObject().apply { categoryChoices.forEach { (c, v) -> put(c.name, v.name) } })
        put("likeKeywords", JSONArray(likeKeywords))
        put("hideKeywords", JSONArray(hideKeywords))
        put("learnedCategories", JSONObject().apply { learnedCategories.forEach { (c, v) -> put(c.name, v) } })
        put("learnedStems", JSONObject().apply { learnedStems.forEach { (s, v) -> put(s, v) } })
        put("likedProducts", JSONArray(likedProducts.toList()))
        put("dislikedProducts", JSONArray(dislikedProducts.toList()))
        put("likedIds", JSONArray(oldLikedIds.toList()))
        put("dislikedIds", JSONArray(oldDislikedIds.toList()))
        put("checkedIds", JSONArray(checkedIds.toList()))
        put("ownItems", JSONArray(ownItems.map { JSONObject().put("name", it.name).put("checked", it.checked) }))
    }

    companion object {
        /** 2: ratings are saved per product instead of per deal. */
        const val VERSION = 2

        fun fromJson(o: JSONObject): Preferences = Preferences(
            onboarded = o.optBoolean("onboarded", false),
            categoryChoices = o.optJSONObject("categoryChoices").entries { k, v ->
                val c = runCatching { Category.valueOf(k) }.getOrNull()
                val ch = runCatching { CategoryChoice.valueOf(v.toString()) }.getOrNull()
                if (c != null && ch != null) c to ch else null
            },
            likeKeywords = o.optJSONArray("likeKeywords").strings(),
            hideKeywords = o.optJSONArray("hideKeywords").strings(),
            learnedCategories = o.optJSONObject("learnedCategories").entries { k, v ->
                val c = runCatching { Category.valueOf(k) }.getOrNull()
                val d = (v as? Number)?.toDouble()
                if (c != null && d != null) c to d else null
            },
            learnedStems = o.optJSONObject("learnedStems").entries { k, v -> (v as? Number)?.toDouble()?.let { k to it } },
            likedProducts = o.optJSONArray("likedProducts").strings().toSet(),
            dislikedProducts = o.optJSONArray("dislikedProducts").strings().toSet(),
            oldLikedIds = o.optJSONArray("likedIds").strings().toSet(),
            oldDislikedIds = o.optJSONArray("dislikedIds").strings().toSet(),
            checkedIds = o.optJSONArray("checkedIds").strings().toSet(),
            ownItems = o.optJSONArray("ownItems").objects().mapNotNull { item ->
                item.optString("name").takeIf(String::isNotBlank)?.let { OwnItem(it, item.optBoolean("checked")) }
            }.distinctBy { it.name },
        )

        private fun JSONArray?.strings(): List<String> =
            if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it).takeIf(String::isNotBlank) }

        private fun JSONArray?.objects(): List<JSONObject> =
            if (this == null) emptyList() else (0 until length()).mapNotNull(::optJSONObject)

        private fun <K, V> JSONObject?.entries(map: (String, Any) -> Pair<K, V>?): Map<K, V> {
            if (this == null) return emptyMap()
            val out = LinkedHashMap<K, V>()
            for (key in keys()) {
                map(key, get(key))?.let { (k, v) -> out[k] = v }
            }
            return out
        }
    }
}
