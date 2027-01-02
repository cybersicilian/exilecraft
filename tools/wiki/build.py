#!/usr/bin/env python3
"""Build the Starfall Wiki: a Terraria-wiki-style site generated from the pack's own data.

Reads, from this repository:
  * every mod under mods/ and data pack under datapacks/ (lang, item/block models, textures,
    recipes, tags, loot tables, Exile Core and Exile Frontier data),
  * the design document's Markdown export (tools/encyclopedia/src, shared with the Compendium),
  * the progression ledger (tools/wiki/ledger/*.csv|*.json), when it exists,
  * the pack manifest (pack/mods/*.pw.toml),
and writes dist/index.html (the site shell), dist/data/wiki.json (pages and recipes) and
dist/data/sprites.json (textures as data URIs) and dist/data/models.json (rendered 3D model icons).

    python3 tools/wiki/build.py                  # build
    python3 tools/wiki/build.py --check          # build and print a report, write nothing
    python3 tools/wiki/build.py --inline         # one self-contained HTML file (for local viewing)
    python3 tools/wiki/build.py --vanilla PATH   # a Minecraft client jar or extracted assets dir, for vanilla sprites
    python3 tools/wiki/build.py --jars DIR       # the pack's mod jars (fetch_jars.py), for third-party sprites

No third-party packages. See README.md.
"""
from __future__ import annotations

import argparse, io
import base64
import csv
import datetime as dt
from fnmatch import fnmatchcase
import html
import json
import re
import subprocess
import sys
import zlib

sys.path.insert(0, str(__import__('pathlib').Path(__file__).resolve().parent))
import brew_art  # noqa: E402
import collection_art  # noqa: E402
import inventory_art  # noqa: E402
import special_models  # noqa: E402
from resident_art import Residents  # noqa: E402
from item_links import OBJECTS  # noqa: E402
from recipe_parts import map_text  # noqa: E402
import wiki_symbols as symbols  # noqa: E402
from player_text import gameplay_text, lookup_label, player_line, player_title  # noqa: E402
import models as M  # noqa: E402
import elements as E  # noqa: E402
import makeup as MK  # noqa: E402
import item_chemistry as IC  # noqa: E402
import jardata as JD  # noqa: E402
import recipe_inputs as RI  # noqa: E402
import recipe_materials as RM  # noqa: E402
sys.path.insert(0, str(__import__('pathlib').Path(__file__).resolve().parents[1] / 'encyclopedia'))
import player as PLAYER  # noqa: E402  (the Compendium's player pass over the design document, #839)
# world imports progression's build.py by name. Keep it ahead of the encyclopedia's build.py.
sys.path.insert(0, str(__import__('pathlib').Path(__file__).resolve().parents[1] / 'progression'))
import recipe_rules  # noqa: E402  (removals Exile Core applies from rule files)
from acts import acts as declared_acts  # noqa: E402  (the Acts table: names and Ages)
import zipfile
from collections import Counter, defaultdict
from dataclasses import dataclass
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent

CONF = json.loads((HERE / "wiki.json").read_text())
OBJECT_ART = json.loads((HERE / "object_art.json").read_text(encoding="utf-8"))
EGG_ART = json.loads((HERE / "egg_art.json").read_text(encoding="utf-8"))
CONF["looks"].update(OBJECT_ART["looks"])
# Keep the few named particles and HUD symbols used by entities with no
# inventory sprite. The rest of the GUI and particle atlases stay out.
EXTRA_TEXTURES = {entry.get("texture") for group in OBJECT_ART.values() for entry in group.values()}
EXTRA_TEXTURES.add(special_models.PHANTOM)
MODS = CONF["mods"]

TYPE_LABEL = {
    "item": "Items", "block": "Blocks", "mob": "Mobs", "boss": "Bosses", "biome": "Biomes",
    "npc": "Town folk", "potion": "Potions", "food": "Food", "skill": "Skills", "perk": "Perks",
    "feat": "Feats", "background": "Backgrounds", "material": "Materials", "species": "Flora and fauna",
    "ingredient": "Alchemy ingredients", "station": "Crafting stations", "vehicle": "Vehicles",
    "room": "Rooms", "act": "Acts", "mod": "Mods", "chest": "Loot chests", "guide": "Guides",
    "set": "Sets", "structure": "Structures", "mechanic": "Mechanics",
}
ACT_NAMES: dict[int, str] = {}
ACT_AGES: dict[int, str] = {a.act: a.age for a in declared_acts()}  # docs/progression/README.md § Acts


# ---------------------------------------------------------------- helpers

def jload(p: Path):
    try:
        return json.loads(p.read_text(encoding="utf-8"))
    except Exception as e:  # malformed data should not stop the build
        WARN.append(f"unreadable JSON {p.relative_to(ROOT)}: {e}")
        return None


WARN: list[str] = []


def ns_of(rid: str) -> str:
    return rid.split(":", 1)[0] if ":" in rid else "minecraft"


def path_of(rid: str) -> str:
    return rid.split(":", 1)[1] if ":" in rid else rid


def full(rid: str) -> str:
    return rid if ":" in rid else "minecraft:" + rid


def pretty(path: str) -> str:
    words = re.sub(r"[_/]+", " ", path).strip().split()
    small = {"of", "and", "the", "a", "in", "on", "to", "with"}
    return " ".join(w if (i and w in small) else w[:1].upper() + w[1:] for i, w in enumerate(words))


def esc(s) -> str:
    return html.escape(str(s), quote=True)


def norm(t: str) -> str:
    t = re.sub(r"\((ours|ours, [^)]*)\)", "", t, flags=re.I)
    t = re.sub(r"[*_`'\u2019]", "", t)
    t = re.sub(r"\s*\([^)]*\)\s*$", "", t)
    t = re.sub(r"^the\s+", "", t.strip(), flags=re.I)
    return re.sub(r"[^a-z0-9]+", " ", t.lower()).strip()


def slugify(t: str) -> str:
    s = re.sub(r"[^a-z0-9]+", "-", t.lower()).strip("-")
    return s or "page"


def first_int(s) -> int | None:
    m = re.search(r"\d+", str(s))
    return int(m.group()) if m else None


# ---------------------------------------------------------------- inline Markdown

def md_inline(s: str) -> str:
    s = html.unescape(s)
    s = s.replace("\\|", "|").replace("&#91;", "[")
    s = re.sub(r"\\([\[\]()*_`#>|-])", r"\1", s)
    out = html.escape(s, quote=False)
    out = re.sub(r"`([^`]+)`", r"<code>\1</code>", out)
    out = re.sub(r"\*\*(.+?)\*\*", r"<b>\1</b>", out)
    out = re.sub(r"(?<![\w*])\*(?!\s)(.+?)(?<!\s)\*(?![\w*])", r"<i>\1</i>", out)
    out = re.sub(r"\[([^\]]+)\]\((https?://[^)\s]+)\)", r'<a href="\2" target="_blank" rel="noopener">\1</a>', out)
    return out


def md_block(text: str, *, heading_offset: int = 1) -> str:
    """A small Markdown renderer: paragraphs, ###-headings, lists, tables, quotes."""
    lines = text.replace("\r\n", "\n").split("\n")
    out: list[str] = []
    i = 0
    while i < len(lines):
        st = lines[i].strip()
        if not st:
            i += 1
            continue
        if st.startswith("[embedded content") or st.startswith("&#91;embedded content"):
            out.append('<p class="note">A diagram lives here in the design document.</p>')
            i += 1
            continue
        m = re.match(r"^(#{2,6})\s+(.*)$", st)
        if m:
            lvl = min(4, len(m.group(1)) + heading_offset)
            out.append(f"<h{lvl}>{md_inline(m.group(2))}</h{lvl}>")
            i += 1
            continue
        if st.startswith("|"):
            rows = []
            while i < len(lines) and lines[i].strip().startswith("|"):
                rows.append(lines[i].strip())
                i += 1
            out.append(md_table(rows))
            continue
        if re.match(r"^([-*+]|\d+[.)])\s+", st):
            ordered = bool(re.match(r"^\d", st))
            items = []
            while i < len(lines) and re.match(r"^\s*([-*+]|\d+[.)])\s+", lines[i]):
                items.append(re.sub(r"^\s*([-*+]|\d+[.)])\s+", "", lines[i]))
                i += 1
                while i < len(lines) and lines[i].startswith("  ") and lines[i].strip() and not re.match(r"^\s*([-*+]|\d+[.)])\s+", lines[i]):
                    items[-1] += " " + lines[i].strip()
                    i += 1
            tag = "ol" if ordered else "ul"
            out.append(f"<{tag}>" + "".join(f"<li>{md_inline(x)}</li>" for x in items) + f"</{tag}>")
            continue
        if st.startswith(">"):
            buf = []
            while i < len(lines) and lines[i].strip().startswith(">"):
                buf.append(lines[i].strip()[1:].strip())
                i += 1
            out.append(f"<blockquote>{md_inline(' '.join(buf))}</blockquote>")
            continue
        buf = [st]
        i += 1
        while i < len(lines) and lines[i].strip() and not re.match(r"^(#{1,6}\s|\||[-*+]\s|\d+[.)]\s|>)", lines[i].strip()):
            buf.append(lines[i].strip())
            i += 1
        out.append(f"<p>{md_inline(' '.join(buf))}</p>")
    return "\n".join(out)


def split_row(row: str) -> list[str]:
    row = row.strip().strip("|")
    cells, cur, k = [], "", 0
    while k < len(row):
        ch = row[k]
        if ch == "\\" and k + 1 < len(row):
            cur += row[k:k + 2]
            k += 2
            continue
        if ch == "|":
            cells.append(cur.strip())
            cur = ""
        else:
            cur += ch
        k += 1
    cells.append(cur.strip())
    return cells


def parse_table(rows: list[str]) -> tuple[list[str], list[list[str]]]:
    head = [html.unescape(c) for c in split_row(rows[0])]
    body = [split_row(r) for r in rows[1:] if not re.match(r"^\|?\s*:?-{3,}", r.strip())]
    return head, body


def md_table(rows: list[str]) -> str:
    head, body = parse_table(rows)
    h = "".join(f"<th>{md_inline(c)}</th>" for c in head)
    b = "".join("<tr>" + "".join(f"<td>{md_inline(c)}</td>" for c in r) + "</tr>" for r in body)
    return f'<div class="tw"><table class="wt"><thead><tr>{h}</tr></thead><tbody>{b}</tbody></table></div>'


# ---------------------------------------------------------------- the design document

class Doc:
    """The design document's tabs, split into sections by heading. `player` is the Compendium's player pass
    (book.json "player"): given, each tab's text goes through it first, so no skill or perk is named (#741, #839)."""

    def __init__(self, src: Path, player: dict | None = None):
        self.sections: dict[tuple[str, str], str] = {}
        self.order: list[tuple[str, str]] = []
        for f in sorted(src.glob("*.md")):
            heading, buf = None, []
            text = f.read_text(encoding="utf-8")
            if player is not None:
                text = PLAYER.apply(player, f.name, text)[0]
            for line in text.split("\n"):
                m = re.match(r"^(#{1,4})\s+(.*)$", line.strip())
                if m:
                    if heading:
                        self._add(f.name, heading, buf)
                    heading, buf = html.unescape(m.group(2)).strip(), []
                else:
                    buf.append(line)
            if heading:
                self._add(f.name, heading, buf)

    def _add(self, fname, heading, buf):
        key = (fname, heading)
        self.sections[key] = "\n".join(buf)
        self.order.append(key)

    def get(self, fname, heading) -> str | None:
        # the player pass drops a skill named in brackets after a heading ("Wands, staves and tomes (Channeling)")
        return self.sections.get((fname, heading)) or self.sections.get((fname, re.sub(r"\s*\([^)]*\)$", "", heading)))

    def table(self, fname, heading):
        body = self.get(fname, heading)
        if body is None:
            return None
        rows = [l.strip() for l in body.split("\n") if l.strip().startswith("|")]
        # first table in the section only
        tbl, started = [], False
        for l in body.split("\n"):
            if l.strip().startswith("|"):
                tbl.append(l.strip())
                started = True
            elif started:
                break
        return parse_table(tbl) if tbl else None

    def prose(self, fname, heading) -> str:
        """The paragraphs of a section before its first table (for summaries)."""
        body = self.get(fname, heading) or ""
        paras = []
        for block in re.split(r"\n\s*\n", body):
            b = block.strip()
            if not b or b.startswith("|") or b.startswith("[embedded") or b.startswith("&#91;"):
                if b.startswith("|"):
                    break
                continue
            paras.append(b)
        return md_block("\n\n".join(paras[:2]))


# ---------------------------------------------------------------- the pages

class Wiki:
    def __init__(self):
        self.pages: dict[str, dict] = {}       # key -> page
        self.by_id: dict[str, str] = {}        # game id -> key
        self.by_norm: dict[str, str] = {}      # normalized title -> key
        self.recipes: list[dict] = []
        self.unavailable: set[str] = set()
        self.intermediates: list[dict] = []  # active recipes without a dedicated result article
        self.tool_parts: dict[str, list[str]] = {}
        self.material_samples: dict[str, str] = {}
        self.jar_tag_data: list[tuple[str, dict]] = []
        self.tags: dict[str, set[str]] = defaultdict(set)   # "item:c:ingots/steel" -> ids
        self.tex: dict[str, Path | bytes] = {}            # texture id -> file
        self.lang: dict[str, str] = {}
        self.liquids: dict[str, dict] = {}
        self.drinks: dict[str, list[str]] = {}
        self.residents: Residents | None = None
        self.formed: dict[str, Path] = {}
        self.drawn_as: dict[str, str] = {}
        self.public_symbols: dict[str, dict] = {}
        self.equivalents: dict[str, tuple[int, str]] = {}
        self.drawing: set[str] = set()
        self.models: dict[str, dict] = {}                 # "ns:item/x" -> model json
        self.optional_models: dict[str, tuple[str, str]] = {}
        self.blockstates: set[str] = set()
        self.bsjson: dict[str, dict] = {}
        self.used_tex: set[str] = set()
        self.geo: dict[str, dict] = {}
        self.quads: dict[str, list] = {}
        self.used_quads: set[str] = set()
        self.art: dict[str, str] = {}
        self.portraits: dict[str, Path] = {}             # entity id -> picture (tools/wiki/portraits)
        self.local_mods: set[str] = set()
        self.jar_ns: set[str] = set()                     # namespaces with assets or data in a mod jar
        self.compounds: dict[str, dict] = {}
        self.elements: list[dict] = []                    # chemical elements (ChemLib's data/chemlib/elements.json)
        self.jar_recipes: list[tuple[str, dict, str]] = []  # mod jars' recipes, under the repository's (read_recipes)
        self.jar_loot: dict[tuple[str, str], dict] = {}     # mod jars' loot tables by (namespace, path)
        self.jar_mods: dict[str, str] = {}                  # mod id -> display name, from the jars' mods.toml
        self.jar_file_mods: dict[str, list[str]] = {}       # jar file name -> the mod ids it declares (first is its own)

    # -- pages
    def page(self, key: str, **kw) -> dict:
        p = self.pages.get(key)
        if p is None:
            p = {"key": key, "t": kw.get("t", key), "k": kw.get("k", "item"), "ib": [], "sec": [],
                 "cat": set(), "src": set()}
            self.pages[key] = p
            self.by_norm.setdefault(norm(p["t"]), key)
        for k, v in kw.items():
            if v is None:
                continue
            if k == "t" and p.get("t") and p["t"] != key:
                continue
            p[k] = v
        if p.get("id"):
            self.by_id[p["id"]] = key
        return p

    def item_page(self, rid: str, kind: str | None = None) -> dict:
        rid = full(rid)
        key = self.by_id.get(rid) or rid
        p = self.pages.get(key)
        if p is None:
            p = self.page(key, t=self.name(rid), k=kind or ("block" if self.is_block(rid) else "item"), id=rid, m=ns_of(rid))
            if not any(f"{pre}.{ns_of(rid)}.{path_of(rid)}" in self.lang for pre in ("item", "block", "entity", "biome")):
                p["auto_t"] = True
        elif kind and p["k"] in ("item", "block") and kind not in ("item", "block"):
            p["k"] = kind
        return p

    def find(self, title: str) -> dict | None:
        k = self.by_norm.get(norm(title))
        return self.pages.get(k) if k else None

    def name(self, rid: str) -> str:
        rid = full(rid)
        ns, pth = ns_of(rid), path_of(rid)
        for pre in ("item", "block", "entity", "biome", "fluid", "effect"):
            v = self.lang.get(f"{pre}.{ns}.{pth}")
            if v:
                return v
        return pretty(pth)

    def is_block(self, rid: str) -> bool:
        return full(rid) in self.blockstates

    def add_ib(self, p: dict, label: str, value: str, front=False):
        if not value:
            return
        for row in p["ib"]:
            if row[0] == label:
                return
        (p["ib"].insert(0, [label, value]) if front else p["ib"].append([label, value]))

    def add_sec(self, p: dict, heading: str, body: str):
        if body and body.strip():
            p["sec"].append([heading, body])

    def link(self, rid_or_key: str, text: str | None = None) -> str:
        """A wiki link token. Resolved to a slug in finalize()."""
        return f"\u0001{rid_or_key}\u0002{esc(text) if text else ''}\u0003"

    def ilink(self, rid: str, count=None) -> str:
        """An item link with its sprite."""
        c = f"\u0004{count}" if count not in (None, 1, "1") else ""
        return f"\u0005{full(rid)}{c}\u0006"


W = Wiki()


# ---------------------------------------------------------------- reading the mods

def resource_roots(mod_dir: Path) -> list[Path]:
    roots = []
    # Tide's Stonecutter build has a data directory for each target. Read
    # only the current NeoForge and shared data, never the 1.20.1 fork.
    generated = ("src/generated-1.21.1/resources", "src/generated-1.21.1/neoforge-resources") if mod_dir.name == "tide" else ()
    for rel in ("src/main/resources", "src/main/generated", "common/src/main/resources", "common/src/main/generated",
                "neoforge/src/main/resources", "neoforge/src/main/generated", *generated, ""):
        p = mod_dir / rel if rel else mod_dir
        if (p / "assets").is_dir() or (p / "data").is_dir():
            roots.append(p)
    return roots


def all_roots() -> list[tuple[str, Path]]:
    out = []
    for base in ("mods", "datapacks"):
        for d in sorted((ROOT / base).iterdir()):
            if d.is_dir():
                for r in resource_roots(d):
                    out.append((d.name, r))
    return out


def read_assets(roots):
    for _, r in roots:
        a = r / "assets"
        if not a.is_dir():
            continue
        for nsd in a.iterdir():
            ns = nsd.name
            lang = nsd / "lang" / "en_us.json"
            if lang.is_file():
                d = jload(lang) or {}
                W.lang.update({k: v for k, v in d.items() if isinstance(v, str)})
            for file in sorted((nsd / "geo").rglob("*.geo.json")):
                model = file.relative_to(nsd / "geo").as_posix().removesuffix(".geo.json")
                W.geo[f"{ns}:{model}"] = jload(file) or {}
            for kind in ("item", "block"):
                md = nsd / "models" / kind
                if md.is_dir():
                    for f in md.rglob("*.json"):
                        rel = f.relative_to(md).with_suffix("").as_posix()
                        W.models[f"{ns}:{kind}/{rel}"] = jload(f) or {}
            # Formed machines use the in-world model without its moving
            # parts. Keep the large model files lazy until an article needs one.
            for f in (nsd / "models/formed").glob("*.json"):
                W.formed[f"{ns}:{f.stem}"] = f
            liquids = nsd / "mantle/fluid_texture"
            if liquids.is_dir():
                for f in sorted(liquids.glob("*.json")):
                    W.liquids[f"{ns}:{f.stem}"] = jload(f) or {}
            bs = nsd / "blockstates"
            if bs.is_dir():
                for f in bs.rglob("*.json"):
                    rid = f"{ns}:" + f.relative_to(bs).with_suffix("").as_posix()
                    W.blockstates.add(rid)
                    W.bsjson[rid] = jload(f) or {}
            tx = nsd / "textures"
            if tx.is_dir():
                for f in tx.rglob("*.png"):
                    W.tex[f"{ns}:{f.relative_to(tx).with_suffix('').as_posix()}"] = f
    for f in (HERE / "faces").glob("*/*.png"):  # people drawn from the look kit, laid flat (tools/skins/folk_sheet.py)
        W.tex[f"{f.parent.name}:face/{f.stem}"] = f


def game_item_art(ns: str, path: str) -> bool:
    """Selected items use the archive only when their game art is missing."""
    if not path.startswith("item/"):
        return False
    item = ns + ":" + path[5:]
    return any(fnmatchcase(item, pattern) for pattern in CONF.get("game_item_art", {}).get("ids", ()))


def read_jar(p: Path | io.BytesIO, override: bool = False, name: str = "") -> None:
    """Assets from a mod or client jar: lang, item/block models, blockstates and textures, and the jars it
    bundles (META-INF/jarjar). Read after the repository's own assets, so the pack's art (which replaces
    mods' models) wins."""
    try:
        z = zipfile.ZipFile(p)
    except (zipfile.BadZipFile, OSError) as e:
        WARN.append(f"{name or getattr(p, 'name', p)}: {e}")
        return
    # Some archives bundle both 1.21 data and their pre-1.21 copies.
    # A legacy file must never shadow an active recipe or add old tag members.
    files = z.namelist()
    entries = set(files)
    for n in files:
        ns_hit = re.match(r"(?:assets|data)/([a-z0-9_.-]+)/", n)
        if ns_hit:
            W.jar_ns.add(ns_hit.group(1))
        if n.startswith("packs/"):
            collection_art.index_optional(n, W.optional_models)
        if n.startswith("META-INF/jarjar/") and n.endswith(".jar"):
            read_jar(io.BytesIO(z.read(n)), override, n)
            continue
        if n in ("META-INF/neoforge.mods.toml", "META-INF/mods.toml"):
            ids = JD.mods_toml(z.read(n).decode("utf-8", "replace"))
            for mid, nm in ids.items():
                W.jar_mods.setdefault(mid, nm)
            if isinstance(p, Path):
                W.jar_file_mods.setdefault(p.name, list(ids))
            continue
        if "/mantle/fluid_texture/" in n and (match := re.fullmatch(r"assets/([\w.-]+)/mantle/fluid_texture/([\w./-]+)\.json", n)):
            try:
                W.liquids.setdefault(f"{match[1]}:{match[2]}", json.loads(z.read(n)))
            except ValueError:
                pass
            continue
        lt = re.match(r"data/([a-z0-9_.-]+)/loot_tables?/(.+)\.json$", n)
        if lt:
            try:
                j = json.loads(z.read(n))
            except ValueError:
                continue
            if isinstance(j, dict):
                W.jar_loot.setdefault((lt.group(1), lt.group(2)), j)
            continue
        if re.fullmatch(r"data/[a-z0-9_.-]+/elements\.json", n) and not W.elements:  # for the periodic table
            try:
                W.elements = json.loads(z.read(n)).get("elements", [])
            except (ValueError, AttributeError):
                pass
            continue
        if n == "data/chemlib/compounds.json":
            try:
                for compound in json.loads(z.read(n)).get("compounds", []):
                    if isinstance(compound, dict) and compound.get("name"):
                        W.compounds[compound["name"]] = compound
            except (ValueError, AttributeError, TypeError):
                pass
            continue
        if "/tinkering/tool_definitions/" in n and n.endswith(".json"):
            parts = n.split("/")
            if parts[0] == "data":
                W.tool_parts[f"{parts[1]}:{parts[-1][:-5]}"] = RM.tool_parts(json.loads(z.read(n)))
            continue
        rc = re.match(r"data/([a-z0-9_.-]+)/recipes?/(.+)\.json$", n)
        if rc:
            if "/recipes/" in n and n.replace("/recipes/", "/recipe/", 1) in entries:
                continue
            try:
                j = json.loads(z.read(n))
            except ValueError:
                continue
            if isinstance(j, dict):
                W.jar_recipes.append((f"{rc.group(1)}:{rc.group(2)}", j, rc.group(1)))
            continue
        t = re.match(r"data/([a-z0-9_.-]+)/tags/(items?|blocks?|fluids?|entity_types?|point_of_interest_type|worldgen/(?:biome|structure|world_preset)|functions?)/(.+)\.json$", n)
        if t:
            kind = t[2].rstrip("s")
            if kind != t[2] and f"data/{t[1]}/tags/{kind}/{t[3]}.json" in entries:
                continue
            try:
                data = json.loads(z.read(n))
            except ValueError:
                continue
            if isinstance(data, dict):
                # Resolve optional members only after every provider's models have loaded.
                W.jar_tag_data.append((f"{kind}:{t[1]}:{t[3]}", data))
            continue
        g = re.match(r"assets/([a-z0-9_.-]+)/(?:geo|geckolib/models)/(.+?)(?:\.geo)?\.json$", n)
        if g:
            try:
                if override or f"{g.group(1)}:{g.group(2)}" not in W.geo:
                    W.geo[f"{g.group(1)}:{g.group(2)}"] = json.loads(z.read(n))
            except ValueError:
                pass
            continue
        m = re.match(r"assets/([a-z0-9_.-]+)/(textures|models|blockstates|lang)/(.+)\.(png|json)$", n)
        if not m:
            continue
        ns, kind, rel, ext = m.groups()
        replace = override and not game_item_art(ns, rel)
        try:
            if kind == "textures" and ext == "png" and (f"{ns}:{rel}" in EXTRA_TEXTURES or
                    not re.match(r"(gui|font|painting|environment|misc|colormap|map|particle|trims|models/armor)/", rel)):
                if replace or f"{ns}:{rel}" not in W.tex:
                    W.tex[f"{ns}:{rel}"] = z.read(n)
            elif kind == "models" and ext == "json" and re.match(r"(item|block|custom|part)/", rel):
                if replace or f"{ns}:{rel}" not in W.models:
                    W.models[f"{ns}:{rel}"] = json.loads(z.read(n))
            elif kind == "blockstates" and ext == "json":
                W.blockstates.add(f"{ns}:{rel}")
                if override or f"{ns}:{rel}" not in W.bsjson:
                    W.bsjson[f"{ns}:{rel}"] = json.loads(z.read(n))
            elif kind == "lang" and rel == "en_us" and ext == "json":
                for k, v in json.loads(z.read(n)).items():
                    if isinstance(v, str):
                        W.lang.setdefault(k, v)
        except (ValueError, KeyError, zipfile.BadZipFile):
            continue


