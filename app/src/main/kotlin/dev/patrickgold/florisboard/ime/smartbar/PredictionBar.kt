/*
 * Copyright (C) 2021-2025 The FlorisBoard Contributors
 * SMARTKLICK: GPT-4o-mini Word Prediction Bar
 */

package dev.patrickgold.florisboard.ime.smartbar

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.patrickgold.florisboard.FlorisImeService
import dev.patrickgold.florisboard.ime.theme.FlorisImeUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.florisboard.lib.snygg.ui.rememberSnyggThemeQuery
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "PredictionBar"
private const val PREDICT_URL = "https://voice.smartklick.de/gpt/predict"

private val SmartklickGreen = Color(0xFF4CAF50)         // K-button green

/**
 * State holder for predictions
 */
object PredictionState {
    private val _predictions = mutableStateOf(listOf<String>())
    private val _completion = mutableStateOf<String?>(null)
    private val _isLoading = mutableStateOf(false)
    private val _lastContext = mutableStateOf("")
    private val _currentWord = mutableStateOf("")
    private val _isPaused = mutableStateOf(false)

    val predictions: List<String> get() = _predictions.value
    val completion: String? get() = _completion.value
    val isLoading: Boolean get() = _isLoading.value
    val currentWord: String get() = _currentWord.value
    val isPaused: Boolean get() = _isPaused.value

    fun setPredictions(newPredictions: List<String>, newCompletion: String?, currentWord: String) {
        if (_isPaused.value) return  // Don't update while paused
        _predictions.value = newPredictions.take(3)
        _completion.value = newCompletion
        _currentWord.value = currentWord
    }

    fun setLoading(loading: Boolean) {
        _isLoading.value = loading
    }

    fun pause() {
        _isPaused.value = true
    }

    fun resume() {
        _isPaused.value = false
        _lastContext.value = ""  // Force refresh on next check
    }

    fun shouldUpdate(newContext: String): Boolean {
        if (_isPaused.value) return false
        if (newContext == _lastContext.value) return false
        _lastContext.value = newContext
        return true
    }
}

/**
 * GPT Prediction Bar - Shows 3 word predictions above the keyboard
 *
 * Layout: [ Word 1 | Word 2 (completion) | Word 3 ]
 *
 * Uses GPT-4o-mini for contextual word prediction.
 * Always visible with placeholder slots.
 */
