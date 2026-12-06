package com.ashif.calleravatar

import android.graphics.Bitmap
import android.graphics.Color
import org.json.JSONObject
import kotlin.math.abs

class Rig {
    var top = 0.02f
    var bottom = 0.98f
    var left = 0.2f
    var right = 0.8f
    var cx = 0.5f
    var neck = 0.16f
    var shoulder = 0.19f
    var waist = 0.45f
    var crotch = 0.52f
    var knee = 0.72f
    var ankle = 0.94f
    var mouth = 0.12f
    var eye = 0.08f
    var torsoL = 0.38f
    var torsoR = 0.62f
    var tpose = false
    var armY = 0.24f
    var elbowL = 0.30f
    var elbowR = 0.70f
    var wristL = 0.22f
    var wristR = 0.78f
    var elbowY = 0.36f
    var wristY = 0.47f

    fun toJson(): JSONObject {
        val o = JSONObject()
        o.put("top", top.toDouble()); o.put("bottom", bottom.toDouble())
        o.put("left", left.toDouble()); o.put("right", right.toDouble())
        o.put("cx", cx.toDouble()); o.put("neck", neck.toDouble())
        o.put("shoulder", shoulder.toDouble()); o.put("waist", waist.toDouble())
        o.put("crotch", crotch.toDouble()); o.put("knee", knee.toDouble())
        o.put("ankle", ankle.toDouble()); o.put("mouth", mouth.toDouble())
        o.put("eye", eye.toDouble()); o.put("torsoL", torsoL.toDouble())
        o.put("torsoR", torsoR.toDouble()); o.put("tpose", tpose)
        o.put("armY", armY.toDouble()); o.put("elbowL", elbowL.toDouble())
        o.put("elbowR", elbowR.toDouble()); o.put("wristL", wristL.toDouble())
        o.put("wristR", wristR.toDouble()); o.put("elbowY", elbowY.toDouble())
        o.put("wristY", wristY.toDouble())
        return o
    }

    companion object {
        fun fromJson(s: String?): Rig? {
            if (s.isNullOrBlank()) return null
            return try {
                val o = JSONObject(s)
                val r = Rig()
                r.top = o.optDouble("top", 0.02).toFloat()
                r.bottom = o.optDouble("bottom", 0.98).toFloat()
                r.left = o.optDouble("left", 0.2).toFloat()
                r.right = o.optDouble("right", 0.8).toFloat()
                r.cx = o.optDouble("cx", 0.5).toFloat()
                r.neck = o.optDouble("neck", 0.16).toFloat()
                r.shoulder = o.optDouble("shoulder", 0.19).toFloat()
                r.waist = o.optDouble("waist", 0.45).toFloat()
                r.crotch = o.optDouble("crotch", 0.52).toFloat()
                r.knee = o.optDouble("knee", 0.72).toFloat()
                r.ankle = o.optDouble("ankle", 0.94).toFloat()
                r.mouth = o.optDouble("mouth", 0.12).toFloat()
                r.eye = o.optDouble("eye", 0.08).toFloat()
                r.torsoL = o.optDouble("torsoL", 0.38).toFloat()
                r.torsoR = o.optDouble("torsoR", 0.62).toFloat()
                r.tpose = o.optBoolean("tpose", false)
                r.armY = o.optDouble("armY", 0.24).toFloat()
                r.elbowL = o.optDouble("elbowL", 0.30).toFloat()
                r.elbowR = o.optDouble("elbowR", 0.70).toFloat()
                r.wristL = o.optDouble("wristL", 0.22).toFloat()
                r.wristR = o.optDouble("wristR", 0.78).toFloat()
                r.elbowY = o.optDouble("elbowY", 0.36).toFloat()
                r.wristY = o.optDouble("wristY", 0.47).toFloat()
                r
            } catch (e: Exception) {
                null
            }
        }
    }
}

object AutoRig {

    private const val WH = 240

