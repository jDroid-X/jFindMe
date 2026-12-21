package com.jdroidx.jfindme.engine.map

import android.graphics.Color
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.TileOverlay
import com.google.android.gms.maps.model.TileOverlayOptions
import com.google.maps.android.heatmaps.Gradient
import com.google.maps.android.heatmaps.HeatmapTileProvider
import com.jdroidx.jfindme.data.model.UserLocation
import com.jdroidx.jfindme.utils.SystemLogger

/**
 * 🚀 NEXT EVOLUTION: 🌍 Heatmap-based Crowd Density
 * Generates an optimized, dynamically updating UI thermal overlay on top of the 2D Native Map.
 * Shows where massive clusters of Multiplayer Avatars are currently interacting natively.
 */
/**
 * ============================================================================
 * [Variables]          : context, state, payload
 * [Constants]          : TAG = "HeatmapEngine"
 * [Dependencies]       : Color, GoogleMap, LatLng
 * [Integration Points] : com.jdroidx.jfindme Architecture Subsystems
 * ============================================================================
 */
object HeatmapEngine {

    private const val TAG = "AvatarHeatmapEngine"
    private var nativeHeatmapProvider: HeatmapTileProvider? = null
    private var activeTileOverlay: TileOverlay? = null
    private var lastAppliedRadiusPx: Int = -1
    private var lastAppliedOpacityPct: Int = -1
    
    // 🛡️ SCALE & ISOLATION GUARD: Removed global /devices ValueEventListener to prevent O(N²) fan-out and cross-tenant leaks.
    // HeatmapEngine now renders strictly from authorized, Family/Friends-segregated UserLocation lists.

    // The thermal color visual settings fading from transparent green to intense red
    private val thermalGradientColors = intArrayOf(
        Color.rgb(102, 225, 0),   // Green
        Color.rgb(255, 0, 0)      // Red
    )
    private val thermalGradientStops = floatArrayOf(0.2f, 1f)
    private val strictGradient = Gradient(thermalGradientColors, thermalGradientStops)

    /**
     * Renders thermal crowd density strictly from already-authorized, isolated peer locations.
     * Prevents loading all 10,000+ global devices or leaking non-connected devices.
     */
    fun renderAuthorizedCrowdDensity(mapInstance: GoogleMap, authorizedLocations: List<UserLocation>) {
        val crowdCoordinates = ArrayList<LatLng>()
        val boundsBuilder = com.google.android.gms.maps.model.LatLngBounds.Builder()
        var hasValidPoints = false

        for (loc in authorizedLocations) {
            if (loc.latitude != 0.0 && loc.longitude != 0.0) {
                val pos = LatLng(loc.latitude, loc.longitude)
                crowdCoordinates.add(pos)
                boundsBuilder.include(pos)
                hasValidPoints = true

                if (loc.isSosActive) {
                    crowdCoordinates.add(pos)
                    crowdCoordinates.add(pos)
                }
            }
        }

        if (hasValidPoints) {
            updateHeatmapLayer(mapInstance, crowdCoordinates)
            try {
                val mapPadding = 250
                mapInstance.animateCamera(
                    com.google.android.gms.maps.CameraUpdateFactory.newLatLngBounds(boundsBuilder.build(), mapPadding)
                )
            } catch (e: Exception) {
                SystemLogger.w(TAG, "Not enough variance in vectors to span a Boundary Box.")
            }
        } else {
            activeTileOverlay?.remove()
        }
    }

    /**
     * Deprecated global-scan entry point preserved for backward compatibility.
     * Delegates to authorized-only rendering (zero global /devices subscription).
     */
    @Deprecated("Use renderAuthorizedCrowdDensity(mapInstance, authorizedLocations) for tenant isolation")
    fun activateCrowdDensityScanner(mapInstance: GoogleMap) {
        SystemLogger.w(TAG, "activateCrowdDensityScanner: Global /devices scan blocked by isolation & scale policy. Use renderAuthorizedCrowdDensity().")
        activeTileOverlay?.remove()
    }

    private fun updateHeatmapLayer(mapCore: GoogleMap, rawVectors: List<LatLng>) {
        val appCtx = com.jdroidx.jfindme.JFindMeApplication.getContext()
        val radiusPx = com.jdroidx.jfindme.utils.RegistryManager.getHeatmapRadiusPx(appCtx)
        val opacityPct = com.jdroidx.jfindme.utils.RegistryManager.getHeatmapOpacityPct(appCtx)
        val opacityVal = opacityPct / 100.0
        val configChanged = (radiusPx != lastAppliedRadiusPx || opacityPct != lastAppliedOpacityPct)
        if (nativeHeatmapProvider == null || configChanged) {
            activeTileOverlay?.remove()
            lastAppliedRadiusPx = radiusPx
            lastAppliedOpacityPct = opacityPct
            // Instantiate the complex mapping tile natively
            nativeHeatmapProvider = HeatmapTileProvider.Builder()
                .data(rawVectors)
                .gradient(strictGradient)
                .radius(radiusPx) // Dynamic thermal blur radius from RegistryManager
                .opacity(opacityVal) // Dynamic opacity from RegistryManager
                .build()
                
            activeTileOverlay = mapCore.addTileOverlay(TileOverlayOptions().tileProvider(nativeHeatmapProvider!!))
        } else {
            // Update physical tile map immediately to keep GPS tracking smooth
            nativeHeatmapProvider?.setData(rawVectors)
            activeTileOverlay?.clearTileCache() // Forces Map Engine to visually redraw the heat pixels
        }
        
        SystemLogger.d(TAG, "Map Thermal Layer refreshed with ${rawVectors.size} active entities.")
    }

    /**
     * Kills the active UI footprint safely preventing RAM spikes.
     */
    fun disableCrowdDensityScanner() {
        activeTileOverlay?.remove()
        activeTileOverlay = null
        nativeHeatmapProvider = null
        lastAppliedRadiusPx = -1
        lastAppliedOpacityPct = -1
        SystemLogger.d(TAG, "Heatmap Module Deactivated.")
    }
}
