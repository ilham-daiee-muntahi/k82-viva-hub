(function initMantaOcean() {
  if (typeof window.p5 === "undefined") return;

  const CONFIG = {
    targetSelector: "main.main",
    mountSelector: "#manta-bg-layer",
    rayCount: 5,
    rayScale: 1.45,
    swimSpeed: { min: 0.28, max: 0.62 },
    wingFlapAmplitude: 0.40,
    wingFlapSpeed: { min: 0.013, max: 0.022 },
    tailLength: 24,
    tailSegmentSpacing: 5.5,
    glowIntensity: 1.0,
    dotDensity: 0.68,
    dotSize: 1.22,
    bodyThickness: 1.0,
    wakeSpawnChance: 0.14,
    maxWakeDots: 75,
    maxPixelDensity: 1,
    planktonCount: 35,
    depth3D: {
      focalLength: 680,
      zNear: 280,
      zFar: 1080
    },
    palette: {
      oceanTop: "#040a12",
      oceanMid: "#02060b",
      oceanDeep: "#010306",
      bodyDark: "#0d2236",
      bodyMid: "#144c6b",
      wingEdge: "#27b8d9",
      glowCore: "#6cf0ff",
      spotColor: "#8bf6ff",
      causticColor: "#2ea8cc"
    }
  };

  const mountEl = document.querySelector(CONFIG.mountSelector);
  if (!mountEl) return;

  function hexToRgb(hex) {
    const clean = hex.replace("#", "");
    const num = parseInt(clean, 16);
    return [(num >> 16) & 255, (num >> 8) & 255, num & 255];
  }

  function wrapAngle(a) {
    while (a > Math.PI) a -= Math.PI * 2;
    while (a < -Math.PI) a += Math.PI * 2;
    return a;
  }

  function cubicAt(p0, p1, p2, p3, t) {
    const mt = 1 - t;
    return (
      mt * mt * mt * p0 +
      3 * mt * mt * t * p1 +
      3 * mt * t * t * p2 +
      t * t * t * p3
    );
  }

  const RGB = {
    bodyDark: hexToRgb(CONFIG.palette.bodyDark),
    bodyMid: hexToRgb(CONFIG.palette.bodyMid),
    wingEdge: hexToRgb(CONFIG.palette.wingEdge),
    glowCore: hexToRgb(CONFIG.palette.glowCore),
    spotColor: hexToRgb(CONFIG.palette.spotColor),
    causticColor: hexToRgb(CONFIG.palette.causticColor)
  };

  function makeBokehSprite(innerRgb, outerRgb) {
    const size = 32;
    const half = size * 0.5;
    const c = document.createElement("canvas");
    c.width = size;
    c.height = size;
    const ctx = c.getContext("2d");
    const g = ctx.createRadialGradient(half, half, 0, half, half, half);
    g.addColorStop(0.0, `rgba(${innerRgb[0]}, ${innerRgb[1]}, ${innerRgb[2]}, 1)`);
    g.addColorStop(0.24, `rgba(${innerRgb[0]}, ${innerRgb[1]}, ${innerRgb[2]}, 0.72)`);
    g.addColorStop(0.55, `rgba(${outerRgb[0]}, ${outerRgb[1]}, ${outerRgb[2]}, 0.24)`);
    g.addColorStop(0.82, `rgba(${outerRgb[0]}, ${outerRgb[1]}, ${outerRgb[2]}, 0.05)`);
    g.addColorStop(1.0, `rgba(${outerRgb[0]}, ${outerRgb[1]}, ${outerRgb[2]}, 0)`);
    ctx.fillStyle = g;
    ctx.fillRect(0, 0, size, size);
    return c;
  }

  function makeCausticBeamSprite(rgb) {
    const size = 128;
    const c = document.createElement("canvas");
    c.width = size;
    c.height = size;
    const ctx = c.getContext("2d");

    // Soft horizontal bell-curve fade so beam edges are completely blurred
    const hGrad = ctx.createLinearGradient(0, 0, size, 0);
    hGrad.addColorStop(0.0, `rgba(${rgb[0]}, ${rgb[1]}, ${rgb[2]}, 0)`);
    hGrad.addColorStop(0.24, `rgba(${rgb[0]}, ${rgb[1]}, ${rgb[2]}, 0.35)`);
    hGrad.addColorStop(0.5, `rgba(${rgb[0]}, ${rgb[1]}, ${rgb[2]}, 1)`);
    hGrad.addColorStop(0.76, `rgba(${rgb[0]}, ${rgb[1]}, ${rgb[2]}, 0.35)`);
    hGrad.addColorStop(1.0, `rgba(${rgb[0]}, ${rgb[1]}, ${rgb[2]}, 0)`);
    ctx.fillStyle = hGrad;
    ctx.fillRect(0, 0, size, size);

    // Multiply by soft vertical fade so top and bottom dissolve seamlessly
    ctx.globalCompositeOperation = "destination-in";
    const vGrad = ctx.createLinearGradient(0, 0, 0, size);
    vGrad.addColorStop(0.0, "rgba(255, 255, 255, 0)");
    vGrad.addColorStop(0.18, "rgba(255, 255, 255, 0.95)");
    vGrad.addColorStop(0.55, "rgba(255, 255, 255, 0.45)");
    vGrad.addColorStop(1.0, "rgba(255, 255, 255, 0)");
    ctx.fillStyle = vGrad;
    ctx.fillRect(0, 0, size, size);

    return c;
  }

  new window.p5((p) => {
    let bgBuffer = null;
    let dotSprites = null;
    let causticSprite = null;
    let rays = [];
    let plankton = [];
    let wakeDots = [];
    let isDocVisible = !document.hidden;
    let isTargetVisible = true;
    let isUserEnabled = true;
    let isLooping = true;

    function rebuildRgb() {
      RGB.bodyDark = hexToRgb(CONFIG.palette.bodyDark);
      RGB.bodyMid = hexToRgb(CONFIG.palette.bodyMid);
      RGB.wingEdge = hexToRgb(CONFIG.palette.wingEdge);
      RGB.glowCore = hexToRgb(CONFIG.palette.glowCore);
      RGB.spotColor = hexToRgb(CONFIG.palette.spotColor);
      RGB.causticColor = hexToRgb(CONFIG.palette.causticColor);
    }

    function applyPalette(pal) {
      if (!pal) return;
      CONFIG.palette.oceanTop = pal.oceanTop || CONFIG.palette.oceanTop;
      CONFIG.palette.oceanMid = pal.oceanMid || CONFIG.palette.oceanMid;
      CONFIG.palette.oceanDeep = pal.oceanDeep || CONFIG.palette.oceanDeep;
      CONFIG.palette.bodyDark = pal.deep || pal.bodyDark || CONFIG.palette.bodyDark;
      CONFIG.palette.bodyMid = pal.mid || pal.bodyMid || CONFIG.palette.bodyMid;
      CONFIG.palette.wingEdge = pal.rim || pal.wingEdge || CONFIG.palette.wingEdge;
      CONFIG.palette.glowCore = pal.glowCore || CONFIG.palette.glowCore;
      CONFIG.palette.spotColor = pal.spot || pal.spotColor || CONFIG.palette.spotColor;
      CONFIG.palette.causticColor = pal.caustic || pal.causticColor || CONFIG.palette.causticColor;
      mountEl.style.background = CONFIG.palette.oceanDeep;
      rebuildRgb();
      buildDotSprites();
      if (p.width > 0 && p.height > 0) buildBgBuffer(p.width, p.height);
      if (isLooping) p.redraw();
    }

    function setEnabled(enabled) {
      isUserEnabled = !!enabled;
      mountEl.classList.toggle("bg-anim-off", !isUserEnabled);
      syncLoop();
    }

    function buildDotSprites() {
      dotSprites = {
        deep: makeBokehSprite(RGB.bodyMid, RGB.bodyDark),
        teal: makeBokehSprite(RGB.wingEdge, RGB.bodyMid),
        cyan: makeBokehSprite(RGB.glowCore, RGB.wingEdge),
        bright: makeBokehSprite(RGB.spotColor, RGB.glowCore)
      };
      causticSprite = makeCausticBeamSprite(RGB.causticColor);
    }

    function buildBgBuffer(w, h) {
      if (bgBuffer) bgBuffer.remove();
      bgBuffer = p.createGraphics(Math.max(1, w), Math.max(1, h));
      bgBuffer.pixelDensity(1);
      const ctx = bgBuffer.drawingContext;

      const vGrad = ctx.createLinearGradient(0, 0, 0, h);
      vGrad.addColorStop(0, CONFIG.palette.oceanTop);
      vGrad.addColorStop(0.45, CONFIG.palette.oceanMid);
      vGrad.addColorStop(1, CONFIG.palette.oceanDeep);
      ctx.fillStyle = vGrad;
      ctx.fillRect(0, 0, w, h);

      const rGrad = ctx.createRadialGradient(
        w * 0.52, h * 0.14, 10,
        w * 0.52, h * 0.28, Math.max(w, h) * 0.78
      );
      rGrad.addColorStop(0, `rgba(${RGB.bodyMid[0]}, ${RGB.bodyMid[1]}, ${RGB.bodyMid[2]}, 0.14)`);
      rGrad.addColorStop(0.45, `rgba(${RGB.bodyDark[0]}, ${RGB.bodyDark[1]}, ${RGB.bodyDark[2]}, 0.06)`);
      rGrad.addColorStop(1, "rgba(0, 0, 0, 0)");
      ctx.fillStyle = rGrad;
      ctx.fillRect(0, 0, w, h);
    }

    function createBodyDots() {
      const dots = [];
      const dens = CONFIG.dotDensity;

      // 1. Cephalic lobes (paired forward-pointing head fins with 3D funnel curl)
      const cephCount = Math.max(6, Math.round(11 * dens));
      for (let i = 0; i < cephCount; i++) {
        const t = i / (cephCount - 1);
        for (const side of [-1, 1]) {
          dots.push({
            kind: "cephalic",
            side,
            t: p.constrain(t + p.random(-0.025, 0.025), 0, 1),
            jx: p.random(-1.1, 1.1),
            jy: p.random(-1.1, 1.1),
            zOff: p.lerp(2.4, -3.2, Math.sin(t * Math.PI)) + p.random(-1.2, 1.2),
            r: p.random(3.4, 5.4),
            alpha: p.random(0.55, 0.88),
            sprite: t > 0.35 && t < 0.78 ? "cyan" : "teal",
            phase: p.random(Math.PI * 2),
            pulseSpeed: p.random(1.2, 2.5)
          });
        }
      }

      // 2. Leading wing edge — rounded hydrofoil nose stippling
      const leadCount = Math.max(14, Math.round(28 * dens));
      for (let i = 0; i < leadCount; i++) {
        const u = i / (leadCount - 1);
        for (const side of [-1, 1]) {
          dots.push({
            kind: "wing",
            side,
            u: p.constrain(u + p.random(-0.015, 0.015), 0, 1),
            v: p.random(0, 0.09),
            zNorm: p.random(-0.45, 0.45),
            r: p.lerp(6.4, 3.8, u) * p.random(0.84, 1.18),
            alpha: p.lerp(0.76, 0.92, u) * p.random(0.82, 1.05),
            sprite: p.random() < 0.24 ? "bright" : (p.random() < 0.72 ? "cyan" : "teal"),
            phase: p.random(Math.PI * 2),
            pulseSpeed: p.random(1.0, 2.4)
          });
        }
      }

      // 3. Trailing wing edge & pelvic curve — softer teal/deep bokeh stippling
      const trailCount = Math.max(12, Math.round(24 * dens));
      for (let i = 0; i < trailCount; i++) {
        const u = i / (trailCount - 1);
        for (const side of [-1, 1]) {
          dots.push({
            kind: "wing",
            side,
            u: p.constrain(u + p.random(-0.018, 0.018), 0, 1),
            v: p.random(0.88, 1.0),
            zNorm: p.random(-0.22, 0.22),
            r: p.lerp(5.8, 3.6, u) * p.random(0.82, 1.16),
            alpha: p.lerp(0.52, 0.72, u) * p.random(0.78, 1.05),
            sprite: p.random() < 0.35 ? "cyan" : (p.random() < 0.75 ? "teal" : "deep"),
            phase: p.random(Math.PI * 2),
            pulseSpeed: p.random(0.9, 2.1)
          });
        }
      }

      // 4. 3D Volumetric fusiform torso — domed dorsal back + pale luminous ventral belly
      const torsoCount = Math.max(24, Math.round(46 * dens));
      for (let i = 0; i < torsoCount; i++) {
        const t = i / (torsoCount - 1);
        // Distribute around full 360-deg body cross-section (theta > 0 dorsal, theta < 0 ventral)
        const theta = p.random(-Math.PI, Math.PI);
        const isVentral = Math.sin(theta) < -0.15;
        const rad = p.random(0.68, 1.04);
        dots.push({
          kind: "torso",
          t: p.constrain(t + p.random(-0.015, 0.015), 0.02, 0.98),
          theta,
          rad,
          r: p.lerp(8.2, 4.6, Math.abs(t - 0.35) * 1.45) * p.random(0.84, 1.18),
          alpha: (isVentral ? 0.84 : 0.68) * p.lerp(1.0, 0.65, Math.abs(t - 0.34)) * p.random(0.82, 1.06),
          sprite: isVentral
            ? (p.random() < 0.35 ? "bright" : "cyan")
            : (p.random() < 0.22 ? "cyan" : (p.random() < 0.68 ? "teal" : "deep")),
          phase: p.random(Math.PI * 2),
          pulseSpeed: p.random(1.0, 2.2)
        });
      }

      // 5. Hydrofoil interior wing stippling — dorsal & ventral surfaces tapering root-to-tip
      const interiorCount = Math.max(28, Math.round(68 * dens));
      for (let i = 0; i < interiorCount; i++) {
        const u = Math.pow(p.random(), 1.25) * 0.88 + 0.05;
        const v = p.random(0.11, 0.89);
        const isBrightSpot = p.random() < 0.14;
        const surfaceSign = p.random() < 0.5 ? 1 : -1;
        const isVentral = surfaceSign < 0;
        for (const side of [-1, 1]) {
          const jitterU = p.constrain(u + p.random(-0.04, 0.04), 0.04, 0.94);
          const jitterV = p.constrain(v + p.random(-0.05, 0.05), 0.09, 0.91);
          dots.push({
            kind: "wing",
            side,
            u: jitterU,
            v: jitterV,
            zNorm: surfaceSign * p.random(0.55, 1.0),
            r: (isBrightSpot ? p.random(4.5, 6.8) : p.lerp(8.2, 4.4, jitterU) * p.random(0.78, 1.22)),
            alpha: isBrightSpot
              ? p.random(0.62, 0.88)
              : p.lerp(isVentral ? 0.54 : 0.42, 0.28, jitterU) * p.random(0.78, 1.14),
            sprite: isBrightSpot
              ? "bright"
              : (isVentral ? (p.random() < 0.42 ? "cyan" : "teal") : (p.random() < 0.42 ? "teal" : "deep")),
            phase: p.random(Math.PI * 2),
            pulseSpeed: p.random(0.8, 2.3)
          });
        }
      }

      return dots;
    }

    function project3D(wx, wy, wz) {
      const { focalLength, zNear, zFar } = CONFIG.depth3D;
      const clampedZ = Math.max(80, wz);
      const persp = focalLength / clampedZ;
      const sx = p.width * 0.5 + wx * persp;
      const sy = p.height * 0.5 + wy * persp;
      const depthFactor = p.constrain(p.map(wz, zFar, zNear, 0, 1), 0, 1);
      return { sx, sy, persp, depthFactor };
    }

    function depthFogAlpha(depthFactor) {
      return p.lerp(0.22, 0.96, Math.pow(depthFactor, 0.85));
    }

    function computeRayBasis(ray) {
      const cp = Math.cos(ray.pitch);
      const sp = Math.sin(ray.pitch);
      const cy = Math.cos(ray.yaw);
      const sy = Math.sin(ray.yaw);

      const fwd = { x: cp * cy, y: sp, z: cp * sy };

      // right0 = normalize(cross(fwd, worldUp)) with worldUp = (0, -1, 0)
      const r0Len = Math.hypot(fwd.z, -fwd.x) || 1;
      const right0 = { x: fwd.z / r0Len, y: 0, z: -fwd.x / r0Len };

      // up0 = cross(right0, fwd)
      const up0 = {
        x: right0.y * fwd.z - right0.z * fwd.y,
        y: right0.z * fwd.x - right0.x * fwd.z,
        z: right0.x * fwd.y - right0.y * fwd.x
      };

      const cr = Math.cos(ray.roll);
      const sr = Math.sin(ray.roll);
      const right = {
        x: right0.x * cr + up0.x * sr,
        y: right0.y * cr + up0.y * sr,
        z: right0.z * cr + up0.z * sr
      };
      const up = {
        x: up0.x * cr - right0.x * sr,
        y: up0.y * cr - right0.y * sr,
        z: up0.z * cr - right0.z * sr
      };

      return { fwd, right, up };
    }

    function localToWorld(ray, basis, lx, ly, lz) {
      return {
        x: ray.x + basis.fwd.x * lx + basis.right.x * ly + basis.up.x * lz,
        y: ray.y + basis.fwd.y * lx + basis.right.y * ly + basis.up.y * lz,
        z: ray.z + basis.fwd.z * lx + basis.right.z * ly + basis.up.z * lz
      };
    }

    function resetTail(ray) {
      const basis = computeRayBasis(ray);
      const segLen = CONFIG.tailSegmentSpacing * ray.size;
      const rootDist = 44 * ray.size;
      const rx = ray.x - basis.fwd.x * rootDist;
      const ry = ray.y - basis.fwd.y * rootDist;
      const rz = ray.z - basis.fwd.z * rootDist;
      ray.tail = [];
      for (let i = 0; i < CONFIG.tailLength; i++) {
        ray.tail.push({
          x: rx - basis.fwd.x * segLen * i,
          y: ry - basis.fwd.y * segLen * i,
          z: rz - basis.fwd.z * segLen * i
        });
      }
    }

    function createRay(index, total) {
      const { focalLength, zNear, zFar } = CONFIG.depth3D;
      const t = total > 1 ? index / (total - 1) : 0.5;
      const z = p.constrain(
        p.lerp(zNear + 90, zFar - 90, t) + p.random(-45, 45),
        zNear + 60,
        zFar - 60
      );
      const halfW = (p.width * 0.42) * (z / focalLength);
      const halfH = (p.height * 0.34) * (z / focalLength);
      const size = CONFIG.rayScale * (window.innerWidth < 700 ? 0.78 : 1.0) * p.random(0.88, 1.14);
      const baseSpeed = p.lerp(CONFIG.swimSpeed.min, CONFIG.swimSpeed.max, p.random(0.25, 0.95)) * 1.18;

      const ray = {
        x: p.random(-halfW, halfW),
        y: p.random(-halfH, halfH),
        z,
        yaw: p.random(-Math.PI, Math.PI),
        pitch: p.random(-0.22, 0.22),
        roll: 0,
        yawVel: 0,
        pitchVel: 0,
        size,
        baseSpeed,
        speed: baseSpeed,
        flapPhase: p.random(Math.PI * 2),
        flapSpeed: p.lerp(CONFIG.wingFlapSpeed.min, CONFIG.wingFlapSpeed.max, p.random()),
        noiseSeedYaw: p.random(1000),
        noiseSeedPitch: p.random(2000, 3000),
        tailWaveSeed: p.random(100),
        bodyDots: createBodyDots(),
        tail: []
      };
      resetTail(ray);
      return ray;
    }

    function createPlankton() {
      const { focalLength, zNear, zFar } = CONFIG.depth3D;
      plankton = [];
      for (let i = 0; i < CONFIG.planktonCount; i++) {
        const z = p.random(zNear, zFar);
        const halfW = (p.width * 0.56) * (z / focalLength);
        const halfH = (p.height * 0.56) * (z / focalLength);
        plankton.push({
          x: p.random(-halfW, halfW),
          y: p.random(-halfH, halfH),
          z,
          r: p.random(1.8, 4.4),
          vx: p.random(-0.14, 0.18),
          vy: p.random(-0.28, -0.06),
          vz: p.random(-0.12, 0.12),
          alpha: p.random(0.16, 0.44),
          phase: p.random(Math.PI * 2),
          sprite: p.random() < 0.45 ? "cyan" : "teal"
        });
      }
    }

    function spawnWakeDot(wx, wy, wz, vx, vy, vz, radius, spriteKey) {
      if (wakeDots.length >= CONFIG.maxWakeDots) wakeDots.shift();
      wakeDots.push({
        x: wx,
        y: wy,
        z: wz,
        vx,
        vy,
        vz,
        r: radius,
        life: 1.0,
        decay: p.random(0.006, 0.012),
        alpha: p.random(0.30, 0.54),
        sprite: spriteKey
      });
    }

    function syncLoop() {
      const shouldRun = isUserEnabled && isDocVisible && isTargetVisible;
      if (shouldRun && !isLooping) {
        isLooping = true;
        p.loop();
      } else if (!shouldRun && isLooping) {
        isLooping = false;
        p.noLoop();
      }
    }

    function updateRay(ray, timeSec) {
      const { focalLength, zNear, zFar } = CONFIG.depth3D;
      const nYaw = p.noise(ray.noiseSeedYaw, timeSec * 0.075) - 0.5;
      const nPitch = p.noise(ray.noiseSeedPitch, timeSec * 0.065) - 0.5;
      let yawForce = nYaw * 0.024;
      let pitchForce = nPitch * 0.014;

      // 3D perspective frustum & depth bounds keep rays swimming smoothly through the volume
      const boundX = (p.width * 0.54) * (ray.z / focalLength);
      const boundY = (p.height * 0.44) * (ray.z / focalLength);
      const zMin = zNear + 60;
      const zMax = zFar - 80;
      const zMid = (zMin + zMax) * 0.5;

      const marginX = Math.max(80, boundX * 0.30);
      const marginY = Math.max(60, boundY * 0.32);
      const marginZ = 140;

      let push = 0;
      if (ray.x < -boundX + marginX) push = Math.max(push, (-boundX + marginX - ray.x) / marginX);
      if (ray.x > boundX - marginX) push = Math.max(push, (ray.x - (boundX - marginX)) / marginX);
      if (ray.y < -boundY + marginY) push = Math.max(push, (-boundY + marginY - ray.y) / marginY);
      if (ray.y > boundY - marginY) push = Math.max(push, (ray.y - (boundY - marginY)) / marginY);
      if (ray.z < zMin + marginZ) push = Math.max(push, (zMin + marginZ - ray.z) / marginZ);
      if (ray.z > zMax - marginZ) push = Math.max(push, (ray.z - (zMax - marginZ)) / marginZ);

      if (push > 0) {
        const clampedPush = Math.min(push, 1.8);
        const tx = -ray.x;
        const ty = -ray.y;
        const tz = zMid - ray.z;
        const targetYaw = Math.atan2(tz, tx);
        const hDist = Math.hypot(tx, tz) || 0.001;
        const targetPitch = p.constrain(Math.atan2(ty, hDist), -0.44, 0.44);

        yawForce += wrapAngle(targetYaw - ray.yaw) * 0.011 * clampedPush;
        pitchForce += (targetPitch - ray.pitch) * 0.012 * clampedPush;
      } else {
        // Gentle buoyancy pull back toward level pitch in open water
        pitchForce += -ray.pitch * 0.004;
      }

      ray.yawVel = p.lerp(ray.yawVel, p.constrain(yawForce, -0.015, 0.015), 0.055);
      ray.pitchVel = p.lerp(ray.pitchVel, p.constrain(pitchForce, -0.009, 0.009), 0.055);

      ray.yaw = wrapAngle(ray.yaw + ray.yawVel);
      ray.pitch = p.constrain(ray.pitch + ray.pitchVel, -0.46, 0.46);
      ray.roll = p.lerp(ray.roll, p.constrain(ray.yawVel * 48, -0.68, 0.68), 0.05);

      // Subtle forward propulsion surge tied to wing flap stroke
      ray.flapPhase += ray.flapSpeed * (1 + Math.abs(ray.roll) * 0.16);
      const strokeBoost = 1 + Math.sin(ray.flapPhase - 0.6) * 0.15;
      ray.speed = ray.baseSpeed * strokeBoost;

      const basis = computeRayBasis(ray);
      ray.x += basis.fwd.x * ray.speed;
      ray.y += basis.fwd.y * ray.speed;
      ray.z = Math.max(140, ray.z + basis.fwd.z * ray.speed);

      // Fluid 3D kinematic tail spine with tangent continuity & traveling 3D S-wave
      const segLen = CONFIG.tailSegmentSpacing * ray.size;
      const rootDist = 44 * ray.size;
      const backX = -basis.fwd.x;
      const backY = -basis.fwd.y;
      const backZ = -basis.fwd.z;
      ray.tail[0].x = ray.x + backX * rootDist;
      ray.tail[0].y = ray.y + backY * rootDist;
      ray.tail[0].z = ray.z + backZ * rootDist;

      const tailLen = ray.tail.length;
      for (let i = 1; i < tailLen; i++) {
        const prev = ray.tail[i - 1];
        const curr = ray.tail[i];
        let dx = curr.x - prev.x;
        let dy = curr.y - prev.y;
        let dz = curr.z - prev.z;
        let dist = Math.hypot(dx, dy, dz) || 0.001;
        let nx = dx / dist;
        let ny = dy / dist;
        let nz = dz / dist;

        // Blend first segment gently toward body backward tangent to avoid a stiff hinge
        if (i === 1) {
          nx = p.lerp(nx, backX, 0.34);
          ny = p.lerp(ny, backY, 0.34);
          nz = p.lerp(nz, backZ, 0.34);
          const nLen = Math.hypot(nx, ny, nz) || 1;
          nx /= nLen;
          ny /= nLen;
          nz /= nLen;
        }

        const ratio = i / (tailLen - 1);
        const waveEnv = Math.pow(ratio, 1.35) * ray.size;
        const vertRipple = (
          Math.sin(ray.flapPhase * 1.12 - i * 0.23 + ray.tailWaveSeed) * 0.95 +
          Math.sin(ray.flapPhase * 1.85 - i * 0.36 + ray.tailWaveSeed * 1.7) * 0.32
        ) * waveEnv;
        const latRipple = Math.sin(ray.flapPhase * 0.78 - i * 0.19 + ray.tailWaveSeed * 2.1) * 0.34 * waveEnv;

        const targetX = prev.x + nx * segLen + basis.up.x * vertRipple + basis.right.x * latRipple;
        const targetY = prev.y + ny * segLen + basis.up.y * vertRipple + basis.right.y * latRipple;
        const targetZ = prev.z + nz * segLen + basis.up.z * vertRipple + basis.right.z * latRipple;
        curr.x = p.lerp(curr.x, targetX, 0.58);
        curr.y = p.lerp(curr.y, targetY, 0.58);
        curr.z = p.lerp(curr.z, targetZ, 0.58);

        // Re-enforce 3D segment spacing so the tail flows without stretching or snapping
        dx = curr.x - prev.x;
        dy = curr.y - prev.y;
        dz = curr.z - prev.z;
        dist = Math.hypot(dx, dy, dz) || 0.001;
        curr.x = prev.x + (dx / dist) * segLen;
        curr.y = prev.y + (dy / dist) * segLen;
        curr.z = prev.z + (dz / dist) * segLen;
      }

      // Single 3D Laplacian smoothing pass for silky liquid curvature
      for (let i = 1; i < tailLen - 1; i++) {
        const prev = ray.tail[i - 1];
        const curr = ray.tail[i];
        const next = ray.tail[i + 1];
        curr.x = p.lerp(curr.x, (prev.x + next.x) * 0.5, 0.2);
        curr.y = p.lerp(curr.y, (prev.y + next.y) * 0.5, 0.2);
        curr.z = p.lerp(curr.z, (prev.z + next.z) * 0.5, 0.2);
      }

      // Subtle 3D fading bokeh wake shed from flapping wingtips and tail tip
      if (p.random() < CONFIG.wakeSpawnChance) {
        const sc = ray.size;
        if (p.random() < 0.62) {
          const side = p.random() < 0.5 ? -1 : 1;
          const tipWave = Math.sin(ray.flapPhase - 1.45 - 0.45);
          const lz = 48 * CONFIG.wingFlapAmplitude * tipWave * sc;
          const archFactor = 1 - 0.16 * Math.abs(lz / (48 * sc));
          const lx = (-7 + CONFIG.wingFlapAmplitude * 14 * Math.cos(ray.flapPhase - 1.45)) * sc;
          const ly = side * 96 * archFactor * sc;
          const wp = localToWorld(ray, basis, lx, ly, lz);
          spawnWakeDot(
            wp.x + p.random(-3, 3),
            wp.y + p.random(-3, 3),
            wp.z + p.random(-3, 3),
            -basis.fwd.x * 0.12 + p.random(-0.08, 0.08),
            -basis.fwd.y * 0.12 + p.random(-0.08, 0.08),
            -basis.fwd.z * 0.12 + p.random(-0.08, 0.08),
            p.random(2.4, 4.6) * sc * CONFIG.dotSize,
            p.random() < 0.55 ? "cyan" : "teal"
          );
        } else {
          const tip = ray.tail[tailLen - 1];
          spawnWakeDot(
            tip.x + p.random(-2, 2),
            tip.y + p.random(-2, 2),
            tip.z + p.random(-2, 2),
            p.random(-0.12, 0.12),
            p.random(-0.12, 0.12),
            p.random(-0.12, 0.12),
            p.random(1.8, 3.4) * sc * CONFIG.dotSize,
            p.random() < 0.4 ? "bright" : "cyan"
          );
        }
      }
    }

    function drawBokehDot(ctx, spriteKey, x, y, radius, alpha) {
      if (alpha <= 0.01 || radius <= 0.2) return;
      ctx.globalAlpha = Math.min(1, alpha);
      ctx.drawImage(dotSprites[spriteKey], x - radius, y - radius, radius * 2, radius * 2);
    }

    function drawTail(ray, timeSec) {
      const tail = ray.tail;
      const len = tail.length;
      if (len < 3) return;

      const ctx = p.drawingContext;
      const glow = CONFIG.glowIntensity;
      const sc = ray.size * CONFIG.dotSize;

      ctx.save();
      ctx.globalCompositeOperation = "lighter";

      const basis = computeRayBasis(ray);
      const thick = CONFIG.bodyThickness;

      for (let i = 0; i < len; i++) {
        const ratio = i / (len - 1);
        const frac = 1 - ratio;
        if (ratio > 0.72 && i % 2 === 1) continue;

        const pt = tail[i];
        if (pt.z < 85) continue;
        const proj = project3D(pt.x, pt.y, pt.z);
        const dAlpha = depthFogAlpha(proj.depthFactor);
        const pulse = 0.74 + 0.26 * Math.sin(timeSec * 3.2 - i * 0.35 + ray.tailWaveSeed);
        const r = (1.6 + Math.pow(frac, 1.25) * 6.4) * sc * proj.persp;
        const alpha = (0.28 + frac * 0.56) * pulse * dAlpha * glow;
        const spriteKey = ratio > 0.55 ? "cyan" : (i % 3 === 0 ? "cyan" : "teal");
        drawBokehDot(ctx, spriteKey, proj.sx, proj.sy, r, alpha);

        // Muscular 3D tail root volume smoothly tapering out of thick torso
        if (i < 10 && i + 1 < len) {
          const next = tail[i + 1];
          const rootEnv = Math.pow(1 - i / 10, 1.4) * 2.8 * ray.size * thick;
          const sign = i % 2 === 0 ? 1 : -1;
          const mx = (pt.x + next.x) * 0.5 + basis.up.x * rootEnv * sign;
          const my = (pt.y + next.y) * 0.5 + basis.up.y * rootEnv * sign;
          const mz = (pt.z + next.z) * 0.5 + basis.up.z * rootEnv * sign;
          if (mz >= 85) {
            const mProj = project3D(mx, my, mz);
            drawBokehDot(ctx, sign < 0 ? "teal" : "deep", mProj.sx, mProj.sy, r * 0.92, alpha * 0.58);
          }
        }
      }

      ctx.restore();
    }

    function drawMantaBody(ray, timeSec) {
      const basis = computeRayBasis(ray);
      const sc = ray.size;
      const amp = CONFIG.wingFlapAmplitude;
      const thick = CONFIG.bodyThickness;
      const phase = ray.flapPhase;
      const leadShift = amp * 8 * Math.cos(phase);
      const midShift = amp * 12 * Math.cos(phase - 0.85);
      const tipX = -7 + amp * 14 * Math.cos(phase - 1.45);
      const trailShift = amp * 10 * Math.cos(phase - 2.1);

      const dotScale = sc * CONFIG.dotSize;
      const glow = CONFIG.glowIntensity;
      const ctx = p.drawingContext;

      ctx.save();
      ctx.globalCompositeOperation = "lighter";

      for (const d of ray.bodyDots) {
        let lx = 0;
        let ly = 0;
        let lz = 0;

        if (d.kind === "cephalic") {
          const s = d.side;
          const t = d.t;
          if (t < 0.65) {
            const k = t / 0.65;
            lx = cubicAt(34, 37, 45, 46, k);
            ly = s * cubicAt(0, 4, 7, 11, k);
          } else {
            const k = (t - 0.65) / 0.35;
            lx = cubicAt(46, 44, 37, 32, k);
            ly = s * cubicAt(11, 14, 12.5, 15, k);
          }
          lx += d.jx;
          ly += d.jy;
          lz = d.zOff * thick + Math.sin(phase) * 2.5 * amp;
        } else if (d.kind === "torso") {
          const t = d.t;
          const env = Math.sin(Math.pow(t, 0.72) * Math.PI);
          lx = p.lerp(34, -44, t);
          ly = Math.cos(d.theta) * (15.5 * env) * d.rad;
          lz = Math.sin(d.theta) * (9.5 * env * thick) * d.rad + Math.sin(phase - t * 1.6) * 4.5 * amp;
        } else {
          // True 3D hydrofoil wing: vertical flap wave + realistic root-to-tip & chord thickness
          const s = d.side;
          const u = d.u;
          const v = d.v;
          const wingWave = Math.sin(phase - u * 1.45 - v * 0.95);
          const flapZ = Math.pow(u, 1.35) * 48 * amp * wingWave;
          const chordProfile = Math.sin(Math.pow(p.constrain(v, 0.02, 0.98), 0.6) * Math.PI);
          const spanProfile = Math.pow(1 - u, 1.45);
          const halfThick = 8.8 * spanProfile * chordProfile * thick;
          lz = flapZ + d.zNorm * halfThick;
          const archFactor = 1 - 0.16 * Math.abs(flapZ / 48);

          const leadX = cubicAt(32, 24 + leadShift, 10 + midShift, tipX, u);
          const leadY = s * cubicAt(15, 36 * archFactor, 72 * archFactor, 96 * archFactor, u);
          const trailX = cubicAt(-44, -34, -22 + trailShift, tipX, u);
          const trailY = s * cubicAt(0, 16, 42 * archFactor, 96 * archFactor, u);

          lx = p.lerp(leadX, trailX, v);
          ly = p.lerp(leadY, trailY, v);
        }

        const wp = localToWorld(ray, basis, lx * sc, ly * sc, lz * sc);
        if (wp.z < 85) continue;

        const proj = project3D(wp.x, wp.y, wp.z);
        const dAlpha = depthFogAlpha(proj.depthFactor);
        const pulse = 0.72 + 0.28 * Math.sin(timeSec * d.pulseSpeed + d.phase);
        const r = d.r * dotScale * proj.persp * (0.94 + 0.08 * pulse);
        const alpha = d.alpha * pulse * dAlpha * glow;
        drawBokehDot(ctx, d.sprite, proj.sx, proj.sy, r, alpha);
      }

      ctx.restore();
    }

    function updateAndDrawWake() {
      if (!wakeDots.length) return;
      const ctx = p.drawingContext;
      const glow = CONFIG.glowIntensity;
      ctx.save();
      ctx.globalCompositeOperation = "lighter";

      for (let i = wakeDots.length - 1; i >= 0; i--) {
        const w = wakeDots[i];
        w.x += w.vx;
        w.y += w.vy;
        w.z += w.vz;
        w.vx *= 0.985;
        w.vy *= 0.985;
        w.vz *= 0.985;
        w.life -= w.decay;
        if (w.life <= 0 || w.z < 85) {
          wakeDots.splice(i, 1);
          continue;
        }
        const proj = project3D(w.x, w.y, w.z);
        const dAlpha = depthFogAlpha(proj.depthFactor);
        const fade = w.life * w.life;
        const r = w.r * proj.persp * (0.85 + 0.35 * (1 - w.life));
        drawBokehDot(ctx, w.sprite, proj.sx, proj.sy, r, w.alpha * fade * dAlpha * glow);
      }

      ctx.restore();
    }

    function drawCaustics(timeSec) {
      if (!causticSprite) return;
      const ctx = p.drawingContext;
      const baseAlpha = 0.045 * CONFIG.glowIntensity;
      ctx.save();
      ctx.globalCompositeOperation = "lighter";

      for (let i = 0; i < 3; i++) {
        const sway = Math.sin(timeSec * (0.10 + i * 0.035) + i * 2.1);
        const cx = p.width * (0.22 + i * 0.28) + sway * (p.width * 0.07);
        const beamW = p.width * (0.34 + i * 0.06);
        const beamH = p.height * 1.05;
        const tilt = -0.14 + i * 0.06 + sway * 0.06;
        const pulse = 0.78 + 0.22 * Math.sin(timeSec * (0.18 + i * 0.05) + i * 1.7);

        ctx.save();
        ctx.translate(cx, -p.height * 0.08);
        ctx.rotate(tilt);
        ctx.globalAlpha = Math.min(1, baseAlpha * pulse);
        ctx.drawImage(causticSprite, -beamW * 0.5, 0, beamW, beamH);
        ctx.restore();
      }

      ctx.restore();
    }

    function updateAndDrawPlankton(timeSec) {
      const { focalLength, zNear, zFar } = CONFIG.depth3D;
      const ctx = p.drawingContext;
      const glow = CONFIG.glowIntensity;
      ctx.save();
      ctx.globalCompositeOperation = "lighter";
      for (const pt of plankton) {
        pt.x += pt.vx + Math.sin(timeSec * 0.6 + pt.phase) * 0.08;
        pt.y += pt.vy;
        pt.z += pt.vz;

        const halfW = (p.width * 0.58) * (pt.z / focalLength);
        const halfH = (p.height * 0.58) * (pt.z / focalLength);
        if (pt.y < -halfH) { pt.y = halfH; pt.x = p.random(-halfW, halfW); }
        if (pt.x < -halfW) pt.x = halfW;
        if (pt.x > halfW) pt.x = -halfW;
        if (pt.z < zNear) pt.z = zFar;
        if (pt.z > zFar) pt.z = zNear;

        const proj = project3D(pt.x, pt.y, pt.z);
        const dAlpha = depthFogAlpha(proj.depthFactor);
        const twinkle = 0.45 + 0.55 * Math.sin(timeSec * 2.2 + pt.phase);
        drawBokehDot(ctx, pt.sprite, proj.sx, proj.sy, pt.r * proj.persp, pt.alpha * twinkle * dAlpha * glow);
      }
      ctx.restore();
    }

    p.setup = () => {
      p.pixelDensity(Math.min(window.devicePixelRatio || 1, CONFIG.maxPixelDensity));
      const cnv = p.createCanvas(window.innerWidth, window.innerHeight);
      cnv.style("pointer-events", "none");
      const pending = window.__BG_ANIM_PENDING__;
      if (pending && pending.palette) {
        applyPalette(pending.palette);
      } else {
        buildDotSprites();
        buildBgBuffer(p.width, p.height);
      }

      window.__BG_ANIM__ = {
        setPalette: applyPalette,
        setEnabled
      };
      if (pending && typeof pending.enabled === "boolean") {
        setEnabled(pending.enabled);
      }

      rays = [];
      for (let i = 0; i < CONFIG.rayCount; i++) {
        rays.push(createRay(i, CONFIG.rayCount));
      }
      rays.sort((a, b) => b.z - a.z);
      createPlankton();

      document.addEventListener("visibilitychange", () => {
        isDocVisible = !document.hidden;
        syncLoop();
      });

      const targetEl = document.querySelector(CONFIG.targetSelector);
      if (targetEl && "IntersectionObserver" in window) {
        const observer = new IntersectionObserver(
          (entries) => {
            for (const entry of entries) {
              isTargetVisible = entry.isIntersecting;
            }
            syncLoop();
          },
          { threshold: 0 }
        );
        observer.observe(targetEl);
      }

      syncLoop();
    };

    p.windowResized = () => {
      p.pixelDensity(Math.min(window.devicePixelRatio || 1, CONFIG.maxPixelDensity));
      p.resizeCanvas(window.innerWidth, window.innerHeight);
      buildBgBuffer(p.width, p.height);
    };

    p.draw = () => {
      if (!isUserEnabled) return;
      const timeSec = p.millis() * 0.001;
      if (bgBuffer) {
        p.image(bgBuffer, 0, 0, p.width, p.height);
      } else {
        p.background(CONFIG.palette.oceanDeep);
      }

      drawCaustics(timeSec);
      updateAndDrawPlankton(timeSec);
      updateAndDrawWake();

      for (const ray of rays) {
        updateRay(ray, timeSec);
      }
      // Sort back-to-front by 3D depth every frame so nearer rays glide in front of deeper ones
      rays.sort((a, b) => b.z - a.z);

      for (const ray of rays) {
        drawTail(ray, timeSec);
        drawMantaBody(ray, timeSec);
      }
    };
  }, mountEl);
})();
