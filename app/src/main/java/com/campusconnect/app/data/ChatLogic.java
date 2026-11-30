package com.campusconnect.app.data;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;

public final class ChatLogic {
    private ChatLogic() {}

    public static final int MAX_QUESTION = 500;

    private static final Pattern SPACES = Pattern.compile("\\s+");

    public static String titleOf(String question) {
        return titleOf(question, 40);
    }

    /** Titre d'une conversation : première question, espaces compactés, tronquée avec « … ». */
    public static String titleOf(String question, int max) {
        String t = SPACES.matcher(Texts.trim(question)).replaceAll(" ");
        return t.length() <= max ? t : Texts.trimEnd(Texts.take(t, max - 1)) + "…";
    }

    public static boolean canSend(String text, boolean busy, int cooldownSec) {
        String t = Texts.trim(text);
        return !t.isEmpty() && t.length() <= MAX_QUESTION && !busy && cooldownSec <= 0;
    }

    public static List<ChatSummary> recent(List<ChatSummary> chats) {
        List<ChatSummary> out = new ArrayList<>(chats);
        Collections.sort(out, new Comparator<ChatSummary>() {
            @Override public int compare(ChatSummary a, ChatSummary b) { return Long.compare(b.getUpdatedAtMillis(), a.getUpdatedAtMillis()); }
        });
        return out;
    }

    public static String waitLabel(int sec, AssistantLang lang) {
        return lang == AssistantLang.AR ? "انتظر " + sec + " ث" : "Patiente " + sec + " s";
    }
}
