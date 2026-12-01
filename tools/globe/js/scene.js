// The globe: the overworld's map wrapped back onto its sphere (the Foundry at the north pole, the rim at 10,019 the
// south, distance from the Foundry measured true), the layers below as nested spheres at their portal scales, a
// cutaway with cross-section bands, the polar route (the Descent down, the Rising up), a picked point's antipode
// chord, and the brass furniture of a Renaissance globe (furniture.js).
import * as THREE from 'three';
import { OrbitControls } from 'three/addons/controls/OrbitControls.js';
import { POLE, SPHERE_R } from './sphere.js';
import { buildFurniture } from './furniture.js';
import { SHELLS, BANDS } from './layers.js';

export const R_BLOCKS = SPHERE_R; // the crust's sphere radius in blocks (3,189)
const SEG_W = 384;
const SEG_H = 192;
const clamp = (v, a, b) => Math.min(b, Math.max(a, v));
const DESCENT = 0xb0412a; // vermilion, as rubricated
const RISING = 0x3f8f86; // verdigris

/** A layer's disc position (disc radius D) as a unit direction: azimuthal equidistant about the north pole. */
export function discToDir(x, z, D) {
  const r = Math.hypot(x, z);
  const phi = Math.PI * Math.min(1, r / D);
  const th = Math.atan2(x, -z);
  return new THREE.Vector3(Math.sin(phi) * Math.sin(th), Math.cos(phi), -Math.sin(phi) * Math.cos(th));
}

/** A unit direction as a disc position on a layer of disc radius D. */
export function dirToDisc(d, D) {
  const phi = Math.acos(clamp(d.y, -1, 1));
  const r = (D * phi) / Math.PI;
  const s = Math.hypot(d.x, d.z);
  return s < 1e-9 ? [0, d.y > 0 ? 0 : D] : [(r * d.x) / s, (r * d.z) / s];
}

/** Ground or sea surface Y at a block position, bilinear over the drainage grid. */
function heightAt(world, x, z) {
  const { N, STEP, top } = world;
  const gx = (x + POLE) / STEP - 0.5;
  const gz = (z + POLE) / STEP - 0.5;
  const i0 = clamp(Math.floor(gx), 0, N - 1);
  const j0 = clamp(Math.floor(gz), 0, N - 1);
  const i1 = Math.min(N - 1, i0 + 1);
  const j1 = Math.min(N - 1, j0 + 1);
  const tx = clamp(gx - i0, 0, 1);
  const tz = clamp(gz - j0, 0, 1);
  const y = (i, j) => Math.max(top[j * N + i], world.seaLevel);
  return (y(i0, j0) * (1 - tx) + y(i1, j0) * tx) * (1 - tz) + (y(i0, j1) * (1 - tx) + y(i1, j1) * tx) * tz;
}

/** A lat-long sphere whose UVs follow the disc mapping, so the texture is the flat map itself. */
function discSphere(D, half, radiusAt) {
  const W = SEG_W + 1;
  const pos = new Float32Array(W * (SEG_H + 1) * 3);
  const uv = new Float32Array(W * (SEG_H + 1) * 2);
  for (let iy = 0; iy <= SEG_H; iy++) {
    const phi = (Math.PI * iy) / SEG_H;
    const r = (D * iy) / SEG_H;
    for (let ix = 0; ix <= SEG_W; ix++) {
      const th = (2 * Math.PI * ix) / SEG_W;
      const x = r * Math.sin(th);
      const z = -r * Math.cos(th);
      const R = radiusAt(x, z);
      const v = iy * W + ix;
      pos[v * 3] = R * Math.sin(phi) * Math.sin(th);
      pos[v * 3 + 1] = R * Math.cos(phi);
      pos[v * 3 + 2] = -R * Math.sin(phi) * Math.cos(th);
      uv[v * 2] = (x + half) / (2 * half);
      uv[v * 2 + 1] = 1 - (z + half) / (2 * half);
    }
  }
  const idx = [];
  for (let iy = 0; iy < SEG_H; iy++) {
    for (let ix = 0; ix < SEG_W; ix++) {
      const a = iy * W + ix;
      const b = a + W;
      const c = b + 1;
      const d = a + 1;
      if (iy > 0) idx.push(a, d, b);
      if (iy < SEG_H - 1) idx.push(d, c, b);
    }
  }
  const g = new THREE.BufferGeometry();
  g.setAttribute('position', new THREE.BufferAttribute(pos, 3));
  g.setAttribute('uv', new THREE.BufferAttribute(uv, 2));
  g.setIndex(idx);
  g.computeVertexNormals();
  return g;
}

