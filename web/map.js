window.BibleArcMap = (function () {
  "use strict";

  const MAX_ZOOM = 30;
  const FLIGHT_DURATION_MS = 970; // +10% медленнее прежних 880 мс
  const LIVE_HIST_BINS = 3600;
  const GESTURE_INDEX_CAP = 6000;
  const BUCKET_COUNT = 16;
  const HIST_HEIGHT_FRAC = 0.25;
  const MAJOR_BOOKS = new Set([1, 2, 5, 9, 13, 21, 22, 23, 28, 29, 33, 34, 46, 51, 52, 53, 54, 55, 63, 64, 66, 76, 77]);

  function lerpRgb(a, b, t) {
    const k = t < 0 ? 0 : t > 1 ? 1 : t;
    return [
      Math.round(a[0] + (b[0] - a[0]) * k),
      Math.round(a[1] + (b[1] - a[1]) * k),
      Math.round(a[2] + (b[2] - a[2]) * k)
    ];
  }

  function spectrumRgb(d) {
    const v = d < 0 ? 0 : d > 1 ? 1 : d;
    if (v < 0.25) return lerpRgb([255, 110, 199], [179, 102, 255], v / 0.25);
    if (v < 0.55) return lerpRgb([179, 102, 255], [83, 141, 255], (v - 0.25) / 0.30);
    if (v < 0.80) return lerpRgb([83, 141, 255], [40, 214, 232], (v - 0.55) / 0.25);
    return lerpRgb([40, 214, 232], [105, 246, 226], (v - 0.80) / 0.20);
  }

  const BUCKET_RGB = Array.from({ length: BUCKET_COUNT }, (_, i) => spectrumRgb((i + 0.5) / BUCKET_COUNT));
  const BUCKET_CSS_PREFIX = BUCKET_RGB.map((c) => `rgba(${c[0]},${c[1]},${c[2]},`);

  // Детерминированные звёзды
  let seed = 42;
  function rand() {
    seed = (seed * 1664525 + 1013904223) >>> 0;
    return seed / 4294967296;
  }
  const STARS = Array.from({ length: 140 }, () => ({
    x: rand(),
    y: rand(),
    r: 0.7 + rand() * 1.4,
    a: 0.14 + rand() * 0.55
  }));

  let canvas = null;
  let ctx = null;
  let callbacks = null;
  let visible = false;

  let width = 0;
  let height = 0;
  let dpr = 1;

  let prepared = null;
  let subset = null;
  let settledCanvas = null;
  let settledMeta = null;
  let settledFade = 1;
  let fadeRaf = 0;
  let renderTimer = 0;
  let renderGen = 0;
  let drawRaf = 0;

  let filterMode = "ALL";
  let bookFilter = null;
  let threshold = 0.25;
  let isDemo = true;
  let totalRefs = 0;

  let zoom = 1;
  let panX = 0;
  let panY = 0;

  let selectedNode = null;
  let flight = null;
  let flightRaf = 0;
  let flightProg = 0;

  // Жесты (Pointer Events: 1 палец + 2 пальца pinch + мышь)
  const activePointers = new Map();
  let lastTapTime = 0;
  let lastTapX = 0;
  let lastTapY = 0;
  let pointerMoved = false;
  let downX = 0;
  let downY = 0;
  let downTime = 0;
  let prevPinchDist = 0;
  let prevPinchCx = 0;
  let prevPinchCy = 0;

  // DOM-ссылки
  let elStats, elReset, elThresholdBtn, elThresholdPanel, elThresholdSlider, elThresholdVal;
  let elBookBtn, elHint, elCallout, elCalloutTitle, elCalloutCount, elCalloutText, elCalloutList, elCalloutOpen, elCalloutClose;

  function init(cbs) {
    callbacks = cbs;
    canvas = document.getElementById("arc-canvas");
    ctx = canvas.getContext("2d", { alpha: false });

    elStats = document.getElementById("map-stats");
    elReset = document.getElementById("map-reset-btn");
    elThresholdBtn = document.getElementById("map-threshold-btn");
    elThresholdPanel = document.getElementById("map-threshold-panel");
    elThresholdSlider = document.getElementById("map-threshold-slider");
    elThresholdVal = document.getElementById("map-threshold-val");
    elBookBtn = document.getElementById("map-book-btn");
    elHint = document.getElementById("map-hint");
    elCallout = document.getElementById("map-callout");
    elCalloutTitle = document.getElementById("map-callout-title");
    elCalloutCount = document.getElementById("map-callout-count");
    elCalloutText = document.getElementById("map-callout-text");
    elCalloutList = document.getElementById("map-callout-list");
    elCalloutOpen = document.getElementById("map-callout-open");
    elCalloutClose = document.getElementById("map-callout-close");

    document.querySelectorAll(".map-chip[data-mode]").forEach((btn) => {
      btn.addEventListener("click", () => {
        filterMode = btn.dataset.mode;
        document.querySelectorAll(".map-chip[data-mode]").forEach((b) => b.classList.toggle("active", b === btn));
        selectedNode = null;
        hideCallout();
        rebuildSubset();
      });
    });

    elBookBtn.addEventListener("click", () => {
      if (callbacks && callbacks.onOpenBookPicker) callbacks.onOpenBookPicker();
    });
    elReset.addEventListener("click", resetView);
    elThresholdBtn.addEventListener("click", () => {
      elThresholdPanel.classList.toggle("hidden");
    });
    elThresholdSlider.addEventListener("input", () => {
      threshold = Number(elThresholdSlider.value) / 100;
      elThresholdVal.textContent = `${elThresholdSlider.value}%`;
      rebuildSubset();
    });
    elCalloutClose.addEventListener("click", () => {
      selectedNode = null;
      hideCallout();
      requestDraw();
    });
    elCalloutOpen.addEventListener("click", () => {
      if (selectedNode && callbacks) {
        const key = selectedNode.verseKey;
        selectedNode = null;
        hideCallout();
        callbacks.onJumpToVerse(key);
      }
    });

    bindPointerEvents();
    window.addEventListener("resize", () => {
      if (visible) resize();
    });
  }

  function bindPointerEvents() {
    canvas.addEventListener("pointerdown", (e) => {
      if (flight) return;
      canvas.setPointerCapture(e.pointerId);
      activePointers.set(e.pointerId, { x: e.clientX, y: e.clientY });
      if (activePointers.size === 1) {
        pointerMoved = false;
        downX = e.clientX;
        downY = e.clientY;
        downTime = performance.now();
      } else if (activePointers.size === 2) {
        pointerMoved = true;
        const pts = Array.from(activePointers.values());
        prevPinchDist = Math.hypot(pts[1].x - pts[0].x, pts[1].y - pts[0].y);
        prevPinchCx = (pts[0].x + pts[1].x) * 0.5;
        prevPinchCy = (pts[0].y + pts[1].y) * 0.5;
      }
    });

    canvas.addEventListener("pointermove", (e) => {
      if (flight || !activePointers.has(e.pointerId)) return;
      const prev = activePointers.get(e.pointerId);
      activePointers.set(e.pointerId, { x: e.clientX, y: e.clientY });

      if (activePointers.size === 1) {
        const dx = e.clientX - prev.x;
        const dy = e.clientY - prev.y;
        if (Math.hypot(e.clientX - downX, e.clientY - downY) > 7) pointerMoved = true;
        if (pointerMoved) {
          const clamped = clampPan(zoom, panX + dx, panY + dy);
          panX = clamped[0];
          panY = clamped[1];
          onCameraChanged();
        }
      } else if (activePointers.size === 2) {
        const pts = Array.from(activePointers.values());
        const dist = Math.hypot(pts[1].x - pts[0].x, pts[1].y - pts[0].y);
        const cx = (pts[0].x + pts[1].x) * 0.5;
        const cy = (pts[0].y + pts[1].y) * 0.5;
        if (prevPinchDist > 8) {
          const gZoom = dist / prevPinchDist;
          applyZoomAt(cx, cy, zoom * gZoom, cx - prevPinchCx, cy - prevPinchCy);
        }
        prevPinchDist = dist;
        prevPinchCx = cx;
        prevPinchCy = cy;
      }
    });

    function onUp(e) {
      if (!activePointers.has(e.pointerId)) return;
      activePointers.delete(e.pointerId);
      if (activePointers.size < 2) prevPinchDist = 0;
      if (flight) return;

      if (activePointers.size === 0 && !pointerMoved && (performance.now() - downTime) < 350) {
        const now = performance.now();
        const rect = canvas.getBoundingClientRect();
        const tx = e.clientX - rect.left;
        const ty = e.clientY - rect.top;
        if (now - lastTapTime < 300 && Math.hypot(tx - lastTapX, ty - lastTapY) < 32) {
          lastTapTime = 0;
          const nextZ = zoom < 2.4 ? 4 : zoom < 7 ? 10 : zoom < 16 ? 20 : zoom < 26 ? 30 : 1;
          if (nextZ === 1) resetView();
          else applyZoomAt(tx, ty, nextZ, 0, 0);
        } else {
          lastTapTime = now;
          lastTapX = tx;
          lastTapY = ty;
          selectVerseAtX(tx);
        }
      }
    }

    canvas.addEventListener("pointerup", onUp);
    canvas.addEventListener("pointercancel", onUp);

    canvas.addEventListener("wheel", (e) => {
      if (flight) return;
      e.preventDefault();
      const rect = canvas.getBoundingClientRect();
      const factor = e.deltaY < 0 ? 1.18 : 1 / 1.18;
      applyZoomAt(e.clientX - rect.left, e.clientY - rect.top, zoom * factor, 0, 0);
    }, { passive: false });
  }

  function applyZoomAt(sx, sy, targetZoom, dx, dy) {
    const oldZ = zoom;
    const newZ = Math.max(1, Math.min(MAX_ZOOM, targetZoom));
    const ratio = newZ / oldZ;
    const cx = width * 0.5;
    const cy = height * 0.5;
    const rawX = (panX + cx - sx) * ratio + sx - cx + dx;
    const rawY = (panY + cy - sy) * ratio + sy - cy + dy;
    const clamped = clampPan(newZ, rawX, rawY);
    zoom = newZ;
    panX = clamped[0];
    panY = clamped[1];
    onCameraChanged();
  }

  function clampPan(z, rx, ry) {
    if (width <= 0 || height <= 0 || z <= 1.001) return [0, 0];
    const maxPX = width * (z - 1) * 0.54;
    const maxPY = height * (z - 1) * 0.42;
    return [
      Math.max(-maxPX, Math.min(maxPX, rx)),
      Math.max(-maxPY, Math.min(maxPY, ry))
    ];
  }

  function resetView() {
    zoom = 1;
    panX = 0;
    panY = 0;
    onCameraChanged();
  }

  function onCameraChanged() {
    updateHud();
    requestDraw();
    scheduleSettledRender();
  }

  function resize() {
    if (!canvas) return;
    const rect = canvas.parentElement.getBoundingClientRect();
    width = Math.max(100, Math.round(rect.width));
    height = Math.max(100, Math.round(rect.height));
    dpr = Math.min(window.devicePixelRatio || 1, 2);
    canvas.width = Math.round(width * dpr);
    canvas.height = Math.round(height * dpr);
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    settledMeta = null;
    updateHud();
    requestDraw();
    scheduleSettledRender();
  }

  function setData(data) {
    isDemo = !!data.isDemo;
    totalRefs = data.fromKeys.length;
    const n = data.fromKeys.length;
    const book1 = new Uint8Array(n);
    const book2 = new Uint8Array(n);
    const x1 = new Float32Array(n);
    const x2 = new Float32Array(n);
    const minX = new Float32Array(n);
    const maxX = new Float32Array(n);
    const bucket = new Uint8Array(n);
    const boost = new Float32Array(n);
    const invMaxW = 1 / Math.max(1, data.maxWeight);

    for (let i = 0; i < n; i++) {
      const fk = data.fromKeys[i];
      const tk = data.toKeys[i];
      const b1 = Math.max(1, Math.min(77, (fk / 1000000) | 0));
      const b2 = Math.max(1, Math.min(77, (tk / 1000000) | 0));
      book1[i] = b1;
      book2[i] = b2;
      const nx1 = resolveNorm(data, fk, b1);
      const nx2 = resolveNorm(data, tk, b2);
      x1[i] = nx1;
      x2[i] = nx2;
      minX[i] = nx1 < nx2 ? nx1 : nx2;
      maxX[i] = nx1 > nx2 ? nx1 : nx2;
      const span = Math.abs(nx2 - nx1);
      const bi = Math.floor(span * (BUCKET_COUNT - 1));
      bucket[i] = bi < 0 ? 0 : bi >= BUCKET_COUNT ? BUCKET_COUNT - 1 : bi;
      boost[i] = 0.6 + 0.8 * Math.sqrt(data.weights[i] * invMaxW);
    }

    prepared = {
      count: n,
      fromKeys: data.fromKeys,
      toKeys: data.toKeys,
      weights: data.weights,
      book1, book2, x1, x2, minX, maxX, bucket, boost,
      bookStartX: data.bookStartX,
      bookEndX: data.bookEndX,
      maxWeight: data.maxWeight,
      isDemo
    };

    rebuildSubset();
  }

  function resolveNorm(data, key, bookId) {
    const found = data.keyToNormX.get(key);
    if (found !== undefined) return found;
    const ch = Math.max(1, Math.min(150, ((key % 1000000) / 1000) | 0));
    const s = data.bookStartX[bookId];
    const e = data.bookEndX[bookId];
    return s + (e - s) * ((ch - 1) / 150);
  }

  function computeMinWeight() {
    if (!prepared || threshold <= 0.02 || prepared.maxWeight <= 2) return 1;
    return Math.max(1, Math.round(threshold * threshold * prepared.maxWeight * 0.35));
  }

  function matchesFilter(b1, b2) {
    if (bookFilter !== null && b1 !== bookFilter && b2 !== bookFilter) return false;
    const ot1 = b1 <= 50;
    const ot2 = b2 <= 50;
    if (filterMode === "ALL") return true;
    if (filterMode === "OT_NT") return ot1 !== ot2;
    if (filterMode === "OT_OT") return ot1 && ot2;
    return !ot1 && !ot2;
  }

  function rebuildSubset() {
    if (!prepared) return;
    const p = prepared;
    const minW = computeMinWeight();
    const tmp = new Int32Array(Math.min(p.count, GESTURE_INDEX_CAP));
    const bins = new Float32Array(LIVE_HIST_BINS);
    const binIsNt = new Uint8Array(LIVE_HIST_BINS);
    const ntStart = p.bookStartX[51];
    let subLen = 0;
    let totalMatching = 0;

    for (let i = 0; i < p.count; i++) {
      if (!p.isDemo && p.weights[i] < minW) break;
      if (!matchesFilter(p.book1[i], p.book2[i])) continue;
      totalMatching++;
      if (subLen < tmp.length) tmp[subLen++] = i;
      const nx1 = p.x1[i];
      const nx2 = p.x2[i];
      const inc = p.isDemo ? 1 : p.boost[i];
      const bi1 = Math.max(0, Math.min(LIVE_HIST_BINS - 1, Math.round(nx1 * (LIVE_HIST_BINS - 1))));
      const bi2 = Math.max(0, Math.min(LIVE_HIST_BINS - 1, Math.round(nx2 * (LIVE_HIST_BINS - 1))));
      bins[bi1] += inc;
      bins[bi2] += inc;
      if (nx1 >= ntStart) binIsNt[bi1] = 1;
      if (nx2 >= ntStart) binIsNt[bi2] = 1;
    }

    let maxBin = 1;
    for (let b = 0; b < LIVE_HIST_BINS; b++) if (bins[b] > maxBin) maxBin = bins[b];
    const invMax = 1 / maxBin;
    const binColors = new Array(LIVE_HIST_BINS);
    for (let b = 0; b < LIVE_HIST_BINS; b++) {
      const nh = Math.sqrt(bins[b] * invMax);
      bins[b] = nh;
      if (nh > 0.01) {
        const rgb = binIsNt[b]
          ? lerpRgb([66, 197, 255], [255, 216, 168], nh * 0.7)
          : lerpRgb([123, 108, 255], [102, 230, 255], nh * 0.75);
        binColors[b] = `rgba(${rgb[0]},${rgb[1]},${rgb[2]},`;
      }
    }

    subset = {
      indices: subLen === tmp.length ? tmp : tmp.subarray(0, subLen),
      bins,
      binColors,
      totalMatching,
      minW
    };
    settledMeta = null;
    updateHud();
    if (visible) {
      requestDraw();
      scheduleSettledRender();
    }
  }

  function updateHud() {
    if (!elStats) return;
    const parts = [];
    parts.push((isDemo ? "Демо: " : "") + totalRefs.toLocaleString("ru-RU") + " связей");
    if (zoom > 1.05) parts.push(`×${zoom.toFixed(1)}`);
    if (subset && !isDemo) parts.push(`фильтр: ${subset.totalMatching.toLocaleString("ru-RU")}`);
    elStats.textContent = parts.join(" • ");
    elReset.classList.toggle("hidden", zoom <= 1.08);
    elHint.classList.toggle("hidden", !!selectedNode || !!flight || !prepared || zoom > 1.4);
    elBookBtn.textContent = bookFilter ? callbacks.getBookShort(bookFilter) : "Книги";
    elBookBtn.classList.toggle("active", bookFilter !== null);
  }

  function scheduleSettledRender() {
    clearTimeout(renderTimer);
    renderGen++;
    if (!visible || !prepared || !subset || flight || width < 50) return;
    const myGen = renderGen;
    renderTimer = setTimeout(() => startChunkedSettledRender(myGen), 140);
  }

  function startChunkedSettledRender(gen) {
    if (gen !== renderGen || !visible || flight || !prepared || !subset) return;
    const p = prepared;
    const sub = subset;
    const z = zoom;
    const px = panX;
    const py = panY;
    const w = width;
    const h = height;
    const localDpr = dpr;

    const off = document.createElement("canvas");
    off.width = Math.round(w * localDpr);
    off.height = Math.round(h * localDpr);
    const octx = off.getContext("2d");
    octx.setTransform(localDpr, 0, 0, localDpr, 0, 0);

    const padX = w * 0.03;
    const usableW = Math.max(1, w - 2 * padX);
    const horizonY = h * 0.50;
    const maxV = Math.max(80, h * 0.42) * Math.min(z, 4.5);
    const screenHorizonY = (horizonY - h * 0.5) * z + h * 0.5 + py;
    const histH = Math.max(45, h * HIST_HEIGHT_FRAC);
    const scale = usableW * z;
    const origin = (padX - w * 0.5) * z + w * 0.5 + px;

    const drawCap = p.isDemo ? p.count : (z >= 10 ? 6500 : z >= 4 ? 10000 : 16000);
    const segCap = z >= 10 ? 10 : 12;
    const alpha = p.isDemo ? 0.78 : (z >= 10 ? 0.30 : z >= 4 ? 0.21 : 0.13);
    octx.lineWidth = p.isDemo ? 2.4 : (z >= 6 ? 1.15 : 0.95);
    octx.lineCap = "round";

    const binCount = Math.max(220, Math.min(480, Math.round(w / 2.3)));
    const bins = new Float32Array(binCount);
    const binIsNt = new Uint8Array(binCount);
    const ntStart = p.bookStartX[51];
    const binScale = (binCount - 1) / w;

    // 16 пакетных слоёв хранят индексы дуг в пределах чанка (всего 16 stroke на весь чанк!)
    const bucketLists = Array.from({ length: BUCKET_COUNT }, () => []);
    let idx = 0;
    let drawn = 0;
    const CHUNK = 3200;

    function stepChunk() {
      if (gen !== renderGen || !visible || flight) return;
      for (let b = 0; b < BUCKET_COUNT; b++) bucketLists[b].length = 0;

      const end = Math.min(p.count, idx + CHUNK);
      for (; idx < end; idx++) {
        if (!p.isDemo && p.weights[idx] < sub.minW) {
          idx = p.count;
          break;
        }
        if (!matchesFilter(p.book1[idx], p.book2[idx])) continue;
        const nx1 = p.minX[idx];
        const nx2 = p.maxX[idx];
        const left = origin + nx1 * scale;
        const right = origin + nx2 * scale;
        if (right < -16 || left > w + 16) continue

        const inc = p.boost[idx];
        if (left >= 0 && left <= w) {
          const b1 = Math.max(0, Math.min(binCount - 1, Math.floor(left * binScale)));
          bins[b1] += inc;
          if (nx1 >= ntStart) binIsNt[b1] = 1;
        }
        if (right >= 0 && right <= w) {
          const b2 = Math.max(0, Math.min(binCount - 1, Math.floor(right * binScale)));
          bins[b2] += inc;
          if (nx2 >= ntStart) binIsNt[b2] = 1;
        }

        if (drawn < drawCap) {
          const r = (right - left) * 0.5;
          if (r >= 0.8 && screenHorizonY <= h + 20 && screenHorizonY + Math.min(r, maxV) >= -20) {
            bucketLists[p.bucket[idx]].push(idx);
            drawn++;
          }
        }
      }

      // Пакетный stroke по 16 оттенкам радуги
      for (let b = 0; b < BUCKET_COUNT; b++) {
        const list = bucketLists[b];
        if (list.length === 0) continue;
        octx.strokeStyle = BUCKET_CSS_PREFIX[b] + alpha + ")";
        octx.beginPath();
        for (let k = 0; k < list.length; k++) {
          const i = list[k];
          const left = origin + p.minX[i] * scale;
          const right = origin + p.maxX[i] * scale;
          traceArcSubpath(octx, left, right, screenHorizonY, maxV, w, h, segCap);
        }
        octx.stroke();
      }

      if (idx < p.count) {
        setTimeout(stepChunk, 0);
      } else {
        // Рисуем чёткую гистограмму плотности над линией
        if (screenHorizonY > -20 && screenHorizonY < h + histH + 20) {
          let maxBin = 1;
          for (let b = 0; b < binCount; b++) if (bins[b] > maxBin) maxBin = bins[b];
          const invMax = 1 / maxBin;
          octx.lineCap = "round";
          const bw = Math.max(1.2, (w / binCount) * 0.9);
          for (let b = 0; b < binCount; b++) {
            const raw = bins[b];
            if (raw <= 0) continue;
            const nh = Math.sqrt(raw * invMax);
            const x = (b / (binCount - 1)) * w;
            const rgb = binIsNt[b]
              ? lerpRgb([66, 197, 255], [255, 216, 168], nh * 0.7)
              : lerpRgb([123, 108, 255], [102, 230, 255], nh * 0.75);
            octx.strokeStyle = `rgba(${rgb[0]},${rgb[1]},${rgb[2]},${(0.18 + 0.16 * nh).toFixed(2)})`;
            octx.lineWidth = bw * 2.1;
            octx.beginPath();
            octx.moveTo(x, screenHorizonY);
            octx.lineTo(x, screenHorizonY - nh * histH);
            octx.stroke();
            octx.strokeStyle = `rgba(${rgb[0]},${rgb[1]},${rgb[2]},${(0.55 + 0.40 * nh).toFixed(2)})`;
            octx.lineWidth = bw;
            octx.beginPath();
            octx.moveTo(x, screenHorizonY);
            octx.lineTo(x, screenHorizonY - nh * histH);
            octx.stroke();
          }
        }
        settledCanvas = off;
        settledMeta = { z, px, py, mode: filterMode, book: bookFilter, thr: threshold };
        startFadeIn();
      }
    }

    stepChunk();
  }

  function startFadeIn() {
    cancelAnimationFrame(fadeRaf);
    settledFade = 0;
    const t0 = performance.now();
    function tick(now) {
      const k = Math.min(1, (now - t0) / 130);
      settledFade = k;
      draw();
      if (k < 1) fadeRaf = requestAnimationFrame(tick);
    }
    fadeRaf = requestAnimationFrame(tick);
  }

  function traceArcSubpath(targetCtx, left, right, horizonY, maxV, sw, sh, segCap) {
    if (right < -16 || left > sw + 16) return;
    const r = (right - left) * 0.5;
    if (r < 0.8 || horizonY > sh + 20) return;
    const ry = r < maxV ? r : maxV;
    if (horizonY + ry < -20) return;

    const cx = (left + right) * 0.5;
    const xs = left > -16 ? left : -16;
    const xe = right < sw + 16 ? right : sw + 16;
    const invR = 1 / r;
    const dxl = Math.max(-1, Math.min(1, (xs - cx) * invR));
    const dxr = Math.max(-1, Math.min(1, (xe - cx) * invR));

    const maxAbs = Math.max(Math.abs(dxl), Math.abs(dxr));
    const minY = horizonY + ry * Math.sqrt(Math.max(0, 1 - maxAbs * maxAbs));
    if (minY > sh + 20) return;

    const spanVis = Math.max(10, xe - xs);
    const segs = Math.max(5, Math.min(segCap, Math.round(spanVis / 85)));
    const thS = Math.acos(dxl);
    const thE = Math.acos(dxr);
    const step = (thE - thS) / segs;
    const cosD = Math.cos(step);
    const sinD = Math.sin(step);
    let c = Math.cos(thS);
    let s = Math.sin(thS);

    targetCtx.moveTo(cx + r * c, horizonY + ry * s);
    for (let k = 0; k < segs; k++) {
      const nc = c * cosD - s * sinD;
      const ns = s * cosD + c * sinD;
      c = nc;
      s = ns;
      targetCtx.lineTo(cx + r * c, horizonY + ry * s);
    }
  }

  function requestDraw() {
    if (!visible || drawRaf) return;
    drawRaf = requestAnimationFrame(() => {
      drawRaf = 0;
      draw();
    });
  }

  function draw() {
    if (!ctx || width <= 0 || height <= 0) return;
    const w = width;
    const h = height;
    const padX = w * 0.03;
    const usableW = Math.max(1, w - 2 * padX);
    const horizonY = h * 0.50;
    const maxArcH = Math.max(80, h * 0.42);

    // Эффективная камера: во время перелёта плавно следит за летящей точкой
    const rawProg = flight ? flightProg : 0;
    const eased = rawProg * rawProg * (3 - 2 * rawProg);
    let effZoom = zoom;
    let effPanX = panX;
    let effPanY = panY;
    let cometTheta = 0;

    if (flight) {
      const leftN = Math.min(flight.fromNormX, flight.toNormX);
      const rightN = Math.max(flight.fromNormX, flight.toNormX);
      const cxN = (leftN + rightN) * 0.5;
      const rN = (rightN - leftN) * 0.5;
      const ltr = flight.fromNormX <= flight.toNormX;
      cometTheta = ltr ? Math.PI * (1 - eased) : Math.PI * eased;
      const cometNormX = cxN + rN * Math.cos(cometTheta);

      const dip = Math.sin(Math.PI * rawProg);
      effZoom = Math.max(1, Math.min(MAX_ZOOM, flight.startZoom + (flight.midZoom - flight.startZoom) * dip));

      const cometWX = padX + cometNormX * usableW;
      const desiredPX = (w * 0.5 - cometWX) * effZoom;
      const blendRaw = Math.min(1, rawProg / 0.22);
      const blend = blendRaw * blendRaw * (3 - 2 * blendRaw);
      effPanX = flight.startPanX + (desiredPX - flight.startPanX) * blend;

      const rW = (rightN - leftN) * usableW * 0.5;
      const ryW = Math.min(rW, maxArcH);
      const drop = ryW * Math.sin(cometTheta) * effZoom * 0.22;
      const desiredPY = Math.max(-h * 0.30, Math.min(h * 0.16, -drop));
      effPanY = flight.startPanY + (desiredPY - flight.startPanY) * blend;
    }

    const maxV = maxArcH * Math.min(effZoom, 4.5);
    const screenHorizonY = (horizonY - h * 0.5) * effZoom + h * 0.5 + effPanY;
    const scale = usableW * effZoom;
    const origin = (padX - w * 0.5) * effZoom + w * 0.5 + effPanX;
    const toScreenX = (nx) => origin + nx * scale;

    // 1. Глубокий космический фон + звёзды
    const bgGrad = ctx.createLinearGradient(0, 0, 0, h);
    bgGrad.addColorStop(0, "#05060B");
    bgGrad.addColorStop(0.5, "#080B14");
    bgGrad.addColorStop(1, "#0B0E17");
    ctx.fillStyle = bgGrad;
    ctx.fillRect(0, 0, w, h);

    ctx.fillStyle = "#D6E4FF";
    for (let i = 0; i < STARS.length; i++) {
      const st = STARS[i];
      ctx.globalAlpha = st.a;
      ctx.beginPath();
      ctx.arc(st.x * w, st.y * h, st.r, 0, Math.PI * 2);
      ctx.fill();
    }
    ctx.globalAlpha = 1;

    // Свечение горизонта
    const glow = ctx.createLinearGradient(0, screenHorizonY - h * 0.14, 0, screenHorizonY + h * 0.14);
    glow.addColorStop(0, "rgba(0,0,0,0)");
    glow.addColorStop(0.35, "rgba(31,76,138,0.16)");
    glow.addColorStop(0.5, "rgba(86,194,245,0.14)");
    glow.addColorStop(0.65, "rgba(79,43,122,0.12)");
    glow.addColorStop(1, "rgba(0,0,0,0)");
    ctx.fillStyle = glow;
    ctx.fillRect(0, screenHorizonY - h * 0.14, w, h * 0.28);

    const dimmed = !!selectedNode || !!flight;
    const dimMul = dimmed ? 0.22 : 1;

    const exactMatch = !flight && settledCanvas && settledMeta &&
      settledMeta.mode === filterMode &&
      settledMeta.book === bookFilter &&
      Math.abs(settledMeta.thr - threshold) < 0.001 &&
      Math.abs(settledMeta.z - effZoom) < 0.004 &&
      Math.abs(settledMeta.px - effPanX) < 1.5 &&
      Math.abs(settledMeta.py - effPanY) < 1.5;

    const fade = exactMatch ? settledFade : 0;

    // 2. Живой плотный вектор (в движении, при перелёте и под плавным проявлением кэша)
    if (fade < 0.99 && prepared && subset) {
      drawLivePreview(w, h, effZoom, scale, origin, screenHorizonY, maxV, dimMul);
    }

    // 3. Чёткий Retina 1:1 слой (без растягивания)
    if (exactMatch && fade > 0.01) {
      ctx.globalAlpha = fade * dimMul;
      ctx.drawImage(settledCanvas, 0, 0, w, h);
      ctx.globalAlpha = 1;
    }

    // 4. Светящаяся ось книг и подписи с тёмной подложкой
    if (screenHorizonY > -20 && screenHorizonY < h + 20) {
      ctx.strokeStyle = dimmed ? "rgba(126,200,255,0.35)" : "rgba(126,200,255,0.80)";
      ctx.lineWidth = 1.3;
      ctx.beginPath();
      ctx.moveTo(Math.max(0, toScreenX(0)), screenHorizonY);
      ctx.lineTo(Math.min(w, toScreenX(1)), screenHorizonY);
      ctx.stroke();
    }

    if (prepared && screenHorizonY > -40 && screenHorizonY < h + 40) {
      const ntX = toScreenX(prepared.bookStartX[51]);
      if (ntX >= -10 && ntX <= w + 10) {
        ctx.strokeStyle = "rgba(255,216,122,0.9)";
        ctx.lineWidth = 2;
        ctx.beginPath();
        ctx.moveTo(ntX, screenHorizonY - 11);
        ctx.lineTo(ntX, screenHorizonY + 11);
        ctx.stroke();
      }

      ctx.font = "500 10.5px -apple-system, BlinkMacSystemFont, sans-serif";
      ctx.textAlign = "center";
      ctx.textBaseline = "middle";
      let lastRight = -999;
      for (let b = 1; b <= 77; b++) {
        const bs = toScreenX(prepared.bookStartX[b]);
        const be = toScreenX(prepared.bookEndX[b]);
        if (be < -30 || bs > w + 30) continue;
        const bw = be - bs;
        if (bw >= 6) {
          ctx.strokeStyle = "rgba(145,180,225,0.42)";
          ctx.lineWidth = 1;
          ctx.beginPath();
          ctx.moveTo(bs, screenHorizonY - 4);
          ctx.lineTo(bs, screenHorizonY + 4);
          ctx.stroke();
        }
        const showLabel = (effZoom >= 2.6 && bw > 24) || (MAJOR_BOOKS.has(b) && bw > 14) || bookFilter === b;
        if (showLabel) {
          const cx = (bs + be) * 0.5;
          const lbl = callbacks.getBookShort(b);
          const hw = ctx.measureText(lbl).width * 0.5;
          if (cx - hw > lastRight + 10) {
            const ly = screenHorizonY + 15;
            ctx.fillStyle = "rgba(5,8,16,0.78)";
            ctx.beginPath();
            ctx.roundRect(cx - hw - 5, ly - 8, hw * 2 + 10, 16, 5);
            ctx.fill();
            ctx.fillStyle = dimmed ? "rgba(212,228,250,0.55)" : "rgba(212,228,250,0.92)";
            ctx.fillText(lbl, cx, ly + 0.5);
            lastRight = cx + hw + 5;
          }
        }
      }
    }

    // 5. Подсветка выбранного узла
    if (selectedNode && prepared && !flight) {
      let drawn = 0;
      for (let i = 0; i < prepared.count; i++) {
        const fk = prepared.fromKeys[i];
        const tk = prepared.toKeys[i];
        if (fk !== selectedNode.verseKey && tk !== selectedNode.verseKey) continue;
        const sx1 = toScreenX(prepared.x1[i]);
        const sx2 = toScreenX(prepared.x2[i]);
        const rgb = BUCKET_RGB[prepared.bucket[i]];
        ctx.strokeStyle = `rgba(${rgb[0]},${rgb[1]},${rgb[2]},0.25)`;
        ctx.lineWidth = 6.5;
        ctx.beginPath();
        traceArcSubpath(ctx, Math.min(sx1, sx2), Math.max(sx1, sx2), screenHorizonY, maxV, w, h, 24);
        ctx.stroke();

        ctx.strokeStyle = `rgba(${rgb[0]},${rgb[1]},${rgb[2]},0.96)`;
        ctx.lineWidth = 2;
        ctx.beginPath();
        traceArcSubpath(ctx, Math.min(sx1, sx2), Math.max(sx1, sx2), screenHorizonY, maxV, w, h, 24);
        ctx.stroke();

        const ex = fk === selectedNode.verseKey ? sx2 : sx1;
        if (ex >= -15 && ex <= w + 15 && screenHorizonY >= -15 && screenHorizonY <= h + 15) {
          ctx.fillStyle = `rgb(${rgb[0]},${rgb[1]},${rgb[2]})`;
          ctx.beginPath();
          ctx.arc(ex, screenHorizonY, 3.6, 0, Math.PI * 2);
          ctx.fill();
        }
        if (++drawn >= 90) break;
      }

      const nx = toScreenX(selectedNode.normX);
      if (screenHorizonY > -20 && screenHorizonY < h + 20) {
        ctx.fillStyle = "rgba(255,255,255,0.24)";
        ctx.beginPath();
        ctx.arc(nx, screenHorizonY, 13, 0, Math.PI * 2);
        ctx.fill();
        ctx.fillStyle = "#FFF0A8";
        ctx.beginPath();
        ctx.arc(nx, screenHorizonY, 5, 0, Math.PI * 2);
        ctx.fill();
      }
    }

    // 6. Светящаяся комета и след при перелёте
    if (flight) {
      const sxS = toScreenX(flight.fromNormX);
      const sxE = toScreenX(flight.toNormX);
      const left = Math.min(sxS, sxE);
      const right = Math.max(sxS, sxE);
      const cx = (left + right) * 0.5;
      const r = Math.max(18, (right - left) * 0.5);
      const ry = Math.min(r, maxV);
      const ltr = sxS <= sxE;
      const rgb = flight.rgb;

      ctx.strokeStyle = `rgba(${rgb[0]},${rgb[1]},${rgb[2]},0.32)`;
      ctx.lineWidth = 2.6;
      ctx.beginPath();
      traceArcSubpath(ctx, left, right, screenHorizonY, maxV, w, h, 28);
      ctx.stroke();

      ctx.lineCap = "round";
      ctx.beginPath();
      const segs = 32;
      for (let s = 0; s <= segs; s++) {
        const tp = eased * (s / segs);
        const th = ltr ? Math.PI * (1 - tp) : Math.PI * tp;
        const px = cx + r * Math.cos(th);
        const py = screenHorizonY + ry * Math.sin(th);
        if (s === 0) ctx.moveTo(px, py); else ctx.lineTo(px, py);
      }
      ctx.strokeStyle = `rgba(${rgb[0]},${rgb[1]},${rgb[2]},0.35)`;
      ctx.lineWidth = 10;
      ctx.stroke();
      ctx.strokeStyle = `rgb(${rgb[0]},${rgb[1]},${rgb[2]})`;
      ctx.lineWidth = 3.8;
      ctx.stroke();

      const cX = cx + r * Math.cos(cometTheta);
      const cY = screenHorizonY + ry * Math.sin(cometTheta);
      ctx.fillStyle = `rgba(${rgb[0]},${rgb[1]},${rgb[2]},0.32)`;
      ctx.beginPath();
      ctx.arc(cX, cY, 22, 0, Math.PI * 2);
      ctx.fill();
      ctx.fillStyle = `rgba(${rgb[0]},${rgb[1]},${rgb[2]},0.75)`;
      ctx.beginPath();
      ctx.arc(cX, cY, 10, 0, Math.PI * 2);
      ctx.fill();
      ctx.fillStyle = "#FFFFFF";
      ctx.beginPath();
      ctx.arc(cX, cY, 5, 0, Math.PI * 2);
      ctx.fill();

      if (rawProg > 0.85) {
        const rp = (rawProg - 0.85) / 0.15;
        ctx.strokeStyle = `rgba(${rgb[0]},${rgb[1]},${rgb[2]},${1 - rp})`;
        ctx.lineWidth = 2.6;
        ctx.beginPath();
        ctx.arc(sxE, screenHorizonY, 8 + rp * 34, 0, Math.PI * 2);
        ctx.stroke();
      }
    }
  }

  function drawLivePreview(w, h, effZoom, scale, origin, screenHorizonY, maxV, dimMul) {
    const p = prepared;
    const sub = subset;
    const alpha = ((p.isDemo ? 0.72 : effZoom >= 10 ? 0.36 : 0.25) * dimMul).toFixed(2);
    const liveCap = p.isDemo ? sub.indices.length : (effZoom >= 10 ? 380 : effZoom >= 4 ? 480 : 620);
    const segCap = effZoom >= 10 ? 10 : 12;

    const bucketLists = Array.from({ length: BUCKET_COUNT }, () => []);
    let drawn = 0;
    const indices = sub.indices;
    for (let k = 0; k < indices.length; k++) {
      const i = indices[k];
      const left = origin + p.minX[i] * scale;
      const right = origin + p.maxX[i] * scale;
      if (right < -16 || left > w + 16 || right - left < 2) continue;
      bucketLists[p.bucket[i]].push(i);
      if (++drawn >= liveCap) break;
    }

    ctx.lineCap = "round";
    ctx.lineWidth = p.isDemo ? 2.2 : 1.1;
    for (let b = 0; b < BUCKET_COUNT; b++) {
      const list = bucketLists[b];
      if (list.length === 0) continue;
      ctx.strokeStyle = BUCKET_CSS_PREFIX[b] + alpha + ")";
      ctx.beginPath();
      for (let k = 0; k < list.length; k++) {
        const i = list[k];
        traceArcSubpath(ctx, origin + p.minX[i] * scale, origin + p.maxX[i] * scale, screenHorizonY, maxV, w, h, segCap);
      }
      ctx.stroke();
    }

    if (screenHorizonY > -20 && screenHorizonY < h + 260) {
      const viewMinNorm = (0 - origin) / scale;
      const viewMaxNorm = (w - origin) / scale;
      const bStart = Math.max(0, Math.min(LIVE_HIST_BINS - 1, Math.floor(viewMinNorm * (LIVE_HIST_BINS - 1))));
      const bEnd = Math.max(0, Math.min(LIVE_HIST_BINS - 1, Math.ceil(viewMaxNorm * (LIVE_HIST_BINS - 1))));
      const visCount = Math.max(1, bEnd - bStart + 1);
      const step = Math.max(1, Math.floor(visCount / 340));
      const histH = Math.max(40, h * HIST_HEIGHT_FRAC);
      ctx.lineWidth = Math.min(4, Math.max(1.2, (w / Math.max(1, visCount / step)) * 0.72));
      ctx.lineCap = "round";

      for (let b = bStart; b <= bEnd; b += step) {
        let peak = sub.bins[b];
        let pIdx = b;
        const ge = Math.min(bEnd, b + step - 1);
        for (let g = b + 1; g <= ge; g++) {
          if (sub.bins[g] > peak) {
            peak = sub.bins[g];
            pIdx = g;
          }
        }
        if (peak <= 0.01) continue;
        const x = origin + (pIdx / (LIVE_HIST_BINS - 1)) * scale;
        ctx.strokeStyle = sub.binColors[pIdx] + ((0.44 + 0.44 * peak) * dimMul).toFixed(2) + ")";
        ctx.beginPath();
        ctx.moveTo(x, screenHorizonY);
        ctx.lineTo(x, screenHorizonY - peak * histH);
        ctx.stroke();
      }
    }
  }

  function selectVerseAtX(tapX) {
    if (!prepared || !subset || width <= 0) return;
    const padX = width * 0.03;
    const usableW = Math.max(1, width - 2 * padX);
    const scale = usableW * zoom;
    const origin = (padX - width * 0.5) * zoom + width * 0.5 + panX;
    const normTap = Math.max(0, Math.min(1, (tapX - origin) / scale));

    let bestKey = -1;
    let bestNorm = 0;
    let bestDist = Infinity;
    const p = prepared;
    for (let i = 0; i < p.count; i++) {
      if (!p.isDemo && p.weights[i] < subset.minW) break;
      if (!matchesFilter(p.book1[i], p.book2[i])) continue;
      const d1 = Math.abs(p.x1[i] - normTap);
      if (d1 < bestDist) { bestDist = d1; bestKey = p.fromKeys[i]; bestNorm = p.x1[i]; }
      const d2 = Math.abs(p.x2[i] - normTap);
      if (d2 < bestDist) { bestDist = d2; bestKey = p.toKeys[i]; bestNorm = p.x2[i]; }
    }
    if (bestKey === -1) return;

    selectedNode = { verseKey: bestKey, normX: bestNorm };
    elHint.classList.add("hidden");
    const refs = callbacks.getCrossRefs(bestKey, 60);
    elCalloutTitle.textContent = callbacks.formatRef(bestKey, false);
    elCalloutCount.textContent = `${refs.length} связей`;
    elCalloutText.textContent = callbacks.getVerseText(bestKey) || "Текст отсутствует в файле FB2";
    elCalloutList.innerHTML = "";

    const frag = document.createDocumentFragment();
    for (const item of refs) {
      const targetBook = Math.max(1, Math.min(77, (item.targetKey / 1000000) | 0));
      const tNorm = callbacks.resolveVerseNorm(item.targetKey, targetBook);
      const rgb = spectrumRgb(Math.abs(tNorm - bestNorm));
      const row = document.createElement("div");
      row.className = "callout-item";
      row.innerHTML =
        `<div class="callout-item-bar" style="background:rgb(${rgb[0]},${rgb[1]},${rgb[2]})"></div>` +
        `<div class="callout-item-main">` +
        `<div class="callout-item-ref" style="color:rgb(${rgb[0]},${rgb[1]},${rgb[2]})">${escapeHtml(item.reference)} • вес ${item.weight}</div>` +
        `<div class="callout-item-txt">${escapeHtml(item.preview)}</div>` +
        `</div>`;
      row.addEventListener("click", () => launchFlight(bestNorm, tNorm, item.targetKey, rgb));
      frag.appendChild(row);
    }
    elCalloutList.appendChild(frag);
    elCallout.classList.remove("hidden");
    requestDraw();
  }

  function hideCallout() {
    if (elCallout) elCallout.classList.add("hidden");
    updateHud();
  }

  function launchFlight(fromNormX, toNormX, targetKey, rgb) {
    renderGen++;
    clearTimeout(renderTimer);
    hideCallout();
    const span = Math.abs(toNormX - fromNormX);
    const midZoom = span > 0.45 ? Math.min(zoom, 2.2) : span > 0.18 ? Math.min(zoom, 4.0) : Math.min(zoom, 10.0);
    flight = {
      fromNormX, toNormX, targetKey, rgb,
      startZoom: zoom, startPanX: panX, startPanY: panY, midZoom
    };
    flightProg = 0;
    const t0 = performance.now();
    cancelAnimationFrame(flightRaf);

    function step(now) {
      const k = Math.min(1, (now - t0) / FLIGHT_DURATION_MS);
      flightProg = k;
      draw();
      if (k < 1) {
        flightRaf = requestAnimationFrame(step);
      } else {
        setTimeout(() => {
          const target = flight ? flight.targetKey : targetKey;
          flight = null;
          selectedNode = null;
          updateHud();
          callbacks.onJumpToVerse(target);
        }, 110);
      }
    }
    flightRaf = requestAnimationFrame(step);
  }

  function escapeHtml(s) {
    return String(s).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");
  }

  return {
    init,
    setData,
    onShow() {
      visible = true;
      resize();
    },
    onHide() {
      visible = false;
      renderGen++;
      clearTimeout(renderTimer);
      cancelAnimationFrame(drawRaf);
      drawRaf = 0;
    },
    setBookFilter(bid) {
      bookFilter = bid;
      selectedNode = null;
      hideCallout();
      rebuildSubset();
    },
    getBookFilter() {
      return bookFilter;
    }
  };
})();
