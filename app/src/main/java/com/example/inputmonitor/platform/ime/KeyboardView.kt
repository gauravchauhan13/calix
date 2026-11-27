package com.example.inputmonitor.platform.ime

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.media.AudioManager
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout

/**
 * High-performance, low-latency native Android view for the custom keyboard (DEVELOPMENT_GUIDELINES.md §4).
 *
 * Includes an offline emoji picker using the device's emoji font.
 */
class KeyboardView(
    context: Context,
    private val onKeyAction: (KeyAction) -> Unit
) : LinearLayout(context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var currentLayout: KeyboardLayout? = null
    private var showingEmoji = false
    private var showingLanguagePicker = false
    private var showingClipboard = false
    private var showingQuickMenu = false
    internal var clipboardHistory: ClipboardHistoryManager? = null
    var onVoiceToggle: () -> Unit = {}
    var onPreferencesChanged: () -> Unit = {}
    var isVoiceListening: Boolean = false
    private var suggestions = emptyList<String>()
    var onSuggestion: (String) -> Unit = {}
    var onMedia: (String) -> Unit = {}
    var languageLabel: String = "English"
    var languageOptions: List<String> = emptyList()
    var languageModeLabel: String = ""
    var languagePageLabel: String = ""
    var onLanguageSelected: (Int) -> Unit = {}
    var onToggleLanguageMode: () -> Unit = {}
    var onNextLanguagePage: () -> Unit = {}
    var onDismissKeyboard: () -> Unit = {}
    private var reportedNavBottomPx = 0
    private var suggestionStrip: LinearLayout? = null
    private var toolbarActions: LinearLayout? = null
    private var suggestionsAllowed = false
    private var repeatingDeleteButton: View? = null
    private var deleteRepeat: Runnable? = null

    private var palette = KeyboardTheme.of(context)
    private val dark get() = palette.isDark
    private val textColor get() = palette.textPrimary
    private val surfaceColor get() = palette.background
    private val accentColor get() = palette.keyEnterBackground

    fun stopRepeatingDelete() {
        dismissKeyPopup()
        deleteRepeat?.let { repeatingDeleteButton?.removeCallbacks(it) }
        deleteRepeat = null
        repeatingDeleteButton = null
    }

    override fun onDetachedFromWindow() {
        stopRepeatingDelete()
        super.onDetachedFromWindow()
    }

    fun setSuggestionsAllowed(allowed: Boolean) {
        suggestionsAllowed = allowed
        setSuggestions(if (allowed) suggestions else emptyList())
    }

    fun setSuggestions(values: List<String>) {
        suggestions = values
        suggestionStrip?.let { strip ->
            strip.removeAllViews()
            values.forEach { value ->
                strip.addView(createPickerButton(value, "Use suggestion $value") { onSuggestion(value) },
                    LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
            }
            val showSuggestions = suggestionsAllowed && values.isNotEmpty()
            strip.visibility = if (showSuggestions) View.VISIBLE else View.GONE
            toolbarActions?.visibility = if (showSuggestions) View.GONE else View.VISIBLE
        }
    }
    init {
        orientation = VERTICAL
        setBackgroundColor(surfaceColor)
        isFocusable = false
        isFocusableInTouchMode = false
        val sidePad = dpToPx(4)
        setPadding(sidePad, dpToPx(4), sidePad, dpToPx(2))
        setOnApplyWindowInsetsListener { _, insets ->
            val navBottom = insets.getInsets(WindowInsets.Type.navigationBars()).bottom
            if (navBottom != reportedNavBottomPx) {
                reportedNavBottomPx = navBottom
                setPadding(sidePad, dpToPx(4), sidePad, dpToPx(2) + navBottom)
            }
            WindowInsets.CONSUMED
        }
    }

    /**
     * Binds and renders the given [KeyboardLayout].
     */
    fun setLayout(layout: KeyboardLayout) {
        stopRepeatingDelete()
        palette = KeyboardTheme.of(context)
        setBackgroundColor(surfaceColor)
        currentLayout = layout
        removeAllViews()
        suggestionStrip = null
        toolbarActions = null

        if (showingLanguagePicker) {
            renderLanguagePicker()
            renderBottomNavigationZone()
            return
        }

        if (showingQuickMenu) {
            renderQuickSettingsPanel()
            renderBottomNavigationZone()
            return
        }

        if (showingClipboard && layout.type != KeyboardLayoutType.NUMERIC && layout.type != KeyboardLayoutType.PHONE) {
            renderClipboardPanel()
            renderBottomNavigationZone()
            return
        }
        showingClipboard = false

        if (showingEmoji && layout.type != KeyboardLayoutType.NUMERIC && layout.type != KeyboardLayoutType.PHONE) {
            renderEmojiPicker()
            renderBottomNavigationZone()
            return
        }
        showingEmoji = false
        renderToolbar()
        setSuggestions(suggestions)
        if (layout.type == KeyboardLayoutType.NUMERIC) {
            renderDedicatedNumpad(layout)
            renderBottomNavigationZone()
            return
        }
        val oneHanded = KeyboardPreferences.getOneHandedMode(context)
        if (oneHanded != OneHandedMode.OFF && layout.type != KeyboardLayoutType.NUMERIC && layout.type != KeyboardLayoutType.PHONE) {
            val container = LinearLayout(context).apply { orientation = HORIZONTAL }
            val keyColumn = LinearLayout(context).apply { orientation = VERTICAL }
            for ((index, row) in layout.rows.withIndex()) {
                val rowView = createRowView(row, bottomRow = index == layout.rows.lastIndex)
                val isHomeRow = (layout.rows.size == 5 && index == 2) || (layout.rows.size == 4 && index == 1)
                if (isHomeRow && layout.type in listOf(KeyboardLayoutType.QWERTY, KeyboardLayoutType.EMAIL, KeyboardLayoutType.URI)) {
                    rowView.addView(View(context), 0, LayoutParams(0, LayoutParams.MATCH_PARENT, 0.5f))
                    rowView.addView(View(context), LayoutParams(0, LayoutParams.MATCH_PARENT, 0.5f))
                }
                keyColumn.addView(rowView)
            }
            val exitCol = LinearLayout(context).apply {
                orientation = VERTICAL
                gravity = Gravity.CENTER
            }
            exitCol.addView(createPickerButton("↔", "Exit one-handed mode") {
                KeyboardPreferences.setOneHandedMode(context, OneHandedMode.OFF)
                onPreferencesChanged()
            }.apply { textSize = 18f }, LayoutParams(LayoutParams.MATCH_PARENT, dpToPx(48)))
            if (oneHanded == OneHandedMode.LEFT) {
                container.addView(keyColumn, LayoutParams(0, LayoutParams.WRAP_CONTENT, 0.84f))
                container.addView(exitCol, LayoutParams(0, LayoutParams.MATCH_PARENT, 0.16f))
            } else {
                container.addView(exitCol, LayoutParams(0, LayoutParams.MATCH_PARENT, 0.16f))
                container.addView(keyColumn, LayoutParams(0, LayoutParams.WRAP_CONTENT, 0.84f))
            }
            addView(container)
        } else {
            for ((index, row) in layout.rows.withIndex()) {
                val rowView = createRowView(row, bottomRow = index == layout.rows.lastIndex)
                val isHomeRow = (layout.rows.size == 5 && index == 2) || (layout.rows.size == 4 && index == 1)
                if (isHomeRow && layout.type in listOf(KeyboardLayoutType.QWERTY, KeyboardLayoutType.EMAIL, KeyboardLayoutType.URI)) {
                    // Half-key spacers keep the home row aligned at any window width.
                    rowView.addView(View(context), 0, LayoutParams(0, LayoutParams.MATCH_PARENT, 0.5f))
                    rowView.addView(View(context), LayoutParams(0, LayoutParams.MATCH_PARENT, 0.5f))
                }
                addView(rowView)
            }
        }
        renderBottomNavigationZone()
    }

    /** A newly shown editor always starts with letters/numbers, not a stale emoji panel. */
    fun startInput(layout: KeyboardLayout) {
        showingEmoji = false
        showingLanguagePicker = false
        showingClipboard = false
        showingQuickMenu = false
        visibility = View.VISIBLE
        setLayout(layout)
        requestLayout()
    }

    fun refreshToolbarState() {
        if (!showingEmoji && !showingLanguagePicker && !showingClipboard && !showingQuickMenu) {
            currentLayout?.let(::setLayout)
        }
    }

    private fun createPickerButton(label: String, description: String, action: () -> Unit): Button {
        val icon = when (description) {
            "Search emoji", "Open emoji picker" -> KeyboardIcon.SMILE
            "Choose a sticker image" -> KeyboardIcon.STICKER
            "Switch light or dark theme. Long press to follow system" -> KeyboardIcon.PALETTE
            "Choose keyboard language" -> KeyboardIcon.GLOBE
            "Open numeric keypad" -> KeyboardIcon.NUMPAD
            "Open clipboard" -> KeyboardIcon.CLIPBOARD
            "Open keyboard menu" -> KeyboardIcon.MENU
            "Voice typing" -> KeyboardIcon.MIC
            "Back to keyboard" -> KeyboardIcon.BACK
            "Dismiss keyboard" -> KeyboardIcon.DISMISS
            else -> null
        }
        val iconPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = textColor }
        return object : Button(context) {
            override fun onDraw(canvas: android.graphics.Canvas) {
                super.onDraw(canvas)
                icon?.draw(canvas, iconPaint, width, height, dpToPx(20).toFloat())
            }
        }.apply {
            text = if (icon == null) label else ""
            contentDescription = description
            isAllCaps = false
            textSize = 16f
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            stateListAnimator = null
            isFocusable = false
            setPadding(0, 0, 0, 0)
            setTextColor(textColor)
            includeFontPadding = false
            backgroundTintList = null
            background = createToolbarBackground()
            setOnClickListener { action() }
        }
    }

    private fun renderToolbar() {
        val isLandscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val heightPref = KeyboardPreferences.getKeyboardHeight(context)
        val barHeight = dpToPx(if (isLandscape) heightPref.toolbarHeightLandscapeDp else heightPref.toolbarHeightPortraitDp)
        val toolbar = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpToPx(6), dpToPx(2), dpToPx(6), dpToPx(2))
        }
        val actions = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        toolbarActions = actions
        actions.addView(createPickerButton("⋯", "Open keyboard menu") {
            showingQuickMenu = true; currentLayout?.let(::setLayout)
        }, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        actions.addView(createPickerButton("☺", "Search emoji") {
            showingEmoji = true; currentLayout?.let(::setLayout)
        }, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        actions.addView(createPickerButton("📋", "Open clipboard") {
            clipboardHistory?.captureFromSystemClipboard(context)
            showingClipboard = true
            currentLayout?.let(::setLayout)
        }, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        actions.addView(createPickerButton("🌐", "Choose keyboard language") {
            showLanguagePicker()
        }, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        if (languageModeLabel.isNotEmpty()) {
            actions.addView(createPickerButton(languageModeLabel, "Switch native keys and Latin transliteration") {
                onToggleLanguageMode()
            }.apply { textSize = 11f }, LayoutParams(0, LayoutParams.MATCH_PARENT, 1.3f))
        }
        if (languagePageLabel.isNotEmpty()) {
            actions.addView(createPickerButton(languagePageLabel, "Next page of native letters") { onNextLanguagePage() }
                .apply { textSize = 12f }, LayoutParams(dpToPx(48), LayoutParams.MATCH_PARENT))
        }
        actions.addView(createPickerButton("🎤", "Voice typing") {
            onVoiceToggle()
        }.apply {
            if (isVoiceListening) {
                background = GradientDrawable().apply {
                    setColor(palette.accentHighlight)
                    cornerRadius = dpToPx(18).toFloat()
                }
            }
        }, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        toolbar.addView(actions, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        suggestionStrip = LinearLayout(context).apply {
            orientation = HORIZONTAL
            visibility = View.GONE
        }.also { toolbar.addView(it, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)) }
        addView(toolbar, LayoutParams(LayoutParams.MATCH_PARENT, barHeight))
    }

    private fun renderBottomNavigationZone() {
        val isLandscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val spacerDp = if (isLandscape) 2 else 6
        addView(View(context), LayoutParams(LayoutParams.MATCH_PARENT, dpToPx(spacerDp)))
    }

    fun showLanguagePicker() {
        if (currentLayout == null) return
        stopRepeatingDelete()
        showingEmoji = false
        showingLanguagePicker = true
        currentLayout?.let(::setLayout)
    }

    private fun renderLanguagePicker() {
        // Keep the picker inside the IME window so choosing a language cannot
        // transfer window focus away from the app's active editor.
        val isLandscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val heightPref = KeyboardPreferences.getKeyboardHeight(context)
        val listHeightDp = (if (isLandscape) heightPref.panelHeightLandscapeDp else heightPref.panelHeightPortraitDp) - 44

        val header = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpToPx(4), dpToPx(2), dpToPx(8), dpToPx(4))
        }
        header.addView(createPickerButton("←", "Back to keyboard") {
            showingLanguagePicker = false
            currentLayout?.let(::setLayout)
        }, LayoutParams(dpToPx(42), dpToPx(38)))

        val titleView = android.widget.TextView(context).apply {
            text = "Languages"
            textSize = 15f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            setTextColor(palette.textPrimary)
            setPadding(dpToPx(6), 0, 0, 0)
            isFocusable = false
        }
        header.addView(titleView, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

        if (languageModeLabel.isNotEmpty()) {
            val modeChip = android.widget.TextView(context).apply {
                text = languageModeLabel
                textSize = 12f
                setTextColor(palette.textPrimary)
                gravity = Gravity.CENTER
                setPadding(dpToPx(12), dpToPx(6), dpToPx(12), dpToPx(6))
                background = GradientDrawable().apply {
                    setColor(palette.keySpecial)
                    cornerRadius = dpToPx(16).toFloat()
                }
                setOnClickListener {
                    onToggleLanguageMode()
                }
            }
            header.addView(modeChip, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        }
        addView(header)

        val choices = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dpToPx(6), dpToPx(4), dpToPx(6), dpToPx(4))
        }
        languageOptions.forEachIndexed { index, label ->
            val selected = label == languageLabel
            val row = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dpToPx(14), 0, dpToPx(12), 0)
                background = GradientDrawable().apply {
                    setColor(if (selected) palette.accentHighlight else Color.TRANSPARENT)
                    cornerRadius = dpToPx(10).toFloat()
                }
                setOnClickListener {
                    showingLanguagePicker = false
                    onLanguageSelected(index)
                    currentLayout?.let(::setLayout)
                }
            }
            val labelText = android.widget.TextView(context).apply {
                text = label
                textSize = 15f
                typeface = if (selected) {
                    android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                } else {
                    android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
                }
                setTextColor(palette.textPrimary)
                isFocusable = false
            }
            row.addView(labelText, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

            if (selected) {
                val checkPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.textPrimary
                }
                val checkView = object : View(context) {
                    override fun onDraw(canvas: android.graphics.Canvas) {
                        super.onDraw(canvas)
                        KeyboardIcon.CHECK.draw(canvas, checkPaint, width, height, dpToPx(18).toFloat())
                    }
                }
                row.addView(checkView, LayoutParams(dpToPx(24), dpToPx(24)))
            }
            choices.addView(row, LayoutParams(LayoutParams.MATCH_PARENT, dpToPx(44)).apply {
                bottomMargin = dpToPx(2)
            })
        }

        val scroll = android.widget.ScrollView(context).apply {
            isFocusable = false
            isFocusableInTouchMode = false
            background = GradientDrawable().apply {
                setColor(palette.panelBackground)
                cornerRadius = dpToPx(12).toFloat()
            }
            addView(choices)
        }
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, dpToPx(listHeightDp)).apply {
            leftMargin = dpToPx(4)
            rightMargin = dpToPx(4)
        })
    }

    private fun createToolbarBackground() = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_pressed), GradientDrawable().apply {
            setColor(if (dark) Color.parseColor("#5F6368") else Color.parseColor("#DADCE0"))
            cornerRadius = dpToPx(20).toFloat()
        })
        addState(intArrayOf(), android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
    }

    private fun renderQuickSettingsPanel() {
        val isLandscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val heightPref = KeyboardPreferences.getKeyboardHeight(context)
        val listHeightDp = (if (isLandscape) heightPref.panelHeightLandscapeDp else heightPref.panelHeightPortraitDp) - 44

        val header = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpToPx(4), dpToPx(2), dpToPx(8), dpToPx(4))
        }
        header.addView(createPickerButton("←", "Back to keyboard") {
            showingQuickMenu = false
            currentLayout?.let(::setLayout)
        }, LayoutParams(dpToPx(42), dpToPx(38)))

        val titleView = android.widget.TextView(context).apply {
            text = "Calix Keyboard Settings"
            textSize = 15f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            setTextColor(palette.textPrimary)
            setPadding(dpToPx(6), 0, 0, 0)
        }
        header.addView(titleView, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        addView(header)

        val content = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dpToPx(8), dpToPx(6), dpToPx(8), dpToPx(6))
        }

        fun addSection(title: String) {
            content.addView(android.widget.TextView(context).apply {
                text = title
                textSize = 12f
                typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                setTextColor(palette.textSecondary)
                setPadding(dpToPx(6), dpToPx(8), dpToPx(6), dpToPx(4))
            })
        }

        fun addToggle(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
            val row = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dpToPx(10), dpToPx(8), dpToPx(10), dpToPx(8))
                background = GradientDrawable().apply {
                    setColor(palette.keyNormal)
                    cornerRadius = dpToPx(8).toFloat()
                }
                setOnClickListener {
                    onToggle(!checked)
                    onPreferencesChanged()
                }
            }
            row.addView(android.widget.TextView(context).apply {
                text = label
                textSize = 14f
                setTextColor(palette.textPrimary)
            }, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
            row.addView(android.widget.TextView(context).apply {
                text = if (checked) "ON" else "OFF"
                textSize = 12f
                typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                setTextColor(if (checked) palette.keyEnterForeground else palette.textSecondary)
                gravity = Gravity.CENTER
                setPadding(dpToPx(10), dpToPx(4), dpToPx(10), dpToPx(4))
                background = GradientDrawable().apply {
                    setColor(if (checked) palette.keyEnterBackground else palette.keySpecial)
                    cornerRadius = dpToPx(12).toFloat()
                }
            })
            content.addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dpToPx(4)
            })
        }

        fun addChoiceRow(label: String, options: List<Pair<String, () -> Unit>>, activeIndex: Int) {
            val row = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dpToPx(10), dpToPx(6), dpToPx(8), dpToPx(6))
                background = GradientDrawable().apply {
                    setColor(palette.keyNormal)
                    cornerRadius = dpToPx(8).toFloat()
                }
            }
            row.addView(android.widget.TextView(context).apply {
                text = label
                textSize = 14f
                setTextColor(palette.textPrimary)
            }, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
            options.forEachIndexed { idx, (optLabel, click) ->
                val active = idx == activeIndex
                row.addView(android.widget.TextView(context).apply {
                    text = optLabel
                    textSize = 12f
                    setTextColor(if (active) palette.keyEnterForeground else palette.textSecondary)
                    setPadding(dpToPx(8), dpToPx(4), dpToPx(8), dpToPx(4))
                    background = GradientDrawable().apply {
                        setColor(if (active) palette.keyEnterBackground else palette.keySpecial)
                        cornerRadius = dpToPx(10).toFloat()
                    }
                    setOnClickListener {
                        click()
                        onPreferencesChanged()
                    }
                }, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                    leftMargin = dpToPx(4)
                })
            }
            content.addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dpToPx(4)
            })
        }

        addSection("Preferences")
        addToggle("Number row", KeyboardPreferences.isNumberRowEnabled(context)) {
            KeyboardPreferences.setNumberRowEnabled(context, it)
        }
        addToggle("Symbol hints", KeyboardPreferences.isSymbolHintsEnabled(context)) {
            KeyboardPreferences.setSymbolHintsEnabled(context, it)
        }
        addToggle("Key popup", KeyboardPreferences.isKeyPopupEnabled(context)) {
            KeyboardPreferences.setKeyPopupEnabled(context, it)
        }
        addToggle("Auto-capitalization", KeyboardPreferences.isAutoCapEnabled(context)) {
            KeyboardPreferences.setAutoCapEnabled(context, it)
        }
        addToggle("Double-space period", KeyboardPreferences.isDoubleSpacePeriodEnabled(context)) {
            KeyboardPreferences.setDoubleSpacePeriodEnabled(context, it)
        }

        addSection("Text correction")
        addToggle("Suggestions", KeyboardPreferences.isSuggestionsEnabled(context)) {
            KeyboardPreferences.setSuggestionsEnabled(context, it)
        }
        addToggle("Auto-correction", KeyboardPreferences.isAutoCorrectEnabled(context)) {
            KeyboardPreferences.setAutoCorrectEnabled(context, it)
        }
        addToggle("Spell checking", KeyboardPreferences.isSpellCheckEnabled(context)) {
            KeyboardPreferences.setSpellCheckEnabled(context, it)
        }

        addSection("Gestures")
        addToggle("Spacebar cursor control", KeyboardPreferences.isSpacebarCursorEnabled(context)) {
            KeyboardPreferences.setSpacebarCursorEnabled(context, it)
        }
        addToggle("Gesture delete", KeyboardPreferences.isGestureDeleteEnabled(context)) {
            KeyboardPreferences.setGestureDeleteEnabled(context, it)
        }

        addSection("Appearance & Sound")
        val heightIdx = KeyboardPreferences.getKeyboardHeight(context).ordinal
        addChoiceRow("Height", listOf(
            "Short" to { KeyboardPreferences.setKeyboardHeight(context, KeyboardHeightOption.SHORT) },
            "Normal" to { KeyboardPreferences.setKeyboardHeight(context, KeyboardHeightOption.NORMAL) },
            "Tall" to { KeyboardPreferences.setKeyboardHeight(context, KeyboardHeightOption.TALL) }
        ), heightIdx)
        val oneHandedIdx = KeyboardPreferences.getOneHandedMode(context).ordinal
        addChoiceRow("One-handed", listOf(
            "Off" to { KeyboardPreferences.setOneHandedMode(context, OneHandedMode.OFF) },
            "Left" to { KeyboardPreferences.setOneHandedMode(context, OneHandedMode.LEFT) },
            "Right" to { KeyboardPreferences.setOneHandedMode(context, OneHandedMode.RIGHT) }
        ), oneHandedIdx)
        addChoiceRow("Theme", listOf(
            "System" to { KeyboardAppearance.followSystem(context) },
            "Toggle" to { KeyboardAppearance.toggle(context) }
        ), -1)
        addToggle("Key borders", KeyboardPreferences.isShowKeyBorders(context)) {
            KeyboardPreferences.setShowKeyBorders(context, it)
        }
        addToggle("Haptic feedback", KeyboardPreferences.isHapticFeedbackEnabled(context)) {
            KeyboardPreferences.setHapticFeedbackEnabled(context, it)
        }
        addToggle("Sound on keypress", KeyboardPreferences.isSoundOnKeypressEnabled(context)) {
            KeyboardPreferences.setSoundOnKeypressEnabled(context, it)
        }

        addSection("Privacy")
        addToggle("Personalized learning", KeyboardPreferences.isPersonalizedLearningEnabled(context)) {
            KeyboardPreferences.setPersonalizedLearningEnabled(context, it)
        }
        val personalDict = PersonalDictionary(context)
        addChoiceRow("Clear data", listOf(
            "Learned (${personalDict.getLearnedWords().size})" to {
                personalDict.clearLearnedWords()
                android.widget.Toast.makeText(context, "Learned words cleared", android.widget.Toast.LENGTH_SHORT).show()
            },
            "Clipboard" to {
                clipboardHistory?.clearAll()
                android.widget.Toast.makeText(context, "Clipboard history cleared", android.widget.Toast.LENGTH_SHORT).show()
            }
        ), -1)

        val scroll = android.widget.ScrollView(context).apply {
            isFocusable = false
            isFocusableInTouchMode = false
            background = GradientDrawable().apply {
                setColor(palette.panelBackground)
                cornerRadius = dpToPx(12).toFloat()
            }
            addView(content)
        }
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, dpToPx(listHeightDp)).apply {
            leftMargin = dpToPx(4)
            rightMargin = dpToPx(4)
        })
    }

    private fun renderClipboardPanel() {
        val isLandscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val heightPref = KeyboardPreferences.getKeyboardHeight(context)
        val listHeightDp = (if (isLandscape) heightPref.panelHeightLandscapeDp else heightPref.panelHeightPortraitDp) - 44

        val header = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpToPx(4), dpToPx(2), dpToPx(8), dpToPx(4))
        }
        header.addView(createPickerButton("←", "Back to keyboard") {
            showingClipboard = false
            currentLayout?.let(::setLayout)
        }, LayoutParams(dpToPx(42), dpToPx(38)))

        val titleView = android.widget.TextView(context).apply {
            text = "Clipboard"
            textSize = 15f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            setTextColor(palette.textPrimary)
            setPadding(dpToPx(6), 0, 0, 0)
            isFocusable = false
        }
        header.addView(titleView, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

        val clearBtn = android.widget.TextView(context).apply {
            text = "Clear"
            textSize = 12f
            setTextColor(palette.textSecondary)
            setPadding(dpToPx(12), dpToPx(6), dpToPx(12), dpToPx(6))
            background = GradientDrawable().apply {
                setColor(palette.keySpecial)
                cornerRadius = dpToPx(16).toFloat()
            }
            setOnClickListener {
                clipboardHistory?.clearUnpinned()
                currentLayout?.let(::setLayout)
            }
        }
        header.addView(clearBtn, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        addView(header)

        val entries = clipboardHistory?.getEntries().orEmpty()
        val listLayout = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dpToPx(6), dpToPx(4), dpToPx(6), dpToPx(4))
        }

        if (entries.isEmpty()) {
            val emptyView = android.widget.TextView(context).apply {
                text = "Clipboard is empty\nTap to paste, pin to keep."
                textSize = 13f
                gravity = Gravity.CENTER
                setTextColor(palette.textSecondary)
                setPadding(dpToPx(16), dpToPx(48), dpToPx(16), dpToPx(48))
            }
            listLayout.addView(emptyView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        } else {
            entries.forEach { entry ->
                val row = LinearLayout(context).apply {
                    orientation = HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dpToPx(12), dpToPx(8), dpToPx(6), dpToPx(8))
                    background = GradientDrawable().apply {
                        setColor(if (entry.pinned) palette.accentHighlight else palette.keyNormal)
                        cornerRadius = dpToPx(10).toFloat()
                    }
                    setOnClickListener {
                        onKeyAction(KeyAction.Character(entry.text))
                        showingClipboard = false
                        currentLayout?.let(::setLayout)
                    }
                }
                val textView = android.widget.TextView(context).apply {
                    text = entry.text
                    textSize = 14f
                    maxLines = 2
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    setTextColor(palette.textPrimary)
                }
                row.addView(textView, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

                val pinPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (entry.pinned) palette.textPrimary else palette.textSecondary
                }
                val pinView = object : View(context) {
                    override fun onDraw(canvas: android.graphics.Canvas) {
                        super.onDraw(canvas)
                        KeyboardIcon.PIN.draw(canvas, pinPaint, width, height, dpToPx(18).toFloat())
                    }
                }.apply {
                    contentDescription = if (entry.pinned) "Unpin" else "Pin"
                    setOnClickListener {
                        clipboardHistory?.togglePin(entry.id)
                        currentLayout?.let(::setLayout)
                    }
                }
                row.addView(pinView, LayoutParams(dpToPx(34), dpToPx(34)))

                val delPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.textSecondary
                }
                val delView = object : View(context) {
                    override fun onDraw(canvas: android.graphics.Canvas) {
                        super.onDraw(canvas)
                        KeyboardIcon.TRASH.draw(canvas, delPaint, width, height, dpToPx(18).toFloat())
                    }
                }.apply {
                    contentDescription = "Delete clip"
                    setOnClickListener {
                        clipboardHistory?.delete(entry.id)
                        currentLayout?.let(::setLayout)
                    }
                }
                row.addView(delView, LayoutParams(dpToPx(34), dpToPx(34)))

                listLayout.addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dpToPx(4)
                })
            }
        }

        val scroll = android.widget.ScrollView(context).apply {
            isFocusable = false
            isFocusableInTouchMode = false
            background = GradientDrawable().apply {
                setColor(palette.panelBackground)
                cornerRadius = dpToPx(12).toFloat()
            }
            addView(listLayout)
        }
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, dpToPx(listHeightDp)).apply {
            leftMargin = dpToPx(4)
            rightMargin = dpToPx(4)
        })
    }

    private fun renderEmojiPicker() {
        val isLandscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val heightPref = KeyboardPreferences.getKeyboardHeight(context)
        val heightDp = if (isLandscape) heightPref.panelHeightLandscapeDp else heightPref.panelHeightPortraitDp
        addView(EmojiPickerView(context, onKeyAction) {
            showingEmoji = false
            currentLayout?.let(::setLayout)
        }, LayoutParams(LayoutParams.MATCH_PARENT, dpToPx(heightDp)))
    }

    private fun renderDedicatedNumpad(layout: KeyboardLayout) {
        val isLandscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val heightPref = KeyboardPreferences.getKeyboardHeight(context)
        val rowHeightDp = if (isLandscape) heightPref.keyHeightLandscapeDp else heightPref.keyHeightPortraitDp
        val vMarginDp = if (isLandscape) 2 else heightPref.rowMarginPortraitDp
        val gapPx = dpToPx(heightPref.keyGapDp)
        val digitSizeSp = if (isLandscape) 22f else 28f
        val enterLabel = layout.rows.lastOrNull()?.keys?.lastOrNull()?.label ?: "↵"

        val upperContainer = LinearLayout(context).apply {
            orientation = HORIZONTAL
            setPadding(0, dpToPx(vMarginDp), 0, dpToPx(vMarginDp))
        }
        val upperHeightPx = dpToPx(rowHeightDp * 3 + vMarginDp * 4)

        // Left Operator Column (+, -, *, /) with subtle vertical divider on right
        val dividerPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.divider
            strokeWidth = dpToPx(1).toFloat()
        }
        val operatorColumn = object : LinearLayout(context) {
            override fun dispatchDraw(canvas: android.graphics.Canvas) {
                super.dispatchDraw(canvas)
                val x = width - dpToPx(3).toFloat()
                canvas.drawLine(x, dpToPx(12).toFloat(), x, height - dpToPx(12).toFloat(), dividerPaint)
            }
        }.apply {
            orientation = VERTICAL
            background = GradientDrawable().apply {
                setColor(palette.keySpecial)
                cornerRadius = dpToPx(12).toFloat()
                if (KeyboardPreferences.isShowKeyBorders(context)) {
                    setStroke(dpToPx(1), palette.keyBorder)
                }
            }
        }
        listOf("+" to "+", "−" to "-", "*" to "*", "/" to "/").forEach { (display, char) ->
            operatorColumn.addView(Button(context).apply {
                text = display
                textSize = if (isLandscape) 18f else 22f
                setTextColor(palette.textPrimary)
                isAllCaps = false
                isFocusable = false
                minWidth = 0; minimumWidth = 0; minHeight = 0; minimumHeight = 0
                stateListAnimator = null
                background = createToolbarBackground()
                setOnClickListener {
                    if (KeyboardPreferences.isHapticFeedbackEnabled(context)) {
                        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    }
                    playKeySound()
                    onKeyAction(KeyAction.Character(char))
                }
            }, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        }
        upperContainer.addView(operatorColumn, LayoutParams(0, LayoutParams.MATCH_PARENT, 1.0f).apply {
            leftMargin = gapPx
            rightMargin = gapPx
        })

        // Central 3x3 Number Grid (1-9)
        val centerGrid = LinearLayout(context).apply { orientation = VERTICAL }
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9")).forEachIndexed { rIdx, digits ->
            val r = LinearLayout(context).apply { orientation = HORIZONTAL }
            digits.forEach { d ->
                val btn = createKeyView(KeyModel(d, KeyAction.Character(d), weight = 1f)).apply {
                    (this as? Button)?.textSize = digitSizeSp
                    background = createKeyBackground(isSpecial = false, isAction = false, cornerDp = 12)
                }
                r.addView(btn)
            }
            centerGrid.addView(r, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f).apply {
                if (rIdx > 0) topMargin = dpToPx(vMarginDp * 2)
            })
        }
        upperContainer.addView(centerGrid, LayoutParams(0, LayoutParams.MATCH_PARENT, 3.2f))

        // Right Utility Column (%, Space, Backspace)
        val rightColumn = LinearLayout(context).apply { orientation = VERTICAL }
        val pctBtn = createKeyView(KeyModel("%", KeyAction.Character("%"), weight = 1f, isSpecial = true)).apply {
            (this as? Button)?.textSize = if (isLandscape) 16f else 20f
            background = createKeyBackground(isSpecial = true, isAction = false, cornerDp = 12)
        }
        val spaceBtn = createKeyView(KeyModel("Space", KeyAction.Space, weight = 1f, isSpecial = true)).apply {
            (this as? Button)?.text = "Space"
            (this as? Button)?.textSize = if (isLandscape) 12f else 14f
            background = createKeyBackground(isSpecial = true, isAction = false, cornerDp = 12)
        }
        val delBtn = createKeyView(KeyModel("⌫", KeyAction.Backspace, weight = 1f, isSpecial = true)).apply {
            background = createKeyBackground(isSpecial = true, isAction = false, cornerDp = 12)
        }
        rightColumn.addView(pctBtn, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f).apply {
            leftMargin = gapPx; rightMargin = gapPx
        })
        rightColumn.addView(spaceBtn, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f).apply {
            leftMargin = gapPx; rightMargin = gapPx; topMargin = dpToPx(vMarginDp * 2)
        })
        rightColumn.addView(delBtn, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f).apply {
            leftMargin = gapPx; rightMargin = gapPx; topMargin = dpToPx(vMarginDp * 2)
        })
        upperContainer.addView(rightColumn, LayoutParams(0, LayoutParams.MATCH_PARENT, 1.0f))

        addView(upperContainer, LayoutParams(LayoutParams.MATCH_PARENT, upperHeightPx))

        // Bottom Row: ABC | , | !?# | 0 | = | . | Enter
        val bottomRow = KeyboardRow(
            listOf(
                KeyModel("ABC", KeyAction.SwitchLayout(KeyboardLayoutType.QWERTY), weight = 1.15f, isSpecial = true),
                KeyModel(",", KeyAction.Character(","), weight = 0.85f, isSpecial = true),
                KeyModel("!?#", KeyAction.SwitchLayout(KeyboardLayoutType.SYMBOLS), weight = 1.0f, isSpecial = true),
                KeyModel("0", KeyAction.Character("0"), weight = 2.1f, isSpecial = false),
                KeyModel("=", KeyAction.Character("="), weight = 0.85f, isSpecial = true),
                KeyModel(".", KeyAction.Character("."), weight = 0.85f, isSpecial = true),
                KeyModel(enterLabel, KeyAction.Enter, weight = 1.3f, isSpecial = true)
            )
        )
        val bottomRowView = createRowView(bottomRow, bottomRow = true)
        (bottomRowView.getChildAt(3) as? Button)?.textSize = digitSizeSp
        addView(bottomRowView)
    }

    private fun createRowView(row: KeyboardRow, bottomRow: Boolean = false): LinearLayout {
        val isLandscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val heightPref = KeyboardPreferences.getKeyboardHeight(context)
        val rowHeightDp = if (isLandscape) heightPref.keyHeightLandscapeDp else heightPref.keyHeightPortraitDp
        val vMarginDp = if (isLandscape) 2 else heightPref.rowMarginPortraitDp
        val rowLayout = LinearLayout(context).apply {
            orientation = HORIZONTAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dpToPx(rowHeightDp)).apply {
                topMargin = dpToPx(vMarginDp)
                bottomMargin = dpToPx(vMarginDp)
            }
        }

        for (key in row.keys) {
            // Use the bottom-row switcher position for emoji; hold Space for languages.
            val keyView = if (bottomRow && key.action == KeyAction.SwitchIme) {
                createEmojiButton(key.weight)
            } else createKeyView(key)
            if (bottomRow && key.action == KeyAction.Space && row.keys.none { it.action == KeyAction.SwitchIme }
                && currentLayout?.type in listOf(KeyboardLayoutType.QWERTY, KeyboardLayoutType.EMAIL, KeyboardLayoutType.URI)) {
                rowLayout.addView(createEmojiButton(1f))
            }
            rowLayout.addView(keyView)
        }

        return rowLayout
    }

    private fun createEmojiButton(weight: Float): View = createPickerButton("☺\uFE0E", "Open emoji picker") {
        showingEmoji = true
        currentLayout?.let(::setLayout)
    }.apply {
        textSize = 24f
        layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT, weight).apply {
            leftMargin = dpToPx(2)
            rightMargin = dpToPx(2)
        }
    }

    private var activeKeyPopup: android.widget.PopupWindow? = null

    private fun showKeyPopup(anchor: View, label: String) {
        if (!KeyboardPreferences.isKeyPopupEnabled(context) || label.isEmpty() || label.length > 2) return
        dismissKeyPopup()
        val preview = android.widget.TextView(context).apply {
            text = label
            textSize = 24f
            gravity = Gravity.CENTER
            setTextColor(palette.textPrimary)
            background = GradientDrawable().apply {
                setColor(palette.popupBackground)
                cornerRadius = dpToPx(10).toFloat()
                setStroke(dpToPx(1), palette.keyBorder)
            }
        }
        val w = maxOf(anchor.width + dpToPx(10), dpToPx(44))
        val h = dpToPx(50)
        val popup = android.widget.PopupWindow(preview, w, h, false).apply {
            isTouchable = false
            elevation = dpToPx(6).toFloat()
        }
        runCatching {
            val xOff = (anchor.width - w) / 2
            popup.showAsDropDown(anchor, xOff, -anchor.height - h - dpToPx(4))
            activeKeyPopup = popup
        }
    }

    private fun dismissKeyPopup() {
        runCatching { activeKeyPopup?.dismiss() }
        activeKeyPopup = null
    }

    private fun createKeyView(key: KeyModel): View {
        val isLandscape = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val heightPref = KeyboardPreferences.getKeyboardHeight(context)
        val gapPx = dpToPx(heightPref.keyGapDp)
        val showHints = KeyboardPreferences.isSymbolHintsEnabled(context) && !KeyboardPreferences.isNumberRowEnabled(context)
        val hintIndex = if (showHints) {
            "qwertyuiop".indexOf(key.label.lowercase()).takeIf { key.label.length == 1 && it >= 0 }
        } else null
        val hint = hintIndex?.let { ((it + 1) % 10).toString() }
        val hintPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.textSecondary
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 10.5f, resources.displayMetrics)
            textAlign = android.graphics.Paint.Align.RIGHT
        }
        val icon = when (key.action) {
            KeyAction.Shift -> if (key.label == "⇪") KeyboardIcon.CAPS else KeyboardIcon.SHIFT
            KeyAction.Backspace -> KeyboardIcon.DELETE
            KeyAction.Enter -> if (key.label == "↵") KeyboardIcon.RETURN else null
            is KeyAction.SwitchLayout -> if (key.action.target == KeyboardLayoutType.NUMERIC) KeyboardIcon.NUMPAD else null
            else -> null
        }
        val iconPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = if (key.action == KeyAction.Enter) palette.keyEnterForeground else textColor
        }
        val button = object : Button(context) {
            override fun onDraw(canvas: android.graphics.Canvas) {
                super.onDraw(canvas)
                icon?.draw(canvas, iconPaint, width, height, dpToPx(22).toFloat())
                if (hint != null) canvas.drawText(hint, width - dpToPx(5).toFloat(),
                    dpToPx(3).toFloat() - hintPaint.fontMetrics.top, hintPaint)
            }
        }.apply {
            text = when {
                key.action == KeyAction.Space -> languageLabel.substringBefore(" ·")
                icon != null -> ""
                else -> key.label
            }
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
            contentDescription = when (key.action) {
                KeyAction.Space -> "Space. Long press to change language"
                KeyAction.Backspace -> "Delete"
                KeyAction.Shift -> "Shift"
                is KeyAction.SwitchLayout -> if (key.action.target == KeyboardLayoutType.NUMERIC) "Numpad" else key.label
                else -> key.label
            } + if (hint != null) ". Long press for $hint" else ""
            val primarySp = if (isLandscape) 19f else heightPref.primaryTextSp
            textSize = if (key.action == KeyAction.Space) 13f else if (key.label.length > 2) 14f else primarySp
            setTextColor(
                when {
                    key.action == KeyAction.Enter -> palette.keyEnterForeground
                    key.action == KeyAction.Space -> palette.textSecondary
                    else -> textColor
                }
            )
            isAllCaps = false
            isFocusable = false
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            stateListAnimator = null
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 0)

            includeFontPadding = false
            backgroundTintList = null
            background = createKeyBackground(
                isSpecial = key.isSpecial,
                isAction = key.action == KeyAction.Enter,
                cornerDp = if (key.action == KeyAction.Enter || key.action is KeyAction.SwitchLayout) 12 else 9
            )

            val params = LayoutParams(0, LayoutParams.MATCH_PARENT, key.weight).apply {
                leftMargin = gapPx
                rightMargin = gapPx
            }
            layoutParams = params

            // Dispatch after a completed tap: rebuilding a layout on ACTION_DOWN can
            // detach the pressed view, and scrolling the emoji grid must not type.
            setOnClickListener {
                dismissKeyPopup()
                if (KeyboardPreferences.isHapticFeedbackEnabled(context)) {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                }
                playKeySound()
                onKeyAction(key.action)
            }
            if (key.action is KeyAction.Character) {
                setOnTouchListener { v, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> showKeyPopup(v, key.label)
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> dismissKeyPopup()
                    }
                    false
                }
            }
            if (key.action == KeyAction.Backspace) {
                var downX = 0f
                var lastSwipeX = 0f
                var swipedDelete = false
                setOnTouchListener { v, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            downX = event.x
                            lastSwipeX = event.x
                            swipedDelete = false
                        }
                        MotionEvent.ACTION_MOVE -> {
                            if (KeyboardPreferences.isGestureDeleteEnabled(context) &&
                                downX - event.x > dpToPx(28)
                            ) {
                                if (!swipedDelete) {
                                    swipedDelete = true
                                    stopRepeatingDelete()
                                    v.cancelLongPress()
                                    onKeyAction(KeyAction.DeleteWord)
                                    lastSwipeX = event.x
                                } else if (lastSwipeX - event.x > dpToPx(24)) {
                                    onKeyAction(KeyAction.DeleteWord)
                                    lastSwipeX = event.x
                                }
                                return@setOnTouchListener true
                            }
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            stopRepeatingDelete()
                            if (swipedDelete) {
                                swipedDelete = false
                                v.isPressed = false
                                return@setOnTouchListener true
                            }
                        }
                    }
                    false // Keep Button's normal tap, long-press and accessibility handling.
                }
                setOnLongClickListener { pressedButton ->
                    if (swipedDelete) return@setOnLongClickListener true
                    stopRepeatingDelete()
                    repeatingDeleteButton = pressedButton
                    val repeat = object : Runnable {
                        override fun run() {
                            if (repeatingDeleteButton !== pressedButton ||
                                !pressedButton.isPressed || !pressedButton.isShown ||
                                !pressedButton.isAttachedToWindow) {
                                stopRepeatingDelete()
                                return
                            }
                            onKeyAction(KeyAction.Backspace)
                            if (repeatingDeleteButton === pressedButton) {
                                pressedButton.postDelayed(this, 80L)
                            }
                        }
                    }
                    deleteRepeat = repeat
                    repeat.run()
                    true // Consume the long press so release does not delete again.
                }
            } else if (key.action == KeyAction.Space) {
                var downX = 0f
                var lastCursorX = 0f
                var isDraggingCursor = false
                val touchSlop = android.view.ViewConfiguration.get(context).scaledTouchSlop
                setOnTouchListener { v, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            downX = event.x
                            lastCursorX = event.x
                            isDraggingCursor = false
                        }
                        MotionEvent.ACTION_MOVE -> {
                            if (KeyboardPreferences.isSpacebarCursorEnabled(context) &&
                                kotlin.math.abs(event.x - downX) > touchSlop
                            ) {
                                if (!isDraggingCursor) {
                                    isDraggingCursor = true
                                    v.cancelLongPress()
                                }
                                val stepPx = dpToPx(14)
                                val deltaPx = event.x - lastCursorX
                                if (kotlin.math.abs(deltaPx) >= stepPx) {
                                    val steps = (deltaPx / stepPx).toInt()
                                    if (steps != 0) {
                                        if (KeyboardPreferences.isHapticFeedbackEnabled(context)) {
                                            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        }
                                        onKeyAction(KeyAction.MoveCursor(steps))
                                        lastCursorX += steps * stepPx
                                    }
                                }
                                return@setOnTouchListener true
                            }
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            if (isDraggingCursor) {
                                isDraggingCursor = false
                                v.isPressed = false
                                return@setOnTouchListener true
                            }
                        }
                    }
                    false
                }
                setOnLongClickListener {
                    if (isDraggingCursor) return@setOnLongClickListener true
                    showLanguagePicker()
                    true
                }
            } else if (key.action is KeyAction.Character) {
                val alternatives = when (key.label.lowercase()) {
                    "q" -> "1"; "w" -> "2"; "e" -> "3 è é ê ë ē"
                    "r" -> "4"; "t" -> "5"; "y" -> "6 ÿ ý"
                    "u" -> "7 ù ú û ü ū"; "i" -> "8 ì í î ï ī"
                    "o" -> "9 ò ó ô ö õ ø œ ō"; "p" -> "0"
                    "a" -> "à á â ä æ ã å ā"; "s" -> "ß ś š"
                    "d" -> "ď đ"; "l" -> "ł"; "z" -> "ž ź ż"
                    "c" -> "ç ć č"; "n" -> "ñ ń"; "." -> ", ? ! : ; …"
                    "$" -> "¢ £ € ¥ ₹"; "₹" -> "$ € £ ¥ ¢"; "-" -> "– — _"; "0" -> "⁰ ∅"
                    else -> ""
                }.split(" ").filter { it.isNotEmpty() }
                if (alternatives.isNotEmpty()) setOnLongClickListener { anchor ->
                    val options = LinearLayout(context).apply {
                        setBackgroundColor(surfaceColor)
                        setPadding(dpToPx(4), dpToPx(4), dpToPx(4), dpToPx(4))
                    }
                    val scroll = android.widget.HorizontalScrollView(context).apply { addView(options) }
                    val popup = android.widget.PopupWindow(scroll,
                        minOf(dpToPx(42) * alternatives.size + dpToPx(8), resources.displayMetrics.widthPixels - dpToPx(16)),
                        dpToPx(52), true).apply {
                        setBackgroundDrawable(GradientDrawable().apply { setColor(surfaceColor) })
                        isOutsideTouchable = true
                        elevation = dpToPx(8).toFloat()
                    }
                    alternatives.forEach { alternate ->
                        val value = if (key.label != key.label.lowercase()) alternate.uppercase() else alternate
                        options.addView(createPickerButton(value, "Type $value") {
                            onKeyAction(KeyAction.Character(value))
                            popup.dismiss()
                        }, LayoutParams(dpToPx(42), LayoutParams.MATCH_PARENT))
                    }
                    popup.showAsDropDown(anchor, 0, -anchor.height - dpToPx(54))
                    true
                }
            }
        }

        return button
    }

    private fun playKeySound() {
        if (!KeyboardPreferences.isSoundOnKeypressEnabled(context)) return
        try {
            if (audioManager?.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                audioManager.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD)
            }
        } catch (_: Exception) {
            // Audio failure must never block typing
        }
    }

    private fun createKeyBackground(isSpecial: Boolean, isAction: Boolean = false, cornerDp: Int = 9): StateListDrawable {
        val normalColor = when {
            isAction -> palette.keyEnterBackground
            isSpecial -> palette.keySpecial
            else -> palette.keyNormal
        }
        val pressedColor = palette.keyPressed
        val cornerRadius = dpToPx(cornerDp).toFloat()
        val strokeWidth = if (KeyboardPreferences.isShowKeyBorders(context) && !isAction) dpToPx(1) else 0

        val normalDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(normalColor)
            if (strokeWidth > 0) setStroke(strokeWidth, palette.keyBorder)
            this.cornerRadius = cornerRadius
        }

        val pressedDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(pressedColor)
            this.cornerRadius = cornerRadius
        }

        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressedDrawable)
            addState(intArrayOf(), normalDrawable)
        }
    }

    private fun dpToPx(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            resources.displayMetrics
        ).toInt()
    }
}
