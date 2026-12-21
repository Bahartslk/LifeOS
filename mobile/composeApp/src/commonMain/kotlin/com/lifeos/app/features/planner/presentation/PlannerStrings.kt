package com.lifeos.app.features.planner.presentation

/**
 * All Turkish UI copy for the Planner feature, centralized per the pattern
 * established by `AuthStrings`/`HomeStrings`/`TravelStrings`. Fake *data
 * values* (a task's actual title, due date) live in
 * [FakePlannerDataSource][com.lifeos.app.features.planner.data.datasource.FakePlannerDataSource]
 * instead.
 */
internal object PlannerStrings {

    // Header — planner.png "Ajandam"
    const val BRAND_NAME = "LifeOS"
    const val TITLE = "Ajandam"
    const val SUBTITLE = "Bugünkü ve yaklaşan görevlerin."
    const val SETTINGS_CONTENT_DESCRIPTION = "Ayarlar"

    // Today's Overview
    const val STAT_TOTAL_TASKS = "TOPLAM GÖREV"
    const val STAT_UPCOMING_EVENTS = "YAKLAŞAN ETKİNLİK"
    const val STAT_COMPLETED = "TAMAMLANAN"
    const val STAT_COMPLETION_RATE = "TAMAMLAMA ORANI"

    // Today's Productivity (TaskProgressIndicator)
    const val PROGRESS_LABEL = "Bugünkü İlerleme"
    fun progressCountLabel(completed: Int, total: Int): String = "$completed / $total"

    // Calendar Section
    const val CALENDAR_PREVIOUS_MONTH_DESCRIPTION = "Önceki ay"
    const val CALENDAR_NEXT_MONTH_DESCRIPTION = "Sonraki ay"

    // Today's Tasks — "Günlük Akış"
    const val TODAY_TASKS_TITLE = "Günlük Akış"
    const val TODAY_TASKS_EMPTY_TITLE = "Bugün için görevin yok"
    const val TODAY_TASKS_EMPTY_DESCRIPTION = "Bugünü boş geçir veya yeni bir görev ekle."
    const val STATUS_COMPLETED_LABEL = "Tamamlandı"
    const val PRIORITY_HIGH_LABEL = "Önemli"
    const val TASK_TOGGLE_CONTENT_DESCRIPTION = "Görev durumunu değiştir"
    const val DUE_DATE_NOW_SUFFIX = "Şimdi"

    // Overdue Tasks — unfinished tasks due before today (the dashboard's overdueTasks).
    const val OVERDUE_TASKS_TITLE = "Gecikmiş Görevler"
    const val OVERDUE_LABEL = "Gecikti"

    fun overdueDueDateLabel(dateLabel: String): String = "$OVERDUE_LABEL · $dateLabel"

    // Upcoming Tasks — "Yaklaşan Önemli Tarihler"
    const val UPCOMING_TASKS_TITLE = "Yaklaşan Önemli Tarihler"
    const val UPCOMING_TASKS_EMPTY_TITLE = "Yaklaşan önemli bir tarih yok"
    const val UPCOMING_TASKS_EMPTY_DESCRIPTION = "Yeni bir görev eklediğinde burada görünecek."

    // Quick Categories
    const val CATEGORIES_TITLE = "Hızlı Kategoriler"
    const val CATEGORY_ALL = "Tümü"
    const val CATEGORY_WORK = "İş"
    const val CATEGORY_PERSONAL = "Kişisel"
    const val CATEGORY_HEALTH = "Sağlık"
    const val CATEGORY_TRAVEL = "Seyahat"
    const val CATEGORY_FINANCE = "Finans"

    // Quick Actions
    const val QUICK_ACTIONS_TITLE = "Hızlı İşlemler"
    const val QUICK_ACTION_NEW_TASK = "Yeni Görev"
    const val QUICK_ACTION_VIEW_CALENDAR = "Takvim"

    // FAB
    const val FAB_NEW_TASK = "Yeni Görev"

    // Screen states
    const val LOAD_ERROR_MESSAGE = "Ajanda yüklenemedi. Lütfen tekrar dene."
    const val EMPTY_TITLE = "Henüz görevin yok"
    const val EMPTY_DESCRIPTION = "İlk görevini oluşturarak ajandanı planlamaya başla."

    // --- Task Search ---

