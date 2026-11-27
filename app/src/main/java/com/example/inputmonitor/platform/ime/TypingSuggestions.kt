package com.example.inputmonitor.platform.ime

import android.content.Context
import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.textservice.*

/** Transient editor-only suggestions; never persisted or sent to the event publisher. */
internal class TypingSuggestions(
    private val context: Context,
    private val connection: () -> InputConnection?,
    private val personalDictionary: PersonalDictionary = PersonalDictionary(context),
    private val display: (List<String>) -> Unit
) : SpellCheckerSession.SpellCheckerSessionListener {
    private var session: SpellCheckerSession? = null
    private var generation = 0
    private var word = ""
    private var correction: String? = null
    private var enabled = false
    private var allowLearning = false
    private var lastAutocorrect: Pair<String, String>? = null

    fun start(info: EditorInfo?) {
        close()
        val type = info?.inputType ?: 0
        val imeOptions = info?.imeOptions ?: 0
        enabled = SuggestionPolicy.allows(type, imeOptions) && KeyboardPreferences.isSuggestionsEnabled(context)
        allowLearning = enabled &&
            (imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) == 0 &&
            KeyboardPreferences.isPersonalizedLearningEnabled(context)
        if (enabled && KeyboardPreferences.isSpellCheckEnabled(context)) session = runCatching {
            (context.getSystemService(Context.TEXT_SERVICES_MANAGER_SERVICE) as? TextServicesManager)
                ?.newSpellCheckerSession(null, null, this, true)
        }.getOrNull()
    }

    private fun currentWord(): String = runCatching {
        val ic = connection() ?: return@runCatching ""
        if (!ic.getSelectedText(0).isNullOrEmpty() ||
            ic.getTextAfterCursor(1, 0)?.firstOrNull()?.let { it.isLetter() || it == '\'' } == true) {
            return@runCatching ""
        }
        ic.getTextBeforeCursor(64, 0)?.toString()
            ?.takeLastWhile { it.isLetter() || it == '\'' }.orEmpty()
    }.getOrDefault("")

    fun refresh() {
        generation++
        correction = null
        word = if (enabled) currentWord() else ""
        val inPersonal = word.isNotEmpty() && personalDictionary.contains(word)
        correction = if (enabled && !inPersonal && KeyboardPreferences.isAutoCorrectEnabled(context)) {
            LocalSuggestions.correction(word)
        } else null
        val local = if (enabled) {
            (personalDictionary.suggest(word) + LocalSuggestions.suggest(word)).distinct().take(3)
        } else emptyList()
        display(if (enabled) candidates(local) else emptyList())
        if (word.length >= 2 && KeyboardPreferences.isSpellCheckEnabled(context)) runCatching {
            session?.getSuggestions(arrayOf(TextInfo(word, 0, generation)), 3, false)
        }
    }

    fun choose(value: String) {
        if (!enabled || word.isEmpty() || currentWord() != word) return
        val ic = connection() ?: return
        if (!ic.getSelectedText(0).isNullOrEmpty()) return
        ic.beginBatchEdit()
        try {
            if (ic.deleteSurroundingText(word.length, 0)) ic.commitText(value, 1)
        } finally { ic.endBatchEdit() }
        lastAutocorrect = null
        refresh()
    }

    fun correctBeforeSpace() {
        val current = word
        val corr = correction
        if (corr != null && enabled && current.isNotEmpty() && !personalDictionary.contains(current)) {
            val ic = connection() ?: return
            if (!ic.getSelectedText(0).isNullOrEmpty()) return
            ic.beginBatchEdit()
            try {
                if (ic.deleteSurroundingText(current.length, 0)) {
                    ic.commitText(corr, 1)
                    lastAutocorrect = current to corr
                }
            } finally {
                ic.endBatchEdit()
            }
        } else if (enabled && current.isNotEmpty()) {
            personalDictionary.learnWord(current, allowLearning)
            lastAutocorrect = null
        }
    }

    /**
     * Undoes the most recent autocorrection if the user immediately hits Backspace right after the
     * corrected word + space.
     */
    fun tryUndoAutocorrect(): Boolean {
        val (original, corrected) = lastAutocorrect ?: return false
        val ic = connection() ?: return false
        val before = ic.getTextBeforeCursor(corrected.length + 2, 0)?.toString() ?: return false
        val suffix = "$corrected "
        if (!before.endsWith(suffix)) {
            lastAutocorrect = null
            return false
        }
        ic.beginBatchEdit()
        try {
            if (ic.deleteSurroundingText(suffix.length, 0)) {
                ic.commitText(original, 1)
                lastAutocorrect = null
                return true
            }
        } finally {
            ic.endBatchEdit()
        }
        lastAutocorrect = null
        return false
    }

    fun clearUndoState() {
        lastAutocorrect = null
    }

    override fun onGetSuggestions(results: Array<out SuggestionsInfo>?) {
        val result = results?.firstOrNull() ?: return
        if (!enabled || result.sequence != generation || currentWord() != word) return
        val values = ((0 until result.suggestionsCount).mapNotNull { result.getSuggestionAt(it) } +
            personalDictionary.suggest(word) + LocalSuggestions.suggest(word))
            .filter { it.isNotBlank() }.distinct().take(3)
        val inPersonal = personalDictionary.contains(word)
        correction = if (!inPersonal && KeyboardPreferences.isAutoCorrectEnabled(context)) {
            LocalSuggestions.correction(word) ?: values.firstOrNull()?.takeIf {
                result.suggestionsAttributes and SuggestionsInfo.RESULT_ATTR_HAS_RECOMMENDED_SUGGESTIONS != 0 &&
                    result.suggestionsAttributes and SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO != 0
            }
        } else null
        display(candidates(values))
    }

    private fun candidates(values: List<String>): List<String> {
        if (word.isEmpty()) return emptyList()
        val base = (listOf(word) + values).distinct().take(3).toMutableList()
        val emoji = EmojiSearch.suggestForWord(word)
        if (emoji != null && emoji !in base) {
            if (base.size >= 3) base[2] = emoji else base.add(emoji)
        }
        return base
    }

    override fun onGetSentenceSuggestions(results: Array<out SentenceSuggestionsInfo>?) = Unit

    fun close() {
        enabled = false
        generation++
        runCatching { session?.close() }
        session = null
        word = ""
        correction = null
        display(emptyList())
    }
}
