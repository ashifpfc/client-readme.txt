package com.ashif.calleravatar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class AvatarView @JvmOverloads constructor(ctx: Context, attrs: AttributeSet? = null) :
    View(ctx, attrs) {

    var head: Bitmap? = null
        set(value) {
            field = value
            skin = sampleSkin()
        }
    var initials: String = "?"
    var label: String? = null
    var charH: Float = 150f
    var speedPx: Float = 55f
    var bodyColor: Int = 0xFF2F6FED.toInt()
    var showBubble: Boolean = true
    var walking: Boolean = true
    var talking: Boolean = true
    var zoom: Float = 1f
    var offX: Float = 0.5f
    var offY: Float = 0.35f
    var eyeLine: Float = 0.42f
    var mouthLine: Float = 0.68f
    var standStill: Boolean = false
    var style: Int = 0

    private var x = -1f
    private var dir = 1
    private var phase = 0.0
    private var last = 0L
    private var mouth = 0f
    private var mouthTarget = 0f
    private var nextMouth = 0L
    private var blink = 0f
    private var nextBlink = 0L
    private var gActive = false
    private var gKind = 0
    private var gBoth = false
    private var gSide = 1
    private var gW = 0f
    private var gEnd = 0L
    private var nextGesture = 0L
    private var gOsc = 0.0
    private var skin = 0xFFE3B89A.toInt()

    private val rnd = Random(System.nanoTime())
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clip = Path()
    private val srcR = Rect()
    private val dstR = RectF()

    init {
        setWillNotDraw(false)
        tp.textAlign = Paint.Align.CENTER
    }

    fun applyPerson(c: Context, person: Person?, fallbackLabel: String?) {
        if (person != null) {
            head = Util.loadPhoto(c, person.photo)
            initials = Util.initials(person.name)
            label = if (person.name.isNotBlank()) person.name else fallbackLabel
            zoom = person.zoom
            offX = person.offX
            offY = person.offY
            eyeLine = person.eyeLine
            mouthLine = person.mouthLine
            style = person.style
        } else {
            head = null
            initials = Util.initials(fallbackLabel)
            label = fallbackLabel
            zoom = 1f
            offX = 0.5f
            offY = 0.35f
            eyeLine = 0.42f
            mouthLine = 0.68f
            style = 0
        }
        invalidate()
    }

    private fun sampleSkin(): Int {
        val b = head ?: return 0xFFE3B89A.toInt()
        return try {
            val ss = min(b.width, b.height) / zoom.coerceAtLeast(0.5f)
            val sx = (offX * (b.width - ss) + ss * 0.5f).toInt().coerceIn(0, b.width - 1)
            val sy = (offY * (b.height - ss) + ss * (eyeLine - 0.14f)).toInt()
                .coerceIn(0, b.height - 1)
            b.getPixel(sx, sy)
        } catch (e: Exception) {
            0xFFE3B89A.toInt()
        }
    }

    fun refreshSkin() {
        skin = sampleSkin()
    }

    override fun onDraw(canvas: Canvas) {
        val now = System.currentTimeMillis()
        var dt = if (last == 0L) 0.016f else (now - last) / 1000f
        last = now
        if (dt > 0.1f) dt = 0.1f

        val H = charH
        val halfW = H * 0.28f
        if (x < 0f) x = if (standStill) width / 2f else halfW + 1f

        if (standStill) {
            x = width / 2f
            phase += dt * 2.2
        } else if (walking) {
            x += dir * speedPx * dt
            if (x > width - halfW) {
                x = width - halfW
                dir = -1
            }
            if (x < halfW) {
                x = halfW
                dir = 1
            }
            phase += dt * (speedPx / H) * 11.0
        } else {
            phase += dt * 1.6
        }

        if (talking) {
            if (now >= nextMouth) {
                if (mouthTarget > 0.3f) {
                    mouthTarget = 0.04f
                    nextMouth = now + (55 + rnd.nextInt(85))
                } else if (rnd.nextInt(100) < 17) {
                    mouthTarget = 0f
                    nextMouth = now + (320 + rnd.nextInt(620))
                } else {
                    mouthTarget = 0.42f + rnd.nextFloat() * 0.58f
                    nextMouth = now + (65 + rnd.nextInt(110))
                }
            }
            mouth += (mouthTarget - mouth) * min(1f, dt * 20f)
        } else {
            mouth += (0f - mouth) * min(1f, dt * 10f)
        }

        if (talking) {
            if (!gActive && now >= nextGesture) {
                gActive = true
                gKind = rnd.nextInt(5)
                gBoth = gKind == 3 || rnd.nextInt(100) < 28
                gSide = if (rnd.nextBoolean()) 1 else -1
                gEnd = now + 900 + rnd.nextInt(1700)
            }
            if (gActive && now >= gEnd) {
                gActive = false
                nextGesture = now + 500 + rnd.nextInt(2200)
            }
        } else {
            gActive = false
            nextGesture = now + 400
        }
        val gTarget = if (gActive) 1f else 0f
        gW += (gTarget - gW) * min(1f, dt * 6f)
        gOsc += dt * (if (gKind == 0) 16.0 else 6.5)

        if (now >= nextBlink) {
            blink = 1f
            nextBlink = now + 1700 + rnd.nextInt(3600)
        }
        if (blink > 0f) {
            blink -= dt * 7f
            if (blink < 0f) blink = 0f
        }

        val bob = if (standStill) 0f else (abs(sin(phase)).toFloat() * H * 0.018f)
        val ground = height.toFloat() - H * 0.02f
        val top = ground - H - bob
        val cx = x

        canvas.save()
        if (dir < 0 && !standStill) canvas.scale(-1f, 1f, cx, 0f)
        if (style == 1) drawHair(canvas, cx, top, H)
        if (style == 1) drawBodyFemale(canvas, cx, top, ground, H)
        else drawBody(canvas, cx, top, ground, H)
        drawHead(canvas, cx, top, H)
        canvas.restore()

        if (showBubble && !label.isNullOrBlank()) drawBubble(canvas, cx, top, H)

        postInvalidateOnAnimation()
    }

    private fun drawBody(canvas: Canvas, cx: Float, top: Float, ground: Float, H: Float) {
        val hd = H * 0.40f
        val shoulderY = top + hd * 0.94f
        val hipY = top + H * 0.68f
        val torsoW = hd * 0.86f
        val swing = sin(phase).toFloat()

        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.color = darken(bodyColor, 0.72f)

        // legs
        val legLen = ground - hipY
        p.strokeWidth = H * 0.055f
        for (s in intArrayOf(1, -1)) {
            val a = (swing * 0.38f) * s
            val hx = cx + s * H * 0.05f
            val fx = hx + sin(a.toDouble()).toFloat() * legLen
            val fy = hipY + cos(a.toDouble()).toFloat() * legLen
            canvas.drawLine(hx, hipY, fx, fy, p)
            p.style = Paint.Style.FILL
            canvas.drawOval(fx - H * 0.045f, fy - H * 0.02f, fx + H * 0.045f, fy + H * 0.022f, p)
            p.style = Paint.Style.STROKE
        }

        // torso
        p.style = Paint.Style.FILL
        p.color = bodyColor
        dstR.set(cx - torsoW / 2f, shoulderY - H * 0.015f, cx + torsoW / 2f, hipY + H * 0.01f)
        canvas.drawRoundRect(dstR, H * 0.06f, H * 0.06f, p)

        // collar
        p.color = darken(bodyColor, 0.78f)
        dstR.set(cx - torsoW * 0.22f, shoulderY - H * 0.02f, cx + torsoW * 0.22f, shoulderY + H * 0.045f)
        canvas.drawRoundRect(dstR, H * 0.02f, H * 0.02f, p)

        drawArms(canvas, cx, shoulderY, torsoW, H, swing, false)
    }

    private fun drawHead(canvas: Canvas, cx: Float, top: Float, H: Float) {
        val hd = H * 0.40f
        val hl = cx - hd / 2f
        val ht = top
        val hr = hl + hd
        val hb = ht + hd

        // neck
        p.style = Paint.Style.FILL
        p.color = darken(skin, 0.86f)
        canvas.drawRect(cx - hd * 0.13f, hb - hd * 0.1f, cx + hd * 0.13f, hb + hd * 0.18f, p)

        clip.reset()
        clip.addOval(hl, ht, hr, hb, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(clip)

        val bmp = head
        val jaw = mouth * hd * 0.11f
        if (bmp != null && !bmp.isRecycled) {
            val ss = min(bmp.width, bmp.height) / zoom.coerceAtLeast(0.5f)
            val sl = offX * (bmp.width - ss)
            val st = offY * (bmp.height - ss)
            val mlS = st + ss * mouthLine
            val mlD = ht + hd * mouthLine

            srcR.set(sl.toInt(), st.toInt(), (sl + ss).toInt(), mlS.toInt())
            dstR.set(hl, ht, hr, mlD)
            canvas.drawBitmap(bmp, srcR, dstR, p)

            if (jaw > 0.5f) {
                p.color = 0xFF2B1518.toInt()
                canvas.drawRoundRect(
                    hl + hd * 0.29f, mlD - jaw * 0.15f,
                    hr - hd * 0.29f, mlD + jaw,
                    hd * 0.07f, hd * 0.07f, p
                )
            }

            srcR.set(sl.toInt(), mlS.toInt(), (sl + ss).toInt(), (st + ss).toInt())
            dstR.set(hl, mlD + jaw, hr, hb + jaw)
            canvas.drawBitmap(bmp, srcR, dstR, p)
        } else {
            p.color = darken(skin, 1.0f)
            canvas.drawOval(hl, ht, hr, hb, p)
            tp.color = Color.WHITE
            tp.textSize = hd * 0.42f
            tp.isFakeBoldText = true
            canvas.drawText(initials, cx, ht + hd * 0.58f, tp)
            if (jaw > 0.5f) {
                p.color = 0xFF2B1518.toInt()
                canvas.drawRoundRect(
                    cx - hd * 0.16f, ht + hd * mouthLine,
                    cx + hd * 0.16f, ht + hd * mouthLine + jaw,
                    hd * 0.06f, hd * 0.06f, p
                )
            }
        }

        if (blink > 0.02f) {
            val a = (blink.coerceIn(0f, 1f) * 255f).toInt()
            val eyY = ht + hd * eyeLine
            p.color = Color.argb(a, Color.red(skin), Color.green(skin), Color.blue(skin))
            canvas.drawRoundRect(
                hl + hd * 0.10f, eyY - hd * 0.06f,
                hr - hd * 0.10f, eyY + hd * 0.06f,
                hd * 0.05f, hd * 0.05f, p
            )
            p.color = Color.argb(a, 70, 48, 42)
            canvas.drawRect(hl + hd * 0.16f, eyY - hd * 0.006f, hr - hd * 0.16f, eyY + hd * 0.01f, p)
        }

        canvas.restore()
    }

    private fun drawBubble(canvas: Canvas, cx: Float, top: Float, H: Float) {
        val txt = label ?: return
        tp.isFakeBoldText = true
        tp.textSize = H * 0.135f
        val tw = tp.measureText(txt)
        val padH = H * 0.07f
        val padV = H * 0.05f
        var bw = tw + padH * 2
        val bh = tp.textSize + padV * 2
        if (bw > width - H * 0.1f) bw = width - H * 0.1f
        var bcx = cx
        val minC = bw / 2f + H * 0.04f
        val maxC = width - bw / 2f - H * 0.04f
        if (maxC > minC) bcx = bcx.coerceIn(minC, maxC)
        val bb = top - H * 0.07f
        dstR.set(bcx - bw / 2f, bb - bh, bcx + bw / 2f, bb)

        p.style = Paint.Style.FILL
        p.color = 0xE6101418.toInt()
        canvas.drawRoundRect(dstR, bh * 0.45f, bh * 0.45f, p)
        p.color = 0x33FFFFFF
        p.style = Paint.Style.STROKE
        p.strokeWidth = H * 0.008f
        canvas.drawRoundRect(dstR, bh * 0.45f, bh * 0.45f, p)
        p.style = Paint.Style.FILL

        tp.color = Color.WHITE
        canvas.drawText(txt, bcx, bb - padV - tp.descent() * 0.6f, tp)
    }

    private fun drawHair(canvas: Canvas, cx: Float, top: Float, H: Float) {
        val hd = H * 0.40f
        p.style = Paint.Style.FILL
        p.color = 0xFF221C1A.toInt()
        dstR.set(cx - hd * 0.63f, top - hd * 0.07f, cx + hd * 0.63f, top + H * 0.50f)
        canvas.drawRoundRect(dstR, hd * 0.45f, hd * 0.45f, p)
        canvas.drawOval(cx - hd * 0.56f, top - hd * 0.10f, cx + hd * 0.56f, top + hd * 0.55f, p)
    }

    private fun drawBodyFemale(canvas: Canvas, cx: Float, top: Float, ground: Float, H: Float) {
        val hd = H * 0.40f
        val shoulderY = top + hd * 0.94f
        val waistY = top + H * 0.58f
        val skirtB = top + H * 0.84f
        val torsoW = hd * 0.74f
        val swing = sin(phase).toFloat()

        // legs
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.color = darken(skin, 0.92f)
        p.strokeWidth = H * 0.042f
        val legLen = ground - skirtB
        for (sgn in intArrayOf(1, -1)) {
            val a = (swing * 0.30f) * sgn
            val hx = cx + sgn * H * 0.035f
            val fx = hx + sin(a.toDouble()).toFloat() * legLen
            val fy = skirtB + cos(a.toDouble()).toFloat() * legLen
            canvas.drawLine(hx, skirtB, fx, fy, p)
            p.style = Paint.Style.FILL
            p.color = darken(bodyColor, 0.6f)
            canvas.drawOval(fx - H * 0.04f, fy - H * 0.018f, fx + H * 0.04f, fy + H * 0.02f, p)
            p.color = darken(skin, 0.92f)
            p.style = Paint.Style.STROKE
        }

        // skirt / kurta
        p.style = Paint.Style.FILL
        p.color = bodyColor
        clip.reset()
        clip.moveTo(cx - torsoW * 0.52f, waistY)
        clip.lineTo(cx + torsoW * 0.52f, waistY)
        clip.quadTo(cx + torsoW * 0.85f, waistY + (skirtB - waistY) * 0.6f, cx + torsoW * 1.02f, skirtB)
        clip.lineTo(cx - torsoW * 1.02f, skirtB)
        clip.quadTo(cx - torsoW * 0.85f, waistY + (skirtB - waistY) * 0.6f, cx - torsoW * 0.52f, waistY)
        clip.close()
        canvas.drawPath(clip, p)

        // torso
        dstR.set(cx - torsoW / 2f, shoulderY - H * 0.015f, cx + torsoW / 2f, waistY + H * 0.01f)
        canvas.drawRoundRect(dstR, H * 0.055f, H * 0.055f, p)

        // dupatta / collar
        p.color = darken(bodyColor, 0.76f)
        dstR.set(cx - torsoW * 0.26f, shoulderY - H * 0.02f, cx + torsoW * 0.26f, shoulderY + H * 0.04f)
        canvas.drawRoundRect(dstR, H * 0.02f, H * 0.02f, p)

        drawArms(canvas, cx, shoulderY, torsoW, H, swing, true)
        p.style = Paint.Style.FILL
    }

    private fun gestureA(): Float = when (gKind) {
        0 -> 2.45f
        1 -> 1.25f
        2 -> 1.70f
        3 -> 1.00f
        else -> 2.15f
    }

    private fun gestureBend(): Float = when (gKind) {
        0 -> -0.55f
        1 -> 0.55f
        2 -> 0.08f
        3 -> 0.80f
        else -> -0.85f
    }

    private fun gestureOsc(): Float = when (gKind) {
        0 -> 0.30f
        1 -> 0.12f
        2 -> 0.07f
        3 -> 0.20f
        else -> 0.10f
    }

    private fun drawArms(
        canvas: Canvas, cx: Float, shoulderY: Float, torsoW: Float,
        H: Float, swing: Float, thin: Boolean
    ) {
        val armLen = if (thin) H * 0.26f else H * 0.27f
        val upper = armLen * 0.52f
        val fore = armLen * 0.48f
        val sleeve = darken(bodyColor, if (thin) 0.9f else 0.88f)
        val wob = sin(gOsc).toFloat() * gestureOsc()

        for (sgn in intArrayOf(1, -1)) {
            val useG = gW > 0.01f && (gBoth || sgn == gSide)
            var aOut = -swing * (if (thin) 0.45f else 0.5f)
            var bend = 0.22f
            if (useG) {
                val ga = gestureA() + wob
                aOut = aOut * (1f - gW) + ga * gW
                bend = bend * (1f - gW) + gestureBend() * gW
            }
            val sx = cx + sgn * (torsoW * 0.5f)
            val sy = shoulderY + H * 0.02f
            val a1 = (aOut * sgn).toDouble()
            val ex = sx + sin(a1).toFloat() * upper
            val ey = sy + cos(a1).toFloat() * upper
            val a2 = ((aOut + bend) * sgn).toDouble()
            val hx = ex + sin(a2).toFloat() * fore
            val hy = ey + cos(a2).toFloat() * fore

            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeWidth = if (thin) H * 0.034f else H * 0.042f
            p.color = sleeve
            canvas.drawLine(sx, sy, ex, ey, p)
            p.strokeWidth = if (thin) H * 0.028f else H * 0.034f
            p.color = darken(skin, 0.95f)
            canvas.drawLine(ex, ey, hx, hy, p)
            p.style = Paint.Style.FILL
            p.color = skin
            canvas.drawCircle(hx, hy, if (thin) H * 0.026f else H * 0.03f, p)
        }
        p.style = Paint.Style.FILL
    }

    private fun darken(c: Int, f: Float): Int {
        return Color.argb(
            Color.alpha(c),
            (Color.red(c) * f).toInt().coerceIn(0, 255),
            (Color.green(c) * f).toInt().coerceIn(0, 255),
            (Color.blue(c) * f).toInt().coerceIn(0, 255)
        )
    }
}
