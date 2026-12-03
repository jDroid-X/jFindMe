package com.jdroidx.jfindme.ui.settings;

import android.content.Context;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.TranslateAnimation;
import android.widget.TextView;
import android.widget.ViewFlipper;
import java.util.ArrayList;
import java.util.List;
import java.util.Stack;

/**
 * 🧭 SettingsPageNavigator: Android OS Hierarchical Navigation Stack Engine.
 *
 * [Variables] flipper, backstack, headerTitleTv, headerSubtitleTv, lifecycleListener
 * [Constants] ANIM_DURATION_MS = 220
 * [Dependencies] ViewFlipper, Stack, TextView
 * [Integration Points] SettingsActivity.java, SettingsPageLifecycle
 *
 * Supports Level 0 (Dashboard) -> Level 1 (Category) -> Level 2 (Sub-Heading/Detail) -> Level 3
 * with breadcrumb header synchronization and Start -> End -> Start circular refresh on pop.
 */
public class SettingsPageNavigator {

    public interface SettingsPageLifecycle {
        void onPageResume();
        void onPermissionResult();
        void onRefreshSummaries();
    }

    public static class PageFrame {
        public final String pageId;
        public final String categoryId;
        public final String subHeadingId;
        public final String title;
        public final String breadcrumb;
        public final View view;
        public final SettingsPageLifecycle lifecycle;

        public PageFrame(String pageId, String categoryId, String subHeadingId, String title, String breadcrumb, View view, SettingsPageLifecycle lifecycle) {
            this.pageId = pageId;
            this.categoryId = categoryId;
            this.subHeadingId = subHeadingId;
            this.title = title;
            this.breadcrumb = breadcrumb;
            this.view = view;
            this.lifecycle = lifecycle;
        }

        public PageFrame(String pageId, String title, String breadcrumb, View view, SettingsPageLifecycle lifecycle) {
            this(pageId, null, null, title, breadcrumb, view, lifecycle);
        }
    }

    private static final long ANIM_DURATION_MS = 220L;
    private final ViewFlipper flipper;
    private final Stack<PageFrame> stack = new Stack<>();
    private final TextView headerTitleTv;
    private final TextView headerSubtitleTv;

    public SettingsPageNavigator(ViewFlipper flipper, TextView headerTitleTv, TextView headerSubtitleTv) {
        this.flipper = flipper;
        this.headerTitleTv = headerTitleTv;
        this.headerSubtitleTv = headerSubtitleTv;
    }

    public void setRootPage(String pageId, String title, String subtitle, View rootView, SettingsPageLifecycle lifecycle) {
        stack.clear();
        flipper.removeAllViews();
        PageFrame rootFrame = new PageFrame(pageId, null, null, title, subtitle, rootView, lifecycle);
        stack.push(rootFrame);
        flipper.addView(rootView);
        syncHeader();
    }

    // [Variables] pageId, categoryId, subHeadingId, title, breadcrumb, newPage, lifecycle, animate | [Constants] ANIM_DURATION_MS | [Dependencies] ViewFlipper, Stack, Animation | [Integration Points] SettingsActivity
    public void pushPage(String pageId, String categoryId, String subHeadingId, String title, String breadcrumb, View newPage, SettingsPageLifecycle lifecycle, boolean animate) {
        if (newPage == null) return;
        if (!stack.isEmpty() && stack.peek().pageId != null && stack.peek().pageId.equals(pageId)) {
            return; // Prevent duplicate rapid multi-tap page push
        }

        if (animate) {
            TranslateAnimation inAnim = new TranslateAnimation(
                Animation.RELATIVE_TO_PARENT, 1.0f, Animation.RELATIVE_TO_PARENT, 0.0f,
                Animation.RELATIVE_TO_PARENT, 0.0f, Animation.RELATIVE_TO_PARENT, 0.0f
            );
            inAnim.setDuration(ANIM_DURATION_MS);

            TranslateAnimation outAnim = new TranslateAnimation(
                Animation.RELATIVE_TO_PARENT, 0.0f, Animation.RELATIVE_TO_PARENT, -0.35f,
                Animation.RELATIVE_TO_PARENT, 0.0f, Animation.RELATIVE_TO_PARENT, 0.0f
            );
            outAnim.setDuration(ANIM_DURATION_MS);

            flipper.setInAnimation(inAnim);
            flipper.setOutAnimation(outAnim);
        } else {
            flipper.setInAnimation(null);
            flipper.setOutAnimation(null);
        }

        PageFrame frame = new PageFrame(pageId, categoryId, subHeadingId, title, breadcrumb, newPage, lifecycle);
        stack.push(frame);
        flipper.addView(newPage);
        flipper.setDisplayedChild(flipper.getChildCount() - 1);
        syncHeader();
        if (lifecycle != null) {
            lifecycle.onPageResume();
        }
    }

    public void pushPage(String pageId, String categoryId, String subHeadingId, String title, String breadcrumb, View newPage, SettingsPageLifecycle lifecycle) {
        pushPage(pageId, categoryId, subHeadingId, title, breadcrumb, newPage, lifecycle, true);
    }

    // [Variables] pageId, title, breadcrumb, newPage, lifecycle | [Constants] ANIM_DURATION_MS | [Dependencies] ViewFlipper, Stack, Animation | [Integration Points] SettingsActivity
    public void pushPage(String pageId, String title, String breadcrumb, View newPage, SettingsPageLifecycle lifecycle) {
        pushPage(pageId, null, null, title, breadcrumb, newPage, lifecycle, true);
    }

