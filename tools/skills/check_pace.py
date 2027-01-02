"""Check every shipped skill against the Java pacing rules without a pack build. Requires JDK 21."""
import json
from pathlib import Path
import re
import subprocess
import tempfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
RULES = ROOT / "libs/exile-rules/src/main/java/com/cybersicilian/exile/rules"
TABLE = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile/skills"


def main():
    skills = [json.loads(p.read_text()) for p in TABLE.glob("*.json")]
    direct = {s["skill"] for s in skills if "groups" not in s} - {"overachiever"}
    nested = [child for s in skills for group in s.get("groups", []) for child in group["skills"]]
    if len(nested) != len(set(nested)) or set(nested) != direct - {"social"}:
        raise SystemExit("Each ordinary skill must feed exactly one superskill")
    pace = RULES / "TrainingPace.java"
    weights = pace.read_text().split("default ->", 1)[0]
    rated = set(re.findall(r'"([a-z_]+)"', weights))
    if direct != rated:
        raise SystemExit(f"Missing {direct - rated}, obsolete {rated - direct}")
    print(f"{len(skills)} skills: {len(direct)} direct, {len(skills)-len(direct)-1} averages, one overflow", flush=True)
    with tempfile.TemporaryDirectory() as out:
        subprocess.run(["javac", "-d", out, RULES / "XpCurve.java", pace,
                        RULES / "company/RubberBand.java", HERE / "PaceCheck.java"], check=True)
        subprocess.run(["java", "-cp", out, "PaceCheck", *sorted(direct)], check=True)


if __name__ == "__main__":
    main()
