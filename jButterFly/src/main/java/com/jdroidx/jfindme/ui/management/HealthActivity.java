package com.jdroidx.jfindme.ui.management;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.BroadcastReceiver;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.BatteryManager;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.jdroidx.jfindme.ui.base.BaseActivityJava;
import com.jdroidx.jfindme.ui.base.UiArchitect;
import com.jdroidx.jfindme.ui.base.UiScalingMatrixTable;
import com.jdroidx.jfindme.utils.SystemLogger;

import java.io.File;

/**
 * ============================================================================
 * [Variables]          : targetAgentId, targetMemberName, tvBattery, tvGps
 * [Constants]          : TAG = "HealthActivity"
 * [Dependencies]       : BaseActivityJava, NavigationContracts, DeviceIdentityHelper
 * [Integration Points] : MapActivity, FamilyFriendsActivity, DeviceVitalsTable
 * ============================================================================
 * Main -> UI Engine -> ManagementCluster -> HealthActivity (L4)
 * Rules: 100% Java Programmatic, Real-Time Device Health & Status.
 */
public class HealthActivity extends BaseActivityJava {

    private final String TAG = "HealthActivity";
    private TextView tvBattery, tvGps, tvNetwork, tvStorage, tvVitalsBody, tvHwBody;
    private TextView tvCellTower, tvClosedLoopRoute, tvClosedLoopAck;
    private LinearLayout containerActionableFix;
    private TextView tvActionableFixMessage;
    private View btnActionableFix;
    private String targetAgentId;
    private String targetMemberName;
    private boolean isRemoteMember = false;

