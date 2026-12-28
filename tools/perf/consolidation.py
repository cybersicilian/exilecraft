"""Rank registered cuts and issue a narrow disposable QA config after reviewing three audit captures."""
import argparse
import hashlib
import json
from pathlib import Path
import re

TABLE = Path(__file__).resolve().parents[2] / "pack/config/exile_compat/unload.json"
ROLES = ("standard", "compact", "server")
ID = re.compile(r"[a-z0-9_.-]+:[a-z0-9_./-]+")


def candidates(table):
    return {ns + ":" + path for ns, paths in table["cut"].items() for path in paths} - set(table["keep"])


def rank(text, proposed):
    header, sep, entries = text.partition("\nblock\tstates\n")
    if not sep or not header.startswith("namespace\tblocks\tstates\titems\n"):
        raise ValueError("Expected a StateCensus report")
    hits = []
    seen = set()
    for line in entries.splitlines():
        block, value = line.split("\t")
        if not ID.fullmatch(block) or block in seen or int(value) < 1:
            raise ValueError("Invalid or duplicate ranked block")
        seen.add(block)
        if block in proposed:
            hits.append((int(value), block))
    return sorted(hits, reverse=True)


def reached(paths):
    result = set()
    if len(paths) != 3 or len({(p.stat().st_dev, p.stat().st_ino) for p in paths}) != 3:
        raise ValueError("Supply separate Standard, Compact and server captures")
    for path in paths:
        lines = path.read_text(encoding="utf-8").splitlines()
        if not lines:
            raise ValueError("Missing evidence in " + str(path))
        for line in lines:
            name, _, caller = line.partition("\t")
            if not ID.fullmatch(name) or not caller.strip():
                raise ValueError("Malformed audit entry")
            result.add(name)
    return result


def trial(table, ids, used):
    if table["enabled"]:
        raise ValueError("Expected an unpruned control")
    if not ids or len(ids) != len(set(ids)) or any(not ID.fullmatch(i) for i in ids):
        raise ValueError("Expected distinct exact block/item IDs")
    namespaces = {i.split(":")[0] for i in ids}
    if len(namespaces) != 1:
        raise ValueError("Test one namespace per build")
    ns = namespaces.pop()
    if ns == "minecraft" or ns.startswith("exile") or ns == "mysticalagriculture":
        raise ValueError("Never prune core registries or crop groups through this test")
    refused = set(ids) - (candidates(table) - used)
    if refused:
        raise ValueError("Unknown, protected or reached IDs: " + ", ".join(sorted(refused)))
    # Deliberately omit all other namespaces and crops. The standard loader can consume this file unchanged.
    return {"_comment": "Private paired QA only. No existing saves.", "enabled": [ns], "keep": table["keep"],
            "cut": {ns: sorted(i.split(":")[1] for i in ids)}, "crops": []}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("census", type=Path)
    parser.add_argument("--table", type=Path, default=TABLE)
    for role in ROLES:
        parser.add_argument("--" + role, type=Path, help="unload-reached.txt from a fresh audited registration")
    parser.add_argument("--trial-id", action="append", default=[], help="print trial JSON to stdout for exact ID")
    parser.add_argument("--reviewed-sha256", help="digest of the reviewed source table, identical on both clients and server")
    args = parser.parse_args()
    data = args.table.read_bytes()
    digest = hashlib.sha256(data).hexdigest()
    table = json.loads(data)
    ids = candidates(table)
    hits = rank(args.census.read_text(encoding="utf-8"), ids)
    paths = [getattr(args, role) for role in ROLES]
    used = reached(paths) if all(paths) else None
    if any(paths) and used is None:
        parser.error("Require all three captures together")
    if args.trial_id:
        if digest != args.reviewed_sha256 or used is None:
            parser.error("Require matching --reviewed-sha256 and all three audited runs")
        output = trial(table, args.trial_id, used)
    else:
        output = dict(sourceSha256=digest, candidates=len(ids), reached=None if used is None else len(ids & used),
                      rankedMatches=len(hits), rankedStates=sum(n for n, _ in hits),
                      ranked=[dict(block=i, states=n, reached=None if used is None else i in used) for n, i in hits])
    print(json.dumps(output, indent=2))


if __name__ == "__main__":
    main()