    public boolean popPage() {
        if (stack.size() <= 1) {
            return false;
        }

        TranslateAnimation inAnim = new TranslateAnimation(
            Animation.RELATIVE_TO_PARENT, -0.35f, Animation.RELATIVE_TO_PARENT, 0.0f,
            Animation.RELATIVE_TO_PARENT, 0.0f, Animation.RELATIVE_TO_PARENT, 0.0f
        );
        inAnim.setDuration(ANIM_DURATION_MS);

        TranslateAnimation outAnim = new TranslateAnimation(
            Animation.RELATIVE_TO_PARENT, 0.0f, Animation.RELATIVE_TO_PARENT, 1.0f,
            Animation.RELATIVE_TO_PARENT, 0.0f, Animation.RELATIVE_TO_PARENT, 0.0f
        );
        outAnim.setDuration(ANIM_DURATION_MS);

        flipper.setInAnimation(inAnim);
        flipper.setOutAnimation(outAnim);

        PageFrame popped = stack.pop();
        int targetIdx = flipper.getChildCount() - 2;
        if (targetIdx >= 0) {
            flipper.setDisplayedChild(targetIdx);
        }
        flipper.removeView(popped.view);

        syncHeader();
        if (!stack.isEmpty() && stack.peek().lifecycle != null) {
            stack.peek().lifecycle.onPageResume();
        }
        notifyRefreshAll();
        return true;
    }

    public void popToRoot() {
        while (stack.size() > 1) {
            PageFrame popped = stack.pop();
            flipper.removeView(popped.view);
        }
        if (flipper.getChildCount() > 0) {
            flipper.setDisplayedChild(0);
        }
        syncHeader();
        if (!stack.isEmpty() && stack.peek().lifecycle != null) {
            stack.peek().lifecycle.onPageResume();
        }
        notifyRefreshAll();
    }

    public int getDepth() {
        return Math.max(0, stack.size() - 1);
    }

    public String getCurrentPageId() {
        return stack.isEmpty() ? "" : stack.peek().pageId;
    }

    public String getActiveCategoryId() {
        if (stack.size() <= 1) return null;
        for (int i = stack.size() - 1; i >= 1; i--) {
            if (stack.get(i).categoryId != null) return stack.get(i).categoryId;
        }
        return null;
    }

    public String getActiveSubHeadingId() {
        if (stack.size() <= 1) return null;
        return stack.peek().subHeadingId;
    }

    public int getTopScrollY() {
        if (stack.isEmpty()) return 0;
        View v = stack.peek().view;
        if (v instanceof android.widget.ScrollView) return v.getScrollY();
        if (v instanceof android.view.ViewGroup) {
            android.widget.ScrollView sv = findScrollView((android.view.ViewGroup) v);
            if (sv != null) return sv.getScrollY();
        }
        return 0;
    }

    public void restoreTopScrollY(int scrollY) {
        if (stack.isEmpty() || scrollY <= 0) return;
        View v = stack.peek().view;
        if (v instanceof android.widget.ScrollView) {
            v.post(() -> ((android.widget.ScrollView) v).scrollTo(0, scrollY));
        } else if (v instanceof android.view.ViewGroup) {
            android.widget.ScrollView sv = findScrollView((android.view.ViewGroup) v);
            if (sv != null) {
                sv.post(() -> sv.scrollTo(0, scrollY));
            }
        }
    }

    private static android.widget.ScrollView findScrollView(android.view.ViewGroup root) {
        for (int i = 0; i < root.getChildCount(); i++) {
            View child = root.getChildAt(i);
            if (child instanceof android.widget.ScrollView) return (android.widget.ScrollView) child;
            if (child instanceof android.view.ViewGroup) {
                android.widget.ScrollView res = findScrollView((android.view.ViewGroup) child);
                if (res != null) return res;
            }
        }
        return null;
    }

    public void dispatchOnResume() {
        List<PageFrame> copy = new ArrayList<>(stack);
        for (PageFrame frame : copy) {
            if (frame.lifecycle != null) {
                frame.lifecycle.onPageResume();
                frame.lifecycle.onRefreshSummaries();
            }
        }
    }

    public void dispatchOnPermissionResult() {
        List<PageFrame> copy = new ArrayList<>(stack);
        for (PageFrame frame : copy) {
            if (frame.lifecycle != null) {
                frame.lifecycle.onPermissionResult();
                frame.lifecycle.onRefreshSummaries();
            }
        }
    }

    public void notifyRefreshAll() {
        List<PageFrame> copy = new ArrayList<>(stack);
        for (PageFrame frame : copy) {
            if (frame.lifecycle != null) {
                frame.lifecycle.onRefreshSummaries();
            }
        }
    }

    private void syncHeader() {
        if (stack.isEmpty()) return;
        PageFrame top = stack.peek();
        if (headerTitleTv != null) {
            headerTitleTv.setText(top.title);
        }
        if (headerSubtitleTv != null) {
            if (top.breadcrumb != null && !top.breadcrumb.trim().isEmpty()) {
                headerSubtitleTv.setText(top.breadcrumb);
                headerSubtitleTv.setVisibility(View.VISIBLE);
            } else {
                headerSubtitleTv.setVisibility(View.GONE);
            }
        }
    }
}