/** A strip of a cut face between radius `inner` and outerAt(dir), swept over angles a0..a1 in one cut plane. */
function capStrip(plane, a0, a1, inner, outerAt, cOut, cIn = cOut, segs = 240) {
  const pos = new Float32Array((segs + 1) * 6);
  const uv = new Float32Array((segs + 1) * 4);
  const col = new Float32Array((segs + 1) * 6);
  const lin = (c) => c.map((v) => Math.pow(v / 255, 2.2));
  const [ci, co] = [lin(cIn), lin(cOut)];
  const dir = new THREE.Vector3();
  for (let k = 0; k <= segs; k++) {
    const a = a0 + ((a1 - a0) * k) / segs;
    if (plane === 'x') dir.set(0, Math.cos(a), Math.sin(a));
    else dir.set(Math.sin(a), Math.cos(a), 0);
    const ro = outerAt(dir);
    pos.set([dir.x * inner, dir.y * inner, dir.z * inner, dir.x * ro, dir.y * ro, dir.z * ro], k * 6);
    uv.set([(k / segs) * 3, inner * 3, (k / segs) * 3, ro * 3], k * 4);
    col.set([...ci, ...co], k * 6);
  }
  const idx = [];
  for (let k = 0; k < segs; k++) idx.push(2 * k, 2 * k + 1, 2 * k + 2, 2 * k + 1, 2 * k + 3, 2 * k + 2);
  const g = new THREE.BufferGeometry();
  g.setAttribute('position', new THREE.BufferAttribute(pos, 3));
  g.setAttribute('uv', new THREE.BufferAttribute(uv, 2));
  g.setAttribute('color', new THREE.BufferAttribute(col, 3));
  g.setIndex(idx);
  g.computeVertexNormals();
  return g;
}

const CUT_PLANES = {
  none: [],
  quarter: [new THREE.Plane(new THREE.Vector3(-1, 0, 0), 0), new THREE.Plane(new THREE.Vector3(0, 0, -1), 0)],
  half: [new THREE.Plane(new THREE.Vector3(-1, 0, 0), 0)],
};
/** Whether a point lies in the part the cutaway removes. */
const removed = (cut, p) => (cut === 'quarter' ? p.x > 1e-4 && p.z > 1e-4 : cut === 'half' ? p.x > 1e-4 : false);

