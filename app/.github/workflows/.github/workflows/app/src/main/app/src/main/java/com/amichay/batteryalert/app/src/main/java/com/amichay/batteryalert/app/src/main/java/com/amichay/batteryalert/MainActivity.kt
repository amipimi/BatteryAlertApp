package com.amichay.batteryalert

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101
                )
            }
        }

        val prefs = getSharedPreferences("BatteryPrefs", Context.MODE_PRIVATE)
        val savedTarget = prefs.getInt("target_percent", 100)
        val savedSound = prefs.getInt("selected_sound", 0)
        val isServiceActive = prefs.getBoolean("service_active", true)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
            gravity = Gravity.RIGHT
        }

        val titleText = TextView(this).apply {
            text = "הגדרות התראת טעינה"
            textSize = 24f
            setPadding(0, 0, 0, 32)
        }
        root.addView(titleText)

        val activeSwitch = Switch(this).apply {
            text = "הפעל ניטור טעינה ברקע"
            textSize = 18f
            isChecked = isServiceActive
            setPadding(0, 16, 0, 32)
        }
        root.addView(activeSwitch)

        val targetLabel = TextView(this).apply {
            text = "אחוז סוללה להתראה: $savedTarget%"
            textSize = 18f
            setPadding(0, 16, 0, 16)
        }
        root.addView(targetLabel)

        val seekBar = SeekBar(this).apply {
            max = 50 // Represents 50% to 100%
            progress = savedTarget - 50
            setPadding(0, 0, 0, 40)
        }
        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val target = progress + 50
                targetLabel.text = "אחוז סוללה להתראה: $target%"
                prefs.edit().putInt("target_percent", target).apply()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
        root.addView(seekBar)

        val soundLabel = TextView(this).apply {
            text = "בחר צליל התראה:"
            textSize = 18f
            setPadding(0, 16, 0, 16)
        }
        root.addView(soundLabel)

        val radioGroup = RadioGroup(this).apply {
            orientation = RadioGroup.VERTICAL
        }

        SoundPlayer.soundNames.forEachIndexed { index, name ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 8, 0, 8)
            }

            val radio = RadioButton(this).apply {
                id = 1000 + index
                text = name
                textSize = 16f
                isChecked = (index == savedSound)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            radio.setOnClickListener {
                prefs.edit().putInt("selected_sound", index).apply()
            }

            val testBtn = Button(this).apply {
                text = "השמע"
                setOnClickListener { SoundPlayer.playSound(index) }
            }

            row.addView(radio)
            row.addView(testBtn)
            radioGroup.addView(row)
        }
        root.addView(radioGroup)

        activeSwitch.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("service_active", isChecked).apply()
            toggleService(isChecked)
        }

        setContentView(root)
        toggleService(isServiceActive)
    }

    private fun toggleService(start: Boolean) {
        val intent = Intent(this, BatteryService::class.java)
        if (start) {
            ContextCompat.startForegroundService(this, intent)
        } else {
            stopService(intent)
        }
    }
}
