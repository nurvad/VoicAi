package com.voiceplan.app.data.local

import com.voiceplan.app.domain.LabelProposal
import com.voiceplan.app.domain.LabelSource
import com.voiceplan.app.domain.Recording
import com.voiceplan.app.domain.Retention
import com.voiceplan.app.domain.ThoughtType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingMapperTest {

    @Test
    fun `маппинг entity в domain сохраняет все поля LabelProposal и retention`() {
        val entity = RecordingEntity(
            id = "r-1",
            text = "Купить молоко и хлеб",
            type = "LIST",
            confidence = 85,
            source = "BATCH",
            createdAt = 1700000000000L,
            retention = "RETAINED"
        )
        val recording = entity.toDomain()
        assertEquals("r-1", recording.id)
        assertEquals("Купить молоко и хлеб", recording.text)
        assertEquals(ThoughtType.LIST, recording.label.type)
        assertEquals(85, recording.label.confidence)
        assertEquals(LabelSource.BATCH, recording.label.source)
        assertEquals(1700000000000L, recording.createdAt)
        assertEquals(Retention.RETAINED, recording.retention)
        assertFalse(recording.confirmed)
    }

    @Test
    fun `маппинг domain в entity сохраняет все поля LabelProposal и retention`() {
        val recording = Recording(
            id = "r-2",
            text = "Идея: приложение",
            label = LabelProposal(ThoughtType.IDEA, 89, LabelSource.RULES),
            createdAt = 42L,
            retention = Retention.RETAINED
        )
        val entity = recording.toEntity()
        assertEquals("r-2", entity.id)
        assertEquals("Идея: приложение", entity.text)
        assertEquals("IDEA", entity.type)
        assertEquals(89, entity.confidence)
        assertEquals("RULES", entity.source)
        assertEquals(42L, entity.createdAt)
        assertEquals("RETAINED", entity.retention)
        assertFalse(entity.confirmed)
    }

    @Test
    fun `round-trip сохраняет все значения enum ThoughtType LabelSource Retention`() {
        for (type in ThoughtType.values()) {
            for (source in LabelSource.values()) {
                for (retention in Retention.values()) {
                    val recording = Recording(
                        id = "id-$type-$source-$retention",
                        text = "текст",
                        label = LabelProposal(type, 76, source),
                        createdAt = 1L,
                        retention = retention
                    )
                    assertEquals(recording, recording.toEntity().toDomain())
                }
            }
        }
    }

    @Test
    fun `новая запись получает retention UNTIL_CONFIRMED по умолчанию`() {
        val recording = Recording(
            id = "r-3",
            text = "Позвонить завтра",
            label = LabelProposal(ThoughtType.TASK, 81, LabelSource.RULES),
            createdAt = 7L
        )
        assertEquals(Retention.UNTIL_CONFIRMED, recording.retention)
        assertFalse(recording.confirmed)
    }

    @Test
    fun `маппинг сохраняет флаг confirmed в обе стороны`() {
        val recording = Recording(
            id = "r-4",
            text = "Подтверждённый текст",
            label = LabelProposal(ThoughtType.TASK, 81, LabelSource.RULES),
            createdAt = 9L,
            confirmed = true
        )
        val entity = recording.toEntity()
        assertTrue(entity.confirmed)
        assertTrue(entity.toDomain().confirmed)
    }

    @Test
    fun `подтверждённая запись с retention RETAINED сохраняется в обе стороны`() {
        val recording = Recording(
            id = "r-6",
            text = "Подтверждённый первичный источник",
            label = LabelProposal(ThoughtType.FACT, 92, LabelSource.RULES),
            createdAt = 11L,
            retention = Retention.RETAINED,
            confirmed = true
        )
        val entity = recording.toEntity()
        assertEquals("RETAINED", entity.retention)
        assertTrue(entity.confirmed)
        val back = entity.toDomain()
        assertEquals(Retention.RETAINED, back.retention)
        assertTrue(back.confirmed)
        assertEquals(recording, back)
    }

    @Test
    fun `неизвестные значения enum безопасно разбираются в дефолты`() {
        val entity = RecordingEntity(
            id = "r-5",
            text = "текст",
            type = "UNKNOWN_TYPE",
            confidence = 50,
            source = "UNKNOWN_SOURCE",
            createdAt = 1L,
            retention = "UNKNOWN_RETENTION",
            confirmed = false
        )
        val recording = entity.toDomain()
        assertEquals(ThoughtType.TASK, recording.label.type)
        assertEquals(LabelSource.RULES, recording.label.source)
        assertEquals(Retention.UNTIL_CONFIRMED, recording.retention)
        assertFalse(recording.confirmed)
    }
}
