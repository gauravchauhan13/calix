package com.example.inputmonitor.platform.ime

import android.content.Context
import android.content.SharedPreferences

/**
 * Manages manually added personal dictionary words separately from automatically learned words.
 * Bounded to prevent unbounded memory/storage growth and strictly blocks sensitive contexts.
 */
internal class PersonalDictionary(context: Context) {
    private val prefs: SharedPreferences? = runCatching {
        (context.applicationContext ?: context).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }.getOrNull()

    fun getCustomWords(): List<String> =
        (prefs?.getStringSet(KEY_CUSTOM_WORDS, emptySet()) ?: emptySet())
            .filter { it.isNotBlank() }
            .sortedWith(String.CASE_INSENSITIVE_ORDER)

    fun addCustomWord(word: String): Boolean {
        val cleaned = word.trim()
        if (cleaned.length < 2 || cleaned.any { it.isWhitespace() }) return false
        val p = prefs ?: return false
        val updated = (p.getStringSet(KEY_CUSTOM_WORDS, emptySet()) ?: emptySet()).toMutableSet()
        val added = updated.add(cleaned)
        if (added) {
            p.edit().putStringSet(KEY_CUSTOM_WORDS, updated).apply()
        }
        return added
    }

    fun removeCustomWord(word: String): Boolean {
        val p = prefs ?: return false
        val updated = (p.getStringSet(KEY_CUSTOM_WORDS, emptySet()) ?: emptySet()).toMutableSet()
        val removed = updated.remove(word)
        if (removed) {
            p.edit().putStringSet(KEY_CUSTOM_WORDS, updated).apply()
        }
        return removed
    }

    fun getLearnedWords(): List<String> =
        (prefs?.getStringSet(KEY_LEARNED_WORDS, emptySet()) ?: emptySet())
            .filter { it.isNotBlank() }
            .sortedWith(String.CASE_INSENSITIVE_ORDER)

    fun learnWord(word: String, allowLearning: Boolean) {
        if (!allowLearning) return
        val cleaned = word.trim()
        if (cleaned.length < 3 || cleaned.length > 32) return
        if (!cleaned.all { it.isLetter() || it == '\'' }) return
        val p = prefs ?: return
        val current = (p.getStringSet(KEY_LEARNED_WORDS, emptySet()) ?: emptySet()).toMutableSet()
        if (cleaned in current) return
        if (current.size >= MAX_LEARNED_WORDS) {
            // Keep bounded by dropping the first lexical entry when full.
            current.firstOrNull()?.let { current.remove(it) }
        }
        current.add(cleaned)
        p.edit().putStringSet(KEY_LEARNED_WORDS, current).apply()
    }

    fun clearLearnedWords() {
        prefs?.edit()?.remove(KEY_LEARNED_WORDS)?.apply()
    }

    fun contains(word: String): Boolean {
        if (word.isBlank()) return false
        val custom = prefs?.getStringSet(KEY_CUSTOM_WORDS, emptySet()) ?: emptySet()
        val learned = prefs?.getStringSet(KEY_LEARNED_WORDS, emptySet()) ?: emptySet()
        return custom.any { it.equals(word, ignoreCase = true) } ||
            learned.any { it.equals(word, ignoreCase = true) }
    }

    fun suggest(prefix: String, limit: Int = 3): List<String> {
        if (prefix.length < 2) return emptyList()
        val custom = prefs?.getStringSet(KEY_CUSTOM_WORDS, emptySet()) ?: emptySet()
        val learned = prefs?.getStringSet(KEY_LEARNED_WORDS, emptySet()) ?: emptySet()
        return (custom + learned)
            .asSequence()
            .filter { it.startsWith(prefix, ignoreCase = true) && !it.equals(prefix, ignoreCase = true) }
            .distinctBy { it.lowercase() }
            .take(limit)
            .toList()
    }

    companion object {
        private const val PREFS_NAME = "calix_personal_dict"
        private const val KEY_CUSTOM_WORDS = "custom_words"
        private const val KEY_LEARNED_WORDS = "learned_words"
        const val MAX_LEARNED_WORDS = 500
    }
}
