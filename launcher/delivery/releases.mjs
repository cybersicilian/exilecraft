import {archiveNotes} from "./release_archive.mjs";

// The active channel or signed ZIP selects its own history. Staging files is invisible.
const legacyDay = "2026-12-27";
const opening = {id:"3791a699670c87b3c31f7e9068910c8d0f6b61ee410a70e17a31cc57bd91fc32",
  title:"Nightly · 0.1.0-alpha.20261227", day:legacyDay,
  items:["The first paired alpha brought matching client and server builds."]};
const december = {id:"1f1581fa8ee49e5201df65b8cdcaeb0469afb79562ad2c001c52287d3ae6fa12",
  title:"Nightly · 0.1.0-alpha.20261227.2",day:legacyDay,items:[
    "Builders can now sell a half load of construction supplies.",
    "Revisit a Delve to see your past discoveries alongside shared findings.",
    "Loading tips favor things you haven’t discovered yet.",
    "When all wake pods are full, new arrivals can wake safely in the hall."
  ]};
const legacyZip="c8380ff5f16f4a4ba5a61ee1a17d07075c08c9ee7de61813f8df4455a7ad9310";
const legacyLauncher=[
  ["Launcher 1.1.2 · Build 103","The launcher shows the modpack version before you install it and beside each installed profile."],
  ["Launcher 1.1.1","Exilecraft appears in your Multiplayer list. You can rename or remove it."],
  ["Launcher 1.1.0","The launcher checks for signed updates on startup and keeps release notes available offline."],
  ["Modpack 0.1.0 · Preview 1","Each Nightly build keeps its own worlds and settings."],
  ["Launcher 1.0.0","Install through Minecraft Launcher or Prism and roll back to a saved instance."]
].map(([title,item])=>({title,items:[item],day:legacyDay}));

const date = value => value.toISOString().slice(0,10);
const validVersion = v => typeof v==="string" && /^[0-9]+\.[0-9]+\.[0-9]+(?:-[0-9A-Za-z.-]+)?$/.test(v) && v.length<=64;
function notes(items) {
  if (!Array.isArray(items) || items.length>20 ||
      items.some(t=>typeof t!=="string" || !t.trim() || t.length>1000))
    throw new RangeError("Invalid public notes");
  return items;
}
function channelName(key) {
  const name=key.slice("channels/".length);
  return name[0].toUpperCase()+name.slice(1);
}
// Repair already-published entries by immutable manifest, including .3 from the old publisher.
const joinFix="e46986dbba294f501465b60e4cbef11bbeb79147bd5f64252b14b5b889edb06c";
const knownPacks=new Map([[opening.id,opening.items],[december.id,december.items],
  [joinFix,["Exilecraft now sends world data in smaller pieces when you join a server. This addresses a problem that could disconnect you before the world loaded."]]]);
const restored="Restored this release.";
// Strip the previous publishers' automatic bookkeeping, even in mixed histories.
const bookkeeping=[
  /^(?:First release with|(?:Updated from .+?\. )?This release contains) [\d,]+ pack files?\.?$/i,
  /^(?:Added|Updated|Removed) [\d,]+ (?:mods?|(?:resource|shader) packs?|(?:[a-z ]+ )?files?)(?:, [\d,]+ [a-z ]+)*\.?$/i,
  /^(?:The client files are unchanged|Pack published|First release on this channel|Updated from [\w .·-]+)\.?$/i
];
function gameplay(id,items) {
  const clean=items.map(t=>t.trim()).filter(t=>!bookkeeping.some(pattern=>pattern.test(t)));
  if (clean.some(t=>t!==restored)) return clean;
  return [...clean,...(knownPacks.get(id) ?? [])];
}
function packHistory(key,ptr,day) {
  if (!ptr?.manifest) return [];
  if (ptr.site?.[0]?.id===ptr.manifest) return ptr.site;
  if (key==="channels/nightly") {
    if (ptr.manifest===december.id) return [december,opening];
    if (ptr.manifest===opening.id) return [opening];
  }
  const title=channelName(key)+(validVersion(ptr.versionId)?" · "+ptr.versionId:"");
  const previous=key==="channels/nightly" && ptr.previous===december.id ? [december,opening] : [];
  return [{id:ptr.manifest,title,day,items:["Pack published."]},...previous];
}

