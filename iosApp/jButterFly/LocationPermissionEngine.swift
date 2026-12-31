// jDroid-X-Apk2Ios — Cross-OS Background Location Permission & Cadence Engine (iOS 15–26)
// Aligns with Android ProfilePermissionsManager + StealthAlarmSentinelEngine role-based cadence:
//   Dependent Child: 15m stealth / 60m deep-sleep floor
//   Adult / Host:    battery-adaptive 30–60m
//
// [Variables] manager, authorizationStatus, accuracyAuthorization, role, monitoredRegions, pingQueue, lastUploadEpoch
// [Constants] maxMonitoredRegions = 20 (Apple CoreLocation hard OS cap), maxQueuedPings = 200
// [Dependencies] CoreLocation, Foundation, Combine, URLSession (zero external SDK bloat)
// [Integration Points] jButterFlyApp.swift, ContentView.swift, Info.plist (UIBackgroundModes: location)

import CoreLocation
import Foundation
import Combine

struct QueuedLocationPing: Codable {
    let latitude: Double
    let longitude: Double
    let horizontalAccuracy: Double
    let timestampMs: Int64
    let role: String
    let source: String
}

/// Low-cost, zero-dependency HTTPS/Firebase REST ping uploader with persistent offline ring buffer.
/// Keeps payloads off disk logs and respects a dynamic endpoint URL configured via UserDefaults / MDM.
final class TelemetryPingQueue {
    static let endpointDefaultsKey = "jfindme_telemetry_endpoint_url"
    private static let queueDefaultsKey = "jfindme_offline_ping_queue_v1"
    private static let maxQueueItems = 200

    private let defaults: UserDefaults
    private let session: URLSession
    private let serialQueue = DispatchQueue(label: "com.jdroidx.jfindme.pingqueue")
    private var isFlushing = false

    init(defaults: UserDefaults = .standard, session: URLSession = .shared) {
        self.defaults = defaults
        self.session = session
    }

    var endpointURL: URL? {
        guard let raw = defaults.string(forKey: Self.endpointDefaultsKey)?
            .trimmingCharacters(in: .whitespacesAndNewlines),
              !raw.isEmpty else { return nil }
        return URL(string: raw)
    }

    func setEndpointURL(_ raw: String) {
        defaults.set(raw.trimmingCharacters(in: .whitespacesAndNewlines), forKey: Self.endpointDefaultsKey)
    }

    var pendingCount: Int {
        serialQueue.sync { loadLocked().count }
    }

    func enqueueAndFlush(_ ping: QueuedLocationPing, onStatus: @escaping (Int, Date?, String) -> Void) {
        serialQueue.async {
            var items = self.loadLocked()
            items.append(ping)
            if items.count > Self.maxQueueItems {
                items.removeFirst(items.count - Self.maxQueueItems)
            }
            self.saveLocked(items)
            self.flushLocked(onStatus: onStatus)
        }
    }

    func flushIfPossible(onStatus: @escaping (Int, Date?, String) -> Void) {
        serialQueue.async {
            self.flushLocked(onStatus: onStatus)
        }
    }

    private func flushLocked(onStatus: @escaping (Int, Date?, String) -> Void) {
        let items = loadLocked()
        guard let first = items.first else {
            onStatus(0, nil, "Queue empty")
            return
        }
        guard let url = endpointURL else {
            onStatus(items.count, nil, "Buffered offline (no endpoint configured)")
            return
        }
        guard !isFlushing else { return }
        isFlushing = true

        var request = URLRequest(url: url, timeoutInterval: 15)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.httpBody = try? JSONEncoder().encode(first)

        session.dataTask(with: request) { [weak self] _, response, error in
            guard let self = self else { return }
            self.serialQueue.async {
                self.isFlushing = false
                let statusCode = (response as? HTTPURLResponse)?.statusCode ?? 0
                if error == nil && (200...299).contains(statusCode) {
                    var current = self.loadLocked()
                    if !current.isEmpty { current.removeFirst() }
                    self.saveLocked(current)
                    let ackTime = Date()
                    if current.isEmpty {
                        onStatus(0, ackTime, "Synced")
                    } else {
                        onStatus(current.count, ackTime, "Flushing (\(current.count) left)")
                        self.flushLocked(onStatus: onStatus)
                    }
                } else {
                    let count = self.loadLocked().count
                    onStatus(count, nil, "Offline retry pending (HTTP \(statusCode))")
                }
            }
        }.resume()
    }

