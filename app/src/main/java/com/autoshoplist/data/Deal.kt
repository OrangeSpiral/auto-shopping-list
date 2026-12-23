package com.autoshoplist.data

import com.autoshoplist.prefs.TextNorm
import java.time.LocalDate

enum class Store(val label: String) {
    IKI("IKI"),
    MAXIMA("MAXIMA"),
}

/** Store-independent product groups. Both stores' own categories are mapped onto these. */
enum class Category(val label: String, val emoji: String) {
    FRUIT_VEG("Vaisiai ir daržovės", "🥦"),
    DAIRY_EGGS("Pieno produktai ir kiaušiniai", "🥛"),
    MEAT("Mėsa", "🥩"),
    FISH("Žuvis ir kulinarija", "🐟"),
    BAKERY("Duona ir kepiniai", "🍞"),
    SWEETS("Saldumynai ir konditerija", "🍫"),
    FROZEN("Šaldytas maistas ir ledai", "🧊"),
    PANTRY("Bakalėja ir užkandžiai", "🥫"),
    DRINKS("Gėrimai, kava ir arbata", "🥤"),
    BABY("Kūdikiams ir vaikams", "🧸"),
    PETS("Gyvūnams", "🐾"),
    HOUSEHOLD("Namų ūkio prekės", "🧽"),
    COSMETICS("Kosmetika ir higiena", "🧴"),
    PLANTS("Gėlės ir augalai", "💐"),
    OTHER("Kitos prekės", "🛍️");

    companion object {
        /** IKI uses WordPress taxonomy slugs, e.g. "pieno-gaminiai-ir-kiausiniai". */
        fun fromIkiSlug(slug: String?): Category = when (slug) {
            "vaisiai-ir-darzoves" -> FRUIT_VEG
            "pieno-gaminiai-ir-kiausiniai" -> DAIRY_EGGS
            "sviezia-mesa-ir-jos-gaminiai" -> MEAT
            "zuvis-ir-kulinarija" -> FISH
            "duona-ir-jos-gaminiai" -> BAKERY
            "saldumynai-ir-konditerija" -> SWEETS
            "saldytas-maistas-ir-ledai" -> FROZEN
            "bakaleja" -> PANTRY
            "gerimai-kava-arbata" -> DRINKS
            "kudikiu-ir-vaiku-prekes" -> BABY
            "namu-ukio-ir-gyvunu-prekes" -> HOUSEHOLD
            "kosmetikos-ir-higienos-prekes" -> COSMETICS
            "augalai" -> PLANTS
            else -> OTHER
        }

        /** MAXIMA numbers its offer categories ("SG_CATEGORY_2" = dairy & eggs). */
        fun fromMaximaNumber(number: Int?): Category = when (number) {
            1 -> FRUIT_VEG
            2 -> DAIRY_EGGS
            3 -> MEAT
            4 -> FISH // Kulinarija (ready meals)
            5 -> SWEETS // Konditerija (cakes, pastries)
            6 -> BAKERY
            7 -> FROZEN
            8 -> SWEETS
            9 -> PANTRY
            10 -> PANTRY // Konservuotas maistas (canned food)
            11 -> DRINKS // Kava, kakava, arbata
            12 -> DRINKS
            13 -> BABY
            14 -> PETS
            15 -> COSMETICS
            16 -> HOUSEHOLD // Buitinė chemija
            17 -> OTHER // Pramonės prekės (non-food goods)
            18 -> PLANTS
            19 -> FISH
            else -> OTHER
        }
    }
}

data class Deal(
    /** Stable id, unique across stores, e.g. "iki-4112701". */
    val id: String,
    val store: Store,
    val title: String,
    val details: String = "",
    val category: Category = Category.OTHER,
    /** Price the customer pays, in euros, when the store shows one. */
    val price: Double? = null,
    val oldPrice: Double? = null,
    val discountPercent: Int? = null,
    /** Extra offer text such as "1+1", "2 vnt. už" or "Šį savaitgalį". */
    val offerLabel: String? = null,
    /** Unit price text such as "1 kg – 16,61 €". */
    val unitPrice: String? = null,
    val imageUrl: String? = null,
    val url: String? = null,
    val validFrom: LocalDate? = null,
    val validTo: LocalDate? = null,
    /**
     * IKI's extra offer for those who turn it on in the IKI app ("Pigintuvas"), as the store writes it: "5,99" or "-40%".
     * Not part of the price history, because it is not what everyone pays.
     */
    val pigintuvas: String? = null,
) {
    /** The discount as a percentage: the store's own number, or computed from the two prices. */
    val effectiveDiscount: Int?
        get() = discountPercent ?: run {
            val p = price ?: return null
            val old = oldPrice ?: return null
            if (old <= 0.0 || p >= old) null else Math.round((1 - p / old) * 100).toInt()
        }

    /**
     * Identifies the product rather than this week's offer: the store plus the product name, ignoring
     * capitals, accents and punctuation. The stores give every new offer a new [id], and the details can
     * hold prices and dates, so neither can be used to recognise the same product next week.
     */
    val productKey: String by lazy {
        val name = TextNorm.normalize(title)
        if (name.isEmpty()) id else "${store.name}:$name"
    }

    val packSize: PackSize by lazy { PackSize.of(this) }

    val followed: Followed get() = if (price != null) Followed.PRICE else Followed.DISCOUNT

    /** The number whose history is kept: the price or, without one, the percentage off. */
    val followedValue: Double? get() = price ?: discountPercent?.takeIf { it > 0 }?.toDouble()

    /** Like [productKey], but every size apart; the key for [PriceHistory]. See [priceKeyOf]. */
    val priceKey: String? by lazy { priceKeyOf(this) }

    fun isActiveOn(day: LocalDate): Boolean =
        (validTo == null || !day.isAfter(validTo)) && (validFrom == null || !day.isBefore(validFrom))
}
