package com.amichay.batteryalert

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val prefs = context.getSharedPreferences("BatteryPrefs", Context.MODE_PRIVATE)
            val isServiceActive = prefs.getBoolean("service_active", true)
            if (isServiceActive) {
                val serviceIntent = Intent(context, BatteryService::class.java)
                context.startForegroundService(serviceIntent)
            }
        }
    }
}
