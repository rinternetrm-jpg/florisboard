/*
 * Smartklick Voice Integration Callback
 * This interface allows the host app (Smartklick) to receive voice button events
 * from the FlorisBoard keyboard.
 */

package dev.patrickgold.florisboard.ime.smartbar

/**
 * Callback interface for Smartklick Voice integration.
 * The host app should implement this interface and register it via [SmartklickVoiceCallback.register].
 */
interface SmartklickVoiceCallback {
    /**
     * Called when the K (Smartklick Voice) button is pressed down.
     */
    fun onVoiceButtonDown()

    /**
     * Called when the K (Smartklick Voice) button is released.
     * This should trigger the voice recording.
     */
    fun onVoiceButtonUp()

    /**
     * Called when the K (Smartklick Voice) button press is cancelled.
     */
    fun onVoiceButtonCancel()

    /**
     * Called when the K (Smartklick Voice) button is long-pressed.
     * This could trigger a different action (e.g., Smartklick Direct Mode).
     */
    fun onVoiceButtonLongPress()

    /**
     * Called when the K (Correct) button is pressed.
     * This should trigger text correction via the Smartklick API.
     * @param onComplete Callback to be invoked when correction is complete (success or failure)
     */
    fun onCorrectButtonUp(onComplete: () -> Unit = {})

    /**
     * Called when the Umschreiben (Rewrite) button is pressed.
     * This should rewrite the given text using GPT.
     * @param text The text to rewrite
     * @param length The length: "short", "long"
     * @param onResult Callback with the rewritten text (null on error)
     */
    fun onRewriteText(text: String, length: String, onResult: (String?) -> Unit)

    /**
     * Set the tonality for rewriting text.
     * @param tonality The tonality: "native", "private", "casual", "formal", "professional", "funny"
     */
    fun setRewriteTonality(tonality: String)

    /**
     * Translate text to a target language.
     * @param text The text to translate
     * @param targetLanguage The target language code (e.g., "en", "ar", "tr")
     * @param onResult Callback with the translated text (null on error)
     */
    fun translateText(text: String, targetLanguage: String, onResult: (String?) -> Unit)

    /**
     * Generate an answer to a message.
     * @param message The message to answer
     * @param length The length: "short", "long"
     * @param tonality The tonality: "native", "private", "casual", "formal", "professional", "funny"
     * @param isEmail Whether the message is an email (affects formatting)
     * @param onResult Callback with the generated answer (null on error)
     */
    fun generateAnswer(message: String, length: String, tonality: String, isEmail: Boolean = false, onResult: (String?) -> Unit)

    /**
     * Get the last detected message from AccessibilityService.
     * @return DetectedMessageInfo with text, sender, and source app, or null if not available
     */
    fun getLastDetectedMessage(): DetectedMessageInfo?

    /**
     * Check if AccessibilityService is enabled.
     * @return true if the service is running
     */
    fun isAccessibilityServiceEnabled(): Boolean

    /**
     * Data class for detected message info
     */
    data class DetectedMessageInfo(
        val text: String,
        val senderName: String?,
        val appPackage: String,
        val timestamp: Long,
        val isEmail: Boolean = false,
        val appDisplayName: String = "Nachricht"
    )

    companion object {
        // Use MutableStateFlow for Compose observability
        private val _isProcessing = kotlinx.coroutines.flow.MutableStateFlow(false)
        val isProcessingFlow: kotlinx.coroutines.flow.StateFlow<Boolean> = _isProcessing

        val isProcessing: Boolean get() = _isProcessing.value

        fun setProcessing(processing: Boolean) {
            android.util.Log.d("SmartklickDebug", "setProcessing: $processing")
            _isProcessing.value = processing
        }

        @Volatile
        private var callback: SmartklickVoiceCallback? = null

        /**
         * Register the Smartklick Voice callback.
         * Should be called by the host app's InputMethodService.
         */
        fun register(callback: SmartklickVoiceCallback) {
            this.callback = callback
        }

        /**
         * Unregister the callback.
         * Should be called when the InputMethodService is destroyed.
         */
        fun unregister() {
            callback = null
        }

        /**
         * Get the registered callback, if any.
         */
        fun get(): SmartklickVoiceCallback? = callback
    }
}
