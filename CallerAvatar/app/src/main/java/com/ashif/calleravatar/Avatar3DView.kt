package com.ashif.calleravatar

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.webkit.WebViewAssetLoader

/** Everything the 3D engine can show. */
object Look {
    val WOMEN = arrayOf("f1" to "Aisha", "f2" to "Zara", "f3" to "Meera", "f4" to "Sara", "f5" to "Noor", "f6" to "Priya")
    val MEN = arrayOf("m1" to "Arman", "m2" to "Kabir", "m3" to "Omar", "m4" to "Rohan", "m5" to "Zaid", "m6" to "Vikram")
    val WOMEN_WEAR = arrayOf(
        "w1" to "Lehenga and payal", "w2" to "Anarkali", "w3" to "T-shirt and jeans",
        "w4" to "Office suit", "w5" to "Floral dress", "w6" to "Blouse and trousers"
    )
    val MEN_WEAR = arrayOf(
        "t1" to "Shirt and jeans", "t2" to "Jacket and jeans", "t3" to "T-shirt and jeans",
        "t4" to "Thobe", "t5" to "Dinner suit", "t6" to "Kurta pajama"
    )
    val WEAR_COLORS = arrayOf(
        "" to "Original", "#b3122e" to "Red", "#c2417c" to "Pink", "#6a1f86" to "Purple",
        "#1d4fa8" to "Blue", "#0c6f6a" to "Teal", "#1e6b34" to "Green", "#c9971c" to "Mustard",
        "#c4551a" to "Orange", "#e8e4da" to "White", "#22252b" to "Black"
    )
    val HAIR_COLORS = arrayOf(
        "" to "Black", "#3b2418" to "Dark brown", "#6b3a1e" to "Brown",
        "#a8743a" to "Golden", "#7c1f1f" to "Red", "#8f8f92" to "Grey"
    )

    val ENTRY = arrayOf("any" to "Surprise me", "walk" to "Walk in", "dance" to "Dance in", "sit" to "Come and sit")
    val GREET = arrayOf("any" to "Surprise me", "wave" to "Wave hand", "namaste" to "Namaste", "salam" to "Salam")
    val DURING = arrayOf("any" to "Surprise me", "talk" to "Walk and talk", "dance" to "Dance", "sit" to "Sit and talk")
    val BYE = arrayOf(
        "any" to "Surprise me", "wave" to "Bye bye, tata", "namaste" to "Namaste",
        "salam" to "Salam", "dance" to "Dance out"
    )

    fun people(female: Boolean) = if (female) WOMEN else MEN
    fun wear(female: Boolean) = if (female) WOMEN_WEAR else MEN_WEAR

    /** Keeps character and clothes in step with Male / Female. */
    fun fix(p: Person) {
        val f = p.style == 1
        if (people(f).none { it.first == p.model3d }) p.model3d = people(f)[0].first
        if (wear(f).none { it.first == p.outfit }) p.outfit = wear(f)[0].first
        if (WEAR_COLORS.none { it.first == p.wearColor }) p.wearColor = ""
        if (HAIR_COLORS.none { it.first == p.hairColor }) p.hairColor = ""
    }
}

