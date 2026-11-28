package com.amichay.batteryalert

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var activeSwitch: Switch
    private lateinit var hideNotifSwitch: Switch
    private lateinit var rulesContainer: LinearLayout
    private lateinit var rulesList: MutableList<AlertRule>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("BatteryPrefs", Context.MODE_PRIVATE)
        val isServiceActive = prefs.getBoolean("service_active", true)
        val hideNotification = prefs.getBoolean("hide_notification", false)
        rulesList = AlertStorage.loadRules(this)

        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(44, 56, 44, 56)
            gravity = Gravity.RIGHT
        }

        val titleText = TextView(this).apply {
            text = "הגדרות התראת טעינה"
            textSize = 24f
            setPadding(0, 0, 0, 24)
        }
        root.addView(titleText)

        activeSwitch = Switch(this).apply {
            text = "הפעל ניטור טעינה ברקע"
            textSize = 18f
            isChecked = isServiceActive
            setPadding(0, 12, 0, 16)
        }
        root.addView(activeSwitch)

        hideNotifSwitch = Switch(this).apply {
            text = "הסתר התראה קבועה מווילון המשימות"
            textSize = 16f
            isChecked = hideNotification
            setPadding(0, 12, 0, 32)
        }
        root.addView(hideNotifSwitch)

        rulesContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(rulesContainer)

        renderRulesUI()

        val addRuleBtn = Button(this).apply {
            text = "+ הוסף התראת אחוז נוספת"
            textSize = 16f
            setPadding(24, 24, 24, 24)
            setOnClickListener {
                val nextPercent = if (rulesList.any { it.percent == 100 }) 80 else 100
                val nextSound = (rulesList.size) % SoundPlayer.soundNames.size
                rulesList.add(AlertRule(System.currentTimeMillis(), nextPercent, nextSound))
                AlertStorage.saveRules(this@MainActivity, rulesList)
                renderRulesUI()
                restartServiceIfActive()
            }
        }
        val btnParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            setMargins(0, 24, 0, 32)
        }
        root.addView(addRuleBtn, btnParams)

        activeSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("service_active", isChecked).apply()
            if (isChecked) {
                startMonitoringSafely()
            } else {
                stopService(Intent(this, BatteryService::class.java))
            }
        }

        hideNotifSwitch.setOnCheckedChangeListener { _, isHidden ->
            prefs.edit().putBoolean("hide_notification", isHidden).apply()
            restartServiceIfActive()
        }

        scroll.addView(root)
        setContentView(scroll)

        if (isServiceActive) {
            startMonitoringSafely()
        }
    }

    private fun renderRulesUI() {
        rulesContainer.removeAllViews()

        rulesList.forEachIndexed { ruleIdx, rule ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(32, 28, 32, 28)
                gravity = Gravity.RIGHT
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#18888888"))
                    cornerRadius = 24f
                    setStroke(2, Color.parseColor("#44888888"))
                }
            }
            val cardParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 0, 0, 24)
            }

            // כותרת כרטיס + כפתור מחיקה (אם יש יותר מהתראה אחת)
            val headerRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            if (rulesList.size > 1) {
                val deleteBtn = Button(this).apply {
                    text = "הסר"
                    textSize = 13f
                    setOnClickListener {
                        rulesList.removeAt(ruleIdx)
                        AlertStorage.saveRules(this@MainActivity, rulesList)
                        renderRulesUI()
                        restartServiceIfActive()
                    }
                }
                headerRow.addView(deleteBtn)
            }

            val percentLabel = TextView(this).apply {
                text = "יעד התראה #${ruleIdx + 1}: ${rule.percent}%"
                textSize = 18f
                gravity = Gravity.RIGHT
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            headerRow.addView(percentLabel)
            card.addView(headerRow)

            // סליידר אחוזים (מ-20% עד 100%)
            val seekBar = SeekBar(this).apply {
                max = 80 // 20% to 100%
                progress = (rule.percent - 20).coerceIn(0, 80)
                setPadding(0, 16, 0, 24)
            }
            seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    val target = progress + 20
                    rule.percent = target
                    percentLabel.text = "יעד התראה #${ruleIdx + 1}: $target%"
                    AlertStorage.saveRules(this@MainActivity, rulesList)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    restartServiceIfActive()
                }
            })
            card.addView(seekBar)

            // רשימת צלילים עם בחירה בלעדית תקינה (Single Selection)
            val radioButtons = mutableListOf<RadioButton>()
            SoundPlayer.soundNames.forEachIndexed { soundIdx, soundName ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, 4, 0, 4)
                }

                val testBtn = Button(this).apply {
                    text = "השמע"
                    textSize = 13f
                    setOnClickListener { SoundPlayer.playSound(soundIdx) }
                }

                val radio = RadioButton(this).apply {
                    text = soundName
                    textSize = 15f
                    isChecked = (soundIdx == rule.soundIndex)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                radioButtons.add(radio)

                radio.setOnClickListener {
                    radioButtons.forEachIndexed { idx, rb ->
                        rb.isChecked = (idx == soundIdx)
                    }
                    rule.soundIndex = soundIdx
                    AlertStorage.saveRules(this@MainActivity, rulesList)
                }

                row.addView(testBtn)
                row.addView(radio)
                card.addView(row)
            }

            rulesContainer.addView(card, cardParams)
        }
    }

    private fun restartServiceIfActive() {
        if (activeSwitch.isChecked) {
            startMonitoringSafely()
        }
    }

    private fun startMonitoringSafely() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
                return
            }
        }
        try {
            val intent = Intent(this, BatteryService::class.java)
            startForegroundService(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "שגיאה בהפעלת השירות: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 101 && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startMonitoringSafely()
        } else {
            activeSwitch.isChecked = false
            Toast.makeText(this, "נדרשת הרשאת התראות להפעלת הניטור", Toast.LENGTH_SHORT).show()
        }
    }
}
