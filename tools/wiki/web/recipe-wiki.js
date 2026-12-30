/* The same hint, tag and searchable picker as the graph. A regular article
   downloads only the lists the reader actually inspects. */
(() => {
  "use strict";
  const {el, btn, icon, link, fmt} = RecipeChoices;
  const {hints, picker} = RecipeChoices.attach();
  const loaded = new Map(), waiting = new Map();
  window.recipeMembers = (key, [rows, allowed, names, all, kind]) => {
    const items = rows.map(([id, name, icon, page]) => ({id, name, icon, page, fluid: id.startsWith("~")}));
    const refs = indices => indices.map(i => items[i]);
    const tags = names.map(([name, ids]) => ({
      id: name.replace(/^~/, ""), fluid: name.startsWith("~"), members: refs(ids)
    }));
    loaded.set(key, {options: refs(allowed), tags, all, kind});
  };
  function members(source) {
    const key = source.dataset.choices;
    if (loaded.has(key)) return Promise.resolve(loaded.get(key));
    if (waiting.has(key)) return waiting.get(key);
    const task = new Promise((resolve, reject) => {
      const script = document.createElement("script");
      script.src = "ingredients/" + key + ".js";
      script.onload = script.onerror = () => {
        script.remove();
        waiting.delete(key);
        if (loaded.has(key)) resolve(loaded.get(key));
        else reject(new Error("Missing ingredient list"));
      };
      document.head.append(script);
    });
    waiting.set(key, task);
    return task;
  }
  function active(source, slot) {
    return slot.tags.find(t => t.id === source.dataset.tag);
  }
  function preview(source) {
    if (source.dataset.choices) return members(source).then(slot => {
      const tag = active(source, slot);
      const info = hints.examples(tag, slot, source.dataset.amount);
      if (!tag && slot.tags.length) {
        info[0] = el("div", "hint-tags", ...slot.tags.map(hints.tagName));
        info.splice(1, 0, slot.all ? "Match all tags" : "Match any tag");
      }
      return info;
    });
    if (source.matches(".chain-link")) {
      const name = source.closest(".member-row")?.querySelector("strong")?.textContent ||
        source.getAttribute("aria-label").replace(/^Recipe Chain for /, "");
      return [el("strong", "", "Recipe Chain"), el("span", "hint-note", name)];
    }
    const text = source.getAttribute("aria-label") || source.textContent;
    const img = source.querySelector("img");
    const head = el("strong", "hint-item", img?.cloneNode(), text);
    return source.matches("a") ? [head, el("span", "hint-note", "View Item")] : [head];
  }
  hints.delegate("[data-choices], .gs, a.part, .recipe-parts span.part, .chain-link", preview);

  function chainFor(source) {
    const pos = source.dataset.pos;
    const action = source.closest("tr, figure")?.querySelector(".chain-link");
    if (!action || pos == null) return;
    const recipe = new URL(action.href).searchParams.get("recipe");
    if (recipe) return {base: action.href, key: "use." + recipe + "@" + pos};
  }
  function renderMember(item, enabled, route) {
    const id = item.id.replace(/^~/, "").replace("|", " · ");
    const label = el("span", "pick-text", el("strong", "", item.name), el("small", "", id));
    const entry = item.page ? link(item.page + ".html", icon(item), label) : el("span", "", icon(item), label);
    entry.className = "choice-option";
    const row = el("div", "member-row", entry);
    row.dataset.item = item.id;
    if (!enabled) {
      row.append(el("small", "excluded", "Excluded Here"));
    } else if (route) {
      const url = new URL(route.base);
      url.searchParams.set(route.key, item.id);
      const chain = link(url);
      chain.className = "chain-link";
      chain.setAttribute("aria-label", "Use " + item.name + " in Recipe Chain");
      row.append(chain);
    }
    return row;
  }
  function browse(source, slot, tag, replace = false) {
    const route = chainFor(source);
    const allowed = new Set(slot.options);
    const entries = tag ? tag.members : [...allowed].sort((a, b) => a.name.localeCompare(b.name));
    const other = entries.some(item => !allowed.has(item));
    const extras = slot.options.some(item => !slot.tags.some(t => t.members.includes(item)));
    const intro = el("span", "member-note");
    if (slot.tags.length > 1 || (extras && slot.tags.length)) {
      const nav = el("span", "member-tabs");
      const all = btn("tag-open choice-swap", "All Matching Ingredients", () => browse(source, slot, null, true),
        "All Matches", el("span", "tag-size", fmt(allowed.size)));
      if (!tag) all.setAttribute("aria-current", "true");
      nav.append(all);
      for (const t of slot.tags) {
        const button = hints.tagButton(t, slot, () => browse(source, slot, t, true));
        if (t === tag) button.setAttribute("aria-current", "true");
        nav.append(button);
      }
      intro.append(nav);
    }
    if (slot.all) intro.append("Ingredients must match all tags. ");
    if (other) intro.append(fmt(entries.filter(i => allowed.has(i)).length) + " of " + fmt(entries.length) + " match this recipe. ");
    if (route && allowed.size) {
      const symbol = el("span", "chain-symbol");
      symbol.setAttribute("aria-label", "the recipe chain icon");
      symbol.setAttribute("role", "img");
      intro.append("Select ", symbol, " to use an ingredient in the recipe chain.");
    }
    picker({
      title: tag ? hints.tagName(tag) : "Ingredient Choices",
      hint: intro, origin: source, replace, entries, prompt: "Filter by name or ID",
      key: item => item.name + " " + item.id,
      row: item => renderMember(item, allowed.has(item), route)
    });
  }

  let pending;
  document.addEventListener("keydown", e => { if (e.key === "Escape") pending = null; });
  document.addEventListener("click", async e => {
    const source = e.target.closest("[data-choices]");
    pending = source;
    if (!source) return;
    hints.hide();
    source.setAttribute("aria-busy", "true");
    try {
      const slot = await members(source);
      if (pending === source && source.isConnected) browse(source, slot, active(source, slot));
    } catch {
      if (pending !== source) return;
      const feedback = el("div", "recipe-hint load-failed", "Couldn’t load ingredients. Select the tag to retry.");
      feedback.setAttribute("role", "alert");
      document.body.append(feedback);
      setTimeout(() => feedback.remove(), 3500);
    } finally {
      source.removeAttribute("aria-busy");
    }
  });
})();
