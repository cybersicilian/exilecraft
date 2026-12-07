"""Draws the Compendium's five diagram plates (#69) as SVG in the book's engraving style. Classes are styled by
template.html (.dg ...), so the plates follow the page's ink and brass.

    python3 tools/encyclopedia/draw_diagrams.py [OUT_DIR]   (default: tools/encyclopedia/plates/diagrams)

Each plate is drawn from the text around its placeholder in the design document; change the data here and rerun."""
import sys, math
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "progression"))
from acts import acts as declared_acts  # noqa: E402  (the Acts table: names and Ages)
from xml.sax.saxutils import escape as esc
OUT = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parent / "plates" / "diagrams"

def svg(name, w, h, body, title):
    mk = f'dg-ar-{name}'
    head = (f'<svg class="dg" viewBox="0 0 {w} {h}" xmlns="http://www.w3.org/2000/svg" role="img" aria-label="{esc(title)}">'
            f'<defs><marker id="{mk}" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse">'
            f'<path class="dg-head" d="M0 1L10 5L0 9z"/></marker></defs>'
            f'<rect class="dg-frame" x="3" y="3" width="{w-6}" height="{h-6}"/>')
    (OUT / f"{name}.svg").write_text(head + body.replace("ARROW", f"url(#{mk})") + "</svg>\n", encoding="utf-8")

def t(x, y, s, cls="dg-t", anchor="middle"):
    return f'<text class="{cls}" x="{x}" y="{y}" text-anchor="{anchor}">{esc(s)}</text>'

def box(x, y, w, h, cls="dg-box"):
    return f'<rect class="{cls}" x="{x}" y="{y}" width="{w}" height="{h}" rx="3"/>'

def line(x1, y1, x2, y2, cls="dg-ln"):
    return f'<path class="{cls}" d="M{x1} {y1}L{x2} {y2}" marker-end="ARROW"/>'

def path(d, cls="dg-ln"):
    return f'<path class="{cls}" d="{d}" marker-end="ARROW"/>'

# 1. progression map: eleven acts, four Reaches, one finale
# Names and Ages from the Acts table (docs/progression/README.md); level bands stay here.
BANDS = ["1–50", "50–120", "120–200", "200–280", "280–360", "360–450", "450–550", "550–650", "650–750", "750–850", "850–999"]
ACTS = declared_acts()
acts = [(str(a.act), a.short_name, a.age, BANDS[a.act]) for a in ACTS[:10]]
b = [t(240, 26, "The ladder: one boss ends each act, and its core opens the next act's tech", "dg-cap")]
xs = [52, 146, 240, 334, 428]
pos = [(xs[i], 70) for i in range(5)] + [(xs[4 - i], 168) for i in range(5)]
for i, ((x, y), (n, name, age, band)) in enumerate(zip(pos, acts)):
    hard = n in ("8", "9")
    b.append(f'<circle class="{"dg-node dg-hard" if hard else "dg-node"}" cx="{x}" cy="{y}" r="15"/>')
    b.append(t(x, y + 5, n, "dg-num"))
    b.append(t(x, y + 31, name, "dg-t"))
    b.append(t(x, y + 44, age, "dg-s"))
    b.append(t(x, y + 56, "level " + band, "dg-s"))
    if i < 9:
        nx, ny = pos[i + 1]
        if ny == y:
            d = 1 if nx > x else -1
            b.append(line(x + 17 * d, y, nx - 19 * d, ny))
        else:
            b.append(path(f"M{x + 17} {y}C{x + 46} {y} {x + 46} {ny} {nx + 19} {ny}"))
b.append(t(146, 240, "Act 8 starts Hardmode, the Second Starfall", "dg-s"))
b.append(path("M37 176C6 196 6 240 30 260", "dg-ln"))
b.append(box(18, 262, 444, 86, "dg-band"))
b.append(t(240, 279, f"Act 10, the final act: the {ACTS[10].age} · level {BANDS[10]}", "dg-num2"))
reaches = [("The Gearward", "motion", "Tensium"), ("The Kiln", "heat", "Pyrrhium"),
           ("The Stormwire", "current", "Fulgurium"), ("The Prism", "light", "Prismium")]
