package com.project.transapp.Model;

public class SmsMessage {
    private final String id;
    private final String address;
    private final String body;
    private final String date;
    private final String type; // "Credit" or "Debit"
    private final long timestamp;

    public SmsMessage(String id, String address, String body, String date, String type) {
        this(id, address, body, date, type, 0L);
    }

    public SmsMessage(String id, String address, String body, String date, String type, long timestamp) {
        this.id = id;
        this.address = address;
        this.body = body;
        this.date = date;
        this.type = type != null ? type : "Credit";
        this.timestamp = timestamp;
    }

    public String getId() {
        return id;
    }

    public String getAddress() {
        return address;
    }

    public String getBody() {
        return body;
    }

    public String getDate() {
        return date;
    }

    public String getType() {
        return type;
    }

    public long getTimestamp() {
        return timestamp;
    }
}
