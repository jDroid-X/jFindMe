package com.jdroidx.jfindme.ui.base;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import android.os.Handler;
import android.os.Looper;
import com.jdroidx.jfindme.engine.data.SpatialProcessor;
import com.jdroidx.jfindme.utils.SystemLogger;
import com.jdroidx.jfindme.ui.base.UiArchitect;

/**
 * Main -> Architecture -> UI Engine -> BaseActivityJava (L3)
 * Rules: 100% Java Programmatic, 7 Themes, No Button Widgets.
 * Integration: Python Data Engine (SpatialProcessor).
 */
public abstract class BaseActivityJava extends AppCompatActivity
        implements SharedPreferences.OnSharedPreferenceChangeListener {

    /**
     * Intent extra key: suppresses the first onResume mismatch check after
     * safeRecreate().
     */
    private static final String EXTRA_SUPPRESS_RECREATE = "__suppress_recreate_check";
    /**
     * Intent extra key: restores vertical scroll position across safeRecreate().
     */
    private static final String EXTRA_RESTORE_SCROLL_Y = "__restore_scroll_y";

    protected SharedPreferences prefs;
    protected int currentThemeId;
    protected int currentThemeSignature;
    protected int currentStage;
    protected long currentUiHash;
    protected boolean isLandscape;
    protected boolean isUiRebuilding = false; // 🚀 Lifecycle Guard
    protected boolean isInForeground = false; // 🚀 Lifecycle Guard: prevents background activity recreation
    private static final Handler registryHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingRecreateRunnable;
    private Runnable registryCheckRunnable;
    private Runnable screenSaverDimRunnable;
    private boolean isScreenSaverDimmed = false;

    // [Variables] sLastForegroundPresencePulseEpoch, sPresenceExecutor |
    // [Constants] PRESENCE_PULSE_THROTTLE_MS | [Dependencies] Executors |
    // [Integration Points] BaseActivityJava.onResume
    private static volatile long sLastForegroundPresencePulseEpoch = 0L;
    private static final long PRESENCE_PULSE_THROTTLE_MS = 20_000L;
    private static final java.util.concurrent.ExecutorService sPresenceExecutor = java.util.concurrent.Executors
            .newSingleThreadExecutor();

    // [Variables] themeId | [Constants] 31 | [Dependencies] ThemeManager | [Integration Points] onCreate, onResume, onConfigurationChanged, safeRecreate
    protected static int computeThemeSignature(int themeId) {
        return ThemeManager.getGradientStart(themeId) ^ (ThemeManager.getGradientEnd(themeId) * 31);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = getSharedPreferences("system_registry", Context.MODE_PRIVATE);
        ThemeManager.syncOsDynamicPalette(this);
        currentThemeId = getResolvedThemeId();
        currentThemeSignature = computeThemeSignature(currentThemeId);
        currentUiHash = prefs.getLong("ui_config_hash", 0);
        currentStage = UiArchitect.getStage(this).ordinal();
        isLandscape = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;

        // 🚀 Register Master Registry Listener for real-time synchronization
        prefs.registerOnSharedPreferenceChangeListener(this);

        super.onCreate(savedInstanceState);

        // Sync system window chrome (status bar, nav bar, window canvas) with active/OS theme palette
        try {
            if (getWindow() != null && getWindow().getDecorView() != null) {
                int primaryCanvas = getPrimaryColor();
                boolean darkActive = isDarkTheme();
                getWindow().setStatusBarColor(primaryCanvas);
                getWindow().setNavigationBarColor(primaryCanvas);
                getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(primaryCanvas));
                androidx.core.view.WindowInsetsControllerCompat ic =
                        androidx.core.view.WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
                if (ic != null) {
                    ic.setAppearanceLightStatusBars(!darkActive);
                    ic.setAppearanceLightNavigationBars(!darkActive);
                }
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    getWindow().getDecorView().setForceDarkAllowed(false);
                }
            }
        } catch (Exception ignored) {
        }

        // Initialize Python Analytics Engine
        if (!SpatialProcessor.isStartedSafe()) {
            new Thread(() -> {
                try {
                    SpatialProcessor.init(getApplicationContext());
                } catch (Exception ignored) {
                }
            }).start();
        }

        View originalRoot = createLayout();

        if (originalRoot != null) {
            android.widget.FrameLayout masterWrap = new android.widget.FrameLayout(this);
            masterWrap.setClipChildren(false);
            masterWrap.setClipToPadding(false);

            if (originalRoot instanceof android.view.ViewGroup) {
                android.view.ViewGroup vg = (android.view.ViewGroup) originalRoot;
                vg.setClipChildren(false);
                vg.setClipToPadding(false);
            }

            masterWrap.addView(originalRoot, new android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            // Shared call-by-reference help icon injection (eliminates
            // onCreate/onConfigurationChanged drift)
            reInjectHelpIcon(masterWrap);

            // 🚨 Tactical Offline Security: Red Screen Border if Internet is OFF
            reInjectOfflineBorderOverlay(masterWrap);

            setContentView(masterWrap);
            SmartFitLayoutPolicy.applySmartFit(this, masterWrap);
            if (getIntent() != null && getIntent().hasExtra(EXTRA_RESTORE_SCROLL_Y)) {
                final int restoreY = getIntent().getIntExtra(EXTRA_RESTORE_SCROLL_Y, 0);
                getIntent().removeExtra(EXTRA_RESTORE_SCROLL_Y);
                if (restoreY > 0) {
                    masterWrap.post(() -> {
                        android.widget.ScrollView sv = findFirstScrollView(masterWrap);
                        if (sv != null)
                            sv.scrollTo(0, restoreY);
                    });
                }
            }
        }

        setupLogic();
        Bundle effectiveSavedState = savedInstanceState;
        if (effectiveSavedState == null && getIntent() != null && getIntent().hasExtra("__bridge_saved_state")) {
            effectiveSavedState = getIntent().getBundleExtra("__bridge_saved_state");
            getIntent().removeExtra("__bridge_saved_state");
        }
        if (effectiveSavedState != null) {
            final int restoreSavedScrollY = effectiveSavedState.getInt("__base_scroll_y", 0);
            if (restoreSavedScrollY > 0) {
                final View contentRoot = findViewById(android.R.id.content);
                if (contentRoot != null) {
                    contentRoot.post(() -> {
                        android.widget.ScrollView sv = findFirstScrollView(contentRoot);
                        if (sv != null)
                            sv.scrollTo(0, restoreSavedScrollY);
                    });
                }
            }
            onUiRebuilt(effectiveSavedState);
        } else {
            onUiRebuilt(null);
        }
        SystemLogger.i(getClass().getSimpleName(), "Native Utility Activity Resumed.");
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        View contentRoot = findViewById(android.R.id.content);
        android.widget.ScrollView sv = findFirstScrollView(contentRoot);
        int prevScrollY = (sv != null) ? sv.getScrollY() : 0;
        outState.putInt("__base_scroll_y", prevScrollY);
        onSaveCurrentState(outState);
        outState.putBoolean("BASE_IS_LANDSCAPE", isLandscape);
    }

    // contract methods for subclasses
    protected void onSaveCurrentState(Bundle outState) {
    }

    protected void onUiRebuilt(Bundle savedState) {
    }

    /**
     * AUDIT FIX [AUD-004]: Removed redundant 1500ms polling Runnable.
     * The OnSharedPreferenceChangeListener (registered in onCreate) already handles
     * all registry changes reactively via onSharedPreferenceChanged() callback.
     * Keeping these methods for API compatibility — they are now intentional
     * no-ops.
     */
    private void startRegistryAudit() {
        // NO-OP: OnSharedPreferenceChangeListener handles all reactive updates.
        // The previous 1500ms Runnable was polling the UI thread unnecessarily.
    }

    private void stopRegistryAudit() {
        // NO-OP: Matching no-op for startRegistryAudit().
    }

    @Override
    protected void onResume() {
        super.onResume();
        isInForeground = true;

        // If this Activity was just re-launched by safeRecreate(), skip the first
        // onResume check
        // to prevent an infinite finish()+startActivity() loop.
        if (getIntent() != null && getIntent().getBooleanExtra(EXTRA_SUPPRESS_RECREATE, false)) {
            getIntent().removeExtra(EXTRA_SUPPRESS_RECREATE);
            SystemLogger.i("BaseActivityJava", "onResume: Suppressed post-recreation mismatch check.");
            scheduleScreenSaverDim();
            return;
        }

        if (prefs != null) {
            ThemeManager.syncOsDynamicPalette(this);
            int newTheme = getResolvedThemeId();
            int newSig = computeThemeSignature(newTheme);
            long newHash = prefs.getLong("ui_config_hash", 0);
            int newStage = UiArchitect.getStage(this).ordinal();
            if (newTheme != currentThemeId || newSig != currentThemeSignature || newHash != currentUiHash || newStage != currentStage) {
                SystemLogger.i("BaseActivityJava", "onResume: Theme or UI config change detected (" + currentThemeId
                        + " -> " + newTheme + "). Executing Hot-Sync.");
                currentThemeId = newTheme;
                currentThemeSignature = newSig;
                currentUiHash = newHash;
                currentStage = newStage;
                safeRecreate();
            }
        }
        registerNetworkMonitor();
        updateNetworkBorderState();
        registerMasterDataSyncReceiver();
        scheduleScreenSaverDim();

        // 💓 Instant Foreground Presence Pulse: Keep active running app ONLINE across
        // fleet mesh (Throttled 20s via Pooled Executor)
        // [Variables] now, selfAgentId, authUid, vitals, batt, db | [Constants]
        // PRESENCE_PULSE_THROTTLE_MS | [Dependencies] DeviceIdentityHelper,
        // FirebaseComm, DatabaseHelper | [Integration Points] BaseActivityJava.onResume
        long now = System.currentTimeMillis();
        if (now - sLastForegroundPresencePulseEpoch >= PRESENCE_PULSE_THROTTLE_MS) {
            sLastForegroundPresencePulseEpoch = now;
            sPresenceExecutor.execute(() -> {
                try {
                    String selfAgentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper
                            .getOrGenerateAgentId(getApplicationContext());
                    String authUid = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
                    kotlin.Pair<Integer, Boolean> vitals = com.jdroidx.jfindme.utils.DeviceIdentityHelper
                            .getResolvedBatteryAndCharging(getApplicationContext());
                    int batt = (vitals != null && vitals.getFirst() != null) ? vitals.getFirst() : 100;
                    com.jdroidx.jfindme.data.remote.FirebaseComm.syncPresencePulse(authUid != null ? authUid : "",
                            selfAgentId, batt);
                    com.jdroidx.jfindme.data.repository.DeviceRepository db = com.jdroidx.jfindme.data.repository.DeviceRepository
                            .getInstance(getApplicationContext());
                    db.updateSessionState(selfAgentId, "ONLINE");
                } catch (Exception ignored) {
                }
            });
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        isInForeground = false;
        cancelAndRestoreScreenSaverDim();
        unregisterNetworkMonitor();
        unregisterMasterDataSyncReceiver();
    }

    @Override
    protected void onStart() {
        super.onStart();
        startRegistryAudit();
    }

    @Override
    protected void onStop() {
        super.onStop();
        stopRegistryAudit();
    }

    @Override
    protected void onDestroy() {
        dismissActiveSafeDialog();
        if (prefs != null) {
            prefs.unregisterOnSharedPreferenceChangeListener(this);
        }
        if (pendingRecreateRunnable != null) {
            registryHandler.removeCallbacks(pendingRecreateRunnable);
            pendingRecreateRunnable = null;
        }
        if (registryCheckRunnable != null) {
            registryHandler.removeCallbacks(registryCheckRunnable);
            registryCheckRunnable = null;
        }
        cancelAndRestoreScreenSaverDim();
        super.onDestroy();
    }

    /**
     * Subclasses displaying critical alerts/SOS flows may override this to return false.
     */
    protected boolean allowScreenSaverDim() {
        return true;
    }

    @Override
    public void onUserInteraction() {
        super.onUserInteraction();
        if (isInForeground && allowScreenSaverDim()) {
            scheduleScreenSaverDim();
        }
    }

    private void scheduleScreenSaverDim() {
        if (screenSaverDimRunnable != null) {
            registryHandler.removeCallbacks(screenSaverDimRunnable);
        }
        if (isScreenSaverDimmed) {
            applyWindowBrightness(android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE);
            isScreenSaverDimmed = false;
        }
        if (!allowScreenSaverDim()
                || com.jdroidx.jfindme.utils.RegistryManager.getBoolean(this, "is_sos_active", false)
                || !com.jdroidx.jfindme.utils.RegistryManager.isScreenSaverEnabled(this)) {
            return;
        }
        long timeoutMs = com.jdroidx.jfindme.utils.RegistryManager.getScreenSaverTimeoutSec(this) * 1000L;
        if (screenSaverDimRunnable == null) {
            screenSaverDimRunnable = () -> {
                if (!isInForeground || isFinishing() || isDestroyed() || !allowScreenSaverDim()
                        || com.jdroidx.jfindme.utils.RegistryManager.getBoolean(this, "is_sos_active", false)) {
                    return;
                }
                if (!com.jdroidx.jfindme.utils.RegistryManager.isScreenSaverEnabled(this)) {
                    return;
                }
                if (currentActiveSafeDialog != null && currentActiveSafeDialog.isShowing()) {
                    long rescheduleMs = com.jdroidx.jfindme.utils.RegistryManager.getScreenSaverTimeoutSec(this) * 1000L;
                    registryHandler.postDelayed(screenSaverDimRunnable, rescheduleMs);
                    return;
                }
                int pct = com.jdroidx.jfindme.utils.RegistryManager.getScreenSaverBrightnessPct(this);
                float dimLevel = Math.max(0.01f, Math.min(0.50f, pct / 100.0f));
                float currentSys = android.provider.Settings.System.getInt(
                        getContentResolver(),
                        android.provider.Settings.System.SCREEN_BRIGHTNESS,
                        128) / 255.0f;
                if (currentSys <= dimLevel) {
                    return;
                }
                applyWindowBrightness(dimLevel);
                isScreenSaverDimmed = true;
            };
        }
        registryHandler.postDelayed(screenSaverDimRunnable, timeoutMs);
    }

    private void cancelAndRestoreScreenSaverDim() {
        if (screenSaverDimRunnable != null) {
            registryHandler.removeCallbacks(screenSaverDimRunnable);
        }
        if (isScreenSaverDimmed) {
            applyWindowBrightness(android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE);
            isScreenSaverDimmed = false;
        }
    }

    private void applyWindowBrightness(float brightness) {
        try {
            if (getWindow() == null) {
                return;
            }
            android.view.WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.screenBrightness = brightness;
            getWindow().setAttributes(lp);
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
        if (com.jdroidx.jfindme.utils.RegistryManager.KEY_SCREEN_SAVER_ENABLED.equals(key)
                || com.jdroidx.jfindme.utils.RegistryManager.KEY_SCREEN_SAVER_TIMEOUT_SEC.equals(key)
                || com.jdroidx.jfindme.utils.RegistryManager.KEY_SCREEN_SAVER_BRIGHTNESS_PCT.equals(key)) {
            if (isInForeground) {
                registryHandler.post(this::scheduleScreenSaverDim);
            }
            return;
        }
        if ("theme_id".equals(key)
                || "pref_system_default_theme".equals(key)
                || "pref_aesthetic_os_shade_sync".equals(key)
                || "borders_enabled".equals(key)
                || "radius_override_enabled".equals(key)
                || "radius_mode".equals(key)
                || "ui_config_hash".equals(key)
                || "stage_override".equals(key)) {
            if (!isInForeground) {
                SystemLogger.i("BaseActivityJava",
                        "Master Registry Signal: " + key + " changed (deferred: activity not in foreground).");
                return;
            }
            SystemLogger.i("BaseActivityJava", "Master Registry Signal: " + key + " changed. Executing Hot-Sync.");
            safeRecreate();
        }
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        isLandscape = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE;

        ThemeManager.syncOsDynamicPalette(this);
        int resolvedNow = ThemeManager.resolveThemeId(this);
        int sigNow = computeThemeSignature(resolvedNow);
        if (resolvedNow != currentThemeId || sigNow != currentThemeSignature) {
            SystemLogger.i("BaseActivityJava", "onConfigurationChanged: OS uiMode/palette shifted (" + currentThemeId
                    + " -> " + resolvedNow + ").");
            safeRecreate();
            return;
        }

        // 🚀 L7 Architecture Sync: Manual UI Re-Injection
        // Rebuilds the geometry hub without destroying the Activity state or memory
        // registry.
        Bundle bridge = new Bundle();
        View contentRoot = findViewById(android.R.id.content);
        android.widget.ScrollView sv = findFirstScrollView(contentRoot);
        int prevScrollY = (sv != null) ? sv.getScrollY() : 0;
        bridge.putInt("__base_scroll_y", prevScrollY);

        onSaveCurrentState(bridge);
        View originalRoot = createLayout();
        if (originalRoot != null) {
            android.widget.FrameLayout masterWrap = new android.widget.FrameLayout(this);
            masterWrap.setClipChildren(false);
            masterWrap.addView(originalRoot, new android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            // Re-inject Help Icon Hub
            reInjectHelpIcon(masterWrap);

            // Re-inject Tactical Offline Security Border
            reInjectOfflineBorderOverlay(masterWrap);

            setContentView(masterWrap);
            SmartFitLayoutPolicy.applySmartFit(this, masterWrap);
            setupLogic();
            onUiRebuilt(bridge);

            if (prevScrollY > 0) {
                masterWrap.post(() -> {
                    android.widget.ScrollView newSv = findFirstScrollView(masterWrap);
                    if (newSv != null)
                        newSv.scrollTo(0, prevScrollY);
                });
            }
        }
    }

    private boolean shouldShowFloatingControls() {
        return !(this instanceof com.jdroidx.jfindme.ui.settings.HelpSupportActivity) &&
                !(this instanceof com.jdroidx.jfindme.ui.map.MapActivity) &&
                !(this instanceof com.jdroidx.jfindme.ui.group.FamilyFriendsActivity) &&
                !(this.getClass().getSimpleName().equals("SplashActivity"));
    }

    private boolean shouldShowLandscapeSettingsControl() {
        return isLandscape &&
                shouldShowFloatingControls() &&
                !(this instanceof com.jdroidx.jfindme.ui.settings.SettingsActivity);
    }

    private int getFloatingHeaderEndMarginDp(UiArchitect.DesignStage stage) {
        if (stage == null) return 20;
        switch (stage) {
            case LIBERAL: return 40;
            case STANDARD: return 30;
            case COMPACT: return 20;
            case SLIM: return 15;
            case ULTRA_SLIM: return 10;
            default: return 20;
        }
    }

    private int getFloatingHeaderReservedEndPx() {
        if (!shouldShowFloatingControls()) return 0;
        UiArchitect.DesignStage stage = UiArchitect.getStage(this);
        int scaledSize = UiArchitect.getResponsiveIconSize(this, "ICON_SMALL");
        int mEnd = getFloatingHeaderEndMarginDp(stage);
        int gap = scale(12);
        int count = shouldShowLandscapeSettingsControl() ? 2 : 1;
        return (scaledSize * count) + (gap * (count - 1)) + scale(mEnd) + scale(10);
    }

    private void openScreenFilteredSettings() {
        android.content.Intent intent = new android.content.Intent(this, com.jdroidx.jfindme.ui.settings.SettingsActivity.class);
        intent.putExtra("SOURCE_SCREEN", getClass().getSimpleName());
        startActivity(intent);
    }

    private android.widget.ImageView createFloatingHeaderButton(int iconRes, String contentDesc,
            UiArchitect.DesignStage stage, int scaledSize, int mTop, int endMarginPx, float elevation,
            View.OnClickListener listener) {
        android.widget.ImageView btn = new android.widget.ImageView(this);
        btn.setImageResource(iconRes);
        int borderDark = ThemeManager.isDarkTheme(getResolvedThemeId()) ? getGradientEnd() : getGradientStart();
        btn.setColorFilter(borderDark);

        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        bg.setColor(getCardColor());
        bg.setStroke(scale(4), borderDark);
        btn.setBackground(bg);

        android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(scaledSize, scaledSize);
        lp.gravity = android.view.Gravity.TOP | android.view.Gravity.END;
        lp.setMargins(0, scale(mTop), endMarginPx, 0);
        btn.setLayoutParams(lp);

        int pad = Math.max(4, scaledSize / 4);
        btn.setPadding(pad, pad, pad, pad);
        btn.setClickable(true);
        btn.setFocusable(true);
        btn.setContentDescription(contentDesc);

        UiArchitect.applyNeutralShadow(this, btn, UiScalingMatrixTable.scaleElevation(stage, elevation));
        btn.setClipToOutline(true);
        btn.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        btn.setOnClickListener(listener);
        return btn;
    }

    private void reInjectHelpIcon(android.widget.FrameLayout masterWrap) {
        if (!shouldShowFloatingControls()) {
            return;
        }
        UiArchitect.DesignStage stage = UiArchitect.getStage(this);
        int scaledSize = UiArchitect.getResponsiveIconSize(this, "ICON_SMALL");
        int mTop = 20;
        int mEnd = getFloatingHeaderEndMarginDp(stage);
        float elevation = 15f;

        switch (stage) {
            case LIBERAL:
                mTop = 45;
                elevation = 40f;
                break;
            case STANDARD:
                mTop = 35;
                elevation = 25f;
                break;
            case COMPACT:
                mTop = 15;
                elevation = 15f;
                break;
            case SLIM:
                mTop = 10;
                elevation = 10f;
                break;
            case ULTRA_SLIM:
                mTop = 8;
                elevation = 5f;
                break;
        }

        int endPx = scale(mEnd);
        android.widget.ImageView globalHelpBtn = createFloatingHeaderButton(
                android.R.drawable.ic_menu_help,
                "Help & Screen Guide",
                stage, scaledSize, mTop, endPx, elevation,
                v -> triggerHelpDialog());
        masterWrap.addView(globalHelpBtn);

        if (shouldShowLandscapeSettingsControl()) {
            int settingsEndPx = endPx + scaledSize + scale(12);
            android.widget.ImageView globalSettingsBtn = createFloatingHeaderButton(
                    android.R.drawable.ic_menu_preferences,
                    "Screen Settings & Config",
                    stage, scaledSize, mTop, settingsEndPx, elevation,
                    v -> openScreenFilteredSettings());
            masterWrap.addView(globalSettingsBtn);
        }
    }

    private void reInjectOfflineBorderOverlay(android.widget.FrameLayout masterWrap) {
        if (masterWrap == null) return;
        offlineBorderOverlay = new View(this);
        android.graphics.drawable.GradientDrawable borderShape = new android.graphics.drawable.GradientDrawable();
        borderShape.setColor(Color.TRANSPARENT);
        borderShape.setStroke(scale(8), Color.parseColor("#E53935")); // Tactical Alert Red
        offlineBorderOverlay.setBackground(borderShape);
        offlineBorderOverlay.setClickable(false);
        offlineBorderOverlay.setFocusable(false);
        android.widget.FrameLayout.LayoutParams borderLp = new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        masterWrap.addView(offlineBorderOverlay, borderLp);
        updateNetworkBorderState();
    }

    private android.widget.ScrollView findFirstScrollView(View root) {
        if (root instanceof android.widget.ScrollView)
            return (android.widget.ScrollView) root;
        if (root instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) root;
            for (int i = 0; i < vg.getChildCount(); i++) {
                android.widget.ScrollView found = findFirstScrollView(vg.getChildAt(i));
                if (found != null)
                    return found;
            }
        }
        return null;
    }

    // Contract methods and utilities

    // 🦋 Master QA Enterprise Fix: OEM-safe theme & UI configuration recreation
    // Coalesces rapid multi-toggle bursts (300ms) and preserves ScrollView vertical
    // offset.
    protected void safeRecreate() {
        if (hasActiveModalDialog()) {
            SystemLogger.d("BaseActivityJava", "safeRecreate deferred: modal dialog or loader currently active.");
            return;
        }
        if (isUiRebuilding)
            return;
        if (pendingRecreateRunnable != null) {
            registryHandler.removeCallbacks(pendingRecreateRunnable);
        }
        pendingRecreateRunnable = () -> {
            if (isFinishing() || isDestroyed()) {
                isUiRebuilding = false;
                return;
            }
            isUiRebuilding = true;

            if (prefs != null) {
                currentUiHash = prefs.getLong("ui_config_hash", currentUiHash);
            }
            currentThemeId = getResolvedThemeId();
            currentThemeSignature = computeThemeSignature(currentThemeId);
            currentStage = UiArchitect.getStage(this).ordinal();

            try {
                int scrollY = 0;
                View contentRoot = findViewById(android.R.id.content);
                android.widget.ScrollView sv = findFirstScrollView(contentRoot);
                if (sv != null)
                    scrollY = sv.getScrollY();

                android.content.Intent hardwareMirror = new android.content.Intent(this, this.getClass());
                if (getIntent() != null && getIntent().getExtras() != null) {
                    hardwareMirror.putExtras(getIntent().getExtras());
                }
                if (getIntent() != null && getIntent().getAction() != null) {
                    hardwareMirror.setAction(getIntent().getAction());
                }
                if (getIntent() != null && getIntent().getData() != null) {
                    hardwareMirror.setData(getIntent().getData());
                }
                Bundle bridge = new Bundle();
                onSaveCurrentState(bridge);
                hardwareMirror.putExtra("__bridge_saved_state", bridge);
                hardwareMirror.addFlags(android.content.Intent.FLAG_ACTIVITY_NO_ANIMATION);
                hardwareMirror.putExtra(EXTRA_SUPPRESS_RECREATE, true);
                if (scrollY > 0)
                    hardwareMirror.putExtra(EXTRA_RESTORE_SCROLL_Y, scrollY);
                finish();
                overridePendingTransition(0, 0);
                startActivity(hardwareMirror);
                overridePendingTransition(0, 0);
            } catch (Exception e) {
                SystemLogger.e("BaseActivityJava", "safeRecreate failed", e);
            } finally {
                isUiRebuilding = false;
                pendingRecreateRunnable = null;
            }
        };
        registryHandler.postDelayed(pendingRecreateRunnable, 300);
    }

    protected abstract View createLayout();

    protected abstract void setupLogic();

    public void applyAccessibility(View v, String desc) {
        if (v == null)
            return;
        v.setFocusable(true);
        if (v instanceof ImageView && desc != null) {
            v.setContentDescription(desc);
        }

        // 🚀 QA Fix: Global Interaction Balancing (L7 Standard)
        // We allow FOCUS (Tab key/Enter support) but DISABLE FocusInTouchMode to
        // prevent the 'Double-Tap' bug.
        if (!(v instanceof android.widget.EditText)) {
            v.setFocusable(true);
            v.setFocusableInTouchMode(false); // Enable one-touch execution
            v.setOnKeyListener((view, keyCode, event) -> {
                if (event.getAction() == android.view.KeyEvent.ACTION_UP &&
                        (keyCode == android.view.KeyEvent.KEYCODE_ENTER
                                || keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER)) {
                    view.performClick();
                    return true;
                }
                return false;
            });
        }
    }

    protected int getResolvedThemeId() {
        return ThemeManager.resolveThemeId(this);
    }

    public int getPrimaryColor() {
        return ThemeManager.getScreenBackgroundColor(getResolvedThemeId());
    }

    public int getTextColor() {
        return ThemeManager.getTextPrimaryColor(getResolvedThemeId());
    }

    public int getAccentColor() {
        return ThemeManager.getGradientStart(getResolvedThemeId());
    } // Fallback

    public android.graphics.drawable.GradientDrawable getBorderDrawable(int color, int strokeWidth, float radius) {
        android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
        gd.setColor(android.graphics.Color.TRANSPARENT);
        gd.setStroke(strokeWidth, color);
        gd.setCornerRadius(radius);
        return gd;
    }

    public android.graphics.drawable.GradientDrawable getSolidDrawable(int color, float radius) {
        android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
        gd.setColor(color);
        gd.setCornerRadius(radius);
        return gd;
    }

    // 🧠 Native Mapping to the new Relational UI Database
    public int getCardColor() {
        return ThemeManager.getCardBackgroundColor(getResolvedThemeId());
    }

    public int getSecondaryTextColor() {
        return ThemeManager.getTextSecondaryColor(getResolvedThemeId());
    }

    public int getGradientStart() {
        return ThemeManager.getGradientStart(getResolvedThemeId());
    }

    public int getGradientEnd() {
        return ThemeManager.getGradientEnd(getResolvedThemeId());
    }

    public int getGradientMid() {
        return ThemeManager.getGradientMid(getResolvedThemeId());
    }

    public int getGradientOverlayText() {
        return ThemeManager.getBrightenedGradientOverlayColor(getResolvedThemeId());
    }

    // 🧠 QA Fix: Nav Footer Color (Frosted Pottery Match)
    public int getNavCardColor() {
        return ThemeManager.getCardBackgroundColor(getResolvedThemeId());
    }

    public boolean isDarkTheme() {
        return ThemeManager.isDarkTheme(getResolvedThemeId());
    }

    // 🧠 QA Fix: High-Density Popup Alpha (Frosted Ceramic Wash)
    protected int getPopupColor() {
        return ThemeManager.isDarkTheme(getResolvedThemeId()) ? Color.parseColor("#E6111A28")
                : Color.parseColor("#F2FFFFFF");
    }

    // 🚀 Native Access to Configured Widget Tints for Checkboxes & Radios
    protected int getWidgetTint() {
        if (prefs == null)
            return getGradientStart();
        String tintMode = prefs.getString("custom_widget_tint", "THEME");
        switch (tintMode) {
            case "WHITE":
                return android.graphics.Color.WHITE;
            case "BLACK":
                return android.graphics.Color.BLACK;
            case "GREEN":
                return android.graphics.Color.parseColor("#00E676");
            case "RED":
                return android.graphics.Color.parseColor("#FF1744");
            case "THEME":
            default:
                return getGradientStart();
        }
    }

    protected View createCompactIconButton(String text, int iconRes, View.OnClickListener listener) {
        return createCompactIconButton(text, iconRes, false, listener);
    }

    protected View createCompactIconButton(String text, int iconRes, boolean isPrimary, View.OnClickListener listener) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.HORIZONTAL);
        tile.setGravity(Gravity.CENTER);

        int sidePad = scale(12);
        int vertPad = scale(8);
        tile.setPadding(sidePad, vertPad, sidePad, vertPad);

        tile.setFocusable(true);
        tile.setClickable(true);
        tile.setOnClickListener(listener);

        UiArchitect.applyCardWithOverride(this, tile, isPrimary ? "CARD_CAPSULE_BUTTON" : "CARD_STANDARD");

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(isPrimary ? getGradientOverlayText() : getGradientMid());

        int iconSize = UiArchitect.getResponsiveIconSize(this, "ICON_TINY");
        tile.addView(icon, new LinearLayout.LayoutParams(iconSize, iconSize));

        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setGravity(Gravity.CENTER);
        tv.setTextColor(isPrimary ? getGradientOverlayText() : getTextColor());
        tv.setTextSize(UiArchitect.getResponsiveTextSize(this, "BUTTON_TEXT"));
        tv.setTypeface(null, Typeface.BOLD);
        tv.setSingleLine(true);
        tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        tv.setPadding(scale(6), 0, 0, 0);
        tile.addView(tv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        applyAccessibility(tile, text);
        tile.setFocusableInTouchMode(false);

        tile.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == android.view.KeyEvent.ACTION_UP &&
                    (keyCode == android.view.KeyEvent.KEYCODE_ENTER
                            || keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER)) {
                v.performClick();
                return true;
            }
            return false;
        });

        return tile;
    }

    private View offlineBorderOverlay;
    private android.net.ConnectivityManager.NetworkCallback networkCallback;

    public boolean isNetworkConnected() {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) getSystemService(
                    Context.CONNECTIVITY_SERVICE);
            if (cm == null)
                return true;
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                android.net.Network activeNet = cm.getActiveNetwork();
                if (activeNet == null)
                    return false;
                android.net.NetworkCapabilities caps = cm.getNetworkCapabilities(activeNet);
                return caps != null && caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET);
            } else {
                android.net.NetworkInfo info = cm.getActiveNetworkInfo();
                return info != null && info.isConnected();
            }
        } catch (Exception e) {
            return true;
        }
    }

    public void updateNetworkBorderState() {
        boolean isConnected = isNetworkConnected();
        runOnUiThread(() -> {
            if (offlineBorderOverlay != null) {
                offlineBorderOverlay.setVisibility(isConnected ? View.GONE : View.VISIBLE);
            }
        });
    }

    private void registerNetworkMonitor() {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) getSystemService(
                    Context.CONNECTIVITY_SERVICE);
            if (cm != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                if (networkCallback == null) {
                    networkCallback = new android.net.ConnectivityManager.NetworkCallback() {
                        @Override
                        public void onAvailable(android.net.Network network) {
                            updateNetworkBorderState();
                        }

                        @Override
                        public void onLost(android.net.Network network) {
                            updateNetworkBorderState();
                        }

                        @Override
                        public void onCapabilitiesChanged(android.net.Network network,
                                android.net.NetworkCapabilities networkCapabilities) {
                            updateNetworkBorderState();
                        }
                    };
                    cm.registerDefaultNetworkCallback(networkCallback);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void unregisterNetworkMonitor() {
        try {
            if (networkCallback != null) {
                android.net.ConnectivityManager cm = (android.net.ConnectivityManager) getSystemService(
                        Context.CONNECTIVITY_SERVICE);
                if (cm != null) {
                    cm.unregisterNetworkCallback(networkCallback);
                }
                networkCallback = null;
            }
        } catch (Exception ignored) {
        }
    }

    private android.content.BroadcastReceiver masterDataSyncReceiver;

    private void registerMasterDataSyncReceiver() {
        if (masterDataSyncReceiver == null) {
            masterDataSyncReceiver = new android.content.BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    if (intent != null && "com.jdroidx.jfindme.ACTION_MASTER_DATA_UPDATED".equals(intent.getAction())) {
                        // [Variables] category, changeType, entityId, senderId
                        // [Constants] EXTRA_CATEGORY, EXTRA_CHANGE_TYPE, EXTRA_ENTITY_ID,
                        // EXTRA_SENDER_ID
                        // [Dependencies] Intent, BroadcastReceiver
                        // [Integration Points] Real-time master data refresh for MapActivity and
                        // SettingsActivity
                        String category = intent.getStringExtra("EXTRA_CATEGORY");
                        if (category == null) {
                            category = intent.getStringExtra("category");
                        }
                        String changeType = intent.getStringExtra("EXTRA_CHANGE_TYPE");
                        if (changeType == null) {
                            changeType = intent.getStringExtra("change_type");
                        }
                        String entityId = intent.getStringExtra("EXTRA_ENTITY_ID");
                        if (entityId == null) {
                            entityId = intent.getStringExtra("entity_id");
                        }
                        String senderId = intent.getStringExtra("EXTRA_SENDER_ID");
                        if (senderId == null) {
                            senderId = intent.getStringExtra("sender_id");
                        }
                        onMasterDataUpdated(category, changeType, entityId, senderId);
                    }
                }
            };
            android.content.IntentFilter filter = new android.content.IntentFilter(
                    "com.jdroidx.jfindme.ACTION_MASTER_DATA_UPDATED");
            com.jdroidx.jfindme.platform.PlatformCompatibilityGateway.registerReceiverCompat(
                    this, masterDataSyncReceiver, filter, false);
        }
    }

    private void unregisterMasterDataSyncReceiver() {
        if (masterDataSyncReceiver != null) {
            try {
                unregisterReceiver(masterDataSyncReceiver);
            } catch (Exception ignored) {
            }
            masterDataSyncReceiver = null;
        }
    }

    /**
     * Open OOPS-based MVC/MVVM hook for Activity controllers to react to master
     * data mutations.
     */
    protected void onMasterDataUpdated(String category, String changeType, String entityId, String senderId) {
        SystemLogger.i("BaseActivityJava", "MasterDataSync notification received: " + category + " [" + changeType
                + "] -> " + entityId + " from " + senderId);
    }

    /**
     * 🚀 PILLAR 1: Global Theme & Geometry Subsystem Access
     */
    protected View createIconButton(String text, int iconRes, View.OnClickListener listener) {
        return createIconButton(text, iconRes, false, listener);
    }

    protected View createIconButton(String text, int iconRes, boolean isPrimary, View.OnClickListener listener) {
        UiArchitect.DesignStage stage = UiArchitect.getStage(this);

        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.HORIZONTAL);
        tile.setGravity(Gravity.CENTER_VERTICAL);

        // 🚀 L7 Optimization: Fluid Best-Fit Padding Response
        int sidePad = UiScalingMatrixTable.scalePadding(stage, 20);
        int vertPad = UiScalingMatrixTable.scalePadding(stage, 14);
        tile.setPadding(sidePad, vertPad, sidePad, vertPad);

        tile.setFocusable(true);
        tile.setClickable(true);
        tile.setOnClickListener(listener);

        // 🚀 L7 Architecture Sync: Primary Actions use Gradients, Secondary use
        // Glass/Solid
        UiArchitect.applyCardWithOverride(this, tile, isPrimary ? "CARD_CAPSULE_BUTTON" : "CARD_STANDARD");

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(isPrimary ? getGradientOverlayText() : getGradientMid());

        int iconSize = UiArchitect.getResponsiveIconSize(this, "ICON_STANDARD");
        tile.addView(icon, new LinearLayout.LayoutParams(iconSize, iconSize));

        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setGravity(Gravity.CENTER_VERTICAL | Gravity.START); // Anchor to the Left/Icon
        tv.setTextColor(isPrimary ? getGradientOverlayText() : getTextColor());

        // 🚀 L7 Optimization: Allow Text-Wrapping while keeping the Icon on the Left
        tv.setSingleLine(false);
        tv.setMaxLines(2);
        tv.setEllipsize(android.text.TextUtils.TruncateAt.END);

        // 🚀 L7 Relational Auto-Calibration: Correct font sizing for optimal density
        UiArchitect.calibrateText(this, tv, "TEXT_LABEL");

        tv.setPadding(sidePad / 2, 0, 0, 0);
        tile.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        // 🧱 QA Fix: Force One-Touch Deployment & Enter Key Logic!
        applyAccessibility(tile, text);
        tile.setFocusableInTouchMode(false); // Immediate tactile response override

        tile.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == android.view.KeyEvent.ACTION_UP &&
                    (keyCode == android.view.KeyEvent.KEYCODE_ENTER
                            || keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER)) {
                v.performClick();
                return true;
            }
            return false;
        });

        return tile;
    }

    /**
     * [Variables]: header, hPad
     * [Constants]: None
     * [Dependencies]: TextView, Typeface, UiArchitect
     * [Integration Points]: SettingsActivity, ProfileActivity,
     * PersonDetailsActivity, HistoryActivity, GeofenceActivity, HealthActivity,
     * UiConfigActivity, PrivacyActivity
     *
     * 🚀 V83 OOPS-based Base Section Header Method.
     * Inherited by all child activities, eliminating 8 duplicate implementations.
     */
    protected View createSectionHeader(String text) {
        TextView header = new TextView(this);
        header.setText(text);
        header.setTextColor(getGradientStart());
        header.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_HEADER"));
        header.setTypeface(null, Typeface.BOLD);
        int hPad = getResponsivePaddingQuota();
        header.setPadding(hPad / 2, hPad * 2, 0, hPad);
        return header;
    }

    /**
     * Standardized Grid Table Cell constructor.
     */
    protected TextView createGridCell(String text, boolean isHeader) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setPadding(scale(25), scale(20), scale(25), scale(20));
        tv.setTextColor(isHeader ? getGradientStart() : getTextColor());
        tv.setTypeface(null, isHeader ? Typeface.BOLD : Typeface.NORMAL);
        return tv;
    }

    /**
     * Standardized Small Icon constructor.
     */
    protected ImageView createSmallIcon(int res, int color, View.OnClickListener listener) {
        ImageView iv = new ImageView(this);
        iv.setImageResource(res);
        iv.setColorFilter(color);
        int pad = scale(12);
        iv.setPadding(pad, pad, pad, pad);
        if (listener != null) {
            iv.setClickable(true);
            iv.setFocusable(true);
            iv.setOnClickListener(listener);
        }
        return iv;
    }

    /**
     * Engine Utility: Paints a pristine solid white card (or dark card) with
     * premium drop shadow
     */
    public void applySolidCardGeometry(View view, int solidColor, float defaultCornerRadius) {
        UiArchitect.applyCard(this, view, "CARD_STANDARD");
    }

    /**
     * Legacy Pipeline Support
     */
    public void applyGlassmorphism(View view, int solidColor, float cornerRadius) {
        UiArchitect.applyCard(this, view, "CARD_STANDARD");
    }

    /**
     * Engine Utility: Executes the Multi-Shade Dual Gradient for Hero Headers!
     */
    public void applyLinearGradient(View view, float cornerRadius) {
        UiArchitect.applyCard(this, view, "CARD_HEADER");
    }

    /**
     * 🚀 PILLAR 4: TACTICAL ICONOGRAPHY GEOMETRY
     * Applies a solid background with a high-contrast stroke and precise corner
     * radius.
     */
    public void applyStrokeGeometry(View view, int solidColor, int strokeColor, float radius, int strokeWidth) {
        android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
        gd.setColor(solidColor);
        gd.setCornerRadius(radius);
        gd.setStroke(strokeWidth, strokeColor);
        view.setBackground(gd);
        view.setClipToOutline(true);
        view.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
    }

    // 🚀 INTERCEPT: Dynamically applies Custom Header Geometries globally across
    // the Application Matrix
    protected void applyGlobalHeaderGeometry(LinearLayout header) {
        UiArchitect.applyHeader(this, header, "HEADER_MAIN");
        applyFloatingHeaderEndPadding(header);
    }

    /**
     * Reserves trailing horizontal space on custom headers (non-gradient or custom-padded)
     * so floating Help (?) and landscape Settings (⚙) buttons never overlap header actions.
     */
    protected void applyFloatingHeaderEndPadding(View header) {
        if (header != null) {
            int reservedEnd = getFloatingHeaderReservedEndPx();
            if (reservedEnd > 0) {
                header.setPadding(
                        header.getPaddingLeft(),
                        header.getPaddingTop(),
                        header.getPaddingRight() + reservedEnd,
                        header.getPaddingBottom());
            }
        }
    }

    // 📱
    // =========================================================================================
    // 🚀 PILLAR 5: ENTERPRISE RESPONSIVE AUTO-SCALING ENGINE (MULTI-DEVICE QUOTAS)
    // =========================================================================================

    public int scale(int base) {
        return UiScalingMatrixTable.scalePadding(UiArchitect.getStage(this), base);
    }

    public float scaleText(float base) {
        return UiScalingMatrixTable.scaleText(UiArchitect.getStage(this), base, false);
    }

    public float scaleText(float base, boolean isHeader) {
        return UiScalingMatrixTable.scaleText(UiArchitect.getStage(this), base, isHeader);
    }

    public float scaleRadius(float base) {
        return UiScalingMatrixTable.scaleRadius(UiArchitect.getStage(this), base);
    }

    public int scaleIcon(int base) {
        return UiScalingMatrixTable.scaleIcon(UiArchitect.getStage(this), base);
    }

    protected int getResponsivePaddingQuota() {
        // 🚀 L7 Architecture Sync: Dynamically recalibrated for exact Screen Padding
        // metrics (User Baseline: 20px)
        return UiScalingMatrixTable.scalePadding(UiArchitect.getStage(this), 20);
    }

    protected int getResponsiveHeaderTopQuota() {
        // 🚀 L7 Architecture Sync: 45px Universal Gap Interceptor
        return UiScalingMatrixTable.getUniversalGap(UiArchitect.getStage(this));
    }

    protected int getResponsiveIconQuota() {
        return UiArchitect.getResponsiveIconSize(this, "ICON_STANDARD");
    }

    protected float getResponsiveRadiusQuota() {
        return UiArchitect.getRadiusTier(this, "RADIUS_TIER_1");
    }

    /**
     * 🚀 PILLAR 6: NATIVE COMPONENT FEEDBACK
     */
    public android.graphics.drawable.Drawable getSelectableItemBackground() {
        android.util.TypedValue outValue = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, outValue, true);
        return getResources().getDrawable(outValue.resourceId, getTheme());
    }

    protected android.widget.ArrayAdapter<String> createEnterpriseDropdownAdapter(java.util.ArrayList<String> data) {
        return new android.widget.ArrayAdapter<String>(this, 0, data) {
            private final android.widget.Filter noFilter = new android.widget.Filter() {
                @Override
                protected FilterResults performFiltering(CharSequence constraint) {
                    FilterResults results = new FilterResults();
                    results.values = data;
                    results.count = data != null ? data.size() : 0;
                    return results;
                }

                @Override
                protected void publishResults(CharSequence constraint, FilterResults results) {
                    notifyDataSetChanged();
                }

                @Override
                public CharSequence convertResultToString(Object resultValue) {
                    return resultValue != null ? resultValue.toString() : "";
                }
            };

            @Override
            public android.widget.Filter getFilter() {
                return noFilter;
            }

            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                return createEnterpriseNode(position);
            }

            @Override
            public View getDropDownView(int position, View convertView, ViewGroup parent) {
                return createEnterpriseNode(position);
            }

            private View createEnterpriseNode(int position) {
                LinearLayout layout = new LinearLayout(BaseActivityJava.this);
                layout.setOrientation(LinearLayout.VERTICAL);
                layout.setBackgroundColor(Color.TRANSPARENT); // 🚀 QA Fix: Avoid stacking washes on individual nodes

                TextView tv = new TextView(BaseActivityJava.this);
                tv.setText(getItem(position));
                tv.setTextColor(getGradientOverlayText()); // 🌈 High-Contrast Node contrasting with Popup Background
                UiArchitect.applyText(BaseActivityJava.this, tv, "TEXT_BODY");
                int p = UiScalingMatrixTable.scalePadding(UiArchitect.getStage(BaseActivityJava.this), 40);
                tv.setPadding(p, p / 2, p, p / 2);
                layout.addView(tv);

                // Physical divider strictly forced under every node
                View divider = new View(BaseActivityJava.this);
                divider.setBackgroundColor(Color.argb(40, 150, 150, 150));
                layout.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 2));

                return layout;
            }
        };
    }

    protected android.graphics.drawable.GradientDrawable createPopupBackground() {
        int themeId = getResolvedThemeId();
        int startColor = ThemeManager.getBrightenedGradientStart(themeId);
        int endColor = ThemeManager.getBrightenedGradientEnd(themeId);
        int overlayColor = ThemeManager.getBrightenedGradientOverlayColor(themeId);

        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] { startColor, endColor });
        bg.setCornerRadius(scale(18));
        boolean isLightOverlay = ThemeManager.isLightColor(overlayColor);
        bg.setStroke(scale(2),
                isLightOverlay ? Color.parseColor("#66FFFFFF") : Color.parseColor("#44000000")); // Radiant
                                                                                                              // Vibrant
                                                                                                              // Glow
                                                                                                              // Halo
        return bg;
    }

    /**
     * 🚀 Master QA Fix: Unified Theme-Aware Forensic Dialog!
     * Ensures all 'Pop Up Messages' synchronize their text colors with the L7
     * Design Registry.
     */
    public void showForensicDialog(String title, String message) {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("Dismiss", null);
        showSafeDialog(builder);
    }

    /**
     * 🛡️ Closed-Loop Interactive Confirmation Dialog (Human-in-the-Loop Safeguard)
     * For destructive or critical state changes (Unpair, Remove Geofence, Reset,
     * Signout).
     */
    public void showThemedConfirmationDialog(String title, String message, String positiveText, String negativeText,
            Runnable onConfirm, Runnable onCancel) {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(positiveText != null ? positiveText : "Confirm", (d, w) -> {
                    if (onConfirm != null)
                        onConfirm.run();
                })
                .setNegativeButton(negativeText != null ? negativeText : "Cancel", (d, w) -> {
                    if (onCancel != null)
                        onCancel.run();
                });
        showSafeDialog(builder);
    }

    // ─── SAFE DIALOG MANAGEMENT (Universal Crash & WindowLeaked Prevention) ─────

    protected android.app.Dialog currentActiveSafeDialog = null;

    public boolean hasActiveModalDialog() {
        return (currentActiveSafeDialog != null && currentActiveSafeDialog.isShowing())
                || com.jdroidx.jfindme.utils.AngelLoader.isShowing(this);
    }

    public synchronized void showSafeDialog(android.app.Dialog dialog) {
        if (dialog == null)
            return;
        if (isFinishing() || isDestroyed())
            return;
        dismissActiveSafeDialog();
        try {
            currentActiveSafeDialog = dialog;
            dialog.show();
            if (dialog instanceof android.app.AlertDialog) {
                applyDialogTheme((android.app.AlertDialog) dialog);
            } else if (dialog instanceof androidx.appcompat.app.AlertDialog) {
                applyDialogTheme((androidx.appcompat.app.AlertDialog) dialog);
            }
        } catch (Exception e) {
            SystemLogger.e("BaseActivityJava", "showSafeDialog failed: " + e.getMessage());
        }
    }

    public synchronized android.app.AlertDialog showSafeDialog(android.app.AlertDialog.Builder builder) {
        if (builder == null || isFinishing() || isDestroyed())
            return null;
        try {
            android.app.AlertDialog dialog = builder.create();
            showSafeDialog((android.app.Dialog) dialog);
            return dialog;
        } catch (Exception e) {
            SystemLogger.e("BaseActivityJava", "showSafeDialog builder failed: " + e.getMessage(), e);
            return null;
        }
    }

    public synchronized androidx.appcompat.app.AlertDialog showSafeDialog(
            androidx.appcompat.app.AlertDialog.Builder builder) {
        if (builder == null || isFinishing() || isDestroyed())
            return null;
        try {
            androidx.appcompat.app.AlertDialog dialog = builder.create();
            showSafeDialog((android.app.Dialog) dialog);
            return dialog;
        } catch (Exception e) {
            SystemLogger.e("BaseActivityJava", "showSafeDialog appcompat builder failed: " + e.getMessage(), e);
            return null;
        }
    }

    /**
     * Universal static dialog bridge routing any Activity caller cleanly through
     * BaseActivityJava.showSafeDialog when available.
     */
    public static void showSafeAlert(android.app.Activity activity, android.app.AlertDialog.Builder builder) {
        if (activity == null || builder == null || activity.isFinishing() || activity.isDestroyed())
            return;
        if (activity instanceof BaseActivityJava) {
            ((BaseActivityJava) activity).showSafeDialog(builder);
        } else {
            try {
                builder.show();
            } catch (Exception e) {
                SystemLogger.e("BaseActivityJava", "showSafeAlert failed: " + e.getMessage());
            }
        }
    }

    /**
     * Universal static AppCompat dialog bridge routing any Activity caller safely
     * through BaseActivityJava.showSafeDialog.
     */
    public static void showSafeAlert(android.app.Activity activity,
            androidx.appcompat.app.AlertDialog.Builder builder) {
        if (activity == null || builder == null || activity.isFinishing() || activity.isDestroyed())
            return;
        if (activity instanceof BaseActivityJava) {
            ((BaseActivityJava) activity).showSafeDialog(builder);
        } else {
            try {
                builder.show();
            } catch (Exception e) {
                SystemLogger.e("BaseActivityJava", "showSafeAlert appcompat failed: " + e.getMessage());
            }
        }
    }

    /**
     * Nested child dialog bridge that preserves any open parent dialog while
     * enforcing lifecycle safety and L7 theme styling.
     */
    public static android.app.AlertDialog showNestedSafeAlert(android.app.Activity activity,
            android.app.AlertDialog.Builder builder) {
        if (activity == null || builder == null || activity.isFinishing() || activity.isDestroyed())
            return null;
        try {
            android.app.AlertDialog dialog = builder.create();
            dialog.show();
            if (activity instanceof BaseActivityJava) {
                ((BaseActivityJava) activity).applyDialogTheme(dialog);
            }
            return dialog;
        } catch (Exception e) {
            SystemLogger.e("BaseActivityJava", "showNestedSafeAlert failed: " + e.getMessage());
            return null;
        }
    }

    /**
     * Styles any EditText placed inside a themed dialog for high-contrast
     * visibility in both Light and Dark themes.
     */
    public android.widget.EditText styleDialogInput(android.widget.EditText et) {
        if (et == null)
            return null;
        int overlayColor = getGradientOverlayText();
        boolean isLightOverlay = ThemeManager.isLightColor(overlayColor);
        int pad = scale(18);
        et.setPadding(pad, scale(14), pad, scale(14));
        et.setTextColor(overlayColor);
        et.setHintTextColor(isLightOverlay ? Color.parseColor("#B3FFFFFF") : Color.parseColor("#64748B"));
        et.setBackground(getSolidDrawable(
                isLightOverlay ? Color.parseColor("#26FFFFFF") : Color.parseColor("#1F000000"),
                scaleRadius(18f)));
        return et;
    }

    /**
     * Wraps a styled EditText inside a balanced horizontal-margin FrameLayout
     * container for modal prompts.
     */
    public android.widget.FrameLayout createDialogInputContainer(android.widget.EditText input) {
        styleDialogInput(input);
        int pad = (int) (18 * getResources().getDisplayMetrics().density);
        android.widget.FrameLayout container = new android.widget.FrameLayout(this);
        android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = pad;
        lp.rightMargin = pad;
        input.setLayoutParams(lp);
        container.addView(input);
        return container;
    }

    public synchronized void dismissActiveSafeDialog() {
        if (currentActiveSafeDialog != null && currentActiveSafeDialog.isShowing()) {
            try {
                currentActiveSafeDialog.dismiss();
            } catch (Exception ignored) {
            }
        }
        currentActiveSafeDialog = null;
    }

    /**
     * 🛡️ Themed Action Dialog with single closed-loop callback
     */
    public void showThemedActionDialog(String title, String message, String positiveText, Runnable onConfirm) {
        showThemedConfirmationDialog(title, message, positiveText, "Cancel", onConfirm, null);
    }

    public void applyDialogTheme(android.app.AlertDialog dialog) {
        if (dialog == null)
            return;
        applyCommonDialogStyling(
                dialog,
                dialog.getWindow(),
                dialog.findViewById(getResources().getIdentifier("alertTitle", "id", "android")),
                dialog.findViewById(android.R.id.message),
                dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE),
                dialog.getButton(android.app.AlertDialog.BUTTON_NEGATIVE),
                dialog.getButton(android.app.AlertDialog.BUTTON_NEUTRAL),
                dialog.getListView(),
                dialog.findViewById(getResources().getIdentifier("parentPanel", "id", "android")),
                "android");
    }

    public void applyDialogTheme(androidx.appcompat.app.AlertDialog dialog) {
        if (dialog == null)
            return;
        String appPkg = getPackageName();
        android.widget.TextView titleTv = dialog.findViewById(getResources().getIdentifier("alertTitle", "id", appPkg));
        if (titleTv == null)
            titleTv = dialog.findViewById(getResources().getIdentifier("alertTitle", "id", "android"));
        android.view.View parentPanel = dialog.findViewById(getResources().getIdentifier("parentPanel", "id", appPkg));
        if (parentPanel == null)
            parentPanel = dialog.findViewById(getResources().getIdentifier("parentPanel", "id", "android"));
        applyCommonDialogStyling(
                dialog,
                dialog.getWindow(),
                titleTv,
                dialog.findViewById(android.R.id.message),
                dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE),
                dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_NEGATIVE),
                dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_NEUTRAL),
                dialog.getListView(),
                parentPanel,
                appPkg);
    }

    private void applyCommonDialogStyling(
            android.app.Dialog dialog,
            android.view.Window window,
            TextView titleTv,
            TextView messageTv,
            android.widget.Button btnPos,
            android.widget.Button btnNeg,
            android.widget.Button btnNeu,
            android.widget.ListView listView,
            View parentPanel,
            String resPkg) {
        if (dialog == null)
            return;
        int themeId = getResolvedThemeId();
        int overlayColor = ThemeManager.getBrightenedGradientOverlayColor(themeId);

        if (titleTv != null) {
            titleTv.setTextColor(overlayColor);
            titleTv.setTypeface(null, Typeface.BOLD);
        }

        if (messageTv != null) {
            messageTv.setTextColor(overlayColor);
            messageTv.setAlpha(0.92f);
            messageTv.setLineSpacing(4f, 1.15f);
        }

        float density = getResources().getDisplayMetrics().density;
        int accentColor = ThemeManager.getGradientStart(themeId);
        int accentContrast = ThemeManager.getContrastTextColor(accentColor);
        int lipAccent = (accentColor & 0x00FFFFFF) | 0x99000000;

        if (btnPos != null) {
            CharSequence posLabel = btnPos.getText();
            int posFill = (posLabel != null && (posLabel.toString().toUpperCase(java.util.Locale.ROOT).contains("PURGE")
                    || posLabel.toString().toUpperCase(java.util.Locale.ROOT).contains("DELETE")
                    || posLabel.toString().toUpperCase(java.util.Locale.ROOT).contains("UNLINK")
                    || posLabel.toString().toUpperCase(java.util.Locale.ROOT).contains("REMOVE")))
                    ? 0xFFEF4444 : accentColor;
            int posLip = (posFill == 0xFFEF4444) ? 0xFFB91C1C : lipAccent;
            int posText = (posFill == 0xFFEF4444) ? Color.WHITE : accentContrast;
            UiArchitect.apply3DRoundedDialogButton(btnPos, posFill, posLip, posFill, posText, density);
        }
        if (btnNeg != null) {
            boolean isLightOverlay = ThemeManager.isLightColor(overlayColor);
            int negFill = isLightOverlay ? 0x26FFFFFF : 0x1A0F172A;
            int negLip = isLightOverlay ? 0x44000000 : 0x3364748B;
            int negStroke = isLightOverlay ? 0x66FFFFFF : 0x5564748B;
            UiArchitect.apply3DRoundedDialogButton(btnNeg, negFill, negLip, negStroke, overlayColor, density);
        }
        if (btnNeu != null) {
            UiArchitect.apply3DRoundedDialogButton(btnNeu, 0x26F59E0B, 0x66B45309, 0xFFF59E0B, overlayColor, density);
        }

        if (listView != null) {
            listView.setBackgroundColor(Color.TRANSPARENT);
            listView.setCacheColorHint(Color.TRANSPARENT);
            listView.setDivider(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            listView.setDividerHeight(scale(6));
            int lvPad = scale(6);
            listView.setPadding(lvPad, lvPad, lvPad, lvPad);
            listView.setClipToPadding(false);
            listView.setOnHierarchyChangeListener(new android.view.ViewGroup.OnHierarchyChangeListener() {
                @Override
                public void onChildViewAdded(View parent, View child) {
                    applyDialogRowContrast(child, overlayColor);
                }

                @Override
                public void onChildViewRemoved(View parent, View child) {
                }
            });
            for (int i = 0; i < listView.getChildCount(); i++) {
                applyDialogRowContrast(listView.getChildAt(i), overlayColor);
            }
        }

        if (window != null) {
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            window.setDimAmount(0.60f);
        }

        if (parentPanel != null) {
            parentPanel.setBackground(createPopupBackground());
            int pad = scale(12);
            parentPanel.setPadding(pad, pad, pad, pad);
        } else if (window != null) {
            window.setBackgroundDrawable(createPopupBackground());
        }

        int[] subPanelIds = new int[] {
                getResources().getIdentifier("topPanel", "id", resPkg),
                getResources().getIdentifier("contentPanel", "id", resPkg),
                getResources().getIdentifier("buttonPanel", "id", resPkg),
                getResources().getIdentifier("customPanel", "id", resPkg),
                getResources().getIdentifier("topPanel", "id", "android"),
                getResources().getIdentifier("contentPanel", "id", "android"),
                getResources().getIdentifier("buttonPanel", "id", "android"),
                getResources().getIdentifier("customPanel", "id", "android")
        };
        for (int pId : subPanelIds) {
            if (pId != 0) {
                View panel = dialog.findViewById(pId);
                if (panel != null) {
                    panel.setBackgroundColor(Color.TRANSPARENT);
                }
            }
        }
    }

    /**
     * Recursively enforces theme-matched text & radio/checkbox tint inside
     * AlertDialog ListView rows.
     */
    private void applyDialogRowContrast(View view, int textColor) {
        if (view == null)
            return;
        if (view instanceof android.widget.CheckedTextView) {
            android.widget.CheckedTextView ctv = (android.widget.CheckedTextView) view;
            CharSequence cs = ctv.getText();
            UiArchitect.apply3DRoundedListRow(this, ctv, cs != null ? cs.toString() : "", textColor);
        } else if (view instanceof TextView) {
            CharSequence cs = ((TextView) view).getText();
            UiArchitect.apply3DRoundedListRow(this, view, cs != null ? cs.toString() : "", textColor);
        } else if (view instanceof android.widget.CompoundButton) {
            android.widget.CompoundButton cb = (android.widget.CompoundButton) view;
            cb.setTextColor(textColor);
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
                cb.setButtonTintList(android.content.res.ColorStateList.valueOf(textColor));
            }
        } else if (view instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) view;
            for (int i = 0; i < vg.getChildCount(); i++) {
                applyDialogRowContrast(vg.getChildAt(i), textColor);
            }
        }
    }

    /**
     * 💡 UNIVERSAL CONTEXTUAL HELP ENGINE (Human-in-the-Loop Advisor)
     * Automatically inspects the current screen context and provides comprehensive
     * guidance, hints, and actionable tips.
     */
    protected void triggerHelpDialog() {
        String screenClass = getClass().getSimpleName();
        String title = "💡 HOW THIS SCREEN WORKS";
        StringBuilder msg = new StringBuilder();

        switch (screenClass) {
            case "FamilyFriendsActivity":
                title = "👥 FAMILY & FRIENDS GUIDE";
                msg.append(
                        "👑 HIERARCHY TREE:\n• Top card represents your host anchor.\n• Lower cards represent verified family members and friends.\n\n");
                msg.append(
                        "🟢 ONLINE / 🔴 OFFLINE / ⚪ GREY MODE:\n• Online members stream real-time GPS & battery stats.\n• Offline/unlinked members appear in Grey Mode with faded opacity and desaturated avatars.\n\n");
                msg.append(
                        "⚡ 1-TAP QUICK ACTIONS:\n• Tap any card to track on Live Map, trigger acoustic sirens, assign safe zones, edit dossiers, or unlink devices.");
                break;

            case "NetworkGatewayActivity":
                title = "🌐 NETWORK GATEWAY & PAIRING GUIDE";
                msg.append(
                        "🔗 ACTIVE ROSTER TAB:\n• Displays all connected nodes and allows instant purging or dossier inspection.\n\n");
                msg.append(
                        "☁️ REMOTE CLOUD TAB:\n• Generates dynamic 6-digit Cloud Pairing PINs & QR codes to link distant family members over the internet.\n\n");
                msg.append(
                        "📶 NEARBY P2P TAB:\n• Generates 8-digit Local Tokens for fast offline Wi-Fi / Bluetooth handshakes.");
                break;

            case "GeofenceActivity":
                title = "🛡️ SAFE ZONE & GEOFENCING GUIDE";
                msg.append("📍 MAP ANCHOR:\n• Tap anywhere on the map to set a perimeter epicenter.\n\n");
                msg.append(
                        "⭕ RADIUS & ROLE:\n• Adjust the slider between 50m to 5000m and assign to a specific device.\n\n");
                msg.append(
                        "🚨 TRANSITION ALERTS:\n• Automatic push alerts and acoustic sirens trigger when assigned devices enter or exit the perimeter.");
                break;

            case "HistoryActivity":
                title = "📜 LOCATION HISTORY GUIDE";
                msg.append("📅 TIMELINE AUDIT:\n• Browse historical paths, timestamps, speed, and battery logs.\n\n");
                msg.append(
                        "🗺️ PATH REPLAY:\n• View continuous movement polylines plotted across the map with time markers.");
                break;

            case "UiConfigActivity":
                title = "🎨 THEMES & DISPLAY GUIDE";
                msg.append("🌈 12 CURATED THEMES:\n• Select from dual-sphere mineral and ceramic color themes.\n\n");
                msg.append(
                        "🌓 SYSTEM DEFAULT SYNC:\n• Check 'System Default Theme' to automatically follow your Android OS Dark / Light mode.");
                break;

            case "ProfileActivity":
            case "PersonDetailsActivity":
                title = "👤 DOSSIER & PROFILE GUIDE";
                msg.append("🖼️ AVATAR SELECTION:\n• Choose from 50 HD avatars or upload a custom photo.\n\n");
                msg.append(
                        "🛡️ EMERGENCY NOTE:\n• Add emergency contact info and medical notes synced across the circle.");
                break;

            default:
                title = "💡 SENTINEL HELP & GUIDANCE";
                msg.append(
                        "🛡️ jFindMe - Butterfly - Sentinel continuously safeguards your circle with AES-256 encrypted peer-to-peer telemetry.\n\n");
                msg.append(
                        "• Use the bottom navigation to jump between Live Map, SafeZones, Roster, and System Logs.\n");
                msg.append("• For technical assistance or bug reports, visit Help & Support in Settings.");
                break;
        }

        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(msg.toString())
                .setPositiveButton("GOT IT", null)
                .show();

        applyDialogTheme(dialog);
    }

    /**
     * 🛰️ L7 UNIVERSAL ADVISOR: Contextual Help Portal
     */
    protected void showHelpDialog(android.content.Context context, String featureKey) {
        triggerHelpDialog();
    }

    /**
     * 👑 Universal Validation Alert Popup
     */
    public void showValidationDialog(String title, String message) {
        UiArchitect.showActionableValidationDialog(this, title, message, "OK", null, null, null);
    }

    /**
     * 👑 Universal Action Confirmation Dialog with Options
     */
    public void showConfirmationDialog(String title, String message, String confirmBtn, String cancelBtn,
            Runnable onConfirm, Runnable onCancel) {
        UiArchitect.showActionableValidationDialog(this, title, message, confirmBtn, cancelBtn, onConfirm, onCancel);
    }

    /**
     * 👑 Universal Popup Notification with Selectable Options
     */
    public void showNotificationOptionsDialog(String title, String message, String[] options,
            UiArchitect.OptionSelectedCallback listener) {
        UiArchitect.showOptionsDialog(this, title, options, -1, listener);
    }

    /**
     * 👑 Universal Interactive Switch Row (On/Off)
     */
    public View createInteractiveSwitch(String title, String subtitle, boolean initialChecked,
            android.widget.CompoundButton.OnCheckedChangeListener listener) {
        return UiArchitect.createInteractiveSwitch(this, title, subtitle, initialChecked, listener);
    }

    /**
     * 👑 Universal Segmented Multi-Toggle Switcher
     */
    public View createSegmentedToggle(String[] segments, int initialIndex,
            UiArchitect.OptionSelectedCallback listener) {
        return UiArchitect.createSegmentedToggle(this, segments, initialIndex, listener);
    }

    /**
     * 👑 Universal Dropdown List Box with Selection Anchor
     */
    public View createDropdownListBox(String label, String[] items, int selectedIndex,
            UiArchitect.OptionSelectedCallback listener) {
        return UiArchitect.createDropdownListBox(this, label, items, selectedIndex, listener);
    }

    /**
     * 👑 Universal Slide-In Notification Banner from Bottom-Right
     */
    public void showSlideNotification(String title, String message, int iconRes, int accentColor, String actionText,
            Runnable onAction) {
        UiArchitect.showSlideNotification(this, title, message, iconRes, accentColor, actionText, onAction);
    }

    /**
     * 👑 Universal Tactical Color Resolver from colors_tactical.xml
     */
    public int getTacticalColor(int colorResId) {
        return androidx.core.content.ContextCompat.getColor(this, colorResId);
    }

    /**
     * 👑 Universal Slide-In Notification Banner by Resource IDs
     */
    public void showSlideNotification(int titleResId, int messageResId) {
        showSlideNotification(getString(titleResId), getString(messageResId), 0, getAccentColor(), null, null);
    }

    /**
     * 👑 Universal Animated View Flipper
     */
    public android.widget.ViewFlipper createAnimatedFlipper(View... views) {
        return UiArchitect.createAnimatedFlipper(this, views);
    }

    /**
     * 👑 Universal Validated Text Input Box with Real-time Feedback
     */
    public UiArchitect.ValidatedInputComponent createValidatedInputBox(String label, String hint, int iconRes,
            UiArchitect.TextValidator validator) {
        return UiArchitect.createValidatedInputBox(this, label, hint, iconRes, validator);
    }

    /**
     * 👑 Universal Interactive Detail List Box
     */
    public View createInteractiveDetailListBox(String headerTitle, java.util.List<UiArchitect.DetailListItem> items) {
        return UiArchitect.createInteractiveDetailListBox(this, headerTitle, items);
    }

    /**
     * 👑 Universal Multi-Choice Options Condition Dialog
     */
    public void showMultiChoiceOptionsDialog(String title, String[] items, boolean[] checkedItems,
            UiArchitect.MultiChoiceCallback callback) {
        UiArchitect.showMultiChoiceOptionsDialog(this, title, items, checkedItems, callback);
    }

    /**
     * 👑 Universal Actionable Validation Dialog with Condition Notification
     */
    public void showActionableValidationDialog(String title, String message, String actionBtn, String dismissBtn,
            Runnable onAction, Runnable onDismiss) {
        UiArchitect.showActionableValidationDialog(this, title, message, actionBtn, dismissBtn, onAction, onDismiss);
    }

    /**
     * 👑 Universal Left/Right Binary Toggle
     */
    public View createSegmentedToggle(String leftOption, String rightOption, boolean isLeftSelected,
            UiArchitect.OnToggleChangeListener listener) {
        return UiArchitect.createSegmentedToggle(this, leftOption, rightOption, isLeftSelected, listener);
    }

    /**
     * 👑 Universal Rich Options Dialog
     */
    public void showRichOptionsDialog(String title, UiArchitect.OptionItem[] items,
            UiArchitect.OptionSelectedCallback callback) {
        UiArchitect.showRichOptionsDialog(this, title, items, callback);
    }

    /**
     * 👑 Universal Grouped Options Dialog (Contextual Sections)
     */
    public void showGroupedOptionsDialog(String title, UiArchitect.OptionGroup[] groups,
            UiArchitect.OptionSelectedCallback callback) {
        UiArchitect.showGroupedOptionsDialog(this, title, groups, callback);
    }
}
