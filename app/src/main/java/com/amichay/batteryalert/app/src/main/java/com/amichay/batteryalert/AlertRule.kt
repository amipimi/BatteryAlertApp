package com.amichay.batteryalert

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class AlertRule(
    val id: Long,
    var percent: Int,
    var soundIndex: Int
)

object AlertStorage {
    private const val PREFS_NAME = "BatteryPrefs"
    private const val KEY_RULES = "alert_rules_json"

    fun loadRules(context: Context): MutableList<AlertRule> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val jsonStr = prefs.getString(KEY_RULES, null)
        if (jsonStr.isNullOrEmpty()) {
            // ברירת מחדל: התראה אחת ב-100% עם צליל 0
            val defaultList = mutableListOf(AlertRule(System.currentTimeMillis(), 100, 0))
            saveRules(context, defaultList)
            return defaultList
        }
        val list = mutableListOf<AlertRule>()
        try {
            val arr = JSONArray(jsonStr)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    AlertRule(
                        id = obj.getLong("id"),
                        percent = obj.getInt("percent"),
                        soundIndex = obj.getInt("soundIndex")
                    )
                )
            }
        } catch (_: Exception) {
            list.add(AlertRule(System.currentTimeMillis(), 100, 0))
        }
        return list
    }

    fun saveRules(context: Context, rules: List<AlertRule>) {
        val arr = JSONArray()
        for (r in rules) {
            val obj = JSONObject().apply {
                put("id", r.id)
                put("percent", r.percent)
                put("soundIndex", r.soundIndex)
            }
            arr.put(obj)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_RULES, arr.toString())
            .apply()
    }
}
