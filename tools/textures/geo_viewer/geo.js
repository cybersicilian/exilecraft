// GeckoLib (Bedrock) geometry posed and turned into a mesh exactly as GeckoLib draws it in game.
//
// The maths is tools/textures/geo_preview.py's, which follows GeckoLib's bytecode: bones are worked in the model
// file's own axes, where a rotation (rx, ry, rz) turns as (-rx, ry, -rz), Z then Y then X, about the bone's pivot,
// and an animated position moves the bone by (x, y, z). GeckoLib mirrors the file in x when it loads it, so the
// geo_preview stills are the game's view in a mirror; here the finished mesh is mirrored back (x -> -x), so this is
// the game's own view: the model faces -z and its right hand is on +x.

const DEG = Math.PI / 180;

/** @typedef {{r: number[], t: number[]}} Affine  3x3 row-major rotation-scale and a translation. */
/** @typedef {{rotation?: number[], position?: number[], scale?: number[]}} BonePose  Offsets on a bone's rest. */
/** @typedef {Record<string, BonePose>} Pose */
/** @typedef {{name: string, parent: string|null, pivot: number[], rotation: number[], cubes: object[]}} Bone */
/** @typedef {{pos: Float32Array, uv: Float32Array, normal: Float32Array, index: Uint32Array, depthKey: Float32Array,
 *             damage: Float32Array, glow: Float32Array, faces: number}} Mesh  damage: each vertex's crack damage,
 *             0 to 1; glow: how strongly its glowmask shows, 0 to 1 (BossGeoRenderer.GlowStrength) */

/** A Bedrock rotation as GeckoLib draws it, in the model file's axes (geo_preview.rot). */
function rot(rx, ry, rz) {
  const x = -rx * DEG, y = ry * DEG, z = -rz * DEG;
  const cx = Math.cos(x), sx = Math.sin(x), cy = Math.cos(y), sy = Math.sin(y), cz = Math.cos(z), sz = Math.sin(z);
  const mx = [1, 0, 0, 0, cx, -sx, 0, sx, cx];
  const my = [cy, 0, sy, 0, 1, 0, -sy, 0, cy];
  const mz = [cz, -sz, 0, sz, cz, 0, 0, 0, 1];
  return mul3(mz, mul3(my, mx));
}

function mul3(a, b) {
  const o = new Array(9);
  for (let i = 0; i < 3; i++) {
    for (let j = 0; j < 3; j++) {
      o[i * 3 + j] = a[i * 3] * b[j] + a[i * 3 + 1] * b[3 + j] + a[i * 3 + 2] * b[6 + j];
    }
  }
  return o;
}

function apply3(r, v) {
  return [r[0] * v[0] + r[1] * v[1] + r[2] * v[2], r[3] * v[0] + r[4] * v[1] + r[5] * v[2],
    r[6] * v[0] + r[7] * v[1] + r[8] * v[2]];
}

/** @returns {Affine} */
function compose(a, b) {
  const t = apply3(a.r, b.t);
  return { r: mul3(a.r, b.r), t: [t[0] + a.t[0], t[1] + a.t[1], t[2] + a.t[2]] };
}

/** Turn by r (and scale by s) about pivot, then move: GeckoLib's translate, pivot, rotate, scale, unpivot. */
function about(pivot, r, s, move) {
  const rs = s ? mul3(r, [s[0], 0, 0, 0, s[1], 0, 0, 0, s[2]]) : r;
  const rp = apply3(rs, pivot);
  const m = move || [0, 0, 0];
  return { r: rs, t: [pivot[0] - rp[0] + m[0], pivot[1] - rp[1] + m[1], pivot[2] - rp[2] + m[2]] };
}

const IDENTITY = { r: [1, 0, 0, 0, 1, 0, 0, 0, 1], t: [0, 0, 0] };

export class Geo {
  /** @param {object} file a parsed *.geo.json */
  constructor(file) {
    const geo = file['minecraft:geometry'][0];
    const d = geo.description;
    this.id = d.identifier;
    this.texW = d.texture_width;
    this.texH = d.texture_height;
    /** @type {Bone[]} */
    this.bones = geo.bones.map((b) => ({
      name: b.name, parent: b.parent || null, pivot: b.pivot || [0, 0, 0], rotation: b.rotation || [0, 0, 0],
      cubes: b.cubes || [],
    }));
    this.byName = new Map(this.bones.map((b) => [b.name, b]));
    this.faceCount = this.bones.reduce((n, b) => n + b.cubes.length * 6, 0);
  }

