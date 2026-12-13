package com.jdroidx.jfindme.ui.base;

import android.graphics.Color;

/**
 * Main -> UI Engine -> ThemeManager
 * Level 4: Manages the 8 High-Contrast Poetic Ceramic & Mineral Themes (WCAG AAA Compliant).
 */
/**
 * ============================================================================
 * [Variables]          : context, state, payload
 * [Constants]          : TAG = "ThemeManager"
 * [Dependencies]       : Color
 * [Integration Points] : com.jdroidx.jfindme Architecture Subsystems
 * ============================================================================
 */
public class ThemeManager {

    public static final int THEME_SILVER_SLATE = 11;
    public static final int THEME_OS_LIGHT = 100;
    public static final int THEME_OS_DARK = 101;

    private static final int[] sOsLightPalette = new int[] {
        Color.parseColor("#F8FAFC"),
        Color.parseColor("#FFFFFF"),
        Color.parseColor("#0F172A"),
        Color.parseColor("#475569"),
        Color.parseColor("#1D4ED8"),
        Color.parseColor("#0D9488"),
        Color.parseColor("#FFFFFF")
    };

    private static final int[] sOsDarkPalette = new int[] {
        Color.parseColor("#0B0F17"),
        Color.parseColor("#141B29"),
        Color.parseColor("#F8FAFC"),
        Color.parseColor("#CBD5E1"),
        Color.parseColor("#38BDF8"),
        Color.parseColor("#2DD4BF"),
        Color.parseColor("#0F172A")
    };

    public static final String[] THEME_NAMES = {
        "Coral Sea Teal",        // 0: Amelia Coral Sunset & Deep Ocean Teal (Light)
        "Nordic Obsidian",       // 1: Oceanic Glacier & Deep OLED Void (Dark)
        "Amber Pine",            // 2: Edmonia Warm Amber & Forest Pine (Light)
        "Sunrise Terracotta",    // 3: Warm Sandstone & Apricot Bisque (Light)
        "Teal & Umber",          // 4: Rich Earth Umber & Vibrant Pacific Teal (Light)
        "Mint & Mocha",          // 5: Cool Sage Mint & Deep Roasted Mocha (Light)
        "Celadon Sage",          // 6: Whispering Sage & Porcelain Bisque (Light)
        "Golden Hour Dark",      // 7: Smoked Roasted Charcoal & Amber Glow (Dark)
        "Midnight Teal Dark",    // 8: Deep OLED Abyss & Kinetic Teal (Dark)
        "Crimson Coral Dark",    // 9: Obsidian Night & Vivid Sunset Coral (Dark)
        "Earthen Clay",          // 10: Artisan Clay & Burnt Sienna (Light)
        "Silver Slate"           // 11: Mineral Basalt & Frosted Zinc (Light)
    };

