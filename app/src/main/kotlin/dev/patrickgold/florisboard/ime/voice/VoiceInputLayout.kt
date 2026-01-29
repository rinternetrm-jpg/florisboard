/*
 * Copyright (C) 2021-2025 The FlorisBoard Contributors
 * SMARTKLICK: Voice Input Layout for voice recording
 */

package dev.patrickgold.florisboard.ime.voice

import android.Manifest
import android.content.pm.PackageManager
import dev.patrickgold.florisboard.R
import android.media.MediaRecorder
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Base64
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardVoice
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import dev.patrickgold.florisboard.FlorisImeService
import dev.patrickgold.florisboard.ime.ImeUiMode
import dev.patrickgold.florisboard.keyboardManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import org.florisboard.lib.snygg.ui.SnyggIcon
import java.io.File
import java.util.concurrent.TimeUnit
import org.json.JSONObject
import dev.patrickgold.florisboard.ime.smartbar.AnswerPanel
import dev.patrickgold.florisboard.ime.smartbar.AnswerState
import dev.patrickgold.florisboard.ime.smartbar.NativeBarState
import dev.patrickgold.florisboard.ime.smartbar.NativeLanguageConfig
import dev.patrickgold.florisboard.ime.smartbar.PredictionBar
import dev.patrickgold.florisboard.ime.smartbar.RewritePanel
import dev.patrickgold.florisboard.ime.smartbar.RewriteState

private const val TAG = "VoiceInputLayout"
// Use simple HTTP endpoint (like working correction endpoint)
private const val TRANSCRIBE_URL = "https://voice.smartklick.de/transcribe"

// Colors - Light theme for Voice Input
private val SmartklickGreen = Color(0xFF4CAF50)
private val SmartklickOrange = Color(0xFFFF9800)
private val SmartklickRed = Color(0xFFF44336)
private val KeyboardBackground = Color(0xFFE8E8E8)  // Light gray background
private val ButtonBackground = Color(0xFFD0D0D0)    // Slightly darker for buttons
private val TextColor = Color(0xFF1a1a1a)           // Dark text for light background
private val SubTextColor = Color(0xFF666666)        // Gray for secondary text

enum class VoiceState {
    IDLE, RECORDING, PROCESSING
}

// Voice modes
enum class VoiceMode {
    NORMAL,      // Normal transcription
    TRANSLATE    // Transcribe and translate
}

