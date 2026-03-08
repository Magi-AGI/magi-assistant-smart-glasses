package com.magi.glasses.input

import android.view.KeyEvent

/**
 * Configurable push-to-talk key handler.
 * Consumes the configured key event to prevent volume changes.
 */
class PttKeyHandler(
    private var keyCode: Int = KeyEvent.KEYCODE_VOLUME_DOWN,
) {
    private var onPttPressed: (() -> Unit)? = null
    private var onPttReleased: (() -> Unit)? = null
    private var isPressed = false

    fun setKeyCode(code: Int) {
        keyCode = code
    }

    fun getKeyCode(): Int = keyCode

    fun setOnPttListener(onPressed: () -> Unit, onReleased: () -> Unit) {
        onPttPressed = onPressed
        onPttReleased = onReleased
    }

    /**
     * Handle a key event. Returns true if consumed (PTT key).
     */
    fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != keyCode) return false

        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (!isPressed) {
                    isPressed = true
                    onPttPressed?.invoke()
                }
                return true // Consume to prevent volume change
            }
            KeyEvent.ACTION_UP -> {
                if (isPressed) {
                    isPressed = false
                    onPttReleased?.invoke()
                }
                return true
            }
        }
        return false
    }
}
