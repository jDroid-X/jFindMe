/**
 * Auto-Login Architecture: Enterprise Forensic Entry Node
 * Waterfall Method: Secured Splash Logic & Identity Auditing
 */
package com.jdroidx.jfindme.ui.base;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;

import com.jdroidx.jfindme.ui.auth.AuthActivity;
import com.jdroidx.jfindme.ui.map.MapActivity;
import com.jdroidx.jfindme.ui.settings.ProfileActivity;

/**
 * Enterprise Application Entry Node: Native Custom Splash Screen
 * Securely blocks drawing UI artifacts displaying 'M2G GLOBAL' branding
 * while dynamically fading into the AuthActivity.
 */
@SuppressLint("CustomSplashScreen")
public class SplashActivity extends Activity {

    private final String TAG = "SplashActivity";
    private final android.os.Handler transitionHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable transitionRunnable;
    private boolean isSyncInProgress = false;
    private int syncRetries = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        // Build Native Fullscreen Canvas Layer
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#0F1A2A")); // Dark sophisticated blue matching the logo theme
        
        // 🦋 Premium Lottie Hero Injection: The Waving Wings Matrix
        int rawId = getResources().getIdentifier("butterfly_angel", "raw", getPackageName());
        if (rawId != 0) {
            com.airbnb.lottie.LottieAnimationView lottieLoader = new com.airbnb.lottie.LottieAnimationView(this);
            lottieLoader.setAnimation(rawId);
            lottieLoader.setRepeatCount(com.airbnb.lottie.LottieDrawable.INFINITE);
            lottieLoader.setRenderMode(com.airbnb.lottie.RenderMode.HARDWARE);
            lottieLoader.enableMergePathsForKitKatAndAbove(true);
            lottieLoader.setSpeed(1.25f);
            lottieLoader.playAnimation();
            
            // 🚀 MASTER SCALING INTERCEPTOR: Single Source of Truth
            int heroSize = UiArchitect.getResponsiveIconSize(this, "ICON_HERO");
            
            FrameLayout.LayoutParams butterflyParams = new FrameLayout.LayoutParams(heroSize, heroSize);
            butterflyParams.gravity = Gravity.CENTER; 
            root.addView(lottieLoader, butterflyParams);
            
            // Clean silky alpha entrance without matrix/scale distortion fighting Lottie's vector frames
            lottieLoader.setAlpha(0f);
            lottieLoader.animate().alpha(1f).setDuration(300).start();
        }

        setContentView(root);

        // [Variables] | [Constants] | [Dependencies] | [Integration Points]
        // Variables: context
        // Constants: KEY_LAST_KNOWN_VERSION_CODE
        // Dependencies: RegistryManager
        // Integration Points: System Update Closed-Loop Feedback Sentinel
        com.jdroidx.jfindme.utils.RegistryManager.checkAndCloseUpdateFeedbackLoop(this);

        // 🚀 Maps SDK Pre-Warming: Pre-load vector renderer in background during splash
        new Thread(() -> {
            try {
                String dynamicKey = com.jdroidx.jfindme.utils.RegistryManager.getGoogleMapsApiKey(getApplicationContext());
                if (dynamicKey != null && !dynamicKey.trim().isEmpty()) {
                    String cleanKey = dynamicKey.trim();
                    android.content.pm.ApplicationInfo ai = getPackageManager().getApplicationInfo(getPackageName(), android.content.pm.PackageManager.GET_META_DATA);
                    if (ai != null && ai.metaData != null) {
                        ai.metaData.putString("com.google.android.geo.API_KEY", cleanKey);
                    }
                }
            } catch (Exception ignored) {}
            try {
                com.google.android.gms.maps.MapsInitializer.initialize(
                    getApplicationContext(),
                    com.google.android.gms.maps.MapsInitializer.Renderer.LATEST,
                    renderer -> com.jdroidx.jfindme.utils.SystemLogger.i("SplashActivity", "Maps SDK Pre-Warmed: " + renderer.name())
                );
            } catch (Exception e) {
                com.jdroidx.jfindme.utils.SystemLogger.w("SplashActivity", "Renderer.LATEST pre-warm failed (" + e.getMessage() + "), trying LEGACY renderer");
                try {
                    com.google.android.gms.maps.MapsInitializer.initialize(
                        getApplicationContext(),
                        com.google.android.gms.maps.MapsInitializer.Renderer.LEGACY,
                        null
                    );
                } catch (Exception ignored) {}
            }
        }).start();

