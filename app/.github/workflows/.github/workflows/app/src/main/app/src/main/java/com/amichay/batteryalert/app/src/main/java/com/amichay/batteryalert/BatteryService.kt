package com.amichay.batteryalert

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.IBinder

class BatteryService : Service() {

    private val CHANNEL_ID = "BatteryAlertChannel"

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_BATTERY_CHANGED) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)

                val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
                val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL

                val prefs = getSharedPreferences("BatteryPrefs", Context.MODE_PRIVATE)
                val targetPercent = prefs.getInt("target_percent", 100)
                val selectedSound = prefs.getInt("selected_sound", 0)
                val hasAlerted = prefs.getBoolean("has_alerted_cycle", false)

                if (!isCharging) {
                    if (hasAlerted) {
                        prefs.edit().putBoolean("has_alerted_cycle", false).apply()
                    }
                    updateNotification("ממתין לטעינה | סוללה: $batteryPct% (יעד: $targetPercent%)")
                } else {
                    if (batteryPct >= targetPercent && !hasAlerted) {
                        prefs.edit().putBoolean("has_alerted_cycle", true).apply()
                        SoundPlayer.playSound(selectedSound)
                        updateNotification("הסוללה הגיעה ל-$batteryPct%! ניתן לנתק מהמטען.")
                    } else if (hasAlerted) {
                        updateNotification("היעד הושג ($batteryPct%) | ההתראה הופעלה")
                    } else {
                        updateNotification("בטעינה: $batteryPct% | יעד להתראה: $targetPercent%")
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(1, buildNotification("מנטר טעינת סוללה..."))
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(batteryReceiver)
        } catch (_: Exception) {}
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "ניטור טעינת סוללה",
            NotificationManager.IMPORTANCE_LOW
        )
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(text: String): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("התראת סוללה פעילה")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_lock_idle_charging)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(text: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(1, buildNotification(text))
    }
}