    @Override
    protected View createLayout() {
        targetAgentId = getIntent().getStringExtra(com.jdroidx.jfindme.ui.navigation.NavigationContracts.EXTRA_AGENT_ID);
        if (targetAgentId == null) targetAgentId = getIntent().getStringExtra(com.jdroidx.jfindme.ui.navigation.NavigationContracts.EXTRA_LEGACY_AGENT_ID);
        targetMemberName = getIntent().getStringExtra(com.jdroidx.jfindme.ui.navigation.NavigationContracts.EXTRA_MEMBER_NAME);
        if (targetMemberName == null) targetMemberName = com.jdroidx.jfindme.ui.navigation.NavigationContracts.extractTargetName(getIntent());

        String myAgentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(this);
        if (targetAgentId != null && !targetAgentId.trim().isEmpty() && !targetAgentId.equals(myAgentId)) {
            isRemoteMember = true;
        } else {
            targetAgentId = myAgentId;
            isRemoteMember = false;
        }

        LinearLayout mainRoot = new LinearLayout(this);
        mainRoot.setOrientation(LinearLayout.VERTICAL);
        mainRoot.setBackgroundColor(getPrimaryColor());

        // 🚀 Premium Linear Gradient Hero Banner
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        applyGlobalHeaderGeometry(header);

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        
        android.widget.ImageView backBtn = new android.widget.ImageView(this);
        backBtn.setImageResource(android.R.drawable.ic_menu_revert);
        backBtn.setColorFilter(getGradientOverlayText());
        int bSize = UiArchitect.getResponsiveIconSize(this, "ICON_TINY");
        int bPad = Math.max(4, bSize / 6);
        backBtn.setPadding(bPad, bPad, bPad, bPad);
        backBtn.setOnClickListener(v -> finish());
        topRow.addView(backBtn, new LinearLayout.LayoutParams(bSize, bSize));

        TextView title = new TextView(this);
        title.setText("DEVICE HEALTH");
        title.setTextColor(getGradientOverlayText());
        title.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_HEADER"));
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        topRow.addView(title);
        header.addView(topRow);

        TextView subtitle = new TextView(this);
        if (isRemoteMember) {
            subtitle.setText((targetMemberName != null ? targetMemberName : "Member") + " • Node [" + targetAgentId + "]");
        } else {
            subtitle.setText("Hardware Diagnostics & Core Operations");
        }
        subtitle.setTextColor(getGradientOverlayText());
        subtitle.setAlpha(0.8f);
        subtitle.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_SUB"));
        subtitle.setPadding(scale(20), 10, 0, 0);
        header.addView(subtitle);

        mainRoot.addView(header);

        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int cp = scale(40);
        content.setPadding(cp, cp, cp, scale(100));

        // --- LAYER 1: SYSTEM HARDWARE METRICS ---
        // --- HUMAN-IN-THE-LOOP ACTIONABLE DIAGNOSTIC BANNER ---
        containerActionableFix = new LinearLayout(this);
        containerActionableFix.setOrientation(LinearLayout.VERTICAL);
        UiArchitect.applyCard(this, containerActionableFix, "CARD_STANDARD");
        containerActionableFix.setPadding(scale(24), scale(20), scale(24), scale(20));
        containerActionableFix.setVisibility(View.GONE);

        tvActionableFixMessage = new TextView(this);
        tvActionableFixMessage.setTextColor(Color.parseColor("#FFCDD2"));
        tvActionableFixMessage.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_SMALL"));
        tvActionableFixMessage.setTypeface(null, android.graphics.Typeface.BOLD);
        containerActionableFix.addView(tvActionableFixMessage);

        btnActionableFix = UiArchitect.createPrimaryButton(this, "RESOLVE BLOCKER IN SETTINGS", android.R.drawable.ic_menu_preferences, null);
        LinearLayout.LayoutParams btnFixLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnFixLp.setMargins(0, scale(12), 0, 0);
        containerActionableFix.addView(btnActionableFix, btnFixLp);

        LinearLayout.LayoutParams fixLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fixLp.setMargins(0, 0, 0, scale(20));
        content.addView(containerActionableFix, fixLp);

        content.addView(createSectionHeader("SYSTEM STATUS"));
        
        LinearLayout sysCard = new LinearLayout(this);
        sysCard.setOrientation(LinearLayout.VERTICAL);
        UiArchitect.applyCard(this, sysCard, "CARD_STANDARD");
        int sp = scale(20);
        int vp = scale(10);
        sysCard.setPadding(sp, vp, sp, vp);
        
        // Dynamic Matrix Mapping for OS Contrast Integrity
        sysCard.addView(createMetricRow("Battery Level", Color.parseColor("#4CAF50"), v -> tvBattery = v)); 
        sysCard.addView(createMetricRow("GPS Engine", getGradientStart(), v -> tvGps = v)); 
        sysCard.addView(createMetricRow("Network Sync", Color.parseColor("#00E5FF"), v -> tvNetwork = v)); 
        sysCard.addView(createMetricRow("Secure Cache", getTextColor(), v -> tvStorage = v)); 
        
        content.addView(sysCard, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // --- LAYER 1.5: CELLULAR BASEBAND & CLOSED-LOOP ROUTING ---
        content.addView(createSectionHeader("CELLULAR TOWER & FAILOVER ROUTING"));
        LinearLayout routeCard = new LinearLayout(this);
        routeCard.setOrientation(LinearLayout.VERTICAL);
        UiArchitect.applyCard(this, routeCard, "CARD_STANDARD");
        routeCard.setPadding(sp, vp, sp, vp);

        routeCard.addView(createMetricRow("Serving Tower", Color.parseColor("#00E5FF"), v -> tvCellTower = v));
        routeCard.addView(createMetricRow("Active Failover Route", Color.parseColor("#4CAF50"), v -> tvClosedLoopRoute = v));
        routeCard.addView(createMetricRow("Closed-Loop Server ACK", Color.parseColor("#FFC107"), v -> tvClosedLoopAck = v));

        content.addView(routeCard, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // --- LAYER 2: OPERATIONAL CHECKS ---
        content.addView(createSectionHeader("OPERATIONAL STATUS"));
        
        LinearLayout opCard = new LinearLayout(this);
        opCard.setOrientation(LinearLayout.VERTICAL);
        UiArchitect.applyCard(this, opCard, "CARD_STANDARD");
        int opPad = scale(20);
        opCard.setPadding(opPad, scale(10), opPad, scale(10));
        
        boolean isTrackingEnabled = prefs.getBoolean("tracking_service_enabled", true);
        opCard.addView(createMetricRow("Tracking Engine", isTrackingEnabled ? Color.parseColor("#4CAF50") : Color.parseColor("#F44336"), v -> v.setText(isTrackingEnabled ? "ENABLED (SENTINEL)" : "DISABLED")));
        
        long totalFixes = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(this).getRecordCount("location_event");
        opCard.addView(createMetricRow("Location Ledger", getGradientStart(), v -> v.setText(totalFixes + " POINTS INDEXED")));
        
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(0, 0, 0, scale(20));
        content.addView(opCard, cardLp);

        // --- LAYER 2.5: PING FREQUENCY SELECTOR ---
        content.addView(createSectionHeader("TRACKING PULSE"));
        LinearLayout freqCard = new LinearLayout(this);
        freqCard.setOrientation(LinearLayout.VERTICAL);
        UiArchitect.applyCard(this, freqCard, "CARD_STANDARD");
        freqCard.setPadding(opPad, scale(10), opPad, scale(10));
        freqCard.setClickable(true);
        freqCard.setFocusable(true);
        
        TextView tvCurrentPulse = new TextView(this);
        long currentInterval = prefs.getLong("location_update_interval_ms", 7000L);
        String currentLabel = (currentInterval / 1000L) + "s Active Ping";
        
        View pingRow = createMetricRow("GPS Tracking Rate", getGradientStart(), v -> {
            v.setText(currentLabel);
        });
        freqCard.addView(pingRow);
        freqCard.setOnClickListener(v -> showPingFrequencyDialog(pingRow));
        content.addView(freqCard, cardLp);

        // --- LAYER 2.6: UNIT SYSTEM TOGGLE ---
        content.addView(createSectionHeader("DISPLAY UNITS"));
        boolean isMetric = prefs.getBoolean("pref_metric_units", true);
        View unitToggle = UiArchitect.createSegmentedToggle(this, "METRIC (KM/H)", "IMPERIAL (MPH)", isMetric, isLeft -> {
            prefs.edit().putBoolean("pref_metric_units", isLeft).apply();
            UiArchitect.showSlideNotificationBanner(
                this,
                "Telemetry Units Mutated",
                isLeft ? "Velocity: km/h | Elevation: meters" : "Velocity: mph | Elevation: feet",
                false,
                2500,
                null,
                null
            );
        });
        content.addView(unitToggle, cardLp);

        // --- LAYER 2.7: DEEP SENSOR TELEMETRY ACCORDION ---
        content.addView(createSectionHeader("DEEP HARDWARE VITALS"));
        String myHwId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getHardwareUid(this);
        java.util.Map<String, Object> vitals = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(this).getDeviceVitals(myHwId);
        int pendingQueueCount = com.jdroidx.jfindme.data.remote.OfflineSyncManager.getInstance(this).getPendingQueueCount();

        StringBuilder vitalsText = new StringBuilder();
        vitalsText.append("• Cellular Signal: ").append(vitals != null ? vitals.get("signal_dbm") + " dBm" : "Optimal RSSI").append("\n");
        vitalsText.append("• Network Interface: ").append(vitals != null ? vitals.get("network_type") : "Cellular/WiFi Bridge").append("\n");
        boolean isMock = vitals != null && (vitals.get("is_mock_gps") instanceof Number ? ((Number) vitals.get("is_mock_gps")).intValue() == 1 : Boolean.TRUE.equals(vitals.get("is_mock_gps")));
        boolean isRoot = vitals != null && (vitals.get("is_rooted") instanceof Number ? ((Number) vitals.get("is_rooted")).intValue() == 1 : Boolean.TRUE.equals(vitals.get("is_rooted")));
        vitalsText.append("• Mock GPS Spoofing: ").append(isMock ? "⚠️ DETECTED" : "✅ CLEAN").append("\n");
        vitalsText.append("• Root Anchor: ").append(isRoot ? "⚠️ TRIPPED" : "✅ SECURE").append("\n");
        vitalsText.append("• Offline Vault Queue: ").append(pendingQueueCount).append(" PENDING BREADCRUMBS");

        tvVitalsBody = new TextView(this);
        tvVitalsBody.setText(vitalsText.toString());
        tvVitalsBody.setTextColor(getSecondaryTextColor());
        tvVitalsBody.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_MINI"));
        tvVitalsBody.setLineSpacing(scale(4), 1.0f);

        View vitalsAccordion = UiArchitect.createExpandableListBox(
            this,
            "Hardware Sensor Dossier",
            "Tap to inspect real-time sensor vitals",
            android.R.drawable.ic_menu_info_details,
            tvVitalsBody
        );
        content.addView(vitalsAccordion, cardLp);

        // --- LAYER 2.8: SILICON & TELEPHONY DOSSIER ---
        tvHwBody = new TextView(this);
        tvHwBody.setTextColor(getSecondaryTextColor());
        tvHwBody.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_MINI"));
        tvHwBody.setLineSpacing(scale(4), 1.0f);

        loadHardwareDossier();

        View hwAccordion = UiArchitect.createExpandableListBox(
            this,
            "Physical Silicon & Telephony Dossier",
            "Brand, Board, Model, Chipset & IMEI Telemetry",
            android.R.drawable.ic_menu_agenda,
            tvHwBody
        );
        content.addView(hwAccordion, cardLp);

        // --- LAYER 3: ACTION CONTROLLER ---
        View btnRefresh = UiArchitect.createPrimaryButton(this, "RERUN SYSTEM DIAGNOSTICS", android.R.drawable.ic_popup_sync, v -> {
            updateMetrics();
            UiArchitect.showSlideNotificationBanner(this, com.jdroidx.jfindme.R.string.title_banner_diagnostics_refreshed, com.jdroidx.jfindme.R.string.notif_banner_diagnostics_updated_successfully, false, 3000, null, null);
        });

        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bLp.setMargins(0, scale(10), 0, scale(40));
        content.addView(btnRefresh, bLp);

        updateMetrics(); // Fire Native Hardware Check

        scroll.addView(content);
        mainRoot.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));

        return mainRoot;
    }

