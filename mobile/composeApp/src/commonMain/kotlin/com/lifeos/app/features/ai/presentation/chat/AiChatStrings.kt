package com.lifeos.app.features.ai.presentation.chat

import com.lifeos.app.features.ai.domain.usecase.SendChatMessageUseCase

object AiChatStrings {
    const val TITLE = "Sohbet"
    const val BACK_DESCRIPTION = "Geri dön"
    const val INPUT_LABEL = "Mesajın"
    const val INPUT_PLACEHOLDER = "Asistana bir şey sor…"
    const val SEND_DESCRIPTION = "Mesajı gönder"
    const val VOICE_DESCRIPTION = "Sesle yaz"
    const val VOICE_NOT_UNDERSTOOD_MESSAGE = "Seni anlayamadım. Tekrar dener misin?"
    const val VOICE_FAILED_MESSAGE = "Sesle yazma açılamadı. Tekrar dene ya da mesajını yaz."
    const val VOICE_HINT = "Mikrofona dokunup mesajını sesle de yazabilirsin."
    const val TYPING = "Asistan yazıyor…"
    const val FAILED_LABEL = "Gönderilemedi"
    const val RETRY_ACTION = "Tekrar dene"
    const val SEND_ERROR_MESSAGE = "Mesaj gönderilemedi. Bağlantını kontrol edip tekrar dene."
    const val LIMIT_REACHED_MESSAGE = "Bugünlük mesaj hakkın doldu, yarın görüşürüz."
    const val EMPTY_TITLE = "Asistana sor"
    const val EMPTY_DESCRIPTION = "Görevlerin ve seyahatlerin hakkında kısa sorular sorabilirsin. Bir görevi eklemesini, ertelemesini ya da tamamlamasını da isteyebilirsin. Asistan hazırlar, sen onaylamadan hiçbir şey değişmez."
    const val SUGGESTIONS_TITLE = "Örnek sorular"
    const val ENTRY_ACTION = "Asistanla sohbet et"

    val SUGGESTIONS = listOf(
        "Bugün neye odaklanmalıyım?",
        "Yarına nasıl hazırlanayım?",
        "Bu hafta neleri yetiştirmeliyim?",
    )

    const val SUGGESTED_TASK_LABEL = "Yeni görev"
    const val SUGGESTED_MEETING_LABEL = "Yeni toplantı"
    const val SUGGESTED_DATE_LABEL = "Tarih"
    const val SUGGESTED_TIME_LABEL = "Saat"
    const val SUGGESTED_TIME_NONE = "Belirtilmedi"
    const val SUGGESTED_REMINDER_LABEL = "Hatırlatma"
    const val SUGGESTED_REMINDER_NONE = "Yok"
    const val SUGGESTED_EDIT_ACTION = "Düzenle"
    const val SUGGESTED_ADD_ERROR = "Eklenemedi. Bağlantını kontrol edip tekrar dene."
    const val PAST_TASK_TITLE = "Bu zaman geçmiş"
    const val PAST_TASK_MESSAGE =
        "Seçilen zaman ya da hatırlatması geçti, bu yüzden bildirim gelmeyebilir. Yine de eklemek istiyor musun?"
    const val PAST_TASK_CONFIRM = "Yine de ekle"
    const val PAST_TASK_DISMISS = "Vazgeç"

    const val RESCHEDULE_LABEL = "Tarih değişikliği"
    const val RESCHEDULE_OLD_LABEL = "Şimdi"
    const val RESCHEDULE_NEW_LABEL = "Yeni"
    const val RESCHEDULE_DONE = "Güncellendi"
    const val COMPLETE_LABEL = "Görevi tamamla"
    const val COMPLETE_DONE = "Tamamlandı"
    const val ACTION_CONFIRM = "Onayla"
    const val ACTION_DISMISS = "Vazgeç"
    const val ACTION_DISMISSED = "Vazgeçtin, görev değişmedi."
    const val ACTION_ERROR = "Değişiklik kaydedilemedi. Bağlantını kontrol edip tekrar dene."
    const val ACTION_TASK_GONE = "Bu görev artık yok, silinmiş olabilir. Hiçbir şey değişmedi."
    const val PAST_CHANGE_MESSAGE =
        "Seçilen zaman ya da hatırlatması geçti, bu yüzden bildirim gelmeyebilir. Yine de değiştirmek istiyor musun?"
    const val PAST_CHANGE_CONFIRM = "Yine de değiştir"

    fun actionButtonDescription(title: String, label: String) = "$title: $label"

    fun suggestedEditDescription(title: String) = "$title düzenle"

    fun remainingMessages(count: Int) = "Bugün $count mesaj hakkın kaldı"

    fun characterCount(length: Int) = "$length/${SendChatMessageUseCase.MAX_MESSAGE_LENGTH}"

    fun characterCountDescription(length: Int) =
        "${SendChatMessageUseCase.MAX_MESSAGE_LENGTH} karakterden $length karakter kullanıldı"

    fun userMessageDescription(text: String) = "Sen: $text"

    fun assistantMessageDescription(text: String) = "Asistan: $text"

    fun suggestionDescription(text: String) = "Örnek soruyu gönder: $text"
}