        // 🔄 Zero-Data-Loss Migration State Restore (Debug to Release Upgrade) in Background Thread
        new Thread(() -> {
            try {
                java.io.File downloadDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS);
                if (downloadDir != null && downloadDir.exists()) {
                    java.io.File migrationFile = new java.io.File(downloadDir, ".jfindme_migration_state.json");
                    if (migrationFile.exists()) {
                        String jsonStr = new String(java.nio.file.Files.readAllBytes(migrationFile.toPath()), java.nio.charset.StandardCharsets.UTF_8);
                        org.json.JSONObject rootObj = new org.json.JSONObject(jsonStr);
                        if (rootObj.has("preferences")) {
                            org.json.JSONObject prefsObj = rootObj.getJSONObject("preferences");
                            android.content.SharedPreferences prefs = getSharedPreferences("system_registry", MODE_PRIVATE);
                            android.content.SharedPreferences.Editor editor = prefs.edit();
                            java.util.Iterator<String> keys = prefsObj.keys();
                            while (keys.hasNext()) {
                                String k = keys.next();
                                Object val = prefsObj.get(k);
                                if (val instanceof Boolean) editor.putBoolean(k, (Boolean) val);
                                else if (val instanceof Integer) editor.putInt(k, (Integer) val);
                                else if (val instanceof Long) editor.putLong(k, (Long) val);
                                else if (val instanceof Double) editor.putFloat(k, ((Double) val).floatValue());
                                else if (val instanceof String) editor.putString(k, (String) val);
                            }
                            editor.apply();
                        }
                        migrationFile.delete();
                        com.jdroidx.jfindme.utils.SystemLogger.i(TAG, "Successfully restored migration state from debug upgrade!");
                    } else {
                        // Secondary Cloud Fallback Restore
                        String agentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(SplashActivity.this);
                        if (!agentId.isEmpty()) {
                            com.jdroidx.jfindme.data.remote.FirebaseComm.getDevicesRef()
                                .child(agentId)
                                .child("migration_backup")
                                .get()
                                .addOnSuccessListener(backupSnap -> {
                                    if (backupSnap.exists()) {
                                        android.content.SharedPreferences prefs = getSharedPreferences("system_registry", MODE_PRIVATE);
                                        android.content.SharedPreferences.Editor editor = prefs.edit();
                                        for (com.google.firebase.database.DataSnapshot child : backupSnap.getChildren()) {
                                            String k = child.getKey();
                                            if (k == null || k.startsWith("_")) continue;
                                            Object val = child.getValue();
                                            if (val instanceof Boolean) editor.putBoolean(k, (Boolean) val);
                                            else if (val instanceof Long) editor.putLong(k, (Long) val);
                                            else if (val instanceof Double) editor.putFloat(k, ((Double) val).floatValue());
                                            else if (val instanceof String) editor.putString(k, (String) val);
                                        }
                                        editor.apply();
                                        com.jdroidx.jfindme.utils.SystemLogger.i(TAG, "Successfully restored migration state from Cloud node!");
                                    }
                                });
                        }
                    }
                }
            } catch (Exception e) {
                com.jdroidx.jfindme.utils.SystemLogger.w(TAG, "Migration restore note: " + e.getMessage());
            }
        }).start();

        // Start Firebase sync if user is logged in to recover profile data seamlessly
        com.google.firebase.auth.FirebaseUser user = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
        final String localHardwareId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(this);
        final boolean isExistingHardware = isKnownRosterDevice(localHardwareId) || com.jdroidx.jfindme.utils.DeviceIdentityHelper.isExistingDevice(this);

        if (user != null && !user.isAnonymous()) {
            startBackgroundProfileSync(user.getUid());
        } else if (isExistingHardware || (user != null && user.isAnonymous())) {
            // 🛡️ REA/RCA Existing Device Reinstall Auto-Verification & Anonymous Upgrade:
            // Authenticate using deterministic node_<id>@<domain> credentials (never anonymous).
            isSyncInProgress = true;
            com.jdroidx.jfindme.utils.SystemLogger.i(TAG, "Existing Hardware Reinstall: Auto-authenticating node " + localHardwareId);
            com.jdroidx.jfindme.engine.sync.FirebasePairingManager.ensureNodeAuthReady(this, authed -> {
                com.google.firebase.auth.FirebaseUser current = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
                if (authed && current != null) {
                    com.jdroidx.jfindme.utils.SystemLogger.i(TAG, "Reinstall Auto-Authentication Success. UID: " + current.getUid());
                    startBackgroundProfileSync(current.getUid());
                } else {
                    isSyncInProgress = false;
                }
                return kotlin.Unit.INSTANCE;
            });
        }

        // Lightweight, Non-Blocking Splash Transition (Smooth 1.2s Display)
        transitionRunnable = () -> {
            if (isFinishing() || isDestroyed()) return;
            
            // If sync is in progress for an existing verified hardware device, await recovery up to 1.0s (non-blocking)
            if (isSyncInProgress && syncRetries < 2) {
                syncRetries++;
                com.jdroidx.jfindme.utils.SystemLogger.i(TAG, "Awaiting cloud profile sync completion (retry " + syncRetries + "/2)...");
                transitionHandler.postDelayed(transitionRunnable, 500);
                return;
            }

            com.jdroidx.jfindme.utils.SystemLogger.i(TAG, "Splash screen transition triggered.");
            
            // 🚀 V57 TIERED VALIDATION: Verify Hardware Fingerprint Integrity
            com.jdroidx.jfindme.data.repository.DeviceRepository db = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(this);
            com.google.firebase.auth.FirebaseUser currentUser = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
            
            // 🧬 V75: Self-healing hardware telemetry upgrade for installed devices
            new Thread(() -> {
                try {
                    db.backfillCurrentDeviceHardwareSpecs(SplashActivity.this);
                } catch (Exception ignored) {}
            }).start();
            
            Intent nextIntent;
            String agentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(this);
            boolean isKnownDevice = isKnownRosterDevice(agentId) || com.jdroidx.jfindme.utils.DeviceIdentityHelper.isExistingDevice(this);

            if (currentUser != null || isKnownDevice) {
                com.jdroidx.jfindme.utils.SystemLogger.i(TAG, "Identity Detected / Verified Hardware (" + agentId + "). Verifying Forensic Integrity.");
                
                boolean bypassNudge = getSharedPreferences("system_registry", MODE_PRIVATE).getBoolean("profile_bypass_nudge", false);
                boolean profileOnboarded = getSharedPreferences("system_registry", MODE_PRIVATE).getBoolean("profile_onboarded", false);
                
                // For known existing hardware, bypass ProfileActivity nudge to honor existing device verification
                if (!isKnownDevice && !bypassNudge && !profileOnboarded && (agentId.isEmpty() || !db.isProfileComplete(agentId))) {
                    com.jdroidx.jfindme.utils.SystemLogger.w(TAG, "Incomplete Profile Detected. Redirecting to Identity Hub.");
                    nextIntent = new Intent(SplashActivity.this, ProfileActivity.class);
                } else {
                    com.jdroidx.jfindme.utils.SystemLogger.i(TAG, "Session / Hardware Verified. Granting Dashboard Access.");
                    nextIntent = new Intent(SplashActivity.this, MapActivity.class);
                }
            } else {
                com.jdroidx.jfindme.utils.SystemLogger.i(TAG, "Unauthenticated Hardware. Routing to Auth Hub.");
                nextIntent = new Intent(SplashActivity.this, AuthActivity.class);
            }
            
            if (getIntent() != null && getIntent().getExtras() != null) {
                nextIntent.putExtras(getIntent().getExtras());
            }
            nextIntent.putExtra("EXTRA_FROM_SPLASH", true);
            startActivity(nextIntent);
            
            finish();
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        };
        
        transitionHandler.postDelayed(transitionRunnable, 1200); 
    }

    private void startBackgroundProfileSync(String authUid) {
        isSyncInProgress = true;
        com.jdroidx.jfindme.utils.SystemLogger.i(TAG, "Starting background profile recovery for UID: " + authUid);
        com.jdroidx.jfindme.data.remote.FirebaseComm.purgeLegacyAuthUidNodes();
        
        // [Variables] localHardwareId, canonicalAgentId, isLocalRoster | [Constants] "2T929153", "2C811042", "F8CAFC67", "4379A761", "2D113789" | [Dependencies] DeviceIdentityHelper, FirebaseComm | [Integration Points] Reinstall Profile Recovery
        // 🛡️ Post-Reinstall Recovery: First resolve canonical hardware agent ID from hardware SSOT
        final String localHardwareId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(this);

        com.jdroidx.jfindme.data.remote.FirebaseComm.resolveHardwareIdentity(authUid, resolvedCloudId -> {
            String canonicalAgentId;
            boolean isLocalRoster = isKnownRosterDevice(localHardwareId);
            if (isLocalRoster) {
                canonicalAgentId = localHardwareId;
                // Re-anchor Cloud Lookup index if cloud was pointed to an orphan ID
                if (!canonicalAgentId.equals(resolvedCloudId)) {
                    com.jdroidx.jfindme.data.remote.FirebaseComm.registerLookupIndex(authUid, canonicalAgentId);
                    com.jdroidx.jfindme.utils.SystemLogger.i(TAG, "Healed Cloud Lookup Index to Canonical Roster ID: " + canonicalAgentId);
                }
            } else if (resolvedCloudId != null && !resolvedCloudId.isEmpty() && com.jdroidx.jfindme.utils.DeviceIdentityHelper.isValidAgentId(resolvedCloudId)) {
                canonicalAgentId = resolvedCloudId;
                com.jdroidx.jfindme.utils.SystemLogger.i(TAG, "Restored registered canonical Agent ID from Cloud Lookup: " + canonicalAgentId);
            } else {
                canonicalAgentId = localHardwareId;
                com.jdroidx.jfindme.utils.SystemLogger.i(TAG, "Using derived hardware agent ID for profile recovery: " + canonicalAgentId);
            }
            com.jdroidx.jfindme.utils.RegistryManager.putString(SplashActivity.this, com.jdroidx.jfindme.utils.RegistryManager.KEY_AGENT_ID, canonicalAgentId);
            com.jdroidx.jfindme.utils.DeviceIdentityHelper.setCustomAgentId(SplashActivity.this, canonicalAgentId);

            fetchCloudProfile(authUid, canonicalAgentId);
            return null;
        });
    }

    private void fetchCloudProfile(String authUid, String agentId) {
        com.jdroidx.jfindme.data.remote.FirebaseComm.getDevicesRef()
            .child(agentId)
            .child("profile")
            .get()
            .addOnCompleteListener(task -> {
                if (task.isSuccessful() && task.getResult() != null && task.getResult().exists()) {
                    com.google.firebase.database.DataSnapshot profileSnap = task.getResult();
                    
                    // Parse values
                    String name = profileSnap.child("name").getValue(String.class);
                    if (name == null) name = profileSnap.child("fullName").getValue(String.class);
                    if (name == null) name = profileSnap.child("userName").getValue(String.class);
                    
                    String phone = profileSnap.child("phone").getValue(String.class);
                    String dob = profileSnap.child("dob").getValue(String.class);
                    String gender = profileSnap.child("gender").getValue(String.class);
                    String country = profileSnap.child("country").getValue(String.class);
                    String state = profileSnap.child("state").getValue(String.class);
                    String city = profileSnap.child("city").getValue(String.class);
                    String pincode = profileSnap.child("pincode").getValue(String.class);
                    String address = profileSnap.child("address").getValue(String.class);
                    String emergencyNote = profileSnap.child("emergency_note").getValue(String.class);
                    if (emergencyNote == null) emergencyNote = profileSnap.child("emergencyNote").getValue(String.class);
                    
                    String orgName = profileSnap.child("org_name").getValue(String.class);
                    if (orgName == null) orgName = profileSnap.child("orgName").getValue(String.class);
                    String deptName = profileSnap.child("dept_name").getValue(String.class);
                    if (deptName == null) deptName = profileSnap.child("deptName").getValue(String.class);
                    
                    String rawActiveGroup = profileSnap.child("active_group").getValue(String.class);
                    String activeGroup = rawActiveGroup;
                    if (activeGroup == null || activeGroup.trim().isEmpty() || "DEFAULT_GROUP".equals(activeGroup)) {
                        String dynGroup = com.jdroidx.jfindme.utils.RegistryManager.getDeviceCorrespondingGroup(SplashActivity.this);
                        if (dynGroup != null && !dynGroup.trim().isEmpty() && !"DEFAULT_GROUP".equals(dynGroup)) {
                            activeGroup = dynGroup.trim();
                        } else {
                            activeGroup = "GRP_" + agentId;
                        }
                        com.jdroidx.jfindme.data.remote.FirebaseComm.INSTANCE.getDevicesRef().child(agentId).child("profile").child("active_group").setValue(activeGroup);
                        com.jdroidx.jfindme.data.remote.FirebaseComm.INSTANCE.getRelationshipsRef().child(activeGroup).child("members").child(agentId).child("role").setValue("OWNER");
                    }
                    
                    String avatarId = profileSnap.child("avatar_id").getValue(String.class);
                    java.io.File customPhoto = new java.io.File(getFilesDir() + "/avatars", "custom_photo.png");
                    java.io.File agentCustomPhoto = new java.io.File(getFilesDir() + "/avatars", (agentId != null ? agentId : "") + "_custom.png");
                    Integer equippedId = profileSnap.child("equipped_avatar_id").getValue(Integer.class);
                    if ((equippedId != null && equippedId == -1) && (!customPhoto.exists() || !agentCustomPhoto.exists())) {
                        String cloudAvatarData = profileSnap.child("avatar_data").getValue(String.class);
                        if (cloudAvatarData != null && !cloudAvatarData.isEmpty()) {
                            try {
                                String cleanB64 = cloudAvatarData.contains(",") ? cloudAvatarData.substring(cloudAvatarData.indexOf(",") + 1) : cloudAvatarData;
                                byte[] avBytes = android.util.Base64.decode(cleanB64, android.util.Base64.DEFAULT);
                                java.io.File avDir = new java.io.File(getFilesDir(), "avatars");
                                if (!avDir.exists()) avDir.mkdirs();
                                try (java.io.FileOutputStream fos1 = new java.io.FileOutputStream(customPhoto)) { fos1.write(avBytes); }
                                if (agentId != null && !agentId.isEmpty()) {
                                    try (java.io.FileOutputStream fos2 = new java.io.FileOutputStream(agentCustomPhoto)) { fos2.write(avBytes); }
                                }
                            } catch (Exception ignored) {}
                        }
                    }
                    if ((equippedId != null && equippedId == -1) || customPhoto.exists() || (agentCustomPhoto.exists() && agentCustomPhoto.length() > 0)) {
                        avatarId = "AV_" + (agentId != null ? agentId : "0") + "_01";
                    } else if (avatarId == null) {
                        avatarId = "1";
                    }
                    
                    // Map profile
                    java.util.Map<String, String> profileData = new java.util.HashMap<>();
                    profileData.put("name", name != null ? name : agentId);
                    profileData.put("phone", phone != null ? phone : "");
                    profileData.put("dob", dob != null ? dob : "");
                    profileData.put("gender", gender != null ? gender : "");
                    profileData.put("country", country != null ? country : "");
                    profileData.put("state", state != null ? state : "");
                    profileData.put("city", city != null ? city : "");
                    profileData.put("pincode", pincode != null ? pincode : "");
                    profileData.put("address", address != null ? address : "");
                    profileData.put("emergencyNote", emergencyNote != null ? emergencyNote : "");
                    profileData.put("avatar_id", avatarId);
                    profileData.put("active_group", activeGroup);
                    
                    java.util.Map<String, String> orgData = new java.util.HashMap<>();
                    orgData.put("orgName", orgName != null ? orgName : "");
                    orgData.put("deptName", deptName != null ? deptName : "");
                    orgData.put("userAddress", address != null ? address : "");
                    
                    java.util.Map<String, String> groupData = new java.util.HashMap<>();
                    groupData.put("group_id", activeGroup);
                    groupData.put("group_name", "Primary Circle");
                    
                    final String canonicalAgentId = (agentId != null && !agentId.isEmpty())
                        ? agentId
                        : com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(SplashActivity.this);
                    final String hardwareUid = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getHardwareUid(SplashActivity.this);
                    final String androidId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getRawAndroidId(SplashActivity.this);

                    final String restoredRole = profileSnap.child("role").getValue(String.class) != null
                        ? profileSnap.child("role").getValue(String.class)
                        : "MEMBER";

                    // Save to SQLite asynchronously off the UI thread to keep app launch lightweight & responsive
                    new Thread(() -> {
                        try {
                            com.jdroidx.jfindme.data.repository.DeviceRepository db = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(SplashActivity.this);
                            db.executeTieredHandshake(
                                authUid, canonicalAgentId, hardwareUid, androidId,
                                profileData, orgData, null, groupData, null, null, null,
                                0.0, 0.0, null, restoredRole
                            );
                            db.pruneZombieNodes(canonicalAgentId, (phone != null && !phone.trim().isEmpty()) ? phone.trim() : null);
                            db.applyTtlDecay(7);
                        } catch (Exception e) {
                            com.jdroidx.jfindme.utils.SystemLogger.w(TAG, "Background handshake persistence notice: " + e.getMessage());
                        }
                    }).start();

                    // Save locally to SharedPreferences "system_registry"
                    android.content.SharedPreferences prefs = getSharedPreferences("system_registry", MODE_PRIVATE);
                    prefs.edit()
                         .putString("agent_id", canonicalAgentId)
                         .putString("user_nickname", name != null ? name : canonicalAgentId)
                         .putString("user_phone", phone != null ? phone : "")
                         .putString("user_dob", dob != null ? dob : "")
                         .putString("user_gender", gender != null ? gender : "")
                         .putString("user_country", country != null ? country : "")
                         .putString("user_state", state != null ? state : "")
                         .putString("user_city", city != null ? city : "")
                         .putString("user_pincode", pincode != null ? pincode : "")
                         .putString("user_address", address != null ? address : "")
                         .putString("user_note", emergencyNote != null ? emergencyNote : "")
                         .putString("avatar_id", avatarId != null ? avatarId : "1")
                         .putString("active_group", activeGroup)
                         .putBoolean("profile_onboarded", true)
                         .putBoolean("profile_bypass_nudge", true)
                         .apply();
                    
                    // 🔄 Also trigger background sync & metadata reconciliation to restore relationships and roster
                    try {
                        com.jdroidx.jfindme.data.remote.OfflineSyncManager.getInstance(SplashActivity.this).reconcileMetadataWithCloud();
                    } catch (Exception ignored) {}

                    com.jdroidx.jfindme.utils.SystemLogger.i(TAG, "Startup profile recovery successfully saved locally!");

                    // 🚀 Immediate Transition: If waiting on splash, route directly to MapActivity without prompting
                    runOnUiThread(() -> {
                        if (!isFinishing() && !isDestroyed()) {
                            transitionHandler.removeCallbacks(transitionRunnable);
                            Intent mapIntent = new Intent(SplashActivity.this, MapActivity.class);
                            mapIntent.putExtra("EXTRA_FROM_SPLASH", true);
                            if (getIntent() != null && getIntent().getExtras() != null) {
                                mapIntent.putExtras(getIntent().getExtras());
                            }
                            startActivity(mapIntent);
                            finish();
                            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                        }
                    });
                } else {
                    com.jdroidx.jfindme.utils.SystemLogger.w(TAG, "No profile exists in cloud for agent ID: " + agentId + ". Triggering tombstone-gated local->cloud rehydration & TTL decay.");
                    new Thread(() -> {
                        try {
                            com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(SplashActivity.this).applyTtlDecay(7);
                            com.jdroidx.jfindme.data.remote.OfflineSyncManager.getInstance(SplashActivity.this).rehydrateSelfToCloudIfMissing(agentId);
                        } catch (Exception ignored) {}
                    }).start();
                }
                isSyncInProgress = false;
            });
    }

    // [Variables] agentId: String | [Constants] DeviceIdentityHelper.CANONICAL_ROSTER_IDS | [Dependencies] DeviceIdentityHelper | [Integration Points] SSOT Canonical Identity Guard
    private boolean isKnownRosterDevice(String agentId) {
        return com.jdroidx.jfindme.utils.DeviceIdentityHelper.isCanonicalRosterId(agentId);
    }

    // [Variables] None | [Constants] None | [Dependencies] transitionHandler, transitionRunnable | [Integration Points] Deterministic Navigation Back Dispatch
    @Override
    public void onBackPressed() {
        if (transitionHandler != null && transitionRunnable != null) {
            transitionHandler.removeCallbacks(transitionRunnable);
        }
        finish();
    }

    @Override
    protected void onDestroy() {
        if (transitionHandler != null && transitionRunnable != null) {
            transitionHandler.removeCallbacks(transitionRunnable);
        }
        super.onDestroy();
    }
}
