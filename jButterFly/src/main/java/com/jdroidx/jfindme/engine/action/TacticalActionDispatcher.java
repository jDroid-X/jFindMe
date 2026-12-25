package com.jdroidx.jfindme.engine.action;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import com.google.firebase.auth.FirebaseAuth;
import com.jdroidx.jfindme.R;
import com.jdroidx.jfindme.data.local.DatabaseHelper;
import com.jdroidx.jfindme.data.model.UserLocation;
import com.jdroidx.jfindme.data.remote.FirebaseComm;
import com.jdroidx.jfindme.ui.base.BaseActivityJava;
import com.jdroidx.jfindme.ui.base.SecurityDialogManager;
import com.jdroidx.jfindme.ui.base.UiArchitect;
import com.jdroidx.jfindme.ui.group.PersonDetailsActivity;
import com.jdroidx.jfindme.ui.management.GeofenceActivity;
import com.jdroidx.jfindme.ui.management.HistoryActivity;
import com.jdroidx.jfindme.ui.map.ButterflyPointDialog;
import com.jdroidx.jfindme.utils.AngelLoader;
import com.jdroidx.jfindme.utils.DeviceIdentityHelper;
import com.jdroidx.jfindme.utils.DevicePresentationResolver;
import com.jdroidx.jfindme.utils.RegistryManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 🎯 TacticalActionDispatcher (OOPS MVC Subsystem - Phase 2)
 *
 * Centralizes peer action sheets and operational intent dispatches across all activities
 * (MapActivity, FamilyFriendsActivity, PersonDetailsActivity, NetworkGatewayActivity).
 * Eliminates duplicate raw Intent declarations, ad-hoc dialogs, and inconsistent parameter bundles.
 *
 * Prime Directives:
 * - Anti-Null-Island coordinates validation before launching turn-by-turn navigation or copying.
 * - Centralized offline warning for acoustic siren triggers.
 * - Call-by-reference integration to keep memory footprint minimal.
 *
 * [Variables] uid, displayName, latitude, longitude, role, isOnline, batteryLevel
 * [Constants] OptionItem descriptors, URI schemes, Intent extra keys
 * [Dependencies] UiArchitect, FirebaseComm, RegistryManager, DatabaseHelper, DevicePresentationResolver
 * [Integration Points] MapActivity, FamilyFriendsActivity, PersonDetailsActivity, HistoryActivity, GeofenceActivity
 */
public class TacticalActionDispatcher {

    /**
     * Immutable data carrier representing an actionable target node.
     */
    public static class TacticalTarget {
        public final String uid;
        public final String displayName;
        public final double latitude;
        public final double longitude;
        public final String role;
        public final String roleFamily;
        public final String roleFriend;
        public final String roleTag;
        public final boolean isOnline;
        public final int batteryLevel;
        public final String avatarId;
        public final long lastSyncTs;
        public final String address;

        public TacticalTarget(String uid, String displayName, double latitude, double longitude,
                              String role, String roleFamily, String roleFriend, String roleTag,
                              boolean isOnline, int batteryLevel, String avatarId) {
            this(uid, displayName, latitude, longitude, role, roleFamily, roleFriend, roleTag, isOnline, batteryLevel, avatarId, 0L, "");
        }

        public TacticalTarget(String uid, String displayName, double latitude, double longitude,
                              String role, String roleFamily, String roleFriend, String roleTag,
                              boolean isOnline, int batteryLevel, String avatarId, long lastSyncTs, String address) {
            this.uid = uid != null ? uid : "";
            this.displayName = displayName != null ? displayName : "Unknown Device";
            this.latitude = latitude;
            this.longitude = longitude;
            this.role = role != null ? role : "Family Member";
            this.roleFamily = roleFamily != null ? roleFamily : "None";
            this.roleFriend = roleFriend != null ? roleFriend : "None";
            this.roleTag = roleTag != null ? roleTag : "";
            this.isOnline = isOnline;
            this.batteryLevel = batteryLevel;
            this.avatarId = avatarId != null ? avatarId : "butterfly";
            this.lastSyncTs = lastSyncTs;
            this.address = address != null ? address : "";
        }

