package com.lifeos.app.features.travel.domain.model

/** A stay the user really has on the trip's itinerary. Fields that aren't known are blank. */
data class AccommodationInfo(
    val hotelName: String,
    val address: String,
    val checkInLabel: String,
    val checkOutLabel: String,
)
