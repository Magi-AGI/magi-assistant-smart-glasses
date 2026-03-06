package com.magi.testapp.input

import android.content.Context
import android.view.GestureDetector
import android.view.MotionEvent
import com.magi.core.telemetry.TouchPoint

class GestureClassifier(context: Context) {

    private var currentTouchPoints = mutableListOf<TouchPoint>()
    private var lastClassified: ClassifiedGesture? = null

    // Hover-based swipe tracking (touchpads send HOVER for light touch)
    private var hoverStartX = 0f
    private var hoverStartY = 0f
    private var hoverStartTime = 0L
    private var hoverEndX = 0f
    private var hoverEndY = 0f
    private var hoverEndTime = 0L
    private var hoverActive = false

    // Touch-based tracking (touchpads send DOWN/MOVE/UP for firm press)
    private var touchStartX = 0f
    private var touchStartY = 0f
    private var touchStartTime = 0L
    private var touchEndX = 0f
    private var touchEndY = 0f
    private var touchEndTime = 0L
    private var touchMoveCount = 0
    private var touchActive = false

    // Suppress phantom tap after hover/touch swipe
    private var suppressUntilUp = false

    data class ClassifiedGesture(
        val type: String,
        val touchPoints: List<TouchPoint>,
        val confidence: Float
    )

    private var onGesture: ((ClassifiedGesture) -> Unit)? = null

    fun setOnGestureListener(listener: (ClassifiedGesture) -> Unit) {
        onGesture = listener
    }

    private val detector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
            if (suppressUntilUp) return true
            emit("tap", 0.95f)
            return true
        }

        override fun onDoubleTap(e: MotionEvent): Boolean {
            if (suppressUntilUp) return true
            emit("double_tap", 0.90f)
            return true
        }

        override fun onLongPress(e: MotionEvent) {
            if (suppressUntilUp) return
            emit("hold", 0.90f)
        }

        override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
            if (e1 == null) return false
            emit(classifyDirection(e2.x - e1.x, e2.y - e1.y), 0.85f)
            return true
        }

        override fun onDown(e: MotionEvent): Boolean = true
    })

    private fun classifyDirection(dx: Float, dy: Float): String {
        return if (Math.abs(dx) > Math.abs(dy)) {
            if (dx > 0) "swipe_right" else "swipe_left"
        } else {
            if (dy > 0) "swipe_down" else "swipe_up"
        }
    }

    // Gap threshold: if >150ms between hover events, treat as new swipe
    private val HOVER_GAP_MS = 150L

    fun onTouchEvent(event: MotionEvent): Boolean {
        val touchPoint = TouchPoint(
            action = MotionEvent.actionToString(event.action),
            x = event.x,
            y = event.y,
            pressure = event.pressure,
            tsMs = event.eventTime
        )

        when (event.action) {
            // --- Hover tracking (light finger on touchpad) ---
            // VITURE touchpad sends alternating HOVER_ENTER/HOVER_MOVE during
            // a single swipe, with NO HOVER_EXIT between consecutive swipes.
            // We treat ENTER and MOVE identically and use time gaps to detect
            // swipe boundaries.
            MotionEvent.ACTION_HOVER_ENTER,
            MotionEvent.ACTION_HOVER_MOVE -> {
                val now = event.eventTime
                if (hoverActive && (now - hoverEndTime) > HOVER_GAP_MS) {
                    // Time gap → previous swipe ended, classify it
                    if (classifyHoverGesture()) suppressUntilUp = true
                    currentTouchPoints = mutableListOf()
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

            // --- Touch tracking (firm press on touchpad) ---
            MotionEvent.ACTION_DOWN -> {
                // Finalize any active hover first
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
            }
            MotionEvent.ACTION_MOVE -> {
                if (touchActive) {
                    touchEndX = event.x
                    touchEndY = event.y
                    touchEndTime = event.eventTime
                    touchMoveCount++
                }
            }
            MotionEvent.ACTION_UP -> {
                if (touchActive) {
                    classifyTouchGesture()
                    touchActive = false
                }
            }
        }

        // Add touch point AFTER classification (so gap-detected gestures
        // don't include the next swipe's first event in their raw_events)
        currentTouchPoints.add(touchPoint)

        val result = detector.onTouchEvent(event)

        // Reset on UP
        if (event.action == MotionEvent.ACTION_UP || event.action == MotionEvent.ACTION_CANCEL) {
            currentTouchPoints = mutableListOf()
            lastClassified = null
            suppressUntilUp = false
        }
        return result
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

    /** Classify hover trail. Returns true if a gesture was emitted. */
    private fun classifyHoverGesture(): Boolean {
        val dx = hoverEndX - hoverStartX
        val dy = hoverEndY - hoverStartY
        val dist = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
        val durationMs = hoverEndTime - hoverStartTime

        if (dist < 50f) return false

        val direction = classifyDirection(dx, dy)
        val velocity = dist / durationMs.coerceAtLeast(1)
        val confidence = (velocity * 5f).coerceIn(0.5f, 0.95f)
        emit(direction, confidence)
        return true
    }

    /** Classify touch DOWN→MOVE→UP sequence. */
    private fun classifyTouchGesture() {
        // Already classified by GestureDetector (fling, longpress, tap)?
        if (lastClassified != null || suppressUntilUp) return

        val dx = touchEndX - touchStartX
        val dy = touchEndY - touchStartY
        val dist = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
        val durationMs = touchEndTime - touchStartTime

        when {
            // Drag/swipe: significant displacement with movement
            dist >= 50f && touchMoveCount >= 2 -> {
                val direction = classifyDirection(dx, dy)
                emit(direction, 0.80f)
                suppressUntilUp = true
            }
            // Hold: long duration, little movement
            durationMs >= 400 && dist < 50f -> {
                emit("hold", 0.85f)
                suppressUntilUp = true
            }
            // Short touch without much movement — let GestureDetector handle as tap
        }
    }

    private fun emit(type: String, confidence: Float) {
        val gesture = ClassifiedGesture(
            type = type,
            touchPoints = currentTouchPoints.toList(),
            confidence = confidence
        )
        lastClassified = gesture
        onGesture?.invoke(gesture)
    }
}
