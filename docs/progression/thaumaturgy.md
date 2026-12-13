# Thaumaturgy: what Thaumcraft adds to the Resonant Art

Ian, 2026-12-06: "Let's take the inspiration of Thaumcraft and wire it into the magic system." Thaumcraft has no
1.21.1 port (Thavma is an alpha rewrite with its own licence), so it is a **source of mechanics, not a mod to add**, like
Psi and ChromatiCraft ([magic-roots.md](magic-roots.md), #2393). Names and looks stay the pack's own,
and no player-facing text says "Thaumcraft" or "aspect". Every piece below passes the lean and one-verb rules
([README § Rules every family follows](README.md)) and plugs into a system that already exists.

## Thaumcraft's parts, settled

| Thaumcraft part | Call | Where it goes (the one owner) |
| --- | --- | --- |
| Aspects (a currency of 40-odd primal words) | **Cut** | The elements are the aspects. Chemistry already has real elements, flame colours and the Chart ([chemistry-early.md](chemistry-early.md)); a second elemental currency would be a collision |
| Essentia jars and tubes | **Cut** | Create pipes carry Liquid Resonance; jars and pools are the vessels ([magic-roots.md](magic-roots.md) Hold) |
| Thaumometer (scan to learn) | **Keep: Scan** | The Focus lens (Act 2 accessory) reads makeup into the Chart. See 1 |
| Nodes (auras you tap) | **Keep: Tap** | Resonance seeps in Starfall craters, a place-bound Draw source. See 2 |
| Flux and taint (magic's residue) | **Keep: Backlash** | The one pollution number, raised by overreaching magic, soaked by salt lines and scrubbers. See 3 |
| Infusion instability | **Merge** | One rule on the enchanting apparatus: big recipes make Backlash unless a salt ring is laid. See 4 |
| Research on a hex board | **Cut** | The Ledger is the knowledge surface; scanning is the discovery gate. A second puzzle UI is "too extra" |
| Arcane workbench (crafts cost vis) | **Cut** | Inscription table, scroll forge and apparatus already own Shape |
| Wand caps and rods | **Merge** | Already the Tinkers wand and staff: crystal head, shaft, binding ([spellcraft.md](spellcraft.md) § 4) |
| Golems | **Cut** | Automata and Ars' workers own it (magic-roots Workers) |
| Warp (forbidden knowledge) | **Open** | A card to Ian: should the eldritch school (Act 6) cost something lasting? See 5 |

## 1. Scan (Act 2, the Focus lens)

**Verb:** hold the lens up to a thing and learn what it is made of.

- Use the Focus lens on a block, item, mob or plant: it shows its makeup (the rows in `tools/wiki/makeup.json`) as
  element icons with flame colours, and the first time each element is seen it fills that Chart square.
- The first scan of each distinct thing pays Arcana XP once, scaled by the thing's rarity. This is the pack's
  "element-first Arcana XP" hook ([chemistry-early.md](chemistry-early.md), #34 hook 2), so it is not new work, only a
  second way to fire it.
- The lens also shows seeps (2) and Backlash in the chunk (3) as colour in the air. One lens, one job: reading.
- Discovery gating: Ledger Magic pages for a school's strange ingredients unlock when you have scanned one.

**Costs:** the Focus lens item and Chart exist or are planned; add a use handler, an icon layer and the once-per-thing
record in Core's progress data. Small.

**Landed 2026-12-11 (uncompiled), with two changes:** `spellcraft/Scan` reads a block for any item in
`#exile_core:scanning_lenses`, which holds the Focus lens (`exile_core:focus_lens`, #3344: brass ingots round a glass pane on a stick at the workbench, Act 2, Arcana 10). Each element shows as its flame colour over
the block, and the first scan of each thing pays Arcana once (3 x (rarity + 1)). It writes nothing on the Chart: filling
a square by scan would take the flame test's and the hand's Chemistry firsts away, so the colours only say which flame to
look for. The icon layer, mobs and plants, and the Ledger gating by scan are left for later.

## 2. Tap (Act 3, Resonance seeps)

**Verb:** a place gives Resonance, slowly, to whoever builds a tap on it.

- A **seep** is a worldgen feature in Starfall craters (Act 1 places), where Resonium fell. It gives off its
  element's flame colour (the lens sees it, 1).
- A **tap** (brass, Create-style: a spigot on a pipe) over a seep yields Liquid Resonance at a fixed rate, with a
  daily cap per seep that refills overnight. It is a fourth Draw source beside refining, harvest and the garden
  ([magic-roots.md](magic-roots.md) Draw), and it is finite per day, so README rule 5 (nothing infinite early) holds.
- One seep, one tap: no node types ("hungry", "pale", "unstable") and no node jars.
- The seep's element colour tints Resonance machines placed beside it (crystal growing takes its school from the
  nearest seep), which makes where you build a magical choice. Optional second step; the first works without it.

**Costs:** a placed feature, one tap block and block entity (a fluid source in the Resonance Bridge's terms), a lens
overlay. Medium. Chunk-level, so no per-tick load beyond the tap.

**Built (2026-12-11, uncompiled, agent default: the smallest version):** `spellcraft/Seeps`. The seep is the Starfall
crater's own sky stone shell and the tap is any Create pump or pipe on it: a sky stone block inside a crater has a
drain-only Liquid Resonance face; outside a crater it has none, so carried-off sky stone is no seep. Each crater gives
at most 5 mB a tick and 1,000 mB a day, from whichever of its blocks, and refills each morning (the tally is saved
with the level). No new block, feature or sprite. The lens reads a seep (2026-12-13, uncompiled): used on a crater's sky
stone it shows what the seep has left to give today as motes of light, none once the day's draw is spent (`Scan.place`).
Not built, by default (DESIGN-CALLS § thaumaturgy, call 5): the brass tap block, and tinting machines by the nearest
seep. `SeepsGameTest`.

## 3. Backlash (Act 3 on, magic's residue)

**Verb:** overreaching magic leaves a mark on the place.

- Reuse the one pollution number per chunk (`pollution/PollutionData`, `PollutionService`); no second channel. Cause:
  casting at an empty bar (`ManaOverflow` and the bar already know), burning an unstable infusion (4), and running
  Resonance machines hot. Effect: what high pollution already does (slow crops, village mood, nest blight), and a
  magical read as wisps and distortion near the worst chunks.
- Answers, each one verb: a **salt line** (Chemist's bench, Act 2; `chemistry/SaltLine`) soaks it locally, a
  **scrubber** takes it out industrially, and the lens shows where it is. Magic and tech clean the same mess.
- Why it fits: the pack's theme is a finite world that remembers what you did to it. Magic gets the same bill as
  factories, which is the Thaumcraft flux idea without a new meter.

**Costs:** one `PollutionService.add` call from three places and a config row. Small. The wisp read is a later polish.

**Landed 2026-12-11 (uncompiled):** `spellcraft/Backlash`. A cast that leaves the bar under a tenth adds 4 air to the
caster's chunk (Iron's `SpellOnCastEvent`, read last); a finished apparatus craft adds 12 (`ApparatusActMixin`). Eight
or more salt lines within 3 blocks of the spot take all of it, for both. The wisp read landed 2026-12-13 (uncompiled):
the lens shows the chunk's foul air as dark wisps over the block it is used on, more the fouler it is (`Scan.wisps`).
Running Resonance machines hot is not a cause, by default (DESIGN-CALLS § thaumaturgy, call 4).

## 4. Steady the apparatus (Act 4 on, merged infusion)

**Verb:** a big working needs a clean room.

- Each enchanting-apparatus recipe gets an instability by tier (the recipe rules already tag them by act). Items
  on its pedestals add to it. Unless a salt ring (lines on the floor round the apparatus) cancels it, a finished
  craft adds Backlash (3) and may spoil a share of the output.
- No new stabiliser block and no symmetry maths: the existing salt line is the answer, so Act 4's apparatus teaches
  Act 2's chemistry.

**Costs:** one rule in Core's recipe rules plus a check on the apparatus craft event. Small.

**Landed 2026-12-11 (uncompiled), simpler than drafted:** every finished apparatus craft is unsteady (one flat amount,
no tier table yet) and a salt ring cancels it; spoiling a share of the output is left out until play shows Backlash
alone is too soft.

## 5. Question for Ian: Warp

Thaumcraft's warp is lasting harm from forbidden knowledge. The pack's eldritch school opens at Act 6 (the Warden).
Options: (a) cut it, Backlash is enough; (b) eldritch spells leave a small lasting mark on the caster that salt lines
do not clear, cleared by a Hollowed or Vigil rite (ties to [core-factions](../factions.md)). Default if unanswered: (a).

## Order to build

1. Scan (1): wires an existing hook, ships alone.
2. Backlash (3), then Steady (4): both are calls into pollution.
3. Seeps and taps (2): the only new world content.

Not compiled and nothing here builds until Ian asks for a build (AGENTS.md § Monolith). Tracked in [#2507](https://github.com/cybersicilian/exilecraft/issues/2507).
