package com.voiceplan.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleProposalGeneratorTest {

    private fun recording(text: String) = Recording(
        id = "r-1",
        text = text,
        label = LabelProposal(ThoughtType.LIST, 85, LabelSource.RULES),
        createdAt = 1L
    )

    private fun generator() = RuleProposalGenerator(now = { 1000L }, newId = { "p-1" })

    @Test
    fun `LIST разбивается по запятым`() {
        val proposals = generator().propose(recording("Купить молоко, хлеб, творог"))
        val proposal = proposals.single()
        assertEquals(ProposalType.LIST, proposal.type)
        assertEquals(listOf("Купить молоко", "хлеб", "творог"), proposal.items)
        assertEquals(ListKind.GROCERIES, proposal.listKind)
        assertEquals("Покупки", proposal.name)
        assertEquals(ProposalStatus.PENDING, proposal.status)
        assertEquals("rules-v1", proposal.model)
        assertEquals("r-1", proposal.recordingId)
        assertEquals(1000L, proposal.createdAt)
    }

    @Test
    fun `LIST разбивается по слову и`() {
        val proposals = generator().propose(recording("молоко и хлеб и творог"))
        val proposal = proposals.single()
        assertEquals(ProposalType.LIST, proposal.type)
        assertEquals(listOf("молоко", "хлеб", "творог"), proposal.items)
    }

    @Test
    fun `LIST разбивается по переносам строк`() {
        val proposals = generator().propose(recording("Список:\nмолоко\nхлеб"))
        val proposal = proposals.single()
        assertEquals(ProposalType.LIST, proposal.type)
        assertEquals("Список", proposal.name)
        assertEquals(listOf("молоко", "хлеб"), proposal.items)
    }

    @Test
    fun `пустые и пробельные части отбрасываются`() {
        val proposals = generator().propose(recording("Купить молоко, , хлеб;  "))
        val proposal = proposals.single()
        assertEquals(ProposalType.LIST, proposal.type)
        assertEquals(listOf("Купить молоко", "хлеб"), proposal.items)
    }

    @Test
    fun `один пункт даёт TASK fallback`() {
        val proposals = generator().propose(recording("Купить молоко"))
        val proposal = proposals.single()
        assertEquals(ProposalType.TASK, proposal.type)
        assertEquals("Купить молоко", proposal.name)
        assertTrue(proposal.items.isEmpty())
    }

    @Test
    fun `TASK получается для записи без признаков списка`() {
        val proposals = generator().propose(recording("Позвонить в сервис завтра"))
        val proposal = proposals.single()
        assertEquals(ProposalType.TASK, proposal.type)
        assertEquals("Позвонить в сервис завтра", proposal.name)
        assertEquals(ListKind.TASKS, proposal.listKind)
        assertTrue(proposal.items.isEmpty())
    }

    @Test
    fun `пустая и пробельная запись не даёт предложений`() {
        assertTrue(generator().propose(recording("")).isEmpty())
        assertTrue(generator().propose(recording("   \n  ")).isEmpty())
    }

    @Test
    fun `шапка до двоеточия становится именем списка`() {
        val proposals = generator().propose(recording("Продукты на неделю: молоко, хлеб, яйца"))
        val proposal = proposals.single()
        assertEquals(ProposalType.LIST, proposal.type)
        assertEquals("Продукты на неделю", proposal.name)
        assertEquals(listOf("молоко", "хлеб", "яйца"), proposal.items)
        assertEquals(ListKind.GROCERIES, proposal.listKind)
    }

    @Test
    fun `LIST разбивается по слову и без учёта регистра`() {
        val proposals = generator().propose(recording("Купить хлеб И молоко"))
        val proposal = proposals.single()
        assertEquals(ProposalType.LIST, proposal.type)
        assertEquals(listOf("Купить хлеб", "молоко"), proposal.items)
    }

    @Test
    fun `Индия внутри слова не делится`() {
        val proposals = generator().propose(recording("Купить молоко, Индия"))
        val proposal = proposals.single()
        assertEquals(ProposalType.LIST, proposal.type)
        assertEquals(listOf("Купить молоко", "Индия"), proposal.items)
    }

    @Test
    fun `без маркеров покупок список получает kind TASKS и имя по умолчанию`() {
        val proposals = generator().propose(recording("Список дел, позвонить, написать"))
        val proposal = proposals.single()
        assertEquals(ProposalType.LIST, proposal.type)
        assertEquals(ListKind.TASKS, proposal.listKind)
        assertEquals("Дела", proposal.name)
        assertEquals(listOf("Список дел", "позвонить", "написать"), proposal.items)
    }
}