export async function packRelease(bucket,key,old,uploaded,next,items,tag) {
  if (!validVersion(next.versionId)) {
    const manifest=await (await bucket.get("manifests/"+next.manifest)).json();
    if (validVersion(manifest.versionId)) next.versionId=manifest.versionId;
  }
  const day=date(new Date());
  const previous=packHistory(key,old,uploaded ? date(uploaded) : day);
  // A dedicated-server-only update can have exactly the same client manifest.
  if (previous.length && old.host) previous[0]={...previous[0],archive:old.host.sha256};
  const saved=previous.find(e=>e.id===next.manifest && e.archive===next.host?.sha256);
  const prior=previous.filter(e=>e!==saved);
  const name=channelName(key);
  const title=validVersion(next.versionId) ? name+" · "+next.versionId : saved?.title ?? name;
  let changes=gameplay(next.manifest,notes(items ?? [])).filter(t=>t!==restored);
  if (saved) {
    const original=gameplay(saved.id,saved.items).filter(t=>t!==restored);
    if (original.length) changes=original;
    if (changes.length) changes.unshift(restored);
  }
  // Promotions reuse the exact published manifest's notes, never a similar title.
  if (!changes.length && !saved && !next.host) {
    for (const other of ["channels/nightly","channels/beta","channels/stable"]) {
      if (other===key) continue;
      const file=await bucket.get(other);
      if (!file) continue;
      const entry=packHistory(other,await file.json(),date(file.uploaded)).find(e=>e.id===next.manifest);
      if (entry) changes=gameplay(entry.id,entry.items).filter(t=>t!==restored);
      if (changes.length) break;
    }
  }
  if (!changes.length) return null;
  if (tag!==undefined && (!validVersion(next.versionId) || tag!=="modpack-v"+next.versionId))
    throw new RangeError("Mismatched modpack tag");
  const current={tag:saved?.tag ?? tag,id:next.manifest,archive:next.host?.sha256,day,title,items:changes};
  return [current,...prior].slice(0,10);
}

async function launcherHistory(bucket,file) {
  const meta=file?.customMetadata;
  if (!meta?.update) return [];
  const [,build,,zip]=meta.update.split(" ");
  if (meta.history) {
    const history=await bucket.get("site/launcher/"+meta.history);
    if (history) return history.json();
  }
  if (zip===legacyZip && build==="103") return legacyLauncher;
  return [{title:"Launcher · Build "+build,items:["Open the launcher to see this build’s release notes."],day:date(file.uploaded)}];
}

// Keep large notes outside R2 custom metadata. Only the ZIP's conditional write makes
// the immutable history visible. Failed uploads cannot overwrite another release.
export async function launcherMetadata(bucket,prior,update,encoded,digest) {
  if (prior?.customMetadata?.update===update && (prior.customMetadata.history || !encoded))
    return prior.customMetadata;
  const build=update.split(" ")[1];
  let tag, title="Launcher · Build "+build;
  let items=["Open the launcher to see this build’s release notes."];
  if (encoded) {
    if (encoded.length>32768) throw new RangeError("Release notes too large");
    let entry;
    try { entry=JSON.parse(new TextDecoder().decode(Uint8Array.from(atob(encoded),c=>c.charCodeAt(0)))); }
    catch { throw new RangeError("Invalid launcher notes"); }
    if (!validVersion(entry?.version) || String(entry.build)!==build)
      throw new RangeError("Launcher version mismatch");
    tag=entry.tag;
    if (tag!==undefined && tag!=="launcher-v"+entry.version+"-b"+build)
      throw new RangeError("Mismatched launcher tag");
    title="Launcher "+entry.version+" · Build "+build;
    items=notes(entry.items);
    if (!items.length) throw new RangeError("Missing notes");
  }
  const previous=prior?.customMetadata?.update===update ? [] : await launcherHistory(bucket,prior);
  const bytes=new TextEncoder().encode(JSON.stringify([{tag,title,items,day:date(new Date())},...previous.slice(0,9)]));
  const history=await digest(bytes);
  await bucket.put("site/launcher/"+history,bytes,{sha256:history,storageClass:"Standard",onlyIf:{etagDoesNotMatch:"*"}});
  return {update,history};
}