/** A real 3D person, drawn by the engine in assets/avatar on a see-through background. */
@SuppressLint("SetJavaScriptEnabled")
class Avatar3DView @JvmOverloads constructor(ctx: Context, attrs: AttributeSet? = null) :
    FrameLayout(ctx, attrs) {

    /** Called once if 3D cannot run on this phone. */
    var onFail: (() -> Unit)? = null
    /** Set for the drag mode, so the parent receives the touches. */
    var passTouches = false

    private val main = Handler(Looper.getMainLooper())
    private var web: WebView? = null
    private var ready = false
    private var failed = false
    private var whenGone: (() -> Unit)? = null
    private val goneTimeout = Runnable { gone() }
    private val timeout = Runnable { if (!ready) fail() }

    fun show(p: Person?, label: String?, talking: Boolean, still: Boolean, speed: Int, fill: Float, first: String? = null) {
        if (failed) return
        val q = p ?: Person()
        Look.fix(q)
        val url = Uri.parse("https://appassets.androidplatform.net/assets/avatar/avatar.html").buildUpon()
            .appendQueryParameter("model", q.model3d)
            .appendQueryParameter("outfit", q.outfit)
            .appendQueryParameter("color", q.wearColor)
            .appendQueryParameter("hair", q.hairColor)
            .appendQueryParameter("entry", q.entry)
            .appendQueryParameter("greet", q.greet)
            .appendQueryParameter("during", q.during)
            .appendQueryParameter("bye", q.bye)
            .appendQueryParameter("tone", q.tone.toString())
            .appendQueryParameter("talk", if (talking) "1" else "0")
            .appendQueryParameter("stand", if (still) "1" else "0")
            .appendQueryParameter("speed", speed.toString())
            .appendQueryParameter("fill", fill.toString())
            .appendQueryParameter("label", label ?: "")
            .appendQueryParameter("show", if (first != null) "1" else "0")
            .appendQueryParameter("first", first ?: "")
            .build().toString()
        try {
            val w = web ?: make().also { web = it }
            ready = false
            main.removeCallbacks(timeout)
            main.postDelayed(timeout, 20000)
            w.loadUrl(url)
        } catch (e: Throwable) {
            fail()
        }
    }

    fun setTalking(on: Boolean) = js("stage.setTalking($on)")
    /** Says goodbye, walks off, then calls [done]. Never waits longer than nine seconds. */
    fun leave(done: () -> Unit) {
        if (!ready || web == null) {
            done()
            return
        }
        whenGone = done
        main.postDelayed(goneTimeout, 9000)
        js("sayBye()")
    }

    fun playEntry(p: Person) = js("(Object.assign(stage.o,{entry:'${p.entry}',greet:'${p.greet}',during:'${p.during}',bye:'${p.bye}'}),stage.start())")
    fun playBye(p: Person) = js("(Object.assign(stage.o,{bye:'${p.bye}'}),stage.leave(()=>setTimeout(()=>stage.start(),1000)))")

    /** Freezes the picture and stops the drawing work. */
    fun setPaused(on: Boolean) = js("setPaused($on)")
    fun nextScene() = js("nextScene()")

    /** Off the screen, and using no battery, until it is brought back. */
    fun setHidden(on: Boolean) {
        visibility = if (on) View.INVISIBLE else View.VISIBLE
        setPaused(on)
    }

    fun setTone(i: Int) = js("stage.setTone($i)")
    fun setWearColor(hex: String) = js("stage.setColor('$hex')")
    fun setHairColor(hex: String) = js("stage.setHair('$hex')")
    fun setLook(model: String, outfit: String) = js("loadModel('$model','$outfit')")

    private fun js(code: String) {
        web?.evaluateJavascript("window.stage&&($code)", null)
    }

    private fun make(): WebView {
        val loader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
            .build()
        val w = WebView(context)
        w.setBackgroundColor(Color.TRANSPARENT)
        w.isVerticalScrollBarEnabled = false
        w.isHorizontalScrollBarEnabled = false
        w.overScrollMode = View.OVER_SCROLL_NEVER
        w.isFocusable = false
        w.settings.javaScriptEnabled = true
        w.settings.textZoom = 100
        w.settings.allowFileAccess = false
        w.settings.allowContentAccess = false
        w.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? =
                loader.shouldInterceptRequest(r.url)

            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest) = true

            override fun onRenderProcessGone(v: WebView, d: RenderProcessGoneDetail): Boolean {
                main.post { fail() }
                return true
            }
        }
        w.addJavascriptInterface(object {
            @JavascriptInterface
            fun ready() {
                main.post { ready = true; main.removeCallbacks(timeout) }
            }

            @JavascriptInterface
            fun gone() {
                main.post { this@Avatar3DView.gone() }
            }

            @JavascriptInterface
            fun fail(why: String) {
                main.post { this@Avatar3DView.fail() }
            }
        }, "Host")
        addView(w, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        return w
    }

    private fun gone() {
        main.removeCallbacks(goneTimeout)
        val d = whenGone
        whenGone = null
        d?.invoke()
    }

    private fun fail() {
        if (failed) return
        failed = true
        release()
        onFail?.invoke()
    }

    fun release() {
        main.removeCallbacks(timeout)
        main.removeCallbacks(goneTimeout)
        whenGone = null
        val w = web ?: return
        web = null
        try {
            removeView(w)
            w.destroy()
        } catch (e: Throwable) {
        }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean = true

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent?): Boolean = passTouches
}