@Composable
fun PredictionBar(
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val predictions = PredictionState.predictions
    val completion = PredictionState.completion
    val storedCurrentWord = PredictionState.currentWord

    // Get theme colors from keyboard keys
    val keyStyle = rememberSnyggThemeQuery(FlorisImeUi.Key.elementName)
    val windowStyle = rememberSnyggThemeQuery(FlorisImeUi.Window.elementName)
    val keyBackground = keyStyle.background(default = Color(0xFF424242))
    val keyForeground = keyStyle.foreground(default = Color(0xFFF0F0F0))
    val windowBackground = windowStyle.background(default = Color(0xFF212121))

    // HTTP Client
    val httpClient = remember {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    // Current input state
    var currentWord by remember { mutableStateOf("") }
    var predictionJob by remember { mutableStateOf<Job?>(null) }

    // Listen to text changes
    LaunchedEffect(Unit) {
        while (true) {
            delay(300) // Check every 300ms for faster response

            if (PredictionState.isPaused) continue

            try {
                val ic = FlorisImeService.currentInputConnection() ?: continue

                // Get text before cursor (last 100 chars for context)
                val textBefore = ic.getTextBeforeCursor(100, 0)?.toString() ?: ""

                // Parse current word and previous context
                // SMARTKLICK FIX: Treat punctuation (.!?;:) as word boundaries
                val wordBoundaryChars = setOf(' ', '.', '!', '?', ';', ':', '\n')
                val lastChar = textBefore.lastOrNull()
                val endsWithBoundary = lastChar != null && lastChar in wordBoundaryChars

                // Split by whitespace for context words
                val words = textBefore.trim().split(Regex("\\s+"))

                // For currentWord: find text after the last word boundary (space OR punctuation)
                val lastBoundaryIndex = textBefore.indexOfLast { it in wordBoundaryChars }
                val newCurrentWord = if (endsWithBoundary || textBefore.isEmpty()) {
                    ""
                } else if (lastBoundaryIndex >= 0) {
                    textBefore.substring(lastBoundaryIndex + 1)
                } else {
                    textBefore
                }

                val newPreviousWords = if (endsWithBoundary) {
                    words.takeLast(3).joinToString(" ")
                } else {
                    words.dropLast(1).takeLast(3).joinToString(" ")
                }

                // Check if we need to update predictions
                val contextKey = "$newPreviousWords|$newCurrentWord"
                if (!PredictionState.shouldUpdate(contextKey)) continue

                currentWord = newCurrentWord

                // Cancel previous job and start new prediction
                predictionJob?.cancel()
                predictionJob = scope.launch {
                    fetchPredictions(httpClient, newCurrentWord, newPreviousWords)
                }

            } catch (e: Exception) {
                Log.e(TAG, "Error reading input", e)
            }
        }
    }

    // Always show the bar with 3 slots
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(windowBackground)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Slot 1: First next word
        val word1 = predictions.getOrNull(0) ?: ""
        PredictionItem(
            text = word1,
            isCompletion = false,
            keyBackground = keyBackground,
            keyForeground = keyForeground,
            modifier = Modifier.weight(1f),
            onClick = {
                if (word1.isNotEmpty()) {
                    // Read current word at click time, not render time!
                    insertPrediction(word1, PredictionState.currentWord)
                }
            }
        )

        // Slot 2: Completion (middle, highlighted) or second prediction
        val word2 = predictions.getOrNull(1) ?: completion ?: ""
        val isExactCompletion = completion != null && word2 == completion
        PredictionItem(
            text = word2,
            isCompletion = isExactCompletion,
            keyBackground = keyBackground,
            keyForeground = keyForeground,
            modifier = Modifier.weight(1f),
            onClick = {
                if (word2.isNotEmpty()) {
                    insertPrediction(word2, PredictionState.currentWord)
                }
            }
        )

        // Slot 3: Second next word
        val word3 = predictions.getOrNull(2) ?: ""
        PredictionItem(
            text = word3,
            isCompletion = false,
            keyBackground = keyBackground,
            keyForeground = keyForeground,
            modifier = Modifier.weight(1f),
            onClick = {
                if (word3.isNotEmpty()) {
                    insertPrediction(word3, PredictionState.currentWord)
                }
            }
        )
    }
}

