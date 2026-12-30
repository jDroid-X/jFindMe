// jDroid-X-Apk2Ios — Primary SwiftUI Parity & Tracking Shell for jButterFly
// Demonstrates live execution of ported SpatialMathUtil.swift (unified Kotlin + Python math engine).

import SwiftUI
import CoreLocation

struct ContentView: View {
    @EnvironmentObject private var locationEngine: LocationPermissionEngine
    @State private var selectedRole: TrackingRole = .adultHost

    private let sampleA = GeoPoint(latitude: 28.6139, longitude: 77.2090, timestamp: 1)
    private let sampleB = GeoPoint(latitude: 28.6229, longitude: 77.2190, timestamp: 60)

    private var sampleDistanceMeters: Double {
        SpatialMathUtil.computeDistanceBetween(
            lat1: sampleA.latitude, lng1: sampleA.longitude,
            lat2: sampleB.latitude, lng2: sampleB.longitude
        )
    }

    private var sampleGeohash: String {
        SpatialMathUtil.encodeGeohash(lat: sampleA.latitude, lon: sampleA.longitude, precision: 7)
    }

    private var authStatusLabel: String {
        switch locationEngine.authorizationStatus {
        case .notDetermined: return "Not Determined"
        case .restricted: return "Restricted"
        case .denied: return "Denied"
        case .authorizedWhenInUse: return "When In Use"
        case .authorizedAlways: return "Always (Active)"
        @unknown default: return "Unknown"
        }
    }

    var body: some View {
        NavigationStack {
            List {
                Section("jButterFly iOS Shell (jDroid-X-Apk2Ios)") {
                    LabeledContent("Version", value: "v1.0.0 (Build 42)")
                    LabeledContent("Bundle ID", value: "com.jdroidx.jfindme")
                    LabeledContent("Parity Ready", value: "39 / 52 nodes (iOS 15–26)")
                }

                Section("Background Location Engine") {
                    Picker("Role Policy", selection: $selectedRole) {
                        Text("Adult / Host (30m)").tag(TrackingRole.adultHost)
                        Text("Dependent Child (15m)").tag(TrackingRole.dependentChild)
                    }
                    LabeledContent("Authorization", value: authStatusLabel)
                    LabeledContent("Precise Accuracy", value: locationEngine.isPreciseLocationEnabled ? "Full" : "Reduced")
                    LabeledContent("Engine Status", value: locationEngine.statusMessage)
                    if let updated = locationEngine.lastUpdateTimestamp {
                        LabeledContent("Last Fix", value: updated.formatted(date: .omitted, time: .shortened))
                    }
                    LabeledContent("Offline Queue", value: "\(locationEngine.queuedPingCount) pending")
                    if let ack = locationEngine.lastUploadAckTimestamp {
                        LabeledContent("Last Upload ACK", value: ack.formatted(date: .omitted, time: .shortened))
                    }
                    Button("Enable / Escalate Background Location") {
                        locationEngine.requestProgressiveAuthorization(role: selectedRole)
                    }
                    if locationEngine.authorizationStatus == .authorizedAlways && !locationEngine.isPreciseLocationEnabled {
                        Button("Request Temporary Full Accuracy") {
                            locationEngine.requestPreciseIfNeeded()
                        }
                    }
                }

                Section("Live SpatialMathUtil.swift Check") {
                    LabeledContent("Haversine Distance", value: String(format: "%.1f m", sampleDistanceMeters))
                    LabeledContent("Geohash (p=7)", value: sampleGeohash)
                }

                Section("Next Native Integration Steps") {
                    Text("1. Add GoogleService-Info.plist & APNs .p8 key")
                    Text("2. Port Priority Col 3 SwiftUI screens (Auth, Map, Geofence, Settings)")
                }
                .font(.footnote)
                .foregroundStyle(.secondary)
            }
            .navigationTitle("jButterFly")
            .onAppear {
                if locationEngine.authorizationStatus == .authorizedAlways {
                    locationEngine.startResilientBackgroundMonitoring()
                }
            }
        }
    }
}
