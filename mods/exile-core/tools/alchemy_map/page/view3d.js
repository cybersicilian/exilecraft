/* The 3D cauldron: the property plane lies flat, reagents lift or sink each brew, and every potion is a globule.
   Plain canvas with its own projection, so the page loads no library. World axes: x east, y north, z up. */
function View3D(canvas, api) {
  const CAM = { tilt: [-0.5, 0.62], side: [0, 0.1], top: [0, Math.PI / 2] };
  let yaw = CAM.tilt[0], pitch = CAM.tilt[1], target = null, hover = null, spin = true, raf = 0, last = 0;
  const ctx = canvas.getContext("2d"), reduce = matchMedia("(prefers-reduced-motion: reduce)");
  let W = 0, H = 0, dpr = 1, hits = [];

  function size() {
    const r = canvas.getBoundingClientRect();
    dpr = window.devicePixelRatio || 1; W = r.width; H = r.width;
    canvas.width = Math.round(W * dpr); canvas.height = Math.round(H * dpr);
    draw();
  }
  const css = () => {
    const s = getComputedStyle(document.documentElement), v = n => s.getPropertyValue(n).trim();
    return { ink: v("--ink"), muted: v("--muted"), paper: v("--paper"), chart: v("--chart"), line: v("--chart-line"),
      curdle: v("--curdle"), far: v("--far"), deep: v("--deep"), proposed: v("--proposed"), fresh: v("--fresh"),
      flask: v("--flask"), draught: v("--draught"), coating: v("--coating"), label: v("--f-label") };
  };

  // Rotate about z by yaw, tilt by pitch (pitch = camera elevation), then a gentle perspective.
  function proj(x, y, z, R, k) {
    const cy = Math.cos(yaw), sy = Math.sin(yaw), cp = Math.cos(pitch), sp = Math.sin(pitch);
    const x1 = x * cy - y * sy, y1 = x * sy + y * cy;
    const depth = -y1 * cp + z * sp, f = 1 / (1 - depth / (R * 4.5));
    return { x: W / 2 + x1 * k * f, y: H * 0.5 - (y1 * sp + z * cp) * k * f, f, depth };
  }
  function ring(R0, z, M, k) {
    const pts = [];
    for (let i = 0; i <= 96; i++) { const a = i / 96 * 2 * Math.PI; pts.push(proj(R0 * Math.sin(a), R0 * Math.cos(a), z, M, k)); }
    return pts;
  }
  function path(pts) { ctx.beginPath(); pts.forEach((p, i) => i ? ctx.lineTo(p.x, p.y) : ctx.moveTo(p.x, p.y)); }
  function shade(hex, t) { // mix a #rrggbb toward white (t>0) or black (t<0)
    const n = parseInt(hex.replace("#", ""), 16), c = [n >> 16, (n >> 8) & 255, n & 255];
    return "rgb(" + c.map(v => Math.round(t > 0 ? v + (255 - v) * t : v * (1 + t))).join(",") + ")";
  }

  function globule(e, p, rad, C, opt) {
    const base = C[e.kind] || C.draught;
    const g = ctx.createRadialGradient(p.x - rad * .35, p.y - rad * .4, rad * .1, p.x, p.y, rad);
    g.addColorStop(0, shade(base, .55)); g.addColorStop(.55, base); g.addColorStop(1, shade(base, -.45));
    ctx.globalAlpha = opt.under ? .55 : .95;
    ctx.beginPath(); ctx.arc(p.x, p.y, rad, 0, 2 * Math.PI); ctx.fillStyle = g; ctx.fill();
    ctx.globalAlpha = opt.under ? .4 : .85;
    ctx.beginPath(); ctx.ellipse(p.x - rad * .32, p.y - rad * .42, rad * .28, rad * .16, -.5, 0, 2 * Math.PI);
    ctx.fillStyle = "rgba(255,255,255,.7)"; ctx.fill();
    ctx.globalAlpha = 1;
    if (opt.ring && e.wave > 1) {
      ctx.beginPath(); ctx.arc(p.x, p.y, rad + 2.5, 0, 2 * Math.PI);
      ctx.setLineDash(e.wave === 2 ? [4, 3] : []); ctx.lineWidth = 2;
      ctx.strokeStyle = e.wave === 2 ? C.proposed : C.fresh; ctx.stroke(); ctx.setLineDash([]);
    }
    if (opt.sel) { ctx.beginPath(); ctx.arc(p.x, p.y, rad + 6, 0, 2 * Math.PI); ctx.lineWidth = 2.5; ctx.strokeStyle = C.ink; ctx.stroke(); }
  }

  function draw() {
    if (!W) return;
    const C = css(), b = api.base(), m = D.maps[b], R = m.radius, ZR = m.depth || (R >= 20 ? 9 : 6);
    const k = Math.min((W - 150) / (2 * (R + 2)), H / (2 * (R * Math.sin(pitch) + ZR * Math.cos(pitch) + 3)));
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0); ctx.clearRect(0, 0, W, H);
    ctx.fillStyle = C.paper; ctx.fillRect(0, 0, W, H);
    const list = api.nodes(b), sel = api.sel(), lab = api.labels(), ringOn = api.rings();
    const items = list.map(e => ({ e, z: e.z || 0, p: proj(e.x, e.y, e.z || 0, R, k), s: proj(e.x, e.y, 0, R, k) }));
    const under = items.filter(o => o.z < 0).sort((a, b) => a.p.depth - b.p.depth);
    const over = items.filter(o => o.z >= 0).sort((a, b) => a.p.depth - b.p.depth);
    const font = (px, w) => `${w || 500} ${px}px ${C.label}`;

    // the well below the surface, so sunk brews read as under the liquid
    path(ring(R, -ZR, R, k)); ctx.fillStyle = C.deep; ctx.globalAlpha = .35; ctx.fill(); ctx.globalAlpha = 1;
    ctx.strokeStyle = C.line; ctx.lineWidth = 1; ctx.setLineDash([3, 4]); ctx.stroke(); ctx.setLineDash([]);
    const axis = (z0, z1) => { const a = proj(0, 0, z0, R, k), c = proj(0, 0, z1, R, k); ctx.beginPath(); ctx.moveTo(a.x, a.y); ctx.lineTo(c.x, c.y); };
    ctx.strokeStyle = C.muted; ctx.lineWidth = 1.2; axis(-ZR, 0); ctx.stroke();
    const stem = (o, alpha) => {
      ctx.globalAlpha = alpha; ctx.strokeStyle = C.muted; ctx.lineWidth = 1;
      ctx.beginPath(); ctx.moveTo(o.s.x, o.s.y); ctx.lineTo(o.p.x, o.p.y); ctx.stroke();
      ctx.beginPath(); ctx.ellipse(o.s.x, o.s.y, 3, 3 * Math.max(.2, Math.sin(pitch)), 0, 0, 2 * Math.PI);
      ctx.fillStyle = C.muted; ctx.fill(); ctx.globalAlpha = 1;
    };
    hits = [];
    const put = (o, opt) => {
      const rad = Math.max(4, (o.e.r || 1) * .7 * k * o.p.f);
      globule(o.e, o.p, rad, C, { ...opt, ring: ringOn, sel: o.e.id === sel });
      hits.push({ id: o.e.id, x: o.p.x, y: o.p.y, r: rad + 3 });
      if (lab || o.e.id === sel || o.e.id === hover) {
        ctx.font = font(o.e.id === sel || o.e.id === hover ? 13 : 10.5, o.e.id === sel ? 700 : 500);
        ctx.textAlign = "center"; ctx.lineWidth = 3; ctx.strokeStyle = C.paper; ctx.fillStyle = C.ink;
        const t = api.short(o.e.name); ctx.strokeText(t, o.p.x, o.p.y + rad + 12); ctx.fillText(t, o.p.x, o.p.y + rad + 12);
      }
    };
    under.forEach(o => { stem(o, .6); put(o, { under: true }); });

    // the surface: the property plane, its rings, curdles and far regions
    path(ring(R, 0, R, k)); ctx.fillStyle = C.chart; ctx.globalAlpha = .82; ctx.fill(); ctx.globalAlpha = 1;
    ctx.strokeStyle = C.line; ctx.lineWidth = 1.5; ctx.stroke();
    m.far.forEach(f => {
      const a0 = f.from * Math.PI / 180, a1 = (f.to < f.from ? f.to + 360 : f.to) * Math.PI / 180, pts = [];
      for (let i = 0; i <= 16; i++) { const a = a0 + (a1 - a0) * i / 16; pts.push(proj(R * Math.sin(a), R * Math.cos(a), 0, R, k)); }
      for (let i = 16; i >= 0; i--) { const a = a0 + (a1 - a0) * i / 16; pts.push(proj(m.inner * Math.sin(a), m.inner * Math.cos(a), 0, R, k)); }
      path(pts); ctx.closePath(); ctx.fillStyle = C.far; ctx.globalAlpha = .6; ctx.fill(); ctx.globalAlpha = 1;
      const am = (a0 + a1) / 2, lp = proj((R + 1.8) * Math.sin(am), (R + 1.8) * Math.cos(am), 0, R, k);
      ctx.font = font(11); ctx.fillStyle = C.muted; ctx.textAlign = "center"; ctx.fillText(api.elementName(f.element), lp.x, lp.y);
    });
    ctx.lineWidth = .8; ctx.strokeStyle = C.line;
    for (let r = 4; r < R; r += 4) { path(ring(r, 0, R, k)); ctx.stroke(); }
    [[-R, 0, R, 0], [0, -R, 0, R]].forEach(([a, b2, c, d]) => {
      const p = proj(a, b2, 0, R, k), q = proj(c, d, 0, R, k); ctx.beginPath(); ctx.moveTo(p.x, p.y); ctx.lineTo(q.x, q.y); ctx.stroke();
    });
    m.curdles.forEach(c => {
      const pts = []; for (let i = 0; i <= 24; i++) { const a = i / 24 * 2 * Math.PI; pts.push(proj(c.x + c.radius * Math.sin(a), c.y + c.radius * Math.cos(a), 0, R, k)); }
      path(pts); ctx.fillStyle = C.curdle; ctx.globalAlpha = .8; ctx.fill(); ctx.globalAlpha = 1;
    });
    [["Restorative", 0, R + 1.6], ["Stimulant", R + 1.8, 0], ["Toxic", 0, -R - 1.6], ["Volatile", -R - 1.8, 0]].forEach(([t, x, y]) => {
      const p = proj(x, y, 0, R, k); ctx.font = font(13, 700); ctx.fillStyle = C.ink; ctx.textAlign = "center"; ctx.fillText(t, p.x, p.y + 4);
    });

    // the selected brew's route: herbs walk the surface, then reagents climb or sink
    const s = api.byId(sel);
    if (s && list.includes(s) && s.ingredients.length) {
      const pts = api.route(s).map(([x, y, z]) => proj(x, y, Math.max(-ZR, Math.min(ZR, z)), R, k));
      path(pts); ctx.strokeStyle = C.ink; ctx.lineWidth = 2; ctx.setLineDash([5, 4]); ctx.globalAlpha = .75; ctx.stroke();
      const end = pts[pts.length - 1], node = proj(s.x, s.y, s.z || 0, R, k); // herbs steer the rest of the way
      ctx.beginPath(); ctx.moveTo(end.x, end.y); ctx.lineTo(node.x, node.y); ctx.lineWidth = 1.2; ctx.setLineDash([1.5, 4]); ctx.stroke();
      ctx.setLineDash([]); ctx.globalAlpha = 1;
    }
    ctx.strokeStyle = C.muted; ctx.lineWidth = 1.2; axis(0, ZR); ctx.stroke();
    const top = proj(0, 0, ZR, R, k), bot = proj(0, 0, -ZR, R, k);
    ctx.font = font(11, 700); ctx.fillStyle = C.muted; ctx.textAlign = "left";
    ctx.fillText("Rises", top.x + 6, top.y + 4); ctx.fillText("Sinks", bot.x + 6, bot.y + 4);
    over.forEach(o => { if (o.z > 0) stem(o, .8); put(o, {}); });
  }

  function loop(t) {
    raf = 0;
    if (spin && !reduce.matches && !drag && !hover && document.visibilityState === "visible") {
      yaw += Math.min(50, t - (last || t)) * 0.00012; last = t; draw(); raf = requestAnimationFrame(loop);
    } else last = 0;
  }
  function kick() { if (!raf) raf = requestAnimationFrame(loop); }
  function ease() {
    if (!target) return;
    const [ty, tp] = target, k = reduce.matches ? 1 : .18;
    yaw += (ty - yaw) * k; pitch += (tp - pitch) * k; draw();
    if (Math.abs(ty - yaw) + Math.abs(tp - pitch) > .002) requestAnimationFrame(ease); else { yaw = ty; pitch = tp; target = null; draw(); }
  }
  const clampP = p => Math.max(0.04, Math.min(Math.PI / 2, p));

  let drag = null;
  canvas.addEventListener("pointerdown", ev => { drag = { x: ev.clientX, y: ev.clientY, moved: 0 }; canvas.setPointerCapture(ev.pointerId); canvas.classList.add("drag"); });
  canvas.addEventListener("pointermove", ev => {
    const r = canvas.getBoundingClientRect(), mx = ev.clientX - r.left, my = ev.clientY - r.top;
    if (drag) {
      const dx = ev.clientX - drag.x, dy = ev.clientY - drag.y; drag.moved += Math.abs(dx) + Math.abs(dy);
      drag.x = ev.clientX; drag.y = ev.clientY; target = null; yaw -= dx * 0.008; pitch = clampP(pitch + dy * 0.008); api.camera(null); draw(); return;
    }
    const h = hits.slice().reverse().find(o => Math.hypot(o.x - mx, o.y - my) <= o.r);
    const id = h ? h.id : null; canvas.style.cursor = id ? "pointer" : "";
    if (id !== hover) { hover = id; draw(); if (!hover) kick(); }
  });
  canvas.addEventListener("pointerleave", () => { if (hover) { hover = null; draw(); kick(); } });
  canvas.addEventListener("pointerup", ev => {
    const d = drag; drag = null; canvas.classList.remove("drag");
    if (d && d.moved < 5) {
      const r = canvas.getBoundingClientRect(), mx = ev.clientX - r.left, my = ev.clientY - r.top;
      const h = hits.slice().reverse().find(o => Math.hypot(o.x - mx, o.y - my) <= o.r);
      if (h) api.pick(h.id);
    }
    kick();
  });
  canvas.addEventListener("keydown", ev => {
    const step = { ArrowLeft: [.12, 0], ArrowRight: [-.12, 0], ArrowUp: [0, .08], ArrowDown: [0, -.08] }[ev.key];
    if (!step) return; ev.preventDefault(); target = null; yaw += step[0]; pitch = clampP(pitch + step[1]); api.camera(null); draw();
  });
  new ResizeObserver(size).observe(canvas);
  matchMedia("(prefers-color-scheme: dark)").addEventListener("change", draw);
  new MutationObserver(draw).observe(document.documentElement, { attributes: true, attributeFilter: ["data-theme"] });
  document.addEventListener("visibilitychange", kick);

  return {
    draw,
    camera(name) { const c = CAM[name]; if (!c) return; target = [yaw - ((yaw - c[0]) % (2 * Math.PI)), c[1]]; ease(); },
    spin(on) { spin = on; kick(); },
    start() { size(); kick(); },
  };
}
