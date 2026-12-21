package com.lifeos.app.features.travel.presentation

import com.lifeos.app.features.travel.domain.model.TripCurrency
import com.lifeos.app.features.travel.domain.model.TripGenerationRequest

/**
 * All Turkish UI copy for the Travel feature — both Travel List and Travel
 * Detail — centralized per the pattern established by
 * `AuthStrings`/`HomeStrings`. Fake *data values* (a trip's actual
 * destination, dates) live in
 * [FakeTravelDataSource][com.lifeos.app.features.travel.data.datasource.FakeTravelDataSource]
 * instead.
 */
internal object TravelStrings {

    // Header — travel-list.png "World Journeys"
    const val TITLE = "Dünya Yolculukları"
    const val SUBTITLE = "Planladığın ve tamamladığın seyahatlerin."

    // Quick Statistics
    const val STAT_TOTAL_TRIPS = "TOPLAM SEYAHAT"
    const val STAT_COUNTRIES_VISITED = "ZİYARET EDİLEN ÜLKE"
    const val STAT_UPCOMING_TRIPS = "YAKLAŞAN SEYAHAT"

    // Upcoming Journeys — no visible section title, per travel-list.png
    const val AI_PLAN_BADGE = "AI ile planlandı"
    fun daysUntilLabel(days: Int): String = if (days == 0) "BUGÜN" else "$days GÜN SONRA"
    const val STATUS_PLANNED = "Planlandı"
    const val STATUS_ONGOING = "Devam ediyor"
    const val STATUS_CANCELLED = "İptal edildi"

    // Past Journeys
    const val PAST_SECTION_TITLE = "Anılar"
    const val COMPLETED_BADGE = "TAMAMLANDI"
    fun photoCountLabel(count: Int): String = "$count Fotoğraf"

    // FAB
    const val FAB_NEW_TRIP = "Yeni Seyahat"

    // Screen states
    const val LOAD_ERROR_MESSAGE = "Seyahatler yüklenemedi. Lütfen tekrar dene."
    const val EMPTY_TITLE = "Henüz seyahatin yok"
    const val EMPTY_DESCRIPTION = "İlk seyahatini oluşturarak yolculuğuna başla."

    // --- Travel Detail (travel-details.png) ---

    // Hero Section
    const val BACK_CONTENT_DESCRIPTION = "Geri"

    // AI Summary Card
    const val AI_SUMMARY_TITLE = "AI Plan Özeti"
    const val AI_SUGGESTION_NOTE = "Bu plan bir öneridir; rezervasyon yapılmadı. Saat, fiyat ve kuralları gitmeden kontrol et."

    // Timeline Section
    const val TIMELINE_TITLE = "Günlük Program"
    const val PERIOD_MORNING = "Sabah"
    const val PERIOD_AFTERNOON = "Öğleden Sonra"
    const val PERIOD_EVENING = "Akşam"
    const val EXPAND_DAY_DESCRIPTION = "Günü genişlet"
    const val COLLAPSE_DAY_DESCRIPTION = "Günü daralt"

    // Flight Section
    const val FLIGHT_TITLE = "Uçuş Bilgileri"
    const val FLIGHT_AIRLINE_LABEL = "Havayolu"
    const val FLIGHT_NUMBER_LABEL = "Uçuş Numarası"
    const val FLIGHT_DEPARTURE_LABEL = "Kalkış"
    const val FLIGHT_ARRIVAL_LABEL = "Varış"
    const val FLIGHT_TERMINAL_LABEL = "Terminal"
    const val FLIGHT_GATE_LABEL = "Kapı"
    const val FLIGHT_GATE_TBD = "Henüz belirlenmedi"

    // Hotel Section
    const val HOTEL_TITLE = "Konaklama"
    const val HOTEL_ADDRESS_LABEL = "Adres"
    const val HOTEL_CHECK_IN_LABEL = "Giriş"
    const val HOTEL_CHECK_OUT_LABEL = "Çıkış"

    // Budget Section
    const val BUDGET_TITLE = "Bütçe Dağılımı"
    const val BUDGET_TOTAL_LABEL = "Toplam bütçen"
    const val BUDGET_SUGGESTION_NOTE = "Girdiğin bütçe için AI'ın önerdiği dağılım. Gerçek fiyat veya harcama değildir."
    const val BUDGET_ACCOMMODATION_LABEL = "Konaklama"
    const val BUDGET_TRANSPORTATION_LABEL = "Ulaşım"
    const val BUDGET_FOOD_LABEL = "Yemek"
    const val BUDGET_ACTIVITIES_LABEL = "Aktiviteler"
    const val BUDGET_MISCELLANEOUS_LABEL = "Diğer"

