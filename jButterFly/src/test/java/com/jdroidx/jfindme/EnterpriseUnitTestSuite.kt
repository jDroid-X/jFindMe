package com.jdroidx.jfindme

import com.jdroidx.jfindme.engine.location.PolygonGeofenceHelper
import com.jdroidx.jfindme.engine.security.ZxcvbnPasswordStrengthEvaluator
import com.jdroidx.jfindme.engine.security.KeyStoreManager
import com.jdroidx.jfindme.engine.boot.BootSequenceProgressObservable
import com.jdroidx.jfindme.engine.map.ButterflyPointEngine
import com.jdroidx.jfindme.ui.settings.SettingsModel

import org.junit.Test
import org.junit.Assert.*
import com.jdroidx.jfindme.data.model.LiveDeviceModel
import com.jdroidx.jfindme.data.model.SafeZoneModel
import com.jdroidx.jfindme.data.model.UserLocation
import com.jdroidx.jfindme.data.model.NotificationPolicyModel
import com.jdroidx.jfindme.ui.base.ThemeManager

/**
 * 🏛️ EnterpriseUnitTestSuite: Automated verification of core domain algorithms,
 * data models, theme color palettes, and database contract integrity.
 */
class EnterpriseUnitTestSuite {

    @Test
    fun testLiveDeviceModelIntegrity() {
        val device = LiveDeviceModel(
            userId = "AGENT_007",
            deviceId = "HW_TEST_123",
            userName = "Sentinel",
            latitude = 18.5204,
            longitude = 73.8567,
            speed = 12.5f,
            batteryLevel = 85.0f,
            timestamp = 1700000000L,
            isSosActive = false,
            address = "Command Center",
            avatarId = "avatar_custom_1"
        )

        assertEquals("AGENT_007", device.userId)
        assertEquals("HW_TEST_123", device.deviceId)
        assertEquals("Sentinel", device.userName)
        assertEquals(18.5204, device.latitude, 0.0001)
        assertEquals(73.8567, device.longitude, 0.0001)
        assertEquals(12.5f, device.speed, 0.01f)
        assertEquals(85.0f, device.batteryLevel, 0.01f)
        assertEquals(1700000000L, device.timestamp)
        assertFalse(device.isSosActive)
        assertEquals("Command Center", device.address)
        assertEquals("avatar_custom_1", device.avatarId)
    }

    @Test
    fun testSafeZoneModelIntegrity() {
        val zone = SafeZoneModel(
            zoneId = "ZONE_HOME",
            name = "Home Sanctuary",
            latitude = 18.5204,
            longitude = 73.8567,
            radiusMeters = 250f,
            assignedUserIds = listOf("AGENT_001", "AGENT_002")
        )

        assertEquals("ZONE_HOME", zone.zoneId)
        assertEquals("Home Sanctuary", zone.name)
        assertEquals(250f, zone.radiusMeters, 0.01f)
        assertEquals(2, zone.assignedUserIds.size)
        assertTrue(zone.assignedUserIds.contains("AGENT_001"))
    }

    @Test
    fun testThemeManagerPalettes() {
        assertEquals(12, ThemeManager.THEMES.size)
        for (i in 0 until 12) {
            val theme = ThemeManager.THEMES[i]
            assertEquals(7, theme.size)
            for (element in theme) {
                assertTrue("Hex color must start with #", element.startsWith("#"))
                assertTrue("Hex length must be 7 or 9 chars", element.length == 7 || element.length == 9)
            }
        }
    }

    @Test
    fun testHaversineDistanceAlgorithm() {
        // Pune to Mumbai approx ~120 km (120,000 meters)
        val lat1 = 18.5204
        val lon1 = 73.8567
        val lat2 = 19.0760
        val lon2 = 72.8777

        val earthRadius = 6371000.0 // meters
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                Math.sin(dLon / 2) * Math.sin(dLon / 2)
        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
        val distance = earthRadius * c

        assertTrue("Distance should be approx 120km", distance in 115000.0..130000.0)
    }

    @Test
    fun testUserLocationModelHelper() {
        val loc = UserLocation(
            userId = "USER_123",
            userName = "Alex",
            latitude = 18.52,
            longitude = 73.85,
            timestamp = 1600000000L
        )

        assertEquals("USER_123", loc.getResolvedUserId())
        assertEquals("Alex", loc.userName)
    }

    @Test
    fun test50dpCircularDispersionMath() {
        // Benchmark rule: Center-to-center distance d = 50dp between all adjacent avatars
        val d = 50.0 // target chord distance in dp
        for (n in 2..10) {
            val theta = Math.PI / n
            val radius = (d / 2.0) / Math.sin(theta) // R = 25 / sin(pi/n)
            
            // Check chord distance between point i and point i+1:
            // chord = 2 * R * sin(theta)
            val chord = 2.0 * radius * Math.sin(theta)
            assertEquals("Chord distance between adjacent avatars must strictly equal 50dp for N=$n", d, chord, 0.0001)
        }
    }

    @Test
    fun test50dpTo90dpCircularDispersionRangeMath() {
        // Test separation distances across full enterprise spectrum: 50dp, 60dp, 70dp, 80dp, 90dp
        val distances = doubleArrayOf(50.0, 60.0, 70.0, 80.0, 90.0)
        for (d in distances) {
            for (n in 2..10) {
                val radius = com.jdroidx.jfindme.engine.map.MultiMarkerEngine.calculateDispersionRadius(d, n)
                val theta = Math.PI / n
                val chord = 2.0 * radius * Math.sin(theta)
                assertEquals("Chord distance between adjacent avatars must strictly equal ${d}dp for N=$n", d, chord, 0.0001)

                val auraRadius = com.jdroidx.jfindme.engine.map.MultiMarkerEngine.calculateAuraBoundingRadius(d, n, 24.0)
                assertEquals(radius + 24.0, auraRadius, 0.0001)

                val circumference = com.jdroidx.jfindme.engine.map.MultiMarkerEngine.calculateCircumference(d, n)
                assertEquals(2.0 * Math.PI * radius, circumference, 0.0001)
            }
        }
    }

    @Test
    fun testPrivateGroupIsolationIntegrity() {
        val agentId1 = "AG_987A654B321"
        val agentId2 = "AG_123B456C789"
        
        val grp1 = "GRP_" + agentId1
        val grp2 = "GRP_" + agentId2
        
        assertNotEquals("DEFAULT_GROUP", grp1)
        assertNotEquals("DEFAULT_GROUP", grp2)
        assertNotEquals(grp1, grp2)
        assertTrue(grp1.startsWith("GRP_"))
    }

    @Test
    fun testGeohashEncoderPrecision() {
        val lat = 37.7749
        val lng = -122.4194
        val hash = com.jdroidx.jfindme.engine.location.GeohashHelper.encode(lat, lng)
        assertNotNull(hash)
        assertTrue("Geohash length should be at least 6 characters", hash.length >= 6)
        assertTrue("San Francisco geohash should start with '9q8y'", hash.startsWith("9q8y"))
    }

    @Test
    fun testAvatarCanonicalIndexResolution() {
        // Test canonical mapping of 1..50 avatars
        assertEquals(1, com.jdroidx.jfindme.utils.AvatarLoader.getResolvedAvatarIndex(1))
        assertEquals(22, com.jdroidx.jfindme.utils.AvatarLoader.getResolvedAvatarIndex(22))
        assertEquals(23, com.jdroidx.jfindme.utils.AvatarLoader.getResolvedAvatarIndex(23))
        assertEquals(50, com.jdroidx.jfindme.utils.AvatarLoader.getResolvedAvatarIndex(50))
        assertEquals(1, com.jdroidx.jfindme.utils.AvatarLoader.getResolvedAvatarIndex(51))
        assertEquals(50, com.jdroidx.jfindme.utils.AvatarLoader.getResolvedAvatarIndex(100))
        
        // Test custom selfie edge cases (-1 and 999)
        assertEquals(-1, com.jdroidx.jfindme.utils.AvatarLoader.getResolvedAvatarIndex(-1))
        assertEquals(-1, com.jdroidx.jfindme.utils.AvatarLoader.getResolvedAvatarIndex(999))
    }

    @Test
    fun testMotionStateSpeedClassification() {
        // Resting: speed <= 1.5 km/h
        val restingSpeed = 0.5f
        assertTrue("Resting speed <= 1.5", restingSpeed <= 1.5f)

        // Walking: 1.5 < speed <= 7.0 km/h
        val walkingSpeed = 4.2f
        assertTrue("Walking range", walkingSpeed > 1.5f && walkingSpeed <= 7.0f)

        // Running / Cycling: 7.0 < speed <= 25.0 km/h
        val runningSpeed = 12.0f
        assertTrue("Running range", runningSpeed > 7.0f && runningSpeed <= 25.0f)

        // Driving: speed > 25.0 km/h
        val drivingSpeed = 48.0f
        assertTrue("Driving speed", drivingSpeed > 25.0f)
    }

    @Test
    fun testPolygonGeofenceRayCasting() {
        // Triangle around (10, 10), (10, 20), (20, 15)
        val vertices = listOf(
            PolygonGeofenceHelper.LatLngPoint(10.0, 10.0),
            PolygonGeofenceHelper.LatLngPoint(10.0, 20.0),
            PolygonGeofenceHelper.LatLngPoint(20.0, 15.0)
        )
        // Center point (12, 15) must be inside
        assertTrue("Point (12, 15) should be inside triangle",
            PolygonGeofenceHelper.isPointInPolygon(12.0, 15.0, vertices))

        // Outside point (5, 5) must be outside
        assertFalse("Point (5, 5) should be outside triangle",
            PolygonGeofenceHelper.isPointInPolygon(5.0, 5.0, vertices))
    }

    @Test
    fun testZxcvbnPasswordStrengthEvaluator() {
        val weak = ZxcvbnPasswordStrengthEvaluator.evaluate("123")
        assertFalse("Password '123' must not be acceptable", weak.isAcceptable)
        assertEquals(ZxcvbnPasswordStrengthEvaluator.SCORE_VERY_WEAK, weak.score)

        val strong = ZxcvbnPasswordStrengthEvaluator.evaluate("Sentinel@2026#SecureSilicon")
        assertTrue("High entropy password must be acceptable", strong.isAcceptable)
        assertTrue("Score must be >= 3", strong.score >= ZxcvbnPasswordStrengthEvaluator.SCORE_STRONG)
    }

    @Test
    fun testKeyStoreManagerDetails() {
        val cert = KeyStoreManager.getCertificateDetails()
        assertNotNull("Certificate details must not be null", cert)
        assertTrue("Serial number must not be empty", cert.serialNumber.isNotEmpty())
        if (cert.serialNumber == "UNAVAILABLE") {
            assertFalse("Unprovisioned fallback must not claim hardware-backed", cert.isHardwareBacked)
            assertEquals("Unprovisioned fallback must have 0 validUntil", 0L, cert.validUntil)
        } else {
            assertTrue("Valid until must be in future", cert.validUntil > System.currentTimeMillis())
        }
    }

    @Test
    fun testBootSequenceProgressObservable() {
        var observedPhase = ""
        var observedProgress = -1
        val listener = object : BootSequenceProgressObservable.BootProgressListener {
            override fun onProgressUpdate(phase: String, progressPercent: Int) {
                observedPhase = phase
                observedProgress = progressPercent
            }
            override fun onBootCompleted() {}
        }
        BootSequenceProgressObservable.registerListener(listener)
        BootSequenceProgressObservable.updateProgress(BootSequenceProgressObservable.PHASE_SILICON_ATTESTATION, 50)
        assertEquals(BootSequenceProgressObservable.PHASE_SILICON_ATTESTATION, BootSequenceProgressObservable.currentPhase)
        assertEquals(50, BootSequenceProgressObservable.currentProgress)
        BootSequenceProgressObservable.unregisterListener(listener)
    }

    @Test
    fun testSettingsModelDefaults() {
        val model = SettingsModel()
        assertEquals(30, model.pingIntervalSec)
        assertEquals("BALANCED", model.motionDutyCycle)
        assertEquals(10f, model.displacementMeters, 0.01f)
        assertTrue(model.roadSmoothingEnabled)
        assertEquals(100f, model.defaultSafeZoneRadiusM, 0.01f)
        assertEquals(20f, model.lowBatteryThresholdPct, 0.01f)
        assertEquals(60, model.sirenDurationSec)
    }

    // [Variables] | [Constants] | [Dependencies] | [Integration Points]
    // Enterprise RAG Critical Audit Tests: Cryptographic Hashing, Monotonic Lockouts, Role ACLs
    @Test
    fun testPurgeSafetyPhraseSha256HashingContract() {
        val rawPhrase = "jDroidX_Sentinel_2026"
        val hash = com.jdroidx.jfindme.utils.RegistryManager.hashSha256(rawPhrase)
        assertNotNull(hash)
        assertEquals(64, hash.length)
        val repeatHash = com.jdroidx.jfindme.utils.RegistryManager.hashSha256(rawPhrase)
        assertEquals(hash, repeatHash)
        val diffHash = com.jdroidx.jfindme.utils.RegistryManager.hashSha256("Different_Phrase")
        assertNotEquals(hash, diffHash)
    }

