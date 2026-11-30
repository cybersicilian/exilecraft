# Content with no purpose: the map

2026-11-30. What the pack keeps (not cut, hidden or merged) but nothing uses, grouped by why it lost its purpose, with a
proposed verdict per group under [README.md](README.md) § "Rules every family follows". The full machine list is
[purpose-audit.md](purpose-audit.md), from `tools/progression/check_purpose.py` (rerun after any ledger or recipe change).

## Calls (Ian, 30 Nov)

Group 1 is split by fit, alchemy or Tinkers (#1133); group 2 is done now under #347; group 3 is #1134; groups 4 and 5
are #1135 (hide dev items; check each orphan, cut if no source); the audit grows to blocks, mobs and structures (#1136).
Recorded in [DESIGN-CALLS.md](DESIGN-CALLS.md) § Content with no purpose.

## How it was found

`check_purpose.py` takes every live, named, non-block item (8,680 after the ledger's cuts, hides and merges) and asks
whether anything gives it a job: an enabled recipe takes it (rules and the data pack applied), it sits in a use tag
(food, tool, armour, curio, bucket, seed), a data file outside the ledger mirror names it (a Tinkers material, a gem,
Core's foods or alchemy roster), or its name says it is held, worn, placed or eaten. 576 items are left. Placed blocks
are out of scope: a block's use is being placed. Mobs still fight and fill the world; the audit only asks what they drop.

| Why | Items | What it means |
| --- | --- | --- |
| Lost its use to a cut | 33 | its own mod's consumer (gear, vanilla brewing, a smelt) was cut and nothing took over |
| Mob drop nothing uses | 10 | a drop with no recipe, alchemy row or system |
| Found in loot, nothing uses it | 6 | chest-only items with no job |
| Made, nothing uses it | 43 | a recipe makes it; most are tools that work in hand (false leads), the rest are broken chains |
| Nothing makes, drops or uses it | 484 | mostly items given by code (hat bags, implant tables, our flasks); the rest is dev junk or real gaps |

12 mobs drop nothing but these items (dropbear, leafcutter ant queen, naga, Bluff, crab, penguin, barnacle, dragonfly,
warped enderman, and the Otherside's stalker, sludge and shattered).

## The map

### 1. Mob drops whose use we cut: give them to alchemy (19 items)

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

### 2. Depth materials waiting on the Tinkers table (#347) (8 items)

Each is a "Tinkers material candidate" in the ledger. Until #347 gives them a material, trait or modifier they are
loot with no job, and the Otherside's three mobs drop only these.

`alexscaves:corrodent_teeth`, `alexscaves:heavyweight`, `alexscaves:shadow_silk`, `aquamirae:abyssal_amethyst`,
`deeperdarker:resonarium`, `deeperdarker:sculk_bone`, `deeperdarker:soul_crystal`, `deeperdarker:reinforced_echo_shard`.

Proposed: one material or modifier each, by its signature verb (rule 11): heavyweight weight and knockback, corrodent
burrowing, shadow silk darkness and stealth, resonarium sound, soul crystal souls. Whatever #347 can't place, cut.

### 3. Broken chains: a step is missing (holes, rule 9)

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

### 6. False leads: they have a verb (no change)

The audit flags these because the verb lives in code; each ledger row should name it so the next audit skips it.

- Code-given: Simple Hats' 203 hats (from hat bags), CelesTech's 42 chips and modules (the implant table), our survey
  tools and flasks (`exile_core:coating`, `draught`, `star_chart`, `survey_chain`, `resonance_theodolite`), the raid
  trophy, Alex's Caves' cave maps.
- Used in hand: the Goety horns, hat bags, Botania's phantom ink and floral obedience stick, the annotated codex, jar of
  light, the falconry glove, Complicated Bees' scoop, the mortar and pestle, the betrothal ring, Tide's void baits, CBC's
  ram rod and machine gun round, music discs, `numismatics:banking_guide`.
- Keepsakes kept on purpose: `butterflies:butterfly_zhuangzi`, `butterfly_net_burnt`, `botania:the_pinkinator`,
  `beachparty:seashell`, `aquamirae:cracked_record`.
- Boss keys: `legendary_monsters:eye_crystal`, `deeperdarker:heart_of_the_deep`, `mowziesmobs:bluff_rod` (the
  Sculptor's trade), `mobs_of_mythology:gear` (tames an automaton), `crittersandcompanions:dragonfly_wing` (tames the
  jumping spider).

## Limits

- Uses that live only in a mod's Java (vanilla brewing mixes, right-click handlers, entity feeding) are invisible to the
  audit; that is why group 6 exists. Group 1's "was used for" comes from the recipes we removed.
- Blocks, mobs, structures and mechanics are not audited for purpose here; mobs appear only through their drops.
- The name heuristics are generous on purpose, so a real gap can hide behind a tool-like name (a `*_card` nothing reads).
