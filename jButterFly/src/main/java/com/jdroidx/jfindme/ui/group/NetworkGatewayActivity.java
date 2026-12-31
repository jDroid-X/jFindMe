package com.jdroidx.jfindme.ui.group;

import android.app.AlertDialog;
import android.content.ClipboardManager;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.InputFilter;
import android.transition.AutoTransition;
import android.transition.TransitionManager;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.lifecycle.ViewModelProvider;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.ValueEventListener;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.common.BitMatrix;
import com.journeyapps.barcodescanner.BarcodeEncoder;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import com.jdroidx.jfindme.data.local.DatabaseHelper;
import com.jdroidx.jfindme.data.model.UserLocation;
import com.jdroidx.jfindme.data.remote.FirebaseComm;
import com.jdroidx.jfindme.data.repository.PairingRepository;
import com.jdroidx.jfindme.engine.sync.FirebasePairingManager;
import com.jdroidx.jfindme.engine.sync.LocalPairingManager;
import com.jdroidx.jfindme.ui.base.BaseActivityJava;
import com.jdroidx.jfindme.ui.base.UiArchitect;
import com.jdroidx.jfindme.ui.map.MapActivity;
import com.jdroidx.jfindme.utils.AvatarLoader;
import com.jdroidx.jfindme.utils.DeviceIdentityHelper;
import com.jdroidx.jfindme.utils.RegistryManager;
import com.jdroidx.jfindme.utils.SystemLogger;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 🔗 UNIFIED ENTERPRISE NETWORK GATEWAY SCREEN (L7 MVVM / Clean Architecture)
 * Modernized Space Management & Layout (Phases 1-3 Complete):
 * 1. Roster Tab as FIRST item with prominent font sizing and dynamic search.
 * 2. High-Density, Ultra-Compact Owner Identity Banner.
 * 3. Symmetrical 2x2 Grid for Host Session:
 *    - R1C1: Square Action Button ("GENERATE CLOUD PIN" / "BROADCAST LOCAL TOKEN")
 *    - R1C2: Square QR Code Box (Matching proportional size)
 *    - R2C1: Copy & Share Buttons side-by-side
 *    - R2C2: Monospace Code Display Text
 * 4. Closed-Loop SSOT SQLite + Firebase Parity and reactive ViewModel binding.
 */
public class NetworkGatewayActivity extends BaseActivityJava {

    private static final String TAG = "NetworkGatewayActivity";

    // Tab Constants: ROSTER IS FIRST TAB
    public static final int TAB_ACTIVE_ROSTER = 0;
    public static final int TAB_REMOTE_CLOUD = 1;
    public static final int TAB_NEARBY_P2P = 2;
    private int selectedTab = TAB_ACTIVE_ROSTER;

    // UI Tab Containers & Segment Buttons
    private LinearLayout tabRemoteBtn, tabNearbyBtn;
    private TextView tvTabRemote, tvTabNearby;
    private LinearLayout panelRoster, panelRemote, panelNearby;
    private LinearLayout rosterContainer;
    private LinearLayout masterScrollRoot;
    private ImageView ownerAvatarView;
    private TextView ownerNameView;
    private TextView ownerMetaView;

    // Option A (Remote Cloud) Fields
    private TextView tvCode, tvSyncStatus, tvTtlChip;
    private ProgressBar pbCodeLoading;
    private ImageView ivQrCode;
    private View qrPlaceholderCloud;
    private EditText etCode;

    // Option B (Nearby P2P) Fields
    private TextView tvLocalCode, tvLocalSyncStatus, tvLocalTtlChip;
    private ProgressBar pbLocalLoading;
    private ImageView ivLocalQrCode;
    private View qrPlaceholderLocal;
    private EditText etLocalCode;
    private EditText etRosterSearch;

    // State & Performance Guards
    private boolean activeTimerIsLocal = false;
    private boolean isSpinningUpCloud = false;
    private boolean isSpinningUpLocal = false;
    private final Handler searchDebounceHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingSearchRunnable = null;

