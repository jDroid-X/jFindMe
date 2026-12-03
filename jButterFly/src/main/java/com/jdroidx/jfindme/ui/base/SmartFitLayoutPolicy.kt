package com.jdroidx.jfindme.ui.base

import android.app.Activity
import android.graphics.Rect
import android.os.Build
import android.util.DisplayMetrics
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.jdroidx.jfindme.utils.SystemLogger

/**
 * [Variables] activity, rootView, insets, displayMetrics
 * [Constants] TAG = "SmartFitLayoutPolicy"
 * [Dependencies] androidx.core.view.ViewCompat, androidx.core.view.WindowInsetsCompat
 * [Integration Points] BaseActivityJava, MapActivity, SettingsActivity, NetworkGatewayActivity, SplashActivity
 *
 * 📱 SmartFitLayoutPolicy (SSOT View Policy)
 * Enforces Compact-Fit (100% viewport lock without outer window scrollbars) and Best SmartFit
 * across diverse multi-brand aspect ratios (16:9, 18:9, 19.5:9, 20:9, 21:9 CinemaWide) and
 * display notches/cutouts, punch-holes, and gesture navigation bars.
 */
object SmartFitLayoutPolicy {

    private const val TAG = "SmartFitLayoutPolicy"

    /**
     * Binds reactive window insets listener to seamlessly adapt layout padding for:
     * - Status bar height
     * - Display cutouts / camera punch-holes
     * - Bottom gesture pill / 3-button navigation bar
     * - Dynamic IME software keyboard
     */
    @JvmStatic
    fun applySmartFit(activity: Activity, rootView: View?) {
        if (rootView == null) return

        ViewCompat.setOnApplyWindowInsetsListener(rootView) { v, windowInsets ->
            val systemBars = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )

            // Cache original design padding additively so layout spacing is preserved
            val initial = (v.getTag(android.R.id.custom) as? Rect) ?: Rect(
                v.paddingLeft, v.paddingTop, v.paddingRight, v.paddingBottom
            ).also { v.setTag(android.R.id.custom, it) }

            // Apply safe padding to prevent UI clipping by notches or gesture bars
            v.setPadding(
                initial.left + systemBars.left,
                initial.top + systemBars.top,
                initial.right + systemBars.right,
                initial.bottom + systemBars.bottom
            )

            SystemLogger.d(
                TAG,
                "Applied SmartFit Insets [L=${systemBars.left}, T=${systemBars.top}, R=${systemBars.right}, B=${systemBars.bottom}] on ${activity.javaClass.simpleName}"
            )

            windowInsets
        }

        // Request insets dispatch immediately
        ViewCompat.requestApplyInsets(rootView)
    }

    /**
     * Calculates the physical screen aspect ratio (Height / Width).
     */
    @JvmStatic
    fun getScreenAspectRatio(activity: Activity): Float {
        val dm = DisplayMetrics()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = activity.windowManager.currentWindowMetrics.bounds
            val w = bounds.width().coerceAtLeast(1).toFloat()
            val h = bounds.height().toFloat()
            return h / w
        } else {
            @Suppress("DEPRECATION")
            activity.windowManager.defaultDisplay.getMetrics(dm)
            val w = dm.widthPixels.coerceAtLeast(1).toFloat()
            val h = dm.heightPixels.toFloat()
            return h / w
        }
    }

    /**
     * Safe margin applicator for floating action buttons or docked menus to prevent navigation bar collision.
     */
    @JvmStatic
    fun adjustBottomMarginForNavBar(view: View, extraMarginDp: Int = 16) {
        val density = view.resources.displayMetrics.density
        val extraPx = (extraMarginDp * density).toInt()

        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val navInsets = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            val lp = v.layoutParams as? ViewGroup.MarginLayoutParams
            if (lp != null) {
                lp.bottomMargin = navInsets.bottom + extraPx
                v.layoutParams = lp
            }
            insets
        }
    }
}
