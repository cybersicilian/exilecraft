# Design calls: the Acts 5-10 plot and the progression plan (Ian, 2026-12-05)

Ian's verdicts on the four calls of `docs/inspiration/2026-11-29-acts-5-onward.md` (#533), and on the progression plan
([docs/plans/progression.md](../plans/progression.md)), by question cards on 2026-12-05.

## The progression plan

| Call | Verdict |
|---|---|
| Spread Acts 0-3's food to later acts (ingredient audit, cuisines by region, fish tanks as decor) | **No.** "Nah, let's not worry about that, let's just add more content." The front stays as it is; the curve is evened by adding content to the later acts. |
| Act 6's Store cell (#1589) | **The listening shelf**: a sculk shelf that, asked for an item, makes the chest within range that holds it chime and glow. A shared echo chest was ruled out (remote storage is the Ender chest's Act 8 verb). |
| What agents start on | **Close the Acts 1-9 ladder cells** first, in act order. |
| The Acts 5-10 plot (#533) | Ian reviewed it himself (below). |

## #533 call 1: the five patterns

| Pattern | Verdict |
|---|---|
| A rescued resident per act | **Kept** (#13, #1074). |
| One invasion at Acts 5, 7, 8 and 9 | **Kept.** Acts 5 and 7 have theirs (Cinder Host, Smog Night); Acts 8 and 9 in #2287. |
| One hazard per act | **Dropped as a rule.** Acts need not each have a hazard. Existing hazards stay (radiation at Act 8, vacuum at Act 9), and planned ones (sculk muffling #1079, the Reach hazards #1076) stay only where they earn their place. |
| One place per ring | **Kept** (#2289). |
| Rows for what already exists | Bookkeeping, not asked; done under the plan. |

## #533 call 2: Terraria's shapes at Act 8

| Borrowing | Verdict |
|---|---|
| The Starwake counter-biome spreading from craters | **Kept** (#2288). |
| Meteor ore seeding | **Dropped.** |
| Resonant motes as the war engines' shared summon ingredient | **Dropped.** Each war engine's summon takes its own ingredients (#563). |
| The Eclipse, a daytime event after the Seal breaks | **Kept**, as Act 8's invasion (#2287). |

## #533 call 3: the four Reaches

**Rework, all of it**: the themes (motion, heat, current, light, and perhaps the number four), the signature verbs, the
size of each Reach (biomes, ~8 mobs, citadel, mid-boss, boss, exotic, resident, fish and accessory each is too much),
and the names and feel (Gearward, Kiln, Stormwire, Prism). No Reach is built before the redraft is approved (#2286).
The Act 10 signature (the Starlit Lens, #2284) names Prismium and Pyrrhium, so it follows the redraft.

**Defaults taken, 2026-12-11:** the redraft's recommended answers (1a to 10a on #2286) stand until Ian vetoes one; the build spec is [acts/act-10-reaches.md](acts/act-10-reaches.md) § The build spec and the calls are in DESIGN-CALLS.md § "Act 10's Reaches: the redraft's defaults".

## #533 call 4: struck as too extra

- **Sky events**, except the Eclipse: no Storm nights (Act 5), no new sky-condition rosters. *Default:* Smog Night,
  already built (`exile_legends/legends/invasions/smog_night.json`, MineTorio's biters after the Wither), stays: it is
  Act 7's invasion under call 1 and the biters are the kept base-defence threat. Ian can strike it.
- **Hangar musters** (opening an Act 9 hangar sends its crew to raid a town).
- **Residents' fish asks**.
- **Citadel shields** (a Reach citadel's shield waiting on its mid-boss and mob kills).

## The eldritch end (2026-12-05, Ian's cards)

Ian: "i in particular want the end to have a much more draematic aesthetic that is almost eldritch in nature - alien,
bizzare, rifts erupting everywhere, etc." Direction page: [eldritch-end.md](eldritch-end.md).

1. **Which end: both, escalating.** Strange in the End at Act 8, leaking into the overworld at Act 9, everywhere at
   Act 10. The End restyle is #2380.
2. **The Starwake turns alien** (recommended). Same spread code and the same win over the Dissonance; its matter is
   the first from outside. #2288 rewritten.
3. **Rifts open anywhere; wards hold them off** (recommended). Towns and bases too. The ward is the Act 9 Magnum ward
   torch, which also keeps rifts out of its radius (default: no new block). The rift is #2377.
4. **Reaches are entered through rifts, held open by a rift stabilizer multiblock** (Other: "Through the rifts, but
   they need a rift stabilizer multiblock I think"). Input to #2286; the stabilizer is #2378.
5. **The world itself changes in Act 10: all four** (multi-select). The sky breaks, scars stay, gravity and shape go
   wrong near rifts, and sound goes wrong. #2379 (scars are part of #2377). This is a look, not a new sky-event
   roster, so call 4's strike on sky events stands.

## Calls of 2026-12-06

- **Sculk muffling (#1079): cut** (Ian, by card: "Cut it; do the Delver"). The ear-cups go with it. Act 6's survive cell is
  the Otherside's own hazards as Deeper and Darker ships them (sculk jaws, gloomy geysers, tendrils); Sculk Muffler
  stays out of the pack.
- **The Delver (#1074)** is built on the Mechanist's pattern: bound in the first Ancient City a player enters (once
  per world), freed by talking to him after the Warden falls (`boss/warden`), arrives on `rescued/delver`. "Maps the
  echo caverns" became the Chart verb (an explorer map to the nearest uncharted Ancient City, 400 copper, once a day);
  "repairs sculk gadgets" became sculk wares, since nothing in the pack wears sculk gadgets out.

- **Starsteel (#934), default applied.** Steel cast over a Nether Star: 720 mB of molten steel poured on a star in a
  casting basin, the star used up, eight ingots (one Wither, a set of gear). Its trait is **Resonant**, the gear end of
  the Resonance chain: a fully charged hit draws 10 mana from the bar and strikes again for half its damage as magic,
  which armour does not stop; a part-empty bar gives that part of the echo. Manasteel pays wear from mana and
  terrasteel throws a beam, so the three stay apart. Parts: head, handle, binding, limb, grip (no armour: a melee
  verb). Forged at 1500 C and quenched like steel. The ingot sprite is a recolour placeholder until a ChatGPT draft is
  fitted (docs/sprite-style.md). Numbers are tuned in play.
- **The ruby rod and sapphire glass (#1516), partially wired 2026-12-10.** The rod sits in the Enderic Laser's recipe between its
  silver mirrors, and sapphire glass takes the place of plain glass in `#oritech:laser_passthrough`, so a beam cuts
  ordinary glass and only a sapphire window lets it into a sealed room. This changes laser-power call 5 ("glass lets
  it through"); overturn it if plain glass should stay. Until the lapidary wheel (#683) exists, Create's saw cuts the
  rod from a red corundum crystal; sapphire glass is four blue corundum crystals on the superheated press. The requested flame-fusion furnace, Act 8 synthetic ruby gate, lapidary recipe and beam GameTest remain open.

## One place per act (#2289): default calls

Ian kept "one place per ring"; these picks are defaults (2026-12-10) for him to overturn. The table is in
[docs/biomes.md](../biomes.md#one-place-per-act-acts-5-to-9-2289).

- **Each act's place is the one that holds that act's new things**, not the one that opens first: a ring opens all its
  places at its first act. So Stonewood Barrens, built and full of Act 7 finds, is Act 9's place (the Sapper
  Leviathan's Stall lies under it), and the Obsidian Flows take Act 7 (the Collapsed Kingdom, the tar pits).
- **Act 5 is Smokewater Hollows**, not Tusk Steppe: both open at 5 with Act 5 gems; the Hollows' warm pools are the
  more distinct verb, and the steppe keeps its Act 9 shaft. Two places at Act 5 stay, since cutting one would leave a hole.
- **Act 6 is the Outwash Plain** (#1663), the trough's new content: its gravel bars carry worn pebbles of the Hardlands
  mountains' Act 6 gems (alexandrite, imperial topaz, kunzite), a second road to them (README rule 13), beside its rock
  flour. Built with #1663.
- **Act 8 is Titan's Rest** (#1663): black opal moves from "Outlands deep caves" to the giants' opalised bones there, as
  black opal grows in opalised fossils in the world (Lightning Ridge), and as the Barrens' opal comes from petrified wood.
- **The Pilot, Act 9's resident, is found in the Stall** under Stonewood Barrens, since the resident pattern finds each
  act's resident in its place.
