package com.voiceplan.app.domain

enum class Retention {
    UNTIL_CONFIRMED,
    RETAINED
}

data class Recording(
    val id: String,
    val text: String,
    val label: LabelProposal,
    val createdAt: Long,
    val retention: Retention = Retention.UNTIL_CONFIRMED,
    val confirmed: Boolean = false
)
