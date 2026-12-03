package com.jdroidx.jfindme.ui.settings;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 🔗 PreferenceBindingBridge: Key-Indexed Closed-Loop Reactive Synchronizer (Start -> End -> Start in Sync).
 *
 * [Variables] keyListeners, globalListeners
 * [Constants] None
 * [Dependencies] Map, List, Runnable
 * [Integration Points] SettingsActivity.java, PreferenceViewFactory.java, BackgroundJobsConfigDialog.java
 *
 * Eliminates fragile TextView member references and guarantees every level (Level 0 Category Card,
 * Level 1 Sub-Heading, Level 2 Feature Row) refreshes in-place whenever any preference mutates.
 */
public class PreferenceBindingBridge {

    private final Map<String, List<Runnable>> keyListeners = new HashMap<>();
    private final List<Runnable> globalListeners = new ArrayList<>();

    public void clear() {
        keyListeners.clear();
        globalListeners.clear();
    }

    public void bindKey(String key, Runnable updater) {
        if (key == null || updater == null) return;
        List<Runnable> list = keyListeners.get(key);
        if (list == null) {
            list = new ArrayList<>();
            keyListeners.put(key, list);
        }
        list.add(updater);
        updater.run();
    }

    public void addGlobalRefreshListener(Runnable listener) {
        if (listener != null && !globalListeners.contains(listener)) {
            globalListeners.add(listener);
        }
    }

    public void notifyKeyChanged(String key) {
        if (key != null) {
            List<Runnable> list = keyListeners.get(key);
            if (list != null) {
                for (Runnable r : new ArrayList<>(list)) {
                    r.run();
                }
            }
        }
        notifyGlobal();
    }

    public void refreshAll() {
        for (List<Runnable> list : new ArrayList<>(keyListeners.values())) {
            for (Runnable r : new ArrayList<>(list)) {
                r.run();
            }
        }
        notifyGlobal();
    }

    private void notifyGlobal() {
        for (Runnable r : new ArrayList<>(globalListeners)) {
            r.run();
        }
    }
}
