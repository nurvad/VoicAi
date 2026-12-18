package com.voiceplan.app.inbox

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordDetailTest {

    @Test
    fun `текст без префикса возвращается как есть`() {
        assertEquals("Позвонить маме", shortTitle("Позвонить маме"))
    }

    @Test
    fun `префикс Идея в обоих регистрах убирается`() {
        assertEquals("приложение для учёта воды", shortTitle("Идея: приложение для учёта воды"))
        assertEquals("приложение для учёта воды", shortTitle("идея: приложение для учёта воды"))
        assertEquals("мысль без пробела", shortTitle("Идея:мысль без пробела"))
    }

    @Test
    fun `длина 54 остаётся без изменений`() {
        val text = "а".repeat(54)
        assertEquals(text, shortTitle(text))
    }

    @Test
    fun `длина больше 54 обрезается до 52 с многоточием`() {
        val text = "б".repeat(55)
        val result = shortTitle(text)
        assertEquals("б".repeat(52) + "…", result)
        assertEquals(53, result.length)
    }

    @Test
    fun `обрезка убирает пробел перед многоточием`() {
        val text = "в".repeat(51) + " " + "г".repeat(10)
        assertEquals("в".repeat(51) + "…", shortTitle(text))
    }

    @Test
    fun `пустая строка даёт пустую`() {
        assertEquals("", shortTitle(""))
    }

    @Test
    fun `суррогатная пара на границе обрезки не разрезается`() {
        val emoji = "\uD83D\uDE00"
        val tail = "хвост текста"
        val prefix = "а".repeat(51)
        val result = shortTitle(prefix + emoji + tail)
        assertEquals(prefix + "…", result)
        assertTrue(!Character.isHighSurrogate(result[result.length - 2]))

        val prefix2 = "в".repeat(52)
        val result2 = shortTitle(prefix2 + emoji + tail)
        assertEquals(prefix2 + "…", result2)
    }

    @Test
    fun `снимается только префикс Идея с двоеточием`() {
        assertEquals("текст", shortTitle("ИДЕЯ: текст"))
        assertEquals("текст", shortTitle("иДеЯ:текст"))
        assertEquals("Мысль: текст", shortTitle("Мысль: текст"))
        assertEquals("Идея без двоеточия", shortTitle("Идея без двоеточия"))
    }
}