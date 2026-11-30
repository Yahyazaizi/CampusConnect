package com.campusconnect.app.ui;

public enum ScheduleTab {
    DAY("Jour"), WEEK("Semaine"), EXAMS("Examens");

    private final String label;

    ScheduleTab(String label) { this.label = label; }

    public String getLabel() { return label; }
}
