package com.jdroidx.jfindme.ui.management;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.CircleOptions;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import com.jdroidx.jfindme.data.local.tables.ButterflyPointDeviceMapTable;
import com.jdroidx.jfindme.data.model.ButterflyPoint;
import com.jdroidx.jfindme.data.model.UserLocation;
import com.jdroidx.jfindme.data.repository.DeviceRepository;
import com.jdroidx.jfindme.engine.map.ButterflyPointEngine;
import com.jdroidx.jfindme.ui.base.BaseActivityJava;
import com.jdroidx.jfindme.ui.base.UiArchitect;
import com.jdroidx.jfindme.ui.base.UiScalingMatrixTable;
import com.jdroidx.jfindme.ui.map.MapActivity;
import com.jdroidx.jfindme.utils.AngelLoader;
import com.jdroidx.jfindme.utils.DeviceIdentityHelper;
import com.jdroidx.jfindme.utils.RegistryManager;
import com.jdroidx.jfindme.utils.ReverseGeocodeEngine;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 🦋 ButterflyPointActivity (OOPS MVC View Layer)
 * Dedicated full-screen page replacing the monolithic ButterflyPointDialog popup.
 *
 * [Variables] viewModel, googleMap, activeContainer, studioPeersContainer, archivedContainer, etPointName, etAddress, selectedLat, selectedLng, selectedDurationMin, selectedRadiusMeters, selectedPeerIds
 * [Constants] ID_MAP_FRAGMENT = 3001, DURATIONS_MIN, RADII_M
 * [Dependencies] ButterflyPointViewModel, ButterflyPointEngine, DeviceRepository, UiArchitect, ReverseGeocodeEngine
 * [Integration Points] MapActivity, ButterflyPointDialog, AndroidManifest.xml
 */
public class ButterflyPointActivity extends BaseActivityJava implements OnMapReadyCallback {

    private static final int ID_MAP_FRAGMENT = 3001;
    private static final int[] DURATIONS_MIN = {30, 60, 120, 240};
    private static final double[] RADII_M = {50.0, 100.0, 250.0, 500.0};

    private ButterflyPointViewModel viewModel;
    private GoogleMap googleMap;
    private ScrollView mainScrollView;

    private LinearLayout activeContainer;
    private LinearLayout studioPeersContainer;
    private LinearLayout archivedContainer;
    private EditText etPointName;
    private EditText etAddress;
    private TextView tvCoordBadge;
    private TextView btnPickDateTime;
    private final Calendar scheduleCal = Calendar.getInstance();

    private double selectedLat = 0.0;
    private double selectedLng = 0.0;
    private int selectedDurationMin = 60;
    private double selectedRadiusMeters = 100.0;

    private String preselectedTargetUid = null;
    private String preselectedTargetName = null;
    private final Set<String> selectedPeerIds = new HashSet<>();
    private final List<TextView> durationChips = new ArrayList<>();
    private final List<TextView> radiusChips = new ArrayList<>();

    private final android.content.BroadcastReceiver butterflyStateReceiver = new android.content.BroadcastReceiver() {
        @Override
        public void onReceive(android.content.Context context, Intent intent) {
            if (viewModel != null && !isFinishing()) {
                viewModel.loadAllData(ButterflyPointActivity.this);
            }
        }
    };

    @Override
    protected void onResume() {
        super.onResume();
        if (viewModel != null) {
            viewModel.loadAllData(this);
        }
    }

