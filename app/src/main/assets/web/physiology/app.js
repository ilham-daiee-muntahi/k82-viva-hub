/* Physiology Viva Hub — Progressive file://-Safe Script Chunk Loader & UI Controller */
const MANIFEST = window.__VIVA_MANIFEST__;
const MODULE_DATA = {};
const LOADED_MODULES = new Set();
const PENDING_LOADS = {};
let SOE_SETS = null;
let SOE_LOADING = null;

const TAG_LIST = [
  "All",
  "Slide",
  "Figure/Diagram",
  "Clinical",
  "Mechanism/Pathway",
  "Normal Values/Graph",
  "Practical/OSPE",
  "Viva Thread",
  "Examiner Bank"
];

const CARD_4 = "Card 4: Gastrointestinal Physiology & Renal Physiology";
const CARD_PRACTICAL = "Card 8: Physiology Practical";

// BMDC Paper Split: Card 4 spans BOTH Paper I (Items 1-2 GIT) and Paper II (Items 3-7 Renal)
const PAPER_CARDS = {
  "Paper I": new Set([
    "Card 1: Cellular Physiology & Blood",
    "Card 2: Cardiovascular Physiology",
    "Card 3: Respiratory Physiology",
    CARD_4
  ]),
  "Paper II": new Set([
    CARD_4,
    "Card 5: Endocrine Physiology",
    "Card 6: Physiology of Reproduction",
    "Card 7: Neurophysiology & Special Senses"
  ])
};

const LS_KEY = "physio_viva_state_v1";

const DEFAULT_ACCENT = typeof window.AndroidBridge !== "undefined" ? "material-you" : "emerald";
const THEME_PRESETS = [
  {
    id: "material-you", name: "Material You", dot: "#38bdf8",
    palette: { oceanTop: "#0e1419", oceanMid: "#090e12", oceanDeep: "#06090c", deep: "#003549", mid: "#004d67", rim: "#38bdf8", glowCore: "#c3e8ff", spot: "#cfe6f8", caustic: "#38bdf8" }
  },
  {
    id: "sapphire", name: "Sapphire", dot: "#3b82f6",
    palette: { oceanTop: "#040b1a", oceanMid: "#020712", oceanDeep: "#010308", deep: "#0c214a", mid: "#1d4ed8", rim: "#38bdf8", glowCore: "#93c5fd", spot: "#bfdbfe", caustic: "#3b82f6" }
  },
  {
    id: "cyan", name: "Cyan Manta", dot: "#3281EA",
    palette: { oceanTop: "#041020", oceanMid: "#020914", oceanDeep: "#010409", deep: "#082442", mid: "#145594", rim: "#38bdf8", glowCore: "#7dd3fc", spot: "#bae6fd", caustic: "#3281EA" }
  },
  {
    id: "orchid", name: "Orchid Pink", dot: "#c026d3",
    palette: { oceanTop: "#06020b", oceanMid: "#030106", oceanDeep: "#010003", deep: "#24053d", mid: "#6b1175", rim: "#c94ce0", glowCore: "#e879b9", spot: "#f5b8db", caustic: "#7e22ce" }
  },
  {
    id: "emerald", name: "Emerald Teal", dot: "#10b981",
    palette: { oceanTop: "#031412", oceanMid: "#020c0a", oceanDeep: "#010605", deep: "#063b33", mid: "#0f766e", rim: "#2dd4bf", glowCore: "#6ee7b7", spot: "#a7f3d0", caustic: "#10b981" }
  },
  {
    id: "amber", name: "Amber Gold", dot: "#f59e0b",
    palette: { oceanTop: "#140b03", oceanMid: "#0c0602", oceanDeep: "#060301", deep: "#422006", mid: "#b45309", rim: "#fbbf24", glowCore: "#fcd34d", spot: "#fde68a", caustic: "#f59e0b" }
  },
  {
    id: "crimson", name: "Crimson Rose", dot: "#f43f5e",
    palette: { oceanTop: "#16040a", oceanMid: "#0d0206", oceanDeep: "#060103", deep: "#4c0519", mid: "#be123c", rim: "#fb7185", glowCore: "#fda4af", spot: "#fecdd3", caustic: "#f43f5e" }
  }
];

const DEFAULT_SETTINGS = {
  accent: DEFAULT_ACCENT,
  uiScale: 100,
  ansFontSize: 14,
  bgAnim: typeof window.AndroidBridge === "undefined",
  uiMotion: true,
};

window.THEME_PRESETS = THEME_PRESETS;
let appState = { progress: {}, bookmarks: {}, notes: {}, highlights: {}, srs: {}, settings: { ...DEFAULT_SETTINGS } };
try {
  const saved = JSON.parse(localStorage.getItem(LS_KEY) || "null");
  if (saved && typeof saved === "object") {
    appState.progress = saved.progress || {};
    appState.bookmarks = saved.bookmarks || {};
    appState.notes = saved.notes || {};
    appState.highlights = saved.highlights || {};
    appState.srs = saved.srs || {};
    appState.settings = { ...DEFAULT_SETTINGS, ...(saved.settings || {}) };
  }
} catch (e) {}

let filters = {
  paper: "ALL",
  module: "ALL",
  subtopic: "ALL",
  tags: [],
  tagMode: "AND",
  examiners: [],
  examinerMode: "OR",
  sources: [],
  sourceMode: "OR",
  minYield: 0,
  status: "ALL",
  sort: "yield",
  query: "",
  limit: 60,
};

let currentView = "bank";
let filteredItems = [];
let mockInitialized = false;
const openDrawers = new Set();

const flashState = {
  queueMode: "all",
  shuffle: false,
  deck: [],
  idx: 0,
  revealed: false,
  done: false,
  session: { reviewed: 0, again: 0, hard: 0, good: 0, easy: 0, missedIds: [] },
};

const digestState = {
  type: "all",
  color: "all",
  query: "",
  includeAns: false,
  editingId: null,
};

// ============================================================================
// Progressive <script> Chunk Registration (Zero HTTP requests, 100% file:// safe)
// ============================================================================
window.__VIVA_REGISTER_MODULE__ = function(modName, items) {
  MODULE_DATA[modName] = items || [];
  LOADED_MODULES.add(modName);
  updateProgressUI();
  if (currentView === "bank" || currentView === "flash") {
    applyFilters();
  }
  const dModal = document.getElementById("digestModal");
  if (dModal && !dModal.classList.contains("hidden")) {
    renderDigest();
  }
};

window.__VIVA_REGISTER_SOE_SETS__ = function(sets) {
  SOE_SETS = sets || [];
  populateRealSetSelect();
};

function injectScript(src) {
  return new Promise((resolve, reject) => {
    const s = document.createElement("script");
    s.src = src;
    s.async = false;
    s.onload = () => resolve();
    s.onerror = (err) => reject(err);
    document.head.appendChild(s);
  });
}

function loadModule(modName) {
  if (LOADED_MODULES.has(modName)) return Promise.resolve();
  if (PENDING_LOADS[modName]) return PENDING_LOADS[modName];
  const file = MANIFEST.module_files[modName];
  if (!file) return Promise.resolve();
  PENDING_LOADS[modName] = injectScript("data/" + file).finally(() => {
    delete PENDING_LOADS[modName];
  });
  return PENDING_LOADS[modName];
}

function loadAllRemaining() {
  const mods = MANIFEST.modules.filter(m => !LOADED_MODULES.has(m));
  return Promise.all(mods.map(m => loadModule(m)));
}

function loadModulesForPaper(paper) {
  if (paper === "ALL") return loadAllRemaining();
  const target = PAPER_CARDS[paper];
  const mods = MANIFEST.modules.filter(m => target && target.has(m));
  return Promise.all(mods.map(m => loadModule(m)));
}

function loadSoeSets() {
  if (SOE_SETS !== null) return Promise.resolve(SOE_SETS);
  if (SOE_LOADING) return SOE_LOADING;
  SOE_LOADING = injectScript("/data/physiology/soe_sets.js").then(() => SOE_SETS || []);
  return SOE_LOADING;
}

function idlePreloadQueue() {
  const remaining = MANIFEST.modules.filter(m => !LOADED_MODULES.has(m));
  if (!remaining.length) return;
  const nextMod = remaining[0];
  const schedule = window.requestIdleCallback || (fn => setTimeout(fn, 180));
  schedule(() => {
    loadModule(nextMod).then(() => idlePreloadQueue());
  });
}

function getAllLoadedItems() {
  const out = [];
  for (const m of MANIFEST.modules) {
    if (MODULE_DATA[m]) out.push(...MODULE_DATA[m]);
  }
  return out;
}

// ============================================================================
// Helpers & State
// ============================================================================
window.appState = appState;
function saveState() {
  try { localStorage.setItem(LS_KEY, JSON.stringify(appState)); } catch (e) {}
  updateProgressUI();
}

function triggerAnim(el, cls) {
  if (!el || !appState.settings.uiMotion) return;
  el.classList.remove(cls);
  void el.offsetWidth;
  el.classList.add(cls);
}

function applySettings() {
  const s = appState.settings;
  const preset = THEME_PRESETS.find(t => t.id === s.accent) || THEME_PRESETS[0];
  s.accent = preset.id;
  const root = document.documentElement;
  root.setAttribute("data-theme", (preset.id === "material-you" && root.classList.contains("m3-light")) ? "light" : "dark");
  root.setAttribute("data-accent", preset.id);
  root.style.setProperty("--ui-scale", String((Number(s.uiScale) || 100) / 100));
  root.style.setProperty("--ans-font-size", `${Number(s.ansFontSize) || 14}px`);
  if (s.uiMotion === false) root.setAttribute("data-reduce-motion", "true");
  else root.removeAttribute("data-reduce-motion");

  window.__BG_ANIM_PENDING__ = { palette: preset.palette, enabled: s.bgAnim !== false };
  if (window.__BG_ANIM__) {
    window.__BG_ANIM__.setPalette(preset.palette);
    window.__BG_ANIM__.setEnabled(s.bgAnim !== false);
  }
  syncSettingsControls();
}

function syncSettingsControls() {
  const s = appState.settings;
  const rUi = document.getElementById("rangeUiScale");
  const rAns = document.getElementById("rangeAnsFont");
  if (rUi) rUi.value = String(s.uiScale);
  const vUi = document.getElementById("uiScaleVal");
  if (vUi) vUi.textContent = `${s.uiScale}%`;
  if (rAns) rAns.value = String(s.ansFontSize);
  const vAns = document.getElementById("ansFontVal");
  if (vAns) vAns.textContent = `${s.ansFontSize}px`;
  const chkBg = document.getElementById("chkBgAnim");
  if (chkBg) chkBg.checked = s.bgAnim !== false;
  const chkMo = document.getElementById("chkUiMotion");
  if (chkMo) chkMo.checked = s.uiMotion !== false;
  document.querySelectorAll(".theme-swatch-card").forEach(btn => {
    btn.classList.toggle("active", btn.dataset.accent === s.accent);
  });
}

function buildSettingsUI() {
  const grid = document.getElementById("themeGrid");
  if (grid) {
    grid.innerHTML = THEME_PRESETS.map(t => `
      <button type="button" class="theme-swatch-card ${appState.settings.accent === t.id ? "active" : ""}" data-accent="${t.id}">
        <span class="theme-swatch-dot" style="background:${t.dot};"></span>
        <span>${esc(t.name)}</span>
      </button>
    `).join("");
    grid.querySelectorAll(".theme-swatch-card").forEach(btn => {
      btn.addEventListener("click", () => {
        appState.settings.accent = btn.dataset.accent;
        applySettings();
        saveState();
      });
    });
  }
  const rUi = document.getElementById("rangeUiScale");
  if (rUi) rUi.addEventListener("input", () => {
    appState.settings.uiScale = Number(rUi.value);
    applySettings();
    saveState();
  });
  const rAns = document.getElementById("rangeAnsFont");
  if (rAns) rAns.addEventListener("input", () => {
    appState.settings.ansFontSize = Number(rAns.value);
    applySettings();
    saveState();
  });
  const btnResetFonts = document.getElementById("btnResetFonts");
  if (btnResetFonts) btnResetFonts.addEventListener("click", () => {
    appState.settings.uiScale = DEFAULT_SETTINGS.uiScale;
    appState.settings.ansFontSize = DEFAULT_SETTINGS.ansFontSize;
    applySettings();
    saveState();
  });
  const chkBg = document.getElementById("chkBgAnim");
  if (chkBg) chkBg.addEventListener("change", () => {
    appState.settings.bgAnim = chkBg.checked;
    applySettings();
    saveState();
  });
  const chkMo = document.getElementById("chkUiMotion");
  if (chkMo) chkMo.addEventListener("change", () => {
    appState.settings.uiMotion = chkMo.checked;
    applySettings();
    saveState();
  });
  const btnPrintS = document.getElementById("btnPrintSettings");
  if (btnPrintS) btnPrintS.addEventListener("click", () => {
    document.getElementById("settingsModal").classList.add("hidden");
    syncBodyScrollLock();
    setTimeout(() => window.__K82_PRINT__(document.title), 80);
  });
  const btnClearHl = document.getElementById("btnClearHighlights");
  if (btnClearHl) btnClearHl.addEventListener("click", () => {
    const count = Object.values(appState.highlights).reduce((acc, arr) => acc + (arr ? arr.length : 0), 0);
    if (!count) { alert("No highlights to clear."); return; }
    if (!confirm(`Clear all ${count} saved highlight(s)?`)) return;
    window.K82HlUndo?.recordBefore(appState.highlights, null, "Cleared all highlights");
    appState.highlights = {};
    saveState();
    applyFilters();
    if (currentView === "mock") applyHighlightsInScope(document.getElementById("mockCardBody"));
    if (currentView === "flash") renderFlashcard();
  });
}

// ============================================================================
// Persistent Text Highlighting Engine (Pen Mode + Stylus Support + Desktop)
// ============================================================================
let pendingHl = null;
let hlSelTimer = null;
let lastPointerType = "";
let penDrag = null;
let penLineTap = null;

const penState = {
  active: false,
  subMode: "phrase",
  tool: "yellow",
  stylusDetected: false,
  stylusOnly: false,
};

function getTextNodes(root) {
  const nodes = [];
  const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT, null);
  let n;
  while ((n = walker.nextNode())) {
    if (n.nodeValue && n.nodeValue.length > 0 && !n.parentElement?.closest("svg")) nodes.push(n);
  }
  return nodes;
}

function getContainerText(root) {
  return getTextNodes(root).map(n => n.nodeValue).join("");
}

function unwrapHighlights(root, selector = "mark.hl-mark") {
  const marks = root.querySelectorAll(selector);
  marks.forEach(m => {
    const parent = m.parentNode;
    if (!parent) return;
    while (m.firstChild) parent.insertBefore(m.firstChild, m);
    parent.removeChild(m);
  });
  root.normalize();
}

function getContainerOffset(container, targetNode, targetOffset) {
  const nodes = getTextNodes(container);
  let total = 0;
  const range = document.createRange();
  range.selectNodeContents(container);
  range.setEnd(targetNode, targetOffset);
  for (const node of nodes) {
    if (node === targetNode) {
      return total + targetOffset;
    }
    const cmp = range.comparePoint(node, 0);
    if (cmp <= 0) {
      if (range.comparePoint(node, node.nodeValue.length) <= 0) {
        total += node.nodeValue.length;
      } else {
        const sub = document.createRange();
        sub.setStart(node, 0);
        sub.setEnd(targetNode, targetOffset);
        return total + sub.toString().length;
      }
    } else {
      break;
    }
  }
  return total;
}

