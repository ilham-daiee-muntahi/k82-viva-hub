/* K-82 Viva Hub — Shared Android Bridge & Material You Token Receiver */
(function () {
  const hasBridge = typeof window.AndroidBridge !== "undefined";
  if (hasBridge) {
    document.documentElement.classList.add("android-app");
  }

  let latestM3Tokens = null;

  function applyTokensToRoot(tokens) {
    if (!tokens || typeof tokens !== "object") return;
    latestM3Tokens = tokens;
    const root = document.documentElement;
    const map = {
      primary: "--m3-primary",
      onPrimary: "--m3-on-primary",
      primaryContainer: "--m3-primary-container",
      onPrimaryContainer: "--m3-on-primary-container",
      secondaryContainer: "--m3-secondary-container",
      onSecondaryContainer: "--m3-on-secondary-container",
      surface: "--m3-surface",
      surfaceDim: "--m3-surface-dim",
      surfaceContainerLowest: "--m3-surface-container-lowest",
      surfaceContainerLow: "--m3-surface-container-low",
      surfaceContainer: "--m3-surface-container",
      surfaceContainerHigh: "--m3-surface-container-high",
      surfaceContainerHighest: "--m3-surface-container-highest",
      onSurface: "--m3-on-surface",
      onSurfaceVariant: "--m3-on-surface-variant",
      outline: "--m3-outline",
      outlineVariant: "--m3-outline-variant",
      error: "--m3-error"
    };
    for (const [k, cssVar] of Object.entries(map)) {
      if (tokens[k]) root.style.setProperty(cssVar, tokens[k]);
    }
    if (tokens.isDark === false) {
      root.classList.add("m3-light");
    } else {
      root.classList.remove("m3-light");
    }
    try {
      const m3Preset = Array.isArray(window.THEME_PRESETS)
        ? window.THEME_PRESETS.find(p => p.id === "material-you")
        : null;
      if (m3Preset && tokens.primary) {
        m3Preset.dot = tokens.primary;
        if (m3Preset.palette) {
          m3Preset.palette.oceanTop = tokens.surface || m3Preset.palette.oceanTop;
          m3Preset.palette.oceanMid = tokens.surfaceContainerLowest || m3Preset.palette.oceanMid;
          m3Preset.palette.oceanDeep = tokens.surfaceDim || m3Preset.palette.oceanDeep;
          m3Preset.palette.caustic = tokens.primary;
          m3Preset.palette.rim = tokens.primary;
        }
      }
      if (typeof window.applySettings === "function" && window.appState?.settings?.accent === "material-you") {
        window.applySettings();
      }
    } catch (e) {}
  }

  window.__K82_APPLY_M3_TOKENS__ = function (tokensOrJson) {
    try {
      const obj = typeof tokensOrJson === "string" ? JSON.parse(tokensOrJson) : tokensOrJson;
      applyTokensToRoot(obj);
    } catch (e) {}
  };

  window.__K82_GET_M3_TOKENS__ = function () {
    return latestM3Tokens;
  };

  window.__K82_SWITCH_VIEW__ = function (view) {
    if (typeof window.switchView === "function") {
      window.switchView(view);
      return true;
    }
    return false;
  };

  window.__K82_TOGGLE_SIDEBAR__ = function () {
    const sb = document.getElementById("sidebar");
    if (!sb) return;
    if (sb.classList.contains("open") && typeof window.closeSidebar === "function") {
      window.closeSidebar();
    } else if (typeof window.openSidebar === "function") {
      window.openSidebar();
    }
  };

  window.__K82_OPEN_DIGEST__ = function () {
    if (typeof window.openDigestModal === "function") window.openDigestModal();
  };

  window.__K82_OPEN_SETTINGS__ = function () {
    const modal = document.getElementById("settingsModal");
    if (!modal) return;
    if (typeof window.syncSettingsControls === "function") window.syncSettingsControls();
    modal.classList.remove("hidden");
    if (typeof window.syncBodyScrollLock === "function") window.syncBodyScrollLock();
  };

  window.__K82_OPEN_ABOUT__ = function () {
    if (typeof window.openAboutModal === "function") {
      window.openAboutModal();
      return;
    }
    const modal = document.getElementById("aboutModal");
    if (modal) {
      modal.classList.remove("hidden");
      if (typeof window.syncBodyScrollLock === "function") window.syncBodyScrollLock();
    }
  };

  window.__K82_HANDLE_BACK__ = function () {
    // 1. Close any open modal
    const modalIds = [
      ["digestModal", "closeDigestModal"],
      ["settingsModal", null],
      ["aboutModal", "closeAboutModal"]
    ];
    for (const [id, fnName] of modalIds) {
      const el = document.getElementById(id);
      if (el && !el.classList.contains("hidden")) {
        if (fnName && typeof window[fnName] === "function") {
          window[fnName]();
        } else {
          el.classList.add("hidden");
          if (typeof window.syncBodyScrollLock === "function") window.syncBodyScrollLock();
        }
        return true;
      }
    }
    // 2. Close sidebar drawer
    const sb = document.getElementById("sidebar");
    if (sb && sb.classList.contains("open") && typeof window.closeSidebar === "function") {
      window.closeSidebar();
      return true;
    }
    // 3. Exit Pen Mode if active
    if (window.penState && window.penState.active && typeof window.setPenActive === "function") {
      window.setPenActive(false);
      return true;
    }
    // 4. Close Card Finder opened card if open
    const cfBack = document.getElementById("btnCfBack");
    const cfCardView = document.getElementById("cfCardView");
    if (cfBack && cfCardView && !cfCardView.classList.contains("hidden")) {
      cfBack.click();
      return true;
    }
    // 5. Return to bank view if on another view
    if (typeof window.currentView === "string" && window.currentView !== "bank" && typeof window.switchView === "function") {
      window.switchView("bank");
      return true;
    }
    return false;
  };

  window.__K82_EXPORT_FILE__ = function (filename, mimeType, content) {
    if (hasBridge && typeof window.AndroidBridge.saveFile === "function") {
      window.AndroidBridge.saveFile(String(filename || "export.txt"), String(mimeType || "text/plain"), String(content || ""));
      return;
    }
    const blob = new Blob([content], { type: mimeType || "text/plain" });
    const a = document.createElement("a");
    a.href = URL.createObjectURL(blob);
    a.download = filename;
    a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 2000);
  };

  window.__K82_PRINT__ = function (jobTitle) {
    if (hasBridge && typeof window.AndroidBridge.printPage === "function") {
      window.AndroidBridge.printPage(String(jobTitle || document.title || "K-82 Viva Hub"));
      return;
    }
    window.print();
  };

  window.__K82_OPEN_SYNC__ = function () {
    if (hasBridge && typeof window.AndroidBridge.openSyncDialog === "function") {
      window.AndroidBridge.openSyncDialog();
    }
  };
})();
