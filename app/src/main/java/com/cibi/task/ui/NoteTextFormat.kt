package com.cibi.task.ui

import android.graphics.Typeface
import android.text.Html
import android.text.SpannableString
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.text.style.URLSpan
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
private data class NoteText(
    val format: String = "cnot-rich-v1",
    val text: String,
    val spans: List<NoteSpan>,
)

@Serializable
private data class NoteSpan(
    val type: String,
    val start: Int,
    val end: Int,
    val value: String = "",
)

private val noteJson = Json { ignoreUnknownKeys = true }

internal fun encodeNoteText(text: Spanned): String {
    val spans = mutableListOf<NoteSpan>()
    for (span in text.getSpans(0, text.length, Any::class.java)) {
        val start = text.getSpanStart(span)
        val end = text.getSpanEnd(span)
        if (start < 0 || end <= start) continue
        when (span) {
            is StyleSpan -> if (span.style and Typeface.BOLD != 0) spans += NoteSpan("bold", start, end)
            is RelativeSizeSpan -> spans += NoteSpan("heading", start, end)
            is URLSpan -> spans += NoteSpan("link", start, end, span.url)
        }
    }
    return noteJson.encodeToString(NoteText(text = text.toString(), spans = spans))
}

internal fun decodeNoteText(body: String): Spanned {
    val document = runCatching { noteJson.decodeFromString<NoteText>(body) }.getOrNull()
    if (document?.format != "cnot-rich-v1") return Html.fromHtml(body, Html.FROM_HTML_MODE_COMPACT)
    return SpannableString(document.text).apply {
        for (span in document.spans) {
            if (span.start < 0 || span.end > length || span.start >= span.end) continue
            val value =
                when (span.type) {
                    "bold" -> StyleSpan(Typeface.BOLD)
                    "heading" -> RelativeSizeSpan(1.4f)
                    "link" -> URLSpan(span.value)
                    else -> null
                }
            if (value != null) setSpan(value, span.start, span.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }
}
