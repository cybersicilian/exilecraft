import {readFileSync} from "node:fs";
import {archiveNotes} from "./release_archive.mjs";
import assert from "node:assert/strict";
import {packRelease,releaseSections} from "./releases.mjs";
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

const launcher=JSON.parse(readFileSync(new URL("../changes.json",import.meta.url),"utf8"));
assert.equal(archiveNotes.size,16);
for (const [tag,{items,original}] of archiveNotes) {
  const version=tag.split("-v")[1].split("-b")[0];
  const entry=launcher.entries.find(e=>tag.startsWith("launcher-")?e.name==="Launcher "+version:
    tag.endsWith("-preview.1")?e.name==="Modpack 0.1.0 · Preview 1":e.versionId===version);
  assert.deepEqual(items,entry?.items,tag);
  assert.match(original,/^[a-f0-9]{64}$/);
  assert.ok(items.length>0 && items.length<=20 && items.every(s=>s.length<=1000 && !s.includes("\n")));
  const rendered=await history(items,{...current,tag});
  assert.equal(rendered.log.match(/<li>/g).length,items.length);
}
const third={...current,tag:"modpack-v0.1.0-alpha.20261227.3"};
const original="Exilecraft now sends world data in smaller pieces when you join a server. This addresses a problem that could disconnect you before the world loaded.";
const fixed=archiveNotes.get(third.tag).items[0];
const corrected=await history(["Restored this release.",original],third);
assert.ok(corrected.log.includes("<li>Restored this release.</li><li>"+fixed+"</li>"));
assert.ok((await history([original],current)).log.includes(original));
assert.ok((await history([original,"Extra note."],third)).log.includes(original));
assert.ok((await history([original+" Edited."],third)).log.includes(original+" Edited."));
const fresh=await history(archiveNotes.get(current.tag).items);
assert.match(fresh.log,/<div class="notice"><h4>Before you play<\/h4><ul><li>Turn off “Keep saves”/);
assert.ok(fresh.log.includes("<h4>Ritual Cairn</h4>"));
const summary=await releaseSections({head:async()=>null,get:async key=>key==="channels/nightly"?
  {uploaded:new Date(),json:async()=>({manifest:current.id,site:[current]})}:null},"player",false);
assert.deepEqual(summary,{summary:releases.summary,log:""});
console.log("PASS archived copy, exact published lists, operator overrides, offline parity and summary");
const opening="3791a699670c87b3c31f7e9068910c8d0f6b61ee410a70e17a31cc57bd91fc32";
const legacy=await releaseSections({head:async()=>null,get:async key=>key==="channels/nightly"?
  {uploaded:new Date(),json:async()=>({manifest:opening})}:null},"player");
assert.ok(legacy.log.includes(archiveNotes.get("modpack-v0.1.0-alpha.20261227").items[0]));

// Exercise every authored, topic-formatted release without an archive override.
for (const entry of launcher.entries) {
  if (!entry.items.some(line=>line.includes(" — "))) continue;
  const fresh={...current,tag:"modpack-v9.9.9",title:entry.name};
  const rendered=await history(entry.items,fresh);
  const topics=[...new Set(entry.items.map(item=>item.split(" — ")[0]))];
  const escaped=text=>text.replaceAll("&","&amp;").replaceAll("<","&lt;").replaceAll(">","&gt;");
  assert.deepEqual([...rendered.log.matchAll(/<h4>(.*?)<\/h4>/g)].map(m=>m[1]),topics.map(escaped));
  assert.deepEqual([...rendered.log.matchAll(/<li>(.*?)<\/li>/g)].map(m=>m[1]),
    entry.items.map(line=>escaped(line.slice(line.indexOf(" — ")+3))));
  assert.equal(rendered.log.includes('class="notice"'),topics[0]==="Before you play");
  for (const route of ["changelog",undefined])
    assert.ok(page("/download","example.test",rendered,route).includes(rendered.log));
}
console.log("PASS new release topics and text on both routes without archive overrides");

const versionId="0.1.0-alpha.20261227.9";
const ninth=launcher.entries.find(entry=>entry.versionId===versionId);
const tag="modpack-v"+versionId;
const [published]=await packRelease({},"channels/nightly",null,null,
  {manifest:"new-nightly",versionId},ninth.items,tag);
assert.deepEqual(published.items,ninth.items);
assert.ok(!archiveNotes.has(tag));
const preview=await history(published.items,published);
assert.ok(preview.log.includes(`/tree/${tag}"`));
assert.ok(preview.log.includes('<div class="notice"><h4>Before you play</h4>'));
console.log("PASS Nightly .9 publish and render without a website update");
