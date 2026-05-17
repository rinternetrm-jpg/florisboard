/*
 * Copyright (C) 2021-2025 The FlorisBoard Contributors
 * SMARTKLICK: Smartbar with Umschreiben, Antworten, Notiz buttons
 */

package dev.patrickgold.florisboard.ime.smartbar

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.patrickgold.florisboard.FlorisImeService
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.ime.theme.FlorisImeUi
import org.florisboard.lib.snygg.ui.rememberSnyggThemeQuery
import dev.patrickgold.florisboard.keyboardManager
import dev.patrickgold.florisboard.ime.text.keyboard.TextKeyData

private const val TAG = "Smartbar"

// Smartklick colors
private val SmartklickBlue = Color(0xFF2196F3)
private val SmartklickGreen = Color(0xFF4CAF50)
private val SmartklickOrange = Color(0xFFFF9800)
private val SmartklickGray = Color(0xFF757575)

// Rewrite state management - accessible from other composables
object RewriteState {
    var isActive by mutableStateOf(false)
    var originalText by mutableStateOf("")
    var rewrittenText by mutableStateOf("")
    var currentLength by mutableStateOf("short") // "short", "long" - default is short
    var currentTonality by mutableStateOf("native") // "native", "private", "formal", "short"
    var isLoading by mutableStateOf(false)
    var hasSelectedText by mutableStateOf(false)

    fun reset() {
        isActive = false
        originalText = ""
        rewrittenText = ""
        currentLength = "short"
        currentTonality = "native"
        isLoading = false
        hasSelectedText = false
    }
}

// Answer state management - for Antworten feature
object AnswerState {
    var isActive by mutableStateOf(false)
    var showInstructions by mutableStateOf(true) // Show instructions first
    var pastedText by mutableStateOf("") // Text pasted by user in input field
    var messageToAnswer by mutableStateOf("")  // The message we're replying to
    var senderName by mutableStateOf<String?>(null) // Name of sender (from accessibility)
    var generatedAnswer by mutableStateOf("")   // The generated answer
    var currentLength by mutableStateOf("short") // "short", "long"
    var currentTonality by mutableStateOf("native") // "native", "private", "casual", "formal", "professional", "funny"
    var isLoading by mutableStateOf(false)
    var inputMode by mutableStateOf("clipboard") // "clipboard", "accessibility", or "pasted"
    var hasAccessibility by mutableStateOf(false) // Is accessibility service enabled
    var isEmail by mutableStateOf(false) // Is this an email reply
    var appDisplayName by mutableStateOf("Nachricht") // Display name of source app (Gmail, WhatsApp, etc.)

    fun reset() {
        isActive = false
        showInstructions = true
        pastedText = ""
        messageToAnswer = ""
        senderName = null
        generatedAnswer = ""
        currentLength = "short"
        currentTonality = "native"
        isLoading = false
        inputMode = "clipboard"
        hasAccessibility = false
        isEmail = false
        appDisplayName = "Nachricht"
    }
}

/**
 * Smartbar - Shows 3 action buttons above the keyboard
 * In rewrite mode: Shows Zurück + Tonality options
 *
 * Layout: [ Umschreiben | Antworten | Notiz ]
 * Rewrite: [ Zurück | Native | Privat | Formal | Coach ]
 */
