package com.voiceplan.app.inbox

import com.voiceplan.app.data.InMemoryInboxRepository
import com.voiceplan.app.domain.LabelSource
import com.voiceplan.app.domain.Retention
import com.voiceplan.app.domain.ThoughtType
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InboxViewModelTest {

    @Test
    fun `пустой ввод не создаёт запись`() = runTest {
        val viewModel = InboxViewModel(InMemoryInboxRepository(), this)
        advanceUntilIdle()
        viewModel.onInputChange("")
        viewModel.capture()
        advanceUntilIdle()
        assertTrue(viewModel.state.value.records.isEmpty())
    }

    @Test
    fun `пробельный ввод не создаёт запись`() = runTest {
        val viewModel = InboxViewModel(InMemoryInboxRepository(), this)
        advanceUntilIdle()
        viewModel.onInputChange("   \n  ")
        viewModel.capture()
        advanceUntilIdle()
        assertTrue(viewModel.state.value.records.isEmpty())
    }

    @Test
    fun `захват списка даёт LIST и точную уверенность 85`() = runTest {
        val viewModel = InboxViewModel(InMemoryInboxRepository(), this)
        advanceUntilIdle()
        viewModel.onInputChange("Купить молоко, хлеб и творог")
        viewModel.capture()
        advanceUntilIdle()
        val records = viewModel.state.value.records
        assertEquals(1, records.size)
        assertEquals(ThoughtType.LIST, records[0].label.type)
        assertEquals(85, records[0].label.confidence)
    }

    @Test
    fun `захват задачи даёт TASK и точную уверенность 81`() = runTest {
        val viewModel = InboxViewModel(InMemoryInboxRepository(), this)
        advanceUntilIdle()
        viewModel.onInputChange("Позвонить в сервис завтра")
        viewModel.capture()
        advanceUntilIdle()
        val records = viewModel.state.value.records
        assertEquals(1, records.size)
        assertEquals(ThoughtType.TASK, records[0].label.type)
        assertEquals(81, records[0].label.confidence)
    }

    @Test
    fun `захват идеи даёт IDEA и точную уверенность 89`() = runTest {
        val viewModel = InboxViewModel(InMemoryInboxRepository(), this)
        advanceUntilIdle()
        viewModel.onInputChange("Идея: приложение для учёта воды")
        viewModel.capture()
        advanceUntilIdle()
        val records = viewModel.state.value.records
        assertEquals(1, records.size)
        assertEquals(ThoughtType.IDEA, records[0].label.type)
        assertEquals(89, records[0].label.confidence)
    }

    @Test
    fun `метка всегда из правил RULES`() = runTest {
        val viewModel = InboxViewModel(InMemoryInboxRepository(), this)
        advanceUntilIdle()
        viewModel.onInputChange("Купить хлеб")
        viewModel.capture()
        advanceUntilIdle()
        assertEquals(LabelSource.RULES, viewModel.state.value.records[0].label.source)
    }

    @Test
    fun `свежие записи сверху при двух захватах`() = runTest {
        val viewModel = InboxViewModel(InMemoryInboxRepository(), this)
        advanceUntilIdle()
        viewModel.onInputChange("Первая задача")
        viewModel.capture()
        viewModel.onInputChange("Вторая идея")
        viewModel.capture()
        advanceUntilIdle()
        val records = viewModel.state.value.records
        assertEquals(2, records.size)
        assertEquals("Вторая идея", records[0].text)
        assertEquals("Первая задача", records[1].text)
    }

    @Test
    fun `число записей растёт с каждым захватом`() = runTest {
        val viewModel = InboxViewModel(InMemoryInboxRepository(), this)
        advanceUntilIdle()
        viewModel.onInputChange("Первая")
        viewModel.capture()
        advanceUntilIdle()
        assertEquals(1, viewModel.state.value.records.size)
        viewModel.onInputChange("Вторая")
        viewModel.capture()
        advanceUntilIdle()
        assertEquals(2, viewModel.state.value.records.size)
    }

    @Test
    fun `новая запись получает retention UNTIL_CONFIRMED`() = runTest {
        val viewModel = InboxViewModel(InMemoryInboxRepository(), this)
        advanceUntilIdle()
        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()
        val record = viewModel.state.value.records[0]
        assertEquals(Retention.UNTIL_CONFIRMED, record.retention)
    }

    @Test
    fun `новый ViewModel над тем же репозиторием видит ранее сохранённые записи`() = runTest {
        val repository = InMemoryInboxRepository()
        val first = InboxViewModel(repository, this)
        advanceUntilIdle()
        first.onInputChange("Не потерять после перезапуска")
        first.capture()
        advanceUntilIdle()

        val second = InboxViewModel(repository, this)
        advanceUntilIdle()
        val records = second.state.value.records
        assertEquals(1, records.size)
        assertEquals("Не потерять после перезапуска", records[0].text)
        assertEquals(Retention.UNTIL_CONFIRMED, records[0].retention)
    }
}