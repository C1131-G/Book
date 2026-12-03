package com.cibi.task.ui

internal fun nodeTypeLabel(type: String): String =
    when (type) {
        "topic" -> "Topic"
        "book" -> "Book"
        else -> "Note"
    }
