// jDroid-X-Apk2Ios — Ported Geodesic & Spatial Mathematics Engine (Swift 5.9+ / Pure Foundation)
// Unified non-destructive port of:
//   1. jButterFly/src/main/java/com/jdroidx/jfindme/utils/SpatialMathUtil.kt
//   2. jButterFly/src/main/python/data_processor.py (DUP-PY-01: removes Chaquopy runtime bloat at $0 cost)
// Version SSOT: v1.0.0 (Build 42)

import Foundation

public struct GeoPoint: Equatable, Codable, Sendable {
    public let latitude: Double
    public let longitude: Double
    public let timestamp: TimeInterval

    public init(latitude: Double, longitude: Double, timestamp: TimeInterval = 0) {
        self.latitude = latitude
        self.longitude = longitude
        self.timestamp = timestamp
    }
}

public struct SafeZoneBoundary: Equatable, Codable, Sendable {
    public let lat: Double
    public let lng: Double
    public let radius: Double

    public init(lat: Double, lng: Double, radius: Double) {
        self.lat = lat
        self.lng = lng
        self.radius = radius
    }
}

public enum SpatialMathUtil {
    public static let earthRadiusMeters: Double = 6_371_000.0
    private static let base32Chars = Array("0123456789bcdefghjkmnpqrstuvwxyz")

    @inline(__always)
    private static func toRadians(_ degrees: Double) -> Double {
        degrees * .pi / 180.0
    }

    /// Great-circle distance in meters using the Haversine formula (matches SpatialMathUtil.kt & data_processor.py).
    public static func computeDistanceBetween(
        lat1: Double,
        lng1: Double,
        lat2: Double,
        lng2: Double
    ) -> Double {
        let dLat = toRadians(lat2 - lat1)
        let dLng = toRadians(lng2 - lng1)
        let rLat1 = toRadians(lat1)
        let rLat2 = toRadians(lat2)

        let sinDLat = sin(dLat / 2.0)
        let sinDLng = sin(dLng / 2.0)
        let a = sinDLat * sinDLat + cos(rLat1) * cos(rLat2) * sinDLng * sinDLng
        let clampedA = min(1.0, max(0.0, a))
        let c = 2.0 * atan2(sqrt(clampedA), sqrt(1.0 - clampedA))
        return earthRadiusMeters * c
    }

    /// Float overload for layout/graphic pipelines.
    public static func computeDistanceBetweenFloat(
        lat1: Double,
        lng1: Double,
        lat2: Double,
        lng2: Double
    ) -> Float {
        Float(computeDistanceBetween(lat1: lat1, lng1: lng1, lat2: lat2, lng2: lng2))
    }

    /// Distance threshold check with latitude bounding-box short-circuit (~110,000 m/deg).
    public static func isWithinDistance(
        lat1: Double,
        lng1: Double,
        lat2: Double,
        lng2: Double,
        thresholdMeters: Double
    ) -> Bool {
        let maxDegreeDelta = thresholdMeters / 110_000.0
        if abs(lat1 - lat2) > maxDegreeDelta { return false }
        return computeDistanceBetween(lat1: lat1, lng1: lng1, lat2: lat2, lng2: lng2) <= thresholdMeters
    }

    /// Checks whether a coordinate is within `perimeterBufferMeters` of any active Safe Zone edge.
    public static func isNearAnySafeZonePerimeter(
        currentLat: Double,
        currentLng: Double,
        safeZones: [SafeZoneBoundary]?,
        perimeterBufferMeters: Double = 150.0
    ) -> Bool {
        guard let zones = safeZones, !zones.isEmpty else { return false }
        for zone in zones {
            let distToCenter = computeDistanceBetween(lat1: currentLat, lng1: currentLng, lat2: zone.lat, lng2: zone.lng)
            if abs(distToCenter - zone.radius) <= perimeterBufferMeters {
                return true
            }
        }
        return false
    }

    /// Ported from data_processor.py: total polyline distance in meters.
    public static func calculateTotalPathDistance(_ path: [GeoPoint]) -> Double {
        guard path.count >= 2 else { return 0.0 }
        var total = 0.0
        for i in 0..<(path.count - 1) {
            let p1 = path[i]
            let p2 = path[i + 1]
            total += computeDistanceBetween(lat1: p1.latitude, lng1: p1.longitude, lat2: p2.latitude, lng2: p2.longitude)
        }
        return total
    }