const HL_BLOCK_TAGS = new Set([
  "P", "LI", "DIV", "UL", "OL", "TABLE", "THEAD", "TBODY", "TFOOT",
  "TR", "TD", "TH", "H1", "H2", "H3", "H4", "H5", "H6",
  "BLOCKQUOTE", "PRE", "HR", "DT", "DD", "SUMMARY", "SECTION", "ARTICLE", "FIGCAPTION"
]);

function getClosestHlBlock(node, container) {
  let el = node.nodeType === 1 ? node : node.parentElement;
  while (el && el !== container) {
    if (HL_BLOCK_TAGS.has(el.tagName)) return el;
    el = el.parentElement;
  }
  return container;
}

function getBlockBoundaries(container) {
  const boundaries = new Set([0]);
  const walker = document.createTreeWalker(
    container,
    NodeFilter.SHOW_ELEMENT | NodeFilter.SHOW_TEXT,
    null
  );
  let n;
  let offset = 0;
  let lastBlock = null;
  let sawBreak = false;
  while ((n = walker.nextNode())) {
    if (n.nodeType === 1) {
      if (n.tagName === "BR" || n.tagName === "HR" || HL_BLOCK_TAGS.has(n.tagName)) {
        sawBreak = true;
      }
      continue;
    }
    if (!n.nodeValue || !n.nodeValue.length) continue;
    if (n.parentElement?.closest("svg")) continue;
    const blk = getClosestHlBlock(n, container);
    if (offset > 0 && (sawBreak || blk !== lastBlock)) {
      boundaries.add(offset);
    }
    offset += n.nodeValue.length;
    lastBlock = blk;
    sawBreak = false;
  }
  boundaries.add(offset);
  return boundaries;
}

function getCaretHitAtPoint(container, x, y) {
  let node = null, offset = 0;
  if (document.caretRangeFromPoint) {
    const r = document.caretRangeFromPoint(x, y);
    if (r) { node = r.startContainer; offset = r.startOffset; }
  } else if (document.caretPositionFromPoint) {
    const pos = document.caretPositionFromPoint(x, y);
    if (pos) { node = pos.offsetNode; offset = pos.offset; }
  }
  if (!node || !container.contains(node)) return null;
  const elCheck = node.nodeType === 1 ? node : node.parentElement;
  if (elCheck && elCheck.closest("svg")) return null;
  try {
    const containerOffset = getContainerOffset(container, node, offset);
    const atEnd = node.nodeType === 3
      ? (offset >= node.nodeValue.length && offset > 0)
      : (offset >= node.childNodes.length && offset > 0);
    return { offset: containerOffset, atEnd };
  } catch (err) {
    return null;
  }
}

function snapWordBounds(fullText, a, b, boundaries, anchorAtEnd = false) {
  const len = fullText.length;
  if (!len) return { start: 0, end: 0 };
  const bounds = boundaries || new Set([0, len]);
  let lo = Math.max(0, Math.min(len, Math.min(a, b)));
  let hi = Math.max(0, Math.min(len, Math.max(a, b)));
  if (lo === hi) {
    if ((anchorAtEnd || lo >= len) && lo > 0) {
      lo = lo - 1;
    } else {
      if (lo >= len) lo = Math.max(0, len - 1);
      hi = Math.min(len, lo + 1);
    }
  }
  while (lo > 0 && !bounds.has(lo) && !/\s/.test(fullText[lo - 1])) lo--;
  while (hi < len && !bounds.has(hi) && !/\s/.test(fullText[hi])) hi++;
  while (lo < hi && /\s/.test(fullText[lo])) lo++;
  while (hi > lo && /\s/.test(fullText[hi - 1])) hi--;
  return { start: lo, end: hi };
}

function wrapRangeInContainer(el, start, end, color, id, isLive) {
  if (end <= start) return;
  const itemId = el.dataset.hlItem;
  const scope = el.dataset.hlScope;
  const nodes = getTextNodes(el);
  let pos = 0;
  const slices = [];
  for (const node of nodes) {
    const len = node.nodeValue.length;
    const nStart = pos;
    const nEnd = pos + len;
    pos = nEnd;
    if (nEnd <= start) continue;
    if (nStart >= end) break;
    slices.push({
      node,
      from: Math.max(0, start - nStart),
      to: Math.min(len, end - nStart),
    });
  }
  for (let sIdx = slices.length - 1; sIdx >= 0; sIdx--) {
    const sl = slices[sIdx];
    let target = sl.node;
    if (sl.to < target.nodeValue.length) target.splitText(sl.to);
    if (sl.from > 0) target = target.splitText(sl.from);
    const mark = document.createElement("mark");
    mark.className = `hl-mark hl-${color || "yellow"}${isLive ? " hl-live" : ""}`;
    if (id) mark.dataset.hlId = id;
    mark.dataset.hlItem = itemId;
    mark.dataset.hlScope = scope;
    target.parentNode.insertBefore(mark, target);
    mark.appendChild(target);
  }
}

function applyHighlightsInContainer(el, livePreview) {
  if (!el) return;
  const itemId = el.dataset.hlItem;
  const scope = el.dataset.hlScope;
  if (!itemId || !scope) return;
  unwrapHighlights(el);
  const raw = (appState.highlights[itemId] || []).filter(h => h.scope === scope && h.end > h.start);
  let items = raw.map(h => ({ ...h, isLive: false }));

  if (livePreview && livePreview.end > livePreview.start) {
    const trimmed = [];
    for (const h of items) {
      if (h.end <= livePreview.start || h.start >= livePreview.end) {
        trimmed.push(h);
      } else {
        if (h.start < livePreview.start) trimmed.push({ ...h, end: livePreview.start });
        if (h.end > livePreview.end) trimmed.push({ ...h, start: livePreview.end });
      }
    }
    trimmed.push({
      id: "",
      start: livePreview.start,
      end: livePreview.end,
      color: livePreview.color,
      isLive: true,
    });
    items = trimmed;
  }

  if (!items.length) return;
  const sorted = [...items].sort((a, b) => a.start - b.start || b.end - a.end);
  const nonOverlap = [];
  let cursor = 0;
  for (const h of sorted) {
    const s = Math.max(h.start, cursor);
    if (s < h.end) {
      nonOverlap.push({ ...h, start: s });
      cursor = h.end;
    }
  }
  for (let idx = nonOverlap.length - 1; idx >= 0; idx--) {
    const h = nonOverlap[idx];
    wrapRangeInContainer(el, h.start, h.end, h.color, h.id, h.isLive);
  }
}

function applyHighlightsInScope(rootEl) {
  if (!rootEl) return;
  rootEl.querySelectorAll("[data-hl-item][data-hl-scope]").forEach(el => applyHighlightsInContainer(el));
}

function refreshHighlightsForItem(itemId) {
  document.querySelectorAll("[data-hl-item][data-hl-scope]").forEach(el => {
    if (el.dataset.hlItem === itemId) applyHighlightsInContainer(el);
  });
  const cnt = (appState.highlights[itemId] || []).length;
  document.querySelectorAll(".q-card").forEach(card => {
    if (card.dataset.id !== itemId) return;
    const meta = card.querySelector(".q-meta");
    if (!meta) return;
    let badge = meta.querySelector(".b-hl");
    if (cnt > 0) {
      if (!badge) {
        badge = document.createElement("span");
        badge.className = "badge b-hl";
        meta.appendChild(badge);
      }
      badge.textContent = `${cnt} HL`;
    } else if (badge) {
      badge.remove();
    }
  });
}

function __k82HlHooks() {
  return {
    saveState,
    applyFilters,
    refreshItem: (id) => refreshHighlightsForItem(id),
    refreshActiveScope: () => {
      if (currentView === "mock") applyHighlightsInScope(document.getElementById("mockCardBody"));
      if (currentView === "flash") renderFlashcard();
    },
    onStatusFilterRefresh: () => { if (filters.status === "highlighted") applyFilters(); },
    refreshDigestIfOpen: () => {
      const dm = document.getElementById("digestModal");
      if (dm && !dm.classList.contains("hidden")) renderDigest();
    }
  };
}

function commitHighlightRange(itemId, scope, start, end, color, text, toggleIfExact) {
  if (end <= start) return;
  window.K82HlUndo?.recordBefore(appState.highlights, itemId, toggleIfExact ? "Highlight updated" : "Highlighted text");
  const __showQuickUndo = (lbl) => {
    if (!penState.active) {
      window.K82HlUndo?.showToast(lbl, () => window.K82HlUndo.undo(appState, __k82HlHooks()));
    }
  };
  if (!appState.highlights[itemId]) appState.highlights[itemId] = [];

  if (toggleIfExact) {
    const exactIdx = appState.highlights[itemId].findIndex(
      h => h.scope === scope && h.start <= start && h.end >= end && h.color === color
    );
    if (exactIdx >= 0) {
      const target = appState.highlights[itemId][exactIdx];
      const next = appState.highlights[itemId].filter((_, i) => i !== exactIdx);
      if (target.start < start) next.push({ ...target, id: target.id + "a", end: start });
      if (target.end > end) next.push({ ...target, id: target.id + "b", start: end });
      if (next.length) appState.highlights[itemId] = next;
      else delete appState.highlights[itemId];
      saveState();
      refreshHighlightsForItem(itemId);
      if (filters.status === "highlighted") applyFilters();
      __showQuickUndo("Highlight removed");
      return;
    }
  }

  const next = [];
  for (const h of appState.highlights[itemId]) {
    if (h.scope !== scope || h.end <= start || h.start >= end) {
      next.push(h);
    } else {
      if (h.start < start) next.push({ ...h, id: h.id + "a", end: start });
      if (h.end > end) next.push({ ...h, id: h.id + "b", start: end });
    }
  }
  next.push({
    id: "h" + Date.now().toString(36) + Math.random().toString(36).slice(2, 6),
    scope,
    start,
    end,
    color,
    text: String(text || "").slice(0, 160),
  });
  appState.highlights[itemId] = next;
  saveState();
  refreshHighlightsForItem(itemId);
  __showQuickUndo("Text highlighted");
}

function eraseHighlightMark(mark) {
  if (!mark) return;
  const itemId = mark.dataset.hlItem;
  const hlId = mark.dataset.hlId;
  if (!itemId || !hlId) return;
  window.K82HlUndo?.recordBefore(appState.highlights, itemId, "Highlight erased");
  const prevLen = (appState.highlights[itemId] || []).length;
  appState.highlights[itemId] = (appState.highlights[itemId] || []).filter(h => h.id !== hlId);
  if (!appState.highlights[itemId].length) delete appState.highlights[itemId];
  if (prevLen !== (appState.highlights[itemId] || []).length) {
    saveState();
    refreshHighlightsForItem(itemId);
    if (filters.status === "highlighted") applyFilters();
    if (!penState.active) {
      window.K82HlUndo?.showToast("Highlight removed", () => window.K82HlUndo.undo(appState, __k82HlHooks()));
    }
  }
}

function syncPenUI() {
  const root = document.documentElement;
  const bar = document.getElementById("penBar");
  const hdrBtn = document.getElementById("btnPenToggle");
  const fabBtn = document.getElementById("btnPenFab");
  const styBtn = document.getElementById("btnPenStylus");

  if (penState.active) {
    root.setAttribute("data-pen-mode", penState.subMode);
    root.setAttribute("data-pen-tool", penState.tool);
    if (penState.stylusOnly) root.setAttribute("data-stylus-only", "true");
    else root.removeAttribute("data-stylus-only");
    hideHlToolbar();
    try { window.getSelection()?.removeAllRanges(); } catch (err) {}
  } else {
    root.removeAttribute("data-pen-mode");
    root.removeAttribute("data-pen-tool");
    root.removeAttribute("data-stylus-only");
  }

  bar?.classList.toggle("hidden", !penState.active);
  hdrBtn?.classList.toggle("pen-on", penState.active);
  fabBtn?.classList.toggle("pen-on", penState.active);

  bar?.querySelectorAll(".pen-seg").forEach(b => {
    b.classList.toggle("active", b.dataset.penmode === penState.subMode);
  });
  bar?.querySelectorAll("[data-pencolor]").forEach(b => {
    b.classList.toggle("active", b.dataset.pencolor === penState.tool);
  });
  if (styBtn) {
    styBtn.classList.toggle("active", penState.stylusOnly);
    styBtn.title = penState.stylusOnly
      ? "Stylus-Only ON (finger scrolls normally, only stylus highlights). Tap to allow finger."
      : "Tap to enable Stylus-Only mode (auto-enables when Xiaomi/Android stylus is detected)";
  }
}

function setPenActive(flag) {
  penState.active = !!flag;
  penDrag = null;
  penLineTap = null;
  syncPenUI();
}

function canPointerHighlight(pointerType) {
  if (!penState.active) return false;
  if (penState.stylusOnly) {
    return pointerType === "pen" || pointerType === "mouse";
  }
  return true;
}

function hideHlToolbar() {
  const tb = document.getElementById("hlToolbar");
  if (tb) tb.classList.add("hidden");
  pendingHl = null;
}

function showHlToolbar(rect, editColor) {
  const tb = document.getElementById("hlToolbar");
  if (!tb) return;
  const rmBtn = document.getElementById("btnHlRemove");
  if (rmBtn) rmBtn.classList.toggle("hidden", !editColor);
  tb.querySelectorAll(".hl-swatch").forEach(sw => {
    sw.classList.toggle("active", !!editColor && sw.dataset.color === editColor);
  });
  tb.classList.remove("hidden");
  if (window.innerWidth > 768 && rect) {
    const tbRect = tb.getBoundingClientRect();
    let left = rect.left + rect.width / 2 - tbRect.width / 2;
    let top = rect.top - tbRect.height - 10;
    if (top < 10) top = rect.bottom + 10;
    left = Math.max(10, Math.min(window.innerWidth - tbRect.width - 10, left));
    top = Math.max(10, Math.min(window.innerHeight - tbRect.height - 10, top));
    tb.style.left = `${left}px`;
    tb.style.top = `${top}px`;
  } else {
    tb.style.left = "";
    tb.style.top = "";
  }
}

function checkDesktopTextSelection() {
  if (penState.active) return;
  if (window.innerWidth <= 768 || !window.matchMedia("(pointer: fine)").matches) return;
  const sel = window.getSelection();
  if (!sel || sel.isCollapsed || !sel.rangeCount) {
    if (pendingHl && pendingHl.mode === "new") hideHlToolbar();
    return;
  }
  const text = sel.toString().trim();
  if (!text) {
    if (pendingHl && pendingHl.mode === "new") hideHlToolbar();
    return;
  }
  const range = sel.getRangeAt(0);
  const startEl = range.startContainer.nodeType === 1 ? range.startContainer : range.startContainer.parentElement;
  const endEl = range.endContainer.nodeType === 1 ? range.endContainer : range.endContainer.parentElement;
  if (startEl?.closest("svg") || endEl?.closest("svg")) {
    if (pendingHl && pendingHl.mode === "new") hideHlToolbar();
    return;
  }
  const c1 = startEl && startEl.closest("[data-hl-item][data-hl-scope]");
  const c2 = endEl && endEl.closest("[data-hl-item][data-hl-scope]");
  if (!c1 || c1 !== c2) {
    if (pendingHl && pendingHl.mode === "new") hideHlToolbar();
    return;
  }
  const start = getContainerOffset(c1, range.startContainer, range.startOffset);
  const end = getContainerOffset(c1, range.endContainer, range.endOffset);
  if (end <= start) return;
  pendingHl = {
    mode: "new",
    itemId: c1.dataset.hlItem,
    scope: c1.dataset.hlScope,
    start,
    end,
    text: text.slice(0, 160),
    container: c1,
  };
  showHlToolbar(range.getBoundingClientRect(), null);
}

