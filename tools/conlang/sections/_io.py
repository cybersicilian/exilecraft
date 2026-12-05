"""Byte-for-byte helpers the sections share: canonical JSON and reproducible npz, so the same language packs to the
same bytes (source sections reopen and save back identical; derived ones rebuild to the same hash)."""
from __future__ import annotations

import io
import json
import sys
import zipfile
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent.parent  # tools/conlang
for _p in (HERE, HERE / "back", HERE / "adapters"):
    if str(_p) not in sys.path:
        sys.path.insert(0, str(_p))

EPOCH = (1980, 1, 1, 0, 0, 0)


def dump(obj: object) -> bytes:
    return (json.dumps(obj, indent=1, ensure_ascii=False) + "\n").encode("utf-8")


def undump(b: bytes) -> object:
    return json.loads(b.decode("utf-8"))


def npz(arrays: dict[str, np.ndarray]) -> bytes:
    """np.savez_compressed, but with fixed timestamps and order, so equal arrays give equal bytes."""
    buf = io.BytesIO()
    with zipfile.ZipFile(buf, "w", zipfile.ZIP_DEFLATED) as z:
        for k in sorted(arrays):
            a = io.BytesIO()
            np.lib.format.write_array(a, np.asarray(arrays[k]), allow_pickle=False)
            info = zipfile.ZipInfo(k + ".npy", EPOCH)
            info.compress_type = zipfile.ZIP_DEFLATED
            z.writestr(info, a.getvalue())
    return buf.getvalue()


def unnpz(b: bytes) -> dict[str, np.ndarray]:
    with np.load(io.BytesIO(b), allow_pickle=False) as f:
        return {k: f[k] for k in f.files}


def json_files(names: dict[str, object]) -> dict[str, bytes]:
    return {f"{k}.json": dump(v) for k, v in names.items()}