    fun detect(src: Bitmap): Rig {
        val r = Rig()
        try {
            val sh = WH
            val sw = (src.width.toFloat() / src.height * sh).toInt().coerceAtLeast(8)
            val small = Bitmap.createScaledBitmap(src, sw, sh, true)
            val px = IntArray(sw * sh)
            small.getPixels(px, 0, sw, 0, 0, sw, sh)

            val mask = buildMask(px, sw, sh)
            dropBanner(mask, sw, sh)
            keepLargest(mask, sw, sh)

            var top = -1
            var bot = -1
            var left = sw
            var right = -1
            val wid = IntArray(sh)
            for (y in 0 until sh) {
                var c = 0
                var l = -1
                var rr = -1
                for (x in 0 until sw) if (mask[y * sw + x]) {
                    c++
                    if (l < 0) l = x
                    rr = x
                }
                wid[y] = c
                if (c > 0) {
                    if (top < 0) top = y
                    bot = y
                    if (l < left) left = l
                    if (rr > right) right = rr
                }
            }
            if (top < 0 || bot <= top) return r
            val H = (bot - top + 1).toFloat()

            // neck = narrowest row in the upper part of the figure
            var neck = top + (H * 0.16f).toInt()
            var best = Int.MAX_VALUE
            val lo = top + (H * 0.07f).toInt()
            val hi = top + (H * 0.34f).toInt()
            for (y in lo until hi) {
                if (wid[y] in 1 until best) {
                    best = wid[y]; neck = y
                }
            }
            val headH = (neck - top).coerceAtLeast(4)

            var shoulder = neck + (headH * 0.14f).toInt().coerceAtLeast(1)
            val nw = wid[neck].coerceAtLeast(1)
            var y = neck + 1
            val lim = (neck + headH * 0.8f).toInt().coerceAtMost(bot)
            while (y < lim) {
                if (wid[y] > nw * 1.8f) {
                    shoulder = y; break
                }
                y++
            }

            fun f(v: Float) = top + (H * v).toInt()
            val crotch = f(0.515f)
            val waist = f(0.445f)
            val knee = f(0.720f)
            val ankle = f(0.940f)

            var cl = left
            var cr = right
            run {
                var l = -1
                var rr = -1
                val yy = f(0.495f).coerceIn(0, sh - 1)
                for (x in 0 until sw) if (mask[yy * sw + x]) {
                    if (l < 0) l = x; rr = x
                }
                if (l >= 0) { cl = l; cr = rr }
            }
            val cxp = (cl + cr) / 2

            val (wl, wr) = widestRunAt(mask, sw, waist.coerceIn(0, sh - 1), cxp)
            val torsoW = (wr - wl).coerceAtLeast(4)

            val probe = (shoulder + headH * 0.35f).toInt().coerceIn(0, sh - 1)
            var pl = -1
            var pr = -1
            for (x in 0 until sw) if (mask[probe * sw + x]) {
                if (pl < 0) pl = x; pr = x
            }
            val span = if (pl >= 0) pr - pl else 0
            val tpose = span > torsoW * 2.2f

            val (sl, sr) = widestRunAt(
                mask, sw, (shoulder + headH * 0.12f).toInt().coerceIn(0, sh - 1), cxp
            )

            r.top = top / sh.toFloat()
            r.bottom = bot / sh.toFloat()
            r.left = left / sw.toFloat()
            r.right = right / sw.toFloat()
            r.cx = cxp / sw.toFloat()
            r.neck = neck / sh.toFloat()
            r.shoulder = shoulder / sh.toFloat()
            r.waist = waist / sh.toFloat()
            r.crotch = crotch / sh.toFloat()
            r.knee = knee / sh.toFloat()
            r.ankle = ankle / sh.toFloat()
            r.mouth = (top + headH * 0.74f) / sh
            r.eye = (top + headH * 0.52f) / sh
            r.torsoL = sl / sw.toFloat()
            r.torsoR = sr / sw.toFloat()
            r.tpose = tpose

            if (tpose) {
                val ay = (shoulder + headH * 0.35f).toInt().coerceIn(0, sh - 1)
                var aL = sl
                var aR = sr
                for (x in 0 until sw) if (mask[ay * sw + x]) {
                    if (x < aL) aL = x
                    if (x > aR) aR = x
                }
                r.armY = ay / sh.toFloat()
                r.elbowL = (sl - (sl - aL) * 0.50f) / sw
                r.elbowR = (sr + (aR - sr) * 0.50f) / sw
                r.wristL = (aL + (sl - aL) * 0.14f) / sw
                r.wristR = (aR - (aR - sr) * 0.14f) / sw
            } else {
                r.elbowY = (top + H * 0.360f) / sh
                r.wristY = (top + H * 0.475f) / sh
            }
        } catch (e: Exception) {
        }
        return r
    }

    private fun widestRunAt(mask: BooleanArray, sw: Int, y: Int, cx: Int): Pair<Int, Int> {
        var bl = -1
        var br = -1
        var x = 0
        var cl = -1
        while (x < sw) {
            val on = mask[y * sw + x]
            if (on && cl < 0) cl = x
            if ((!on || x == sw - 1) && cl >= 0) {
                val cr = if (on) x else x - 1
                val containsCx = cx in cl..cr
                val better = (containsCx && (bl < 0 || !(cx in bl..br))) ||
                        (bl < 0) || (cr - cl > br - bl && !(cx in bl..br))
                if (better) { bl = cl; br = cr }
                cl = -1
            }
            x++
        }
        if (bl < 0) return Pair(0, sw - 1)
        return Pair(bl, br)
    }