function highlightTappedLine(container, targetEl) {
  if (targetEl && targetEl.closest("svg")) return;
  let unit = targetEl && targetEl.closest("li, p, td, th, .ans-eq, .ans-subhdr, .diagram-spec");
  if (!unit || !container.contains(unit)) unit = container;
  const nodes = getTextNodes(unit);
  if (!nodes.length) return;
  const first = nodes[0];
  const last = nodes[nodes.length - 1];
  let start = getContainerOffset(container, first, 0);
  let end = getContainerOffset(container, last, last.nodeValue.length);
  const full = getContainerText(container);
  while (start < end && /\s/.test(full[start])) start++;
  while (end > start && /\s/.test(full[end - 1])) end--;
  if (end <= start) return;
  commitHighlightRange(
    container.dataset.hlItem,
    container.dataset.hlScope,
    start,
    end,
    penState.tool,
    full.slice(start, end),
    true
  );
}

function initHighlighter() {
  window.K82HlUndo?.bindControls(() => appState, __k82HlHooks());
  const tb = document.getElementById("hlToolbar");
  const penBar = document.getElementById("penBar");

  document.getElementById("btnPenToggle")?.addEventListener("click", () => setPenActive(!penState.active));
  document.getElementById("btnPenFab")?.addEventListener("click", () => setPenActive(!penState.active));
  document.getElementById("btnPenDone")?.addEventListener("click", () => setPenActive(false));
  document.getElementById("btnPenStylus")?.addEventListener("click", () => {
    penState.stylusOnly = !penState.stylusOnly;
    syncPenUI();
  });
  penBar?.querySelectorAll(".pen-seg").forEach(btn => {
    btn.addEventListener("click", () => {
      penState.subMode = btn.dataset.penmode;
      syncPenUI();
    });
  });
  penBar?.querySelectorAll("[data-pencolor]").forEach(btn => {
    btn.addEventListener("click", () => {
      penState.tool = btn.dataset.pencolor;
      syncPenUI();
    });
  });

  // Global Stylus Auto-Detection (Xiaomi Smart Pen, S Pen, Apple Pencil, USI)
  const detectStylus = e => {
    lastPointerType = e.pointerType || "";
    if (e.pointerType === "pen" && !penState.stylusDetected) {
      penState.stylusDetected = true;
      penState.stylusOnly = true;
      syncPenUI();
    }
  };
  document.addEventListener("pointerdown", detectStylus, { capture: true, passive: true });
  document.addEventListener("pointermove", detectStylus, { capture: true, passive: true });

  // Non-passive touch guard: prevents scrolling ONLY for stylus or finger in non-stylus Phrase mode
  const guardTouch = e => {
    if (!penState.active) return;
    if (e.target && e.target.closest && e.target.closest("svg")) return;
    const container = e.target && e.target.closest && e.target.closest("[data-hl-item][data-hl-scope]");
    if (!container) return;
    const t0 = e.touches && e.touches[0];
    const isStylus = (t0 && t0.touchType === "stylus") || lastPointerType === "pen";
    if (penState.stylusOnly) {
      if (isStylus && (penState.subMode === "phrase" || penState.tool === "eraser")) {
        e.preventDefault();
      }
      return;
    }
    if (penState.subMode === "phrase") {
      e.preventDefault();
    }
  };
  document.addEventListener("touchstart", guardTouch, { passive: false });
  document.addEventListener("touchmove", guardTouch, { passive: false });

  // Pen Mode Pointer Drag-to-Paint (Phrase) + Scrub Eraser + Tap (Line)
  document.addEventListener("pointerdown", e => {
    if (!penState.active || !e.isPrimary) return;
    if (e.pointerType === "mouse" && e.button !== 0) return;
    if (e.target.closest("#penBar, #hlToolbar, .gtk-headerbar, .sidebar, .modal-backdrop, .mobile-bottom-nav, button, a, input, textarea, select, summary, svg")) return;
    if (!canPointerHighlight(e.pointerType)) return;

    const container = e.target.closest("[data-hl-item][data-hl-scope]");
    if (!container) return;

    if (penState.tool === "eraser") {
      const mark = e.target.closest("mark.hl-mark");
      if (mark) eraseHighlightMark(mark);
      penDrag = { mode: "erase", pointerId: e.pointerId };
      return;
    }

    if (penState.subMode === "line") {
      penLineTap = {
        pointerId: e.pointerId,
        x: e.clientX,
        y: e.clientY,
        container,
        target: e.target,
      };
      return;
    }

    const hit = getCaretHitAtPoint(container, e.clientX, e.clientY);
    if (hit === null) return;
    const fullText = getContainerText(container);
    const boundaries = getBlockBoundaries(container);
    const snapped = snapWordBounds(fullText, hit.offset, hit.offset, boundaries, hit.atEnd);
    penDrag = {
      mode: "paint",
      pointerId: e.pointerId,
      container,
      itemId: container.dataset.hlItem,
      scope: container.dataset.hlScope,
      anchorOffset: hit.offset,
      anchorAtEnd: hit.atEnd,
      fullText,
      boundaries,
      lastLo: snapped.start,
      lastHi: snapped.end,
    };
    if (snapped.end > snapped.start) {
      applyHighlightsInContainer(container, { start: snapped.start, end: snapped.end, color: penState.tool });
    }
    try { container.setPointerCapture(e.pointerId); } catch (err) {}
  });

  document.addEventListener("pointermove", e => {
    if (!penDrag || e.pointerId !== penDrag.pointerId) return;
    if (penDrag.mode === "erase") {
      const el = document.elementFromPoint(e.clientX, e.clientY);
      const mark = el && el.closest("mark.hl-mark");
      if (mark) eraseHighlightMark(mark);
      return;
    }
    if (penDrag.mode === "paint") {
      const cur = getCaretHitAtPoint(penDrag.container, e.clientX, e.clientY);
      if (cur === null) return;
      const snapped = snapWordBounds(penDrag.fullText, penDrag.anchorOffset, cur.offset, penDrag.boundaries, penDrag.anchorAtEnd);
      if (snapped.start !== penDrag.lastLo || snapped.end !== penDrag.lastHi) {
        penDrag.lastLo = snapped.start;
        penDrag.lastHi = snapped.end;
        applyHighlightsInContainer(penDrag.container, { start: snapped.start, end: snapped.end, color: penState.tool });
      }
    }
  });

  const finishPenPointer = e => {
    if (penLineTap && e.pointerId === penLineTap.pointerId) {
      const dx = e.clientX - penLineTap.x;
      const dy = e.clientY - penLineTap.y;
      if (Math.hypot(dx, dy) < 12) {
        highlightTappedLine(penLineTap.container, penLineTap.target);
      }
      penLineTap = null;
    }
    if (!penDrag || e.pointerId !== penDrag.pointerId) return;
    const d = penDrag;
    penDrag = null;
    try { d.container?.releasePointerCapture?.(e.pointerId); } catch (err) {}
    if (d.mode === "paint" && d.lastHi > d.lastLo) {
      commitHighlightRange(
        d.itemId,
        d.scope,
        d.lastLo,
        d.lastHi,
        penState.tool,
        d.fullText.slice(d.lastLo, d.lastHi),
        false
      );
    } else if (d.mode === "paint" && d.container) {
      applyHighlightsInContainer(d.container);
    }
  };
  document.addEventListener("pointerup", finishPenPointer);
  document.addEventListener("pointercancel", e => {
    penLineTap = null;
    if (!penDrag || e.pointerId !== penDrag.pointerId) return;
    const d = penDrag;
    penDrag = null;
    if (d.mode === "paint" && d.container) applyHighlightsInContainer(d.container);
  });

  // Existing Quick-Edit Toolbar (Desktop drag-select + tap existing highlight outside Pen Mode)
  if (!tb) return;
  tb.addEventListener("mousedown", e => e.preventDefault());

  tb.querySelectorAll(".hl-swatch").forEach(sw => {
    sw.addEventListener("click", e => {
      e.stopPropagation();
      if (!pendingHl) return;
      const color = sw.dataset.color;
      const { itemId, scope } = pendingHl;
      if (pendingHl.mode === "new") {
        commitHighlightRange(itemId, scope, pendingHl.start, pendingHl.end, color, pendingHl.text, false);
        try { window.getSelection().removeAllRanges(); } catch (err) {}
      } else if (pendingHl.mode === "edit") {
        const found = (appState.highlights[itemId] || []).find(h => h.id === pendingHl.hlId);
        if (found) {
          found.color = color;
          saveState();
          refreshHighlightsForItem(itemId);
        }
      }
      hideHlToolbar();
    });
  });

  const rmBtn = document.getElementById("btnHlRemove");
  if (rmBtn) rmBtn.addEventListener("click", e => {
    e.stopPropagation();
    if (!pendingHl || pendingHl.mode !== "edit") return;
    const { itemId, hlId } = pendingHl;
    appState.highlights[itemId] = (appState.highlights[itemId] || []).filter(h => h.id !== hlId);
    if (!appState.highlights[itemId].length) delete appState.highlights[itemId];
    saveState();
    refreshHighlightsForItem(itemId);
    hideHlToolbar();
    if (filters.status === "highlighted") applyFilters();
  });

  document.addEventListener("mouseup", () => {
    if (penState.active) return;
    clearTimeout(hlSelTimer);
    hlSelTimer = setTimeout(checkDesktopTextSelection, 40);
  });

  document.addEventListener("click", e => {
    if (penState.active) return;
    if (e.target.closest("#hlToolbar")) return;
    const sel = window.getSelection();
    if (sel && !sel.isCollapsed && sel.toString().trim()) return;
    const mark = e.target.closest("mark.hl-mark");
    if (mark) {
      const itemId = mark.dataset.hlItem;
      const scope = mark.dataset.hlScope;
      const hlId = mark.dataset.hlId;
      const found = (appState.highlights[itemId] || []).find(h => h.id === hlId);
      if (found) {
        pendingHl = { mode: "edit", itemId, scope, hlId, color: found.color, container: mark.closest("[data-hl-item]") };
        showHlToolbar(mark.getBoundingClientRect(), found.color);
        return;
      }
    }
    hideHlToolbar();
  });
}

function esc(str) {
  return String(str || "")
    .replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
}

function formatQuestion(txt) {
  const idx = txt.indexOf(":");
  if (idx > 1 && idx < 48) {
    return `<span class="q-lead">${esc(txt.slice(0, idx + 1))}</span>${esc(txt.slice(idx + 1))}`;
  }
  return esc(txt);
}

function tagClass(t) {
  const m = {
    "Slide": "tag-slide",
    "Figure/Diagram": "tag-figure",
    "Clinical": "tag-clinical",
    "Mechanism/Pathway": "tag-pathway",
    "Normal Values/Graph": "tag-formula",
    "Practical/OSPE": "tag-practical",
    "Viva Thread": "tag-thread",
    "Examiner Bank": "tag-examiner",
  };
  return m[t] || "b-src";
}

function updateProgressUI() {
  const total = MANIFEST.total_entries || 0;
  let mastered = 0, revision = 0, bm = 0;
  for (const st of Object.values(appState.progress)) {
    if (st === "mastered") mastered++;
    else if (st === "revision") revision++;
  }
  for (const v of Object.values(appState.bookmarks)) {
    if (v) bm++;
  }
  const pct = total ? Math.round((mastered / total) * 100) : 0;
  document.getElementById("progText").textContent = `${mastered} / ${total} (${pct}%)`;
  document.getElementById("progFill").style.width = `${pct}%`;
  document.getElementById("revText").textContent = `${revision} revision`;
  document.getElementById("bmText").textContent = `${bm} bookmarked`;
  updateDigestBadge();
}

function updateDigestBadge() {
  const badge = document.getElementById("digestBadge");
  if (!badge) return;
  const ids = new Set();
  for (const [id, txt] of Object.entries(appState.notes || {})) {
    if (txt && txt.trim()) ids.add(id);
  }
  for (const [id, arr] of Object.entries(appState.highlights || {})) {
    if (arr && arr.length) ids.add(id);
  }
  for (const [id, v] of Object.entries(appState.bookmarks || {})) {
    if (v) ids.add(id);
  }
  const n = ids.size;
  badge.textContent = n > 99 ? "99+" : String(n);
  badge.classList.toggle("hidden", n === 0);
  if (window.AndroidBridge?.onDigestCountChanged) {
    try { window.AndroidBridge.onDigestCountChanged(n); } catch (e) {}
  }
}

// ============================================================================
// Sidebar & Filter Controls (Driven by Manifest with Card 4 Item-Level Split)
// ============================================================================
function buildSidebar() {
  const tree = document.getElementById("moduleTree");
  const visibleModules = MANIFEST.modules.filter(m => {
    if (filters.paper === "ALL") return true;
    return PAPER_CARDS[filters.paper]?.has(m);
  });

  const allTotal = filters.paper === "ALL"
    ? MANIFEST.total_entries
    : ((MANIFEST.paper_counts && MANIFEST.paper_counts[filters.paper]) || MANIFEST.total_entries);
  const allLabel = filters.paper === "ALL" ? "All Physiology Cards" : `All ${filters.paper} Cards`;

  let html = `<button class="mod-btn ${filters.module === 'ALL' ? 'active' : ''}" data-mod="ALL" data-sub="ALL">
    <span>${esc(allLabel)}</span><span class="count-pill">${allTotal}</span></button>`;

  for (const m of visibleModules) {
    const mCount = filters.paper === "ALL"
      ? (MANIFEST.module_counts[m] || 0)
      : ((MANIFEST.paper_module_counts?.[filters.paper]?.[m]) ?? (MANIFEST.module_counts[m] || 0));
    const subs = filters.paper === "ALL"
      ? (MANIFEST.subtopic_counts[m] || {})
      : ((MANIFEST.paper_subtopic_counts?.[filters.paper]?.[m]) || (MANIFEST.subtopic_counts[m] || {}));

    let displayMod = m;
    if (m === CARD_4 && filters.paper === "Paper I") displayMod = "Card 4: GIT Physiology (Items 1–2)";
    if (m === CARD_4 && filters.paper === "Paper II") displayMod = "Card 4: Renal Physiology (Items 3–7)";

    const isModActive = filters.module === m && filters.subtopic === "ALL";
    html += `<button class="mod-btn ${isModActive ? 'active' : ''}" data-mod="${esc(m)}" data-sub="ALL">
      <span>${esc(displayMod)}</span><span class="count-pill">${mCount}</span></button>`;
    if (filters.module === m) {
      html += `<div class="sub-list">`;
      for (const [sub, cnt] of Object.entries(subs).sort((a, b) => a[0].localeCompare(b[0], undefined, { numeric: true }))) {
        const isSubActive = filters.subtopic === sub;
        html += `<button class="sub-btn ${isSubActive ? 'active' : ''}" data-mod="${esc(m)}" data-sub="${esc(sub)}">
          <span>${esc(sub)}</span><span>${cnt}</span></button>`;
      }
      html += `</div>`;
    }
  }
  tree.innerHTML = html;

  tree.querySelectorAll("button").forEach(btn => {
    btn.addEventListener("click", () => {
      const targetMod = btn.dataset.mod;
      filters.module = targetMod;
      filters.subtopic = btn.dataset.sub;
      filters.limit = 60;
      if (targetMod === CARD_PRACTICAL && filters.paper !== "ALL") {
        filters.paper = "ALL";
        document.querySelectorAll(".paper-btn").forEach(x => x.classList.toggle("active", x.dataset.paper === "ALL"));
      }
      buildSidebar();
      if (targetMod === "ALL") {
        loadAllRemaining().then(applyFilters);
      } else {
        loadModule(targetMod).then(applyFilters);
      }
      applyFilters();
      triggerAnim(document.getElementById("qList"), "list-animate");
      closeSidebar();
    });
  });
}

