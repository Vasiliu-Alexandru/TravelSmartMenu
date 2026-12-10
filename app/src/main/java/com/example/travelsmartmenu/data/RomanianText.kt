package com.example.travelsmartmenu.data

import org.json.JSONObject

/** Romanian dish text bundled in assets/ro.json. */
class RomanianText(
    val dishes: Map<String, DishText>,
    /** Name part term -> Romanian meaning. */
    val parts: Map<String, String>,
) {
    data class DishText(
        val name: String,
        val overview: String?,
        val history: String?,
        val ingredients: List<String>,
        /** "REGION#n" -> (title, description). */
        val variations: Map<String, Pair<String, String>>,
    )

    companion object {
        fun parse(json: String): RomanianText {
            val root = JSONObject(json)
            val dishes = root.getJSONObject("dishes")
            val dishMap = dishes.keys().asSequence().associateWith { zh ->
                val d = dishes.getJSONObject(zh)
                val v = d.optJSONObject("v")
                DishText(
                    name = d.getString("name"),
                    overview = d.optStringOrNull("o"),
                    history = d.optStringOrNull("h"),
                    ingredients = d.optStringOrNull("i")?.split(", ")?.filter { it.isNotBlank() }.orEmpty(),
                    variations = v?.keys()?.asSequence()?.associateWith { key ->
                        val pair = v.getJSONArray(key)
                        pair.getString(0) to pair.getString(1)
                    }.orEmpty(),
                )
            }
            val parts = root.getJSONObject("parts")
            return RomanianText(dishMap, parts.keys().asSequence().associateWith { parts.getString(it) })
        }

        private fun JSONObject.optStringOrNull(key: String): String? =
            if (isNull(key) || !has(key)) null else getString(key)
    }
}
