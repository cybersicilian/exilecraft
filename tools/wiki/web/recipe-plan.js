/* Recipe graph and whole-batch accounting. No DOM or network dependencies. */
"use strict";
const RecipePlan = (() => {
  const cmp = (a, b) => a < b ? -1 : a > b ? 1 : 0;
  const unique = values => [...new Set(values)];
  const count = value => typeof value === "bigint" ? (value > 0n ? value : 1n) : BigInt(Math.max(1, Math.trunc(Number(value) || 1)));

  // Prefer ordinary stock over decorative variants when both qualify.
  function preference(item) {
    if (item.missing) return 100000;
    if (item.hidden) return 5000;
    if (/^~[^:]+:flowing_/.test(item.id)) return 90;
    if (/^minecraft:oak_(log|planks|slab|wood)$/.test(item.id)) return 0;
    if (/^~?minecraft:/.test(item.id)) return 2;
    if (/^~?exile_/.test(item.id)) return 3;
    if (/^(chipped|everycomp|rechiseled):/.test(item.id)) return 80;
    return 7;
  }

  function difficulty(method) {
    const r = method.recipe;
    // Prefer primary results, ordinary crafting and smelting to recycling
    // finished goods. The score picks a route, never a quantity or a price.
    let score = method.primary ? 0 : 48;
    if (method.chance < 1) score += 80;
    if (/\/(recycling|salvage)\/|:(recycling|salvage)\/|_revert$|_from_.*block$|_from_nuggets$/.test(r.id)) score += 45;
    if (r.id === method.item.id) score += 1;
    else if (r.id.endsWith("_from_blasting_raw_" + method.item.id.split(":").pop().replace(/_ingot$/, ""))) score += 1;
    else if (/^minecraft:crafting_|^exile_core:(shaped|tool_shapeless|kitchen|forming|prep)/.test(r.type)) score += 4;
    else if (/^(exile_core:(firing|blast)|minecraft:stonecutting)$/.test(r.type)) score += 7;
    else if (r.type.includes("mechanical_crafting")) score += 15;
    else score += 11;
    if (/emptying|splashing|dyeing|unpacking|conversion|_from_storage/.test(r.id)) score += 25;
    return score + r.inputs.length * 0.1;
  }

  function makeBook(data) {
    if (data.version !== 1) throw new Error("Please reload the wiki for current recipes.");
    const items = data.items.map(([id, name, icon, page, raw, tool, sources = []], i) => ({
      i, id, name, icon, page, url: data.rows?.[i] || (page && page + ".html"), sources,
      raw: !!raw, tool: !!tool, fluid: id.startsWith("~"), methods: []
    }));
    for (const index of data.hidden || []) items[index].hidden = true;
    const tags = data.tags.map(([id, members]) => ({
      id: id.replace(/^~/, ""), label: data.tagLabels?.[id], fluid: id.startsWith("~"), members: members.map(i => items[i])
    }));
    const slots = data.slots.map(([options, names, all], i) => {
      const slot = {i, options: options.map(j => items[j]), tags: names.map(j => tags[j]), all: !!all};
      if (!options.length) {
        const missing = {i: items.length, id: "?" + i, name: slot.tags.map(t => t.label || "#" + t.id).join(" / ") || "Unknown Input",
          methods: [], sources: [], missing: true, fluid: !!slot.tags[0]?.fluid};
        items.push(missing);
        slot.options.push(missing);
      }
      return slot;
    });
    const recipes = data.recipes.map(([id, type, station, grid, ins, outs, time, stationUrl], i) => {
      const inputs = ins.map(([slot, n, keep], pos) => ({
        slot: slots[slot], n: count(n), keep: !!keep, key: id + "@" + pos, pos
      }));
      const outputs = outs.map(([index, n, chance]) => ({item: items[index], n: count(n), chance}));
      const recipe = {i, id, type, station, stationUrl, grid, inputs, outputs, time, methods: []};
      for (const item of unique(outputs.map(o => o.item))) {
        const group = outputs.filter(o => o.item === item);
        const certain = group.filter(o => o.chance === 1);
        const n = certain.length ? certain.reduce((t, o) => t + o.n, 0n) : group[0].n;
        const chance = certain.length ? 1 : group[0].chance;
        const m = {recipe, item, n, chance, primary: item === outputs[0].item};
        m.weight = difficulty(m);
        item.methods.push(m);
        recipe.methods.push(m);
      }
      return recipe;
    });
    rank(items, slots, recipes);
    const byId = new Map(items.map(i => [i.id, i]));
    const byRecipe = new Map(recipes.map(r => [r.id, r]));
    return {items, tags, slots, recipes, byId, byRecipe, publicCount: data.public};
  }

  // Positive step weights. A finite preferred route always descends to
  // cheaper inputs. Closed conversion rings stay at infinity, never at zero.
  function rank(items, slots, recipes) {
    for (const item of items) {
      item.preference = preference(item);
      // Prefer a known drop to a closed loop or a route with an empty tag.
      item.acquisition = item.sources.length ? 2500 : Infinity;
      item.score = item.missing ? 100000 : item.raw ? 0 : item.methods.length ? item.acquisition : (item.tool || item.page ? 14 : 32);
    }
    const cost = item => item.score + item.preference;
    let changed = true;
    while (changed) {
      changed = false;
      for (const s of slots) {
        let score = Infinity;
        for (const item of s.options) score = Math.min(score, cost(item));
        s.score = score;
      }
      for (const r of recipes) {
        let longest = 0;
        for (const part of r.inputs) longest = Math.max(longest, part.slot.score);
        for (const m of r.methods) {
          m.score = m.weight + longest;
          if (m.score < m.item.score) {
            m.item.score = m.score;
            changed = true;
          }
        }
      }
    }
    for (const item of items) {
      item.methods.sort((a, b) => cmp(a.score, b.score) || a.weight - b.weight || cmp(a.recipe.id, b.recipe.id));
    }
    for (const slot of slots) {
      slot.options.sort((a, b) => cmp(cost(a), cost(b)) || a.preference - b.preference || cmp(a.id, b.id));
    }
  }

  function selectRoot(book, params) {
    const recipe = book.byRecipe.get(params.get("recipe"));
    const item = book.byId.get(params.get("item"));
    if (params.has("recipe") && !recipe) return null;
    if (recipe) return recipe.methods.find(m => m.item === item) || recipe.methods[0];
    return item?.methods[0] || null;
  }

  function settings(params) {
    const inputs = new Map(), methods = new Map();
    for (const [key, value] of params) {
      if (key.startsWith("use.")) inputs.set(key.slice(4), value);
      if (key.startsWith("make.")) methods.set(key.slice(5), value);
    }
    return {inputs, methods};
  }

  // One URL edit can select a process and a particular input from its tag.
  // Carry explicit substitutions between matching slots (including duplicates).
  // A remembered choice for the destination recipe takes precedence.
  function setProcess(params, product, method, top, quantity, pick) {
    if (top && !method) throw new Error("The final item needs a process.");
    if (method && method.item !== product.item) throw new Error("Wrong process output.");
    if (pick && (!method?.recipe.inputs.includes(pick.input) || pick.item.missing ||
        !pick.input.slot.options.includes(pick.item))) throw new Error("Invalid process ingredient.");
    const previous = product.method?.recipe;
    if (method && previous && previous !== method.recipe) {
      const groups = new Map();
      for (const input of previous.inputs) {
        const matches = groups.get(input.slot) || [];
        matches.push(input);
        groups.set(input.slot, matches);
      }
      for (const next of method.recipe.inputs) {
        const prior = groups.get(next.slot)?.shift();
        const key = "use." + next.key;
        if (!prior || params.has(key)) continue;
        const saved = params.get("use." + prior.key);
        if (saved && next.slot.options.some(i => !i.missing && i.id === saved)) params.set(key, saved);
      }
    }
    if (top) {
      params.set("recipe", method.recipe.id);
      params.set("item", product.item.id);
      params.set("qty", String(quantity));
    } else params.set("make." + product.item.id, method?.recipe.id || "stock");
    if (pick) params.set("use." + pick.input.key, pick.item.id);
  }

  function inputItem(input, choices, path) {
    const requested = choices.inputs.get(input.key);
    const options = input.slot.options;
    return (requested && options.find(i => i.id === requested)) ||
      options.find(i => !path.has(i)) || options[0];
  }

  function selectMethod(item, choices, path) {
    const requested = choices.methods.get(item.id);
    if (requested === "stock") return null;
    const chosen = requested && item.methods.find(m => m.recipe.id === requested);
    if (chosen) return chosen;
    if (item.raw || !item.methods.length || (item.sources.length && item.score === item.acquisition)) return null;
    // A pinned method can reverse a default route (e.g. unpack a block).
    // Choose a different producer when possible, else show the stock needed.
    return item.methods.find(m => m.recipe.inputs.every(input => {
      const part = inputItem(input, choices, path);
      return part !== item && !path.has(part);
    }));
  }

  function plan(root, amount, choices = {inputs: new Map(), methods: new Map()}) {
    const stock = new Map(), jobs = new Map(), path = new Set();
    const all = [], edges = [];
    function visit(item, method) {
      const recycle = method === undefined || path.has(item);
      if (recycle) method = null;
      const recipe = method?.recipe;
      // One operation can satisfy two distinct guaranteed products. Random
      // results are separate attempts and never credited as guaranteed stock.
      const key = method ? (method.chance === 1 ? recipe.id : recipe.id + "?" + item.id) : item.id;
      const index = method ? jobs : stock;
      let node = index.get(key);
      if (node?.active) return visit(item, undefined);
      if (node) {
        if (!node.products.has(item)) node.products.set(item, product(item, method));
        if (recycle) node.cycle = true;
        return node;
      }
      node = {id: all.length, item, method, recipe, cycle: recycle, active: true, depth: 0,
        products: new Map([[item, product(item, method)]]), inputs: [], consumers: []};
      index.set(key, node);
      all.push(node);
      if (recipe) {
        path.add(item);
        for (const input of recipe.inputs) {
          const next = inputItem(input, choices, path);
          const child = visit(next, path.has(next) ? undefined : selectMethod(next, choices, path));
          const toolRecipe = recipe.type === "exile_core:tool_shapeless" || recipe.type === "exile_core:tool_shaped";
          const edge = {parent: node, child, item: next, input, keep: input.keep || (next.tool && toolRecipe)};
          node.inputs.push(edge);
          child.consumers.push(edge);
          edges.push(edge);
        }
        path.delete(item);
      }
      node.active = false;
      return node;
    }
    function product(item, method) { return {item, method, used: 0n, keep: 0n}; }
    const top = visit(root.item, root);
    top.products.get(root.item).used = count(amount);
    // Topological demand propagation. Every consumer contributes *before*
    // computing integer batches, including diamond-shaped shared subgraphs.
    const remaining = all.map(n => n.consumers.length), order = [top];
    for (const node of order) {
      node.runs = 0n;
      for (const p of node.products.values()) {
        p.need = p.used + p.keep;
        if (p.method) {
          const runs = (p.need + p.method.n - 1n) / p.method.n;
          if (runs > node.runs) node.runs = runs;
        }
      }
      for (const p of node.products.values()) {
        p.made = p.method ? node.runs * p.method.n : p.need;
        p.spare = p.made - p.need;
      }
      for (const edge of node.inputs) {
        const {child, item, input, keep} = edge;
        const p = child.products.get(item);
        edge.qty = keep ? input.n : node.runs * input.n;
        if (!keep) p.used += edge.qty;
        else if (edge.qty > p.keep) p.keep = edge.qty;
        child.depth = Math.max(child.depth, node.depth + 1);
        if (--remaining[child.id] === 0) order.push(child);
      }
    }
    if (order.length !== all.length) throw new Error("This route could not be ordered.");
    const steps = order.filter(n => n.recipe).reverse();
    const materials = order.filter(n => !n.recipe);
    const random = steps.some(n => n.method.chance < 1);
    return {top, nodes: order, edges, materials, steps, random, choices};
  }

  return {makeBook, selectRoot, settings, setProcess, plan};
})();
if (typeof module !== "undefined") module.exports = RecipePlan;
