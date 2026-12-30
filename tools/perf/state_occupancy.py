"""Read completed sweeps in a closed diagnostic. Project bytes only for known layouts."""
import argparse
import json
from pathlib import Path
import re
import subprocess

from jfr_hot import jfr_bin
from playbench.telemetry import Recording, require

EVENT = "exilecraft.StateOccupancy"
COUNTS = ("present", "cleared", "framed", "full", "custom", "needsRow", "privateRows", "traitRuns")
MARKERS = {"headerBytes", "views", "directViews", "unopenedViews"}
FLAGS = ("packed", "traits", "lighting")


def layout(v, feature):
    if not MARKERS.intersection(v):
        # The original recorder predated the VM marker and assumed stock Java 21.
        return (12, "assumed") if feature == "21" else (None, "unavailable")
    require(MARKERS <= v.keys(), "Incomplete layout markers")
    header = v["headerBytes"]
    require(type(header) is int and (header == 0 or header == 12 and feature in ("21", "25")
            or header == 8 and feature == "25"), "Invalid JVM layout")
    require(type(v["views"]) is bool and type(v["directViews"]) is int
            and type(v["unopenedViews"]) is int
            and 0 <= v["unopenedViews"] <= v["directViews"] <= v["states"]
            and (v["views"] or v["directViews"] == 0), "Inconsistent deferred views")
    return (header, "observed") if header else (None, "unavailable")


def summarize(trace, events):
    trace.identity()
    runtime = trace.events.get("runtime", [])
    require(runtime and len(runtime) == len(trace.states) and all(
        len(row) == 3 and row[1] == runtime[0][1] and row[2] == "true" for row in runtime),
            "Expected a diagnostic recording")
    require(events, "No completed occupancy sweeps")
    version = runtime[0][1]
    match = re.match(r"^(\d+)(?:[.+-]|$)", version)
    feature = match.group(1) if match else None
    profile = None
    first = trace.frames[0].seq
    previous = first - 1
    rows = []
    for event in sorted(events, key=lambda e: e["values"]["firstFrame"]):
        v = event["values"]
        a, b, n = v["firstFrame"], v["lastFrame"], v["states"]
        require(event["type"] == EVENT and previous < a <= b <= trace.frames[-1].seq
                and n > 0 and b-a == (n-1)//4096, "Overlapping or incomplete sweep")
        frames = trace.frames[a-first:b-first+1]
        scene, visit, world = v["scene"], v["visit"], frames[0].world
        require((scene == "title" and visit == 0 and world == "none")
                or (scene == "game" and visit > 0 and world in ("remote", "integrated")),
                "Unexpected scene or world")
        require(all((f.scene, f.visit, f.world) == (scene, visit, world) for f in frames),
                "Scene or connection changed during sweep")
        require(all(type(v[k]) is int and 0 <= v[k] <= n for k in COUNTS), "Invalid state counts")
        require(all(type(v[k]) is bool for k in FLAGS), "Invalid layout flags")
        header, source = layout(v, feature)
        current = (header, source, v.get("views"), *(v[k] for k in FLAGS))
        require(profile is None or profile == current, "Changing JVM or state layout")
        profile = current
        refs = v["present"] + v["cleared"]
        require(v["full"] + v["custom"] <= n
                and max(refs, v["framed"], v["custom"]) <= v["needsRow"] <= refs + v["framed"] + v["custom"],
                "Inconsistent overlap")
        require((v["privateRows"] >= v["needsRow"] if v["packed"] else v["privateRows"] == 0)
                and (v["traitRuns"] >= b-a+1 if v["traits"] else v["traitRuns"] == 0)
                and not (v["traits"] and v["lighting"]), "Inconsistent layout")
        # One row per qualifying state plus the two shared rows. The sparse estimate
        # excludes class/static overhead and uses the current helper, even for stock input.
        slots = v["privateRows"] if v["packed"] else v["needsRow"]
        # Compact headers shrink stock. With ordinary headers, deferred views
        # push full traits to 96 bytes when the outer isAir read is preserved.
        trait_delta = 32 if header == 8 or v.get("views") else 40
        rows.append(dict(firstFrame=a, lastFrame=b, scene=scene, visit=visit, world=world, states=n,
                         allFocused=all(f.active and f.focused for f in frames),
                         allAlive=all(f.alive for f in frames) if visit else None,
                         packed=v["packed"], traits=v["traits"], lighting=v["lighting"],
                         **{k: v[k] for k in COUNTS},
                         views=v.get("views"), directViews=v.get("directViews"),
                         unopenedViews=v.get("unopenedViews"),
                         unopenedViewBytes=16*v["unopenedViews"] if header and v.get("views") else None,
                         slotEstimateBytes=8*n-24*(slots+2) if header else None,
                         traitEstimateFloorBytes=trait_delta*n-48*v["traitRuns"]
                         if header and v["traits"] else None))
        previous = b
    label = f"Java {feature} compressed references" if header else "unknown"
    return {"diagnosticOnly": True, "layout": label, "headerBytes": header,
            "headerSource": source, "sweeps": rows}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("recording", type=Path)
    args = parser.parse_args()
    trace = Recording.read(args.recording)
    events = json.loads(subprocess.check_output(
        [jfr_bin(), "print", "--json", "--events", EVENT, str(args.recording)]))
    print(json.dumps(summarize(trace, events["recording"]["events"]), indent=2))
