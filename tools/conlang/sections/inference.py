"""inference/: where each grammar switch came from, for a language built from a seed list by tools/conlang/seed.py.

  provenance.json   {switch: {"value", "source", "why"}}: source is "stated" (a line in the seed), "word list"
                    (implied by its words: `of = @gen`, `queen = reine (f)`, `the = lo`, `one = un`) or "examples"
                    (found by the search over its [examples]); a switch not listed kept its default
  unshown.json      defaults nothing in the seed shows (add a line or an example for them)
  seed.txt          the seed list exactly as it was, so the inference can be run again from the bundle

Present only when the language was built from a seed. Source (a record, kept as written); owned by the seed
inference work (tools/conlang/infer/), not a lane of docs/conlang.md's four."""
from __future__ import annotations

from sections._io import dump, undump

KIND, VERSION = "inference", 1
REQUIRES = ("grammar",)


def pack(lang) -> dict[str, bytes]:
    obj = lang.spec.extra.get(KIND)
    if not obj:
        return {}
    return {"provenance.json": dump(obj.get("provenance") or {}), "unshown.json": dump(obj.get("unshown") or []),
            "seed.txt": (obj.get("seed") or "").encode("utf-8")}


def load(files: dict[str, bytes]) -> dict:
    if "provenance.json" not in files:
        return {}
    return {"provenance": undump(files["provenance.json"]), "unshown": undump(files.get("unshown.json", b"[]")),
            "seed": files.get("seed.txt", b"").decode("utf-8")}


def check(obj: dict) -> list[str]:
    bad = [k for k, p in (obj.get("provenance") or {}).items()
           if p.get("source") not in ("stated", "word list", "examples")]
    return [f"inference: {k} has no known source" for k in bad]


def describe(obj: dict) -> str:
    if not obj:
        return ""
    prov = obj.get("provenance") or {}
    n = {src: sum(p.get("source") == src for p in prov.values()) for src in ("stated", "word list", "examples")}
    return (f"built from its seed: {n['stated']} switches stated, {n['word list']} from the word list, "
            f"{n['examples']} from the examples; {len(obj.get('unshown') or [])} not shown")
