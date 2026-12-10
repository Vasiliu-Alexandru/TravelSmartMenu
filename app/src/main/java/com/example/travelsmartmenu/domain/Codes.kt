package com.example.travelsmartmenu.domain

/** Flavour dimensions used for dish profiles, the taste profile and the score. Values are 0..5. */
enum class Flavour(val en: String, val ro: String, val zh: String) {
    SPICY("Spicy", "Picant", "辣"),
    NUMBING("Numbing", "Amorțitor", "麻"),
    SOUR("Sour", "Acru", "酸"),
    SWEET("Sweet", "Dulce", "甜"),
    SALTY("Salty", "Sărat", "咸"),
    UMAMI("Savoury", "Umami", "鲜"),
    BITTER("Bitter", "Amar", "苦"),
    SMOKY("Smoky / wok-charred", "Afumat", "镬气"),
    RICH("Rich / oily", "Gras / bogat", "油"),
    PUNGENT("Garlicky / pungent", "Usturoi / iute", "蒜"),
    FERMENTED("Fermented / funky", "Fermentat", "发酵"),
}

/** EU-14 allergen groups. Dish data says what a dish USUALLY contains, never a guarantee. */
enum class Allergen(val en: String, val ro: String) {
    GLUTEN("Gluten (wheat)", "Gluten (grâu)"),
    CRUSTACEANS("Crustaceans", "Crustacee"),
    EGGS("Eggs", "Ouă"),
    FISH("Fish", "Pește"),
    PEANUTS("Peanuts", "Arahide"),
    SOY("Soy", "Soia"),
    MILK("Milk", "Lapte"),
    TREE_NUTS("Tree nuts", "Fructe cu coajă"),
    CELERY("Celery", "Țelină"),
    MUSTARD("Mustard", "Muștar"),
    SESAME("Sesame", "Susan"),
    SULPHITES("Sulphites", "Sulfiți"),
    LUPIN("Lupin", "Lupin"),
    MOLLUSCS("Molluscs", "Moluște"),
}

/** What a dish contains, for diet filters. */
enum class DietTag(val en: String, val ro: String) {
    PORK("Pork", "Porc"),
    BEEF("Beef", "Vită"),
    LAMB("Lamb", "Miel / oaie"),
    POULTRY("Poultry", "Pasăre"),
    FISH("Fish", "Pește"),
    SEAFOOD("Seafood", "Fructe de mare"),
    OFFAL("Offal", "Organe"),
    OTHER_MEAT("Other meat", "Altă carne"),
    ALCOHOL("Alcohol", "Alcool");

    val isAnimal: Boolean get() = this != ALCOHOL
}

enum class DishCategory(val en: String, val ro: String) {
    COLD("Cold dish", "Aperitiv rece"),
    MEAT("Meat", "Carne"),
    POULTRY("Poultry", "Pasăre"),
    SEAFOOD("Fish & seafood", "Pește și fructe de mare"),
    VEGETABLE("Vegetables", "Legume"),
    TOFU("Tofu", "Tofu"),
    SOUP("Soup", "Supă"),
    NOODLES("Noodles", "Tăiței"),
    RICE("Rice", "Orez"),
    DUMPLINGS("Dumplings & buns", "Găluște"),
    BREAD("Breads & pancakes", "Pâini și clătite"),
    SNACK("Snack", "Gustare"),
    DESSERT("Dessert", "Desert"),
    HOTPOT("Hotpot & pots", "Hotpot"),
    BBQ("Barbecue", "Grătar"),
    DRINK("Drink", "Băutură"),
    WESTERN("Western", "Occidental");

    companion object {
        fun of(code: String?): DishCategory? = entries.firstOrNull { it.name == code }
    }
}

enum class PartKind { METHOD, FLAVOUR, INGREDIENT, CUT, FORM, STYLE, REGION, HEADER }

/** A flavour profile: 0..5 per flavour, missing = 0. */
data class FlavourProfile(val values: Map<Flavour, Int>) {
    operator fun get(f: Flavour): Int = values[f] ?: 0
    val isEmpty: Boolean get() = values.values.all { it == 0 }

    /** The flavours that differ most from [other] (e.g. a regional version vs the usual dish), biggest first. */
    fun changesFrom(other: FlavourProfile, max: Int = 2, min: Int = 1): List<Pair<Flavour, Int>> =
        Flavour.entries.map { it to this[it] - other[it] }
            .filter { kotlin.math.abs(it.second) >= min }
            .sortedByDescending { kotlin.math.abs(it.second) }
            .take(max)

    /** Strongest flavours first, for short labels like "Spicy · Numbing · Rich". */
    fun dominant(limit: Int = 3, min: Int = 2): List<Flavour> =
        values.filter { it.value >= min }.entries.sortedByDescending { it.value }.take(limit).map { it.key }

    companion object {
        val EMPTY = FlavourProfile(emptyMap())

        /** Parses "SPICY=4,NUMBING=3". Unknown names are ignored. */
        fun parse(text: String?): FlavourProfile {
            if (text.isNullOrBlank()) return EMPTY
            val map = mutableMapOf<Flavour, Int>()
            for (item in text.split(',')) {
                val (key, value) = item.split('=').takeIf { it.size == 2 } ?: continue
                val flavour = Flavour.entries.firstOrNull { it.name == key.trim() } ?: continue
                map[flavour] = value.trim().toIntOrNull()?.coerceIn(0, 5) ?: continue
            }
            return FlavourProfile(map)
        }

        /** Adds contributions (e.g. from name parts), capping each flavour at 5. */
        fun sum(profiles: List<FlavourProfile>): FlavourProfile {
            val map = mutableMapOf<Flavour, Int>()
            for (p in profiles) for ((f, v) in p.values) map[f] = ((map[f] ?: 0) + v).coerceAtMost(5)
            return FlavourProfile(map)
        }
    }
}

inline fun <reified E : Enum<E>> parseCodes(text: String?): Set<E> {
    if (text.isNullOrBlank()) return emptySet()
    val byName = enumValues<E>().associateBy { it.name }
    return text.split(',').mapNotNull { byName[it.trim()] }.toSet()
}
