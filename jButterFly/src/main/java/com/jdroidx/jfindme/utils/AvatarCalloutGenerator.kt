package com.jdroidx.jfindme.utils

import android.content.Context
import android.graphics.*
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import kotlin.math.cos
import kotlin.math.sin

/**
 * 🗺️ BENCHMARK AVATAR CALLOUT GENERATOR (Google Maps + Apple Find My + Life360 Standard)
 * Features:
 * 1. 64dp Standardized Brand Avatar with Neon Glow Role Rings
 * 2. Directional Heading Indicator (Bearing Chevron) when in motion (>1.0 m/s)
 * 3. Motion State Micro-Badge: 🚗 Driving (with km/h), 🚶 Walking, 🛑 Stationary, 🚨 SOS Alert
 * 4. Freshness Time Delta: "Live", "2m ago", "1h ago"
 * 5. Co-Location Stack Badge when dispersed
 */
/**
 * ============================================================================
 * [Variables]          : context, state, payload
 * [Constants]          : TAG = "AvatarCalloutGenerator"
 * [Dependencies]       : Context, *, BitmapDescriptor
 * [Integration Points] : com.jdroidx.jfindme Architecture Subsystems
 * ============================================================================
 */
object AvatarCalloutGenerator {

    private class PaintSet(val density: Float) {
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11f * density
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            setShadowLayer(4f * density, 0f, 1f * density, Color.BLACK)
            isSubpixelText = true
        }
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9f * density
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            isSubpixelText = true
        }
        val avatarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            isFilterBitmap = true
            isDither = true
        }
        val desatAvatarPaint = Paint(avatarPaint).apply {
            val cm = ColorMatrix()
            cm.setSaturation(0f)
            colorFilter = ColorMatrixColorFilter(cm)
        }
        val bubbleBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(235, 8, 12, 22)
        }
        val bubbleStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f * density
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(240, 15, 23, 42)
        }
        val badgeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.2f * density
        }
        val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL_AND_STROKE
            strokeWidth = 1.5f * density
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val discPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#0F172A")
        }
        val ringStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f * density
        }
        val dotBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#0F172A")
        }
        val dotFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
    }

    private val threadPaints = ThreadLocal<PaintSet>()

    private fun getPaints(density: Float): PaintSet {
        val current = threadPaints.get()
        if (current != null && current.density == density) return current
        val created = PaintSet(density)
        threadPaints.set(created)
        return created
    }
    
    // Role-Based Color Registry (SSOT)
    fun getRoleColor(roleStr: String, isSelf: Boolean): Int {
        if (isSelf) return Color.parseColor("#00E5FF") // Cyberpunk Cyan: Self / Host Device
        return when (roleStr.uppercase()) {
            "CHILD", "DEPENDENT", "SON", "DAUGHTER", "KID", "STUDENT" -> Color.parseColor("#FF6D00") // Deep Neon Orange: Child / Dependent
            "SPOUSE", "PARTNER", "WIFE", "HUSBAND" -> Color.parseColor("#FF1744")  // Neon Red: Spouse / Partner
            "GUARDIAN", "PARENT", "MOTHER", "FATHER", "ADMIN", "COMMANDER" -> Color.parseColor("#FFD700") // Core Guardian Gold: Guardian / Parent
            "FRIEND", "PEER", "COLLEAGUE", "ACQUAINTANCE", "NEIGHBOR", "GROUP" -> Color.parseColor("#AA00FF") // Vivid Purple Neon: Friends / Group Nodes
            "FAMILY", "FAMILY MEMBER", "RELATIVE", "BROTHER", "SISTER", "SIBLING" -> Color.parseColor("#38BDF8") // Sky Blue: Family Member
            "MEMBER" -> Color.parseColor("#22C55E") // Emerald Green: Standard Circle Member
            else -> Color.parseColor("#AA00FF")                                    // Default: Vivid Purple Neon
        }
    }

    private val descriptorCache = android.util.LruCache<String, BitmapDescriptor>(100)

    @JvmStatic
    fun evictDevice(deviceId: String?) {
        if (deviceId.isNullOrBlank()) return
        val clean = deviceId.removePrefix("HW_")
        val snapshot = descriptorCache.snapshot()
        for (key in snapshot.keys) {
            if (key.contains(deviceId) || (clean.isNotBlank() && key.contains(clean))) {
                descriptorCache.remove(key)
            }
        }
    }

    @JvmStatic
    fun clearCache() {
        descriptorCache.evictAll()
    }

    @JvmStatic
    @JvmOverloads
    fun generate(
        context: Context,
        name: String,
        avatarBmp: Bitmap? = null,
        showName: Boolean = true,
        isSelf: Boolean = false,
        stackCount: Int = 0,
        roleStr: String = "DEFAULT",
        speedMps: Float = 0f,
        bearing: Float = 0f,
        batteryLevel: Int = -1,
        isSos: Boolean = false,
        timestamp: Long = 0L,
        deviceId: String = ""
    ): BitmapDescriptor {
        val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
        val hideAzimuth = prefs.getBoolean("filter_hide_azimuth", true)
        val showChevronPref = prefs.getBoolean("show_heading_chevron", false)
        val showChevron = !hideAzimuth && showChevronPref && speedMps > 1.2f
        val ragResult = if (isSelf) {
            DeviceRagEngine.evaluate(context, System.currentTimeMillis(), batteryLevel, isSos)
        } else {
            DeviceRagEngine.evaluate(context, timestamp, batteryLevel, isSos)
        }
        val speedKmh = (speedMps * 3.6f).toInt()
        val coarseSpeed = if (speedKmh >= 20) (speedKmh / 15) * 15 else (if (speedKmh >= 5) 10 else 0)
        val coarseBearing = if (showChevron) ((bearing / 45f).toInt() * 45) else 0
        val coarseBattery = if (batteryLevel >= 0) (batteryLevel / 20) * 20 else -1
        val bmpKey = avatarBmp?.let { "${it.width}x${it.height}_${it.generationId}" } ?: "null"
        val cacheKey = "${deviceId}|${name}_${bmpKey}_${showName}_${isSelf}_${stackCount}_${roleStr}_${coarseSpeed}_${coarseBearing}_${coarseBattery}_${isSos}_${ragResult.status.name}_${showChevron}"
        val cached = descriptorCache.get(cacheKey)
        if (cached != null) return cached

        val desc = BitmapDescriptorFactory.fromBitmap(
            generateRawBitmap(context, name, avatarBmp, showName, isSelf, stackCount, roleStr, speedMps, bearing, batteryLevel, isSos, timestamp, ragResult, showChevron)
        )
        descriptorCache.put(cacheKey, desc)
        return desc
    }

    @JvmStatic
    @JvmOverloads
    fun generateRawBitmap(
        context: Context,
        name: String,
        avatarBmp: Bitmap? = null,
        showName: Boolean = true,
        isSelf: Boolean = false,
        stackCount: Int = 0,
        roleStr: String = "DEFAULT",
        speedMps: Float = 0f,
        bearing: Float = 0f,
        batteryLevel: Int = -1,
        isSos: Boolean = false,
        timestamp: Long = 0L,
        precomputedRag: DeviceRagEngine.EvaluationResult? = null,
        precomputedShowChevron: Boolean? = null
    ): Bitmap {
        val density = context.resources.displayMetrics.density
        val p = getPaints(density)

        val roleColor = getRoleColor(roleStr, isSelf)
        val avatarSize = (56 * density).toInt() // Standard 56dp Avatar
        val halfAv = avatarSize / 2f

        // Evaluate RAG status (Web Parity)
        val ragResult = precomputedRag ?: if (isSelf) {
            DeviceRagEngine.evaluate(context, System.currentTimeMillis(), batteryLevel, isSos)
        } else {
            DeviceRagEngine.evaluate(context, timestamp, batteryLevel, isSos)
        }
        val isOnline = ragResult.status == DeviceRagEngine.RagStatus.GREEN

        // Motion Badge Text: Active Driving or SOS
        val speedKmh = speedMps * 3.6f
        val motionBadgeText = when {
            isSos -> "🚨 SOS"
            speedKmh >= 20f -> "🚗 ${speedKmh.toInt()} km/h"
            else -> ""
        }

        val hasName = name.isNotEmpty()
        val displayName = if (isSos && hasName) "$name • 🚨 SOS" else name
        val textWidth = if (hasName) p.textPaint.measureText(displayName) else 0f
        val hPad = 8f * density
        val vPad = 3f * density
        val pillWidth = if (hasName) (textWidth + (hPad * 2f)).coerceAtLeast(40f * density) else 0f
        val pillHeight = if (hasName) (14f * density) + (vPad * 2f) else 0f
        val gap = 3f * density

        val hasMotionBadge = motionBadgeText.isNotEmpty()
        val badgeWidth = if (hasMotionBadge) p.badgeTextPaint.measureText(motionBadgeText) + (10f * density) else 0f
        val badgeHeight = if (hasMotionBadge) 14f * density else 0f

        val totalWidth = Math.max(
            avatarSize + (32 * density).toInt(),
            Math.max((pillWidth + (16 * density)).toInt(), (badgeWidth + (16 * density)).toInt())
        )
        val totalHeight = (avatarSize + (if (hasName) pillHeight + gap else 0f) + (if (hasMotionBadge) badgeHeight + (2f * density) else 0f) + (24 * density)).toInt()

        val resultBmp = Bitmap.createBitmap(totalWidth, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(resultBmp)

        val cx = totalWidth / 2f
        val cyAvatar = (if (hasName) pillHeight + gap else 0f) + halfAv + (4f * density)

        // 1. Render Top Callout Pill (Border stroke and font color based on Role and RAG status)
        if (hasName) {
            val pillTop = 2f * density
            val pillBottom = pillTop + pillHeight
            val pillLeft = cx - (pillWidth / 2f)
            val pillRight = cx + (pillWidth / 2f)
            val pRadius = pillHeight / 2f

            val pillRect = RectF(pillLeft, pillTop, pillRight, pillBottom)
            
            // Capsule Background
            p.bubbleBgPaint.color = Color.argb(242, 8, 12, 22)
            canvas.drawRoundRect(pillRect, pRadius, pRadius, p.bubbleBgPaint)

            // Capsule Border (Role Color / Theme Color)
            p.bubbleStrokePaint.color = if (isSos) Color.parseColor("#FF1744") else roleColor
            p.bubbleStrokePaint.strokeWidth = 1.5f * density
            canvas.drawRoundRect(pillRect, pRadius, pRadius, p.bubbleStrokePaint)

            // Name Text Color matching RAG status
            p.textPaint.color = ragResult.statusColor
            val textY = pillTop + (pillHeight / 2f) - ((p.textPaint.descent() + p.textPaint.ascent()) / 2f)
            canvas.drawText(displayName, cx, textY, p.textPaint)
        }

        // 2. Render Avatar Graphic with High-Definition Circular Clip and Role Ring
        // Always draw base role disc so placeholder icons (avatarBmp == null) look crisp immediately
        canvas.drawCircle(cx, cyAvatar, halfAv, p.discPaint)
        if (avatarBmp != null) {
            val circularAvatar = AvatarLoader.createCircularBitmap(avatarBmp, avatarSize)
            if (circularAvatar != null) {
                if (ragResult.isDesaturated && !isSelf) {
                    p.desatAvatarPaint.alpha = (ragResult.cardAlpha * 255).toInt()
                    canvas.drawBitmap(circularAvatar, cx - halfAv, cyAvatar - halfAv, p.desatAvatarPaint)
                } else {
                    canvas.drawBitmap(circularAvatar, cx - halfAv, cyAvatar - halfAv, p.avatarPaint)
                }
            }
        } else if (hasName) {
            // Instant Pokémon GO-style initial badge while custom bitmap decodes off-thread
            val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "J"
            val initY = cyAvatar - ((p.textPaint.descent() + p.textPaint.ascent()) / 2f)
            p.textPaint.color = roleColor
            canvas.drawText(initial, cx, initY, p.textPaint)
        }

        // High-precision circular role ring border around circular avatar
        p.ringStrokePaint.color = if (isSos) Color.parseColor("#FF1744") else roleColor
        val strokeRadius = halfAv - (p.ringStrokePaint.strokeWidth / 2f)
        canvas.drawCircle(cx, cyAvatar, strokeRadius, p.ringStrokePaint)

        // 3. Render Live Status Pulsar Dot (Bottom-Right of Avatar)
        val dotRadius = 4f * density
        val dotCx = cx + halfAv - (2f * density)
        val dotCy = cyAvatar + halfAv - (2f * density)

        canvas.drawCircle(dotCx, dotCy, dotRadius + (1.5f * density), p.dotBorderPaint)

        p.dotFillPaint.color = when {
            isSos -> Color.parseColor("#FF1744")
            isOnline -> Color.parseColor("#22C55E")
            else -> Color.parseColor("#64748B")
        }
        canvas.drawCircle(dotCx, dotCy, dotRadius, p.dotFillPaint)

        // 4. Directional Heading Chevron
        val showChevron = precomputedShowChevron ?: run {
            val prefs = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
            val hideAzimuth = prefs.getBoolean("filter_hide_azimuth", true)
            val showChevronPref = prefs.getBoolean("show_heading_chevron", false)
            !hideAzimuth && showChevronPref && speedMps > 1.2f
        }
        if (showChevron && speedMps > 1.2f) {
            p.arrowPaint.color = roleColor
            val rad = Math.toRadians((bearing - 90.0))
            val arrowDist = halfAv + (6f * density)
            val tipX = (cx + arrowDist * cos(rad)).toFloat()
            val tipY = (cyAvatar + arrowDist * sin(rad)).toFloat()

            val baseRad1 = Math.toRadians((bearing - 90.0 + 145.0))
            val baseRad2 = Math.toRadians((bearing - 90.0 - 145.0))
            val baseDist = halfAv + (2f * density)
            val p1X = (cx + baseDist * cos(baseRad1)).toFloat()
            val p1Y = (cyAvatar + baseDist * sin(baseRad1)).toFloat()
            val p2X = (cx + baseDist * cos(baseRad2)).toFloat()
            val p2Y = (cyAvatar + baseDist * sin(baseRad2)).toFloat()

            val arrowPath = Path().apply {
                moveTo(tipX, tipY)
                lineTo(p1X, p1Y)
                lineTo(p2X, p2Y)
                close()
            }
            canvas.drawPath(arrowPath, p.arrowPaint)
        }

        // 5. Motion / Speed / SOS Badge (Bottom Overlay if applicable)
        if (hasMotionBadge) {
            val badgeTop = cyAvatar + halfAv + (3f * density)
            val badgeBottom = badgeTop + badgeHeight
            val badgeLeft = cx - (badgeWidth / 2f)
            val badgeRight = cx + (badgeWidth / 2f)
            val bRadius = badgeHeight / 2f

            val badgeRect = RectF(badgeLeft, badgeTop, badgeRight, badgeBottom)
            p.badgeBgPaint.color = if (isSos) Color.RED else Color.argb(240, 15, 23, 42)
            canvas.drawRoundRect(badgeRect, bRadius, bRadius, p.badgeBgPaint)

            p.badgeStrokePaint.color = if (isSos) Color.WHITE else roleColor
            canvas.drawRoundRect(badgeRect, bRadius, bRadius, p.badgeStrokePaint)

            val bTextY = badgeTop + (badgeHeight / 2f) - ((p.badgeTextPaint.descent() + p.badgeTextPaint.ascent()) / 2f)
            canvas.drawText(motionBadgeText, cx, bTextY, p.badgeTextPaint)
        }

        return resultBmp
    }
}
