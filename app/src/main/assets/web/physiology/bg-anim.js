(() => {
  "use strict";

  if (typeof window.p5 === "undefined") return;

  const CONFIG = {
    targetSelector: "main.main",
    mountSelector: "#bg-anim-layer",
    nautilusCount: 5,
    shellScale: 1.32,
    swimSpeed: { min: 0.18, max: 0.36 },
    jetPulseSpeed: { min: 0.018, max: 0.028 },
    spiralGrowth: 0.175,
    spiralTurns: 2.35,
    chamberCount: 14,
    tentacleCount: 14,
    tentacleSegments: 8,
    glowIntensity: 1.0,
    dotDensity: 1.0,
    dotSize: 1.24,
    shellThickness: 1.0,
    wakeSpawnChance: 0.16,
    maxWakeDots: 70,
    maxPixelDensity: 1,
    planktonCount: 35,
    depth3D: {
      focalLength: 680,
      zNear: 300,
      zFar: 1080,
    },
    palette: {
      oceanTop: "#040b1a",
      oceanMid: "#020712",
      oceanDeep: "#010308",
      shellDeep: "#0c214a",
      shellMid: "#1d4ed8",
      shellRim: "#38bdf8",
      glowCore: "#93c5fd",
      spotColor: "#bfdbfe",
      causticColor: "#3b82f6",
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
    g.addColorStop(0.24, `rgba(${c1.r}, ${c1.g}, ${c1.b}, ${clamp(0.60 * coreBoost, 0, 1)})`);
    g.addColorStop(0.54, `rgba(${c2.r}, ${c2.g}, ${c2.b}, 0.24)`);
    g.addColorStop(0.82, `rgba(${c2.r}, ${c2.g}, ${c2.b}, 0.06)`);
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
    vGrad.addColorStop(0.56, "rgba(255,255,255,0.46)");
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

    let nautiluses = [];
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
        deep: makeBokehSprite(CONFIG.palette.shellMid, CONFIG.palette.shellDeep, 0.72),
        cobalt: makeBokehSprite(CONFIG.palette.causticColor, CONFIG.palette.shellMid, 0.88),
        azure: makeBokehSprite(CONFIG.palette.shellRim, CONFIG.palette.causticColor, 0.95),
        ice: makeBokehSprite(CONFIG.palette.spotColor, CONFIG.palette.glowCore, 1.0),
      };
      causticSprite = makeCausticBeamSprite(CONFIG.palette.causticColor);
    }

    function applyPalette(pal) {
      if (!pal) return;
      CONFIG.palette.oceanTop = pal.oceanTop || CONFIG.palette.oceanTop;
      CONFIG.palette.oceanMid = pal.oceanMid || CONFIG.palette.oceanMid;
      CONFIG.palette.oceanDeep = pal.oceanDeep || CONFIG.palette.oceanDeep;
      CONFIG.palette.shellDeep = pal.deep || pal.shellDeep || CONFIG.palette.shellDeep;
      CONFIG.palette.shellMid = pal.mid || pal.shellMid || CONFIG.palette.shellMid;
      CONFIG.palette.shellRim = pal.rim || pal.shellRim || CONFIG.palette.shellRim;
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
      grad.addColorStop(0.48, CONFIG.palette.oceanMid);
      grad.addColorStop(1.0, CONFIG.palette.oceanDeep);
      bctx.fillStyle = grad;
      bctx.fillRect(0, 0, W, H);

      const glowRgb = hexToRgb(CONFIG.palette.shellDeep);
      const rad = bctx.createRadialGradient(W * 0.48, H * 0.14, 10, W * 0.48, H * 0.24, Math.max(W, H) * 0.74);
      rad.addColorStop(0, `rgba(${glowRgb.r}, ${glowRgb.g}, ${glowRgb.b}, 0.34)`);
      rad.addColorStop(0.55, `rgba(${glowRgb.r}, ${glowRgb.g}, ${glowRgb.b}, 0.10)`);
      rad.addColorStop(1, "rgba(0,0,0,0)");
      bctx.fillStyle = rad;
      bctx.fillRect(0, 0, W, H);
    }

    function depthFogAlpha(z) {
      const t = clamp((z - CONFIG.depth3D.zNear) / (CONFIG.depth3D.zFar - CONFIG.depth3D.zNear), 0, 1);
      return lerp(1.0, 0.36, t);
    }

    function computeNautilusBasis(yaw, pitch, roll) {
      const cp = Math.cos(pitch);
      const sp = Math.sin(pitch);
      const cy = Math.cos(yaw);
      const sy = Math.sin(yaw);

      const fwd = { x: cp * cy, y: sp, z: cp * sy };

      let rx = -fwd.z;
      let ry = 0;
      let rz = fwd.x;
      const rLen = Math.hypot(rx, ry, rz) || 1;
      rx /= rLen;
      ry /= rLen;
      rz /= rLen;

      let ux = fwd.y * rz - fwd.z * ry;
      let uy = fwd.z * rx - fwd.x * rz;
      let uz = fwd.x * ry - fwd.y * rx;
      if (uy > 0) {
        ux = -ux; uy = -uy; uz = -uz;
        rx = -rx; ry = -ry; rz = -rz;
      }

      const cr = Math.cos(roll);
      const sr = Math.sin(roll);
      const right = {
        x: rx * cr + ux * sr,
        y: ry * cr + uy * sr,
        z: rz * cr + uz * sr,
      };
      const up = {
        x: ux * cr - rx * sr,
        y: uy * cr - ry * sr,
        z: uz * cr - rz * sr,
      };

      return { fwd, right, up };
    }

    function localToWorld(n, basis, lx, ly, lz) {
      return {
        x: n.x + basis.fwd.x * lx + basis.up.x * ly + basis.right.x * lz,
        y: n.y + basis.fwd.y * lx + basis.up.y * ly + basis.right.y * lz,
        z: n.z + basis.fwd.z * lx + basis.up.z * ly + basis.right.z * lz,
      };
    }

    function buildNautilusGeometry(scale) {
      const dots = [];
      const density = CONFIG.dotDensity;
      const thick = CONFIG.shellThickness;
      const b = CONFIG.spiralGrowth;
      const thetaMin = 0.65;
      const thetaMax = CONFIG.spiralTurns * Math.PI * 2;
      const rMaxCenter = 45 * scale;
      const a = rMaxCenter / Math.exp(b * thetaMax);

      // Clockwise coiling ending at -1.92 rad (-110°):
      // Coiled phragmocone rides dorsally (+ly) & leading (+lx); aperture opens cleanly rear-lower (-lx)
      const angEnd = -1.92;
      const spiralAng = (theta) => angEnd + (thetaMax - theta);

      const apR = a * Math.exp(b * thetaMax);
      const apRad = apR * 0.44;
      const apLat = apR * 0.46 * thick;
      const apCos = Math.cos(angEnd);
      const apSin = Math.sin(angEnd);

      const centX = -4 * scale;
      const centY = -12 * scale;

      // 1. Outer 3D planispiral involute shell tube (~105 larger soft bokeh dots)
      const spiralSteps = Math.round(26 * density);
      for (let i = 0; i <= spiralSteps; i++) {
        const t = i / spiralSteps;
        const theta = lerp(thetaMin, thetaMax, t);
        const R = a * Math.exp(b * theta);
        const rRad = R * 0.44;
        const rLat = R * 0.46 * thick;
        const ang = spiralAng(theta);
        const cosA = Math.cos(ang);
        const sinA = Math.sin(ang);

        const isOuterWhorl = theta > thetaMax - Math.PI * 2;
        const isDorsalStripeZone = isOuterWhorl && sinA > -0.25;
        const isStripe = isDorsalStripeZone && Math.sin(theta * 15.0) > 0.32;

        const ringCount = Math.max(3, Math.round((3 + t * 5) * density));
        for (let k = 0; k < ringCount; k++) {
          const phi = (k / ringCount) * Math.PI * 2 + (i % 2) * (Math.PI / ringCount) + (Math.random() - 0.5) * 0.14;
          const cPhi = Math.cos(phi);
          const sPhi = Math.sin(phi);

          if (!isOuterWhorl && cPhi < -0.25) continue;

          const radialDist = R + rRad * cPhi;
          const jitter = (0.7 + 1.2 * t) * scale;
          const lx = radialDist * cosA - centX + (Math.random() - 0.5) * jitter;
          const ly = radialDist * sinA - centY + (Math.random() - 0.5) * jitter;
          const lz = rLat * sPhi + (Math.random() - 0.5) * jitter;

          const isOuterKeel = cPhi > 0.65;
          const isVentralCountershade = isOuterWhorl && sinA < -0.35 && cPhi > 0.1;

          let tone = "deep";
          let alpha = 0.28 + t * 0.20;
          let size = (8.8 + t * 9.5 + Math.random() * 3.5) * CONFIG.dotSize;

          if (isOuterKeel) {
            tone = isStripe ? "azure" : (Math.random() < 0.48 ? "azure" : "cobalt");
            alpha = 0.46 + t * 0.22;
            size = (9.2 + t * 7.8 + Math.random() * 3.0) * CONFIG.dotSize;
          } else if (isVentralCountershade) {
            tone = Math.random() < 0.45 ? "ice" : "azure";
            alpha = 0.38 + Math.random() * 0.18;
          } else if (isStripe) {
            tone = "cobalt";
            alpha = 0.40 + Math.random() * 0.16;
          } else {
            tone = Math.random() < 0.52 ? "cobalt" : "deep";
          }

          dots.push({
            kind: "shell",
            lx,
            ly,
            lz,
            size,
            alpha,
            tone,
            phase: Math.random() * Math.PI * 2,
          });
        }
      }

      // Aperture center & local axes
      const apCenterX = apR * apCos - centX;
      const apCenterY = apR * apSin - centY;
      const rawOutX = b * apCos + apSin;
      const rawOutY = b * apSin - apCos;
      const outLen = Math.hypot(rawOutX, rawOutY) || 1;
      const outX = rawOutX / outLen;
      const outY = rawOutY / outLen;
      const upX = -apCos;
      const upY = -apSin;

      // 2. Bright nacreous aperture rim (14 dots)
      const rimCount = 14;
      for (let k = 0; k < rimCount; k++) {
        const phi = (k / rimCount) * Math.PI * 2;
        const cPhi = Math.cos(phi);
        const sPhi = Math.sin(phi);
        const sinusCurve = -Math.max(0, cPhi) * 3.8 * scale;
        const radialDist = apR + apRad * cPhi;
        dots.push({
          kind: "rim",
          lx: radialDist * apCos + outX * sinusCurve - centX,
          ly: radialDist * apSin + outY * sinusCurve - centY,
          lz: apLat * sPhi,
          size: (9.5 + Math.random() * 3.5) * CONFIG.dotSize,
          alpha: 0.60 + Math.random() * 0.22,
          tone: k % 2 === 0 ? "ice" : "azure",
          phase: Math.random() * Math.PI * 2,
        });
      }

      // 3. 14 Glowing concavely arched internal chamber septa (~56 dots total)
      const septaStart = 1.7;
      const septaEnd = thetaMax - 2.0;
      const chamberCount = CONFIG.chamberCount;
      for (let c = 0; c < chamberCount; c++) {
        const frac = c / Math.max(1, chamberCount - 1);
        const theta = lerp(septaStart, septaEnd, frac);
        const R = a * Math.exp(b * theta);
        const rRad = R * 0.43;
        const ang = spiralAng(theta);
        const cosA = Math.cos(ang);
        const sinA = Math.sin(ang);
        const tanX = sinA;
        const tanY = -cosA;

        const archSteps = 4;
        for (let uIdx = 0; uIdx < archSteps; uIdx++) {
          const u = (uIdx / (archSteps - 1)) * 1.72 - 0.86;
          const domeBack = -(1 - u * u) * rRad * 0.44;
          const radialDist = R + u * rRad;
          const isEdge = uIdx === 0 || uIdx === archSteps - 1;
          dots.push({
            kind: "septum",
            lx: radialDist * cosA + tanX * domeBack - centX,
            ly: radialDist * sinA + tanY * domeBack - centY,
            lz: 0,
            size: (6.0 + frac * 5.2) * CONFIG.dotSize,
            alpha: (isEdge ? 0.62 : 0.44) * (0.60 + frac * 0.40),
            tone: isEdge ? "ice" : "azure",
            phase: Math.random() * Math.PI * 2,
          });
        }
      }

      // 4. Central Siphuncle spiral cord (18 dots)
      const siphSteps = 18;
      for (let i = 0; i < siphSteps; i++) {
        const frac = i / Math.max(1, siphSteps - 1);
        const theta = lerp(thetaMin, septaEnd, frac);
        const R = a * Math.exp(b * theta);
        const ang = spiralAng(theta);
        dots.push({
          kind: "siphuncle",
          lx: R * Math.cos(ang) - centX,
          ly: R * Math.sin(ang) - centY,
          lz: 0,
          size: (5.2 + frac * 4.4) * CONFIG.dotSize,
          alpha: 0.54 + frac * 0.30,
          tone: "ice",
          phase: Math.random() * Math.PI * 2,
        });
      }

      // 5. Sculpted 3D Hood visor (5 x 4 = 20 dots)
      const hoodLenSteps = 5;
      const hoodLatCount = 4;
      for (let i = 0; i < hoodLenSteps; i++) {
        const u = i / (hoodLenSteps - 1);
        const ext = lerp(-0.08, 1.30, u) * apRad;
        const archY = (0.86 - Math.pow(u, 1.5) * 0.48) * apRad;
        const halfWidth = apLat * (0.94 - u * 0.34);
        const hoodThick = (4.8 * (1 - u * 0.45)) * scale * thick;

        for (let k = 0; k < hoodLatCount; k++) {
          const v = (k / (hoodLatCount - 1)) * 2 - 1;
          const domeDrop = (1 - v * v) * hoodThick * 0.75;
          const isEdge = i === hoodLenSteps - 1 || k === 0 || k === hoodLatCount - 1;
          dots.push({
            kind: "hood",
            lx: apCenterX + outX * ext + upX * (archY + domeDrop),
            ly: apCenterY + outY * ext + upY * (archY + domeDrop),
            lz: v * halfWidth,
            size: (9.5 + (1 - u) * 4.0) * CONFIG.dotSize,
            alpha: isEdge ? 0.58 : 0.44,
            tone: isEdge ? "azure" : "cobalt",
            phase: Math.random() * Math.PI * 2,
          });
        }
      }

      // 6. Soft 3D Head mass (4 rings x 5 = 20 dots)
      const headRings = 4;
      const headRingDots = 5;
      for (let i = 0; i < headRings; i++) {
        const u = i / (headRings - 1);
        const ext = lerp(-0.10, 0.78, u) * apRad;
        const radScale = Math.sin(clamp(0.18 + u * 0.76, 0.05, 0.98) * Math.PI);
        const hVert = apRad * 0.58 * (0.55 + radScale * 0.45);
        const hLat = apLat * 0.76 * (0.55 + radScale * 0.45);

        for (let k = 0; k < headRingDots; k++) {
          const phi = (k / headRingDots) * Math.PI * 2 + i * 0.5;
          const dy = (-0.06 * apRad) + Math.sin(phi) * hVert;
          dots.push({
            kind: "head",
            lx: apCenterX + outX * ext + upX * dy,
            ly: apCenterY + outY * ext + upY * dy,
            lz: Math.cos(phi) * hLat,
            size: 10.2 * CONFIG.dotSize,
            alpha: 0.40,
            tone: k % 2 === 0 ? "azure" : "cobalt",
            phase: Math.random() * Math.PI * 2,
          });
        }
      }

      // 7. Bilateral Pinhole Eyes (6 ring dots + 1 center dot per side = 14 dots)
      const eyeExt = 0.46 * apRad;
      const eyeUp = 0.22 * apRad;
      const eyeLat = 0.80 * apLat;
      const eyeRadius = 4.6 * scale;
      for (const side of [-1, 1]) {
        for (let k = 0; k < 6; k++) {
          const aEye = (k / 6) * Math.PI * 2;
          const ex = eyeExt + Math.cos(aEye) * eyeRadius;
          const ey = eyeUp + Math.sin(aEye) * eyeRadius;
          dots.push({
            kind: "eye",
            lx: apCenterX + outX * ex + upX * ey,
            ly: apCenterY + outY * ex + upY * ey,
            lz: side * (eyeLat + 1.4 * scale),
            size: 5.8 * CONFIG.dotSize,
            alpha: 0.84,
            tone: "ice",
            phase: 0,
          });
        }
        dots.push({
          kind: "eye",
          lx: apCenterX + outX * eyeExt + upX * eyeUp,
          ly: apCenterY + outY * eyeExt + upY * eyeUp,
          lz: side * (eyeLat + 1.6 * scale),
          size: 6.0 * CONFIG.dotSize,
          alpha: 0.36,
          tone: "deep",
          phase: 0,
        });
      }

      // 8. Ventral Hyponome funnel (4 x 3 = 12 dots)
      for (let i = 0; i < 4; i++) {
        const u = i / 3;
        const ext = lerp(0.08, 0.96, u) * apRad;
        const dy = lerp(-0.68, -0.78, u) * apRad;
        const tubeR = lerp(5.0, 2.6, u) * scale * thick;
        for (let k = 0; k < 3; k++) {
          const phi = (k / 3) * Math.PI * 2 + u * 0.8;
          dots.push({
            kind: "hyponome",
            lx: apCenterX + outX * ext + upX * (dy + Math.sin(phi) * tubeR),
            ly: apCenterY + outY * ext + upY * (dy + Math.sin(phi) * tubeR),
            lz: Math.cos(phi) * tubeR,
            size: (7.2 + (1 - u) * 2.5) * CONFIG.dotSize,
            alpha: u > 0.65 ? 0.64 : 0.46,
            tone: u > 0.65 ? "ice" : "azure",
            phase: Math.random() * Math.PI * 2,
          });
        }
      }

      const hyponomeTipLocal = {
        x: apCenterX + outX * (1.02 * apRad) + upX * (-0.79 * apRad),
        y: apCenterY + outY * (1.02 * apRad) + upY * (-0.79 * apRad),
        z: 0,
      };

      // 9. 14 Concentric Circumoral Tentacles: 10 outer digital + 4 inner labial
      const tentacleAnchors = [];
      const outerCount = 10;
      const innerCount = Math.max(2, CONFIG.tentacleCount - outerCount);

      for (let i = 0; i < outerCount; i++) {
        const phi = (i / outerCount) * Math.PI * 2 + 0.15;
        const ext = (0.74 + Math.cos(phi) * 0.08) * apRad;
        const dy = (-0.08 + Math.sin(phi) * 0.44) * apRad;
        tentacleAnchors.push({
          isOuter: true,
          lx: apCenterX + outX * ext + upX * dy,
          ly: apCenterY + outY * ext + upY * dy,
          lz: Math.cos(phi) * 0.68 * apLat,
          spreadUp: Math.sin(phi) * 0.24 - 0.06,
          spreadRight: Math.cos(phi) * 0.28,
          stepLen: (7.2 + Math.random() * 1.6) * scale,
          waveAmp: (0.62 + Math.random() * 0.42) * scale,
        });
      }

      for (let i = 0; i < innerCount; i++) {
        const phi = (i / innerCount) * Math.PI * 2 + 0.5;
        const ext = 0.80 * apRad;
        const dy = (-0.10 + Math.sin(phi) * 0.22) * apRad;
        tentacleAnchors.push({
          isOuter: false,
          lx: apCenterX + outX * ext + upX * dy,
          ly: apCenterY + outY * ext + upY * dy,
          lz: Math.cos(phi) * 0.34 * apLat,
          spreadUp: Math.sin(phi) * 0.14 - 0.05,
          spreadRight: Math.cos(phi) * 0.15,
          stepLen: (4.8 + Math.random() * 1.1) * scale,
          waveAmp: (0.44 + Math.random() * 0.30) * scale,
        });
      }

      const radiusBound = apR * 2.15;
      return { dots, hyponomeTipLocal, tentacleAnchors, radiusBound };
    }

    function updateTentacle3D(pts, ax, ay, az, stepLen, fwd, up, right, spreadUp, spreadRight, phase, waveAmp, t) {
      pts[0].x = ax;
      pts[0].y = ay;
      pts[0].z = az;

      const len = pts.length;
      for (let i = 1; i < len; i++) {
        const prev = pts[i - 1];
        const cur = pts[i];
        const frac = i / len;

        const rippleUp = Math.sin(t * 1.15 + phase + i * 0.52) * waveAmp * (0.30 + frac * 1.15);
        const rippleSide = Math.cos(t * 0.92 + phase * 1.3 + i * 0.44) * waveAmp * (0.28 + frac * 1.05);

        const trailPull = 0.40;
        const fan = (1 - frac * 0.55) * 0.24;
        const uAmt = spreadUp * fan + rippleUp * 0.22;
        const rAmt = spreadRight * fan + rippleSide * 0.22;

        cur.x += -fwd.x * trailPull + up.x * uAmt + right.x * rAmt;
        cur.y += -fwd.y * trailPull + up.y * uAmt + right.y * rAmt + 0.05;
        cur.z += -fwd.z * trailPull + up.z * uAmt + right.z * rAmt;

        const dx = cur.x - prev.x;
        const dy = cur.y - prev.y;
        const dz = cur.z - prev.z;
        const dist = Math.hypot(dx, dy, dz) || 0.0001;
        const inv = stepLen / dist;
        cur.x = prev.x + dx * inv;
        cur.y = prev.y + dy * inv;
        cur.z = prev.z + dz * inv;
      }

      for (let i = 1; i < len - 1; i++) {
        pts[i].x = pts[i].x * 0.80 + (pts[i - 1].x + pts[i + 1].x) * 0.10;
        pts[i].y = pts[i].y * 0.80 + (pts[i - 1].y + pts[i + 1].y) * 0.10;
        pts[i].z = pts[i].z * 0.80 + (pts[i - 1].z + pts[i + 1].z) * 0.10;
      }
    }

    function initTentaclesForNautilus(n, basis) {
      const segs = CONFIG.tentacleSegments;
      n.tentacles = n.geom.tentacleAnchors.map((anc) => {
        const start = localToWorld(n, basis, anc.lx, anc.ly, anc.lz);
        const pts = [];
        for (let s = 0; s < segs; s++) {
          pts.push({
            x: start.x - basis.fwd.x * s * anc.stepLen + basis.up.x * anc.spreadUp * s * anc.stepLen * 0.4 + basis.right.x * anc.spreadRight * s * anc.stepLen * 0.4,
            y: start.y - basis.fwd.y * s * anc.stepLen + basis.up.y * anc.spreadUp * s * anc.stepLen * 0.4 + basis.right.y * anc.spreadRight * s * anc.stepLen * 0.4,
            z: start.z - basis.fwd.z * s * anc.stepLen + basis.up.z * anc.spreadUp * s * anc.stepLen * 0.4 + basis.right.z * anc.spreadRight * s * anc.stepLen * 0.4,
          });
        }
        return {
          anc,
          phase: Math.random() * Math.PI * 2,
          pts,
        };
      });
    }

    function spawnNautilus(index, startOnScreen) {
      const zRange = CONFIG.depth3D.zFar - CONFIG.depth3D.zNear;
      const tierFrac = (index + 0.25 + Math.random() * 0.5) / Math.max(1, CONFIG.nautilusCount);
      const z = CONFIG.depth3D.zNear + clamp(tierFrac, 0.05, 0.95) * zRange;

      const scale = CONFIG.shellScale * (0.80 + Math.random() * 0.40);
      const geom = buildNautilusGeometry(scale);
      const margin = geom.radiusBound * 1.45 + 90;

      const zr = z / CONFIG.depth3D.focalLength;
      const halfW = W * 0.5 * zr;
      const halfH = H * 0.5 * zr;

      const dirSign = startOnScreen ? (index % 2 === 0 ? 1 : -1) : (Math.random() < 0.5 ? 1 : -1);

      let x;
      let y;
      if (startOnScreen && index < CONFIG.nautilusCount - 1) {
        const spread = ((index + 0.5) / Math.max(1, CONFIG.nautilusCount - 1)) * 2 - 1;
        x = spread * halfW * 0.72 + (Math.random() - 0.5) * halfW * 0.22;
        y = (Math.random() * 2 - 1) * halfH * 0.65;
      } else {
        x = -dirSign * (halfW + margin * (0.9 + Math.random() * 0.25));
        y = (Math.random() * 2 - 1) * halfH * 0.80;
      }

      const baseYaw = (dirSign > 0 ? 0 : Math.PI) + (Math.random() - 0.5) * 0.52;
      const pitch = (Math.random() - 0.5) * 0.16;
      const roll = (Math.random() - 0.5) * 0.14;

      const n = {
        index,
        x,
        y,
        z,
        dirSign,
        baseYaw,
        yaw: baseYaw,
        pitch,
        roll,
        speed: lerp(CONFIG.swimSpeed.min, CONFIG.swimSpeed.max, Math.random()),
        pulsePhase: Math.random() * Math.PI * 2,
        pulseSpeed: lerp(CONFIG.jetPulseSpeed.min, CONFIG.jetPulseSpeed.max, Math.random()),
        wanderSeed: Math.random() * 1000,
        scale,
        margin,
        geom,
        basis: null,
        tentacles: [],
      };

      n.basis = computeNautilusBasis(n.yaw, n.pitch, n.roll);
      initTentaclesForNautilus(n, n.basis);
      return n;
    }

    function updateNautilus(n) {
      n.pulsePhase += n.pulseSpeed;

      const rawSin = Math.sin(n.pulsePhase);
      const jet = Math.pow(Math.max(0, rawSin), 1.8);
      const prevYaw = n.yaw;

      const yawDrift = (p.noise(n.wanderSeed, time * 0.05) - 0.5) * 0.44;
      const pitchDrift = (p.noise(n.wanderSeed + 41, time * 0.045) - 0.5) * 0.22;
      const rockPitch = -jet * 0.11 + Math.cos(n.pulsePhase) * 0.03;

      n.yaw = lerp(n.yaw, n.baseYaw + yawDrift, 0.016);
      n.pitch = lerp(n.pitch, clamp(pitchDrift, -0.22, 0.22), 0.016);
      const yawRate = n.yaw - prevYaw;
      n.roll = lerp(n.roll, clamp(yawRate * 14 + Math.sin(time * 0.32 + n.wanderSeed) * 0.09, -0.28, 0.28), 0.025);

      const basis = computeNautilusBasis(n.yaw, n.pitch + rockPitch, n.roll);
      n.basis = basis;

      const step = n.speed * (0.55 + jet * 1.15);
      n.x += basis.fwd.x * step;
      n.y += basis.fwd.y * step + Math.sin(n.pulsePhase - 0.5) * 0.08;
      n.z += basis.fwd.z * step;

      // Update trailing 3D tentacles with zero object allocations
      const fx = basis.fwd.x, fy = basis.fwd.y, fz = basis.fwd.z;
      const ux = basis.up.x, uy = basis.up.y, uz = basis.up.z;
      const rx = basis.right.x, ry = basis.right.y, rz = basis.right.z;

      for (let t = 0; t < n.tentacles.length; t++) {
        const tent = n.tentacles[t];
        const anc = tent.anc;
        const ax = n.x + fx * anc.lx + ux * anc.ly + rx * anc.lz;
        const ay = n.y + fy * anc.lx + uy * anc.ly + ry * anc.lz;
        const az = n.z + fz * anc.lx + uz * anc.ly + rz * anc.lz;
        updateTentacle3D(
          tent.pts,
          ax, ay, az,
          anc.stepLen,
          basis.fwd,
          basis.up,
          basis.right,
          anc.spreadUp,
          anc.spreadRight,
          tent.phase,
          anc.waveAmp,
          time
        );
      }

      // Hyponome jet puffs & subtle trailing wake
      const jetSpawnBoost = jet > 0.35 ? CONFIG.wakeSpawnChance * 1.6 : CONFIG.wakeSpawnChance * 0.45;
      if (wakeDots.length < CONFIG.maxWakeDots && Math.random() < jetSpawnBoost) {
        const fromJet = jet > 0.25 && Math.random() < 0.72;
        if (fromJet) {
          const tip = localToWorld(n, basis, n.geom.hyponomeTipLocal.x, n.geom.hyponomeTipLocal.y, n.geom.hyponomeTipLocal.z);
          const puffSpeed = 0.22 + jet * 0.35;
          wakeDots.push({
            x: tip.x + (Math.random() - 0.5) * 5,
            y: tip.y + (Math.random() - 0.5) * 5,
            z: tip.z + (Math.random() - 0.5) * 5,
            vx: -fx * puffSpeed + (Math.random() - 0.5) * 0.08,
            vy: -fy * puffSpeed - 0.03 + (Math.random() - 0.5) * 0.08,
            vz: -fz * puffSpeed + (Math.random() - 0.5) * 0.08,
            size: (7.5 + Math.random() * 8.0) * n.scale * CONFIG.dotSize,
            life: 1.0,
            decay: 0.008 + Math.random() * 0.0055,
            tone: Math.random() < 0.55 ? "ice" : "azure",
          });
        } else if (n.tentacles.length) {
          const pick = n.tentacles[Math.floor(Math.random() * n.tentacles.length)];
          const tailPt = pick.pts[pick.pts.length - 1];
          wakeDots.push({
            x: tailPt.x + (Math.random() - 0.5) * 4,
            y: tailPt.y + (Math.random() - 0.5) * 4,
            z: tailPt.z + (Math.random() - 0.5) * 4,
            vx: -fx * 0.06 + (Math.random() - 0.5) * 0.05,
            vy: -0.04 + (Math.random() - 0.5) * 0.05,
            vz: (Math.random() - 0.5) * 0.05,
            size: (5.5 + Math.random() * 6.0) * n.scale * CONFIG.dotSize,
            life: 1.0,
            decay: 0.006 + Math.random() * 0.0045,
            tone: "azure",
          });
        }
      }

      const zr = Math.max(120, n.z) / CONFIG.depth3D.focalLength;
      const limX = W * 0.5 * zr + n.margin;
      const limY = H * 0.5 * zr + n.margin;
      const outX = (n.dirSign > 0 && n.x > limX) || (n.dirSign < 0 && n.x < -limX) || Math.abs(n.x) > limX * 1.35;
      const outY = Math.abs(n.y) > limY;
      const outZ = n.z < CONFIG.depth3D.zNear * 0.58 || n.z > CONFIG.depth3D.zFar * 1.35;

      if (outX || outY || outZ) {
        const fresh = spawnNautilus(n.index, false);
        Object.assign(n, fresh);
      }
    }

    function drawBokeh(ctx, sprite, sx, sy, diam, alpha) {
      if (alpha <= 0.008 || diam <= 0.8) return;
      if (sx + diam < -35 || sx - diam > W + 35 || sy + diam < -35 || sy - diam > H + 35) return;
      ctx.globalAlpha = alpha > 1 ? 1 : alpha;
      ctx.drawImage(sprite, sx - diam * 0.5, sy - diam * 0.5, diam, diam);
    }

    // Zero-allocation hot inner loop for 60fps smoothness
    function drawNautilus(ctx, n, halfW, halfH, fl) {
      const basis = n.basis;
      const fog = depthFogAlpha(n.z) * CONFIG.glowIntensity;
      const nx = n.x, ny = n.y, nz = n.z;
      const fx = basis.fwd.x, fy = basis.fwd.y, fz = basis.fwd.z;
      const ux = basis.up.x, uy = basis.up.y, uz = basis.up.z;
      const rx = basis.right.x, ry = basis.right.y, rz = basis.right.z;

      const cScale = fl / (nz > 90 ? nz : 90);
      drawBokeh(
        ctx,
        sprites.deep,
        halfW + nx * cScale,
        halfH + ny * cScale,
        n.geom.radiusBound * 2.4 * cScale,
        0.19 * fog
      );

      // 1. Trailing 3D tentacles
      const dotSizeMult = n.scale * CONFIG.dotSize;
      const tentacles = n.tentacles;
      for (let t = 0; t < tentacles.length; t++) {
        const tent = tentacles[t];
        const pts = tent.pts;
        const pLen = pts.length;
        const isOuter = tent.anc.isOuter;
        const tPhase = tent.phase;
        for (let i = 1; i < pLen; i++) {
          const frac = i / pLen;
          const pt = pts[i];
          const pScale = fl / (pt.z > 90 ? pt.z : 90);
          const sx = halfW + pt.x * pScale;
          const sy = halfH + pt.y * pScale;
          const shimmer = 0.82 + 0.18 * Math.sin(time * 2.0 + tPhase - i * 0.45);
          const baseDiam = isOuter ? (7.4 - frac * 4.4) : (6.0 - frac * 3.4);
          const diam = baseDiam * dotSizeMult * pScale;
          const alpha = (1 - frac) * (isOuter ? 0.54 : 0.42) * shimmer * fog;
          const spr = frac > 0.60 ? sprites.ice : (isOuter ? sprites.azure : sprites.cobalt);
          drawBokeh(ctx, spr, sx, sy, diam, alpha);
        }
      }

      // 2. 3D Volumetric coiled shell + septa + hood + head + eyes + hyponome
      const dots = n.geom.dots;
      const dLen = dots.length;
      const invBound = 1 / (n.geom.radiusBound + 1);
      for (let i = 0; i < dLen; i++) {
        const d = dots[i];
        const lx = d.lx, ly = d.ly, lz = d.lz;
        const wx = nx + fx * lx + ux * ly + rx * lz;
        const wy = ny + fy * lx + uy * ly + ry * lz;
        const wz = nz + fz * lx + uz * ly + rz * lz;

        const pScale = fl / (wz > 90 ? wz : 90);
        const sx = halfW + wx * pScale;
        const sy = halfH + wy * pScale;

        let volShade = 0.84 + (nz - wz) * invBound * 0.28;
        if (volShade < 0.50) volShade = 0.50;
        else if (volShade > 1.24) volShade = 1.24;

        const diam = d.size * pScale;
        const alpha = d.alpha * volShade * fog;
        drawBokeh(ctx, sprites[d.tone], sx, sy, diam, alpha);
      }
    }

    function initScene() {
      nautiluses = [];
      for (let i = 0; i < CONFIG.nautilusCount; i++) {
        nautiluses.push(spawnNautilus(i, true));
      }

      plankton = [];
      for (let i = 0; i < CONFIG.planktonCount; i++) {
        const z = lerp(CONFIG.depth3D.zNear * 0.85, CONFIG.depth3D.zFar * 1.15, Math.random());
        const zr = z / CONFIG.depth3D.focalLength;
        plankton.push({
          x: (Math.random() * 2 - 1) * W * 0.65 * zr,
          y: (Math.random() * 2 - 1) * H * 0.65 * zr,
          z,
          vy: -(0.03 + Math.random() * 0.09),
          vx: (Math.random() - 0.5) * 0.07,
          size: (2.8 + Math.random() * 5.0) * CONFIG.dotSize,
          phase: Math.random() * Math.PI * 2,
          tone: Math.random() < 0.45 ? "ice" : "azure",
        });
      }

      beams = [];
      const beamCount = 4;
      for (let i = 0; i < beamCount; i++) {
        beams.push({
          xFrac: 0.12 + (i / (beamCount - 1)) * 0.76 + (Math.random() - 0.5) * 0.08,
          width: 180 + Math.random() * 210,
          angle: -0.22 + (Math.random() - 0.5) * 0.16,
          speed: 0.16 + Math.random() * 0.16,
          phase: Math.random() * Math.PI * 2,
          alpha: 0.045 + Math.random() * 0.055,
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
      const halfW = W * 0.5;
      const halfH = H * 0.5;
      const fl = CONFIG.depth3D.focalLength;

      // 1. Cached deep sapphire-blue ocean background
      ctx.globalCompositeOperation = "source-over";
      ctx.globalAlpha = 1;
      ctx.drawImage(bgBuffer, 0, 0, W, H);

      // 2. Soft feathered volumetric blue caustic light beams
      ctx.globalCompositeOperation = "lighter";
      for (let i = 0; i < beams.length; i++) {
        const b = beams[i];
        const sway = Math.sin(time * b.speed + b.phase) * 44;
        const bx = b.xFrac * W + sway;
        const pulse = 0.7 + 0.3 * Math.sin(time * b.speed * 0.7 + b.phase);
        ctx.save();
        ctx.translate(bx, -H * 0.08);
        ctx.rotate(b.angle + Math.sin(time * 0.13 + b.phase) * 0.03);
        ctx.globalAlpha = b.alpha * pulse * CONFIG.glowIntensity;
        ctx.drawImage(causticSprite, -b.width * 0.5, 0, b.width, H * 1.18);
        ctx.restore();
      }

      // 3. 3D Parallax plankton
      for (let i = 0; i < plankton.length; i++) {
        const pk = plankton[i];
        pk.x += pk.vx + Math.sin(time * 0.35 + pk.phase) * 0.05;
        pk.y += pk.vy;
        const zr = pk.z / fl;
        const boundY = H * 0.62 * zr;
        const boundX = W * 0.62 * zr;
        if (pk.y < -boundY) pk.y = boundY;
        if (pk.x > boundX) pk.x = -boundX;
        if (pk.x < -boundX) pk.x = boundX;

        const pScale = fl / (pk.z > 90 ? pk.z : 90);
        const tw = 0.45 + 0.55 * Math.sin(time * 1.5 + pk.phase);
        drawBokeh(ctx, sprites[pk.tone], halfW + pk.x * pScale, halfH + pk.y * pScale, pk.size * pScale, 0.28 * tw * depthFogAlpha(pk.z));
      }

      // 4. Fading 3D bokeh hyponome jet puffs & wake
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
        const pScale = fl / (wd.z > 90 ? wd.z : 90);
        const alpha = wd.life * wd.life * 0.32 * depthFogAlpha(wd.z) * CONFIG.glowIntensity;
        drawBokeh(ctx, sprites[wd.tone], halfW + wd.x * pScale, halfH + wd.y * pScale, wd.size * (0.72 + (1 - wd.life) * 0.65) * pScale, alpha);
      }

      // 5. Update live nautiluses, sort back-to-front by Z, and draw
      for (let i = 0; i < nautiluses.length; i++) {
        updateNautilus(nautiluses[i]);
      }
      nautiluses.sort((a, b) => b.z - a.z);
      for (let i = 0; i < nautiluses.length; i++) {
        drawNautilus(ctx, nautiluses[i], halfW, halfH, fl);
      }

      ctx.globalCompositeOperation = "source-over";
      ctx.globalAlpha = 1;
    };
  }, mountEl);
})();