for i, (r, tech, mat) in enumerate(reaches):
    x = 26 + i * 78
    b.append(box(x, 288, 72, 36))
    b.append(t(x + 36, 302, r, "dg-t"))
    b.append(t(x + 36, 316, f"{tech} · {mat}", "dg-s"))
    b.append(path(f"M{x + 36} 324L{x + 36} 334L342 334", "dg-thin"))
b.append(box(344, 286, 110, 58, "dg-box dg-gilt"))
b.append(t(399, 301, "Stellar Cannon", "dg-t"))
b.append(t(399, 314, "fires the four keys", "dg-s"))
b.append(t(399, 327, "into the Dark Realm:", "dg-s"))
b.append(t(399, 339, "the Hollow Star", "dg-s"))
svg("progression-map", 480, 356, "".join(b), "Progression map: eleven acts, four Reaches, one finale")

# 2. progression loop: four stages around the ARPG core
cx, cy, R = 240, 168, 108
b = [f'<circle class="dg-ring" cx="{cx}" cy="{cy}" r="{R}"/>',
     f'<circle class="dg-core" cx="{cx}" cy="{cy}" r="46"/>',
     t(cx, cy - 6, "The ARPG core", "dg-t"), t(cx, cy + 8, "Exile Core: levels,", "dg-s"), t(cx, cy + 20, "skills, affixes", "dg-s")]
stages = [("Fight", "bosses, dungeons, maps", "cores, loot, ore"), ("Forge", "Tinkers gear", "Apotheosis affixes"),
          ("Build", "Create, Oritech, AE2", "the next tech tier"), ("Settle", "homes, meals, towns", "the multiplier")]
for i, (name, a, c) in enumerate(stages):
    ang = math.radians(-90 + 90 * i)
    x, y = cx + R * math.cos(ang), cy + R * math.sin(ang)
    b.append(box(x - 62, y - 22, 124, 44, "dg-box dg-fill"))
    b.append(t(x, y - 6, name, "dg-num2"))
    b.append(t(x, y + 7, a, "dg-s"))
    b.append(t(x, y + 18, c, "dg-s"))
    a1, a2 = math.radians(-90 + 90 * i + 24), math.radians(-90 + 90 * i + 66)
    b.append(f'<path class="dg-ln" d="M{cx + R * math.cos(a1):.1f} {cy + R * math.sin(a1):.1f}A{R} {R} 0 0 1 {cx + R * math.cos(a2):.1f} {cy + R * math.sin(a2):.1f}" marker-end="ARROW"/>')
b.append(t(240, 318, "Each lap raises a tier of combat and a tier of tech together", "dg-cap"))
svg("progression-loop", 480, 330, "".join(b), "Progression loop: four stages around the ARPG core")

# 3. economy loop: one settlement, its players, neighbours and people
b = [box(170, 128, 140, 58, "dg-box dg-gilt"), t(240, 150, "The stockpile", "dg-num2"), t(240, 166, "one settlement's goods", "dg-s"), t(240, 178, "in the town hall's ledger", "dg-s")]
nodes = {"Players": (240, 40, "bring goods, take goods"), "Prices": (400, 157, "follow the stockpile"),
         "Jobs": (240, 272, "villagers take work that pays"), "Mood": (80, 157, "grow, stay or migrate")}
for k, (x, y, s) in nodes.items():
    b.append(box(x - 64, y - 20, 128, 40, "dg-box dg-fill"))
    b.append(t(x, y - 3, k, "dg-t"))
    b.append(t(x, y + 11, s, "dg-s"))
b += [path("M240 60L240 126"), path("M312 150L334 150"), path("M400 177C400 240 340 272 306 272"),
      path("M174 272C110 272 80 230 80 179"), path("M80 137C80 80 140 40 174 40")]
b.append(box(352, 30, 112, 40, "dg-box dg-dash"))
b.append(t(408, 46, "Neighbours", "dg-t"))
b.append(t(408, 60, "trade the surplus", "dg-s"))
b.append(f'<path class="dg-thin" d="M352 50C320 50 300 100 302 126" marker-end="ARROW" marker-start="ARROW"/>')
b.append(t(240, 322, "What players bring moves prices, prices move people, mood moves the town", "dg-cap"))
svg("economy-loop", 480, 334, "".join(b), "Economy loop: one settlement, its players, neighbours and people")

