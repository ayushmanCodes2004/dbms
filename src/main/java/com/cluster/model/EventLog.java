package com.cluster.model;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class EventLog {
    private final String type; // SUCCESS, INFO, WARNING, ERROR
    private final String title;
    private final String detail;
    private final String time;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    public EventLog(String type, String title, String detail) {
        this.type = type;
        this.title = title;
        this.detail = detail;
        this.time = LocalTime.now().format(FMT);
    }

    public String getType() { return type; }
    public String getTitle() { return title; }
    public String getDetail() { return detail; }
    public String getTime() { return time; }
}
