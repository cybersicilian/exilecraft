// WebGL2 drawing for the viewer: the skinned model lit as Minecraft lights an entity, its glowmask full bright,
// see-through texels drawn see-through after the solid ones, its damage cracks as the game's crack shader keeps them
// (rendertype_boss_cracks.fsh), and a block grid, a player for scale and hit rings.

const MODEL_VS = `#version 300 es
in vec3 aPos; in vec2 aUv; in vec3 aNormal; in float aDamage; in float aGlow;
uniform mat4 uViewProj; uniform float uSky;
out vec2 vUv; out float vShade; out float vThreshold; out float vGlow;
// Minecraft's two entity lights and its 0.4 ambient, 0.6 per light (minecraft_mix_light).
const vec3 L0 = vec3(0.2, 1.0, -0.7) / 1.2369;
const vec3 L1 = vec3(-0.2, 1.0, 0.7) / 1.2369;
void main() {
  vUv = aUv;
  vGlow = aGlow; // the bone's glow strength: the game's glow layer blends by alpha
  float d = max(0.0, dot(aNormal, L0)) * 0.6 + max(0.0, dot(aNormal, L1)) * 0.6;
  vShade = min(1.0, 0.4 + d) * uSky;
  vThreshold = clamp(floor((1.0 - aDamage) * 255.0 + 0.5), 1.0, 255.0) / 255.0; // BossCracks.colour's alpha
  gl_Position = uViewProj * vec4(aPos, 1.0);
}`;

const MODEL_FS = `#version 300 es
precision highp float;
in vec2 vUv; in float vShade; in float vThreshold; in float vGlow;
uniform sampler2D uTex; uniform sampler2D uGlow; uniform float uHasGlow; uniform int uPass;
uniform sampler2D uCrack; uniform float uHasCrack; uniform sampler2D uHeat; uniform float uHasHeat;
out vec4 o;
void main() {
  vec4 b = texture(uTex, vUv);
  vec4 g = texture(uGlow, vUv) * uHasGlow;
  if (uPass == 0 && b.a < 0.996) discard;
  if (uPass == 1 && (b.a >= 0.996 || b.a < 0.004)) discard;
  // The heat sheet (HeatSheet) full bright over the skin, then the glowmask, each as strongly as the bone glows.
  vec4 h = texture(uHeat, vUv) * uHasHeat;
  o = vec4(mix(mix(b.rgb * vShade, h.rgb, h.a * vGlow), g.rgb, g.a * vGlow), b.a);
  // A damage texel shows once its alpha reaches the bone's threshold; its newest texels glint (blood red where wet,
  // never on the dark fringe), molten ones glow. Flags: blue's lowest bit glows, green's is wet, red's is quiet.
  vec4 c = texture(uCrack, vUv) * uHasCrack;
  if (c.a > 0.0 && c.a + 0.5 / 255.0 >= vThreshold) {
    float glow = mod(floor(c.b * 255.0 + 0.5), 2.0);
    float wet = mod(floor(c.g * 255.0 + 0.5), 2.0);
    float quiet = mod(floor(c.r * 255.0 + 0.5), 2.0);
    float tip = (1.0 - quiet) * (1.0 - clamp((c.a - vThreshold) * 255.0 / 16.0, 0.0, 1.0));
    vec3 glint = mix(vec3(1.0, 0.96, 0.86), vec3(0.95, 0.16, 0.12), wet);
    o = vec4(mix(c.rgb, glint, tip * 0.6) * mix(vShade, 1.0, glow), 1.0);
  }
}`;

const SOLID_VS = `#version 300 es
in vec3 aPos; in vec4 aColor; uniform mat4 uViewProj; out vec4 vColor;
void main() { vColor = aColor; gl_Position = uViewProj * vec4(aPos, 1.0); }`;

const SOLID_FS = `#version 300 es
precision highp float; in vec4 vColor; out vec4 o; void main() { o = vColor; }`;

function program(gl, vs, fs) {
  const p = gl.createProgram();
  for (const [type, src] of [[gl.VERTEX_SHADER, vs], [gl.FRAGMENT_SHADER, fs]]) {
    const s = gl.createShader(type);
    gl.shaderSource(s, src);
    gl.compileShader(s);
    if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(s) || 'shader');
    gl.attachShader(p, s);
  }
  gl.linkProgram(p);
  if (!gl.getProgramParameter(p, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(p) || 'link');
  return p;
}

/** @typedef {{yaw: number, pitch: number, dist: number, target: number[]}} Camera  degrees and model pixels */

