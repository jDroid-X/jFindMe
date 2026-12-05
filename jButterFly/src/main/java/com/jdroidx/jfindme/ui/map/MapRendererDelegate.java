package com.jdroidx.jfindme.ui.map;

import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Polyline;
import com.google.android.gms.maps.model.PolylineOptions;

import java.util.List;

/**
 * ============================================================================
 * [Variables]          : googleMap, currentTrail, pathPoints, accentColor
 * [Constants]          : TRAIL_WIDTH_PX = 4f
 * [Dependencies]       : GoogleMap, Polyline, PolylineOptions, LatLng
 * [Integration Points] : MapActivity.java (Passive View-Layer Renderer)
 * ============================================================================
 * Lightweight, diff-based map overlay renderer extracted from MapActivity.
 * Updates existing Polylines in-place via setPoints() to avoid object churn.
 */
public final class MapRendererDelegate {

    private static final float TRAIL_WIDTH_PX = 4f;

    private MapRendererDelegate() {
        // Utility / Delegate
    }

    /**
     * Renders or updates the movement trail polyline in-place without recreating
     * the GoogleMap Polyline object when one already exists.
     */
    public static Polyline renderMovementTrail(
            GoogleMap googleMap,
            Polyline currentTrail,
            List<LatLng> pathPoints,
            int accentColor
    ) {
        if (googleMap == null || pathPoints == null || pathPoints.size() <= 1) {
            return currentTrail;
        }
        if (currentTrail != null) {
            currentTrail.setPoints(pathPoints);
            return currentTrail;
        }
        return googleMap.addPolyline(
                new PolylineOptions()
                        .addAll(pathPoints)
                        .color(accentColor)
                        .width(TRAIL_WIDTH_PX)
                        .geodesic(true)
        );
    }
}