    // [Variables] | [Constants] | [Dependencies] | [Integration Points]
    // Clean Alphanumeric Filter: Uppercases characters and strips invalid symbols for PINs and tokens
    private static final InputFilter cleanAlphanumericFilter = (source, start, end, dest, dstart, dend) -> {
        StringBuilder sb = new StringBuilder();
        for (int i = start; i < end; i++) {
            char c = source.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                sb.append(Character.toUpperCase(c));
            }
        }
        return sb.toString();
    };

    // Architectural MVVM
    private GroupViewModel viewModel;
    private com.jdroidx.jfindme.data.repository.DeviceRepository db;
    private String forensicAgentId = "";
    private String safeUid = "LOCAL_DEVICE";
    private void dismissActiveDialog() {
        dismissActiveSafeDialog();
    }

    private void showSafeDialog(AlertDialog dialog) {
        super.showSafeDialog((android.app.Dialog) dialog);
    }

    // Reactive SSOT Observers & Listeners
    private final Map<String, ValueEventListener> liveDeviceListeners = new HashMap<>();
    private androidx.lifecycle.Observer<List<com.jdroidx.jfindme.data.model.UserLocation>> locationObserver = null;

    // [Variables] raw, trimmed, uri, qParam, path, sb, c | [Constants] None | [Dependencies] Uri, Locale | [Integration Points] barcodeLauncher, handleDeepLinkIntent
    /**
     * 🛰️ Intelligent Pairing Code Extractor: Gracefully parses raw PINs, hardware tokens,
     * deep link URIs (jfindme://pair?code=...), web URLs (https://.../pair/...), query params, or JSON payloads.
     */
    private String extractPairingCode(String raw) {
        if (raw == null) return "";
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) return "";

        // Check if it's a URI format (e.g., jfindme://pair?code=... or https://.../pair/...)
        try {
            if (trimmed.contains("://") || trimmed.startsWith("jfindme:") || trimmed.startsWith("http:") || trimmed.startsWith("https:")) {
                android.net.Uri uri = android.net.Uri.parse(trimmed);
                String qParam = uri.getQueryParameter("code");
                if (qParam == null || qParam.isEmpty()) {
                    qParam = uri.getQueryParameter("pin");
                }
                if (qParam != null && !qParam.isEmpty()) {
                    return sanitizeCodeString(qParam);
                }
                String path = uri.getPath();
                if (path != null && path.contains("/pair/")) {
                    return sanitizeCodeString(path.substring(path.indexOf("/pair/") + 6));
                }
            }
        } catch (Exception ignored) {}

        // Check query parameter in non-URI raw string (e.g. "code=XYZ123")
        if (trimmed.contains("code=")) {
            int idx = trimmed.indexOf("code=") + 5;
            int endIdx = trimmed.indexOf("&", idx);
            if (endIdx == -1) endIdx = trimmed.length();
            return sanitizeCodeString(trimmed.substring(idx, endIdx));
        }

        return sanitizeCodeString(trimmed);
    }

    private String sanitizeCodeString(String input) {
        if (input == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                sb.append(Character.toUpperCase(c));
            }
        }
        return sb.toString();
    }

    // QR Code Scanner Result Launcher
    private final ActivityResultLauncher<ScanOptions> barcodeLauncher = registerForActivityResult(
            new ScanContract(),
            result -> {
                if (result.getContents() != null) {
                    String raw = result.getContents().trim();
                    String cleanCode = extractPairingCode(raw);
                    triggerHapticFeedback();
                    showTacticalHandshakeOverlay(cleanCode);

                    if (cleanCode.length() == 8) {
                        if (etLocalCode != null) etLocalCode.setText(cleanCode);
                        switchToTab(TAB_NEARBY_P2P);
                        showRoleSelectionDialogForLocalJoin(cleanCode);
                        UiArchitect.showSlideNotificationBanner(this, "Local Node Scanned", "8-digit hardware PIN identified. Confirm role to connect.", false, 3000, null, null);
                    } else if (cleanCode.length() == 6) {
                        if (etCode != null) etCode.setText(cleanCode);
                        switchToTab(TAB_REMOTE_CLOUD);
                        showRoleSelectionDialogBeforeJoin(cleanCode);
                        UiArchitect.showSlideNotificationBanner(this, "Cloud Invite Scanned", "6-digit circle code verified. Select relationship role.", false, 3000, null, null);
                    } else {
                        UiArchitect.showSlideNotificationBanner(this, "QR Format Warning", "Unrecognized QR code (" + cleanCode.length() + " chars). Expected 6 or 8 digits.", true, 3500, null, null);
                    }
                }
            }
    );

    @Override
    protected View createLayout() {
        LinearLayout mainRoot = new LinearLayout(this);
        mainRoot.setOrientation(LinearLayout.VERTICAL);
        mainRoot.setBackgroundColor(getPrimaryColor());

        // 1. Sleek Compact Header with Live Sync Action
        mainRoot.addView(buildHeaderBar());

        // 2. Scrollable Body
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        masterScrollRoot = new LinearLayout(this);
        masterScrollRoot.setOrientation(LinearLayout.VERTICAL);
        int pad = getResponsivePaddingQuota();
        masterScrollRoot.setPadding(pad, pad / 3, pad, pad);

        // 3. Ultra-Compact Owner Identity Banner
        masterScrollRoot.addView(buildCompactIdentityStrip());

        // 4. Device Pairing Section (Remote & Nearby Buttons -> Slide Down Panels)
        masterScrollRoot.addView(buildDevicePairingSection());

        // 5. Slide-Down Pairing Panels & Always-Visible Roster Section
        panelRemote = buildRemoteOptionPanel();
        LinearLayout.LayoutParams remoteLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        remoteLp.setMargins(0, 0, 0, scale(12));
        panelRemote.setLayoutParams(remoteLp);

        panelNearby = buildNearbyOptionPanel();
        LinearLayout.LayoutParams nearbyLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nearbyLp.setMargins(0, 0, 0, scale(12));
        panelNearby.setLayoutParams(nearbyLp);

        panelRoster = buildActiveRosterPanel();

        masterScrollRoot.addView(panelRemote);
        masterScrollRoot.addView(panelNearby);
        masterScrollRoot.addView(panelRoster);

        scroll.addView(masterScrollRoot);
        mainRoot.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));

        // Initialize state: Device Pairing panels collapsed, Roster visible
        updateTabVisibility();

        return mainRoot;
    }

    @Override
    protected void setupLogic() {
        SystemLogger.INSTANCE.i(TAG, "Initializing NetworkGatewayActivity MVVM logic pipeline.");
        viewModel = new ViewModelProvider(this).get(GroupViewModel.class);
        db = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(this);

        // Initialize safe owner ID
        String authUid = FirebaseAuth.getInstance().getUid();
        String resolvedAgentId = (authUid != null) ? db.resolveAgentIdLocally(authUid) : null;
        forensicAgentId = (resolvedAgentId != null) ? resolvedAgentId : RegistryManager.getOwnerAgentId(this);
        safeUid = (authUid != null) ? authUid : forensicAgentId;

        // Reactive Observers
        viewModel.getSyncStatus().observe(this, status -> {
            if (status != null) {
                if (!activeTimerIsLocal && tvSyncStatus != null) {
                    tvSyncStatus.setText(status);
                } else if (activeTimerIsLocal && tvLocalSyncStatus != null) {
                    tvLocalSyncStatus.setText(status);
                }
            }
        });

        viewModel.isLoading().observe(this, loading -> {
            boolean isLoading = Boolean.TRUE.equals(loading);
            if (pbCodeLoading != null) pbCodeLoading.setVisibility(isLoading ? View.VISIBLE : View.GONE);
            if (pbLocalLoading != null) pbLocalLoading.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        });

        viewModel.getRosterData().observe(this, this::rebuildRosterView);

        viewModel.getTimerDisplay().observe(this, timeStr -> {
            if (timeStr != null && !timeStr.isEmpty() && !"00:00".equals(timeStr)) {
                if (!activeTimerIsLocal && tvSyncStatus != null) {
                    tvSyncStatus.setText("🟢 ACTIVE PIN (EXPIRES IN " + timeStr + ")");
                    tvSyncStatus.setTextColor(Color.parseColor("#00E676"));
                } else if (activeTimerIsLocal && tvLocalSyncStatus != null) {
                    tvLocalSyncStatus.setText("🟢 ACTIVE TOKEN (EXPIRES IN " + timeStr + ")");
                    tvLocalSyncStatus.setTextColor(Color.parseColor("#00E676"));
                }
            }
        });

        // 🚀 Unified Live Location Observer: Re-evaluates active/inactive vitals in real time
        if (locationObserver == null) {
            locationObserver = locations -> {
                if (!isFinishing() && !isDestroyed()) {
                    rebuildRosterView(currentCachedRoster);
                }
            };
            com.jdroidx.jfindme.data.repository.LocationRepository.Companion.getInstance(this)
                .getUserLocations().observe(this, locationObserver);
        }

        viewModel.isTimerExpired().observe(this, expired -> {
            if (Boolean.TRUE.equals(expired)) {
                if (!activeTimerIsLocal) {
                    if (tvCode != null) tvCode.setText("EXPIRED");
                    if (tvSyncStatus != null) {
                        tvSyncStatus.setText("🔴 SESSION EXPIRED — TAP GENERATE TO RENEW");
                        tvSyncStatus.setTextColor(Color.parseColor("#EF4444"));
                    }
                    if (ivQrCode != null) ivQrCode.setVisibility(View.GONE);
                    if (qrPlaceholderCloud != null) qrPlaceholderCloud.setVisibility(View.VISIBLE);
                    FirebasePairingManager.INSTANCE.cancelActiveSession();
                } else {
                    if (tvLocalCode != null) tvLocalCode.setText("EXPIRED");
                    if (tvLocalSyncStatus != null) {
                        tvLocalSyncStatus.setText("🔴 SESSION EXPIRED — TAP BROADCAST TO RENEW");
                        tvLocalSyncStatus.setTextColor(Color.parseColor("#EF4444"));
                    }
                    if (ivLocalQrCode != null) ivLocalQrCode.setVisibility(View.GONE);
                    if (qrPlaceholderLocal != null) qrPlaceholderLocal.setVisibility(View.VISIBLE);
                }
            }
        });

        // Trigger initial background roster fetch (Zero-Latency Local Boot) & Prune Zombie Duplicates
        db.pruneZombieNodes(forensicAgentId, null);
        viewModel.refreshLocalRoster();
        com.jdroidx.jfindme.utils.MiuiOptimizationHelper.checkAndPromptMiuiOptimization(this);

        // Async Cloud Group Sync & Real-time Signal Listener
        // [Variables] activeGrp | [Constants] None | [Dependencies] RegistryManager | [Integration Points] Cloud group sync
        String activeGrp = RegistryManager.getEffectiveActiveGroup(this);
        viewModel.syncCloudGroupToLocalDb(this, activeGrp);
        viewModel.setupSignalListener(safeUid, activeGrp, () -> {
            runOnUiThread(() -> viewModel.syncCloudGroupToLocalDb(this, activeGrp));
            return kotlin.Unit.INSTANCE;
        });

        // Check for Recovery Launch Mode
        String mode = getIntent().getStringExtra("LAUNCH_MODE");
        if ("RECOVERY".equals(mode)) {
            getIntent().removeExtra("LAUNCH_MODE");
            showRestoreOldGroupDialog();
        }

        // 📡 Seamless Failover Tab Ingress
        int selectTab = getIntent().getIntExtra("SELECT_TAB", -1);
        if (selectTab == -1) {
            selectTab = getIntent().getIntExtra("REQUESTED_TAB", -1);
        }
        if (selectTab != -1) {
            switchToTab(selectTab);
        }

        // 🚀 Deep Link Universal Pairing Handler (jfindme://pair?code=... or https://jfindme.app/pair?code=...)
        handleDeepLinkIntent(getIntent());

        // ⚡ Auto-generate & display default Cloud PIN on page load (unless deep-link join or Nearby tab)
        boolean hasDeepLink = getIntent().getData() != null
                || (getIntent().getStringExtra("PAIRING_CODE") != null && !getIntent().getStringExtra("PAIRING_CODE").trim().isEmpty());
        if (!hasDeepLink && selectTab != TAB_REMOTE_CLOUD && selectTab != TAB_NEARBY_P2P) {
            executeHostSessionSpinup(false);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleDeepLinkIntent(intent);
    }

    private void handleDeepLinkIntent(Intent intent) {
        if (intent == null) return;
        String pairCode = null;
        if (intent.getData() != null) {
            pairCode = extractPairingCode(intent.getData().toString());
        }
        if (pairCode == null || pairCode.isEmpty()) {
            pairCode = extractPairingCode(intent.getStringExtra("PAIRING_CODE"));
        }
        if (pairCode != null && !pairCode.trim().isEmpty()) {
            final String cleanCode = pairCode.trim().toUpperCase(Locale.US);
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                if (cleanCode.length() == 6) {
                    switchToTab(TAB_REMOTE_CLOUD);
                    if (etCode != null) etCode.setText(cleanCode);
                    showRoleSelectionDialogBeforeJoin(cleanCode);
                } else if (cleanCode.length() == 8) {
                    switchToTab(TAB_NEARBY_P2P);
                    if (etLocalCode != null) etLocalCode.setText(cleanCode);
                    showRoleSelectionDialogForLocalJoin(cleanCode);
                }
            }, 300);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Closed-Loop: Refresh identity strip and roster on return (e.g. from ProfileActivity)
        refreshOwnerIdentity();
        if (viewModel != null) {
            viewModel.refreshLocalRoster();
        }
    }

    // [Variables] category, changeType, entityId, senderId
    // [Constants] ACTION_MASTER_DATA_UPDATED
    // [Dependencies] BaseActivityJava, GroupViewModel, DeviceRepository
    // [Integration Points] NetworkGatewayActivity, MapActivity, FamilyFriendsActivity, PairingRepository
    @Override
    protected void onMasterDataUpdated(String category, String changeType, String entityId, String senderId) {
        super.onMasterDataUpdated(category, changeType, entityId, senderId);
        if (viewModel != null) {
            viewModel.refreshLocalRoster();
        }
    }

        // [Variables] | [Constants] | [Dependencies] | [Integration Points]
    // Dynamic SSOT Active Group Resolver: Replaces hardcoded fallback strings with device-centric group mapping
    private String getResolvedActiveGroup() {
        return com.jdroidx.jfindme.utils.RegistryManager.getEffectiveActiveGroup(this);
    }

    private void refreshOwnerIdentity() {
        if (ownerAvatarView != null) {
            AvatarLoader.bindCurrentUserAvatar(this, ownerAvatarView);
        }
        if (ownerNameView != null) {
            String deviceId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(this);
            String nameStr = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveDisplayName(this, deviceId, RegistryManager.getUserNickname(this), false);
            ownerNameView.setText("👤 " + nameStr.toUpperCase());
        }
        if (ownerMetaView != null) {
            String deviceId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(this);
            String activeGroup = getResolvedActiveGroup();
            ownerMetaView.setText("📱 AGENT: " + deviceId + "  ●  🌐 Hub: " + activeGroup);
        }
    }

    // =========================================================================
    // I. HEADER & COMPACT IDENTITY COMPONENTS
    // =========================================================================

    private View buildHeaderBar() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        applyUnifiedHeaderBar(header);

        ImageView backBtn = UiArchitect.createBackTriangleButton(
                this, v -> getOnBackPressedDispatcher().onBackPressed(), "Back");
        header.addView(backBtn);

        LinearLayout textBlock = new LinearLayout(this);
        textBlock.setOrientation(LinearLayout.VERTICAL);
        textBlock.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView title = new TextView(this);
        title.setText("NETWORK GATEWAY");
        title.setTextColor(getGradientOverlayText());
        UiArchitect.applyText(this, title, "TEXT_HEADER");
        textBlock.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Device Pairing & Network Access");
        subtitle.setTextColor(getGradientOverlayText());
        subtitle.setAlpha(0.85f);
        UiArchitect.applyText(this, subtitle, "TEXT_SUB");
        textBlock.addView(subtitle);

        header.addView(textBlock);

        // Unified Header Icons: same size (getHeaderIconSize), aligned vertically: History -> Sync -> Help (?)
        header.addView(UiArchitect.createHeaderActionIcon(
                this,
                android.R.drawable.ic_menu_recent_history,
                "Device Sharing History",
                v -> {
                    triggerHapticFeedback();
                    startActivity(new Intent(this, DeviceSharingActivity.class));
                }));

        header.addView(UiArchitect.createHeaderActionIcon(
                this,
                android.R.drawable.ic_popup_sync,
                "Refresh Paired Devices",
                v -> {
                    triggerHapticFeedback();
                    initiateCloudSync(forensicAgentId);
                }));

        UiArchitect.attachHeaderEndControls(this, header);

        return header;
    }

    private View buildCompactIdentityStrip() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        UiArchitect.applyCard(this, card, "CARD_STANDARD");
        int pad = scale(12);
        card.setPadding(pad, pad, pad, pad);

        // Owner Avatar (Unified Brand Size & Smart Ring Fit)
        ownerAvatarView = new ImageView(this);
        AvatarLoader.bindCurrentUserAvatar(this, ownerAvatarView);
        ownerAvatarView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        android.graphics.drawable.GradientDrawable gRing = new android.graphics.drawable.GradientDrawable();
        gRing.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        gRing.setColor(Color.parseColor("#1A000000"));
        gRing.setStroke(scale(3), getGradientStart());
        ownerAvatarView.setBackground(gRing);
        int avSize = UiArchitect.getUniversalAvatarSize(this);
        card.addView(ownerAvatarView, new LinearLayout.LayoutParams(avSize, avSize));

        // Details Block
        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        details.setPadding(scale(14), 0, 0, 0);
        details.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        // [Variables] deviceId, nameStr, activeGroup | [Constants] None | [Dependencies] DeviceIdentityHelper, DevicePresentationResolver | [Integration Points] NetworkGatewayActivity Host Card
        String deviceId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(this);
        String nameStr = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveDisplayName(this, deviceId, RegistryManager.getUserNickname(this), false);
        String activeGroup = getResolvedActiveGroup();

        ownerNameView = new TextView(this);
        ownerNameView.setText("👤 " + nameStr.toUpperCase());
        ownerNameView.setTextColor(getTextColor());
        ownerNameView.setTypeface(null, Typeface.BOLD);
        UiArchitect.applyText(this, ownerNameView, "TEXT_TITLE");
        details.addView(ownerNameView);

        ownerMetaView = new TextView(this);
        ownerMetaView.setText("📱 AGENT: " + deviceId + "  ●  🌐 Hub: " + activeGroup);
        ownerMetaView.setTextColor(getSecondaryTextColor());
        UiArchitect.applyText(this, ownerMetaView, "TEXT_MINI");
        details.addView(ownerMetaView);

        card.addView(details);

        // Quick profile link icon
        ImageView editIcon = new ImageView(this);
        editIcon.setImageResource(com.jdroidx.jfindme.R.drawable.ic_edit);
        editIcon.setColorFilter(getGradientStart());
        int iconSize = UiArchitect.getResponsiveIconSize(this, "ICON_TINY");
        card.addView(editIcon, new LinearLayout.LayoutParams(iconSize, iconSize));

        // Tap on identity to open User Profile
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v -> {
            Intent pIntent = new Intent(this, com.jdroidx.jfindme.ui.settings.ProfileActivity.class);
            startActivity(pIntent);
        });

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, scale(12));
        card.setLayoutParams(lp);

        return card;
    }

    // =========================================================================
    // II. DEVICE PAIRING SECTION (REMOTE & NEARBY SLIDE-DOWN BUTTONS)
    // =========================================================================

    private View buildDevicePairingSection() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        UiArchitect.applyCard(this, card, "CARD_STANDARD");
        int pad = scale(12);
        card.setPadding(pad, scale(10), pad, pad);

        TextView heading = new TextView(this);
        heading.setText("🔗 DEVICE PAIRING");
        heading.setTextColor(getGradientStart());
        heading.setTypeface(null, Typeface.BOLD);
        UiArchitect.applyText(this, heading, "TEXT_LABEL");
        heading.setPadding(scale(2), 0, 0, scale(8));
        card.addView(heading);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER);

        // Button 1: Remote Cloud Pairing (Slide-Down Toggle)
        tabRemoteBtn = buildSegmentButton("☁️ REMOTE", false);
        tvTabRemote = (TextView) tabRemoteBtn.getChildAt(0);
        tabRemoteBtn.setOnClickListener(v -> togglePairingPanel(TAB_REMOTE_CLOUD));
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        rLp.setMargins(0, 0, scale(6), 0);
        btnRow.addView(tabRemoteBtn, rLp);

        // Button 2: Nearby P2P Pairing (Slide-Down Toggle)
        tabNearbyBtn = buildSegmentButton("🛰️ NEARBY", false);
        tvTabNearby = (TextView) tabNearbyBtn.getChildAt(0);
        tabNearbyBtn.setOnClickListener(v -> togglePairingPanel(TAB_NEARBY_P2P));
        LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        nLp.setMargins(scale(6), 0, 0, 0);
        btnRow.addView(tabNearbyBtn, nLp);

        card.addView(btnRow);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, scale(12));
        card.setLayoutParams(lp);

        return card;
    }

    private LinearLayout buildSegmentButton(String label, boolean isActive) {
        LinearLayout btn = new LinearLayout(this);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        int padH = scale(12);
        int padV = scale(10);
        btn.setPadding(padH, padV, padH, padV);
        btn.setFocusable(true);
        btn.setClickable(true);

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(scaleText(12f));
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        btn.addView(tv);

        applySegmentStyle(btn, tv, isActive);
        return btn;
    }

    private void applySegmentStyle(LinearLayout btn, TextView tv, boolean isActive) {
        if (btn == null || tv == null) return;
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(16f);
        if (isActive) {
            gd.setColors(new int[]{getGradientStart(), getGradientEnd()});
            gd.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
            tv.setTextColor(getGradientOverlayText());
        } else {
            gd.setColor(Color.TRANSPARENT);
            if (btn == tabRemoteBtn || btn == tabNearbyBtn) {
                gd.setStroke(scale(1), getGradientStart());
                tv.setTextColor(getTextColor());
            } else {
                tv.setTextColor(getSecondaryTextColor());
            }
        }
        btn.setBackground(gd);
    }

    private void togglePairingPanel(int tabIndex) {
        int nextTab = (selectedTab == tabIndex) ? TAB_ACTIVE_ROSTER : tabIndex;
        switchToTab(nextTab);
    }

    private void switchToTab(int tabIndex) {
        if (selectedTab == tabIndex) return;
        selectedTab = tabIndex;
        triggerHapticFeedback();
        dismissActiveDialog();
        if (selectedTab == TAB_ACTIVE_ROSTER && viewModel != null) {
            viewModel.refreshLocalRoster();
        }
        updateTabVisibility();
        autoGenerateDefaultCodeForTab(selectedTab);
    }

    private void autoGenerateDefaultCodeForTab(int tabIndex) {
        if (tabIndex == TAB_REMOTE_CLOUD) {
            String joinInput = (etCode != null && etCode.getText() != null) ? etCode.getText().toString().trim() : "";
            String currentCode = (tvCode != null && tvCode.getText() != null) ? tvCode.getText().toString().trim() : "";
            if (joinInput.isEmpty() && !isValidPairingCode(currentCode) && !"NEGOTIATING...".equalsIgnoreCase(currentCode)) {
                executeHostSessionSpinup();
            }
        } else if (tabIndex == TAB_NEARBY_P2P) {
            String joinInput = (etLocalCode != null && etLocalCode.getText() != null) ? etLocalCode.getText().toString().trim() : "";
            String currentLocal = (tvLocalCode != null && tvLocalCode.getText() != null) ? tvLocalCode.getText().toString().trim() : "";
            if (joinInput.isEmpty() && !isValidPairingCode(currentLocal) && !"SPINNING UP...".equalsIgnoreCase(currentLocal)) {
                executeLocalHostSessionSpinup();
            }
        }
    }

    private void updateTabVisibility() {
        if (masterScrollRoot != null) {
            TransitionManager.beginDelayedTransition(masterScrollRoot, new AutoTransition().setDuration(220));
        }

        boolean remoteOpen = (selectedTab == TAB_REMOTE_CLOUD);
        boolean nearbyOpen = (selectedTab == TAB_NEARBY_P2P);

        if (tvTabRemote != null) tvTabRemote.setText(remoteOpen ? "☁️ REMOTE ▴" : "☁️ REMOTE ▾");
        if (tvTabNearby != null) tvTabNearby.setText(nearbyOpen ? "🛰️ NEARBY ▴" : "🛰️ NEARBY ▾");

        applySegmentStyle(tabRemoteBtn, tvTabRemote, remoteOpen);
        applySegmentStyle(tabNearbyBtn, tvTabNearby, nearbyOpen);

        if (panelRoster != null) panelRoster.setVisibility(View.VISIBLE);
        if (panelRemote != null) panelRemote.setVisibility(remoteOpen ? View.VISIBLE : View.GONE);
        if (panelNearby != null) panelNearby.setVisibility(nearbyOpen ? View.VISIBLE : View.GONE);
    }

    // =========================================================================
    // III. OPTION A: REMOTE CLOUD PANEL (SYMMETRICAL 2x2 GRID LAYOUT)
    // =========================================================================

    private LinearLayout buildRemoteOptionPanel() {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);

        // Host Section Card (2x2 Grid Architecture)
        LinearLayout hostCard = new LinearLayout(this);
        hostCard.setOrientation(LinearLayout.VERTICAL);
        UiArchitect.applyCard(this, hostCard, "CARD_DASHBOARD");
        int cardPad = scale(14);
        hostCard.setPadding(cardPad, cardPad, cardPad, cardPad);

        TextView hostTitle = new TextView(this);
        hostTitle.setText("HOST CLOUD SESSION");
        hostTitle.setTextColor(getGradientStart());
        hostTitle.setTypeface(null, Typeface.BOLD);
        UiArchitect.applyText(this, hostTitle, "TEXT_LABEL");
        hostCard.addView(hostTitle);

        tvSyncStatus = new TextView(this);
        tvSyncStatus.setText("READY FOR PAIRING");
        tvSyncStatus.setTextColor(Color.parseColor("#00E676"));
        tvSyncStatus.setTextSize(scaleText(10.5f));
        tvSyncStatus.setPadding(0, scale(2), 0, scale(10));
        hostCard.addView(tvSyncStatus);

        // 2x2 Grid Container
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);

        int squareSize = getSmartSquareSize();

        // --- ROW 1: [ R1C1: Square Button ]  [ R1C2: Square QR Box ] ---
        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setGravity(Gravity.CENTER);

        // R1C1: Square Button (Generate Cloud PIN)
        LinearLayout btnGenSquare = new LinearLayout(this);
        btnGenSquare.setOrientation(LinearLayout.VERTICAL);
        btnGenSquare.setGravity(Gravity.CENTER);
        btnGenSquare.setFocusable(true);
        btnGenSquare.setClickable(true);
        GradientDrawable genBg = new GradientDrawable();
        genBg.setCornerRadius(20f);
        genBg.setColors(new int[]{getGradientStart(), getGradientEnd()});
        genBg.setOrientation(GradientDrawable.Orientation.TL_BR);
        btnGenSquare.setBackground(genBg);
        btnGenSquare.setPadding(scale(12), scale(12), scale(12), scale(12));

        ImageView ivGenIcon = new ImageView(this);
        ivGenIcon.setImageResource(android.R.drawable.ic_popup_sync);
        ivGenIcon.setColorFilter(getGradientOverlayText());
        int genIconSize = scale(44);
        btnGenSquare.addView(ivGenIcon, new LinearLayout.LayoutParams(genIconSize, genIconSize));

        TextView tvGenLabel = new TextView(this);
        tvGenLabel.setText("GENERATE\nCLOUD PIN");
        tvGenLabel.setTextColor(getGradientOverlayText());
        tvGenLabel.setTextSize(scaleText(13.5f));
        tvGenLabel.setTypeface(null, Typeface.BOLD);
        tvGenLabel.setGravity(Gravity.CENTER);
        tvGenLabel.setPadding(0, scale(8), 0, 0);
        btnGenSquare.addView(tvGenLabel);

        pbCodeLoading = new ProgressBar(this, null, android.R.attr.progressBarStyleSmall);
        pbCodeLoading.setVisibility(View.GONE);
        btnGenSquare.addView(pbCodeLoading);

        btnGenSquare.setOnClickListener(v -> executeHostSessionSpinup());

        LinearLayout.LayoutParams r1c1Lp = new LinearLayout.LayoutParams(0, squareSize, 1.0f);
        r1c1Lp.setMargins(0, 0, scale(8), 0);
        row1.addView(btnGenSquare, r1c1Lp);

        // R1C2: Square QR Code Box (Exact same square size)
        FrameLayout qrBox = new FrameLayout(this);
        // 🔧 THEME FIX: Use theme-aware card color instead of hardcoded WHITE
        applySolidCardGeometry(qrBox, getCardColor(), 20f);
        qrBox.setPadding(scale(10), scale(10), scale(10), scale(10));

        LinearLayout qrPlaceholder = new LinearLayout(this);
        qrPlaceholder.setOrientation(LinearLayout.VERTICAL);
        qrPlaceholder.setGravity(Gravity.CENTER);
        ImageView ivQrPlaceIcon = new ImageView(this);
        ivQrPlaceIcon.setImageResource(android.R.drawable.ic_menu_camera);
        ivQrPlaceIcon.setColorFilter(getSecondaryTextColor());
        int qrIconSize = scale(44);
        qrPlaceholder.addView(ivQrPlaceIcon, new LinearLayout.LayoutParams(qrIconSize, qrIconSize));
        TextView tvQrPlaceText = new TextView(this);
        tvQrPlaceText.setText("QR MATRIX\nPREVIEW");
        tvQrPlaceText.setTextColor(getSecondaryTextColor());
        tvQrPlaceText.setTextSize(scaleText(11.5f));
        tvQrPlaceText.setTypeface(null, Typeface.BOLD);
        tvQrPlaceText.setGravity(Gravity.CENTER);
        tvQrPlaceText.setPadding(0, scale(6), 0, 0);
        qrPlaceholder.addView(tvQrPlaceText);
        qrBox.addView(qrPlaceholder, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        this.qrPlaceholderCloud = qrPlaceholder;

        ivQrCode = new ImageView(this);
        ivQrCode.setVisibility(View.GONE);
        ivQrCode.setScaleType(ImageView.ScaleType.FIT_CENTER);
        qrBox.addView(ivQrCode, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout.LayoutParams r1c2Lp = new LinearLayout.LayoutParams(0, squareSize, 1.0f);
        r1c2Lp.setMargins(scale(8), 0, 0, 0);
        row1.addView(qrBox, r1c2Lp);

        grid.addView(row1);

        // --- ROW 2: [ R2C1: Copy & Share Buttons ]  [ R2C2: Code Display Text ] ---
        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setGravity(Gravity.CENTER_VERTICAL);
        row2.setPadding(0, scale(10), 0, 0);

        // R2C1: Copy & Share Cluster
        LinearLayout copyShareRow = new LinearLayout(this);
        copyShareRow.setOrientation(LinearLayout.HORIZONTAL);
        copyShareRow.setGravity(Gravity.CENTER);

        Button btnCopy = new Button(this);
        btnCopy.setText("📋 COPY");
        // 🔧 THEME FIX: Use theme-aware overlay color instead of hardcoded WHITE
        btnCopy.setTextColor(getGradientOverlayText());
        btnCopy.setTextSize(scaleText(11f));
        btnCopy.setTypeface(null, Typeface.BOLD);
        UiArchitect.applyCardWithOverride(this, btnCopy, "CARD_CAPSULE_BUTTON", 0.9f);
        btnCopy.setOnClickListener(v -> copyToClipboard(tvCode.getText().toString(), "Pairing PIN"));
        copyShareRow.addView(btnCopy, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        Button btnShare = new Button(this);
        btnShare.setText("📤 SHARE");
        // 🔧 THEME FIX: Use theme-aware overlay color instead of hardcoded WHITE
        btnShare.setTextColor(getGradientOverlayText());
        btnShare.setTextSize(scaleText(11f));
        btnShare.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams shareLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        shareLp.setMargins(scale(6), 0, 0, 0);
        btnShare.setLayoutParams(shareLp);
        UiArchitect.applyCardWithOverride(this, btnShare, "CARD_CAPSULE_BUTTON", 0.9f);
        btnShare.setOnClickListener(v -> sharePairingCode(tvCode.getText().toString()));
        copyShareRow.addView(btnShare);

        LinearLayout.LayoutParams r2c1Lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        r2c1Lp.setMargins(0, 0, scale(8), 0);
        row2.addView(copyShareRow, r2c1Lp);

        // R2C2: Pin Code Box
        LinearLayout codeBox = new LinearLayout(this);
        codeBox.setOrientation(LinearLayout.VERTICAL);
        codeBox.setGravity(Gravity.CENTER);
        applySolidCardGeometry(codeBox, getCardColor(), 16f);
        codeBox.setPadding(scale(8), scale(6), scale(8), scale(6));

        tvCode = new TextView(this);
        tvCode.setText("------");
        tvCode.setTextColor(getTextColor());
        tvCode.setTextSize(scaleText(20));
        tvCode.setLetterSpacing(0.12f);
        tvCode.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvCode.setGravity(Gravity.CENTER);
        codeBox.addView(tvCode);

        LinearLayout.LayoutParams r2c2Lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        r2c2Lp.setMargins(scale(8), 0, 0, 0);
        row2.addView(codeBox, r2c2Lp);

        grid.addView(row2);
        hostCard.addView(grid);

        tvTtlChip = new TextView(this);
        int curTtl = RegistryManager.getPairingPinTtlMinutes(this, 5);
        tvTtlChip.setText("⏱️ PIN Expiry TTL: " + curTtl + " mins (Tap to adjust)");
        tvTtlChip.setTextColor(getSecondaryTextColor());
        tvTtlChip.setTextSize(scaleText(10f));
        tvTtlChip.setGravity(Gravity.CENTER);
        tvTtlChip.setPadding(0, scale(8), 0, 0);
        tvTtlChip.setFocusable(true);
        tvTtlChip.setClickable(true);
        tvTtlChip.setOnClickListener(v -> showPinTtlSelectionDialog());
        hostCard.addView(tvTtlChip);

        container.addView(hostCard);

        // Join Section Card
        LinearLayout joinCard = new LinearLayout(this);
        joinCard.setOrientation(LinearLayout.VERTICAL);
        joinCard.setGravity(Gravity.CENTER_HORIZONTAL);
        UiArchitect.applyCard(this, joinCard, "CARD_STANDARD");
        joinCard.setPadding(scale(16), scale(14), scale(16), scale(14));

        LinearLayout.LayoutParams joinCardLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        joinCardLp.setMargins(0, scale(12), 0, 0);
        joinCard.setLayoutParams(joinCardLp);

        TextView joinTitle = new TextView(this);
        joinTitle.setText("JOIN CLOUD SESSION");
        joinTitle.setTextColor(getGradientEnd());
        joinTitle.setTypeface(null, Typeface.BOLD);
        UiArchitect.applyText(this, joinTitle, "TEXT_LABEL");
        joinCard.addView(joinTitle);

        etCode = UiArchitect.createInputField(this, "FIELD_CODE");
        etCode.setHint("ENTER 6-DIGIT PIN");
// Using class-level cleanAlphanumericFilter
        etCode.setFilters(new InputFilter[]{cleanAlphanumericFilter, new InputFilter.LengthFilter(6)});
        joinCard.addView(etCode);

        LinearLayout joinActions = new LinearLayout(this);
        joinActions.setOrientation(LinearLayout.HORIZONTAL);
        joinActions.setGravity(Gravity.CENTER);
        joinActions.setPadding(0, scale(8), 0, 0);

        Button btnLink = new Button(this);
        btnLink.setText("🔗 CONNECT");
        btnLink.setTextColor(getGradientOverlayText());
        btnLink.setTypeface(null, Typeface.BOLD);
        UiArchitect.applyCardWithOverride(this, btnLink, "CARD_CAPSULE_BUTTON", 0.9f);
        btnLink.setOnClickListener(v -> validateAndShowRoleDialog(etCode.getText().toString(), 6, false));
        joinActions.addView(btnLink, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        Button btnScan = new Button(this);
        btnScan.setText(getString(com.jdroidx.jfindme.R.string.title_networkgateway_scan_qr));
        btnScan.setTextColor(getGradientOverlayText());
        btnScan.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams scanLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        scanLp.setMargins(scale(10), 0, 0, 0);
        btnScan.setLayoutParams(scanLp);
        UiArchitect.applyCardWithOverride(this, btnScan, "CARD_CAPSULE_BUTTON", 0.9f);
        btnScan.setOnClickListener(v -> launchBarcodeScanner());
        joinActions.addView(btnScan);

        joinCard.addView(joinActions);
        container.addView(joinCard);

        return container;
    }

    // =========================================================================
    // IV. OPTION B: NEARBY P2P PANEL (SYMMETRICAL 2x2 GRID LAYOUT)
    // =========================================================================

    private LinearLayout buildNearbyOptionPanel() {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);

        // Host Nearby Card (2x2 Grid Architecture)
        LinearLayout hostCard = new LinearLayout(this);
        hostCard.setOrientation(LinearLayout.VERTICAL);
        UiArchitect.applyCard(this, hostCard, "CARD_DASHBOARD");
        int cardPad = scale(14);
        hostCard.setPadding(cardPad, cardPad, cardPad, cardPad);

        TextView hostTitle = new TextView(this);
        hostTitle.setText("HOST LOCAL P2P SESSION");
        hostTitle.setTextColor(getGradientStart());
        hostTitle.setTypeface(null, Typeface.BOLD);
        UiArchitect.applyText(this, hostTitle, "TEXT_LABEL");
        hostCard.addView(hostTitle);

        tvLocalSyncStatus = new TextView(this);
        tvLocalSyncStatus.setText("READY FOR LOCAL P2P");
        tvLocalSyncStatus.setTextColor(Color.parseColor("#00E676"));
        tvLocalSyncStatus.setTextSize(scaleText(10.5f));
        tvLocalSyncStatus.setPadding(0, scale(2), 0, scale(10));
        hostCard.addView(tvLocalSyncStatus);

        // 2x2 Grid Container
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);

        int squareSize = getSmartSquareSize();

        // --- ROW 1: [ R1C1: Square Button ]  [ R1C2: Square QR Box ] ---
        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setGravity(Gravity.CENTER);

        // R1C1: Square Button (Broadcast Local Token)
        LinearLayout btnGenLocalSquare = new LinearLayout(this);
        btnGenLocalSquare.setOrientation(LinearLayout.VERTICAL);
        btnGenLocalSquare.setGravity(Gravity.CENTER);
        btnGenLocalSquare.setFocusable(true);
        btnGenLocalSquare.setClickable(true);
        GradientDrawable genBg = new GradientDrawable();
        genBg.setCornerRadius(20f);
        genBg.setColors(new int[]{getGradientStart(), getGradientEnd()});
        genBg.setOrientation(GradientDrawable.Orientation.TL_BR);
        btnGenLocalSquare.setBackground(genBg);
        btnGenLocalSquare.setPadding(scale(12), scale(12), scale(12), scale(12));

        ImageView ivGenLocalIcon = new ImageView(this);
        ivGenLocalIcon.setImageResource(android.R.drawable.ic_menu_mylocation);
        ivGenLocalIcon.setColorFilter(getGradientOverlayText());
        int genIconSize = scale(44);
        btnGenLocalSquare.addView(ivGenLocalIcon, new LinearLayout.LayoutParams(genIconSize, genIconSize));

        TextView tvGenLocalLabel = new TextView(this);
        tvGenLocalLabel.setText("BROADCAST\nLOCAL TOKEN");
        tvGenLocalLabel.setTextColor(getGradientOverlayText());
        tvGenLocalLabel.setTextSize(scaleText(13.5f));
        tvGenLocalLabel.setTypeface(null, Typeface.BOLD);
        tvGenLocalLabel.setGravity(Gravity.CENTER);
        tvGenLocalLabel.setPadding(0, scale(8), 0, 0);
        btnGenLocalSquare.addView(tvGenLocalLabel);

        pbLocalLoading = new ProgressBar(this, null, android.R.attr.progressBarStyleSmall);
        pbLocalLoading.setVisibility(View.GONE);
        btnGenLocalSquare.addView(pbLocalLoading);

        btnGenLocalSquare.setOnClickListener(v -> executeLocalHostSessionSpinup());

        LinearLayout.LayoutParams r1c1Lp = new LinearLayout.LayoutParams(0, squareSize, 1.0f);
        r1c1Lp.setMargins(0, 0, scale(8), 0);
        row1.addView(btnGenLocalSquare, r1c1Lp);

        // R1C2: Square Local QR Box (Exact same square size)
        FrameLayout qrBox = new FrameLayout(this);
        applySolidCardGeometry(qrBox, getCardColor(), 20f);
        qrBox.setPadding(scale(10), scale(10), scale(10), scale(10));

        LinearLayout qrPlaceholder = new LinearLayout(this);
        qrPlaceholder.setOrientation(LinearLayout.VERTICAL);
        qrPlaceholder.setGravity(Gravity.CENTER);
        ImageView ivQrPlaceIcon = new ImageView(this);
        ivQrPlaceIcon.setImageResource(android.R.drawable.ic_menu_camera);
        ivQrPlaceIcon.setColorFilter(getSecondaryTextColor());
        int qrIconSize = scale(44);
        qrPlaceholder.addView(ivQrPlaceIcon, new LinearLayout.LayoutParams(qrIconSize, qrIconSize));
        TextView tvQrPlaceText = new TextView(this);
        tvQrPlaceText.setText("P2P MATRIX\nPREVIEW");
        tvQrPlaceText.setTextColor(getSecondaryTextColor());
        tvQrPlaceText.setTextSize(scaleText(11.5f));
        tvQrPlaceText.setTypeface(null, Typeface.BOLD);
        tvQrPlaceText.setGravity(Gravity.CENTER);
        tvQrPlaceText.setPadding(0, scale(6), 0, 0);
        qrPlaceholder.addView(tvQrPlaceText);
        qrBox.addView(qrPlaceholder, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        this.qrPlaceholderLocal = qrPlaceholder;

        ivLocalQrCode = new ImageView(this);
        ivLocalQrCode.setVisibility(View.GONE);
        ivLocalQrCode.setScaleType(ImageView.ScaleType.FIT_CENTER);
        qrBox.addView(ivLocalQrCode, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout.LayoutParams r1c2Lp = new LinearLayout.LayoutParams(0, squareSize, 1.0f);
        r1c2Lp.setMargins(scale(8), 0, 0, 0);
        row1.addView(qrBox, r1c2Lp);

        grid.addView(row1);

        // --- ROW 2: [ R2C1: Copy & Share Buttons ]  [ R2C2: Local Code Display Text ] ---
        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setGravity(Gravity.CENTER_VERTICAL);
        row2.setPadding(0, scale(10), 0, 0);

        // R2C1: Copy & Share Cluster
        LinearLayout copyShareRow = new LinearLayout(this);
        copyShareRow.setOrientation(LinearLayout.HORIZONTAL);
        copyShareRow.setGravity(Gravity.CENTER);

        Button btnLocalCopy = new Button(this);
        btnLocalCopy.setText("📋 COPY");
        btnLocalCopy.setTextColor(getGradientOverlayText());
        btnLocalCopy.setTextSize(scaleText(11f));
        btnLocalCopy.setTypeface(null, Typeface.BOLD);
        UiArchitect.applyCardWithOverride(this, btnLocalCopy, "CARD_CAPSULE_BUTTON", 0.9f);
        btnLocalCopy.setOnClickListener(v -> copyToClipboard(tvLocalCode.getText().toString(), "Local Token"));
        copyShareRow.addView(btnLocalCopy, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        Button btnLocalShare = new Button(this);
        btnLocalShare.setText("📤 SHARE");
        btnLocalShare.setTextColor(getGradientOverlayText());
        btnLocalShare.setTextSize(scaleText(11f));
        btnLocalShare.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams shareLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        shareLp.setMargins(scale(6), 0, 0, 0);
        btnLocalShare.setLayoutParams(shareLp);
        UiArchitect.applyCardWithOverride(this, btnLocalShare, "CARD_CAPSULE_BUTTON", 0.9f);
        btnLocalShare.setOnClickListener(v -> sharePairingCode(tvLocalCode.getText().toString()));
        copyShareRow.addView(btnLocalShare);

        LinearLayout.LayoutParams r2c1Lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        r2c1Lp.setMargins(0, 0, scale(8), 0);
        row2.addView(copyShareRow, r2c1Lp);

        // R2C2: Local Code Box
        LinearLayout codeBox = new LinearLayout(this);
        codeBox.setOrientation(LinearLayout.VERTICAL);
        codeBox.setGravity(Gravity.CENTER);
        applySolidCardGeometry(codeBox, getCardColor(), 16f);
        codeBox.setPadding(scale(8), scale(6), scale(8), scale(6));

        tvLocalCode = new TextView(this);
        tvLocalCode.setText("--------");
        tvLocalCode.setTextColor(getTextColor());
        tvLocalCode.setTextSize(scaleText(20));
        tvLocalCode.setLetterSpacing(0.12f);
        tvLocalCode.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tvLocalCode.setGravity(Gravity.CENTER);
        codeBox.addView(tvLocalCode);

        LinearLayout.LayoutParams r2c2Lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        r2c2Lp.setMargins(scale(8), 0, 0, 0);
        row2.addView(codeBox, r2c2Lp);

        grid.addView(row2);
        hostCard.addView(grid);

        tvLocalTtlChip = new TextView(this);
        int curLocalTtl = RegistryManager.getPairingPinTtlMinutes(this, 5);
        tvLocalTtlChip.setText("⏱️ PIN Expiry TTL: " + curLocalTtl + " mins (Tap to adjust)");
        tvLocalTtlChip.setTextColor(getSecondaryTextColor());
        tvLocalTtlChip.setTextSize(scaleText(10f));
        tvLocalTtlChip.setGravity(Gravity.CENTER);
        tvLocalTtlChip.setPadding(0, scale(8), 0, 0);
        tvLocalTtlChip.setFocusable(true);
        tvLocalTtlChip.setClickable(true);
        tvLocalTtlChip.setOnClickListener(v -> showPinTtlSelectionDialog());
        hostCard.addView(tvLocalTtlChip);

        container.addView(hostCard);

        // Join Local Section Card
        LinearLayout joinCard = new LinearLayout(this);
        joinCard.setOrientation(LinearLayout.VERTICAL);
        joinCard.setGravity(Gravity.CENTER_HORIZONTAL);
        UiArchitect.applyCard(this, joinCard, "CARD_STANDARD");
        joinCard.setPadding(scale(16), scale(14), scale(16), scale(14));

        LinearLayout.LayoutParams joinCardLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        joinCardLp.setMargins(0, scale(12), 0, 0);
        joinCard.setLayoutParams(joinCardLp);

        TextView joinTitle = new TextView(this);
        joinTitle.setText("JOIN LOCAL P2P SESSION");
        joinTitle.setTextColor(getGradientEnd());
        joinTitle.setTypeface(null, Typeface.BOLD);
        UiArchitect.applyText(this, joinTitle, "TEXT_LABEL");
        joinCard.addView(joinTitle);

        etLocalCode = UiArchitect.createInputField(this, "FIELD_CODE");
        etLocalCode.setHint("ENTER 8-DIGIT LOCAL TOKEN");
        etLocalCode.setFilters(new InputFilter[]{cleanAlphanumericFilter, new InputFilter.LengthFilter(8)});
        joinCard.addView(etLocalCode);

        LinearLayout joinActions = new LinearLayout(this);
        joinActions.setOrientation(LinearLayout.HORIZONTAL);
        joinActions.setGravity(Gravity.CENTER);
        joinActions.setPadding(0, scale(8), 0, 0);

        Button btnLink = new Button(this);
        btnLink.setText("🔗 CONNECT");
        btnLink.setTextColor(getGradientOverlayText());
        btnLink.setTypeface(null, Typeface.BOLD);
        UiArchitect.applyCardWithOverride(this, btnLink, "CARD_CAPSULE_BUTTON", 0.9f);
        btnLink.setOnClickListener(v -> validateAndShowRoleDialog(etLocalCode.getText().toString(), 8, true));
        joinActions.addView(btnLink, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        Button btnScan = new Button(this);
        btnScan.setText(getString(com.jdroidx.jfindme.R.string.title_networkgateway_scan_qr));
        btnScan.setTextColor(getGradientOverlayText());
        btnScan.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams scanLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        scanLp.setMargins(scale(10), 0, 0, 0);
        btnScan.setLayoutParams(scanLp);
        UiArchitect.applyCardWithOverride(this, btnScan, "CARD_CAPSULE_BUTTON", 0.9f);
        btnScan.setOnClickListener(v -> launchBarcodeScanner());
        joinActions.addView(btnScan);

        joinCard.addView(joinActions);
        container.addView(joinCard);

        return container;
    }

    // Roster Sub-Tab Constants
    private static final int ROSTER_SUBTAB_FAMILY = 0;
    private static final int ROSTER_SUBTAB_FRIENDS = 1;
    private int selectedRosterSubTab = ROSTER_SUBTAB_FAMILY;
    private LinearLayout subTabFamilyBtn, subTabFriendsBtn;
    private TextView tvSubTabFamily, tvSubTabFriends;
    private String rosterSearchFilter = "";
    private List<Map<String, Object>> currentCachedRoster = new ArrayList<>();

    // =========================================================================
    // V. ACTIVE ROSTER PANEL & MEMBER CARDS (FAMILY vs FRIENDS SUB-TABS)
    // =========================================================================

    private LinearLayout buildActiveRosterPanel() {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);

        // 1. Real-Time Search / Filter Input (Above Roster Tab Section)
        container.addView(buildRosterSearchBar());

        // 2. Roster Section & Sub-Tab Controller: [ 👨‍👩‍👧 FAMILY ]  [ 🤝 FRIENDS ]
        TextView rosterHeading = new TextView(this);
        rosterHeading.setText("📋 ROSTER");
        rosterHeading.setTextColor(getGradientStart());
        rosterHeading.setTypeface(null, Typeface.BOLD);
        UiArchitect.applyText(this, rosterHeading, "TEXT_LABEL");
        rosterHeading.setPadding(scale(4), 0, 0, scale(6));
        container.addView(rosterHeading);

        LinearLayout subTabController = new LinearLayout(this);
        subTabController.setOrientation(LinearLayout.HORIZONTAL);
        subTabController.setGravity(Gravity.CENTER);
        UiArchitect.applyCard(this, subTabController, "CARD_STANDARD");
        subTabController.setPadding(scale(4), scale(4), scale(4), scale(4));

        subTabFamilyBtn = buildRosterSubTabButton("👨‍👩‍👧 FAMILY", selectedRosterSubTab == ROSTER_SUBTAB_FAMILY);
        tvSubTabFamily = (TextView) subTabFamilyBtn.getChildAt(0);
        subTabFamilyBtn.setOnClickListener(v -> switchRosterSubTab(ROSTER_SUBTAB_FAMILY));

        subTabFriendsBtn = buildRosterSubTabButton("🤝 FRIENDS", selectedRosterSubTab == ROSTER_SUBTAB_FRIENDS);
        tvSubTabFriends = (TextView) subTabFriendsBtn.getChildAt(0);
        subTabFriendsBtn.setOnClickListener(v -> switchRosterSubTab(ROSTER_SUBTAB_FRIENDS));

        subTabController.addView(subTabFamilyBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
        subTabController.addView(subTabFriendsBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stLp.setMargins(0, 0, 0, scale(10));
        subTabController.setLayoutParams(stLp);
        container.addView(subTabController);

        // 3. Dynamic Roster List Container
        rosterContainer = new LinearLayout(this);
        rosterContainer.setOrientation(LinearLayout.VERTICAL);
        container.addView(rosterContainer);

        // 4. Reclaim Legacy Cloud Assets Button
        Button btnRestore = new Button(this);
        btnRestore.setText("🔄 RECLAIM / RESTORE LEGACY GROUP");
        btnRestore.setTextColor(getGradientOverlayText());
        btnRestore.setTextSize(scaleText(11));
        UiArchitect.applyCardWithOverride(this, btnRestore, "CARD_CAPSULE_BUTTON", 0.9f);
        btnRestore.setOnClickListener(v -> showRestoreOldGroupDialog());

        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rLp.setMargins(0, scale(12), 0, 0);
        btnRestore.setLayoutParams(rLp);
        container.addView(btnRestore);

        return container;
    }

    private LinearLayout buildRosterSubTabButton(String label, boolean isActive) {
        LinearLayout btn = new LinearLayout(this);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        int padH = scale(12);
        int padV = scale(8);
        btn.setPadding(padH, padV, padH, padV);
        btn.setFocusable(true);
        btn.setClickable(true);

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(scaleText(12f));
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        btn.addView(tv);

        applySegmentStyle(btn, tv, isActive);
        return btn;
    }

    private void switchRosterSubTab(int subTab) {
        if (selectedRosterSubTab == subTab) return;
        selectedRosterSubTab = subTab;
        triggerHapticFeedback();
        applySegmentStyle(subTabFamilyBtn, tvSubTabFamily, selectedRosterSubTab == ROSTER_SUBTAB_FAMILY);
        applySegmentStyle(subTabFriendsBtn, tvSubTabFriends, selectedRosterSubTab == ROSTER_SUBTAB_FRIENDS);
        rebuildRosterView(currentCachedRoster);
    }

    private View buildRosterSearchBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(scale(12), scale(6), scale(12), scale(6));
        UiArchitect.applyCard(this, bar, "CARD_STANDARD");

        ImageView icon = new ImageView(this);
        icon.setImageResource(android.R.drawable.ic_menu_search);
        icon.setColorFilter(getGradientStart());
        int iSize = UiArchitect.getResponsiveIconSize(this, "ICON_TINY");
        int sPad = Math.max(4, iSize / 6);
        icon.setPadding(sPad, sPad, sPad, sPad);
        bar.addView(icon, new LinearLayout.LayoutParams(iSize, iSize));

        etRosterSearch = new EditText(this);
        etRosterSearch.setHint("Search by name or device ID...");
        etRosterSearch.setHintTextColor(getSecondaryTextColor());
        etRosterSearch.setTextColor(getTextColor());
        etRosterSearch.setTextSize(scaleText(11.5f));
        etRosterSearch.setBackground(null);
        etRosterSearch.setPadding(scale(10), scale(4), scale(10), scale(4));
        etRosterSearch.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        etRosterSearch.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                rosterSearchFilter = (s != null) ? s.toString().trim() : "";
                if (pendingSearchRunnable != null) {
                    searchDebounceHandler.removeCallbacks(pendingSearchRunnable);
                }
                pendingSearchRunnable = () -> {
                    if (!isFinishing() && !isDestroyed()) {
                        rebuildRosterView(currentCachedRoster);
                    }
                };
                searchDebounceHandler.postDelayed(pendingSearchRunnable, 180L);
            }
            @Override public void afterTextChanged(android.text.Editable s) {}
        });

        bar.addView(etRosterSearch);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, scale(10));
        bar.setLayoutParams(lp);

        return bar;
    }

    private View buildRootGuardianAnchor() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        UiArchitect.applyCard(this, card, "CARD_STANDARD");
        int pad = scale(12);
        card.setPadding(pad, pad, pad, pad);

        String selfAgent = (forensicAgentId != null && !forensicAgentId.isEmpty()) ? forensicAgentId : RegistryManager.getAgentId(this);
        boolean isSelfHost = com.jdroidx.jfindme.utils.DevicePresentationResolver.isCircleHost(this, selfAgent, null);

        // Owner/Self Avatar (100% True Circular Masking with Theme Ring)
        // [Variables] avatar, avBg, avSize, selfAgent, isSelfHost | [Constants] None | [Dependencies] AvatarLoader, GradientDrawable, DevicePresentationResolver | [Integration Points] buildRootGuardianAnchor SSOT circular avatar
        ImageView avatar = new ImageView(this);
        AvatarLoader.bindCurrentUserAvatar(this, avatar);
        AvatarLoader.applyCircularShape(avatar);
        GradientDrawable avBg = new GradientDrawable();
        avBg.setShape(GradientDrawable.OVAL);
        avBg.setColor(getPrimaryColor());
        avBg.setStroke(scale(2), getGradientStart());
        avatar.setBackground(avBg);
        int avSize = UiArchitect.getUniversalAvatarSize(this);
        card.addView(avatar, new LinearLayout.LayoutParams(avSize, avSize));

        // Details
        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        details.setPadding(scale(12), 0, 0, 0);
        details.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView tvName = new TextView(this);
        TextView tvSub = new TextView(this);

        String myName = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveDisplayName(this, selfAgent, RegistryManager.getUserNickname(this));
        // Device Pairing shows ONLY the device name (never role labels)
        tvName.setText(myName.toUpperCase() + " (YOU)");
        tvSub.setText("🟢 ONLINE NOW");
        tvName.setTextColor(getTextColor());
        tvName.setTypeface(null, Typeface.BOLD);
        UiArchitect.applyText(this, tvName, "TEXT_TITLE");
        details.addView(tvName);

        tvSub.setTextColor(Color.parseColor("#00E676"));
        UiArchitect.applyText(this, tvSub, "TEXT_MINI");
        details.addView(tvSub);

        card.addView(details);

        // Action: Manage profile
        ImageView pBtn = new ImageView(this);
        pBtn.setImageResource(android.R.drawable.ic_menu_manage);
        pBtn.setColorFilter(getGradientStart());
        int actSize = UiArchitect.getResponsiveIconSize(this, "ICON_TINY");
        pBtn.setLayoutParams(new LinearLayout.LayoutParams(actSize, actSize));
        pBtn.setFocusable(true);
        pBtn.setClickable(true);
        pBtn.setOnClickListener(v -> startActivity(new Intent(this, com.jdroidx.jfindme.ui.settings.ProfileActivity.class)));
        card.addView(pBtn);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, scale(10));
        card.setLayoutParams(lp);

        return card;
    }

    // [Variables] uid, node, authUid, agentId, deviceUid, myHwId, uid2Obj, uid2 | [Constants] "UNKNOWN_UID" | [Dependencies] DevicePresentationResolver, FirebaseAuth, RegistryManager, FirebasePairingManager | [Integration Points] NetworkGatewayActivity SSOT self node check
    private boolean isSelfNode(String uid, Map<String, Object> node) {
        if (uid == null || uid.trim().isEmpty() || "UNKNOWN_UID".equalsIgnoreCase(uid)) return false;
        if (com.jdroidx.jfindme.utils.DevicePresentationResolver.isSelfDevice(this, uid)) return true;

        if (safeUid != null && !safeUid.isEmpty() && uid.equalsIgnoreCase(safeUid)) return true;
        if (forensicAgentId != null && !forensicAgentId.isEmpty() && uid.equalsIgnoreCase(forensicAgentId)) return true;

        String authUid = FirebaseAuth.getInstance().getUid();
        if (authUid != null && !authUid.isEmpty() && uid.equalsIgnoreCase(authUid)) return true;

        String agentId = RegistryManager.getOwnerAgentId(this);
        if (agentId != null && !agentId.isEmpty() && uid.equalsIgnoreCase(agentId)) return true;

        String deviceUid = RegistryManager.getString(this, "device_uid", "");
        if (!deviceUid.isEmpty() && uid.equalsIgnoreCase(deviceUid)) return true;

        String myHwId = FirebasePairingManager.INSTANCE.getDeviceId(this);
        if (myHwId != null && !myHwId.isEmpty() && uid.equalsIgnoreCase(myHwId)) return true;

        Object uid2Obj = node.get("uid_2");
        if (uid2Obj instanceof String) {
            String uid2 = ((String) uid2Obj).trim();
            if (!uid2.isEmpty()) {
                if (!deviceUid.isEmpty() && uid2.equalsIgnoreCase(deviceUid)) return true;
                if (myHwId != null && !myHwId.isEmpty() && uid2.equalsIgnoreCase(myHwId)) return true;
            }
        }

        return false;
    }

    private boolean matchesSearchFilter(String name, String role, String uid) {
        if (rosterSearchFilter == null || rosterSearchFilter.isEmpty()) return true;
        String q = rosterSearchFilter.toLowerCase();
        return (name != null && name.toLowerCase().contains(q))
                || (role != null && role.toLowerCase().contains(q))
                || (uid != null && uid.toLowerCase().contains(q));
    }

    private int getSmartSquareSize() {
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int padTotal = (getResponsivePaddingQuota() * 2) + scale(32);
        int available = (screenWidth - padTotal) / 2;
        return Math.max(scale(135), Math.min(scale(200), available));
    }

    private void clearLiveDeviceListeners() {
        for (Map.Entry<String, ValueEventListener> entry : liveDeviceListeners.entrySet()) {
            try {
                FirebaseComm.INSTANCE.getDevicesRef().child(entry.getKey()).removeEventListener(entry.getValue());
            } catch (Exception ignored) {}
        }
        liveDeviceListeners.clear();
    }

    private void rebuildRosterView(List<Map<String, Object>> liveData) {
        clearLiveDeviceListeners();
        currentCachedRoster = (liveData != null) ? liveData : new ArrayList<>();
        SystemLogger.INSTANCE.i(TAG, "rebuildRosterView called: liveData size=" + currentCachedRoster.size() + ", subTab=" + selectedRosterSubTab);
        if (rosterContainer == null) return;
        rosterContainer.removeAllViews();

        List<Map<String, Object>> guardians = new ArrayList<>();
        List<Map<String, Object>> spouses = new ArrayList<>();
        List<Map<String, Object>> children = new ArrayList<>();
        List<Map<String, Object>> friends = new ArrayList<>();

        com.jdroidx.jfindme.data.repository.DeviceRepository repoLocal = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(this);
        java.util.Set<String> scopedIds = (forensicAgentId != null && !forensicAgentId.isEmpty()) 
                ? repoLocal.getConnectedDeviceIds(forensicAgentId) 
                : java.util.Collections.emptySet();

        String selfAgent = (forensicAgentId != null && !forensicAgentId.isEmpty()) ? forensicAgentId : RegistryManager.getAgentId(this);
        String anchorNodeId = selfAgent;

        for (Map<String, Object> node : currentCachedRoster) {
            String uid = (String) node.get("uid_1");
            if (uid == null) uid = (String) node.get("uid");
            if (uid == null) uid = (String) node.get("identity_id");
            if (uid == null) uid = "UNKNOWN_UID";

            String cleanUid = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(uid);
            if (!com.jdroidx.jfindme.utils.DeviceIdentityHelper.isValidAgentId(cleanUid) && !com.jdroidx.jfindme.utils.DeviceIdentityHelper.isValidAgentId(uid)) {
                SystemLogger.INSTANCE.w(TAG, "rebuildRoster: skipping invalid non-agent ID node / auth UID: " + uid);
                continue;
            }
            if (com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(this, cleanUid) ||
                com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(this, uid)) {
                SystemLogger.INSTANCE.w(TAG, "rebuildRoster: permanently skipping decommissioned ghost node: " + uid);
                continue;
            }
            boolean isSelf = isSelfNode(uid, node);

            // 👑 Skip self/anchor node (rendered in the top Root Guardian Anchor)
            boolean isAnchorNode = (anchorNodeId != null && !anchorNodeId.isEmpty() && 
                    (uid.equalsIgnoreCase(anchorNodeId) || cleanUid.equalsIgnoreCase(anchorNodeId)));
            if (isSelf || isAnchorNode) {
                SystemLogger.INSTANCE.i(TAG, "rebuildRoster: node " + uid + " isSelf/isAnchorNode=true, skipping in member list");
                continue;
            }

            // [Variables] primeTarget: String, isPrime: boolean, canon: String, cleanUid: String, actGrp: String, ssotRole: String, primeChildId: String, isPrimeChild: boolean, isChild: boolean, isSpouse: boolean, isGuardian: boolean, isFriend: boolean, isDecom: boolean, isDel: boolean, isCanonical: boolean | [Constants] "Member" | [Dependencies] RegistryManager, DeviceIdentityHelper, DeviceRepository, DevicePresentationResolver | [Integration Points] NetworkGatewayActivity dynamic roster categorization & SSOT Identity
            // 🛡️ Scoped Connected Device SSOT: strictly isolate to respective connected peers and prime target
            String primeTarget = com.jdroidx.jfindme.utils.RegistryManager.getPrimeTargetDeviceId(this);
            String actGrp = com.jdroidx.jfindme.utils.RegistryManager.getEffectiveActiveGroup(this);
            String canon = repoLocal.resolveAgentIdLocally(uid);

            boolean isCanonical = com.jdroidx.jfindme.utils.DeviceIdentityHelper.isCanonicalRosterId(cleanUid) || com.jdroidx.jfindme.utils.DeviceIdentityHelper.isCanonicalRosterId(uid);
            boolean isDecom = !isCanonical && (com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(this, cleanUid) ||
                com.jdroidx.jfindme.utils.RegistryManager.isAgentIdDecommissioned(this, uid));
            boolean isDel = !isCanonical && (repoLocal.isDeviceDeleted(cleanUid, actGrp) || repoLocal.isDeviceDeleted(uid, actGrp));

            if (isDecom || isDel) {
                SystemLogger.INSTANCE.i(TAG, "rebuildRoster: node " + uid + " isDecom=" + isDecom + " isDel=" + isDel + ", skipping");
                continue;
            }

            String name = (String) node.get("fullName");
            if (name == null) name = (String) node.get("display_name");
            String role = (String) node.get("role_type");
            if (role == null) role = (String) node.get("role_title");
            if (role == null) role = "Member";

            String myDevId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(this);
            String ssotRole = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveRoleString(this, uid, null, myDevId);
            if (ssotRole == null || ssotRole.isEmpty() || "Member".equalsIgnoreCase(ssotRole) || "Device".equalsIgnoreCase(ssotRole) || "Host".equalsIgnoreCase(ssotRole)) {
                if (cleanUid != null && !cleanUid.isEmpty()) {
                    ssotRole = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveRoleString(this, cleanUid, null, myDevId);
                }
            }
            if (ssotRole != null && !ssotRole.isEmpty() && !"Member".equalsIgnoreCase(ssotRole) && !"Device".equalsIgnoreCase(ssotRole) && !"Host".equalsIgnoreCase(ssotRole)) {
                role = ssotRole;
            }
            name = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveDisplayName(this, uid, name);
            node.put("role_type", role);
            node.put("fullName", name);
            node.put("display_name", name);

            if (!matchesSearchFilter(name, role, uid)) {
                SystemLogger.INSTANCE.i(TAG, "rebuildRoster: node " + uid + " filtered by search query");
                continue;
            }

            Object fr = node.get("is_friend");
            boolean isF = false;
            if (fr instanceof Boolean) isF = (Boolean) fr;
            else if (fr instanceof Number) isF = ((Number) fr).intValue() == 1;
            else if (fr instanceof String) isF = "1".equals(fr) || "true".equalsIgnoreCase((String) fr);

            Object adm = node.get("is_admin");
            boolean isAdm = false;
            if (adm instanceof Boolean) isAdm = (Boolean) adm;
            else if (adm instanceof Number) isAdm = ((Number) adm).intValue() == 1;
            else if (adm instanceof String) isAdm = "1".equals(adm) || "true".equalsIgnoreCase((String) adm);

            String upper = role.toUpperCase();
            String primeChildId = com.jdroidx.jfindme.utils.RegistryManager.getPrimeTargetDeviceId(this);
            boolean isPrimeChild = (primeChildId != null && !primeChildId.isEmpty() && (primeChildId.equalsIgnoreCase(uid) || primeChildId.equalsIgnoreCase(cleanUid)));
            boolean isChild = isPrimeChild || upper.contains("CHILD") || upper.contains("DAUGHTER") || upper.contains("SON") || upper.contains("WARD") || upper.contains("DEPENDENT");
            boolean isPrime = isChild || (primeTarget != null && !primeTarget.isEmpty() && (primeTarget.equalsIgnoreCase(uid) || primeTarget.equalsIgnoreCase(cleanUid) || (canon != null && primeTarget.equalsIgnoreCase(canon))));

            if (!isPrime && (scopedIds == null || (!scopedIds.contains(uid) && (canon == null || !scopedIds.contains(canon)) && (cleanUid == null || !scopedIds.contains(cleanUid))))) {
                SystemLogger.INSTANCE.i(TAG, "rebuildRoster: node " + uid + " filtered by scopedIds");
                continue;
            }

            boolean isSpouse = !isChild && (upper.contains("SPOUSE") || upper.contains("WIFE") || upper.contains("HUSBAND") || upper.contains("PARTNER"));
            boolean isGuardian = !isChild && !isSpouse && (isAdm || upper.contains("FATHER") || upper.contains("MOTHER") || upper.contains("GUARDIAN") || upper.contains("PARENT") || upper.contains("ADMIN") || upper.contains("CO_GUARDIAN"));
            boolean isFriend = !isChild && !isSpouse && !isGuardian && (isF || com.jdroidx.jfindme.engine.security.PrivacyEngine.isFriendOrRestrictedRole(role));
            boolean isFamilyMember = !isChild && !isSpouse && !isGuardian && !isFriend && (upper.contains("FAMILY") || upper.contains("RELATIVE") || upper.contains("SIBLING") || upper.contains("BROTHER") || upper.contains("SISTER"));

            // 🛡️ Ground Truth SSOT Protection: Dynamic Prime Target child evaluation
            String primeTargetId = com.jdroidx.jfindme.utils.RegistryManager.getPrimeTargetDeviceId(this);
            if (cleanUid.equalsIgnoreCase(primeTargetId) || uid.equalsIgnoreCase(primeTargetId)) {
                isChild = true;
                isSpouse = false;
                isGuardian = false;
                isFriend = false;
                isFamilyMember = false;
            }

            SystemLogger.INSTANCE.i(TAG, "rebuildRoster: ACCEPTED node " + uid + " (" + name + "), role=" + role + ", isChild=" + isChild + ", isSpouse=" + isSpouse + ", isGuardian=" + isGuardian + ", isFriend=" + isFriend);

            if (isChild) {
                children.add(node);
            } else if (isSpouse) {
                spouses.add(node);
            } else if (isFamilyMember) {
                // Ordinary Family members belong in spouses/family list, NOT Guardians
                spouses.add(node);
            } else if (isGuardian) {
                guardians.add(node);
            } else if (isFriend) {
                friends.add(node);
            } else {
                // 🛡️ Unclassified nodes default to Friends, not Guardians.
                friends.add(node);
            }
        }

        SystemLogger.INSTANCE.i(TAG, "rebuildRosterView parsed: guardians=" + guardians.size() + ", spouses=" + spouses.size() + ", children=" + children.size() + ", friends=" + friends.size());

        // Accurate total count: exact distinct peers + 1 (Master Anchor)
        int familyCount = guardians.size() + spouses.size() + children.size() + 1;
        int friendsCount = friends.size();
        int totalCount = (selectedRosterSubTab == ROSTER_SUBTAB_FAMILY) ? familyCount : friendsCount;

        // Statistics Chip
        LinearLayout statsCard = new LinearLayout(this);
        statsCard.setOrientation(LinearLayout.HORIZONTAL);
        statsCard.setGravity(Gravity.CENTER_VERTICAL);
        UiArchitect.applyCard(this, statsCard, "CARD_STANDARD");
        statsCard.setPadding(scale(12), scale(8), scale(12), scale(8));

        TextView tvStats = new TextView(this);
        String label = (selectedRosterSubTab == ROSTER_SUBTAB_FAMILY) 
                ? "📊 ACTIVE FAMILY NODES: " + totalCount 
                : "📊 LINKED P2P FRIENDS: " + totalCount;
        tvStats.setText(label);
        tvStats.setTextColor(getGradientStart());
        tvStats.setTypeface(null, Typeface.BOLD);
        UiArchitect.applyText(this, tvStats, "TEXT_TITLE");
        statsCard.addView(tvStats);

        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.setMargins(0, 0, 0, scale(10));
        rosterContainer.addView(statsCard, sLp);

        if (selectedRosterSubTab == ROSTER_SUBTAB_FAMILY) {
            // Render Owner Device Card for Family tab (Name-only, no role labels)
            rosterContainer.addView(buildRootGuardianAnchor());

            List<Map<String, Object>> pairedFamilyDevices = new ArrayList<>();
            // Priority Order: Direct Family (Spouses -> Children) first, Guardians last (only if present)
            pairedFamilyDevices.addAll(spouses);
            pairedFamilyDevices.addAll(children);
            if (!guardians.isEmpty()) {
                pairedFamilyDevices.addAll(guardians);
            }

            if (!pairedFamilyDevices.isEmpty()) {
                renderRosterCategoryHeader("📱 PAIRED DEVICES (" + pairedFamilyDevices.size() + ")", getGradientStart());
                for (Map<String, Object> node : pairedFamilyDevices) {
                    rosterContainer.addView(buildMemberCard(node, getGradientStart()));
                }
            }

            if (pairedFamilyDevices.isEmpty()) {
                boolean isFiltered = rosterSearchFilter != null && !rosterSearchFilter.isEmpty();
                String desc = isFiltered
                        ? "No family members match \"" + rosterSearchFilter + "\". Tap below to clear filter."
                        : "Pair a family member using the Remote Cloud or Nearby P2P tab.";
                String action = isFiltered ? "CLEAR SEARCH" : "GENERATE CLOUD PIN";
                Runnable run = isFiltered 
                        ? () -> {
                            rosterSearchFilter = "";
                            if (etRosterSearch != null) etRosterSearch.setText("");
                            else rebuildRosterView(currentCachedRoster);
                        }
                        : () -> switchToTab(TAB_REMOTE_CLOUD);

                View empty = UiArchitect.createEmptyStateCard(
                        this,
                        isFiltered ? "No Matching Family" : "No Family Members Added",
                        desc,
                        android.R.drawable.ic_menu_add,
                        action,
                        run
                );
                rosterContainer.addView(empty);
            }
        } else {
            // Selected Sub-Tab: FRIENDS (Name-only peer device cards)
            if (!friends.isEmpty()) {
                renderRosterCategoryHeader("📱 PEER DEVICES (" + friends.size() + ")", getGradientEnd());
                for (Map<String, Object> node : friends) {
                    rosterContainer.addView(buildMemberCard(node, getGradientEnd()));
                }
            } else {
                boolean isFiltered = rosterSearchFilter != null && !rosterSearchFilter.isEmpty();
                String desc = isFiltered
                        ? "No friends match \"" + rosterSearchFilter + "\". Tap below to clear filter."
                        : "Pair a friend using the Nearby P2P or Remote Cloud tab.";
                String action = isFiltered ? "CLEAR SEARCH" : "START P2P SESSION";
                Runnable run = isFiltered 
                        ? () -> {
                            rosterSearchFilter = "";
                            if (etRosterSearch != null) etRosterSearch.setText("");
                            else rebuildRosterView(currentCachedRoster);
                        }
                        : () -> switchToTab(TAB_NEARBY_P2P);

                View empty = UiArchitect.createEmptyStateCard(
                        this,
                        isFiltered ? "No Matching Friends" : "No Friends Linked",
                        desc,
                        android.R.drawable.ic_menu_share,
                        action,
                        run
                );
                rosterContainer.addView(empty);
            }
        }
    }

    private void renderRosterCategoryHeader(String titleText, int color) {
        TextView tv = new TextView(this);
        tv.setText(titleText);
        tv.setTextColor(color);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(scale(6), scale(10), 0, scale(4));
        UiArchitect.applyText(this, tv, "TEXT_LABEL");
        rosterContainer.addView(tv);
    }

    private View buildMemberCard(Map<String, Object> node, int accentColor) {
        String uid = (String) node.get("uid_1");
        if (uid == null) uid = (String) node.get("uid");
        if (uid == null) uid = (String) node.get("identity_id");
        if (uid == null) uid = "UNKNOWN_UID";

        String name = (String) node.get("fullName");
        if (name == null) name = (String) node.get("display_name");
        if (name == null) name = "Secure Node";

        String role = (String) node.get("role_type");
        if (role == null) role = (String) node.get("role_title");
        if (role == null) role = "Member";

        // [Variables] cleanUid, ssotRole, finalUid, finalName, finalRole | [Constants] "Member", "Secure Node" | [Dependencies] DeviceIdentityHelper, DevicePresentationResolver | [Integration Points] buildMemberCard SSOT display name & role
        String cleanUid = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(uid);
        String myDevId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(this);
        String ssotRole = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveRoleString(this, uid, null, myDevId);
        if (ssotRole == null || ssotRole.isEmpty() || "Member".equalsIgnoreCase(ssotRole) || "Device".equalsIgnoreCase(ssotRole) || "Host".equalsIgnoreCase(ssotRole)) {
            if (cleanUid != null && !cleanUid.isEmpty()) {
                ssotRole = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveRoleString(this, cleanUid, null, myDevId);
            }
        }
        if (ssotRole != null && !ssotRole.isEmpty() && !"Member".equalsIgnoreCase(ssotRole) && !"Device".equalsIgnoreCase(ssotRole) && !"Host".equalsIgnoreCase(ssotRole)) {
            role = ssotRole;
        }
        name = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveDisplayName(this, uid, name);

        final String finalUid = uid;
        final String finalName = name;
        final String finalRole = role;

        // [Variables] | [Constants] | [Dependencies] | [Integration Points]
        // ACL Permissions Mask & Live Telemetry Status Resolution
        Object pMaskObj = node.get("permissions_mask");
        int pMask = 0xFF;
        if (pMaskObj != null) {
            try {
                if (pMaskObj instanceof Number) {
                    pMask = ((Number) pMaskObj).intValue();
                } else {
                    String pStr = pMaskObj.toString().trim();
                    if (pStr.startsWith("0x") || pStr.startsWith("0X")) {
                        pMask = Integer.parseInt(pStr.substring(2), 16);
                    } else {
                        pMask = Integer.parseInt(pStr);
                    }
                }
            } catch (Exception ignored) {}
        }
        final boolean isTrackingActive = (pMask & 0x01) != 0;
        final String trackingTag = isTrackingActive ? " \u2022 \uD83D\uDEF0\uFE0F GPS Active" : " \u2022 \uD83D\uDEAB GPS Paused";

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        UiArchitect.applyCard(this, card, "CARD_STANDARD");
        int pad = scale(12);
        card.setPadding(pad, pad, pad, pad);
        card.setFocusable(true);
        card.setClickable(true);

        // Member Avatar
        // [Variables] avatar, avatarRef, finalUid | [Constants] "butterfly" | [Dependencies] DevicePresentationResolver, AvatarLoader | [Integration Points] SSOT Network Card Rendering
        // Member Avatar with SSOT Lookup, 100% True Circular Masking & RAG Ring
        // [Variables] avatar, avatarRef, avBg, avSize | [Constants] None | [Dependencies] DevicePresentationResolver, AvatarLoader | [Integration Points] SSOT Network Card Rendering
        ImageView avatar = new ImageView(this);
        String avatarRef = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveAvatarId(this, finalUid, (String) node.get("avatar_id"));
        com.jdroidx.jfindme.utils.AvatarLoader.bindAvatar(this, avatar, finalUid, avatarRef);
        com.jdroidx.jfindme.utils.AvatarLoader.applyCircularShape(avatar);

        avatar.setPadding(3, 3, 3, 3);
        GradientDrawable avBg = new GradientDrawable();
        avBg.setShape(GradientDrawable.OVAL);
        avBg.setColor(getPrimaryColor());
        avBg.setStroke(scale(2), accentColor);
        avatar.setBackground(avBg);
        int avSize = UiArchitect.getUniversalAvatarSize(this);
        card.addView(avatar, new LinearLayout.LayoutParams(avSize, avSize));

        // Details Block
        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        details.setPadding(scale(12), 0, 0, 0);
        details.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        String rUpper = finalRole.toUpperCase();
        String roleIcon = "👥";
        if (rUpper.contains("FATHER") || rUpper.contains("MOTHER") || rUpper.contains("GUARDIAN") || rUpper.contains("ADMIN")) roleIcon = "👑";
        else if (rUpper.contains("SPOUSE") || rUpper.contains("WIFE") || rUpper.contains("HUSBAND") || rUpper.contains("PARTNER")) roleIcon = "💍";
        else if (rUpper.contains("CHILD") || rUpper.contains("SON") || rUpper.contains("DAUGHTER") || rUpper.contains("KID")) roleIcon = "🧸";
        else if (rUpper.contains("FRIEND") || rUpper.contains("PEER") || rUpper.contains("COLLEAGUE")) roleIcon = "🤝";
        final String finalRoleIcon = roleIcon;

        // [Variables] displayNodeName, tvName, isSelf | [Constants] None | [Dependencies] DevicePresentationResolver, UiArchitect | [Integration Points] SSOT Display Name resolution
        String displayNodeName = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveDisplayName(this, finalUid, finalName);
        if (isSelfNode(finalUid, node)) {
            displayNodeName = displayNodeName + " (YOU)";
        }

        TextView tvName = new TextView(this);
        tvName.setText(displayNodeName.toUpperCase());
        tvName.setTextColor(getTextColor());
        tvName.setTypeface(null, Typeface.BOLD);
        UiArchitect.applyText(this, tvName, "TEXT_TITLE");
        details.addView(tvName);

        // Resolve initial RAG status from SQLite vitals + LocationRepository SSOT
        java.util.Map<String, Object> vitals = db.getDeviceVitals(finalUid);
        long initTs = 0L;
        int initBatt = 100;
        if (vitals != null) {
            Object vTs = vitals.get(com.jdroidx.jfindme.data.local.tables.DeviceVitalsTable.COL_LAST_SEEN);
            if (vTs instanceof Number) initTs = ((Number) vTs).longValue();
            Object vBat = vitals.get(com.jdroidx.jfindme.data.local.tables.DeviceVitalsTable.COL_BATTERY_LEVEL);
            if (vBat instanceof Number) initBatt = ((Number) vBat).intValue();
        }
        com.jdroidx.jfindme.data.model.UserLocation cachedLoc = 
            com.jdroidx.jfindme.data.repository.LocationRepository.Companion.getInstance(this).getLatestLocationFor(finalUid);
        if (cachedLoc != null && cachedLoc.getLongTimestamp() > initTs) {
            initTs = cachedLoc.getLongTimestamp();
            if (cachedLoc.getBatteryLevel() > 0) initBatt = cachedLoc.getBatteryLevel();
        }
        boolean isDeleted = db.isDeviceDeleted(finalUid);
        boolean isPendingUnlink = db.isDevicePendingUnlink(finalUid);
        com.jdroidx.jfindme.utils.DeviceRagEngine.EvaluationResult initRag = 
            com.jdroidx.jfindme.utils.DeviceRagEngine.evaluate(initTs, initBatt, cachedLoc != null && cachedLoc.isSosActive(), isDeleted, false, isPendingUnlink);

        // Device Pairing screen shows ONLY Name + Live Telemetry Status (zero role labels)
        TextView tvStatus = new TextView(this);
        tvStatus.setText(initRag.getStatusText() + (isTrackingActive ? "" : " (Paused)"));
        tvStatus.setTextColor(initRag.getStatusColor());
        card.setAlpha(initRag.getCardAlpha());
        avBg.setStroke(scale(2), initRag.getStrokeColor());
        UiArchitect.applyText(this, tvStatus, "TEXT_MINI");
        details.addView(tvStatus);

        card.addView(details);

        // Unified Actions Layout (Stagewise ICON_TINY so edit/delete icons match owner tile size)
        LinearLayout actionsLayout = new LinearLayout(this);
        actionsLayout.setOrientation(LinearLayout.HORIZONTAL);
        actionsLayout.setGravity(Gravity.CENTER_VERTICAL);

        int actTouchSize = UiArchitect.getResponsiveIconSize(this, "ICON_TINY");
        int actIconPad = Math.max(4, actTouchSize / 6);

        // Action 1: Settings / Person Details
        ImageView infoBtn = new ImageView(this);
        infoBtn.setImageResource(android.R.drawable.ic_menu_manage);
        infoBtn.setColorFilter(accentColor);
        infoBtn.setPadding(actIconPad, actIconPad, actIconPad, actIconPad);
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(actTouchSize, actTouchSize);
        iLp.setMargins(scale(2), 0, scale(2), 0);
        infoBtn.setLayoutParams(iLp);
        infoBtn.setFocusable(true);
        infoBtn.setClickable(true);
        infoBtn.setOnClickListener(v -> {
            triggerHapticFeedback();
            Intent pdIntent = new Intent(this, PersonDetailsActivity.class);
            pdIntent.putExtra("TARGET_UID", finalUid);
            pdIntent.putExtra("TARGET_ROLE", finalRole);
            pdIntent.putExtra("TARGET_NAME", finalName);
            startActivity(pdIntent);
        });
        actionsLayout.addView(infoBtn);

        // Action 2: Delete / Purge
        ImageView delBtn = new ImageView(this);
        delBtn.setImageResource(android.R.drawable.ic_menu_delete);
        delBtn.setColorFilter(Color.parseColor("#FF5252"));
        delBtn.setPadding(actIconPad, actIconPad, actIconPad, actIconPad);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(actTouchSize, actTouchSize);
        dLp.setMargins(scale(2), 0, scale(2), 0);
        delBtn.setLayoutParams(dLp);
        delBtn.setFocusable(true);
        delBtn.setClickable(true);
        delBtn.setOnClickListener(v -> promptPurgeMemberDialog(finalUid, finalName));
        actionsLayout.addView(delBtn);

        card.addView(actionsLayout);

        // Tap card to navigate directly to Live Map focus (with privacy awareness)
        card.setOnClickListener(v -> {
            triggerHapticFeedback();
            if (!isTrackingActive) {
                AlertDialog dialog = new AlertDialog.Builder(this)
                    .setTitle("\uD83D\uDEAB Live Tracking Paused")
                    .setMessage("Live GPS tracking is currently paused for " + finalName + " in Person Details privacy settings.\n\nEnable tracking in Person Details to view live markers on the map.")
                    .setPositiveButton("Manage Profile", (d, w) -> {
                        Intent pdIntent = new Intent(this, PersonDetailsActivity.class);
                        pdIntent.putExtra("TARGET_UID", finalUid);
                        pdIntent.putExtra("TARGET_ROLE", finalRole);
                        pdIntent.putExtra("TARGET_NAME", finalName);
                        startActivity(pdIntent);
                    })
                    .setNegativeButton("Open Map Anyway", (d, w) -> {
                        Intent mapIntent = new Intent(this, MapActivity.class);
                        mapIntent.putExtra("target_uid", finalUid);
                        startActivity(mapIntent);
                    })
                    .create();
                showSafeDialog(dialog);
                return;
            }
            Intent mapIntent = new Intent(this, MapActivity.class);
            mapIntent.putExtra("target_uid", finalUid);
            startActivity(mapIntent);
        });

        // Async resolve Firebase live status & avatar with full Live Map parity
        ValueEventListener liveListener = new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot locSnap) {
                if (!isFinishing() && !isDestroyed()) {
                    DataSnapshot prof = locSnap.child("profile");
                    DataSnapshot live = locSnap.child("device").child("live");

                    String avId = prof.child("avatar_id").getValue(String.class);
                    if (avId == null) avId = prof.child("equipped_avatar_id").getValue(String.class);
                    if (avId == null) avId = live.child("avatar_id").getValue(String.class);
                    if (avId == null) avId = locSnap.child("avatar_id").getValue(String.class);
                    if (avId == null || avId.isEmpty() || avId.equals("1")) {
                        avId = db.getDeviceCentricAvatar(finalUid);
                    }
                    if (avId == null || avId.isEmpty()) avId = "butterfly";
                    // [Variables] finalUid, avId | [Constants] "butterfly" | [Dependencies] AvatarLoader | [Integration Points] SSOT Live Gateway Avatar
                    AvatarLoader.bindAvatar(NetworkGatewayActivity.this, avatar, finalUid, avId);

                    String cloudName = prof.child("fullName").getValue(String.class);
                    if (cloudName == null) cloudName = prof.child("full_name").getValue(String.class);
                    if (cloudName == null) cloudName = prof.child("name").getValue(String.class);
                    if (cloudName == null) cloudName = live.child("userName").getValue(String.class);
                    // [Variables] resolvedLiveName | [Constants] None | [Dependencies] DevicePresentationResolver | [Integration Points] NetworkGatewayActivity live name observer
                    String resolvedLiveName = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveDisplayName(NetworkGatewayActivity.this, finalUid, cloudName);
                    if (isSelfNode(finalUid, node)) {
                        resolvedLiveName = resolvedLiveName + " (YOU)";
                    }
                    tvName.setText(resolvedLiveName.toUpperCase());

                    long ts = 0L;
                    Object tsObj = live.child("last_heartbeat").getValue();
                    if (tsObj == null) tsObj = live.child("timestamp").getValue();
                    if (tsObj == null) tsObj = locSnap.child("telemetry").child("last_heartbeat").getValue();
                    if (tsObj == null) tsObj = locSnap.child("last_heartbeat").getValue();
                    if (tsObj == null) tsObj = live.child("updated_at").getValue();
                    if (tsObj == null) tsObj = locSnap.child("timestamp").getValue();
                    if (tsObj instanceof Number) {
                        ts = ((Number) tsObj).longValue();
                    } else if (tsObj instanceof String) {
                        try {
                            String s = (String) tsObj;
                            if (s.matches("^\\d{13}$")) {
                                ts = Long.parseLong(s);
                            } else if (s.matches("^\\d{10}$")) {
                                ts = Long.parseLong(s) * 1000L;
                            } else if (s.length() == 16) {
                                SimpleDateFormat sdfIn = new SimpleDateFormat("yyyyMMddHHmmssSS", Locale.US);
                                Date d = sdfIn.parse(s);
                                if (d != null) ts = d.getTime();
                            } else {
                                String[] patterns = new String[]{"yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd'T'HH:mm:ss", "yyyyMMddHHmmss"};
                                for (String p : patterns) {
                                    try {
                                        SimpleDateFormat sdf = new SimpleDateFormat(p, Locale.US);
                                        Date d = sdf.parse(s);
                                        if (d != null) { ts = d.getTime(); break; }
                                    } catch (Exception ignored) {}
                                }
                            }
                        } catch (Exception ignored) {
                            ts = 0L;
                        }
                    }

                    com.jdroidx.jfindme.data.model.UserLocation liveLoc = 
                        com.jdroidx.jfindme.data.repository.LocationRepository.Companion.getInstance(NetworkGatewayActivity.this).getLatestLocationFor(finalUid);
                    if (liveLoc != null && liveLoc.getLongTimestamp() > ts) {
                        ts = liveLoc.getLongTimestamp();
                    }
                    if (ts <= 0L) {
                        Map<String, Object> hLoc = db.getLatestHistoricalLocation(finalUid);
                        if (hLoc != null && hLoc.get("timestamp") instanceof Number) {
                            ts = ((Number) hLoc.get("timestamp")).longValue();
                        }
                    }

                    // [Variables] batt, batObj, batPctObj, telemBat, liveLoc, prevBatt, isSos, curDeleted, curPendingUnlink, rag, resolvedBatt | [Constants] None | [Dependencies] DeviceRagEngine, AvatarLoader, DatabaseHelper | [Integration Points] NetworkGatewayActivity, DeviceVitalsTable
                    int batt = -1;
                    Object batObj = live.child("battery").getValue();
                    if (batObj instanceof Number) batt = ((Number) batObj).intValue();
                    if (batt < 0) {
                        Object batPctObj = live.child("battery_pct").getValue();
                        if (batPctObj instanceof Number) batt = ((Number) batPctObj).intValue();
                    }
                    if (batt < 0) {
                        Object telemBat = locSnap.child("telemetry").child("battery_pct").getValue();
                        if (telemBat instanceof Number) batt = ((Number) telemBat).intValue();
                    }
                    if (batt < 0 && liveLoc != null && liveLoc.getBatteryLevel() >= 0) {
                        batt = liveLoc.getBatteryLevel();
                    }
                    if (batt < 0) {
                        int prevBatt = db.getLatestBatteryLevel(finalUid);
                        if (prevBatt >= 0) batt = prevBatt;
                    }

                    boolean isSos = Boolean.TRUE.equals(locSnap.child("telemetry").child("is_sos").getValue(Boolean.class))
                        || Boolean.TRUE.equals(live.child("sos").getValue(Boolean.class))
                        || (liveLoc != null && liveLoc.isSosActive());
                    boolean curDeleted = db.isDeviceDeleted(finalUid);
                    boolean curPendingUnlink = db.isDevicePendingUnlink(finalUid);

                    // 🚦 Evaluate Unified Enterprise RAG Status
                    com.jdroidx.jfindme.utils.DeviceRagEngine.EvaluationResult rag = 
                        com.jdroidx.jfindme.utils.DeviceRagEngine.evaluate(ts, batt, isSos, curDeleted, false, curPendingUnlink);

                    // Device Pairing keeps cards Name + Live Status only (never displays role labels)
                    tvStatus.setText(rag.getStatusText() + (isTrackingActive ? "" : " (Paused)"));
                    tvStatus.setTextColor(rag.getStatusColor());
                    card.setAlpha(rag.getCardAlpha());
                    avBg.setStroke(scale(2), rag.getStrokeColor());
                    // [Variables] finalUid, avId, rag | [Constants] None | [Dependencies] AvatarLoader | [Integration Points] SSOT Desaturated Live Gateway Avatar
                    AvatarLoader.bindAvatar(NetworkGatewayActivity.this, avatar, finalUid, avId, rag.isDesaturated());

                    // SSOT Backfill to local SQLite DeviceVitals (GAP-01: Avoid forcing 100% on non-positive battery)
                    if (ts > 0L) {
                        int resolvedBatt = (batt >= 0 && batt <= 100) ? batt : (db.getLatestBatteryLevel(finalUid) >= 0 ? db.getLatestBatteryLevel(finalUid) : batt);
                        db.updateDeviceVitals(finalUid, resolvedBatt, ts, false, null);
                    }
                }
            }

            @Override
            public void onCancelled(DatabaseError error) {}
        };
        FirebaseComm.INSTANCE.getDevicesRef().child(finalUid).addValueEventListener(liveListener);
        liveDeviceListeners.put(finalUid, liveListener);

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(0, 0, 0, scale(8));
        card.setLayoutParams(cardLp);

        return card;
    }

    // =========================================================================
    // VI. PAIRING EXECUTION, VALIDATION & APPROVAL DIALOGS
    // =========================================================================

    private void launchBarcodeScanner() {
        triggerHapticFeedback();
        barcodeLauncher.launch(new ScanOptions()
                .setOrientationLocked(false)
                .setBeepEnabled(true)
                .setPrompt("Align Pairing QR Matrix within the Frame"));
    }

    private void validateAndShowRoleDialog(String input, int expectedLength, boolean isLocal) {
        String cleanInput = input == null ? "" : input.replaceAll("[\\s\\-\\:\\.]+", "").trim().toUpperCase();
        if (cleanInput.length() != expectedLength) {
            Toast.makeText(this, "Please enter a valid " + expectedLength + "-digit code.", Toast.LENGTH_SHORT).show();
            return;
        }
        triggerHapticFeedback();
        if (isLocal) {
            showRoleSelectionDialogForLocalJoin(cleanInput);
        } else {
            showRoleSelectionDialogBeforeJoin(cleanInput);
        }
    }

    /**
     * [Variables]: chosen
     * [Constants]: None
     * [Dependencies]: SecurityDialogManager
     * [Integration Points]: NetworkGatewayActivity, SecurityDialogManager, GatewayViewModel
     *
     * 🚀 V83 OOPS-based MVC SSOT Delegation: Calls centralized SecurityDialogManager.
     */
    private void showPinTtlSelectionDialog() {
        com.jdroidx.jfindme.ui.base.SecurityDialogManager.showPinTtlSelectionDialog(this, chosen -> {
            String ttlLabel = "⏱️ PIN Expiry TTL: " + chosen + " mins (Tap to adjust)";
            if (tvTtlChip != null) tvTtlChip.setText(ttlLabel);
            if (tvLocalTtlChip != null) tvLocalTtlChip.setText(ttlLabel);
            if (viewModel != null) {
                boolean isNearby = selectedTab == TAB_NEARBY_P2P;
                String activeCodeText = isNearby
                        ? (tvLocalCode != null ? tvLocalCode.getText().toString() : "")
                        : (tvCode != null ? tvCode.getText().toString() : "");
                if (isValidPairingCode(activeCodeText)) {
                    activeTimerIsLocal = isNearby;
                    viewModel.startCountdown(chosen, isNearby, () -> {
                        Toast.makeText(this, getString(com.jdroidx.jfindme.R.string.notif_networkgateway_pin_token_expired), Toast.LENGTH_SHORT).show();
                        return kotlin.Unit.INSTANCE;
                    });
                }
            }
        });
    }

    private void executeHostSessionSpinup() {
        executeHostSessionSpinup(true);
    }

    private void executeHostSessionSpinup(boolean withHaptic) {
        if (isSpinningUpCloud) return;
        isSpinningUpCloud = true;
        if (withHaptic) triggerHapticFeedback();
        if (tvCode != null) tvCode.setText("NEGOTIATING...");
        if (tvSyncStatus != null) {
            tvSyncStatus.setText("ALLOCATING CLOUD PIN...");
            tvSyncStatus.setTextColor(Color.parseColor("#F59E0B"));
        }
        if (pbCodeLoading != null) pbCodeLoading.setVisibility(View.VISIBLE);

        int ttlMinutes = RegistryManager.getPairingPinTtlMinutes(this, 5);

        FirebasePairingManager.INSTANCE.startHostPairingSession(this, (qrBitmap, code) -> {
            runOnUiThread(() -> {
                isSpinningUpCloud = false;
                if (pbCodeLoading != null) pbCodeLoading.setVisibility(View.GONE);
                if (code != null && !code.isEmpty()) {
                    if (tvCode != null) tvCode.setText(code);
                    activeTimerIsLocal = false;
                    viewModel.startCountdown(ttlMinutes, false, () -> {
                        AlertDialog dialog = new AlertDialog.Builder(this)
                            .setTitle("🔴 Cloud Pairing PIN Expired")
                            .setMessage("The current pairing session has timed out for security.\n\nWould you like to generate a fresh pairing PIN now?")
                            .setPositiveButton("⚡ REGENERATE PIN", (d, w) -> executeHostSessionSpinup())
                            .setNegativeButton("DISMISS", null)
                            .create();
                        showSafeDialog(dialog);
                        return kotlin.Unit.INSTANCE;
                    });
                    if (qrBitmap != null && ivQrCode != null) {
                        if (qrPlaceholderCloud != null) qrPlaceholderCloud.setVisibility(View.GONE);
                        ivQrCode.setImageBitmap(qrBitmap);
                        ivQrCode.setVisibility(View.VISIBLE);
                    }
                } else {
                    if (tvCode != null) tvCode.setText("RETRY");
                    if (tvSyncStatus != null) {
                        tvSyncStatus.setText("NETWORK ALLOCATION TIMED OUT");
                        tvSyncStatus.setTextColor(Color.RED);
                    }
                }
            });
            return kotlin.Unit.INSTANCE;
        }, (childDeviceId, childName, childRole) -> {
            runOnUiThread(() -> renderHostApprovalDialog(childDeviceId, childName, childRole, FirebasePairingManager.INSTANCE.getActivePairingCode()));
            return kotlin.Unit.INSTANCE;
        });
    }

    private void executeLocalHostSessionSpinup() {
        if (isSpinningUpLocal) return;
        if (!com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.isEffectiveGateActive(
                this, com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.GATE_BLUETOOTH_MESH)) {
            Toast.makeText(this, "Grant Bluetooth & Nearby P2P Mesh permission to host local session.", Toast.LENGTH_SHORT).show();
            com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.requestGate(
                this, com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.GATE_BLUETOOTH_MESH,
                com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.RC_SINGLE_GATE
            );
            return;
        }
        isSpinningUpLocal = true;
        triggerHapticFeedback();
        if (tvLocalCode != null) tvLocalCode.setText("SPINNING UP...");
        if (pbLocalLoading != null) pbLocalLoading.setVisibility(View.VISIBLE);

        int ttlMinutes = RegistryManager.getPairingPinTtlMinutes(this, 5);

        LocalPairingManager.INSTANCE.setOnLocalMergeCompletedCallback(() -> {
            runOnUiThread(() -> {
                Toast.makeText(this, getString(com.jdroidx.jfindme.R.string.notif_networkgateway_local_node_linked_successfully), Toast.LENGTH_LONG).show();
                viewModel.refreshLocalRoster();
                initiateCloudSync(forensicAgentId);
            });
            return kotlin.Unit.INSTANCE;
        });

        LocalPairingManager.INSTANCE.startLocalHostSession(this, localToken -> {
            runOnUiThread(() -> {
                isSpinningUpLocal = false;
                if (pbLocalLoading != null) pbLocalLoading.setVisibility(View.GONE);
                if (localToken == null || localToken.trim().isEmpty()) {
                    if (tvLocalCode != null) tvLocalCode.setText("RETRY");
                    if (tvLocalSyncStatus != null) {
                        tvLocalSyncStatus.setText("LOCAL P2P ALLOCATION FAILED");
                        tvLocalSyncStatus.setTextColor(Color.RED);
                    }
                    return;
                }
                if (tvLocalCode != null) tvLocalCode.setText(localToken);
                activeTimerIsLocal = true;
                viewModel.startCountdown(ttlMinutes, true, () -> {
                    AlertDialog dialog = new AlertDialog.Builder(this)
                        .setTitle("🔴 Local P2P Token Expired")
                        .setMessage("The local broadcast token has timed out.\n\nWould you like to spin up a fresh local token?")
                        .setPositiveButton("⚡ REGENERATE TOKEN", (d, w) -> executeLocalHostSessionSpinup())
                        .setNegativeButton("DISMISS", null)
                        .create();
                    showSafeDialog(dialog);
                    return kotlin.Unit.INSTANCE;
                });
                if (ivLocalQrCode != null) {
                    if (qrPlaceholderLocal != null) qrPlaceholderLocal.setVisibility(View.GONE);
                    generateQrCode(localToken, ivLocalQrCode);
                }
            });
            return kotlin.Unit.INSTANCE;
        });
    }

    // [Variables] code, isLocal, cleaned, sv, container, title, roles, icons, dialog, role, icon, card, lp, rText | [Constants] None | [Dependencies] UiArchitect, AlertDialog, ScrollView, LinearLayout | [Integration Points] NetworkGatewayActivity, barcodeLauncher, handleDeepLinkIntent
    /**
     * 🏷️ Unified Role Selection Dialog (OOPS MVC SSOT):
     * Eliminates duplicate code between Cloud and Nearby P2P role identification dialogs.
     */
    private void showRoleSelectionDialog(String code, boolean isLocal) {
        dismissActiveDialog();
        final String cleaned = code.trim().toUpperCase();
        ScrollView sv = new ScrollView(this);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(scale(20), scale(16), scale(20), scale(16));

        TextView title = new TextView(this);
        title.setText(isLocal ? "🏷️ IDENTIFY YOUR ROLE (NEARBY)" : "🏷️ IDENTIFY YOUR ROLE (CLOUD)");
        title.setTextColor(getTextColor());
        title.setTypeface(null, Typeface.BOLD);
        UiArchitect.applyText(this, title, "TEXT_TITLE");
        title.setPadding(0, 0, 0, scale(16));
        container.addView(title);

        String[] roles = {"Father", "Mother", "Guardian", "Spouse", "Child", "Friends"};
        String[] icons = {"👑", "👑", "🛡️", "💍", "🧸", "🤝"};
        AlertDialog dialog = new AlertDialog.Builder(this).create();

        for (int i = 0; i < roles.length; i++) {
            final String role = roles[i];
            final String icon = icons[i];
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(scale(14), scale(12), scale(16), scale(14));
            card.setClickable(true);
            card.setFocusable(true);
            UiArchitect.apply3DRoundedOptionCard(this, card, 0xFF10B981, false);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, scale(10));
            card.setLayoutParams(lp);

            TextView rText = new TextView(this);
            rText.setText(icon + "  " + role.toUpperCase());
            rText.setTextColor(isLocal ? getGradientEnd() : getGradientStart());
            rText.setTypeface(null, Typeface.BOLD);
            UiArchitect.applyText(this, rText, "TEXT_BODY");
            card.addView(rText);

            card.setOnClickListener(v -> {
                dialog.dismiss();
                promptGdprConsentAndJoin(cleaned, role, isLocal);
            });
            container.addView(card);
        }

        sv.addView(container);
        dialog.setView(sv);
        showSafeDialog(dialog);
    }

    private void showRoleSelectionDialogBeforeJoin(String code) {
        final String cleaned = extractPairingCode(code);
        UiArchitect.showFamilyVsFriendsRoleDialog(this, "🏷️ IDENTIFY YOUR ROLE (CLOUD)", roleEntry -> {
            promptGdprConsentAndJoin(cleaned, roleEntry.getTitle(), false);
        });
    }

    private void showRoleSelectionDialogForLocalJoin(String code) {
        final String cleaned = extractPairingCode(code);
        UiArchitect.showFamilyVsFriendsRoleDialog(this, "🏷️ IDENTIFY YOUR ROLE (NEARBY)", roleEntry -> {
            promptGdprConsentAndJoin(cleaned, roleEntry.getTitle(), true);
        });
    }

    private void promptGdprConsentAndJoin(String cleanedCode, String selectedRole, boolean isLocal) {
        ScrollView sv = new ScrollView(this);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(scale(20), scale(16), scale(20), scale(16));

        TextView title = new TextView(this);
        title.setText("🔒 PRIVACY & LOCATION DISCLOSURE");
        title.setTextColor(getTextColor());
        title.setTypeface(null, Typeface.BOLD);
        UiArchitect.applyText(this, title, "TEXT_TITLE");
        title.setPadding(0, 0, 0, scale(10));
        container.addView(title);

        TextView desc = new TextView(this);
        desc.setText("Under GDPR Article 6 & international privacy standards, by connecting as a [" + selectedRole + "], you authorize real-time telemetry synchronization with this private network:");
        desc.setTextColor(getSecondaryTextColor());
        UiArchitect.applyText(this, desc, "TEXT_BODY");
        desc.setPadding(0, 0, 0, scale(12));
        container.addView(desc);

        String[] clauses = {
            "✓ Continuous GPS & Geofence Boundary Alerts",
            "✓ Device Battery & Telemetry Shared with Group",
            "✓ 30-Day Rolling Storage Limit on Location History",
            "✓ One-Click Right to Erasure / Unlink at any time"
        };
        boolean isDarkMode = com.jdroidx.jfindme.ui.base.ThemeManager.isDarkTheme(getResolvedThemeId());
        for (String clause : clauses) {
            TextView cTv = new TextView(this);
            cTv.setText(clause);
            cTv.setTextColor(isDarkMode ? Color.parseColor("#00E676") : Color.parseColor("#047857"));
            UiArchitect.applyText(this, cTv, "TEXT_MINI");
            cTv.setTypeface(null, Typeface.BOLD);
            cTv.setPadding(0, 0, 0, scale(6));
            container.addView(cTv);
        }

        AlertDialog dialog = new AlertDialog.Builder(this).create();

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setPadding(0, scale(14), 0, 0);

        Button btnDecline = new Button(this);
        btnDecline.setText("❌ DECLINE");
        float density = getResources().getDisplayMetrics().density;
        UiArchitect.apply3DRoundedDialogButton(btnDecline, 0xFF64748B, 0xFF334155, 0xFF94A3B8, Color.WHITE, density);
        btnDecline.setOnClickListener(v -> dialog.dismiss());
        btnRow.addView(btnDecline, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        Button btnAgree = new Button(this);
        btnAgree.setText(getString(com.jdroidx.jfindme.R.string.title_networkgateway_agree_connect));
        int greenColor = getTacticalColor(com.jdroidx.jfindme.R.color.color_accent_green);
        UiArchitect.apply3DRoundedDialogButton(btnAgree, greenColor, 0xFF047857, 0xFF34D399, Color.WHITE, density);
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        aLp.setMargins(scale(8), 0, 0, 0);
        btnAgree.setLayoutParams(aLp);
        btnAgree.setOnClickListener(v -> {
            dialog.dismiss();
            if (isLocal) {
                executeLocalJoinRequestWithRole(cleanedCode, selectedRole);
            } else {
                executeChildJoinRequest(cleanedCode, selectedRole);
            }
        });
        btnRow.addView(btnAgree);

        container.addView(btnRow);
        sv.addView(container);
        dialog.setView(sv);
        showSafeDialog(dialog);
    }

    // [Variables] inputMatrix, selectedRole, myAgentId, success, message, multiSuccess, multiMsg, pinSuccess, pinMessage
    // [Constants] None
    // [Dependencies] DeviceIdentityHelper, PairingRepository, FirebasePairingManager, MapActivity, DatabaseHelper
    // [Integration Points] NetworkGatewayActivity, MapActivity, PairingRepository
    private void executeChildJoinRequest(String inputMatrix, String selectedRole) {
        if (inputMatrix != null && inputMatrix.length() == 6) {
            Toast.makeText(this, "Connecting to Circle [" + selectedRole + "]...", Toast.LENGTH_SHORT).show();
            String myAgentId = DeviceIdentityHelper.getOrGenerateAgentId(this);
            PairingRepository.joinCircleWithInviteCode(inputMatrix, myAgentId, (success, message) -> {
                runOnUiThread(() -> {
                    if (success) {
                        if (message != null && !message.isEmpty()) {
                            RegistryManager.setActiveGroup(NetworkGatewayActivity.this, message);
                        }
                        if (viewModel != null) {
                            viewModel.refreshLocalRoster();
                        }
                        androidx.localbroadcastmanager.content.LocalBroadcastManager.getInstance(NetworkGatewayActivity.this)
                                .sendBroadcast(new Intent("ACTION_ROSTER_REFRESH"));
                        Toast.makeText(NetworkGatewayActivity.this, "🎉 Joined Circle! Opening Map...", Toast.LENGTH_LONG).show();
                        startActivity(new Intent(NetworkGatewayActivity.this, MapActivity.class));
                        finish();
                    } else {
                        // Check multi-device close attachment session (3/4/5 devices using the same pairing code)
                        PairingRepository.joinMultiDevicePairingSession(inputMatrix, myAgentId, selectedRole, (multiSuccess, multiMsg) -> {
                            runOnUiThread(() -> {
                                if (Boolean.TRUE.equals(multiSuccess)) {
                                    if (viewModel != null) {
                                        viewModel.refreshLocalRoster();
                                    }
                                    androidx.localbroadcastmanager.content.LocalBroadcastManager.getInstance(NetworkGatewayActivity.this)
                                            .sendBroadcast(new Intent("ACTION_ROSTER_REFRESH"));
                                    Toast.makeText(NetworkGatewayActivity.this, "🎉 Multi-Device Close Attachment Complete! Opening Map...", Toast.LENGTH_LONG).show();
                                    startActivity(new Intent(NetworkGatewayActivity.this, MapActivity.class));
                                    finish();
                                } else {
                                    // Fallback to active pin session verification (FirebasePairingManager SSOT)
                                    FirebasePairingManager.INSTANCE.requestJoinGroup(NetworkGatewayActivity.this, inputMatrix, selectedRole, (pinSuccess, pinMessage) -> {
                                        runOnUiThread(() -> {
                                            if (pinSuccess && "FULLY_SYNCED".equals(pinMessage)) {
                                                if (viewModel != null) viewModel.refreshLocalRoster();
                                                androidx.localbroadcastmanager.content.LocalBroadcastManager.getInstance(NetworkGatewayActivity.this)
                                                        .sendBroadcast(new Intent("ACTION_ROSTER_REFRESH"));
                                                Toast.makeText(NetworkGatewayActivity.this, "Pairing Complete! Opening Map...", Toast.LENGTH_LONG).show();
                                                startActivity(new Intent(NetworkGatewayActivity.this, MapActivity.class));
                                                new Handler(Looper.getMainLooper()).postDelayed(NetworkGatewayActivity.this::finish, 1500);
                                            } else if (pinSuccess && "PENDING_HANDSHAKE".equals(pinMessage)) {
                                                // FirebasePairingManager.listenForAcceptance is already active and will emit FULLY_SYNCED after persisting roster & active_group
                                                Toast.makeText(NetworkGatewayActivity.this, "Handshake Sent! Waiting for Host Approval...", Toast.LENGTH_SHORT).show();
                                            } else {
                                                String errText = (pinMessage != null && !pinMessage.isEmpty()) ? pinMessage
                                                        : ((message != null && !"INTERACTIVE_HANDSHAKE".equals(message)) ? message : "Pairing Failed");
                                                Toast.makeText(NetworkGatewayActivity.this, errText, Toast.LENGTH_SHORT).show();
                                            }
                                        });
                                        return kotlin.Unit.INSTANCE;
                                    });
                                }
                            });
                        });
                    }
                });
            });
            return;
        }

        Toast.makeText(this, "Connecting to Cloud Session [" + selectedRole + "]...", Toast.LENGTH_SHORT).show();
        FirebasePairingManager.INSTANCE.requestJoinGroup(this, inputMatrix, selectedRole, (success, message) -> {
            runOnUiThread(() -> {
                if (success && "FULLY_SYNCED".equals(message)) {
                    if (viewModel != null) viewModel.refreshLocalRoster();
                    androidx.localbroadcastmanager.content.LocalBroadcastManager.getInstance(NetworkGatewayActivity.this)
                            .sendBroadcast(new Intent("ACTION_ROSTER_REFRESH"));
                    Toast.makeText(this, "Pairing Complete! Opening Map...", Toast.LENGTH_LONG).show();
                    startActivity(new Intent(this, MapActivity.class));
                    new Handler(Looper.getMainLooper()).postDelayed(this::finish, 1500);
                } else if (success && "PENDING_HANDSHAKE".equals(message)) {
                    Toast.makeText(this, "Handshake Sent! Waiting for Host Approval...", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, message != null ? message : "Pairing Failed", Toast.LENGTH_SHORT).show();
                }
            });
            return kotlin.Unit.INSTANCE;
        });
    }

    private void executeLocalJoinRequestWithRole(String inputMatrix, String selectedRole) {
        if (!com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.isEffectiveGateActive(
                this, com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.GATE_BLUETOOTH_MESH)) {
            Toast.makeText(this, "Grant Bluetooth & Nearby P2P Mesh permission to discover local host.", Toast.LENGTH_SHORT).show();
            com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.requestGate(
                this, com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.GATE_BLUETOOTH_MESH,
                com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.RC_SINGLE_GATE
            );
            return;
        }
        Toast.makeText(this, "Searching for Local Node: " + inputMatrix + "...", Toast.LENGTH_SHORT).show();
        LocalPairingManager.INSTANCE.startLocalDiscoveryBinding(inputMatrix, this, selectedRole, hostId -> {
            runOnUiThread(() -> {
                Toast.makeText(this, "Local Offline Pairing Completed! ✅", Toast.LENGTH_LONG).show();
                viewModel.refreshLocalRoster();
                initiateCloudSync(forensicAgentId);
                new Handler(Looper.getMainLooper()).postDelayed(this::finish, 1500);
            });
            return kotlin.Unit.INSTANCE;
        });
    }

    private void listenForHandshakeApproval(String activeCode) {
        viewModel.registerHandshakeApprovalListener(activeCode, () -> {
            runOnUiThread(() -> {
                Toast.makeText(NetworkGatewayActivity.this, "Host Approved! ✅", Toast.LENGTH_LONG).show();
                startActivity(new Intent(NetworkGatewayActivity.this, MapActivity.class));
                new Handler(Looper.getMainLooper()).postDelayed(NetworkGatewayActivity.this::finish, 1500);
            });
            return kotlin.Unit.INSTANCE;
        }, () -> {
            runOnUiThread(() -> Toast.makeText(NetworkGatewayActivity.this, "Host rejected the request.", Toast.LENGTH_LONG).show());
            return kotlin.Unit.INSTANCE;
        });
    }

    private void renderHostApprovalDialog(String childId, String childName, String childPrelimRole, String activeCode) {
        Map<String, String> pairingHistory = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(this).getPairingHistoryAndLocation(childId);

        if (pairingHistory != null) {
            AlertDialog dialog = new AlertDialog.Builder(this)
                    .setTitle("🚨 Node Already Paired")
                    .setMessage("Node (" + childName + ") is already in your trust matrix.\n\nDo you want to re-authorize and update role?")
                    .setPositiveButton("RE-AUTHORIZE", (d, w) -> showRoleApprovalOptions(childId, childName, childPrelimRole, activeCode))
                    .setNegativeButton("CANCEL", (d, w) -> FirebasePairingManager.INSTANCE.rejectHandshake(activeCode))
                    .setCancelable(false)
                    .create();
            showSafeDialog(dialog);
        } else {
            showRoleApprovalOptions(childId, childName, childPrelimRole, activeCode);
        }
    }

    private void showRoleApprovalOptions(String childId, String childName, String childPrelimRole, String activeCode) {
        ScrollView sv = new ScrollView(this);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(scale(20), scale(16), scale(20), scale(16));

        TextView t1 = new TextView(this);
        t1.setText("HANDSHAKE REQUEST");
        t1.setTextColor(getTextColor());
        t1.setTypeface(null, Typeface.BOLD);
        UiArchitect.applyText(this, t1, "TEXT_TITLE");
        container.addView(t1);

        TextView t2 = new TextView(this);
        t2.setText("Target (" + childName + ") requested role: " + childPrelimRole);
        t2.setTextColor(getSecondaryTextColor());
        t2.setPadding(0, scale(4), 0, scale(12));
        UiArchitect.applyText(this, t2, "TEXT_SUB");
        container.addView(t2);

        List<String> validHostRoles = new ArrayList<>();
        if (com.jdroidx.jfindme.engine.security.PrivacyEngine.isFriendOrRestrictedRole(childPrelimRole)) validHostRoles.add("Friends");
        else if ("Spouse".equalsIgnoreCase(childPrelimRole) || childPrelimRole.toUpperCase().contains("SPOUSE")) validHostRoles.add("Spouse");
        else if ("Child".equalsIgnoreCase(childPrelimRole) || childPrelimRole.toUpperCase().contains("CHILD")) {
            validHostRoles.add("Father");
            validHostRoles.add("Mother");
            validHostRoles.add("Guardian");
        } else if (Arrays.asList("Father", "Mother", "Guardian").contains(childPrelimRole)) {
            validHostRoles.add("Child");
        } else {
            validHostRoles.addAll(Arrays.asList("Family Member", "Friends", "Guardian"));
        }

        AlertDialog dialog = new AlertDialog.Builder(this).create();
        float density = getResources().getDisplayMetrics().density;

        for (String hostRole : validHostRoles) {
            String hUpper = hostRole.toUpperCase();
            String hIcon = "👥";
            if (hUpper.contains("FATHER") || hUpper.contains("MOTHER") || hUpper.contains("GUARDIAN") || hUpper.contains("ADMIN")) hIcon = "👑";
            else if (hUpper.contains("SPOUSE") || hUpper.contains("WIFE") || hUpper.contains("HUSBAND") || hUpper.contains("PARTNER")) hIcon = "💍";
            else if (hUpper.contains("CHILD") || hUpper.contains("SON") || hUpper.contains("DAUGHTER") || hUpper.contains("KID")) hIcon = "🧸";
            else if (hUpper.contains("FRIEND") || hUpper.contains("PEER") || hUpper.contains("COLLEAGUE")) hIcon = "🤝";

            // [Variables] btnAccept, acceptLp | [Constants] 0xFF10B981, 0xFF047857, 0xFF34D399 | [Dependencies] UiArchitect, Button | [Integration Points] showRoleApprovalOptions, approveHandshake
            Button btnAccept = new Button(this);
            btnAccept.setText(hIcon + "  ACCEPT AS: " + hostRole.toUpperCase());
            LinearLayout.LayoutParams acceptLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            acceptLp.setMargins(0, 0, 0, scale(10));
            btnAccept.setLayoutParams(acceptLp);
            UiArchitect.apply3DRoundedDialogButton(
                    btnAccept,
                    0xFF10B981,
                    0xFF047857,
                    0xFF34D399,
                    Color.WHITE,
                    density
            );

            btnAccept.setOnClickListener(v -> {
                v.setEnabled(false);
                dialog.dismiss();
                String childRoleToSave = childPrelimRole;
                String hostRoleToSave = hostRole;

                if ("Child".equalsIgnoreCase(childPrelimRole)) {
                    childRoleToSave = "Child";
                    hostRoleToSave = hostRole;
                } else if (Arrays.asList("Father", "Mother", "Guardian").contains(childPrelimRole)) {
                    childRoleToSave = childPrelimRole;
                    hostRoleToSave = "Child";
                } else if ("Spouse".equalsIgnoreCase(childPrelimRole)) {
                    childRoleToSave = "Spouse";
                    hostRoleToSave = "Spouse";
                } else if (com.jdroidx.jfindme.engine.security.PrivacyEngine.isFriendOrRestrictedRole(childPrelimRole)) {
                    childRoleToSave = (childPrelimRole != null && !childPrelimRole.trim().isEmpty()) ? childPrelimRole : "Friends";
                    hostRoleToSave = "Friends";
                }

                boolean isFriend = com.jdroidx.jfindme.engine.security.PrivacyEngine.isFriendOrRestrictedRole(hostRole)
                        || com.jdroidx.jfindme.engine.security.PrivacyEngine.isFriendOrRestrictedRole(childRoleToSave);
                final String finalChild = childRoleToSave;
                final boolean finalIsFriend = isFriend;

                FirebasePairingManager.INSTANCE.approveHandshake(this, activeCode, childId, hostRoleToSave, childRoleToSave, success -> {
                    runOnUiThread(() -> {
                        if (success) {
                            String activeGroupId = getResolvedActiveGroup();
                            com.jdroidx.jfindme.engine.sync.RoleSyncController.applyRoleChange(
                                    this,
                                    activeGroupId,
                                    childId,
                                    finalIsFriend ? "None" : finalChild,
                                    finalIsFriend ? finalChild : "None",
                                    finalIsFriend
                            );
                            androidx.localbroadcastmanager.content.LocalBroadcastManager.getInstance(NetworkGatewayActivity.this)
                                    .sendBroadcast(new Intent("ACTION_ROSTER_REFRESH"));
                            Toast.makeText(this, "🛡️ Handshake Approved! Node Added.", Toast.LENGTH_SHORT).show();
                            viewModel.refreshLocalRoster();
                            startActivity(new Intent(this, MapActivity.class));
                            new Handler(Looper.getMainLooper()).postDelayed(this::finish, 1500);
                        } else {
                            Toast.makeText(this, "Handshake failed.", Toast.LENGTH_SHORT).show();
                        }
                    });
                    return kotlin.Unit.INSTANCE;
                });
            });
            container.addView(btnAccept);
        }

        Button btnReject = new Button(this);
        btnReject.setText("🚫 REJECT REQUEST");
        LinearLayout.LayoutParams rejectLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rejectLp.topMargin = scale(6);
        btnReject.setLayoutParams(rejectLp);
        UiArchitect.apply3DRoundedDialogButton(
                btnReject,
                0xFFEF4444,
                0xFFB91C1C,
                0xFFFCA5A5,
                Color.WHITE,
                density
        );
        btnReject.setOnClickListener(v -> {
            v.setEnabled(false);
            dialog.dismiss();
            FirebasePairingManager.INSTANCE.rejectHandshake(activeCode);
        });
        container.addView(btnReject);

        sv.addView(container);
        dialog.setView(sv);
        dialog.setCancelable(false);
        showSafeDialog(dialog);
    }

    private void promptPurgeMemberDialog(String uid, String name) {
        triggerHapticFeedback();
        boolean isParked = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(this).isDevicePendingUnlink(uid);
        String grp = getResolvedActiveGroup();

        if (isParked) {
            AlertDialog dialog = new AlertDialog.Builder(this)
                    .setTitle("⏳ Manage Parked Unlink")
                    .setMessage("Device (" + name + ") is currently PARKED for unlinking in Grey state. What would you like to do?")
                    .setPositiveButton("✅ FINALIZE UNLINK", (d, w) -> {
                        viewModel.deleteMember(uid, grp, null, () -> {
                            if (isFinishing() || isDestroyed()) return;
                            androidx.localbroadcastmanager.content.LocalBroadcastManager.getInstance(NetworkGatewayActivity.this)
                                    .sendBroadcast(new Intent("ACTION_ROSTER_REFRESH"));
                            Toast.makeText(this, "Device unlinked and permanently purged.", Toast.LENGTH_SHORT).show();
                        });
                    })
                    .setNeutralButton("↩️ RESTORE ACTIVE", (d, w) -> {
                        viewModel.cancelParkedDeletion(uid, grp, null, () -> {
                            if (isFinishing() || isDestroyed()) return;
                            androidx.localbroadcastmanager.content.LocalBroadcastManager.getInstance(NetworkGatewayActivity.this)
                                    .sendBroadcast(new Intent("ACTION_ROSTER_REFRESH"));
                            Toast.makeText(this, "Connection restored to Active.", Toast.LENGTH_SHORT).show();
                        });
                    })
                    .setNegativeButton("CLOSE", null)
                    .create();
            showSafeDialog(dialog);
        } else {
            AlertDialog dialog = new AlertDialog.Builder(this)
                    .setTitle("Manage Connection: " + name)
                    .setMessage("Choose unlinking method for (" + name + "):")
                    .setPositiveButton("🔘 PARK & NOTIFY", (d, w) -> {
                        viewModel.parkMemberForDeletion(uid, grp, null, () -> {
                            if (isFinishing() || isDestroyed()) return;
                            androidx.localbroadcastmanager.content.LocalBroadcastManager.getInstance(NetworkGatewayActivity.this)
                                    .sendBroadcast(new Intent("ACTION_ROSTER_REFRESH"));
                            Toast.makeText(this, "Device parked in Grey state & push notification sent.", Toast.LENGTH_LONG).show();
                        });
                    })
                    .setNeutralButton("🗑️ IMMEDIATE PURGE", (d, w) -> {
                        viewModel.deleteMember(uid, grp, null, () -> {
                            if (isFinishing() || isDestroyed()) return;
                            androidx.localbroadcastmanager.content.LocalBroadcastManager.getInstance(NetworkGatewayActivity.this)
                                    .sendBroadcast(new Intent("ACTION_ROSTER_REFRESH"));
                            Toast.makeText(this, "Device purged immediately.", Toast.LENGTH_SHORT).show();
                        });
                    })
                    .setNegativeButton("CANCEL", null)
                    .create();
            showSafeDialog(dialog);
        }
    }

    // =========================================================================
    // VII. RECLAIM LEGACY CLOUD GROUP RECOVERY
    // =========================================================================

    private void showRestoreOldGroupDialog() {
        triggerHapticFeedback();
        final String safeAgentId = forensicAgentId != null && !forensicAgentId.isEmpty() ? forensicAgentId : DeviceIdentityHelper.getOrGenerateAgentId(this);
        Toast.makeText(this, "Scanning cloud history for legacy assets...", Toast.LENGTH_SHORT).show();

        // [Variables] safeAgentId | [Constants] None | [Dependencies] GroupViewModel, LegacyNodeCandidate | [Integration Points] NetworkGatewayActivity passive View delegation
        viewModel.scanForLegacyCircleNodes(safeAgentId, (finalGrp, candidates) -> {
            if (isFinishing() || isDestroyed()) return kotlin.Unit.INSTANCE;
            displayRestoreDialog(safeAgentId, finalGrp, candidates);
            return kotlin.Unit.INSTANCE;
        });
    }

    // [Variables] safeAgentId, finalGrp, candidates, items, checkedItems, selected | [Constants] "NO LEGACY NODES FOUND", "🔄 Reclaim Legacy Circle Nodes", "RESTORE SELECTED", "Circle Restored" | [Dependencies] GroupViewModel, LegacyNodeCandidate, AlertDialog | [Integration Points] NetworkGatewayActivity passive View rendering
    private void displayRestoreDialog(String safeAgentId, String finalGrp, List<LegacyNodeCandidate> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            showValidationDialog("NO LEGACY NODES FOUND", "No other registered device nodes found in Cloud Matrix. Use the QR Scan or PIN Pairing tabs to link new devices.");
            return;
        }

        final String[] items = new String[candidates.size()];
        final boolean[] checkedItems = new boolean[candidates.size()];
        for (int i = 0; i < candidates.size(); i++) {
            LegacyNodeCandidate c = candidates.get(i);
            items[i] = c.getName() + " [" + c.getRole() + "] (" + c.getUid() + ")";
            checkedItems[i] = true;
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("🔄 Reclaim Legacy Circle Nodes")
                .setMultiChoiceItems(items, checkedItems, (d, which, isChecked) -> checkedItems[which] = isChecked)
                .setPositiveButton("RESTORE SELECTED", (d, which) -> {
                    List<LegacyNodeCandidate> selected = new ArrayList<>();
                    for (int i = 0; i < checkedItems.length; i++) {
                        if (checkedItems[i]) {
                            selected.add(candidates.get(i));
                        }
                    }
                    viewModel.restoreLegacyCircleNodes(safeAgentId, finalGrp, selected, count -> {
                        if (isFinishing() || isDestroyed()) return kotlin.Unit.INSTANCE;
                        showSlideNotification("Circle Restored", "Successfully restored " + count + " node(s) with family/friends roles to group " + finalGrp,
                                android.R.drawable.ic_dialog_info, Color.parseColor("#00E676"), null, null);
                        return kotlin.Unit.INSTANCE;
                    });
                })
                .setNegativeButton("CANCEL", null)
                .create();

        showSafeDialog(dialog);
    }

    private void initiateCloudSync(String agentId) {
        Toast.makeText(this, "Synchronizing Roster Matrix...", Toast.LENGTH_SHORT).show();
        String activeGrp = getResolvedActiveGroup();
        viewModel.syncCloudGroupToLocalDb(this, activeGrp);
    }

    // =========================================================================
    // VIII. UTILITY & HELPER METHODS
    // =========================================================================

    private boolean isValidPairingCode(String text) {
        if (text == null) return false;
        String trimmed = text.trim();
        return (trimmed.length() == 6 || trimmed.length() == 8)
                && trimmed.matches("^[A-Za-z0-9]+$")
                && !"EXPIRED".equalsIgnoreCase(trimmed);
    }

    private void copyToClipboard(String text, String label) {
        if (!isValidPairingCode(text)) {
            Toast.makeText(this, "Generate a valid code first!", Toast.LENGTH_SHORT).show();
            return;
        }
        triggerHapticFeedback();
        ClipboardManager cb = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cb != null) {
            cb.setPrimaryClip(ClipData.newPlainText(label, text));
            Toast.makeText(this, label + " Copied: " + text, Toast.LENGTH_SHORT).show();
        }
    }

    private void sharePairingCode(String text) {
        if (!isValidPairingCode(text)) {
            Toast.makeText(this, "Generate a valid code first!", Toast.LENGTH_SHORT).show();
            return;
        }
        triggerHapticFeedback();
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, "jFindMe Pairing Invitation");
        shareIntent.putExtra(Intent.EXTRA_TEXT, "Join my private family network on jFindMe!\nPairing PIN: " + text + "\nDirect link: jfindme://pair?code=" + text);
        startActivity(Intent.createChooser(shareIntent, "Share Pairing Code"));
    }

    private void generateQrCode(String text, ImageView targetView) {
        try {
            MultiFormatWriter writer = new MultiFormatWriter();
            BitMatrix bitMatrix = writer.encode(text, BarcodeFormat.QR_CODE, 512, 512);
            BarcodeEncoder encoder = new BarcodeEncoder();
            Bitmap bitmap = encoder.createBitmap(bitMatrix);
            runOnUiThread(() -> {
                targetView.setImageBitmap(bitmap);
                targetView.setVisibility(View.VISIBLE);
            });
        } catch (Exception e) {
            SystemLogger.INSTANCE.e(TAG, "QR generation failed", e);
        }
    }

    private void triggerHapticFeedback() {
        try {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null) {
                v.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE));
            }
        } catch (Exception ignored) {}
    }

    private void showTacticalHandshakeOverlay(String code) {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(Color.argb(50, 0, 0, 0));
        overlay.setClickable(true);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(scale(24), scale(24), scale(24), scale(24));
        UiArchitect.applyCard(this, card, "CARD_STANDARD");

        TextView tv = new TextView(this);
        tv.setText("QR SCANNED: " + code);
        tv.setTextColor(getTextColor());
        tv.setTypeface(null, Typeface.BOLD);
        UiArchitect.applyText(this, tv, "TEXT_TITLE");
        card.addView(tv);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER;
        overlay.addView(card, lp);

        ViewGroup root = (ViewGroup) getWindow().getDecorView().getRootView();
        root.addView(overlay, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        overlay.animate().alpha(0f).setDuration(300).setStartDelay(1200).withEndAction(() -> {
            if (!isFinishing() && !isDestroyed() && overlay.getParent() == root) {
                root.removeView(overlay);
            }
        });
    }

    @Override
    protected void onSaveCurrentState(Bundle outState) {
        if (outState == null) return;
        outState.putInt("SAVED_TAB", selectedTab);
        outState.putInt("SAVED_ROSTER_SUBTAB", selectedRosterSubTab);
        outState.putString("SAVED_SEARCH_FILTER", rosterSearchFilter);
        if (etCode != null) outState.putString("SAVED_CODE", etCode.getText().toString());
        if (etLocalCode != null) outState.putString("SAVED_LOCAL_CODE", etLocalCode.getText().toString());
    }

    @Override
    protected void onUiRebuilt(Bundle savedState) {
        if (savedState == null) return;
        selectedTab = savedState.getInt("SAVED_TAB", TAB_ACTIVE_ROSTER);
        selectedRosterSubTab = savedState.getInt("SAVED_ROSTER_SUBTAB", ROSTER_SUBTAB_FAMILY);
        rosterSearchFilter = savedState.getString("SAVED_SEARCH_FILTER", "");
        if (etRosterSearch != null && rosterSearchFilter != null && !rosterSearchFilter.isEmpty()) {
            etRosterSearch.setText(rosterSearchFilter);
        }
        applySegmentStyle(subTabFamilyBtn, tvSubTabFamily, selectedRosterSubTab == ROSTER_SUBTAB_FAMILY);
        applySegmentStyle(subTabFriendsBtn, tvSubTabFriends, selectedRosterSubTab == ROSTER_SUBTAB_FRIENDS);
        String c = savedState.getString("SAVED_CODE");
        if (etCode != null && c != null) etCode.setText(c);
        String lc = savedState.getString("SAVED_LOCAL_CODE");
        if (etLocalCode != null && lc != null) etLocalCode.setText(lc);
        updateTabVisibility();
    }

    @Override
    protected void onDestroy() {
        if (pendingSearchRunnable != null) {
            searchDebounceHandler.removeCallbacks(pendingSearchRunnable);
            pendingSearchRunnable = null;
        }
        dismissActiveDialog();
        FirebasePairingManager.INSTANCE.cancelActiveSession();
        clearLiveDeviceListeners();
        if (locationObserver != null) {
            try {
                com.jdroidx.jfindme.data.repository.LocationRepository.Companion.getInstance(this)
                    .getUserLocations().removeObserver(locationObserver);
            } catch (Exception ignored) {}
            locationObserver = null;
        }
        super.onDestroy();
    }
}