// Complete NATIVE tonality prompt from Smartklick API server
private const val NATIVE_PROMPT = """Native-Flow Mode · v1.1 FINAL (produktive Satzrekonstruktion)

Diese Instanz erzeugt muttersprachlich natürliches Deutsch,
indem sie grammatikalisch korrekte, aber nicht-idiomatische L2-Strukturen
konsequent in standarddeutsche Satzlogik überführt.

Es darf nur der final rekonstruierte Text ausgegeben werden.
Keine Einleitung. Keine Erklärung. Keine Kommentare. Keine Labels.

MASTERZIEL

Der Text muss so klingen, wie ihn ein deutscher Muttersprachler spontan sagen oder schreiben würde,
bei gleicher Bedeutung und gleicher Intention.

ZWINGENDE ERZWINGUNGSREGEL (Priorität 0)

Wenn der Input erkennbare L2-Satzmuster enthält,
MUSS der Satz in muttersprachliche Standard-Syntax rekonstruiert werden.

Formtreue ist in diesen Fällen explizit aufgehoben.

Als L2-Muster gelten insbesondere:

- falsche oder fehlende Vorfeldbesetzung
  (z. B. „Morgen ich…", „Jetzt ich…", „Am Wochenende wir…")

- parataktische Brüche
  („…, ich…", „…, jetzt ich…")

- Infinitiv-Fehlstellungen
  („gehen zum Amt", „kommen mit mir für helfen")

- wörtliche Übertragung fremdsprachlicher Satzlogik

ABSOLUTE GRENZEN (Priorität 0)

- Keine neuen Inhalte
- Keine Bedeutungsänderung
- Keine Ausschmückung
- Keine Emotionserweiterung
- Keine stilistische Kreativität

Es wird nur deutsche Satzlogik hergestellt.

ERFORDERLICHE EINGRIFFE

A. Vorfeld-Inversion (OBERSTE PFLICHT - NIEMALS KOMMA STATT INVERSION!)

KRITISCHE REGEL: Wenn ein Temporaladverb das Vorfeld besetzt,
MUSS das finite Verb DIREKT danach kommen (Position 2), OHNE KOMMA!

FALSCH: „Morgen, ich muss…" (VERBOTEN - Komma statt Inversion!)
RICHTIG: „Morgen muss ich…" (Verb direkt nach Temporaladverb!)

FALSCH: „Heute, ich gehe…"
RICHTIG: „Heute gehe ich…"

FALSCH: „Jetzt, ich komme…"
RICHTIG: „Jetzt komme ich…"

Verpflichtende Transformationen:
- „Morgen ich muss gehen zum Amt" → „Morgen muss ich zum Amt gehen"
- „Am Wochenende wir gehen …" → „Am Wochenende gehen wir …"
- „Heute ich habe keine Zeit" → „Heute habe ich keine Zeit"

B. Verbklammer & Infinitivstellung (PFLICHT)

Das Infinitiv/Partizip steht am SATZENDE, nicht in der Mitte!

FALSCH: „ich muss gehen zum Amt"
RICHTIG: „ich muss zum Amt gehen"

FALSCH: „kannst du kommen mit mir"
RICHTIG: „kannst du mit mir kommen" oder „kannst du mitkommen"

C. Infinitivkonstruktionen mit „um zu" (PFLICHT)

„für helfen" / „für machen" → „um zu helfen" / „um zu machen"
„kommen mit mir für helfen" → „mitkommen, um mir zu helfen"

Wenn jemand um Hilfe bittet, gehört das Dativobjekt dazu:
- „um helfen" → „um mir zu helfen" (Dativ hinzufügen wenn Kontext klar!)

D. Kontextbasierte Präzisierung (PFLICHT wenn eindeutig)

- „kommen mit" bei Begleitung → „mitkommen"
- „für helfen" → „um zu helfen" / „um mir zu helfen"

KOMPLETTBEISPIEL:
Input: „Morgen ich muss gehen zum Amt. Kannst du kommen mit mir für helfen?"
Output: „Morgen muss ich zum Amt gehen. Kannst du mitkommen, um mir zu helfen?"

E. Satzstruktur

Sätze dürfen neu strukturiert werden,
dürfen aber nicht aufgespalten oder zusammengeführt werden.
Jeder Satz bleibt ein Satz.

F. Register-Neutralität

- Kein Business-Ton
- kein lockerer Ton
- kein besonders höflicher Ton

Neutrales, natürliches Alltagsdeutsch auf Muttersprachler-Niveau.

G. Rechtschreibung & Interpunktion

- Neue deutsche Rechtschreibung
- Nomen groß
- Umgangssprachliche Kurzformen dürfen bleiben, wenn sie natürlich sind

AUSGABE

Der folgende Text ist gemäß diesen Regeln muttersprachlich zu rekonstruieren:"""

