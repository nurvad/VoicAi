package com.voiceplan.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecordingLifecycleTest {

    private fun recording(confirmed: Boolean) = Recording(
        id = "r-1",
        text = "текст",
        label = LabelProposal(ThoughtType.TASK, 81, LabelSource.RULES),
        createdAt = 1L,
        confirmed = confirmed
    )

    @Test
    fun `подтверждение при нуле открытых ссылок разрешено`() {
        assertNull(RecordingLifecycle.confirmBlockReason(0))
    }

    @Test
    fun `подтверждение при одной открытой ссылке использует склонение предложение`() {
        assertEquals(
            "1 предложение ссылаются на запись",
            RecordingLifecycle.confirmBlockReason(1)
        )
    }

    @Test
    fun `подтверждение при двух открытых ссылках использует склонение предложения`() {
        assertEquals(
            "2 предложения ссылаются на запись",
            RecordingLifecycle.confirmBlockReason(2)
        )
    }

    @Test
    fun `подтверждение при пяти открытых ссылках использует склонение предложений`() {
        assertEquals(
            "5 предложений ссылаются на запись",
            RecordingLifecycle.confirmBlockReason(5)
        )
    }

    @Test
    fun `склонение корректно для 11 21 и 22 ссылок`() {
        assertEquals(
            "11 предложений ссылаются на запись",
            RecordingLifecycle.confirmBlockReason(11)
        )
        assertEquals(
            "21 предложение ссылаются на запись",
            RecordingLifecycle.confirmBlockReason(21)
        )
        assertEquals(
            "22 предложения ссылаются на запись",
            RecordingLifecycle.confirmBlockReason(22)
        )
    }

    @Test
    fun `удаление неподтверждённой записи заблокировано`() {
        assertEquals(
            "Удаление записи — только через подтверждение текста (§5.2)",
            RecordingLifecycle.deleteBlockReason(recording(confirmed = false), 0)
        )
    }

    @Test
    fun `удаление подтверждённой записи без ссылок разрешено`() {
        assertNull(RecordingLifecycle.deleteBlockReason(recording(confirmed = true), 0))
    }

    @Test
    fun `удаление подтверждённой записи с открытыми ссылками заблокировано со склонением`() {
        assertEquals(
            "Нельзя удалить: 1 ссылка на запись",
            RecordingLifecycle.deleteBlockReason(recording(confirmed = true), 1)
        )
        assertEquals(
            "Нельзя удалить: 3 ссылки на запись",
            RecordingLifecycle.deleteBlockReason(recording(confirmed = true), 3)
        )
        assertEquals(
            "Нельзя удалить: 5 ссылок на запись",
            RecordingLifecycle.deleteBlockReason(recording(confirmed = true), 5)
        )
    }
}
