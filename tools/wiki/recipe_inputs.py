"""Run the pack's JSON recipe transforms before building grids or dependency paths.

The progression tool already replays the exact transformations outside the game.
Pages only needs the JSON library, the same tag data, and a map keyed by item IDs.
None of the wiki input jars are installed into a game or a release.
"""
from __future__ import annotations

from collections.abc import Iterable
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
from tempfile import TemporaryDirectory
import tomllib
import zipfile

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / "mods/exile-core/src/main"
JAVA = CORE / "java/com/cybersicilian/exile_core"
TOOLS = ROOT / "tools/progression/manufacturing"
GSON = "4241c14a7727c34feea6507ec801318a3d4a90f070e4525681079fb94ee4c593"
NEOFORGE = {
    "21.1.267": "db3e0033ba1375f15f322b7a386a41f414441567e593d03e917080a427410121",
}


def dependencies():
    """Separate from the mod manifest. Never let a library jar contribute items."""
    version = tomllib.loads((ROOT / "pack/pack.toml").read_text())["versions"]["neoforge"]
    yield ("wiki/gson.jar", "https://libraries.minecraft.net/com/google/code/gson/gson/2.10.1/gson-2.10.1.jar",
           "sha256", GSON)
    yield ("wiki/neoforge.jar", f"https://maven.neoforged.net/releases/net/neoforged/neoforge/{version}/neoforge-{version}-universal.jar",
           "sha256", NEOFORGE[version])


def inputs(jars: Path) -> tuple[Path, Path] | None:
    """A manual --jars directory can contain only art. A managed input set must be complete."""
    if not (jars / "wiki").is_dir():
        return None
    for name, _, _, expected in dependencies():
        path = jars / name
        if not path.is_file() or hashlib.sha256(path.read_bytes()).hexdigest() != expected:
            raise ValueError(f"Missing or invalid {name}. Refresh the wiki inputs with fetch_jars.py.")
    return jars / "wiki/gson.jar", jars / "wiki/neoforge.jar"


def shared_tags(archive: Path):
    # Load the loader's built-in common tags before the mods and datapacks.
    with zipfile.ZipFile(archive) as jar:
        for name in jar.namelist():
            match = re.fullmatch(r"data/([\w.-]+)/tags/(item|block|fluid|worldgen/biome|function)/(.+)\.json", name)
            if match:
                ns, kind, tag = match.groups()
                yield f"{kind}:{ns}:{tag}", json.loads(jar.read(name))


# Replay uses ResourceLocation only as a value key. It calls upgrade() directly,
# so there is no live ModList. Fail if a future edit tries to consult one.
ID_KEY = """package net.minecraft.resources;
public record ResourceLocation(String value) {
    public static ResourceLocation parse(String key) {
        return new ResourceLocation(key.contains(":") ? key : "minecraft:" + key);
    }
    @Override public String toString() { return value; }
}"""
OFFLINE = """package net.neoforged.fml;
public final class ModList {
    public static ModList get() { throw new UnsupportedOperationException("No running game"); }
    public boolean isLoaded(String id) { throw new UnsupportedOperationException(id); }
}"""


def replay(recipes: dict, items: set[str], gson: Path) -> dict:
    """Use the same Replay entry point as manufacturing.providers.java_replay.

    Only source files from this checkout are compiled. Never run annotation
    processors, mod jars or a dev client. The hosted Linux runner ships JDK 21.
    """
    if hashlib.sha256(gson.read_bytes()).hexdigest() != GSON:
        raise ValueError("Unknown Gson library")
    jdk = Path(os.environ["JAVA_HOME_21_X64"]) / "bin" if os.getenv("JAVA_HOME_21_X64") else Path()
    rules = JAVA / "crafting/rules"
    names = (TOOLS / "replay-rules.txt").read_text(encoding="utf-8").split()
    sources = [rules / (name + ".java") for name in names]
    with TemporaryDirectory(prefix="wiki-recipes-") as folder:
        tmp = Path(folder)
        (tmp / "ResourceLocation.java").write_text(ID_KEY)
        (tmp / "ModList.java").write_text(OFFLINE)
        (tmp / "items").write_text("\n".join(sorted(items)))
        with (tmp / "input").open("w", encoding="utf-8") as handle:
            for key, row in sorted(recipes.items()):
                handle.write(key + " " + json.dumps(row, separators=(",", ":")) + "\n")
        cp = os.pathsep.join(map(str, (tmp, gson.resolve(), CORE / "resources")))
        subprocess.run([str(jdk / "javac"), "-J-Xmx384m", "-J-XX:ActiveProcessorCount=2", "-proc:none",
                        "-implicit:none", "-sourcepath", "", "-encoding", "UTF-8", "-classpath", cp, "-d", tmp,
                        "ResourceLocation.java", "ModList.java", TOOLS / "Replay.java",
                        JAVA / "multiblock/installation/Installation.java", *sources], check=True, cwd=tmp)
        subprocess.run([str(jdk / "java"), "-Xmx768m", "-XX:ActiveProcessorCount=2", "-cp", cp,
                        "com.cybersicilian.exile_core.crafting.rules.Replay", tmp], check=True, cwd=tmp)
        with (tmp / "fitted").open(encoding="utf-8") as handle:
            return {key: json.loads(row) for key, row in (line.split(" ", 1) for line in handle)}