function syncBodyScrollLock() {
  const sidebarOpen = document.getElementById("sidebar")?.classList.contains("open");
  const aboutOpen = !document.getElementById("aboutModal")?.classList.contains("hidden");
  const settingsOpen = !document.getElementById("settingsModal")?.classList.contains("hidden");
  const digestOpen = !document.getElementById("digestModal")?.classList.contains("hidden");
  document.body.classList.toggle("scroll-locked", !!(sidebarOpen || aboutOpen || settingsOpen || digestOpen));
}

function openSidebar() {
  document.querySelector(".gtk-headerbar")?.classList.remove("hdr-hidden");
  document.getElementById("sidebar").classList.add("open");
  document.getElementById("sidebarBackdrop")?.classList.remove("hidden");
  syncBodyScrollLock();
}
function closeSidebar() {
  document.getElementById("sidebar").classList.remove("open");
  document.getElementById("sidebarBackdrop")?.classList.add("hidden");
  syncBodyScrollLock();
}

function syncHeaderHeightVar() {
  const hdr = document.querySelector(".gtk-headerbar");
  if (!hdr) return;
  const setH = () => {
    const h = Math.ceil(hdr.getBoundingClientRect().height);
    if (h > 0) document.documentElement.style.setProperty("--hdr-h", `${h}px`);
  };
  setH();
  if (typeof ResizeObserver !== "undefined") {
    new ResizeObserver(setH).observe(hdr);
  }
  window.addEventListener("resize", setH, { passive: true });
}

function initScrollUX() {
  const hdr = document.querySelector(".gtk-headerbar");
  const topBtn = document.getElementById("btnBackToTop");
  let lastY = window.scrollY || 0;
  let ticking = false;

  const onScroll = () => {
    const y = window.scrollY || 0;
    if (topBtn) topBtn.classList.toggle("hidden", y < 420);

    if (hdr) {
      if (window.innerWidth > 768) {
        hdr.classList.remove("hdr-hidden");
      } else {
        const searchFocused = document.activeElement && document.activeElement.id === "searchInput";
        const sidebarOpen = document.getElementById("sidebar")?.classList.contains("open");
        const delta = y - lastY;
        if (y < 48 || searchFocused || sidebarOpen) {
          hdr.classList.remove("hdr-hidden");
        } else if (delta > 8 && y > 72) {
          hdr.classList.add("hdr-hidden");
        } else if (delta < -6) {
          hdr.classList.remove("hdr-hidden");
        }
      }
    }
    lastY = y;
    ticking = false;
  };

  window.addEventListener("scroll", () => {
    if (!ticking) {
      ticking = true;
      window.requestAnimationFrame(onScroll);
    }
  }, { passive: true });

  window.addEventListener("resize", () => {
    if (hdr && window.innerWidth > 768) hdr.classList.remove("hdr-hidden");
  }, { passive: true });

  topBtn?.addEventListener("click", () => {
    window.scrollTo({ top: 0, behavior: appState.settings.uiMotion !== false ? "smooth" : "auto" });
  });
}

function updateToggleAllBtn() {
  const btn = document.getElementById("btnToggleAllAnswers");
  if (!btn) return;
  const cards = document.querySelectorAll("#qList .q-card");
  if (!cards.length) {
    btn.classList.add("hidden");
    return;
  }
  btn.classList.remove("hidden");
  let allOpen = true;
  cards.forEach(c => {
    if (c.querySelector(".q-drawer")?.classList.contains("hidden")) allOpen = false;
  });
  btn.textContent = allOpen ? "Collapse All Answers" : "Expand All Answers";
}

function updateActiveFilterBadge() {
  let active = 0;
  if (filters.paper !== "ALL") active++;
  active += filters.tags.length;
  active += filters.examiners.length;
  active += filters.sources.length;
  if (filters.minYield > 0) active++;
  if (filters.status !== "ALL") active++;
  if (filters.sort !== "yield") active++;
  const badge = document.getElementById("activeFilterBadge");
  if (!badge) return;
  badge.textContent = String(active);
  badge.classList.toggle("hidden", active === 0);
}

const MULTI_SELECTS = {};

function closeAllMultiSelects(exceptId = null) {
  Object.entries(MULTI_SELECTS).forEach(([id, ctrl]) => {
    if (id !== exceptId) ctrl.close();
  });
}

function initMultiSelect(wrapId, config) {
  const wrap = document.getElementById(wrapId);
  if (!wrap) return null;
  const trigger = wrap.querySelector(".ms-trigger");
  const labelEl = wrap.querySelector(".ms-label");
  const popover = wrap.querySelector(".ms-popover");
  const listEl = wrap.querySelector(".ms-pop-list");
  const clearBtn = wrap.querySelector(".ms-clear-btn");
  const modeBtns = wrap.querySelectorAll(".ms-mode-btn");

  const ctrl = {
    open() {
      closeAllMultiSelects(wrapId);
      popover.classList.remove("hidden");
      trigger.setAttribute("aria-expanded", "true");
    },
    close() {
      popover.classList.add("hidden");
      trigger.setAttribute("aria-expanded", "false");
    },
    isOpen() {
      return !popover.classList.contains("hidden");
    },
    populate(options) {
      listEl.innerHTML = options.map(o => `
        <label class="ms-opt">
          <input type="checkbox" value="${esc(o.value)}" />
          <span class="ms-opt-name" title="${esc(o.label)}">${esc(o.label)}</span>
          ${o.count != null ? `<span class="ms-cnt">${o.count}</span>` : ""}
        </label>
      `).join("");
      listEl.querySelectorAll('input[type="checkbox"]').forEach(cb => {
        cb.addEventListener("change", () => {
          const vals = [...listEl.querySelectorAll('input[type="checkbox"]:checked')].map(x => x.value);
          config.onChange(vals);
          ctrl.sync();
        });
      });
      ctrl.sync();
    },
    sync() {
      const selected = config.getValues();
      const mode = config.getMode();
      const selSet = new Set(selected);
      listEl.querySelectorAll('input[type="checkbox"]').forEach(cb => {
        cb.checked = selSet.has(cb.value);
      });
      modeBtns.forEach(b => b.classList.toggle("active", b.dataset.mode === mode));
      trigger.classList.toggle("ms-active", selected.length > 0);
      if (!selected.length) {
        labelEl.textContent = config.allLabel();
      } else if (selected.length === 1) {
        labelEl.textContent = selected[0];
      } else {
        labelEl.textContent = `${config.pluralLabel} (${selected.length} · ${mode})`;
      }
    }
  };

  trigger.addEventListener("click", e => {
    e.stopPropagation();
    if (ctrl.isOpen()) ctrl.close();
    else ctrl.open();
  });
  popover.addEventListener("click", e => e.stopPropagation());
  modeBtns.forEach(b => {
    b.addEventListener("click", () => {
      config.onModeChange(b.dataset.mode);
      ctrl.sync();
    });
  });
  clearBtn?.addEventListener("click", () => {
    config.onChange([]);
    ctrl.sync();
  });

  MULTI_SELECTS[wrapId] = ctrl;
  return ctrl;
}

document.addEventListener("click", () => closeAllMultiSelects());

function syncTagChips() {
  const tagRow = document.getElementById("tagFilterRow");
  if (!tagRow) return;
  const selSet = new Set(filters.tags);
  tagRow.querySelectorAll(".tag-chip").forEach(ch => {
    const t = ch.dataset.tag;
    ch.classList.toggle("active", t === "All" ? filters.tags.length === 0 : selSet.has(t));
  });
  const modeBtn = document.getElementById("btnTagMode");
  if (modeBtn) {
    modeBtn.classList.toggle("hidden", filters.tags.length < 2);
    modeBtn.textContent = filters.tagMode === "AND" ? "Match: All (AND)" : "Match: Any (OR)";
    modeBtn.title = filters.tagMode === "AND"
      ? "Questions must have ALL selected tags — click to switch to Any (OR)"
      : "Questions match ANY selected tag — click to switch to All (AND)";
  }
}

function toggleArrayFilter(key, val) {
  const arr = filters[key];
  const idx = arr.indexOf(val);
  if (idx >= 0) arr.splice(idx, 1);
  else arr.push(val);
  filters.limit = 60;
  syncTagChips();
  MULTI_SELECTS.msSource?.sync();
  MULTI_SELECTS.msExaminer?.sync();
  ensureNeededModulesLoaded();
  applyFilters();
}

function renderActiveFilterPills() {
  const bar = document.getElementById("activeFilterPills");
  if (!bar) return;
  const pills = [];

  if (filters.paper !== "ALL") {
    pills.push(`<span class="af-pill"><span class="af-pill-lbl">Paper</span> ${esc(filters.paper)} <button type="button" class="af-pill-x" data-rm-kind="paper" aria-label="Remove paper filter">×</button></span>`);
  }
  if (filters.tags.length >= 2) {
    pills.push(`<button type="button" class="af-mode-pill" data-toggle-mode="tagMode" title="Switch tag match logic">Tags: ${filters.tagMode}</button>`);
  }
  filters.tags.forEach(t => {
    pills.push(`<span class="af-pill"><span class="af-pill-lbl">Tag</span> ${esc(t)} <button type="button" class="af-pill-x" data-rm-kind="tag" data-rm-val="${esc(t)}" aria-label="Remove tag ${esc(t)}">×</button></span>`);
  });
  if (filters.examiners.length >= 2) {
    pills.push(`<button type="button" class="af-mode-pill" data-toggle-mode="examinerMode" title="Switch examiner match logic">Examiners: ${filters.examinerMode}</button>`);
  }
  filters.examiners.forEach(ex => {
    pills.push(`<span class="af-pill"><span class="af-pill-lbl">Examiner</span> ${esc(ex)} <button type="button" class="af-pill-x" data-rm-kind="examiner" data-rm-val="${esc(ex)}" aria-label="Remove examiner ${esc(ex)}">×</button></span>`);
  });
  if (filters.sources.length >= 2) {
    pills.push(`<button type="button" class="af-mode-pill" data-toggle-mode="sourceMode" title="Switch source match logic">Sources: ${filters.sourceMode}</button>`);
  }
  filters.sources.forEach(src => {
    pills.push(`<span class="af-pill"><span class="af-pill-lbl">Source</span> ${esc(src)} <button type="button" class="af-pill-x" data-rm-kind="source" data-rm-val="${esc(src)}" aria-label="Remove source ${esc(src)}">×</button></span>`);
  });
  if (filters.minYield > 0) {
    pills.push(`<span class="af-pill"><span class="af-pill-lbl">Yield</span> ×${filters.minYield}+ <button type="button" class="af-pill-x" data-rm-kind="minYield" aria-label="Remove frequency filter">×</button></span>`);
  }
  if (filters.status !== "ALL") {
    pills.push(`<span class="af-pill"><span class="af-pill-lbl">Status</span> ${esc(filters.status)} <button type="button" class="af-pill-x" data-rm-kind="status" aria-label="Remove status filter">×</button></span>`);
  }

  bar.classList.toggle("hidden", pills.length === 0);
  bar.innerHTML = pills.join("");

  bar.querySelectorAll(".af-pill-x").forEach(btn => {
    btn.addEventListener("click", () => {
      const kind = btn.dataset.rmKind;
      const val = btn.dataset.rmVal;
      if (kind === "paper") {
        filters.paper = "ALL";
        document.querySelectorAll(".paper-btn").forEach(x => x.classList.toggle("active", x.dataset.paper === "ALL"));
        buildSidebar();
      } else if (kind === "tag") {
        filters.tags = filters.tags.filter(x => x !== val);
        syncTagChips();
      } else if (kind === "examiner") {
        filters.examiners = filters.examiners.filter(x => x !== val);
        MULTI_SELECTS.msExaminer?.sync();
      } else if (kind === "source") {
        filters.sources = filters.sources.filter(x => x !== val);
        MULTI_SELECTS.msSource?.sync();
      } else if (kind === "minYield") {
        filters.minYield = 0;
        document.getElementById("selYield").value = "0";
      } else if (kind === "status") {
        filters.status = "ALL";
        document.getElementById("selStatus").value = "ALL";
      }
      filters.limit = 60;
      applyFilters();
    });
  });

  bar.querySelectorAll(".af-mode-pill").forEach(btn => {
    btn.addEventListener("click", () => {
      const k = btn.dataset.toggleMode;
      filters[k] = filters[k] === "AND" ? "OR" : "AND";
      filters.limit = 60;
      syncTagChips();
      MULTI_SELECTS.msExaminer?.sync();
      MULTI_SELECTS.msSource?.sync();
      applyFilters();
    });
  });
}

function buildControls() {
  const tagRow = document.getElementById("tagFilterRow");
  tagRow.innerHTML = TAG_LIST.map(t =>
    `<button type="button" class="tag-chip ${t === 'All' ? 'active' : ''}" data-tag="${esc(t)}">${esc(t)}</button>`
  ).join("") + `<button type="button" class="tag-mode-btn hidden" id="btnTagMode">Match: All (AND)</button>`;

  tagRow.querySelectorAll(".tag-chip").forEach(ch => {
    ch.addEventListener("click", () => {
      const t = ch.dataset.tag;
      if (t === "All") {
        filters.tags = [];
      } else {
        const idx = filters.tags.indexOf(t);
        if (idx >= 0) filters.tags.splice(idx, 1);
        else filters.tags.push(t);
      }
      filters.limit = 60;
      syncTagChips();
      if (filters.tags.length) loadAllRemaining();
      applyFilters();
    });
  });

  document.getElementById("btnTagMode")?.addEventListener("click", () => {
    filters.tagMode = filters.tagMode === "AND" ? "OR" : "AND";
    filters.limit = 60;
    syncTagChips();
    applyFilters();
  });

  document.querySelectorAll(".paper-btn").forEach(pb => {
    pb.addEventListener("click", () => {
      filters.paper = pb.dataset.paper;
      filters.limit = 60;
      if (filters.paper !== "ALL" && filters.module !== "ALL" && !PAPER_CARDS[filters.paper]?.has(filters.module)) {
        filters.module = "ALL";
        filters.subtopic = "ALL";
      } else if (filters.module === CARD_4 && filters.subtopic !== "ALL") {
        // Clear subtopic if it doesn't belong to newly selected paper
        const validSubs = MANIFEST.paper_subtopic_counts?.[filters.paper]?.[CARD_4] || {};
        if (filters.paper !== "ALL" && !(filters.subtopic in validSubs)) {
          filters.subtopic = "ALL";
        }
      }
      document.querySelectorAll(".paper-btn").forEach(x => x.classList.toggle("active", x.dataset.paper === filters.paper));
      buildSidebar();
      loadModulesForPaper(filters.paper).then(applyFilters);
      applyFilters();
      triggerAnim(document.getElementById("qList"), "list-animate");
    });
  });

  const exCtrl = initMultiSelect("msExaminer", {
    allLabel: () => "All Examiners",
    pluralLabel: "Examiners",
    getValues: () => filters.examiners,
    getMode: () => filters.examinerMode,
    onChange: vals => {
      filters.examiners = vals;
      filters.limit = 60;
      ensureNeededModulesLoaded();
      applyFilters();
    },
    onModeChange: mode => {
      filters.examinerMode = mode;
      filters.limit = 60;
      applyFilters();
    },
  });
  const exCounts = MANIFEST.examiner_counts || {};
  const exNames = [
    "Shamima Ma'am", "Shahanara Ma'am", "Tahmina Ma'am", "Mahbuba Ma'am",
    "Sayeda Tasnim Kamal Ma'am", "Tamanna Ma'am", "Suma Ma'am", "Nahid Ma'am",
    "Shahana Ma'am", "Prev Ext"
  ];
  Object.keys(exCounts).forEach(k => { if (!exNames.includes(k)) exNames.push(k); });
  exCtrl?.populate(exNames.map(name => ({ value: name, label: name, count: exCounts[name] ?? null })));

  const srcCtrl = initMultiSelect("msSource", {
    allLabel: () => "All Sources",
    pluralLabel: "Sources",
    getValues: () => filters.sources,
    getMode: () => filters.sourceMode,
    onChange: vals => {
      filters.sources = vals;
      filters.limit = 60;
      ensureNeededModulesLoaded();
      applyFilters();
    },
    onModeChange: mode => {
      filters.sourceMode = mode;
      filters.limit = 60;
      applyFilters();
    },
  });
  const srcCounts = MANIFEST.source_counts || {};
  srcCtrl?.populate(Object.keys(srcCounts).map(src => ({ value: src, label: src, count: srcCounts[src] })));
}