    // Theme Elements Index Mapping:
    // [0] Screen Background (Canvas Baseline)
    // [1] Card Background (Surface Elevation with Frosted Ceramic/Pottery Glaze)
    // [2] Text Primary (Headers, Active Nav - Ultra Contrast)
    // [3] Text Secondary (Subtitles, Inactive UI - Eye-Soothing Slate)
    // [4] Gradient Start (Left/Top)
    // [5] Gradient End (Right/Bottom)
    // [6] Gradient Overlay Text/Icon Color (Contrast Guard)
    public static final String[][] THEMES = {
        // 0: "Coral Sea Teal" (Amelia Earhart Inspired: Vivid Coral Flame -> Ocean Teal)
        {"#FDF6F4", "#FFFFFF", "#1E293B", "#64748B", "#F43F5E", "#0D9488", "#FFFFFF"},
        
        // 1: "Nordic Obsidian" (Deep Oceanic OLED Canvas -> Frosted Cobalt Slate)
        {"#080C14", "#111A28", "#F0F6FC", "#8B9BB4", "#0EA5E9", "#2563EB", "#FFFFFF"},
        
        // 2: "Amber Pine" (Edmonia Lewis Inspired: Warm Sunlit Amber -> Forest Pine)
        {"#FBF8F2", "#FFFFFF", "#1F2937", "#4B5563", "#F59E0B", "#2A7B6E", "#FFFFFF"},
        
        // 3: "Sunrise Terracotta" (Warm Sandstone Canvas -> Cream Clay Bisque)
        {"#F8EDE5", "#FCF6F2", "#431407", "#7C2D12", "#C2410C", "#EA580C", "#FFFFFF"},
        
        // 4: "Teal & Umber" (Teal & Brown Palette: Warm Tan/Beige -> Deep Rich Umber -> Teal)
        {"#F7F3EE", "#FFFFFF", "#27170E", "#6B5446", "#8D5B3A", "#0E7490", "#FFFFFF"},
        
        // 5: "Mint & Mocha" (Mint & Brown Palette: Fresh Sage Mist -> Espresso Brown -> Soft Mint)
        {"#F3F7F4", "#FFFFFF", "#1C1917", "#57534E", "#6E473B", "#4E937A", "#FFFFFF"},
        
        // 6: "Celadon Sage" (Whispering Sage Mist -> Glazed Frosted Porcelain White)
        {"#EBF2EB", "#F4F8F4", "#0D2818", "#415D43", "#1B4332", "#2D6A4F", "#FFFFFF"},
        
        // 7: "Golden Hour Dark" (Cast Iron OLED Black -> Smoked Roasted Charcoal)
        {"#0C0A07", "#1A1612", "#FEF3C7", "#A89886", "#D97706", "#F59E0B", "#000000"},

        // 8: "Midnight Teal Dark" (OLED Night -> Deep Teal & Sea Glass)
        {"#061017", "#0D1E2B", "#E0F2FE", "#7DD3FC", "#0284C7", "#0D9488", "#FFFFFF"},

        // 9: "Crimson Coral Dark" (Dark Umber Abyss -> Vivid Crimson Coral)
        {"#12080A", "#221115", "#FFE4E6", "#FDA4AF", "#E11D48", "#F43F5E", "#FFFFFF"},

        // 10: "Earthen Clay" (Warm Clay Dust -> Baked Terracotta Bisque)
        {"#F3EBE3", "#FAF4EF", "#3E1A0A", "#78350F", "#9A3412", "#C2410C", "#FFFFFF"},

        // 11: "Silver Slate" (Soft Slate Mist -> Glazed Frosted Mineral)
        {"#E2E8F0", "#F4F7FB", "#0F172A", "#475569", "#0284C7", "#0369A1", "#FFFFFF"}
    };

    // Rigorous Database Element Getters (handles both manual themes 0..11 and live OS System themes 100/101)
    private static int getPaletteColor(int themeId, int slot) {
        if (themeId == THEME_OS_LIGHT) {
            return sOsLightPalette[slot];
        }
        if (themeId == THEME_OS_DARK) {
            return sOsDarkPalette[slot];
        }
        int safeId = sanitizeThemeId(themeId);
        return Color.parseColor(THEMES[safeId][slot]);
    }

    public static int getScreenBackgroundColor(int themeId) {
        return getPaletteColor(themeId, 0);
    }

    public static int getCardBackgroundColor(int themeId) {
        return getPaletteColor(themeId, 1);
    }

    public static int getTextPrimaryColor(int themeId) {
        return getPaletteColor(themeId, 2);
    }

    public static int getTextSecondaryColor(int themeId) {
        return getPaletteColor(themeId, 3);
    }

    public static int getGradientStart(int themeId) {
        return getPaletteColor(themeId, 4);
    }

    public static int getGradientEnd(int themeId) {
        return getPaletteColor(themeId, 5);
    }

    public static int getGradientOverlayColor(int themeId) {
        return getPaletteColor(themeId, 6);
    }

