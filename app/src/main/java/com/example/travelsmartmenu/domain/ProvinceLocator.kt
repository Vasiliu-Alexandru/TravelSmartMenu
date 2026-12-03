package com.example.travelsmartmenu.domain

import kotlin.math.cos
import kotlin.math.hypot

/** Outline of one provincial-level region. Rings hold lon,lat pairs; holes use the even-odd rule. */
class ProvinceShape(
    val code: String,
    val labelLon: Float,
    val labelLat: Float,
    val rings: List<FloatArray>,
) {
    val minLon = rings.minOf { r -> (r.indices step 2).minOf { r[it] } }
    val maxLon = rings.maxOf { r -> (r.indices step 2).maxOf { r[it] } }
    val minLat = rings.minOf { r -> (1 until r.size step 2).minOf { r[it] } }
    val maxLat = rings.maxOf { r -> (1 until r.size step 2).maxOf { r[it] } }

    fun contains(lon: Double, lat: Double): Boolean {
        if (lon < minLon || lon > maxLon || lat < minLat || lat > maxLat) return false
        var inside = false
        for (ring in rings) {
            var j = ring.size - 2
            var i = 0
            while (i < ring.size) {
                val xi = ring[i]; val yi = ring[i + 1]
                val xj = ring[j]; val yj = ring[j + 1]
                if ((yi > lat) != (yj > lat) && lon < (xj - xi) * (lat - yi) / (yj - yi) + xi) inside = !inside
                j = i
                i += 2
            }
        }
        return inside
    }

    /** Rough distance in km from the point to the nearest outline vertex. */
    fun distanceKm(lon: Double, lat: Double): Double {
        val kmPerLon = 111.32 * cos(Math.toRadians(lat))
        var best = Double.MAX_VALUE
        for (ring in rings) {
            var i = 0
            while (i < ring.size) {
                val d = hypot((ring[i] - lon) * kmPerLon, (ring[i + 1] - lat) * 110.57)
                if (d < best) best = d
                i += 2
            }
        }
        return best
    }
}

/** Reads assets/provinces.json, written by tools/build_dishes_db.py in a fixed compact format. */
object ProvinceShapesParser {
    private val PROVINCE = Regex(
        """\{"code":"([A-Z]{2})","label":\[([-\d.]+),([-\d.]+)\],"rings":\[(\[.*?\])\]\}"""
    )

    fun parse(json: String): List<ProvinceShape> = PROVINCE.findAll(json).map { m ->
        val rings = m.groupValues[4]
            .removePrefix("[").removeSuffix("]")
            .split("],[")
            .map { ring -> ring.split(',').map(String::toFloat).toFloatArray() }
        ProvinceShape(m.groupValues[1], m.groupValues[2].toFloat(), m.groupValues[3].toFloat(), rings)
    }.toList()
}

/**
 * Finds which province (or Hong Kong / Macau / Taiwan) a GPS position is in, fully offline.
 * The bundled outlines are simplified (~2 km accuracy), so a position just off a simplified
 * coastline or border is given to the nearest region within [nearbyKm].
 */
class ProvinceLocator(val shapes: List<ProvinceShape>, private val nearbyKm: Double = 25.0) {

    fun locate(latitude: Double, longitude: Double): String? {
        shapes.firstOrNull { it.contains(longitude, latitude) }?.let { return it.code }
        val nearest = shapes
            .filter { longitude in it.minLon - 1.0..it.maxLon + 1.0 && latitude in it.minLat - 1.0..it.maxLat + 1.0 }
            .minByOrNull { it.distanceKm(longitude, latitude) }
        return nearest?.takeIf { it.distanceKm(longitude, latitude) <= nearbyKm }?.code
    }
}
