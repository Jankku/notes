package com.jankku.notes.util

import android.text.Editable
import android.text.Spanned
import android.text.TextPaint
import android.text.style.CharacterStyle
import android.text.style.UpdateAppearance
import androidx.annotation.ColorInt
import androidx.core.text.getSpans

// Unlike BackgroundColorSpan, this isn't included when text is copied to the clipboard
private class HighlightSpan(@param:ColorInt private val color: Int) : CharacterStyle(),
    UpdateAppearance {
    override fun updateDrawState(paint: TextPaint) {
        paint.bgColor = color
    }
}

fun Editable.highlight(pattern: Regex, @ColorInt color: Int) {
    getSpans<HighlightSpan>().forEach { removeSpan(it) }
    pattern.findAll(this).forEach {
        setSpan(
            HighlightSpan(color),
            it.range.first,
            it.range.last + 1,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
    }
}
