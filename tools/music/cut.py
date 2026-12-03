# /// script
# requires-python = ">=3.11"
# dependencies = ["numpy", "soundfile"]
# ///
"""Cuts a kept Suno take into the pack's music files from its cue sheet (docs/music.md rules 9 to 11, #1256).

    uv run tools/music/cut.py new <ID> <take audio> --mod <mod> --suno <song link> --take <n> [--model v6]
    uv run tools/music/cut.py cut <sheet.json> <take audio>
    uv run tools/music/cut.py stale
    uv run tools/music/cut.py screen <take audio>...

`new` writes the cue sheet (`assets/<mod>/exile_music/<id>.json`) from docs/music.md: the title, the Style's bpm and
style_sha, and one `loop` section from the start to the last whole bar before its outro falls away; edit its sections
by ear before cutting. `cut` does the same to every track: each section is cut from the take, a looping one closed
with a two-beat crossfade at its loop point, the rest cut on the beat with no fade (5 ms against a click); then one
gain for the whole track brings it to vanilla's music loudness (beds 10 LU under), held to -1 dBTP; then 48 kHz stereo
Ogg Vorbis at quality 5, as `<id>_<slug>[_<section>].ogg` in the mod's `sounds/music/`, and the sound event
`exile_core:music.<id>[.<section>]` with `"stream": true` in Exile Core's sounds.json. `stale` names every sheet whose
Style in docs/music.md has changed since its take. `screen` measures takes against rule 8's measurable rejects: each
one's length, loudness and true peak, and whether it ends or fades out (a looping track must end, not fade).

Needs ffmpeg (decoding and loudness) and soundfile (Homebrew's ffmpeg has no libvorbis).
"""
from __future__ import annotations

import argparse
import datetime
import hashlib
import json
import re
import subprocess
import sys
from pathlib import Path

import numpy as np
import soundfile as sf

import prompts

ROOT = Path(__file__).resolve().parents[2]
SOUNDS = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/sounds.json"
RATE = 48000
# Vanilla's music, measured once (2026-12-02): the median integrated loudness (EBU R128) of 40 of the 56 tracks in
# minecraft/sounds/music/game/ for 1.21.1 was -17.95 LUFS; their true peaks run up to 0 dBTP.
VANILLA_LUFS = -18.0
BED_UNDER = 10.0
CEILING_DBTP = -1.0
LOOPS = {"loop", "phase1", "phase2", "phase3"}
QUALITY = 0.5  # libsndfile's Vorbis compression level 0.5 is quality 5


def prompt(track: str) -> tuple[str, str]:
    """The track's title and Style line as written in docs/music.md's prompts."""
    e = prompts.entry(track)
    return e["title"], e["style"]


def sha(style: str) -> str:
    return hashlib.sha1(style.encode()).hexdigest()[:8]


def decode(path: Path) -> np.ndarray:
    """The take as float32 frames x 2 at 48 kHz."""
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(path), "-ar", str(RATE), "-ac", "2", "-f", "f32le", "-"],
                         capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.float32).reshape(-1, 2).copy()


def measure(audio: np.ndarray) -> tuple[float, float]:
    """Integrated loudness (LUFS) and true peak (dBTP) of the audio."""
    out = subprocess.run(["ffmpeg", "-hide_banner", "-nostats", "-f", "f32le", "-ar", str(RATE), "-ac", "2", "-i", "-",
                          "-af", "ebur128=peak=true", "-f", "null", "-"],
                         input=audio.astype(np.float32).tobytes(), capture_output=True, check=True).stderr.decode()
    loud = re.findall(r"I:\s+(-?[\d.]+) LUFS", out)
    peak = re.findall(r"Peak:\s+(-?[\d.]+|-inf) dBFS", out)
    return float(loud[-1]), float(peak[-1])


