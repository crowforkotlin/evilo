package crow.evilo.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/** Keeps local selection/IME composition when the owner acknowledges an edit. */
internal class EviloSearchEditor(query: String) {
    var value by mutableStateOf(atEnd(query))
        private set
    private var externalQuery = query

    fun synchronize(query: String): Boolean {
        if (query == externalQuery) return false
        externalQuery = query
        if (query != value.text) value = atEnd(query)
        return true
    }

    fun edit(next: TextFieldValue): Boolean {
        val textChanged = next.text != value.text
        value = next
        return textChanged
    }

    fun pickHistory(query: String) {
        value = atEnd(query)
    }

    fun enterFocus() {
        value = value.copy(selection = TextRange(value.text.length), composition = null)
    }

    companion object {
        fun atEnd(query: String) = TextFieldValue(query, selection = TextRange(query.length))
    }
}
