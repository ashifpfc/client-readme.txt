package com.ashif.calleravatar

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (!Prefs.getBool(c, Prefs.ENABLED, false)) return
        try {
            c.startForegroundService(Intent(c, AvatarService::class.java))
        } catch (e: Exception) {
        }
    }
}
