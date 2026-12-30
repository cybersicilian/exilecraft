/* node --test tools/wiki/test_recipe_plan.cjs
   The same planner and renderer as the static page, without any browser or DOM. */
"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const {makeBook, settings, selectRoot, plan} = require("./web/recipe-plan.js");
const {layout} = require("./web/recipe-layout.js");

function book() {
  return makeBook({
    version: 1, public: 5,
    items: ["board", "saw", "log", "plank", "rod", "offcut", "blade", "willow", "ore", "block", "bar"]
      .map(name => [name, name, "", "", Number(["log", "willow", "ore"].includes(name)), Number(name === "saw")]),
    tags: [["timber", [2, 7, 5]], ["blanks", [3, 4]], ["empty", []]],
    slots: [[[3], [], 0], [[4], [], 0], [[2, 7], [0], 0], [[1], [], 0], [[5], [], 0],
      [[6], [], 0], [[8], [], 0], [[9], [], 0], [[10], [], 0], [[], [2], 0]],
    recipes: [
      ["finish", "tool", "Bench", "", [[0, 2], [1, 2], [3, 1, 1]], [[0, 2, 1]], ""],
      ["mill", "c", "Mill", "", [[2, 1]], [[3, 4, 1], [5, 2, 1]], ""],
      ["shape", "c", "Bench", "", [[0, 2], [3, 1, 1]], [[4, 4, 1]], ""],
      ["saw", "c", "Bench", "", [[5, 1]], [[1, 1, 1]], ""],
      ["forge", "c", "Forge", "", [[6, 3]], [[6, 1, 1]], ""],
      ["co", "c", "Bench", "", [[0, 4], [4, 6]], [[0, 1, 1]], ""],
      ["costly", "c", "Press", "", [[6, 1]], [[4, 1, .5]], ""],
      ["pack", "c", "Bench", "", [[8, 9]], [[9, 1, 1]], ""],
      ["unpack", "c", "Bench", "", [[7, 1]], [[10, 9, 1]], ""],
      ["incomplete", "c", "Bench", "", [[9, 1]], [[4, 1, 1]], ""],
    ],
  });
}
function route(text, count) {
  const data = book(), params = new URLSearchParams(text);
  const root = selectRoot(data, params);
  return plan(root, count || root.n, settings(params));
}
function amounts(g) {
  return Object.fromEntries(g.nodes.flatMap(n => [...n.products.values()].map(p => [p.item.id, p.need])));
}
test("diamond demand rounds after merging each operation, while sharing reusable tools", () => {
  const g = route("recipe=finish", 5n);
  assert.deepEqual(amounts(g), {board: 5n, rod: 6n, plank: 10n, log: 3n, saw: 1n, blade: 1n, ore: 3n});
  assert.equal(g.top.runs, 3n);
  assert.equal(g.top.products.get(g.top.item).spare, 1n);
  for (const e of g.edges) {
    assert(e.parent.depth < e.child.depth);
    assert(g.steps.indexOf(e.child) < g.steps.indexOf(e.parent));
  }
});
test("a co-product does not require a second batch beyond the larger demand", () => {
  const g = route("recipe=co");
  assert.deepEqual(amounts(g), {board: 1n, plank: 4n, offcut: 6n, log: 3n});
  assert.equal(g.steps.length, 2);
  assert.equal(g.steps[0].runs, 3n);
  assert.equal(route("recipe=mill&item=offcut").top.item.id, "offcut");
});
test("full tag remains available when a recipe excludes a member", () => {
  const g = route("recipe=mill&use.mill@0=offcut");
  const edge = g.top.inputs[0];
  assert.equal(edge.input.slot.tags[0].members.length, 3);
  assert.equal(edge.input.slot.options.length, 2);
  assert.equal(edge.item.id, "log");
  assert.equal(route("recipe=mill&use.mill@0=willow").top.inputs[0].item.id, "willow");
});
test("use stock, alternative method, chance and exact integer quantities", () => {
  const g = route("recipe=finish&make.saw=stock&make.rod=costly", 5n);
  assert.deepEqual(amounts(g), {board: 5n, plank: 6n, rod: 6n, log: 2n, ore: 6n, saw: 1n});
  assert.equal(g.random, true);
  const n = 9007199254740993n;
  assert.equal(route("recipe=finish", n).top.runs, (n + 1n) / 2n);
});
test("conversion rings terminate at explicit stock, empty tags do not become stock items", () => {
  const g = route("recipe=pack");
  assert.equal(g.materials.length, 1);
  assert.equal(g.materials[0].cycle, true);
  assert.equal(route("recipe=incomplete").materials[0].item.missing, true);
  assert.equal(selectRoot(book(), new URLSearchParams("recipe=obsolete")), null);
});
test("stable non-overlapping ranks and unobstructed through lanes", () => {
  const {nodes, edges} = route("recipe=finish");
  const size = n => ({width: n.id % 2 ? 90 : 121, height: n.id % 3 ? 70 : 104});
  const draw = () => layout(nodes, edges, size);
  const a = draw(), b = draw();
  assert.deepEqual(a.routes.map(r => r.path), b.routes.map(r => r.path));
  const seen = new Set(a.routes.flatMap(r => r.points));
  for (const p of seen) {
    assert(p.x - p.width / 2 >= 0 && p.x + p.width / 2 <= a.width);
    assert(p.y >= 0 && p.y + p.height <= a.height);
    for (const q of seen) {
      if (p !== q && p.depth === q.depth) assert(Math.abs(p.x - q.x) >= (p.width + q.width) / 2);
    }
  }
  assert(a.routes.some(r => r.points.length > 2));
});
