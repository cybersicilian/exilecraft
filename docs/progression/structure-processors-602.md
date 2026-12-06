# Third-party structure processors (#602, step 2)

Read-only inventory of the pack's jars (pack-run/client/mods, 5 Dec 2026), for adding `exile_core:decor_swap` to other mods' structures without editing their templates. Counts come from JSON parsing; nothing was decompiled or booted. See [structure-overhaul-602.md](structure-overhaul-602.md).


Source: jars in pack-run/client/mods, read-only via zipfile. Parsed every worldgen structure, template_pool, processor_list JSON. "Empty" = `"processors": "minecraft:empty"`; "ref" = a processor_list id; feature/empty-pool elements excluded.

**Not found:** The Lost Castle (no jar). YUNG's Bridges (no jar; `mcw-bridges` and `cccbridge` are other mods with no structures). Not verified: that vanilla 1.21.1 ships `processor_list/empty.json`; that no YUNG element applies processors outside its pool-element field (no decompiling).

| Mod | Structures / type | Pool elements: processors | Processor lists | Placement path | Hook |
|---|---|---|---|---|---|
| Better Dungeons | 5: 3 `yungsapi:yung_jigsaw`, `small_nether_dungeon`, `spider_dungeon` (custom) | 287: 286 ref, 1 empty (single_pool 213, yung_single 74) | 12, many `betterdungeons:*` types (spawner, leg, head, candle, banner, chest) + rule | YUNG jigsaw; nether dungeon custom class; spider dungeon Java pieces | Data for jigsaw part; code for spider |
| Better Mineshafts | 13 `bettermineshafts:mineshaft` | no pools | none | Pure Java pieces (`BetterMineshaftPiece`), no templates | Nothing to swap by template; skip or block-level hook |
| Better Strongholds | 1 `yung_jigsaw` | 94 ref (single_pool 77, yung_single 17) | 9: main, rooms/{armoury,grand_library,library_md,mess,portal_room,prison_lg}, statues, terminators | YUNG jigsaw | Data (9 lists) |
| Better Desert Temples | 1 `yung_jigsaw` | 313 ref, all `main` | 1 (`main`, about 25 block-replace processors) | YUNG jigsaw | Data (1 list) |
| Better Jungle Temples | 1 `yung_jigsaw` | 80 ref (`main` 72, `main_waterlog` 8); 3 pool files unparsed | 2 | YUNG jigsaw | Data (2 lists) |
| Better Ocean Monuments | 1 `yung_jigsaw` | 67 ref, all `main` | 1 | YUNG jigsaw | Data (1 list) |
| Better Witch Huts | 2 `yung_jigsaw` | 6: 4 ref (`main`), 2 empty | 1 | YUNG jigsaw | Data; 2 empty elements need the empty trick |
| Better Nether Fortresses | 1 `yung_jigsaw` | 101: 99 ref (`main`), 2 empty; 3 pool files unparsed | 1 | YUNG jigsaw | Data (1 list) |
| Better End Island | 0 | none | none (3 Java processors) | Features + mixins (Spike, EndPlatform, EndGateway); 42 templates placed from Java | Code, likely out of scope |
| YUNG's Extras | 0 | none | none (Java processors) | 73 placed features; `AbstractNbtFeature` places NBT from Java | Code (`StructureTemplate.placeInWorld`) |
| YUNG's API (library) | 0 | n/a | none | Supplies `yungsapi:yung_jigsaw`, `yung_single_element`, `YungJigsawManager`, max-count/feature elements | n/a |
| Dungeons and Taverns 4.4.4 (nova_structures) | 97 `minecraft:jigsaw` (incl. `minecraft:village_taiga`) | 3,876 single_pool + 20 feature + 22 empty-pool: **1,508 empty**, 2,367 ref, 1 inline; 1 pool file unparsed | 35 ids (25 `nova_structures:`, 12 `minecraft:`: illager_manor_*, nether_fortress_generic_degradation(_bridge), creeping_crypt, ruined_town_*, street_jungle/swamp, remnantification). All `rule`, some `protected_blocks`/`capped` | Pure jigsaw. Overrides 52 vanilla-namespace pools (village_jungle/swamp, nether fortress, mansion) | Empty trick or global hook |
| Dungeons and Taverns Ancient City Overhaul v2 | 1 `minecraft:ancient_city` (jigsaw override) | 127 ref, 2 empty, 13 list wrappers (inner elements carry processors) | `minecraft:ancient_city_generic_degradation` (block_rot, rule, protected_blocks); refs start/walls variants too | Jigsaw | Data (override list; pack order matters) |
| Trek B0.6.2 | 139 `minecraft:jigsaw`; overrides vanilla pillager_outpost*, stronghold_big | about 806: **551 empty**, 219 ref, 32 inline, 4 list wrappers (single_pool 507, legacy_single 295, feature 64) | 45 `trek:` ids (stone/mossify_*, crackify_*, combination/*, save/*, village/*, randomise_crop/*, monster_room/*, waystone_*), rule + protected_blocks. Also refs vanilla `street_*`, `zombie_*`, `outpost_rot` | Pure jigsaw; 12 vanilla-ns pools overridden | Empty trick or global hook |
| Additional Structures 6.3.2 | 198 `minecraft:jigsaw`, one per structure | 198, all single_pool and **all empty**, one pool file each | none | Single-element jigsaw pools | Empty trick or global hook |
| Explorify 1.6.6 | 23 `minecraft:jigsaw` (cristellib configs) | 161: 58 empty, 103 ref (single_pool 154, legacy_single 7) | 11 `explorify:*` (tavern, watchtower, mausoleum, ruins_*, guide_post, spiral_*, ...) + vanilla `mossify_*`, `street_plains`; rule, block_age | Jigsaw | Mixed: empty trick/global hook |
| Moog's Voyager Structures 5.1.3 (`mvs`) | 130: 127 `moogs_structures_generic_jigsaw_structure`, 3 nether variant | 226 `moogs_structures:versioned_single_pool_element`: 185 empty, 41 ref | 13 ids: spawners/*, cathedral, ocean_tower, tuff_*, stone_to_diamond, blue_to_water, waterlogging_fix; custom `spawner_randomizing_processor` + rule | Jigsaw via custom structure type; `replace_vanilla.json` | Empty trick or global hook |
| Abridged 2.0.2 | 1 `lithostitched:delegating` wrapping `abridged:bridge` | no pools | 6 `abridged:*` (badlands_mining, oak, pillager_infested, sandstone, stone, tuff); rule, capped, `lithostitched:set_block/condition/block_swap` | Java `BridgeStructure`/`BridgePiece`; list id named in `abridged/bridge_config/**.json` | Data (6 lists) |
| Ribbits 4.1.6 | 1 `yung_jigsaw` | 29 ref, all `ribbits:main` (+1 feature) | 1 (`main`) | YUNG jigsaw | Data (1 list) |
| Friends and Foes 5.0.5 | 4 custom `friendsandfoes:*_structure` (citadel, iceologer_cabin, illusioner_shack, training_grounds) | 60 single_pool: 36 ref, 24 empty | 8 (citadel/{citadel,platform,portal}, iceologer_cabin*, illusioner_*); custom citadel_bottom etc. | Custom types over jigsaw pools; mixin `StructurePoolAccessor` edits pools at runtime | Mixed; verify in game |

## Recommendation

1. **One data lever, verify first:** every `minecraft:empty` element (D&T 1,508, Trek 551, Moogs 185, AS 198, Explorify 58, F&F 24, small counts elsewhere) points at the same registry entry. If vanilla ships `data/minecraft/worldgen/processor_list/empty.json` (believed, unchecked), overriding it with `[exile_core:decor_swap]` covers all of them without touching a pool. Risk: it also hits every vanilla/own use of `empty` and any mod relying on `empty` to preserve decor. Additional Structures has no alternative data path (no lists, no refs).
2. **Per-list data for ref-only mods:** all YUNG mods, Ribbits, Abridged, ACO: override each list id and append decor_swap last, so it sees final blocks. Low risk; mod updates that add lists will skip. Overriding `minecraft:`-namespace lists that D&T/ACO also ship depends on pack order (last wins).
3. **Do not edit pools by data** for D&T (337 pool files), Trek (about 400) or Moogs.
4. **Code hook for completeness:** a mixin on `StructureTemplate.placeInWorld` (or `processBlockInfos`), gated to worldgen placement, handles every template path uniformly, including Java-placed content (YUNG's Extras, Better End Island, spider dungeon, Abridged bridges). NeoForge has no event for it. Better Mineshafts and procedural Java pieces use no templates, so decor_swap cannot reach them.

## Risks
- YUNG `yung_single_element` and custom elements (Moogs `versioned_single_pool_element`) still carry a `processors` field, so list overrides should work; not confirmed by decompiling.
- Mods overriding vanilla ids (D&T 12 lists / 52 pools, Trek 12 pools, ACO) collide on pack order.
- F&F rewrites pools at runtime via mixin; data overrides may be altered.
- Seven pool files failed JSON parsing (Jungle Temples 3, Fortresses 3, D&T 1); counts for those mods may be a little low.
- Counts are elements, not placed pieces; D&T and Trek dominate by volume.
