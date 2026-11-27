package com.example.inputmonitor.platform.ime

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import java.util.UUID

internal data class ClipboardEntry(
    val id: String,
    val text: String,
    val pinned: Boolean,
    val timestampMs: Long
)

/**
 * Bounded clipboard history manager.
 * - Unpinned entries are kept in memory only (never persisted to disk).
 * - Sensitive clips (EXTRA_IS_SENSITIVE on API 33+) are never captured.
 * - Pinned entries are persisted separately until explicitly deleted or cleared.
 */
internal class ClipboardHistoryManager(context: Context? = null) {
    private val prefs = context?.let {
        runCatching { (it.applicationContext ?: it).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }.getOrNull()
    }

    private val entries = mutableListOf<ClipboardEntry>()

    init {
        loadPinned()
    }

    private fun loadPinned() {
        val raw = prefs?.getStringSet(KEY_PINNED, emptySet()) ?: emptySet()
        raw.forEach { item ->
            val sep = item.indexOf('|')
            if (sep > 0) {
                val id = item.substring(0, sep)
                val text = item.substring(sep + 1)
                if (text.isNotBlank() && entries.none { it.text == text }) {
                    entries.add(ClipboardEntry(id = id, text = text, pinned = true, timestampMs = 0L))
                }
            }
        }
    }

    private fun savePinned() {
        val p = prefs ?: return
        val pinnedSet = entries.filter { it.pinned }.map { "${it.id}|${it.text}" }.toSet()
        p.edit().putStringSet(KEY_PINNED, pinnedSet).apply()
    }

    fun getEntries(): List<ClipboardEntry> =
        entries.sortedWith(compareByDescending<ClipboardEntry> { it.pinned }.thenByDescending { it.timestampMs })

    fun addClip(text: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val cleaned = text.take(MAX_CLIP_LENGTH)
        if (cleaned.isBlank()) return false
        val existing = entries.firstOrNull { it.text == cleaned }
        if (existing != null) {
            entries.remove(existing)
            entries.add(0, existing.copy(timestampMs = nowMs))
            return true
        }
        entries.add(0, ClipboardEntry(id = UUID.randomUUID().toString(), text = cleaned, pinned = false, timestampMs = nowMs))
        enforceBounds()
        return true
    }

    fun captureFromSystemClipboard(context: Context) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = cm.primaryClip ?: return
        val desc = clip.description ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (desc.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false) == true) {
                return
            }
        }
        if (clip.itemCount > 0) {
            val text = clip.getItemAt(0)?.coerceToText(context)?.toString() ?: return
            addClip(text)
        }
    }

    fun togglePin(id: String) {
        val idx = entries.indexOfFirst { it.id == id }
        if (idx < 0) return
        val item = entries[idx]
        entries[idx] = item.copy(pinned = !item.pinned)
        savePinned()
    }

    fun delete(id: String) {
        val removed = entries.removeAll { it.id == id }
        if (removed) savePinned()
    }

    fun clearUnpinned() {
        entries.removeAll { !it.pinned }
    }

    fun clearAll() {
        entries.clear()
        savePinned()
    }

    private fun enforceBounds() {
        val unpinned = entries.filter { !it.pinned }
        if (unpinned.size > MAX_UNPINNED) {
            val toDrop = unpinned.drop(MAX_UNPINNED).map { it.id }.toSet()
            entries.removeAll { it.id in toDrop }
        }
    }

    companion object {
        private const val PREFS_NAME = "calix_clipboard_pinned"
        private const val KEY_PINNED = "pinned_items"
        const val MAX_UNPINNED = 15
        const val MAX_CLIP_LENGTH = 2000
    }
}
