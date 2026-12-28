"""Review a player's JSONL locally. No upload or benchmark qualification."""
import io
import json
import zlib
from collections import defaultdict
from pathlib import Path
import sys

from playbench.physical import thresholds


LIMIT = 12 * 1024 * 1024


def recording(path):
    # Bound both the input and the expanded stream, including files sent by other players.
    with path.open("rb") as raw:
        data = raw.read(LIMIT + 65537)
    if len(data) > LIMIT + 65536:
        raise ValueError("Recording too large")
    complete = True
    if data.startswith(b"\x1f\x8b"):
        gzip = zlib.decompressobj(16 + zlib.MAX_WBITS)
        try:
            data = gzip.decompress(data, LIMIT + 1)
        except zlib.error as error:
            raise ValueError("Damaged gzip recording") from error
        if gzip.unused_data:
            raise ValueError("Unexpected data after recording")
        complete = gzip.eof
    if len(data) > LIMIT:
        raise ValueError("Recording too large")
    return io.BytesIO(data), complete


def review(path):
    visits = defaultdict(list)
    samples = []
    end = {}
    source, complete = recording(path)
    with source:
        header = json.loads(source.readline())
        if header.get("schema") != 1:
            raise ValueError("Unsupported recording")
        for line in source:
            if not line.endswith(b"\n"):
                break  # interrupted final write
            item = json.loads(line)
            if "end" in item:
                end = item
            elif "atMs" in item:
                samples.append(item)
            elif "view" in item:
                view = item["view"]
                if (view["scene"] == "game" and view["alive"] and view["focused"] and view["hud"]
                        and view["visit"] > 0 and view["world"] in ("remote", "integrated")):
                    visits[(view["world"], view["visit"])].append(item)
    result = dict(header, end=end.get("end", "partial") if complete else "partial", samples=len(samples), visits=[],
                  dropped=max([row.get("dropped", 0) for row in [*samples, end]]),
                  frameError=any(row.get("frameError") for row in [*samples, end]))
    for field in ("heapUsedBytes", "privateBytes", "workingSetBytes", "peakWorkingSetBytes",
                  "gpuSharedBytes", "gpuDedicatedBytes", "pagesInputPerSec", "availableBytes"):
        values = [s[field] for s in samples if field in s]
        if values:
            key = "min" if field == "availableBytes" else "max"
            result[f"{key}_{field}"] = (min if key == "min" else max)(values)
    if "max_peakWorkingSetBytes" in result:
        result.update(thresholds(result["max_peakWorkingSetBytes"]))
    if len(samples) > 1:
        result["gcMsDuringCapture"] = samples[-1]["gcMs"] - samples[0]["gcMs"]
        result["largestSampleGapMs"] = max(b["atMs"]-a["atMs"] for a,b in zip(samples,samples[1:]))
    for (world, visit), windows in sorted(visits.items()):
        seconds = sum(w["elapsedUs"] for w in windows) / 1e6
        worst = max(windows,key=lambda w:w["worstUs"])
        if seconds > 0:
            result["visits"].append(dict(world=world,visit=visit,focusedSeconds=round(seconds,2),
                fps=round(sum(w["frames"] for w in windows)/seconds,2),
                over100Ms=sum(w["over100Ms"] for w in windows),
                worstFrameMs=worst["worstUs"]/1000, windowEndMs=worst["endMs"],
                settingsAtWorst=worst.get("settings")))
    return result


if __name__ == "__main__":
    print(json.dumps(review(Path(sys.argv[1])), indent=2))
