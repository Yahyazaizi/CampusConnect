package com.campusconnect.app.schedule;

import android.content.Context;
import android.content.SharedPreferences;
import com.campusconnect.app.data.Texts;
import java.util.HashSet;
import java.util.Set;

/** Préférences des rappels (stockées sur l'appareil, désactivés par défaut). */
public class ReminderPrefs {
    private final SharedPreferences prefs;

    public ReminderPrefs(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences("schedule_reminders", Context.MODE_PRIVATE);
    }

    public boolean getEnabled() {
        return prefs.getBoolean("enabled", false);
    }

    public void setEnabled(boolean value) {
        prefs.edit().putBoolean("enabled", value).apply();
    }

    public int getLeadMinutes() {
        return prefs.getInt("lead", 15);
    }

    public void setLeadMinutes(int value) {
        prefs.edit().putInt("lead", value).apply();
    }

    /** Codes des alarmes programmées, pour pouvoir les annuler avant de reprogrammer. */
    public Set<Integer> getScheduledIds() {
        Set<String> raw = prefs.getStringSet("ids", null);
        Set<Integer> out = new HashSet<>();
        if (raw != null) {
            for (String s : raw) {
                Integer n = Texts.toIntOrNull(s);
                if (n != null) out.add(n);
            }
        }
        return out;
    }

    public void setScheduledIds(Set<Integer> value) {
        Set<String> strings = new HashSet<>();
        for (Integer i : value) strings.add(i.toString());
        prefs.edit().putStringSet("ids", strings).apply();
    }
}
