#!/usr/bin/env python3
"""Sound events made with PixelLab's sound-effect model (create_sound_effect, through its MCP server), in place of
vanilla stand-ins and missing files: one prompt per event in ai_sounds.json, which keeps each take's clip id and link.

    uv run --with soundfile --with numpy tools/sounds/ai_sounds.py            # fetch new takes, write .ogg, wire sounds.json
    uv run --with soundfile --with numpy tools/sounds/ai_sounds.py --check    # exit 1 if an event lacks its files or wiring
    python3 tools/sounds/ai_sounds.py --todo                                  # events with a prompt and no take yet

ai_sounds.json: {"<namespace>:<event>": {"prompt": str, "seconds": float, "subtitle"?: str, "takes": [{"id": str,
"url": str}, ...]}}; "subtitle" (English) is for an event new to sounds.json: it gets subtitles.<namespace>.<event>, whose
text the mod's en_us.json must carry (--check says when it does not).
A clip is made by an agent (the prompt and length go to create_sound_effect; get_sound_effect gives the link) and its
take recorded here; this script does the rest the same way for every event. Each take is downloaded once to a cache
(~/.cache/exile-ai-sounds), folded to mono (Minecraft plays only mono sounds positionally), trimmed of the silence at
both ends, peak-normalised to -1 dBFS with a 10 ms fade out, and written as 44.1 kHz Ogg Vorbis to
assets/<namespace>/sounds/<event as a path>_<n>.ogg (entity.kaplan.roar -> entity/kaplan/roar_1.ogg). The event's
sounds.json entry then names those files, keeps its subtitle and drops the stand-in. The .ogg files are committed;
the WAVs are not (the links stay here).
"""
from __future__ import annotations

import json
import sys
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
TABLE = Path(__file__).resolve().parent / "ai_sounds.json"
CACHE = Path.home() / ".cache" / "exile-ai-sounds"
MODS = {"exile_frontier": "exile-frontier", "exile_core": "exile-core"}
SILENCE = 10 ** (-50 / 20)   # -50 dBFS
PEAK = 10 ** (-1 / 20)       # -1 dBFS
FADE = 0.010
DOC = "Made with PixelLab's sound-effect model from its prompt in tools/sounds/ai_sounds.json."


def assets(ns: str) -> Path:
    return ROOT / "mods" / MODS[ns] / "src/main/resources/assets" / ns


def files(key: str, takes: int) -> list[tuple[Path, str]]:
    """Each take's .ogg and its sound name."""
    ns, event = key.split(":")
    stem = event.replace(".", "/")
    return [(assets(ns) / "sounds" / f"{stem}_{n}.ogg", f"{ns}:{stem}_{n}") for n in range(1, takes + 1)]


def table() -> dict[str, dict]:
    return json.loads(TABLE.read_text())


def fetch(take: dict) -> Path:
    CACHE.mkdir(parents=True, exist_ok=True)
    wav = CACHE / f"{take['id']}.wav"
    if not wav.exists():
        req = urllib.request.Request(take["url"], headers={"User-Agent": "curl/8"})   # the CDN refuses urllib's own agent
        with urllib.request.urlopen(req, timeout=60) as r:
            wav.write_bytes(r.read())
    return wav


def master(wav: Path, out: Path) -> None:
    import numpy as np
    import soundfile as sf
    data, rate = sf.read(str(wav), always_2d=True)
    mono = data.mean(axis=1)
    loud = np.nonzero(np.abs(mono) > SILENCE)[0]
    if len(loud):
        mono = mono[max(0, loud[0] - int(0.005 * rate)):loud[-1] + 1]
    peak = float(np.abs(mono).max()) or 1.0
    mono = mono * (PEAK / peak)
    n = min(len(mono), int(FADE * rate))
    if n:
        mono[-n:] *= np.linspace(1.0, 0.0, n)
    out.parent.mkdir(parents=True, exist_ok=True)
    sf.write(str(out), mono.astype(np.float32), rate, format="OGG", subtype="VORBIS")


def block(text: str, event: str) -> tuple[int, int] | None:
    """Where an entry's object sits in sounds.json's text, from its opening brace to its closing one."""
    at = text.find(f'\n  "{event}": {{')
    if at < 0:
        return None
    start = text.index("{", at + 3 + len(event))
    depth = 0
    for i in range(start, len(text)):
        depth += {"{": 1, "}": -1}.get(text[i], 0)
        if depth == 0:
            return start, i + 1
    return None


def wire(entries: dict[str, dict]) -> list[str]:
    """Points each event's sounds.json entry at its files, in the file's own compact style, touching nothing else;
    returns the namespaces changed."""
    changed = []
    for ns in sorted({k.split(":")[0] for k in entries}):
        path = assets(ns) / "sounds.json"
        text = path.read_text()
        before = text
        for key, spec in entries.items():
            k_ns, event = key.split(":")
            if k_ns != ns or not spec.get("takes"):
                continue
            entry = json.loads(text).get(event, {})
            lines = [f'    "_doc": {json.dumps(DOC)}']
            subtitle = entry.get("subtitle") or (f"subtitles.{ns}.{event}" if spec.get("subtitle") else None)
            if subtitle:
                lines.append(f'    "subtitle": {json.dumps(subtitle)}')
            names = ", ".join(json.dumps({"name": name}) for _, name in files(key, len(spec["takes"])))
            lines.append(f'    "sounds": [{names}]')
            obj = "{\n" + ",\n".join(lines) + "\n  }"
            at = block(text, event)
            if at is None:   # a new event goes last
                end = text.rstrip().rindex("}")
                text = text[:end].rstrip() + f',\n  "{event}": {obj}\n}}\n'
            else:
                text = text[:at[0]] + obj + text[at[1]:]
        if text != before:
            json.loads(text)
            path.write_text(text)
            changed.append(ns)
    return changed


def problems(entries: dict[str, dict]) -> list[str]:
    bad = []
    by_ns: dict[str, dict] = {}
    for key, spec in entries.items():
        ns, event = key.split(":")
        if not spec.get("takes"):
            bad.append(f"{key}: no take yet")
            continue
        sounds = by_ns.setdefault(ns, json.loads((assets(ns) / "sounds.json").read_text()))
        want = [{"name": name} for _, name in files(key, len(spec["takes"]))]
        if sounds.get(event, {}).get("sounds") != want:
            bad.append(f"{key}: sounds.json does not name its files")
        if spec.get("subtitle"):
            lang = json.loads((assets(ns) / "lang/en_us.json").read_text())
            if f"subtitles.{ns}.{event}" not in lang:
                bad.append(f"{key}: en_us.json lacks subtitles.{ns}.{event}")
        bad += [f"{key}: {p.relative_to(ROOT)} missing" for p, _ in files(key, len(spec["takes"])) if not p.exists()]
    return bad


def main() -> int:
    entries = table()
    if "--todo" in sys.argv:
        print("\n".join(k for k, v in entries.items() if not v.get("takes")))
        return 0
    if "--check" in sys.argv:
        bad = problems(entries)
        print("\n".join(bad) or f"{len(entries)} events, each with its own files")
        return 1 if bad else 0
    written = 0
    for key, spec in entries.items():
        for (out, _), take in zip(files(key, len(spec.get("takes", []))), spec.get("takes", [])):
            if not out.exists():
                master(fetch(take), out)
                written += 1
    changed = wire(entries)
    print(f"{written} files written; sounds.json rewired in {', '.join(changed) or 'none'}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