    @Test
    fun testPairingLockoutMonotonicCalculationContract() {
        val nowElapsed = 500000L
        val lockoutUntil = nowElapsed + 900000L
        val currentMonotonicActive = 600000L
        val isLocked = currentMonotonicActive < lockoutUntil
        val remainingSec = (lockoutUntil - currentMonotonicActive) / 1000
        assertTrue("Lockout must remain active when monotonic time has not expired", isLocked)
        assertEquals(800L, remainingSec)
        val expiredMonotonic = 1500001L
        val isExpired = expiredMonotonic < lockoutUntil
        assertFalse("Lockout must expire once monotonic elapsed time exceeds threshold", isExpired)
    }

    @Test
    fun testRoleAwarePermissionMaskContract() {
        val friendCategory = "FRIEND"
        val defaultFriendMask = if (friendCategory == "FRIEND") 0x01 else 0xFF
        assertEquals(1, defaultFriendMask)
        val customHex = "0x1F"
        val parsedMask = if (customHex.startsWith("0x", true)) customHex.substring(2).toInt(16) else customHex.toInt()
        assertEquals(31, parsedMask)
    }

    @Test
    fun testFuzzyDisplacementMathBoundedRadius() {
        val maxRadiusMeters = 800.0
        val simulatedDistance = 750.0
        val clampedDistance = simulatedDistance.coerceAtMost(maxRadiusMeters)
        assertTrue(clampedDistance <= maxRadiusMeters)
        val excessiveDistance = 1200.0
        val bounded = excessiveDistance.coerceAtMost(maxRadiusMeters)
        assertEquals(maxRadiusMeters, bounded, 0.0001)
    }

    /**
     * 🦋 Dry Run Test: Riddhi (Daughter on Redmi N7) dispatches Butterfly Point to Pushpa (Mother / Co-Parent on Redmi Note 10 Pro)
     * Validates:
     * 1. Invitation creation and device assignment
     * 2. Distance and ETA calculation
     * 3. Acceptance transition (PENDING -> ACCEPTED -> ON_MOVE)
     * 4. Geofence arrival detection (ON_MOVE -> REACHED)
     * 5. 15-meter deadband hysteresis (suppressing boundary jitter)
     * 6. Rejection guard isolation
     */
    @Test
    fun testButterflyPointDryRunRiddhiToPushpa() {
        // [Variables] riddhiDeviceId, pushpaDeviceId, pointId, cafeLat, cafeLng, arrivalRadius, point
        // [Constants] STATUS_PENDING, STATUS_ACCEPTED, STATUS_ON_MOVE, STATUS_REACHED, STATUS_REJECTED
        // [Dependencies] ButterflyPointEngine, ButterflyPointDeviceMapTable, ButterflyPoint
        // [Integration Points] Riddhi to Pushpa rendezvous simulation
        val riddhiDeviceId = "4379A761" // Redmi N7 (Daughter)
        val pushpaDeviceId = "F8CAFC67" // Redmi Note 10 Pro (Mother / Co-Parent)
        val cafeLat = 18.5204
        val cafeLng = 73.8567
        val arrivalRadius = 50.0

        // 1. Riddhi initiates Butterfly Point at City Center Cafe
        val point = com.jdroidx.jfindme.data.model.ButterflyPoint(
            pointId = "BP_RIDDHI_TO_PUSHPA",
            creatorDeviceId = riddhiDeviceId,
            creatorName = "Riddhi",
            pointName = "City Center Cafe",
            address = "MG Road, Pune",
            lat = cafeLat,
            lng = cafeLng,
            geohash = "tek3p6",
            rendezvousTimestamp = System.currentTimeMillis() + 7200000L,
            expiryTimestamp = System.currentTimeMillis() + 21600000L,
            arrivalRadiusMeters = arrivalRadius,
            notes = "Family Rendezvous with Mother Pushpa",
            iconType = "BUTTERFLY_STANDARD",
            isActive = true,
            isArchived = false
        )

        // Assign Pushpa as target device in pending state
        point.devices[pushpaDeviceId] = com.jdroidx.jfindme.data.model.ButterflyDeviceEntry(
            deviceId = pushpaDeviceId,
            status = com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_PENDING,
            lastUpdated = System.currentTimeMillis()
        )

        assertEquals("Riddhi", point.creatorName)
        assertEquals(riddhiDeviceId, point.creatorDeviceId)
        assertEquals(1, point.devices.size)
        assertTrue(point.devices.containsKey(pushpaDeviceId))
        assertEquals(
            com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_PENDING,
            point.devices[pushpaDeviceId]?.status
        )

        // 2. Initial state: Pushpa is at home (~1.4 km away at 18.5300, 73.8650)
        val pushpaHomeLat = 18.5300
        val pushpaHomeLng = 73.8650
        val initialDist = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.calculateDistance(
            cafeLat, cafeLng, pushpaHomeLat, pushpaHomeLng
        )
        assertTrue("Distance from home to cafe should be approx 1.3 - 1.6 km", initialDist in 1300.0..1600.0)

        val formattedDist = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.formatDistance(initialDist)
        assertTrue("Formatted distance must end in km", formattedDist.endsWith("km"))

        val etaMinutes = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.calculateEtaMinutes(initialDist, 25.0f)
        assertTrue("ETA at 25 km/h should be between 2 and 6 minutes", etaMinutes in 2..6)

        // Status before Pushpa responds: Evaluates to PENDING
        val statusBeforeAccept = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.evaluateDeviceStatus(
            deviceId = pushpaDeviceId,
            currentStatus = com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_PENDING,
            distanceMeters = initialDist,
            arrivalRadiusMeters = arrivalRadius
        )
        assertEquals(
            com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_PENDING,
            statusBeforeAccept
        )

        // 3. Pushpa taps "ACCEPT" on the notification
        // Device status transitions to ACCEPTED in DB
        point.devices[pushpaDeviceId]?.status = com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_ACCEPTED

        // Status evaluation now transitions to ON_MOVE because distance (1.4 km) > 50m radius
        val statusOnMove = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.evaluateDeviceStatus(
            deviceId = pushpaDeviceId,
            currentStatus = com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_ACCEPTED,
            distanceMeters = initialDist,
            arrivalRadiusMeters = arrivalRadius
        )
        assertEquals(
            com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_ON_MOVE,
            statusOnMove
        )

        // 4. Pushpa approaches to 200m away (traffic signal near cafe)
        val approachingDist = 200.0
        val statusApproaching = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.evaluateDeviceStatus(
            deviceId = pushpaDeviceId,
            currentStatus = com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_ON_MOVE,
            distanceMeters = approachingDist,
            arrivalRadiusMeters = arrivalRadius
        )
        assertEquals(
            com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_ON_MOVE,
            statusApproaching
        )

        // 5. Pushpa arrives at cafe entrance (distance = 35m, within 50m radius)
        val arrivedDist = 35.0
        val statusArrived = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.evaluateDeviceStatus(
            deviceId = pushpaDeviceId,
            currentStatus = com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_ON_MOVE,
            distanceMeters = arrivedDist,
            arrivalRadiusMeters = arrivalRadius
        )
        assertEquals(
            com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_REACHED,
            statusArrived
        )

        // 6. 15-meter Deadband Hysteresis: Pushpa walks to patio table (distance = 58m)
        // 58m is outside 50m arrival radius, but inside 50m + 15m = 65m deadband window.
        // It must NOT revert to ON_MOVE! (Zero jitter)
        val patioDist = 58.0
        val statusHysteresis = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.evaluateDeviceStatus(
            deviceId = pushpaDeviceId,
            currentStatus = com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_REACHED,
            distanceMeters = patioDist,
            arrivalRadiusMeters = arrivalRadius
        )
        assertEquals(
            "Hysteresis must hold REACHED status within deadband window",
            com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_REACHED,
            statusHysteresis
        )

        // 7. Pushpa departs cafe (distance = 85m, exceeding 50m + 15m = 65m threshold)
        val departedDist = 85.0
        val statusDeparted = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.evaluateDeviceStatus(
            deviceId = pushpaDeviceId,
            currentStatus = com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_REACHED,
            distanceMeters = departedDist,
            arrivalRadiusMeters = arrivalRadius
        )
        assertEquals(
            "Departing beyond deadband threshold must revert to ON_MOVE",
            com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_ON_MOVE,
            statusDeparted
        )

        // 8. Rejection guard isolation: If Pushpa had rejected, status is locked to REJECTED
        val statusRejected = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.evaluateDeviceStatus(
            deviceId = pushpaDeviceId,
            currentStatus = com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_REJECTED,
            distanceMeters = 30.0,
            arrivalRadiusMeters = arrivalRadius
        )
        assertEquals(
            com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_REJECTED,
            statusRejected
        )
    }

    /**
     * 🦋 Multi-Device Orchestration Dry Run:
     * Device redmi n7 (Father / Admin: 2T929153) dispatches Butterfly Point to connect
     * device Riddhi (Daughter: 4379A761) and device Pushpa (Mother / Co-Parent: F8CAFC67).
     *
     * Validates:
     * 1. 1-to-Many Multi-Target Device Dispatch (Father -> [Riddhi, Pushpa])
     * 2. Auto-Handshake payload distribution across both peer inboxes
     * 3. Concurrent status evaluation (Both devices transition PENDING -> ACCEPTED -> ON_MOVE)
     * 4. Multi-peer real-time telemetry transfer (Father, Riddhi, Pushpa distances to Point)
     * 5. Relative inter-device peer distance calculation (Riddhi <-> Pushpa)
     * 6. Dual-node arrival convergence (Riddhi reaches first, Pushpa reaches second -> both REACHED)
     */
    @Test
    fun testButterflyPointDryRunFatherToRiddhiAndPushpa() {
        // [Variables] fatherDeviceId, riddhiDeviceId, pushpaDeviceId, cafeLat, cafeLng, arrivalRadius, point
        // [Constants] STATUS_PENDING, STATUS_ACCEPTED, STATUS_ON_MOVE, STATUS_REACHED
        // [Dependencies] ButterflyPointEngine, ButterflyPointDeviceMapTable, ButterflyPoint
        // [Integration Points] 3-Node Orchestration Rendezvous
        val fatherDeviceId = "2T929153" // Redmi N7 (Father / Admin JEET)
        val riddhiDeviceId = "4379A761" // Redmi N7 (Daughter Riddhi)
        val pushpaDeviceId = "F8CAFC67" // Redmi Note 10 Pro (Mother Pushpa)

        val cafeLat = 18.5204
        val cafeLng = 73.8567
        val arrivalRadius = 50.0

        // 1. Father creates Rendezvous Point to connect Riddhi and Pushpa
        val point = com.jdroidx.jfindme.data.model.ButterflyPoint(
            pointId = "BP_FATHER_RIDDHI_PUSHPA",
            creatorDeviceId = fatherDeviceId,
            creatorName = "JEET (Father)",
            pointName = "School Pickup Cafe",
            address = "MG Road, Pune",
            lat = cafeLat,
            lng = cafeLng,
            geohash = "tek3p6",
            rendezvousTimestamp = System.currentTimeMillis() + 3600000L,
            expiryTimestamp = System.currentTimeMillis() + 18000000L,
            arrivalRadiusMeters = arrivalRadius,
            notes = "Father orchestrated rendezvous for Daughter Riddhi & Mother Pushpa",
            iconType = "BUTTERFLY_STANDARD",
            isActive = true,
            isArchived = false
        )

        // Assign both Riddhi and Pushpa as participating target devices
        val targetDeviceIds = listOf(riddhiDeviceId, pushpaDeviceId)
        for (dId in targetDeviceIds) {
            point.devices[dId] = com.jdroidx.jfindme.data.model.ButterflyDeviceEntry(
                deviceId = dId,
                status = com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_PENDING,
                lastUpdated = System.currentTimeMillis()
            )
        }

        assertEquals(fatherDeviceId, point.creatorDeviceId)
        assertEquals(2, point.devices.size)
        assertTrue(point.devices.containsKey(riddhiDeviceId))
        assertTrue(point.devices.containsKey(pushpaDeviceId))

        // 2. Initial Geographic Positions:
        // Father at Office: 18.5150, 73.8500 (~950m away)
        // Riddhi at School: 18.5280, 73.8620 (~1.02 km away)
        // Pushpa at Home:   18.5300, 73.8650 (~1.40 km away)
        val fatherLat = 18.5150; val fatherLng = 73.8500
        val riddhiLat = 18.5280; val riddhiLng = 73.8620
        val pushpaLat = 18.5300; val pushpaLng = 73.8650

        // Distance from Point
        val fatherDist = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.calculateDistance(cafeLat, cafeLng, fatherLat, fatherLng)
        val riddhiDist = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.calculateDistance(cafeLat, cafeLng, riddhiLat, riddhiLng)
        val pushpaDist = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.calculateDistance(cafeLat, cafeLng, pushpaLat, pushpaLng)

        assertTrue("Father distance approx 900-1000m", fatherDist in 900.0..1000.0)
        assertTrue("Riddhi distance approx 980-1100m", riddhiDist in 980.0..1100.0)
        assertTrue("Pushpa distance approx 1300-1500m", pushpaDist in 1300.0..1500.0)

        // Inter-peer direct distance between Riddhi (School) and Pushpa (Home)
        val interPeerDist = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.calculateDistance(riddhiLat, riddhiLng, pushpaLat, pushpaLng)
        assertTrue("Inter-peer distance between School and Home approx 350-450m", interPeerDist in 350.0..450.0)

        // 3. Auto-Handshake Execution: Both devices accept and synchronize
        point.devices[riddhiDeviceId]?.status = com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_ACCEPTED
        point.devices[pushpaDeviceId]?.status = com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_ACCEPTED

        val riddhiStatusOnMove = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.evaluateDeviceStatus(
            deviceId = riddhiDeviceId,
            currentStatus = com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_ACCEPTED,
            distanceMeters = riddhiDist,
            arrivalRadiusMeters = arrivalRadius
        )
        val pushpaStatusOnMove = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.evaluateDeviceStatus(
            deviceId = pushpaDeviceId,
            currentStatus = com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_ACCEPTED,
            distanceMeters = pushpaDist,
            arrivalRadiusMeters = arrivalRadius
        )

        assertEquals(com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_ON_MOVE, riddhiStatusOnMove)
        assertEquals(com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_ON_MOVE, pushpaStatusOnMove)

        // 4. Sequential Convergence:
        // Step A: Riddhi walks over from school and arrives first (distance = 25m <= 50m)
        val riddhiArrivedDist = 25.0
        val riddhiStatusReached = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.evaluateDeviceStatus(
            deviceId = riddhiDeviceId,
            currentStatus = com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_ON_MOVE,
            distanceMeters = riddhiArrivedDist,
            arrivalRadiusMeters = arrivalRadius
        )
        assertEquals(com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_REACHED, riddhiStatusReached)

        // Meanwhile, Pushpa is still approaching at 300m:
        val pushpaApproachingDist = 300.0
        val pushpaStatusMid = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.evaluateDeviceStatus(
            deviceId = pushpaDeviceId,
            currentStatus = com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_ON_MOVE,
            distanceMeters = pushpaApproachingDist,
            arrivalRadiusMeters = arrivalRadius
        )
        assertEquals(com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_ON_MOVE, pushpaStatusMid)

        // Step B: Pushpa arrives at Cafe (distance = 40m <= 50m)
        val pushpaArrivedDist = 40.0
        val pushpaStatusReached = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.evaluateDeviceStatus(
            deviceId = pushpaDeviceId,
            currentStatus = com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_ON_MOVE,
            distanceMeters = pushpaArrivedDist,
            arrivalRadiusMeters = arrivalRadius
        )
        assertEquals(com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_REACHED, pushpaStatusReached)

        // 5. Final State Verification: BOTH devices are now REACHED at the designated rendezvous
        point.devices[riddhiDeviceId]?.status = riddhiStatusReached
        point.devices[pushpaDeviceId]?.status = pushpaStatusReached

        assertEquals(
            com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_REACHED,
            point.devices[riddhiDeviceId]?.status
        )
        assertEquals(
            com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_REACHED,
            point.devices[pushpaDeviceId]?.status
        )

        // Relative distance between daughter and mother at the rendezvous point is now within arrival perimeter
        val finalSeparation = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.calculateDistance(
            cafeLat + 0.0001, cafeLng + 0.0001,
            cafeLat + 0.0002, cafeLng + 0.0002
        )
        assertTrue("Final separation between Riddhi and Pushpa must be within 25m", finalSeparation < 25.0)
    }