@Composable
fun PredictionBar(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    // Get theme colors from keyboard keys
    val keyStyle = rememberSnyggThemeQuery(FlorisImeUi.Key.elementName)
    val windowStyle = rememberSnyggThemeQuery(FlorisImeUi.Window.elementName)
    val keyBackground = keyStyle.background(default = Color(0xFF424242))
    val keyForeground = keyStyle.foreground(default = Color(0xFFF0F0F0))
    val windowBackground = windowStyle.background(default = Color(0xFF212121))

    if (RewriteState.isActive) {
        // Show rewrite mode smartbar with Zurück + Tonalities (scrollable)
        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(44.dp)
                .background(windowBackground)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Zurück button (fixed)
            SmartbarButton(
                text = "← " + stringResource(R.string.smartbar__back),
                icon = "",
                backgroundColor = SmartklickGray,
                textColor = Color.White,
                modifier = Modifier.padding(start = 6.dp),
                onClick = {
                    Log.d(TAG, "Zurück clicked")
                    RewriteState.reset()
                }
            )

            // Tonalities (scrollable)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Tonality: Native (Muttersprachlich)
                TonalityButton(
                    text = stringResource(R.string.smartbar__tonality_native),
                    isSelected = RewriteState.currentTonality == "native",
                    onClick = {
                        RewriteState.currentTonality = "native"
                        regenerateRewrite(context, RewriteState.currentLength)
                    }
                )

                // Tonality: Privat
                TonalityButton(
                    text = stringResource(R.string.smartbar__tonality_private),
                    isSelected = RewriteState.currentTonality == "private",
                    onClick = {
                        RewriteState.currentTonality = "private"
                        regenerateRewrite(context, RewriteState.currentLength)
                    }
                )

                // Tonality: Locker
                TonalityButton(
                    text = stringResource(R.string.smartbar__tonality_casual),
                    isSelected = RewriteState.currentTonality == "casual",
                    onClick = {
                        RewriteState.currentTonality = "casual"
                        regenerateRewrite(context, RewriteState.currentLength)
                    }
                )

                // Tonality: Formal
                TonalityButton(
                    text = stringResource(R.string.smartbar__tonality_formal),
                    isSelected = RewriteState.currentTonality == "formal",
                    onClick = {
                        RewriteState.currentTonality = "formal"
                        regenerateRewrite(context, RewriteState.currentLength)
                    }
                )

                // Tonality: Professionell
                TonalityButton(
                    text = stringResource(R.string.smartbar__tonality_professional),
                    isSelected = RewriteState.currentTonality == "professional",
                    onClick = {
                        RewriteState.currentTonality = "professional"
                        regenerateRewrite(context, RewriteState.currentLength)
                    }
                )

                // Tonality: Lustig
                TonalityButton(
                    text = stringResource(R.string.smartbar__tonality_funny),
                    isSelected = RewriteState.currentTonality == "funny",
                    onClick = {
                        RewriteState.currentTonality = "funny"
                        regenerateRewrite(context, RewriteState.currentLength)
                    }
                )
            }
        }
    } else if (AnswerState.isActive) {
        // Show answer mode smartbar with Zurück (+ Tonalities when not in instructions mode)
        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(44.dp)
                .background(windowBackground)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Zurück button (ALWAYS visible)
            SmartbarButton(
                text = "← " + stringResource(R.string.smartbar__back),
                icon = "",
                backgroundColor = SmartklickGray,
                textColor = Color.White,
                modifier = Modifier.padding(start = 6.dp),
                onClick = {
                    Log.d(TAG, "Answer Zurück clicked")
                    AnswerState.reset()
                }
            )

            if (AnswerState.showInstructions) {
                // Instructions mode - just show title
                Text(
                    text = stringResource(R.string.smartbar__answer),
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                    textAlign = TextAlign.Center
                )
            } else {
                // Answer mode - show tonalities (scrollable)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
            ) {
                // Tonality: Native (Muttersprachlich)
                TonalityButton(
                    text = stringResource(R.string.smartbar__tonality_native),
                    isSelected = AnswerState.currentTonality == "native",
                    onClick = {
                        AnswerState.currentTonality = "native"
                        regenerateAnswer(context)
                    }
                )

                // Tonality: Privat
                TonalityButton(
                    text = stringResource(R.string.smartbar__tonality_private),
                    isSelected = AnswerState.currentTonality == "private",
                    onClick = {
                        AnswerState.currentTonality = "private"
                        regenerateAnswer(context)
                    }
                )

                // Tonality: Locker
                TonalityButton(
                    text = stringResource(R.string.smartbar__tonality_casual),
                    isSelected = AnswerState.currentTonality == "casual",
                    onClick = {
                        AnswerState.currentTonality = "casual"
                        regenerateAnswer(context)
                    }
                )

                // Tonality: Formal
                TonalityButton(
                    text = stringResource(R.string.smartbar__tonality_formal),
                    isSelected = AnswerState.currentTonality == "formal",
                    onClick = {
                        AnswerState.currentTonality = "formal"
                        regenerateAnswer(context)
                    }
                )

                // Tonality: Professionell
                TonalityButton(
                    text = stringResource(R.string.smartbar__tonality_professional),
                    isSelected = AnswerState.currentTonality == "professional",
                    onClick = {
                        AnswerState.currentTonality = "professional"
                        regenerateAnswer(context)
                    }
                )

                // Tonality: Lustig
                TonalityButton(
                    text = stringResource(R.string.smartbar__tonality_funny),
                    isSelected = AnswerState.currentTonality == "funny",
                    onClick = {
                        AnswerState.currentTonality = "funny"
                        regenerateAnswer(context)
                    }
                )
                }
            } // end of else (not showInstructions)
        }
    } else {
        // Show normal Smartbar
        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(44.dp)
                .background(windowBackground)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Button 1: Umschreiben
            SmartbarButton(
                text = stringResource(R.string.smartbar__rewrite),
                icon = "✏️",
                backgroundColor = SmartklickBlue,
                textColor = Color.White,
                modifier = Modifier.weight(1f),
                onClick = {
                    Log.d(TAG, "Umschreiben clicked")
                    onRewriteClick(context)
                }
            )

            // Button 2: Antworten
            SmartbarButton(
                text = stringResource(R.string.smartbar__answer),
                icon = "💬",
                backgroundColor = SmartklickGreen,
                textColor = Color.White,
                modifier = Modifier.weight(1f),
                onClick = {
                    Log.d(TAG, "Antworten clicked")
                    onAnswerClick(context)
                }
            )

            // Button 3: Mikrofon
            SmartbarButton(
                text = "Mikrofon",
                icon = "🎤",
                backgroundColor = SmartklickOrange,
                textColor = Color.White,
                modifier = Modifier.weight(1f),
                onClick = {
                    Log.d(TAG, "Mikrofon clicked")
                    try {
                        val keyboardManager by context.keyboardManager()
                        val voiceKeyData = TextKeyData.SMARTKLICK_VOICE
                        keyboardManager.inputEventDispatcher.sendDown(voiceKeyData)
                        keyboardManager.inputEventDispatcher.sendUp(voiceKeyData)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error triggering voice", e)
                    }
                }
            )
        }
    }
}

