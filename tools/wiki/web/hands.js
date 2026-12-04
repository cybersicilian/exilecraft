/* Starfall Wiki: the By hand guides' galleries, figures and widgets. */
/* ------------------------------------------------ hands-on guides: galleries, figures and widgets */
function guideWidgets(root) {
  root.querySelectorAll(".grec").forEach(el => {
    const ty = el.dataset.ty, ids = W.recipes.map((r, i) => r.ty === ty ? i : -1).filter(i => i >= 0);
    if (ty === "exile_tinkers:knapping" || ty === "exile_core:clay_forming") el.outerHTML = handGallery(ids);
    else el.outerHTML = recipeTable(ids, "").replace(/^<h2><\/h2>/, "");
  });
  root.querySelectorAll(".gfig").forEach(el => { el.outerHTML = figure(el.dataset.fig); });
  root.querySelectorAll(".gw").forEach(el => { el.outerHTML = widget(el.dataset.w, el.dataset.a); });
}
function handGallery(ids) {
  return `<div class="hgal">${ids.map(i => {
    const r = W.recipes[i], o = r.out[0], id = (o.o || [])[0], inf = itemInfo(id);
    const art = r.kn ? knapGrid(r.kn, true) : clayCanvas(r.cl, 150);
    const need = r.cl ? `<span class="sub">${r.in[0].n} clay ball${r.in[0].n > 1 ? "s" : ""} · ${r.cl.length} layer${r.cl.length > 1 ? "s" : ""}</span>` : "";
    const nm = r.nm && r.nm.toLowerCase() !== inf.t.toLowerCase() ? `<b>${esc(r.nm)}</b>` : "";
    return `<figure class="htile">${art}<figcaption>${nm}${itemLink(id, o.n)}${need}</figcaption></figure>`;
  }).join("")}</div>`;
}
const recOf = ty => W.recipes.find(r => r.ty === ty);
function figBox(inner, cap, cls = "") { return `<figure class="gfigure ${cls}"><div class="gf-in">${inner}</div>${cap ? `<figcaption>${cap}</figcaption>` : ""}</figure>`; }
function figure(k) {
  const arrow = `<span class="arrow" aria-hidden="true"></span>`;
  if (k === "knap") {
    const r = W.recipes.find(r => r.kn && /axe/.test((r.out[0].o || [""])[0])) || recOf("exile_tinkers:knapping");
    if (!r) return "";
    return figBox(`${uiSlot({ o: ["minecraft:flint"] }, true)}${knapGrid(r.kn, true)}${arrow}${uiSlot(r.out[0], true)}`, "An axe head struck from flint. The light cells are the head; strike every dark cell away.");
  }
  if (k === "clay") {
    const r = W.recipes.find(r => r.cl && /crock/.test((r.out[0].o || [""])[0])) || recOf("exile_core:clay_forming");
    if (!r) return "";
    return figBox(`${uiSlot(r.in[0], true)}${clayCanvas(r.cl, 190)}${arrow}${uiSlot(r.out[0], true)}`, `An unfired crock: ${r.cl.length} layers of clay, built from the bottom up.`);
  }
  if (k === "kiln") return figBox(kilnSVG(), "A pit kiln in section: pieces set on the floor, kindling and fuel packed over them, lined on every side.", "wide");
  if (k === "fire") return figBox(fireSVG(), "A campfire burns down through its stages. Feed it before it dies.", "wide");
  if (k === "cast") {
    const pour = W.recipes.find(r => r.ty === "exile_core:mould_casting" && /pick/.test((r.out[0].o || [""])[0])) || recOf("exile_core:mould_casting");
    if (!pour) return "";
    const fl = pour.in.find(x => x.fl);
    return figBox(`${uiSlot((W.recipes.find(r => r.ty === "exile_core:crucible" && (r.in[0].o || []).length) || {in: [{o: ["minecraft:raw_copper"]}]}).in[0], true)}${arrow}${uiSlot({ o: ["exile_core:crucible"] }, true)}${arrow}${uiSlot(fl, true)}${arrow}${uiSlot(pour.in[0], true)}${arrow}${uiSlot(pour.out[0], true)}`, `Copper melted in a crucible over a fire, then ${fl.n} mB poured into a pick head mould.`);
  }
  if (k === "forge") return figBox(forgeSVG(), "Hammer moves push the work bar toward the target. Land on it cleanly and the part grades higher.", "wide");
  if (k === "stockpile") return figBox(stockSVG(), "Four stick posts roped into a rectangle. Everything set down inside is stored and counted.", "wide");
  if (k === "cauldron") return figBox(["exile_core:clay_cauldron", "exile_core:mortar_and_pestle", "exile_core:paddle", "exile_core:ladle", "exile_core:bellows"].map(i => `<span class="tool">${uiSlot({ o: [i] }, true)}<small>${esc(itemInfo(i).t)}</small></span>`).join(""), "The alchemist's rig: a cauldron over a fire, and the tools that steer the brew.");
  return "";
}
function widget(k, a) {
  if (k === "map") return figBox(mapSVG(a, 420), "", "wide");
  if (k === "maps") {
    const M = (W.hands || {}).maps || {};
    const rows = Object.entries(M).sort((x, y) => (x[1].act || 0) - (y[1].act || 0)).map(([b, m]) => {
      const kinds = {}; for (const n of m.nodes) kinds[n.kind] = (kinds[n.kind] || 0) + 1;
      return `<tr><td><b>${esc(cap(b))}</b></td><td>${actLink(m.act)}</td><td class="num">${m.nodes.length}</td><td>${Object.entries(kinds).map(([k, v]) => `${v} ${esc(k)}${v > 1 ? "s" : ""}`).join(", ")}</td></tr>`;
    }).join("");
    return `<div class="tw"><table class="wt"><thead><tr><th>Base</th><th>From</th><th>Effects</th><th>Kinds</th></tr></thead><tbody>${rows}</tbody></table></div>`;
  }
  if (k === "firestages") return `<div class="tw"><table class="wt"><thead><tr><th>Stage</th><th>What it means</th></tr></thead><tbody>${[
    ["Cold", "Laid but not lit. Draw a bow drill on it."], ["Roaring", "Well fed. It can't take more for now."], ["Steady", "Burning well."],
    ["Low embers", "Running low. Lay on more fuel soon."], ["Dying", "Feed it now or it goes out."], ["Burnt out", "Out. Lay fuel and light it again."], ["Doused", "Put out by rain or water."]
  ].map(([a, b]) => `<tr><td><b>${a}</b></td><td>${b}</td></tr>`).join("")}</tbody></table></div>`;
  if (k === "grades") return `<div class="grades" role="img" aria-label="Five quality grades from Rough to Masterwork">${[1, 2, 3, 4, 5].map(i => `<i style="--g:${i}"></i>`).join("")}<span>Rough</span><span>Masterwork</span></div>`;
  return "";
}
function svgWrap(w, h, body, label) { return `<svg class="gsvg" viewBox="0 0 ${w} ${h}" width="${w}" height="${h}" role="img" aria-label="${esc(label)}" shape-rendering="crispEdges">${body}</svg>`; }
const R = (x, y, w, h, c, extra = "") => `<rect x="${x}" y="${y}" width="${w}" height="${h}" fill="${c}" ${extra}/>`;
const T = (x, y, t, anchor = "start") => `<text x="${x}" y="${y}" text-anchor="${anchor}" class="gl">${esc(t)}</text>`;
function flame(cx, base, size) {
  if (size <= 0) return "";
  const s = size;
  return R(cx - 3 * s, base - 4 * s, 6 * s, 4 * s, "#e0703a") + R(cx - 2 * s, base - 7 * s, 4 * s, 3 * s, "#f0a040") + R(cx - 1 * s, base - 9 * s, 2 * s, 2 * s, "#f8e08a");
}
function kilnSVG() {
  let b = "";
  const u = 12, X = 40, Y = 40;
  for (let i = 0; i < 26; i++) for (let j = 0; j < 9; j++) { // ground
    const top = j === 0, pit = i >= 7 && i <= 18 && j <= 5, lining = (i === 6 || i === 19) && j <= 6 || (j === 6 && i >= 6 && i <= 19);
    if (pit) continue;
    b += R(X + i * u - 40, Y + 40 + j * u, u, u, lining ? (j % 2 ? "#8f8f96" : "#7d7d85") : top ? "#6f9a4a" : ((i + j) % 3 ? "#7a5a3c" : "#6d5034"));
  }
  const fx = X + 7 * u - 40, fy = Y + 40;
  // pieces on the floor
  [[1, "#b5795a"], [4, "#a86c4f"], [7, "#b5795a"], [9.5, "#9e6448"]].forEach(([i, c], n) => { b += R(fx + i * u, fy + 3.5 * u, 2 * u, 2.5 * u, c) + R(fx + i * u + 3, fy + 3.5 * u - 4, 2 * u - 6, 4, c); });
  // kindling, sticks, fuel
  b += R(fx, fy + 2.5 * u, 12 * u, u, "#c9b45a") + R(fx, fy + 3 * u, 12 * u, 4, "#a89442");
  for (let i = 0; i < 12; i++) b += R(fx + i * u + 2, fy + 1.5 * u + (i % 2) * 4, u - 4, 4, "#8a5a30");
  b += R(fx, fy + .5 * u, 12 * u, u, "#3a2e2a");
  for (let i = 0; i < 12; i += 2) b += R(fx + i * u + 3, fy + .5 * u + 3, 6, 6, "#c2563a");
  for (let i = 0; i < 6; i++) b += flame(fx + 12 + i * 2 * u, fy + .5 * u, 2 + (i % 3 === 1 ? 1 : 0));
  // labels
  const lx = X + 26 * u - 30;
  b += `<path d="M${fx + 12 * u} ${fy + u} H${lx - 6}M${fx + 12 * u} ${fy + 2 * u + 4} H${lx - 6}M${fx + 11.5 * u} ${fy + 5 * u} H${lx - 6}M${X + 19 * u - 34} ${fy + 7 * u} H${lx - 6}" class="gline"/>`;
  b += T(lx, fy + u + 4, "Fuel: logs, charcoal") + T(lx, fy + 2 * u + 8, "Kindling: dry grass, fibre") + T(lx, fy + 5 * u + 4, "Up to four unfired pieces") + T(lx, fy + 7 * u + 4, "Lining: stone or earth");
  return svgWrap(520, 160, b, "Pit kiln cross-section");
}
function fireSVG() {
  const st = [["Cold", 0, 0], ["Roaring", 4, 1], ["Steady", 3, .75], ["Low embers", 2, .45], ["Dying", 1, .15], ["Burnt out", 0, 0]];
  let b = "";
  st.forEach(([n, f, fuel], i) => {
    const cx = 44 + i * 84, base = 92;
    b += R(cx - 22, base, 44, 6, i === 5 ? "#555" : "#6d4a2b") + R(cx - 16, base - 6, 32, 6, i === 5 ? "#666" : "#8a5a30");
    b += R(cx - 10, base - 2, 20, 4, i === 5 ? "#888" : f ? "#c2563a" : "#4a3a30");
    b += flame(cx, base - 6, f);
    b += R(cx - 24, 112, 48, 6, "var(--slot-in)") + R(cx - 24, 112, 48 * fuel, 6, "#e0a040");
    b += T(cx, 136, n, "middle");
  });
  return svgWrap(510, 146, b, "Campfire stages from cold to burnt out");
}
function forgeSVG() {
  let b = "";
  // anvil
  b += R(20, 60, 90, 14, "#4a4a52") + R(10, 54, 110, 8, "#5a5a64") + R(45, 74, 40, 18, "#3e3e46") + R(30, 92, 70, 10, "#4a4a52");
  b += R(50, 46, 34, 8, "#f08a3a") + R(54, 48, 26, 4, "#f8c060");
  b += R(96, 14, 8, 34, "#8a5a30", 'transform="rotate(30 100 30)"') + R(84, 8, 26, 12, "#6a6a74", 'transform="rotate(30 100 30)"');
  // work bar
  const bx = 150, by = 40, bw = 330;
  b += R(bx, by, bw, 14, "var(--slot-in)") + R(bx + 205, by - 6, 4, 26, "#46a06a") + R(bx + 130, by + 2, 10, 10, "#f0a040");
  b += T(bx + 207, by - 10, "target", "middle") + T(bx + 135, by + 32, "work", "middle");
  ["Draw", "Bend", "Upset", "Punch", "Fold"].forEach((m, i) => { b += R(bx + i * 68, 84, 60, 22, "#5e4c36", 'rx="3"') + T(bx + 30 + i * 68, 99, m, "middle"); });
  return svgWrap(500, 118, b, "Anvil and work bar");
}
function stockSVG() {
  let b = "";
  const u = 18, X = 30, Y = 14, cw = 10, ch = 6;
  for (let i = -1; i <= cw; i++) for (let j = -1; j <= ch; j++) b += R(X + i * u + u, Y + j * u + u, u, u, (i + j) % 2 ? "#6f9a4a" : "#679244");
  const piles = [[1, 1, "#8f8f96", 8], [2, 1, "#8f8f96", 8], [3, 1, "#8f8f96", 5], [1, 2, "#b07a4a", 8], [2, 2, "#b07a4a", 3], [6, 3, "#c9b45a", 8], [7, 3, "#c9b45a", 8], [6, 4, "#3a2e2a", 2], [4, 4, "#a8562f", 6]];
  for (const [i, j, c, n] of piles) { b += R(X + (i + 1) * u + 2, Y + (j + 1) * u + 2, u - 4, u - 4, c) + T(X + (i + 1) * u + u / 2, Y + (j + 1) * u + u - 5, String(n), "middle"); }
  const x0 = X + u, y0 = Y + u, x1 = X + (cw + 1) * u, y1 = Y + (ch + 1) * u;
  b += `<path d="M${x0} ${y0} H${x1} V${y1} H${x0} Z" class="grope"/>`;
  for (const [px, py] of [[x0, y0], [x1, y0], [x0, y1], [x1, y1]]) b += R(px - 5, py - 5, 10, 10, "#8a5a30") + R(px - 3, py - 3, 6, 6, "#a87a46");
  const lx = x1 + u * 2;
  b += `<path d="M${x1 + 6} ${y0} H${lx - 6}M${(x0 + x1) / 2} ${y1} V${y1 + 10} H${lx - 6}M${X + 3 * u + 10} ${Y + 2 * u + 10} L${lx - 6} ${Y + 3.5 * u}" class="gline"/>`;
  b += T(lx, y0 + 4, "Stick post") + T(lx, y1 + 14, "Cordage rope") + T(lx, Y + 3.5 * u + 4, "Piles of one block, up to 8");
  return svgWrap(470, (ch + 3) * u + Y, b, "Stockpile seen from above");
}
function mapSVG(base, size) {
  const M = ((W.hands || {}).maps || {})[base]; if (!M) return "";
  const r = M.r || 10, S = size, c = S / 2, k = (S / 2 - 70) / r;
  const col = { flask: "#c2563a", draught: "#3d6f9c", coating: "#a07a32" };
  let b = `<circle cx="${c}" cy="${c}" r="${r * k}" class="gmap"/>`;
  for (let ring = 1; ring <= 3; ring++) b += `<circle cx="${c}" cy="${c}" r="${r * k * ring / 4}" class="gring"/>`;
  b += `<path d="M${c} ${c - r * k}V${c + r * k}M${c - r * k} ${c}H${c + r * k}" class="gring"/>`;
  for (const q of M.curdle || []) b += `<circle cx="${c + q.x * k}" cy="${c - q.y * k}" r="${(q.radius || 1) * k}" fill="#2a2118" opacity=".55"/>`;
  for (const n of M.nodes) {
    const t = n.id.replace(/_\d+$/, "").replace(/_/g, " "), p = BYTITLE.get(t.toLowerCase().replace(/s draught/, "'s draught")) || BYTITLE.get(t.toLowerCase());
    const dot = `<circle cx="${c + n.x * k}" cy="${c - n.y * k}" r="${Math.max(5, (n.radius || 1) * k * .8)}" fill="${col[n.kind] || "#46644a"}" stroke="#f8ebbd" stroke-width="1.2"><title>${esc(cap(t))}</title></circle>`;
    b += p ? `<a href="#${p.s}">${dot}</a>` : dot;
  }
  b += `<circle cx="${c}" cy="${c}" r="5" fill="#f2faff" stroke="#3d6f9c" stroke-width="2"/>`;
  b += `<text x="${c}" y="44" text-anchor="middle" class="gl">Restorative</text><text x="${c}" y="${S - 34}" text-anchor="middle" class="gl">Toxic</text>`;
  b += `<text x="${S - 4}" y="${c + 4}" text-anchor="end" class="gl">Stimulant</text><text x="4" y="${c + 4}" class="gl">Volatile</text>`;
  const legend = Object.entries(col).filter(([kk]) => M.nodes.some(n => n.kind === kk)).map(([kk, v]) => `<span><i style="background:${v}"></i>${esc(cap(kk))}</span>`).join("") + `<span><i style="background:#2a2118;opacity:.6"></i>Curdle</span>`;
  return `<div class="gmapw"><svg class="gsvg" viewBox="0 0 ${S} ${S}" width="${S}" height="${S}" role="img" aria-label="${esc(cap(base))} brew map">${b}</svg><div class="glegend">${legend}</div></div>`;
}

