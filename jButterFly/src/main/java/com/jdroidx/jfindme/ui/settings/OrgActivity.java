package com.jdroidx.jfindme.ui.settings;

import android.content.ContentValues;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.FirebaseDatabase;
import com.jdroidx.jfindme.data.repository.DeviceRepository;
import com.jdroidx.jfindme.ui.base.BaseActivityJava;
import com.jdroidx.jfindme.ui.base.UiArchitect;
import com.jdroidx.jfindme.utils.SystemLogger;
import java.util.HashMap;
import java.util.Map;

/**
 * ≡ƒÜÇ L7 REVISED: Enterprise Organization Suite
 * Closed-Loop Synchronization with Profile Identity and Cloud Matrix.
 */
public class OrgActivity extends BaseActivityJava {

    // [Variables] db: DeviceRepository | [Constants] None | [Dependencies] DeviceRepository | [Integration Points] Org Activity SSOT
    private DeviceRepository db;
    private Map<String, EditText> fieldMap = new HashMap<>();
    private final Map<String, String> initialValues = new HashMap<>();

    @Override
    protected View createLayout() {
        db = DeviceRepository.getInstance(this);
        int q = getResponsivePaddingQuota();

        LinearLayout mainRoot = new LinearLayout(this);
        mainRoot.setOrientation(LinearLayout.VERTICAL);
        mainRoot.setBackgroundColor(getPrimaryColor());

        // 🚀 TIER 0: GEOMETRIC HEADER MATRIX
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        applyUnifiedHeaderBar(header);

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        ImageView backBtn = UiArchitect.createBackTriangleButton(
                this, v -> getOnBackPressedDispatcher().onBackPressed(), "Back");
        topRow.addView(backBtn);

        TextView title = new TextView(this);
        title.setText("PROFESSIONAL IDENTITY HUB");
        title.setTextColor(getGradientOverlayText());
        UiArchitect.applyText(this, title, "TEXT_HEADER");
        title.setTypeface(null, Typeface.BOLD);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
        topRow.addView(title);
        UiArchitect.attachHeaderEndControls(this, topRow);
        header.addView(topRow);

        TextView subtitle = new TextView(this);
        subtitle.setText("Forensic Organization Dossier | Authority: Enterprise");
        subtitle.setTextColor(getGradientOverlayText());
        subtitle.setAlpha(0.75f);
        UiArchitect.applyText(this, subtitle, "TEXT_SUB");
        subtitle.setPadding(0, scale(5), 0, 0);
        header.addView(subtitle);

        mainRoot.addView(header);

        ScrollView scrollView = new ScrollView(this);
        scrollView.setClipChildren(false);
        scrollView.setClipToPadding(false);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(q * 2, q, q * 2, q * 4);
        content.setClipChildren(false);

        // 🔗 CLUSTER 1: EMPLOYMENT DOSSIER
        renderSectionHeader(content, "IDENTITY & EMPLOYMENT DOSSIER");
        LinearLayout identityCard = new LinearLayout(this);
        identityCard.setOrientation(LinearLayout.VERTICAL);
        UiArchitect.applyCard(this, identityCard, "CARD_STANDARD");
        identityCard.setPadding(q, q, q, q);

        String[] identityFields = {
            "org_name|ORGANIZATION NAME (*)", "department|DEPARTMENT", 
            "employee_id|EMPLOYEE ID", "designation|RANK"
        };
        renderFields(identityCard, identityFields);
        content.addView(identityCard, getCardParams());

        // 🔗 CLUSTER 2: LOGISTICS & OVERSIGHT
        renderSectionHeader(content, "FORENSIC LOGISTICS & OVERSIGHT");
        LinearLayout oversightCard = new LinearLayout(this);
        oversightCard.setOrientation(LinearLayout.VERTICAL);
        UiArchitect.applyCard(this, oversightCard, "CARD_STANDARD");
        oversightCard.setPadding(q, q, q, q);

        String[] oversightFields = {
            "supervisor|SUPERVISOR", "shift_timing|SHIFT", "work_location|LOCATION"
        };
        renderFields(oversightCard, oversightFields);
        content.addView(oversightCard, getCardParams());

        // 🔗 CLUSTER 3: SECURITY & ACCESS PROTOCOLS
        renderSectionHeader(content, "SECURITY & ACCESS PROTOCOLS");
        LinearLayout accessCard = new LinearLayout(this);
        accessCard.setOrientation(LinearLayout.VERTICAL);
        UiArchitect.applyCard(this, accessCard, "CARD_STANDARD");
        accessCard.setPadding(q, q, q, q);

        String[] accessFields = {
            "badge_number|BADGE ID", "emergency_ext|EXTENSION", "access_level|CLEARANCE"
        };
        renderFields(accessCard, accessFields);
        content.addView(accessCard, getCardParams());

        // 🚀 ACTION MATRIX
        View saveBtn = createIconButton("COMMIT ANALYTICAL DOSSIER", android.R.drawable.ic_menu_save, true, v -> handleOrgSave());
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnLp.setMargins(0, scale(20), 0, scale(60));
        content.addView(saveBtn, btnLp);

        scrollView.addView(content);
        mainRoot.addView(scrollView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));

