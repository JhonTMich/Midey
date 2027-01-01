package com.midey.app.ui

import android.app.Activity
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.test.platform.app.InstrumentationRegistry

/**
 * Arrastra por el centro de la pantalla una parte [fraction] de su ancho, desde la parte [from].
 *
 * El último movimiento y el soltar llegan juntos, como en un teléfono.
 */
fun Activity.drag(fraction: Float, from: Float = 0.4f, stepMillis: Long = 16) {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val content = findViewById<ViewGroup>(android.R.id.content)
    val down = SystemClock.uptimeMillis()
    fun send(action: Int, progress: Float) {
        val x = content.width * (from + fraction * progress)
        val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, content.height / 2f, 0)
        content.dispatchTouchEvent(event)
        event.recycle()
    }
    instrumentation.runOnMainSync { send(MotionEvent.ACTION_DOWN, 0f) }
    for (step in 1..9) {
        SystemClock.sleep(stepMillis)
        instrumentation.runOnMainSync { send(MotionEvent.ACTION_MOVE, step / 10f) }
    }
    SystemClock.sleep(stepMillis)
    instrumentation.runOnMainSync {
        send(MotionEvent.ACTION_MOVE, 1f)
        send(MotionEvent.ACTION_UP, 1f)
    }
}
