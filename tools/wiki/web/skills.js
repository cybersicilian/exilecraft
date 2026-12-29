/* Native anchors open complete perk descriptions. Enhance them in place so the chosen path stays visible. */
(() => {
  "use strict";
  const tree = document.querySelector(".perk-tree");
  if (!tree) return;
  const graph = tree.querySelector(".perk-graph");
  const reader = tree.querySelector(".perk-reader");
  const close = tree.querySelector(".perk-close");
  const nodes = [...graph.querySelectorAll(".perk-node")];
  const paths = [...graph.querySelectorAll("[data-to]")];
  const byKey = new Map(nodes.map(node => [node.dataset.key, node]));
  const panels = new Map(nodes.map(node => [node, document.getElementById(node.getAttribute("aria-controls"))?.closest(".perk-info")]));
  if (!nodes.length || [...panels.values()].some(panel => !panel)) return;

  let chosen, shown, restoringFocus = false;
  const narrow = () => getComputedStyle(graph.querySelector(".perk-wires.down")).display !== "none";
  const selected = () => byKey.get(location.hash.replace(/^#perk-/, ""));

  function show(node) {
    if (node === shown) return;
    shown = node;
    const route = new Set();
    for (let n = node; n && !route.has(n.dataset.key); n = byKey.get(n.dataset.parent)) {
      route.add(n.dataset.key);
    }
    for (const n of nodes) {
      n.classList.toggle("on-path", route.has(n.dataset.key));
      if (n === node) n.setAttribute("aria-current", "true");
      else n.removeAttribute("aria-current");
      panels.get(n).hidden = n !== node;
    }
    for (const path of paths) path.classList.toggle("on-path", route.has(path.dataset.to));
    reader.scrollTop = 0;
  }
  function reveal(node) {
    if (!node) return;
    const box = node.getBoundingClientRect();
    const edge = narrow() ? graph.querySelector(".perk-lanes") : document.querySelector(".top");
    const head = edge.getBoundingClientRect().bottom;
    const pane = reader.getBoundingClientRect();
    if (narrow()) {
      if (box.top < head || box.bottom + 25 > pane.top) node.scrollIntoView({block: "center"});
    } else if (box.top < head) {
      graph.scrollIntoView({block: "center"});
    } else if (pane.bottom > innerHeight && box.top > head) {
      window.scrollBy(0, Math.min(box.top - head - 8, pane.bottom - innerHeight + 8));
    }
  }
  function select(node, update) {
    chosen = node;
    tree.classList.toggle("chosen", Boolean(node));
    show(node || (narrow() ? null : nodes[0]));
    if (update) {
      const url = new URL(location.href);
      url.hash = node ? node.hash : "perk-tree";
      if (url.href !== location.href) {
        try { history.pushState(null, "", url); } catch { location.hash = url.hash; }
      }
    }
    if (node) reveal(node);
  }
  function dismiss() {
    const current = shown;
    select(null, true);
    restoringFocus = true;
    current.focus({preventScroll: true});
    restoringFocus = false;
  }

  tree.classList.add("enhanced");
  close.hidden = false;
  close.addEventListener("click", dismiss);
  tree.addEventListener("click", event => {
    const anchor = event.target.closest('a[href*="#perk-"]');
    if (!anchor || anchor.origin !== location.origin || anchor.pathname !== location.pathname) return;
    if (event.button || event.altKey || event.metaKey || event.ctrlKey || event.shiftKey) return;
    const node = byKey.get(anchor.hash.slice(6));
    if (!node) return;
    event.preventDefault();
    select(node, true);
  });
  for (const node of nodes) {
    node.addEventListener("pointerenter", event => {
      if (event.pointerType === "mouse" && !narrow()) show(node);
    });
    node.addEventListener("focus", () => {
      if (restoringFocus) return;
      if (node.matches(":focus-visible")) {
        tree.classList.add("chosen");
        show(node);
        if (narrow()) reveal(node);
      }
    });
  }
  graph.addEventListener("pointerleave", () => {
    if (!narrow()) show(chosen || (byKey.has(document.activeElement?.dataset.key) ? document.activeElement : nodes[0]));
  });
  tree.addEventListener("keydown", event => {
    if (event.key === "Escape" && tree.classList.contains("chosen")) {
      event.preventDefault();
      dismiss();
      return;
    }
    const node = event.target.closest(".perk-node");
    if (!node || event.altKey || event.ctrlKey || event.metaKey) return;
    if (event.key === " ") {
      event.preventDefault();
      select(node, true);
      return;
    }
    const movement = {ArrowLeft: [-1, 0], ArrowRight: [1, 0], ArrowUp: [0, -1], ArrowDown: [0, 1]}[event.key];
    if (!movement) return;
    const [dc, dl] = narrow() ? movement.reverse() : movement;
    const column = Number(node.dataset.column) + dc;
    const lane = Number(node.dataset.lane) + dl;
    const dest = nodes.find(n => Number(n.dataset.column) === column && Number(n.dataset.lane) === lane);
    if (dest) {
      event.preventDefault();
      dest.focus({preventScroll: true});
      show(dest);
      reveal(dest);
    }
  });
  window.addEventListener("resize", () => {
    if (!tree.classList.contains("chosen")) show(narrow() ? null : nodes[0]);
    else reveal(shown);
  });
  window.addEventListener("hashchange", () => select(selected(), false));
  select(selected(), false);
  window.addEventListener("load", () => requestAnimationFrame(() => reveal(selected())), {once: true});
})();