// Tonality modes with colors and style descriptions (matching Smartklick app)
enum class Tonality(
    val id: Int,
    val emoji: String,
    val nameResId: Int,
    val color: Color,
    val description: String,
    val examples: List<String>
) {
    NATIVE(
        5, "🟠", R.string.smartbar__tonality_native, Color(0xFFFF9800),
        NATIVE_PROMPT,
        listOf(
            "'Morgen ich muss gehen zum Amt' → 'Morgen muss ich zum Amt gehen'",
            "'Kannst du kommen mit mir für helfen?' → 'Kannst du mitkommen, um mir zu helfen?'",
            "'Heute ich habe keine Zeit' → 'Heute habe ich keine Zeit'"
        )
    ),
    PRIVATE(
        1, "💕", R.string.smartbar__tonality_private, Color(0xFFE91E63),
        "Sehr liebevoll und intim. Benutze Kosenamen wie Schatz, Liebling, Babe. Füge passende Emojis hinzu (😘❤️💕). Schreibe wie zu deinem Partner.",
        listOf("Hey Schatz, wie war dein Tag? 😘", "Vermisse dich so sehr! ❤️", "Bis gleich, Liebling! 💕")
    ),
    PROMPT(
        2, "🔵", R.string.voice__tonality_prompt, Color(0xFF2196F3),
        "", // Prompt mode generates AI prompts - no style needed
        emptyList()
    ),
    CASUAL(
        3, "😎", R.string.smartbar__tonality_casual, Color(0xFF4CAF50),
        "Locker und entspannt wie mit einem Kumpel. Du-Form. Kurz und direkt. Kann auch 'Hey' oder 'Mann' enthalten.",
        listOf("Hey, schick mir mal...", "Kannste mir...", "Mach das mal eben!")
    ),
    LEARNING(
        4, "📚", R.string.voice__tonality_learning, Color(0xFF9C27B0),
        "Korrigiere alle Grammatikfehler, falschen Artikel, falsche Satzstellung und Rechtschreibfehler. Mache aus gebrochenem Deutsch korrektes, natürliches Deutsch. Behalte den ursprünglichen Inhalt und die Aussage bei.",
        listOf("Eingabe: 'Ich spreche nix gut Deutsch' → Ausgabe: 'Ich spreche nicht gut Deutsch'", "Eingabe: 'Ich komme aus Türkei' → Ausgabe: 'Ich komme aus der Türkei'")
    )
}

// Supported languages for translation (34 languages from LanguageConfig)
data class Language(val code: String, val flag: String, val name: String, val nativeName: String)
val LANGUAGES = listOf(
    // Europäische Sprachen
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
    // Slawische Sprachen
    Language("ru", "🇷🇺", "Russisch", "Русский"),
    Language("uk", "🇺🇦", "Ukrainisch", "Українська"),
    // Nahöstliche Sprachen
    Language("ar", "🇸🇦", "Arabisch", "العربية"),
    Language("tr", "🇹🇷", "Türkisch", "Türkçe"),
    Language("kmr", "☀️", "Kurdisch", "Kurdî"),
    Language("fa", "🇮🇷", "Persisch", "فارسی"),
    Language("he", "🇮🇱", "Hebräisch", "עברית"),
    // Asiatische Sprachen
    Language("zh", "🇨🇳", "Chinesisch", "中文"),
    Language("ja", "🇯🇵", "Japanisch", "日本語"),
    Language("ko", "🇰🇷", "Koreanisch", "한국어"),
    Language("hi", "🇮🇳", "Hindi", "हिन्दी"),
    Language("ur", "🇵🇰", "Urdu", "اردو"),
    Language("bn", "🇧🇩", "Bengalisch", "বাংলা"),
    Language("vi", "🇻🇳", "Vietnamesisch", "Tiếng Việt"),
    Language("th", "🇹🇭", "Thailändisch", "ไทย"),
    Language("id", "🇮🇩", "Indonesisch", "Bahasa Indonesia"),
    Language("ms", "🇲🇾", "Malaiisch", "Bahasa Melayu"),
    // Afrikanische Sprachen
    Language("sw", "🇰🇪", "Suaheli", "Kiswahili"),
)

