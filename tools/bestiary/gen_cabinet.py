#!/usr/bin/env python3
"""Generate the Herbarium and the Lapidary: every plant's and mineral's page and its words.

  flora.csv            ids,name,kind,taxon,found   (a page per taxon; genera.csv gives the lineage)
  minerals.csv         id,kind,name,formula,class,family,hardness,act,ids,found   (a gem's blanks come from gems.json)
  cabinet.csv          id,habits,account           (how it grows or forms; its account. id: a taxon or a mineral's id)
  cabinet_notes.csv    of,part,term,note           (of: an id, or a genus, family, class or kind; part: one of PARTS)
  docs/progression/gems.json   what each gem does and how it is grown
  docs/progression/ledger      an item the pack cuts, hides or merges away is not on a page

Writes Exile Core's data/exile_core/exile/cabinet/{herbarium,lapidary}.json (Specimen reads them) and
assets/exile_cabinet/lang/en_us.json: exile_cabinet.{name,found,habits,account,use,grown}.<path> and the notes
resolved for each page, exile_cabinet.note.<path>.<part>, the closest rank's first. Usage:

  python3 tools/bestiary/gen_cabinet.py            write them
  python3 tools/bestiary/gen_cabinet.py --check    exit 1 if one is stale, a page lacks words or notes, or a text
                                                   speaks of drops
"""
import csv
import fnmatch
import json
import re
import sys
from collections import defaultdict
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
CORE = ROOT / "mods/exile-core/src/main/resources"
DATA = CORE / "data/exile_core/exile/cabinet"
LANG = CORE / "assets/exile_cabinet/lang/en_us.json"

CUT = {"cut", "hide", "merge", "remove"}
PLANTS = "tree shrub flower crop wild fungus water".split()      # Specimen.Kind, book HERBARIUM
MINERALS = "gem ore mineral rock".split()                        # book LAPIDARY
PARTS = ("crown leaf bud flower fruit seed bark stem thorn root cap gill frond "       # SpecimenNotes.Part
         "top face edge vein heart grain base").split()
NOTES = 3
MOST = 4
DROPS = re.compile(r"\b(drops?|dropped|loot\w*|yields?)\b", re.I)
CLASSES = {"native": "Native elements", "oxide": "Oxides", "silicate": "Silicates", "sulfide": "Sulfides", "carbonate": "Carbonates",
           "phosphate": "Phosphates", "sulfate": "Sulfates", "halide": "Halides", "borate": "Borates", "nitrate": "Nitrates",
           "organic": "Organics", "mineraloid": "Mineraloids", "igneous": "Igneous rocks", "sedimentary": "Sedimentary rocks",
           "metamorphic": "Metamorphic rocks", "otherworldly": "Otherworldly"}


# A page says where a plant grows, not whose plant it is.
MODS = {"Terralith", "Quark", "Garnished", "Ars Nouveau", "Botania", "Oritech", "Create Cafe", "Create Stats", "Autumnity", "Expanded Delight",
        "Fruits Delight", "Kaleidoscope Cookery", "Ube's Delight", "Miner's Delight", "Cosmonautics", "Blooming Nature", "Let's Do Meadow",
        "Alpine Whispers", "Cultural Delights", "Hexalia", "Alex's Caves", "Goety", "HerbalBrews", "Farmer's Spell", "Deeper and Darker",
        "Candlelight", "Rustic Delight", "Vinery", "Brewery", "Fish of Thieves", "Mystical Agriculture", "Farm and Charm", "Goety's Delight",
        "Species", "Spawn", "HarvestCraft 2", "Wok and Bowl", "Trail and Tales Delight", "Create", "Twilight Forest"}


def place(text):
    def keep(m):
        told = [p.strip() for p in m[1].split(";") if p.strip() not in MODS and not re.match(r"Act \d|Quark|Heartstone|the .* specimen", p.strip())]
        return f" ({'; '.join(told)})" if told else ""
    return re.sub(r"\s*\(([^)]*)\)", keep, text)


def rows(path):
    with open(path, newline="") as f:
        return list(csv.DictReader(f))


