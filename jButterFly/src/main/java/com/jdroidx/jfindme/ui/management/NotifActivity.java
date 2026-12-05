package com.jdroidx.jfindme.ui.management;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.ImageView;
import android.widget.Toast;
import androidx.lifecycle.ViewModelProvider;
import com.jdroidx.jfindme.ui.base.BaseActivityJava;
import com.jdroidx.jfindme.ui.base.UiArchitect;
import com.jdroidx.jfindme.utils.SystemLogger;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Main -> UI Engine -> ManagementCluster -> NotifActivity (L4)
 * Rules: 100% Java Programmatic, Alert Status Stream.
 * ENTERPRISE EDITION: Unified Forensic Alert Log & Configuration Hub.
 */
public class NotifActivity extends BaseActivityJava {

    private final String TAG = "NotifActivity";
    private NotifViewModel viewModel;
    private LinearLayout alertLogContainer;
    private LinearLayout syncContainer;
    private TextView tvPolicySummary;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(NotifViewModel.class);
        super.onCreate(onCreateSavedInstanceState(savedInstanceState));
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshPolicySummary();
    }

    private void refreshPolicySummary() {
        if (tvPolicySummary != null) {
            tvPolicySummary.setText(
                com.jdroidx.jfindme.engine.alert.NotificationPolicyController.getInstance(this).getDynamicSummary()
            );
        }
    }

    private void openNotificationSettingsTree() {
        android.content.Intent intent = new android.content.Intent(this, com.jdroidx.jfindme.ui.settings.SettingsActivity.class);
        intent.putExtra("CATEGORY_ID", com.jdroidx.jfindme.ui.settings.SettingsHierarchyRegistry.CATEGORY_NOTIFICATIONS);
        startActivity(intent);
    }

    private Bundle onCreateSavedInstanceState(Bundle b) { return b; }

    @Override
    protected View createLayout() {
        LinearLayout mainRoot = new LinearLayout(this);
        mainRoot.setOrientation(LinearLayout.VERTICAL);
        mainRoot.setBackgroundColor(getPrimaryColor());

        // 🚀 Premium Linear Gradient Hero Banner
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        applyGlobalHeaderGeometry(header);

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        
        // [Variables] backBtn, bPad | [Constants] None | [Dependencies] ImageView, UiArchitect | [Integration Points] Notif Header Navigation SSOT
        ImageView backBtn = new ImageView(this);
        backBtn.setImageResource(android.R.drawable.ic_menu_revert);
        backBtn.setColorFilter(getGradientOverlayText());
        int bPad = scale(10);
        backBtn.setPadding(0, bPad, bPad * 2, bPad);
        backBtn.setContentDescription("Back");
        backBtn.setClickable(true);
        backBtn.setFocusable(true);
        backBtn.setOnClickListener(v -> finish());
        topRow.addView(backBtn);

        TextView title = new TextView(this);
        title.setText("SYSTEM ALERTS");
        title.setTextColor(getGradientOverlayText());
        title.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_HEADER"));
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
        topRow.addView(title);

        // ⚙️ NOTIFICATION POLICIES DEEP-LINK GEAR
        ImageView settingsGearBtn = new ImageView(this);
        settingsGearBtn.setImageResource(com.jdroidx.jfindme.R.drawable.ic_settings_gears);
        settingsGearBtn.setColorFilter(getGradientOverlayText());
        int gSize = UiArchitect.getResponsiveIconSize(this, "ICON_TINY");
        int gPad = Math.max(4, gSize / 6);
        settingsGearBtn.setPadding(gPad, gPad, gPad, gPad);
        settingsGearBtn.setContentDescription("Notification Policies");
        settingsGearBtn.setOnClickListener(v -> openNotificationSettingsTree());
        LinearLayout.LayoutParams gearLp = new LinearLayout.LayoutParams(gSize, gSize);
        gearLp.setMargins(0, 0, scale(10), 0);
        topRow.addView(settingsGearBtn, gearLp);

        // 🚀 HELP HUB (?) Restored
        TextView helpBtn = new TextView(this);
        helpBtn.setText("?");
        helpBtn.setTextColor(getGradientOverlayText());
        helpBtn.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_TITLE"));
        helpBtn.setGravity(Gravity.CENTER);
        helpBtn.setTypeface(null, Typeface.BOLD);
        android.graphics.drawable.GradientDrawable qBg = new android.graphics.drawable.GradientDrawable();
        qBg.setColor(getGradientStart());
        qBg.setCornerRadius(scale(10));
        helpBtn.setBackground(qBg);
        int hP = scale(15);
        helpBtn.setPadding(hP, hP/2, hP, hP/2);
        helpBtn.setClickable(true);
        helpBtn.setFocusable(true);
        helpBtn.setOnClickListener(v -> triggerHelpDialog());
        topRow.addView(helpBtn);

        header.addView(topRow);

        TextView subtitle = new TextView(this);
        subtitle.setText("Alert Configuration & Hardware Triggers");
        subtitle.setTextColor(getGradientOverlayText());
        subtitle.setAlpha(0.9f);
        subtitle.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_SUB"));
        subtitle.setPadding(0, scale(5), 0, 0);
        header.addView(subtitle);

        mainRoot.addView(header);
        mainRoot.setClipChildren(false); 
        mainRoot.setClipToPadding(false);
        
        ScrollView scroll = new ScrollView(this);
        scroll.setClipChildren(false);
        scroll.setClipToPadding(false);

        LinearLayout contentWrapper = new LinearLayout(this);
        contentWrapper.setOrientation(LinearLayout.VERTICAL);
        contentWrapper.setPadding(0, 0, 0, scale(100)); // Buffer for Nav

        // --- 1. SYNC REQUESTS ZONE (Dynamic) ---
        syncContainer = new LinearLayout(this);
        syncContainer.setOrientation(LinearLayout.VERTICAL);
        contentWrapper.addView(syncContainer);

        // --- 2. NOTIFICATION POLICIES ROUTING CARD (Unified Under Settings Hub) ---
        contentWrapper.addView(createPolicyRoutingCard());

        scroll.addView(contentWrapper);
        mainRoot.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));

        // 🚀 QA Fix: Global Navigation Integrity
        String[] keys = {"NAV_NOTICE", "NAV_DEVICE", "NAV_ME"};
        mainRoot.addView(UiArchitect.createBottomNav(this, keys, "NAV_NOTICE")); 

        return mainRoot;
    }

    private View createPolicyRoutingCard() {
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        int lPad = getResponsivePaddingQuota();
        wrapper.setPadding(lPad * 2, lPad, lPad * 2, lPad * 2);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        UiArchitect.applyCard(this, card, "CARD_STANDARD");
        int pad = scale(25);
        card.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("🔔 NOTIFICATION CHANNELS & ALERT POLICIES");
        title.setTextColor(getGradientStart());
        title.setTypeface(null, Typeface.BOLD);
        title.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_LABEL"));
        card.addView(title);

        tvPolicySummary = new TextView(this);
        tvPolicySummary.setText(
            com.jdroidx.jfindme.engine.alert.NotificationPolicyController.getInstance(this).getDynamicSummary()
        );
        tvPolicySummary.setTextColor(getSecondaryTextColor());
        tvPolicySummary.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_MINI"));
        tvPolicySummary.setPadding(0, scale(8), 0, scale(18));
        card.addView(tvPolicySummary);

        TextView desc = new TextView(this);
        desc.setText("All 18 notification channels, SOS DND override, 10-second persistent geofence haptic alert, and forensic/diagnostic alert toggles are now unified under Settings > System Notifications.");
        desc.setTextColor(getTextColor());
        desc.setAlpha(0.85f);
        desc.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_MINI"));
        desc.setPadding(0, 0, 0, scale(20));
        card.addView(desc);

        View openBtn = UiArchitect.createPrimaryButton(
            this,
            "OPEN NOTIFICATION SETTINGS",
            com.jdroidx.jfindme.R.drawable.ic_settings_gears,
            v -> openNotificationSettingsTree()
        );
        card.addView(openBtn);

        wrapper.addView(card);
        return wrapper;
    }


    private View createSyncApprovalCard(Map<String, String> req) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        UiArchitect.applyCardWithOverride(this, card, "CARD_DASHBOARD", 1.25f);
        int p = getResponsivePaddingQuota();
        card.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.setMargins(p * 2, p, p * 2, p); card.setLayoutParams(lp);

        String zoneName = req.get("zone_name") != null ? req.get("zone_name") : "Safe Zone";
        String zoneId = req.get("zone_id") != null ? req.get("zone_id") : zoneName;

        TextView t = new TextView(this); t.setText("SAFEZONE SYNC REQUEST"); UiArchitect.applyText(this, t, "TEXT_LABEL"); card.addView(t);
        TextView b = new TextView(this); b.setText("Admin requests sync of '" + zoneName + "'.");
        b.setTextColor(getTextColor()); b.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_BODY")); b.setPadding(0, p, 0, p); card.addView(b);

        LinearLayout row = new LinearLayout(this);
        row.addView(createCapsuleButton("ACCEPT", getGradientStart(), v -> processSyncAcceptance(req.get("id"), zoneId, zoneName, req.get("group_id"), req)));
        row.addView(createCapsuleButton("DETAILS", Color.parseColor("#455A64"), v -> showSyncRequestDetailsDialog(req, zoneId, zoneName)));
        row.addView(createCapsuleButton("REJECT", Color.GRAY, v -> {
            UiArchitect.showConfirmationDialog(this,
                "DECLINE SYNC?",
                "Are you sure you want to decline protection for '" + zoneName + "'?",
                "DECLINE", "CANCEL",
                () -> {
                    String myUid = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
                    if (myUid != null) {
                        com.jdroidx.jfindme.data.remote.FirebaseComm.resolveHardwareIdentity(myUid, agentId -> {
                             String finalId = agentId != null ? agentId : myUid;
                             com.jdroidx.jfindme.data.remote.FirebaseComm.getDevicesRef().child(finalId).child("Identity").child("geofence_sync_requests").child(req.get("id")).child("status").setValue("REJECTED");
                             return null;
                        });
                    }
                }, null);
        }));
        card.addView(row);
        return card;
    }

    private void showSyncRequestDetailsDialog(Map<String, String> req, String zoneId, String zoneName) {
        String group = req.get("group_id");
        if (group == null) return;
        com.jdroidx.jfindme.utils.AngelLoader.show(this);

        String cleanGroup = com.jdroidx.jfindme.data.remote.FirebaseComm.sanitizePathKey(group);
        com.jdroidx.jfindme.data.remote.FirebaseComm.getRelationshipsRef().child(cleanGroup).child("geofences")
            .addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener() {
                @Override
                public void onDataChange(com.google.firebase.database.DataSnapshot snapshot) {
                    com.jdroidx.jfindme.utils.AngelLoader.hide(NotifActivity.this);
                    com.google.firebase.database.DataSnapshot snap = null;
                    String cleanZoneId = com.jdroidx.jfindme.data.remote.FirebaseComm.sanitizePathKey(zoneId);
                    if (snapshot.hasChild(cleanZoneId)) snap = snapshot.child(cleanZoneId);
                    else if (zoneId != null && snapshot.hasChild(zoneId)) snap = snapshot.child(zoneId);
                    else {
                        for (com.google.firebase.database.DataSnapshot child : snapshot.getChildren()) {
                            String cName = child.child("name").getValue(String.class);
                            if (cName != null && cName.equalsIgnoreCase(zoneName)) {
                                snap = child;
                                break;
                            }
                        }
                    }

                    String addr = (snap != null && snap.hasChild("address")) ? snap.child("address").getValue(String.class) : "Perimeter Anchor";
                    Double rad = (snap != null && snap.hasChild("radius")) ? snap.child("radius").getValue(Double.class) : 100.0;
                    Integer start = com.jdroidx.jfindme.data.remote.FirebaseComm.safeInt(snap != null ? snap.child("startTime") : null);
                    if (start == null) start = 0;
                    Integer end = com.jdroidx.jfindme.data.remote.FirebaseComm.safeInt(snap != null ? snap.child("endTime") : null);
                    if (end == null) end = 2359;

                    android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(NotifActivity.this);
                    builder.setTitle(getString(com.jdroidx.jfindme.R.string.title_notif_safe_zone_specifications));

                    LinearLayout root = new LinearLayout(NotifActivity.this);
                    root.setOrientation(LinearLayout.VERTICAL);
                    int p = getResponsivePaddingQuota();
                    root.setPadding(p, p, p, p);

                    TextView tvName = new TextView(NotifActivity.this);
                    tvName.setText("Zone: " + zoneName);
                    tvName.setTextColor(getTextColor());
                    tvName.setTypeface(null, Typeface.BOLD);
                    UiArchitect.applyText(NotifActivity.this, tvName, "TEXT_TITLE");
                    root.addView(tvName);

                    TextView tvAddr = new TextView(NotifActivity.this);
                    tvAddr.setText("📍 Location: " + addr);
                    tvAddr.setTextColor(getSecondaryTextColor());
                    tvAddr.setPadding(0, scale(8), 0, scale(8));
                    UiArchitect.applyText(NotifActivity.this, tvAddr, "TEXT_BODY");
                    root.addView(tvAddr);

                    TextView tvRad = new TextView(NotifActivity.this);
                    tvRad.setText("📏 Radius: " + (rad != null ? rad.intValue() : 100) + " meters");
                    tvRad.setTextColor(getSecondaryTextColor());
                    UiArchitect.applyText(NotifActivity.this, tvRad, "TEXT_BODY");
                    root.addView(tvRad);

                    TextView tvTime = new TextView(NotifActivity.this);
                    int sH = (start != null ? start : 0) / 100; int sM = (start != null ? start : 0) % 100;
                    int eH = (end != null ? end : 2359) / 100; int eM = (end != null ? end : 2359) % 100;
                    tvTime.setText(String.format(Locale.getDefault(), "🕒 Active Hours: %02d:%02d to %02d:%02d", sH, sM, eH, eM));
                    tvTime.setTextColor(getSecondaryTextColor());
                    tvTime.setPadding(0, scale(8), 0, scale(8));
                    UiArchitect.applyText(NotifActivity.this, tvTime, "TEXT_BODY");
                    root.addView(tvTime);

                    builder.setView(root);
                    builder.setPositiveButton("ACCEPT ZONE", (d, w) -> processSyncAcceptance(req.get("id"), zoneId, zoneName, group, req));
                    builder.setNegativeButton("DISMISS", null);

                    android.app.AlertDialog dialog = builder.create();
                    showSafeDialog(dialog);
                }

                @Override
                public void onCancelled(com.google.firebase.database.DatabaseError error) {
                    com.jdroidx.jfindme.utils.AngelLoader.hide(NotifActivity.this);
                    Toast.makeText(NotifActivity.this, getString(com.jdroidx.jfindme.R.string.notif_notif_failed_to_load_zone_details), Toast.LENGTH_SHORT).show();
                }
            });
    }

    private View createCapsuleButton(String text, int color, View.OnClickListener cl) {
        TextView b = new TextView(this);
        b.setText(text); b.setTextColor(com.jdroidx.jfindme.ui.base.ThemeManager.getContrastTextColor(color)); b.setGravity(Gravity.CENTER); b.setPadding(30, 20, 30, 20);
        b.setTypeface(null, android.graphics.Typeface.BOLD); b.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_MINI"));
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(color); g.setCornerRadius(100f); b.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f); lp.setMargins(10, 10, 10, 10); b.setLayoutParams(lp);
        b.setOnClickListener(cl);
        return b;
    }

    private void processSyncAcceptance(String reqId, String zoneId, String name, String group, Map<String, String> req) {
        String cleanZoneId = com.jdroidx.jfindme.data.remote.FirebaseComm.sanitizePathKey(zoneId);
        Double reqLat = null; Double reqLng = null; Double reqRad = null;
        if (req != null) {
            try {
                if (req.get("lat") != null && !req.get("lat").isEmpty()) reqLat = Double.parseDouble(req.get("lat"));
                if (req.get("lng") != null && !req.get("lng").isEmpty()) reqLng = Double.parseDouble(req.get("lng"));
                if (req.get("radius") != null && !req.get("radius").isEmpty()) reqRad = Double.parseDouble(req.get("radius"));
            } catch (Exception ignored) {}
        }

        if (reqLat != null && reqLng != null && reqRad != null) {
            int dwellMinutes = 0;
            String polyJson = "";
            if (req != null) {
                try {
                    String dm = req.get("dwell_minutes") != null ? req.get("dwell_minutes") : req.get("dwellThresholdMinutes");
                    if (dm != null && !dm.isEmpty()) dwellMinutes = Integer.parseInt(dm);
                } catch (Exception ignored) {}
                if (req.get("polygon_points") != null) polyJson = req.get("polygon_points");
                else if (req.get("polygonPointsJson") != null) polyJson = req.get("polygonPointsJson");
            }
            com.jdroidx.jfindme.data.repository.DeviceRepository db = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(NotifActivity.this);
            android.content.ContentValues v = new android.content.ContentValues();
            v.put("zone_id", cleanZoneId); v.put("name", name); v.put("lat", reqLat); v.put("lng", reqLng); v.put("radius", reqRad); v.put("st_sync_state", "ACCEPTED");
            v.put("dwell_minutes", dwellMinutes);
            if (!polyJson.isEmpty()) v.put("polygon_points", polyJson);
            v.put("flag_a", 1); v.put("flag_b", 1);
            db.saveSafeZone(v);
            
            com.jdroidx.jfindme.engine.location.GeofenceHelper helper = new com.jdroidx.jfindme.engine.location.GeofenceHelper(NotifActivity.this);
            String myUid = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
            if (myUid == null || myUid.isEmpty()) {
                myUid = com.jdroidx.jfindme.utils.RegistryManager.getAgentId(NotifActivity.this);
            }
            helper.addGeofence(cleanZoneId + (myUid != null ? "___" + myUid : ""), reqLat, reqLng, reqRad.floatValue(), dwellMinutes);
            
            if (myUid != null) {
                final String currentIdentity = myUid;
                com.jdroidx.jfindme.data.remote.FirebaseComm.resolveHardwareIdentity(currentIdentity, agentId -> {
                    String finalId = agentId != null ? agentId : currentIdentity;
                    String cleanReqId = com.jdroidx.jfindme.data.remote.FirebaseComm.sanitizePathKey(reqId);
                    com.jdroidx.jfindme.data.remote.FirebaseComm.getDevicesRef().child(finalId).child("Identity").child("geofence_sync_requests").child(cleanReqId).child("status").setValue("SYNC_CONFIRMED");
                    return null;
                });
            }
            Toast.makeText(NotifActivity.this, "Safe Zone '" + name + "' activated on hardware! ✅", Toast.LENGTH_SHORT).show();
            return;
        }

        com.jdroidx.jfindme.utils.AngelLoader.show(this);
        String cleanGroup = com.jdroidx.jfindme.data.remote.FirebaseComm.sanitizePathKey(group);
        com.jdroidx.jfindme.data.remote.FirebaseComm.getRelationshipsRef().child(cleanGroup).child("geofences")
            .addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener() {
                @Override
                public void onDataChange(com.google.firebase.database.DataSnapshot snapshot) {
                    com.google.firebase.database.DataSnapshot snap = null;
                    if (snapshot.hasChild(cleanZoneId)) snap = snapshot.child(cleanZoneId);
                    else if (zoneId != null && snapshot.hasChild(zoneId)) snap = snapshot.child(zoneId);
                    else {
                        for (com.google.firebase.database.DataSnapshot child : snapshot.getChildren()) {
                            String cName = child.child("name").getValue(String.class);
                            if (cName != null && cName.equalsIgnoreCase(name)) {
                                snap = child;
                                break;
                            }
                        }
                    }

                    if (snap != null && snap.exists()) {
                        Double lat = snap.child("lat").getValue(Double.class);
                        Double lng = snap.child("lng").getValue(Double.class);
                        Double rad = snap.child("radius").getValue(Double.class);
                        if (lat != null && lng != null && rad != null) {
                            int dwellMinutes = 0;
                            try {
                                Long dmLong = snap.child("dwellThresholdMinutes").getValue(Long.class);
                                if (dmLong == null) dmLong = snap.child("dwell_minutes").getValue(Long.class);
                                if (dmLong != null) dwellMinutes = dmLong.intValue();
                            } catch (Exception ignored) {}
                            String polyJson = snap.child("polygonPointsJson").getValue(String.class);
                            if (polyJson == null) polyJson = snap.child("polygon_points").getValue(String.class);

                            com.jdroidx.jfindme.data.repository.DeviceRepository db = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(NotifActivity.this);
                            android.content.ContentValues v = new android.content.ContentValues();
                            v.put("zone_id", cleanZoneId); v.put("name", name); v.put("lat", lat); v.put("lng", lng); v.put("radius", rad); v.put("st_sync_state", "ACCEPTED");
                            v.put("dwell_minutes", dwellMinutes);
                            if (polyJson != null && !polyJson.isEmpty()) v.put("polygon_points", polyJson);
                            v.put("flag_a", 1); v.put("flag_b", 1);
                            db.saveSafeZone(v);
                            
                            com.jdroidx.jfindme.engine.location.GeofenceHelper helper = new com.jdroidx.jfindme.engine.location.GeofenceHelper(NotifActivity.this);
                            String myUid = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
                            if (myUid == null || myUid.isEmpty()) {
                                myUid = com.jdroidx.jfindme.utils.RegistryManager.getAgentId(NotifActivity.this);
                            }
                            helper.addGeofence(cleanZoneId + (myUid != null ? "___" + myUid : ""), lat, lng, rad.floatValue(), dwellMinutes);
                            
                            if (myUid != null) {
                                final String currentIdentity = myUid;
                                com.jdroidx.jfindme.data.remote.FirebaseComm.resolveHardwareIdentity(currentIdentity, agentId -> {
                                    String finalId = agentId != null ? agentId : currentIdentity;
                                    String cleanReqId = com.jdroidx.jfindme.data.remote.FirebaseComm.sanitizePathKey(reqId);
                                    com.jdroidx.jfindme.data.remote.FirebaseComm.getDevicesRef().child(finalId).child("Identity").child("geofence_sync_requests").child(cleanReqId).child("status").setValue("SYNC_CONFIRMED");
                                    return null;
                                });
                            }
                            Toast.makeText(NotifActivity.this, "Safe Zone '" + name + "' activated on hardware! ✅", Toast.LENGTH_SHORT).show();
                        }
                    }
                    com.jdroidx.jfindme.utils.AngelLoader.hide(NotifActivity.this);
                }
                @Override public void onCancelled(com.google.firebase.database.DatabaseError error) { com.jdroidx.jfindme.utils.AngelLoader.hide(NotifActivity.this); }
            });
    }

    @Override
    protected void setupLogic() {
        viewModel.getPendingRequests().observe(this, requests -> {
            syncContainer.removeAllViews();
            if (requests == null || requests.isEmpty()) {
                LinearLayout emptyBox = new LinearLayout(this);
                emptyBox.setOrientation(LinearLayout.VERTICAL);
                emptyBox.setGravity(Gravity.CENTER);
                int p = getResponsivePaddingQuota();
                emptyBox.setPadding(p * 2, p, p * 2, p);
                
                TextView tvEmpty = new TextView(this);
                tvEmpty.setText("🟢 ALL SYNC REQUESTS PROCESSED");
                tvEmpty.setTextColor(getTacticalColor(com.jdroidx.jfindme.R.color.color_accent_green));
                tvEmpty.setTypeface(null, Typeface.BOLD);
                UiArchitect.applyText(this, tvEmpty, "TEXT_LABEL");
                emptyBox.addView(tvEmpty);
                
                TextView tvSub = new TextView(this);
                tvSub.setText("No pending geofence or pairing requests awaiting approval.");
                tvSub.setTextColor(getSecondaryTextColor());
                tvSub.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_SUB"));
                tvSub.setPadding(0, 5, 0, 0);
                emptyBox.addView(tvSub);
                
                syncContainer.addView(emptyBox);
            } else {
                for (Map<String, String> req : requests) {
                    syncContainer.addView(createSyncApprovalCard(req));
                }
            }
        });
    }

    // [Variables] category, changeType, entityId, senderId
    // [Constants] ACTION_MASTER_DATA_UPDATED
    // [Dependencies] BaseActivityJava, NotifViewModel
    // [Integration Points] NotifActivity, AlertManager, TrackingService, PairingRepository
    @Override
    protected void onMasterDataUpdated(String category, String changeType, String entityId, String senderId) {
        super.onMasterDataUpdated(category, changeType, entityId, senderId);
        if (viewModel != null) {
            viewModel.loadLocalAlerts();
        }
    }
}