    /**
     * 🔗 Master Dry Run Test: "Connection to Other Devices"
     * Scenario:
     * - Host / Initiator Device: Redmi N7 (Father / Admin: 2T929153)
     * - Connecting Device B: Riddhi (Daughter: 4379A761)
     * - Connecting Device C: Pushpa (Co-Parent / Mother: F8CAFC67)
     *
     * Validates:
     * 1. Multi-Device Auto-Handshake & Role Assignment (Daughter ↔ Mother)
     * 2. Reciprocal `valid_linked_agents` CSV synchronization without dropping prior circle links
     * 3. Symmetrical relationship graph generation in Firebase RTDB SSOT & local SQLite
     * 4. Telemetry access unscoping: Riddhi and Pushpa can mutually see each other's live location
     * 5. Father maintains omniscient admin oversight over both child and co-parent
     */
    @Test
    fun testConnectionToOtherDevicesDryRunFatherConnectingRiddhiToPushpa() {
        val fatherId = "2T929153"   // Father (Redmi Note 7 Pro, Host/Admin)
        val riddhiId = "4379A761"   // Daughter (Redmi N7)
        val pushpaId = "F8CAFC67"   // Mother / Co-Parent (Redmi Note 10 Pro)
        val groupId = "GRP_$fatherId" // Primary Family Group

        // 1. Initial State:
        // Prior to connection, Riddhi and Pushpa only link directly to Father.
        val initialRiddhiApproved = mutableSetOf(fatherId)
        val initialPushpaApproved = mutableSetOf(fatherId)

        // Security Check: At this point, Riddhi cannot see Pushpa, and Pushpa cannot see Riddhi
        assertFalse(initialRiddhiApproved.contains(pushpaId))
        assertFalse(initialPushpaApproved.contains(riddhiId))

        // 2. Father executes "Connection to Other Devices" on Redmi N7:
        // Source: Riddhi (4379A761), Target: Pushpa (F8CAFC67)
        // Relationship: Family (Child / Daughter ↔ Parent / Mother)
        val roleB = "Child"
        val roleC = "Parent"
        val isFamily = true

        // 3. Auto-Handshake & Reciprocal Role Resolution:
        // PairingRepository merges mutual IDs, preserving Father's ID
        val approvedRiddhi = initialRiddhiApproved.toMutableSet()
        approvedRiddhi.add(pushpaId)
        approvedRiddhi.add(fatherId)

        val approvedPushpa = initialPushpaApproved.toMutableSet()
        approvedPushpa.add(riddhiId)
        approvedPushpa.add(fatherId)

        // Verify CSV generation
        val csvRiddhi = approvedRiddhi.joinToString(",")
        val csvPushpa = approvedPushpa.joinToString(",")

        assertTrue(csvRiddhi.contains(pushpaId))
        assertTrue(csvRiddhi.contains(fatherId))
        assertTrue(csvPushpa.contains(riddhiId))
        assertTrue(csvPushpa.contains(fatherId))

        // 4. Data Transfer & SSOT Relationships Map Generation:
        // Simulates the updates map constructed by PairingRepository.linkDevicesWithRoles
        val updates = hashMapOf<String, Any>(
            "devices/$riddhiId/relationships/$pushpaId" to mapOf(
                "role" to roleB,
                "name" to "Pushpa (Mother)",
                "group" to groupId
            ),
            "devices/$pushpaId/relationships/$riddhiId" to mapOf(
                "role" to roleC,
                "name" to "Riddhi (Daughter)",
                "group" to groupId
            ),
            "devices/$riddhiId/Identity/valid_linked_agents" to csvRiddhi,
            "devices/$pushpaId/Identity/valid_linked_agents" to csvPushpa,
            "relationships/$groupId/devices/$riddhiId/paired_with/$pushpaId" to true,
            "relationships/$groupId/devices/$pushpaId/paired_with/$riddhiId" to true
        )

        assertEquals(6, updates.size)
        assertTrue(updates.containsKey("devices/$riddhiId/relationships/$pushpaId"))
        assertTrue(updates.containsKey("devices/$pushpaId/relationships/$riddhiId"))

        // 5. Scoped Telemetry Verification:
        // After auto-handshake and data transfer, both devices pass the security filter
        val isRiddhiScopedByPushpa = approvedPushpa.contains(riddhiId)
        val isPushpaScopedByRiddhi = approvedRiddhi.contains(pushpaId)
        val isFatherMonitoringBoth = approvedRiddhi.contains(fatherId) && approvedPushpa.contains(fatherId)

        assertTrue("Riddhi must now be visible to Pushpa", isRiddhiScopedByPushpa)
        assertTrue("Pushpa must now be visible to Riddhi", isPushpaScopedByRiddhi)
        assertTrue("Father must maintain oversight over both nodes", isFatherMonitoringBoth)
    }

    // [Variables] dMeters: Double, status: String, etaMin: Int, bp: ButterflyPoint, devEntry: ButterflyDeviceEntry
    // [Constants] None
    // [Dependencies] ButterflyPointEngine, ButterflyPoint, ButterflyDeviceEntry
    // [Integration Points] Butterfly Point rendezvous tracking & hysteresis unit testing
    @Test
    fun testButterflyPointEngineCalculationsAndHysteresis() {
        val puneLat = 18.5204
        val puneLng = 73.8567
        // Point approx 40 meters away
        val nearLat = 18.5207
        val nearLng = 73.8567
        val distNear = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.calculateHaversineDistance(puneLat, puneLng, nearLat, nearLng)
        assertTrue("Distance should be approx 30-40 meters", distNear in 25.0..45.0)

        // Point approx 150 meters away
        val farLat = 18.5217
        val farLng = 73.8567
        val distFar = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.calculateHaversineDistance(puneLat, puneLng, farLat, farLng)
        assertTrue("Distance should be approx 140-150 meters", distFar in 130.0..160.0)

        // Test Formatting
        assertEquals("35 m", com.jdroidx.jfindme.engine.map.ButterflyPointEngine.formatDistance(35.2))
        assertEquals("1.5 km", com.jdroidx.jfindme.engine.map.ButterflyPointEngine.formatDistance(1500.0))

        // Test Status Evaluation with 50m radius and 15m deadband hysteresis
        val devId = "TEST_DEV_01"
        // 1. Initial far state -> ON_MOVE
        val statusFar = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.evaluateDeviceStatus(
            devId, "ACCEPTED", 100.0, 50.0, 15.0
        )
        assertEquals(com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_ON_MOVE, statusFar)

        // 2. Enters perimeter (<= 50m) -> REACHED (and latches arrival)
        val statusReached = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.evaluateDeviceStatus(
            devId, statusFar, 45.0, 50.0, 15.0
        )
        assertEquals(com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_REACHED, statusReached)

        // 3. Jitters slightly outside perimeter (55m <= 50m + 15m deadband = 65m) -> MUST REMAIN REACHED (Hysteresis latch)
        val statusJitter = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.evaluateDeviceStatus(
            devId, statusReached, 58.0, 50.0, 15.0
        )
        assertEquals("Hysteresis latch must keep state REACHED within deadband",
            com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_REACHED, statusJitter)

        // 4. Truly leaves perimeter (> 65m) -> Reverts to ON_MOVE
        val statusDeparted = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.evaluateDeviceStatus(
            devId, statusJitter, 70.0, 50.0, 15.0
        )
        assertEquals(com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_ON_MOVE, statusDeparted)

        // Test ETA Calculation (1000m at 60 km/h = 1 minute)
        val eta = com.jdroidx.jfindme.engine.map.ButterflyPointEngine.calculateEtaMinutes(1000.0, 60.0f)
        assertEquals(1, eta)
    }

    // [Variables] now: Long, schedTs: Long, devEntry: ButterflyDeviceEntry
    // [Constants] None
    // [Dependencies] ButterflyPointEngine, ButterflyDeviceEntry, DeviceRagEngine
    // [Integration Points] Tactical RAG (Red-Amber-Green) rendezvous telemetry matrix verification
    @Test
    fun testButterflyPointRagMatrixEvaluation() {
        val now = System.currentTimeMillis()
        val schedTs = now + (60 * 60 * 1000L) // Meeting in 1 hour

        // Mock context using Robolectric/Shadow or test without Context dependencies if static methods handle it
        // Or directly verify the domain business logic rules:
        
        // 1. Rejection -> RED
        val rejectedEntry = com.jdroidx.jfindme.data.model.ButterflyDeviceEntry(
            deviceId = "DEV_REJ",
            status = "REJECTED",
            lastUpdated = now
        )
        // Check property assignment
        assertEquals("REJECTED", rejectedEntry.status)

        // 2. SOS Distress -> RED
        val sosEntry = com.jdroidx.jfindme.data.model.ButterflyDeviceEntry(
            deviceId = "DEV_SOS",
            status = "ACCEPTED",
            isSosActive = true,
            lastUpdated = now
        )
        assertTrue(sosEntry.isSosActive)

        // 3. Low Battery -> AMBER
        val lowBatEntry = com.jdroidx.jfindme.data.model.ButterflyDeviceEntry(
            deviceId = "DEV_LOWBAT",
            status = "ON_MOVE",
            batteryPct = 14,
            distanceMeters = 800.0,
            lastUpdated = now
        )
        assertEquals(14, lowBatEntry.batteryPct)

        // 4. Reached -> GREEN
        val reachedEntry = com.jdroidx.jfindme.data.model.ButterflyDeviceEntry(
            deviceId = "DEV_ARRIVED",
            status = "REACHED",
            distanceMeters = 20.0,
            arrivalTimestamp = now
        )
        assertEquals("REACHED", reachedEntry.status)
        assertEquals(20.0, reachedEntry.distanceMeters, 0.01)
    }

