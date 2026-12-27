// The active channel or signed ZIP selects its own history. Staging files is invisible.
const legacyDay = "2026-12-27";
const opening = {id:"3791a699670c87b3c31f7e9068910c8d0f6b61ee410a70e17a31cc57bd91fc32",
  title:"Nightly · 0.1.0-alpha.20261227", day:legacyDay,
  items:["The client and server now use the same Nightly build."]};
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

export async function packRelease(bucket,key,old,uploaded,next,items) {
  // Older publishers can still switch a channel without passing either field.
  if (!validVersion(next.versionId) || !items?.length) {
    const manifest=await (await bucket.get("manifests/"+next.manifest)).json();
    if (validVersion(manifest.versionId)) next.versionId=manifest.versionId;
    if (!items?.length && manifest.files && manifest.overrides) {
      const count=manifest.files.length+manifest.overrides.length;
      const from=old.manifest && validVersion(old.versionId) ? "Updated from "+old.versionId+". " : "";
      items=[from+"This release contains "+count.toLocaleString("en-US")+" pack files."];
    }
  }
  const day=date(new Date());
  const previous=packHistory(key,old,uploaded ? date(uploaded) : day);
  const saved=previous.find(e=>e.id===next.manifest);
  const prior=previous.filter(e=>e.id!==next.manifest);
  const name=channelName(key);
  const title=validVersion(next.versionId) ? name+" · "+next.versionId : saved?.title ?? name;
  const changes=notes(items ?? []);
  const current={id:next.manifest,day,title,items:changes.length ? changes :
    [previous.length ? "Updated from "+previous[0].title+"." : "First release on this channel."]};
  if (saved && old.manifest!==next.manifest) {
    current.items=["Restored this release.",...saved.items.filter(t=>t!=="Restored this release.")];
  }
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
  let title="Launcher · Build "+build;
  let items=["Open the launcher to see this build’s release notes."];
  if (encoded) {
    if (encoded.length>32768) throw new RangeError("Release notes too large");
    let entry;
    try { entry=JSON.parse(new TextDecoder().decode(Uint8Array.from(atob(encoded),c=>c.charCodeAt(0)))); }
    catch { throw new RangeError("Invalid launcher notes"); }
    if (!validVersion(entry?.version) || String(entry.build)!==build)
      throw new RangeError("Launcher version mismatch");
    title="Launcher "+entry.version+" · Build "+build;
    items=notes(entry.items);
    if (!items.length) throw new RangeError("Missing notes");
  }
  const previous=prior?.customMetadata?.update===update ? [] : await launcherHistory(bucket,prior);
  const bytes=new TextEncoder().encode(JSON.stringify([{title,items,day:date(new Date())},...previous.slice(0,9)]));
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
// The .3 publisher supplied only a file count. Describe the change for that exact
// archive (#3708) without editing stored history or overriding new release notes.
const splitPackets="e46986dbba294f501465b60e4cbef11bbeb79147bd5f64252b14b5b889edb06c";
function render({id,title,day,items}) {
  if (id===splitPackets) items=items.map(item=>item==="This release contains 14,047 pack files."
    ? "When you join a server, Exilecraft splits large messages into smaller packets to stay within Minecraft’s size limit."
    : item);
  const kind=title.startsWith("Launcher")?"launcher":"pack";
  return `<article class="${kind}"><time datetime="${day}">${dateLabel.format(new Date(day))}</time>
    <h3>${escapeText(title)}</h3><ul>${items.map(t=>"<li>"+escapeText(t)+"</li>").join("")}</ul></article>`;
}
export async function releaseSections(bucket,key) {
  const results=await Promise.allSettled([
    channelHistory(bucket,"nightly"),bucket.head(key).then(file=>launcherHistory(bucket,file)),
    channelHistory(bucket,"beta"),channelHistory(bucket,"stable")
  ]);
  const lists=results.flatMap(r=>r.status==="fulfilled" && r.value.length ? [r.value] : []);
  const latest=lists.map(entries=>entries[0]);
  const older=lists.flatMap(entries=>entries.slice(1)).sort((a,b)=>b.day.localeCompare(a.day));
  const unavailable=results.some(r=>r.status==="rejected") || !latest.length;
  return {
    summary:latest.map(entry=>"<span>"+escapeText(entry.title)+"</span>").join(""),
    log:latest.map(render).join("")+(unavailable?"<small>Some release details are temporarily unavailable.</small>":"")+
      (older.length?"<details><summary>Earlier releases</summary>"+older.map(render).join("")+"</details>":"")
  };
}
