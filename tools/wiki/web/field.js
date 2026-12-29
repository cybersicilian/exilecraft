/* Reading, cross-links, patterns and the trial instructions also work without this script. */
(() => {
  "use strict";
  const root = document.querySelector("article.fg");
  if (!root) return;
  const find = (selector, node = root) => node.querySelector(selector);
  const all = (selector, node = root) => Array.from(node.querySelectorAll(selector));
  const fold = text => text.toLowerCase().normalize("NFKD").replace(/[\u0300-\u036f'’]/g, "")
    .replace(/[-_•]/g, " ").replace(/\s+/g, " ").trim();
  // Field Guide headings share the icons on their linked skill pages.
  for (const label of all("[data-pic]")) {
    const img = new Image(24, 24);
    img.alt = "";
    img.className = "symbol";
    img.loading = "lazy";
    img.src = "icons/" + label.dataset.pic + ".png";
    label.prepend(img);
  }
  const record = find("[data-log]");
  const journal = find("[data-journal]");
  const names = ["setup", "a", "b", "c", "result"];
  const version = "exilecraft-field-notes-v1";
  const storageKey = slug => version + ":" + slug;
  const tools = find("[data-tools]");
  const notice = find("[data-saved]");
  const grid = find("[data-grid-src]");
  const initial = all("[data-match], [data-grid] tbody tr");
  const trialCodes = grid?.dataset.codes?.split(" ") || initial.map(row => row.dataset.code);
  let rows = initial, full, loading;
  const message = text => { if (notice) notice.textContent = text; };
  const openAnchor = () => {
    const slug = location.hash.slice(1);
    if (!slug) return;
    const target = document.getElementById(slug);
    if (!target || !root.contains(target)) return;
    let changed = false;
    for (let p = target; p && p !== root; p = p.parentElement) {
      if (p.tagName === "DETAILS" && !p.open) {
        p.open = true;
        changed = true;
      }
    }
    if (changed) target.scrollIntoView({ block: "start" });
  };
  window.addEventListener("hashchange", openAnchor);
  root.addEventListener("click", event => {
    const here = event.target.closest('a[href^="#"]');
    if (here && here.hash === location.hash) openAnchor();
  });

  function badFormat() { throw new Error("Invalid trial backup"); }
  function validate(value) {
    if (typeof value !== "object" || !value || Array.isArray(value)) badFormat();
    const clean = {};
    for (const key of names) {
      const v = value[key];
      if (typeof v !== "string" || v.length > 4000) badFormat();
      clean[key] = v;
    }
    return clean;
  }
  const count = data => data ? names.filter(key => data[key].trim()).length : 0;
  function read(slug) {
    const raw = localStorage.getItem(storageKey(slug));
    return raw === null ? null : validate(JSON.parse(raw));
  }
  function entered() {
    return Object.fromEntries(all("textarea", record).map(field => [field.name, field.value]));
  }

  // Keep separate keys for each edition of an action. Import never overwrites existing work.
  function save() {
    const data = entered();
    try {
      if (count(data)) localStorage.setItem(storageKey(record.dataset.log), JSON.stringify(data));
      else localStorage.removeItem(storageKey(record.dataset.log));
      message(count(data) ? "Saved in this browser · " + count(data) + " of 5" : "Notes stay in this browser.");
    } catch {
      message("Unable to save in this browser. Export this trial before leaving.");
    }
  }
  function trial() {
    find("[data-enhance]").hidden = false;
    try {
      const fields = read(record.dataset.log);
      if (fields) {
        all("textarea", record).forEach(field => { field.value = fields[field.name]; });
        message("Saved in this browser · " + count(fields) + " of 5");
      }
    } catch {
      message("Unable to read saved notes. Export before leaving.");
    }
    record.addEventListener("input", save);
    find("[data-clear]").addEventListener("click", () => {
      if (!count(entered()) || !window.confirm("Clear all five entries for this walkthrough in this browser?")) return;
      all("textarea", record).forEach(field => { field.value = ""; });
      save();
      find("textarea", record).focus();
    });
    window.addEventListener("storage", event => {
      if (event.key === storageKey(record.dataset.log)) {
        message("This trial changed in another tab. Export the current text before reloading or editing.");
      }
    });
  }

  function progress() {
    let complete = 0, started = 0;
    const visible = new Map(rows.map(row => [row.dataset.code, row]));
    for (const code of trialCodes) {
      const row = visible.get(code);
      let n;
      try { n = count(read(code)); }
      catch {
        message("Some notes could not be read. Keep your backup.");
        if (row) find("[data-progress]", row).textContent = "Check";
        continue;
      }
      if (n === 5) complete++;
      else if (n) started++;
      if (!row) continue;
      row.dataset.note = n === 5 ? "complete" : n ? "partial" : "none";
      find("[data-progress]", row).textContent = (n === 5 ? "✓ " : "") + n + "/5";
    }
    find("[data-total]").textContent = complete + " complete · " + started + " started · " + trialCodes.length + " trials";
  }
  function download() {
    try {
      const trials = {};
      if (record) trials[record.dataset.log] = entered();
      else for (const slug of trialCodes) {
        const data = read(slug);
        if (data && count(data)) trials[slug] = data;
      }
      if (Object.keys(trials).length === 0) return message("No trial notes to export yet.");
      const file = new Blob([JSON.stringify({ format: version, trials }, null, 2)], { type: "application/json" });
      const a = document.createElement("a");
      a.href = URL.createObjectURL(file);
      a.download = record ? "exilecraft-" + record.dataset.log + ".json" : "exilecraft-trial-notes.json";
      document.body.append(a);
      a.click();
      a.remove();
      window.setTimeout(() => URL.revokeObjectURL(a.href), 1000);
    } catch { message("Export failed. Check whether this browser allows local storage."); }
  }
  async function restore(file) {
    if (!file) return;
    let added = 0, skipped = 0;
    try {
      if (file.size > 64 * 1024 * 1024) badFormat();
      const doc = JSON.parse(await file.text());
      if (doc?.format !== version || !doc.trials || typeof doc.trials !== "object" || Array.isArray(doc.trials)) badFormat();
      const allowed = new Set(trialCodes);
      const entries = Object.entries(doc.trials).map(([key, value]) => {
        if (!allowed.has(key)) badFormat();
        return [key, validate(value)];
      });
      for (const [key, value] of entries) {
        if (count(value) && !localStorage.getItem(storageKey(key))) {
          localStorage.setItem(storageKey(key), JSON.stringify(value));
          added++;
        } else skipped++;
      }
      message("Imported " + added + " · Skipped " + skipped + " existing or empty entries.");
    } catch (error) {
      message(error instanceof SyntaxError || error.message === "Invalid trial backup"
        ? "Choose a valid Exilecraft trial backup. Nothing was imported."
        : "Storage unavailable or full. Imported " + added + " before stopping.");
    }
    progress();
    if (tools) filter(false);
  }

  const query = find("[data-query]"), edition = find("[data-edition]"), state = find("[data-state]");
  const overview = find("[data-overview]"), directory = find("[data-directory]");
  const clusters = all("[data-cluster]");
  const more = grid && document.createElement("button");
  if (more) {
    more.type = "button";
    more.hidden = true;
    more.textContent = "Show More";
    more.addEventListener("click", showSlice);
    grid.append(more);
  }
  const batch = Number(grid?.dataset.size);
  let indexed, sequence = 0, matches = [], limit = 0;
  function showSlice() {
    limit += batch;
    find("tbody", grid).replaceChildren(...matches.slice(0, limit));
    more.hidden = limit >= matches.length;
  }
  // Only a filter needs the other slices. Trial counts and backups always cover
  // the complete set of keys, even before any additional rows are loaded.
  async function allRows() {
    const response = await fetch(grid.dataset.gridSrc, {mode: "same-origin"});
    if (!response.ok) throw new Error("Unavailable directory");
    const table = document.createElement("template");
    table.innerHTML = "<table><tbody>" + (await response.json()).join("") + "</tbody></table>";
    return Array.from(table.content.querySelector("tbody").rows);
  }
  async function filter(change = true) {
    const request = ++sequence;
    const q = fold(query.value);
    const terms = q ? q.split(" ") : [];
    const build = edition?.value || "", status = state?.value || "";
    const active = Boolean(q || build || status);
    if (directory) {
      overview.hidden = active;
      if (active) directory.open = true;
      else if (change) directory.open = false;
    }
    if (grid) {
      if (active && !full) {
        find("[data-count]").textContent = "Searching all pages…";
        try {
          loading ??= allRows();
          full = await loading;
        } catch {
          if (request !== sequence) return;
          loading = null;
          find("[data-count]").textContent = "Showing this page only. Use the arrows to browse.";
          return;
        }
        if (request !== sequence) return;
      }
      const current = active ? full : initial;
      if (rows !== current) {
        rows = current;
        indexed = null;
        if (!active) find("tbody", grid).replaceChildren(...rows);
        if (journal) progress();
      }
      all(".pager", grid).forEach(nav => { nav.hidden = active; });
    }
    if (terms.length && !indexed) indexed = rows.map(row => fold(row.textContent + " " + (row.dataset.also || "")));
    let shown = 0;
    rows.forEach((row, i) => {
      row.hidden = Boolean((build && build !== row.dataset.build) || (status && status !== row.dataset.note)
        || !terms.every(word => indexed[i].includes(word)));
      if (!row.hidden) shown++;
    });
    if (grid && active) {
      matches = rows.filter(row => !row.hidden);
      limit = 0;
      showSlice();
    } else if (more) more.hidden = true;
    for (const section of clusters) section.hidden = !find("[data-match]:not([hidden])", section);
    find("[data-count]").textContent = active ? shown.toLocaleString() + " of " + rows.length.toLocaleString() : "";
    find("[data-empty]").hidden = shown > 0;
    if (change) {
      const url = new URL(location.href);
      for (const [key, value] of [["find", query.value], ["edition", build], ["notes", status]]) {
        if (value) url.searchParams.set(key, value); else url.searchParams.delete(key);
      }
      if (url.hash && document.getElementById(url.hash.slice(1))?.closest("[hidden]")) url.hash = "";
      try { history.replaceState(history.state, "", url); } catch { /* Local-file previews can forbid history edits. */ }
    }
  }
  function setupFilters() {
    if (grid && location.protocol === "file:") return;
    tools.hidden = false;
    const params = new URLSearchParams(location.search);
    query.value = params.get("find") || "";
    for (const [key, control] of [["edition", edition], ["notes", state]]) {
      if (control && [...control.options].some(opt => opt.value === params.get(key))) control.value = params.get(key);
    }
    tools.addEventListener("input", () => filter());
    find("[data-reset]").addEventListener("click", () => {
      query.value = "";
      if (edition) edition.value = "";
      if (state) state.value = "";
      filter();
      query.focus();
    });
    filter(false);
  }

  function zoom() {
    if (typeof HTMLDialogElement === "undefined") return;
    let box;
    root.addEventListener("click", event => {
      const source = event.target.closest("[data-enlarge]");
      if (!source || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey || event.button !== 0) return;
      if (!box) {
        box = document.createElement("dialog");
        box.setAttribute("aria-label", "Enlarged Figure");
        box.className = "fg-lightbox";
        box.innerHTML = '<div class="fg-controls"><span></span><button data-scale type="button">Zoom In</button>' +
          '<button data-exit type="button" autofocus>Close</button></div><div class="fg-pan" tabindex="0"><img alt=""></div>';
        document.body.append(box);
        find("[data-exit]", box).onclick = () => box.close();
        box.addEventListener("click", e => {
          if (e.target === box) box.close();
        });
        find("[data-scale]", box).onclick = e => {
          const zoomed = find(".fg-pan", box).classList.toggle("fg-zoom");
          e.target.textContent = zoomed ? "Fit Image" : "Zoom In";
        };
      }
      const orig = find("img", source);
      const img = find("img", box);
      img.src = source.href;
      img.alt = orig.alt;
      img.style.setProperty("--large", Math.max(orig.naturalWidth, 1350) + "px");
      find(".fg-controls span", box).textContent = source.nextElementSibling?.textContent || orig.alt;
      const pan = find(".fg-pan", box);
      pan.classList.remove("fg-zoom");
      find("[data-scale]", box).textContent = "Zoom In";
      box.showModal();
      pan.scrollTo(0, 0);
      event.preventDefault();
    });
  }
  // The Field Guide chart uses a 12-tick tempo. Match Cadence.hit, stroke, worth and flourish
  // for one fed character at the same station. A miss returns to beat one, even when the run holds.
  function measure(pattern, gaps, level) {
    const margin = 3 + Math.min(2, Math.floor(level / 30));
    let beat = 0, run = 0, work = 1, feedback = "";
    for (const waited of gaps) {
      const off = waited - pattern[beat], error = Math.abs(off);
      const exact = error <= 1;
      const good = exact || (error <= margin && waited > 4);
      if (good) {
        run = Math.min(6, run + (exact ? 2 : 1));
        beat = (beat + 1) % pattern.length;
        if (beat === 0) work++;
        feedback = (exact ? "On beat" : "In time") + (beat ? "" : " · Flourish");
      } else {
        if (off < 0) run = Math.floor(run / 2);
        beat = 0;
        feedback = off < 0 ? "Early" : "Late";
      }
      if (off !== 0) feedback += " (" + (off > 0 ? "+" : "−") + error + (error === 1 ? " tick)" : " ticks)");
      work += run >= 6 ? 4 : run >= 2 ? 2 : 1;
    }
    return { work, feedback, next: pattern[beat] };
  }

  function practice(panel) {
    const tool = find("[data-tool]", panel), tap = find("[data-strike]", panel);
    const ring = find("[data-ring]", tap), cue = find("strong", tap);
    const view = find("[data-beat]", panel), log = find("[data-gaps]", panel);
    const counts = all("[data-level]", panel);
    let pattern, gaps, last, timer, motion;
    panel.hidden = false;
    function stop() {
      clearTimeout(timer);
      motion?.cancel();
      tap.classList.remove("fg-ready");
    }
    function reset() {
      stop();
      pattern = tool.value.split(" ").map(Number);
      gaps = [];
      last = null;
      cue.textContent = "Start";
      find("#beat-plan", panel).textContent = tool.selectedOptions[0].dataset.feel + " " + pattern.join(" · ") + " ticks";
      log.textContent = "Your gaps will appear here.";
      view.textContent = "The dial follows the level 1 rhythm.";
      counts.forEach(n => { n.textContent = "0"; });
    }
    function strike(event) {
      const now = event.timeStamp;
      const gap = Math.round((now - last) / 50);
      const timedOut = last !== null && gap > 48;
      if (timedOut || gaps.length === 4) reset();
      stop();
      if (last !== null) gaps.push(gap);
      last = now;
      const current = measure(pattern, gaps, 1);
      for (const n of counts) n.textContent = measure(pattern, gaps, Number(n.dataset.level)).work;
      const done = gaps.length === 4;
      const note = current.feedback || (timedOut ? "New run after a pause" : "First tap");
      view.textContent = note + (done ? " · Five taps complete" : " · Next in " + current.next + " ticks");
      log.textContent = gaps.length ? "Your gaps in ticks · " + gaps.join(" · ") : "One work unit to start.";
      cue.textContent = done ? "Again" : (gaps.length + 1) + " / 5";
      if (done) return;
      const wait = current.next * 50;
      if (!matchMedia("(prefers-reduced-motion: reduce)").matches && ring.animate) {
        motion = ring.animate([{transform: "scale(1.65)"}, {transform: "scale(1)"}], {duration: wait});
      }
      timer = setTimeout(() => { cue.textContent = "Tap"; tap.classList.add("fg-ready"); }, wait);
    }
    tap.addEventListener("click", strike);
    tap.addEventListener("keydown", event => {
      if (event.key !== " " && event.key !== "Enter") return;
      event.preventDefault();
      if (!event.repeat) strike(event);
    });
    find("[data-restart]", panel).addEventListener("click", reset);
    tool.addEventListener("change", reset);
    reset();
  }
  const timing = find("[data-timing]");
  if (timing) practice(timing);
  if (record) trial();
  if (journal) {
    journal.hidden = false;
    progress();
    const file = find('input[type="file"]', journal);
    find("[data-import]").addEventListener("click", () => file.click());
    file.addEventListener("change", () => { restore(file.files[0]); file.value = ""; });
    window.addEventListener("pageshow", () => { progress(); filter(false); });
    window.addEventListener("storage", () => { progress(); filter(false); });
  }
  if (record || journal) find("[data-download]").addEventListener("click", download);
  if (tools) setupFilters();
  if (navigator.clipboard?.writeText) {
    for (const button of all("[data-copy]")) {
      button.hidden = false;
      button.onclick = async () => {
        try {
          await navigator.clipboard.writeText(button.previousElementSibling.textContent);
          button.textContent = "Copied";
        } catch { button.textContent = "Select Text to Copy"; }
      };
    }
  }
  openAnchor();
  zoom();
})();
