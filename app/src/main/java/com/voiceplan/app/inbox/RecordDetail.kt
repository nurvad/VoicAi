package com.voiceplan.app.inbox

// Чистые хелперы экрана деталей записи (без Android и русских строк).
// Секции «Будильник» и «Обязательство» отложены (#27-E/F) и здесь не строятся.

private val IDEA_PREFIX = Regex("^[иИ]дея:\\s*")
private const val SHORT_TITLE_MAX = 54
private const val SHORT_TITLE_CUT = 52

fun shortTitle(text: String): String {
    if (text.isEmpty()) return ""
    val withoutPrefix = IDEA_PREFIX.replace(text, "")
    return if (withoutPrefix.length > SHORT_TITLE_MAX) {
        withoutPrefix.take(SHORT_TITLE_CUT).trim() + "…"
    } else {
        withoutPrefix
    }
}