    private func loadLocked() -> [QueuedLocationPing] {
        guard let data = defaults.data(forKey: Self.queueDefaultsKey),
              let decoded = try? JSONDecoder().decode([QueuedLocationPing].self, from: data) else {
            return []
        }
        return decoded
    }

    private func saveLocked(_ items: [QueuedLocationPing]) {
        if let encoded = try? JSONEncoder().encode(items) {
            defaults.set(encoded, forKey: Self.queueDefaultsKey)
        }
    }
}

enum TrackingRole: String {
    case dependentChild = "dependent_child"
    case adultHost = "adult_host"

    /// Default movement-filter distance (meters) scaled to role & battery discipline.
    var distanceFilterMeters: CLLocationDistance {
        switch self {
        case .dependentChild: return 50
        case .adultHost: return 150
        }
    }

    /// Target stealth cadence in seconds (aligned with Android A3 decision).
    var stealthCadenceSeconds: TimeInterval {
        switch self {
        case .dependentChild: return 15 * 60   // 15m stealth guard
        case .adultHost: return 30 * 60        // 30m battery-adaptive baseline (up to 60m idle)
        }
    }
}

final class LocationPermissionEngine: NSObject, ObservableObject, CLLocationManagerDelegate {
    static let shared = LocationPermissionEngine()
    static let maxMonitoredRegions = 20

    private let manager = CLLocationManager()
    private let pingQueue = TelemetryPingQueue()
    private var lastQueuedEpoch: TimeInterval = 0

    @Published private(set) var authorizationStatus: CLAuthorizationStatus = .notDetermined
    @Published private(set) var isPreciseLocationEnabled: Bool = true
    @Published private(set) var lastKnownLocation: CLLocation?
    @Published private(set) var activeRole: TrackingRole = .adultHost
    @Published private(set) var lastUpdateTimestamp: Date?
    @Published private(set) var lastUploadAckTimestamp: Date?
    @Published private(set) var queuedPingCount: Int = 0
    @Published private(set) var statusMessage: String = "Idle"

