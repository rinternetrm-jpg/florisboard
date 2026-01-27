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
