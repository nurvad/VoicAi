package com.voiceplan.app.inbox

// Чистые хелперы экрана деталей записи (без Android и русских строк).
// Секции «Будильник» и «Обязательство» отложены (#27-E/F) и здесь не строятся.

// Снимается только префикс «Идея:» (с точностью до регистра букв), как в прототипе;
// другие префиксы (например «Мысль:») и «Идея» без двоеточия не снимаются.
private val IDEA_PREFIX = Regex("^[иИ][дД][еЕ][яЯ]:\\s*")
private const val SHORT_TITLE_MAX = 54
private const val SHORT_TITLE_CUT = 52

fun shortTitle(text: String): String {
    if (text.isEmpty()) return ""
    val withoutPrefix = IDEA_PREFIX.replace(text, "")
    if (withoutPrefix.length <= SHORT_TITLE_MAX) return withoutPrefix
    var cut = SHORT_TITLE_CUT
    if (cut > 0 && Character.isHighSurrogate(withoutPrefix[cut - 1])) {
        cut -= 1
    }
    return withoutPrefix.take(cut).trim() + "…"
}