def verdicts():
    """Whether the pack keeps an item: its ledger row, else the longest pattern that names it."""
    exact, globs = {}, defaultdict(list)
    for path in sorted((ROOT / "docs/progression/ledger").glob("*.csv")):
        for r in rows(path):
            if "*" in r["item"]:
                globs[r["item"].split(":")[0]].append((r["item"], r["change"]))
            else:
                exact[r["item"]] = r["change"]
    for each in globs.values():
        each.sort(key=lambda g: -len(g[0]))

    def kept(item):
        change = exact.get(item) or next((c for g, c in globs[item.split(":")[0]] if fnmatch.fnmatchcase(item, g)), "keep")
        return change not in CUT
    return kept


def slug(text):
    return re.sub(r"[^a-z0-9]+", "_", text.lower()).strip("_")


def formula(text):
    """Subscripts, and a charge raised: Al2O3 (Fe3+) is Al₂O₃ (Fe³⁺)."""
    text = re.sub(r"(\d)\+", lambda m: "⁰¹²³⁴⁵⁶⁷⁸⁹"[int(m[1])] + "⁺", text)
    return re.sub(r"(?<=[A-Za-z)\]])(\d+)", lambda m: "".join("₀₁₂₃₄₅₆₇₈₉"[int(d)] for d in m[1]), text)


def number(text):
    return float(text) if "." in text else int(text or 0)


def sentence(name):
    """A page's name in sentence case: Fire Opal is listed as Fire opal."""
    first, *rest = name.split()
    return " ".join([first] + [w.lower() for w in rest])


def plants(kept):
    genera = {r["genus"]: [r["kingdom"], r["class"], r["order"], r["family"]] for r in rows(HERE / "genera.csv")}
    out = {}
    for r in rows(HERE / "flora.csv"):
        ids = list(dict.fromkeys(i for i in r["ids"].split() if kept(i)))
        if not ids:
            continue
        page = out.get(r["taxon"])
        if page:    # one plant, named and listed by two mods
            page["items"] += [i for i in ids if i not in page["items"]]
            continue
        genus = r["taxon"].split()[0]
        out[r["taxon"]] = {"id": "exile_herbarium:" + slug(r["taxon"]), "of": r["taxon"], "kind": r["kind"], "name": sentence(r["name"]),
                           "latin": r["taxon"], "lineage": genera[genus] + [genus, r["taxon"]], "hardness": 0, "act": 0, "items": ids,
                           "gem": "", "found": place(r["found"])}
    return list(out.values())


def minerals(kept):
    gems = {g["id"]: g for g in json.loads((ROOT / "docs/progression/gems.json").read_text())["gems"]}
    out = []
    for r in rows(HERE / "minerals.csv"):
        g = gems.get(r["id"], {}) if r["kind"] == "gem" else {}
        name, family = sentence(r["name"] or g["name"]), r["family"] or g["family"]
        family = "Other" if family == "single" else family.replace("_", " ").capitalize()
        page = {"id": "exile_lapidary:" + r["id"], "of": r["id"], "kind": r["kind"], "name": name,
                "latin": formula(r["formula"] or g["formula"]),
                "lineage": ["Lapideum", CLASSES[r["class"]]] + ([family] if family.lower() != name.lower() else []) + [name],
                "hardness": number(r["hardness"]), "act": int(r["act"] or g["act"]), "items": [i for i in r["ids"].split() if kept(i)],
                "gem": g.get("gem", ""), "found": place(r["found"] or g["home"])}
        if g:
            page["use"] = f"{g['verb']}: {g['does']}."
            grown = g.get("grown") or {}
            if grown.get("how"):
                page["grown"] = grown["how"][0].upper() + grown["how"][1:].rstrip(".") + "."
        if page["items"] or page["gem"]:
            out.append(page)
    return out


def ranks(page):
    """What a page's notes may be filed under: itself, then the ranks over it, its kind, its book."""
    own = page["lineage"][:-1][::-1]
    return [page["of"], " ".join(page["of"].split()[:2])] + own + [page["kind"]]


