"""Read the Systema Exile Core ships, for Python tools (the wiki, the Compendium).

    from systema import Systema
    s = Systema.load()                      # genera.json + species/*.json + flora/*.json
    s.taxon("minecraft:creeper")            # "Displodia sibilans"
    s.lineage("minecraft:fern")             # ["Plantae", "Polypodiopsida", ..., "Dryopteris", "Dryopteris filix-mas"]
    s.kin("minecraft:zombie")               # ids sharing the binomial (subspecies included)
    s.members("Fagaceae")                   # ids under any rank name
    s.is_plant("minecraft:oak_sapling")     # True when the id is in the herbarium half

The Java twin is libs/exile-rules `bestiary.Systema`; both read the files gen_systema.py writes.
"""
from __future__ import annotations

import json
from collections import defaultdict
from pathlib import Path

DIR = Path(__file__).resolve().parents[2] / "mods/exile-core/src/main/resources/data/exile_core/exile/taxonomy"
RANKS = ("kingdom", "class", "order", "family", "genus", "species")


class Systema:
    def __init__(self, genera: dict[str, list[str]], names: dict[str, str], plants: set[str]):
        self.genera, self.names, self.plants = genera, names, plants
        self._under: dict[str, set[str]] = defaultdict(set)
        for ident in names:
            for rank in self.lineage(ident):
                self._under[rank].add(ident)

    @classmethod
    def load(cls, root: Path = DIR) -> "Systema":
        genera = json.loads((root / "genera.json").read_text(encoding="utf-8"))
        names: dict[str, str] = {}
        plants: set[str] = set()
        for half in ("species", "flora"):
            for f in sorted((root / half).glob("*.json")):
                for path, taxon in json.loads(f.read_text(encoding="utf-8")).items():
                    names[f"{f.stem}:{path}"] = taxon
                    if half == "flora":
                        plants.add(f"{f.stem}:{path}")
        return cls(genera, names, plants)

    def taxon(self, ident: str) -> str | None:
        return self.names.get(ident)

    def binomial(self, ident: str) -> str | None:
        t = self.taxon(ident)
        return " ".join(t.split()[:2]) if t else None

    def lineage(self, ident: str) -> list[str]:
        """Kingdom, class, order, family, genus, then the full name (with its subspecies)."""
        t = self.taxon(ident)
        if not t or t.split()[0] not in self.genera:
            return []
        return [*self.genera[t.split()[0]], t.split()[0], t]

    def ranks(self, ident: str) -> dict[str, str]:
        return dict(zip(RANKS, self.lineage(ident)))

    def kin(self, ident: str) -> list[str]:
        b = self.binomial(ident)
        return sorted(i for i in self.names if i != ident and self.binomial(i) == b) if b else []

    def members(self, rank_name: str) -> set[str]:
        return set(self._under.get(rank_name, ()))

    def is_plant(self, ident: str) -> bool:
        return ident in self.plants