    private fun buildMask(px: IntArray, sw: Int, sh: Int): BooleanArray {
        val n = sw * sh
        val mask = BooleanArray(n)
        var minA = 255
        for (i in 0 until n) {
            val a = (px[i] ushr 24) and 0xFF
            if (a < minA) minA = a
        }
        if (minA < 250) {
            for (i in 0 until n) mask[i] = ((px[i] ushr 24) and 0xFF) > 128
            return mask
        }
        val c0 = px[0]
        val r0 = Color.red(c0)
        val g0 = Color.green(c0)
        val b0 = Color.blue(c0)
        val bg = BooleanArray(n)
        val stack = IntArray(n)
        var sp = 0
        fun push(i: Int) {
            if (i in 0 until n && !bg[i]) {
                val c = px[i]
                val d = abs(Color.red(c) - r0) + abs(Color.green(c) - g0) + abs(Color.blue(c) - b0)
                if (d < 60) { bg[i] = true; stack[sp++] = i }
            }
        }
        for (x in 0 until sw) { push(x); push((sh - 1) * sw + x) }
        for (y in 0 until sh) { push(y * sw); push(y * sw + sw - 1) }
        while (sp > 0) {
            val i = stack[--sp]
            val x = i % sw
            val y = i / sw
            if (x > 0) push(i - 1)
            if (x < sw - 1) push(i + 1)
            if (y > 0) push(i - sw)
            if (y < sh - 1) push(i + sw)
        }
        for (i in 0 until n) mask[i] = !bg[i]
        return mask
    }

    private fun dropBanner(mask: BooleanArray, sw: Int, sh: Int) {
        val l = IntArray(sh) { -1 }
        val rr = IntArray(sh) { -1 }
        for (y in 0 until sh) {
            for (x in 0 until sw) if (mask[y * sw + x]) {
                if (l[y] < 0) l[y] = x
                rr[y] = x
            }
        }
        var y = sh / 2
        while (y < sh) {
            if (l[y] < 0 || (rr[y] - l[y]) < sw * 0.25f) { y++; continue }
            var z = y
            while (z + 1 < sh && l[z + 1] >= 0 &&
                abs(l[z + 1] - l[y]) <= 2 && abs(rr[z + 1] - rr[y]) <= 2
            ) z++
            if (z - y >= 5) {
                for (q in y..z) for (x in 0 until sw) mask[q * sw + x] = false
                y = z + 1
            } else y++
        }
    }

    private fun keepLargest(mask: BooleanArray, sw: Int, sh: Int) {
        val n = sw * sh
        val lab = IntArray(n)
        val stack = IntArray(n)
        var cur = 0
        var bestLab = 0
        var bestSize = 0
        for (s in 0 until n) {
            if (!mask[s] || lab[s] != 0) continue
            cur++
            var sp = 0
            stack[sp++] = s
            lab[s] = cur
            var size = 0
            while (sp > 0) {
                val i = stack[--sp]
                size++
                val x = i % sw
                val y = i / sw
                if (x > 0 && mask[i - 1] && lab[i - 1] == 0) { lab[i - 1] = cur; stack[sp++] = i - 1 }
                if (x < sw - 1 && mask[i + 1] && lab[i + 1] == 0) { lab[i + 1] = cur; stack[sp++] = i + 1 }
                if (y > 0 && mask[i - sw] && lab[i - sw] == 0) { lab[i - sw] = cur; stack[sp++] = i - sw }
                if (y < sh - 1 && mask[i + sw] && lab[i + sw] == 0) { lab[i + sw] = cur; stack[sp++] = i + sw }
            }
            if (size > bestSize) { bestSize = size; bestLab = cur }
        }
        if (bestLab == 0) return
        for (i in 0 until n) if (lab[i] != bestLab) mask[i] = false
    }

    fun cutout(src: Bitmap): Bitmap {
        return try {
            val sw = src.width
            val sh = src.height
            val px = IntArray(sw * sh)
            src.getPixels(px, 0, sw, 0, 0, sw, sh)
            var minA = 255
            for (p in px) {
                val a = (p ushr 24) and 0xFF
                if (a < minA) minA = a
            }
            if (minA < 250) return src
            val c0 = px[0]
            val r0 = Color.red(c0)
            val g0 = Color.green(c0)
            val b0 = Color.blue(c0)
            val n = sw * sh
            val bg = BooleanArray(n)
            val stack = IntArray(n)
            var sp = 0
            fun push(i: Int) {
                if (i in 0 until n && !bg[i]) {
                    val c = px[i]
                    val d = abs(Color.red(c) - r0) + abs(Color.green(c) - g0) +
                            abs(Color.blue(c) - b0)
                    if (d < 70) { bg[i] = true; stack[sp++] = i }
                }
            }
            for (x in 0 until sw) { push(x); push((sh - 1) * sw + x) }
            for (y in 0 until sh) { push(y * sw); push(y * sw + sw - 1) }
            while (sp > 0) {
                val i = stack[--sp]
                val x = i % sw
                val y = i / sw
                if (x > 0) push(i - 1)
                if (x < sw - 1) push(i + 1)
                if (y > 0) push(i - sw)
                if (y < sh - 1) push(i + sw)
            }
            for (i in 0 until n) if (bg[i]) px[i] = 0
            val out = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888)
            out.setPixels(px, 0, sw, 0, 0, sw, sh)
            out
        } catch (e: Exception) {
            src
        }
    }
}
