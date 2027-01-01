package com.midey.app.ui

import android.content.Intent
import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.midey.app.MainActivity
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AvisoTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val dismissed = CountDownLatch(1)
    private lateinit var activity: MainActivity

    @Before
    fun showAviso() {
        val intent = Intent(instrumentation.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        activity = instrumentation.startActivitySync(intent) as MainActivity
        val data = object : SnackbarData {
            override val visuals = object : SnackbarVisuals {
                override val message = "Jueves 31: no trabajado"
                override val actionLabel = "Deshacer"
                override val withDismissAction = false
                override val duration = SnackbarDuration.Short
            }
            override fun dismiss() = dismissed.countDown()
            override fun performAction() = Unit
        }
        instrumentation.runOnMainSync {
            activity.setContent { Box(Modifier.fillMaxSize(), Alignment.Center) { Aviso(data) } }
        }
        SystemClock.sleep(1_000)
    }

    @After
    fun close() = instrumentation.runOnMainSync { activity.finish() }

    /** El último movimiento y el soltar llegan juntos, como en un teléfono: la salida no debe cortarse. */
    @Test
    fun deslizarLoCierra() {
        drag(0.4f)
        assertTrue(dismissed.await(1, TimeUnit.SECONDS))
    }

    @Test
    fun moverloPocoNoLoCierra() {
        drag(0.08f, stepMillis = 60)
        assertFalse(dismissed.await(1, TimeUnit.SECONDS))
    }

    /** Arrastra desde el centro una parte [fraction] del ancho de la pantalla. */
    private fun drag(fraction: Float, stepMillis: Long = 16) {
        val content = activity.findViewById<ViewGroup>(android.R.id.content)
        val down = SystemClock.uptimeMillis()
        fun send(action: Int, progress: Float) {
            val x = content.width * (0.4f + fraction * progress)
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
}
