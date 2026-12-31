#!/usr/bin/env node
/* And2Io Permanent Closed-Loop Regression Gate (zero dependencies)
 * Usage: node tools/and2io/verify_and2io.js
 * Verifies:
 *   1. DOM ID & Mode Tab parity (View <-> Controller)
 *   2. Static OOPS/MVC hygiene (no raw localStorage in Controller, no falsy Number(...||...))
 *   3. 51/51 AndroidManifest.xml parity (+1 data_processor.py = 52 nodes)
 *   4. All 6 iOS eras maintain invariant Col 1 == Col 2 + Col 3 (Unclassified == 0)
 *   5. Security & boundary helpers (XML escape, falsy-0, FQCN normalize, filename sanitize)
 *   6. 3-Tier And2IoStorageAdapter (Master/SubMaster/Transaction) save/load/migrate/FK cleanup/clear
 *   7. Cross-tier guards (Settings era sync, searchTimer clear, Dedupe gate, Step 8 SYNCED lock, Export drift guard, renderAll dropdown sync)
 */
"use strict";

const fs = require("fs");
const path = require("path");
const vm = require("vm");
const assert = require("assert");

const ROOT = path.resolve(__dirname, "../..");
const html = fs.readFileSync(path.join(__dirname, "index.html"), "utf8");
const modelSrc = fs.readFileSync(path.join(__dirname, "model.js"), "utf8");
const ctrlSrc = fs.readFileSync(path.join(__dirname, "controller.js"), "utf8");
const manifest = fs.readFileSync(path.join(ROOT, "jButterFly/src/main/AndroidManifest.xml"), "utf8");

