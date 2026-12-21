package com.jdroidx.jfindme;

import android.app.Application;
import com.jdroidx.jfindme.utils.SystemLogger;

/**
 * ============================================================================
 * [Variables]          : instance, runningActivityCount, lifecycleListeners
 * [Constants]          : None (Application Singleton)
 * [Dependencies]       : Android Application, SystemLogger
 * [Integration Points] : AndroidManifest, Activity Lifecycle, DatabaseHelper
 * ============================================================================
 */
public class JFindMeApplication extends Application {
    private static JFindMeApplication instance;
    private static int runningActivityCount = 0;
    private static final java.util.List<AppLifecycleListener> lifecycleListeners = new java.util.concurrent.CopyOnWriteArrayList<>();

    public interface AppLifecycleListener {
        void onAppForegroundStateChanged(boolean isForeground);
    }

    public static boolean isAppInForeground() {
        return runningActivityCount > 0;
    }

    public static void addLifecycleListener(AppLifecycleListener listener) {
        if (listener != null && !lifecycleListeners.contains(listener)) {
            lifecycleListeners.add(listener);
            listener.onAppForegroundStateChanged(isAppInForeground());
        }
    }

    public static void removeLifecycleListener(AppLifecycleListener listener) {
        if (listener != null) {
            lifecycleListeners.remove(listener);
        }
    }

    private static void notifyLifecycleListeners(boolean isForeground) {
        for (AppLifecycleListener l : lifecycleListeners) {
            try {
                l.onAppForegroundStateChanged(isForeground);
            } catch (Exception ignored) {}
        }
    }

