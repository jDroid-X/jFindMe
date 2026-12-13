package com.jdroidx.jfindme.engine.action;

import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.util.Pair;
import android.widget.Toast;

import com.google.firebase.database.DataSnapshot;
import com.jdroidx.jfindme.R;
import com.jdroidx.jfindme.data.local.DatabaseHelper;
import com.jdroidx.jfindme.data.model.DeviceRoleEntry;
import com.jdroidx.jfindme.data.model.DeviceSharingRecord;
import com.jdroidx.jfindme.data.model.UserLocation;
import com.jdroidx.jfindme.data.remote.FirebaseComm;
import com.jdroidx.jfindme.data.repository.DeviceRepository;
import com.jdroidx.jfindme.data.repository.PairingRepository;
import com.jdroidx.jfindme.engine.security.PrivacyEngine;
import com.jdroidx.jfindme.engine.sync.MasterDataSyncSentinel;
import com.jdroidx.jfindme.ui.base.BaseActivityJava;
import com.jdroidx.jfindme.ui.base.UiArchitect;
import com.jdroidx.jfindme.ui.group.NetworkGatewayActivity;
import com.jdroidx.jfindme.utils.AngelLoader;
import com.jdroidx.jfindme.utils.DeviceIdentityHelper;
import com.jdroidx.jfindme.utils.DevicePresentationResolver;
import com.jdroidx.jfindme.utils.RegistryManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * [Variables] activity, devBUid, devBName, devCUid, devCName, roleB, roleC, isFamily, allowGps, allowSos, onRefreshCallback
 * [Constants] PERM_GPS, PERM_SIREN
 * [Dependencies] UiArchitect, DeviceRepository, PairingRepository, PrivacyEngine, MasterDataSyncSentinel, AngelLoader
 * [Integration Points] MapActivity, DeviceSharingActivity, FamilyFriendsActivity
 *
 * 🛡️ Unified OOPS MVC Controller for Device Sharing (Start -> End -> Start Sync).
 * Eliminates duplicate wizard/commit code across MapActivity & DeviceSharingActivity.
 */
public final class DeviceSharingOrchestrator {

    private DeviceSharingOrchestrator() {}

    /**
     * Step 0: Select Device to Share (Self A or Connected Peer B)
     */
    public static void startShareFlow(BaseActivityJava activity, List<UserLocation> liveLocations, Runnable onRefresh) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        String selfDevId = DeviceIdentityHelper.getOrGenerateAgentId(activity);
        Set<String> connectedIds = DeviceRepository.getInstance(activity).getConnectedDeviceIds(selfDevId);

        List<String> peerList = new ArrayList<>();
        for (String p : connectedIds) {
            if (!p.equalsIgnoreCase(selfDevId)) peerList.add(p);
        }
        if (peerList.isEmpty()) {
            Toast.makeText(activity, activity.getString(R.string.notif_map_no_connected_peers_found_pair), Toast.LENGTH_LONG).show();
            UiArchitect.showSlideNotificationBanner(activity, "NO CONNECTED DEVICES", "Pair at least 1 device first before sharing.", true, 4000, null, null);
            return;
        }

        List<UiArchitect.OptionItem> itemsList = new ArrayList<>();
        List<String> selectableIds = new ArrayList<>();
        itemsList.add(new UiArchitect.OptionItem("👑 YOU (This Device)", "Agent ID: " + selfDevId + " • Share your own device with a peer", R.drawable.ic_user_profile));
        selectableIds.add(selfDevId);
        DeviceRepository shareRepo = DeviceRepository.getInstance(activity);
        boolean blockFriendShare = com.jdroidx.jfindme.utils.RegistryManager.isBlockFriendTransitiveShare(activity);
        if (peerList.size() >= 2) {
            for (String pid : peerList) {
                String pRole = shareRepo.getRoleForDevice(pid);
                if (blockFriendShare && com.jdroidx.jfindme.engine.security.PrivacyEngine.isFriendOrRestrictedRole(pRole != null ? pRole : "")) {
                    continue; // DIRECT_PAIR_ONLY Friends cannot be transitively shared
                }
                String pName = DevicePresentationResolver.resolveDisplayName(activity, pid, null);
                itemsList.add(new UiArchitect.OptionItem("📱 " + pName, "Agent ID: " + pid + " • Share " + pName + " with another peer (Device C)", R.drawable.ic_family_friends));
                selectableIds.add(pid);
            }
        }