# 4. skill map: three areas of ten skills, one character level, perks and feats
areas = [("Fight", ["Warrior", "Sentinel", "Archery", "Gunnery", "Channeling", "Warding", "Summoning", "Performance", "Throwing", "Siegecraft"]),
         ("Make", ["Smithing", "Gunsmithing", "Engineering", "Arcana", "Enchanting", "Alchemy", "Cooking", "Construction", "Tailoring", "Gemcutting"]),
         ("Settle", ["Mining", "Logging", "Farming", "Husbandry", "Foraging", "Hunting", "Fishing", "Exploration", "Trade", "Agility"])]
b = []
for i, (area, skills) in enumerate(areas):
    x = 18 + i * 152
    b.append(box(x, 16, 140, 196))
    b.append(t(x + 70, 34, area, "dg-num2"))
    for j, s in enumerate(skills):
        b.append(t(x + 70, 54 + j * 15.5, s, "dg-t"))
    b.append(path(f"M{x + 70} 214L{240 + (i - 1) * 40} 244", "dg-thin"))
b.append(box(150, 246, 180, 40, "dg-box dg-gilt"))
b.append(t(240, 263, "One character level", "dg-num2"))
b.append(t(240, 277, "each skill level-up feeds it", "dg-s"))
b.append(path("M190 286L120 312")); b.append(path("M290 286L360 312"))
b.append(box(40, 312, 160, 36, "dg-box dg-fill")); b.append(t(120, 327, "A perk point a level", "dg-t")); b.append(t(120, 340, "spent in any skill's constellation", "dg-s"))
b.append(box(280, 312, 160, 36, "dg-box dg-fill")); b.append(t(360, 327, "A feat every tenth level", "dg-t")); b.append(t(360, 340, "a verb no one skill owns", "dg-s"))
svg("skill-map", 480, 360, "".join(b), "Skill map: three areas of ten skills, one character level, perks and feats")

# 5. material flow: sources, one processing chain, the chart, three uses
b = [box(16, 40, 96, 74, "dg-box dg-fill"), t(64, 60, "Sources", "dg-num2"), t(64, 76, "ore, mined", "dg-s"), t(64, 88, "mob drops", "dg-s"), t(64, 100, "the Starfall", "dg-s")]
b += [box(130, 30, 132, 94), t(196, 48, "One chain", "dg-num2")]
for j, s in enumerate(["by hand · Act 0", "Create · Acts 1–6", "Oritech · Act 7 on"]):
    b.append(t(196, 66 + j * 16, s, "dg-s"))
b.append(t(196, 116, "crush, wash, smelt, refine", "dg-s"))
b += [box(280, 46, 92, 60, "dg-box dg-gilt"), t(326, 68, "The Chemist's", "dg-t"), t(326, 82, "Chart", "dg-num2"), t(326, 96, "elements, compounds", "dg-s")]
b += [line(112, 77, 128, 77), line(262, 77, 278, 77), '<path class="dg-thin" d="M326 106L326 128L290 128L290 257"/>']
uses = [("Smelting and alloying", "then smithing"), ("Alchemy", "reagents and brews"), ("Machine parts", "each metal by its role")]
for j, (u, s) in enumerate(uses):
    y = 150 + j * 48
    b.append(box(300, y, 164, 38, "dg-box dg-fill"))
    b.append(t(382, y + 16, u, "dg-t")); b.append(t(382, y + 29, s, "dg-s"))
    b.append(path(f"M290 {y + 19}L298 {y + 19}", "dg-thin"))
b += [box(120, 168, 132, 52, "dg-box dg-dash"), t(186, 186, "Byproducts", "dg-t"), t(186, 199, "are pollution until a", "dg-s"), t(186, 211, "scrubber returns elements", "dg-s")]
b.append(path("M196 124L196 166", "dg-thin"))
b.append(path("M252 182C268 182 266 98 278 98", "dg-thin"))
b.append(t(240, 316, "Every material takes the same road", "dg-cap"))
svg("material-flow", 480, 328, "".join(b), "Material flow: sources, one processing chain, the chart, three uses")
