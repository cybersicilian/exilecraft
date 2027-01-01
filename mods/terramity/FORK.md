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
| Moondrill Cannon and battery (moonstone's only source) | Ported, unbooted (`block/MoondrillCannon`; reuses S5's `terramity:battery`, plus `item/PortItems.MOONSTONE_ROCK`) | S1b |
| Fairies (pink, blue, green) and the Fairy Fountain; fairy dust and fairystone | Ported (`entity/FairyEntity`, one class for three colours). Ours: glow berries fed by hand keep a fairy a day; it follows its keeper and lights where it hovers (pink brightest), and Exile Core's `critters/FairySenses` gives the blue one's ore glint and the green one's hidden-creature shimmer (#1176) | S3 |
| Gnomes, Royal Gnome, Gob, Court of Gnomes and the gnome statue | Ported, unbooted (`entity/GnomeEntity`, `entity/boss/GobEntity`, `GobSummon`); the shared boss base (`entity/boss/PortBoss`, `Shockwave`, `util/Delayed`, `MobAnims`, `PortParticles`, `PortEffects`) serves S5-S7 | S4 |
| Trial Spire, spire keys, padlock and keyhole, Trial Guardian, the dungeon effigy and sentry, stygian souls, spikes and battery, stygian blood and bud | Ported, unbooted (`entity/spire/*`, `block/SpireBlocks`, `block/StygianBlood`); the Guardian's hand is cut | S5 |
| Super Sniffer and Ultra Sniffer, with their beams and the spirit bomb | Ported; the fights pass a server GameTest (`entity/sniffer/SnifferGameTest`, 26 tests: summons, ascent, every move of both tables, beams, bomb, phase changes, deaths, despawn); the client look (clips, beam models, particles) is unplayed, #3545 (`entity/sniffer/*`, `client/SnifferRenderers`); lightning on a vanilla sniffer calls the Super, lightning on a dying phase-2 Super calls the Ultra | S6 |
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
- **Gnomes and Gob (S4).** A diamond still buys a cave gnome's red hat, the key that calls Gob at the Court of
  Gnomes' golden statue. The hat is a plain item (no armour: the pack has no non-Tinkers gear), and the blue hat, the
  boss-drop barter, Gob's claymore, gilded hat, belt, gnome ring and music sheet are cut with their categories. Gob
  drops gold (4-7) in the mod; the pack's datapack adds coins by worth (#1500). Its Tinkers material is Gnome King's Gold (a broad blade, Magnetic;
  `tools/progression/trophies.py`, #3264).
  Fixed from upstream (specs/gnomes.md §10): trades run on the server; melee reach is vanilla's; cave gnomes spawn
  on the ground; the player-death despawn takes Gob, not the killer; Gob owns its fangs; at most 8 royal gnomes stand
  near Gob; the shockwave honours mobGriefing and skips block entities and unbreakable blocks; the statue keeps its
  facing; soulshots spare their shooter. No vanilla XP and no multiplayer health scaling (the pack has its own).
  The soulshot draws only its flame trail (upstream's was a hand-written Java model). Trembling shakes the camera on
  the client.
- **The Trial Spire (S5).** Every move, number and timeline of specs/trial-spire.md, with its fixes: the Guardian
  faces its target level (upstream pitched it at y 0), its teleport lands on the nearest player (not any entity),
  a padlock calls no second Guardian while one stands within 48 blocks, Hexed lands once (half a player's health),
  stygian souls hunt players only, and its blast honours mobGriefing (upstream's TNT blast ignored it). The beam
  tests its 144 samples against the living near the beam once a tick and draws every third particle. Spikes follow
  the block under them when it changes instead of re-ticking every 3 ticks; the blood's sparks are client-side.
  Cut: the Guardian's hand (only the cut Guardian Grimoire made one), the Perish Staff and decayed bedrock, the
  stygian safety talisman, and every gear, curio and music-sheet drop. The Guardian drops a spire key (the fight
  can be repeated); effigies and sentries drop one 2 times in 15; the pack's datapack adds coins. Its Tinkers
  material is the Guardian's Eye (a focus crystal, Unstable, blood; `tools/progression/trophies.py`, #3264). The spire's chest table (`blocks/trial_spire_chest_loot`) lost its vanilla diamond armour, its
  XP bottles and its books' enchantments by hand (#3264, 2026-12-13) and is in keep.json `owned`, so the port leaves
  it alone. It is a block's table, so `tools/progression/structure_loot.py` does not read it: the pack's
  datapack overrides it by hand (`datapacks/exile-progression/data/terramity/loot_table/blocks/`, #3264) with gold
  for its diamonds (Act 6) and a chest's coins by worth.
- **The sniffers (S6).** Checked on a server by `entity/sniffer/SnifferGameTest` (`./gradlew
  :terramity:runGameTestServer`): each move is forced through the package-private `pick(n, target, distance)` on a
  1024-health husk, the boss's melee and knockback zeroed so only the move hurts it. Each scenario is its own batch and
  force-loads the chunks around its arena: a GameTest ticks only its template's chunk, so a dashing boss or a beam
  across a chunk border would freeze. Every move, number and timeline of specs/sniffers.md on the S4 base (`PortBoss`,
  `Shockwave`, `SlowTurnMoveControl`, `Delayed`), through `entity/sniffer/SnifferBoss`. Real lightning (a storm, a
  Channeling trident) on a vanilla sniffer calls the Super Sniffer; killing it in phase 1 starts its transformation;
  real lightning on a phase-2 Super at a tenth of its health or less calls the Ultra Sniffer. Both shrink back to a
  vanilla sniffer when they die. Fixed (§12): a move is a numbered run of steps, so a phase change or death cancels
  what is left of it and nothing floats or stays charged after a reload; the beams hit only the living, sit on the
  exact muzzle point, aim at the target's body from the server (upstream read the boss's gaze, which the look
  control resets every tick), stop at unloaded chunks, go out when their boss begins to transform, and blast where
  they meet the block without hurting their boss (upstream's blast sat inside the wall); the Final
  Kamehameha plays its start and end clips; the Spirit Bomb's inflowing light is drawn (client side), each burst hits
  each victim once, and the bomb stops where it lands, carving one 8-block crater if mobGriefing (upstream: a
  15-block ball every burst along its fall); beams, bomb and shockwave honour mobGriefing; the despawn on a player's
  death takes the boss. The Ultra's armour is vanilla's cap of 30 (upstream asked 60). No vanilla XP and no
  multiplayer health scaling (the pack has its own). Cut with their categories: every drop but the Super's gem roll
  (the Evil King armour, pelts, hoof, fur, Dragon Band, the Kamehameha and Guided Energy Blast weapons, smithing
  templates, ores and gems, souls, hermit beans, both music sheets), upstream's sniffer egg recipe (cut gems and
  daemonium; the pack's sniffers come from archaeology), and the beam and bomb spawn eggs. The Super keeps its roll of
  3-4 over six gems with the five cut gems rolling nothing (so a diamond about one roll in six); the pack's datapack
  makes that gold (Act 5, before diamonds) and adds 10-16 topaz beads; the Ultra drops nothing in the mod and 6-10
  sapphire beads by the datapack (both untuned, `datapacks/exile-progression/data/terramity/loot_table/entities/`).
  Both are in `#exile_commons:pays_own_beads`.
- **Model imports (#3855).** Parent models and texture references are followed separately, including texture animation metadata. The Stygian Blood Bucket uses the NeoForge fluid-container loader and bucket parent while retaining its fluid. The redrawn, owned fairy dust sprite does not inherit upstream animation metadata.
- **The asset tool leaves owned paths alone.** keep.json `owned` lists resources another tool or a person keeps
  (chest loot, rebuilt by `tools/progression/structure_loot.py`; redrawn sprites); `port_assets.py` neither writes
  nor deletes them.
- **The Moondrill Cannon (S1b).** Reuses S5's `terramity:battery` (upstream has only one battery block). Charges on a
  redstone pulse when a battery sits beneath it, fires an upward electric beam on the next pulse (respecting
  `mobGriefing` and skipping unbreakable blocks and block entities), and rains `terramity:moonstone` falling blocks and
  `terramity:moonstone_rock` 70 ticks later when fired at Overworld midnight (`17500 < dayTime % 24000 < 18500`). Uses a
  scheduled block tick for its 60-second cooldown instead of a ticking BlockEntity, spawns entities directly instead of
  `/summon`, and omits cut `opaline_moonstone`. Pack recipes for the cannon and battery live in
  `datapacks/exile-progression` (`specs/moondrill-cannon.md`, #3263).
- **Recipes** survive only when every ingredient is kept. The lamps, chthonic crystal block and one-way stones lost
  theirs to cut souls and crystals; the pack's datapack gives them new ones from kept stock (#3264,
  `datapacks/exile-progression/data/terramity/recipe/`): a lamp is four moonstone or reinforced blackstone round its
  light (a lantern, a redstone torch, a soul lantern, a chthonic crystal block), the crystal block is amethyst,
  blackstone and glowstone dust, and a one-way stone is four moonstone and a fairy dust.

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

The jar is on Modrinth (project `terramity`, version 0.9.8, file `terramity-0.9.8-forge-1.20.1.jar`, sha512 starting
`aed5dda694afc718`). Keep it outside the repository, for example in `~/.cache/exile-upstream/terramity/`.

It deletes what it wrote last time (`tools/ported-files.txt`) and writes it again. It reports structures held back
(waiting on a block or mob a later slice ports), recipes left out, and loot entries dropped. Hand-written data (the
Scorched Caves biome and features, biome tags) lives alongside and is never touched by it.
