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
import kotlin.math.sqrt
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
    var faceMode: Int = 1
    var tone: Int = 1
    var photo: Bitmap? = null
        set(value) {
            field = value
            photoSkin = samplePhotoSkin()
        }
    var rig: Rig? = null
    private var photoSkin = 0xFFE3B89A.toInt()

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
    private val pa = Path()
    private val srcR = Rect()
    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val dstR = RectF()

    private val hairDark = 0xFF241B18.toInt()
    private val hairLight = 0xFF4A362F.toInt()
    private val shoeDark = 0xFF23262C.toInt()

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
            faceMode = person.face
            tone = person.tone
            if (person.body == 1 && person.bodyPhoto != null) {
                val bp = Util.loadPhoto(c, person.bodyPhoto)
                rig = Rig.fromJson(person.rigJson) ?: bp?.let { AutoRig.detect(it) }
                photo = bp
            } else {
                rig = null
                photo = null
            }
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
            faceMode = 1
            tone = 1
            rig = null
            photo = null
        }
        invalidate()
    }

    private fun toneColor(): Int {
        val t = Prefs.TONES
        return t[if (tone in t.indices) tone else 1]
    }

    private fun sampleSkin(): Int {
        if (faceMode == 1) return toneColor()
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

    // ---------------------------------------------------------------- frame

    override fun onDraw(canvas: Canvas) {
        val now = System.currentTimeMillis()
        var dt = if (last == 0L) 0.016f else (now - last) / 1000f
        last = now
        if (dt > 0.1f) dt = 0.1f

        val H = charH
        val halfW = H * 0.30f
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

        if (photo != null && rig != null) {
            drawPhotoRig(canvas, x, height.toFloat() - H * 0.02f, H)
            if (showBubble && !label.isNullOrBlank())
                drawBubble(canvas, x, height.toFloat() - H * 1.02f, H)
            postInvalidateOnAnimation()
            return
        }

        val bob = if (standStill) 0f else (abs(sin(phase)).toFloat() * H * 0.016f)
        val ground = height.toFloat() - H * 0.02f
        val top = ground - H - bob
        val cx = x
        val female = style == 1

        drawShadow(canvas, cx, ground, H, bob)

        canvas.save()
        if (dir < 0 && !standStill) canvas.scale(-1f, 1f, cx, 0f)

        if (female) {
            drawHairBack(canvas, cx, top, H)
            drawFemale(canvas, cx, top, ground, H)
        } else {
            drawMale(canvas, cx, top, ground, H)
        }
        drawHead(canvas, cx, top, H, female)
        if (female) {
            drawHairFront(canvas, cx, top, H)
            drawEarrings(canvas, cx, top, H)
        }
        drawArms(canvas, cx, top, H, female)
        canvas.restore()

        if (showBubble && !label.isNullOrBlank()) drawBubble(canvas, cx, top, H)

        postInvalidateOnAnimation()
    }

    // ----------------------------------------------------------- photo rig

    private fun samplePhotoSkin(): Int {
        val b = photo ?: return 0xFFE3B89A.toInt()
        val g = rig ?: return 0xFFE3B89A.toInt()
        return try {
            val hH = (g.neck - g.top) * b.height
            val sx = (g.cx * b.width).toInt().coerceIn(0, b.width - 1)
            val sy = (g.eye * b.height - hH * 0.18f).toInt().coerceIn(0, b.height - 1)
            b.getPixel(sx, sy)
        } catch (e: Exception) {
            0xFFE3B89A.toInt()
        }
    }

    private fun clipPart(c: Canvas, b: Bitmap, l: Float, t: Float, r: Float, bo: Float) {
        c.save()
        c.clipRect(l, t, r, bo)
        c.drawBitmap(b, 0f, 0f, bmpPaint)
        c.restore()
    }

    private fun drawPhotoRig(c: Canvas, cxv: Float, groundY: Float, H: Float) {
        val b = photo ?: return
        val g = rig ?: return
        val bw = b.width.toFloat()
        val bh = b.height.toFloat()
        val figTop = g.top * bh
        val figBot = g.bottom * bh
        val figH = (figBot - figTop).coerceAtLeast(1f)
        val s = H / figH
        val figCx = g.cx * bw
        val bob = if (standStill) 0f else abs(sin(phase)).toFloat() * figH * 0.012f

        val neckY = g.neck * bh
        val shY = g.shoulder * bh
        val waistY = g.waist * bh
        val crY = g.crotch * bh
        val kneeY = g.knee * bh
        val botY = figBot
        val mouthY = g.mouth * bh
        val eyeY = g.eye * bh
        val tL = g.torsoL * bw
        val tR = g.torsoR * bw
        val lX = g.left * bw
        val rX = g.right * bw
        val pad = figH * 0.012f
        val headH = (neckY - figTop).coerceAtLeast(4f)

        p.style = Paint.Style.FILL
        p.color = Color.argb(44, 0, 0, 0)
        c.drawOval(cxv - H * 0.15f, groundY - H * 0.018f, cxv + H * 0.15f, groundY + H * 0.018f, p)

        c.save()
        c.translate(cxv, groundY + bob * s)
        if (dir < 0 && !standStill) c.scale(-1f, 1f)
        c.scale(s, s)
        c.translate(-figCx, -figBot)

        // legs
        for (sg in intArrayOf(-1, 1)) {
            val fwd = sin(phase + if (sg == 1) 0.0 else Math.PI).toFloat()
            val a1 = if (standStill) 0f else fwd * 0.30f
            val bend = if (standStill) 0f else (if (fwd < 0f) -fwd else 0f) * 0.45f
            val hipX = figCx + sg * figH * 0.030f
            val x0 = if (sg < 0) lX - pad else figCx - pad
            val x1 = if (sg < 0) figCx + pad else rX + pad
            c.save()
            c.rotate(Math.toDegrees(a1.toDouble()).toFloat(), hipX, crY)
            clipPart(c, b, x0, crY - pad, x1, kneeY + pad)
            c.save()
            c.rotate(-Math.toDegrees(bend.toDouble()).toFloat(), hipX, kneeY)
            clipPart(c, b, x0, kneeY - pad, x1, botY + pad * 2)
            c.restore()
            c.restore()
        }

        // pelvis + torso
        clipPart(c, b, lX - pad, waistY, rX + pad, crY + pad)
        clipPart(c, b, tL - pad, neckY - pad, tR + pad, waistY + pad)

        // head and jaw
        val tilt = if (standStill) sin(phase * 0.6).toFloat() * 1.2f
        else sin(phase * 0.5).toFloat() * 2.2f
        val jaw = mouth * headH * 0.085f
        c.save()
        c.rotate(tilt, figCx, neckY)
        clipPart(c, b, lX - pad, figTop - pad * 3, rX + pad, mouthY)
        if (jaw > 0.4f) {
            p.color = 0xFF2A1316.toInt()
            c.drawRect(figCx - headH * 0.17f, mouthY - jaw * 0.2f,
                figCx + headH * 0.17f, mouthY + jaw, p)
        }
        c.save()
        c.translate(0f, jaw)
        clipPart(c, b, lX - pad, mouthY, rX + pad, neckY + pad)
        c.restore()
        if (blink > 0.02f) {
            val a = (blink.coerceIn(0f, 1f) * 255f).toInt()
            p.color = Color.argb(a, Color.red(photoSkin), Color.green(photoSkin), Color.blue(photoSkin))
            c.drawRoundRect(
                figCx - headH * 0.30f, eyeY - headH * 0.075f,
                figCx + headH * 0.30f, eyeY + headH * 0.075f,
                headH * 0.06f, headH * 0.06f, p
            )
            p.color = Color.argb((a * 0.7f).toInt(), 70, 48, 42)
            c.drawRect(figCx - headH * 0.26f, eyeY - headH * 0.006f,
                figCx + headH * 0.26f, eyeY + headH * 0.012f, p)
        }
        c.restore()

        // arms
        val gA = gestureA()
        val gB = gestureBend()
        val wob = sin(gOsc).toFloat() * gestureOsc()
        for (sg in intArrayOf(-1, 1)) {
            val useG = gW > 0.01f && (gBoth || sg == gSide)
            var aOut = if (standStill) 0.04f else -sin(phase).toFloat() * 0.34f
            var bend = 0.12f
            if (useG) {
                aOut = aOut * (1f - gW) + (gA + wob) * gW
                bend = bend * (1f - gW) + gB * gW
            }
            val aDeg = Math.toDegrees(aOut.toDouble()).toFloat()
            val bDeg = Math.toDegrees(bend.toDouble()).toFloat()
            c.save()
            if (g.tpose) {
                val armY = g.armY * bh
                val pivX = if (sg < 0) tL else tR
                val elb = if (sg < 0) g.elbowL * bw else g.elbowR * bw
                val tip = if (sg < 0) lX - pad else rX + pad
                val band = (armY - shY).coerceAtLeast(figH * 0.02f)
                val yTop = shY - pad
                val yBot = armY + band * 1.5f + pad
                c.rotate(sg * (aDeg - 90f), pivX, armY)
                val ux0 = if (sg < 0) elb - pad else pivX - pad
                val ux1 = if (sg < 0) pivX + pad else elb + pad
                clipPart(c, b, ux0, yTop, ux1, yBot)
                c.save()
                c.rotate(sg * bDeg, elb, armY)
                val fx0 = if (sg < 0) tip else elb - pad
                val fx1 = if (sg < 0) elb + pad else tip
                clipPart(c, b, fx0, yTop, fx1, yBot)
                c.restore()
            } else {
                val pivX = if (sg < 0) tL else tR
                val elbY = g.elbowY * bh
                val wrY = g.wristY * bh
                val x0 = if (sg < 0) lX - pad else tR - pad
                val x1 = if (sg < 0) tL + pad else rX + pad
                c.rotate(sg * aDeg, pivX, shY)
                clipPart(c, b, x0, shY - pad, x1, elbY + pad)
                c.save()
                c.rotate(sg * bDeg, pivX, elbY)
                clipPart(c, b, x0, elbY - pad, x1, wrY + figH * 0.07f)
                c.restore()
            }
            c.restore()
        }

        c.restore()
    }

    // ------------------------------------------------------------- helpers

    private fun capsule(c: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, r1: Float, r2: Float) {
        val dx = x2 - x1
        val dy = y2 - y1
        val len = sqrt(dx * dx + dy * dy)
        if (len < 0.01f) {
            c.drawCircle(x1, y1, if (r1 > r2) r1 else r2, p)
            return
        }
        val nx = -dy / len
        val ny = dx / len
        pa.reset()
        pa.moveTo(x1 + nx * r1, y1 + ny * r1)
        pa.lineTo(x2 + nx * r2, y2 + ny * r2)
        pa.lineTo(x2 - nx * r2, y2 - ny * r2)
        pa.lineTo(x1 - nx * r1, y1 - ny * r1)
        pa.close()
        c.drawPath(pa, p)
        c.drawCircle(x1, y1, r1, p)
        c.drawCircle(x2, y2, r2, p)
    }

    private fun drawShadow(c: Canvas, cx: Float, ground: Float, H: Float, bob: Float) {
        p.style = Paint.Style.FILL
        val shrink = 1f - (bob / (H * 0.016f + 0.001f)) * 0.12f
        p.color = Color.argb(46, 0, 0, 0)
        c.drawOval(
            cx - H * 0.15f * shrink, ground - H * 0.018f,
            cx + H * 0.15f * shrink, ground + H * 0.018f, p
        )
    }

    private fun legPair(
        c: Canvas, cx: Float, hipY: Float, ground: Float, H: Float,
        spread: Float, rTop: Float, rBot: Float, legColor: Int, shoeW: Float
    ) {
        val legLen = ground - hipY
        val thigh = legLen * 0.52f
        val shin = legLen * 0.48f
        for (sgn in intArrayOf(-1, 1)) {
            val fwd = sin(phase + if (sgn == 1) 0.0 else Math.PI).toFloat()
            val a1 = fwd * 0.36f
            val bendK = (if (fwd < 0f) -fwd else 0f) * 0.55f
            val a2 = a1 - bendK
            val hx = cx + sgn * spread
            val kx = hx + sin(a1.toDouble()).toFloat() * thigh
            val ky = hipY + cos(a1.toDouble()).toFloat() * thigh
            val ax = kx + sin(a2.toDouble()).toFloat() * shin
            val ay = ky + cos(a2.toDouble()).toFloat() * shin

            p.style = Paint.Style.FILL
            p.color = legColor
            capsule(c, hx, hipY, kx, ky, rTop, rTop * 0.86f)
            capsule(c, kx, ky, ax, ay, rTop * 0.86f, rBot)

            // shoe
            p.color = shoeDark
            pa.reset()
            pa.addRoundRect(
                ax - shoeW * 0.38f, ay - H * 0.012f,
                ax + shoeW * 0.72f, ay + H * 0.022f,
                H * 0.014f, H * 0.014f, Path.Direction.CW
            )
            c.drawPath(pa, p)
        }
    }

    // ---------------------------------------------------------------- male

    private fun drawMale(c: Canvas, cx: Float, top: Float, ground: Float, H: Float) {
        val shoulderY = top + H * 0.455f
        val waistY = top + H * 0.645f
        val hipY = top + H * 0.700f
        val sh = H * 0.190f
        val wh = H * 0.150f
        val hh = H * 0.158f

        // trousers
        legPair(
            c, cx, hipY, ground, H, H * 0.072f, H * 0.062f, H * 0.044f,
            darken(bodyColor, 0.42f), H * 0.085f
        )

        // hips / belt area
        p.style = Paint.Style.FILL
        p.color = darken(bodyColor, 0.42f)
        dstR.set(cx - hh, waistY + H * 0.005f, cx + hh, hipY + H * 0.02f)
        c.drawRoundRect(dstR, H * 0.03f, H * 0.03f, p)

        // shirt
        p.color = bodyColor
        pa.reset()
        pa.moveTo(cx - sh, shoulderY + H * 0.025f)
        pa.quadTo(cx - sh * 0.55f, shoulderY - H * 0.022f, cx, shoulderY - H * 0.026f)
        pa.quadTo(cx + sh * 0.55f, shoulderY - H * 0.022f, cx + sh, shoulderY + H * 0.025f)
        pa.quadTo(cx + wh * 1.12f, waistY - H * 0.07f, cx + wh, waistY + H * 0.012f)
        pa.lineTo(cx - wh, waistY + H * 0.012f)
        pa.quadTo(cx - wh * 1.12f, waistY - H * 0.07f, cx - sh, shoulderY + H * 0.025f)
        pa.close()
        c.drawPath(pa, p)

        // side shading
        p.color = darken(bodyColor, 0.88f)
        pa.reset()
        pa.moveTo(cx + sh * 0.52f, shoulderY - H * 0.012f)
        pa.quadTo(cx + sh, shoulderY + H * 0.03f, cx + wh, waistY + H * 0.012f)
        pa.lineTo(cx + wh * 0.46f, waistY + H * 0.012f)
        pa.close()
        c.drawPath(pa, p)

        // belt
        p.color = 0xFF2A2E34.toInt()
        dstR.set(cx - wh * 1.02f, waistY - H * 0.004f, cx + wh * 1.02f, waistY + H * 0.026f)
        c.drawRoundRect(dstR, H * 0.008f, H * 0.008f, p)
        p.color = 0xFFC9A227.toInt()
        dstR.set(cx - H * 0.018f, waistY - H * 0.002f, cx + H * 0.018f, waistY + H * 0.024f)
        c.drawRoundRect(dstR, H * 0.005f, H * 0.005f, p)

        // button placket
        p.style = Paint.Style.STROKE
        p.strokeWidth = H * 0.007f
        p.color = darken(bodyColor, 0.74f)
        c.drawLine(cx, shoulderY + H * 0.05f, cx, waistY - H * 0.004f, p)
        p.style = Paint.Style.FILL

        // collar
        p.color = lighten(bodyColor, 0.22f)
        pa.reset()
        pa.moveTo(cx - H * 0.055f, shoulderY - H * 0.018f)
        pa.lineTo(cx, shoulderY + H * 0.055f)
        pa.lineTo(cx - H * 0.012f, shoulderY - H * 0.026f)
        pa.close()
        c.drawPath(pa, p)
        pa.reset()
        pa.moveTo(cx + H * 0.055f, shoulderY - H * 0.018f)
        pa.lineTo(cx, shoulderY + H * 0.055f)
        pa.lineTo(cx + H * 0.012f, shoulderY - H * 0.026f)
        pa.close()
        c.drawPath(pa, p)

        // pocket
        p.style = Paint.Style.STROKE
        p.strokeWidth = H * 0.006f
        p.color = darken(bodyColor, 0.8f)
        dstR.set(
            cx + wh * 0.30f, shoulderY + H * 0.075f,
            cx + wh * 0.78f, shoulderY + H * 0.125f
        )
        c.drawRoundRect(dstR, H * 0.006f, H * 0.006f, p)
        p.style = Paint.Style.FILL

        drawNeck(c, cx, top, H, false)
    }

    // -------------------------------------------------------------- female

    private fun drawFemale(c: Canvas, cx: Float, top: Float, ground: Float, H: Float) {
        val shoulderY = top + H * 0.450f
        val waistY = top + H * 0.615f
        val kurtaB = top + H * 0.840f
        val sh = H * 0.152f
        val wh = H * 0.104f
        val flare = H * 0.212f

        // churidar legs
        legPair(
            c, cx, top + H * 0.70f, ground, H, H * 0.048f, H * 0.044f, H * 0.030f,
            lighten(bodyColor, 0.5f), H * 0.070f
        )

        // kurta skirt
        p.style = Paint.Style.FILL
        p.color = bodyColor
        pa.reset()
        pa.moveTo(cx - wh * 1.05f, waistY - H * 0.01f)
        pa.lineTo(cx + wh * 1.05f, waistY - H * 0.01f)
        pa.quadTo(cx + flare * 0.80f, waistY + (kurtaB - waistY) * 0.55f, cx + flare, kurtaB)
        pa.quadTo(cx, kurtaB + H * 0.030f, cx - flare, kurtaB)
        pa.quadTo(cx - flare * 0.80f, waistY + (kurtaB - waistY) * 0.55f, cx - wh * 1.05f, waistY - H * 0.01f)
        pa.close()
        c.drawPath(pa, p)

        // hem band
        p.color = lighten(bodyColor, 0.35f)
        p.style = Paint.Style.STROKE
        p.strokeWidth = H * 0.012f
        pa.reset()
        pa.moveTo(cx - flare * 0.97f, kurtaB - H * 0.004f)
        pa.quadTo(cx, kurtaB + H * 0.026f, cx + flare * 0.97f, kurtaB - H * 0.004f)
        c.drawPath(pa, p)
        p.style = Paint.Style.FILL

        // bodice
        p.color = bodyColor
        pa.reset()
        pa.moveTo(cx - sh, shoulderY + H * 0.025f)
        pa.quadTo(cx - sh * 0.55f, shoulderY - H * 0.020f, cx, shoulderY - H * 0.024f)
        pa.quadTo(cx + sh * 0.55f, shoulderY - H * 0.020f, cx + sh, shoulderY + H * 0.025f)
        pa.quadTo(cx + wh * 1.30f, waistY - H * 0.085f, cx + wh, waistY)
        pa.lineTo(cx - wh, waistY)
        pa.quadTo(cx - wh * 1.30f, waistY - H * 0.085f, cx - sh, shoulderY + H * 0.025f)
        pa.close()
        c.drawPath(pa, p)

        // side shading
        p.color = darken(bodyColor, 0.9f)
        pa.reset()
        pa.moveTo(cx + sh * 0.50f, shoulderY - H * 0.010f)
        pa.quadTo(cx + sh, shoulderY + H * 0.03f, cx + wh, waistY)
        pa.lineTo(cx + wh * 0.42f, waistY)
        pa.close()
        c.drawPath(pa, p)

        // neckline
        p.color = lighten(bodyColor, 0.4f)
        pa.reset()
        pa.moveTo(cx - H * 0.045f, shoulderY - H * 0.018f)
        pa.quadTo(cx, shoulderY + H * 0.055f, cx + H * 0.045f, shoulderY - H * 0.018f)
        pa.quadTo(cx, shoulderY + H * 0.012f, cx - H * 0.045f, shoulderY - H * 0.018f)
        pa.close()
        c.drawPath(pa, p)

        drawNeck(c, cx, top, H, true)

        // dupatta
        val wave = sin(phase * 1.1).toFloat() * H * 0.022f
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = H * 0.034f
        p.color = withAlpha(lighten(bodyColor, 0.55f), 235)
        pa.reset()
        pa.moveTo(cx - sh * 0.88f, shoulderY + H * 0.015f)
        pa.quadTo(cx - H * 0.01f, waistY - H * 0.045f, cx + wh * 1.02f, waistY + H * 0.02f)
        c.drawPath(pa, p)
        p.strokeWidth = H * 0.028f
        pa.reset()
        pa.moveTo(cx + wh * 1.02f, waistY + H * 0.02f)
        pa.quadTo(
            cx + wh * 1.75f + wave, waistY + H * 0.11f,
            cx + wh * 1.35f + wave * 1.5f, waistY + H * 0.21f
        )
        c.drawPath(pa, p)
        p.style = Paint.Style.FILL
    }

    private fun drawNeck(c: Canvas, cx: Float, top: Float, H: Float, female: Boolean) {
        val hd = headD(H)
        p.style = Paint.Style.FILL
        p.color = darken(skin, 0.87f)
        val w = if (female) hd * 0.115f else hd * 0.145f
        dstR.set(cx - w, top + hd * 0.86f, cx + w, top + hd * 1.30f)
        c.drawRoundRect(dstR, w * 0.6f, w * 0.6f, p)
    }

    // ---------------------------------------------------------------- hair

    private fun drawHairBack(c: Canvas, cx: Float, top: Float, H: Float) {
        val hd = headD(H)
        val wave = sin(phase * 0.9).toFloat() * H * 0.012f
        p.style = Paint.Style.FILL
        p.color = hairDark
        pa.reset()
        pa.moveTo(cx - hd * 0.54f, top + hd * 0.42f)
        pa.quadTo(cx - hd * 0.62f, top - hd * 0.16f, cx, top - hd * 0.14f)
        pa.quadTo(cx + hd * 0.62f, top - hd * 0.16f, cx + hd * 0.54f, top + hd * 0.42f)
        pa.quadTo(cx + hd * 0.74f, top + H * 0.30f, cx + hd * 0.50f + wave, top + H * 0.46f)
        pa.quadTo(cx, top + H * 0.52f + wave * 0.5f, cx - hd * 0.50f - wave, top + H * 0.46f)
        pa.quadTo(cx - hd * 0.74f, top + H * 0.30f, cx - hd * 0.54f, top + hd * 0.42f)
        pa.close()
        c.drawPath(pa, p)

        // soft highlight
        p.color = withAlpha(hairLight, 120)
        pa.reset()
        pa.moveTo(cx - hd * 0.40f, top + hd * 0.10f)
        pa.quadTo(cx - hd * 0.52f, top + H * 0.22f, cx - hd * 0.40f + wave, top + H * 0.40f)
        pa.quadTo(cx - hd * 0.30f, top + H * 0.22f, cx - hd * 0.26f, top + hd * 0.14f)
        pa.close()
        c.drawPath(pa, p)
    }

    private fun drawHairFront(c: Canvas, cx: Float, top: Float, H: Float) {
        val hd = headD(H)
        p.style = Paint.Style.FILL
        p.color = hairDark
        // left panel
        pa.reset()
        pa.moveTo(cx - hd * 0.50f, top + hd * 0.08f)
        pa.quadTo(cx - hd * 0.30f, top - hd * 0.06f, cx - hd * 0.04f, top + hd * 0.02f)
        pa.quadTo(cx - hd * 0.26f, top + hd * 0.14f, cx - hd * 0.33f, top + hd * 0.62f)
        pa.quadTo(cx - hd * 0.46f, top + hd * 0.50f, cx - hd * 0.50f, top + hd * 0.08f)
        pa.close()
        c.drawPath(pa, p)
        // right panel
        pa.reset()
        pa.moveTo(cx + hd * 0.50f, top + hd * 0.08f)
        pa.quadTo(cx + hd * 0.30f, top - hd * 0.06f, cx + hd * 0.04f, top + hd * 0.02f)
        pa.quadTo(cx + hd * 0.28f, top + hd * 0.16f, cx + hd * 0.36f, top + hd * 0.70f)
        pa.quadTo(cx + hd * 0.48f, top + hd * 0.52f, cx + hd * 0.50f, top + hd * 0.08f)
        pa.close()
        c.drawPath(pa, p)
    }

    private fun drawEarrings(c: Canvas, cx: Float, top: Float, H: Float) {
        val hd = headD(H)
        val y = top + hd * 0.60f
        val sway = sin(phase * 2.0).toFloat() * hd * 0.015f
        p.style = Paint.Style.FILL
        p.color = 0xFFE8C06A.toInt()
        for (sgn in intArrayOf(-1, 1)) {
            val ex = cx + sgn * hd * 0.455f
            c.drawCircle(ex, y, hd * 0.030f, p)
            c.drawCircle(ex + sway, y + hd * 0.085f, hd * 0.042f, p)
        }
    }

    // ---------------------------------------------------------------- head

    private fun headD(H: Float): Float = if (style == 1) H * 0.375f else H * 0.400f

    private fun drawHead(c: Canvas, cx: Float, top: Float, H: Float, female: Boolean) {
        val hd = headD(H)
        val hl = cx - hd / 2f
        val ht = top
        val hr = hl + hd
        val hb = ht + hd

        if (faceMode == 1 || head == null) {
            drawDrawnFace(c, cx, ht, hd, female)
            return
        }

        clip.reset()
        clip.addOval(hl, ht, hr, hb, Path.Direction.CW)
        c.save()
        c.clipPath(clip)

        val bmp = head
        val jaw = mouth * hd * 0.11f
        p.style = Paint.Style.FILL
        if (bmp != null && !bmp.isRecycled) {
            val ss = min(bmp.width, bmp.height) / zoom.coerceAtLeast(0.5f)
            val sl = offX * (bmp.width - ss)
            val st = offY * (bmp.height - ss)
            val mlS = st + ss * mouthLine
            val mlD = ht + hd * mouthLine

            srcR.set(sl.toInt(), st.toInt(), (sl + ss).toInt(), mlS.toInt())
            dstR.set(hl, ht, hr, mlD)
            c.drawBitmap(bmp, srcR, dstR, p)

            if (jaw > 0.5f) {
                p.color = 0xFF2B1518.toInt()
                c.drawRoundRect(
                    hl + hd * 0.29f, mlD - jaw * 0.15f,
                    hr - hd * 0.29f, mlD + jaw,
                    hd * 0.07f, hd * 0.07f, p
                )
            }

            srcR.set(sl.toInt(), mlS.toInt(), (sl + ss).toInt(), (st + ss).toInt())
            dstR.set(hl, mlD + jaw, hr, hb + jaw)
            c.drawBitmap(bmp, srcR, dstR, p)
        } else {
            p.color = skin
            c.drawOval(hl, ht, hr, hb, p)
            tp.color = Color.argb(200, 255, 255, 255)
            tp.textSize = hd * 0.40f
            tp.isFakeBoldText = true
            c.drawText(initials, cx, ht + hd * 0.60f, tp)
            if (jaw > 0.5f) {
                p.color = 0xFF2B1518.toInt()
                c.drawRoundRect(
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
            c.drawRoundRect(
                hl + hd * 0.10f, eyY - hd * 0.06f,
                hr - hd * 0.10f, eyY + hd * 0.06f,
                hd * 0.05f, hd * 0.05f, p
            )
            p.color = Color.argb(a, 70, 48, 42)
            c.drawRect(hl + hd * 0.16f, eyY - hd * 0.006f, hr - hd * 0.16f, eyY + hd * 0.01f, p)
        }

        c.restore()

        // soft rim so the photo sits on the body nicely
        p.style = Paint.Style.STROKE
        p.strokeWidth = hd * 0.022f
        p.color = withAlpha(darken(skin, 0.82f), 90)
        c.drawOval(hl, ht, hr, hb, p)
        p.style = Paint.Style.FILL
    }

    // ---------------------------------------------------------- drawn face

    private fun drawDrawnFace(c: Canvas, cx: Float, ht: Float, hd: Float, female: Boolean) {
        val fw = hd * (if (female) 0.425f else 0.455f)
        val faceTop = ht + hd * 0.05f
        val chinY = ht + hd * 0.99f
        val cheekY = ht + hd * 0.50f
        val eyeY = ht + hd * 0.53f
        val browY = eyeY - hd * 0.145f
        val noseY = ht + hd * 0.695f
        val mouthY = ht + hd * 0.805f
        val eyeDX = hd * 0.175f
        val sk = skin

        p.style = Paint.Style.FILL

        // ears
        p.color = darken(sk, 0.93f)
        for (sgn in intArrayOf(-1, 1)) {
            c.drawOval(
                cx + sgn * fw - hd * 0.035f, eyeY - hd * 0.02f,
                cx + sgn * fw + hd * 0.035f, eyeY + hd * 0.13f, p
            )
        }

        // face
        p.color = sk
        pa.reset()
        pa.moveTo(cx - fw, cheekY)
        pa.quadTo(cx - fw * 1.02f, faceTop, cx, faceTop)
        pa.quadTo(cx + fw * 1.02f, faceTop, cx + fw, cheekY)
        if (female) {
            pa.quadTo(cx + fw * 0.95f, ht + hd * 0.80f, cx, chinY)
            pa.quadTo(cx - fw * 0.95f, ht + hd * 0.80f, cx - fw, cheekY)
        } else {
            pa.quadTo(cx + fw * 1.02f, ht + hd * 0.84f, cx + fw * 0.42f, chinY - hd * 0.02f)
            pa.quadTo(cx, chinY + hd * 0.03f, cx - fw * 0.42f, chinY - hd * 0.02f)
            pa.quadTo(cx - fw * 1.02f, ht + hd * 0.84f, cx - fw, cheekY)
        }
        pa.close()
        c.drawPath(pa, p)

        c.save()
        c.clipPath(pa)

        // soft jaw shade
        p.color = withAlpha(darken(sk, 0.88f), 110)
        c.drawOval(cx - fw * 1.4f, ht + hd * 0.86f, cx + fw * 1.4f, ht + hd * 1.30f, p)

        // blush
        if (female) {
            p.color = Color.argb(60, 228, 120, 130)
            c.drawCircle(cx - hd * 0.275f, ht + hd * 0.66f, hd * 0.085f, p)
            c.drawCircle(cx + hd * 0.275f, ht + hd * 0.66f, hd * 0.085f, p)
        }
        c.restore()

        // eyebrows
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = hd * (if (female) 0.021f else 0.032f)
        p.color = if (female) 0xFF3A2A22.toInt() else 0xFF2A1E18.toInt()
        for (sgn in intArrayOf(-1, 1)) {
            pa.reset()
            pa.moveTo(cx + sgn * (eyeDX - hd * 0.085f), browY + hd * 0.022f)
            pa.quadTo(
                cx + sgn * eyeDX, browY - hd * (if (female) 0.030f else 0.018f),
                cx + sgn * (eyeDX + hd * 0.085f), browY + hd * 0.012f
            )
            c.drawPath(pa, p)
        }
        p.style = Paint.Style.FILL

        val open = (1f - blink.coerceIn(0f, 1f)).coerceAtLeast(0.05f)
        drawEye(c, cx - eyeDX, eyeY, hd, female, open, -1)
        drawEye(c, cx + eyeDX, eyeY, hd, female, open, 1)

        // nose
        p.style = Paint.Style.STROKE
        p.strokeWidth = hd * 0.016f
        p.color = withAlpha(darken(sk, 0.78f), 170)
        pa.reset()
        pa.moveTo(cx - hd * 0.018f, noseY - hd * 0.055f)
        pa.quadTo(cx - hd * 0.040f, noseY, cx + hd * 0.012f, noseY)
        c.drawPath(pa, p)
        p.style = Paint.Style.FILL

        drawLips(c, cx, mouthY, hd, female)

        drawHairCrown(c, cx, ht, hd, female)
    }

    private fun drawEye(
        c: Canvas, ex: Float, ey: Float, hd: Float,
        female: Boolean, open: Float, sgn: Int
    ) {
        val w = hd * (if (female) 0.090f else 0.082f)
        val h = hd * (if (female) 0.062f else 0.052f)

        c.save()
        c.scale(1f, open, ex, ey)

        p.style = Paint.Style.FILL
        p.color = 0xFFFCFBFA.toInt()
        pa.reset()
        pa.moveTo(ex - w, ey + h * 0.10f)
        pa.quadTo(ex - w * 0.15f, ey - h * 1.45f, ex + w, ey - h * 0.10f)
        pa.quadTo(ex + w * 0.10f, ey + h * 1.15f, ex - w, ey + h * 0.10f)
        pa.close()
        c.drawPath(pa, p)

        c.save()
        c.clipPath(pa)
        p.color = 0xFF4A2E1C.toInt()
        c.drawCircle(ex, ey - h * 0.12f, w * 0.56f, p)
        p.color = 0xFF1A120D.toInt()
        c.drawCircle(ex, ey - h * 0.12f, w * 0.27f, p)
        p.color = 0xFFFFFFFF.toInt()
        c.drawCircle(ex + w * 0.20f, ey - h * 0.52f, w * 0.17f, p)
        c.drawCircle(ex - w * 0.26f, ey + h * 0.18f, w * 0.09f, p)
        c.restore()

        // upper lash line
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = hd * (if (female) 0.024f else 0.016f)
        p.color = 0xFF1C1310.toInt()
        pa.reset()
        pa.moveTo(ex - w, ey + h * 0.06f)
        pa.quadTo(ex - w * 0.15f, ey - h * 1.55f, ex + w, ey - h * 0.14f)
        c.drawPath(pa, p)

        if (female) {
            p.strokeWidth = hd * 0.014f
            for (k in 0..2) {
                val t = 0.70f + k * 0.12f
                val lx = ex - w + 2f * w * t
                val ly = ey - h * (1.0f - 0.25f * k)
                c.drawLine(lx, ly, lx + sgn * w * 0.30f, ly - h * 0.55f, p)
            }
            p.strokeWidth = hd * 0.010f
            p.color = withAlpha(0xFF2A1D18.toInt(), 150)
            pa.reset()
            pa.moveTo(ex - w * 0.75f, ey + h * 0.62f)
            pa.quadTo(ex, ey + h * 1.05f, ex + w * 0.80f, ey + h * 0.38f)
            c.drawPath(pa, p)
        }

        p.style = Paint.Style.FILL
        c.restore()
    }

    private fun drawLips(c: Canvas, cx: Float, my: Float, hd: Float, female: Boolean) {
        val lw = hd * (if (female) 0.105f else 0.115f)
        val openPx = mouth * hd * 0.085f
        val lipCol = if (female) 0xFFCE5E70.toInt() else darken(skin, 0.74f)

        p.style = Paint.Style.FILL

        // mouth interior
        if (openPx > 0.6f) {
            p.color = 0xFF3A171C.toInt()
            pa.reset()
            pa.moveTo(cx - lw * 0.86f, my)
            pa.quadTo(cx, my - hd * 0.012f, cx + lw * 0.86f, my)
            pa.quadTo(cx, my + openPx * 1.25f, cx - lw * 0.86f, my)
            pa.close()
            c.drawPath(pa, p)
            // teeth
            p.color = 0xFFF6F1EC.toInt()
            pa.reset()
            pa.moveTo(cx - lw * 0.70f, my + hd * 0.002f)
            pa.quadTo(cx, my - hd * 0.006f, cx + lw * 0.70f, my + hd * 0.002f)
            pa.quadTo(cx, my + openPx * 0.38f, cx - lw * 0.70f, my + hd * 0.002f)
            pa.close()
            c.drawPath(pa, p)
        }

        // upper lip
        p.color = lipCol
        pa.reset()
        pa.moveTo(cx - lw, my)
        pa.quadTo(cx - lw * 0.55f, my - hd * 0.042f, cx - hd * 0.012f, my - hd * 0.012f)
        pa.quadTo(cx, my - hd * 0.028f, cx + hd * 0.012f, my - hd * 0.012f)
        pa.quadTo(cx + lw * 0.55f, my - hd * 0.042f, cx + lw, my)
        pa.quadTo(cx, my + hd * 0.006f, cx - lw, my)
        pa.close()
        c.drawPath(pa, p)

        // lower lip
        pa.reset()
        pa.moveTo(cx - lw * 0.92f, my + openPx)
        pa.quadTo(cx, my + openPx + hd * 0.062f, cx + lw * 0.92f, my + openPx)
        pa.quadTo(cx, my + openPx - hd * 0.012f, cx - lw * 0.92f, my + openPx)
        pa.close()
        c.drawPath(pa, p)

        if (female) {
            p.color = withAlpha(0xFFFFFFFF.toInt(), 90)
            c.drawOval(
                cx - lw * 0.30f, my + openPx + hd * 0.012f,
                cx + lw * 0.22f, my + openPx + hd * 0.032f, p
            )
        }
    }

    private fun drawHairCrown(c: Canvas, cx: Float, ht: Float, hd: Float, female: Boolean) {
        p.style = Paint.Style.FILL
        p.color = hairDark
        pa.reset()
        if (female) {
            pa.moveTo(cx - hd * 0.50f, ht + hd * 0.46f)
            pa.quadTo(cx - hd * 0.54f, ht - hd * 0.08f, cx, ht - hd * 0.07f)
            pa.quadTo(cx + hd * 0.54f, ht - hd * 0.08f, cx + hd * 0.50f, ht + hd * 0.46f)
            pa.quadTo(cx + hd * 0.44f, ht + hd * 0.16f, cx + hd * 0.08f, ht + hd * 0.19f)
            pa.quadTo(cx - hd * 0.06f, ht + hd * 0.10f, cx - hd * 0.20f, ht + hd * 0.22f)
            pa.quadTo(cx - hd * 0.40f, ht + hd * 0.26f, cx - hd * 0.50f, ht + hd * 0.46f)
        } else {
            pa.moveTo(cx - hd * 0.48f, ht + hd * 0.42f)
            pa.quadTo(cx - hd * 0.50f, ht - hd * 0.02f, cx, ht - hd * 0.015f)
            pa.quadTo(cx + hd * 0.50f, ht - hd * 0.02f, cx + hd * 0.48f, ht + hd * 0.42f)
            pa.quadTo(cx + hd * 0.42f, ht + hd * 0.18f, cx + hd * 0.06f, ht + hd * 0.23f)
            pa.quadTo(cx - hd * 0.24f, ht + hd * 0.27f, cx - hd * 0.48f, ht + hd * 0.42f)
        }
        pa.close()
        c.drawPath(pa, p)

        p.color = withAlpha(hairLight, 110)
        pa.reset()
        pa.moveTo(cx - hd * 0.34f, ht + hd * 0.06f)
        pa.quadTo(cx - hd * 0.12f, ht - hd * 0.03f, cx + hd * 0.10f, ht + hd * 0.02f)
        pa.quadTo(cx - hd * 0.10f, ht + hd * 0.08f, cx - hd * 0.34f, ht + hd * 0.06f)
        pa.close()
        c.drawPath(pa, p)
    }

    // ---------------------------------------------------------------- arms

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

    private fun drawArms(c: Canvas, cx: Float, top: Float, H: Float, female: Boolean) {
        val shoulderY = top + H * (if (female) 0.450f else 0.455f)
        val sh = H * (if (female) 0.152f else 0.190f)
        val armLen = H * (if (female) 0.265f else 0.275f)
        val upper = armLen * 0.52f
        val fore = armLen * 0.48f
        val rUp = if (female) H * 0.030f else H * 0.036f
        val rEl = if (female) H * 0.024f else H * 0.029f
        val rWr = if (female) H * 0.019f else H * 0.023f
        val wob = sin(gOsc).toFloat() * gestureOsc()

        for (sgn in intArrayOf(1, -1)) {
            val useG = gW > 0.01f && (gBoth || sgn == gSide)
            var aOut = -sin(phase).toFloat() * (if (female) 0.42f else 0.48f)
            var bend = 0.24f
            if (useG) {
                val ga = gestureA() + wob
                aOut = aOut * (1f - gW) + ga * gW
                bend = bend * (1f - gW) + gestureBend() * gW
            }
            val sx = cx + sgn * sh * 0.88f
            val sy = shoulderY + H * 0.03f
            val a1 = (aOut * sgn).toDouble()
            val ex = sx + sin(a1).toFloat() * upper
            val ey = sy + cos(a1).toFloat() * upper
            val a2 = ((aOut + bend) * sgn).toDouble()
            val hx = ex + sin(a2).toFloat() * fore
            val hy = ey + cos(a2).toFloat() * fore

            p.style = Paint.Style.FILL
            // sleeve
            p.color = darken(bodyColor, if (female) 0.94f else 0.92f)
            capsule(c, sx, sy, ex, ey, rUp, rEl)
            // cuff
            p.color = lighten(bodyColor, 0.3f)
            c.drawCircle(ex, ey, rEl * 0.96f, p)
            // forearm
            p.color = darken(skin, 0.96f)
            capsule(c, ex, ey, hx, hy, rEl * 0.84f, rWr)
            // hand
            p.color = skin
            c.drawCircle(hx, hy, rWr * 1.35f, p)
            if (female) {
                p.color = 0xFFE8C06A.toInt()
                c.drawCircle(ex + (hx - ex) * 0.82f, ey + (hy - ey) * 0.82f, rWr * 0.42f, p)
            }
        }
    }

    // -------------------------------------------------------------- bubble

    private fun drawBubble(c: Canvas, cx: Float, top: Float, H: Float) {
        val txt = label ?: return
        tp.isFakeBoldText = true
        tp.textSize = H * 0.128f
        val tw = tp.measureText(txt)
        val padH = H * 0.07f
        val padV = H * 0.05f
        var bw = tw + padH * 2
        val bh = tp.textSize + padV * 2
        val hairPad = if (style == 1) H * 0.055f else H * 0.02f
        if (bw > width - H * 0.1f) bw = width - H * 0.1f
        var bcx = cx
        val minC = bw / 2f + H * 0.04f
        val maxC = width - bw / 2f - H * 0.04f
        if (maxC > minC) bcx = bcx.coerceIn(minC, maxC)
        val bb = top - H * 0.05f - hairPad
        dstR.set(bcx - bw / 2f, bb - bh, bcx + bw / 2f, bb)

        p.style = Paint.Style.FILL
        p.color = 0xE6101418.toInt()
        c.drawRoundRect(dstR, bh * 0.45f, bh * 0.45f, p)
        p.color = 0x33FFFFFF
        p.style = Paint.Style.STROKE
        p.strokeWidth = H * 0.008f
        c.drawRoundRect(dstR, bh * 0.45f, bh * 0.45f, p)
        p.style = Paint.Style.FILL

        tp.color = Color.WHITE
        c.drawText(txt, bcx, bb - padV - tp.descent() * 0.6f, tp)
    }

    // --------------------------------------------------------------- colour

    private fun darken(col: Int, f: Float): Int {
        return Color.argb(
            Color.alpha(col),
            (Color.red(col) * f).toInt().coerceIn(0, 255),
            (Color.green(col) * f).toInt().coerceIn(0, 255),
            (Color.blue(col) * f).toInt().coerceIn(0, 255)
        )
    }

    private fun lighten(col: Int, f: Float): Int {
        return Color.argb(
            Color.alpha(col),
            (Color.red(col) + (255 - Color.red(col)) * f).toInt().coerceIn(0, 255),
            (Color.green(col) + (255 - Color.green(col)) * f).toInt().coerceIn(0, 255),
            (Color.blue(col) + (255 - Color.blue(col)) * f).toInt().coerceIn(0, 255)
        )
    }

    private fun withAlpha(col: Int, a: Int): Int =
        Color.argb(a, Color.red(col), Color.green(col), Color.blue(col))
}
