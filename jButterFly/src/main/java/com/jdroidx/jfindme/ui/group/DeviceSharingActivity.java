package com.jdroidx.jfindme.ui.group;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.jdroidx.jfindme.R;
import com.jdroidx.jfindme.data.local.DatabaseHelper;
import com.jdroidx.jfindme.data.model.DeviceSharingRecord;
import com.jdroidx.jfindme.data.model.DeviceSharingTransactionRecord;
import com.jdroidx.jfindme.data.remote.FirebaseComm;
import com.jdroidx.jfindme.data.repository.PairingRepository;
import com.jdroidx.jfindme.engine.action.DeviceSharingOrchestrator;
import com.jdroidx.jfindme.engine.security.PrivacyEngine;
import com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel;
import com.jdroidx.jfindme.ui.base.BaseActivityJava;
import com.jdroidx.jfindme.ui.base.UiArchitect;
import com.jdroidx.jfindme.utils.DeviceIdentityHelper;
import com.jdroidx.jfindme.utils.DevicePresentationResolver;
import com.jdroidx.jfindme.utils.RegistryManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * [Variables] rootLayout, listContainer, tvSummary, tabButtons, activeTab, dbExecutor
 * [Constants] TAB_ALL=0, TAB_ACTIVE=1, TAB_PENDING=2, TAB_HISTORY=3
 * [Dependencies] BaseActivityJava, UiArchitect, DatabaseHelper, DeviceRepository, PairingRepository, PrivacyEngine, AngelLoader
 * [Integration Points] MapActivity, SettingsActivity, AndroidManifest.xml
 *
 * 📱 Dedicated Device Sharing Hub & Forensic History Page:
 * Displays Explorer Tree metadata, handshake states, transaction ledger, and direct A/B -> C sharing & ACK controls.
 */
public class DeviceSharingActivity extends BaseActivityJava {

    public static final String EXTRA_TARGET_UID = "EXTRA_TARGET_UID";
    public static final String EXTRA_TARGET_NAME = "EXTRA_TARGET_NAME";

    private static final int TAB_ALL = 0;
    private static final int TAB_ACTIVE = 1;
    private static final int TAB_PENDING = 2;
    private static final int TAB_HISTORY = 3;

