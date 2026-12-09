#!/usr/bin/env python3
"""Sort every open issue of the town, realm and defence systems into lanes, for the master plan.

docs/handoff/town-systems/README.md is the plan (written by hand); this writes its ticket inventory,
docs/handoff/town-systems/inventory/<lane>.md, one table per lane, from the live issues:

    python3 tools/handoff/town_systems.py            # fetch open issues with gh, write the inventory
    python3 tools/handoff/town_systems.py --from F   # use a saved `gh issue list --json number,title,body,labels` dump
    python3 tools/handoff/town_systems.py --check    # exit 1 when the inventory on disk is stale

Each issue goes to the first lane whose title pattern it matches (lanes are in priority order), else to the lane
whose body pattern it matches most often (at least twice), else it is out of scope. Per issue it pulls the
"Done when" sentence, the issues it says it waits on, and its kind: verify (a build, boot, GameTest or client look of
code already landed), ian (a call only Ian makes), or code. Fix a misfiled issue by adding its number to a lane's
`pin` (or to OUT), never by hand-editing the inventory.
"""
from __future__ import annotations

import argparse
import json
import re
import subprocess
import sys
from dataclasses import dataclass, field
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT_DIR = ROOT / "docs" / "handoff" / "town-systems" / "inventory"


@dataclass
class Lane:
    key: str
    name: str
    title: str  # regex over the title (case-insensitive)
    body: str  # regex over the body, counted
    pin: set[int] = field(default_factory=set)