def read_vanilla(path: str | None):
    if not path:
        return
    p = Path(path).expanduser()
    if p.is_file() and p.suffix == ".jar":
        read_jar(p)
    elif p.is_dir():
        base = p / "assets" / "minecraft" if (p / "assets").is_dir() else p
        for f in (base / "textures").rglob("*.png"):
            W.tex.setdefault("minecraft:" + f.relative_to(base / "textures").with_suffix("").as_posix(), f)
        for kind in ("item", "block"):
            for f in (base / "models" / kind).rglob("*.json"):
                W.models.setdefault(f"minecraft:{kind}/" + f.relative_to(base / "models" / kind).with_suffix("").as_posix(), jload(f) or {})
        for f in (base / "blockstates").glob("*.json"):
            W.blockstates.add("minecraft:" + f.stem)
    else:
        WARN.append(f"--vanilla {path}: not a jar or directory")


def read_art_packs() -> int:
    """Apply archive fallbacks, then the game's always-on inventory packs in priority order."""
    n = 0
    for rel in CONF.get("art_packs", []):
        f = (HERE / rel).resolve()
        if f.is_file():
            read_jar(f, override=True)
            n += 1
        else:
            WARN.append(f"art pack {rel} missing")
    for rel in CONF.get("game_item_art", {}).get("packs", []):
        assets = (HERE / rel / "assets").resolve()
        if not assets.is_dir():
            WARN.append(f"item pack {rel} missing")
            continue
        for kind, ext, dest in (("models", "json", W.models), ("textures", "png", W.tex)):
            for f in assets.glob(f"*/{kind}/item/**/*.{ext}"):
                ns, _, *parts = f.relative_to(assets).with_suffix("").parts
                key = "/".join(parts)
                if game_item_art(ns, key):
                    dest[f"{ns}:{key}"] = (jload(f) or {}) if kind == "models" else f
        n += 1
    return n


def read_portraits() -> int:
    """tools/wiki/portraits/<ns>/<entity>.png: a picture of a mob or boss drawn by code (a render, an in-game
    shot), used as its icon ahead of anything guessed. Dropping a file in is enough; no code or config."""
    for f in sorted((HERE / "portraits").glob("*/*.png")):
        W.portraits[f"{f.parent.name}:{f.stem}"] = f
    return len(W.portraits)


def look_sprite(rid: str):
    """wiki.json -> looks: how a code-drawn entity appears in game, for entities with no model or portrait.
    {"like": "blaze"} draws a vanilla mob's model (its own texture, or "texture"); {"item": id} an item's sprite;
    {"texture": key} one texture as a flat icon; {"face": key} the face of a player-style skin; {"entity": key} an
    entity texture as the mob pages draw one. {"as": id} (another page's sprite) is applied after every page has one."""
    if rid in W.public_symbols:
        return W.public_symbols[rid]
    lk = CONF.get("looks", {}).get(rid)
    if not lk:
        return None
    if lk.get("caption"):
        W.drawn_as[rid] = lk["caption"]
    if "role" in lk and W.residents:
        key = rid.replace(":", ":face/")
        if key not in W.tex:
            skin = W.residents.face(rid, lk.get("slim", False), W.tex, lk["role"])
            if not skin:
                return None
            W.tex[key] = skin
            W.drawn_as[rid] = "One possible appearance"
        return {"f": key}
    if lk.get("model"):
        name = lk["model"]
        if lk.get("texture"):
            return model_sprite(name, lk["texture"])
        return geo_sprite(ns_of(name), path_of(name), "entity")
    if lk.get("like"):
        texture = lk.get("texture") or f"minecraft:entity/{lk['like']}"
        if lk.get("overlay"):
            texture = inventory_art.skin_overlay(texture, lk["overlay"], W.tex, eye_mask=lk.get("eye_mask"))
        return bedrock_sprite(lk["like"], texture)
    if lk.get("item"):
        return sprite_for(lk["item"])
    if lk.get("texture"):
        return {"i": lk["texture"]} if lk["texture"] in W.tex else None
    if lk.get("block") and all(t in W.tex for t in lk["block"]):
        return {"b": lk["block"]}
    if lk.get("face"):
        return {"f": lk["face"]} if lk["face"] in W.tex else None
    if lk.get("entity"):
        return {"e": lk["entity"]} if lk["entity"] in W.tex else None
    return None


def read_jars(path: str | None) -> int:
    """Load the current fetch or a local installation supplied with --jars."""
    if not path:
        return 0
    inventory_art.masks(Path(path).expanduser(), W.tex)
    jars = JD.jar_files(Path(path).expanduser())
    for j in jars:
        read_jar(j)
    return len(jars)


def model_textures(mid: str, depth=0) -> dict:
    """The merged texture map of a model and its parents."""
    if depth > 8:
        return {}
    m = W.models.get(full(mid))
    if m is None:
        return {}
    tx = {}
    if m.get("parent"):
        tx.update(model_textures(m["parent"], depth + 1))
    tx.update(m.get("textures", {}) or {})
    return tx


def parent_chain(mid: str) -> list[str]:
    out, cur = [], full(mid)
    for _ in range(8):
        m = W.models.get(cur)
        if not m or not m.get("parent"):
            break
        cur = full(m["parent"])
        out.append(cur)
    return out


def resolve_ref(tx: dict, v: str, depth=0) -> str | None:
    # AE2 model faces can use the texture slot directly, without a #.
    if isinstance(v, str) and v in tx and ":" not in v and "/" not in v:
        v = tx[v]
    while isinstance(v, str) and v.startswith("#") and depth < 8:
        v = tx.get(v[1:])
        depth += 1
    return full(v) if isinstance(v, str) else None


def model_elements(mid: str):
    """The elements of a model or its nearest parent that has them."""
    for c in [full(mid)] + parent_chain(mid):
        m = W.models.get(c)
        if m and isinstance(m.get("elements"), list) and m["elements"]:
            return m["elements"]
    return None


def full_cube(els) -> bool:
    return len(els) == 1 and els[0].get("from") == [0, 0, 0] and els[0].get("to") == [16, 16, 16] and not els[0].get("rotation")


def quads_sprite(key: str, els, tx: dict):
    """An isometric render of a model's elements (see models.py), stored once and referenced by key."""
    if key not in W.quads:
        W.quads[key] = M.java_quads(els, lambda v: resolve_ref(tx, v) if resolve_ref(tx, v) in W.tex else None)
    return {"q": key} if W.quads[key] else None


def png_size(src) -> tuple | None:
    raw = src if isinstance(src, bytes) else Path(src).read_bytes()[:32]
    if raw[:8] != b"\x89PNG\r\n\x1a\n":
        return None
    return int.from_bytes(raw[16:20], "big"), int.from_bytes(raw[20:24], "big")


def read_bedrock(folder: Path) -> int:
    """Vanilla mob geometry from Mojang's bedrock-samples (fetch_jars.py), so vanilla mobs get 3D portraits."""
    n = 0
    if not folder.is_dir():
        return 0
    pref, parents = {}, {}
    for f in sorted(folder.glob("*.geo.json")):
        doc = jload(f) or {}
        # Keep older bases available to children even when the standalone
        # renderer prefers a newer version of the same model.
        parents.update({k: v["bones"] for k, v in doc.items()
                        if k.startswith("geometry.") and isinstance(v, dict) and v.get("bones")})
        name = re.sub(r"([._]v[\d.]+)?\.geo\.json$", "", f.name)
        # Java 1.21.1 models: the plain file, except villagers (v2 is the 1.14 villager)
        rank = 0 if ("_v2" in f.name and "villager" in name) else (1 if re.fullmatch(r"[a-z_]+\.geo\.json", f.name) else 2)
        if name not in pref or rank < pref[name][0]:
            pref[name] = (rank, doc)
    for name, (_, doc) in pref.items():
        g = M.bedrock_geometry(doc, name, parents)
        if g:
            W.geo.setdefault(f"minecraft:bedrock/{name}", g)
            n += 1
    return n


def check_bedrock(folder: Path) -> None:
    """Read the Bedrock samples from the jars folder, else from the cache fetch_jars.py keeps (tools/wiki/.jars), and
    warn when a model a {like} look or a vanilla mob portrait needs is missing: those sprites drop silently (#840)."""
    for f in dict.fromkeys([folder, HERE / ".jars" / "bedrock"]):
        if read_bedrock(f):
            break
    want = {lk["like"] for lk in CONF.get("looks", {}).values() if isinstance(lk, dict) and lk.get("like")} | set(MOB_ALIAS.values())
    missing = sorted(m for m in want if f"minecraft:bedrock/{m}" not in W.geo)
    if missing:
        WARN.insert(0, f"{len(missing)} of {len(want)} Bedrock mob models missing ({', '.join(missing[:8])}"
                       f"{', ...' if len(missing) > 8 else ''}): their {{like}} looks and vanilla mob portraits drop. "
                       f"Fetch them: python3 tools/wiki/fetch_jars.py --bedrock")


# vanilla mobs drawn with another mob's model
MOB_ALIAS = {"wandering_trader": "villager", "illusioner": "evoker", "mule": "horse", "donkey": "horse",
             "skeleton_horse": "horse", "zombie_horse": "horse", "trader_llama": "llama", "glow_squid": "squid",
             "giant": "zombie", "zombified_piglin": "piglin", "piglin_brute": "piglin", "cave_spider": "spider",
             "mooshroom": "cow", "magma_cube": "slime", "elder_guardian": "guardian", "zoglin": "hoglin"}


def bedrock_sprite(model: str, tex: str):
    """A vanilla mob's Bedrock geometry (read_bedrock) drawn with a texture; None when either is missing."""
    return model_sprite(f"minecraft:bedrock/{model}", tex)


def model_sprite(geo: str, tex: str):
    """An exact model/skin pair. Several mobs share their body or have multiple costumes."""
    if geo not in W.geo or tex not in W.tex:
        return None
    key = f"geo:{geo}@{tex}"
    if key not in W.quads:
        W.quads[key] = M.geo_quads(W.geo[geo], tex, png_size(W.tex[tex]))
    return {"q": key} if W.quads[key] else None


def geo_sprite(ns: str, pth: str, kind: str = "block"):
    """A GeckoLib model (code-drawn machines, mobs): the geo file named like the id, with its texture."""
    names = {pth, re.sub(r"_block$", "", pth), pth + "_block"}
    if ns == "minecraft" and pth in MOB_ALIAS:
        tex = next((k for k in sorted(W.tex, key=len) if k.startswith("minecraft:entity/") and k.rsplit("/", 1)[-1] == pth), None)
        sp = tex and bedrock_sprite(MOB_ALIAS[pth], tex)
        if sp:
            return sp
    geo = next((k for k in sorted(W.geo, key=len) if ns_of(k) == ns and path_of(k).rsplit("/", 1)[-1] in names), None)
    if not geo:
        return None
    leaf = path_of(geo).rsplit("/", 1)[-1]
    texs = sorted((k for k in W.tex if ns_of(k) == ns and (path_of(k).rsplit("/", 1)[-1] == leaf or f"/{leaf}/" in "/" + path_of(k))
                   and not re.search(r"(_eyes|_glow|emissive|overlay|_e$|/shield/|/banner/|/decorated_pot/|_fur$|_wool$)", k)),
                  key=lambda k: (kind not in k, f"/{leaf}/" not in "/" + path_of(k) + "/", path_of(k).rsplit("/", 1)[-1] != leaf, len(k)))
    if not texs:
        return None
    key = f"geo:{geo}"
    if key not in W.quads:
        try:
            W.quads[key] = M.geo_quads(W.geo[geo], texs[0], png_size(W.tex[texs[0]]))
        except (TypeError, ValueError, KeyError, IndexError, ZeroDivisionError):
            W.quads[key] = None
    return {"q": key} if W.quads[key] else None


def layered(tx: dict):
    """Flat item: layer0, layer1... drawn over each other (potions, spawn eggs, tinted overlays)."""
    ls = [resolve_ref(tx, tx[f"layer{i}"]) for i in range(8) if f"layer{i}" in tx]
    ls = [t for t in ls if t in W.tex]
    if not ls:
        return None
    return {"i": ls[0]} if len(ls) == 1 else {"l": ls}


def sprite_for(rid: str, *, item_only=False):
    """Do not follow circular aliases. Projectiles can carry their own
    inventory item, and containers can point back to the fluid they hold.
    """
    rid = full(rid)
    if rid in W.public_symbols:
        return W.public_symbols[rid]
    if W.public_symbols and rid.startswith("terramity:"):
        import pack_figures
        if diagram := pack_figures.masonry(rid, W.tex, W.quads):
            W.drawn_as[rid] = "Wiki illustration"
            return diagram
    if rid in W.drawing:
        return None
    W.drawing.add(rid)
    try:
        return inventory_sprite(rid, item_only=item_only)
    finally:
        W.drawing.remove(rid)


def inventory_sprite(rid: str, *, item_only=False):
    """Sprite spec for an item: {'i': tex} flat, {'l': [tex...]} layered, {'b': [top, side]} a block cube,
    {'q': key} a rendered 3D model, or None."""
    rid = full(rid)
    ns, pth = ns_of(rid), path_of(rid)
    if not item_only and (alias := CONF.get("looks", {}).get(rid)) and alias.get("item") != rid and (sp := look_sprite(rid)):
        return sp
    if image := collection_art.custom_model(rid, W, model_elements, quads_sprite):
        return image
    if special := special_models.model(rid, W.tex, W.quads):
        return special
    if pth.endswith("_spawn_egg"):
        egg = inventory_art.spawn_egg(rid.removesuffix("_spawn_egg"), W.tex, W.models, EGG_ART)
        if egg:
            return egg
    im = f"{ns}:item/{pth}"
    if im in W.models:
        tx = model_textures(im)
        # Clay dolls use their own registered tint over one shared inventory
        # mask. The summoned entity has the same ID and a separate skin.
        if (color := OBJECT_ART.get("tinted_items", {}).get(rid)) and tx.get("layer0") in W.tex:
            return {"i": tx["layer0"], "tint": int(color["tint"][1:], 16)}
        m = W.models[im]
        for candidate in (m, W.models.get(full(m.get("parent") or ""), {})):
            if candidate.get("loader") == "botania:floating_flower":
                combined = collection_art.floating_flower(candidate, model_elements, model_textures, W.tex)
                if combined:
                    W.quads[im] = combined
                    return {"q": im}
        if ns == "exile_tinkers" and pth.endswith("_gem_powder") and tx.get("layer0") in W.tex:
            if color := special_models.DYES.get(pth.removesuffix("_gem_powder")):
                return {"i": tx["layer0"], "tint": color}
        if ns == "oritech" and m.get("parent") in ("builtin/entity", "minecraft:builtin/entity"):
            location = f"oritech:block/models/{pth}"
            if spec := model_sprite(location, location):
                return spec
        if ns == "tconstruct":
            for definition in (m, W.models.get(m.get("parent"), {})):
                color = special_models.mantle_color(definition)
                if color is None:
                    continue
                if tx.get("layer0") in W.tex:
                    return {"i": tx["layer0"], "tint": color}
                if tx.get("all") in W.tex and (tinted := special_models.dye(tx["all"], color, W.tex)):
                    return {"b": [tinted, tinted]}
        # Some items use a 3D hand model but a dedicated GUI sprite.
        gui = m.get("perspectives", {}).get("gui", {})
        if isinstance(gui, dict) and gui.get("parent"):
            source = model_textures(gui["parent"])
            if sp := layered({**source, **gui.get("textures", {})}):
                return sp
        # A halo or other wrapper can inherit a dynamic bucket.
        container = W.models.get(m.get("parent"), {}) if m.get("loader") == "avaritia:halo" else m
        if container.get("loader") in ("tconstruct:fluid_container", "neoforge:fluid_container"):
            key = container.get("fluid", "")
            desc = W.liquids.get(key) or inventory_art.fluid_texture(key, W.tex)
            if sp := inventory_art.bucket(container, desc, W.tex):
                return sp
        if m.get("loader") == "complicated_bees:bee_model" and "complicated_bees:item/bee" in W.tex:
            # The custom loader draws the crown over a bee. Name matching
            # alone finds only the six pixels of the crown on the Apiary tab.
            bee = "complicated_bees:item/bee"
            crown = im + "_crown"
            return {"l": [bee, crown]} if crown in W.tex else {"i": bee}
        if m.get("loader") == "tconstruct:material" and tx.get("texture"):
            tex = resolve_ref(tx, tx["texture"])
            for suffix in ("_tconstruct_wood", "_tconstruct_iron", "_tconstruct_bone", ""):
                if tex and tex + suffix in W.tex:
                    return {"i": tex + suffix}
        if ns == "chemlib" and (m.get("parent") == "chemlib:item/builtin_entity"
                                 or pth.endswith(("_bucket", "_dust", "_plate"))):
            if spec := special_models.chemical(pth, layered(tx), W.tex, W.elements, W.compounds):
                return spec
            form = "chemlib:item/" + pth.rpartition("_")[2]
            if m.get("parent") == "chemlib:item/builtin_entity" and form in W.tex and im not in W.tex:
                return {"i": form}
        if m.get("loader") == "tconstruct:tool" and m.get("parts"):
            parts = sorted(m["parts"], key=lambda p: p.get("index", 0))
            ls = [resolve_ref(tx, tx[p["name"]]) for p in sorted(m["parts"], key=lambda p: -p.get("index", 0)) if p.get("name") in tx]
            ls = [t for t in ls if t in W.tex]
            if ls:
                return {"l": ls}
        els = model_elements(im)
        if els and not full_cube(els) and "layer0" not in tx:
            sp = quads_sprite(im, els, tx)
            if sp:
                return sp
        if "layer0" in tx:
            if (sp := layered(tx)) and any(t in W.tex for t in sprite_texes(sp)):
                return sp
        if m.get("loader") == "tconstruct:tool" and (tool := tx.get("tool")) in W.tex:
            return {"i": tool}
        if (parent := m.get("parent", "")) in W.tex and ":item/" in parent:
            return {"i": parent}
        if els:
            chain = [im] + parent_chain(im)
            bp = next((c for c in chain if ":block/" in c), im)
            sp = block_sprite(bp, tx)
            if sp:
                return sp
    if image := collection_art.variant(rid, W.tex):
        return image
    if sp := inventory_art.inventory_texture(rid, W.tex):
        return sp
    formed = rid.removesuffix("_acid_grade")
    if f := W.formed.get(formed):
        cache = f"{ns}:formed/{f.stem}"
        if cache not in W.quads:
            model = jload(f) or {}
            quads_sprite(cache, model.get("elements", []), model.get("textures", {}))
        if W.quads.get(cache):
            return {"q": cache}
    bm = f"{ns}:block/{pth}"
    if bm in W.models:
        sp = block_sprite(bm)
        if sp:
            return sp
    # conventional fallbacks
    for cand in (f"{ns}:item/{pth}", f"{ns}:block/{pth}"):
        if cand in W.tex:
            return {"i": cand} if ":item/" in cand else {"b": [cand, cand]}
    if f"{ns}:block/{pth}_top" in W.tex and f"{ns}:block/{pth}_side" in W.tex:
        return {"b": [f"{ns}:block/{pth}_top", f"{ns}:block/{pth}_side"]}
    return (blockstate_sprite(rid) or geo_sprite(ns, pth) or fluid_sprite(rid) or effect_sprite(rid)
            or illustration(rid) or guess_sprite(ns, pth))


def illustration(rid: str):
    """A real component or a representative variant when no item art is shipped."""
    entry = OBJECT_ART["illustrations"].get(rid)
    if not entry:
        return None
    if "item" in entry:
        image = sprite_for(entry["item"])
    elif "block" in entry and all(t in W.tex for t in entry["block"]):
        image = {"b": entry["block"]}
    elif "model" in entry:
        image = geo_sprite(ns_of(entry["model"]), path_of(entry["model"]), "entity")
    elif entry.get("texture") in W.tex:
        image = {"i": entry["texture"]}
    else:
        return None
    if image:
        W.drawn_as[rid] = entry["subject"]
    return image


def effect_sprite(rid: str):
    """A status effect (effect:<ns>:<name>, or a bare id that names one): its icon from textures/mob_effect."""
    rid = rid[7:] if rid.startswith("effect:") else rid
    t = f"{ns_of(rid)}:mob_effect/{path_of(rid)}"
    return {"i": t} if t in W.tex else None


def blockstate_sprite(rid: str):
    """A block with no item model: draw the model its blockstate uses (first variant, or every unconditional
    multipart piece plus the first)."""
    bs = W.bsjson.get(rid)
    if not isinstance(bs, dict):
        return None
    mids = []
    v = bs.get("variants")
    if isinstance(v, dict) and v:
        first = next(iter(v.values()))
        first = first[0] if isinstance(first, list) and first else first
        if isinstance(first, dict) and first.get("model"):
            mids.append(first["model"])
    for i, part in enumerate(bs.get("multipart") or []):
        ap = part.get("apply") if isinstance(part, dict) else None
        ap = ap[0] if isinstance(ap, list) and ap else ap
        if isinstance(ap, dict) and ap.get("model") and (i == 0 or "when" not in part):
            mids.append(ap["model"])
    mids = [full(m) for m in mids if isinstance(m, str) and full(m) in W.models]
    if not mids:
        return None
    if len(mids) == 1:
        return block_sprite(mids[0])
    els = []
    tx_all = {}
    for m in mids[:6]:
        tx = model_textures(m)
        for e in model_elements(m) or []:
            e2 = dict(e)
            e2["faces"] = {f: dict(spec, texture=resolve_ref(tx, spec.get("texture", "")) or "") for f, spec in (e.get("faces") or {}).items() if isinstance(spec, dict)}
            els.append(e2)
    return quads_sprite("bs:" + rid, els, tx_all) if els else None


def fluid_sprite(rid: str):
    """Resolve a concrete fluid by ID. Only explicit tag articles use a member.

    The Minecraft water tag also contains modded liquids. A water recipe
    still needs the water bucket even when another member sorts first.
    """
    if rid.startswith("fluid:"):
        rid = rid.removeprefix("fluid:")
        for member in tag_members(rid, "fluid"):
            if sp := fluid_sprite(member):
                return sp
    ns, pth = ns_of(rid), path_of(rid)
    name = re.sub(r"(^|/)(still_|flowing_)|(_block|_still|_flowing|_fluid|_source)$", r"\1", pth)
    name = re.sub(r"_block$", "", name)
    canonical = f"{ns}:{name}"
    if desc := W.liquids.get(rid) or W.liquids.get(canonical):
        if image := inventory_art.still(desc, W.tex):
            return image
    if name != pth and f"{ns}:item/{name}_bucket" in W.tex:
        return {"i": f"{ns}:item/{name}_bucket"}
    for item in W.drinks.get(rid, W.drinks.get(canonical, [])):
        if item not in W.drinks and item != rid and (sp := sprite_for(item)):
            return sp
    for b in dict.fromkeys((f"{rid}_bucket", f"{ns}:{name}_bucket", f"{ns}:bucket_{name}")):
        if f"{ns}:item/{path_of(b)}" in W.models or f"{ns}:item/{path_of(b)}" in W.tex:
            sp = sprite_for(b)
            if sp:
                return sp
    if ns == "tconstruct":
        # Dynamic bucket models reference fluid types. Their actual still
        # textures live in the material group, not next to an item model.
        for family in ("food", "slime", "molten/ore", "molten/alloy", "molten/stone",
                       "molten/compat_ore", "molten/compat_alloy", "molten"):
            t = f"{ns}:fluid/{family}/{name.removeprefix('molten_')}/still"
            if t in W.tex:
                return {"i": t}
    if ns == "brewinandchewin":
        if name == "honey" and "minecraft:item/honey_bottle" in W.tex:
            return {"i": "minecraft:item/honey_bottle"}
        if f"{ns}:block/{name}" in W.tex:
            return {"i": f"{ns}:block/{name}"}
    if ns == "fruitsdelight" and (texture := f"{ns}:item/{name}") in W.tex:
        return {"i": texture}
    for t in (f"{ns}:block/{name}_still", f"{ns}:block/fluid/{name}_still", f"{ns}:fluid/{name}_still", f"{ns}:block/fluids/{name}_still",
              f"{ns}:block/{name}/still", f"{ns}:fluid/{name}/still", f"{ns}:block/fluid/{name}/still"):
        if t in W.tex:
            return {"i": t}
    return None