export function viewProj(cam, aspect) {
  const y = (cam.yaw * Math.PI) / 180, p = (cam.pitch * Math.PI) / 180;
  const eye = [cam.target[0] + Math.sin(y) * Math.cos(p) * cam.dist, cam.target[1] + Math.sin(p) * cam.dist,
    cam.target[2] - Math.cos(y) * Math.cos(p) * cam.dist];
  return mul4(perspective(35, aspect, 2, 8000), lookAt(eye, cam.target));
}

function perspective(fov, aspect, near, far) {
  const f = 1 / Math.tan((fov * Math.PI) / 360), nf = 1 / (near - far);
  return [f / aspect, 0, 0, 0, 0, f, 0, 0, 0, 0, (far + near) * nf, -1, 0, 0, 2 * far * near * nf, 0];
}

function lookAt(eye, at) {
  const z = normalize([eye[0] - at[0], eye[1] - at[1], eye[2] - at[2]]);
  const x = normalize(cross([0, 1, 0], z));
  const y = cross(z, x);
  return [x[0], y[0], z[0], 0, x[1], y[1], z[1], 0, x[2], y[2], z[2], 0,
    -dot(x, eye), -dot(y, eye), -dot(z, eye), 1];
}

function mul4(a, b) { // column-major a * b
  const o = new Array(16).fill(0);
  for (let c = 0; c < 4; c++) for (let r = 0; r < 4; r++) for (let k = 0; k < 4; k++) o[c * 4 + r] += a[k * 4 + r] * b[c * 4 + k];
  return o;
}

function normalize(v) { const l = Math.hypot(...v) || 1; return v.map((c) => c / l); }
function cross(a, b) { return [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]]; }
function dot(a, b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }

export class Renderer {
  /** @param {HTMLCanvasElement} canvas */
  constructor(canvas) {
    const gl = canvas.getContext('webgl2', { alpha: false, antialias: true });
    if (!gl) throw new Error('WebGL2 is not available');
    this.gl = gl;
    this.canvas = canvas;
    this.model = program(gl, MODEL_VS, MODEL_FS);
    this.solid = program(gl, SOLID_VS, SOLID_FS);
    this.buf = { pos: gl.createBuffer(), uv: gl.createBuffer(), normal: gl.createBuffer(), damage: gl.createBuffer(),
      glow: gl.createBuffer(), index: gl.createBuffer(), sorted: gl.createBuffer(), solid: gl.createBuffer() };
    this.tex = this.texture(null);
    this.glow = this.texture(null);
    this.crack = this.texture(null);
    this.heat = this.texture(null);
    this.hasGlow = 0;
    this.hasCrack = 0;
    this.hasHeat = 0;
  }

