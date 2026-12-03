package com.jdroidx.jfindme.ui.settings;

import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.widget.SwitchCompat;
import com.jdroidx.jfindme.R;
import com.jdroidx.jfindme.ui.base.BaseActivityJava;
import com.jdroidx.jfindme.ui.base.UiArchitect;

/**
 * 🎨 PreferenceViewFactory: Reusable OOPS MVC View Renderer for the Android OS Settings Hierarchy.
 *
 * [Variables] activity, bridge, title, subtitle, iconRes, prefKey
 * [Constants] None
 * [Dependencies] BaseActivityJava, UiArchitect, PreferenceBindingBridge, SwitchCompat
 * [Integration Points] SettingsActivity.java
 *
 * Eliminates duplicated card/tile/switch layout boilerplate while honoring UiArchitect design tokens.
 */
public class PreferenceViewFactory {

    public interface SummaryProvider {
        String getSummary();
    }

    public interface BadgeProvider {
        String getBadge();
    }

    public interface SwitchChangeHandler {
        void onToggle(SwitchCompat toggle, boolean isChecked, boolean[] programmaticGuard);
    }

    public static View createCategoryCard(
            BaseActivityJava activity,
            PreferenceBindingBridge bridge,
            String key,
            String title,
            int iconRes,
            SummaryProvider summaryProvider,
            BadgeProvider badgeProvider,
            View.OnClickListener onClick) {

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        UiArchitect.applyCard(activity, card, "CARD_STANDARD");
        int pad = activity.scale(22);
        card.setPadding(pad, pad, pad, pad);
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(onClick);

        ImageView icon = new ImageView(activity);
        icon.setImageResource(iconRes);
        icon.setColorFilter(activity.getGradientStart());
        int iconSize = UiArchitect.getResponsiveIconSize(activity, "ICON_STANDARD");
        card.addView(icon, new LinearLayout.LayoutParams(iconSize, iconSize));

        LinearLayout textCol = new LinearLayout(activity);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setPadding(activity.scale(22), 0, activity.scale(14), 0);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        LinearLayout titleRow = new LinearLayout(activity);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvTitle = new TextView(activity);
        tvTitle.setText(title);
        tvTitle.setTextColor(activity.getTextColor());
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextSize(UiArchitect.getResponsiveTextSize(activity, "TEXT_LABEL"));
        tvTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
        titleRow.addView(tvTitle);

        final TextView tvBadge = new TextView(activity);
        tvBadge.setTextColor(activity.getGradientOverlayText());
        tvBadge.setTextSize(UiArchitect.getResponsiveTextSize(activity, "TEXT_TINY"));
        tvBadge.setTypeface(null, Typeface.BOLD);
        tvBadge.setBackground(activity.getSolidDrawable(activity.getGradientStart(), activity.scaleRadius(8)));
        int bPad = activity.scale(10);
        tvBadge.setPadding(bPad, bPad / 3, bPad, bPad / 3);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bLp.leftMargin = activity.scale(10);
        tvBadge.setLayoutParams(bLp);
        titleRow.addView(tvBadge);

        textCol.addView(titleRow);

        TextView tvSummary = new TextView(activity);
        tvSummary.setTextColor(activity.getSecondaryTextColor());
        tvSummary.setTextSize(UiArchitect.getResponsiveTextSize(activity, "TEXT_MINI"));
        tvSummary.setPadding(0, activity.scale(6), 0, 0);
        textCol.addView(tvSummary);

        card.addView(textCol);

        ImageView chevron = new ImageView(activity);
        chevron.setImageResource(android.R.drawable.ic_media_play);
        chevron.setColorFilter(activity.getSecondaryTextColor());
        int chSize = activity.scaleIcon(32);
        card.addView(chevron, new LinearLayout.LayoutParams(chSize, chSize));

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(0, activity.scale(7), 0, activity.scale(7));
        card.setLayoutParams(cardLp);

        Runnable updater = () -> {
            if (summaryProvider != null) {
                tvSummary.setText(summaryProvider.getSummary());
            }
            if (badgeProvider != null) {
                String badge = badgeProvider.getBadge();
                if (badge != null && !badge.isEmpty()) {
                    tvBadge.setText(badge);
                    tvBadge.setVisibility(View.VISIBLE);
                } else {
                    tvBadge.setVisibility(View.GONE);
                }
            } else {
                tvBadge.setVisibility(View.GONE);
            }
        };

        if (bridge != null) {
            bridge.bindKey(key, updater);
        } else {
            updater.run();
        }
        return card;
    }