_BY_NS: dict[str, tuple[list, list]] = {}


def guess_sprite(ns: str, pth: str):
    """Last resort for blocks drawn by code or with state-named models (crops, fluids, multipart machines):
    a model or texture whose name starts with the id (cabbages_stage3, crude_oil_still, fluid/steam_still)."""
    if ns not in _BY_NS:
        _BY_NS[ns] = (sorted(k for k in W.models if k.startswith(ns + ":")), sorted(k for k in W.tex if k.startswith(ns + ":")))
    models, texes = _BY_NS[ns]
    stem = pth.rstrip("s")
    def hit(k):
        name = k.split(":", 1)[1].split("/", 1)[1] if "/" in k else ""
        leaf = name.rsplit("/", 1)[-1]
        return name.startswith(pth) or leaf.startswith(pth) or (len(stem) > 3 and leaf.startswith(stem))
    for k in sorted((k for k in models if hit(k)), key=lambda k: (":block/" in k, len(k), k)):
        tx = model_textures(k)
        if ":item/" in k and "layer0" in tx:
            t = resolve_ref(tx, tx["layer0"])
            if t in W.tex:
                return {"i": t}
        sp = block_sprite(k)
        if sp:
            return sp
    for k in sorted((k for k in texes if hit(k) and re.search(r":(item|block)/", k)), key=lambda k: (":block/" in k, "still" not in k, len(k))):
        return {"i": k}
    return None


def block_sprite(bm: str, over: dict | None = None):
    tx = dict(model_textures(bm))
    if over:
        tx.update(over)
    els = model_elements(bm)
    chain = [bm] + parent_chain(bm)
    flatm = any(re.search(r"(cross|flower_pot_cross|tinted_cross|crop|door|pane|rail|torch|carpet)", c) for c in chain)
    if els and full_cube(els) and not flatm:
        fs = els[0].get("faces") or {}
        def ft(f):
            spec = fs.get(f) or {}
            r = resolve_ref(tx, spec.get("texture", "")) if isinstance(spec, dict) else None
            plain = isinstance(spec, dict) and not spec.get("uv") and not spec.get("rotation")
            return r if (r in W.tex and plain) else None
        up, left, right = ft("up"), ft("north"), ft("west")
        if up and left and right:
            return {"b": [up, left] if left == right else [up, left, right]}
    if els and not flatm:
        sp = quads_sprite(bm if not over else f"{bm}+{zlib.crc32(json.dumps(over, sort_keys=True).encode()):x}", els, tx)
        if sp:
            return sp
    if not tx:
        return None
    def g(*names):
        for n in names:
            if n in tx:
                r = resolve_ref(tx, tx[n])
                if r in W.tex:
                    return r
        return None
    top = g("top", "end", "up", "all", "texture", "particle", "side")
    side = g("side", "front", "north", "all", "texture", "particle", "top")
    if not (top or side):
        return None
    chain = [bm] + parent_chain(bm)
    flat = any(re.search(r"(cross|flower_pot_cross|tinted_cross|crop|door|pane|rail|torch|carpet)", c) for c in chain)
    if flat:
        return {"i": g("cross", "plant", "texture", "all", "particle", "side") or side or top}
    return {"b": [top or side, side or top]}


def optional_member(key: str):
    # The item model registry cannot say which fluids are present. Milk is
    # registered by the loader, and fluid textures often live under the bucket.
    if key.startswith("fluid:") and W.jar_mods:
        return lambda value: ns_of(value) in installed_mods()
    if key.startswith(("fluid:", "worldgen/", "function:", "entity_type:", "point_of_interest_type:", "materials:")):
        return lambda value: ns_of(value) in loaded_mods()
    return registered if W.jar_ns else None


REFERENCE_REGISTRIES = {"worldgen/biome": "biome", "worldgen/structure": "structure",
                        "point_of_interest_type": "job site", "worldgen/world_preset": "world preset",
                        "function": "function", "materials": "material"}


def tag_registry(tag: str, biome=False) -> tuple[str, str]:
    """An ingredient ID and the same string in a world registry are distinct."""
    namespace, _, path = tag.partition(":")
    if path.startswith("worldgen/world_preset/"):
        return "worldgen/world_preset", namespace + ":" + path.rsplit("/", 1)[-1]
    priority = ("worldgen/biome", "worldgen/structure") if biome else ()
    for kind in (*priority, "item", "block", "fluid", "entity_type", *REFERENCE_REGISTRIES):
        if f"{kind}:{tag}" in W.tags:
            return kind, tag
    return ("worldgen/biome" if biome else "item"), tag


def read_tags(roots):
    for _, r in roots:
        d = r / "data"
        if not d.is_dir():
            continue
        for nsd in d.iterdir():
            for reg in ("item", "block", "entity_type", "fluid", "items", "blocks", *REFERENCE_REGISTRIES):
                directory = nsd / "tinkering" if reg == "materials" else nsd
                td = directory / "tags" / reg
                if not td.is_dir():
                    continue
                kind = reg.rstrip("s") if reg in ("items", "blocks") else reg
                for f in td.rglob("*.json"):
                    if kind != reg and (td.parent / kind / f.relative_to(td)).is_file():
                        continue
                    j = jload(f) or {}
                    tag = f"{nsd.name}:{f.relative_to(td).with_suffix('').as_posix()}"
                    key = f"{kind}:{tag}"
                    RI.merge_tag(W.tags[key], j, optional_member(key))


def tag_members(tag: str, kind="item", seen=None) -> list[str]:
    seen = seen or set()
    if (kind, tag) in seen:
        return []
    seen.add((kind, tag))
    out = []
    for v in sorted(W.tags.get(f"{kind}:{tag}", ())):
        if v.startswith("#"):
            out += tag_members(full(v[1:]), kind, seen)
        else:
            out.append(full(v))
    if not out and kind == "item" and f"item:{tag}" not in W.tags:
        out = tag_members(tag, "block", seen)
    if kind in ("item", "block", "entity_type"):
        out = [rid for rid in out if rid not in W.unavailable]
    return list(dict.fromkeys(out))


# ---------------------------------------------------------------- recipes

STATION_NAMES = {
    "tconstruct:tool_building": "Tinker Station", "tconstruct:part_builder": "Part Builder (Wood)",
    "minecraft:crafting_shaped": "Crafting grid", "minecraft:crafting_shapeless": "Crafting grid",
    "minecraft:smoking": "Smoking Station",
    "twilightforest:drying": "Drying Rack",
    "minecraft:campfire_cooking": "Campfire", "minecraft:stonecutting": "Mason Table",
    "minecraft:smithing_transform": "Gunsmith’s Vise", "minecraft:smithing_trim": "Crafting Stump",
}
SKIP_RECIPE_TYPES = {"minecraft:crafting_special_", "neoforge:conditional"}


def slot_from(ing) -> dict | None:
    """One ingredient slot: {'o': [ids], 'tag': '...', 'n': count, 'fl': fluid}."""
    if ing is None:
        return None
    if isinstance(ing, list):
        return RM.alternatives([slot for x in ing if (slot := slot_from(x))])
    if isinstance(ing, str):
        # Vehicle assembly serializes counts as "4 minecraft:redstone"
        # or "8 #c:glass_panes". Only the second token is the ID.
        if counted := re.fullmatch(r"([1-9]\d*)\s+(#?[a-z0-9_.-]+:[a-z0-9_./-]+)", ing):
            return {**slot_from(counted[2]), "n": int(counted[1])}
        if ing.startswith("#"):
            return {"tag": full(ing[1:]), "o": tag_members(full(ing[1:]))}
        return {"o": [full(ing)]}
    if not isinstance(ing, dict):
        return None
    n = ing.get("count") or ing.get("amount")
    kind = ing.get("type")
    inner = ing.get("ingredient") or ing.get("basePredicate") or ing.get("match")
    if kind in ("neoforge:compound", "neoforge:intersection"):
        parts = [slot_from(x) for x in ing.get("children", [])]
        s = RM.alternatives([s for s in parts if s], intersect=kind.endswith(":intersection"))
    elif kind == "neoforge:difference":
        s = slot_from(ing.get("base"))
        omit = slot_from(ing.get("subtracted")) or {}
        # Subtracting a stack with a required component (e.g. salted
        # flesh) still admits the plain stack of the same item.
        if s and (not omit.get("variant") or omit["variant"] == s.get("variant")):
            s["o"] = [o for o in s["o"] if o not in omit.get("o", ())]
    elif ("fluid" in ing or "fluid_tag" in ing or kind == "immersiveengineering:fluid_stack"
          or ("amount" in ing and (kind == "neoforge:tag" or "id" in ing))):
        s = RM.fluid_slot(ing, tag_members)
        if s and "id" in ing and "amount" in ing:
            # The ledger also keys these liquids by ID. Keep their existing
            # recipe articles and URLs while measuring them in millibuckets.
            s["o"] = [full(ing["id"])]
    elif inner and not ("item" in ing or "tag" in ing or "id" in ing):
        s = slot_from(inner)
    elif "tag" in ing:
        key = full(ing["tag"].lstrip("#"))
        s = {"tag": key, "o": tag_members(key)}
    elif "item" in ing:
        s = slot_from(ing["item"]) if not isinstance(ing["item"], str) else {"o": [full(ing["item"])]}
    elif "items" in ing and isinstance(ing["items"], (list, str)):
        s = slot_from(ing["items"])
    elif "id" in ing and isinstance(ing["id"], str):
        s = {"o": [full(ing["id"])]}
    elif "fluidName" in ing:
        s = {"fl": full(ing["fluidName"])}
    else:
        return None
    if s is None:
        return None
    if isinstance(ing.get("components"), dict) and (variant := RM.component_key(ing["components"])):
        s["variant"] = variant
    if isinstance(n, (int, float)) and n > 0 and (n != 1 or "fl" in s):
        s["n"] = n
    return s


def results_from(j: dict) -> list[dict]:
    out = []
    # CelesTech writes its recipes in Spanish: "salida"/"salidas"/"resultado" (#1071)
    for key in ("result", "results", "output", "outputs", "itemOutput", "fluidOutput", "fluidOutputs",
                "salida", "salidas", "resultado"):
        v = j.get(key)
        if v is None:
            continue
        for x in (v if isinstance(v, list) else [v]):
            s = slot_from(x)
            if s:
                if isinstance(x, dict) and "chance" in x:
                    s["ch"] = x["chance"]
                out.append(s)
    return out


def add_recipe(rid: str, j: dict, mod: str, into: list | None = None):
    rtype = full(j.get("type", "")) if j.get("type") else ""
    if not rtype or any(rtype.startswith(s) for s in SKIP_RECIPE_TYPES) or "trim" in rtype:
        return
    if ns_of(rtype) not in loaded_mods():
        return  # compat recipes for machines of mods that are not in the pack (MODS alone misses most jars' mods, #1071)
    r = {"id": rid, "ty": rtype, "m": mod}
    station = STATION_NAMES.get(rtype)
    if not station:
        station = pretty(path_of(rtype))
        if ns_of(rtype) not in ("minecraft",):
            station = f"{MODS.get(ns_of(rtype), {}).get('short', pretty(ns_of(rtype)))} {station}"
    r["st"] = station
    ins: list[dict] = []
    if j.get("pattern") and isinstance(j.get("key"), dict):  # any shaped grid: vanilla's, Exile Core's, a mod's (#1071)
        key = {k: slot_from(v) for k, v in (j.get("key") or {}).items()}
        pat = j.get("pattern", [])
        grid = []
        for row in pat:
            grid.append([key.get(ch) if ch != " " else None for ch in row])
        r["g"] = grid
        counts: dict[str, int] = defaultdict(int)
        for row in pat:
            for ch in row:
                if ch != " ":
                    counts[ch] += 1
        for ch, c in counts.items():
            s = key.get(ch)
            if s:
                s = dict(s)
                s["n"] = c * s.get("n", 1)
                ins.append(s)
    else:
        # also Ars' apparatus and imbuement (reagent + pedestal items), Goety's rituals (activation item) and AE2's
        # inscriber (ingredients as top/middle/bottom), so magic and ME parts get makeups from their recipes (#1071)
        for k in ("ingredients", "ingredient", "input", "inputs", "base", "addition", "template", "fluidInput", "fluidInputs",
                  "itemInput", "reagent", "pedestalItems", "activation_item", "entradas", "fluidos_entrada"):
            v = j.get(k)
            if v is None:
                continue
            if k == "ingredients" and isinstance(v, dict) and not any(x in v for x in ("item", "tag", "fluid")):
                if rtype == "ae2:inscriber":
                    for position, ingredient in v.items():
                        if part := slot_from(ingredient):
                            if j.get("mode") == "inscribe" and position in ("top", "bottom"):
                                part["tool"] = True
                            ins.append(part)
                    continue
                v = list(v.values())
            if k in ("ingredients", "inputs", "fluidInputs", "pedestalItems", "entradas", "fluidos_entrada") and isinstance(v, list):
                # The same tag ID can name a solid and a fluid. The serializer
                # determines the registry, even when all it writes is "tag".
                fluid = k in ("fluidos_entrada", "fluidInputs") or (k == "inputs" and rtype == "tconstruct:alloy")
                for x in v:
                    s = RM.fluid_slot(x, tag_members) if fluid and isinstance(x, dict) else slot_from(x)
                    if s:
                        RM.apply_slot_roles(j, k, x, s)
                        ins.append(s)
            else:
                s = slot_from(v)
                if s:
                    RM.apply_slot_roles(j, k, v, s)
                    ins.append(s)
        if rtype == "create:deploying" and j.get("keep_held_item") and len(ins) > 1:
            ins[1]["tool"] = True
        ins.extend(RM.extra_inputs(j, slot_from, tag_members))
        # Create's sequenced assembly: what each step adds goes in too (the transitional item is the base, not a part),
        # once per loop (#1071)
        trans = slot_from(j.get("transitional_item") or j.get("transitionalItem")) or {}
        for step in j.get("sequence") or []:
            for x in (step.get("ingredients") or [])[1:] if isinstance(step, dict) else []:
                sl = slot_from(x)
                if not sl or (trans.get("o") and sl.get("o") == trans["o"]):
                    continue
                if step.get("keep_held_item"):
                    sl["tool"] = True
                elif j.get("loops", 1) > 1:
                    sl["n"] = sl.get("n", 1) * j["loops"]
                ins.append(sl)
        # merge repeats (four amethyst slots -> amethyst x4)
        merged: list[dict] = []
        for s in ins:
            hit = next((m for m in merged if all(m.get(k) == s.get(k)
                        for k in ("o", "tag", "tags", "direct", "fl", "tool", "all", "variant"))), None)
            if hit and "fl" not in s:
                hit["n"] = hit.get("n", 1) + s.get("n", 1)
            else:
                merged.append(dict(s))
        ins = merged
    outs = results_from(j)
    if not outs or not ins:
        return
    # The bundled industry addon also includes recipes for older Apotheosis
    # releases. Its compatibility flag tests the mod, not these retired IDs.
    if mod == "create_enchantment_industry" and W.jar_mods and legacy_material(ins):
        return
    r["in"], r["out"] = ins, outs
    for k in ("time", "cookingtime", "processingTime", "duration", "filter_time"):
        if j.get(k):
            r["time"] = j[k]
            break
    (W.recipes if into is None else into).append(r)


def legacy_material(inputs: list[dict]) -> bool:
    for slot in inputs:
        options = slot.get("o", [])
        if len(options) == 1 and not slot.get("tag") and not slot.get("tags"):
            key = options[0]
            if re.fullmatch(r"apotheosis:(common|uncommon|rare|epic|mythic)_material", key) and not registered(key):
                return True
    return False


def installed_mods() -> set[str]:
    """The loader tests declared mod IDs, not namespaces that include compatibility files."""
    return W.local_mods | set(W.jar_mods) | JD.ALWAYS


def loaded_mods() -> set[str]:
    # A serializer or data registry may live in a different namespace from its provider.
    return W.jar_ns | installed_mods() | set(MODS)


def loads(j: dict) -> bool:
    """Would this data file load in the pack? With no jars read, only neoforge:false counts (mods are unknown)."""
    if not W.jar_ns:
        return not any(isinstance(c, dict) and c.get("type") == "neoforge:false" for c in j.get("neoforge:conditions") or [])
    return JD.conditions_pass(j, installed_mods(), registered, lambda key: bool(tag_members(full(key))))


def usable_recipe(row: dict) -> bool:
    """A required empty tag has no possible input. Keep usable unions and partial data imports."""
    if not W.jar_mods:
        return True
    for slot in row["in"]:
        if slot.get("tag") and not slot.get("o"):
            return False
        if slot.get("ft") and not slot.get("fo"):
            return False
    return True


def station_recipes(roots):
    """Preserve existing URLs while allowing multiple packs to contribute to a station."""
    for root in sorted(set(roots)):
        for row in RM.station_bills(slot_from, root):
            if root != RM.EXILE:
                row["id"] = row["id"].replace("station:", "station:" + root.parent.name + "/", 1)
            yield row


def read_recipes(roots, gson: Path | None = None):
    """The mods' recipes (from their jars) under the repository's: a data pack file of the same id replaces one,
    and the empty files that remove a recipe have no type, so add_recipe skips them."""
    seen: dict[str, tuple[Path | dict, str]] = {rid: (j, ns) for rid, j, ns in W.jar_recipes}
    for mod, r in roots:
        d = r / "data"
        if not d.is_dir():
            continue
        for nsd in d.iterdir():
            for definition in (nsd / "tinkering/tool_definitions").glob("*.json"):
                W.tool_parts[f"{nsd.name}:{definition.stem}"] = RM.tool_parts(jload(definition) or {})
            for rd in (nsd / "recipes", nsd / "recipe"):
                if not rd.is_dir():
                    continue
                for f in rd.rglob("*.json"):
                    rid = f"{nsd.name}:{f.relative_to(rd).with_suffix('').as_posix()}"
                    seen[rid] = (f, nsd.name)  # later roots (neoforge) win over common
    rules = recipe_rules.load(loaded_mods=installed_mods() if W.jar_ns else None)
    raw = {}
    for rid, (f, ns) in sorted(seen.items()):
        row = f if isinstance(f, dict) else jload(f)
        if not isinstance(row, dict) or not row.get("type") or rules.removes_by_id(rid) or not loads(row):
            continue
        if row.get("type") == "neoforge:conditional" and row.get("recipes"):
            row = next((x.get("recipe", {}) for x in row["recipes"] if loads(x)), {})
        raw[rid] = row
    if gson:
        registered_ids = W.blockstates | {k.replace(":item/", ":") for k in W.models if ":item/" in k}
        raw = RI.replay(raw, registered_ids, gson)
    rules.drop(raw)
    if gson:
        # Same swaps and slot roles as the progression checker, after the fitted bills.
        import ingredient_rewrite
        from world import IN_KEYS, OUT_KEYS
        ingredient_rewrite.Rewriter(registered_ids, tag_members, OUT_KEYS, IN_KEYS).all(raw)
    RM.tool_bills(raw, W.tool_parts)
    W.material_samples = inventory_art.material_samples(raw.values(), tag_members, registered)
    for rid, j in sorted(raw.items()):
        try:
            add_recipe(rid, j, ns_of(rid))
        except Exception as e:  # odd recipe shapes should not stop the build
            WARN.append(f"recipe {rid}: {e!r}")
    if any(r.get("type") == "exile_core:pelt_salting" for r in raw.values()):
        W.recipes.extend(RM.salt_bills(W.recipes, tag_members, registered))


# ---------------------------------------------------------------- loot tables

def _bounds(c) -> tuple[float, float] | None:
    """A loot number provider's range: a constant, uniform {min, max} (each maybe a provider) or binomial {n, p}."""
    if isinstance(c, (int, float)):
        return c, c
    if isinstance(c, dict):
        if "value" in c:
            return _bounds(c["value"])
        if "min" in c and "max" in c:
            lo, hi = _bounds(c["min"]), _bounds(c["max"])
            return (lo[0], hi[1]) if lo and hi else None
        if "n" in c:
            n = _bounds(c["n"])
            return (0, n[1]) if n else None
    return None


def count_text(fns) -> str:
    for fn in fns or []:
        if isinstance(fn, dict) and full(fn.get("function", "")) == "minecraft:set_count":
            b = _bounds(fn.get("count"))
            if b:
                return str(int(b[0])) if b[0] == b[1] else f"{int(b[0])}–{int(b[1])}"
    return "1"


def loot_entries(table: dict) -> list[dict]:
    """Flatten a loot table into [{'id', 'n', 'p'}] with per-roll chance."""
    out = []

    def walk(entries, share, rolls):
        tw = sum(e.get("weight", 1) for e in entries if e.get("type") not in ("minecraft:alternatives",)) or 1
        for e in entries:
            t = full(e.get("type", "minecraft:item"))
            p = share * e.get("weight", 1) / tw
            for c in e.get("conditions", []) or []:
                if full(c.get("condition", "")) in ("minecraft:random_chance", "minecraft:random_chance_with_enchanted_bonus"):
                    ch = c.get("chance", c.get("unenchanted_chance", 1))
                    p *= ch if isinstance(ch, (int, float)) else 1
            if t == "minecraft:item":
                out.append({"id": full(e["name"]), "n": count_text(e.get("functions")), "p": round(p, 4), "r": rolls})
            elif t == "minecraft:tag":
                for m in tag_members(e["name"])[:1]:
                    out.append({"id": m, "n": count_text(e.get("functions")), "p": round(p, 4), "r": rolls})
            elif t in ("minecraft:alternatives", "minecraft:group", "minecraft:sequence"):
                walk(e.get("children", []), p if t != "minecraft:alternatives" else share, rolls)

    for pool in table.get("pools", []):
        rolls = pool.get("rolls", 1)
        if isinstance(rolls, dict):
            rolls = f"{int(rolls.get('min', 1))}–{int(rolls.get('max', 1))}"
        walk(pool.get("entries", []), 1.0, rolls)
    return out


def read_loot(roots):
    """The mods' loot tables (from their jars) under the repository's, one table per id: a data pack replaces it."""
    tables: dict[tuple[str, str], Path | dict] = dict(W.jar_loot)
    for mod, r in roots:
        d = r / "data"
        if not d.is_dir():
            continue
        for nsd in d.iterdir():
            for ld in (nsd / "loot_table", nsd / "loot_tables"):
                if ld.is_dir():
                    for f in ld.rglob("*.json"):
                        tables[(nsd.name, f.relative_to(ld).with_suffix("").as_posix())] = f
    for (ns, rel), f in sorted(tables.items()):
        kind, _, rest = rel.partition("/")
        j = (f if isinstance(f, dict) else jload(f)) or {}
        if not loads(j):
            continue
        try:
            entries = loot_entries(j)
        except (KeyError, TypeError, ValueError, AttributeError) as e:  # an odd table must not stop the build
            WARN.append(f"loot {ns}:{rel}: {e!r}")
            continue
        if not entries:
            continue
        src_id = f"{ns}:{rest}"
        if kind == "blocks":
            if all(e["id"] == src_id for e in entries):
                continue  # drops itself: nothing to say
            p = W.item_page(src_id, "block")
            p.setdefault("drops", []).extend(entries)
            for e in entries:
                W.item_page(e["id"]).setdefault("from", []).append(["Mined from", src_id])
        elif kind == "entities":
            p = W.item_page(src_id, "mob")
            p["drops"] = entries
            for e in entries:
                W.item_page(e["id"]).setdefault("from", []).append(["Dropped by", src_id])
        elif kind == "chests":
            title = pretty(rest) + " chest"
            key = f"chest:{ns}:{rest}"
            p = W.page(key, t=title, k="chest", m=ns)
            p["drops"] = entries
            p["cat"].add("Loot chests")
            for e in entries:
                W.item_page(e["id"]).setdefault("from", []).append(["Found in", key])


# ---------------------------------------------------------------- Exile data

def exile_dirs(name: str) -> list[Path]:
    out = []
    for _, r in ALL_ROOTS:
        d = r / "data"
        if d.is_dir():
            for nsd in d.iterdir():
                p = nsd / "exile" / name
                if p.is_dir():
                    out.append(p)
    return out


def skill_amount(at99):
    # Counts and shares follow the same convention as the Ledger and /exile skill.
    return f"+{at99:g}" if at99 >= 2 else f"{at99:.0%}"