# Priority order: an issue whose title matches two lanes goes to the earlier one.
LANES = [
    Lane("settlements", "Settlements and town growth (Millénaire)",
         r"settlement|hamlet|steading|mill[eé]naire|town growth|cavern town|village|town layout|planbook|"
         r"tiers' buildings|\bcapitals?\b|buildings as plans",
         r"settlement|mill[eé]naire|TownGrowth|PlanBook|hamlet|steading|village worldgen",
         {29, 131, 1322, 1925, 2508, 2661, 2662, 2663, 2697, 2698, 2699, 1685, 1686, 2264, 2450, 2451}),
    Lane("defence", "Defence: invasions, raids, turrets, the Command Post, squads",
         r"invasion|\braids?\b|siege|turret|^defen[cs]e:|base defen|tower defen|biters?\b|minetorio's queen|alarm|"
         r"command post|squad|tactical|horde|garrison|war engines and crews|killing grounds|raider",
         r"invasion|turret|Command Post|squad|biter|raider",
         {555, 556, 557, 1166, 1197, 1909, 1910, 1911, 1912, 1913, 1938, 1946, 1921, 1926, 523, 524, 753, 2287,
          1694, 1173, 478, 1763}),
    Lane("realms", "Realms, the CK3 layer and factions",
         r"^realms?\b|realm (economy|diplomacy|trade|history)|realm:|ck3|player house|npc house|house banner|succession|"
         r"fealty|vassal|barony|holdings|diplomac|embargo|tributar|core factions|order line|living vigil|grand aester",
         r"realm|CK3|fealty|claim|succession|holding",
         {1418, 1420, 1428, 1562, 1915, 1916, 1917, 1918, 1919, 1920, 1927, 2112, 2113, 2115, 2117, 2119, 2240,
          2266, 2309, 2310, 2311, 2312, 2313, 2314, 2315, 2316, 2317, 2318, 1848, 1995}),
    Lane("crime", "Crime and the law",
         r"crime|warrant|thie[fv]|pickpocket|bount|contraband|smuggl|jail|outlaw|banned goods|law perks|toll post",
         r"crime|warrant|Witnesses|pickpocket|contraband",
         {1177, 1939, 1947, 2629, 2645, 1940, 1860}),
    Lane("sim", "Simulation core, SpacetimeDB and Exile AI's story",
         r"spacetime|sim core|exile ai|director's|skald|undertaking|chronicle|storyteller|^delves?:|"
         r"web view of the simulation|history tuning",
         r"SpacetimeDB|exile-sim|Skald|Storyteller",
         {175, 1442, 1649, 1656, 1660, 1662, 1664, 1665, 1698, 1699, 1716, 1721, 1722, 1732, 1770, 1774, 1847, 2111,
          2121, 2234, 2242, 2319, 2320, 2321, 2322, 2323, 2324, 2325, 2326, 2327, 2328, 2329, 2344, 2346, 2364, 2391,
          2428, 2433, 2434, 2435, 2436, 2437, 2438, 2439, 1756, 1970, 1634, 2683}),
    Lane("economy", "Economy, trade, shops and merchants",
         r"econom|market board|shops?\b|price|barter|haggl|merchant|peddler|trading post|emporium|baskets|"
         r"town scribe|coins for",
         r"TownTrade|TownShop|economy|merchant|peddler|Emporium",
         {26, 549, 619, 1801, 1823, 2123, 2124, 2125, 2128, 2206, 2208, 2274, 2276, 2280, 2281, 1523}),
    Lane("travel", "Roads, coaches, caravans and travel",
         r"via romana|coach|caravan|town's yard cart|yard carts?|road tamper|signal smoke",
         r"RoadWorks|TownLinks|Via Romana|caravan",
         {1859, 1465, 1489, 1390}),
    Lane("districts", "Districts, real work and town workers",
         r"district|woodlot|pasture|stockpile|real work|station trade|work goal|hauler|collier|abstract output",
         r"DistrictHand|StationHand|RealWork",
         {1526, 2441, 2467, 2452, 2453}),
    Lane("folk", "Townsfolk life, talk and companions",
         r"townsfol|townsperson|town npc|tongue|dialogue tags|\bwants\b|gossip|wedding|funeral|family life|"
         r"elders|lodg|resident|specialist|companion|day-hire|town life|census|reeve|famine|lean months|"
         r"heritage",
         r"Townsperson|townsfolk|TownTalk|TownFolk",
         {176, 682, 724, 1074, 1181, 1542, 1815, 1850, 1880, 1898, 1899, 1900, 1901, 1902, 1903, 1904, 1905,
          2146, 2229, 2239, 2241, 2277, 2278, 2279, 2282, 1008}),
]
# Issues a pattern drags in that belong to other systems (bosses, block families, art, perks, mods).
OUT: set[int] = {13, 558, 43, 55, 88, 128, 157, 207, 233, 304, 381, 450, 464, 520, 563, 567, 609, 612, 672, 703, 705,
                 707, 734, 907, 912, 915, 1007, 1050, 1058, 1145, 1164, 1172, 1195, 1196, 1198, 1256, 1257, 1351,
                 1358, 1364, 1391, 1398, 1404, 1425, 1451, 1458, 1472, 1476, 1490, 1495, 1496, 1498, 1501, 1516,
                 1529, 1538, 1545, 1548, 1552, 1553, 1569, 1577, 1641, 1661, 1671, 1674, 1677, 1689, 1691, 1704,
                 1711, 1715, 1725, 1733, 1759, 1766, 1769, 1790, 1799, 1812, 1818, 1826, 1828, 1832, 1833, 1837,
                 1838, 1842, 1865, 1874, 1885, 1944, 1952, 1961, 1962, 1963, 1964, 1971, 2060, 2068, 2074, 2079,
                 2080, 2088, 2089, 2094, 2095, 2108, 2109, 2116, 2120, 2129, 2136, 2140, 2141, 2147, 2152, 2162,
                 2185, 2194, 2213, 2219, 2231, 2233, 2256, 2261, 2268, 2284, 2296, 2297, 2335, 2343, 2367, 2369,
                 2375, 2384, 2402, 2489, 2527, 2528, 2529, 2530, 2532, 2572, 2646, 2647, 2671, 2689, 2690, 2692,
                 2702, 21, 38}
DONE = re.compile(r"\*{0,2}done (when|means)\*{0,2}:?\*{0,2}\s*(.+?)(?:\n\n|$)", re.I | re.S)
WAITS = re.compile(r"(?:blocked on|waits? on|depends on|after|needs)\s+((?:#\d+[,\s and]*)+)", re.I)
VERIFY = re.compile(r"\b(boot check|client check|client look|run (the )?gametests?|compile|not compiled|uncompiled|"
                    r"unbuilt|see .* in a client|playtest|rerun)\b", re.I)
IAN = re.compile(r"\b(ian'?s call|needs ian|ian to decide|for ian|waiting on ian|ian answers|his call)\b", re.I)


def fetch() -> list[dict]:
    out = subprocess.run(["gh", "issue", "list", "--state", "open", "--limit", "4000", "--json",
                          "number,title,body,labels"], cwd=ROOT, check=True, capture_output=True, text=True).stdout
    return json.loads(out)


