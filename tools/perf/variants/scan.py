"""Inventory all providers independently. Counts are file coverage, not registry or precedence guesses."""
from collections import Counter, defaultdict
from hashlib import file_digest, sha256
from io import BytesIO
import json
from pathlib import Path
import re
import sys
import tomllib
from zipfile import ZipFile, is_zipfile


ASSET = re.compile(r"assets/([a-z0-9_.-]+)/(blockstates|models)/([a-z0-9_./-]+)\.json$")
DATA = re.compile(r"data/([a-z0-9_.-]+)/(recipe|loot_table|tags/item|tags/block|exile/[^/]+)/(.+)\.json$")
ID = re.compile(r"[a-z0-9_.-]+:[a-z0-9_./-]+")
FURNITURE = ("_bench", "_couch", "_fancy_bed", "_table")
TABLES = {"exile/" + name for name in ("furniture", "foods", "skill_xp", "act_xp", "machine_xp", "recipe_skills",
                                                       "emporium", "field_finds", "perk_uses", "genome_strip",
                                                       "wield", "sky_workings")}


def furniture(key):
    return key.startswith("everycomp:hc/") and key.endswith(FURNITURE)


def strings(node):
    if isinstance(node, dict):
        for child in node.values():
            yield from strings(child)
    elif isinstance(node, list):
        for child in node:
            yield from strings(child)
    elif isinstance(node, str) and ID.fullmatch(node):
        yield node


def archive(source, label, audit):
    with ZipFile(source) as z:
        metadata = "META-INF/jarjar/metadata.json"
        declared = set()
        if metadata in z.namelist():
            declared.update(entry["path"] for entry in json.loads(z.read(metadata)).get("jars", []))
        for entry in z.infolist():
            path = entry.filename
            if path.endswith(".json"):
                if path.startswith(("assets/", "data/")):
                    audit.file(label, path, lambda: z.read(entry))
                elif (match := re.search(r"/(assets|data)/", path)):
                    # Built-in packs and version overlays are possible providers.
                    nested = path[match.start() + 1:]
                    if ASSET.fullmatch(nested) or DATA.fullmatch(nested):
                        audit.count["nested_files"] += 1
                        audit.file(label + "!" + path[:match.start()], nested, lambda: z.read(entry))
            elif path.endswith(".zip"):
                content = BytesIO(z.read(entry))
                if is_zipfile(content):
                    audit.count["embedded_zips"] += 1
                    archive(content, label + "!" + path, audit)
            elif path.endswith(".jar") or path in declared:
                if not path.startswith("META-INF/jarjar/"):
                    audit.count["embedded_elsewhere"] += 1
                audit.count["embedded"] += 1
                archive(BytesIO(z.read(entry)), label + "!" + path, audit)


def directory(root, label, audit):
    for prefix in ("assets", "data"):
        for path in sorted((root / prefix).rglob("*.json")):
            audit.file(label, path.relative_to(root).as_posix(), path.read_bytes)


