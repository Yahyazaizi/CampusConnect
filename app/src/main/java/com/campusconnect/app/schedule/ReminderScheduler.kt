package com.campusconnect.app.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.campusconnect.app.data.Reminder
import java.time.ZoneId

/**
 * Programme des alarmes locales (AlarmManager inexact : aucune permission spéciale).
 * Limite connue : les alarmes ne survivent pas à un redémarrage du téléphone ; elles sont reprogrammées
 * à la prochaine ouverture de l'écran Emploi du temps.
 */
class ReminderScheduler(context: Context) {
    private val context = context.applicationContext
    private val alarms = this.context.getSystemService(AlarmManager::class.java)
    private val prefs = ReminderPrefs(this.context)

    private fun intentFor(id: Int, title: String? = null, text: String? = null): Intent =
        Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION
            data = android.net.Uri.parse("campusconnect://reminder/$id")   // rend chaque alarme unique
            title?.let { putExtra(ReminderReceiver.EXTRA_TITLE, it) }
            text?.let { putExtra(ReminderReceiver.EXTRA_TEXT, it) }
        }

    fun cancelAll() {
        prefs.scheduledIds.forEach { id ->
            PendingIntent.getBroadcast(
                context, id, intentFor(id), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )?.let { alarms.cancel(it); it.cancel() }
        }
        prefs.scheduledIds = emptySet()
    }

    /** Remplace toutes les alarmes précédentes par [reminders]. */
    fun sync(reminders: List<Reminder>) {
        cancelAll()
        val zone = ZoneId.systemDefault()
        val ids = mutableSetOf<Int>()
        for (r in reminders) {
            val at = r.triggerAt.atZone(zone).toInstant().toEpochMilli()
            val pi = PendingIntent.getBroadcast(
                context, r.id, intentFor(r.id, r.title, r.text),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            ids += r.id
        }
        prefs.scheduledIds = ids
    }
}
