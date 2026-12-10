# Terramity, trimmed port

**Upstream:** Terramity 0.9.8 by Aurukel (gem tools art: Zphen), Forge 1.20.1, made in MCreator, All Rights Reserved
(https://modrinth.com/mod/terramity). There is no NeoForge 1.21.1 build and no public source.

**Permission:** Ian has the author's permission to port it for Exilecraft (Ian, 2026-11-29). The port is for
this private pack only: don't publish this mod or its assets anywhere else. Keep Aurukel's credit in
`neoforge.mods.toml`.

**How it is made:** the Java is rewritten against NeoForge 1.21.1 and GeckoLib 4.9.5, reading the decompiled 0.9.8
classes as the reference. Upstream's code is never copied in. Assets and data (textures, models, geo and animation
files, sounds, lang, structure files, loot) are Aurukel's. They enter the repository only through
`tools/port_assets.py`, which reads the upstream jar, keeps what `tools/keep.json` and
`src/main/resources/terramity/port/blocks.json` list, and converts it to 1.21.1. The upstream jar itself stays out of
git. Mod and registry ids stay `terramity:*`, so the structure files keep working.

## What is kept (Ian's verdict, 2026-11-29)

| Piece | Status | Slice of #668 |
| --- | --- | --- |
| Moonstone, igneostone, reinforced blackstone, dungeon and stone tile block families; lamps; one-way stones; grate | Ported, table-driven (`block/PortBlocks`) | S1 |
| Scorched Caves: igneostone blobs and lava deltas, placed through TerraBlender | Ported (data plus `world/ScorchedCavesRegion`) | S2 |
| Fire lookout tower, mud hut, snow fort, mausoleum; the Chthonian breach | Ported; cut blocks and items swapped by `tools/structures.py` | S2 |
| Moondrill Cannon and battery (moonstone's only source) | To port | S1b |
| Fairies (pink, blue, green) and the Fairy Fountain; fairy dust and fairystone | Ported (`entity/FairyEntity`, one class for three colours). Ours: glow berries fed by hand keep a fairy a day; it follows its keeper and lights where it hovers (pink brightest), and Exile Core's `critters/FairySenses` gives the blue one's ore glint and the green one's hidden-creature shimmer (#1176) | S3 |
| Gnomes, Royal Gnome, Gob, Court of Gnomes and the gnome statue | To port | S4 |
| Trial Spire, spire keys, padlock and keyhole, Trial Guardian and its hand, the dungeon effigy and sentry | To port | S5 |
| Super Sniffer and Ultra Sniffer, with their beams | To port | S6 |
| Chthonic dungeon and cathedral, its mobs (Conjurling, Gatmancer, Thunker, cave gnome), stygian blood and bud, the slot machine | To port | S7 |
| Sword shrine (embedded sword) | To port | S7 |

## What is cut

All weapons, tools, armour and guns (about 250); all Curios accessories (about 150); the gun enchantments; every
Terramity ore, gem and metal (ruby, sapphire, topaz, onyx, iridium, dimlite, conductite, nyxium, daemonium, cosmilite,
exodium, reverium, virentium, hellspec, void alloy, profanum, black matter, gaianite and the rest); the ocarina and
its music sheets; the pills, milks and other consumables; bombs, black holes and antimatter; warp pipes and cardboard
boxes; the other world mobs (Duskrok, Hellrok, Megabite, Uvogre, Echo Bug); the Prismatic Pond, the shrines, the
church, the infested laboratory and the overgrown facility; the fairy bottles and the fairy revive; the multiplayer boss scaling (the pack
has its own).

## Changes from upstream

- **Structures.** Cut gem blocks become polished amethyst (`terramity:amethyst_block`); daemonium becomes reinforced
  red nether bricks; onyx becomes polished blackstone; the cardboard box becomes a barrel that keeps its loot table.
  Emerald and diamond blocks in structures become waxed copper (the pack has no emeralds, and early diamonds are finite).
  Hellrok, a cut mob, becomes a magma cube. Cut items on armour stands are removed. Chest loot loses every cut item.
- **Scorched Caves.** Igneostone is laid only inside the biome, not in blobs across the whole overworld, so the biome
  owns its stone. The lava pools are left out: they used `minecraft:lake` with `in_square`, which crashes chunk
  generation in this pack (#527). Igneo ruby ore is cut with the rubies.
- **Brimslag** drops itself: its chthonic crystal is cut. It needs a diamond-tier pick (the `needs_diamond_tool`
  tag), standing in for upstream's "virentium or better".
- **Fairies** are caught in a Supplementaries jar (`tools/guides/critters.json`), not bottled, and can be gilded like
  every other jar critter (Exile Core's `#exile_core:gildable`; gold skins by `tools/textures/gild_critters.py`). They
  no longer drop dust on death: a fairy sheds a pinch every 5 to 10 minutes, as a chicken lays, so dust comes from
  keeping fairies, not killing them. They follow glow berries. Spawns are limited to overworld biomes.
- **Dungeon blocks** stay unbreakable, as upstream has them: they are the Trial Spire's walls, not a building set.
- **Recipes** survive only when every ingredient is kept. The lamps, chthonic crystal block and one-way stones lost
  theirs to cut souls and crystals; they are structure-only until #668's wiring slice gives them pack recipes.

## Decisions for the bosses (Ian, 2026-11-29)

- **Optional side bosses.** Gob, the Trial Guardian, the Super Sniffer and the Ultra Sniffer sit off the main ladder:
  no tier core, never a gate. Each gets an act band for its numbers and drops what `docs/bosses/BRIEF.md` rule 9
  allows (a Tinkers material with one trait, a trophy, gems, coins), and is held to the brief's fair-fight rules.
- **Aurukel's GeckoLib models and animations stay**, an exception to the brief's rule 7 (vanilla-style models).
- Behaviour specs read from the decompiled 0.9.8 classes, with every number, timeline and upstream bug, are in
  `specs/` (gnomes and Gob, Trial Spire and Guardian, the sniffers). Build S4-S6 from them.

## Regenerating

```bash
python3 -I mods/terramity/tools/port_assets.py <path to terramity-0.9.8-forge-1.20.1.jar>
```

It deletes what it wrote last time (`tools/ported-files.txt`) and writes it again. It reports structures held back
(waiting on a block or mob a later slice ports), recipes left out, and loot entries dropped. Hand-written data (the
Scorched Caves biome and features, biome tags) lives alongside and is never touched by it.
