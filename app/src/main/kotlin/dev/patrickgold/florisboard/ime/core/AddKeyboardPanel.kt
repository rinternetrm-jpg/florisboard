/*
 * Copyright (C) 2025 Smartklick
 * Add Keyboard Panel - Shows available keyboards with add buttons
 */

package dev.patrickgold.florisboard.ime.core

import android.content.Context
import androidx.compose.foundation.clickable
import dev.patrickgold.florisboard.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.patrickgold.florisboard.ime.keyboard.KeyboardState
import dev.patrickgold.florisboard.ime.theme.FlorisImeUi
import dev.patrickgold.florisboard.keyboardManager
import dev.patrickgold.florisboard.lib.FlorisLocale
import dev.patrickgold.florisboard.subtypeManager
import org.florisboard.lib.snygg.ui.SnyggBox
import org.florisboard.lib.snygg.ui.SnyggColumn
import org.florisboard.lib.snygg.ui.SnyggIcon
import org.florisboard.lib.snygg.ui.SnyggListItem
import org.florisboard.lib.snygg.ui.SnyggRow
import org.florisboard.lib.snygg.ui.SnyggText

/**
 * Available keyboard configuration
 */
data class AvailableKeyboard(
    val code: String,
    val flag: String,
    val name: String,
    val keyboardTag: String
)

/**
 * List of all available keyboards (matching LanguageConfig in app module)
 */
val AVAILABLE_KEYBOARDS = listOf(
    // Europäische Sprachen
    AvailableKeyboard("de", "🇩🇪", "Deutsch", "de-DE"),
    AvailableKeyboard("en", "🇬🇧", "English", "en-US"),
    AvailableKeyboard("fr", "🇫🇷", "Français", "fr-FR"),
    AvailableKeyboard("es", "🇪🇸", "Español", "es-ES"),
    AvailableKeyboard("it", "🇮🇹", "Italiano", "it-IT"),
    AvailableKeyboard("pt", "🇵🇹", "Português", "pt-PT"),
    AvailableKeyboard("nl", "🇳🇱", "Nederlands", "nl-NL"),
    AvailableKeyboard("da", "🇩🇰", "Dansk", "da-DK"),
    AvailableKeyboard("sv", "🇸🇪", "Svenska", "sv-SE"),
    AvailableKeyboard("no", "🇳🇴", "Norsk", "nb-NO"),
    AvailableKeyboard("fi", "🇫🇮", "Suomi", "fi-FI"),
    AvailableKeyboard("pl", "🇵🇱", "Polski", "pl"),
    AvailableKeyboard("cs", "🇨🇿", "Čeština", "cs-CZ"),
    AvailableKeyboard("hu", "🇭🇺", "Magyar", "hu-HU"),
    AvailableKeyboard("ro", "🇷🇴", "Română", "ro-RO"),
    AvailableKeyboard("el", "🇬🇷", "Ελληνικά", "el"),
    // Slawische Sprachen
    AvailableKeyboard("ru", "🇷🇺", "Русский", "ru"),
    AvailableKeyboard("uk", "🇺🇦", "Українська", "uk"),
    // Nahöstliche Sprachen
    AvailableKeyboard("ar", "🇸🇦", "العربية", "ar"),
    AvailableKeyboard("tr", "🇹🇷", "Türkçe", "tr"),
    AvailableKeyboard("kmr", "☀️", "Kurdî (Kurmancî)", "ku"),
    AvailableKeyboard("fa", "🇮🇷", "فارسی", "fa"),
    AvailableKeyboard("he", "🇮🇱", "עברית", "iw-IL"),
    // Asiatische Sprachen
    AvailableKeyboard("zh", "🇨🇳", "中文", "zh-CN"),
    AvailableKeyboard("ja", "🇯🇵", "日本語", "ja-JP"),
    AvailableKeyboard("ko", "🇰🇷", "한국어", "ko"),
    AvailableKeyboard("hi", "🇮🇳", "हिन्दी", "hi-IN"),
    AvailableKeyboard("vi", "🇻🇳", "Tiếng Việt", "vi-VN"),
    AvailableKeyboard("th", "🇹🇭", "ไทย", "th-TH"),
    AvailableKeyboard("id", "🇮🇩", "Indonesia", "id-ID"),
)

