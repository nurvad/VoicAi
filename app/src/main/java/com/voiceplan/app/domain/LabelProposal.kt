package com.voiceplan.app.domain

data class LabelProposal(
    val type: ThoughtType,
    val confidence: Int,
    val source: LabelSource = LabelSource.RULES
)