    /** "60.000 ₺": Turkish thousands separators, symbol last. */
    fun moneyLabel(amount: Int, currency: TripCurrency): String {
        val grouped = amount.toString().reversed().chunked(3).joinToString(".").reversed()
        return "$grouped ${currency.symbol}"
    }

    // Packing Checklist Section
    const val PACKING_TITLE = "Paketleme Listesi"
    fun packingProgressLabel(checked: Int, total: Int): String = "$checked / $total"
    const val PACKING_NOT_SAVED_NOTE = "İşaretlerin yalnızca bu ekran açıkken kalır, kaydedilmez."

    // Travel Tasks Section (Planner integration — Task is Planner's, Travel only references it)
    const val TASKS_TITLE = "Seyahat Görevleri"

    // Screen states
    const val DETAIL_LOAD_ERROR_MESSAGE = "Seyahat detayı yüklenemedi. Lütfen tekrar dene."
    const val DETAIL_NO_PLAN = "Bu seyahat için kayıtlı bir plan yok."
    const val DETAIL_EMPTY_TITLE = "Seyahat bulunamadı"
    const val DETAIL_EMPTY_DESCRIPTION = "Bu seyahat kaldırılmış veya artık mevcut değil."

    // Edit and delete
    const val DETAIL_ACTION_EDIT = "Düzenle"
    const val DETAIL_ACTION_DELETE = "Seyahati Sil"
    const val DELETE_CONFIRMATION_TITLE = "Seyahati Sil"
    const val DELETE_CONFIRMATION_MESSAGE =
        "Seyahat, planı ve günlük programıyla birlikte silinir. Bu işlem geri alınamaz.\n\n" +
            "Bu seyahate bağlı görevler silinmez, ajandanda kalır."
    const val DELETE_CONFIRMATION_CONFIRM = "Sil"
    const val DELETE_CONFIRMATION_DISMISS = "Vazgeç"
    const val DELETE_ERROR_MESSAGE = "Seyahat silinemedi. Lütfen tekrar dene."

    // --- Edit Trip ---

    const val EDIT_TITLE = "Seyahati Düzenle"
    const val EDIT_SUBTITLE = "Değiştirmek istediğin alanları güncelle."
    const val EDIT_NAME_LABEL = "Seyahat Adı"
    const val EDIT_DESTINATION_TITLE = "Gidilecek Yer"
    const val EDIT_PROGRAM_HINT =
        "Başlangıç tarihini değiştirirsen günlük program ve ona bağlı görevler de aynı sayıda gün kayar."
    const val EDIT_AI_PLAN_HINT = "AI planı yeniden hazırlanmaz, öneriler aynı kalır."
    const val EDIT_NAME_REQUIRED_MESSAGE = "Seyahate bir ad yaz."
    const val EDIT_LOAD_ERROR_MESSAGE = "Seyahat düzenleme için yüklenemedi."
    const val EDIT_SAVE_ERROR_MESSAGE = "Değişiklikler kaydedilemedi. Lütfen tekrar dene."
    const val SHORTEN_CONFIRMATION_TITLE = "Program Kısalacak"
    fun shortenConfirmationMessage(dayCount: Int): String =
        "Yeni tarihlerle seyahat $dayCount gün sürüyor. Günlük programın $dayCount. günden sonrası " +
            "kalıcı olarak silinir.\n\nSilinen günlere bağlı görevler ajandanda kalır."
    const val SHORTEN_CONFIRMATION_CONFIRM = "Sil ve Kaydet"

    // --- Create Travel (AI) (create-travel.png) ---

    const val CREATE_TITLE = "AI Seyahat Planlayıcı"
    const val CREATE_SUBTITLE = "Formu doldur, yapay zeka sana bir plan önersin."

    // Destination Section
    const val DESTINATION_TITLE = "Nereye gitmek istiyorsun?"
    const val DESTINATION_COUNTRY_LABEL = "Ülke"
    const val DESTINATION_COUNTRY_PLACEHOLDER = "örn. Japonya"
    const val DESTINATION_CITY_LABEL = "Şehir"
    const val DESTINATION_CITY_PLACEHOLDER = "örn. Kyoto"

    // Travel Dates Section
    const val DATES_TITLE = "Seyahat Tarihleri"
    const val DATES_START_LABEL = "Başlangıç Tarihi"
    const val DATES_END_LABEL = "Bitiş Tarihi"
    const val DATES_PLACEHOLDER = "GG.AA.YYYY"

