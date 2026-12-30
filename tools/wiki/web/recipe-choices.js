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
  const label = item => item.page ? link(item.page + ".html", item.name) : item.name;
  const canSwap = edge => edge.input.slot.tags.length || edge.input.slot.options.length > 1;
  const methodName = m => m.recipe.station + " · " + amount(m.item, m.n) +
    (m.chance < 1 ? " · " + percent(m.chance) + " chance" : "");
  const status = (node, choices) => node.cycle ? "Needs Existing Stock" :
    node.item.missing ? "No Matching Ingredient" : choices.methods.get(node.item.id) === "stock" ? "On Hand" :
      node.recipe ? node.recipe.station : node.item.raw ? "Raw Material" : "Obtain Separately";

  function attach(book, actions) {
    const pop = el("div", "recipe-pop");
    pop.setAttribute("role", "dialog");
    pop.id = "ingredient-preview";
    pop.hidden = true;
    const dialog = el("dialog", "recipe-dialog");
    dialog.setAttribute("aria-labelledby", "choice-title");
    document.body.append(pop, dialog);
    let anchor, returnTo, timer, pinned = false, restoring = false;
    function focusBack(target) {
      restoring = true;
      if (target?.isConnected) target.focus({preventScroll: true});
      restoring = false;
    }
    function close(restore = false) {
      clearTimeout(timer);
      if (!anchor) return;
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
          if (!pop.matches(":hover, :focus-within") && !anchor?.matches(":focus-visible")) close();
        }, 260);
      }
    }
    function position() {
      if (!anchor) return;
      const r = anchor.getBoundingClientRect(), win = document.documentElement;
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
        if (e.detail === 0) targetButtons()[0]?.focus();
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
      if (anchor && !pop.contains(e.target) && !anchor.contains(e.target)) close();
    }
    document.addEventListener("pointerdown", outside, true);
    document.addEventListener("focusin", outside, true);
    document.addEventListener("keydown", e => {
      if (e.key === "Escape" && anchor) {
        e.preventDefault();
        close(true);
      }
    });
    window.addEventListener("scroll", e => {
      if (anchor && !pop.contains(e.target)) position();
    }, true);
    window.addEventListener("resize", position);

    function picker({title, hint, entries, row, key, prompt, limit = Infinity}) {
      returnTo = anchor || document.activeElement;
      close();
      const heading = el("h2", "", title);
      heading.id = "choice-title";
      const count = el("span", "choice-count");
      count.setAttribute("role", "status");
      const dismiss = btn("pick-close", "Close", () => dialog.close(), "×");
      const filter = el("input", "pick-filter");
      filter.type = "search";
      filter.placeholder = prompt;
      filter.setAttribute("aria-label", prompt);
      filter.autocomplete = "off";
      const list = el("div", "choice-list");
      list.setAttribute("role", "list");
      dialog.replaceChildren(el("div", "pick-head", heading, dismiss), el("p", "pick-hint", hint),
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
            list.children[start]?.querySelector("button")?.focus();
          }, "Show More"));
        }
        list.append(batch);
      }
      function update() {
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
          const first = list.querySelector("button:not(:disabled)");
          if (e.key === "ArrowDown") first?.focus();
          else if (matches.length === 1) first?.click();
        }
      });
      update();
      dialog.showModal();
      if (!window.matchMedia("(pointer: coarse)").matches) filter.focus({preventScroll: true});
    }
    dialog.addEventListener("keydown", e => {
      if (e.key === "Escape") {
        e.preventDefault();
        dialog.close();
      }
    });
    dialog.addEventListener("close", () => {
      focusBack(returnTo);
      dialog.replaceChildren();
    });
    dialog.addEventListener("click", e => {
      if (e.target !== dialog) return;
      const b = dialog.getBoundingClientRect();
      if (e.clientX < b.left || e.clientX > b.right || e.clientY < b.top || e.clientY > b.bottom) dialog.close();
    });
    function choose(callback) {
      return () => {
        returnTo = null;
        if (dialog.open) dialog.close();
        close();
        callback();
      };
    }
    function itemButton(item, selected, enabled, onChoose) {
      const mark = !enabled ? "Excluded Here" : selected ? "✓" : "›";
      const b = btn("choice-option", "", choose(onChoose), icon(item),
        el("span", "pick-text", el("strong", "", item.name), el("small", "", id(item))),
        el("span", "pick-mark", mark));
      if (selected) b.setAttribute("aria-current", "true");
      b.disabled = !enabled;
      b.dataset.item = item.id;
      return b;
    }
    const itemKey = item => item.name + " " + id(item);
    function alternatives(edge, tag) {
      const slot = edge.input.slot;
      const allowed = new Set(slot.options.filter(item => !item.missing));
      const entries = tag ? tag.members : [...allowed].sort((a, b) => itemKey(a).localeCompare(itemKey(b)));
      const other = entries.some(item => !allowed.has(item));
      picker({
        title: tag ? "#" + tag.id : "Ingredient Choices",
        hint: "Choose " + units(edge.item, edge.qty) + " for " + edge.parent.item.name + "." +
          (other ? " Greyed entries are in the tag but don’t match this recipe." : ""),
        entries, key: itemKey, prompt: "Filter by name or ID",
        row: item => itemButton(item, item === edge.item, allowed.has(item), () => actions.swap(edge, item))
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

    function methods(node, product, top) {
      const item = product.item;
      const entries = item.methods.map(m => {
        const parts = m.recipe.inputs.map(input => {
          const slot = input.slot;
          const text = slot.tags.length ? slot.tags.map(t => "#" + t.id).join(slot.all ? " & " : " / ")
            : slot.options.slice(0, 2).map(i => i.name).join(" / ") + (slot.options.length > 2 ? "…" : "");
          return text + (input.n > 1n ? " " + amount(slot.options[0], input.n) : "");
        });
        return {m, heading: methodName(m), details: parts.join(" · "), name: m.recipe.id};
      });
      if (!top) entries.unshift({m: null, heading: "Use Stock", details: "Count this as an item you already have.", name: ""});
      picker({
        title: item.name, hint: "Choose a method to update the whole chain.", prompt: "Filter methods or ingredients",
        entries, key: entry => entry.heading + " " + entry.details + " " + entry.name,
        row: ({m, heading, details, name}) => {
          const active = (product.method || null) === m;
          const button = btn("choice-option", "", choose(() => actions.make(node, item, m)),
            el("span", "pick-text", el("strong", "", heading), el("span", "", details), el("small", "", name)),
            el("span", "pick-mark", active ? "✓" : "›"));
          button.dataset.method = m?.recipe.id || "stock";
          if (active) button.setAttribute("aria-current", "true");
          return button;
        }
      });
    }
    function group(edge, tag) {
      const allowed = edge.input.slot.options;
      const members = tag ? tag.members : allowed;
      const title = tag ? "#" + tag.id : "All Ingredients";
      const head = btn("tag-open", "", () => alternatives(edge, tag), el("strong", "", title),
        el("span", "", fmt(members.length) + " ›"));
      head.setAttribute("aria-haspopup", "dialog");
      if (tag) head.dataset.tag = tag.id;
      const options = el("div", "swap-examples");
      const valid = tag ? new Set(members) : null;
      const examples = allowed.filter(i => !i.missing && i !== edge.item && (!valid || valid.has(i)));
      // Prefer recognisable equivalents first, and keep the entire set one press away.
      for (const item of examples.slice(0, 4)) {
        const duplicate = examples.some(i => i !== item && i.name === item.name);
        const provider = duplicate ? id(item).split(":")[0] : "";
        const title = el("span", "", item.name);
        if (provider) title.append(el("small", "", provider));
        const b = btn("swap-item", "Use " + item.name + (provider ? " from " + provider : ""),
          choose(() => actions.swap(edge, item)), icon(item), title);
        b.dataset.item = item.id;
        options.append(b);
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
          const caption = "For " + edge.parent.item.name + " " + amount(edge.item, edge.qty);
          parts.push(el("div", "swap-caption", caption + (slot.all ? " · Match all tags" : "")));
          for (const tag of slot.tags) parts.push(group(edge, tag));
          if (!slot.tags.length || slot.options.some(i => !i.missing && !slot.tags.some(t => t.members.includes(i)))) {
            parts.push(group(edge, null));
          }
        }
        const method = p.method;
        const text = method ? methodName(method) + " · " + runs(node.runs) : status(node, graph.choices);
        const foot = el("div", "preview-method", el("span", "", text));
        const top = node === graph.top;
        if (p.item.methods.length > (top ? 1 : 0)) {
          foot.append(btn("method-open", "", () => methods(node, p, top), "Methods ›"));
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
    return {bind, items, methods, close, alternatives, restore: focusBack, dismiss() {
      if (dialog.open) dialog.close();
      close();
    }};
  }
  return {attach, el, btn, link, icon, amount, units, percent, fmt, label, runs, canSwap, status};
})();