        public static TacticalTarget fromUserLocation(Context context, UserLocation loc) {
            if (loc == null) return null;
            String uid = loc.getResolvedUserId();
            // [Variables] uid, name, role, roleTag, avatarId | [Constants] None | [Dependencies] DevicePresentationResolver | [Integration Points] MapActivity, FamilyFriendsActivity
            String name = DevicePresentationResolver.resolveDisplayName(context, uid, loc.getUserName());
            String role = DevicePresentationResolver.resolveRoleString(context, uid, loc);
            String roleTag = DevicePresentationResolver.resolveRoleTag(context, uid, loc);
            String avatarId = DevicePresentationResolver.resolveAvatarId(context, uid, loc.getAvatar_id());
            boolean online = (loc.getLatitude() != 0.0 || loc.getLongitude() != 0.0);
            return new TacticalTarget(
                uid,
                name,
                loc.getLatitude(),
                loc.getLongitude(),
                role,
                loc.getRole_family(),
                loc.getRole_friend(),
                roleTag,
                online,
                loc.getBatteryLevel(),
                avatarId,
                loc.getLongTimestamp(),
                loc.getAddress()
            );
        }

        public static TacticalTarget create(String uid, String name, double lat, double lng, String role, boolean isOnline) {
            return new TacticalTarget(uid, name, lat, lng, role, "None", "None", "", isOnline, 100, "butterfly");
        }
    }

    /**
     * Callback interface for operations requiring hosting activity delegation (e.g. Map tracking, custom wizards).
     */
    public interface ActionCallback {
        default void onFindLocationRequested(TacticalTarget target) {}
        default void onDeviceSharingRequested(TacticalTarget target) {}
        default void onButterflyPointRequested(TacticalTarget target) {}
        default void onUnlinkRequested(TacticalTarget target) {}
        default void onSelfActionRequested() {}
        default void onProfileRefreshed(TacticalTarget target) {}
    }

    /**
     * Displays the Master 11-Operation Tactical Target Action Sheet.
     */
    public static void showTacticalActionSheet(BaseActivityJava activity, TacticalTarget target, ActionCallback callback) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        if (target == null || target.uid.trim().isEmpty()) {
            UiArchitect.showValidationDialog(activity, "Target Identity Missing",
                "Cannot perform action: Target device identity is undefined or unacquired.", null);
            return;
        }

        String myUid = FirebaseAuth.getInstance().getUid();
        String myAgentId = DeviceIdentityHelper.getOrGenerateAgentId(activity);
        if (target.uid.equals(myUid) || target.uid.equalsIgnoreCase(myAgentId)) {
            if (callback != null) {
                callback.onSelfActionRequested();
            }
            return;
        }

        final int sirenDuration = RegistryManager.getSirenDurationSec(activity);

        // [Variables] targetGroups | [Constants] 3 Peer Context Clusters (Navigation, Safety, Manage) — Butterfly Sharing moved to Host
        // [Dependencies] UiArchitect.OptionGroup, UiArchitect.OptionItem
        // [Integration Points] MapActivity, FamilyFriendsActivity, NetworkGatewayActivity, PersonDetailsActivity
        // 🛡️ Gatekeeper: Check if current local device is a dependent child viewing a parent
        com.jdroidx.jfindme.data.repository.DeviceRepository devRepo = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(activity);
        boolean isCurrentDeviceChild = devRepo.isChildOrWard(activity, myAgentId);
        String tRole = target.role != null ? target.role : devRepo.getRoleForDevice(target.uid);
        boolean isTargetParentNode = devRepo.isGuardianOrParent(activity, target.uid, tRole);