    /// Ported from data_processor.py: circular radius filter.
    public static func filterSpatialBounds(
        _ locations: [GeoPoint],
        centerLat: Double,
        centerLon: Double,
        radiusMeters: Double
    ) -> [GeoPoint] {
        locations.filter {
            computeDistanceBetween(lat1: centerLat, lng1: centerLon, lat2: $0.latitude, lng2: $0.longitude) <= radiusMeters
        }
    }

    /// Ported from data_processor.py: linear velocity path prediction.
    public static func predictNextPoint(path: [GeoPoint], intervalSeconds: TimeInterval = 3.0) -> GeoPoint? {
        guard path.count >= 2 else { return nil }
        let p1 = path[path.count - 2]
        let p2 = path[path.count - 1]
        let dt = p2.timestamp - p1.timestamp
        if dt == 0 { return p2 }

        let velLat = (p2.latitude - p1.latitude) / dt
        let velLon = (p2.longitude - p1.longitude) / dt
        return GeoPoint(
            latitude: p2.latitude + velLat * intervalSeconds,
            longitude: p2.longitude + velLon * intervalSeconds,
            timestamp: p2.timestamp + intervalSeconds
        )
    }

    /// Ported from data_processor.py: Base32 geohash encoder.
    public static func encodeGeohash(lat: Double, lon: Double, precision: Int = 9) -> String {
        var latRange = (-90.0, 90.0)
        var lonRange = (-180.0, 180.0)
        let bits = [16, 8, 4, 2, 1]
        var bit = 0
        var ch = 0
        var even = true
        var result = ""
        result.reserveCapacity(precision)

        while result.count < precision {
            if even {
                let mid = (lonRange.0 + lonRange.1) / 2.0
                if lon > mid {
                    ch |= bits[bit]
                    lonRange.0 = mid
                } else {
                    lonRange.1 = mid
                }
            } else {
                let mid = (latRange.0 + latRange.1) / 2.0
                if lat > mid {
                    ch |= bits[bit]
                    latRange.0 = mid
                } else {
                    latRange.1 = mid
                }
            }
            even.toggle()
            if bit < 4 {
                bit += 1
            } else {
                result.append(base32Chars[ch])
                bit = 0
                ch = 0
            }
        }
        return result
    }

    /// Ported from data_processor.py: Base32 geohash decoder.
    public static func decodeGeohash(_ hashcode: String) -> GeoPoint {
        var latRange = (-90.0, 90.0)
        var lonRange = (-180.0, 180.0)
        var even = true
        let masks = [16, 8, 4, 2, 1]

        for c in hashcode.lowercased() {
            guard let cd = base32Chars.firstIndex(of: c) else { continue }
            for mask in masks {
                if even {
                    let mid = (lonRange.0 + lonRange.1) / 2.0
                    if (cd & mask) != 0 { lonRange.0 = mid } else { lonRange.1 = mid }
                } else {
                    let mid = (latRange.0 + latRange.1) / 2.0
                    if (cd & mask) != 0 { latRange.0 = mid } else { latRange.1 = mid }
                }
                even.toggle()
            }
        }
        return GeoPoint(
            latitude: (latRange.0 + latRange.1) / 2.0,
            longitude: (lonRange.0 + lonRange.1) / 2.0
        )
    }

    /// Ported from data_processor.py: drops GPS jitter points below `thresholdMeters`.
    public static func filterGpsJitter(_ path: [GeoPoint], thresholdMeters: Double = 5.0) -> [GeoPoint] {
        guard path.count >= 3 else { return path }
        var filtered: [GeoPoint] = [path[0]]
        for i in 1..<(path.count - 1) {
            let prev = filtered[filtered.count - 1]
            let curr = path[i]
            if computeDistanceBetween(lat1: prev.latitude, lng1: prev.longitude, lat2: curr.latitude, lng2: curr.longitude) > thresholdMeters {
                filtered.append(curr)
            }
        }
        filtered.append(path[path.count - 1])
        return filtered
    }

    /// Ported from data_processor.py: deduplicates by timestamp, sorts ascending, and filters jitter.
    public static func sanitizeHistoryBatch(_ batch: [GeoPoint]) -> [GeoPoint] {
        guard !batch.isEmpty else { return [] }
        var uniqueByTs: [TimeInterval: GeoPoint] = [:]
        for p in batch {
            uniqueByTs[p.timestamp] = p
        }
        let sorted = uniqueByTs.values.sorted { $0.timestamp < $1.timestamp }
        return filterGpsJitter(sorted)
    }
}