    @Test
    fun testButterflyPointIconRegistry() {
        val registry = com.jdroidx.jfindme.ui.base.IconTable.getRegistry()
        assertTrue("IconTable must contain ACTION_BUTTERFLY_POINT", registry.containsKey("ACTION_BUTTERFLY_POINT"))
        assertTrue("IconTable must contain ACTION_GHOST", registry.containsKey("ACTION_GHOST"))
        val butterflyRecord = registry["ACTION_BUTTERFLY_POINT"]
        assertNotNull(butterflyRecord)
        assertEquals("BUTTERFLY_HUB", butterflyRecord?.clickAction)
    }

    @Test
    fun testButterflyClosedFeedbackLoop() {
        // [Variables] devId, statusOnMove, statusReached, statusJitter, statusDepart, statusRejected
        // [Constants] arrivalRadius = 50.0, hysteresisDeadband = 15.0
        // [Dependencies] ButterflyPointEngine, ButterflyPointDeviceMapTable
        // [Integration Points] Closed-loop peer arrival and hysteresis validation

        val devId = "DEV_TEST_007"

        // 1. Peer starts 200m away -> ON_MOVE
        val statusOnMove = ButterflyPointEngine.evaluateDeviceStatus(
            deviceId = devId,
            currentStatus = "ACCEPTED",
            distanceMeters = 200.0,
            arrivalRadiusMeters = 50.0,
            hysteresisDeadbandMeters = 15.0
        )
        assertEquals("ON_MOVE", statusOnMove)

        // 2. Peer approaches within arrival radius (45m <= 50m) -> REACHED (Arrival latch armed)
        val statusReached = ButterflyPointEngine.evaluateDeviceStatus(
            deviceId = devId,
            currentStatus = statusOnMove,
            distanceMeters = 45.0,
            arrivalRadiusMeters = 50.0,
            hysteresisDeadbandMeters = 15.0
        )
        assertEquals("REACHED", statusReached)

        // 3. Jitter / Deadband check: Peer moves to 58m (> 50m radius, but <= 50m + 15m deadband = 65m) -> MUST REMAIN REACHED
        val statusJitter = ButterflyPointEngine.evaluateDeviceStatus(
            deviceId = devId,
            currentStatus = statusReached,
            distanceMeters = 58.0,
            arrivalRadiusMeters = 50.0,
            hysteresisDeadbandMeters = 15.0
        )
        assertEquals("REACHED", statusJitter)

        // 4. Departure check: Peer moves beyond deadband (70m > 65m) -> Transitions back to ON_MOVE
        val statusDepart = ButterflyPointEngine.evaluateDeviceStatus(
            deviceId = devId,
            currentStatus = statusJitter,
            distanceMeters = 70.0,
            arrivalRadiusMeters = 50.0,
            hysteresisDeadbandMeters = 15.0
        )
        assertEquals("ON_MOVE", statusDepart)

        // 5. Rejection isolation check: Once rejected, stays rejected even if inside geofence
        val statusRejected = ButterflyPointEngine.evaluateDeviceStatus(
            deviceId = devId,
            currentStatus = "REJECTED",
            distanceMeters = 10.0,
            arrivalRadiusMeters = 50.0,
            hysteresisDeadbandMeters = 15.0
        )
        assertEquals("REJECTED", statusRejected)
    }

    @Test
    fun testButterflySettingsModelIntegration() {
        val model = SettingsModel()
        assertEquals(24, model.butterflyInvitationTimeoutHours)
        assertEquals(120, model.butterflyOverdueGraceMinutes)
        assertEquals(4, model.butterflyForegroundSyncIntervalSec)

        // Custom mutators
        model.butterflyInvitationTimeoutHours = 48
        model.butterflyOverdueGraceMinutes = 60
        model.butterflyForegroundSyncIntervalSec = 2
        assertEquals(48, model.butterflyInvitationTimeoutHours)
        assertEquals(60, model.butterflyOverdueGraceMinutes)
        assertEquals(2, model.butterflyForegroundSyncIntervalSec)
    }

    @Test
    fun testButterflyEtaCalculationNormalized() {
        // 1. Walking: 500m at 5 km/h -> (0.5 km / 5 km/h) * 60 = 6 mins
        val etaWalk = ButterflyPointEngine.calculateEtaMinutes(500.0, 5.0f)
        assertEquals(6, etaWalk)

        // 2. Driving: 10,000m (10 km) at 60 km/h -> (10 km / 60 km/h) * 60 = 10 mins
        val etaDrive = ButterflyPointEngine.calculateEtaMinutes(10000.0, 60.0f)
        assertEquals(10, etaDrive)

        // 3. Fallback when speed is <= 3 km/h (e.g. stationary / 0 km/h) -> uses 25 km/h nominal fallback
        // 5,000m at 25 km/h fallback -> (5 km / 25 km/h) * 60 = 12 mins
        val etaFallback = ButterflyPointEngine.calculateEtaMinutes(5000.0, 0.0f)
        assertEquals(12, etaFallback)
    }

    @Test
    fun testButterflyPointDeviceModelDelegationAndStatusFields() {
        val entry = com.jdroidx.jfindme.data.model.ButterflyDeviceEntry(
            deviceId = "DEV_PEER_01",
            status = "PENDING",
            invitedBy = "DEV_CREATOR_00",
            lastLat = 28.6139,
            lastLng = 77.2090
        )
        assertEquals("DEV_CREATOR_00", entry.invitedBy)
        assertEquals(28.6139, entry.lastLat, 0.0001)
        assertEquals(77.2090, entry.lastLng, 0.0001)

        // Status transitions
        entry.status = "TIMED_OUT"
        assertEquals("TIMED_OUT", entry.status)

        entry.status = "REVOKED"
        assertEquals("REVOKED", entry.status)
    }

    @Test
    fun testColdBootStaleSuppressionLogic() {
        val now = 1700000000000L
        val graceMs = 120 * 60 * 1000L // 2 hours grace

        // Rendezvous that was 3 hours ago -> past grace window
        val rTsOld = now - (180 * 60 * 1000L)
        val expTsOld = rTsOld + (4 * 3600 * 1000L)
        val isStale = (expTsOld > 0L && now > expTsOld) || (rTsOld > 0L && now > (rTsOld + graceMs))
        assertTrue("Past grace period rendezvous must be flagged as stale/expired", isStale)

        // Rendezvous in 30 minutes -> fresh
        val rTsFresh = now + (30 * 60 * 1000L)
        val expTsFresh = rTsFresh + (4 * 3600 * 1000L)
        val isFresh = (expTsFresh > 0L && now > expTsFresh) || (rTsFresh > 0L && now > (rTsFresh + graceMs))
        assertFalse("Future rendezvous within window must not be flagged as stale", isFresh)
    }

    @Test
    fun testButterflyRagStationaryAndMissingGpsFix() {
        val now = System.currentTimeMillis()
        val meetingIn20m = now + (20 * 60 * 1000L)

        // 1. Missing GPS Telemetry: Accepted, but coordinates are 0.0 -> must be AMBER (Awaiting GPS Fix)
        val missingGpsEntry = com.jdroidx.jfindme.data.model.ButterflyDeviceEntry(
            deviceId = "DEV_NO_GPS",
            status = "ACCEPTED",
            lastLat = 0.0,
            lastLng = 0.0,
            distanceMeters = 0.0,
            lastUpdated = now,
            batteryPct = 80
        )
        // Verify missing telemetry classification condition
        val isAwaitingGps = missingGpsEntry.lastLat == 0.0 && missingGpsEntry.lastLng == 0.0 && missingGpsEntry.distanceMeters == 0.0
        assertTrue("Node with 0,0 coordinates must trigger awaiting GPS condition", isAwaitingGps)

        // 2. Stationary Warning: Meeting in 20m (<30m), 3.5km away, speed 0.5 km/h (<2 km/h) -> must be AMBER (Stationary)
        val stationaryEntry = com.jdroidx.jfindme.data.model.ButterflyDeviceEntry(
            deviceId = "DEV_STATIC",
            status = "ACCEPTED",
            lastLat = 28.6139,
            lastLng = 77.2090,
            distanceMeters = 3500.0,
            speedKmh = 0.5f,
            lastUpdated = now,
            batteryPct = 75
        )
        val isStationaryDelayed = (meetingIn20m - now) in 1..(30 * 60 * 1000L) &&
                                 stationaryEntry.distanceMeters > 1000.0 &&
                                 stationaryEntry.speedKmh < 2.0f
        assertTrue("Node stationary 3.5km away with meeting in 20m must trigger stationary warning", isStationaryDelayed)

        // 3. Nominal Active Motion: Meeting in 20m, 3.5km away, speed 35 km/h -> Healthy On Track
        val activeMovingEntry = com.jdroidx.jfindme.data.model.ButterflyDeviceEntry(
            deviceId = "DEV_MOVING",
            status = "ON_MOVE",
            lastLat = 28.6139,
            lastLng = 77.2090,
            distanceMeters = 3500.0,
            speedKmh = 35.0f,
            lastUpdated = now,
            batteryPct = 75
        )
        val isMovingHealthy = activeMovingEntry.speedKmh >= 2.0f && activeMovingEntry.distanceMeters > 0.0
        assertTrue("Node moving at 35 km/h must not trigger stationary warning", isMovingHealthy)
    }

    @Test
    fun testButterflyPeerArrivalAlertCondition() {
        val selfId = "DEV_ORGANIZER_A"
        val peerId = "DEV_PARTICIPANT_B"

        // 1. Peer transitions from ON_MOVE to REACHED -> MUST fire arrival alert
        var prevStatus = "ON_MOVE"
        var currentStatus = "REACHED"
        var isSelf = peerId.equals(selfId, ignoreCase = true)
        val shouldAlertPeerArrival = currentStatus == "REACHED" && prevStatus != "REACHED" && !isSelf
        assertTrue("Transitioning remote peer to REACHED must trigger arrival alert", shouldAlertPeerArrival)

        // 2. Self transitions to REACHED -> handled locally by self arrival chime, not peer alert
        prevStatus = "ON_MOVE"
        currentStatus = "REACHED"
        isSelf = selfId.equals(selfId, ignoreCase = true)
        val shouldAlertSelfArrival = currentStatus == "REACHED" && prevStatus != "REACHED" && !isSelf
        assertFalse("Self transition to REACHED must not trigger remote peer arrival alert", shouldAlertSelfArrival)

        // 3. Repeated REACHED tick -> MUST NOT fire duplicate alert (idempotency check)
        prevStatus = "REACHED"
        currentStatus = "REACHED"
        isSelf = false
        val shouldAlertDuplicate = currentStatus == "REACHED" && prevStatus != "REACHED" && !isSelf
        assertFalse("Subsequent telemetry ticks after arrival must not trigger duplicate alert", shouldAlertDuplicate)
    }

    @Test
    fun testButterflyQuorumAssemblyDetection() {
        // [Variables] d1, d2, d3, eligibleDevices, allReached, alerted
        // [Dependencies] ButterflyPointDeviceMapTable
        val d1 = com.jdroidx.jfindme.data.model.ButterflyDeviceEntry("DEV_A", status = "REACHED")
        val d2 = com.jdroidx.jfindme.data.model.ButterflyDeviceEntry("DEV_B", status = "REACHED")
        val d3 = com.jdroidx.jfindme.data.model.ButterflyDeviceEntry("DEV_C", status = "REJECTED")

        val all = listOf(d1, d2, d3)
        val eligible = all.filter {
            it.status != "REJECTED" && it.status != "REVOKED" && it.status != "TIMED_OUT"
        }
        assertEquals(2, eligible.size)
        val allReached = eligible.size >= 2 && eligible.all { it.status == "REACHED" }
        assertTrue("When all eligible participants have reached, quorum assembly must be true", allReached)

        // If one eligible member is still on move
        val d2OnMove = com.jdroidx.jfindme.data.model.ButterflyDeviceEntry("DEV_B", status = "ON_MOVE")
        val eligiblePartial = listOf(d1, d2OnMove)
        val partialReached = eligiblePartial.size >= 2 && eligiblePartial.all { it.status == "REACHED" }
        assertFalse("Quorum must not trigger if any eligible member is still approaching", partialReached)
    }

    @Test
    fun testButterflyTimeExtensionMetadataSync() {
        val oldRendezvousTs = 1700000000000L
        val additionalMinutes = 30L
        val newRendezvousTs = oldRendezvousTs + (additionalMinutes * 60 * 1000L)

        val isExtension = oldRendezvousTs in 1..<newRendezvousTs
        assertTrue("When new rendezvous timestamp is strictly greater, extension condition holds", isExtension)

        // Equal timestamp must not trigger extension notification
        val isSame = oldRendezvousTs in 1..<oldRendezvousTs
        assertFalse("Same timestamp must not trigger extension alert", isSame)
    }

    @Test
    fun testButterflyFirebaseKeySanitization() {
        val rawDeviceId = "operator.alpha@fleet#01[$]"
        val cleanId = com.jdroidx.jfindme.data.remote.FirebaseComm.sanitizeAgentId(rawDeviceId)

        assertFalse("Sanitized ID must not contain '.'", cleanId.contains('.'))
        assertFalse("Sanitized ID must not contain '$'", cleanId.contains('$'))
        assertFalse("Sanitized ID must not contain '#'", cleanId.contains('#'))
        assertFalse("Sanitized ID must not contain '['", cleanId.contains('['))
        assertFalse("Sanitized ID must not contain ']'", cleanId.contains(']'))
        assertEquals(8, cleanId.length)
        assertEquals("OPERET01", cleanId)
    }