  /** Each bone's placement in the file's axes for a pose. */
  matrices(pose) {
    /** @type {Map<string, Affine>} */
    const done = new Map();
    const of = (name) => {
      const hit = done.get(name);
      if (hit) return hit;
      const b = this.byName.get(name);
      const p = pose[name] || {};
      const dr = p.rotation || [0, 0, 0];
      const local = about(b.pivot, rot(b.rotation[0] + dr[0], b.rotation[1] + dr[1], b.rotation[2] + dr[2]),
        p.scale || null, p.position || null);
      const m = b.parent && this.byName.has(b.parent) ? compose(of(b.parent), local) : local;
      done.set(name, m);
      return m;
    };
    for (const b of this.bones) of(b.name);
    return done;
  }

  /**
   * Where a part hitbox's middle stands in a pose, as BossParts places it (BedrockRig.bounds and its centre marker):
   * the middle of the bone's cubes and its children's at rest, less the subtrees of the other hitbox bones in
   * apart, carried by the bone. In the game's axes (model pixels); null when the bone has no cubes.
   * @param {Pose} pose
   * @param {string} bone
   * @param {Set<string>} apart
   * @returns {number[]|null}
   */
  marker(pose, bone, apart) {
    const lo = [Infinity, Infinity, Infinity], hi = [-Infinity, -Infinity, -Infinity];
    const take = (name) => {
      for (const cube of this.byName.get(name)?.cubes || []) {
        for (let k = 0; k < 3; k++) {
          lo[k] = Math.min(lo[k], cube.origin[k]);
          hi[k] = Math.max(hi[k], cube.origin[k] + cube.size[k]);
        }
      }
      for (const b of this.bones) if (b.parent === name && !apart.has(b.name)) take(b.name);
    };
    take(bone);
    if (lo[0] === Infinity) return null;
    const m = this.matrices(pose).get(bone);
    const w = apply3(m.r, [(lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2, (lo[2] + hi[2]) / 2]);
    return [-(w[0] + m.t[0]), w[1] + m.t[1], w[2] + m.t[2]]; // mirrored back: the game's view
  }

  /** Bones drawn: hiding one hides its children too, as GeckoLib's renderer does. */
  shown(hidden) {
    const out = new Set();
    for (const b of this.bones) {
      let n = b.name;
      let ok = true;
      while (n) {
        if (hidden.has(n)) { ok = false; break; }
        n = this.byName.get(n)?.parent || null;
      }
      if (ok) out.add(b.name);
    }
    return out;
  }

  /**
   * The posed mesh in the game's axes (y up, front -z, model pixels): four corners a face, its texture rect,
   * its outward normal, a point to sort see-through faces by, and its bone's crack damage (cracks.js).
   * @param {Pose} pose
   * @param {Set<string>} hidden
   * @param {((bone: string) => number)|null} [damageOf]
   * @param {((bone: string) => number)|null} [glowOf]  a bone's glow strength (1 when null)
   * @returns {Mesh}
   */
  mesh(pose, hidden, damageOf = null, glowOf = null) {
    const mats = this.matrices(pose);
    const shown = this.shown(hidden);
    const n = this.faceCount;
    const pos = new Float32Array(n * 12), uv = new Float32Array(n * 8), normal = new Float32Array(n * 12);
    const centre = new Float32Array(n * 3), damage = new Float32Array(n * 4), glow = new Float32Array(n * 4);
    let f = 0;
    for (const b of this.bones) {
      if (!shown.has(b.name)) continue;
      const m = mats.get(b.name);
      const hurt = damageOf ? damageOf(b.name) : 0;
      const lit = glowOf ? glowOf(b.name) : 1;
      for (const cube of b.cubes) {
        const cm = cube.rotation ? compose(m, about(cube.pivot || [0, 0, 0], rot(...cube.rotation), null, null)) : m;
        for (const face of faces(cube)) {
          const [fx, fy, fw, fh] = face.rect;
          if (fw === 0 || fh === 0) continue;
          const o = face.o, s = face.s, t = face.t;
          const corners = [o, add(o, s), add(add(o, s), t), add(o, t)];
          const nrm = norm(apply3(cm.r, cross(s, t)));
          let cx = 0, cy = 0, cz = 0;
          corners.forEach((c, i) => {
            const w = apply3(cm.r, c);
            const x = -(w[0] + cm.t[0]), y = w[1] + cm.t[1], z = w[2] + cm.t[2]; // mirrored back: the game's view
            pos.set([x, y, z], f * 12 + i * 3);
            normal.set([-nrm[0], nrm[1], nrm[2]], f * 12 + i * 3);
            cx += x; cy += y; cz += z;
          });
          const u0 = fx / this.texW, v0 = fy / this.texH, u1 = (fx + fw) / this.texW, v1 = (fy + fh) / this.texH;
          uv.set([u0, v0, u1, v0, u1, v1, u0, v1], f * 8);
          centre.set([cx / 4, cy / 4, cz / 4], f * 3);
          damage.fill(hurt, f * 4, f * 4 + 4);
          glow.fill(lit, f * 4, f * 4 + 4);
          f++;
        }
      }
    }
    const index = new Uint32Array(f * 6);
    for (let i = 0; i < f; i++) index.set([i * 4, i * 4 + 1, i * 4 + 2, i * 4, i * 4 + 2, i * 4 + 3], i * 6);
    return { pos: pos.subarray(0, f * 12), uv: uv.subarray(0, f * 8), normal: normal.subarray(0, f * 12), index,
      depthKey: centre.subarray(0, f * 3), damage: damage.subarray(0, f * 4), glow: glow.subarray(0, f * 4), faces: f };
  }
}

function add(a, b) { return [a[0] + b[0], a[1] + b[1], a[2] + b[2]]; }
function cross(a, b) { return [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]]; }
function norm(v) { const l = Math.hypot(v[0], v[1], v[2]) || 1; return [v[0] / l, v[1] / l, v[2] / l]; }