async function channelHistory(bucket,channel) {
  const key="channels/"+channel;
  const file=await bucket.get(key);
  if (!file) return [];
  const ptr=await file.json();
  // Older publishers did not store versionId on the channel.
  if (!ptr.site && !ptr.versionId && ![december.id,opening.id].includes(ptr.manifest)) {
    const manifest=await bucket.get("manifests/"+ptr.manifest);
    if (manifest) ptr.versionId=(await manifest.json()).versionId;
  }
  return packHistory(key,ptr,date(file.uploaded));
}
const escapeText = text => text.replaceAll("&","&amp;").replaceAll("<","&lt;").replaceAll(">","&gt;");
const dateLabel=new Intl.DateTimeFormat("en-US",{month:"long",day:"numeric",year:"numeric",timeZone:"UTC"});
// These releases predate tag metadata. Bind pack history to the actual published
// manifest and paired archive, never to a reusable display title alone.
const backfill=new Map([
  [opening.id,"modpack-v0.1.0-alpha.20261227"],
  [december.id,"modpack-v0.1.0-alpha.20261227.2"],
  [joinFix+":519f4b07aedc076eec3d22b4ef39462ac38175c11f829c67c6d8de7ee74e6e6a","modpack-v0.1.0-alpha.20261227.3"],
  ["c48b8a8ca8a704456e1d3b77c1b117dd8ae15710dc3950b751b2b41ce529bb1c"+":a050b04262af34778159f59a859b2a60da4e588d80f61d6d8341713aecda4b08","modpack-v0.1.0-alpha.20261227.4"],
  ["5464d77937f476e1e42ff3e2089dc4ced81eb14403ffdcec7c6aa47414b692b7"+":f388de544ff453a8c63733318a8f5b1317e7cd3eda0abc876052ec6e2bfdfc8c","modpack-v0.1.0-alpha.20261227.5"],
  ["Modpack 0.1.0 · Preview 1","modpack-v0.1.0-preview.1"],
  ["Launcher 1.0.0","launcher-v1.0.0"],
  ["Launcher 1.1.0","launcher-v1.1.0-b101"],
  ["Launcher 1.1.1","launcher-v1.1.1-b102"],
  ["Launcher 1.1.2 · Build 103","launcher-v1.1.2-b103"],
  ["Launcher 1.1.3 · Build 104","launcher-v1.1.3-b104"]
]);
// The published notes predate topic labels. Only apply an outline to its tagged
// list, excluding the optional rollback marker. Short or unknown lists stay flat.
const outlines=new Map([
  ["modpack-v0.1.0-alpha.20261227.8",[
    ["Before you play",1,"Start a fresh world"],
    ["Ritual Cairn",3,"Raise the Ritual Cairn"],
    ["Guides & World Almanac",3,"Open the Ledger with"],
    ["Industry & automation",5,"In Act 7, feed"],
    ["Food & furniture",2,"Find related furniture and"],
    ["Gear & artwork",2,"Look for engravings that"],
    ["Building & fixes",2,"Save your first blueprint"],
    ["Performance",1,"Both profiles share repeated"]
  ]],
  ["modpack-v0.1.0-alpha.20261227.7",[
    ["Rituals & building",3,"Open the Sacrificial Plinth’s"],
    ["Quests, menus & gear",3,"Read clearer rift directions"],
    ["Servers & performance",2,"The server list remembers"],
    ["Maps & guides",2,"Explore the Overworld to"]
  ]],
  ["modpack-v0.1.0-alpha.20261227.6",[
    ["Crafting & rituals",3,"Use the Ledger to"],
    ["Exploration & artwork",2,"Inspect rifts and Hollow"],
    ["Startup & memory",2,"Check your installed version"]
  ]],
  ["modpack-v0.1.0-alpha.20261227.5",[
    ["Progression & crafting",4,"Follow the main path,"],
    ["Settlements & machines",2,"Get to know residents"],
    ["Settings & artwork",2,"Server operators and single-player"]
  ]]
]);

