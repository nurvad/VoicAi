package com.voiceplan.app.domain

object LabelingRules {

    private const val MIN_CONFIDENCE = 76
    private const val CONFIDENCE_STEP = 7
    private const val CONFIDENCE_MOD = 17

    private val IDEA_PREFIX = Regex("^(идея|мысль)")
    private val LIST_MARKER = Regex("(молоко|хлеб|продукт|список)")

    fun classify(text: String): LabelProposal {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            return LabelProposal(ThoughtType.TASK, MIN_CONFIDENCE, LabelSource.RULES)
        }
        val lower = trimmed.lowercase()
        val type = when {
            IDEA_PREFIX.containsMatchIn(lower) -> ThoughtType.IDEA
            LIST_MARKER.containsMatchIn(lower) -> ThoughtType.LIST
            else -> ThoughtType.TASK
        }
        val confidence = MIN_CONFIDENCE + (trimmed.length * CONFIDENCE_STEP) % CONFIDENCE_MOD
        return LabelProposal(type, confidence, LabelSource.RULES)
    }
}