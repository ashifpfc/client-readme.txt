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

class AvatarOverlay(private val ctx: Context) {

    private val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var view: AvatarView? = null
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
        hide()

        val dm = ctx.resources.displayMetrics
        val sizeDp = Prefs.getInt(ctx, Prefs.SIZE, 140).toFloat()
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

        val v = AvatarView(ctx)
        v.charH = charH
        v.speedPx = Util.dp(ctx, speed)
        v.bodyColor = Prefs.bodyColor(ctx)
        v.showBubble = Prefs.getBool(ctx, Prefs.BUBBLE, true)
        v.talking = talking
        v.standStill = standStill
        v.applyPerson(ctx, person, fallback)
        v.refreshSkin()

        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (!posMode) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE

        val params = WindowManager.LayoutParams(w, h, overlayType(), flags, PixelFormat.TRANSLUCENT)
        params.gravity = Gravity.BOTTOM or Gravity.START
        params.x = (dm.widthPixels * leftPct / 100f).toInt()
        params.y = (dm.heightPixels * bottomPct / 100f).toInt()

        if (posMode) attachDrag(v, params, dm.widthPixels, dm.heightPixels)

        try {
            wm.addView(v, params)
            view = v
            lp = params
        } catch (e: Exception) {
            view = null
            lp = null
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDrag(v: View, params: WindowManager.LayoutParams, sw: Int, sh: Int) {
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        v.setOnTouchListener { _, ev ->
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
        view?.talking = t
    }

    fun setPositionMode(on: Boolean) {
        posMode = on
    }

    fun positionMode(): Boolean = posMode

    fun hide() {
        val v = view
        if (v != null) {
            try {
                wm.removeView(v)
            } catch (e: Exception) {
            }
        }
        view = null
        lp = null
    }
}
