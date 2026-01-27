/*
 * Copyright (C) 2021-2025 The FlorisBoard Contributors
 * SMARTKLICK: Native Bar - Shows translation in user's native language
 */

package dev.patrickgold.florisboard.ime.smartbar

import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import dev.patrickgold.florisboard.R
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource

private const val TAG = "NativeBar"

// Colors
private val NativeBarBackground = Color(0xFF0f172a)  // Dark slate
private val NativeBarTextColor = Color(0xFFfbbf24)   // Amber/Yellow
private val NativeBarCloseColor = Color(0xFF64748b)  // Slate gray

/**
 * Language configuration for Native Bar
 */
object NativeLanguageConfig {
    data class Language(
        val code: String,
        val flag: String,
        val name: String,
        val nativeName: String,
        val isRtl: Boolean = false
    )

    val SUPPORTED_LANGUAGES = listOf(
        // European Languages
        Language("de", "🇩🇪", "Deutsch", "Deutsch"),
        Language("en", "🇬🇧", "Englisch", "English"),
        Language("fr", "🇫🇷", "Französisch", "Français"),
        Language("es", "🇪🇸", "Spanisch", "Español"),
        Language("it", "🇮🇹", "Italienisch", "Italiano"),
        Language("pt", "🇵🇹", "Portugiesisch", "Português"),
        Language("nl", "🇳🇱", "Niederländisch", "Nederlands"),
        Language("da", "🇩🇰", "Dänisch", "Dansk"),
        Language("sv", "🇸🇪", "Schwedisch", "Svenska"),
        Language("no", "🇳🇴", "Norwegisch", "Norsk"),
        Language("fi", "🇫🇮", "Finnisch", "Suomi"),
        Language("pl", "🇵🇱", "Polnisch", "Polski"),
        Language("cs", "🇨🇿", "Tschechisch", "Čeština"),
        Language("hu", "🇭🇺", "Ungarisch", "Magyar"),
        Language("ro", "🇷🇴", "Rumänisch", "Română"),
        Language("el", "🇬🇷", "Griechisch", "Ελληνικά"),
        // Slavic Languages
        Language("ru", "🇷🇺", "Russisch", "Русский"),
        Language("uk", "🇺🇦", "Ukrainisch", "Українська"),
        // Middle Eastern Languages (RTL)
        Language("ar", "🇸🇦", "Arabisch", "العربية", isRtl = true),
        Language("tr", "🇹🇷", "Türkisch", "Türkçe"),
        Language("kmr", "☀️", "Kurdisch (Kurmancî)", "Kurdî", isRtl = false),
        Language("fa", "🇮🇷", "Persisch", "فارسی", isRtl = true),
        Language("he", "🇮🇱", "Hebräisch", "עברית", isRtl = true),
        // Asian Languages
        Language("zh", "🇨🇳", "Chinesisch", "中文"),
        Language("ja", "🇯🇵", "Japanisch", "日本語"),
        Language("ko", "🇰🇷", "Koreanisch", "한국어"),
        Language("hi", "🇮🇳", "Hindi", "हिन्दी"),
        Language("ur", "🇵🇰", "Urdu", "اردو", isRtl = true),
        Language("bn", "🇧🇩", "Bengalisch", "বাংলা"),
        Language("vi", "🇻🇳", "Vietnamesisch", "Tiếng Việt"),
        Language("th", "🇹🇭", "Thailändisch", "ไทย"),
        Language("id", "🇮🇩", "Indonesisch", "Bahasa Indonesia"),
        Language("ms", "🇲🇾", "Malaiisch", "Bahasa Melayu"),
        // African Languages
        Language("sw", "🇰🇪", "Suaheli", "Kiswahili")
    )

    fun getFlag(code: String): String =
        SUPPORTED_LANGUAGES.find { it.code == code }?.flag ?: "🌐"

    fun isRtl(code: String): Boolean =
        SUPPORTED_LANGUAGES.find { it.code == code }?.isRtl ?: false

    fun getName(code: String): String =
        SUPPORTED_LANGUAGES.find { it.code == code }?.name ?: code

    fun getNativeName(code: String): String =
        SUPPORTED_LANGUAGES.find { it.code == code }?.nativeName ?: code
}

/**
 * State holder for NativeBar
 */