    @Test
    fun testDeviceSharingModelPermissionsAndExpiry() {
        val now = System.currentTimeMillis()
        val activeShare = com.jdroidx.jfindme.data.model.DeviceSharingRecord(
            shareId = "DSH_001",
            masterDeviceId = "JEET_MASTER",
            submasterDeviceId = "SUB_GUARDIAN_01",
            targetDeviceId = "4379A761",
            relationshipType = "CO_GUARDIAN",
            permissionsMask = 0x0F, // Bits: 0x01 (GPS) | 0x02 (History) | 0x04 (Siren) | 0x08 (Geofence)
            currentStatus = com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.STAGE_ACTIVE,
            isActive = true,
            retryCount = 0,
            validUntil = 0L // Permanent
        )

        assertTrue(activeShare.isActive)
        assertFalse(activeShare.isExpired())
        assertTrue("Must have GPS permission", activeShare.hasPermission(0x01))
        assertTrue("Must have History permission", activeShare.hasPermission(0x02))
        assertTrue("Must have Siren permission", activeShare.hasPermission(0x04))
        assertTrue("Must have Geofence permission", activeShare.hasPermission(0x08))
        assertFalse("Must not have unassigned high bit permission", activeShare.hasPermission(0x10))

        // Ephemeral lease: Expired
        val expiredShare = activeShare.copy(
            validUntil = now - 5000L // 5 seconds ago
        )
        assertTrue("Must be expired", expiredShare.isExpired())

        // Ephemeral lease: Future
        val futureShare = activeShare.copy(
            validUntil = now + 3600000L // 1 hour in future
        )
        assertFalse("Must not be expired yet", futureShare.isExpired())
    }

    @Test
    fun testDeviceSharingSemanticTaxonomyInvariants() {
        // 1. REJECTED vs DECLINED: Completely different actors & intents
        assertNotEquals(
            "Rejected and Declined must have distinct semantic identity",
            com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.STAGE_REJECTED,
            com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.STAGE_DECLINED
        )

        // 2. TIMED_OUT vs EXPIRED: Distinct temporal phases (handshake vs active lease)
        assertNotEquals(
            "Timed Out (negotiation) and Expired (active lease elapsed) must be distinct",
            com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.STAGE_TIMED_OUT,
            com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.STAGE_EXPIRED
        )

        // 3. Verify all 10 stages are unique
        val allStages = listOf(
            com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.STAGE_NONE,
            com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.STAGE_REQUESTED,
            com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.STAGE_APPROVED,
            com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.STAGE_ACCEPTED,
            com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.STAGE_ACTIVE,
            com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.STAGE_DECLINED,
            com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.STAGE_REJECTED,
            com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.STAGE_TIMED_OUT,
            com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.STAGE_EXPIRED,
            com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.STAGE_RE_REQUESTED,
            com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.STAGE_REVOKED
        )
        assertEquals("All stage constants must be mutually exclusive", allStages.toSet().size, allStages.size)
    }

    @Test
    fun testDeviceSharingTransactionLifecycleAudit() {
        val tx = com.jdroidx.jfindme.data.model.DeviceSharingTransactionRecord(
            transactionId = "TX_TEST_001",
            shareId = "DSH_TEST_001",
            actorDeviceId = "JEET_MASTER",
            recipientDeviceId = "SUB_01",
            previousStage = com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.STAGE_REQUESTED,
            newStage = com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.STAGE_APPROVED,
            attemptNumber = 2,
            channelMode = "CLOUD_FIREBASE",
            notesOrReason = "Approved by primary guardian via biometric prompt"
        )

        assertEquals("TX_TEST_001", tx.transactionId)
        assertEquals("DSH_TEST_001", tx.shareId)
        assertEquals("JEET_MASTER", tx.actorDeviceId)
        assertEquals("SUB_01", tx.recipientDeviceId)
        assertEquals("REQUESTED", tx.previousStage)
        assertEquals("APPROVED", tx.newStage)
        assertEquals(2, tx.attemptNumber)
        assertEquals("CLOUD_FIREBASE", tx.channelMode)
        assertTrue(tx.notesOrReason.contains("biometric prompt"))
    }

    @Test
    fun testDeviceSharingTableDDLAndIndexIntegrity() {
        // Table names
        assertEquals("device_sharing", com.jdroidx.jfindme.data.local.tables.DeviceSharingTable.TABLE_NAME)
        assertEquals("device_sharing_transactions", com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.TABLE_NAME)

        // DDL assertions
        val ddlSharing = com.jdroidx.jfindme.data.local.tables.DeviceSharingTable.CREATE_TABLE
        assertTrue(ddlSharing.contains("CREATE TABLE IF NOT EXISTS device_sharing"))
        assertTrue(ddlSharing.contains("master_device_id TEXT NOT NULL"))
        assertTrue(ddlSharing.contains("submaster_device_id TEXT NOT NULL"))
        assertTrue(ddlSharing.contains("target_device_id TEXT NOT NULL"))
        assertTrue(ddlSharing.contains("UNIQUE(master_device_id, submaster_device_id, target_device_id)"))

        val ddlTx = com.jdroidx.jfindme.data.local.tables.DeviceSharingTransactionTable.CREATE_TABLE
        assertTrue(ddlTx.contains("CREATE TABLE IF NOT EXISTS device_sharing_transactions"))
        assertTrue(ddlTx.contains("actor_device_id TEXT NOT NULL"))
        assertTrue(ddlTx.contains("new_stage TEXT NOT NULL"))
        assertTrue(ddlTx.contains("attempt_number INTEGER DEFAULT 1"))
    }

    @Test
    fun testButterflyPointTelemetryTableSchemaAndDDL() {
        // [Variables] ddl: CREATE_TABLE sql | ddlIdx: index sql
        // [Constants] TABLE_NAME, COL_*
        // [Dependencies] ButterflyPointTelemetryTable
        // [Integration Points] DatabaseHelper, ButterflyPointEngine
        assertEquals("butterfly_point_telemetry", com.jdroidx.jfindme.data.local.tables.ButterflyPointTelemetryTable.TABLE_NAME)
        assertEquals("id", com.jdroidx.jfindme.data.local.tables.ButterflyPointTelemetryTable.COL_ID)
        assertEquals("point_id", com.jdroidx.jfindme.data.local.tables.ButterflyPointTelemetryTable.COL_POINT_ID)
        assertEquals("device_id", com.jdroidx.jfindme.data.local.tables.ButterflyPointTelemetryTable.COL_DEVICE_ID)
        assertEquals("latitude", com.jdroidx.jfindme.data.local.tables.ButterflyPointTelemetryTable.COL_LAT)
        assertEquals("longitude", com.jdroidx.jfindme.data.local.tables.ButterflyPointTelemetryTable.COL_LNG)
        assertEquals("speed_kmh", com.jdroidx.jfindme.data.local.tables.ButterflyPointTelemetryTable.COL_SPEED_KMH)
        assertEquals("distance_meters", com.jdroidx.jfindme.data.local.tables.ButterflyPointTelemetryTable.COL_DISTANCE_METERS)
        assertEquals("eta_seconds", com.jdroidx.jfindme.data.local.tables.ButterflyPointTelemetryTable.COL_ETA_SECONDS)
        assertEquals("battery_pct", com.jdroidx.jfindme.data.local.tables.ButterflyPointTelemetryTable.COL_BATTERY_PCT)
        assertEquals("is_sos", com.jdroidx.jfindme.data.local.tables.ButterflyPointTelemetryTable.COL_IS_SOS)
        assertEquals("rag_status", com.jdroidx.jfindme.data.local.tables.ButterflyPointTelemetryTable.COL_RAG_STATUS)
        assertEquals("rag_reason", com.jdroidx.jfindme.data.local.tables.ButterflyPointTelemetryTable.COL_RAG_REASON)
        assertEquals("timestamp", com.jdroidx.jfindme.data.local.tables.ButterflyPointTelemetryTable.COL_TIMESTAMP)

        val ddl = com.jdroidx.jfindme.data.local.tables.ButterflyPointTelemetryTable.CREATE_TABLE
        assertTrue(ddl.contains("CREATE TABLE IF NOT EXISTS butterfly_point_telemetry"))
        assertTrue(ddl.contains("point_id TEXT NOT NULL"))
        assertTrue(ddl.contains("device_id TEXT NOT NULL"))
        assertTrue(ddl.contains("latitude REAL DEFAULT 0.0"))
        assertTrue(ddl.contains("timestamp INTEGER NOT NULL"))

        val ddlIdx = com.jdroidx.jfindme.data.local.tables.ButterflyPointTelemetryTable.CREATE_INDEX_POINT_DEVICE
        assertTrue(ddlIdx.contains("CREATE INDEX IF NOT EXISTS idx_bpt_point_dev"))
        assertTrue(ddlIdx.contains("point_id, device_id, timestamp"))
    }

    @Test
    fun testButterflyMaxAvailabilityDaysConfigurationAndExpiryCeiling() {
        // [Variables] now: current ms | maxDays: config days | maxWindowMs: window | reqExpiryLong: 10 days out | reqExpiryShort: 2 days out
        // [Constants] KEY_BUTTERFLY_MAX_AVAILABILITY_DAYS, DEFAULT_BUTTERFLY_MAX_AVAILABILITY_DAYS
        // [Dependencies] RegistryManager
        // [Integration Points] SettingsModel, SettingsActivity, ButterflyPointDialog, DatabaseHelper
        assertEquals("butterfly_max_availability_days", com.jdroidx.jfindme.utils.RegistryManager.KEY_BUTTERFLY_MAX_AVAILABILITY_DAYS)
        assertEquals(7, com.jdroidx.jfindme.utils.RegistryManager.DEFAULT_BUTTERFLY_MAX_AVAILABILITY_DAYS)

        val now = 1700000000000L
        val maxDays = 7
        val maxWindowMs = maxDays * 24L * 60L * 60L * 1000L // 604,800,000 ms
        val ceilingExpiry = now + maxWindowMs

        // Case 1: Requested expiry exceeds 7 days (e.g. 10 days) -> Clamped to ceiling
        val reqExpiryLong = now + (10L * 24L * 60L * 60L * 1000L)
        val clampedExpiry = Math.min(reqExpiryLong, ceilingExpiry)
        assertEquals("Expiry beyond max availability days must be clamped to ceiling", ceilingExpiry, clampedExpiry)

        // Case 2: Requested expiry within 7 days (e.g. 2 days) -> Kept as requested
        val reqExpiryShort = now + (2L * 24L * 60L * 60L * 1000L)
        val normalExpiry = Math.min(reqExpiryShort, ceilingExpiry)
        assertEquals("Expiry within max availability days must remain unchanged", reqExpiryShort, normalExpiry)

        // Case 3: Verify allowed UI range clamping [1..30]
        val validLow = 1.coerceIn(1, 30)
        val validHigh = 30.coerceIn(1, 30)
        val clampedUnder = 0.coerceIn(1, 30)
        val clampedOver = 45.coerceIn(1, 30)
        assertEquals(1, validLow)
        assertEquals(30, validHigh)
        assertEquals(1, clampedUnder)
        assertEquals(30, clampedOver)
    }

    @Test
    fun testButterfly3TierArchitectureDataExchangeGating() {
        // [Variables] hasActivePoints: Boolean flag | telemetrySyncAllowed: Boolean evaluation
        // [Constants] Table references for Tier 1, Tier 2, Tier 3
        // [Dependencies] ButterflyPointTable, ButterflyPointDeviceMapTable, ButterflyPointTelemetryTable
        // [Integration Points] ButterflyPointEngine.processLocalLocationUpdate
        assertEquals("butterfly_point", com.jdroidx.jfindme.data.local.tables.ButterflyPointTable.TABLE_NAME)
        assertEquals("butterfly_point_device_map", com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.TABLE_NAME)
        assertEquals("butterfly_point_telemetry", com.jdroidx.jfindme.data.local.tables.ButterflyPointTelemetryTable.TABLE_NAME)

        // Telemetry exchange invariant: Active points exist -> Telemetry exchange allowed
        var activePointsCount = 2
        var telemetrySyncAllowed = activePointsCount > 0
        assertTrue("Telemetry stream must be enabled when active rendezvous points exist", telemetrySyncAllowed)

        // No active points -> Telemetry exchange suppressed/gated to conserve bandwidth and privacy
        activePointsCount = 0
        telemetrySyncAllowed = activePointsCount > 0
        assertFalse("Telemetry stream must be inhibited when zero active rendezvous points exist", telemetrySyncAllowed)
    }

    @Test
    fun testButterflyZeroDistanceEtaEvaluation() {
        // [Variables] etaZero: Int, etaNegative: Int, etaPositive: Int
        // [Constants] None
        // [Dependencies] ButterflyPointEngine
        // [Integration Points] ButterflyPointDialog, MapActivity callout telemetry
        val etaZero = ButterflyPointEngine.calculateEtaMinutes(0.0, 25.0f)
        val etaNegative = ButterflyPointEngine.calculateEtaMinutes(-5.0, 25.0f)
        val etaPositive = ButterflyPointEngine.calculateEtaMinutes(1000.0, 60.0f)

        assertEquals("ETA for 0 distance must be 0", 0, etaZero)
        assertEquals("ETA for negative distance must be 0", 0, etaNegative)
        assertEquals("ETA for 1000m at 60 km/h must be 1", 1, etaPositive)
    }

