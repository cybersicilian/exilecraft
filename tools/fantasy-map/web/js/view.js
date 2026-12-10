// The slippy map: a camera over the disc, a pyramid of painted tiles cached and painted centre-out in idle time
// (a coarser tile stands in until its children are ready), drag, wheel, pinch and keys, and the overlay each frame.
import { paintTile, TILE } from './paint.js';
import { drawOverlay } from './labels.js';

const LMAX = 7;
const ZMAX = 9.2;
const CACHE = 160;

export function makeView(canvas, A, feats, on) {
  const ctx = canvas.getContext('2d');
  const r = Math.min(2, window.devicePixelRatio || 1);
  const cam = { x: 0, z: 0, zoom: 2, W: 0, H: 0, r };
  const tiles = new Map();
  const queue = new Map();
  let pick = null;
  let dirty = true;
  let flight = null;
  const listeners = { move: [], click: [] };
  const reduced = matchMedia('(prefers-reduced-motion: reduce)').matches;

  const ppb = () => (TILE * 2 ** cam.zoom) / (2 * A.E);
  cam.toScreen = (x, z) => [cam.W / 2 + (x - cam.x) * ppb(), cam.H / 2 + (z - cam.z) * ppb()];
  cam.toWorld = (sx, sy) => [cam.x + (sx - cam.W / 2) / ppb(), cam.z + (sy - cam.H / 2) / ppb()];

  function resize() {
    const b = canvas.getBoundingClientRect();
    cam.W = b.width;
    cam.H = b.height;
    canvas.width = Math.round(b.width * r);
    canvas.height = Math.round(b.height * r);
    dirty = true;
  }
  new ResizeObserver(resize).observe(canvas);
  resize();

  const key = (L, i, j) => `${L}/${i}/${j}`;
  const level = () => Math.max(0, Math.min(LMAX, Math.ceil(cam.zoom - 0.35)));

  function tile(L, i, j) {
    const k = key(L, i, j);
    const t = tiles.get(k);
    if (t) { tiles.delete(k); tiles.set(k, t); return t; }
    return null;
  }

  function want(L, i, j, prio) {
    const k = key(L, i, j);
    if (tiles.has(k)) return;
    const q = queue.get(k);
    if (!q || q[3] > prio) queue.set(k, [L, i, j, prio]);
  }

  function paintSome() {
    const t0 = performance.now();
    while (queue.size && performance.now() - t0 < 14) {
      let best = null;
      for (const q of queue.values()) if (!best || q[3] < best[3]) best = q;
      queue.delete(key(best[0], best[1], best[2]));
      tiles.set(key(best[0], best[1], best[2]), paintTile(A, best[0], best[1], best[2], r, on));
      while (tiles.size > CACHE) tiles.delete(tiles.keys().next().value);
      dirty = true;
    }
  }

  function drawTiles() {
    const L = level();
    const n = 2 ** L;
    const span = (2 * A.E) / n;
    const [wx0, wz0] = cam.toWorld(0, 0);
    const [wx1, wz1] = cam.toWorld(cam.W, cam.H);
    const i0 = Math.max(0, Math.floor((wx0 + A.E) / span));
    const j0 = Math.max(0, Math.floor((wz0 + A.E) / span));
    const i1 = Math.min(n - 1, Math.floor((wx1 + A.E) / span));
    const j1 = Math.min(n - 1, Math.floor((wz1 + A.E) / span));
    const size = span * ppb() * r;
    const [cx, cz] = [cam.x, cam.z];
    queue.clear();
    ctx.imageSmoothingQuality = 'high';
    for (let j = j0; j <= j1; j++) {
      for (let i = i0; i <= i1; i++) {
        const [sx, sy] = cam.toScreen(-A.E + i * span, -A.E + j * span);
        const t = tile(L, i, j);
        if (t) { ctx.drawImage(t, sx * r, sy * r, size + 0.5, size + 0.5); continue; }
        want(L, i, j, Math.hypot(-A.E + (i + 0.5) * span - cx, -A.E + (j + 0.5) * span - cz) / span);
        // a coarser tile, cropped, until this one is painted
        for (let up = 1; up <= L; up++) {
          const pi = i >> up, pj = j >> up;
          const p = tile(L - up, pi, pj);
          if (!p) continue;
          const f = 2 ** up;
          const sub = p.width / f;
          ctx.drawImage(p, (i - pi * f) * sub, (j - pj * f) * sub, sub, sub, sx * r, sy * r, size + 0.5, size + 0.5);
          break;
        }
      }
    }
    if (L > 0) want(0, 0, 0, -1);
  }

  function frame(t) {
    if (flight) {
      const k = Math.min(1, (t - flight.t0) / flight.ms);
      const e = k < 0.5 ? 2 * k * k : 1 - (-2 * k + 2) ** 2 / 2;
      cam.x = flight.a.x + (flight.b.x - flight.a.x) * e;
      cam.z = flight.a.z + (flight.b.z - flight.a.z) * e;
      cam.zoom = flight.a.zoom + (flight.b.zoom - flight.a.zoom) * e - Math.sin(Math.PI * k) * flight.dip;
      if (k >= 1) flight = null;
      dirty = true;
    }
    if (dirty || pick !== null) {
      dirty = false;
      ctx.fillStyle = 'rgb(23,17,11)';
      ctx.fillRect(0, 0, canvas.width, canvas.height);
      drawTiles();
      drawOverlay(ctx, feats, cam, on, pick, t);
    }
    if (queue.size) paintSome();
    requestAnimationFrame(frame);
  }
  requestAnimationFrame(frame);

  const clampCam = () => {
    cam.zoom = Math.max(Math.log2(Math.min(cam.W, cam.H) / TILE) - 0.6, Math.min(ZMAX, cam.zoom));
    const lim = A.E * 1.02;
    cam.x = Math.max(-lim, Math.min(lim, cam.x));
    cam.z = Math.max(-lim, Math.min(lim, cam.z));
  };

  function zoomAt(sx, sy, dz) {
    const [wx, wz] = cam.toWorld(sx, sy);
    cam.zoom += dz;
    clampCam();
    const [ax, az] = cam.toWorld(sx, sy);
    cam.x += wx - ax;
    cam.z += wz - az;
    clampCam();
    dirty = true;
  }

  // pointers: drag, pinch, click
  const pts = new Map();
  let downAt = null;
  let pinch = null;
  canvas.addEventListener('pointerdown', (e) => {
    canvas.setPointerCapture(e.pointerId);
    pts.set(e.pointerId, [e.offsetX, e.offsetY]);
    downAt = [e.offsetX, e.offsetY, performance.now()];
    flight = null;
    if (pts.size === 2) {
      const [a, b] = [...pts.values()];
      pinch = { d: Math.hypot(a[0] - b[0], a[1] - b[1]), zoom: cam.zoom };
    }
  });
  canvas.addEventListener('pointermove', (e) => {
    for (const f of listeners.move) f(cam.toWorld(e.offsetX, e.offsetY));
    const prev = pts.get(e.pointerId);
    if (!prev) return;
    pts.set(e.pointerId, [e.offsetX, e.offsetY]);
    if (pts.size === 2 && pinch) {
      const [a, b] = [...pts.values()];
      const d = Math.hypot(a[0] - b[0], a[1] - b[1]);
      zoomAt((a[0] + b[0]) / 2, (a[1] + b[1]) / 2, pinch.zoom + Math.log2(d / pinch.d) - cam.zoom);
      return;
    }
    cam.x -= (e.offsetX - prev[0]) / ppb();
    cam.z -= (e.offsetY - prev[1]) / ppb();
    clampCam();
    dirty = true;
  });
  const up = (e) => {
    pts.delete(e.pointerId);
    if (pts.size < 2) pinch = null;
    if (downAt && pts.size === 0 && Math.hypot(e.offsetX - downAt[0], e.offsetY - downAt[1]) < 5) {
      for (const f of listeners.click) f(e.offsetX, e.offsetY);
    }
    if (pts.size === 0) downAt = null;
  };
  canvas.addEventListener('pointerup', up);
  canvas.addEventListener('pointercancel', up);
  canvas.addEventListener('wheel', (e) => {
    e.preventDefault();
    const dz = -e.deltaY * (e.deltaMode === 1 ? 0.05 : 0.0022);
    zoomAt(e.offsetX, e.offsetY, Math.max(-0.6, Math.min(0.6, dz)));
  }, { passive: false });
  canvas.addEventListener('dblclick', (e) => flyTo(...cam.toWorld(e.offsetX, e.offsetY), cam.zoom + 1));

  function flyTo(x, z, zoom, ms = 900) {
    const b = { x, z, zoom: Math.max(0, Math.min(ZMAX, zoom)) };
    if (reduced) { Object.assign(cam, b); clampCam(); dirty = true; return; }
    const far = Math.hypot(x - cam.x, z - cam.z) * ppb() / Math.max(cam.W, 1);
    flight = { a: { x: cam.x, z: cam.z, zoom: cam.zoom }, b, t0: performance.now(), ms, dip: Math.min(2, Math.log2(1 + far)) };
  }

  return {
    cam,
    flyTo,
    zoomBy: (dz) => zoomAt(cam.W / 2, cam.H / 2, dz),
    panBy: (dx, dy) => { cam.x += dx / ppb(); cam.z += dy / ppb(); clampCam(); dirty = true; },
    fit: () => { cam.x = 0; cam.z = 0; cam.zoom = Math.log2(Math.min(cam.W, cam.H) * 0.94 / TILE); dirty = true; },
    setPick: (id) => { pick = id; dirty = true; },
    redraw: (repaint) => { if (repaint) tiles.clear(); dirty = true; },
    on: (ev, f) => listeners[ev].push(f),
  };
}