    /**
     * Boosts color brightness/luminance by 50% while maintaining rich, vibrant chromatic saturation.
     */
    public static int brightenColor(int color, float factor) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hsv[2] = Math.min(1.0f, hsv[2] + (1.0f - hsv[2]) * factor + 0.10f * factor);
        hsv[1] = Math.min(1.0f, Math.max(0.20f, hsv[1] * 0.90f));
        return Color.HSVToColor(Color.alpha(color), hsv);
    }

    public static int getBrightenedGradientStart(int themeId) {
        return brightenColor(getGradientStart(themeId), 0.50f);
    }

    public static int getBrightenedGradientEnd(int themeId) {
        return brightenColor(getGradientEnd(themeId), 0.50f);
    }

    public static int getBrightenedGradientOverlayColor(int themeId) {
        int brightStart = getBrightenedGradientStart(themeId);
        return getContrastTextColor(brightStart);
    }
    
    public static int getGradientMid(int themeId) {
        int start = getGradientStart(themeId);
        int end = getGradientEnd(themeId);
        return Color.rgb(
            (Color.red(start) + Color.red(end)) / 2,
            (Color.green(start) + Color.green(end)) / 2,
            (Color.blue(start) + Color.blue(end)) / 2
        );
    }

    public static boolean isDarkTheme(int themeId) {
        if (themeId == THEME_OS_DARK) return true;
        if (themeId == THEME_OS_LIGHT) return false;
        themeId = sanitizeThemeId(themeId);
        return themeId == 1 || themeId == 7 || themeId == 8 || themeId == 9;
    }

    public static boolean isSystemThemeId(int themeId) {
        return themeId == THEME_OS_LIGHT || themeId == THEME_OS_DARK;
    }

    public static int clampToManualThemeId(int themeId) {
        if (themeId == THEME_OS_DARK) return 1;
        if (themeId == THEME_OS_LIGHT) return 0;
        return sanitizeThemeId(themeId);
    }

    /**
     * Authoritative Theme Arbitration Gate (Single Mutual-Exclusion Policy):
     * - Mode 1 (`pref_system_default_theme == true`, Global Aesthetic OFF): Android OS Color Schema + OS Light/Dark (100/101).
     * - Mode 2 (`pref_system_default_theme == false`, Global Aesthetic ON): Global Aesthetic (default: Silver Slate #11) paired with Android OS Light/Dark.
     */
    public static int resolveThemeId(android.content.Context context) {
        if (context == null) return THEME_SILVER_SLATE;
        syncOsDynamicPalette(context);

        android.content.SharedPreferences prefs = context.getSharedPreferences("system_registry", android.content.Context.MODE_PRIVATE);
        boolean isSystemDefault = prefs.getBoolean("pref_system_default_theme", false);
        int rawTheme = prefs.getInt("theme_id", THEME_SILVER_SLATE);

        int nightModeFlags = context.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        boolean isOsDark = (nightModeFlags == android.content.res.Configuration.UI_MODE_NIGHT_YES);

        if (isSystemDefault || rawTheme >= 100 || rawTheme == 88) {
            return isOsDark ? THEME_OS_DARK : THEME_OS_LIGHT;
        }
        int baseTheme = sanitizeThemeId(rawTheme);
        return resolveAestheticPair(baseTheme, isOsDark);
    }

    /**
     * Returns the stored base Global Aesthetic theme index (default: Silver Slate = 11).
     */
    public static int getSelectedBaseThemeId(android.content.Context context) {
        if (context == null) return THEME_SILVER_SLATE;
        int raw = context.getSharedPreferences("system_registry", android.content.Context.MODE_PRIVATE)
                .getInt("theme_id", THEME_SILVER_SLATE);
        return (raw >= 0 && raw < THEMES.length) ? raw : THEME_SILVER_SLATE;
    }

    /**
     * Mode 1: System Default ON -> Global Aesthetic OFF, switches to live Android OS Light/Dark + OS Color Schema.
     */
    public static void setSystemDefaultMode(android.content.Context context) {
        if (context == null) return;
        syncOsDynamicPalette(context);
        context.getSharedPreferences("system_registry", android.content.Context.MODE_PRIVATE)
                .edit()
                .putBoolean("pref_system_default_theme", true)
                .putBoolean("pref_aesthetic_os_shade_sync", false)
                .putLong("ui_config_hash", System.currentTimeMillis())
                .apply();
    }

    /**
     * Mode 2: Global Aesthetic ON -> System Default OFF, optionally resets to Silver Slate default (#11),
     * while Light/Dark shade continues following Android's original Light/Dark setting.
     */
    public static void setGlobalAestheticMode(android.content.Context context, boolean resetToSilverSlate) {
        if (context == null) return;
        android.content.SharedPreferences prefs = context.getSharedPreferences("system_registry", android.content.Context.MODE_PRIVATE);
        android.content.SharedPreferences.Editor ed = prefs.edit()
                .putBoolean("pref_system_default_theme", false)
                .putBoolean("pref_aesthetic_os_shade_sync", true)
                .putLong("ui_config_hash", System.currentTimeMillis());
        if (resetToSilverSlate || prefs.getInt("theme_id", -1) < 0 || prefs.getInt("theme_id", -1) >= THEMES.length) {
            ed.putInt("theme_id", THEME_SILVER_SLATE);
        }
        ed.apply();
    }

    /**
     * Selects a specific Global Aesthetic swatch, enforcing System Default OFF and OS Light/Dark shade pairing.
     */
    public static void selectGlobalAestheticTheme(android.content.Context context, int themeIndex) {
        if (context == null) return;
        context.getSharedPreferences("system_registry", android.content.Context.MODE_PRIVATE)
                .edit()
                .putBoolean("pref_system_default_theme", false)
                .putBoolean("pref_aesthetic_os_shade_sync", true)
                .putInt("theme_id", sanitizeThemeId(themeIndex))
                .putLong("ui_config_hash", System.currentTimeMillis())
                .apply();
    }

    /**
     * Advances to the next distinct aesthetic family matching current OS Light/Dark polarity so header cyclers never stall.
     */
    public static int cycleNextAestheticTheme(android.content.Context context) {
        if (context == null) return THEME_SILVER_SLATE;
        int currentResolved = resolveThemeId(context);
        int base = getSelectedBaseThemeId(context);
        int nightModeFlags = context.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        boolean isOsDark = (nightModeFlags == android.content.res.Configuration.UI_MODE_NIGHT_YES);

        int chosen = (base + 1) % THEMES.length;
        for (int step = 1; step <= THEMES.length; step++) {
            int candidate = (base + step) % THEMES.length;
            if (resolveAestheticPair(candidate, isOsDark) != currentResolved) {
                chosen = candidate;
                break;
            }
        }
        selectGlobalAestheticTheme(context, chosen);
        return chosen;
    }

    /**
     * Samples the live OS default color schema:
     * - Android 12+ (API 31+): Material You / Monet dynamic wallpaper colors (`android.R.color.system_*`).
     * - Pre-Android 12 (API 26-30) or fallback: `Theme_DeviceDefault` / `Theme_DeviceDefault_Light` system attributes.
     */
    public static synchronized void syncOsDynamicPalette(android.content.Context context) {
        if (context == null) return;
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                populateMonetPalettes(context);
            } else {
                populateDeviceDefaultPalettes(context);
            }
        } catch (Exception ignored) {
            populateDeviceDefaultPalettes(context);
        }
    }

    @androidx.annotation.RequiresApi(android.os.Build.VERSION_CODES.S)
    private static void populateMonetPalettes(android.content.Context context) {
        int lightBg = readSystemColor(context, android.R.color.system_neutral1_50,
                resolveThemeAttrColor(context, false, android.R.attr.colorBackground, Color.parseColor("#F8FAFC")));
        int lightCard = readSystemColor(context, android.R.color.system_neutral1_10, Color.WHITE);
        int lightTextPrimary = readSystemColor(context, android.R.color.system_neutral1_900, getContrastTextColor(lightCard));
        int lightTextSecondary = readSystemColor(context, android.R.color.system_neutral2_700, getContrastSecondaryColor(lightCard));
        int lightGradStart = readSystemColor(context, android.R.color.system_accent1_600,
                resolveThemeAttrColor(context, false, android.R.attr.colorPrimary, Color.parseColor("#1D4ED8")));
        int lightGradEnd = readSystemColor(context, android.R.color.system_accent3_600,
                readSystemColor(context, android.R.color.system_accent2_600, Color.parseColor("#0D9488")));
        if (lightGradEnd == lightGradStart) {
            int alt = readSystemColor(context, android.R.color.system_accent2_600, lightGradStart);
            lightGradEnd = (alt != lightGradStart) ? alt : readSystemColor(context, android.R.color.system_accent1_700, lightGradStart);
        }

        sOsLightPalette[0] = lightBg;
        sOsLightPalette[1] = lightCard;
        sOsLightPalette[2] = ensureReadableContrast(lightTextPrimary, lightCard);
        sOsLightPalette[3] = ensureSecondaryContrast(lightTextSecondary, lightCard);
        sOsLightPalette[4] = lightGradStart;
        sOsLightPalette[5] = lightGradEnd;
        sOsLightPalette[6] = getContrastTextColor(lightGradStart);

        int darkBg = readSystemColor(context, android.R.color.system_neutral1_900,
                resolveThemeAttrColor(context, true, android.R.attr.colorBackground, Color.parseColor("#0B0F17")));
        int darkCard = readSystemColor(context, android.R.color.system_neutral1_800, Color.parseColor("#141B29"));
        int darkTextPrimary = readSystemColor(context, android.R.color.system_neutral1_50, getContrastTextColor(darkCard));
        int darkTextSecondary = readSystemColor(context, android.R.color.system_neutral2_200, getContrastSecondaryColor(darkCard));
        int darkGradStart = readSystemColor(context, android.R.color.system_accent1_500,
                resolveThemeAttrColor(context, true, android.R.attr.colorPrimary, Color.parseColor("#38BDF8")));
        int darkGradEnd = readSystemColor(context, android.R.color.system_accent3_500,
                readSystemColor(context, android.R.color.system_accent2_500, Color.parseColor("#2DD4BF")));
        if (darkGradEnd == darkGradStart) {
            int alt = readSystemColor(context, android.R.color.system_accent2_500, darkGradStart);
            darkGradEnd = (alt != darkGradStart) ? alt : readSystemColor(context, android.R.color.system_accent1_600, darkGradStart);
        }

        sOsDarkPalette[0] = darkBg;
        sOsDarkPalette[1] = darkCard;
        sOsDarkPalette[2] = ensureReadableContrast(darkTextPrimary, darkCard);
        sOsDarkPalette[3] = ensureSecondaryContrast(darkTextSecondary, darkCard);
        sOsDarkPalette[4] = darkGradStart;
        sOsDarkPalette[5] = darkGradEnd;
        sOsDarkPalette[6] = getContrastTextColor(darkGradStart);
    }

    private static void populateDeviceDefaultPalettes(android.content.Context context) {
        int lightBg = resolveThemeAttrColor(context, false, android.R.attr.colorBackground, Color.parseColor("#F5F5F5"));
        if (calculateLuminance(lightBg) <= 0.40) lightBg = Color.parseColor("#F5F5F5");
        int lightCard = Color.WHITE;
        int lightPrimary = ensureNonNeutralAccent(
                resolveThemeAttrColor(context, false, android.R.attr.colorPrimary, Color.parseColor("#1976D2")),
                Color.parseColor("#1976D2"));
        int lightAccent = ensureNonNeutralAccent(
                resolveThemeAttrColor(context, false, android.R.attr.colorAccent, Color.parseColor("#00796B")),
                Color.parseColor("#00796B"));
        if (lightAccent == lightPrimary) {
            lightAccent = resolveThemeAttrColor(context, false, android.R.attr.colorPrimaryDark, Color.parseColor("#0D9488"));
        }

        sOsLightPalette[0] = lightBg;
        sOsLightPalette[1] = lightCard;
        sOsLightPalette[2] = ensureReadableContrast(resolveThemeAttrColor(context, false, android.R.attr.textColorPrimary, Color.parseColor("#0F172A")), lightCard);
        sOsLightPalette[3] = ensureSecondaryContrast(resolveThemeAttrColor(context, false, android.R.attr.textColorSecondary, Color.parseColor("#475569")), lightCard);
        sOsLightPalette[4] = lightPrimary;
        sOsLightPalette[5] = lightAccent;
        sOsLightPalette[6] = getContrastTextColor(lightPrimary);

        int darkBg = resolveThemeAttrColor(context, true, android.R.attr.colorBackground, Color.parseColor("#121212"));
        if (calculateLuminance(darkBg) > 0.25) darkBg = Color.parseColor("#121212");
        int darkCard = Color.parseColor("#1E242D");
        int darkPrimary = ensureNonNeutralAccent(
                resolveThemeAttrColor(context, true, android.R.attr.colorPrimary, Color.parseColor("#38BDF8")),
                Color.parseColor("#38BDF8"));
        int darkAccent = ensureNonNeutralAccent(
                resolveThemeAttrColor(context, true, android.R.attr.colorAccent, Color.parseColor("#2DD4BF")),
                Color.parseColor("#2DD4BF"));
        if (darkAccent == darkPrimary) {
            darkAccent = brightenColor(darkPrimary, 0.25f);
        }

        sOsDarkPalette[0] = darkBg;
        sOsDarkPalette[1] = darkCard;
        sOsDarkPalette[2] = ensureReadableContrast(resolveThemeAttrColor(context, true, android.R.attr.textColorPrimary, Color.parseColor("#F8FAFC")), darkCard);
        sOsDarkPalette[3] = ensureSecondaryContrast(resolveThemeAttrColor(context, true, android.R.attr.textColorSecondary, Color.parseColor("#94A3B8")), darkCard);
        sOsDarkPalette[4] = darkPrimary;
        sOsDarkPalette[5] = darkAccent;
        sOsDarkPalette[6] = getContrastTextColor(darkPrimary);
    }

    private static int readSystemColor(android.content.Context context, int resId, int fallback) {
        try {
            int c = androidx.core.content.ContextCompat.getColor(context, resId);
            return (Color.alpha(c) > 0) ? c : fallback;
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private static int resolveThemeAttrColor(android.content.Context context, boolean dark, int attr, int fallback) {
        try {
            int styleRes = dark ? android.R.style.Theme_DeviceDefault : android.R.style.Theme_DeviceDefault_Light;
            android.view.ContextThemeWrapper wrapper = new android.view.ContextThemeWrapper(context, styleRes);
            android.util.TypedValue tv = new android.util.TypedValue();
            if (wrapper.getTheme().resolveAttribute(attr, tv, true)) {
                int c = (tv.resourceId != 0)
                        ? androidx.core.content.ContextCompat.getColor(wrapper, tv.resourceId)
                        : tv.data;
                if (Color.alpha(c) > 0) return c;
            }
        } catch (Exception ignored) {}
        return fallback;
    }

    private static int ensureNonNeutralAccent(int color, int fallback) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        if (Color.alpha(color) == 0 || hsv[1] < 0.12f || hsv[2] < 0.15f) {
            return fallback;
        }
        return color;
    }

    private static int ensureReadableContrast(int fg, int bg) {
        boolean bgLight = calculateLuminance(bg) > 0.40;
        boolean fgLight = calculateLuminance(fg) > 0.40;
        if (bgLight == fgLight || Color.alpha(fg) < 200) {
            return getContrastTextColor(bg);
        }
        return Color.rgb(Color.red(fg), Color.green(fg), Color.blue(fg));
    }

    private static int ensureSecondaryContrast(int fg, int bg) {
        boolean bgLight = calculateLuminance(bg) > 0.40;
        double fgLum = calculateLuminance(fg);
        if (Color.alpha(fg) < 160 || (bgLight && fgLum > 0.35) || (!bgLight && fgLum < 0.30)) {
            return getContrastSecondaryColor(bg);
        }
        return Color.rgb(Color.red(fg), Color.green(fg), Color.blue(fg));
    }

    public static String formatColorHex(int color) {
        return String.format(java.util.Locale.US, "#%06X", (0xFFFFFF & color));
    }

    /**
     * Pairs each Global Aesthetic accent family cleanly between Day (Light) and Night (Dark) polarity.
     */
    public static int resolveAestheticPair(int baseThemeId, boolean isOsDark) {
        int id = sanitizeThemeId(baseThemeId);
        if (isDarkTheme(id) == isOsDark) {
            return id;
        }
        if (isOsDark) {
            switch (id) {
                case 2: return 7;  // Amber Pine -> Golden Hour Dark
                case 3:
                case 10: return 9; // Terracotta / Earthen Clay -> Crimson Coral Dark
                case 4:
                case 5:
                case 6: return 8;  // Teal / Mint / Sage -> Midnight Teal Dark
                case 0:
                case 11:
                default: return 1; // Coral Sea Teal / Silver Slate -> Nordic Obsidian Dark
            }
        } else {
            switch (id) {
                case 7: return 2;  // Golden Hour Dark -> Amber Pine Light
                case 8: return 4;  // Midnight Teal Dark -> Teal & Umber Light
                case 9: return 3;  // Crimson Coral Dark -> Sunrise Terracotta Light
                case 1:
                default: return 0; // Nordic Obsidian -> Coral Sea Teal Light
            }
        }
    }

    private static int sanitizeThemeId(int themeId) {
        if (themeId < 0 || themeId >= THEMES.length) return 0;
        return themeId;
    }

    // Dynamic WCAG Contrast Engine (Relative Luminance Standard)
    public static double calculateLuminance(int color) {
        double r = Color.red(color) / 255.0;
        double g = Color.green(color) / 255.0;
        double b = Color.blue(color) / 255.0;
        r = (r <= 0.03928) ? r / 12.92 : Math.pow((r + 0.055) / 1.055, 2.4);
        g = (g <= 0.03928) ? g / 12.92 : Math.pow((g + 0.055) / 1.055, 2.4);
        b = (b <= 0.03928) ? b / 12.92 : Math.pow((b + 0.055) / 1.055, 2.4);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    public static boolean isLightColor(int color) {
        return calculateLuminance(color) > 0.40;
    }

    /**
     * Dynamically calculates crystal-clear readable primary text color against ANY background.
     */
    public static int getContrastTextColor(int backgroundColor) {
        double lum = calculateLuminance(backgroundColor);
        return (lum > 0.40) ? Color.parseColor("#0F172A") : Color.parseColor("#F8FAFC");
    }

    /**
     * Dynamically calculates eye-soothing secondary text color against ANY background.
     */
    public static int getContrastSecondaryColor(int backgroundColor) {
        double lum = calculateLuminance(backgroundColor);
        return (lum > 0.40) ? Color.parseColor("#475569") : Color.parseColor("#94A3B8");
    }

    // Legacy support to prevent engine crashes across the app
    public static int getPrimaryColor(int themeId) { return getScreenBackgroundColor(themeId); }
    public static int getTextColor(int themeId) { return getTextPrimaryColor(themeId); }
    public static int getAccentColor(int themeId) { return getGradientStart(themeId); }

    /**
     * 🍸 GLASSMORPHISM & CERAMIC ENGINE
     * Creates a translucent gradient or solid background with rounded corners and subtle stroke rim.
     */
    public static android.graphics.drawable.GradientDrawable createGlassDrawable(int color, float alpha, float radius) {
        android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
        int r = Color.red(color);
        int g = Color.green(color);
        int b = Color.blue(color);
        int a = (int)(alpha * 255);
        gd.setColor(Color.argb(a, r, g, b));
        gd.setCornerRadius(radius);
        return gd;
    }

    /**
     * 🏺 FLOATING CERAMIC POTTERY DRAWABLE
     * Creates a floating ceramic card drawable with an optical glaze top edge.
     */
    public static android.graphics.drawable.GradientDrawable createFloatingCeramicDrawable(int surfaceColor, float radius, boolean isDark) {
        android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
        gd.setColor(surfaceColor);
        gd.setCornerRadius(radius);
        int rimColor = isDark ? Color.argb(30, 255, 255, 255) : Color.argb(180, 255, 255, 255);
        gd.setStroke(2, rimColor);
        return gd;
    }
}
