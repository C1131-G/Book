package com.cibi.task.ui

import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.text.style.URLSpan
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EditorFormattingTest {
    @Test fun boldAndLinkSurviveReopening() {
        val source = SpannableString("Ideas and reference")
        source.setSpan(StyleSpan(Typeface.BOLD), 0, 5, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        source.setSpan(RelativeSizeSpan(1.4f), 0, 5, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        source.setSpan(URLSpan("https://example.org"), 10, 19, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        val saved = encodeNoteText(source)
        val restored = decodeNoteText(saved)
        assertTrue(restored.getSpans(0, restored.length, StyleSpan::class.java).any { it.style == Typeface.BOLD })
        assertTrue(restored.getSpans(0, restored.length, RelativeSizeSpan::class.java).isNotEmpty())
        assertEquals("https://example.org", restored.getSpans(0, restored.length, URLSpan::class.java).single().url)
    }
}
