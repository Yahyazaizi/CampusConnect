package com.campusconnect.app.schedule

import android.content.Context

/** Préférences des rappels (stockées sur l'appareil, désactivés par défaut). */
class ReminderPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("schedule_reminders", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(value) = prefs.edit().putBoolean("enabled", value).apply()

    var leadMinutes: Int
        get() = prefs.getInt("lead", 15)
        set(value) = prefs.edit().putInt("lead", value).apply()

    /** Codes des alarmes programmées, pour pouvoir les annuler avant de reprogrammer. */
    var scheduledIds: Set<Int>
        get() = prefs.getStringSet("ids", emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }.toSet()
        set(value) = prefs.edit().putStringSet("ids", value.map { it.toString() }.toSet()).apply()
}
