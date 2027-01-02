# Superb Warfare, for base defence

Ian, 2026-11-29: "add superb warfare oriented around base defense (things like the perk system though you'll want to
absorb into other things)". His calls the same day: keep every vehicle but late; keep all four defence groups
(fortifications, traps, crewed guns, self-aiming towers); every perk becomes a gun modifier at the gunsmith's vise.
Then held to the pack's content rules (`progression/README.md`, Rules every family follows), which cut the pieces
that repeat ours; the calls are in [DESIGN-CALLS.md](progression/DESIGN-CALLS.md#warfare).

Mod: Superb Warfare (`superbwarfare`) 0.8.9.2-hotfix, GPL-3.0, NeoForge 1.21.1. Needs Kotlin for Forge (already in the
pack); bundles Simple Bedrock Model, Rhino, and its own copies of GeckoLib, Curios, Cloth Config, Flywheel and Ponder
(the pack's newer ones win). Incompatible with the GeckoLib/Iris animation fix (not in the pack).

The [production ledger](progression/ledger/warfare.csv) lists the retained roster. Recipe overrides live in
`datapacks/exile-progression/data/superbwarfare/recipe/`. Run `python3 tools/progression/check_warfare.py SBW_JAR`
against the pinned jar to check the roster, ingredients, aircraft and emplacement frames.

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

## Building Vehicles

Fit a crafting stump between an iron block and a glass pane. Set three iron ingots above them and three steel ingots
below to make the Vehicle Assembling Table. Carry the parts when you open the table. It draws from your inventory
and drops the packed vehicle at the table. Make small battery packs with four lithium ingots, four copper plates,
eight glass panes and four Cinnabar Dust. The Sintering Furnace supplies carbide for large propellers and heavy
armament modules. Use one wooden chest for the pickup and four for the truck.

## Emplacement Frames

Lay each layer from the bottom up, facing south as drawn. Each diagram shows layers left to right, with north at the top. Dots mark open cells. Rotate the whole plan to face another direction.
Build on solid ground. Carry the listed parts and strike the center steel block with a forming hammer. The frame becomes the emplacement
in place. Leave space around it for the crew and gun. A missing part or blocked site leaves the frame intact.

| Frame | Parts to Carry | Supply |
| --- | --- | --- |
| Mortar | Barrel, bipod and base plate | Mortar shells |
| Type-63 | Twelve mortar barrels and two wheels | Medium rockets |
| TOW | Deployer, mortar barrel, artillery indicator and bipod | Medium Anti Ground Missiles |
| H/PJ-11 CIWS | Cannon core, nine small battery packs, motor and content observer | Small Caliber Armor Piercing Shells |
| Wave-Force Tower | Nine laser units, 18 small battery packs and a motor | FE |
| Annihilator | 32 laser units and 36 small battery packs | FE |

Press the carbide blocks from Sintering Furnace ingots. Make the laser units at the Grand Assembly Table.

### Mortar

C = Steel Block (strike here) · I = Iron Block · B = Iron Bars

    I.I    .B.
    .C.    .B.
    I.I    ...

### Type-63

C = Steel Block (strike here) · S = Steel Block · B = Iron Bars

    S.S    BBB    BBB
    .C.    B.B    BBB
    S.S    BBB    ...

### TOW

C = Steel Block (strike here) · I = Iron Block · B = Iron Bars · G = Glass

    I.I    .G.
    .C.    BBB
    I.I    ...

### H/PJ-11 CIWS

C = Steel Block (strike here) · S = Steel Block · B = Iron Bars · G = Glass · L = Lightning Rod

    .S.    .G.    .L.
    SCS    BSB    .G.
    .S.    .B.    ...

### Wave-Force Tower

C = Steel Block (strike here) · S = Steel Block · G = Glass · K = Cemented Carbide Block · L = Lightning Rod · R = Redstone Block

    SSS    .K.    .L.    ...
    SCS    SRS    GRG    .G.
    SSS    .K.    .L.    ...

### Annihilator

C = Steel Block (strike here) · S = Steel Block · G = Glass · K = Cemented Carbide Block

    S.S.S    ..K..    ..G..    .....
    SSSSS    .SSS.    ..S..    ..G..
    SSCSS    .KSK.    ..S..    ..G..
    SSSSS    .SSS.    ..S..    .....
    S.S.S    .....    .....    .....

## Piloting

Fly from the pilot seat of a plane, helicopter or airship to earn Piloting experience every 50 m. Passengers train
Hitchhiking. Higher Piloting reduces engine draw. Hold a compass in flight for altitude at level 20, heading at 45,
horizontal speed at 70 and vertical speed at 99.

## Asphalt Paver

Fit a chute between steel plates, a Road Tamper between wheels, and an Oritech motor between Mechanical Rollers.
Place the paver on clear ground. Mix gravel, sand and heavy oil in a heated basin for asphalt. Use asphalt blocks on
the parked paver to fill its 256-block hopper. Mount with an empty hand. Drive forward to lay three tiles across
the lane, one block per tile. Reverse to reposition. Sneak-use the parked vehicle with an empty hand to recover
the paver and remaining asphalt. Walk the road with a Via Romana charting map to chart it.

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

### Crafting Vise Fittings

Make the vise on a stump. Stand two iron plates over two iron rods, with an iron block between
the rods and three smooth stone slabs across the foot. A press makes the plates. File or roll the rods.
Build the fittings at a workbench. The layouts fit a 3×3 grid.

| Socket | Layout | Example |
| --- | --- | --- |
| Ammo | Cap above powder, side plates and foil underneath | Water Essence, bronze plates and copper foil give Aqua Round its underwater use. |
| Damage | Bind the focus on both sides over a two-part stem | The Magnificent Howl stem ends in a Rune of Wrath. The Goat Horn sits between two lengths of gold wire. |
| Function | A spring between two side pieces, the working part above and its seat below | Field Doctor holds a golden apple over two bandages and a steel spring, seated on a silver plate. |

A fitting's rarest required part sets its earliest Act. For Vorpal, the Soul Brazier makes an echo
shard in Act 5 from amethyst, a goat horn and grave dust. The ancient city route opens later.

### How Perks Are Built (#609)

- **One item per perk, data on the gun.** A perk is an Exile Tinkers item (`gunsmith/GunPerk`, `GunPerks`), not an
  Iron's `ModifierItem` or an NTGL attachment. Its id goes on the gun's custom data (`exile_tinkers_perks`). This means
  one perk works on Iron's Arms and Create: Gunsmithing guns alike, and neither mod's own slots are taken.
  - It is seated at the gunsmith's vise, or in the field with Field Strip: `GunPerks` is one more `ItemFitter`, and it
    handles any gun a `GunAdapter` handles.
  - There is one perk of each kind per gun (ammo, function, damage), as in Superb Warfare.
  - The vise takes a gun's own fittings out before its perks.
- **Where a perk acts.** A round's damage is changed where it lands, on `LivingIncomingDamageEvent`.
  - The round is the damage source's direct entity. `Gunsmith.firedFrom(round)` asks each adapter for the gun it came
    from: Iron's `Bullet.getProfile().itemStack()`, or NTGL's `ProjectileEntity.getWeapon()`.
  - Then each perk on that gun multiplies the hit by `GunPerk.damage`.
  - Built so far: Silver Round, JHP Round, Monster Hunter, Head Seeker (headshot), Kill Clip (on-kill); then Riot
    Round, Aqua Round, Vorpal, Gutshot Straight, Killing Tally, Target Lock, Heal Clip and Subsistence; then
    Desperado, High Impact Reserves, Fair Means, Fourth Time's the Charm and Field Doctor; then Firefly (a headshot
    sets the target alight 3 s) and Magnificent Howl (a kill gives the shooter and players within 8 blocks Strength I
    for 5 s). Both are default readings, Ian may overrule (docs/progression/DESIGN-CALLS.md).
    Last, Brain Storm (rounds x1.25 for 3 s after a headshot), the bayonet pair Cast No Shadows (a blow with the gun
    in hand on a target not facing you x1.5) and One-Two Punch (a blow makes rounds x1.3 for 3 s), and the machine
    pair Turbocharger (gatling only, NTGL rate / 1.25) and Powerful Cooler (blazegun only, reload x0.6): 25 in all.
  - Shot perks (`GunPerk.shot`: Desperado's fire rate after a kill, High Impact Reserves' last round) are
    `GunForm.Effect`s joined to the forms' and hats' in `ShotMemory.effects(shooter, gun, build)`, so both gun mods'
    per-shot paths read them. None holds at idle, so none is baked into a build. NTGL reads fire rate at build time,
    so Desperado works on Iron's Arms guns only.
  - High Impact Reserves is the magazine's last round (`When.LAST_ROUND`), not Superb Warfare's last third: the shot
    knows rounds left but not the magazine's size. Field Doctor cancels a round's hit on another player and heals them.
  - A perk may also act on a landed round (`GunPerk.onHit`: Riot's slowness and weakness) or on a kill
    (`GunPerk.onKill`: Heal Clip's heal, Subsistence's refill through `GunAdapter.refill` on the gun in hand).
  - The hit carries the shooter's runs: kills in the open kill window (renewed by each kill with any perked gun) and
    hits in a row on one target (2 s between hits), read by Killing Tally and Target Lock.
- **Create: Gunsmithing side.** Nothing per mod is needed beyond `firedFrom`, so NTGL's config override and attachments
  are left alone.
  - Perks that change the gun rather than the hit (fire rate, reload, magazine) go through the same per-shot path the
    forms use: Iron's `ComposeShotEvent` and NTGL's round-join hook in `NtglGuns.perShot`.
  - A new adapter method `perShot(shooter, gun)` returns the perks' changes, with no new hook per mod.
- **Headshots and body shots** (Head Seeker, Brain Storm, Gutshot Straight, Fourth Time's the Charm, Firefly): judge
  the round's height where it hits.
  - In the damage event, the round's Y is compared with the target's box. A hit at or above `eyeY - 0.25` is a
    headshot; one between 30% and 70% of the box height is a gut shot.
  - This works the same for both mods, because both rounds are entities at the impact point.
  - NTGL's own headshot flag is not used, since Iron's has none.
- **On-kill perks** (Kill Clip, Killing Tally, Desperado, Magnificent Howl, Subsistence, Heal Clip):
  - A `LivingDeathEvent` whose source's direct entity is a round gives the gun through `firedFrom`, and the killer is
    the source's entity.
  - Short-lived states (Kill Clip's damage window, Killing Tally's stacks) live on the shooter in `ShotMemory`, which
    already holds per-shooter timing for the forms. They are read back in the damage event, or at per-shot for rate
    and reload.
  - Refills use `GunAdapter.refill`, which the Bandolier already uses.
- **Bayonet and machine perks:** a blow whose direct entity is the attacker, with a perked gun in the main hand, is
  weighed only by the perks in `GunPerk.MELEE`. Turbocharger and Powerful Cooler seat only on their gun
  (`GunPerk.ONLY_ON`); seating or taking out any perk calls `GunAdapter.perksChanged`, and NTGL rewrites the gun's
  override from its build (or base config) with their rate and reload.

## Config (`pack/config/superbwarfare-server.toml`)

- Explosions break no blocks (`explosion_destroy` false, `allow_projectile_destroy_blocks` false), and vehicles crush
  only soft blocks: your own mortar, claymores and tanks never breach your wall. Raiders' sappers still dig (Legends).
- The charging station relays grid and battery FE. Exile Core excludes food and fuel from the input and suppresses residual generation (Superb Warfare clamps its config to 1 FE/t); projectiles and vehicles load no chunks.
- Mines spare friends (`friendly_mines` true).
- No mobs with guns, no Beast Senpai, no Steel Coil (`spawn_mob_with_guns`, `spawn_senpai`, `spawn_steel_coil`
  false); mobs drop no ammo boxes (`drop_ammo_box` false).

## Known limits

- The config's section and key names were read from the jar, not from a generated file; boot test deferred to #632.
- The towers fire at hostile mobs. The IFF does not change their aim: in the jar it only marks teammates on screen
  (#2960), and a party is a vanilla team (`PartyTeams`, #3013), so it marks the party. Their numbers (the CIWS's 1,200 rounds a minute,
  the Wave-Force's 350 damage) are Superb Warfare's and not yet tuned to the act's mobs (#610).
- Superb Warfare's own turret logic is separate from the turret core: its towers do not read the ammo stores (they
  run on FE, or shells loaded by hand or through its item interface).