def read_skills():
    tables = [jload(f) or {} for d in exile_dirs("skills") for f in sorted(d.glob("*.json"))]
    over = {s: j["skill"] for j in tables for g in j.get("groups", []) for s in g["skills"]}   # skill -> superskill
    xp_by_skill: dict[str, list] = defaultdict(list)
    for d in exile_dirs("skill_xp"):
        for f in sorted(d.glob("*.json")):
            j = jload(f) or {}
            sk = j.get("skill")
            for k, v in (j.get("entries") or {}).items():
                if isinstance(v, dict) and sk:
                    xp_by_skill[v.get("skill", sk)].append((k, v, f.stem))
            if not sk:
                for k, v in j.items():
                    if isinstance(v, dict) and v.get("skill"):
                        xp_by_skill[v["skill"]].append((k, v, f.stem))
    for j in tables:
        if j.get("skill"):
            sid = j["skill"]
            name = j.get("root", {}).get("name") or pretty(sid)
            above = over.get(sid)
            sub = pretty(above) if above else ("Superskill" if j.get("groups") else "Bonus skill")
            p = W.page(f"skill:{sid}", t=name, k="skill", m="exile_core", sub=sub)
            p["s"] = symbols.gui(f"ledger/skill/{sid}")
            p["skill_data"] = j
            p["cat"].add(f"{sub} skills" if above else f"{sub}s")
            if above:
                W.add_ib(p, "Superskill", symbols.mark(f"ledger/skill/{above}") + W.link(f"skill:{above}", sub))
            W.add_ib(p, "Trained by", esc(j.get("trained_by", "")))
            W.add_ib(p, "Stations", esc(j.get("stations", "")))
            W.add_ib(p, "Levels", "1–99")
            blurb = W.lang.get(f"exile_core.skill_blurb.{sid}", j.get("trained_by", ""))
            p["d"] = f"<p>{esc(blurb)}</p>"
            if j.get("groups"):
                rows = "".join(f"<tr><th>{esc(g['name'])}</th><td>{', '.join(symbols.mark('ledger/skill/' + s) + W.link(f'skill:{s}', pretty(s)) for s in g['skills'])}</td></tr>" for g in j["groups"])
                W.add_sec(p, "Skills under it", f"<p>Your XP here is the average XP of all skills in this group. A Legendary skill counts as level 99.</p><div class='tw'><table class='wt'><tbody>{rows}</tbody></table></div>")
            active = [b for b in j.get("bonuses", []) if "pending" not in b]
            if active:
                rows = "".join(f"<tr><td>{symbols.mark('bonus/' + sid + '/' + b['stat'].split('.')[-1])}"
                               f"{esc(b['text'])}</td><td class='num'>{skill_amount(b['at99'])}</td></tr>" for b in active)
                W.add_sec(p, "Flat bonuses", f"<p>These bonuses grow automatically from zero at level 1. Gear can raise them beyond the values shown at level 99.</p><div class='tw'><table class='wt'><thead><tr><th>Bonus</th><th>At 99</th></tr></thead><tbody>{rows}</tbody></table></div>")
            if j.get("unlocks"):
                rows = "".join(f"<tr><td class='num'>{u.get('level')}</td><td>{esc(u.get('text'))}</td></tr>" for u in j["unlocks"])
                W.add_sec(p, "Fixed unlocks", f"<div class='tw'><table class='wt'><thead><tr><th>Level</th><th>Unlocks</th></tr></thead><tbody>{rows}</tbody></table></div>")
            branches = j.get("branches", [])
            if branches:
                head = "".join(f"<th>{esc(b['name'])}</th>" for b in branches)
                levels = sorted({n.get("level") for b in branches for n in b.get("nodes", [])})
                body = ""
                for lv in levels:
                    cells = ""
                    for b in branches:
                        n = next((n for n in b.get("nodes", []) if n.get("level") == lv), None)
                        cells += f"<td>{W.link(f'perk:{sid}:{n['id']}', n['name'])}<div class='sub'>{esc(n['text'])}</div></td>" if n else "<td></td>"
                    body += f"<tr><th class='num'>{lv}</th>{cells}</tr>"
                W.add_sec(p, "Perk constellation", f"<p>Each branch spends perk points from the character level. A node needs the skill level shown.</p><div class='tw'><table class='wt perks'><thead><tr><th>Level</th>{head}</tr></thead><tbody>{body}</tbody></table></div>")
                for b in branches:
                    for n in b.get("nodes", []):
                        pk = W.page(f"perk:{sid}:{n['id']}", t=n["name"], k="perk", m="exile_core", sub=b["name"])
                        pk["s"] = symbols.gui("perk/" + sid + "/" + n["id"])
                        pk["skill"] = f"skill:{sid}"
                        W.add_ib(pk, "Skill", W.link(f"skill:{sid}", name))
                        W.add_ib(pk, "Branch", esc(b["name"]))
                        W.add_ib(pk, "Skill level", str(n.get("level")))
                        cap = n.get("level") == max(x.get("level", 0) for x in b.get("nodes", []))
                        if cap:
                            W.add_ib(pk, "Node", "Capstone")
                        pk["d"] = f"<p><b>{esc(n['name'])}</b> is a perk in the <b>{esc(b['name'])}</b> branch of {W.link(f'skill:{sid}', name)}, open from skill level {n.get('level')}. Effect: {esc(n['text'])}.</p>"
                        pk["cat"].update({f"{name} perks", "Capstone perks"} if cap else {f"{name} perks"})
                        pk["nav"] = f"skill:{sid}"
            xp = xp_by_skill.get(sid)
            if xp:
                p["xp_examples"] = xp[:8]
                rows = ""
                for k, v, src in xp[:80]:
                    what = (W.link_tag(k) if k.startswith("#") else W.ilink(k))
                    rows += f"<tr><td>{what}</td><td class='num'>{v.get('xp', '')}</td><td class='num'>{v.get('calories', '')}</td><td>{esc(MODS.get(src, {}).get('name', pretty(src)))}</td></tr>"
                W.add_sec(p, "How it earns XP", f"<div class='tw'><table class='wt'><thead><tr><th>Action on</th><th>XP</th><th>Calories</th><th>Data</th></tr></thead><tbody>{rows}</tbody></table></div>")
    for d in exile_dirs("feats"):
        for f in d.glob("*.json"):
            for ft in (jload(f) or {}).get("feats", []):
                p = W.page(f"feat:{ft['id']}", t=ft["name"], k="feat", m="exile_core")
                p["s"] = symbols.gui(f"perk/{ft['id']}")
                p["d"] = f"<p><b>{esc(ft['name'])}</b> is a feat, picked at every tenth character level. {esc(ft['text'])}.</p>"
                W.add_ib(p, "Gained", "Every 10th character level")
    for d in exile_dirs("backgrounds"):
        for f in d.glob("*.json"):
            for b in (jload(f) or {}).get("backgrounds", []):
                p = W.page(f"background:{b['id']}", t=b["name"], k="background", m="exile_core")
                p["s"] = symbols.gui(f"background/{b['id']}")
                skills = [symbols.mark(f"ledger/skill/{s}") + W.link(f"skill:{s}", pretty(s)) for s in b.get("head_start", [])]
                W.add_ib(p, "Head Start", ", ".join(skills))
                for label, field, directory in (("Trait", "boon", "perk"), ("Flaw", "flaw", "flaw")):
                    text = b.get("trait_text" if field == "boon" else "flaw_text", "")
                    if text:
                        art = symbols.mark(f"{directory}/{b[field]}") if b.get(field) else ""
                        W.add_ib(p, label, art + esc(text))
                if kit := b.get("kit_text"):
                    p["d"] = f"<p>As a {esc(b['name'])}, you start with {esc(kit.rstrip('.'))}.</p>"


def link_tag(tag: str) -> str:
    t = tag.lstrip("#")
    return f"\u0005#{t}\u0006"


W.link_tag = link_tag  # type: ignore[attr-defined]


def read_food():
    for d in exile_dirs("foods"):
        for f in sorted(d.glob("*.json")):
            for rid, v in (jload(f) or {}).items():
                if not isinstance(v, dict) or ":" not in rid:
                    continue
                p = W.item_page(rid, "food")
                p["k"] = "food"
                p["food"] = v
                p["cat"].add(f"{pretty(v.get('tier', 'food'))} food")
                if v.get("group"):
                    p["cat"].add(f"Food: {v['group']}")
    for d in exile_dirs("kitchen_recipes"):
        for f in sorted(d.glob("*.json")):
            for rid, v in (jload(f) or {}).items():
                if not isinstance(v, dict):
                    continue
                ins = [slot_from({**x, "count": x.get("count", 1)}) for x in v.get("ingredients", []) if isinstance(x, dict)]  # an item or a tag
                needs = v.get("needs", [])
                W.recipes.append({"id": f"kitchen:{rid}", "ty": "exile_core:kitchen", "m": "exile_core",
                                  "st": "Kitchen: " + " + ".join(pretty(n) for n in needs) if needs else "Kitchen",
                                  "in": [s for s in ins if s], "out": [{"o": [full(rid)], **({"n": v["count"]} if v.get("count") else {})}],
                                  **({"time": f"{v['seconds']} s"} if v.get("seconds") else {})})


def first_sprite(candidates):
    for rid in candidates:
        if sprite := sprite_for(rid):
            return sprite
    return None


def read_alchemy(reference: bool = False):
    ingredients = {}
    for d in exile_dirs("alchemy_ingredients"):
        for f in d.glob("*.json"):
            ingredients.update((jload(f) or {}).get("ingredients", {}))
    for iid, v in ingredients.items():
        p = W.page(f"ingredient:{iid}", t=pretty(iid), k="ingredient", m="exile_core")
        p["auto_t"] = True
        p["alch"] = v
        items = v.get("items", [])
        if items:
            W.add_ib(p, "Add to the Cauldron", ", ".join(W.ilink(i) for i in items))
            # A reagent may be any member of a tag, or the first of several
            # alternatives. The full predicate stays on its article.
            accepted = (rid for item in items for rid in
                        (tag_members(item[1:]) if item.startswith("#") else [item]))
            sources = list(accepted)
            p["s"] = first_sprite(sources)
            p["pictured"] = next((W.drawn_as[rid] for rid in sources if rid in W.drawn_as), None)
        legs = v.get("path", [])
        if legs:
            p["path"] = legs
    effects = {}
    for d in exile_dirs("alchemy_effects"):
        for f in d.glob("*.json"):
            effects.update((jload(f) or {}).get("effects", {}))
    groups: dict[str, list] = defaultdict(list)
    for eid, v in effects.items():
        base = re.sub(r"_\d+$", "", eid)
        groups[base].append((eid, v))
    for base, tiers in groups.items():
        tiers.sort(key=lambda t: (t[1].get("act", 0), t[0]))
        kind = tiers[0][1].get("kind", "brew")
        p = W.page(f"potion:{base}", t=pretty(base), k="potion", m="exile_core", sub=pretty(kind))
        p["auto_t"] = True
        # The first available tier represents a family. Each row has the
        # tint of its own effect, which can differ from tier to tier.
        bottles = {eid: brew_art.bottle(eid, sprite_for("exile_core:" + v["kind"]), W.tex)
                   for eid, v in tiers if v.get("kind") in ("flask", "draught", "coating")}
        p["s"] = bottles.get(tiers[0][0])
        p["brews"] = {W.lang.get(f"exile_core.alchemy.effect.{eid}", pretty(eid)): sp["i"]
                      for eid, sp in bottles.items() if sp}
        p["cat"].add(f"{pretty(kind)}s")
        acts = [v.get("act") for _, v in tiers if isinstance(v.get("act"), int)]
        if acts:
            p["a"] = min(acts)
        ings = list(dict.fromkeys(i for _, v in tiers for i in v.get("ingredients", [])))
        if reference:
            W.add_ib(p, "Kind", esc(pretty(kind)))
        else:
            desc = gameplay_text(W.lang.get(f"exile_core.alchemy.effect.{tiers[0][0]}.desc", ""))
            if desc:
                p["d"] = f"<p>{esc(desc.rstrip('.'))}.</p>"
        W.add_ib(p, "Brewed at", W.link("exile_core:cauldron", "Cauldron"))
        if ings:
            if reference:
                W.add_ib(p, "Ingredients", ", ".join(W.link(f"ingredient:{i}", pretty(i)) for i in ings))
            for i in ings:
                ip = W.pages.get(f"ingredient:{i}")
                if ip is not None:
                    ip.setdefault("usedby", []).append(f"potion:{base}")
        skip = {"kind", "act", "ingredients"}
        cols = list(dict.fromkeys(k for _, v in tiers for k in v if k not in skip))
        if not reference:
            # The union of all tiers would tell a beginner to fetch four tiers of reagents.
            cols = [c for c in ("heal", "mana", "seconds", "charges", "hits", "wards") if c in cols]
        if len(tiers) > 1 or cols or ings:
            head = "<th>Brew</th><th>Act</th>" + ("" if reference else "<th>Ingredients</th>")
            head += "".join(f"<th>{esc(pretty(c))}</th>" for c in cols)
            body = ""
            for eid, v in tiers:
                name = W.lang.get(f"exile_core.alchemy.effect.{eid}", pretty(eid))
                act = W.link(f"act:{v.get('act')}", str(v.get("act", "")))
                file = p["brews"].get(name)
                symbol = f'<span data-symbol="{esc(file)}"></span>' if file else ""
                body += f"<tr><th scope='row'>{symbol}{esc(name)}</th><td class='num'>{act}</td>"
                if not reference:
                    links = [W.link(f"ingredient:{i}", pretty(i)) for i in v.get("ingredients", [])]
                    body += "<td>" + (", ".join(links) or "—") + "</td>"
                body += "".join(f"<td>{esc(fmt_val(v.get(c, '')))}</td>" for c in cols) + "</tr>"
            title = "Tiers" if reference else "Brewing" if len(tiers) == 1 else "Brewing by Tier"
            W.add_sec(p, title, f"<div class='tw'><table class='wt'><thead><tr>{head}</tr></thead><tbody>{body}</tbody></table></div>")
        p["nav"] = "potions"
    finishes = defaultdict(list)
    for d in exile_dirs("alchemy_finishes"):
        for f in sorted(d.glob("*.json")):
            for fid, items in (jload(f) or {}).get("finishes", {}).items():
                finishes[fid].extend(items)
    for fid, items in finishes.items():
        p = W.page(f"finish:{fid}", t=pretty(fid), k="potion", m="exile_core", sub="Finish")
        p["auto_t"] = True
        p["cat"].add("Finishes")
        p["s"] = first_sprite(items)
        W.add_ib(p, "Added with", " or ".join(W.ilink(i) for i in dict.fromkeys(items)))
        W.add_ib(p, "Applied at", W.link("exile_core:alchemy_bench", "Alchemy Bench"))
        p["d"] = "<p>Hold the brew in your main hand and one finishing ingredient in the other. Use the Alchemy Bench.</p>"
        p["nav"] = "potions"


def fmt_val(v):
    if isinstance(v, list):
        return ", ".join(fmt_val(x) for x in v)
    if isinstance(v, dict):
        return ", ".join(f"{pretty(k)} {fmt_val(x)}" for k, x in v.items())
    if isinstance(v, str) and ":" in v:
        return W.name(v)
    return v


def read_frontier():
    for d in exile_dirs("bestiary"):
        for f in sorted(d.glob("*.json")):
            j = jload(f) or {}
            eid = full(j.get("entity", f.stem))
            kind = "boss" if j.get("kind") == "boss" else "mob"
            p = W.item_page(eid, kind)
            p["k"] = kind
            if isinstance(j.get("act"), int):
                p["a"] = j["act"]
            p["best"] = j
            for h in j.get("habitat", []):
                hp = W.item_page(h, "biome") if h not in W.by_id else W.pages[W.by_id[h]]
                p.setdefault("hab", []).append(hp["key"])
                hp.setdefault("mobs", []).append(p["key"])
            lore = W.lang.get(j.get("lore", ""), "")
            if lore:
                p["d"] = f"<p>{esc(lore)}</p>"
            beh = W.lang.get(j.get("behaviour", ""), "")
            if beh:
                W.add_sec(p, "Behaviour", f"<p>{esc(beh)}</p>")
            if j.get("resistances"):
                W.add_ib(p, "Resists", ", ".join(esc(pretty(w)) for w in j["resistances"]))
            if j.get("weaknesses"):
                W.add_ib(p, "Weak to", ", ".join(esc(pretty(w)) for w in j["weaknesses"]))
            if j.get("tiers"):
                rows = ""
                for t in j["tiers"]:
                    need = f"{t.get('kills')} kill" + ("" if t.get("kills") == 1 else "s") + (f", Exploration {t['exploration']}" if t.get("exploration") else "")
                    rows += f"<tr><td>{esc(need)}</td><td>{esc(', '.join(pretty(x) for x in t.get('reveals', [])))}</td></tr>"
                W.add_sec(p, "Bestiary Entry", f"<p>Its bestiary page fills in as you hunt it.</p><div class='tw'><table class='wt'><thead><tr><th>Needs</th><th>Reveals</th></tr></thead><tbody>{rows}</tbody></table></div>")
    for d in exile_dirs("foundry_spawns"):
        for f in sorted(d.glob("*.json")):
            j = jload(f) or {}
            place = W.page("place:sunken_foundry_" + f.stem, t=f"Sunken Foundry ({f.stem} halls)", k="biome", m="exile_frontier", sub="Dungeon floor")
            tot = sum(g.get("weight", 1) for g in j.get("guardians", [])) or 1
            rows = ""
            for g in j.get("guardians", []):
                mp = W.item_page(g["entity"], "mob")
                mp["k"] = "mob" if mp["k"] in ("item", "block") else mp["k"]
                mp.setdefault("hab", []).append(place["key"])
                rows += f"<tr><td>{W.link(mp['key'])}</td><td class='num'>{round(100 * g.get('weight', 1) / tot)}%</td></tr>"
            W.add_sec(place, "Guardians", f"<p>The Foundry's own spawner is the only source of monsters here.</p><div class='tw'><table class='wt'><thead><tr><th>Mob</th><th>Share</th></tr></thead><tbody>{rows}</tbody></table></div>")
            place["a"] = 4 if f.stem == "deep" else 0
    for _, r in ALL_ROOTS:
        d = r / "data"
        if not d.is_dir():
            continue
        for nsd in d.iterdir():
            rd = nsd / "residents"
            if rd.is_dir():
                for f in sorted(rd.glob("*.json")):
                    read_resident(nsd.name, f)
            bd = nsd / "worldgen" / "biome"
            if bd.is_dir():
                for f in bd.glob("*.json"):
                    bid = f"{nsd.name}:{f.stem}"
                    p = W.item_page(bid, "biome")
                    p["k"] = "biome"
                    p["t"] = W.lang.get(f"biome.{nsd.name}.{f.stem}", pretty(f.stem))
                    j = jload(f) or {}
                    eff = j.get("effects", {})
                    p["biome"] = {"sky": eff.get("sky_color"), "fog": eff.get("fog_color"), "water": eff.get("water_color"),
                                  "grass": eff.get("grass_color"), "foliage": eff.get("foliage_color"),
                                  "temp": j.get("temperature"), "rain": j.get("downfall")}
                    feats = [x for step in j.get("features", []) for x in (step if isinstance(step, list) else [step])]
                    ours = [x for x in feats if isinstance(x, str) and not x.startswith("minecraft:")]
                    if ours:
                        W.add_sec(p, "Features", "<ul>" + "".join(f"<li>{esc(pretty(path_of(x)))}</li>" for x in ours) + "</ul>")
                    W.by_norm[norm(p["t"])] = p["key"]


def read_resident(ns: str, f: Path):
    j = jload(f) or {}
    name = j.get("name", pretty(f.stem))
    p = W.page(f"npc:{ns}:{f.stem}", t=name, k="npc", m=ns)
    W.by_norm[norm(name)] = p["key"]
    if block := j.get("work_block"):
        p["work_block"] = block
    tex = f"{ns}:face/{f.stem}"
    if tex not in W.tex and W.residents:
        person = f"{ns}:{f.stem}"
        slim = j.get("slim", sum(map(ord, person)) % 2 == 0)
        if skin := W.residents.face(person, slim, W.tex):
            W.tex[tex] = skin
            if person not in W.residents.people:
                p["pictured"] = "One possible appearance"
    if tex in W.tex:
        p["s"] = {"f": tex}
    if j.get("room"):
        W.add_ib(p, "Room", esc(pretty(j["room"])))
    if j.get("goods"):
        W.add_ib(p, "Goods", ", ".join(esc(pretty(g)) for g in j["goods"]))
    arr = j.get("arrival", {})
    if arr:
        if arr.get("kind") == "flag":
            flag = re.sub(r"[/:]", ".", arr["flag"])
            label = W.lang.get("exile_commons.arrival.flag." + flag)
            if label:
                W.add_ib(p, "Arrives when", esc(label))
        elif arr.get("type") == "player_has_item" or arr.get("kind") == "holding":
            W.add_ib(p, "Arrives when", "A player carries " + " or ".join(W.ilink(i) for i in arr.get("items", [])))
        elif arr.get("type"):
            W.add_ib(p, "Arrives when", esc(pretty(arr["type"])))
    trades = j.get("trades", [])
    if trades:
        rows = ""
        for t in trades:
            res = t.get("result", {})
            cost = t.get("cost", {})
            ex = t.get("extra_cost")
            costh = W.ilink(cost.get("items", ["?"])[0], cost.get("count", 1))
            if ex:
                costh += " + " + W.ilink(ex.get("items", ["?"])[0], ex.get("count", 1))
            rows += f"<tr><td>{W.ilink(res.get('items', ['?'])[0], res.get('count', 1))}</td><td>{costh}</td></tr>"
            for it in res.get("items", [])[:1]:
                W.item_page(it).setdefault("from", []).append(["Sold by", p["key"]])
        W.add_sec(p, "Shop", f"<div class='tw'><table class='wt'><thead><tr><th>Sells</th><th>Price</th></tr></thead><tbody>{rows}</tbody></table></div>")
    if j.get("lines"):
        W.add_sec(p, "Quotes", "".join(f"<blockquote>“{esc(l)}”</blockquote>" for l in j["lines"]))
        p["quotes"] = j["lines"]
    p["nav"] = "npcs"


def read_ores():
    for _, r in ALL_ROOTS:
        f = r / "data" / "exile_ores" / "ore_table.json"
        if not f.is_file():
            continue
        for o in (jload(f) or {}).get("ores", []):
            for b in o.get("blocks", []):
                p = W.item_page(b, "block")
                p.setdefault("a", o.get("act"))
                p["ore"] = o
                p["cat"].add("Ores")


def read_machine_xp():
    for d in exile_dirs("machine_xp"):
        for f in d.glob("*.json"):
            for rid, v in (jload(f) or {}).items():
                if isinstance(v, dict) and ":" in rid and rid in W.by_id:
                    W.pages[W.by_id[rid]].setdefault("mxp", v)


# ---------------------------------------------------------------- design tables

def read_player_progression():
    """Use the pack's act table and Reckoning Board instead of the design draft."""
    for folder in exile_dirs("townsfolk"):
        for path in sorted(folder.glob("*.json")):
            read_resident(folder.parent.parent.name, path)

    for act in declared_acts():
        key = f"act:{act.act}"
        name = W.lang.get(f"exile_core.act.{act.act}", act.name)
        ACT_NAMES[act.act] = name
        p = W.page(key, t=f"Act {act.act}: {name}, the {act.age}", k="act", a=act.act)
        W.by_norm[norm(f"act {act.act}")] = key
        W.add_ib(p, "Age", esc(act.age))
        # Parentheses in the gate column contain sourcing and editorial context.
        gate = act.row["Opens with"].split(" (", 1)[0]
        if act.act == 0:
            gate = "Wake in the Wake Hall"
        elif act.act == 1:
            gate = "First millstone batch on wind or water power"
        elif act.act == 9:
            gate = "Defeat the Ender Dragon to start the Second Starfall"
        W.add_ib(p, "Gate", esc(gate))
        W.add_ib(p, "Materials", esc(act.row["Materials"]))
        p["d"] = f"<p>{esc(name)} begins the {esc(act.age)}.</p>"

    order = 0
    for folder in exile_dirs("boss_ladder"):
        for path in sorted(folder.glob("*.json")):
            for rung in jload(path)["rungs"]:
                rid = rung["entity"]
                boss = W.pages.get(W.by_id.get(rid))
                if boss and boss["k"] in ("mob", "boss"):
                    order += 1
                    boss.update(k="boss", a=rung["act"], order=order)


