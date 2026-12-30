package com.project.transapp;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

public final class AppLogger {
    private AppLogger() {
    }

    public static void logError(String source, Throwable throwable) {
        logError(source, throwable == null ? "Unknown error" : throwable.getMessage(), throwable);
    }

    public static void logError(String source, String message) {
        logError(source, message, null);
    }

    public static void logError(String source, String message, Throwable throwable) {
        if (source == null || source.isEmpty()) source = "Unknown";

        Map<String, Object> log = new HashMap<>();
        SimpleDateFormat timestampFormat =
                new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
        timestampFormat.setTimeZone(TimeZone.getTimeZone("UTC"));
        log.put("timestamp", timestampFormat.format(new Date()));
        log.put("level", "ERROR");
        log.put("source", source);
        log.put("message", message == null ? "Unknown error" : message);
        log.put("stackTrace", throwable == null ? "" : stackTrace(throwable));

        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            log.put("userId", FirebaseAuth.getInstance().getCurrentUser().getUid());
        } else {
            log.put("userId", "");
        }

        if (!CompanyManager.getInstance().hasActiveCompany()) return;
        DatabaseReference logs = CompanyManager.getInstance().getCompanyReference("logs");
        CompanyManager.attachAuditFields(log, true);
        logs.push().setValue(log);
    }

    private static String stackTrace(Throwable throwable) {
        StringWriter writer = new StringWriter();
        throwable.printStackTrace(new PrintWriter(writer));
        return writer.toString();
    }
}
