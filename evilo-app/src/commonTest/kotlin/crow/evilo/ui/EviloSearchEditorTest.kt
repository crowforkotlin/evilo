package crow.evilo.ui

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EviloSearchEditorTest {
    @Test
    fun initialAndExternallyReplacedQueriesPlaceCursorAtEnd() {
        val editor = EviloSearchEditor("initial")
        assertEquals(TextRange(7), editor.value.selection)
        editor.edit(TextFieldValue("initial", TextRange(1)))
        assertTrue(editor.synchronize("history term"))
        assertEquals(TextRange(12), editor.value.selection)
        assertEquals(null, editor.value.composition)
    }

    @Test
    fun acknowledgingATypedEditPreservesSelectionAndImeComposition() {
        val editor = EviloSearchEditor("abc")
        val edit = TextFieldValue("a中bc", TextRange(2), composition = TextRange(1, 2))
        assertTrue(editor.edit(edit))
        editor.synchronize(edit.text)
        assertEquals(edit, editor.value)
        assertFalse(editor.synchronize(edit.text))
        assertEquals(edit, editor.value)
    }

    @Test
    fun selectionOnlyChangesAreNotReportedAsNewQueries() {
        val editor = EviloSearchEditor("query")
        assertFalse(editor.edit(TextFieldValue("query", TextRange(1, 3))))
        assertFalse(editor.synchronize("query"))
        assertEquals(TextRange(1, 3), editor.value.selection)
    }

    @Test
    fun focusEntryMovesCursorButSubsequentEditsCanMoveItAgain() {
        val editor = EviloSearchEditor("query")
        editor.edit(TextFieldValue("query", TextRange.Zero))
        editor.enterFocus()
        assertEquals(TextRange(5), editor.value.selection)
        editor.edit(TextFieldValue("query", TextRange(2)))
        editor.synchronize("query")
        assertEquals(TextRange(2), editor.value.selection)
    }

    @Test
    fun pickingTheSameHistoryTermStillMovesCursorToEnd() {
        val editor = EviloSearchEditor("query")
        editor.edit(TextFieldValue("query", TextRange.Zero))
        editor.pickHistory("query")
        assertEquals(TextRange(5), editor.value.selection)
        assertFalse(editor.synchronize("query"))
        assertEquals(TextRange(5), editor.value.selection)
    }
}
