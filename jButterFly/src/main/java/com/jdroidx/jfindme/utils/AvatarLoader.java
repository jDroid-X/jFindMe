package com.jdroidx.jfindme.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.widget.ImageView;

import java.io.File;

/**
 * 🎨 Centralized High-Definition Avatar Loader & Smart Geometry Normalizer (L7 OOPS Engine)
 * - Enhanced anti-aliased ARGB_8888 rendering with 2x High-DPI Resolution.
 * - Hardware-accelerated circular masking & smart CENTER_CROP alignment.
 * - Multi-tier LRU Bitmap Caching (40 high-res slots) for smooth 60fps scrolling.
 */
public class AvatarLoader {

    private static final android.util.LruCache<String, Bitmap> bitmapCache = new android.util.LruCache<>(60);
    private static final java.util.concurrent.ConcurrentHashMap<String, String> customFilePathCache = new java.util.concurrent.ConcurrentHashMap<>();
    private static final String NO_CUSTOM_FILE_SENTINEL = "";

    private static int calculateInSampleSize(BitmapFactory.Options options, int reqWidth, int reqHeight) {
        final int height = options.outHeight;
        final int width = options.outWidth;
        int inSampleSize = 1;
        if (height > reqHeight || width > reqWidth) {
            final int halfHeight = height / 2;
            final int halfWidth = width / 2;
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2;
            }
        }
        return inSampleSize;
    }

    private static Bitmap decodeSampledBitmapFromFile(String path, int reqSize) {
        if (path == null || path.isEmpty()) return null;
        try {
            BitmapFactory.Options boundsOpts = new BitmapFactory.Options();
            boundsOpts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, boundsOpts);
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null;

            BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
            decodeOpts.inSampleSize = calculateInSampleSize(boundsOpts, reqSize, reqSize);
            decodeOpts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            return BitmapFactory.decodeFile(path, decodeOpts);
        } catch (Exception e) {
            return null;
        }
    }

    private static Bitmap decodeSampledBitmapFromResource(android.content.res.Resources res, int resId, int reqSize) {
        if (res == null || resId == 0) return null;
        try {
            BitmapFactory.Options boundsOpts = new BitmapFactory.Options();
            boundsOpts.inJustDecodeBounds = true;
            BitmapFactory.decodeResource(res, resId, boundsOpts);
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null;

            BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
            decodeOpts.inSampleSize = calculateInSampleSize(boundsOpts, reqSize, reqSize);
            decodeOpts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            return BitmapFactory.decodeResource(res, resId, decodeOpts);
        } catch (Exception e) {
            return null;
        }
    }

    private static int parseAvatarCustomIndex(String avatarIdStr) {
        if (avatarIdStr == null) return 0;
        if (avatarIdStr.startsWith("avatar_custom_")) {
            try {
                int idx = Integer.parseInt(avatarIdStr.substring("avatar_custom_".length()).trim());
                return getResolvedAvatarIndex(idx);
            } catch (Exception ignored) {}
        }
        return 0;
    }

    // [Variables] AVATAR_DRAWABLE_RESOURCES | [Constants] 50 Built-in Avatars | [Dependencies] R.drawable | [Integration Points] Direct O(1) Fast Resource Access
    public static final int[] AVATAR_DRAWABLE_RESOURCES = new int[] {
        0, // 1-indexed padding
        com.jdroidx.jfindme.R.drawable.avatar_custom_1,
        com.jdroidx.jfindme.R.drawable.avatar_custom_2,
        com.jdroidx.jfindme.R.drawable.avatar_custom_3,
        com.jdroidx.jfindme.R.drawable.avatar_custom_4,
        com.jdroidx.jfindme.R.drawable.avatar_custom_5,
        com.jdroidx.jfindme.R.drawable.avatar_custom_6,
        com.jdroidx.jfindme.R.drawable.avatar_custom_7,
        com.jdroidx.jfindme.R.drawable.avatar_custom_8,
        com.jdroidx.jfindme.R.drawable.avatar_custom_9,
        com.jdroidx.jfindme.R.drawable.avatar_custom_10,
        com.jdroidx.jfindme.R.drawable.avatar_custom_11,
        com.jdroidx.jfindme.R.drawable.avatar_custom_12,
        com.jdroidx.jfindme.R.drawable.avatar_custom_13,
        com.jdroidx.jfindme.R.drawable.avatar_custom_14,
        com.jdroidx.jfindme.R.drawable.avatar_custom_15,
        com.jdroidx.jfindme.R.drawable.avatar_custom_16,
        com.jdroidx.jfindme.R.drawable.avatar_custom_17,
        com.jdroidx.jfindme.R.drawable.avatar_custom_18,
        com.jdroidx.jfindme.R.drawable.avatar_custom_19,
        com.jdroidx.jfindme.R.drawable.avatar_custom_20,
        com.jdroidx.jfindme.R.drawable.avatar_custom_21,
        com.jdroidx.jfindme.R.drawable.avatar_custom_22,
        com.jdroidx.jfindme.R.drawable.avatar_custom_23,
        com.jdroidx.jfindme.R.drawable.avatar_custom_24,
        com.jdroidx.jfindme.R.drawable.avatar_custom_25,
        com.jdroidx.jfindme.R.drawable.avatar_custom_26,
        com.jdroidx.jfindme.R.drawable.avatar_custom_27,
        com.jdroidx.jfindme.R.drawable.avatar_custom_28,
        com.jdroidx.jfindme.R.drawable.avatar_custom_29,
        com.jdroidx.jfindme.R.drawable.avatar_custom_30,
        com.jdroidx.jfindme.R.drawable.avatar_custom_31,
        com.jdroidx.jfindme.R.drawable.avatar_custom_32,
        com.jdroidx.jfindme.R.drawable.avatar_custom_33,
        com.jdroidx.jfindme.R.drawable.avatar_custom_34,
        com.jdroidx.jfindme.R.drawable.avatar_custom_35,
        com.jdroidx.jfindme.R.drawable.avatar_custom_36,
        com.jdroidx.jfindme.R.drawable.avatar_custom_37,
        com.jdroidx.jfindme.R.drawable.avatar_custom_38,
        com.jdroidx.jfindme.R.drawable.avatar_custom_39,
        com.jdroidx.jfindme.R.drawable.avatar_custom_40,
        com.jdroidx.jfindme.R.drawable.avatar_custom_41,
        com.jdroidx.jfindme.R.drawable.avatar_custom_42,
        com.jdroidx.jfindme.R.drawable.avatar_custom_43,
        com.jdroidx.jfindme.R.drawable.avatar_custom_44,
        com.jdroidx.jfindme.R.drawable.avatar_custom_45,
        com.jdroidx.jfindme.R.drawable.avatar_custom_46,
        com.jdroidx.jfindme.R.drawable.avatar_custom_47,
        com.jdroidx.jfindme.R.drawable.avatar_custom_48,
        com.jdroidx.jfindme.R.drawable.avatar_custom_49,
        com.jdroidx.jfindme.R.drawable.avatar_custom_50
    };

    /**
     * ⚡ O(1) Instant Direct Compile-Time Resource Lookup (Bypasses getIdentifier reflection)
     */
    public static int getAvatarDrawableRes(int index) {
        if (index >= 1 && index <= 50) {
            return AVATAR_DRAWABLE_RESOURCES[index];
        }
        return com.jdroidx.jfindme.R.drawable.butterfly;
    }

    public static int getResolvedAvatarIndex(int id) {
        if (id == -1 || id == 999) return -1;
        if (id >= 1 && id <= 50) return id;
        return (id % 50 == 0) ? 50 : (Math.abs(id) % 50);
    }

    /**
     * 🚀 High-Quality Circular Bitmap Masking with Anti-Aliasing
     */
    public static Bitmap createCircularBitmap(Bitmap src, int targetSize) {
        if (src == null) return null;
        Bitmap output = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        Rect srcRect;
        int minDim = Math.min(src.getWidth(), src.getHeight());
        int srcX = (src.getWidth() - minDim) / 2;
        int srcY = (src.getHeight() - minDim) / 2;
        srcRect = new Rect(srcX, srcY, srcX + minDim, srcY + minDim);

        RectF dstRect = new RectF(0, 0, targetSize, targetSize);
        canvas.drawARGB(0, 0, 0, 0);
        canvas.drawCircle(targetSize / 2f, targetSize / 2f, targetSize / 2f, paint);

        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        canvas.drawBitmap(src, srcRect, dstRect, paint);
        return output;
    }

    /**
     * ⭕ SSOT: Enforces 100% Hardware-Accelerated True Circular Masking on any ImageView.
     * Prevents square bitmaps or rectangular asset drawables from breaking circular UI standards.
     * [Variables] targetView | [Constants] None | [Dependencies] ViewOutlineProvider, Outline | [Integration Points] NetworkGatewayActivity, FamilyFriendsActivity, MapActivity
     */
    public static void applyCircularShape(ImageView targetView) {
        if (targetView == null) return;
        targetView.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(android.view.View view, android.graphics.Outline outline) {
                outline.setOval(0, 0, view.getWidth(), view.getHeight());
            }
        });
        targetView.setClipToOutline(true);
    }

    /**
     * 🚀 Binds the local user's equipped avatar to any ImageView with optimal Center Crop and Circular Masking
     */
    public static void bindCurrentUserAvatar(Context context, ImageView targetView) {
        if (targetView == null || context == null) return;
        applyCircularShape(targetView);
        
        // 🔧 NULL-002: Add null safety for all operations
        try {
            targetView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            targetView.setAdjustViewBounds(false);

            String prefsName = "system_registry";
            android.content.SharedPreferences prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE);
            if (prefs == null) return;
            
            int currentId = prefs.getInt("equipped_avatar_id", 1);
            String customPath = prefs.getString("equipped_vrm_string", "");

            if (currentId == -1 || currentId == 999) {
                String cacheKey = "local_custom_hq_" + customPath;
                Bitmap cached = bitmapCache.get(cacheKey);
                if (cached != null) {
                    targetView.setImageBitmap(cached);
                    return;
                }

                File targetFile = null;
                if (!customPath.isEmpty()) targetFile = new File(customPath);
                if (targetFile == null || !targetFile.exists()) {
                    targetFile = new File(context.getFilesDir() + "/avatars", "custom_photo.png");
                }

                if (targetFile.exists()) {
                    Bitmap b = decodeSampledBitmapFromFile(targetFile.getAbsolutePath(), 256);
                    if (b != null) {
                        Bitmap circ = createCircularBitmap(b, Math.min(Math.max(b.getWidth(), 128), 256));
                        Bitmap toCache = (circ != null) ? circ : b;
                        bitmapCache.put(cacheKey, toCache);
                        targetView.setImageBitmap(toCache);
                        return;
                    }
                }
            }

            int dynIdx = getResolvedAvatarIndex(currentId);
            int dynRes = (dynIdx > 0) ? getAvatarDrawableRes(dynIdx) : com.jdroidx.jfindme.R.drawable.butterfly;
            targetView.setImageResource(dynRes != 0 ? dynRes : android.R.drawable.ic_menu_myplaces);
        } catch (Exception e) {
            // Silently ignore any avatar loading errors
        }
    }

    /**
     * ⚡ O(1) Zero-I/O RAM Check: Returns cached Bitmap ONLY if already warm in memory (never touches disk/resources).
     */
    public static Bitmap getCachedAvatarBitmapIfPresent(Context context, boolean isSelf, String deviceId, String avatarIdStr, int targetSize) {
        if (context == null || bitmapCache == null) return null;
        int doubleSize = Math.max(64, targetSize * 2);
        String cacheKey;
        if (isSelf) {
            int currentId = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
                    .getInt("equipped_avatar_id", 1);
            cacheKey = "ME_ID_HQ_" + currentId + "_S_" + doubleSize;
        } else {
            String devKey = (deviceId != null && !deviceId.isEmpty()) ? deviceId : "GLOBAL";
            cacheKey = "REMOTE_HQ_" + devKey + "_" + (avatarIdStr != null ? avatarIdStr : "") + "_S_" + doubleSize;
        }
        Bitmap cached = bitmapCache.get(cacheKey);
        return (cached != null && !cached.isRecycled()) ? cached : null;
    }

    /**
     * 🚀 Generates/retrieves High-Fidelity Bitmap of current user's avatar (2x Double Resolution)
     */
    public static Bitmap getCurrentUserAvatarBitmap(Context context, int targetSize) {
        if (context == null) return null;
        int doubleSize = Math.max(64, targetSize * 2); // Enhanced 2x super-sampled fidelity
        int currentId = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
                               .getInt("equipped_avatar_id", 1);
        String cacheKey = "ME_ID_HQ_" + currentId + "_S_" + doubleSize;
        Bitmap cached = bitmapCache.get(cacheKey);
        if (cached != null && !cached.isRecycled()) return cached;

        String customPath = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
                               .getString("equipped_vrm_string", "");

        Bitmap result = null;
        if (currentId == -1 || currentId == 999) {
            File targetFile = null;
            if (!customPath.isEmpty()) targetFile = new File(customPath);
            if (targetFile == null || !targetFile.exists()) {
                targetFile = new File(context.getFilesDir() + "/avatars", "custom_photo.png");
            }

            if (targetFile.exists()) {
                Bitmap raw = decodeSampledBitmapFromFile(targetFile.getAbsolutePath(), doubleSize);
                if (raw != null) {
                    result = (raw.getWidth() == doubleSize && raw.getHeight() == doubleSize)
                            ? raw
                            : Bitmap.createScaledBitmap(raw, doubleSize, doubleSize, true);
                    bitmapCache.put(cacheKey, result);
                    return result;
                }
            }
        }

        int dynIdx = getResolvedAvatarIndex(currentId);
        int resId = (dynIdx > 0) ? getAvatarDrawableRes(dynIdx) : com.jdroidx.jfindme.R.drawable.butterfly;

        Bitmap raw = decodeSampledBitmapFromResource(context.getResources(), resId, doubleSize);
        if (raw == null) {
            result = Bitmap.createBitmap(doubleSize, doubleSize, Bitmap.Config.ARGB_8888);
            new Canvas(result).drawColor(android.graphics.Color.LTGRAY);
        } else {
            result = (raw.getWidth() == doubleSize && raw.getHeight() == doubleSize)
                    ? raw
                    : Bitmap.createScaledBitmap(raw, doubleSize, doubleSize, true);
        }
        bitmapCache.put(cacheKey, result);
        return result;
    }

    // [Variables] context, deviceId, avatarIdStr, avatarsDir, clean, candidates, f, firstUnderscore, lastUnderscore, extractedAgent | [Constants] "avatars", "_custom.png" | [Dependencies] File, DeviceIdentityHelper | [Integration Points] AvatarLoader, MapActivity, MultiMarkerEngine
    public static File resolveCustomAvatarFile(Context context, String deviceId, String avatarIdStr) {
        if (context == null) return null;
        String mapKey = (deviceId != null ? deviceId : "") + "|" + (avatarIdStr != null ? avatarIdStr : "");
        String cachedPath = customFilePathCache.get(mapKey);
        if (cachedPath != null) {
            if (NO_CUSTOM_FILE_SENTINEL.equals(cachedPath)) return null;
            File cf = new File(cachedPath);
            if (cf.exists() && cf.length() > 0) return cf;
            customFilePathCache.remove(mapKey);
        }

        File avatarsDir = new File(context.getFilesDir(), "avatars");
        if (!avatarsDir.exists()) {
            customFilePathCache.put(mapKey, NO_CUSTOM_FILE_SENTINEL);
            return null;
        }

        java.util.List<String> candidates = new java.util.ArrayList<>();
        if (deviceId != null && !deviceId.trim().isEmpty()) {
            String clean = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(deviceId.trim());
            candidates.add(deviceId.trim());
            candidates.add(clean);
            if (!clean.startsWith("HW_")) candidates.add("HW_" + clean);
            if (clean.startsWith("HW_")) candidates.add(clean.substring(3));
        }

        if (avatarIdStr != null && avatarIdStr.startsWith("AV_")) {
            // Format is AV_{agentId}_{seq}
            try {
                int firstUnderscore = avatarIdStr.indexOf('_');
                int lastUnderscore = avatarIdStr.lastIndexOf('_');
                if (firstUnderscore >= 0 && lastUnderscore > firstUnderscore) {
                    String extractedAgent = avatarIdStr.substring(firstUnderscore + 1, lastUnderscore);
                    candidates.add(extractedAgent);
                    candidates.add("HW_" + extractedAgent);
                }
            } catch (Exception ignored) {}
        }

        for (String idCandidate : candidates) {
            File f = new File(avatarsDir, idCandidate + "_custom.png");
            if (f.exists() && f.length() > 0) {
                customFilePathCache.put(mapKey, f.getAbsolutePath());
                return f;
            }
        }
        customFilePathCache.put(mapKey, NO_CUSTOM_FILE_SENTINEL);
        return null;
    }

    /**
     * 🚀 High-Fidelity Remote Avatar Bitmap Resolver (Bounded Subsampled Resolution)
     */
    public static Bitmap getRemoteAvatarBitmap(Context context, String avatarIdStr, int targetSize) {
        return getRemoteAvatarBitmap(context, null, avatarIdStr, targetSize);
    }

    public static Bitmap getRemoteAvatarBitmap(Context context, String deviceId, String avatarIdStr, int targetSize) {
        if (context == null) return null;
        int doubleSize = Math.max(64, targetSize * 2);
        String devKey = (deviceId != null && !deviceId.isEmpty()) ? deviceId : "GLOBAL";
        String cacheKey = "REMOTE_HQ_" + devKey + "_" + (avatarIdStr != null ? avatarIdStr : "") + "_S_" + doubleSize;
        Bitmap cached = bitmapCache.get(cacheKey);
        if (cached != null && !cached.isRecycled()) return cached;

        // 🛡️ PHYSICAL DISK TRUTH CHECK: If a device-specific custom avatar exists on disk, load it cleanly!
        File peerCustomFile = resolveCustomAvatarFile(context, deviceId, avatarIdStr);
        if (peerCustomFile != null) {
            Bitmap b = decodeSampledBitmapFromFile(peerCustomFile.getAbsolutePath(), doubleSize);
            if (b != null) {
                Bitmap customRes = (b.getWidth() == doubleSize && b.getHeight() == doubleSize)
                        ? b
                        : Bitmap.createScaledBitmap(b, doubleSize, doubleSize, true);
                bitmapCache.put(cacheKey, customRes);
                return customRes;
            }
        }

        int resId = 0;
        if (avatarIdStr != null && !avatarIdStr.isEmpty()) {
            if (avatarIdStr.startsWith("/") || avatarIdStr.contains("avatars/")) {
                Bitmap raw = decodeSampledBitmapFromFile(avatarIdStr, doubleSize);
                if (raw != null) {
                    Bitmap customRes = (raw.getWidth() == doubleSize && raw.getHeight() == doubleSize)
                            ? raw
                            : Bitmap.createScaledBitmap(raw, doubleSize, doubleSize, true);
                    bitmapCache.put(cacheKey, customRes);
                    return customRes;
                }
            }

            boolean isVrm = avatarIdStr.contains(".vrm");
            int namedCustomIdx = parseAvatarCustomIndex(avatarIdStr);
            if (namedCustomIdx > 0) {
                resId = getAvatarDrawableRes(namedCustomIdx);
            } else if (avatarIdStr.equals("butterfly") || avatarIdStr.equalsIgnoreCase("butterfly_angel") || avatarIdStr.equalsIgnoreCase("AngleButterfly")) {
                resId = com.jdroidx.jfindme.R.drawable.butterfly;
            } else if (avatarIdStr.startsWith("data:image/") || avatarIdStr.length() > 200) {
                // Direct Base64 data payload
                try {
                    String cleanB64 = avatarIdStr.contains(",") ? avatarIdStr.substring(avatarIdStr.indexOf(",") + 1) : avatarIdStr;
                    byte[] decoded = android.util.Base64.decode(cleanB64, android.util.Base64.DEFAULT);
                    BitmapFactory.Options b64Bounds = new BitmapFactory.Options();
                    b64Bounds.inJustDecodeBounds = true;
                    BitmapFactory.decodeByteArray(decoded, 0, decoded.length, b64Bounds);
                    BitmapFactory.Options b64Opts = new BitmapFactory.Options();
                    b64Opts.inSampleSize = calculateInSampleSize(b64Bounds, doubleSize, doubleSize);
                    b64Opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
                    Bitmap b64Bmp = BitmapFactory.decodeByteArray(decoded, 0, decoded.length, b64Opts);
                    if (b64Bmp != null) {
                        Bitmap customRes = (b64Bmp.getWidth() == doubleSize && b64Bmp.getHeight() == doubleSize)
                                ? b64Bmp
                                : Bitmap.createScaledBitmap(b64Bmp, doubleSize, doubleSize, true);
                        bitmapCache.put(cacheKey, customRes);
                        return customRes;
                    }
                } catch (Exception ignored) {}
            } else if (isVrm || avatarIdStr.equals("-1") || avatarIdStr.equals("999") || avatarIdStr.contains("custom_photo") || avatarIdStr.startsWith("AV_")) {
                // 🛡️ Self Hardware Identity Anchor (never load host user's custom_photo.png for remote peers!)
                if (deviceId != null && !deviceId.isEmpty()) {
                    String selfAgent = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(context);
                    String selfAuth = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
                    if (deviceId.equals(selfAgent) || (selfAuth != null && deviceId.equals(selfAuth)) || "SELF_USER".equals(deviceId) || "You".equalsIgnoreCase(deviceId)) {
                        File selfCustom = new File(context.getFilesDir() + "/avatars", "custom_photo.png");
                        if (selfCustom.exists()) {
                            Bitmap b = decodeSampledBitmapFromFile(selfCustom.getAbsolutePath(), doubleSize);
                            if (b != null) {
                                Bitmap customRes = (b.getWidth() == doubleSize && b.getHeight() == doubleSize)
                                        ? b
                                        : Bitmap.createScaledBitmap(b, doubleSize, doubleSize, true);
                                bitmapCache.put(cacheKey, customRes);
                                return customRes;
                            }
                        }
                    }
                }
                int seed = (deviceId != null && !deviceId.isEmpty()) ? deviceId.hashCode() : avatarIdStr.hashCode();
                int dynamicIdx = Math.abs(seed % 50) + 1;
                resId = getAvatarDrawableRes(dynamicIdx);
            } else if (avatarIdStr.matches("^\\d+$")) {
                // [Variables] idVal, dynamicIdx, resId | [Constants] None | [Dependencies] NumberFormatException | [Integration Points] FamilyFriendsActivity, MapActivity
                try {
                    int idVal = Integer.parseInt(avatarIdStr);
                    int dynamicIdx = getResolvedAvatarIndex(idVal);
                    resId = (dynamicIdx > 0) ? getAvatarDrawableRes(dynamicIdx) : com.jdroidx.jfindme.R.drawable.butterfly;
                } catch (NumberFormatException nfe) {
                    int dynamicIdx = Math.abs(avatarIdStr.hashCode() % 50) + 1;
                    resId = getAvatarDrawableRes(dynamicIdx);
                }
            } else {
                resId = com.jdroidx.jfindme.R.drawable.butterfly;
            }
        }

        if (resId == 0) resId = com.jdroidx.jfindme.R.drawable.butterfly;

        Bitmap raw = decodeSampledBitmapFromResource(context.getResources(), resId, doubleSize);
        Bitmap result;
        if (raw == null) {
            result = Bitmap.createBitmap(doubleSize, doubleSize, Bitmap.Config.ARGB_8888);
            new Canvas(result).drawColor(android.graphics.Color.LTGRAY);
        } else {
            result = (raw.getWidth() == doubleSize && raw.getHeight() == doubleSize)
                    ? raw
                    : Bitmap.createScaledBitmap(raw, doubleSize, doubleSize, true);
        }
        bitmapCache.put(cacheKey, result);
        return result;
    }

    /**
     * 🚀 Centralized Smart-Fit Avatar Binder with Proportional Scaling & Optional Grey Mode
     * [Variables] context, targetView, deviceId, avatarIdStr, isGreyMode | [Constants] defaultRes, dynamicIdx | [Dependencies] ImageView, Bitmap, File | [Integration Points] MapActivity, FamilyFriendsActivity
     */
    public static void bindAvatar(Context context, ImageView targetView, String avatarIdStr) {
        bindAvatar(context, targetView, null, avatarIdStr, false);
    }

    public static void bindAvatar(Context context, ImageView targetView, String avatarIdStr, boolean isGreyMode) {
        bindAvatar(context, targetView, null, avatarIdStr, isGreyMode);
    }

    public static void bindAvatar(Context context, ImageView targetView, String deviceId, String avatarIdStr) {
        bindAvatar(context, targetView, deviceId, avatarIdStr, false);
    }

    public static void bindAvatar(Context context, ImageView targetView, String deviceId, String avatarIdStr, boolean isGreyMode) {
        if (targetView == null || context == null) return;
        applyCircularShape(targetView);
        targetView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        targetView.setAdjustViewBounds(false);

        if (isGreyMode) {
            android.graphics.ColorMatrix cm = new android.graphics.ColorMatrix();
            cm.setSaturation(0f); // Complete desaturation -> Grey Mode
            targetView.setColorFilter(new android.graphics.ColorMatrixColorFilter(cm));
            targetView.setAlpha(0.60f); // 60% opacity for grey ghost appearance
        } else {
            targetView.clearColorFilter();
            targetView.setAlpha(1.0f);
        }

        int defaultRes = com.jdroidx.jfindme.R.drawable.butterfly;

        if (!isGreyMode && deviceId != null && !deviceId.isEmpty() && DevicePresentationResolver.isSelfDevice(context, deviceId)) {
            bindCurrentUserAvatar(context, targetView);
            return;
        }

        // [Variables] deviceId, avatarIdStr | [Constants] DEFAULT_AVATAR | [Dependencies] DevicePresentationResolver | [Integration Points] SSOT Avatar Resolution
        if ((avatarIdStr == null || avatarIdStr.isEmpty()) && deviceId != null && !deviceId.isEmpty()) {
            avatarIdStr = DevicePresentationResolver.resolveAvatarId(context, deviceId, avatarIdStr);
        }

        if (avatarIdStr == null || avatarIdStr.isEmpty()) {
            if (deviceId == null || deviceId.isEmpty() || !DevicePresentationResolver.isSelfDevice(context, deviceId)) {
                targetView.setImageResource(defaultRes);
                return;
            }
            avatarIdStr = "1";
        }

        String devKey = (deviceId != null && !deviceId.isEmpty()) ? deviceId : "GLOBAL";
        String circKey = "BIND_CIRC_" + devKey + "_" + avatarIdStr;
        Bitmap cachedBind = bitmapCache.get(circKey);
        if (cachedBind != null && !cachedBind.isRecycled()) {
            targetView.setImageBitmap(cachedBind);
            return;
        }

        File peerCustom = resolveCustomAvatarFile(context, deviceId, avatarIdStr);
        if (peerCustom != null && peerCustom.exists()) {
            Bitmap b = decodeSampledBitmapFromFile(peerCustom.getAbsolutePath(), 256);
            if (b != null) {
                Bitmap circ = createCircularBitmap(b, Math.min(Math.max(b.getWidth(), 128), 256));
                Bitmap toBind = (circ != null) ? circ : b;
                bitmapCache.put(circKey, toBind);
                targetView.setImageBitmap(toBind);
                return;
            }
        }

        if (deviceId != null && !deviceId.isEmpty()) {
            // 🛡️ Self Hardware Identity Anchor: Canonical SSOT check for custom_photo.png
            if (DevicePresentationResolver.isSelfDevice(context, deviceId)) {
                File selfCustom = new File(context.getFilesDir() + "/avatars", "custom_photo.png");
                if (selfCustom.exists()) {
                    Bitmap b = decodeSampledBitmapFromFile(selfCustom.getAbsolutePath(), 256);
                    if (b != null) {
                        Bitmap circ = createCircularBitmap(b, Math.min(Math.max(b.getWidth(), 128), 256));
                        Bitmap toBind = (circ != null) ? circ : b;
                        bitmapCache.put(circKey, toBind);
                        targetView.setImageBitmap(toBind);
                        return;
                    }
                }
            }
        }

        if (avatarIdStr.startsWith("/") || avatarIdStr.contains("avatars/")) {
            File targetFile = new File(avatarIdStr);
            if (targetFile.exists()) {
                Bitmap b = decodeSampledBitmapFromFile(targetFile.getAbsolutePath(), 256);
                if (b != null) {
                    Bitmap circ = createCircularBitmap(b, Math.min(Math.max(b.getWidth(), 128), 256));
                    Bitmap toBind = (circ != null) ? circ : b;
                    bitmapCache.put(circKey, toBind);
                    targetView.setImageBitmap(toBind);
                    return;
                }
            }
        }

        int resId = 0;
        int namedCustomIdx = parseAvatarCustomIndex(avatarIdStr);
        if (namedCustomIdx > 0) {
            resId = getAvatarDrawableRes(namedCustomIdx);
        } else if (avatarIdStr.equals("butterfly") || avatarIdStr.equalsIgnoreCase("butterfly_angel") || avatarIdStr.equalsIgnoreCase("AngleButterfly")) {
            resId = defaultRes;
        } else if (avatarIdStr.matches("^\\d+$")) {
            // [Variables] idVal, dynamicIdx, resId | [Constants] None | [Dependencies] NumberFormatException | [Integration Points] FamilyFriendsActivity, MapActivity
            try {
                int idVal = Integer.parseInt(avatarIdStr);
                int dynamicIdx = getResolvedAvatarIndex(idVal);
                resId = (dynamicIdx > 0) ? getAvatarDrawableRes(dynamicIdx) : defaultRes;
            } catch (NumberFormatException nfe) {
                int seed = (deviceId != null && !deviceId.isEmpty()) ? deviceId.hashCode() : avatarIdStr.hashCode();
                int dynamicIdx = Math.abs(seed % 50) + 1;
                resId = getAvatarDrawableRes(dynamicIdx);
            }
        } else if (avatarIdStr.equals("-1") || avatarIdStr.equals("999") || avatarIdStr.contains("custom_photo") || avatarIdStr.contains(".vrm") || avatarIdStr.startsWith("AV_")) {
            int seed = (deviceId != null && !deviceId.isEmpty()) ? deviceId.hashCode() : avatarIdStr.hashCode();
            int dynamicIdx = Math.abs(seed % 50) + 1;
            resId = getAvatarDrawableRes(dynamicIdx);
        } else {
            resId = defaultRes;
        }

        if (resId == 0) {
            resId = defaultRes;
        }
        targetView.setImageResource(resId);
    }

    // [Variables] context, deviceId, avatarIdStr, targetSize, devKey, cacheKey, cached, raw, circular | [Constants] None | [Dependencies] Bitmap, Canvas, Paint, Context | [Integration Points] MultiMarkerEngine, MapActivity
    // Circular Avatar Resolution: Combines getRemoteAvatarBitmap and createCircularBitmap with compound caching
    public static Bitmap getCircularAvatarBitmap(Context context, String avatarIdStr, int targetSize) {
        return getCircularAvatarBitmap(context, null, avatarIdStr, targetSize);
    }

    public static Bitmap getCircularAvatarBitmap(Context context, String deviceId, String avatarIdStr, int targetSize) {
        if (context == null) return null;
        String devKey = (deviceId != null && !deviceId.isEmpty()) ? deviceId : "GLOBAL";
        String cacheKey = "CIRCULAR_HQ_" + devKey + "_" + (avatarIdStr != null ? avatarIdStr : "") + "_S_" + targetSize;
        Bitmap cached = bitmapCache.get(cacheKey);
        if (cached != null && !cached.isRecycled()) {
            return cached;
        }
        Bitmap raw = getRemoteAvatarBitmap(context, deviceId, avatarIdStr, targetSize);
        if (raw == null) return null;
        Bitmap circular = createCircularBitmap(raw, targetSize);
        if (circular != null) {
            bitmapCache.put(cacheKey, circular);
        }
        return circular;
    }

    public static Bitmap getCompositeMarkerBitmap(Context context, String avatarId, int strokeColor, int sizePx) {
        return getCompositeMarkerBitmap(context, null, avatarId, strokeColor, sizePx);
    }

    public static Bitmap getCompositeMarkerBitmap(Context context, String deviceId, String avatarId, int strokeColor, int sizePx) {
        if (context == null) return null;
        String devKey = (deviceId != null && !deviceId.isEmpty()) ? deviceId : "GLOBAL";
        String cacheKey = "marker_" + devKey + "_" + (avatarId != null ? avatarId : "") + "_" + strokeColor + "_" + sizePx;
        Bitmap cached = bitmapCache.get(cacheKey);
        if (cached != null && !cached.isRecycled()) {
            return cached;
        }

        Bitmap base = getCircularAvatarBitmap(context, deviceId, avatarId, sizePx);
        if (base == null) return null;

        Bitmap composited = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(composited);

        Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setColor(strokeColor);
        float strokeWidth = sizePx * 0.08f;
        ringPaint.setStrokeWidth(strokeWidth);

        canvas.drawBitmap(base, 0, 0, null);
        canvas.drawCircle(sizePx / 2f, sizePx / 2f, (sizePx - strokeWidth) / 2f, ringPaint);

        bitmapCache.put(cacheKey, composited);
        return composited;
    }

    // [Variables] deviceId, snapshot, key | [Constants] None | [Dependencies] LruCache, Map | [Integration Points] MapActivity, LocationRepository
    /**
     * 🎯 Targeted Eviction: Removes only avatar cache entries belonging to a specific device ID,
     * preserving other fleet node bitmaps to prevent heap thrashing and 60fps drops.
     */
    public static void evictDevice(String deviceId) {
        if (deviceId == null || deviceId.isEmpty()) return;
        String clean = com.jdroidx.jfindme.utils.DeviceIdentityHelper.toCanonicalAgentId(deviceId);
        if (bitmapCache != null) {
            try {
                java.util.Map<String, Bitmap> snapshot = bitmapCache.snapshot();
                for (String key : snapshot.keySet()) {
                    if (key.contains(deviceId) || (clean != null && !clean.isEmpty() && key.contains(clean))) {
                        bitmapCache.remove(key);
                    }
                }
            } catch (Exception ignored) {}
        }
        try {
            for (String key : customFilePathCache.keySet()) {
                if (key.contains(deviceId) || (clean != null && !clean.isEmpty() && key.contains(clean))) {
                    customFilePathCache.remove(key);
                }
            }
        } catch (Exception ignored) {}
        try {
            AvatarCalloutGenerator.evictDevice(deviceId);
            com.jdroidx.jfindme.engine.map.MultiMarkerEngine.invalidateDevice(deviceId);
        } catch (Exception ignored) {}
    }

    /**
     * 🎯 Targeted Self Eviction: Evicts only host/self cached bitmaps without wiping fleet peers.
     */
    public static void evictSelf() {
        if (bitmapCache != null) {
            try {
                java.util.Map<String, Bitmap> snapshot = bitmapCache.snapshot();
                for (String key : snapshot.keySet()) {
                    if (key.startsWith("ME_ID_HQ_") || key.startsWith("local_custom_hq_")) {
                        bitmapCache.remove(key);
                    }
                }
            } catch (Exception ignored) {}
        }
        try {
            AvatarCalloutGenerator.clearCache();
            com.jdroidx.jfindme.engine.map.MultiMarkerEngine.invalidateSelfMarkers();
        } catch (Exception ignored) {}
    }

    public static void clearCache() {
        clearBitmapOnlyCache();
        try {
            AvatarCalloutGenerator.clearCache();
            com.jdroidx.jfindme.engine.map.MultiMarkerEngine.invalidateAllIconsOnly();
        } catch (Exception ignored) {}
    }

    public static void clearBitmapOnlyCache() {
        if (bitmapCache != null) bitmapCache.evictAll();
        customFilePathCache.clear();
    }
}
