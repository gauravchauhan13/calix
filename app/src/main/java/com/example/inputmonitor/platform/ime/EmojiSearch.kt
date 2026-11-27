package com.example.inputmonitor.platform.ime

import android.content.Context

internal object EmojiSearch {
    private const val PREFS_NAME = "calix_emoji_recents"
    private const val KEY_RECENTS = "recent_list"
    const val MAX_RECENTS = 30

    private val keywordAliases = mapOf(
        "laugh" to listOf("😂", "🤣", "😆", "😹"),
        "lol" to listOf("😂", "🤣", "😆"),
        "love" to listOf("❤️", "😍", "🥰", "💕", "😘"),
        "heart" to listOf("❤️", "🩷", "💖", "💙", "💔"),
        "happy" to listOf("😊", "😄", "😁", "🥳", "🙂"),
        "smile" to listOf("😊", "🙂", "😃", "😄"),
        "sad" to listOf("😢", "😔", "😞", "☹️"),
        "cry" to listOf("😭", "😢", "😿"),
        "angry" to listOf("😡", "😠", "🤬"),
        "cool" to listOf("😎", "🆒"),
        "fire" to listOf("🔥", "❤️‍🔥"),
        "lit" to listOf("🔥"),
        "party" to listOf("🥳", "🎉", "🎊"),
        "congrats" to listOf("🎉", "🥳", "👏"),
        "thanks" to listOf("🙏", "😊", "❤️"),
        "thank" to listOf("🙏", "😊"),
        "please" to listOf("🙏", "🥺"),
        "ok" to listOf("👌", "👍", "✅"),
        "yes" to listOf("👍", "✅", "🙌"),
        "no" to listOf("👎", "❌", "🙅"),
        "clap" to listOf("👏", "🙌"),
        "star" to listOf("⭐", "🌟", "✨"),
        "sun" to listOf("☀️", "🌞", "🌅"),
        "moon" to listOf("🌙", "🌕", "🌚"),
        "coffee" to listOf("☕", "🫖"),
        "tea" to listOf("🍵", "🫖"),
        "pizza" to listOf("🍕"),
        "cake" to listOf("🎂", "🍰", "🧁"),
        "music" to listOf("🎵", "🎶", "🎧"),
        "money" to listOf("💰", "💵", "💸"),
        "time" to listOf("⏰", "⌚", "⌛"),
        "sleep" to listOf("😴", "🥱", "💤"),
        "think" to listOf("🤔"),
        "hug" to listOf("🤗", "🫂"),
        "india" to listOf("🇮🇳", "🙏", "🪔")
    )

    private fun withoutTone(value: String): String {
        val points = value.codePoints().toArray().filter { it !in 0x1F3FB..0x1F3FF }.toIntArray()
        return String(points, 0, points.size)
    }

    fun variants(emoji: String): List<String> {
        val base = withoutTone(emoji)
        return EmojiCatalog.categories.asSequence().flatMap { it.emoji.asSequence() }
            .filter { withoutTone(it) == base }.toList()
    }

    private val descriptions by lazy {
        EmojiCatalog.categories.flatMap { category ->
            category.emoji.map { emoji ->
                emoji to (category.name + " " + description(emoji)).lowercase()
            }
        }
    }

    fun description(emoji: String): String = emoji.codePoints().toArray()
        .filter { it != 0xFE0F && it != 0x200D }
        .joinToString(" ") { Character.getName(it).orEmpty().replace('_', ' ') }
        .ifBlank { emoji }

    fun find(query: String): List<String> {
        val trimmed = query.lowercase().trim()
        if (trimmed.isEmpty()) return emptyList()
        val words = trimmed.split(Regex("\\s+"))
        val aliasMatches = words.flatMap { keywordAliases[it].orEmpty() }
        val unicodeMatches = descriptions
            .filter { (emoji, name) -> trimmed == emoji || words.all { name.contains(it) } }
            .map { it.first }
        return (aliasMatches + unicodeMatches).distinct()
    }

    fun suggestForWord(word: String): String? {
        val lower = word.lowercase().trim()
        if (lower.length < 2) return null
        return keywordAliases[lower]?.firstOrNull()
    }

    fun loadRecents(context: Context): List<String> {
        val raw = runCatching {
            (context.applicationContext ?: context)
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_RECENTS, "")
        }.getOrNull().orEmpty()
        return raw.split("\t").filter { it.isNotBlank() }.take(MAX_RECENTS)
    }

    fun recordRecent(context: Context, emoji: String): List<String> {
        val current = loadRecents(context).toMutableList()
        current.remove(emoji)
        current.add(0, emoji)
        val bounded = current.take(MAX_RECENTS)
        runCatching {
            (context.applicationContext ?: context)
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_RECENTS, bounded.joinToString("\t"))
                .apply()
        }
        return bounded
    }
}
