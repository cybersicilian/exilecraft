"""The Artefact items (#2509), written by `artefacts.py --emit` and checked by its --check.

Each Artefact is a Tinkers tool of its form, `exile_tinkers:<id>`, registered by Exile Tinkers' `artefact/ArtefactItems`
from the table this writes (`artefact/ArtefactTable.java`). Per Artefact it writes, each copied from the form:

- `tinkering/tool_definitions/<id>.json`: the form's definition as the pack loads it (Exile Tinkers' override of a
  Tinkers form first, then Exile Tinkers' own form, then Neo Tinkers' jar), so its parts match its prefab plan.
- `models/item/<id>.json`: the Artefact's own 16 px sprite (`textures/item/artefact/<id>.png`, #2511, fitted from
  ChatGPT drafts by `tools/textures/item_drafts.py`) held like a tool; the form's item model, drawn with the form's part
  textures, where no sprite exists yet.
- `weapon_attributes/<id>.json`: the form's Better Combat swing, where the form has one.
- Tags: `exile_tinkers:artefacts/<form>` lists the form's Artefacts and `exile_tinkers:artefacts` all of them; every
  item tag the form's own item is listed in (Tinkers' modifiable tags, weapon classes, tool tags) gains
  `#exile_tinkers:artefacts/<form>`, so an Artefact takes the modifiers, skills and tool uses its form does. Commodity
  tags are left out: an Artefact is never a trade good.

An Artefact with a born trait (#2585, artefacts.json "born") has that modifier added to its definition's traits, after
the form's own, so it is on the item from the start; its verb is Exile Tinkers' `artefact/verb`.
"""
import glob
import json
import os
import zipfile

from resource_entries import entry_id, merge_entries

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
MOD = os.path.join(ROOT, "mods/exile-tinkers")
RES = os.path.join(MOD, "src/main/resources")
NS = "exile_tinkers"
DEFS = os.path.join(RES, "data", NS, "tinkering/tool_definitions")
TC_DEFS = os.path.join(RES, "data/tconstruct/tinkering/tool_definitions")   # our overrides of Tinkers' forms
MODELS = os.path.join(RES, "assets", NS, "models/item")
TC_MODELS = os.path.join(RES, "assets/tconstruct/models/item")
ATTRS = os.path.join(RES, "data", NS, "weapon_attributes")
FORM_ATTRS = (os.path.join(ROOT, "datapacks/exile-progression/data/tconstruct/weapon_attributes"), ATTRS)
TAG_DIR = os.path.join(RES, "data", NS, "tags/item")
JAVA = os.path.join(MOD, "src/main/java/com/cybersicilian/exile_tinkers/artefact/ArtefactTable.java")
TINKERS_FORMS = {"sword", "dagger", "hand_axe", "broad_axe", "cleaver", "scythe", "sledge_hammer", "longbow",
                 "crossbow"}
FORM_PREFIX = f"#{NS}:artefacts/"
SKIP_TAGS = ("exile_commons:commodities/", f"{NS}:artefacts")   # never a trade good; never our own tags
TAG_ROOTS = [*sorted(glob.glob(os.path.join(ROOT, "mods/*/src/main/resources/data"))),
             *sorted(glob.glob(os.path.join(ROOT, "datapacks/*/data")))]


def dump(obj):
    return json.dumps(obj, indent=2) + "\n"


def _jar():
    """Neo Tinkers' jar as Gradle cached it for Exile Tinkers (gradle.properties' neotinkers_file), else the pack's
    copy in pack-run/server/mods when its packwiz entry names the same file id (#2586: a cleared Gradle cache would
    otherwise drop the jar's tags from the merged tag files), or None."""
    with open(os.path.join(MOD, "gradle.properties")) as f:
        file_id = next((ln.split("=", 1)[1].strip() for ln in f if ln.startswith("neotinkers_file=")), "*")
    hits = sorted(glob.glob(os.path.expanduser(
        f"~/.gradle/caches/modules-2/files-2.1/curse.maven/neotinkers-1809650/{file_id}/*/*.jar")))
    if hits:
        return zipfile.ZipFile(hits[0])
    entry = os.path.join(ROOT, "pack/mods/neotinkers.pw.toml")
    if os.path.exists(entry):
        with open(entry) as f:
            meta = dict(ln.split(" = ", 1) for ln in f.read().splitlines() if " = " in ln)
        name = meta.get("filename", "").strip('"')
        jar = os.path.join(ROOT, "pack-run/server/mods", name)
        if name and meta.get("file-id", "").strip() == file_id and os.path.exists(jar):
            return zipfile.ZipFile(jar)
    return None


JAR = _jar()


def _read(path):
    if os.path.exists(path):
        with open(path) as f:
            return json.load(f)
    return None


def _jar_json(name):
    if JAR is None or name not in JAR.namelist():
        return None
    return json.loads(JAR.read(name))


