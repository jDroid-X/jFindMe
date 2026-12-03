package com.jdroidx.jfindme

/**
 * 📦 BuildConfigConstants: Build Provenance & Git Tracking Metadata.
 */
/**
 * ============================================================================
 * [Variables]          : context, state, payload
 * [Constants]          : TAG = "BuildConfigConstants"
 * [Dependencies]       : Android Core, Kotlin Stdlib
 * [Integration Points] : com.jdroidx.jfindme Architecture Subsystems
 * ============================================================================
 */
object BuildConfigConstants {
    const val GIT_COMMIT_HASH = "0f833a4"
    const val BUILD_CHANNEL = "STABLE"
    const val APP_VERSION_TAG = "jDroid-X-Butterfly_V1.0"
    const val DB_VERSION_TAG = "V1.0"

    @JvmStatic
    fun formatVersion(versionName: String): String =
        if (versionName.contains("_V", ignoreCase = true) || versionName.startsWith("V", ignoreCase = true)) {
            versionName
        } else {
            "V$versionName"
        }
}
