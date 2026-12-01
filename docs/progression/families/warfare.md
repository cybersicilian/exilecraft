# Warfare family (superbwarfare)

Design: [docs/warfare.md](../../warfare.md). Rows: `ledger/warfare.csv` (418: every item and block of the jar, the
assembling table's 47 emplacement and vehicle recipes, its two mobs, mobs with guns and its chest loot), written with
the data pack files by `tools/progression/generators/warfare/warfare_gen.py SBW_JAR`.

- **Kept**, by act: barbed wire 1; sandbags, dragon teeth and the traps 3; mortar, Type-63, smoke and the assembling
  table 4; TOW and the drone 5; CIWS, IFF and the charging station 7; cemented carbide and the Wave-Force tower 9;
  vehicles 9 and 10; the Annihilator 10. Each keep names its verb in the ledger's notes.
- **Design-rule pass** (2026-11-29, `DESIGN-CALLS.md` § warfare): laser tower, EDD, FuMO25 and the bigger battery packs
  cut; motors merged into Crafts and Additions' and Oritech's; every swapped metal picked by role; acts held by
  Engineering's level, not by gate metals.
- **Recipes**: rewritten where a cut part or blueprint was in them (role metals swapped in), turned off where the
  result is cut, merged or the pack's own route. The generator refuses to finish while an id is unclassified
  and turns off any kept recipe left needing a cut or later item, printing it.
- **Merged**: its lead, steel, silver, tungsten, plates and powders into the pack's (Almost Unified); its ores' and
  mobs' biome modifiers are `neoforge:none`; its four chest loot modifiers are at chance 0; `sbw/mob_guns/skeleton.json`
  has probability 0; two entity tags: the CIWS's `destroyable_projectile` takes vanilla fireballs and wither skulls, and
  `seek_blacklist` keeps every tower off villagers, golems, traders and townsfolk.
- **Config**: `pack/config/superbwarfare-server.toml` (no block damage, no fuel burner, no chunk loading, no gun mobs).

Open: the perks as vise modifiers (#609); the pack-run check and tower balance (#610, boot test deferred to #632).

## Pillars pass (2026-12-01, #1403)

- **Armor plate:** not a dead end. Used while wearing chest armour it loads a bulletproof insert into the chestpiece
  (15 points on any chestpiece at the default level, since the mod's own vests are cut) that soaks incoming damage;
  its row says so. The tow bar had its verb.
- **Same name, different thing:** the container (an emplacement or vehicle packed to place), drone, monitor (it
  reads its drone's distance and makes a mortar an aimed one), mortar and propeller (a part of the helicopters, the
  speedboat and the drones) each share a name with another mod's item and nothing else.