def levels(audio: np.ndarray) -> np.ndarray:
    """The level of each tenth of a second, in dB."""
    hop = RATE // 10
    blocks = audio[: len(audio) // hop * hop].reshape(-1, hop, 2)
    return 20 * np.log10(np.sqrt((blocks ** 2).mean((1, 2))) + 1e-9)


def full_end(rms: np.ndarray) -> float:
    """Seconds to the end of the last tenth within 6 dB of the track's median level: where its outro starts to fall."""
    full = np.flatnonzero(rms > np.median(rms) - 6)
    return (full[-1] + 1) / 10 if len(full) else len(rms) / 10


def section(audio: np.ndarray, start: float, end: float, beat: float, loop: bool) -> np.ndarray:
    """The section from start to end; a loop's last two beats crossfaded into its head, so it repeats seamlessly."""
    part = audio[round(start * RATE): round(end * RATE)].copy()
    if loop:
        n = min(round(2 * beat * RATE), len(part) // 4)
        ramp = np.linspace(0.0, 1.0, n, dtype=np.float32)[:, None]
        head = part[:n] * np.sqrt(ramp) + part[-n:] * np.sqrt(1 - ramp)  # equal power
        return np.concatenate([head, part[n:-n]])
    n = RATE // 200
    part[-n:] *= np.linspace(1.0, 0.0, n, dtype=np.float32)[:, None]
    return part


def ending(rms: np.ndarray) -> tuple[float, float]:
    """How the music ends: the seconds it takes to fall from 6 dB to 30 dB under the track's median level (a hard stop
    is under a second, a fade several), and the seconds after that."""
    heard = np.flatnonzero(rms > np.median(rms) - 30)
    last = len(heard) and heard[-1] + 1
    return max(0.0, last / 10 - full_end(rms)), (len(rms) - last) / 10


def screen(args: argparse.Namespace) -> None:
    print(f"{'take':40} {'length':>7} {'LUFS':>6} {'dBTP':>6} {'fall s':>6} {'tail s':>6}  verdict")
    for path in map(Path, args.audio):
        audio = decode(path)
        loud, peak = measure(audio)
        fall, tail = ending(levels(audio))
        verdict = "fades out" if fall >= 1.5 else "ends"  # a room's reverb falls 24 dB in about a second
        print(f"{path.name[:40]:40} {len(audio) / RATE:7.1f} {loud:6.1f} {peak:6.1f} {fall:6.1f} {tail:6.1f}  {verdict}")


def vorbis(path: Path, audio: np.ndarray) -> None:
    """Writes 48 kHz Ogg Vorbis at quality 5, a second at a time. One sf.write of a whole track overflows the stack:
    libvorbis's _preextrapolate_helper allocas a buffer the size of everything written so far (libsndfile 1.2.2)."""
    with sf.SoundFile(path, "w", RATE, audio.shape[1], format="OGG", subtype="VORBIS",
                      compression_level=QUALITY) as f:
        for i in range(0, len(audio), RATE):
            f.write(audio[i:i + RATE])


def slug(title: str) -> str:
    return re.sub(r"[^a-z0-9]+", "_", title.lower().replace("'", "")).strip("_")


def new(args: argparse.Namespace) -> None:
    title, style = prompt(args.track)
    bpm = re.search(r"(\d+) bpm", style)
    if not bpm:
        sys.exit(f"{args.track}: its Style names no bpm")
    beats_per_bar = 4
    bar = 60 / int(bpm.group(1)) * beats_per_bar
    end = int(full_end(levels(decode(Path(args.audio)))) // bar) * bar  # the loop closes before the outro falls
    sheet = {"id": args.track.lower(), "title": title, "suno": args.suno, "model": args.model, "take": args.take,
             "date": datetime.date.today().isoformat(), "style_sha": sha(style), "bpm": int(bpm.group(1)),
             "beats_per_bar": beats_per_bar, "bed": args.track.upper().startswith("A"),
             "sections": [{"name": "loop", "start": 0.0, "end": round(end, 3)}]}
    out = ROOT / f"mods/{args.mod.replace('_', '-')}/src/main/resources/assets/{args.mod}/exile_music/{sheet['id']}.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(sheet, indent=2) + "\n")
    print(f"wrote {out.relative_to(ROOT)}: loop 0 to {end:.2f} s ({end / bar:.0f} bars)")


def cut(args: argparse.Namespace) -> None:
    path = Path(args.sheet).resolve()
    sheet = json.loads(path.read_text())
    warn_stale(path, sheet)
    audio = decode(Path(args.audio))
    beat = 60 / sheet["bpm"]
    parts = {s["name"]: section(audio, s["start"], s["end"], beat, s["name"] in LOOPS) for s in sheet["sections"]}
    loud, _ = measure(np.concatenate(list(parts.values())))
    target = VANILLA_LUFS - (BED_UNDER if sheet.get("bed") else 0.0)
    gain = target - loud
    peak = max(measure(p * 10 ** (gain / 20))[1] for p in parts.values())
    if peak > CEILING_DBTP:
        gain -= peak - CEILING_DBTP
        print(f"warning: {sheet['id']} held {peak - CEILING_DBTP:.1f} LU under its target by the -1 dBTP ceiling")
    mod = path.parent.parent.name
    out_dir = path.parent.parent / "sounds" / "music"
    out_dir.mkdir(parents=True, exist_ok=True)
    events = json.loads(SOUNDS.read_text())
    base = f"{sheet['id']}_{slug(sheet['title'])}"
    for name, part in parts.items():
        suffix = "" if len(parts) == 1 else f"_{name}"
        vorbis(out_dir / f"{base}{suffix}.ogg", np.clip(part * 10 ** (gain / 20), -1, 1))
        event = f"music.{sheet['id']}" + ("" if len(parts) == 1 else f".{name}")
        events[event] = {"sounds": [{"name": f"{mod}:music/{base}{suffix}", "stream": True}]}
        print(f"{base}{suffix}.ogg: {len(part) / RATE:.1f} s, gain {gain:+.1f} dB -> {event}")
    SOUNDS.write_text(json.dumps(events, indent=2) + "\n")


def warn_stale(path: Path, sheet: dict) -> bool:
    _, style = prompt(sheet["id"])
    if sha(style) != sheet.get("style_sha"):
        print(f"stale: {sheet['id']} ({path.relative_to(ROOT)}): its Style changed since take {sheet.get('take')}")
        return True
    return False


def stale(_: argparse.Namespace) -> None:
    sheets = sorted(ROOT.glob("mods/*/src/main/resources/assets/*/exile_music/*.json"))
    found = sum(warn_stale(p, json.loads(p.read_text())) for p in sheets)
    print(f"{len(sheets)} sheets, {found} stale")


def main() -> None:
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    sub = p.add_subparsers(required=True)
    n = sub.add_parser("new")
    n.add_argument("track"), n.add_argument("audio")
    n.add_argument("--mod", required=True), n.add_argument("--suno", required=True)
    n.add_argument("--take", type=int, required=True), n.add_argument("--model", default="v6")
    n.set_defaults(run=new)
    c = sub.add_parser("cut")
    c.add_argument("sheet"), c.add_argument("audio")
    c.set_defaults(run=cut)
    sub.add_parser("stale").set_defaults(run=stale)
    s = sub.add_parser("screen")
    s.add_argument("audio", nargs="+")
    s.set_defaults(run=screen)
    args = p.parse_args()
    args.run(args)


if __name__ == "__main__":
    main()