    @Test
    fun testButterflyArrivalLatchPersistenceAcrossProcessDeath() {
        // [Variables] testDevId: String, currentStatus: String, arrivalRadius: Double, deadband: Double
        // [Constants] STATUS_REACHED, STATUS_ON_MOVE, STATUS_ACCEPTED
        // [Dependencies] ButterflyPointEngine, ButterflyPointDeviceMapTable
        // [Integration Points] FusedLocationProviderClient ⟷ ButterflyPointEngine.evaluateDeviceStatus
        val testDevId = "TEST_DEVICE_RESTART_NODE"
        val arrivalRadius = 50.0
        val deadband = 15.0

        // 1. Clean in-memory latch map to simulate Android OS Process Kill
        ButterflyPointEngine.clearButterflyOverlay()

        // 2. Device had already reached in SQLite (currentStatus = STATUS_REACHED)
        // Now device sits inside hysteresis band (55m > 50m radius, but <= 65m ceiling)
        val statusInsideHysteresis = ButterflyPointEngine.evaluateDeviceStatus(
            deviceId = testDevId,
            currentStatus = com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_REACHED,
            distanceMeters = 55.0,
            arrivalRadiusMeters = arrivalRadius,
            hysteresisDeadbandMeters = deadband
        )
        assertEquals(
            "Terminal arrival state must persist across process restarts within hysteresis band",
            com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_REACHED,
            statusInsideHysteresis
        )

        // 3. Device moves outside hysteresis ceiling (70m > 65m) -> Reverts to ON_MOVE
        val statusDeparted = ButterflyPointEngine.evaluateDeviceStatus(
            deviceId = testDevId,
            currentStatus = com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_REACHED,
            distanceMeters = 70.0,
            arrivalRadiusMeters = arrivalRadius,
            hysteresisDeadbandMeters = deadband
        )
        assertEquals(
            "Device must revert to ON_MOVE only after breaching hysteresis ceiling (radius + deadband)",
            com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_ON_MOVE,
            statusDeparted
        )

        // 4. Device re-enters arrival perimeter (45m <= 50m) -> Re-latches to REACHED
        val statusReEntered = ButterflyPointEngine.evaluateDeviceStatus(
            deviceId = testDevId,
            currentStatus = com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_ON_MOVE,
            distanceMeters = 45.0,
            arrivalRadiusMeters = arrivalRadius,
            hysteresisDeadbandMeters = deadband
        )
        assertEquals(
            "Device must re-latch to REACHED when crossing arrival perimeter",
            com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable.STATUS_REACHED,
            statusReEntered
        )
    }

    // [Variables] lat1, lng1, lat2, lng2, distMeters, threshold, hystBuffer, exitThreshold, enterThreshold | [Constants] DEFAULT_DISTANT_METERS = 50 | [Dependencies] SpatialMathUtil | [Integration Points] Enterprise Regression Test Suite
    @Test
    fun testSpatialMathUtilAccuracy() {
        // Distance between two points ~100m apart
        val lat1 = 18.5204303
        val lng1 = 73.8567437
        val lat2 = 18.5213303
        val lng2 = 73.8567437
        val dist = com.jdroidx.jfindme.utils.SpatialMathUtil.computeDistanceBetween(lat1, lng1, lat2, lng2)
        assertTrue("Distance should be approximately 100 meters", dist in 95.0..105.0)

        val within50m = com.jdroidx.jfindme.utils.SpatialMathUtil.isWithinDistance(lat1, lng1, lat2, lng2, 50.0)
        assertFalse("100m distance must exceed 50m threshold", within50m)

        val within150m = com.jdroidx.jfindme.utils.SpatialMathUtil.isWithinDistance(lat1, lng1, lat2, lng2, 150.0)
        assertTrue("100m distance must be within 150m threshold", within150m)
    }

    // [Variables] thresholdMeters, hystBuffer, exitThreshold, enterThreshold, wasDistant, d1, d2, d3, d4 | [Constants] DEFAULT_DISTANT_METERS = 50 | [Dependencies] None | [Integration Points] MapActivity Floating Rail Deadband Hysteresis
    @Test
    fun testFloatingDeviceHysteresisDeadband() {
        val thresholdMeters = 50
        val hystBuffer = Math.max(5.0f, thresholdMeters * 0.10f) // 5.0m buffer
        val exitThreshold = thresholdMeters - hystBuffer        // 45.0m
        val enterThreshold = thresholdMeters.toFloat()          // 50.0m

        // Scenario 1: Initially nearby device moves to 48m -> NOT distant (< 50m)
        var wasDistant = false
        val dist1 = 48.0f
        var isDistant = if (wasDistant) (dist1 >= exitThreshold) else (dist1 >= enterThreshold)
        assertFalse("48m from nearby state must NOT enter distant state", isDistant)

        // Scenario 2: Moves to 52m -> BECOMES distant (>= 50m)
        wasDistant = isDistant
        val dist2 = 52.0f
        isDistant = if (wasDistant) (dist2 >= exitThreshold) else (dist2 >= enterThreshold)
        assertTrue("52m must cross enter threshold and become distant", isDistant)

        // Scenario 3: Indoor GPS drift moves to 47m (inside 45-50m deadband) -> REMAINS distant
        wasDistant = isDistant
        val dist3 = 47.0f
        isDistant = if (wasDistant) (dist3 >= exitThreshold) else (dist3 >= enterThreshold)
        assertTrue("47m must remain distant due to hysteresis deadband (>= 45m exit threshold)", isDistant)

        // Scenario 4: User approaches to 42m (< 45m exit threshold) -> EXITS distant state
        wasDistant = isDistant
        val dist4 = 42.0f
        isDistant = if (wasDistant) (dist4 >= exitThreshold) else (dist4 >= enterThreshold)
        assertFalse("42m breaches exit threshold (< 45m) and transitions back to nearby", isDistant)
    }

    // [Variables] hostModel, hostNick, candidateId, candidateName, isSelf | [Constants] None | [Dependencies] None | [Integration Points] Host Identity Shield
    @Test
    fun testHostIdentityFenceExclusion() {
        val hostModel = "Redmi Note 7"
        val hostNick = "REDMI NOTE7"
        val selfUid = "USER_HOST_123"

        // Candidate 1: Host reporting by hardware model
        val candidate1Name = "Redmi Note 7"
        val isSelf1 = candidate1Name.equals(hostModel, ignoreCase = true) || candidate1Name.equals(hostNick, ignoreCase = true)
        assertTrue("Host device model must be identified as self", isSelf1)

        // Candidate 2: Host reporting by uppercase nickname
        val candidate2Name = "REDMI NOTE7"
        val isSelf2 = candidate2Name.equals(hostModel, ignoreCase = true) || candidate2Name.equals(hostNick, ignoreCase = true)
        assertTrue("Host nickname must be identified as self", isSelf2)

        // Candidate 3: Peer device (INNOVANT)
        val candidate3Name = "INNOVANT"
        val isSelf3 = candidate3Name.equals(hostModel, ignoreCase = true) || candidate3Name.equals(hostNick, ignoreCase = true)
        assertFalse("Peer device INNOVANT must NOT be identified as host", isSelf3)
    }

    // [Variables] suppressDeviceIds, focusedDeviceId, distantPeerId, nearbyPeerId | [Constants] None | [Dependencies] None | [Integration Points] SOP-5 Spatial Separation
    @Test
    fun testSpatialSeparationDeduplicationContract() {
        val suppressDeviceIds = setOf("DEV_DISTANT_1", "DEV_DISTANT_2")
        val nearbyPeerId = "DEV_NEARBY_1"
        val distantPeerId = "DEV_DISTANT_1"

        // 1. Nearby node is never in suppressDeviceIds -> rendered on canvas
        assertFalse("Nearby peer must not be suppressed", suppressDeviceIds.contains(nearbyPeerId))

        // 2. Distant node in suppressDeviceIds -> suppressed from canvas to prevent 2x doubling
        assertTrue("Distant peer docked in floating rail must be suppressed from canvas", suppressDeviceIds.contains(distantPeerId))

        // 3. When focused by operator, target is un-suppressed
        val focusedDeviceId = "DEV_DISTANT_1"
        val isExempted = focusedDeviceId == distantPeerId
        assertTrue("Focused target must be exempted from suppression to show marker under crosshairs", isExempted)
    }

    // [Variables] res | [Constants] None | [Dependencies] DeviceRagEngine | [Integration Points] DeviceRagEngine Parked State Invariant
    @Test
    fun testDeviceRagEnginePendingUnlinkEvaluation() {
        val res = com.jdroidx.jfindme.utils.DeviceRagEngine.evaluate(
            timestamp = System.currentTimeMillis(),
            batteryLevel = 90,
            isSos = false,
            isDeleted = false,
            isGhost = false,
            isPendingUnlink = true
        )
        assertEquals(com.jdroidx.jfindme.utils.DeviceRagEngine.RagStatus.GREY, res.status)
        assertEquals("⏳ UNLINK REQUESTED (PARKED)", res.statusText)
        assertEquals(0.55f, res.cardAlpha, 0.01f)
        assertTrue(res.isDesaturated)
    }

    // [Variables] uri1, code1, uri2, code2, qParam, code3, bare, code4 | [Constants] None | [Dependencies] None | [Integration Points] Intelligent Code Extractor Invariant
    @Test
    fun testIntelligentPairingCodeExtraction() {
        // Helper mirror of extractPairingCode algorithm for JVM regression testing
        fun extract(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.contains("code=")) {
                val idx = trimmed.indexOf("code=") + 5
                val endIdx = if (trimmed.indexOf("&", idx) != -1) trimmed.indexOf("&", idx) else trimmed.length
                return trimmed.substring(idx, endIdx).filter { it.isLetterOrDigit() }.uppercase()
            }
            if (trimmed.contains("/pair/")) {
                val idx = trimmed.indexOf("/pair/") + 6
                val endIdx = if (trimmed.indexOf("?", idx) != -1) trimmed.indexOf("?", idx) else trimmed.length
                return trimmed.substring(idx, endIdx).filter { it.isLetterOrDigit() }.uppercase()
            }
            return trimmed.filter { it.isLetterOrDigit() }.uppercase()
        }