function ensureNeededModulesLoaded() {
  const needsAll = (
    filters.query.trim().length > 0 ||
    filters.tags.length > 0 ||
    filters.examiners.length > 0 ||
    filters.sources.length > 0 ||
    filters.status !== "ALL" ||
    filters.minYield > 0
  );
  if (filters.module !== "ALL") {
    loadModule(filters.module);
  } else if (needsAll) {
    loadAllRemaining();
  }
}

function applyFilters() {
  const qTerms = filters.query.trim().toLowerCase().split(/\s+/).filter(Boolean);
  const pool = getAllLoadedItems();

  filteredItems = pool.filter(it => {
    if (filters.paper !== "ALL" && it.paper !== filters.paper) return false;
    if (filters.module !== "ALL" && it.module !== filters.module) return false;
    if (filters.subtopic !== "ALL" && it.subtopic !== filters.subtopic) return false;
    if (filters.tags.length) {
      const itTags = it.tags || [];
      const ok = filters.tagMode === "AND"
        ? filters.tags.every(t => itTags.includes(t))
        : filters.tags.some(t => itTags.includes(t));
      if (!ok) return false;
    }
    if (filters.examiners.length) {
      const itEx = it.examiners || [];
      const ok = filters.examinerMode === "AND"
        ? filters.examiners.every(ex => itEx.includes(ex))
        : filters.examiners.some(ex => itEx.includes(ex));
      if (!ok) return false;
    }
    if (filters.sources.length) {
      const itSrc = it.sources || [];
      const ok = filters.sourceMode === "AND"
        ? filters.sources.every(s => itSrc.includes(s))
        : filters.sources.some(s => itSrc.includes(s));
      if (!ok) return false;
    }
    if (filters.minYield === 2 && it.freq_count < 2 && it.distinct_source_count < 2) return false;
    if (filters.minYield === 4 && it.freq_count < 4 && it.distinct_source_count < 3) return false;

    const st = appState.progress[it.id] || "unseen";
    if (filters.status === "unseen" && st !== "unseen") return false;
    if (filters.status === "revision" && st !== "revision") return false;
    if (filters.status === "mastered" && st !== "mastered") return false;
    if (filters.status === "bookmarked" && !appState.bookmarks[it.id]) return false;
    if (filters.status === "highlighted" && !(appState.highlights[it.id] && appState.highlights[it.id].length)) return false;
    if (filters.status === "answered" && !it.answer_html) return false;

    if (qTerms.length) {
      const hay = (
        it.id + " " + it.question + " " + it.module + " " + it.subtopic + " " +
        (it.tags || []).join(" ") + " " + (it.sources || []).join(" ") + " " +
        (it.examiners || []).join(" ") + " " + (it.slide_files || []).join(" ") + " " +
        (it.card_refs || []).join(" ") + " " +
        (it.variants || []).map(v => v.text).join(" ") + " " +
        (it.cross_questions || []).join(" ") + " " +
        (it.answer_points || []).join(" ") + " " + (it.refs || []).join(" ") + " " +
        (appState.notes[it.id] || "")
      ).toLowerCase();
      for (const term of qTerms) {
        if (!hay.includes(term)) return false;
      }
    }
    return true;
  });

  if (filters.sort === "yield") {
    filteredItems.sort((a, b) => b.yield_score - a.yield_score || b.freq_count - a.freq_count || a.id.localeCompare(b.id));
  } else if (filters.sort === "sources") {
    filteredItems.sort((a, b) => b.distinct_source_count - a.distinct_source_count || b.freq_count - a.freq_count);
  } else if (filters.sort === "repeat") {
    filteredItems.sort((a, b) => b.freq_count - a.freq_count || b.yield_score - a.yield_score || a.id.localeCompare(b.id));
  } else {
    filteredItems.sort((a, b) => a.id.localeCompare(b.id));
  }

  updateActiveFilterBadge();
  renderActiveFilterPills();
  renderBank();
  if (currentView === "flash") {
    rebuildFlashDeck({ keepSession: false });
  }
}

function renderBank() {
  const list = document.getElementById("qList");
  const slice = filteredItems.slice(0, filters.limit);
  const loadedMods = LOADED_MODULES.size;
  const totalMods = MANIFEST.modules.length;
  const loadNote = loadedMods < totalMods ? ` · loading modules (${loadedMods}/${totalMods})...` : "";

  document.getElementById("resultsCount").textContent =
    `Showing ${slice.length} of ${filteredItems.length} deduplicated Physiology questions${loadNote}`;
  document.getElementById("activeScopeNote").textContent =
    filters.module === "ALL"
      ? (filters.paper === "ALL" ? `All ${totalMods} Cards` : filters.paper)
      : `${filters.module}${filters.subtopic !== "ALL" ? " › " + filters.subtopic : ""}`;

  if (!slice.length) {
    list.innerHTML = `<div class="panel-card" style="text-align:center; color:var(--text-muted);">No matching Physiology questions${loadedMods < totalMods ? " yet (still loading remaining cards...)" : ". Try clearing filters or search keywords."}</div>`;
    document.getElementById("btnLoadMore").classList.add("hidden");
    updateToggleAllBtn();
    return;
  }

  list.innerHTML = slice.map(it => {
    const st = appState.progress[it.id] || "";
    const bm = !!appState.bookmarks[it.id];
    const hlCnt = (appState.highlights[it.id] || []).length;
    const hasNote = !!(appState.notes[it.id] && appState.notes[it.id].trim());
    const hasAns = !!it.answer_html;
    const hasDetails = it.variants.length || it.cross_questions.length || it.card_refs.length || (it.slide_files && it.slide_files.length) || hasAns || hasNote;
    const isDrawerOpen = openDrawers.has(it.id);
    const drawerLabelClosed = hasAns ? "Answer & Details" : (hasDetails ? `Details (${it.variants.length + it.cross_questions.length}) & Notes` : "+ Note");
    const drawerLabelOpen = hasAns ? "Hide Answer & Details" : (hasDetails ? "Hide Details & Notes" : "Hide Note");

    return `<article class="q-card ${st ? 'status-' + st : ''}" data-id="${it.id}">
      <div class="q-top">
        <div class="q-meta">
          <span class="q-id">${it.id}</span>
          <span class="q-crumb">${esc(it.module)} › ${esc(it.subtopic)}</span>
          ${it.freq_count > 1 ? `<span class="badge b-yield">×${it.freq_count}</span>` : ""}
          ${hasAns ? `<span class="badge" style="background:var(--ok-bg); color:var(--ok-fg);">Answer Included</span>` : ""}
          ${hlCnt ? `<span class="badge b-hl">${hlCnt} HL</span>` : ""}
          ${(it.tags || []).map(t => `<span class="badge badge-clickable ${tagClass(t)} ${filters.tags.includes(t) ? 'badge-active' : ''}" data-filter-tag="${esc(t)}" title="Click to toggle tag filter">${esc(t)}</span>`).join("")}
        </div>
        <div class="q-meta">
          ${(it.examiners || []).map(ex => `<span class="badge badge-clickable tag-examiner ${filters.examiners.includes(ex) ? 'badge-active' : ''}" data-filter-examiner="${esc(ex)}" title="Click to toggle examiner filter">${esc(ex)}</span>`).join("")}
          ${(it.sources || []).map(s => `<span class="badge badge-clickable b-src ${filters.sources.includes(s) ? 'badge-active' : ''}" data-filter-source="${esc(s)}" title="Click to toggle source filter">${esc(s)}</span>`).join("")}
        </div>
      </div>
      <div class="q-text" data-hl-item="${esc(it.id)}" data-hl-scope="q">${formatQuestion(it.question)}</div>
      <div class="q-drawer ${isDrawerOpen ? '' : 'hidden'}">
        ${hasAns ? `<div class="drawer-sec"><h4>Structured Viva Answer</h4><div class="ans-rich" data-hl-item="${esc(it.id)}" data-hl-scope="ans">${it.answer_html}</div>${it.refs && it.refs.length ? `<div style="margin-top:6px; font-size:11.5px; color:var(--text-muted);">Ref: ${esc(it.refs.join(" | "))}</div>` : ""}</div>` : ""}
        ${it.cross_questions.length ? `<div class="drawer-sec"><details class="cq-details" open><summary>Cross-Questions &amp; Answers (${it.cross_questions.length})</summary><ul data-hl-item="${esc(it.id)}" data-hl-scope="cq">${it.cross_questions.map(c => `<li>${esc(c)}</li>`).join("")}</ul></details></div>` : ""}
        ${it.variants.length ? `<div class="drawer-sec"><h4>Alternate Phrasings Merged (${it.variants.length})</h4><ul>${it.variants.map(v => `<li><b>[${esc(v.source)}]</b> ${esc(v.text)}</li>`).join("")}</ul></div>` : ""}
        ${it.slide_files && it.slide_files.length ? `<div class="drawer-sec"><h4>Lecture Slide Decks (${it.slide_files.length})</h4><div>${esc(it.slide_files.join(" · "))}</div></div>` : ""}
        ${it.card_refs.length ? `<div class="drawer-sec"><h4>Viva Bank Tag Trace (${it.card_refs.length})</h4><div>${esc(it.card_refs.join(", "))}</div></div>` : ""}
        <div class="drawer-sec">
          <h4>My Viva Notes</h4>
          <textarea class="note-area" placeholder="Write normal values, mechanisms, curves, clinical pearls, or mnemonic...">${esc(appState.notes[it.id] || "")}</textarea>
        </div>
      </div>
      <div class="q-actions">
        <div class="q-btns">
          <button class="mini-btn ${st === 'mastered' ? 'active-ok' : ''}" data-act="mastered">✓ Mastered</button>
          <button class="mini-btn ${st === 'revision' ? 'active-warn' : ''}" data-act="revision">↻ Revision</button>
          <button class="mini-btn ${bm ? 'active-star' : ''}" data-act="bookmark">${bm ? '★ Saved' : '☆ Save'}</button>
          <button class="mini-btn" data-act="drawer" data-label-closed="${esc(drawerLabelClosed)}" data-label-open="${esc(drawerLabelOpen)}">${esc(isDrawerOpen ? drawerLabelOpen : drawerLabelClosed)}</button>
        </div>
        <span style="font-size:11.5px; color:var(--text-muted);">${esc(it.paper)}</span>
      </div>
    </article>`;
  }).join("");

  applyHighlightsInScope(list);

  const btnMore = document.getElementById("btnLoadMore");
  if (filteredItems.length > slice.length) {
    btnMore.classList.remove("hidden");
    btnMore.textContent = `Load More (${filteredItems.length - slice.length} remaining)`;
  } else {
    btnMore.classList.add("hidden");
  }

  list.querySelectorAll(".q-card").forEach(card => {
    const id = card.dataset.id;
    card.querySelectorAll(".mini-btn").forEach(b => {
      b.addEventListener("click", () => {
        const act = b.dataset.act;
        if (act === "mastered" || act === "revision") {
          const nextVal = appState.progress[id] === act ? "" : act;
          appState.progress[id] = nextVal;
          if (!appState.progress[id]) delete appState.progress[id];
          let shouldScrollCard = false;
          if (act === "mastered" && nextVal === "mastered" && openDrawers.has(id)) {
            openDrawers.delete(id);
            shouldScrollCard = true;
          }
          saveState();
          applyFilters();
          if (shouldScrollCard) {
            const newCard = [...document.querySelectorAll("#qList .q-card")].find(el => el.dataset.id === id);
            scrollCardIntoViewIfNeeded(newCard);
          }
        } else if (act === "bookmark") {
          if (appState.bookmarks[id]) delete appState.bookmarks[id];
          else appState.bookmarks[id] = true;
          saveState();
          applyFilters();
        } else if (act === "drawer") {
          const dr = card.querySelector(".q-drawer");
          const isNowHidden = dr.classList.toggle("hidden");
          if (isNowHidden) openDrawers.delete(id);
          else openDrawers.add(id);
          syncDrawerBtn(card, !isNowHidden);
          if (isNowHidden) scrollCardIntoViewIfNeeded(card);
          updateToggleAllBtn();
        }
      });
    });
    const ta = card.querySelector(".note-area");
    ta.addEventListener("input", () => {
      appState.notes[id] = ta.value;
      saveState();
    });
    card.querySelectorAll("[data-filter-tag]").forEach(el => {
      el.addEventListener("click", () => toggleArrayFilter("tags", el.dataset.filterTag));
    });
    card.querySelectorAll("[data-filter-examiner]").forEach(el => {
      el.addEventListener("click", () => toggleArrayFilter("examiners", el.dataset.filterExaminer));
    });
    card.querySelectorAll("[data-filter-source]").forEach(el => {
      el.addEventListener("click", () => toggleArrayFilter("sources", el.dataset.filterSource));
    });
  });
  updateToggleAllBtn();
}

function syncDrawerBtn(card, isOpen) {
  const btn = card?.querySelector('.mini-btn[data-act="drawer"]');
  if (!btn) return;
  btn.textContent = isOpen ? btn.dataset.labelOpen : btn.dataset.labelClosed;
}

function scrollCardIntoViewIfNeeded(card) {
  if (!card) return;
  const hdr = document.querySelector(".gtk-headerbar");
  const hdrBottom = hdr && !hdr.classList.contains("hdr-hidden") ? Math.max(0, hdr.getBoundingClientRect().bottom) : 0;
  const rect = card.getBoundingClientRect();
  if (rect.top < hdrBottom + 8) {
    window.scrollTo({ top: Math.max(0, window.scrollY + rect.top - hdrBottom - 12), behavior: "smooth" });
  }
}

// ============================================================================
// Mock SOE Card Simulator (50 Marks, 15 Minutes, Pre-Curated + Randomized)
// ============================================================================
let timerSec = 900, timerInterval = null;
function fmtTime(s) {
  const m = String(Math.floor(s / 60)).padStart(2, "0");
  const r = String(s % 60).padStart(2, "0");
  return `${m}:${r}`;
}
function resetTimer() {
  clearInterval(timerInterval); timerInterval = null; timerSec = 900;
  document.getElementById("mockTimer").textContent = fmtTime(timerSec);
  document.getElementById("btnTimerToggle").textContent = "Start";
}
function toggleTimer() {
  if (timerInterval) {
    clearInterval(timerInterval); timerInterval = null;
    document.getElementById("btnTimerToggle").textContent = "Resume";
  } else {
    document.getElementById("btnTimerToggle").textContent = "Pause";
    timerInterval = setInterval(() => {
      if (timerSec > 0) { timerSec--; document.getElementById("mockTimer").textContent = fmtTime(timerSec); }
      else { clearInterval(timerInterval); timerInterval = null; }
    }, 1000);
  }
}