    public static View createBoundSettingTile(
            BaseActivityJava activity,
            PreferenceBindingBridge bridge,
            String key,
            String title,
            int iconRes,
            SummaryProvider summaryProvider,
            View.OnClickListener onClick) {

        LinearLayout tile = new LinearLayout(activity);
        tile.setOrientation(LinearLayout.HORIZONTAL);
        tile.setGravity(Gravity.CENTER_VERTICAL);
        UiArchitect.applyCard(activity, tile, "CARD_STANDARD");
        int pad = activity.scale(22);
        tile.setPadding(pad, pad, pad, pad);
        tile.setFocusable(true);
        tile.setClickable(true);
        tile.setOnClickListener(onClick);

        ImageView icon = new ImageView(activity);
        icon.setImageResource(iconRes);
        icon.setColorFilter(activity.getGradientStart());
        int iconSize = UiArchitect.getResponsiveIconSize(activity, "ICON_STANDARD");
        tile.addView(icon, new LinearLayout.LayoutParams(iconSize, iconSize));

        LinearLayout textCol = new LinearLayout(activity);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setPadding(activity.scale(22), 0, activity.scale(14), 0);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView tvTitle = new TextView(activity);
        tvTitle.setText(title);
        tvTitle.setTextColor(activity.getTextColor());
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextSize(UiArchitect.getResponsiveTextSize(activity, "TEXT_LABEL"));
        textCol.addView(tvTitle);

        TextView tvSub = new TextView(activity);
        tvSub.setTextColor(activity.getSecondaryTextColor());
        tvSub.setTextSize(UiArchitect.getResponsiveTextSize(activity, "TEXT_MINI"));
        tvSub.setPadding(0, activity.scale(6), 0, 0);
        textCol.addView(tvSub);

        tile.addView(textCol);

        ImageView editIcon = new ImageView(activity);
        editIcon.setImageResource(R.drawable.ic_edit);
        editIcon.setColorFilter(activity.getSecondaryTextColor());
        int chSize = activity.scaleIcon(34);
        tile.addView(editIcon, new LinearLayout.LayoutParams(chSize, chSize));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, activity.scale(8), 0, activity.scale(8));
        tile.setLayoutParams(lp);

