#!/usr/bin/env python3
"""The shared bestiary page writer: a table of species in, Exile Core's pages and lang lines out.

Format: docs/bestiary.md. A page is mods/exile-core/src/main/resources/data/<ns>/exile/bestiary/<path>.json; its lore
and behaviour lines are exile_core.bestiary.<ns>.<path>.lore and .behaviour in Core's en_us.json.

A generator builds a Table (its species, a loot lookup and the namespaces it owns) and calls run(table, check). The
table owns every page and every bestiary lang key in its namespaces: a species dropped from the table loses its page
and keys on the next run, so two tables must not share a namespace. A page whose lore is an account
(exile_bestiary.account.*, docs/bestiary.md) was written by hand: it and its lines are left alone, as is everything
else in the lang file, in its order. A table gives a new page its first words and leaves the ones already written alone
(the lang file is where they are edited), as it does a page's `prey`, `flees` and custom `stages`.

    python3 tools/progression/bestiary_pages.py [--check]

runs every generator that exposes table() in tools/progression/generators/*/bestiary.py, then checks that every page
in Core names lang keys that resolve. --check writes nothing and exits 1 when anything is stale.
"""
import argparse, glob, importlib.util, json, os, re, sys
from dataclasses import dataclass, field
from fnmatch import fnmatchcase
from typing import Callable, Iterable

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../.."))
CORE = os.path.join(ROOT, "mods/exile-core/src/main/resources/data")
LANG = os.path.join(ROOT, "mods/exile-core/src/main/resources/assets/exile_core/lang/en_us.json")
KINDS = ("monster", "boss", "creature", "critter", "townsfolk")
DAMAGE = ("blunt", "blades", "piercing", "ranged", "fire", "cold", "lightning")  # the kinds docs/bestiary.md names
MAX_ACT = 12
MAX_LEVEL = 999  # Scaling.MAX_LEVEL (#1835)
SUFFIXES = ("lore", "behaviour")
ACCOUNTS = os.path.join(ROOT, "mods/exile-core/src/main/resources/assets/exile_bestiary/lang/en_us.json")
ACCOUNT = "exile_bestiary.account."  # a page whose lore starts with this is written by hand
KEPT = ("prey", "flees", "stages")  # written by hand on the page, not in a table


@dataclass(frozen=True)
class Species:
    """One row: what a page says. Name and health come from the entity; level is act x 100 (to 999) unless given."""
    id: str
    kind: str
    act: int
    habitat: tuple[str, ...]
    lore: str
    behaviour: str
    weaknesses: tuple[str, ...] = ()
    resistances: tuple[str, ...] = ()
    level: int | None = None
    drops: str | None = None  # a loot table other than the entity's own (Drop the Meat's goat); listed even without a pool

    @property
    def ns(self) -> str:
        return self.id.split(":", 1)[0]

    @property
    def path(self) -> str:
        return self.id.split(":", 1)[1]

    def key(self, suffix: str) -> str:
        return f"exile_core.bestiary.{self.ns}.{self.path}.{suffix}"

    def problems(self) -> list[str]:
        out = []
        if not re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_./-]+", self.id):
            out.append("id must be namespace:path")
        if self.kind not in KINDS:
            out.append(f"kind '{self.kind}' is not one of {', '.join(KINDS)}")
        if not 0 <= self.act <= MAX_ACT:
            out.append(f"act {self.act} is outside 0 to {MAX_ACT}")
        if self.level is not None and not 1 <= self.level <= MAX_LEVEL:
            out.append(f"level {self.level} is outside 1 to {MAX_LEVEL}")
        if not self.habitat:
            out.append("no habitat")
        if not self.lore.strip() or not self.behaviour.strip():
            out.append("no lore or behaviour line")
        for d in (*self.weaknesses, *self.resistances):
            if d not in DAMAGE:
                out.append(f"damage kind '{d}' is not one of {', '.join(DAMAGE)}")
        return out


@dataclass
class Table:
    """A generator's species, whether an entity has a loot table worth listing, and the namespaces it owns."""
    species: list[Species]
    has_loot: Callable[[str], bool]
    namespaces: frozenset[str] = field(default_factory=frozenset)
    label: str = "bestiary"

    def owned(self) -> frozenset[str]:
        return self.namespaces or frozenset(s.ns for s in self.species)


