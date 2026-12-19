package com.lifeos.app.features.profile.domain.model

/** The password entered to confirm an account deletion is wrong (backend: 403). Nothing was deleted. */
class IncorrectPasswordException : Exception("Incorrect password")

/** Too many attempts in a short time (backend: 429). */
class TooManyAttemptsException : Exception("Too many attempts")

/**
 * The backend answered, but with an error instead of the profile (e.g. 500,
 * or 503 while the server starts). Any other failure to load it means the
 * server couldn't be reached at all.
 */
class ProfileUnavailableException(cause: Throwable? = null) : Exception("Profile unavailable", cause)

/** The backend refused the time zone (400), e.g. a custom "GMT+03:00" id; sending it again won't help. */
class TimezoneRejectedException : Exception("Time zone rejected")
