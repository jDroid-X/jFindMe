const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { onValueWritten } = require("firebase-functions/v2/database");
const admin = require("firebase-admin");

admin.initializeApp();

/**
 * Consumes Firestore `fcm_queue/{docId}` documents created by GeofenceTransitionDispatcher / OfflineSyncManager
 * and dispatches high-priority data-only FCM messages to the creator/guardian device(s).
 */
exports.dispatchFcmQueue = onDocumentCreated("fcm_queue/{docId}", async (event) => {
  const snap = event.data;
  if (!snap) return null;

  const payload = snap.data() || {};
  const creatorUid = String(payload.creator_uid || "").trim();
  const targetUid = String(payload.target_uid || "").trim();
  const targetGroupId = String(payload.targetGroupId || "").trim();

  const tokens = new Set();
  const db = admin.database();

  // 1. Direct creator / parent device token
  if (creatorUid && creatorUid !== targetUid) {
    const tokenSnap = await db.ref(`devices/${creatorUid}/Identity/fcm_token`).get();
    if (tokenSnap.exists() && tokenSnap.val()) {
      tokens.add(String(tokenSnap.val()));
    }
  }

  // 2. Fallback: Group members in relationships/{targetGroupId}/members
  if (tokens.size === 0 && targetGroupId && !targetGroupId.startsWith("LOCAL_SANDBOX")) {
    const membersSnap = await db.ref(`relationships/${targetGroupId}/members`).get();
    if (membersSnap.exists()) {
      const memberIds = Object.keys(membersSnap.val() || {}).filter((id) => id && id !== targetUid);
      await Promise.all(
        memberIds.map(async (memberId) => {
          const tSnap = await db.ref(`devices/${memberId}/Identity/fcm_token`).get();
          if (tSnap.exists() && tSnap.val()) {
            tokens.add(String(tSnap.val()));
          }
        })
      );
    }
  }

  if (tokens.size === 0) {
    await snap.ref.update({ status: "NO_TOKENS", processed_at: admin.firestore.FieldValue.serverTimestamp() });
    return null;
  }

  const dataPayload = {
    type: String(payload.type || "GEOFENCE_ALERT"),
    title: String(payload.title || "Safe Zone Alert"),
    body: String(payload.body || "Perimeter transition detected."),
    zone_id: String(payload.zone_id || ""),
    zone_name: String(payload.zone_name || ""),
    avatar_name: String(payload.avatar_name || ""),
    timestamp: String(payload.timestamp || Date.now()),
    date: String(payload.date || ""),
    time: String(payload.time || "")
  };

  const response = await admin.messaging().sendEachForMulticast({
    tokens: Array.from(tokens),
    data: dataPayload,
    android: { priority: "high" }
  });

  await snap.ref.update({
    status: "DISPATCHED",
    success_count: response.successCount,
    failure_count: response.failureCount,
    processed_at: admin.firestore.FieldValue.serverTimestamp()
  });

  return null;
});

const RTDB_REGION = "asia-southeast1";
const RTDB_INSTANCE = "jfindme-3b15c-default-rtdb";
const POKE_COOLDOWN_MS = 15000;

/**
 * Shared SSOT helper (#8): atomic transactional 15s per-device cooldown + high-priority data-only FCM wakeup dispatch.
 */
async function sendWakeupFcmWithCooldown(agentId, cmd, val, timestampValue) {
  const cleanAgentId = String(agentId || "").trim();
  if (!cleanAgentId) return;

  const db = admin.database();
  const now = Date.now();
  const lastWakeRef = db.ref(`devices/${cleanAgentId}/telemetry/last_fcm_poke_ms`);
  const txResult = await lastWakeRef.transaction((current) => {
    const lastWakeMs = Number(current || 0);
    if (lastWakeMs > 0 && now - lastWakeMs < POKE_COOLDOWN_MS) {
      return; // abort transaction — within cooldown window
    }
    return now;
  });
  if (!txResult.committed) {
    return;
  }

  const tokenSnap = await db.ref(`devices/${cleanAgentId}/Identity/fcm_token`).get();
  if (!tokenSnap.exists() || !tokenSnap.val()) return;

  await admin.messaging().send({
    token: String(tokenSnap.val()),
    data: {
      type: "PING_LOCATION",
      command: cmd,
      burst_duration_ms: String(val.burst_duration_ms || 60000),
      burst_interval_ms: String(val.burst_interval_ms || 5000),
      timestamp: String(timestampValue || now)
    },
    android: { priority: "high" }
  });
}

/**
 * RTDB Wakeup Trigger (#8):
 * Watches /devices/{agentId}/commands/poke and dispatches a high-priority data-only FCM
 * PING_LOCATION message to wake killed/dozing devices when TrackingService is offline.
 */
exports.dispatchPokeLocationFcm = onValueWritten(
  { ref: "devices/{agentId}/commands/poke", instance: RTDB_INSTANCE, region: RTDB_REGION },
  async (event) => {
  const after = event.data.after;
  if (!after.exists()) return null;

  const val = after.val() || {};
  const cmd = String(val.command || val.type || "").toUpperCase();
  if (!["POKE_LOCATION_UPDATE", "PING_LOCATION", "POKE_DEVICE", "REQUEST_LOCATION", "RENDEZVOUS_NUDGE"].includes(cmd)) {
    return null;
  }

  await sendWakeupFcmWithCooldown(event.params.agentId, cmd, val, val.timestamp);
  return null;
});

/**
 * RTDB Wakeup Trigger (#8):
 * Watches /devices/{agentId}/device/remote_command for LOCATE_DEVICE / PING_LOCATION / POKE_DEVICE.
 */
exports.dispatchRemoteLocateFcm = onValueWritten(
  { ref: "devices/{agentId}/device/remote_command", instance: RTDB_INSTANCE, region: RTDB_REGION },
  async (event) => {
  const after = event.data.after;
  if (!after.exists()) return null;

  const val = after.val() || {};
  const action = String(val.action || "").toUpperCase();
  if (!["LOCATE_DEVICE", "POKE_DEVICE", "REQUEST_LOCATION", "PING_LOCATION"].includes(action)) {
    return null;
  }

  await sendWakeupFcmWithCooldown(event.params.agentId, action, val, val.epoch_ms);
  return null;
});