function populateRealSetSelect() {
  const sel = document.getElementById("selRealSet");
  if (!SOE_SETS || !SOE_SETS.length) {
    sel.innerHTML = `<option value="">No curated sets loaded</option>`;
    return;
  }
  const groups = [
    ["High-Yield Paper I Sets (1–20)", SOE_SETS.filter(s => s.paper === "Paper I")],
    ["High-Yield Paper II Sets (1–20)", SOE_SETS.filter(s => s.paper === "Paper II")],
  ];
  sel.innerHTML = groups.map(([label, arr]) =>
    `<optgroup label="${esc(label)}">${arr.map(s => `<option value="${esc(s.id)}">${esc(s.title)}</option>`).join("")}</optgroup>`
  ).join("");
}

function renderSoeSet(setObj) {
  if (!setObj) return;
  document.getElementById("mockSubtitle").textContent =
    `${setObj.title} — Total Marks: ${setObj.total_marks} · Time: ${setObj.time_minutes} minutes (click Reveal Answer under any question)`;
  let html = `<div class="panel-card"><h3 style="margin-top:0;">${esc(setObj.title)} (${setObj.total_marks} Marks · ${setObj.time_minutes} min)</h3>
    <div class="mock-table-wrap"><table class="mock-table"><thead><tr><th>Q.No</th><th>Question &amp; Viva Answer</th><th>Cog</th><th>Marks</th></tr></thead><tbody>`;
  for (const q of setObj.questions) {
    const qKey = q.linked_id || `${setObj.id}_Q${q.q_no}`;
    const hasAns = !!(q.answer_html || (q.answer_points && q.answer_points.length));
    const ansBody = q.answer_html
      ? `<div class="ans-rich" style="margin-top:6px;" data-hl-item="${esc(qKey)}" data-hl-scope="ans">${q.answer_html}</div>`
      : (q.answer_points && q.answer_points.length ? `<ul class="ans-body-text" data-hl-item="${esc(qKey)}" data-hl-scope="ans">${q.answer_points.map(a => `<li>${esc(a)}</li>`).join("")}</ul>` : "");
    const extraCqs = q.cross_questions && q.cross_questions.length
      ? `<div style="margin-top:6px;"><b>Follow-up Cross-Questions:</b><ul data-hl-item="${esc(qKey)}" data-hl-scope="cq">${q.cross_questions.map(c => `<li>${esc(c)}</li>`).join("")}</ul></div>` : "";
    const refLine = q.refs && q.refs.length
      ? `<div style="margin-top:4px; font-size:11.5px; color:var(--text-muted);">Ref: ${esc(q.refs.join(" | "))}</div>` : "";
    const scopeTag = q.module ? `<div style="font-size:11px; color:var(--accent); margin-bottom:2px;">${esc(q.module)}${q.subtopic ? " › " + esc(q.subtopic) : ""}</div>` : "";
    html += `<tr>
      <td><b>${q.q_no}</b></td>
      <td>
        ${scopeTag}
        <div data-hl-item="${esc(qKey)}" data-hl-scope="q">${formatQuestion(q.question)}</div>
        ${(hasAns || extraCqs) ? `<details style="margin-top:6px;"><summary style="cursor:pointer; color:var(--accent); font-size:12px; font-weight:600;">Reveal Viva Answer${q.linked_id ? ` (${esc(q.linked_id)})` : ""}</summary>${ansBody}${extraCqs}${refLine}</details>` : ""}
      </td>
      <td><span class="badge b-cog">${esc(q.cognitive || "R")}</span></td>
      <td><b>${esc(q.marks || "5")}</b></td>
    </tr>`;
  }
  html += `</tbody></table></div></div>`;
  const mockBody = document.getElementById("mockCardBody");
  mockBody.innerHTML = html;
  applyHighlightsInScope(mockBody);
  triggerAnim(mockBody, "list-animate");
}

function pickRandom(arr, n = 1) {
  const copy = [...arr];
  const out = [];
  while (out.length < n && copy.length) {
    const idx = Math.floor(Math.random() * copy.length);
    out.push(copy.splice(idx, 1)[0]);
  }
  return out;
}

function generateMockSoe(paper) {
  loadModulesForPaper(paper).then(() => {
    const plan = paper === "Paper I"
      ? [
          ["Card 1: Cellular Physiology & Blood", 3],
          ["Card 2: Cardiovascular Physiology", 3],
          ["Card 3: Respiratory Physiology", 2],
          [CARD_4, 2]
        ]
      : [
          [CARD_4, 2],
          ["Card 5: Endocrine Physiology", 3],
          ["Card 6: Physiology of Reproduction", 2],
          ["Card 7: Neurophysiology & Special Senses", 3]
        ];
    const picked = [];
    plan.forEach(([mod, quota]) => {
      const pool = (MODULE_DATA[mod] || []).filter(x => x.paper === paper && x.answer_html);
      const fallback = (MODULE_DATA[mod] || []).filter(x => x.paper === paper);
      picked.push(...pickRandom(pool.length >= quota ? pool : fallback, quota));
    });
    const cogMap = ["R", "R", "U", "U", "U", "A", "A", "A", "E", "E"];
    const questions = picked.map((it, idx) => ({
      q_no: idx + 1,
      question: it.question,
      module: it.module,
      subtopic: it.subtopic,
      cognitive: cogMap[idx % cogMap.length],
      marks: "5",
      linked_id: it.id,
      answer_html: it.answer_html,
      answer_points: it.answer_points,
      cross_questions: (it.cross_questions || []).slice(0, 4),
      refs: it.refs || [],
    }));
    renderSoeSet({
      id: "RAND-" + paper,
      paper,
      title: `Randomized ${paper} Mock SOE Card`,
      total_marks: 50,
      time_minutes: 15,
      questions,
    });
  });
}

// ============================================================================
// Smart Flashcards (Separate Anki SM-2 Grading + Queue Filters + Shuffle + Summary)
// ============================================================================
const SRS_DAY_MS = 86400000;

function computeSrsNext(rec, grade, now = Date.now()) {
  const ease0 = rec?.ease ?? 2.5;
  const int0 = rec?.interval ?? 0;
  const reps0 = rec?.reps ?? 0;
  const lapses0 = rec?.lapses ?? 0;

  let ease = ease0, interval = int0, reps = reps0, lapses = lapses0;
  if (grade === "again") {
    reps = 0;
    interval = 0;
    lapses = lapses0 + 1;
    ease = Math.max(1.3, +(ease0 - 0.2).toFixed(2));
    return { ease, interval, reps, lapses, due: now, lastGrade: grade };
  }
  if (grade === "hard") {
    if (reps0 === 0) interval = 0.5;
    else interval = Math.max(1, Math.round(int0 * 1.2));
    reps = reps0 + 1;
    ease = Math.max(1.3, +(ease0 - 0.15).toFixed(2));
  } else if (grade === "good") {
    if (reps0 === 0) interval = 1;
    else if (reps0 === 1) interval = 6;
    else interval = Math.max(1, Math.round(int0 * ease0));
    reps = reps0 + 1;
  } else if (grade === "easy") {
    if (reps0 === 0) interval = 4;
    else if (reps0 === 1) interval = 10;
    else interval = Math.max(int0 + 1, Math.round(int0 * ease0 * 1.3));
    reps = reps0 + 1;
    ease = Math.min(3.0, +(ease0 + 0.15).toFixed(2));
  }
  return { ease, interval, reps, lapses, due: now + Math.round(interval * SRS_DAY_MS), lastGrade: grade };
}

function fmtSrsInterval(days) {
  if (!days || days <= 0) return "Now";
  if (days < 1) return "12h";
  if (days < 30) return `${days}d`;
  if (days < 365) return `${(days / 30).toFixed(1).replace(/\.0$/, "")}mo`;
  return `${(days / 365).toFixed(1).replace(/\.0$/, "")}y`;
}

function getSrsStatusInfo(id, now = Date.now()) {
  const rec = appState.srs?.[id];
  if (!rec) return { kind: "new", label: "Anki: New", cls: "b-srs" };
  if ((rec.due || 0) <= now) return { kind: "due", label: "Anki: Due", cls: "b-srs-due" };
  const daysLeft = Math.max(1, Math.ceil((rec.due - now) / SRS_DAY_MS));
  return { kind: "scheduled", label: `Anki: ${fmtSrsInterval(daysLeft)}`, cls: "b-srs" };
}

function filterFlashPoolByMode(items, mode) {
  const now = Date.now();
  if (mode === "all") return items;
  if (mode === "due_new") {
    return items.filter(it => {
      const rec = appState.srs?.[it.id];
      return !rec || (rec.due || 0) <= now;
    });
  }
  if (mode === "due") {
    return items.filter(it => {
      const rec = appState.srs?.[it.id];
      return rec && (rec.due || 0) <= now;
    });
  }
  if (mode === "unmastered") return items.filter(it => appState.progress[it.id] !== "mastered");
  if (mode === "revision") return items.filter(it => appState.progress[it.id] === "revision");
  if (mode === "bookmarked") return items.filter(it => !!appState.bookmarks[it.id]);
  return items;
}

function shuffleArray(arr) {
  const out = [...arr];
  for (let i = out.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [out[i], out[j]] = [out[j], out[i]];
  }
  return out;
}

function resetFlashSessionStats() {
  flashState.session = { reviewed: 0, again: 0, hard: 0, good: 0, easy: 0, missedIds: [] };
}

function rebuildFlashDeck(opts = {}) {
  const customItems = opts.items || null;
  const base = customItems ? [...customItems] : filterFlashPoolByMode(filteredItems, flashState.queueMode);
  flashState.deck = flashState.shuffle ? shuffleArray(base) : [...base];
  flashState.idx = 0;
  flashState.revealed = false;
  flashState.done = false;
  if (!opts.keepSession) resetFlashSessionStats();
  renderFlashToolbar();
  renderFlashcard();
}

function renderFlashToolbar() {
  const pillsEl = document.getElementById("flashQueuePills");
  if (pillsEl) {
    const modes = [
      ["all", "All"],
      ["due_new", "Due & New"],
      ["due", "Due"],
      ["unmastered", "Unmastered"],
      ["revision", "Revision"],
      ["bookmarked", "Saved"],
    ];
    pillsEl.innerHTML = modes.map(([k, lbl]) => {
      const cnt = filterFlashPoolByMode(filteredItems, k).length;
      return `<button type="button" class="tag-chip ${flashState.queueMode === k ? "active" : ""}" data-fqueue="${k}">${lbl} (${cnt})</button>`;
    }).join("");
    pillsEl.querySelectorAll("[data-fqueue]").forEach(btn => {
      btn.addEventListener("click", () => {
        flashState.queueMode = btn.dataset.fqueue;
        rebuildFlashDeck({ keepSession: false });
      });
    });
  }
  const shufBtn = document.getElementById("btnFlashShuffle");
  if (shufBtn) {
    shufBtn.textContent = flashState.shuffle ? "Shuffle: On" : "Shuffle: Off";
    shufBtn.classList.toggle("btn-shuffle-on", flashState.shuffle);
  }
}

function gradeFlashcard(grade) {
  if (!flashState.deck.length || flashState.done) return;
  const it = flashState.deck[flashState.idx];
  if (!it) return;
  const prev = appState.srs[it.id];
  appState.srs[it.id] = computeSrsNext(prev, grade);
  saveState();

  flashState.session.reviewed++;
  flashState.session[grade]++;

  if (grade === "again") {
    if (!flashState.session.missedIds.includes(it.id)) flashState.session.missedIds.push(it.id);
    const insertAt = Math.min(flashState.deck.length, flashState.idx + 4);
    flashState.deck.splice(insertAt, 0, it);
  }

  flashState.idx++;
  flashState.revealed = false;
  if (flashState.idx >= flashState.deck.length) {
    flashState.done = true;
  }
  renderFlashToolbar();
  renderFlashcard();
}

function renderFlashcard() {
  const box = document.getElementById("flashBox");
  renderFlashToolbar();

  if (flashState.done) {
    const s = flashState.session;
    const passed = s.hard + s.good + s.easy;
    const retPct = s.reviewed ? Math.round((passed / s.reviewed) * 100) : 100;
    document.getElementById("flashCounter").textContent = `Session complete · ${s.reviewed} graded`;
    box.innerHTML = `
      <div class="flash-summary">
        <h3>Flashcard Session Complete</h3>
        <div style="color:var(--text-muted); font-size:0.9rem;">
          Graded <b>${s.reviewed}</b> card${s.reviewed === 1 ? "" : "s"} · Recall Rate <b>${retPct}%</b>
        </div>
        <div class="flash-summary-grid">
          <div class="fs-stat"><div class="fs-stat-val" style="color:#F28B82;">${s.again}</div><div class="fs-stat-lbl">Again</div></div>
          <div class="fs-stat"><div class="fs-stat-val" style="color:#FDD663;">${s.hard}</div><div class="fs-stat-lbl">Hard</div></div>
          <div class="fs-stat"><div class="fs-stat-val" style="color:#81C995;">${s.good}</div><div class="fs-stat-lbl">Good</div></div>
          <div class="fs-stat"><div class="fs-stat-val" style="color:var(--accent);">${s.easy}</div><div class="fs-stat-lbl">Easy</div></div>
        </div>
        <div class="flash-summary-actions">
          ${s.missedIds.length ? `<button type="button" class="btn btn-primary" id="btnFlashPracticeMissed">Practice Missed (${s.missedIds.length})</button>` : ""}
          <button type="button" class="btn" id="btnFlashNewSession">Start Fresh Session</button>
        </div>
      </div>
    `;
    document.getElementById("btnFlashPracticeMissed")?.addEventListener("click", () => {
      const idSet = new Set(flashState.session.missedIds);
      const missed = filteredItems.filter(x => idSet.has(x.id));
      rebuildFlashDeck({ items: missed, keepSession: false });
    });
    document.getElementById("btnFlashNewSession")?.addEventListener("click", () => {
      rebuildFlashDeck({ keepSession: false });
    });
    return;
  }

  if (!flashState.deck.length) {
    document.getElementById("flashCounter").textContent = "0 cards in current queue";
    box.innerHTML = `<div style="text-align:center; color:var(--text-muted); margin:auto;">No questions match this flashcard queue. Try switching queue filter or clearing Question Bank filters.</div>`;
    return;
  }
  if (flashState.idx >= flashState.deck.length) flashState.idx = 0;
  if (flashState.idx < 0) flashState.idx = flashState.deck.length - 1;
  const it = flashState.deck[flashState.idx];
  const srsInfo = getSrsStatusInfo(it.id);
  const rec = appState.srs[it.id];
  const nextAgain = fmtSrsInterval(computeSrsNext(rec, "again").interval);
  const nextHard = fmtSrsInterval(computeSrsNext(rec, "hard").interval);
  const nextGood = fmtSrsInterval(computeSrsNext(rec, "good").interval);
  const nextEasy = fmtSrsInterval(computeSrsNext(rec, "easy").interval);

  document.getElementById("flashCounter").textContent =
    `Card ${flashState.idx + 1} of ${flashState.deck.length} · ${srsInfo.label} · Graded: ${flashState.session.reviewed}`;

  box.innerHTML = `
    <div>
      <div class="q-meta">
        <span class="q-id">${it.id}</span>
        <span class="q-crumb">${esc(it.module)} › ${esc(it.subtopic)}</span>
        <span class="badge ${srsInfo.cls}">${esc(srsInfo.label)}</span>
        ${it.freq_count > 1 ? `<span class="badge b-yield">×${it.freq_count}</span>` : ""}
        ${(it.examiners || []).map(ex => `<span class="badge tag-examiner">${esc(ex)}</span>`).join("")}
        ${(it.tags || []).map(t => `<span class="badge ${tagClass(t)}">${esc(t)}</span>`).join("")}
      </div>
      <div class="flash-q ${flashState.revealed ? '' : 'tap-reveal'}" data-hl-item="${esc(it.id)}" data-hl-scope="q">${formatQuestion(it.question)}</div>
      ${flashState.revealed ? `<div class="flash-reveal">
        <div><b>Sources:</b> ${esc((it.sources || []).join(", "))} · <b>${esc(it.paper)}</b></div>
        ${it.answer_html ? `<div class="ans-rich" style="margin-top:8px;" data-hl-item="${esc(it.id)}" data-hl-scope="ans">${it.answer_html}</div>` : (it.answer_points && it.answer_points.length ? `<div class="ans-body-text" style="margin-top:6px;"><b>Structured Viva Answer:</b><ul data-hl-item="${esc(it.id)}" data-hl-scope="ans">${it.answer_points.map(a => `<li>${esc(a)}</li>`).join("")}</ul></div>` : "")}
        ${it.cross_questions.length ? `<div style="margin-top:6px;"><b>Follow-up Cross-Questions:</b><ul data-hl-item="${esc(it.id)}" data-hl-scope="cq">${it.cross_questions.map(c => `<li>${esc(c)}</li>`).join("")}</ul></div>` : ""}
        ${it.variants.length ? `<div style="margin-top:6px;"><b>Variants:</b><ul>${it.variants.map(v => `<li>[${esc(v.source)}] ${esc(v.text)}</li>`).join("")}</ul></div>` : ""}
        ${it.refs && it.refs.length ? `<div style="margin-top:6px; font-size:11.5px; color:var(--text-muted);"><b>Ref:</b> ${esc(it.refs.join(" | "))}</div>` : ""}
        ${appState.notes[it.id] ? `<div style="margin-top:6px;"><b>Your Note:</b> ${esc(appState.notes[it.id])}</div>` : ""}
      </div>` : `<button class="btn btn-primary" id="btnFlashReveal">Reveal Answer / Diagrams / Cross-Qs (Space)</button><div class="flash-swipe-hint">Tip: Tap question to reveal · Swipe left/right for Next/Prev</div>`}
    </div>
    <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:8px; margin-top:18px; padding-top:12px; border-top:1px solid var(--border-subtle);">
      <div style="display:flex; gap:6px;">
        <button class="btn" id="btnFPrev">← Prev (K)</button>
        <button class="btn" id="btnFNext">Next (J) →</button>
      </div>
      <div class="flash-grade-btns">
        <button class="btn btn-grade btn-grade-again" id="btnFAgain"><span>1 · Again</span><span class="g-sub">${nextAgain}</span></button>
        <button class="btn btn-grade btn-grade-hard" id="btnFHard"><span>2 · Hard</span><span class="g-sub">${nextHard}</span></button>
        <button class="btn btn-grade btn-grade-good" id="btnFGood"><span>3 · Good</span><span class="g-sub">${nextGood}</span></button>
        <button class="btn btn-grade btn-grade-easy" id="btnFEasy"><span>4 · Easy</span><span class="g-sub">${nextEasy}</span></button>
      </div>
    </div>
  `;

  applyHighlightsInScope(box);

  const revBtn = document.getElementById("btnFlashReveal");
  if (revBtn) revBtn.addEventListener("click", () => { flashState.revealed = true; renderFlashcard(); });
  const fqEl = box.querySelector(".flash-q.tap-reveal");
  if (fqEl) fqEl.addEventListener("click", e => {
    if (penState.active) return;
    if (e.target.closest("mark.hl-mark")) return;
    const sel = window.getSelection();
    if (sel && !sel.isCollapsed && sel.toString().trim()) return;
    flashState.revealed = true;
    renderFlashcard();
  });
  document.getElementById("btnFPrev").addEventListener("click", () => { flashState.idx--; flashState.revealed = false; renderFlashcard(); });
  document.getElementById("btnFNext").addEventListener("click", () => { flashState.idx++; flashState.revealed = false; renderFlashcard(); });
  document.getElementById("btnFAgain").addEventListener("click", () => gradeFlashcard("again"));
  document.getElementById("btnFHard").addEventListener("click", () => gradeFlashcard("hard"));
  document.getElementById("btnFGood").addEventListener("click", () => gradeFlashcard("good"));
  document.getElementById("btnFEasy").addEventListener("click", () => gradeFlashcard("easy"));
}

