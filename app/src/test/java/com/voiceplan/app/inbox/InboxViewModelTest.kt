package com.voiceplan.app.inbox

import com.voiceplan.app.data.InMemoryInboxRepository
import com.voiceplan.app.data.InMemoryReminderRepository
import com.voiceplan.app.data.InboxRepository
import com.voiceplan.app.data.ReminderRepository
import com.voiceplan.app.domain.LabelProposal
import com.voiceplan.app.domain.LabelSource
import com.voiceplan.app.domain.Recording
import com.voiceplan.app.domain.RecordingLinkCounter
import com.voiceplan.app.domain.Reminder
import com.voiceplan.app.domain.ReminderState
import com.voiceplan.app.domain.Retention
import com.voiceplan.app.domain.ThoughtType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

    @Test
    fun `успешное подтверждение меняет confirmed и не удаляет запись`() = runTest {
        val repository = InMemoryInboxRepository()
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()
        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()
        val id = viewModel.state.value.records[0].id

        viewModel.requestConfirm(id)
        advanceUntilIdle()
        assertEquals(id, viewModel.state.value.selectedConfirmId)
        assertEquals(0, viewModel.state.value.selectedOpenLinks)

        viewModel.confirm(id)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.records[0].confirmed)
        assertTrue(repository.getById(id)!!.confirmed)
        assertNull(viewModel.state.value.selectedConfirmId)
    }

    @Test
    fun `успешное подтверждение меняет retention на RETAINED`() = runTest {
        val repository = InMemoryInboxRepository()
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()
        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()
        val id = viewModel.state.value.records[0].id
        assertEquals(Retention.UNTIL_CONFIRMED, viewModel.state.value.records[0].retention)

        viewModel.confirm(id)
        advanceUntilIdle()
        assertEquals(Retention.RETAINED, viewModel.state.value.records[0].retention)
        assertEquals(Retention.RETAINED, repository.getById(id)!!.retention)
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `повторное подтверждение уже подтверждённой записи идемпотентно`() = runTest {
        val repository = InMemoryInboxRepository()
        repository.add(
            Recording(
                id = "r-1",
                text = "Готовый текст",
                label = LabelProposal(ThoughtType.TASK, 81, LabelSource.RULES),
                createdAt = 1L,
                retention = Retention.RETAINED,
                confirmed = true
            )
        )
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()

        viewModel.confirm("r-1")
        advanceUntilIdle()
        viewModel.confirm("r-1")
        advanceUntilIdle()

        val record = repository.getById("r-1")!!
        assertTrue(record.confirmed)
        assertEquals(Retention.RETAINED, record.retention)
        assertEquals(1, viewModel.state.value.records.size)
        assertNull(viewModel.state.value.error)
        assertNull(viewModel.state.value.selectedConfirmId)
    }

    @Test
    fun `отрицательный openLinks не блокирует подтверждение`() = runTest {
        val repository = InMemoryInboxRepository()
        val viewModel = InboxViewModel(repository, this, FakeLinkCounter(-1))
        advanceUntilIdle()
        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()
        val id = viewModel.state.value.records[0].id

        viewModel.requestConfirm(id)
        advanceUntilIdle()
        assertEquals(-1, viewModel.state.value.selectedOpenLinks)

        viewModel.confirm(id)
        advanceUntilIdle()
        assertTrue(repository.getById(id)!!.confirmed)
        assertEquals(Retention.RETAINED, repository.getById(id)!!.retention)
        assertNull(viewModel.state.value.selectedConfirmId)
    }

    @Test
    fun `после успешного delete при сбое reload список без удалённой и ошибка LOAD_FAILED`() = runTest {
        val repository = FailingReloadAfterDeleteRepository()
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()
        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()
        val id = viewModel.state.value.records[0].id
        assertEquals(1, viewModel.state.value.records.size)

        repository.confirm(id)
        viewModel.delete(id)
        advanceUntilIdle()

        assertNull(repository.getById(id))
        assertTrue(viewModel.state.value.records.none { it.id == id })
        assertEquals(InboxViewModel.UiError.LOAD_FAILED, viewModel.state.value.error)
        assertTrue(viewModel.state.value.error != InboxViewModel.UiError.SAVE_FAILED)
    }

    @Test
    fun `подтверждение с открытыми ссылками блокируется и БД не меняется`() = runTest {
        val repository = InMemoryInboxRepository()
        val viewModel = InboxViewModel(repository, this, FakeLinkCounter(2))
        advanceUntilIdle()
        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()
        val id = viewModel.state.value.records[0].id

        viewModel.requestConfirm(id)
        advanceUntilIdle()
        assertEquals(2, viewModel.state.value.selectedOpenLinks)

        viewModel.confirm(id)
        advanceUntilIdle()
        assertFalse(repository.getById(id)!!.confirmed)
        assertEquals(id, viewModel.state.value.selectedConfirmId)
    }

    @Test
    fun `удаление подтверждённой записи без ссылок удаляет её`() = runTest {
        val repository = InMemoryInboxRepository()
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()
        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()
        val id = viewModel.state.value.records[0].id

        viewModel.confirm(id)
        advanceUntilIdle()
        viewModel.requestConfirm(id)
        advanceUntilIdle()
        viewModel.delete(id)
        advanceUntilIdle()

        assertTrue(viewModel.state.value.records.isEmpty())
        assertNull(repository.getById(id))
        assertNull(viewModel.state.value.selectedConfirmId)
    }

    @Test
    fun `удаление неподтверждённой записи блокируется`() = runTest {
        val repository = InMemoryInboxRepository()
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()
        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()
        val id = viewModel.state.value.records[0].id

        viewModel.requestConfirm(id)
        advanceUntilIdle()
        viewModel.delete(id)
        advanceUntilIdle()

        assertEquals(1, viewModel.state.value.records.size)
        assertNotNull(repository.getById(id))
        assertFalse(repository.getById(id)!!.confirmed)
    }

    @Test
    fun `удаление подтверждённой записи с открытыми ссылками блокируется`() = runTest {
        val repository = InMemoryInboxRepository()
        repository.add(
            Recording(
                id = "r-1",
                text = "Готовый текст",
                label = LabelProposal(ThoughtType.TASK, 81, LabelSource.RULES),
                createdAt = 1L,
                confirmed = true
            )
        )
        val viewModel = InboxViewModel(repository, this, FakeLinkCounter(1))
        advanceUntilIdle()

        viewModel.requestConfirm("r-1")
        advanceUntilIdle()
        viewModel.delete("r-1")
        advanceUntilIdle()

        assertEquals(1, viewModel.state.value.records.size)
        assertNotNull(repository.getById("r-1"))
        assertTrue(repository.getById("r-1")!!.confirmed)
    }

    @Test
    fun `гвард удаления читает актуальную запись через getById`() = runTest {
        val repository = InMemoryInboxRepository()
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()
        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()
        val id = viewModel.state.value.records[0].id
        assertFalse(viewModel.state.value.records[0].confirmed)

        repository.confirm(id)
        viewModel.delete(id)
        advanceUntilIdle()

        assertNull(repository.getById(id))
        assertTrue(viewModel.state.value.records.isEmpty())
    }

    @Test
    fun `исключение счётчика ссылок не открывает подтверждение и не меняет БД`() = runTest {
        val repository = InMemoryInboxRepository()
        repository.add(
            Recording(
                id = "r-open",
                text = "Открытая",
                label = LabelProposal(ThoughtType.TASK, 81, LabelSource.RULES),
                createdAt = 2L,
                confirmed = false
            )
        )
        repository.add(
            Recording(
                id = "r-confirmed",
                text = "Подтверждённая",
                label = LabelProposal(ThoughtType.TASK, 81, LabelSource.RULES),
                createdAt = 1L,
                confirmed = true
            )
        )
        val viewModel = InboxViewModel(repository, this, ThrowingLinkCounter(IllegalStateException("boom")))
        advanceUntilIdle()

        viewModel.requestConfirm("r-open")
        advanceUntilIdle()
        assertNull(viewModel.state.value.selectedConfirmId)
        assertEquals(InboxViewModel.UiError.ACTION_FAILED, viewModel.state.value.error)

        viewModel.confirm("r-open")
        advanceUntilIdle()
        assertFalse(repository.getById("r-open")!!.confirmed)
        assertEquals(InboxViewModel.UiError.ACTION_FAILED, viewModel.state.value.error)

        viewModel.delete("r-confirmed")
        advanceUntilIdle()
        assertNotNull(repository.getById("r-confirmed"))
        assertEquals(InboxViewModel.UiError.ACTION_FAILED, viewModel.state.value.error)
    }

    @Test
    fun `CancellationException из счётчика ссылок пробрасывается и не ставит ошибку`() = runTest {
        val repository = InMemoryInboxRepository()
        repository.add(
            Recording(
                id = "r-confirmed",
                text = "Подтверждённая",
                label = LabelProposal(ThoughtType.TASK, 81, LabelSource.RULES),
                createdAt = 1L,
                confirmed = true
            )
        )
        val viewModel = InboxViewModel(
            repository,
            this,
            ThrowingLinkCounter(CancellationException("cancelled"))
        )
        advanceUntilIdle()

        viewModel.delete("r-confirmed")
        advanceUntilIdle()

        assertNotNull(repository.getById("r-confirmed"))
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `сохранение ввода при сбое репозитория`() = runTest {
        val viewModel = InboxViewModel(FailingSaveRepository(), this)
        advanceUntilIdle()
        viewModel.onInputChange("Не потерять текст")
        viewModel.capture()
        advanceUntilIdle()

        assertEquals("Не потерять текст", viewModel.state.value.input)
        assertEquals(InboxViewModel.UiError.SAVE_FAILED, viewModel.state.value.error)
    }

    @Test
    fun `очистка ввода после успешного сохранения`() = runTest {
        val viewModel = InboxViewModel(InMemoryInboxRepository(), this)
        advanceUntilIdle()
        viewModel.onInputChange("Сохранено")
        viewModel.capture()
        advanceUntilIdle()

        assertEquals("", viewModel.state.value.input)
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `ошибка перезагрузки после успешного add даёт LOAD_FAILED, а не SAVE_FAILED`() = runTest {
        val repository = FailAfterAddRepository()
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()
        viewModel.onInputChange("Новая мысль")
        viewModel.capture()
        advanceUntilIdle()

        assertEquals(1, repository.added.size)
        assertEquals("", viewModel.state.value.input)
        assertEquals(InboxViewModel.UiError.LOAD_FAILED, viewModel.state.value.error)
    }

    @Test
    fun `onInputChange сбрасывает SAVE_FAILED`() = runTest {
        val viewModel = InboxViewModel(FailingSaveRepository(), this)
        advanceUntilIdle()
        viewModel.onInputChange("Не потерять текст")
        viewModel.capture()
        advanceUntilIdle()
        assertEquals(InboxViewModel.UiError.SAVE_FAILED, viewModel.state.value.error)

        viewModel.onInputChange("Не потерять текст!")
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `ошибка загрузки не роняет ViewModel и позволяет повторить`() = runTest {
        val repository = FailingLoadRepository()
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()

        assertEquals(InboxViewModel.UiError.LOAD_FAILED, viewModel.state.value.error)

        repository.fail = false
        viewModel.retry()
        advanceUntilIdle()
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `onInputChange не сбрасывает LOAD_FAILED`() = runTest {
        val repository = FailingLoadRepository()
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()
        assertEquals(InboxViewModel.UiError.LOAD_FAILED, viewModel.state.value.error)

        viewModel.onInputChange("черновик")
        advanceUntilIdle()

        assertEquals("черновик", viewModel.state.value.input)
        assertEquals(InboxViewModel.UiError.LOAD_FAILED, viewModel.state.value.error)
    }

    @Test
    fun `после успешного сохранения onRecorded вызывается один раз с сохранённой записью`() = runTest {
        val recorded = mutableListOf<Recording>()
        val viewModel = InboxViewModel(
            InMemoryInboxRepository(),
            this,
            onRecorded = { recorded.add(it) }
        )
        advanceUntilIdle()

        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()

        assertEquals(1, recorded.size)
        assertEquals("Позвонить маме", recorded.single().text)
        assertEquals(recorded.single().id, viewModel.state.value.records.single().id)
    }

    @Test
    fun `пустой ввод не вызывает onRecorded`() = runTest {
        val recorded = mutableListOf<Recording>()
        val viewModel = InboxViewModel(
            InMemoryInboxRepository(),
            this,
            onRecorded = { recorded.add(it) }
        )
        advanceUntilIdle()

        viewModel.onInputChange("   ")
        viewModel.capture()
        advanceUntilIdle()

        assertTrue(recorded.isEmpty())
    }

    @Test
    fun `сбой repository add не вызывает onRecorded и даёт SAVE_FAILED`() = runTest {
        val recorded = mutableListOf<Recording>()
        val viewModel = InboxViewModel(
            FailingSaveRepository(),
            this,
            onRecorded = { recorded.add(it) }
        )
        advanceUntilIdle()

        viewModel.onInputChange("Не потерять")
        viewModel.capture()
        advanceUntilIdle()

        assertTrue(recorded.isEmpty())
        assertEquals(InboxViewModel.UiError.SAVE_FAILED, viewModel.state.value.error)
    }

    @Test
    fun `исключение в onRecorded не ломает сохранение`() = runTest {
        val viewModel = InboxViewModel(
            InMemoryInboxRepository(),
            this,
            onRecorded = { throw IllegalStateException("proposal down") }
        )
        advanceUntilIdle()

        viewModel.onInputChange("Сохранено несмотря на сбой")
        viewModel.capture()
        advanceUntilIdle()

        assertEquals("", viewModel.state.value.input)
        assertEquals(1, viewModel.state.value.records.size)
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `setFilter меняет filter и visibleRecords`() = runTest {
        val repository = InMemoryInboxRepository()
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()
        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()
        viewModel.onInputChange("Идея: приложение для учёта воды")
        viewModel.capture()
        advanceUntilIdle()

        viewModel.setFilter(InboxFilter.TASK)
        advanceUntilIdle()

        assertEquals(InboxFilter.TASK, viewModel.state.value.filter)
        assertEquals(1, viewModel.state.value.visibleRecords.size)
        assertEquals(ThoughtType.TASK, viewModel.state.value.visibleRecords.single().label.type)
        assertEquals(2, viewModel.state.value.records.size)

        viewModel.setFilter(InboxFilter.ALL)
        assertEquals(2, viewModel.state.value.visibleRecords.size)
    }

    @Test
    fun `фильтр сохраняется после capture confirm delete и retry`() = runTest {
        val repository = InMemoryInboxRepository()
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()
        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()
        val id = viewModel.state.value.records.single().id
        viewModel.setFilter(InboxFilter.TASK)

        viewModel.onInputChange("Купить молоко, хлеб")
        viewModel.capture()
        advanceUntilIdle()
        assertEquals(InboxFilter.TASK, viewModel.state.value.filter)
        assertEquals(1, viewModel.state.value.visibleRecords.size)
        assertEquals(id, viewModel.state.value.visibleRecords.single().id)

        viewModel.requestConfirm(id)
        advanceUntilIdle()
        viewModel.confirm(id)
        advanceUntilIdle()
        assertEquals(InboxFilter.TASK, viewModel.state.value.filter)
        assertEquals(1, viewModel.state.value.visibleRecords.size)

        viewModel.retry()
        advanceUntilIdle()
        assertEquals(InboxFilter.TASK, viewModel.state.value.filter)
        assertEquals(1, viewModel.state.value.visibleRecords.size)

        viewModel.requestConfirm(id)
        advanceUntilIdle()
        viewModel.delete(id)
        advanceUntilIdle()
        assertEquals(InboxFilter.TASK, viewModel.state.value.filter)
        assertTrue(viewModel.state.value.visibleRecords.isEmpty())
        assertEquals(1, viewModel.state.value.records.size)
    }

    @Test
    fun `cycleLabel вперёд меняет только тип метки и персистится`() = runTest {
        val repository = InMemoryInboxRepository()
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()
        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()
        val before = viewModel.state.value.records.single()
        val originalLabel = before.label

        viewModel.cycleLabel(before.id, forward = true)
        advanceUntilIdle()

        val after = repository.getById(before.id)!!
        assertEquals(ThoughtType.IDEA, after.label.type)
        assertEquals(originalLabel.confidence, after.label.confidence)
        assertEquals(originalLabel.source, after.label.source)
        assertEquals(before.text, after.text)
        assertEquals(before.confirmed, after.confirmed)
        assertEquals(before.retention, after.retention)
        assertEquals(ThoughtType.IDEA, viewModel.state.value.records.single().label.type)
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `cycleLabel назад меняет тип метки`() = runTest {
        val repository = InMemoryInboxRepository()
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()
        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()
        val before = viewModel.state.value.records.single()
        assertEquals(ThoughtType.TASK, before.label.type)

        viewModel.cycleLabel(before.id, forward = false)
        advanceUntilIdle()

        val after = repository.getById(before.id)!!
        assertEquals(ThoughtType.LIST, after.label.type)
        assertEquals(ThoughtType.LIST, viewModel.state.value.records.single().label.type)
    }

    @Test
    fun `серия из четырёх свайпов возвращает исходный тип`() = runTest {
        val repository = InMemoryInboxRepository()
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()
        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()
        val id = viewModel.state.value.records.single().id

        repeat(4) {
            viewModel.cycleLabel(id, forward = true)
            advanceUntilIdle()
        }

        assertEquals(ThoughtType.TASK, repository.getById(id)!!.label.type)
    }

    @Test
    fun `cycleLabel у подтверждённой записи разрешён и не снимает confirmed и RETAINED`() = runTest {
        val repository = InMemoryInboxRepository()
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()
        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()
        val id = viewModel.state.value.records.single().id
        viewModel.requestConfirm(id)
        advanceUntilIdle()
        viewModel.confirm(id)
        advanceUntilIdle()

        viewModel.cycleLabel(id, forward = true)
        advanceUntilIdle()

        val after = repository.getById(id)!!
        assertEquals(ThoughtType.IDEA, after.label.type)
        assertTrue(after.confirmed)
        assertEquals(Retention.RETAINED, after.retention)
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `сбой updateLabel даёт ACTION_FAILED и метку не меняет`() = runTest {
        val repository = FailingUpdateLabelRepository()
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()
        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()
        val before = viewModel.state.value.records.single()

        viewModel.cycleLabel(before.id, forward = true)
        advanceUntilIdle()

        assertEquals(InboxViewModel.UiError.ACTION_FAILED, viewModel.state.value.error)
        assertEquals(ThoughtType.TASK, repository.getById(before.id)!!.label.type)
        assertEquals(ThoughtType.TASK, viewModel.state.value.records.single().label.type)
    }

    @Test
    fun `cycleLabel отсутствующей записи без ошибки и без изменений`() = runTest {
        val repository = InMemoryInboxRepository()
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()

        viewModel.cycleLabel("нет-такой", forward = true)
        advanceUntilIdle()

        assertNull(viewModel.state.value.error)
        assertTrue(viewModel.state.value.records.isEmpty())
    }

    @Test
    fun `cycleLabel на несовпадающий тип убирает запись из visibleRecords`() = runTest {
        val repository = InMemoryInboxRepository()
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()
        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()
        val id = viewModel.state.value.records.single().id
        viewModel.setFilter(InboxFilter.TASK)
        assertEquals(1, viewModel.state.value.visibleRecords.size)

        viewModel.cycleLabel(id, forward = true)
        advanceUntilIdle()

        assertEquals(ThoughtType.IDEA, viewModel.state.value.records.single().label.type)
        assertTrue(viewModel.state.value.visibleRecords.isEmpty())
        assertEquals(1, viewModel.state.value.records.size)
    }

    @Test
    fun `серия быстрых свайпов с задержкой getById не теряет шаг`() = runTest {
        val repository = DelayedGetByIdInboxRepository()
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()
        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()
        val before = viewModel.state.value.records.single()
        assertEquals(ThoughtType.TASK, before.label.type)
        val expected = nextThoughtType(nextThoughtType(ThoughtType.TASK, true), true)

        viewModel.cycleLabel(before.id, forward = true)
        viewModel.cycleLabel(before.id, forward = true)
        advanceUntilIdle()

        assertEquals(expected, repository.getById(before.id)!!.label.type)
        assertEquals(expected, viewModel.state.value.records.single().label.type)
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `openDetail открывает существующую запись и closeDetail закрывает`() = runTest {
        val repository = InMemoryInboxRepository()
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()
        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()
        val id = viewModel.state.value.records.single().id

        viewModel.openDetail(id)
        assertEquals(id, viewModel.state.value.detailId)

        viewModel.closeDetail()
        assertNull(viewModel.state.value.detailId)
    }

    @Test
    fun `openDetail несуществующей записи не меняет detailId`() = runTest {
        val viewModel = InboxViewModel(InMemoryInboxRepository(), this)
        advanceUntilIdle()

        viewModel.openDetail("нет-такой")

        assertNull(viewModel.state.value.detailId)
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `delete текущей detail-записи сбрасывает detailId`() = runTest {
        val repository = InMemoryInboxRepository()
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()
        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()
        val id = viewModel.state.value.records.single().id
        viewModel.requestConfirm(id)
        advanceUntilIdle()
        viewModel.confirm(id)
        advanceUntilIdle()
        viewModel.openDetail(id)
        assertEquals(id, viewModel.state.value.detailId)

        viewModel.requestConfirm(id)
        advanceUntilIdle()
        viewModel.delete(id)
        advanceUntilIdle()

        assertNull(viewModel.state.value.detailId)
    }

    @Test
    fun `delete другой записи не сбрасывает detailId текущей`() = runTest {
        val repository = InMemoryInboxRepository()
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()
        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()
        viewModel.onInputChange("Купить молоко, хлеб")
        viewModel.capture()
        advanceUntilIdle()
        val records = viewModel.state.value.records
        assertEquals(2, records.size)
        val current = records.first { it.text == "Позвонить маме" }
        val other = records.first { it.text == "Купить молоко, хлеб" }

        listOf(current.id, other.id).forEach { id ->
            viewModel.requestConfirm(id)
            advanceUntilIdle()
            viewModel.confirm(id)
            advanceUntilIdle()
        }
        viewModel.openDetail(current.id)
        assertEquals(current.id, viewModel.state.value.detailId)

        viewModel.requestConfirm(other.id)
        advanceUntilIdle()
        viewModel.delete(other.id)
        advanceUntilIdle()

        assertEquals(current.id, viewModel.state.value.detailId)
        assertEquals(1, viewModel.state.value.records.size)
        assertEquals(current.id, viewModel.state.value.records.single().id)
    }

    @Test
    fun `confirm не сбрасывает detailId`() = runTest {
        val repository = InMemoryInboxRepository()
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()
        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()
        val id = viewModel.state.value.records.single().id
        viewModel.openDetail(id)

        viewModel.requestConfirm(id)
        advanceUntilIdle()
        viewModel.confirm(id)
        advanceUntilIdle()

        assertEquals(id, viewModel.state.value.detailId)
        assertTrue(viewModel.state.value.records.single().confirmed)
    }

    @Test
    fun `setFilter capture и reload не сбрасывают detailId`() = runTest {
        val repository = InMemoryInboxRepository()
        val viewModel = InboxViewModel(repository, this)
        advanceUntilIdle()
        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()
        val id = viewModel.state.value.records.single().id
        viewModel.openDetail(id)

        viewModel.setFilter(InboxFilter.TASK)
        viewModel.onInputChange("Купить молоко, хлеб")
        viewModel.capture()
        advanceUntilIdle()
        viewModel.retry()
        advanceUntilIdle()

        assertEquals(id, viewModel.state.value.detailId)
        assertEquals(2, viewModel.state.value.records.size)
    }

    @Test
    fun `напоминания загружаются после load и reload`() = runTest {
        val reminders = InMemoryReminderRepository()
        reminders.add(reminder("rem-1", "r-1"))
        val viewModel = InboxViewModel(
            InMemoryInboxRepository(),
            this,
            reminderRepository = reminders
        )
        advanceUntilIdle()
        assertEquals(listOf("rem-1"), viewModel.state.value.reminders.map { it.id })

        reminders.add(reminder("rem-2", "r-2"))
        viewModel.onInputChange("Позвонить маме")
        viewModel.capture()
        advanceUntilIdle()

        assertEquals(listOf("rem-1", "rem-2"), viewModel.state.value.reminders.map { it.id })
    }

    @Test
    fun `без reminderRepository напоминания пусты и ошибки нет`() = runTest {
        val viewModel = InboxViewModel(InMemoryInboxRepository(), this)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.reminders.isEmpty())
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `сбой reminderRepository не ставит ошибку и даёт пустые напоминания`() = runTest {
        val viewModel = InboxViewModel(
            InMemoryInboxRepository(),
            this,
            reminderRepository = FailingReminderListRepository()
        )
        advanceUntilIdle()
        assertTrue(viewModel.state.value.reminders.isEmpty())
        assertNull(viewModel.state.value.error)

        viewModel.onInputChange("Купить молоко")
        viewModel.capture()
        advanceUntilIdle()
        assertEquals(1, viewModel.state.value.records.size)
        assertTrue(viewModel.state.value.reminders.isEmpty())
        assertNull(viewModel.state.value.error)
    }

    private fun reminder(id: String, recordingId: String) = Reminder(
        id = id,
        recordingId = recordingId,
        text = "Напоминание",
        dueAtMillisZoned = 1_800_000_000_000L,
        timeZone = "UTC",
        state = ReminderState.SET,
        createdAt = 1_000L,
        updatedAt = 1_000L
    )
}

private class FakeLinkCounter(private val links: Int) : RecordingLinkCounter {
    override suspend fun openLinks(recordingId: String): Int = links
}

private class ThrowingLinkCounter(private val error: Exception) : RecordingLinkCounter {
    override suspend fun openLinks(recordingId: String): Int {
        throw error
    }
}

private class FailingSaveRepository : InboxRepository {
    override suspend fun add(recording: Recording) {
        throw IllegalStateException("disk")
    }

    override suspend fun all(): List<Recording> = emptyList()

    override suspend fun getById(id: String): Recording? = null

    override suspend fun confirm(id: String) {
    }

    override suspend fun delete(id: String) {
    }
}

private class FailingLoadRepository : InboxRepository {
    var fail = true

    override suspend fun add(recording: Recording) {
    }

    override suspend fun all(): List<Recording> {
        if (fail) throw IllegalStateException("db down")
        return emptyList()
    }

    override suspend fun getById(id: String): Recording? = null

    override suspend fun confirm(id: String) {
    }

    override suspend fun delete(id: String) {
    }
}

private class FailAfterAddRepository : InboxRepository {
    val added = mutableListOf<Recording>()

    override suspend fun add(recording: Recording) {
        added.add(recording)
    }

    override suspend fun all(): List<Recording> {
        if (added.isNotEmpty()) throw IllegalStateException("reload failed")
        return emptyList()
    }

    override suspend fun getById(id: String): Recording? = added.firstOrNull { it.id == id }

    override suspend fun confirm(id: String) {
    }

    override suspend fun delete(id: String) {
    }
}

private class FailingReloadAfterDeleteRepository : InboxRepository {
    private val items = mutableListOf<Recording>()
    private var failReload = false

    override suspend fun add(recording: Recording) {
        items.add(0, recording)
    }

    override suspend fun all(): List<Recording> {
        if (failReload) throw IllegalStateException("reload failed")
        return items.toList()
    }

    override suspend fun getById(id: String): Recording? = items.firstOrNull { it.id == id }

    override suspend fun confirm(id: String) {
        val index = items.indexOfFirst { it.id == id }
        if (index != -1) {
            items[index] = items[index].copy(confirmed = true, retention = Retention.RETAINED)
        }
    }

    override suspend fun delete(id: String) {
        items.removeAll { it.id == id }
        failReload = true
    }
}

private class FailingUpdateLabelRepository : InboxRepository {
    private val delegate = InMemoryInboxRepository()
    var failUpdateLabel = true

    override suspend fun add(recording: Recording) = delegate.add(recording)
    override suspend fun all(): List<Recording> = delegate.all()
    override suspend fun getById(id: String): Recording? = delegate.getById(id)
    override suspend fun confirm(id: String) = delegate.confirm(id)
    override suspend fun delete(id: String) = delegate.delete(id)

    override suspend fun updateLabel(id: String, label: LabelProposal) {
        if (failUpdateLabel) throw IllegalStateException("updateLabel failed")
        delegate.updateLabel(id, label)
    }
}
private class FailingReminderListRepository : ReminderRepository {
    override suspend fun add(reminder: Reminder) = Unit
    override suspend fun update(reminder: Reminder) = Unit
    override suspend fun delete(id: String) = Unit
    override suspend fun all(): List<Reminder> = throw IllegalStateException("reminders down")
    override suspend fun getById(id: String): Reminder? = null
}

private class DelayedGetByIdInboxRepository : InboxRepository {
    private val delegate = InMemoryInboxRepository()
    override suspend fun add(recording: Recording) = delegate.add(recording)
    override suspend fun all(): List<Recording> = delegate.all()
    override suspend fun getById(id: String): Recording? {
        delay(50)
        return delegate.getById(id)
    }
    override suspend fun confirm(id: String) = delegate.confirm(id)
    override suspend fun delete(id: String) = delegate.delete(id)
    override suspend fun updateLabel(id: String, label: LabelProposal) =
        delegate.updateLabel(id, label)
}