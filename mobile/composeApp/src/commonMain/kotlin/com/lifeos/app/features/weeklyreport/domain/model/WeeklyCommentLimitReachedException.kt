package com.lifeos.app.features.weeklyreport.domain.model

/** The user got all of today's report comments (the backend's own daily limit, not the AI provider's quota). */
class WeeklyCommentLimitReachedException(cause: Throwable? = null) :
    Exception("Daily weekly report comment limit reached.", cause)
