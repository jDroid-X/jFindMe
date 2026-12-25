package com.jdroidx.jfindme.ui.settings;

import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.jdroidx.jfindme.ui.base.BaseActivityJava;
import java.util.ArrayList;
import java.util.List;

/**
 * Enterprise Grade Help & FAQ Documentation Matrix
 * Provides fully structured UI indexing with dynamic recursive search natively.
 */
/**
 * ============================================================================
 * [Variables]          : context, state, payload
 * [Constants]          : TAG = "HelpSupportActivity"
 * [Dependencies]       : Color, Typeface, Editable
 * [Integration Points] : com.jdroidx.jfindme Architecture Subsystems
 * ============================================================================
 */
public class HelpSupportActivity extends BaseActivityJava {
    private LinearLayout listContainer;
    private List<View> faqViews = new ArrayList<>();
    private EditText searchBar;

    @Override
    protected View createLayout() {
        LinearLayout mainRoot = new LinearLayout(this);
        mainRoot.setOrientation(LinearLayout.VERTICAL);
        mainRoot.setBackgroundColor(getPrimaryColor());

        // Header (SSOT Unified Standard Header with 3D Back Triangle)
        LinearLayout header = com.jdroidx.jfindme.ui.base.UiArchitect.createStandardScreenHeader(
                this,
                "HELP & SUPPORT HUB",
                "Official Documentation & 24/7 Diagnostics Line",
                v -> getOnBackPressedDispatcher().onBackPressed());

        mainRoot.addView(header);
        
        // Body Wrapper
        int scrPad = com.jdroidx.jfindme.ui.base.UiArchitect.getScreenPaddingPx(this);
        int cardPad = com.jdroidx.jfindme.ui.base.UiArchitect.getCardPaddingPx(this);
        int gapPx = com.jdroidx.jfindme.ui.base.UiArchitect.getSectionGapPx(this);
        ScrollView scrollView = new ScrollView(this);
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setPadding(scrPad, scrPad, scrPad, scrPad * 3);

        // 1. Search Bar
        searchBar = new EditText(this);
        searchBar.setHint("Search Knowledge Base (e.g., 'Pairing', 'Map')...");
        searchBar.setHintTextColor(getSecondaryTextColor());
        searchBar.setTextColor(getTextColor());
        searchBar.setTextSize(com.jdroidx.jfindme.ui.base.UiArchitect.getResponsiveTextSize(this, "TEXT_BODY"));
        searchBar.setPadding(cardPad, cardPad, cardPad, cardPad);
        applySolidCardGeometry(searchBar, getCardColor(), com.jdroidx.jfindme.ui.base.UiArchitect.getResolvedRadius(this, 20f));
        
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchLp.setMargins(0, 0, 0, gapPx);
        wrapper.addView(searchBar, searchLp);

        // 🚀 QA Fix: Dynamically reads the Intent Hash to instantly surface Contextual Documentation exactly for the Screen they tapped from!
        String autoQuery = getIntent().getStringExtra("AUTO_SEARCH_QUERY");
        if (autoQuery != null && !autoQuery.isEmpty()) {
            String mappedQuery = autoQuery;
            if (autoQuery.equals("SystemLog")) mappedQuery = "System Audit Logs";
            else if (autoQuery.equals("Geofence")) mappedQuery = "Safe Zones";
            else if (autoQuery.equals("Privacy")) mappedQuery = "Privacy Locks";
            else if (autoQuery.equals("Settings") || autoQuery.equals("UiConfig")) mappedQuery = "Theme Engine";
            else if (autoQuery.equals("Profile") || autoQuery.equals("AvatarEditor") || autoQuery.equals("AvatarCrop")) mappedQuery = "Custom Avatars";
            else if (autoQuery.equals("FamilyFriends") || autoQuery.equals("PersonDetails")) mappedQuery = "Friends Roster";
            else if (autoQuery.equals("History")) mappedQuery = "Location History";
            else if (autoQuery.equals("Notif")) mappedQuery = "Panic Alerts";
            else if (autoQuery.equals("Auth")) mappedQuery = "App Setup";
            else if (autoQuery.equals("Group")) mappedQuery = "Device Pairing";
            else if (autoQuery.equals("Device Sharing") || autoQuery.equals("DeviceSharing")) mappedQuery = "Device Pairing";
            else if (autoQuery.equals("Butterfly")) mappedQuery = "Rendezvous";
            else if (autoQuery.equals("WatchDog")) mappedQuery = "WatchDog";
            else if (autoQuery.equals("Device Health")) mappedQuery = "Device Health";
            else if (autoQuery.equals("Factory Reset")) mappedQuery = "Factory Reset";
            
            searchBar.setText(mappedQuery);
        }

        // 2. Enterprise Support Contact Card
        LinearLayout contactCard = new LinearLayout(this);
        contactCard.setOrientation(LinearLayout.VERTICAL);
        contactCard.setPadding(cardPad, cardPad, cardPad, cardPad);
        applySolidCardGeometry(contactCard, getCardColor(), com.jdroidx.jfindme.ui.base.UiArchitect.getResolvedRadius(this, 20f));
        
        TextView cTitle = new TextView(this);
        cTitle.setText("PRIORITY CONTACT DESK");
        cTitle.setTextColor(getGradientStart());
        cTitle.setTextSize(com.jdroidx.jfindme.ui.base.UiArchitect.getResponsiveTextSize(this, "TEXT_TITLE"));
        cTitle.setTypeface(null, Typeface.BOLD);
        contactCard.addView(cTitle);
        
        TextView cBody = new TextView(this);
        String phone = com.jdroidx.jfindme.utils.RegistryManager.INSTANCE.getSupportPhone(this);
        String email = com.jdroidx.jfindme.utils.RegistryManager.INSTANCE.getSupportEmail(this);
        cBody.setText("Direct Line: " + phone + "\nEmail: " + email + "\nHours: 24/7 Global Matrix Coverage");
        cBody.setTextColor(getTextColor());
        cBody.setTextSize(com.jdroidx.jfindme.ui.base.UiArchitect.getResponsiveTextSize(this, "TEXT_SUB"));
        cBody.setPadding(0, 20, 0, 15);
        cBody.setLineSpacing(5f, 1f);
        contactCard.addView(cBody);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        btnRow.addView(com.jdroidx.jfindme.ui.base.UiArchitect.createCapsuleChipButton(this, "CALL SUPPORT", getGradientStart(), v -> {
            try {
                android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_DIAL);
                i.setData(android.net.Uri.parse("tel:" + phone));
                startActivity(i);
            } catch (Exception ex) {
                android.widget.Toast.makeText(this, "Phone: " + phone, android.widget.Toast.LENGTH_SHORT).show();
            }
        }));

