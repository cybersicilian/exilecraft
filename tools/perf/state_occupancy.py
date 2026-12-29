"""Read completed sweeps in a closed diagnostic. Byte projections assume the Java 21 replay layout."""
import argparse
import json
from pathlib import Path
import subprocess

from jfr_hot import jfr_bin
from playbench.telemetry import Recording, require

EVENT = "exilecraft.StateOccupancy"
COUNTS = ("present", "cleared", "framed", "full", "custom", "needsRow", "privateRows", "traitRuns")


def summarize(trace, events):
    trace.identity()
    runtime = trace.events.get("runtime", [])
    require(len(runtime) == len(trace.states) and all(row[-1] == "true" for row in runtime),
            "Expected a diagnostic recording")
    require(events, "No completed occupancy sweeps")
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
        rows.append(dict(firstFrame=a, lastFrame=b, scene=scene, visit=visit, world=world, states=n,
                         allFocused=all(f.active and f.focused for f in frames),
                         allAlive=all(f.alive for f in frames) if visit else None,
                         packed=v["packed"], traits=v["traits"], lighting=v["lighting"],
                         **{k: v[k] for k in COUNTS},
                         slotEstimateBytes=8*n-24*(slots+2),
                         traitEstimateFloorBytes=40*n-48*v["traitRuns"] if v["traits"] else None))
        previous = b
    return {"diagnosticOnly": True, "layout": "Java 21 compressed references", "sweeps": rows}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("recording", type=Path)
    args = parser.parse_args()
    trace = Recording.read(args.recording)
    events = json.loads(subprocess.check_output(
        [jfr_bin(), "print", "--json", "--events", EVENT, str(args.recording)]))
    print(json.dumps(summarize(trace, events["recording"]["events"]), indent=2))