def read_design_tables(doc: Doc):
    for t in CONF["tables"]:
        tb = doc.table(t["file"], t["heading"])
        if not tb:
            WARN.append(f"design table not found: {t['file']} / {t['heading']}")
            continue
        head, rows = tb
        tcol = head.index(t["title"]) if t["title"] in head else 0
        heading_act = first_int(t["heading"]) if re.search(r"Acts? \d", t["heading"]) else None
        for row in rows:
            if len(row) <= tcol:
                continue
            raw = html.unescape(row[tcol]).replace("\\", "")
            title = re.sub(r"\*\*|\*", "", raw)
            title = re.sub(r"\s*\([^)]*\)\s*", " ", title).strip()
            act = None
            if t["type"] == "act":
                n = first_int(title)
                if n is None:
                    continue
                ACT_NAMES[n] = re.sub(r"^\d+\s*", "", title)
                key = f"act:{n}"
                age = ACT_AGES.get(n)
                p = W.page(key, t=f"Act {n}: {ACT_NAMES[n]}" + (f", the {age}" if age else ""), k="act", a=n)
                if age:
                    W.add_ib(p, "Age", esc(age))
                W.by_norm[norm(f"act {n}")] = key
            else:
                if not title or len(title) > 80:
                    continue
                for sub in [s.strip() for s in re.split(r",\s+| and (?=[A-Z])", title)] if t["type"] == "species" and "," in title else [title]:
                    pass
                p = W.find(title)
                if p is None or (p["k"] not in (t["type"], "item", "block", "mob") and not (t["type"] == "boss" and p["k"] == "mob")):
                    key = f"{t['type']}:{slugify(title)}"
                    p = W.page(key, t=title, k=t["type"])
                else:
                    if t["type"] == "boss":
                        p["k"] = "boss"
                    if p.get("auto_t"):
                        p["t"] = title[:1].upper() + title[1:]
                        p.pop("auto_t")
            if t.get("sub"):
                p.setdefault("sub", t["sub"])
            if t.get("region"):
                W.add_ib(p, "Region", esc(t["region"]))
            p["src"].add(f"{t['file']}#{t['heading']}")
            for ci, h in enumerate(head):
                if ci == tcol or ci >= len(row) or h in t.get("drop", []):
                    continue
                val = row[ci].strip()
                if not val or val in ("-", "—"):
                    continue
                if h.lower() in ("act", "acts", "order"):
                    n = first_int(val)
                    if t["type"] == "boss" and h == "Order":
                        p["order"] = n
                        continue
                    if n is not None:
                        act = n
                    W.add_ib(p, "Act", val if n is None else W.link(f"act:{n}", val))
                    continue
                if h.lower() == "kind" and t["type"] == "species":
                    p["sub"] = html.unescape(val)
                W.add_ib(p, html.unescape(h), "\u0007" + md_inline(val))
            if act is None:
                act = t.get("act", heading_act)
            if t["type"] == "act":
                act = p["a"]
            if act is not None and p.get("a") is None:
                p["a"] = act
            if t["type"] == "boss" and p.get("order") is not None:
                p["a"] = BOSS_ACT.get(p["order"], p.get("a"))
            if not p.get("d"):
                p["d"] = ""
            p.setdefault("mod_hint", "design")


BOSS_ACT = {1: 1, 2: 2, 3: 3, 4: 4, 5: 5, 6: 6, 7: 7, 8: 8, 9: 9, 10: 11}


# ---------------------------------------------------------------- ledger and pack

LEDGER_ROOT: Path = ROOT


def ledger_station(st: str) -> str:
    if not st:
        return ""
    if ":" in st:
        ns, pth = st.split(":", 1)
        if ns != "exile" and (f"block.{ns}.{pth}" in W.lang or f"{ns}:{pth}" in W.by_id):
            return st  # station_link resolves the ID after the page and item indexes exist
        return pretty(pth)
    return st


# Keep established lookup names even when no installed jar supplies its display name.
# The destination is a current article or guide, matching the progression ledger.
EQUIVALENTS = {
    "betterdeserttemples": ("YUNG's Better Desert Temples", "structure:exile_wilderness:reliquary", "Reliquary"),
    "betterstrongholds": ("YUNG's Better Strongholds", "structure:exile_wilderness:sealed_gate", "Sealed Gate"),
    "betterwitchhuts": ("YUNG's Better Witch Huts", "exile_wilderness:hedge_hut", "Hedge Hut"),
    "create_mixed_casing": ("Create: Mixed Casing", "mod:createcasing", "Create Encased"),
    "create_sa": ("Create Stuff & Additions", "guide-gear", "Gear and Forging"),
    "create_stats": ("Create: Stats & Power", "create:display_board", "Display Board"),
    "create_wooden_sails": ("Create Wooden Sails", "create:white_sail", "Windmill Sail"),
}


def mod_name(ns: str) -> str:
    return MODS.get(ns, {}).get("name") or W.jar_mods.get(ns) or LEDGER_MODS.get(ns) or pretty(ns)


LEDGER_MODS: dict[str, str] = {}


def guide_ledger_rows(entries, family, wanted):
    """Resolve direct guide links covered by a wildcard, preserving explicit rows and cuts."""
    for entry in entries:
        key = entry.get("id")
        if key in wanted and entry.get("change") == "keep":
            yield {"item": key, "_family": family,
                   **{k: str(entry[k]) for k in ("act", "skill", "level", "station", "change") if k in entry}}


def read_ledger():
    """The progression ledger: docs/progression/ledger/<family>.csv (schema in docs/progression/README.md).

    Columns: mod,item,name,kind,act,gate,station,skill,level,change,mechanism,replaced_by,notes.
      * an id row becomes (or enriches) that item's page;
      * a glob or tag row becomes a set page listing its members (from Core's expanded per-id JSON);
      * mob:, structure: and mechanic: rows become mob, structure and mechanic pages;
      * recipe:, loot: and config rows are listed as changes on their mod's page.
    act is 0-10, or "-" for a cut row.
    """
    rows = []
    for rel in CONF.get("ledger", []):
        d = LEDGER_ROOT / rel
        if not d.is_dir():
            continue
        for f in sorted(d.glob("*.csv")):
            with f.open(newline="", encoding="utf-8") as fh:
                rows += [dict(r, _family=f.stem) for r in csv.DictReader(fh)]
    if not rows:
        return 0
    expanded: dict[str, list[str]] = defaultdict(list)
    pdir = LEDGER_ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile/progression"
    if pdir.is_dir():
        wanted = {rid for guide in (HERE / "player").glob("*.md")
                  for rid in re.findall(r"\[\[([a-z0-9_.-]+:[a-z0-9_./-]+)(?=\||\]\])", guide.read_text(encoding="utf-8"))}
        wanted.difference_update((r.get("item") or "").strip() for r in rows)
        for f in sorted(pdir.glob("*.json")):
            entries = (jload(f) or {}).get("entries", [])
            expanded[f.stem] = [e["id"] for e in entries if e.get("id")]
            for row in guide_ledger_rows(entries, f.stem, wanted):
                rows.append(row)
                ns, item = row["item"].split(":")
                lang = pdir.parents[3] / "resourcepacks/one_name/assets" / ns / "lang/en_us.json"
                if lang.is_file():
                    names = jload(lang) or {}
                    for prefix in ("item", "block"):
                        token = f"{prefix}.{ns}.{item}"
                        if token in names:
                            W.lang[token] = names[token]
                            if row["item"] in W.by_id:
                                W.item_page(row["item"])["t"] = names[token]
    # mod names from catch-all rows ("cataclysm:*", "Cataclysm (anything not listed below)")
    for r in rows:
        it, nm = (r.get("item") or "").strip(), (r.get("name") or "").strip()
        if it.endswith(":*") and nm and not it.startswith(("loot:", "structure:", "recipe:", "mob:")):
            LEDGER_MODS.setdefault(it[:-2], re.sub(r"\s*\(.*$", "", nm).strip())
    last: dict[str, dict] = {}
    for r in rows:  # an id listed twice: the later row wins (consolidation rows come after the originals)
        it = (r.get("item") or "").strip()
        last.pop(it, None)
        last[it] = r
    rows = list(last.values())
    singles = {(r.get("item") or "").strip() for r in rows}
    globs_by_family: dict[str, list] = defaultdict(list)
    used = 0
    for r in rows:
        r = {str(k).strip().lower(): (v.strip() if isinstance(v, str) else v) for k, v in r.items() if k}
        iid, kind = r.get("item") or "", (r.get("kind") or "").lower()
        fam, mod = r.get("_family", ""), r.get("mod") or ns_of(iid)
        if not iid:
            continue
        LEDGER_ROWS[iid] = r
        pre = iid.split(":", 1)[0] if iid.count(":") >= 2 or iid.startswith(("mechanic:", "#")) else ""
        if iid.startswith("#"):
            pre = "tag"
        if pre in ("recipe", "loot") or kind == "config" or (pre == "" and "*" not in iid and iid.count(":") != 1):
            LEDGER_CHANGES[mod].append(r)
            continue
        used += 1
        if pre == "biome" and "*" not in iid:  # a biome (or biome modifier) row is about the place: its biome page
            p = W.item_page(iid[6:], "biome")
            p["k"] = "biome"
        elif pre == "mob" and "*" not in iid:
            p = W.item_page(iid[4:], "boss" if kind in ("boss", "miniboss") else "mob")
            if kind in ("boss", "miniboss") and p["k"] == "mob":
                p["k"] = "boss"
            if kind == "miniboss":
                p["sub"] = "Miniboss"
        elif pre in ("structure", "mechanic", "mob") or "*" in iid or pre == "tag":
            k = {"structure": "structure", "mechanic": "mechanic"}.get(pre, "set")
            if pre == "mob":
                k = "set"
            title = r.get("name") or pretty(iid.split(":")[-1].replace("*", "all"))
            title = re.sub(r"\s*\(anything not listed[^)]*\)", "", title).strip() or pretty(mod)
            p = W.page(f"{k}:{iid}", t=title, k=k, m=mod)
            p["pattern"] = iid
            if k == "set" and "*" in iid and pre == "":
                globs_by_family[fam].append((iid, p))
            if p.get("t") and not p.get("d"):
                what = {"structure": "a structure", "mechanic": "a mechanic", "set": "a set of related entries"}[k]
                p["d"] = f"<p><b>{esc(p['t'])}</b> is {what} from {esc(mod_name(mod))}.</p>"
        else:
            if kind not in ("item", "block", "boss", "food", "fluid", "effect", "enchantment", "dimension"):
                kind = None
            p = W.item_page(iid, kind if kind in ("item", "block") else None)
            if kind in ("fluid", "effect", "enchantment", "dimension") and p["k"] in ("item", "block"):
                p["k"] = {"dimension": "biome"}.get(kind, "item")
                p["sub"] = pretty(kind)
        if r.get("name") and (p.get("auto_t", False) or p["t"] == pretty(path_of(iid))):
            p["t"] = r["name"]
            p.pop("auto_t", None)
        act = r.get("act")
        if act == "-" or (r.get("change") or "").lower() == "cut":
            p["cut"] = True
        elif act not in (None, ""):
            n = first_int(act)
            if n is not None:
                p["a"] = n
        led = p.setdefault("led", {})
        for k in ("gate", "change", "notes", "skill", "level", "mechanism", "replaced_by"):
            if r.get(k) and r[k] != "-":
                led[k] = r[k]
        if r.get("station"):
            led["station"] = ledger_station(r["station"])
        led["family"] = fam
        p["ledger"] = True
        if not p.get("m") or p.get("m") == "minecraft" and mod != "minecraft":
            p["m"] = mod
    # members of each glob row: expanded ids not claimed by a single row or a more specific glob
    import fnmatch
    for fam, globs in globs_by_family.items():
        ids = expanded.get(fam, [])
        globs.sort(key=lambda g: -len(g[0].replace("*", "")))
        for gid in ids:
            if gid in singles:
                continue
            for pat, p in globs:
                if fnmatch.fnmatchcase(gid, pat):
                    p.setdefault("members", []).append(gid)
                    break
    global HAVE_LEDGER
    HAVE_LEDGER = used > 0
    for ns, name in LEDGER_MODS.items():
        if ns not in MODS:
            name = W.jar_mods.get(ns) or (EQUIVALENTS[ns][0] if ns in EQUIVALENTS else name)
            MODS[ns] = {"name": name, "short": name}
    return used


LEDGER_CHANGES: dict[str, list] = defaultdict(list)
LEDGER_ROWS: dict[str, dict] = {}  # every ledger row by id (last wins), for readers that need rows without pages


def read_pack():
    md = ROOT / "pack" / "mods"
    if not md.is_dir():
        return
    for f in sorted(md.glob("*.pw.toml")):
        txt = f.read_text(encoding="utf-8")
        name = re.search(r'^name\s*=\s*"([^"]+)"', txt, re.M)
        fname = re.search(r'^filename\s*=\s*"([^"]+)"', txt, re.M)
        side = re.search(r'^side\s*=\s*"([^"]+)"', txt, re.M)
        nm = name.group(1) if name else pretty(f.stem.replace(".pw", ""))
        ids = W.jar_file_mods.get(fname.group(1), []) if fname else []
        ns = next((i for i in ids if i not in JD.ALWAYS), None)  # the jar's own mod id: the namespace its content uses
        p = W.page(f"mod:{ns or f.stem.replace('.pw', '')}", t=nm, k="mod")
        if ns:
            p["m"] = ns
        p["sub"] = "In the pack"
        W.add_ib(p, "File", f"<code>{esc(fname.group(1))}</code>" if fname else "")
        W.add_ib(p, "Side", esc(side.group(1)) if side else "")
        mr = re.search(r'mod-id\s*=\s*"([^"]+)"', txt)
        if mr:
            W.add_ib(p, "Modrinth", f"<a href='https://modrinth.com/mod/{esc(mr.group(1))}' target='_blank' rel='noopener'>{esc(mr.group(1))}</a>")
        p["d"] = f"<p><b>{esc(nm)}</b> is a third-party mod pinned in the pack manifest.</p>"


def ledger_mod_pages(reference: bool):
    providers = installed_mods()
    for ns in sorted(set(LEDGER_MODS) | set(LEDGER_CHANGES)):
        equivalent = EQUIVALENTS.get(ns) if ns not in providers else None
        name = equivalent[0] if equivalent else mod_name(ns)
        p = W.pages.get(f"mod:{ns}") or W.find(name)
        if p is None or p["k"] != "mod":
            p = W.page(f"mod:{ns}", t=name, k="mod")
            p["d"] = f"<p><b>{esc(name)}</b> is a mod in the pack.</p>"
        p["m"] = ns
        if not reference and "sub" not in p and (equivalent or
                W.jar_ns and ns not in providers and ns not in W.jar_ns):
            p["sub"] = "Equivalents"
            current = W.link("removed-content", "Item Equivalents")
            if equivalent:
                _, key, label = equivalent
                current = W.link(key, label) + " · " + current
            p["d"] = f"<p>{current}</p>"
        p.setdefault("sub", "In the pack")
        if reference:
            W.add_ib(p, "Namespace", f"<code>{esc(ns)}</code>")
        ch = LEDGER_CHANGES.get(ns)
        if reference and ch:
            rows = "".join(f"<tr><td><code>{esc(r.get('item'))}</code>{f'<div class=sub>{esc(r.get(chr(110)+chr(97)+chr(109)+chr(101)))}</div>' if r.get('name') else ''}</td><td class='num'>{esc(r.get('act', ''))}</td><td>{esc(r.get('change', ''))}</td><td>{esc(r.get('gate', ''))}</td><td>{esc(r.get('notes', ''))}</td></tr>" for r in ch[:200])
            W.add_sec(p, "Recipe, loot and config changes", f"<p>Rows of the progression ledger that change this mod's recipes, loot or config rather than one item.</p><div class='tw'><table class='wt'><thead><tr><th>What</th><th>Act</th><th>Change</th><th>Gate</th><th>Notes</th></tr></thead><tbody>{rows}</tbody></table></div>")


def read_our_mods(reference: bool):
    for ns, m in MODS.items():
        if not m.get("dir"):
            continue
        d = ROOT / m["dir"]
        p = W.page(f"mod:{ns}", t=m["name"], k="mod", m=ns)
        p["sub"] = "Exilecraft" if ns.startswith("exile") else "Pack fork"
        if not reference:
            continue  # the README describes implementation and planned work
        W.add_ib(p, "Namespace", f"<code>{esc(ns)}</code>")
        W.add_ib(p, "Source", f"<code>{esc(m['dir'])}</code>")
        rd = d / "README.md"
        if rd.is_file():
            txt = rd.read_text(encoding="utf-8")
            txt = re.sub(r"^#\s.*\n", "", txt, count=1)
            paras = [b for b in re.split(r"\n\s*\n", txt) if b.strip() and not b.strip().startswith(("#", "```", "|"))]
            p["d"] = md_block("\n\n".join(paras[:2]))


# ---------------------------------------------------------------- lang-driven entries

def read_lang_entries():
    for key, val in list(W.lang.items()):
        m = re.match(r"^(item|block|entity)\.([a-z0-9_]+)\.([a-z0-9_/]+)$", key)
        if not m:
            continue
        kind, ns, pth = m.groups()
        if ns not in MODS or ns == "minecraft":
            continue
        # DocumentWork sets a custom name on stationery. It is formatted
        # with the author's name, never a registered inventory object.
        if key == "item.exile_core.tracing":
            continue
        if pth.endswith("_spawn_egg") or "wall_" in pth and kind == "block" and W.lang.get(f"block.{ns}.{pth.replace('wall_', '')}"):
            continue
        rid = f"{ns}:{pth}"
        p = W.item_page(rid, {"item": "item", "block": "block", "entity": "mob"}[kind])
        if kind == "block" and p["k"] == "item":
            p["k"] = "block"
        if kind == "entity" and p["k"] in ("item", "block"):
            p["k"] = "mob"
        p["t"] = val
        W.by_norm[norm(val)] = p["key"]
        for suf in ("tooltip", "desc", "description", "lore"):
            for k2 in (f"{kind}.{ns}.{pth}.{suf}", f"tooltip.{ns}.{pth}", f"tooltip.{ns}.{pth}_desc"):
                if k2 in W.lang and not p.get("tip"):
                    p["tip"] = W.lang[k2]


# ---------------------------------------------------------------- finalize

REMOVED: list[dict] = []
REMOVE_CHANGES = {"cut", "hide", "merge"}
# id prefixes that name no mod: tags, fluid and effect pseudo-ids, the loaders' shared namespaces
PSEUDO_NS = {"minecraft", "c", "fluid", "effect", "neoforge", "forge", "tag", ""}


HAVE_LEDGER = False


def registered(rid: str) -> bool:
    """Whether an id is a real item or block: every registered one ships an item model or a blockstate.
    Status effects named by a bare id count too (their icon is textures/mob_effect)."""
    ns, pth = ns_of(rid), path_of(rid)
    return (f"{ns}:item/{pth}" in W.models or f"{ns}:block/{pth}" in W.models or f"{ns}:{pth}" in W.blockstates
            or f"{ns}:item/{pth}" in W.tex or f"{ns}:mob_effect/{pth}" in W.tex)


def kiln_rules():
    patterns = defaultdict(list)
    for directory in exile_dirs("kiln"):
        for path in sorted(directory.rglob("*.json")):
            for name, values in (jload(path) or {}).items():
                if name in ("metal", "refuse", "built_only"):
                    for value in values:
                        patterns[name].extend(tag_members(value[1:]) if value.startswith("#") else [value])
    return {name: recipe_rules.IdPatterns(patterns[name]) for name in ("metal", "refuse", "built_only")}


def filter_recipes(hidden: set[str]):
    """Filter before building any article, search entry or intermediate dependency."""
    excluded = set(hidden)
    cuts = set()
    # Ledger wildcards can describe a subset of a mod's recipe types. The pack
    # rules apply those cuts with their exclusions before this pass.
    for key, row in LEDGER_ROWS.items():
        if row.get("change", "").lower() not in REMOVE_CHANGES and row.get("act") != "-":
            continue
        if key.startswith("recipe:") and "*" not in key:
            cuts.add(key[7:])
        elif key.startswith("mob:"):
            excluded.add(key[4:])
        elif key.count(":") == 1 and "*" not in key and not key.startswith("#"):
            excluded.add(key)
    for page in W.pages.values():
        if page.get("cut") or page.get("led", {}).get("change", "").lower() in REMOVE_CHANGES:
            excluded.update(page.get("members", ()))
            if page.get("id"):
                excluded.add(page["id"])
    rows = [row for row in W.recipes if row["id"] not in cuts and RI.available(row, excluded)]
    foods = {p["id"] for p in W.pages.values() if p.get("id") and p["k"] == "food"}
    if W.jar_ns:
        import server_registry
        W.recipes = server_registry.project(rows, server_registry.load(), excluded)
    else:
        W.recipes = RI.thermal_routes(rows, kiln_rules(), foods)
    W.unavailable = excluded
    for page in W.pages.values():
        if page.get("members"):
            page["members"] = [rid for rid in page["members"] if rid not in excluded]
        if page.get("drops"):
            page["drops"] = [drop for drop in page["drops"] if drop["id"] not in excluded]
        station = page.get("led", {}).get("station")
        if station in excluded:
            page["led"].pop("station")


def drop_removed():
    """Cut, hidden and merged entries (ledger change words, or c:hidden_from_recipe_viewers) are not content:
    they leave the wiki and are listed on the "Removed content" page with what replaced them."""
    hidden = W.unavailable
    # The public build reads local projects from source. Only external
    # providers also appear in the downloaded jars.
    namespaces = W.jar_ns | installed_mods() | PSEUDO_NS
    gone = set()
    for key, p in list(W.pages.items()):
        ch = (p.get("led") or {}).get("change", "").lower()
        ns = (p.get("id") or p.get("pattern") or p.get("m") or "").split(":")[0]
        ours = ns.startswith("exile") or (p.get("m") or "").startswith("exile")
        if HAVE_LEDGER and not ours and not p.get("ledger") and p["k"] in ("item", "block", "mob", "boss", "food", "chest") and (p.get("id") or p["k"] == "chest"):
            gone.add(key)  # not on the progression ladder: no page
            if p.get("id"):
                gone.add(p["id"])
            del W.pages[key]
            continue
        # its mod left the manifest (or never joined) and the ledger row outlived it; only plain ns:path ids
        # name a mod (enchantment:, dimension:, fluid: ... are the wiki's own prefixes)
        absent = (W.jar_ns and not ours and p["k"] in ("item", "block", "mob", "boss", "food") and re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_/.-]+", p.get("id") or "")
                  and ns not in namespaces)
        if absent and ch not in REMOVE_CHANGES:
            ch = "not in pack"
        phantom = (W.jar_ns and not ours and not absent and ns != "minecraft" and p["k"] in ("item", "block") and ch not in REMOVE_CHANGES
                   and re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_/.-]+", p.get("id") or "") and not registered(p["id"]))
        if phantom:
            ch, absent = "not an item", True  # a ledger row for a lang string, loot table or structure name
        if absent or p.get("cut") or ch in REMOVE_CHANGES or (p.get("id") in hidden and p["k"] not in ("mod",)):
            if p["k"] in ("mod", "act", "skill", "perk"):
                continue
            led = p.get("led") or {}
            REMOVED.append({"t": p["t"], "id": p.get("id") or p.get("pattern") or "", "m": p.get("m", ""),
                            "ch": ch or ("hide" if p.get("id") in hidden else "cut"), "by": led.get("replaced_by", ""),
                            "notes": led.get("notes", ""), "fam": led.get("family", "")})
            gone.add(key)
            if p.get("id"):
                gone.add(p["id"])
            del W.pages[key]
    for rid in list(W.by_id):
        if W.by_id[rid] not in W.pages:
            del W.by_id[rid]
    for k in list(W.by_norm):
        if W.by_norm[k] not in W.pages:
            del W.by_norm[k]
    keep = []
    unavailable = hidden | {row["id"] for row in REMOVED}
    for i, r in enumerate(W.recipes):
        outputs = [o for s in r["out"] for o in s.get("o", [])[:1]]
        if any(o not in gone for o in outputs):
            keep.append(i)
        elif (not outputs or any(o not in unavailable and registered(o) for o in outputs)
              or any(s.get("fl") and s["fl"] not in unavailable for s in r["out"])):
            # The ledger also omits ordinary intermediates. Keep their real
            # recipes for chains without creating thousands of new articles.
            W.intermediates.append(r)
    remap = {old: new for new, old in enumerate(keep)}
    W.recipes = [W.recipes[i] for i in keep]
    for p in W.pages.values():  # recipe links were made before filtering: renumber them
        for k in ("rc", "ru"):
            if p.get(k):
                p[k] = [remap[i] for i in p[k] if i in remap]
    for p in W.pages.values():
        for k in ("hab", "mobs", "usedby"):
            if p.get(k):
                p[k] = [x for x in p[k] if x in W.pages]
        if p.get("from"):
            p["from"] = [f for f in p["from"] if f[1] not in gone]