function noteGroups(tag,items) {
  const outline=outlines.get(tag);
  const start=items[0]===restored?1:0;
  if (outline) {
    const groups=start?[["",[restored]]]:[];
    let offset=start;
    for (const [topic,count,lead] of outline) {
      if (!items[offset]?.startsWith(lead)) break;
      groups.push([topic,items.slice(offset,offset+count)]);
      offset+=count;
    }
    if (offset===items.length && groups.length===outline.length+start) return groups;
  }
  // New releases can use a plain-text "Topic — note" in both the launcher and website.
  const groups=[];
  for (const item of items) {
    const match=/^([^—\n]{1,40}) — (\S.*)$/u.exec(item);
    const topic=match?.[1] ?? "";
    if (groups.at(-1)?.[0]!==topic) groups.push([topic,[]]);
    groups.at(-1)[1].push(match?.[2] ?? item);
  }
  return groups;
}

function renderNotes(tag,items) {
  return noteGroups(tag,items).map(([topic,lines])=>{
    const heading=topic?"<h4>"+escapeText(topic)+"</h4>":"";
    const style=topic==="Before you play"?"notice":topic?"topic":"plain";
    const list=lines.map(line=>"<li>"+escapeText(line)+"</li>").join("");
    return `<div class="${style}">${heading}<ul>${list}</ul></div>`;
  }).join("");
}

// A channel can retain a rollback marker or carry a different explicit note for
// the same version. Never replace an operator edit, a partial list or a new tag.
async function reviewed(tag,items) {
  const snapshot=archiveNotes.get(tag);
  if (!snapshot) return items;
  const rollback=items[0]===restored;
  const bytes=new TextEncoder().encode(JSON.stringify(rollback?items.slice(1):items));
  const hash=await crypto.subtle.digest("SHA-256",bytes);
  const hex=Array.from(new Uint8Array(hash),n=>n.toString(16).padStart(2,"0")).join("");
  if (hex!==snapshot.original) return items;
  return rollback?[restored,...snapshot.items]:snapshot.items;
}

async function render({id,archive,title,day,items,tag}) {
  if (id) items=gameplay(id,items);
  const kind=title.startsWith("Launcher")?"launcher":"pack";
  tag ??= backfill.get(id ? id+(archive?":"+archive:"") : title);
  items=await reviewed(tag,items);
  const name=escapeText(title);
  const heading=typeof tag==="string" && /^(modpack|launcher)-v[0-9][a-zA-Z0-9.-]*$/.test(tag)
    ? `<a class="build-tag" href="https://github.com/cybersicilian/exilecraft/tree/${tag}" title="Git tag ${tag}">${name}<svg aria-hidden="true" viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 3h9l9 9-9 9-9-9Z"/><circle cx="8" cy="8" r="1"/></svg><span class="sr"> · Git tag ${tag}</span></a>` : name;
  return `<article class="${kind}"><div class="release">
    <h3>${heading}</h3><time datetime="${day}">${dateLabel.format(new Date(day))}</time>
    </div>${renderNotes(tag,items)}</article>`;
}
export async function releaseSections(bucket,key,includeLog=true) {
  const results=await Promise.allSettled([
    channelHistory(bucket,"nightly"),bucket.head(key).then(file=>launcherHistory(bucket,file)),
    channelHistory(bucket,"beta"),channelHistory(bucket,"stable")
  ]);
  const lists=results.flatMap(r=>r.status==="fulfilled" && r.value.length ? [r.value] : []);
  const latest=lists.map(entries=>entries[0]);
  const summary=latest.map(entry=>"<span>"+escapeText(entry.title)+"</span>").join("");
  if (!includeLog) return {summary,log:""};
  const older=lists.flatMap(entries=>entries.slice(1)).sort((a,b)=>b.day.localeCompare(a.day));
  const unavailable=results.some(r=>r.status==="rejected") || !latest.length;
  const articles=await Promise.all([...latest,...older].map(render));
  return {
    summary,
    log:articles.slice(0,latest.length).join("")+(unavailable?"<small>Some release details are temporarily unavailable.</small>":"")+
      (older.length?"<details><summary>Earlier releases</summary>"+articles.slice(latest.length).join("")+"</details>":"")
  };
}
