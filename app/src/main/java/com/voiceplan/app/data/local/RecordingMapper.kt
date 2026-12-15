package com.voiceplan.app.data.local

import com.voiceplan.app.domain.LabelProposal
import com.voiceplan.app.domain.LabelSource
import com.voiceplan.app.domain.Recording
import com.voiceplan.app.domain.Retention
import com.voiceplan.app.domain.ThoughtType

fun Recording.toEntity(): RecordingEntity = RecordingEntity(
    id = id,
    text = text,
    type = label.type.name,
    confidence = label.confidence,
    source = label.source.name,
    createdAt = createdAt,
    retention = retention.name,
    confirmed = confirmed
)

fun RecordingEntity.toDomain(): Recording = Recording(
    id = id,
    text = text,
    label = LabelProposal(
        type = ThoughtType.entries.firstOrNull { it.name == type } ?: ThoughtType.TASK,
        confidence = confidence,
        source = LabelSource.entries.firstOrNull { it.name == source } ?: LabelSource.RULES
    ),
    createdAt = createdAt,
    retention = Retention.entries.firstOrNull { it.name == retention } ?: Retention.UNTIL_CONFIRMED,
    confirmed = confirmed
)
