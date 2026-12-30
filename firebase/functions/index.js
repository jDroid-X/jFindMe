const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { onValueWritten, onValueCreated } = require("firebase-functions/v2/database");
const { onSchedule } = require("firebase-functions/v2/scheduler");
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

// ============================================================================
// PHASE 1 — UNIFIED RTDB V2 EVENT LOG (Option A, Ready for Option C Relay)
// [Variables]          : zoneId, eventId, eventData, recipients, mutedSilent
// [Constants]          : DEFAULT_ZONE_RETENTION_DAYS = 30, MS_PER_DAY = 86400000
// [Dependencies]       : firebase-functions/v2/database, v2/scheduler, firebase-admin
// [Integration Points] : RTDB /zone_events, /event_acks, /zone_config, /event_dispatch_state
// ============================================================================
const DEFAULT_ZONE_RETENTION_DAYS = 30;
const MS_PER_DAY = 86400000;

/**
 * Formats short OS tray wording consistently for Android FCM & iOS APNs.
 */
function formatShortGeofenceCopy(actorName, zoneName, transition, eventTsMs, timeZone) {
  const upper = String(transition || "ENTER").toUpperCase();
  const verb =
    upper === "EXIT" || upper === "EXITED"
      ? "exited"
      : upper === "DWELL" || upper === "DWELLING"
      ? "remained inside"
      : upper === "ALREADY_INSIDE"
      ? "is already inside"
      : "entered";

  const d = new Date(Number(eventTsMs) || Date.now());
  const safeTz = String(timeZone || "UTC").trim() || "UTC";
  let shortTime;
  try {
    shortTime = d.toLocaleTimeString("en-US", {
      hour: "2-digit",
      minute: "2-digit",
      hour12: true,
      timeZone: safeTz,
    });
  } catch (_) {
    shortTime = d.toLocaleTimeString("en-US", {
      hour: "2-digit",
      minute: "2-digit",
      hour12: true,
      timeZone: "UTC",
    });
  }
  const safeZone = String(zoneName || "SafeZone").trim() || "SafeZone";
  const safeActor = String(actorName || "Device").trim() || "Device";
  return {
    title: safeZone,
    body: `${safeActor} ${verb} ${safeZone} at ${shortTime}`,
    verb,
  };
}

/**
 * Pluggable PushAdapter (Option C ready: swap FCM/APNs with Worker/Webhook relay without touching clients).
 */
const DefaultFcmApnsPushAdapter = {
  async send(token, dataPayload, mutedSilent) {
    const message = {
      token,
      data: dataPayload,
      android: { priority: "high" },
      apns: {
        headers: { "apns-priority": mutedSilent ? "5" : "10" },
        payload: {
          aps: mutedSilent
            ? { "content-available": 1 }
            : {
                alert: {
                  title: dataPayload.title,
                  body: dataPayload.body,
                },
                sound: "default",
                "content-available": 1,
              },
        },
      },
    };
    return admin.messaging().send(message);
  },
};

/**
 * Resolves authorized recipient device IDs gated by PERM_GEOFENCE (excludes 0x01 / Friends).
 */
async function resolveGeofenceRecipients(db, creatorUid, zoneId, actorDeviceId, groupId) {
  const recipients = new Set();

  if (creatorUid && creatorUid !== actorDeviceId) {
    recipients.add(creatorUid);
  }

  if (creatorUid && zoneId) {
    const connectedSnap = await db
      .ref(`Geofencing/${creatorUid}/safe_zones/${zoneId}/connected_devices`)
      .get();
    if (connectedSnap.exists()) {
      const devicesObj = connectedSnap.val() || {};
      for (const devId of Object.keys(devicesObj)) {
        if (!devId || devId === actorDeviceId) continue;
        const devNode = devicesObj[devId] || {};
        if (devNode.role === "FRIEND" || devNode.permissions_mask === "0x01") continue;
        recipients.add(devId);
      }
    }
  }

  if (groupId && !String(groupId).startsWith("LOCAL_SANDBOX")) {
    const membersSnap = await db.ref(`relationships/${groupId}/members`).get();
    if (membersSnap.exists()) {
      const members = membersSnap.val() || {};
      for (const memberId of Object.keys(members)) {
        if (!memberId || memberId === actorDeviceId) continue;
        const mask = String(members[memberId]?.permissions_mask || "");
        if (mask === "0x01") continue; // Strictly exclude Friends without PERM_GEOFENCE
        recipients.add(memberId);
      }
    }
  }

  return Array.from(recipients);
}

/**
 * Option A Trigger: Watches /zone_events/{zoneId}/{eventId}
 * Enforces idempotency, PERM_GEOFENCE ACL fan-out, mute/pause flags, and thin cross-platform payloads.
 */
