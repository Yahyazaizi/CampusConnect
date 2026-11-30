package com.campusconnect.app.data;

import java.util.Objects;

/** Thèmes reconnus par le serveur (identiques à TOPICS dans functions/assistant.js). */
public final class Suggestion {
    private final String topic;
    private final String fr;
    private final String ar;

    public Suggestion(String topic, String fr, String ar) {
        this.topic = topic;
        this.fr = fr;
        this.ar = ar;
    }

    public String getTopic() { return topic; }
    public String getFr() { return fr; }
    public String getAr() { return ar; }

    public String text(AssistantLang lang) {
        return lang == AssistantLang.AR ? ar : fr;
    }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Suggestion that = (Suggestion) o;
        return Objects.equals(topic, that.topic) && Objects.equals(fr, that.fr) && Objects.equals(ar, that.ar);
    }

    @Override public int hashCode() { return Objects.hash(topic, fr, ar); }

    @Override public String toString() {
        return "Suggestion(" + "topic=" + topic + ", " + "fr=" + fr + ", " + "ar=" + ar + ")";
    }
}
