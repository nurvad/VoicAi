package com.voiceplan.app.inbox

import com.voiceplan.app.data.InMemoryInboxRepository
import com.voiceplan.app.domain.LabelSource
import com.voiceplan.app.domain.ThoughtType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InboxViewModelTest {

    @Test
    fun `пустой ввод не создаёт запись`() {
        val viewModel = InboxViewModel(InMemoryInboxRepository())
        viewModel.onInputChange("")
        viewModel.capture()
        assertTrue(viewModel.state.value.records.isEmpty())
    }

    @Test
    fun `пробельный ввод не создаёт запись`() {
        val viewModel = InboxViewModel(InMemoryInboxRepository())
        viewModel.onInputChange("   \n  ")
        viewModel.capture()
        assertTrue(viewModel.state.value.records.isEmpty())
    }

    @Test
    fun `захват списка даёт LIST и точную уверенность 85`() {
        val viewModel = InboxViewModel(InMemoryInboxRepository())
        viewModel.onInputChange("Купить молоко, хлеб и творог")
        viewModel.capture()
        val records = viewModel.state.value.records
        assertEquals(1, records.size)
        assertEquals(ThoughtType.LIST, records[0].label.type)
        assertEquals(85, records[0].label.confidence)
    }

    @Test
    fun `захват задачи даёт TASK и точную уверенность 81`() {
        val viewModel = InboxViewModel(InMemoryInboxRepository())
        viewModel.onInputChange("Позвонить в сервис завтра")
        viewModel.capture()
        val records = viewModel.state.value.records
        assertEquals(1, records.size)
        assertEquals(ThoughtType.TASK, records[0].label.type)
        assertEquals(81, records[0].label.confidence)
    }

    @Test
    fun `захват идеи даёт IDEA и точную уверенность 89`() {
        val viewModel = InboxViewModel(InMemoryInboxRepository())
        viewModel.onInputChange("Идея: приложение для учёта воды")
        viewModel.capture()
        val records = viewModel.state.value.records
        assertEquals(1, records.size)
        assertEquals(ThoughtType.IDEA, records[0].label.type)
        assertEquals(89, records[0].label.confidence)
    }

    @Test
    fun `метка всегда из правил RULES`() {
        val viewModel = InboxViewModel(InMemoryInboxRepository())
        viewModel.onInputChange("Купить хлеб")
        viewModel.capture()
        assertEquals(LabelSource.RULES, viewModel.state.value.records[0].label.source)
    }

    @Test
    fun `свежие записи сверху при двух захватах`() {
        val viewModel = InboxViewModel(InMemoryInboxRepository())
        viewModel.onInputChange("Первая задача")
        viewModel.capture()
        viewModel.onInputChange("Вторая идея")
        viewModel.capture()
        val records = viewModel.state.value.records
        assertEquals(2, records.size)
        assertEquals("Вторая идея", records[0].text)
        assertEquals("Первая задача", records[1].text)
    }

    @Test
    fun `число записей растёт с каждым захватом`() {
        val viewModel = InboxViewModel(InMemoryInboxRepository())
        viewModel.onInputChange("Первая")
        viewModel.capture()
        assertEquals(1, viewModel.state.value.records.size)
        viewModel.onInputChange("Вторая")
        viewModel.capture()
        assertEquals(2, viewModel.state.value.records.size)
    }
}
