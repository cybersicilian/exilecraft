"""Merge a generator's IDs into a shared JSON array without taking ownership of its order."""
from pathlib import Path
import json


def entry_id(value):
    """Resource arrays contain either string IDs or tag objects with an id field."""
    return value if isinstance(value, str) else value["id"]


def merge_entries(path, field, prefix, entries, *, ordered=False):
    """Keep existing slots and foreign entries, correcting owned values and removing obsolete or duplicate IDs.

    Add new IDs after the last owned slot. For ordered lists, use the source order inside the slots.
    Keep the original text on a match, including hand formatting and unrelated object fields.
    """
    path = Path(path)
    raw = path.read_text(encoding="utf-8") if path.exists() else None
    data = json.loads(raw) if raw is not None else {}
    pending = {}
    for entry in entries:
        ident = entry_id(entry)
        if not ident.startswith(prefix) or ident in pending:
            raise ValueError(f"{path}: unexpected or duplicate {field} ID {ident}")
        pending[ident] = entry

    sequence = iter(list(pending.values())) if ordered else None
    merged = []
    insert = None
    for entry in data.get(field, []):
        ident = entry_id(entry)
        if not ident.startswith(prefix):
            merged.append(entry)
            continue
        if ident in pending:
            merged.append(pending.pop(ident))
        insert = len(merged)
    if insert is None:
        insert = len(merged)
    merged[insert:insert] = pending.values()
    if sequence is not None:
        merged = [next(sequence) if entry_id(v).startswith(prefix) else v for v in merged]
    if data.get(field) == merged:
        return raw
    data[field] = merged
    return json.dumps(data, indent=2) + "\n"
