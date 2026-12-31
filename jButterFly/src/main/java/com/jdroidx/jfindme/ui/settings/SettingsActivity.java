package com.jdroidx.jfindme.ui.settings;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.ViewFlipper;
import com.jdroidx.jfindme.BuildConfig;
import com.jdroidx.jfindme.data.repository.DeviceRepository;
import com.jdroidx.jfindme.ui.auth.AuthActivity;
import com.jdroidx.jfindme.ui.base.BaseActivityJava;
import com.jdroidx.jfindme.ui.map.MapActivity;
import com.jdroidx.jfindme.ui.group.NetworkGatewayActivity;
import com.jdroidx.jfindme.ui.group.FamilyFriendsActivity;
import com.jdroidx.jfindme.ui.group.PersonDetailsActivity;
import com.jdroidx.jfindme.ui.management.PrivacyActivity;
import com.jdroidx.jfindme.ui.management.HealthActivity;
import com.jdroidx.jfindme.ui.management.FactoryResetActivity;
import com.jdroidx.jfindme.ui.management.NotifActivity;
import com.jdroidx.jfindme.ui.management.GeofenceActivity;
import com.jdroidx.jfindme.ui.management.GeofenceNotificationActivity;
import com.jdroidx.jfindme.ui.management.HistoryActivity;
import com.jdroidx.jfindme.ui.management.ForensicVaultExplorerActivity;
import com.jdroidx.jfindme.ui.management.WatchDogAuditActivity;
import com.jdroidx.jfindme.ui.management.DatabaseManagementActivity;
import com.jdroidx.jfindme.ui.management.FirebaseCloudMatrixActivity;
import com.jdroidx.jfindme.ui.management.SystemLogActivity;
import com.jdroidx.jfindme.ui.alert.AcousticSirenActivity;
import com.jdroidx.jfindme.ui.base.ThemeManager;
import com.jdroidx.jfindme.ui.base.UiArchitect;
import com.jdroidx.jfindme.utils.SystemLogger;
import com.jdroidx.jfindme.utils.RegistryManager;
import com.jdroidx.jfindme.data.remote.FirebaseComm;
import com.google.firebase.auth.FirebaseAuth;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/**
 * ============================================================================
 * [Variables]          : settingsController, settingsViewModel, activeDialogs
 * [Constants]          : TAG, PREF_SETTINGS_ACTIVE_TAB
 * [Dependencies]       : BaseActivityJava, SettingsDialogManager, ValuebaseRegistry, RegistryManager
 * [Integration Points] : MapActivity, NetworkGatewayActivity, FamilyFriendsActivity
 * ============================================================================
 * 🛠️ SettingsActivity: Android OS Settings 4-Level Hierarchical Control Hub (V5.0 Enterprise OOPS MVC)
 *
 * HIERARCHY:
 * - Level 0: Root Dashboard (Global Instant Search + 11 Master Categories w/ Live Dynamic Summaries)
 * - Level 1: Category Sub-Heading Page (Grouped Sections w/ Breadcrumb Navigation & Quick Actions)
 * - Level 2: Feature & Parameter Detail Page (Interactive Switches, Nested Options, Sliders & Tiles)
 * - Level 3: Terminal Edit / HITL Verification Modal (Bounds validation, Guardian PIN gates, Circular Sync)
 *
 * Circular Sync (Start -> End -> Start in Sync):
 * - PreferenceBindingBridge + SettingsPageNavigator propagate every mutation in-place across
 *   Level 3 -> Level 2 -> Level 1 -> Level 0 without activity recreation or screen flicker.
 */
public class SettingsActivity extends BaseActivityJava {

    private final String TAG = "SettingsActivity";
    private static final String PREF_SETTINGS_ACTIVE_TAB = "settings_active_tab";

    // Hierarchical Navigation & Reactive Binding Engines
    private ViewFlipper pageFlipper;
    private SettingsPageNavigator navigator;
    private final PreferenceBindingBridge bindingBridge = new PreferenceBindingBridge();
    private SettingsViewModel settingsViewModel;
    private TextView tvHeaderTitle;
    private TextView tvHeaderSubtitle;
    private ImageView headerBackBtn;
    private androidx.activity.OnBackPressedCallback settingsBackCallback = null;
    private String activeSourceScreenFilter = null;
    private TextView rootFilterBanner = null;

    // In-Place Dynamic Subtitle Mutators (Preserved for dialog compatibility & routed via PreferenceBindingBridge)
    private TextView tvPingIntervalVal;
    private TextView tvStealthCadenceVal;
    private TextView tvMotionDutyVal;
    private TextView tvDisplacementVal;
    private TextView tvRoadSmoothingVal;
    private TextView tvJitterVal;
    private TextView tvRadiusVal;
    private TextView tvLowBatteryVal;
    private TextView tvStaleVal;
    private TextView tvCriticalOfflineVal;
    private TextView tvDistantVal;
    private TextView tvMapThrottleVal;
    private TextView tvClusterSpacingVal;
    private TextView tvRadarRadiusVal;
    private TextView tvRemoteLocateTimeoutVal;
    private TextView tvSirenDurationVal;
    private TextView tvSosCountdownVal;
    private TextView tvSosCooldownVal;
    private TextView tvSosAckVal;
    private TextView tvSosFanoutVal;
    private TextView tvOfflineQueueVal;
    private TextView tvGuardianPinVal;
    private TextView tvPrimeTargetVal;
    private TextView tvPrimeTargetNameVal;
    private TextView tvCircleHostIdVal;
    private TextView tvCircleHostNameVal;
    private TextView tvActiveCircleGroupVal;
    private TextView tvLocalDeviceRoleVal;
    private TextView tvUnifiedDeviceIdSyncVal;
    private TextView tvPauseDurationVal;
    private TextView tvPinTtlVal;
    private TextView tvPurgePhraseVal;
    private TextView tvClosedLoopTimeoutVal;
    private TextView tvDeviceSharingTimeoutVal;
    private TextView tvPairingTimeoutVal;
    private TextView tvMaxAckFailuresVal;
    private TextView tvFailoverSmsVal;
    private TextView tvGoogleMapsApiKeyVal;

    private SettingsController settingsController;
    private SettingsModel settingsModel;
    private TextView tvSparkPlanQuotaVal;
    private TextView tvDeadReckoningVal;
    private TextView tvPresencePulseVal;
    private TextView tvDeviceGroupVal;
    private TextView tvFleetHardwareMapVal;
    private TextView tvDecommissionedAgentIdsVal;
    private TextView tvRelativeRolesMapVal;
    private TextView tvStorageRetentionVal;
    private TextView tvGeocodeCacheVal;
    private TextView tvDatabaseEngineTtlVal;
    private TextView tvButterflyArrivalRadiusVal;
    private TextView tvButterflyExpiryVal;
    private TextView tvButterflyHysteresisVal;
    private TextView tvButterflyMaxDistanceVal;
    private TextView tvButterflyInvitationTimeoutVal;
    private TextView tvButterflyOverdueGraceVal;
    private TextView tvButterflyForegroundSyncVal;
    private TextView tvButterflyMaxAvailabilityVal;
    private TextView tvButterflyNominalSpeedVal;
    private TextView tvButterflyApproachWindowVal;
    private TextView tvButterflyTacticalRadiusVal;

    // Live Async Metrics Cache (for Screen Modules & Root Dashboard)
    private volatile int cachedRosterCount = -1;
    private volatile int cachedSafeZoneCount = -1;
    private volatile int cachedHistoryCount = -1;
    private TextView badgeRosterTv;
    private TextView badgeZonesTv;
    private TextView badgeHistoryTv;
    private TextView badgeHealthTv;
    private TextView badgeProfileTv;

    // Permissions Hub Live Bindings
    private View permissionsHubHeaderView;
    private TextView tvPermissionsSummaryVal;
    private TextView badgePermissionsTv;
    private boolean isRefreshingPermissionToggles = false;

    private static class PermissionToggleBinding {
        final com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.PermissionGateSpec spec;
        final androidx.appcompat.widget.SwitchCompat toggleSwitch;
        final TextView tvStatus;
        PermissionToggleBinding(
                com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.PermissionGateSpec spec,
                androidx.appcompat.widget.SwitchCompat toggleSwitch,
                TextView tvStatus) {
            this.spec = spec;
            this.toggleSwitch = toggleSwitch;
            this.tvStatus = tvStatus;
        }
    }
    private final List<PermissionToggleBinding> permissionToggleBindings = new ArrayList<>();
    private androidx.appcompat.widget.SwitchCompat masterDefaultPermSwitch = null;
    private TextView masterDefaultPermStatusTv = null;
    private TextView[] permissionFilterPills = null;
    private LinearLayout sec1CardRef = null;
    private LinearLayout sec2CardRef = null;
    private LinearLayout sec3CardRef = null;
    private LinearLayout sec4CardRef = null;

    public void selectPermissionFilter(int filterIdx) {
        if (permissionFilterPills == null || permissionFilterPills.length < 5) return;
        for (int j = 0; j < 5; j++) {
            boolean sel = (j == filterIdx);
            if (permissionFilterPills[j] != null) {
                permissionFilterPills[j].setTextColor(sel ? Color.WHITE : getTextColor());
                permissionFilterPills[j].setBackground(getSolidDrawable(sel ? getGradientStart() : getCardColor(), scaleRadius(16)));
            }
        }
        if (sec1CardRef != null) sec1CardRef.setVisibility(filterIdx == 0 || filterIdx == 1 ? View.VISIBLE : View.GONE);
        if (sec2CardRef != null) sec2CardRef.setVisibility(filterIdx == 0 || filterIdx == 2 ? View.VISIBLE : View.GONE);
        if (sec3CardRef != null) sec3CardRef.setVisibility(filterIdx == 0 || filterIdx == 3 ? View.VISIBLE : View.GONE);
        if (sec4CardRef != null) sec4CardRef.setVisibility(filterIdx == 0 || filterIdx == 4 ? View.VISIBLE : View.GONE);
    }

    // Root Search Matrix Holders
    private LinearLayout rootCategoriesContainer;
    private LinearLayout rootSearchResultsContainer;
    private EditText rootSearchEt;
    private View rootClearSearchBtn;
    private boolean dialogLostFocus = false;

    @Override
    protected View createLayout() {
        if (settingsController == null) {
            settingsController = new SettingsController(this);
            settingsModel = settingsController.loadSettings();
        }
        if (settingsViewModel == null) {
            settingsViewModel = new androidx.lifecycle.ViewModelProvider(this).get(SettingsViewModel.class);
        }
        bindingBridge.clear();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getPrimaryColor());

        // ─── 1. MASTER HEADER MATRIX (Breadcrumb-Aware) ───────────────────────
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        applyUnifiedHeaderBar(header);

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        headerBackBtn = UiArchitect.createBackTriangleButton(
                this, v -> getOnBackPressedDispatcher().onBackPressed(), "Back");
        titleRow.addView(headerBackBtn);

        tvHeaderTitle = new TextView(this);
        tvHeaderTitle.setText("SETTINGS & CONTROL HUB");
        tvHeaderTitle.setTextColor(getGradientOverlayText());
        tvHeaderTitle.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_HEADER"));
        tvHeaderTitle.setTypeface(null, Typeface.BOLD);
        tvHeaderTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
        titleRow.addView(tvHeaderTitle);

        // Unified Header Icons: same size, aligned, logical order: Theme -> Reset -> Help (?)
        titleRow.addView(UiArchitect.createHeaderActionIcon(
                this,
                isDarkTheme() ? android.R.drawable.ic_menu_day : android.R.drawable.ic_menu_recent_history,
                "Toggle Theme",
                v -> {
                    ThemeManager.cycleNextAestheticTheme(this);
                    onPreferenceUpdated(RegistryManager.KEY_SYSTEM_DEFAULT_THEME);
                    onPreferenceUpdated(RegistryManager.KEY_THEME_ID);
                    safeRecreate();
                }));

        titleRow.addView(UiArchitect.createHeaderActionIcon(
                this,
                android.R.drawable.ic_menu_rotate,
                "Restore Recommended Defaults",
                v -> promptRestoreDefaults()));

        UiArchitect.attachHeaderEndControls(this, titleRow);

        header.addView(titleRow);

        tvHeaderSubtitle = new TextView(this);
        tvHeaderSubtitle.setText("Android OS Hierarchical Settings · jFindMe Control Matrix");
        tvHeaderSubtitle.setTextColor(getGradientOverlayText());
        tvHeaderSubtitle.setAlpha(0.85f);
        tvHeaderSubtitle.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_SUB"));
        header.addView(tvHeaderSubtitle);

        root.addView(header);

        // ─── 2. HIERARCHICAL VIEW FLIPPER & NAVIGATOR ─────────────────────────
        pageFlipper = new android.widget.ViewFlipper(this);
        LinearLayout.LayoutParams flipperLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f);
        root.addView(pageFlipper, flipperLp);

        navigator = new SettingsPageNavigator(pageFlipper, tvHeaderTitle, tvHeaderSubtitle);
        navigator.setRootPage(
            "ROOT",
            "SETTINGS & CONTROL HUB",
            "Android OS Hierarchical Settings · 11 Master Categories",
            buildRootDashboardPage(),
            new SettingsPageNavigator.SettingsPageLifecycle() {
                @Override public void onPageResume() { refreshAllBindings(); }
                @Override public void onPermissionResult() { refreshPermissionToggleStates(); refreshAllBindings(); }
                @Override public void onRefreshSummaries() { refreshAllBindings(); }
            }
        );

        // Register Back Dispatcher for clean Level 3 -> 2 -> 1 -> 0 -> Exit popping
        if (settingsBackCallback == null) {
            settingsBackCallback = new androidx.activity.OnBackPressedCallback(true) {
                @Override
                public void handleOnBackPressed() {
                    if (navigator != null && navigator.popPage()) {
                        return;
                    }
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            };
            getOnBackPressedDispatcher().addCallback(this, settingsBackCallback);
        } else {
            settingsBackCallback.setEnabled(true);
        }

        // Resolve initial deep-link route (SCROLL_TO_PERMISSIONS, CATEGORY_ID, ACTIVE_TAB)
        resolveInitialRoute(getIntent());

        // Asynchronously load real-time database badges for Screen Modules
        loadLiveMetricsForScreens();

        return root;
    }

    @Override
    public void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        resolveInitialRoute(intent);
    }

    private final BroadcastReceiver syncBroadcastReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            String action = intent.getAction();
            if (com.jdroidx.jfindme.engine.alert.NotificationPolicyController.ACTION_NOTIFICATION_POLICY_CHANGED.equals(action) ||
                "ACTION_ROSTER_REFRESH".equals(action)) {
                if (navigator != null) {
                    navigator.notifyRefreshAll();
                }
                refreshPermissionToggleStates();
                refreshAllBindings();
            }
        }
    };

    @Override
    protected void onResume() {
        super.onResume();
        if (navigator != null) {
            navigator.dispatchOnResume();
        }
        refreshPermissionToggleStates();
        try {
            IntentFilter filter = new IntentFilter();
            filter.addAction(com.jdroidx.jfindme.engine.alert.NotificationPolicyController.ACTION_NOTIFICATION_POLICY_CHANGED);
            filter.addAction("ACTION_ROSTER_REFRESH");
            com.jdroidx.jfindme.platform.PlatformCompatibilityGateway.registerReceiverCompat(this, syncBroadcastReceiver, filter, false);
            androidx.localbroadcastmanager.content.LocalBroadcastManager.getInstance(this)
                .registerReceiver(syncBroadcastReceiver, new IntentFilter("ACTION_ROSTER_REFRESH"));
        } catch (Exception ignored) {}
    }

    @Override
    protected void onPause() {
        super.onPause();
        try {
            unregisterReceiver(syncBroadcastReceiver);
        } catch (Exception ignored) {}
        try {
            androidx.localbroadcastmanager.content.LocalBroadcastManager.getInstance(this)
                .unregisterReceiver(syncBroadcastReceiver);
        } catch (Exception ignored) {}
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (!hasFocus) {
            dialogLostFocus = true;
        } else if (dialogLostFocus) {
            dialogLostFocus = false;
            onPreferenceUpdated(null);
            refreshPermissionToggleStates();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @androidx.annotation.NonNull String[] permissions, @androidx.annotation.NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (navigator != null) {
            navigator.dispatchOnPermissionResult();
        }
        refreshPermissionToggleStates();
    }

    // ========================================================================
    // 🏛️ OOPS MVC STATE RETENTION (Configuration Change & Screen Orientation Sync)
    // ========================================================================

    private static final String KEY_SETTINGS_CATEGORY_ID = "settings_saved_category_id";
    private static final String KEY_SETTINGS_SUB_HEADING_ID = "settings_saved_sub_heading_id";
    private static final String KEY_SETTINGS_SEARCH_QUERY = "settings_saved_search_query";
    private static final String KEY_SETTINGS_SCROLL_Y = "settings_saved_scroll_y";
    private static final String KEY_SETTINGS_SOURCE_SCREEN = "settings_saved_source_screen";

    @Override
    protected void onSaveCurrentState(Bundle outState) {
        if (outState == null) return;
        if (activeSourceScreenFilter != null && !activeSourceScreenFilter.isEmpty()) {
            outState.putString(KEY_SETTINGS_SOURCE_SCREEN, activeSourceScreenFilter);
        }
        if (navigator != null) {
            String cat = navigator.getActiveCategoryId();
            String sub = navigator.getActiveSubHeadingId();
            int scroll = navigator.getTopScrollY();
            if (cat != null) outState.putString(KEY_SETTINGS_CATEGORY_ID, cat);
            if (sub != null) outState.putString(KEY_SETTINGS_SUB_HEADING_ID, sub);
            if (scroll > 0) outState.putInt(KEY_SETTINGS_SCROLL_Y, scroll);
        }
        if (rootSearchEt != null && rootSearchEt.getText() != null) {
            String q = rootSearchEt.getText().toString();
            if (!q.trim().isEmpty()) {
                outState.putString(KEY_SETTINGS_SEARCH_QUERY, q);
            }
        }
    }

    @Override
    protected void onUiRebuilt(Bundle savedState) {
        if (savedState == null) return;

        String savedSourceScreen = savedState.getString(KEY_SETTINGS_SOURCE_SCREEN, null);
        if (savedSourceScreen != null && !savedSourceScreen.trim().isEmpty()) {
            applySourceScreenFilter(savedSourceScreen);
        } else {
            applySourceScreenFilter(null);
        }

        // 1. Restore search query
        String query = savedState.getString(KEY_SETTINGS_SEARCH_QUERY, null);
        if (query != null && !query.trim().isEmpty() && rootSearchEt != null) {
            rootSearchEt.setText(query);
            applyGlobalSearchFilter(query);
        }

        // 2. Restore hierarchical navigation state (Category & Sub-Heading)
        String catId = savedState.getString(KEY_SETTINGS_CATEGORY_ID, null);
        String subId = savedState.getString(KEY_SETTINGS_SUB_HEADING_ID, null);
        final int scrollY = savedState.getInt(KEY_SETTINGS_SCROLL_Y, 0);

        if (catId != null && !catId.isEmpty() && !"ROOT".equals(catId)) {
            navigator.popToRoot();
            openCategoryPage(catId, subId, false);
            if (scrollY > 0 && navigator != null) {
                navigator.restoreTopScrollY(scrollY);
            }
        } else if (scrollY > 0 && navigator != null) {
            navigator.restoreTopScrollY(scrollY);
        }
    }

    /**
     * Deep-Link Router preserving 100% backward compatibility for PrivacyActivity, NotifActivity, and MapActivity.
     */
    private void resolveInitialRoute(Intent intent) {
        if (intent == null || navigator == null) return;
        String categoryId = intent.getStringExtra("CATEGORY_ID");
        String subHeadingId = intent.getStringExtra("SUB_HEADING_ID");

        if (intent.getBooleanExtra("SCROLL_TO_PERMISSIONS", false)) {
            categoryId = SettingsHierarchyRegistry.CATEGORY_PERMISSIONS;
            intent.removeExtra("SCROLL_TO_PERMISSIONS");
        } else if (categoryId == null) {
            String startTab = intent.getStringExtra("ACTIVE_TAB");
            if (startTab == null) startTab = intent.getStringExtra("EXTRA_ACTIVE_TAB");
            if (startTab == null) startTab = intent.getStringExtra("SELECT_TAB");
            if (startTab == null && intent.getIntExtra("ACTIVE_TAB_INDEX", -1) == 1) {
                startTab = "SCREENS";
            }
            if ("SCREENS".equalsIgnoreCase(startTab)) {
                categoryId = SettingsHierarchyRegistry.CATEGORY_SCREEN_MODULES;
            }
        }

        if (categoryId != null && !categoryId.isEmpty()) {
            intent.removeExtra("CATEGORY_ID");
            intent.removeExtra("SUB_HEADING_ID");
            intent.removeExtra("ACTIVE_TAB");
            intent.removeExtra("EXTRA_ACTIVE_TAB");
            navigator.popToRoot();
            openCategoryPage(categoryId, subHeadingId);
            return;
        }

        String sourceScreen = intent.getStringExtra("SOURCE_SCREEN");
        if (sourceScreen != null && !sourceScreen.trim().isEmpty()) {
            intent.removeExtra("SOURCE_SCREEN");
            navigator.popToRoot();
            applySourceScreenFilter(sourceScreen);
        }
    }

    private void refreshAllBindings() {
        if (settingsController != null) {
            settingsModel = settingsController.loadSettings();
        }
        bindingBridge.refreshAll();
    }

    private void onPreferenceUpdated(String prefKey) {
        if (settingsController != null) {
            settingsModel = settingsController.loadSettings();
        }
        if (prefKey != null) {
            bindingBridge.notifyKeyChanged(prefKey);
        } else {
            bindingBridge.refreshAll();
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // 🏠 LEVEL 0: MASTER SETTINGS DASHBOARD (Android OS Heading Items + Search)
    // ──────────────────────────────────────────────────────────────────────────

    private View buildRootDashboardPage() {
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int setPad = getResponsivePaddingQuota();
        content.setPadding(setPad * 2, setPad, setPad * 2, setPad * 4);

        // 🔍 Global Multi-Keyword Search Box
        LinearLayout searchBox = new LinearLayout(this);
        searchBox.setOrientation(LinearLayout.HORIZONTAL);
        searchBox.setGravity(Gravity.CENTER_VERTICAL);
        searchBox.setBackground(getSolidDrawable(getCardColor(), scaleRadius(24)));
        searchBox.setPadding(scale(22), scale(8), scale(18), scale(8));
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchLp.setMargins(0, 0, 0, scale(18));
        searchBox.setLayoutParams(searchLp);

        ImageView searchIcon = new ImageView(this);
        searchIcon.setImageResource(android.R.drawable.ic_menu_search);
        searchIcon.setColorFilter(getSecondaryTextColor());
        int searchBoxIconSize = UiArchitect.getResponsiveIconSize(this, "ICON_TINY");
        searchBox.addView(searchIcon, new LinearLayout.LayoutParams(searchBoxIconSize, searchBoxIconSize));

        rootSearchEt = new EditText(this);
        rootSearchEt.setHint("Search settings, permissions, notifications, jobs...");
        rootSearchEt.setTextColor(getTextColor());
        rootSearchEt.setHintTextColor(getSecondaryTextColor());
        rootSearchEt.setBackgroundColor(Color.TRANSPARENT);
        rootSearchEt.setSingleLine(true);
        rootSearchEt.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_LABEL"));
        rootSearchEt.setPadding(scale(16), 0, scale(12), 0);
        rootSearchEt.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
        searchBox.addView(rootSearchEt);

        ImageView clearBtn = new ImageView(this);
        clearBtn.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
        clearBtn.setColorFilter(getSecondaryTextColor());
        clearBtn.setVisibility(View.GONE);
        clearBtn.setOnClickListener(v -> rootSearchEt.setText(""));
        rootClearSearchBtn = clearBtn;
        int clearIconSize = UiArchitect.getResponsiveIconSize(this, "ICON_TINY");
        searchBox.addView(clearBtn, new LinearLayout.LayoutParams(clearIconSize, clearIconSize));

        content.addView(searchBox);

        rootFilterBanner = new TextView(this);
        rootFilterBanner.setTextColor(getGradientStart());
        rootFilterBanner.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_SUB"));
        rootFilterBanner.setTypeface(null, Typeface.BOLD);
        rootFilterBanner.setPadding(scale(22), scale(14), scale(22), scale(14));
        rootFilterBanner.setBackground(getSolidDrawable(getCardColor(), scaleRadius(18)));
        LinearLayout.LayoutParams filterBannerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        filterBannerLp.setMargins(0, 0, 0, scale(16));
        rootFilterBanner.setLayoutParams(filterBannerLp);
        rootFilterBanner.setVisibility(View.GONE);
        rootFilterBanner.setOnClickListener(v -> applySourceScreenFilter(null));
        content.addView(rootFilterBanner);

        rootCategoriesContainer = new LinearLayout(this);
        rootCategoriesContainer.setOrientation(LinearLayout.VERTICAL);
        populateRootCategories(activeSourceScreenFilter);
        content.addView(rootCategoriesContainer);

        rootSearchResultsContainer = new LinearLayout(this);
        rootSearchResultsContainer.setOrientation(LinearLayout.VERTICAL);
        rootSearchResultsContainer.setVisibility(View.GONE);
        content.addView(rootSearchResultsContainer);

        rootSearchEt.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyGlobalSearchFilter(s != null ? s.toString() : "");
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        scroll.addView(content);
        return scroll;
    }

    private void applySourceScreenFilter(String sourceScreen) {
        activeSourceScreenFilter = (sourceScreen != null && !sourceScreen.trim().isEmpty())
                ? sourceScreen.trim()
                : null;
        populateRootCategories(activeSourceScreenFilter);
        if (rootSearchEt != null && rootSearchEt.getText() != null
                && !rootSearchEt.getText().toString().trim().isEmpty()) {
            applyGlobalSearchFilter(rootSearchEt.getText().toString());
        }
    }

    private void populateRootCategories(String sourceScreen) {
        if (rootCategoriesContainer == null) return;
        rootCategoriesContainer.removeAllViews();

        SettingsHierarchyRegistry.ScreenFilterSpec filterSpec =
                SettingsHierarchyRegistry.getScreenFilterSpec(sourceScreen);

        if (rootFilterBanner != null) {
            if (filterSpec != null) {
                rootFilterBanner.setText("🎯 Filtered for: " + filterSpec.getScreenLabel() + " · Tap to Show All");
                rootFilterBanner.setVisibility(View.VISIBLE);
            } else {
                rootFilterBanner.setVisibility(View.GONE);
            }
        }
        if (rootSearchEt != null) {
            rootSearchEt.setHint(filterSpec != null
                    ? "Search within " + filterSpec.getScreenLabel() + "..."
                    : "Search settings, permissions, notifications, jobs...");
        }

        for (SettingsHierarchyRegistry.CategorySpec cat : SettingsHierarchyRegistry.getCategories()) {
            if (filterSpec != null && !filterSpec.getCategoryIds().contains(cat.getId())) {
                continue;
            }
            View card = PreferenceViewFactory.createCategoryCard(
                this,
                bindingBridge,
                cat.getId(),
                cat.getTitle(),
                cat.getIconRes(),
                () -> cat.getSummaryEvaluator().invoke(this),
                () -> cat.getBadgeEvaluator().invoke(this),
                v -> openCategoryPage(cat.getId(), null)
            );
            rootCategoriesContainer.addView(card);
        }
    }

    private void applyGlobalSearchFilter(String rawQuery) {
        String q = rawQuery != null ? rawQuery.trim().toLowerCase(Locale.US) : "";
        if (rootClearSearchBtn != null) {
            rootClearSearchBtn.setVisibility(q.isEmpty() ? View.GONE : View.VISIBLE);
        }
        if (q.isEmpty()) {
            rootCategoriesContainer.setVisibility(View.VISIBLE);
            rootSearchResultsContainer.setVisibility(View.GONE);
            rootSearchResultsContainer.removeAllViews();
            return;
        }

        rootCategoriesContainer.setVisibility(View.GONE);
        rootSearchResultsContainer.setVisibility(View.VISIBLE);
        rootSearchResultsContainer.removeAllViews();

        SettingsHierarchyRegistry.ScreenFilterSpec activeFilterSpec =
                SettingsHierarchyRegistry.getScreenFilterSpec(activeSourceScreenFilter);

        int hits = 0;
        for (SettingsHierarchyRegistry.SearchEntry entry : SettingsHierarchyRegistry.getGlobalSearchEntries()) {
            if (activeFilterSpec != null && !activeFilterSpec.getCategoryIds().contains(entry.getCategoryId())) {
                continue;
            }
            String hay = (entry.getTitle() + " " + entry.getSubtitle() + " " + entry.getKeywords()).toLowerCase(Locale.US);
            if (hay.contains(q)) {
                hits++;
                SettingsHierarchyRegistry.CategorySpec cat = SettingsHierarchyRegistry.getCategoryById(entry.getCategoryId());
                int icon = cat != null ? cat.getIconRes() : com.jdroidx.jfindme.R.drawable.ic_settings_gears;
                View hitCard = PreferenceViewFactory.createCategoryCard(
                    this,
                    null,
                    "SEARCH_" + hits,
                    entry.getTitle(),
                    icon,
                    entry::getSubtitle,
                    () -> cat != null ? cat.getTitle().split(" ")[0].toUpperCase(Locale.US) : "MATCH",
                    v -> openCategoryPage(entry.getCategoryId(), entry.getSubHeadingId())
                );
                rootSearchResultsContainer.addView(hitCard);
            }
        }

        if (hits == 0) {
            View empty = UiArchitect.createEmptyStateCard(
                this,
                "No Matching Settings Found",
                "Try searching for 'GPS', 'Butterfly', 'Haptic', 'PIN', 'OEM', or 'SQLite'.",
                android.R.drawable.ic_menu_search,
                "CLEAR SEARCH",
                () -> { if (rootSearchEt != null) rootSearchEt.setText(""); }
            );
            rootSearchResultsContainer.addView(empty);
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // 📂 LEVEL 1 & LEVEL 2 CATEGORY ROUTER & BUILDERS
    // ──────────────────────────────────────────────────────────────────────────

    private void openCategoryPage(String categoryId, String subHeadingId) {
        openCategoryPage(categoryId, subHeadingId, true);
    }

    private void openCategoryPage(String categoryId, String subHeadingId, boolean animate) {
        SettingsHierarchyRegistry.CategorySpec cat = SettingsHierarchyRegistry.getCategoryById(categoryId);
        if (cat == null) return;

        View pageView;
        SettingsPageNavigator.SettingsPageLifecycle lifecycle = null;

        switch (categoryId) {
            case SettingsHierarchyRegistry.CATEGORY_PERMISSIONS:
                pageView = buildPermissionsCategoryPage();
                lifecycle = new SettingsPageNavigator.SettingsPageLifecycle() {
                    @Override public void onPageResume() { refreshPermissionToggleStates(); }
                    @Override public void onPermissionResult() { refreshPermissionToggleStates(); }
                    @Override public void onRefreshSummaries() { bindingBridge.refreshAll(); }
                };
                break;
            case SettingsHierarchyRegistry.CATEGORY_NOTIFICATIONS:
                pageView = buildNotificationsCategoryPage();
                lifecycle = new SettingsPageNavigator.SettingsPageLifecycle() {
                    @Override public void onPageResume() { bindingBridge.refreshAll(); }
                    @Override public void onPermissionResult() { bindingBridge.refreshAll(); }
                    @Override public void onRefreshSummaries() { bindingBridge.refreshAll(); }
                };
                break;
            case SettingsHierarchyRegistry.CATEGORY_SECURITY_IDENTITY:
                pageView = buildSecurityCategoryPage();
                break;
            case SettingsHierarchyRegistry.CATEGORY_LOCATION_CADENCE:
                pageView = buildLocationCategoryPage();
                break;
            case SettingsHierarchyRegistry.CATEGORY_GEOFENCING:
                pageView = buildGeofencingPage();
                break;
            case SettingsHierarchyRegistry.CATEGORY_RAG_THRESHOLDS:
                pageView = buildRagThresholdsPage();
                break;
            case SettingsHierarchyRegistry.CATEGORY_BUTTERFLY_POINT:
                pageView = buildButterflyCategoryPage();
                break;
            case SettingsHierarchyRegistry.CATEGORY_EMERGENCY_SOS:
                pageView = buildSosCategoryPage();
                break;
            case SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER:
                pageView = buildVaultSparkCategoryPage();
                break;
            case SettingsHierarchyRegistry.CATEGORY_MAP_AESTHETICS:
                pageView = buildMapAestheticsPage();
                break;
            case SettingsHierarchyRegistry.CATEGORY_SCREEN_MODULES:
                pageView = buildScreenModulesCategoryPage();
                break;
            default:
                return;
        }

        navigator.pushPage(categoryId, categoryId, null, cat.getTitle().toUpperCase(Locale.US), "Settings > " + cat.getTitle(), pageView, lifecycle, animate);

        if (subHeadingId != null && !subHeadingId.isEmpty()) {
            openSubHeadingDirect(categoryId, subHeadingId, animate);
        }
    }

    private void openSubHeadingDirect(String categoryId, String subHeadingId) {
        openSubHeadingDirect(categoryId, subHeadingId, true);
    }

    private void openSubHeadingDirect(String categoryId, String subHeadingId, boolean animate) {
        if (SettingsHierarchyRegistry.CATEGORY_PERMISSIONS.equals(categoryId)) {
            openPermissionSubPage(subHeadingId, animate);
            return;
        } else if (SettingsHierarchyRegistry.CATEGORY_NOTIFICATIONS.equals(categoryId)) {
            openNotificationSubPage(subHeadingId, animate);
        } else if (SettingsHierarchyRegistry.CATEGORY_SECURITY_IDENTITY.equals(categoryId)) {
            openSecuritySubPage(subHeadingId, animate);
        } else if (SettingsHierarchyRegistry.CATEGORY_LOCATION_CADENCE.equals(categoryId)) {
            openLocationSubPage(subHeadingId, animate);
        } else if (SettingsHierarchyRegistry.CATEGORY_GEOFENCING.equals(categoryId)) {
            openGeofenceSubPage(subHeadingId, animate);
        } else if (SettingsHierarchyRegistry.CATEGORY_RAG_THRESHOLDS.equals(categoryId)) {
            openRagSubPage(subHeadingId, animate);
        } else if (SettingsHierarchyRegistry.CATEGORY_BUTTERFLY_POINT.equals(categoryId)) {
            openButterflySubPage(subHeadingId, animate);
        } else if (SettingsHierarchyRegistry.CATEGORY_EMERGENCY_SOS.equals(categoryId)) {
            openSosSubPage(subHeadingId, animate);
        } else if (SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER.equals(categoryId)) {
            if ("SUB_JOBS".equals(subHeadingId)) {
                BackgroundJobsConfigDialog.show(this, this::refreshAllBindings);
            } else {
                openVaultSubPage(subHeadingId, animate);
            }
        } else if (SettingsHierarchyRegistry.CATEGORY_MAP_AESTHETICS.equals(categoryId)) {
            openMapAestheticsSubPage(subHeadingId, animate);
        } else if (SettingsHierarchyRegistry.CATEGORY_SCREEN_MODULES.equals(categoryId)) {
            openScreenModulesSubPage(subHeadingId, animate);
        }
    }

    private LinearLayout wrapInScrollPage(ScrollView[] outScroll) {
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int setPad = getResponsivePaddingQuota();
        content.setPadding(setPad * 2, setPad, setPad * 2, setPad * 4);
        scroll.addView(content);
        if (outScroll != null && outScroll.length > 0) outScroll[0] = scroll;
        return content;
    }

    private LinearLayout.LayoutParams stdItemLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, scale(8), 0, scale(8));
        return lp;
    }

    // ─── CAT 01: PERMISSIONS HUB (Heading -> Sub-Headings -> Gate Toggles) ────

    private View buildPermissionsCategoryPage() {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout content = wrapInScrollPage(holder);
        LinearLayout.LayoutParams lp = stdItemLp();

        content.addView(PreferenceViewFactory.createSubSectionHeader(this, "MASTER PERMISSION CONTROLS"));

        // ⚙️ Master Switch: Set Default Permissions (Baseline Profile)
        content.addView(PreferenceViewFactory.createBoundSwitchCard(
            this, bindingBridge, "pref_default_permissions_profile",
            "⚙️ Set Default Permissions",
            "Enables curated Must-Have permissions (Location, Background, Phone Network, Safety Sharing) and clears custom overrides.",
            Color.parseColor("#1565C0"),
            () -> com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.isDefaultPermissionsActive(this),
            (sw, isChecked, g) -> {
                com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.applyDefaultPermissions(this);
                refreshPermissionToggleStates();
                bindingBridge.refreshAll();
                UiArchitect.showSlideNotificationBanner(this, "Default Permissions Profile",
                    isChecked ? "Recommended baseline permissions applied." : "Custom permissions profile active.", false, 2000, null, null);
            }
        ));

        // 🛡️ Live Status Hero Summary Card
        LinearLayout heroCard = new LinearLayout(this);
        heroCard.setOrientation(LinearLayout.VERTICAL);
        UiArchitect.applyCard(this, heroCard, "CARD_STANDARD");
        heroCard.setPadding(scale(16), scale(14), scale(16), scale(14));

        TextView tvHeroTitle = new TextView(this);
        tvHeroTitle.setText("🛡️ Live Gate Status");
        tvHeroTitle.setTypeface(null, Typeface.BOLD);
        tvHeroTitle.setTextColor(getTextColor());
        tvHeroTitle.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_BODY"));
        heroCard.addView(tvHeroTitle);

        TextView tvHeroSummary = new TextView(this);
        tvHeroSummary.setText(com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.getDynamicSummary(this));
        tvHeroSummary.setTextColor(getSecondaryTextColor());
        tvHeroSummary.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_MINI"));
        tvHeroSummary.setPadding(0, scale(4), 0, scale(8));
        heroCard.addView(tvHeroSummary);

        if (!com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.hasMandatoryPermissions(this)) {
            android.widget.Button btnGrant = new android.widget.Button(this);
            btnGrant.setText("⚡ GRANT ALL MISSING MANDATORY GATES");
            btnGrant.setBackgroundColor(Color.parseColor("#C62828"));
            btnGrant.setTextColor(Color.WHITE);
            btnGrant.setTypeface(null, Typeface.BOLD);
            btnGrant.setOnClickListener(v -> com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.requestMandatoryBatch(this, 999));
            heroCard.addView(btnGrant);
        }
        content.addView(heroCard, lp);

        content.addView(PreferenceViewFactory.createSubSectionHeader(this, "PERMISSION CATEGORIES (HEADING -> SUB-HEADING -> EDIT)"));

        // Sub 01A: Essential Requirements
        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_PERMISSIONS,
            "Essential App Requirements",
            com.jdroidx.jfindme.R.drawable.ic_privacy_lock,
            () -> "Approximate Location & Phone Network (2 Gates - Must Stay ON)",
            () -> {
                boolean active = com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.hasMandatoryPermissions(this);
                return active ? "2/2 ACTIVE" : "ACTION REQ";
            },
            v -> openPermissionSubPage("SUB_MANDATORY")
        ));

        // Sub 01B: 24/7 Background Protection
        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_PERMISSIONS,
            "24/7 Background Protection",
            com.jdroidx.jfindme.R.drawable.ic_device_health,
            () -> "Always-on location, Battery saver bypass & Clean-up protection (5 Gates)",
            () -> "5 GATES",
            v -> openPermissionSubPage("SUB_OEM")
        ));

        // Sub 01C: Recommended Safety Sharing
        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_PERMISSIONS,
            "Recommended Safety Sharing",
            com.jdroidx.jfindme.R.drawable.ic_nav_map,
            () -> "Live sharing, Travel history, Safe zones & Cloud backup (6 Gates)",
            () -> "6 GATES",
            v -> openPermissionSubPage("SUB_ACL")
        ));

        // Sub 01D: Extra Features & Sensors
        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_PERMISSIONS,
            "Extra Features & Sensors",
            android.R.drawable.ic_menu_camera,
            () -> "Driving GPS, Camera, Photos, Bluetooth, Emergency Siren (9 Gates)",
            () -> "9 GATES",
            v -> openPermissionSubPage("SUB_OPTIONAL")
        ));

        return holder[0];
    }

    private void openPermissionSubPage(String subId) {
        openPermissionSubPage(subId, true);
    }

    private void openPermissionSubPage(String subId, boolean animate) {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout content = wrapInScrollPage(holder);
        LinearLayout.LayoutParams lp = stdItemLp();
        String subTitle;
        String desc;
        com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.UserFacingTier tier;

        if ("SUB_MANDATORY".equals(subId)) {
            subTitle = "Essential App Requirements";
            desc = "These basic permissions are required for jFindMe to locate this device. They must stay active.";
            tier = com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.UserFacingTier.ESSENTIAL_MANDATORY;
        } else if ("SUB_OEM".equals(subId)) {
            subTitle = "24/7 Background Protection";
            desc = "Keeps location tracking alive when your phone screen locks or turns off, protecting against phone battery cleaners.";
            tier = com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.UserFacingTier.BACKGROUND_PROTECTION;
        } else if ("SUB_ACL".equals(subId)) {
            subTitle = "Recommended Safety Sharing";
            desc = "Turned ON by default to keep you and your family safe, connected, and alerted with live sharing & safe zones.";
            tier = com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.UserFacingTier.SAFETY_RECOMMENDED;
        } else {
            subTitle = "Extra Features & Sensors";
            desc = "Optional sensors and features you can turn on whenever you need them for driving, camera, audio, or bluetooth.";
            tier = com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.UserFacingTier.EXTRA_FEATURES;
        }

        content.addView(PreferenceViewFactory.createSubSectionHeader(this, subTitle.toUpperCase()));
        TextView tvSub = new TextView(this);
        tvSub.setText(desc);
        tvSub.setTextColor(getSecondaryTextColor());
        tvSub.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_MINI"));
        tvSub.setPadding(scale(10), 0, scale(10), scale(12));
        content.addView(tvSub);

        appendUserFacingSectionGroup(content, tier, lp);

        navigator.pushPage(subId, SettingsHierarchyRegistry.CATEGORY_PERMISSIONS, subId, subTitle, "Permissions > " + subTitle, holder[0], new SettingsPageNavigator.SettingsPageLifecycle() {
            @Override public void onPageResume() { refreshPermissionToggleStates(); }
            @Override public void onPermissionResult() { refreshPermissionToggleStates(); }
            @Override public void onRefreshSummaries() { bindingBridge.refreshAll(); }
        }, animate);
    }

    private void openPermissionTierPage(String subTitle, com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.PermissionTier tier) {
        java.util.List<com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.PermissionGateSpec> specs =
            com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.getSpecsByTier(tier);
        if (tier == com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.PermissionTier.MANDATORY) {
            openPermissionSubPage("SUB_MANDATORY");
        } else if (tier == com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.PermissionTier.BACKGROUND_OEM) {
            openPermissionSubPage("SUB_OEM");
        } else if (tier == com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.PermissionTier.IN_APP_ACL) {
            openPermissionSubPage("SUB_ACL");
        } else {
            openPermissionSubPage("SUB_OPTIONAL");
        }
    }

    // ─── CAT 02: NOTIFICATIONS HUB (Heading -> Sub-Headings -> Policy Switches)

    private View buildNotificationsCategoryPage() {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout content = wrapInScrollPage(holder);
        LinearLayout.LayoutParams lp = stdItemLp();
        com.jdroidx.jfindme.engine.alert.NotificationPolicyController ctrl =
            com.jdroidx.jfindme.engine.alert.NotificationPolicyController.getInstance(this);

        content.addView(PreferenceViewFactory.createSubSectionHeader(this, "MASTER NOTIFICATION CONTROLS"));
        
        // 🔕 Master Switch 1: All Notification OFF (Global Hard Kill-Switch)
        content.addView(PreferenceViewFactory.createBoundSwitchCard(
            this, bindingBridge, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_ALL_NOTIFICATIONS_OFF,
            "🔕 All Notification OFF",
            "Global Hard Kill-Switch. Silences 100% of app notifications immediately. Zero alerts will be dispatched.",
            Color.parseColor("#C62828"),
            ctrl::isAllNotificationsOff,
            (sw, isChecked, g) -> {
                ctrl.setAllNotificationsOff(isChecked);
                onPreferenceUpdated(null);
                UiArchitect.showSlideNotificationBanner(this, "Global Notification Shield",
                    isChecked ? "ALL NOTIFICATIONS MUTED (Zero alerts will fire)." : "Notification system re-armed.", false, 2500, null, null);
            }
        ));

        // ⚙️ Master Switch 2: Set Default Notification (Curated Baseline)
        content.addView(PreferenceViewFactory.createBoundSwitchCard(
            this, bindingBridge, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_DEFAULT_NOTIFICATIONS_ENABLED,
            "⚙️ Set Default Notification",
            "Enables curated Must-Have notifications (Auth, SOS, Geofence, Battery, Remote Ring, Anti-Tamper) and silences optional alerts.",
            Color.parseColor("#1565C0"),
            ctrl::isDefaultNotificationsEnabled,
            (sw, isChecked, g) -> {
                ctrl.setDefaultNotifications(isChecked);
                onPreferenceUpdated(null);
                UiArchitect.showSlideNotificationBanner(this, "Default Notification Profile",
                    isChecked ? "Curated Must-Have defaults applied." : "Custom notification profile active.", false, 2000, null, null);
            }
        ));

        content.addView(PreferenceViewFactory.createSubSectionHeader(this, "NOTIFICATION CATEGORIES (HEADING -> SUB-HEADING -> EDIT)"));

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_NOTIFICATIONS,
            "Critical Security & Emergency Alerts",
            android.R.drawable.ic_lock_idle_alarm,
            () -> {
                com.jdroidx.jfindme.engine.alert.NotificationPolicyController c = com.jdroidx.jfindme.engine.alert.NotificationPolicyController.getInstance(this);
                if (c.isAllNotificationsOff()) return "🔕 All Notifications Silenced";
                return "Auth Mandatory · SOS " + (c.isSosOverrideAllowed() ? "ON" : "OFF") + " · GPS & Permission Alerts";
            },
            () -> "PRIORITY 1",
            v -> openNotificationSubPage("SUB_CRITICAL")
        ));

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_NOTIFICATIONS,
            "Tactical Tracking, Geofence & Battery",
            com.jdroidx.jfindme.R.drawable.ic_safe_zone,
            () -> {
                com.jdroidx.jfindme.engine.alert.NotificationPolicyController c = com.jdroidx.jfindme.engine.alert.NotificationPolicyController.getInstance(this);
                if (c.isAllNotificationsOff()) return "🔕 All Notifications Silenced";
                return "Geofence: " + (c.isGeofenceAllowed() ? "ON" : "Silent") + " · Battery: " + (c.isBatteryAllowed() ? "ON" : "OFF") + " · Driving: " + (c.isDrivingSafetyAllowed() ? "ON" : "OFF");
            },
            null,
            v -> openNotificationSubPage("SUB_TACTICAL")
        ));

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_NOTIFICATIONS,
            "Circle, Mesh, Rendezvous & Remote Ring",
            com.jdroidx.jfindme.R.drawable.ic_butterfly_point,
            () -> {
                com.jdroidx.jfindme.engine.alert.NotificationPolicyController c = com.jdroidx.jfindme.engine.alert.NotificationPolicyController.getInstance(this);
                if (c.isAllNotificationsOff()) return "🔕 All Notifications Silenced";
                return "Remote Ring: " + (c.isRemoteRingAllowed() ? "ON" : "OFF") + " · Device Sync: " + (c.isDeviceSharingAllowed() ? "ON" : "OFF") + " · Butterfly: " + (c.isButterflyAllowed() ? "ON" : "OFF");
            },
            null,
            v -> openNotificationSubPage("SUB_MESH")
        ));

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_NOTIFICATIONS,
            "Connectivity, Integrity & Performance",
            com.jdroidx.jfindme.R.drawable.ic_device_health,
            () -> {
                com.jdroidx.jfindme.engine.alert.NotificationPolicyController c = com.jdroidx.jfindme.engine.alert.NotificationPolicyController.getInstance(this);
                if (c.isAllNotificationsOff()) return "🔕 All Notifications Silenced";
                return "Tamper/Root, SIM Swap, Network Drop, Ghost Reminder, OTA Updates & Diagnostics";
            },
            null,
            v -> openNotificationSubPage("SUB_DIAGNOSTIC")
        ));

        content.addView(PreferenceViewFactory.createSubSectionHeader(this, "LIVE INBOX & SAFEZONE SYNC REQUESTS"));
        content.addView(createIconButton("📬 OPEN LIVE SYNC INBOX & ALERTS (NotifActivity)", com.jdroidx.jfindme.R.drawable.ic_nav_notice, true, v -> safeLaunch(NotifActivity.class)), lp);

        return holder[0];
    }

    private void openNotificationSubPage(String subId) {
        openNotificationSubPage(subId, true);
    }

    private void openNotificationSubPage(String subId, boolean animate) {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout content = wrapInScrollPage(holder);
        com.jdroidx.jfindme.engine.alert.NotificationPolicyController ctrl =
            com.jdroidx.jfindme.engine.alert.NotificationPolicyController.getInstance(this);

        String subTitle = "Notification Policies";
        if ("SUB_CRITICAL".equals(subId)) {
            subTitle = "Critical Security & Emergency Alerts";
            content.addView(PreferenceViewFactory.createSubSectionHeader(this, "MANDATORY & EMERGENCY DND OVERRIDE CHANNELS"));
            content.addView(createPolicySwitch(ctrl, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_NOTIF_AUTH_SECURITY,
                "Authentication & Security Intercept (Must-Have Default)",
                "Session handshakes, biometric intercepts, and root defense. Active by default.",
                Color.parseColor("#2E7D32"), true, false));
            content.addView(createPolicySwitch(ctrl, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_ALERT_SOS,
                "Panic SOS Override (Bypasses DND · Must-Have Default)",
                "Highest Priority. Bypasses Android Do-Not-Disturb volume constraints natively.",
                Color.parseColor("#C62828"), true, false));
            content.addView(createPolicySwitch(ctrl, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_ALERT_GPS_OFF,
                "GPS Services Disabled Alert (Must-Have Default)",
                "Critical security failure if Location provider is manually turned off.",
                Color.parseColor("#C62828"), true, false));
            content.addView(createPolicySwitch(ctrl, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_ALERT_PERMS,
                "App Permission Revoked Alert (Must-Have Default)",
                "Detects if tracking Background rights are removed in OS Settings.",
                Color.parseColor("#C62828"), true, false));
        } else if ("SUB_TACTICAL".equals(subId)) {
            subTitle = "Tactical Tracking, Geofence & Battery";
            content.addView(PreferenceViewFactory.createSubSectionHeader(this, "PERIMETER, HAPTIC, BATTERY & DRIVING SENTINELS"));
            content.addView(createPolicySwitch(ctrl, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_NOTIF_GEOFENCE,
                "Geofence Perimeter Breach (Must-Have Default)",
                "Triggers autonomously when a target exits or enters a Safe Zone.",
                Color.parseColor("#7B1FA2"), true, false));
            content.addView(PreferenceViewFactory.createNestedCheckboxOption(
                this, bindingBridge,
                com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_GEOFENCE_PERSISTENT_HAPTIC,
                com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_NOTIF_GEOFENCE,
                "📳 10-Sec Persistent Haptic Alert",
                "[Checked]: Vibrate 10 seconds continuous | [Unchecked]: 1-time short pulse",
                () -> ctrl.getSetting(com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_GEOFENCE_PERSISTENT_HAPTIC, false),
                ctrl::isGeofenceAllowed,
                isChecked -> {
                    ctrl.setSetting(com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_GEOFENCE_PERSISTENT_HAPTIC, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_NOTIFICATIONS);
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, "pref_geofence_local_notif_enabled",
                "Local Device Geofence Sound & Banner (Must-Have Default)",
                "OS alert pops locally on this device when entering/exiting zones.",
                Color.parseColor("#7B1FA2"),
                () -> RegistryManager.isGeofenceLocalNotifEnabled(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setGeofenceLocalNotifEnabled(this, isChecked);
                    ctrl.setSetting(com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_GEOFENCE_LOCAL_NOTIF, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_NOTIFICATIONS);
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, "pref_geofence_fcm_relay_enabled",
                "Cloud FCM Guardian Push Broadcast (Must-Have Default)",
                "Relays boundary crossing events to remote guardian devices.",
                Color.parseColor("#1565C0"),
                () -> RegistryManager.isGeofenceFcmRelayEnabled(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setGeofenceFcmRelayEnabled(this, isChecked);
                    ctrl.setSetting(com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_GEOFENCE_FCM_RELAY, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_NOTIFICATIONS);
                }
            ));
            content.addView(createPolicySwitch(ctrl, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_NOTIF_BATTERY,
                "Battery Critical Warning (Must-Have Default)",
                "Warns Host prior to child device hardware shutdown (<15% / <20%).",
                Color.parseColor("#E65100"), true, false));
            content.addView(createPolicySwitch(ctrl, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_NOTIF_SILENT_FOREGROUND,
                "Silent Sentinel Status (Min Importance · Must-Have Default)",
                "Clamps persistent foreground tracking notification to silent minimum priority.",
                Color.parseColor("#455A64"), true, false));
            content.addView(createPolicySwitch(ctrl, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_NOTIF_DRIVING_SAFETY,
                "Driving, Overspeed & Sudden Stop Alert",
                "Alerts when device enters vehicle motion above speed threshold (5.5m/s) or detects rapid deceleration.",
                Color.parseColor("#F57C00"), false, false));
        } else if ("SUB_MESH".equals(subId)) {
            subTitle = "Circle, Mesh, Rendezvous & Remote Ring";
            content.addView(PreferenceViewFactory.createSubSectionHeader(this, "SOCIAL MESH, QUORUM & LOST DEVICE FINDER"));
            content.addView(createPolicySwitch(ctrl, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_NOTIF_REMOTE_RING,
                "Remote Ring / Find My Device (Must-Have Default)",
                "Plays audible acoustic siren when triggered remotely by guardian to locate misplaced phone.",
                Color.parseColor("#0288D1"), true, false));
            content.addView(createPolicySwitch(ctrl, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_NOTIF_DEVICE_SHARING,
                "Device Sharing & Mesh Sync",
                "Peer pairing, Co-Guardian handshakes and roster synchronization invitations.",
                Color.parseColor("#00838F"), false, false));
            content.addView(createPolicySwitch(ctrl, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_NOTIF_BUTTERFLY,
                "Butterfly Rendezvous & Quorum",
                "Rendezvous points, quorum arrival signals and time extension nudges.",
                Color.parseColor("#AD1457"), false, false));
            content.addView(createPolicySwitch(ctrl, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_NOTIF_CHECKIN_NOSHOW,
                "SafeZone / Butterfly Check-In & No-Show Alert",
                "Notifies when expected circle members fail to check in within the scheduled rendezvous window.",
                Color.parseColor("#8E24AA"), false, false));
        } else {
            subTitle = "Connectivity, Integrity & Performance";
            content.addView(PreferenceViewFactory.createSubSectionHeader(this, "CONNECTIVITY, TAMPER, GHOST & PERFORMANCE TELEMETRY"));
            content.addView(createPolicySwitch(ctrl, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_ALERT_ROOT,
                "Root / Mock GPS / Tamper Detected (Must-Have Default)",
                "Severe Security Compromise alert. Blocks malicious Mock GPS systems.",
                Color.parseColor("#C62828"), true, false));
            content.addView(createPolicySwitch(ctrl, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_NOTIF_SIM_AIRPLANE_TAMPER,
                "SIM Swap & Airplane Mode Tamper (Must-Have Default)",
                "Detects SIM removal or intentional airplane mode disconnection on monitored child devices.",
                Color.parseColor("#D32F2F"), true, false));
            content.addView(createPolicySwitch(ctrl, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_ALERT_NETWORK,
                "Network Timeout / Dropped (>10m)",
                "Absolute loss of signal for more than 10 consecutive minutes.",
                Color.parseColor("#546E7A"), false, false));
            content.addView(createPolicySwitch(ctrl, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_ALERT_POWER,
                "Device Powered Off Alert",
                "Notifies heavily when Target shuts down hardware physically.",
                Color.parseColor("#546E7A"), false, false));
            content.addView(createPolicySwitch(ctrl, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_NOTIF_GHOST_MODE,
                "Ghost Mode Expiry & Reminder Alert",
                "Alerts user prior to scheduled Ghost Mode or location pause expiration.",
                Color.parseColor("#607D8B"), false, false));
            content.addView(createPolicySwitch(ctrl, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_NOTIF_SYNC_QUOTA,
                "Offline Queue & Cloud Sync Quota Alert",
                "Warns when offline telemetry queue exceeds safe retention bounds or Firebase quotas.",
                Color.parseColor("#455A64"), false, false));
            content.addView(createPolicySwitch(ctrl, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_NOTIF_SYSTEM_UPDATES,
                "System Updates & APK Download",
                "In-progress and completed silent APK update downloads.",
                Color.parseColor("#1565C0"), false, false));
            content.addView(createPolicySwitch(ctrl, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_NOTIF_FORENSIC,
                "Forensic Diagnostics Channel",
                "Audit trail and watchdog anomaly notifications.",
                Color.parseColor("#546E7A"), false, false));
            content.addView(createPolicySwitch(ctrl, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_PERF_DB_BLOAT,
                "Database Bloat Warning",
                "Alerts when forensic logs exceed threshold for optimal speed.",
                Color.parseColor("#2E7D32"), false, false));
            content.addView(createPolicySwitch(ctrl, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_PERF_NET_LAG,
                "Network Latency Monitor",
                "Provides visibility into telemetry transmission delays.",
                Color.parseColor("#2E7D32"), false, false));
            content.addView(createPolicySwitch(ctrl, com.jdroidx.jfindme.engine.alert.NotificationPolicyController.PREF_PERF_THERMAL,
                "Thermal Tracking Guard",
                "Warns if continuous GPS causes hardware overheating.",
                Color.parseColor("#2E7D32"), false, false));
        }

        SettingsPageNavigator.SettingsPageLifecycle subLifecycle = new SettingsPageNavigator.SettingsPageLifecycle() {
            @Override public void onPageResume() { bindingBridge.refreshAll(); }
            @Override public void onPermissionResult() { bindingBridge.refreshAll(); }
            @Override public void onRefreshSummaries() { bindingBridge.refreshAll(); }
        };
        navigator.pushPage("NOTIF_" + subId, SettingsHierarchyRegistry.CATEGORY_NOTIFICATIONS, subId, subTitle.toUpperCase(Locale.US), "Settings > Notifications > " + subTitle, holder[0], subLifecycle, animate);
    }

    private View createPolicySwitch(
            com.jdroidx.jfindme.engine.alert.NotificationPolicyController ctrl,
            String prefKey,
            String title,
            String desc,
            int accentColor,
            boolean defaultVal,
            boolean isMandatory) {
        return PreferenceViewFactory.createBoundSwitchCard(
            this, bindingBridge, prefKey, title, desc, accentColor,
            () -> ctrl.getSetting(prefKey, defaultVal),
            (sw, isChecked, guard) -> {
                if (isMandatory && !isChecked) {
                    UiArchitect.showSlideNotificationBanner(this, "Mandatory Policy", title + " is required and remains active.", true, 2800, null, null);
                    guard[0] = true;
                    sw.setChecked(true);
                    guard[0] = false;
                    ctrl.setSetting(prefKey, true);
                    return;
                }
                ctrl.setSetting(prefKey, isChecked);
                onPreferenceUpdated(null);
                UiArchitect.showSlideNotificationBanner(this, title, isChecked ? "Channel ENABLED." : "Channel SILENCED.", false, 2000, null, null);
            }
        );
    }

    // ─── CAT 03: CHILD PROTECTION, CIRCLE IDENTITY & PRIVACY ──────────────────

    private View buildSecurityCategoryPage() {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout content = wrapInScrollPage(holder);

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_SECURITY_IDENTITY,
            "Child Protection & Guardian PIN Locks",
            com.jdroidx.jfindme.R.drawable.ic_privacy_lock,
            () -> (RegistryManager.isChildWardMode(this) ? "Child Lock ON" : "Child Lock OFF") + " · PIN TTL: " + prefs.getInt("pairing_pin_ttl_minutes", 5) + "m",
            () -> RegistryManager.isChildWardMode(this) ? "LOCKED" : null,
            v -> openSecuritySubPage("SUB_LOCK")
        ));

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_SECURITY_IDENTITY,
            "Circle Anchors, Target Ward & Role",
            com.jdroidx.jfindme.R.drawable.ic_family_friends,
            () -> "Target: " + RegistryManager.getPrimeTargetName(this) + " (" + RegistryManager.getPrimeTargetDeviceId(this) + ") · Host: " + RegistryManager.getCircleHostName(this),
            null,
            v -> openSecuritySubPage("SUB_CIRCLE")
        ));

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_SECURITY_IDENTITY,
            "Privacy, Ghost Mode & Redaction Matrix",
            com.jdroidx.jfindme.R.drawable.ic_ghost_mode,
            () -> "Ghost: " + (prefs.getBoolean("ghost_mode", false) ? "ON" : "OFF") + " · 2FA: " + (prefs.getBoolean("2fa_enabled", false) ? "ON" : "OFF") + " · Pause: " + RegistryManager.getLocationPauseDurationMin(this) + "m",
            null,
            v -> openSecuritySubPage("SUB_PRIVACY")
        ));

        return holder[0];
    }

    private void openSecuritySubPage(String subId) {
        openSecuritySubPage(subId, true);
    }

    private void openSecuritySubPage(String subId, boolean animate) {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout content = wrapInScrollPage(holder);
        String subTitle;

        if ("SUB_LOCK".equals(subId)) {
            subTitle = "Child Protection & Guardian PIN";
            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, "child_ward_mode_active",
                "Master Child / Ward Protection (Tamper-Proof)",
                "Locks tracking service & OS location shut-off behind Guardian PIN.",
                0,
                () -> RegistryManager.isChildWardMode(this),
                (sw, isChecked, guard) -> {
                    if (!isChecked) {
                        String storedPin = RegistryManager.getGuardianPin(this);
                        if (storedPin != null && !storedPin.trim().isEmpty()) {
                            showPinPromptForChildMode(sw, guard, storedPin);
                            return;
                        }
                    }
                    RegistryManager.setChildWardMode(this, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_SECURITY_IDENTITY);
                    UiArchitect.showSlideNotificationBanner(this, "Child Safety Mode", isChecked ? "Child protection locked." : "Child mode deactivated.", false, 2500, null, null);
                }
            ));

            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_GUARDIAN_PIN,
                "GUARDIAN MASTER SECURITY PIN",
                com.jdroidx.jfindme.R.drawable.ic_privacy_lock,
                () -> {
                    String p = RegistryManager.getGuardianPin(this);
                    return (p != null && !p.trim().isEmpty()) ? "●●●● (PIN Configured & Active)" : "Not Set (Click to Establish Master PIN)";
                },
                v -> showGuardianMasterPinDialog()
            ));

            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "purge_safety_phrase",
                "MASTER PURGE SAFETY PASSWORD",
                com.jdroidx.jfindme.R.drawable.ic_privacy_lock,
                () -> {
                    String ph = RegistryManager.getPurgeSafetyPhrase(this);
                    return (ph.startsWith("SHA256:") ? "●●●●●●●● (Encrypted)" : ph) + " (Required for factory wipe)";
                },
                v -> showPurgeSafetyPhraseDialog()
            ));

            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pairing_pin_ttl_minutes",
                "PAIRING PIN EXPIRY TTL",
                com.jdroidx.jfindme.R.drawable.ic_location_history,
                () -> "TTL: " + prefs.getInt("pairing_pin_ttl_minutes", 5) + " Min (NIST SP 800-63B pairing countdown)",
                v -> showPinTtlSelectionDialog()
            ));

            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, RegistryManager.KEY_UNLINK_GUARDIAN_PIN_REQUIRED,
                "Enforce Guardian PIN on Unlink",
                "Requires Master Guardian PIN verification before any device can be unlinked from network.",
                0,
                () -> RegistryManager.isUnlinkGuardianPinRequired(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setUnlinkGuardianPinRequired(this, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_SECURITY_IDENTITY);
                }
            ));

            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_GUARDIAN_ROLE_KEYWORDS,
                "GUARDIAN & PARENT ROLE KEYWORDS",
                com.jdroidx.jfindme.R.drawable.ic_privacy_lock,
                () -> "Keywords: " + RegistryManager.getGuardianRoleKeywords(this),
                v -> showGuardianRoleKeywordsDialog()
            ));

            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_CHILD_ROLE_KEYWORDS,
                "CHILD & WARD ROLE KEYWORDS",
                com.jdroidx.jfindme.R.drawable.ic_family_friends,
                () -> "Keywords: " + RegistryManager.getChildRoleKeywords(this),
                v -> showChildRoleKeywordsDialog()
            ));
        } else if ("SUB_CIRCLE".equals(subId)) {
            subTitle = "Circle Anchors & Identity";
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "prime_target_device_id",
                "PRIMARY CHILD / WARD TARGET DEVICE",
                com.jdroidx.jfindme.R.drawable.ic_family_friends,
                () -> "Target ID: " + RegistryManager.getPrimeTargetDeviceId(this) + " (Priority 0 Monitored Ward)",
                v -> showPrimeTargetDeviceDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "prime_target_name",
                "PRIMARY CHILD / WARD TARGET NAME",
                com.jdroidx.jfindme.R.drawable.ic_user_profile,
                () -> "Target Name: " + RegistryManager.getPrimeTargetName(this) + " (Priority 0 Monitored Ward Name)",
                v -> showPrimeTargetNameDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "circle_host_device_id",
                "ROOT CIRCLE HOST DEVICE ID",
                com.jdroidx.jfindme.R.drawable.ic_privacy_lock,
                () -> "Host ID: " + RegistryManager.getCircleHostDeviceId(this) + " (Master Guardian Silicon Anchor)",
                v -> showCircleHostIdDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "circle_host_name",
                "ROOT CIRCLE HOST NAME",
                com.jdroidx.jfindme.R.drawable.ic_user_profile,
                () -> "Host Name: " + RegistryManager.getCircleHostName(this) + " (Circle Authority Anchor)",
                v -> showCircleHostNameDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "active_group",
                "PRIMARY CIRCLE GROUP PARTITION",
                com.jdroidx.jfindme.R.drawable.ic_family_friends,
                () -> "Active Circle: " + RegistryManager.getEffectiveActiveGroup(this) + " (Shared SSOT Group)",
                v -> showActiveCircleGroupDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "role_family",
                "LOCAL DEVICE ROLE IN CIRCLE",
                com.jdroidx.jfindme.R.drawable.ic_user_profile,
                () -> "Assigned Role: " + RegistryManager.getRoleFamily(this, "Master Guardian") + " (Social Authority Tier)",
                v -> showLocalDeviceRoleDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "rtdb_ref_join_timeout_sec",
                "RTDB REFERENCE-JOIN TIMEOUT (SEC)",
                com.jdroidx.jfindme.R.drawable.ic_family_friends,
                () -> "Join Timeout: " + settingsViewModel.getDynamicConfigLong("rtdb_ref_join_timeout_sec", 4L) + "s (Range: 1-15s)",
                v -> showRefJoinTimeoutDialog()
            ));

            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, RegistryManager.KEY_DEFAULT_SHARING_GPS,
                "Default GPS Telemetry on Peer Connect",
                "Initial state for live location tracking during new device sharing wizard (Deny-by-default when OFF).",
                0,
                () -> RegistryManager.getDefaultSharingGps(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setDefaultSharingGps(this, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_SECURITY_IDENTITY);
                }
            ));

            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, RegistryManager.KEY_DEFAULT_SHARING_SOS,
                "Default Emergency SOS on Peer Connect",
                "Initial state for siren override & distress broadcasts during new device sharing wizard.",
                0,
                () -> RegistryManager.getDefaultSharingSos(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setDefaultSharingSos(this, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_SECURITY_IDENTITY);
                }
            ));

            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_FRIEND_DEFAULT_PERM_MASK,
                "FRIENDS DEFAULT PERMISSION MASK",
                com.jdroidx.jfindme.R.drawable.ic_privacy_lock,
                () -> "Mask: " + RegistryManager.getFriendDefaultPermMask(this) + " (0x01=GPS Only, 0x03=GPS+History)",
                v -> {
                    String[] labels = {"0x01 · GPS Only (Strict)", "0x03 · GPS + History", "0x09 · GPS + SafeZone"};
                    String[] vals = {"0x01", "0x03", "0x09"};
                    String cur = RegistryManager.getFriendDefaultPermMask(this);
                    int sel = 0;
                    for (int i = 0; i < vals.length; i++) if (vals[i].equalsIgnoreCase(cur)) sel = i;
                    new android.app.AlertDialog.Builder(this)
                        .setTitle("Friends Default Permission Mask")
                        .setSingleChoiceItems(labels, sel, (d, which) -> {
                            RegistryManager.setFriendDefaultPermMask(this, vals[which]);
                            onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_SECURITY_IDENTITY);
                            d.dismiss();
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
                }
            ));

            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, RegistryManager.KEY_BLOCK_FRIEND_TRANSITIVE_SHARE,
                "Block Transitive Friend Sharing (DIRECT_PAIR_ONLY)",
                "Prevents Friends peers from being shared to third-party devices in Triadic Sharing.",
                0,
                () -> RegistryManager.isBlockFriendTransitiveShare(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setBlockFriendTransitiveShare(this, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_SECURITY_IDENTITY);
                }
            ));

            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, RegistryManager.KEY_STRICT_ROSTER_SCOPE,
                "Strict Connected-Device Roster Isolation",
                "Enforces getConnectedDeviceIds() scoping across all trees, popups, and ViewModels.",
                0,
                () -> RegistryManager.isStrictRosterScopeEnabled(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setStrictRosterScopeEnabled(this, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_SECURITY_IDENTITY);
                }
            ));
        } else {
            subTitle = "Privacy, Ghost Mode & Redaction";
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_location_pause_duration_min",
                "LOCATION PAUSE APPROVAL WINDOW",
                android.R.drawable.ic_menu_recent_history,
                () -> "Window: " + RegistryManager.getLocationPauseDurationMin(this) + " Min (Standby pause before auto-resume)",
                v -> showLocationPauseDurationDialog()
            ));
            content.addView(createSimplePrefSwitch("ghost_mode", "Persistent Ghost Mode", "Halts cloud location updates while keeping local vault logs.", false));
            content.addView(createSimplePrefSwitch("2fa_enabled", "Two-Factor Authentication (2FA)", "Enforces additional OTP verification on sensitive security actions.", false));
            content.addView(createSimplePrefSwitch("strict_track", "Strict GNSS Tracking Constraints", "Rejects imprecise cell/Wi-Fi fixes when enforcing strict mode.", true));
            content.addView(createSimplePrefSwitch("allow_dependents", "Allow Dependent Controls", "Permits Guardian/Family role supervision and dependent device rules.", true));
            content.addView(createSimplePrefSwitch("telemetry_enabled", "Telemetry Feedback", "Transmits runtime health diagnostics to telemetry stream.", true));
            content.addView(createSimplePrefSwitch("developer_logging_enabled", "Developer Forensic Logging", "Enables verbose diagnostic tracing in SystemLogger.", false));

            content.addView(PreferenceViewFactory.createSubSectionHeader(this, "TELEMETRY REDACTION MATRIX"));
            content.addView(createSimplePrefSwitch("filter_coarse_gps", "Coarse Coordinates (100m Sector)", "Snaps broadcasted position to 100m grid sector.", false));
            content.addView(createSimplePrefSwitch("filter_hide_battery", "Redact Battery Level", "Hides battery % from peer circle cards.", false));
            content.addView(createSimplePrefSwitch("filter_hide_azimuth", "Omit Heading Azimuth", "Suppresses directional chevron rotation from peer view.", false));
            content.addView(createSimplePrefSwitch("filter_hide_address", "Suppress Reverse-Geocoded Addresses", "Omits street address resolution from peer telemetry.", false));

            content.addView(createIconButton("🛡️ FULL SECURITY SWEEP & CRYPTO DOSSIER (PrivacyActivity)", com.jdroidx.jfindme.R.drawable.ic_privacy_lock, true, v -> safeLaunch(PrivacyActivity.class)), stdItemLp());
        }

        navigator.pushPage("SEC_" + subId, SettingsHierarchyRegistry.CATEGORY_SECURITY_IDENTITY, subId, subTitle.toUpperCase(Locale.US), "Settings > Security & Privacy > " + subTitle, holder[0], null, animate);
    }

    private View createSimplePrefSwitch(String key, String title, String subtitle, boolean defVal) {
        return PreferenceViewFactory.createBoundSwitchCard(
            this, bindingBridge, key, title, subtitle, 0,
            () -> prefs.getBoolean(key, defVal),
            (sw, isChecked, g) -> {
                prefs.edit().putBoolean(key, isChecked).apply();
                onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_SECURITY_IDENTITY);
                UiArchitect.showSlideNotificationBanner(this, title, isChecked ? "Enabled." : "Disabled.", false, 2000, null, null);
            }
        );
    }

    // ─── CAT 04: LOCATION TRACKING, CADENCE & KALMAN ──────────────────────────

    private View buildLocationCategoryPage() {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout content = wrapInScrollPage(holder);

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_LOCATION_CADENCE,
            "Sampling Cadence, Battery Defense & Stealth",
            com.jdroidx.jfindme.R.drawable.ic_device_health,
            () -> {
                long sec = RegistryManager.getTrackingInterval(this) / 1000L;
                return "Ping: " + sec + "s · Stealth: " + RegistryManager.getStealthIntervalMins(this) + "m · Disp: " + (int) RegistryManager.getMinDisplacementMeters(this) + "m";
            },
            null,
            v -> openLocationSubPage("SUB_CADENCE")
        ));

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_LOCATION_CADENCE,
            "Motion Co-Processor & Duty Cycles",
            com.jdroidx.jfindme.R.drawable.ic_settings_gears,
            () -> (RegistryManager.isActivityRecognitionEnabled(this) ? "Co-Processor ON" : "Co-Processor OFF") + " · Still: " + (RegistryManager.getMotionStillIntervalMs(this) / 1000L) + "s · Car: " + (RegistryManager.getMotionVehicleIntervalMs(this) / 1000L) + "s",
            null,
            v -> openLocationSubPage("SUB_MOTION")
        ));

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_LOCATION_CADENCE,
            "Road Alignment & 2D Kalman Filtering",
            com.jdroidx.jfindme.R.drawable.ic_nav_map,
            () -> (RegistryManager.isRoadSmoothingEnabled(this) ? "Kalman Active" : "Raw GNSS") + " · EMA: " + RegistryManager.getHeadingEmaFactor(this) + " · Noise R: " + (int) RegistryManager.getKalmanMeasurementNoise(this),
            null,
            v -> openLocationSubPage("SUB_KALMAN")
        ));

        return holder[0];
    }

    private void openLocationSubPage(String subId) {
        openLocationSubPage(subId, true);
    }

    private void openLocationSubPage(String subId, boolean animate) {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout content = wrapInScrollPage(holder);
        String subTitle;

        if ("SUB_CADENCE".equals(subId)) {
            subTitle = "Sampling Cadence & Battery Defense";
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_tracking_interval",
                "BATTERY OPTIMIZER & PING HUB",
                com.jdroidx.jfindme.R.drawable.ic_device_health,
                () -> {
                    long currInterval = RegistryManager.getTrackingInterval(this) / 1000;
                    String drainWarning = currInterval < 30 ? " ⚠️ HIGH BATTERY DRAIN" : "";
                    return "Active Cadence: " + currInterval + "s" + drainWarning + " | Preset/Stepper Mode";
                },
                v -> showBatteryOptimizerDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "oem_autostart_shield",
                "OEM AUTOSTART & BATTERY SHIELD",
                com.jdroidx.jfindme.R.drawable.ic_device_health,
                () -> "Punch through MIUI, OneUI, ColorOS, OriginOS background killing across 15+ OEMs",
                v -> com.jdroidx.jfindme.engine.power.OEMPowerWhitelistManager.showOemGuidanceDialog(this)
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_stealth_dormant_interval_mins",
                "STEALTH DORMANT CADENCE (APP CLOSED)",
                com.jdroidx.jfindme.R.drawable.ic_settings_gears,
                () -> "Cadence: " + RegistryManager.getStealthIntervalMins(this) + " mins | Autonomous SIM & Alarm Sentinel",
                v -> showStealthCadenceDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_stealth_child_powersave_mins",
                "CHILD / POWER-SAVE STEALTH CADENCE",
                com.jdroidx.jfindme.R.drawable.ic_settings_gears,
                () -> "Cadence: " + RegistryManager.getStealthChildPowerSaveMins(this) + " mins | Active in Child Ward or Battery Saver mode",
                v -> showChildPowerSaveStealthCadenceDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, "pref_wakeup_catchup_enabled",
                "Wake-Up Catch-Up Ping (Unlock / Network)",
                "Immediately pings location + SIM tower when waking from deep sleep if elapsed > Stealth Cadence.",
                0,
                () -> RegistryManager.isWakeupCatchupEnabled(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setWakeupCatchupEnabled(this, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_LOCATION_CADENCE);
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_min_displacement_meters",
                "MINIMUM DISPLACEMENT FILTER",
                android.R.drawable.ic_menu_compass,
                () -> "Displacement: " + (int) RegistryManager.getMinDisplacementMeters(this) + "m (Suppresses stationary GPS jitter)",
                v -> showDisplacementDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, "pref_os_battery_saver_throttle",
                "OS Battery Saver Auto-Throttle",
                "Steps down high-accuracy GPS when Android Battery Saver is ON (SOS & <150m Geofence bypass).",
                0,
                () -> RegistryManager.isOsBatterySaverThrottleEnabled(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setOsBatterySaverThrottleEnabled(this, isChecked);
                    sendBroadcast(new Intent(com.jdroidx.jfindme.service.TrackingService.ACTION_BATTERY_SAVER_POLICY_CHANGED).setPackage(getPackageName()));
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_LOCATION_CADENCE);
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, "pref_strict_accuracy_wait",
                "Wait for High-Accuracy GNSS Fix (< 10m)",
                "Delays publishing coarse fixes until satellite horizontal accuracy < 10m.",
                0,
                () -> RegistryManager.isStrictAccuracyWait(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setStrictAccuracyWait(this, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_LOCATION_CADENCE);
                    UiArchitect.showSlideNotificationBanner(this, "GNSS Accuracy", isChecked ? "Waits for high-accuracy fix." : "Fast fix mode enabled.", false, 2200, null, null);
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_ACQ_COALESCE_WINDOW_MS,
                "ACTIVE-APP GPS COALESCE WINDOW",
                android.R.drawable.ic_menu_recent_history,
                () -> "Coalesce: " + (RegistryManager.getAcqCoalesceWindowMs(this) / 1000L) + "s (Active screen only; BG uses battery-saving job logic)",
                v -> {
                    int currentSec = (int) (RegistryManager.getAcqCoalesceWindowMs(this) / 1000L);
                    showCustomNumericInputDialog("⏱️ Active-App GPS Coalesce Window", "Seconds (1 - 60, foreground only)", 1, 60, currentSec, "s", chosen -> {
                        RegistryManager.setAcqCoalesceWindowMs(this, chosen * 1000L);
                        onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_LOCATION_CADENCE);
                        UiArchitect.showSlideNotificationBanner(this, "Coalesce Window Updated", "Active-app GPS coalesce set to " + chosen + "s", false, 2200, null, null);
                    });
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_STEALTH_WAKELOCK_TIMEOUT_MS,
                "STEALTH ALARM WAKELOCK TIMEOUT",
                android.R.drawable.ic_lock_idle_alarm,
                () -> "Cutoff: " + (RegistryManager.getStealthWakeLockTimeoutMs(this) / 1000L) + "s (Safety budget for deep-sleep pulse)",
                v -> {
                    int currentSec = (int) (RegistryManager.getStealthWakeLockTimeoutMs(this) / 1000L);
                    showCustomNumericInputDialog("🔋 Stealth Alarm WakeLock Timeout", "Seconds (10 - 60)", 10, 60, currentSec, "s", chosen -> {
                        RegistryManager.setStealthWakeLockTimeoutMs(this, chosen * 1000L);
                        onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_LOCATION_CADENCE);
                        UiArchitect.showSlideNotificationBanner(this, "WakeLock Timeout Updated", "Stealth alarm cutoff set to " + chosen + "s", false, 2200, null, null);
                    });
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_GPS_PROMPT_COOLDOWN_MINS,
                "GPS-OFF PROMPT COOLDOWN",
                android.R.drawable.ic_menu_recent_history,
                () -> "Cooldown: " + RegistryManager.getGpsPromptCooldownMins(this) + " min • Suppresses Repeated Location Prompts",
                v -> {
                    int current = RegistryManager.getGpsPromptCooldownMins(this);
                    showCustomNumericInputDialog("📍 GPS-Off Prompt Cooldown", "Minutes (5 - 1440)", 5, 1440, current, "min", chosen -> {
                        RegistryManager.setGpsPromptCooldownMins(this, chosen);
                        if (settingsModel != null) settingsModel.setGpsPromptCooldownMins(chosen);
                        onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_LOCATION_CADENCE);
                        UiArchitect.showSlideNotificationBanner(this, "GPS Cooldown Updated", "GPS-off prompt cooldown set to " + chosen + " min", false, 2200, null, null);
                    });
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_GPS_RESUME_GRACE_MS,
                "GNSS COLD-BOOT RESUME GRACE",
                android.R.drawable.ic_menu_mylocation,
                () -> "Grace Delay: " + RegistryManager.getGpsResumeGraceMs(this) + "ms • OEM Deep-Sleep Re-Check",
                v -> {
                    int current = RegistryManager.getGpsResumeGraceMs(this);
                    showCustomNumericInputDialog("🛰️ GNSS Cold-Boot Resume Grace", "Milliseconds (200 - 10000)", 200, 10000, current, "ms", chosen -> {
                        RegistryManager.setGpsResumeGraceMs(this, chosen);
                        if (settingsModel != null) settingsModel.setGpsResumeGraceMs(chosen);
                        onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_LOCATION_CADENCE);
                        UiArchitect.showSlideNotificationBanner(this, "Grace Delay Updated", "GNSS resume grace set to " + chosen + "ms", false, 2200, null, null);
                    });
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_ONLINE_ACK_FRESH_MINS,
                "ONLINE ACK & WATCHDOG LIVENESS WINDOW",
                android.R.drawable.ic_menu_compass,
                () -> "Window: " + RegistryManager.getOnlineAckFreshMins(this) + " min • Stealth Suppression & Stale Service Gate",
                v -> {
                    int current = RegistryManager.getOnlineAckFreshMins(this);
                    showCustomNumericInputDialog("⏱️ Online ACK & Liveness Window", "Minutes (5 - 120)", 5, 120, current, "min", chosen -> {
                        RegistryManager.setOnlineAckFreshMins(this, chosen);
                        if (settingsModel != null) settingsModel.setOnlineAckFreshMins(chosen);
                        onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_LOCATION_CADENCE);
                        UiArchitect.showSlideNotificationBanner(this, "Liveness Window Updated", "Online ACK freshness window set to " + chosen + " min", false, 2200, null, null);
                    });
                }
            ));
        } else if ("SUB_MOTION".equals(subId)) {
            subTitle = "Motion Co-Processor & Duty Cycles";
            final View[] dutyRef = new View[1];
            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, "pref_activity_recognition_enabled",
                "Hardware Motion Co-Processor (Zero Still GPS)",
                "Uses hardware accelerometer to sleep GPS when stationary.",
                0,
                () -> RegistryManager.isActivityRecognitionEnabled(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setActivityRecognitionEnabled(this, isChecked);
                    if (dutyRef[0] != null) dutyRef[0].setAlpha(isChecked ? 1.0f : 0.45f);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_LOCATION_CADENCE);
                    UiArchitect.showSlideNotificationBanner(this, "Motion Sentinel", isChecked ? "Hardware co-processor active." : "Continuous tracking preference active.", false, 2200, null, null);
                }
            ));
            dutyRef[0] = PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_motion_duty_cycles",
                "MOTION DUTY CYCLES CONFIGURATION",
                com.jdroidx.jfindme.R.drawable.ic_settings_gears,
                () -> "Still: " + (RegistryManager.getMotionStillIntervalMs(this) / 1000) + "s | Car: " + (RegistryManager.getMotionVehicleIntervalMs(this) / 1000) + "s | Walk: " + (RegistryManager.getMotionWalkingIntervalMs(this) / 1000) + "s",
                v -> {
                    if (!RegistryManager.isActivityRecognitionEnabled(this)) {
                        UiArchitect.showSlideNotificationBanner(this, "Co-Processor Disabled", "Enable Hardware Motion Co-Processor above to engage duty cycles.", true, 2500, null, null);
                    }
                    showMotionDutyCyclesDialog();
                }
            );
            dutyRef[0].setAlpha(RegistryManager.isActivityRecognitionEnabled(this) ? 1.0f : 0.45f);
            content.addView(dutyRef[0]);

            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, RegistryManager.KEY_IN_VEHICLE_HIGH_FREQUENCY,
                "High-Frequency Driving Mode (In-Vehicle)",
                "Default OFF (follows 300s battery-saving cadence). When ON, streams 10s high-velocity GPS when vehicle motion is detected.",
                0,
                () -> RegistryManager.isInVehicleHighFrequencyEnabled(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setInVehicleHighFrequencyEnabled(this, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_LOCATION_CADENCE);
                    UiArchitect.showSlideNotificationBanner(this, "In-Vehicle Mode", isChecked ? "High-frequency 10s driving GPS active." : "Battery-optimized 300s cadence active.", false, 2500, null, null);
                }
            ));
        } else {
            subTitle = "Road Alignment & 2D Kalman Filtering";
            final View[] kalmanRef = new View[1];
            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, "pref_road_smoothing_enabled",
                "Road Alignment & 2D Kalman Filter",
                "Smooths trajectory drift and snaps heading azimuth onto roadways.",
                0,
                () -> RegistryManager.isRoadSmoothingEnabled(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setRoadSmoothingEnabled(this, isChecked);
                    if (kalmanRef[0] != null) kalmanRef[0].setAlpha(isChecked ? 1.0f : 0.45f);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_LOCATION_CADENCE);
                    UiArchitect.showSlideNotificationBanner(this, "Road Smoothing", isChecked ? "Kalman filtering active." : "Raw GNSS coordinates active.", false, 2200, null, null);
                }
            ));
            kalmanRef[0] = PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_kalman_sensitivity",
                "KALMAN SENSITIVITY & HEADING EMA",
                com.jdroidx.jfindme.R.drawable.ic_nav_map,
                () -> "Heading EMA: " + RegistryManager.getHeadingEmaFactor(this) + " | Measurement Noise R: " + (int) RegistryManager.getKalmanMeasurementNoise(this),
                v -> {
                    if (!RegistryManager.isRoadSmoothingEnabled(this)) {
                        UiArchitect.showSlideNotificationBanner(this, "Kalman Disabled", "Enable Road Alignment & 2D Kalman Filter above to apply sensitivity.", true, 2500, null, null);
                    }
                    showRoadSmoothingSensitivityDialog();
                }
            );
            kalmanRef[0].setAlpha(RegistryManager.isRoadSmoothingEnabled(this) ? 1.0f : 0.45f);
            content.addView(kalmanRef[0]);
        }

        navigator.pushPage("LOC_" + subId, SettingsHierarchyRegistry.CATEGORY_LOCATION_CADENCE, subId, subTitle.toUpperCase(Locale.US), "Settings > Location & Cadence > " + subTitle, holder[0], null, animate);
    }

    // ─── CAT 05: SAFE ZONES & GEOFENCING SENTINEL ─────────────────────────────

    private View buildGeofencingPage() {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout content = wrapInScrollPage(holder);

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_GEOFENCING,
            "Perimeter Jitter & Temporal Debounce",
            android.R.drawable.ic_menu_recent_history,
            () -> "Debounce: " + (RegistryManager.getGeofenceJitterDebounceMs(this) / 1000) + "s (Boundary anti-flutter)",
            null,
            v -> openGeofenceSubPage("SUB_GEO_JITTER")
        ));

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_GEOFENCING,
            "Boundary Transitions & Dormancy Latch",
            android.R.drawable.ic_lock_idle_lock,
            () -> RegistryManager.isGeofenceLatchEnabled(this) ? "Dormancy Latch ACTIVE (Anti-duplicate)" : "Latch Inactive (All triggers fire)",
            () -> RegistryManager.isGeofenceLatchEnabled(this) ? "LATCH ON" : null,
            v -> openGeofenceSubPage("SUB_GEO_LATCH")
        ));

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_GEOFENCING,
            "Centroid Snapping & Drift Suppression",
            com.jdroidx.jfindme.R.drawable.ic_safe_zone,
            () -> RegistryManager.isGeofenceSnapCenterEnabled(this) ? "Snaps GPS to Centroid on Entry" : "Raw GNSS Fixes Preserved",
            null,
            v -> openGeofenceSubPage("SUB_GEO_CENTROID")
        ));

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_GEOFENCING,
            "Default Zone Geometry & Radius Standards",
            android.R.drawable.ic_menu_compass,
            () -> "Base Safe Zone Radius: " + RegistryManager.getDefaultSafeZoneRadiusMeters(this) + "m",
            () -> RegistryManager.getDefaultSafeZoneRadiusMeters(this) + "M",
            v -> openGeofenceSubPage("SUB_GEO_RADIUS")
        ));

        content.addView(PreferenceViewFactory.createSubSectionHeader(this, "TACTICAL GEOFENCE OPERATIONS"));
        content.addView(createIconButton("🌐 OPEN SAFE ZONE MANAGER CONSOLE", com.jdroidx.jfindme.R.drawable.ic_safe_zone, true, v -> safeLaunch(GeofenceActivity.class)), stdItemLp());

        return holder[0];
    }

    private void openGeofenceSubPage(String subId) {
        openGeofenceSubPage(subId, true);
    }

    private void openGeofenceSubPage(String subId, boolean animate) {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout content = wrapInScrollPage(holder);
        String subTitle;

        if ("SUB_GEO_JITTER".equals(subId)) {
            subTitle = "Perimeter Jitter & Temporal Debounce";
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_geofence_jitter_debounce_ms",
                "PERIMETER JITTER FILTER",
                android.R.drawable.ic_menu_recent_history,
                () -> "Debounce: " + (RegistryManager.getGeofenceJitterDebounceMs(this) / 1000) + "s (Temporal boundary anti-flutter)",
                v -> showGeofenceJitterDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_GEOFENCE_RESPONSIVENESS_MS,
                "GEOFENCE HARDWARE RESPONSIVENESS",
                android.R.drawable.ic_menu_recent_history,
                () -> "Responsiveness: " + (RegistryManager.getGeofenceResponsivenessMs(this) / 1000) + "s (OS batching window)",
                v -> {
                    int currentSec = (int) (RegistryManager.getGeofenceResponsivenessMs(this) / 1000L);
                    showCustomNumericInputDialog("⏱️ Geofence Hardware Responsiveness", "Seconds (5 - 300)", 5, 300, currentSec, "s", chosen -> {
                        RegistryManager.setGeofenceResponsivenessMs(this, chosen * 1000L);
                        onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_GEOFENCING);
                        UiArchitect.showSlideNotificationBanner(this, "Responsiveness Updated", "Hardware batching window set to " + chosen + "s", false, 2200, null, null);
                    });
                }
            ));
        } else if ("SUB_GEO_LATCH".equals(subId)) {
            subTitle = "Boundary Transitions & Dormancy Latch";
            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, "pref_geofence_latch_enabled",
                "Dormancy State Latch (Anti-Duplicate)",
                "Prevents duplicate ENTER/EXIT triggers until opposite boundary transition occurs.",
                0,
                () -> RegistryManager.isGeofenceLatchEnabled(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setGeofenceLatchEnabled(this, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_GEOFENCING);
                    UiArchitect.showSlideNotificationBanner(this, "Perimeter Latch", isChecked ? "Dormancy latch active." : "All perimeter events trigger.", false, 2200, null, null);
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, RegistryManager.KEY_SAFE_ZONE_DWELL_RELAXATION,
                "Safe-Zone Dwell Battery Relaxation",
                "Relaxes GPS when deep inside safe zones (>150m from border). Tightens to high precision when approaching perimeter.",
                0,
                () -> RegistryManager.isSafeZoneDwellRelaxationEnabled(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setSafeZoneDwellRelaxationEnabled(this, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_GEOFENCING);
                    UiArchitect.showSlideNotificationBanner(this, "Dwell Relaxation", isChecked ? "Safe-zone dwell power saving active." : "Constant cadence active.", false, 2200, null, null);
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, RegistryManager.KEY_SAFEZONE_FAMILY_ONLY,
                "SafeZone Target Scope: Family Only (PERM_GEOFENCE)",
                "Excludes GPS-only Friends from SafeZone device picker and geofence sync requests.",
                0,
                () -> RegistryManager.isSafeZoneFamilyOnly(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setSafeZoneFamilyOnly(this, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_GEOFENCING);
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_GEOFENCE_DWELL_EDGE_MARGIN_M,
                "DWELL EDGE MARGIN DISTANCE",
                android.R.drawable.ic_menu_compass,
                () -> "Edge Margin: " + (int) RegistryManager.getGeofenceDwellEdgeMarginMeters(this) + "m (Polygon dwell relaxation threshold)",
                v -> {
                    int currentM = (int) RegistryManager.getGeofenceDwellEdgeMarginMeters(this);
                    showCustomNumericInputDialog("📏 Dwell Edge Margin Distance", "Meters (25 - 1000)", 25, 1000, currentM, "m", chosen -> {
                        RegistryManager.setGeofenceDwellEdgeMarginMeters(this, (float) chosen);
                        onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_GEOFENCING);
                        UiArchitect.showSlideNotificationBanner(this, "Dwell Margin Updated", "Polygon dwell edge margin set to " + chosen + "m", false, 2200, null, null);
                    });
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_GEOFENCE_CATCHUP_WINDOW_MS,
                "PARENT ALERT CATCH-UP WINDOW",
                android.R.drawable.ic_menu_recent_history,
                () -> "Catch-Up: " + (RegistryManager.getGeofenceCatchupWindowMs(this) / 1000) + "s (Lookback window on service start)",
                v -> {
                    int currentSec = (int) (RegistryManager.getGeofenceCatchupWindowMs(this) / 1000L);
                    showCustomNumericInputDialog("🕒 Parent Alert Catch-Up Window", "Seconds (0 - 600)", 0, 600, currentSec, "s", chosen -> {
                        RegistryManager.setGeofenceCatchupWindowMs(this, chosen * 1000L);
                        onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_GEOFENCING);
                        UiArchitect.showSlideNotificationBanner(this, "Catch-Up Window Updated", "Parent alert lookback set to " + chosen + "s", false, 2200, null, null);
                    });
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_GEOFENCE_DWELL_DURATION_MS,
                "DWELL ALERT DURATION",
                android.R.drawable.ic_menu_recent_history,
                () -> "Dwell: " + (RegistryManager.getGeofenceDwellDurationMs(this) / 60000L) + " min (Once per stay, resets on EXIT)",
                v -> {
                    int currentMin = (int) (RegistryManager.getGeofenceDwellDurationMs(this) / 60000L);
                    showCustomNumericInputDialog("⏳ Dwell Alert Duration", "Minutes (1 - 60, Default: 5)", 1, 60, currentMin, " min", chosen -> {
                        RegistryManager.setGeofenceDwellDurationMs(this, chosen * 60000L);
                        syncDefaultZoneConfigToCloud();
                        onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_GEOFENCING);
                        UiArchitect.showSlideNotificationBanner(this, "Dwell Duration Updated", "Dwell threshold set to " + chosen + " min", false, 2200, null, null);
                    });
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, RegistryManager.KEY_GEOFENCE_SILENT_WHEN_PAUSED,
                "Silent Inbox When Zone Paused (G6)",
                "Suppresses OS popup/sound only while keeping silent Inbox + Live Map updates when a zone is paused.",
                0,
                () -> RegistryManager.isGeofenceSilentWhenPaused(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setGeofenceSilentWhenPaused(this, isChecked);
                    syncDefaultZoneConfigToCloud();
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_GEOFENCING);
                    UiArchitect.showSlideNotificationBanner(this, "Silent Pause Updated", isChecked ? "Paused zones log silently to Inbox." : "Paused zones mute popups & follow legacy rule.", false, 2200, null, null);
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_ZONE_RETENTION_DAYS,
                "RTDB EVENT RETENTION (TTL)",
                android.R.drawable.ic_menu_save,
                () -> "Cloud TTL: " + RegistryManager.getZoneRetentionDays(this) + " days (Local SQLite Inbox kept forever)",
                v -> {
                    int currentDays = RegistryManager.getZoneRetentionDays(this);
                    showCustomNumericInputDialog("🗄️ RTDB Event Retention TTL", "Days (1 - 365, Default: 30)", 1, 365, currentDays, " days", chosen -> {
                        RegistryManager.setZoneRetentionDays(this, chosen);
                        syncDefaultZoneConfigToCloud();
                        onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_GEOFENCING);
                        UiArchitect.showSlideNotificationBanner(this, "Retention TTL Updated", "RTDB hot events kept for " + chosen + " days.", false, 2200, null, null);
                    });
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, RegistryManager.KEY_USE_RTDB_V2_PIPELINE,
                "Unified RTDB V2 Pipeline (Option A Dual-Run)",
                "Emits deterministic SHA-256 eventId to /zone_events alongside legacy stream (requires deployed dispatchZoneEventV2).",
                0,
                () -> RegistryManager.isRtdbV2PipelineEnabled(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setRtdbV2PipelineEnabled(this, isChecked);
                    syncDefaultZoneConfigToCloud();
                    com.jdroidx.jfindme.engine.alert.ZoneEventRtdbListener.syncListeners(this);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_GEOFENCING);
                    UiArchitect.showSlideNotificationBanner(this, "RTDB V2 Pipeline", isChecked ? "Option A dual-run + F1 live listener enabled." : "Legacy pipeline only.", false, 2200, null, null);
                }
            ));
        } else if ("SUB_GEO_CENTROID".equals(subId)) {
            subTitle = "Centroid Snapping & Drift Suppression";
            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, "pref_geofence_snap_center_enabled",
                "Snap GPS to Safe Zone Centroid on Entry",
                "Eliminates indoor building drift when inside monitored Safe Zones.",
                0,
                () -> RegistryManager.isGeofenceSnapCenterEnabled(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setGeofenceSnapCenterEnabled(this, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_GEOFENCING);
                    UiArchitect.showSlideNotificationBanner(this, "Centroid Snapping", isChecked ? "Snaps to centroid inside perimeter." : "Raw GNSS coordinates preserved.", false, 2200, null, null);
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_GEOFENCE_MAX_ACCURACY_METERS,
                "MAX GPS ACCURACY GATE",
                android.R.drawable.ic_menu_mylocation,
                () -> "Max Accuracy: " + ((int) RegistryManager.getGeofenceMaxAccuracyMeters(this)) + "m (Rejects coarser GPS fixes)",
                v -> {
                    int cur = (int) RegistryManager.getGeofenceMaxAccuracyMeters(this);
                    showCustomNumericInputDialog("🎯 Max GPS Accuracy Gate", "Meters (10 - 500, Default: 50)", 10, 500, cur, "m", chosen -> {
                        RegistryManager.setGeofenceMaxAccuracyMeters(this, (float) chosen);
                        syncDefaultZoneConfigToCloud();
                        onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_GEOFENCING);
                        UiArchitect.showSlideNotificationBanner(this, "Accuracy Gate Saved", "Geofence max GPS accuracy set to " + chosen + "m.", false, 2200, null, null);
                    });
                }
            ));
        } else {
            subTitle = "Default Zone Geometry & Radius";
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_default_safe_zone_radius_meters",
                "DEFAULT SAFE ZONE RADIUS",
                com.jdroidx.jfindme.R.drawable.ic_safe_zone,
                () -> "Default Radius: " + RegistryManager.getDefaultSafeZoneRadiusMeters(this) + "m (Base safe zone perimeter)",
                v -> showDefaultRadiusDialog()
            ));
        }

        navigator.pushPage("GEO_" + subId, SettingsHierarchyRegistry.CATEGORY_GEOFENCING, subId, subTitle.toUpperCase(Locale.US), "Settings > Geofencing > " + subTitle, holder[0], null, animate);
    }

    // ─── CAT 06: RAG TELEMETRY & PROXIMITY THRESHOLDS (SSOT — NO DUPLICATE!) ──

    private View buildRagThresholdsPage() {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout content = wrapInScrollPage(holder);

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_RAG_THRESHOLDS,
            "Battery & Heartbeat Distress Thresholds",
            com.jdroidx.jfindme.R.drawable.ic_device_health,
            () -> "Bat: <" + RegistryManager.getLowBatteryThreshold(this) + "% · Stale: " + RegistryManager.getStaleInactiveMinutes(this) + "m · Offline: " + RegistryManager.getCriticalOfflineHours(this) + "h",
            () -> "<" + RegistryManager.getLowBatteryThreshold(this) + "%",
            v -> openRagSubPage("SUB_RAG_BATTERY_HEARTBEAT")
        ));

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_RAG_THRESHOLDS,
            "Spatial Proximity, Radar & Floating HUD",
            android.R.drawable.ic_menu_compass,
            () -> "HUD: " + RegistryManager.getDistantDeviceThresholdMeters(this) + "m · Radar: " + RegistryManager.getRadarProximityRadiusMeters(this) + "m · Locate: " + (RegistryManager.getRemoteLocateTimeoutMs(this) / 1000) + "s",
            null,
            v -> openRagSubPage("SUB_RAG_SPATIAL_PROXIMITY")
        ));

        return holder[0];
    }

    private void openRagSubPage(String subId) {
        openRagSubPage(subId, true);
    }

    private void openRagSubPage(String subId, boolean animate) {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout content = wrapInScrollPage(holder);
        String subTitle;

        if ("SUB_RAG_BATTERY_HEARTBEAT".equals(subId)) {
            subTitle = "Battery & Heartbeat Distress Thresholds";
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_low_battery_threshold",
                "LOW BATTERY ALERT THRESHOLD",
                com.jdroidx.jfindme.R.drawable.ic_device_health,
                () -> "Threshold: " + RegistryManager.getLowBatteryThreshold(this) + "% (Triggers amber distress telemetry)",
                v -> showLowBatteryDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_stale_inactive_minutes",
                "INACTIVE STALE THRESHOLD (AMBER)",
                android.R.drawable.ic_menu_recent_history,
                () -> "Stale Window: " + RegistryManager.getStaleInactiveMinutes(this) + " Min (Marks node amber inactive)",
                v -> showStaleInactiveDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_critical_offline_hours",
                "CRITICAL OFFLINE THRESHOLD (RED)",
                android.R.drawable.ic_dialog_alert,
                () -> "Offline Window: " + RegistryManager.getCriticalOfflineHours(this) + " Hours (Marks node red offline)",
                v -> showCriticalOfflineDialog()
            ));
        } else {
            subTitle = "Spatial Proximity, Radar & Floating HUD";
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_distant_device_threshold_meters",
                "DISTANT DEVICE PANEL THRESHOLD",
                android.R.drawable.ic_menu_compass,
                () -> "Panel Threshold: " + RegistryManager.getDistantDeviceThresholdMeters(this) + "m (Distance to float HUD panel)",
                v -> showDistantDeviceThresholdDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_radar_proximity_radius_meters",
                "RADAR PROXIMITY RADIUS",
                android.R.drawable.ic_menu_compass,
                () -> "Radar Proximity Radius: " + RegistryManager.getRadarProximityRadiusMeters(this) + "m (Sky blue highlight threshold)",
                v -> showRadarProximityRadiusDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_remote_locate_timeout_ms",
                "REMOTE LOCATE TIMEOUT",
                android.R.drawable.ic_menu_mylocation,
                () -> "Remote Locate Timeout: " + (RegistryManager.getRemoteLocateTimeoutMs(this) / 1000) + "s (Maximum GNSS response window)",
                v -> showRemoteLocateTimeoutDialog()
            ));
        }

        navigator.pushPage("RAG_" + subId, SettingsHierarchyRegistry.CATEGORY_RAG_THRESHOLDS, subId, subTitle.toUpperCase(Locale.US), "Settings > RAG Thresholds > " + subTitle, holder[0], null, animate);
    }

    // ─── CAT 07: BUTTERFLY POINT RENDEZVOUS HUB (All 11 Rules) ─────────────────

    private View buildButterflyCategoryPage() {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout content = wrapInScrollPage(holder);

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_BUTTERFLY_POINT,
            "Spatial Perimeter & Safeguards (4 Rules)",
            com.jdroidx.jfindme.R.drawable.ic_butterfly_point,
            () -> "Arrival: " + ((int) RegistryManager.getButterflyArrivalRadius(this)) + "m · Deadband: " + ((int) RegistryManager.getButterflyHysteresisMeters(this)) + "m · Quorum: " + ((int) RegistryManager.getButterflyTacticalRadiusKm(this)) + "km",
            () -> "4 RULES",
            v -> openButterflySubPage("SUB_BF_SPATIAL")
        ));

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_BUTTERFLY_POINT,
            "Temporal Windows & Lifecycle (5 Rules)",
            android.R.drawable.ic_menu_recent_history,
            () -> "Lifespan: " + RegistryManager.getButterflyExpiryHours(this) + "h · Invite: " + RegistryManager.getButterflyInvitationTimeoutHours(this) + "h · Window: " + RegistryManager.getButterflyMaxAvailabilityDays(this) + "d",
            () -> "5 RULES",
            v -> openButterflySubPage("SUB_BF_TEMPORAL")
        ));

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_BUTTERFLY_POINT,
            "Motion Dynamics & Sync Cadence (2 Rules)",
            android.R.drawable.ic_menu_directions,
            () -> "Sync: " + RegistryManager.getButterflyForegroundSyncIntervalSec(this) + "s · Nominal: " + ((int) RegistryManager.getButterflyNominalSpeedKmh(this)) + " km/h",
            () -> "2 RULES",
            v -> openButterflySubPage("SUB_BF_MOTION")
        ));

        content.addView(PreferenceViewFactory.createSubSectionHeader(this, "TACTICAL BUTTERFLY OPERATIONS"));
        content.addView(createIconButton("🦋 LAUNCH BUTTERFLY RENDEZVOUS HUB", com.jdroidx.jfindme.R.drawable.ic_butterfly_point, true, v -> safeLaunch(MapActivity.class, intent -> intent.putExtra("LAUNCH_PANEL", "BUTTERFLY_POINT"))), stdItemLp());

        return holder[0];
    }

    private void openButterflySubPage(String subId) {
        openButterflySubPage(subId, true);
    }

    private void openButterflySubPage(String subId, boolean animate) {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout content = wrapInScrollPage(holder);
        String subTitle;

        if ("SUB_BF_SPATIAL".equals(subId)) {
            subTitle = "Spatial Perimeter & Safeguards";
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "butterfly_arrival_radius_meters",
                "ARRIVAL DETECTION PERIMETER",
                com.jdroidx.jfindme.R.drawable.ic_butterfly_point,
                () -> "Perimeter: " + ((int) RegistryManager.getButterflyArrivalRadius(this)) + "m (Dynamic geofence arrival detection)",
                v -> showButterflyArrivalRadiusDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "butterfly_hysteresis_meters",
                "ARRIVAL HYSTERESIS DEADBAND",
                android.R.drawable.ic_menu_compass,
                () -> "Deadband: " + ((int) RegistryManager.getButterflyHysteresisMeters(this)) + "m (Anti-flutter arrival latch threshold)",
                v -> showButterflyHysteresisDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "butterfly_max_distance_km",
                "DISTANCE SAFEGUARD THRESHOLD",
                android.R.drawable.ic_dialog_alert,
                () -> "Safeguard: " + ((int) RegistryManager.getButterflyMaxDistanceKm(this)) + " km (Human-in-the-loop warning confirmation)",
                v -> showButterflyMaxDistanceDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "butterfly_tactical_radius_km",
                "TACTICAL QUORUM RADIUS",
                android.R.drawable.ic_menu_compass,
                () -> "Proximity Radius: " + ((int) RegistryManager.getButterflyTacticalRadiusKm(this)) + " km (High-velocity tactical vectors)",
                v -> showButterflyTacticalRadiusDialog()
            ));
        } else if ("SUB_BF_TEMPORAL".equals(subId)) {
            subTitle = "Temporal Windows & Lifecycle";
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "butterfly_expiry_hours",
                "RENDEZVOUS EXPIRATION WINDOW",
                android.R.drawable.ic_menu_recent_history,
                () -> "Lifespan: " + RegistryManager.getButterflyExpiryHours(this) + " Hours (Default auto-archive TTL window)",
                v -> showButterflyExpiryDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "butterfly_invitation_timeout_hours",
                "INVITATION TIMEOUT (DEFAULT 24H)",
                android.R.drawable.ic_menu_recent_history,
                () -> "Timeout: " + RegistryManager.getButterflyInvitationTimeoutHours(this) + " Hours (Auto-revoke stale pending invitations)",
                v -> showButterflyInvitationTimeoutDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "butterfly_overdue_grace_minutes",
                "OVERDUE GRACE PERIOD (DEFAULT 2H)",
                android.R.drawable.ic_menu_agenda,
                () -> "Grace Window: " + RegistryManager.getButterflyOverdueGraceMinutes(this) + " Minutes (Arrival window before auto-archive)",
                v -> showButterflyOverdueGraceDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "butterfly_max_availability_days",
                "MAX AVAILABILITY WINDOW (DEFAULT 7 DAYS)",
                android.R.drawable.ic_menu_recent_history,
                () -> "Availability: " + RegistryManager.getButterflyMaxAvailabilityDays(this) + " Days (Retention before archival purge)",
                v -> showButterflyMaxAvailabilityDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "butterfly_approach_window_mins",
                "APPROACH MONITORING WINDOW",
                android.R.drawable.ic_menu_recent_history,
                () -> "TTR Horizon: " + RegistryManager.getButterflyApproachWindowMinutes(this) + " Minutes (Triggers active approach tracking)",
                v -> showButterflyApproachWindowDialog()
            ));
        } else {
            subTitle = "Motion Dynamics & Sync Cadence";
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "butterfly_foreground_sync_interval_sec",
                "FOREGROUND TELEMETRY INTERVAL",
                android.R.drawable.ic_menu_mylocation,
                () -> "Interval: " + RegistryManager.getButterflyForegroundSyncIntervalSec(this) + "s (Active rendezvous GPS motion cadence)",
                v -> showButterflyForegroundSyncDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "butterfly_nominal_speed_kmh",
                "NOMINAL TRAVEL SPEED (KM/H)",
                android.R.drawable.ic_menu_directions,
                () -> "Nominal Speed: " + ((int) RegistryManager.getButterflyNominalSpeedKmh(this)) + " km/h (Fallback speed for ETA estimation)",
                v -> showButterflyNominalSpeedDialog()
            ));
        }

        navigator.pushPage("BF_" + subId, SettingsHierarchyRegistry.CATEGORY_BUTTERFLY_POINT, subId, subTitle.toUpperCase(Locale.US), "Settings > Butterfly Point > " + subTitle, holder[0], null, animate);
    }

    // ─── CAT 08: EMERGENCY ACOUSTIC BEACON & SOS SENTINEL ─────────────────────

    private View buildSosCategoryPage() {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout content = wrapInScrollPage(holder);

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_EMERGENCY_SOS,
            "Acoustic Siren & Hardware Flash Beacon",
            android.R.drawable.ic_lock_idle_alarm,
            () -> "Duration: " + RegistryManager.getSirenDurationSec(this) + "s · Haptic: " + (RegistryManager.isSirenVibrationEnabled(this) ? "ON" : "OFF") + " · DND Override: " + (RegistryManager.isSirenDndBypassEnabled(this) ? "100% Vol" : "OFF"),
            () -> RegistryManager.isSirenDndBypassEnabled(this) ? "DND BYPASS" : null,
            v -> openSosSubPage("SUB_SOS_BEACON")
        ));

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_EMERGENCY_SOS,
            "SOS Confirmation, Cooldown & Security Lock",
            com.jdroidx.jfindme.R.drawable.ic_privacy_lock,
            () -> "Countdown: " + RegistryManager.getSosCountdownSec(this) + "s · Cooldown: " + RegistryManager.getSosCooldownSec(this) + "s · Fanout: " + RegistryManager.getSosFanoutScope(this).toUpperCase(Locale.US) + " · PIN Disarm: " + (RegistryManager.isSosCancelRequiresPin(this) ? "ENFORCED" : "OFF"),
            () -> RegistryManager.isSosConfirmationRequired(this) ? RegistryManager.getSosCountdownSec(this) + "S" : "IMMEDIATE",
            v -> openSosSubPage("SUB_SOS_DISPATCH")
        ));

        content.addView(PreferenceViewFactory.createSubSectionHeader(this, "TACTICAL EMERGENCY TESTING"));
        content.addView(createIconButton("🚨 TEST ACOUSTIC SIREN & FLASH BEACON", android.R.drawable.ic_lock_idle_alarm, true, v -> safeLaunch(AcousticSirenActivity.class)), stdItemLp());

        return holder[0];
    }

    private void openSosSubPage(String subId) {
        openSosSubPage(subId, true);
    }

    private void openSosSubPage(String subId, boolean animate) {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout content = wrapInScrollPage(holder);
        String subTitle;

        if ("SUB_SOS_BEACON".equals(subId)) {
            subTitle = "Acoustic Siren & Hardware Beacon";
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_siren_duration_sec",
                "SIREN AUTO-SILENCE DURATION",
                android.R.drawable.ic_lock_idle_alarm,
                () -> "Duration: " + RegistryManager.getSirenDurationSec(this) + "s (Acoustic horn auto-silence timer)",
                v -> showSirenDurationDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, "pref_siren_vibration_enabled",
                "Continuous Haptic Vibration with Siren",
                "Pulses hardware haptic motor during emergency siren playback.",
                0,
                () -> RegistryManager.isSirenVibrationEnabled(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setSirenVibrationEnabled(this, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_EMERGENCY_SOS);
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, "pref_siren_dnd_bypass_enabled",
                "Do-Not-Disturb (DND) Audio Override",
                "Forces STREAM_ALARM to 100% volume even when device is in Silent/DND.",
                0,
                () -> RegistryManager.isSirenDndBypassEnabled(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setSirenDndBypassEnabled(this, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_EMERGENCY_SOS);
                }
            ));
        } else {
            subTitle = "SOS Confirmation, Cooldown & Security";
            final View[] countdownRef = new View[1];
            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, "pref_sos_confirmation_required",
                "Require Explicit Confirmation Before Broadcast",
                "Displays abort countdown window before emergency dispatch.",
                0,
                () -> RegistryManager.isSosConfirmationRequired(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setSosConfirmationRequired(this, isChecked);
                    if (countdownRef[0] != null) countdownRef[0].setAlpha(isChecked ? 1.0f : 0.45f);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_EMERGENCY_SOS);
                }
            ));
            countdownRef[0] = PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_sos_countdown_sec",
                "SOS CONFIRMATION COUNTDOWN",
                android.R.drawable.ic_menu_manage,
                () -> "Countdown: " + RegistryManager.getSosCountdownSec(this) + "s (Emergency abort cancellation window)",
                v -> showSosCountdownDialog()
            );
            countdownRef[0].setAlpha(RegistryManager.isSosConfirmationRequired(this) ? 1.0f : 0.45f);
            content.addView(countdownRef[0]);

            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_sos_cooldown_sec",
                "SOS COOLDOWN LOCKOUT WINDOW",
                android.R.drawable.ic_lock_idle_lock,
                () -> "Cooldown: " + RegistryManager.getSosCooldownSec(this) + "s (Anti-duplicate trigger lockout)",
                v -> showSosCooldownDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_sos_ack_timeout_sec",
                "SOS ACKNOWLEDGMENT TIMEOUT",
                android.R.drawable.ic_dialog_email,
                () -> "Timeout: " + (RegistryManager.getSosAckTimeoutSec(this) / 60) + " Min (Guardian acknowledgment reminder)",
                v -> showSosAckTimeoutDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_sos_fanout_scope",
                "SOS FAN-OUT BROADCAST SCOPE",
                android.R.drawable.ic_menu_share,
                () -> "Scope: " + RegistryManager.getSosFanoutScope(this).toUpperCase(Locale.US) + " (Contact distribution filter)",
                v -> showSosFanoutScopeDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, "pref_sos_cancel_requires_pin",
                "Require Master PIN to Cancel Active SOS",
                "Enforces Guardian PIN authorization to disarm active panic alert.",
                0,
                () -> RegistryManager.isSosCancelRequiresPin(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setSosCancelRequiresPin(this, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_EMERGENCY_SOS);
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, RegistryManager.KEY_SIREN_FAMILY_ONLY,
                "Siren Dispatch Scope: Family Only (PERM_SIREN)",
                "Excludes GPS-only Friends from Emergency Panic / Acoustic Siren target dialog.",
                0,
                () -> RegistryManager.isSirenFamilyOnly(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setSirenFamilyOnly(this, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_EMERGENCY_SOS);
                }
            ));
        }

        navigator.pushPage("SOS_" + subId, SettingsHierarchyRegistry.CATEGORY_EMERGENCY_SOS, subId, subTitle.toUpperCase(Locale.US), "Settings > SOS & Siren > " + subTitle, holder[0], null, animate);
    }

    // ─── CAT 09: OFFLINE VAULT, SPARK CLOUD, FAILOVER & 14 JOBS ───────────────

    private View buildVaultSparkCategoryPage() {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout content = wrapInScrollPage(holder);

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER,
            "Offline Vault, Storage Retention & 7 DB TTLs",
            com.jdroidx.jfindme.R.drawable.ic_location_history,
            () -> "Queue: " + RegistryManager.getOfflineQueueMaxPoints(this) + " pts · Retention: " + RegistryManager.getStorageRetentionDays(this) + "d · Geocode: " + RegistryManager.getMaxGeocodeCacheSize(this),
            null,
            v -> openVaultSubPage("SUB_VAULT")
        ));
        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER,
            "Firebase Spark Quota & Fleet Partitioning",
            android.R.drawable.ic_dialog_info,
            () -> RegistryManager.getFirebasePlanTier(this) + " · " + RegistryManager.getSparkDailyDownloadMb(this) + "MB/d · Noise Gate: " + (int) RegistryManager.getDeadReckoningRadiusMeters(this) + "m",
            null,
            v -> openVaultSubPage("SUB_SPARK")
        ));
        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER,
            "Telemetry Failover & Closed-Loop Sentinel",
            android.R.drawable.ic_lock_idle_lock,
            () -> "ACK: " + RegistryManager.getClosedLoopAckTimeoutMs(this) + "ms · Circuit: " + RegistryManager.getMaxAckFailures(this) + " fails · " + (RegistryManager.isUnifiedDeviceIdSyncEnabled(this) ? "Unified ID" : "Dual-Path"),
            null,
            v -> openVaultSubPage("SUB_FAILOVER")
        ));
        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER,
            "14 Background Jobs & Engine Sentinels",
            com.jdroidx.jfindme.R.drawable.ic_settings_gears,
            () -> com.jdroidx.jfindme.service.BackgroundJobManager.INSTANCE.getAllJobs(this).size() + " Workers Configured (Tap to toggle, tune interval, or ⚡ RUN NOW)",
            () -> "14 JOBS",
            v -> openVaultSubPage("SUB_JOBS")
        ));

        return holder[0];
    }

    private void openVaultSubPage(String subId) {
        openVaultSubPage(subId, true);
    }

    private void openVaultSubPage(String subId, boolean animate) {
        if ("SUB_JOBS".equals(subId)) {
            BackgroundJobsConfigDialog.show(this, this::refreshAllBindings);
            return;
        }

        ScrollView[] holder = new ScrollView[1];
        LinearLayout content = wrapInScrollPage(holder);
        String subTitle;

        if ("SUB_VAULT".equals(subId)) {
            subTitle = "Offline Vault, Retention & DB TTLs";
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_offline_queue_max_points",
                "OFFLINE GPS VAULT CAPACITY",
                com.jdroidx.jfindme.R.drawable.ic_location_history,
                () -> "Buffer Capacity: " + RegistryManager.getOfflineQueueMaxPoints(this) + " Points (Circular offline queue)",
                v -> showOfflineQueueCapacityDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, "pref_sync_wifi_only",
                "Deferred Offline Sync on Wi-Fi Only",
                "Restricts non-SOS offline queue flush to unmetered Wi-Fi networks (SOS always bypasses).",
                0,
                () -> RegistryManager.isSyncWifiOnly(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setSyncWifiOnly(this, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER);
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_storage_retention_days",
                "DATABASE VACUUM & STORAGE RETENTION",
                android.R.drawable.ic_menu_manage,
                () -> "Rolling Retention: " + RegistryManager.getStorageRetentionDays(this) + " Days • WAL Compaction",
                v -> showStorageRetentionDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_max_geocode_cache_size",
                "REVERSE GEOCODE CACHE CAPACITY",
                android.R.drawable.ic_menu_mapmode,
                () -> "Max Cap: " + RegistryManager.getMaxGeocodeCacheSize(this) + " Entries (L7 Reverse Geocode Cache)",
                v -> showGeocodeCacheCapDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_db_engine_ttls",
                "DATABASE ENGINE TTL & QUERY LIMITS (7 SUB-RULES)",
                android.R.drawable.ic_menu_preferences,
                () -> "Sync Queue: " + RegistryManager.getSyncQueueTtlHours(this) + "h • Logs: " + RegistryManager.getSysLogTtlHours(this) + "h • Page Limit: " + RegistryManager.getDefaultPageLimit(this),
                v -> showDatabaseEngineTtlDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_RTDB_CACHE_SIZE_MB,
                "RTDB PERSISTENCE CACHE CEILING (MB)",
                android.R.drawable.ic_menu_save,
                () -> "Cloud Disk Cache: " + RegistryManager.getRtdbCacheSizeMb(this) + " MB (Range: 4..100 MB, Restart to apply)",
                v -> showRtdbCacheSizeDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_OFFLINE_SYNC_BATCH_SIZE,
                "OFFLINE SYNC BATCH SIZE & TIMEOUT",
                android.R.drawable.ic_popup_sync,
                () -> "Batch: " + RegistryManager.getOfflineSyncBatchSize(this) + " items • Latch Timeout: " + RegistryManager.getOfflineSyncTimeoutSec(this) + "s",
                v -> showOfflineSyncBatchTimeoutDialog()
            ));
        } else if ("SUB_SPARK".equals(subId)) {
            subTitle = "Firebase Spark Quota & Fleet";
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_firebase_plan_tier",
                "FIREBASE QUOTA & RESET RULES",
                android.R.drawable.ic_dialog_info,
                () -> {
                    com.jdroidx.jfindme.engine.sync.CloudQuotaRetentionEngine.QuotaStatus qs =
                        com.jdroidx.jfindme.engine.sync.CloudQuotaRetentionEngine.evaluateQuotaStatus(this);
                    String warnTag = qs.isRetentionOver90Percent() ? " 🚨>" + qs.getThresholdPct() + "%!" : "";
                    return "Plan: " + RegistryManager.getFirebasePlanTier(this)
                        + " • Exch: " + String.format(java.util.Locale.US, "%.1f", qs.getExchangeUsagePct()) + "%"
                        + " • Stored: " + String.format(java.util.Locale.US, "%.1f", qs.getStorageUsagePct()) + "%"
                        + " • Proj: " + String.format(java.util.Locale.US, "%.1f", qs.getProjectedMonthlyFillPct()) + "%" + warnTag;
                },
                v -> showSparkPlanQuotaDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_RTDB_STORAGE_CAP_MB,
                "RTDB STORAGE CAP & ALERT THRESHOLD",
                android.R.drawable.ic_menu_save,
                () -> "Storage Cap: " + RegistryManager.getRtdbStorageCapMb(this) + " MB • Warn/Trim Threshold: " + RegistryManager.getQuotaWarnThresholdPct(this) + "%",
                v -> showRtdbStorageCapAndThresholdDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_CLOUD_PRUNE_INTERVAL_HOURS,
                "CLOUD RTDB AUTO-PRUNE CADENCE & BATCH",
                android.R.drawable.ic_menu_delete,
                () -> "Sweep Every: " + RegistryManager.getCloudPruneIntervalHours(this) + "h • Batch Limit: " + RegistryManager.getCloudPruneBatchLimit(this) + " nodes",
                v -> showCloudPruneCadenceBatchDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, RegistryManager.KEY_SPARK_BANDWIDTH_SAVER_ENABLED,
                "Bandwidth Sentinel Guard (Save Quota)",
                "Deduplicates stationary GPS and enforces lean RTDB payloads.",
                0,
                () -> RegistryManager.isSparkBandwidthSaverEnabled(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setSparkBandwidthSaverEnabled(this, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER);
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, "pref_cross_platform_ios_sync_enabled",
                "Cross-Platform iOS Peer Sync",
                "Normalizes incoming Apple iOS peer telemetry payloads via PlatformCompatibilityGateway.",
                0,
                () -> RegistryManager.isCrossPlatformIosSyncEnabled(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setCrossPlatformIosSyncEnabled(this, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER);
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_DEAD_RECKONING_RADIUS_METERS,
                "SPATIAL DEAD-RECKONING NOISE GATE",
                android.R.drawable.ic_menu_compass,
                () -> "Noise Gate: " + (int) RegistryManager.getDeadReckoningRadiusMeters(this) + "m • Suppresses Stationary GPS",
                v -> showDeadReckoningRadiusDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "presence_pulse_interval_ms",
                "PRESENCE PULSE HEARTBEAT INTERVAL",
                android.R.drawable.ic_menu_recent_history,
                () -> "Cadence: " + (RegistryManager.getPresencePulseIntervalMs(this) / 1000) + "s • 28-Byte Presence Pulse",
                v -> showPresencePulseIntervalDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_ANTI_JUMP_MAX_SPEED_MPS,
                "ANTI-JUMP MAX PLAUSIBLE SPEED",
                android.R.drawable.ic_menu_directions,
                () -> "Threshold: " + (int) RegistryManager.getAntiJumpMaxSpeedMps(this) + " m/s • Rejects Single-Sample Coarse Teleports",
                v -> {
                    int current = (int) RegistryManager.getAntiJumpMaxSpeedMps(this);
                    showCustomNumericInputDialog("🛡️ Anti-Jump Max Plausible Speed", "Speed (10 - 300 m/s)", 10, 300, current, "m/s", chosen -> {
                        RegistryManager.setAntiJumpMaxSpeedMps(this, (float) chosen);
                        if (settingsModel != null) settingsModel.setAntiJumpMaxSpeedMps((float) chosen);
                        onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER);
                        UiArchitect.showSlideNotificationBanner(this, "Anti-Jump Speed Updated", "Max plausible speed set to " + chosen + " m/s", false, 2200, null, null);
                    });
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_ANTI_JUMP_COARSE_ACCURACY_M,
                "ANTI-JUMP COARSE ACCURACY GATE",
                android.R.drawable.ic_menu_mylocation,
                () -> "Coarse Gate: >" + (int) RegistryManager.getAntiJumpCoarseAccuracyMeters(this) + "m (or 0m missing) • Cell-Tower Filter",
                v -> {
                    int current = (int) RegistryManager.getAntiJumpCoarseAccuracyMeters(this);
                    showCustomNumericInputDialog("🛡️ Anti-Jump Coarse Accuracy Gate", "Accuracy (20 - 2000 m)", 20, 2000, current, "m", chosen -> {
                        RegistryManager.setAntiJumpCoarseAccuracyMeters(this, (float) chosen);
                        if (settingsModel != null) settingsModel.setAntiJumpCoarseAccuracyMeters((float) chosen);
                        onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER);
                        UiArchitect.showSlideNotificationBanner(this, "Coarse Accuracy Updated", "Anti-jump accuracy gate set to " + chosen + "m", false, 2200, null, null);
                    });
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_ANTI_JUMP_CONFIRM_RADIUS_M,
                "ANTI-JUMP CONFIRMATION RADIUS",
                android.R.drawable.ic_menu_mapmode,
                () -> "Confirm Window: " + (int) RegistryManager.getAntiJumpConfirmRadiusMeters(this) + "m • 2 Consecutive Fixes Required",
                v -> {
                    int current = (int) RegistryManager.getAntiJumpConfirmRadiusMeters(this);
                    showCustomNumericInputDialog("🛡️ Anti-Jump Confirmation Radius", "Radius (50 - 5000 m)", 50, 5000, current, "m", chosen -> {
                        RegistryManager.setAntiJumpConfirmRadiusMeters(this, (float) chosen);
                        if (settingsModel != null) settingsModel.setAntiJumpConfirmRadiusMeters((float) chosen);
                        onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER);
                        UiArchitect.showSlideNotificationBanner(this, "Confirm Radius Updated", "Anti-jump confirmation radius set to " + chosen + "m", false, 2200, null, null);
                    });
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_ANTI_JUMP_CONFIRM_WINDOW_SEC,
                "ANTI-JUMP CONFIRMATION WINDOW",
                android.R.drawable.ic_menu_recent_history,
                () -> "Time Window: " + RegistryManager.getAntiJumpConfirmWindowSec(this) + "s • Max Gap Between 2 Confirming Fixes",
                v -> {
                    int current = RegistryManager.getAntiJumpConfirmWindowSec(this);
                    showCustomNumericInputDialog("🛡️ Anti-Jump Confirmation Window", "Seconds (30 - 900)", 30, 900, current, "s", chosen -> {
                        RegistryManager.setAntiJumpConfirmWindowSec(this, chosen);
                        if (settingsModel != null) settingsModel.setAntiJumpConfirmWindowSec(chosen);
                        onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER);
                        UiArchitect.showSlideNotificationBanner(this, "Confirm Window Updated", "Anti-jump time window set to " + chosen + "s", false, 2200, null, null);
                    });
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "device_corresponding_group",
                "DEVICE CORRESPONDING GROUP (GROUP-BY)",
                android.R.drawable.ic_menu_myplaces,
                () -> "Hierarchy Group: " + RegistryManager.getDeviceCorrespondingGroup(this) + " • Relative Group-By Partition",
                v -> showDeviceGroupDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_AVATAR_THUMB_SIZE_PX,
                "AVATAR THUMBNAIL DIMENSION",
                android.R.drawable.ic_menu_gallery,
                () -> "Thumbnail: " + RegistryManager.getAvatarThumbSizePx(this) + "px (RTDB square crop resolution)",
                v -> {
                    int currentPx = RegistryManager.getAvatarThumbSizePx(this);
                    showCustomNumericInputDialog("🖼️ Avatar Thumbnail Dimension", "Pixels (64 - 256)", 64, 256, currentPx, "px", chosen -> {
                        RegistryManager.setAvatarThumbSizePx(this, chosen);
                        onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER);
                        UiArchitect.showSlideNotificationBanner(this, "Thumbnail Size Updated", "Avatar crop dimension set to " + chosen + "px", false, 2200, null, null);
                    });
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_AVATAR_TARGET_B64_BYTES,
                "AVATAR TARGET BASE64 SIZE",
                android.R.drawable.ic_menu_save,
                () -> "Target: " + RegistryManager.getAvatarTargetB64Bytes(this) + " chars (JPEG compression goal)",
                v -> {
                    int currentB = RegistryManager.getAvatarTargetB64Bytes(this);
                    int maxB = RegistryManager.getAvatarMaxB64Bytes(this);
                    showCustomNumericInputDialog("📦 Avatar Target Base64 Size", "Chars (2000 - " + maxB + ")", 2000, maxB, currentB, "B", chosen -> {
                        RegistryManager.setAvatarTargetB64Bytes(this, chosen);
                        onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER);
                        UiArchitect.showSlideNotificationBanner(this, "Avatar Target Updated", "Compression target set to " + chosen + " chars", false, 2200, null, null);
                    });
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_AVATAR_MAX_B64_BYTES,
                "AVATAR MAX BASE64 CAP",
                android.R.drawable.ic_menu_upload,
                () -> "Max Cap: " + RegistryManager.getAvatarMaxB64Bytes(this) + " chars (Strict <50,000 RTDB guard)",
                v -> {
                    int currentB = RegistryManager.getAvatarMaxB64Bytes(this);
                    showCustomNumericInputDialog("🛡️ Avatar Max Base64 Cap", "Chars (3000 - 49000)", 3000, 49000, currentB, "B", chosen -> {
                        RegistryManager.setAvatarMaxB64Bytes(this, chosen);
                        onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER);
                        UiArchitect.showSlideNotificationBanner(this, "Avatar Max Cap Updated", "Max payload cap set to " + chosen + " chars", false, 2200, null, null);
                    });
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_FLEET_HARDWARE_MAP,
                "DYNAMIC FLEET HARDWARE MAP",
                android.R.drawable.ic_menu_agenda,
                () -> "Dynamic Silicon Fleet: " + RegistryManager.getString(this, RegistryManager.KEY_FLEET_HARDWARE_MAP, RegistryManager.DEFAULT_FLEET_HARDWARE_MAP),
                v -> showFleetHardwareMapDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_DECOMMISSIONED_AGENT_IDS,
                "DECOMMISSIONED GHOST NODES (BLACKLIST)",
                android.R.drawable.ic_menu_delete,
                () -> "Excluded Ghost Nodes: " + RegistryManager.getString(this, RegistryManager.KEY_DECOMMISSIONED_AGENT_IDS, RegistryManager.DEFAULT_DECOMMISSIONED_AGENT_IDS),
                v -> showDecommissionedAgentIdsDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_RELATIVE_ROLES_MAP,
                "DYNAMIC RELATIONAL ROLE MATRIX",
                android.R.drawable.ic_menu_share,
                () -> "Relative Roles Matrix: " + RegistryManager.getRelativeRolesMap(this),
                v -> showRelativeRolesMapDialog()
            ));
        } else {
            subTitle = "Telemetry Failover & Closed-Loop";
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_closed_loop_ack_timeout_ms",
                "CLOSED-LOOP SERVER ACK TIMEOUT",
                android.R.drawable.ic_dialog_info,
                () -> "Timeout: " + RegistryManager.getClosedLoopAckTimeoutMs(this) + "ms (Server ACK deadline before failover)",
                v -> showClosedLoopAckTimeoutDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_device_sharing_timeout_ms",
                "DEVICE SHARING SYNC TIMEOUT",
                com.jdroidx.jfindme.R.drawable.ic_family_friends,
                () -> "Deadline: " + (RegistryManager.getDeviceSharingTimeoutMs(this) / 1000) + "s (Angel Butterfly progress watchdog)",
                v -> showDeviceSharingTimeoutDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_pairing_timeout_ms",
                "PAIRING CODE EXPIRATION TIMEOUT",
                com.jdroidx.jfindme.R.drawable.ic_settings_gears,
                () -> "Validity: " + (RegistryManager.getPairingTimeoutMs(this) / 60000) + " Mins (Invite code TTL)",
                v -> showPairingTimeoutDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_MAX_ACK_FAILURES,
                "CIRCUIT BREAKER FAILURE THRESHOLD",
                android.R.drawable.ic_lock_idle_lock,
                () -> "Threshold: " + RegistryManager.getMaxAckFailures(this) + " Timeouts (Circuit breaker trip count)",
                v -> showMaxAckFailuresDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_NODE_AUTH_COOLDOWN_SEC,
                "NODE AUTH RETRY COOLDOWN",
                android.R.drawable.ic_lock_idle_alarm,
                () -> "Cooldown: " + RegistryManager.getNodeAuthCooldownSec(this) + "s • Single-Flight Auth Storm Guard",
                v -> {
                    int current = RegistryManager.getNodeAuthCooldownSec(this);
                    showCustomNumericInputDialog("🔐 Node Auth Retry Cooldown", "Seconds (5 - 300)", 5, 300, current, "s", chosen -> {
                        RegistryManager.setNodeAuthCooldownSec(this, chosen);
                        if (settingsModel != null) settingsModel.setNodeAuthCooldownSec(chosen);
                        onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER);
                        UiArchitect.showSlideNotificationBanner(this, "Auth Cooldown Updated", "Node auth retry cooldown set to " + chosen + "s", false, 2200, null, null);
                    });
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_FAILOVER_SMS_TARGET,
                "BASEBAND SOS SMS BEACON TARGET",
                android.R.drawable.ic_dialog_email,
                () -> {
                    String sms = RegistryManager.getFailoverSmsTarget(this);
                    return (sms != null && !sms.trim().isEmpty()) ? "Recipient: " + sms + " (Level N3 zero-data beacon)" : "Not Configured (Tap to set Emergency SOS SMS Number)";
                },
                v -> showFailoverSmsDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, "pref_failover_sms_enabled",
                "Baseband SMS Failover (Zero-Data Beacon)",
                "Dispatches emergency coordinates over cellular SMS when internet is blocked.",
                0,
                () -> RegistryManager.isFailoverSmsEnabled(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setFailoverSmsEnabled(this, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER);
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_unified_device_id_sync",
                "UNIFIED DEVICE ID RTDB SYNC",
                com.jdroidx.jfindme.R.drawable.ic_settings_gears,
                () -> RegistryManager.isUnifiedDeviceIdSyncEnabled(this)
                    ? "Status: ACTIVE (Canonical single-path egress, zero HW_ duplication)"
                    : "Status: DUAL-PATH (Legacy mirror enabled)",
                v -> toggleUnifiedDeviceIdSync()
            ));
        }

        navigator.pushPage("VAULT_" + subId, SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER, subId, subTitle.toUpperCase(Locale.US), "Settings > Vault & Spark > " + subTitle, holder[0], null, animate);
    }

    // ─── CAT 10: MAP DISPLAY & GLOBAL AESTHETICS ──────────────────────────────

    private View buildMapAestheticsPage() {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout content = wrapInScrollPage(holder);

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_MAP_AESTHETICS,
            "Map Rendering, Clustering & Anti-Overlap",
            com.jdroidx.jfindme.R.drawable.ic_nav_map,
            () -> "Clustering: " + (RegistryManager.isSmartAvatarClusteringEnabled(this) ? "ON (10m)" : "OFF") + " · Throttle: " + RegistryManager.getMapRenderThrottleMs(this) + "ms · Spacing: " + Math.round(RegistryManager.getClusterSpacingDp(this)) + "dp",
            null,
            v -> openMapAestheticsSubPage("SUB_MAP_RENDER")
        ));

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_MAP_AESTHETICS,
            "Map Credentials & Measurement Units",
            android.R.drawable.ic_menu_preferences,
            () -> "Units: " + (RegistryManager.isUnitMetric(this) ? "Metric (km/h)" : "Imperial (mph)") + " · Google Maps API Key Configured",
            () -> RegistryManager.isUnitMetric(this) ? "KM/H" : "MPH",
            v -> openMapAestheticsSubPage("SUB_MAP_CREDS")
        ));

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_MAP_AESTHETICS,
            "Visual Theme & UI Gallery Consoles",
            com.jdroidx.jfindme.R.drawable.ic_edit,
            () -> {
                String mode = RegistryManager.isSystemDefaultThemeEnabled(this)
                    ? "OS Default"
                    : "Global Aesthetic (" + ThemeManager.THEME_NAMES[ThemeManager.getSelectedBaseThemeId(this)] + ")";
                int st = RegistryManager.getStageOverride(this);
                String stageLbl = st == -1 ? "AUTO" : (st >= 0 && st < UiArchitect.STAGES.length ? UiArchitect.STAGES[st].name() : "S" + st);
                return mode + " · Stage: " + stageLbl + " · " + (RegistryManager.isBordersEnabled(this) ? "Borders" : "Shadows");
            },
            () -> RegistryManager.isSystemDefaultThemeEnabled(this) ? "OS" : "DESIGN",
            v -> openMapAestheticsSubPage("SUB_MAP_THEME")
        ));

        return holder[0];
    }

    private void openMapAestheticsSubPage(String subId) {
        openMapAestheticsSubPage(subId, true);
    }

    private void openMapAestheticsSubPage(String subId, boolean animate) {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout content = wrapInScrollPage(holder);
        String subTitle;

        if ("SUB_MAP_RENDER".equals(subId)) {
            subTitle = "Map Rendering & Clustering";
            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, "pref_smart_avatar_clustering",
                "Smart Avatar Clustering (10m grouping)",
                "Groups closely co-located member pins into a cluster spiderweb.",
                0,
                () -> RegistryManager.isSmartAvatarClusteringEnabled(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setSmartAvatarClusteringEnabled(this, isChecked);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_MAP_AESTHETICS);
                }
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_map_render_throttle_ms",
                "MAP RENDER THROTTLE WINDOW",
                android.R.drawable.ic_menu_agenda,
                () -> "Render Throttle: " + RegistryManager.getMapRenderThrottleMs(this) + "ms (Prevents marker jitter)",
                v -> showMapRenderThrottleDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_cluster_spacing_dp",
                "ANTI-OVERLAP CLUSTER SPACING",
                android.R.drawable.ic_menu_sort_by_size,
                () -> "Cluster Spacing: " + Math.round(RegistryManager.getClusterSpacingDp(this)) + "dp (Minimum avatar separation)",
                v -> showClusterSpacingDialog()
            ));
            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_HEATMAP_RADIUS_PX,
                "THERMAL HEATMAP RADIUS & OPACITY",
                android.R.drawable.ic_menu_compass,
                () -> "Radius: " + RegistryManager.getHeatmapRadiusPx(this) + "px • Opacity: " + RegistryManager.getHeatmapOpacityPct(this) + "%",
                v -> showHeatmapRenderDialog()
            ));
        } else if ("SUB_MAP_CREDS".equals(subId)) {
            subTitle = "Credentials & Units";
            LinearLayout.LayoutParams lp = stdItemLp();
            View unitToggle = UiArchitect.createSegmentedToggle(this, "METRIC (KM/H)", "IMPERIAL (MPH)", RegistryManager.isUnitMetric(this), isLeft -> {
                RegistryManager.setUnitMetric(this, isLeft);
                onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_MAP_AESTHETICS);
                UiArchitect.showSlideNotificationBanner(this, "Units Preference", isLeft ? "Distance Units: Metric (km/h)" : "Distance Units: Imperial (mph)", false, 2200, null, null);
            });
            content.addView(unitToggle, lp);

            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, "pref_google_maps_api_key",
                "GOOGLE MAPS API CREDENTIALS",
                com.jdroidx.jfindme.R.drawable.ic_nav_map,
                () -> {
                    String k = RegistryManager.getGoogleMapsApiKey(this);
                    String masked = (k != null && k.length() > 10) ? k.substring(0, 8) + "..." + k.substring(k.length() - 4) : "Default Key";
                    return "Credentials: " + masked + " (Tap to edit Google Cloud Maps API Key)";
                },
                v -> showGoogleMapsApiKeyDialog()
            ));
        } else {
            subTitle = "Theme & Visual Gallery";
            ThemeManager.syncOsDynamicPalette(this);
            boolean isSystemMode = RegistryManager.isSystemDefaultThemeEnabled(this);
            LinearLayout.LayoutParams modeLp = stdItemLp();
            View themeModeToggle = UiArchitect.createSegmentedToggle(
                this,
                "SYSTEM DEFAULT (OS)",
                "GLOBAL AESTHETIC",
                isSystemMode,
                useSystemDefault -> {
                    if (useSystemDefault) {
                        ThemeManager.setSystemDefaultMode(this);
                    } else {
                        ThemeManager.setGlobalAestheticMode(this, true);
                    }
                    onPreferenceUpdated(RegistryManager.KEY_SYSTEM_DEFAULT_THEME);
                    onPreferenceUpdated(RegistryManager.KEY_AESTHETIC_OS_SHADE_SYNC);
                    onPreferenceUpdated(RegistryManager.KEY_THEME_ID);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_MAP_AESTHETICS);
                    safeRecreate();
                }
            );
            content.addView(themeModeToggle, modeLp);

            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_SYSTEM_DEFAULT_THEME,
                "THEME PALETTE & OS LIGHT/DARK MODE",
                com.jdroidx.jfindme.R.drawable.ic_edit,
                () -> {
                    int osThemeId = isDarkTheme() ? ThemeManager.THEME_OS_DARK : ThemeManager.THEME_OS_LIGHT;
                    String osPaletteInfo = ThemeManager.formatColorHex(ThemeManager.getGradientStart(osThemeId))
                            + " → " + ThemeManager.formatColorHex(ThemeManager.getGradientEnd(osThemeId));
                    String polarity = isDarkTheme() ? "OS Dark Active" : "OS Light Active";
                    if (RegistryManager.isSystemDefaultThemeEnabled(this)) {
                        return "Mode: Android OS Theme (" + polarity + " · " + osPaletteInfo + ") — Tap to switch swatch";
                    }
                    int baseIdx = ThemeManager.getSelectedBaseThemeId(this);
                    String defSuffix = (baseIdx == ThemeManager.THEME_SILVER_SLATE) ? " (Default)" : "";
                    return "Mode: Global Aesthetic (" + ThemeManager.THEME_NAMES[baseIdx] + defSuffix + " · " + polarity + ")";
                },
                v -> showGlobalAestheticThemeDialog()
            ));

            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_STAGE_OVERRIDE,
                "UNIVERSAL UI STAGE / DENSITY",
                com.jdroidx.jfindme.R.drawable.ic_nav_map,
                () -> {
                    int st = RegistryManager.getStageOverride(this);
                    String name = (st == -1) ? "AUTO (Responsive)" : (st >= 0 && st < UiArchitect.STAGES.length ? UiArchitect.STAGES[st].name() : "STAGE " + st);
                    return "Density: " + name + " (Avatars 44dp invariant · Icons scale with stage)";
                },
                v -> showStageOverrideDialog()
            ));

            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, RegistryManager.KEY_BORDERS_ENABLED,
                "Card Borders vs Elevation Shadows",
                "Enabled: 1.5dp crisp high-contrast borders. Disabled: smooth elevation shadows.",
                0,
                () -> RegistryManager.isBordersEnabled(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setBordersEnabled(this, isChecked);
                    onPreferenceUpdated(RegistryManager.KEY_BORDERS_ENABLED);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_MAP_AESTHETICS);
                    safeRecreate();
                }
            ));

            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_RADIUS_MODE,
                "SURFACE CORNER RADIUS",
                android.R.drawable.ic_menu_crop,
                () -> {
                    int r = RegistryManager.getRadiusMode(this);
                    return "Radius Mode: " + (r == 0 ? "Sharp (10dp)" : r == 2 ? "Max (60dp)" : "Modern (30dp - Default)");
                },
                v -> showRadiusModeDialog()
            ));

            content.addView(PreferenceViewFactory.createBoundSwitchCard(
                this, bindingBridge, RegistryManager.KEY_SCREEN_SAVER_ENABLED,
                "Screen Saver Mode (Auto-Dim)",
                "Dims this app window to minimum visibility after idle time. Touch restores brightness instantly.",
                0,
                () -> RegistryManager.isScreenSaverEnabled(this),
                (sw, isChecked, g) -> {
                    RegistryManager.setScreenSaverEnabled(this, isChecked);
                    onPreferenceUpdated(RegistryManager.KEY_SCREEN_SAVER_ENABLED);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_MAP_AESTHETICS);
                }
            ));

            content.addView(PreferenceViewFactory.createBoundSettingTile(
                this, bindingBridge, RegistryManager.KEY_SCREEN_SAVER_TIMEOUT_SEC,
                "SCREEN SAVER TIMEOUT & MIN BRIGHTNESS",
                android.R.drawable.ic_menu_day,
                () -> "Idle Timeout: " + RegistryManager.getScreenSaverTimeoutSec(this) + "s • Min Brightness: " + RegistryManager.getScreenSaverBrightnessPct(this) + "%",
                v -> showScreenSaverConfigDialog()
            ));

            LinearLayout.LayoutParams lp = stdItemLp();
            content.addView(createIconButton("GLOBAL UI & ICON ARCHITECT", com.jdroidx.jfindme.R.drawable.ic_edit, v -> safeLaunch(UiConfigActivity.class)), lp);
            content.addView(createIconButton("VISUAL THEME & COMPONENT GALLERY", com.jdroidx.jfindme.R.drawable.ic_nav_map, v -> safeLaunch(UiGalleryActivity.class)), lp);
        }

        navigator.pushPage("MAP_" + subId, SettingsHierarchyRegistry.CATEGORY_MAP_AESTHETICS, subId, subTitle.toUpperCase(Locale.US), "Settings > Map Aesthetics > " + subTitle, holder[0], null, animate);
    }

    // ─── CAT 11: 28 SCREEN MODULES & FORENSIC CONSOLES ────────────────────────

    private View buildScreenModulesCategoryPage() {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout content = wrapInScrollPage(holder);

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_SCREEN_MODULES,
            "Module 1: 🗺️ Tactical Live Maps & Radar",
            com.jdroidx.jfindme.R.drawable.ic_nav_map,
            () -> "Primary Live Vector Map & Real-Time Dual-Pane Radar HUD",
            () -> "2 SCREENS",
            v -> openScreenModulesSubPage("SUB_MOD_MAPS")
        ));

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_SCREEN_MODULES,
            "Module 2: 👥 Circle Mesh & Pairing Gateways",
            com.jdroidx.jfindme.R.drawable.ic_pairing_matrix,
            () -> "Pairing Gateway, Mesh Delegation, Family Roster & Access Control",
            () -> "4 SCREENS",
            v -> openScreenModulesSubPage("SUB_MOD_MESH")
        ));

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_SCREEN_MODULES,
            "Module 3: 👤 Identity, 3D Avatar & Governance",
            com.jdroidx.jfindme.R.drawable.ic_user_profile,
            () -> "Pupil Identity, 3D VRM Editor, Biometric Crop & Enterprise Org",
            () -> "4 SCREENS",
            v -> openScreenModulesSubPage("SUB_MOD_IDENTITY")
        ));

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_SCREEN_MODULES,
            "Module 4: 🌐 Geospatial & Safe Zone Cluster",
            com.jdroidx.jfindme.R.drawable.ic_safe_zone,
            () -> "Butterfly Rendezvous, Safe Zones, Breach Logs & Location Replay",
            () -> "4 SCREENS",
            v -> openScreenModulesSubPage("SUB_MOD_GEOSPATIAL")
        ));

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_SCREEN_MODULES,
            "Module 5: 🛡️ Device Privacy, Health & Alerts",
            com.jdroidx.jfindme.R.drawable.ic_privacy_lock,
            () -> "Permissions Hub, Privacy Protocol, Health Vitals, Alerts & Siren",
            () -> "5 SCREENS",
            v -> openScreenModulesSubPage("SUB_MOD_PRIVACY")
        ));

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_SCREEN_MODULES,
            "Module 6: 🔍 Forensic Vault, Audit & Diagnostics",
            com.jdroidx.jfindme.R.drawable.ic_system_audit,
            () -> "Forensic Vault, Watchdog Sentinel, SQLite Mgmt, Cloud & Logs",
            () -> "5 SCREENS",
            v -> openScreenModulesSubPage("SUB_MOD_VAULT")
        ));

        content.addView(PreferenceViewFactory.createCategoryCard(
            this, bindingBridge, SettingsHierarchyRegistry.CATEGORY_SCREEN_MODULES,
            "Module 7: ⚡ System Update, Purge & Maintenance",
            android.R.drawable.ic_menu_upload,
            () -> "Silent Update, Factory Reset Purge, Helpdesk & About Manifest",
            () -> "4 SCREENS",
            v -> openScreenModulesSubPage("SUB_MOD_MAINTENANCE")
        ));

        return holder[0];
    }

    private void openScreenModulesSubPage(String subId) {
        openScreenModulesSubPage(subId, true);
    }

    private void openScreenModulesSubPage(String subId, boolean animate) {
        ScrollView[] holder = new ScrollView[1];
        LinearLayout content = wrapInScrollPage(holder);
        String subTitle;

        if ("SUB_MOD_MAPS".equals(subId)) {
            subTitle = "Tactical Live Maps & Radar";
            content.addView(createScreenCard("PRIMARY LIVE MAP", "Vector Map with Marker Callouts, Direction Chevrons & SOS Trigger", "LIVE", null, com.jdroidx.jfindme.R.drawable.ic_nav_map, v -> safeLaunch(MapActivity.class)));
            content.addView(createScreenCard("TACTICAL DASHBOARD HUD", "Dual-Pane Real-Time Radar & Multi-Node Coordinate Telemetry", "RADAR", null, com.jdroidx.jfindme.R.drawable.ic_radar, v -> safeLaunch(MapActivity.class, intent -> intent.putExtra("LAUNCH_PANEL", "RADAR"))));
        } else if ("SUB_MOD_MESH".equals(subId)) {
            subTitle = "Circle Mesh & Pairing";
            content.addView(createScreenCard("NETWORK PAIRING GATEWAY", "Cloud PIN, QR Matrix Scanner & Nearby P2P Offline Discovery", "PAIRING", tv -> { badgeRosterTv = tv; if (cachedRosterCount >= 0) tv.setText(cachedRosterCount > 0 ? cachedRosterCount + " NODES" : "NO NODES"); }, com.jdroidx.jfindme.R.drawable.ic_pairing_matrix, v -> safeLaunch(NetworkGatewayActivity.class)));
            content.addView(createScreenCard("DEVICE SHARING & MESH DELEGATION", "Open Device Sharing Hub: History, Metadata & Peer Sharing", "SHARING", null, com.jdroidx.jfindme.R.drawable.ic_pairing_matrix, v -> safeLaunch(com.jdroidx.jfindme.ui.group.DeviceSharingActivity.class, null)));
            content.addView(createScreenCard("FAMILY & FRIENDS ROSTER", "Multi-Tier Circle Management, Guardians & Social Circles", "CIRCLE", null, com.jdroidx.jfindme.R.drawable.ic_family_friends, v -> safeLaunch(FamilyFriendsActivity.class)));
            content.addView(createScreenCard("MEMBER DOSSIER & ACL", "Node Profile, Medical Notes & Granular Access Control List", "ACL", null, com.jdroidx.jfindme.R.drawable.ic_user_profile, v -> safeLaunch(PersonDetailsActivity.class)));
        } else if ("SUB_MOD_IDENTITY".equals(subId)) {
            subTitle = "Identity, Avatar & Org";
            content.addView(createScreenCard("PUPIL IDENTITY PROFILE", "Hardware Silicon Anchor, Demographics & Medical Ledger", getNicknameBadgeText(), tv -> badgeProfileTv = tv, com.jdroidx.jfindme.R.drawable.ic_user_profile, v -> safeLaunch(ProfileActivity.class)));
            content.addView(createScreenCard("3D VRM AVATAR EDITOR", "Interactive 3D Model Customization, Mesh Rotation & Shaders", "3D VRM", null, com.jdroidx.jfindme.R.drawable.ic_edit, v -> safeLaunch(AvatarEditorActivity.class)));
            content.addView(createScreenCard("BIOMETRIC AVATAR CROP", "Circular Photo Masking & Aspect-Ratio Biometric Generator", "CROP", null, com.jdroidx.jfindme.R.drawable.ic_crop, v -> safeLaunch(AvatarCropActivity.class)));
            content.addView(createScreenCard("ENTERPRISE ORGANIZATION", "Corporate Multi-Tenancy Domain & Department Hierarchy", "TENANT", null, com.jdroidx.jfindme.R.drawable.ic_about_app, v -> safeLaunch(OrgActivity.class)));
        } else if ("SUB_MOD_GEOSPATIAL".equals(subId)) {
            subTitle = "Geospatial & Safe Zones";
            content.addView(createScreenCard("BUTTERFLY RENDEZVOUS HUB", "Dynamic Multi-Node Meeting Points, Vector Navigation & Fleet Quorum", "RENDEZVOUS", null, com.jdroidx.jfindme.R.drawable.ic_butterfly_point, v -> safeLaunch(com.jdroidx.jfindme.ui.management.ButterflyPointActivity.class)));
            content.addView(createScreenCard("SAFE ZONE MANAGER", "Circular & Polygon Perimeter Geofence Editor with Schedules", "GEOFENCE", tv -> { badgeZonesTv = tv; if (cachedSafeZoneCount >= 0) tv.setText(cachedSafeZoneCount > 0 ? cachedSafeZoneCount + " ZONES" : "EMPTY"); }, com.jdroidx.jfindme.R.drawable.ic_safe_zone, v -> safeLaunch(GeofenceActivity.class)));
            content.addView(createScreenCard("TRANSITION AUDIT LEDGER", "Perimeter Breach Ingress/Egress History, Filters & CSV Export", "LOGS", null, com.jdroidx.jfindme.R.drawable.ic_nav_notice, v -> safeLaunch(GeofenceNotificationActivity.class)));
            content.addView(createScreenCard("LOCATION LOGS & REPLAY", "Historical GPS Trajectory Playback with 1x/2x/5x Speeds", "REPLAY", tv -> { badgeHistoryTv = tv; if (cachedHistoryCount >= 0) tv.setText(cachedHistoryCount > 0 ? cachedHistoryCount + " PTS" : "EMPTY"); }, com.jdroidx.jfindme.R.drawable.ic_location_history, v -> safeLaunch(HistoryActivity.class)));
        } else if ("SUB_MOD_PRIVACY".equals(subId)) {
            subTitle = "Privacy, Health & Alerts";
            content.addView(createScreenCard("DEVICE PERMISSIONS & ACL HUB", "Grouped Mandatory, Background, OEM, Optional & ACL Toggles", "PERMS", tv -> badgePermissionsTv = tv, com.jdroidx.jfindme.R.drawable.ic_privacy_lock, v -> openCategoryPage(SettingsHierarchyRegistry.CATEGORY_PERMISSIONS, null)));
            content.addView(createScreenCard("IDENTITY SECURITY PROTOCOL", "Hardware Permissions, Root Kernel Audit & Ghost Mode Locks", "SECURITY", null, com.jdroidx.jfindme.R.drawable.ic_privacy_lock, v -> safeLaunch(PrivacyActivity.class)));
            content.addView(createScreenCard("DEVICE HEALTH & VITALS", "Battery Draw, Doze Mode State, RAM & Sensor Telemetry", getBatteryBadgeText(), tv -> badgeHealthTv = tv, com.jdroidx.jfindme.R.drawable.ic_device_health, v -> safeLaunch(HealthActivity.class)));
            content.addView(createScreenCard("SYSTEM NOTIFICATIONS & SYNC INBOX", "Live SafeZone Sync Queue & Notification Routing Hub", "ALERTS", null, com.jdroidx.jfindme.R.drawable.ic_nav_notice, v -> safeLaunch(NotifActivity.class)));
            content.addView(createScreenCard("ACOUSTIC EMERGENCY SIREN", "Emergency Horn & 5Hz Torch Flashlight Beacon Test", "SIREN", null, android.R.drawable.ic_lock_idle_alarm, v -> safeLaunch(AcousticSirenActivity.class)));
        } else if ("SUB_MOD_VAULT".equals(subId)) {
            subTitle = "Vault, Audit & Cloud";
            content.addView(createScreenCard("FORENSIC VAULT EXPLORER", "Encrypted Offline Telemetry Ledger & Direct Raw SQLite View", "VAULT", null, com.jdroidx.jfindme.R.drawable.ic_system_audit, v -> safeLaunch(ForensicVaultExplorerActivity.class)));
            content.addView(createScreenCard("WATCHDOG SENTINEL AUDIT", "Process Liveness, AlarmManager Heartbeat & Recovery Logs", "WATCHDOG", null, com.jdroidx.jfindme.R.drawable.ic_watchdog, v -> safeLaunch(WatchDogAuditActivity.class, wd -> wd.putExtra("VIEW_MODE", "STATE"))));
            content.addView(createScreenCard("DATABASE MANAGEMENT", "17 SQLite Tables Vacuum, Index Rebuild & Schema Optimization", "SQLITE", null, com.jdroidx.jfindme.R.drawable.ic_system_audit, v -> safeLaunch(DatabaseManagementActivity.class)));
            content.addView(createScreenCard("FIREBASE CLOUD MATRIX", "Realtime Database Connection Health, Latency Pings & Sync Tree", "CLOUD", null, com.jdroidx.jfindme.R.drawable.ic_pairing_matrix, v -> safeLaunch(FirebaseCloudMatrixActivity.class)));
            content.addView(createScreenCard("SYSTEM AUDIT LOG MATRIX", "Rolling Runtime Traces, Memory Dumps & Filtered Event Log", "LOGS", null, com.jdroidx.jfindme.R.drawable.ic_settings_gears, v -> safeLaunch(SystemLogActivity.class)));
        } else {
            subTitle = "Update & Maintenance";
            content.addView(createScreenCard("SYSTEM SILENT UPDATE", "In-Place Package Synchronization, GitHub & Drive Channels", getVersionBadgeText(), null, android.R.drawable.ic_menu_upload, v -> safeLaunch(SystemUpdateActivity.class)));
            content.addView(createScreenCard("FACTORY RESET & PURGE CONSOLE", "Selective SQLite Wipe, Pre-Uninstall Teardown & Reset", "RESET", null, com.jdroidx.jfindme.R.drawable.ic_system_audit, v -> safeLaunch(FactoryResetActivity.class)));
            content.addView(createScreenCard("HELP & SUPPORT CENTER", "Documentation, FAQs, Diagnostics Export & Helpdesk", "SUPPORT", null, com.jdroidx.jfindme.R.drawable.ic_help_support, v -> safeLaunch(HelpSupportActivity.class)));
            content.addView(createScreenCard("ABOUT JFINDME", "Licensing, EULA, Engine Manifest & Version Signatures", "ABOUT", null, android.R.drawable.ic_menu_info_details, v -> safeLaunch(AboutActivity.class)));
        }

        navigator.pushPage("MOD_" + subId, SettingsHierarchyRegistry.CATEGORY_SCREEN_MODULES, subId, subTitle.toUpperCase(Locale.US), "Settings > Screen Modules > " + subTitle, holder[0], null, animate);
    }

    /**
     * Asynchronously queries SQLite database for real-time telemetry badges.
     */
    private void loadLiveMetricsForScreens() {
        new Thread(() -> {
            int rosterCount = 0;
            int safeZoneCount = 0;
            int historyCount = 0;
            try {
                com.jdroidx.jfindme.data.repository.DeviceRepository repo = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(this);
                // [Variables] repo, rosterCount, safeZoneCount, historyCount | [Constants] TABLE_NAMES | [Dependencies] DeviceRepository | [Integration Points] Screen Modules Live Badges
                rosterCount = (int) repo.getRecordCount("master_roster");
                safeZoneCount = (int) repo.getRecordCount("safe_zones");
                historyCount = (int) repo.getRecordCount("location_event");
                if (historyCount == 0) {
                    historyCount = (int) repo.getRecordCount("location_history");
                }
            } catch (Exception e) {
                SystemLogger.w(TAG, "Database metric query non-fatal: " + e.getMessage());
            }

            cachedRosterCount = rosterCount;
            cachedSafeZoneCount = safeZoneCount;
            cachedHistoryCount = historyCount;

            final int fRoster = rosterCount;
            final int fZones = safeZoneCount;
            final int fHist = historyCount;

            runOnUiThread(() -> {
                if (badgeRosterTv != null) badgeRosterTv.setText(fRoster > 0 ? fRoster + " NODES" : "NO NODES");
                if (badgeZonesTv != null) badgeZonesTv.setText(fZones > 0 ? fZones + " ZONES" : "EMPTY");
                if (badgeHistoryTv != null) badgeHistoryTv.setText(fHist > 0 ? fHist + " PTS" : "EMPTY");
            });
        }).start();
    }

    private String getBatteryBadgeText() {
        try {
            IntentFilter ifilter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            Intent batteryStatus = registerReceiver(null, ifilter);
            if (batteryStatus != null) {
                int level = batteryStatus.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = batteryStatus.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                if (level >= 0 && scale > 0) {
                    int pct = (int) ((level / (float) scale) * 100);
                    return pct + "% BATT";
                }
            }
        } catch (Exception ignored) {}
        return "VITALS";
    }

    private String getNicknameBadgeText() {
        String nick = RegistryManager.getUserNickname(this);
        if (nick != null && !nick.trim().isEmpty() && !"Active Tracker".equals(nick)) {
            return nick.toUpperCase();
        }
        return "PROFILE";
    }

    private String getVersionBadgeText() {
        return "V" + BuildConfig.VERSION_NAME;
    }

    // [Variables]: activityClass, intent, customizer | [Constants]: TAG | [Dependencies]: Intent, SystemLogger, UiArchitect | [Integration Points]: Screen Navigation Cards & Deep Linking
    public interface IntentCustomizer {
        void customize(Intent intent);
    }

    /**
     * Crash-Proof Activity Launcher with UI boundary error handling and deep-link parameter customization.
     */
    private void safeLaunch(Class<?> activityClass, IntentCustomizer customizer) {
        try {
            Intent intent = new Intent(this, activityClass);
            if (customizer != null) {
                customizer.customize(intent);
            }
            startActivity(intent);
        } catch (Exception e) {
            SystemLogger.e(TAG, "Failed to launch " + activityClass.getSimpleName(), e);
            UiArchitect.showSlideNotificationBanner(this, "Module Launch Error", "Unable to open " + activityClass.getSimpleName() + ": " + e.getMessage(), true, 3000, null, null);
        }
    }

    private void safeLaunch(Class<?> activityClass) {
        safeLaunch(activityClass, null);
    }

    // ──────────────────────────────────────────────────────────────────────────
    // 🎨 UI COMPONENT BUILDERS (Reusable OOPS MVC Pattern)
    // ──────────────────────────────────────────────────────────────────────────

    private interface ViewBinder {
        void onBound(TextView textView);
    }

    private View createScreenCard(String title, String subtitle, String initialBadge, ViewBinder badgeBinder, int iconRes, View.OnClickListener listener) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        UiArchitect.applyCard(this, card, "CARD_STANDARD");
        int pad = scale(25);
        card.setPadding(pad, pad, pad, pad);
        card.setFocusable(true);
        card.setClickable(true);
        card.setOnClickListener(listener);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(getGradientStart());
        int iconSize = UiArchitect.getResponsiveIconSize(this, "ICON_STANDARD");
        card.addView(icon, new LinearLayout.LayoutParams(iconSize, iconSize));

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setPadding(scale(25), 0, scale(15), 0);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextColor(getTextColor());
        tvTitle.setTypeface(null, Typeface.BOLD);
        tvTitle.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_LABEL"));
        titleRow.addView(tvTitle);

        if (initialBadge != null && !initialBadge.isEmpty()) {
            TextView tvBadge = new TextView(this);
            tvBadge.setText(initialBadge);
            tvBadge.setTextColor(getGradientOverlayText());
            tvBadge.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_TINY"));
            tvBadge.setTypeface(null, Typeface.BOLD);
            tvBadge.setBackground(getSolidDrawable(getGradientStart(), scaleRadius(8)));
            int bPad = scale(10);
            tvBadge.setPadding(bPad, bPad / 3, bPad, bPad / 3);
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bLp.leftMargin = scale(15);
            tvBadge.setLayoutParams(bLp);
            titleRow.addView(tvBadge);

            if (badgeBinder != null) {
                badgeBinder.onBound(tvBadge);
            }
        }
        textCol.addView(titleRow);

        TextView tvSub = new TextView(this);
        tvSub.setText(subtitle);
        tvSub.setTextColor(getSecondaryTextColor());
        tvSub.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_MINI"));
        tvSub.setPadding(0, scale(6), 0, 0);
        textCol.addView(tvSub);

        card.addView(textCol);

        ImageView chevron = new ImageView(this);
        chevron.setImageResource(android.R.drawable.ic_media_play);
        chevron.setColorFilter(getSecondaryTextColor());
        int chSize = scale(35);
        card.addView(chevron, new LinearLayout.LayoutParams(chSize, chSize));

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(0, 0, 0, scale(15));
        card.setLayoutParams(cardLp);
        return card;
    }

    private LinearLayout.LayoutParams getCardParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        int cMargin = getResponsivePaddingQuota() + 10;
        lp.setMargins(0, 0, 0, cMargin);
        return lp;
    }

    @Override
    protected View createSectionHeader(String text) {
        TextView header = new TextView(this);
        header.setText(text);
        header.setTextColor(getGradientStart());
        header.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_HEADER"));
        header.setTypeface(null, Typeface.BOLD);
        int hPad = getResponsivePaddingQuota();
        header.setPadding(hPad / 2, hPad * 2, 0, hPad);
        return header;
    }

    protected View createSectionHeader(int resId) {
        return createSectionHeader(getString(resId));
    }

    @Override
    protected void setupLogic() {
        SystemLogger.d(TAG, "Settings Hub Synchronized.");
    }

    // ──────────────────────────────────────────────────────────────────────────
    // ⚙️ INTERACTIVE CONFIGURATION DIALOGS (With In-Place Instant Mutation)
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * Master Human-in-the-Loop Safe Recovery: Restores all universal engine parameters to enterprise defaults.
     */
        private void showChildPowerSaveStealthCadenceDialog() {
            long currentMins = RegistryManager.getStealthChildPowerSaveMins(this);
            final long[] options = { 5L, 10L, 15L, 30L, 45L, 60L };
            final String[] labels = {
                "5 Mins (High Frequency - Higher Battery)",
                "10 Mins (Active Ward Protection)",
                "15 Mins (Default - Recommended)",
                "30 Mins (Balanced Battery)",
                "45 Mins (Extended Battery)",
                "60 Mins (Ultra Low Power)"
            };
            int selected = 2;
            for (int i = 0; i < options.length; i++) {
                if (options[i] == currentMins) {
                    selected = i;
                    break;
                }
            }
            showSafeDialog(new android.app.AlertDialog.Builder(this)
                .setTitle("🛡️ Child / Power-Save Stealth Cadence")
                .setSingleChoiceItems(labels, selected, (dialog, which) -> {
                    long chosen = options[which];
                    RegistryManager.setStealthChildPowerSaveMins(this, chosen);
                    com.jdroidx.jfindme.service.StealthAlarmSentinelEngine.scheduleNextStealthPulse(this, 0L);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_LOCATION_CADENCE);
                    android.widget.Toast.makeText(this, "Child/Power-Save cadence set to " + chosen + " mins", android.widget.Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                })
                .setNegativeButton("CANCEL", null));
        }

        private void showStealthCadenceDialog() {
        long currentMins = RegistryManager.getStealthIntervalMins(this);
        final long[] options = { 15L, 30L, 45L, 60L, 120L, -1L };
        final String[] labels = {
            "15 Mins (Fast Cadence - Moderate Battery)",
            "30 Mins (Balanced - Recommended for School Hours)",
            "45 Mins (Extended Battery)",
            "60 Mins (Default - Maximum Battery Preservation)",
            "120 Mins (Ultra Low Power - 2 Hour Pings)",
            "Custom (Enter Minutes)..."
        };
        int selected = 3;
        for (int i = 0; i < options.length - 1; i++) {
            if (options[i] == currentMins) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("⏰ Stealth Dormant Cadence")
            .setSingleChoiceItems(labels, selected, (dialog, which) -> {
                long chosen = options[which];
                if (chosen == -1L) {
                    dialog.dismiss();
                    android.widget.EditText input = new android.widget.EditText(this);
                    input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
                    input.setText(String.valueOf(currentMins));
                    showSafeDialog(new android.app.AlertDialog.Builder(this)
                        .setTitle("Custom Stealth Cadence (Minutes)")
                        .setView(input)
                        .setPositiveButton("SAVE", (d2, w2) -> {
                            try {
                                long custom = Math.max(5L, Long.parseLong(input.getText().toString().trim()));
                                RegistryManager.setStealthIntervalMins(this, custom);
                                com.jdroidx.jfindme.service.StealthAlarmSentinelEngine.scheduleNextStealthPulse(this, custom);
                                if (tvStealthCadenceVal != null) {
                                    tvStealthCadenceVal.setText("Cadence: " + custom + " mins | Autonomous SIM and Alarm Sentinel");
                                }
                                onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_LOCATION_CADENCE);
                            } catch (Exception ignored) {}
                        })
                        .setNegativeButton("Cancel", null));
                    return;
                }
                RegistryManager.setStealthIntervalMins(this, chosen);
                com.jdroidx.jfindme.service.StealthAlarmSentinelEngine.scheduleNextStealthPulse(this, chosen);
                if (tvStealthCadenceVal != null) {
                    tvStealthCadenceVal.setText("Cadence: " + chosen + " mins | Autonomous SIM and Alarm Sentinel");
                }
                onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_LOCATION_CADENCE);
                UiArchitect.showSlideNotificationBanner(this, "Stealth Cadence", "Dormant wake cycle set to " + chosen + " minutes.", false, 2500, null, null);
                dialog.dismiss();
            })
            .setNegativeButton("Cancel", null)
            );
    }

    private void promptRestoreDefaults() {
        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("↺ Restore Recommended Defaults")
            .setMessage("Are you sure you want to restore all universal telemetry, cadence, geofencing, Butterfly, Spark, failover, and SOS parameters to enterprise recommended defaults?")
            .setPositiveButton("RESTORE DEFAULTS", (dialog, which) -> {
                String currentPin = RegistryManager.getGuardianPin(this);
                boolean hasPin = currentPin != null && !currentPin.trim().isEmpty();
                if (RegistryManager.isChildWardMode(this) || hasPin) {
                    com.jdroidx.jfindme.ui.base.SecurityDialogManager.showMasterPinPrompt(
                        this,
                        "Authorize Restore Defaults",
                        isAuthorized -> {
                            if (isAuthorized) {
                                executeRestoreDefaults();
                            }
                        }
                    );
                } else {
                    executeRestoreDefaults();
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void executeRestoreDefaults() {
        if (settingsController != null) {
            settingsController.resetToRecommendedDefaults();
        }
        refreshAllUniversalTextViews();
        onPreferenceUpdated(null);
        UiArchitect.showSlideNotificationBanner(this, "Defaults Restored", "All engine parameters reset to enterprise recommended defaults.", false, 3500, null, null);
    }

    private void refreshAllUniversalTextViews() {
        if (tvPingIntervalVal != null) {
            long pingSec = RegistryManager.getTrackingInterval(this) / 1000;
            String warning = pingSec < 30 ? " ⚠️ HIGH BATTERY DRAIN" : "";
            tvPingIntervalVal.setText("Active Cadence: " + pingSec + "s" + warning + " | Preset/Stepper Mode");
        }
        if (tvStealthCadenceVal != null) tvStealthCadenceVal.setText("Cadence: 60 mins | Autonomous SIM & Alarm Sentinel");
        if (tvMotionDutyVal != null) tvMotionDutyVal.setText("Still: 300s | Car: 10s | Walk: 20s");
        if (tvDisplacementVal != null) tvDisplacementVal.setText("Displacement: 0m (Suppresses stationary GPS jitter)");
        if (tvRoadSmoothingVal != null) tvRoadSmoothingVal.setText("Heading EMA: 0.35 | Measurement Noise R: 25");
        if (tvJitterVal != null) tvJitterVal.setText("Debounce: 15s (Temporal boundary anti-flutter)");
        if (tvRadiusVal != null) tvRadiusVal.setText("Default Radius: 100m (Base safe zone perimeter)");
        if (tvLowBatteryVal != null) tvLowBatteryVal.setText("Threshold: 20% (Triggers amber distress telemetry)");
        if (tvStaleVal != null) tvStaleVal.setText("Stale Window: 15 Min (Marks node amber inactive)");
        if (tvCriticalOfflineVal != null) tvCriticalOfflineVal.setText("Offline Window: 6 Hours (Marks node red offline)");
        if (tvDistantVal != null) tvDistantVal.setText("Panel Threshold: " + RegistryManager.getDistantDeviceThresholdMeters(this) + "m (Distance to float HUD panel)");
        if (tvMapThrottleVal != null) tvMapThrottleVal.setText("Render Throttle: " + RegistryManager.getMapRenderThrottleMs(this) + "ms (Sliding window prevents marker jitter)");
        if (tvClusterSpacingVal != null) tvClusterSpacingVal.setText("Cluster Spacing: " + (int) Math.round(RegistryManager.getClusterSpacingDp(this)) + "dp (Minimum avatar separation distance)");
        if (tvRadarRadiusVal != null) {
            tvRadarRadiusVal.setText("Radar Proximity Radius: " + RegistryManager.getRadarProximityRadiusMeters(this) + "m (Sky blue highlight threshold)");
        }
        if (tvRemoteLocateTimeoutVal != null) {
            tvRemoteLocateTimeoutVal.setText("Remote Locate Timeout: " + (RegistryManager.getRemoteLocateTimeoutMs(this) / 1000) + "s (Maximum GNSS response window)");
        }
        if (tvSirenDurationVal != null) tvSirenDurationVal.setText("Duration: 30s (Acoustic horn auto-silence timer)");
        if (tvSosCountdownVal != null) tvSosCountdownVal.setText("Countdown: 5s (Emergency abort cancellation window)");
        if (tvSosCooldownVal != null) tvSosCooldownVal.setText("Cooldown: 60s (Anti-duplicate trigger lockout)");
        if (tvSosAckVal != null) tvSosAckVal.setText("Timeout: 30 Min (Guardian acknowledgment reminder)");
        if (tvSosFanoutVal != null) tvSosFanoutVal.setText("Scope: ALL_CONTACTS (Contact distribution filter)");
        if (tvOfflineQueueVal != null) tvOfflineQueueVal.setText("Buffer Capacity: 500 Points (Circular offline queue)");
        if (tvPauseDurationVal != null) tvPauseDurationVal.setText("Window: 30 Min (Standby pause duration before auto-resume)");
        if (tvPinTtlVal != null) tvPinTtlVal.setText("TTL: 5 Min (NIST SP 800-63B pairing countdown)");
        if (tvClosedLoopTimeoutVal != null) tvClosedLoopTimeoutVal.setText("Timeout: " + RegistryManager.getClosedLoopAckTimeoutMs(this) + "ms (Server ACK round-trip deadline before failover)");
        if (tvDeviceSharingTimeoutVal != null) tvDeviceSharingTimeoutVal.setText("Deadline: " + (RegistryManager.getDeviceSharingTimeoutMs(this) / 1000) + "s (Angel Butterfly progress & sync watchdog)");
        if (tvPairingTimeoutVal != null) tvPairingTimeoutVal.setText("Validity: " + (RegistryManager.getPairingTimeoutMs(this) / 60000) + " Mins (Invite code & multi-device session TTL)");
        if (tvMaxAckFailuresVal != null) tvMaxAckFailuresVal.setText("Threshold: " + RegistryManager.getMaxAckFailures(this) + " Timeouts (Circuit breaker threshold before route switch)");
        if (tvFailoverSmsVal != null) {
            String sms = RegistryManager.getFailoverSmsTarget(this);
            tvFailoverSmsVal.setText((sms != null && !sms.trim().isEmpty()) ? "Recipient: " + sms + " (Level N3 zero-data beacon)" : "Not Configured (Tap to set Emergency SOS SMS Number)");
        }
        if (tvGoogleMapsApiKeyVal != null) {
            String mKey = RegistryManager.getGoogleMapsApiKey(this);
            String masked = (mKey != null && mKey.length() > 10)
                ? mKey.substring(0, 8) + "..." + mKey.substring(mKey.length() - 4)
                : "Default Key";
            tvGoogleMapsApiKeyVal.setText("Credentials: " + masked + " (Tap to edit Google Cloud Maps API Key)");
        }
        if (tvButterflyArrivalRadiusVal != null) {
            tvButterflyArrivalRadiusVal.setText("Perimeter: " + ((int) RegistryManager.getButterflyArrivalRadius(this)) + "m (Dynamic geofence arrival detection)");
        }
        if (tvButterflyExpiryVal != null) {
            tvButterflyExpiryVal.setText("Lifespan: " + RegistryManager.getButterflyExpiryHours(this) + " Hours (Default auto-archive TTL window)");
        }
        if (tvButterflyHysteresisVal != null) {
            tvButterflyHysteresisVal.setText("Deadband: " + ((int) RegistryManager.getButterflyHysteresisMeters(this)) + "m (Anti-flutter arrival latch threshold)");
        }
        if (tvButterflyMaxDistanceVal != null) {
            tvButterflyMaxDistanceVal.setText("Safeguard: " + ((int) RegistryManager.getButterflyMaxDistanceKm(this)) + " km (Human-in-the-loop warning confirmation)");
        }
        if (tvButterflyInvitationTimeoutVal != null) {
            tvButterflyInvitationTimeoutVal.setText("Timeout: " + RegistryManager.getButterflyInvitationTimeoutHours(this) + " Hours (Auto-revoke stale pending invitations)");
        }
        if (tvButterflyOverdueGraceVal != null) {
            tvButterflyOverdueGraceVal.setText("Grace Window: " + RegistryManager.getButterflyOverdueGraceMinutes(this) + " Minutes (Arrival window before auto-archive)");
        }
        if (tvButterflyForegroundSyncVal != null) {
            tvButterflyForegroundSyncVal.setText("Interval: " + RegistryManager.getButterflyForegroundSyncIntervalSec(this) + "s (Active rendezvous GPS motion cadence)");
        }
    }

    /**
     * Guardian PIN prompt for tamper-proof child mode with in-place zero-flicker reversion.
     */
    private void showPinPromptForChildMode(androidx.appcompat.widget.SwitchCompat switchCompat, boolean[] programmaticFlag, String storedPin) {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = getResponsivePaddingQuota();
        container.setPadding(pad, pad / 2, pad, pad / 2);

        EditText et = UiArchitect.createStyledDialogInput(this,
                "Enter 4-6 digit Guardian PIN",
                null,
                android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        container.addView(et);

        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(this)
            .setTitle("🛡️ Guardian PIN Verification")
            .setMessage("Enter Master Guardian PIN to unlock and disable Child Protection:")
            .setView(container)
            .setPositiveButton("UNLOCK", (d, which) -> {
                String entered = et.getText().toString().trim();
                if (RegistryManager.verifyMasterPin(this, entered)) {
                    RegistryManager.setChildWardMode(this, false);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_SECURITY_IDENTITY);
                    UiArchitect.showSlideNotificationBanner(this, "Protection Unlocked", "Child mode disabled with Guardian authorization.", false, 3000, null, null);
                } else {
                    revertSwitch(switchCompat, programmaticFlag);
                    UiArchitect.showSlideNotificationBanner(this, "Access Denied", "Incorrect Guardian PIN. Child mode remains active.", true, 3000, null, null);
                }
            })
            .setNegativeButton("CANCEL", (d, which) -> revertSwitch(switchCompat, programmaticFlag))
            .setOnCancelListener(d -> revertSwitch(switchCompat, programmaticFlag))
            .create();

        showSafeDialog(dialog);
    }

    private void revertSwitch(androidx.appcompat.widget.SwitchCompat switchCompat, boolean[] programmaticFlag) {
        if (switchCompat != null) {
            programmaticFlag[0] = true;
            switchCompat.setChecked(true);
            programmaticFlag[0] = false;
        }
    }

    private interface NumericValueCallback {
        void onValueConfirmed(int value);
    }

    /**
     * Reusable numeric prompt dialog with bounds validation and in-place feedback.
     */
    private void showCustomNumericInputDialog(String title, String hint, int min, int max, int currentVal, String unit, NumericValueCallback callback) {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = getResponsivePaddingQuota();
        container.setPadding(pad, pad / 2, pad, pad / 2);

        TextView rangeTv = new TextView(this);
        rangeTv.setText("Allowed range: " + min + " to " + max + (unit != null ? " " + unit : ""));
        rangeTv.setTextColor(getSecondaryTextColor());
        rangeTv.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_MINI"));
        rangeTv.setPadding(0, 0, 0, scale(15));
        container.addView(rangeTv);

        EditText et = UiArchitect.createStyledDialogInput(this,
                hint != null ? hint : "Enter number...",
                String.valueOf(currentVal),
                android.text.InputType.TYPE_CLASS_NUMBER);
        container.addView(et);

        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(this)
            .setTitle(title)
            .setView(container)
            .setPositiveButton("SAVE", (d, which) -> {
                String input = et.getText().toString().trim();
                try {
                    int val = Integer.parseInt(input);
                    if (val >= min && val <= max) {
                        if (callback != null) callback.onValueConfirmed(val);
                        onPreferenceUpdated(null);
                    } else {
                        UiArchitect.showSlideNotificationBanner(this, "Out of Range", "Value must be between " + min + " and " + max + (unit != null ? " " + unit : ""), true, 3000, null, null);
                    }
                } catch (NumberFormatException e) {
                    UiArchitect.showSlideNotificationBanner(this, "Invalid Format", "Please enter a valid numeric value.", true, 3000, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            .create();

        showSafeDialog(dialog);
    }

    private void showBatteryOptimizerDialog() {
        android.app.Dialog dialog = new android.app.Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getPrimaryColor());
        int p = scale(40);
        root.setPadding(p, p, p, p);

        TextView title = new TextView(this);
        title.setText("🔋 ENERGY & PING OPTIMIZER");
        title.setTextColor(getGradientStart());
        UiArchitect.applyText(this, title, "TEXT_HEADER");
        title.setPadding(0, 0, 0, 40);
        root.addView(title);

        LinearLayout stepperCard = new LinearLayout(this);
        stepperCard.setOrientation(LinearLayout.VERTICAL);
        UiArchitect.applyCard(this, stepperCard, "CARD_STANDARD");
        stepperCard.setPadding(30, 30, 30, 30);

        android.widget.Switch masterSwitch = new android.widget.Switch(this);
        masterSwitch.setText("🔋 DYNAMIC CADENCE STEPPER (10s - 3600s)");
        masterSwitch.setTextColor(getTextColor());
        masterSwitch.setChecked(prefs.getBoolean("pref_stepper_active", false));
        stepperCard.addView(masterSwitch);

        final LinearLayout stepperControls = new LinearLayout(this);
        stepperControls.setGravity(Gravity.CENTER);
        stepperControls.setAlpha(masterSwitch.isChecked() ? 1.0f : 0.4f);

        TextView valTv = new TextView(this);
        long currTrackMs = RegistryManager.getTrackingInterval(this);
        long currentVal = currTrackMs > 0 ? (currTrackMs / 1000) : (prefs.getLong("pref_manual_pulse", 30000L) / 1000);
        valTv.setText(currentVal + "s");
        valTv.setTextColor(getTextColor());
        valTv.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_HEADER"));
        valTv.setTypeface(null, Typeface.BOLD);
        valTv.setPadding(40, 0, 40, 0);

        int tacticalSize = scale(110);

        ImageView decBtn = new ImageView(this);
        decBtn.setImageResource(com.jdroidx.jfindme.R.drawable.ic_minus);
        decBtn.setColorFilter(getGradientOverlayText());
        decBtn.setBackground(getSolidDrawable(getGradientStart(), scaleRadius(15)));
        decBtn.setPadding(30, 30, 30, 30);
        decBtn.setOnClickListener(v -> {
            if (!masterSwitch.isChecked()) return;
            try {
                long val = Long.parseLong(valTv.getText().toString().replace("s", "").trim());
                if (val > 10) {
                    val -= 10;
                    valTv.setText(val + "s");
                    prefs.edit().putLong("pref_manual_pulse", val * 1000).apply();
                    RegistryManager.setTrackingInterval(this, val * 1000);
                    com.jdroidx.jfindme.service.BackgroundJobManager.INSTANCE.updateJobFrequency(this, "JOB_TRACKING_SERVICE", val);
                    updatePingCadenceSubtitle(val, "Manual Stepper");
                    v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
                }
            } catch (Exception ignored) {}
        });

        ImageView incBtn = new ImageView(this);
        incBtn.setImageResource(android.R.drawable.ic_input_add);
        incBtn.setColorFilter(getGradientOverlayText());
        incBtn.setBackground(getSolidDrawable(getGradientStart(), scaleRadius(15)));
        incBtn.setPadding(30, 30, 30, 30);
        incBtn.setOnClickListener(v -> {
            if (!masterSwitch.isChecked()) return;
            try {
                long val = Long.parseLong(valTv.getText().toString().replace("s", "").trim());
                if (val < 3600) {
                    val += 10;
                    valTv.setText(val + "s");
                    prefs.edit().putLong("pref_manual_pulse", val * 1000).apply();
                    RegistryManager.setTrackingInterval(this, val * 1000);
                    com.jdroidx.jfindme.service.BackgroundJobManager.INSTANCE.updateJobFrequency(this, "JOB_TRACKING_SERVICE", val);
                    updatePingCadenceSubtitle(val, "Manual Stepper");
                    v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
                }
            } catch (Exception ignored) {}
        });

        stepperControls.addView(decBtn, new LinearLayout.LayoutParams(tacticalSize, tacticalSize));
        stepperControls.addView(valTv);
        stepperControls.addView(incBtn, new LinearLayout.LayoutParams(tacticalSize, tacticalSize));
        stepperCard.addView(stepperControls);
        root.addView(stepperCard);

        TextView presetTitle = new TextView(this);
        presetTitle.setText("🔋 PRESET OPTIMIZATION NODES");
        presetTitle.setTextColor(getSecondaryTextColor());
        presetTitle.setPadding(0, 40, 0, 20);
        root.addView(presetTitle);

        LinearLayout presetCard = new LinearLayout(this);
        presetCard.setOrientation(LinearLayout.VERTICAL);
        UiArchitect.applyCard(this, presetCard, "CARD_STANDARD");

        final long[] vals = {60000L, 30000L, 15000L, 7000L, 1000L};
        final String[] names = {"ECO (60s)", "BALANCED (30s)", "ACTIVE (15s)", "HIGH (7s)", "EXTREME (1s)"};
        final java.util.List<android.widget.Switch> switches = new java.util.ArrayList<>();

        for (int i = 0; i < vals.length; i++) {
            final long v = vals[i];
            final String n = names[i];
            android.widget.Switch sw = new android.widget.Switch(this);
            sw.setText(n);
            sw.setTextColor(getTextColor());
            sw.setPadding(20, 20, 20, 20);
            sw.setChecked(!masterSwitch.isChecked() && prefs.getLong("pref_tracking_interval", 15000L) == v);
            switches.add(sw);
            sw.setOnClickListener(view -> {
                if (masterSwitch.isChecked()) {
                    sw.setChecked(false);
                    return;
                }
                for (android.widget.Switch s : switches) s.setChecked(false);
                sw.setChecked(true);
                RegistryManager.setTrackingInterval(this, v);
                updatePingCadenceSubtitle(v / 1000, n);
            });
            presetCard.addView(sw);
        }
        root.addView(presetCard);

        masterSwitch.setOnCheckedChangeListener((b, isChecked) -> {
            prefs.edit().putBoolean("pref_stepper_active", isChecked).apply();
            stepperControls.setAlpha(isChecked ? 1.0f : 0.3f);
            if (isChecked) {
                for (android.widget.Switch s : switches) s.setChecked(false);
                try {
                    long val = Long.parseLong(valTv.getText().toString().replace("s", "").trim()) * 1000;
                    RegistryManager.setTrackingInterval(this, val);
                    updatePingCadenceSubtitle(val / 1000, "Manual Stepper");
                } catch (Exception ignored) {}
            }
        });

        LinearLayout.LayoutParams oemBtnLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        oemBtnLp.setMargins(0, 25, 0, 10);
        View oemWhitelistBtn = createIconButton("⚡ CROSS-OEM AUTOSTART & BATTERY WHITELIST", com.jdroidx.jfindme.R.drawable.ic_device_health, v -> {
            dialog.dismiss();
            com.jdroidx.jfindme.engine.power.OEMPowerWhitelistManager.showOemGuidanceDialog(SettingsActivity.this);
        });
        root.addView(oemWhitelistBtn, oemBtnLp);

        dialog.setContentView(root);
        showSafeDialog(dialog);

        if (dialog.getWindow() != null) {
            android.view.WindowManager.LayoutParams lp = new android.view.WindowManager.LayoutParams();
            lp.copyFrom(dialog.getWindow().getAttributes());
            lp.width = (int) (getResources().getDisplayMetrics().widthPixels * 0.9);
            dialog.getWindow().setAttributes(lp);
        }
    }

    private void showGuardianRoleKeywordsDialog() {
        String current = RegistryManager.getGuardianRoleKeywords(this);
        UiArchitect.showInputPromptDialog(
            this,
            "Guardian & Parent Role Keywords",
            "Configure comma-separated keywords that classify a device as Parent or Guardian:\n(e.g. Guardian, Parent, Co-Parent, Admin, Root)",
            current,
            input -> {
                String clean = (input != null && !input.trim().isEmpty()) ? input.trim() : RegistryManager.DEFAULT_GUARDIAN_ROLE_KEYWORDS;
                RegistryManager.setGuardianRoleKeywords(this, clean);
                onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_SECURITY_IDENTITY);
                refreshAllBindings();
                UiArchitect.showSlideNotificationBanner(this, "Keywords Saved", "Guardian role keywords updated.", false, 2500, null, null);
            }
        );
    }

    private void showChildRoleKeywordsDialog() {
        String current = RegistryManager.getChildRoleKeywords(this);
        UiArchitect.showInputPromptDialog(
            this,
            "Child & Ward Role Keywords",
            "Configure comma-separated keywords that classify a device as Dependent Child or Ward:\n(e.g. Child, Daughter, Son, Ward, Dependent, Kid)",
            current,
            input -> {
                String clean = (input != null && !input.trim().isEmpty()) ? input.trim() : RegistryManager.DEFAULT_CHILD_ROLE_KEYWORDS;
                RegistryManager.setChildRoleKeywords(this, clean);
                onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_SECURITY_IDENTITY);
                refreshAllBindings();
                UiArchitect.showSlideNotificationBanner(this, "Keywords Saved", "Child role keywords updated.", false, 2500, null, null);
            }
        );
    }

    private void showPinTtlSelectionDialog() {
        int currentTtl = prefs.getInt("pairing_pin_ttl_minutes", 5);
        int[] values = {5, 10, 15, 20, 30};
        String customLabel = "✏️ Custom TTL (" + currentTtl + " Min)...";
        String[] options = {
            "5 Minutes (Recommended - NIST SP 800-63B)",
            "10 Minutes",
            "15 Minutes",
            "20 Minutes",
            "30 Minutes (Extended Pairing Window)",
            customLabel
        };
        int selectedIdx = options.length - 1;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == currentTtl) {
                selectedIdx = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("⏱️ Pairing PIN Expiry TTL")
            .setSingleChoiceItems(options, selectedIdx, (dialog, which) -> {
                dialog.dismiss();
                if (which == options.length - 1) {
                    showCustomNumericInputDialog("⏱️ Custom PIN TTL", "Minutes (1 - 120)", 1, 120, currentTtl, "Min", chosen -> {
                        prefs.edit().putInt("pairing_pin_ttl_minutes", chosen).apply();
                        if (tvPinTtlVal != null) {
                            tvPinTtlVal.setText("TTL: " + chosen + " Min (NIST SP 800-63B pairing countdown)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "PIN TTL Saved", "Pairing PIN Expiry TTL set to " + chosen + " minutes.", false, 2500, null, null);
                    });
                } else {
                    int chosen = values[which];
                    prefs.edit().putInt("pairing_pin_ttl_minutes", chosen).apply();
                    if (tvPinTtlVal != null) {
                        tvPinTtlVal.setText("TTL: " + chosen + " Min (NIST SP 800-63B pairing countdown)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "PIN TTL Saved", "Pairing PIN Expiry TTL set to " + chosen + " minutes.", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    /**
     * Phase 2 SSOT sync: pushes the 5 editable timing/retention fields to RTDB /zone_config/{zoneId}
     * for every locally cached SafeZone created by this device (no-op if offline or no zones yet).
     */
    private void syncDefaultZoneConfigToCloud() {
        try {
            String selfId = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(this);
            if (selfId == null || selfId.isEmpty()) return;
            java.util.List<com.jdroidx.jfindme.data.model.SafeZoneModel> zones =
                com.jdroidx.jfindme.data.local.DatabaseHelper.getInstance(this).getActiveSafeZones(true);
            for (com.jdroidx.jfindme.data.model.SafeZoneModel z : zones) {
                if (z != null && z.getZoneId() != null && !z.getZoneId().isEmpty()) {
                    com.jdroidx.jfindme.data.remote.FirebaseComm.syncZoneConfigFromRegistry(this, z.getZoneId(), selfId);
                }
            }
        } catch (Exception e) {
            com.jdroidx.jfindme.utils.SystemLogger.w("SettingsActivity", "zone_config cloud sync skipped: " + e.getMessage());
        }
    }

    private void showGeofenceJitterDialog() {
        long currentMs = RegistryManager.getGeofenceJitterDebounceMs(this);
        long[] values = {0L, 5000L, 30000L, 60000L, 120000L, 300000L};
        String customLabel = "✏️ Custom Debounce (" + (currentMs / 1000) + "s)...";
        String[] options = {
            "0s (Disabled - Instant Trigger)",
            "5s (High Sensitivity - Min Range)",
            "30s (Short Boundary Filter)",
            "60s (1 min - Urban Filter)",
            "120s (2 min - Balanced Standard / Recommended)",
            "300s (5 min - Max Anti-Flutter Range)",
            customLabel
        };
        int selectedIdx = options.length - 1;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == currentMs) {
                selectedIdx = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("⏱️ Perimeter Jitter Filter (Anti-Flutter)")
            .setSingleChoiceItems(options, selectedIdx, (dialog, which) -> {
                dialog.dismiss();
                if (which == options.length - 1) {
                    showCustomNumericInputDialog("⏱️ Custom Jitter Debounce", "Seconds (0 - 300)", 0, 300, (int)(currentMs / 1000), "s", chosen -> {
                        long chosenMs = chosen * 1000L;
                        RegistryManager.setGeofenceJitterDebounceMs(this, chosenMs);
                        syncDefaultZoneConfigToCloud();
                        if (tvJitterVal != null) {
                            tvJitterVal.setText("Debounce: " + chosen + "s (Temporal boundary anti-flutter)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Jitter Filter Updated", "Debounce threshold set to " + chosen + "s", false, 2500, null, null);
                    });
                } else {
                    long chosenMs = values[which];
                    RegistryManager.setGeofenceJitterDebounceMs(this, chosenMs);
                    syncDefaultZoneConfigToCloud();
                    if (tvJitterVal != null) {
                        tvJitterVal.setText("Debounce: " + (chosenMs / 1000) + "s (Temporal boundary anti-flutter)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Jitter Filter Updated", "Debounce threshold set to " + (chosenMs / 1000) + "s", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showDisplacementDialog() {
        float current = RegistryManager.getMinDisplacementMeters(this);
        float[] values = {0f, 5f, 10f, 25f};
        String customLabel = "✏️ Custom Displacement (" + (int)current + "m)...";
        String[] options = {
            "0m (Continuous Telemetry - Max Sensitivity / Default)",
            "5m (Fine Pedestrian Tracking)",
            "10m (City Balanced Mode)",
            "25m (Vehicle / Battery Saver - Max Range)",
            customLabel
        };
        int selected = options.length - 1;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("📍 Minimum Displacement Threshold")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                dialog.dismiss();
                if (which == options.length - 1) {
                    showCustomNumericInputDialog("📍 Custom Displacement Threshold", "Meters (0 - 500)", 0, 500, (int)current, "m", chosen -> {
                        RegistryManager.setMinDisplacementMeters(this, (float) chosen);
                        if (tvDisplacementVal != null) {
                            tvDisplacementVal.setText("Displacement: " + chosen + "m (Suppresses stationary GPS jitter)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Displacement Updated", "Displacement threshold set to " + chosen + "m", false, 2500, null, null);
                    });
                } else {
                    float chosen = values[which];
                    RegistryManager.setMinDisplacementMeters(this, chosen);
                    if (tvDisplacementVal != null) {
                        tvDisplacementVal.setText("Displacement: " + (int) chosen + "m (Suppresses stationary GPS jitter)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Displacement Updated", "Displacement threshold set to " + (int) chosen + "m", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showLowBatteryDialog() {
        int current = RegistryManager.getLowBatteryThreshold(this);
        int[] values = {10, 15, 20, 25};
        String customLabel = "✏️ Custom Threshold (" + current + "%)...";
        String[] options = {
            "10% (Critical Level Only)",
            "15% (Medium Warning)",
            "20% (Standard Level - Recommended / Default)",
            "25% (Early Warning Level)",
            customLabel
        };
        int selected = options.length - 1;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("🟡 Low Battery Warning Level")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                dialog.dismiss();
                if (which == options.length - 1) {
                    showCustomNumericInputDialog("🟡 Custom Low Battery Threshold", "Percentage (5 - 50)", 5, 50, current, "%", chosen -> {
                        RegistryManager.setLowBatteryThreshold(this, chosen);
                        if (tvLowBatteryVal != null) {
                            tvLowBatteryVal.setText("Threshold: " + chosen + "% (Triggers amber distress telemetry)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Low Battery Threshold", "Warning trigger set to " + chosen + "%", false, 2500, null, null);
                    });
                } else {
                    int chosen = values[which];
                    RegistryManager.setLowBatteryThreshold(this, chosen);
                    if (tvLowBatteryVal != null) {
                        tvLowBatteryVal.setText("Threshold: " + chosen + "% (Triggers amber distress telemetry)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Low Battery Threshold", "Warning trigger set to " + chosen + "%", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showStaleInactiveDialog() {
        int current = RegistryManager.getStaleInactiveMinutes(this);
        int[] values = {5, 15, 30, 60};
        String customLabel = "✏️ Custom Window (" + current + " Min)...";
        String[] options = {
            "5 Minutes (Strict / High Alert)",
            "15 Minutes (Balanced Standard - Default)",
            "30 Minutes (Relaxed Mode)",
            "60 Minutes (Casual Mode)",
            customLabel
        };
        int selected = options.length - 1;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("🟡 Inactive Stale Threshold (Amber)")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                dialog.dismiss();
                if (which == options.length - 1) {
                    showCustomNumericInputDialog("🟡 Custom Stale Window", "Minutes (1 - 360)", 1, 360, current, "Min", chosen -> {
                        RegistryManager.setStaleInactiveMinutes(this, chosen);
                        if (tvStaleVal != null) {
                            tvStaleVal.setText("Stale Window: " + chosen + " Min (Marks node amber inactive)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Stale Threshold Updated", "Amber warning set to " + chosen + " minutes", false, 2500, null, null);
                    });
                } else {
                    int chosen = values[which];
                    RegistryManager.setStaleInactiveMinutes(this, chosen);
                    if (tvStaleVal != null) {
                        tvStaleVal.setText("Stale Window: " + chosen + " Min (Marks node amber inactive)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Stale Threshold Updated", "Amber warning set to " + chosen + " minutes", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showCriticalOfflineDialog() {
        int current = RegistryManager.getCriticalOfflineHours(this);
        int[] values = {2, 6, 12, 24};
        String customLabel = "✏️ Custom Window (" + current + " Hours)...";
        String[] options = {
            "2 Hours (Strict Fleet)",
            "6 Hours (Balanced - Recommended / Default)",
            "12 Hours (Half-Day Extended)",
            "24 Hours (Full Day Extended)",
            customLabel
        };
        int selected = options.length - 1;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("🔴 Critical Offline Threshold (Red)")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                dialog.dismiss();
                if (which == options.length - 1) {
                    showCustomNumericInputDialog("🔴 Custom Critical Offline Window", "Hours (1 - 168)", 1, 168, current, "Hours", chosen -> {
                        RegistryManager.setCriticalOfflineHours(this, chosen);
                        if (tvCriticalOfflineVal != null) {
                            tvCriticalOfflineVal.setText("Offline Window: " + chosen + " Hours (Marks node red offline)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Offline Threshold Updated", "Red alert trigger set to " + chosen + " hours", false, 2500, null, null);
                    });
                } else {
                    int chosen = values[which];
                    RegistryManager.setCriticalOfflineHours(this, chosen);
                    if (tvCriticalOfflineVal != null) {
                        tvCriticalOfflineVal.setText("Offline Window: " + chosen + " Hours (Marks node red offline)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Offline Threshold Updated", "Red alert trigger set to " + chosen + " hours", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showSirenDurationDialog() {
        int current = RegistryManager.getSirenDurationSec(this);
        int[] values = {15, 30, 60, 120};
        String customLabel = "✏️ Custom Duration (" + current + "s)...";
        String[] options = {
            "15 Seconds (Brief Alert)",
            "30 Seconds (Standard - Recommended / Default)",
            "60 Seconds (Extended Siren)",
            "120 Seconds (Maximum Distress)",
            customLabel
        };
        int selected = options.length - 1;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("🔊 Siren Auto-Silence Duration")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                dialog.dismiss();
                if (which == options.length - 1) {
                    showCustomNumericInputDialog("🔊 Custom Siren Duration", "Seconds (5 - 600)", 5, 600, current, "s", chosen -> {
                        RegistryManager.setSirenDurationSec(this, chosen);
                        if (tvSirenDurationVal != null) {
                            tvSirenDurationVal.setText("Duration: " + chosen + "s (Acoustic horn auto-silence timer)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Siren Duration Updated", "Acoustic alarm set to " + chosen + " seconds", false, 2500, null, null);
                    });
                } else {
                    int chosen = values[which];
                    RegistryManager.setSirenDurationSec(this, chosen);
                    if (tvSirenDurationVal != null) {
                        tvSirenDurationVal.setText("Duration: " + chosen + "s (Acoustic horn auto-silence timer)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Siren Duration Updated", "Acoustic alarm set to " + chosen + " seconds", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showSosCountdownDialog() {
        int current = RegistryManager.getSosCountdownSec(this);
        int[] values = {1, 3, 5, 10, 15};
        String customLabel = "✏️ Custom Countdown (" + current + "s)...";
        String[] options = {
            "1 Second (Minimal Delay)",
            "3 Seconds (Quick Confirm)",
            "5 Seconds (Standard - Recommended / Default)",
            "10 Seconds (Deliberate)",
            "15 Seconds (Maximum Safety)",
            customLabel
        };
        int selected = options.length - 1;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("⏱️ Emergency SOS Confirmation Countdown")
            .setMessage("Time remaining after tap until broadcast begins. During this window, user can CANCEL the trigger.")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                dialog.dismiss();
                if (which == options.length - 1) {
                    showCustomNumericInputDialog("⏱️ Custom SOS Countdown", "Seconds (0 - 60)", 0, 60, current, "s", chosen -> {
                        RegistryManager.setSosCountdownSec(this, chosen);
                        if (tvSosCountdownVal != null) {
                            tvSosCountdownVal.setText("Countdown: " + chosen + "s (Emergency abort cancellation window)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Countdown Updated", "SOS confirmation timer: " + chosen + " seconds", false, 2500, null, null);
                    });
                } else {
                    int chosen = values[which];
                    RegistryManager.setSosCountdownSec(this, chosen);
                    if (tvSosCountdownVal != null) {
                        tvSosCountdownVal.setText("Countdown: " + chosen + "s (Emergency abort cancellation window)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Countdown Updated", "SOS confirmation timer: " + chosen + " seconds", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showSosCooldownDialog() {
        int current = RegistryManager.getSosCooldownSec(this);
        int[] values = {10, 30, 60, 120, 300};
        String customLabel = "✏️ Custom Cooldown (" + current + "s)...";
        String[] options = {
            "10 Seconds (Quick Re-trigger)",
            "30 Seconds (Balanced)",
            "60 Seconds (Standard - Recommended / Default)",
            "120 Seconds (Conservative)",
            "300 Seconds (Maximum Protection)",
            customLabel
        };
        int selected = options.length - 1;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("🔒 SOS Cooldown Window")
            .setMessage("Minimum time between consecutive SOS broadcasts. Prevents accidental duplicate triggers.")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                dialog.dismiss();
                if (which == options.length - 1) {
                    showCustomNumericInputDialog("🔒 Custom SOS Cooldown", "Seconds (5 - 600)", 5, 600, current, "s", chosen -> {
                        RegistryManager.setSosCooldownSec(this, chosen);
                        if (tvSosCooldownVal != null) {
                            tvSosCooldownVal.setText("Cooldown: " + chosen + "s (Anti-duplicate trigger lockout)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Cooldown Updated", "SOS cooldown: " + chosen + " seconds", false, 2500, null, null);
                    });
                } else {
                    int chosen = values[which];
                    RegistryManager.setSosCooldownSec(this, chosen);
                    if (tvSosCooldownVal != null) {
                        tvSosCooldownVal.setText("Cooldown: " + chosen + "s (Anti-duplicate trigger lockout)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Cooldown Updated", "SOS cooldown: " + chosen + " seconds", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showSosAckTimeoutDialog() {
        int currentSec = RegistryManager.getSosAckTimeoutSec(this);
        int[] minutes = {1, 5, 10, 15, 30};
        String customLabel = "✏️ Custom Timeout (" + (currentSec / 60) + " Min)...";
        String[] labels = {"1 Minute", "5 Minutes", "10 Minutes", "15 Minutes", "30 Minutes (Default)", customLabel};
        int selected = labels.length - 1;
        for (int i = 0; i < minutes.length; i++) {
            if (minutes[i] * 60 == currentSec) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("👤 SOS Acknowledgment Timeout")
            .setMessage("How long before guardian acknowledgment is considered 'missed'. Guardian sees this as a reminder to confirm receipt.")
            .setSingleChoiceItems(labels, selected, (dialog, which) -> {
                dialog.dismiss();
                if (which == labels.length - 1) {
                    showCustomNumericInputDialog("👤 Custom SOS ACK Timeout", "Minutes (1 - 180)", 1, 180, currentSec / 60, "Min", chosenMins -> {
                        int chosenSec = chosenMins * 60;
                        RegistryManager.setSosAckTimeoutSec(this, chosenSec);
                        if (tvSosAckVal != null) {
                            tvSosAckVal.setText("Timeout: " + chosenMins + " Min (Guardian acknowledgment reminder)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "ACK Timeout Updated", "Guardian acknowledgment timeout: " + chosenMins + " minute(s)", false, 2500, null, null);
                    });
                } else {
                    int chosenSec = minutes[which] * 60;
                    RegistryManager.setSosAckTimeoutSec(this, chosenSec);
                    if (tvSosAckVal != null) {
                        tvSosAckVal.setText("Timeout: " + (chosenSec / 60) + " Min (Guardian acknowledgment reminder)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "ACK Timeout Updated", "Guardian acknowledgment timeout: " + minutes[which] + " minute(s)", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showSosFanoutScopeDialog() {
        String current = RegistryManager.getSosFanoutScope(this);
        String[] options = {"All Contacts (Global Broadcast)", "Group Only (Team/Family)", "Family Only (Ward Mode)"};
        int selected = 0;
        if ("group_only".equals(current)) selected = 1;
        else if ("family_only".equals(current)) selected = 2;

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("📡 SOS Fan-Out Scope")
            .setMessage("Control which contacts receive the emergency alert when SOS is triggered.\n\n• All Contacts: Everyone in your network\n• Group Only: Current group members\n• Family Only: Ward/family mode only")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                String scope = which == 0 ? "all_contacts" : (which == 1 ? "group_only" : "family_only");
                RegistryManager.setSosFanoutScope(this, scope);
                if (tvSosFanoutVal != null) {
                    tvSosFanoutVal.setText("Scope: " + scope.toUpperCase() + " (Contact distribution filter)");
                }
                UiArchitect.showSlideNotificationBanner(this, "Fan-out Scope Updated", "SOS alerts will target: " + options[which], false, 2500, null, null);
                dialog.dismiss();
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showOfflineQueueCapacityDialog() {
        int current = RegistryManager.getOfflineQueueMaxPoints(this);
        int[] values = {100, 250, 500, 1000};
        String customLabel = "✏️ Custom Capacity (" + current + " Points)...";
        String[] options = {
            "100 Points (~1 Hour @ 30s interval)",
            "250 Points (~2-3 Hours @ 30s interval)",
            "500 Points (Standard - Recommended / Default)",
            "1000 Points (Forensic Extended Queue)",
            customLabel
        };
        int selected = options.length - 1;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("📦 Offline GPS Vault Capacity")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                dialog.dismiss();
                if (which == options.length - 1) {
                    showCustomNumericInputDialog("📦 Custom Vault Capacity", "Points (50 - 5000)", 50, 5000, current, "Points", chosen -> {
                        RegistryManager.setOfflineQueueMaxPoints(this, chosen);
                        if (tvOfflineQueueVal != null) {
                            tvOfflineQueueVal.setText("Buffer Capacity: " + chosen + " Points (Circular offline queue)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Vault Capacity Updated", "Max offline buffer set to " + chosen + " points", false, 2500, null, null);
                    });
                } else {
                    int chosen = values[which];
                    RegistryManager.setOfflineQueueMaxPoints(this, chosen);
                    if (tvOfflineQueueVal != null) {
                        tvOfflineQueueVal.setText("Buffer Capacity: " + chosen + " Points (Circular offline queue)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Vault Capacity Updated", "Max offline buffer set to " + chosen + " points", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    // [Variables] | [Constants] | [Dependencies] | [Integration Points]
    // SHA-256 Masked Configuration Dialog: Saves updated purge phrase through cryptographic hash pipeline
    private void showPurgeSafetyPhraseDialog() {
        UiArchitect.showInputPromptDialog(this,
            "Master Purge Safety Password",
            "Configure administrative override password for force purging unlinked nodes:",
            "",
            newPhrase -> {
                if (newPhrase != null && newPhrase.trim().length() >= 4) {
                    RegistryManager.setPurgeSafetyPhrase(this, newPhrase.trim());
                    if (tvPurgePhraseVal != null) {
                        tvPurgePhraseVal.setText("Passphrase: ●●●●●●●● (Encrypted) (Required for factory wipe)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Safety Phrase Updated", "Master purge override password saved securely.", false, 3000, null, null);
                } else {
                    UiArchitect.showSlideNotificationBanner(this, "Invalid Phrase", "Safety phrase must contain at least 4 characters.", true, 3000, null, null);
                }
            }
        );
    }

    private void showClosedLoopAckTimeoutDialog() {
        long current = RegistryManager.getClosedLoopAckTimeoutMs(this);
        long[] values = {2000L, 3000L, 5000L, 8000L, 10000L};
        String[] options = {
            "2000 ms (Aggressive Failover • High Sensitivity)",
            "3000 ms (Rapid Adaptive Failover)",
            "5000 ms (Recommended Standard Default)",
            "8000 ms (Tolerant • High-Jitter Cell Tower)",
            "10000 ms (Extended • Slow 2G/3G Cellular)"
        };
        int selected = 2;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("⏱️ Closed-Loop Server ACK Timeout")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                long chosen = values[which];
                RegistryManager.setClosedLoopAckTimeoutMs(this, chosen);
                if (tvClosedLoopTimeoutVal != null) {
                    tvClosedLoopTimeoutVal.setText("Timeout: " + chosen + "ms (Server ACK round-trip deadline before failover)");
                }
                UiArchitect.showSlideNotificationBanner(this, "ACK Timeout Mutated", "Closed-loop timeout set to " + chosen + "ms", false, 2500, null, null);
                dialog.dismiss();
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showDeviceSharingTimeoutDialog() {
        String[] options = new String[]{
            "⏱️ 10 Seconds (Fast Mesh / Local Wi-Fi)",
            "⏱️ 15 Seconds (Standard SLA Baseline - Recommended)",
            "⏱️ 30 Seconds (High-Latency Cellular / Low Signal)",
            "⏱️ 60 Seconds (Extended Global Roaming Timeout)"
        };
        long[] values = new long[]{10000L, 15000L, 30000L, 60000L};
        long current = RegistryManager.getDeviceSharingTimeoutMs(this);
        int selected = 1;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) { selected = i; break; }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("⏱️ Device Sharing Sync Timeout")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                long chosen = values[which];
                RegistryManager.setDeviceSharingTimeoutMs(this, chosen);
                if (tvDeviceSharingTimeoutVal != null) {
                    tvDeviceSharingTimeoutVal.setText("Deadline: " + (chosen / 1000) + "s (Angel Butterfly progress & sync watchdog)");
                }
                UiArchitect.showSlideNotificationBanner(this, "SHARING TIMEOUT MUTATED", "Device sharing timeout set to " + (chosen / 1000) + "s", false, 2500, null, null);
                dialog.dismiss();
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showPairingTimeoutDialog() {
        String[] options = new String[]{
            "⏱️ 5 Minutes (Strict Security)",
            "⏱️ 10 Minutes (Standard Pairing)",
            "⏱️ 15 Minutes (Fleet Multi-Device Rollout)",
            "⏱️ 30 Minutes (Extended Classroom / Family Session)",
            "⏱️ 60 Minutes (Max Administrative Grace Period)"
        };
        long[] values = new long[]{5 * 60 * 1000L, 10 * 60 * 1000L, 15 * 60 * 1000L, 30 * 60 * 1000L, 60 * 60 * 1000L};
        long current = RegistryManager.getPairingTimeoutMs(this);
        int selected = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) { selected = i; break; }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("⏱️ Pairing Code Expiration Timeout")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                long chosen = values[which];
                RegistryManager.setPairingTimeoutMs(this, chosen);
                if (tvPairingTimeoutVal != null) {
                    tvPairingTimeoutVal.setText("Validity: " + (chosen / 60000) + " Mins (Invite code & multi-device session TTL)");
                }
                UiArchitect.showSlideNotificationBanner(this, "PAIRING TIMEOUT MUTATED", "Pairing code expiration set to " + (chosen / 60000) + " minutes", false, 2500, null, null);
                dialog.dismiss();
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showGoogleMapsApiKeyDialog() {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = getResponsivePaddingQuota();
        container.setPadding(pad, pad / 2, pad, pad / 2);

        int overlayColor = getGradientOverlayText();
        boolean isLightOverlay = ThemeManager.isLightColor(overlayColor);
        TextView tvHelp = new TextView(this);
        tvHelp.setText("Enter your Google Cloud Console Maps API Key for package com.jdroidx.jfindme. This key is used dynamically by the Map Engine to authenticate vector tiles and Google Play Services.");
        tvHelp.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_MINI"));
        tvHelp.setTextColor(isLightOverlay ? Color.parseColor("#CCFFFFFF") : Color.parseColor("#334155"));
        tvHelp.setPadding(0, 0, 0, 16);
        container.addView(tvHelp);

        EditText et = UiArchitect.createStyledDialogInput(this,
                "AIzaSy...",
                RegistryManager.getGoogleMapsApiKey(this),
                android.text.InputType.TYPE_CLASS_TEXT);
        container.addView(et);

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("🗺️ Google Maps API Key")
            .setView(container)
            .setPositiveButton("SAVE KEY", (d, which) -> {
                String input = et.getText().toString().trim();
                RegistryManager.setGoogleMapsApiKey(this, input);
                if (tvGoogleMapsApiKeyVal != null) {
                    String masked = (input.length() > 10) ? input.substring(0, 8) + "..." + input.substring(input.length() - 4) : "Default Key";
                    tvGoogleMapsApiKeyVal.setText("Credentials: " + masked + " (Tap to edit Google Cloud Maps API Key)");
                }
                UiArchitect.showSlideNotificationBanner(this, "Maps Credentials Saved", "New Google Maps API Key persisted. Restart Map to apply.", false, 3500, null, null);
                android.widget.Toast.makeText(this, "✅ Google Maps API Key saved dynamically.", android.widget.Toast.LENGTH_SHORT).show();
            })
            .setNeutralButton("RESET DEFAULT", (d, which) -> {
                RegistryManager.setGoogleMapsApiKey(this, "");
                if (tvGoogleMapsApiKeyVal != null) {
                    tvGoogleMapsApiKeyVal.setText("Credentials: Default Key (Tap to edit Google Cloud Maps API Key)");
                }
                UiArchitect.showSlideNotificationBanner(this, "Reset to Default", "Reverted to application default Google Maps key.", false, 2500, null, null);
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showMaxAckFailuresDialog() {
        int current = RegistryManager.getMaxAckFailures(this);
        int[] values = {1, 2, 3, 5};
        String[] options = {
            "1 Missed ACK (Instant Trip • Zero Tolerance)",
            "2 Missed ACKs (Recommended • Balanced Circuit Breaker)",
            "3 Missed ACKs (Moderate Tolerance)",
            "5 Missed ACKs (High Tolerance • Flaky Coverage)"
        };
        int selected = 1;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("⚡ Circuit Breaker Failure Threshold")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                int chosen = values[which];
                RegistryManager.setMaxAckFailures(this, chosen);
                if (tvMaxAckFailuresVal != null) {
                    tvMaxAckFailuresVal.setText("Threshold: " + chosen + " Timeouts (Circuit breaker threshold before route switch)");
                }
                UiArchitect.showSlideNotificationBanner(this, "Failure Threshold Mutated", "Route fails over after " + chosen + " consecutive missed ACKs.", false, 2500, null, null);
                dialog.dismiss();
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showFailoverSmsDialog() {
        String currentSms = RegistryManager.getFailoverSmsTarget(this);
        UiArchitect.showInputPromptDialog(this,
            "Baseband SOS SMS Beacon Target",
            "Enter emergency phone number to receive zero-data SMS beacon telemetry when data is blocked (Level N3 SOS Failover):",
            currentSms != null ? currentSms : "",
            newNumber -> {
                if (newNumber != null) {
                    String clean = newNumber.trim();
                    RegistryManager.setFailoverSmsTarget(this, clean);
                    if (tvFailoverSmsVal != null) {
                        tvFailoverSmsVal.setText(!clean.isEmpty() ? "Recipient: " + clean + " (Level N3 zero-data beacon)" : "Not Configured (Tap to set Emergency SOS SMS Number)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "SOS SMS Target Saved", !clean.isEmpty() ? "Failover SMS recipient set to: " + clean : "Failover SMS beacon disabled.", false, 3000, null, null);
                }
            }
        );
    }

    // [Variables] currentTarget, clean | [Constants] DEFAULT_PRIME_TARGET_ID | [Dependencies] RegistryManager, UiArchitect, FirebaseComm | [Integration Points] SettingsActivity, MapActivity, MapViewModel, LocationRepository
    private void showPrimeTargetDeviceDialog() {
        String currentTarget = RegistryManager.getPrimeTargetDeviceId(this);
        String defaultTarget = RegistryManager.DEFAULT_PRIME_TARGET_ID;
        UiArchitect.showInputPromptDialog(this,
            "Primary Child / Ward Target Device",
            "Enter the 8-character Agent ID for the primary Child / Protected Ward to anchor at Priority 0:",
            currentTarget != null && !currentTarget.isEmpty() ? currentTarget : (defaultTarget != null && !defaultTarget.isEmpty() ? defaultTarget : "TARGET01"),
            newTarget -> {
                if (newTarget != null) {
                    String clean = com.jdroidx.jfindme.data.remote.FirebaseComm.sanitizeAgentId(newTarget).trim();
                    if (!clean.isEmpty()) {
                        RegistryManager.setPrimeTargetDeviceId(this, clean);
                        if (tvPrimeTargetVal != null) {
                            tvPrimeTargetVal.setText("Target ID: " + clean + " (Priority 0 Monitored Ward)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Target Ward Updated", "Primary monitored ward set to: " + clean, false, 3000, null, null);
                    } else {
                        UiArchitect.showSlideNotificationBanner(this, "Invalid Target ID", "Device ID cannot be empty.", true, 3000, null, null);
                    }
                }
            }
        );
    }

    // [Variables] currentName, clean | [Constants] DEFAULT_PRIME_TARGET_NAME | [Dependencies] RegistryManager, UiArchitect | [Integration Points] SettingsActivity, MapActivity, MapViewModel, LocationRepository
    private void showPrimeTargetNameDialog() {
        String currentName = RegistryManager.getPrimeTargetName(this);
        UiArchitect.showInputPromptDialog(this,
            "Primary Child / Ward Target Name",
            "Enter the display name for the primary Child / Protected Ward to anchor at Priority 0 (Default: RIDDHI):",
            currentName != null ? currentName : "RIDDHI",
            newName -> {
                if (newName != null) {
                    String clean = newName.trim();
                    if (!clean.isEmpty()) {
                        RegistryManager.setPrimeTargetName(this, clean);
                        if (tvPrimeTargetNameVal != null) {
                            tvPrimeTargetNameVal.setText("Target Name: " + clean + " (Priority 0 Monitored Ward Name)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Target Ward Name Updated", "Primary monitored ward name set to: " + clean, false, 3000, null, null);
                    } else {
                        UiArchitect.showSlideNotificationBanner(this, "Invalid Target Name", "Name cannot be empty.", true, 3000, null, null);
                    }
                }
            }
        );
    }

    // [Variables] currentHost, clean, newHost | [Constants] DEFAULT_CIRCLE_HOST_DEVICE_ID | [Dependencies] RegistryManager, UiArchitect, DatabaseHelper, FirebaseComm | [Integration Points] SettingsActivity, DevicePresentationResolver
    private void showCircleHostIdDialog() {
        String currentHost = RegistryManager.getCircleHostDeviceId(this);
        UiArchitect.showInputPromptDialog(this,
            "Root Circle Host Device ID",
            "Enter the 8-character Agent ID for the Circle Host / Master Guardian:",
            currentHost != null && !currentHost.isEmpty() ? currentHost : RegistryManager.DEFAULT_CIRCLE_HOST_DEVICE_ID,
            newHost -> {
                if (newHost != null) {
                    String clean = com.jdroidx.jfindme.data.remote.FirebaseComm.sanitizeAgentId(newHost).trim();
                    if (!clean.isEmpty()) {
                        RegistryManager.setCircleHostDeviceId(this, clean);
                        settingsViewModel.setDynamicConfig("circle_host_device_id", clean, "Primary Circle Host Device ID", 0L);
                        if (tvCircleHostIdVal != null) {
                            tvCircleHostIdVal.setText("Host ID: " + clean + " (Master Guardian Silicon Anchor)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Host Device Updated", "Circle Host Anchor set to: " + clean, false, 3000, null, null);
                    } else {
                        UiArchitect.showSlideNotificationBanner(this, "Invalid Host ID", "Host ID cannot be empty.", true, 3000, null, null);
                    }
                }
            }
        );
    }

    // [Variables] currentName, clean, newName | [Constants] DEFAULT_CIRCLE_HOST_NAME | [Dependencies] RegistryManager, UiArchitect, DatabaseHelper | [Integration Points] SettingsActivity, DevicePresentationResolver
    private void showCircleHostNameDialog() {
        String currentName = RegistryManager.getCircleHostName(this);
        UiArchitect.showInputPromptDialog(this,
            "Root Circle Host Name",
            "Enter the display name for the Master Guardian / Host:",
            currentName != null && !currentName.isEmpty() ? currentName : RegistryManager.DEFAULT_CIRCLE_HOST_NAME,
            newName -> {
                if (newName != null) {
                    String clean = newName.trim();
                    if (!clean.isEmpty()) {
                        RegistryManager.setCircleHostName(this, clean);
                        settingsViewModel.setDynamicConfig("circle_host_name", clean, "Primary Circle Host Name", 0L);
                        if (tvCircleHostNameVal != null) {
                            tvCircleHostNameVal.setText("Host Name: " + clean + " (Circle Authority Anchor)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Host Name Updated", "Circle Host display name set to: " + clean, false, 3000, null, null);
                    } else {
                        UiArchitect.showSlideNotificationBanner(this, "Invalid Host Name", "Name cannot be empty.", true, 3000, null, null);
                    }
                }
            }
        );
    }

    // [Variables] currentGroup, clean, newGroup | [Constants] None | [Dependencies] RegistryManager, UiArchitect, DatabaseHelper | [Integration Points] SettingsActivity, DevicePresentationResolver, GroupMemberTable
    private void showActiveCircleGroupDialog() {
        String currentGroup = RegistryManager.getActiveGroup(this);
        if (currentGroup == null || currentGroup.isEmpty() || currentGroup.equals("DEFAULT_GROUP")) {
            currentGroup = RegistryManager.getEffectiveActiveGroup(this);
        }
        UiArchitect.showInputPromptDialog(this,
            "Primary Circle Group Partition",
            "Enter the shared group partition (e.g. GRP_2T929153):",
            currentGroup,
            newGroup -> {
                if (newGroup != null) {
                    String clean = newGroup.trim().toUpperCase();
                    if (!clean.isEmpty()) {
                        RegistryManager.setActiveGroup(this, clean);
                        RegistryManager.setDeviceCorrespondingGroup(this, clean);
                        settingsViewModel.setDynamicConfig("active_group", clean, "Active circle/group partition", 0L);
                        if (tvActiveCircleGroupVal != null) {
                            tvActiveCircleGroupVal.setText("Active Circle: " + clean + " (Shared SSOT Group)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Circle Group Updated", "Node assigned to group: " + clean, false, 3000, null, null);
                    } else {
                        UiArchitect.showSlideNotificationBanner(this, "Invalid Group", "Group partition cannot be empty.", true, 3000, null, null);
                    }
                }
            }
        );
    }

    // [Variables] currentTimeout, parsed, clamped, newVal | [Constants] "rtdb_ref_join_timeout_sec" | [Dependencies] DatabaseHelper, UiArchitect | [Integration Points] SettingsActivity, FamilyFriendsViewModel, GroupViewModel
    private void showRefJoinTimeoutDialog() {
        long currentTimeout = settingsViewModel.getDynamicConfigLong("rtdb_ref_join_timeout_sec", 4L);
        UiArchitect.showInputPromptDialog(this,
            "RTDB Reference-Join Timeout (Seconds)",
            "Enter timeout in seconds (1 to 15) for resolving device_ref profile & telemetry joins:",
            String.valueOf(currentTimeout),
            newVal -> {
                if (newVal != null) {
                    try {
                        long parsed = Long.parseLong(newVal.trim());
                        long clamped = Math.max(1L, Math.min(15L, parsed));
                        settingsViewModel.setDynamicConfig("rtdb_ref_join_timeout_sec", String.valueOf(clamped), "RTDB device_ref join timeout (sec)", 0L);
                        UiArchitect.showSlideNotificationBanner(this, "Timeout Updated", "RTDB reference-join timeout set to " + clamped + "s", false, 3000, null, null);
                    } catch (NumberFormatException e) {
                        UiArchitect.showSlideNotificationBanner(this, "Invalid Value", "Please enter a valid number between 1 and 15.", true, 3000, null, null);
                    }
                }
            }
        );
    }

    // [Variables] currentRole, roles, selectedIdx, cleanRole | [Constants] None | [Dependencies] RegistryManager, UiArchitect, DatabaseHelper | [Integration Points] SettingsActivity, DevicePresentationResolver, GroupMemberTable
    private void showLocalDeviceRoleDialog() {
        String currentRole = RegistryManager.getRoleFamily(this, "Master Guardian");
        String[] roles = {"Master Guardian", "Co-Guardian", "Member", "Child", "Spouse", "Friend"};
        int selectedIdx = -1;
        for (int i = 0; i < roles.length; i++) {
            if (roles[i].equalsIgnoreCase(currentRole)) {
                selectedIdx = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("👑 Local Device Role in Circle")
            .setSingleChoiceItems(roles, selectedIdx, (dialog, which) -> {
                dialog.dismiss();
                if (which >= 0 && which < roles.length) {
                    String chosenRole = roles[which];
                    boolean isFriendRole = com.jdroidx.jfindme.engine.security.PrivacyEngine.isFriendOrRestrictedRole(chosenRole);
                    RegistryManager.setRoleFamily(this, isFriendRole ? "None" : chosenRole);
                    RegistryManager.setRoleFriend(this, isFriendRole ? chosenRole : "None");
                    String selfAgent = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(this);
                    settingsViewModel.updateSelfRoleEntity(selfAgent, chosenRole);
                    if (tvLocalDeviceRoleVal != null) {
                        tvLocalDeviceRoleVal.setText("Assigned Role: " + chosenRole + " (Social Authority Tier)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Device Role Updated", "Assigned circle role: " + chosenRole, false, 3000, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    // [Variables] current, updated | [Constants] None | [Dependencies] RegistryManager, UiArchitect | [Integration Points] FirebaseComm, SettingsActivity
    private void toggleUnifiedDeviceIdSync() {
        boolean current = RegistryManager.isUnifiedDeviceIdSyncEnabled(this);
        boolean updated = !current;
        RegistryManager.setUnifiedDeviceIdSyncEnabled(this, updated);
        if (tvUnifiedDeviceIdSyncVal != null) {
            tvUnifiedDeviceIdSyncVal.setText(updated
                ? "Status: ACTIVE (Canonical single-path egress, zero HW_ duplication)"
                : "Status: DUAL-PATH (Legacy mirror enabled: writes to both canonical & HW_)");
        }
        UiArchitect.showSlideNotificationBanner(this,
            "RTDB Sync Mode Updated",
            updated ? "Unified DeviceID SSOT mode active (zero duplicate writes)." : "Legacy dual-path sync active.",
            false, 3000, null, null);
    }

    private void showGuardianMasterPinDialog() {
        String currentPin = RegistryManager.getGuardianPin(this);
        boolean hasPin = currentPin != null && !currentPin.trim().isEmpty();
        if (hasPin) {
            com.jdroidx.jfindme.ui.base.SecurityDialogManager.showMasterPinPrompt(
                this,
                "Verify Current Guardian PIN",
                isAuthorized -> {
                    if (isAuthorized) {
                        openGuardianPinInputDialog(true);
                    }
                }
            );
        } else {
            openGuardianPinInputDialog(false);
        }
    }

    private void openGuardianPinInputDialog(boolean hasExistingPin) {
        String prompt = hasExistingPin
            ? "Enter NEW Master Guardian PIN (4 to 6 numeric digits). Required to pause tracking or toggle Child Mode:"
            : "Establish new Master Guardian PIN (4 to 6 numeric digits). Protects device from unauthorized location shutdown:";

        UiArchitect.showInputPromptDialog(this,
            "Guardian Master Security PIN",
            prompt,
            "",
            newPin -> {
                String clean = newPin != null ? newPin.trim() : "";
                if (clean.length() >= 4 && clean.length() <= 6 && clean.matches("^[0-9]+$")) {
                    RegistryManager.setGuardianPin(this, clean);
                    if (tvGuardianPinVal != null) {
                        tvGuardianPinVal.setText("●●●● (PIN Configured & Active)");
                    }
                    onPreferenceUpdated(null);
                    UiArchitect.showSlideNotificationBanner(this, "Guardian PIN Updated", "Master Guardian PIN saved successfully.", false, 3000, null, null);
                } else {
                    UiArchitect.showSlideNotificationBanner(this, "Invalid PIN", "PIN must be 4 to 6 numeric digits.", true, 3000, null, null);
                }
            }
        );
    }

    private void showLocationPauseDurationDialog() {
        int current = RegistryManager.getLocationPauseDurationMin(this);
        int[] values = {15, 30, 60, 120};
        String customLabel = "✏️ Custom Duration (" + current + " Min)...";
        String[] options = {
            "15 Minutes (Brief Standby)",
            "30 Minutes (Standard / Recommended)",
            "60 Minutes (1 Hour Exemption)",
            "120 Minutes (2 Hours Extended)",
            customLabel
        };
        int selectedIdx = options.length - 1;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                selectedIdx = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("⏱️ Location Pause Duration (Approval Window)")
            .setSingleChoiceItems(options, selectedIdx, (dialog, which) -> {
                dialog.dismiss();
                if (which == options.length - 1) {
                    showCustomNumericInputDialog("⏱️ Custom Location Pause Window", "Minutes (5 - 1440)", 5, 1440, current, "Min", chosen -> {
                        RegistryManager.setLocationPauseDurationMin(this, chosen);
                        if (tvPauseDurationVal != null) {
                            tvPauseDurationVal.setText("Window: " + chosen + " Min (Standby pause duration before auto-resume)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Pause Window Updated", "Guardian approval window set to " + chosen + " minutes.", false, 2500, null, null);
                    });
                } else {
                    int chosen = values[which];
                    RegistryManager.setLocationPauseDurationMin(this, chosen);
                    if (tvPauseDurationVal != null) {
                        tvPauseDurationVal.setText("Window: " + chosen + " Min (Standby pause duration before auto-resume)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Pause Window Updated", "Guardian approval window set to " + chosen + " minutes.", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showMotionDutyCyclesDialog() {
        String[] options = {
            "⚡ Ultra Aggressive (Still: 60s, Vehicle: 5s, Walk: 10s)",
            "🚗 Balanced Road Standard (Still: 300s, Vehicle: 10s, Walk: 20s - Recommended)",
            "🔋 Maximum Battery Eco (Still: 600s, Vehicle: 15s, Walk: 30s)",
            "🛡️ Custom Dynamic Setup (Configure Still, Vehicle, Walking...)"
        };
        long[][] values = {
            {60000L, 5000L, 10000L},
            {300000L, 10000L, 20000L},
            {600000L, 15000L, 30000L},
            {180000L, 10000L, 15000L}
        };

        long currStill = RegistryManager.getMotionStillIntervalMs(this);
        int selected = 1;
        for (int i = 0; i < values.length; i++) {
            if (values[i][0] == currStill) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("🏃 Motion & Battery Duty Cycles")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                dialog.dismiss();
                if (which == 3) {
                    showCustomMotionDutyDialog();
                } else {
                    long[] chosen = values[which];
                    RegistryManager.setMotionStillIntervalMs(this, chosen[0]);
                    RegistryManager.setMotionVehicleIntervalMs(this, chosen[1]);
                    RegistryManager.setMotionWalkingIntervalMs(this, chosen[2]);
                    if (tvMotionDutyVal != null) {
                        tvMotionDutyVal.setText("Still: " + (chosen[0] / 1000) + "s | Car: " + (chosen[1] / 1000) + "s | Walk: " + (chosen[2] / 1000) + "s");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Duty Cycles Saved", "Still: " + (chosen[0] / 1000) + "s, Car: " + (chosen[1] / 1000) + "s, Walk: " + (chosen[2] / 1000) + "s", false, 3000, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showCustomMotionDutyDialog() {
        long currStill = RegistryManager.getMotionStillIntervalMs(this) / 1000L;
        long currVeh = RegistryManager.getMotionVehicleIntervalMs(this) / 1000L;
        long currWalk = RegistryManager.getMotionWalkingIntervalMs(this) / 1000L;

        showCustomNumericInputDialog("🛑 Still Motion Interval", "Seconds (30 - 3600)", 30, 3600, (int) currStill, "s", stillSec -> {
            showCustomNumericInputDialog("🚗 Vehicle Motion Interval", "Seconds (3 - 120)", 3, 120, (int) currVeh, "s", vehSec -> {
                showCustomNumericInputDialog("🚶 Walking Motion Interval", "Seconds (5 - 300)", 5, 300, (int) currWalk, "s", walkSec -> {
                    RegistryManager.setMotionStillIntervalMs(this, stillSec * 1000L);
                    RegistryManager.setMotionVehicleIntervalMs(this, vehSec * 1000L);
                    RegistryManager.setMotionWalkingIntervalMs(this, walkSec * 1000L);
                    if (tvMotionDutyVal != null) {
                        tvMotionDutyVal.setText("Still: " + stillSec + "s | Car: " + vehSec + "s | Walk: " + walkSec + "s");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Duty Cycles Saved", "Still: " + stillSec + "s, Car: " + vehSec + "s, Walk: " + walkSec + "s", false, 3000, null, null);
                });
            });
        });
    }

    private void showRoadSmoothingSensitivityDialog() {
        String[] options = {
            "🛣️ High Responsiveness (EMA: 0.50, Noise: 15.0 - City Corners)",
            "⚖️ Balanced Road Alignment (EMA: 0.35, Noise: 25.0 - Default)",
            "🌊 Ultra Smooth Glide (EMA: 0.20, Noise: 40.0 - Highway/Zenly Standard)",
            "🛡️ High Jitter Rejection (EMA: 0.15, Noise: 60.0 - Dense Skyscrapers)"
        };
        float[][] values = {
            {0.50f, 15.0f},
            {0.35f, 25.0f},
            {0.20f, 40.0f},
            {0.15f, 60.0f}
        };

        float currEma = RegistryManager.getHeadingEmaFactor(this);
        int selected = 1;
        for (int i = 0; i < values.length; i++) {
            if (Math.abs(values[i][0] - currEma) < 0.05f) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("🛣️ Road Smoothing & Kalman Sensitivity")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                float[] chosen = values[which];
                RegistryManager.setHeadingEmaFactor(this, chosen[0]);
                RegistryManager.setKalmanMeasurementNoise(this, chosen[1]);
                if (tvRoadSmoothingVal != null) {
                    tvRoadSmoothingVal.setText("Heading EMA: " + chosen[0] + " | Measurement Noise R: " + (int) chosen[1]);
                }
                UiArchitect.showSlideNotificationBanner(this, "Sensitivity Updated", "Heading EMA: " + chosen[0] + ", Noise R: " + chosen[1], false, 3000, null, null);
                dialog.dismiss();
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showRadarProximityRadiusDialog() {
        int current = RegistryManager.getRadarProximityRadiusMeters(this);
        int[] values = {50, 100, 200, 500};
        String customLabel = "✏️ Custom Radius (" + current + "m)...";
        String[] options = {
            "50m (Immediate Perimeter)",
            "100m (Standard Radar — Default)",
            "200m (Extended Proximity)",
            "500m (Wide Area Radar)",
            customLabel
        };
        int selected = options.length - 1;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("📡 Radar Proximity Radius")
            .setMessage("Sets the proximity distance threshold (in meters). Devices beyond this radius are highlighted in sky blue in the Tactical Radar scanner.")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                dialog.dismiss();
                if (which == options.length - 1) {
                    showCustomNumericInputDialog("📡 Custom Radar Radius", "Meters (10 - 5000)", 10, 5000, current, "m", chosen -> {
                        RegistryManager.setRadarProximityRadiusMeters(this, chosen);
                        if (tvRadarRadiusVal != null) {
                            tvRadarRadiusVal.setText("Radar Proximity Radius: " + chosen + "m (Sky blue highlight threshold)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Radar Radius Updated", "Radar highlights external nodes at " + chosen + "m", false, 2500, null, null);
                    });
                } else {
                    int chosen = values[which];
                    RegistryManager.setRadarProximityRadiusMeters(this, chosen);
                    if (tvRadarRadiusVal != null) {
                        tvRadarRadiusVal.setText("Radar Proximity Radius: " + chosen + "m (Sky blue highlight threshold)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Radar Radius Updated", "Radar highlights external nodes at " + chosen + "m", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showRemoteLocateTimeoutDialog() {
        long currentMs = RegistryManager.getRemoteLocateTimeoutMs(this);
        int currentSec = (int) (currentMs / 1000);
        int[] values = {10, 15, 20, 30, 45, 60};
        String customLabel = "✏️ Custom Timeout (" + currentSec + "s)...";
        String[] options = {
            "10s (High Speed / Active Networks)",
            "15s (Aggressive Handshake)",
            "20s (Standard / Balanced — Recommended)",
            "30s (Extended Satellite Acquisition)",
            "45s (Deep Sleep / Power Saver Devices)",
            "60s (Maximum Forensic Window)",
            customLabel
        };
        int selected = options.length - 1;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == currentSec) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("🛰️ Remote Locate Timeout")
            .setMessage("Sets the duration (in seconds) the application waits for a remote target device to wake its GNSS co-processor and return a fresh GPS fix before falling back to cached telemetry.")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                dialog.dismiss();
                if (which == options.length - 1) {
                    showCustomNumericInputDialog("🛰️ Custom Remote Locate Timeout", "Seconds (5 - 120)", 5, 120, currentSec, "s", chosen -> {
                        RegistryManager.setRemoteLocateTimeoutMs(this, chosen * 1000L);
                        if (tvRemoteLocateTimeoutVal != null) {
                            tvRemoteLocateTimeoutVal.setText("Remote Locate Timeout: " + chosen + "s (Maximum GNSS response window)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Locate Timeout Updated", "Remote GPS handshake deadline set to " + chosen + "s", false, 2500, null, null);
                    });
                } else {
                    int chosen = values[which];
                    RegistryManager.setRemoteLocateTimeoutMs(this, chosen * 1000L);
                    if (tvRemoteLocateTimeoutVal != null) {
                        tvRemoteLocateTimeoutVal.setText("Remote Locate Timeout: " + chosen + "s (Maximum GNSS response window)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Locate Timeout Updated", "Remote GPS handshake deadline set to " + chosen + "s", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    // [Variables] current, values, customLabel, options, selected, chosen | [Constants] DEFAULT_DISTANT_METERS = 50 | [Dependencies] RegistryManager, AlertDialog, UiArchitect | [Integration Points] MapActivity, SettingsActivity
    private void showDistantDeviceThresholdDialog() {
        int current = RegistryManager.getDistantDeviceThresholdMeters(this);
        int[] values = {25, 50, 100, 200, 500, 1000};
        String customLabel = "✏️ Custom Distance (" + current + "m)...";
        String[] options = {
            "25m (Immediate Vicinity)",
            "50m (Standard Proximity — Default)",
            "100m (Close Proximity — Tight Clustering)",
            "200m (Medium Range)",
            "500m (Wide Area — Campus / Fleet)",
            "1000m (Extended — City-Scale)",
            customLabel
        };
        int selected = options.length - 1;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("📡 Distant Device Panel Threshold")
            .setMessage("Devices farther than this distance from your location appear in the floating Distant Device Panel on the map. Closer devices show as direct map markers.")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                dialog.dismiss();
                if (which == options.length - 1) {
                    showCustomNumericInputDialog("📡 Custom Distant Device Threshold", "Meters (10 - 50000)", 10, 50000, current, "m", chosen -> {
                        RegistryManager.setDistantDeviceThresholdMeters(this, chosen);
                        if (tvDistantVal != null) {
                            tvDistantVal.setText("Panel Threshold: " + chosen + "m (Distance to float HUD panel)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Distant Threshold Updated", "Floating panel activates at " + chosen + "m distance", false, 2500, null, null);
                    });
                } else {
                    int chosen = values[which];
                    RegistryManager.setDistantDeviceThresholdMeters(this, chosen);
                    if (tvDistantVal != null) {
                        tvDistantVal.setText("Panel Threshold: " + chosen + "m (Distance to float HUD panel)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Distant Threshold Updated", "Floating panel activates at " + chosen + "m distance", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    // [Variables] current, values, options, selected, chosen | [Constants] None | [Dependencies] RegistryManager, UiArchitect, AlertDialog | [Integration Points] MapActivity Render Throttling
    private void showMapRenderThrottleDialog() {
        long current = RegistryManager.getMapRenderThrottleMs(this);
        long[] values = {100, 250, 350, 500, 1000, 2000};
        String customLabel = "✏️ Custom Window (" + current + "ms)...";
        String[] options = {
            "100ms (High Frequency — Flagship Devices)",
            "250ms (Responsive — Balanced Devices)",
            "350ms (Standard — Recommended / Default)",
            "500ms (Conservative — Battery Saver)",
            "1000ms (1 Second — Low Resource Mode)",
            "2000ms (2 Seconds — Aggressive Battery Mode)",
            customLabel
        };
        int selected = options.length - 1;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("⏱️ Map Render Throttle Window")
            .setMessage("Controls the minimum interval between map marker layout updates. Higher values reduce CPU/GPU thermal load and battery consumption on mid-range devices.")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                dialog.dismiss();
                if (which == options.length - 1) {
                    showCustomNumericInputDialog("⏱️ Custom Render Throttle", "Milliseconds (50 - 5000)", 50, 5000, (int) current, "ms", chosen -> {
                        RegistryManager.setMapRenderThrottleMs(this, (long) chosen);
                        if (tvMapThrottleVal != null) {
                            tvMapThrottleVal.setText("Render Throttle: " + chosen + "ms (Sliding window prevents marker jitter)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Throttle Window Updated", "Map renders throttled to " + chosen + "ms window", false, 2500, null, null);
                    });
                } else {
                    long chosen = values[which];
                    RegistryManager.setMapRenderThrottleMs(this, chosen);
                    if (tvMapThrottleVal != null) {
                        tvMapThrottleVal.setText("Render Throttle: " + chosen + "ms (Sliding window prevents marker jitter)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Throttle Window Updated", "Map renders throttled to " + chosen + "ms window", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    // [Variables] current, values, options, selected, chosen | [Constants] None | [Dependencies] RegistryManager, UiArchitect, AlertDialog | [Integration Points] MultiMarkerEngine Anti-Overlap Calculations
    private void showClusterSpacingDialog() {
        int current = (int) Math.round(RegistryManager.getClusterSpacingDp(this));
        int[] values = {40, 50, 64, 75, 90};
        String customLabel = "✏️ Custom Spacing (" + current + "dp)...";
        String[] options = {
            "40dp (Tight — Maximum Density)",
            "50dp (Compact — Medium Density)",
            "64dp (Standard — Recommended / Default)",
            "75dp (Relaxed — High Visibility)",
            "90dp (Wide — Maximum Separation)",
            customLabel
        };
        int selected = options.length - 1;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("📐 Anti-Overlap Cluster Spacing")
            .setMessage("Sets the physical pixel radius used to fan out overlapping avatar markers when multiple devices are co-located in the same building or safe zone.")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                dialog.dismiss();
                if (which == options.length - 1) {
                    showCustomNumericInputDialog("📐 Custom Cluster Spacing", "Density Pixels (20 - 150)", 20, 150, current, "dp", chosen -> {
                        RegistryManager.setClusterSpacingDp(this, chosen);
                        if (tvClusterSpacingVal != null) {
                            tvClusterSpacingVal.setText("Cluster Spacing: " + chosen + "dp (Minimum avatar separation distance)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Cluster Spacing Updated", "Avatar offset spacing set to " + chosen + "dp", false, 2500, null, null);
                    });
                } else {
                    int chosen = values[which];
                    RegistryManager.setClusterSpacingDp(this, chosen);
                    if (tvClusterSpacingVal != null) {
                        tvClusterSpacingVal.setText("Cluster Spacing: " + chosen + "dp (Minimum avatar separation distance)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Cluster Spacing Updated", "Avatar offset spacing set to " + chosen + "dp", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showDefaultRadiusDialog() {
        int current = RegistryManager.getDefaultSafeZoneRadiusMeters(this);
        int[] values = {50, 100, 150, 250, 500, 1000};
        String customLabel = "✏️ Custom Radius (" + current + "m)...";
        String[] options = {
            "50m (Micro-Perimeter — Residence / House)",
            "100m (Standard — Recommended / Default)",
            "150m (Neighborhood / Small Park)",
            "250m (School / Corporate Campus)",
            "500m (Industrial Zone / Facility)",
            "1000m (City District / Transit Hub)",
            customLabel
        };
        int selected = options.length - 1;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("🎯 Default Safe Zone Radius")
            .setMessage("Sets the baseline perimeter radius (in meters) automatically assigned when creating new safe zones or missions.")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                dialog.dismiss();
                if (which == options.length - 1) {
                    showCustomNumericInputDialog("🎯 Custom Safe Zone Radius", "Meters (10 - 5000)", 10, 5000, current, "m", chosen -> {
                        RegistryManager.setDefaultSafeZoneRadiusMeters(this, chosen);
                        if (tvRadiusVal != null) {
                            tvRadiusVal.setText("Default Radius: " + chosen + "m (Base safe zone perimeter)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Default Radius Updated", "New safe zones default to " + chosen + "m", false, 2500, null, null);
                    });
                } else {
                    int chosen = values[which];
                    RegistryManager.setDefaultSafeZoneRadiusMeters(this, chosen);
                    if (tvRadiusVal != null) {
                        tvRadiusVal.setText("Default Radius: " + chosen + "m (Base safe zone perimeter)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Default Radius Updated", "New safe zones default to " + chosen + "m", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showGeocodeCacheCapDialog() {
        int currentCap = RegistryManager.getMaxGeocodeCacheSize(this);
        String[] options = {
            "⚡ 1,000 Entries (Ultra Compact • Low Memory)",
            "⚡ 2,500 Entries (Balanced Efficiency)",
            "🛡️ 5,000 Entries (Standard Recommended)",
            "📅 10,000 Entries (High Density Cache)",
            "📅 20,000 Entries (Maximum Cache Capacity)"
        };
        int selected = -1;
        if (currentCap == 1000) selected = 0;
        else if (currentCap == 2500) selected = 1;
        else if (currentCap == 5000) selected = 2;
        else if (currentCap == 10000) selected = 3;
        else if (currentCap == 20000) selected = 4;

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("🌐 Geocode Cache Capacity")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                int[] capsArr = {1000, 2500, 5000, 10000, 20000};
                int chosen = capsArr[which];
                RegistryManager.setMaxGeocodeCacheSize(this, chosen);
                onPreferenceUpdated("pref_max_geocode_cache_size");
                onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER);
                UiArchitect.showSlideNotificationBanner(this, "Cache Cap Updated", "Reverse geocode cache limit set to " + chosen + " entries.", false, 2500, null, null);
                dialog.dismiss();
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    // [Variables]: actions, dialog, which
    // [Constants]: Dialog action labels
    // [Dependencies]: RegistryManager, AlertDialog
    // [Integration Points]: DatabaseHelper.setDynamicConfig, SettingsActivity Card 7
    private void showDatabaseEngineTtlDialog() {
        String[] actions = {
            "⏳ Sync Queue TTL (Current: " + RegistryManager.getSyncQueueTtlHours(this) + "h)",
            "📋 Diagnostic SysLog TTL (Current: " + RegistryManager.getSysLogTtlHours(this) + "h)",
            "📡 P2P Mesh Packets TTL (Current: " + RegistryManager.getP2pMeshTtlHours(this) + "h)",
            "✉️ Pairing Invitations TTL (Current: " + RegistryManager.getInvitationTtlDays(this) + "d)",
            "🐕 Watchdog Resurrection TTL (Current: " + RegistryManager.getWatchdogLogTtlDays(this) + "d)",
            "🚨 Alert & Distress Ledger TTL (Current: " + RegistryManager.getAlertHistoryTtlDays(this) + "d)",
            "📄 Default Explorer Page Limit (Current: " + RegistryManager.getDefaultPageLimit(this) + " rows)"
        };

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("⚙️ Database Engine TTL & Query Limits")
            .setItems(actions, (dialog, which) -> {
                dialog.dismiss();
                switch (which) {
                    case 0: showSyncQueueTtlDialog(); break;
                    case 1: showSysLogTtlDialog(); break;
                    case 2: showP2pMeshTtlDialog(); break;
                    case 3: showInvitationTtlDialog(); break;
                    case 4: showWatchdogTtlDialog(); break;
                    case 5: showAlertHistoryTtlDialog(); break;
                    case 6: showDefaultPageLimitDialog(); break;
                }
            })
            .setNegativeButton("CLOSE", null)
            );
    }

    private void updateDatabaseEngineTtlSubtitle() {
        if (tvDatabaseEngineTtlVal != null) {
            String ttlSub = "Sync Queue: " + RegistryManager.getSyncQueueTtlHours(this) + "h • Logs: " + RegistryManager.getSysLogTtlHours(this) + "h • Page Limit: " + RegistryManager.getDefaultPageLimit(this);
            tvDatabaseEngineTtlVal.setText(ttlSub);
        }
        onPreferenceUpdated("pref_db_engine_ttls");
        onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER);
    }

    private void updateSparkPlanQuotaSubtitle() {
        if (tvSparkPlanQuotaVal != null) {
            String currentTier = RegistryManager.getFirebasePlanTier(this);
            int dailyMb = RegistryManager.getSparkDailyDownloadMb(this);
            int monthlyGb = RegistryManager.getSparkMonthlyDownloadGb(this);
            String resetIst = RegistryManager.getSparkDailyResetTimeIst(this);
            tvSparkPlanQuotaVal.setText("Plan: " + currentTier + " • Daily Cap: " + dailyMb + " MB (Resets ~" + resetIst + ") • Monthly Cap: " + monthlyGb + " GB");
        }
        if (settingsModel != null) {
            settingsModel.setFirebasePlanTier(RegistryManager.getFirebasePlanTier(this));
            settingsModel.setSparkDailyDownloadMb(RegistryManager.getSparkDailyDownloadMb(this));
            settingsModel.setSparkMonthlyDownloadGb(RegistryManager.getSparkMonthlyDownloadGb(this));
        }
        onPreferenceUpdated("pref_firebase_plan_tier");
        onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER);
    }

    private void showSyncQueueTtlDialog() {
        int current = RegistryManager.getSyncQueueTtlHours(this);
        String[] options = {"⚡ 12 Hours", "⚡ 24 Hours (1 Day)", "🛡️ 48 Hours (2 Days • Default)", "📅 72 Hours (3 Days)", "📅 168 Hours (7 Days)"};
        int[] vals = {12, 24, 48, 72, 168};
        int selected = -1;
        for (int i = 0; i < vals.length; i++) if (vals[i] == current) { selected = i; break; }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("⏳ Sync Queue Retention TTL")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                int chosen = vals[which];
                RegistryManager.setSyncQueueTtlHours(this, chosen);
                updateDatabaseEngineTtlSubtitle();
                UiArchitect.showSlideNotificationBanner(this, "Sync TTL Updated", "Pending sync queue retention set to " + chosen + " hours.", false, 2500, null, null);
                dialog.dismiss();
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showSysLogTtlDialog() {
        int current = RegistryManager.getSysLogTtlHours(this);
        String[] options = {"⚡ 12 Hours", "⚡ 24 Hours (1 Day)", "🛡️ 48 Hours (2 Days • Default)", "📅 72 Hours (3 Days)", "📅 168 Hours (7 Days)"};
        int[] vals = {12, 24, 48, 72, 168};
        int selected = -1;
        for (int i = 0; i < vals.length; i++) if (vals[i] == current) { selected = i; break; }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("📋 System Diagnostic Log TTL")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                int chosen = vals[which];
                RegistryManager.setSysLogTtlHours(this, chosen);
                updateDatabaseEngineTtlSubtitle();
                UiArchitect.showSlideNotificationBanner(this, "SysLog TTL Updated", "Diagnostic system log TTL set to " + chosen + " hours.", false, 2500, null, null);
                dialog.dismiss();
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showP2pMeshTtlDialog() {
        int current = RegistryManager.getP2pMeshTtlHours(this);
        String[] options = {"⚡ 6 Hours", "⚡ 12 Hours", "🛡️ 24 Hours (1 Day • Default)", "📅 48 Hours (2 Days)"};
        int[] vals = {6, 12, 24, 48};
        int selected = -1;
        for (int i = 0; i < vals.length; i++) if (vals[i] == current) { selected = i; break; }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("📡 P2P Mesh Packets TTL")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                int chosen = vals[which];
                RegistryManager.setP2pMeshTtlHours(this, chosen);
                updateDatabaseEngineTtlSubtitle();
                UiArchitect.showSlideNotificationBanner(this, "Mesh TTL Updated", "P2P mesh packet retention set to " + chosen + " hours.", false, 2500, null, null);
                dialog.dismiss();
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showInvitationTtlDialog() {
        int current = RegistryManager.getInvitationTtlDays(this);
        String[] options = {"⚡ 1 Day", "⚡ 3 Days", "🛡️ 7 Days (1 Week • Default)", "📅 14 Days (2 Weeks)", "📅 30 Days (1 Month)"};
        int[] vals = {1, 3, 7, 14, 30};
        int selected = -1;
        for (int i = 0; i < vals.length; i++) if (vals[i] == current) { selected = i; break; }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("✉️ Pairing Invitation TTL")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                int chosen = vals[which];
                RegistryManager.setInvitationTtlDays(this, chosen);
                updateDatabaseEngineTtlSubtitle();
                UiArchitect.showSlideNotificationBanner(this, "Invitation TTL Updated", "Pairing invitation expiry set to " + chosen + " days.", false, 2500, null, null);
                dialog.dismiss();
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showWatchdogTtlDialog() {
        int current = RegistryManager.getWatchdogLogTtlDays(this);
        String[] options = {"⚡ 1 Day", "⚡ 3 Days", "🛡️ 7 Days (1 Week • Default)", "📅 14 Days (2 Weeks)", "📅 30 Days (1 Month)"};
        int[] vals = {1, 3, 7, 14, 30};
        int selected = -1;
        for (int i = 0; i < vals.length; i++) if (vals[i] == current) { selected = i; break; }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("🐕 Watchdog Resurrection TTL")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                int chosen = vals[which];
                RegistryManager.setWatchdogLogTtlDays(this, chosen);
                updateDatabaseEngineTtlSubtitle();
                UiArchitect.showSlideNotificationBanner(this, "Watchdog TTL Updated", "Daemon resurrection log TTL set to " + chosen + " days.", false, 2500, null, null);
                dialog.dismiss();
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showAlertHistoryTtlDialog() {
        int current = RegistryManager.getAlertHistoryTtlDays(this);
        String[] options = {"⚡ 7 Days (1 Week)", "⚡ 14 Days (2 Weeks)", "🛡️ 30 Days (1 Month • Default)", "📅 60 Days (2 Months)", "📅 90 Days (3 Months)"};
        int[] vals = {7, 14, 30, 60, 90};
        int selected = -1;
        for (int i = 0; i < vals.length; i++) if (vals[i] == current) { selected = i; break; }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("🚨 Alert & Distress Ledger TTL")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                int chosen = vals[which];
                RegistryManager.setAlertHistoryTtlDays(this, chosen);
                updateDatabaseEngineTtlSubtitle();
                UiArchitect.showSlideNotificationBanner(this, "Alert TTL Updated", "Alert history ledger TTL set to " + chosen + " days.", false, 2500, null, null);
                dialog.dismiss();
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showDefaultPageLimitDialog() {
        int current = RegistryManager.getDefaultPageLimit(this);
        String[] options = {"⚡ 25 Rows (Fastest)", "🛡️ 50 Rows (Balanced • Default)", "📅 100 Rows (Extended View)", "📅 200 Rows (Full Matrix)"};
        int[] vals = {25, 50, 100, 200};
        int selected = -1;
        for (int i = 0; i < vals.length; i++) if (vals[i] == current) { selected = i; break; }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("📄 Default Explorer Page Limit")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                int chosen = vals[which];
                RegistryManager.setDefaultPageLimit(this, chosen);
                updateDatabaseEngineTtlSubtitle();
                UiArchitect.showSlideNotificationBanner(this, "Page Limit Updated", "Vault & Explorer default limit set to " + chosen + " rows.", false, 2500, null, null);
                dialog.dismiss();
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    // [Variables]: current, options, vals, selected, chosen
    // [Constants]: Dialog labels
    // [Dependencies]: RegistryManager, UiArchitect, AlertDialog
    // [Integration Points]: TrackingService dead-reckoning threshold SSOT
    private void showDeadReckoningRadiusDialog() {
        float current = RegistryManager.getDeadReckoningRadiusMeters(this);
        String customLabel = "✏️ Custom Radius (" + (int)current + "m)...";
        String[] options = {
            "⚡ 5 Meters (Ultra Sensitive • High Battery/Data)",
            "⚡ 10 Meters (City Walking • Moderate Tolerance)",
            "🛡️ 15 Meters (Default Recommended • 97% Bandwidth Cut)",
            "📅 25 Meters (Suburban Road Filter • High Tolerance)",
            "📅 50 Meters (Macro Station Gate • Minimalist Data)",
            customLabel
        };
        float[] vals = {5.0f, 10.0f, 15.0f, 25.0f, 50.0f};
        int selected = options.length - 1;
        for (int i = 0; i < vals.length; i++) {
            if (Math.abs(vals[i] - current) < 0.1f) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("🛡️ Spatial Dead-Reckoning Noise Gate")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                dialog.dismiss();
                if (which == options.length - 1) {
                    showCustomNumericInputDialog("🛡️ Custom Dead-Reckoning Radius", "Meters (1 - 200)", 1, 200, (int)current, "m", chosen -> {
                        RegistryManager.setDeadReckoningRadiusMeters(this, (float) chosen);
                        if (settingsModel != null) settingsModel.setDeadReckoningRadiusMeters((float) chosen);
                        if (tvDeadReckoningVal != null) {
                            tvDeadReckoningVal.setText("Noise Gate: " + chosen + "m • Suppresses Stationary GPS (97% Data Saving)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Dead-Reckoning Updated", "Noise gate set to " + chosen + "m. Stationary GPS uploads suppressed.", false, 2500, null, null);
                    });
                } else {
                    float chosen = vals[which];
                    RegistryManager.setDeadReckoningRadiusMeters(this, chosen);
                    if (settingsModel != null) settingsModel.setDeadReckoningRadiusMeters(chosen);
                    if (tvDeadReckoningVal != null) {
                        tvDeadReckoningVal.setText("Noise Gate: " + (int)chosen + "m • Suppresses Stationary GPS (97% Data Saving)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Dead-Reckoning Updated", "Noise gate set to " + (int)chosen + "m. Stationary GPS uploads suppressed.", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    // [Variables]: current, options, vals, selected, chosen
    // [Constants]: Dialog labels
    // [Dependencies]: RegistryManager, UiArchitect, AlertDialog
    // [Integration Points]: TrackingService presence pulse keep-alive SSOT
    private void showPresencePulseIntervalDialog() {
        long current = RegistryManager.getPresencePulseIntervalMs(this);
        String customLabel = "✏️ Custom Cadence (" + (current / 1000) + "s)...";
        String[] options = {
            "⚡ 60 Seconds (1 Minute • Real-Time Dynamic Active)",
            "⚡ 120 Seconds (2 Minutes • Fast Mesh Heartbeat)",
            "🛡️ 180 Seconds (3 Minutes • Default Recommended)",
            "📅 300 Seconds (5 Minutes • Ultra Lean Bandwidth)",
            "📅 600 Seconds (10 Minutes • Minimalist Standby)",
            customLabel
        };
        long[] vals = {60_000L, 120_000L, 180_000L, 300_000L, 600_000L};
        int selected = options.length - 1;
        for (int i = 0; i < vals.length; i++) {
            if (vals[i] == current) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("💓 Presence Pulse Heartbeat Interval")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                dialog.dismiss();
                if (which == options.length - 1) {
                    showCustomNumericInputDialog("💓 Custom Presence Pulse Interval", "Seconds (30 - 1800)", 30, 1800, (int)(current / 1000), "s", chosen -> {
                        long chosenMs = chosen * 1000L;
                        RegistryManager.setPresencePulseIntervalMs(this, chosenMs);
                        if (settingsModel != null) settingsModel.setPresencePulseIntervalMs(chosenMs);
                        if (tvPresencePulseVal != null) {
                            tvPresencePulseVal.setText("Cadence: " + chosen + "s • 28-Byte Presence Pulse (Keeps Server Online)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Presence Pulse Updated", "Stationary heartbeat interval set to " + chosen + " seconds.", false, 2500, null, null);
                    });
                } else {
                    long chosen = vals[which];
                    RegistryManager.setPresencePulseIntervalMs(this, chosen);
                    if (settingsModel != null) settingsModel.setPresencePulseIntervalMs(chosen);
                    if (tvPresencePulseVal != null) {
                        tvPresencePulseVal.setText("Cadence: " + (chosen / 1000) + "s • 28-Byte Presence Pulse (Keeps Server Online)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Presence Pulse Updated", "Stationary heartbeat interval set to " + (chosen / 1000) + " seconds.", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    // [Variables]: agentId, newGroup | [Constants]: None | [Dependencies]: FirebaseAuth, RegistryManager, FirebaseComm | [Integration Points]: Real-Time RTDB Device Group Sync
    private void syncDeviceGroupToCloud(String newGroup) {
        try {
            String agentId = RegistryManager.getAgentId(this);
            if (agentId == null || agentId.isEmpty()) {
                if (FirebaseAuth.getInstance().getCurrentUser() != null) {
                    agentId = FirebaseAuth.getInstance().getCurrentUser().getUid();
                }
            }
            if (agentId != null && !agentId.isEmpty()) {
                FirebaseComm.INSTANCE.updateDeviceGroup(agentId, newGroup, success -> {
                    if (success != null && success) {
                        SystemLogger.i("SettingsActivity", "Device group partition '" + newGroup + "' synchronized to Firebase cloud mesh.");
                    }
                    return kotlin.Unit.INSTANCE;
                });
            }
        } catch (Exception e) {
            SystemLogger.e("SettingsActivity", "Cloud group sync error: " + e.getMessage());
        }
    }

    // [Variables] intervalSec: long, mode: String, warning: String | [Constants] None | [Dependencies] tvPingIntervalVal, settingsModel, settingsController | [Integration Points] OOPS Two-Way Binding
    private void updatePingCadenceSubtitle(long intervalSec, String mode) {
        if (tvPingIntervalVal != null) {
            String warning = intervalSec < 30 ? " ⚠️ HIGH BATTERY DRAIN" : "";
            tvPingIntervalVal.setText("Active Cadence: " + intervalSec + "s" + warning + " | " + mode);
        }
        if (settingsModel != null) {
            settingsModel.setPingIntervalSec((int) intervalSec);
        }
    }
    // [Variables] currentStage, stageValues, stageNames, selected, chosen | [Constants] UiArchitect.STAGES | [Dependencies] RegistryManager, UiArchitect, AlertDialog | [Integration Points] UiScalingMatrixTable & MobileSizeMatrixTable
    private void showStageOverrideDialog() {
        int currentStage = RegistryManager.getStageOverride(this);
        int[] stageValues = {-1, 0, 1, 2, 3, 4};
        String[] stageNames = {
            "AUTO (Responsive Dynamic Width Detection)",
            "Liberal (≥480dp · Ultra Spacing)",
            "Standard (400–479dp · Balanced Default)",
            "Compact (360–399dp · High Density)",
            "Slim (320–359dp · Compact View)",
            "Ultra Slim (<320dp · Maximum Space)"
        };
        int selected = 0;
        for (int i = 0; i < stageValues.length; i++) {
            if (stageValues[i] == currentStage) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("📐 Universal UI Stage / Density")
            .setSingleChoiceItems(stageNames, selected, (dialog, which) -> {
                dialog.dismiss();
                int chosen = stageValues[which];
                RegistryManager.setStageOverride(this, chosen);
                onPreferenceUpdated(RegistryManager.KEY_STAGE_OVERRIDE);
                onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_MAP_AESTHETICS);
                UiArchitect.showSlideNotificationBanner(this, "UI Stage Updated", "System density set to: " + stageNames[which], false, 2500, null, null);
                safeRecreate();
            })
            .setNegativeButton("CANCEL", null)
        );
    }

    // [Variables] currentMode, modeValues, modeNames, selected, chosen | [Constants] None | [Dependencies] RegistryManager, UiArchitect, AlertDialog | [Integration Points] SystemGeometryTable & Corner Curvature
    private void showRadiusModeDialog() {
        int currentMode = RegistryManager.getRadiusMode(this);
        int[] modeValues = {0, 1, 2};
        String[] modeNames = {
            "Sharp (10dp · Technical Edge)",
            "Modern (30dp · Organic Rounded Default)",
            "Maximum Curvature (60dp · Pill Surface)"
        };
        int selected = 1;
        for (int i = 0; i < modeValues.length; i++) {
            if (modeValues[i] == currentMode) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("🎨 Surface Corner Radius")
            .setSingleChoiceItems(modeNames, selected, (dialog, which) -> {
                dialog.dismiss();
                int chosen = modeValues[which];
                RegistryManager.setRadiusMode(this, chosen);
                onPreferenceUpdated(RegistryManager.KEY_RADIUS_MODE);
                onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_MAP_AESTHETICS);
                UiArchitect.showSlideNotificationBanner(this, "Radius Mode Updated", "Corner radius set to: " + modeNames[which], false, 2500, null, null);
                safeRecreate();
            })
            .setNegativeButton("CANCEL", null)
        );
    }

    // [Variables] isSystem, baseIdx, total, items, selectedIdx | [Constants] ThemeManager.THEME_SILVER_SLATE | [Dependencies] ThemeManager, RegistryManager, AlertDialog | [Integration Points] SettingsActivity & UiConfigActivity synchronized theme mode
    private void showGlobalAestheticThemeDialog() {
        boolean isSystem = RegistryManager.isSystemDefaultThemeEnabled(this);
        int baseIdx = ThemeManager.getSelectedBaseThemeId(this);
        int total = ThemeManager.THEME_NAMES.length;
        String[] items = new String[total + 1];
        items[0] = "Android OS System Default (Light/Dark + OS Color Schema)";
        for (int i = 0; i < total; i++) {
            String suffix = (i == ThemeManager.THEME_SILVER_SLATE) ? " (Default Global Aesthetic)" : "";
            items[i + 1] = ThemeManager.THEME_NAMES[i] + suffix;
        }
        int checkedItem = isSystem ? 0 : (baseIdx + 1);

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("🎨 Select Theme Mode & Palette")
            .setSingleChoiceItems(items, checkedItem, (dialog, which) -> {
                dialog.dismiss();
                if (which == 0) {
                    ThemeManager.setSystemDefaultMode(this);
                } else {
                    ThemeManager.selectGlobalAestheticTheme(this, which - 1);
                }
                onPreferenceUpdated(RegistryManager.KEY_SYSTEM_DEFAULT_THEME);
                onPreferenceUpdated(RegistryManager.KEY_AESTHETIC_OS_SHADE_SYNC);
                onPreferenceUpdated(RegistryManager.KEY_THEME_ID);
                onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_MAP_AESTHETICS);
                safeRecreate();
            })
            .setNegativeButton("CANCEL", null)
        );
    }
    private void showDeviceGroupDialog() {
        String currentGroup = RegistryManager.getDeviceCorrespondingGroup(this);
        List<String> dbGroups = com.jdroidx.jfindme.data.local.DatabaseHelper.getInstance(this).getDistinctGroupIds();
        LinkedHashSet<String> groupSet = new LinkedHashSet<>();
        if (currentGroup != null && !currentGroup.trim().isEmpty()) {
            groupSet.add(currentGroup.trim());
        }
        String effectiveActive = RegistryManager.getEffectiveActiveGroup(this);
        if (effectiveActive != null && !effectiveActive.trim().isEmpty()) {
            groupSet.add(effectiveActive.trim());
        }
        for (String g : dbGroups) {
            if (g != null && !g.trim().isEmpty()) {
                groupSet.add(g.trim());
            }
        }
        if (groupSet.isEmpty()) {
            groupSet.add("PRIMARY_CIRCLE");
        }
        List<String> optionsList = new ArrayList<>(groupSet);
        optionsList.add("✏️ Custom Group...");
        String[] presetGroups = optionsList.toArray(new String[0]);

        int selected = -1;
        for (int i = 0; i < presetGroups.length - 1; i++) {
            if (presetGroups[i].equalsIgnoreCase(currentGroup)) {
                selected = i;
                break;
            }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("👥 Device Corresponding Group (Group-By)")
            .setSingleChoiceItems(presetGroups, selected, (dialog, which) -> {
                dialog.dismiss();
                if (which == presetGroups.length - 1) {
                    showCustomDeviceGroupPrompt();
                } else {
                    String chosen = presetGroups[which];
                    RegistryManager.setDeviceCorrespondingGroup(this, chosen);
                    syncDeviceGroupToCloud(chosen);
                    if (settingsModel != null) settingsModel.setDeviceCorrespondingGroup(chosen);
                    if (tvDeviceGroupVal != null) {
                        tvDeviceGroupVal.setText("Hierarchy Group: " + chosen + " • Relative Group-By Partition");
                    }
                    onPreferenceUpdated("device_corresponding_group");
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER);
                    UiArchitect.showSlideNotificationBanner(this, "Device Group Updated", "Node assigned to group: " + chosen, false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    /** Shared themed EditText dialog container enforcing contrast against gradient popup surfaces. */
    private android.widget.FrameLayout wrapThemedDialogInput(android.widget.EditText input, String initialValue, boolean singleLine) {
        input.setSingleLine(singleLine);
        input.setText(initialValue != null ? initialValue : "");
        input.setSelection(input.getText().length());
        input.setPadding(scale(14), scale(10), scale(14), scale(10));
        UiArchitect.applyDialogInputStyling(this, input, scaleRadius(14f));
        int pad = (int) (18 * getResources().getDisplayMetrics().density);
        android.widget.FrameLayout container = new android.widget.FrameLayout(this);
        android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT
        );
        lp.leftMargin = pad;
        lp.rightMargin = pad;
        input.setLayoutParams(lp);
        container.addView(input);
        return container;
    }

    private void showCustomDeviceGroupPrompt() {
        String currentGroup = RegistryManager.getDeviceCorrespondingGroup(this);
        final android.widget.EditText input = new android.widget.EditText(this);
        android.widget.FrameLayout container = wrapThemedDialogInput(input, currentGroup, true);

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("Custom Device Group")
            .setMessage("Enter the organizational group or partition name:")
            .setView(container)
            .setPositiveButton("SAVE", (d, w) -> {
                String val = input.getText().toString().trim();
                if (!val.isEmpty()) {
                    RegistryManager.setDeviceCorrespondingGroup(this, val);
                    syncDeviceGroupToCloud(val);
                    if (settingsModel != null) settingsModel.setDeviceCorrespondingGroup(val);
                    if (tvDeviceGroupVal != null) {
                        tvDeviceGroupVal.setText("Hierarchy Group: " + val + " • Relative Group-By Partition");
                    }
                    onPreferenceUpdated("device_corresponding_group");
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER);
                    UiArchitect.showSlideNotificationBanner(this, "Device Group Updated", "Node assigned to: " + val, false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showRelativeRolesMapDialog() {
        String current = RegistryManager.getRelativeRolesMap(this);
        final android.widget.EditText input = new android.widget.EditText(this);
        android.widget.FrameLayout container = wrapThemedDialogInput(input, current, false);

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("⚙️ RELATIVE ROLES MATRIX")
            .setMessage("Configure dynamic relative role mappings.\nFormat: OBSERVER>TARGET:Role;...\n(e.g. 2T929153>2C811042:Friend;2C811042>4379A761:Co-Guardian):")
            .setView(container)
            .setPositiveButton("SAVE", (d, w) -> {
                String val = input.getText().toString().trim();
                RegistryManager.setRelativeRolesMap(this, val);
                if (tvRelativeRolesMapVal != null) {
                    tvRelativeRolesMapVal.setText("Relative Roles Matrix: " + val);
                }
                onPreferenceUpdated(RegistryManager.KEY_RELATIVE_ROLES_MAP);
                onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER);
                UiArchitect.showSlideNotificationBanner(this, "Relational Role Matrix Saved", "Updated dynamic perspective roles.", false, 2500, null, null);
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showFleetHardwareMapDialog() {
        String current = RegistryManager.getString(this, RegistryManager.KEY_FLEET_HARDWARE_MAP, RegistryManager.DEFAULT_FLEET_HARDWARE_MAP);
        final android.widget.EditText input = new android.widget.EditText(this);
        android.widget.FrameLayout container = wrapThemedDialogInput(input, current, false);

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("Dynamic Fleet Hardware Map")
            .setMessage("Configure comma-separated MODEL:AGENT_ID mappings (e.g. VIOLET:2T929153,WHYRED:2C811042):")
            .setView(container)
            .setPositiveButton("SAVE", (d, w) -> {
                String val = input.getText().toString().trim();
                if (!val.isEmpty()) {
                    RegistryManager.putString(this, RegistryManager.KEY_FLEET_HARDWARE_MAP, val);
                    try {
                        com.jdroidx.jfindme.data.local.DatabaseHelper.getInstance(this)
                            .setDynamicConfig("fleet_hardware_map", val, "Dynamic Hardware to Agent ID Fleet Mapping", 0L);
                    } catch (Exception ignored) {}
                    if (tvFleetHardwareMapVal != null) {
                        tvFleetHardwareMapVal.setText("Dynamic Silicon Fleet: " + val);
                    }
                    onPreferenceUpdated(RegistryManager.KEY_FLEET_HARDWARE_MAP);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER);
                    UiArchitect.showSlideNotificationBanner(this, "Fleet Mapping Saved", "Updated dynamic hardware roster.", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showDecommissionedAgentIdsDialog() {
        String current = RegistryManager.getString(this, RegistryManager.KEY_DECOMMISSIONED_AGENT_IDS, RegistryManager.DEFAULT_DECOMMISSIONED_AGENT_IDS);
        final android.widget.EditText input = new android.widget.EditText(this);
        android.widget.FrameLayout container = wrapThemedDialogInput(input, current, false);

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("Decommissioned Ghost Nodes")
            .setMessage("Configure comma-separated Agent IDs to filter from sync & maps (e.g. A7D5968D):")
            .setView(container)
            .setPositiveButton("SAVE", (d, w) -> {
                String val = input.getText().toString().trim();
                java.util.Set<String> set = new java.util.HashSet<>();
                for (String s : val.split(",")) {
                    String clean = s.trim().toUpperCase();
                    if (!clean.isEmpty()) set.add(clean);
                }
                RegistryManager.setDecommissionedAgentIds(this, set);
                if (tvDecommissionedAgentIdsVal != null) {
                    tvDecommissionedAgentIdsVal.setText("Excluded Ghost Nodes: " + val);
                }
                onPreferenceUpdated(RegistryManager.KEY_DECOMMISSIONED_AGENT_IDS);
                onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER);
                UiArchitect.showSlideNotificationBanner(this, "Ghost Nodes Blacklist Updated", "Excluded " + set.size() + " agent IDs from telemetry.", false, 2500, null, null);
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showRtdbCacheSizeDialog() {
        android.widget.EditText input = new android.widget.EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(RegistryManager.getRtdbCacheSizeMb(this)));
        input.setHint("4 - 100 MB (Default: 20)");
        new android.app.AlertDialog.Builder(this)
            .setTitle("RTDB Persistence Cache Ceiling (MB)")
            .setMessage("Controls Firebase RTDB offline disk cache (4–100 MB). Prevents cache eviction churn.")
            .setView(input)
            .setPositiveButton("Save", (d, w) -> {
                try {
                    int val = Integer.parseInt(input.getText().toString().trim());
                    if (val < 4 || val > 100) {
                        android.widget.Toast.makeText(this, "Enter value between 4 and 100 MB", android.widget.Toast.LENGTH_SHORT).show();
                        return;
                    }
                    RegistryManager.setRtdbCacheSizeMb(this, val);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER);
                } catch (Exception e) {
                    android.widget.Toast.makeText(this, "Invalid number", android.widget.Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showOfflineSyncBatchTimeoutDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 8);
        android.widget.EditText etBatch = new android.widget.EditText(this);
        etBatch.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        etBatch.setText(String.valueOf(RegistryManager.getOfflineSyncBatchSize(this)));
        etBatch.setHint("Batch Size (10..200, Default: 50)");
        android.widget.EditText etTimeout = new android.widget.EditText(this);
        etTimeout.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        etTimeout.setText(String.valueOf(RegistryManager.getOfflineSyncTimeoutSec(this)));
        etTimeout.setHint("Atomic Timeout Sec (5..60, Default: 15)");
        layout.addView(etBatch);
        layout.addView(etTimeout);
        new android.app.AlertDialog.Builder(this)
            .setTitle("Offline Sync Batch & Timeout")
            .setView(layout)
            .setPositiveButton("Save", (d, w) -> {
                try {
                    int b = Integer.parseInt(etBatch.getText().toString().trim());
                    int t = Integer.parseInt(etTimeout.getText().toString().trim());
                    if (b < 10 || b > 200 || t < 5 || t > 60) {
                        android.widget.Toast.makeText(this, "Batch: 10..200, Timeout: 5..60s", android.widget.Toast.LENGTH_SHORT).show();
                        return;
                    }
                    RegistryManager.setOfflineSyncBatchSize(this, b);
                    RegistryManager.setOfflineSyncTimeoutSec(this, t);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER);
                } catch (Exception e) {
                    android.widget.Toast.makeText(this, "Invalid number", android.widget.Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showHeatmapRenderDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 8);
        android.widget.EditText etRadius = new android.widget.EditText(this);
        etRadius.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        etRadius.setText(String.valueOf(RegistryManager.getHeatmapRadiusPx(this)));
        etRadius.setHint("Radius px (15..100, Default: 50)");
        android.widget.EditText etOpacity = new android.widget.EditText(this);
        etOpacity.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        etOpacity.setText(String.valueOf(RegistryManager.getHeatmapOpacityPct(this)));
        etOpacity.setHint("Opacity % (20..100, Default: 70)");
        layout.addView(etRadius);
        layout.addView(etOpacity);
        new android.app.AlertDialog.Builder(this)
            .setTitle("Thermal Heatmap Radius & Opacity")
            .setView(layout)
            .setPositiveButton("Save", (d, w) -> {
                try {
                    int r = Integer.parseInt(etRadius.getText().toString().trim());
                    int o = Integer.parseInt(etOpacity.getText().toString().trim());
                    if (r < 15 || r > 100 || o < 20 || o > 100) {
                        android.widget.Toast.makeText(this, "Radius: 15..100px, Opacity: 20..100%", android.widget.Toast.LENGTH_SHORT).show();
                        return;
                    }
                    RegistryManager.setHeatmapRadiusPx(this, r);
                    RegistryManager.setHeatmapOpacityPct(this, o);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_MAP_AESTHETICS);
                } catch (Exception e) {
                    android.widget.Toast.makeText(this, "Invalid number", android.widget.Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showScreenSaverConfigDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 8);
        android.widget.EditText etTimeout = new android.widget.EditText(this);
        etTimeout.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        etTimeout.setText(String.valueOf(RegistryManager.getScreenSaverTimeoutSec(this)));
        etTimeout.setHint("Idle Timeout sec (15..600, Default: 60)");
        android.widget.EditText etBrightness = new android.widget.EditText(this);
        etBrightness.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        etBrightness.setText(String.valueOf(RegistryManager.getScreenSaverBrightnessPct(this)));
        etBrightness.setHint("Min Brightness % (1..50, Default: 5)");
        layout.addView(etTimeout);
        layout.addView(etBrightness);
        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("Screen Saver Timeout & Min Brightness")
            .setView(layout)
            .setPositiveButton("Save", (d, w) -> {
                try {
                    int timeoutSec = Integer.parseInt(etTimeout.getText().toString().trim());
                    int brightnessPct = Integer.parseInt(etBrightness.getText().toString().trim());
                    if (timeoutSec < 15 || timeoutSec > 600 || brightnessPct < 1 || brightnessPct > 50) {
                        android.widget.Toast.makeText(this, "Timeout: 15..600s, Brightness: 1..50%", android.widget.Toast.LENGTH_SHORT).show();
                        return;
                    }
                    RegistryManager.setScreenSaverTimeoutSec(this, timeoutSec);
                    RegistryManager.setScreenSaverBrightnessPct(this, brightnessPct);
                    onPreferenceUpdated(RegistryManager.KEY_SCREEN_SAVER_TIMEOUT_SEC);
                    onPreferenceUpdated(RegistryManager.KEY_SCREEN_SAVER_BRIGHTNESS_PCT);
                    onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_MAP_AESTHETICS);
                } catch (Exception e) {
                    android.widget.Toast.makeText(this, "Invalid number", android.widget.Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("Cancel", null));
    }

    private void showStorageRetentionDialog() {
        int currentDays = RegistryManager.getStorageRetentionDays(this);
        String[] options = {
            "⚡ 1 Day (Ultra Compact • 24h History)",
            "🛡️ 3 Days (Balanced • 72h History)",
            "📅 7 Days (Standard Week • Default)",
            "📅 15 Days (Extended Fortnight)",
            "📅 30 Days (Maximum Monthly History)",
            "🧹 VACUUM & PURGE NOW (Local + Cloud RTDB)"
        };
        int selected = -1;
        if (currentDays <= 1) selected = 0;
        else if (currentDays <= 3) selected = 1;
        else if (currentDays <= 7) selected = 2;
        else if (currentDays <= 15) selected = 3;
        else selected = 4;

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("🧹 Storage Retention & Compaction")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                if (which == 5) {
                    dialog.dismiss();
                    UiArchitect.showSlideNotificationBanner(this, "Compacting Database", "Executing SQLite VACUUM & Cloud RTDB retention purge...", false, 2500, null, null);
                    java.util.concurrent.ExecutorService compactExec = java.util.concurrent.Executors.newSingleThreadExecutor();
                    compactExec.execute(() -> {
                        try {
                            com.jdroidx.jfindme.data.repository.DeviceRepository db = com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(getApplicationContext());
                            long deleted = db.pruneExpiredData(RegistryManager.getStorageRetentionDays(getApplicationContext()));
                            long cacheReclaimed = db.pruneCacheAndTempFiles();
                            com.jdroidx.jfindme.engine.sync.CloudQuotaRetentionEngine.runCloudRetentionAndQuotaCheck(
                                getApplicationContext(),
                                true,
                                (cloudPurged, qStatus) -> {
                                    runOnUiThread(() -> {
                                        String msg = "Local purged: " + deleted + " | Cloud RTDB purged: " + cloudPurged
                                            + " | Reclaimed " + String.format(java.util.Locale.US, "%.1f", cacheReclaimed / (1024.0 * 1024.0)) + " MB";
                                        UiArchitect.showSlideNotificationBanner(SettingsActivity.this, "Compaction Complete", msg, false, 4000, null, null);
                                        if (qStatus.isRetentionOver90Percent()) {
                                            showRetentionOver90WarningDialog(qStatus);
                                        }
                                    });
                                    return kotlin.Unit.INSTANCE;
                                }
                            );
                        } catch (Exception e) {
                            runOnUiThread(() -> UiArchitect.showSlideNotificationBanner(SettingsActivity.this, "Compaction Failed", e.getMessage(), true, 3000, null, null));
                        } finally {
                            compactExec.shutdown();
                        }
                    });
                    return;
                }
                int[] daysArr = {1, 3, 7, 15, 30};
                int chosen = daysArr[which];
                com.jdroidx.jfindme.engine.sync.CloudQuotaRetentionEngine.QuotaStatus qStatus =
                    com.jdroidx.jfindme.engine.sync.CloudQuotaRetentionEngine.evaluateQuotaStatus(this, chosen);
                applyStorageRetentionDays(chosen);
                dialog.dismiss();
                if (qStatus.isRetentionOver90Percent()) {
                    showRetentionOver90WarningDialog(qStatus);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void applyStorageRetentionDays(int days) {
        RegistryManager.setStorageRetentionDays(this, days);
        if (settingsModel != null) settingsModel.setStorageRetentionDays(days);
        if (tvStorageRetentionVal != null) {
            tvStorageRetentionVal.setText("Rolling Retention: " + days + " Days • WAL & RTDB Trim");
        }
        UiArchitect.showSlideNotificationBanner(this, "Retention Updated", "Rolling history retention set to " + days + " day(s).", false, 2500, null, null);
    }

    private void showRetentionOver90WarningDialog(com.jdroidx.jfindme.engine.sync.CloudQuotaRetentionEngine.QuotaStatus status) {
        if (isFinishing() || isDestroyed()) return;
        String msg = "⚠️ Projected monthly RTDB fill is "
            + String.format(java.util.Locale.US, "%.1f", status.getProjectedMonthlyFillPct())
            + "% (> " + status.getThresholdPct() + "% capacity on " + status.getPlanTier() + " plan).\n\n"
            + "Selected retention (" + status.getRetentionDays() + " days) risks exhausting your monthly/storage quota.\n"
            + "Recommended: Reduce retention period to " + status.getRecommendedRetentionDays() + " days and purge expired high-volume data.";
        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("🚨 Quota > " + status.getThresholdPct() + "%: Reduce Retention")
            .setMessage(msg)
            .setPositiveButton("Reduce to " + status.getRecommendedRetentionDays() + " Days & Purge", (d, w) -> {
                applyStorageRetentionDays(status.getRecommendedRetentionDays());
                com.jdroidx.jfindme.engine.sync.CloudQuotaRetentionEngine.runCloudRetentionAndQuotaCheck(getApplicationContext(), true, null);
            })
            .setNegativeButton("Keep " + status.getRetentionDays() + " Days", null)
        );
    }

    private void showSparkPlanQuotaDialog() {
        String currentTier = RegistryManager.getFirebasePlanTier(this);
        int dailyMb = RegistryManager.getSparkDailyDownloadMb(this);
        int monthlyGb = RegistryManager.getSparkMonthlyDownloadGb(this);
        String resetIst = RegistryManager.getSparkDailyResetTimeIst(this);
        com.jdroidx.jfindme.engine.sync.CloudQuotaRetentionEngine.QuotaStatus qStatus =
            com.jdroidx.jfindme.engine.sync.CloudQuotaRetentionEngine.evaluateQuotaStatus(this);

        String infoMessage = "📊 FIREBASE REALTIME DATABASE QUOTA SENTINEL\n\n"
            + "• Plan Tier: " + currentTier + "\n"
            + "• Exchange Quota Used: " + String.format(java.util.Locale.US, "%.1f", qStatus.getExchangeUsagePct()) + "% (Cap: " + monthlyGb + " GB/mo, " + dailyMb + " MB/day)\n"
            + "• Stored Data Used: " + String.format(java.util.Locale.US, "%.1f", qStatus.getStorageUsagePct()) + "%\n"
            + "• Projected Monthly Fill (" + qStatus.getRetentionDays() + "d retention): " + String.format(java.util.Locale.US, "%.1f", qStatus.getProjectedMonthlyFillPct()) + "%\n"
            + (qStatus.isRetentionOver90Percent() ? "⚠️ WARNING: >" + qStatus.getThresholdPct() + "% monthly fill! Reduce retention to " + qStatus.getRecommendedRetentionDays() + " days.\n\n" : "• Reset Time: Midnight PT (~" + resetIst + " IST) / 1st of month\n\n")
            + "• Lean Payload Guard: Active (<80 bytes/push)\n"
            + "• Stationary Deduplication: Active (15m / 180s threshold)\n";

        String[] actions = {
            "⚡ Switch Tier: " + (currentTier.equals("SPARK") ? "BLAZE (Pay-as-you-go)" : "SPARK (Free)"),
            "⚙️ Edit Daily Download Limit (Current: " + dailyMb + " MB)",
            "⚙️ Edit Monthly Download Limit (Current: " + monthlyGb + " GB)",
            "🧹 Trim & Purge Cloud RTDB Now (" + qStatus.getRetentionDays() + "d Retention)"
        };

        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = scale(18);
        container.setPadding(pad, scale(10), pad, scale(8));

        TextView tvInfo = new TextView(this);
        tvInfo.setText(infoMessage);
        tvInfo.setTextColor(getTextColor());
        tvInfo.setTextSize(13f);
        tvInfo.setPadding(0, 0, 0, scale(10));
        container.addView(tvInfo);

        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(this)
            .setTitle("☁️ Firebase Spark Plan & Quotas")
            .setView(scroll)
            .setPositiveButton("OK", null)
            .create();

        for (int i = 0; i < actions.length; i++) {
            final int which = i;
            android.widget.Button btn = new android.widget.Button(this);
            btn.setText(actions[i]);
            btn.setAllCaps(false);
            btn.setTextColor(getTextColor());
            btn.setGravity(android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            );
            lp.setMargins(0, scale(4), 0, scale(4));
            btn.setLayoutParams(lp);
            btn.setOnClickListener(v -> {
                dialog.dismiss();
                if (which == 0) {
                    String newTier = currentTier.equals("SPARK") ? "BLAZE" : "SPARK";
                    RegistryManager.setFirebasePlanTier(this, newTier);
                    updateSparkPlanQuotaSubtitle();
                    UiArchitect.showSlideNotificationBanner(this, "Firebase Tier Updated", "Configured Plan Tier: " + newTier, false, 2500, null, null);
                } else if (which == 1) {
                    showEditDailyLimitDialog();
                } else if (which == 2) {
                    showEditMonthlyLimitDialog();
                } else if (which == 3) {
                    com.jdroidx.jfindme.engine.sync.CloudQuotaRetentionEngine.runCloudRetentionAndQuotaCheck(
                        getApplicationContext(),
                        true,
                        (purged, st) -> {
                            runOnUiThread(() -> {
                                UiArchitect.showSlideNotificationBanner(SettingsActivity.this, "Cloud Purge Complete", "Trimmed " + purged + " expired RTDB nodes.", false, 3000, null, null);
                                if (st.isRetentionOver90Percent()) {
                                    showRetentionOver90WarningDialog(st);
                                }
                            });
                            return kotlin.Unit.INSTANCE;
                        }
                    );
                }
            });
            container.addView(btn);
        }

        scroll.addView(container);
        showSafeDialog(dialog);
    }

    private void showEditDailyLimitDialog() {
        String[] options = {"100 MB (Ultra Conservative)", "200 MB (Balanced)", "360 MB (Official Spark Cap - Default)", "500 MB (Extended)", "1000 MB (1 GB)"};
        int[] vals = {100, 200, 360, 500, 1000};
        int curr = RegistryManager.getSparkDailyDownloadMb(this);
        int sel = 2;
        for (int i = 0; i < vals.length; i++) {
            if (vals[i] == curr) { sel = i; break; }
        }
        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("⚙️ Daily Download Quota (MB)")
            .setSingleChoiceItems(options, sel, (dialog, which) -> {
                int chosen = vals[which];
                RegistryManager.setSparkDailyDownloadMb(this, chosen);
                updateSparkPlanQuotaSubtitle();
                UiArchitect.showSlideNotificationBanner(this, "Daily Limit Updated", "Daily quota cap set to " + chosen + " MB", false, 2500, null, null);
                dialog.dismiss();
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showEditMonthlyLimitDialog() {
        String[] options = {"5 GB (Conservative)", "10 GB (Official Spark Cap - Default)", "15 GB (Extended)", "25 GB (Heavy)"};
        int[] vals = {5, 10, 15, 25};
        int curr = RegistryManager.getSparkMonthlyDownloadGb(this);
        int sel = 1;
        for (int i = 0; i < vals.length; i++) {
            if (vals[i] == curr) { sel = i; break; }
        }
        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("⚙️ Monthly Download Quota (GB)")
            .setSingleChoiceItems(options, sel, (dialog, which) -> {
                int chosen = vals[which];
                RegistryManager.setSparkMonthlyDownloadGb(this, chosen);
                updateSparkPlanQuotaSubtitle();
                UiArchitect.showSlideNotificationBanner(this, "Monthly Limit Updated", "Monthly quota cap set to " + chosen + " GB", false, 2500, null, null);
                dialog.dismiss();
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showRtdbStorageCapAndThresholdDialog() {
        String[] actions = {
            "💾 Edit RTDB Storage Cap (Current: " + RegistryManager.getRtdbStorageCapMb(this) + " MB)",
            "🚨 Edit Quota Alert/Trim Threshold (Current: " + RegistryManager.getQuotaWarnThresholdPct(this) + "%)"
        };
        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("💾 RTDB Storage Cap & Threshold")
            .setItems(actions, (d, which) -> {
                if (which == 0) {
                    String[] opts = {"512 MB (Strict)", "1024 MB (1 GB Spark Cap • Default)", "2048 MB (2 GB)", "5120 MB (5 GB)", "10240 MB (10 GB Blaze)"};
                    int[] vals = {512, 1024, 2048, 5120, 10240};
                    int curr = RegistryManager.getRtdbStorageCapMb(this);
                    int sel = 1;
                    for (int i = 0; i < vals.length; i++) if (vals[i] == curr) { sel = i; break; }
                    showSafeDialog(new android.app.AlertDialog.Builder(this)
                        .setTitle("💾 RTDB Storage Cap (MB)")
                        .setSingleChoiceItems(opts, sel, (dlg, w) -> {
                            RegistryManager.setRtdbStorageCapMb(this, vals[w]);
                            if (settingsModel != null) settingsModel.setRtdbStorageCapMb(vals[w]);
                            updateSparkPlanQuotaSubtitle();
                            UiArchitect.showSlideNotificationBanner(this, "RTDB Storage Cap Updated", "Cap set to " + vals[w] + " MB", false, 2500, null, null);
                            dlg.dismiss();
                        }).setNegativeButton("CANCEL", null));
                } else {
                    String[] opts = {"75% (Early Alert)", "80% (Conservative)", "85% (Proactive)", "90% (Standard • Default)", "95% (Late Alert)"};
                    int[] vals = {75, 80, 85, 90, 95};
                    int curr = RegistryManager.getQuotaWarnThresholdPct(this);
                    int sel = 3;
                    for (int i = 0; i < vals.length; i++) if (vals[i] == curr) { sel = i; break; }
                    showSafeDialog(new android.app.AlertDialog.Builder(this)
                        .setTitle("🚨 Quota Alert/Trim Threshold (%)")
                        .setSingleChoiceItems(opts, sel, (dlg, w) -> {
                            RegistryManager.setQuotaWarnThresholdPct(this, vals[w]);
                            if (settingsModel != null) settingsModel.setQuotaWarnThresholdPct(vals[w]);
                            updateSparkPlanQuotaSubtitle();
                            UiArchitect.showSlideNotificationBanner(this, "Threshold Updated", "Quota warn/trim threshold set to " + vals[w] + "%", false, 2500, null, null);
                            dlg.dismiss();
                        }).setNegativeButton("CANCEL", null));
                }
            })
            .setNegativeButton("CANCEL", null)
        );
    }

    private void showCloudPruneCadenceBatchDialog() {
        String[] actions = {
            "⏱️ Edit Auto-Prune Interval (Current: " + RegistryManager.getCloudPruneIntervalHours(this) + "h)",
            "📦 Edit Prune Batch Limit (Current: " + RegistryManager.getCloudPruneBatchLimit(this) + " nodes)"
        };
        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("🧹 Cloud RTDB Auto-Prune Settings")
            .setItems(actions, (d, which) -> {
                if (which == 0) {
                    String[] opts = {"1 Hour (Aggressive)", "3 Hours (Frequent)", "6 Hours (Balanced • Default)", "12 Hours (Twice Daily)", "24 Hours (Daily)"};
                    int[] vals = {1, 3, 6, 12, 24};
                    int curr = RegistryManager.getCloudPruneIntervalHours(this);
                    int sel = 2;
                    for (int i = 0; i < vals.length; i++) if (vals[i] == curr) { sel = i; break; }
                    showSafeDialog(new android.app.AlertDialog.Builder(this)
                        .setTitle("⏱️ Cloud Auto-Prune Interval")
                        .setSingleChoiceItems(opts, sel, (dlg, w) -> {
                            RegistryManager.setCloudPruneIntervalHours(this, vals[w]);
                            if (settingsModel != null) settingsModel.setCloudPruneIntervalHours(vals[w]);
                            onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER);
                            UiArchitect.showSlideNotificationBanner(this, "Prune Cadence Updated", "Cloud RTDB prune interval set to " + vals[w] + "h", false, 2500, null, null);
                            dlg.dismiss();
                        }).setNegativeButton("CANCEL", null));
                } else {
                    String[] opts = {"100 Nodes (Ultra-Light)", "200 Nodes (Balanced • Default)", "350 Nodes (Fast)", "500 Nodes (Deep Sweep)"};
                    int[] vals = {100, 200, 350, 500};
                    int curr = RegistryManager.getCloudPruneBatchLimit(this);
                    int sel = 1;
                    for (int i = 0; i < vals.length; i++) if (vals[i] == curr) { sel = i; break; }
                    showSafeDialog(new android.app.AlertDialog.Builder(this)
                        .setTitle("📦 Cloud Prune Batch Limit")
                        .setSingleChoiceItems(opts, sel, (dlg, w) -> {
                            RegistryManager.setCloudPruneBatchLimit(this, vals[w]);
                            if (settingsModel != null) settingsModel.setCloudPruneBatchLimit(vals[w]);
                            onPreferenceUpdated(SettingsHierarchyRegistry.CATEGORY_VAULT_SPARK_FAILOVER);
                            UiArchitect.showSlideNotificationBanner(this, "Batch Limit Updated", "Cloud prune batch limit set to " + vals[w] + " nodes", false, 2500, null, null);
                            dlg.dismiss();
                        }).setNegativeButton("CANCEL", null));
                }
            })
            .setNegativeButton("CANCEL", null)
        );
    }

    private void showButterflyArrivalRadiusDialog() {
        float current = RegistryManager.getButterflyArrivalRadius(this);
        String[] options = new String[]{
            "25m (Tactical / Precision Building)",
            "50m (Standard Perimeter)",
            "100m (Neighborhood Block)",
            "250m (Staging / Large Campus)",
            "500m (Rural / Wide Area)",
            "Custom Perimeter..."
        };
        float[] values = new float[]{25.0f, 50.0f, 100.0f, 250.0f, 500.0f, -1.0f};
        int selected = -1;
        for (int i = 0; i < values.length - 1; i++) {
            if (Math.abs(values[i] - current) < 1.0f) { selected = i; break; }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("Butterfly Arrival Perimeter")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                dialog.dismiss();
                if (which == options.length - 1) {
                    showCustomButterflyArrivalRadiusPrompt();
                } else {
                    float chosen = values[which];
                    RegistryManager.setButterflyArrivalRadius(this, chosen);
                    if (settingsModel != null) settingsModel.setButterflyArrivalRadiusM(chosen);
                    if (tvButterflyArrivalRadiusVal != null) {
                        tvButterflyArrivalRadiusVal.setText("Perimeter: " + ((int) chosen) + "m (Dynamic geofence arrival detection)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Arrival Perimeter Updated", "Perimeter set to " + ((int) chosen) + "m", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showCustomButterflyArrivalRadiusPrompt() {
        float current = RegistryManager.getButterflyArrivalRadius(this);
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        android.widget.FrameLayout container = wrapThemedDialogInput(input, String.valueOf((int) current), true);

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("Custom Arrival Perimeter")
            .setMessage("Enter arrival perimeter radius in meters (10 - 5000):")
            .setView(container)
            .setPositiveButton("SAVE", (d, w) -> {
                try {
                    float val = Float.parseFloat(input.getText().toString().trim());
                    if (val >= 10.0f && val <= 5000.0f) {
                        RegistryManager.setButterflyArrivalRadius(this, val);
                        if (settingsModel != null) settingsModel.setButterflyArrivalRadiusM(val);
                        if (tvButterflyArrivalRadiusVal != null) {
                            tvButterflyArrivalRadiusVal.setText("Perimeter: " + ((int) val) + "m (Dynamic geofence arrival detection)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Arrival Perimeter Updated", "Perimeter set to " + ((int) val) + "m", false, 2500, null, null);
                    } else {
                        android.widget.Toast.makeText(this, "Please enter a radius between 10m and 5000m", android.widget.Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception ignored) {}
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showButterflyExpiryDialog() {
        int current = RegistryManager.getButterflyExpiryHours(this);
        String[] options = new String[]{
            "1 Hour (Short Rendezvous)",
            "2 Hours (Standard Meeting)",
            "4 Hours (Recommended Half-Day)",
            "8 Hours (Full Working Shift)",
            "24 Hours (Full Day Operations)",
            "Custom Lifespan..."
        };
        int[] values = new int[]{1, 2, 4, 8, 24, -1};
        int selected = -1;
        for (int i = 0; i < values.length - 1; i++) {
            if (values[i] == current) { selected = i; break; }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("Rendezvous Default Lifespan")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                dialog.dismiss();
                if (which == options.length - 1) {
                    showCustomButterflyExpiryPrompt();
                } else {
                    int chosen = values[which];
                    RegistryManager.setButterflyExpiryHours(this, chosen);
                    if (settingsModel != null) settingsModel.setButterflyExpiryHours(chosen);
                    if (tvButterflyExpiryVal != null) {
                        tvButterflyExpiryVal.setText("Lifespan: " + chosen + " Hours (Default auto-archive TTL window)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Lifespan Updated", "Rendezvous expiry set to " + chosen + " hours", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showCustomButterflyExpiryPrompt() {
        int current = RegistryManager.getButterflyExpiryHours(this);
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        android.widget.FrameLayout container = wrapThemedDialogInput(input, String.valueOf(current), true);

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("Custom Rendezvous Lifespan")
            .setMessage("Enter default lifespan in hours (1 - 168):")
            .setView(container)
            .setPositiveButton("SAVE", (d, w) -> {
                try {
                    int val = Integer.parseInt(input.getText().toString().trim());
                    if (val >= 1 && val <= 168) {
                        RegistryManager.setButterflyExpiryHours(this, val);
                        if (settingsModel != null) settingsModel.setButterflyExpiryHours(val);
                        if (tvButterflyExpiryVal != null) {
                            tvButterflyExpiryVal.setText("Lifespan: " + val + " Hours (Default auto-archive TTL window)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Lifespan Updated", "Rendezvous expiry set to " + val + " hours", false, 2500, null, null);
                    } else {
                        android.widget.Toast.makeText(this, "Enter lifespan between 1 and 168 hours", android.widget.Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception ignored) {}
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showButterflyHysteresisDialog() {
        float current = RegistryManager.getButterflyHysteresisMeters(this);
        String[] options = new String[]{
            "5m (Tight / Low Jitter Area)",
            "10m (City Street / Nominal)",
            "15m (Recommended Standard Deadband)",
            "25m (Wide / High Urban Multi-path)",
            "50m (Rural / Low Accuracy)",
            "Custom Deadband..."
        };
        float[] values = new float[]{5.0f, 10.0f, 15.0f, 25.0f, 50.0f, -1.0f};
        int selected = -1;
        for (int i = 0; i < values.length - 1; i++) {
            if (Math.abs(values[i] - current) < 1.0f) { selected = i; break; }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("Arrival Hysteresis Deadband")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                dialog.dismiss();
                if (which == options.length - 1) {
                    showCustomButterflyHysteresisPrompt();
                } else {
                    float chosen = values[which];
                    RegistryManager.setButterflyHysteresisMeters(this, chosen);
                    if (settingsModel != null) settingsModel.setButterflyHysteresisM(chosen);
                    if (tvButterflyHysteresisVal != null) {
                        tvButterflyHysteresisVal.setText("Deadband: " + ((int) chosen) + "m (Anti-flutter arrival latch threshold)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Hysteresis Updated", "Arrival deadband set to " + ((int) chosen) + "m", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showCustomButterflyHysteresisPrompt() {
        float current = RegistryManager.getButterflyHysteresisMeters(this);
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        android.widget.FrameLayout container = wrapThemedDialogInput(input, String.valueOf((int) current), true);

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("Custom Hysteresis Deadband")
            .setMessage("Enter deadband filter in meters (2 - 200):")
            .setView(container)
            .setPositiveButton("SAVE", (d, w) -> {
                try {
                    float val = Float.parseFloat(input.getText().toString().trim());
                    if (val >= 2.0f && val <= 200.0f) {
                        RegistryManager.setButterflyHysteresisMeters(this, val);
                        if (settingsModel != null) settingsModel.setButterflyHysteresisM(val);
                        if (tvButterflyHysteresisVal != null) {
                            tvButterflyHysteresisVal.setText("Deadband: " + ((int) val) + "m (Anti-flutter arrival latch threshold)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Hysteresis Updated", "Arrival deadband set to " + ((int) val) + "m", false, 2500, null, null);
                    } else {
                        android.widget.Toast.makeText(this, "Enter deadband between 2m and 200m", android.widget.Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception ignored) {}
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showButterflyMaxDistanceDialog() {
        float current = RegistryManager.getButterflyMaxDistanceKm(this);
        String[] options = new String[]{
            "100 km (Local Metropolitan)",
            "250 km (Regional District)",
            "500 km (Recommended Standard Threshold)",
            "1000 km (National Inter-State)",
            "2500 km (Cross-Continental)",
            "Custom Safeguard..."
        };
        float[] values = new float[]{100.0f, 250.0f, 500.0f, 1000.0f, 2500.0f, -1.0f};
        int selected = -1;
        for (int i = 0; i < values.length - 1; i++) {
            if (Math.abs(values[i] - current) < 1.0f) { selected = i; break; }
        }

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("Distance Safeguard Warning Threshold")
            .setSingleChoiceItems(options, selected, (dialog, which) -> {
                dialog.dismiss();
                if (which == options.length - 1) {
                    showCustomButterflyMaxDistancePrompt();
                } else {
                    float chosen = values[which];
                    RegistryManager.setButterflyMaxDistanceKm(this, chosen);
                    if (settingsModel != null) settingsModel.setButterflyMaxDistanceKm(chosen);
                    if (tvButterflyMaxDistanceVal != null) {
                        tvButterflyMaxDistanceVal.setText("Safeguard: " + ((int) chosen) + " km (Human-in-the-loop warning confirmation)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Safeguard Updated", "Warning threshold set to " + ((int) chosen) + " km", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showCustomButterflyMaxDistancePrompt() {
        float current = RegistryManager.getButterflyMaxDistanceKm(this);
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        android.widget.FrameLayout container = wrapThemedDialogInput(input, String.valueOf((int) current), true);

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("Custom Distance Safeguard")
            .setMessage("Enter safeguard distance in km (10 - 20000):")
            .setView(container)
            .setPositiveButton("SAVE", (d, w) -> {
                try {
                    float val = Float.parseFloat(input.getText().toString().trim());
                    if (val >= 10.0f && val <= 20000.0f) {
                        RegistryManager.setButterflyMaxDistanceKm(this, val);
                        if (settingsModel != null) settingsModel.setButterflyMaxDistanceKm(val);
                        if (tvButterflyMaxDistanceVal != null) {
                            tvButterflyMaxDistanceVal.setText("Safeguard: " + ((int) val) + " km (Human-in-the-loop warning confirmation)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Safeguard Updated", "Warning threshold set to " + ((int) val) + " km", false, 2500, null, null);
                    } else {
                        android.widget.Toast.makeText(this, "Enter distance between 10 km and 20000 km", android.widget.Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception ignored) {}
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showButterflyInvitationTimeoutDialog() {
        int current = RegistryManager.getButterflyInvitationTimeoutHours(this);
        String[] options = {
            "6 Hours (Fast-paced)",
            "12 Hours (Half-day)",
            "24 Hours (Standard Default)",
            "48 Hours (Extended)",
            "Custom Hours..."
        };
        int[] values = {6, 12, 24, 48};
        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("Invitation Timeout Duration")
            .setItems(options, (dialog, which) -> {
                if (which == 4) {
                    showCustomButterflyInvitationTimeoutPrompt();
                } else {
                    int chosen = values[which];
                    RegistryManager.setButterflyInvitationTimeoutHours(this, chosen);
                    if (settingsModel != null) settingsModel.setButterflyInvitationTimeoutHours(chosen);
                    if (tvButterflyInvitationTimeoutVal != null) {
                        tvButterflyInvitationTimeoutVal.setText("Timeout: " + chosen + " Hours (Auto-revoke stale pending invitations)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Timeout Configured", "Pending invitations expire after " + chosen + " hours", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showCustomButterflyInvitationTimeoutPrompt() {
        int current = RegistryManager.getButterflyInvitationTimeoutHours(this);
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        android.widget.FrameLayout container = wrapThemedDialogInput(input, String.valueOf(current), true);

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("Custom Invitation Timeout")
            .setMessage("Enter timeout in hours (1 - 168):")
            .setView(container)
            .setPositiveButton("SAVE", (d, w) -> {
                try {
                    int val = Integer.parseInt(input.getText().toString().trim());
                    if (val >= 1 && val <= 168) {
                        RegistryManager.setButterflyInvitationTimeoutHours(this, val);
                        if (settingsModel != null) settingsModel.setButterflyInvitationTimeoutHours(val);
                        if (tvButterflyInvitationTimeoutVal != null) {
                            tvButterflyInvitationTimeoutVal.setText("Timeout: " + val + " Hours (Auto-revoke stale pending invitations)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Timeout Configured", "Pending invitations expire after " + val + " hours", false, 2500, null, null);
                    } else {
                        android.widget.Toast.makeText(this, "Enter value between 1 and 168 hours", android.widget.Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception ignored) {}
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showButterflyOverdueGraceDialog() {
        int current = RegistryManager.getButterflyOverdueGraceMinutes(this);
        String[] options = {
            "30 Minutes (Tight arrival window)",
            "60 Minutes (1 Hour)",
            "120 Minutes (2 Hours - Default)",
            "240 Minutes (4 Hours)",
            "Custom Minutes..."
        };
        int[] values = {30, 60, 120, 240};
        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("Overdue Grace Period")
            .setItems(options, (dialog, which) -> {
                if (which == 4) {
                    showCustomButterflyOverdueGracePrompt();
                } else {
                    int chosen = values[which];
                    RegistryManager.setButterflyOverdueGraceMinutes(this, chosen);
                    if (settingsModel != null) settingsModel.setButterflyOverdueGraceMinutes(chosen);
                    if (tvButterflyOverdueGraceVal != null) {
                        tvButterflyOverdueGraceVal.setText("Grace Window: " + chosen + " Minutes (Arrival window before auto-archive)");
                    }
                    UiArchitect.showSlideNotificationBanner(this, "Grace Period Configured", "Arrival window set to " + chosen + " minutes past rendezvous", false, 2500, null, null);
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showCustomButterflyOverdueGracePrompt() {
        int current = RegistryManager.getButterflyOverdueGraceMinutes(this);
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        android.widget.FrameLayout container = wrapThemedDialogInput(input, String.valueOf(current), true);

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("Custom Overdue Grace Period")
            .setMessage("Enter grace period in minutes (5 - 1440):")
            .setView(container)
            .setPositiveButton("SAVE", (d, w) -> {
                try {
                    int val = Integer.parseInt(input.getText().toString().trim());
                    if (val >= 5 && val <= 1440) {
                        RegistryManager.setButterflyOverdueGraceMinutes(this, val);
                        if (settingsModel != null) settingsModel.setButterflyOverdueGraceMinutes(val);
                        if (tvButterflyOverdueGraceVal != null) {
                            tvButterflyOverdueGraceVal.setText("Grace Window: " + val + " Minutes (Arrival window before auto-archive)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Grace Period Configured", "Arrival window set to " + val + " minutes past rendezvous", false, 2500, null, null);
                    } else {
                        android.widget.Toast.makeText(this, "Enter value between 5 and 1440 minutes", android.widget.Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception ignored) {}
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showButterflyForegroundSyncDialog() {
        int current = RegistryManager.getButterflyForegroundSyncIntervalSec(this);
        String[] options = {
            "2 Seconds (High precision / Fast motion)",
            "4 Seconds (Standard Balance - Default)",
            "8 Seconds (Battery Saver)",
            "15 Seconds (Low Bandwidth)"
        };
        int[] values = {2, 4, 8, 15};
        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("Foreground Telemetry Cadence")
            .setItems(options, (dialog, which) -> {
                int chosen = values[which];
                RegistryManager.setButterflyForegroundSyncIntervalSec(this, chosen);
                if (settingsModel != null) settingsModel.setButterflyForegroundSyncIntervalSec(chosen);
                if (tvButterflyForegroundSyncVal != null) {
                    tvButterflyForegroundSyncVal.setText("Interval: " + chosen + "s (Active rendezvous GPS motion cadence)");
                }
                UiArchitect.showSlideNotificationBanner(this, "Cadence Configured", "Foreground rendezvous sync set to every " + chosen + " seconds", false, 2500, null, null);
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showButterflyMaxAvailabilityDialog() {
        int current = RegistryManager.getButterflyMaxAvailabilityDays(this);
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        android.widget.FrameLayout container = wrapThemedDialogInput(input, String.valueOf(current), true);

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("Max Availability Days (1 - 30)")
            .setMessage("Set the maximum number of days a Butterfly Meeting Point remains active/available before automated archival and cloud purge.\n\nExchange of tracking telemetry and vectors only occurs during this window.")
            .setView(container)
            .setPositiveButton("SAVE", (d, w) -> {
                try {
                    int val = Integer.parseInt(input.getText().toString().trim());
                    if (val >= 1 && val <= 30) {
                        RegistryManager.setButterflyMaxAvailabilityDays(this, val);
                        if (settingsModel != null) settingsModel.setButterflyMaxAvailabilityDays(val);
                        if (tvButterflyMaxAvailabilityVal != null) {
                            tvButterflyMaxAvailabilityVal.setText("Availability: " + val + " Days (Rendezvous point retention before archival purge)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Retention Window Saved", "Meeting point max availability set to " + val + " days", false, 2500, null, null);
                    } else {
                        android.widget.Toast.makeText(this, "Enter value between 1 and 30 days", android.widget.Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception ex) {
                    android.widget.Toast.makeText(this, "Invalid number", android.widget.Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showButterflyNominalSpeedDialog() {
        float current = RegistryManager.getButterflyNominalSpeedKmh(this);
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        android.widget.FrameLayout container = wrapThemedDialogInput(input, String.valueOf((int) current), true);

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("Nominal Travel Speed (10 - 140 km/h)")
            .setMessage("Set the fallback average speed used to calculate real-time estimated travel time (ETA) when a device is stationary or walking.\n\nRelative to rendezvous distance, dynamically adjusts predicted arrival times.")
            .setView(container)
            .setPositiveButton("SAVE", (d, w) -> {
                try {
                    float val = Float.parseFloat(input.getText().toString().trim());
                    if (val >= 10.0f && val <= 140.0f) {
                        RegistryManager.setButterflyNominalSpeedKmh(this, val);
                        if (settingsModel != null) settingsModel.setButterflyNominalSpeedKmh(val);
                        if (tvButterflyNominalSpeedVal != null) {
                            tvButterflyNominalSpeedVal.setText("Nominal Speed: " + ((int) val) + " km/h (Fallback speed for travel ETA estimation)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Speed Saved", "Nominal travel speed set to " + ((int) val) + " km/h", false, 2500, null, null);
                    } else {
                        android.widget.Toast.makeText(this, "Enter value between 10 and 140 km/h", android.widget.Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception ex) {
                    android.widget.Toast.makeText(this, "Invalid number", android.widget.Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showButterflyApproachWindowDialog() {
        int current = RegistryManager.getButterflyApproachWindowMinutes(this);
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        android.widget.FrameLayout container = wrapThemedDialogInput(input, String.valueOf(current), true);

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("Approach Monitoring Window (15 - 180 min)")
            .setMessage("Set the Time-to-Rendezvous (TTR) window before the scheduled meeting when active approach monitoring begins.\n\nPrior to this window, devices remain in low-cost deep hibernation with zero redundant cloud updates.")
            .setView(container)
            .setPositiveButton("SAVE", (d, w) -> {
                try {
                    int val = Integer.parseInt(input.getText().toString().trim());
                    if (val >= 15 && val <= 180) {
                        RegistryManager.setButterflyApproachWindowMinutes(this, val);
                        if (settingsModel != null) settingsModel.setButterflyApproachWindowMinutes(val);
                        if (tvButterflyApproachWindowVal != null) {
                            tvButterflyApproachWindowVal.setText("TTR Horizon: " + val + " Minutes (Time window to trigger active approach tracking)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Approach Window Saved", "Active approach horizon set to " + val + " minutes", false, 2500, null, null);
                    } else {
                        android.widget.Toast.makeText(this, "Enter value between 15 and 180 minutes", android.widget.Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception ex) {
                    android.widget.Toast.makeText(this, "Invalid number", android.widget.Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    private void showButterflyTacticalRadiusDialog() {
        float current = RegistryManager.getButterflyTacticalRadiusKm(this);
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        android.widget.FrameLayout container = wrapThemedDialogInput(input, String.valueOf((int) current), true);

        showSafeDialog(new android.app.AlertDialog.Builder(this)
            .setTitle("Tactical Quorum Radius (1 - 25 km)")
            .setMessage("Set the proximity radius around the Butterfly Point within which tactical high-velocity vector tracking and live spiderweb lines activate.\n\nOptimizes cellular bandwidth and battery life outside this boundary.")
            .setView(container)
            .setPositiveButton("SAVE", (d, w) -> {
                try {
                    float val = Float.parseFloat(input.getText().toString().trim());
                    if (val >= 1.0f && val <= 25.0f) {
                        RegistryManager.setButterflyTacticalRadiusKm(this, val);
                        if (settingsModel != null) settingsModel.setButterflyTacticalRadiusKm(val);
                        if (tvButterflyTacticalRadiusVal != null) {
                            tvButterflyTacticalRadiusVal.setText("Proximity Radius: " + ((int) val) + " km (Threshold for high-velocity tactical vectors)");
                        }
                        UiArchitect.showSlideNotificationBanner(this, "Tactical Radius Saved", "Proximity radius set to " + ((int) val) + " km", false, 2500, null, null);
                    } else {
                        android.widget.Toast.makeText(this, "Enter value between 1 and 25 km", android.widget.Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception ex) {
                    android.widget.Toast.makeText(this, "Invalid number", android.widget.Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("CANCEL", null)
            );
    }

    // ──────────────────────────────────────────────────────────────────────────
    // 🔐 UNIFIED DEVICE PERMISSIONS & ACCESS CONTROL HUB (OOPS MVC SSOT)
    // ──────────────────────────────────────────────────────────────────────────

    private void buildPermissionsHubCard(LinearLayout content, LinearLayout.LayoutParams btnLp) {
        permissionToggleBindings.clear();
        permissionsHubHeaderView = createSectionHeader(com.jdroidx.jfindme.R.string.title_settings_device_permissions_hub);
        content.addView(permissionsHubHeaderView);

        LinearLayout permCard = new LinearLayout(this);
        permCard.setOrientation(LinearLayout.VERTICAL);

        LinearLayout summaryBox = new LinearLayout(this);
        summaryBox.setOrientation(LinearLayout.VERTICAL);
        UiArchitect.applyCard(this, summaryBox, "CARD_STANDARD");
        int sPad = scale(20);
        summaryBox.setPadding(sPad, sPad, sPad, sPad);

        TextView summaryTitle = new TextView(this);
        summaryTitle.setText("UNIFIED PERMISSION & ACCESS CONTROL STATUS");
        summaryTitle.setTextColor(getTextColor());
        summaryTitle.setTypeface(null, Typeface.BOLD);
        summaryTitle.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_LABEL"));
        summaryBox.addView(summaryTitle);

        tvPermissionsSummaryVal = new TextView(this);
        tvPermissionsSummaryVal.setText(com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.getDynamicSummary(this));
        tvPermissionsSummaryVal.setTextColor(getSecondaryTextColor());
        tvPermissionsSummaryVal.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_MINI"));
        tvPermissionsSummaryVal.setPadding(0, scale(6), 0, scale(14));
        bindingBridge.bindKey(SettingsHierarchyRegistry.CATEGORY_PERMISSIONS, () -> {
            if (tvPermissionsSummaryVal != null) {
                tvPermissionsSummaryVal.setText(com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.getDynamicSummary(this));
            }
        });
        summaryBox.addView(tvPermissionsSummaryVal);

        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setWeightSum(2.0f);

        View grantAllBtn = createIconButton("GRANT MANDATORY", android.R.drawable.ic_menu_myplaces, v -> {
            com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.requestMandatoryBatch(
                this,
                com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.RC_MANDATORY_BATCH
            );
            UiArchitect.showSlideNotificationBanner(this, "Permission Escalation", "Requested core mandatory OS permissions.", false, 2500, null, null);
        });
        View sysAppBtn = createIconButton("OS APP SETTINGS", android.R.drawable.ic_menu_preferences, v ->
            com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.openAppDetailsSettings(this)
        );
        LinearLayout.LayoutParams actLp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        actLp1.setMargins(0, 0, scale(8), 0);
        LinearLayout.LayoutParams actLp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        actLp2.setMargins(scale(8), 0, 0, 0);
        actionRow.addView(grantAllBtn, actLp1);
        actionRow.addView(sysAppBtn, actLp2);
        summaryBox.addView(actionRow);

        permCard.addView(summaryBox, btnLp);

        // 🛡️ Enterprise Default Permission Profile Master Switch
        LinearLayout defaultProfileCard = new LinearLayout(this);
        defaultProfileCard.setOrientation(LinearLayout.HORIZONTAL);
        defaultProfileCard.setGravity(Gravity.CENTER_VERTICAL);
        UiArchitect.applyCard(this, defaultProfileCard, "CARD_STANDARD");
        int dPad = scale(18);
        defaultProfileCard.setPadding(dPad, dPad, dPad, dPad);

        LinearLayout defTextCol = new LinearLayout(this);
        defTextCol.setOrientation(LinearLayout.VERTICAL);
        defTextCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
        defTextCol.setPadding(0, 0, scale(12), 0);

        LinearLayout defTitleRow = new LinearLayout(this);
        defTitleRow.setOrientation(LinearLayout.HORIZONTAL);
        defTitleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvDefTitle = new TextView(this);
        tvDefTitle.setText("DEFAULT PERMISSIONS");
        tvDefTitle.setTextColor(getTextColor());
        tvDefTitle.setTypeface(null, Typeface.BOLD);
        tvDefTitle.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_LABEL"));
        tvDefTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
        defTitleRow.addView(tvDefTitle);

        TextView tvDefBadge = new TextView(this);
        tvDefBadge.setText("RECOMMENDED");
        tvDefBadge.setTextColor(Color.WHITE);
        tvDefBadge.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_TINY"));
        tvDefBadge.setTypeface(null, Typeface.BOLD);
        tvDefBadge.setBackground(getSolidDrawable(Color.parseColor("#2E7D32"), scaleRadius(8)));
        tvDefBadge.setPadding(scale(10), scale(3), scale(10), scale(3));
        LinearLayout.LayoutParams defBadgeLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        defBadgeLp.leftMargin = scale(8);
        defTitleRow.addView(tvDefBadge, defBadgeLp);
        defTextCol.addView(defTitleRow);

        TextView tvDefDesc = new TextView(this);
        tvDefDesc.setText("Applies lean, battery-optimized baseline (Coarse Location, Telephony & Background Doze). Keeps Camera, Media, Precise GPS & Admin OFF until needed.");
        tvDefDesc.setTextColor(getSecondaryTextColor());
        tvDefDesc.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_MINI"));
        tvDefDesc.setPadding(0, scale(4), 0, scale(4));
        defTextCol.addView(tvDefDesc);

        masterDefaultPermStatusTv = new TextView(this);
        masterDefaultPermStatusTv.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_MINI"));
        masterDefaultPermStatusTv.setTypeface(null, Typeface.BOLD);
        defTextCol.addView(masterDefaultPermStatusTv);

        defaultProfileCard.addView(defTextCol);

        masterDefaultPermSwitch = new androidx.appcompat.widget.SwitchCompat(this);
        masterDefaultPermSwitch.setOnCheckedChangeListener((btn, isChecked) -> {
            if (isRefreshingPermissionToggles) return;
            if (isChecked) {
                com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.applyDefaultPermissions(this);
                UiArchitect.showSlideNotificationBanner(this, "Default Permissions Applied", "All 22 gates and ACLs restored to enterprise recommended defaults.", false, 2500, null, null);
                refreshPermissionToggleStates();
            } else {
                com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.setCustomProfileOverride(this, true);
                if (masterDefaultPermStatusTv != null) {
                    masterDefaultPermStatusTv.setText("🟡 CUSTOM CONFIGURATION • Individual permissions customized");
                    masterDefaultPermStatusTv.setTextColor(Color.parseColor("#D97706"));
                }
                refreshPermissionToggleStates();
            }
        });
        defaultProfileCard.setOnClickListener(v -> masterDefaultPermSwitch.toggle());
        defaultProfileCard.addView(masterDefaultPermSwitch);

        permCard.addView(defaultProfileCard, btnLp);

        // 🔍 Interactive Filter Bar ([🌟 ALL (22)] | [🔒 ESSENTIAL (2)] | [🛡️ BACKGROUND (5)] | [⭐ RECOMMENDED (6)] | [✨ EXTRA (9)])
        android.widget.HorizontalScrollView filterScroll = new android.widget.HorizontalScrollView(this);
        filterScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout filterBar = new LinearLayout(this);
        filterBar.setOrientation(LinearLayout.HORIZONTAL);
        filterBar.setPadding(0, scale(10), 0, scale(12));
        filterScroll.addView(filterBar);

        TextView[] pills = new TextView[5];
        String[] pillLabels = new String[] {
            "🌟 ALL (22)",
            "🔒 ESSENTIAL (2)",
            "🛡️ BACKGROUND (5)",
            "⭐ RECOMMENDED (6)",
            "✨ EXTRA (9)"
        };

        // 📦 The 4 Grouped Section Containers
        LinearLayout sec1Card = new LinearLayout(this);
        sec1Card.setOrientation(LinearLayout.VERTICAL);
        sec1Card.addView(PreferenceViewFactory.createSubSectionHeader(this, "🔒 1. ESSENTIAL APP REQUIREMENTS (Must Stay ON)"));
        TextView tvSec1Sub = new TextView(this);
        tvSec1Sub.setText("These 2 basic permissions are required for jFindMe to locate this device.");
        tvSec1Sub.setTextColor(getSecondaryTextColor());
        tvSec1Sub.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_MINI"));
        tvSec1Sub.setPadding(scale(10), 0, scale(10), scale(8));
        sec1Card.addView(tvSec1Sub);
        appendUserFacingSectionGroup(sec1Card, com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.UserFacingTier.ESSENTIAL_MANDATORY, btnLp);

        LinearLayout sec2Card = new LinearLayout(this);
        sec2Card.setOrientation(LinearLayout.VERTICAL);
        sec2Card.addView(PreferenceViewFactory.createSubSectionHeader(this, "🛡️ 2. 24/7 BACKGROUND PROTECTION"));
        TextView tvSec2Sub = new TextView(this);
        tvSec2Sub.setText("Keeps location tracking alive when your phone screen locks or turns off.");
        tvSec2Sub.setTextColor(getSecondaryTextColor());
        tvSec2Sub.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_MINI"));
        tvSec2Sub.setPadding(scale(10), 0, scale(10), scale(8));
        sec2Card.addView(tvSec2Sub);
        appendUserFacingSectionGroup(sec2Card, com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.UserFacingTier.BACKGROUND_PROTECTION, btnLp);

        LinearLayout sec3Card = new LinearLayout(this);
        sec3Card.setOrientation(LinearLayout.VERTICAL);
        sec3Card.addView(PreferenceViewFactory.createSubSectionHeader(this, "⭐ 3. RECOMMENDED SAFETY FEATURES (Default ON)"));
        TextView tvSec3Sub = new TextView(this);
        tvSec3Sub.setText("Turned ON by default to keep you and your family safe, connected, and alerted.");
        tvSec3Sub.setTextColor(getSecondaryTextColor());
        tvSec3Sub.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_MINI"));
        tvSec3Sub.setPadding(scale(10), 0, scale(10), scale(8));
        sec3Card.addView(tvSec3Sub);
        appendUserFacingSectionGroup(sec3Card, com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.UserFacingTier.SAFETY_RECOMMENDED, btnLp);

        LinearLayout sec4Card = new LinearLayout(this);
        sec4Card.setOrientation(LinearLayout.VERTICAL);
        sec4Card.addView(PreferenceViewFactory.createSubSectionHeader(this, "✨ 4. EXTRA FEATURES & SENSORS (On-Demand)"));
        TextView tvSec4Sub = new TextView(this);
        tvSec4Sub.setText("Optional features you can turn on whenever you need them.");
        tvSec4Sub.setTextColor(getSecondaryTextColor());
        tvSec4Sub.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_MINI"));
        tvSec4Sub.setPadding(scale(10), 0, scale(10), scale(8));
        sec4Card.addView(tvSec4Sub);
        appendUserFacingSectionGroup(sec4Card, com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.UserFacingTier.EXTRA_FEATURES, btnLp);

        // Store references for direct navigation
        permissionFilterPills = pills;
        sec1CardRef = sec1Card;
        sec2CardRef = sec2Card;
        sec3CardRef = sec3Card;
        sec4CardRef = sec4Card;

        // Filter click routing
        for (int i = 0; i < 5; i++) {
            final int filterIdx = i;
            TextView p = new TextView(this);
            p.setText(pillLabels[i]);
            p.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_MINI"));
            p.setTypeface(null, Typeface.BOLD);
            p.setPadding(scale(16), scale(8), scale(16), scale(8));
            LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            pLp.rightMargin = scale(8);
            p.setLayoutParams(pLp);
            pills[i] = p;

            p.setOnClickListener(v -> selectPermissionFilter(filterIdx));
            filterBar.addView(p);
        }

        // Set default filter state to ALL
        selectPermissionFilter(0);

        permCard.addView(filterScroll, btnLp);
        permCard.addView(sec1Card);
        permCard.addView(sec2Card);
        permCard.addView(sec3Card);
        permCard.addView(sec4Card);

        content.addView(permCard, getCardParams());
        refreshPermissionToggleStates();
    }

    private void appendUserFacingSectionGroup(
            LinearLayout parent,
            com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.UserFacingTier userTier,
            LinearLayout.LayoutParams btnLp) {
        for (com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.PermissionGateSpec spec :
                com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.getSpecsByUserFacingTier(userTier)) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            UiArchitect.applyCard(this, row, "CARD_STANDARD");
            int pad = scale(18);
            row.setPadding(pad, pad, pad, pad);

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
            textCol.setPadding(0, 0, scale(12), 0);

            LinearLayout titleBadgeRow = new LinearLayout(this);
            titleBadgeRow.setOrientation(LinearLayout.HORIZONTAL);
            titleBadgeRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView tvTitle = new TextView(this);
            tvTitle.setText(spec.getTitle());
            tvTitle.setTextColor(getTextColor());
            tvTitle.setTypeface(null, Typeface.BOLD);
            tvTitle.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_LABEL"));
            tvTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
            titleBadgeRow.addView(tvTitle);

            TextView tvBadge = new TextView(this);
            tvBadge.setText(spec.getBadge());
            tvBadge.setTextColor(Color.WHITE);
            tvBadge.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_TINY"));
            tvBadge.setTypeface(null, Typeface.BOLD);
            int badgeColor;
            switch (userTier) {
                case ESSENTIAL_MANDATORY: badgeColor = Color.parseColor("#C62828"); break;
                case BACKGROUND_PROTECTION: badgeColor = Color.parseColor("#E65100"); break;
                case SAFETY_RECOMMENDED: badgeColor = Color.parseColor("#2E7D32"); break;
                default: badgeColor = Color.parseColor("#1565C0"); break;
            }
            tvBadge.setBackground(getSolidDrawable(badgeColor, scaleRadius(8)));
            tvBadge.setPadding(scale(10), scale(3), scale(10), scale(3));
            LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            badgeLp.leftMargin = scale(8);
            titleBadgeRow.addView(tvBadge, badgeLp);
            textCol.addView(titleBadgeRow);

            TextView tvDesc = new TextView(this);
            tvDesc.setText(spec.getDescription());
            tvDesc.setTextColor(getSecondaryTextColor());
            tvDesc.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_MINI"));
            tvDesc.setPadding(0, scale(4), 0, scale(4));
            textCol.addView(tvDesc);

            TextView tvStatus = new TextView(this);
            tvStatus.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_MINI"));
            tvStatus.setTypeface(null, Typeface.BOLD);
            textCol.addView(tvStatus);

            row.addView(textCol);

            androidx.appcompat.widget.SwitchCompat toggle = new androidx.appcompat.widget.SwitchCompat(this);
            PermissionToggleBinding binding = new PermissionToggleBinding(spec, toggle, tvStatus);
            permissionToggleBindings.add(binding);

            toggle.setOnCheckedChangeListener((btn, isChecked) -> {
                if (isRefreshingPermissionToggles) return;
                handlePermissionToggleAction(binding, isChecked);
            });
            row.setOnClickListener(v -> toggle.toggle());
            row.addView(toggle);
            parent.addView(row, btnLp);
        }
    }

    private void handlePermissionToggleAction(PermissionToggleBinding binding, boolean targetChecked) {
        com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.handleGateToggleWithConfirmation(
            this,
            binding.spec.getKey(),
            targetChecked,
            this::refreshPermissionToggleStates
        );
    }

    private void refreshPermissionToggleStates() {
        isRefreshingPermissionToggles = true;
        try {
            if (!permissionToggleBindings.isEmpty()) {
                for (PermissionToggleBinding binding : permissionToggleBindings) {
                    com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.PermissionGateSpec spec = binding.spec;
                    boolean active = com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.isEffectiveGateActive(this, spec.getKey());
                    boolean osGranted = active || com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.isOsGateGranted(this, spec.getKey());
                    binding.toggleSwitch.setChecked(active);

                    if (spec.getTier() == com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.PermissionTier.IN_APP_ACL) {
                        binding.tvStatus.setText(active ? "🟢 ON • Active for family sharing" : "🟡 OFF • Sharing paused");
                        binding.tvStatus.setTextColor(active ? Color.parseColor("#2E7D32") : Color.parseColor("#D97706"));
                    } else if (active) {
                        binding.tvStatus.setText("🟢 ON • Permission active");
                        binding.tvStatus.setTextColor(Color.parseColor("#2E7D32"));
                    } else if (osGranted) {
                        binding.tvStatus.setText("🟡 PAUSED BY YOU (Allowed in phone settings)");
                        binding.tvStatus.setTextColor(Color.parseColor("#D97706"));
                    } else {
                        binding.tvStatus.setText(spec.isMandatory()
                            ? "🔴 REQUIRED • Tap to allow"
                            : "🟡 OFF • Tap to turn on");
                        binding.tvStatus.setTextColor(spec.isMandatory() ? Color.parseColor("#D32F2F") : Color.parseColor("#757575"));
                    }
                }
            }

            int mandatoryTotal = 0;
            int mandatoryActive = 0;
            for (com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.PermissionGateSpec spec :
                    com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.getAllPermissionSpecs()) {
                if (spec.isMandatory() && spec.getTier() != com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.PermissionTier.IN_APP_ACL) {
                    mandatoryTotal++;
                    if (com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.isEffectiveGateActive(this, spec.getKey())) {
                        mandatoryActive++;
                    }
                }
            }
            if (tvPermissionsSummaryVal != null) {
                tvPermissionsSummaryVal.setText(com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.getDynamicSummary(this));
            }
            if (badgePermissionsTv != null) {
                badgePermissionsTv.setText(mandatoryActive + "/" + mandatoryTotal + " MANDATORY");
            }

            boolean isDefaultActive = com.jdroidx.jfindme.engine.permission.ProfilePermissionsManager.isDefaultPermissionsActive(this);
            if (masterDefaultPermSwitch != null) {
                masterDefaultPermSwitch.setChecked(isDefaultActive);
            }
            if (masterDefaultPermStatusTv != null) {
                masterDefaultPermStatusTv.setText(isDefaultActive
                    ? "🟢 DEFAULT PROFILE ACTIVE • Standard enterprise baseline active"
                    : "🟡 CUSTOM CONFIGURATION • One or more gates customized");
                masterDefaultPermStatusTv.setTextColor(isDefaultActive
                    ? Color.parseColor("#2E7D32")
                    : Color.parseColor("#D97706"));
            }

            bindingBridge.notifyKeyChanged(SettingsHierarchyRegistry.CATEGORY_PERMISSIONS);
        } finally {
            isRefreshingPermissionToggles = false;
        }
    }

}
