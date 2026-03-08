package com.magi.glasses.input

import android.os.Handler
import android.os.Looper
import android.view.MotionEvent

/**
 * Gesture classifier for the HUD, ported from the test-app GestureClassifier.
 * Uses VITURE hover-based swipe detection (150ms time-gap segmentation).
 *
 * Mappings:
 * - Swipe right → next page
 * - Swipe left  → previous page
 * - Swipe down  → next session
 * - Swipe up    → previous session
 * - Tap         → snap to latest / confirm
 * - Hold (400ms)     → SIGINT
 * - Long hold (5.4s) → SIGKILL
 */
class HudGestureClassifier {

    enum class HudAction {
        NEXT_PAGE,
        PREV_PAGE,
        NEXT_SESSION,
        PREV_SESSION,
        TAP,
        HOLD,
        LONG_HOLD,
    }

    private var onAction: ((HudAction) -> Unit)? = null

    fun setOnActionListener(listener: (HudAction) -> Unit) {
        onAction = listener
    }

    // Hover-based swipe tracking
    private var hoverStartX = 0f
    private var hoverStartY = 0f
    private var hoverStartTime = 0L
    private var hoverEndX = 0f
    private var hoverEndY = 0f
    private var hoverEndTime = 0L
    private var hoverActive = false

    // Touch-based tracking
    private var touchStartX = 0f
    private var touchStartY = 0f
    private var touchStartTime = 0L
    private var touchEndX = 0f
    private var touchEndY = 0f
    private var touchEndTime = 0L
    private var touchMoveCount = 0
    private var touchActive = false

    // Suppress phantom tap after swipe
    private var suppressUntilUp = false

    // Timed hold callbacks
    private val handler = Handler(Looper.getMainLooper())
    private var holdFired = false
    private var longHoldFired = false
    private val holdRunnable = Runnable {
        if (touchActive && !suppressUntilUp) {
            holdFired = true
            onAction?.invoke(HudAction.HOLD)
        }
    }
    private val longHoldRunnable = Runnable {
        if (touchActive && holdFired && !suppressUntilUp) {
            longHoldFired = true
            onAction?.invoke(HudAction.LONG_HOLD)
            suppressUntilUp = true
        }
    }

    companion object {
        private const val HOVER_GAP_MS = 150L
        private const val MIN_SWIPE_DIST = 50f
        private const val HOLD_DURATION_MS = 400L
        private const val LONG_HOLD_DURATION_MS = 5400L // 400ms + 5000ms more
        private const val MIN_MOVE_COUNT = 2
    }

    fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_HOVER_ENTER,
            MotionEvent.ACTION_HOVER_MOVE -> {
                val now = event.eventTime
                if (hoverActive && (now - hoverEndTime) > HOVER_GAP_MS) {
                    if (classifyHoverGesture()) suppressUntilUp = true
                    startHoverTracking(event)
                } else if (!hoverActive) {
                    startHoverTracking(event)
                } else {
                    hoverEndX = event.x
                    hoverEndY = event.y
                    hoverEndTime = event.eventTime
                }
            }
            MotionEvent.ACTION_HOVER_EXIT -> {
                if (hoverActive) {
                    if (classifyHoverGesture()) suppressUntilUp = true
                    hoverActive = false
                }
            }
            MotionEvent.ACTION_DOWN -> {
                if (hoverActive) {
                    if (classifyHoverGesture()) suppressUntilUp = true
                    hoverActive = false
                }
                touchStartX = event.x
                touchStartY = event.y
                touchStartTime = event.eventTime
                touchEndX = event.x
                touchEndY = event.y
                touchEndTime = event.eventTime
                touchMoveCount = 0
                touchActive = true
                holdFired = false
                longHoldFired = false

                // Schedule timed hold callbacks
                handler.postDelayed(holdRunnable, HOLD_DURATION_MS)
                handler.postDelayed(longHoldRunnable, LONG_HOLD_DURATION_MS)
            }
            MotionEvent.ACTION_MOVE -> {
                if (touchActive) {
                    touchEndX = event.x
                    touchEndY = event.y
                    touchEndTime = event.eventTime
                    touchMoveCount++

                    // Cancel hold timers if finger moves (swipe)
                    val dx = touchEndX - touchStartX
                    val dy = touchEndY - touchStartY
                    val dist = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                    if (dist >= MIN_SWIPE_DIST) {
                        cancelHoldTimers()
                    }
                }
            }
            MotionEvent.ACTION_UP -> {
                cancelHoldTimers()
                if (touchActive && !holdFired && !longHoldFired) {
                    classifyTouchGesture()
                }
                touchActive = false
                suppressUntilUp = false
            }
            MotionEvent.ACTION_CANCEL -> {
                cancelHoldTimers()
                touchActive = false
                suppressUntilUp = false
            }
        }
        return true
    }

    private fun cancelHoldTimers() {
        handler.removeCallbacks(holdRunnable)
        handler.removeCallbacks(longHoldRunnable)
    }

    private fun startHoverTracking(event: MotionEvent) {
        hoverStartX = event.x
        hoverStartY = event.y
        hoverStartTime = event.eventTime
        hoverEndX = event.x
        hoverEndY = event.y
        hoverEndTime = event.eventTime
        hoverActive = true
    }

    private fun classifyHoverGesture(): Boolean {
        val dx = hoverEndX - hoverStartX
        val dy = hoverEndY - hoverStartY
        val dist = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
        if (dist < MIN_SWIPE_DIST) return false

        emitDirection(dx, dy)
        return true
    }

    private fun classifyTouchGesture() {
        if (suppressUntilUp) return

        val dx = touchEndX - touchStartX
        val dy = touchEndY - touchStartY
        val dist = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()

        when {
            dist >= MIN_SWIPE_DIST && touchMoveCount >= MIN_MOVE_COUNT -> {
                emitDirection(dx, dy)
                suppressUntilUp = true
            }
            dist < MIN_SWIPE_DIST -> {
                // Short tap — hold timers handle hold/long-hold
                onAction?.invoke(HudAction.TAP)
            }
        }
    }

    private fun emitDirection(dx: Float, dy: Float) {
        val action = if (Math.abs(dx) > Math.abs(dy)) {
            if (dx > 0) HudAction.NEXT_PAGE else HudAction.PREV_PAGE
        } else {
            if (dy > 0) HudAction.NEXT_SESSION else HudAction.PREV_SESSION
        }
        onAction?.invoke(action)
    }
}