    private interface ValueTextViewConsumer {
        void onTextViewCreated(TextView tv);
    }

    private View createMetricRow(String label, int valueColor, ValueTextViewConsumer consumer) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int rowPad = scale(25);
        row.setPadding(scale(20), rowPad, scale(20), rowPad);
        
        TextView tvLabel = new TextView(this);
        tvLabel.setText(label);
        tvLabel.setTextColor(getTextColor());
        tvLabel.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
        row.addView(tvLabel);

        TextView tvValue = new TextView(this);
        tvValue.setText("FETCHING...");
        tvValue.setTextColor(valueColor);
        tvValue.setTypeface(null, android.graphics.Typeface.BOLD);
        row.addView(tvValue);

        if (consumer != null) {
            consumer.onTextViewCreated(tvValue);
        }

        return row;
    }

    private void loadHardwareDossier() {
        if (tvHwBody == null) return;
        if (isRemoteMember) {
            final String safeTarget = (targetAgentId != null && !targetAgentId.isEmpty()) ? targetAgentId : com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(this);
            // 1. Load from local SQLite cache asynchronously
            new Thread(() -> {
                try {
                    java.util.Map<String, Object> localDossier = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(HealthActivity.this).getForensicDossierComplete(safeTarget);
                    runOnUiThread(() -> {
                        if (!isFinishing() && !isDestroyed()) {
                            renderHardwareMap(localDossier);
                        }
                    });
                } catch (Exception ignored) {}
            }).start();

            // 2. Query cloud device node
            com.jdroidx.jfindme.data.remote.FirebaseComm.getDevicesRef()
                .child(safeTarget)
                .child("device")
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.exists()) {
                        java.util.Map<String, Object> cloudDossier = new java.util.HashMap<>();
                        for (com.google.firebase.database.DataSnapshot child : snapshot.getChildren()) {
                            cloudDossier.put(child.getKey(), child.getValue());
                        }
                        renderHardwareMap(cloudDossier);
                    }
                });
        } else {
            com.jdroidx.jfindme.utils.DeviceIdentityHelper.DeviceHardwareInfo hw = 
                com.jdroidx.jfindme.utils.DeviceIdentityHelper.getHardwareSpecs(this);
            StringBuilder hwText = new StringBuilder();
            hwText.append("• Device Name: ").append(hw.getDeviceName()).append("\n");
            hwText.append("• Brand / OEM: ").append(hw.getBrand()).append("\n");
            hwText.append("• Model: ").append(hw.getModel()).append("\n");
            hwText.append("• Motherboard: ").append(hw.getBoard()).append("\n");
            hwText.append("• Hardware Chipset: ").append(hw.getHardware()).append("\n");
            hwText.append("• SIM Configuration: ").append(hw.isDualSim() ? "Dual SIM Architecture (2 Modems)" : "Single SIM Node").append("\n");
            hwText.append("• Primary IMEI: ").append(hw.getImei1().isEmpty() ? "UNAVAILABLE" : hw.getImei1());
            if (hw.isDualSim()) {
                hwText.append("\n• Secondary IMEI: ").append(hw.getImei2().isEmpty() ? "UNAVAILABLE" : hw.getImei2());
            }
            tvHwBody.setText(hwText.toString());
        }
    }

    private void renderHardwareMap(java.util.Map<String, Object> map) {
        if (tvHwBody == null || map == null || map.isEmpty()) return;
        String devName = map.containsKey("device_name") && map.get("device_name") != null ? map.get("device_name").toString() : (targetMemberName != null ? targetMemberName : "Remote Device");
        String brand = map.containsKey("brand") && map.get("brand") != null ? map.get("brand").toString() : "UNKNOWN";
        String model = map.containsKey("model") && map.get("model") != null ? map.get("model").toString() : (map.containsKey("device_model") && map.get("device_model") != null ? map.get("device_model").toString() : "UNKNOWN");
        String board = map.containsKey("board") && map.get("board") != null ? map.get("board").toString() : "UNKNOWN";
        String hardware = map.containsKey("hardware") && map.get("hardware") != null ? map.get("hardware").toString() : "UNKNOWN";
        boolean isDual = Boolean.TRUE.equals(map.get("is_dual_sim")) || "true".equalsIgnoreCase(String.valueOf(map.get("is_dual_sim"))) || (map.get("is_dual_sim") instanceof Number && ((Number) map.get("is_dual_sim")).intValue() == 1);
        String imei1 = map.containsKey("imei_1") && map.get("imei_1") != null ? map.get("imei_1").toString() : (map.containsKey("imei") && map.get("imei") != null ? map.get("imei").toString() : "UNAVAILABLE");
        String imei2 = map.containsKey("imei_2") && map.get("imei_2") != null ? map.get("imei_2").toString() : "UNAVAILABLE";

        StringBuilder hwText = new StringBuilder();
        hwText.append("• Device Name: ").append(devName).append("\n");
        hwText.append("• Brand / OEM: ").append(brand).append("\n");
        hwText.append("• Model: ").append(model).append("\n");
        hwText.append("• Motherboard: ").append(board).append("\n");
        hwText.append("• Hardware Chipset: ").append(hardware).append("\n");
        hwText.append("• SIM Configuration: ").append(isDual ? "Dual SIM Architecture (2 Modems)" : "Single SIM Node").append("\n");
        hwText.append("• Primary IMEI: ").append(imei1.isEmpty() ? "UNAVAILABLE" : imei1);
        if (isDual) {
            hwText.append("\n• Secondary IMEI: ").append(imei2.isEmpty() ? "UNAVAILABLE" : imei2);
        }
        tvHwBody.setText(hwText.toString());
    }

    private void updateRemoteMetrics() {
        if (targetAgentId == null) return;
        // [Variables] rootSnap, telemSnap, snapshot, bat, charging, net, mock, root, signal | [Constants] "telemetry", "device", "live" | [Dependencies] FirebaseComm | [Integration Points] HealthActivity Zero-Duplicity telemetry+live join
        com.jdroidx.jfindme.data.remote.FirebaseComm.getDevicesRef()
            .child(targetAgentId)
            .get()
            .addOnSuccessListener(rootSnap -> {
                com.google.firebase.database.DataSnapshot telemSnap = rootSnap.child("telemetry");
                com.google.firebase.database.DataSnapshot snapshot = rootSnap.child("device").child("live");
                if (telemSnap.exists() || snapshot.exists()) {
                    Long bat = com.jdroidx.jfindme.data.remote.FirebaseComm.safeLong(telemSnap.child("battery_pct"));
                    if (bat == null) bat = com.jdroidx.jfindme.data.remote.FirebaseComm.safeLong(telemSnap.child("battery_level"));
                    if (bat == null) bat = com.jdroidx.jfindme.data.remote.FirebaseComm.safeLong(snapshot.child("battery_level"));
                    Boolean charging = telemSnap.child("is_charging").getValue(Boolean.class);
                    if (charging == null) charging = snapshot.child("is_charging").getValue(Boolean.class);
                    String net = telemSnap.child("network_type").getValue(String.class);
                    if (net == null) net = snapshot.child("network_type").getValue(String.class);
                    Boolean mock = snapshot.child("is_mock_gps").getValue(Boolean.class);
                    Boolean root = snapshot.child("is_rooted").getValue(Boolean.class);
                    Long signal = com.jdroidx.jfindme.data.remote.FirebaseComm.safeLong(telemSnap.child("signal_dbm"));
                    if (signal == null) signal = com.jdroidx.jfindme.data.remote.FirebaseComm.safeLong(snapshot.child("signal_dbm"));

                    if (tvBattery != null && bat != null) {
                        tvBattery.setText(bat + "% " + (Boolean.TRUE.equals(charging) ? "(⚡ CHARGING)" : "(DISCHARGING)"));
                        tvBattery.setTextColor(bat > 20 ? Color.parseColor("#4CAF50") : Color.parseColor("#F44336"));
                    }
                    if (tvNetwork != null && net != null) {
                        tvNetwork.setText(net + " (SYNCED)");
                    }
                    if (tvGps != null) {
                        tvGps.setText("LIVE TRACKING ACTIVE");
                        tvGps.setTextColor(Color.parseColor("#4CAF50"));
                    }
                    if (tvStorage != null) {
                        tvStorage.setText("REMOTE STORAGE MANAGED");
                    }
                    if (tvVitalsBody != null) {
                        StringBuilder sb = new StringBuilder();
                        sb.append("• Cellular Signal: ").append(signal != null ? signal + " dBm" : "Optimal RSSI").append("\n");
                        sb.append("• Network Interface: ").append(net != null ? net : "Cellular/WiFi Bridge").append("\n");
                        sb.append("• Mock GPS Spoofing: ").append(Boolean.TRUE.equals(mock) ? "⚠️ DETECTED" : "✅ CLEAN").append("\n");
                        sb.append("• Root Anchor: ").append(Boolean.TRUE.equals(root) ? "⚠️ TRIPPED" : "✅ SECURE").append("\n");
                        sb.append("• Cloud Telemetry: ACTIVE STREAM");
                        tvVitalsBody.setText(sb.toString());
                    }
                    String route = snapshot.child("active_route").getValue(String.class);
                    String cellMccMnc = snapshot.child("cellular_mcc_mnc").getValue(String.class);
                    String cellLacCid = snapshot.child("cellular_lac_cid").getValue(String.class);
                    if (tvClosedLoopRoute != null) {
                        tvClosedLoopRoute.setText(route != null ? route : "N1_FAST_PRIMARY");
                    }
                    if (tvCellTower != null) {
                        tvCellTower.setText((cellMccMnc != null ? "MCC-MNC: " + cellMccMnc : "Tower Sync") + (cellLacCid != null ? " | " + cellLacCid : ""));
                    }
                    if (tvClosedLoopAck != null) {
                        tvClosedLoopAck.setText("LIVE CLOUD STREAM");
                        tvClosedLoopAck.setTextColor(Color.parseColor("#4CAF50"));
                    }
                }
            });
    }

    private void updateMetrics() {
        if (isRemoteMember) {
            updateRemoteMetrics();
            loadHardwareDossier();
            return;
        }

        // 1. Battery Metric & Charging State — use sticky broadcast (no receiver leak)
        IntentFilter ifilter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        Intent batteryStatus = getApplicationContext().registerReceiver(null, ifilter);
        int level = batteryStatus != null ? batteryStatus.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) : -1;
        int status = batteryStatus != null ? batteryStatus.getIntExtra(BatteryManager.EXTRA_STATUS, -1) : -1;
        boolean isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL;
        int tempRaw = batteryStatus != null ? batteryStatus.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) : 0;
        float tempC = tempRaw / 10.0f;

        if (tvBattery != null) {
            String bText = level + "% " + (isCharging ? "(⚡ CHARGING)" : "(DISCHARGING)") + (tempC > 0 ? String.format(java.util.Locale.US, " | %.1f°C", tempC) : "");
            tvBattery.setText(bText);
            float thermalCeiling = isCharging ? 45.0f : 40.0f;
            if (tempC > thermalCeiling) {
                tvBattery.setTextColor(Color.parseColor("#FF5722")); // Thermal Alert Orange
            } else {
                tvBattery.setTextColor(level > 20 ? Color.parseColor("#4CAF50") : Color.parseColor("#F44336"));
            }
        }

        // 2. Network Metric
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkCapabilities nc = (cm != null && cm.getActiveNetwork() != null) ? cm.getNetworkCapabilities(cm.getActiveNetwork()) : null;
        boolean isWifi = nc != null && nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
        boolean isCellular = nc != null && nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR);
        if (tvNetwork != null) {
            if (isWifi) tvNetwork.setText("WIFI (ONLINE)");
            else if (isCellular) tvNetwork.setText("CELLULAR (SYNCED)");
            else tvNetwork.setText("OFFLINE / AIRPLANE");
        }

        // 3. Storage Metric (Internal Storage)
        File internalDir = getFilesDir();
        long freeSpaceMb = internalDir.getFreeSpace() / (1024 * 1024);
        if (tvStorage != null) {
            tvStorage.setText(freeSpaceMb > 1024 ? String.format(java.util.Locale.getDefault(), "%.1f GB FREE", freeSpaceMb / 1024.0) : freeSpaceMb + " MB FREE");
        }
        
        // 4. GPS Hardware State
        if (tvGps != null) {
            android.location.LocationManager lm = (android.location.LocationManager) getSystemService(Context.LOCATION_SERVICE);
            boolean gpsOn = lm != null && lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER);
            tvGps.setText(gpsOn ? "ACTIVE (GNSS LOCK)" : "DISABLED (GPS OFF)");
            tvGps.setTextColor(gpsOn ? Color.parseColor("#4CAF50") : Color.parseColor("#F44336"));
        }

        // 5. Deep Hardware Vitals Refresh
        if (tvVitalsBody != null) {
            String myHwId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getHardwareUid(this);
            java.util.Map<String, Object> vitals = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(this).getDeviceVitals(myHwId);
            int pendingQueueCount = com.jdroidx.jfindme.data.remote.OfflineSyncManager.getInstance(this).getPendingQueueCount();

            StringBuilder vitalsText = new StringBuilder();
            vitalsText.append("• Cellular Signal: ").append(vitals != null && vitals.containsKey("signal_dbm") ? vitals.get("signal_dbm") + " dBm" : "Optimal RSSI").append("\n");
            vitalsText.append("• Network Interface: ").append(vitals != null && vitals.containsKey("network_type") ? vitals.get("network_type") : "Cellular/WiFi Bridge").append("\n");
            boolean isMock = vitals != null && (vitals.get("is_mock_gps") instanceof Number ? ((Number) vitals.get("is_mock_gps")).intValue() == 1 : Boolean.TRUE.equals(vitals.get("is_mock_gps")));
            boolean isRoot = vitals != null && (vitals.get("is_rooted") instanceof Number ? ((Number) vitals.get("is_rooted")).intValue() == 1 : Boolean.TRUE.equals(vitals.get("is_rooted")));
            vitalsText.append("• Mock GPS Spoofing: ").append(isMock ? "⚠️ DETECTED" : "✅ CLEAN").append("\n");
            vitalsText.append("• Root Anchor: ").append(isRoot ? "⚠️ TRIPPED" : "✅ SECURE").append("\n");
            vitalsText.append("• Offline Vault Queue: ").append(pendingQueueCount).append(" PENDING BREADCRUMBS");

            tvVitalsBody.setText(vitalsText.toString());
        }

        // 6. Cellular Tower & Closed-Loop Telemetry
        try {
            com.jdroidx.jfindme.engine.location.CellTowerSentinel.ServingCellData cell = 
                com.jdroidx.jfindme.engine.location.CellTowerSentinel.extractServingCellInfo(this);
            if (tvCellTower != null) {
                String op = (cell.getOperator() != null && !cell.getOperator().isEmpty()) ? cell.getOperator() : "Serving Cell";
                tvCellTower.setText(op + " (" + cell.getMcc() + "-" + cell.getMnc() + " | CID " + cell.getCid() + ")");
                int sig = cell.getSignalDbm();
                tvCellTower.setTextColor(sig >= -85 ? Color.parseColor("#4CAF50") : (sig >= -105 ? Color.parseColor("#FFA000") : Color.parseColor("#F44336")));
            }
        } catch (Exception e) {
            if (tvCellTower != null) tvCellTower.setText("Unavailable");
        }

        final String lookupHwId = (isRemoteMember && targetAgentId != null && !targetAgentId.isEmpty())
                ? targetAgentId 
                : com.jdroidx.jfindme.utils.DeviceIdentityHelper.getHardwareUid(this);
        new Thread(() -> {
            try {
                java.util.Map<String, Object> myVitals = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(HealthActivity.this).getDeviceVitals(lookupHwId);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (tvClosedLoopRoute != null) {
                        String route = (myVitals != null && myVitals.get("active_route") != null) ? myVitals.get("active_route").toString() : "N1_CELLULAR_FAST";
                        tvClosedLoopRoute.setText(route);
                        tvClosedLoopRoute.setTextColor(Color.parseColor("#00E5FF"));
                    }
                    if (tvClosedLoopAck != null) {
                        long ackTs = (myVitals != null && myVitals.get("ack_timestamp") instanceof Number) ? ((Number) myVitals.get("ack_timestamp")).longValue() : 0L;
                        long rtt = (myVitals != null && myVitals.get("ack_latency_ms") instanceof Number) ? ((Number) myVitals.get("ack_latency_ms")).longValue() : 0L;
                        if (ackTs > 0) {
                            tvClosedLoopAck.setText("CONFIRMED (RTT: " + rtt + " ms)");
                            tvClosedLoopAck.setTextColor(Color.parseColor("#4CAF50"));
                        } else {
                            tvClosedLoopAck.setText("STANDBY / INITIALIZING");
                            tvClosedLoopAck.setTextColor(Color.parseColor("#FFA000"));
                        }
                    }
                });
            } catch (Exception ignored) {}
        }).start();

        // 7. Human-in-The-Loop Transport Health Verification & Actionable Fix Banner
        if (containerActionableFix != null) {
            try {
                com.jdroidx.jfindme.engine.security.SimTransportValidator.TransportAuditReport audit = 
                    com.jdroidx.jfindme.engine.security.SimTransportValidator.auditTransportHealth(this);
                if (!audit.getCanShareViaSim()) {
                    containerActionableFix.setVisibility(View.VISIBLE);
                    com.jdroidx.jfindme.engine.security.SimTransportValidator.BlockingCondition firstBlocked = null;
                    for (com.jdroidx.jfindme.engine.security.SimTransportValidator.BlockingCondition cond : audit.getEvaluatedConditions()) {
                        if (cond.isBlocked()) {
                            firstBlocked = cond;
                            break;
                        }
                    }
                    if (firstBlocked != null) {
                        tvActionableFixMessage.setText("⚠️ Transport Alert [" + firstBlocked.getCode() + "]: " + firstBlocked.getTitle() + "\n" + firstBlocked.getRemediation());
                        final String code = firstBlocked.getCode();
                        btnActionableFix.setOnClickListener(v -> {
                            try {
                                if (com.jdroidx.jfindme.engine.security.SimTransportValidator.CODE_DATA_SAVER_RESTRICTED.equals(code)) {
                                    Intent intent = new Intent(android.provider.Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS);
                                    intent.setData(android.net.Uri.parse("package:" + getPackageName()));
                                    startActivity(intent);
                                } else if (com.jdroidx.jfindme.engine.security.SimTransportValidator.CODE_DOZE_BATTERY_RESTRICTED.equals(code)) {
                                    Intent intent = new Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                                    intent.setData(android.net.Uri.parse("package:" + getPackageName()));
                                    startActivity(intent);
                                } else {
                                    Intent intent = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                                    intent.setData(android.net.Uri.parse("package:" + getPackageName()));
                                    startActivity(intent);
                                }
                            } catch (Exception ex) {
                                startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));
                            }
                        });
                    }
                } else {
                    containerActionableFix.setVisibility(View.GONE);
                }
            } catch (Exception e) {
                containerActionableFix.setVisibility(View.GONE);
            }
        }
    }

    @Override
    protected View createSectionHeader(String text) {
        TextView header = new TextView(this);
        header.setText(text);
        header.setTextColor(getGradientStart()); // Native OS Match Protocol
        header.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_LABEL"));
        header.setTypeface(null, android.graphics.Typeface.BOLD);
        header.setPadding(scale(10), scale(40), 0, scale(20));
        return header;
    }

    @Override
    protected void setupLogic() {
        SystemLogger.i(TAG, "Health Metrics Engine active.");
        updateMetrics();
    }

    private android.content.BroadcastReceiver closedLoopAckReceiver = null;

    @Override
    protected void onResume() {
        super.onResume();
        updateMetrics();
        registerClosedLoopAckReceiver();
    }

    @Override
    protected void onPause() {
        super.onPause();
        unregisterClosedLoopAckReceiver();
    }

    private void registerClosedLoopAckReceiver() {
        if (closedLoopAckReceiver != null) return;
        closedLoopAckReceiver = new android.content.BroadcastReceiver() {
            @Override
            public void onReceive(android.content.Context context, android.content.Intent intent) {
                if (intent == null) return;
                String incomingAgentId = intent.getStringExtra("agent_id");
                if (isRemoteMember && targetAgentId != null && !targetAgentId.isEmpty()) {
                    if (incomingAgentId != null && !incomingAgentId.isEmpty()) {
                        String cleanTarget = targetAgentId.replace("HW_", "");
                        String cleanIncoming = incomingAgentId.replace("HW_", "");
                        if (!cleanTarget.equalsIgnoreCase(cleanIncoming)) {
                            return; // Filter out packets meant for other agents/nodes
                        }
                    }
                }
                String status = intent.getStringExtra("status");
                long rtt = intent.getLongExtra("rtt_ms", 0L);
                long ackTs = intent.getLongExtra("ack_timestamp", 0L);
                String route = intent.getStringExtra("route");

                runOnUiThread(() -> {
                    if (tvClosedLoopRoute != null && route != null && !route.isEmpty()) {
                        tvClosedLoopRoute.setText(route);
                        tvClosedLoopRoute.setTextColor(Color.parseColor("#00E5FF"));
                    }
                    if (tvClosedLoopAck != null) {
                        if ("ACK_CONFIRMED".equals(status) || ackTs > 0) {
                            tvClosedLoopAck.setText("CONFIRMED (RTT: " + rtt + " ms)");
                            tvClosedLoopAck.setTextColor(Color.parseColor("#4CAF50"));
                        } else if ("ACK_FAILED".equals(status)) {
                            tvClosedLoopAck.setText("CIRCUIT BREAKER (FAILOVER ACTIVE)");
                            tvClosedLoopAck.setTextColor(Color.parseColor("#F44336"));
                        }
                    }
                });
            }
        };
        android.content.IntentFilter filter = new android.content.IntentFilter(com.jdroidx.jfindme.engine.sync.TelemetryClosedLoopSentinel.ACTION_CLOSED_LOOP_ACK);
        com.jdroidx.jfindme.platform.PlatformCompatibilityGateway.registerReceiverCompat(
                this, closedLoopAckReceiver, filter, false);
    }

    private void unregisterClosedLoopAckReceiver() {
        if (closedLoopAckReceiver != null) {
            try { unregisterReceiver(closedLoopAckReceiver); } catch (Exception ignored) {}
            closedLoopAckReceiver = null;
        }
    }

    private void showPingFrequencyDialog(View pingRow) {
        String[] options = {
            "⚡ 1s Pulse (Max Tracking • High Battery)",
            "🚀 7s Pulse (Recommended • Standard Balance)",
            "🛰️ 15s Pulse (Smooth Tracking • Battery Saver)",
            "🔋 30s Pulse (Eco Mode • Low Drain)",
            "🌱 60s Pulse (Ultra Eco • Maximum Longevity)"
        };
        long[] intervals = {1000L, 7000L, 15000L, 30000L, 60000L};
        long current = prefs.getLong("location_update_interval_ms", 7000L);
        int selectedIdx = 1;
        for (int i = 0; i < intervals.length; i++) {
            if (intervals[i] == current) { selectedIdx = i; break; }
        }

        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(this)
            .setTitle("Select Tracking Pulse")
            .setSingleChoiceItems(options, selectedIdx, (d, which) -> {
                long chosen = intervals[which];
                prefs.edit().putLong("location_update_interval_ms", chosen).apply();
                android.widget.Toast.makeText(this, "Tracking rate updated to " + (chosen / 1000L) + "s", android.widget.Toast.LENGTH_SHORT).show();
                if (pingRow instanceof ViewGroup) {
                    View lastChild = ((ViewGroup) pingRow).getChildAt(((ViewGroup) pingRow).getChildCount() - 1);
                    if (lastChild instanceof TextView) {
                        ((TextView) lastChild).setText((chosen / 1000L) + "s Active Ping");
                    }
                }
                d.dismiss();
            })
            .setNegativeButton("Cancel", null)
            .create();
        
        showSafeDialog(dialog);
    }
}