def removed_html() -> str:
    if not REMOVED:
        return "<p>Nothing is cut yet.</p>"
    rows = []
    for r in sorted(REMOVED, key=lambda r: (mod_name(r["m"]).lower(), r["t"].lower())):
        by = r["by"]
        byh = (W.ilink(by) if re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_/.-]+", by or "") else esc(by))
        rows.append(f"<tr><td>{esc(r['t'])}<div class='sub'><code>{esc(r['id'])}</code></div></td><td>{esc(mod_name(r['m']))}</td><td>{esc(r['ch'])}</td><td>{byh}</td><td>{esc(r['notes'])}</td></tr>")
    return (f"<p>{len(REMOVED)} entries from the pack's mods are cut, hidden or merged by the progression ledger, so they have no page. "
            "Each row says what does the job instead. <b>cut</b>: removed from play. <b>hide</b>: still exists for another mod or a structure, but has no recipe and is hidden. "
            "<b>merge</b>: unified into another item. <b>not in pack</b>: the ledger still lists it, but its mod is not installed. "
            "<b>not an item</b>: the ledger row names a lang string, loot table or structure, not something you can hold.</p>"
            f"<div class='tw'><table class='wt'><thead><tr><th>Entry</th><th>Mod</th><th>Change</th><th>Replaced by</th><th>Notes</th></tr></thead><tbody>{''.join(rows)}</tbody></table></div>")


VARIANT_WORDS = set("""
white orange magenta light blue yellow lime pink gray grey cyan purple brown green red black
oak spruce birch jungle acacia dark mangrove cherry bamboo crimson warped redwood pale
andesite diorite granite deepslate tuff calcite blackstone basalt limestone scoria scorchia asurine crimsite ochrum
veridium dripstone sandstone
up down left right north south east west top bottom diagonal orthogonal horizontal vertical side sides corner inner
outer center centre middle end edge flipped mirrored inverted reversed rotated alt alternate alternative
small medium large tiny huge big short tall long wide thin thick double single triple half full
on off lit unlit active inactive powered unpowered open closed empty filled
""".split())


def cluster_key(pth: str) -> str:
    if "/" in pth:
        return pth.split("/", 1)[0]  # nested ids (bevel_cogwheel/diagonal/dual) are forms of their first segment
    toks = [t for t in re.split(r"[_/]+", pth) if t]
    keep = [t for t in toks if t not in VARIANT_WORDS and not t.isdigit() and not re.fullmatch(r"(mk|tier|t|v)\d+", t)]
    return "_".join(keep)


MATERIAL_FORMS = set("""
ingot nugget dust raw ore block plate gear rod wire gem crushed sheet storage chunk clump shard crystal_shard tiny pile
small_dust bucket molten
""".split())
MATERIALS = set("""
coal copper iron gold diamond emerald lapis redstone quartz netherite amethyst zinc tin lead silver nickel platinum
aluminum aluminium osmium uranium uraninite tungsten titanium cobalt bronze brass steel electrum invar constantan
ruby sapphire topaz peridot monazite fluorite certus black allthemodium vibranium unobtainium ancient debris
lapis_lazuli glowstone obsidian prismarine sculk echo resonium starglass shardglass verdigris bellbronze scorchsteel
energite fluxite adamant duratium biosteel plutonium cinnabar sulfur saltpeter apatite niter graphite carbon
""".split())


def common_name(names: list[str]) -> str:
    """The words every member's name shares at its start, or else at its end ("Oak Sail", "Birch Sail" -> "Sail")."""
    ws = [re.sub(r"\s*\([^)]*\)", "", n).replace(":", "").split() for n in names if n]
    ws = [[w for w in x if not w.isdigit()] for x in ws]
    if not ws:
        return ""
    def common(lists):
        out = []
        for col in zip(*lists):
            if len({c.lower() for c in col}) != 1:
                break
            out.append(col[0])
        return out
    pre = common(ws)
    while pre and pre[-1].lower() in ("of", "the", "a", "with", "and"):
        pre.pop()
    suf = list(reversed(common([list(reversed(x)) for x in ws])))
    while suf and suf[0].lower() in ("of", "the", "a", "with", "and"):
        suf.pop(0)
    if pre and suf and len(pre) == 1:
        t = " ".join(suf)
    else:
        t = " ".join(pre or suf)
    return t[:1].upper() + t[1:] if t else ""


def _merge_cluster(ns: str, ck: str, members: list, title: str | None = None, head: dict | None = None) -> None:
    members.sort(key=lambda p: (path_of(p["id"]) != ck, len(p["id"]), p["id"]))
    exact = head is None and path_of(members[0]["id"]) == ck
    if head is not None:
        pass
    elif exact:
        head = members[0]
    else:
        head = members[0]
        head = dict(head)
        nm = W.name(f"{ns}:{ck}") if (f"item.{ns}.{ck}" in W.lang or f"block.{ns}.{ck}" in W.lang) else (common_name([p["t"] for p in members]) or pretty(ck))
        head.update({"key": f"cluster:{ns}:{ck}", "t": title or nm, "cat": set(head["cat"]),
                     "ib": list(head["ib"]), "sec": list(head["sec"])})
        head.pop("auto_t", None)
        head.pop("id", None)
        W.pages[head["key"]] = head
    var = []
    for p in members:
        var.append([p["id"], p["t"], p.get("a")])
        if p is head:
            continue
        for k in ("from", "drops", "rc", "ru"):
            if p.get(k):
                head.setdefault(k, []).extend(x for x in p[k] if x not in head.get(k, []))
        head["cat"] |= p["cat"]
        if p.get("a") is not None and (head.get("a") is None or p["a"] < head["a"]):
            head["a"] = p["a"]
        if not head.get("led") and p.get("led"):
            head["led"] = p["led"]
        if not head.get("s") and p.get("s"):
            head["s"] = p["s"]
        if p["key"] in W.pages and p["key"] != head["key"]:
            del W.pages[p["key"]]
    for p in members:
        W.by_id[p["id"]] = head["key"]
    if not exact and not head.get("s"):
        head["s"] = sprite_for(members[0]["id"])
    head["var"] = head.get("var", []) + var
    W.by_norm[norm(head["t"])] = head["key"]


# Words that name siblings of one family without being materials (Tinkers' slime types).
KIN_WORDS = {"earth", "sky", "ichor", "blood", "ender", "magma", "slime"}


# Every form of one material (ore, raw, dust, ingot, nugget, block, plate...) shares the material's page, across mods.
MAT_FORMS = MATERIAL_FORMS | set("""
deepslate nether end stone storage pellet crushed dirty purified chunk fragment scrap powder plates gears rods ingots
nuggets dusts crystal shard clump gem sheet molten bucket nugget small tiny pile cluster ore ores raw block blocks
""".split())
MAT_MULTI = {"ancient_debris": "ancient_debris", "lapis_lazuli": "lapis", "black_quartz": "black_quartz",
             "certus_quartz": "certus_quartz", "nether_quartz": "quartz", "rose_gold": "rose_gold", "cast_iron": "cast_iron"}
MAT_SKIP = {"black", "ancient", "debris", "echo", "carbon", "sculk", "prismarine", "obsidian", "end"}
MAT_ALIAS = {"aluminium": "aluminum", "lapis_lazuli": "lapis"}
MAT_ICON = ("ingot", "gem", "", "dust", "raw", "ore", "block")


def material_of(pth: str) -> tuple[str, list[str]] | None:
    """('platinum', ['ingot']) for platinum_ingot; None when the id is not a plain form of one material."""
    if "/" in pth:
        return None
    toks = pth.split("_")
    found = []
    i = 0
    while i < len(toks):
        two = "_".join(toks[i:i + 2])
        if two in MAT_MULTI:
            found.append((i, 2, MAT_MULTI[two]))
            i += 2
            continue
        if toks[i] in MATERIALS and toks[i] not in MAT_SKIP:
            found.append((i, 1, MAT_ALIAS.get(toks[i], toks[i])))
        i += 1
    if len({f[2] for f in found}) != 1:
        return None
    i, w, mat = found[0]
    rest = [t for j, t in enumerate(toks) if not (i <= j < i + w)]
    if not all(t in MAT_FORMS for t in rest):
        return None
    return mat, rest


def cluster_families() -> int:
    """Hand-made groups from wiki.json -> families: {title, ids: [glob...], order: [word...], about: html}."""
    import fnmatch
    n = 0
    for fam in CONF.get("families", []):
        mem = [p for p in list(W.pages.values()) if p["k"] in ("item", "block") and p.get("id") and not p.get("var")
               and any(fnmatch.fnmatch(p["id"], g) for g in fam["ids"])]
        if not mem:
            continue
        order = fam.get("order", [])
        def rank(p):
            pth = path_of(p["id"])
            return (next((i for i, w in enumerate(order) if w in pth.split("_")), len(order)), len(pth), pth)
        mem.sort(key=rank)
        key = "family:" + re.sub(r"[^a-z0-9]+", "-", fam["title"].lower()).strip("-")
        head = W.page(key, t=fam["title"], k=fam.get("kind", mem[0]["k"]))
        if fam.get("about"):
            W.add_sec(head, fam.get("about_heading", "About"), fam["about"])
        ordered = list(mem)
        _merge_cluster(ns_of(mem[0]["id"]), key, mem, fam["title"], head=head)
        head["var"] = [[p["id"], p["t"], p.get("a")] for p in ordered]  # keep the family's own order
        head["s"] = sprite_for(ordered[0]["id"]) or head.get("s")
        n += 1
    return n


def cluster_materials() -> int:
    groups: dict[str, list] = defaultdict(list)
    for p in list(W.pages.values()):
        if p["k"] in ("item", "block") and p.get("id") and not p.get("var"):
            # minecraft:lead is a tether. Its path is also the name of a
            # metal, but its recipes, unlock and item sprite are unrelated.
            if p["id"] == "minecraft:lead":
                continue
            m = material_of(path_of(p["id"]))
            if m:
                groups[m[0]].append(p)
    n = 0
    for mat, mem in sorted(groups.items()):
        if len(mem) < 2:
            continue
        title = pretty(mat)
        head = W.find(title)
        if head is None or head["k"] != "material":
            head = W.page(f"material:{mat}", t=title, k="material")
        forms = {f for p in mem for f in material_of(path_of(p["id"]))[1]}
        head.setdefault("sub", "Metal" if "ingot" in forms else "Mineral")
        def rank(p):
            f = material_of(path_of(p["id"]))[1]
            return min((MAT_ICON.index(x) for x in (f or [""]) if x in MAT_ICON), default=9) + 0.5 * (len(f) > 1)
        # Prefer an actual registered form over an illustration, even
        # when the diagram would otherwise win on material shape.
        icon = min(mem, key=lambda p: (sprite_for(p["id"]) is None, p["id"] in W.drawn_as, rank(p)))
        _merge_cluster(ns_of(icon["id"]), mat, mem, title, head=head)
        head["s"] = sprite_for(icon["id"]) or head.get("s")
        if mat == "lead" and (tether := W.pages.get(W.by_id.get("minecraft:lead"))):
            # Keep the old variant bookmark useful for players.
            W.add_ib(head, "Animal Tether", f'<span id="variant-minecraft:lead">{W.link(tether["key"])}</span>')
            W.add_ib(tether, "Metal", W.link(head["key"]))
        for p in mem:
            W.by_id[p["id"]] = head["key"]
        n += 1
    return n


def cluster_variants() -> int:
    """Fold variants of one thing into a single page, in three passes:
    1. ids that differ only by variant words (colours, woods, stones, orientations, sizes, states): wool, bevel cogwheels;
    2. ids that differ by one word across four or more siblings (budding_<ore>, <metal>_reinforced_plating),
       except plain material forms (ingots, dusts, ores...), which keep their own pages;
    3. four or more ids that share their first two words."""
    n = cluster_families() + cluster_materials()
    cands = [p for p in W.pages.values() if p["k"] in ("item", "block") and p.get("id") and not p.get("var")]
    done: set[str] = set()
    # 1. variant words
    g1: dict[tuple, list] = defaultdict(list)
    for p in cands:
        ck = cluster_key(path_of(p["id"]))
        if ck and ck != path_of(p["id"]):
            g1[(ns_of(p["id"]), ck)].append(p)
    for p in cands:  # the plain base id joins its variants
        k = (ns_of(p["id"]), path_of(p["id"]))
        if k in g1 and p not in g1[k]:
            g1[k].append(p)
    for (ns, ck), mem in g1.items():
        if len(mem) >= 3 and not any(p["id"] in done for p in mem):
            _merge_cluster(ns, ck, mem)
            done.update(p["id"] for p in mem)
            n += 1
    # 2. one varying word
    g2: dict[tuple, list] = defaultdict(list)
    rest = [p for p in cands if p["id"] not in done]
    for p in rest:
        toks = path_of(p["id"]).split("_")
        for i in range(len(toks)):
            fixed = toks[:i] + toks[i + 1:]
            if not fixed or all(t in MATERIAL_FORMS or t.isdigit() for t in fixed):
                continue
            g2[(ns_of(p["id"]), "_".join(toks[:i] + ["*"] + toks[i + 1:]))].append(p)
    for (ns, pat), mem in sorted(g2.items(), key=lambda kv: -len(kv[1])):
        mem = [p for p in mem if p["id"] not in done]
        if len(mem) < 4:
            continue
        i = pat.split("_").index("*")
        vals = [path_of(p["id"]).split("_")[i] for p in mem]
        fixed = [t for t in pat.split("_") if t != "*"]
        if all(t in MATERIALS or t in MATERIAL_FORMS for t in fixed):
            continue  # a material's own forms (tin dust, tin ingot...) keep their pages
        if sum(v in MATERIALS or v in VARIANT_WORDS or v in KIN_WORDS for v in vals) * 10 < len(vals) * 6:
            continue  # the varying word must be a material or a variant word, or these are different things
        base = pat.replace("_*", "").replace("*_", "")
        title = pretty(base)
        if sum(v in MATERIALS for v in vals) * 2 >= len(vals) and "ore" not in base.split("_"):
            title += " Ore" if i == len(pat.split("_")) - 1 else ""
            if not title.endswith(" Ore") and pat.endswith("_*"):
                title += " Ore"
        _merge_cluster(ns, base, mem, title)
        done.update(p["id"] for p in mem)
        n += 1
    # 3. shared first two words
    g3: dict[tuple, list] = defaultdict(list)
    for p in cands:
        if p["id"] in done:
            continue
        toks = path_of(p["id"]).split("_")
        if len(toks) >= 3:
            g3[(ns_of(p["id"]), "_".join(toks[:2]))].append(p)
    for (ns, pre), mem in g3.items():
        if len(mem) >= 4 and not any(t in MATERIALS or t in MATERIAL_FORMS for t in pre.split("_")):
            _merge_cluster(ns, pre, mem)
            n += 1
    return n


def lang_notes() -> dict[str, dict]:
    """In-game text about an id, from every lang file: tooltips, Create's ponder scenes and advancements."""
    out: dict[str, dict] = defaultdict(lambda: {"tip": [], "ponder": [], "adv": []})
    def clean(v: str) -> str:
        v = re.sub(r"§.", "", v)
        v = re.sub(r"_([^_]+)_", r"\1", v)  # Create's _highlight_ marks
        return v.strip()
    for k, v in W.lang.items():
        if not isinstance(v, str) or not v.strip():
            continue
        m = re.match(r"^(?:item|block)\.([a-z0-9_]+)\.([a-z0-9_/]+)\.(.*(?:tooltip|desc|lore|info|summary|condition|behaviour|description).*)$", k)
        if m:
            out[f"{m.group(1)}:{m.group(2)}"]["tip"].append((m.group(3), clean(v)))
            continue
        m = re.match(r"^tooltip\.([a-z0-9_]+)\.([a-z0-9_/]+?)(?:\.(\d+|desc|line\d*|info|[a-z_]*))?$", k)
        if m:
            out[f"{m.group(1)}:{m.group(2)}"]["tip"].append((m.group(3) or "", clean(v)))
            continue
        m = re.match(r"^([a-z0-9_]+)\.ponder\.([a-z0-9_/]+)\.(text_(\d+)|header)$", k)
        if m:
            out[f"{m.group(1)}:{m.group(2)}"]["ponder"].append((int(m.group(4) or 0), clean(v)))
            continue
        m = re.match(r"^advancements?\.([a-z0-9_]+)\.([a-z0-9_/]+)\.desc(?:ription)?$", k)
        if m:
            title = W.lang.get(k.rsplit(".", 1)[0], "")
            out[f"{m.group(1)}:{m.group(2)}"]["adv"].append((clean(title), clean(v)))
    return out


def add_lang_sections(reference: bool) -> int:
    notes = lang_notes()
    n = 0
    for p in W.pages.values():
        ids = [p["id"]] if p.get("id") else []
        ids += [v[0] for v in p.get("var", [])[:3]]
        got = {"tip": [], "ponder": [], "adv": []}
        for rid in ids:
            for k in got:
                got[k] += notes.get(rid, {}).get(k, []) if rid in notes else []
        if not reference:
            for k in ("tip", "ponder"):
                got[k] = [(i, text) for i, v in got[k] if (text := player_line(v))]
            got["adv"] = [(t, v) for t, v in got["adv"] if player_line(t) and player_line(v)]
        if not any(got.values()):
            continue
        n += 1
        if got["tip"]:
            seen, lines = set(), []
            for _, v in sorted(got["tip"]):
                if v not in seen and len(lines) < 8:
                    seen.add(v)
                    lines.append(v)
            W.add_sec(p, "In-Game Description", "".join(f"<p>{md_inline(x)}</p>" for x in lines))
        if got["ponder"]:
            steps = [v for i, v in sorted(set(got["ponder"])) if i > 0][:12]
            head = next((v for i, v in got["ponder"] if i == 0), "")
            if steps:
                W.add_sec(p, "How It Works", (f"<p><b>{esc(head)}</b></p>" if head else "") + "<ol>" + "".join(f"<li>{md_inline(x)}</li>" for x in steps) + "</ol>")
        if got["adv"]:
            W.add_sec(p, "Advancements", "<ul>" + "".join(f"<li><b>{esc(t)}</b>: {esc(d)}</li>" for t, d in got["adv"][:4]) + "</ul>")
    return n


def merge_drops(drops: list) -> list:
    """Rows for one item that differ only in a whole-number count (block states: a pile of 1..8 coins drops 1..8)
    become one row with the count range and their summed chance."""
    groups: dict[tuple, list] = defaultdict(list)
    order = []
    for d in drops:
        k = (d.get("id"), d.get("r"))
        if k not in groups:
            order.append(k)
        groups[k].append(d)
    out = []
    for k in order:
        g = groups[k]
        ns = [d.get("n") for d in g]
        if len(g) > 2 and all(isinstance(n, str) and n.isdigit() for n in ns) and len({d.get("p") for d in g}) == 1:
            lo, hi = min(int(n) for n in ns), max(int(n) for n in ns)
            out.append(dict(g[0], n=f"{lo}–{hi} (by state)", p=min(1.0, sum(d.get("p", 0) for d in g))))
        else:
            out.extend(g)
    return out


DISCOVERY = ("perk", "feat")  # Skill pages include their own perk lists.


def player_build() -> int:
    """Keep perks in their skill trees and omit standalone perk and feat articles."""
    from player_skills import player_skill
    for page in W.pages.values():
        if page["k"] == "skill":
            player_skill(page, W.link("guide-skills", "Growth"),
                         lambda key: link_tag(key) if key.startswith("#") else W.ilink(key))

    names = sorted({p["t"] for p in W.pages.values() if p["k"] == "skill"}, key=len, reverse=True)
    gone = [k for k, p in W.pages.items() if p["k"] in DISCOVERY]
    for k in gone:
        del W.pages[k]
    named = re.compile(r"[,;]?\s*\b(?:" + "|".join(map(re.escape, names)) + r")(?: level)? \d+\b") if names else None

    def scrub(row: dict):
        # Keep change until drop_removed() has applied it. Notes and mechanisms
        # describe development decisions, not how to obtain the item.
        from reference_context import gate_item
        if row.get("gate") and (rid := gate_item(row.get("notes", ""))):
            row["gate_item"] = rid
        for k in ("skill", "level", "notes", "mechanism", "family"):
            row.pop(k, None)
        if row.get("gate"):
            gate = gameplay_text(row["gate"])
            if named:
                gate = named.sub("", gate)
            row["gate"] = re.sub(r"\s+([,;.)])", r"\1", gate).strip(",;: ")

    for p in W.pages.values():
        p.pop("mxp", None)
        p["ib"] = [row for row in p["ib"] if row[0] not in ("Skill", "Skill level")]
        if p.get("led"):
            scrub(p["led"])
    return len(gone)


def invader_examples():
    """An invader page covers one dimension's encounter pool, not a fixed mob."""
    for _, resource in ALL_ROOTS:
        for directory in sorted((resource / "data").glob("*/apothic_invaders/*")):
            rid = "apotheosis:invaders/" + directory.name
            page = W.pages.get(W.by_id.get(rid) or rid)
            if not page:
                continue
            available = []
            for path in sorted(directory.glob("*.json")):
                rule = jload(path) or {}
                basic = rule.get("basic_data", {})
                places = basic.get("constraints", {}).get("dimensions", [])
                if not any(path_of(place) == directory.name for place in places) or not loads(rule):
                    continue
                entity = rule.get("entity")
                subject = W.pages.get(W.by_id.get(entity) or entity)
                if subject:
                    title = basic.get("name")
                    name = subject["t"] if not title or title == "use_name_generation" else title
                    available.append(W.link(subject["key"], name))
                    if not page.get("s") and subject.get("s"):
                        page["s"] = subject["s"]
                        page["pictured"] = name
            if available:
                W.add_ib(page, "Invaders", ", ".join(available))


def finalize(doc: Doc, vanilla_ok: bool, reference: bool):
    filter_recipes(set(tag_members("c:hidden_from_recipe_viewers")))
    for i, r in enumerate(W.recipes):
        for s in r["out"]:
            for o in s.get("o", [])[:1]:
                W.item_page(o).setdefault("rc", []).append(i)
        for s in r["in"]:
            for o in s.get("o", [])[:12]:
                if o in W.by_id or ns_of(o) in MODS and ns_of(o) != "minecraft":
                    W.item_page(o).setdefault("ru", []).append(i)
                elif ns_of(o) == "minecraft":
                    W.item_page(o).setdefault("ru", []).append(i)
    drop_removed()
    if not reference:
        for p in W.pages.values():
            if led := p.get("led"):
                led.pop("change", None)
                led.pop("replaced_by", None)
    cluster_variants()
    add_lang_sections(reference)
    # Every page gets a mod, a sprite, categories and an infobox header.
    for p in W.pages.values():
        if p.get("var") and not p.get("s") and not p.get("id"):
            p["s"] = first_sprite(rid for rid, *_ in p["var"])
        if p.get("id") and full(p["id"]) in W.portraits:
            p["s"] = {"p": full(p["id"])}
        if p.get("id") and not p.get("s"):
            p["s"] = look_sprite(full(p["id"]))
        if p.get("id") and not p.get("s") and p["k"] not in ("mob", "boss"):
            p["s"] = sprite_for(p["id"])
        if p["k"] in ("mob", "boss") and p.get("id") and not p.get("s"):
            ns, pth = ns_of(p["id"]), path_of(p["id"])
            p["s"] = geo_sprite(ns, pth, "entity")
            if not p["s"]:
                p["s"] = inventory_art.spawn_egg(full(p["id"]), W.tex, W.models, EGG_ART)
                if p["s"]:
                    p["pictured"] = "Spawn Egg"
        if p["k"] in ("mob", "boss") and p.get("id") and not p.get("s"):
            ns, pth = ns_of(p["id"]), path_of(p["id"])
            for cand in (f"{ns}:entity/{pth}", f"{ns}:entity/{pth}/{pth}"):
                if cand in W.tex:
                    p["s"] = {"e": cand}
                    break
            else:  # entity/axolotl/axolotl_lucy, entity/cat/tabby, entity/<mob>/<mob>_texture...
                pre = f"{ns}:"
                hits = sorted((k for k in W.tex if k.startswith(pre) and not re.match(r"[^:]+:(item|block)/", k)
                               and (f"/{pth}/" in k or k.rsplit("/", 1)[-1].startswith(pth)
                                    or (len(k.rsplit("/", 1)[-1]) >= 4 and k.rsplit("/", 1)[-1] in pth and "entity" in k))
                               and not re.search(r"(/banner/|/shield/|/collar|/chest$|_eyes|_glow|emissive|overlay|_saddle|_armor|_collar|_e$|spawn_egg|_icon)", k)), key=lambda k: ("entity/" not in k, len(k), k))
                if hits:
                    p["s"] = {"e": hits[0]}
        if p["k"] in ("mob", "boss") and p.get("id") and not p.get("s"):
            p["s"] = sprite_for(full(p["id"]) + "_spawn_egg")  # the egg, as the inventory shows it
            if not p["s"] and (texture := f"{ns}:item/{pth}") in W.tex:
                p["s"] = {"i": texture}
        if p.get("id") and not p.get("s"):
            p["s"] = illustration(p["id"])
        if p["k"] == "biome" and not p.get("s"):
            n = (p.get("id") or p["t"]).lower()
            ground = next((t for k, t in (("nether", "netherrack"), ("end", "end_stone"), ("twilight", "podzol_top"),
                                          ("ocean", "prismarine"), ("desert", "sand"), ("snow", "snow"), ("cave", "deepslate"),
                                          ("aether", "calcite"), ("", "grass_block_top")) if k in n), None)
            if f"minecraft:block/{ground}" in W.tex:
                p["s"] = {"b": [f"minecraft:block/{ground}", "minecraft:block/dirt" if ground == "grass_block_top" else f"minecraft:block/{ground}"]}
        if p.get("id") in CONF.get("art", {}):
            a = CONF["art"][p["id"]]
            img = (HERE / a["image"]).resolve()
            if img.is_file():
                W.art[p["id"]] = data_uri(img)
                p["art"] = {"src": p["id"], "cap": a.get("caption", "")}
        if p.get("a") is None and p.get("m") in CONF.get("default_act", {}) and p["k"] not in ("skill", "perk", "feat", "background", "mod"):
            p["a"] = CONF["default_act"][p["m"]]
    for p in W.pages.values():  # looks {"as": id}: drawn like another page, now that every page has its sprite
        lk = CONF.get("looks", {}).get(full(p["id"])) if p.get("id") else None
        if lk and lk.get("as") and not p.get("s"):
            other = W.pages.get(W.by_id.get(full(lk["as"])) or full(lk["as"]))
            p["s"] = other.get("s") if other else None
    invader_examples()
    # Categories.
    for p in W.pages.values():
        p["cat"].add(TYPE_LABEL.get(p["k"], pretty(p["k"])))
        if p.get("sub") and p["k"] not in ("act", "skill", "perk", "mod"):
            p["cat"].add(p["sub"] if p["sub"].endswith("s") else p["sub"] + "s")
        if p.get("m") and p["m"] in MODS:
            p["cat"].add(MODS[p["m"]]["name"])
        elif p.get("mod_hint") == "design":
            p["cat"].add("Planned (design document)")
        if p.get("a") is not None and p["k"] != "act":
            p["cat"].add(f"Act {p['a']}")
        if reference and p.get("ledger"):
            p["cat"].add("In the progression ledger")
        if p.get("cut"):
            p["cat"].add("Cut from the pack")
        if reference and p.get("id") and not p.get("s") and full(p["id"]) not in CONF.get("iconless", {}):
            p["cat"].add("Pages without a sprite")
        if reference and p.get("placeholder"):
            p["cat"].add("Placeholder art")
    assign_slugs(reference)
    if not reference:
        # Leave bookmarks and in-game ID lookups stable when improving display names.
        for p in W.pages.values():
            p["t"] = player_title(re.sub(r"§[0-9a-fk-orx]", "", p["t"], flags=re.I))
            if p.get("tip"):
                p["tip"] = player_line(p["tip"])
            if p.get("var"):
                p["var"] = [[rid, player_title(label), act] for rid, label, act in p["var"]]