@Composable
fun AddKeyboardPanel(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val keyboardManager by context.keyboardManager()
    val subtypeManager by context.subtypeManager()

    val listState = rememberLazyListState()
    val subtypes by subtypeManager.subtypesFlow.collectAsState()
    val presets by keyboardManager.resources.subtypePresets.observeAsState()

    // Get list of already added keyboard language tags
    val addedKeyboardTags = remember(subtypes) {
        subtypes.map { it.primaryLocale.languageTag() }.toSet()
    }

    SnyggColumn(FlorisImeUi.SubtypePanel.elementName, modifier = modifier.safeDrawingPadding()) {
        SnyggRow(
            elementName = FlorisImeUi.SubtypePanelHeader.elementName,
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SnyggText(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(false) {},
                text = stringResource(R.string.keyboard__add_keyboard),
            )
        }

        SnyggBox(FlorisImeUi.SubtypePanelList.elementName) {
            LazyColumn(
                state = listState,
            ) {
                items(AVAILABLE_KEYBOARDS) { keyboard ->
                    val isAdded = addedKeyboardTags.any { tag ->
                        tag == keyboard.keyboardTag ||
                        tag.startsWith(keyboard.code) ||
                        keyboard.keyboardTag.startsWith(tag.split("-").firstOrNull() ?: "")
                    }

                    SnyggListItem(
                        elementName = FlorisImeUi.SubtypePanelListItem.elementName,
                        onClick = {
                            if (isAdded) {
                                // Already added - switch to this keyboard
                                val existingSubtype = subtypes.find { subtype ->
                                    subtype.primaryLocale.languageTag() == keyboard.keyboardTag ||
                                    subtype.primaryLocale.language == keyboard.code
                                }
                                if (existingSubtype != null) {
                                    subtypeManager.switchToSubtypeById(existingSubtype.id)
                                }
                                keyboardManager.activeState.isAddKeyboardVisible = false
                            } else {
                                // Add this keyboard
                                addKeyboard(context, subtypeManager, keyboardManager, keyboard.keyboardTag, presets)
                            }
                        },
                        leadingImageVector = if (isAdded) Icons.Default.Check else Icons.Default.Add,
                        text = "${keyboard.flag} ${keyboard.name}",
                    )
                }
            }
        }
    }
}

private fun addKeyboard(
    context: Context,
    subtypeManager: SubtypeManager,
    keyboardManager: dev.patrickgold.florisboard.ime.keyboard.KeyboardManager,
    keyboardTag: String,
    presets: List<SubtypePreset>?
) {
    if (presets == null) return

    val locale = FlorisLocale.fromTag(keyboardTag)
    val preset = presets.find { it.locale.languageTag() == keyboardTag }
        ?: presets.find { it.locale.language == locale.language }

    if (preset != null) {
        val subtype = preset.toSubtype()
        if (subtypeManager.addSubtype(subtype)) {
            android.util.Log.d("AddKeyboardPanel", "Added keyboard: $keyboardTag")
            // Switch to the new keyboard
            val newSubtypes = subtypeManager.subtypes
            val newSubtype = newSubtypes.find { it.primaryLocale.language == locale.language }
            if (newSubtype != null) {
                subtypeManager.switchToSubtypeById(newSubtype.id)
            }
        }
    }

    // Close the panel
    keyboardManager.activeState.isAddKeyboardVisible = false
}

/**
 * Extension function to check if the add keyboard panel is showing
 */
fun KeyboardState.isAddKeyboardShowing(): Boolean {
    return isAddKeyboardVisible
}
