/* Layered layout for a rooted acyclic graph. Keep a narrow lane for every
   skipped rank so a long connection can't pass through an unrelated node. */
"use strict";
const RecipeLayout = (() => {
  const avg = (list, fn) => list.reduce((n, a) => n + fn(a), 0) / list.length;

  function layout(nodes, edges, size, {gap = 10, space = 34, margin = 14} = {}) {
    const ranks = [], boxes = new Map(), routes = [];
    function add(depth, data) {
      const rank = ranks[depth] ||= [];
      const box = {node: data, prev: [], next: [], depth, x: rank.length, ...sizeOf(data)};
      rank.push(box);
      return box;
    }
    function sizeOf(node) {
      return node ? size(node) : {width: 4, height: 0};
    }
    for (const node of nodes) boxes.set(node, add(node.depth, node));

    const links = new Map();
    for (const edge of edges) {
      const from = boxes.get(edge.parent), to = boxes.get(edge.child);
      if (from.depth >= to.depth) throw new Error("Invalid recipe order");
      // Several slots in one recipe can draw upon the same supply.
      const exits = links.get(from) || new Map();
      links.set(from, exits);
      if (exits.has(to)) {
        exits.get(to).edges.push(edge);
        continue;
      }
      const route = {from, to, edges: [edge], points: [from]};
      routes.push(route);
      exits.set(to, route);
      for (let d = from.depth + 1; d < to.depth; d++) route.points.push(add(d, null));
      route.points.push(to);
      route.points.slice(1).forEach((p, i) => {
        route.points[i].next.push(p);
        p.prev.push(route.points[i]);
      });
    }

    // Alternate direction, ordering siblings by the positions of their neighbours.
    const bottomUp = [...ranks].reverse();
    function sweep(forward, sort) {
      for (const row of forward ? ranks : bottomUp) {
        for (const p of row) {
          const side = forward ? p.prev : p.next;
          p.target = side.length ? avg(side, q => q.x) : p.x;
        }
        if (sort) {
          row.sort((a, b) => a.target - b.target);
          row.forEach((p, i) => { p.x = i - (row.length - 1) / 2; });
        } else align(row);
      }
    }
    for (let i = 0; i < 6; i++) sweep(i % 2 === 0, true);

    // The closest non-overlapping positions to the targets, for a fixed order.
    // Merge neighbouring groups whose proposed positions would overlap.
    function align(row) {
      const blocks = [];
      let left = 0;
      for (let j = 0; j < row.length; j++) {
        const p = row[j];
        p.offset = left + p.width / 2;
        left += p.width + gap;
        const block = {i: j, end: j, start: p.target - p.offset, n: 1};
        while (blocks.length && blocks.at(-1).start > block.start) {
          const other = blocks.pop();
          block.i = other.i;
          block.start = (block.start * block.n + other.start * other.n) / (block.n + other.n);
          block.n += other.n;
        }
        blocks.push(block);
      }
      for (const b of blocks) {
        for (let j = b.i; j <= b.end; j++) row[j].x = row[j].offset + b.start;
      }
    }
    for (let i = 0; i < 10; i++) sweep(i % 2 === 0, false);
    const all = ranks.flat();
    const min = Math.min(...all.map(p => p.x - p.width / 2));
    const max = Math.max(...all.map(p => p.x + p.width / 2));
    let y = margin;
    for (const row of ranks) {
      const h = Math.max(...row.map(p => p.height));
      for (const p of row) {
        p.x = Math.round(p.x - min) + margin;
        p.y = y + Math.floor((h - p.height) / 2);
        p.top = y;
        p.bottom = y + h;
      }
      y += h + space;
    }

    function port(box, adjacent, list) {
      const others = [...list].sort((a, b) => a.x - b.x);
      const f = (others.indexOf(adjacent) + 1) / (list.length + 1);
      return Math.round(box.x + (f - 0.5) * box.width * 0.82);
    }
    for (const r of routes) {
      let x = port(r.from, r.points[1], r.from.next), y = r.from.y + r.from.height;
      r.tip = {x, y};
      r.path = "M" + x + " " + y + " V" + r.from.bottom;
      y = r.from.bottom;
      for (const p of r.points.slice(1)) {
        const nx = p === r.to ? port(p, r.points.at(-2), p.prev) : p.x;
        const ny = p.top, mid = Math.round((y + ny) / 2);
        r.path += " C" + x + " " + mid + " " + nx + " " + mid + " " + nx + " " + ny;
        x = nx;
        // Only bend in the empty band between layers, never in a
        // sibling's bounding box, even when its label wraps to several lines.
        y = p === r.to ? p.y : p.bottom;
        r.path += " V" + y;
      }
    }
    return {boxes, routes, width: Math.ceil(max - min + 2 * margin), height: y - space + margin};
  }
  return {layout};
})();
if (typeof module !== "undefined") module.exports = RecipeLayout;