class Census:
    def __init__(self, path):
        self.path = path
        path.mkdir(exist_ok=True, parents=True)
        self.count = Counter()
        self.refs = defaultdict(set)
        self.items = set()
        self.blocks = set()
        self.recipes = set()
        self.resources = set()
        self.roles = defaultdict(Counter)
        self.tables = defaultdict(Counter)
        self.rows = defaultdict(dict)
        self.errors = []
        self.digest = sha256()
        self.states = (path / "variants.tsv").open("w", encoding="utf-8")
        self.pilot = (path / "furniture.tsv").open("w", encoding="utf-8")
        self.parts = (path / "multipart.tsv").open("w", encoding="utf-8")

    def file(self, label, path, fetch):
        asset = ASSET.fullmatch(path)
        data = DATA.fullmatch(path) if not asset else None
        if not asset and not data:
            return
        ns, kind, name = (asset or data).groups()
        key = ns + ":" + name
        self.count[kind] += 1
        if kind == "recipe":
            self.recipes.add(key)
        if asset:
            self.resources.add(ns + ":" + kind + "/" + name + ".json")
            if kind == "models":
                if name.startswith("item/"):
                    self.items.add(ns + ":" + name[5:])
                return
            self.blocks.add(key)
        raw = fetch()
        self.digest.update((label + "\0" + path + "\0").encode())
        self.digest.update(sha256(raw).digest())
        try:
            root = json.loads(raw)
        except (ValueError, UnicodeError) as ex:
            self.errors.append([label, path, str(ex)])
            return
        if asset:
            choices = root.get("variants") if isinstance(root, dict) else None
            if isinstance(root, dict) and "multipart" in root:
                self.count["multipart"] += 1
                print(key, json.dumps({"multipart": root["multipart"]}, separators=(",", ":")),
                      sep="\t", file=self.parts)
            if not isinstance(choices, dict) or not choices:
                self.count["no_named_map"] += 1
                return
            # Report named and multipart outputs separately. Predicate evaluation requires a live state.
            if "multipart" in root:
                self.count["mixed"] += 1
            self.count["maps"] += 1
            self.count["keys"] += len(choices)
            stream = self.pilot if furniture(key) else self.states
            if stream is self.pilot:
                self.count["furniture_maps"] += 1
                self.count["furniture_keys"] += len(choices)
            print(key, json.dumps({"variants": choices}, separators=(",", ":")), sep="\t", file=stream)
        elif kind.startswith("exile/"):
            if isinstance(root, dict) and kind in TABLES:
                if key in self.rows[kind]:
                    self.count["overlaid_tables"] += 1
                self.rows[kind][key] = root
            if isinstance(root, dict):
                entries = root.get("entries", root)
                if isinstance(entries, dict):
                    rows = ((k, v) for k, v in entries.items() if not k.startswith("_"))
                elif isinstance(entries, list):
                    rows = ((e.get("id"), {k: v for k, v in e.items() if k != "id"})
                            for e in entries if isinstance(e, dict))
                else:
                    return
                for item, row in rows:
                    if isinstance(item, str) and ID.fullmatch(item):
                        self.tables[kind][json.dumps(row, sort_keys=True)] += 1
        else:
            for item in set(strings(root)):
                self.refs[kind].add(item)
                self.roles[item][kind] += 1

    def finish(self):
        self.pilot.close()
        self.states.close()
        self.parts.close()
        files = sorted(self.resources)
        (self.path / "recipe-ids").write_text("".join(key + "\n" for key in sorted(self.recipes)))
        with (self.path / "tables.tsv").open("w") as out:
            print("table", "direct_ids", "payloads", sep="\t", file=out)
            for kind, values in sorted(self.tables.items(), key=lambda entry: -entry[1].total()):
                print(kind, values.total(), len(values), sep="\t", file=out)
        (self.path / "paths").write_text("".join(key + "\n" for key in files))
        with (self.path / "coverage.tsv").open("w") as out:
            print("id", "item_model", "blockstate", "recipe", "loot_table", "tags/item", "tags/block",
                  sep="\t", file=out)
            for item in sorted(self.items | self.blocks | self.roles.keys()):
                print(item, int(item in self.items), int(item in self.blocks),
                      *(self.roles[item][field] for field in ("recipe", "loot_table", "tags/item", "tags/block")),
                      sep="\t", file=out)
        for kind, rows in self.rows.items():
            (self.path / (kind.split("/")[1] + ".json")).write_text(json.dumps(rows, separators=(",", ":")))
        print(self.path.name, {k: n for k, n in sorted(self.count.items()) if not k.startswith("exile/") or k in TABLES})
        print("distinct file paths", len(files), "item models", len(self.items), "blockstates", len(self.blocks),
              "same name", len(self.items & self.blocks), "explicit references",
              {k: len(v) for k, v in self.refs.items()})
        print("table rows and distinct payloads", {k: (v.total(), len(v)) for k, v in self.tables.items() if k in TABLES})
        print("raw blockstate and data digest", self.digest.hexdigest(), "invalid JSON", len(self.errors), flush=True)
        (self.path / "invalid.json").write_text(json.dumps(self.errors, indent=2))