    @Override
    protected View createLayout() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getPrimaryColor());

        // --- HEADER (SSOT Unified Standard Header with 3D Back Triangle) ---
        LinearLayout header = UiArchitect.createStandardScreenHeader(
                this,
                "BUTTERFLY POINT",
                "Shared Rendezvous Hub & Live Telemetry",
                v -> getOnBackPressedDispatcher().onBackPressed());

        root.addView(header);

        // --- SCROLLABLE BODY ---
        mainScrollView = new ScrollView(this);
        mainScrollView.setClipToPadding(false);
        mainScrollView.setClipChildren(false);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setClipToPadding(false);
        content.setClipChildren(false);
        int hPad = getResponsivePaddingQuota();
        int hSideGap = UiScalingMatrixTable.getUniversalGap(UiArchitect.getStage(this));
        content.setPadding(hSideGap, hSideGap, hSideGap, hPad * 5);

        // --- LAYER 1: MINI MAP PIN PICKER ---
        LinearLayout mapCard = new LinearLayout(this);
        mapCard.setOrientation(LinearLayout.VERTICAL);
        UiArchitect.applyCardWithOverride(this, mapCard, "CARD_STANDARD", 1.2f);

        FrameLayout mapStack = new FrameLayout(this);
        FrameLayout mapContainer = new FrameLayout(this);
        mapContainer.setId(ID_MAP_FRAGMENT);

        FrameLayout gestureMembrane = new FrameLayout(this);
        gestureMembrane.setOnTouchListener((v, event) -> {
            if (event.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                mainScrollView.requestDisallowInterceptTouchEvent(true);
            } else if (event.getAction() == android.view.MotionEvent.ACTION_UP
                    || event.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                mainScrollView.requestDisallowInterceptTouchEvent(false);
            }
            return false;
        });
        mapContainer.addView(gestureMembrane, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        mapStack.addView(mapContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, scale(460)));

        LinearLayout coordWrap = new LinearLayout(this);
        coordWrap.setGravity(Gravity.CENTER);
        coordWrap.setPadding(0, 0, 0, scale(14));

        tvCoordBadge = new TextView(this);
        tvCoordBadge.setTextColor(getGradientOverlayText());
        tvCoordBadge.setBackground(createPopupBackground());
        tvCoordBadge.setPadding(scale(28), scale(10), scale(28), scale(10));
        UiArchitect.applyText(this, tvCoordBadge, "TEXT_MINI");
        tvCoordBadge.setTypeface(null, Typeface.BOLD);
        tvCoordBadge.setText("TAP MAP TO SET RENDEZVOUS PIN");
        coordWrap.addView(tvCoordBadge);

        FrameLayout.LayoutParams coordLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        coordLp.gravity = Gravity.BOTTOM;
        mapStack.addView(coordWrap, coordLp);
        mapCard.addView(mapStack);

        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(0, 0, 0, hPad * 2);
        content.addView(mapCard, cardLp);

        // --- LAYER 2: ACTIVE BUTTERFLY POINTS ---
        content.addView(createSectionHeader("ACTIVE BUTTERFLY POINTS"));
        activeContainer = new LinearLayout(this);
        activeContainer.setOrientation(LinearLayout.VERTICAL);
        content.addView(activeContainer);

        // --- LAYER 3: CREATE NEW BUTTERFLY POINT STUDIO ---
        content.addView(createSectionHeader("CREATE NEW BUTTERFLY POINT"));
        LinearLayout studioCard = new LinearLayout(this);
        studioCard.setOrientation(LinearLayout.VERTICAL);
        UiArchitect.applyCardWithOverride(this, studioCard, "CARD_STANDARD", 1.0f);
        studioCard.setPadding(hPad, hPad, hPad, hPad);

        etPointName = createStyledInput("Point Title (e.g. Home Meetup, School Gate)");
        studioCard.addView(etPointName);

        LinearLayout addrRow = new LinearLayout(this);
        addrRow.setOrientation(LinearLayout.HORIZONTAL);
        addrRow.setGravity(Gravity.CENTER_VERTICAL);
        addrRow.setPadding(0, scale(14), 0, scale(10));

        etAddress = createStyledInput("Search address or tap map...");
        addrRow.addView(etAddress, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView btnSearchAddr = createPillButton("FIND", getGradientStart(), getGradientOverlayText(), v -> resolveAddressQuery());
        LinearLayout.LayoutParams findLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        findLp.setMargins(scale(12), 0, 0, 0);
        addrRow.addView(btnSearchAddr, findLp);
        studioCard.addView(addrRow);

        LinearLayout gpsPresetRow = new LinearLayout(this);
        gpsPresetRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams gpsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gpsLp.setMargins(0, scale(8), 0, scale(18));

        TextView btnMyGps = createPillButton("📍 MY GPS", getCardColor(), getGradientStart(), v -> snapToCurrentUserGps());
        LinearLayout.LayoutParams myGpsLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        myGpsLp.setMargins(0, 0, scale(6), 0);
        gpsPresetRow.addView(btnMyGps, myGpsLp);

        TextView btnPeerGps = createPillButton("👥 PEER GPS", getCardColor(), getGradientStart(), v -> snapToPeerGps());
        LinearLayout.LayoutParams peerGpsLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        peerGpsLp.setMargins(scale(6), 0, 0, 0);
        gpsPresetRow.addView(btnPeerGps, peerGpsLp);
        studioCard.addView(gpsPresetRow, gpsLp);

        // Date & Time Selector
        studioCard.addView(createSubLabel("MEETING DATE & TIME"));
        scheduleCal.setTimeInMillis(System.currentTimeMillis() + 3600_000L);
        btnPickDateTime = createPillButton("📅 " + formatScheduleLabel(), getCardColor(), getTextColor(), v -> openDateTimePicker());
        LinearLayout.LayoutParams dtLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dtLp.setMargins(0, scale(8), 0, scale(18));
        studioCard.addView(btnPickDateTime, dtLp);

        // Duration Selector Row
        studioCard.addView(createSubLabel("RENDEZVOUS DURATION"));
        LinearLayout durRow = new LinearLayout(this);
        durRow.setOrientation(LinearLayout.HORIZONTAL);
        durRow.setPadding(0, scale(8), 0, scale(18));
        durationChips.clear();
        for (int min : DURATIONS_MIN) {
            String lbl = min >= 60 ? (min / 60) + "h" : (min + "m");
            TextView chip = createFilterChip(lbl, min == selectedDurationMin);
            chip.setOnClickListener(v -> {
                selectedDurationMin = min;
                refreshChipStyles(durationChips, DURATIONS_MIN, selectedDurationMin);
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
            clp.setMargins(scale(4), 0, scale(4), 0);
            durRow.addView(chip, clp);
            durationChips.add(chip);
        }
        studioCard.addView(durRow);

        // Arrival Radius Selector Row
        studioCard.addView(createSubLabel("ARRIVAL RADIUS"));
        LinearLayout radRow = new LinearLayout(this);
        radRow.setOrientation(LinearLayout.HORIZONTAL);
        radRow.setPadding(0, scale(8), 0, scale(18));
        radiusChips.clear();
        for (double r : RADII_M) {
            TextView chip = createFilterChip(((int) r) + "m", r == selectedRadiusMeters);
            chip.setOnClickListener(v -> {
                selectedRadiusMeters = r;
                refreshRadiusChipStyles();
                renderMapPreviewPin();
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
            clp.setMargins(scale(4), 0, scale(4), 0);
            radRow.addView(chip, clp);
            radiusChips.add(chip);
        }
        studioCard.addView(radRow);

        // Connected Peers Checklist
        studioCard.addView(createSubLabel("INVITE CONNECTED DEVICES"));
        studioPeersContainer = new LinearLayout(this);
        studioPeersContainer.setOrientation(LinearLayout.VERTICAL);
        studioPeersContainer.setPadding(0, scale(6), 0, scale(18));
        studioCard.addView(studioPeersContainer);

        TextView btnDispatch = createPillButton("🦋 LAUNCH BUTTERFLY POINT", getGradientStart(), getGradientOverlayText(), v -> dispatchPoint());
        studioCard.addView(btnDispatch);

        content.addView(studioCard, cardLp);

        // --- LAYER 4: PAST ARCHIVES ---
        content.addView(createSectionHeader("PAST RENDEZVOUS ARCHIVES"));
        archivedContainer = new LinearLayout(this);
        archivedContainer.setOrientation(LinearLayout.VERTICAL);
        content.addView(archivedContainer);

        mainScrollView.addView(content);
        root.addView(mainScrollView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));
        return root;
    }

    @Override
    protected void setupLogic() {
        viewModel = new ViewModelProvider(this).get(ButterflyPointViewModel.class);

        Intent intent = getIntent();
        if (intent != null && intent.hasExtra("TARGET_LAT")) {
            preselectedTargetUid = intent.getStringExtra("TARGET_UID");
            if (preselectedTargetUid == null) preselectedTargetUid = intent.getStringExtra("target_uid");
            preselectedTargetName = intent.getStringExtra("TARGET_NAME");
            if (preselectedTargetName == null) preselectedTargetName = intent.getStringExtra("target_name");
            double lat = intent.getDoubleExtra("TARGET_LAT", 0.0);
            double lng = intent.getDoubleExtra("TARGET_LNG", 0.0);
            if (lat != 0.0 || lng != 0.0) {
                selectedLat = lat;
                selectedLng = lng;
                updateCoordBadge();
            }
            if (preselectedTargetUid != null && !preselectedTargetUid.isEmpty()) {
                selectedPeerIds.add(DeviceIdentityHelper.toCanonicalAgentId(preselectedTargetUid));
                if (preselectedTargetName != null && !preselectedTargetName.isEmpty() && etPointName != null) {
                    etPointName.setText("Meetup with " + preselectedTargetName);
                }
            }
            intent.removeExtra("TARGET_LAT");
            intent.removeExtra("TARGET_LNG");
            intent.removeExtra("TARGET_UID");
            intent.removeExtra("target_uid");
            intent.removeExtra("TARGET_NAME");
            intent.removeExtra("target_name");
        }

        if (selectedLat == 0.0 && selectedLng == 0.0) {
            snapToCurrentUserGps();
        }

        viewModel.getActivePoints().observe(this, this::renderActivePoints);
        viewModel.getArchivedPoints().observe(this, this::renderArchivedPoints);
        viewModel.getPeers().observe(this, this::renderPeerCheckboxes);

        viewModel.loadAllData(this);

        // Sync defaults from Settings (RegistryManager)
        double regRadius = RegistryManager.getButterflyArrivalRadius(this);
        if (regRadius > 0) {
            double bestRadius = RADII_M[0];
            double minDiff = Math.abs(regRadius - bestRadius);
            for (double r : RADII_M) {
                double diff = Math.abs(regRadius - r);
                if (diff < minDiff) {
                    minDiff = diff;
                    bestRadius = r;
                }
            }
            selectedRadiusMeters = bestRadius;
            refreshRadiusChipStyles();
        }
        int regExpiryHours = RegistryManager.getButterflyExpiryHours(this);
        if (regExpiryHours > 0) {
            int regMin = regExpiryHours * 60;
            int bestMin = DURATIONS_MIN[0];
            int minDiff = Math.abs(regMin - bestMin);
            for (int m : DURATIONS_MIN) {
                int diff = Math.abs(regMin - m);
                if (diff < minDiff) {
                    minDiff = diff;
                    bestMin = m;
                }
            }
            selectedDurationMin = bestMin;
            refreshChipStyles(durationChips, DURATIONS_MIN, selectedDurationMin);
        }

        if (!isFinishing() && !isDestroyed()) {
            SupportMapFragment oldFrag = (SupportMapFragment) getSupportFragmentManager().findFragmentById(ID_MAP_FRAGMENT);
            if (oldFrag != null) {
                getSupportFragmentManager().beginTransaction().remove(oldFrag).commitAllowingStateLoss();
            }
            SupportMapFragment mapFragment = SupportMapFragment.newInstance();
            getSupportFragmentManager().beginTransaction().add(ID_MAP_FRAGMENT, mapFragment).commitAllowingStateLoss();
            mapFragment.getMapAsync(this);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        android.content.IntentFilter filter = new android.content.IntentFilter("com.jdroidx.jfindme.ACTION_BUTTERFLY_STATE_CHANGED");
        com.jdroidx.jfindme.platform.PlatformCompatibilityGateway.registerReceiverCompat(this, butterflyStateReceiver, filter, false);
    }

    @Override
    protected void onStop() {
        super.onStop();
        try {
            unregisterReceiver(butterflyStateReceiver);
        } catch (IllegalArgumentException ignored) {}
    }

    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        this.googleMap = map;
        googleMap.getUiSettings().setZoomControlsEnabled(true);
        googleMap.setOnMapClickListener(latLng -> {
            selectedLat = latLng.latitude;
            selectedLng = latLng.longitude;
            updateCoordBadge();
            renderMapPreviewPin();
            ReverseGeocodeEngine.resolveAddress(this, selectedLat, selectedLng, addr -> {
                if (addr != null && !addr.isEmpty() && etAddress != null) {
                    etAddress.setText(addr);
                }
            });
        });
        renderMapPreviewPin();
    }

    private void renderMapPreviewPin() {
        if (googleMap == null || (selectedLat == 0.0 && selectedLng == 0.0)) return;
        googleMap.clear();
        LatLng pos = new LatLng(selectedLat, selectedLng);
        googleMap.addMarker(new MarkerOptions().position(pos).title("Butterfly Point Target"));
        googleMap.addCircle(new CircleOptions()
                .center(pos)
                .radius(selectedRadiusMeters)
                .strokeColor(getGradientStart())
                .strokeWidth(4f)
                .fillColor(Color.argb(45, Color.red(getGradientStart()), Color.green(getGradientStart()), Color.blue(getGradientStart()))));
        googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(pos, 15.5f));
    }

    private void snapToCurrentUserGps() {
        String selfId = DeviceIdentityHelper.getOrGenerateAgentId(this);
        java.util.Map<String, Object> loc = DeviceRepository.getInstance(this).getLatestHistoricalLocation(selfId);
        if (loc != null) {
            Object latObj = loc.get("lat");
            Object lngObj = loc.get("lng");
            double lat = (latObj instanceof Number) ? ((Number) latObj).doubleValue() : 0.0;
            double lng = (lngObj instanceof Number) ? ((Number) lngObj).doubleValue() : 0.0;
            if (lat != 0.0 || lng != 0.0) {
                selectedLat = lat;
                selectedLng = lng;
                updateCoordBadge();
                renderMapPreviewPin();
                ReverseGeocodeEngine.resolveAddress(this, selectedLat, selectedLng, addr -> {
                    if (addr != null && !addr.isEmpty() && etAddress != null) {
                        etAddress.setText(addr);
                    }
                });
            }
        }
    }

    private void resolveAddressQuery() {
        String query = etAddress != null ? etAddress.getText().toString().trim() : "";
        if (query.isEmpty()) {
            Toast.makeText(this, "Enter an address or landmark first", Toast.LENGTH_SHORT).show();
            return;
        }
        new Thread(() -> {
            try {
                android.location.Geocoder geocoder = new android.location.Geocoder(this, Locale.getDefault());
                List<android.location.Address> list = geocoder.getFromLocationName(query, 1);
                if (list != null && !list.isEmpty()) {
                    android.location.Address match = list.get(0);
                    runOnUiThread(() -> {
                        selectedLat = match.getLatitude();
                        selectedLng = match.getLongitude();
                        updateCoordBadge();
                        renderMapPreviewPin();
                    });
                } else {
                    runOnUiThread(() -> Toast.makeText(this, "Location not found", Toast.LENGTH_SHORT).show());
                }
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "Geocoder unavailable", Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

    private void dispatchPoint() {
        kotlin.Pair<Boolean, String> gate = ButterflyPointEngine.canCreateButterflyPoint(this);
        if (!gate.getFirst()) {
            UiArchitect.showValidationDialog(this, "Cannot Create Point", gate.getSecond(), null);
            return;
        }
        if (selectedLat == 0.0 && selectedLng == 0.0) {
            UiArchitect.showValidationDialog(this, "Location Required", "Please tap the map, search an address, or use your current GPS location.", null);
            return;
        }
        if (selectedPeerIds.isEmpty()) {
            UiArchitect.showValidationDialog(this, "Select Peer", "Please select at least one connected device to share this Butterfly Point with.", null);
            return;
        }

        String title = etPointName != null ? etPointName.getText().toString().trim() : "";
        if (title.isEmpty()) title = "Butterfly Meetup";
        String address = etAddress != null ? etAddress.getText().toString().trim() : "Pinned Coordinate";

        long now = System.currentTimeMillis();
        long schedTs = scheduleCal.getTimeInMillis();
        if (schedTs <= now) {
            UiArchitect.showValidationDialog(this, "Invalid Meeting Time", "Meeting date & time must be in the future.", null);
            return;
        }
        int maxDays = RegistryManager.getButterflyMaxAvailabilityDays(this);
        long maxHorizonMs = now + (maxDays * 24L * 3600L * 1000L);
        if (schedTs > maxHorizonMs) {
            UiArchitect.showValidationDialog(this, "Horizon Exceeded", "Meeting time cannot exceed " + maxDays + " days.", null);
            return;
        }

        // Duplicate Active Anchor Check
        List<ButterflyPoint> existingPts = viewModel != null ? viewModel.getActivePoints().getValue() : null;
        if (existingPts != null) {
            for (ButterflyPoint existingPt : existingPts) {
                double dMeters = ButterflyPointEngine.calculateHaversineDistance(
                        existingPt.getLat(), existingPt.getLng(), selectedLat, selectedLng);
                if (dMeters < Math.max(50.0, selectedRadiusMeters)) {
                    UiArchitect.showValidationDialog(this, "Duplicate Butterfly Point",
                            "An active Butterfly Point (\"" + existingPt.getPointName() + "\") already exists within " + ((int) dMeters) + "m.", null);
                    return;
                }
            }
        }

        // Max Distance Safety Guard
        String selfId = DeviceIdentityHelper.getOrGenerateAgentId(this);
        UserLocation myLoc = DeviceRepository.getInstance(this).getDeviceLatestLocation(selfId);
        if (myLoc != null && (myLoc.getLatitude() != 0.0 || myLoc.getLongitude() != 0.0)) {
            double distMeters = ButterflyPointEngine.calculateHaversineDistance(
                    myLoc.getLatitude(), myLoc.getLongitude(), selectedLat, selectedLng);
            double maxDistKm = RegistryManager.getButterflyMaxDistanceKm(this);
            if (maxDistKm > 0 && distMeters > (maxDistKm * 1000.0)) {
                UiArchitect.showValidationDialog(this, "Distance Exceeds Limit",
                        "Selected point is " + ButterflyPointEngine.formatDistance(distMeters, false)
                                + " away, exceeding the configured max distance of " + ((int) maxDistKm) + " km.", null);
                return;
            }
        }

        long expiry = Math.min(maxHorizonMs, schedTs + (selectedDurationMin * 60L * 1000L));
        String pointId = "BP_" + now;
        String nowStr = String.valueOf(now);

        ButterflyPoint point = new ButterflyPoint();
        point.setPointId(pointId);
        point.setCreatorDeviceId(selfId);
        point.setCreatorName(com.jdroidx.jfindme.utils.RegistryManager.getUserNickname(this));
        point.setPointName(title);
        point.setAddress(address);
        point.setLat(selectedLat);
        point.setLng(selectedLng);
        point.setRendezvousTimestamp(schedTs);
        point.setExpiryTimestamp(expiry);
        point.setArrivalRadiusMeters(selectedRadiusMeters);
        point.setIconType("BUTTERFLY_STANDARD");
        point.setActive(true);
        point.setArchived(false);
        point.setCreatedAt(nowStr);
        point.setUpdatedAt(nowStr);

        AngelLoader.show(this);
        AngelLoader.setStatus(this, "Dispatching Butterfly Point...");
        ButterflyPointEngine.dispatchButterflyPoint(
                this,
                point,
                new ArrayList<>(selectedPeerIds),
                () -> {
                    runOnUiThread(() -> {
                        AngelLoader.hide(this);
                        Toast.makeText(this, "🦋 Butterfly Point Dispatched!", Toast.LENGTH_SHORT).show();
                        viewModel.loadAllData(this);

        // Sync defaults from Settings (RegistryManager)
        double regRadius = RegistryManager.getButterflyArrivalRadius(this);
        if (regRadius > 0) {
            double bestRadius = RADII_M[0];
            double minDiff = Math.abs(regRadius - bestRadius);
            for (double r : RADII_M) {
                double diff = Math.abs(regRadius - r);
                if (diff < minDiff) {
                    minDiff = diff;
                    bestRadius = r;
                }
            }
            selectedRadiusMeters = bestRadius;
            refreshRadiusChipStyles();
        }
        int regExpiryHours = RegistryManager.getButterflyExpiryHours(this);
        if (regExpiryHours > 0) {
            int regMin = regExpiryHours * 60;
            int bestMin = DURATIONS_MIN[0];
            int minDiff = Math.abs(regMin - bestMin);
            for (int m : DURATIONS_MIN) {
                int diff = Math.abs(regMin - m);
                if (diff < minDiff) {
                    minDiff = diff;
                    bestMin = m;
                }
            }
            selectedDurationMin = bestMin;
            refreshChipStyles(durationChips, DURATIONS_MIN, selectedDurationMin);
        }
                    });
                    return kotlin.Unit.INSTANCE;
                },
                err -> {
                    runOnUiThread(() -> {
                        AngelLoader.hide(this);
                        UiArchitect.showValidationDialog(this, "Dispatch Failed", err, null);
                    });
                    return kotlin.Unit.INSTANCE;
                }
        );
    }

    private void renderActivePoints(List<ButterflyPoint> points) {
        if (activeContainer == null) return;
        activeContainer.removeAllViews();
        if (points == null || points.isEmpty()) {
            activeContainer.addView(UiArchitect.createEmptyStateCard(
                    this,
                    "No Active Butterfly Points",
                    "Create a rendezvous point below to meet and track arrival with connected family or friends.",
                    com.jdroidx.jfindme.R.drawable.ic_butterfly_point,
                    null,
                    null
            ));
            return;
        }

        SimpleDateFormat sdf = new SimpleDateFormat("EEE, dd MMM • hh:mm a", Locale.getDefault());
        for (ButterflyPoint pt : points) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            UiArchitect.applyCardWithOverride(this, card, "CARD_STANDARD", 1.1f);
            int p = scale(22);
            card.setPadding(p, p, p, p);

            long diffMs = pt.getRendezvousTimestamp() - System.currentTimeMillis();
            String timeBadge = diffMs > 0 ? ("In " + (diffMs / 60000L) + "m") : "Overdue";

            TextView tvName = new TextView(this);
            tvName.setText("🦋 " + pt.getPointName() + " • " + (pt.isActive() ? "ACTIVE" : "PAUSED") + " (" + timeBadge + ")");
            tvName.setTextColor(getGradientStart());
            tvName.setTypeface(null, Typeface.BOLD);
            UiArchitect.applyText(this, tvName, "TEXT_TITLE");
            card.addView(tvName);

            TextView tvAddr = new TextView(this);
            tvAddr.setText(pt.getAddress()
                    + "\nMeet: " + sdf.format(new Date(pt.getRendezvousTimestamp()))
                    + " • Radius: " + ((int) pt.getArrivalRadiusMeters()) + "m • Exp: " + sdf.format(new Date(pt.getExpiryTimestamp())));
            tvAddr.setTextColor(getSecondaryTextColor());
            UiArchitect.applyText(this, tvAddr, "TEXT_MINI");
            tvAddr.setPadding(0, scale(8), 0, scale(10));
            card.addView(tvAddr);

            java.util.Map<String, com.jdroidx.jfindme.data.model.ButterflyDeviceEntry> devs = pt.getDevicesSnapshot();
            if (devs != null && !devs.isEmpty()) {
                LinearLayout peersCol = new LinearLayout(this);
                peersCol.setOrientation(LinearLayout.VERTICAL);
                peersCol.setPadding(0, 0, 0, scale(10));
                for (com.jdroidx.jfindme.data.model.ButterflyDeviceEntry d : devs.values()) {
                    com.jdroidx.jfindme.utils.DeviceRagEngine.RagStatus rag =
                            ButterflyPointEngine.evaluateButterflyRag(this, d, pt.getRendezvousTimestamp());
                    String ragDot = rag == com.jdroidx.jfindme.utils.DeviceRagEngine.RagStatus.GREEN ? "🟢"
                            : (rag == com.jdroidx.jfindme.utils.DeviceRagEngine.RagStatus.AMBER ? "🟡"
                            : (rag == com.jdroidx.jfindme.utils.DeviceRagEngine.RagStatus.RED ? "🔴" : "⚪"));
                    // [Variables] dName, avId, ivPeerAv | [Constants] None | [Dependencies] DevicePresentationResolver, AvatarLoader | [Integration Points] ButterflyPointActivity Peer Row SSOT
                    String dName = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveDisplayName(this, d.getDeviceId(), d.getDeviceName());
                    String avId = com.jdroidx.jfindme.utils.DevicePresentationResolver.resolveAvatarId(this, d.getDeviceId(), null);
                    String distStr = d.getDistanceMeters() > 0.0
                            ? (" • " + ButterflyPointEngine.formatDistance(d.getDistanceMeters(), false))
                            : "";
                    String etaStr = d.getEtaMinutes() > 0 ? (" (~" + d.getEtaMinutes() + "m ETA)") : "";
                    String reasonStr = (d.getRagReason() != null && !d.getRagReason().isEmpty())
                            ? (" [" + d.getRagReason() + "]") : "";

                    LinearLayout peerRow = new LinearLayout(this);
                    peerRow.setOrientation(LinearLayout.HORIZONTAL);
                    peerRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
                    peerRow.setPadding(0, scale(4), 0, scale(4));
                    peerRow.setOnClickListener(v -> showPeerSopDialog(pt, d));

                    android.widget.ImageView ivPeerAv = new android.widget.ImageView(this);
                    int avSz = scale(28);
                    com.jdroidx.jfindme.utils.AvatarLoader.bindAvatar(this, ivPeerAv, d.getDeviceId(), avId);
                    LinearLayout.LayoutParams avLp = new LinearLayout.LayoutParams(avSz, avSz);
                    avLp.rightMargin = scale(8);
                    peerRow.addView(ivPeerAv, avLp);

                    TextView tvPeer = new TextView(this);
                    tvPeer.setText(ragDot + " " + dName + ": " + d.getStatus() + distStr + etaStr + reasonStr + "  ⚙");
                    tvPeer.setTextColor(getTextColor());
                    UiArchitect.applyText(this, tvPeer, "TEXT_MINI");
                    peerRow.addView(tvPeer, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
                    peersCol.addView(peerRow);
                }
                card.addView(peersCol);
            }

            LinearLayout actionsRow = new LinearLayout(this);
            actionsRow.setOrientation(LinearLayout.HORIZONTAL);
            actionsRow.addView(createActionBadge("FOCUS MAP", getGradientStart(), getGradientOverlayText(), v -> {
                Intent mapIntent = new Intent(this, MapActivity.class);
                mapIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                mapIntent.putExtra("EXTRA_FOCUS_BUTTERFLY_POINT_ID", pt.getPointId());
                startActivity(mapIntent);
            }));
            actionsRow.addView(createActionBadge("NAVIGATE", Color.parseColor("#0EA5E9"), Color.WHITE, v -> openTurnByTurnNavigation(pt)));
            actionsRow.addView(createActionBadge("+ INVITE", getCardColor(), getGradientStart(), v -> showInviteMorePeersDialog(pt)));
            actionsRow.addView(createActionBadge("+30m", getCardColor(), getGradientStart(), v -> {
                viewModel.extendPoint(this, pt.getPointId(), 30L);
                Toast.makeText(this, "Extended by 30 mins", Toast.LENGTH_SHORT).show();
            }));
            actionsRow.addView(createActionBadge("ACCEPT", Color.parseColor("#10B981"), Color.WHITE, v ->
                    viewModel.respondToInvitation(this, pt.getPointId(), ButterflyPointDeviceMapTable.STATUS_ACCEPTED)));
            actionsRow.addView(createActionBadge("ARCHIVE", Color.parseColor("#EF4444"), Color.WHITE, v ->
                    viewModel.terminatePoint(this, pt.getPointId())));

            card.addView(actionsRow);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, scale(14));
            activeContainer.addView(card, lp);
        }
    }

    private void renderArchivedPoints(List<ButterflyPoint> points) {
        if (archivedContainer == null) return;
        archivedContainer.removeAllViews();
        if (points == null || points.isEmpty()) return;

        SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault());
        for (ButterflyPoint pt : points) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            UiArchitect.applyCardWithOverride(this, card, "CARD_STANDARD", 1.0f);
            int p = scale(18);
            card.setPadding(p, p, p, p);

            TextView tvTitle = new TextView(this);
            tvTitle.setText("📜 " + pt.getPointName() + " (" + (pt.isArchived() ? "ARCHIVED" : "ENDED") + ")");
            tvTitle.setTextColor(getTextColor());
            tvTitle.setTypeface(null, Typeface.BOLD);
            UiArchitect.applyText(this, tvTitle, "TEXT_BODY");
            card.addView(tvTitle);

            TextView tvMeta = new TextView(this);
            tvMeta.setText(pt.getAddress() + " • " + sdf.format(new Date(pt.getRendezvousTimestamp())));
            tvMeta.setTextColor(getSecondaryTextColor());
            UiArchitect.applyText(this, tvMeta, "TEXT_MINI");
            card.addView(tvMeta);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, scale(10));
            archivedContainer.addView(card, lp);
        }
    }

    private void renderPeerCheckboxes(List<ButterflyPointViewModel.PeerCandidate> peers) {
        if (studioPeersContainer == null) return;
        studioPeersContainer.removeAllViews();
        if (peers == null || peers.isEmpty()) {
            TextView tvEmpty = new TextView(this);
            tvEmpty.setText("No connected peers available. Pair a device first.");
            tvEmpty.setTextColor(getSecondaryTextColor());
            UiArchitect.applyText(this, tvEmpty, "TEXT_MINI");
            studioPeersContainer.addView(tvEmpty);
            return;
        }
        for (ButterflyPointViewModel.PeerCandidate peer : peers) {
            CheckBox cb = new CheckBox(this);
            cb.setText(peer.getDisplayName() + " (" + peer.getRole() + ")");
            cb.setTextColor(getTextColor());
            cb.setChecked(selectedPeerIds.contains(peer.getUid()));
            cb.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked) selectedPeerIds.add(peer.getUid());
                else selectedPeerIds.remove(peer.getUid());
            });
            studioPeersContainer.addView(cb);
        }
    }

    private void updateCoordBadge() {
        if (tvCoordBadge != null) {
            tvCoordBadge.setText(String.format(Locale.US, "PIN: %.5f, %.5f", selectedLat, selectedLng));
        }
    }

    @Override
    protected View createSectionHeader(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(getGradientStart());
        UiArchitect.applyText(this, tv, "TEXT_TITLE");
        tv.setTypeface(null, Typeface.BOLD);
        int sPad = getResponsivePaddingQuota();
        tv.setPadding(sPad / 2, scale(16), 0, sPad);
        return tv;
    }

    private TextView createSubLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(getSecondaryTextColor());
        tv.setTypeface(null, Typeface.BOLD);
        UiArchitect.applyText(this, tv, "TEXT_MINI");
        return tv;
    }

    private EditText createStyledInput(String hint) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setTextColor(getTextColor());
        et.setHintTextColor(getSecondaryTextColor());
        et.setBackground(getSolidDrawable(Color.argb(18, 128, 128, 128), 16));
        et.setPadding(scale(20), scale(16), scale(20), scale(16));
        UiArchitect.applyText(this, et, "TEXT_BODY");
        return et;
    }

    private TextView createFilterChip(String text, boolean selected) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(scale(10), scale(12), scale(10), scale(12));
        tv.setTypeface(null, Typeface.BOLD);
        UiArchitect.applyText(this, tv, "TEXT_MINI");
        tv.setBackground(getSolidDrawable(selected ? getGradientStart() : Color.argb(20, 128, 128, 128), 14));
        tv.setTextColor(selected ? getGradientOverlayText() : getTextColor());
        return tv;
    }

    private void refreshChipStyles(List<TextView> chips, int[] values, int selected) {
        for (int i = 0; i < chips.size(); i++) {
            boolean sel = values[i] == selected;
            chips.get(i).setBackground(getSolidDrawable(sel ? getGradientStart() : Color.argb(20, 128, 128, 128), 14));
            chips.get(i).setTextColor(sel ? getGradientOverlayText() : getTextColor());
        }
    }

    private void refreshRadiusChipStyles() {
        for (int i = 0; i < radiusChips.size(); i++) {
            boolean sel = RADII_M[i] == selectedRadiusMeters;
            radiusChips.get(i).setBackground(getSolidDrawable(sel ? getGradientStart() : Color.argb(20, 128, 128, 128), 14));
            radiusChips.get(i).setTextColor(sel ? getGradientOverlayText() : getTextColor());
        }
    }

    private TextView createPillButton(String text, int bgColor, int txtColor, View.OnClickListener listener) {
        TextView btn = new TextView(this);
        btn.setText(text);
        btn.setGravity(Gravity.CENTER);
        btn.setTextColor(txtColor);
        btn.setTypeface(null, Typeface.BOLD);
        UiArchitect.applyText(this, btn, "TEXT_BODY");
        btn.setBackground(getSolidDrawable(bgColor, 18));
        btn.setPadding(scale(26), scale(18), scale(26), scale(18));
        btn.setOnClickListener(listener);
        return btn;
    }

    private TextView createActionBadge(String text, int bgColor, int txtColor, View.OnClickListener listener) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(txtColor);
        tv.setTypeface(null, Typeface.BOLD);
        UiArchitect.applyText(this, tv, "TEXT_MINI");
        tv.setBackground(getSolidDrawable(bgColor, 12));
        tv.setPadding(scale(16), scale(10), scale(16), scale(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, scale(10), 0);
        tv.setLayoutParams(lp);
        tv.setOnClickListener(listener);
        return tv;
    }

    @Override
    protected void onSaveCurrentState(Bundle outState) {
        if (outState == null) return;
        if (etPointName != null) {
            outState.putString("SAVED_POINT_NAME", etPointName.getText().toString());
        }
        if (etAddress != null) {
            outState.putString("SAVED_ADDRESS", etAddress.getText().toString());
        }
        outState.putDouble("SAVED_LAT", selectedLat);
        outState.putDouble("SAVED_LNG", selectedLng);
        outState.putInt("SAVED_DURATION_MIN", selectedDurationMin);
        outState.putDouble("SAVED_RADIUS_METERS", selectedRadiusMeters);
        outState.putStringArrayList("SAVED_PEER_IDS", new ArrayList<>(selectedPeerIds));
        outState.putString("SAVED_TARGET_UID", preselectedTargetUid);
        outState.putString("SAVED_TARGET_NAME", preselectedTargetName);
    }

    @Override
    protected void onUiRebuilt(Bundle savedState) {
        if (savedState == null) return;
        if (savedState.containsKey("SAVED_POINT_NAME") && etPointName != null) {
            etPointName.setText(savedState.getString("SAVED_POINT_NAME", ""));
        }
        if (savedState.containsKey("SAVED_ADDRESS") && etAddress != null) {
            etAddress.setText(savedState.getString("SAVED_ADDRESS", ""));
        }
        selectedLat = savedState.getDouble("SAVED_LAT", selectedLat);
        selectedLng = savedState.getDouble("SAVED_LNG", selectedLng);
        selectedDurationMin = savedState.getInt("SAVED_DURATION_MIN", selectedDurationMin);
        selectedRadiusMeters = savedState.getDouble("SAVED_RADIUS_METERS", selectedRadiusMeters);
        ArrayList<String> peers = savedState.getStringArrayList("SAVED_PEER_IDS");
        if (peers != null) {
            selectedPeerIds.clear();
            selectedPeerIds.addAll(peers);
        }
        preselectedTargetUid = savedState.getString("SAVED_TARGET_UID", preselectedTargetUid);
        preselectedTargetName = savedState.getString("SAVED_TARGET_NAME", preselectedTargetName);

        updateCoordBadge();
        refreshChipStyles(durationChips, DURATIONS_MIN, selectedDurationMin);
        refreshRadiusChipStyles();
        if (googleMap != null) {
            renderMapPreviewPin();
        }
    }

    /**
     * Multi-select dialog to invite additional connected peers to an active Butterfly Point.
     */
    private void showInviteMorePeersDialog(ButterflyPoint pt) {
        if (pt == null || viewModel == null) return;
        List<ButterflyPointViewModel.PeerCandidate> allPeers = viewModel.getPeers().getValue();
        if (allPeers == null || allPeers.isEmpty()) {
            Toast.makeText(this, "No connected peers available to invite.", Toast.LENGTH_SHORT).show();
            return;
        }
        Set<String> alreadyInvited = new HashSet<>();
        if (pt.getDevicesSnapshot() != null) {
            for (String k : pt.getDevicesSnapshot().keySet()) {
                alreadyInvited.add(DeviceIdentityHelper.toCanonicalAgentId(k));
            }
        }
        List<ButterflyPointViewModel.PeerCandidate> uninvited = new ArrayList<>();
        for (ButterflyPointViewModel.PeerCandidate c : allPeers) {
            if (!alreadyInvited.contains(DeviceIdentityHelper.toCanonicalAgentId(c.getUid()))) {
                uninvited.add(c);
            }
        }
        if (uninvited.isEmpty()) {
            Toast.makeText(this, "All connected devices are already invited.", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[uninvited.size()];
        boolean[] checked = new boolean[uninvited.size()];
        for (int i = 0; i < uninvited.size(); i++) {
            ButterflyPointViewModel.PeerCandidate c = uninvited.get(i);
            labels[i] = c.getDisplayName() + " (" + c.getRole() + ")";
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle("Invite Peers to " + pt.getPointName())
                .setMultiChoiceItems(labels, checked, (dialog, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton("INVITE", (dialog, which) -> {
                    List<String> toInvite = new ArrayList<>();
                    for (int i = 0; i < uninvited.size(); i++) {
                        if (checked[i]) toInvite.add(uninvited.get(i).getUid());
                    }
                    if (toInvite.isEmpty()) {
                        Toast.makeText(this, "Select at least 1 peer.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    viewModel.invitePeers(this, pt.getPointId(), toInvite);
                    Toast.makeText(this, "Invited " + toInvite.size() + " peer(s).", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("CANCEL", null)
                .show();
    }

    private String formatScheduleLabel() {
        SimpleDateFormat sdf = new SimpleDateFormat("EEE, dd MMM yyyy @ HH:mm", Locale.getDefault());
        return sdf.format(scheduleCal.getTime());
    }

    private void openDateTimePicker() {
        new DatePickerDialog(this, (dp, year, month, day) -> {
            scheduleCal.set(Calendar.YEAR, year);
            scheduleCal.set(Calendar.MONTH, month);
            scheduleCal.set(Calendar.DAY_OF_MONTH, day);
            new TimePickerDialog(this, (tp, hour, minute) -> {
                scheduleCal.set(Calendar.HOUR_OF_DAY, hour);
                scheduleCal.set(Calendar.MINUTE, minute);
                if (btnPickDateTime != null) {
                    btnPickDateTime.setText("📅 " + formatScheduleLabel());
                }
            }, scheduleCal.get(Calendar.HOUR_OF_DAY), scheduleCal.get(Calendar.MINUTE), true).show();
        }, scheduleCal.get(Calendar.YEAR), scheduleCal.get(Calendar.MONTH), scheduleCal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void snapToPeerGps() {
        List<ButterflyPointViewModel.PeerCandidate> peers = viewModel != null ? viewModel.getPeers().getValue() : null;
        if (peers == null || peers.isEmpty()) {
            Toast.makeText(this, "No connected peers available.", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[peers.size()];
        for (int i = 0; i < peers.size(); i++) {
            labels[i] = peers.get(i).getDisplayName() + " (" + peers.get(i).getRole() + ")";
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle("Snap Pin to Peer GPS")
                .setItems(labels, (dialog, which) -> {
                    ButterflyPointViewModel.PeerCandidate chosen = peers.get(which);
                    UserLocation loc = DeviceRepository.getInstance(this).getDeviceLatestLocation(chosen.getUid());
                    if (loc == null || (loc.getLatitude() == 0.0 && loc.getLongitude() == 0.0)) {
                        Toast.makeText(this, "No GPS fix available for " + chosen.getDisplayName(), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    selectedLat = loc.getLatitude();
                    selectedLng = loc.getLongitude();
                    updateCoordBadge();
                    renderMapPreviewPin();
                    ReverseGeocodeEngine.resolveAddress(this, selectedLat, selectedLng, addr -> runOnUiThread(() -> {
                        if (addr != null && !addr.isEmpty() && etAddress != null) {
                            etAddress.setText(addr);
                        }
                    }));
                })
                .setNegativeButton("CANCEL", null)
                .show();
    }

    private void showPeerSopDialog(ButterflyPoint pt, com.jdroidx.jfindme.data.model.ButterflyDeviceEntry dev) {
        String dName = (dev.getDeviceName() != null && !dev.getDeviceName().isEmpty()) ? dev.getDeviceName() : dev.getDeviceId();
        String status = dev.getStatus() != null ? dev.getStatus() : "";
        boolean isRevoked = ButterflyPointDeviceMapTable.STATUS_REVOKED.equalsIgnoreCase(status);
        boolean canReinvite = isRevoked
                || ButterflyPointDeviceMapTable.STATUS_PENDING.equalsIgnoreCase(status)
                || ButterflyPointDeviceMapTable.STATUS_TIMED_OUT.equalsIgnoreCase(status);

        List<UiArchitect.OptionItem> opts = new ArrayList<>();
        opts.add(new UiArchitect.OptionItem("🔔 Nudge / Poke Node", "Send arrival reminder ping to " + dName, android.R.drawable.ic_popup_reminder));
        if (canReinvite) {
            opts.add(new UiArchitect.OptionItem("🔄 Re-invite Peer", "Resend Butterfly Point invitation to " + dName, android.R.drawable.ic_menu_send));
        }
        if (!isRevoked) {
            opts.add(new UiArchitect.OptionItem("❌ Revoke Invitation", "Remove " + dName + " from this rendezvous", android.R.drawable.ic_delete));
        }
        UiArchitect.showRichOptionsDialog(this, "SOP: " + dName, opts.toArray(new UiArchitect.OptionItem[0]), (idx, label) -> {
            if (label.contains("Nudge")) {
                viewModel.nudgePeer(this, dev.getDeviceId(), pt.getPointName());
                Toast.makeText(this, "Nudge sent to " + dName, Toast.LENGTH_SHORT).show();
            } else if (label.contains("Re-invite")) {
                viewModel.invitePeers(this, pt.getPointId(), java.util.Collections.singletonList(dev.getDeviceId()));
                Toast.makeText(this, "Re-invited " + dName, Toast.LENGTH_SHORT).show();
            } else if (label.contains("Revoke")) {
                UiArchitect.showConfirmationDialog(this, "Revoke Invitation",
                        "Revoke rendezvous invitation for " + dName + "?", "REVOKE", "KEEP",
                        () -> viewModel.revokePeer(this, pt.getPointId(), dev.getDeviceId()), null);
            }
        });
    }

    private void openTurnByTurnNavigation(ButterflyPoint pt) {
        try {
            Uri uri = Uri.parse("google.navigation:q=" + pt.getLat() + "," + pt.getLng());
            Intent navIntent = new Intent(Intent.ACTION_VIEW, uri);
            navIntent.setPackage("com.google.android.apps.maps");
            startActivity(navIntent);
        } catch (Exception ex) {
            try {
                Uri fallback = Uri.parse("geo:" + pt.getLat() + "," + pt.getLng() + "?q=" + pt.getLat() + "," + pt.getLng() + "(" + Uri.encode(pt.getPointName()) + ")");
                startActivity(new Intent(Intent.ACTION_VIEW, fallback));
            } catch (Exception ex2) {
                Toast.makeText(this, "Unable to launch navigation: " + ex2.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }
    }
}