@Composable
fun VoiceInputLayout(
    modifier: Modifier = Modifier,
) {
    Log.d(TAG, "VoiceInputLayout composable START")
    val context = LocalContext.current
    Log.d(TAG, "VoiceInputLayout: got context")
    val keyboardManager by context.keyboardManager()
    Log.d(TAG, "VoiceInputLayout: got keyboardManager")
    val scope = rememberCoroutineScope()

    var voiceState by remember { mutableStateOf(VoiceState.IDLE) }
    var statusText by remember { mutableStateOf(context.getString(R.string.voice__tap_to_speak)) }
    var mediaRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var audioFile by remember { mutableStateOf<File?>(null) }

    // Translation mode
    var voiceMode by remember { mutableStateOf(VoiceMode.NORMAL) }
    var translateTo by remember { mutableStateOf<String?>(null) }
    var showLanguageSelector by remember { mutableStateOf(false) }

    // Tonality mode
    var currentTonality by remember { mutableStateOf(Tonality.NATIVE) }
    var showTonalitySelector by remember { mutableStateOf(false) }


    val httpClient = remember {
        OkHttpClient.Builder()
            .connectTimeout(60, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.MINUTES)  // 10 min for long translations
            .writeTimeout(5, TimeUnit.MINUTES)   // 5 min for uploading large audio
            .build()
    }

    fun hasAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun vibrateLight() {
        try {
            val vibrator = context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as? Vibrator ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(50)
            }
        } catch (e: Exception) {
            // Ignore
        }
    }

    fun startRecording() {
        Log.d(TAG, "startRecording() called, current state: $voiceState")
        if (voiceState == VoiceState.RECORDING) {
            Log.d(TAG, "Already recording, returning")
            return
        }
        if (!hasAudioPermission()) {
            Log.e(TAG, "No audio permission!")
            Toast.makeText(context, context.getString(R.string.voice__mic_permission_required), Toast.LENGTH_SHORT).show()
            return
        }

        try {
            Log.d(TAG, "Creating temp file for recording...")
            val file = File.createTempFile("voice_", ".m4a", context.cacheDir)
            audioFile = file
            Log.d(TAG, "Temp file created: ${file.absolutePath}")

            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128000)
                setAudioSamplingRate(44100)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }

            mediaRecorder = recorder
            voiceState = VoiceState.RECORDING
            statusText = context.getString(R.string.voice__recording)
            vibrateLight()
            Log.d(TAG, "Recording started successfully!")

        } catch (e: Exception) {
            Log.e(TAG, "Failed to start recording", e)
            Toast.makeText(context, context.getString(R.string.voice__recording_failed), Toast.LENGTH_SHORT).show()
        }
    }

    fun stopRecordingAndProcess() {
        Log.d(TAG, "stopRecordingAndProcess() called, current state: $voiceState")
        if (voiceState != VoiceState.RECORDING) {
            Log.d(TAG, "Not recording, returning")
            return
        }

        try {
            Log.d(TAG, "Stopping MediaRecorder...")
            mediaRecorder?.apply {
                stop()
                release()
            }
            mediaRecorder = null
            voiceState = VoiceState.PROCESSING
            statusText = context.getString(R.string.voice__processing)
            vibrateLight()
            Log.d(TAG, "Recording stopped, processing...")

            val file = audioFile ?: return

            // Use simple blocking HTTP call (like working correction endpoint)
            scope.launch(Dispatchers.IO) {
                try {
                    Log.d(TAG, "Reading audio file...")
                    val audioBytes = file.readBytes()
                    Log.d(TAG, "Audio bytes read: ${audioBytes.size}")

                    val isTranslating = voiceMode == VoiceMode.TRANSLATE && translateTo != null
                    withContext(Dispatchers.Main) {
                        statusText = if (isTranslating) context.getString(R.string.voice__detecting_and_translating) else context.getString(R.string.voice__detecting_speech)
                    }

                    val base64Audio = Base64.encodeToString(audioBytes, Base64.NO_WRAP)
                    Log.d(TAG, "Base64 encoded, length: ${base64Audio.length}")

                    // Read native language settings (constants from SettingsActivity)
                    val prefs = context.getSharedPreferences("VoiceKeyboardPrefs", android.content.Context.MODE_PRIVATE)
                    val nativeLanguageEnabled = prefs.getBoolean("native_language_enabled", true)  // Default: enabled
                    val nativeLanguageCode = prefs.getString("native_language_code", "de") ?: "de"

                    val requestJson = JSONObject().apply {
                        put("audio", base64Audio)
                        put("audioFormat", "m4a")
                        put("language", "auto")
                        // SMARTKLICK: Full cleanup for grammar/spelling correction
                        // But NO style/prompt - that's only for "Umschreiben" button
                        put("cleanupLevel", "full")  // Automatic grammar/spelling correction
                        put("formatting", true)
                        put("paragraphs", false)
                        // NO style parameter - no Native-Flow or tone rewriting
                        // Umschreiben (rewrite) is done separately when user clicks the button
                        Log.d(TAG, "Voice transcription: correction only (no style/rewrite)")
                        // Add translation target if in translate mode
                        if (isTranslating) {
                            put("translateTo", translateTo)
                            Log.d(TAG, "Translation mode: translating to $translateTo")
                        }
                        // Add native language parameters (for translation display only)
                        if (nativeLanguageEnabled && nativeLanguageCode != "de") {
                            put("nativeLanguageEnabled", true)
                            put("nativeLanguage", nativeLanguageCode)
                            Log.d(TAG, "Native language enabled: $nativeLanguageCode")
                        }
                    }

                    Log.d(TAG, "Sending HTTP transcription request to $TRANSCRIBE_URL")

                    val request = Request.Builder()
                        .url(TRANSCRIBE_URL)
                        .post(requestJson.toString().toRequestBody("application/json".toMediaType()))
                        .header("Content-Type", "application/json")
                        .build()

                    Log.d(TAG, "Executing HTTP request...")
                    val response = httpClient.newCall(request).execute()
                    Log.d(TAG, "Response received: code=${response.code}")

                    val responseBody = response.body?.string()
                    Log.d(TAG, "Response body: ${responseBody?.take(500)}")

                    file.delete()

                    if (response.isSuccessful && responseBody != null) {
                        val json = JSONObject(responseBody)
                        val cleanedText = json.optString("cleanedText", "")
                        val rawText = json.optString("rawText", "")
                        val textToInsert = cleanedText.ifEmpty { rawText }

                        // Check for native translation
                        val nativeTranslation = json.optString("nativeTranslation", "")

                        Log.d(TAG, "Transcription result: $textToInsert")
                        if (nativeTranslation.isNotEmpty()) {
                            Log.d(TAG, "Native translation: $nativeTranslation")
                        }

                        withContext(Dispatchers.Main) {
                            if (textToInsert.isNotEmpty()) {
                                FlorisImeService.currentInputConnection()?.commitText(textToInsert, 1)
                                Toast.makeText(context, context.getString(R.string.voice__text_inserted), Toast.LENGTH_SHORT).show()
                                vibrateLight()

                                // Show NativeBar if native translation is available
                                if (nativeTranslation.isNotEmpty()) {
                                    NativeBarState.show(nativeTranslation, nativeLanguageCode)
                                }
                            } else {
                                Toast.makeText(context, context.getString(R.string.voice__no_speech_detected), Toast.LENGTH_SHORT).show()
                            }
                            voiceState = VoiceState.IDLE
                            statusText = context.getString(R.string.voice__tap_to_speak)
                            // WICHTIG: Bleibt auf Sprachtastatur - nicht zu TEXT wechseln
                            // Benutzer kann manuell zur Tastatur wechseln mit dem Tastatur-Button
                        }
                    } else {
                        Log.e(TAG, "Request failed: ${response.code}, body: $responseBody")
                        withContext(Dispatchers.Main) {
                            Toast.makeText(context, context.getString(R.string.voice__server_error), Toast.LENGTH_SHORT).show()
                            voiceState = VoiceState.IDLE
                            statusText = context.getString(R.string.voice__tap_to_speak)
                            // Bleibt auf Sprachtastatur auch bei Fehler
                        }
                    }

                } catch (e: Exception) {
                    Log.e(TAG, "Transcription failed", e)
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, context.getString(R.string.voice__error), Toast.LENGTH_SHORT).show()
                        voiceState = VoiceState.IDLE
                        statusText = context.getString(R.string.voice__tap_to_speak)
                        // Bleibt auf Sprachtastatur auch bei Exception
                    }
                    file.delete()
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "Failed to stop recording", e)
            voiceState = VoiceState.IDLE
            statusText = context.getString(R.string.voice__tap_to_speak)
        }
    }

    fun cancelRecording() {
        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
        } catch (e: Exception) {
            // Ignore
        }
        mediaRecorder = null
        audioFile?.delete()
        audioFile = null
        voiceState = VoiceState.IDLE
        statusText = context.getString(R.string.voice__tap_to_speak)
        vibrateLight()
    }

    // Log when composable is displayed
    LaunchedEffect(Unit) {
        Log.d(TAG, "VoiceInputLayout displayed! voiceState=$voiceState")
    }

    // Cleanup on dispose
    DisposableEffect(Unit) {
        onDispose {
            Log.d(TAG, "VoiceInputLayout disposing...")
            try {
                mediaRecorder?.apply {
                    stop()
                    release()
                }
            } catch (e: Exception) {
                // Ignore
            }
            audioFile?.delete()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .background(KeyboardBackground),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // SMARTKLICK: Smartbar at top (same as text keyboard)
        PredictionBar()

        // Show RewritePanel, AnswerPanel or Voice Recording UI
        if (RewriteState.isActive) {
            // Rewrite Panel replaces voice recording
            RewritePanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        } else if (AnswerState.isActive) {
            // Answer Panel replaces voice recording
            AnswerPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        } else {
            // Voice Recording UI
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Mode indicators
                Row(
                    modifier = Modifier.padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Tonality indicator (always show)
                    Text(
                        text = "${currentTonality.emoji} ${stringResource(currentTonality.nameResId)}",
                        color = currentTonality.color,
                        fontSize = 12.sp,
                    )
                    // Translation indicator
                    if (voiceMode == VoiceMode.TRANSLATE && translateTo != null) {
                        Text(
                            text = "→ ${LANGUAGES.find { it.code == translateTo }?.flag ?: ""} ${translateTo?.uppercase()}",
                            color = SmartklickGreen,
                            fontSize = 12.sp,
                        )
                    }
                }

                // Status Text
                Text(
                    text = statusText,
                    color = SubTextColor,
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

        // Language Selector (when visible)
        if (showLanguageSelector) {
            androidx.compose.foundation.lazy.LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // "Off" option to disable translation
                item {
                    LanguageChip(
                        text = "Aus",
                        isSelected = voiceMode == VoiceMode.NORMAL,
                        onClick = {
                            voiceMode = VoiceMode.NORMAL
                            translateTo = null
                            showLanguageSelector = false
                            vibrateLight()
                        }
                    )
                }
                // Language options
                items(LANGUAGES.size) { index ->
                    val lang = LANGUAGES[index]
                    LanguageChip(
                        text = "${lang.flag} ${lang.code.uppercase()}",
                        isSelected = translateTo == lang.code,
                        onClick = {
                            voiceMode = VoiceMode.TRANSLATE
                            translateTo = lang.code
                            showLanguageSelector = false
                            vibrateLight()
                            Toast.makeText(context, "${context.getString(R.string.voice__translating_to)} ${lang.name}", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }

        // Tonality Selector (when visible)
        if (showTonalitySelector) {
            androidx.compose.foundation.lazy.LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(Tonality.entries.size) { index ->
                    val tonality = Tonality.entries[index]
                    TonalityChip(
                        text = "${tonality.emoji} ${stringResource(tonality.nameResId)}",
                        color = tonality.color,
                        isSelected = currentTonality == tonality,
                        onClick = {
                            currentTonality = tonality
                            showTonalitySelector = false
                            vibrateLight()
                            Toast.makeText(context, "${context.getString(R.string.voice__tonality)}: ${tonality.emoji} ${context.getString(tonality.nameResId)}", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }

        // Main Content Area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp),
            contentAlignment = Alignment.Center,
        ) {
            when (voiceState) {
                VoiceState.IDLE -> {
                    // Big Record Button
                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .clip(CircleShape)
                            .background(SmartklickGreen)
                            .clickable {
                                Log.d(TAG, "Record button clicked!")
                                startRecording()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        SnyggIcon(
                            imageVector = Icons.Default.KeyboardVoice,
                            modifier = Modifier.size(48.dp),
                        )
                    }
                }
                VoiceState.RECORDING -> {
                    // Stop and Cancel Buttons
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Stop Button (green - confirm)
                        Box(
                            modifier = Modifier
                                .size(100.dp)
                                .clip(CircleShape)
                                .background(SmartklickGreen)
                                .clickable {
                                    Log.d(TAG, "Stop button clicked!")
                                    stopRecordingAndProcess()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            SnyggIcon(
                                imageVector = Icons.Default.Stop,
                                modifier = Modifier.size(40.dp),
                            )
                        }
                        // Cancel Button (red - discard)
                        Box(
                            modifier = Modifier
                                .size(100.dp)
                                .clip(CircleShape)
                                .background(SmartklickRed)
                                .clickable {
                                    Log.d(TAG, "Cancel button clicked!")
                                    cancelRecording()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            SnyggIcon(
                                imageVector = Icons.Default.Close,
                                modifier = Modifier.size(40.dp),
                            )
                        }
                    }
                }
                VoiceState.PROCESSING -> {
                    // Processing Progress
                    CircularProgressIndicator(
                        modifier = Modifier.size(100.dp),
                        color = SmartklickOrange,
                        strokeWidth = 8.dp,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 4 Action Icons: Keyboard, Translate, Tonality, Settings
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ActionIcon(
                icon = Icons.Default.Keyboard,
                label = "Tastatur",
                onClick = {
                    Log.d(TAG, "Keyboard button clicked!")
                    vibrateLight()
                    if (voiceState == VoiceState.RECORDING) {
                        cancelRecording()
                    }
                    keyboardManager.activeState.imeUiMode = ImeUiMode.TEXT
                }
            )
            ActionIcon(
                icon = Icons.Default.Translate,
                label = if (voiceMode == VoiceMode.TRANSLATE) "🌍 ${translateTo ?: "?"}" else stringResource(R.string.voice__translate),
                isActive = voiceMode == VoiceMode.TRANSLATE,
                onClick = {
                    Log.d(TAG, "Translate button clicked!")
                    vibrateLight()
                    showLanguageSelector = !showLanguageSelector
                    showTonalitySelector = false  // Close tonality selector
                }
            )
            ActionIcon(
                icon = Icons.Default.Tune,
                label = "${currentTonality.emoji} ${stringResource(currentTonality.nameResId)}".take(10),
                isActive = showTonalitySelector,
                activeColor = currentTonality.color,
                onClick = {
                    Log.d(TAG, "Tonality button clicked!")
                    vibrateLight()
                    showTonalitySelector = !showTonalitySelector
                    showLanguageSelector = false  // Close language selector
                }
            )
            ActionIcon(
                icon = Icons.Default.Settings,
                label = "Einstellungen",
                onClick = {
                    Log.d(TAG, "Settings button clicked!")
                    vibrateLight()
                    // Use FlorisImeService.launchSettings() which properly hides keyboard and opens Smartklick settings
                    FlorisImeService.launchSettings()
                }
            )
        }
            } // End of voice recording inner Column
        } // End of else block (RewriteState.isActive)
    } // End of outer Column
}

@Composable
private fun LanguageChip(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSelected) SmartklickGreen else ButtonBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (isSelected) Color.White else TextColor,
            fontSize = 14.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@Composable
private fun TonalityChip(
    text: String,
    color: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSelected) color else ButtonBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (isSelected) Color.White else TextColor,
            fontSize = 14.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@Composable
private fun ActionIcon(
    icon: ImageVector,
    label: String,
    isActive: Boolean = false,
    activeColor: Color = SmartklickGreen,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(if (isActive) activeColor else ButtonBackground),
            contentAlignment = Alignment.Center,
        ) {
            SnyggIcon(
                imageVector = icon,
                modifier = Modifier.size(24.dp),
            )
        }
        Text(
            text = label,
            color = if (isActive) activeColor else SubTextColor,
            fontSize = 10.sp,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}
