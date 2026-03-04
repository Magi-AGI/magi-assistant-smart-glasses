package com.magi.testapp.input

import android.content.Context
import android.view.GestureDetector
import android.view.MotionEvent
import com.magi.core.telemetry.TouchPoint

class GestureClassifier(context: Context) {

    private var currentTouchPoints = mutableListOf<TouchPoint>()
    private var lastClassified: ClassifiedGesture? = null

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
            emit("tap", 0.95f)
            return true
        }

        override fun onDoubleTap(e: MotionEvent): Boolean {
            emit("double_tap", 0.90f)
            return true
        }

        override fun onLongPress(e: MotionEvent) {
            emit("long_press", 0.90f)
        }

        override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
            if (e1 == null) return false
            val dx = e2.x - e1.x
            val dy = e2.y - e1.y
            val type = if (Math.abs(dx) > Math.abs(dy)) {
                if (dx > 0) "swipe_right" else "swipe_left"
            } else {
                if (dy > 0) "swipe_down" else "swipe_up"
            }
            emit(type, 0.85f)
            return true
        }

        override fun onDown(e: MotionEvent): Boolean = true
    })

    fun onTouchEvent(event: MotionEvent): Boolean {
        // Collect raw touch points
        currentTouchPoints.add(
            TouchPoint(
                action = MotionEvent.actionToString(event.action),
                x = event.x,
                y = event.y,
                pressure = event.pressure,
                tsMs = event.eventTime
            )
        )
        val result = detector.onTouchEvent(event)
        // Reset on UP
        if (event.action == MotionEvent.ACTION_UP || event.action == MotionEvent.ACTION_CANCEL) {
            if (lastClassified == null) {
                // No gesture detected by detector — emit unknown
                emit("unknown", 0f)
            }
            currentTouchPoints = mutableListOf()
            lastClassified = null
        }
        return result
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
