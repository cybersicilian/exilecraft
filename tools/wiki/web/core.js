/* Starfall Wiki: state, sprites and indexes. build.py joins web/*.js in name order inside one strict IIFE. */
let W, SP;
const $ = (s, el = document) => el.querySelector(s);
const esc = s => String(s ?? "").replace(/[&<>"']/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
const slugify = s => String(s).toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "");
const TYPE = { item: "Items", block: "Blocks", mob: "Mobs", boss: "Bosses", biome: "Biomes", npc: "Town folk", potion: "Potions",
  food: "Food", skill: "Skills", perk: "Perks", feat: "Feats", background: "Backgrounds", material: "Materials", species: "Flora and fauna",
  ingredient: "Alchemy ingredients", station: "Crafting stations", vehicle: "Vehicles", room: "Rooms", act: "Acts", mod: "Mods", chest: "Loot chests",
  set: "Sets", structure: "Structures", mechanic: "Mechanics" };
const ONE = { item: "Item", block: "Block", mob: "Mob", boss: "Boss", biome: "Place", npc: "Town folk", potion: "Brew", food: "Food",
  skill: "Skill", perk: "Perk", feat: "Feat", background: "Background", material: "Material", species: "Species", ingredient: "Ingredient",
  station: "Station", vehicle: "Vehicle", room: "Room", act: "Act", mod: "Mod", chest: "Loot chest", guide: "Guide",
  set: "Set", structure: "Structure", mechanic: "Mechanic" };
const BROWSE = ["item", "block", "material", "mob", "boss", "biome", "npc", "potion", "ingredient", "food", "species", "skill", "perk", "feat", "background", "station", "vehicle", "room", "set", "structure", "mechanic", "chest", "mod"];

/* ------------------------------------------------ sprites */
const imgCache = new Map();
function loadImg(src) {
  if (imgCache.has(src)) return imgCache.get(src);
  const p = new Promise(res => { const i = new Image(); i.onload = () => res(i); i.onerror = () => res(null); i.src = src; });
  imgCache.set(src, p); return p;
}
const spriteCache = new Map();
async function spriteURL(sp) {
  const key = JSON.stringify(sp);
  if (spriteCache.has(key)) return spriteCache.get(key);
  const job = (async () => {
    if (sp.i) { const im = SP[sp.i] && await loadImg(SP[sp.i]); if (!im) return null; return frame(im); }
    if (sp.b) {
      const [ti, si, ri] = await Promise.all(sp.b.map(t => SP[t] ? loadImg(SP[t]) : null));
      if (!ti && !si) return null;
      return cube(ti || si, si || ti, ri || si || ti);
    }
    if (sp.l) { // layered flat item
      const ims = await Promise.all(sp.l.map(k => SP[k] ? loadImg(SP[k]) : null));
      const ok = ims.filter(Boolean); if (!ok.length) return null;
      const w = ok[0].width, c = document.createElement("canvas"); c.width = c.height = w;
      const g = c.getContext("2d"); g.imageSmoothingEnabled = false;
      for (const im of ok) g.drawImage(im, 0, 0, im.width, im.width, 0, 0, w, w);
      return c.toDataURL();
    }
    if (sp.q) return model3d(SP["q:" + sp.q]);
    if (sp.p) return SP["portrait:" + sp.p] || null; // a picture from tools/wiki/portraits
    if (sp.f) { const im = SP[sp.f] && await loadImg(SP[sp.f]); if (!im) return null; return face(im); }
    if (sp.e) {
      const im = SP[sp.e] && await loadImg(SP[sp.e]);
      if (!im) return null;
      const w = im.naturalWidth, h = im.naturalHeight, u = w / 64;
      if (!(w >= 64 && (h === w || h * 2 === w))) return SP[sp.e];
      // humanoid and creeper-style layouts: the head's front face sits at (8, 8) in 64-wide units
      const c = document.createElement("canvas"); c.width = c.height = 64;
      const g = c.getContext("2d"); g.imageSmoothingEnabled = false;
      g.drawImage(im, 8 * u, 8 * u, 8 * u, 8 * u, 0, 0, 64, 64);
      if (h * 2 !== w) g.drawImage(im, 40 * u, 8 * u, 8 * u, 8 * u, 0, 0, 64, 64);  // hat layer on 64x64 skins
      return c.toDataURL();
    }
    return null;
  })();
  spriteCache.set(key, job); return job;
}
async function model3d(quads) { // a rendered 3D model: textured quads from build.py's models.py
  if (!quads || !quads.length) return null;
  const ims = new Map();
  await Promise.all([...new Set(quads.map(q => q[0]))].map(async k => ims.set(k, SP[k] ? await loadImg(SP[k]) : null)));
  const S = 128, k = S / 64, c = document.createElement("canvas"); c.width = c.height = S;
  const g = c.getContext("2d"); g.imageSmoothingEnabled = false;
  for (const [t, u0, v0, u1, v1, ax, ay, bx, by, cx, cy, shade] of quads) {
    const im = ims.get(t); if (!im) continue;
    const W = im.width, H = Math.min(im.height, im.width) || W; // first frame of animated strips
    const sx = u0 * W, sy = v0 * H, sw = Math.max((u1 - u0) * W, .01), sh = Math.max((v1 - v0) * H, .01);
    g.save();
    g.setTransform((bx - ax) * k / sw, (by - ay) * k / sw, (cx - ax) * k / sh, (cy - ay) * k / sh, ax * k, ay * k);
    // pad the source a hair so neighbouring faces meet without seams
    g.drawImage(im, sx, sy, sw, sh, -0.02 * sw, -0.02 * sh, sw * 1.04, sh * 1.04);
    if (shade) {
      g.globalCompositeOperation = "source-atop";
      g.fillStyle = `rgba(0,0,0,${shade})`; g.fillRect(-0.02 * sw, -0.02 * sh, sw * 1.04, sh * 1.04);
    }
    g.restore();
  }
  return c.toDataURL();
}
function frame(im) { // first frame of an animated strip
  if (im.height <= im.width) return im.src;
  const c = document.createElement("canvas"); c.width = c.height = im.width;
  c.getContext("2d").drawImage(im, 0, 0, im.width, im.width, 0, 0, im.width, im.width);
  return c.toDataURL();
}
function face(im) { // the front of a 64x64 skin's head
  const s = im.width / 64, c = document.createElement("canvas"); c.width = c.height = 8 * s;
  const x = c.getContext("2d"); x.imageSmoothingEnabled = false;
  x.drawImage(im, 8 * s, 8 * s, 8 * s, 8 * s, 0, 0, 8 * s, 8 * s);
  x.drawImage(im, 40 * s, 8 * s, 8 * s, 8 * s, 0, 0, 8 * s, 8 * s);
  return c.toDataURL();
}
function cube(top, side, right) { // an isometric block from its top and side textures
  const S = 64, c = document.createElement("canvas"); c.width = c.height = S;
  const x = c.getContext("2d"); x.imageSmoothingEnabled = false;
  const tw = top.width, sw = side.width;
  const face = (img, w, a, b, cc, d, e, f, shade) => {
    x.setTransform(a / w, b / w, cc / w, d / w, e, f);
    x.drawImage(img, 0, 0, w, w, 0, 0, w, w);
    if (shade) { x.fillStyle = `rgba(0,0,0,${shade})`; x.fillRect(0, 0, w, w); }
  };
  face(top, tw, S / 2, -S / 4, S / 2, S / 4, 0, S / 4, 0);
  face(side, sw, S / 2, S / 4, 0, S / 2, 0, S / 4, .18);
  face(right, right.width, S / 2, -S / 4, 0, S / 2, S / 2, S / 2, .36);
  x.setTransform(1, 0, 0, 1, 0, 0);
  return c.toDataURL();
}
function glyph(title, k) {
  const ini = String(title || "?").replace(/^the /i, "").split(/\s+/).slice(0, 2).map(w => w[0] || "").join("").toUpperCase();
  return `<span class="glyph k-${esc(k || "item")}">${esc(ini)}</span>`;
}
const METAL = { copper: "#d0784a", tin: "#c9ccd1", iron: "#c9a594", gold: "#f2c84b", silver: "#dfe6ea", bronze: "#c88a45", lead: "#7d7f9a", zinc: "#b7c9c2", nickel: "#cfc79a", brass: "#e0b65a" };
function fluidSlot(fl, n, cls = "") {
  const sp = (W.fsp || {})[fl];
  if (sp) return slotHTML(sp, W.fluids[fl] || fl, "potion", n ? n + " mB" : "", cls);
  const name = (W.fluids[fl] || fl).toLowerCase(), m = Object.keys(METAL).find(k => name.includes(k));
  const c = m ? METAL[m] : /lava|molten|blaze/.test(name) ? "#e0703a" : "#5b8fc9";
  return `<span class="slot ${cls}"><span class="drop" style="--fc:${c}"></span>${n ? `<span class="n">${esc(n)}</span>` : ""}</span>`;
}
function slotHTML(sp, title, k, n, cls = "") {
  const id = "s" + Math.random().toString(36).slice(2, 9);
  if (sp) queueMicrotask(() => spriteURL(sp).then(u => { const el = document.getElementById(id); if (el && u) { const k = el.querySelector(".n"); el.innerHTML = `<img alt="" src="${u}">` + (k ? k.outerHTML : ""); } }));
  return `<span class="slot ${cls}" id="${id}">${glyph(title, k)}${n && n != 1 ? `<span class="n">${esc(n)}</span>` : ""}</span>`;
}

/* ------------------------------------------------ indexes */
let PAGES, BYSLUG, CATS, BYID, BYTITLE;
function index() {
  PAGES = W.pages; BYSLUG = new Map(); CATS = new Map(); BYID = new Map(); BYTITLE = new Map();
  for (const p of PAGES) {
    BYSLUG.set(p.s, p);
    if (p.id) BYID.set(p.id, p);
    BYTITLE.set(p.t.toLowerCase(), p);
    for (const c of p.c || []) { if (!CATS.has(c)) CATS.set(c, []); CATS.get(c).push(p); }
  }
  for (const g of W.guides) BYSLUG.set(g.s, g);
}
const catSlug = c => "cat-" + slugify(c);
function catFromSlug(s) { for (const c of CATS.keys()) if (catSlug(c) === s) return c; return null; }
function itemInfo(rid) {
  const p = BYID.get(rid); const it = W.items[rid] || {};
  return { t: p ? p.t : (it.t || rid.split(":").pop().replace(/_/g, " ")), s: p ? p.s : it.s, sp: p ? p.sp : it.sp, k: p ? p.k : "item" };
}
function itemLink(rid, n) {
  if (rid.startsWith("#")) return tagLink(rid.slice(1), n);
  const i = itemInfo(rid);
  const name = i.s ? `<a href="#${i.s}">${esc(i.t)}</a>` : `<span>${esc(i.t)}</span>`;
  return `<span class="il">${slotHTML(i.sp, i.t, i.k)}${name}${n && n != 1 ? ` <span class="c">×${esc(n)}</span>` : ""}</span>`;
}
const cyclers = [];
function tagLink(tag, n, opts) {
  const mem = opts || W.tags[tag] || [];
  const id = "t" + Math.random().toString(36).slice(2, 9);
  if (mem.length > 1) cyclers.push({ id, mem, i: 0 });
  const first = mem[0] ? itemInfo(mem[0]) : null;
  const label = tag ? `<span title="Any item tagged ${esc(tag)}">Any ${esc(tagName(tag))}</span>` : (first ? (first.s ? `<a href="#${first.s}">${esc(first.t)}</a>` : esc(first.t)) : "");
  return `<span class="il" id="${id}">${slotHTML(first && first.sp, first ? first.t : tag, "item")}${label}${n && n != 1 ? ` <span class="c">×${esc(n)}</span>` : ""}</span>`;
}
function tagName(tag) { const p = tag.split(":").pop().split("/"); return (p.length > 1 ? p.slice(1).join(" ") + " " + p[0] : p[0]).replace(/_/g, " "); }
setInterval(() => {
  for (const c of cyclers) {
    const el = document.getElementById(c.id); if (!el) continue;
    c.i = (c.i + 1) % c.mem.length; const inf = itemInfo(c.mem[c.i]);
    const slot = el.querySelector(".slot");
    const keep = slot && slot.querySelector(".n"), tail = keep ? keep.outerHTML : "";
    if (inf.sp) spriteURL(inf.sp).then(u => { if (u && slot) slot.innerHTML = `<img alt="" src="${u}">` + tail; });
    else if (slot) slot.innerHTML = glyph(inf.t, "item") + tail;
    slot && (slot.title = inf.t);
  }
}, 1200);
function hydrate(root) {
  root.querySelectorAll(".il[data-i]").forEach(el => {
    const rid = el.dataset.i, n = el.dataset.n;
    el.outerHTML = rid.startsWith("#") ? tagLink(rid.slice(1), n) : itemLink(rid, n);
  });
}
function slotFor(s) {
  if (s.fl) return `<span class="il">${fluidSlot(s.fl)}<span>${esc(W.fluids[s.fl] || s.fl)}</span>${s.n ? ` <span class="c">${esc(s.n)} mB</span>` : ""}</span>`;
  if (s.tag) return tagLink(s.tag, s.n, s.o);
  if ((s.o || []).length > 1) return tagLink("", s.n, s.o);
  return s.o && s.o[0] ? itemLink(s.o[0], s.n) : "?";
}

