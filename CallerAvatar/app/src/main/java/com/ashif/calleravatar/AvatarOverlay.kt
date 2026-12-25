package com.ashif.calleravatar

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout

class AvatarOverlay(private val ctx: Context) {

    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var view: FrameLayout? = null
    private var flat: AvatarView? = null
    private var real: Avatar3DView? = null
    private var bar: ControlBar? = null
    private var talkingNow = false
    private var leaving = false
    private var shownKey = ""
    private var lp: WindowManager.LayoutParams? = null
    private var posMode = false

    fun canDraw(): Boolean = Settings.canDrawOverlays(ctx)

    fun isShowing(): Boolean = view != null

    private fun overlayType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
    }

    @SuppressLint("ClickableViewAccessibility")
    fun show(person: Person?, fallback: String?, talking: Boolean, standStill: Boolean = false) {
        if (!canDraw()) return
        // the phone can report the same call more than once; do not restart the entry
        val key = (person?.toJson()?.toString() ?: "") + "|" + fallback + "|" + standStill + "|" + posMode
        if (view != null && !leaving && key == shownKey) {
            setTalking(talking)
            return
        }
        hide()
        shownKey = key

        val dm = ctx.resources.displayMetrics
        val sizeDp = Prefs.getInt(ctx, Prefs.SIZE, 180).toFloat()
        val charH = Util.dp(ctx, sizeDp)
        val widthPct = Prefs.getInt(ctx, Prefs.WIDTH, 62)
        val leftPct = Prefs.getInt(ctx, Prefs.LEFT, 3)
        val bottomPct = Prefs.getInt(ctx, Prefs.BOTTOM, 26)
        val speed = Prefs.getInt(ctx, Prefs.SPEED, 45).toFloat()

        var w = (dm.widthPixels * widthPct / 100f).toInt()
        val minW = (charH * 1.3f).toInt()
        if (w < minW) w = minW
        if (w > dm.widthPixels) w = dm.widthPixels
        val h = (charH * 1.55f).toInt()
        // the show uses the whole width of the screen
        val party = !standStill && !posMode && Prefs.getBool(ctx, Prefs.SHOW, true) &&
                (person == null || person.body == 2)
        if (party) w = dm.widthPixels

        talkingNow = talking
        val v = FrameLayout(ctx)
        val bubble = Prefs.getBool(ctx, Prefs.BUBBLE, true)

        fun addFlat() {
            val a = AvatarView(ctx)
            a.charH = charH
            a.speedPx = Util.dp(ctx, speed)
            a.bodyColor = Prefs.bodyColor(ctx)
            a.showBubble = bubble
            a.talking = talkingNow
            a.standStill = standStill
            a.applyPerson(ctx, person, fallback)
            a.refreshSkin()
            v.addView(a, FrameLayout.LayoutParams(-1, -1))
            flat = a
        }

        if (person == null || person.body == 2) {
            val r = Avatar3DView(ctx)
            r.passTouches = posMode
            // the simple figure takes over if this phone cannot run 3D
            r.onFail = {
                v.removeView(r)
                real = null
                if (view === v) addFlat()
            }
            v.addView(r, FrameLayout.LayoutParams(-1, -1))
            real = r
            val name = if (person != null && person.name.isNotBlank()) person.name else fallback
            val label = if (standStill && posMode) fallback else name
            r.show(person, if (bubble) label else null, talking, standStill, speed.toInt(), charH / h,
                if (party) AutoLook.firstScene(ctx) else null)
            if (real == null) addFlat()
        } else {
            addFlat()
        }

        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        if (!posMode) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE

        val params = WindowManager.LayoutParams(w, h, overlayType(), flags, PixelFormat.TRANSLUCENT)
        params.gravity = Gravity.BOTTOM or Gravity.START
        params.x = if (party) 0 else (dm.widthPixels * leftPct / 100f).toInt()
        params.y = (dm.heightPixels * bottomPct / 100f).toInt()

        if (posMode) attachDrag(real ?: v, v, params, dm.widthPixels, dm.heightPixels)

        try {
            wm.addView(v, params)
            view = v
            lp = params
            if (!standStill && !posMode && Prefs.getBool(ctx, Prefs.CONTROLS, true)) addBar(params, h)
        } catch (e: Exception) {
            real?.release()
            real = null
            flat = null
            view = null
            lp = null
        }
    }

    /** Its own small window: only the buttons take touches, the rest of the call screen stays free. */
    private fun addBar(at: WindowManager.LayoutParams, h: Int) {
        val b = ControlBar(ctx, real != null)
        b.onPause = { real?.setPaused(it) }
        b.onNext = { real?.nextScene() }
        b.onHide = { off ->
            real?.setHidden(off)
            flat?.visibility = if (off) View.INVISIBLE else View.VISIBLE
        }
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        )
        p.gravity = Gravity.BOTTOM or Gravity.END
        p.x = Util.dp(ctx, 8f).toInt()
        p.y = at.y + h
        try {
            wm.addView(b, p)
            bar = b
        } catch (e: Exception) {
            bar = null
        }
    }

    private fun dropBar() {
        val b = bar ?: return
        bar = null
        try {
            wm.removeView(b)
        } catch (e: Exception) {
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDrag(touch: View, v: View, params: WindowManager.LayoutParams, sw: Int, sh: Int) {
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        touch.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    startX = params.x
                    startY = params.y
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = (startX + (ev.rawX - downX)).toInt().coerceIn(0, sw - params.width)
                    params.y = (startY - (ev.rawY - downY)).toInt().coerceIn(0, sh - params.height)
                    try {
                        wm.updateViewLayout(v, params)
                    } catch (e: Exception) {
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    Prefs.setInt(ctx, Prefs.LEFT, (params.x * 100f / sw).toInt().coerceIn(0, 95))
                    Prefs.setInt(ctx, Prefs.BOTTOM, (params.y * 100f / sh).toInt().coerceIn(0, 90))
                    true
                }
                else -> false
            }
        }
    }

    fun setTalking(t: Boolean) {
        talkingNow = t
        flat?.talking = t
        real?.setTalking(t)
    }

    /** The call is over: say goodbye first, then disappear. */
    fun leave() {
        val r = real
        if (view == null || leaving) return
        if (r == null) {
            hide()
            return
        }
        leaving = true
        dropBar()
        // hidden by the user: no goodbye on the screen either
        if (r.visibility != View.VISIBLE) {
            hide()
            return
        }
        val v = view
        r.leave { if (view === v) hide() }
    }

    fun setPositionMode(on: Boolean) {
        posMode = on
    }

    fun positionMode(): Boolean = posMode

    fun hide() {
        leaving = false
        shownKey = ""
        dropBar()
        val v = view
        if (v != null) {
            try {
                wm.removeView(v)
            } catch (e: Exception) {
            }
        }
        real?.release()
        real = null
        flat = null
        view = null
        lp = null
    }
}