        return mainRoot;
    }

    private void renderFields(LinearLayout container, String[] fields) {
        for (String field : fields) {
            String[] parts = field.split("\\|");
            
            TextView tvLabel = new TextView(this);
            if (parts[1].contains("(*)")) {
                tvLabel.setText(android.text.Html.fromHtml("<b>" + parts[1].replace("(*)", "<font color='#D32F2F'>(*)</font>") + "</b>"));
            } else {
                tvLabel.setText(parts[1]);
                tvLabel.setTypeface(null, Typeface.BOLD);
            }
            tvLabel.setTextColor(getGradientStart());
            UiArchitect.applyText(this, tvLabel, "TEXT_LABEL");
            tvLabel.setPadding(scale(6), scale(14), 0, scale(6));
            container.addView(tvLabel);

            EditText et = new EditText(this);
            et.setHint("Awaiting node input...");
            et.setHintTextColor(getSecondaryTextColor());
            et.setTextColor(getTextColor());
            et.setBackgroundColor(Color.TRANSPARENT);
            et.setSingleLine(true);
            et.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NEXT);
            et.setTextSize(UiArchitect.getResponsiveTextSize(this, "TEXT_BODY"));
            fieldMap.put(parts[0], et);
            
            container.addView(wrapInEnterpriseCapsule(et));
        }
    }

    private void renderSectionHeader(LinearLayout container, String title) {
        TextView header = new TextView(this);
        header.setText(title);
        header.setTextColor(getGradientStart());
        UiArchitect.applyText(this, header, "TEXT_TITLE");
        header.setTypeface(null, Typeface.BOLD);
        header.setPadding(scale(6), scale(22), 0, scale(8));
        container.addView(header);
    }

    private LinearLayout.LayoutParams getCardParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, getResponsivePaddingQuota());
        return lp;
    }

    private View wrapInEnterpriseCapsule(View inner) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int hPad = getResponsivePaddingQuota();
        int vPad = scale(10);
        row.setPadding(hPad, vPad, hPad, vPad);
        
        android.graphics.drawable.GradientDrawable fieldBg = new android.graphics.drawable.GradientDrawable();
        fieldBg.setColor(getCardColor()); // Floating pottery/ceramic card color
        fieldBg.setStroke(3, getGradientStart()); 
        fieldBg.setCornerRadius(scaleRadius(20f));
        row.setBackground(fieldBg);
        
        inner.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
        row.addView(inner);
        return row;
    }

    @Override
    protected void setupLogic() {
        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (!hasUnsavedChanges()) {
                    finish();
                    return;
                }
                UiArchitect.showConfirmationDialog(OrgActivity.this, 
                    "Exit Professional Hub?", 
                    "Would you like to save your organization details before exiting?", 
                    "SAVE & EXIT", "DISCARD", 
                    () -> { if (handleOrgSave()) finish(); }, 
                    () -> finish());
            }
        });
        loadActiveOrgDossier();
    }

    private String resolveAnchorUid() {
        String safeUid = com.jdroidx.jfindme.utils.DeviceIdentityHelper.getOrGenerateAgentId(this);
        if (safeUid == null || safeUid.isEmpty()) {
            safeUid = FirebaseAuth.getInstance().getUid();
        }
        return safeUid;
    }

    private void captureInitialState() {
        initialValues.clear();
        for (String key : fieldMap.keySet()) {
            EditText et = fieldMap.get(key);
            if (et != null) initialValues.put(key, et.getText().toString().trim());
        }
    }

    private boolean hasUnsavedChanges() {
        for (String key : fieldMap.keySet()) {
            EditText et = fieldMap.get(key);
            if (et != null && !et.getText().toString().trim().equals(initialValues.getOrDefault(key, ""))) {
                return true;
            }
        }
        return false;
    }

    private void loadActiveOrgDossier() {
        String safeUid = resolveAnchorUid();
        if (safeUid == null) return;

        // 🚀 V61 Forensic Sync: Use the centralized Dossier Retrieval bridge
        java.util.Map<String, String> dossier = db.getLocalDossier(safeUid);
        if (dossier != null && !dossier.isEmpty()) {
            for (String key : fieldMap.keySet()) {
                String val = dossier.get(key);
                if (val != null) {
                    EditText et = fieldMap.get(key);
                    if (et != null) et.setText(val);
                }
            }
        }
        // Fallback to SharedPreferences for org_name & department if SQLite had blanks
        android.content.SharedPreferences sysPrefs = getSharedPreferences("system_registry", MODE_PRIVATE);
        if (fieldMap.containsKey("org_name") && fieldMap.get("org_name").getText().toString().trim().isEmpty()) {
            String prefOrg = sysPrefs.getString("org_name", "");
            if (!prefOrg.isEmpty()) fieldMap.get("org_name").setText(prefOrg);
        }
        if (fieldMap.containsKey("department") && fieldMap.get("department").getText().toString().trim().isEmpty()) {
            String prefDept = sysPrefs.getString("department", "");
            if (!prefDept.isEmpty()) fieldMap.get("department").setText(prefDept);
        }
        captureInitialState();

        // Cloud fallback if local org fields are empty
        if (fieldMap.containsKey("org_name") && fieldMap.get("org_name").getText().toString().trim().isEmpty()) {
            com.jdroidx.jfindme.data.remote.FirebaseComm.getProfileRef(safeUid).child("org").get().addOnSuccessListener(snap -> {
                if (snap.exists() && !isFinishing() && !isDestroyed()) {
                    for (String key : fieldMap.keySet()) {
                        String cloudVal = snap.child(key).getValue(String.class);
                        EditText et = fieldMap.get(key);
                        if (cloudVal != null && !cloudVal.isEmpty() && et != null && et.getText().toString().trim().isEmpty()) {
                            et.setText(cloudVal);
                        }
                    }
                    captureInitialState();
                }
            });
        }
    }

    private boolean handleOrgSave() {
        String safeUid = resolveAnchorUid();
        if (safeUid == null) {
            UiArchitect.showSlideNotificationBanner(this, "Identity Unresolved", "Hardware identity anchor not found.", true, 3000, null, null);
            return false;
        }

        String orgName = fieldMap.containsKey("org_name") && fieldMap.get("org_name") != null ? fieldMap.get("org_name").getText().toString().trim() : "";
        if (orgName.isEmpty()) {
            UiArchitect.showActionableValidationDialog(this, "Organization Name Required", 
                "Please enter an Organization or Company name to bind your enterprise profile.", 
                "OK", "DISMISS", null, null);
            return false;
        }

        ContentValues v = new ContentValues();
        Map<String, Object> cloudMap = new HashMap<>();
        android.content.SharedPreferences.Editor editor = getSharedPreferences("system_registry", MODE_PRIVATE).edit();
        
        for (String key : fieldMap.keySet()) {
            String val = fieldMap.get(key).getText().toString().trim();
            v.put(key, val);
            cloudMap.put(key, val);
            if ("org_name".equals(key)) {
                editor.putString("org_name", val);
                editor.putString("user_org", val);
            } else if ("department".equals(key)) {
                editor.putString("department", val);
                editor.putString("user_dept", val);
            }
        }
        editor.apply();
        
        v.put("uid", safeUid);

        try {
            // 🚀 Phase 1: Local Forensic Commit
            db.saveOrgDossier(v);
            
            // 🚀 Phase 2: Waterfall Cloud Sync (Gated by ProfileAclDossier.cloudSyncEnabled SSOT)
            boolean allowCloudPush = com.jdroidx.jfindme.data.model.ProfileAclDossier.loadFromLocal(this).getCloudSyncEnabled();
            if (allowCloudPush) {
                com.jdroidx.jfindme.data.remote.FirebaseComm.resolveHardwareIdentity(safeUid, agentId -> {
                    if (agentId == null || !com.jdroidx.jfindme.data.remote.FirebaseComm.isAgentIdValid(agentId)) return null;
                    com.jdroidx.jfindme.data.remote.FirebaseComm.getProfileRef(agentId).child("org").updateChildren(cloudMap);
                    
                    // Keep top-level SSOT profile fields in sync
                    Map<String, Object> topLevelUpdates = new HashMap<>();
                    if (cloudMap.containsKey("org_name")) topLevelUpdates.put("org_name", cloudMap.get("org_name"));
                    if (cloudMap.containsKey("department")) topLevelUpdates.put("dept_name", cloudMap.get("department"));
                    if (!topLevelUpdates.isEmpty()) {
                        com.jdroidx.jfindme.data.remote.FirebaseComm.getProfileRef(agentId).updateChildren(topLevelUpdates);
                    }
                    return null;
                });
            }
            
            Toast.makeText(this, allowCloudPush ? "Organization Timeline Secured Locally & Cloud." : "Organization Timeline Secured Locally (Cloud Sync Disabled).", Toast.LENGTH_SHORT).show();
            android.content.Intent syncIntent = new android.content.Intent("com.jdroidx.jfindme.ACTION_PROFILE_SYNCED");
            syncIntent.setPackage(getPackageName());
            sendBroadcast(syncIntent);
            SystemLogger.INSTANCE.i("OrgActivity", "Corporate Matrix Hardened for ID: " + safeUid);
            finish();
            return true;
        } catch (Exception e) {
            Toast.makeText(this, "Forensic Transaction Error.", Toast.LENGTH_LONG).show();
            return false;
        }
    }

    @Override
    protected void onSaveCurrentState(android.os.Bundle outState) {
        if (outState == null || fieldMap == null) return;
        for (String key : fieldMap.keySet()) {
            EditText et = fieldMap.get(key);
            if (et != null) {
                outState.putString("ORG_FIELD_" + key, et.getText().toString());
            }
        }
    }

    @Override
    protected void onUiRebuilt(android.os.Bundle savedState) {
        if (savedState == null || fieldMap == null) return;
        for (String key : fieldMap.keySet()) {
            String savedVal = savedState.getString("ORG_FIELD_" + key);
            if (savedVal != null) {
                EditText et = fieldMap.get(key);
                if (et != null) et.setText(savedVal);
            }
        }
    }
}
