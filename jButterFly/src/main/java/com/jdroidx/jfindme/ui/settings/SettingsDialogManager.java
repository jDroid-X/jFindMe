package com.jdroidx.jfindme.ui.settings;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;
import com.jdroidx.jfindme.ui.base.BaseActivityJava;
import com.jdroidx.jfindme.utils.SystemLogger;

// ============================================================================
// [Variables]          : builder, dialog, safeActivity
// [Constants]          : TAG = "SettingsDialogManager"
// [Dependencies]       : BaseActivityJava, AlertDialog, SystemLogger
// [Integration Points] : SettingsActivity, BaseActivityJava
// ============================================================================

/**
 * 🛡️ SettingsDialogManager — Centralized Safe Dialog & Modal Hub for Settings
 * Guarantees BadTokenException-free modal presentation by anchoring strictly to
 * BaseActivityJava.showSafeDialog lifecycle boundaries.
 */
public class SettingsDialogManager {

    private static final String TAG = "SettingsDialogManager";

    public interface OnValueConfirmedListener<T> {
        void onConfirmed(T value);
    }

    /**
     * Safely constructs and shows an AlertDialog on a BaseActivityJava instance.
     */
    public static AlertDialog showSafeCustomDialog(
            BaseActivityJava activity,
            String title,
            View customView,
            String positiveText,
            DialogInterface.OnClickListener onPositive,
            String negativeText,
            DialogInterface.OnClickListener onNegative
    ) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            SystemLogger.w(TAG, "Cannot show dialog: activity is finishing or destroyed.");
            return null;
        }

        try {
            AlertDialog.Builder builder = new AlertDialog.Builder(activity);
            if (title != null) builder.setTitle(title);
            if (customView != null) builder.setView(customView);
            if (positiveText != null) builder.setPositiveButton(positiveText, onPositive);
            if (negativeText != null) builder.setNegativeButton(negativeText, onNegative);

            AlertDialog dialog = builder.create();
            activity.showSafeDialog(dialog);
            return dialog;
        } catch (Exception e) {
            SystemLogger.e(TAG, "Failed to display safe dialog: " + e.getMessage(), e);
            return null;
        }
    }

    /**
     * Safely parses long numbers from user input strings, catching NumberFormatException
     * and displaying user feedback instead of crashing.
     */
    public static long parseSafeLong(Context context, String rawInput, long fallback, String fieldName) {
        if (rawInput == null || rawInput.trim().isEmpty()) return fallback;
        try {
            String sanitized = rawInput.trim().replaceAll("[^0-9]", "");
            if (sanitized.isEmpty()) return fallback;
            return Long.parseLong(sanitized);
        } catch (NumberFormatException e) {
            SystemLogger.w(TAG, "NumberFormatException parsing " + fieldName + ": " + rawInput);
            if (context != null) {
                Toast.makeText(context, "Invalid number for " + fieldName, Toast.LENGTH_SHORT).show();
            }
            return fallback;
        }
    }

    /**
     * Safely parses integer numbers from user input strings.
     */
    public static int parseSafeInt(Context context, String rawInput, int fallback, String fieldName) {
        if (rawInput == null || rawInput.trim().isEmpty()) return fallback;
        try {
            String sanitized = rawInput.trim().replaceAll("[^0-9]", "");
            if (sanitized.isEmpty()) return fallback;
            return Integer.parseInt(sanitized);
        } catch (NumberFormatException e) {
            SystemLogger.w(TAG, "NumberFormatException parsing " + fieldName + ": " + rawInput);
            if (context != null) {
                Toast.makeText(context, "Invalid number for " + fieldName, Toast.LENGTH_SHORT).show();
            }
            return fallback;
        }
    }
}
