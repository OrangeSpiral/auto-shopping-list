package com.autoshoplist.prefs

import com.autoshoplist.data.Category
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
    /** Deal ids given a thumbs up (they also make up "My list"). */
    val likedIds: Set<String> = emptySet(),
    /** Deal ids given a thumbs down (hidden everywhere). */
    val dislikedIds: Set<String> = emptySet(),
    /** Deal ids ticked off in "My list" while shopping. */
    val checkedIds: Set<String> = emptySet(),
    val notificationsEnabled: Boolean = true,
) {
    fun choiceFor(category: Category): CategoryChoice = categoryChoices[category] ?: CategoryChoice.NEUTRAL

    /** Drops remembered deal ids that are no longer in the current offers, so the file stays small. */
    fun pruneIds(currentIds: Set<String>): Preferences = copy(
        likedIds = likedIds.intersect(currentIds),
        dislikedIds = dislikedIds.intersect(currentIds),
        checkedIds = checkedIds.intersect(currentIds),
    )

    fun toJson(): JSONObject = JSONObject().apply {
        put("version", 1)
        put("onboarded", onboarded)
        put("notificationsEnabled", notificationsEnabled)
        put("categoryChoices", JSONObject().apply { categoryChoices.forEach { (c, v) -> put(c.name, v.name) } })
        put("likeKeywords", JSONArray(likeKeywords))
        put("hideKeywords", JSONArray(hideKeywords))
        put("learnedCategories", JSONObject().apply { learnedCategories.forEach { (c, v) -> put(c.name, v) } })
        put("learnedStems", JSONObject().apply { learnedStems.forEach { (s, v) -> put(s, v) } })
        put("likedIds", JSONArray(likedIds.toList()))
        put("dislikedIds", JSONArray(dislikedIds.toList()))
        put("checkedIds", JSONArray(checkedIds.toList()))
    }

    companion object {
        fun fromJson(o: JSONObject): Preferences = Preferences(
            onboarded = o.optBoolean("onboarded", false),
            notificationsEnabled = o.optBoolean("notificationsEnabled", true),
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
            likedIds = o.optJSONArray("likedIds").strings().toSet(),
            dislikedIds = o.optJSONArray("dislikedIds").strings().toSet(),
            checkedIds = o.optJSONArray("checkedIds").strings().toSet(),
        )

        private fun JSONArray?.strings(): List<String> =
            if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it).takeIf(String::isNotBlank) }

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