    public static JFindMeApplication getContext() {
        return instance;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;

        // 🛰️ Phase 1 SSOT: Real-Time Application Lifecycle Tracking
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override public void onActivityCreated(android.app.Activity activity, android.os.Bundle savedInstanceState) {}
            @Override public void onActivityStarted(android.app.Activity activity) {
                runningActivityCount++;
                if (runningActivityCount == 1) {
                    SystemLogger.i("AppLifecycle", "App transitioned to FOREGROUND (Active Activities: " + runningActivityCount + ")");
                    com.jdroidx.jfindme.engine.EngineRegistry.INSTANCE.onAppForegrounded();
                    notifyLifecycleListeners(true);
                }
            }
            @Override public void onActivityResumed(android.app.Activity activity) {}
            @Override public void onActivityPaused(android.app.Activity activity) {}
            @Override public void onActivityStopped(android.app.Activity activity) {
                runningActivityCount = Math.max(0, runningActivityCount - 1);
                if (runningActivityCount == 0) {
                    SystemLogger.i("AppLifecycle", "App transitioned to BACKGROUND (All Activities Stopped)");
                    com.jdroidx.jfindme.engine.EngineRegistry.INSTANCE.onAppBackgrounded();
                    notifyLifecycleListeners(false);
                }
            }
            @Override public void onActivitySaveInstanceState(android.app.Activity activity, android.os.Bundle outState) {}
            @Override public void onActivityDestroyed(android.app.Activity activity) {}
        });
        // 🛡️ Enterprise FinalizerDaemon & Conscrypt Socket Crash Shield
        // Neutralizes known OEM/Conscrypt finalize() NullPointerExceptions thrown during SSL socket garbage collection
        Thread.UncaughtExceptionHandler defaultHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            if (throwable instanceof NullPointerException && 
                (thread.getName().contains("FinalizerDaemon") || 
                 (throwable.getMessage() != null && throwable.getMessage().contains("monitor-enter")) ||
                 (throwable.getStackTrace().length > 0 && throwable.getStackTrace()[0].getClassName().contains("Conscrypt")))) {
                SystemLogger.w("FinalizerShield", "Swallowed harmless Conscrypt/FinalizerDaemon SSL socket NPE: " + throwable.getMessage());
                return;
            }
            if (defaultHandler != null) {
                defaultHandler.uncaughtException(thread, throwable);
            }
        });

        // 🚀 Step 2: Global Enterprise Database Persistence (Auto-heal bloated/corrupted SQLite persistence files)
        // [Variables] dbDir, files, bloatedFound, f | [Constants] 4MB CursorWindow ceiling | [Dependencies] File, FirebaseDatabase, SystemLogger | [Integration Points] App cold-boot, CursorWindow protection
        try {
            java.io.File dbDir = new java.io.File(getApplicationInfo().dataDir, "databases");
            if (dbDir.exists()) {
                java.io.File[] files = dbDir.listFiles();
                if (files != null) {
                    boolean bloatedFound = false;
                    for (java.io.File f : files) {
                        if (f.getName().contains("default-rtdb") || f.getName().contains("firebase")) {
                            // Android CursorWindow max limit is 2MB. If persistence DB exceeds 4MB, purge cluster
                            if (f.length() > 4 * 1024 * 1024L) {
                                bloatedFound = true;
                                break;
                            }
                        }
                    }
                    if (bloatedFound) {
                        for (java.io.File f : files) {
                            if (f.getName().contains("default-rtdb") || f.getName().contains("firebase")) {
                                SystemLogger.w("AppLifecycle", "Auto-healing bloated Firebase cache file: " + f.getName() + " (" + (f.length() / 1024) + "KB)");
                                try { f.delete(); } catch (Exception ignored) {}
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {}

        try {
            com.google.firebase.database.FirebaseDatabase fb = com.google.firebase.database.FirebaseDatabase.getInstance();
            long rtdbCacheBytes = com.jdroidx.jfindme.utils.RegistryManager.getRtdbCacheSizeMb(this) * 1024L * 1024L;
            fb.setPersistenceEnabled(true);
            fb.setPersistenceCacheSizeBytes(rtdbCacheBytes);
            // Removed fb.purgeOutstandingWrites() so offline SOS/location/pairing writes survive cold boot
        } catch (Exception e) {}
        
        // 🚀 Step 3: Global System Logger Initialization
        SystemLogger.init(this);
        SystemLogger.i("AppLifecycle", "JFindMeApplication onCreate - App Started with Secure Offline Sync");
        // [Variables] | [Constants] | [Dependencies] | [Integration Points]
        // Proactive SHA-256 Migration: Ensures master purge safety phrase is cryptographically encrypted
        com.jdroidx.jfindme.utils.RegistryManager.ensurePurgePhraseEncrypted(this);
        
        // 🚀 Step 4: Synchronous Notification Channel Registration (Pre-requisite for all Services & Alerts)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            android.app.NotificationManager nm = (android.app.NotificationManager) getSystemService(android.content.Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                // 🛡️ FORENSIC UPGRADE: Register v3 channel to strictly enforce IMPORTANCE_MIN (zero sound, zero status bar icon)
                // and purge stale v1/v2 channels that were cached with higher priority by Android OS
                android.app.NotificationChannel channel = new android.app.NotificationChannel(
                    "tracking_channel_v3",
                    "jFindMe Active Tracking Sentinel",
                    android.app.NotificationManager.IMPORTANCE_MIN
                );
                channel.setDescription("Silent background telemetry sentinel.");
                channel.setShowBadge(false);
                channel.enableLights(false);
                channel.enableVibration(false);
                channel.setSound(null, null);
                nm.createNotificationChannel(channel);
                try {
                    nm.deleteNotificationChannel("tracking_channel");
                    nm.deleteNotificationChannel("tracking_channel_v2");
                } catch (Exception ignored) {}

                android.app.NotificationChannel alertChannel = new android.app.NotificationChannel(
                    "jfindme_alerts",
                    "jFindMe Security & SOS Alerts",
                    android.app.NotificationManager.IMPORTANCE_HIGH
                );
                alertChannel.setDescription("High-priority SafeZone breaches and Emergency SOS broadcasts.");
                alertChannel.enableVibration(true);
                nm.createNotificationChannel(alertChannel);
            }
        }

        // 🚀 Asynchronous Background Task Initializer: Keeps cold-start boot time under 10ms
        new Thread(() -> {
            try {
                // Step 5: Initialize background jobs & sentinels
                com.jdroidx.jfindme.service.BackgroundJobManager.INSTANCE.initializeAllJobs(JFindMeApplication.this);

                // Step 6: Silent Update Check
                com.jdroidx.jfindme.utils.SystemUpdateScheduler.scheduleCheck(JFindMeApplication.this);

                // Step 6.5: Initialize Stealth Alarm Sentinel Engine (AlarmClock RTC Wakeup)
                try {
                    com.jdroidx.jfindme.service.StealthAlarmSentinelEngine.scheduleNextStealthPulse(JFindMeApplication.this, 0L);
                    SystemLogger.i("AppLifecycle", "StealthAlarmSentinelEngine scheduled on background boot.");
                } catch (Exception e) {
                    SystemLogger.w("AppLifecycle", "StealthAlarmSentinelEngine init notice: " + e.getMessage());
                }

                // Step 7: Safe Persistent Tracking Service Auto-Start (Only if permissions are verified)
                try {
                    boolean hasLoc = androidx.core.content.ContextCompat.checkSelfPermission(JFindMeApplication.this, android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED ||
                                     androidx.core.content.ContextCompat.checkSelfPermission(JFindMeApplication.this, android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED;

                    if (hasLoc && (com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null ||
                        com.jdroidx.jfindme.utils.RegistryManager.isAutoLoginEnabled(JFindMeApplication.this))) {
                        android.content.Intent serviceIntent = new android.content.Intent(JFindMeApplication.this, com.jdroidx.jfindme.service.TrackingService.class);
                        com.jdroidx.jfindme.platform.PlatformCompatibilityGateway.startForegroundServiceCompat(JFindMeApplication.this, serviceIntent);
                        SystemLogger.i("AppLifecycle", "TrackingService boot start routed via PlatformCompatibilityGateway.");
                    }
                } catch (Exception e) {
                    SystemLogger.w("AppLifecycle", "TrackingService auto-start notice: " + e.getMessage());
                }
            } catch (Exception ex) {
                SystemLogger.e("AppLifecycle", "Background bootstrap exception: " + ex.getMessage());
            }
        }).start();
    }
}
