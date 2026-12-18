package com.voiceplan.app.inbox

import com.voiceplan.app.domain.LabelProposal
import com.voiceplan.app.domain.LabelSource
import com.voiceplan.app.domain.Recording
import com.voiceplan.app.domain.ThoughtType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InboxFilterTest {

    private fun recording(id: String, type: ThoughtType) = Recording(
        id = id,
        text = "Текст $id",
        label = LabelProposal(type, 85, LabelSource.RULES),
        createdAt = 1_000L
    )

    @Test
    fun `matchesFilter ALL пропускает любой тип`() {
        for (type in ThoughtType.entries) {
            assertTrue(matchesFilter(recording("r", type), InboxFilter.ALL))
        }
    }

    @Test
    fun `matchesFilter сверяет тип метки`() {
        assertTrue(matchesFilter(recording("r", ThoughtType.TASK), InboxFilter.TASK))
        assertTrue(matchesFilter(recording("r", ThoughtType.IDEA), InboxFilter.IDEA))
        assertTrue(matchesFilter(recording("r", ThoughtType.FACT), InboxFilter.FACT))
        assertTrue(matchesFilter(recording("r", ThoughtType.LIST), InboxFilter.LIST))
        assertFalse(matchesFilter(recording("r", ThoughtType.TASK), InboxFilter.IDEA))
        assertFalse(matchesFilter(recording("r", ThoughtType.LIST), InboxFilter.TASK))
    }

    @Test
    fun `filterRecords на пустом списке даёт пустой`() {
        for (filter in InboxFilter.entries) {
            assertTrue(filterRecords(emptyList(), filter).isEmpty())
        }
    }

    @Test
    fun `filterRecords сохраняет порядок и отбирает нужный тип`() {
        val records = listOf(
            recording("r1", ThoughtType.TASK),
            recording("r2", ThoughtType.IDEA),
            recording("r3", ThoughtType.TASK),
            recording("r4", ThoughtType.LIST),
            recording("r5", ThoughtType.FACT)
        )
        assertEquals(records, filterRecords(records, InboxFilter.ALL))
        assertEquals(listOf("r1", "r3"), filterRecords(records, InboxFilter.TASK).map { it.id })
        assertEquals(listOf("r2"), filterRecords(records, InboxFilter.IDEA).map { it.id })
        assertEquals(listOf("r5"), filterRecords(records, InboxFilter.FACT).map { it.id })
        assertEquals(listOf("r4"), filterRecords(records, InboxFilter.LIST).map { it.id })
    }

    @Test
    fun `nextThoughtType идёт по кругу вперёд`() {
        assertEquals(ThoughtType.IDEA, nextThoughtType(ThoughtType.TASK, forward = true))
        assertEquals(ThoughtType.FACT, nextThoughtType(ThoughtType.IDEA, forward = true))
        assertEquals(ThoughtType.LIST, nextThoughtType(ThoughtType.FACT, forward = true))
        assertEquals(ThoughtType.TASK, nextThoughtType(ThoughtType.LIST, forward = true))
    }

    @Test
    fun `nextThoughtType идёт по кругу назад`() {
        assertEquals(ThoughtType.LIST, nextThoughtType(ThoughtType.TASK, forward = false))
        assertEquals(ThoughtType.TASK, nextThoughtType(ThoughtType.IDEA, forward = false))
        assertEquals(ThoughtType.IDEA, nextThoughtType(ThoughtType.FACT, forward = false))
        assertEquals(ThoughtType.FACT, nextThoughtType(ThoughtType.LIST, forward = false))
    }
}