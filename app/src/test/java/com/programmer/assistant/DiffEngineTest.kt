package com.programmer.assistant

import com.programmer.assistant.data.DiffEngine
import com.programmer.assistant.data.DiffLineType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiffEngineTest {

    @Test
    fun detectsNoChangesForIdenticalText() {
        val text = "line1\nline2\nline3"
        val diff = DiffEngine.compute(text, text)
        assertFalse(diff.hasChanges)
        assertEquals(0, diff.addedCount)
        assertEquals(0, diff.removedCount)
        assertEquals(3, diff.lines.size)
    }

    @Test
    fun detectsAddedAndRemovedLines() {
        val oldText = "fun a() {\n    return 1\n}"
        val newText = "fun a() {\n    return 2\n    // تعليق\n}"
        val diff = DiffEngine.compute(oldText, newText)
        assertTrue(diff.hasChanges)
        assertEquals(1, diff.removedCount)
        assertEquals(2, diff.addedCount)
        assertTrue(diff.lines.any { it.type == DiffLineType.REMOVED && it.content.contains("return 1") })
        assertTrue(diff.lines.any { it.type == DiffLineType.ADDED && it.content.contains("return 2") })
        assertTrue(diff.lines.any { it.type == DiffLineType.ADDED && it.content.contains("تعليق") })
    }

    @Test
    fun treatsNewFileAsAllAdded() {
        val diff = DiffEngine.compute("", "hello\nworld")
        assertTrue(diff.hasChanges)
        assertEquals(2, diff.addedCount)
        assertEquals(0, diff.removedCount)
    }
}
