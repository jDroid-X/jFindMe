package com.jdroidx.jfindme.ui.alert;

import android.app.KeyguardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import com.jdroidx.jfindme.data.local.tables.SirenExecutionAuditTable;
import com.jdroidx.jfindme.engine.alert.AcousticBeaconEngine;
import com.jdroidx.jfindme.ui.base.ThemeManager;
import com.jdroidx.jfindme.ui.base.UiArchitect;
import com.jdroidx.jfindme.utils.SystemLogger;

/**
 * ============================================================================
 * [Variables]          : countDownTimer, tvCountdown, sirenAuditId
 * [Constants]          : TAG = "AcousticSirenActivity"
 * [Dependencies]       : AcousticBeaconEngine, NavigationContracts, DeviceRepository
 * [Integration Points] : FCMService, FamilyFriendsActivity, SirenExecutionAuditTable
 * ============================================================================
 * AcousticSirenActivity: Full-screen emergency alarm screen triggered remotely by a guardian.
 * Wakes up device, bypasses lockscreen, and allows one-tap dismissal.
 */
public class AcousticSirenActivity extends AppCompatActivity {

    private static final String TAG = "AcousticSirenActivity";
    private CountDownTimer countDownTimer;
    private TextView tvCountdown;
    private long sirenAuditId = -1L;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Turn screen on and show over lock screen
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
            KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
            if (km != null) {
                km.requestDismissKeyguard(this, null);
            }
        } else {
            getWindow().addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED |
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD |
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON |
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            );
        }

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        String initiator = getIntent().getStringExtra(com.jdroidx.jfindme.ui.navigation.NavigationContracts.EXTRA_INITIATOR_NAME);
        if (initiator == null || initiator.isEmpty()) initiator = "Family Guardian";
        int defaultDuration = com.jdroidx.jfindme.utils.RegistryManager.getSirenDurationSec(this);
        int durationSec = getIntent().getIntExtra(com.jdroidx.jfindme.ui.navigation.NavigationContracts.EXTRA_DURATION_SEC, defaultDuration);

        try {
            sirenAuditId = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(this).recordSirenStart(
                initiator,
                SirenExecutionAuditTable.SOURCE_REMOTE_FCM,
                durationSec
            );
        } catch (Exception e) {
            SystemLogger.w(TAG, "Failed to audit siren start: " + e.getMessage());
        }

        setContentView(buildLayout(initiator, durationSec));
    }

    private View buildLayout(String initiator, int durationSec) {
        int resolvedTheme = ThemeManager.resolveThemeId(this);
        int bgColor = ThemeManager.getScreenBackgroundColor(resolvedTheme);
        int primaryText = ThemeManager.getContrastTextColor(bgColor);
        int secondaryText = ThemeManager.getContrastSecondaryColor(bgColor);

        int scrPad = UiArchitect.getScreenPaddingPx(this);
        int cardPad = UiArchitect.getCardPaddingPx(this);
        int gapPx = UiArchitect.getSectionGapPx(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(bgColor);
        root.setPadding(scrPad, scrPad, scrPad, scrPad);

        // Emergency Flashing Icon Card
        LinearLayout iconCard = new LinearLayout(this);
        iconCard.setOrientation(LinearLayout.VERTICAL);
        iconCard.setGravity(Gravity.CENTER);
        iconCard.setPadding(cardPad, cardPad, cardPad, cardPad);

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setShape(GradientDrawable.OVAL);
        int sirenFill = Color.parseColor("#DC2626"); // Crimson Red
        cardBg.setColor(sirenFill);
        cardBg.setStroke(Math.max(2, UiArchitect.getUnifiedBorderWidth(this)), Color.parseColor("#FCA5A5"));
        iconCard.setBackground(cardBg);

        ImageView sirenIcon = new ImageView(this);
        sirenIcon.setImageResource(android.R.drawable.ic_lock_idle_alarm);
        sirenIcon.setColorFilter(ThemeManager.getContrastTextColor(sirenFill));
        int sirenIconSize = UiArchitect.getResponsiveIconSize(this, "ICON_LARGE");
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(sirenIconSize, sirenIconSize);
        iconCard.addView(sirenIcon, iconParams);

        root.addView(iconCard);

        // Title (Contrast-verified against active Light/Dark theme background)
        TextView tvTitle = new TextView(this);
        tvTitle.setText(getString(com.jdroidx.jfindme.R.string.title_acousticsiren_acoustic_siren_active));
        tvTitle.setTextColor(ThemeManager.isLightColor(bgColor)
                ? Color.parseColor("#B91C1C")
                : Color.parseColor("#FCA5A5"));
        tvTitle.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_HEADER"));
        tvTitle.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tvTitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        titleParams.topMargin = gapPx;
        root.addView(tvTitle, titleParams);

        // Subtitle / Initiator
        TextView tvSub = new TextView(this);
        tvSub.setText("Remotely triggered by " + initiator + "\nPlaying at 100% volume to locate device");
        tvSub.setTextColor(primaryText);
        tvSub.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_BODY"));
        tvSub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        subParams.topMargin = 16;
        root.addView(tvSub, subParams);

        // Countdown Timer View
        tvCountdown = new TextView(this);
        tvCountdown.setText("Auto-silencing in " + durationSec + "s");
        tvCountdown.setTextColor(secondaryText);
        tvCountdown.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_SUB"));
        tvCountdown.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams cdParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        cdParams.topMargin = 24;
        root.addView(tvCountdown, cdParams);

        // Start Countdown Timer
        countDownTimer = new CountDownTimer(durationSec * 1000L, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                if (tvCountdown != null) {
                    tvCountdown.setText("Auto-silencing in " + (millisUntilFinished / 1000) + "s");
                }
            }

            @Override
            public void onFinish() {
                finishAndDismiss();
            }
        }.start();

        // 1-Tap Dismiss Card (No standard Button widget per UI rules)
        LinearLayout btnDismiss = new LinearLayout(this);
        btnDismiss.setOrientation(LinearLayout.HORIZONTAL);
        btnDismiss.setGravity(Gravity.CENTER);
        btnDismiss.setPadding(32, 28, 32, 28);

        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setCornerRadius(24f);
        btnBg.setColor(Color.parseColor("#22C55E")); // Emerald Green
        btnDismiss.setBackground(btnBg);

        ImageView checkIcon = new ImageView(this);
        checkIcon.setImageResource(android.R.drawable.checkbox_on_background);
        checkIcon.setColorFilter(Color.WHITE);
        int chkSize = UiArchitect.getResponsiveIconSize(this, "ICON_TINY");
        btnDismiss.addView(checkIcon, new LinearLayout.LayoutParams(chkSize, chkSize));

        TextView tvDismiss = new TextView(this);
        tvDismiss.setText("  SILENCE & DISMISS");
        tvDismiss.setTextColor(Color.WHITE);
        tvDismiss.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_TITLE"));
        tvDismiss.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        btnDismiss.addView(tvDismiss);

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        btnParams.topMargin = 48;
        btnParams.leftMargin = 32;
        btnParams.rightMargin = 32;
        btnDismiss.setLayoutParams(btnParams);

        btnDismiss.setOnClickListener(v -> finishAndDismiss());

        root.addView(btnDismiss);

        return root;
    }

    private void finishAndDismiss() {
        SystemLogger.i(TAG, "Dismissing acoustic siren from UI.");
        if (countDownTimer != null) {
            countDownTimer.cancel();
            countDownTimer = null;
        }
        if (sirenAuditId != -1L) {
            try {
                com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(this).resolveSiren(
                    sirenAuditId,
                    false,
                    0.0,
                    0
                );
            } catch (Exception e) {
                SystemLogger.w(TAG, "Failed to audit siren resolution: " + e.getMessage());
            }
            sirenAuditId = -1L;
        }
        AcousticBeaconEngine.stopSiren(this);
        AcousticBeaconEngine.stopVibration(this);
        finish();
    }

    // [Variables] None | [Constants] None | [Dependencies] finishAndDismiss | [Integration Points] Deterministic Navigation Back Dispatch
    @Override
    public void onBackPressed() {
        finishAndDismiss();
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (countDownTimer != null) {
            countDownTimer.cancel();
            countDownTimer = null;
        }
        if (!isChangingConfigurations()) {
            AcousticBeaconEngine.stopSiren(this);
            AcousticBeaconEngine.stopVibration(this);
        }
        super.onDestroy();
    }
}