def form_item(form):
    return ("tconstruct:" if form in TINKERS_FORMS else f"{NS}:") + form


def form_definition(form):
    """The form's tool definition as the pack loads it, or None when only the (missing) jar has it."""
    if form in TINKERS_FORMS:
        return _read(os.path.join(TC_DEFS, form + ".json")) or _jar_json(
            f"data/tconstruct/tinkering/tool_definitions/{form}.json")
    return _read(os.path.join(DEFS, form + ".json"))


def form_model(form):
    if form in TINKERS_FORMS:
        return _read(os.path.join(TC_MODELS, form + ".json")) or _jar_json(f"assets/tconstruct/models/item/{form}.json")
    return _read(os.path.join(MODELS, form + ".json"))


def form_swing(form):
    ns_dir = FORM_ATTRS[0] if form in TINKERS_FORMS else FORM_ATTRS[1]
    return _read(os.path.join(ns_dir, form + ".json"))


def _tag_files():
    """Every item tag file the pack loads, as (tag id, values), from our mods, our datapacks and Neo Tinkers."""
    for root in TAG_ROOTS:
        for f in glob.glob(os.path.join(root, "*/tags/item/**/*.json"), recursive=True):
            rel = os.path.relpath(f, root)
            ns, path = rel.split(os.sep, 1)
            try:
                values = (_read(f) or {}).get("values", [])
            except json.JSONDecodeError:
                continue
            yield f"{ns}:{path.split('tags/item/', 1)[1][:-5].replace(os.sep, '/')}", values
    if JAR is not None:
        for name in JAR.namelist():
            parts = name.split("/")
            if len(parts) > 4 and parts[0] == "data" and parts[2:4] == ["tags", "item"] and name.endswith(".json"):
                yield f"{parts[1]}:{'/'.join(parts[4:])[:-5]}", json.loads(JAR.read(name)).get("values", [])


def item_tags():
    """Share one pass over the pack's item tags between form inheritance and prefab matching."""
    tags = {}
    for tag, values in _tag_files():
        tags.setdefault(tag, set()).update(entry_id(v) for v in values)
    return tags


def form_tags(forms, tags=None):
    """{tag id: sorted forms}: the item tags whose own files list a form's item."""
    items = {form_item(f): f for f in forms}
    out = {}
    for tag, values in (item_tags() if tags is None else tags).items():
        if tag.startswith(SKIP_TAGS):
            continue
        inherited = sorted(items[vid] for vid in values if vid in items)
        # A tag losing its last form still needs its obsolete refs removed. Only a complete
        # input (including Neo Tinkers) can prove a form absent.
        if inherited or (JAR is not None and any(v.startswith(FORM_PREFIX) for v in values)
                         and os.path.isfile(tag_path(tag))):
            out[tag] = inherited
    return dict(sorted(out.items()))


def ref(form):
    return {"id": FORM_PREFIX + form, "required": False}


def merged_tag(path, forms):
    """Reconcile just the optional form references. Other projects also contribute to these tags."""
    return merge_entries(path, "values", FORM_PREFIX, [ref(f) for f in forms])


def tag_path(tag):
    ns, path = tag.split(":", 1)
    return os.path.join(RES, "data", ns, "tags/item", path + ".json")


def java(es):
    rows = ",\n".join(f'            new ArtefactItems.Entry("{e["id"]}", "{e["form"]}")' for e in es)
    return f"""package com.cybersicilian.exile_tinkers.artefact;

import java.util.List;

/**
 * Every Artefact's id and Tinkers form, in catalogue order. Generated by {{@code tools/progression/artefacts.py --emit}}
 * from {{@code docs/progression/artefacts.json}} (#2509); edit that, not this.
 */
final class ArtefactTable {{
    private ArtefactTable() {{}}

    static final List<ArtefactItems.Entry> ENTRIES = List.of(
{rows});
}}
"""


def with_trait(definition, modifier):
    """A copy of {@code definition} with {@code modifier} (level 1) at the end of its traits."""
    d = json.loads(json.dumps(definition))
    trait = {"level": 1, "name": f"{NS}:{modifier}"}
    mods = d.setdefault("modules", [])
    module = next((m for m in mods if m.get("type") == "tconstruct:traits"), None)
    if module is None:
        mods.append({"type": "tconstruct:traits", "traits": [trait]})
    elif trait["name"] not in [t.get("name") for t in module.setdefault("traits", [])]:
        module["traits"].append(trait)
    return d


def sprite_model(aid):
    """The Artefact's own sprite held like a tool (#2511), or None while it has none."""
    if not os.path.exists(os.path.join(RES, "assets", NS, "textures/item/artefact", aid + ".png")):
        return None
    return {"parent": "minecraft:item/handheld", "textures": {"layer0": f"{NS}:item/artefact/{aid}"}}


