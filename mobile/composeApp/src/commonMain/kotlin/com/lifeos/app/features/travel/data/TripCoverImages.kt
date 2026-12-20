package com.lifeos.app.features.travel.data

/**
 * Stock photos for a new trip's card. Purely decorative: a destination
 * without its own photo gets a general travel photo.
 */
internal object TripCoverImages {

    fun forCity(city: String): String = BY_CITY[city.trim()] ?: DEFAULT

    private const val DEFAULT = "https://images.unsplash.com/photo-1488646953014-85cb44e25828?w=1200"

    private val BY_CITY = mapOf(
        "Kyoto" to "https://images.unsplash.com/photo-1493976040374-85c8e12f0c0e?w=1200",
        "Paris" to "https://images.unsplash.com/photo-1502602898657-3e91760cbb34?w=1200",
    )
}