def lane_of(issue: dict) -> Lane | None:
    n, title, body = issue["number"], issue["title"], issue.get("body") or ""
    if n in OUT:
        return None
    for lane in LANES:
        if n in lane.pin:
            return lane
    for lane in LANES:
        if re.search(lane.title, title, re.I):
            return lane
    best, hits = None, 2
    for lane in LANES:
        h = len(re.findall(lane.body, body, re.I))
        if h > hits:
            best, hits = lane, h
    return best


def kind(issue: dict) -> str:
    text = issue["title"] + "\n" + (issue.get("body") or "")
    if IAN.search(text):
        return "ian"
    if VERIFY.search(issue["title"]) or re.search(r"^(boot|client|gametests?|verify|run )", issue["title"], re.I):
        return "verify"
    return "code"


def done_when(body: str) -> str:
    m = DONE.search(body or "")
    if not m:
        return ""
    s = " ".join(m.group(2).split())
    return s if len(s) <= 260 else s[:257] + "..."


def waits(body: str) -> list[int]:
    out: list[int] = []
    for m in WAITS.finditer(body or ""):
        out += [int(x) for x in re.findall(r"#(\d+)", m.group(1))]
    return sorted(set(out))


def cell(s: str) -> str:
    return s.replace("|", "\\|").replace("\n", " ")


def brief(lane: Lane) -> str:
    """The lane's hand-off brief (written by hand, in ../lanes/)."""
    return "travel-and-districts.md" if lane.key in ("travel", "districts") else f"{lane.key}.md"


def render(lane: Lane, issues: list[dict], still_open: set[int]) -> str:
    rows = sorted(issues, key=lambda i: i["number"])
    counts = {k: sum(1 for i in rows if kind(i) == k) for k in ("code", "verify", "ian")}
    lines = [f"# {lane.name}: open issues", "",
             f"Generated by `tools/handoff/town_systems.py` from the live issues; do not edit by hand. "
             f"{len(rows)} open: {counts['code']} code, {counts['verify']} verify, {counts['ian']} Ian's call. "
             f"The lane's state, order, sub-lanes and file ownership are in [../lanes/{brief(lane)}](../lanes/{brief(lane)}); "
             f"the whole plan is [../README.md](../README.md). A waited-on issue that is closed shows struck through.", "",
             "| # | Title | Kind | Waits on | Done when |", "|---|---|---|---|---|"]
    for i in rows:
        w = ", ".join(f"#{x}" if x in still_open else f"~~#{x}~~"
                      for x in waits(i.get("body") or "") if x != i["number"])
        lines.append(f"| [#{i['number']}](https://github.com/cybersicilian/exilecraft/issues/{i['number']}) | "
                     f"{cell(i['title'])} | {kind(i)} | {w} | {cell(done_when(i.get('body') or ''))} |")
    return "\n".join(lines) + "\n"


def build(issues: list[dict]) -> dict[str, str]:
    by: dict[str, list[dict]] = {l.key: [] for l in LANES}
    out_of_scope = 0
    for i in issues:
        lane = lane_of(i)
        if lane is None:
            out_of_scope += 1
        else:
            by[lane.key].append(i)
    still_open = {i["number"] for i in issues}
    files = {f"{l.key}.md": render(l, by[l.key], still_open) for l in LANES}
    total = sum(len(v) for v in by.values())
    index = [f"# Town, realm and defence systems: open issues by lane", "",
             f"Generated by `tools/handoff/town_systems.py`. {total} of {len(issues)} open issues fall in these systems; "
             f"{out_of_scope} are other systems.", "", "| Lane | Open | Code | Verify | Ian |", "|---|---|---|---|---|"]
    for l in LANES:
        rows = by[l.key]
        index.append(f"| [{l.name}]({l.key}.md) | {len(rows)} | " + " | ".join(
            str(sum(1 for i in rows if kind(i) == k)) for k in ("code", "verify", "ian")) + " |")
    files["index.md"] = "\n".join(index) + "\n"
    return files


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--from", dest="src")
    ap.add_argument("--check", action="store_true")
    a = ap.parse_args()
    issues = json.loads(Path(a.src).read_text()) if a.src else fetch()
    files = build(issues)
    if a.check:
        stale = [n for n, text in files.items() if not (OUT_DIR / n).exists() or (OUT_DIR / n).read_text() != text]
        if stale:
            print("stale:", ", ".join(stale))
            return 1
        return 0
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    for n, text in files.items():
        (OUT_DIR / n).write_text(text)
    print((OUT_DIR / "index.md").read_text())
    return 0


if __name__ == "__main__":
    sys.exit(main())
