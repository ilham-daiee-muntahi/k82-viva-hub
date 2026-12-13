/* Anatomy Viva Hub — Modular Data Boot */
const ANAT_MANIFEST = window.__ANAT_MANIFEST__;
const DATASET = { meta: ANAT_MANIFEST.meta, items: [] };
const K80_CARDS = { B1: [], B2: [] };
const __ANAT_LOADED_MODS__ = [];

window.__ANAT_REGISTER_MODULE__ = function(board, modName, items) {
  if (Array.isArray(items)) __ANAT_LOADED_MODS__.push(items);
};

window.__ANAT_REGISTER_K80__ = function(obj) {
  if (obj && typeof obj === "object") {
    K80_CARDS.B1 = obj.B1 || [];
    K80_CARDS.B2 = obj.B2 || [];
  }
};

function __anatInjectScript(src) {
  return new Promise((resolve, reject) => {
    const s = document.createElement("script");
    s.src = src;
    s.async = false;
    s.onload = () => resolve();
    s.onerror = (err) => reject(err);
    document.head.appendChild(s);
  });
}

const TAG_LIST = ["All", "Gross Anatomy", "Clinical", "Embryology", "Histology", "Cell Biology", "General Anatomy", "Figure", "Practical", "Viva Thread"];

const LS_KEY = "anatomy_unified_state_v1";
const LEGACY_KEYS = ["b1_anatomy_state_v1", "b2_anatomy_state_v1"];

const DEFAULT_ACCENT = typeof window.AndroidBridge !== "undefined" ? "material-you" : "cyan";
const THEME_PRESETS = [
  {
    id: "material-you", name: "Material You", dot: "#38bdf8",
    palette: { oceanTop: "#0e1419", oceanMid: "#090e12", oceanDeep: "#06090c", deep: "#003549", mid: "#004d67", rim: "#38bdf8", glowCore: "#c3e8ff", spot: "#cfe6f8", caustic: "#38bdf8" }
  },
  {
    id: "cyan", name: "Cyan Manta", dot: "#3281EA",
    palette: { oceanTop: "#041020", oceanMid: "#020914", oceanDeep: "#010409", deep: "#082442", mid: "#145594", rim: "#38bdf8", glowCore: "#7dd3fc", spot: "#bae6fd", caustic: "#3281EA" }
  },
  {
    id: "sapphire", name: "Sapphire", dot: "#3b82f6",
    palette: { oceanTop: "#040b1a", oceanMid: "#020712", oceanDeep: "#010308", deep: "#0c214a", mid: "#1d4ed8", rim: "#38bdf8", glowCore: "#93c5fd", spot: "#bfdbfe", caustic: "#3b82f6" }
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
  const savedRaw = localStorage.getItem(LS_KEY);
  if (savedRaw) {
    const saved = JSON.parse(savedRaw);
    if (saved && typeof saved === "object") {
      appState.progress = saved.progress || {};
      appState.bookmarks = saved.bookmarks || {};
      appState.notes = saved.notes || {};
      appState.highlights = saved.highlights || {};
      appState.srs = saved.srs || {};
      appState.settings = { ...DEFAULT_SETTINGS, ...(saved.settings || {}) };
    }
  } else {
    let migrated = false;
    for (const k of LEGACY_KEYS) {
      const oldRaw = localStorage.getItem(k);
      if (!oldRaw) continue;
      const old = JSON.parse(oldRaw);
      if (old && typeof old === "object") {
        Object.assign(appState.progress, old.progress || {});
        Object.assign(appState.bookmarks, old.bookmarks || {});
        Object.assign(appState.notes, old.notes || {});
        Object.assign(appState.highlights, old.highlights || {});
        Object.assign(appState.srs, old.srs || {});
        migrated = true;
      }
    }
    if (migrated) {
      localStorage.setItem(LS_KEY, JSON.stringify(appState));
    }
  }
} catch (e) {}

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
    if (currentView === "finder") renderCardFinder();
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
    if (n.nodeValue && n.nodeValue.length > 0) nodes.push(n);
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
  const range = document.createRange();
  range.selectNodeContents(container);
  range.setEnd(targetNode, targetOffset);
  return range.toString().length;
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
  let unit = targetEl && targetEl.closest("li, p, td, th");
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
    if (e.target.closest("#penBar, #hlToolbar, .gtk-headerbar, .sidebar, .modal-backdrop, .mobile-bottom-nav, button, a, input, textarea, select, summary")) return;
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

let filters = {
  board: "ALL",
  moduleBoard: "ALL",
  module: "ALL",
  subtopic: "ALL",
  tags: [],
  tagMode: "AND",
  sources: [],
  sourceMode: "OR",
  minYield: 0,
  cog: "ALL",
  marks: "ALL",
  status: "ALL",
  sort: "yield",
  query: "",
  limit: 60,
};

let currentView = "bank";
let mockBoard = "B1";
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
    "Gross Anatomy": "tag-gross", "Clinical": "tag-clinical",
    "Embryology": "tag-embryology", "Histology": "tag-histology",
    "Cell Biology": "tag-cell", "General Anatomy": "tag-general",
    "Figure": "tag-figure", "Practical": "tag-practical", "Viva Thread": "tag-thread"
  };
  return m[t] || "b-src";
}

function boardLabel(b) {
  return b === "B1" ? "Board I" : (b === "B2" ? "Board II" : "Board I & II");
}