        List<UiArchitect.OptionItem> manageItems = new ArrayList<>();
        manageItems.add(new UiArchitect.OptionItem("Device Sharing", "Connect this device with Family or Friends", android.R.drawable.ic_menu_share));
        manageItems.add(new UiArchitect.OptionItem("Member Details", "View dossier & roles", R.drawable.ic_user_profile));
        manageItems.add(new UiArchitect.OptionItem("Sync Profile", "Refresh avatar & cloud data", android.R.drawable.ic_popup_sync));
        if (!isCurrentDeviceChild || !isTargetParentNode) {
            manageItems.add(new UiArchitect.OptionItem("Unlink Device", "Remove from tracking network", android.R.drawable.ic_menu_delete));
        }

        UiArchitect.OptionGroup[] targetGroups = new UiArchitect.OptionGroup[]{
            new UiArchitect.OptionGroup("Navigation", new UiArchitect.OptionItem[]{
                new UiArchitect.OptionItem("Track Live", "Center & lock live camera", android.R.drawable.ic_menu_mylocation),
                new UiArchitect.OptionItem("Navigate", "Google Maps directions", android.R.drawable.ic_dialog_map),
                new UiArchitect.OptionItem("Meet Point", "Set Friends Meeting Point with target", R.drawable.ic_nav_map),
                new UiArchitect.OptionItem("History", "Timeline & telemetry logs", R.drawable.ic_location_history),
                new UiArchitect.OptionItem("Copy GPS", "Copy latitude & longitude", android.R.drawable.ic_menu_save)
            }),
            new UiArchitect.OptionGroup("Safety", new UiArchitect.OptionItem[]{
                new UiArchitect.OptionItem("Ring Device", "Trigger acoustic siren (" + sirenDuration + "s)", android.R.drawable.ic_lock_idle_alarm),
                new UiArchitect.OptionItem("Safe Zone", "Assign geofence perimeter", R.drawable.ic_safe_zone)
            }),
            new UiArchitect.OptionGroup("Manage", manageItems.toArray(new UiArchitect.OptionItem[0]))
        };