    private int activeTab = TAB_ALL;
    private LinearLayout listContainer;
    private TextView tvSummary;
    private final TextView[] tabPills = new TextView[4];
    private final ExecutorService dbExecutor = Executors.newSingleThreadExecutor();
    private final BroadcastReceiver syncReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            loadAndRender();
        }
    };

    @Override
    protected View createLayout() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getPrimaryColor());

        // 1. Header Bar (SSOT Unified Aligned Header + 3D Back Triangle + Sync + 3D '?')
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        applyUnifiedHeaderBar(header);

        ImageView btnBack = UiArchitect.createBackTriangleButton(this, v -> finish(), "Back");
        header.addView(btnBack);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView tvTitle = new TextView(this);
        tvTitle.setText("📱 DEVICE SHARING HUB");
        tvTitle.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_HEADER"));
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setTextColor(getGradientOverlayText());
        titleCol.addView(tvTitle);

        tvSummary = new TextView(this);
        tvSummary.setText("Explorer Tree • Handshake Status • Audit History");
        tvSummary.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_SUB"));
        tvSummary.setTextColor(getGradientOverlayText());
        tvSummary.setAlpha(0.85f);
        titleCol.addView(tvSummary);
        header.addView(titleCol);

        TextView btnRefresh = createPillButton("🔄 SYNC", getCardColor(),
                com.jdroidx.jfindme.ui.base.ThemeManager.getContrastTextColor(getCardColor()), v -> {
            Toast.makeText(this, "Syncing cloud ACKs & sharing status...", Toast.LENGTH_SHORT).show();
            DeviceSharingOrchestrator.syncCloudAcksAndRefresh(this, this::loadAndRender);
        });
        header.addView(btnRefresh);
        UiArchitect.attachHeaderEndControls(this, header);
        root.addView(header);

        // 2. Primary Action Bar (New Share A/B -> C)
        LinearLayout actionBar = new LinearLayout(this);
        actionBar.setOrientation(LinearLayout.HORIZONTAL);
        actionBar.setPadding(scale(14), scale(10), scale(14), scale(6));

        TextView btnNewShare = createPillButton("🔗 NEW DEVICE SHARE (FAMILY / FRIENDS)", 0xFF10B981, Color.WHITE, v -> launchDirectShareFlow());
        LinearLayout.LayoutParams shareLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnNewShare.setLayoutParams(shareLp);
        btnNewShare.setGravity(Gravity.CENTER);
        btnNewShare.setPadding(scale(14), scale(12), scale(14), scale(12));
        actionBar.addView(btnNewShare);
        root.addView(actionBar);

        // 3. Filter Tabs (ALL | ACTIVE | PENDING | HISTORY)
        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        tabRow.setPadding(scale(14), scale(4), scale(14), scale(8));
        String[] tabLabels = new String[]{"ALL", "ACTIVE", "PENDING", "HISTORY"};
        for (int i = 0; i < tabLabels.length; i++) {
            final int tabIdx = i;
            TextView pill = createPillButton(tabLabels[i], getCardColor(), getTextColor(), v -> {
                activeTab = tabIdx;
                updateTabStyles();
                loadAndRender();
            });
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
            if (i < tabLabels.length - 1) tLp.rightMargin = scale(6);
            pill.setLayoutParams(tLp);
            pill.setGravity(Gravity.CENTER);
            tabPills[i] = pill;
            tabRow.addView(pill);
        }
        root.addView(tabRow);

        // 4. Scrollable Explorer Tree & History Container
        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));
        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        listContainer.setPadding(scale(14), scale(4), scale(14), scale(20));
        scroll.addView(listContainer);
        root.addView(scroll);

        updateTabStyles();
        return root;
    }

    @Override
    protected void setupLogic() {
        IntentFilter filter = new IntentFilter("com.jdroidx.jfindme.ACTION_MASTER_DATA_UPDATED");
        com.jdroidx.jfindme.platform.PlatformCompatibilityGateway.registerReceiverCompat(this, syncReceiver, filter, false);
        DeviceSharingOrchestrator.syncCloudAcksAndRefresh(this, this::loadAndRender);
        Intent launchIntent = getIntent();
        if (launchIntent != null && launchIntent.hasExtra(EXTRA_TARGET_UID)) {
            String targetUid = launchIntent.getStringExtra(EXTRA_TARGET_UID);
            String targetName = launchIntent.getStringExtra(EXTRA_TARGET_NAME);
            launchIntent.removeExtra(EXTRA_TARGET_UID);
            if (targetUid != null && !targetUid.trim().isEmpty()) {
                String safeName = (targetName != null && !targetName.trim().isEmpty()) ? targetName : targetUid;
                getWindow().getDecorView().post(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        DeviceSharingOrchestrator.openStep1PickDeviceC(this, targetUid, safeName, null, this::loadAndRender);
                    }
                });
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadAndRender();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        try { unregisterReceiver(syncReceiver); } catch (Exception ignored) {}
        if (!dbExecutor.isShutdown()) dbExecutor.shutdown();
    }

    private TextView createPillButton(String text, int bgColor, int txtColor, View.OnClickListener listener) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(txtColor);
        tv.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_MINI"));
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(scale(12), scale(8), scale(12), scale(8));
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(bgColor);
        gd.setCornerRadius(scale(14));
        tv.setBackground(gd);
        tv.setClickable(true);
        tv.setFocusable(true);
        tv.setOnClickListener(listener);
        return tv;
    }

    private void updateTabStyles() {
        for (int i = 0; i < tabPills.length; i++) {
            if (tabPills[i] == null) continue;
            boolean sel = (i == activeTab);
            GradientDrawable gd = new GradientDrawable();
            int bgCol = sel ? getGradientStart() : getCardColor();
            gd.setColor(bgCol);
            gd.setCornerRadius(UiArchitect.getResolvedRadius(this, 12f));
            if (!sel) {
                UiArchitect.applyUnifiedCardStroke(this, gd, getSecondaryTextColor());
            }
            tabPills[i].setBackground(gd);
            tabPills[i].setTextColor(com.jdroidx.jfindme.ui.base.ThemeManager.getContrastTextColor(bgCol));
        }
    }

    private void loadAndRender() {
        dbExecutor.execute(() -> {
            com.jdroidx.jfindme.data.repository.DeviceRepository repo = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(this);
            DatabaseHelper db = DatabaseHelper.getInstance(this);
            List<DeviceSharingRecord> records = repo.getAllDeviceSharingRecords();
            List<Map<String, Object>> history = repo.getDeviceSharingHistory();
            String selfDevId = DeviceIdentityHelper.getOrGenerateAgentId(this);

            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || listContainer == null) return;
                listContainer.removeAllViews();

                int activeCount = 0;
                int pendingCount = 0;
                for (DeviceSharingRecord r : records) {
                    String st = r.getCurrentStatus();
                    if (DeviceSharingOrchestrator.isActiveStatus(st)) {
                        activeCount++;
                    } else if (DeviceSharingOrchestrator.isPendingStatus(st)) {
                        pendingCount++;
                    }
                }
                if (tvSummary != null) {
                    tvSummary.setText("Active: " + activeCount + " • Pending/Timed Out: " + pendingCount + " • Audit Events: " + history.size());
                }

                if (activeTab == TAB_HISTORY) {
                    renderHistoryLedger(history);
                    return;
                }

                List<DeviceSharingRecord> filtered = new ArrayList<>();
                for (DeviceSharingRecord r : records) {
                    String st = r.getCurrentStatus();
                    boolean isAct = DeviceSharingOrchestrator.isActiveStatus(st);
                    boolean isPend = DeviceSharingOrchestrator.isPendingStatus(st);
                    if (activeTab == TAB_ALL || (activeTab == TAB_ACTIVE && isAct) || (activeTab == TAB_PENDING && isPend)) {
                        filtered.add(r);
                    }
                }

                if (filtered.isEmpty()) {
                    TextView empty = new TextView(this);
                    empty.setText("No device sharing records in this view.\nTap \"NEW DEVICE SHARE\" above to connect devices.");
                    empty.setTextColor(getSecondaryTextColor());
                    empty.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_BODY"));
                    empty.setGravity(Gravity.CENTER);
                    empty.setPadding(scale(16), scale(40), scale(16), scale(40));
                    listContainer.addView(empty);
                    return;
                }

                for (DeviceSharingRecord rec : filtered) {
                    listContainer.addView(buildRecordExplorerCard(db, rec, selfDevId));
                }
            });
        });
    }

    private View buildRecordExplorerCard(DatabaseHelper db, DeviceSharingRecord rec, String selfDevId) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(scale(14), scale(12), scale(14), scale(12));
        UiArchitect.apply3DRoundedOptionCard(this, card, UiArchitect.resolveOptionIndicatorColor(this, rec.getCurrentStatus(), false), false);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = scale(10);
        card.setLayoutParams(clp);

        String nameM = DevicePresentationResolver.resolveDisplayName(this, rec.getMasterDeviceId(), null);
        String nameB = DevicePresentationResolver.resolveDisplayName(this, rec.getSubmasterDeviceId(), null);
        String nameC = DevicePresentationResolver.resolveDisplayName(this, rec.getTargetDeviceId(), null);
        boolean isFr = PrivacyEngine.isFriendOrRestrictedRole(rec.getRelationshipType());
        String catLabel = isFr ? "🤝 Friends (Direct Pair)" : "👨‍👩‍👧 Family";
        int mask = rec.getPermissionsMask();
        String permsStr = ((mask & PrivacyEngine.PERM_GPS) != 0 ? "GPS✓ " : "GPS✗ ")
            + ((mask & PrivacyEngine.PERM_SIREN) != 0 ? "SOS✓ " : "SOS✗ ")
            + ((mask & PrivacyEngine.PERM_HISTORY) != 0 ? "History✓ " : "")
            + ((mask & PrivacyEngine.PERM_GEOFENCE) != 0 ? "Geofence✓" : "");

        String st = rec.getCurrentStatus();
        String statusBadge = DeviceSharingOrchestrator.isActiveStatus(st)
            ? "🟢 " + st
            : (DeviceSharingOrchestrator.isTerminalStatus(st) ? "🔴 " + st : "⏳ " + st);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("📁 " + rec.getShareId() + "   " + statusBadge);
        tvTitle.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_TITLE"));
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setTextColor(getTextColor());
        card.addView(tvTitle);

        TextView tvTree = new TextView(this);
        tvTree.setText(
            "├─ Initiator (A): " + nameM + " (" + rec.getMasterDeviceId() + ")\n" +
            "├─ Device B: " + nameB + " (" + rec.getSubmasterDeviceId() + ")\n" +
            "├─ Device C: " + nameC + " (" + rec.getTargetDeviceId() + ")\n" +
            "├─ Scenario & Role: " + catLabel + " • [" + rec.getRelationshipType() + "]\n" +
            "├─ Permissions: " + permsStr.trim() + " (0x" + Integer.toHexString(mask).toUpperCase() + ")\n" +
            "├─ Created: " + rec.getCreatedOn() + "\n" +
            "└─ Updated: " + rec.getUpdatedAt()
        );
        tvTree.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_SUB"));
        tvTree.setTextColor(getSecondaryTextColor());
        tvTree.setPadding(0, scale(6), 0, scale(10));
        card.addView(tvTree);

        // Action Row
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        boolean isPending = DeviceSharingOrchestrator.isPendingStatus(st);
        if (isPending) {
            TextView btnAck = createPillButton("✅ ACKNOWLEDGE", 0xFF10B981, Color.WHITE, v -> {
                DeviceSharingOrchestrator.acknowledgeDeviceSharing(this, rec, selfDevId, "Confirmed on Device Sharing Page", () -> {
                    UiArchitect.showSlideNotificationBanner(this, "HANDSHAKE CONFIRMED", nameB + " ↔ " + nameC + " is now ACTIVE.", false, 3500, null, null);
                    loadAndRender();
                });
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
            lp.rightMargin = scale(6);
            btnAck.setLayoutParams(lp);
            btnAck.setGravity(Gravity.CENTER);
            btnRow.addView(btnAck);
        } else if (!DeviceSharingOrchestrator.isTerminalStatus(st)) {
            TextView btnRevoke = createPillButton("🗑️ REVOKE", 0xFFEF4444, Color.WHITE, v -> {
                UiArchitect.showConfirmationDialog(
                    this,
                    "Revoke Device Sharing",
                    "Unlink " + nameB + " ↔ " + nameC + " and revoke sharing access?",
                    "REVOKE",
                    "CANCEL",
                    () -> DeviceSharingOrchestrator.revokeDeviceSharing(this, rec, selfDevId, "Revoked via Device Sharing Page", () -> {
                        UiArchitect.showSlideNotificationBanner(this, "SHARING REVOKED", nameB + " ↔ " + nameC + " unlinked.", false, 3500, null, null);
                        loadAndRender();
                    }),
                    null
                );
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
            lp.rightMargin = scale(6);
            btnRevoke.setLayoutParams(lp);
            btnRevoke.setGravity(Gravity.CENTER);
            btnRow.addView(btnRevoke);
        }

        TextView btnTx = createPillButton("📜 TX LOG", getGradientStart(), Color.WHITE, v -> showTransactionLogDialog(rec.getShareId()));
        LinearLayout.LayoutParams txLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        btnTx.setLayoutParams(txLp);
        btnTx.setGravity(Gravity.CENTER);
        btnRow.addView(btnTx);

        card.addView(btnRow);
        return card;
    }

    private void renderHistoryLedger(List<Map<String, Object>> history) {
        if (history.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No device sharing transaction history recorded yet.");
            empty.setTextColor(getSecondaryTextColor());
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(scale(16), scale(40), scale(16), scale(40));
            listContainer.addView(empty);
            return;
        }
        for (Map<String, Object> row : history) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(scale(14), scale(10), scale(14), scale(10));
            String newStage = String.valueOf(row.get("new_stage"));
            UiArchitect.apply3DRoundedOptionCard(this, card, UiArchitect.resolveOptionIndicatorColor(this, newStage, false), false);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.bottomMargin = scale(8);
            card.setLayoutParams(clp);

            TextView tvHead = new TextView(this);
            tvHead.setText("📜 " + row.get("share_id") + " • " + row.get("previous_stage") + " ➔ " + newStage);
            tvHead.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_BODY"));
            tvHead.setTypeface(Typeface.DEFAULT_BOLD);
            tvHead.setTextColor(getTextColor());
            card.addView(tvHead);

            TextView tvMeta = new TextView(this);
            tvMeta.setText(
                "Actor: " + row.get("actor_device_id") + " → Recipient: " + row.get("recipient_device_id") + "\n" +
                "Role: " + row.get("relationship_type") + " • Time: " + row.get("forensic_timestamp") + "\n" +
                "Note: " + row.get("notes_or_reason")
            );
            tvMeta.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_MINI"));
            tvMeta.setTextColor(getSecondaryTextColor());
            card.addView(tvMeta);
            listContainer.addView(card);
        }
    }

    private void showTransactionLogDialog(String shareId) {
        dbExecutor.execute(() -> {
            List<DeviceSharingTransactionRecord> txs = DatabaseHelper.getInstance(this).getDeviceSharingTransactions(shareId);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (txs.isEmpty()) {
                    Toast.makeText(this, "No transactions recorded for " + shareId, Toast.LENGTH_SHORT).show();
                    return;
                }
                StringBuilder sb = new StringBuilder();
                for (DeviceSharingTransactionRecord t : txs) {
                    sb.append("• ").append(t.getPreviousStage()).append(" ➔ ").append(t.getNewStage())
                      .append(" (#").append(t.getAttemptNumber()).append(")\n")
                      .append("  By: ").append(t.getActorDeviceId()).append(" | ").append(t.getForensicTimestamp()).append("\n")
                      .append("  ").append(t.getNotesOrReason()).append("\n\n");
                }
                UiArchitect.showValidationDialog(this, "📜 Transaction Ledger: " + shareId, sb.toString().trim(), null);
            });
        });
    }

    // =========================================================================
    // 🔗 Direct A/B -> C Sharing Wizard (Call-by-Reference SSOT Orchestrator)
    // =========================================================================

    private void launchDirectShareFlow() {
        DeviceSharingOrchestrator.startShareFlow(this, null, this::loadAndRender);
    }
}