// ============================================================================
// Study Digest Modal (Notes, Highlights & Bookmarks + Cheat Sheet Print & MD Export)
// ============================================================================
function htmlToPlainText(html) {
  if (!html) return "";
  const div = document.createElement("div");
  div.innerHTML = html;
  div.querySelectorAll("svg, style, script").forEach(n => n.remove());
  return (div.textContent || "").replace(/\s+\n/g, "\n").replace(/\n{3,}/g, "\n\n").trim();
}

function getDigestEntries() {
  const allItems = getAllLoadedItems();
  const byId = Object.create(null);
  allItems.forEach(it => { byId[it.id] = it; });

  const idSet = new Set();
  for (const [id, txt] of Object.entries(appState.notes || {})) {
    if (txt && txt.trim()) idSet.add(id);
  }
  for (const [id, arr] of Object.entries(appState.highlights || {})) {
    if (arr && arr.length) idSet.add(id);
  }
  for (const [id, v] of Object.entries(appState.bookmarks || {})) {
    if (v) idSet.add(id);
  }

  const qTerms = digestState.query.trim().toLowerCase().split(/\s+/).filter(Boolean);
  const entries = [];

  idSet.forEach(id => {
    const it = byId[id];
    const note = (appState.notes[id] || "").trim();
    const rawHls = appState.highlights[id] || [];
    const hls = digestState.color === "all" ? rawHls : rawHls.filter(h => h.color === digestState.color);
    const bm = !!appState.bookmarks[id];

    if (digestState.type === "notes" && !note) return;
    if (digestState.type === "highlights" && !hls.length) return;
    if (digestState.type === "bookmarks" && !bm) return;
    if (digestState.type === "all" && digestState.color !== "all" && !hls.length) return;

    const moduleName = it ? it.module : "Mock SOE / Other";
    const subtopic = it ? it.subtopic : "";
    const question = it ? it.question : `Saved item (${id})`;

    if (qTerms.length) {
      const hay = (
        id + " " + question + " " + moduleName + " " + subtopic + " " +
        note + " " + hls.map(h => h.text || "").join(" ")
      ).toLowerCase();
      if (!qTerms.every(term => hay.includes(term))) return;
    }

    entries.push({ id, item: it, module: moduleName, subtopic, question, note, hls, bm });
  });

  const modOrder = new Map((MANIFEST.modules || []).map((m, i) => [m, i]));
  entries.sort((a, b) => {
    const ma = modOrder.has(a.module) ? modOrder.get(a.module) : 999;
    const mb = modOrder.has(b.module) ? modOrder.get(b.module) : 999;
    if (ma !== mb) return ma - mb;
    return a.id.localeCompare(b.id);
  });
  return entries;
}

function renderDigest() {
  const listEl = document.getElementById("digestList");
  const statusEl = document.getElementById("digestStatus");
  if (!listEl) return;

  const allNoteCnt = Object.values(appState.notes || {}).filter(t => t && t.trim()).length;
  const allHlCnt = Object.values(appState.highlights || {}).filter(a => a && a.length).length;
  const allBmCnt = Object.values(appState.bookmarks || {}).filter(Boolean).length;
  const allIdSet = new Set([
    ...Object.entries(appState.notes || {}).filter(([, t]) => t && t.trim()).map(([k]) => k),
    ...Object.entries(appState.highlights || {}).filter(([, a]) => a && a.length).map(([k]) => k),
    ...Object.entries(appState.bookmarks || {}).filter(([, v]) => v).map(([k]) => k),
  ]);

  document.querySelectorAll("#digestTabs [data-dtype]").forEach(btn => {
    const k = btn.dataset.dtype;
    btn.classList.toggle("active", digestState.type === k);
    const labelMap = {
      all: `All (${allIdSet.size})`,
      notes: `Notes (${allNoteCnt})`,
      highlights: `Highlights (${allHlCnt})`,
      bookmarks: `Bookmarks (${allBmCnt})`,
    };
    btn.textContent = labelMap[k] || k;
  });

  document.querySelectorAll("#digestColors [data-dcolor]").forEach(btn => {
    btn.classList.toggle("active", digestState.color === btn.dataset.dcolor);
  });

  const entries = getDigestEntries();
  const loadedMods = LOADED_MODULES.size;
  const totalMods = MANIFEST.modules.length;
  const loadNote = loadedMods < totalMods ? ` · loading remaining cards (${loadedMods}/${totalMods})...` : "";
  if (statusEl) {
    statusEl.textContent = `Showing ${entries.length} saved item${entries.length === 1 ? "" : "s"}${loadNote}`;
  }

  if (!entries.length) {
    listEl.innerHTML = `<div class="panel-card" style="text-align:center; color:var(--text-muted);">No saved notes, highlights, or bookmarks match this filter yet. Add notes, highlight answers, or star questions to build your revision digest.</div>`;
    return;
  }

  const groups = new Map();
  entries.forEach(en => {
    if (!groups.has(en.module)) groups.set(en.module, []);
    groups.get(en.module).push(en);
  });

  const scopeLabels = { q: "Q", ans: "Ans", cq: "CQ" };
  let html = "";
  groups.forEach((items, modName) => {
    html += `<div class="digest-group"><div class="digest-group-hdr">${esc(modName)} (${items.length})</div>`;
    items.forEach(en => {
      const st = appState.progress[en.id] || "";
      const isEditing = digestState.editingId === en.id;
      html += `
        <div class="digest-item" data-did="${esc(en.id)}">
          <div class="digest-item-top">
            <div class="q-meta">
              <span class="q-id">${esc(en.id)}</span>
              ${en.subtopic ? `<span class="q-crumb">${esc(en.subtopic)}</span>` : ""}
              ${en.bm ? `<span class="badge b-yield">★ Bookmarked</span>` : ""}
              ${st === "mastered" ? `<span class="badge" style="background:var(--ok-bg); color:var(--ok-fg);">Mastered</span>` : ""}
              ${st === "revision" ? `<span class="badge" style="background:var(--warn-bg); color:var(--warn-fg);">Revision</span>` : ""}
            </div>
            <div class="digest-item-actions">
              ${en.item ? `<button type="button" class="mini-btn" data-dact="jump">Jump to Q ↗</button>` : ""}
              <button type="button" class="mini-btn" data-dact="edit-note">${en.note ? "Edit Note" : "+ Note"}</button>
            </div>
          </div>
          <div class="digest-item-q">${formatQuestion(en.question)}</div>
          ${isEditing ? `
            <div style="display:flex; flex-direction:column; gap:6px;">
              <textarea class="note-area digest-note-input" placeholder="Write personal viva note...">${esc(appState.notes[en.id] || "")}</textarea>
              <div style="display:flex; gap:6px;">
                <button type="button" class="btn btn-primary btn-compact" data-dact="save-note">Save Note</button>
                <button type="button" class="btn btn-compact" data-dact="cancel-note">Cancel</button>
              </div>
            </div>
          ` : (en.note ? `<div class="digest-note-box">${esc(en.note)}</div>` : "")}
          ${en.hls.length ? `
            <div class="digest-hl-chips">
              ${en.hls.map(h => `
                <div class="digest-hl-row">
                  <span class="digest-hl-swatch hl-${esc(h.color || 'yellow')}"></span>
                  <span class="digest-hl-scope">${scopeLabels[h.scope] || "Text"}</span>
                  <span>${esc(h.text || "")}</span>
                </div>
              `).join("")}
            </div>
          ` : ""}
        </div>
      `;
    });
    html += `</div>`;
  });

  listEl.innerHTML = html;
  listEl.querySelectorAll(".digest-item").forEach(card => {
    const id = card.dataset.did;
    card.querySelector('[data-dact="jump"]')?.addEventListener("click", () => jumpToQuestion(id));
    card.querySelector('[data-dact="edit-note"]')?.addEventListener("click", () => {
      digestState.editingId = digestState.editingId === id ? null : id;
      renderDigest();
    });
    card.querySelector('[data-dact="cancel-note"]')?.addEventListener("click", () => {
      digestState.editingId = null;
      renderDigest();
    });
    card.querySelector('[data-dact="save-note"]')?.addEventListener("click", () => {
      const val = card.querySelector(".digest-note-input")?.value || "";
      if (val.trim()) appState.notes[id] = val;
      else delete appState.notes[id];
      digestState.editingId = null;
      saveState();
      renderDigest();
      renderBank();
    });
  });
}

function openDigestModal() {
  document.getElementById("digestModal")?.classList.remove("hidden");
  syncBodyScrollLock();
  loadAllRemaining();
  renderDigest();
}

function closeDigestModal() {
  digestState.editingId = null;
  document.getElementById("digestModal")?.classList.add("hidden");
  syncBodyScrollLock();
}

function jumpToQuestion(itemId) {
  closeDigestModal();
  switchView("bank");
  let idx = filteredItems.findIndex(x => x.id === itemId);
  if (idx < 0) {
    resetAllFilters();
    idx = filteredItems.findIndex(x => x.id === itemId);
  }
  if (idx >= 0 && idx >= filters.limit) {
    filters.limit = idx + 20;
  }
  openDrawers.add(itemId);
  renderBank();
  const cardEl = [...document.querySelectorAll("#qList .q-card")].find(el => el.dataset.id === itemId);
  if (cardEl) {
    cardEl.scrollIntoView({ behavior: appState.settings.uiMotion !== false ? "smooth" : "auto", block: "center" });
    cardEl.classList.add("jump-flash");
    setTimeout(() => cardEl.classList.remove("jump-flash"), 1600);
  }
}

function printDigestCheatSheet() {
  const entries = getDigestEntries();
  if (!entries.length) { alert("No items in current digest filter to print."); return; }
  const area = document.getElementById("digestPrintArea");
  if (!area) return;

  const groups = new Map();
  entries.forEach(en => {
    if (!groups.has(en.module)) groups.set(en.module, []);
    groups.get(en.module).push(en);
  });

  const scopeLabels = { q: "Q", ans: "Ans", cq: "CQ" };
  let html = `<h2 style="margin:0 0 4px;">Physiology Viva Hub — Study Digest Cheat Sheet</h2>
    <div style="font-size:10pt; color:#5F6368; margin-bottom:12px;">${entries.length} item${entries.length === 1 ? "" : "s"} · Generated ${new Date().toLocaleDateString()}</div>`;

  groups.forEach((items, modName) => {
    html += `<h3 class="dp-group-title">${esc(modName)}</h3>`;
    items.forEach(en => {
      html += `<div class="dp-card">
        <div class="dp-meta"><b>${esc(en.id)}</b>${en.subtopic ? " · " + esc(en.subtopic) : ""}${en.bm ? " · ★ Bookmarked" : ""}</div>
        <div class="dp-q">${esc(en.question)}</div>
        ${en.note ? `<div class="dp-note"><b>Note:</b> ${esc(en.note)}</div>` : ""}
        ${en.hls.length ? `<ul class="dp-hl-list">${en.hls.map(h => `<li><b>[${scopeLabels[h.scope] || "HL"}]</b> <span class="dp-hl-chip dp-hl-${esc(h.color || "yellow")}">${esc(h.text || "")}</span></li>`).join("")}</ul>` : ""}
        ${digestState.includeAns && en.item?.answer_html ? `<div class="dp-ans">${en.item.answer_html}</div>` : ""}
      </div>`;
    });
  });

  area.innerHTML = html;
  document.body.classList.add("printing-digest");
  const cleanup = () => {
    document.body.classList.remove("printing-digest");
    area.innerHTML = "";
    window.removeEventListener("afterprint", cleanup);
  };
  window.addEventListener("afterprint", cleanup);
  setTimeout(() => window.__K82_PRINT__(document.title), 60);
  setTimeout(cleanup, 3000);
}