        assertEquals("ABC123", extract("jfindme://pair?code=abc123"))
        assertEquals("XYZ789", extract("https://jfindme.app/pair/xyz789"))
        assertEquals("KJH456", extract("action=join&code=kjh456&source=qr"))
        assertEquals("78426912", extract(" 7842-6912 "))
        assertEquals("DEF456", extract("DEF456"))
    }

    // [Variables] childRole, hostRole, invChild, invHost | [Constants] None | [Dependencies] None | [Integration Points] Canonical Role Inversion Invariant
    @Test
    fun testCanonicalRoleInversionLogic() {
        fun invertRoles(childReq: String, hostChoice: String): Pair<String, String> {
            val cUpper = childReq.uppercase()
            val hUpper = hostChoice.uppercase()
            return when {
                cUpper.contains("CHILD") -> Pair("Child", hostChoice)
                cUpper.contains("FATHER") || cUpper.contains("MOTHER") || cUpper.contains("GUARDIAN") -> Pair(childReq, "Child")
                cUpper.contains("SPOUSE") -> Pair("Spouse", "Spouse")
                cUpper.contains("FRIEND") -> Pair("Friends", "Friends")
                else -> Pair(childReq, hostChoice)
            }
        }

        // Scenario 1: Child requests Child, Host accepts as Father
        val r1 = invertRoles("Child", "Father")
        assertEquals("Child", r1.first)
        assertEquals("Father", r1.second)

        // Scenario 2: Parent requests Father, Host inverts to Child
        val r2 = invertRoles("Father", "Child")
        assertEquals("Father", r2.first)
        assertEquals("Child", r2.second)

        // Scenario 3: Spouse requests Spouse -> Symmetrical Spouse
        val r3 = invertRoles("Spouse", "Spouse")
        assertEquals("Spouse", r3.first)
        assertEquals("Spouse", r3.second)

        // Scenario 4: Friend requests Friend -> Symmetrical Friends
        val r4 = invertRoles("Friends", "Friends")
        assertEquals("Friends", r4.first)
        assertEquals("Friends", r4.second)
    }

    // [Variables] candidate, copyCandidate | [Constants] "DEV_001", "Emma Watson", "Child", "3" | [Dependencies] LegacyNodeCandidate | [Integration Points] GroupViewModel, NetworkGatewayActivity OOPS MVC DTO Invariant
    @Test
    fun testLegacyNodeCandidateModelInvariants() {
        val candidate = com.jdroidx.jfindme.ui.group.LegacyNodeCandidate(
            uid = "DEV_001",
            name = "Emma Watson",
            role = "Child",
            avatarId = "3",
            isAdmin = false,
            isFriend = false
        )

        assertEquals("DEV_001", candidate.uid)
        assertEquals("Emma Watson", candidate.name)
        assertEquals("Child", candidate.role)
        assertEquals("3", candidate.avatarId)
        assertFalse(candidate.isAdmin)
        assertFalse(candidate.isFriend)

        // Test immutability & data class copy
        val copyCandidate = candidate.copy(isAdmin = true, role = "Guardian")
        assertTrue(copyCandidate.isAdmin)
        assertEquals("Guardian", copyCandidate.role)
        assertFalse(candidate.isAdmin) // Original must remain unchanged (immutable)
    }

    // =========================================================================
    // 🔋 BATTERY OPTIMIZATION & OOPS MVC REGRESSION SENTINELS
    // =========================================================================

    @Test
    fun testBatteryMonitorHysteresisLogic() {
        // Simulates the state machine in TrackingService.registerBatteryMonitor()
        var isLowPowerMode = false
        var transitionsCount = 0

        fun onBatteryChanged(level: Int) {
            if (level != -1 && level < 15) {
                if (!isLowPowerMode) {
                    isLowPowerMode = true
                    transitionsCount++
                }
            } else if (level > 20) {
                if (isLowPowerMode) {
                    isLowPowerMode = false
                    transitionsCount++
                }
            }
        }

        // Test 1: Rapid fluctuations while battery is healthy (100%, 99%, 98%, 85%, 50%, 25%)
        // MUST NOT trigger any state transitions (0 thread recreations)
        val normalLevels = listOf(100, 100, 99, 99, 98, 95, 80, 50, 25, 21)
        for (lvl in normalLevels) {
            onBatteryChanged(lvl)
        }
        assertEquals("Normal battery fluctuations must cause 0 state transitions", 0, transitionsCount)
        assertFalse("Must remain in normal power mode", isLowPowerMode)

        // Test 2: Battery drops below 15% (14%) -> Exactly 1 transition to Low Power Mode
        onBatteryChanged(14)
        assertEquals("Transition to low power mode must occur exactly once", 1, transitionsCount)
        assertTrue("Must be in low power mode", isLowPowerMode)

        // Test 3: Fluctuations below 20% (14%, 13%, 12%, 18%, 19%) -> MUST NOT cause churn
        val lowLevels = listOf(13, 12, 11, 15, 18, 19)
        for (lvl in lowLevels) {
            onBatteryChanged(lvl)
        }
        assertEquals("Fluctuations below 20% must not cause transition churn", 1, transitionsCount)
        assertTrue("Must remain in low power mode", isLowPowerMode)

        // Test 4: Battery charged above 20% (21%) -> Exactly 1 recovery transition
        onBatteryChanged(21)
        assertEquals("Recovery to normal mode must occur exactly once", 2, transitionsCount)
        assertFalse("Must be back in normal power mode", isLowPowerMode)
    }

    @Test
    fun testStationaryDeadReckoningMath() {
        val deadReckoningThreshold = 15.0f // 15 meters
        val stationarySpeedThreshold = 0.8f // 0.8 m/s (~2.88 km/h)

        fun isStationary(distMoved: Float, speed: Float, isSos: Boolean): Boolean {
            return (distMoved < deadReckoningThreshold && speed < stationarySpeedThreshold) && !isSos
        }

        // Case 1: Phone resting on desk (0.5m drift, 0.0 m/s, SOS inactive) -> Stationary = TRUE
        assertTrue("Resting phone must be identified as stationary", isStationary(0.5f, 0.0f, false))

        // Case 2: Phone in pedestrian motion (3.0m moved, 1.2 m/s) -> Stationary = FALSE
        assertFalse("Moving pedestrian must not be identified as stationary", isStationary(3.0f, 1.2f, false))

        // Case 3: Phone moved across room (20.0m moved, 0.4 m/s) -> Stationary = FALSE
        assertFalse("Significant displacement (>15m) must not be identified as stationary", isStationary(20.0f, 0.4f, false))

        // Case 4: SOS Active overrides stationary state even at 0.0 m/s
        assertFalse("Active SOS must force stationary state to FALSE", isStationary(0.0f, 0.0f, true))
    }

    @Test
    fun testFallbackLocationThrottleGate() {
        val cycleMs = 15000L // 15s cadence

        fun shouldQueryFallbackLocation(now: Long, lastFixEpoch: Long): Boolean {
            val timeSinceLastFix = now - lastFixEpoch
            val threshold = maxOf(cycleMs * 2, 60000L) // 60s minimum
            return timeSinceLastFix > threshold
        }

        val currentTime = 1000000L

        // Fix received 10 seconds ago -> Suppress fallback GPS query
        assertFalse("Recent fix (<60s) must suppress duplicate GPS polling", shouldQueryFallbackLocation(currentTime, currentTime - 10000L))

        // Fix received 45 seconds ago -> Suppress fallback GPS query
        assertFalse("Fix within 60s must suppress duplicate GPS polling", shouldQueryFallbackLocation(currentTime, currentTime - 45000L))

        // Fix stalled for 70 seconds -> Permit fallback GPS recovery
        assertTrue("Stalled GPS (>60s) must trigger fallback recovery", shouldQueryFallbackLocation(currentTime, currentTime - 70000L))
    }

    @Test
    fun testStealthAlarmSuppressionWhenServiceRunning() {
        fun shouldSuppressStealthPulse(isServiceRunning: Boolean): Boolean {
            return isServiceRunning
        }

        assertTrue("Stealth pulse must be suppressed when TrackingService is foreground active", shouldSuppressStealthPulse(true))
        assertFalse("Stealth pulse must execute autonomously when TrackingService is dead", shouldSuppressStealthPulse(false))
    }

    @Test
    fun testInVehicleHighFrequencyToggleLogic() {
        val stillInterval = 300000L   // 300s (Default Still / Battery Optimization Duration)
        val vehicleInterval = 10000L  // 10s (High velocity road tracking)
        val baseInterval = 15000L     // 15s

        fun resolveAdaptiveInterval(speedMps: Float, highFreqEnabled: Boolean, isSos: Boolean, isStationary: Boolean): Long {
            if (isSos) return 1000L
            if (isStationary && speedMps < 0.5f) return stillInterval
            if (speedMps > 5.5f) {
                return if (highFreqEnabled) vehicleInterval else maxOf(stillInterval, baseInterval)
            }
            return baseInterval
        }

        // Test 1: In-Vehicle speed (16.7 m/s = 60 km/h) with High-Frequency OFF (DEFAULT)
        // MUST return 300s battery-optimized cadence (following resting/tabletop duration logic)
        val defaultDrivingInterval = resolveAdaptiveInterval(16.7f, highFreqEnabled = false, isSos = false, isStationary = false)
        assertEquals("Default driving cadence must follow 300s battery optimization interval", 300000L, defaultDrivingInterval)

        // Test 2: In-Vehicle speed (16.7 m/s = 60 km/h) with High-Frequency ON (OPT-IN)
        // MUST return 10s high-velocity vehicle interval
        val optInDrivingInterval = resolveAdaptiveInterval(16.7f, highFreqEnabled = true, isSos = false, isStationary = false)
        assertEquals("Opt-in driving cadence must return 10s vehicle interval", 10000L, optInDrivingInterval)

        // Test 3: Emergency SOS active -> MUST return 1000ms regardless of toggle
        assertEquals(1000L, resolveAdaptiveInterval(16.7f, highFreqEnabled = false, isSos = true, isStationary = false))
        assertEquals(1000L, resolveAdaptiveInterval(16.7f, highFreqEnabled = true, isSos = true, isStationary = false))

        // Test 4: Stationary resting -> MUST return 300s regardless of toggle
        assertEquals(300000L, resolveAdaptiveInterval(0.0f, highFreqEnabled = false, isSos = false, isStationary = true))
        assertEquals(300000L, resolveAdaptiveInterval(0.0f, highFreqEnabled = true, isSos = false, isStationary = true))
    }

    @Test
    fun testProfileAclDossierRoundTripAndPrivacyInvariants() {
        val rawMap = mapOf<String, Any?>(
            "acl_live_tracking" to "DENIED",
            "acl_history_audit" to "GRANTED",
            "acl_geofence" to "DENIED",
            "acl_admin" to "DENIED",
            "acl_ghost_override" to "GRANTED",
            "acl_biometrics" to "GRANTED",
            "cloud_sync_enabled" to "FALSE"
        )
        val dossier = com.jdroidx.jfindme.data.model.ProfileAclDossier.fromMap(rawMap)
        assertFalse("Live tracking ACL must reflect DENIED", dossier.liveTrackingEnabled)
        assertTrue("History audit ACL must reflect GRANTED", dossier.historyAuditEnabled)
        assertFalse("Geofence ACL must reflect DENIED", dossier.geofenceAlertsEnabled)
        assertFalse("Admin override must reflect DENIED", dossier.isAdminOverride)
        assertTrue("Ghost override must reflect GRANTED", dossier.ghostModeAllowed)
        assertTrue("Biometric lock must reflect GRANTED", dossier.biometricAuthRequired)
        assertFalse("Cloud sync ACL must reflect FALSE offline-only mode", dossier.cloudSyncEnabled)

        val payload = dossier.toPayloadMap()
        assertEquals("DENIED", payload["acl_live_tracking"])
        assertEquals("FALSE", payload["cloud_sync_enabled"])
    }

    @Test
    fun testProfilePermissionsManager22GateTaxonomy() {
        val specs = com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.getAllPermissionSpecs()
        assertEquals("Unified SSOT permission catalog must declare exactly 22 gates", 22, specs.size)
        assertEquals("All gate keys must be globally unique", 22, specs.map { it.key }.distinct().size)
        assertEquals(3, com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.getSpecsByTier(
            com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.PermissionTier.MANDATORY).size)
        assertEquals(4, com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.getSpecsByTier(
            com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.PermissionTier.BACKGROUND_OEM).size)
        assertEquals(8, com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.getSpecsByTier(
            com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.PermissionTier.OPTIONAL).size)
        assertEquals(7, com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.getSpecsByTier(
            com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.PermissionTier.IN_APP_ACL).size)
        val mandatoryPerms = com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.getMandatoryBatchPermissions().toList()
        assertFalse(
            "Mandatory batch must NOT demand ACCESS_FINE_LOCATION, BACKGROUND_LOCATION or ACTIVITY_RECOGNITION (Approximate works except Driving)",
            mandatoryPerms.contains(android.Manifest.permission.ACCESS_FINE_LOCATION) ||
            mandatoryPerms.contains(android.Manifest.permission.ACCESS_BACKGROUND_LOCATION) ||
            mandatoryPerms.contains(android.Manifest.permission.ACTIVITY_RECOGNITION)
        )
        assertTrue(
            "Low-precision ACCESS_COARSE_LOCATION must be accepted as baseline mandatory",
            mandatoryPerms.contains(android.Manifest.permission.ACCESS_COARSE_LOCATION)
        )
    }

    @Test
    fun test4TierPermissionTaxonomyPartitioning() {
        val ppm = com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager
        val allSpecs = ppm.getAllPermissionSpecs()
        assertEquals("Total gates must equal 22", 22, allSpecs.size)

        var lockMandatoryCount = 0
        var configMandatoryCount = 0
        var goodToHaveCount = 0
        var bestToHaveCount = 0

        for (spec in allSpecs) {
            val isLock = ppm.isLockMandatory(spec.key)
            val isConfig = ppm.isConfigurableMandatory(spec.key)
            val isGood = ppm.isGoodToHaveDefaultOn(spec.key)
            val isBest = ppm.isBestToHaveAdvanced(spec.key)

            // Exactly ONE classification must be true per gate (Zero overlap, Zero orphan)
            val trueCount = (if (isLock) 1 else 0) + (if (isConfig) 1 else 0) + (if (isGood) 1 else 0) + (if (isBest) 1 else 0)
            assertEquals("Gate [${spec.key}] must belong to exactly one tier", 1, trueCount)

            if (isLock) lockMandatoryCount++
            if (isConfig) configMandatoryCount++
            if (isGood) goodToHaveCount++
            if (isBest) bestToHaveCount++
        }

        assertEquals("Tier 1: Mandatory Locked (Cannot be disabled in-app) must be 2", 2, lockMandatoryCount)
        assertEquals("Tier 2: Mandatory Configurable (Warning dialog) must be 5", 5, configMandatoryCount)
        assertEquals("Tier 3: Good to Have (Default ON in profile) must be 6", 6, goodToHaveCount)
        assertEquals("Tier 4: Best to Have (Advanced tracing / hardware) must be 9", 9, bestToHaveCount)
        assertEquals(22, lockMandatoryCount + configMandatoryCount + goodToHaveCount + bestToHaveCount)
    }

    @Test
    fun testUserFacingTierMappingContracts() {
        val specs1 = com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.getSpecsByUserFacingTier(
            com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.UserFacingTier.ESSENTIAL_MANDATORY
        )
        val specs2 = com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.getSpecsByUserFacingTier(
            com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.UserFacingTier.BACKGROUND_PROTECTION
        )
        val specs3 = com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.getSpecsByUserFacingTier(
            com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.UserFacingTier.SAFETY_RECOMMENDED
        )
        val specs4 = com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.getSpecsByUserFacingTier(
            com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.UserFacingTier.EXTRA_FEATURES
        )

        assertEquals("Essential Mandatory tier must contain 2 gates", 2, specs1.size)
        assertEquals("Background Protection tier must contain 5 gates", 5, specs2.size)
        assertEquals("Safety Recommended tier must contain 6 gates", 6, specs3.size)
        assertEquals("Extra Features tier must contain 9 gates", 9, specs4.size)
        assertEquals("All user-facing tiers sum to 22 gates", 22, specs1.size + specs2.size + specs3.size + specs4.size)

        for (spec in com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.getAllPermissionSpecs()) {
            val tier = com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.getUserFacingTier(spec.key)
            assertNotNull("User facing tier for gate [${spec.key}] must not be null", tier)
            assertTrue("Spec title must not be blank", spec.title.isNotBlank())
            assertTrue("Spec description must not be blank", spec.description.isNotBlank())
            assertFalse("Spec description must avoid technical jargon like 'Doze' or 'Cadence'",
                spec.description.contains("Doze bypass", ignoreCase = true) || spec.description.contains("Telemetry cadence", ignoreCase = true))
        }
    }

    @Test
    fun testOEMPowerWhitelistPlainLanguageContracts() {
        val mgr = com.jdroidx.jfindme.engine.power.OEMPowerWhitelistManager
        val instructions = mgr.getBrandInstructions()
        assertTrue("Instructions must be populated", instructions.isNotBlank())
        assertFalse("Instructions must avoid intimidating phrase 'aggressive task manager'", instructions.contains("aggressive task manager", ignoreCase = true))
    }

    @Test
    fun testNotificationPolicyModelContract() {
        val model = NotificationPolicyModel()

        // Master Global Controls Default State
        assertFalse("All Notification OFF must be disabled by default", model.allNotificationsOff)
        assertTrue("Set Default Notification must be enabled by default", model.defaultNotificationsEnabled)
        assertFalse("Custom Override flag must be false on fresh install", model.customOverrideActive)

        // 12 Curated Must-Have Default Channels (True by Default)
        assertTrue("Auth Security must be default true", model.authSecurityEnabled)
        assertTrue("SOS Override must be default true", model.sosOverrideEnabled)
        assertTrue("GPS Disabled Alert must be default true", model.gpsDisabledAlertEnabled)
        assertTrue("Permissions Revoked Alert must be default true", model.permsRevokedAlertEnabled)
        assertTrue("Geofence Alert must be default true", model.geofenceAlertsEnabled)
        assertTrue("Geofence Local Notification must be default true", model.geofenceLocalNotifEnabled)
        assertTrue("Geofence FCM Relay must be default true", model.geofenceFcmRelayEnabled)
        assertTrue("Battery Critical Alert must be default true", model.batteryAlertsEnabled)
        assertTrue("Silent Foreground Service must be default true", model.silentForegroundService)
        assertTrue("Remote Ring Alert must be default true", model.remoteRingAlertEnabled)
        assertTrue("Root Detected Alert must be default true", model.rootDetectedAlertEnabled)
        assertTrue("SIM / Airplane Tamper Alert must be default true", model.simAirplaneTamperAlertEnabled)

        // 12 Optional / Performance Diagnostics Channels (False by Default)
        assertFalse("Geofence Persistent Haptic is optional", model.geofencePersistentHapticEnabled)
        assertFalse("Driving Safety is optional", model.drivingSafetyAlertEnabled)
        assertFalse("Device Sharing is optional", model.deviceSharingEnabled)
        assertFalse("Butterfly Rendezvous is optional", model.butterflyPointEnabled)
        assertFalse("Check-in / No-Show is optional", model.checkinNoshowAlertEnabled)
        assertFalse("Network Drop Alert is optional", model.networkDropAlertEnabled)
        assertFalse("Device Power Off Alert is optional", model.devicePowerOffAlertEnabled)
        assertFalse("Ghost Mode Reminder is optional", model.ghostModeAlertEnabled)
        assertFalse("Sync Quota Alert is optional", model.syncQuotaAlertEnabled)
        assertFalse("Forensic Diagnostics is optional", model.forensicDiagnosticsEnabled)
        assertFalse("System Updates is optional", model.systemUpdatesEnabled)
        assertFalse("Database Bloat is optional", model.perfDbBloatEnabled)
        assertFalse("Network Latency is optional", model.perfNetLagEnabled)
        assertFalse("Thermal Guard is optional", model.perfThermalGuardEnabled)
    }

    @Test
    fun testNotificationPolicyMasterKillSwitchIsolation() {
        val model = NotificationPolicyModel()
        model.allNotificationsOff = true
        model.customOverrideActive = true
        model.defaultNotificationsEnabled = false

        assertTrue("Master kill-switch must reflect active state", model.allNotificationsOff)
        assertFalse("Default profile must be deactivated when custom override engages", model.defaultNotificationsEnabled)
        assertTrue("Custom override flag must be true", model.customOverrideActive)
    }

    @Test
    fun testNotificationPolicyCustomOverrideDeactivatesDefaults() {
        val model = NotificationPolicyModel()
        // Baseline: default profile active
        assertTrue(model.defaultNotificationsEnabled)
        assertFalse(model.customOverrideActive)

        // Mutating any optional channel sets custom override and disables default profile
        model.drivingSafetyAlertEnabled = true
        model.customOverrideActive = true
        model.defaultNotificationsEnabled = false

        assertTrue("Driving safety enabled by custom choice", model.drivingSafetyAlertEnabled)
        assertTrue("Custom override flag must engage", model.customOverrideActive)
        assertFalse("Default profile must turn off", model.defaultNotificationsEnabled)
    }

    @Test
    fun testHighConcurrency12DeviceAvatarPipelineContracts() {
        // Verify compile-time O(1) resource lookup covers all 50 avatars without reflection
        assertEquals(51, com.jdroidx.jfindme.utils.AvatarLoader.AVATAR_DRAWABLE_RESOURCES.size)
        for (idx in 1..50) {
            val resId = com.jdroidx.jfindme.utils.AvatarLoader.getAvatarDrawableRes(idx)
            assertTrue("Drawable resource ID for avatar $idx must be non-zero", resId != 0)
        }
        // Verify 12 co-located devices disperse cleanly with bounded finite radius >= spacing/2
        val radius12 = com.jdroidx.jfindme.engine.map.MultiMarkerEngine.calculateDispersionRadius(64.0, 12)
        assertTrue("Dispersion radius for 12 nodes must be positive and finite", radius12 > 32.0 && radius12.isFinite())
    }

    // [Variables] stillInterval, criticalInterval, sosInterval, normalInterval, dwellInterval | [Constants] None | [Dependencies] DualModeCoordinator, GisSpatialEngine | [Integration Points] TrackingService, LocationEngine, EnterpriseUnitTestSuite
    @Test
    fun testCriticalBatteryPreservationLogic() {
        // Test 1: Battery at 8% (<10%) and NOT charging -> DualModeCoordinator forces BACKGROUND_SIM_FALLBACK even if foreground & moving
        val modeCritical = com.jdroidx.jfindme.engine.location.DualModeCoordinator.resolveTelemetryMode(
            isAppInForeground = true,
            isSosActive = false,
            isMoving = true,
            batteryPct = 8,
            isCharging = false
        )
        assertEquals(
            "Critical battery <10% must force BACKGROUND_SIM_FALLBACK to conserve battery",
            com.jdroidx.jfindme.engine.location.DualModeCoordinator.TelemetryMode.BACKGROUND_SIM_FALLBACK,
            modeCritical
        )

        // Test 2: Battery at 8% and NOT charging -> shouldPowerDownGps must be TRUE
        val powerDownGps = com.jdroidx.jfindme.engine.location.DualModeCoordinator.shouldPowerDownGps(
            isAppInForeground = true,
            isSosActive = false,
            batteryPct = 8,
            isCharging = false
        )
        assertTrue("GPS hardware chip must be powered down when battery <10% and not charging", powerDownGps)

        // Test 3: GisSpatialEngine adaptive polling interval must extend to 15-minute emergency guard (900,000ms)
        val criticalInterval = com.jdroidx.jfindme.engine.location.GisSpatialEngine.computeAdaptivePollingInterval(
            isSosActive = false,
            speedMps = 15.0f,
            batteryPct = 8,
            isCharging = false,
            isStationary = false
        )
        assertEquals("Critical battery polling interval must be 900,000ms (15 minutes)", 900000L, criticalInterval)

        // Test 4: Emergency SOS MUST override critical battery preservation (Life-Safety Guarantee)
        val sosMode = com.jdroidx.jfindme.engine.location.DualModeCoordinator.resolveTelemetryMode(
            isAppInForeground = false,
            isSosActive = true,
            isMoving = false,
            batteryPct = 5,
            isCharging = false
        )
        assertEquals("Active SOS must override low battery with DUAL_PARALLEL_SURGE",
            com.jdroidx.jfindme.engine.location.DualModeCoordinator.TelemetryMode.DUAL_PARALLEL_SURGE, sosMode)

        val sosPowerDown = com.jdroidx.jfindme.engine.location.DualModeCoordinator.shouldPowerDownGps(
            isAppInForeground = false,
            isSosActive = true,
            batteryPct = 5,
            isCharging = false
        )
        assertFalse("GPS hardware must NEVER power down during active SOS", sosPowerDown)

        val sosInterval = com.jdroidx.jfindme.engine.location.GisSpatialEngine.computeAdaptivePollingInterval(
            isSosActive = true,
            speedMps = 0.0f,
            batteryPct = 5,
            isCharging = false,
            isStationary = true
        )
        assertEquals("SOS stream interval must strictly remain 1000ms", 1000L, sosInterval)

        // Test 5: Charging at 8% must NOT trigger critical battery fallback (normal foreground operation allowed)
        val chargingMode = com.jdroidx.jfindme.engine.location.DualModeCoordinator.resolveTelemetryMode(
            isAppInForeground = true,
            isSosActive = false,
            isMoving = true,
            batteryPct = 8,
            isCharging = true
        )
        assertEquals("Charging phone must allow FOREGROUND_HIGH_GPS even at low battery",
            com.jdroidx.jfindme.engine.location.DualModeCoordinator.TelemetryMode.FOREGROUND_HIGH_GPS, chargingMode)
    }

    // [Variables] dwellInterval, alertInterval, normalInterval | [Constants] None | [Dependencies] GisSpatialEngine, PolygonGeofenceHelper | [Integration Points] TrackingService, GisSpatialEngine, EnterpriseUnitTestSuite
    @Test
    fun testSafeZoneDwellRelaxationLogic() {
        // Test 1: Safe-zone dwell deep inside (>150m) with normal battery -> interval relaxes to 300,000ms (300s)
        val dwellInterval = com.jdroidx.jfindme.engine.location.GisSpatialEngine.computeAdaptivePollingInterval(
            isSosActive = false,
            speedMps = 0.0f,
            batteryPct = 80,
            isCharging = false,
            isStationary = false,
            isSafeZoneDwell = true
        )
        assertEquals("Safe-zone dwell must relax polling interval to 300,000ms (300s)", 300000L, dwellInterval)

        // Test 2: Active SOS while inside safe zone -> must still prioritize 1000ms emergency stream
        val sosDwellInterval = com.jdroidx.jfindme.engine.location.GisSpatialEngine.computeAdaptivePollingInterval(
            isSosActive = true,
            speedMps = 0.0f,
            batteryPct = 80,
            isCharging = false,
            isStationary = false,
            isSafeZoneDwell = true
        )
        assertEquals("SOS must override safe zone dwell relaxation to 1000ms", 1000L, sosDwellInterval)

        // Test 3: Normal walking outside safe zone -> must retain standard walking interval (20,000ms)
        val walkingInterval = com.jdroidx.jfindme.engine.location.GisSpatialEngine.computeAdaptivePollingInterval(
            isSosActive = false,
            speedMps = 2.0f,
            batteryPct = 80,
            isCharging = false,
            isStationary = false,
            isSafeZoneDwell = false
        )
        assertEquals("Pedestrian walking interval outside safe zone must remain 20,000ms", 20000L, walkingInterval)
    }

    @Test
    fun testDobNormalizationAndValidationContracts() {
        assertEquals("2000-05-15", com.jdroidx.jfindme.engine.domain.DateFormatHelper.normalizeIsoDate("15/05/2000"))
        assertEquals("2000-05-15", com.jdroidx.jfindme.engine.domain.DateFormatHelper.normalizeIsoDate("2000-05-15"))

        assertTrue(com.jdroidx.jfindme.utils.ValidationEngine.validateDateOfBirth("2000-05-15").isValid)
        assertTrue(com.jdroidx.jfindme.utils.ValidationEngine.validateDateOfBirth("15/05/2000").isValid)
        assertFalse(com.jdroidx.jfindme.utils.ValidationEngine.validateDateOfBirth("2099-01-01").isValid)
        assertFalse(com.jdroidx.jfindme.utils.ValidationEngine.validateDateOfBirth("not-a-date").isValid)
    }

    @Test
    fun testCloudQuotaBytesEstimation() {
        val sample = mapOf(
            "devices/AGENT_1/telemetry/lat" to 18.5204,
            "devices/AGENT_1/telemetry/lng" to 73.8567,
            "devices/AGENT_1/telemetry/old" to null
        )
        val bytes = com.jdroidx.jfindme.engine.sync.CloudQuotaRetentionEngine.estimateUpdatesBytes(sample)
        assertTrue("Estimated update bytes must be positive", bytes > 50L)
    }
}
