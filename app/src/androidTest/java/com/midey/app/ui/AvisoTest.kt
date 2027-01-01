package com.midey.app.ui

import android.content.Intent
import android.os.SystemClock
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

    /** Soltar justo tras el último movimiento no debe cortar la salida. */
    @Test
    fun deslizarLoCierra() {
        activity.drag(0.4f)
        assertTrue(dismissed.await(1, TimeUnit.SECONDS))
    }

    @Test
    fun moverloPocoNoLoCierra() {
        activity.drag(0.08f, stepMillis = 60)
        assertFalse(dismissed.await(1, TimeUnit.SECONDS))
    }
}
