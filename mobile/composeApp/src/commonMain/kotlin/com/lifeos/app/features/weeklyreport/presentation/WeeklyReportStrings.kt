package com.lifeos.app.features.weeklyreport.presentation

import com.lifeos.app.core.date.AppDateFormatter
import com.lifeos.app.features.weeklyreport.domain.model.DayCount
import kotlin.math.abs

internal object WeeklyReportStrings {
    const val TITLE = "Haftalık Rapor"
    const val BACK_DESCRIPTION = "Geri dön"
    const val PERIOD = "Son 7 gün, bugün dahil"
    const val LOAD_ERROR_MESSAGE = "Rapor yüklenemedi. Bağlantını kontrol edip tekrar dene."
    const val EMPTY_TITLE = "Henüz rapor için veri yok"
    const val EMPTY_DESCRIPTION = "Görev ekleyip tamamladıkça son 7 günün burada görünecek."

    const val COMPLETED_LABEL = "Tamamlanan görev"
    const val DUE_LABEL = "Bu dönemde tarihi gelen"
    const val DUE_COMPLETED_LABEL = "Bunlardan tamamlanan"
    const val DUE_OVERDUE_LABEL = "Bunlardan geciken"

    fun difference(value: Int): String = when {
        value > 0 -> "Önceki 7 günden $value fazla"
        value < 0 -> "Önceki 7 günden ${abs(value)} az"
        else -> "Önceki 7 günle aynı"
    }

    const val CHART_TITLE = "Gün gün tamamlanan"
    fun chartDescription(days: List<DayCount>): String = "Gün gün tamamlanan görevler. " +
        days.joinToString(", ") { "${AppDateFormatter.toDayMonthWeekdayLabel(it.date)}: ${it.completedCount}" }

    const val CATEGORIES_TITLE = "Kategoriler"
    const val CATEGORIES_EMPTY = "Son 7 günde tamamlanan görev yok."

    const val COMMENT_TITLE = "AI yorumu"
    const val COMMENT_DESCRIPTION = "Bu sayılara göre kısa bir yorum ve bir öneri al."
    const val COMMENT_ACTION = "AI yorumu al"
    const val COMMENT_RETRY = "Tekrar dene"
    const val COMMENT_LOADING = "Yorum hazırlanıyor…"
    const val COMMENT_NOT_ENOUGH_DATA = "Yorum için henüz yeterli veri yok. Son 7 günde en az 3 görevin olunca alabilirsin."
    const val COMMENT_ERROR_MESSAGE = "Yorum alınamadı. Biraz sonra tekrar dene."
    const val COMMENT_LIMIT_MESSAGE = "Bugünlük yorum hakkın doldu, yarın yeniden alabilirsin."
    const val SUGGESTION_LABEL = "Öneri"
    fun remainingComments(count: Int) = "Bugün $count yorum hakkın kaldı"
}
