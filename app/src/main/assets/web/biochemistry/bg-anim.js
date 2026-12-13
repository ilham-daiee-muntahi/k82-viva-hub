(() => {
  "use strict";

  if (typeof window.p5 === "undefined") return;

  const CONFIG = {
    targetSelector: "main.main",
    mountSelector: "#bg-anim-layer",
    jellyCount: 7,
    jellyScale: 1.25,
    driftSpeed: { min: 0.16, max: 0.36 },
    pulseSpeed: { min: 0.016, max: 0.026 },
    tentacleCount: 7,
    oralArmCount: 3,
    tentacleSegments: 16,
    glowIntensity: 0.85,
    dotDensity: 0.72,
    dotSize: 1.22,
    wakeSpawnChance: 0.14,
    maxWakeDots: 75,
    maxPixelDensity: 1,
    planktonCount: 35,
    depth3D: {
      focalLength: 680,
      zNear: 280,
      zFar: 1080,
    },
    palette: {
      oceanTop: "#06020b",
      oceanMid: "#030106",
      oceanDeep: "#010003",
      bellDeep: "#24053d",
      bellMid: "#6b1175",
      bellRim: "#c94ce0",
      glowCore: "#e879b9",
      spotColor: "#f5b8db",
      causticColor: "#7e22ce",
    },
  };

  const mountEl = document.querySelector(CONFIG.mountSelector);
  if (!mountEl) return;

  function hexToRgb(hex) {
    const clean = hex.replace("#", "");
    const num = parseInt(clean, 16);
    return {
      r: (num >> 16) & 255,
      g: (num >> 8) & 255,
      b: num & 255,
    };
  }

  function clamp(v, lo, hi) {
    return v < lo ? lo : v > hi ? hi : v;
  }

  function lerp(a, b, t) {
    return a + (b - a) * t;
  }

  function makeBokehSprite(hexCore, hexMid, coreBoost) {
    const size = 32;
    const c = document.createElement("canvas");
    c.width = size;
    c.height = size;
    const ctx = c.getContext("2d");
    const half = size * 0.5;
    const c1 = hexToRgb(hexCore);
    const c2 = hexToRgb(hexMid);
    const g = ctx.createRadialGradient(half, half, 0, half, half, half);
    g.addColorStop(0.0, `rgba(${c1.r}, ${c1.g}, ${c1.b}, ${clamp(0.92 * coreBoost, 0, 1)})`);
    g.addColorStop(0.22, `rgba(${c1.r}, ${c1.g}, ${c1.b}, ${clamp(0.62 * coreBoost, 0, 1)})`);
    g.addColorStop(0.52, `rgba(${c2.r}, ${c2.g}, ${c2.b}, 0.24)`);
    g.addColorStop(0.80, `rgba(${c2.r}, ${c2.g}, ${c2.b}, 0.06)`);
    g.addColorStop(1.0, `rgba(${c2.r}, ${c2.g}, ${c2.b}, 0)`);
    ctx.fillStyle = g;
    ctx.fillRect(0, 0, size, size);
    return c;
  }

  function makeCausticBeamSprite(hexColor) {
    const size = 128;
    const c = document.createElement("canvas");
    c.width = size;
    c.height = size;
    const ctx = c.getContext("2d");
    const rgb = hexToRgb(hexColor);

    const hGrad = ctx.createLinearGradient(0, 0, size, 0);
    hGrad.addColorStop(0.0, `rgba(${rgb.r}, ${rgb.g}, ${rgb.b}, 0)`);
    hGrad.addColorStop(0.28, `rgba(${rgb.r}, ${rgb.g}, ${rgb.b}, 0.14)`);
    hGrad.addColorStop(0.5, `rgba(${rgb.r}, ${rgb.g}, ${rgb.b}, 0.34)`);
    hGrad.addColorStop(0.72, `rgba(${rgb.r}, ${rgb.g}, ${rgb.b}, 0.14)`);
    hGrad.addColorStop(1.0, `rgba(${rgb.r}, ${rgb.g}, ${rgb.b}, 0)`);
    ctx.fillStyle = hGrad;
    ctx.fillRect(0, 0, size, size);

    ctx.globalCompositeOperation = "destination-in";
    const vGrad = ctx.createLinearGradient(0, 0, 0, size);
    vGrad.addColorStop(0.0, "rgba(255,255,255,0)");
    vGrad.addColorStop(0.18, "rgba(255,255,255,0.88)");
    vGrad.addColorStop(0.55, "rgba(255,255,255,0.48)");
    vGrad.addColorStop(1.0, "rgba(255,255,255,0)");
    ctx.fillStyle = vGrad;
    ctx.fillRect(0, 0, size, size);

    return c;
  }

  new window.p5((p) => {
    let W = window.innerWidth;
    let H = window.innerHeight;
    let bgBuffer = null;
    let sprites = null;
    let causticSprite = null;

    let jellies = [];
    let wakeDots = [];
    let plankton = [];
    let beams = [];
    let time = 0;

    let isDocHidden = document.hidden;
    let isTargetVisible = true;
    let isUserEnabled = true;
    let isLooping = true;

    function syncLoopState() {
      const shouldRun = isUserEnabled && !isDocHidden && isTargetVisible;
      if (shouldRun && !isLooping) {
        isLooping = true;
        p.loop();
      } else if (!shouldRun && isLooping) {
        isLooping = false;
        p.noLoop();
      }
    }

    function rebuildSprites() {
      sprites = {
        deep: makeBokehSprite(CONFIG.palette.bellMid, CONFIG.palette.bellDeep, 0.75),
        violet: makeBokehSprite(CONFIG.palette.causticColor, CONFIG.palette.bellMid, 0.88),
        magenta: makeBokehSprite(CONFIG.palette.bellRim, CONFIG.palette.bellMid, 0.96),
        pink: makeBokehSprite(CONFIG.palette.spotColor, CONFIG.palette.glowCore, 1.0),
      };
      causticSprite = makeCausticBeamSprite(CONFIG.palette.causticColor);
    }

    function applyPalette(pal) {
      if (!pal) return;
      CONFIG.palette.oceanTop = pal.oceanTop || CONFIG.palette.oceanTop;
      CONFIG.palette.oceanMid = pal.oceanMid || CONFIG.palette.oceanMid;
      CONFIG.palette.oceanDeep = pal.oceanDeep || CONFIG.palette.oceanDeep;
      CONFIG.palette.bellDeep = pal.deep || pal.bellDeep || CONFIG.palette.bellDeep;
      CONFIG.palette.bellMid = pal.mid || pal.bellMid || CONFIG.palette.bellMid;
      CONFIG.palette.bellRim = pal.rim || pal.bellRim || CONFIG.palette.bellRim;
      CONFIG.palette.glowCore = pal.glowCore || CONFIG.palette.glowCore;
      CONFIG.palette.spotColor = pal.spot || pal.spotColor || CONFIG.palette.spotColor;
      CONFIG.palette.causticColor = pal.caustic || pal.causticColor || CONFIG.palette.causticColor;
      mountEl.style.background = CONFIG.palette.oceanDeep;
      rebuildSprites();
      if (bgBuffer) rebuildBackground();
      if (isLooping) p.redraw();
    }

    function setEnabled(enabled) {
      isUserEnabled = !!enabled;
      mountEl.classList.toggle("bg-anim-off", !isUserEnabled);
      syncLoopState();
    }

    function rebuildBackground() {
      bgBuffer = document.createElement("canvas");
      bgBuffer.width = Math.max(1, W);
      bgBuffer.height = Math.max(1, H);
      const bctx = bgBuffer.getContext("2d");

      const grad = bctx.createLinearGradient(0, 0, 0, H);
      grad.addColorStop(0.0, CONFIG.palette.oceanTop);
      grad.addColorStop(0.45, CONFIG.palette.oceanMid);
      grad.addColorStop(1.0, CONFIG.palette.oceanDeep);
      bctx.fillStyle = grad;
      bctx.fillRect(0, 0, W, H);

      const glowRgb = hexToRgb(CONFIG.palette.bellDeep);
      const rad = bctx.createRadialGradient(W * 0.52, H * 0.16, 10, W * 0.52, H * 0.25, Math.max(W, H) * 0.72);
      rad.addColorStop(0, `rgba(${glowRgb.r}, ${glowRgb.g}, ${glowRgb.b}, 0.15)`);
      rad.addColorStop(0.55, `rgba(${glowRgb.r}, ${glowRgb.g}, ${glowRgb.b}, 0.04)`);
      rad.addColorStop(1, "rgba(0,0,0,0)");
      bctx.fillStyle = rad;
      bctx.fillRect(0, 0, W, H);
    }

    function project3D(wx, wy, wz) {
      const fl = CONFIG.depth3D.focalLength;
      const zSafe = Math.max(80, wz);
      const scale = fl / zSafe;
      return {
        x: W * 0.5 + wx * scale,
        y: H * 0.5 + wy * scale,
        scale,
      };
    }

    function depthFogAlpha(z) {
      const t = clamp((z - CONFIG.depth3D.zNear) / (CONFIG.depth3D.zFar - CONFIG.depth3D.zNear), 0, 1);
      return lerp(1.0, 0.36, t);
    }

    function computeJellyBasis(dirX, dirY, dirZ, spin) {
      const len = Math.hypot(dirX, dirY, dirZ) || 1;
      const ax = dirX / len;
      const ay = dirY / len;
      const az = dirZ / len;

      let refX = 0;
      let refY = 0;
      let refZ = 1;
      if (Math.abs(az) > 0.92) {
        refX = 1;
        refZ = 0;
      }

      // right = normalize(cross(ref, axis))
      let rx = refY * az - refZ * ay;
      let ry = refZ * ax - refX * az;
      let rz = refX * ay - refY * ax;
      const rLen = Math.hypot(rx, ry, rz) || 1;
      rx /= rLen;
      ry /= rLen;
      rz /= rLen;

      // fwd = cross(axis, right)
      let fx = ay * rz - az * ry;
      let fy = az * rx - ax * rz;
      let fz = ax * ry - ay * rx;

      const cs = Math.cos(spin);
      const sn = Math.sin(spin);
      const r2x = rx * cs + fx * sn;
      const r2y = ry * cs + fy * sn;
      const r2z = rz * cs + fz * sn;
      const f2x = fx * cs - rx * sn;
      const f2y = fy * cs - ry * sn;
      const f2z = fz * cs - rz * sn;

      return {
        axis: { x: ax, y: ay, z: az },
        right: { x: r2x, y: r2y, z: r2z },
        fwd: { x: f2x, y: f2y, z: f2z },
      };
    }

    function localToWorld(j, basis, lx, ly, lz) {
      // lx: right, ly: along swimming axis (+ = apex, - = tentacles), lz: fwd
      return {
        x: j.x + basis.right.x * lx + basis.axis.x * ly + basis.fwd.x * lz,
        y: j.y + basis.right.y * lx + basis.axis.y * ly + basis.fwd.y * lz,
        z: j.z + basis.right.z * lx + basis.axis.z * ly + basis.fwd.z * lz,
      };
    }

    function buildJellyDots(scale) {
      const dots = [];
      const density = CONFIG.dotDensity;
      const bellR = 46 * scale;
      const bellH = 38 * scale;

      // 1. 360-degree volumetric outer bell dome + scalloped rim
      const latRings = Math.round(13 * density);
      for (let i = 0; i <= latRings; i++) {
        const u = i / latRings; // 0 = apex, 1 = rim
        const thetaLat = u * Math.PI * 0.56;
        const rBase = Math.sin(thetaLat) * bellR;
        const yBase = Math.cos(thetaLat) * bellH - bellH * 0.18;
        const count = Math.max(5, Math.round((7 + u * 26) * density));

        for (let k = 0; k < count; k++) {
          const phi = (k / count) * Math.PI * 2 + (i % 2) * (Math.PI / count) + (Math.random() - 0.5) * 0.16;
          const isRib = Math.abs(Math.sin(phi * 4)) > 0.92;
          const isRim = u > 0.86;
          const scallop = isRim ? 1 + 0.065 * Math.sin(phi * 8) : 1 + 0.025 * Math.sin(phi * 8) * u;
          const jitterR = (Math.random() - 0.5) * 2.8 * scale;
          const jitterY = (Math.random() - 0.5) * 2.0 * scale;

          let tone = "deep";
          let alpha = 0.30 + u * 0.22;
          let size = (9.5 + (1 - u) * 5.0 + Math.random() * 4.5) * CONFIG.dotSize;

          if (isRim) {
            tone = Math.random() < 0.55 ? "pink" : "magenta";
            alpha = 0.58 + Math.random() * 0.28;
            size = (8.5 + Math.random() * 5.0) * CONFIG.dotSize;
          } else if (isRib) {
            tone = "magenta";
            alpha = 0.44 + Math.random() * 0.22;
            size = (9.0 + Math.random() * 4.0) * CONFIG.dotSize;
          } else if (u > 0.52) {
            tone = Math.random() < 0.6 ? "violet" : "magenta";
            alpha = 0.34 + Math.random() * 0.22;
          } else {
            tone = Math.random() < 0.45 ? "violet" : "deep";
          }

          dots.push({
            kind: "bell",
            u,
            phi,
            r: (rBase * scallop) + jitterR,
            y: yBase + jitterY,
            size,
            alpha,
            tone,
            phase: Math.random() * Math.PI * 2,
          });
        }
      }

      // 2. Inner subumbrella glow layer
      const innerCount = Math.round(32 * density);
      for (let i = 0; i < innerCount; i++) {
        const u = 0.18 + Math.random() * 0.68;
        const phi = Math.random() * Math.PI * 2;
        const thetaLat = u * Math.PI * 0.52;
        const r = Math.sin(thetaLat) * bellR * 0.72;
        const y = Math.cos(thetaLat) * bellH * 0.76 - bellH * 0.14;
        dots.push({
          kind: "inner",
          u,
          phi,
          r,
          y,
          size: (12 + Math.random() * 7) * CONFIG.dotSize,
          alpha: 0.26 + Math.random() * 0.2,
          tone: Math.random() < 0.5 ? "violet" : "magenta",
          phase: Math.random() * Math.PI * 2,
        });
      }

      // 3. Glowing 4-leaf clover horseshoe gonads inside bell core
      for (let lobe = 0; lobe < 4; lobe++) {
        const baseAngle = (lobe / 4) * Math.PI * 2 + Math.PI * 0.25;
        const lobeDots = Math.round(10 * density);
        for (let d = 0; d < lobeDots; d++) {
          const t = d / Math.max(1, lobeDots - 1);
          const arcA = baseAngle + (t - 0.5) * 1.15;
          const r = (10 + Math.sin(t * Math.PI) * 11) * scale;
          const y = (12 + Math.sin(t * Math.PI) * 7) * scale;
          dots.push({
            kind: "gonad",
            u: 0.35,
            phi: arcA,
            r,
            y,
            size: (9.5 + Math.random() * 4.5) * CONFIG.dotSize,
            alpha: 0.55 + Math.random() * 0.30,
            tone: Math.random() < 0.65 ? "pink" : "magenta",
            phase: Math.random() * Math.PI * 2,
          });
        }
      }

      return { dots, bellR, bellH };
    }

    function createJelly(index) {
      const zRange = CONFIG.depth3D.zFar - CONFIG.depth3D.zNear;
      const z = CONFIG.depth3D.zNear + ((index + 0.35 + Math.random() * 0.45) / CONFIG.jellyCount) * zRange;
      const halfW = (W * 0.48) * (z / CONFIG.depth3D.focalLength);
      const halfH = (H * 0.48) * (z / CONFIG.depth3D.focalLength);

      const scale = CONFIG.jellyScale * (0.78 + Math.random() * 0.44);
      const { dots, bellR, bellH } = buildJellyDots(scale);

      // Gentle upward-tilted 3D orientation (negative Y is up on screen)
      const tiltX = (Math.random() - 0.5) * 0.65;
      const tiltZ = (Math.random() - 0.5) * 0.45;
      const dirLen = Math.hypot(tiltX, -1, tiltZ);
      const dirX = tiltX / dirLen;
      const dirY = -1 / dirLen;
      const dirZ = tiltZ / dirLen;

      const jelly = {
        x: (Math.random() * 2 - 1) * halfW,
        y: (Math.random() * 2 - 1) * halfH,
        z,
        vx: dirX * 0.2,
        vy: dirY * 0.2,
        vz: dirZ * 0.2,
        dirX,
        dirY,
        dirZ,
        targetDirX: dirX,
        targetDirY: dirY,
        targetDirZ: dirZ,
        spin: Math.random() * Math.PI * 2,
        spinSpeed: (Math.random() - 0.5) * 0.0028,
        scale,
        bellR,
        bellH,
        baseSpeed: lerp(CONFIG.driftSpeed.min, CONFIG.driftSpeed.max, Math.random()),
        pulsePhase: Math.random() * Math.PI * 2,
        pulseSpeed: lerp(CONFIG.pulseSpeed.min, CONFIG.pulseSpeed.max, Math.random()),
        wanderSeed: Math.random() * 1000,
        dots,
        oralArms: [],
        tentacles: [],
      };

      const basis = computeJellyBasis(jelly.dirX, jelly.dirY, jelly.dirZ, jelly.spin);

      // Build frilly 3D oral arms
      const oralSegs = 11;
      const oralStep = 10.5 * scale;
      for (let a = 0; a < CONFIG.oralArmCount; a++) {
        const angle = (a / CONFIG.oralArmCount) * Math.PI * 2 + 0.35;
        const anchorR = bellR * 0.24;
        const anchor = localToWorld(jelly, basis, Math.cos(angle) * anchorR, -bellH * 0.1, Math.sin(angle) * anchorR);
        const pts = [];
        for (let s = 0; s < oralSegs; s++) {
          pts.push({
            x: anchor.x - basis.axis.x * s * oralStep,
            y: anchor.y - basis.axis.y * s * oralStep,
            z: anchor.z - basis.axis.z * s * oralStep,
          });
        }
        jelly.oralArms.push({
          angle,
          anchorR,
          step: oralStep,
          phase: Math.random() * Math.PI * 2,
          pts,
        });
      }

      // Build long fluid 3D tentacles around bell rim
      const tentSegs = CONFIG.tentacleSegments;
      for (let t = 0; t < CONFIG.tentacleCount; t++) {
        const angle = (t / CONFIG.tentacleCount) * Math.PI * 2 + (Math.random() - 0.5) * 0.14;
        const anchorR = bellR * (0.78 + Math.random() * 0.16);
        const step = (9.2 + Math.random() * 3.6) * scale;
        const anchor = localToWorld(jelly, basis, Math.cos(angle) * anchorR, -bellH * 0.2, Math.sin(angle) * anchorR);
        const pts = [];
        for (let s = 0; s < tentSegs; s++) {
          pts.push({
            x: anchor.x - basis.axis.x * s * step,
            y: anchor.y - basis.axis.y * s * step,
            z: anchor.z - basis.axis.z * s * step,
          });
        }
        jelly.tentacles.push({
          angle,
          anchorR,
          step,
          phase: Math.random() * Math.PI * 2,
          waveAmp: (0.45 + Math.random() * 0.45) * scale,
          pts,
        });
      }

      return jelly;
    }

    function updateChain3D(pts, anchor, stepLen, axis, phase, waveAmp, t) {
      pts[0].x = anchor.x;
      pts[0].y = anchor.y;
      pts[0].z = anchor.z;

      for (let i = 1; i < pts.length; i++) {
        const prev = pts[i - 1];
        const cur = pts[i];
        const frac = i / pts.length;

        // Gentle trailing drag + organic 3D ocean sway
        const swayX = Math.sin(t * 0.72 + phase + i * 0.28) * waveAmp * (0.35 + frac * 1.15);
        const swayZ = Math.cos(t * 0.58 + phase * 1.3 + i * 0.24) * waveAmp * (0.35 + frac * 1.15);
        cur.x += (-axis.x * 0.12 + swayX * 0.18);
        cur.y += (-axis.y * 0.12 + 0.06);
        cur.z += (-axis.z * 0.12 + swayZ * 0.18);

        // Segment distance constraint
        const dx = cur.x - prev.x;
        const dy = cur.y - prev.y;
        const dz = cur.z - prev.z;
        const dist = Math.hypot(dx, dy, dz) || 0.0001;
        cur.x = prev.x + (dx / dist) * stepLen;
        cur.y = prev.y + (dy / dist) * stepLen;
        cur.z = prev.z + (dz / dist) * stepLen;
      }

      // Laplacian smoothing pass for silky fluid curves
      for (let i = 1; i < pts.length - 1; i++) {
        pts[i].x = pts[i].x * 0.80 + (pts[i - 1].x + pts[i + 1].x) * 0.10;
        pts[i].y = pts[i].y * 0.80 + (pts[i - 1].y + pts[i + 1].y) * 0.10;
        pts[i].z = pts[i].z * 0.80 + (pts[i - 1].z + pts[i + 1].z) * 0.10;
      }
    }

    function updateJelly(j) {
      j.pulsePhase += j.pulseSpeed;
      j.spin += j.spinSpeed;

      // Asymmetric meditative jellyfish contraction pulse
      const rawSin = Math.sin(j.pulsePhase);
      const contraction = Math.pow(Math.max(0, rawSin), 1.6);
      const thrust = j.baseSpeed * (0.48 + contraction * 1.35);

      // Slow organic 3D wandering direction
      const nX = (p.noise(j.wanderSeed, time * 0.09) - 0.5) * 1.15;
      const nY = -0.78 + (p.noise(j.wanderSeed + 41, time * 0.08) - 0.5) * 0.95;
      const nZ = (p.noise(j.wanderSeed + 83, time * 0.08) - 0.5) * 0.85;

      let steerX = nX;
      let steerY = nY;
      let steerZ = nZ;

      // Soft 6-wall perspective frustum steering
      const zRatio = j.z / CONFIG.depth3D.focalLength;
      const limX = (W * 0.44) * zRatio;
      const limY = (H * 0.42) * zRatio;

      if (j.x > limX) steerX -= ((j.x - limX) / (limX * 0.45 + 40)) * 1.4;
      if (j.x < -limX) steerX += ((-limX - j.x) / (limX * 0.45 + 40)) * 1.4;
      if (j.y > limY) steerY -= ((j.y - limY) / (limY * 0.45 + 40)) * 1.5;
      if (j.y < -limY) steerY += ((-limY - j.y) / (limY * 0.45 + 40)) * 1.5;
      if (j.z > CONFIG.depth3D.zFar - 90) steerZ -= ((j.z - (CONFIG.depth3D.zFar - 90)) / 130) * 1.2;
      if (j.z < CONFIG.depth3D.zNear + 90) steerZ += (((CONFIG.depth3D.zNear + 90) - j.z) / 130) * 1.2;

      const sLen = Math.hypot(steerX, steerY, steerZ) || 1;
      j.targetDirX = steerX / sLen;
      j.targetDirY = steerY / sLen;
      j.targetDirZ = steerZ / sLen;

      j.dirX = lerp(j.dirX, j.targetDirX, 0.012);
      j.dirY = lerp(j.dirY, j.targetDirY, 0.012);
      j.dirZ = lerp(j.dirZ, j.targetDirZ, 0.012);
      const dLen = Math.hypot(j.dirX, j.dirY, j.dirZ) || 1;
      j.dirX /= dLen;
      j.dirY /= dLen;
      j.dirZ /= dLen;

      j.vx = lerp(j.vx, j.dirX * thrust, 0.045);
      j.vy = lerp(j.vy, j.dirY * thrust, 0.045);
      j.vz = lerp(j.vz, j.dirZ * thrust, 0.045);

      j.x += j.vx;
      j.y += j.vy;
      j.z = clamp(j.z + j.vz, CONFIG.depth3D.zNear * 0.82, CONFIG.depth3D.zFar * 1.12);

      const basis = computeJellyBasis(j.dirX, j.dirY, j.dirZ, j.spin);
      const radialPulse = 1 - contraction * 0.21;
      const heightPulse = 1 + contraction * 0.14;

      // Update oral arms
      for (let a = 0; a < j.oralArms.length; a++) {
        const arm = j.oralArms[a];
        const r = arm.anchorR * radialPulse;
        const anchor = localToWorld(j, basis, Math.cos(arm.angle) * r, -j.bellH * 0.10 * heightPulse, Math.sin(arm.angle) * r);
        updateChain3D(arm.pts, anchor, arm.step, basis.axis, arm.phase, 0.6 * j.scale, time);
      }

      // Update rim tentacles
      for (let t = 0; t < j.tentacles.length; t++) {
        const tent = j.tentacles[t];
        const r = tent.anchorR * radialPulse;
        const anchor = localToWorld(j, basis, Math.cos(tent.angle) * r, -j.bellH * 0.20 * heightPulse, Math.sin(tent.angle) * r);
        updateChain3D(tent.pts, anchor, tent.step, basis.axis, tent.phase, tent.waveAmp, time);
      }

      // Spawn subtle glowing bokeh wake dots
      if (wakeDots.length < CONFIG.maxWakeDots && Math.random() < CONFIG.wakeSpawnChance) {
        const pickTent = j.tentacles[Math.floor(Math.random() * j.tentacles.length)];
        const segIdx = Math.random() < 0.5 ? 2 : Math.floor(pickTent.pts.length * (0.45 + Math.random() * 0.5));
        const src = pickTent.pts[Math.min(segIdx, pickTent.pts.length - 1)];
        wakeDots.push({
          x: src.x + (Math.random() - 0.5) * 6,
          y: src.y + (Math.random() - 0.5) * 6,
          z: src.z + (Math.random() - 0.5) * 6,
          vx: (Math.random() - 0.5) * 0.08,
          vy: (Math.random() - 0.5) * 0.08 - 0.03,
          vz: (Math.random() - 0.5) * 0.08,
          size: (7 + Math.random() * 8) * j.scale * CONFIG.dotSize,
          life: 1.0,
          decay: 0.005 + Math.random() * 0.005,
          tone: Math.random() < 0.5 ? "pink" : "magenta",
        });
      }

      j.state = { basis, contraction, radialPulse, heightPulse };
    }

    function drawBokeh(ctx, sprite, sx, sy, diam, alpha) {
      if (alpha <= 0.008 || diam <= 0.8) return;
      if (sx + diam < -30 || sx - diam > W + 30 || sy + diam < -30 || sy - diam > H + 30) return;
      ctx.globalAlpha = alpha > 1 ? 1 : alpha;
      ctx.drawImage(sprite, sx - diam * 0.5, sy - diam * 0.5, diam, diam);
    }

    function drawJelly(ctx, j, halfW, halfH, fl) {
      const { basis, contraction, radialPulse, heightPulse } = j.state;
      const fog = depthFogAlpha(j.z) * CONFIG.glowIntensity;
      const jx = j.x, jy = j.y, jz = j.z;
      const rx = basis.right.x, ry = basis.right.y, rz = basis.right.z;
      const ax = basis.axis.x, ay = basis.axis.y, az = basis.axis.z;
      const fx = basis.fwd.x, fy = basis.fwd.y, fz = basis.fwd.z;
      const cScale = fl / (jz > 80 ? jz : 80);

      // Soft ambient volumetric halo behind bell
      drawBokeh(
        ctx,
        sprites.deep,
        halfW + jx * cScale,
        halfH + jy * cScale,
        j.bellR * 4.4 * cScale,
        0.22 * fog * (0.85 + contraction * 0.25)
      );

      // 1. Trailing 3D fluid tentacles
      const dotSizeMult = j.scale * CONFIG.dotSize;
      for (let t = 0; t < j.tentacles.length; t++) {
        const tent = j.tentacles[t];
        const pts = tent.pts;
        const pLen = pts.length;
        for (let i = 1; i < pLen; i++) {
          const frac = i / pLen;
          const pt = pts[i];
          const pScale = fl / (pt.z > 80 ? pt.z : 80);
          const shimmer = 0.78 + 0.22 * Math.sin(time * 2.1 + tent.phase - i * 0.45);
          const diam = (10.2 - frac * 7.2) * dotSizeMult * pScale;
          const alpha = (1 - frac) * (1 - frac * 0.3) * 0.46 * shimmer * fog;
          const spr = frac < 0.35 ? sprites.magenta : (i % 3 === 0 ? sprites.pink : sprites.violet);
          drawBokeh(ctx, spr, halfW + pt.x * pScale, halfH + pt.y * pScale, diam, alpha);
        }
      }

      // 2. Frilly 3D oral arms
      for (let a = 0; a < j.oralArms.length; a++) {
        const arm = j.oralArms[a];
        const pts = arm.pts;
        const pLen = pts.length;
        for (let i = 1; i < pLen; i++) {
          const frac = i / pLen;
          const pt = pts[i];
          const ruffleAngle = time * 1.4 + arm.phase + i * 0.85;
          const ruffleR = (5.4 * (1 - frac * 0.65)) * j.scale;
          const cR = Math.cos(ruffleAngle) * ruffleR;
          const sR = Math.sin(ruffleAngle) * ruffleR;
          const wx = pt.x + rx * cR + fx * sR;
          const wy = pt.y + ry * cR + fy * sR;
          const wz = pt.z + rz * cR + fz * sR;

          const pScale = fl / (wz > 80 ? wz : 80);
          const diam = (14.2 - frac * 8.6) * dotSizeMult * pScale;
          const alpha = (1 - frac) * 0.48 * fog;
          drawBokeh(ctx, i % 2 === 0 ? sprites.pink : sprites.magenta, halfW + wx * pScale, halfH + wy * pScale, diam, alpha);
        }
      }

      // 3. 3D Volumetric bell dome + inner glow + 4-leaf gonads
      const waveLag = Math.sin(j.pulsePhase - 0.55);
      const rimLagPos = waveLag > 0 ? waveLag * 0.16 : 0;
      const invBellR = 1 / (j.bellR + 1);
      const dots = j.dots;
      for (let i = 0; i < dots.length; i++) {
        const d = dots[i];
        let rScale = radialPulse;
        if (d.kind === "bell") {
          const rimWave = 1 - rimLagPos * d.u * d.u;
          rScale = (1 + contraction * 0.04) + (radialPulse * rimWave - (1 + contraction * 0.04)) * d.u;
        }

        const rEff = d.r * rScale;
        const lx = Math.cos(d.phi) * rEff;
        const ly = d.y * heightPulse;
        const lz = Math.sin(d.phi) * rEff;
        const wx = jx + rx * lx + ax * ly + fx * lz;
        const wy = jy + ry * lx + ay * ly + fy * lz;
        const wz = jz + rz * lx + az * ly + fz * lz;

        const pScale = fl / (wz > 80 ? wz : 80);
        let depthBoost = 0.84 + (jz - wz) * invBellR * 0.24;
        if (depthBoost < 0.56) depthBoost = 0.56;
        else if (depthBoost > 1.18) depthBoost = 1.18;
        const pulseGlow = d.kind === "gonad" ? (0.86 + contraction * 0.34) : 0.94;

        drawBokeh(ctx, sprites[d.tone], halfW + wx * pScale, halfH + wy * pScale, d.size * pScale, d.alpha * depthBoost * pulseGlow * fog);
      }
    }

    function initScene() {
      jellies = [];
      for (let i = 0; i < CONFIG.jellyCount; i++) {
        jellies.push(createJelly(i));
      }

      plankton = [];
      for (let i = 0; i < CONFIG.planktonCount; i++) {
        const z = lerp(CONFIG.depth3D.zNear * 0.9, CONFIG.depth3D.zFar * 1.15, Math.random());
        const zr = z / CONFIG.depth3D.focalLength;
        plankton.push({
          x: (Math.random() * 2 - 1) * W * 0.65 * zr,
          y: (Math.random() * 2 - 1) * H * 0.65 * zr,
          z,
          vy: -(0.04 + Math.random() * 0.12),
          vx: (Math.random() - 0.5) * 0.06,
          size: (2.8 + Math.random() * 5.2) * CONFIG.dotSize,
          phase: Math.random() * Math.PI * 2,
          tone: Math.random() < 0.45 ? "pink" : "violet",
        });
      }

      beams = [];
      const beamCount = 4;
      for (let i = 0; i < beamCount; i++) {
        beams.push({
          xFrac: 0.12 + (i / (beamCount - 1)) * 0.76 + (Math.random() - 0.5) * 0.08,
          width: 150 + Math.random() * 190,
          angle: -0.24 + (Math.random() - 0.5) * 0.16,
          speed: 0.18 + Math.random() * 0.18,
          phase: Math.random() * Math.PI * 2,
          alpha: 0.032 + Math.random() * 0.038,
        });
      }
    }

    p.setup = () => {
      W = window.innerWidth;
      H = window.innerHeight;
      p.pixelDensity(Math.min(window.devicePixelRatio || 1, CONFIG.maxPixelDensity));
      p.createCanvas(W, H);
      p.frameRate(60);

      const pending = window.__BG_ANIM_PENDING__;
      if (pending && pending.palette) {
        applyPalette(pending.palette);
      } else {
        rebuildSprites();
      }

      rebuildBackground();
      initScene();

      window.__BG_ANIM__ = {
        setPalette: applyPalette,
        setEnabled,
      };
      if (pending && typeof pending.enabled === "boolean") {
        setEnabled(pending.enabled);
      }

      document.addEventListener("visibilitychange", () => {
        isDocHidden = document.hidden;
        syncLoopState();
      });

      const targetEl = document.querySelector(CONFIG.targetSelector);
      if (targetEl && typeof window.IntersectionObserver !== "undefined") {
        const io = new IntersectionObserver(
          (entries) => {
            isTargetVisible = entries.some((e) => e.isIntersecting);
            syncLoopState();
          },
          { threshold: 0.01 }
        );
        io.observe(targetEl);
      }
    };

    p.windowResized = () => {
      W = window.innerWidth;
      H = window.innerHeight;
      p.pixelDensity(Math.min(window.devicePixelRatio || 1, CONFIG.maxPixelDensity));
      p.resizeCanvas(W, H);
      rebuildBackground();
    };

    p.draw = () => {
      if (!isUserEnabled) return;
      time += 0.016;
      const ctx = p.drawingContext;

      // 1. Cached deep purplish-black ocean background
      ctx.globalCompositeOperation = "source-over";
      ctx.globalAlpha = 1;
      ctx.drawImage(bgBuffer, 0, 0, W, H);

      // 2. Soft feathered volumetric violet light beams
      ctx.globalCompositeOperation = "lighter";
      for (let i = 0; i < beams.length; i++) {
        const b = beams[i];
        const sway = Math.sin(time * b.speed + b.phase) * 42;
        const bx = b.xFrac * W + sway;
        const pulse = 0.7 + 0.3 * Math.sin(time * b.speed * 0.7 + b.phase);
        ctx.save();
        ctx.translate(bx, -H * 0.08);
        ctx.rotate(b.angle + Math.sin(time * 0.14 + b.phase) * 0.03);
        ctx.globalAlpha = b.alpha * pulse * CONFIG.glowIntensity;
        ctx.drawImage(causticSprite, -b.width * 0.5, 0, b.width, H * 1.18);
        ctx.restore();
      }

      // 3. 3D Parallax bioluminescent plankton
      for (let i = 0; i < plankton.length; i++) {
        const pk = plankton[i];
        pk.x += pk.vx + Math.sin(time * 0.4 + pk.phase) * 0.05;
        pk.y += pk.vy;
        const zr = pk.z / CONFIG.depth3D.focalLength;
        const boundY = H * 0.62 * zr;
        const boundX = W * 0.62 * zr;
        if (pk.y < -boundY) pk.y = boundY;
        if (pk.x > boundX) pk.x = -boundX;
        if (pk.x < -boundX) pk.x = boundX;

        const pr = project3D(pk.x, pk.y, pk.z);
        const tw = 0.45 + 0.55 * Math.sin(time * 1.6 + pk.phase);
        drawBokeh(ctx, sprites[pk.tone], pr.x, pr.y, pk.size * pr.scale, 0.28 * tw * depthFogAlpha(pk.z));
      }

      // 4. Fading 3D bokeh wake
      for (let i = wakeDots.length - 1; i >= 0; i--) {
        const wd = wakeDots[i];
        wd.x += wd.vx;
        wd.y += wd.vy;
        wd.z += wd.vz;
        wd.life -= wd.decay;
        if (wd.life <= 0) {
          wakeDots.splice(i, 1);
          continue;
        }
        const pr = project3D(wd.x, wd.y, wd.z);
        const alpha = wd.life * wd.life * 0.32 * depthFogAlpha(wd.z) * CONFIG.glowIntensity;
        drawBokeh(ctx, sprites[wd.tone], pr.x, pr.y, wd.size * (0.7 + (1 - wd.life) * 0.6) * pr.scale, alpha);
      }

      // 5. Update & sort jellyfish back-to-front by Z, then draw
      const halfW = W * 0.5;
      const halfH = H * 0.5;
      const fl = CONFIG.depth3D.focalLength;
      for (let i = 0; i < jellies.length; i++) {
        updateJelly(jellies[i]);
      }
      jellies.sort((a, b) => b.z - a.z);
      for (let i = 0; i < jellies.length; i++) {
        drawJelly(ctx, jellies[i], halfW, halfH, fl);
      }

      ctx.globalCompositeOperation = "source-over";
      ctx.globalAlpha = 1;
    };
  }, mountEl);
})();
