package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.util.List;
import java.util.Objects;

public final class AssistantReply {
    private final ReplyStatus status;
    private final String text;
    private final List<String> sources;
    @Nullable private final Referral referral;
    private final String chatId;
    @Nullable private final Integer remaining;
    private final AssistantLang lang;

    public AssistantReply(ReplyStatus status, String text, List<String> sources, @Nullable Referral referral, String chatId, @Nullable Integer remaining, AssistantLang lang) {
        this.status = status;
        this.text = text;
        this.sources = sources;
        this.referral = referral;
        this.chatId = chatId;
        this.remaining = remaining;
        this.lang = lang;
    }

    public ReplyStatus getStatus() { return status; }
    public String getText() { return text; }
    public List<String> getSources() { return sources; }
    @Nullable public Referral getReferral() { return referral; }
    public String getChatId() { return chatId; }
    @Nullable public Integer getRemaining() { return remaining; }
    public AssistantLang getLang() { return lang; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AssistantReply that = (AssistantReply) o;
        return Objects.equals(status, that.status) && Objects.equals(text, that.text) && Objects.equals(sources, that.sources) && Objects.equals(referral, that.referral) && Objects.equals(chatId, that.chatId) && Objects.equals(remaining, that.remaining) && Objects.equals(lang, that.lang);
    }

    @Override public int hashCode() { return Objects.hash(status, text, sources, referral, chatId, remaining, lang); }

    @Override public String toString() {
        return "AssistantReply(" + "status=" + status + ", " + "text=" + text + ", " + "sources=" + sources + ", " + "referral=" + referral + ", " + "chatId=" + chatId + ", " + "remaining=" + remaining + ", " + "lang=" + lang + ")";
    }
}
