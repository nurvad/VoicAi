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
    retention = retention.name
)

fun RecordingEntity.toDomain(): Recording = Recording(
    id = id,
    text = text,
    label = LabelProposal(
        type = ThoughtType.valueOf(type),
        confidence = confidence,
        source = LabelSource.valueOf(source)
    ),
    createdAt = createdAt,
    retention = Retention.valueOf(retention)
)