export function createGlobe(host, labelHost) {
  const renderer = new THREE.WebGLRenderer({ antialias: true, alpha: true });
  renderer.setPixelRatio(Math.min(2, window.devicePixelRatio || 1));
  renderer.localClippingEnabled = true;
  renderer.outputColorSpace = THREE.SRGBColorSpace;
  renderer.setClearColor(0x000000, 0);
  host.appendChild(renderer.domElement);
  const scene = new THREE.Scene();
  const camera = new THREE.PerspectiveCamera(38, 1, 0.005, 50);
  camera.position.set(1.35, 1.2, 3.2);
  scene.add(camera);
  scene.add(new THREE.AmbientLight(0xfff1dc, 1.05)); // lamplight, warm
  const sun = new THREE.DirectionalLight(0xfff0d4, 1.6);
  sun.position.set(0.6, 1, 0.8);
  camera.add(sun);
  const controls = new OrbitControls(camera, renderer.domElement);
  controls.enableDamping = true;
  controls.dampingFactor = 0.08;
  controls.minDistance = 1.2;
  controls.maxDistance = 9;
  controls.rotateSpeed = 0.6;
  controls.target.set(0, 0.06, 0); // sits the globe a little below the controls along the top

  const state = { cut: 'quarter', peel: 0, relief: 1, labels: true, furniture: true, world: null, pinned: null };
  let dirty = true; // render only when something changed
  const groups = { shells: new THREE.Group(), caps: new THREE.Group(), route: new THREE.Group(), pin: new THREE.Group(), furniture: buildFurniture() };
  Object.values(groups).forEach((g) => scene.add(g));
  const grainTex = new THREE.Texture();
  const shellMeshes = [];
  let capMeshes = [];

  const clipMat = (m) => {
    m.clippingPlanes = CUT_PLANES[state.cut];
    m.clipIntersection = state.cut === 'quarter';
    m.needsUpdate = true;
    return m;
  };

  const surfaceR = (x, z) => 1 + ((heightAt(state.world, x, z) - state.world.seaLevel) / R_BLOCKS) * state.relief;
  const surfaceAtDir = (d) => {
    const [x, z] = dirToDisc(d, POLE);
    return surfaceR(x, z);
  };

  function buildShells(textures) {
    groups.shells.clear();
    shellMeshes.length = 0;
    SHELLS.forEach((sh, i) => {
      const tex = new THREE.CanvasTexture(textures[sh.id]);
      tex.userData.width = textures[sh.id].width;
      tex.colorSpace = THREE.SRGBColorSpace;
      tex.anisotropy = renderer.capabilities.getMaxAnisotropy();
      const geo = i === 0 ? discSphere(POLE, POLE, surfaceR) : discSphere(sh.disc, sh.disc, () => sh.sphere);
      const mat = sh.id === 'core' ? new THREE.MeshBasicMaterial({ map: tex }) : new THREE.MeshLambertMaterial({ map: tex });
      const mesh = new THREE.Mesh(geo, clipMat(mat));
      mesh.userData = { shell: i };
      groups.shells.add(mesh);
      shellMeshes.push(mesh);
    });
  }

  function buildCaps() {
    capMeshes.forEach((m) => m.geometry.dispose());
    groups.caps.clear();
    capMeshes = [];
    const spans = state.cut === 'quarter' ? [['x', 0, Math.PI], ['z', 0, Math.PI]] : state.cut === 'half' ? [['x', 0, 2 * Math.PI]] : [];
    for (const [plane, a0, a1] of spans) {
      BANDS.forEach((band, bi) => {
        const outer = band.outer === 'terrain' ? surfaceAtDir : () => band.outer;
        const mat = new THREE.MeshBasicMaterial({ vertexColors: true, map: grainTex, side: THREE.DoubleSide }); // an engraved plate: unlit
        const mesh = new THREE.Mesh(capStrip(plane, a0, a1, band.inner, outer, band.color, band.colorIn), mat);
        mesh.userData = { band: bi, plane };
        groups.caps.add(mesh);
        capMeshes.push(mesh);
      });
      const core = new THREE.Mesh(capStrip(plane, a0, a1, 0, () => SHELLS[3].sphere, [255, 196, 110], [255, 246, 214]), new THREE.MeshBasicMaterial({ vertexColors: true, side: THREE.DoubleSide }));
      core.userData = { band: -1, plane };
      groups.caps.add(core);
      capMeshes.push(core);
    }
    applyPeel();
  }

  function buildRoute() {
    groups.route.clear();
    dirty = true;
    const top = surfaceR(0, 0);
    const k = Math.max(0.12, SHELLS[state.peel].sphere); // thinner as the view closes on an inner layer
    const tube = (y0, y1, color) => {
      const m = new THREE.Mesh(new THREE.CylinderGeometry(0.007 * k, 0.007 * k, Math.abs(y1 - y0), 12), new THREE.MeshBasicMaterial({ color }));
      m.position.y = (y0 + y1) / 2;
      groups.route.add(m);
    };
    tube(top + 0.03, 0, DESCENT); // the Descent and the floors' seams, down the north half of the axis
    tube(0, -1.03, RISING); // through the centre and up the Rising, the south half
    const dot = (y, color, r) => {
      const m = new THREE.Mesh(new THREE.SphereGeometry(r * k, 16, 12), new THREE.MeshBasicMaterial({ color }));
      m.position.y = y;
      groups.route.add(m);
    };
    SHELLS.forEach((sh, i) => {
      dot(i === 0 ? top + 0.01 : sh.sphere, DESCENT, i === 0 ? 0.024 : 0.014);
      dot(-sh.sphere, RISING, i === 0 ? 0.024 : 0.014);
    });
    const stack = new THREE.Mesh(new THREE.ConeGeometry(0.02 * k, 0.07 * k, 10), new THREE.MeshBasicMaterial({ color: RISING }));
    stack.position.y = -1 - 0.045 * k;
    stack.rotation.x = Math.PI;
    groups.route.add(stack);
  }

  function applyPeel() {
    dirty = true;
    shellMeshes.forEach((m, i) => (m.visible = i >= state.peel));
    groups.furniture.visible = state.peel === 0 && state.furniture;
    capMeshes.forEach((m) => {
      const b = m.userData.band;
      m.visible = b < 0 ? true : state.peel <= BANDS[b].peel;
    });
  }

  function setWorld(world, textures, grainCanvas) {
    state.world = world;
    grainTex.image = grainCanvas;
    grainTex.wrapS = grainTex.wrapT = THREE.RepeatWrapping;
    grainTex.needsUpdate = true;
    buildShells(textures);
    buildCaps();
    buildRoute();
    setPin(null);
  }

  function refreshTexture(id) {
    dirty = true;
    const i = SHELLS.findIndex((s) => s.id === id);
    if (i < 0) return;
    const map = shellMeshes[i].material.map;
    if (map.userData.width !== map.image.width) map.dispose(); // a canvas of a new size needs new storage, not a corner of the old
    map.userData.width = map.image.width;
    map.needsUpdate = true;
  }

  function setCut(cut) {
    state.cut = cut;
    shellMeshes.forEach((m) => clipMat(m.material));
    buildCaps();
  }

  function setPeel(level) {
    state.peel = level;
    applyPeel();
    buildRoute();
    const r = SHELLS[level].sphere;
    controls.minDistance = r * 1.15;
    controls.target.set(0, 0.06 * r, 0);
    const dir = camera.position.clone().normalize();
    flight = { from: camera.position.clone(), to: dir.multiplyScalar(r * (level ? 3.2 : 3.9)), t: 0 };
  }

  function setRelief(v) {
    state.relief = v;
    if (!state.world) return;
    const geo = discSphere(POLE, POLE, surfaceR);
    shellMeshes[0].geometry.dispose();
    shellMeshes[0].geometry = geo;
    buildCaps();
    buildRoute();
    if (state.pinned) setPin(state.pinned);
  }

  // The picked point: its antipode chord through the centre.
  function setPin(p) {
    dirty = true;
    groups.pin.clear();
    state.pinned = p;
    if (!p) return;
    const d = discToDir(p.x, p.z, POLE);
    const a = d.clone().negate();
    const P = d.clone().multiplyScalar(surfaceR(p.x, p.z) + 0.004);
    const [ax, az] = dirToDisc(a, POLE);
    const A = a.clone().multiplyScalar(surfaceR(ax, az) + 0.004);
    const line = new THREE.Line(new THREE.BufferGeometry().setFromPoints([P, new THREE.Vector3(), A]), new THREE.LineDashedMaterial({ color: 0xfff6e0, dashSize: 0.03, gapSize: 0.02, depthTest: false, transparent: true, opacity: 0.9 }));
    line.computeLineDistances();
    line.renderOrder = 10;
    groups.pin.add(line);
    for (const [v, c] of [
      [P, 0xb0412a],
      [A, 0xfff6e0],
    ]) {
      const m = new THREE.Mesh(new THREE.SphereGeometry(0.018, 16, 12), new THREE.MeshBasicMaterial({ color: c, depthTest: false }));
      m.position.copy(v);
      m.renderOrder = 11;
      groups.pin.add(m);
    }
  }

  // Labels: HTML spans placed over the canvas each frame, hidden on the far side or in the cut-away part.
  let labels = [];
  let labelFilter = null; // which labels have formed (the reveal), or null for all
  const SVGNS = 'http://www.w3.org/2000/svg';
  function setLabels(specs) {
    dirty = true;
    labelHost.textContent = '';
    const svg = document.createElementNS(SVGNS, 'svg');
    svg.setAttribute('class', 'callouts');
    labelHost.appendChild(svg);
    labels = specs.map((s) => {
      if (s.callout) {
        const el = document.createElement('span');
        el.className = `glabel callout ${s.cls || ''}`;
        el.textContent = s.text;
        labelHost.appendChild(el);
        const line = document.createElementNS(SVGNS, 'path');
        svg.appendChild(line);
        return { ...s, el, line, pos: new THREE.Vector3() };
      }
      const el = document.createElement('span');
      el.className = `glabel ${s.cls || ''}`;
      el.textContent = s.text;
      labelHost.appendChild(el);
      const pos = s.disc ? discToDir(s.disc[0], s.disc[1], POLE).multiplyScalar(surfaceR(s.disc[0], s.disc[1]) + 0.01) : new THREE.Vector3(...s.pos);
      return { ...s, el, pos };
    });
  }
  const tmp = new THREE.Vector3();
  const centre = new THREE.Vector3();
  const side = new THREE.Vector3();
  /** Cut-face callouts: anchors on the face the camera sees best, labels stacked in a column beside the globe. */
  function placeCallouts(w, h) {
    const plane = state.cut === 'half' ? 'x' : camera.position.z > camera.position.x ? 'z' : 'x';
    const faceSeen = state.cut !== 'none' && (plane === 'x' ? camera.position.x > 0 : camera.position.z > 0);
    centre.set(0, 0, 0).project(camera);
    side.setFromMatrixColumn(camera.matrixWorld, 0).multiplyScalar(SHELLS[state.peel].sphere * 1.08).project(camera);
    const cx = ((centre.x + 1) / 2) * w;
    const rpx = Math.abs(((side.x + 1) / 2) * w - cx);
    const shown = [];
    let widest = 0;
    for (const l of labels) {
      if (!l.callout) continue;
      const ok = state.labels && faceSeen && state.peel <= l.band;
      if (ok) {
        const a = l.alpha;
        if (plane === 'x') l.pos.set(0, Math.cos(a), Math.sin(a)).multiplyScalar(l.r);
        else l.pos.set(Math.sin(a), Math.cos(a), 0).multiplyScalar(l.r);
        tmp.copy(l.pos).project(camera);
        shown.push({ l, ax: ((tmp.x + 1) / 2) * w, ay: ((1 - tmp.y) / 2) * h });
      }
      l.el.style.display = ok ? '' : 'none';
      l.line.style.display = ok ? '' : 'none';
      if (ok) {
        if (!l.w) l.w = l.el.offsetWidth; // measured once: no layout per frame
        widest = Math.max(widest, l.w);
      }
    }
    const right = cx + rpx * 0.6 + widest + 24 < w;
    const colX = right ? Math.min(cx + rpx + 18, w - widest - 10) : Math.max(cx - rpx - 18, widest + 10);
    shown.sort((p, q) => p.ay - q.ay);
    let prev = -Infinity;
    for (const s of shown) {
      const ty = Math.max(s.ay, prev + 20);
      prev = ty;
      s.l.el.style.transform = `translate(${colX}px, ${ty}px) translate(${right ? '0' : '-100%'}, -50%)`;
      s.l.line.setAttribute('d', `M${s.ax},${s.ay} L${colX - (right ? 6 : -6)},${ty}`);
    }
  }
  function placeLabels(w, h) {
    placeCallouts(w, h);
    for (const l of labels) {
      if (l.callout) continue;
      let show = state.labels;
      if (show && l.disc) show = state.peel === 0 && !removed(state.cut, l.pos) && l.pos.dot(tmp.copy(camera.position).sub(l.pos)) > 0;
      if (show && l.band !== undefined) show = state.cut !== 'none' && state.peel <= l.band && camera.position.x > 0;
      if (show && l.minZoom) show = camera.position.length() < l.minZoom;
      if (show && labelFilter) show = labelFilter(l);
      if (show) {
        tmp.copy(l.pos).project(camera);
        show = tmp.z < 1 && Math.abs(tmp.x) < 1.05 && Math.abs(tmp.y) < 1.05;
        if (show) l.el.style.transform = `translate(${((tmp.x + 1) / 2) * w}px, ${((1 - tmp.y) / 2) * h}px) translate(-50%, ${l.lift || -135}%)`;
      }
      l.el.style.display = show ? '' : 'none';
    }
  }

  const ray = new THREE.Raycaster();
  /** What lies under a screen point: a shell's surface (with its disc position) or a cut band. */
  function pick(clientX, clientY) {
    const rect = renderer.domElement.getBoundingClientRect();
    const ndc = new THREE.Vector2(((clientX - rect.left) / rect.width) * 2 - 1, -((clientY - rect.top) / rect.height) * 2 + 1);
    ray.setFromCamera(ndc, camera);
    const hits = ray.intersectObjects([...shellMeshes, ...capMeshes].filter((m) => m.visible), false);
    for (const h of hits) {
      if (h.object.userData.shell !== undefined) {
        if (removed(state.cut, h.point)) continue;
        const i = h.object.userData.shell;
        const sh = SHELLS[i];
        const [x, z] = dirToDisc(h.point.clone().normalize(), sh.disc);
        return { kind: 'surface', shell: i, x, z, point: h.point };
      }
      const b = h.object.userData.band;
      return { kind: 'band', band: b, depth: h.point.length(), point: h.point };
    }
    return null;
  }

  /** Turns the camera to look down on a disc position from above. */
  function flyTo(x, z) {
    const d = discToDir(x, z, POLE);
    const dist = Math.max(2.3, Math.min(3.2, camera.position.length()));
    flight = { from: camera.position.clone(), to: d.multiplyScalar(dist), t: 0 };
  }

  let flight = null;
  function resize() {
    dirty = true;
    const w = host.clientWidth;
    const h = host.clientHeight;
    renderer.setSize(w, h, false);
    camera.aspect = w / Math.max(1, h);
    camera.zoom = Math.min(1, camera.aspect * 1.2); // a portrait frame widens the view so the globe still fits across
    camera.updateProjectionMatrix();
  }
  new ResizeObserver(resize).observe(host);
  resize();
  let last = performance.now();
  controls.addEventListener('change', () => (dirty = true));
  renderer.setAnimationLoop((now) => {
    const dt = Math.min(0.1, (now - last) / 1000);
    last = now;
    if (flight) {
      flight.t = Math.min(1, flight.t + dt / 0.7);
      const e = flight.t * flight.t * (3 - 2 * flight.t);
      const len = flight.from.length() + (flight.to.length() - flight.from.length()) * e;
      camera.position.copy(flight.from).normalize().lerp(tmp.copy(flight.to).normalize(), e).normalize().multiplyScalar(len);
      if (flight.t >= 1) flight = null;
    }
    const moved = controls.update();
    if (!moved && !dirty && !flight) return; // nothing changed: skip the frame
    dirty = false;
    renderer.render(scene, camera);
    placeLabels(host.clientWidth, host.clientHeight);
  });

  return {
    setWorld,
    refreshTexture,
    setCut,
    setPeel,
    setRelief,
    setPin,
    setLabels,
    setLabelFilter: (f) => {
      labelFilter = f;
      dirty = true;
    },
    setLabelsOn: (on) => {
      state.labels = on;
      dirty = true;
    },
    setFurnitureOn: (on) => {
      state.furniture = on;
      applyPeel();
    },
    pick,
    flyTo,
    state,
    surfaceR,
  };
}
