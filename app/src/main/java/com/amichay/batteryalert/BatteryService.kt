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
    private val ALERT_CHANNEL_ID = "BatteryReachedChannel"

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
                val hidePersistent = prefs.getBoolean("hide_notification", false)
                val rules = AlertStorage.loadRules(this@BatteryService)
                val triggeredSet = prefs.getStringSet("triggered_ids", emptySet())?.toMutableSet() ?: mutableSetOf()

                if (!isCharging) {
                    if (triggeredSet.isNotEmpty()) {
                        prefs.edit().remove("triggered_ids").apply()
                    }
                    handleNotificationState(hidePersistent, "ממתין לטעינה | סוללה: $batteryPct%")
                } else {
                    var newlyTriggeredRule: AlertRule? = null

                    for (rule in rules) {
                        val ruleKey = "${rule.id}_${rule.percent}"
                        if (batteryPct >= rule.percent && !triggeredSet.contains(ruleKey)) {
                            triggeredSet.add(ruleKey)
                            newlyTriggeredRule = rule
                        }
                    }

                    if (newlyTriggeredRule != null) {
                        prefs.edit().putStringSet("triggered_ids", triggeredSet).apply()
                        SoundPlayer.playSound(newlyTriggeredRule.soundIndex)
                        if (hidePersistent) {
                            showTemporaryAlertNotification("הסוללה הגיעה ל-$batteryPct%!")
                        } else {
                            updatePersistentNotification("הסוללה הגיעה ל-$batteryPct%! ניתן לנתק מהמטען.")
                        }
                    } else if (!hidePersistent) {
                        val targetsText = rules.map { "${it.percent}%" }.sorted().joinToString(", ")
                        updatePersistentNotification("בטעינה: $batteryPct% | יעדים: $targetsText")
                    }
                }
            }
        }
    }

    private fun handleNotificationState(hidePersistent: Boolean, text: String) {
        if (hidePersistent) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            startForeground(1, buildPersistentNotification(text))
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        val prefs = getSharedPreferences("BatteryPrefs", Context.MODE_PRIVATE)
        val hidePersistent = prefs.getBoolean("hide_notification", false)
        if (!hidePersistent) {
            startForeground(1, buildPersistentNotification("מנטר טעינת סוללה..."))
        }
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prefs = getSharedPreferences("BatteryPrefs", Context.MODE_PRIVATE)
        val hidePersistent = prefs.getBoolean("hide_notification", false)
        if (hidePersistent) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            startForeground(1, buildPersistentNotification("מנטר טעינת סוללה..."))
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(batteryReceiver)
        } catch (_: Exception) {}
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java)
        val lowChannel = NotificationChannel(
            CHANNEL_ID,
            "ניטור טעינה קבוע",
            NotificationManager.IMPORTANCE_LOW
        )
        val highChannel = NotificationChannel(
            ALERT_CHANNEL_ID,
            "התראת הגעה ליעד סוללה",
            NotificationManager.IMPORTANCE_HIGH
        )
        manager.createNotificationChannel(lowChannel)
        manager.createNotificationChannel(highChannel)
    }

    private fun buildPersistentNotification(text: String): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("התראת סוללה פעילה")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun updatePersistentNotification(text: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(1, buildPersistentNotification(text))
    }

    private fun showTemporaryAlertNotification(text: String) {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(this, ALERT_CHANNEL_ID)
            .setContentTitle("התראת סוללה")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(2, notification)
    }
}
