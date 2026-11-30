package com.campusconnect.app.schedule;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import androidx.annotation.Nullable;
import com.campusconnect.app.data.Reminder;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Programme des alarmes locales (AlarmManager inexact : aucune permission spéciale).
 * Limite connue : les alarmes ne survivent pas à un redémarrage du téléphone ; elles sont reprogrammées
 * à la prochaine ouverture de l'écran Emploi du temps.
 */
public class ReminderScheduler {
    private final Context context;
    private final AlarmManager alarms;
    private final ReminderPrefs prefs;

    public ReminderScheduler(Context context) {
        this.context = context.getApplicationContext();
        this.alarms = this.context.getSystemService(AlarmManager.class);
        this.prefs = new ReminderPrefs(this.context);
    }

    private Intent intentFor(int id, @Nullable String title, @Nullable String text) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.setAction(ReminderReceiver.ACTION);
        intent.setData(Uri.parse("campusconnect://reminder/" + id));   // rend chaque alarme unique
        if (title != null) intent.putExtra(ReminderReceiver.EXTRA_TITLE, title);
        if (text != null) intent.putExtra(ReminderReceiver.EXTRA_TEXT, text);
        return intent;
    }

    public void cancelAll() {
        for (int id : prefs.getScheduledIds()) {
            PendingIntent pi = PendingIntent.getBroadcast(
                    context, id, intentFor(id, null, null), PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
            if (pi != null) {
                alarms.cancel(pi);
                pi.cancel();
            }
        }
        prefs.setScheduledIds(new HashSet<Integer>());
    }

    /** Remplace toutes les alarmes précédentes par {@code reminders}. */
    public void sync(List<Reminder> reminders) {
        cancelAll();
        ZoneId zone = ZoneId.systemDefault();
        Set<Integer> ids = new HashSet<>();
        for (Reminder r : reminders) {
            long at = r.getTriggerAt().atZone(zone).toInstant().toEpochMilli();
            PendingIntent pi = PendingIntent.getBroadcast(
                    context, r.getId(), intentFor(r.getId(), r.getTitle(), r.getText()),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            ids.add(r.getId());
        }
        prefs.setScheduledIds(ids);
    }
}