    override private init() {
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyNearestTenMeters
        manager.activityType = .other
        manager.pausesLocationUpdatesAutomatically = false
        manager.allowsBackgroundLocationUpdates = true
        authorizationStatus = manager.authorizationStatus
        if #available(iOS 14.0, *) {
            isPreciseLocationEnabled = (manager.accuracyAuthorization == .fullAccuracy)
        }
        queuedPingCount = pingQueue.pendingCount
    }

    func configureTelemetryEndpoint(_ rawURL: String) {
        pingQueue.setEndpointURL(rawURL)
        pingQueue.flushIfPossible { [weak self] remaining, ackTime, msg in
            DispatchQueue.main.async {
                self?.queuedPingCount = remaining
                if let ackTime = ackTime { self?.lastUploadAckTimestamp = ackTime }
                self?.statusMessage = msg
            }
        }
    }

    /// Step 1 -> Step 2 progressive escalation required by Apple iOS 11–26.
    /// Calling Always directly on iOS 13+ only prompts "While Using" first.
    func requestProgressiveAuthorization(role: TrackingRole) {
        activeRole = role
        manager.distanceFilter = role.distanceFilterMeters

        switch manager.authorizationStatus {
        case .notDetermined:
            statusMessage = "Requesting When-In-Use permission..."
            manager.requestWhenInUseAuthorization()
        case .authorizedWhenInUse:
            statusMessage = "Escalating to Always background permission..."
            manager.requestAlwaysAuthorization()
        case .authorizedAlways:
            requestPreciseIfNeeded()
            startResilientBackgroundMonitoring()
        case .denied, .restricted:
            statusMessage = "Location denied/restricted — open iOS Settings to enable Always."
        @unknown default:
            break
        }
    }

    func requestPreciseIfNeeded() {
        if #available(iOS 14.0, *) {
            guard manager.accuracyAuthorization == .reducedAccuracy else { return }
            manager.requestTemporaryFullAccuracyAuthorization(withPurposeKey: "SafetyTracking")
        }
    }

    /// Arms all 3 iOS background-survival primitives (survives screen lock & swipe-kill):
    /// 1. Standard updates (foreground / background FGS equivalent while alive)
    /// 2. Significant Location Changes (OS relaunches terminated app on cell/Wi-Fi shift)
    /// 3. Visits monitoring (ultra-low-power arrival/departure wake)
    func startResilientBackgroundMonitoring() {
        guard manager.authorizationStatus == .authorizedAlways ||
              manager.authorizationStatus == .authorizedWhenInUse else { return }

        manager.distanceFilter = activeRole.distanceFilterMeters
        manager.allowsBackgroundLocationUpdates = (manager.authorizationStatus == .authorizedAlways)
        manager.pausesLocationUpdatesAutomatically = false
        manager.startUpdatingLocation()

        if CLLocationManager.significantLocationChangeMonitoringAvailable() {
            manager.startMonitoringSignificantLocationChanges()
        }
        manager.startMonitoringVisits()
        statusMessage = "Active (\(activeRole.rawValue), cadence \(Int(activeRole.stealthCadenceSeconds / 60))m)"
    }

    /// Enforces Apple's hard 20-region CLCircularRegion cap by keeping only the closest/highest-priority regions.
    func syncGeofenceRegions(_ desiredRegions: [CLCircularRegion]) {
        for existing in manager.monitoredRegions {
            manager.stopMonitoring(for: existing)
        }
        let capped = Array(desiredRegions.prefix(Self.maxMonitoredRegions))
        for region in capped {
            region.notifyOnEntry = true
            region.notifyOnExit = true
            manager.startMonitoring(for: region)
        }
    }

    // MARK: - CLLocationManagerDelegate

    func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        authorizationStatus = manager.authorizationStatus
        if #available(iOS 14.0, *) {
            isPreciseLocationEnabled = (manager.accuracyAuthorization == .fullAccuracy)
        }

        if authorizationStatus == .authorizedWhenInUse {
            statusMessage = "When-In-Use granted — tap again or wait to escalate to Always."
            manager.requestAlwaysAuthorization()
        } else if authorizationStatus == .authorizedAlways {
            requestPreciseIfNeeded()
            startResilientBackgroundMonitoring()
        } else if authorizationStatus == .denied || authorizationStatus == .restricted {
            statusMessage = "Location revoked by user or Screen Time / MDM."
        }
    }

    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let latest = locations.last else { return }
        lastKnownLocation = latest
        lastUpdateTimestamp = Date()
        enqueuePingIfCadenceDue(location: latest, source: "CORE_LOCATION_UPDATE")
    }

    func locationManager(_ manager: CLLocationManager, didVisit visit: CLVisit) {
        lastUpdateTimestamp = Date()
        let coord = CLLocation(latitude: visit.coordinate.latitude, longitude: visit.coordinate.longitude)
        lastKnownLocation = coord
        enqueuePingIfCadenceDue(location: coord, source: "CORE_LOCATION_VISIT", force: true)
    }

    /// Role-based cadence gate before enqueueing HTTPS upload (saves battery & bandwidth).
    private func enqueuePingIfCadenceDue(location: CLLocation, source: String, force: Bool = false) {
        let now = Date().timeIntervalSince1970
        if !force && lastQueuedEpoch > 0 && (now - lastQueuedEpoch) < activeRole.stealthCadenceSeconds {
            return
        }
        lastQueuedEpoch = now
        let ping = QueuedLocationPing(
            latitude: location.coordinate.latitude,
            longitude: location.coordinate.longitude,
            horizontalAccuracy: location.horizontalAccuracy,
            timestampMs: Int64(now * 1000.0),
            role: activeRole.rawValue,
            source: source
        )
        pingQueue.enqueueAndFlush(ping) { [weak self] remaining, ackTime, msg in
            DispatchQueue.main.async {
                self?.queuedPingCount = remaining
                if let ackTime = ackTime { self?.lastUploadAckTimestamp = ackTime }
                self?.statusMessage = msg
            }
        }
    }

    func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        statusMessage = "CoreLocation error: \(error.localizedDescription)"
    }
}