        String metadataLine = formatLastSyncMetadata(target.lastSyncTs, target.batteryLevel);
        UiArchitect.showGroupedOptionsDialog(
            activity,
            "🎯 " + target.displayName.toUpperCase() + target.roleTag,
            metadataLine,
            (metadataView, refreshButton) -> refreshTargetOnlineSnapshot(activity, target, metadataView, refreshButton, callback),
            targetGroups,
            (actIdx, actLabel) -> {
            String label = actLabel != null ? actLabel : "";
            if (label.contains("Track Live") || label.contains("Find Current Location")) {
                if (callback != null) {
                    callback.onFindLocationRequested(target);
                } else {
                    FirebaseComm.triggerRemoteLocateDevice(target.uid);
                    Toast.makeText(activity, "📍 Satellite ping dispatched to " + target.displayName, Toast.LENGTH_SHORT).show();
                }
            } else if (label.contains("Navigate") || label.contains("Turn-by-Turn Navigation")) {
                launchNavigation(activity, target.latitude, target.longitude, target.displayName);
            } else if (label.contains("History") || label.contains("Location History")) {
                launchHistory(activity, target.uid, target.displayName);
            } else if (label.contains("Copy GPS") || label.contains("Copy GPS Coordinates")) {
                copyCoordinatesToClipboard(activity, target.latitude, target.longitude, target.displayName);
            } else if (label.contains("Ring Device") || label.contains("Acoustic Siren")) {
                triggerAcousticSiren(activity, target.uid, target.displayName, target.isOnline);
            } else if (label.contains("Safe Zone")) {
                launchSafeZone(activity, target.uid, target.displayName, target.latitude, target.longitude);
            } else if (label.contains("Meet Point") || label.contains("Butterfly Point")) {
                if (callback != null) {
                    callback.onButterflyPointRequested(target);
                } else if (activity instanceof com.jdroidx.jfindme.ui.map.MapActivity) {
                    ButterflyPointDialog.showForTarget((com.jdroidx.jfindme.ui.map.MapActivity) activity, target.uid, target.displayName, target.latitude, target.longitude);
                } else {
                    launchMapPanel(activity, "BUTTERFLY_POINT", target);
                }
            } else if (label.contains("Share Device") || label.contains("Device Sharing") || label.contains("Connect")) {
                if (callback != null) {
                    callback.onDeviceSharingRequested(target);
                } else {
                    launchMapPanel(activity, "DEVICE_SHARING", target);
                }
            } else if (label.contains("Member Details") || label.contains("Member Details & Roles")) {
                launchDossierDetails(activity, target.uid, target.displayName, target.role, target.roleFamily, target.roleFriend);
            } else if (label.contains("Sync Profile") || label.contains("Refresh Latest Profile")) {
                refreshTargetProfile(activity, target.uid, target.displayName, () -> {
                    if (callback != null) callback.onProfileRefreshed(target);
                });
            } else if (label.contains("Unlink Device") || label.contains("Unlink / Remove Device")) {
                if (callback != null) {
                    callback.onUnlinkRequested(target);
                } else {
                    String activeGroup = RegistryManager.getActiveGroup(activity);
                    SecurityDialogManager.showUnlinkDeviceDialog(activity, target.uid, target.displayName, activeGroup, null);
                }
            }
        });
    }

    /**
     * 🧭 Launches Turn-by-Turn GPS Navigation with Anti-Null-Island guard.
     */
    public static void launchNavigation(Context context, double lat, double lng, String targetName) {
        if (context == null) return;
        if (Math.abs(lat) < 0.001 && Math.abs(lng) < 0.001) {
            Toast.makeText(context, "⚠️ Target " + targetName + " has no valid GPS fix.", Toast.LENGTH_LONG).show();
            return;
        }

        try {
            Uri navUri = Uri.parse("google.navigation:q=" + lat + "," + lng);
            Intent navIntent = new Intent(Intent.ACTION_VIEW, navUri);
            navIntent.setPackage("com.google.android.apps.maps");
            if (navIntent.resolveActivity(context.getPackageManager()) != null) {
                context.startActivity(navIntent);
            } else {
                Uri geoUri = Uri.parse("geo:" + lat + "," + lng + "?q=" + lat + "," + lng + "(" + Uri.encode(targetName) + ")");
                Intent geoIntent = new Intent(Intent.ACTION_VIEW, geoUri);
                context.startActivity(geoIntent);
            }
        } catch (Exception e) {
            try {
                Uri webUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=" + lat + "," + lng);
                context.startActivity(new Intent(Intent.ACTION_VIEW, webUri));
            } catch (Exception ex) {
                Toast.makeText(context, "Could not open map navigation.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    /**
     * ⏱️ Launches Location History Activity for target.
     */
    public static void launchHistory(Context context, String targetUid, String targetName) {
        if (context == null || targetUid == null) return;
        // [Variables] cleanName: String | [Constants] None | [Dependencies] DevicePresentationResolver | [Integration Points] HistoryActivity
        String cleanName = targetName != null ? targetName.replaceAll("(?i)\\s*[\\[\\(]LINKED.*[\\]\\)]", "").trim() : "";
        Intent intent = new Intent(context, HistoryActivity.class);
        intent.putExtra("target_uid", targetUid);
        intent.putExtra("TARGET_UID", targetUid);
        intent.putExtra("target_name", cleanName);
        intent.putExtra("TARGET_NAME", cleanName);
        context.startActivity(intent);
    }

    /**
     * 🛡️ Launches Geofence Configuration for target.
     */
    public static void launchSafeZone(Context context, String targetUid, String targetName, double lat, double lng) {
        if (context == null || targetUid == null) return;
        Intent intent = new Intent(context, GeofenceActivity.class);
        intent.putExtra("target_uid", targetUid);
        intent.putExtra("TARGET_UID", targetUid);
        intent.putExtra("target_name", targetName);
        intent.putExtra("TARGET_NAME", targetName);
        intent.putExtra("TARGET_LAT", lat);
        intent.putExtra("TARGET_LNG", lng);
        context.startActivity(intent);
    }

    /**
     * 👤 Launches Member Dossier & Details for target.
     */
    public static void launchDossierDetails(Context context, String targetUid, String targetName,
                                            String role, String roleFamily, String roleFriend) {
        if (context == null || targetUid == null) return;
        Intent intent = new Intent(context, PersonDetailsActivity.class);
        intent.putExtra("TARGET_UID", targetUid);
        intent.putExtra("target_uid", targetUid);
        intent.putExtra("TARGET_NAME", targetName);
        intent.putExtra("target_name", targetName);
        intent.putExtra("TARGET_ROLE_FAMILY", roleFamily);
        intent.putExtra("TARGET_ROLE_FRIEND", roleFriend);
        intent.putExtra("TARGET_ROLE", role);
        intent.putExtra("target_role", role);
        context.startActivity(intent);
    }

    /**
     * 🔊 Triggers Acoustic Siren with Offline Warning and Audio Pipeline Feedback.
     */
    public static void triggerAcousticSiren(BaseActivityJava activity, String targetUid, String targetName, boolean isOnline) {
        if (activity == null || targetUid == null) return;
        if (!isOnline) {
            Toast.makeText(activity, "⚠️ " + targetName + " is offline. Siren command queued via push gateway.", Toast.LENGTH_LONG).show();
        }
        int sirenDuration = RegistryManager.getSirenDurationSec(activity);
        FirebaseComm.triggerRemoteRingDevice(targetUid, sirenDuration);
        UiArchitect.showSlideNotificationBanner(activity, "Acoustic Siren Dispatched",
            sirenDuration + "-second emergency siren sent to " + targetName + ".", false, 4000, null, null);
        Toast.makeText(activity, "🔊 Emergency siren triggered (" + sirenDuration + "s)", Toast.LENGTH_SHORT).show();
    }

    /**
     * 📋 Copies GPS coordinates to clipboard with Anti-Null-Island guard.
     */
    public static void copyCoordinatesToClipboard(Context context, double lat, double lng, String targetName) {
        if (context == null) return;
        if (Math.abs(lat) < 0.001 && Math.abs(lng) < 0.001) {
            Toast.makeText(context, "⚠️ Target " + targetName + " has no acquired GPS coordinates.", Toast.LENGTH_LONG).show();
            return;
        }

        ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            String coordStr = String.format(Locale.US, "%.6f, %.6f", lat, lng);
            cm.setPrimaryClip(ClipData.newPlainText("Coordinates", coordStr));
            Toast.makeText(context, "📋 Coordinates Copied: " + coordStr, Toast.LENGTH_SHORT).show();
        }
    }

    /** Formats the Last Sync date/time & battery metadata line for the avatar action sheet header. */
    public static String formatLastSyncMetadata(long lastSyncTs, int batteryLevel) {
        String syncText;
        if (lastSyncTs > 0L) {
            syncText = new java.text.SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.getDefault())
                .format(new java.util.Date(lastSyncTs));
        } else {
            syncText = "Unavailable";
        }
        String batText = batteryLevel >= 0 ? ("  •  🔋 " + batteryLevel + "%") : "";
        return "🕒 Last Sync: " + syncText + batText;
    }

    /**
     * 🔄 Fetches the latest online live location, battery, timestamp, and profile metadata from Firebase RTDB,
     * updates local SQLite + LocationRepository SSOT, updates the open sheet metadata, and triggers callback refresh.
     */
    public static void refreshTargetOnlineSnapshot(
        BaseActivityJava activity,
        TacticalTarget target,
        android.widget.TextView metadataView,
        android.widget.ImageView refreshButton,
        ActionCallback callback
    ) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed() || target == null) return;
        String cleanUid = DeviceIdentityHelper.toCanonicalAgentId(target.uid);
        if (cleanUid.isEmpty()) cleanUid = FirebaseComm.sanitizePathKey(target.uid);
        final String resolvedKey = cleanUid;

        if (refreshButton != null) {
            refreshButton.setEnabled(false);
            refreshButton.animate().rotationBy(360f).setDuration(600).start();
        }
        if (metadataView != null) {
            metadataView.setText("🔄 Checking latest online data...");
        }

        FirebaseComm.getDeviceRef(resolvedKey).get().addOnSuccessListener(snapshot -> {
            if (refreshButton != null) refreshButton.setEnabled(true);
            if (activity.isFinishing() || activity.isDestroyed()) return;

            if (!snapshot.exists()) {
                if (metadataView != null) {
                    metadataView.setText(formatLastSyncMetadata(target.lastSyncTs, target.batteryLevel));
                }
                Toast.makeText(activity, "No online snapshot found for " + target.displayName, Toast.LENGTH_SHORT).show();
                return;
            }

            com.google.firebase.database.DataSnapshot liveSnap = snapshot.child("device").child("live");
            if (!liveSnap.exists()) liveSnap = snapshot.child("live");

            Double latObj = liveSnap.child("latitude").getValue(Double.class);
            Double lngObj = liveSnap.child("longitude").getValue(Double.class);
            double newLat = latObj != null ? latObj : target.latitude;
            double newLng = lngObj != null ? lngObj : target.longitude;

            Long batLong = FirebaseComm.safeLong(liveSnap.child("battery").getValue());
            int newBattery = batLong != null ? batLong.intValue() : target.batteryLevel;

            Long tsVal = FirebaseComm.safeLong(liveSnap.child("timestamp").getValue());
            if (tsVal == null || tsVal <= 0L) tsVal = FirebaseComm.safeLong(liveSnap.child("updated_at").getValue());
            long newTs = (tsVal != null && tsVal > 0L) ? tsVal : target.lastSyncTs;

            String newAddress = liveSnap.child("address").getValue(String.class);
            if (newAddress == null) newAddress = target.address;

            com.google.firebase.database.DataSnapshot profileSnap = snapshot.child("Profile");
            if (!profileSnap.exists()) profileSnap = snapshot.child("Identity");
            String cloudName = profileSnap.child("name").getValue(String.class);
            if (cloudName == null || cloudName.isEmpty()) cloudName = profileSnap.child("full_name").getValue(String.class);
            if (cloudName == null || cloudName.isEmpty()) cloudName = profileSnap.child("userName").getValue(String.class);
            String cloudAvatar = profileSnap.child("avatar_id").getValue(String.class);

            DatabaseHelper localDb = DatabaseHelper.getInstance(activity);
            if (cloudName != null && !cloudName.isEmpty()) {
                localDb.updateDeviceIdentityAndAvatar(resolvedKey, cloudName, cloudAvatar);
            }

            if (newLat != 0.0 || newLng != 0.0) {
                UserLocation freshLoc = new UserLocation(resolvedKey, newLat, newLng);
                freshLoc.setTimestamp(newTs > 0L ? newTs : System.currentTimeMillis());
                freshLoc.setBatteryLevel(newBattery);
                freshLoc.setUserName(cloudName != null && !cloudName.isEmpty() ? cloudName : target.displayName);
                freshLoc.setAvatar_id(cloudAvatar != null && !cloudAvatar.isEmpty() ? cloudAvatar : target.avatarId);
                com.jdroidx.jfindme.data.repository.LocationRepository.getInstance(activity)
                    .processIncomingLocation(resolvedKey, freshLoc, true);
            }

            if (metadataView != null) {
                metadataView.setText(formatLastSyncMetadata(newTs, newBattery));
            }

            TacticalTarget updatedTarget = new TacticalTarget(
                resolvedKey,
                (cloudName != null && !cloudName.isEmpty()) ? cloudName : target.displayName,
                newLat,
                newLng,
                target.role,
                target.roleFamily,
                target.roleFriend,
                target.roleTag,
                (newLat != 0.0 || newLng != 0.0),
                newBattery,
                (cloudAvatar != null && !cloudAvatar.isEmpty()) ? cloudAvatar : target.avatarId,
                newTs,
                newAddress
            );
            if (callback != null) {
                callback.onProfileRefreshed(updatedTarget);
            }

            String toastMsg = (newTs > target.lastSyncTs)
                ? "✅ Updated latest online data for " + updatedTarget.displayName
                : "ℹ️ Checked online — up to date (" + updatedTarget.displayName + ")";
            Toast.makeText(activity, toastMsg, Toast.LENGTH_SHORT).show();
        }).addOnFailureListener(e -> {
            if (refreshButton != null) refreshButton.setEnabled(true);
            if (metadataView != null) {
                metadataView.setText(formatLastSyncMetadata(target.lastSyncTs, target.batteryLevel));
            }
            Toast.makeText(activity, "Online refresh failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        });
    }

    /**
     * 🔄 Fetches latest profile dossier from Cloud SSOT and updates local SQLite.
     */
    public static void refreshTargetProfile(BaseActivityJava activity, String targetUid, String targetName, Runnable onComplete) {
        if (activity == null || targetUid == null) return;
        AngelLoader.show(activity);
        AngelLoader.setStatus(activity, "Fetching latest Cloud Profile for " + targetName + "...");

        FirebaseComm.getProfileRef(targetUid).get().addOnSuccessListener(snapshot -> {
            AngelLoader.hide(activity);
            if (snapshot.exists()) {
                String cloudName = snapshot.child("name").getValue(String.class);
                if (cloudName == null || cloudName.isEmpty()) cloudName = snapshot.child("full_name").getValue(String.class);
                if (cloudName == null || cloudName.isEmpty()) cloudName = snapshot.child("userName").getValue(String.class);
                String cloudAvatar = snapshot.child("avatar_id").getValue(String.class);

                DatabaseHelper localDb = DatabaseHelper.getInstance(activity);
                if (cloudName != null && !cloudName.isEmpty()) {
                    localDb.updateDeviceIdentityAndAvatar(targetUid, cloudName, cloudAvatar);
                }

                UiArchitect.showSlideNotificationBanner(activity, "PROFILE RE-SYNCED",
                    "Refreshed latest dossier for " + (cloudName != null ? cloudName : targetName) + " from Cloud SSOT.",
                    false, 3500, null, null);
                Toast.makeText(activity, "✅ Latest profile data re-synchronized!", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(activity, "No remote profile found for " + targetName, Toast.LENGTH_SHORT).show();
            }
            if (onComplete != null) {
                onComplete.run();
            }
        }).addOnFailureListener(e -> {
            AngelLoader.hide(activity);
            Toast.makeText(activity, "Failed to refresh profile: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        });
    }

    /**
     * 🦋 Cross-Screen Map Panel Deep-Link Router (OOPS MVC SSOT):
     * Launches MapActivity and opens the requested Butterfly Sharing panel (BUTTERFLY_POINT / DEVICE_SHARING / RADAR)
     * with full target context so non-Map activities never silently fail.
     * [Variables] intent: Intent | [Constants] LAUNCH_PANEL, TARGET_UID, TARGET_NAME, TARGET_LAT, TARGET_LNG | [Dependencies] MapActivity | [Integration Points] FamilyFriendsActivity, PersonDetailsActivity, NetworkGatewayActivity
     */
    public static void launchMapPanel(Context context, String panelName, TacticalTarget target) {
        if (context == null || panelName == null) return;
        Intent intent = new Intent(context, com.jdroidx.jfindme.ui.map.MapActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("LAUNCH_PANEL", panelName);
        if (target != null) {
            intent.putExtra("TARGET_UID", target.uid);
            intent.putExtra("target_uid", target.uid);
            intent.putExtra("TARGET_NAME", target.displayName);
            intent.putExtra("target_name", target.displayName);
            intent.putExtra("TARGET_LAT", target.latitude);
            intent.putExtra("TARGET_LNG", target.longitude);
        }
        context.startActivity(intent);
    }
}
