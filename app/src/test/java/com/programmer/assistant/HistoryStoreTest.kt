package com.programmer.assistant

import com.programmer.assistant.data.AiProvider
import com.programmer.assistant.data.HistoryEntry
import com.programmer.assistant.data.HistoryStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class HistoryStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun addReloadDeleteAndClearHistory() {
        val file = File(tempFolder.root, "history.json")
        val store = HistoryStore(file, maxEntries = 2)

        val e1 = HistoryEntry("1", "طلب أول", "رد أول", AiProvider.GEMINI, "gemini-2.5-flash", 100L)
        val e2 = HistoryEntry("2", "طلب ثاني", "رد ثاني", AiProvider.GROQ, "llama-3.3-70b-versatile", 200L)
        val e3 = HistoryEntry("3", "طلب ثالث", "رد ثالث", AiProvider.OPENROUTER, "openrouter/auto", 300L)

        store.add(e1)
        store.add(e2)
        store.add(e3)

        val reloaded = store.loadAll()
        assertEquals(2, reloaded.size)
        assertEquals("3", reloaded[0].id)
        assertEquals(AiProvider.OPENROUTER, reloaded[0].provider)
        assertEquals("2", reloaded[1].id)

        store.delete("3")
        assertEquals(1, store.loadAll().size)

        store.clear()
        assertTrue(store.loadAll().isEmpty())
    }
}
