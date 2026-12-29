// Run with node --test tools/wiki/test_field_timing.mjs. Replay the recorded strokes without a game client.
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {test} from "node:test";
import {runInNewContext} from "node:vm";

const read = path => readFileSync(new URL(path, import.meta.url), "utf8");
const patterns = JSON.parse(read("field/rhythm.json"))[1].patterns;

function practice() {
  const parts = new Map(), scores = [1, 30, 60].map(level => ({dataset: {level}}));
  function element(selector) {
    if (!parts.has(selector)) parts.set(selector, {
      querySelector: key => parts.get(key),
      querySelectorAll: key => key === "[data-level]" ? scores : [],
      addEventListener(event, callback) { this[event] = callback; },
      classList: {add() {}, remove() {}},
    });
    return parts.get(selector);
  }
  for (const key of ["article.fg", "[data-timing]", "[data-strike]", "[data-restart]", "[data-ring]",
    "strong", "[data-beat]", "[data-gaps]", "#beat-plan"]) element(key);
  const select = element("[data-tool]");
  function choose(name) {
    const p = patterns.find(entry => entry.name === name);
    select.value = p.gaps.join(" ");
    select.selectedOptions = [{dataset: p}];
    select.change?.();
  }
  choose("Crank");
  runInNewContext(read("web/field.js"), {
    document: element("document"), window: element("window"), navigator: {}, location: {hash:""},
    setTimeout() {}, clearTimeout() {}, matchMedia: () => ({matches:true}),
  });
  function taps(name, gaps, level) {
    choose(name);
    let timeStamp = 500;
    const button = element("[data-strike]");
    const count = () => Number(scores.find(s => s.dataset.level === level).textContent);
    button.click({timeStamp});
    const trace = [count()];
    for (const ticks of gaps) {
      timeStamp += ticks * 50;
      button.click({timeStamp});
      trace.push(count());
    }
    return trace;
  }
  return taps;
}

test("The dial matches all six patterns, all three windows and all four timing trials", () => {
  const taps = practice(), {rows} = JSON.parse(read("field/tables/timing.json"));
  assert.equal(rows.length, 72);
  for (const [name, level, , trial, work, , ideal, actual] of rows) {
    assert.equal(patterns.find(p => p.name === name).gaps.join(", "), ideal);
    assert.equal(taps(name, actual.split(", ").map(Number), level).at(-1), work, [name, level, trial].join(" "));
  }
});

test("Each crank stroke agrees with the quern server trace", () => {
  const taps = practice(), {rows} = JSON.parse(read("field/tables/quern-trials.json"));
  assert.equal(rows.length, 12);
  for (const [level, trial, gaps, , , , trace] of rows) {
    assert.equal(taps("Crank", gaps.split(", ").map(Number), level).join(" → "), trace, [trial, level].join(" "));
  }
  assert.deepEqual(taps("Even", [12, 12, 49], 1), [1, 3, 5, 1]);
});
