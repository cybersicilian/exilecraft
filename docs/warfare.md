# Superb Warfare, for base defence

Ian, 2026-11-29: "add superb warfare oriented around base defense (things like the perk system though you'll want to
absorb into other things)". His calls the same day: keep every vehicle but late; keep all four defence groups
(fortifications, traps, crewed guns, self-aiming towers); every perk becomes a gun modifier at the gunsmith's vise.
Then held to the pack's content rules (`progression/README.md`, Rules every family follows), which cut the pieces
that repeat ours; the calls are in [DESIGN-CALLS.md](progression/DESIGN-CALLS.md#warfare).

Mod: Superb Warfare (`superbwarfare`) 0.8.9.2-hotfix, GPL-3.0, NeoForge 1.21.1. Needs Kotlin for Forge (already in the
pack); bundles Simple Bedrock Model, Rhino, and its own copies of GeckoLib, Curios, Cloth Config, Flywheel and Ponder
(the pack's newer ones win). Incompatible with the GeckoLib/Iris animation fix (not in the pack).

Ledger: `docs/progression/ledger/warfare.csv`, written with the data pack by
`tools/progression/generators/warfare/warfare_gen.py SBW_JAR` (it owns `datapacks/exile-progression/data/superbwarfare/`).

## Where it sits

It is the base-defence ladder's heavy half. The turret core (`ammo-and-turrets.md`) and CBC fire control are the
pack's own; Superb Warfare adds what they do not: field fortifications, traps, indirect fire, and towers that run on
power instead of ammunition. Each piece answers a threat from [invasions-and-defense.md](invasions-and-defense.md).

| Act | Piece | Verb | Answers |
| --- | --- | --- | --- |
| 1 | Barbed wire | Slows and cuts on the approach | Fighters: makes the killing ground |
| 3 | Sandbags | Soak blasts (resistance 20, stone bricks 6) | The Undermining's charges |
| 3 | Dragon teeth | Blast-proof obstacle that stops big bodies, not people | Ravagers, charges at the gate |
| 3 | Claymore | Directional tripwire mine | The gate, a breach |
| 3 | C4 and detonator | A remote blast that spares the wall | Raiders massed at the wall |
| 4 | Mortar | Indirect fire over the wall, aimed with the artillery indicator | Massed fighters outside, bombards (Act 8) |
| 4 | Type-63 rocket battery | A salvo saturates one spot | Waves forming up |
| 4 | M18 smoke | Hides a sortie from turrets and mobs | Getting out and back |
| 5 | TOW launcher | Wire-guided missile | One big target (a boss, a ravager) |
| 5 | Drone | Scouts beyond the wall | The herald's side, a sapper's tunnel mouth |
| 7 | H/PJ-11 CIWS | Shoots down incoming fire: missiles, bombs, fireballs, wither skulls | The Cinder Host's fire, the Starfall bombards' shells |
| 7 | IFF, charging station | Marks your party on screen (a party is a vanilla team, #3013; towers do not read it, #2960); FE relayed to towers and vehicles | Running the towers |
| 9 | Wave-Force tower | Self-aiming area blast on FE | Reach incursions |
| 9-10 | Every vehicle | Armed sorties, the war engines' tier | Starfall Muster and later |
| 10 | Annihilator | Crewed energy cannon | The Last Muster |

Emplacements and vehicles are built on its **vehicle assembling table** (Act 4, steel). Every one of its recipes
loses its blueprint; its metals are picked by role (material-roles.md), and its act is held by Engineering's level at
the table. Land vehicles, boats and light aircraft are Act 9; tanks, attack aircraft, the AC-130,
the Kirov and the self-propelled guns are Act 10.

## Cut, and what does the job

| Cut | Replaced by |
| --- | --- |
| Its 40 hand guns, their blueprints, blueprint research table, data chips, research modules, material packs and gun parts | Iron's Arms and Create: Gunsmithing, put together on the Tinkers assembly bench |
| Ammunition only hand guns used (handgun, shotgun, sniper, RPG, Javelin, 40mm launcher's own) | Iron's and CGS rounds. Rifle and heavy ammo stay: vehicles fire them |
| Perk items, perk chips and the reforge table | Gun modifiers at the vise (below) |
| Mk42, Mle1934 and BL-132 naval guns | Create Big Cannons with Exile fire control |
| TM-62, PTKM-1R and BLU-43 anti-tank mines | The claymore (no raider drives a vehicle) |
| Its grenades and lunge mine | Exile Core clay grenade ([explosives.md](explosives.md)) |
| Its tools, swords, hammers, armor, goggles and parachute | Tinkers (gear rule), the accessory pool |
| Its medical kit | First Aid and the medic role |
| Its biogas generator | The pack's power |
| Laser tower | Guardian Beam Defense's turrets (a self-aiming beam with no ammunition) |
| Entry Denial Device | The claymore |
| FuMO25 fire-control radar | Exile fire control (CBC) and the artillery indicator |
| Its motors | Crafts and Additions' electric motor; Oritech's motor (nickel) for the large one |
| Medium and large battery packs | The small pack, 9 and 36 of them |
| Galena, scheelite and silver ores; its lead, steel, silver and tungsten | The pack's ores and metals (Almost Unified) |
| Cemented carbide | Kept: tungsten dust and iron, blasted (Act 9); only its armor and towers use it |
| Its mobs (Beast Senpai, Steel Coil), mobs spawning with guns, chest loot | Nothing; Legends' raid roles take gunners |

Recipe swaps, each metal by its role: Create's precision mechanism (brass) for its gun actions and material packs, the
mortar barrel for a gun barrel, copper for the detonator's plastic (a switch) and brass for the monitor's and drone's
(instruments), lead for the battery packs' iron (lead-acid) and the CIWS shells' tungsten (mass), steel for the AP
warhead's tungsten, cemented carbide for the Annihilator's netherite (armor). The TOW round is a warhead, a seeker and a missile engine (it was a converted
Javelin missile).

## Perks become vise modifiers

Superb Warfare's perks are seated in a gun at its reforge table. Here they become modifiers seated at the gunsmith's
vise, the same way Iron's Arms' are, so one gun has one place where it is changed. Where Iron's Arms already has the
modifier, the perk is that one; the rest are new, made by Exile Tinkers and seated like the others (#609).

| Perk | Becomes | Act |
| --- | --- | --- |
| Incendiary, Phosphorus Flame | Iron's Incendiary Tip | 2 |
| Poisonous | Iron's Venom Capsule | 3 |
| Blade | Iron's Bloodletting Tip | 4 |
| AP | Iron's Steel Core | 4 |
| Explosive | Iron's Breaching Shell | 4 |
| Micro Missile | Iron's Antigravity Powder | 1 |
| Silver | New: Silver Round, more damage to undead (silver, Act 2) | 2 |
| Riot | New: Riot Round, slows and weakens, more damage to illagers (the Hollowed) | 1 |
| Monster Hunter | New: more damage to monsters | 2 |
| Aqua | New: no drag underwater, more damage to water mobs | 3 |
| JHP | New: more damage to the unarmored, falling off with armor | 2 |
| Vorpal | New: more damage to bosses | 5 |
| Kill Clip, Killing Tally, Desperado, Magnificent Howl | New: one modifier each, damage or fire rate after kills | 3-6 |
| Head Seeker, Brain Storm, Gutshot Straight, Fourth Time's the Charm, Firefly | New: aimed-shot modifiers (headshot and body-shot rewards) | 3-6 |
| High Impact Reserves, Target Lock, Fair Means | New: damage by magazine, by time on target, by second hit | 3-5 |
| Subsistence, Heal Clip, Field Doctor | New: reload or heal on kills, heal allies | 3-5 |
| Cast No Shadows, One-Two Punch | New: the bayonet and blunderbuss's melee links | 4 |
| Turbocharger, Powerful Cooler | New: CGS gatling and blazegun wind-up and heat | 4 |
| Backpack Linked Magazine | Cut: the worn ammo slots already feed guns | |
| Regeneration, Volt Overload, Longer Wire | Cut: energy guns and the taser are cut | |
| Phase Penetrating, BEAST | Cut: shooting through walls is unfair; BEAST is a joke item | |
| Eager Edge | Cut: dashing is ParCool's | |

## Config (`pack/config/superbwarfare-server.toml`)

- Explosions break no blocks (`explosion_destroy` false, `allow_projectile_destroy_blocks` false), and vehicles crush
  only soft blocks: your own mortar, claymores and tanks never breach your wall. Raiders' sappers still dig (Legends).
- The charging station burns no fuel (`charging_station_generate_speed` 0); projectiles and vehicles load no chunks.
- Mines spare friends (`friendly_mines` true).
- No mobs with guns, no Beast Senpai, no Steel Coil (`spawn_mob_with_guns`, `spawn_senpai`, `spawn_steel_coil`
  false); mobs drop no ammo boxes (`drop_ammo_box` false).

## Known limits

- The act of an emplacement or vehicle is held by Engineering's level at the assembling table; whether Exile Core's
  gate reads `superbwarfare:vehicle_assembling` recipes is unchecked (#610). Without it, the parts hold them: Oritech's
  motor (Act 7) and cemented carbide (Act 9).
- The config's section and key names were read from the jar, not from a generated file; boot test deferred to #632.
- The towers fire at hostile mobs. The IFF does not change their aim: in the jar it only marks teammates on screen
  (#2960), and a party is a vanilla team (`PartyTeams`, #3013), so it marks the party. Their numbers (the CIWS's 1,200 rounds a minute,
  the Wave-Force's 350 damage) are Superb Warfare's and not yet tuned to the act's mobs (#610).
- Superb Warfare's own turret logic is separate from the turret core: its towers do not read the ammo stores (they
  run on FE, or shells loaded by hand or through its item interface).