/**
 * Rewrite Panel - Replaces the keyboard when in rewrite mode
 * Shows the rewritten text preview and action buttons
 */
@Composable
fun RewritePanel(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val windowStyle = rememberSnyggThemeQuery(FlorisImeUi.Window.elementName)
    val windowBackground = windowStyle.background(default = Color(0xFF212121))

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(windowBackground)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Preview text box (vertical scroll, text wraps)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF333333))
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            if (RewriteState.isLoading) {
                Text(
                    text = "✏️ " + stringResource(R.string.smartbar__rewriting),
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Normal
                )
            } else {
                Text(
                    text = RewriteState.rewrittenText.ifEmpty { "..." },
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Normal,
                    lineHeight = 24.sp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Action buttons row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Kurz button
            RewritePanelButton(
                text = stringResource(R.string.smartbar__short),
                backgroundColor = if (RewriteState.currentLength == "short") SmartklickBlue else SmartklickGray,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (RewriteState.currentLength != "short") {
                        RewriteState.currentLength = "short"
                        regenerateRewrite(context, "short")
                    }
                }
            )

            // Lang button
            RewritePanelButton(
                text = stringResource(R.string.smartbar__long),
                backgroundColor = if (RewriteState.currentLength == "long") SmartklickBlue else SmartklickGray,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (RewriteState.currentLength != "long") {
                        RewriteState.currentLength = "long"
                        regenerateRewrite(context, "long")
                    }
                }
            )

            // Neu button
            RewritePanelButton(
                text = stringResource(R.string.smartbar__new),
                backgroundColor = SmartklickOrange,
                modifier = Modifier.weight(1f),
                onClick = {
                    regenerateRewrite(context, RewriteState.currentLength)
                }
            )

            // Einfügen button
            RewritePanelButton(
                text = stringResource(R.string.smartbar__insert),
                backgroundColor = SmartklickGreen,
                modifier = Modifier.weight(1.2f),
                onClick = {
                    insertRewrittenText(context)
                }
            )
        }
    }
}

