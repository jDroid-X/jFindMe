// jDroid-X-Apk2Ios — Phase 2 Thin iOS Notification Renderer (Option A Contract)
// Mirrors Android FCMService.kt & docs/SafeZone-Notification-Architecture-ADR.md:
// - Server owns eventId dedup, PERM_GEOFENCE ACL, muted_silent flag, and short OS copy.
// - iOS stays a thin renderer: deduplicates by event_id, silences banner when muted_silent,
//   persists full Inbox metadata locally, and emits a lightweight APNS delivery ack payload.

import Foundation
import UserNotifications

public struct ZoneEventPayload: Codable, Equatable {
    public let eventId: String
    public let type: String
    public let title: String
    public let body: String
    public let zoneId: String
    public let zoneName: String
    public let targetUid: String
    public let avatarName: String
    public let timestampMs: Int64
    public let isInitial: Bool
    public let mutedSilent: Bool

    public var normalizedState: String {
        switch type.uppercased() {
        case "GEOFENCE_EXIT": return "EXITED"
        case "GEOFENCE_DWELL": return "DWELLING"
        default: return "ENTERED"
        }
    }

    public var displayState: String {
        if isInitial && normalizedState == "ENTERED" { return "ALREADY_INSIDE" }
        return normalizedState
    }

    public static func from(userInfo: [AnyHashable: Any]) -> ZoneEventPayload? {
        func str(_ key: String) -> String { (userInfo[key] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? "" }
        let zoneId = str("zone_id")
        let targetUid = str("target_uid")
        let title = str("title").isEmpty ? (str("zone_name").isEmpty ? "SafeZone Alert" : str("zone_name")) : str("title")
        let body = str("body").isEmpty ? "Perimeter transition detected." : str("body")
        let ts = Int64(str("timestamp")) ?? Int64(Date().timeIntervalSince1970 * 1000)

        return ZoneEventPayload(
            eventId: str("event_id"),
            type: str("type").isEmpty ? "GEOFENCE_ENTER" : str("type"),
            title: title,
            body: body,
            zoneId: zoneId,
            zoneName: str("zone_name").isEmpty ? zoneId : str("zone_name"),
            targetUid: targetUid,
            avatarName: str("avatar_name").isEmpty ? targetUid : str("avatar_name"),
            timestampMs: ts,
            isInitial: str("is_initial").lowercased() == "true",
            mutedSilent: str("muted_silent").lowercased() == "true"
        )
    }
}

public struct ZoneEventAck: Codable {
    public let receivedAtMs: Int64
    public let channel: String
    public let mutedSilent: Bool

    public var dictionary: [String: Any] {
        [
            "received_at_ms": receivedAtMs,
            "channel": channel,
            "muted_silent": mutedSilent
        ]
    }
}

public protocol ZoneEventInboxStore {
    func save(event: ZoneEventPayload)
}

public protocol ZoneEventAckPublisher {
    func publishAck(eventId: String, deviceId: String, ack: ZoneEventAck)
}

public final class UserDefaultsZoneEventStore: ZoneEventInboxStore {
    private let defaults: UserDefaults
    private let storageKey = "jfindme_zone_inbox_events"
    private let maxEntries = 500

    public init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
    }

    public func save(event: ZoneEventPayload) {
        var existing = loadAll()
        if !event.eventId.isEmpty && existing.contains(where: { $0.eventId == event.eventId }) {
            return
        }
        existing.insert(event, at: 0)
        if existing.count > maxEntries {
            existing = Array(existing.prefix(maxEntries))
        }
        if let encoded = try? JSONEncoder().encode(existing) {
            defaults.set(encoded, forKey: storageKey)
        }
    }

    public func loadAll() -> [ZoneEventPayload] {
        guard let data = defaults.data(forKey: storageKey),
              let decoded = try? JSONDecoder().decode([ZoneEventPayload].self, from: data) else {
            return []
        }
        return decoded
    }
}

public final class ZoneNotificationRenderer {
    public static let shared = ZoneNotificationRenderer()

    private let defaults: UserDefaults
    private let inboxStore: ZoneEventInboxStore
    private let ackPublisher: ZoneEventAckPublisher?

    public init(
        defaults: UserDefaults = .standard,
        inboxStore: ZoneEventInboxStore = UserDefaultsZoneEventStore(),
        ackPublisher: ZoneEventAckPublisher? = nil
    ) {
        self.defaults = defaults
        self.inboxStore = inboxStore
        self.ackPublisher = ackPublisher
    }

    /// Processes an incoming Option A APNs/RTDB notification payload.
    /// Returns true if accepted as a new event, false if deduplicated.
    @discardableResult
    public func handleIncoming(userInfo: [AnyHashable: Any], selfDeviceId: String) -> Bool {
        guard let event = ZoneEventPayload.from(userInfo: userInfo) else { return false }

        let targetKey = sanitizeKey(event.targetUid.isEmpty ? event.avatarName : event.targetUid)
        let zoneKey = sanitizeKey(event.zoneId.isEmpty ? event.zoneName : event.zoneId)
        let lastEventKey = "FCM_LAST_EVENT_ID_\(targetKey)_\(zoneKey)"
        let stateKey = "FCM_ZONE_STATE_\(targetKey)_\(zoneKey)"

        // 1. Deterministic event_id dedup
        if !event.eventId.isEmpty, defaults.string(forKey: lastEventKey) == event.eventId {
            return false
        }

        // 2. Normalized state latch dedup (ALREADY_INSIDE latches as ENTERED)
        if let prevState = defaults.string(forKey: stateKey),
           prevState.caseInsensitiveCompare(event.normalizedState) == .orderedSame {
            return false
        }

        defaults.set(event.normalizedState, forKey: stateKey)
        if !event.eventId.isEmpty {
            defaults.set(event.eventId, forKey: lastEventKey)
        }

        // 3. Always persist full Inbox metadata (even when muted/paused)
        inboxStore.save(event: event)

        // 4. Short OS banner only when not muted_silent
        if !event.mutedSilent {
            scheduleShortBanner(title: event.title, body: event.body, identifier: event.eventId)
        }

        // 5. Lightweight delivery ack for /event_acks/{eventId}/{selfDeviceId}
        if !event.eventId.isEmpty && !selfDeviceId.isEmpty {
            let ack = ZoneEventAck(
                receivedAtMs: Int64(Date().timeIntervalSince1970 * 1000),
                channel: "APNS",
                mutedSilent: event.mutedSilent
            )
            ackPublisher?.publishAck(eventId: event.eventId, deviceId: selfDeviceId, ack: ack)
        }

        return true
    }

    private func scheduleShortBanner(title: String, body: String, identifier: String) {
        let content = UNMutableNotificationContent()
        content.title = title
        content.body = body
        content.sound = .default
        let reqId = identifier.isEmpty ? UUID().uuidString : "geofence_\(identifier)"
        let request = UNNotificationRequest(identifier: reqId, content: content, trigger: nil)
        UNUserNotificationCenter.current().add(request, withCompletionHandler: nil)
    }

    private func sanitizeKey(_ raw: String) -> String {
        let allowed = CharacterSet.alphanumerics.union(CharacterSet(charactersIn: "_-"))
        return raw.unicodeScalars.map { allowed.contains($0) ? Character($0) : "_" }.map(String.init).joined()
    }
}