def page_file(entity: str) -> str:
    ns, path = entity.split(":", 1)
    return os.path.join(CORE, ns, "exile/bestiary", f"{path}.json")


def page(s: Species, drops: bool) -> dict:
    was = json.loads(read(page_file(s.id)) or "{}")
    out = {"entity": s.id, "kind": s.kind, "act": s.act}
    if "acts" in was:  # the span mob_spans.py derives from the habitat (#2487); it rewrites it when act or habitat move
        out["acts"] = was["acts"]
    if s.level is not None:
        out["level"] = s.level
    out["habitat"] = list(s.habitat)
    if s.drops or drops:
        out["drops"] = s.drops or f"{s.ns}:entities/{s.path}"
    if s.weaknesses:
        out["weaknesses"] = list(s.weaknesses)
    if s.resistances:
        out["resistances"] = list(s.resistances)
    out.update({k: was[k] for k in KEPT if k in was})
    out["lore"], out["behaviour"] = s.key("lore"), s.key("behaviour")
    return out


def dumps(data) -> str:
    return json.dumps(data, indent=2, ensure_ascii=False) + "\n"


def read(path: str) -> str | None:
    if not os.path.exists(path):
        return None
    with open(path, encoding="utf-8") as f:
        return f.read()


def plan(table: Table, lang: dict[str, str]) -> tuple[dict[str, str], list[str], dict[str, str]]:
    """(page file -> text, page files to delete, the new lang dict). Fails loudly on a bad or duplicate row."""
    errors, seen = [], set()
    for s in table.species:
        errors += [f"{s.id}: {p}" for p in s.problems()]
        if s.id in seen:
            errors.append(f"{s.id}: listed twice")
        seen.add(s.id)
        if s.ns not in table.owned():
            errors.append(f"{s.id}: namespace {s.ns} is not owned by this table")
    if errors:
        sys.exit(f"{table.label}: " + "; ".join(errors))
    pages = {page_file(s.id): dumps(page(s, table.has_loot(s.id))) for s in table.species}
    others = {f: json.loads(read(f)) for ns in table.owned()
              for f in glob.glob(os.path.join(CORE, ns, "exile/bestiary/*.json")) if f not in pages}
    by_hand = {f: p for f, p in others.items() if p.get("lore", "").startswith(ACCOUNT)}
    delete = sorted(others.keys() - by_hand.keys())
    keep = {p[x] for p in by_hand.values() for x in SUFFIXES if x in p}
    wanted = {s.key(x): line for s in table.species for x, line in zip(SUFFIXES, (s.lore, s.behaviour))}
    owned_key = re.compile(r"exile_core\.bestiary\.(%s)\.[^.]+\.(lore|behaviour)" % "|".join(map(re.escape, table.owned())))
    new_lang = {k: v for k, v in lang.items() if k in wanted or k in keep or not owned_key.fullmatch(k)}
    new_lang.update({k: v for k, v in wanted.items() if k not in lang})
    return pages, delete, new_lang


def run(table: Table, check: bool) -> list[str]:
    """Writes (or, with check, only compares) the table's pages and lang lines. Returns what was or is stale."""
    lang_text = read(LANG) or "{}"
    lang = json.loads(lang_text)
    pages, delete, new_lang = plan(table, lang)
    stale = [os.path.relpath(f, ROOT) for f, text in pages.items() if read(f) != text]
    stale += [os.path.relpath(f, ROOT) + " (orphan)" for f in delete]
    lang_stale = dumps(new_lang) != lang_text
    if lang_stale:
        stale.append(os.path.relpath(LANG, ROOT))
    if not check:
        for f, text in pages.items():
            if read(f) != text:
                os.makedirs(os.path.dirname(f), exist_ok=True)
                with open(f, "w", encoding="utf-8") as out:
                    out.write(text)
        for f in delete:
            os.remove(f)
        if lang_stale:
            with open(LANG, "w", encoding="utf-8") as out:
                out.write(dumps(new_lang))
    return stale