    const val SEARCH_TITLE = "Görev Ara"
    const val SEARCH_PLACEHOLDER = "Görev ara"
    const val SEARCH_STATUS_COMPLETED = "Tamamlanan"
    const val SEARCH_STATUS_OVERDUE = "Geciken"
    const val SEARCH_ANY_CATEGORY = "Tüm kategoriler"
    const val SEARCH_ANY_PRIORITY = "Tüm öncelikler"
    const val SEARCH_CLEAR_FILTERS = "Filtreleri temizle"
    const val SEARCH_START_TITLE = "Görevlerinde ara"
    const val SEARCH_START_DESCRIPTION = "Başlıkta veya açıklamada geçen bir kelime yaz ya da filtre seç."
    const val SEARCH_EMPTY_TITLE = "Sonuç yok"
    const val SEARCH_EMPTY_DESCRIPTION = "Aramana uyan görev bulamadık. Başka bir kelime veya filtre dene."
    const val SEARCH_ERROR_MESSAGE = "Arama yapılamadı. Bağlantını kontrol edip tekrar dene."
    fun searchResultCount(count: Int): String = "$count görev bulundu"

    // --- Task Detail ---

    const val HEADER_TITLE = "Görev Detayı"
    const val BACK_CONTENT_DESCRIPTION = "Geri"

    // Task Info Card
    const val INFO_TITLE = "Görev Bilgileri"
    const val DESCRIPTION_LABEL = "Açıklama"
    const val DESCRIPTION_EMPTY = "Açıklama eklenmedi."
    const val DUE_DATE_LABEL = "Son Tarih"
    const val REMINDER_LABEL = "Hatırlatıcı"
    const val REMINDER_OFF = "Kapalı"
    const val TYPE_LABEL = "Tür"
    const val TIME_RANGE_LABEL = "Saat"
    const val LOCATION_LABEL = "Yer"
    const val STATUS_LABEL = "Durum"
    const val TASK_STATUS_TODO_LABEL = "Yapılacak"
    const val TASK_STATUS_IN_PROGRESS_LABEL = "Devam Ediyor"

    // Priority Section
    const val PRIORITY_TITLE = "Öncelik"
    const val TASK_PRIORITY_LOW_LABEL = "Düşük"
    const val TASK_PRIORITY_MEDIUM_LABEL = "Orta"
    const val TASK_PRIORITY_HIGH_LABEL = "Yüksek"

    // Task Category Section
    const val TASK_CATEGORY_TITLE = "Kategori"

    // Task Actions Section
    const val ACTION_MARK_COMPLETE = "Tamamlandı Olarak İşaretle"
    const val ACTION_MARK_INCOMPLETE = "Tamamlanmadı Olarak İşaretle"
    const val ACTION_DELETE = "Görevi Sil"
    const val ACTION_EDIT = "Düzenle"
    const val DELETE_CONFIRMATION_TITLE = "Görevi Sil"
    const val DELETE_CONFIRMATION_MESSAGE = "Bu görevi silmek istediğinden emin misin? Bu işlem geri alınamaz."
    const val DELETE_CONFIRMATION_CONFIRM = "Sil"
    const val DELETE_CONFIRMATION_DISMISS = "Vazgeç"

    // Screen states
    const val DETAIL_LOAD_ERROR_MESSAGE = "Görev yüklenemedi. Lütfen tekrar dene."
    const val DETAIL_EMPTY_TITLE = "Görev bulunamadı"
    const val DETAIL_EMPTY_DESCRIPTION = "Bu görev kaldırılmış veya artık mevcut değil."

    // --- Create Task ---

    const val CREATE_TASK_TITLE = "Yeni Görev"
    const val CREATE_TASK_SUBTITLE = "Yeni görevinin ayrıntılarını gir."
    const val EDIT_TASK_TITLE = "Görevi Düzenle"
    const val EDIT_TASK_SUBTITLE = "Değiştirmek istediğin alanları güncelle."
    const val EDIT_TIME_HINT = "Saat değiştirilebilir ama kaldırılamaz."

    // Task Title Field
    const val TITLE_FIELD_LABEL = "Görev Başlığı"
    const val TITLE_FIELD_PLACEHOLDER = "Örn. Sunum hazırlığı"
    const val TITLE_REQUIRED_ERROR = "Görev başlığı zorunludur."

    // Description Field
    const val DESCRIPTION_FIELD_PLACEHOLDER = "Görev hakkında kısa bir açıklama ekle..."

    // Due Date Field
    const val DUE_DATE_FIELD_PLACEHOLDER = "Örn. Yarın, 14:00"
    const val DUE_DATE_REQUIRED_ERROR = "Son tarih zorunludur."
    const val DUE_DATE_INVALID_FORMAT_ERROR = "Tarih anlaşılamadı. Örn: \"Yarın, 14:00\" veya \"12 Kasım\"."

