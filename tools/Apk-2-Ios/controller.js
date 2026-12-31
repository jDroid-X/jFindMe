/* And2Io Controller v2 — Dynamic OOPS MVC Controller
 * Enforces: StorageAdapter persistence, HTML escaping (XSS shield), single-pass classifyAll(),
 * sequential HITL SOP gates with override dialog, slide-in/out toasts, switches, L/R toggles,
 * 3D card flipper, listbox inspector, editable Valuebase settings, XML upload, JSON/CSV/Plist export.
 */
(function () {
  "use strict";

  class And2IoController {
    constructor() {
      this.model = new window.And2IoRegistryModel();
      this.state = this.model.storage.load(() => this.createDefaultState());
      this.searchTimer = null;
      this._syncingScroll = false;
      this.syncScrollEnabled = true;
      this.bindElements();
      this.populateEraSelects();
      this.bindEvents();
      if (this.state.col2.length === 0 && this.state.col3.length === 0) {
        this.runClassify(true);
      }
      this.renderAll();
    }

    createDefaultState() {
      const baseline = this.model.getBaselineComponents();
      const checksum = this.model.computeChecksum(baseline);
      const settings = { ...this.model.defaultSettings };
      return {
        schemaVersion: this.model.schemaVersion,
        selectedEra: settings.defaultTargetEra,
        activeView: "parity",
        search: "",
        typeFilter: "ALL",
        rocasFilter: "ALL",
        settings,
        android: baseline,
        col2: [],
        col3: [],
        signoffs: {},
        sopDone: {},
        sopOverrides: {},
        lastSyncedHash: checksum,
        verifiedHash: checksum,
        actionDone: { sync: true, col2: false, col3: false, dedupe: false, export: false },
        logs: [this.makeLog("INIT", `Loaded ${settings.appDisplayName} baseline (${baseline.length} nodes, ${checksum}).`)]
      };
    }

    saveState() {
      this.model.storage.save(this.state);
    }

    esc(val) {
      return this.model.escapeHtml(val);
    }

    makeLog(phase, msg) {
      return { ts: new Date().toLocaleTimeString(), phase, msg };
    }

    pushLog(phase, msg, toastKind) {
      this.state.logs.unshift(this.makeLog(phase, msg));
      const maxLogs = this.model.toBoundedInt(this.state.settings.maxAuditLogs, this.model.defaultSettings.maxAuditLogs, 20, 500);
      if (this.state.logs.length > maxLogs) this.state.logs.length = maxLogs;
      if (this.el.footerLastAction) this.el.footerLastAction.textContent = `${phase}: ${msg}`;
      if (toastKind) this.notifyToast(msg, toastKind);
    }

    notifyToast(message, kind = "info") {
      const container = this.el.toastContainer;
      if (!container) return;
      const el = document.createElement("div");
      el.className = `toast toast-${kind}`;
      const textSpan = document.createElement("span");
      textSpan.textContent = message;
      const closeBtn = document.createElement("button");
      closeBtn.className = "toast-close";
      closeBtn.type = "button";
      closeBtn.textContent = "×";
      closeBtn.addEventListener("click", () => el.remove());
      el.appendChild(textSpan);
      el.appendChild(closeBtn);
      container.appendChild(el);
      requestAnimationFrame(() => el.classList.add("show"));
      const toastMs = this.model.toBoundedInt(this.state.settings.toastDurationMs, this.model.defaultSettings.toastDurationMs, 1000, 15000);
      setTimeout(() => {
        el.classList.remove("show");
        setTimeout(() => el.remove(), 260);
      }, toastMs);
    }

    openConfirmDialog({ title, message, showInput, options }) {
      const d = this.el.confirmDialog;
      this.el.confirmTitle.textContent = title;
      this.el.confirmMessage.textContent = message;
      this.el.confirmInput.style.display = showInput ? "block" : "none";
      this.el.confirmInput.value = "";
      this.el.confirmActions.innerHTML = "";
      for (const opt of options) {
        const btn = document.createElement("button");
        btn.type = "button";
        btn.className = `btn ${opt.cls || "btn-ghost"}`;
        btn.textContent = opt.label;
        btn.addEventListener("click", () => {
          const val = this.el.confirmInput.value.trim();
          if (opt.requireInput && !val) {
            this.notifyToast("Rationale is required for override.", "warn");
            return;
          }
          d.close();
          if (opt.onClick) opt.onClick(val);
        });
        this.el.confirmActions.appendChild(btn);
      }
      d.showModal();
    }

    bindElements() {
      const $ = id => document.getElementById(id);
      this.el = {
        eraSelect: $("era-select"),
        eraBannerText: $("era-banner-text"),
        eraBannerArch: $("era-banner-arch"),
        search: $("search-input"),
        typeFilter: $("type-filter"),
        rocasFilter: $("rocas-filter"),
        toggleTrackIpa: $("toggle-track-ipa"),
        toggleTrackPwa: $("toggle-track-pwa"),
        toggleDensityDetailed: $("toggle-density-detailed"),
        toggleDensityCompact: $("toggle-density-compact"),
        switchStrict: $("switch-strict"),
        switchDriftOnly: $("switch-drift-only"),
        switchSyncScroll: $("switch-sync-scroll"),
        btnScrollTop: $("btn-scroll-top"),
        btnScrollBottom: $("btn-scroll-bottom"),
        btnSync: $("btn-sync-android"),
        btnPasteManifest: $("btn-paste-manifest"),
        btnCol2: $("btn-refresh-col2"),
        btnCol3: $("btn-refresh-col3"),
        btnConvertApkIpa: $("btn-convert-apk-ipa"),
        btnConvertInTab: $("btn-convert-in-tab"),
        btnExportJson: $("btn-export-json"),
        btnExportCsv: $("btn-export-csv"),
        btnReset: $("btn-reset"),
        countCol1: $("count-col1"),
        countCol2: $("count-col2"),
        countCol3: $("count-col3"),
        listCol1: $("list-col1"),
        listCol2: $("list-col2"),
        listCol3: $("list-col3"),
        listDedupe: $("list-dedupe"),
        dedupeReviewStatus: $("dedupe-review-status"),
        btnConfirmDedupe: $("btn-confirm-dedupe"),
        listSop: $("list-sop"),
        componentListbox: $("component-listbox"),
        listboxDetail: $("listbox-detail"),
        plistPreview: $("plist-preview"),
        btnCopyPlist: $("btn-copy-plist"),
        btnDownloadPlist: $("btn-download-plist"),
        apkFileInput: $("apk-file-input"),
        apkInspectSummary: $("apk-inspect-summary"),
        btnDlWorkflow: $("btn-dl-workflow"),
        btnDlPrivacy: $("btn-dl-privacy"),
        btnDlManifestPlist: $("btn-dl-manifest-plist"),
        workflowPreview: $("workflow-preview"),
        privacyPreview: $("privacy-preview"),
        splashOverlay: $("build-splash-overlay"),
        splashSpinner: $("splash-spinner"),
        splashSubtitle: $("splash-subtitle"),
        splashProgressBar: $("splash-progress-bar"),
        splashSteps: $("splash-steps"),
        splashResultNote: $("splash-result-note"),
        splashBtnWf: $("splash-btn-wf"),
        splashBtnPrivacy: $("splash-btn-privacy"),
        splashBtnManifest: $("splash-btn-manifest"),
        splashBtnPlist: $("splash-btn-plist"),
        splashBtnClose: $("splash-btn-close"),
        actionLog: $("action-log"),
        setDefaultEra: $("set-default-era"),
        setDeliveryTrack: $("set-delivery-track"),
        setAutorunSwitch: $("set-autorun-switch"),
        setStrictSwitch: $("set-strict-switch"),
        setAppName: $("set-app-name"),
        setPackageId: $("set-package-id"),
        setExportPrefix: $("set-export-prefix"),
        setGeofenceCap: $("set-geofence-cap"),
        setDebounce: $("set-debounce"),
        setMaxLogs: $("set-max-logs"),
        setToastMs: $("set-toast-ms"),
        setDensityMode: $("set-density-mode"),
        btnSettingsDefaults: $("btn-settings-defaults"),
        btnSettingsSave: $("btn-settings-save"),
        kpiTotal: $("kpi-total"),
        kpiCol2: $("kpi-col2"),
        kpiCol3: $("kpi-col3"),
        kpiUnclassified: $("kpi-unclassified"),
        kpiPct: $("kpi-pct"),
        kpiHash: $("kpi-hash"),
        loopBadge: $("loop-status-badge"),
        footerLastAction: $("footer-last-action"),
        dialog: $("manifest-dialog"),
        manifestFileInput: $("manifest-file-input"),
        textarea: $("manifest-textarea"),
        manifestErr: $("manifest-error"),
        btnManifestCancel: $("btn-manifest-cancel"),
        btnManifestImport: $("btn-manifest-import"),
        confirmDialog: $("confirm-dialog"),
        confirmTitle: $("confirm-title"),
        confirmMessage: $("confirm-message"),
        confirmInput: $("confirm-input"),
        confirmActions: $("confirm-actions"),
        toastContainer: $("toast-container"),
        modeBtns: Array.from(document.querySelectorAll(".mode-btn")),
        viewPanels: Array.from(document.querySelectorAll(".view-panel"))
      };
    }

    populateEraSelects() {
      const fill = (sel, selectedId) => {
        sel.innerHTML = "";
        for (const era of this.model.eras) {
          const opt = document.createElement("option");
          opt.value = era.id;
          opt.textContent = era.label;
          if (era.id === selectedId) opt.selected = true;
          sel.appendChild(opt);
        }
      };
      fill(this.el.eraSelect, this.state.selectedEra);
      fill(this.el.setDefaultEra, this.state.settings.defaultTargetEra);
    }

    bindEvents() {
      this.el.modeBtns.forEach(btn => {
        btn.addEventListener("click", () => {
          this.state.activeView = btn.dataset.view;
          this.saveState();
          this.renderAll();
        });
      });

      this.el.btnConfirmDedupe.addEventListener("click", () => {
        this.state.actionDone.dedupe = true;
        this.pushLog("DEDUPE_REVIEW", `Confirmed review of all ${this.model.dedupeFindings.length} deduplication findings (SOP Step 4 unlocked).`, "success");
        this.saveState();
        this.renderAll();
      });

      this.el.eraSelect.addEventListener("change", () => {
        this.state.selectedEra = this.el.eraSelect.value;
        this.state.verifiedHash = "DRIFT";
        this.pushLog("ERA", `Target era set to ${this.model.getEraById(this.state.selectedEra).short}. Re-run Col 2 / Col 3.`, "warn");
        this.saveState();
        this.renderAll();
      });

      // Debounced search (supports 0ms instant filtering safely)
      this.el.search.addEventListener("input", () => {
        clearTimeout(this.searchTimer);
        const delay = this.model.toBoundedInt(this.state.settings.searchDebounceMs, this.model.defaultSettings.searchDebounceMs, 0, 1000);
        this.searchTimer = setTimeout(() => {
          this.state.search = this.el.search.value || "";
          this.renderParityColumns();
        }, delay);
      });
      this.el.typeFilter.addEventListener("change", () => {
        this.state.typeFilter = this.el.typeFilter.value;
        this.renderParityColumns();
      });
      this.el.rocasFilter.addEventListener("change", () => {
        this.state.rocasFilter = this.el.rocasFilter.value;
        this.renderParityColumns();
      });

      // Left/Right Segmented Toggles
      this.el.toggleTrackIpa.addEventListener("click", () => this.setDeliveryTrack("native_ipa"));
      this.el.toggleTrackPwa.addEventListener("click", () => this.setDeliveryTrack("legacy_pwa"));
      this.el.toggleDensityDetailed.addEventListener("click", () => this.setDensity("detailed"));
      this.el.toggleDensityCompact.addEventListener("click", () => this.setDensity("compact"));

      // On/Off Switches
      this.el.switchStrict.addEventListener("click", () => {
        this.state.settings.strictEraMode = !this.state.settings.strictEraMode;
        this.runClassify(false);
        this.notifyToast(`Strict Era Mode: ${this.state.settings.strictEraMode ? "ON" : "OFF"}`, "info");
      });
      this.el.switchDriftOnly.addEventListener("click", () => {
        this.state.settings.showOnlyNewOrDrift = !this.state.settings.showOnlyNewOrDrift;
        this.saveState();
        this.renderAll();
      });
      this.el.switchSyncScroll.addEventListener("click", () => {
        this.syncScrollEnabled = !this.syncScrollEnabled;
        this.el.switchSyncScroll.setAttribute("aria-checked", String(this.syncScrollEnabled));
        this.notifyToast(`3-Column Sync Scroll: ${this.syncScrollEnabled ? "ON" : "OFF"}`, "info");
      });
      this.el.btnScrollTop.addEventListener("click", () => this.scrollAllColumns(0));
      this.el.btnScrollBottom.addEventListener("click", () => this.scrollAllColumns(1));

      // Proportional 3-column synchronized scroll (with re-entrancy guard)
      const cols = [this.el.listCol1, this.el.listCol2, this.el.listCol3];
      cols.forEach(src => {
        src.addEventListener("scroll", () => {
          if (!this.syncScrollEnabled || this._syncingScroll) return;
          const maxSrc = src.scrollHeight - src.clientHeight;
          const ratio = maxSrc > 0 ? src.scrollTop / maxSrc : 0;
          this._syncingScroll = true;
          cols.forEach(dst => {
            if (dst === src) return;
            const maxDst = dst.scrollHeight - dst.clientHeight;
            dst.scrollTop = Math.round(ratio * Math.max(0, maxDst));
          });
          requestAnimationFrame(() => { this._syncingScroll = false; });
        }, { passive: true });
      });

      // Primary actions
      this.el.btnSync.addEventListener("click", () => this.syncAndroid());
      this.el.btnCol2.addEventListener("click", () => this.refreshCol2());
      this.el.btnCol3.addEventListener("click", () => this.refreshCol3());
      this.el.btnConvertApkIpa.addEventListener("click", () => this.runConvertSplash());
      this.el.btnConvertInTab.addEventListener("click", () => this.runConvertSplash());
      this.el.splashBtnClose.addEventListener("click", () => this.el.splashOverlay.classList.remove("active"));
      this.el.splashBtnWf.addEventListener("click", () => this.performExport("workflow"));
      this.el.splashBtnPrivacy.addEventListener("click", () => this.performExport("privacy"));
      this.el.splashBtnManifest.addEventListener("click", () => this.performExport("ota_manifest"));
      this.el.splashBtnPlist.addEventListener("click", () => this.performExport("plist"));
      this.el.btnExportJson.addEventListener("click", () => this.exportFile("json"));
      this.el.btnExportCsv.addEventListener("click", () => this.exportFile("csv"));
      this.el.btnCopyPlist.addEventListener("click", () => this.copyPlist());
      this.el.btnDownloadPlist.addEventListener("click", () => this.exportFile("plist"));
      this.el.apkFileInput.addEventListener("change", evt => {
        const f = evt.target.files && evt.target.files[0];
        if (!f) return;
        const mb = (f.size / (1024 * 1024)).toFixed(2);
        this.el.apkInspectSummary.textContent = `Selected APK: ${f.name} (${mb} MB). Ready to pair with generated ios-build.yml & PrivacyInfo.xcprivacy (no binary rename performed).`;
        this.pushLog("APK_INSPECT", `Inspected local APK metadata: ${f.name} (${mb} MB).`, "info");
        this.saveState();
      });
      this.el.btnDlWorkflow.addEventListener("click", () => this.exportFile("workflow"));
      this.el.btnDlPrivacy.addEventListener("click", () => this.exportFile("privacy"));
      this.el.btnDlManifestPlist.addEventListener("click", () => this.exportFile("ota_manifest"));
      this.el.btnReset.addEventListener("click", () => this.promptReset());

      // Manifest dialog + file picker
      this.el.btnPasteManifest.addEventListener("click", () => {
        this.el.manifestErr.textContent = "";
        this.el.dialog.showModal();
      });
      this.el.manifestFileInput.addEventListener("change", evt => {
        const file = evt.target.files && evt.target.files[0];
        if (!file) return;
        const reader = new FileReader();
        reader.onload = () => { this.el.textarea.value = String(reader.result || ""); };
        reader.readAsText(file);
      });
      this.el.btnManifestCancel.addEventListener("click", () => this.el.dialog.close());
      this.el.btnManifestImport.addEventListener("click", () => this.importManifestFromDialog());

      // Listbox inspector
      this.el.componentListbox.addEventListener("change", () => this.renderListboxDetail());

      // Settings drawer (12 grouped editable Valuebase settings)
      const toggleSwitchEl = el => {
        const next = el.getAttribute("aria-checked") !== "true";
        el.setAttribute("aria-checked", String(next));
      };
      this.el.setAutorunSwitch.addEventListener("click", () => toggleSwitchEl(this.el.setAutorunSwitch));
      this.el.setStrictSwitch.addEventListener("click", () => toggleSwitchEl(this.el.setStrictSwitch));
      this.el.btnSettingsDefaults.addEventListener("click", () => {
        clearTimeout(this.searchTimer);
        this.searchTimer = null;
      this._syncingScroll = false;
      this.syncScrollEnabled = true;
        this.state.settings = { ...this.model.defaultSettings };
        this.state.selectedEra = this.state.settings.defaultTargetEra;
        this.populateEraSelects();
        this.el.eraSelect.value = this.state.selectedEra;
        this.runClassify(true, true);
        this.pushLog("SETTINGS", "Restored all 12 Valuebase default settings.", "info");
        this.saveState();
        this.renderAll();
      });
      this.el.btnSettingsSave.addEventListener("click", () => {
        clearTimeout(this.searchTimer);
        this.searchTimer = null;
      this._syncingScroll = false;
      this.syncScrollEnabled = true;
        const s = this.state.settings;
        const d = this.model.defaultSettings;
        s.defaultTargetEra = this.el.setDefaultEra.value;
        s.deliveryTrack = this.el.setDeliveryTrack.value;
        s.autoRunPipelineOnSync = this.el.setAutorunSwitch.getAttribute("aria-checked") === "true";
        s.strictEraMode = this.el.setStrictSwitch.getAttribute("aria-checked") === "true";
        s.appDisplayName = (this.el.setAppName.value || "").trim() || d.appDisplayName;
        s.packageId = (this.el.setPackageId.value || "").trim() || d.packageId;
        s.exportPrefix = (this.el.setExportPrefix.value || "").trim() || d.exportPrefix;
        s.iosGeofenceMaxRegions = this.model.toBoundedInt(this.el.setGeofenceCap.value, d.iosGeofenceMaxRegions, 1, 100);
        s.searchDebounceMs = this.model.toBoundedInt(this.el.setDebounce.value, d.searchDebounceMs, 0, 1000);
        s.maxAuditLogs = this.model.toBoundedInt(this.el.setMaxLogs.value, d.maxAuditLogs, 20, 500);
        s.toastDurationMs = this.model.toBoundedInt(this.el.setToastMs.value, d.toastDurationMs, 1000, 15000);
        s.densityMode = this.el.setDensityMode.value;
        this.state.selectedEra = s.defaultTargetEra;
        this.el.eraSelect.value = s.defaultTargetEra;
        this.runClassify(true, true);
        this.pushLog("SETTINGS", `Saved 12 settings (era=${s.defaultTargetEra}, app=${s.appDisplayName}, track=${s.deliveryTrack}, debounce=${s.searchDebounceMs}ms, toast=${s.toastDurationMs}ms).`, "success");
        this.saveState();
        this.renderAll();
      });
    }

    setDeliveryTrack(track) {
      this.state.settings.deliveryTrack = track;
      this.runClassify(false);
      this.notifyToast(`Switched to ${track === "native_ipa" ? "Track A: Native .ipa" : "Track B: Legacy PWA"}`, "info");
    }

    setDensity(mode) {
      this.state.settings.densityMode = mode;
      this.saveState();
      this.renderAll();
    }

    /**
     * Single-pass shared classifier eliminating duplicate loop between Col 2 & Col 3
     */
    runClassify(silent, closeLoop = true) {
      const { col2, col3 } = this.model.classifyAll(this.state.android, this.state.selectedEra, this.state.settings);
      this.state.col2 = col2;
      if (closeLoop) {
        this.state.col3 = col3;
        this.state.lastSyncedHash = this.model.computeChecksum(this.state.android);
        this.state.verifiedHash = this.state.lastSyncedHash;
        this.state.actionDone.col2 = true;
        this.state.actionDone.col3 = true;
      } else {
        this.state.actionDone.col2 = true;
      }
      if (!silent) {
        this.pushLog(
          closeLoop ? "COL3_PROMOTE" : "COL2_CHECK",
          closeLoop
            ? `Closed-loop synced: ${col2.length} blocked/degraded, ${col3.length} IPA-ready (${this.state.verifiedHash}).`
            : `Verified ${this.state.android.length} nodes: ${col2.length} blocked/degraded/era-gated.`,
          closeLoop ? "success" : "info"
        );
      }
      this.saveState();
      this.renderAll();
    }

    syncAndroid() {
      const existingNames = new Set(this.state.android.map(x => x.name));
      const baseline = this.model.getBaselineComponents();
      let added = 0;
      for (const b of baseline) {
        if (!existingNames.has(b.name)) {
          this.state.android.push({ ...b, isNew: true });
          added++;
        }
      }
      this.state.lastSyncedHash = this.model.computeChecksum(this.state.android);
      this.state.actionDone.sync = true;
      if (added > 0) this.state.verifiedHash = "DRIFT";
      if (this.state.settings.autoRunPipelineOnSync) {
        this.runClassify(true, true);
      }
      this.pushLog("COL1_SYNC", `Synced Android baseline (${this.state.android.length} total, +${added} new).`, "success");
      this.saveState();
      this.renderAll();
    }

    importManifestFromDialog() {
      try {
        const parsed = this.model.parseManifestXml(this.el.textarea.value);
        const pkgId = this.state.settings.packageId;
        const existingNorm = new Set(this.state.android.map(x => this.model.normalizeComponentName(x.name, pkgId)));
        let added = 0;
        let skippedDupes = 0;
        for (const item of parsed) {
          const norm = this.model.normalizeComponentName(item.name, pkgId);
          if (!existingNorm.has(norm)) {
            const inferred = this.model.inferComponentFromXml(item.name, item.type);
            this.state.android.push({ ...inferred, source: "manifest_xml", isNew: true, syncedAt: new Date().toISOString() });
            existingNorm.add(norm);
            added++;
          } else {
            skippedDupes++;
          }
        }
        this.state.lastSyncedHash = this.model.computeChecksum(this.state.android);
        this.state.actionDone.sync = true;
        if (added > 0) this.state.verifiedHash = "DRIFT";
        this.el.dialog.close();
        if (this.state.settings.autoRunPipelineOnSync && added > 0) {
          this.runClassify(true, true);
        }
        this.pushLog("XML_SYNC", `Parsed ${parsed.length} manifest nodes (+${added} new, ${skippedDupes} duplicate/existing skipped).`, "success");
        this.saveState();
        this.renderAll();
      } catch (err) {
        this.el.manifestErr.textContent = err.message;
        this.notifyToast(err.message, "error");
      }
    }

    refreshCol2() {
      this.runClassify(false, false);
    }

    refreshCol3() {
      this.runClassify(false, true);
      this.state.android = this.state.android.map(c => ({ ...c, isNew: false }));
      if (this.state.settings.showOnlyNewOrDrift) {
        this.state.settings.showOnlyNewOrDrift = false;
        this.notifyToast("Loop closed: turned off 'New Only' filter so all synced items remain visible.", "info");
      }
      this.saveState();
      this.renderAll();
    }

    promptReset() {
      this.openConfirmDialog({
        title: "Reset And2Io Workspace",
        message: "Choose how to reset your workspace. Nothing in your Android project files is deleted.",
        showInput: false,
        options: [
          { label: "Cancel", cls: "btn-ghost" },
          {
            label: "Reset Baseline Only (Keep Settings)",
            cls: "btn-warn",
            onClick: () => {
              const keptSettings = { ...this.state.settings };
              this.state = this.createDefaultState();
              this.state.settings = keptSettings;
              this.state.selectedEra = keptSettings.defaultTargetEra;
              this.runClassify(true, true);
              this.populateEraSelects();
              this.pushLog("RESET", "Reset baseline components while keeping saved settings.", "info");
              this.saveState();
              this.renderAll();
            }
          },
          {
            label: "Full Factory Reset",
            cls: "btn-danger",
            onClick: () => {
              this.model.storage.clear();
              this.state = this.createDefaultState();
              this.runClassify(true, true);
              this.populateEraSelects();
              this.pushLog("RESET", "Cleared all persisted state and restored factory defaults.", "warn");
              this.renderAll();
            }
          }
        ]
      });
    }

    exportFile(kind) {
      if (this.getLoopStatus() === "DRIFT_DETECTED") {
        this.openConfirmDialog({
          title: "Loop Drift Detected — Export Guard",
          message: "Current parity state has DRIFT_DETECTED against the Android baseline. Sync Col 3 first for an accurate snapshot, or export the stale snapshot anyway.",
          showInput: false,
          options: [
            { label: "Cancel", cls: "btn-ghost" },
            {
              label: "Sync Col 3 & Export",
              cls: "btn-col3",
              onClick: () => {
                this.refreshCol3();
                this.performExport(kind);
              }
            },
            {
              label: "Export Stale Snapshot Anyway",
              cls: "btn-warn",
              onClick: () => this.performExport(kind)
            }
          ]
        });
        return;
      }
      this.performExport(kind);
    }

    performExport(kind) {
      const era = this.model.getEraById(this.state.selectedEra);
      const dateStr = new Date().toISOString().slice(0, 10);
      const prefix = this.model.sanitizeFilename(this.state.settings.exportPrefix, this.model.defaultSettings.exportPrefix);
      const safeApp = this.model.sanitizeFilename(this.state.settings.appDisplayName, this.model.defaultSettings.appDisplayName);
      let content = "";
      let mime = "text/plain";
      let filename = `${prefix}-${era.id}-${dateStr}.txt`;
      if (kind === "json") {
        content = JSON.stringify({
          tool: "And2Io",
          appDisplayName: this.state.settings.appDisplayName,
          packageId: this.state.settings.packageId,
          schemaVersion: this.model.schemaVersion,
          exportedAt: new Date().toISOString(),
          targetEra: era,
          settings: this.state.settings,
          checksum: this.state.lastSyncedHash,
          loopStatus: this.getLoopStatus(),
          col2_notWorkingInIos: this.state.col2,
          col3_workingInIos: this.state.col3,
          dedupeFindings: this.model.dedupeFindings,
          hitlSignoffs: this.state.signoffs,
          sopCompletions: this.state.sopDone,
          sopOverrides: this.state.sopOverrides
        }, null, 2);
        mime = "application/json";
        filename = `${prefix}-${era.id}-${dateStr}.json`;
      } else if (kind === "csv") {
        content = this.model.generateCsvReport(this.state.col2, this.state.col3);
        mime = "text/csv";
        filename = `${prefix}-${era.id}-${dateStr}.csv`;
      } else if (kind === "plist") {
        content = this.model.generateInfoPlistSnippet(this.state.col3, era, this.state.settings);
        mime = "application/xml";
        filename = `Info.plist.hint-${safeApp}-${era.id}.xml`;
      } else if (kind === "workflow") {
        content = this.model.generateGitHubActionsIosWorkflow(era, this.state.settings);
        mime = "text/yaml";
        filename = `ios-build-${safeApp}.yml`;
      } else if (kind === "privacy") {
        content = this.model.generatePrivacyManifest(era, this.state.settings);
        mime = "application/xml";
        filename = `PrivacyInfo.xcprivacy`;
      } else if (kind === "ota_manifest") {
        content = this.model.generateOtaManifestPlist(era, this.state.settings);
        mime = "application/xml";
        filename = `manifest.plist`;
      }
      const blob = new Blob([content], { type: mime });
      const url = URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = filename;
      a.click();
      URL.revokeObjectURL(url);
      this.state.actionDone.export = true;
      this.pushLog("EXPORT", `Downloaded ${filename}`, "success");
      this.saveState();
      this.renderAll();
    }

    copyPlist() {
      const text = this.el.plistPreview.textContent || "";
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(text).then(
          () => this.notifyToast("Copied Info.plist hint to clipboard.", "success"),
          () => this.notifyToast("Clipboard copy blocked by browser.", "warn")
        );
      }
    }

    getLoopStatus() {
      const current = this.model.computeChecksum(this.state.android);
      const classified = this.state.col2.length + this.state.col3.length;
      return (this.state.verifiedHash === current && classified === this.state.android.length)
        ? "SYNCED"
        : "DRIFT_DETECTED";
    }

    matchesFilter(item) {
      if (this.state.settings.showOnlyNewOrDrift && !item.isNew) return false;
      if (this.state.typeFilter !== "ALL" && item.type !== this.state.typeFilter) return false;
      if (this.state.rocasFilter !== "ALL" && item.rocas !== this.state.rocasFilter) return false;
      const q = this.state.search.trim().toLowerCase();
      if (!q) return true;
      return `${item.name} ${item.type} ${item.group || ""} ${item.note || ""} ${item.iosEquiv || ""} ${item.rocas || ""}`.toLowerCase().includes(q);
    }

    scrollAllColumns(ratio) {
      this._syncingScroll = true;
      [this.el.listCol1, this.el.listCol2, this.el.listCol3].forEach(c => {
        const max = Math.max(0, c.scrollHeight - c.clientHeight);
        c.scrollTop = Math.round(ratio * max);
      });
      requestAnimationFrame(() => { this._syncingScroll = false; });
    }

    runConvertSplash() {
      const era = this.model.getEraById(this.state.selectedEra);
      const s = this.state.settings;
      const stages = [
        { label: `1. Verify Android baseline (${this.state.android.length} nodes, ${this.model.computeChecksum(this.state.android)})`, action: () => this.syncAndroid() },
        { label: `2. Classify iOS era parity (${era.short})`, action: () => this.runClassify(true, true) },
        { label: `3. Generate Info.plist permissions hint (v${s.appVersion}, Build ${s.appVersionCode})`, action: () => this.model.generateInfoPlistSnippet(this.state.col3, era, s) },
        { label: "4. Generate PrivacyInfo.xcprivacy (iOS 17+ manifest)", action: () => this.model.generatePrivacyManifest(era, s) },
        { label: "5. Generate ios-build.yml (macos-latest Xcode) + manifest.plist", action: () => {
          this.model.generateGitHubActionsIosWorkflow(era, s);
          this.model.generateOtaManifestPlist(era, s);
        } }
      ];

      this.el.splashOverlay.classList.add("active");
      this.el.splashSpinner.className = "splash-spinner";
      this.el.splashSpinner.textContent = "";
      this.el.splashSubtitle.textContent = `Running transformation pipeline for ${s.appDisplayName} v${s.appVersion} (Build ${s.appVersionCode})...`;
      this.el.splashProgressBar.style.width = "0%";
      this.el.splashResultNote.style.display = "none";
      [this.el.splashBtnWf, this.el.splashBtnPrivacy, this.el.splashBtnManifest, this.el.splashBtnPlist].forEach(b => { b.style.display = "none"; });
      this.el.splashSteps.innerHTML = stages.map((st, i) => `<div class="splash-step" id="splash-stage-${i}">⏳ ${this.esc(st.label)}</div>`).join("");

      let idx = 0;
      const runNext = () => {
        if (idx >= stages.length) {
          this.el.splashSpinner.className = "splash-spinner done";
          this.el.splashSpinner.textContent = "✓";
          this.el.splashSubtitle.textContent = "Kit ready! Download files below to compile the real .ipa on macOS / GitHub Actions.";
          this.el.splashProgressBar.style.width = "100%";
          this.el.splashResultNote.style.display = "block";
          [this.el.splashBtnWf, this.el.splashBtnPrivacy, this.el.splashBtnManifest, this.el.splashBtnPlist].forEach(b => { b.style.display = "inline-flex"; });
          this.pushLog("CONVERT_KIT", `Splash pipeline complete: v${s.appVersion} (Build ${s.appVersionCode}) build kit ready (${this.state.col3.length} IPA-suitable, ${this.state.col2.length} blocked).`, "success");
          this.saveState();
          this.renderAll();
          return;
        }
        const el = document.getElementById(`splash-stage-${idx}`);
        if (el) { el.className = "splash-step running"; el.textContent = `⚙ ${stages[idx].label}`; }
        stages[idx].action();
        const pct = Math.round(((idx + 1) / stages.length) * 100);
        this.el.splashProgressBar.style.width = `${pct}%`;
        setTimeout(() => {
          if (el) { el.className = "splash-step done"; el.textContent = `✓ ${stages[idx].label}`; }
          idx++;
          runNext();
        }, 240);
      };
      runNext();
    }

    shortName(fqcn) {
      if (fqcn.includes("/")) return fqcn.slice(fqcn.lastIndexOf("/") + 1) || fqcn;
      const parts = fqcn.split(".");
      return parts[parts.length - 1] || fqcn;
    }

    renderFlipCardHtml(item, mode) {
      const ev = item.eval || this.model.evaluateComponent(item, this.state.selectedEra, this.state.settings);
      const sevClass = `sev-${ev.severity}`;
      const newClass = item.isNew ? "is-new" : "";
      const chips = [
        `<span class="chip chip-type">${this.esc(item.type)}</span>`,
        item.rocas ? `<span class="chip chip-rocas">ROCAS-${this.esc(item.rocas)}</span>` : "",
        item.isNew ? `<span class="chip chip-new">NEW</span>` : "",
        item.dedupeRef ? `<span class="chip chip-dup">${this.esc(item.dedupeRef)}</span>` : ""
      ];
      if (mode === "col2") {
        const sc = ev.severity === "HARD_BLOCK" ? "chip-hard" : ev.severity === "DEGRADED" ? "chip-deg" : "chip-era";
        chips.push(`<span class="chip ${sc}">${this.esc(ev.severity)}</span>`);
      } else if (mode === "col3") {
        chips.push(`<span class="chip chip-ok">${this.esc(ev.severity)}</span>`);
      }
      const checked = Boolean(this.state.signoffs[item.name]);
      const signoffHtml = mode === "col3"
        ? `<div class="signoff-row"><label><input type="checkbox" data-signoff="${this.esc(item.name)}" ${checked ? "checked" : ""} /> HITL Sign-Off</label><span>Min: ${this.esc(ev.minEraLabel)}</span></div>`
        : "";
      const extraLine = (mode === "col2" || mode === "col3")
        ? `<div class="card-equiv"><strong>iOS:</strong> ${this.esc(ev.iosEquiv)}</div>`
        : "";

      return `
        <div class="flip-container">
          <div class="flip-card">
            <article class="comp-card flip-face ${mode === "col1" ? "" : sevClass} ${newClass}">
              <div class="card-top">
                <div class="card-name">${this.esc(this.shortName(item.name))}</div>
                <div class="chips">${chips.join("")}</div>
              </div>
              <div class="card-fqcn">${this.esc(item.name)}</div>
              <div class="card-note">${this.esc(ev.reason || item.note || "")}</div>
              ${extraLine}
              ${signoffHtml}
              <div class="flip-hint">Click to flip ↻</div>
            </article>
            <article class="comp-card flip-face flip-back ${sevClass}">
              <div class="card-top">
                <strong>${this.esc(this.shortName(item.name))} — Validation</strong>
                <span class="chip chip-type">${this.esc(item.group || "-")}</span>
              </div>
              <div class="card-equiv"><strong>iOS Target:</strong> ${this.esc(ev.iosEquiv)}</div>
              <div class="card-note"><strong>Min Era:</strong> ${this.esc(ev.minEraLabel)}</div>
              <div class="card-note"><strong>Gate:</strong> ${this.esc(ev.validationRule || "Verify FR/BFR parity.")}</div>
              <div class="flip-hint">Click to flip back ↺</div>
            </article>
          </div>
        </div>`;
    }

    renderParityColumns() {
      const bindFlip = container => {
        container.querySelectorAll(".flip-container").forEach(fc => {
          fc.addEventListener("click", evt => {
            if (evt.target.tagName === "INPUT" || evt.target.tagName === "LABEL") return;
            fc.classList.toggle("flipped");
          });
        });
      };

      const c1 = this.state.android.filter(x => this.matchesFilter(x));
      const c2 = this.state.col2.filter(x => this.matchesFilter(x));
      const c3 = this.state.col3.filter(x => this.matchesFilter(x));

      this.el.countCol1.textContent = c1.length;
      this.el.countCol2.textContent = c2.length;
      this.el.countCol3.textContent = c3.length;

      this.el.listCol1.innerHTML = c1.length ? c1.map(x => this.renderFlipCardHtml(x, "col1")).join("") : `<div class="muted-empty">No matching Android components.</div>`;
      this.el.listCol2.innerHTML = c2.length ? c2.map(x => this.renderFlipCardHtml(x, "col2")).join("") : `<div class="muted-empty">No blocked/degraded items match filters.</div>`;
      this.el.listCol3.innerHTML = c3.length ? c3.map(x => this.renderFlipCardHtml(x, "col3")).join("") : `<div class="muted-empty">Click "3. Refresh Col 3" to populate.</div>`;

      bindFlip(this.el.listCol1);
      bindFlip(this.el.listCol2);
      bindFlip(this.el.listCol3);

      this.el.listCol3.querySelectorAll("input[data-signoff]").forEach(cb => {
        cb.addEventListener("change", () => {
          this.state.signoffs[cb.dataset.signoff] = cb.checked;
          this.saveState();
        });
      });
    }

    renderDedupe() {
      const reviewed = Boolean(this.state.actionDone.dedupe);
      if (this.el.dedupeReviewStatus) {
        this.el.dedupeReviewStatus.textContent = reviewed ? "Reviewed (Gate Unlocked)" : "Pending Review";
        this.el.dedupeReviewStatus.className = `chip ${reviewed ? "chip-ok" : "chip-deg"}`;
      }
      if (this.el.btnConfirmDedupe) {
        this.el.btnConfirmDedupe.textContent = reviewed ? "Dedupe Review Confirmed ✓" : "Confirm Dedupe Review Complete";
      }
      this.el.listDedupe.innerHTML = this.model.dedupeFindings.map(d => `
        <article class="section-card" style="border-left:4px solid ${d.severity === "HIGH" ? "#dc2626" : d.severity === "MEDIUM" ? "#d97706" : "#0284c7"};">
          <div class="card-top">
            <strong>${this.esc(d.title)}</strong>
            <div class="chips">
              <span class="chip chip-dup">${this.esc(d.id)}</span>
              <span class="chip ${d.severity === "HIGH" ? "chip-hard" : "chip-deg"}">${this.esc(d.severity)}</span>
              <span class="chip chip-rocas">${this.esc(d.action)}</span>
            </div>
          </div>
          <div class="card-fqcn" style="margin:3px 0;">${this.esc(d.location)}</div>
          <div class="card-note">${this.esc(d.detail)}</div>
        </article>`).join("");
    }

    renderSop() {
      const loopSynced = this.getLoopStatus() === "SYNCED";
      this.el.listSop.innerHTML = this.model.sopTemplate.map(step => {
        const isDone = Boolean(this.state.sopDone[step.id]);
        const isStep8 = step.id === 8;
        const reqOk = isStep8
          ? loopSynced
          : (!step.requiresAction || Boolean(this.state.actionDone[step.requiresAction]));
        const lockLabel = isStep8 ? "loopStatus === SYNCED" : step.requiresAction;
        const override = this.state.sopOverrides[step.id];
        return `
          <div class="sop-step ${isDone ? "done" : (!reqOk ? "blocked" : "")}">
            <div class="sop-step-left">
              <div class="sop-num">${step.id}</div>
              <div>
                <div style="font-weight:700;">${this.esc(step.title)}</div>
                <div class="card-note"><strong>Owner:</strong> ${this.esc(step.owner)} · <strong>Gate:</strong> ${this.esc(step.gate)}</div>
                ${!reqOk && !override ? `<div style="font-size:10.5px; color:var(--warn);">Gate locked until action completes: <code>${this.esc(lockLabel)}</code></div>` : ""}
                ${override ? `<div style="font-size:10.5px; color:var(--purple);">Override rationale: ${this.esc(override)}</div>` : ""}
              </div>
            </div>
            <label style="font-weight:700; cursor:pointer; white-space:nowrap;">
              <input type="checkbox" data-sop="${step.id}" ${isDone ? "checked" : ""} /> Done
            </label>
          </div>`;
      }).join("");

      this.el.listSop.querySelectorAll("input[data-sop]").forEach(cb => {
        cb.addEventListener("change", () => {
          const stepId = Number(cb.dataset.sop);
          const step = this.model.sopTemplate.find(s => s.id === stepId);
          const isStep8 = step.id === 8;
          const reqOk = isStep8
            ? (this.getLoopStatus() === "SYNCED")
            : (!step.requiresAction || Boolean(this.state.actionDone[step.requiresAction]));
          const lockLabel = isStep8 ? "loopStatus === SYNCED (run Refresh Col 3)" : step.requiresAction;
          if (cb.checked && !reqOk) {
            cb.checked = false;
            this.openConfirmDialog({
              title: `SOP Gate Locked — Step ${stepId}`,
              message: `Prerequisite "${lockLabel}" is incomplete. Complete it first, or enter a documented HITL override rationale.`,
              showInput: true,
              options: [
                { label: "Cancel", cls: "btn-ghost" },
                {
                  label: "Override & Mark Done",
                  cls: "btn-warn",
                  requireInput: true,
                  onClick: rationale => {
                    this.state.sopOverrides[stepId] = rationale;
                    this.state.sopDone[stepId] = true;
                    this.pushLog("SOP_OVERRIDE", `Step ${stepId} overridden: ${rationale}`, "warn");
                    this.saveState();
                    this.renderAll();
                  }
                }
              ]
            });
            return;
          }
          this.state.sopDone[stepId] = cb.checked;
          this.pushLog("SOP", `Step ${stepId} marked ${cb.checked ? "DONE" : "PENDING"}.`, cb.checked ? "success" : "info");
          this.saveState();
          this.renderAll();
        });
      });
    }

    renderListbox() {
      const sel = this.el.componentListbox;
      const prev = sel.value;
      sel.innerHTML = "";
      for (const comp of this.state.android) {
        const opt = document.createElement("option");
        opt.value = comp.name;
        opt.textContent = `[${comp.type}] ${this.shortName(comp.name)}`;
        sel.appendChild(opt);
      }
      if (prev) sel.value = prev;
      else if (sel.options.length > 0) sel.selectedIndex = 0;
      this.renderListboxDetail();
    }

    renderListboxDetail() {
      const name = this.el.componentListbox.value;
      const comp = this.state.android.find(x => x.name === name);
      if (!comp) {
        this.el.listboxDetail.textContent = "Select a component from the listbox.";
        return;
      }
      const ev = this.model.evaluateComponent(comp, this.state.selectedEra, this.state.settings);
      this.el.listboxDetail.innerHTML = `
        <div class="card-top"><strong>${this.esc(this.shortName(comp.name))}</strong><span class="chip chip-type">${this.esc(ev.bucket.toUpperCase())} · ${this.esc(ev.severity)}</span></div>
        <div class="card-fqcn">${this.esc(comp.name)}</div>
        <div class="card-note"><strong>Group:</strong> ${this.esc(comp.group)} · <strong>ROCAS:</strong> ${this.esc(comp.rocas)} · <strong>Min Era:</strong> ${this.esc(ev.minEraLabel)}</div>
        <div class="card-equiv"><strong>iOS Mapping:</strong> ${this.esc(ev.iosEquiv)}</div>
        <div class="card-note"><strong>Validation Rule:</strong> ${this.esc(ev.validationRule)}</div>
        <div class="card-note">${this.esc(ev.reason)}</div>`;
    }

    renderTelemetry() {
      const era = this.model.getEraById(this.state.selectedEra);
      this.renderListbox();
      this.el.plistPreview.textContent = this.model.generateInfoPlistSnippet(this.state.col3, era, this.state.settings);
      if (this.el.workflowPreview) {
        this.el.workflowPreview.textContent = this.model.generateGitHubActionsIosWorkflow(era, this.state.settings);
      }
      if (this.el.privacyPreview) {
        this.el.privacyPreview.textContent = this.model.generatePrivacyManifest(era, this.state.settings);
      }
      this.el.actionLog.innerHTML = this.state.logs
        .map(l => `<div><strong>[${this.esc(l.ts)}]</strong> <span style="color:var(--primary);">${this.esc(l.phase)}</span> — ${this.esc(l.msg)}</div>`)
        .join("");
    }

    renderSettings() {
      const s = this.state.settings;
      this.el.setDefaultEra.value = s.defaultTargetEra;
      this.el.setDeliveryTrack.value = s.deliveryTrack;
      this.el.setAutorunSwitch.setAttribute("aria-checked", String(Boolean(s.autoRunPipelineOnSync)));
      this.el.setStrictSwitch.setAttribute("aria-checked", String(Boolean(s.strictEraMode)));
      this.el.setAppName.value = s.appDisplayName;
      this.el.setPackageId.value = s.packageId;
      this.el.setExportPrefix.value = s.exportPrefix;
      this.el.setGeofenceCap.value = s.iosGeofenceMaxRegions;
      this.el.setDebounce.value = s.searchDebounceMs;
      this.el.setMaxLogs.value = s.maxAuditLogs;
      this.el.setToastMs.value = s.toastDurationMs;
      this.el.setDensityMode.value = s.densityMode;
    }

    renderAll() {
      const era = this.model.getEraById(this.state.selectedEra);
      this.el.eraBannerText.textContent = `${era.label}: ${era.warning}`;
      this.el.eraBannerArch.textContent = era.arch;

      document.body.classList.toggle("density-compact", this.state.settings.densityMode === "compact");
      if (this.el.eraSelect.value !== this.state.selectedEra) this.el.eraSelect.value = this.state.selectedEra;
      if (this.el.typeFilter.value !== this.state.typeFilter) this.el.typeFilter.value = this.state.typeFilter;
      if (this.el.rocasFilter.value !== this.state.rocasFilter) this.el.rocasFilter.value = this.state.rocasFilter;
      this.el.toggleTrackIpa.classList.toggle("active", this.state.settings.deliveryTrack !== "legacy_pwa");
      this.el.toggleTrackPwa.classList.toggle("active", this.state.settings.deliveryTrack === "legacy_pwa");
      this.el.toggleDensityDetailed.classList.toggle("active", this.state.settings.densityMode !== "compact");
      this.el.toggleDensityCompact.classList.toggle("active", this.state.settings.densityMode === "compact");
      this.el.switchStrict.setAttribute("aria-checked", String(Boolean(this.state.settings.strictEraMode)));
      this.el.switchDriftOnly.setAttribute("aria-checked", String(Boolean(this.state.settings.showOnlyNewOrDrift)));

      this.el.modeBtns.forEach(b => b.classList.toggle("active", b.dataset.view === this.state.activeView));
      this.el.viewPanels.forEach(p => p.classList.toggle("active", p.id === `view-${this.state.activeView}`));

      this.renderParityColumns();
      this.renderDedupe();
      this.renderSop();
      this.renderTelemetry();
      this.renderSettings();

      const total = this.state.android.length;
      const c2 = this.state.col2.length;
      const c3 = this.state.col3.length;
      const unclassified = Math.max(0, total - (c2 + c3));
      const pct = total ? Math.round((c3 / total) * 100) : 0;
      const hash = this.model.computeChecksum(this.state.android);
      const status = this.getLoopStatus();

      this.el.kpiTotal.textContent = total;
      this.el.kpiCol2.textContent = c2;
      this.el.kpiCol3.textContent = c3;
      this.el.kpiUnclassified.textContent = unclassified;
      this.el.kpiPct.textContent = `${pct}%`;
      this.el.kpiHash.textContent = hash;
      this.el.loopBadge.textContent = status;
      this.el.loopBadge.className = `loop-badge ${status === "SYNCED" ? "loop-synced" : "loop-drift"}`;
    }
  }

  document.addEventListener("DOMContentLoaded", () => {
    window.and2io = new And2IoController();
  });
})();