        UiArchitect.showRichOptionsDialog(activity, "🔗 Select Device to Share (Step 0)", itemsList.toArray(new UiArchitect.OptionItem[0]), (which, label) -> {
            if (which >= 0 && which < selectableIds.size()) {
                String devBUid = selectableIds.get(which);
                String devBName = devBUid.equalsIgnoreCase(selfDevId) ? "You" : DevicePresentationResolver.resolveDisplayName(activity, devBUid, null);
                openStep1PickDeviceC(activity, devBUid, devBName, liveLocations, onRefresh);
            }
        });
    }

    /**
     * Step 1: Select Device C (connected to A; if B != A, exclude devices already paired with B)
     */
    public static void openStep1PickDeviceC(BaseActivityJava activity, String devBUid, String devBName, List<UserLocation> liveLocations, Runnable onRefresh) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        String selfAgentId = DeviceIdentityHelper.getOrGenerateAgentId(activity);
        boolean isSelfShare = devBUid.equalsIgnoreCase(selfAgentId);

        Set<String> excluded = new HashSet<>();
        excluded.add(devBUid);
        if (selfAgentId != null && !selfAgentId.isEmpty()) excluded.add(selfAgentId);

        // CRITICAL FIX: Only exclude devices already paired with B when B != Self!
        String excludeAlreadyPairedId = isSelfShare ? null : devBUid;
        List<UserLocation> locs = liveLocations != null ? liveLocations : Collections.emptyList();
        List<Pair<String, String>> candidates = DeviceRepository.getInstance(activity)
            .resolveFleetCandidates(excluded, locs, false, true, excludeAlreadyPairedId);

        if (candidates.isEmpty()) {
            UiArchitect.showInputPromptDialog(activity, "Connect " + devBName + " to Device C",
                "No unpaired peers available in your connected list.\nEnter Device C's 8-character Agent ID (must be connected to your device):", "", manualId -> {
                validateAndRouteManualDeviceC(activity, selfAgentId, devBUid, devBName, manualId, liveLocations, onRefresh);
            });
            return;
        }

        UiArchitect.OptionItem[] optionItems = new UiArchitect.OptionItem[candidates.size() + 1];
        for (int i = 0; i < candidates.size(); i++) {
            Pair<String, String> c = candidates.get(i);
            optionItems[i] = new UiArchitect.OptionItem(
                "📱 " + c.second,
                "Agent ID: " + c.first + " • Tap to choose Family or Friends role",
                R.drawable.ic_family_friends
            );
        }
        optionItems[candidates.size()] = new UiArchitect.OptionItem(
            "⌨️ Enter Device C ID Manually",
            "Connect another device already paired with you by its 8-character ID",
            R.drawable.ic_settings_gears
        );

        UiArchitect.showRichOptionsDialog(activity, "🔗 Step 1 of 3: Select Device C for " + devBName, optionItems, (which, label) -> {
            if (which == candidates.size()) {
                UiArchitect.showInputPromptDialog(activity, "Manual Device C Entry", "Enter Device C 8-character Agent ID:", "", manualId -> {
                    validateAndRouteManualDeviceC(activity, selfAgentId, devBUid, devBName, manualId, liveLocations, onRefresh);
                });
            } else if (which >= 0 && which < candidates.size()) {
                Pair<String, String> chosen = candidates.get(which);
                openStep2FamilyOrFriends(activity, devBUid, devBName, chosen.first, chosen.second, onRefresh);
            }
        });
    }

    private static void validateAndRouteManualDeviceC(
        BaseActivityJava activity, String selfAgentId, String devBUid, String devBName,
        String manualId, List<UserLocation> liveLocations, Runnable onRefresh
    ) {
        if (manualId == null || manualId.trim().isEmpty()) {
            UiArchitect.showValidationDialog(activity, "Invalid ID", "Device C Agent ID cannot be empty.", null);
            return;
        }
        String cleanCId = FirebaseComm.sanitizeAgentId(manualId);
        if (!FirebaseComm.isAgentIdValid(cleanCId)) {
            UiArchitect.showValidationDialog(activity, "Invalid ID", "Please enter a valid 8-character Agent ID.", null);
            return;
        }
        if (cleanCId.equalsIgnoreCase(selfAgentId) || cleanCId.equalsIgnoreCase(devBUid)) {
            UiArchitect.showValidationDialog(activity, "Invalid Selection", "Device C cannot be your own device or " + devBName + ".", null);
            return;
        }
        DeviceRepository repo = DeviceRepository.getInstance(activity);
        if (!repo.isDevicePairedWith(selfAgentId, cleanCId)) {
            UiArchitect.showValidationDialog(activity, "Not Connected", "Privacy Gate: You can only share " + devBName + " with a device directly connected to your device.", null);
            return;
        }
        if (!devBUid.equalsIgnoreCase(selfAgentId) && repo.isDevicePairedWith(devBUid, cleanCId)) {
            Toast.makeText(activity, "ℹ️ " + devBName + " and " + cleanCId + " are already connected.", Toast.LENGTH_SHORT).show();
            UiArchitect.showSlideNotificationBanner(activity, "ALREADY CONNECTED", devBName + " and " + cleanCId + " are already paired.", false, 3000, null, null);
            return;
        }
        String resolvedName = DevicePresentationResolver.resolveDisplayName(activity, cleanCId, null);
        openStep2FamilyOrFriends(activity, devBUid, devBName, cleanCId, resolvedName, onRefresh);
    }

    /**
     * Step 2: Family vs Friends Scenario & Role Selection
     */
    public static void openStep2FamilyOrFriends(BaseActivityJava activity, String devBUid, String devBName, String devCUid, String devCName, Runnable onRefresh) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        UiArchitect.showFamilyVsFriendsRoleDialog(activity, "Step 2 of 3: " + devBName + " ↔ " + devCName, chosenEntry -> {
            if (activity.isFinishing() || activity.isDestroyed()) return;
            String roleB;
            String roleC;
            if (chosenEntry.isFamily()) {
                if ("CO_PARENT".equalsIgnoreCase(chosenEntry.getId())) {
                    roleB = "Guardian"; roleC = "Child";
                } else if ("DEPENDENT_CHILD".equalsIgnoreCase(chosenEntry.getId())) {
                    roleB = "Child"; roleC = "Guardian";
                } else if ("SPOUSE".equalsIgnoreCase(chosenEntry.getId())) {
                    roleB = "Spouse"; roleC = "Spouse";
                } else if ("ELDER_CARE".equalsIgnoreCase(chosenEntry.getId())) {
                    roleB = "Elder Care"; roleC = "Guardian";
                } else {
                    roleB = chosenEntry.getTitle(); roleC = chosenEntry.getTitle();
                }
            } else {
                roleB = chosenEntry.getTitle();
                roleC = chosenEntry.getTitle();
            }
            openStep3Permissions(activity, devBUid, devBName, devCUid, devCName, roleB, roleC, chosenEntry.isFamily(), chosenEntry.getIcon(), chosenEntry.getDescription(), onRefresh);
        });
    }

    /**
     * Step 3: Granular Permissions (GPS default ON) + Closed-Loop Cloud Execution
     */
    public static void openStep3Permissions(
        BaseActivityJava activity, String devBUid, String devBName, String devCUid, String devCName,
        String roleB, String roleC, boolean isFamily, String icon, String desc, Runnable onRefresh
    ) {
        UiArchitect.showStep3SharingPermissionsDialog(
            activity, devBName, devCName, roleB, roleC, isFamily, icon, desc,
            (allowGps, allowSos) -> executeClosedLoopShare(activity, devBUid, devBName, devCUid, devCName, roleB, roleC, isFamily, allowGps, allowSos, onRefresh),
            () -> openStep2FamilyOrFriends(activity, devBUid, devBName, devCUid, devCName, onRefresh)
        );
    }

    public static void executeClosedLoopShare(
        BaseActivityJava activity, String devBUid, String devBName, String devCUid, String devCName,
        String roleB, String roleC, boolean isFamily, boolean allowGps, boolean allowSos, Runnable onRefresh
    ) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        ConnectivityManager cm = (ConnectivityManager) activity.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo netInfo = (cm != null) ? cm.getActiveNetworkInfo() : null;
        if (netInfo == null || !netInfo.isConnected()) {
            AngelLoader.hide(activity);
            UiArchitect.showConfirmationDialog(
                activity,
                "📡 No Internet Connection Detected",
                "Cloud Device Sharing requires an active internet connection.\n\nWould you like to switch to Offline P2P Gateway?",
                "Open P2P Gateway",
                "Cancel",
                () -> {
                    Intent p2pIntent = new Intent(activity, NetworkGatewayActivity.class);
                    p2pIntent.putExtra("SELECT_TAB", NetworkGatewayActivity.TAB_NEARBY_P2P);
                    activity.startActivity(p2pIntent);
                },
                null
            );
            return;
        }

        String selfDevId = DeviceIdentityHelper.getOrGenerateAgentId(activity);
        String myGrp = RegistryManager.getEffectiveActiveGroup(activity);
        int requestedPermMask = (allowGps ? PrivacyEngine.PERM_GPS : 0x00) | (allowSos ? PrivacyEngine.PERM_SIREN : 0x00);

        AngelLoader.show(activity);
        AngelLoader.setStatus(activity, "Connecting " + devBName + " ↔ " + devCName + "...");

        PairingRepository.executeClosedLoopDeviceSharing(
            activity, myGrp, devBUid, devCUid, roleB, roleC,
            new PairingRepository.DeviceSharingSyncCallback() {
                @Override
                public void onSyncDispatched(String syncSessionId) {
                    activity.runOnUiThread(() -> {
                        if (!activity.isFinishing() && !activity.isDestroyed()) {
                            AngelLoader.setStatus(activity, "Handshake dispatched... Awaiting peer ACK...");
                        }
                    });
                }

                @Override
                public void onSyncComplete(String devAId, String devBId, long latencyMs) {
                    activity.runOnUiThread(() -> {
                        if (activity.isFinishing() || activity.isDestroyed()) return;
                        AngelLoader.hide(activity);
                        commitBToCRoleAndRosterMetadata(activity, devBUid, devBName, devCUid, devCName, roleB, roleC, isFamily, requestedPermMask, myGrp, selfDevId, true, onRefresh);
                        String catLabel = isFamily ? "Family" : "Friends";
                        String msg = devBName + " & " + devCName + " connected as [" + catLabel + ": " + roleB + " ↔ " + roleC + "] (" + latencyMs + "ms).";
                        UiArchitect.showSlideNotificationBanner(activity, "DEVICE SHARING COMPLETE", msg, false, 4500, null, null);
                        Toast.makeText(activity, "✅ " + msg, Toast.LENGTH_LONG).show();
                    });
                }

                @Override
                public void onSyncTimeout(String diagnosticReason) {
                    activity.runOnUiThread(() -> {
                        if (activity.isFinishing() || activity.isDestroyed()) return;
                        AngelLoader.hide(activity);
                        commitBToCRoleAndRosterMetadata(activity, devBUid, devBName, devCUid, devCName, roleB, roleC, isFamily, requestedPermMask, myGrp, selfDevId, false, onRefresh);
                        String catLabel = isFamily ? "Family" : "Friends";
                        String msg = devBName + " & " + devCName + " linked as [" + catLabel + ": " + roleB + " ↔ " + roleC + "]. Peer offline; 72h background ACK sentinel armed.";
                        UiArchitect.showSlideNotificationBanner(activity, "QUEUED FOR BACKGROUND SYNC", msg, false, 5500, null, null);
                        Toast.makeText(activity, "⏳ " + msg, Toast.LENGTH_LONG).show();
                    });
                }

                @Override
                public void onSyncFailed(String errorMessage) {
                    activity.runOnUiThread(() -> {
                        if (activity.isFinishing() || activity.isDestroyed()) return;
                        AngelLoader.hide(activity);
                        UiArchitect.showValidationDialog(activity, "Device Sharing Failed", errorMessage, null);
                    });
                }
            },
            requestedPermMask
        );
    }

    public static void commitBToCRoleAndRosterMetadata(
        Context ctx, String devBUid, String devBName, String devCUid, String devCName,
        String roleB, String roleC, boolean isFamily, int permMask, String myGrp, String selfDevId, boolean isAckedNow, Runnable onRefresh
    ) {
        DeviceRepository repoLocal = DeviceRepository.getInstance(ctx);
        String famRoleB = isFamily ? roleB : "None";
        String frRoleB = isFamily ? "None" : roleB;
        String famRoleC = isFamily ? roleC : "None";
        String frRoleC = isFamily ? "None" : roleC;

        repoLocal.updateCitizenRole(devBUid, famRoleB, frRoleB, !isFamily, myGrp);
        repoLocal.updateCitizenRole(devCUid, famRoleC, frRoleC, !isFamily, myGrp);
        repoLocal.saveRosterNode(devBUid, devBName, roleB, "LIVE", false, !isFamily);
        repoLocal.saveRosterNode(devCUid, devCName, roleC, "LIVE", false, !isFamily);

        String shareId = "DSH_" + devBUid + "_" + devCUid;
        repoLocal.upsertDeviceSharing(shareId, devBUid, devCUid, selfDevId, roleB, permMask, isAckedNow ? "ACTIVE" : "TIMED_OUT", isAckedNow);
        repoLocal.updateMemberPermissionsMask(devCUid, permMask);

        Map<String, Object> profUpdateB = new HashMap<>();
        profUpdateB.put("role_family", famRoleB);
        profUpdateB.put("role_friend", frRoleB);
        profUpdateB.put("role_title", roleB);
        profUpdateB.put("is_friend", !isFamily);
        FirebaseComm.getProfileRef(devBUid).updateChildren(profUpdateB);

        Map<String, Object> profUpdateC = new HashMap<>();
        profUpdateC.put("role_family", famRoleC);
        profUpdateC.put("role_friend", frRoleC);
        profUpdateC.put("role_title", roleC);
        profUpdateC.put("is_friend", !isFamily);
        FirebaseComm.getProfileRef(devCUid).updateChildren(profUpdateC);

        FirebaseComm.getRelationshipsRef().child(myGrp).child("signals").child("refresh_roster").setValue(System.currentTimeMillis());
        MasterDataSyncSentinel.notifyMasterDataChanged(ctx, MasterDataSyncSentinel.CATEGORY_ROSTER, MasterDataSyncSentinel.TYPE_UPSERT, shareId);
        if (onRefresh != null) onRefresh.run();
    }

    public static boolean isActiveStatus(String st) {
        return "ACTIVE".equalsIgnoreCase(st) || "ACCEPTED".equalsIgnoreCase(st) || "APPROVED".equalsIgnoreCase(st);
    }

    public static boolean isTerminalStatus(String st) {
        return "REVOKED".equalsIgnoreCase(st) || "DECLINED".equalsIgnoreCase(st)
            || "REJECTED".equalsIgnoreCase(st) || "EXPIRED".equalsIgnoreCase(st);
    }

    public static boolean isPendingStatus(String st) {
        return !isActiveStatus(st) && !isTerminalStatus(st);
    }

    /**
     * ✅ Unified SSOT Manual Handshake Confirmation (used by both DeviceSharingActivity & MapActivity).
     * Avoids double-mutating ACTIVE -> ACCEPTED and propagates refresh signals to both SQLite and Firebase.
     */
    public static void acknowledgeDeviceSharing(
        Context ctx, DeviceSharingRecord rec, String selfDevId, String sourceLabel, Runnable onDone
    ) {
        if (ctx == null || rec == null) return;
        DatabaseHelper.getInstance(ctx).updateDeviceSharingStage(rec.getShareId(), "ACTIVE", selfDevId, sourceLabel);
        Map<String, Object> cloudPatch = new HashMap<>();
        cloudPatch.put("status", "ACTIVE");
        cloudPatch.put("is_active", true);
        cloudPatch.put("reason", sourceLabel);
        cloudPatch.put("updated_at", System.currentTimeMillis());
        if (rec.getMasterDeviceId() != null && !rec.getMasterDeviceId().isEmpty()) {
            FirebaseComm.getDeviceRef(rec.getMasterDeviceId()).child("device_sharing").child(rec.getShareId()).updateChildren(cloudPatch);
        }
        if (rec.getSubmasterDeviceId() != null && !rec.getSubmasterDeviceId().isEmpty()) {
            FirebaseComm.getDeviceRef(rec.getSubmasterDeviceId()).child("device_sharing").child(rec.getShareId()).updateChildren(cloudPatch);
        }
        if (rec.getTargetDeviceId() != null && !rec.getTargetDeviceId().isEmpty()) {
            FirebaseComm.getDeviceRef(rec.getTargetDeviceId()).child("device_sharing").child(rec.getShareId()).updateChildren(cloudPatch);
        }
        String grp = RegistryManager.getEffectiveActiveGroup(ctx);
        FirebaseComm.getRelationshipsRef().child(grp).child("signals").child("refresh_roster").setValue(System.currentTimeMillis());
        MasterDataSyncSentinel.notifyMasterDataChanged(ctx, MasterDataSyncSentinel.CATEGORY_ROSTER, MasterDataSyncSentinel.TYPE_UPSERT, rec.getShareId());
        if (onDone != null) onDone.run();
    }

    /**
     * 🗑️ Unified SSOT Revoke & Unlink (updates SQLite, Firebase RTDB, and broadcasts MasterDataSyncSentinel).
     */
    public static void revokeDeviceSharing(
        Context ctx, DeviceSharingRecord rec, String selfDevId, String sourceLabel, Runnable onDone
    ) {
        if (ctx == null || rec == null) return;
        PairingRepository.revokeDeviceSharingSession(ctx, rec.getShareId(), selfDevId, sourceLabel);
        String grp = RegistryManager.getEffectiveActiveGroup(ctx);
        PairingRepository.unlinkPeerDevices(ctx, grp, rec.getSubmasterDeviceId(), rec.getTargetDeviceId(), (ok, err) -> {
            MasterDataSyncSentinel.notifyMasterDataChanged(ctx, MasterDataSyncSentinel.CATEGORY_ROSTER, MasterDataSyncSentinel.TYPE_DELETE, rec.getShareId());
            if (onDone != null) {
                new android.os.Handler(android.os.Looper.getMainLooper()).post(onDone);
            }
            return null;
        });
    }

    /**
     * 🔄 Cloud ACK Reconciliation: Verifies ALL non-self peers' `commands_ack/device_sync` with `peer_id` matching
     * so triadic (B <-> C) and stale ACKs never produce false positives.
     */
    public static void syncCloudAcksAndRefresh(Context ctx, Runnable onDone) {
        DatabaseHelper db = DatabaseHelper.getInstance(ctx);
        List<DeviceSharingRecord> records = db.getAllDeviceSharingRecords();
        String selfDevId = DeviceIdentityHelper.getOrGenerateAgentId(ctx);
        List<DeviceSharingRecord> pending = new ArrayList<>();
        for (DeviceSharingRecord r : records) {
            if (isPendingStatus(r.getCurrentStatus())) {
                pending.add(r);
            }
        }
        android.os.Handler mainHandler = new android.os.Handler(android.os.Looper.getMainLooper());
        if (pending.isEmpty()) {
            if (onDone != null) mainHandler.post(onDone);
            return;
        }
        AtomicInteger remainingRecords = new AtomicInteger(pending.size());
        for (DeviceSharingRecord rec : pending) {
            List<Pair<String, String>> peersToVerify = new ArrayList<>();
            String subId = rec.getSubmasterDeviceId();
            String tgtId = rec.getTargetDeviceId();
            if (subId != null && !subId.isEmpty() && !subId.equalsIgnoreCase(selfDevId)) {
                peersToVerify.add(new Pair<>(subId, tgtId));
            }
            if (tgtId != null && !tgtId.isEmpty() && !tgtId.equalsIgnoreCase(selfDevId) && !tgtId.equalsIgnoreCase(subId)) {
                peersToVerify.add(new Pair<>(tgtId, subId));
            }
            if (peersToVerify.isEmpty()) {
                if (remainingRecords.decrementAndGet() == 0 && onDone != null) {
                    mainHandler.post(onDone);
                }
                continue;
            }
            AtomicInteger peerChecksLeft = new AtomicInteger(peersToVerify.size());
            AtomicInteger ackedPeers = new AtomicInteger(0);
            final boolean[] anyExpired = {false};
            final String[] lastAckActor = {peersToVerify.get(0).first};

            for (Pair<String, String> check : peersToVerify) {
                String peerToQuery = check.first;
                String expectedCounterparty = check.second;
                FirebaseComm.getDeviceRef(peerToQuery).child("commands_ack").child("device_sync").get()
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful() && task.getResult() != null && task.getResult().exists()) {
                            DataSnapshot snap = task.getResult();
                            String status = snap.child("status").getValue(String.class);
                            String ackPeerId = snap.child("peer_id").getValue(String.class);
                            boolean peerMatches = ackPeerId == null || ackPeerId.isEmpty()
                                || ackPeerId.equalsIgnoreCase(expectedCounterparty)
                                || ackPeerId.equalsIgnoreCase(selfDevId);
                            if (peerMatches && "ACKNOWLEDGED".equalsIgnoreCase(status)) {
                                ackedPeers.incrementAndGet();
                                lastAckActor[0] = peerToQuery;
                            } else if (peerMatches && "EXPIRED".equalsIgnoreCase(status)) {
                                anyExpired[0] = true;
                            }
                        }
                        if (peerChecksLeft.decrementAndGet() == 0) {
                            if (ackedPeers.get() >= peersToVerify.size()) {
                                db.updateDeviceSharingStage(rec.getShareId(), "ACTIVE", lastAckActor[0], "Cloud ACK reconciled on Sync");
                                MasterDataSyncSentinel.notifyMasterDataChanged(ctx, MasterDataSyncSentinel.CATEGORY_ROSTER, MasterDataSyncSentinel.TYPE_UPSERT, rec.getShareId());
                            } else if (anyExpired[0]) {
                                db.updateDeviceSharingStage(rec.getShareId(), "EXPIRED", lastAckActor[0], "Peer sync window expired in cloud ACK");
                                MasterDataSyncSentinel.notifyMasterDataChanged(ctx, MasterDataSyncSentinel.CATEGORY_ROSTER, MasterDataSyncSentinel.TYPE_UPSERT, rec.getShareId());
                            }
                            if (remainingRecords.decrementAndGet() == 0 && onDone != null) {
                                mainHandler.post(onDone);
                            }
                        }
                    });
            }
        }
    }

    /**
     * 📲 Unified SSOT Incoming Invitation Accept / Decline (B8 fix).
     */
    public static void acceptInvitation(BaseActivityJava activity, String shareId, String sharerName, Runnable onDone) {
        if (activity == null || shareId == null) return;
        String selfDevId = DeviceIdentityHelper.getOrGenerateAgentId(activity);
        PairingRepository.acceptDeviceSharingInvitation(activity, shareId, selfDevId, "Accepted by recipient");
        MasterDataSyncSentinel.notifyMasterDataChanged(activity, MasterDataSyncSentinel.CATEGORY_ROSTER, MasterDataSyncSentinel.TYPE_UPSERT, shareId);
        UiArchitect.showSlideNotificationBanner(activity, "DEVICE SHARING ACCEPTED", "Synced with " + sharerName, false, 3500, null, null);
        if (onDone != null) onDone.run();
    }

    public static void declineInvitation(BaseActivityJava activity, String shareId, String sharerName, Runnable onDone) {
        if (activity == null || shareId == null) return;
        String selfDevId = DeviceIdentityHelper.getOrGenerateAgentId(activity);
        PairingRepository.declineDeviceSharingInvitation(activity, shareId, selfDevId, "Declined by recipient");
        MasterDataSyncSentinel.notifyMasterDataChanged(activity, MasterDataSyncSentinel.CATEGORY_ROSTER, MasterDataSyncSentinel.TYPE_UPSERT, shareId);
        UiArchitect.showSlideNotificationBanner(activity, "INVITATION DECLINED", "Sharing request from " + sharerName + " was declined.", false, 3000, null, null);
        if (onDone != null) onDone.run();
    }

    /**
     * 🔑 Unified SSOT 1-Code Multi-Device Pairing Generator (B5 fix).
     * Always prompts Step 2 Family/Friends Role via DeviceRoleCatalog (never hardcodes "MEMBER").
     */
    public static void generateMultiDevicePairingCode(BaseActivityJava activity, String targetUid, String targetName) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        String selfAgentId = DeviceIdentityHelper.getOrGenerateAgentId(activity);
        String myGrp = RegistryManager.getEffectiveActiveGroup(activity);
        UiArchitect.showFamilyVsFriendsRoleDialog(activity, "Pairing Code Scenario: Family or Friends?", roleEntry -> {
            if (activity.isFinishing() || activity.isDestroyed()) return;
            String selectedRole = roleEntry.getTitle();
            AngelLoader.show(activity);
            AngelLoader.setStatus(activity, "Generating " + selectedRole + " Pairing Code...");
            PairingRepository.startMultiDevicePairingSession(
                selfAgentId,
                targetUid,
                myGrp,
                selectedRole,
                5,
                code -> {
                    activity.runOnUiThread(() -> {
                        if (activity.isFinishing() || activity.isDestroyed()) return;
                        AngelLoader.hide(activity);
                        if (code == null || code.trim().isEmpty()) {
                            UiArchitect.showValidationDialog(activity, "Generation Failed", "Unable to generate pairing code. Please check network connection.", null);
                            return;
                        }
                        String msg = "6-Digit Pairing Code: " + code + "\nRole: " + roleEntry.getIcon() + " " + selectedRole
                            + "\n\nAll 3/4/5 devices can enter this exact same code simultaneously in Network Gateway to attach to "
                            + targetName + " in circle [" + myGrp + "].\n\nCode valid for 30 minutes.";
                        UiArchitect.showConfirmationDialog(activity, "Multi-Device Pairing Code", msg, "Copy Code", "Done", () -> {
                            android.content.ClipboardManager cm = (android.content.ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                            if (cm != null) {
                                cm.setPrimaryClip(android.content.ClipData.newPlainText("Pairing Code", code));
                            }
                            Toast.makeText(activity, "📋 Code Copied: " + code, Toast.LENGTH_SHORT).show();
                        }, null);
                    });
                }
            );
        });
    }

    /**
     * 📱 Unified SSOT Multi-Device Batch Fleet Link (B4 fix).
     * Uses DeviceRoleCatalog SSOT roles + Step 3 Permissions (DEFAULT_SHARING_GPS / SOS) instead of hardcoded role arrays.
     */
    public static void openBatchFleetLinkFlow(
        BaseActivityJava activity,
        String targetUid,
        String targetName,
        List<Pair<String, String>> candidates,
        Runnable onComplete
    ) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        List<DeviceRoleEntry> catalogRoles = com.jdroidx.jfindme.data.model.DeviceRoleCatalog.INSTANCE.getAllRoles();
        String[] roleTitles = new String[catalogRoles.size()];
        for (int i = 0; i < catalogRoles.size(); i++) {
            DeviceRoleEntry e = catalogRoles.get(i);
            roleTitles[i] = e.getIcon() + " " + e.getTitle();
        }

        if (candidates == null || candidates.isEmpty()) {
            UiArchitect.showInputPromptDialog(activity, "Connect Another Device", "Enter Agent ID / Hardware Token of device to connect with " + targetName + ":", "", manualId -> {
                if (manualId != null && !manualId.trim().isEmpty()) {
                    String cleanId = FirebaseComm.sanitizeAgentId(manualId);
                    openBatchStep3AndExecute(activity, targetUid, targetName, Collections.singletonList(cleanId), Collections.singletonList("Co-Parent / Guardian"), true, onComplete);
                } else {
                    UiArchitect.showValidationDialog(activity, "Invalid ID", "Target Agent ID cannot be empty.", null);
                }
            });
            return;
        }

        UiArchitect.showCompoundDeviceRoleDialog(activity, targetUid, targetName, candidates, roleTitles, (selectedDeviceIds, selectedRoles) -> {
            if (activity.isFinishing() || activity.isDestroyed()) return;
            String primaryRaw = !selectedRoles.isEmpty() ? selectedRoles.get(0) : "Co-Parent / Guardian";
            String cleanPrimary = primaryRaw.replaceAll("[^a-zA-Z /]", "").trim();
            DeviceRoleEntry matched = com.jdroidx.jfindme.data.model.DeviceRoleCatalog.INSTANCE.getRoleById(cleanPrimary);
            boolean isFam = matched == null || matched.isFamily();
            openBatchStep3AndExecute(activity, targetUid, targetName, selectedDeviceIds, selectedRoles, isFam, onComplete);
        });
    }

    private static void openBatchStep3AndExecute(
        BaseActivityJava activity,
        String sourceUid,
        String sourceName,
        List<String> targetIds,
        List<String> roles,
        boolean isFamily,
        Runnable onComplete
    ) {
        String primaryRole = !roles.isEmpty() ? roles.get(0).replaceAll("[^a-zA-Z /]", "").trim() : "Member";
        UiArchitect.showStep3SharingPermissionsDialog(
            activity,
            sourceName,
            targetIds.size() + " Device(s)",
            primaryRole,
            primaryRole,
            isFamily,
            isFamily ? "🛡️" : "🤝",
            "Batch mesh sharing permissions for " + targetIds.size() + " selected device(s).",
            (allowGps, allowSos) -> executeBatchDeviceConnection(activity, sourceUid, sourceName, targetIds, roles, allowGps, allowSos, onComplete),
            null
        );
    }

    private static void executeBatchDeviceConnection(
        BaseActivityJava activity,
        String sourceUid,
        String sourceName,
        List<String> targetIds,
        List<String> roles,
        boolean allowGps,
        boolean allowSos,
        Runnable onComplete
    ) {
        ConnectivityManager cm = (ConnectivityManager) activity.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo netInfo = (cm != null) ? cm.getActiveNetworkInfo() : null;
        if (netInfo == null || !netInfo.isConnected()) {
            AngelLoader.hide(activity);
            UiArchitect.showConfirmationDialog(
                activity,
                "📡 No Internet Connection Detected",
                "Batch Device Sharing requires an active internet connection.\n\nWould you like to switch to Offline P2P Gateway?",
                "Open P2P Gateway",
                "Cancel",
                () -> {
                    Intent p2pIntent = new Intent(activity, NetworkGatewayActivity.class);
                    p2pIntent.putExtra("SELECT_TAB", NetworkGatewayActivity.TAB_NEARBY_P2P);
                    activity.startActivity(p2pIntent);
                },
                null
            );
            return;
        }

        int permMask = (allowGps ? PrivacyEngine.PERM_GPS : 0x00) | (allowSos ? PrivacyEngine.PERM_SIREN : 0x00);
        DeviceRepository repo = DeviceRepository.getInstance(activity);
        String selfDevId = DeviceIdentityHelper.getOrGenerateAgentId(activity);
        String cleanSrc = FirebaseComm.sanitizeAgentId(sourceUid);
        String primaryRole = !roles.isEmpty() ? roles.get(0).replaceAll("[^a-zA-Z /]", "").trim() : "Member";
        if (primaryRole.isEmpty()) primaryRole = "Member";
        for (int i = 0; i < targetIds.size(); i++) {
            String cleanT = FirebaseComm.sanitizeAgentId(targetIds.get(i));
            String perDevRole = (i < roles.size() && roles.get(i) != null)
                ? roles.get(i).replaceAll("[^a-zA-Z /]", "").trim()
                : primaryRole;
            if (perDevRole.isEmpty()) perDevRole = primaryRole;
            repo.updateMemberPermissionsMask(cleanT, permMask);
            repo.upsertDeviceSharing("DSH_" + cleanSrc + "_" + cleanT, selfDevId, cleanSrc, cleanT, perDevRole, permMask, "REQUESTED", false);
        }

        String myGrp = RegistryManager.getEffectiveActiveGroup(activity);
        AngelLoader.show(activity);
        AngelLoader.setStatus(activity, "Connecting " + targetIds.size() + " devices with 24h sync...");

        PairingRepository.executeClosedLoopBatchDeviceSharing(
            activity,
            myGrp,
            cleanSrc,
            targetIds,
            roles,
            new PairingRepository.BatchDeviceSharingSyncCallback() {
                @Override
                public void onBatchDispatched(String syncSessionId, int totalDevices) {
                    activity.runOnUiThread(() -> AngelLoader.setStatus(activity, "Dispatched 24h sync to " + totalDevices + " devices... Awaiting ACKs..."));
                }

                @Override
                public void onBatchProgress(int syncedCount, int totalDevices) {
                    activity.runOnUiThread(() -> AngelLoader.setStatus(activity, "Synchronized " + syncedCount + " of " + totalDevices + " devices..."));
                }

                @Override
                public void onBatchComplete(int syncedCount, int totalDevices, long latencyMs) {
                    activity.runOnUiThread(() -> {
                        AngelLoader.hide(activity);
                        MasterDataSyncSentinel.notifyMasterDataChanged(activity, MasterDataSyncSentinel.CATEGORY_ROSTER, MasterDataSyncSentinel.TYPE_UPSERT, cleanSrc);
                        if (onComplete != null) onComplete.run();
                        String msg = "Successfully synchronized all " + syncedCount + " devices (" + latencyMs + "ms).";
                        UiArchitect.showSlideNotificationBanner(activity, "BATCH SHARING COMPLETE", msg, false, 4500, null, null);
                        Toast.makeText(activity, "✅ " + msg, Toast.LENGTH_LONG).show();
                    });
                }

                @Override
                public void onBatchTimeout(int syncedCount, int totalDevices, String diagnosticReason) {
                    activity.runOnUiThread(() -> {
                        AngelLoader.hide(activity);
                        MasterDataSyncSentinel.notifyMasterDataChanged(activity, MasterDataSyncSentinel.CATEGORY_ROSTER, MasterDataSyncSentinel.TYPE_UPSERT, cleanSrc);
                        if (onComplete != null) onComplete.run();
                        String msg = "Command delivered to Cloud SSOT. " + syncedCount + " of " + totalDevices + " confirmed; remaining queued for 24h sync.";
                        UiArchitect.showSlideNotificationBanner(activity, "BATCH SYNC QUEUED (24H)", msg, false, 5500, null, null);
                        Toast.makeText(activity, "⏳ " + syncedCount + "/" + totalDevices + " confirmed; offline devices queued for 24h sync", Toast.LENGTH_LONG).show();
                    });
                }

                @Override
                public void onBatchFailed(String errorMessage) {
                    activity.runOnUiThread(() -> {
                        AngelLoader.hide(activity);
                        UiArchitect.showValidationDialog(activity, "Batch Sync Failed", errorMessage, null);
                    });
                }
            },
            permMask
        );
    }

    /**
     * 👨‍👩‍👧 Unified SSOT Co-Parent / Co-Guardian Linkage (B6 fix).
     * Records into device_sharing table + MasterDataSyncSentinel alongside PairingRepository.linkCoParentToChild.
     */
    public static void linkCoParent(
        BaseActivityJava activity,
        String coParentId,
        String coParentName,
        String childUid,
        String childName,
        Runnable onDone
    ) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        String selfAgentId = DeviceIdentityHelper.getOrGenerateAgentId(activity);
        String myGrp = RegistryManager.getEffectiveActiveGroup(activity);
        String cleanCoParent = FirebaseComm.sanitizeAgentId(coParentId);
        String cleanChild = FirebaseComm.sanitizeAgentId(childUid);
        AngelLoader.show(activity);
        AngelLoader.setStatus(activity, "Linking Co-Parent to " + childName + "...");

        PairingRepository.linkCoParentToChild(
            myGrp,
            cleanCoParent,
            cleanChild,
            coParentName,
            childName,
            (success, errorMsg) -> {
                activity.runOnUiThread(() -> {
                    if (activity.isFinishing() || activity.isDestroyed()) return;
                    AngelLoader.hide(activity);
                    if (Boolean.TRUE.equals(success)) {
                        DeviceRepository repo = DeviceRepository.getInstance(activity);
                        repo.logCoGuardianPairing(cleanCoParent, cleanChild, selfAgentId);
                        String shareId = "DSH_" + cleanCoParent + "_" + cleanChild;
                        repo.upsertDeviceSharing(shareId, selfAgentId, cleanCoParent, cleanChild, "Co-Parent / Guardian", PrivacyEngine.PERM_GPS | PrivacyEngine.PERM_SIREN, "ACTIVE", true);
                        MasterDataSyncSentinel.notifyMasterDataChanged(activity, MasterDataSyncSentinel.CATEGORY_ROSTER, MasterDataSyncSentinel.TYPE_UPSERT, shareId);
                        UiArchitect.showSlideNotificationBanner(activity, "CO-GUARDIAN LINKED", coParentName + " is now linked as co-guardian for " + childName + "!", false, 4000, null, null);
                        Toast.makeText(activity, "✅ Co-Guardian relationship established for " + childName + "!", Toast.LENGTH_LONG).show();
                        if (onDone != null) onDone.run();
                    } else {
                        UiArchitect.showValidationDialog(activity, "Link Failed", "Unable to link co-parent: " + (errorMsg != null ? errorMsg : "Unknown error"), null);
                    }
                });
            }
        );
    }
}
