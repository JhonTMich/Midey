package com.midey.app.ui

import android.content.Intent
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.midey.app.MainActivity
import com.midey.app.ui.registro.MonthSwipe
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MonthSwipeTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val swipes = mutableListOf<Int>()
    private var left = Float.NaN
    private lateinit var activity: MainActivity

    @Before
    fun showCalendar() {
        val intent = Intent(instrumentation.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        activity = instrumentation.startActivitySync(intent) as MainActivity
        instrumentation.runOnMainSync {
            activity.setContent {
                MonthSwipe({ swipes += it }) {
                    Box(Modifier.fillMaxSize().onGloballyPositioned { left = it.positionInRoot().x })
                }
            }
        }
        SystemClock.sleep(1_000)
    }

    @After
    fun close() = instrumentation.runOnMainSync { activity.finish() }

    @Test
    fun cambiaDeMesYVuelveASuSitio() {
        listOf(0.4f to -1, -0.3f to 1).forEach { (fraction, step) ->
            swipes.clear()
            activity.drag(fraction)
            SystemClock.sleep(1_000)
            assertEquals(listOf(step), swipes)
            assertEquals(0f, left, 0.5f)
        }
    }

    @Test
    fun moverloPocoNoCambiaDeMes() {
        activity.drag(0.08f, stepMillis = 60)
        SystemClock.sleep(1_000)
        assertEquals(emptyList<Int>(), swipes)
        assertEquals(0f, left, 0.5f)
    }
}
