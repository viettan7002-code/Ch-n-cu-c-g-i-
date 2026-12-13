package com.example.prefixblocker

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BlockedLog(
    val number: String,
    val prefix: String,
    val timestamp: String
)

object StorageHelper {
    private const val PREF_NAME = "prefix_blocker_prefs"
    private const val KEY_PREFIXES = "blocked_prefixes"
    private const val KEY_LOGS = "blocked_logs"
    private const val KEY_TOTAL_COUNT = "total_blocked_count"

    fun getPrefixes(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val set = prefs.getStringSet(KEY_PREFIXES, emptySet()) ?: emptySet()
        return set.toList().sorted()
    }

    fun addPrefix(context: Context, prefix: String) {
        val clean = prefix.trim().replace(" ", "")
        if (clean.isEmpty()) return
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_PREFIXES, emptySet())?.toMutableSet() ?: mutableSetOf()
        current.add(clean)
        prefs.edit().putStringSet(KEY_PREFIXES, current).apply()
    }

    fun removePrefix(context: Context, prefix: String) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_PREFIXES, emptySet())?.toMutableSet() ?: mutableSetOf()
        current.remove(prefix)
        prefs.edit().putStringSet(KEY_PREFIXES, current).apply()
    }

    fun recordBlockedCall(context: Context, number: String, matchedPrefix: String) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val currentCount = prefs.getInt(KEY_TOTAL_COUNT, 0) + 1

        val timeFormat = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())
        val now = timeFormat.format(Date())

        val logsJson = prefs.getString(KEY_LOGS, "[]") ?: "[]"
        val jsonArray = JSONArray(logsJson)

        val newEntry = JSONObject().apply {
            put("number", number)
            put("prefix", matchedPrefix)
            put("timestamp", now)
        }

        // Đưa cuộc gọi mới chặn lên đầu danh sách (giữ tối đa 200 lịch sử gần nhất)
        val updatedArray = JSONArray()
        updatedArray.put(newEntry)
        for (i in 0 until minOf(jsonArray.length(), 199)) {
            updatedArray.put(jsonArray.getJSONObject(i))
        }

        prefs.edit()
            .putInt(KEY_TOTAL_COUNT, currentCount)
            .putString(KEY_LOGS, updatedArray.toString())
            .apply()
    }

    fun getTotalBlockedCount(context: Context): Int {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_TOTAL_COUNT, 0)
    }

    fun getBlockedLogs(context: Context): List<BlockedLog> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val logsJson = prefs.getString(KEY_LOGS, "[]") ?: "[]"
        val jsonArray = JSONArray(logsJson)
        val list = mutableListOf<BlockedLog>()
        for (i in 0 until jsonArray.length()) {
            val obj = jsonArray.getJSONObject(i)
            list.add(
                BlockedLog(
                    number = obj.getString("number"),
                    prefix = obj.getString("prefix"),
                    timestamp = obj.getString("timestamp")
                )
            )
        }
        return list
    }

    fun clearLogs(context: Context) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_LOGS, "[]").putInt(KEY_TOTAL_COUNT, 0).apply()
    }
}
