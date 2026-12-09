package com.bella.app.orb

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.exp

/**
 * Shows the desktop orb (ported in [OrbRenderer]) and animates it.
 *
 * When [interactive] it can be dragged, tapped and long-pressed - used for
 * the floating overlay; otherwise it is a passive animated view.
 */
class OrbView(
    context: Context,
    private val onTap: () -> Unit = {},
    private val onLongPress: () -> Unit = {},
    private val onMove: (Int, Int) -> Unit = { _, _ -> },
    private val interactive: Boolean = true,
) : View(context) {

    private val renderer = OrbRenderer(RENDER_SIZE, RENDER_SIZE * 0.1875f, SUPERSAMPLE)
    private val bitmap = Bitmap.createBitmap(RENDER_SIZE, RENDER_SIZE, Bitmap.Config.ARGB_8888)
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val destination = RectF()
    private val handler = Handler(Looper.getMainLooper())

    @Volatile
    private var frame: IntArray? = null

    @Volatile
    private var listening = false

    @Volatile
    private var burstAt = -1L

    @Volatile
    private var running = false

    private var thread: Thread? = null

    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var dragging = false
    private var longPressFired = false

    private val longPress = Runnable {
        if (!dragging) {
            longPressFired = true
            onLongPress()
        }
    }

    fun setListening(value: Boolean) {
        if (value == listening) return
        listening = value
        if (value) burstAt = System.nanoTime()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        startRendering()
    }

    override fun onDetachedFromWindow() {
        stopRendering()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val pixels = frame ?: return
        bitmap.setPixels(pixels, 0, RENDER_SIZE, 0, 0, RENDER_SIZE, RENDER_SIZE)
        destination.set(0f, 0f, width.toFloat(), height.toFloat())
        canvas.drawBitmap(bitmap, null, destination, paint)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!interactive) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                lastX = downX
                lastY = downY
                dragging = false
                longPressFired = false
                handler.postDelayed(longPress, 500)
            }

            MotionEvent.ACTION_MOVE -> {
                if (abs(event.rawX - downX) + abs(event.rawY - downY) > TOUCH_SLOP) {
                    if (!dragging) handler.removeCallbacks(longPress)
                    dragging = true
                }
                if (dragging) {
                    onMove(
                        (event.rawX - lastX).toInt(),
                        (event.rawY - lastY).toInt(),
                    )
                    lastX = event.rawX
                    lastY = event.rawY
                }
            }

            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(longPress)
                if (!dragging && !longPressFired) {
                    burstAt = System.nanoTime()
                    onTap()
                }
                dragging = false
            }

            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longPress)
                dragging = false
            }
        }
        return true
    }

    private fun startRendering() {
        if (running) return
        running = true
        thread = Thread {
            val start = System.nanoTime()
            var last = start
            var mix = 0f
            while (running) {
                val now = System.nanoTime()
                val elapsed = ((now - start) / 1_000_000_000.0).toFloat()
                val dt = ((now - last) / 1_000_000_000.0).toFloat().coerceAtMost(0.1f)
                last = now

                mix = chase(mix, if (listening) 1f else 0f, dt, 0.16f)

                var burst: Float? = null
                val burstStart = burstAt
                if (burstStart >= 0) {
                    val progress = (now - burstStart) / 1_000_000_000f / 0.95f
                    if (progress >= 1f) burstAt = -1 else burst = progress
                }

                val appear = smooth(0f, 1f, elapsed / 0.7f)
                frame = renderer.render(elapsed, mix, 0f, 0f, burst, appear)
                postInvalidate()

                val spent = System.nanoTime() - now
                val sleep = FRAME_INTERVAL_NS - spent
                if (sleep > 0) {
                    Thread.sleep(sleep / 1_000_000, (sleep % 1_000_000).toInt())
                }
            }
        }.apply {
            name = "bella-orb"
            isDaemon = true
            start()
        }
    }

    private fun stopRendering() {
        running = false
        thread?.join(250)
        thread = null
    }

    private fun chase(value: Float, target: Float, dt: Float, tau: Float): Float =
        value + (target - value) * (1f - exp(-dt / tau))

    companion object {
        private const val RENDER_SIZE = 128
        private const val SUPERSAMPLE = 2
        private const val FRAME_INTERVAL_NS = 45_000_000L
        private const val TOUCH_SLOP = 12f
    }
}