def additional_pins(repo, out, mods, verified):
    """Check development and server pins separately from the packaged client."""
    extra = Census(out / "extra")
    missing = []
    shared = 0
    for path in sorted((repo / "pack/mods").glob("*.pw.toml")):
        spec = tomllib.loads(path.read_text())
        name = spec["filename"]
        algorithm = spec["download"]["hash-format"]
        expected = spec["download"]["hash"]
        if verified.get(name) == (algorithm, expected):
            shared += 1
            continue
        candidates = [repo / "pack-run" / cache / name for cache in ("client/mods", "server/mods", "slim-cache")]
        if name in mods:
            candidates.insert(0, mods[name])
        for jar in candidates:
            if not jar.is_file():
                continue
            with jar.open("rb") as stream:
                if file_digest(stream, algorithm).hexdigest() != expected:
                    continue
            if jar == mods.get(name):
                shared += 1
            else:
                extra.count["mods"] += 1
                archive(jar, name, extra)
            break
        else:
            missing.append(name)
    print("packwiz pins also in client", shared, "other verified jars", extra.count["mods"], "missing", missing)
    if missing:
        raise ValueError(f"unverified packwiz files: {missing}")
    for category in ("datapacks", "dynamic-data-pack-cache", "moonlight-global-datapacks"):
        for path in sorted((repo / "pack-run/server" / category).glob("*")):
            if path.is_dir():
                directory(path, "server/" + path.name, extra)
            elif path.suffix == ".zip":
                archive(path, "server/" + path.name, extra)
            else:
                continue
            extra.count["server_" + category] += 1
    extra.finish()


def main(repo, game, out):
    release = Census(out / "release")
    mods = {f.name: f for f in (game / "mods").glob("*.jar")}
    metadata = json.loads((game.parent / ".content.json").read_bytes())
    pins = {Path(entry["path"]).name: entry for entry in metadata["files"]
            if entry["path"].startswith("mods/") and entry["path"].endswith(".jar")}
    pins.update({Path(path).name: {"hashes": {"sha256": digest}} for path, digest, _ in metadata["overrides"]
                 if path.startswith("mods/") and path.endswith(".jar")})
    if mods.keys() != pins.keys():
        raise ValueError(f"installed jars disagree with manifest: {mods.keys() ^ pins.keys()}")
    verified = {}
    for name, path in sorted(mods.items()):
        hashes = pins[name]["hashes"]
        algorithm = next(k for k in ("sha512", "sha256", "sha1") if k in hashes)
        with path.open("rb") as stream:
            if file_digest(stream, algorithm).hexdigest() != hashes[algorithm]:
                raise ValueError("modified package " + name)
        verified[name] = (algorithm, hashes[algorithm])
        release.count["mods"] += 1
        archive(path, name, release)
    vanilla = game.parents[2] / "versions/1.21.1/1.21.1.jar"
    archive(vanilla, vanilla.name, release)
    for category in ("resourcepacks", "dynamic-resource-pack-cache", "datapacks", "moonlight-global-datapacks"):
        for path in sorted((game / category).glob("*")):
            if path.is_dir():
                directory(path, path.name, release)
            elif path.suffix == ".zip":
                archive(path, path.name, release)
            else:
                continue
            release.count[category] += 1
    release.finish()
    additional_pins(repo, out, mods, verified)
    source = Census(out / "source")
    modules = re.findall(r"^mod\('([^']+)'\)", (repo / "settings.gradle").read_text(), re.M)
    for name in modules:
        for folder in ("main", "generated"):
            path = repo / "mods" / name / "src" / folder / "resources"
            if path.is_dir():
                directory(path, name + "/" + folder, source)
                source.count[folder] += 1
    for path in sorted((repo / "datapacks").glob("*/data")):
        directory(path.parent, path.parent.name, source)
        source.count["datapacks"] += 1
    source.finish()


if __name__ == "__main__":
    main(*map(Path, sys.argv[1:]))