object NativeBarState {
    private val _isVisible = mutableStateOf(false)
    private val _translation = mutableStateOf("")
    private val _languageCode = mutableStateOf("ar")
    private val _isExpanded = mutableStateOf(false)

    val isVisible: Boolean get() = _isVisible.value
    val translation: String get() = _translation.value
    val languageCode: String get() = _languageCode.value
    val isExpanded: Boolean get() = _isExpanded.value

    fun show(translation: String, languageCode: String) {
        if (translation.isBlank()) return
        Log.d(TAG, "Showing NativeBar: $languageCode -> ${translation.take(50)}...")
        _translation.value = translation
        _languageCode.value = languageCode
        _isVisible.value = true
        _isExpanded.value = false  // Start collapsed
    }

    fun hide() {
        Log.d(TAG, "Hiding NativeBar")
        _isVisible.value = false
        _isExpanded.value = false
    }

    fun toggleExpanded() {
        _isExpanded.value = !_isExpanded.value
        Log.d(TAG, "NativeBar expanded: ${_isExpanded.value}")
    }

    fun clear() {
        _translation.value = ""
        _languageCode.value = "ar"
        _isVisible.value = false
        _isExpanded.value = false
    }
}

/**
 * Native Bar Composable - Shows translation in user's native language
 *
 * Layout: [Flag] [Translated Text] [X-Button]
 *
 * - Normal: Compact view with truncated text
 * - Long Press: Expands to show full text
 * - Long Press again: Collapses back
 *
 * Supports RTL languages (Arabic, Kurdish, Persian, Hebrew, Urdu).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NativeBar(
    modifier: Modifier = Modifier,
) {
    val isVisible = NativeBarState.isVisible
    val translation = NativeBarState.translation
    val languageCode = NativeBarState.languageCode
    val isExpanded = NativeBarState.isExpanded

    val flag = NativeLanguageConfig.getFlag(languageCode)
    val nativeName = NativeLanguageConfig.getNativeName(languageCode)
    val isRtl = NativeLanguageConfig.isRtl(languageCode)

    // For RTL text display
    val layoutDirection = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    AnimatedVisibility(
        visible = isVisible && translation.isNotBlank(),
        enter = slideInVertically(
            initialOffsetY = { -it },
            animationSpec = tween(200)
        ),
        exit = slideOutVertically(
            targetOffsetY = { -it },
            animationSpec = tween(200)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(NativeBarBackground)
                .animateContentSize(animationSpec = tween(200))
                .combinedClickable(
                    onClick = { /* Normal click does nothing */ },
                    onLongClick = { NativeBarState.toggleExpanded() }
                )
                .padding(horizontal = 12.dp, vertical = if (isExpanded) 16.dp else 10.dp)
        ) {
            if (isExpanded) {
                // EXPANDED MODE: Flag + language name on top, text below
                // Header row with flag, language name and close button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = flag,
                            fontSize = 24.sp,
                        )
                        Text(
                            text = nativeName,
                            color = Color(0xFF94a3b8),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Close button
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable { NativeBarState.hide() },
                        contentAlignment = Alignment.Center,
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            modifier = Modifier.size(20.dp),
                            tint = NativeBarCloseColor
                        )
                    }
                }

                // Translation text (expanded)
                CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                    Text(
                        text = translation,
                        color = NativeBarTextColor,
                        fontSize = 20.sp,
                        lineHeight = 28.sp,
                        maxLines = Int.MAX_VALUE,
                        overflow = TextOverflow.Visible,
                        textAlign = if (isRtl) TextAlign.End else TextAlign.Start,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    )
                }

                // Hint text
                Text(
                    text = stringResource(R.string.nativebar__long_press_minimize),
                    color = Color(0xFF64748b),
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                )
            } else {
                // COLLAPSED MODE: Flag + Text + Close button all in one row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Flag
                    Text(
                        text = flag,
                        fontSize = 18.sp,
                    )

                    // Translation text (takes remaining space)
                    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                        Text(
                            text = translation,
                            color = NativeBarTextColor,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = if (isRtl) TextAlign.End else TextAlign.Start,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Close button
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable { NativeBarState.hide() },
                        contentAlignment = Alignment.Center,
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            modifier = Modifier.size(18.dp),
                            tint = NativeBarCloseColor
                        )
                    }
                }
            }
        }
    }
}
