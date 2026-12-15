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
    fun `подтверждение при одной открытой ссылке возвращает причину с числом 1`() {
        assertEquals(
            ConfirmBlockReason.OpenLinks(1),
            RecordingLifecycle.confirmBlockReason(1)
        )
    }

    @Test
    fun `подтверждение при двух открытых ссылках возвращает причину с числом 2`() {
        assertEquals(
            ConfirmBlockReason.OpenLinks(2),
            RecordingLifecycle.confirmBlockReason(2)
        )
    }

    @Test
    fun `подтверждение при пяти открытых ссылках возвращает причину с числом 5`() {
        assertEquals(
            ConfirmBlockReason.OpenLinks(5),
            RecordingLifecycle.confirmBlockReason(5)
        )
    }

    @Test
    fun `причина подтверждения хранит число для 11 21 и 22 ссылок`() {
        assertEquals(
            ConfirmBlockReason.OpenLinks(11),
            RecordingLifecycle.confirmBlockReason(11)
        )
        assertEquals(
            ConfirmBlockReason.OpenLinks(21),
            RecordingLifecycle.confirmBlockReason(21)
        )
        assertEquals(
            ConfirmBlockReason.OpenLinks(22),
            RecordingLifecycle.confirmBlockReason(22)
        )
    }

    @Test
    fun `отрицательный openLinks не блокирует подтверждение по ошибке`() {
        assertNull(RecordingLifecycle.confirmBlockReason(-1))
        assertNull(RecordingLifecycle.confirmBlockReason(-5))
    }

    @Test
    fun `отрицательный openLinks не блокирует удаление по ошибке`() {
        assertNull(RecordingLifecycle.deleteBlockReason(recording(confirmed = true), -1))
        assertNull(RecordingLifecycle.deleteBlockReason(recording(confirmed = true), -3))
    }

    @Test
    fun `удаление неподтверждённой записи заблокировано`() {
        assertEquals(
            DeleteBlockReason.NotConfirmed,
            RecordingLifecycle.deleteBlockReason(recording(confirmed = false), 0)
        )
    }

    @Test
    fun `удаление подтверждённой записи без ссылок разрешено`() {
        assertNull(RecordingLifecycle.deleteBlockReason(recording(confirmed = true), 0))
    }

    @Test
    fun `удаление подтверждённой записи с открытыми ссылками заблокировано с числом ссылок`() {
        assertEquals(
            DeleteBlockReason.OpenLinks(1),
            RecordingLifecycle.deleteBlockReason(recording(confirmed = true), 1)
        )
        assertEquals(
            DeleteBlockReason.OpenLinks(3),
            RecordingLifecycle.deleteBlockReason(recording(confirmed = true), 3)
        )
        assertEquals(
            DeleteBlockReason.OpenLinks(5),
            RecordingLifecycle.deleteBlockReason(recording(confirmed = true), 5)
        )
    }

    @Test
    fun `отрицательный openLinks у неподтверждённой записи даёт NotConfirmed`() {
        assertEquals(
            DeleteBlockReason.NotConfirmed,
            RecordingLifecycle.deleteBlockReason(recording(confirmed = false), -1)
        )
    }
}