const FACE_NAMES = ['north', 'south', 'east', 'west', 'up', 'down'];

/**
 * A cube's six faces (geo_preview.faces): each one's texture rect in the file's texture units, its 3D origin and
 * its edge vectors s (across the rect) and t (down it); s x t points out. Box UV, or Bedrock's per-face UV.
 */
function faces(cube) {
  const inf = cube.inflate || 0;
  const [w, h, d] = cube.size;
  const [x0, y0, z0] = [cube.origin[0] - inf, cube.origin[1] - inf, cube.origin[2] - inf];
  const [W, H, D] = [w + 2 * inf, h + 2 * inf, d + 2 * inf];
  const [x1, y1, z1] = [x0 + W, y0 + H, z0 + D];
  const geom = [
    { o: [x0, y1, z0], s: [W, 0, 0], t: [0, -H, 0] },   // north (front, -z)
    { o: [x1, y1, z1], s: [-W, 0, 0], t: [0, -H, 0] },  // south
    { o: [x1, y1, z0], s: [0, 0, D], t: [0, -H, 0] },   // east (+x in the file)
    { o: [x0, y1, z1], s: [0, 0, -D], t: [0, -H, 0] },  // west
    { o: [x1, y1, z0], s: [-W, 0, 0], t: [0, 0, D] },   // top
    { o: [x1, y0, z1], s: [-W, 0, 0], t: [0, 0, -D] },  // bottom
  ];
  let rects;
  if (Array.isArray(cube.uv)) {
    const [u, v] = cube.uv;
    rects = [[u + d, v + d, w, h], [u + 2 * d + w, v + d, w, h], [u, v + d, d, h], [u + d + w, v + d, d, h],
      [u + d, v, w, d], [u + d + w, v, w, d]];
  } else {
    rects = FACE_NAMES.map((name) => {
      const fu = cube.uv?.[name];
      return fu ? [fu.uv[0], fu.uv[1], fu.uv_size[0], fu.uv_size[1]] : [0, 0, 0, 0];
    });
  }
  return geom.map((g, i) => ({ ...g, rect: rects[i] }));
}

/** The highest and widest the model reaches at rest, in model pixels, to frame the camera. */
export function bounds(mesh) {
  const lo = [Infinity, Infinity, Infinity], hi = [-Infinity, -Infinity, -Infinity];
  for (let i = 0; i < mesh.pos.length; i += 3) {
    for (let k = 0; k < 3; k++) {
      lo[k] = Math.min(lo[k], mesh.pos[i + k]);
      hi[k] = Math.max(hi[k], mesh.pos[i + k]);
    }
  }
  return { lo, hi };
}