    // Travel Style Section
    const val STYLE_TITLE = "Seyahat Tarzı"
    const val STYLE_RELAX = "Rahat"
    const val STYLE_ADVENTURE = "Macera"
    const val STYLE_LUXURY = "Lüks"
    const val STYLE_FAMILY = "Aile"
    const val STYLE_BUSINESS = "İş"

    // Budget Input Section
    const val BUDGET_INPUT_TITLE = "Bütçe"
    const val BUDGET_INPUT_LABEL = "Tahmini Bütçe"
    const val BUDGET_INPUT_PLACEHOLDER = "örn. 15000"
    const val BUDGET_CURRENCY_LABEL = "Para Birimi"
    fun currencyOptionLabel(currency: TripCurrency): String = when (currency) {
        TripCurrency.TRY -> "₺ TL"
        TripCurrency.USD -> "$ Dolar"
        TripCurrency.EUR -> "€ Euro"
        TripCurrency.GBP -> "£ Sterlin"
    }

    // Companion Section
    const val COMPANION_TITLE = "Seyahat Arkadaşları"
    const val COMPANION_SOLO = "Tek Başıma"
    const val COMPANION_COUPLE = "Eşimle"
    const val COMPANION_FAMILY = "Ailemle"
    const val COMPANION_FRIENDS = "Arkadaşlarımla"

    // Transportation Section (part of Accommodation/Transportation step)
    const val TRANSPORTATION_TITLE = "Ulaşım"
    const val TRANSPORTATION_FLIGHT = "Uçak"
    const val TRANSPORTATION_TRAIN = "Tren"
    const val TRANSPORTATION_CAR = "Araba"
    const val TRANSPORTATION_ANY = "Fark Etmez"

    // Accommodation Preference Section
    const val ACCOMMODATION_PREFERENCE_TITLE = "Konaklama Tercihi"
    const val ACCOMMODATION_HOTEL = "Otel"
    const val ACCOMMODATION_RESORT = "Resort"
    const val ACCOMMODATION_BOUTIQUE = "Butik Otel"
    const val ACCOMMODATION_HOSTEL = "Hostel"

    // Notes Section (Create Travel wording)
    const val CREATE_NOTES_LABEL = "Ek Notlar"
    const val CREATE_NOTES_PLACEHOLDER = "Eklemek istediğin özel bir istek var mı?"

    // AI Generation Section
    const val AI_GENERATION_CARD_TITLE = "Yapay Zeka Seyahat Planlayıcı"
    const val AI_GENERATION_CARD_DESCRIPTION =
        "Girdiğin bilgilere göre gün gün program, bütçe dağılımı, ipuçları ve bavul listesi önerir."
    const val GENERATE_TRIP_BUTTON = "AI Seyahat Planı Oluştur"
    const val GENERATING_LABEL = "Planın hazırlanıyor. Uzun seyahatlerde bir dakikayı bulabilir..."

    const val RETRY_ACTION = "Tekrar dene"
    const val PLAN_LIMIT_REACHED_MESSAGE = "Bugünlük plan hakkın doldu, yarın yeniden deneyebilirsin."
    fun remainingPlans(count: Int): String = "Bugün $count plan hakkın kaldı"

    // Generated Preview
    const val PREVIEW_TITLE = "Önerilen Seyahat Planı"
    const val TRAVEL_TIPS_TITLE = "Seyahat İpuçları"

    // Actions
    const val ACTION_EDIT = "Düzenle"
    const val ACTION_REGENERATE = "Yeniden Oluştur"
    const val ACTION_SAVE_TRIP = "Seyahati Kaydet"

    // Screen states
    const val CREATE_DESTINATION_REQUIRED_MESSAGE = "Ülke ve şehri yaz."
    const val CREATE_DATES_INVALID_MESSAGE = "Başlangıç ve bitiş tarihini GG.AA.YYYY olarak gir."
    const val CREATE_DATE_ORDER_MESSAGE = "Bitiş tarihi başlangıçtan önce olamaz."
    val CREATE_TOO_LONG_MESSAGE = "Plan en fazla ${TripGenerationRequest.MAX_DAYS} gün için hazırlanabilir."
    const val CREATE_BUDGET_INVALID_MESSAGE = "Bütçeni 1 ile 100 milyon arasında bir sayı olarak gir."
    const val CREATE_GENERATION_ERROR_MESSAGE = "Plan oluşturulamadı. Bağlantını kontrol edip tekrar dene."
    const val CREATE_AI_QUOTA_MESSAGE = "Yapay zeka servisi şu an yoğun. Biraz sonra tekrar dene."
    const val CREATE_SAVE_ERROR_MESSAGE = "Seyahat kaydedilemedi. Tekrar dene."
}
