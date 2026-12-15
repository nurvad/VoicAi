package com.voiceplan.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LabelingRulesTest {

    @Test
    fun `идея в начале строки становится IDEA`() {
        val proposal = LabelingRules.classify("Идея: приложение для учёта воды")
        assertEquals(ThoughtType.IDEA, proposal.type)
        assertEquals(LabelSource.RULES, proposal.source)
    }

    @Test
    fun `мысль в начале строки становится IDEA`() {
        assertEquals(ThoughtType.IDEA, LabelingRules.classify("Мысль о выходных").type)
    }

    @Test
    fun `молоко в любом месте строки становится LIST`() {
        assertEquals(ThoughtType.LIST, LabelingRules.classify("Купить молоко, хлеб и творог").type)
    }

    @Test
    fun `продукты на неделю становится LIST`() {
        assertEquals(ThoughtType.LIST, LabelingRules.classify("Продукты на неделю").type)
    }

    @Test
    fun `без маркеров становится TASK`() {
        assertEquals(ThoughtType.TASK, LabelingRules.classify("Позвонить в сервис завтра").type)
    }

    @Test
    fun `уверенность для фиксированных строк точная`() {
        assertEquals(89, LabelingRules.classify("Идея: приложение для учёта воды").confidence)
        assertEquals(85, LabelingRules.classify("Купить молоко, хлеб и творог").confidence)
        assertEquals(81, LabelingRules.classify("Позвонить в сервис завтра").confidence)
    }

    @Test
    fun `пустая и пробельная строка становится TASK с минимальной уверенностью`() {
        val empty = LabelingRules.classify("")
        assertEquals(ThoughtType.TASK, empty.type)
        assertEquals(76, empty.confidence)

        val blank = LabelingRules.classify("   ")
        assertEquals(ThoughtType.TASK, blank.type)
        assertEquals(76, blank.confidence)
    }

    @Test
    fun `уверенность всегда в диапазоне 0 до 100`() {
        val samples = listOf(
            "Идея",
            "купить молоко",
            "очень длинная строка о том как спланировать неделю и не забыть про хлеб",
            "позвонить",
            "СПИСОК покупок и продуктов на всю неделю начиная с понедельника"
        )
        for (sample in samples) {
            val confidence = LabelingRules.classify(sample).confidence
            assertTrue("conf не в 0..100: $confidence для «$sample»", confidence in 0..100)
        }
    }

    @Test
    fun `FACT правилами не присваивается`() {
        assertEquals(ThoughtType.TASK, LabelingRules.classify("Это факт, что завтра дождь").type)
    }
}