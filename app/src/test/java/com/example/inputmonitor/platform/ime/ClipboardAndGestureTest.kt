package com.example.inputmonitor.platform.ime

import android.view.KeyEvent
import android.view.inputmethod.InputConnection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class ClipboardAndGestureTest {

    @Test
    fun clipboardHistory_pinsDeletesAndClearsUnpinned() {
        val manager = ClipboardHistoryManager(null)
        manager.addClip("first", 100L)
        manager.addClip("second", 200L)
        assertEquals(listOf("second", "first"), manager.getEntries().map { it.text })

        val firstId = manager.getEntries().first { it.text == "first" }.id
        manager.togglePin(firstId)
        // Pinned entry sorts first
        assertEquals("first", manager.getEntries().first().text)

        manager.clearUnpinned()
        assertEquals(listOf("first"), manager.getEntries().map { it.text })

        manager.delete(firstId)
        assertTrue(manager.getEntries().isEmpty())
    }

    @Test
    fun clipboardHistory_enforcesUnpinnedBound() {
        val manager = ClipboardHistoryManager(null)
        for (i in 1..25) {
            manager.addClip("clip-$i", i.toLong())
        }
        assertEquals(ClipboardHistoryManager.MAX_UNPINNED, manager.getEntries().size)
    }

    @Test
    fun keyProcessor_handlesDeleteWordAndMoveCursor() {
        var deletedLen = 0
        val sentKeyCodes = mutableListOf<Int>()
        val ic = Proxy.newProxyInstance(
            InputConnection::class.java.classLoader,
            arrayOf(InputConnection::class.java)
        ) { _, method, args ->
            when (method.name) {
                "getTextBeforeCursor" -> "hello world "
                "deleteSurroundingText" -> {
                    deletedLen = args!![0] as Int
                    true
                }
                "sendKeyEvent" -> {
                    val event = args!![0] as KeyEvent
                    if (event.action == KeyEvent.ACTION_DOWN) {
                        sentKeyCodes.add(event.keyCode)
                    }
                    true
                }
                else -> false
            }
        } as InputConnection

        val processor = KeyProcessor()
        assertTrue(processor.processKey(KeyAction.DeleteWord, ic))
        assertEquals(6, deletedLen) // "world "

        assertTrue(processor.processKey(KeyAction.MoveCursor(-2), ic))
        assertEquals(4, sentKeyCodes.size) // 2x (ACTION_DOWN + ACTION_UP)

        assertFalse(processor.processKey(KeyAction.DeleteWord, null))
    }
}
