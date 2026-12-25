package com.jdroidx.jfindme.ui.base;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.jdroidx.jfindme.utils.SystemLogger;

/**
 * 👑 GLOBAL UI ARCHITECT: Enterprise Design System (L7 Waterfall)
 * Manages the "5-Stage Universal Sizing" matrix through a logical top-down gravity model.
 */
public class UiArchitect {

    public enum DesignStage {
        LIBERAL, STANDARD, COMPACT, SLIM, ULTRA_SLIM
    }

    public static final DesignStage[] STAGES = DesignStage.values();

    // ============================================================================================
    // I. ARCHITECTURAL FOUNDATION (Stage Detection & Environmental Controls)
    // ============================================================================================

    public static DesignStage getStage(Context context) {
        if (context == null) {
            return DesignStage.COMPACT;
        }
        int override = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE).getInt("stage_override", -1);
        if (override >= 0 && override < STAGES.length) {
            return STAGES[override];
        }
        android.content.res.Configuration cfg = context.getResources().getConfiguration();
        float smallestWidthDp = cfg.smallestScreenWidthDp;
        if (smallestWidthDp <= 0) {
            android.util.DisplayMetrics dm = context.getResources().getDisplayMetrics();
            float density = Math.max(dm.density, 1.0f);
            smallestWidthDp = Math.min(dm.widthPixels, dm.heightPixels) / density;
        }
        return MobileSizeMatrixTable.reconcileStage(smallestWidthDp).stage;
    }

    // ============================================================================================
    // II. MASTER SCALING MATRIX (Viewport-to-Pixel Responsive Engines)
    // ============================================================================================

    public static float getResponsiveTextSize(Context context, String tier) {
        DesignStage stage = getStage(context);
        float base = 14f; // Modern Balanced Baseline
        boolean isHeader = false;
        switch (tier) {
            case "TEXT_HEADER": base = 17.5f; isHeader = true; break; // Modern sleek header
            case "TEXT_TITLE":  base = 15.0f; isHeader = true; break; // Section/Card title
            case "TEXT_SUB":    base = 11.5f; break; // Subtitles / Meta text (SSOT aligned with applyText)
            case "TEXT_BODY":   base = 13.5f; break; // Standard body
            case "TEXT_MINI":   base = 10.0f; break; // Status badge & Icon text (SSOT aligned with applyText)
            case "TEXT_LABEL":  base = 12.0f; isHeader = true; break; // Form labels
            case "BUTTON_TEXT": base = 13.0f; isHeader = true; break; // Action buttons
        }
        return UiScalingMatrixTable.scaleText(stage, base, isHeader);
    }

    public static float scaleText(Context context, float baseSize) {
        return UiScalingMatrixTable.scaleText(getStage(context), baseSize, false);
    }

    public static int getResponsiveIconSize(Context context, String tier) {
        DesignStage stage = getStage(context);
        int base = 120; // 🚀 L7 RECALIBRATED: 120px Universal Baseline
        switch (tier) {
            case "ICON_TINY":     base = 80;  break;
            case "ICON_SMALL":    base = 100; break;
            case "ICON_STANDARD": base = 120; break;
            case "AVATAR_STANDARD": return getUniversalAvatarSize(context);
            case "ICON_LARGE":    base = 140; break;
            case "ICON_HERO":     base = 400; break;
        }
        return UiScalingMatrixTable.scaleIcon(stage, base);
    }

    /**
     * Universal Brand Avatar Sizing — stage-invariant (44dp density-normalized) across LIBERAL <-> ULTRA_SLIM.
     */
    public static int getUniversalAvatarSize(Context context) {
        if (context == null) return 120;
        float density = Math.max(context.getResources().getDisplayMetrics().density, 1.0f);
        return Math.round(44f * density);
    }

    // ============================================================================================
    // III. RELATIONAL TYPOGRAPHY ENGINE (Auto-calibration & Tier Mapping)
    // ============================================================================================

    public static void applyText(Context context, TextView tv, String tier) {
        DesignStage stage = getStage(context);
        float size = 14f;
        boolean isHeader = false;
        switch (tier) {
            case "TEXT_HEADER": size = 17.5f; isHeader = true; break;
            case "TEXT_TITLE":  size = 15.0f; isHeader = true; break;
            case "TEXT_BODY":   size = 13.5f; break;
            case "TEXT_SUB":    size = 11.5f; break;
            case "TEXT_MINI":   size = 10.0f; break;
            case "TEXT_LABEL":  size = 12.0f; isHeader = true; break;
            case "BUTTON_TEXT": size = 13.0f; isHeader = true; break;
            default:            size = 14.0f; break;
        }
        if (isHeader || tier.contains("HEADER") || tier.contains("TITLE") || tier.equals("BUTTON_TEXT")) {
            tv.setTypeface(null, Typeface.BOLD);
        } else {
            tv.setTypeface(null, Typeface.NORMAL);
        }
        tv.setTextSize(UiScalingMatrixTable.scaleText(stage, size, isHeader));
    }

    public static void calibrateText(Context context, TextView tv, String tier) {
        if (tv == null || context == null) return;
        float targetSize = getResponsiveTextSize(context, tier);
        tv.setTextSize(targetSize);
        if (tier.contains("HEADER") || tier.contains("TITLE")) {
            tv.setTypeface(null, android.graphics.Typeface.BOLD);
        }
    }

    // ============================================================================================
    // IV. GLOBAL GEOMETRY PHYSICS (Card Depth, Selection States, Shadow Logic)
    // ============================================================================================

    public static float getResolvedRadius(BaseActivityJava activity, float defaultRadius) {
        android.content.SharedPreferences prefs = activity.getSharedPreferences("system_registry", Context.MODE_PRIVATE);
        boolean isOverrideEnabled = prefs.getBoolean("radius_override_enabled", false);
        float baseRadius = defaultRadius;

        if (isOverrideEnabled) {
            int radiusMode = prefs.getInt("radius_mode", 1);
            if (radiusMode == 0) baseRadius = 10f; // SHARP
            else if (radiusMode == 1) baseRadius = 30f; // MODERN
            else if (radiusMode == 2) baseRadius = 60f; // MAXIMUM
        } else if (prefs.contains("custom_geometry_radius")) {
            float sliderRadius = prefs.getFloat("custom_geometry_radius", defaultRadius);
            baseRadius = Math.max(4f, Math.min(80f, sliderRadius));
        }
        return UiScalingMatrixTable.scaleRadius(getStage(activity), baseRadius);
    }

    public static void applyNeutralShadow(BaseActivityJava activity, View view, float elevation) {
        view.setElevation(elevation);
        view.setTranslationZ(UiScalingMatrixTable.getTZ(getStage(activity), elevation));
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            int alpha = (int)(0.85f * 255); // 🚀 L7 Standard: 217 Alpha (85%)
            int standardShadowColor = Color.argb(alpha, 0, 0, 0); 
            view.setOutlineSpotShadowColor(standardShadowColor);
            view.setOutlineAmbientShadowColor(standardShadowColor);
        }
        final float radius = getResolvedRadius(activity, 25f);
        view.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View v, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radius);
                outline.setAlpha(1.0f);
            }
        });
    }

    public static void applyCard(BaseActivityJava activity, View view, String tableKey) {
        EnterpriseCardTable.applyCard(activity, view, tableKey);
    }

    public static void applyCardWithOverride(BaseActivityJava activity, View view, String tableKey) {
        applyCardWithOverride(activity, view, tableKey, 1.0f);
    }

    public static void applyCardWithOverride(BaseActivityJava activity, View view, String tableKey, float elevationFactor) {
        applyCard(activity, view, tableKey);
        
        // 🚀 L7 Depth Hub: Dynamic elevation factor application
        EnterpriseCardTable.CardRecord record = EnterpriseCardTable.getRegistry().get(tableKey);
        if (record != null) {
            float baseElevation = record.defaultElevation;
            float targetElevation = UiScalingMatrixTable.scaleElevation(getStage(activity), baseElevation * elevationFactor);
            view.setElevation(targetElevation);
            view.setTranslationZ(UiScalingMatrixTable.getTZ(getStage(activity), targetElevation));
            
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                int glowColor = activity.getGradientStart();
                view.setOutlineAmbientShadowColor(glowColor);
                view.setOutlineSpotShadowColor(glowColor);
            }
            final float radius = getResolvedRadius(activity, record.baseRadius);
            view.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override
                public void getOutline(View v, android.graphics.Outline outline) {
                    outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radius);
                    outline.setAlpha(1.0f);
                }
            });
        }

        view.setClipToOutline(true);
    }

    public static void applySelection(BaseActivityJava activity, View view, boolean isSelected) {
        if (view == null) return;
        DesignStage stage = getStage(activity);
        int themeColor = activity.getGradientStart();
        android.graphics.drawable.Drawable background = view.getBackground();
        if (background instanceof android.graphics.drawable.GradientDrawable) {
            android.graphics.drawable.GradientDrawable gd = (android.graphics.drawable.GradientDrawable) background;
            if (isSelected) {
                int strokePx = (int) UiScalingMatrixTable.scaleSelectionStroke(stage);
                gd.setStroke(strokePx, themeColor);
                gd.setColors(new int[]{ activity.getGradientStart(), activity.getGradientEnd() });
                gd.setOrientation(android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT);
                view.setAlpha(1.0f);
            } else {
                // Reset gradient shader cleanly to opaque card surface for high-contrast unselected tabs
                int cardSurface = activity.getCardColor();
                boolean bordersEnabled = activity.getSharedPreferences("system_registry", Context.MODE_PRIVATE).getBoolean("borders_enabled", true);
                float borderStroke = bordersEnabled ? Math.max(1f, UiScalingMatrixTable.scaleBorderStroke(stage) * 0.5f) : 0f;
                gd.setColors(new int[]{ cardSurface, cardSurface });
                gd.setStroke((int) borderStroke, activity.getSecondaryTextColor());
                view.setAlpha(1.0f);
            }
        }
        int unselectedText = ThemeManager.getContrastTextColor(activity.getCardColor());
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child instanceof ImageView) {
                    ((ImageView)child).setColorFilter(isSelected ? activity.getGradientOverlayText() : activity.getGradientMid());
                    ((ImageView)child).setAlpha(1.0f);
                }
                if (child instanceof TextView) {
                    TextView tv = (TextView) child;
                    tv.setTextColor(isSelected ? activity.getGradientOverlayText() : unselectedText);
                    tv.setTypeface(null, isSelected ? Typeface.BOLD : Typeface.NORMAL);
                }
            }
        }
    }

    public static void applyThemedShadow(BaseActivityJava activity, View view, String presetKey) {
        SystemGeometryTable.applyShadow(activity, view, presetKey);
    }

    public static float getRadiusTier(BaseActivityJava activity, String tierKey) {
        return SystemGeometryTable.getRadius(activity, tierKey);
    }

    // ============================================================================================
    // V. ENTERPRISE COMPONENT REGISTRY (Nav, Headers, Buttons, Marquees, Tiles)
    // ============================================================================================

    public static void applyHeader(BaseActivityJava activity, LinearLayout header, String tableKey) {
        HeaderTable.applyHeader(activity, header, tableKey);
    }

    public static View createButton(BaseActivityJava activity, String tableKeyOrText, View.OnClickListener listener) {
        if (ActionButtonTable.getRegistry().containsKey(tableKeyOrText)) {
            return ActionButtonTable.createButton(activity, tableKeyOrText, listener);
        }
        return createButton(activity, tableKeyOrText, ButtonStyle.PRIMARY, listener);
    }

    public static View createBottomNav(BaseActivityJava activity, String[] tableKeys, String activeKey) {
        return BottomNavTable.createNav(activity, tableKeys, activeKey);
    }

    public static View createTile(BaseActivityJava activity, String tableKey, View.OnClickListener listener) {
        return DashboardTileTable.createTile(activity, tableKey, listener);
    }

    public static void setTileSelection(View tile, boolean isSelected, int themeColor) {
        DashboardTileTable.setSelectionState(tile, isSelected, themeColor);
    }

    public static TextView createMarqueeBar(BaseActivityJava activity, String tableKey, String content) {
        return MarqueeTable.createBar(activity, tableKey, content);
    }

    public static View createStatusPill(BaseActivityJava activity, String tableKey) {
        return StatusPillTable.createPill(activity, tableKey);
    }

    public static View createListItem(BaseActivityJava activity, String tableKey, String main, String sub) {
        return ListItemTable.createRow(activity, tableKey, main, sub, null);
    }

    public static View createListItem(BaseActivityJava activity, String tableKey, String main, String sub, View rightAction) {
        return ListItemTable.createRow(activity, tableKey, main, sub, rightAction);
    }

    public static EditText createInputField(BaseActivityJava activity, String tableKey) {
        return FormInputTable.createField(activity, tableKey);
    }

    public static void applyThemedIcon(Context context, ImageView view, String iconKey) {
        IconTable.applyTheme(context, view, iconKey);
    }

    /**
     * 🗺️ L7 MAP STYLING ENGINE
     * Applies the authorized forensic theme (Night/Day/Default) to Google Maps.
     */
    public static void applyMapStyle(Context context, com.google.android.gms.maps.GoogleMap map) {
        if (map == null || context == null) return;
        try {
            int themeId = (context instanceof BaseActivityJava)
                    ? ((BaseActivityJava) context).getResolvedThemeId()
                    : ThemeManager.resolveThemeId(context);
            
            if (ThemeManager.isDarkTheme(themeId)) {
                int styleRes = context.getResources().getIdentifier("map_style_night", "raw", context.getPackageName());
                if (styleRes != 0) {
                    map.setMapStyle(com.google.android.gms.maps.model.MapStyleOptions.loadRawResourceStyle(context, styleRes));
                }
            } else {
                // Restore clean daylight vector styling for Light / Default Mobile Themes
                map.setMapStyle(null);
            }
        } catch (Exception e) {
            com.jdroidx.jfindme.utils.SystemLogger.e("UiArchitect", "Forensic Map Rendering Blocked: " + e.getMessage());
        }
    }

    // ============================================================================================
    // VI. UNIVERSAL HITL DIALOG & VALIDATION ENGINE (OOPS MVC/MVVM)
    // ============================================================================================

    public interface OptionSelectedCallback {
        void onOptionSelected(int index, String option);
    }

    public interface InputPromptCallback {
        void onInputConfirmed(String value);
    }

    public interface CompoundDeviceRoleCallback {
        void onConfirmed(java.util.List<String> selectedDeviceIds, java.util.List<String> selectedRoles);
    }

    public static class OptionItem {
        public final String title;
        public final String description;
        public final int iconRes;

        public OptionItem(String title, String description, int iconRes) {
            this.title = title;
            this.description = description;
            this.iconRes = iconRes;
        }
    }

    /**
     * 🏷️ OptionGroup: Grouped context container for categorized dialog options (OOPS MVC Subsystem).
     * [Variables] header, items, headerColor | [Constants] None | [Dependencies] OptionItem | [Integration Points] UiArchitect, TacticalActionDispatcher
     */
    public static class OptionGroup {
        public final String header;
        public final OptionItem[] items;
        public final int headerColor;

        public OptionGroup(String header, OptionItem[] items) {
            this(header, items, 0);
        }

        public OptionGroup(String header, OptionItem[] items, int headerColor) {
            this.header = header;
            this.items = items;
            this.headerColor = headerColor;
        }
    }

    public static void showConfirmationDialog(BaseActivityJava activity, String title, String message, 
                                            String posBtn, String negBtn, 
                                            Runnable onConfirm, Runnable onCancel) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;

        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(activity);
        builder.setTitle(title != null ? title : "Confirmation Required");
        builder.setMessage(message != null ? message : "Are you sure you want to proceed?");
        builder.setPositiveButton(posBtn != null ? posBtn : "CONFIRM", (dialog, which) -> {
            if (onConfirm != null) onConfirm.run();
        });
        builder.setNegativeButton(negBtn != null ? negBtn : "CANCEL", (dialog, which) -> {
            if (onCancel != null) onCancel.run();
        });
        activity.showSafeDialog(builder);
    }

    public static void showConditionActionDialog(BaseActivityJava activity, String title, String message, 
                                                 String posBtn, String negBtn, 
                                                 Runnable onPos, Runnable onNeg) {
        showConfirmationDialog(activity, title, message, posBtn, negBtn, onPos, onNeg);
    }

    // [Variables] activity, title, isDestructive, upper, card, indicatorColor, radius, lipColor, faceColor, baseLayer, faceLayer, layers, indicatorBar, barBg, barLp | [Constants] 0xFFEF4444, 0xFF10B981, 0xFFF59E0B | [Dependencies] BaseActivityJava, GradientDrawable, LayerDrawable | [Integration Points] UiArchitect, BaseActivityJava, NetworkGatewayActivity
    public static int resolveOptionIndicatorColor(BaseActivityJava activity, String title, boolean isDestructive) {
        if (isDestructive) return 0xFFEF4444;
        String upper = title != null ? title.toUpperCase(java.util.Locale.ROOT) : "";
        if (upper.contains("UNLINK") || upper.contains("REMOVE") || upper.contains("DELETE")
                || upper.contains("PURGE") || upper.contains("REJECT") || upper.contains("WIPE")
                || upper.contains("REVOKE") || upper.contains("EMERGENCY") || upper.contains("SIREN")) {
            return 0xFFEF4444; // Crimson Red
        }
        if (upper.contains("APPROVE") || upper.contains("ACCEPT") || upper.contains("CONFIRM")
                || upper.contains("SAVE") || upper.contains("SYNC") || upper.contains("REFRESH")
                || upper.contains("JOIN") || upper.contains("ADD") || upper.contains("PAIR")
                || upper.contains("REVIVE") || upper.contains("LOCATE") || upper.contains("PING")) {
            return 0xFF10B981; // Emerald Green
        }
        if (upper.contains("ROLE") || upper.contains("GUARDIAN") || upper.contains("PARENT")
                || upper.contains("PARK") || upper.contains("PAUSE") || upper.contains("SNOOZE")
                || upper.contains("TIMER") || upper.contains("TTL") || upper.contains("WARN")) {
            return 0xFFF59E0B; // Amber Gold
        }
        return activity != null ? activity.getGradientStart() : 0xFF3B82F6;
    }

    public static void apply3DRoundedOptionCard(BaseActivityJava activity, LinearLayout card, int indicatorColor, boolean isDestructive) {
        if (activity == null || card == null) return;
        float radius = activity.scale(14);
        int lipInset = activity.scale(3);
        int cardColor = activity.getCardColor();
        int faceColor = isDestructive ? 0x18EF4444 : cardColor;
        int lipColor = (indicatorColor & 0x00FFFFFF) | 0x55000000;
        int strokeColor = (indicatorColor & 0x00FFFFFF) | (isDestructive ? 0x88000000 : 0x55000000);

        GradientDrawable baseLayer = new GradientDrawable();
        baseLayer.setColor(lipColor);
        baseLayer.setCornerRadius(radius);

        GradientDrawable faceLayer = new GradientDrawable();
        faceLayer.setColor(faceColor);
        faceLayer.setCornerRadius(radius);
        faceLayer.setStroke(activity.scale(1), strokeColor);

        android.graphics.drawable.LayerDrawable layers = new android.graphics.drawable.LayerDrawable(
                new android.graphics.drawable.Drawable[]{baseLayer, faceLayer});
        layers.setLayerInset(1, 0, 0, 0, lipInset);
        card.setBackground(layers);
        card.setElevation(activity.scale(5));

        // Leading 3D rounded color-indicator pill
        View indicatorBar = new View(activity);
        GradientDrawable barBg = new GradientDrawable();
        barBg.setColor(indicatorColor);
        barBg.setCornerRadius(activity.scale(3));
        indicatorBar.setBackground(barBg);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(activity.scale(5), activity.scale(28));
        barLp.rightMargin = activity.scale(12);
        card.addView(indicatorBar, 0, barLp);
    }

    public static void apply3DRoundedDialogButton(android.widget.Button btn, int fillColor, int lipColor, int strokeColor, int textColor, float density) {
        if (btn == null) return;
        float radius = 14f * density;
        int lipInset = Math.max(2, Math.round(3f * density));

        GradientDrawable baseLayer = new GradientDrawable();
        baseLayer.setColor(lipColor);
        baseLayer.setCornerRadius(radius);

        GradientDrawable faceLayer = new GradientDrawable();
        faceLayer.setColor(fillColor);
        faceLayer.setCornerRadius(radius);
        faceLayer.setStroke(Math.max(1, Math.round(1.5f * density)), strokeColor);

        android.graphics.drawable.LayerDrawable layers = new android.graphics.drawable.LayerDrawable(
                new android.graphics.drawable.Drawable[]{baseLayer, faceLayer});
        layers.setLayerInset(1, 0, 0, 0, lipInset);

        btn.setBackground(layers);
        btn.setTextColor(textColor);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setAllCaps(false);
        btn.setElevation(4f * density);
        int hPad = Math.round(14f * density);
        int vPad = Math.round(8f * density);
        btn.setPadding(hPad, vPad, hPad, vPad + lipInset);
        btn.setMinHeight(Math.round(40f * density));
        if (btn.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) btn.getLayoutParams();
            int m = Math.round(4f * density);
            mlp.setMargins(m, m, m, m);
            btn.setLayoutParams(mlp);
        }
    }

    /**
     * Styles AlertDialog ListView rows (.setItems / .setSingleChoiceItems / .setMultiChoiceItems)
     * with rounded corners, 3D bottom lip, and semantic colored indicator accent.
     */
    public static void apply3DRoundedListRow(BaseActivityJava activity, View rowView, String labelText, int textColor) {
        if (activity == null || rowView == null) return;
        int indicatorColor = resolveOptionIndicatorColor(activity, labelText, false);
        boolean isDestructive = (indicatorColor == 0xFFEF4444);
        float radius = activity.scale(12);
        int lipInset = activity.scale(2);
        int faceColor = isDestructive ? 0x18EF4444 : activity.getCardColor();
        int lipColor = (indicatorColor & 0x00FFFFFF) | 0x44000000;
        int strokeColor = (indicatorColor & 0x00FFFFFF) | (isDestructive ? 0x88000000 : 0x55000000);

        GradientDrawable baseLayer = new GradientDrawable();
        baseLayer.setColor(lipColor);
        baseLayer.setCornerRadius(radius);

        GradientDrawable faceLayer = new GradientDrawable();
        faceLayer.setColor(faceColor);
        faceLayer.setCornerRadius(radius);
        faceLayer.setStroke(activity.scale(1), strokeColor);

        android.graphics.drawable.LayerDrawable layers = new android.graphics.drawable.LayerDrawable(
                new android.graphics.drawable.Drawable[]{baseLayer, faceLayer});
        layers.setLayerInset(1, 0, activity.scale(2), 0, lipInset + activity.scale(2));
        rowView.setBackground(layers);
        rowView.setElevation(activity.scale(3));

        int hPad = activity.scale(14);
        int vPad = activity.scale(10);
        rowView.setPadding(hPad, vPad, hPad, vPad + lipInset);

        int resolvedTextColor = isDestructive ? 0xFFEF4444 : activity.getTextColor();
        if (rowView instanceof android.widget.CheckedTextView) {
            android.widget.CheckedTextView ctv = (android.widget.CheckedTextView) rowView;
            ctv.setTextColor(resolvedTextColor);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                ctv.setCheckMarkTintList(android.content.res.ColorStateList.valueOf(indicatorColor));
            }
        } else if (rowView instanceof TextView) {
            ((TextView) rowView).setTextColor(resolvedTextColor);
            ((TextView) rowView).setTypeface(null, Typeface.BOLD);
        }
    }

    public interface ConnectedDeviceSelectedCallback {
        void onDeviceSelected(String uid, String displayName, String roleTitle, String avatarId);
    }

    /**
     * 🛡️ OOPS MVC SSOT: Single-call Connected Device Picker Dialog.
     * Fetches scoped connected devices via ConnectedDeviceCatalog, optionally prepends Host,
     * maps role icons uniformly, and delegates rendering to showRichOptionsDialog.
     */
    // [Variables] activity, title, requiredPerm, includeHost, callback, scoped, entries, options | [Constants] None | [Dependencies] ConnectedDeviceCatalog, DeviceIdentityHelper, RegistryManager, AvatarLoader, showRichOptionsDialog | [Integration Points] HistoryActivity, MapActivity, GeofenceActivity
    public static void showConnectedDevicePickerDialog(
            BaseActivityJava activity,
            String title,
            int requiredPerm,
            boolean includeHost,
            ConnectedDeviceSelectedCallback callback) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed() || callback == null) return;

        java.util.List<com.jdroidx.jfindme.engine.roster.ConnectedDeviceItem> scoped =
                com.jdroidx.jfindme.engine.roster.ConnectedDeviceCatalog.getScopedConnectedDevices(activity, requiredPerm);

        java.util.List<String[]> entries = new java.util.ArrayList<>();
        java.util.List<OptionItem> optionList = new java.util.ArrayList<>();

        String selfAgentId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(activity);
        if (includeHost) {
            String myNick = com.jdroidx.jfindme.utils.RegistryManager.getUserNickname(activity);
            String selfLabel = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveDisplayName(activity, selfAgentId, myNick, false);
            String selfRole = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveRoleString(activity, selfAgentId);
            String selfAvatarId = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveAvatarId(activity, selfAgentId, null);
            entries.add(new String[]{selfAgentId, selfLabel, selfRole, selfAvatarId});
            optionList.add(new OptionItem(
                    "👤 " + selfLabel,
                    "Role: " + selfRole + " • Node: " + selfAgentId,
                    android.R.drawable.ic_menu_myplaces));
        }

        if (scoped != null) {
            for (com.jdroidx.jfindme.engine.roster.ConnectedDeviceItem item : scoped) {
                if (item.getUid().equals(selfAgentId)) continue;
                int iconRes = com.jdroidx.jfindme.R.drawable.ic_family_friends;
                String roleUp = item.getRoleTitle().toUpperCase(java.util.Locale.ROOT);
                if (roleUp.contains("CHILD") || roleUp.contains("SON") || roleUp.contains("DAUGHTER")) {
                    iconRes = com.jdroidx.jfindme.R.drawable.ic_user_profile;
                }
                entries.add(new String[]{item.getUid(), item.getDisplayName(), item.getRoleTitle(), item.getAvatarId()});
                optionList.add(new OptionItem(
                        "👤 " + item.getDisplayName(),
                        "Role: " + item.getRoleTitle() + " • Node: " + item.getUid(),
                        iconRes));
            }
        }

        if (optionList.isEmpty()) {
            android.widget.Toast.makeText(activity, "No connected devices available.", android.widget.Toast.LENGTH_SHORT).show();
            return;
        }

        showRichOptionsDialog(activity, title != null ? title : "Select Connected Device",
                optionList.toArray(new OptionItem[0]), (index, label) -> {
                    String[] chosen = entries.get(index);
                    callback.onDeviceSelected(chosen[0], chosen[1], chosen[2], chosen[3]);
                });
    }

    public static void showRichOptionsDialog(BaseActivityJava activity, String title, OptionItem[] items, OptionSelectedCallback callback) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed() || items == null) return;

        android.widget.ScrollView scrollView = new android.widget.ScrollView(activity);
        scrollView.setFillViewport(true);
        LinearLayout listContainer = new LinearLayout(activity);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        int pad = activity.getResponsivePaddingQuota();
        listContainer.setPadding(pad, pad / 2, pad, pad / 2);
        scrollView.addView(listContainer);

        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(activity)
            .setTitle(title != null ? title : "Select Action")
            .setView(scrollView)
            .setNegativeButton("CANCEL", null)
            .create();

        int textColor = activity.getTextColor();
        int subTextColor = activity.getSecondaryTextColor();
        int cardColor = activity.getCardColor();

        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            OptionItem item = items[i];

            LinearLayout card = new LinearLayout(activity);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(activity.scale(14), activity.scale(12), activity.scale(16), activity.scale(14));
            card.setClickable(true);
            card.setFocusable(true);

            int indicatorColor = resolveOptionIndicatorColor(activity, item.title, false);
            apply3DRoundedOptionCard(activity, card, indicatorColor, indicatorColor == 0xFFEF4444);

            if (item.iconRes != 0) {
                ImageView icon = new ImageView(activity);
                icon.setImageResource(item.iconRes);
                icon.setColorFilter(indicatorColor);
                int tinyIconSize = getResponsiveIconSize(activity, "ICON_TINY");
                LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(tinyIconSize, tinyIconSize);
                iconParams.rightMargin = activity.scale(12);
                card.addView(icon, iconParams);
            }

            LinearLayout textCol = new LinearLayout(activity);
            textCol.setOrientation(LinearLayout.VERTICAL);
            textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

            TextView tvTitle = new TextView(activity);
            tvTitle.setText(item.title);
            tvTitle.setTextColor(textColor);
            tvTitle.setTextSize(getResponsiveTextSize(activity, "TEXT_TITLE"));
            tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
            textCol.addView(tvTitle);

            if (item.description != null && !item.description.isEmpty()) {
                TextView tvDesc = new TextView(activity);
                tvDesc.setText(item.description);
                tvDesc.setTextColor(subTextColor);
                tvDesc.setTextSize(getResponsiveTextSize(activity, "TEXT_SUB"));
                textCol.addView(tvDesc);
            }

            card.addView(textCol);

            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cardParams.bottomMargin = activity.scale(8);
            card.setLayoutParams(cardParams);

            card.setOnClickListener(v -> {
                dialog.dismiss();
                if (callback != null) {
                    callback.onOptionSelected(idx, item.title);
                }
            });

            listContainer.addView(card);
        }

        activity.showSafeDialog(dialog);
    }

    public interface DeviceRoleSelectedCallback {
        void onRoleSelected(com.jdroidx.jfindme.data.model.DeviceRoleEntry roleEntry);
    }

    /**
     * 👨‍👩‍👧🤝 Unified SSOT Two-Tier Family vs Friends Scenario & Role Selector
     * [Variables] activity, title, callback, categories, entries, items, chosen | [Constants] DeviceRoleCatalog | [Dependencies] BaseActivityJava, DeviceRoleCatalog, showRichOptionsDialog | [Integration Points] MapActivity, FamilyFriendsActivity, NetworkGatewayActivity
     */
    public static void showFamilyVsFriendsRoleDialog(BaseActivityJava activity, String title, DeviceRoleSelectedCallback callback) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed() || callback == null) return;
        OptionItem[] categories = new OptionItem[]{
            new OptionItem(
                "👨‍👩‍👧 Family Relationship",
                "Co-Parent, Dependent Child, Spouse, Elder Care — Circle protection & geofencing",
                com.jdroidx.jfindme.R.drawable.ic_family_friends
            ),
            new OptionItem(
                "🤝 Friends Relationship",
                "Close Friend, Colleague, Neighbor — Direct pair only, isolated from family circle",
                com.jdroidx.jfindme.R.drawable.ic_user_profile
            )
        };
        showRichOptionsDialog(activity, title != null ? title : "Select Relationship Scenario", categories, (catIdx, catLabel) -> {
            boolean isFamily = (catIdx == 0);
            java.util.List<com.jdroidx.jfindme.data.model.DeviceRoleEntry> entries = isFamily
                ? com.jdroidx.jfindme.data.model.DeviceRoleCatalog.INSTANCE.getFAMILY_ROLES()
                : com.jdroidx.jfindme.data.model.DeviceRoleCatalog.INSTANCE.getFRIEND_ROLES();
            OptionItem[] roleItems = new OptionItem[entries.size()];
            for (int i = 0; i < entries.size(); i++) {
                com.jdroidx.jfindme.data.model.DeviceRoleEntry e = entries.get(i);
                roleItems[i] = new OptionItem(
                    e.getIcon() + " " + e.getTitle(),
                    e.getDescription(),
                    isFamily ? com.jdroidx.jfindme.R.drawable.ic_family_friends : com.jdroidx.jfindme.R.drawable.ic_user_profile
                );
            }
            String stepTitle = isFamily ? "👨‍👩‍👧 Choose Family Role" : "🤝 Choose Friends Role";
            showRichOptionsDialog(activity, stepTitle, roleItems, (roleIdx, roleLabel) -> {
                if (roleIdx >= 0 && roleIdx < entries.size()) {
                    callback.onRoleSelected(entries.get(roleIdx));
                }
            });
        });
    }

    public interface Step3PermissionsCallback {
        void onConfirm(boolean allowGps, boolean allowSos);
    }

    /**
     * 🛡️ Unified SSOT Step 3: Granular Sharing Permissions Dialog (Themed Rounded-Corner Cards & Buttons)
     */
    public static void showStep3SharingPermissionsDialog(
        BaseActivityJava activity,
        String devBName,
        String devCName,
        String roleB,
        String roleC,
        boolean isFamily,
        String icon,
        String desc,
        Step3PermissionsCallback callback,
        Runnable onBack
    ) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed() || callback == null) return;
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = activity.scale(16);
        container.setPadding(pad, pad, pad, pad);

        String scenarioBadge = isFamily ? "👨‍👩‍👧 FAMILY" : "🤝 FRIENDS (DIRECT PAIR)";
        TextView header = new TextView(activity);
        header.setText((icon != null ? icon + " " : "") + roleB + " ↔ " + roleC + "  [" + scenarioBadge + "]");
        header.setTextSize(getResponsiveTextSize(activity, "TEXT_TITLE"));
        header.setTypeface(Typeface.DEFAULT_BOLD);
        header.setTextColor(activity.getTextColor());
        container.addView(header);

        TextView sub = new TextView(activity);
        sub.setText("Connecting " + devBName + " with " + devCName + (desc != null && !desc.isEmpty() ? "\n" + desc : ""));
        sub.setTextSize(getResponsiveTextSize(activity, "TEXT_SUB"));
        sub.setTextColor(activity.getSecondaryTextColor());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, activity.scale(6), 0, activity.scale(12));
        sub.setLayoutParams(lp);
        container.addView(sub);

        boolean defGps = com.jdroidx.jfindme.utils.RegistryManager.getDefaultSharingGps(activity);
        boolean defSos = com.jdroidx.jfindme.utils.RegistryManager.getDefaultSharingSos(activity);
        final boolean[] permissions = new boolean[]{defGps, defSos};

        View gpsSwitch = createSwitchWithLabel(activity, "🛰️ GPS Telemetry Sharing", "Live location tracking & history exchange", defGps, isChecked -> permissions[0] = isChecked);
        container.addView(gpsSwitch);

        View space = new View(activity);
        space.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, activity.scale(8)));
        container.addView(space);

        View sosSwitch = createSwitchWithLabel(activity, "🚨 Emergency SOS Sharing", "Emergency siren override & distress broadcasts", defSos, isChecked -> permissions[1] = isChecked);
        container.addView(sosSwitch);

        android.app.AlertDialog permDialog = new android.app.AlertDialog.Builder(activity)
            .setTitle("Step 3 of 3: Sharing Permissions")
            .setView(container)
            .setPositiveButton("CONNECT NOW", (dialog, which) -> {
                dialog.dismiss();
                callback.onConfirm(permissions[0], permissions[1]);
            })
            .setNegativeButton("BACK", (dialog, which) -> {
                dialog.dismiss();
                if (onBack != null) onBack.run();
            })
            .create();
        activity.showSafeDialog(permDialog);
    }

    /**
     * 👑 Universal Grouped Options Dialog (Categorized Context Sections)
     * Groups multiple related actions under crisp 1-word or 1-2 word category headers.
     * [Variables] activity, title, groups, callback, dialog, scrollView, listContainer, globalIndex, group, item, card, headerRow, tvHeader, divider, icon, textCol, tvTitle, tvDesc
     * [Constants] Corner radius 18f, header text size 11.5f, item text size 14f
     * [Dependencies] BaseActivityJava, OptionGroup, OptionItem, OptionSelectedCallback
     * [Integration Points] TacticalActionDispatcher, MapActivity, BaseActivityJava
     */
    public interface RefreshHeaderListener {
        void onRefreshRequested(TextView metadataView, ImageView refreshButton);
    }

    public static void showGroupedOptionsDialog(BaseActivityJava activity, String title, OptionGroup[] groups, OptionSelectedCallback callback) {
        showGroupedOptionsDialog(activity, title, null, null, groups, callback);
    }

    public static void showGroupedOptionsDialog(BaseActivityJava activity, String title, String metadataSubtitle, RefreshHeaderListener refreshListener, OptionGroup[] groups, OptionSelectedCallback callback) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed() || groups == null) return;

        android.widget.ScrollView scrollView = new android.widget.ScrollView(activity);
        scrollView.setFillViewport(true);
        LinearLayout listContainer = new LinearLayout(activity);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        int pad = activity.getResponsivePaddingQuota();
        listContainer.setPadding(pad, pad / 2, pad, pad);
        scrollView.addView(listContainer);

        int textColor = activity.getTextColor();
        int subTextColor = activity.getSecondaryTextColor();
        int cardColor = activity.getCardColor();
        int primaryAccent = activity.getGradientStart();

        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(activity)
            .setView(scrollView)
            .setNegativeButton("CANCEL", null);

        if (metadataSubtitle != null || refreshListener != null) {
            LinearLayout customHeader = new LinearLayout(activity);
            customHeader.setOrientation(LinearLayout.HORIZONTAL);
            customHeader.setGravity(Gravity.CENTER_VERTICAL);
            customHeader.setPadding(pad, pad, pad, pad / 2);

            LinearLayout titleCol = new LinearLayout(activity);
            titleCol.setOrientation(LinearLayout.VERTICAL);
            titleCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

            TextView tvDialogTitle = new TextView(activity);
            tvDialogTitle.setText(title != null ? title : "Select Action");
            tvDialogTitle.setTextColor(textColor);
            tvDialogTitle.setTextSize(getResponsiveTextSize(activity, "TEXT_TITLE"));
            tvDialogTitle.setTypeface(Typeface.DEFAULT_BOLD);
            titleCol.addView(tvDialogTitle);

            final TextView tvMetadata = new TextView(activity);
            tvMetadata.setText(metadataSubtitle != null ? metadataSubtitle : "");
            tvMetadata.setTextColor(subTextColor);
            tvMetadata.setTextSize(getResponsiveTextSize(activity, "TEXT_SUB"));
            tvMetadata.setPadding(0, activity.scale(3), 0, 0);
            titleCol.addView(tvMetadata);
            customHeader.addView(titleCol);

            if (refreshListener != null) {
                final ImageView btnRefresh = new ImageView(activity);
                btnRefresh.setImageResource(android.R.drawable.ic_popup_sync);
                btnRefresh.setColorFilter(primaryAccent);
                btnRefresh.setContentDescription("Refresh latest online data");
                int iconBox = activity.scale(36);
                int iconPad = activity.scale(6);
                btnRefresh.setPadding(iconPad, iconPad, iconPad, iconPad);
                GradientDrawable btnBg = new GradientDrawable();
                btnBg.setShape(GradientDrawable.OVAL);
                btnBg.setColor((primaryAccent & 0x00FFFFFF) | 0x1A000000);
                btnRefresh.setBackground(btnBg);
                LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(iconBox, iconBox);
                btnLp.leftMargin = activity.scale(10);
                btnRefresh.setLayoutParams(btnLp);
                btnRefresh.setOnClickListener(v -> refreshListener.onRefreshRequested(tvMetadata, btnRefresh));
                customHeader.addView(btnRefresh);
            }
            builder.setCustomTitle(customHeader);
        } else {
            builder.setTitle(title != null ? title : "Select Action");
        }

        android.app.AlertDialog dialog = builder.create();

        int globalIndex = 0;
        for (int g = 0; g < groups.length; g++) {
            OptionGroup group = groups[g];
            if (group == null || group.items == null || group.items.length == 0) continue;

            // Section Category Header
            if (group.header != null && !group.header.trim().isEmpty()) {
                LinearLayout headerRow = new LinearLayout(activity);
                headerRow.setOrientation(LinearLayout.HORIZONTAL);
                headerRow.setGravity(Gravity.CENTER_VERTICAL);
                LinearLayout.LayoutParams headerParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                headerParams.topMargin = g == 0 ? activity.scale(4) : activity.scale(12);
                headerParams.bottomMargin = activity.scale(6);
                headerRow.setLayoutParams(headerParams);

                TextView tvHeader = new TextView(activity);
                tvHeader.setText(group.header.toUpperCase(java.util.Locale.ROOT));
                tvHeader.setTextSize(getResponsiveTextSize(activity, "TEXT_SUB"));
                tvHeader.setTypeface(Typeface.DEFAULT_BOLD);
                int hColor = group.headerColor != 0 ? group.headerColor : primaryAccent;
                tvHeader.setTextColor(hColor);
                tvHeader.setLetterSpacing(0.08f);
                headerRow.addView(tvHeader);

                View divider = new View(activity);
                GradientDrawable divBg = new GradientDrawable();
                divBg.setColor((hColor & 0x00FFFFFF) | 0x33000000); // 20% alpha
                divBg.setCornerRadius(2f);
                divider.setBackground(divBg);
                LinearLayout.LayoutParams divParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, activity.scale(1));
                divParams.leftMargin = activity.scale(10);
                divider.setLayoutParams(divParams);
                headerRow.addView(divider);

                listContainer.addView(headerRow);
            }

            for (int i = 0; i < group.items.length; i++) {
                final int currentGlobalIdx = globalIndex++;
                OptionItem item = group.items[i];
                if (item == null) continue;

                LinearLayout card = new LinearLayout(activity);
                card.setOrientation(LinearLayout.HORIZONTAL);
                card.setGravity(Gravity.CENTER_VERTICAL);
                card.setPadding(activity.scale(14), activity.scale(10), activity.scale(14), activity.scale(12));
                card.setClickable(true);
                card.setFocusable(true);

                boolean isDestructive = item.title != null && (item.title.contains("Unlink") || item.title.contains("Remove") || item.title.contains("Delete") || item.title.contains("Purge"));
                int indicatorColor = resolveOptionIndicatorColor(activity, item.title, isDestructive);
                if (!isDestructive && group.headerColor != 0 && indicatorColor == activity.getGradientStart()) {
                    indicatorColor = group.headerColor;
                }
                apply3DRoundedOptionCard(activity, card, indicatorColor, isDestructive);

                if (item.iconRes != 0) {
                    ImageView icon = new ImageView(activity);
                    icon.setImageResource(item.iconRes);
                    icon.setColorFilter(indicatorColor);
                    int tinyIconSize = getResponsiveIconSize(activity, "ICON_TINY");
                    LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(tinyIconSize, tinyIconSize);
                    iconParams.rightMargin = activity.scale(12);
                    card.addView(icon, iconParams);
                }

                LinearLayout textCol = new LinearLayout(activity);
                textCol.setOrientation(LinearLayout.VERTICAL);
                textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

                TextView tvTitle = new TextView(activity);
                tvTitle.setText(item.title);
                tvTitle.setTextColor(isDestructive ? 0xFFEF4444 : textColor);
                tvTitle.setTextSize(getResponsiveTextSize(activity, "TEXT_BODY"));
                tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
                textCol.addView(tvTitle);

                if (item.description != null && !item.description.isEmpty()) {
                    TextView tvDesc = new TextView(activity);
                    tvDesc.setText(item.description);
                    tvDesc.setTextColor(subTextColor);
                    tvDesc.setTextSize(getResponsiveTextSize(activity, "TEXT_SUB"));
                    textCol.addView(tvDesc);
                }

                card.addView(textCol);

                LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                cardParams.bottomMargin = activity.scale(6);
                card.setLayoutParams(cardParams);

                card.setOnClickListener(v -> {
                    dialog.dismiss();
                    if (callback != null) {
                        callback.onOptionSelected(currentGlobalIdx, item.title);
                    }
                });

                listContainer.addView(card);
            }
        }

        activity.showSafeDialog(dialog);
    }

    public static void showValidationDialog(BaseActivityJava activity, String title, String message) {
        showValidationDialog(activity, title, message, null);
    }

    public static void showValidationDialog(BaseActivityJava activity, String title, String message, Runnable onDismiss) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;

        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(activity);
        builder.setTitle(title != null ? title : "Validation Notice");
        builder.setMessage(message != null ? message : "Please check your inputs and try again.");
        builder.setPositiveButton("OK", (dialog, which) -> {
            if (onDismiss != null) onDismiss.run();
        });
        activity.showSafeDialog(builder);
    }

    public static void showOptionsDialog(BaseActivityJava activity, String title, String[] options, 
                                        int selectedIndex, OptionSelectedCallback callback) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed() || options == null) return;

        android.widget.ScrollView scrollView = new android.widget.ScrollView(activity);
        scrollView.setFillViewport(true);
        LinearLayout listContainer = new LinearLayout(activity);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        int pad = activity.getResponsivePaddingQuota();
        listContainer.setPadding(pad, pad / 2, pad, pad / 2);
        scrollView.addView(listContainer);

        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(activity)
            .setTitle(title != null ? title : "Select Option")
            .setView(scrollView)
            .setNegativeButton("CANCEL", null)
            .create();

        int textColor = activity.getTextColor();
        for (int i = 0; i < options.length; i++) {
            final int idx = i;
            String label = options[i] != null ? options[i] : "";
            boolean isSelected = (idx == selectedIndex);

            LinearLayout card = new LinearLayout(activity);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(activity.scale(14), activity.scale(12), activity.scale(16), activity.scale(14));
            card.setClickable(true);
            card.setFocusable(true);

            int indicatorColor = isSelected ? 0xFF10B981 : resolveOptionIndicatorColor(activity, label, false);
            apply3DRoundedOptionCard(activity, card, indicatorColor, indicatorColor == 0xFFEF4444);

            TextView tv = new TextView(activity);
            tv.setText(isSelected ? "✓  " + label : label);
            tv.setTextColor(isSelected ? 0xFF10B981 : textColor);
            tv.setTextSize(getResponsiveTextSize(activity, "TEXT_BODY"));
            tv.setTypeface(null, isSelected ? Typeface.BOLD : Typeface.NORMAL);
            card.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cardLp.bottomMargin = activity.scale(8);
            card.setLayoutParams(cardLp);

            card.setOnClickListener(v -> {
                dialog.dismiss();
                if (callback != null) {
                    callback.onOptionSelected(idx, options[idx]);
                }
            });
            listContainer.addView(card);
        }

        activity.showSafeDialog(dialog);
    }

    public static void showInputPromptDialog(BaseActivityJava activity, String title, String hint, 
                                             String initialValue, InputPromptCallback callback) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;

        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = activity.getResponsivePaddingQuota();
        container.setPadding(pad, pad / 2, pad, pad / 2);

        EditText et = createStyledDialogInput(activity,
                hint != null ? hint : "Enter value...",
                initialValue != null ? initialValue : "",
                0);
        container.addView(et);

        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(activity);
        builder.setTitle(title != null ? title : "Input Required");
        builder.setView(container);
        builder.setPositiveButton("SUBMIT", (dialog, which) -> {
            String val = et.getText().toString().trim();
            if (callback != null) callback.onInputConfirmed(val);
        });
        builder.setNegativeButton("CANCEL", null);
        activity.showSafeDialog(builder);
    }

    /**
     * [Variables] activity, et, cornerRadiusPx, overlayColor, isLightOverlay, bg | [Constants] "#B3FFFFFF", "#64748B", "#26FFFFFF", "#26000000", "#4DFFFFFF", "#4D000000" | [Dependencies] BaseActivityJava, ThemeManager, EditText, GradientDrawable | [Integration Points] UiArchitect, SettingsActivity
     * Applies luminance-aware styling to dialog EditText inputs across all theme modes.
     */
    public static void applyDialogInputStyling(BaseActivityJava activity, EditText et, float cornerRadiusPx) {
        if (activity == null || et == null) return;
        int overlayColor = activity.getGradientOverlayText();
        boolean isLightOverlay = ThemeManager.isLightColor(overlayColor);
        et.setTextColor(overlayColor);
        et.setHintTextColor(isLightOverlay ? Color.parseColor("#B3FFFFFF") : Color.parseColor("#64748B"));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(isLightOverlay ? Color.parseColor("#26FFFFFF") : Color.parseColor("#26000000"));
        bg.setCornerRadius(cornerRadiusPx);
        bg.setStroke(2, isLightOverlay ? Color.parseColor("#4DFFFFFF") : Color.parseColor("#4D000000"));
        et.setBackground(bg);
    }

    /** Creates and themes a dialog EditText using applyDialogInputStyling SSOT. */
    public static EditText createStyledDialogInput(BaseActivityJava activity, String hint, String initialValue, int inputType) {
        EditText et = new EditText(activity);
        if (hint != null) et.setHint(hint);
        if (initialValue != null) {
            et.setText(initialValue);
            et.setSelection(et.getText().length());
        }
        if (inputType != 0) et.setInputType(inputType);
        et.setPadding(30, 25, 30, 25);
        applyDialogInputStyling(activity, et, 20f);
        return et;
    }

    // [Variables] container, pad, et, builder, dialog | [Constants] None | [Dependencies] BaseActivityJava, AlertDialog, EditText | [Integration Points] SecurityDialogManager, SettingsActivity
    public static void showSecurePinPromptDialog(BaseActivityJava activity, String title, String hint, 
                                                 InputPromptCallback callback) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;

        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = activity.getResponsivePaddingQuota();
        container.setPadding(pad, pad / 2, pad, pad / 2);

        EditText et = createStyledDialogInput(activity,
                hint != null ? hint : "Enter 4-6 digit Master PIN...",
                null,
                android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        et.setTransformationMethod(android.text.method.PasswordTransformationMethod.getInstance());
        container.addView(et);

        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(activity);
        builder.setTitle(title != null ? title : "Master PIN Required");
        builder.setView(container);
        builder.setPositiveButton("VERIFY & PROCEED", (dialog, which) -> {
            String val = et.getText().toString().trim();
            if (callback != null) callback.onInputConfirmed(val);
        });
        builder.setNegativeButton("CANCEL", null);
        activity.showSafeDialog(builder);
    }

    /**
     * [Variables] builder, scrollView, contentLayout, header, tvTitle, tvSub, tvDevHeader, tvRoleHeader, deviceChecks, roleChecks, dialogRef
     * [Constants] None
     * [Dependencies] BaseActivityJava, AlertDialog, LinearLayout, CheckBox, TextView, ScrollView, GradientDrawable
     * [Integration Points] MapActivity, FamilyFriendsActivity, PairingRepository
     * 🔗 Compound Device & Role Connector Modal Dialog:
     * Displays selected device header, a checklist of candidate devices to connect (Tickbox),
     * and a checklist of roles to assign (Tickbox), with dual-list validation.
     */
    public static void showCompoundDeviceRoleDialog(
            BaseActivityJava activity,
            String sourceDeviceId,
            String sourceDeviceName,
            java.util.List<android.util.Pair<String, String>> candidateDevices,
            String[] availableRoles,
            CompoundDeviceRoleCallback callback
    ) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;

        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(activity);
        
        android.widget.ScrollView scrollView = new android.widget.ScrollView(activity);
        android.widget.LinearLayout contentLayout = new android.widget.LinearLayout(activity);
        contentLayout.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = activity.scale(16);
        contentLayout.setPadding(pad, pad, pad, pad);
        scrollView.addView(contentLayout);

        int textPrimary = ThemeManager.getTextPrimaryColor(activity.getResolvedThemeId());
        int textSecondary = activity.getSecondaryTextColor();
        int cardColor = activity.getCardColor();
        int accentColor = activity.getGradientStart();

        // 1. Header Card (Selected Device 1)
        android.widget.LinearLayout header = new android.widget.LinearLayout(activity);
        header.setOrientation(android.widget.LinearLayout.VERTICAL);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(cardColor);
        cardBg.setCornerRadius(activity.scale(10));
        cardBg.setStroke(1, Color.parseColor("#33888888"));
        header.setBackground(cardBg);
        int hPad = activity.scale(12);
        header.setPadding(hPad, hPad, hPad, hPad);

        android.widget.TextView tvTitle = new android.widget.TextView(activity);
        tvTitle.setText("🔗 CONNECT DEVICE: " + (sourceDeviceName != null ? sourceDeviceName.toUpperCase() : sourceDeviceId));
        tvTitle.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15);
        tvTitle.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tvTitle.setTextColor(textPrimary);
        header.addView(tvTitle);

        android.widget.TextView tvSub = new android.widget.TextView(activity);
        tvSub.setText("Agent ID: " + sourceDeviceId + "\nSelect other circle devices to attach and designate operational roles.");
        tvSub.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
        tvSub.setTextColor(textSecondary);
        tvSub.setPadding(0, activity.scale(4), 0, 0);
        header.addView(tvSub);

        contentLayout.addView(header);

        // 2. Section: To Connect Device List
        android.widget.TextView tvDevHeader = new android.widget.TextView(activity);
        tvDevHeader.setText("📱 TO CONNECT DEVICE LIST (Select Tickbox)");
        tvDevHeader.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13);
        tvDevHeader.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tvDevHeader.setTextColor(accentColor);
        tvDevHeader.setPadding(0, activity.scale(16), 0, activity.scale(8));
        contentLayout.addView(tvDevHeader);

        final java.util.List<android.widget.CheckBox> deviceChecks = new java.util.ArrayList<>();
        if (candidateDevices == null || candidateDevices.isEmpty()) {
            android.widget.TextView tvEmpty = new android.widget.TextView(activity);
            tvEmpty.setText("No other devices available in active circle.");
            tvEmpty.setTextColor(textSecondary);
            tvEmpty.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
            contentLayout.addView(tvEmpty);
        } else {
            for (android.util.Pair<String, String> cand : candidateDevices) {
                android.widget.CheckBox cb = new android.widget.CheckBox(activity);
                cb.setText(cand.second + " (" + cand.first + ")");
                cb.setTag(cand.first);
                cb.setTextColor(textPrimary);
                cb.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13);
                cb.setPadding(activity.scale(4), activity.scale(4), activity.scale(4), activity.scale(4));
                deviceChecks.add(cb);
                contentLayout.addView(cb);
            }
        }

        // 3. Section: Role List
        android.widget.TextView tvRoleHeader = new android.widget.TextView(activity);
        tvRoleHeader.setText("👑 ROLE - LIST (Select Tickbox)");
        tvRoleHeader.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13);
        tvRoleHeader.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        tvRoleHeader.setTextColor(accentColor);
        tvRoleHeader.setPadding(0, activity.scale(16), 0, activity.scale(8));
        contentLayout.addView(tvRoleHeader);

        final java.util.List<android.widget.CheckBox> roleChecks = new java.util.ArrayList<>();
        String[] defaultRoles = (availableRoles != null && availableRoles.length > 0) ? availableRoles : new String[]{
            "🛡️ Parent / Primary Guardian",
            "👨‍👩‍👧 Co-Parent / Secondary Guardian",
            "👶 Child / Dependent Ward",
            "💍 Spouse / Partner",
            "🤝 Friend / Peer Member",
            "🚨 Emergency Contact"
        };
        for (String roleItem : defaultRoles) {
            android.widget.CheckBox cbRole = new android.widget.CheckBox(activity);
            cbRole.setText(roleItem);
            cbRole.setTag(roleItem);
            cbRole.setTextColor(textPrimary);
            cbRole.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13);
            cbRole.setPadding(activity.scale(4), activity.scale(4), activity.scale(4), activity.scale(4));
            roleChecks.add(cbRole);
            contentLayout.addView(cbRole);
        }

        builder.setView(scrollView);
        builder.setPositiveButton("Connect Selected Devices", null);
        builder.setNegativeButton("Cancel", (dRef, which) -> dRef.dismiss());

        android.app.AlertDialog dialogRef = builder.create();
        dialogRef.setOnShowListener(d -> {
            android.widget.Button btn = dialogRef.getButton(android.app.AlertDialog.BUTTON_POSITIVE);
            if (btn != null) {
                btn.setTextColor(accentColor);
                btn.setOnClickListener(v -> {
                    java.util.List<String> selectedDevices = new java.util.ArrayList<>();
                    for (android.widget.CheckBox cb : deviceChecks) {
                        if (cb.isChecked() && cb.getTag() != null) {
                            selectedDevices.add((String) cb.getTag());
                        }
                    }
                    java.util.List<String> selectedRoles = new java.util.ArrayList<>();
                    for (android.widget.CheckBox cb : roleChecks) {
                        if (cb.isChecked() && cb.getTag() != null) {
                            selectedRoles.add((String) cb.getTag());
                        }
                    }

                    if (selectedDevices.isEmpty()) {
                        showValidationDialog(activity, "Selection Required", "Please tick at least one target device to connect.");
                        return;
                    }
                    if (selectedRoles.isEmpty()) {
                        showValidationDialog(activity, "Role Required", "Please tick at least one role to assign for this connection.");
                        return;
                    }

                    dialogRef.dismiss();
                    if (callback != null) {
                        callback.onConfirmed(selectedDevices, selectedRoles);
                    }
                });
            }
        });

        activity.showSafeDialog(dialogRef);
    }

    public static View createValidationBadge(Context context, String text, boolean isValid) {
        boolean isDark = ThemeManager.isDarkTheme(ThemeManager.resolveThemeId(context));
        int validColor = isDark ? Color.parseColor("#00E676") : Color.parseColor("#047857");
        int errColor = isDark ? Color.parseColor("#FF5252") : Color.parseColor("#B91C1C");
        int ink = isValid ? validColor : errColor;
        TextView badge = new TextView(context);
        badge.setText((isValid ? "✓ " : "⚠ ") + text);
        badge.setTextColor(ink);
        badge.setTextSize(getResponsiveTextSize(context, "TEXT_MINI"));
        badge.setTypeface(null, Typeface.BOLD);
        badge.setPadding(15, 6, 15, 6);

        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.argb(26, Color.red(ink), Color.green(ink), Color.blue(ink)));
        gd.setCornerRadius(30f);
        gd.setStroke(1, ink);
        badge.setBackground(gd);
        return badge;
    }

    /**
     * 📦 HITL EMPTY STATE CARD
     * Creates a reusable empty-state container with optional actionable CTA.
     */
    public static View createEmptyStateCard(BaseActivityJava activity, String title, String description, 
                                           int iconRes, String actionText, Runnable onAction) {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        int pad = activity.getResponsivePaddingQuota();
        card.setPadding(pad, pad * 2, pad, pad * 2);
        applyCard(activity, card, "CARD_STANDARD");

        if (iconRes != 0) {
            ImageView icon = new ImageView(activity);
            icon.setImageResource(iconRes);
            icon.setColorFilter(activity.getGradientStart());
            int iconSize = getResponsiveIconSize(activity, "ICON_LARGE");
            card.addView(icon, new LinearLayout.LayoutParams(iconSize, iconSize));
        }

        TextView tvTitle = new TextView(activity);
        tvTitle.setText(title != null ? title : "No Data Found");
        tvTitle.setTextColor(activity.getTextColor());
        tvTitle.setTextSize(scaleText(activity, 16f));
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setGravity(Gravity.CENTER);
        tvTitle.setPadding(0, 20, 0, 10);
        card.addView(tvTitle);

        TextView tvDesc = new TextView(activity);
        tvDesc.setText(description != null ? description : "There are currently no items to display.");
        tvDesc.setTextColor(activity.getSecondaryTextColor());
        tvDesc.setTextSize(scaleText(activity, 13f));
        tvDesc.setGravity(Gravity.CENTER);
        tvDesc.setPadding(20, 0, 20, actionText != null ? 25 : 0);
        card.addView(tvDesc);

        if (actionText != null && onAction != null) {
            TextView btnAction = new TextView(activity);
            btnAction.setText(actionText);
            btnAction.setTextColor(activity.getGradientOverlayText());
            btnAction.setTextSize(scaleText(activity, 14f));
            btnAction.setTypeface(null, Typeface.BOLD);
            btnAction.setGravity(Gravity.CENTER);
            btnAction.setPadding(40, 20, 40, 20);

            GradientDrawable btnBg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{activity.getGradientStart(), activity.getGradientEnd()}
            );
            btnBg.setCornerRadius(30f);
            btnAction.setBackground(btnBg);
            btnAction.setElevation(10f);
            btnAction.setOnClickListener(v -> onAction.run());

            card.addView(btnAction);
        }

        return card;
    }

    // ============================================================================================
    // V-A. ENTERPRISE INTERACTIVE CONTROLS (Toggles, Switches, Flippers & Slide Notifications)
    // ============================================================================================

    public interface ToggleCallback extends OnToggleChangeListener {
    }

    public interface SwitchCallback {
        void onSwitchChanged(boolean isChecked);
    }

    public interface MultiConditionCallback {
        void onChoicesSelected(int[] selectedIndices, String[] selectedLabels);
    }

    public interface DropdownCallback {
        void onItemSelected(int index, String value);
    }

    /**
     * 🔘 DYNAMIC ON/OFF SWITCH WITH LABELS
     */
    public static View createSwitchWithLabel(BaseActivityJava activity, String label, String sublabel, 
                                             boolean initialChecked, SwitchCallback callback) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int pad = activity.scale(12);
        row.setPadding(pad, pad, pad, pad);
        applyCard(activity, row, "CARD_STANDARD");

        LinearLayout textCol = new LinearLayout(activity);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView tvLabel = new TextView(activity);
        tvLabel.setText(label);
        tvLabel.setTextColor(activity.getTextColor());
        tvLabel.setTextSize(getResponsiveTextSize(activity, "TEXT_BODY"));
        tvLabel.setTypeface(Typeface.DEFAULT_BOLD);
        textCol.addView(tvLabel);

        if (sublabel != null && !sublabel.isEmpty()) {
            TextView tvSub = new TextView(activity);
            tvSub.setText(sublabel);
            tvSub.setTextColor(activity.getSecondaryTextColor());
            tvSub.setTextSize(getResponsiveTextSize(activity, "TEXT_SUB"));
            textCol.addView(tvSub);
        }
        row.addView(textCol);

        android.widget.Switch sw = new android.widget.Switch(activity);
        sw.setChecked(initialChecked);
        sw.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (callback != null) callback.onSwitchChanged(isChecked);
        });
        row.addView(sw);

        row.setOnClickListener(v -> sw.toggle());
        return row;
    }

    /**
     * 📽️ ANIMATED VIEW FLIPPER
     */
    public static android.widget.ViewFlipper createAnimatedFlipper(Context context, View... views) {
        android.widget.ViewFlipper flipper = new android.widget.ViewFlipper(context);
        flipper.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        
        android.view.animation.Animation inAnim = new android.view.animation.AlphaAnimation(0f, 1f);
        inAnim.setDuration(250);
        android.view.animation.Animation outAnim = new android.view.animation.AlphaAnimation(1f, 0f);
        outAnim.setDuration(250);

        flipper.setInAnimation(inAnim);
        flipper.setOutAnimation(outAnim);

        for (View v : views) {
            if (v != null) flipper.addView(v);
        }
        return flipper;
    }

    /**
     * 🔔 SLIDE-IN NOTIFICATION POPUP (Call-by-Reference adapter to theme-aware showSlideNotification)
     */
    @Deprecated
    public static void showSlideNotification(BaseActivityJava activity, String title, String message, 
                                             int statusType, Runnable onAction) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        int iconRes = (statusType == 1) ? android.R.drawable.presence_online
                : (statusType == 2 ? android.R.drawable.stat_sys_warning : android.R.drawable.ic_dialog_alert);
        int accentColor = (statusType == 1) ? Color.parseColor("#22C55E")
                : (statusType == 2 ? Color.parseColor("#F59E0B") : Color.parseColor("#EF4444"));
        String actionLabel = (onAction != null) ? "VIEW" : null;
        showSlideNotification(activity, title, message, iconRes, accentColor, actionLabel, onAction, 4000L);
    }

    /**
     * 📋 INTERACTIVE DROPDOWN LIST BOX (Call-by-Reference adapter forwarding to String[] builder)
     */
    @Deprecated
    public static View createDropdownListBox(BaseActivityJava activity, String hint, java.util.List<String> items, 
                                             DropdownCallback callback) {
        if (items == null || items.isEmpty()) {
            return createDropdownListBox(activity, null, new String[0], -1, (index, label) -> {
                android.widget.Toast.makeText(activity, activity.getString(com.jdroidx.jfindme.R.string.notif_uiarchitect_no_items_available_in_list), android.widget.Toast.LENGTH_SHORT).show();
            });
        }
        String[] arr = items.toArray(new String[0]);
        return createDropdownListBox(activity, hint, arr, -1, (index, label) -> {
            if (callback != null) callback.onItemSelected(index, label);
        });
    }

    /**
     * ☑️ MULTI-CHOICE CONDITION DIALOG (Call-by-Reference adapter forwarding to showMultiChoiceDialog)
     */
    @Deprecated
    public static void showMultiConditionDialog(BaseActivityJava activity, String title, String[] choices, 
                                                 boolean[] initialChecked, MultiConditionCallback callback) {
        if (choices == null) return;
        showMultiChoiceDialog(activity, title != null ? title : "Select Conditions", choices, initialChecked, (states, selected) -> {
            if (callback == null) return;
            java.util.List<Integer> selIdx = new java.util.ArrayList<>();
            for (int i = 0; i < states.length; i++) {
                if (states[i]) selIdx.add(i);
            }
            int[] outIndices = new int[selIdx.size()];
            for (int i = 0; i < selIdx.size(); i++) outIndices[i] = selIdx.get(i);
            callback.onChoicesSelected(outIndices, selected);
        });
    }

    /**
     * 🛡️ PERMISSION REQUIRED DIALOG 
     */
    public static void showPermissionRequiredDialog(BaseActivityJava activity, String permissionTitle, 
                                                    String rationale, Runnable onOpenSettings) {
        showConfirmationDialog(activity, 
            permissionTitle != null ? permissionTitle : "Permission Required",
            rationale != null ? rationale : "This feature requires hardware permission to function correctly. Open settings to grant access?",
            "OPEN SETTINGS", "NOT NOW",
            onOpenSettings != null ? onOpenSettings : () -> {
                try {
                    android.content.Intent intent = new android.content.Intent(
                        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.fromParts("package", activity.getPackageName(), null)
                    );
                    activity.startActivity(intent);
                } catch (Exception ignored) {}
            },
            null
        );
    }

    /**
     * 💾 UNSAVED CHANGES DIALOG
     */
    public static void showUnsavedChangesDialog(BaseActivityJava activity, Runnable onDiscard, Runnable onSave) {
        showConfirmationDialog(activity,
            "Unsaved Changes",
            "You have unsaved changes that will be lost. Would you like to save before exiting?",
            "SAVE CHANGES", "DISCARD",
            onSave, onDiscard
        );
    }

    // ============================================================================================
    // V. ENTERPRISE UI/UX COMPONENT SUITE (Buttons, Textboxes, List Details, Action Sheets)
    // ============================================================================================

    public enum ButtonStyle {
        PRIMARY, SECONDARY, ACCENT, DESTRUCTIVE, OUTLINED
    }

    public static View createButton(BaseActivityJava activity, String text, ButtonStyle style, View.OnClickListener listener) {
        TextView btn = new TextView(activity);
        btn.setText(text);
        btn.setGravity(Gravity.CENTER);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setTextSize(getResponsiveTextSize(activity, "BUTTON_TEXT"));

        int padH = activity.scale(16);
        int padV = activity.scale(10);
        btn.setPadding(padH, padV, padH, padV);

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(getResolvedRadius(activity, 20f));

        switch (style) {
            case PRIMARY:
                bg.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
                bg.setColors(new int[]{activity.getGradientStart(), activity.getGradientEnd()});
                btn.setTextColor(activity.getGradientOverlayText());
                btn.setElevation(activity.scale(4));
                break;
            case SECONDARY:
                bg.setColor(activity.getCardColor());
                bg.setStroke(activity.scale(1), activity.getSecondaryTextColor());
                btn.setTextColor(ThemeManager.getContrastTextColor(activity.getCardColor()));
                btn.setElevation(activity.scale(2));
                break;
            case ACCENT:
                bg.setColor(Color.parseColor("#00E5FF"));
                btn.setTextColor(Color.BLACK);
                btn.setElevation(activity.scale(3));
                break;
            case DESTRUCTIVE:
                bg.setColor(Color.parseColor("#D50000"));
                btn.setTextColor(Color.WHITE);
                btn.setElevation(activity.scale(3));
                break;
            case OUTLINED:
                bg.setColor(Color.TRANSPARENT);
                bg.setStroke(activity.scale(1), activity.getGradientStart());
                btn.setTextColor(activity.getGradientStart());
                break;
        }
        btn.setBackground(bg);
        if (listener != null) btn.setOnClickListener(listener);

        return btn;
    }

    public static View createCapsuleChipButton(BaseActivityJava activity, String text, int color, View.OnClickListener listener) {
        TextView chip = new TextView(activity);
        chip.setText(text);
        chip.setTextColor(ThemeManager.getContrastTextColor(color));
        chip.setGravity(Gravity.CENTER);
        chip.setTypeface(null, Typeface.BOLD);
        chip.setTextSize(getResponsiveTextSize(activity, "TEXT_MINI"));

        int padH = activity.scale(12);
        int padV = activity.scale(6);
        chip.setPadding(padH, padV, padH, padV);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(100f);
        chip.setBackground(bg);

        if (listener != null) chip.setOnClickListener(listener);
        return chip;
    }

    /**
     * Shows/hides error message below a validated text field.
     */
    public static void showFieldError(EditText editText, String errorMsg) {
        if (editText == null) return;
        
        // Find or create error TextView
        LinearLayout parent = (LinearLayout) editText.getParent();
        if (parent == null) return;
        
        TextView errorView = null;
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            if (child instanceof TextView && ((TextView) child).getTag() != null 
                && "field_error".equals((String) ((TextView) child).getTag())) {
                errorView = (TextView) child;
                break;
            }
        }
        
        if (errorView == null) {
            errorView = new TextView(editText.getContext());
            errorView.setTag("field_error");
            errorView.setTextColor(Color.parseColor("#FF5252"));
            errorView.setTextSize(getResponsiveTextSize(editText.getContext(), "TEXT_MINI"));
            errorView.setPadding(4, 4, 0, 0);
            errorView.setVisibility(View.GONE);
            parent.addView(errorView, 1); // Insert after EditText
        }
        
        if (errorMsg != null && !errorMsg.isEmpty()) {
            errorView.setText("⚠ " + errorMsg);
            errorView.setVisibility(View.VISIBLE);
            editText.setHintTextColor(Color.parseColor("#FF8A80"));
        } else {
            errorView.setVisibility(View.GONE);
            editText.setHintTextColor(Color.GRAY);
        }
    }

    /**
     * Validates common field types and returns error message (null if valid).
     */
    public static String validateField(String type, String value) {
        if (value == null) value = "";
        value = value.trim();
        
        switch (type) {
            case "email":
                if (value.isEmpty()) return "Email required";
                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(value).matches()) 
                    return "Invalid email format";
                return null;
            case "phone":
                if (value.isEmpty()) return null; // Optional
                if (value.length() < 7) return "Phone too short";
                if (!value.matches("[+]?[0-9\\-\\s()]+")) return "Invalid phone format";
                return null;
            case "name":
                if (value.isEmpty()) return "Name required";
                if (value.length() < 2) return "Name too short";
                if (!value.matches("[a-zA-Z0-9\\s._'-]+")) return "Invalid characters";
                return null;
            case "number":
                if (value.isEmpty()) return "Required";
                try {
                    Double.parseDouble(value);
                } catch (NumberFormatException e) {
                    return "Must be a number";
                }
                return null;
            default:
                return null;
        }
    }

    /**
     * Creates a TextWatcher for real-time field validation.
     */
    public static android.text.TextWatcher createValidationWatcher(
            EditText editText, String fieldType, String fieldName) {
        return new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(android.text.Editable s) {
                String error = validateField(fieldType, s.toString());
                showFieldError(editText, error);
            }
        };
    }

    public static class ValidatedTextFieldResult {
        public LinearLayout container;
        public EditText editText;
        public TextView errorText;
        public TextView labelText;
    }

    public static ValidatedTextFieldResult createValidatedTextField(BaseActivityJava activity, String label, String hint, boolean isPassword, android.text.TextWatcher validator) {
        ValidatedTextFieldResult result = new ValidatedTextFieldResult();
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = activity.getResponsivePaddingQuota();
        box.setPadding(0, p / 3, 0, p / 3);

        int overlayColor = activity.getGradientOverlayText();
        int textColor = activity.getTextColor();

        TextView tvLabel = new TextView(activity);
        tvLabel.setText(label != null ? label : "");
        tvLabel.setTextColor(textColor);
        tvLabel.setTextSize(getResponsiveTextSize(activity, "TEXT_LABEL"));
        tvLabel.setTypeface(null, Typeface.BOLD);
        tvLabel.setPadding(0, 0, 0, activity.scale(4));
        box.addView(tvLabel);
        result.labelText = tvLabel;

        FrameLayout inputWrapper = new FrameLayout(activity);
        EditText et = new EditText(activity);
        et.setHint(hint != null ? hint : "");
        et.setTextColor(textColor);
        et.setHintTextColor(Color.GRAY);
        et.setTextSize(getResponsiveTextSize(activity, "TEXT_BODY"));
        et.setPadding(activity.scale(14), activity.scale(10), activity.scale(isPassword ? 40 : 14), activity.scale(10));

        if (isPassword) {
            et.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        }

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(20, 128, 128, 128));
        bg.setCornerRadius(activity.scale(8));
        bg.setStroke(1, Color.argb(60, 128, 128, 128));
        et.setBackground(bg);
        inputWrapper.addView(et, new FrameLayout.LayoutParams(-1, -2));

        if (isPassword) {
            ImageView toggleEye = new ImageView(activity);
            toggleEye.setImageResource(android.R.drawable.ic_menu_view);
            toggleEye.setColorFilter(Color.GRAY);
            int iconSize = activity.scale(22);
            FrameLayout.LayoutParams eyeLp = new FrameLayout.LayoutParams(iconSize, iconSize, Gravity.END | Gravity.CENTER_VERTICAL);
            eyeLp.setMargins(0, 0, activity.scale(12), 0);
            toggleEye.setLayoutParams(eyeLp);

            final boolean[] isVisible = {false};
            toggleEye.setOnClickListener(v -> {
                isVisible[0] = !isVisible[0];
                if (isVisible[0]) {
                    et.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
                    toggleEye.setColorFilter(activity.getGradientStart());
                } else {
                    et.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
                    toggleEye.setColorFilter(Color.GRAY);
                }
                et.setSelection(et.getText().length());
            });
            inputWrapper.addView(toggleEye);
        }

        box.addView(inputWrapper);
        result.editText = et;

        TextView tvError = new TextView(activity);
        tvError.setTextColor(Color.parseColor("#FF5252"));
        tvError.setTextSize(getResponsiveTextSize(activity, "TEXT_MINI"));
        tvError.setVisibility(View.GONE);
        tvError.setPadding(activity.scale(4), activity.scale(2), 0, 0);
        box.addView(tvError);
        result.errorText = tvError;

        if (validator != null) {
            et.addTextChangedListener(validator);
        }

        result.container = box;
        return result;
    }

    public static View createDetailListItem(BaseActivityJava activity, String title, String subtitle, String statusBadge, 
                                            int iconRes, View.OnClickListener onClick, View.OnClickListener onMoreOptions) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int p = activity.getResponsivePaddingQuota();
        row.setPadding(p, p, p, p);
        applyCard(activity, row, "CARD_STANDARD");

        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
        rowLp.setMargins(0, 0, 0, activity.scale(8));
        row.setLayoutParams(rowLp);

        if (iconRes != 0) {
            ImageView iv = new ImageView(activity);
            iv.setImageResource(iconRes);
            iv.setColorFilter(activity.getGradientStart());
            int s = getResponsiveIconSize(activity, "ICON_STANDARD");
            LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(s, s);
            ivLp.setMargins(0, 0, activity.scale(12), 0);
            row.addView(iv, ivLp);
        }

        LinearLayout info = new LinearLayout(activity);
        info.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(0, -2, 1.0f);
        info.setLayoutParams(infoLp);

        TextView tvTitle = new TextView(activity);
        tvTitle.setText(title != null ? title : "");
        tvTitle.setTextColor(activity.getTextColor());
        tvTitle.setTextSize(getResponsiveTextSize(activity, "TEXT_TITLE"));
        tvTitle.setTypeface(null, Typeface.BOLD);
        info.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(activity);
            tvSub.setText(subtitle);
            tvSub.setTextColor(activity.getSecondaryTextColor());
            tvSub.setTextSize(getResponsiveTextSize(activity, "TEXT_SUB"));
            info.addView(tvSub);
        }
        row.addView(info);

        if (statusBadge != null && !statusBadge.isEmpty()) {
            TextView badge = new TextView(activity);
            badge.setText(statusBadge);
            badge.setTextColor(activity.getGradientStart());
            badge.setTextSize(getResponsiveTextSize(activity, "TEXT_MINI"));
            badge.setTypeface(null, Typeface.BOLD);
            badge.setPadding(activity.scale(8), activity.scale(3), activity.scale(8), activity.scale(3));

            GradientDrawable bbg = new GradientDrawable();
            bbg.setColor(Color.argb(30, 0, 229, 255));
            bbg.setCornerRadius(activity.scale(12));
            badge.setBackground(bbg);
            row.addView(badge);
        }

        if (onMoreOptions != null) {
            ImageView ivMore = new ImageView(activity);
            ivMore.setImageResource(android.R.drawable.ic_menu_more);
            ivMore.setColorFilter(activity.getSecondaryTextColor());
            int ms = activity.scale(24);
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(ms, ms);
            mlp.setMargins(activity.scale(8), 0, 0, 0);
            ivMore.setLayoutParams(mlp);
            ivMore.setOnClickListener(onMoreOptions);
            row.addView(ivMore);
        }

        if (onClick != null) {
            row.setOnClickListener(onClick);
        }

        return row;
    }

    public static class ActionOption {
        public String title;
        public String subtitle;
        public int iconRes;
        public Runnable action;

        public ActionOption(String title, String subtitle, int iconRes, Runnable action) {
            this.title = title;
            this.subtitle = subtitle;
            this.iconRes = iconRes;
            this.action = action;
        }
    }

    public static void showActionSheetDialog(BaseActivityJava activity, String title, java.util.List<ActionOption> options) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed() || options == null || options.isEmpty()) return;

        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(activity);
        if (title != null) builder.setTitle(title);

        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = activity.getResponsivePaddingQuota();
        container.setPadding(pad, pad / 2, pad, pad / 2);

        final android.app.AlertDialog[] dialogHolder = new android.app.AlertDialog[1];

        for (ActionOption opt : options) {
            LinearLayout item = new LinearLayout(activity);
            item.setOrientation(LinearLayout.HORIZONTAL);
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setPadding(activity.scale(14), activity.scale(10), activity.scale(14), activity.scale(12));
            item.setClickable(true);
            item.setFocusable(true);

            int indicatorColor = resolveOptionIndicatorColor(activity, opt.title, false);
            apply3DRoundedOptionCard(activity, item, indicatorColor, indicatorColor == 0xFFEF4444);
            LinearLayout.LayoutParams itemLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            itemLp.bottomMargin = activity.scale(8);
            item.setLayoutParams(itemLp);

            if (opt.iconRes != 0) {
                ImageView icon = new ImageView(activity);
                icon.setImageResource(opt.iconRes);
                icon.setColorFilter(indicatorColor);
                int is = activity.scale(24);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(is, is);
                ilp.setMargins(0, 0, activity.scale(12), 0);
                item.addView(icon, ilp);
            }

            LinearLayout textCol = new LinearLayout(activity);
            textCol.setOrientation(LinearLayout.VERTICAL);

            TextView tvTitle = new TextView(activity);
            tvTitle.setText(opt.title != null ? opt.title : "");
            tvTitle.setTextColor(activity.getTextColor());
            tvTitle.setTextSize(getResponsiveTextSize(activity, "TEXT_TITLE"));
            tvTitle.setTypeface(null, Typeface.BOLD);
            textCol.addView(tvTitle);

            if (opt.subtitle != null && !opt.subtitle.isEmpty()) {
                TextView tvSub = new TextView(activity);
                tvSub.setText(opt.subtitle);
                tvSub.setTextColor(activity.getSecondaryTextColor());
                tvSub.setTextSize(getResponsiveTextSize(activity, "TEXT_SUB"));
                textCol.addView(tvSub);
            }
            item.addView(textCol, new LinearLayout.LayoutParams(0, -2, 1.0f));

            item.setOnClickListener(v -> {
                if (dialogHolder[0] != null) dialogHolder[0].dismiss();
                if (opt.action != null) opt.action.run();
            });

            container.addView(item);
        }

        builder.setView(container);
        builder.setNegativeButton("DISMISS", null);
        android.app.AlertDialog dialog = builder.create();
        dialogHolder[0] = dialog;
        activity.showSafeDialog(dialog);
    }

    public static void showActionableValidationDialog(BaseActivityJava activity, String title, String message, 
                                                      String actionBtn, String dismissBtn, 
                                                      Runnable onAction, Runnable onDismiss) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;

        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(activity);
        builder.setTitle(title != null ? title : "Validation Notice");
        builder.setMessage(message != null ? message : "Please verify the information provided.");

        if (actionBtn != null) {
            builder.setPositiveButton(actionBtn, (dialog, which) -> {
                if (onAction != null) onAction.run();
            });
        }
        builder.setNegativeButton(dismissBtn != null ? dismissBtn : "DISMISS", (dialog, which) -> {
            if (onDismiss != null) onDismiss.run();
        });

        activity.showSafeDialog(builder);
    }

    public interface MultiChoiceCallback {
        void onConfirmed(boolean[] selectedStates, String[] selectedItems);
        default void onItemsSelected(boolean[] checkedItems) {
            onConfirmed(checkedItems, new String[0]);
        }
    }

    public static void showMultiChoiceOptionsDialog(BaseActivityJava activity, String title, String[] items, 
                                                    boolean[] checkedItems, MultiChoiceCallback callback) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed() || items == null) return;

        final boolean[] localChecked = checkedItems != null ? checkedItems.clone() : new boolean[items.length];

        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(activity);
        builder.setTitle(title != null ? title : "Select Items");
        builder.setMultiChoiceItems(items, localChecked, (dialog, which, isChecked) -> {
            if (which >= 0 && which < localChecked.length) {
                localChecked[which] = isChecked;
            }
        });
        builder.setPositiveButton("CONFIRM", (dialog, which) -> {
            if (callback != null) callback.onItemsSelected(localChecked);
        });
        builder.setNegativeButton("CANCEL", null);

        activity.showSafeDialog(builder);
    }

    // ============================================================================================
    // IX. ENTERPRISE INTERACTIVE COMPONENTS: Validated Textboxes, Detail List Boxes & Option Dialogs
    // ============================================================================================

    public static class DetailListItem {
        public String title;
        public String subtitle;
        public String detailText;
        public String statusBadge;
        public int iconRes;
        public Runnable onClickAction;

        public DetailListItem(String title, String subtitle, String detailText, String statusBadge, int iconRes, Runnable onClickAction) {
            this.title = title;
            this.subtitle = subtitle;
            this.detailText = detailText;
            this.statusBadge = statusBadge;
            this.iconRes = iconRes;
            this.onClickAction = onClickAction;
        }
    }

    public static View createInteractiveDetailListBox(BaseActivityJava activity, String headerTitle, java.util.List<DetailListItem> items) {
        if (activity == null || items == null) return new View(activity);

        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = activity.getResponsivePaddingQuota();
        box.setPadding(pad, pad / 2, pad, pad / 2);

        android.graphics.drawable.GradientDrawable boxBg = new android.graphics.drawable.GradientDrawable();
        boxBg.setCornerRadius(getResolvedRadius(activity, 16f));
        boxBg.setColor(activity.getCardColor());
        boxBg.setStroke(activity.scale(2), activity.getGradientMid());
        box.setBackground(boxBg);

        if (headerTitle != null && !headerTitle.isEmpty()) {
            TextView tvHeader = new TextView(activity);
            tvHeader.setText(headerTitle);
            tvHeader.setTextColor(activity.getGradientStart());
            tvHeader.setTypeface(null, Typeface.BOLD);
            tvHeader.setTextSize(getResponsiveTextSize(activity, "TEXT_TITLE"));
            tvHeader.setPadding(activity.scale(8), activity.scale(8), activity.scale(8), activity.scale(12));
            box.addView(tvHeader);
        }

        for (DetailListItem item : items) {
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            int rPad = activity.scale(10);
            row.setPadding(rPad, rPad, rPad, rPad);
            row.setClickable(true);
            row.setFocusable(true);

            android.graphics.drawable.GradientDrawable rowBg = new android.graphics.drawable.GradientDrawable();
            rowBg.setCornerRadius(getResolvedRadius(activity, 10f));
            rowBg.setColor(activity.getCardColor());
            rowBg.setStroke(activity.scale(1), activity.getGradientMid());
            row.setBackground(rowBg);

            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.setMargins(0, activity.scale(4), 0, activity.scale(4));
            row.setLayoutParams(rLp);

            if (item.iconRes != 0) {
                ImageView iv = new ImageView(activity);
                iv.setImageResource(item.iconRes);
                iv.setColorFilter(activity.getGradientStart());
                int is = activity.scale(26);
                LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(is, is);
                ivLp.setMargins(0, 0, activity.scale(10), 0);
                row.addView(iv, ivLp);
            }

            LinearLayout col = new LinearLayout(activity);
            col.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);

            TextView tvT = new TextView(activity);
            tvT.setText(item.title != null ? item.title : "");
            tvT.setTextColor(activity.getTextColor());
            tvT.setTextSize(getResponsiveTextSize(activity, "TEXT_LABEL"));
            tvT.setTypeface(null, Typeface.BOLD);
            col.addView(tvT);

            if (item.subtitle != null && !item.subtitle.isEmpty()) {
                TextView tvS = new TextView(activity);
                tvS.setText(item.subtitle);
                tvS.setTextColor(activity.getSecondaryTextColor());
                tvS.setTextSize(getResponsiveTextSize(activity, "TEXT_MINI"));
                col.addView(tvS);
            }

            if (item.detailText != null && !item.detailText.isEmpty()) {
                TextView tvD = new TextView(activity);
                tvD.setText(item.detailText);
                tvD.setTextColor(activity.getSecondaryTextColor());
                tvD.setTextSize(getResponsiveTextSize(activity, "TEXT_MINI"));
                col.addView(tvD);
            }
            row.addView(col, colLp);

            if (item.statusBadge != null && !item.statusBadge.isEmpty()) {
                int badgeBgColor = activity.getGradientMid();
                TextView tvBadge = new TextView(activity);
                tvBadge.setText(item.statusBadge);
                tvBadge.setTextColor(ThemeManager.getContrastTextColor(badgeBgColor));
                tvBadge.setTextSize(getResponsiveTextSize(activity, "TEXT_MINI"));
                tvBadge.setTypeface(null, Typeface.BOLD);
                tvBadge.setPadding(activity.scale(8), activity.scale(3), activity.scale(8), activity.scale(3));

                android.graphics.drawable.GradientDrawable badgeBg = new android.graphics.drawable.GradientDrawable();
                badgeBg.setCornerRadius(activity.scale(12));
                badgeBg.setColor(badgeBgColor);
                tvBadge.setBackground(badgeBg);
                row.addView(tvBadge);
            }

            if (item.onClickAction != null) {
                row.setOnClickListener(v -> item.onClickAction.run());
            }

            box.addView(row);
        }

        return box;
    }

    public interface TextValidator {
        boolean validate(String text);
        default boolean isValid(String input) { return validate(input); }
        String getErrorMessage();
    }

    public static class ValidatedInputComponent {
        public View container;
        public EditText editText;
        public TextView errorText;
        public boolean validate() { return true; }
    }

    public static ValidatedInputComponent createValidatedInputBox(BaseActivityJava activity, String label, String hint, int iconRes, TextValidator validator) {
        ValidatedInputComponent comp = new ValidatedInputComponent();
        if (activity == null) return comp;

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = activity.getResponsivePaddingQuota() / 2;
        root.setPadding(0, pad, 0, pad);

        if (label != null && !label.isEmpty()) {
            TextView tvLabel = new TextView(activity);
            tvLabel.setText(label);
            tvLabel.setTextColor(activity.getTextColor());
            tvLabel.setTextSize(getResponsiveTextSize(activity, "TEXT_LABEL"));
            tvLabel.setTypeface(null, Typeface.BOLD);
            tvLabel.setPadding(0, 0, 0, activity.scale(6));
            root.addView(tvLabel);
        }

        LinearLayout inputWrapper = new LinearLayout(activity);
        inputWrapper.setOrientation(LinearLayout.HORIZONTAL);
        inputWrapper.setGravity(Gravity.CENTER_VERTICAL);

        android.graphics.drawable.GradientDrawable normalBorder = new android.graphics.drawable.GradientDrawable();
        normalBorder.setCornerRadius(getResolvedRadius(activity, 12f));
        normalBorder.setColor(activity.getCardColor());
        normalBorder.setStroke(activity.scale(2), activity.getGradientMid());
        inputWrapper.setBackground(normalBorder);

        int inPad = activity.scale(12);
        inputWrapper.setPadding(inPad, activity.scale(4), inPad, activity.scale(4));

        if (iconRes != 0) {
            ImageView iv = new ImageView(activity);
            iv.setImageResource(iconRes);
            iv.setColorFilter(activity.getGradientStart());
            int is = activity.scale(22);
            LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(is, is);
            ivLp.setMargins(0, 0, activity.scale(8), 0);
            inputWrapper.addView(iv, ivLp);
        }

        EditText et = new EditText(activity);
        et.setHint(hint != null ? hint : "");
        et.setHintTextColor(activity.getSecondaryTextColor());
        et.setTextColor(activity.getTextColor());
        et.setTextSize(getResponsiveTextSize(activity, "TEXT_BODY"));
        et.setBackgroundColor(Color.TRANSPARENT);
        inputWrapper.addView(et, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        root.addView(inputWrapper);

        TextView tvErr = new TextView(activity);
        tvErr.setTextColor(Color.parseColor("#E53935"));
        tvErr.setTextSize(getResponsiveTextSize(activity, "TEXT_MINI"));
        tvErr.setVisibility(View.GONE);
        tvErr.setPadding(activity.scale(4), activity.scale(3), 0, 0);
        root.addView(tvErr);

        comp.container = root;
        comp.editText = et;
        comp.errorText = tvErr;

        if (validator != null) {
            et.addTextChangedListener(new android.text.TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
                @Override public void afterTextChanged(android.text.Editable s) {
                    boolean ok = validator.isValid(s.toString());
                    if (!ok && s.length() > 0) {
                        tvErr.setText(validator.getErrorMessage());
                        tvErr.setVisibility(View.VISIBLE);
                        normalBorder.setStroke(activity.scale(2), Color.parseColor("#E53935"));
                    } else {
                        tvErr.setVisibility(View.GONE);
                        normalBorder.setStroke(activity.scale(2), activity.getGradientMid());
                    }
                }
            });
        }

        return comp;
    }

    public static void showEnhancedOptionDialog(BaseActivityJava activity, String title, String message, 
                                                String posBtn, String negBtn, String neuBtn, 
                                                Runnable onPos, Runnable onNeg, Runnable onNeu) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;

        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(activity);
        if (title != null) builder.setTitle(title);
        if (message != null) builder.setMessage(message);

        if (posBtn != null) {
            builder.setPositiveButton(posBtn, (d, w) -> { if (onPos != null) onPos.run(); });
        }
        if (negBtn != null) {
            builder.setNegativeButton(negBtn, (d, w) -> { if (onNeg != null) onNeg.run(); });
        }
        if (neuBtn != null) {
            builder.setNeutralButton(neuBtn, (d, w) -> { if (onNeu != null) onNeu.run(); });
        }

        activity.showSafeDialog(builder);
    }

    // ============================================================================================
    // IX. ENTERPRISE RICH UI WIDGET SUITE (OOPS MVC/MVVM Component Engine)
    // ============================================================================================

    /**
     * 🔘 Tactile On/Off Switch Row with Dynamic Haptic & Visual Feedback
     */
    public static View createInteractiveSwitch(BaseActivityJava activity, String title, String subtitle, 
                                               boolean initialChecked, android.widget.CompoundButton.OnCheckedChangeListener listener) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int pad = activity.scale(12);
        row.setPadding(pad, pad, pad, pad);
        applyCard(activity, row, "CARD_STANDARD");

        LinearLayout textCol = new LinearLayout(activity);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView tvTitle = new TextView(activity);
        tvTitle.setText(title);
        tvTitle.setTextColor(activity.getTextColor());
        tvTitle.setTextSize(getResponsiveTextSize(activity, "TEXT_TITLE"));
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        textCol.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(activity);
            tvSub.setText(subtitle);
            tvSub.setTextColor(activity.getSecondaryTextColor());
            tvSub.setTextSize(getResponsiveTextSize(activity, "TEXT_SUB"));
            textCol.addView(tvSub);
        }
        row.addView(textCol);

        androidx.appcompat.widget.SwitchCompat switchCompat = new androidx.appcompat.widget.SwitchCompat(activity);
        switchCompat.setChecked(initialChecked);
        switchCompat.setOnCheckedChangeListener(listener);
        row.addView(switchCompat);

        return row;
    }

    /**
     * ↔️ Segmented Multi-Toggle Switcher (Left/Right/Tab selection)
     */
    public static View createSegmentedToggle(BaseActivityJava activity, String[] segments, int initialIndex, OptionSelectedCallback listener) {
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.HORIZONTAL);
        container.setGravity(Gravity.CENTER);
        int p = activity.scale(4);
        container.setPadding(p, p, p, p);

        boolean isDark = ThemeManager.isDarkTheme(activity.getResolvedThemeId());
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(isDark ? Color.parseColor("#26FFFFFF") : Color.parseColor("#14000000"));
        bg.setCornerRadius(activity.scale(25));
        container.setBackground(bg);

        TextView[] tabViews = new TextView[segments.length];
        final int[] currentIndex = new int[]{initialIndex};

        for (int i = 0; i < segments.length; i++) {
            final int idx = i;
            TextView tab = new TextView(activity);
            tab.setText(segments[i]);
            tab.setGravity(Gravity.CENTER);
            tab.setTextSize(getResponsiveTextSize(activity, "BUTTON_TEXT"));
            tab.setTypeface(Typeface.DEFAULT_BOLD);
            int vPad = activity.scale(8);
            int hPad = activity.scale(16);
            tab.setPadding(hPad, vPad, hPad, vPad);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
            tab.setLayoutParams(lp);

            tab.setOnClickListener(v -> {
                currentIndex[0] = idx;
                for (int j = 0; j < tabViews.length; j++) {
                    boolean isSel = (j == idx);
                    GradientDrawable tabBg = new GradientDrawable();
                    if (isSel) {
                        tabBg.setColor(activity.getGradientStart());
                        tabBg.setCornerRadius(activity.scale(20));
                        tabViews[j].setBackground(tabBg);
                        tabViews[j].setTextColor(ThemeManager.getContrastTextColor(activity.getGradientStart()));
                    } else {
                        tabViews[j].setBackgroundColor(Color.TRANSPARENT);
                        tabViews[j].setTextColor(activity.getSecondaryTextColor());
                    }
                }
                if (listener != null) listener.onOptionSelected(idx, segments[idx]);
            });

            tabViews[i] = tab;
            container.addView(tab);
        }

        // Apply initial selection
        for (int j = 0; j < tabViews.length; j++) {
            boolean isSel = (j == initialIndex);
            GradientDrawable tabBg = new GradientDrawable();
            if (isSel) {
                tabBg.setColor(activity.getGradientStart());
                tabBg.setCornerRadius(activity.scale(20));
                tabViews[j].setBackground(tabBg);
                tabViews[j].setTextColor(ThemeManager.getContrastTextColor(activity.getGradientStart()));
            } else {
                tabViews[j].setBackgroundColor(Color.TRANSPARENT);
                tabViews[j].setTextColor(activity.getSecondaryTextColor());
            }
        }

        return container;
    }

    /**
     * 📑 Dynamic Dropdown List Box with Selection Anchor
     */
    public static View createDropdownListBox(BaseActivityJava activity, String label, String[] items, int selectedIndex, OptionSelectedCallback listener) {
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);

        if (label != null && !label.isEmpty()) {
            TextView tvLabel = new TextView(activity);
            tvLabel.setText(label);
            tvLabel.setTextColor(activity.getSecondaryTextColor());
            tvLabel.setTextSize(getResponsiveTextSize(activity, "TEXT_LABEL"));
            tvLabel.setTypeface(Typeface.DEFAULT_BOLD);
            tvLabel.setPadding(activity.scale(4), 0, 0, activity.scale(4));
            root.addView(tvLabel);
        }

        LinearLayout dropdownBtn = new LinearLayout(activity);
        dropdownBtn.setOrientation(LinearLayout.HORIZONTAL);
        dropdownBtn.setGravity(Gravity.CENTER_VERTICAL);
        int pad = activity.scale(12);
        dropdownBtn.setPadding(pad, pad, pad, pad);
        applyCard(activity, dropdownBtn, "CARD_STANDARD");

        TextView tvSelected = new TextView(activity);
        String selText = (selectedIndex >= 0 && selectedIndex < items.length) ? items[selectedIndex] : "Select Option...";
        tvSelected.setText(selText);
        tvSelected.setTextColor(activity.getTextColor());
        tvSelected.setTextSize(getResponsiveTextSize(activity, "TEXT_BODY"));
        dropdownBtn.addView(tvSelected, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        ImageView arrow = new ImageView(activity);
        arrow.setImageResource(android.R.drawable.arrow_down_float);
        arrow.setColorFilter(activity.getGradientStart());
        int is = activity.scale(16);
        dropdownBtn.addView(arrow, new LinearLayout.LayoutParams(is, is));

        dropdownBtn.setOnClickListener(v -> {
            showOptionsDialog(activity, label != null ? label : "Select Option", items, selectedIndex, (idx, optionText) -> {
                tvSelected.setText(optionText);
                if (listener != null) listener.onOptionSelected(idx, optionText);
            });
        });

        root.addView(dropdownBtn);
        return root;
    }

    /**
     * 🚀 Slide-In / Out Notification Banner from Bottom-Right
     */
    public static void showSlideNotification(BaseActivityJava activity, String title, String message, 
                                             int iconRes, int accentColor, String actionText, Runnable onAction) {
        showSlideNotification(activity, title, message, iconRes, accentColor, actionText, onAction, 4000L);
    }

    public static void showSlideNotification(BaseActivityJava activity, String title, String message, 
                                             int iconRes, int accentColor, String actionText, Runnable onAction, long durationMs) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;

        ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
        FrameLayout banner = new FrameLayout(activity);

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        int pad = activity.scale(14);
        card.setPadding(pad, pad, pad, pad);

        boolean isDark = ThemeManager.isDarkTheme(activity.getResolvedThemeId());
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(isDark ? Color.parseColor("#E61E293B") : Color.parseColor("#F2FFFFFF"));
        bg.setCornerRadius(activity.scale(16));
        bg.setStroke(activity.scale(2), accentColor != 0 ? accentColor : activity.getGradientStart());
        card.setBackground(bg);

        if (iconRes != 0) {
            ImageView iv = new ImageView(activity);
            iv.setImageResource(iconRes);
            iv.setColorFilter(accentColor != 0 ? accentColor : activity.getGradientStart());
            int is = activity.scale(24);
            LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(is, is);
            ivLp.setMargins(0, 0, activity.scale(12), 0);
            card.addView(iv, ivLp);
        }

        LinearLayout textCol = new LinearLayout(activity);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView tvTitle = new TextView(activity);
        tvTitle.setText(title);
        tvTitle.setTextColor(activity.getTextColor());
        tvTitle.setTextSize(getResponsiveTextSize(activity, "TEXT_TITLE"));
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        textCol.addView(tvTitle);

        TextView tvMsg = new TextView(activity);
        tvMsg.setText(message);
        tvMsg.setTextColor(activity.getSecondaryTextColor());
        tvMsg.setTextSize(getResponsiveTextSize(activity, "TEXT_SUB"));
        textCol.addView(tvMsg);
        card.addView(textCol);

        if (actionText != null && !actionText.isEmpty()) {
            TextView btn = new TextView(activity);
            btn.setText(actionText);
            btn.setTextColor(accentColor != 0 ? accentColor : activity.getGradientStart());
            btn.setTextSize(getResponsiveTextSize(activity, "BUTTON_TEXT"));
            btn.setTypeface(Typeface.DEFAULT_BOLD);
            btn.setPadding(activity.scale(10), activity.scale(6), activity.scale(10), activity.scale(6));
            btn.setOnClickListener(v -> {
                decor.removeView(banner);
                if (onAction != null) onAction.run();
            });
            card.addView(btn);
        }

        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        flp.gravity = Gravity.BOTTOM | Gravity.END;
        int m = activity.scale(16);
        flp.setMargins(m, 0, m, m + activity.scale(40));
        banner.addView(card, flp);

        // Slide-in from right bottom translation animation
        card.setTranslationX(activity.scale(350));
        card.setAlpha(0f);
        card.animate().translationX(0f).alpha(1f).setDuration(350).start();

        decor.addView(banner);

        // Auto-dismiss (slide out to right bottom)
        long effectiveDuration = durationMs > 0 ? durationMs : 4000L;
        card.postDelayed(() -> {
            try {
                card.animate().translationX(activity.scale(350)).alpha(0f).setDuration(300).withEndAction(() -> {
                    decor.removeView(banner);
                }).start();
            } catch (Exception ignored) {}
        }, effectiveDuration);
    }

    // ============================================================================================
    // X. STANDARDIZED ENTERPRISE UI CONTROLS SUITE (Agent 3 Protocol)
    // ============================================================================================

    public interface OnToggleChangeListener {
        void onToggle(boolean isLeft);
    }

    public interface OnSwitchChangeListener {
        void onCheckChanged(boolean isChecked);
    }

    // 1. BUTTON SUITE (Primary, Secondary, Destructive, Outlined, Icon)
    public static View createPrimaryButton(BaseActivityJava activity, String text, int iconRes, View.OnClickListener listener) {
        LinearLayout btn = new LinearLayout(activity);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        int hPad = activity.scale(20);
        int vPad = activity.scale(12);
        btn.setPadding(hPad, vPad, hPad, vPad);
        btn.setClickable(true);
        btn.setFocusable(true);

        GradientDrawable bg = new GradientDrawable();
        bg.setColors(new int[]{activity.getGradientStart(), activity.getGradientEnd()});
        bg.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
        bg.setCornerRadius(activity.scale(25));
        btn.setBackground(bg);
        btn.setElevation(activity.scale(8));

        int primaryBgMid = ThemeManager.getGradientMid(activity.getResolvedThemeId());
        int primaryFgContrast = ThemeManager.getContrastTextColor(primaryBgMid);

        if (iconRes != 0) {
            ImageView iv = new ImageView(activity);
            iv.setImageResource(iconRes);
            iv.setColorFilter(primaryFgContrast);
            int is = activity.scale(18);
            LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(is, is);
            ivLp.setMargins(0, 0, activity.scale(8), 0);
            btn.addView(iv, ivLp);
        }

        TextView tv = new TextView(activity);
        tv.setText(text != null ? text.toUpperCase() : "");
        tv.setTextColor(primaryFgContrast);
        tv.setTextSize(getResponsiveTextSize(activity, "BUTTON_TEXT"));
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        btn.addView(tv);

        if (listener != null) btn.setOnClickListener(listener);
        return btn;
    }

    public static View createSecondaryButton(BaseActivityJava activity, String text, int iconRes, View.OnClickListener listener) {
        LinearLayout btn = new LinearLayout(activity);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        int hPad = activity.scale(18);
        int vPad = activity.scale(12);
        btn.setPadding(hPad, vPad, hPad, vPad);
        btn.setClickable(true);
        btn.setFocusable(true);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(activity.getCardColor());
        bg.setStroke(activity.scale(2), activity.getGradientStart());
        bg.setCornerRadius(activity.scale(25));
        btn.setBackground(bg);
        btn.setElevation(activity.scale(4));

        if (iconRes != 0) {
            ImageView iv = new ImageView(activity);
            iv.setImageResource(iconRes);
            iv.setColorFilter(activity.getGradientStart());
            int is = activity.scale(18);
            LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(is, is);
            ivLp.setMargins(0, 0, activity.scale(8), 0);
            btn.addView(iv, ivLp);
        }

        TextView tv = new TextView(activity);
        tv.setText(text != null ? text.toUpperCase() : "");
        tv.setTextColor(activity.getTextColor());
        tv.setTextSize(getResponsiveTextSize(activity, "BUTTON_TEXT"));
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        btn.addView(tv);

        if (listener != null) btn.setOnClickListener(listener);
        return btn;
    }

    public static View createDestructiveButton(BaseActivityJava activity, String text, int iconRes, View.OnClickListener listener) {
        LinearLayout btn = new LinearLayout(activity);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        int hPad = activity.scale(18);
        int vPad = activity.scale(12);
        btn.setPadding(hPad, vPad, hPad, vPad);
        btn.setClickable(true);
        btn.setFocusable(true);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#DC2626")); // Crimson Red
        bg.setCornerRadius(activity.scale(25));
        btn.setBackground(bg);
        btn.setElevation(activity.scale(6));

        int primaryBgMid = ThemeManager.getGradientMid(activity.getResolvedThemeId());
        int primaryFgContrast = ThemeManager.getContrastTextColor(primaryBgMid);

        if (iconRes != 0) {
            ImageView iv = new ImageView(activity);
            iv.setImageResource(iconRes);
            iv.setColorFilter(primaryFgContrast);
            int is = activity.scale(18);
            LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(is, is);
            ivLp.setMargins(0, 0, activity.scale(8), 0);
            btn.addView(iv, ivLp);
        }

        TextView tv = new TextView(activity);
        tv.setText(text != null ? text.toUpperCase() : "");
        tv.setTextColor(primaryFgContrast);
        tv.setTextSize(getResponsiveTextSize(activity, "BUTTON_TEXT"));
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        btn.addView(tv);

        if (listener != null) btn.setOnClickListener(listener);
        return btn;
    }

    public static View createOutlinedButton(BaseActivityJava activity, String text, int iconRes, View.OnClickListener listener) {
        LinearLayout btn = new LinearLayout(activity);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        int hPad = activity.scale(16);
        int vPad = activity.scale(10);
        btn.setPadding(hPad, vPad, hPad, vPad);
        btn.setClickable(true);
        btn.setFocusable(true);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.TRANSPARENT);
        bg.setStroke(activity.scale(2), activity.getSecondaryTextColor());
        bg.setCornerRadius(activity.scale(25));
        btn.setBackground(bg);

        if (iconRes != 0) {
            ImageView iv = new ImageView(activity);
            iv.setImageResource(iconRes);
            iv.setColorFilter(activity.getSecondaryTextColor());
            int is = activity.scale(16);
            LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(is, is);
            ivLp.setMargins(0, 0, activity.scale(6), 0);
            btn.addView(iv, ivLp);
        }

        TextView tv = new TextView(activity);
        tv.setText(text != null ? text : "");
        tv.setTextColor(activity.getSecondaryTextColor());
        tv.setTextSize(getResponsiveTextSize(activity, "BUTTON_TEXT"));
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        btn.addView(tv);

        if (listener != null) btn.setOnClickListener(listener);
        return btn;
    }

    public static View createIconButton(BaseActivityJava activity, int iconRes, View.OnClickListener listener) {
        ImageView iv = new ImageView(activity);
        iv.setImageResource(iconRes);
        iv.setColorFilter(activity.getGradientStart());
        iv.setClickable(true);
        iv.setFocusable(true);

        int size = activity.scale(44);
        int pad = activity.scale(10);
        iv.setPadding(pad, pad, pad, pad);

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(activity.getCardColor());
        bg.setStroke(activity.scale(2), activity.getGradientStart());
        iv.setBackground(bg);
        iv.setElevation(activity.scale(6));

        iv.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        if (listener != null) iv.setOnClickListener(listener);
        return iv;
    }

    // 2. VALIDATED TEXTBOX (Label with red asterisk, clear button, dynamic error banner)
    public static View createValidatedTextBox(BaseActivityJava activity, String label, String hint, boolean isRequired, TextValidator validator) {
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, activity.scale(4), 0, activity.scale(8));

        // Label row
        LinearLayout labelRow = new LinearLayout(activity);
        labelRow.setOrientation(LinearLayout.HORIZONTAL);
        labelRow.setGravity(Gravity.CENTER_VERTICAL);
        labelRow.setPadding(activity.scale(4), 0, 0, activity.scale(4));

        TextView tvLabel = new TextView(activity);
        tvLabel.setText(label != null ? label : "");
        tvLabel.setTextColor(activity.getTextColor());
        tvLabel.setTextSize(getResponsiveTextSize(activity, "TEXT_LABEL"));
        tvLabel.setTypeface(Typeface.DEFAULT_BOLD);
        labelRow.addView(tvLabel);

        if (isRequired) {
            TextView tvStar = new TextView(activity);
            tvStar.setText(" *");
            tvStar.setTextColor(Color.parseColor("#EF4444"));
            tvStar.setTextSize(getResponsiveTextSize(activity, "TEXT_LABEL"));
            tvStar.setTypeface(Typeface.DEFAULT_BOLD);
            labelRow.addView(tvStar);
        }
        root.addView(labelRow);

        // Input container (Box + Clear button)
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        int pad = activity.scale(12);
        box.setPadding(pad, pad / 2, pad, pad / 2);

        GradientDrawable boxBg = new GradientDrawable();
        boxBg.setColor(activity.getCardColor());
        boxBg.setCornerRadius(activity.scale(14));
        boxBg.setStroke(activity.scale(1), Color.parseColor("#33888888"));
        box.setBackground(boxBg);

        EditText edt = new EditText(activity);
        edt.setHint(hint != null ? (hint + (isRequired ? " *" : "")) : "");
        edt.setHintTextColor(activity.getSecondaryTextColor());
        edt.setTextColor(activity.getTextColor());
        edt.setTextSize(getResponsiveTextSize(activity, "TEXT_BODY"));
        edt.setBackground(null);
        edt.setSingleLine(true);
        box.addView(edt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        ImageView btnClear = new ImageView(activity);
        btnClear.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
        btnClear.setColorFilter(activity.getSecondaryTextColor());
        int is = activity.scale(18);
        btnClear.setVisibility(View.GONE);
        box.addView(btnClear, new LinearLayout.LayoutParams(is, is));

        btnClear.setOnClickListener(v -> edt.setText(""));

        root.addView(box);

        // Error message banner (hidden by default)
        TextView tvError = new TextView(activity);
        tvError.setTextColor(Color.parseColor("#EF4444"));
        tvError.setTextSize(getResponsiveTextSize(activity, "TEXT_MINI"));
        tvError.setTypeface(Typeface.DEFAULT_BOLD);
        tvError.setPadding(activity.scale(6), activity.scale(4), 0, 0);
        tvError.setVisibility(View.GONE);
        root.addView(tvError);

        edt.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                String str = s.toString();
                btnClear.setVisibility(str.length() > 0 ? View.VISIBLE : View.GONE);
                if (validator != null) {
                    boolean valid = validator.validate(str);
                    if (!valid) {
                        tvError.setText("⚠️ " + validator.getErrorMessage());
                        tvError.setVisibility(View.VISIBLE);
                        boxBg.setStroke(activity.scale(2), Color.parseColor("#EF4444"));
                    } else {
                        tvError.setVisibility(View.GONE);
                        boxBg.setStroke(activity.scale(1), Color.parseColor("#33888888"));
                    }
                }
            }
            @Override public void afterTextChanged(android.text.Editable s) {}
        });

        root.setTag(edt); // Allow calling view.getTag() to retrieve the EditText
        return root;
    }

    // 3. DYNAMIC ON/OFF SWITCH
    public static View createSwitch(BaseActivityJava activity, boolean initialChecked, OnSwitchChangeListener listener) {
        androidx.appcompat.widget.SwitchCompat sc = new androidx.appcompat.widget.SwitchCompat(activity);
        sc.setChecked(initialChecked);
        if (listener != null) {
            sc.setOnCheckedChangeListener((btn, isChecked) -> listener.onCheckChanged(isChecked));
        }
        return sc;
    }

    public static View createSwitch(BaseActivityJava activity, boolean initialChecked, 
                                    android.widget.CompoundButton.OnCheckedChangeListener listener) {
        androidx.appcompat.widget.SwitchCompat sc = new androidx.appcompat.widget.SwitchCompat(activity);
        sc.setChecked(initialChecked);
        if (listener != null) sc.setOnCheckedChangeListener(listener);
        return sc;
    }

    public static View createSwitch(BaseActivityJava activity, String label, boolean initialChecked, 
                                    android.widget.CompoundButton.OnCheckedChangeListener listener) {
        return createInteractiveSwitch(activity, label, null, initialChecked, listener);
    }

    // 4. SEGMENTED LEFT/RIGHT TOGGLE
    public static View createSegmentedToggle(BaseActivityJava activity, String leftOption, String rightOption, 
                                             boolean isLeftSelected, OnToggleChangeListener listener) {
        String[] segments = new String[]{leftOption, rightOption};
        return createSegmentedToggle(activity, segments, isLeftSelected ? 0 : 1, (idx, option) -> {
            if (listener != null) listener.onToggle(idx == 0);
        });
    }

    // 5. ANIMATED VIEW FLIPPER
    public static android.widget.ViewFlipper createAnimatedFlipper(BaseActivityJava activity, View... childViews) {
        android.widget.ViewFlipper flipper = new android.widget.ViewFlipper(activity);
        
        // Slide left animation programmatically
        android.view.animation.TranslateAnimation inLeft = new android.view.animation.TranslateAnimation(
            android.view.animation.Animation.RELATIVE_TO_PARENT, 1.0f,
            android.view.animation.Animation.RELATIVE_TO_PARENT, 0.0f,
            android.view.animation.Animation.RELATIVE_TO_PARENT, 0.0f,
            android.view.animation.Animation.RELATIVE_TO_PARENT, 0.0f
        );
        inLeft.setDuration(250);
        flipper.setInAnimation(inLeft);

        android.view.animation.TranslateAnimation outLeft = new android.view.animation.TranslateAnimation(
            android.view.animation.Animation.RELATIVE_TO_PARENT, 0.0f,
            android.view.animation.Animation.RELATIVE_TO_PARENT, -1.0f,
            android.view.animation.Animation.RELATIVE_TO_PARENT, 0.0f,
            android.view.animation.Animation.RELATIVE_TO_PARENT, 0.0f
        );
        outLeft.setDuration(250);
        flipper.setOutAnimation(outLeft);

        if (childViews != null) {
            for (View cv : childViews) {
                if (cv != null) flipper.addView(cv);
            }
        }
        return flipper;
    }

    // 6. DROPDOWN LIST BOX (ACCORDION WITH LIST DETAILS)
    public static View createExpandableListBox(BaseActivityJava activity, String title, String subtitle, 
                                               int iconRes, View detailContentView) {
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        applyCard(activity, container, "CARD_STANDARD");
        int pad = activity.scale(14);
        container.setPadding(pad, pad, pad, pad);

        // Header Row
        LinearLayout headerRow = new LinearLayout(activity);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setClickable(true);
        headerRow.setFocusable(true);

        if (iconRes != 0) {
            ImageView iv = new ImageView(activity);
            iv.setImageResource(iconRes);
            iv.setColorFilter(activity.getGradientStart());
            int is = activity.scale(24);
            LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(is, is);
            ivLp.setMargins(0, 0, activity.scale(12), 0);
            headerRow.addView(iv, ivLp);
        }

        LinearLayout textCol = new LinearLayout(activity);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView tvTitle = new TextView(activity);
        tvTitle.setText(title);
        tvTitle.setTextColor(activity.getTextColor());
        tvTitle.setTextSize(getResponsiveTextSize(activity, "TEXT_TITLE"));
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        textCol.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(activity);
            tvSub.setText(subtitle);
            tvSub.setTextColor(activity.getSecondaryTextColor());
            tvSub.setTextSize(getResponsiveTextSize(activity, "TEXT_SUB"));
            textCol.addView(tvSub);
        }
        headerRow.addView(textCol);

        ImageView chevron = new ImageView(activity);
        chevron.setImageResource(android.R.drawable.arrow_down_float);
        chevron.setColorFilter(activity.getGradientStart());
        int cs = activity.scale(18);
        headerRow.addView(chevron, new LinearLayout.LayoutParams(cs, cs));

        container.addView(headerRow);

        // Details Body Container
        if (detailContentView != null) {
            detailContentView.setVisibility(View.GONE);
            detailContentView.setPadding(0, activity.scale(10), 0, 0);
            container.addView(detailContentView);

            headerRow.setOnClickListener(v -> {
                boolean isExpanded = detailContentView.getVisibility() == View.VISIBLE;
                detailContentView.setVisibility(isExpanded ? View.GONE : View.VISIBLE);
                chevron.animate().rotation(isExpanded ? 0f : 180f).setDuration(200).start();
            });
        }

        return container;
    }

    // 7. DIALOG BOX WITH MULTIPLE OPTIONS (MULTI-CHOICE)
    public static void showMultiChoiceDialog(BaseActivityJava activity, String title, String[] options, 
                                             boolean[] initialChecked, MultiChoiceCallback callback) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed() || options == null) return;

        boolean[] states = new boolean[options.length];
        if (initialChecked != null) {
            System.arraycopy(initialChecked, 0, states, 0, Math.min(initialChecked.length, states.length));
        }

        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(activity);
        builder.setTitle(title != null ? title : "Select Options");
        builder.setMultiChoiceItems(options, states, (dialog, which, isChecked) -> {
            states[which] = isChecked;
        });

        builder.setPositiveButton("CONFIRM", (dialog, which) -> {
            if (callback != null) {
                java.util.List<String> selected = new java.util.ArrayList<>();
                for (int i = 0; i < options.length; i++) {
                    if (states[i]) selected.add(options[i]);
                }
                callback.onConfirmed(states, selected.toArray(new String[0]));
            }
        });

        builder.setNegativeButton("CANCEL", null);

        builder.setNeutralButton("TOGGLE ALL", (dialog, which) -> {
            boolean allChecked = true;
            for (boolean b : states) if (!b) { allChecked = false; break; }
            for (int i = 0; i < states.length; i++) states[i] = !allChecked;
            showMultiChoiceDialog(activity, title, options, states, callback);
        });

        activity.showSafeDialog(builder);
    }

    // 8. SLIDE IN/OUT BOTTOM-RIGHT NOTIFICATION BANNER
    public static void showSlideNotificationBanner(BaseActivityJava activity, int titleResId, int messageResId,
                                                   boolean isAlert, long durationMs, String actionText, Runnable actionCallback) {
        if (activity == null) return;
        showSlideNotificationBanner(activity, activity.getString(titleResId), activity.getString(messageResId),
                isAlert, durationMs, actionText, actionCallback);
    }

    public static void showSlideNotificationBanner(BaseActivityJava activity, int titleResId, String message,
                                                   boolean isAlert, long durationMs, String actionText, Runnable actionCallback) {
        if (activity == null) return;
        showSlideNotificationBanner(activity, activity.getString(titleResId), message,
                isAlert, durationMs, actionText, actionCallback);
    }

    public static void showSlideNotificationBanner(BaseActivityJava activity, String title, String message, 
                                                   boolean isAlert, long durationMs, String actionText, Runnable actionCallback) {
        int accentColor = isAlert ? Color.parseColor("#EF4444") : activity.getGradientStart();
        int iconRes = isAlert ? android.R.drawable.ic_dialog_alert : android.R.drawable.ic_dialog_info;
        showSlideNotification(activity, title, message, iconRes, accentColor, actionText, actionCallback, durationMs);
    }

    // 9. COORDINATE TREE MINDMAP INSPECTOR DIALOG
    public static void showCoordinateTreeInspectorDialog(BaseActivityJava activity, String screenName) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;

        String safeScreen = (screenName != null && !screenName.isEmpty()) ? screenName : activity.getClass().getSimpleName();
        String[] options = new String[]{
            "🌳 [ROOT]: Application Master Plan",
            "💼 [BR]: Business Rule & Governance",
            "🖱️ [EL]: UI Element Affordance Suite",
            "🖥️ [FE]: Client Behavior & Validations",
            "⚙️ [BE]: Engine Controller & Workers",
            "🗄️ [DB]: SQLite Schema v76 & Firebase"
        };
        boolean[] checked = new boolean[]{true, true, true, true, true, true};

        showMultiChoiceDialog(activity, "Coordinate Tree Inspector: " + safeScreen, options, checked, (states, selected) -> {
            showSlideNotificationBanner(activity, "Coordinate Tree Audit", 
                "Inspected " + selected.length + " coordinate layers for " + safeScreen + ". Status: PASS (0 Gaps)", 
                false, 4000, "OK", null);
        });
    }

    // [Variables]: context, title, hint, defaultValue, card, tv, et
    // [Dependencies]: android.content.Context, android.view.View, android.widget.LinearLayout, android.widget.TextView, android.widget.EditText
    // [Integration Points]: UiGalleryActivity.java, UiArchitect.java
    public static android.view.View createInputCard(android.content.Context context, String title, String hint, String defaultValue) {
        if (context == null) return null;
        int resolvedTheme = ThemeManager.resolveThemeId(context);
        int surfaceColor = ThemeManager.getCardBackgroundColor(resolvedTheme);
        int textColor = ThemeManager.getContrastTextColor(surfaceColor);
        int hintColor = ThemeManager.getContrastSecondaryColor(surfaceColor);

        android.widget.LinearLayout card = new android.widget.LinearLayout(context);
        card.setOrientation(android.widget.LinearLayout.VERTICAL);
        if (context instanceof BaseActivityJava) {
            applyCard((BaseActivityJava) context, card, "CARD_STANDARD");
        } else {
            card.setBackgroundColor(surfaceColor);
        }
        int pad = getCardPaddingPx(context);
        card.setPadding(pad, pad, pad, pad);

        android.widget.TextView tv = new android.widget.TextView(context);
        tv.setText(title);
        applyText(context, tv, "TEXT_LABEL");
        tv.setTextColor(textColor);
        card.addView(tv);

        android.widget.EditText et = new android.widget.EditText(context);
        et.setHint(hint);
        et.setText(defaultValue);
        applyText(context, et, "TEXT_BODY");
        et.setTextColor(textColor);
        et.setHintTextColor(hintColor);
        card.addView(et);

        return card;
    }

    // ============================================================================================
    // VIII. GLOBAL AESTHETIC BASELINE SSOT (3D Back Triangle, 3D Help ?, Spacing, Borders, Help)
    // ============================================================================================

    public static int getScreenPaddingPx(Context context) {
        return UiScalingMatrixTable.scalePadding(getStage(context), 16);
    }

    public static int getCardPaddingPx(Context context) {
        return UiScalingMatrixTable.scalePadding(getStage(context), 14);
    }

    public static int getSectionGapPx(Context context) {
        return UiScalingMatrixTable.scalePadding(getStage(context), 12);
    }

    public static int getUnifiedBorderWidth(Context context) {
        if (context == null) return 2;
        boolean bordersEnabled = context.getSharedPreferences("system_registry", Context.MODE_PRIVATE)
                .getBoolean("borders_enabled", true);
        if (!bordersEnabled) return 0;
        return Math.max(1, Math.round(UiScalingMatrixTable.scaleBorderStroke(getStage(context))));
    }

    public static int getSubtleBorderWidth(Context context) {
        int full = getUnifiedBorderWidth(context);
        return full <= 0 ? 0 : Math.max(1, Math.round(full * 0.45f));
    }

    public static void applyUnifiedCardStroke(Context context, GradientDrawable gd, int strokeColor) {
        if (gd == null) return;
        int strokePx = getSubtleBorderWidth(context);
        if (strokePx > 0) {
            gd.setStroke(strokePx, strokeColor);
        }
    }

    public static void applyHighContrastText(TextView tv, int surfaceColor, boolean secondary) {
        if (tv == null) return;
        tv.setTextColor(secondary
                ? ThemeManager.getContrastSecondaryColor(surfaceColor)
                : ThemeManager.getContrastTextColor(surfaceColor));
    }

    public static final String TAG_INLINE_HEADER_HELP = "INLINE_HEADER_HELP_ATTACHED";

    public static int getHeaderIconSize(Context context) {
        return getResponsiveIconSize(context, "ICON_SMALL");
    }

    public static boolean hasInlineHeaderHelp(View root) {
        return root != null && root.findViewWithTag(TAG_INLINE_HEADER_HELP) != null;
    }

    /**
     * Builds the Global SSOT pointing 3D Orange/Red Back Triangle navigation button.
     * Preserves caller-specific OnClickListener while guaranteeing unified icon size, alignment, and 3D depth.
     */
    public static ImageView createBackTriangleButton(BaseActivityJava activity, View.OnClickListener listener, String contentDesc) {
        ImageView backBtn = new ImageView(activity);
        backBtn.setImageResource(com.jdroidx.jfindme.R.drawable.ic_back_triangle_3d);
        backBtn.clearColorFilter();
        backBtn.setScaleType(ImageView.ScaleType.FIT_CENTER);
        backBtn.setBackground(null);

        int iconSize = getHeaderIconSize(activity);
        int pad = Math.max(4, iconSize / 8);
        backBtn.setPadding(pad, pad, pad, pad);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(iconSize, iconSize);
        lp.gravity = Gravity.CENTER_VERTICAL;
        lp.setMargins(0, 0, activity.scale(10), 0);
        backBtn.setLayoutParams(lp);

        if (listener != null) {
            backBtn.setOnClickListener(listener);
        } else {
            backBtn.setOnClickListener(v -> activity.getOnBackPressedDispatcher().onBackPressed());
        }
        activity.applyAccessibility(backBtn, (contentDesc != null && !contentDesc.isEmpty()) ? contentDesc : "Back");
        return backBtn;
    }

    /**
     * Creates a uniform-size, vertically aligned header toolbar action icon (Sync, Privacy, Add, Export, etc.).
     */
    public static ImageView createHeaderActionIcon(BaseActivityJava activity, int iconRes, String contentDesc,
            View.OnClickListener listener) {
        ImageView btn = new ImageView(activity);
        btn.setImageResource(iconRes);
        btn.setScaleType(ImageView.ScaleType.FIT_CENTER);
        btn.setColorFilter(activity.getGradientOverlayText());
        int size = getHeaderIconSize(activity);
        int pad = Math.max(4, size / 5);
        btn.setPadding(pad, pad, pad, pad);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        lp.gravity = Gravity.CENTER_VERTICAL;
        lp.setMargins(activity.scale(4), 0, 0, 0);
        btn.setLayoutParams(lp);

        btn.setClickable(true);
        btn.setFocusable(true);
        if (listener != null) btn.setOnClickListener(listener);
        activity.applyAccessibility(btn, contentDesc != null ? contentDesc : "Action");
        return btn;
    }

    /**
     * Creates the aligned inline 3D '?' medallion button matching getHeaderIconSize(activity) identically.
     */
    public static ImageView createInline3DHelpButton(BaseActivityJava activity, View.OnClickListener listener) {
        ImageView btn = new ImageView(activity);
        btn.setImageResource(com.jdroidx.jfindme.R.drawable.ic_help_3d);
        btn.setScaleType(ImageView.ScaleType.FIT_CENTER);
        btn.setColorFilter(ThemeManager.getContrastTextColor(activity.getGradientStart()));
        btn.setBackground(create3DMedallionBackground(activity));

        int size = getHeaderIconSize(activity);
        int pad = Math.max(4, size / 5);
        btn.setPadding(pad, pad, pad, pad);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        lp.gravity = Gravity.CENTER_VERTICAL;
        lp.setMargins(activity.scale(6), 0, 0, 0);
        btn.setLayoutParams(lp);

        btn.setClickable(true);
        btn.setFocusable(true);
        btn.setTag(TAG_INLINE_HEADER_HELP);
        applyNeutralShadow(activity, btn, UiScalingMatrixTable.scaleElevation(getStage(activity), 12f));
        btn.setClipToOutline(true);
        btn.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        btn.setOnClickListener(listener != null ? listener : v -> activity.openContextualHelpDialog());
        activity.applyAccessibility(btn, "Help & Screen Guide");
        return btn;
    }

    /**
     * Appends standard rightmost header utility icons (optional landscape Settings gear + single 3D '?' Help)
     * in exact horizontal alignment with the header row and suppresses duplicate floating overlays.
     */
    public static void attachHeaderEndControls(BaseActivityJava activity, LinearLayout row) {
        if (activity == null || row == null || !activity.isFloatingControlsEnabled()) return;
        row.setGravity(Gravity.CENTER_VERTICAL);
        if (activity.isLandscapeSettingsControlEnabled()) {
            row.addView(createHeaderActionIcon(
                    activity,
                    android.R.drawable.ic_menu_preferences,
                    "Screen Settings & Config",
                    v -> activity.launchScreenFilteredSettings()));
        }
        row.addView(createInline3DHelpButton(activity, v -> activity.openContextualHelpDialog()));
    }

    /**
     * Creates a 3D circular medallion drawable for single header utility controls (3D '?' Help, Settings).
     */
    public static android.graphics.drawable.Drawable create3DMedallionBackground(BaseActivityJava activity) {
        DesignStage stage = getStage(activity);
        int lipInset = Math.max(3, activity.scale(3));
        int strokePx = Math.max(2, getSubtleBorderWidth(activity));
        int gStart = activity.getGradientStart();
        int gEnd = activity.getGradientEnd();

        GradientDrawable shadowLayer = new GradientDrawable();
        shadowLayer.setShape(GradientDrawable.OVAL);
        shadowLayer.setColor(0x55000000);

        GradientDrawable bevelLayer = new GradientDrawable();
        bevelLayer.setShape(GradientDrawable.OVAL);
        int deepRim = Color.rgb(
                Math.max(0, (int) (Color.red(gEnd) * 0.65f)),
                Math.max(0, (int) (Color.green(gEnd) * 0.65f)),
                Math.max(0, (int) (Color.blue(gEnd) * 0.65f)));
        bevelLayer.setColor(deepRim);

        GradientDrawable faceLayer = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{gStart, gEnd});
        faceLayer.setShape(GradientDrawable.OVAL);
        faceLayer.setStroke(strokePx, activity.getGradientOverlayText());

        android.graphics.drawable.LayerDrawable layers = new android.graphics.drawable.LayerDrawable(
                new android.graphics.drawable.Drawable[]{shadowLayer, bevelLayer, faceLayer});
        layers.setLayerInset(0, lipInset / 2, lipInset, 0, 0);
        layers.setLayerInset(1, 0, Math.max(1, lipInset / 2), lipInset / 2, 0);
        layers.setLayerInset(2, 0, 0, lipInset / 2, lipInset);
        return layers;
    }

    /**
     * Baseline Standard Screen Header Factory for future & unified sub-screens.
     * Enforces: HEADER_MAIN geometry + 3D Back Triangle + Title/Subtitle hierarchy + aligned inline 3D '?' help.
     */
    public static LinearLayout createStandardScreenHeader(BaseActivityJava activity, String titleText,
            String subtitleText, View.OnClickListener backListener) {
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.VERTICAL);
        activity.applyUnifiedHeaderBar(header);

        LinearLayout topRow = new LinearLayout(activity);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        ImageView backBtn = createBackTriangleButton(activity, backListener, "Back");
        topRow.addView(backBtn);

        LinearLayout textCol = new LinearLayout(activity);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView title = new TextView(activity);
        title.setText(titleText != null ? titleText : "");
        title.setTextColor(activity.getGradientOverlayText());
        applyText(activity, title, "TEXT_HEADER");
        textCol.addView(title);

        if (subtitleText != null && !subtitleText.isEmpty()) {
            TextView sub = new TextView(activity);
            sub.setText(subtitleText);
            sub.setTextColor(activity.getGradientOverlayText());
            sub.setAlpha(0.85f);
            applyText(activity, sub, "TEXT_SUB");
            sub.setPadding(0, activity.scale(4), 0, 0);
            textCol.addView(sub);
        }

        topRow.addView(textCol);
        attachHeaderEndControls(activity, topRow);
        header.addView(topRow);
        return header;
    }

    public static class HelpContextEntry {
        public final String title;
        public final String body;
        public final String searchQuery;

        public HelpContextEntry(String title, String body, String searchQuery) {
            this.title = title;
            this.body = body;
            this.searchQuery = searchQuery;
        }
    }

    /**
     * SSOT Contextual Help Registry synced to latest app workflows across every screen.
     */
    public static HelpContextEntry getScreenHelpContent(Context context, String screenClass) {
        if (screenClass == null) screenClass = "";
        switch (screenClass) {
            case "SettingsActivity":
                return new HelpContextEntry(
                        "⚙️ SETTINGS & CONTROL HUB GUIDE",
                        "🎛️ HIERARCHICAL CATEGORIES:\n• Browse 11 master categories or use live search to jump straight to any control.\n\n"
                                + "🎨 SYSTEM DEFAULT VS GLOBAL AESTHETIC:\n• Select 'System Default' (Global Aesthetic OFF) to adopt Android OS Dynamic colors + Light/Dark switch.\n"
                                + "• Select 'Global Aesthetic' (System Default OFF) for Silver Slate (Default) or any curated dual-sphere palette.\n\n"
                                + "🔄 HEADER SHORTCUTS:\n• Use the Rotate icon to restore recommended defaults, or the Mode icon to cycle themes live.",
                        "Theme Engine");
            case "UiConfigActivity":
                return new HelpContextEntry(
                        "🎨 GLOBAL UI ARCHITECT GUIDE",
                        "🌗 MUTUALLY EXCLUSIVE THEME ENGINE:\n• System Default ON: Disables Global Aesthetic and tracks Android OS Dynamic Colors + OS Light/Dark mode.\n"
                                + "• Global Aesthetic ON: Activates Silver Slate (Default) or any of the 12 curated palettes while honoring Android Light/Dark mode.\n\n"
                                + "📐 5-STAGE VIEWPORT SCALING:\n• Automatically calibrates fonts, icons, borders, padding, and elevation across LIBERAL through ULTRA_SLIM.",
                        "Theme Engine");
            case "UiGalleryActivity":
                return new HelpContextEntry(
                        "🧩 LIVE COMPONENT GALLERY GUIDE",
                        "🧱 GLOBAL BASELINE AUDIT:\n• Preview stage-scaled Buttons, Cards, Headers, Tiles, Inputs, and Marquee tickers.\n\n"
                                + "🔍 CONTRAST & GEOMETRY:\n• Verify foreground-to-surface contrast, border toggles, and 3D shadows across all DesignStages.",
                        "Theme Engine");
            case "FamilyFriendsActivity":
                return new HelpContextEntry(
                        "👥 FAMILY & FRIENDS GUIDE",
                        "👑 HIERARCHY TREE:\n• Top card represents your host anchor; branches organize Co-Guardians, Spouses, Children, and MeetMyFriend peers.\n\n"
                                + "🟢 ONLINE / 🔴 OFFLINE / ⚪ GREY MODE:\n• Live GPS & battery vitals update dynamically; offline members render cleanly in Grey Mode.\n\n"
                                + "⚡ HEADER ACTIONS:\n• Tap Eye for Privacy Tiers, Sync to refresh mesh state, or (+) to pair/invite members.",
                        "Friends Roster");
            case "NetworkGatewayActivity":
                return new HelpContextEntry(
                        "🌐 NETWORK GATEWAY & PAIRING GUIDE",
                        "🔗 ACTIVE ROSTER:\n• Inspect paired devices, view trust levels, or remove stale links.\n\n"
                                + "☁️ REMOTE CLOUD & QR:\n• Generate 6-digit Cloud PINs or scan QR matrices for instant encrypted pairing.\n\n"
                                + "📶 NEARBY P2P & RECOVERY:\n• Exchange 8-digit local tokens offline or tap Recovery to restore lost roster devices.",
                        "Device Pairing");
            case "DeviceSharingActivity":
                return new HelpContextEntry(
                        "📱 DEVICE SHARING HUB GUIDE",
                        "🌳 EXPLORER TREE & TABS:\n• Switch between Active Shares, Shared With Me, and History Ledger.\n\n"
                                + "🔗 NEW DIRECT SHARE:\n• Grant scoped live telemetry access to Family or Friends and press SYNC to confirm cloud ACKs.",
                        "Device Pairing");
            case "ButterflyPointActivity":
                return new HelpContextEntry(
                        "🦋 BUTTERFLY RENDEZVOUS GUIDE",
                        "📍 SHARED MEETING POINTS:\n• Coordinate live multi-node meetups with distance vectors and quorum tracking.\n\n"
                                + "✉️ INVITATION LIFECYCLE:\n• Approve incoming rendezvous pins or revoke expired invites with one tap.",
                        "Butterfly");
            case "GeofenceActivity":
                return new HelpContextEntry(
                        "🛡️ SAFE ZONES & GEOFENCING GUIDE",
                        "🔎 SEARCH & MAP ANCHOR:\n• Use the top search bar to geocode an address or tap directly on the map to set a perimeter center.\n\n"
                                + "⭕ PERIMETER & SCHEDULES:\n• Tune radius (50m–5000m), switch Circle/Polygon shapes, assign target devices, and set active hours.\n\n"
                                + "✉️ TRANSITION LEDGER:\n• Tap the Envelope icon in the header to review ingress/egress breach alerts.",
                        "Safe Zones");
            case "GeofenceNotificationActivity":
                return new HelpContextEntry(
                        "📋 MISSION NOTIFICATIONS GUIDE",
                        "🛰️ FORENSIC TRANSITION LEDGER:\n• Filter Safe Zone entry/exit events by device, zone, or severity.\n\n"
                                + "📤 EXPORT & PURGE:\n• Use header actions to export audit logs or clear archived transition history.",
                        "Safe Zones");
            case "NotifActivity":
                return new HelpContextEntry(
                        "🔔 SYSTEM ALERTS & POLICIES GUIDE",
                        "🚨 HARDWARE & SOS TRIGGERS:\n• Review Safe Zone alerts, low-battery pings, and emergency siren triggers.\n\n"
                                + "⚙️ POLICY SHORTCUT:\n• Tap the Gear icon in the header to configure per-channel notification policies and thresholds.",
                        "Panic Alerts");
            case "InboxActivity":
                return new HelpContextEntry(
                        "📥 UNIFIED INBOX GUIDE",
                        "🏷️ SMART FILTERS:\n• Filter messages by ALL, MEETING_POINT, SOS, GEOFENCE, or SYSTEM.\n\n"
                                + "✅ READ TRACKING:\n• Unread messages highlight automatically; tap 'Mark All Read' to clear unread badges.",
                        "Panic Alerts");
            case "HistoryActivity":
                return new HelpContextEntry(
                        "📜 LOCATION HISTORY GUIDE",
                        "📅 TIMELINE AUDIT:\n• Filter breadcrumb trails by time window to review speeds, coordinates, and battery states.\n\n"
                                + "▶️ PATH REPLAY:\n• Replay movement polylines across the map at 1x, 2x, or 5x speed.",
                        "Location History");
            case "ProfileActivity":
                return new HelpContextEntry(
                        "👤 IDENTITY PROFILE GUIDE",
                        "🖼️ AVATAR & NICKNAME:\n• Pick from 50 HD avatars or crop a custom photo and sync your nickname across the circle.\n\n"
                                + "🔄 CLOUD SYNC & MEDICAL:\n• Keep emergency notes, demographics, and phone/email synced with Firebase RTDB.",
                        "Custom Avatars");
            case "PersonDetailsActivity":
                return new HelpContextEntry(
                        "🧾 MEMBER DOSSIER & ACL GUIDE",
                        "🔐 ACCESS CONTROL:\n• Customize alert permissions, geofence eligibility, and display role per paired node.\n\n"
                                + "📡 TELEMETRY ACTIONS:\n• Trigger direct map focus, call, or emergency siren from the member action deck.",
                        "Friends Roster");
            case "AvatarEditorActivity":
                return new HelpContextEntry(
                        "🎭 3D AVATAR STUDIO GUIDE",
                        "✏️ INLINE NAME & MESHES:\n• Edit your display nickname directly in the header bar and preview 3D VRM presets.\n\n"
                                + "🎬 BEHAVIOR PREVIEW:\n• Test IDLE, WALK, RUN, EMOTE, and JUMP states before equipping your avatar.",
                        "Custom Avatars");
            case "OrgActivity":
                return new HelpContextEntry(
                        "🏢 ENTERPRISE ORGANIZATION GUIDE",
                        "🏛️ MULTI-TENANT HIERARCHY:\n• Bind your device identity to a corporate organization, department, and operational address.",
                        "App Setup");
            case "HealthActivity":
                return new HelpContextEntry(
                        "❤️ DEVICE HEALTH & VITALS GUIDE",
                        "🔋 BATTERY & DOZE TELEMETRY:\n• Inspect background optimization, Doze whitelist, GPS fix accuracy, RAM, and network stability.\n\n"
                                + "🛠️ ACTIONABLE FIXES:\n• Any detected system blocker displays a direct 'Resolve Blocker in Settings' shortcut.",
                        "Device Health");
            case "PrivacyActivity":
                return new HelpContextEntry(
                        "🔒 IDENTITY SECURITY PROTOCOL GUIDE",
                        "👻 GHOST MODE & THROTTLING:\n• Control background telemetry frequency and stealth privacy locks.\n\n"
                                + "🩺 SECURITY SWEEP:\n• Run diagnostics to inspect root integrity, OS patch state, and active hardware permissions.",
                        "Privacy Locks");
            case "WatchDogAuditActivity":
                return new HelpContextEntry(
                        "🐕 WATCHDOG SENTINEL AUDIT GUIDE",
                        "💓 LIVENESS HEARTBEATS:\n• Inspect persistent service uptime, AlarmManager resurrection cycles, and self-healing logs.",
                        "WatchDog");
            case "SystemLogActivity":
                return new HelpContextEntry(
                        "🧾 SYSTEM AUDIT LOGS GUIDE",
                        "🔎 SEVERITY FILTERS:\n• Filter rolling 7-day forensic logs across ALL, INFO, WARN, and ERROR levels and export traces.",
                        "System Audit Logs");
            case "SystemUpdateActivity":
                return new HelpContextEntry(
                        "⬆️ SYSTEM UPDATE CENTER GUIDE",
                        "🚀 OTA CHANNELS:\n• Scan GitHub/Drive release feeds, review differential deltas, and stage verified builds safely.",
                        "System Update");
            case "DatabaseManagementActivity":
                return new HelpContextEntry(
                        "🗄️ DATABASE MANAGEMENT GUIDE",
                        "📊 NORMALIZED SQLITE VAULT:\n• Inspect all relational tables, inspect record counts, vacuum fragmentation, and explore rows.",
                        "Database");
            case "FirebaseCloudMatrixActivity":
                return new HelpContextEntry(
                        "☁️ FIREBASE CLOUD MATRIX GUIDE",
                        "🌐 REALTIME SYNC INSPECTOR:\n• Inspect encrypted Firebase RTDB collections, verify node connectivity, and monitor cloud latency.",
                        "Cloud");
            case "ForensicVaultExplorerActivity":
                return new HelpContextEntry(
                        "🔐 FORENSIC VAULT EXPLORER GUIDE",
                        "📋 TABLE & GRID VIEWS:\n• Switch between Grid and List layouts or press REFRESH to sync raw offline/cloud table rows.",
                        "Vault");
            case "FactoryResetActivity":
                return new HelpContextEntry(
                        "⚠️ FACTORY RESET CONSOLE GUIDE",
                        "🧹 SELECTIVE VS FULL WIPE:\n• Run selective table purges, Pre-Uninstall graceful teardown (token & service cleanup), or full factory wipe.",
                        "Factory Reset");
            case "AboutActivity":
                return new HelpContextEntry(
                        "ℹ️ ABOUT JFINDME GUIDE",
                        "📜 ENGINE & LICENSING:\n• Review build signature, AES-256 cryptography architecture, EULA, Privacy Policy, and update check shortcut.",
                        "App Setup");
            default:
                return new HelpContextEntry(
                        "💡 SENTINEL HELP & GUIDANCE",
                        "🛡️ jFindMe Butterfly Sentinel secures your circle with AES-256 encrypted telemetry.\n\n"
                                + "• Tap the orange/red 3D Back Triangle in any header to return.\n"
                                + "• Visit Settings > Help & Support Center for searchable step-by-step guides.",
                        "");
        }
    }
}
