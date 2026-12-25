package com.ashif.calleravatar

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import android.widget.LinearLayout

/** Small round buttons beside the avatar: pause or play, next scene, hide or bring back. */
class ControlBar(ctx: Context, scenes: Boolean) : LinearLayout(ctx) {

    var onPause: ((Boolean) -> Unit)? = null
    var onNext: (() -> Unit)? = null
    var onHide: ((Boolean) -> Unit)? = null

    private var paused = false
    private var hidden = false
    private val size = Util.dp(ctx, 42f).toInt()
    private val pauseBtn = Round(ctx, PAUSE, "Pause animation")
    private val nextBtn = Round(ctx, NEXT, "Next scene")
    private val hideBtn = Round(ctx, CLOSE, "Hide animation")

    init {
        orientation = HORIZONTAL
        val gap = Util.dp(ctx, 6f).toInt()
        for (v in listOf(pauseBtn, nextBtn, hideBtn)) {
            val p = LayoutParams(size, size)
            p.marginStart = gap
            addView(v, p)
        }
        if (!scenes) {
            pauseBtn.visibility = View.GONE
            nextBtn.visibility = View.GONE
        }
        pauseBtn.setOnClickListener {
            paused = !paused
            pauseBtn.kind(if (paused) PLAY else PAUSE, if (paused) "Play animation" else "Pause animation")
            onPause?.invoke(paused)
        }
        nextBtn.setOnClickListener {
            paused = false
            pauseBtn.kind(PAUSE, "Pause animation")
            onNext?.invoke()
        }
        hideBtn.setOnClickListener {
            hidden = !hidden
            paused = false
            pauseBtn.kind(PAUSE, "Pause animation")
            hideBtn.kind(if (hidden) PERSON else CLOSE, if (hidden) "Show animation" else "Hide animation")
            if (scenes) {
                pauseBtn.visibility = if (hidden) View.GONE else View.VISIBLE
                nextBtn.visibility = if (hidden) View.GONE else View.VISIBLE
            }
            onHide?.invoke(hidden)
        }
    }

    @SuppressLint("ViewConstructor")
    private class Round(ctx: Context, private var k: Int, name: String) : View(ctx) {
        private val back = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC121822.toInt() }
        private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x99FFFFFF.toInt()
            style = Paint.Style.STROKE
        }
        private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            strokeCap = Paint.Cap.ROUND
        }
        private val path = Path()

        init {
            contentDescription = name
            isClickable = true
        }

        fun kind(n: Int, name: String) {
            k = n
            contentDescription = name
            invalidate()
        }

        override fun onDraw(c: Canvas) {
            val w = width.toFloat()
            val m = w / 2f
            ring.strokeWidth = w * 0.03f
            c.drawCircle(m, m, m * 0.95f, back)
            c.drawCircle(m, m, m * 0.93f, ring)
            ink.strokeWidth = w * 0.085f
            val a = w * 0.17f
            when (k) {
                PAUSE -> {
                    c.drawLine(m - a * 0.6f, m - a, m - a * 0.6f, m + a, ink)
                    c.drawLine(m + a * 0.6f, m - a, m + a * 0.6f, m + a, ink)
                }
                PLAY -> tri(c, m - a * 0.8f, m, a * 1.2f)
                NEXT -> {
                    tri(c, m - a * 1.1f, m, a)
                    c.drawLine(m + a * 1.05f, m - a * 0.85f, m + a * 1.05f, m + a * 0.85f, ink)
                }
                CLOSE -> {
                    c.drawLine(m - a, m - a, m + a, m + a, ink)
                    c.drawLine(m + a, m - a, m - a, m + a, ink)
                }
                else -> {
                    c.drawCircle(m, m - a * 0.75f, a * 0.62f, ink)
                    path.reset()
                    path.addArc(m - a * 1.15f, m + a * 0.15f, m + a * 1.15f, m + a * 2.4f, 180f, 180f)
                    path.close()
                    c.drawPath(path, ink)
                }
            }
        }

        private fun tri(c: Canvas, x: Float, y: Float, r: Float) {
            path.reset()
            path.moveTo(x, y - r)
            path.lineTo(x + r * 1.65f, y)
            path.lineTo(x, y + r)
            path.close()
            c.drawPath(path, ink)
        }
    }

    companion object {
        private const val PAUSE = 0
        private const val PLAY = 1
        private const val NEXT = 2
        private const val CLOSE = 3
        private const val PERSON = 4
    }
}
