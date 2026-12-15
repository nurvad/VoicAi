package com.voiceplan.app.domain

interface RecordingLinkCounter {
    suspend fun openLinks(recordingId: String): Int
}

class NoOpenLinksCounter : RecordingLinkCounter {
    override suspend fun openLinks(recordingId: String): Int = 0
}

sealed interface ConfirmBlockReason {
    data class OpenLinks(val count: Int) : ConfirmBlockReason
}

sealed interface DeleteBlockReason {
    data object NotConfirmed : DeleteBlockReason
    data class OpenLinks(val count: Int) : DeleteBlockReason
}

object RecordingLifecycle {

    fun confirmBlockReason(openLinks: Int): ConfirmBlockReason? =
        if (openLinks == 0) null else ConfirmBlockReason.OpenLinks(openLinks)

    fun deleteBlockReason(recording: Recording, openLinks: Int): DeleteBlockReason? = when {
        !recording.confirmed -> DeleteBlockReason.NotConfirmed
        openLinks > 0 -> DeleteBlockReason.OpenLinks(openLinks)
        else -> null
    }
}
