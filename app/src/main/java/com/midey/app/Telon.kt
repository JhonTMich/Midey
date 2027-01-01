package com.midey.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Build
import android.view.View
import android.view.ViewAnimationUtils
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import androidx.core.animation.doOnEnd
import androidx.core.splashscreen.SplashScreenViewProvider
import kotlin.math.hypot

/**
 * Salida de la pantalla de arranque: el icono se recoge hasta desaparecer y la app se abre en círculo desde él.
 *
 * Desde Android 12 el sistema dibuja el icono animado en una superficie propia, que se queda encima aunque la
 * pantalla de arranque se desvanezca. Por eso se releva por esta vista, idéntica, antes de animar.
 */
class Telon private constructor(context: Context, private val icon: Rect) : View(context) {
    private val logo = context.getDrawable(R.drawable.ic_logo)!!.apply { bounds = icon }
    private val color = context.getColor(R.color.window_background)
    private var iconScale = 1f

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(color)
        canvas.scale(iconScale, iconScale, icon.exactCenterX(), icon.exactCenterY())
        logo.draw(canvas)
    }

    private fun open() {
        ValueAnimator.ofFloat(1f, 0f).apply {
            duration = ICON_MILLIS
            interpolator = Gather
            addUpdateListener {
                iconScale = it.animatedValue as Float
                invalidate()
            }
            doOnEnd { reveal() }
            start()
        }
    }

    private fun reveal() {
        val window = parent as? ViewGroup ?: return
        window.removeView(this)
        // El fondo de la ventana es del mismo color que esta vista: solo se ve crecer la app.
        val app = window.findViewById<View>(android.R.id.content)
        val x = icon.centerX()
        val y = icon.centerY()
        val farthest = hypot(maxOf(x, app.width - x).toFloat(), maxOf(y, app.height - y).toFloat())
        ViewAnimationUtils.createCircularReveal(app, x, y, 0f, farthest).apply {
            duration = REVEAL_MILLIS
            interpolator = Open
            doOnEnd { app.setLayerType(LAYER_TYPE_NONE, null) }
            start()
        }
    }

    companion object {
        private const val HANDOVER_MILLIS = 50L
        private const val ICON_MILLIS = 300L
        private const val REVEAL_MILLIS = 480L

        /** Crece un poco para tomar impulso y luego se recoge deprisa. */
        private val Gather = PathInterpolator(0.5f, -0.5f, 0.8f, 0.6f)
        private val Open = PathInterpolator(0.3f, 0f, 0.1f, 1f)

        /** Releva a la pantalla de arranque [splash] y descubre la app. */
        fun open(splash: SplashScreenViewProvider, window: ViewGroup) {
            // El sistema puede arrancar sin icono, por ejemplo al abrir desde una notificación.
            val iconView = runCatching { splash.iconView }.getOrNull()
            if (iconView == null || iconView.width == 0 || !ValueAnimator.areAnimatorsEnabled()) {
                splash.remove()
                return
            }
            val (x, y) = IntArray(2).also(iconView::getLocationInWindow)
            val icon = Rect(x, y, x + iconView.width, y + iconView.height)
            // Desde Android 12 el sistema dibuja el icono 1,5 veces más grande que su vista.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) icon.inset(-icon.width() / 4, -icon.height() / 4)
            // La app se dibuja ya en una imagen propia: el tirón de su primer cuadro pasa con el icono quieto.
            window.findViewById<View>(android.R.id.content).setLayerType(LAYER_TYPE_HARDWARE, null)
            val telon = Telon(window.context, icon)
            window.addView(telon, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            // Son idénticas: la del sistema se retira cuando esta ya está en pantalla, y así no hay parpadeo.
            val handOver = Runnable {
                splash.remove()
                telon.open()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                telon.viewTreeObserver.registerFrameCommitCallback { telon.postDelayed(handOver, HANDOVER_MILLIS) }
            } else {
                telon.postDelayed(handOver, HANDOVER_MILLIS)
            }
        }
    }
}