def cli(make_table: Callable[[], Table], argv: Iterable[str] | None = None) -> None:
    """The generator entry point: writes, or with --check reports staleness and exits 1."""
    check = "--check" in (sys.argv[1:] if argv is None else list(argv))
    table = make_table()
    stale = run(table, check)
    verb = "stale" if check else "written"
    print(f"{table.label}: {len(table.species)} pages; {len(stale)} {verb}" + "".join(f"\n  {s}" for s in stale))
    if check and stale:
        sys.exit(1)


def unresolved() -> list[str]:
    """Every Core page whose lore or behaviour key is missing from Core's lang file or the accounts'."""
    lang = json.loads(read(LANG) or "{}") | json.loads(read(ACCOUNTS) or "{}")
    out = []
    for f in sorted(glob.glob(os.path.join(CORE, "*/exile/bestiary/*.json"))):
        with open(f, encoding="utf-8") as src:
            p = json.load(src)
        out += [f"{os.path.relpath(f, ROOT)}: {p[k]} unresolved" for k in SUFFIXES if k in p and p[k] not in lang]
    return out


def ledger_acts(path: str) -> dict[str, int]:
    """entity -> act for every mob, boss or miniboss row with an act in a family ledger (ledger/<family>.csv)."""
    import csv
    with open(path, encoding="utf-8") as f:
        return {r["item"][len("mob:"):]: int(r["act"]) for r in csv.DictReader(f)
                if r["kind"] in ("mob", "boss", "miniboss") and r["item"].startswith("mob:") and r["act"].strip().isdigit()}


def act_of(mob: str, acts: dict[str, int]) -> int | None:
    """The mob's act: its own ledger row, else a wildcard row that covers it (mob:ns:dread_* for the Dread undead)."""
    if mob in acts:
        return acts[mob]
    return next((a for pattern, a in acts.items() if "*" in pattern and fnmatchcase(mob, pattern)), None)


def json_table(table_path: str, ledger: str | Iterable[str], namespaces: Iterable[str], label: str) -> Table:
    """A Table from a hand-kept JSON of rows ({entity: {kind, habitat, lore, behaviour, weaknesses?, resistances?, level?, drops?}})
    whose acts come from the family ledger, or several (a mod's bosses can sit in bosses.csv), exact rows first, then
    wildcard rows. "_loot" lists the entities whose loot table has a pool."""
    with open(table_path, encoding="utf-8") as f:
        rows = json.load(f)
    acts, species, missing = {}, [], []
    for path in [ledger] if isinstance(ledger, str) else ledger:
        acts |= ledger_acts(path)
    for mob, r in rows.items():
        if mob.startswith("_"):
            continue
        act = act_of(mob, acts)
        if act is None:
            missing.append(mob)
            continue
        species.append(Species(mob, r["kind"], act, tuple(r["habitat"]), r["lore"], r["behaviour"],
                               tuple(r.get("weaknesses", [])), tuple(r.get("resistances", [])), r.get("level"),
                               r.get("drops")))
    if missing:
        where = ", ".join(os.path.relpath(p, ROOT) for p in ([ledger] if isinstance(ledger, str) else ledger))
        sys.exit(f"{label}: no mob row with an act in {where} for " + ", ".join(missing))
    loot = frozenset(rows.get("_loot", []))
    return Table(species, loot.__contains__, frozenset(namespaces), label)


def generators() -> list[Table]:
    out = []
    for path in sorted(glob.glob(os.path.join(ROOT, "tools/progression/generators/*/bestiary.py"))):
        spec = importlib.util.spec_from_file_location(f"bestiary_{os.path.basename(os.path.dirname(path))}", path)
        mod = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(mod)
        if hasattr(mod, "table"):
            out.append(mod.table())
    return out


if __name__ == "__main__":
    args = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    args.add_argument("--check", action="store_true", help="write nothing; exit 1 when anything is stale")
    check = args.parse_args().check
    bad = []
    for t in generators():
        stale = run(t, check)
        print(f"{t.label}: {len(t.species)} pages; {len(stale)} {'stale' if check else 'written'}")
        bad += stale if check else []
    bad += unresolved()
    for b in bad:
        print("  " + b)
    if bad:
        sys.exit(1)
