package com.voiceplan.app.domain

data class VoicePlanList(
    val id: String,
    val name: String,
    val kind: ListKind,
    val source: ListSource,
    val recordingId: String? = null
)