        btnRow.addView(com.jdroidx.jfindme.ui.base.UiArchitect.createCapsuleChipButton(this, "SEND EMAIL", Color.parseColor("#455A64"), v -> {
            try {
                android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_SENDTO);
                i.setData(android.net.Uri.parse("mailto:" + email));
                i.putExtra(android.content.Intent.EXTRA_SUBJECT, "jFindMe Enterprise Support Inquiry");
                startActivity(i);
            } catch (Exception ex) {
                android.widget.Toast.makeText(this, "Email: " + email, android.widget.Toast.LENGTH_SHORT).show();
            }
        }));

        btnRow.addView(com.jdroidx.jfindme.ui.base.UiArchitect.createCapsuleChipButton(this, "SUBMIT TICKET", Color.parseColor("#00897B"), v -> {
            com.jdroidx.jfindme.ui.base.UiArchitect.showInputPromptDialog(this, "Submit Support Ticket", "Describe the issue or diagnostic query...", "", desc -> {
                if (desc.isEmpty()) {
                    com.jdroidx.jfindme.ui.base.UiArchitect.showActionableValidationDialog(this, "Empty Description", "Please enter a brief description of the issue.", "OK", "DISMISS", null, null);
                } else {
                    new Thread(() -> {
                        com.jdroidx.jfindme.data.repository.DeviceRepository.getInstance(HelpSupportActivity.this).saveSysLog("I", "SUPPORT_TICKET", desc);
                    }).start();
                    com.jdroidx.jfindme.ui.base.UiArchitect.showActionableValidationDialog(this, "Diagnostic Saved Locally", "Diagnostic entry saved to local System Log (Local Ref: #" + System.currentTimeMillis() % 100000 + "). Use Email Support above for cloud assistance.", "CONFIRMED", "CLOSE", null, null);
                }
            });
        }));

        contactCard.addView(btnRow);

        LinearLayout.LayoutParams contactLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        contactLp.setMargins(0, 0, 0, 40);
        wrapper.addView(contactCard, contactLp);

        // 3. Dynamic FAQ & Screen Guides List
        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        
        buildHelpCards();

        for (View v : faqViews) {
            listContainer.addView(v);
        }
        
        searchBar.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { filterFaq(s.toString().toLowerCase()); }
            @Override public void afterTextChanged(Editable s) {}
        });

        wrapper.addView(listContainer);
        scrollView.addView(wrapper);
        
        mainRoot.addView(scrollView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));

        return mainRoot;
    }

    private void filterFaq(String query) {
        for (View v : faqViews) {
            String textContent = (String) v.getTag();
            if (query.isEmpty() || textContent.contains(query)) {
                v.setVisibility(View.VISIBLE);
            } else {
                v.setVisibility(View.GONE);
            }
        }
    }

    private void buildHelpCards() {
        // 🚀 QA PRIORITY 1: FRESH PAIRING GUIDELINES
        faqViews.add(createFaqCard("PROTOCOL: Fresh Device Pairing (Handshake)", 
            "Functionality: Establishes a secure 1-to-1 link between a Host (Parent/Admin) and a Target device.\n\n" +
            "• Step 1: Open 'Network Gateway' via Dashboard or Drawer on both devices.\n" +
            "• Step 2: The Host selects 'OPTION A [Remote]' or 'OPTION B [Nearby]'.\n" +
            "• Step 3: Tap 'GENERATE UNIQUE TOKEN' on the Host device to reveal the QR Matrix & Alphanumeric code.\n" +
            "• Step 4: The Target device taps 'SCAN QR MATRIX' or enters the code manually into the 'Handshake Identity' field.\n" +
            "• Step 5: Host receives a 'Cloud Handshake Requested' pop-up. Select the Relationship (Owner, Spouse, Child, Friend) and tap 'APPROVE' to lock the sync."
        ));

        // 🚀 QA PRIORITY 2: CRITICAL RECOVERY PROTOCOL
        faqViews.add(createFaqCard("PROTOCOL: Critical Identity Recovery (Roster Restore)", 
            "Functionality: Synchronizes and reclaims legacy device links after a factory reset, app uninstall, or hardware migration.\n\n" +
            "• Scenario: If your Map Dashboard is empty after re-installation, you must trigger a Roster Restoration.\n" +
            "• Step 1: Navigate to the 'Network Gateway' screen.\n" +
            "• Step 2: Scroll to the bottom and tap the 'RESTORE LOST ROSTER ASSETS' button.\n" +
            "• Step 3: The system scans the Priority Database for historical connections bound to your Global UID.\n" +
            "• Step 4: Tick the legacy devices you wish to reactivate from the list.\n" +
            "• Step 5: Tap 'RESTORE'. The system will rebuild the matrix and re-display your family on the live map."
        ));

        faqViews.add(createFaqCard("Screen: App Setup & Profile Login", 
            "Functionality: Secures your raw native identity and syncs Firebase Node parameters.\n\n" +
            "• Step 1: Open App. Provide Phone & Nickname securely.\n" +
            "• Step 2: Allow OS Hardware Permissions if prompted.\n" +
            "• Step 3: Advance automatically into the Main Dashboard Hub."
        ));

        faqViews.add(createFaqCard("Screen: Device Pairing & Family Sync", 
            "Functionality: Bridges physical devices into a unified P2P network architecture.\n\n" +
            "• Step 1: Tap 'Sync Devices' on the Dashboard grid.\n" +
            "• Step 2: The Host generates a cryptographic 6-digit Code (or QR Vector).\n" +
            "• Step 3: The Target device visually scans or types the code.\n" +
            "• Step 4: The System natively resolves dependencies and merges the Family Network Array."
        ));

        faqViews.add(createFaqCard("Screen: Full Live Map Engine", 
            "Functionality: Real-time telemetry tracking utilizing absolute GPS coordinates dynamically rendered.\n\n" +
            "• Step 1: Access the Map natively from the top Dashboard.\n" +
            "• Step 2: Observe Live Avatars. Tap any Pin to pull up exact Geolocation data.\n" +
            "• Step 3: Expand Map using Action Tiles to render unified Family trace paths."
        ));

        faqViews.add(createFaqCard("Screen: Safe Zones (Geofencing)", 
            "Functionality: Sets strict physical boundaries that actively monitor dependents.\n\n" +
            "• Step 1: Open Safe Zones via Dashboard Navigation.\n" +
            "• Step 2: Drag Map to drop the target Radius Anchor Pin.\n" +
            "• Step 3: Adjust the physical Radius (e.g., 200m) required to trigger Sirens.\n" +
            "• Step 4: Lock the Geofence into Firebase explicitly."
        ));

        faqViews.add(createFaqCard("Screen: Identity Protocol & Privacy Locks", 
            "Functionality: Hardware-level constraints preventing physical tracking abuse.\n\n" +
            "• Step 1: Open 'Privacy Controls' via Settings menu.\n" +
            "• Step 2: Toggle 'Background Scan' limits to throttle tracking when screen sleeps.\n" +
            "• Step 3: Run the 'FULL DIAGNOSTIC' sweep to verify Rooting or OS compromises natively."
        ));

        faqViews.add(createFaqCard("Screen: System Audit Logs", 
            "Functionality: Provides extreme transparency into background configuration caching.\n\n" +
            "• Step 1: Navigate to 'System Audits'.\n" +
            "• Step 2: Tap any Diagnostic Card (e.g., Battery Health, P2P Matrix).\n" +
            "• Step 3: View the 7-Day Storage Array generated on your physical drive.\n" +
            "• Step 4: Tap 'Full Report' to aggregate and export the live tracking logs."
        ));

        // 🚀 QA Fix: Added Missing 5 Core Architecture Screens
        faqViews.add(createFaqCard("Screen: Location History Logs", 
            "Functionality: Reviews the historical GPS trail and breadcrumbs of synced devices.\n\n" +
            "• Step 1: Open 'Location Logs' from the Dashboard Grid.\n" +
            "• Step 2: Select a target user from the dropdown.\n" +
            "• Step 3: Scroll through the timeline to review clustered tracking coordinates."
        ));

        faqViews.add(createFaqCard("Screen: Emergency Panic Alerts (SOS)", 
            "Functionality: Logs and routes critical SOS overrides to all connected members.\n\n" +
            "• Step 1: Open 'Panic Alerts' (Notifications) from the Dashboard Grid.\n" +
            "• Step 2: View the chronological history of all emergency sirens triggered.\n" +
            "• Step 3: Active SOS events bypass Doze mode natively."
        ));

        faqViews.add(createFaqCard("Screen: Profile & Custom Avatars", 
            "Functionality: Configures physical user identity parameters and map markers.\n\n" +
            "• Step 1: Access 'Me' or 'Profile' from the Bottom Navigation bar.\n" +
            "• Step 2: Edit your Display Name or tap your Profile Picture.\n" +
            "• Step 3: Use the Native Editor to crop and sync an image directly to the Map Engine."
        ));

        faqViews.add(createFaqCard("Screen: Family & Friends Roster", 
            "Functionality: Displays a categorized list of all actively linked devices.\n\n" +
            "• Step 1: Open 'Family and Friends' from the Navigation Drawer.\n" +
            "• Step 2: Observe online statuses labeled securely (e.g. 'Father', 'Mother').\n" +
            "• Step 3: Tap a member to configure granular permissions individually.\n\n" +
            "PRIVACY PERMISSIONS (PROS vs CONS):\n\n" +
            "| State | Pros | Cons |\n" +
            "| :--- | :--- | :--- |\n" +
            "| ✅ GRANTED | Full recovery sync, real-time safety, remote admin. | Higher data usage, cloud-stored records. |\n" +
            "| ❌ DENIED | Absolute local-only privacy, GDPR minimization. | No remote recovery, limited emergency alerts. |"
        ));

        faqViews.add(createFaqCard("Global Settings & Theme Engine", 
            "Functionality: Hub for Global Aesthetic palettes, System Default Android OS colors, Light/Dark switching, and Battery tuning.\n\n" +
            "• Step 1: Select 'System Default (ON)' to disable Global Aesthetic and follow your Android OS color scheme & Light/Dark switch.\n" +
            "• Step 2: Select 'Global Aesthetic (ON)' to use Silver Slate (Default) or any curated dual-sphere palette while tracking OS Light/Dark mode.\n" +
            "• Step 3: Enter the 'GLOBAL UI ARCHITECT' to customize viewport stage scaling, borders, and corner geometry."
        ));

        faqViews.add(createFaqCard("Screen: Butterfly Point Rendezvous & WatchDog", 
            "Functionality: Coordinate live multi-node meetups and monitor self-healing background liveness.\n\n" +
            "• Butterfly Point: Drop a shared destination pin, send invites, track distance/ETA vectors, or revoke invitations anytime.\n" +
            "• WatchDog & Device Health: Inspect background service resurrections, Doze whitelisting, battery draw, and telemetry storage."
        ));

        // 🚀 QA Fix: Master Database Table Architectural Mapping (Unified 4-Node RTDB + 5-Tier SQLite)
        faqViews.add(createFaqCard("Database Architecture & Storage Sync Pipeline", 
            "Functionality: Master data architecture mapping online cloud and offline local storage.\n\n" +
            "☁️ FIREBASE CLOUD REALTIME DATABASE (UNIFIED 4-NODE SCHEMA)\n" +
            "• /devices/{deviceId} (MASTER): Device-centric hub grouping Identity, profile (SSOT), telemetry, device/live, history (latest point), safe_zones, relationships, and alerts.\n" +
            "• /lookup_indices (INDEX): Shallow O(1) reverse resolution (auth_to_device, active_monitors).\n" +
            "• /pairing_requests (HANDSHAKE): Transient QR code pairing handshake buffer.\n" +
            "• /History/{deviceId} (TIME-SERIES): Deep inverted-key historical breadcrumbs archive.\n\n" +
            "💽 LOCAL SQLITE NATIVE TABLES (" + com.jdroidx.jfindme.data.local.DatabaseHelper.DATABASE_NAME + ")\n" +
            "• user_identity (TIER 1): Master hardware identity, auth UID, and status.\n" +
            "• user_profile (TIER 2): Single Source of Truth for avatars, names, contact, and organization.\n" +
            "• devices (TIER 3): Hardware fingerprints, model, and live coordinates.\n" +
            "• location_event (TIER 4): Immutable local time-series GPS route history.\n" +
            "• safe_zones / alerts (TIER 5): Geofence boundary definitions and security alert ledgers."
        ));
    }

    private View createFaqCard(String titleStr, String bodyStr) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        int cardPad = com.jdroidx.jfindme.ui.base.UiArchitect.getCardPaddingPx(this);
        int gapPx = com.jdroidx.jfindme.ui.base.UiArchitect.getSectionGapPx(this);
        row.setPadding(cardPad, cardPad, cardPad, cardPad);
        applySolidCardGeometry(row, getCardColor(), com.jdroidx.jfindme.ui.base.UiArchitect.getResolvedRadius(this, 20f));
        
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, gapPx);
        row.setLayoutParams(lp);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(titleStr);
        tvTitle.setTextColor(getGradientStart()); 
        tvTitle.setTextSize(com.jdroidx.jfindme.ui.base.UiArchitect.getResponsiveTextSize(this, "TEXT_TITLE"));
        tvTitle.setTypeface(null, Typeface.BOLD);
        row.addView(tvTitle);

        TextView tvBody = new TextView(this);
        tvBody.setText(bodyStr);
        tvBody.setTextColor(getSecondaryTextColor());
        tvBody.setTextSize(com.jdroidx.jfindme.ui.base.UiArchitect.getResponsiveTextSize(this, "TEXT_SUB"));
        tvBody.setPadding(0, 20, 0, 0);
        tvBody.setLineSpacing(6f, 1f);
        row.addView(tvBody);

        row.setTag((titleStr + " " + bodyStr).toLowerCase());

        return row;
    }

    @Override
    protected void setupLogic() {}

    @Override
    protected void onSaveCurrentState(android.os.Bundle outState) {
        if (outState == null) return;
        if (searchBar != null) {
            outState.putString("SAVED_SEARCH_QUERY", searchBar.getText().toString());
        }
    }

    @Override
    protected void onUiRebuilt(android.os.Bundle savedState) {
        if (savedState == null) return;
        String query = savedState.getString("SAVED_SEARCH_QUERY", "");
        if (searchBar != null && !query.isEmpty()) {
            searchBar.setText(query);
        }
    }
}