def merge_tag(target: set[str], definition: dict, registered=None) -> None:
    """Apply pack replacement/removal semantics. A referenced optional tag can load later."""
    if definition.get("replace"):
        target.clear()
    for operation, update in (("values", target.add), ("remove", target.discard)):
        for entry in definition.get(operation) or ():
            name = entry.get("id") if isinstance(entry, dict) else entry
            if not isinstance(name, str) or not name:
                continue
            if not name.startswith("#") and ":" not in name:
                name = "minecraft:" + name
            if (operation == "values" and isinstance(entry, dict) and entry.get("required") is False
                    and registered and not name.startswith("#") and not registered(name)):
                continue
            update(name)


def available(row: dict, excluded: set[str]) -> bool:
    """A required input must have a surviving choice. Never advertise a removed product."""
    for slot in row["out"]:
        if excluded.intersection(slot.get("o", ())):
            return False
    for slot in row["in"]:
        if not slot.get("o"):
            continue
        options = [item for item in slot["o"] if item not in excluded]
        if not options or (slot.get("all") and len(options) != len(slot["o"])):
            return False
        slot["o"] = options
        if "direct" in slot:
            slot["direct"] = [item for item in slot["direct"] if item in options]
    for line in row.get("g", ()):
        for cell in line:
            if cell and "o" in cell:
                cell["o"] = [item for item in cell["o"] if item not in excluded]
                if not cell["o"]:
                    return False
    return True


def thermal_routes(rows: list[dict], rules: dict, foods: set[str]) -> list[dict]:
    """Mirror ThermalRecipe.migrate and KilnRecipes. Explicit firings and blast inputs take priority."""
    blast = {item for row in rows if row["ty"] in ("minecraft:blasting", "exile_core:blast")
             for item in row["in"][0].get("o", ())}
    pottery = {item for row in rows if row["ty"] == "exile_core:kiln"
               for item in row["in"][0].get("o", ())}
    active = []
    for row in rows:
        kind = row["ty"]
        if kind not in ("minecraft:smelting", "minecraft:blasting", "exile_core:firing", "exile_core:blast"):
            active.append(row)
            continue
        if kind.startswith("minecraft:"):
            row["id"] = "exile_core:thermal/" + row["id"].replace(":", "/", 1)
            row["ty"] = "exile_core:blast" if kind == "minecraft:blasting" else "exile_core:firing"
        source = row["in"][0]
        items = source.get("o", ())
        metal = [item for item in items if item in blast or rules["metal"].matches(item)]
        kiln = [item for item in items if item not in pottery and item not in foods
                and item not in metal and not rules["refuse"].matches(item)]
        outputs = row["out"][0].get("o", ())
        if foods.intersection(outputs):
            kiln = []
        if row["ty"] == "exile_core:firing":
            metal = [item for item in metal if item not in blast]
        built = any(rules["built_only"].matches(item) for item in outputs)
        for station, choices in (("Blast Furnace Hearth", metal), ("Built Kiln" if built else "Kiln", kiln)):
            if not choices:
                continue
            # BlastRules.SMELT_TICKS and KilnRecipes.firing use different clocks.
            ticks = 200 if choices is metal else max(2000, min(16000, 40 * row.get("time", 200)))
            route = {**row, "st": station, "time": ticks, "in": [{**source, "o": choices}]}
            if choices != items:
                for key in ("tag", "tags", "direct"):
                    route["in"][0].pop(key, None)
            if metal and kiln:
                route["id"] += "/" + ("hearth" if choices is metal else "kiln")
            active.append(route)
    return active


def dependencies_of(recipes: list[dict], candidates: list[dict], *, roots: Iterable[str] = ()) -> list[dict]:
    """Find dependencies of recipe inputs and independently browsable products.

    A category can list an item even if no current recipe takes it as input.
    Traverse those products without adding synthetic methods or ingredients.
    """
    from collections import defaultdict

    def members(slots):
        for slot in slots:
            if slot.get("fl"):
                for fluid in slot.get("fo", [slot["fl"]]):
                    yield "~" + fluid
            else:
                yield from slot.get("o", ())

    by_result = defaultdict(list)
    for i, row in enumerate(candidates):
        for item in members(row["out"]):
            by_result[item].append(i)
    pending = {item for r in recipes for item in members(r["in"])}
    pending.update(roots)
    # Fluid-only methods have no item page to seed them. They are still
    # selectable products in the chain browser, including brewing outputs.
    pending.update(key for key in by_result if key.startswith("~"))
    visited = set()
    seen = set()
    while pending:
        item = pending.pop()
        visited.add(item)
        for index in by_result.get(item, ()):
            if index not in seen:
                seen.add(index)
                pending.update(i for i in members(candidates[index]["in"]) if i not in visited)
    return [candidates[i] for i in sorted(seen)]