def coverage(books, kept):
    """Check independent sources too: a missing row cannot make its own generated files stale."""
    wrong, owners, cuts = [], {}, {}
    for pages in books.values():
        for p in pages:
            for item in p["items"]:
                if item in owners:
                    wrong.append(f"{item} belongs to both {owners[item]} and {p['id']}")
                owners[item] = p["id"]
            if p["gem"]:
                cuts[p["gem"]] = p["of"]
    for gem in json.loads((ROOT / "docs/progression/gems.json").read_text())["gems"]:
        if cuts.get(gem["gem"]) != gem["id"]:
            wrong.append(f"no Lapidary page for cut gem {gem['id']}")
        for rough in gem["rough"]:
            if kept(rough) and not owners.get(rough, "").startswith("exile_lapidary:"):
                wrong.append(f"no Lapidary page for rough {rough}")
    for path in sorted((ROOT / "docs/progression/ledger").glob("*.csv")):
        for r in rows(path):
            item = r["item"]
            if not re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_/.-]+", item) or not kept(item):
                continue
            if r["kind"] not in {"item", "block"}:
                continue
            if item.endswith("_ore"):
                book = "lapidary"
            elif item.endswith("_seeds") or "herbarium row" in (r.get("notes") or "").lower():
                book = "herbarium"
            else:
                continue
            if not owners.get(item, "").startswith(f"exile_{book}:"):
                wrong.append(f"{item} ({path.name}) has no {book} page")
    return wrong


def main():
    kept = verdicts()
    books = {"herbarium": plants(kept), "lapidary": minerals(kept)}
    words = {r["id"]: r for r in rows(HERE / "cabinet.csv")} if (HERE / "cabinet.csv").exists() else {}
    notes = {(r["of"], r["part"]): f"{r['term']}: {r['note']}" for r in rows(HERE / "cabinet_notes.csv")} if (HERE / "cabinet_notes.csv").exists() else {}
    lang, wrong, used = {}, coverage(books, kept), set()
    seen = {}
    for name, pages in books.items():
        for p in pages:
            path = p["id"].split(":")[1]
            if path in seen:
                wrong.append(f"two pages named {path}")
            seen[path] = p
            if p["kind"] not in (PLANTS if name == "herbarium" else MINERALS):
                wrong.append(f"{p['id']}: no such kind: {p['kind']}")
            for key in ("name", "found", "use", "grown"):
                if p.get(key):
                    lang[f"exile_cabinet.{key}.{path}"] = p[key]
            w = words.get(p["of"], {})
            used.add(p["of"])
            for key in ("habits", "account"):
                if w.get(key):
                    lang[f"exile_cabinet.{key}.{path}"] = w[key]
                else:
                    wrong.append(f"no {key}: {p['of']}")
            mine = {}
            for of in ranks(p):
                for part in PARTS:
                    if (of, part) in notes and len(mine) < MOST:
                        mine.setdefault(part, notes[of, part])
            if len(mine) < NOTES:
                wrong.append(f"{len(mine)} of {NOTES} notes: {p['of']}")
            for part, note in mine.items():
                lang[f"exile_cabinet.note.{path}.{part}"] = note
    for of, part in notes:
        if part not in PARTS:
            wrong.append(f"no such part: {of}, {part}")
    wrong += [f"speaks of drops: {k}: {v}" for k, v in lang.items() if DROPS.search(v) and ".use." not in k]
    wrong += [f"no page for: {i}" for i in sorted(set(words) - used)]
    files = {LANG: json.dumps(dict(sorted(lang.items())), indent=1, ensure_ascii=False) + "\n"}
    for name, pages in books.items():
        listed = [{k: p[k] for k in ("id", "kind", "latin", "act", "lineage", "hardness", "items", "gem") if p[k]} for p in pages]
        body = ",\n".join("  " + json.dumps(p, ensure_ascii=False) for p in listed)
        files[DATA / f"{name}.json"] = ('{"_about": "Generated by tools/bestiary/gen_cabinet.py; do not edit.",\n "specimens": [\n' + body + "\n ]}\n")
    for line in wrong:
        print(line)
    if "--check" in sys.argv:
        stale = [p for p, text in files.items() if not p.exists() or p.read_text() != text]
        for p in stale:
            print("stale:", p.relative_to(ROOT))
        return 1 if stale or wrong else 0
    for p, text in files.items():
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(text)
    print(f"{len(books['herbarium'])} plants, {len(books['lapidary'])} minerals, {len(lang)} lines")
    return 1 if wrong else 0


if __name__ == "__main__":
    sys.exit(main())
