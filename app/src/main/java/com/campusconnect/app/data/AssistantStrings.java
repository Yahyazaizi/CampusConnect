package com.campusconnect.app.data;

import java.util.Objects;

public final class AssistantStrings {
    private final String title;
    private final String greeting;
    private final String placeholder;
    private final String disclaimer;
    private final String newChat;
    private final String history;
    private final String noHistory;
    private final String delete;
    private final String close;
    private final String retry;
    private final String thinking;
    private final String sources;
    private final String contactService;
    private final String send;
    private final String langName;
    private final String write;
    private final String call;

    public AssistantStrings(String title, String greeting, String placeholder, String disclaimer, String newChat, String history, String noHistory, String delete, String close, String retry, String thinking, String sources, String contactService, String send, String langName, String write, String call) {
        this.title = title;
        this.greeting = greeting;
        this.placeholder = placeholder;
        this.disclaimer = disclaimer;
        this.newChat = newChat;
        this.history = history;
        this.noHistory = noHistory;
        this.delete = delete;
        this.close = close;
        this.retry = retry;
        this.thinking = thinking;
        this.sources = sources;
        this.contactService = contactService;
        this.send = send;
        this.langName = langName;
        this.write = write;
        this.call = call;
    }

    public String getTitle() { return title; }
    public String getGreeting() { return greeting; }
    public String getPlaceholder() { return placeholder; }
    public String getDisclaimer() { return disclaimer; }
    public String getNewChat() { return newChat; }
    public String getHistory() { return history; }
    public String getNoHistory() { return noHistory; }
    public String getDelete() { return delete; }
    public String getClose() { return close; }
    public String getRetry() { return retry; }
    public String getThinking() { return thinking; }
    public String getSources() { return sources; }
    public String getContactService() { return contactService; }
    public String getSend() { return send; }
    public String getLangName() { return langName; }
    public String getWrite() { return write; }
    public String getCall() { return call; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AssistantStrings that = (AssistantStrings) o;
        return Objects.equals(title, that.title) && Objects.equals(greeting, that.greeting) && Objects.equals(placeholder, that.placeholder) && Objects.equals(disclaimer, that.disclaimer) && Objects.equals(newChat, that.newChat) && Objects.equals(history, that.history) && Objects.equals(noHistory, that.noHistory) && Objects.equals(delete, that.delete) && Objects.equals(close, that.close) && Objects.equals(retry, that.retry) && Objects.equals(thinking, that.thinking) && Objects.equals(sources, that.sources) && Objects.equals(contactService, that.contactService) && Objects.equals(send, that.send) && Objects.equals(langName, that.langName) && Objects.equals(write, that.write) && Objects.equals(call, that.call);
    }

    @Override public int hashCode() { return Objects.hash(title, greeting, placeholder, disclaimer, newChat, history, noHistory, delete, close, retry, thinking, sources, contactService, send, langName, write, call); }

    @Override public String toString() {
        return "AssistantStrings(" + "title=" + title + ", " + "greeting=" + greeting + ", " + "placeholder=" + placeholder + ", " + "disclaimer=" + disclaimer + ", " + "newChat=" + newChat + ", " + "history=" + history + ", " + "noHistory=" + noHistory + ", " + "delete=" + delete + ", " + "close=" + close + ", " + "retry=" + retry + ", " + "thinking=" + thinking + ", " + "sources=" + sources + ", " + "contactService=" + contactService + ", " + "send=" + send + ", " + "langName=" + langName + ", " + "write=" + write + ", " + "call=" + call + ")";
    }
}
