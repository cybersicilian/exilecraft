// capture.js: a PNG of the current view (map, globe or section) and WebM recordings: a tour (an automatic flight)
// or what you do. Every file leaves through WM.saveFile(blob, filename), the one seam a host swaps for its own save.
(() => {
"use strict";
const { $, S, css } = WM;
WM.saveFile = (blob, filename) => {
  const url = URL.createObjectURL(blob), a = document.createElement("a");
  a.href = url; a.download = filename; document.body.append(a); a.click(); a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 10000);
};
const stamp = () => new Date().toISOString().slice(0, 19).replace(/[:T]/g, "-");
const named = (what, ext) => `${WM.M ? WM.M.d.dimension.split(":").pop() : "world"}-${what}-${stamp()}.${ext}`;
const viewCanvas = () => (WM.view === "globe" ? $("#globe canvas") : WM.canvas);
const wait = (ms) => new Promise((r) => setTimeout(r, ms));

// ---------------------------------------------------------------- one frame of what's on the stage
function frame(cx, w, h) {
  const src = viewCanvas(), stage = $("#stage").getBoundingClientRect(), k = w / stage.width;
  cx.setTransform(1, 0, 0, 1, 0, 0); cx.fillStyle = css("--void"); cx.fillRect(0, 0, w, h);
  if (WM.view === "globe") WM.globe.render();
  if (src.width && src.height) cx.drawImage(src, 0, 0, w, h);
  if (WM.view === "globe") for (const l of WM.globe.labels || []) { // the layer names the page letters in HTML
    cx.font = `700 ${12 * k}px ${css("--f-map")}`; cx.textAlign = "center"; cx.textBaseline = "middle";
    const t = `${l.name} · ${l.dim}`, tw = cx.measureText(t).width;
    cx.strokeStyle = css("--map-halo"); cx.lineWidth = 1.2 * k; cx.beginPath(); cx.moveTo(l.ax * k, l.ay * k); cx.lineTo((l.x - l.w / 2) * k, l.y * k); cx.stroke();
    cx.fillStyle = css("--pick"); cx.beginPath(); cx.arc(l.ax * k, l.ay * k, 3 * k, 0, Math.PI * 2); cx.fill();
    cx.fillStyle = css("--map-halo"); cx.fillRect(l.x * k - tw / 2 - 6 * k, l.y * k - 9 * k, tw + 12 * k, 18 * k);
    cx.fillStyle = css("--map-ink"); cx.fillText(t, l.x * k, l.y * k);
  }
  if (WM.slice.isOpen()) { // the section panel where it sits on the stage
    const r = $("#slice").getBoundingClientRect(), c = WM.slice.canvas.getBoundingClientRect();
    cx.fillStyle = css("--panel"); cx.fillRect((r.left - stage.left) * k, (r.top - stage.top) * k, r.width * k, r.height * k);
    cx.drawImage(WM.slice.canvas, (c.left - stage.left) * k, (c.top - stage.top) * k, c.width * k, c.height * k);
  }
}

// ---------------------------------------------------------------- Image
$("#c-image").onclick = () => {
  if (!WM.M) return;
  const out = document.createElement("canvas"), cx = out.getContext("2d");
  let what = WM.view;
  if (WM.slice.isOpen()) { // the section alone, on its panel
    const s = WM.slice.canvas; out.width = s.width; out.height = s.height; what = "section";
    cx.fillStyle = css("--panel"); cx.fillRect(0, 0, out.width, out.height); cx.drawImage(s, 0, 0);
  } else { const src = viewCanvas(); out.width = src.width; out.height = src.height; frame(cx, out.width, out.height); }
  out.toBlob((b) => b && WM.saveFile(b, named(what, "png")), "image/png");
};

// ---------------------------------------------------------------- recording: the stage drawn into one canvas, 30 frames a second
const R = { rec: null, raf: 0, t0: 0, done: null, what: "" };
const MIME = ["video/webm;codecs=vp9", "video/webm;codecs=vp8", "video/webm"];
const canRecord = typeof MediaRecorder !== "undefined" && !!HTMLCanvasElement.prototype.captureStream;
if (!canRecord) for (const id of ["#c-tour", "#c-record"]) { $(id).disabled = true; $(id).title = "This browser can't record video"; }
function startRecording(what) {
  const src = viewCanvas(), f = Math.min(1, 1920 / Math.max(src.width, src.height));
  const out = document.createElement("canvas"); out.width = Math.max(2, Math.round(src.width * f / 2) * 2); out.height = Math.max(2, Math.round(src.height * f / 2) * 2);
  const cx = out.getContext("2d"), mimeType = MIME.find((m) => MediaRecorder.isTypeSupported(m)) || "";
  const chunks = [], rec = new MediaRecorder(out.captureStream(30), mimeType ? { mimeType, videoBitsPerSecond: 8e6 } : {});
  rec.ondataavailable = (e) => { if (e.data.size) chunks.push(e.data); };
  R.done = new Promise((res) => { rec.onstop = () => res(new Blob(chunks, { type: (mimeType || "video/webm").split(";")[0] })); });
  Object.assign(R, { rec, t0: performance.now(), what, out });
  const tick = () => { // a frame that fails (a view mid-switch) is skipped, never the recording
    if (R.rec !== rec) return; R.raf = requestAnimationFrame(tick);
    try { frame(cx, out.width, out.height); } catch (err) { console.warn(err); } clock();
  };
  rec.start(250); tick();
}
async function stopRecording() {
  if (!R.rec) return;
  const rec = R.rec, what = R.what; R.rec = null; cancelAnimationFrame(R.raf);
  if (rec.state !== "inactive") rec.stop();
  const blob = await R.done; buttons();
  if (blob.size) WM.saveFile(blob, named(what, "webm"));
}
function clock() {
  const s = Math.floor((performance.now() - R.t0) / 1000), t = `${Math.floor(s / 60)}:${String(s % 60).padStart(2, "0")}`;
  const b = R.what === "tour" ? $("#c-tour") : $("#c-record"); b.textContent = `Stop · ${t}`;
}
function buttons() {
  const tour = R.rec && R.what === "tour", rec = R.rec && R.what !== "tour";
  $("#c-tour").setAttribute("aria-pressed", !!tour); $("#c-record").setAttribute("aria-pressed", !!rec);
  if (!tour) $("#c-tour").textContent = "Tour"; if (!rec) $("#c-record").textContent = "Record";
  $("#c-tour").disabled = !canRecord || !!rec; $("#c-record").disabled = !canRecord || !!tour;
}
$("#c-record").onclick = () => { if (!WM.M) return; if (R.rec) stopRecording(); else { startRecording("recording"); buttons(); } };

// ---------------------------------------------------------------- Tour: the globe turning and opening, then a flight over the map
let touring = 0;
$("#c-tour").onclick = () => { if (!WM.M) return; if (R.rec) { touring = 0; stopRecording(); } else tour(); };
async function tour() {
  const M = WM.M, G = WM.globe, id = ++touring, live = () => touring === id;
  WM.slice.end(); startRecording("tour"); buttons();
  if (G.data && typeof THREE !== "undefined") {
    await WM.setView("globe"); if (!live()) return;
    G.set("cut", 0); G.zoom(0); G.setSpin(true);
    await wait(3500); if (!live()) return;
    await WM.tween(2500, (e) => { if (!live()) return false; G.set("cut", Math.round(120 * e)); });
    await wait(1800); G.setSpin(false); if (!live()) return;
    await WM.setView("map");
  }
  await WM.fit(true, null, 1000); await wait(300);
  const regions = M.reg.filter((r) => r.n).sort((a, b) => b.n - a.n).slice(0, 3);
  for (const r of regions) { if (!live()) return; await WM.fit(true, WM.picks.region.box(r.i), 1500); await wait(350); }
  const sites = (M.places || []).filter((p) => p.layer === "town").concat((M.places || []).filter((p) => p.layer === "settlement")).slice(0, 3);
  for (const p of sites) { if (!live()) return; await WM.go(WM.toGrid(p.x), WM.toGrid(p.z), Math.max(S.s, M.step / 3), true, 1400); await wait(400); }
  if (!live()) return;
  await WM.fit(true, null, 1200); await wait(300);
  if (live()) { touring = 0; stopRecording(); }
}
})();