    // Type (task / meeting)
    const val TASK_TYPE_TITLE = "Tür"
    const val TASK_TYPE_TASK = "Görev"
    const val TASK_TYPE_MEETING = "Toplantı"

    // Time
    const val TIME_LABEL = "Saat"
    const val TIME_PLACEHOLDER = "Saat seç"
    const val TIME_OPTIONAL_HINT = "İsteğe bağlı; toplantı ve hatırlatma için gerekli."
    const val TIME_PICKER_TITLE = "Saat seç"
    const val TIME_PICKER_CONFIRM = "Tamam"
    const val TIME_PICKER_DISMISS = "Vazgeç"
    const val TIME_CLEAR = "Saati kaldır"
    const val TIME_FIELD_CONTENT_DESCRIPTION = "Saat seç"
    const val MEETING_TIME_REQUIRED_ERROR = "Toplantı için saat seç."
    const val REMINDER_TIME_REQUIRED_ERROR = "Hatırlatma için saat seç."
    const val PAST_REMINDER_TITLE = "Hatırlatma zamanı geçmiş"
    const val PAST_REMINDER_MESSAGE =
        "Seçtiğin hatırlatma zamanı geçti, bu yüzden bildirim gelmeyebilir. Yine de kaydetmek istiyor musun?"
    const val PAST_REMINDER_CONFIRM = "Yine de kaydet"
    const val PAST_REMINDER_DISMISS = "Düzenle"

    // Duration
    const val DURATION_LABEL = "Süre"
    const val DURATION_NONE = "Yok"
    fun durationLabel(minutes: Int): String = when {
        minutes < 60 -> "$minutes dk"
        minutes % 60 == 0 -> "${minutes / 60} saat"
        else -> "${minutes / 60} sa ${minutes % 60} dk"
    }

    // Location
    const val LOCATION_PLACEHOLDER = "Örn. Ofis, toplantı odası 2 veya Zoom"

    // Reminder
    const val REMINDER_SUBTITLE = "Bildirim, seçilen saatten bu kadar önce gelir."
    const val REMINDER_NONE = "Yok"
    const val REMINDER_AT_TIME = "Zamanında"
    fun reminderOptionLabel(minutes: Int): String = when (minutes) {
        0 -> REMINDER_AT_TIME
        60 -> "1 saat"
        else -> "$minutes dk"
    }
    fun reminderDetailLabel(minutes: Int?): String = when (minutes) {
        null -> REMINDER_OFF
        0 -> REMINDER_AT_TIME
        60 -> "1 saat önce"
        else -> "$minutes dk önce"
    }

    // Meeting line on cards
    fun meetingLine(location: String?): String =
        if (location.isNullOrBlank()) TASK_TYPE_MEETING else "$TASK_TYPE_MEETING · $location"

    // Save Actions Section
    const val SAVE_ACTION = "Kaydet"
    const val CANCEL_ACTION = "İptal"
    const val CREATE_TASK_SAVE_ERROR_MESSAGE = "Görev kaydedilemedi. Lütfen tekrar dene."
    const val EDIT_TASK_SAVE_ERROR_MESSAGE = "Değişiklikler kaydedilemedi. Lütfen tekrar dene."
    const val EDIT_TASK_LOAD_ERROR_MESSAGE = "Görev düzenleme için yüklenemedi."

    // --- Planner Calendar ---

    const val CALENDAR_HEADER_TITLE = "Takvim"
    const val CALENDAR_LOAD_ERROR_MESSAGE = "Takvim yüklenemedi. Lütfen tekrar dene."

    // Calendar Grid / Day cells
    fun calendarDayContentDescription(day: Int, taskCount: Int, isToday: Boolean): String = buildString {
        append(day)
        if (isToday) append(", $CALENDAR_TODAY_LABEL")
        if (taskCount > 0) append(", ${calendarTaskCountLabel(taskCount)}")
    }
    const val CALENDAR_TODAY_LABEL = "bugün"
    fun calendarTaskCountLabel(count: Int): String = if (count == 1) "1 görev" else "$count görev"

    // Selected Day Agenda
    const val CALENDAR_AGENDA_EMPTY_TITLE = "Bu gün için görevin yok"
    const val CALENDAR_AGENDA_EMPTY_DESCRIPTION = "Farklı bir gün seç veya yeni bir görev oluştur."
}
