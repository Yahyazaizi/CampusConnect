package com.campusconnect.app.data;

import com.google.firebase.firestore.DocumentId;
import java.util.Objects;

public final class FaqItem {
    @DocumentId private String id;
    private String question;
    private String answer;

    public FaqItem() {
        this.id = "";
        this.question = "";
        this.answer = "";
    }

    public FaqItem(String id, String question, String answer) {
        this.id = id;
        this.question = question;
        this.answer = answer;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getQuestion() { return question; }
    public void setQuestion(String question) { this.question = question; }
    public String getAnswer() { return answer; }
    public void setAnswer(String answer) { this.answer = answer; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        FaqItem that = (FaqItem) o;
        return Objects.equals(id, that.id) && Objects.equals(question, that.question) && Objects.equals(answer, that.answer);
    }

    @Override public int hashCode() { return Objects.hash(id, question, answer); }

    @Override public String toString() {
        return "FaqItem(" + "id=" + id + ", " + "question=" + question + ", " + "answer=" + answer + ")";
    }
}
