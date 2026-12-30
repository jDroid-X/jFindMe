// jDroid-X-Apk2Ios — SwiftUI Entry Point for jButterFly iOS
// Version SSOT: v1.0.0 (Build 42) — synced with version.properties

import SwiftUI

@main
struct jButterFlyApp: App {
    @StateObject private var locationEngine = LocationPermissionEngine.shared

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environmentObject(locationEngine)
        }
    }
}
