import assert from "node:assert/strict";
import {releaseSections} from "./releases.mjs";
import {page} from "./page.mjs";

const current={title:"Nightly · 0.1.0-alpha.20261227.8",tag:"modpack-v0.1.0-alpha.20261227.8",
  id:"active",day:"2026-12-29"};
async function history(items,entry=current) {
  const pointer={manifest:entry.id,site:[{...entry,items}]};
  const bucket={head:async()=>null,get:async key=>key==="channels/nightly"?
    {uploaded:new Date(),json:async()=>pointer}:null};
  return releaseSections(bucket,"player");
}

const notes=Array.from({length:19},(_,i)=>"Note "+i);
notes[0]="Start a fresh world";
notes[1]="Raise the Ritual Cairn";
notes[4]="Open the Ledger with";
notes[7]="In Act 7, feed";
notes[12]="Find related furniture and";
notes[14]="Look for engravings that";
notes[16]="Save your first blueprint";
notes[18]="Both profiles share repeated";
const releases=await history(notes);
const {log}=releases;
assert.match(log,/<h4>Before you play<\/h4><ul><li>Start a fresh world<\/li>/);
assert.match(log,/<h4>Ritual Cairn<\/h4><ul><li>Raise the Ritual Cairn<\/li>/);
assert.match(log,/<h4>Industry &amp; automation<\/h4><ul><li>In Act 7, feed<\/li>/);
assert.match(log,/<h4>Performance<\/h4><ul><li>Both profiles share repeated<\/li>/);
assert.equal(log.match(/<h4>/g).length,8);
assert.ok(log.includes(`/tree/${current.tag}"`));
assert.ok(log.includes(`>${current.title}<svg`));
assert.ok(!releases.summary.includes("<h4>"));
for(const route of ["changelog",undefined]) assert.ok(page("/download","example.test",releases,route).includes(log));

const rollback=["Restored this release.",...notes];
const restored=await history(rollback);
assert.deepEqual([...restored.log.matchAll(/<li>(.*?)<\/li>/g)].map(m=>m[1]),rollback);
assert.ok(restored.log.includes('<div class="notice">'));
assert.ok(!(await history(notes.slice(1))).log.includes("<h4>"));
assert.ok(!(await history(notes,{...current,tag:undefined})).log.includes("<h4>"));

assert.ok(!(await history([...notes].reverse())).log.includes("<h4>"));
const next=await history(["Before you play — Back up your world.","Tools & gear — Use <iron>.",
  "Tools & gear — Wear gloves.","A plain note.","<img> — <script>"],{...current,tag:'invalid"'});
assert.ok(!next.log.includes("href="));
assert.match(next.log,/<h4>Tools &amp; gear<\/h4><ul><li>Use &lt;iron&gt;.<\/li><li>Wear gloves.<\/li><\/ul>/);
assert.ok(next.log.includes("<li>A plain note.</li>"));
assert.ok(next.log.includes("<h4>&lt;img&gt;</h4><ul><li>&lt;script&gt;</li>"));
console.log("PASS release topics, rollback, fallback, escaping and build links");