function exportDigestMarkdown() {
  const entries = getDigestEntries();
  if (!entries.length) { alert("No items in current digest filter to export."); return; }

  const groups = new Map();
  entries.forEach(en => {
    if (!groups.has(en.module)) groups.set(en.module, []);
    groups.get(en.module).push(en);
  });

  const lines = [
    "# Physiology Viva Hub — Study Digest",
    `_Exported ${new Date().toLocaleDateString()} · ${entries.length} item(s)_`,
    "",
  ];
  groups.forEach((items, modName) => {
    lines.push(`## ${modName}`, "");
    items.forEach(en => {
      lines.push(`### ${en.id}${en.bm ? " ★" : ""} — ${en.question}`);
      if (en.subtopic) lines.push(`_${en.subtopic}_`);
      if (en.note) lines.push("", `> **Note:** ${en.note.replace(/\n/g, "\n> ")}`);
      if (en.hls.length) {
        lines.push("", "**Highlights:**");
        en.hls.forEach(h => {
          lines.push(`- [${(h.color || "yellow").toUpperCase()}] ${h.text || ""}`);
        });
      }
      if (digestState.includeAns && en.item) {
        const plain = en.item.answer_html ? htmlToPlainText(en.item.answer_html) : (en.item.answer_points || []).join("\n- ");
        if (plain) lines.push("", "**Viva Answer:**", plain);
      }
      lines.push("");
    });
  });

  window.__K82_EXPORT_FILE__("physiology-study-digest.md", "text/markdown", lines.join("\n"));
}

// ============================================================================
// Wire Events & Boot
// ============================================================================
function switchView(view) {
  currentView = view;
  if (window.AndroidBridge?.onViewChanged) {
    try { window.AndroidBridge.onViewChanged(view); } catch (e) {}
  }
  document.querySelectorAll(".mode-tab, .mobile-nav-btn").forEach(t => {
    t.classList.toggle("active", t.dataset.view === currentView);
  });
  ["bank", "mock", "flash"].forEach(v => {
    const sec = document.getElementById("view-" + v);
    if (!sec) return;
    const active = v === currentView;
    sec.classList.toggle("hidden", !active);
    if (active) triggerAnim(sec, "view-animate");
  });
  hideHlToolbar();
  if (currentView === "mock") {
    loadSoeSets().then(sets => {
      if (!mockInitialized) {
        mockInitialized = true;
        if (sets && sets.length) renderSoeSet(sets[0]);
        else generateMockSoe("Paper I");
      } else {
        applyHighlightsInScope(document.getElementById("mockCardBody"));
      }
    });
  }
  if (currentView === "flash") rebuildFlashDeck({ keepSession: false });
}

document.querySelectorAll(".mode-tab, .mobile-nav-btn").forEach(tab => {
  tab.addEventListener("click", () => switchView(tab.dataset.view));
});

let searchTimer = null;
const searchInputEl = document.getElementById("searchInput");
const searchClearEl = document.getElementById("btnSearchClear");
function syncSearchClear() {
  if (searchClearEl && searchInputEl) {
    searchClearEl.classList.toggle("hidden", !searchInputEl.value.length);
  }
}
searchInputEl.addEventListener("input", e => {
  syncSearchClear();
  clearTimeout(searchTimer);
  searchTimer = setTimeout(() => {
    filters.query = e.target.value;
    filters.limit = 60;
    ensureNeededModulesLoaded();
    applyFilters();
  }, 150);
});
searchClearEl?.addEventListener("click", () => {
  searchInputEl.value = "";
  syncSearchClear();
  filters.query = "";
  filters.limit = 60;
  applyFilters();
  searchInputEl.focus();
});

document.getElementById("btnToggleAllAnswers")?.addEventListener("click", () => {
  const cards = document.querySelectorAll("#qList .q-card");
  let allOpen = true;
  cards.forEach(c => {
    if (c.querySelector(".q-drawer")?.classList.contains("hidden")) allOpen = false;
  });
  cards.forEach(c => {
    const id = c.dataset.id;
    const dr = c.querySelector(".q-drawer");
    if (!dr) return;
    if (allOpen) {
      dr.classList.add("hidden");
      openDrawers.delete(id);
      syncDrawerBtn(c, false);
    } else {
      dr.classList.remove("hidden");
      openDrawers.add(id);
      syncDrawerBtn(c, true);
    }
  });
  updateToggleAllBtn();
});

// Flashcard swipe left/right navigation on touch screens
(() => {
  const fbox = document.getElementById("flashBox");
  if (!fbox) return;
  let sx = 0, sy = 0;
  fbox.addEventListener("touchstart", e => {
    if (e.touches.length !== 1) return;
    sx = e.touches[0].clientX;
    sy = e.touches[0].clientY;
  }, { passive: true });
  fbox.addEventListener("touchend", e => {
    if (currentView !== "flash" || !flashState.deck.length || flashState.done || !e.changedTouches.length) return;
    if (penState.active && penState.subMode === "phrase" && (!penState.stylusOnly || lastPointerType === "pen")) return;
    const sel = window.getSelection();
    if (sel && !sel.isCollapsed && sel.toString().trim()) return;
    const dx = e.changedTouches[0].clientX - sx;
    const dy = e.changedTouches[0].clientY - sy;
    if (Math.abs(dx) > 55 && Math.abs(dx) > Math.abs(dy) * 1.4) {
      if (dx < 0) flashState.idx++;
      else flashState.idx--;
      flashState.revealed = false;
      renderFlashcard();
    }
  }, { passive: true });
})();

document.getElementById("btnFlashShuffle")?.addEventListener("click", () => {
  flashState.shuffle = !flashState.shuffle;
  rebuildFlashDeck({ keepSession: false });
});
document.getElementById("btnFlashRestart")?.addEventListener("click", () => {
  rebuildFlashDeck({ keepSession: false });
});

["selYield", "selStatus", "selSort"].forEach(id => {
  document.getElementById(id).addEventListener("change", () => {
    filters.minYield = Number(document.getElementById("selYield").value);
    filters.status = document.getElementById("selStatus").value;
    filters.sort = document.getElementById("selSort").value;
    filters.limit = 60;
    ensureNeededModulesLoaded();
    applyFilters();
  });
});

function resetAllFilters() {
  filters = { paper:"ALL", module:"ALL", subtopic:"ALL", tags:[], tagMode:"AND", examiners:[], examinerMode:"OR", sources:[], sourceMode:"OR", minYield:0, status:"ALL", sort:"yield", query:"", limit:60 };
  document.getElementById("searchInput").value = "";
  syncSearchClear();
  document.getElementById("selYield").value = "0";
  document.getElementById("selStatus").value = "ALL";
  document.getElementById("selSort").value = "yield";
  document.querySelectorAll(".paper-btn").forEach(x => x.classList.toggle("active", x.dataset.paper === "ALL"));
  syncTagChips();
  MULTI_SELECTS.msExaminer?.sync();
  MULTI_SELECTS.msSource?.sync();
  buildSidebar();
  applyFilters();
}
document.getElementById("btnResetFilters").addEventListener("click", resetAllFilters);
document.getElementById("btnResetFiltersMobile")?.addEventListener("click", resetAllFilters);
document.getElementById("btnMobileFilterToggle")?.addEventListener("click", () => {
  document.getElementById("filterBar")?.classList.toggle("filters-open");
});

document.getElementById("btnLoadMore").addEventListener("click", () => {
  filters.limit += 80;
  renderBank();
});

document.getElementById("btnSettings").addEventListener("click", () => {
  syncSettingsControls();
  document.getElementById("settingsModal").classList.remove("hidden");
  syncBodyScrollLock();
});
document.getElementById("btnSettingsClose").addEventListener("click", () => {
  document.getElementById("settingsModal").classList.add("hidden");
  syncBodyScrollLock();
});
document.getElementById("settingsModal").addEventListener("click", e => {
  if (e.target.id === "settingsModal") {
    document.getElementById("settingsModal").classList.add("hidden");
    syncBodyScrollLock();
  }
});

document.getElementById("btnDigest")?.addEventListener("click", openDigestModal);
document.getElementById("btnDigestClose")?.addEventListener("click", closeDigestModal);
document.getElementById("digestModal")?.addEventListener("click", e => {
  if (e.target.id === "digestModal") closeDigestModal();
});
document.querySelectorAll("#digestTabs [data-dtype]").forEach(btn => {
  btn.addEventListener("click", () => {
    digestState.type = btn.dataset.dtype;
    renderDigest();
  });
});
document.querySelectorAll("#digestColors [data-dcolor]").forEach(btn => {
  btn.addEventListener("click", () => {
    digestState.color = btn.dataset.dcolor;
    renderDigest();
  });
});
document.getElementById("digestSearch")?.addEventListener("input", e => {
  digestState.query = e.target.value;
  renderDigest();
});
document.getElementById("chkDigestIncludeAns")?.addEventListener("change", e => {
  digestState.includeAns = e.target.checked;
});
document.getElementById("btnDigestPrint")?.addEventListener("click", printDigestCheatSheet);
document.getElementById("btnDigestExportMd")?.addEventListener("click", exportDigestMarkdown);

document.getElementById("btnAbout").addEventListener("click", () => {
  document.getElementById("aboutModal").classList.remove("hidden");
  syncBodyScrollLock();
});
document.getElementById("btnAboutClose").addEventListener("click", () => {
  document.getElementById("aboutModal").classList.add("hidden");
  syncBodyScrollLock();
});
document.getElementById("aboutModal").addEventListener("click", e => {
  if (e.target.id === "aboutModal") {
    document.getElementById("aboutModal").classList.add("hidden");
    syncBodyScrollLock();
  }
});

function populateAboutStats() {
  const box = document.getElementById("aboutStats");
  if (!box || !MANIFEST) return;
  const stats = [
    [MANIFEST.total_entries || 0, "Total Questions"],
    [(MANIFEST.source_counts && MANIFEST.source_counts["Viva Hive"]) || 910, "Viva Hive Q&As"],
    [(MANIFEST.tag_counts && MANIFEST.tag_counts["Slide"]) || 0, "Slide-Backed"],
    [(MANIFEST.tag_counts && MANIFEST.tag_counts["Figure/Diagram"]) || 0, "Figure / Diagram"],
    [MANIFEST.modules ? MANIFEST.modules.length : 8, "DMC Cards"],
    [40, "Curated SOE Sets"],
  ];
  box.innerHTML = stats.map(([val, lbl]) =>
    `<div class="about-stat"><div class="about-stat-val">${esc(val)}</div><div class="about-stat-lbl">${esc(lbl)}</div></div>`
  ).join("");
}

document.getElementById("btnSidebarToggle").addEventListener("click", () => {
  if (document.getElementById("sidebar").classList.contains("open")) closeSidebar();
  else openSidebar();
});
document.getElementById("btnSidebarClose")?.addEventListener("click", closeSidebar);
document.getElementById("sidebarBackdrop")?.addEventListener("click", closeSidebar);

document.getElementById("btnPrint").addEventListener("click", () => window.__K82_PRINT__(document.title));

document.getElementById("btnExport").addEventListener("click", () => {
  window.__K82_EXPORT_FILE__("physiology-viva-progress.json", "application/json", JSON.stringify(appState, null, 2));
});
document.getElementById("btnImport").addEventListener("click", () => document.getElementById("importFile").click());
document.getElementById("importFile").addEventListener("change", e => {
  const f = e.target.files[0];
  if (!f) return;
  const r = new FileReader();
  r.onload = () => {
    try {
      const obj = JSON.parse(r.result);
      appState = {
        progress: obj.progress || {},
        bookmarks: obj.bookmarks || {},
        notes: obj.notes || {},
        highlights: obj.highlights || {},
        srs: obj.srs || {},
        settings: { ...DEFAULT_SETTINGS, ...(obj.settings || {}) },
      };
      applySettings();
      saveState();
      applyFilters();
      if (currentView === "mock") applyHighlightsInScope(document.getElementById("mockCardBody"));
      alert("Backup restored (progress, notes, highlights, SRS & settings).");
    } catch (err) { alert("Invalid backup JSON"); }
  };
  r.readAsText(f);
  e.target.value = "";
});

document.getElementById("btnGenMockP1").addEventListener("click", () => { mockInitialized = true; generateMockSoe("Paper I"); });
document.getElementById("btnGenMockP2").addEventListener("click", () => { mockInitialized = true; generateMockSoe("Paper II"); });
document.getElementById("btnLoadRealSet").addEventListener("click", () => {
  mockInitialized = true;
  loadSoeSets().then(sets => {
    const sid = document.getElementById("selRealSet").value;
    const found = (sets || []).find(s => s.id === sid);
    if (found) renderSoeSet(found);
  });
});
document.getElementById("btnTimerToggle").addEventListener("click", toggleTimer);
document.getElementById("btnTimerReset").addEventListener("click", resetTimer);

document.addEventListener("keydown", e => {
  if (e.key === "Escape") {
    closeAllMultiSelects();
    const dModal = document.getElementById("digestModal");
    if (dModal && !dModal.classList.contains("hidden")) {
      closeDigestModal();
      return;
    }
    const sModal = document.getElementById("settingsModal");
    if (sModal && !sModal.classList.contains("hidden")) {
      sModal.classList.add("hidden");
      syncBodyScrollLock();
      return;
    }
    const modal = document.getElementById("aboutModal");
    if (modal && !modal.classList.contains("hidden")) {
      modal.classList.add("hidden");
      syncBodyScrollLock();
      return;
    }
    if (document.getElementById("sidebar")?.classList.contains("open")) {
      closeSidebar();
      return;
    }
    if (penState.active) {
      setPenActive(false);
      return;
    }
    hideHlToolbar();
  }
  if (e.target.tagName === "INPUT" || e.target.tagName === "TEXTAREA" || e.target.tagName === "SELECT") return;
  if (e.key === "h" || e.key === "H") { setPenActive(!penState.active); return; }
  if (e.key === "d" || e.key === "D") {
    const dModal = document.getElementById("digestModal");
    if (dModal && !dModal.classList.contains("hidden")) closeDigestModal();
    else openDigestModal();
    return;
  }
  if (e.key === "/") { e.preventDefault(); document.getElementById("searchInput").focus(); }
  if (currentView === "flash" && flashState.deck.length && !flashState.done) {
    if (e.key === " ") { e.preventDefault(); flashState.revealed = !flashState.revealed; renderFlashcard(); }
    if (e.key === "j" || e.key === "ArrowRight") { flashState.idx++; flashState.revealed = false; renderFlashcard(); }
    if (e.key === "k" || e.key === "ArrowLeft") { flashState.idx--; flashState.revealed = false; renderFlashcard(); }
    if (e.key === "1") gradeFlashcard("again");
    if (e.key === "2") gradeFlashcard("hard");
    if (e.key === "3") gradeFlashcard("good");
    if (e.key === "4") gradeFlashcard("easy");
  }
});

// Boot: apply theme/font/animation settings, build controls/sidebar/highlighter, load Card 1 first, idle-preload rest
syncHeaderHeightVar();
initScrollUX();
buildSettingsUI();
applySettings();
initHighlighter();
buildControls();
buildSidebar();
populateAboutStats();
updateProgressUI();
loadModule(MANIFEST.modules[0]).then(() => {
  applyFilters();
  idlePreloadQueue();
});

window.switchView = switchView;
window.openSidebar = openSidebar;
window.closeSidebar = closeSidebar;
window.openDigestModal = openDigestModal;
window.closeDigestModal = closeDigestModal;
window.syncSettingsControls = syncSettingsControls;
window.syncBodyScrollLock = syncBodyScrollLock;
window.applySettings = applySettings;
window.setPenActive = setPenActive;
window.penState = penState;
Object.defineProperty(window, 'currentView', { get: () => currentView });
