package com.voiceplan.app.domain

interface RecordingLinkCounter {
    suspend fun openLinks(recordingId: String): Int
}

class NoOpenLinksCounter : RecordingLinkCounter {
    override suspend fun openLinks(recordingId: String): Int = 0
}

object RecordingLifecycle {

    fun confirmBlockReason(openLinks: Int): String? =
        if (openLinks == 0) {
            null
        } else {
            "$openLinks ${plural(openLinks, "предложение", "предложения", "предложений")} ссылаются на запись"
        }

    fun deleteBlockReason(recording: Recording, openLinks: Int): String? {
        if (!recording.confirmed) {
            return "Удаление записи — только через подтверждение текста (§5.2)"
        }
        if (openLinks > 0) {
            return "Нельзя удалить: $openLinks ${plural(openLinks, "ссылка", "ссылки", "ссылок")} на запись"
        }
        return null
    }

    private fun plural(value: Int, one: String, few: String, many: String): String {
        val mod100 = value % 100
        val mod10 = value % 10
        return when {
            mod10 == 1 && mod100 != 11 -> one
            mod10 in 2..4 && mod100 !in 12..14 -> few
            else -> many
        }
    }
}
