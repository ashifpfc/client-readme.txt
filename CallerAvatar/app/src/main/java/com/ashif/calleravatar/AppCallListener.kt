package com.ashif.calleravatar

import android.app.Notification
import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class AppCallListener : NotificationListenerService() {

    private fun watched(pkg: String): Boolean {
        val wa = pkg == "com.whatsapp" || pkg == "com.whatsapp.w4b"
        val imo = pkg.startsWith("com.imo.android")
        if (wa) return Prefs.getBool(this, Prefs.WATCH_WA, true)
        if (imo) return Prefs.getBool(this, Prefs.WATCH_IMO, true)
        return false
    }

    private fun looksLikeIncomingCall(n: Notification, title: String, text: String): Boolean {
        val t = (title + " " + text).lowercase()
        if (t.contains("missed") || t.contains("message") || t.contains("typing")) return false
        if (Notification.CATEGORY_CALL == n.category) return true
        return t.contains("call") || t.contains("calling") || t.contains("ringing")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        try {
            if (!AvatarService.running) return
            if (!watched(sbn.packageName)) return
            val n = sbn.notification ?: return
            val ex = n.extras ?: return
            val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: return
            val text = ex.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
            if (!looksLikeIncomingCall(n, title, text)) return
            val i = Intent(this, AvatarService::class.java)
            i.action = AvatarService.A_APP_SHOW
            i.putExtra(AvatarService.EX_NAME, title)
            i.putExtra(AvatarService.EX_KEY, sbn.key)
            startService(i)
        } catch (e: Exception) {
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        try {
            if (!AvatarService.running) return
            if (!watched(sbn.packageName)) return
            val i = Intent(this, AvatarService::class.java)
            i.action = AvatarService.A_APP_HIDE
            i.putExtra(AvatarService.EX_KEY, sbn.key)
            startService(i)
        } catch (e: Exception) {
        }
    }
}