def files(es, born=None, tags=None):
    """Every file this writes, as {path: text}, and errors for forms it can't copy. `born` is {id: (modifier, ...)}."""
    out, errs = {}, []
    born = born or {}
    forms = sorted({e["form"] for e in es})
    for e in es:
        aid, form = e["id"], e["form"]
        for kind, data, path in (("tool definition", form_definition(form), os.path.join(DEFS, aid + ".json")),
                                 ("item model", sprite_model(aid) or form_model(form), os.path.join(MODELS, aid + ".json"))):
            if data is None and os.path.exists(path):
                with open(path) as f:   # Neo Tinkers' jar isn't cached here: keep what was emitted before
                    out[path] = f.read()
            elif data is None:
                errs.append(f"{aid}: no {kind} for form {form} (is Neo Tinkers' jar in the Gradle cache?)")
            else:
                if kind == "tool definition" and aid in born:
                    data = with_trait(data, born[aid][0])
                out[path] = dump(data)
        swing = form_swing(form)
        if swing is not None:
            out[os.path.join(ATTRS, aid + ".json")] = dump(swing)
    for form in forms:
        out[os.path.join(TAG_DIR, "artefacts", form + ".json")] = dump(   # and the form's boss spoils (#3594), so they
            {"values": [f"{NS}:{e['id']}" for e in es if e["form"] == form]   # take every tag the form's Artefacts do
                       + [{"id": f"#{NS}:spoils/{form}", "required": False}]})
    out[os.path.join(TAG_DIR, "artefacts.json")] = dump({"values": [f"#{NS}:artefacts/{f}" for f in forms]})
    for tag, fs in form_tags(forms, tags).items():
        out[tag_path(tag)] = merged_tag(tag_path(tag), fs)
    out[JAVA] = java(es)
    return out, errs


def owned_stray(written):
    """Form tags under `artefacts/` this no longer writes."""
    d = os.path.join(TAG_DIR, "artefacts")
    if not os.path.isdir(d):
        return []
    return [os.path.join(d, f) for f in os.listdir(d) if f.endswith(".json") and os.path.join(d, f) not in written]


SPOIL_JAVA = os.path.join(MOD, "src/main/java/com/cybersicilian/exile_tinkers/spoils/SpoilTable.java")


def spoil_java(es):
    rows = ",\n".join(f'            new ArtefactItems.Entry("{e["id"]}", "{e["form"]}")' for e in es)
    return f"""package com.cybersicilian.exile_tinkers.spoils;

import com.cybersicilian.exile_tinkers.artefact.ArtefactItems;
import java.util.List;

/**
 * Every boss spoil arm's id and Tinkers form, in catalogue order. Generated by
 * {{@code tools/progression/boss_spoils.py --emit}} from {{@code docs/progression/boss_spoils.json}} (#3594); edit that.
 */
final class SpoilTable {{
    private SpoilTable() {{}}

    static final List<ArtefactItems.Entry> ENTRIES = List.of(
{rows});
}}
"""


def spoil_files(es, born=None):
    """The boss spoils' arms (#3594), made as the Artefacts are: {path: text} and errors. Each is a tool of its form;
    `exile_tinkers:spoils/<form>` lists them and rides inside `exile_tinkers:artefacts/<form>` for the form's tags."""
    out, errs = {}, []
    born = born or {}
    for e in es:
        aid, form = e["id"], e["form"]
        sprite = os.path.join(RES, "assets", NS, "textures/item/spoil", aid + ".png")
        model = ({"parent": "minecraft:item/handheld", "textures": {"layer0": f"{NS}:item/spoil/{aid}"}}
                 if os.path.exists(sprite) else form_model(form))
        for kind, data, path in (("tool definition", form_definition(form), os.path.join(DEFS, aid + ".json")),
                                 ("item model", model, os.path.join(MODELS, aid + ".json"))):
            if data is None and os.path.exists(path):
                with open(path) as f:
                    out[path] = f.read()
            elif data is None:
                errs.append(f"{aid}: no {kind} for form {form} (is Neo Tinkers' jar in the Gradle cache?)")
            else:
                if kind == "tool definition" and aid in born:
                    data = with_trait(data, born[aid])
                out[path] = dump(data)
        swing = form_swing(form)
        if swing is not None:
            out[os.path.join(ATTRS, aid + ".json")] = dump(swing)
    for form in sorted({e["form"] for e in es}):
        if not os.path.exists(os.path.join(TAG_DIR, "artefacts", form + ".json")):
            errs.append(f"form {form}: no Artefact has it, so its spoils get no tags")
        out[os.path.join(TAG_DIR, "spoils", form + ".json")] = dump(
            {"values": [f"{NS}:{e['id']}" for e in es if e["form"] == form]})
    out[os.path.join(TAG_DIR, "spoils.json")] = dump(
        {"values": [f"#{NS}:spoils/{f}" for f in sorted({e["form"] for e in es})]})
    out[SPOIL_JAVA] = spoil_java(es)
    return out, errs
