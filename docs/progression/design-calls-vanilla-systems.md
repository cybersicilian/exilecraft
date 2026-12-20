# Design calls: vanilla 1.21 systems woven in

Kept apart from [DESIGN-CALLS.md](DESIGN-CALLS.md), which is over its file budget.

Ian, 2026-12-01, asked which systems vanilla 1.21 already has that could deepen and weave into the pack's content.
He picked 15 of 16 proposals by question card (comparator gauges were not picked and stay unplanned). Each is a
small addition that plugs into a system we already have, with one verb. Systems already settled elsewhere are not
reopened: the crafter is cut, the Ledger map replaces maps, Commons replaces trading, pollution raids replace Bad
Omen, Resonance replaces XP, banner patterns fold into `exile:loom`, enchanting goes through the Apothic bridge.

Each call names its owning family (`families/<family>.md`), its verb and its issue.

## Collecting and husbandry

1. **Archaeology by region** (vanilla, with exploration). Verb: *dig a find out with a brush.* Suspicious sand and
   gravel are placed in pack structures and regional ruins through structure processors, each with an
   `archaeology/` loot table of that region's sherds and relics. A region's sherds are a collecting set and the
   Atlas gazetteer entry ([#1452](https://github.com/cybersicilian/exilecraft/issues/1452)) names them. Brushing trains Exploration (rockhounding). Issue [#1478](https://github.com/cybersicilian/exilecraft/issues/1478).
2. **The sniffer finds lost crops** (nature, with food). Verb: *breed a sniffer and let it dig.*
   `minecraft:gameplay/sniffer_digging` adds the pack's rare or lost seeds, chosen by biome, as a husbandry road
   beside finding them in the world (rule 13). No crop is reachable only this way. Issue [#1479](https://github.com/cybersicilian/exilecraft/issues/1479). Done (2026-12-10):
   in a wild-garden climate a third of digs are that garden's rich-pool seeds (the Act 3 crops wild gardens grow
   from the Frontier out); the vanilla and Trail&Tales Delight seeds stay everywhere.
3. **Critters in buckets; wolves by biome** (fauna). Verb: *catch it whole.* Bucketed axolotls, tadpoles and fish
   keep their variant, and that bucket is the item the terrarium takes (Collecting and critters). Wolf variants are
   a data registry: each region's wolf gets its own variant and a Systema name in `exile/taxonomy`. Issue [#1480](https://github.com/cybersicilian/exilecraft/issues/1480).
4. **Frogs make froglights; armadillos are brushed** (fauna). Verbs: *raise frogs by climate* (the frog's
   temperature variant sets the froglight colour, as an Act 1 light) and *brush an armadillo for scutes* (Farming
   XP). Scutes keep one role, picked in the fauna notes; wolf armor stays with the gear family under rule 6.
   Issue [#1481](https://github.com/cybersicilian/exilecraft/issues/1481). Done (2026-12-09): a frog that eats a
   small slime leaves the froglight of its climate, which makes it an Act 1 light (slimes share the frogs' swamps;
   magma cubes stay a second road). Tree frogs follow the same `#exile_wilderness:frogs` list and climate tags.
   Brushing pays Husbandry, as shearing and milking do, and Farming, as the card said.

## Bosses and arenas

5. **Vaults give each player a reward** (bosses). Verb: *each player claims their own.* Boss arenas and dungeon
   ends use `minecraft:vault` with an act-appropriate key and loot table, so a co-op group each gets one roll.
   Lootr stays for chests; vaults are for the reward at the end. Issue [#1482](https://github.com/cybersicilian/exilecraft/issues/1482).
6. **Ominous item spawners as telegraphed hazards** (bosses). Verb: *read the drop, then move.* The spawner shows
   the item before it falls, which is the fair warning that `docs/bosses/BRIEF.md` asks of arena attacks. Arenas may
   use them for falling potions, charges or projectiles. Issue [#1482](https://github.com/cybersicilian/exilecraft/issues/1482).
7. **A damage type for each boss attack** (bosses). Verb: *learn what killed you.* Each signature attack gets a
   `damage_type` with its own death message and tags (`bypasses_armor`, `is_projectile`, and so on), so a death
   names its cause and FirstAid places it. Issue [#1483](https://github.com/cybersicilian/exilecraft/issues/1483).
8. **Trophy paintings and discs** (bosses, with decor). Verb: *hang the proof.* A boss drops its own painting variant
   (not in `#minecraft:placeable`, so it never shows up at random) and its music disc. Each disc's jukebox song has
   its own comparator level, so a disc can open a redstone lock. Issue [#1484](https://github.com/cybersicilian/exilecraft/issues/1484).

## Primitives

9. **Skill passives use vanilla attributes where they fit** (skills, Exile Core). Free and native: Agility
   `safe_fall_distance` and `step_height`, Mining `submerged_mining_speed`, Fishing and Swimming `oxygen_bonus` and
   `water_movement_efficiency`, Construction `block_interaction_range`. The skill bonuses that already exist
   (custom stats such as `agility.move_speed`) stay unless an attribute does the same job. Issue [#1485](https://github.com/cybersicilian/exilecraft/issues/1485).
10. **Gravity and scale brews** (alchemy, Exile Core `alchemy_effects`). Verb: *drink to change your body.* Low
    gravity, shrinking, growing and leaping brews built on `gravity`, `scale` and `jump_strength`, plus the 1.21
    effects Oozing, Weaving, Infested and Wind Charged as brew outcomes. Element names follow real chemistry. Issue
    [#1486](https://github.com/cybersicilian/exilecraft/issues/1486).
11. **Sculk reads machines** (depths, with wiring). Verb: *listen for a machine.* Pack machines emit game events, so
    sculk sensors calibrated to a frequency pick them up as a wireless, in-world signal. Wool hides a machine. In the
    Deep Dark this makes a running machine a risk around the Warden. Issue [#1487](https://github.com/cybersicilian/exilecraft/issues/1487). Done (2026-12-09):
    a turning Create machine or a working Oritech machine sends `exile_core:machine_hum` every two seconds on
    frequency 14; the Warden hears it too (`compat/MachineHum`, families/depths.md).

## Early verbs and a possible gap

12. **Dripstone and cauldrons** (vanilla, Acts 0-1). Verb: *let the cave drip.* Pointed dripstone under water or
    lava fills a cauldron slowly, and dripstone over mud dries it to clay. These are hands-on and slow, and come
    before pumps. Check that nothing removes them and that the ledger rows say so. Issue [#1488](https://github.com/cybersicilian/exilecraft/issues/1488).
    Implemented: the pack's cauldron takes water and lava drips (`DripstoneCauldronMixin`, `alchemy/CauldronDrip`);
    lava is visible and bucket-extractable. Mud to clay is vanilla's, untouched (families/vanilla.md). Game verification remains (#1488).
13. **Signal smoke on roads** (vehicles and roads). Verb: *light a beacon fire.* A campfire on hay sends tall smoke,
    a waypoint for Via Romana roads ([#1462](https://github.com/cybersicilian/exilecraft/issues/1462)). Waystations and town gates may place one. Issue [#1489](https://github.com/cybersicilian/exilecraft/issues/1489).
14. **Copper patina** (weathering). Verb: *age copper, or wax and scrape it.* Oxidation, waxing, axe scraping and a
    lightning strike on a rod clearing nearby copper become the weathering family's ageing verb for copper decor.
    Issue [#1490](https://github.com/cybersicilian/exilecraft/issues/1490).
    **Audited (2026-12-09):** all four acts work on every copper piece built on vanilla's `WeatheringCopper` (vanilla,
    Create shingles and tiles, D&D floor, Quark vertical slabs, Supplementaries sconces, Tinkers platforms, Friends and
    Foes rods and buttons, Dusty's copper light), Tinkers axes scrape through `stripping`, and WS&T's own bolt clears
    copper too. Copper decor without weathered twins (Create Deco, D&D trim, Macaw's Lights, rolling stock and others)
    is settled by default (2026-12-10) as fittings that stay bright: only copper surfaces patina
    (`DESIGN-CALLS.md` § The 2026-11-29 wave, call 10). Drawing stages for the sheet surfaces, or an overrule, is
    [#3232](https://github.com/cybersicilian/exilecraft/issues/3232). Table in `families/weathering.md` § Copper patina.
15. **Check the sculk XP gap** (vanilla, depths). The sculk catalyst spreads only when a mob that dies drops vanilla
    XP. If rule 8's removal of XP also stops XP from dropping, ancient cities stop spreading. Done when the cause is
    found and catalysts spread on mob deaths in a test. Issue [#1491](https://github.com/cybersicilian/exilecraft/issues/1491).
    **Checked (2026-12-08): no gap.** The catalyst reads the dying mob's XP reward at its death game event and consumes
    it before any orb exists; rule 8 only cancels orbs as they join the level, so spreading is untouched. GameTest
    `VanillaXpRemovalGameTest.sculkCatalystSpreadsOnAMobDeath`; notes in `families/depths.md`.

## Cut vanilla, every channel (2026-12-01)

Ian, 2026-12-01: "remove all vanilla content that's not part of the vision". The ledger's keep rows stand, so nothing was
reopened. What changed: every item a `minecraft` row cuts, hides or merges now leaves each channel that still handed it
out. Before this, its recipe was removed, but a chest, a mob, a pocket or a world-placed block could still give it.

16. **Cut blocks break into nothing.** A cut block that worldgen places breaks into nothing, and never into its item.
    This covers a jungle temple's pistons and dispensers, a trial chamber's crafters and copper bulbs, and a village's
    crafting table and furnaces. The block stays as decor. Options: (a) it breaks into nothing; (b) it breaks into its
    replacement. Applied: (a). Handing out a deployer for a dispenser would skip that tier.
    `tools/progression/scrub_purposeless_loot.py` writes empty block tables.
17. **Brewing stands are retired like furnaces.** Found stands (churches, igloos, End ships) stay as decor. They
    never brew, even when a funnel feeds them. Using one points to the alchemy bench and the cauldron. They join by
    tag (`#exile_core:retired_brewing_stands`) and are handled by Exile Core `world/RetiredStations`, which now covers
    furnaces too.
18. **Mob armour becomes Tinkers armour.** Zombies, skeletons and piglins wear Tinkers armour where vanilla dressed
    them by difficulty. The tier table is the one loot uses: leather and chainmail become travelers, and iron, gold,
    diamond and netherite become plate in iron, rose gold, cobalt and manyullyn. A zombie's helmet and a chest's helmet
    agree. The tables come from `mods/exile-tinkers/tools/gen_spawn_gear.py`.
19. **AI-held vanilla gear never reaches a hand.** Skeleton bows, drowned tridents and pillager crossbows stay, because
    the AI needs them. None drops (`#exile_frontier:cut_from_drops/vanilla`), and pickpocketing can't lift any cut
    item (Exile Core `progress/CutItems`, the same tag the recipe viewer and Commons already read).
20. **Arrows still drop.** Skeletons drop vanilla arrows as ammo, and Tinkers bows fire them. Spawn eggs stay out of
    the loot scrub.
21. **Brewed vanilla potions leave loot.** Every `minecraft:potion` that isn't water or a base brew (mundane, thick,
    awkward) leaves chests and mob drops, because brewing is Exile Core alchemy. Water bottles stay.
22. **Found cauldrons become Exile Core's.** A vanilla cauldron, and every other mod's filled-cauldron block, breaks
    into `exile_core:cauldron`. This follows the cauldron's ledger merge. The same scrub renames any merged vanilla
    item in loot to its replacement.

Not run: a game. [#1531](https://github.com/cybersicilian/exilecraft/issues/1531) is the in-game check.