/**
 * Answer Panel - Replaces the keyboard when in answer mode
 * Shows instructions first, then message and generated answer
 */
@Composable
fun AnswerPanel(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val windowStyle = rememberSnyggThemeQuery(FlorisImeUi.Window.elementName)
    val windowBackground = windowStyle.background(default = Color(0xFF212121))

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(windowBackground)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (AnswerState.showInstructions) {
            // INPUT MODE - Text field for pasting message + instructions
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                // Header
                Text(
                    text = "💬 " + stringResource(R.string.smartbar__answer_title),
                    color = SmartklickGreen,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                // Text input field
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF333333))
                        .padding(12.dp)
                ) {
                    if (AnswerState.pastedText.isEmpty()) {
                        // Placeholder with instructions
                        Column {
                            Text(
                                text = "📋 " + stringResource(R.string.smartbar__paste_message_title),
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "\n" + stringResource(R.string.smartbar__paste_instructions),
                                color = Color.White.copy(alpha = 0.5f),
                                fontSize = 13.sp,
                                lineHeight = 20.sp
                            )
                        }
                    }
                    BasicTextField(
                        value = AnswerState.pastedText,
                        onValueChange = { AnswerState.pastedText = it },
                        modifier = Modifier.fillMaxSize(),
                        textStyle = androidx.compose.ui.text.TextStyle(
                            color = Color.White,
                            fontSize = 15.sp,
                            lineHeight = 22.sp
                        )
                    )
                }

                // Accessibility section
                if (AnswerState.hasAccessibility) {
                    // Accessibility is enabled
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "✓ " + stringResource(R.string.smartbar__auto_active),
                            color = SmartklickGreen,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                } else {
                    // Accessibility not enabled - show button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF2A2A2A))
                            .clickable {
                                // Open Accessibility Settings
                                try {
                                    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    Toast.makeText(context, context.getString(R.string.smartbar__open_accessibility_settings), Toast.LENGTH_LONG).show()
                                }
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🤖 " + stringResource(R.string.smartbar__auto_mode),
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = stringResource(R.string.smartbar__auto_mode_desc),
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 12.sp
                            )
                        }
                        Text(
                            text = stringResource(R.string.smartbar__enable_auto),
                            color = SmartklickBlue,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Button to proceed
            val generateAnswerText = stringResource(R.string.smartbar__generate_answer)
            val detectMessageText = stringResource(R.string.smartbar__detect_message)
            RewritePanelButton(
                text = if (AnswerState.pastedText.isNotEmpty()) generateAnswerText else if (AnswerState.hasAccessibility) detectMessageText else generateAnswerText,
                backgroundColor = if (AnswerState.pastedText.isNotEmpty() || AnswerState.hasAccessibility) SmartklickGreen else SmartklickGray,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                onClick = {
                    proceedWithAnswer(context)
                }
            )
        } else {
            // ANSWER MODE - Show message and generated answer
            // Original message preview (smaller)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF2A2A2A))
                    .padding(8.dp)
            ) {
                val copiedMessageText = stringResource(R.string.smartbar__copied_message)
                val headerText = when {
                    AnswerState.senderName != null && AnswerState.isEmail -> "📧 ${AnswerState.senderName} (${AnswerState.appDisplayName})"
                    AnswerState.senderName != null -> "📩 ${AnswerState.senderName} (${AnswerState.appDisplayName})"
                    AnswerState.inputMode == "accessibility" && AnswerState.isEmail -> "📧 ${AnswerState.appDisplayName}"
                    AnswerState.inputMode == "accessibility" -> "🤖 ${AnswerState.appDisplayName}"
                    else -> "📋 $copiedMessageText"
                }
                Text(
                    text = headerText,
                    color = if (AnswerState.inputMode == "accessibility") SmartklickGreen else Color.White.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = AnswerState.messageToAnswer,
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Generated answer preview (larger)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF333333))
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (AnswerState.isLoading) {
                    Text(
                        text = "💬 " + stringResource(R.string.smartbar__generating_answer),
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Normal
                    )
                } else {
                    Text(
                        text = AnswerState.generatedAnswer.ifEmpty { "..." },
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Normal,
                        lineHeight = 24.sp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Action buttons row (only in answer mode, not instructions)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Kurz button
                RewritePanelButton(
                    text = stringResource(R.string.smartbar__short),
                    backgroundColor = if (AnswerState.currentLength == "short") SmartklickGreen else SmartklickGray,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (AnswerState.currentLength != "short") {
                            AnswerState.currentLength = "short"
                            regenerateAnswer(context)
                        }
                    }
                )

                // Lang button
                RewritePanelButton(
                    text = stringResource(R.string.smartbar__long),
                    backgroundColor = if (AnswerState.currentLength == "long") SmartklickGreen else SmartklickGray,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (AnswerState.currentLength != "long") {
                            AnswerState.currentLength = "long"
                            regenerateAnswer(context)
                        }
                    }
                )

                // Neu button
                RewritePanelButton(
                    text = stringResource(R.string.smartbar__new),
                    backgroundColor = SmartklickOrange,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        regenerateAnswer(context)
                    }
                )

                // Einfügen button
                RewritePanelButton(
                    text = stringResource(R.string.smartbar__insert),
                    backgroundColor = SmartklickGreen,
                    modifier = Modifier.weight(1.2f),
                    onClick = {
                        insertGeneratedAnswer(context)
                    }
                )
            }
        } // End of else (not showInstructions)
    }
}

