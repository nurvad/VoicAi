package com.voiceplan.app.lists

import com.voiceplan.app.domain.LabelProposal
import com.voiceplan.app.domain.LabelSource
import com.voiceplan.app.domain.ListItem
import com.voiceplan.app.domain.ListItemState
import com.voiceplan.app.domain.ListKind
import com.voiceplan.app.domain.ListSource
import com.voiceplan.app.domain.Recording
import com.voiceplan.app.domain.ThoughtType
import com.voiceplan.app.domain.VoicePlanList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListMetaTest {

    private fun item(
        id: String,
        parentId: String?,
        state: ListItemState = ListItemState.OPEN,
        source: ListSource = ListSource.MANUAL,
        recordingId: String? = null
    ) = ListItem(
        id = id,
        listId = "l1",
        parentId = parentId,
        text = "Пункт $id",
        state = state,
        source = source,
        position = 0,
        recordingId = recordingId
    )

    @Test
    fun `progressFor topLevelOnly не считает подпункты`() {
        val items = listOf(
            item("a", null, ListItemState.DONE),
            item("b", null, ListItemState.OPEN),
            item("c", "a", ListItemState.DONE),
            item("d", "a", ListItemState.OPEN)
        )
        assertEquals(ListsProgress(1, 2), progressFor(items, topLevelOnly = true))
        assertEquals(ListsProgress(2, 4), progressFor(items, topLevelOnly = false))
    }

    @Test
    fun `progressFor пустой список даёт 0 из 0`() {
        assertEquals(ListsProgress(0, 0), progressFor(emptyList(), topLevelOnly = false))
        assertEquals(ListsProgress(0, 0), progressFor(emptyList(), topLevelOnly = true))
    }

    @Test
    fun `progressFor смешанные состояния`() {
        val items = listOf(
            item("a", null, ListItemState.DONE),
            item("b", null, ListItemState.OPEN),
            item("c", null, ListItemState.DONE)
        )
        val progress = progressFor(items, topLevelOnly = false)
        assertEquals(2, progress.done)
        assertEquals(3, progress.total)
        assertEquals(1, progress.open)
    }

    @Test
    fun `progressFraction граничные случаи`() {
        assertEquals(0f, progressFraction(0, 0))
        assertEquals(0.25f, progressFraction(1, 4), 0.0001f)
        assertEquals(1f, progressFraction(5, 4), 0.0001f)
        assertEquals(0f, progressFraction(0, 5), 0.0001f)
    }

    @Test
    fun `isComplete`() {
        assertTrue(!isComplete(ListsProgress(0, 0)))
        assertTrue(!isComplete(ListsProgress(1, 2)))
        assertTrue(isComplete(ListsProgress(2, 2)))
    }

    @Test
    fun `listSourceRef MANUAL даёт Manual`() {
        val list = VoicePlanList("l1", "Продукты", ListKind.GROCERIES, ListSource.MANUAL)
        assertEquals(ListSourceRef.Manual, listSourceRef(list, emptyMap()))
    }

    @Test
    fun `listSourceRef RECORDING использует состояние записи`() {
        val list = VoicePlanList(
            "l1",
            "Из записи",
            ListKind.GROCERIES,
            ListSource.RECORDING,
            recordingId = "r1"
        )
        val unconfirmed = listSourceRef(list, mapOf("r1" to recording("r1", confirmed = false)))
        assertEquals(ListSourceRef.FromRecording(1_000L, false), unconfirmed)

        val confirmedMap = mapOf("r1" to recording("r1", confirmed = true))
        assertEquals(ListSourceRef.FromRecording(1_000L, true), listSourceRef(list, confirmedMap))
    }

    @Test
    fun `listSourceRef RECORDING без записи даёт Unavailable`() {
        val noRecordingId = VoicePlanList(
            "l1",
            "Из записи",
            ListKind.GROCERIES,
            ListSource.RECORDING,
            recordingId = "absent"
        )
        assertEquals(ListSourceRef.Unavailable, listSourceRef(noRecordingId, emptyMap()))
    }

    @Test
    fun `listSourceRef RECORDING без recordingId берёт id списка`() {
        val list = VoicePlanList("l1", "Из записи", ListKind.GROCERIES, ListSource.RECORDING)
        assertEquals(
            ListSourceRef.FromRecording(1_000L, true),
            listSourceRef(list, mapOf("l1" to recording("l1", confirmed = true)))
        )
    }

    @Test
    fun `itemFragment MANUAL пункт даёт null даже при recordingId списка`() {
        val list = VoicePlanList(
            "l1",
            "Из записи",
            ListKind.GROCERIES,
            ListSource.RECORDING,
            recordingId = "r1"
        )
        val item = item("a", null, source = ListSource.MANUAL)
        assertNull(itemFragment(item, list, mapOf("r1" to recording("r1"))))
    }

    @Test
    fun `itemFragment RECORDING confirmed даёт Text`() {
        val list = VoicePlanList(
            "l1",
            "Из записи",
            ListKind.GROCERIES,
            ListSource.RECORDING,
            recordingId = "r1"
        )
        val item = item("a", null, source = ListSource.RECORDING, recordingId = "r1")
        assertEquals(
            ItemFragment.Text,
            itemFragment(item, list, mapOf("r1" to recording("r1", confirmed = true)))
        )
    }

    @Test
    fun `itemFragment RECORDING неподтверждённый даёт Recording`() {
        val list = VoicePlanList(
            "l1",
            "Из записи",
            ListKind.GROCERIES,
            ListSource.RECORDING,
            recordingId = "r1"
        )
        val item = item("a", null, source = ListSource.RECORDING, recordingId = "r1")
        assertEquals(
            ItemFragment.Recording(1_000L),
            itemFragment(item, list, mapOf("r1" to recording("r1", confirmed = false)))
        )
    }

    @Test
    fun `itemFragment без своего recordingId берёт recordingId списка`() {
        val list = VoicePlanList(
            "l1",
            "Из записи",
            ListKind.GROCERIES,
            ListSource.RECORDING,
            recordingId = "r1"
        )
        val item = item("a", null, source = ListSource.RECORDING, recordingId = null)
        assertEquals(
            ItemFragment.Recording(1_000L),
            itemFragment(item, list, mapOf("r1" to recording("r1", confirmed = false)))
        )
    }

    @Test
    fun `itemFragment запись не найдена даёт null`() {
        val list = VoicePlanList(
            "l1",
            "Из записи",
            ListKind.GROCERIES,
            ListSource.RECORDING,
            recordingId = "absent"
        )
        val item = item("a", null, source = ListSource.RECORDING, recordingId = "absent")
        assertNull(itemFragment(item, list, emptyMap()))
    }

    private fun recording(id: String, confirmed: Boolean = false) = Recording(
        id = id,
        text = "Текст записи",
        label = LabelProposal(ThoughtType.TASK, 70, LabelSource.RULES),
        createdAt = 1_000L,
        confirmed = confirmed
    )
}