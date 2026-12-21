package com.lifeos.app.features.travel.domain.model

/** The new dates are too short for the trip's program. Nothing was saved; the user has to agree to losing its last days. */
class TripProgramOutsideDatesException : Exception("The trip's program does not fit the new dates")