// 1. Controller DOM IDs & mode tabs
const idRefs = [...ctrlSrc.matchAll(/\$\("([^"]+)"\)/g)].map(m => m[1]);
const missingIds = idRefs.filter(id => !html.includes(`id="${id}"`));
assert.strictEqual(missingIds.length, 0, "Missing DOM IDs: " + missingIds.join(", "));

const tabs = [...html.matchAll(/data-view="([^"]+)"/g)].map(m => m[1]);
const missingPanels = tabs.filter(t => !html.includes(`id="view-${t}"`));
assert.strictEqual(missingPanels.length, 0, "Missing view panels: " + missingPanels.join(", "));

// 2. OOPS/MVC static hygiene
assert.strictEqual((ctrlSrc.match(/localStorage/g) || []).length, 0, "Raw localStorage found in controller.js");
assert.strictEqual((ctrlSrc.match(/Number\([^)]*\|\|/g) || []).length, 0, "Falsy Number(...||...) found in controller.js");
assert.strictEqual(ctrlSrc.includes('btn.dataset.view === "dedupe"'), false, "Auto-dedupe on tab click must stay removed");

// 3. Cross-tier guards
const requiredSnippets = [
  "this.state.selectedEra = s.defaultTargetEra;",
  "clearTimeout(this.searchTimer);",
  'this.el.btnConfirmDedupe.addEventListener("click"',
  'this.getLoopStatus() === "SYNCED"',
  "performExport(kind)",
  "this.el.typeFilter.value = this.state.typeFilter;",
  "this.el.rocasFilter.value = this.state.rocasFilter;",
  "this.el.eraSelect.value = this.state.selectedEra;"
];
for (const snip of requiredSnippets) {
  assert.ok(ctrlSrc.includes(snip), "Missing cross-tier guard snippet: " + snip);
}

// 4. Load Model in isolated VM with mocked localStorage
function makeStore() {
  const map = new Map();
  return {
    map,
    getItem: k => (map.has(k) ? map.get(k) : null),
    setItem: (k, v) => map.set(k, String(v)),
    removeItem: k => map.delete(k),
    clear: () => map.clear()
  };
}
const store = makeStore();
const sandbox = { window: { localStorage: store }, localStorage: store, console };
vm.runInNewContext(modelSrc, sandbox);
const model = new sandbox.window.And2IoRegistryModel();

// 5. Manifest parity (51 entries + 1 Python = 52 nodes)
const baseline = model.getBaselineComponents();
const manifestNames = [...manifest.matchAll(/<(?:activity|service|receiver|provider)[^>]*android:name="([^"]+)"/g)].map(m => m[1]);
const baselineSet = new Set(baseline.map(x => x.name));
const missingManifest = manifestNames.filter(n => !baselineSet.has(n));
assert.strictEqual(manifestNames.length, 51, "Expected 51 AndroidManifest entries, got " + manifestNames.length);
assert.strictEqual(baseline.length, 52, "Expected 52 baseline nodes, got " + baseline.length);
assert.strictEqual(missingManifest.length, 0, "Missing manifest entries: " + missingManifest.join(", "));

// 6. Era invariants
const eraSummary = [];
for (const era of model.eras) {
  const { col2, col3 } = model.classifyAll(baseline, era.id, model.defaultSettings);
  assert.strictEqual(col2.length + col3.length, baseline.length, `Invariant broken for ${era.id}`);
  eraSummary.push(`${era.id}:${col2.length}+${col3.length}`);
}

// 7. Helpers
const plist = model.generateInfoPlistSnippet(baseline.slice(0, 5), model.eras[5], {
  ...model.defaultSettings,
  appDisplayName: 'Bad<&>"App'
});
assert.ok(plist.includes("Bad&lt;&amp;&gt;&quot;App"), "Info.plist XML escaping failed");
assert.strictEqual(model.toBoundedInt(0, 120, 0, 1000), 0, "toBoundedInt failed on numeric 0");
assert.strictEqual(model.toBoundedInt("0", 120, 0, 1000), 0, "toBoundedInt failed on string '0'");
assert.strictEqual(
  model.normalizeComponentName("com.jdroidx.jfindme.ui.map.MapActivity", "com.jdroidx.jfindme"),
  ".ui.map.MapActivity",
  "normalizeComponentName failed"
);
assert.strictEqual(model.sanitizeFilename("a<b>c:d/e*f"), "a-b-c-d-e-f", "sanitizeFilename failed");

// 8. 3-Tier Storage migration, FK cleanup, reload & clear
const fallback = () => ({
  schemaVersion: 2,
  selectedEra: "ios_18_26",
  activeView: "parity",
  typeFilter: "ALL",
  rocasFilter: "ALL",
  settings: { ...model.defaultSettings },
  android: baseline,
  col2: [],
  col3: [],
  signoffs: {},
  sopDone: {},
  sopOverrides: {},
  lastSyncedHash: "FNV-TEST",
  verifiedHash: "FNV-TEST",
  actionDone: { sync: true, col2: false, col3: false, dedupe: false, export: false },
  logs: []
});

store.setItem("and2io_state_v2", JSON.stringify({
  ...fallback(),
  signoffs: { ".ui.map.MapActivity": true, ".ui.ghost.DeletedActivity": true },
  sopDone: { 1: true }
}));
const migrated = model.storage.load(fallback);
assert.strictEqual(migrated.signoffs[".ui.map.MapActivity"], true);
assert.strictEqual(".ui.ghost.DeletedActivity" in migrated.signoffs, false, "Orphan FK signoff not cleaned");
assert.ok(store.map.has("and2io_master_v2"));
assert.ok(store.map.has("and2io_submaster_v2"));
assert.ok(store.map.has("and2io_tx_v2"));

store.removeItem("and2io_state_v2");
const reloaded = model.storage.load(fallback);
assert.strictEqual(reloaded.android.length, 52);
assert.strictEqual(reloaded.sopDone[1], true);

model.storage.clear();
assert.strictEqual(store.map.size, 0, "Storage clear left keys behind");

// 9. Real And2IoController E2E workflow tests (executes actual handlers in DOM mock)
function makeEl(id = "") {
  const listeners = {};
  const attrs = {};
  const classes = new Set();
  const el = {
    id, value: "", textContent: "", innerHTML: "", dataset: {}, options: [],
    style: {}, checked: false, selectedIndex: 0, files: [], children: [],
    className: "",
    classList: {
      add: c => classes.add(c),
      remove: c => classes.delete(c),
      toggle: (c, force) => force === undefined ? (classes.has(c) ? (classes.delete(c), false) : (classes.add(c), true)) : (force ? classes.add(c) : classes.delete(c)),
      contains: c => classes.has(c)
    },
    addEventListener: (ev, fn) => { (listeners[ev] = listeners[ev] || []).push(fn); },
    fire: (ev, evt = {}) => (listeners[ev] || []).forEach(fn => fn({ target: el, ...evt })),
    setAttribute: (k, v) => { attrs[k] = String(v); },
    getAttribute: k => attrs[k] ?? null,
    appendChild: child => { el.children.push(child); el.options.push(child); return child; },
    remove: () => {},
    querySelectorAll: () => [],
    showModal: () => { el.open = true; },
    close: () => { el.open = false; },
    click: () => el.fire("click")
  };
  return el;
}

const byId = new Map();
const getEl = id => { if (!byId.has(id)) byId.set(id, makeEl(id)); return byId.get(id); };
const modeBtns = ["parity", "dedupe", "sop", "telemetry", "converter", "settings"].map(v => { const b = makeEl("mode-" + v); b.dataset.view = v; return b; });
const viewPanels = ["parity", "dedupe", "sop", "telemetry", "converter", "settings"].map(v => makeEl("view-" + v));
const e2eStore = makeStore();
let domReady = null;
const mockDoc = {
  body: makeEl("body"),
  getElementById: getEl,
  createElement: tag => makeEl(tag),
  querySelectorAll: sel => sel === ".mode-btn" ? modeBtns : sel === ".view-panel" ? viewPanels : [],
  addEventListener: (ev, fn) => { if (ev === "DOMContentLoaded") domReady = fn; }
};
const e2eBox = {
  window: { localStorage: e2eStore, document: mockDoc },
  localStorage: e2eStore,
  document: mockDoc,
  console,
  navigator: {},
  URL: { createObjectURL: () => "blob:mock", revokeObjectURL: () => {} },
  Blob: function (parts, opts) { this.parts = parts; this.opts = opts; },
  requestAnimationFrame: fn => fn(),
  setTimeout: () => 1,
  clearTimeout: () => {},
  FileReader: function () {}
};
vm.runInNewContext(modelSrc, e2eBox);
vm.runInNewContext(ctrlSrc, e2eBox);
assert.ok(domReady, "DOMContentLoaded handler not registered");
domReady();
const ctrl = e2eBox.window.and2io;
assert.ok(ctrl, "window.and2io controller instance not created");

// E2E 1: Initial state
assert.strictEqual(ctrl.getLoopStatus(), "SYNCED");
assert.strictEqual(ctrl.state.android.length, 52);
assert.strictEqual(ctrl.state.col2.length + ctrl.state.col3.length, 52);

// E2E 2: Dedupe tab click does NOT auto-unlock Step 4
modeBtns[1].click();
assert.strictEqual(ctrl.state.activeView, "dedupe");
assert.strictEqual(ctrl.state.actionDone.dedupe, false);

// E2E 3: Explicit confirm button unlocks Step 4
getEl("btn-confirm-dedupe").click();
assert.strictEqual(ctrl.state.actionDone.dedupe, true);

// E2E 4: Settings save syncs eraSelect, debounce=0, and re-classifies
getEl("set-default-era").value = "ios_4_6";
getEl("set-delivery-track").value = "native_ipa";
getEl("set-app-name").value = "jButterFlyTest";
getEl("set-debounce").value = "0";
getEl("btn-settings-save").click();
assert.strictEqual(ctrl.state.selectedEra, "ios_4_6");
assert.strictEqual(getEl("era-select").value, "ios_4_6");
assert.strictEqual(ctrl.state.settings.searchDebounceMs, 0);
assert.strictEqual(ctrl.state.col2.length, 19);
assert.strictEqual(ctrl.state.col3.length, 33);

// E2E 5: Era change creates DRIFT_DETECTED & export triggers 3-option confirm dialog
getEl("era-select").value = "ios_18_26";
getEl("era-select").fire("change");
assert.strictEqual(ctrl.getLoopStatus(), "DRIFT_DETECTED");
let confirmOpened = false;
let lastConfirm = null;
const origConfirm = ctrl.openConfirmDialog.bind(ctrl);
ctrl.openConfirmDialog = opts => { confirmOpened = true; lastConfirm = opts; origConfirm(opts); };
ctrl.exportFile("json");
assert.strictEqual(confirmOpened, true, "Export drift guard did not open dialog");
assert.strictEqual(lastConfirm.options.length, 3, "Expected 3 export guard options");

// E2E 6: refreshCol3 restores SYNCED and auto-clears New Only filter
ctrl.state.settings.showOnlyNewOrDrift = true;
ctrl.refreshCol3();
assert.strictEqual(ctrl.getLoopStatus(), "SYNCED");
assert.strictEqual(ctrl.state.settings.showOnlyNewOrDrift, false);
assert.strictEqual(ctrl.state.col2.length, 13);
assert.strictEqual(ctrl.state.col3.length, 39);

// E2E 7: 3-tier persistence keys populated by Controller
assert.ok(e2eStore.map.has("and2io_master_v2"));
assert.ok(e2eStore.map.has("and2io_submaster_v2"));
assert.ok(e2eStore.map.has("and2io_tx_v2"));

// E2E 8: Real APK -> IPA Builder generators populated & XML-safe
const wfText = getEl("workflow-preview").textContent;
const privText = getEl("privacy-preview").textContent;
assert.ok(wfText.includes("runs-on: macos-latest"), "Workflow missing macos-latest");
assert.ok(wfText.includes("xcodebuild"), "Workflow missing xcodebuild");
assert.ok(privText.includes("NSPrivacyCollectedDataTypePreciseLocation"), "Privacy manifest missing location key");
const otaPlist = model.generateOtaManifestPlist(model.eras[5], { ...model.defaultSettings, appDisplayName: 'Test<&>App' });
assert.ok(otaPlist.includes("Test&lt;&amp;&gt;App"), "OTA manifest XML escape failed");
assert.ok(!otaPlist.includes("YOUR_HOST"), "OTA manifest still contains YOUR_HOST placeholder");
assert.ok(otaPlist.includes("media.githubusercontent.com/media/jDroid-X/jButterfly/main/jButterFly_iOS/"), "OTA manifest missing real GitHub OTA base URL");

// E2E 9: APK <-> IPA Version Parity against version.properties SSOT
const verProps = fs.readFileSync(path.join(ROOT, "version.properties"), "utf8");
const getProp = k => (verProps.match(new RegExp(`^${k}=(.+)$`, "m")) || [])[1]?.trim();
const expectedVer = `${getProp("VERSION_MAJOR")}.${getProp("VERSION_MINOR")}.${getProp("VERSION_PATCH")}`;
const expectedCode = Number(getProp("VERSION_CODE"));
const repoManifestPlist = fs.readFileSync(path.join(ROOT, "apk/GitHub/jButterFly_iOS/manifest.plist"), "utf8");
assert.strictEqual(model.defaultSettings.appVersion, expectedVer, "Model appVersion drifted from version.properties");
assert.strictEqual(model.defaultSettings.appVersionCode, expectedCode, "Model appVersionCode drifted from version.properties");
assert.ok(wfText.includes(`MARKETING_VERSION: "${expectedVer}"`), "Workflow MARKETING_VERSION mismatch");
assert.ok(wfText.includes(`CURRENT_PROJECT_VERSION: "${expectedCode}"`), "Workflow CURRENT_PROJECT_VERSION mismatch");
assert.ok(repoManifestPlist.includes(`<string>${expectedVer}</string>`), "Repo manifest.plist bundle-version mismatch");
assert.ok(repoManifestPlist.includes(`(Build ${expectedCode})`), "Repo manifest.plist missing Build code");

// E2E 10: shortName(.py), Sync Scroll default ON, and Splash Convert Overlay opens
assert.strictEqual(ctrl.shortName("src/main/python/data_processor.py"), "data_processor.py", "shortName broke on .py path");
assert.strictEqual(ctrl.shortName(".ui.map.MapActivity"), "MapActivity", "shortName broke on FQCN");
assert.strictEqual(ctrl.syncScrollEnabled, true, "Sync Scroll should default ON");
ctrl.runConvertSplash();
assert.strictEqual(getEl("build-splash-overlay").classList.contains("active"), true, "Splash overlay did not open");

// E2E 11: Real iosApp/ SwiftUI scaffold + XcodeGen + GitHub Actions workflow exist & match version.properties
const iosFiles = [
  "iosApp/Shared/SpatialMathUtil.swift",
  "iosApp/jButterFly/jButterFlyApp.swift",
  "iosApp/jButterFly/ContentView.swift",
  "iosApp/jButterFly/Info.plist",
  "iosApp/jButterFly/PrivacyInfo.xcprivacy",
  "iosApp/project.yml",
  ".github/workflows/ios-build.yml",
  "requirements/APK2IOS_3PASS_RCA_REA.md"
];
for (const rel of iosFiles) {
  assert.ok(fs.existsSync(path.join(ROOT, rel)), "Missing iosApp/CI deliverable: " + rel);
}
const projectYml = fs.readFileSync(path.join(ROOT, "iosApp/project.yml"), "utf8");
const infoPlist = fs.readFileSync(path.join(ROOT, "iosApp/jButterFly/Info.plist"), "utf8");
const ciYml = fs.readFileSync(path.join(ROOT, ".github/workflows/ios-build.yml"), "utf8");
assert.ok(projectYml.includes(`MARKETING_VERSION: "${expectedVer}"`), "project.yml MARKETING_VERSION mismatch");
assert.ok(projectYml.includes(`CURRENT_PROJECT_VERSION: "${expectedCode}"`), "project.yml CURRENT_PROJECT_VERSION mismatch");
assert.ok(infoPlist.includes(`<string>${expectedVer}</string>`), "Info.plist CFBundleShortVersionString mismatch");
assert.ok(infoPlist.includes(`<string>${expectedCode}</string>`), "Info.plist CFBundleVersion mismatch");
assert.ok(ciYml.includes("xcodegen generate") && ciYml.includes("macos-latest"), "CI workflow missing xcodegen/macos-latest");

console.log(
  `APK2IOS_GATE=PASS | dom=${idRefs.length} tabs=${tabs.length} manifest=${manifestNames.length}/${baseline.length} guards=${requiredSnippets.length} e2e=11/11 iosFiles=${iosFiles.length}/${iosFiles.length} ver=v${expectedVer}(b${expectedCode}) eras=[${eraSummary.join(", ")}] storage3Tier=PASS`
);
