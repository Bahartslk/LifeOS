package com.lifeos.app.features.travel.domain.model

/** The user has generated all of today's trip plans (the backend's own daily limit, not the AI provider's quota). */
class TripPlanLimitReachedException(cause: Throwable? = null) : Exception("Daily trip plan limit reached.", cause)