@Composable
private fun TonalityButton(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) SmartklickBlue else Color(0xFF424242))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun RewritePanelButton(
    text: String,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(backgroundColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SmartbarButton(
    text: String,
    icon: String,
    backgroundColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "$icon $text",
            color = textColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Handle Umschreiben (Rewrite) button click
 * Shows preview UI instead of directly replacing
 */
private fun onRewriteClick(context: Context) {
    try {
        val ic = FlorisImeService.currentInputConnection()
        if (ic == null) {
            Toast.makeText(context, context.getString(R.string.smartbar__no_connection), Toast.LENGTH_SHORT).show()
            return
        }

        // Get selected text or all text before cursor
        val selectedText = ic.getSelectedText(0)?.toString()?.takeIf { it.isNotEmpty() }
        val hasSelectedText = selectedText != null
        val textToRewrite = selectedText ?: run {
            // Get text before cursor
            ic.getTextBeforeCursor(500, 0)?.toString()?.trim() ?: ""
        }

        if (textToRewrite.isEmpty()) {
            Toast.makeText(context, context.getString(R.string.smartbar__no_text_to_rewrite), Toast.LENGTH_SHORT).show()
            return
        }

        // Store original text and show preview UI
        RewriteState.originalText = textToRewrite
        RewriteState.hasSelectedText = hasSelectedText
        RewriteState.isActive = true
        RewriteState.isLoading = true
        RewriteState.currentLength = "short"

        // Call SmartklickVoiceManager via callback interface
        SmartklickVoiceCallback.get()?.onRewriteText(textToRewrite, "short") { rewrittenText ->
            RewriteState.isLoading = false
            if (rewrittenText != null) {
                RewriteState.rewrittenText = rewrittenText
                Log.d(TAG, "Rewrite preview ready: ${rewrittenText.take(50)}...")
            } else {
                Toast.makeText(context, context.getString(R.string.smartbar__rewrite_failed), Toast.LENGTH_SHORT).show()
                RewriteState.reset()
            }
        } ?: run {
            Toast.makeText(context, context.getString(R.string.smartbar__manager_unavailable), Toast.LENGTH_SHORT).show()
            RewriteState.reset()
        }

    } catch (e: Exception) {
        Log.e(TAG, "Error in onRewriteClick", e)
        Toast.makeText(context, context.getString(R.string.smartbar__error_rewriting), Toast.LENGTH_SHORT).show()
        RewriteState.reset()
    }
}

/**
 * Regenerate rewrite with current tonality and length
 */
private fun regenerateRewrite(context: Context, length: String) {
    if (RewriteState.originalText.isEmpty()) return

    RewriteState.isLoading = true

    // Set tonality first, then rewrite
    SmartklickVoiceCallback.get()?.setRewriteTonality(RewriteState.currentTonality)
    SmartklickVoiceCallback.get()?.onRewriteText(RewriteState.originalText, length) { rewrittenText ->
        RewriteState.isLoading = false
        if (rewrittenText != null) {
            RewriteState.rewrittenText = rewrittenText
            Log.d(TAG, "Regenerated (tonality=${RewriteState.currentTonality}, length=$length): ${rewrittenText.take(50)}...")
        } else {
            Toast.makeText(context, context.getString(R.string.smartbar__retry_failed), Toast.LENGTH_SHORT).show()
        }
    }
}

/**
 * Insert the rewritten text into the input field
 */
private fun insertRewrittenText(context: Context) {
    // Capture values locally to avoid race conditions
    val textToInsert = RewriteState.rewrittenText
    val originalLength = RewriteState.originalText.length
    val hasSelected = RewriteState.hasSelectedText

    if (textToInsert.isEmpty()) {
        Toast.makeText(context, context.getString(R.string.smartbar__no_text_to_insert), Toast.LENGTH_SHORT).show()
        return
    }

    try {
        val ic = FlorisImeService.currentInputConnection()
        if (ic == null) {
            Toast.makeText(context, context.getString(R.string.smartbar__connection_lost), Toast.LENGTH_SHORT).show()
            RewriteState.reset()
            return
        }

        if (hasSelected) {
            // Replace selected text
            ic.commitText(textToInsert, 1)
        } else {
            // Delete old text and insert rewritten
            ic.deleteSurroundingText(originalLength, 0)
            ic.commitText(textToInsert, 1)
        }

        Toast.makeText(context, context.getString(R.string.smartbar__inserted), Toast.LENGTH_SHORT).show()
        Log.d(TAG, "Rewritten text inserted: ${textToInsert.take(50)}...")

        // Translate and show in NativeBar if native language is enabled
        val prefs = context.getSharedPreferences("VoiceKeyboardPrefs", Context.MODE_PRIVATE)
        val nativeLanguageEnabled = prefs.getBoolean("native_language_enabled", true)
        val nativeLanguageCode = prefs.getString("native_language_code", "de") ?: "de"

        if (nativeLanguageEnabled && nativeLanguageCode != "de") {
            // Translate to native language before showing in NativeBar
            SmartklickVoiceCallback.get()?.translateText(textToInsert, nativeLanguageCode) { translatedText ->
                if (translatedText != null) {
                    NativeBarState.show(translatedText, nativeLanguageCode)
                    Log.d(TAG, "Showing NativeBar with translated text: ${translatedText.take(50)}...")
                }
            }
        }

        RewriteState.reset()

    } catch (e: Exception) {
        Log.e(TAG, "Error inserting text", e)
        Toast.makeText(context, context.getString(R.string.smartbar__insert_failed), Toast.LENGTH_SHORT).show()
        RewriteState.reset()
    }
}

/**
 * Handle Antworten (Answer) button click
 * Shows instructions panel first
 */
private fun onAnswerClick(context: Context) {
    try {
        // Check if accessibility is enabled
        val callback = SmartklickVoiceCallback.get()
        val hasAccessibility = callback?.isAccessibilityServiceEnabled() == true

        // Show instructions panel
        AnswerState.isActive = true
        AnswerState.showInstructions = true
        AnswerState.hasAccessibility = hasAccessibility
        AnswerState.currentLength = "short"
        AnswerState.currentTonality = "native"

        Log.d(TAG, "Showing answer instructions panel (accessibility=$hasAccessibility)")

    } catch (e: Exception) {
        Log.e(TAG, "Error in onAnswerClick", e)
        Toast.makeText(context, context.getString(R.string.smartbar__error_answering), Toast.LENGTH_SHORT).show()
        AnswerState.reset()
    }
}

/**
 * Proceed with answer generation after user clicks button
 */
private fun proceedWithAnswer(context: Context) {
    try {
        var messageText: String? = null
        var senderName: String? = null
        var inputMode = "pasted"

        val callback = SmartklickVoiceCallback.get()

        // Priority 1: Use pasted text if available (user explicitly entered it)
        if (AnswerState.pastedText.isNotBlank()) {
            messageText = AnswerState.pastedText.trim()
            inputMode = "pasted"
            Log.d(TAG, "Using pasted text: ${messageText.take(50)}...")
        }

        // Priority 2: Try AccessibilityService if enabled and no pasted text
        if (messageText.isNullOrEmpty() && AnswerState.hasAccessibility) {
            val detectedMessage = callback?.getLastDetectedMessage()
            if (detectedMessage != null) {
                messageText = detectedMessage.text
                senderName = detectedMessage.senderName
                inputMode = "accessibility"
                AnswerState.isEmail = detectedMessage.isEmail
                AnswerState.appDisplayName = detectedMessage.appDisplayName
                Log.d(TAG, "Using message from AccessibilityService: ${messageText.take(50)}... (isEmail=${detectedMessage.isEmail}, app=${detectedMessage.appDisplayName})")
            }
        }

        // NO automatic clipboard fallback - user must explicitly paste text
        // This prevents using old/irrelevant clipboard content

        // Check if we have a message
        if (messageText.isNullOrEmpty()) {
            Toast.makeText(context, context.getString(R.string.smartbar__paste_message_hint), Toast.LENGTH_LONG).show()
            return
        }

        // Store message and switch to answer view
        AnswerState.messageToAnswer = messageText
        AnswerState.senderName = senderName
        AnswerState.inputMode = inputMode
        AnswerState.showInstructions = false
        AnswerState.isLoading = true

        Log.d(TAG, "Generating answer for ($inputMode): ${messageText.take(50)}...")

        // Generate answer (pass isEmail for email-specific formatting)
        callback?.generateAnswer(messageText, AnswerState.currentLength, AnswerState.currentTonality, AnswerState.isEmail) { answer ->
            AnswerState.isLoading = false
            if (answer != null) {
                AnswerState.generatedAnswer = answer
                Log.d(TAG, "Answer generated (isEmail=${AnswerState.isEmail}): ${answer.take(50)}...")
            } else {
                Toast.makeText(context, context.getString(R.string.smartbar__answer_failed), Toast.LENGTH_SHORT).show()
            }
        } ?: run {
            Toast.makeText(context, context.getString(R.string.smartbar__manager_unavailable), Toast.LENGTH_SHORT).show()
            AnswerState.showInstructions = true
            AnswerState.isLoading = false
        }

    } catch (e: Exception) {
        Log.e(TAG, "Error in proceedWithAnswer", e)
        Toast.makeText(context, context.getString(R.string.smartbar__error_answering), Toast.LENGTH_SHORT).show()
        AnswerState.showInstructions = true
        AnswerState.isLoading = false
    }
}

/**
 * Regenerate answer with current tonality and length
 */
private fun regenerateAnswer(context: Context) {
    if (AnswerState.messageToAnswer.isEmpty()) return

    AnswerState.isLoading = true

    SmartklickVoiceCallback.get()?.generateAnswer(
        AnswerState.messageToAnswer,
        AnswerState.currentLength,
        AnswerState.currentTonality,
        AnswerState.isEmail
    ) { answer ->
        AnswerState.isLoading = false
        if (answer != null) {
            AnswerState.generatedAnswer = answer
            Log.d(TAG, "Answer regenerated (tonality=${AnswerState.currentTonality}, length=${AnswerState.currentLength}, isEmail=${AnswerState.isEmail}): ${answer.take(50)}...")
        } else {
            Toast.makeText(context, context.getString(R.string.smartbar__retry_failed), Toast.LENGTH_SHORT).show()
        }
    }
}

/**
 * Insert the generated answer into the input field
 */
private fun insertGeneratedAnswer(context: Context) {
    val answerToInsert = AnswerState.generatedAnswer

    if (answerToInsert.isEmpty()) {
        Toast.makeText(context, context.getString(R.string.smartbar__no_answer_to_insert), Toast.LENGTH_SHORT).show()
        return
    }

    try {
        val ic = FlorisImeService.currentInputConnection()
        if (ic == null) {
            Toast.makeText(context, context.getString(R.string.smartbar__connection_lost), Toast.LENGTH_SHORT).show()
            AnswerState.reset()
            return
        }

        // Insert the generated answer
        ic.commitText(answerToInsert, 1)

        Toast.makeText(context, context.getString(R.string.smartbar__answer_inserted), Toast.LENGTH_SHORT).show()
        Log.d(TAG, "Answer inserted: ${answerToInsert.take(50)}...")

        // Translate and show in NativeBar if native language is enabled
        val prefs = context.getSharedPreferences("VoiceKeyboardPrefs", Context.MODE_PRIVATE)
        val nativeLanguageEnabled = prefs.getBoolean("native_language_enabled", true)
        val nativeLanguageCode = prefs.getString("native_language_code", "de") ?: "de"

        if (nativeLanguageEnabled && nativeLanguageCode != "de") {
            SmartklickVoiceCallback.get()?.translateText(answerToInsert, nativeLanguageCode) { translatedText ->
                if (translatedText != null) {
                    NativeBarState.show(translatedText, nativeLanguageCode)
                    Log.d(TAG, "Showing NativeBar with translated answer: ${translatedText.take(50)}...")
                }
            }
        }

        AnswerState.reset()

    } catch (e: Exception) {
        Log.e(TAG, "Error inserting answer", e)
        Toast.makeText(context, context.getString(R.string.smartbar__insert_failed), Toast.LENGTH_SHORT).show()
        AnswerState.reset()
    }
}

/**
 * Handle Notiz (Note) button click
 */
private fun onNoteClick(context: Context) {
    try {
        Toast.makeText(context, context.getString(R.string.smartbar__notes), Toast.LENGTH_SHORT).show()
        // TODO: Implement notes panel

    } catch (e: Exception) {
        Log.e(TAG, "Error in onNoteClick", e)
        Toast.makeText(context, context.getString(R.string.smartbar__error_notes), Toast.LENGTH_SHORT).show()
    }
}