function formatMarkBadge(raw) {
  const s = String(raw || "").trim();
  if (!s) return "";
  if (/^\d+(?:\.\d+)?$/.test(s) || /^[\d.+x×=\s-]+$/.test(s)) return `${s}m`;
  return s.replace(/^(\d+(?:\.\d+)?)(?=\s|\(|·)/, "$1m");
}

function updateProgressUI() {
  let b1Tot = 0, b1Mast = 0, b1Rev = 0, b1Bm = 0;
  let b2Tot = 0, b2Mast = 0, b2Rev = 0, b2Bm = 0;
  for (const it of DATASET.items) {
    const st = appState.progress[it.id];
    const bm = !!appState.bookmarks[it.id];
    if (it.board === "B1") {
      b1Tot++;
      if (st === "mastered") b1Mast++;
      else if (st === "revision") b1Rev++;
      if (bm) b1Bm++;
    } else {
      b2Tot++;
      if (st === "mastered") b2Mast++;
      else if (st === "revision") b2Rev++;
      if (bm) b2Bm++;
    }
  }

  let total, mastered, revision, bm, label;
  if (filters.board === "B1") {
    total = b1Tot; mastered = b1Mast; revision = b1Rev; bm = b1Bm; label = "Board I Mastery";
  } else if (filters.board === "B2") {
    total = b2Tot; mastered = b2Mast; revision = b2Rev; bm = b2Bm; label = "Board II Mastery";
  } else {
    total = b1Tot + b2Tot; mastered = b1Mast + b2Mast; revision = b1Rev + b2Rev; bm = b1Bm + b2Bm; label = "Overall Mastery";
  }

  const pct = total ? Math.round((mastered / total) * 100) : 0;
  const b1Pct = b1Tot ? Math.round((b1Mast / b1Tot) * 100) : 0;
  const b2Pct = b2Tot ? Math.round((b2Mast / b2Tot) * 100) : 0;

  document.getElementById("progLabel").textContent = label;
  document.getElementById("progText").textContent = `${mastered} / ${total} (${pct}%)`;
  document.getElementById("progFill").style.width = `${pct}%`;
  document.getElementById("revText").textContent = `${revision} revision`;
  document.getElementById("bmText").textContent = `${bm} bookmarked`;
  document.getElementById("b1ProgMini").textContent = `B1: ${b1Mast}/${b1Tot} (${b1Pct}%)`;
  document.getElementById("b2ProgMini").textContent = `B2: ${b2Mast}/${b2Tot} (${b2Pct}%)`;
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

function buildSidebar() {
  const tree = document.getElementById("moduleTree");
  const boardsToShow = filters.board === "ALL" ? ["B1", "B2"] : [filters.board];

  const modMaps = { B1: {}, B2: {} };
  for (const b of boardsToShow) {
    for (const m of DATASET.meta.boards[b].modules) modMaps[b][m] = {};
  }
  let visibleTotal = 0;
  for (const it of DATASET.items) {
    if (filters.board !== "ALL" && it.board !== filters.board) continue;
    visibleTotal++;
    if (!modMaps[it.board][it.module]) modMaps[it.board][it.module] = {};
    modMaps[it.board][it.module][it.subtopic] = (modMaps[it.board][it.module][it.subtopic] || 0) + 1;
  }

  const allLabel = filters.board === "ALL" ? "All Board I & II Topics" : `All ${boardLabel(filters.board)} Topics`;
  let html = `<button class="mod-btn ${filters.module === 'ALL' ? 'active' : ''}" data-board="${filters.board}" data-mod="ALL" data-sub="ALL">
    <span>${allLabel}</span><span class="count-pill">${visibleTotal}</span></button>`;

  for (const b of boardsToShow) {
    const bMeta = DATASET.meta.boards[b];
    if (filters.board === "ALL") {
      html += `<div class="board-group-hdr"><span>${bMeta.label}</span><span>${bMeta.total_entries}</span></div>`;
    }
    for (const m of bMeta.modules) {
      const subs = modMaps[b][m] || {};
      const mCount = Object.values(subs).reduce((a, c) => a + c, 0);
      const isModSelected = filters.module === m && filters.moduleBoard === b;
      const isModActive = isModSelected && filters.subtopic === "ALL";
      html += `<button class="mod-btn ${isModActive ? 'active' : ''}" data-board="${b}" data-mod="${esc(m)}" data-sub="ALL">
        <span>${esc(m)}</span><span class="count-pill">${mCount}</span></button>`;
      if (isModSelected) {
        html += `<div class="sub-list">`;
        for (const [sub, cnt] of Object.entries(subs).sort((a, c) => a[0].localeCompare(c[0], undefined, { numeric: true }))) {
          const isSubActive = filters.subtopic === sub;
          html += `<button class="sub-btn ${isSubActive ? 'active' : ''}" data-board="${b}" data-mod="${esc(m)}" data-sub="${esc(sub)}">
            <span>${esc(sub)}</span><span>${cnt}</span></button>`;
        }
        html += `</div>`;
      }
    }
  }
  tree.innerHTML = html;

  tree.querySelectorAll("button").forEach(btn => {
    btn.addEventListener("click", () => {
      filters.module = btn.dataset.mod;
      filters.moduleBoard = btn.dataset.mod === "ALL" ? "ALL" : btn.dataset.board;
      filters.subtopic = btn.dataset.sub;
      filters.limit = 60;
      buildSidebar();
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
  active += filters.tags.length;
  active += filters.sources.length;
  if (filters.minYield > 0) active++;
  if (filters.cog !== "ALL") active++;
  if (filters.marks !== "ALL") active++;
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
  applyFilters();
}

function renderActiveFilterPills() {
  const bar = document.getElementById("activeFilterPills");
  if (!bar) return;
  const pills = [];

  if (filters.tags.length >= 2) {
    pills.push(`<button type="button" class="af-mode-pill" data-toggle-mode="tagMode" title="Switch tag match logic">Tags: ${filters.tagMode}</button>`);
  }
  filters.tags.forEach(t => {
    pills.push(`<span class="af-pill"><span class="af-pill-lbl">Tag</span> ${esc(t)} <button type="button" class="af-pill-x" data-rm-kind="tag" data-rm-val="${esc(t)}" aria-label="Remove tag ${esc(t)}">×</button></span>`);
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
  if (filters.cog !== "ALL") {
    pills.push(`<span class="af-pill"><span class="af-pill-lbl">Cog</span> ${esc(filters.cog)} <button type="button" class="af-pill-x" data-rm-kind="cog" aria-label="Remove cognitive filter">×</button></span>`);
  }
  if (filters.marks !== "ALL") {
    pills.push(`<span class="af-pill"><span class="af-pill-lbl">Marks</span> ${esc(filters.marks)}m <button type="button" class="af-pill-x" data-rm-kind="marks" aria-label="Remove marks filter">×</button></span>`);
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
      if (kind === "tag") {
        filters.tags = filters.tags.filter(x => x !== val);
        syncTagChips();
      } else if (kind === "source") {
        filters.sources = filters.sources.filter(x => x !== val);
        MULTI_SELECTS.msSource?.sync();
      } else if (kind === "minYield") {
        filters.minYield = 0;
        document.getElementById("selYield").value = "0";
      } else if (kind === "cog") {
        filters.cog = "ALL";
        document.getElementById("selCog").value = "ALL";
      } else if (kind === "marks") {
        filters.marks = "ALL";
        document.getElementById("selMarks").value = "ALL";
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
      MULTI_SELECTS.msSource?.sync();
      applyFilters();
    });
  });
}

function populateSourceSelect() {
  const counts = filters.board === "ALL"
    ? DATASET.meta.source_counts
    : DATASET.meta.boards[filters.board].source_counts;
  filters.sources = filters.sources.filter(s => !!counts[s]);
  MULTI_SELECTS.msSource?.populate(
    Object.keys(counts).map(src => ({ value: src, label: src, count: counts[src] }))
  );
}

function populateRealCards() {
  const selCard = document.getElementById("selRealCard");
  selCard.innerHTML = "";
  const cards = K80_CARDS[mockBoard] || [];
  const prefix = mockBoard === "B1" ? "B1" : "B2";
  cards.forEach(c => {
    const opt = document.createElement("option");
    opt.value = c.card_no;
    opt.textContent = `${prefix} K-80 Card #${c.card_no} (P${c.oral_page}/P${c.practical_page})`;
    selCard.appendChild(opt);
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
      applyFilters();
    });
  });
  document.getElementById("btnTagMode")?.addEventListener("click", () => {
    filters.tagMode = filters.tagMode === "AND" ? "OR" : "AND";
    filters.limit = 60;
    syncTagChips();
    applyFilters();
  });

  initMultiSelect("msSource", {
    allLabel: () => {
      const counts = filters.board === "ALL"
        ? DATASET.meta.source_counts
        : DATASET.meta.boards[filters.board].source_counts;
      return filters.board === "ALL"
        ? `All ${Object.keys(counts).length} Sources (${DATASET.meta.total_pdf_count} PDFs)`
        : `All ${DATASET.meta.boards[filters.board].pdf_count} ${boardLabel(filters.board)} PDFs`;
    },
    pluralLabel: "Sources",
    getValues: () => filters.sources,
    getMode: () => filters.sourceMode,
    onChange: vals => {
      filters.sources = vals;
      filters.limit = 60;
      applyFilters();
    },
    onModeChange: mode => {
      filters.sourceMode = mode;
      filters.limit = 60;
      applyFilters();
    },
  });

  populateSourceSelect();
  populateRealCards();
}

function maxMarkNum(it) {
  let mx = 0;
  for (const m of it.marks) {
    if (m.includes("10")) mx = Math.max(mx, 10);
    else if (m.includes("7")) mx = Math.max(mx, 7);
    else if (m.includes("6")) mx = Math.max(mx, 6);
    else if (m.includes("5")) mx = Math.max(mx, 5);
  }
  return mx;
}

function applyFilters() {
  const qTerms = filters.query.trim().toLowerCase().split(/\s+/).filter(Boolean);

  filteredItems = DATASET.items.filter(it => {
    if (filters.board !== "ALL" && it.board !== filters.board) return false;
    if (filters.moduleBoard !== "ALL" && it.board !== filters.moduleBoard) return false;
    if (filters.module !== "ALL" && it.module !== filters.module) return false;
    if (filters.subtopic !== "ALL" && it.subtopic !== filters.subtopic) return false;
    if (filters.tags.length) {
      const ok = filters.tagMode === "AND"
        ? filters.tags.every(t => it.tags.includes(t))
        : filters.tags.some(t => it.tags.includes(t));
      if (!ok) return false;
    }
    if (filters.sources.length) {
      const ok = filters.sourceMode === "AND"
        ? filters.sources.every(s => it.sources.includes(s))
        : filters.sources.some(s => it.sources.includes(s));
      if (!ok) return false;
    }
    if (filters.minYield === 2 && it.freq_count < 2 && it.distinct_source_count < 2) return false;
    if (filters.minYield === 4 && it.freq_count < 4 && it.distinct_source_count < 3) return false;
    if (filters.cog !== "ALL" && !it.cognitive_levels.some(c => c.includes(filters.cog))) return false;
    if (filters.marks !== "ALL" && !it.marks.some(m => m.includes(filters.marks))) return false;

    const st = appState.progress[it.id] || "unseen";
    if (filters.status === "unseen" && st !== "unseen") return false;
    if (filters.status === "revision" && st !== "revision") return false;
    if (filters.status === "mastered" && st !== "mastered") return false;
    if (filters.status === "bookmarked" && !appState.bookmarks[it.id]) return false;
    if (filters.status === "highlighted" && !(appState.highlights[it.id] && appState.highlights[it.id].length)) return false;
    if (filters.status === "answered" && !(it.answer_points && it.answer_points.length)) return false;

    if (qTerms.length) {
      const hay = (
        it.board + " " + it.id + " " + it.question + " " + it.module + " " + it.subtopic + " " +
        it.tags.join(" ") + " " + it.sources.join(" ") + " " + it.card_refs.join(" ") + " " +
        it.variants.map(v => v.text).join(" ") + " " + it.cross_questions.join(" ") + " " +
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
    filteredItems.sort((a, b) => b.yield_score - a.yield_score || a.id.localeCompare(b.id));
  } else if (filters.sort === "sources") {
    filteredItems.sort((a, b) => b.distinct_source_count - a.distinct_source_count || b.freq_count - a.freq_count);
  } else if (filters.sort === "marks") {
    filteredItems.sort((a, b) => maxMarkNum(b) - maxMarkNum(a) || b.yield_score - a.yield_score);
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

  const scopeBoardLabel = boardLabel(filters.board);
  document.getElementById("resultsCount").textContent =
    `Showing ${slice.length} of ${filteredItems.length} deduplicated ${scopeBoardLabel} questions`;

  let scopeText;
  if (filters.module === "ALL") {
    const modCount = filters.board === "ALL"
      ? DATASET.meta.boards.B1.modules.length + DATASET.meta.boards.B2.modules.length
      : DATASET.meta.boards[filters.board].modules.length;
    scopeText = `${scopeBoardLabel} · All ${modCount} Modules`;
  } else {
    scopeText = `${boardLabel(filters.moduleBoard)} › ${filters.module}${filters.subtopic !== "ALL" ? " › " + filters.subtopic : ""}`;
  }
  document.getElementById("activeScopeNote").textContent = scopeText;

  if (!slice.length) {
    list.innerHTML = `<div class="panel-card" style="text-align:center; color:var(--text-muted);">No matching ${scopeBoardLabel} questions. Try clearing filters or search keywords.</div>`;
    document.getElementById("btnLoadMore").classList.add("hidden");
    updateToggleAllBtn();
    return;
  }

  list.innerHTML = slice.map(it => {
    const st = appState.progress[it.id] || "";
    const bm = !!appState.bookmarks[it.id];
    const hlCnt = (appState.highlights[it.id] || []).length;
    const hasNote = !!(appState.notes[it.id] && appState.notes[it.id].trim());
    const hasAns = !!(it.answer_points && it.answer_points.length);
    const hasDetails = it.variants.length || it.cross_questions.length || it.card_refs.length || hasAns || hasNote;
    const isDrawerOpen = openDrawers.has(it.id);
    const drawerLabelClosed = hasAns ? "Answer & Details" : (hasDetails ? `Details (${it.variants.length + it.cross_questions.length}) & Notes` : "+ Note");
    const drawerLabelOpen = hasAns ? "Hide Answer & Details" : (hasDetails ? "Hide Details & Notes" : "Hide Note");

    return `<article class="q-card ${st ? 'status-' + st : ''}" data-id="${it.id}">
      <div class="q-top">
        <div class="q-meta">
          <span class="badge ${it.board === 'B1' ? 'b-board1' : 'b-board2'}">${it.board === 'B1' ? 'Board I' : 'Board II'}</span>
          <span class="q-id">${it.id}</span>
          <span class="q-crumb">${esc(it.module)} › ${esc(it.subtopic)}</span>
          ${it.freq_count > 1 ? `<span class="badge b-yield">×${it.freq_count} Cards</span>` : ""}
          ${hasAns ? `<span class="badge" style="background:var(--ok-bg); color:var(--ok-fg);">Answer Included</span>` : ""}
          ${hlCnt ? `<span class="badge b-hl">${hlCnt} HL</span>` : ""}
          ${it.marks.map(m => `<span class="badge b-mark">${esc(formatMarkBadge(m))}</span>`).join("")}
          ${it.cognitive_levels.map(c => `<span class="badge b-cog">${esc(c)}</span>`).join("")}
          ${it.tags.map(t => `<span class="badge badge-clickable ${tagClass(t)} ${filters.tags.includes(t) ? 'badge-active' : ''}" data-filter-tag="${esc(t)}" title="Click to toggle tag filter">${esc(t)}</span>`).join("")}
        </div>
        <div class="q-meta">
          ${it.sources.map(s => `<span class="badge badge-clickable b-src ${filters.sources.includes(s) ? 'badge-active' : ''}" data-filter-source="${esc(s)}" title="Click to toggle source filter">${esc(s)}</span>`).join("")}
        </div>
      </div>
      <div class="q-text" data-hl-item="${esc(it.id)}" data-hl-scope="q">${formatQuestion(it.question)}</div>
      <div class="q-drawer ${isDrawerOpen ? '' : 'hidden'}">
        ${hasAns ? `<div class="drawer-sec"><h4>Structured Viva Answer</h4><ul class="ans-body-text" data-hl-item="${esc(it.id)}" data-hl-scope="ans">${it.answer_points.map(a => `<li>${esc(a)}</li>`).join("")}</ul>${it.refs && it.refs.length ? `<div style="margin-top:4px; font-size:11.5px; color:var(--text-muted);">Ref: ${esc(it.refs.join(" | "))}</div>` : ""}</div>` : ""}
        ${it.cross_questions.length ? `<div class="drawer-sec"><h4>Viva Thread Cross-Questions & Pearls</h4><ul data-hl-item="${esc(it.id)}" data-hl-scope="cq">${it.cross_questions.map(c => `<li>${esc(c)}</li>`).join("")}</ul></div>` : ""}
        ${it.variants.length ? `<div class="drawer-sec"><h4>Alternate Phrasings Merged (${it.variants.length})</h4><ul>${it.variants.map(v => `<li><b>[${esc(v.source)}]</b> ${esc(v.text)}</li>`).join("")}</ul></div>` : ""}
        ${it.card_refs.length ? `<div class="drawer-sec"><h4>K-80 Card Appearances (${it.card_refs.length})</h4><div>${esc(it.card_refs.join(", "))}</div></div>` : ""}
        <div class="drawer-sec">
          <h4>My Viva Notes</h4>
          <textarea class="note-area" placeholder="Write key points, attachments, nerve/artery summary, or mnemonic...">${esc(appState.notes[it.id] || "")}</textarea>
        </div>
      </div>
      <div class="q-actions">
        <div class="q-btns">
          <button class="mini-btn ${st === 'mastered' ? 'active-ok' : ''}" data-act="mastered">✓ Mastered</button>
          <button class="mini-btn ${st === 'revision' ? 'active-warn' : ''}" data-act="revision">↻ Revision</button>
          <button class="mini-btn ${bm ? 'active-star' : ''}" data-act="bookmark">${bm ? '★ Saved' : '☆ Save'}</button>
          <button class="mini-btn" data-act="drawer" data-label-closed="${esc(drawerLabelClosed)}" data-label-open="${esc(drawerLabelOpen)}">${esc(isDrawerOpen ? drawerLabelOpen : drawerLabelClosed)}</button>
        </div>
        ${it.tools.length ? `<span style="font-size:11.5px; color:var(--text-muted);">Tool: ${esc(it.tools.join(", "))}</span>` : ""}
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
// Mock Card Simulator (Authentic Board I & Board II 75-Mark Blueprints)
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

function pickRandom(arr, n = 1) {
  const copy = [...arr];
  const out = [];
  while (out.length < n && copy.length) {
    const idx = Math.floor(Math.random() * copy.length);
    out.push(copy.splice(idx, 1)[0]);
  }
  return out;
}

function renderRealCard(cardNo) {
  const cards = K80_CARDS[mockBoard] || [];
  const card = cards.find(c => c.card_no === Number(cardNo));
  if (!card) return;
  const bName = boardLabel(mockBoard);
  document.getElementById("mockSubtitle").textContent =
    `Official K-80 ${bName} Card #${card.card_no} (Oral p.${card.oral_page}, Practical p.${card.practical_page})`;
  let html = `<div class="panel-card"><h3 style="margin-top:0;">${bName} Oral Part (75 Marks)</h3>
    <div class="mock-table-wrap"><table class="mock-table"><thead><tr><th>Slot</th><th>Question</th><th>Tool</th><th>Cog</th><th>Marks</th></tr></thead><tbody>`;
  card.oral_items.forEach((it, idx) => {
    const qKey = it.item_id || `${mockBoard}-C${card.card_no}-O${idx + 1}`;
    const linked = it.item_id ? ITEM_BY_ID[it.item_id] : null;
    const ansHtml = linked && linked.answer_points && linked.answer_points.length
      ? `<details style="margin-top:5px;"><summary style="cursor:pointer; color:var(--accent); font-size:12px;">Reveal Answer &amp; Cross-Qs</summary><ul class="ans-body-text" style="margin:4px 0; padding-left:18px;" data-hl-item="${esc(qKey)}" data-hl-scope="ans">${linked.answer_points.map(a => `<li>${esc(a)}</li>`).join("")}</ul>${linked.cross_questions && linked.cross_questions.length ? `<ul style="margin:4px 0; padding-left:18px; font-size:12px;" data-hl-item="${esc(qKey)}" data-hl-scope="cq">${linked.cross_questions.map(c => `<li>${esc(c)}</li>`).join("")}</ul>` : ""}</details>`
      : "";
    html += `<tr><td><b>${esc(it.slot)}</b></td><td><div data-hl-item="${esc(qKey)}" data-hl-scope="q">${formatQuestion(it.question)}</div>${ansHtml}</td><td>${esc(it.tool)}</td><td>${esc(it.cognitive)}</td><td><b>${esc(it.marks)}</b></td></tr>`;
  });
  html += `</tbody></table></div></div><div class="panel-card"><h3 style="margin-top:0;">${bName} Practical Part (75 Marks)</h3>
    <div class="mock-table-wrap"><table class="mock-table"><thead><tr><th>Station / Task</th><th>Topic</th><th>Marks</th></tr></thead><tbody>
    <tr><td><b>OSPE</b></td><td>15 stations as per supplied OSPE format</td><td><b>15×2=30</b></td></tr>`;
  for (const it of card.practical_items) {
    html += `<tr><td><b>${esc(it.slot)}</b></td><td>${esc(it.question)}</td><td><b>${esc(it.marks)}</b></td></tr>`;
  }
  if (mockBoard === "B1") {
    html += `<tr><td><b>Histology Lab</b></td><td>Histology practical notebook assessment</td><td><b>5</b></td></tr></tbody></table></div></div>`;
  } else {
    html += `<tr><td><b>Integrated Teaching</b></td><td>Assignment on Integrated teaching</td><td><b>5</b></td></tr></tbody></table></div></div>`;
  }
  const mockBody = document.getElementById("mockCardBody");
  mockBody.innerHTML = html;
  applyHighlightsInScope(mockBody);
  triggerAnim(mockBody, "list-animate");
}

function generateMockCard() {
  const boardItems = DATASET.items.filter(x => x.board === mockBoard);
  const oral = boardItems.filter(x => x.exam_part === "Oral");
  const prac = boardItems.filter(x => x.exam_part === "Practical");
  const bName = boardLabel(mockBoard);
  const pdfCount = DATASET.meta.boards[mockBoard].pdf_count;

  let slots = [];
  let pracRows = [];

  const diss = pickRandom(prac.filter(x => x.subtopic.includes("Cadaver dissection")), 2);
  const surf = pickRandom(prac.filter(x => x.subtopic.includes("Living / surface")), 2);
  const rad = pickRandom(prac.filter(x => x.subtopic.includes("Radiology")), 2);
  const fig = pickRandom(prac.filter(x => x.subtopic.includes("Reading of special")), 1);

  if (mockBoard === "B1") {
    const basics = pickRandom(oral.filter(x => x.marks.some(m => m.includes("10")) || x.subtopic.includes("Heart") || x.subtopic.includes("Cerebrum") || x.subtopic.includes("Bones of head")), 3);
    const arteries = pickRandom(oral.filter(x => /artery|blood supply/i.test(x.question)), 1);
    const veins = pickRandom(oral.filter(x => /vein|venous/i.test(x.question)), 1);
    const lymphs = pickRandom(oral.filter(x => /lymph/i.test(x.question)), 1);
    const nerves = pickRandom(oral.filter(x => /nerve supply|cranial nerve/i.test(x.question)), 1);
    const eyeEar = pickRandom(oral.filter(x => /eyeball|cornea|retina|ear|tympanic|cochlea/i.test(x.question)), 1);
    const emb = pickRandom(oral.filter(x => x.tags.includes("Embryology")), 1);
    const clin = pickRandom(oral.filter(x => x.tags.includes("Clinical")), 1);
    const cell = pickRandom(oral.filter(x => x.module === "Cell Biology & Genetics"), 1);
    const hist = pickRandom(oral.filter(x => x.module === "General Histology" || x.module === "General Anatomy & General Embryology"), 1);

    slots = [
      ["Basic Anatomy (1/3)", basics[0], "10"],
      ["Basic Anatomy (2/3)", basics[1], "10"],
      ["Basic Anatomy (3/3)", basics[2], "10"],
      ["Artery Supply", arteries[0], "5"],
      ["Venous Drainage", veins[0], "5"],
      ["Lymphatic Drainage", lymphs[0], "5"],
      ["Nerve Supply", nerves[0], "5"],
      ["Eyeball / Ear", eyeEar[0], "5"],
      ["Systemic Embryology", emb[0], "6"],
      ["Clinical Anatomy", clin[0], "7"],
      ["Cell Biology & Genetics", cell[0], "7"],
      ["Histology / General Anatomy", hist[0], "7"],
    ];
    pracRows = [
      ["Dissection 1", diss[0], "7"], ["Dissection 2", diss[1], "6"],
      ["Surface Marking 1", surf[0], "6"], ["Surface Marking 2", surf[1], "4"],
      ["Radiology 1", rad[0], "5"], ["Radiology 2", rad[1], "5"],
      ["Special Figure", fig[0], "7"],
    ];
  } else {
    const basicAbd = pickRandom(oral.filter(x => x.module === "Abdomen & Pelvis" && (x.marks.some(m => m.includes("10")) || /hold viscus|gross features|anatomical position/i.test(x.question))), 1);
    const basicSup = pickRandom(oral.filter(x => x.module === "Superior Extremity" && (x.marks.some(m => m.includes("10")) || /skeleton|ribbon|joint|gross features/i.test(x.question))), 1);
    const basicInf = pickRandom(oral.filter(x => x.module === "Inferior Extremity" && (x.marks.some(m => m.includes("10")) || /skeleton|ribbon|joint|gross features/i.test(x.question))), 1);
    const arteries = pickRandom(oral.filter(x => /artery|arterial|blood supply/i.test(x.question)), 1);
    const veins = pickRandom(oral.filter(x => /vein|venous|porto-caval|portocaval/i.test(x.question)), 1);
    const lymphs = pickRandom(oral.filter(x => /lymph/i.test(x.question)), 1);
    const nerves = pickRandom(oral.filter(x => /nerve|plexus|dermatome/i.test(x.question)), 1);
    const sysEmb = pickRandom(oral.filter(x => x.module === "Systemic & General Embryology" && !x.subtopic.startsWith("1.")), 1);
    const clin = pickRandom(oral.filter(x => x.tags.includes("Clinical")), 1);
    const genEmb = pickRandom(oral.filter(x => x.module === "Systemic & General Embryology" && x.subtopic.startsWith("1.")), 1);
    const genAnat = pickRandom(oral.filter(x => x.tags.includes("General Anatomy")), 2);
    const hist = pickRandom(oral.filter(x => x.module === "Systemic Histology"), 2);
    const slide = pickRandom(prac.filter(x => x.subtopic.includes("Histology lab slides")), 1);

    slots = [
      ["Basic Anatomy — Abdomen & Pelvis", basicAbd[0], "10"],
      ["Basic Anatomy — Superior Extremity", basicSup[0], "10"],
      ["Basic Anatomy — Inferior Extremity", basicInf[0], "10"],
      ["Artery Supply", arteries[0], "5"],
      ["Venous Drainage", veins[0], "5"],
      ["Lymphatic Drainage", lymphs[0], "5"],
      ["Nerve Supply", nerves[0], "5"],
      ["Systemic Embryology", sysEmb[0], "7"],
      ["Clinical Anatomy", clin[0], "7"],
      ["General Embryology", genEmb[0], "7"],
      ["General Anatomy (Musculoskeletal 1)", genAnat[0], "5"],
      ["General Anatomy (Musculoskeletal 2)", genAnat[1], "6"],
      ["Systemic / General Histology (1)", hist[0], "6"],
      ["Systemic / General Histology (2)", hist[1], "7"],
    ];
    pracRows = [
      ["Dissection 1", diss[0], "7"], ["Dissection 2", diss[1], "6"],
      ["Surface Marking 1", surf[0], "6"], ["Surface Marking 2", surf[1], "4"],
      ["Radiology 1", rad[0], "5"], ["Radiology 2", rad[1], "5"],
      ["Special Figure", fig[0], "7"], ["Histology Slide", slide[0], "5"],
    ];
  }

  document.getElementById("mockSubtitle").textContent =
    `Randomized 75-Mark ${bName} Viva Card drawn across all ${pdfCount} integrated PDFs (click any row's Reveal button for answers/cross-questions).`;

  let html = `<div class="panel-card"><h3 style="margin-top:0;">Simulated ${bName} Oral Part (75 Marks)</h3>
    <div class="mock-table-wrap"><table class="mock-table"><thead><tr><th>Slot</th><th>Question</th><th>Sources</th><th>Marks</th></tr></thead><tbody>`;
  for (const [sname, it, mk] of slots) {
    if (!it) continue;
    html += `<tr>
      <td><b>${esc(sname)}</b></td>
      <td><div data-hl-item="${esc(it.id)}" data-hl-scope="q">${formatQuestion(it.question)}</div>
        ${(it.answer_points && it.answer_points.length) || it.cross_questions.length || it.variants.length ? `<details style="margin-top:5px;"><summary style="cursor:pointer; color:var(--accent); font-size:12px;">Reveal Answer, Hints & Cross-Qs</summary>
        ${(it.answer_points && it.answer_points.length) ? `<ul class="ans-body-text" style="margin:4px 0; padding-left:18px;" data-hl-item="${esc(it.id)}" data-hl-scope="ans">${it.answer_points.map(a=>`<li><b>[Ans]</b> ${esc(a)}</li>`).join("")}</ul>` : ""}
        ${it.cross_questions.length ? `<ul style="margin:4px 0; padding-left:18px; font-size:12px;" data-hl-item="${esc(it.id)}" data-hl-scope="cq">${it.cross_questions.map(c=>`<li>${esc(c)}</li>`).join("")}</ul>` : ""}
        ${it.variants.length ? `<ul style="margin:4px 0; padding-left:18px; font-size:12px;">${it.variants.map(v=>`<li>[${esc(v.source)}] ${esc(v.text)}</li>`).join("")}</ul>` : ""}</details>` : ""}
      </td>
      <td>${it.sources.map(s=>`<span class="badge b-src">${esc(s)}</span>`).join(" ")}</td>
      <td><b>${mk}</b></td>
    </tr>`;
  }
  html += `</tbody></table></div></div><div class="panel-card"><h3 style="margin-top:0;">Simulated ${bName} Practical Part</h3>
    <div class="mock-table-wrap"><table class="mock-table"><thead><tr><th>Modality</th><th>Task</th><th>Marks</th></tr></thead><tbody>
    <tr><td><b>OSPE</b></td><td>15 OSPE Stations</td><td><b>30</b></td></tr>`;
  pracRows.forEach(([lbl, it, mk]) => {
    if (it) html += `<tr><td><b>${esc(lbl)}</b></td><td>${formatQuestion(it.question)}</td><td><b>${mk}</b></td></tr>`;
  });
  html += `</tbody></table></div></div>`;
  const mockBody = document.getElementById("mockCardBody");
  mockBody.innerHTML = html;
  applyHighlightsInScope(mockBody);
  triggerAnim(mockBody, "list-animate");
}

function setMockBoard(b) {
  mockBoard = b;
  document.querySelectorAll(".mock-board-tab").forEach(t => t.classList.toggle("active", t.dataset.mboard === b));
  populateRealCards();
  if (mockInitialized || currentView === "mock") {
    mockInitialized = true;
    generateMockCard();
  }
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
        <span class="badge ${it.board === 'B1' ? 'b-board1' : 'b-board2'}">${it.board === 'B1' ? 'Board I' : 'Board II'}</span>
        <span class="q-id">${it.id}</span>
        <span class="q-crumb">${esc(it.module)} › ${esc(it.subtopic)}</span>
        <span class="badge ${srsInfo.cls}">${esc(srsInfo.label)}</span>
        ${it.freq_count > 1 ? `<span class="badge b-yield">×${it.freq_count}</span>` : ""}
        ${it.tags.map(t => `<span class="badge ${tagClass(t)}">${esc(t)}</span>`).join("")}
      </div>
      <div class="flash-q ${flashState.revealed ? '' : 'tap-reveal'}" data-hl-item="${esc(it.id)}" data-hl-scope="q">${formatQuestion(it.question)}</div>
      ${flashState.revealed ? `<div class="flash-reveal">
        <div><b>Sources:</b> ${esc(it.sources.join(", "))} ${it.marks.length ? "· Marks: " + esc(it.marks.join(", ")) : ""}</div>
        ${it.answer_points && it.answer_points.length ? `<div style="margin-top:6px;"><b>Structured Viva Answer:</b><ul class="ans-body-text" data-hl-item="${esc(it.id)}" data-hl-scope="ans">${it.answer_points.map(a=>`<li>${esc(a)}</li>`).join("")}</ul></div>` : ""}
        ${it.cross_questions.length ? `<div style="margin-top:6px;"><b>Cross-Questions / Pearls:</b><ul data-hl-item="${esc(it.id)}" data-hl-scope="cq">${it.cross_questions.map(c=>`<li>${esc(c)}</li>`).join("")}</ul></div>` : ""}
        ${it.variants.length ? `<div style="margin-top:6px;"><b>Variants:</b><ul>${it.variants.map(v=>`<li>[${esc(v.source)}] ${esc(v.text)}</li>`).join("")}</ul></div>` : ""}
        ${appState.notes[it.id] ? `<div style="margin-top:6px;"><b>Your Note:</b> ${esc(appState.notes[it.id])}</div>` : ""}
      </div>` : `<button class="btn btn-primary" id="btnFlashReveal">Reveal Answer / Hints / Notes (Space)</button><div class="flash-swipe-hint">Tip: Tap question to reveal · Swipe left/right for Next/Prev</div>`}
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
function getDigestEntries() {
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
    const it = ITEM_BY_ID[id] || null;
    const note = (appState.notes[id] || "").trim();
    const rawHls = appState.highlights[id] || [];
    const hls = digestState.color === "all" ? rawHls : rawHls.filter(h => h.color === digestState.color);
    const bm = !!appState.bookmarks[id];

    if (digestState.type === "notes" && !note) return;
    if (digestState.type === "highlights" && !hls.length) return;
    if (digestState.type === "bookmarks" && !bm) return;
    if (digestState.type === "all" && digestState.color !== "all" && !hls.length) return;

    const boardPrefix = it ? boardLabel(it.board) : "Mock / Other";
    const moduleName = it ? `${boardPrefix} — ${it.module}` : "Mock Cards / Other";
    const subtopic = it ? it.subtopic : "";
    const question = it ? it.question : `Saved item (${id})`;

    if (qTerms.length) {
      const hay = (
        id + " " + question + " " + moduleName + " " + subtopic + " " +
        note + " " + hls.map(h => h.text || "").join(" ")
      ).toLowerCase();
      if (!qTerms.every(term => hay.includes(term))) return;
    }

    entries.push({ id, item: it, board: it?.board || "ZZ", module: moduleName, subtopic, question, note, hls, bm });
  });

  entries.sort((a, b) => {
    if (a.board !== b.board) return a.board.localeCompare(b.board);
    if (a.module !== b.module) return a.module.localeCompare(b.module);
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
  if (statusEl) {
    statusEl.textContent = `Showing ${entries.length} saved item${entries.length === 1 ? "" : "s"}`;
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
    const targetItem = ITEM_BY_ID[itemId];
    if (targetItem && filters.board !== "ALL" && targetItem.board !== filters.board) {
      filters.board = "ALL";
      document.querySelectorAll(".board-btn").forEach(x => x.classList.toggle("active", x.dataset.board === "ALL"));
      populateSourceSelect();
      updateProgressUI();
    }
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
  let html = `<h2 style="margin:0 0 4px;">Anatomy Viva Hub — Study Digest Cheat Sheet</h2>
    <div style="font-size:10pt; color:#5F6368; margin-bottom:12px;">${entries.length} item${entries.length === 1 ? "" : "s"} · Generated ${new Date().toLocaleDateString()}</div>`;

  groups.forEach((items, modName) => {
    html += `<h3 class="dp-group-title">${esc(modName)}</h3>`;
    items.forEach(en => {
      const ansPts = en.item?.answer_points || [];
      html += `<div class="dp-card">
        <div class="dp-meta"><b>${esc(en.id)}</b>${en.subtopic ? " · " + esc(en.subtopic) : ""}${en.bm ? " · ★ Bookmarked" : ""}</div>
        <div class="dp-q">${esc(en.question)}</div>
        ${en.note ? `<div class="dp-note"><b>Note:</b> ${esc(en.note)}</div>` : ""}
        ${en.hls.length ? `<ul class="dp-hl-list">${en.hls.map(h => `<li><b>[${scopeLabels[h.scope] || "HL"}]</b> <span class="dp-hl-chip dp-hl-${esc(h.color || "yellow")}">${esc(h.text || "")}</span></li>`).join("")}</ul>` : ""}
        ${digestState.includeAns && ansPts.length ? `<div class="dp-ans"><ul>${ansPts.map(a => `<li>${esc(a)}</li>`).join("")}</ul></div>` : ""}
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
    "# Anatomy Viva Hub — Study Digest",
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
      if (digestState.includeAns && en.item?.answer_points?.length) {
        lines.push("", "**Viva Answer:**");
        en.item.answer_points.forEach(pt => lines.push(`- ${pt}`));
      }
      lines.push("");
    });
  });

  window.__K82_EXPORT_FILE__("anatomy-study-digest.md", "text/markdown", lines.join("\n"));
}

// ============================================================================
// Wire Events & Init
// ============================================================================
document.querySelectorAll(".board-btn").forEach(btn => {
  btn.addEventListener("click", () => {
    const b = btn.dataset.board;
    filters.board = b;
    filters.moduleBoard = "ALL";
    filters.module = "ALL";
    filters.subtopic = "ALL";
    filters.limit = 60;
    document.querySelectorAll(".board-btn").forEach(x => x.classList.toggle("active", x.dataset.board === b));
    if (b === "B1" || b === "B2") {
      setMockBoard(b);
    }
    populateSourceSelect();
    buildSidebar();
    updateProgressUI();
    applyFilters();
    triggerAnim(document.getElementById("qList"), "list-animate");
  });
});

document.querySelectorAll("#mockBoardTabs .mock-board-tab").forEach(tab => {
  tab.addEventListener("click", () => setMockBoard(tab.dataset.mboard));
});

function switchView(view) {
  currentView = view;
  if (window.AndroidBridge?.onViewChanged) {
    try { window.AndroidBridge.onViewChanged(view); } catch (e) {}
  }
  document.querySelectorAll(".mode-tab, .mobile-nav-btn").forEach(t => {
    t.classList.toggle("active", t.dataset.view === currentView);
  });
  ["bank", "mock", "flash", "finder"].forEach(v => {
    const sec = document.getElementById("view-" + v);
    if (!sec) return;
    const active = v === currentView;
    sec.classList.toggle("hidden", !active);
    if (active) triggerAnim(sec, "view-animate");
  });
  hideHlToolbar();
  if (currentView === "mock") {
    if (!mockInitialized) { mockInitialized = true; generateMockCard(); }
    else applyHighlightsInScope(document.getElementById("mockCardBody"));
  }
  if (currentView === "flash") rebuildFlashDeck({ keepSession: false });
  if (currentView === "finder") renderCardFinder();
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

["selYield", "selCog", "selMarks", "selStatus", "selSort"].forEach(id => {
  document.getElementById(id).addEventListener("change", () => {
    filters.minYield = Number(document.getElementById("selYield").value);
    filters.cog = document.getElementById("selCog").value;
    filters.marks = document.getElementById("selMarks").value;
    filters.status = document.getElementById("selStatus").value;
    filters.sort = document.getElementById("selSort").value;
    filters.limit = 60;
    applyFilters();
  });
});

function resetAllFilters() {
  const curBoard = filters.board;
  filters = { board: curBoard, moduleBoard: "ALL", module: "ALL", subtopic: "ALL", tags: [], tagMode: "AND", sources: [], sourceMode: "OR", minYield: 0, cog: "ALL", marks: "ALL", status: "ALL", sort: "yield", query: "", limit: 60 };
  document.getElementById("searchInput").value = "";
  syncSearchClear();
  document.getElementById("selYield").value = "0";
  document.getElementById("selCog").value = "ALL";
  document.getElementById("selMarks").value = "ALL";
  document.getElementById("selStatus").value = "ALL";
  document.getElementById("selSort").value = "yield";
  syncTagChips();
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

document.getElementById("btnSidebarToggle").addEventListener("click", () => {
  if (document.getElementById("sidebar").classList.contains("open")) closeSidebar();
  else openSidebar();
});
document.getElementById("btnSidebarClose")?.addEventListener("click", closeSidebar);
document.getElementById("sidebarBackdrop")?.addEventListener("click", closeSidebar);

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

document.getElementById("btnPrint").addEventListener("click", () => window.__K82_PRINT__(document.title));

document.getElementById("btnExport").addEventListener("click", () => {
  window.__K82_EXPORT_FILE__("anatomy-unified-progress.json", "application/json", JSON.stringify(appState, null, 2));
});
document.getElementById("btnImport").addEventListener("click", () => document.getElementById("importFile").click());
document.getElementById("importFile").addEventListener("change", e => {
  const f = e.target.files[0];
  if (!f) return;
  const r = new FileReader();
  r.onload = () => {
    try {
      const obj = JSON.parse(r.result);
      Object.assign(appState.progress, obj.progress || {});
      Object.assign(appState.bookmarks, obj.bookmarks || {});
      Object.assign(appState.notes, obj.notes || {});
      if (obj.highlights && typeof obj.highlights === "object") {
        Object.assign(appState.highlights, obj.highlights);
      }
      if (obj.srs && typeof obj.srs === "object") {
        Object.assign(appState.srs, obj.srs);
      }
      if (obj.settings && typeof obj.settings === "object") {
        appState.settings = { ...DEFAULT_SETTINGS, ...obj.settings };
        applySettings();
      }
      saveState();
      applyFilters();
      if (currentView === "mock") applyHighlightsInScope(document.getElementById("mockCardBody"));
      if (currentView === "finder") renderCardFinder();
      alert("Backup merged & restored (progress, notes, highlights, SRS & settings).");
    } catch (err) { alert("Invalid backup JSON"); }
  };
  r.readAsText(f);
  e.target.value = "";
});

document.getElementById("btnGenMock").addEventListener("click", () => { mockInitialized = true; generateMockCard(); });
document.getElementById("btnLoadRealCard").addEventListener("click", () => { mockInitialized = true; renderRealCard(document.getElementById("selRealCard").value); });
document.getElementById("btnTimerToggle").addEventListener("click", toggleTimer);
document.getElementById("btnTimerReset").addEventListener("click", resetTimer);

document.addEventListener("keydown", e => {
  if (e.key === "Escape") closeAllMultiSelects();
  const digestModal = document.getElementById("digestModal");
  if (digestModal && !digestModal.classList.contains("hidden")) {
    if (e.key === "Escape") { e.preventDefault(); closeDigestModal(); }
    return;
  }
  const settingsModal = document.getElementById("settingsModal");
  if (settingsModal && !settingsModal.classList.contains("hidden")) {
    if (e.key === "Escape") { e.preventDefault(); settingsModal.classList.add("hidden"); syncBodyScrollLock(); }
    return;
  }
  const aboutModal = document.getElementById("aboutModal");
  if (aboutModal && !aboutModal.classList.contains("hidden")) {
    if (e.key === "Escape") { e.preventDefault(); closeAboutModal(); }
    return;
  }
  if (e.key === "Escape") {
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
  if (e.key === "d" || e.key === "D") { openDigestModal(); return; }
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


/* ==================== ORAL VIVA CARD FINDER ==================== */
const ITEM_BY_ID = Object.create(null);
function __buildAnatomyItemIndex() {
  for (const it of DATASET.items) ITEM_BY_ID[it.id] = it;
}

function cfNorm(str) {
  return String(str || "")
    .toLowerCase()
    .replace(/[’'`]/g, "")
    .replace(/\bmac\s*burney\w*/g, "mcburney")
    .replace(/\bmc[\s-]*burney\w*/g, "mcburney")
    .replace(/\banterosuperior\b/g, "anterior superior")
    .replace(/\boesophagus\b/g, "esophagus")
    .replace(/\bblader\b/g, "bladder")
    .replace(/\bartey\b/g, "artery")
    .replace(/\bprotuberanec\b/g, "protuberance")
    .replace(/\b(arteria|pulsation|pulse)\b/g, " ")
    .replace(/[^a-z0-9]+/g, " ")
    .replace(/\b(the|of|in|on|at|a|an|for|site|and|with)\b/g, " ")
    .replace(/\s+/g, " ")
    .trim();
}

function cfLevenshtein1(a, b) {
  if (a === b) return true;
  const la = a.length, lb = b.length;
  if (Math.abs(la - lb) > 1) return false;
  let i = 0, j = 0, diffs = 0;
  while (i < la && j < lb) {
    if (a[i] === b[j]) { i++; j++; }
    else {
      diffs++;
      if (diffs > 1) return false;
      if (la > lb) i++;
      else if (lb > la) j++;
      else { i++; j++; }
    }
  }
  return diffs + (la - i) + (lb - j) <= 1;
}

function cfMatchesText(rawTarget, rawQuery) {
  const q = cfNorm(rawQuery);
  if (!q) return true;
  const t = cfNorm(rawTarget);
  if (!t) return false;
  if (t.includes(q)) return true;
  const qToks = q.split(" ").filter(Boolean);
  const tToks = t.split(" ").filter(Boolean);
  return qToks.every(qt =>
    t.includes(qt) ||
    (qt.length >= 4 && tToks.some(tt => tt.startsWith(qt) || (qt.length >= 5 && cfLevenshtein1(qt, tt))))
  );
}

function cfHighlight(text, queries) {
  const raw = String(text || "");
  if (!raw) return `<span style="color:var(--text-muted); font-style:italic;">—</span>`;
  const terms = [];
  for (const q of queries) {
    const cleaned = String(q || "").toLowerCase().replace(/[^a-z0-9]+/g, " ").trim();
    if (!cleaned) continue;
    for (const w of cleaned.split(/\s+/)) {
      if (w.length >= 2 && !["the","of","in","on","at","and","with"].includes(w)) terms.push(w);
    }
  }
  if (!terms.length) return esc(raw);
  const uniq = [...new Set(terms)].sort((a, b) => b.length - a.length);
  const escaped = uniq.map(w => w.replace(/[.*+?^${}()|[\]\\]/g, "\\$&"));
  const re = new RegExp("(" + escaped.join("|") + ")", "gi");
  return esc(raw).replace(re, '<mark class="cf-hl">$1</mark>');
}

// Build flat indexed card list (all 170 cards)
const ALL_CARDS_INDEX = [];
function __buildAnatomyCardsIndex() {
  for (const board of ["B1", "B2"]) {
    for (const c of (K80_CARDS[board] || [])) {
      const p = c.practical || {};
      ALL_CARDS_INDEX.push({
        key: `${board}-C${c.card_no}`,
        board,
        card_no: c.card_no,
        oral_page: c.oral_page,
        practical_page: c.practical_page,
        oral_items: c.oral_items || [],
        practical_items: c.practical_items || [],
        dissection: p.dissection || "",
        drawing: p.drawing || "",
        pointing: p.pointing || "",
        xray: p.xray || "",
        ct_mri: p.ct_mri || "",
        figure: p.figure || "",
      });
    }
  }
}

const cfState = {
  board: "ALL",
  dissection: "",
  surface: "",
  extra: "",
  selectedKey: null,
  multiMode: "cards", // "cards" | "combined"
  expandAll: false,
};
const cfOpenDrawers = new Set();
const cfClosedDrawers = new Set();

function cfBoardCards() {
  return cfState.board === "ALL" ? ALL_CARDS_INDEX : ALL_CARDS_INDEX.filter(c => c.board === cfState.board);
}

function cfCardMatchesExtra(card, q) {
  const trimmed = String(q || "").trim();
  if (!trimmed) return true;
  // Direct card number check: "26", "C26", "B2 C26", "Card 26"
  const m = trimmed.match(/^(?:(b1|b2|board\s*1|board\s*2)\s*)?(?:card\s*#?|c)?(\d{1,3})$/i);
  if (m) {
    const reqNum = Number(m[2]);
    if (card.card_no !== reqNum) return false;
    if (m[1]) {
      const wantB = /2/.test(m[1]) ? "B2" : "B1";
      return card.board === wantB;
    }
    return true;
  }
  return (
    cfMatchesText(card.drawing, trimmed) ||
    cfMatchesText(card.pointing, trimmed) ||
    cfMatchesText(card.xray, trimmed) ||
    cfMatchesText(card.ct_mri, trimmed) ||
    cfMatchesText(card.figure, trimmed) ||
    cfMatchesText(card.dissection, trimmed)
  );
}

function cfGetMatches() {
  const pool = cfBoardCards();
  const qD = cfState.dissection.trim();
  const qS = cfState.surface.trim();
  const qE = cfState.extra.trim();
  return pool.filter(c => {
    if (qD && !cfMatchesText(c.dissection, qD)) return false;
    if (qS && !(cfMatchesText(c.drawing, qS) || cfMatchesText(c.pointing, qS))) return false;
    if (qE && !cfCardMatchesExtra(c, qE)) return false;
    return true;
  });
}

function cfBuildCanonicalSuggestions(cards, kind) {
  // kind: "dissection" | "surface" | "extra"
  const map = new Map();
  function add(rawLabel, tag, cardKey) {
    const lbl = String(rawLabel || "").trim();
    if (!lbl || lbl === "FU") return;
    const normKey = cfNorm(lbl) + (kind === "extra" ? "|" + tag : "");
    if (!normKey) return;
    if (!map.has(normKey)) {
      map.set(normKey, { label: lbl, tag, tags: new Set([tag]), cards: new Set([cardKey]) });
    } else {
      const rec = map.get(normKey);
      rec.cards.add(cardKey);
      rec.tags.add(tag);
      // Prefer cleaner/longer display label without trailing period
      const cleanNew = lbl.replace(/\.$/, "");
      const cleanOld = rec.label.replace(/\.$/, "");
      if (cleanNew.length > cleanOld.length && cleanNew.length <= 42) rec.label = cleanNew;
    }
  }
  for (const c of cards) {
    if (kind === "dissection") {
      add(c.dissection, "Dissection", c.key);
    } else if (kind === "surface") {
      add(c.drawing, "Drawing", c.key);
      add(c.pointing, "Pointing", c.key);
    } else {
      add(c.drawing, "Drawing", c.key);
      add(c.pointing, "Pointing", c.key);
      add(c.xray, "X-ray", c.key);
      add(c.ct_mri, "CT/MRI", c.key);
      add(c.figure, "Figure", c.key);
    }
  }
  return [...map.values()]
    .map(v => ({
      label: v.label.replace(/\.$/, ""),
      tag: v.tags.size > 1 ? "Drawing & Pointing" : v.tag,
      count: v.cards.size
    }))
    .sort((a, b) => b.count - a.count || a.label.localeCompare(b.label));
}

function cfOpenAutocomplete(inputEl, listEl, kind) {
  const q = inputEl.value.trim();
  // Scope suggestions to board (and for extra/second field, scope to other active filters!)
  let baseCards = cfBoardCards();
  if (kind === "surface" && cfState.dissection.trim()) {
    const sub = baseCards.filter(c => cfMatchesText(c.dissection, cfState.dissection));
    if (sub.length) baseCards = sub;
  } else if (kind === "dissection" && cfState.surface.trim()) {
    const sub = baseCards.filter(c => cfMatchesText(c.drawing, cfState.surface) || cfMatchesText(c.pointing, cfState.surface));
    if (sub.length) baseCards = sub;
  } else if (kind === "extra") {
    const sub = baseCards.filter(c =>
      (!cfState.dissection.trim() || cfMatchesText(c.dissection, cfState.dissection)) &&
      (!cfState.surface.trim() || cfMatchesText(c.drawing, cfState.surface) || cfMatchesText(c.pointing, cfState.surface))
    );
    if (sub.length) baseCards = sub;
  }

  let items = cfBuildCanonicalSuggestions(baseCards, kind);
  if (q) items = items.filter(it => cfMatchesText(it.label, q));
  items = items.slice(0, 30);

  if (!items.length) {
    listEl.classList.add("hidden");
    listEl.innerHTML = "";
    return;
  }

  listEl.innerHTML = items.map((it, idx) => {
    let tcls = "";
    if (it.tag.includes("Drawing")) tcls = "t-draw";
    else if (it.tag.includes("Pointing")) tcls = "t-point";
    else if (it.tag === "X-ray" || it.tag === "CT/MRI") tcls = "t-rad";
    else if (it.tag === "Figure") tcls = "t-fig";
    return `<div class="cf-ac-item" data-val="${esc(it.label)}" data-idx="${idx}">
      <span>${cfHighlight(it.label, [q])}</span>
      <span class="cf-ac-meta">
        ${kind !== "dissection" ? `<span class="cf-ac-tag ${tcls}">${esc(it.tag)}</span>` : ""}
        <span>${it.count} ${it.count === 1 ? "card" : "cards"}</span>
      </span>
    </div>`;
  }).join("");
  listEl.classList.remove("hidden");

  listEl.querySelectorAll(".cf-ac-item").forEach(row => {
    row.addEventListener("mousedown", e => {
      e.preventDefault();
      inputEl.value = row.dataset.val;
      if (kind === "dissection") cfState.dissection = row.dataset.val;
      else if (kind === "surface") cfState.surface = row.dataset.val;
      else cfState.extra = row.dataset.val;
      cfState.selectedKey = null;
      listEl.classList.add("hidden");
      cfSyncClearButtons();
      renderCardFinder();
    });
  });
}

function cfSyncClearButtons() {
  [["cfDissection", cfState.dissection], ["cfSurface", cfState.surface], ["cfExtra", cfState.extra]].forEach(([id, val]) => {
    const btn = document.querySelector(`.cf-clear-x[data-clear="${id}"]`);
    if (btn) btn.classList.toggle("hidden", !val.trim());
  });
}

function cfRenderRichOralCard(oi, board, extraMetaHtml) {
  const it = oi.item_id ? ITEM_BY_ID[oi.item_id] : null;
  if (!it) {
    // Fallback card when oral item had no DATASET match
    return `<article class="q-card">
      <div class="q-top">
        <div class="q-meta">
          <span class="badge ${board === 'B1' ? 'b-board1' : 'b-board2'}">${board === 'B1' ? 'Board I' : 'Board II'}</span>
          <span class="badge b-slot">${esc(oi.slot)}</span>
          ${oi.marks ? `<span class="badge b-mark">${esc(formatMarkBadge(oi.marks))}</span>` : ""}
          ${oi.cognitive ? `<span class="badge b-cog">${esc(oi.cognitive)}</span>` : ""}
          ${extraMetaHtml || ""}
        </div>
      </div>
      <div class="q-text">${formatQuestion(oi.question)}</div>
      ${oi.tool ? `<div class="q-actions"><span style="font-size:11.5px; color:var(--text-muted);">Tool: ${esc(oi.tool)}</span></div>` : ""}
    </article>`;
  }

  const st = appState.progress[it.id] || "";
  const bm = !!appState.bookmarks[it.id];
  const hlCnt = (appState.highlights[it.id] || []).length;
  const hasNote = !!(appState.notes[it.id] && appState.notes[it.id].trim());
  const hasAns = !!(it.answer_points && it.answer_points.length);
  const hasDetails = it.variants.length || it.cross_questions.length || it.card_refs.length || hasAns || hasNote;
  const toolText = oi.tool || (it.tools && it.tools.length ? it.tools.join(", ") : "");
  const marksText = oi.marks || (it.marks && it.marks.length ? it.marks[0] : "");
  const cogText = oi.cognitive || (it.cognitive_levels && it.cognitive_levels.length ? it.cognitive_levels[0] : "");
  const drawerOpen = cfOpenDrawers.has(it.id) || (cfState.expandAll && !cfClosedDrawers.has(it.id) && (hasAns || it.cross_questions.length || hasNote));
  const drawerLabelClosed = hasAns ? "Answer & Details" : (hasDetails ? `Details (${it.variants.length + it.cross_questions.length}) & Notes` : "+ Note");
  const drawerLabelOpen = hasAns ? "Hide Answer & Details" : (hasDetails ? "Hide Details & Notes" : "Hide Note");

  return `<article class="q-card ${st ? 'status-' + st : ''}" data-id="${it.id}">
    <div class="q-top">
      <div class="q-meta">
        <span class="badge ${it.board === 'B1' ? 'b-board1' : 'b-board2'}">${it.board === 'B1' ? 'Board I' : 'Board II'}</span>
        ${oi.slot ? `<span class="badge b-slot">${esc(oi.slot)}</span>` : ""}
        ${extraMetaHtml || ""}
        <span class="q-id">${it.id}</span>
        <span class="q-crumb">${esc(it.module)} › ${esc(it.subtopic)}</span>
        ${hasAns ? `<span class="badge" style="background:var(--ok-bg); color:var(--ok-fg);">Answer Included</span>` : ""}
        ${hlCnt ? `<span class="badge b-hl">${hlCnt} HL</span>` : ""}
        ${marksText ? `<span class="badge b-mark">${esc(formatMarkBadge(marksText))}</span>` : ""}
        ${cogText ? `<span class="badge b-cog">${esc(cogText)}</span>` : ""}
        ${it.tags.map(t => `<span class="badge ${tagClass(t)}">${esc(t)}</span>`).join("")}
      </div>
    </div>
    <div class="q-text" data-hl-item="${esc(it.id)}" data-hl-scope="q">${formatQuestion(oi.question || it.question)}</div>
    <div class="q-drawer ${drawerOpen ? '' : 'hidden'}">
      ${hasAns ? `<div class="drawer-sec"><h4>Structured Viva Answer</h4><ul class="ans-body-text" data-hl-item="${esc(it.id)}" data-hl-scope="ans">${it.answer_points.map(a => `<li>${esc(a)}</li>`).join("")}</ul>${it.refs && it.refs.length ? `<div style="margin-top:4px; font-size:11.5px; color:var(--text-muted);">Ref: ${esc(it.refs.join(" | "))}</div>` : ""}</div>` : ""}
      ${it.cross_questions.length ? `<div class="drawer-sec"><h4>Viva Thread Cross-Questions &amp; Pearls</h4><ul data-hl-item="${esc(it.id)}" data-hl-scope="cq">${it.cross_questions.map(c => `<li>${esc(c)}</li>`).join("")}</ul></div>` : ""}
      ${it.variants.length ? `<div class="drawer-sec"><h4>Alternate Phrasings Merged (${it.variants.length})</h4><ul>${it.variants.map(v => `<li><b>[${esc(v.source)}]</b> ${esc(v.text)}</li>`).join("")}</ul></div>` : ""}
      ${it.card_refs.length ? `<div class="drawer-sec"><h4>K-80 Card Appearances (${it.card_refs.length})</h4><div>${esc(it.card_refs.join(", "))}</div></div>` : ""}
      <div class="drawer-sec">
        <h4>My Viva Notes</h4>
        <textarea class="note-area" placeholder="Write key points, attachments, nerve/artery summary, or mnemonic...">${esc(appState.notes[it.id] || "")}</textarea>
      </div>
    </div>
    <div class="q-actions">
      <div class="q-btns">
        <button class="mini-btn ${st === 'mastered' ? 'active-ok' : ''}" data-act="mastered">✓ Mastered</button>
        <button class="mini-btn ${st === 'revision' ? 'active-warn' : ''}" data-act="revision">↻ Revision</button>
        <button class="mini-btn ${bm ? 'active-star' : ''}" data-act="bookmark">${bm ? '★ Saved' : '☆ Save'}</button>
        <button class="mini-btn" data-act="drawer" data-label-closed="${esc(drawerLabelClosed)}" data-label-open="${esc(drawerLabelOpen)}">${esc(drawerOpen ? drawerLabelOpen : drawerLabelClosed)}</button>
      </div>
      ${toolText ? `<span style="font-size:11.5px; color:var(--text-muted);">Tool: ${esc(toolText)}</span>` : ""}
    </div>
  </article>`;
}

function cfBindCardInteractions(container) {
  container.querySelectorAll(".q-card[data-id]").forEach(cardEl => {
    const id = cardEl.dataset.id;
    cardEl.querySelectorAll("[data-act]").forEach(btn => {
      btn.addEventListener("click", () => {
        const act = btn.dataset.act;
        if (act === "mastered") {
          const nextVal = appState.progress[id] === "mastered" ? "" : "mastered";
          if (nextVal) appState.progress[id] = nextVal;
          else delete appState.progress[id];
          const dr = cardEl.querySelector(".q-drawer");
          const wasOpen = dr && !dr.classList.contains("hidden");
          let shouldScrollCard = false;
          if (nextVal === "mastered" && wasOpen) {
            cfOpenDrawers.delete(id);
            cfClosedDrawers.add(id);
            shouldScrollCard = true;
          }
          saveState();
          renderCardFinder();
          renderBank();
          if (shouldScrollCard) {
            const newCard = [...document.querySelectorAll("#cfBody .q-card[data-id]")].find(el => el.dataset.id === id);
            scrollCardIntoViewIfNeeded(newCard);
          }
        } else if (act === "revision") {
          const nextVal = appState.progress[id] === "revision" ? "" : "revision";
          if (nextVal) appState.progress[id] = nextVal;
          else delete appState.progress[id];
          saveState();
          renderCardFinder();
          renderBank();
        } else if (act === "bookmark") {
          if (appState.bookmarks[id]) delete appState.bookmarks[id];
          else appState.bookmarks[id] = true;
          saveState();
          renderCardFinder();
          renderBank();
        } else if (act === "drawer") {
          const dr = cardEl.querySelector(".q-drawer");
          const isNowHidden = dr.classList.toggle("hidden");
          if (isNowHidden) {
            cfOpenDrawers.delete(id);
            cfClosedDrawers.add(id);
          } else {
            cfOpenDrawers.add(id);
            cfClosedDrawers.delete(id);
          }
          syncDrawerBtn(cardEl, !isNowHidden);
          if (isNowHidden) scrollCardIntoViewIfNeeded(cardEl);
        }
      });
    });
    const ta = cardEl.querySelector(".note-area");
    if (ta) {
      ta.addEventListener("input", () => {
        appState.notes[id] = ta.value;
        saveState();
      });
    }
  });
}

function cfGetAdjacentCards(card) {
  const boardCards = ALL_CARDS_INDEX.filter(c => c.board === card.board);
  const idx = boardCards.findIndex(c => c.key === card.key);
  return {
    prev: idx > 0 ? boardCards[idx - 1] : null,
    next: (idx >= 0 && idx < boardCards.length - 1) ? boardCards[idx + 1] : null,
  };
}

function cfRenderOpenedCard(card, totalMatches) {
  const body = document.getElementById("cfBody");
  const { prev, next } = cfGetAdjacentCards(card);
  const qD = cfState.dissection.trim();
  const qS = cfState.surface.trim();
  const qE = cfState.extra.trim();
  const dMatched = qD && cfMatchesText(card.dissection, qD);
  const drMatched = (qS && cfMatchesText(card.drawing, qS)) || (qE && cfMatchesText(card.drawing, qE));
  const ptMatched = (qS && cfMatchesText(card.pointing, qS)) || (qE && cfMatchesText(card.pointing, qE));
  const xrMatched = qE && cfMatchesText(card.xray, qE);
  const ctMatched = qE && cfMatchesText(card.ct_mri, qE);
  const figMatched = qE && cfMatchesText(card.figure, qE);

  const ansCount = card.oral_items.filter(oi => oi.item_id && ITEM_BY_ID[oi.item_id]?.answer_points?.length).length;
  const mastCount = card.oral_items.filter(oi => oi.item_id && appState.progress[oi.item_id] === "mastered").length;

  let html = `<div class="panel-card">
    <div class="cf-detail-hdr">
      <div style="display:flex; flex-wrap:wrap; align-items:center; gap:8px;">
        ${totalMatches > 1 ? `<button class="btn" id="btnCfBack">← All ${totalMatches} Matches</button>` : ""}
        <span class="badge ${card.board === 'B1' ? 'b-board1' : 'b-board2'}">${boardLabel(card.board)}</span>
        <strong style="font-size:16px;">Official K-80 Card #${card.card_no}</strong>
        <span style="font-size:12px; color:var(--text-muted);">Oral p.${card.oral_page} · Practical p.${card.practical_page}</span>
        <span class="badge b-src">${card.oral_items.length} Oral Qs</span>
        <span class="badge" style="background:var(--ok-bg); color:var(--ok-fg);">${mastCount}/${card.oral_items.length} Mastered</span>
        ${ansCount ? `<span class="badge b-src">${ansCount} Answers</span>` : ""}
      </div>
      <div style="display:flex; flex-wrap:wrap; gap:6px;">
        ${prev ? `<button class="btn" id="btnCfPrev" data-cf-nav="${prev.key}" title="Previous card in ${boardLabel(card.board)}">← Card #${prev.card_no}</button>` : ""}
        ${next ? `<button class="btn btn-primary" id="btnCfNext" data-cf-nav="${next.key}" title="Next card in ${boardLabel(card.board)}">See Next Card (#${next.card_no}) →</button>` : `<button class="btn" id="btnCfNext" disabled>Last Card (#${card.card_no})</button>`}
        <button class="btn" id="btnCfExpandAll">${cfState.expandAll ? "Collapse Answers" : "Expand All Answers"}</button>
        <button class="btn btn-primary" id="btnCfOpenMock">Open in Mock Card (15m)</button>
      </div>
    </div>

    <div class="cf-prac-strip">
      <div class="cf-prac-cell ${dMatched ? 'matched' : ''}">
        <div class="cf-prac-k">Regional Dissection (7m)</div>
        <div class="cf-prac-v">${cfHighlight(card.dissection, [qD, qE])}</div>
      </div>
      <div class="cf-prac-cell ${drMatched ? 'matched' : ''}">
        <div class="cf-prac-k">Surface Drawing (6m)</div>
        <div class="cf-prac-v">${cfHighlight(card.drawing, [qS, qE])}</div>
      </div>
      <div class="cf-prac-cell ${ptMatched ? 'matched' : ''}">
        <div class="cf-prac-k">Surface Pointing (4m)</div>
        <div class="cf-prac-v">${cfHighlight(card.pointing, [qS, qE])}</div>
      </div>
      <div class="cf-prac-cell ${xrMatched ? 'matched' : ''}">
        <div class="cf-prac-k">Radiology: X-ray (5m)</div>
        <div class="cf-prac-v">${cfHighlight(card.xray, [qE])}</div>
      </div>
      <div class="cf-prac-cell ${ctMatched ? 'matched' : ''}">
        <div class="cf-prac-k">Radiology: CT/MRI (5m)</div>
        <div class="cf-prac-v">${cfHighlight(card.ct_mri, [qE])}</div>
      </div>
      <div class="cf-prac-cell ${figMatched ? 'matched' : ''}">
        <div class="cf-prac-k">Reading of Figure (7m)</div>
        <div class="cf-prac-v">${cfHighlight(card.figure, [qE])}</div>
      </div>
    </div>
  </div>`;

  html += `<div class="q-list" id="cfOralList">
    ${card.oral_items.map(oi => cfRenderRichOralCard(oi, card.board, "")).join("")}
  </div>`;

  html += `<div class="cf-nav-footer">
    ${prev ? `<button class="btn" data-cf-nav="${prev.key}">← Previous Card (#${prev.card_no})</button>` : `<button class="btn" disabled>First Card</button>`}
    ${next ? `<button class="btn btn-primary" data-cf-nav="${next.key}">See Next Card (#${next.card_no}) →</button>` : `<button class="btn" disabled>Last Card</button>`}
  </div>`;

  body.innerHTML = html;

  body.querySelectorAll("[data-cf-nav]").forEach(btn => {
    btn.addEventListener("click", () => {
      cfState.selectedKey = btn.dataset.cfNav;
      renderCardFinder();
      document.getElementById("cfBody")?.scrollIntoView({ behavior: "smooth", block: "start" });
    });
  });

  document.getElementById("btnCfBack")?.addEventListener("click", () => {
    cfState.selectedKey = null;
    renderCardFinder();
  });
  document.getElementById("btnCfExpandAll")?.addEventListener("click", () => {
    cfState.expandAll = !cfState.expandAll;
    cfOpenDrawers.clear();
    cfClosedDrawers.clear();
    renderCardFinder();
  });
  document.getElementById("btnCfOpenMock")?.addEventListener("click", () => {
    setMockBoard(card.board);
    document.getElementById("selRealCard").value = String(card.card_no);
    mockInitialized = true;
    renderRealCard(card.card_no);
    document.querySelector('.mode-tab[data-view="mock"]')?.click();
  });

  cfBindCardInteractions(document.getElementById("cfOralList"));
  applyHighlightsInScope(document.getElementById("cfOralList"));
}

function cfRenderCombinedQuestions(matches) {
  const body = document.getElementById("cfBody");
  const groups = new Map();
  for (const card of matches) {
    const label = `${card.board} C${card.card_no}`;
    for (const oi of card.oral_items) {
      const gKey = oi.item_id ? `ID:${oi.item_id}` : `TXT:${card.board}:${cfNorm(oi.question)}`;
      if (!groups.has(gKey)) {
        groups.set(gKey, { oi, board: card.board, cards: new Set([label]) });
      } else {
        groups.get(gKey).cards.add(label);
      }
    }
  }
  const sorted = [...groups.values()].sort((a, b) => b.cards.size - a.cards.size || a.oi.slot.localeCompare(b.oi.slot));

  let html = `<div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:8px; margin-bottom:10px;">
    <span style="font-size:13px; color:var(--text-secondary);"><b>${sorted.length}</b> unique oral questions across <b>${matches.length}</b> matching cards (sorted by frequency across these cards)</span>
    <button class="btn" id="btnCfExpandAll">${cfState.expandAll ? "Collapse Answers" : "Expand All Answers"}</button>
  </div>
  <div class="q-list" id="cfCombinedList">`;

  for (const g of sorted) {
    const cardList = [...g.cards].join(", ");
    const overlapBadge = `<span class="badge b-overlap">In ${g.cards.size}/${matches.length} matched (${esc(cardList)})</span>`;
    html += cfRenderRichOralCard(g.oi, g.board, overlapBadge);
  }
  html += `</div>`;
  body.innerHTML = html;

  document.getElementById("btnCfExpandAll")?.addEventListener("click", () => {
    cfState.expandAll = !cfState.expandAll;
    cfOpenDrawers.clear();
    cfClosedDrawers.clear();
    renderCardFinder();
  });
  cfBindCardInteractions(document.getElementById("cfCombinedList"));
  applyHighlightsInScope(document.getElementById("cfCombinedList"));
}

function renderCardFinder() {
  const body = document.getElementById("cfBody");
  const statusBar = document.getElementById("cfStatusBar");
  const multiTabs = document.getElementById("cfMultiTabs");
  const summaryEl = document.getElementById("cfMatchSummary");

  const hasQuery = Boolean(cfState.dissection.trim() || cfState.surface.trim() || cfState.extra.trim());
  const pool = cfBoardCards();

  if (!hasQuery && !cfState.selectedKey) {
    statusBar.classList.add("hidden");
    const topDis = cfBuildCanonicalSuggestions(pool, "dissection").slice(0, 18);
    const topSurf = cfBuildCanonicalSuggestions(pool, "surface").slice(0, 22);
    body.innerHTML = `<div class="panel-card">
      <p style="margin:0; font-size:13.5px; color:var(--text-secondary);">
        Enter a <b>Dissection</b> topic, <b>Living Anatomy / Surface Marking</b> (Drawing or Pointing), or both to identify the exact official K-80 oral viva card and inspect all its questions &amp; answers.
      </p>
      <div class="cf-quick-sec">
        <h4>Popular Dissection Topics (${boardLabel(cfState.board)})</h4>
        <div class="cf-chip-row">
          ${topDis.map(t => `<button class="cf-topic-chip" data-pick-dis="${esc(t.label)}">${esc(t.label)}<span>(${t.count})</span></button>`).join("")}
        </div>
      </div>
      <div class="cf-quick-sec">
        <h4>Popular Living Anatomy / Surface Markings (${boardLabel(cfState.board)})</h4>
        <div class="cf-chip-row">
          ${topSurf.map(t => `<button class="cf-topic-chip" data-pick-surf="${esc(t.label)}">${esc(t.label)}<span>(${t.count})</span></button>`).join("")}
        </div>
      </div>
    </div>`;

    body.querySelectorAll("[data-pick-dis]").forEach(btn => {
      btn.addEventListener("click", () => {
        cfState.dissection = btn.dataset.pickDis;
        document.getElementById("cfDissection").value = cfState.dissection;
        cfState.selectedKey = null;
        cfSyncClearButtons();
        renderCardFinder();
      });
    });
    body.querySelectorAll("[data-pick-surf]").forEach(btn => {
      btn.addEventListener("click", () => {
        cfState.surface = btn.dataset.pickSurf;
        document.getElementById("cfSurface").value = cfState.surface;
        cfState.selectedKey = null;
        cfSyncClearButtons();
        renderCardFinder();
      });
    });
    return;
  }

  const matches = cfGetMatches();

  if (cfState.selectedKey) {
    const picked = ALL_CARDS_INDEX.find(c => c.key === cfState.selectedKey);
    if (picked) {
      statusBar.classList.remove("hidden");
      multiTabs.classList.add("hidden");
      const inMatches = matches.some(c => c.key === picked.key);
      if (inMatches && matches.length > 1) {
        summaryEl.innerHTML = `Viewing <b>${boardLabel(picked.board)} Card #${picked.card_no}</b> (1 of ${matches.length} matching cards).`;
      } else if (inMatches && matches.length === 1) {
        summaryEl.innerHTML = `Exact match: <b>${boardLabel(picked.board)} Card #${picked.card_no}</b>.`;
      } else {
        summaryEl.innerHTML = `Viewing <b>${boardLabel(picked.board)} Card #${picked.card_no}</b>${matches.length ? ` (adjacent card · ${matches.length} ${matches.length === 1 ? "match" : "matches"} in current search)` : ""}.`;
      }
      cfRenderOpenedCard(picked, matches.length);
      return;
    }
    cfState.selectedKey = null;
  }

  if (!matches.length) {
    statusBar.classList.remove("hidden");
    multiTabs.classList.add("hidden");
    summaryEl.innerHTML = `<b>0 matching cards</b> in ${boardLabel(cfState.board)}.`;
    body.innerHTML = `<div class="panel-card" style="text-align:center; color:var(--text-muted);">
      No K-80 card matched that combination. Try clearing one clue, switching to <b>All (170)</b> boards, or picking from the autocomplete list.
    </div>`;
    return;
  }

  // Auto-open when exact 1 match
  if (matches.length === 1) {
    statusBar.classList.remove("hidden");
    multiTabs.classList.add("hidden");
    summaryEl.innerHTML = `Exact match: <b>${boardLabel(matches[0].board)} Card #${matches[0].card_no}</b> (auto-opened).`;
    cfRenderOpenedCard(matches[0], 1);
    return;
  }

  // Multiple matches
  statusBar.classList.remove("hidden");
  multiTabs.classList.remove("hidden");
  multiTabs.querySelectorAll(".cf-subtab").forEach(b => b.classList.toggle("active", b.dataset.cfmode === cfState.multiMode));

  const uniqOral = new Set();
  for (const c of matches) {
    for (const oi of c.oral_items) uniqOral.add(oi.item_id || `${c.board}:${cfNorm(oi.question)}`);
  }
  summaryEl.innerHTML = `<b>${matches.length} matching cards</b> found — add a 2nd clue to pinpoint one card, click any card to open, or switch to Combined Oral Questions (${uniqOral.size} unique).`;

  if (cfState.multiMode === "combined") {
    cfRenderCombinedQuestions(matches);
    return;
  }

  const qD = cfState.dissection.trim();
  const qS = cfState.surface.trim();
  const qE = cfState.extra.trim();

  body.innerHTML = `<div class="cf-match-grid">
    ${matches.map(c => `<div class="cf-summary-card" data-open-card="${c.key}">
      <div class="cf-sum-hdr">
        <div class="cf-sum-title">
          <span class="badge ${c.board === 'B1' ? 'b-board1' : 'b-board2'}">${c.board === 'B1' ? 'Board I' : 'Board II'}</span>
          <span>Card #${c.card_no}</span>
        </div>
        <span style="font-size:11.5px; color:var(--text-muted);">P${c.oral_page}/P${c.practical_page}</span>
      </div>
      <div class="cf-sum-rows">
        <div class="cf-sum-row"><span class="cf-sum-k">Dissection</span><span class="cf-sum-v">${cfHighlight(c.dissection, [qD, qE])}</span></div>
        <div class="cf-sum-row"><span class="cf-sum-k">Drawing</span><span class="cf-sum-v">${cfHighlight(c.drawing, [qS, qE])}</span></div>
        <div class="cf-sum-row"><span class="cf-sum-k">Pointing</span><span class="cf-sum-v">${cfHighlight(c.pointing, [qS, qE])}</span></div>
        <div class="cf-sum-row"><span class="cf-sum-k">X-ray</span><span class="cf-sum-v">${cfHighlight(c.xray, [qE])}</span></div>
        <div class="cf-sum-row"><span class="cf-sum-k">CT/MRI</span><span class="cf-sum-v">${cfHighlight(c.ct_mri, [qE])}</span></div>
        <div class="cf-sum-row"><span class="cf-sum-k">Figure</span><span class="cf-sum-v">${cfHighlight(c.figure, [qE])}</span></div>
      </div>
      <div class="cf-sum-foot">
        <span>${c.oral_items.length} Oral Questions</span>
        <span class="cf-open-link">Open Card →</span>
      </div>
    </div>`).join("")}
  </div>`;

  body.querySelectorAll("[data-open-card]").forEach(el => {
    el.addEventListener("click", () => {
      cfState.selectedKey = el.dataset.openCard;
      renderCardFinder();
    });
  });
}

function initCardFinder() {
  const inputs = [
    ["cfDissection", "cfAcDissection", "dissection"],
    ["cfSurface", "cfAcSurface", "surface"],
    ["cfExtra", "cfAcExtra", "extra"],
  ];

  inputs.forEach(([inId, acId, field]) => {
    const inEl = document.getElementById(inId);
    const acEl = document.getElementById(acId);
    let tmr = null;

    inEl.addEventListener("focus", () => cfOpenAutocomplete(inEl, acEl, field));
    inEl.addEventListener("input", () => {
      cfState[field] = inEl.value;
      cfState.selectedKey = null;
      cfSyncClearButtons();
      cfOpenAutocomplete(inEl, acEl, field);
      clearTimeout(tmr);
      tmr = setTimeout(renderCardFinder, 90);
    });
    inEl.addEventListener("blur", () => {
      setTimeout(() => acEl.classList.add("hidden"), 130);
    });
    inEl.addEventListener("keydown", e => {
      if (e.key === "Escape") { acEl.classList.add("hidden"); inEl.blur(); }
      if (e.key === "Enter") {
        const first = acEl.querySelector(".cf-ac-item");
        if (!acEl.classList.contains("hidden") && first && inEl.value.trim()) {
          // Only pick if user hasn't already matched exact
          acEl.classList.add("hidden");
        }
        renderCardFinder();
      }
    });
  });

  document.querySelectorAll(".cf-clear-x").forEach(btn => {
    btn.addEventListener("click", () => {
      const id = btn.dataset.clear;
      document.getElementById(id).value = "";
      if (id === "cfDissection") cfState.dissection = "";
      else if (id === "cfSurface") cfState.surface = "";
      else cfState.extra = "";
      cfState.selectedKey = null;
      cfSyncClearButtons();
      renderCardFinder();
    });
  });

  document.querySelectorAll("#cfBoardTabs .mock-board-tab").forEach(tab => {
    tab.addEventListener("click", () => {
      cfState.board = tab.dataset.cfboard;
      cfState.selectedKey = null;
      document.querySelectorAll("#cfBoardTabs .mock-board-tab").forEach(t => t.classList.toggle("active", t === tab));
      renderCardFinder();
    });
  });

  document.querySelectorAll("#cfMultiTabs .cf-subtab").forEach(btn => {
    btn.addEventListener("click", () => {
      cfState.multiMode = btn.dataset.cfmode;
      renderCardFinder();
    });
  });

  document.getElementById("btnCfClear").addEventListener("click", () => {
    cfState.dissection = "";
    cfState.surface = "";
    cfState.extra = "";
    cfState.selectedKey = null;
    document.getElementById("cfDissection").value = "";
    document.getElementById("cfSurface").value = "";
    document.getElementById("cfExtra").value = "";
    cfSyncClearButtons();
    renderCardFinder();
  });
}
initCardFinder();

/* ==================== ABOUT MODAL ==================== */
function populateAboutStats() {
  const el = document.getElementById("aboutStats");
  if (!el) return;
  const totalQ = DATASET.meta.total_entries || DATASET.items.length;
  const cardCount = (K80_CARDS.B1 ? K80_CARDS.B1.length : 0) + (K80_CARDS.B2 ? K80_CARDS.B2.length : 0);
  const ansCount = DATASET.items.filter(it => it.answer_points && it.answer_points.length).length;
  const repCount = DATASET.items.filter(it => it.freq_count > 1 || it.distinct_source_count > 1).length;
  const pracCount = (DATASET.meta.tag_counts && DATASET.meta.tag_counts["Practical"]) || 0;
  const pdfCount = DATASET.meta.total_pdf_count || Object.keys(DATASET.meta.source_counts || {}).length;

  const stats = [
    { val: totalQ.toLocaleString(), lbl: "Deduplicated Qs" },
    { val: cardCount.toLocaleString(), lbl: "Official K-80 Cards" },
    { val: ansCount.toLocaleString(), lbl: "Structured Answers" },
    { val: repCount.toLocaleString(), lbl: "High-Yield Repeated" },
    { val: pracCount.toLocaleString(), lbl: "Practical & OSPE" },
    { val: pdfCount.toLocaleString(), lbl: "Integrated PDFs" },
  ];
  el.innerHTML = stats.map(s =>
    `<div class="about-stat"><div class="about-stat-val">${esc(s.val)}</div><div class="about-stat-lbl">${esc(s.lbl)}</div></div>`
  ).join("");

  const renderBoardMods = (boardKey, listId) => {
    const ul = document.getElementById(listId);
    const bMeta = DATASET.meta.boards && DATASET.meta.boards[boardKey];
    if (!ul || !bMeta) return;
    const liveCounts = {};
    for (const it of DATASET.items) {
      if (it.board === boardKey) liveCounts[it.module] = (liveCounts[it.module] || 0) + 1;
    }
    ul.innerHTML = bMeta.modules.map(m => {
      const cnt = liveCounts[m] ?? (bMeta.module_counts && bMeta.module_counts[m]) ?? 0;
      return `<li><strong>${esc(m)}</strong> (${cnt.toLocaleString()})</li>`;
    }).join("");
  };
  renderBoardMods("B1", "aboutB1Mods");
  renderBoardMods("B2", "aboutB2Mods");
}

function openAboutModal() {
  const modal = document.getElementById("aboutModal");
  if (!modal) return;
  modal.classList.remove("hidden");
  syncBodyScrollLock();
}

function closeAboutModal() {
  const modal = document.getElementById("aboutModal");
  if (!modal || modal.classList.contains("hidden")) return;
  modal.classList.add("hidden");
  syncBodyScrollLock();
}

document.getElementById("btnAbout")?.addEventListener("click", openAboutModal);
document.getElementById("btnAboutClose")?.addEventListener("click", closeAboutModal);
document.getElementById("aboutModal")?.addEventListener("click", e => {
  if (e.target === e.currentTarget) closeAboutModal();
});

// Async Modular Data Boot
async function __bootAnatomyApp() {
  syncHeaderHeightVar();
  initScrollUX();
  buildSettingsUI();
  applySettings();
  try {
    const modFiles = (ANAT_MANIFEST.modules || []).map(m => `/data/anatomy/${m.file}`);
    if (ANAT_MANIFEST.k80_file) modFiles.push(`/data/anatomy/${ANAT_MANIFEST.k80_file}`);
    await Promise.all(modFiles.map(__anatInjectScript));
    for (const chunk of __ANAT_LOADED_MODS__) {
      for (const it of chunk) DATASET.items.push(it);
    }
    __buildAnatomyItemIndex();
    __buildAnatomyCardsIndex();
  } catch (err) {
    console.error("Failed loading Anatomy data modules", err);
  }
  initHighlighter();
  populateAboutStats();
  buildControls();
  buildSidebar();
  updateProgressUI();
  applyFilters();
  document.getElementById("k82BootOverlay")?.classList.add("hidden");
}
__bootAnatomyApp();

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
window.openAboutModal = openAboutModal;
window.closeAboutModal = closeAboutModal;
