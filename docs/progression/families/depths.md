# Depths family: notes

Mods: Aquamirae 7.2.13 (`aquamirae`, with its library Fragmentum 5.4.0), Deeper and Darker 1.4.1 (`deeperdarker`).
Approved by Ian on 2026-11-29 (`docs/inspiration/2026-11-29-games-and-mods.md`, Part 6): Aquamirae is the oceans'
content at Acts 3 to 5 (#327), and Deeper and Darker's Otherside is the Warden's realm at Act 6 (#328).
Ledger: `docs/progression/ledger/depths.csv`. Generator: `tools/progression/generators/depths/gen_depths.py --index DIR`,
where DIR holds `index_jars.py` output for the two jars. It writes the ledger, the data pack files below, the
bestiary pages and the `cut_from_drops` tag, and reuses the bosses family's loot rules (`bosses/gen_loot.py`).

## Licences

- **Aquamirae and Fragmentum: Obscuria Modding License 1.3** (https://obscurialithium.github.io/license/, read
  2026-11-29). Modpacks on Modrinth or CurseForge are allowed, and so are runtime changes: mixins, data packs, configs
  and compatibility layers. Re-hosting the jar, publishing a modified jar, and presenting the mod under another name
  are not. packwiz downloads the jar from Modrinth, so we never re-host it. The pack's rename rule therefore applies
  only to in-game names, through our own resource pack. The mod list, the roster and the credits keep the name
  "Aquamirae", and no asset of it is reused outside the pack.
- **Deeper and Darker: AGPL-3.0-only.** Modpack use, configs and data packs are fine. A fork would have to publish its
  source.

## The Ice Maze, Acts 3 to 5

The maze is Aquamirae's biome modifier on deep frozen and deep cold oceans (`ice_maze_biomes`, default kept: it is offshore water, reached by boat). Oceans follow the terrain, not the act rings
(`rings/overworld.json`), so the maze is ring-agnostic, like Mowzie's Naga. Its acts come from depth and from
what each part pays out, and the loot overrides hold each table to its act's materials:

| Act | What | Gate | Pays |
| --- | --- | --- | --- |
| 3 | Surface: ice walls, arches, pirate ships, outposts and camps; Scuttler, Shellback, Spinefish, Maw, Golden Moth | a boat out over deep cold water | fin, esca, sharp bones, logbook, pirate pouches, silver coins |
| 4 | Deep water and the pirate shelters; Anglerfish, Eel, Abyssal Scyphoid, Tortured Soul; the Shipbreaker encounter; **Maze Mother** (mini, band 28-36) | diving and holding the ice | angler fang, abyssal amethyst, Ship Graveyard Echo (the Echo Compass), treasure pouches |
| 5 | **Ghost of Captain Cornelia** (boss, band 36-45) and the frozen chest | the Shell Horn (maze captains on frozen pirate ships) blown near maze water; her Frozen Key opens the chest | the Frozen Key, cobalt, treasure pouches, gold coins, a disc; paintings and the maelstrom vestige from the chest |

Changes:
- **All gear cut** (gear rule): the Terrible, Salvager and Abyssal sets, every weapon, the smithing templates and the Rune of
  the Storm. Recipes are off and the gear is out of every loot table, replaced by the table's act materials. Salvager
  diving gear goes to Create's copper diving gear, which is one diving system. Captain Cornelia drops her Tidepiercer in code
  (`dropEquipment`), where no data pack reaches, so Exile Frontier's `CutDrops` strips any item tagged
  `exile_frontier:cut_from_drops` from a mob's drops. The generator fills that tag with every cut gear id of both mods.
- **Materials kept** for Exile Tinkers (#347): fin, sharp bones, angler fang, abyssal amethyst and maelstrom vestige. Their
  weapons' verbs (Tidepiercer, Dreadwake, Greed, Storm Rune) are listed there as modifier ideas.
- **One jar** (#314): the Golden Moth is a row in `tools/guides/critters.json`, so it joins `supplementaries:jar_catchable` and the Bug Collector's Bible, and Aquamirae's Golden Moth Jar is merged
  into the Supplementaries jar.
- Foods in `exile_core/exile/foods/aquamirae.json`. Lamp and paintings in `exile_core/exile/furniture/aquamirae.json`.
- Config: `pack/config/deeperdarker-common.toml` sets `snapperDropLimit = 0`, so Sculk Snappers drop no enchanted books. Aquamirae's config keeps its defaults: the Shell Horn works only in the maze, and Shipbreaker griefing is off.
- Loot overrides: ship_2, frozen_chest, both stashes, the three maze-pillager tables and Cornelia's table (custom).

## The Otherside, Act 6

The Otherside portal stands in every Ancient City. It is lit with the Heart of the Deep, which Deeper and Darker
adds to the Warden's drops (its `warden_heart_from_warden` loot modifier). The gate is therefore killing the Warden, rung 6. The
Heart of the Deep *is* rung 6's Echo Heart: one item, renamed in the style pass, both the core and the key. The
Otherside stays small and is not a pillar, because the Reaches are the big dimensions (Ian's call in Part 2).

Changes:
- **Gear cut:** Resonarium and Warden tools and armour (and their trim models), the Sonorous Staff (Iron's eldritch
  school carries the sonic boom), the Soul Elytra (Exile Tinkers wings), the resonarium plate and both templates. The four
  loot modifiers that add templates to vanilla chests are set never to fire. The carapace and the Heart of the Deep
  modifiers stay.
- **Sculk transmitters cut** for `create:redstone_link`, which is one wireless-redstone block (the one-mod rule). The
  colouring recipe is off, and the temple's secret chest gives Act 6 materials in their place.
- **Enchantments** (Catalysis, Reverberation, Sculk Smite, Volume) are already out of every pool: the vanilla family's
  enchantment tags are `replace: true` lists that do not name them. Gear verbs go through Tinkers modifiers.
- **Materials kept** for Exile Tinkers (#347): resonarium, sculk bone, warden carapace and soul crystal.
- **Ores:** the Otherside's gloomslate and sculk-stone ores drop vanilla raw ores and exist only in that dimension, so
  `exile-ores` stays the one Overworld ore table.
- Building blocks (echo and bloom woods, the gloomslate, sculk stone and grime palettes, soundproof glass) are decor
  under rule 6. Wood goes to the carpentry bench and stone to the masonry table, at Construction 38.
- Loot overrides: the five ancient-temple chests and crystallized amber. Vanilla diamond gear, templates and the
  enchanted golden apple become Act 6 materials.

## Overlap checked (the one-mod rule)

| Job | Owner | Settled |
| --- | --- | --- |
| Weapons and armour | Tinkers and Apotheosis | Both mods' gear is cut |
| Diving gear | Create | Salvager set cut |
| Wireless redstone | Create's redstone link | Sculk transmitters cut |
| Bug jars | Supplementaries jar (#314) | Golden Moth Jar merged; moth is jar_catchable |
| Fishing | Tide 2 (#322) | Spinefish and the Otherside angler fish are mobs with fish drops, not a second fishing system. Tide may add them to its catch tables |
| Ocean bosses | the boss ladder | Maze Mother (Act 4 mini) and Cornelia (Act 5) sit beside Mowzie's Naga (3) and the Elder Guardian (5). Cataclysm's ocean bosses left the pack, so nothing is doubled |
| Sculk and the Warden | vanilla, rung 6 | The Otherside is past the Warden, not a second Deep Dark |
| Big dimensions | the Reaches | The Otherside is one small Act 6 dimension |
| Magic | Iron's Spells | Sonorous Staff cut |

## Bestiary

Every Aquamirae and Deeper and Darker mob has a page in Exile Frontier (`data/aquamirae/exile/bestiary/`,
`data/deeperdarker/exile/bestiary/`), with lore and behaviour lines in Frontier's `en_us.json`. Maze Mother, Captain
Cornelia and the Stalker are `boss` pages. The Shipbreaker is a scripted encounter, not a registered entity, so it has a
mechanic row and no page.

## Open

- #347: Exile Tinkers materials and modifiers from the kept drops.
- Style pass: rename and retexture to the style guide, including Heart of the Deep -> Echo Heart. For Aquamirae this
  must happen in our resource pack only (licence above).
- `niveis_tear` and `dead_sea_scroll` have no recipe or tooltip that shows their use. Check them in play.