def sprite_texes(sp) -> list[str]:
    out = []
    if sp and sp.get("q"):
        W.used_quads.add(sp["q"])
        return sorted({q[0] for q in W.quads.get(sp["q"]) or []})
    for v in (sp or {}).values():
        out += v if isinstance(v, list) else [v]
    return [t for t in out if isinstance(t, str)]


def data_uri(path: Path | bytes) -> str:
    raw = path if isinstance(path, bytes) else path.read_bytes()
    mime = "image/jpeg" if not isinstance(path, bytes) and path.suffix.lower() in (".jpg", ".jpeg") else "image/png"
    return f"data:{mime};base64,{base64.b64encode(raw).decode()}"


RESERVED = {"settings", "sidebar", "customize", "upgrade", "downloads"}


# Display names come from the declaring mod, but existing article bookmarks
# must survive a corrected display name (including namespace suffixes).
MOD_BOOKMARKS = {
    "aeronautics", "avaritia_integration", "create_ltab", "deep_aether", "mes", "mvs",
    "simulated", "starbunclemania",
}
MOD_SUFFIXES = {"alexscaves", "createdeco", "mcwdoors", "mcwtrpdoors", "mysticalagradditions", "railways", "simulated"}


def assign_slugs(reference: bool = False):
    used = set(RESERVED) | {g["slug"] for g in CONF["guides"]} | {"main", "search", "all"}
    order = sorted(W.pages.values(), key=lambda p: (0 if p.get("m", "").startswith("exile") else 1, p["k"] == "item", p["key"]))
    for p in order:
        base = slugify(p["t"])
        if p.get("id") == "minecraft:lead":
            base = "lead-item"
        if p["k"] == "skill" and not reference:
            base = "skill-" + slugify(p["key"].split(":", 1)[1])
        namespace = p.get("m", "")
        if not reference and p["k"] == "mod" and namespace in MOD_BOOKMARKS:
            base = "avaritia-integration-mod" if namespace == "avaritia_integration" else slugify(namespace)
        s = base
        if s in used or s.startswith("comment-") or s.startswith("cat-"):
            suffix = MODS.get(namespace, {}).get("short") or p["k"]
            if not reference and namespace in MOD_SUFFIXES:
                suffix = namespace
            s = f"{base}-{slugify(suffix)}"
            n = 2
            while s in used:
                s = f"{base}-{n}"
                n += 1
        used.add(s)
        p["slug"] = s


TOKEN_LINK = re.compile("\u0001([^\u0002]*)\u0002([^\u0003]*)\u0003")
TOKEN_ITEM = re.compile("\u0005([^\u0004\u0006]*)(?:\u0004([^\u0006]*))?\u0006")


def resolve_tokens(s: str) -> str:
    def lk(m):
        key, text = m.group(1), m.group(2)
        p = W.pages.get(key) or (W.pages.get(W.by_id.get(key, "")) if key else None)
        if key.startswith("act:") and p is None:
            return text or esc(key)
        if p is None and (key.startswith(("guide-", "adv-")) or key in ("advancements", "periodic-table", "removed-content", "cat-skills")):
            return f"<a href='#{key}'>{text or esc(key)}</a>"
        if p is None:
            return text or esc(key)
        return f"<a href='#{p['slug']}'>{text or esc(p['t'])}</a>"

    def it(m):
        rid, cnt = m.group(1), m.group(2)
        return f"<span class='il' data-i='{esc(rid)}'{f' data-n={chr(39)}{esc(cnt)}{chr(39)}' if cnt else ''}></span>"
    return TOKEN_ITEM.sub(it, TOKEN_LINK.sub(lk, s))


def autolink(html_text: str, titles_re, self_key: str, linked: set, *, player: bool = False) -> str:
    """Link each object mention and the first mention of other pages."""
    def rep(m):
        if player and " " not in m[0] and m[0].islower():
            return m[0]
        k = title_target(m[0], self_key, player)
        if not k or k == self_key or (k in linked and W.pages[k]["k"] not in OBJECTS):
            return m[0]
        linked.add(k)
        return f"<a href='#{W.pages[k]['slug']}'>{m[0]}</a>"

    return map_text(html_text, lambda text: titles_re.sub(rep, text)) if html_text else html_text


TITLE_MAP: dict[str, list[str]] = {}


def title_target(text: str, source: str, player: bool) -> str | None:
    """Keep the established subject for mixed titles. Resolve namesake biomes in the source world."""
    choices = TITLE_MAP.get(text.lower(), [])
    if not choices:
        return None
    if not player or len(choices) == 1:
        return choices[0]
    places = [W.pages[k] for k in choices]
    if any(p["k"] in OBJECTS for p in places):
        return None
    if any(p["k"] != "biome" or p.get("sub") for p in places):
        return choices[0]  # e.g. the Naturalist skill and mod, or The End dimension and biome
    mod = W.pages.get(source, {}).get("m")
    return min(places, key=lambda p: (not mod or p.get("m") != mod, p.get("m") != "minecraft", p["slug"]))["key"]


def build_title_re(*, defer_objects=False):
    TITLE_MAP.clear()
    for k, p in W.pages.items():
        t = p["t"]
        if len(t) < 4 or p["k"] in ("perk", "feat") or t.lower() in ("none", "fire", "water", "stone", "wood", "oven"):
            continue
        if p["k"] in ("item", "block") and ns_of(p.get("id", "x:y")) == "minecraft" and not p.get("rc") and not p.get("food"):
            continue
        TITLE_MAP.setdefault(t.lower(), []).append(k)
        if t.lower().startswith("the "):
            TITLE_MAP.setdefault(t.lower()[4:], []).append(k)
    if defer_objects:
        # Reserve complete item names against partial links. The article
        # pass knows all surviving IDs and can handle aliases and repeats.
        for name, keys in TITLE_MAP.items():
            if any(W.pages[k]["k"] in OBJECTS for k in keys):
                keys.clear()
    alts = sorted(TITLE_MAP, key=len, reverse=True)
    if not alts:
        return re.compile(r"(?!x)x")
    return re.compile(r"(?<![\w-])(" + "|".join(re.escape(a) for a in alts) + r")(?![\w-])", re.I)


def summary_for(p: dict) -> str:
    if p.get("d"):
        return p["d"]
    kind = {"item": "an item", "block": "a block", "mob": "a mob", "boss": "a boss", "biome": "a place",
            "npc": "a town folk resident", "potion": "a brew", "food": "a food", "material": "a material",
            "species": "a species", "ingredient": "an alchemy ingredient", "station": "a crafting station",
            "vehicle": "a vehicle", "room": "a room type", "chest": "a loot chest", "mod": "a mod",
            "set": "a set", "structure": "a structure", "mechanic": "a mechanic"}.get(p["k"], "a page")
    src = MODS.get(p.get("m", ""), {}).get("name")
    sub = f" ({esc(p['sub'].lower())})" if p.get("sub") and p["k"] not in ("item",) else ""
    if p.get("mod_hint") == "design" and not p.get("id"):
        src = None
        tail = " It is planned in the design document and not yet in the game."
    else:
        tail = ""
    actt = f", from Act {p['a']}" if p.get("a") is not None else ""
    return f"<p><b>{esc(p['t'])}</b> is {kind}{sub}{f' from {esc(src)}' if src else ''}{actt}.{tail}</p>"


def export(reference: bool = False) -> dict:
    from inventory_pages import ENTITIES
    title_re = build_title_re(defer_objects=not reference)
    out_pages = []
    for p in W.pages.values():
        linked: set = set()
        d = resolve_tokens(summary_for(p) if reference else p.get("d", ""))
        if p.get("tip"):
            d += f"<p class='tip'>“{esc(p['tip'])}”</p>"
        # Kit descriptions are linked by their registered stacks. A broad
        # match here would split “Magic Missile scrolls” at the skill name.
        if reference or p["k"] != "background":
            d = autolink(d, title_re, p["key"], linked, player=not reference)
        if not reference and (tag := CONF.get("article_tags", {}).get(p["slug"])):
            d += f"<p>#{esc(tag)}</p>"
        ib = []
        for lab, val in p["ib"]:
            v = val
            if v.startswith("\u0007"):
                v = autolink(v[1:], title_re, p["key"], linked, player=not reference)
            ib.append([lab, resolve_tokens(v)])
        # Perk labels and prerequisite links come from SkillTable. A perk with
        # an item or place name must still lead to its own node.
        sec = [[h, resolve_tokens(b) if p["k"] == "skill" and not reference
                else autolink(resolve_tokens(b), title_re, p["key"], linked, player=not reference)]
               for h, b in p["sec"]]
        rec = {"s": p["slug"], "t": p["t"], "k": p["k"], "d": d}
        for k in ("id", "m", "a", "sub", "s", "led", "cut", "food", "ore", "biome", "art", "path", "order", "mxp"):
            v = p.get(k)
            if v is not None and k != "s":
                rec[k] = v
        # Preserve bookmarks but distinguish e.g. the Skyslime from the
        # Skyslime Block. Both use the same namespaced path in the game.
        if not reference and p["k"] in ENTITIES and (rid := p.get("id")):
            if p["t"] == player_title(W.name(rid)) and registered(rid):
                rec["t"] = player_title(W.lang.get(f"entity.{ns_of(rid)}.{path_of(rid)}", p["t"]))
        pictured = p.get("pictured") or W.drawn_as.get(p.get("id"))
        if not pictured and not p.get("id"):
            pictured = next((W.drawn_as[rid] for rid, *_ in p.get("var", [])
                             if rid in W.drawn_as and sprite_for(rid) == p.get("s")), None)
        if pictured:
            rec["pictured"] = pictured
        if p.get("brews"):
            rec["brews"] = p["brews"]
        if p.get("perk_art"):
            rec["perk_art"] = p["perk_art"]
        if p["k"] == "act" and (texture := CONF["act_icons"].get(str(p["a"]))):
            if texture in W.tex:
                p["s"] = {"i": texture}
        if p.get("s"):
            rec["sp"] = p["s"]
            W.used_tex.update(sprite_texes(p["s"]))
        if ib:
            rec["ib"] = ib
        if sec:
            rec["sec"] = sec
        rec["c"] = sorted(p["cat"])
        for k in ("rc", "ru"):
            if p.get(k):
                rec[k] = sorted(set(p[k]))
        if p.get("drops"):
            rec["dr"] = merge_drops(p["drops"])
        if p.get("from"):
            seen, fr = set(), []
            for how, key in p["from"]:
                if (how, key) in seen:
                    continue
                seen.add((how, key))
                fr.append([how, W.pages[W.by_id.get(key, key)]["slug"] if W.by_id.get(key, key) in W.pages else key])
            rec["fr"] = fr
        for k in ("hab", "mobs", "usedby"):
            if p.get(k):
                rec[k] = sorted({W.pages[x]["slug"] for x in p[k] if x in W.pages})
        if p.get("nav"):
            rec["nav"] = p["nav"] if p["nav"] not in W.pages else W.pages[p["nav"]]["slug"]
        if p.get("skill"):
            rec["skill"] = W.pages[p["skill"]]["slug"]
        if p.get("quotes"):
            rec["q"] = p["quotes"]
        if p.get("members"):
            rec["mem"] = p["members"]
            rec["memn"] = len(p["members"])
        if p.get("pattern"):
            rec["pat"] = p["pattern"]
        if p.get("var"):
            rec["var"] = p["var"]
        out_pages.append(rec)
    # Items referenced by recipes, drops and links need names and sprites even without pages.
    items = {}
    materials = set()

    def need(rid):
        if rid in items or not rid or rid.startswith("#"):
            return
        key = W.by_id.get(rid)
        own = key and W.pages[key].get("id") == rid  # a variant or material form keeps its own name and sprite
        item_only = not reference and own and W.pages[key]["k"] in ENTITIES and registered(rid)
        if item_only:
            own, key = False, None
        example = W.material_samples.get(rid) if rid in materials else None
        if example:
            sp = sprite_for(example)
        elif own:
            sp = W.pages[key].get("s")
        else:
            sp = sprite_for(rid, item_only=item_only) or (W.pages[key].get("s") if key else None)
        # This developer-only tag member's asset is a deletion notice.
        # Show a real rope from its own tag and identify the sample in context.
        if rid == "bits_n_bobs:test_rope" and not reference:
            rope = "supplementaries:rope"
            if {rid, rope}.issubset(tag_members("c:ropes")) and (example_sp := sprite_for(rope)):
                sp = example_sp
                W.drawn_as[rid] = W.name(rope) + " (same tag)"
        if not sp and (own or rid in CONF.get("looks", {})):
            # A projectile can share the inventory ID of the thrown item.
            sp = look_sprite(rid) or sprite_for(rid)
        if not sp and not reference:
            sp = collection_art.example(rid, W, sprite_for)
        if sp:
            W.used_tex.update(sprite_texes(sp))
        title = W.pages[key]["t"] if own else W.name(rid)
        if rid in materials:
            name = W.lang.get(f"material.{ns_of(rid)}.{path_of(rid)}", title)
            title = f"{name} Tool Material"
            if example:
                W.drawn_as[rid] = player_title(W.name(example))
        items[rid] = {"t": title if reference else player_title(title), **({"s": W.pages[key]["slug"]} if key else {}), **({"sp": sp} if sp else {})}
        if rid in materials:
            items[rid]["material"] = True
        if rid in W.drawn_as:
            items[rid]["pictured"] = W.drawn_as[rid]
    # Catalogue products should not disappear when an unrelated crafting
    # ingredient changes. Share the same member lists with the tag controls.
    catalogues = {} if reference else CONF.get("catalogue_tags", {})
    groups = {key: tag_members(key) for key in catalogues.values()}
    groups = {key: members for key, members in groups.items() if members}
    links = RI.dependencies_of(W.recipes, W.intermediates,
                               roots=(item for members in groups.values() for item in members))
    used = W.recipes + links
    if not reference:
        materials.update(o for r in used if r.get("ty") == "tconstruct:material_melting"
                         for slot in r["in"] for o in slot.get("o", ()))
    from wiki_stations import assign_grids
    assign_grids(used, [r / "data" for _, r in ALL_ROOTS], tag_members)
    for r in used:
        for s in r["in"] + r["out"]:
            for o in s.get("o", []):
                need(o)
    for p in W.pages.values():
        if block := p.get("work_block"):
            need(block)
        station = p.get("led", {}).get("station", "")
        if re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_./-]+", station):
            need(station)
        for e in p.get("drops", []):
            need(e["id"])
        for m in p.get("members", []):
            need(m)
            if m in items and not reference and not (items[m].get("s") or items[m].get("sp")):
                item = items[m]
                item["record"] = collection_art.record(m, W)
                if re.search(r"%(?:\d+\$)?[sd]|§.", item["t"]):
                    item["t"] = pretty(path_of(m))
        for v in p.get("var", []):
            need(v[0])
        if p.get("id"):
            need(p["id"])
    inline_icons: set[str] = set()
    if not reference:
        # The character guide is assembled after the icon cache, outside the class articles.
        from player_tables import backgrounds, species
        inline_icons.update(symbols.TOKEN.findall(species(None) + backgrounds(None)))
    from recipe_parts import RESOURCE, TAG
    from tag_names import tag_label
    tags, references, text_fluids = dict(groups), {}, {}
    for members in groups.values():
        for member in members:
            need(member)
    bare_tags = set()

    def text_references(text, biome=False):
        if ":" not in text:
            return
        keys = TAG.findall(text)
        for rid in RESOURCE.findall(text):
            # In this pack "c" names common tags. For other namespaces
            # require a registry entry and rule out a plain item ID.
            if not rid.startswith("c:") and ("item:" + rid not in W.tags or registered(rid)):
                continue
            if not any(kind + ":" + rid in W.tags for kind in ("item", "block", "fluid")):
                continue
            bare_tags.add(rid)
            keys.append(rid)
        for tag in keys:
            if tag in tags or tag in references or tag in text_fluids:
                continue
            kind, key = tag_registry(tag, biome)
            members = tag_members(key, kind)
            if kind == "fluid":
                text_fluids[tag] = members
            elif kind == "entity_type" or kind in REFERENCE_REGISTRIES:
                references[tag] = (REFERENCE_REGISTRIES.get(kind, "mob"), members)
            else:
                tags[tag] = members
                for member in members:
                    need(member)

    if not reference:
        from player_tables import glyph_references
        from reference_context import replaced_references
        # The removal ledger exists at export time. Its paged destinations
        # are assigned by player_guides after the inventory snapshot.
        for rid in replaced_references({row["id"] for row in REMOVED}):
            need(rid)
        for kind, key in glyph_references():
            if kind == "tag":
                if key not in tags:
                    tags[key] = tag_members(key)
                    for member in tags[key]:
                        need(member)
            else:
                need(key)
    for rec in out_pages:
        # Text references also occur in gates and biome IDs, outside item placeholders.
        fields = [rec.get("id", ""), rec.get("led", {}).get("gate", "")]
        fields.extend(b for _, b in rec.get("sec", []) + rec.get("ib", []))
        fields.append(rec.get("d", ""))
        for text in fields:
            text_references(text, rec["k"] == "biome" and text == rec.get("id"))
        if not reference and rec.get("id", "").startswith("fluid:") and rec["t"].endswith(" fluid tag"):
            key = rec["id"].removeprefix("fluid:")
            if "fluid:" + key in W.tags:
                text_references("#" + key)
                rec["fluid_tag"] = key
                rec["t"] = tag_label(key)
        for blob in [rec.get("d", "")] + [v for _, v in rec.get("ib", [])] + [b for _, b in rec.get("sec", [])]:
            if "data-symbol=" in blob:
                inline_icons.update(symbols.TOKEN.findall(blob))
            for m in re.finditer(r"data-i='([^']+)'", blob):
                v = html.unescape(m.group(1))
                if not v.startswith("#"):
                    need(v)
    for r in used:
        for s in r["in"] + r["out"]:
            for t in s.get("tags", [s["tag"]] if s.get("tag") else []):
                if t not in tags:
                    tags[t] = tag_members(t)
                    for member in tags[t]:
                        need(member)
    if not reference:
        # Both are rendered *after* the snapshot. Bind their visible tag
        # references while the complete pack registries are still present.
        import matrix_pages
        for sections in matrix_pages.sections({"meta": {}, "pages": out_pages}).values():
            for _, body in sections:
                text_references(body)
        for folder in ("sections", "tables"):
            for file in sorted((HERE / "field" / folder).glob("*.json")):
                text_references(file.read_text(encoding="utf-8"))

    # The chain shows the same bucket or texture as the other wiki views.
    fluids, fluid_icons = {}, {}

    def need_fluid(fluid):
        if fluid in fluids:
            return
        name = W.name(fluid.lstrip("#"))
        if not reference:
            key = f"fluid.{ns_of(fluid)}.{path_of(fluid)}"
            name = player_title(W.lang.get(key, name))
        fluids[fluid] = name
        if not fluid.startswith("#") and (sp := fluid_sprite(fluid) or sprite_for(fluid)):
            fluid_icons[fluid] = sp
            W.used_tex.update(sprite_texes(sp))

    for r in used:
        for s in r["in"] + r["out"]:
            if s.get("fl"):
                group = tag_members(s["ft"], "fluid") if s.get("ft") else []
                for fluid in dict.fromkeys([*(s.get("fo") or [s["fl"]]), *group]):
                    need_fluid(fluid)
    for group in text_fluids.values():
        for fluid in group:
            need_fluid(fluid)
    navs = build_navs()
    # Every other id a page holds (variants, material forms), for the game's look-up key: #id/<id> lands on its page.
    ids = {rid: W.pages[key]["slug"] for rid, key in W.by_id.items()
           if key in W.pages and rid not in items and W.pages[key].get("id") != rid}
    W.used_tex.update(inline_icons)
    from article_reference import room_rules
    return {"rooms": room_rules(tag_members), "catalogue_tags": {c: key for c, key in catalogues.items() if key in groups},
            "reference_tags": references, "text_fluids": text_fluids, "bare_tags": sorted(bare_tags),
            "fluid_icons": fluid_icons, "intermediates": links, "tools": tag_members("exile_core:tools"), "inline_icons": sorted(inline_icons), "pages": out_pages, "recipes": W.recipes, "items": items, "ids": ids, "tags": tags, "fluids": fluids,
            "acts": {str(k): v for k, v in sorted(ACT_NAMES.items())}, "navs": navs,
            "mods": {k: v["name"] for k, v in MODS.items()}}


def build_navs() -> dict:
    """Navboxes: grouped link tables shown at the foot of member pages."""
    navs = {}
    def by(pred, group):
        g = defaultdict(list)
        for p in W.pages.values():
            if pred(p):
                g[group(p)].append(p)
        return [[k, [[x["slug"], x["t"]] for x in sorted(v, key=lambda x: (x.get("a") if x.get("a") is not None else 99, x["t"], x["slug"]))]]
                for k, v in sorted(g.items(), key=lambda kv: str(kv[0]))]
    def act_label(p):
        return f"Act {p['a']}" if p.get("a") is not None else "Unplaced"
    def act_sort(groups):
        return sorted(groups, key=lambda g: (int(g[0].split()[1]) if g[0].startswith("Act ") else 99))
    navs["bosses"] = {"t": "Bosses", "g": [["Ladder", [[p["slug"], p["t"]] for p in sorted((p for p in W.pages.values() if p["k"] == "boss"), key=lambda p: (p.get("order") or 50, p["t"], p["slug"]))]]]}
    navs["skills"] = {"t": "Skills", "g": by(lambda p: p["k"] == "skill", lambda p: p.get("sub", ""))}
    navs["potions"] = {"t": "Alchemy", "g": by(lambda p: p["k"] in ("potion", "ingredient"), lambda p: (p.get("sub") or "Brew") + ("s" if p["k"] == "potion" and not (p.get("sub") or "").endswith("s") else "") if p["k"] == "potion" else "Ingredients")}
    navs["npcs"] = {"t": "Town folk", "g": by(lambda p: p["k"] == "npc", lambda p: MODS.get(p.get("m", ""), {}).get("name", "Town folk"))}
    navs["biomes"] = {"t": "Places", "g": by(lambda p: p["k"] == "biome", lambda p: p.get("sub") or "Biomes and places")}
    navs["materials"] = {"t": "Materials", "g": act_sort(by(lambda p: p["k"] == "material", act_label))}
    navs["food"] = {"t": "Food", "g": by(lambda p: p["k"] == "food", lambda p: pretty((p.get("food") or {}).get("tier", "") or p.get("sub") or "Dishes"))}
    navs["species"] = {"t": "Flora and fauna", "g": act_sort(by(lambda p: p["k"] == "species", act_label))}
    navs["feats"] = {"t": "Feats and backgrounds" if any(p["k"] == "feat" for p in W.pages.values()) else "Backgrounds", "g": by(lambda p: p["k"] in ("feat", "background"), lambda p: TYPE_LABEL[p["k"]])}
    for sk in [p for p in W.pages.values() if p["k"] == "skill"]:
        g = defaultdict(list)
        for pk in W.pages.values():
            if pk["k"] == "perk" and pk.get("skill") == sk["key"]:
                g[pk["sub"]].append(pk)
        navs[sk["slug"]] = {"t": f"{sk['t']} perks", "g": [[b, [[x["slug"], x["t"]] for x in v]] for b, v in g.items()]}
    for ns, m in MODS.items():
        mem = [p for p in W.pages.values() if p.get("m") == ns and p["k"] in ("item", "block", "mob", "boss", "food", "biome", "npc")]
        if mem and ns != "minecraft" and len(mem) <= 250:
            g = defaultdict(list)
            for p in mem:
                g[TYPE_LABEL[p["k"]]].append([p["slug"], p["t"]])
            navs["mod-" + ns] = {"t": m["name"], "g": [[k, sorted(v, key=lambda x: (x[1], x[0]))] for k, v in sorted(g.items())]}
    return navs


