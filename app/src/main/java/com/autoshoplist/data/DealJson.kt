package com.autoshoplist.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Saves deals to and from JSON for the on-device cache. */
object DealJson {

    fun toJson(deal: Deal): JSONObject = JSONObject().apply {
        put("id", deal.id)
        put("store", deal.store.name)
        put("title", deal.title)
        put("details", deal.details)
        put("category", deal.category.name)
        deal.price?.let { put("price", it) }
        deal.oldPrice?.let { put("oldPrice", it) }
        deal.discountPercent?.let { put("discountPercent", it) }
        deal.offerLabel?.let { put("offerLabel", it) }
        deal.unitPrice?.let { put("unitPrice", it) }
        deal.imageUrl?.let { put("imageUrl", it) }
        deal.url?.let { put("url", it) }
        deal.validFrom?.let { put("validFrom", it.toString()) }
        deal.validTo?.let { put("validTo", it.toString()) }
        deal.pigintuvas?.let { put("pigintuvas", it) }
    }

    fun fromJson(o: JSONObject): Deal? = runCatching {
        Deal(
            id = o.getString("id"),
            store = Store.valueOf(o.getString("store")),
            title = o.getString("title"),
            details = o.optString("details"),
            category = runCatching { Category.valueOf(o.optString("category")) }.getOrDefault(Category.OTHER),
            price = o.optDoubleOrNull("price"),
            oldPrice = o.optDoubleOrNull("oldPrice"),
            discountPercent = if (o.has("discountPercent")) o.getInt("discountPercent") else null,
            offerLabel = o.optStringOrNull("offerLabel"),
            unitPrice = o.optStringOrNull("unitPrice"),
            imageUrl = o.optStringOrNull("imageUrl"),
            url = o.optStringOrNull("url"),
            validFrom = o.optStringOrNull("validFrom")?.let(LocalDate::parse),
            validTo = o.optStringOrNull("validTo")?.let(LocalDate::parse),
            pigintuvas = o.optStringOrNull("pigintuvas"),
        )
    }.getOrNull()

    fun listToJson(deals: List<Deal>): JSONArray = JSONArray().apply { deals.forEach { put(toJson(it)) } }

    fun listFromJson(array: JSONArray?): List<Deal> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { i -> array.optJSONObject(i)?.let(::fromJson) }
    }

    private fun JSONObject.optDoubleOrNull(key: String): Double? = if (has(key)) optDouble(key).takeUnless { it.isNaN() } else null
    private fun JSONObject.optStringOrNull(key: String): String? = if (has(key) && !isNull(key)) optString(key) else null
}