        if (bridge != null && summaryProvider != null) {
            bridge.bindKey(key, () -> tvSub.setText(summaryProvider.getSummary()));
        } else if (summaryProvider != null) {
            tvSub.setText(summaryProvider.getSummary());
        }
        return tile;
    }

    public static View createBoundSwitchCard(
            BaseActivityJava activity,
            PreferenceBindingBridge bridge,
            String key,
            String title,
            String subtitle,
            int accentColor,
            SwitchStateProvider stateProvider,
            SwitchChangeHandler onToggle) {

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        UiArchitect.applyCard(activity, card, "CARD_STANDARD");

        if (accentColor != 0) {
            View ribbon = new View(activity);
            ribbon.setBackgroundColor(accentColor);
            card.addView(ribbon, new LinearLayout.LayoutParams(activity.scale(14), ViewGroup.LayoutParams.MATCH_PARENT));
        }

        LinearLayout textCol = new LinearLayout(activity);
        textCol.setOrientation(LinearLayout.VERTICAL);
        int pad = activity.scale(20);
        textCol.setPadding(pad, pad, activity.scale(12), pad);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView tvTitle = new TextView(activity);
        tvTitle.setText(title);
        tvTitle.setTextColor(accentColor != 0 ? accentColor : activity.getTextColor());
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextSize(UiArchitect.getResponsiveTextSize(activity, "TEXT_LABEL"));
        textCol.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvBody = new TextView(activity);
            tvBody.setText(subtitle);
            tvBody.setTextColor(activity.getSecondaryTextColor());
            tvBody.setTextSize(UiArchitect.getResponsiveTextSize(activity, "TEXT_MINI"));
            tvBody.setPadding(0, activity.scale(4), 0, 0);
            textCol.addView(tvBody);
        }
        card.addView(textCol);

        final SwitchCompat sw = new SwitchCompat(activity);
        sw.setPadding(0, 0, activity.scale(16), 0);
        final boolean[] programmaticGuard = {false};

        sw.setOnCheckedChangeListener((btn, isChecked) -> {
            if (programmaticGuard[0]) return;
            if (onToggle != null) {
                onToggle.onToggle(sw, isChecked, programmaticGuard);
            }
        });
        card.setOnClickListener(v -> sw.toggle());
        card.addView(sw);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, activity.scale(8), 0, activity.scale(8));
        card.setLayoutParams(lp);

        if (bridge != null && stateProvider != null) {
            bridge.bindKey(key, () -> {
                programmaticGuard[0] = true;
                sw.setChecked(stateProvider.isChecked());
                programmaticGuard[0] = false;
            });
        } else if (stateProvider != null) {
            programmaticGuard[0] = true;
            sw.setChecked(stateProvider.isChecked());
            programmaticGuard[0] = false;
        }

        return card;
    }

    public static View createNestedCheckboxOption(
            BaseActivityJava activity,
            PreferenceBindingBridge bridge,
            String key,
            String parentKey,
            String title,
            String description,
            SwitchStateProvider stateProvider,
            SwitchStateProvider parentEnabledProvider,
            OnCheckboxChanged onChanged) {

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        UiArchitect.applyCard(activity, row, "CARD_STANDARD");
        int pad = activity.scale(16);
        row.setPadding(activity.scale(32), pad, pad, pad);

        final CheckBox cb = new CheckBox(activity);
        final boolean[] guard = {false};
        cb.setOnCheckedChangeListener((btn, isChecked) -> {
            if (guard[0]) return;
            if (onChanged != null) onChanged.onChanged(isChecked);
        });
        row.addView(cb);

        LinearLayout textCol = new LinearLayout(activity);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setPadding(activity.scale(10), 0, 0, 0);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView tvTitle = new TextView(activity);
        tvTitle.setText(title);
        tvTitle.setTextColor(activity.getTextColor());
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextSize(UiArchitect.getResponsiveTextSize(activity, "TEXT_MINI"));
        textCol.addView(tvTitle);

        TextView tvDesc = new TextView(activity);
        tvDesc.setText(description);
        tvDesc.setTextColor(activity.getSecondaryTextColor());
        tvDesc.setTextSize(UiArchitect.getResponsiveTextSize(activity, "TEXT_TINY"));
        textCol.addView(tvDesc);

        row.addView(textCol);
        row.setOnClickListener(v -> cb.setChecked(!cb.isChecked()));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(activity.scale(24), 0, 0, activity.scale(10));
        row.setLayoutParams(lp);

        Runnable syncState = () -> {
            guard[0] = true;
            if (stateProvider != null) cb.setChecked(stateProvider.isChecked());
            boolean parentOn = parentEnabledProvider == null || parentEnabledProvider.isChecked();
            row.setAlpha(parentOn ? 1.0f : 0.45f);
            guard[0] = false;
        };

        if (bridge != null) {
            bridge.bindKey(key, syncState);
            if (parentKey != null) bridge.bindKey(parentKey, syncState);
        } else {
            syncState.run();
        }
        return row;
    }

    public static TextView createSubSectionHeader(BaseActivityJava activity, String text) {
        TextView tv = new TextView(activity);
        tv.setText(text);
        tv.setTextColor(activity.getGradientStart());
        tv.setTypeface(null, Typeface.BOLD);
        tv.setTextSize(UiArchitect.getResponsiveTextSize(activity, "TEXT_MINI"));
        tv.setPadding(activity.scale(10), activity.scale(24), 0, activity.scale(8));
        return tv;
    }

    public interface SwitchStateProvider {
        boolean isChecked();
    }

    public interface OnCheckboxChanged {
        void onChanged(boolean isChecked);
    }
}
