package com.project.transapp;

import android.app.Application;

public class TransAppApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();

        Thread.UncaughtExceptionHandler defaultHandler =
                Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            AppLogger.logError(
                    "UncaughtException",
                    throwable == null ? "Unknown uncaught exception" : throwable.getMessage(),
                    throwable
            );
            if (defaultHandler != null) {
                defaultHandler.uncaughtException(thread, throwable);
            }
        });
    }
}