  texture(bitmap) {
    const gl = this.gl;
    const t = gl.createTexture();
    gl.bindTexture(gl.TEXTURE_2D, t);
    gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, false);
    if (bitmap) gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, bitmap);
    else gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, 1, 1, 0, gl.RGBA, gl.UNSIGNED_BYTE, new Uint8Array([0, 0, 0, 0]));
    for (const [k, v] of [[gl.TEXTURE_MIN_FILTER, gl.NEAREST], [gl.TEXTURE_MAG_FILTER, gl.NEAREST],
      [gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE]]) gl.texParameteri(gl.TEXTURE_2D, k, v);
    return t;
  }

  /** The skin, its glowmask, its crack map and its heat sheet (any but the skin may be null). */
  setTextures(base, glow, crack = null, heat = null) {
    // the last model's go first: the gallery draws dozens of models through one renderer
    for (const t of [this.tex, this.glow, this.crack, this.heat]) this.gl.deleteTexture(t);
    this.tex = this.texture(base);
    this.glow = this.texture(glow);
    this.crack = this.texture(crack);
    this.heat = this.texture(heat);
    this.hasGlow = glow ? 1 : 0;
    this.hasCrack = crack ? 1 : 0;
    this.hasHeat = heat ? 1 : 0;
  }

  resize() {
    const dpr = window.devicePixelRatio || 1;
    const w = Math.round(this.canvas.clientWidth * dpr), h = Math.round(this.canvas.clientHeight * dpr);
    if (this.canvas.width !== w || this.canvas.height !== h) { this.canvas.width = w; this.canvas.height = h; }
    this.gl.viewport(0, 0, w, h);
    return w / Math.max(1, h);
  }

  /**
   * @param {import('./geo.js').Mesh|null} mesh
   * @param {Camera} cam
   * @param {{sky: number, lines: number[], tris: number[], fx?: number[]}} scene  solid lines and triangles, and
   *   the particles' triangles: x y z r g b a each
   */
  draw(mesh, cam, scene) {
    const gl = this.gl;
    const vp = viewProj(cam, this.resize());
    gl.clearColor(0.11, 0.1, 0.13, 1);
    gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
    gl.enable(gl.DEPTH_TEST);
    gl.disable(gl.CULL_FACE);
    this.drawSolid(vp, scene.tris, gl.TRIANGLES);
    this.drawSolid(vp, scene.lines, gl.LINES);
    if (mesh && mesh.faces) this.drawModel(vp, mesh, cam, scene.sky);
    if (scene.fx?.length) { // the clip's particles, over the model, hidden behind it, not hiding one another
      gl.depthMask(false);
      this.drawSolid(vp, scene.fx, gl.TRIANGLES);
      gl.depthMask(true);
    }
  }

  /** Turns off every vertex array, so one program's arrays never reach the next draw. */
  clearArrays() {
    for (let i = 0; i < 8; i++) this.gl.disableVertexAttribArray(i);
  }

  drawSolid(vp, data, mode) {
    if (!data.length) return;
    const gl = this.gl;
    this.clearArrays();
    gl.useProgram(this.solid);
    gl.uniformMatrix4fv(gl.getUniformLocation(this.solid, 'uViewProj'), false, vp);
    gl.bindBuffer(gl.ARRAY_BUFFER, this.buf.solid);
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(data), gl.DYNAMIC_DRAW);
    const aPos = gl.getAttribLocation(this.solid, 'aPos'), aColor = gl.getAttribLocation(this.solid, 'aColor');
    gl.enableVertexAttribArray(aPos);
    gl.vertexAttribPointer(aPos, 3, gl.FLOAT, false, 28, 0);
    gl.enableVertexAttribArray(aColor);
    gl.vertexAttribPointer(aColor, 4, gl.FLOAT, false, 28, 12);
    gl.enable(gl.BLEND);
    gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA);
    gl.drawArrays(mode, 0, data.length / 7);
  }

  drawModel(vp, mesh, cam, sky) {
    const gl = this.gl, p = this.model;
    this.clearArrays();
    gl.useProgram(p);
    gl.uniformMatrix4fv(gl.getUniformLocation(p, 'uViewProj'), false, vp);
    gl.uniform1f(gl.getUniformLocation(p, 'uSky'), sky);
    gl.uniform1f(gl.getUniformLocation(p, 'uHasGlow'), this.hasGlow);
    gl.activeTexture(gl.TEXTURE0);
    gl.bindTexture(gl.TEXTURE_2D, this.tex);
    gl.uniform1i(gl.getUniformLocation(p, 'uTex'), 0);
    gl.activeTexture(gl.TEXTURE1);
    gl.bindTexture(gl.TEXTURE_2D, this.glow);
    gl.uniform1i(gl.getUniformLocation(p, 'uGlow'), 1);
    gl.activeTexture(gl.TEXTURE2);
    gl.bindTexture(gl.TEXTURE_2D, this.crack);
    gl.uniform1i(gl.getUniformLocation(p, 'uCrack'), 2);
    gl.uniform1f(gl.getUniformLocation(p, 'uHasCrack'), this.hasCrack);
    gl.activeTexture(gl.TEXTURE3);
    gl.bindTexture(gl.TEXTURE_2D, this.heat);
    gl.uniform1i(gl.getUniformLocation(p, 'uHeat'), 3);
    gl.uniform1f(gl.getUniformLocation(p, 'uHasHeat'), this.hasHeat);
    for (const [key, name, data, size] of [['pos', 'aPos', mesh.pos, 3], ['uv', 'aUv', mesh.uv, 2],
      ['normal', 'aNormal', mesh.normal, 3], ['damage', 'aDamage', mesh.damage, 1], ['glow', 'aGlow', mesh.glow, 1]]) {
      const loc = gl.getAttribLocation(p, name);
      if (loc < 0) continue;
      gl.bindBuffer(gl.ARRAY_BUFFER, this.buf[key]);
      gl.bufferData(gl.ARRAY_BUFFER, data, gl.DYNAMIC_DRAW);
      gl.enableVertexAttribArray(loc);
      gl.vertexAttribPointer(loc, size, gl.FLOAT, false, 0, 0);
    }
    const pass = gl.getUniformLocation(p, 'uPass');
    // Solid texels first, writing depth; then see-through ones back to front over them.
    gl.disable(gl.BLEND);
    gl.depthMask(true);
    gl.uniform1i(pass, 0);
    gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, this.buf.index);
    gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, mesh.index.subarray(0, mesh.faces * 6), gl.DYNAMIC_DRAW);
    gl.drawElements(gl.TRIANGLES, mesh.faces * 6, gl.UNSIGNED_INT, 0);
    gl.enable(gl.BLEND);
    gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA);
    gl.depthMask(false);
    gl.uniform1i(pass, 1);
    gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, this.buf.sorted);
    gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, backToFront(mesh, cam), gl.DYNAMIC_DRAW);
    gl.drawElements(gl.TRIANGLES, mesh.faces * 6, gl.UNSIGNED_INT, 0);
    gl.depthMask(true);
  }
}