def nav_for(p) -> list[str]:
    return []


def player_link(match: re.Match) -> str:
    """Only link deliberate mentions. 'Lead the boss' is not a metal reference."""
    target, _, label = match[1].partition("|")
    label = label or target
    if target.startswith("adv:"):
        from advancements import slug
        return W.link(slug(target[4:]), label)
    if target.startswith("guide-") or target in ("advancements", "periodic-table", "removed-content", "cat-skills"):
        return W.link(target, label)
    if ":" in target:
        page = W.pages.get(W.by_id.get(target, target))
        return W.link(page["key"], label) if page else label
    page = W.find(target)
    # The fuzzy index folds "Apotheosis (default)" into "Apotheosis".
    if not page or page["t"].casefold() != target.casefold():
        page = next((p for p in W.pages.values() if p["t"].casefold() == target.casefold()), page)
    if page and norm(page["t"]) == norm(target):
        return W.link(page["key"], label)
    return label


def player_guides() -> list[dict]:
    out = []
    for g in CONF["guides"]:
        slug = g["slug"]
        if (HERE / "player" / f"{slug}.md").is_file():
            text = (HERE / "player" / f"{slug}.md").read_text(encoding="utf-8")
            if not text.strip() or gameplay_text(text) != text.strip():
                raise ValueError(f"Review player guide for editorial notes: {slug}")
            text = re.sub(r"\[\[([^\]\n]+)\]\]", player_link, text)
            body = resolve_tokens(md_block(text, heading_offset=0))
        else:
            raise ValueError(f"Missing player guide: {slug}")
        out.append({"s": slug, "t": g["title"], "k": "guide", "blurb": g["blurb"],
                    "gen": g.get("generated"), "section": g["section"], "topics": g["topics"], "html": body})
    # Keep the lookup URL, but only show replacements that resolve to live pages.
    rows = []
    seen = {}
    for r in sorted(REMOVED, key=lambda r: r["t"].casefold()):
        target = W.pages.get(W.by_id.get(r["by"]))
        if not target or target.get("id") == r["id"] or not r["id"]:
            continue
        # Deduplicate a label only within the same destination. Keep each
        # source ID addressable even when several mods supply the same name.
        pair = r["t"], target["key"]
        if pair not in seen:
            seen[pair] = len(rows), r["id"]
            old = W.link(target["key"], lookup_label(r["id"], r["t"]))
            current = W.link(target["key"])
            rows.append(f'<tr id="equivalent-{esc(r["id"])}"><td>{old}</td><td>{current}</td></tr>')
        W.equivalents[r["id"]] = seen[pair]
    table = ("<div class='tw'><table class='wt'><thead><tr><th>Looking For</th><th>Use</th></tr></thead>"
             f"<tbody>{''.join(rows)}</tbody></table></div>") if rows else "<p>See the everyday tasks guide for equipment and supplies.</p>"
    out.append({"s": "removed-content", "t": "Item Equivalents", "k": "guide", "section": "Reference",
                "blurb": "Find the item that serves the same purpose.", "html": resolve_tokens(table)})
    return out


def guides(doc: Doc, reference: bool) -> list[dict]:
    out = reference_guides(doc) if reference else player_guides()
    if W.elements:
        out.append({"s": "periodic-table", "t": "The Chemist's Chart", "k": "guide", "section": "Reference", "gen": "elements", "html": "",
                    "blurb": "The elements in your items, arranged by act."})
    if reference:
        title_re = build_title_re()
        for g in out:
            g["html"] = autolink(g["html"], title_re, "", set())
    return out


def reference_guides(doc: Doc) -> list[dict]:
    out = []
    for g in CONF["guides"]:
        if g.get("player_only"):
            continue
        body = []
        for fname, heading in g.get("from", []):
            sec = doc.get(fname, heading)
            if sec is None:
                WARN.append(f"guide section not found: {fname} / {heading}")
                continue
            body.append(f"<h2>{esc(heading)}</h2>" + md_block(sec))
        out.append({"s": g["slug"], "t": g["title"], "k": "guide", "blurb": g.get("blurb", ""), "gen": g.get("generated"),
                    "html": "\n".join(body)})
    out.append({"s": "removed-content", "t": "Removed content", "k": "guide", "blurb": "What the pack cuts, hides or merges, and what replaces each",
                "html": resolve_tokens(removed_html())})
    fam_dir = LEDGER_ROOT / "docs/progression/families"
    if fam_dir.is_dir():
        for f in sorted(fam_dir.glob("*.md")):
            txt = f.read_text(encoding="utf-8")
            m = re.match(r"#\s+(.*)", txt)
            title = m.group(1).split(":", 1)[-1].strip() if m else pretty(f.stem)
            body = re.sub(r"^#\s.*\n", "", txt, count=1)
            out.append({"s": "ledger-" + slugify(f.stem), "t": title[:1].upper() + title[1:], "k": "guide", "grp": "ledger",
                        "blurb": f"Progression ledger notes: {f.stem}", "html": md_block(body)})
    dc = LEDGER_ROOT / "docs/progression/DESIGN-CALLS.md"
    if dc.is_file():
        out.append({"s": "ledger-design-calls", "t": "Design calls", "k": "guide", "grp": "ledger",
                    "blurb": "Calls the ledger made with a default, for Ian to confirm", "html": md_block(re.sub(r"^#\s.*\n", "", dc.read_text(encoding="utf-8"), count=1))})
    return out


# ---------------------------------------------------------------- main

ALL_ROOTS: list[tuple[str, Path]] = []


def git_rev() -> str:
    try:
        return subprocess.run(["git", "-C", str(ROOT), "rev-parse", "--short", "HEAD"], capture_output=True, text=True).stdout.strip()
    except Exception:
        return ""


ITEM_KINDS = ("item", "block", "food", "ingredient", "material", "fluid")


def is_thing(p: dict) -> bool:
    """An item-like page that has a makeup: not a status effect or enchantment the ledger lists as an item row."""
    kind = LEDGER_ROWS.get(p.get("id"), {}).get("kind")
    return (p["k"] in ITEM_KINDS and p.get("sub") not in ("Effect", "Enchantment")
            and kind not in {"combo", "multiblock", "modifier"})


def item_makeups(pages: list[dict]) -> dict[str, list[str]]:
    """Every item's elements (makeup.py; raw materials in makeup.json), solved over every recipe in the pack:
    the repository's and the mod jars' (read_recipes), with the jars' tags already merged."""
    recs: list[dict] = list(W.recipes)
    tag_index: dict[str, list[str]] = defaultdict(list)
    for k in list(W.tags):
        kind, _, tag = k.partition(":")
        if kind == "item":
            for m in tag_members(tag):
                tag_index[m].append(tag)
    names = {p["id"]: p["t"] for p in pages if p.get("id") and p["k"] in ITEM_KINDS}
    rules = json.loads((HERE / "makeup.json").read_text(encoding="utf-8"))
    rules["rules"] += [{"re": str(e["name"]).replace("_", " ") + r"\b", "el": str(e["abbreviation"])}  # 'chemlib:xenon_gas' is xenon
                       for e in W.elements if e.get("name") and e.get("abbreviation")]
    solver = MK.Solver(rules)
    every = set(names) | {k.replace(":item/", ":", 1) for k in W.models if ":item/" in k and "/" not in k.split(":item/", 1)[1]}
    materials = json.loads((HERE / "item_materials.json").read_text(encoding="utf-8"))
    solver.fixed.update(IC.profiles(materials["fixed"]))
    if W.elements:
        substances = IC.chemicals(W.elements, W.compounds)
        for key in every:
            if key.startswith("chemlib:") and (symbols := IC.chemical_form(key.split(":")[1], substances)):
                solver.fixed[key] = symbols
    return solver.solve(every, recs, lambda i: tag_index.get(i, ()), names)


def element_table(pages: list[dict], doc: Doc, makeups: dict[str, list[str]]) -> list[dict]:
    """The Chemist's Chart (design doc, Chemistry and alchemy): the real elements the ledger names (chemlib:<element>,
    its dust, ingot ...) or some item's makeup holds, so there are no dead squares, plus the Starfall elements from
    the design and Materials tabs. Each square links to its material page, else its item, and lists items it is in."""
    by_title: dict[str, list[dict]] = defaultdict(list)
    for p in pages:
        by_title[p["t"].lower()].append(p)
    by_id = {p["id"]: p for p in pages if p.get("id")}

    def find(*names: str):
        for name in names:
            cands = by_title.get(name.lower(), [])
            p = (next((q for q in cands if q["k"] == "material"), None) or by_id.get("chemlib:" + name.lower().replace(" ", "_"))
                 or next((q for q in cands if q["k"] in ("item", "block", "ingredient")), None))
            if p:
                return p["s"], p.get("a")
        return "", None

    acts: dict[str, int] = {}
    for iid, r in LEDGER_ROWS.items():
        m = re.fullmatch(r"chemlib:([a-z]+?)(?:_(?:dust|ingot|nugget|plate|bucket|block))?", iid)
        if m and str(r.get("act", "")).isdigit():
            acts[m.group(1)] = min(acts.get(m.group(1), 99), int(r["act"]))
    page_ids = {p["id"] for p in pages if p.get("id") and p["k"] in ITEM_KINDS}
    used = {y for i, m in makeups.items() if i in page_ids for y in m}  # hidden items (ChemLib's other elements) don't count
    real = E.table([e for e in W.elements if e.get("name") in acts or e.get("abbreviation") in used], lambda n: find(n))
    for e in real:  # the ledger's act wins: it is when the element can be isolated, not when its metal shows up
        e["a"] = acts.get(e["n"].lower(), e["a"])
        srcs = CONF.get("chart_sources", {}).get(e["n"].lower(), [])
        if not e["s"] and srcs:  # no page of its own: link the material it comes from
            hit = next((t for t in srcs if find(t)[0]), "")
            e["s"], e["src"] = (find(hit)[0], f"In {hit.lower()}") if hit else ("", "")
    jobs = {r[0]: r for r in (doc.table("design.md", "Chemistry and alchemy") or ([], []))[1]}
    mats = (doc.table("materials.md", "Fantasy elements") or ([], []))[1]
    out = real + E.fantasy(mats, jobs, find)
    page_of = {p["id"]: p for p in pages if p.get("id") and p["k"] in ITEM_KINDS}
    holders: dict[str, list[tuple]] = defaultdict(list)
    names = {e["y"]: e["n"].lower() for e in out}
    for iid, m in makeups.items():
        p = page_of.get(iid)
        if p:
            for i, y in enumerate(m):
                rank = {"material": 0, "ingredient": 1}.get(p["k"], 2)  # examples: materials first, then early acts
                act = p.get("a") if isinstance(p.get("a"), int) else 99
                named = names.get(y, "~") not in p["t"].lower()  # "Iron Ingot" before "Belt"
                holders[y].append((i, named, len(m), rank, act, p["t"], p["s"], p.get("a")))
    for e in out:
        hs = sorted(holders.get(e["y"], []))
        e["fam"] = E.family(e["z"])
        e["in"] = len(hs)
        e["ex"] = list({h[5]: [h[6], h[5]] for h in reversed(hs)}.values())[::-1][:8]  # simplest first, one per title
        if not e.get("fan") and e["n"].lower() not in acts:  # in the world, but no ledger row isolates it yet
            seen = [h[7] for h in hs if isinstance(h[7], int)]
            e["a"], e["iso"] = (min(seen) if seen else None), False
    missing = used - {e["y"] for e in out}
    if missing:
        WARN.append(f"makeup.json names elements the chart lacks: {' '.join(sorted(missing))}")
    return out


@dataclass(frozen=True)
class Chemistry:
    by_item: dict[str, list[str]]
    minerals: dict[str, str]
    formulas: dict[str, str]


def chemistry(pages: list[dict], *, authoring: bool) -> Chemistry:
    """Published item facts come from the same two files as MakeupData.loadBuiltIn."""
    from player_tables import CORE, read, resources
    if authoring:
        rules = read(HERE / "makeup.json")
        items = item_makeups(pages)
        formulas = rules.get("formulas", {})
        materials = json.loads((HERE / "item_materials.json").read_text(encoding="utf-8"))
        IC.author(items, materials, rules.get("minerals", {}), formulas, W.elements, W.compounds,
                  read(CORE / "makeup/structures.json").get("assemblies", {}),
                  read(CORE / "makeup/compounds.json") if W.elements else {})
        return Chemistry(items, rules.get("minerals", {}), formulas)

    table = read(resources("exile_core") / "assets/exile_core/makeup.json")
    parts = read(CORE / "makeup/compounds.json")
    compounds = {key: c["elements"] for key, c in parts["compounds"].items()}
    items = MK.merge_compounds(table["items"], compounds, parts["items"])
    IC.generated(items, (p["id"] for p in pages if p.get("id")),
                 read(resources("exile_core") / "assets/exile_core/material_families.json"))
    return Chemistry(items, table["minerals"], table["formulas"])


def formula_elements(formula: str) -> list[str]:
    """The element symbols a formula names, in order, once each: "Ca₃(PO₄)₂" -> Ca P O."""
    return list(dict.fromkeys(re.findall(r"[A-Z][a-z]?", formula)))


def makeup_file(source: Chemistry, elements: list[dict], *, displayed: set[str]) -> dict:
    """Include displayed IDs even when a built-in mod has no separate jar or index page."""
    keep = loaded_mods()

    def included(item: str) -> bool:
        return item in displayed or ns_of(item) in keep

    about = ("Item elements from Exile Core's built-in element and compound tables." if displayed else
             "Generated by tools/wiki/build.py --makeup-out from tools/wiki/makeup.json; do not edit.")
    return {"_about": about,
            "elements": {e["y"]: {"name": e["n"], "color": e["col"], **({"act": e["a"]} if e.get("a") is not None else {})} for e in elements},
            "items": {i: " ".join(m) for i, m in sorted(source.by_item.items()) if included(i)},
            "minerals": {i: m for i, m in sorted(source.minerals.items()) if included(i)},
            "formulas": {i: f for i, f in sorted(source.formulas.items()) if included(i)}}


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--reference", action="store_true",
                    help="the reference build: include standalone perks, feats and internal skill gates")
    ap.add_argument("--out", default=str(HERE / "dist"), help="where the static site goes (cleared first)")
    ap.add_argument("--vanilla", default=CONF.get("vanilla_assets"))
    ap.add_argument("--jars", help="a folder of mod jars (tools/wiki/fetch_jars.py) for third-party names, models and textures")
    ap.add_argument("--makeup-out", help="also write the item makeups Exile Core's tooltips read, e.g. mods/exile-core/src/main/resources/assets/exile_core/makeup.json")
    ap.add_argument("--makeup-missing", help="write the ids of the item pages with no makeup to this file, one a line (#373)")
    ap.add_argument("--ledger-root", help="a checkout whose docs/progression ledger (and exile-progression data pack) to read, e.g. an unmerged branch")
    a = ap.parse_args()

    global LEDGER_ROOT
    if a.ledger_root:
        LEDGER_ROOT = Path(a.ledger_root).resolve()
    ALL_ROOTS.extend(all_roots())
    W.local_mods.update(JD.local_providers(ROOT))
    extra = LEDGER_ROOT / "datapacks" / "exile-progression"
    if LEDGER_ROOT != ROOT and extra.is_dir():
        ALL_ROOTS.append(("exile-progression", extra))
    read_assets(ALL_ROOTS)
    from wildlife_models import local_models
    for namespace, name, geometry in local_models():
        W.geo.setdefault(f"{namespace}:entity/{name}", geometry)
    W.residents = Residents(ALL_ROOTS)
    read_portraits()
    read_vanilla(a.vanilla)
    read_jars(a.jars or (str(HERE / '.jars') if (HERE / '.jars').is_dir() else None))
    read_art_packs()
    if not a.reference:
        import pack_figures
        # Registry and recipe data stay usable even where the original
        # graphics are licensed for the private pack alone.
        for pool in (W.tex, W.geo):
            for key in list(pool):
                if key.startswith(pack_figures.PRIVATE):
                    del pool[key]
        W.public_symbols = pack_figures.public_symbols(W.tex, W.drawn_as, sprite_for)
    check_bedrock(Path(a.jars or HERE / '.jars') / 'bedrock')
    inputs = RI.inputs(Path(a.jars or HERE / ".jars"))
    if inputs:
        for key, tag in RI.shared_tags(inputs[1]):
            RI.merge_tag(W.tags[key], tag, optional_member(key))
    for key, tag in W.jar_tag_data:
        RI.merge_tag(W.tags[key], tag, optional_member(key))
    W.jar_tag_data.clear()
    read_tags(ALL_ROOTS)
    W.drinks = inventory_art.brews(exile_dirs("beverages"))
    for fluid, description in OBJECT_ART.get("fluids", {}).items():
        W.liquids.setdefault(fluid, description)
    design = (HERE / CONF["design_src"]).resolve()
    book = design.parent / "book.json"
    doc = Doc(design, None if a.reference or not book.is_file() else json.loads(book.read_text(encoding="utf-8")).get("player", {}))
    read_lang_entries()
    read_our_mods(a.reference)
    n_ledger = read_ledger()
    read_recipes(ALL_ROOTS, inputs[0] if inputs else None)
    W.recipes.extend(station_recipes(exile_dirs("")))
    W.recipes = [row for row in W.recipes if usable_recipe(row)]
    read_loot(ALL_ROOTS)
    read_skills()
    read_food()
    read_alchemy(a.reference)
    read_frontier()
    read_ores()
    read_machine_xp()
    if a.reference:
        read_design_tables(doc)
    else:
        read_player_progression()
    read_pack()
    hidden_skill_pages = 0 if a.reference else player_build()  # before the ledger tables are drawn
    ledger_mod_pages(a.reference)
    finalize(doc, bool(a.vanilla), a.reference)
    data = export(a.reference)
    data["guides"] = guides(doc, a.reference)
    authoring = a.reference or bool(a.makeup_out)
    source = chemistry(data["pages"], authoring=authoring)
    makeups = source.by_item
    data["elements"] = element_table(data["pages"], doc, makeups)
    for p in data["pages"]:
        if p.get("id") in makeups and is_thing(p):
            p["mk"] = " ".join(makeups[p["id"]])
        if p.get("id") in source.formulas and is_thing(p):
            p["fm"] = source.formulas[p["id"]]
        if p["k"] in ITEM_KINDS:  # an ore's mineral; a material page lists each of its ores' (Iron: hematite, magnetite)
            ores = [(t, source.minerals[i]) for i, t, *_ in [(p.get("id"), p.get("t"))] + (p.get("var") or []) if i in source.minerals]
            if ores:
                one = {m for _, m in ores}
                p["min"] = one.pop() if len(one) == 1 else "; ".join(dict.fromkeys(f"{t}: {m}" for t, m in ores))
    displayed = set() if authoring else {p["id"] for p in data["pages"] if p.get("id") and is_thing(p)}
    mk_file = makeup_file(source, data["elements"], displayed=displayed)
    data["meta"] = {"title": CONF["title"], "tagline": CONF["tagline"], "built": dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%d %H:%M UTC"),
                    "rev": git_rev(), "ledger_rows": n_ledger, "design_doc": CONF["design_doc"], "compendium": CONF["compendium"],
                    "gallery": CONF["gallery"], "vanilla": bool(a.vanilla), "reference": bool(a.reference)}
    from advancement_art import collect
    data["adv_icons"] = collect(data, sprite_for, look_sprite, lambda spec: W.used_tex.update(sprite_texes(spec)))
    if not a.reference and any(key.startswith(pack_figures.PRIVATE) for key in W.used_tex if key in W.tex):
        raise ValueError("Private pack texture in public wiki")
    tex = {t: (v if isinstance(v, bytes) else v.read_bytes()) for t in sorted(W.used_tex) if (v := W.tex.get(t)) is not None}
    # Normalize interlaced source PNGs before hashing. Old negative icon cache
    # entries were written by the non-interlaced reader under the original bytes.
    from icons import decode, encode
    for key, data_bytes in tex.items():
        if data_bytes[:4] == b"\x89PNG" and data_bytes[28:29] == b"\x01":
            if pixels := decode(data_bytes):
                tex[key] = encode(pixels)
    tex.update({"portrait:" + k: f.read_bytes() for k, f in W.portraits.items()})
    quads = {k: W.quads[k] for k in sorted(W.used_quads) if W.quads.get(k)}
    data["meta"]["sprites"] = len(tex) + len(quads)

    counts = defaultdict(int)
    for p in data["pages"]:
        counts[p["k"]] += 1
    report = (f"{len(data['pages'])} pages ({', '.join(f'{k} {v}' for k, v in sorted(counts.items()))}), "
              f"{len(data['recipes'])} recipes, {len(data['guides'])} guides, {len(tex)} textures, {len(quads)} models, ledger rows {n_ledger}; "
              f"{'reference build' if a.reference else f'player build ({hidden_skill_pages} perk and feat pages left out)'}; "
              f"makeups for {sum(1 for p in data['pages'] if p.get('mk'))} of {sum(1 for p in data['pages'] if p.get('id') and is_thing(p))} item pages, {len(mk_file['items'])} ids in all")
    no_mk = sorted(p["id"] for p in data["pages"] if p.get("id") and is_thing(p) and not p.get("mk"))
    if no_mk:  # what #373 still has to cover, by mod
        by_ns = Counter(ns_of(i) for i in no_mk).most_common()
        report += f" (none yet: {', '.join(f'{n} {c}' for n, c in by_ns[:10])}{', ...' if len(by_ns) > 10 else ''})"
    if a.makeup_missing:
        Path(a.makeup_missing).write_text("".join(i + "\n" for i in no_mk), encoding="utf-8")
    mk_json = json.dumps(mk_file, indent=0, ensure_ascii=False, sort_keys=False)
    if a.makeup_out:
        # The tooltip also needs labels for elements with no public chart page.
        from player_tables import CORE, read
        chart = read(CORE / "element_chart/chart.json")["elements"]
        for element in E.table(W.elements, lambda _: ("", None)):
            mk_file["elements"].setdefault(element["y"], {
                "name": element["n"], "color": element["col"], "tooltip_only": element["y"] not in chart})
        materials = json.loads((HERE / "item_materials.json").read_text(encoding="utf-8"))
        mk_file["estimates"] = IC.estimated_keys(mk_file["items"], materials)
        Path(a.makeup_out).write_text(json.dumps(mk_file, indent=0, ensure_ascii=False) + "\n", encoding="utf-8")
        import compounds as CP  # noqa: E402  the compound layer Exile Core's Makeup API reads, checked against this chart (#974)
        CP.write(chart=set(mk_file["elements"]))
    if not a.check:
        import sitegen  # noqa: E402  the static pages, icons and search index
        import matrix_pages  # noqa: E402  the compatibility matrix on mod pages
        out = Path(a.out)
        if not a.reference and W.jar_ns:
            from inventory_pages import collect, illustrate_collections, inactive_fluids
            data["equivalents"] = W.equivalents
            data["hidden_items"] = sorted(W.unavailable)
            excluded = W.unavailable | {r["id"] for r in REMOVED}
            collect(data, excluded, W.blockstates, W.drawn_as, registered,
                    fluid_exclusions=inactive_fluids(LEDGER_ROWS))
            illustrate_collections(data, pretty)
        sitegen.save_snapshot(data, tex, quads, W.art)
        n = sitegen.write_site(data, tex, quads, W.art, out, matrix_pages.sections(data))["html"]  # includes inventory
        (out / "makeup.json").write_text(mk_json, encoding="utf-8")  # what Exile Core's tooltips read, also served
        report += f"; {n} HTML files in {out}"
    print(report)
    for w in WARN[:40]:
        print("warning:", w)
    return 0


if __name__ == "__main__":
    sys.exit(main())

