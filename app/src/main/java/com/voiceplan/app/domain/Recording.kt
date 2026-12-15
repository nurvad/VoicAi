package com.voiceplan.app.domain

data class Recording(
    val id: String,
    val text: String,
    val label: LabelProposal,
    val createdAt: Long
)