function backToFront(mesh, cam) {
  const y = (cam.yaw * Math.PI) / 180, p = (cam.pitch * Math.PI) / 180;
  const dir = [Math.sin(y) * Math.cos(p), Math.sin(p), -Math.cos(y) * Math.cos(p)]; // toward the eye
  const order = Array.from({ length: mesh.faces }, (_, i) => i);
  const k = mesh.depthKey;
  order.sort((a, b) => (k[a * 3] * dir[0] + k[a * 3 + 1] * dir[1] + k[a * 3 + 2] * dir[2])
    - (k[b * 3] * dir[0] + k[b * 3 + 1] * dir[1] + k[b * 3 + 2] * dir[2]));
  const out = new Uint32Array(mesh.faces * 6);
  order.forEach((f, i) => out.set([f * 4, f * 4 + 1, f * 4 + 2, f * 4, f * 4 + 2, f * 4 + 3], i * 6));
  return out;
}

/** Ground grid lines a block apart, the front marked, as x y z r g b a vertices. */
export function grid(blocks) {
  const out = [];
  const span = blocks * 16;
  for (let i = -blocks; i <= blocks; i++) {
    const a = i === 0 ? 0.35 : 0.12;
    out.push(i * 16, 0, -span, 1, 1, 1, a, i * 16, 0, span, 1, 1, 1, a);
    out.push(-span, 0, i * 16, 1, 1, 1, a, span, 0, i * 16, 1, 1, 1, a);
  }
  out.push(0, 0.2, 0, 1, 0.8, 0.3, 0.9, 0, 0.2, -40, 1, 0.8, 0.3, 0.9); // the way it faces
  out.push(0, 0.2, -40, 1, 0.8, 0.3, 0.9, -5, 0.2, -32, 1, 0.8, 0.3, 0.9, 0, 0.2, -40, 1, 0.8, 0.3, 0.9, 5, 0.2, -32, 1, 0.8, 0.3, 0.9);
  return out;
}

/** A ground ring of radius blocks round at = [x, z] (model pixels, the game's axes), for where a blow lands. */
export function ring(at, radius, alpha) {
  const out = [];
  const n = 48, [cx, cz] = at, r = radius * 16;
  for (let i = 0; i < n; i++) {
    const a0 = (i / n) * Math.PI * 2, a1 = ((i + 1) / n) * Math.PI * 2;
    out.push(cx + Math.cos(a0) * r, 0.5, cz + Math.sin(a0) * r, 1, 0.35, 0.2, alpha,
      cx + Math.cos(a1) * r, 0.5, cz + Math.sin(a1) * r, 1, 0.35, 0.2, alpha);
  }
  return out;
}

/** A plain player (32 px, a block wide at the shoulders) standing at (x, z), as shaded triangles. */
export function player(x, z) {
  const boxes = [[-4, 0, -2, 4, 12, 4], [0, 0, -2, 4, 12, 4], [-4, 12, -2, 8, 12, 4], [-8, 12, -2, 4, 12, 4],
    [4, 12, -2, 4, 12, 4], [-4, 24, -4, 8, 8, 8]];
  const out = [];
  for (const [bx, by, bz, w, h, d] of boxes) {
    const x0 = x + bx, x1 = x0 + w, y0 = by, y1 = by + h, z0 = z + bz, z1 = z0 + d;
    const quads = [
      [[x0, y0, z0], [x1, y0, z0], [x1, y1, z0], [x0, y1, z0], 0.8], [[x0, y0, z1], [x1, y0, z1], [x1, y1, z1], [x0, y1, z1], 0.8],
      [[x0, y0, z0], [x0, y0, z1], [x0, y1, z1], [x0, y1, z0], 0.6], [[x1, y0, z0], [x1, y0, z1], [x1, y1, z1], [x1, y1, z0], 0.6],
      [[x0, y1, z0], [x1, y1, z0], [x1, y1, z1], [x0, y1, z1], 1.0], [[x0, y0, z0], [x1, y0, z0], [x1, y0, z1], [x0, y0, z1], 0.5],
    ];
    for (const [a, b, c, d2, s] of quads) {
      for (const v of [a, b, c, a, c, d2]) out.push(v[0], v[1], v[2], 0.45 * s, 0.55 * s, 0.7 * s, 1);
    }
  }
  return out;
}
