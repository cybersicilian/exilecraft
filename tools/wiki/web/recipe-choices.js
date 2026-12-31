/* Transient hover/focus preview plus a searchable, keyboard-accessible full list.
   An ingredient predicate can accept a subset or a union of entire game tags. */
"use strict";
const RecipeChoices = (() => {
  function el(tag, cls, ...children) {
    const node = document.createElement(tag);
    if (cls) node.className = cls;
    node.append(...children.filter(x => x != null));
    return node;
  }
  function btn(cls, label, onclick, ...children) {
    const button = el("button", cls, ...children);
    button.type = "button";
    if (label) button.setAttribute("aria-label", label);
    button.addEventListener("click", onclick);
    return button;
  }
  function link(url, ...children) {
    const a = el("a", "", ...children);
    a.href = url;
    return a;
  }
  function icon(item) {
    const slot = el("span", "slot");
    slot.setAttribute("aria-hidden", "true");
    if (item.icon) {
      const img = document.createElement("img");
      img.loading = "lazy";
      img.decoding = "async";
      img.alt = "";
      img.src = "icons/" + item.icon;
      slot.append(img);
    } else {
      const text = item.fluid ? "◒" : item.missing ? "?" :
        item.name.split(/\s+/).slice(0, 2).map(s => s[0]).join("").toUpperCase();
      slot.append(el("span", "glyph k-item", text));
    }
    return slot;
  }
  const fmt = n => n.toLocaleString("en-US");
  const units = (item, n) => fmt(n) + (item.fluid ? " mB" : "");
  const amount = (item, n) => item.fluid ? units(item, n) : "×" + fmt(n);
  const percent = chance => (100 * chance).toLocaleString("en-US", {maximumSignificantDigits: 4}) + "%";
  const runs = n => fmt(n) + (n === 1n ? " run" : " runs");
  const id = item => item.id.replace(/^~/, "").replace("|", " · ");
  function label(item, illustrated = false) {
    const children = [illustrated ? icon(item) : null, item.name];
    if (!item.url) return el("span", illustrated ? "inline-item" : "", ...children);
    const a = link(item.url, ...children);
    a.className = "item-article" + (illustrated ? " inline-item" : "");
    return a;
  }
  // Selection and visiting an article are independent actions.
  function option(item, button, cls) {
    if (!item.url) return button;
    const a = link(item.url, "↗");
    a.className = "item-article open-article";
    a.dataset.name = item.name;
    a.setAttribute("aria-label", (item.url.includes("#equivalent-") ? "View Equivalent for " : "Read About ") + item.name);
    return el("div", cls, button, a);
  }
  const canSwap = edge => edge.input.slot.tags.length || edge.input.slot.options.length > 1;
  const outsideTags = slot => slot.options.some(i => !i.missing && !slot.tags.some(t => t.members.includes(i)));
  const methodName = m => m.recipe.station + " · " + amount(m.item, m.n) +
    (m.chance < 1 ? " · " + percent(m.chance) + " chance" : "");
  const status = (node, choices) => node.cycle ? "Needs Existing Stock" :
    node.item.missing ? "No Matching Ingredient" : choices.methods.get(node.item.id) === "stock" ? "On Hand" :
      node.recipe ? node.recipe.station : node.item.raw ? "Raw Material" : "Obtain Separately";

  function station(recipe) {
    if (!recipe.stationUrl) return recipe.station;
    const target = link(recipe.stationUrl, recipe.station);
    target.className = "station-link";
    return target;
  }

  // Preserve the registry path and its short spelling in every ingredient filter.
  function tagTerms({id, label}) {
    const path = id.slice(id.indexOf(":") + 1), leaf = path.split("/").pop();
    return [label, "#" + id, "#" + path, "#" + leaf, "#" + label].join(" ");
  }
  function attach(book, actions) {
    const pop = el("div", "recipe-pop");
    pop.setAttribute("role", "dialog");
    pop.id = "ingredient-preview";
    pop.hidden = true;
    const dialog = el("dialog", "recipe-dialog");
    dialog.setAttribute("aria-labelledby", "choice-title");
    document.body.append(pop, dialog);
    const hints = RecipeHints.attach(dialog, {el, btn, icon, fmt});
    hints.delegate(".station-link", link => [el("strong", "hint-item", link.querySelector("img")?.cloneNode(), link.textContent),
      el("span", "hint-note", link.pathname.split("/").pop().startsWith("process-") ? "Browse Recipes" : "View Station")]);
    let back;
    let anchor, returnTo, timer, pinned = false, restoring = false;
    function focusBack(target) {
      restoring = true;
      if (target?.isConnected) target.focus({preventScroll: true});
      restoring = false;
    }
    function close(restore = false) {
      clearTimeout(timer);
      if (!anchor) return;
      hints.hide();
      const target = anchor;
      anchor.setAttribute("aria-expanded", "false");
      anchor = null;
      pop.hidden = true;
      pop.replaceChildren();
      pinned = false;
      if (restore) focusBack(target);
    }
    function later() {
      if (!pinned) {
        clearTimeout(timer);
        timer = setTimeout(() => {
          if (!pop.matches(":hover, :focus-within") && !anchor?.matches(":focus-visible") &&
              !document.querySelector(".recipe-hint:is(:hover, :focus-within)")) close();
        }, 260);
      }
    }
    function position() {
      if (!anchor) return;
      const r = (anchor.closest(".chain-block") || anchor).getBoundingClientRect();
      const win = document.documentElement;
      const region = anchor.closest(".chain-scroll")?.getBoundingClientRect();
      const ceiling = Math.max(8, (document.querySelector(".top")?.getBoundingClientRect().bottom || 0) + 5);
      const clamp = (v, a, b) => Math.max(a, Math.min(v, b));
      if (r.bottom < ceiling || r.top > win.clientHeight || (region && (r.right < region.left ||
          r.left > region.right || r.bottom < region.top || r.top > region.bottom))) return close();
      pop.style.maxHeight = Math.max(90, win.clientHeight - ceiling - 10) + "px";
      const w = pop.offsetWidth, h = pop.offsetHeight, maxY = win.clientHeight - h - 8;
      let x = r.left + (r.width - w) / 2, y = r.bottom + 4;
      // For tall previews use the side with more room, keeping the trigger exposed.
      if (y > maxY && r.top - h - 4 >= ceiling) y = r.top - h - 4;
      else if (y > maxY && (r.right + w + 12 < win.clientWidth || r.left >= w + 12)) {
        x = r.right + w + 12 < win.clientWidth ? r.right + 4 : r.left - w - 4;
        y = r.top + (r.height - h) / 2;
      }
      pop.style.left = clamp(x, 8, win.clientWidth - w - 8) + "px";
      pop.style.top = clamp(y, ceiling, maxY) + "px";
    }
    function targetButtons() {
      return [...pop.querySelectorAll("a,button:not(:disabled)")];
    }
    function bind(button, node, graph) {
      button.setAttribute("aria-controls", pop.id);
      button.setAttribute("aria-expanded", "false");
      button.setAttribute("aria-haspopup", "dialog");
      function show(pin) {
        if (dialog.open || restoring) return;
        clearTimeout(timer);
        if (anchor !== button) {
          if (!pin && (pinned || pop.contains(document.activeElement))) return;
          close();
          anchor = button;
          pop.setAttribute("aria-label", node.item.name);
          pop.replaceChildren(...preview(node, graph));
          pop.scrollTop = 0;
          pop.hidden = false;
          button.setAttribute("aria-expanded", "true");
          position();
        }
        pinned ||= pin && !!anchor;
      }
      button.addEventListener("pointermove", e => {
        if (e.pointerType !== "touch" && !e.buttons) show(false);
      });
      button.addEventListener("pointerleave", later);
      button.addEventListener("focus", () => {
        if (button.matches(":focus-visible")) show(false);
      });
      button.addEventListener("click", e => {
        if (anchor === button && pinned) return close(true);
        show(true);
        // Enter leads straight to the ingredient or process selector. Tab
        // follows document order, including the article links above it.
        if (e.detail === 0) (pop.querySelector('button[aria-haspopup="dialog"]') || targetButtons()[0])?.focus();
      });
      button.addEventListener("keydown", e => {
        if (e.key === "Tab" && !e.shiftKey && anchor === button && targetButtons().length) {
          e.preventDefault();
          targetButtons()[0].focus();
        }
      });
    }
    pop.addEventListener("pointerenter", () => clearTimeout(timer));
    pop.addEventListener("pointerleave", later);
    pop.addEventListener("keydown", e => {
      const buttons = targetButtons();
      if (e.key === "Tab" && e.shiftKey && e.target === buttons[0]) {
        e.preventDefault();
        focusBack(anchor);
      } else if (e.key === "Tab" && !e.shiftKey && e.target === buttons.at(-1)) {
        // Move focus to the trigger first so native Tab continues through the graph.
        close(true);
      }
    });
    function outside(e) {
      if (anchor && !hints.inside(e.target) && !pop.contains(e.target) && !anchor.contains(e.target)) close();
    }
    document.addEventListener("pointerdown", outside, true);
    document.addEventListener("focusin", outside, true);
    document.addEventListener("keydown", e => {
      if (!e.defaultPrevented && e.key === "Escape" && anchor) {
        e.preventDefault();
        close(true);
      }
    });
    window.addEventListener("scroll", e => {
      if (anchor && !pop.contains(e.target)) position();
    }, true);
    window.addEventListener("resize", position);

    function picker({title, hint, entries, row, key, prompt, limit = Infinity, origin, replace = false}) {
      hints.hide();
      if (dialog.open && !replace) {
        // Keep the original list, query and scroll position when looking inside a process.
        const parent = [...dialog.childNodes], trigger = document.activeElement;
        const previous = dialog.querySelector(".choice-list"), scroll = previous.scrollTop;
        back = () => {
          back = null;
          hints.hide();
          dialog.replaceChildren(...parent);
          previous.scrollTop = scroll;
          focusBack(trigger);
          hints.hide();
        };
      } else if (!dialog.open) {
        returnTo = origin || anchor || document.activeElement;
        back = null;
        close();
      }
      const heading = el("h2", "", title);
      heading.id = "choice-title";
      const count = el("span", "choice-count");
      count.setAttribute("role", "status");
      const dismiss = btn("pick-close", "Close", closePicker, "×");
      const filter = el("input", "pick-filter");
      filter.type = "search";
      filter.placeholder = prompt;
      filter.setAttribute("aria-label", prompt);
      filter.autocomplete = "off";
      const list = el("div", "choice-list");
      list.setAttribute("role", "list");
      const goBack = back ? btn("pick-back", "Back to Processes", back, "‹ Processes") : null;
      dialog.replaceChildren(el("div", "pick-head", goBack, heading, dismiss), el("p", "pick-hint", hint),
        el("div", "pick-search", filter, count), list);
      const indexed = entries.map(value => ({value, key: key(value).toLowerCase()}));
      let matches = indexed, shown;
      function addRows() {
        list.querySelector(".pick-more")?.remove();
        const end = Math.min(matches.length, shown + limit), batch = document.createDocumentFragment();
        for (; shown < end; shown++) {
          const line = el("div", "choice-line", row(matches[shown].value));
          line.setAttribute("role", "listitem");
          batch.append(line);
        }
        if (end < matches.length) {
          batch.append(btn("pick-more", "", () => {
            const start = shown;
            addRows();
            list.children[start]?.querySelector("button,a[href]")?.focus();
          }, "Show More"));
        }
        list.append(batch);
      }
      function update() {
        hints.hide();
        const words = filter.value.toLowerCase().trim().split(/\s+/);
        matches = indexed.filter(v => words.every(w => v.key.includes(w)));
        if (filter.value.trim()) {
          const q = filter.value.trim().toLowerCase();
          matches.sort((a, b) => Number(b.key.startsWith(q)) - Number(a.key.startsWith(q)));
        }
        shown = 0;
        count.textContent = fmt(matches.length) + " / " + fmt(entries.length);
        list.replaceChildren();
        if (!matches.length) list.append(el("p", "pick-empty", entries.length ? "No matches." : "No members in this tag."));
        else addRows();
        list.scrollTop = 0;
      }
      filter.addEventListener("input", update);
      filter.addEventListener("keydown", e => {
        if (e.key === "ArrowDown" || e.key === "Enter") {
          e.preventDefault();
          const first = list.querySelector(".process-pick") || list.querySelector("button:not(:disabled),a[href]");
          if (e.key === "ArrowDown") first?.focus();
          else if (matches.length === 1) first?.click();
        }
      });
      update();
      const coarse = window.matchMedia("(pointer: coarse)").matches;
      (goBack || dismiss).autofocus = coarse;
      if (!dialog.open) dialog.showModal();
      (coarse ? goBack || dismiss : filter).focus({preventScroll: true});
    }
    dialog.addEventListener("keydown", e => {
      if (!e.defaultPrevented && e.key === "Escape") {
        e.preventDefault();
        if (back) back();
        else closePicker();
      }
    });
    dialog.addEventListener("cancel", e => {
      e.preventDefault();
      if (back) back();
      else closePicker();
    });
    // The native close event is queued. Return focus before a fast second
    // keystroke can reach the page, even when the trigger was inside a preview.
    function closePicker() {
      if (dialog.open) dialog.close();
      if (dialog.open || !dialog.hasChildNodes()) return;
      hints.hide();
      back = null;
      focusBack(returnTo);
      returnTo = null;
      dialog.replaceChildren();
    }
    dialog.addEventListener("close", () => { if (!dialog.open) closePicker(); });
    dialog.addEventListener("click", e => {
      if (e.target !== dialog) return;
      const b = dialog.getBoundingClientRect();
      if (e.clientX < b.left || e.clientX > b.right || e.clientY < b.top || e.clientY > b.bottom) closePicker();
    });
    function choose(callback) {
      return () => {
        hints.hide();
        closePicker();
        close();
        callback();
      };
    }
    function itemButton(item, selected, enabled, onChoose) {
      const mark = !enabled ? "Excluded Here" : selected ? "✓" : "›";
      const b = btn("choice-option", "", choose(onChoose), icon(item),
        memberLabel(item),
        el("span", "pick-mark", mark));
      if (selected) b.setAttribute("aria-current", "true");
      b.disabled = !enabled;
      b.dataset.item = item.id;
      return option(item, b, "pick-option");
    }
    const itemKey = item => item.name + " " + id(item);
    function alternatives(edge, tag, process) {
      const slot = edge.input.slot;
      const allowed = new Set(slot.options.filter(item => !item.missing));
      const entries = tag ? tag.members : [...allowed].sort((a, b) => itemKey(a).localeCompare(itemKey(b)));
      const other = entries.some(item => !allowed.has(item));
      const use = item => process ? actions.make(process.node, process.product, process.method,
        {input: edge.input, item}) : actions.swap(edge, item);
      const hint = process ? el("span", "", "Choose an ingredient to use ", station(process.method.recipe),
        " for ", label(process.product.item, true), ".") :
        el("span", "", "Choose " + units(edge.item, edge.qty) + " for ", label(edge.parent.item, true), ".");
      if (other) hint.append(" Greyed entries are in the tag but don’t match this recipe.");
      picker({
        title: tag ? hints.tagTitle(tag) : "Ingredient Choices",
        hint,
        entries, key: itemKey, prompt: "Filter by name or ID",
        row: item => itemButton(item, item === edge.item && allowed.has(item), allowed.has(item), () => use(item))
      });
    }
    function items() {
      picker({
        title: "Choose an Item", hint: "Find an item or fluid to trace its recipes.",
        entries: book.items.filter(i => i.methods.length).sort((a, b) => itemKey(a).localeCompare(itemKey(b))),
        key: itemKey, prompt: "Find an item or fluid", limit: 64,
        row: item => itemButton(item, false, true, () => actions.start(item))
      });
    }

    function ingredient(input, process) {
      const {slot, n} = input;
      const part = el("span", "process-part");
      const active = process.product.method === process.method;
      const edge = active && process.node.inputs.find(e => e.input === input);
      const select = tag => alternatives(edge || {input}, tag, process);
      for (const tag of slot.tags) {
        if (part.childNodes.length) part.append(slot.all ? " & " : " / ");
        part.append(hints.tagButton(tag, slot, () => select(tag)));
      }
      if (outsideTags(slot)) {
        if (slot.tags.length) part.append(" / ");
        const first = slot.options[0];
        if (slot.options.length > 1) part.append(hints.swapButton(slot, () => select(null)));
        else part.append(label(first, true));
      } else if (!slot.tags.length) part.append("Unknown Input");
      if (n > 1n || slot.options[0].fluid) part.append(el("b", "process-amount", amount(slot.options[0], n)));
      if (input.keep) part.append(el("small", "process-keep", "Reusable"));
      return part;
    }
    function methods(node, product, top) {
      const item = product.item;
      const entries = item.methods.map(m => {
        const parts = m.recipe.inputs.map(({slot, n, keep}) => {
          const names = slot.tags.length ? slot.tags.map(t => t.label || "#" + t.id).join(slot.all ? " & " : " / ")
            : slot.options.slice(0, 2).map(i => i.name).join(" / ") + (slot.options.length > 2 ? "…" : "");
          return names + (n > 1n || slot.options[0].fluid ? " " + amount(slot.options[0], n) : "") +
            (keep ? " reusable" : "");
        });
        return {m, heading: methodName(m), details: parts.join(", "), name: m.recipe.id};
      });
      if (!top) entries.unshift({m: null, heading: "Use Stock", details: "Supply this item from your inventory.", name: ""});
      picker({
        title: el("span", "", label(item, true), " · Processes"), hint: "Choose a process or open a tag to see its ingredients.",
        prompt: "Filter processes or ingredients",
        entries, key: entry => {
          const names = entry.m?.recipe.inputs.flatMap(i => i.slot.tags.length ? i.slot.tags.map(tagTerms) : i.slot.options.map(itemKey)) || [];
          return [entry.heading, entry.details, entry.name, ...names].join(" ");
        },
        row: ({m, heading, details, name}) => {
          const active = (product.method || null) === m;
          const head = el("span", "process-name", el("strong", "", m ? station(m.recipe) : heading));
          if (m) head.append(el("b", "process-yield", amount(item, m.n)));
          if (m?.chance < 1) head.append(el("span", "process-chance", percent(m.chance) + " chance"));
          const button = btn("choice-option process-pick", heading + ", " + details,
            choose(() => actions.make(node, product, m)), el("span", "pick-mark", active ? "✓" : "›"));
          button.dataset.method = name || "stock";
          if (active) button.setAttribute("aria-current", "true");
          const row = el("div", "process-row", el("div", "process-heading", head, button));
          const parts = el("div", "process-ingredients");
          if (m) {
            for (const input of m.recipe.inputs) parts.append(ingredient(input, {node, product, method: m}));
            const similar = entries.filter(e => e.heading === heading && e.details === details).length > 1;
            if (similar) parts.append(el("small", "process-id", name));
            hints.describe(button, () => [el("strong", "", heading), el("span", "hint-note", name)], 560);
          } else parts.append(details);
          row.append(parts);
          return row;
        }
      });
    }
    function processButton(node, product, top, cls = "", text = "Processes") {
      const item = product.item;
      const current = product.method ? ", current process " + product.method.recipe.station : ", supplied from stock";
      const label = "Choose Process for " + item.name + current + ", " + fmt(item.methods.length) +
        (item.methods.length === 1 ? " process" : " processes");
      const button = btn("method-open " + cls, label, () => methods(node, product, top),
        text ? el("span", "", text) : null, el("span", "method-count", fmt(item.methods.length), " ▾"));
      button.setAttribute("aria-haspopup", "dialog");
      button.dataset.product = item.id;
      return button;
    }
    function method(node, product, top, cls = "") {
      const recipe = product.method?.recipe;
      if (!recipe) return processButton(node, product, top, cls, "Processes");
      const line = el("span", "method-line " + cls, station(recipe));
      if (product.item.methods.length > (top || cls === "graph-method" ? 1 : 0)) {
        const name = cls === "graph-method" && node.products.size > 1 ? product.item.name : "";
        const button = processButton(node, product, top, cls === "graph-method" ? "node-process" :
          cls === "toolbar-method" ? "chain-method" : "", name);
        hints.describe(button, () => ["Choose Process", el("span", "hint-note", product.item.name)]);
        line.append(button);
      }
      return line;
    }
    function group(edge, tag) {
      const allowed = edge.input.slot.options;
      const members = tag ? tag.members : allowed;
      const head = tag ? hints.tagButton(tag, edge.input.slot, () => alternatives(edge, tag)) :
        btn("tag-open", "", () => alternatives(edge), "All Ingredients", el("span", "tag-size", fmt(members.length)));
      head.setAttribute("aria-haspopup", "dialog");
      const options = el("div", "swap-examples");
      const valid = tag ? new Set(members) : null;
      const examples = allowed.filter(i => !i.missing && i !== edge.item && (!valid || valid.has(i)));
      // Prefer recognisable equivalents first, and keep the entire set one press away.
      for (const item of examples.slice(0, 4)) {
        const duplicate = examples.some(i => i !== item && i.name === item.name);
        const provider = duplicate ? id(item).split(":")[0] : "";
        const title = el("span", "", item.name);
        if (provider) title.append(el("small", "", provider));
        if (item.hidden) title.append(el("small", "viewer-hidden", "Hidden from the recipe viewer"));
        const b = btn("swap-item", "Use " + item.name + (provider ? " from " + provider : ""),
          choose(() => actions.swap(edge, item)), icon(item), title);
        if (item.hidden) b.setAttribute("aria-label", b.getAttribute("aria-label") + ", hidden from the recipe viewer");
        b.dataset.item = item.id;
        options.append(option(item, b, "swap-option"));
      }
      if (!examples.length) {
        options.append(el("small", "", !members.length ? "No members in this tag." :
          members.includes(edge.item) ? "Only this ingredient matches here." : "No matches for this recipe."));
      }
      return el("div", "swap-group", head, options);
    }
    function preview(node, graph) {
      const parts = [];
      for (const p of node.products.values()) {
        const title = el("div", "preview-name", icon(p.item), el("strong", "", label(p.item)),
          el("b", "", amount(p.item, p.need)));
        parts.push(title);
        const incoming = node.consumers.filter(e => e.item === p.item && canSwap(e));
        for (const edge of incoming) {
          const slot = edge.input.slot;
          parts.push(el("div", "swap-caption", "For ", label(edge.parent.item, true),
            " " + amount(edge.item, edge.qty) + (slot.all ? " · Match all tags" : "")));
          for (const tag of slot.tags) parts.push(group(edge, tag));
          if (!slot.tags.length || outsideTags(slot)) {
            parts.push(group(edge, null));
          }
        }
        const method = p.method;
        const text = method ? [station(method.recipe), methodName(method).slice(method.recipe.station.length),
          " · " + runs(node.runs)] : [status(node, graph.choices)];
        const foot = el("div", "preview-method", el("span", "", ...text));
        const top = node === graph.top;
        if (!node.cycle && p.item.methods.length > (top ? 1 : 0)) {
          foot.append(processButton(node, p, top));
        }
        if (method?.recipe.grid) foot.append(link(method.recipe.grid, "Grid ↗"));
        parts.push(foot);
        if (p.spare) parts.push(el("small", "", units(p.item, p.spare) + " left over."));
        if (p.keep) parts.push(el("small", "", "Keep " + units(p.item, p.keep) + " for reuse."));
      }
      if (!node.recipe && !node.cycle) {
        for (const [how, name, slug] of node.item.sources) parts.push(el("small", "", how + " ", link(slug + ".html", name)));
      }
      if (node.cycle) parts.push(el("small", "", "This route loops back. Supply this amount before starting."));
      return parts;
    }
    return {bind, items, processButton, method, picker, hints, tagButton: hints.tagButton, close, alternatives, restore: focusBack, dismiss() {
      hints.hide();
      closePicker();
      close();
    }};
  }
  function memberLabel(item) {
    const text = el("span", "pick-text", el("strong", "", item.name), el("small", "", id(item)));
    if (item.hidden) text.append(el("small", "viewer-hidden",
      item.url?.includes("#equivalent-") ? "Hidden · View Equivalent" : "Hidden from the recipe viewer"));
    return text;
  }
  return {attach, memberLabel, tagTerms, el, btn, link, icon, amount, units, percent, fmt, label, runs, canSwap, outsideTags, status};
})();
