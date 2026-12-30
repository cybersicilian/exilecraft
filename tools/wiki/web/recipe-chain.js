/* The book is loaded only on the Recipe Chain page. Every route is a normal URL. */
"use strict";
(() => {
  const plan = document.querySelector("#plan");
  const {el, btn, icon, link, amount, units, percent, fmt, label, runs, canSwap, outsideTags, status} = RecipeChoices;
  const {makeBook, settings, selectRoot} = RecipePlan;
  const title = document.title;
  const limit = 999999999n;
  let book, picker, graph, initial, root, params, quantity, customZoom, resize, chart;
  const methodFor = node => node.products.get(node.item);
  function change(edit, focus, reset = false, replace = false) {
    const next = reset ? new URLSearchParams() : new URLSearchParams(params);
    edit(next);
    const url = new URL(location.href);
    url.search = next.toString().replaceAll("%3A", ":").replaceAll("%2F", "/").replaceAll("%40", "@");
    url.hash = "";
    if (url.href === location.href) return;
    history[replace ? "replaceState" : "pushState"](null, "", url);
    render(focus, reset);
  }
  function start(item) {
    change(p => p.set("item", item.id), "root", true);
  }
  function swap(edge, item) {
    const key = "use." + edge.input.key;
    change(p => p.set(key, item.id), {item, previous: edge.child.item});
  }
  function make(node, product, method, pick) {
    change(p => RecipePlan.setProcess(p, product, method, node === graph.top, quantity, pick),
      {item: product.item, previous: node.item});
  }
  function setQuantity(value, focus, replace = false) {
    const n = value > limit ? limit : value < 1n ? 1n : value;
    change(p => p.set("qty", String(n)), focus, false, replace);
  }

  function toolbar() {
    const product = methodFor(graph.top), recipe = root.recipe;
    const changeItem = btn("chain-control", "", picker.items, "Change Item");
    changeItem.id = "change-item";
    const heading = el("div", "chain-title", icon(root.item), el("h1", "", root.item.name), changeItem);
    const count = el("input", "chain-count");
    count.id = "quantity";
    count.type = "text";
    count.inputMode = "numeric";
    count.maxLength = 9;
    count.value = String(quantity);
    count.setAttribute("aria-label", root.item.fluid ? "Quantity in millibuckets" : "Quantity");
    count.addEventListener("input", () => {
      if (/^[1-9]\d{0,8}$/.test(count.value)) setQuantity(BigInt(count.value), "quantity", true);
    });
    count.addEventListener("blur", () => { count.value = String(quantity); });
    count.addEventListener("keydown", e => {
      if (e.key === "Enter") count.blur();
      if (e.key === "ArrowUp" || e.key === "ArrowDown") {
        e.preventDefault();
        setQuantity(quantity + (e.key === "ArrowUp" ? 1n : -1n), "quantity", true);
      }
    });
    const minus = btn("", "Decrease Quantity", () => setQuantity(quantity - 1n, "less"), "−");
    const plus = btn("", "Increase Quantity", () => setQuantity(quantity + 1n, "more"), "+");
    minus.id = "less";
    plus.id = "more";
    minus.disabled = quantity === 1n;
    plus.disabled = quantity >= limit;
    const qty = el("div", "chain-quantity", minus, count, plus);
    const tag = el("label", "", root.item.fluid ? "Amount (mB)" : "Quantity");
    tag.htmlFor = count.id;
    const batch = el("span", "chain-batch", runs(graph.top.runs), " · ", units(root.item, root.n), " per run");
    const method = root.item.methods.length > 1 ?
      picker.processButton(graph.top, product, true, "chain-control chain-method", "Process · " + recipe.station) :
      el("strong", "", recipe.station);
    const bars = el("div", "chain-tools", el("div", "qty-group", tag, qty), method, batch);
    if (recipe.grid) bars.append(link(recipe.grid, "Recipe Grid ↗"));
    if (quantity !== initial.n || root !== initial || graph.choices.inputs.size || graph.choices.methods.size) {
      bars.append(btn("chain-reset", "Reset Recipe Choices", () => {
        change(p => {
          p.set("recipe", initial.recipe.id);
          p.set("item", initial.item.id);
        }, "root", true);
      }, "↺ Reset"));
    }
    return [heading, bars];
  }

  function nodeBlock(node) {
    const tagged = node.consumers.some(e => e.input.slot.tags.length);
    const choices = node.consumers.some(canSwap);
    const top = node === graph.top;
    const state = status(node, graph.choices);
    const text = [...node.products.values()].map(p => p.item.name + " " + amount(p.item, p.need)).join(", ");
    const desc = text + ", " + state + (choices ? ", ingredient choices" : "");
    const control = el("button", "chain-node");
    control.type = "button";
    control.dataset.node = node.item.id;
    control.setAttribute("aria-label", desc);
    if (top) control.classList.add("result");
    if (!node.recipe) control.classList.add("source");
    if (node.cycle || node.item.missing) control.classList.add("problem");
    if (choices) {
      const mark = el("span", "node-tag", tagged ? "#" : "⇄");
      mark.setAttribute("aria-hidden", "true");
      control.append(mark);
    }
    for (const p of node.products.values()) {
      control.append(el("span", "node-product", icon(p.item),
        el("b", "node-count", amount(p.item, p.need))), el("span", "node-name", p.item.name));
    }
    if (node.method?.chance < 1) control.append(el("small", "", percent(node.method.chance) + " chance"));
    if (node.cycle || node.item.missing) control.append(el("small", "", "⚠ " + state));
    if (node.consumers.some(e => e.keep)) control.append(el("small", "", "Reusable"));
    picker.bind(control, node, graph);
    const block = el("div", "chain-block", control);
    if (!node.cycle) {
      for (const product of node.products.values()) {
        if (product.item.methods.length <= (top || product.method ? 1 : 0)) continue;
        const text = node.products.size > 1 ? product.item.name : product.method?.recipe.station || "Processes";
        block.append(picker.processButton(node, product, top, "node-process", text));
      }
    }
    return block;
  }

  function svg(tag, attrs) {
    const elem = document.createElementNS("http://www.w3.org/2000/svg", tag);
    for (const [key, value] of Object.entries(attrs)) elem.setAttribute(key, value);
    return elem;
  }
  function drawGraph(old, focus) {
    const board = el("div", "chain-plane"), world = el("div", "chain-world", board);
    const viewport = el("div", "chain-scroll", world);
    viewport.tabIndex = 0;
    viewport.setAttribute("role", "region");
    viewport.setAttribute("aria-label", "Recipe Chain, scroll or drag to pan");
    const controls = el("div", "graph-bar");
    const container = el("div", "chain-frame", controls, viewport);
    const nodes = new Map();
    for (const node of graph.nodes) {
      const block = nodeBlock(node);
      nodes.set(node, block);
      board.append(block);
    }
    plan.append(container);
    const focusNode = focus?.item && graph.nodes.find(n => n.products.has(focus.item));
    const active = nodes.get(focusNode || graph.top).querySelector(".chain-node");
    function getPosition(item) {
      const button = nodes.get([...nodes.keys()].find(n => n.products.has(item)));
      if (!button) return;
      const r = button.getBoundingClientRect(), v = viewport.getBoundingClientRect();
      return [r.x + r.width / 2 - v.x, r.y + r.height / 2 - v.y];
    }
    let layout, scale = 1, width;
    const zoom = btn("zoom-value", "Actual Size", () => setScale(1));
    const out = btn("", "Zoom Out", () => setScale(scale / 1.25), "−");
    const plus = btn("", "Zoom In", () => setScale(scale * 1.25), "+");
    const fit = btn("", "Fit Entire Chain", () => setScale(fitScale()), "Fit");
    const legend = el("div", "chain-key", el("span", "legend-tag", "#"), " Ingredient Tags",
      el("span", "legend-source", "◇"), " Sources", el("span", "legend-method", "▾"), " Processes");
    controls.append(legend, link("#materials", fmt(graph.materials.length) + " Materials"),
      link("#steps", fmt(graph.steps.length) + " Steps"), el("div", "zoom", out, zoom, plus, fit));
    const heightLimit = () => parseFloat(getComputedStyle(viewport).maxHeight) || innerHeight * .76;
    function fitScale() {
      return Math.min(1, (viewport.clientWidth - 2) / layout.width, (heightLimit() - 3) / layout.height);
    }
    function place(s) {
      scale = s;
      board.style.transform = "scale(" + scale + ")";
      world.style.width = Math.ceil(layout.width * scale) + "px";
      world.style.height = Math.ceil(layout.height * scale) + "px";
      zoom.textContent = Math.round(100 * scale) + "%";
      plus.disabled = scale >= 2;
      out.disabled = scale <= .2;
      zoom.title = "Actual Size";
    }
    function setScale(next) {
      picker.close();
      const x = (viewport.scrollLeft + viewport.clientWidth / 2 - world.offsetLeft) / scale;
      const y = (viewport.scrollTop + viewport.clientHeight / 2) / scale;
      customZoom = Math.min(2, Math.max(Math.min(.2, fitScale()), next));
      place(customZoom);
      viewport.scrollLeft = world.offsetLeft + x * scale - viewport.clientWidth / 2;
      viewport.scrollTop = y * scale - viewport.clientHeight / 2;
    }
    function arrange() {
      const narrow = viewport.clientWidth < 570;
      width = container.clientWidth;
      board.classList.toggle("compact", narrow);
      const sizes = new Map([...nodes].map(([node, b]) => [node, {width: b.offsetWidth, height: b.offsetHeight}]));
      layout = RecipeLayout.layout(graph.nodes, graph.edges, node => sizes.get(node),
        {gap: narrow ? 7 : 14, space: narrow ? 31 : 38, margin: narrow ? 10 : 18});
      board.style.width = layout.width + "px";
      board.style.height = layout.height + "px";
      board.querySelector("svg")?.remove();
      const wires = svg("svg", {width: layout.width, height: layout.height, "aria-hidden": "true"});
      const neighbours = new Map(graph.nodes.map(n => [n, []]));
      for (const r of layout.routes) {
        const wire = svg("g", {}), {x, y} = r.tip;
        wire.append(svg("path", {class: "branch", d: r.path}), svg("path", {class: "arrow",
          d: "M" + x + " " + y + " l-4.5 7.5 h9 Z"}));
        wires.append(wire);
        neighbours.get(r.from.node).push(wire);
        neighbours.get(r.to.node).push(wire);
      }
      board.prepend(wires);
      for (const [node, b] of nodes) {
        const box = layout.boxes.get(node);
        b.style.left = box.x - box.width / 2 + "px";
        b.style.top = box.y + "px";
        const emphasize = e => {
          const light = b.matches(":hover") || (e.type !== "focusout" && b.matches(":focus-within"));
          for (const path of neighbours.get(node)) path.classList.toggle("lit", light);
        };
        b.onmouseenter = b.onmouseleave = b.onfocusin = b.onfocusout = emphasize;
      }
      const min = narrow ? .82 : .85;
      place(customZoom || Math.min(1, Math.max(min, (viewport.clientWidth - 2) / layout.width)));
      const rootX = layout.boxes.get(graph.top).x * scale;
      viewport.scrollLeft = rootX - viewport.clientWidth / 2;
    }
    arrange();
    if (old) {
      if (focusNode && old.pos) {
        const now = getPosition(focusNode.item);
        viewport.scrollLeft += now[0] - old.pos[0];
        viewport.scrollTop += now[1] - old.pos[1];
      } else viewport.scrollTo(old.left, old.top);
    }
    resize = new ResizeObserver(() => {
      if (container.clientWidth !== width && container.isConnected) arrange();
    });
    resize.observe(container);
    enablePan(viewport);
    return {active, viewport, getPosition, arrange};
  }

  function enablePan(view) {
    let start;
    view.addEventListener("pointerdown", e => {
      if (e.button !== 0 || e.pointerType !== "mouse" || e.target.closest("button")) return;
      start = {x: e.clientX, y: e.clientY, left: view.scrollLeft, top: view.scrollTop};
      view.setPointerCapture(e.pointerId);
    });
    view.addEventListener("pointermove", e => {
      if (!start) return;
      view.classList.add("panning");
      view.scrollTo(start.left + start.x - e.clientX, start.top + start.y - e.clientY);
    });
    view.addEventListener("lostpointercapture", () => {
      start = null;
      view.classList.remove("panning");
    });
  }

  function tally(title, id, columns) {
    const heading = el("h2", "", title);
    heading.id = id;
    const body = el("tbody", "");
    const table = el("table", "wt chain-table", el("thead", "",
      el("tr", "", ...columns.map(text => el("th", "", text)))), body);
    plan.append(heading, el("div", "tw", table));
    return body;
  }
  const cell = (...parts) => el("td", "", ...parts);
  function named(item, n) {
    return el("span", "tally-name", icon(item), el("span", "", label(item)), n ? el("b", "", amount(item, n)) : null);
  }
  function summaries() {
    const notes = [];
    if (graph.random) notes.push("Chance outputs assume a successful roll each run. Extra attempts may be needed.");
    if (graph.materials.some(n => n.cycle)) notes.push("A loop needs existing stock before you can start.");
    if (graph.materials.some(n => n.item.missing)) notes.push("An empty ingredient tag leaves this route incomplete.");
    if (notes.length) plan.append(el("p", "chain-warning", "⚠ " + notes.join(" ")));
    const materials = tally("Raw Materials and Supplies", "materials", ["Ingredient", "Need", "Source"]);
    for (const node of [...graph.materials].sort((a, b) => a.item.name.localeCompare(b.item.name))) {
      const p = methodFor(node);
      const desc = status(node, graph.choices);
      const source = cell(el("span", "", desc));
      if (!node.cycle) {
        for (const [how, name, slug] of p.item.sources) source.append(el("small", "", how + " ", link(slug + ".html", name)));
      }
      if (p.keep) source.append(el("small", "", " Keep " + units(p.item, p.keep) + " for reuse."));
      if (!node.cycle && p.item.methods.length) source.append(picker.processButton(node, p, false));
      materials.append(el("tr", "", cell(named(p.item)), cell(units(p.item, p.need)), source));
    }
    const steps = tally("Crafting Order", "steps", ["Make", "Runs", "Ingredients"]);
    for (const node of graph.steps) {
      const r = node.recipe;
      const output = cell();
      for (const p of node.products.values()) {
        output.append(named(p.item, p.made));
        if (p.item.methods.length > (node === graph.top ? 1 : 0)) {
          output.append(picker.processButton(node, p, node === graph.top, "", r.station));
        } else output.append(el("small", "", r.station));
        if (p.spare) output.append(el("small", "", units(p.item, p.spare) + " left over"));
        if (p.method.chance < 1) output.append(el("small", "", percent(p.method.chance) + " chance"));
      }
      if (r.grid) output.append(el("small", "", link(r.grid, "Recipe Grid ↗")));
      const input = cell();
      for (const e of node.inputs) {
        const part = named(e.item, e.qty);
        if (canSwap(e)) {
          const slot = e.input.slot;
          for (const tag of slot.tags) {
            part.append(picker.tagButton(tag, slot, () => picker.alternatives(e, tag), "tally-tag"));
          }
          if (!slot.tags.length || outsideTags(slot)) {
            part.append(btn("tally-swap", "Ingredient Choices for " + e.item.name, () => picker.alternatives(e), "⇄"));
          }
        }
        if (e.keep) part.append(el("small", "", "Reusable"));
        input.append(part);
      }
      steps.append(el("tr", "", output, cell(fmt(node.runs)), input));
    }
    plan.append(el("p", "chain-note", "Totals combine shared ingredients before rounding up to whole batches. " +
      "Reusable tools count once. Allow for wear, fuel and power separately."));
  }

  function render(focus, reset = false) {
    picker.dismiss();
    resize?.disconnect();
    params = new URLSearchParams(location.search);
    const named = params.has("item") || params.has("recipe");
    const requested = named ? selectRoot(book, params) : book.byId.get("create:cogwheel")?.methods[0] || book.recipes[0]?.methods[0];
    if (!requested) {
      plan.replaceChildren(el("h1", "", "Recipe Chain"), el("p", "", "This recipe isn’t in the current book."),
        btn("chain-control", "", picker.items, "Choose an Item"));
      return;
    }
    if (reset || !initial || requested.item !== initial.item) {
      initial = requested;
      customZoom = null;
    }
    const prev = !reset && chart ? {left: chart.viewport.scrollLeft, top: chart.viewport.scrollTop,
      pos: focus?.previous && chart.getPosition(focus.previous)} : null;
    const caret = focus === "quantity" && document.getElementById("quantity")?.selectionStart;
    const scroll = window.scrollY;
    root = requested;
    quantity = /^[1-9]\d{0,8}$/.test(params.get("qty")) ? BigInt(params.get("qty")) : root.n;
    graph = RecipePlan.plan(root, quantity, settings(params));
    document.title = root.item.name + " · " + title;
    if (focus === "quantity" && document.activeElement?.id === "quantity") {
      // Keep the focused input connected so the mobile keyboard and selection
      // survive each keystroke. Refresh just its siblings and the calculation.
      const [, tools] = toolbar();
      const current = plan.querySelector(".chain-tools");
      for (const id of ["#more", "#less"]) current.querySelector(id).disabled = tools.querySelector(id).disabled;
      [...current.children].slice(1).forEach(n => n.remove());
      current.append(...[...tools.children].slice(1));
      while (current.nextSibling) current.nextSibling.remove();
    } else plan.replaceChildren(...toolbar());
    chart = drawGraph(prev, focus);
    summaries();
    const live = document.getElementById("plan-status");
    live.textContent = units(root.item, quantity) + " " + root.item.name + ", " + runs(graph.top.runs) +
      ", " + graph.steps.length + " steps and " + graph.materials.length + " supplies.";
    if (focus) {
      if (reset) window.scrollTo(0, 0);
      else window.scrollTo(0, scroll);
      const target = typeof focus === "string" && document.getElementById(focus);
      const field = document.getElementById("quantity");
      picker.restore(target ? (target.disabled ? field : target) : chart.active);
      if (typeof caret === "number") field.setSelectionRange(caret, caret);
    }
  }

  function refresh() {
    try {
      render(undefined, true);
      if (["#steps", "#materials"].includes(location.hash)) document.querySelector(location.hash)?.scrollIntoView();
    } catch (err) {
      plan.replaceChildren(el("h1", "", "Recipe Chain"), el("p", "", "This route is unavailable."),
        link("recipe-chain.html", "Open Recipe Chain"));
      console.error(err);
    }
  }
  try {
    book = makeBook(window.recipeIndex);
    delete window.recipeIndex;
    picker = RecipeChoices.attach(book, {swap, make, start});
    const live = el("span", "chain-live");
    live.id = "plan-status";
    live.setAttribute("role", "status");
    plan.before(live);
    window.addEventListener("popstate", refresh);
    refresh();
    document.fonts?.ready.then(() => chart?.arrange());
  } catch (err) {
    document.querySelector("#chain-load").textContent = "Recipes couldn’t load. Reload this page or open an item’s crafting grid.";
    console.error(err);
  }
})();
