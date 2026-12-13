/* K-82 Viva Hub — 50-Step Highlighter Undo / Redo Engine */
(function () {
  const MAX_HISTORY = 50;
  const undoStack = [];
  const redoStack = [];
  let toastTimer = null;

  function cloneMap(obj) {
    const out = {};
    if (!obj || typeof obj !== "object") return out;
    for (const [k, arr] of Object.entries(obj)) {
      if (Array.isArray(arr) && arr.length) {
        out[k] = arr.map(h => ({ ...h }));
      }
    }
    return out;
  }

  function snapshotSubset(highlights, itemIds) {
    if (!itemIds) {
      return { full: true, map: cloneMap(highlights) };
    }
    const ids = Array.isArray(itemIds) ? itemIds : [itemIds];
    const map = {};
    for (const id of ids) {
      map[id] = Array.isArray(highlights?.[id]) ? highlights[id].map(h => ({ ...h })) : null;
    }
    return { full: false, ids, map };
  }

  function applySnapshot(highlights, snap) {
    if (snap.full) {
      for (const k of Object.keys(highlights)) delete highlights[k];
      for (const [k, arr] of Object.entries(snap.map)) {
        if (arr && arr.length) highlights[k] = arr.map(h => ({ ...h }));
      }
      return null; // full refresh needed
    }
    for (const id of snap.ids) {
      const arr = snap.map[id];
      if (arr && arr.length) highlights[id] = arr.map(h => ({ ...h }));
      else delete highlights[id];
    }
    return snap.ids;
  }

  function syncButtons() {
    const uBtn = document.getElementById("btnPenUndo");
    const rBtn = document.getElementById("btnPenRedo");
    if (uBtn) uBtn.disabled = undoStack.length === 0;
    if (rBtn) rBtn.disabled = redoStack.length === 0;
  }

  function hideToast() {
    const el = document.getElementById("hlUndoToast");
    if (el) el.classList.remove("show");
    clearTimeout(toastTimer);
  }

  function showToast(label, onUndo) {
    let el = document.getElementById("hlUndoToast");
    if (!el) {
      el = document.createElement("div");
      el.id = "hlUndoToast";
      el.className = "hl-undo-toast";
      el.innerHTML = `<span class="hl-undo-toast-msg"></span><button type="button" class="hl-undo-toast-btn">Undo</button>`;
      document.body.appendChild(el);
    }
    const msg = el.querySelector(".hl-undo-toast-msg");
    const btn = el.querySelector(".hl-undo-toast-btn");
    if (msg) msg.textContent = label || "Highlight updated";
    if (btn) {
      btn.onclick = () => {
        hideToast();
        if (typeof onUndo === "function") onUndo();
      };
    }
    el.classList.add("show");
    clearTimeout(toastTimer);
    toastTimer = setTimeout(hideToast, 4000);
  }

  function refreshUI(changedIds, hooks) {
    if (!hooks) return;
    if (typeof hooks.saveState === "function") hooks.saveState();
    if (changedIds === null) {
      if (typeof hooks.applyFilters === "function") hooks.applyFilters();
      if (typeof hooks.refreshActiveScope === "function") hooks.refreshActiveScope();
    } else {
      for (const id of changedIds) {
        if (typeof hooks.refreshItem === "function") hooks.refreshItem(id);
      }
      if (typeof hooks.onStatusFilterRefresh === "function") hooks.onStatusFilterRefresh();
    }
    if (typeof hooks.refreshDigestIfOpen === "function") hooks.refreshDigestIfOpen();
  }

  const api = {
    recordBefore(highlights, itemIdsOrNull, label) {
      const before = snapshotSubset(highlights, itemIdsOrNull);
      undoStack.push({ label: label || "Highlight", before, after: null });
      if (undoStack.length > MAX_HISTORY) undoStack.shift();
      redoStack.length = 0;
      syncButtons();
    },

    canUndo() { return undoStack.length > 0; },
    canRedo() { return redoStack.length > 0; },

    undo(appState, hooks) {
      if (!undoStack.length || !appState) return false;
      const entry = undoStack.pop();
      const ids = entry.before.full ? null : entry.before.ids;
      entry.after = snapshotSubset(appState.highlights, ids);
      redoStack.push(entry);
      const changed = applySnapshot(appState.highlights, entry.before);
      refreshUI(changed, hooks);
      syncButtons();
      return true;
    },

    redo(appState, hooks) {
      if (!redoStack.length || !appState) return false;
      const entry = redoStack.pop();
      if (!entry.after) return false;
      const ids = entry.after.full ? null : entry.after.ids;
      entry.before = snapshotSubset(appState.highlights, ids);
      undoStack.push(entry);
      const changed = applySnapshot(appState.highlights, entry.after);
      refreshUI(changed, hooks);
      syncButtons();
      return true;
    },

    clearHistory() {
      undoStack.length = 0;
      redoStack.length = 0;
      syncButtons();
    },

    syncButtons,
    showToast,
    hideToast,

    bindControls(getAppState, hooks) {
      const uBtn = document.getElementById("btnPenUndo");
      const rBtn = document.getElementById("btnPenRedo");
      if (uBtn && !uBtn.dataset.bound) {
        uBtn.dataset.bound = "1";
        uBtn.addEventListener("click", () => api.undo(getAppState(), hooks));
      }
      if (rBtn && !rBtn.dataset.bound) {
        rBtn.dataset.bound = "1";
        rBtn.addEventListener("click", () => api.redo(getAppState(), hooks));
      }
      if (!document.documentElement.dataset.k82HlKeyBound) {
        document.documentElement.dataset.k82HlKeyBound = "1";
        document.addEventListener("keydown", e => {
          const tag = (e.target && e.target.tagName) || "";
          if (tag === "INPUT" || tag === "TEXTAREA" || e.target?.isContentEditable) return;
          const mod = e.ctrlKey || e.metaKey;
          if (!mod) return;
          if (e.key.toLowerCase() === "z" && !e.shiftKey) {
            if (api.canUndo()) {
              e.preventDefault();
              api.undo(getAppState(), hooks);
            }
          } else if ((e.key.toLowerCase() === "z" && e.shiftKey) || e.key.toLowerCase() === "y") {
            if (api.canRedo()) {
              e.preventDefault();
              api.redo(getAppState(), hooks);
            }
          }
        });
      }
      syncButtons();
    }
  };

  window.K82HlUndo = api;
})();