@Composable
private fun PredictionItem(
    text: String,
    isCompletion: Boolean,
    keyBackground: Color,
    keyForeground: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    // Use theme colors from keyboard keys
    val backgroundColor = when {
        isCompletion && text.isNotEmpty() -> SmartklickGreen
        else -> keyBackground  // Same as normal keyboard keys
    }

    val textColor = when {
        isCompletion && text.isNotEmpty() -> Color.White
        else -> keyForeground  // Same as normal keyboard keys
    }

    Box(
        modifier = modifier
            .height(32.dp)
            .shadow(2.dp, RoundedCornerShape(6.dp))  // Same shadow as keys
            .clip(RoundedCornerShape(6.dp))
            .background(backgroundColor)
            .then(
                if (text.isNotEmpty()) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        if (text.isNotEmpty()) {
            Text(
                text = text,
                color = textColor,
                fontSize = 14.sp,
                fontWeight = if (isCompletion) FontWeight.Medium else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Fetch predictions from GPT-4o-mini API
 */
private suspend fun fetchPredictions(
    client: OkHttpClient,
    currentWord: String,
    previousWords: String
) {
    PredictionState.setLoading(true)

    try {
        withContext(Dispatchers.IO) {
            val requestBody = JSONObject().apply {
                put("currentWord", currentWord)
                put("previousWord", previousWords.split(" ").lastOrNull() ?: "")
                put("sentence", previousWords)
            }

            Log.d(TAG, "Fetching predictions: currentWord='$currentWord', context='$previousWords'")

            val request = Request.Builder()
                .url(PREDICT_URL)
                .post(requestBody.toString().toRequestBody("application/json".toMediaType()))
                .header("Content-Type", "application/json")
                .build()

            val response = client.newCall(request).execute()
            val responseBody = response.body?.string()

            if (response.isSuccessful && responseBody != null) {
                val json = JSONObject(responseBody)
                if (json.optBoolean("success", false)) {
                    val predictionsArray = json.optJSONArray("predictions")
                    val predictionsList = mutableListOf<String>()

                    if (predictionsArray != null) {
                        for (i in 0 until predictionsArray.length()) {
                            val pred = predictionsArray.optString(i, "")
                            if (pred.isNotBlank() && pred.length <= 25) {
                                predictionsList.add(pred)
                            }
                        }
                    }

                    val completion = json.optString("completion", "").takeIf { it.isNotBlank() && it.length <= 25 }

                    Log.d(TAG, "Predictions received: $predictionsList, completion: $completion")
                    PredictionState.setPredictions(predictionsList, completion, currentWord)
                } else {
                    Log.w(TAG, "Prediction API returned success=false")
                }
            } else {
                Log.e(TAG, "Prediction API error: ${response.code}")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Prediction fetch failed", e)
    } finally {
        PredictionState.setLoading(false)
    }
}

/**
 * Insert prediction into the text field
 * Reads FRESH text from InputConnection to decide completion vs next-word
 */
private fun insertPrediction(prediction: String, currentWordHint: String) {
    try {
        val ic = FlorisImeService.currentInputConnection() ?: return

        // Pause updates to prevent flicker
        PredictionState.pause()

        // Finish any composing text first
        ic.finishComposingText()

        // Read FRESH text from input - this is the source of truth
        val textBefore = ic.getTextBeforeCursor(50, 0)?.toString() ?: ""

        // SMARTKLICK FIX: Treat punctuation as word boundaries
        val wordBoundaryChars = setOf(' ', '.', '!', '?', ';', ':', '\n')
        val lastChar = textBefore.lastOrNull()
        val endsWithBoundary = textBefore.isEmpty() || (lastChar != null && lastChar in wordBoundaryChars)

        // Get actual current word from text (after last word boundary)
        val actualWord = if (endsWithBoundary) {
            ""
        } else {
            val lastBoundary = textBefore.indexOfLast { it in wordBoundaryChars }
            if (lastBoundary >= 0) textBefore.substring(lastBoundary + 1) else textBefore
        }

        Log.d(TAG, "INSERT: pred='$prediction', text='...${textBefore.takeLast(15)}', actualWord='$actualWord', hint='$currentWordHint'")

        // Decide: completion or next-word?
        val shouldComplete = actualWord.isNotEmpty() &&
                            prediction.lowercase().startsWith(actualWord.lowercase())

        if (shouldComplete) {
            // COMPLETION: Delete partial word, insert full word + space
            ic.deleteSurroundingText(actualWord.length, 0)
            ic.commitText("$prediction ", 1)
            Log.d(TAG, "COMPLETION: '$actualWord' -> '$prediction '")
        } else {
            // NEXT WORD: Insert with space handling
            if (endsWithBoundary) {
                ic.commitText("$prediction ", 1)
                Log.d(TAG, "NEXT (after boundary): '$prediction '")
            } else {
                ic.commitText(" $prediction ", 1)
                Log.d(TAG, "NEXT (no boundary): ' $prediction '")
            }
        }

        // Resume after a short delay
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            PredictionState.resume()
        }, 250)

    } catch (e: Exception) {
        Log.e(TAG, "Failed to insert prediction", e)
        PredictionState.resume()
    }
}
