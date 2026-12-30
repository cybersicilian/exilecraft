"""Optional capture of Moonlight and Every Compat's actual server data, separate from the pins."""
from __future__ import annotations

from collections import defaultdict
import hashlib
import json
from pathlib import Path


def add_generated(index: Path, cache: Path):
    """Accept the whole dynamic-data-pack-cache or one generated pack. Never modify the capture.

    The cache contains no registry dump. A generated stack establishes an output to test,
    but the loaded pack must still confirm registration, the species map and conditions.
    """
    roots = [cache] if (cache / "data").is_dir() else sorted(f.parent for f in cache.glob("*/data") if f.is_dir())
    if not roots:
        raise SystemExit(f"No generated data in {cache}")
    recipes, tags = {}, defaultdict(list)
    stamp = hashlib.sha256()
    for root in roots:
        base = root / "data"
        for kind in ("recipe", "tags"):
            for path in sorted(base.glob(f"*/{kind}/**/*.json")):
                relative = path.relative_to(base)
                mod, _, *parts = relative.with_suffix("").parts
                name = mod + ":" + "/".join(parts)
                raw = path.read_bytes()
                stamp.update(f"{root.name}/{relative}\0".encode())
                stamp.update(raw)
                row = json.loads(raw)
                if not isinstance(row, dict):
                    raise ValueError(f"Expected a data object in {path}")
                if kind == "tags":
                    tags[name].extend(row.get("values", ()))
                elif name in recipes:
                    raise ValueError(f"Two generated recipes claim {name}")
                else:
                    recipes[name] = row
    if not recipes:
        raise SystemExit(f"No generated recipes in {cache}")
    dest = index / "zz_dynamic_resources.json"
    if dest.exists():
        raise ValueError(f"Conflicting generated index at {dest}")
    result = {"jar": "dynamic-data-pack-cache", "recipes": recipes, "tags": tags}
    dest.write_text(json.dumps(result, separators=(",", ":"), sort_keys=True))
    print(f"Generated capture {stamp.hexdigest()} • {len(recipes):,} recipes, {len(tags):,} tags", flush=True)
    return frozenset(recipes)
