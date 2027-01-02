# The progression ledger

Every item, block, mob, structure, recipe family and mechanic of every mod in the pack has one row here: the act it
belongs to, what gates it, and what we changed so it fits the one progression (Ian, 29 Nov 2026: "Go through ALL the
content in all the mods ... reconfigure everything to work into our cohesive progression plan"). The ledger is the
source of truth; `tools/progression/build.py` turns it into the data the game reads.

- `ledger/<family>.csv`: the rows, one file per mod family (below).
- [Pack Materials and Progression](pack-materials.md) traces supply choices, the grid audit and checks for early or missing ingredients.
- `cuts.md`: every cut and merge, one line each, with what replaces it (generated).
- `signatures.md`: each act's signature technological challenge and the kind of problem it poses (generated; see § Acts).
- `DESIGN-CALLS.md`: the calls that need Ian, each with the default we applied (collected from the families); long topics have their own `design-calls-*.md`. The 1 Dec tightening pass's defaults are in [design-calls-tightening-1201.md](design-calls-tightening-1201.md), and its plan and scoreboard in [TIGHTENING.md](TIGHTENING.md).
- `families/<family>.md`: each family's notes: what was checked, what the data pack and configs change, open issues.
- `map/`: the progression map, one page showing acts, bosses, classes, magic, materials, the matrix's subsystems and links, the weave and a ledger search. `python3 tools/progression/progression_map.py` regenerates its data from the files here (`--check` fails when stale; `build.py --write` writes it too and `build.py --check` fails when it is stale, as CI runs, #1294); serve the folder (`progression-map` in `.claude/launch.json`) to view it. Published: https://claude.ai/artifact/PmKgtEUTLQWFDaAyuYXzqU
- `ladder/<pillar>.json`: the tier ladder, one cell per pillar and act (0 to 10): the new verb, the materials that do it (each for its role), the gate and the subsystems that deliver it, with a status (built, wired, designed). `tools/progression/check_ladder.py` fails on an empty cell or a live material with no job, and writes `ladder.md`. Schema in `ladder/README.md`.
- `terraria/`: the Terraria audit (2026-11-30, #1183): every boss, biome, event, item family, NPC and mechanic of Terraria and its biggest mods, sorted by the verb it gives against what the pack already has, how the arc lines up with our acts, the narrative fit, and the build list with its issues.
- `gems.json`: the gem roster (Ian, 2026-12-01: every socket gem is a mineral; the system is [docs/gemstones.md](../gemstones.md)): each gem's home, act, rough, cut and its one verb. `tools/progression/check_gems.py` checks it (one verb per gem, every Apotheosis gem mapped) and writes `gems.md`; CI runs it with `--check`.
- `combat-classes.md`: the four combat archetypes (Melee, Ranged, Magic, Summoning) and what each gets at every act; `magic-by-act.md` is magic's side of it.
- `superskills.md`: the twelve superskills over all 149 skills, their groups and perks; every new skill joins one.
- `skills-30.md`: the 30-skill core layout that replaces the 21 skills below; the table under "Skills (21)" is stale until #547. The 30 are not a cap: more skills, uneven areas and odd-shaped constellations are fine (DESIGN-CALLS.md § skills: asymmetry is fine).

The design source is the design document (https://claude.ai/artifact/JQE1ytuzYsVpaN5YUYSwCm), copied in
`tools/encyclopedia/src/*.md`. Where they disagree with later decisions, the decisions in `HANDOFF.md` and the list under
"Decisions since the doc copy" below win.

## Columns

| Column | Required | Meaning |
| --- | --- | --- |
| `mod` | yes | Mod id (namespace), e.g. `create` |
| `item` | yes | Full id (`create:brass_ingot`), a glob (`chipped:*_planks`), a tag (`#c:ingots/tin`), `mob:<id>`, `structure:<id>`, `loot:<id>`, `recipe:<id or glob>` or `mechanic:<name>` |
| `name` | no | English name |
| `kind` | no | item, block, mob, boss, structure, loot, recipe, mechanic, fluid, dimension, config |
| `act` | yes | 0 to 10 (the act it first becomes reachable), or `-` for a row that is cut |
| `gate` | yes | What the player needs, e.g. `Forge, brass from Act 1` |
| `station` | no | Where it is made (`create:mechanical_press`, `exile:forge`, `exile:workbench`...); see Stations |
| `skill` | no | The relevant trade or skill. Use the current IDs in `exile/skills` |
| `level` | no | For production this is a practice rating. It never determines eligibility |
| `change` | yes | One of the change words below |
| `mechanism` | no | How the change is made: `datapack`, `config`, `core-hook`, `fork`, `none` |
| `replaced_by` | for cut/merge | What does the job instead (an id or a system) |
| `notes` | no | Anything else, short |
| `slot` | bosses.csv only | A boss's drop manifest, on its `mob:` row: `trophy=…; painting=…; disc=…; dye=…; material=…; artefact=…`, each an item id or `todo #N` (the issue that makes it); only `artefact` may be `none`. Every boss planned in `docs/bosses/` has one; `tools/textures/boss_checks.py --drops` checks the ids, the dye against `dyes.json`, the Artefact against `artefacts.json` and the loot table against the material and trophy (#2518) |

One row can cover many ids with a glob. Use globs for big decorative sets (Chipped, Create Deco, Macaw's), and
single rows wherever an item has its own place on the ladder.

## Change words

- `keep`: fits as is (its act and gate are recorded).
- `gate`: unchanged, but its recipe now needs an Act material, a physical station or a discovery.
- `recipe`: recipe rewritten to pack materials (tags, never another mod's specific item) and pack units.
- `retag`: tags added or fixed so it works with its siblings (fuel, compost, food, ore, tool tags...).
- `config`: changed by the mod's own config.
- `loot`: loot table changed (act-appropriate drops, cut items removed).
- `worldgen`: where or whether it generates changed.
- `merge`: the item stays for compatibility but is unified into another (Almost Unified or a recipe that converts it);
  hidden from the Catalogue.
- `hide`: still exists (needed by another mod or a structure) but is not offered: recipe removed, hidden from the Catalogue.
- `cut`: removed from play: recipes and loot removed, hidden from the Catalogue; `replaced_by` says what does the job.
- `hook`: needs Exile Core (or another of our mods) to do it; the row names the issue.

## Acts

An act ends on its boss (Ian, 2026-11-30): the kill is the act tab's last required node, and the boss's drop opens
the next act, so "Opens with" is the previous act's boss drop. Each boss's summoner takes its own act's materials.

| Act | Name | Age | Opens with | Materials | Practice Rating |
| --- | --- | --- | --- | --- | --- |
| 0 | Landfall | Copper Age | start | stone, flint, wood, copper, clay, andesite alloy | 1 |
| 1 | The Tolling Ring | Brass Age | The wheel turns (Act 0's capstone: the first water wheel and millstone) | iron, zinc, tin, Starglass, brass, cast iron, bellbronze (drop) | 5 |
| 2 | Splinter Matriarch | Silver Age | Bellbronze and the Tuned Core (the Tolling Ring's drop) | Shardglass, lead, silver, rose gold, electrum | 10 |
| 3 | Mossback Engine | Electric Age | the Splinter Core (the Splinter Matriarch's drop) | Verdigris, bronze, Resonium (refined), amethyst bronze | 15 |
| 4 | Foundry Keeper | Steel Age | the Gearwork Heart (the Mossback Engine's drop) | Nether metals, steel, Scorchsteel, obsidian, blaze heat | 22 |
| 5 | Overworld bosses | Alloy Age | Scorchsteel and the Keeper's Crucible (the Foundry Keeper's drop) | cobalt, Nether alloys, netherite, manyullyn, hepatizon | 30 |
| 6 | The Warden | Echo Age | Cinderite and the Orrery Gimbal (the Slag Regent's and the Gale Orrery's drops) | echo-bearing ores | 38 |
| 7 | The Wither | Silicon Age | the Heart of the Deep (the Warden's drop) | Nether Star alloys, starsteel, nickel, certus, fluix, silicon, plastic; first infinite sources | 46 |
| 8 | The Ender Dragon (Hardmode) | Void Age | the Nether Star (the Wither's drop) | End and asteroid ores, platinum | 55 |
| 9 | Second wave, then the Selenarch | Orbital Age | the Dragon's fall: its breath, and the Seal Shard that starts the Second Starfall | space metals, prometheum | 65 |
| 10 | The final act: the four Reaches and the Dark Realm | Starfire Age | the Lodestar (the Selenarch's drop, Act 9's own boss on the Moon; the three war engines' cores build the Stellar Cannon's frame, Ian 2026-12-05, [ages](../bosses/ages.md)) | Tensium, Pyrrhium, Fulgurium, Prismium; Nullium | 75 |

**Each act has a signature technological challenge** (Ian, 2026-12-05: "Each act should have a signature technological
challenge", and "Each act in the pacing should require a new type of challenge as well, not just 'get more
resources'"). One required node of each act tab is the act's signature, framed as a challenge, and each asks a kind of
problem no earlier act asked: siting (0), combining (1), balancing (2), transmission (3), routing (4), coordination
(5), prospecting (6), purity (7), recursion (8), life support (9), synthesis (10). [signatures.md](signatures.md) lists
them (generated by `tools/advancements/signatures.py`, checked by `gen.py`); the calls behind them are in
[design-calls-signatures.md](design-calls-signatures.md). A new act-defining machine is placed so its keystones open in
its signature's act (or from the previous boss's drop), never earlier.

**Each age has a new process and a core material** (Ian, 2026-12-05). The core material is a role-table row new in
that act, with the one verb no other material has; the process is a way of working matter no earlier age had, never a
stronger machine for an old one: copper and casting (0), brass and alloying (1), silver and cupellation (2), bronze and
electrolysis (3), steel and heat treatment (4), cobalt and melt alloying (5), echo shard and prospecting (6), silicon
and printing (7), platinum and collision (8), tungsten and sintering (9), Pyrrhium and fuel-free firing (10). From the
Echo Age on, the station that brings the process is a multiblock, larger as the ages rise (Ian, 2026-12-05,
GTNH the model). [ages.md](ages.md) lists them (generated by `tools/progression/ages.py` from `ages.json`, checked by `check_ladder.py`);
the calls are in [design-calls-ages.md](design-calls-ages.md).

Power is a ladder of three grids: Create rotation from Act 0, electricity (Crafts and Additions, the energy wires) from
Act 3, and laser power from Act 7 (the Enderic Laser's beams, bent by mirrors, feeding laser-only machines; a lossy
receiver turns a beam back into FE at Act 8). See [design-calls-laser-power.md](design-calls-laser-power.md). A line built on one grid is upgraded in place, not rebuilt: re-power it, re-feed one part or replace one machine ([design-calls-power-tiers.md](design-calls-power-tiers.md)). Storage: stockpiles (0), bigger stockpiles (1), storehouses and Create vaults and Storage
Drawers (3), Create logistics (4-5), AE2 (7, blocks in Resonium cells), quantum and dimensional (9). Heat: Fire (0),
Hot (1, coke), Blazing (4, a blaze; Source in a sorcerer burner from 7), Starfire (10). Nothing infinite before Act 7 (the Create cobblestone generator and
Liquid Resonance are allowed, rule 5). The full material table, with acts, is `tools/encyclopedia/src/materials.md`
(newer copy: `/mnt/project-files/art/design/materials.md`).

## Skills (21) and stations

Settle: Mining, Logging, Farming, Fishing, Construction, Exploration, Agility. Make: Smithing, Engineering, Cooking,
Alchemy, Arcana, Tailoring, Trade. Fight: Blades, Blunt, Polearms, Archery, Defense, Channeling, Summoning.
(Ids are the file names in `mods/exile-core/src/main/resources/data/exile_core/exile/skills/`.)

Stations (Exile Core, #20; not all built yet, so the ledger records them for Core to enforce): `exile:workbench`
(Construction), `exile:carpentry_bench` (Construction), `exile:masonry_table` (Construction), `exile:loom`
(Tailoring: the sewing table, `exile_core:sewing_table`, which owns these rows through `#exile_core:sewn`, #1809), `exile:kitchen` (Cooking: Farmer's Delight stations and the Cook's Table), `exile:forge` (Smithing: forge,
anvil and the Tinkers stations), `exile:engineering_bench` (Engineering), `exile:arcana_bench` (Arcana),
`exile:alchemy_bench` (Alchemy, with the cauldron), `exile:survey_desk` (Exploration). A machine that is already a
physical station (a Create press, a Tinkers smeltery) is its own station: use its block id.

## Production and Practice

A new character who knows how to make something can make it. The same rule covers a machine's first
fitting, formation, upgrades, repair, operation and credit for the result. It follows the work from a
recipe search and preview through the server check to delivery, whether the operator is a player, an
assigned worker or a powered machine. A visitor can use a finished bench. A builder can fit the next
cell as soon as the bench supports it and they can pay in gem beads. Both inventories and the ME
Crafting Terminal accept 3×3 hand patterns from the start. Joinery and Fine Work save time in the
inventory. The stump makes instant batches and specialist stations keep their own recipes.

- **Show the obstacle.** A missing tool, a cold hearth, the wrong fluid, an unlearned pattern, a locked
  school, an absent drive or a gap in the frame is something a player can fix. Keep the genuine world,
  research and ownership requirements. Avoid introducing a level check on the only way to learn a pattern.
- **Let the player's hands matter.** Low Archery can demand steadier aim. A new gem cutter can follow
  the same chalk line as an expert. Practice gives leeway at the edge. Grinding into the heart still
  shatters the gem. Keep faults tied to observable actions and conditions. A hidden level roll must
  never eat an otherwise successful craft.
- **Reward practice.** Use XP, speed, precision, yield, material savings, information or quality.
  Preserve the stated result and quantity. Do not make a minimum grade an indirect skill requirement
  for a later step. A perk can provide a shortcut while the ordinary route remains available.
- **Author once.** Put real prerequisites in `gate`. Production `skill` and `level` describe training.
  A `recipe_skills` match sets the XP source and can scale a bonus. Omit `hard`. For workshop batches
  `ring` scales time savings. For shaped recipes it describes the physical footprint. List actual
  tools, costs, space and conditions in the Ledger and guides. Keep level goals in optional mastery
  challenges separate from progression through machines.
- **Check the hands first.** In the Alt + Use menu, register paid recipes and their controls with
  `PerkAction.recipe`. Reserve `add` for personal abilities. Validate the materials, tools, ownership
  and target on offer and again on selection. The finished item carries its fittings when passed to
  another player. For handwork, crouching for a second before opening the menu saves the same effort
  as practice. Preserve the stance at the moment of the offer, since opening the menu can release it.
- **Check both sides.** Try the largest valid recipe with a new and a trained character, then after a
  reset, on the same station. Remove a real prerequisite and verify refusal without spending stock.
  Test formation and operation separately. Award progress for the actual act of building or producing.

## Rules every family follows

- **Money is four gem beads** (Ian, 2026-12-01: "four currency tiers, each represented by gems rather than metal
  coins (thinking like Stormlight archive)"; #1523). A garnet, topaz, sapphire or diamond sealed in a glass bead:
  `exile_commons:garnet_bead` (1), `topaz_bead` (100 garnets), `sapphire_bead` (100 topaz) and `diamond_bead` (100
  sapphires). They took the copper, silver and gold coins' and the diamond chip's places at the same worths, and
  registry aliases turn old saves' coins into them. A pile of beads set on a block glows softly. The code and data keep
  the old words: money is "coins" (`Coins`, `CoinItem`, `exile_commons:coins`, `#exile_core:coins/<gem>`), and amounts
  are counted in the smallest bead under the name `copper`. Money beads are not the gem roster's minerals: a mined or
  cut garnet is a gem for sockets and jewels, never money (the rule below), as copper ore never was a coin.
- **Coins are one money, not an act's tier** (Ian, 2026-12-01: "coins should not be directly tied to the act"; #1500).
  The four beads are four sizes of one amount (100 of one make the next; the purse holds it in garnets). No bead
  belongs to an act, opens anything or prices anything as "the act's bead": a payment is a worth, and the beads it
  comes in fall out of how much it is. A find (a chest, a pot, a dig, a gift) names money by worth with
  `exile_commons:coins` (a value in garnets, paid as the fewest beads; `tools/progression/coin_worth.py` converts a
  bead item entry, and regeneration runs it), and fees name one bead for every act. **Every hostile mob drops beads**
  (Ian, 2026-12-14: "every mob should have a bead reward like terraria's coin rewards"; #3487): one hook in Exile
  Commons (`CoinDrops`) pays every hostile mob a player kills, ours and other mods' alike, from one table
  (`exile/bead_drops/drops.json`, rules `BeadDrops`): a common mob's worth at its level's act (12 garnets at Act 0
  up to 2,500 at Act 10), times its role, times an elite's share, strayed by a third, dropped as the fewest beads.
  So no mob's loot table carries money, and a farm mints none (a death no player dealt, or a machine's fake player,
  pays nothing). A boss fight's own reward names its beads (Ian, 2026-12-13: "beads are correct", then "Yep, we
  ditched coins. We're on beads"; there are no gold or platinum coin sizes, #3485): every boss table, ours and other
  mods' in the datapack, and the hunt's five monsters, pays a count of one bead (the Warden 10 to 16 diamond beads,
  the Ooze Regent 30 to 40 garnet beads), never a worth; those creatures are `#exile_commons:pays_own_beads` and
  the hook skips them. `coin_worth.py --check` fails a mob table that pays by worth or holds money it has no right
  to, and a ledger boss missing from the tag. How much a source pays may still grow
  with its danger (a deeper ring's chest, a later boss), never which bead it pays. An emerald in loot pays 100
  garnets (a topaz bead) at every act, what a merchant pays for one.
- **Coins can't be made** (Ian, 2026-11-29). No recipe, press, cast, mint, setting or trade turns materials (mined or cut gems and glass included) into money beads, and none breaks them back. Money enters the world only from loot, mob drops, townsfolk trade and bounties, and leaves through fees and prices. Any coin route found in a mod is cut, our own included: the Coin Die and forged coins went too (Ian, 2026-12-01, #1359). **One exception, Ian's (2026-12-11, #2928):** a kill made with a gilt-oil-coated weapon drops extra coin; nothing else mints.
1. **One mod, unless it's a new road.** Redundancy that adds no verb is cut: a second recipe or system that does the
   same job the same kind of way (two crushers, two mods' copper wire), a stat-only copy, a mod repeating another's
   verb. A second machine may run the same recipe faster. Record every cut in the ledger with `replaced_by`. Check
   `tools/encyclopedia/src/design.md` "Redundancy audit" and "Audit, 2026-11-28". **The many-roads principle is the
   exception** (below; Ian, 2026-11-30: "Let 13 override 1", then "a principle, not a rule"): a second way that feels
   distinct, from a different lens with its own verb (a farm, a brew, a ritual, trade or salvage beside a machine), is a
   road, not a duplicate, and stays, even when it makes the same output at the same act. Cuts made before the ruling
   are reviewed under #1137.
2. **Verbs, not numbers.** A later tier must bring a new verb, trait or place. Pure stat-tier items (a +1 tier of the
   same machine with bigger numbers only) are cut or merged, or the ledger records the verb that justifies them.
   Numbers still rise with the tiers (Ian, 2026-12-06: "content and progression [should] span and increase over
   tiers, much like Terraria's"): each act's gear brings its verb *and* reaches its act's row of the target road in
   [balance/yardstick.md](balance/yardstick.md). The rule cuts a tier that is only numbers, not numbers that rise.
   The same rule governs mob families (#3374): a family's later-act forms gain a new behaviour verb (climb, leap,
   snare, guard), never only higher health or damage, and their colour, silhouette or kit is the tell
   ([balance/roster.json](balance/roster.json)).
   A [multiblock that scales with its size](#multiblock-size) can offer several builds within one tier.
3. **Logical completion and congruency.** A variant exists across every family it belongs to; siblings share tags,
   fuel, compost, food, ore and tool behaviour (`data/exile_core/exile/congruency/pack.json`). Fix gaps with tags.
   When a variant takes the place of a common source, follow its actual drop to the same everyday jobs. Check the
   hand recipe, powered recipe and Ledger step together. Keep the original source, local specialities and progression
   gates. See [Regional Supplies](variant-supplies.md) for examples and the pack checks.
4. **Skeuomorphic first.** In-world surfaces over menus; menus only with a reason (AE2, Tinkers, Apotheosis, Chipped
   benches, inventory). Guide books and quest books are hidden (the Ledger replaces them). Nobody spawns with
   a guide: the Wake Hall's library keeps four copies of each on its shelves (Ian, 2026-12-01).
5. **Finite early.** No infinite resource before Act 7 except Create's cobblestone generator and Liquid Resonance
   (liquid XP). Infinite fluids, ore generators, mob farms in a box, item duplicators and free power all wait for Act 7
   or Hardmode, or are cut. Liquid Resonance is harvested by the Experience Lantern and made from Resonance Berries at
   Act 3 (Ian, 2026-12-05: "this is actually one form of 'infinite' I'm fine with ahead of act 7"; #2387); the exception is
   for the fluid only, so the drops of a kill room still wait for Act 7 ([DESIGN-CALLS](DESIGN-CALLS.md#liquid-resonance-is-harvested-and-made-2026-12-05-ian)).
   Water has one more exception: the Spring House (Act 1), a formed cistern that seeps ground water without end at a
   rate set by the place's humidity (Ian, 2026-12-11: "a passive water generator building like in greg tech (this can
   break the act 7 rule)"; [DESIGN-CALLS](DESIGN-CALLS.md#the-spring-house-endless-water-at-act-1-2026-12-11-ian)).
6. **No vanilla gear.** Tools, weapons and armor are Tinkers with Apotheosis, or **prefabs and legendaries** (Ian,
   2026-11-30): another mod's gear with a verb no free Tinkers build has. A prefab is still a Tinkers item. It has a
   fixed design, its set's gimmick as a trait, fewer modifier slots, and often the source mod's model. It is built
   from parts on the assembly bench (`exile_tinkers/prefab/`, plans in `exile_tinkers/prefab_plans/`). A legendary is
   a prefab found with rolled materials. Both have grade, materials, repair and modifiers like any Tinkers gear. Guns
   are the one exception: they keep their mods' items, carry `gun_build` and are modified at the vise. The contract is
   `DESIGN-CALLS.md` § gear, call 10. Gear with no verb of its own is cut or becomes a Tinkers material, modifier or
   prefab. Each family cuts its own mods' plain gear (recipes and loot) and asks the gear family, in its notes, for any
   Tinkers material, modifier or prefab that should carry the idea on. The gear family owns vanilla's gear, the
   Tinkers material table, the prefab sets and the Apotheosis side. Loot tables you own lose every vanilla tool,
   weapon and armor item.
7. **Pack materials and units.** Recipes use `#c:` tags (Almost Unified picks the one item), never a specific item from
   another mod. One item per element (ChemLib) and per alloy. Energy in J and W, fluids in mB (`#35`); fuels come from
   the one fuel table.
8. **No vanilla XP; emeralds are a gem, never money** (Ian, 2026-11-29). XP costs become Resonance; emerald trades
   become the four money beads (`exile_commons:garnet_bead`, `topaz_bead`, `sapphire_bead`, `diamond_bead`; #1523). The emerald itself
   stays, mined in mountains at Act 2, with three jobs only: the Tinkers emerald modifier and reinforcement, the
   emerald block and its looks, and a gem for the gem systems. No trade, shop, merchant, price or loot coin pool takes
   or gives emeralds; a merchant's emerald offer becomes coins (#640).
9. **Never leave a hole.** Cut only what has a working replacement in the pack today. If the replacement is ours and
   not built yet (stations, wiring, stockpiles, the Ledger), the row is `hook` with `replaced_by` and the issue: the
   thing stays playable until the hook lands, and the ledger says what happens then.
10. **Don't block on balance.** Use sensible defaults, record them, and put real choices in `design-calls`.
11. **Every material has its own role** (Ian, 2026-11-29). Each material brings one signature verb no other material
    has: a Tinkers trait, a machine part only it makes, a reagent role, or a world job (heat, fuel, shielding). This
    holds for every recipe, not only tools: each material is the ingredient for one kind of part (copper for whatever
    carries power, bronze for whatever faces water), and a recipe picks its metal by that role, never as its act's
    gate. If B could replace A everywhere and only the numbers changed, merge one into the other or give it a verb. The role table
    and the open collisions are in [material-roles.md](material-roles.md); a family that adds or cuts a material
    updates it.
12. **Keep production open to skilled play.** A player who brings the right equipment, ingredients and
    knowledge can succeed at level 1. Pace the journey with materials, exploration, discoveries, workshop
    space and the processes that each Act introduces. A complex task can be harder to perform well.
    Practice gives the player more room for error. See [Production and Practice](#production-and-practice).
13. **Automation can increase output, save materials, cut steps or save time.** Apply this across
    the pack. A machine can turn the same stock into more finished goods, process larger batches,
    run faster, replace fittings or combine these benefits. Compare both output per unit of stock
    and output per minute across the whole production chain when the machine becomes usable.
    Keep equivalent materials consistent and preserve their identities. Check decoration, reverse
    crafting and salvage against the most productive route before increasing a yield.
14. **Use the space players earn.** Keep simple crafts compact. For a family's later assemblies, use
    [larger grids](design-calls-big-grids.md#designing-later-assemblies) up to 6×6 to show how familiar
    parts fit together. Give each extra row or column a job, such as making room for a moving arm or a
    second drive. Check the player's Act, station and inlaid cells. Build each new bench on the
    previous tier.

## Principles

Principles steer design; they are aims, not gates. A family weighs them when it settles a piece, and nothing fails a
check for falling short of one.

**Earned comfort.** Keep a local way to meet an immediate need. Ask what a better tool lets someone leave
unattended, bring home, keep fresh or do in fewer trips. Teach a technique once, then use the same part in
different trades. A woven panel can catch fish, screen rainwater and wash ore. When a settlement needs a dozen,
give its builders a reason to run the loom. If a step offers no choice, teaches no useful skill and saves no
later work, fold it into the craft. See [household progression](DESIGN-CALLS.md#household-progression-2026-12-28-3794).

**Many roads, each distinct** (Ian, 2026-11-30: "For each 'problem' - especially at later tiers - you should consider
having multiple orthogonal ways to approach solving that problem for players, and ideally facilitate emergent and
creative gameplay", then "The multiple solutions thing should be a principle, not a rule, and methods should feel
distinct" and "Solutions to problems shouldn't be specific either, but allow creativity in their approach"). A problem is
an obstacle or goal the player faces: a hazard to survive, a place to reach, a boss to beat, a gate to open, a material
to get or a job to get done. Aim for roads from two lenses from Act 4 and three from Act 7: fight, magic, summon,
alchemy, tech, build, move, gear, stealth, husbandry, people, knowledge.

- **Open problems, not prescribed answers.** Design the problem, not its solution. A problem is defined by the
  condition it tests, and anything that meets the condition solves it: the pack never asks for one item, one machine
  or one sequence when a property would do. The roads a designer lists are examples that show the problem is
  answerable from several lenses, not the answers the game expects; a player who finds another way has used the
  problem as intended. Don't add a system's special case to block an unplanned answer: if an answer is too cheap,
  raise its honest cost (time, risk, upkeep) instead.
- **Methods feel distinct.** A road counts when the player does something different on it: a different verb, a
  different place to be, a different risk, rhythm or skill. Two roads that differ only in which item, mod or number is
  involved are one road (and rule 1 cuts the copy). Each road in the register says what the player does (`verb`).
- **Test the condition, not the key.** A hazard, gate or boss lever checks a property (heat, dose, air, vibration, a
  flue open to the air, a quantity of rotation or current delivered) through Exile Core's shared quantities, so any
  system that changes the property answers it, including ones nobody planned.
- **A boss's verb is its lesson; how the group does it is open** (`docs/bosses/BRIEF.md` rules 2 and 5). Its arena
  rule tells cheese (skipping the fight: pillaring out of reach, digging out) from creativity (a pack system used
  inside the arena at its honest cost) and allows the second.
- **Roads differ in cost, not worth.** One may be slower, riskier or dearer; none is a trap, and none makes the others
  pointless.

The register is [problems.json](problems.json), one entry per problem with its test (the condition, which is the
problem) and its known roads (examples, never the full list).
`tools/progression/check_problems.py` checks its form and writes [problems.md](problems.md), which reports problems
short of the aim and roads that may not feel distinct (same lens or same verb); it fails only on a malformed entry.
A family that adds a later-tier hazard, boss, place or gate adds its row.

### Multiblock size

**Require the full structure by default.** Offer multiple sizes when the machine’s effect scales with its
dimensions or a size serves a distinct practical purpose. A smaller footprint or a cheaper bill of materials
alone doesn’t justify a shortcut to the same result.

Compare the builds with the same inputs and upgrades. What changes for the player? A taller silo holds more
grain. A shorter field gantry covers fewer crops but returns to each row sooner. If the only difference is
how little the player can build to earn the same benefit, keep one full plan and teach it in the Ledger,
Ponder and advancements. For repeatable work, prefer [physical modules](../multiblocks.md#modular-expansions)
on a complete frame. Each added section should do visible work and pay its own costs. See [multiblock examples](design-calls-multiblocks.md#choosing-a-size).

## How changes are made (mechanisms)

No KubeJS (ROSTER.md: data packs instead). In order of preference:

- **Data pack** `datapacks/exile-progression/`, pack_format 48. Each mod's files go under `data/<that mod's namespace>/`
  so families never touch the same file.
  - A cut part another mod's recipe asks for: name it in Exile Core's swap table (`data/<ns>/exile/ingredient_swaps/*.json`, `crafting/IngredientSwaps`): at load every ingredient that is only that item takes its replacement (the ledger's `replaced_by`), in every mod's recipes, new ones too. A recipe that copies its ingredient list still needs an override.
  - A job several materials can do (glue, setting a jelly, cordage, wax, feathers, light, fire, brewing fungus, sweetening, writing): an ingredient role (`data/<ns>/exile/ingredient_roles/<role>.json`, `crafting/IngredientRoles`; [design-calls-ingredient-roles.md](design-calls-ingredient-roles.md)). It names the role tag (which holds the original and its alternatives), what it stands for, and the recipes where the item does that job (a list, or `*` minus an `except` list when nearly every use is the job); Core points those slots at the tag, so the same item used for another job elsewhere is left alone. `tools/progression/check_roles.py` (in `regen.sh --check`) fails when a role's recipe pattern goes stale. The tooling plays both tables as Core does (`tools/progression/ingredient_rewrite.py`, applied by `world.load` and `act_audit.py`), so every checker and material act sees the recipes the game plays.
  - Remove a recipe: a recipe rule (`data/exile_core/exile/recipe_rules/`, [docs/recipe-rules.md](../recipe-rules.md)). Generators may still write a `neoforge:false` file at the same path; `tools/progression/recipe_rules.py fold` (regen.sh runs it) moves those into `recipe_rules/progression/<namespace>.json`. A rule beats a data pack file at the same id, so restoring a removed recipe takes a `keep`. Tools that read recipes apply rules with `recipe_rules.load().drop(recipes)`.
  - Replace a recipe: a file at the same path with the new recipe (keep the same type when the station stays).
  - Loot: a file at the same `loot_table/` path. Tags: `data/<ns>/tags/...` with `"replace": false` unless replacing.
  - Missing shared-tag memberships (same-named items, shaped names, parent links, tree parts) are not written by
    hand: `tools/tags/audit_tags.py` generates them into `datapacks/exile-tags/` (regen.sh runs it).
  - Shared `c:` and `minecraft:` tag files are written only by their owners: `#c:` material tags by the
    processing-and-materials family, `minecraft:` tags by the vanilla family. Others ask in their notes.
- **Generated from the ledger** (never by hand): the hidden-from-the-Catalogue tag `c:hidden_from_recipe_viewers`, the
  index, and Exile Core's act and gate table `data/exile_core/exile/progression/<family>.json`. Run
  `python3 tools/progression/build.py --index DIR --write` (it also validates every row; without `--write` it only
  reports what would change).
- **After any family generator runs**: `python3 tools/progression/scrub_gear_loot.py` (rebuilds any cut vanilla gear a
  loot table rolls as its Tinkers replacement, rule 6), then `python3 tools/progression/fixup_datapack.py` (fixes 1.20 loot functions,
  ChemLib fluid ids and tag-as-item ingredients the boot test refuses; idempotent), then
  `python3 datapacks/tools/check_datapacks.py`, `tools/progression/check_merges.py --check` and `check_holes.py`.
  `tools/progression/consolidate.py` lists look-alikes, dead ends and single-use chains per family.
- **Pacing** (`pacing.json`, `tools/progression/pacing.py`): `report` prints the live rows per act and per level and
  marks valleys and crowds; `pacing.json` holds the moves that spread early content later (each with its reason and
  practice ratings), and `apply` (run by `regen.sh` before `build.py`, since family generators may write rows back) moves
  the ledger rows and matrix subsystems and writes the ratings to `exile_core/exile/recipe_skills/pacing/`. `check`
  fails when apply would change anything. Move content by adding a move, never by editing a generated row's act. An
  `audit` move sends rows to their material act (`tools/progression/act_audit.py`: the ledger placed them before their
  own ingredients); `recipe_edits` swap a move's recipe ingredients as data-pack overrides (tier I implants).
- **Food, flora and fauna** (#58): `python3 tools/progression/check_foods.py` checks every food-table row
  (`exile_core/exile/foods/`) has calories, the four nutrients, a tier and a group with a shelf life, and every kitchen
  dish has a row, and that every complex dish's recipe takes an intermediate (#3031): intermediates are flagged
  `"intermediate": true` on their food rows, or listed in `tools/progression/kitchen_intermediates.json` when they are
  no food (flour, dough, pie crust, sugar); its `exempt` is the ratchet of recipes that had none on 2026-12-09.
  `--index DIR --species` checks that each flora species (`exile/taxonomy/flora/`, the flora table:
  item to species) feeds at least two systems (meals, kitchen, alchemy, soil, fuel, crafting).
- **The industry weave** (`weave.json`): the hand-offs between the tech mods (Create, Crafts & Additions, TFMG, Diesel,
  Oritech, AE2, CelesTech, Cosmonautics), each tier's signature parts going into the next tier's. A recipe change to a
  machine in those mods must keep every hand-off: run `python3 tools/progression/check_weave.py --index DIR`, which
  writes `weave.md` (hand-offs, who takes parts from whom, islands) and fails on a broken one.
- **Unloading** (#1105, `tools/progression/unload.py`; regen.sh runs it): content outside progression still costs heap
  and disk while it loads (#1047), so it leaves the load. A jar whose every id is cut or merged, with no live mechanic or
  recipe row for its mod and no kept mod requiring it, is dropped (`packwiz remove`, ROSTER's "Not added on purpose");
  `unload.py --check` lists any still in `pack/mods`. Every Compat copies wood blocks onto every modded wood, so an
  entry set whose vanilla-wood originals are cut (or hidden for a named `replaced_by`) and a wood type whose planks are
  cut, merged or hidden for a replacement go in the generated section of `pack/config/everycomp-hazardous.toml`. A
  `hide` with no `replaced_by` (a world-only block, a creative block, an intermediate) keeps loading.
- **Config** `pack/config/<file>` for common, client and server configs alike. NeoForge 21.1 reads server configs from `config/` (a world's `serverconfig/` only overrides them), and `defaultconfigs/` only seeds a file that does not exist yet, so a pack value there never reaches an instance that already ran.
  Write only the keys the pack changes, with a comment saying why; NeoForge fills in the rest.
- **Exile Core data** (per-mod files only): `exile/skill_xp/<mod>.json`, `exile/recipe_skills/<mod>.json`, `exile/furniture/<mod>.json`,
  `exile/machine_xp/<mod>.json` (see `docs/wiring.md`), `exile/perk_uses/<mod>.json` (an item use that needs a perk:
  `{ "horseman:copper_horn": { "perk": "farming.training", "on": "entity", "sneaking": true } }`, Core `skills/PerkUses`). Crafting recipes are assigned to stations in
  `exile/stations/<station>.json` (by recipe, output tag or mod; see `mods/exile-core/README.md`, Crafting at Act 0).
  Key tech items take big grids (#700): `exile_core:shaped` patterns up to 6x6, specified per mod in
  `tools/progression/big_recipes/` and written by `tools/progression/big_recipes.py`. The ring (the larger of a recipe's
  width and height) picks the station: ring 4 the workbench, ring 5 the engineering bench, ring 6 the grand assembly
  table. Acts 2-4 use ring 4, Acts 5-7 ring 5, Act 8+ ring 6. Each also loads as Create mechanical crafting. The calls behind
  it: [design-calls-big-grids.md](design-calls-big-grids.md).
- **Hooks and forks**: anything data can't do becomes a `hook` row and an item in the family notes for an issue.

## Optional pack drops and tags

For [#3638](https://github.com/cybersicilian/exilecraft/issues/3638), run
`python3 -B tools/progression/optional_loot.py PATH_TO_STAGED_MODS --check` after changing pins.
Omit `--check` to regenerate after reviewing the changed entries. A missing optional item skips its whole
self-drop table before registry decoding. Enabled items retain the original pools. Decocraft’s two basket
states drop the visible basket. The two Dynamic Trees soul leaf pile overrides specify eight layers
for a full pile harvested with shears or Silk Touch. Core's LeafPileLootMixin prevents Immersive Weathering from replacing just these
tables with dynamic drops for leaves without items. Verify layers 1, 7 and 8 with shears after a pin change. Gem and garlic replacements live in `tools/progression/loot_heirs.json`.

The progression pack filters only `minecraft:tags/item/rabbit_food.json` because Pam’s malformed IDs fail
before tag merging. Its replacement includes vanilla, Farmer’s Delight, Ube’s Delight, Pam’s crops and trees.
Review this union whenever a lower-priority pack adds rabbit foods. Check both Burnt mods when refreshing
`burnt_leaves_stick`. The Dynamic Trees branches vary by installed wood families.

## Content index

`tools/progression/index_pack.sh OUT_DIR [PACK_RUN]` builds the whole pack's index from what `pack/tools/boot-test.sh`
installed in `pack-run/` (every client and server jar, Minecraft, NeoForge, the Tide fork and our own mods' resource
roots), warning about any `pack/mods` jar that isn't installed. `tools/progression/regen.sh [--check]` indexes into
`pack-run/content-index` and regenerates (or checks) every generated progression file from it. Each
`OUT_DIR/<jar>.json` lists that jar's mods, items, blocks, en_us names (`lang`), recipes (full JSON), loot tables (full
JSON), tags, worldgen and nested jars (`jarjar`); Minecraft's own is `1.21.1.json`. Pass the folder to the tools as
`--index DIR`; the others read `$CONTENT_INDEX`, else `pack-run/content-index` (`tools/progression/repo_paths.py`). The installed default configs are in
`pack-run/server/config/`.

## Decisions since the doc copy

- Chipped is the decor-variant mod (Rechiseled is out); Chisels and Bits for micro-blocks only; Chipped bench screens
  are an allowed menu (#91).
- Sophisticated Backpacks is in, worn in a Curios slot, the act-gated inventory-growth path (replaces pack frames);
  smelting upgrades use the fuel table, feeding upgrades pick varied meals, crafting upgrade 2x2 then 4x4, void and
  compacting kept (#95, #96).
- Storage Drawers is in as a stockpile, gated by Resonium (Act 3); compacting, conversion and void upgrades stay;
  creative and vending upgrades cut (#76). AE2 cells may hold blocks from Act 7.
- Create Cobblestone stays (the one early infinite). Create: Power Loader only with access limited (#72). Contraption
  Terminals and Tom's Simple Storage are cut: a contraption's chests and vaults count as nearby storage instead (#73).
- Ars Nouveau is removed (Iron's Spells is the one magic system). Every Compat completes wood sets (#88).
- RightClickHarvest in, Quark's Simple Harvest off, harvesting pays Farming XP and respects soil, for every crop (#101).
- The world is laid out in act rings around the Foundry (world generation, #106, PR #105).
- Apotheosis enchanting module is off; Apothic Enchanting goes through the Tinkers bridge; potion charms and the
  spawner module are cut; Mending leaves the pool.
- Farmer's Delight: Comfort and Nourishment cut by config. Supplementaries: sacks, safes, cannon, slingshot, globe and
  redstone blocks cut.
- Eleven acts, not twelve (Ian, 29 Nov 2026): the four Reaches and the Dark Realm are one final act, Act 10 (level band
  85-100). Act 11 is gone; its rows (the Fishing 99 legendaries, Nullium) are Act 10. The Hollow Star still ends it.

## Families

[Making, Buying and Manufacturing](manufacturing.md) cross-references the fourteen workshop families
and Construction and Joinery by product. It covers hand and powered recipes, merchants, economic
consumers, provider exceptions, the offline pack check and the combined-build acceptance steps.

| Family | Mods (namespaces) |
| --- | --- |
| `create-core` | create, create_connected, gnkinetics, petrolsparts, petrolpark, createcasing, create_mixed_casing, create_power_loader, create_mobile_packages, frogport_overhaul, create_pattern_schematics, createschematicchecker, smart_bounds, create_things_and_misc, create_dragons_plus, createcobblestone, mechanicals, struts, numismatics |
| `create-power` | createaddition, createdieselgenerators, light_bulb_addon_create_crafts_and__addions, createbiomass, createhorsepower |
| `immersive-engineering` | immersiveengineering; Acts 3 to 6: overhead wire, coke oven, blast furnace (the one steel), core samples and the excavator; the rest cut (DESIGN-CALLS § Immersive Engineering, #329) |
| `materials` | chemlib, tfmg, alloyed, create_mechanical_extruder, better_material, createoreexcavation, almostunified, molten_metals; owns every `#c:` material tag |
| `vehicles` | aeronautics, sable, aero_player_tilt, aero_cam_sync, createtranscontinental (cut), simulated, offroad, ballastmod, paraglider, create_jetpack, railways, create_train_parts, bellsandwhistles, create_bb, railwaysuntold, createrailwaysnavigator, pantographsandwires, createbigcannons, creategbd, astikorcartsredux, horseman, createpropulsion, create_hypertube, aeroworks, via_romana, create_submarine, create_abyss, create_high_seas |
| `food` | farmersdelight, garnished, create_confectionery, createcafe, rightclickharvest, expandeddelight, kaleidoscope_cookery, culturaldelights, accdelight, amcdelight, oceansdelight, trailandtales_delight, twilightdelight, displaydelight, rusticdelight, goetydelight, fruitsdelight, crabbersdelight, farmers_spell, minersdelight, delightfulcreators, ubesdelight, seeddelight, barbequesdelight, incubation, vinery; Trail&Tales cooks the 1.20 finds at Act 1, Twilight Delight the Twilight Forest's larder from Act 4 (#1296) |
| `brewing` | brewinandchewin; the keg ferments every drink and cheese (Act 1), Vinery's barrel makes and ages wine only, vineyards by biome (`docs/guns-and-brewing.md`, #572) |
| `nature` | dynamictrees, dynamictreesplus, dtquark, dtterralith, complicated_bees, sereneseasons, mysticalagriculture, cucumber, weather2, coroutil, autumnity, blueprint, butterflies, mysticalagradditions, enhancedcelestials2core, enhancedcelestials2defaultlunarevents |

| `weathering` | immersive_weathering; moss, cracks and rust carried to every fitting block family in the pack (`families/weathering.md`) |
| `storage` | ae2, ae2wtlib, megacells, extendedae, schematicenergistics, storagedrawers, sophisticatedbackpacks, sophisticatedcore, curios, polymorph, trashslot, merequester |
| `gear` | tconstruct, mantle, apotheosis, apothic_enchanting, apothic_attributes, apothic_spawners, create_sa, creategoggles, bettercombat, firstaid, parcool, parcoolxsable, gravestone, ftbultimine, immersive_armors, distractingtrims; and every tool, weapon and armor item in every other mod |
| `automata` | modulargolems, clay; Summoning's constructs: Modular Golems and the Clay Soldiers port (`docs/automata.md`); Friends and Foes' tuff golem rides in its file |
| `late-tech` | oritech, celestech, rocketnautics, cyberspace; Oritech is our fork in mods/oritech, Cosmonautics is rocketnautics |
| `nuclear` | hbm; HBM's Nuclear Tech, our LGPL-3.0 port in mods/hbm-ntm, trimmed to the fuel cycle, the RBMK, nukes and missiles (docs/plans/hbm-port.md, #2492) |
| `frameworks` | frameworks, ftblibrary; the shared frameworks every family builds on: fluids, gases, colour (#139) |
| `magic` | irons_spellbooks, irons_lib, create_enchantment_industry, patchouli, guideme, irons_patreon_lib, hexalia; Hexalia's herbcraft rows ride in magic.csv, written by its wave script (#1497) |
| `ars` | ars_nouveau, nuggets, infiniverse, ars_creo, createarscompact, not_enough_glyphs, ars_additions, sauce, starbunclemania, ars_elemental; one of the Resonant Art's four mods (`magic-roots.md`) |
| `botania` | botania; one of the Resonant Art's four mods (`magic-roots.md`) |
| `vitae` | neovitae, modonomicon; Neo Vitae stands in for Blood Magic (`magic-roots.md`) |
| `bosses` | mowziesmobs, trek, additionalstructures, incendium, nullscape, amplified_nether, terralith, tectonic, lithostitched, create_ltab, lootr, immersive_portals_core, betterdungeons, betterstrongholds, betterdeserttemples, betterwitchhuts, betterfortresses, betterendisland, abridged, yungsextras, tlc, legendary_monsters, yungsbridges, nova_structures, explorify, mvs, moogs_structures, mes, witherreincarnated, streamsreflowing |
| `hunt` | monsterexpansion; Monster Expansion, our private port: large monsters with hitzones and part breaks on the rings (Acts 2-8), the Kobeko companion and Arborix mount; gear to Tinkers prefabs (`families/hunt.md`, #1469-#1474) |
| `twilight` | twilightforest |
| `aether` | aether, integrated_aether, aether_enhanced_extinguishing, deep_aether, ascended_quark; The Aether (Acts 5-7, opened by the Gale Orrery) with Integrated Aether's dungeons and Enhanced Extinguishing (`families/aether.md`) |
| `depths` | aquamirae, fragmentum, deeperdarker, alexscaves; the Ice Maze (Acts 3-5) and the Otherside (Act 6), #327 #328 |
| `fishing` | tide, create_integrated_farming, betterfishtanks, mint_lib, fishofthieves; Tide is our fork in mods/tide, the pack's one fishing engine (#322) |

| `undergarden` | undergarden; the deep layer below the deep mine (Act 4, its catacombs Act 5), #331 (`families/undergarden.md`) |
| `quark` | quark, zeta, supplementaries, amendments |
| `decor` | blockrunner, handcrafted, mcwfurnitures, mcwroofs, mcwwindows, mcwfences, mcwbridges, mcwdoors, mcwstairs, mcwpaths, mcwpaintings, mcwtrpdoors, mcwholidays, mcwlights, stoneworks, chipped, chiselsandbits, framedblocks, copycats, everycomp, createdeco, dndecor, dndesires, createframed, interiors, create_wooden_sails, bits_n_bobs, decocraft, chalk, fairylights, bannerflags, mannequins, terramity, dustydecorations, bedspreads |
| `accessories` | artifacts, simplehats, terra_curio; Terra Curio's Terraria accessories keep their verbs, its duplicates of Artifacts and Tide merge, its stat-only ones are cut and its workshop gives way to the stump's combinations (#1296); the accessory pool, combinations and affixes are Exile Core and Exile Tinkers (docs/accessories.md) |
| `vanilla` | minecraft, tradingpost; every vanilla item, block, mob, structure, recipe and loot table |
| `fauna` | alexsmobs, magnumtorch, naturalist, duckling, friendsandfoes, enderzoology, endermanoverhaul, creeperoverhaul, variantsandventures, spawn, species, codxlib, resourcefulconfig, crittersandcompanions, hybrid_birds, ribbits, moremobvariants, hapi, yet_another_config_lib_v3, animal_feeding_trough, teallib, mobs_of_mythology; the wild and hostile mob mods, wired into food, hides, Alchemy, jars and cages, Tinkers and the bestiary (`families/fauna.md`) |
| `working-parts` | (Exile Core parts for formed workshops, see [materials and working faces](../../tools/multiblocks/README.md)) |
| `wiring` | (none: the wires and facades are Exile Core's own blocks, and `exile_core`, like every `exile_*` namespace, is under no family); Exile Core's energy wires and facades (`docs/wiring-conduits.md`, matrix `exile_core:wiring` and `exile_core:facades`); Ender IO and Ender Core left the pack on 30 Nov 2026 (#1230), and the ledger keeps its `enderio` cut row |
| `computers` | computercraft, cccbridge; CC: Tweaked's computers (Act 3), turtles and colour tier (Act 4); tool turtles take Tinkers tools, no crafting turtle (`families/computers.md`, #534) |
| `warfare` | superbwarfare; Superb Warfare shaped around base defence: fortifications, traps, crewed guns and self-aiming towers, vehicles late (Acts 9-10); its hand guns, perks, ores and gear cut (`docs/warfare.md`) |
| `goety` | goety; Goety - The Dark Arts as Summoning's necromancy (Acts 5-8): servants, the dark altar, its bosses and structures; its gear, accessories, brewing and elemental foci cut (`families/goety.md`) |
| `nether` | eternalnether; Eternal Nether (Bygone Nether's continuation): Nether mobs and three structures at Act 4 (`families/nether.md`) |
| `letsdo` | farm_and_charm, bakery, candlelight, brewery, herbalbrews, smoker, wok_and_bowl, meadow, bloomingnature, alpinewhispers, wildernature, beachparty, camping, lilis_lucky_lures, furniture, hearth_and_timber, lilis_pottery; the Let's Do set (Acts 0-1): farmhouse kitchen, bakery, tea, cheese, two biome mods and their furniture; its pots and boards fold into Farmer's Delight's, its beers into the keg (`families/letsdo.md`, #579-#584) |
| `guns` | cgs, irons_artifice, ntgl; Create: Gunsmithing, Iron's Artifice and NTGL, the pack's one gun line (`families/guns.md`, #489-#498) |
| `pastimes` | exposure, immersive_melodies; the camera and film (Exploration) and the Bard's instruments (#576) |
| `factory-sim` | minetorio, manifold, satiscraftory, jd_resource_nodes (cut); the factory simulation engine (Manifold) and the factory mods on it: MineTorio's biters, combinators, drones and biter dimension, Satiscraftory's pieces with miners on real ore (Resource Nodes cut, Ian 2026-11-30) (`families/factory-sim.md`, `docs/simulation-engine.md`, #1139) |
| `endgame` | draconicevolution, brandonscore, codechickenlib, avaritia, mcendgame (not in the pack); Draconic Evolution (Acts 8-10: End draconium, fusion crafting, the Energy Core, the Chaos Guardian, the reactor; its gear cut), Re:Avaritia (the compressor's singularities and the Starseed; the rest cut) and MC Endgame's loop rebuilt as Haunts (`families/endgame.md`, `design-calls-endgame-1211.md`) |