exports.dispatchZoneEventV2 = onValueCreated(
  {
    ref: "zone_events/{zoneId}/{eventId}",
    instance: RTDB_INSTANCE,
    region: RTDB_REGION,
  },
  async (event) => {
    const snap = event.data;
    if (!snap || !snap.exists()) return null;

    const { zoneId, eventId } = event.params;
    const payload = snap.val() || {};
    const db = admin.database();
    const now = Date.now();

    // 1. Deterministic eventId idempotency guard
    const dispatchRef = db.ref(`event_dispatch_state/${eventId}`);
    const tx = await dispatchRef.transaction((current) => {
      if (current && current.status === "DISPATCHED") return;
      return { status: "IN_PROGRESS", zone_id: zoneId, started_at_ms: now };
    });
    if (!tx.committed) {
      return null;
    }

    const actorDeviceId = String(payload.actor_device_id || "").trim();
    const creatorUid = String(payload.creator_uid || "").trim();
    const groupId = String(payload.group_id || "").trim();
    const zoneName = String(payload.zone_name || zoneId);
    const actorName = String(payload.actor_name || actorDeviceId || "Device");
    const transition = String(payload.transition || "ENTER").toUpperCase();
    const eventTsMs = Number(payload.event_ts_ms || now);
    const isInitial = payload.is_initial === true || transition === "ALREADY_INSIDE";

    // 2. Read zone-level mute/pause config (G3/G5/G6 consistency)
    let zoneAlertsEnabled = true;
    let zoneActive = true;
    if (creatorUid) {
      const zoneMetaSnap = await db
        .ref(`Geofencing/${creatorUid}/safe_zones/${zoneId}`)
        .get();
      if (zoneMetaSnap.exists()) {
        const meta = zoneMetaSnap.val() || {};
        if (meta.alerts_enabled === false) zoneAlertsEnabled = false;
        if (meta.is_active === false || meta.is_zone_active === false || meta.isZoneActive === false) zoneActive = false;
      }
    }
    const baseMutedSilent =
      payload.muted_silent === true || !zoneAlertsEnabled || !zoneActive;

    // 3. Server-owned short wording (respects device-supplied IANA timezone with safe UTC fallback)
    const shortCopy = formatShortGeofenceCopy(actorName, zoneName, transition, eventTsMs, payload.time_zone);
    const title = String(payload.short_title || shortCopy.title);
    const body = String(payload.short_body || shortCopy.body);

    // 4. Fan-out strictly to authorized PERM_GEOFENCE recipients
    const recipients = await resolveGeofenceRecipients(
      db,
      creatorUid,
      zoneId,
      actorDeviceId,
      groupId
    );

    const pushType =
      transition === "EXIT" || transition === "EXITED"
        ? "GEOFENCE_EXIT"
        : transition === "DWELL" || transition === "DWELLING"
        ? "GEOFENCE_DWELL"
        : "GEOFENCE_ENTER";

    let successCount = 0;
    let failureCount = 0;

    await Promise.all(
      recipients.map(async (recipientId) => {
        try {
          const tokenSnap = await db.ref(`devices/${recipientId}/Identity/fcm_token`).get();
          if (!tokenSnap.exists() || !tokenSnap.val()) return;

          // Per-recipient mute override check
          let recipientMuted = baseMutedSilent;
          if (!recipientMuted && creatorUid) {
            const devPrefSnap = await db
              .ref(`Geofencing/${creatorUid}/safe_zones/${zoneId}/connected_devices/${recipientId}/alerts_enabled`)
              .get();
            if (devPrefSnap.exists() && devPrefSnap.val() === false) {
              recipientMuted = true;
            }
          }

          const dataPayload = {
            event_id: String(eventId),
            type: pushType,
            title,
            body,
            zone_id: String(zoneId),
            zone_name: zoneName,
            target_uid: actorDeviceId,
            avatar_name: actorName,
            timestamp: String(eventTsMs),
            is_initial: isInitial ? "true" : "false",
            muted_silent: recipientMuted ? "true" : "false",
            channel: "geofence_sentinel",
          };

          await DefaultFcmApnsPushAdapter.send(String(tokenSnap.val()), dataPayload, recipientMuted);
          successCount += 1;
        } catch (err) {
          failureCount += 1;
          console.error(`dispatchZoneEventV2 failed for ${recipientId}:`, err.message);
        }
      })
    );

    await dispatchRef.set({
      status: "DISPATCHED",
      zone_id: zoneId,
      recipient_count: recipients.length,
      success_count: successCount,
      failure_count: failureCount,
      ingested_at_ms: now,
    });

    return null;
  }
);

/**
 * Rolling 30-day RTDB retention pruner (editable via /config/zone_events_retention_days or /zone_config/{zoneId}/retention_days).
 * Keeps cloud storage flat while local SQLite Inbox retains full personal history forever.
 */
exports.pruneZoneEventsV2 = onSchedule(
  { schedule: "every 24 hours", region: RTDB_REGION },
  async () => {
    const db = admin.database();
    const globalCfgSnap = await db.ref("config/zone_events_retention_days").get();
    const globalDays = Math.max(1, Number(globalCfgSnap.val() || DEFAULT_ZONE_RETENTION_DAYS));
    const now = Date.now();
    const prunedEventIds = [];

    const zonesSnap = await db.ref("zone_events").get();
    if (!zonesSnap.exists()) return null;

    const zonesVal = zonesSnap.val() || {};
    for (const zoneId of Object.keys(zonesVal)) {
      const zoneCfgSnap = await db.ref(`zone_config/${zoneId}/retention_days`).get();
      const retentionDays = Math.max(1, Number(zoneCfgSnap.val() || globalDays));
      const cutoffMs = now - retentionDays * MS_PER_DAY;
      const eventsObj = zonesVal[zoneId] || {};
      const updates = {};

      for (const eventId of Object.keys(eventsObj)) {
        const evt = eventsObj[eventId] || {};
        const evtTs = Number(evt.event_ts_ms || evt.ingested_ts_ms || 0);
        if (evtTs > 0 && evtTs < cutoffMs) {
          updates[eventId] = null;
          prunedEventIds.push(eventId);
        }
      }

      if (Object.keys(updates).length > 0) {
        await db.ref(`zone_events/${zoneId}`).update(updates);
      }
    }

    if (prunedEventIds.length > 0) {
      const ackUpdates = {};
      const stateUpdates = {};
      for (const eid of prunedEventIds) {
        ackUpdates[eid] = null;
        stateUpdates[eid] = null;
      }
      await db.ref("event_acks").update(ackUpdates);
      await db.ref("event_dispatch_state").update(stateUpdates);
    }

    return null;
  }
);
