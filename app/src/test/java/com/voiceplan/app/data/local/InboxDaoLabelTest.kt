package com.voiceplan.app.data.local

import androidx.room.Room
import com.voiceplan.app.data.RoomInboxRepository
import com.voiceplan.app.domain.LabelProposal
import com.voiceplan.app.domain.LabelSource
import com.voiceplan.app.domain.Recording
import com.voiceplan.app.domain.Retention
import com.voiceplan.app.domain.ThoughtType
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class InboxDaoLabelTest {

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            AppDatabase::class.java
        )
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `updateLabel меняет только метку и сохраняет остальные поля`() = runTest {
        val repository = repository()
        repository.add(recording("r-1"))

        repository.updateLabel(
            "r-1",
            LabelProposal(ThoughtType.IDEA, 90, LabelSource.BATCH)
        )

        val updated = repository.getById("r-1")
        assertNotNull(updated)
        assertEquals("r-1", updated!!.id)
        assertEquals("Купить молоко", updated.text)
        assertEquals(ThoughtType.IDEA, updated.label.type)
        assertEquals(90, updated.label.confidence)
        assertEquals(LabelSource.BATCH, updated.label.source)
        assertEquals(1_700_000_000_000L, updated.createdAt)
        assertEquals(Retention.UNTIL_CONFIRMED, updated.retention)
        assertFalse(updated.confirmed)

        val all = repository.all()
        assertEquals(1, all.size)
        assertEquals(updated, all.single())
    }

    @Test
    fun `updateLabel для несуществующего id ничего не меняет`() = runTest {
        val repository = repository()
        repository.add(recording("r-1"))

        repository.updateLabel(
            "absent",
            LabelProposal(ThoughtType.IDEA, 90, LabelSource.BATCH)
        )

        val stored = repository.getById("r-1")!!
        assertEquals(ThoughtType.TASK, stored.label.type)
        assertEquals(76, stored.label.confidence)
        assertEquals(LabelSource.RULES, stored.label.source)
        assertEquals(1, repository.all().size)
        assertNull(repository.getById("absent"))
    }

    @Test
    fun `версия базы данных равна 6`() {
        assertEquals(6, db.openHelper.writableDatabase.version)
    }

    private fun TestScope.repository() =
        RoomInboxRepository(db.inboxDao(), UnconfinedTestDispatcher(testScheduler))

    private fun recording(id: String) = Recording(
        id = id,
        text = "Купить молоко",
        label = LabelProposal(ThoughtType.TASK, 76, LabelSource.RULES),
        createdAt = 1_700_000_000_000L,
        retention = Retention.UNTIL_CONFIRMED,
        confirmed = false
    )
}