package com.ashif.calleravatar

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.CallLog
import android.provider.ContactsContract
import android.speech.tts.TextToSpeech
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import java.util.Locale

class AvatarService : Service() {

    companion object {
        const val A_STOP = "com.ashif.calleravatar.STOP"
        const val A_TEST = "com.ashif.calleravatar.TEST"
        const val A_APP_SHOW = "com.ashif.calleravatar.APP_SHOW"
        const val A_APP_HIDE = "com.ashif.calleravatar.APP_HIDE"
        const val A_POS_ON = "com.ashif.calleravatar.POS_ON"
        const val A_POS_OFF = "com.ashif.calleravatar.POS_OFF"
        const val EX_NAME = "name"
        const val EX_ID = "id"
        const val EX_KEY = "key"
        const val CH_ID = "caller_avatar"
        var running = false
    }

    private lateinit var overlay: AvatarOverlay
    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var appKey: String? = null
    private var lastState = TelephonyManager.EXTRA_STATE_IDLE
    private var callActive = false

    // one look per call: chosen when the call starts, kept until it ends
    private var look: Person? = null
    private val ringLater = Runnable { showRinging(null) }

    private fun showCall(p: Person?, label: String) {
        val q = if (AutoLook.applies(this, p)) {
            val had = look
            val fresh = if (had != null && (p == null || p.style == had.style)) had else AutoLook.next(this, p)
            if (p != null) {
                fresh.id = p.id
                fresh.name = p.name
            }
            look = fresh
            fresh
        } else p
        overlay.show(q, label, true)
    }

    private val phoneRx = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            if (i == null) return
            val st = i.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
            when (st) {
                TelephonyManager.EXTRA_STATE_RINGING -> {
                    val num = try {
                        i.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
                    } catch (e: Exception) {
                        null
                    }
                    onRinging(num)
                }
                TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                    if (lastState == TelephonyManager.EXTRA_STATE_RINGING) {
                        overlay.setTalking(true)
                    } else if (lastState != TelephonyManager.EXTRA_STATE_OFFHOOK) {
                        onOutgoing()
                    }
                }
                TelephonyManager.EXTRA_STATE_IDLE -> {
                    callActive = false
                    look = null
                    main.removeCallbacks(ringLater)
                    if (!overlay.positionMode()) overlay.leave()
                }
            }
            lastState = st
        }
    }

    override fun onCreate() {
        super.onCreate()
        running = true
        overlay = AvatarOverlay(this)
        startForeground(1, buildNote())
        try {
            registerReceiver(phoneRx, IntentFilter("android.intent.action.PHONE_STATE"))
        } catch (e: Exception) {
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            A_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            A_TEST -> {
                val p = Store.byId(this, intent.getStringExtra(EX_ID))
                val label = if (p != null && p.name.isNotBlank()) p.name else "Test call"
                overlay.setPositionMode(false)
                look = null
                showCall(p, label)
                main.removeCallbacksAndMessages(null)
                main.postDelayed({ if (!overlay.positionMode()) overlay.leave() }, 60000)
            }
            A_APP_SHOW -> {
                val name = intent.getStringExtra(EX_NAME)
                val newKey = intent.getStringExtra(EX_KEY)
                if (newKey != appKey) look = null
                appKey = newKey
                onAppCall(name)
            }
            A_APP_HIDE -> {
                val k = intent.getStringExtra(EX_KEY)
                if (k != null && k == appKey && !overlay.positionMode()) {
                    overlay.leave()
                    look = null
                    appKey = null
                }
            }
            A_POS_ON -> {
                overlay.setPositionMode(true)
                val p = Store.all(this).firstOrNull()
                overlay.show(p, "Drag me", true, true)
            }
            A_POS_OFF -> {
                overlay.setPositionMode(false)
                overlay.hide()
            }
        }
        return START_STICKY
    }

    private fun onOutgoing() {
        look = null
        callActive = true
        overlay.setPositionMode(false)
        main.postDelayed({ resolveOutgoing(false) }, 900)
        main.postDelayed({ resolveOutgoing(true) }, 2400)
    }

    private fun resolveOutgoing(last: Boolean) {
        if (!callActive) return
        val number = lastDialledNumber()
        if (number == null) {
            if (last && !overlay.isShowing()) showCall(null, "Calling...")
            return
        }
        val p = Store.byNumber(this, number)
        val label = when {
            p != null && p.name.isNotBlank() -> p.name
            else -> contactName(number) ?: number
        }
        showCall(p, label)
    }

    private fun lastDialledNumber(): String? {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CALL_LOG)
            != PackageManager.PERMISSION_GRANTED
        ) return null
        return try {
            contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.TYPE, CallLog.Calls.DATE),
                null, null,
                CallLog.Calls.DATE + " DESC LIMIT 1"
            )?.use { cur ->
                if (!cur.moveToFirst()) return null
                val num = cur.getString(0)
                val type = cur.getInt(1)
                val date = cur.getLong(2)
                if (type != CallLog.Calls.OUTGOING_TYPE) return null
                if (System.currentTimeMillis() - date > 120000) return null
                if (num.isNullOrBlank()) null else num
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun onRinging(number: String?) {
        // Android reports a ringing call twice, first without the number: wait a moment for it
        main.removeCallbacks(ringLater)
        if (!callActive) look = null
        callActive = true
        if (number.isNullOrBlank()) main.postDelayed(ringLater, 700) else showRinging(number)
    }

    private fun showRinging(number: String?) {
        if (!callActive) return
        val p = Store.byNumber(this, number)
        val label = when {
            p != null && p.name.isNotBlank() -> p.name
            else -> contactName(number) ?: (if (number.isNullOrBlank()) "Incoming call" else number)
        }
        overlay.setPositionMode(false)
        showCall(p, label)
        speak(label)
    }

    private fun onAppCall(name: String?) {
        val p = Store.byAppName(this, name)
        val label = if (p != null && p.name.isNotBlank()) p.name
        else (if (name.isNullOrBlank()) "Incoming call" else name)
        overlay.setPositionMode(false)
        showCall(p, label)
        speak(label)
    }

    private fun speak(who: String) {
        if (!Prefs.getBool(this, Prefs.SPEAK, false)) return
        val t = tts
        if (t == null) {
            tts = TextToSpeech(this) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale.US
                    tts?.speak("Call from $who", TextToSpeech.QUEUE_FLUSH, null, "ca")
                }
            }
        } else {
            t.speak("Call from $who", TextToSpeech.QUEUE_FLUSH, null, "ca")
        }
    }

    private fun contactName(number: String?): String? {
        if (number.isNullOrBlank()) return null
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) return null
        return try {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(number)
            )
            contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null, null, null
            )?.use { cur ->
                if (cur.moveToFirst()) cur.getString(0) else null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun buildNote(): Notification {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CH_ID, "Caller Avatar", NotificationManager.IMPORTANCE_MIN)
            ch.setShowBadge(false)
            nm.createNotificationChannel(ch)
        }
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val b = Notification.Builder(this, CH_ID)
        b.setContentTitle("Caller Avatar is ON")
        b.setContentText("Watching for incoming calls")
        b.setSmallIcon(R.drawable.ic_launcher_foreground)
        b.setOngoing(true)
        b.setContentIntent(pi)
        return b.build()
    }

    override fun onDestroy() {
        running = false
        try {
            unregisterReceiver(phoneRx)
        } catch (e: Exception) {
        }
        main.removeCallbacksAndMessages(null)
        overlay.hide()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
