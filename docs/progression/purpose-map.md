# Content with no purpose: the map

2026-11-30 (blocks, mobs and structures added the same day, #1136). What the pack keeps (not cut, hidden or merged) but nothing uses, grouped by why it lost its purpose, with a
proposed verdict per group under [README.md](README.md) § "Rules every family follows". The full machine list is
[purpose-audit.md](purpose-audit.md), from `tools/progression/check_purpose.py` (rerun after any ledger or recipe change).

## Calls (Ian, 30 Nov)

Group 1 is split by fit, alchemy or Tinkers (#1133); group 2 is done now under #347; group 3 is #1134; groups 4 and 5
are #1135 (hide dev items; check each orphan, cut if no source); the audit grew to blocks, mobs and structures (#1136):
groups 7 to 9 are #1190 to #1193 (and #1226); Ian settled #1192 (a drop or a job in the world) and #1193
(scenery is world dressing).
Recorded in [DESIGN-CALLS.md](DESIGN-CALLS.md) § Content with no purpose.

## How it was found

`check_purpose.py` takes every live, named, non-block item (an `item.` lang name, not cut, hidden or merged) and asks
whether anything gives it a job: an enabled recipe takes it (rules and the data pack applied), it sits in a use tag
(food, tool, armour, curio, bucket, seed), a data file outside the ledger mirror names it (a Tinkers material, a gem,
Core's foods or alchemy roster), or its name says it is held, worn, placed or eaten. A ledger row whose notes start with
`verb:` names a job the data can't show, and the audit skips it (621 ids today; mark more with
`tools/progression/mark_verb.py`). The first pass (30 Nov) flagged 576 items; after the `verb:` rows (#1136) 153 are left,
and the code-given false leads (Simple Hats' hats, CelesTech's chips, the butterflies, Steam 'n' Rails' smokestacks, Ube's
Delight's baking stages, our draught and coating) are gone.

| Why | Items | What it means |
| --- | --- | --- |
| Lost its use to a cut | 31 | its own mod's consumer (gear, vanilla brewing, a smelt) was cut and nothing took over |
| Mob drop nothing uses | 7 | a drop with no recipe, alchemy row or system |
| Found in loot, nothing uses it | 1 | chest-only items with no job |
| Made, nothing uses it | 21 | broken chains, mostly (group 3) |
| Nothing makes, drops or uses it | 93 | dev junk (group 4) and items to check (group 5) |

Since #1136 the audit also covers blocks, mobs and structures (groups 7 to 9 below).

## The map

### 1. Mob drops whose use we cut: give them to alchemy (19 items)

**Done (#1133, 30 Nov):** all 19 have a job and a ledger row naming it; the split and its reasons are in
[DESIGN-CALLS.md](DESIGN-CALLS.md) § "How #1133 split the 19 drops". The table below is the proposal as audited.

Their own mod used them for gear or vanilla potions, both cut (rule 6; brewing became Exile Core flasks). Core's
alchemy roster (`exile_core/exile/alchemy_ingredients/roster.json`, 66 ingredients) still runs on vanilla placeholders
"until the flora, fauna and chemistry threads add the real species and reagents", and the pack wants many brews. Each
drop becomes one roster ingredient with its own path, so the mob it comes from becomes a reason to hunt.

| Item | Mob | Was used for (cut) | Proposed alchemy role |
| --- | --- | --- | --- |
| `alexsmobs:blood_sac` | mosquito | blood sprayer | bleeding, lifesteal |
| `alexsmobs:cockroach_wing` | cockroach | bug pheromones potion | pheromones: insects ignore you |
| `alexsmobs:cockroach_ootheca` | sugar glider gift | (none) | fold into cockroach wing's path, or cut |
| `alexsmobs:dropbear_claw` | dropbear | dropbear flint and steel | ambush: damage from above |
| `alexsmobs:gazelle_horn` | gazelle | animal dictionary | speed, leaping |
| `alexsmobs:serrated_shark_tooth` | shark | shield of the deep, exsanguination | exsanguination |
| `alexsmobs:shark_tooth` | shark | tooth arrows | merge into the serrated tooth, or a bleed reagent |
| `alexsmobs:tarantula_hawk_wing` | tarantula hawk | its elytra | slow fall |
| `alexsmobs:warped_muscle` | warped mosco | hemolymph blaster | strength |
| `alexsmobs:bear_dust` | grizzly (rare) | (none) | sleep, calm |
| `alexsmobs:bone_serpent_tooth` | bone serpent | (none) | fire resistance |
| `alexsmobs:leafcutter_ant_pupa` | ant colony | probably seeds an anthill (code) | check in game: keep with that verb, else an alchemy row |
| `friendsandfoes:crab_claw` | crab | reach potion | reach |
| `friendsandfoes:barnacle_tooth` | barnacle | trident | water breathing |
| `friendsandfoes:penguin_feather` | penguin | (none) | cold resistance |
| `endermanoverhaul:enderman_tooth` | enderman | corrupted blade, shield | blink |
| `enderzoology:withering_dust` | wither cat, witch | (none) | wither |
| `mowziesmobs:naga_fang` | Naga | poison-resist brew, dart, dagger | venom; also the gear family's Venom modifier (asked) |
| `twilightforest:exanimate_essence` | Lich | a travellers' vest modifier | Arcana reagent (its ledger row already asks Core alchemy) |

### 2. Depth materials given their Tinkers verbs (#347, done 30 Nov) (8 items)

Settled: each is a worktable modifier in Exile Tinkers by its verb, and the Otherside's three mobs now drop something
with a job. Heavyweight is Wrecking, corrodent teeth Burrowing, shadow silk Shrouded, abyssal amethyst Abyssal Sight,
resonarium Sonic Ward, sculk bone Echolocation, soul crystal Tinkers' Soulbound; the reinforced echo shard is cut. The
verbs are in [material-roles.md](material-roles.md) and the calls in `DESIGN-CALLS.md` § depths.

### 3. Broken chains: a step is missing (holes, rule 9)

**Done (#1134, 30 Nov):** every item below has a consumer back, a `verb:` row for a use only code shows, or a cut
row; the calls are in [design-calls-sweep-1130.md](design-calls-sweep-1130.md) § "Broken chains, settled". The table is
the proposal as audited.

| Item | What's missing | Proposed |
| --- | --- | --- |
| `create:crushed_raw_aluminum`, `crushed_raw_silver` | the washing or melting step for non-Create metals (asked of materials) | add the wash to nuggets, as Create's own metals have |
| `exile_wilderness:latex` | latex to raw rubber (#54); tapped from Act 0, used by nothing | land #54, or stop tapping until it lands |
| `garnished:boarded_pulp`, `icy_mastic_chunk` | the dishes that took them | restore one dish each, or cut both |
| `mysticalagriculture:*_agglomeratio` (11), `prosperity_seed_base` | the seed infusions that took them | Act 7 seeds: restore the infusions the matrix keeps, cut the rest |
| `petrolsparts:high_friction_compound` | the friction heater (cut) | cut |
| `createbigcannons:nitropowder` | its charges | check the big-charge recipe, else cut |
| `goety:unholy_fabric` | unholy hat and robe (gear, cut) | a prefab, or cut |
| `goety:spent_totem`, `blast_fungus`, `soul_transfer` | totem refill, its uses | check in game; Goety's code may use them |
| `goetydelight:parasitized_warden`, `the_box_of_the_dead`, `gathering_soul_embryos` | dark metal block, pithos, two rituals | restore, or cut with the rituals |
| `neovitae:blood_sweat_and_tears` | its consumer | check, else cut |
| `tide:obsidian_fragment` | obsidian from fragments (cut: finite early) | Act 7: give the recipe back at Act 7, or cut the drop |
| `mowziesmobs:captured_grottol` | grottol to diamond (diamond is Act 6) | gate the smelt at Act 6 |
| `superbwarfare:vehicle_smoke_ammo`, `heavy_ammo`, `rifle_ammo` | the guns that fire them (Act 9) | check against the gun ledger |
| `eternalnether:warped_ender_pearl` | nothing; a second pearl | merge into the pearl (#647) |

### 4. Dev and test items shipping in jars: hide (about 25)

Never meant for players. Add to `c:hidden_from_recipe_viewers` through ledger `hide` rows.

`examplemod:example_item`, `example_block` (inside the EMI for Create Stock jar), `goetydelight:example_item`,
`example_block`, `mowziesmobs:test_structure`, `patchouli:pamphlet`, `test_completion`, `ftblibrary:icon_item`,
`deeperdarker:not_found`, `not_transmittable`, `dampens_vibrations`, `canUse:unknown`, `blockrunner:speedMultiplier`,
`held:two_handed`, `modifiers:*` (8 slot icons), the `*:tooltip1/2` cart icons (animal_cart, hand_cart, plow, reaper,
seed_drill, supply_cart), `exile_compat:snuffed`.

### 5. Unobtainable but kept: find a source or cut (check each)

Nothing makes or drops them in the data, and they aren't code-given as far as the audit can see. Some may be given by
code; each needs one look in game or in the mod's source.

- create_addon: `portable_canon`, `spout_gun` (and lava, water), `potato_turret`, `portable_vault`, `glue_packaging`,
  `neon_tube`, `shematic_chair`, `sturdy_sheet_block`, `slime`
- voidvanguards: `orbital_radio`, `orbital_transponder`
- spiritcompanions: `spirit_bell`, `spirit_canister`, `spirit_collar`
- dnt: `levitation_arrow`, `nausea_arrow`, `wither_arrow`
- tconstruct: `blank_cast`, `flint_shuriken`, `modifier_crystal`, `tool_forge`
- oritech (our fork): `fine_wire`, `machine_plating`
- cgs: `barrel`, `barrel_sturdy`, `iron_sight`; petrolsparts: `assemblage` (and encased)
- crabbersdelight: `arid_flesh`, `soggy_flesh`; naturalist: `cattail`, `cattail_fluff`, `duckweed`
- goety: `howling_soul`, `hurricane_core`, `pure_unholy_blood`, `resilience_lotion`, `soul_energy`, `end_mud_bottle`
- singles: `quark:bottled_cloud`, `apotheosis:vial_of_unnaming`, `twilightforest:cube_talisman`, `four_leaf_clover`,
  `aquamirae:niveis_tear`, `irons_spellbooks:ice_spider_pheromones`, `integrated_aether:keepers_seal`,
  `exile_frontier:housing_ledger`

### 6. False leads: they have a verb (marked, #1136)

The verb lives in code, so each ledger row now names it with a `verb:` note and the audit skips it: Simple Hats' hats
(from hat bags), CelesTech's chips and modules (the implant table), the butterflies and moths (held critters), Steam 'n'
Rails' smokestack and copycat variants, Ube's Delight's baking stages, our draught and coating (filled at the alchemy
bench), the Goety horns, Botania's phantom ink and floral obedience stick, the annotated codex, jar of light, falconry
glove, bee scoop, mortar and pestle, betrothal ring, raid trophy, Tide's baits, CBC's ram rod and machine gun round, the
banking guide, Alex's Caves' cave maps, Create's package and shopping list, the obituary, the keyring, Chisels & Bits'
bags and prints, manure, the garage remote, bunting, the keepsakes (cracked record, seashell) and the boss keys (eye
crystal, heart of the deep, Bluff rod, automaton gear, dragonfly wing).

Not a false lead after all: our survey tools (`survey_chain`, `resonance_theodolite`, `star_chart`, and the brass compass
and sextant the name rule hid) have no recipe at all (#1191).

### 7. Blocks: stations with nothing left to do (#1190)

The block pass lists every recipe type whose recipes are all removed (164 types; most belong to blocks already cut, such
as Ender IO's machines, Neo Vitae's alchemy, the Aether's altar and freezer) and the kept station-like blocks of its mod
whose names match. Checked by hand, three kept stations are idle:

| Block | Its recipes | Where the job went | Proposed |
| --- | --- | --- | --- |
| `brewery:brew_kettle` (and its top) | `brewery:brewing`, 16, all removed | beers ferment in the Brewin' and Chewin' keg | cut, or decor |
| `farm_and_charm:cooking_pan` | `farm_and_charm:pot_cooking`, 25, all removed | the one cooking pot (Farmer's Delight) | cut |
| `meadow:cooking_frame` | `meadow:cooking`, 19, all removed | the one cooking pot | cut |

The other name matches are false: the block keeps another recipe type (the modifier worktable, the fermentation barrel,
the vehicle assembling table) or burns fuel in code (Oritech's generator; the fuel generator itself is cut).

### 8. Mobs with no drop and no job (#1192)

Ian's call (30 Nov): a mob needs a drop or a job in the world (a boss, mount, worker, trader or pollinator, a summon, a
bucket, a system that names it). A bestiary page alone is not a job. 130 live mobs have neither: 121 drop nothing, 9
drop only flagged items (the warped enderman #647, the Naga #1133).

- **Only a bestiary page (67):** mostly Alex's Mobs (31) and Species (9), plus Friends and Foes, Mobs of Mythology,
  Deeper Darker and our own peddler, wanderer and wayfarer. Many have a job in code (taming, riding, a buff, trading,
  mining): check each and mark its `mob:` row `verb:`; the rest get a pack-material drop (alchemy first, as in group 1).
- **Nothing at all (63):** Goety's constructs and summons (24), bosses and minibosses with no drop or boss tag (11:
  Integrated Aether's keepers, Iron's dead king soul and catacomb mobs, Legendary Monsters' ambusher and fractured,
  Twilight Forest's adherent and cubes), workers and critters (Ars' golem, drygmy and weald walkers, Meadow's wooly cow,
  the sea bear, the lioness), and a few oddities. Summons and workers get a `verb:`; bosses get their loot table or boss
  tag; a mob whose mod's job was cut goes with it.

Settled (Ian, 30 Nov): [mob-uses-and-factions.md](../mob-uses-and-factions.md) gives most of them a use: pelts (#1236),
drops (#1237), `verb:` jobs and gildable critters (#1238), and factions with standing (#1239, #1240).

### 9. Structures: scenery and code-built (#1193)

The structure pass follows each structure's jigsaw pools into its NBT pieces and reads the chest tables and spawner mobs
named there. No structure's chest loot went hollow after the cuts. Left:

- **Scenery (182):** pieces with no chest, spawner, map target or job: Additional Structures 124 (logs, bushes, bones,
  cacti, boats, camps), Moog's Voyager 35 (log piles, lanterns, stalls, statues), Trek 7, Dungeons and Taverns 4, 12
  singles. Ian's call (30 Nov): world dressing; they stay as they are.
- **Built in code (4):** `aquamirae:shipwreck`, `goety:wrecked_mansion`, `minecraft:nether_fossil`,
  `twilightforest:swamp_hollow_tree`: the audit can't see inside; check each and mark its row (#1226).
- **Marked `verb:` (#1136):** the Twilight Forest's dark tower and Naga courtyard, the Wroughtnaut's chamber, Better
  Mineshafts, the mesa mineshaft, the beached shipwreck, the AE2 meteorite, our old well, wayside shrine, relay pylon and
  trapper's lodge, Alex's Caves' biome features and the Aether's cloud banks.

## Limits

- Uses that live only in a mod's Java (vanilla brewing mixes, right-click handlers, entity feeding) are invisible to the
  audit; a `verb:` note on the ledger row records one once checked. Group 1's "was used for" comes from the recipes we
  removed.
- The block pass can't tie a recipe type to its block (that lives in each mod's recipe-viewer code), so it matches by
  name; its list of dead types is the starting point, the table in group 7 the checked result.
- A structure built in code has no NBT pieces to read; it lands in "built in code" until its row says what it holds.
- The name heuristics are generous on purpose, so a real gap can hide behind a tool-like name (the survey tools did).
- The audit reads our mods' recipes from the content index, so a recipe added since the last index (#347's modifiers)
  shows only after `tools/progression/regen.sh` re-indexes.
