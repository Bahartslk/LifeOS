package com.lifeos.app.features.home.presentation

/**
 * All Turkish UI copy for the Home Dashboard feature, centralized per the
 * pattern established by `features/auth/presentation/AuthStrings.kt` and
 * `core/designsystem/DesignSystemStrings.kt`. Fake *data values* (a task's
 * actual title, a trip's destination name) live in [FakeHomeDataSource][
 * com.lifeos.app.features.home.data.datasource.FakeHomeDataSource] instead —
 * this object holds only fixed screen chrome that exists regardless of what
 * data is loaded.
 */
internal object HomeStrings {

    // Greeting — home.png "Good morning, Bahar 👋"
    const val GREETING_MORNING = "Günaydın"
    const val GREETING_AFTERNOON = "İyi günler"
    const val GREETING_EVENING = "İyi akşamlar"
    const val GREETING_SUBTITLE = "Görevlerin ve seyahatlerin bir arada"
    const val SETTINGS_CONTENT_DESCRIPTION = "Ayarlar"
    const val AVATAR_CONTENT_DESCRIPTION = "Profil fotoğrafı"

    // Intelligent Hub — home.png "Your day at a glance."
    const val HUB_EYEBROW = "GÜNLÜK ÖZET"
    const val HUB_TITLE = "Gününe genel bakış."
    const val HUB_EMPTY = "Bugün için bekleyen görevin veya yaklaşan seyahatin yok."
    const val HUB_VIEW_TASKS = "Görevleri Görüntüle"
    const val HUB_VIEW_TRIP = "Seyahatleri Görüntüle"
    // Built from real Planner/Travel data (Iteration 4) — no PACKING/WEATHER
    // equivalent exists since neither backend has that data; see
    // HomeViewModel's highlight-building KDoc.
    fun hubTripHighlight(daysUntilStart: Int): String =
        if (daysUntilStart == 0) "Seyahatin bugün başlıyor" else "Seyahatin $daysUntilStart gün sonra başlıyor"
    fun hubTaskHighlight(count: Int): String = "Bugün tamamlanmamış $count görevin var"

    // Quick Actions — home.png "New Task / Create Trip / Ask AI / Notes"
    const val QUICK_ACTION_NEW_TASK = "Yeni Görev"
    const val QUICK_ACTION_CREATE_TRIP = "Seyahat Oluştur"
    const val QUICK_ACTION_ASK_AI = "AI Asistanına Sor"
    const val QUICK_ACTION_WEEKLY_REPORT = "Haftalık Rapor"

    // Overview — home.png "Overview" / "TASKS COMPLETED" / "PRODUCTIVITY SCORE"
    const val OVERVIEW_TITLE = "Genel Bakış"
    const val OVERVIEW_TASKS_COMPLETED_LABEL = "TAMAMLANAN GÖREVLER"
    const val OVERVIEW_COMPLETION_RATE_LABEL = "TAMAMLAMA ORANI"

    // Today's Priorities — home.png "Today's Priority" / "Manage All"
    const val PRIORITIES_TITLE = "Bugünün Öncelikleri"
    const val PRIORITIES_MANAGE_ALL = "Tümünü Yönet"
    const val PRIORITIES_EMPTY_TITLE = "Bugün için görevin yok"
    const val PRIORITIES_EMPTY_DESCRIPTION = "Harika gidiyor! Yeni bir görev eklemek ister misin?"
    const val PRIORITY_HIGH_LABEL = "YÜKSEK ÖNCELİK"

    // Today's Priorities — Task category labels (Planner integration; StatusChip expects uppercase Turkish)
    const val CATEGORY_WORK = "İŞ"
    const val CATEGORY_PERSONAL = "KİŞİSEL"
    const val CATEGORY_HEALTH = "SAĞLIK"
    const val CATEGORY_TRAVEL = "SEYAHAT"
    const val CATEGORY_FINANCE = "FİNANS"

    // Upcoming Journey — home.png "Your Next Adventure"
    const val JOURNEY_TITLE = "Sıradaki Maceran"
    const val JOURNEY_FLIGHT_LABEL = "UÇUŞ"
    const val JOURNEY_STAY_LABEL = "KONAKLAMA"
    const val JOURNEY_VIEW_TRIPS = "Seyahatleri Görüntüle"
    const val JOURNEY_EMPTY_TITLE = "Henüz planlanmış bir seyahatin yok"
    const val JOURNEY_EMPTY_DESCRIPTION = "Yapay zeka destekli seyahat planlayıcısıyla ilk seyahatini oluştur."
    fun journeyDaysRemainingLabel(days: Int): String = if (days == 0) "BUGÜN" else "$days GÜN KALDI"

    // Screen-level states
    const val LOAD_ERROR_MESSAGE = "Kontrol paneli yüklenemedi. Lütfen tekrar dene."
}
