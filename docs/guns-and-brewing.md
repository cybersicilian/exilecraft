# Guns, gunsmithing and brewing

Ian, 2026-11-29: "Guns, gunsmithing, brewing, all of those should go in and wire into their respective systems." Both
gun mods go in, woven so each has its own job; gunsmithing is diegetic and skeuomorphic, "and thus, build into and
around Tinkers". Beverages (milk and brewed drinks) are fluids and live in the fluid system.

Mods (NeoForge 1.21.1, read from their jars on 2026-11-29):

| Mod | Version | License | Needs | Role |
| --- | --- | --- | --- | --- |
| Iron's Arms 'n Artifice (`irons_artifice`) | 1.21.1-1.2.0 | ARR | Geckolib, Iron's Lib | Hand guns: black powder to clockwork, modifier builds |
| Create: Gunsmithing (`cgs`) | 1.4.9 | GPL-2.0+ | Create, NTGL | Create-driven heavy guns |
| NTGL (`ntgl`) | 3.2.0 | LGPL-2.1+ | Geckolib | CGS's gun runtime |
| Brewin' and Chewin' (`brewinandchewin`) | 4.5.0 | ARR | Farmer's Delight | The keg: fermenting, cheese |

## The gear rule's one exception

All gear is still Tinkers, and guns are the exception only in how they fire. Every gun is **put together from Tinkers
parts on the assembly bench** (Exile Tinkers, #390), and its stats come from those parts. Neither mod's own crafting
recipe for a gun stays.

## One job each

| Job | Owner | Guns | Act |
| --- | --- | --- | --- |
| Black powder hand guns | Iron's Arms | flintlock (pistol), musket | 1 |
| Scatter and repeat | Iron's Arms | blunderbuss, blackpowder revolver | 2 |
| Brass mechanisms | Iron's Arms | six-shooter | 3 |
| Clockwork | Iron's Arms | arquebus (4), clockwork rifle (5) | 4 to 5 |
| Pneumatic | CGS | nailgun (an air tank, filled at a Create compressor or the backtank) | 3 |
| Steam and belts | CGS | gatling (steam engine, drum, belt) | 4 |
| Fire | CGS | blazegun (blaze heat, Act 4's heat level) | 4 |
| Explosive | CGS, Exile Core | launcher and rockets (5); thrown charges, grenade to dynamite (1 to 4, [explosives.md](explosives.md)) | 1 to 5 |

Cut, each with what does its job: CGS flintlock and revolver (Iron's flintlock and revolvers), CGS shotgun and its
drum, pump and barrels (Iron's blunderbuss; scatter is its job), CGS pneumatic hammer and its heads (the Tinkers
warhammer), Iron's cowboy hat and tricorne (gear rule: armor is Tinkers; their reload-on-kill and first-shot verbs
are the Tinkers helmet modifiers Bandolier and Opening Shot, `modifier/GunHats`, #494), NTGL's workbench and example guns.

Materials both mods bring are merged into the pack's: CGS lead, steel, sulfur, niter, guano and charcoal dust into the
pack's `#c:` metals and ChemLib compounds, their ores and worldgen off; CGS's gunpowder recipe off (chemistry's black
powder owns it, `tfmg:mixing/gunpowder`); Iron's `blackpowder` merged into `minecraft:gunpowder`. Bullets and
cartridges stay recipes (Iron's bullets at the workbench; CGS cartridges on Create's sequenced assembly), with pack
metals: copper ball, then lead (Act 2), then steel core (Act 4).

## Gunsmithing: built into and around Tinkers

**Parts** are three new Tinkers tool parts, each made by a process the pack already has:

| Part | Stats it takes | Made by | What it sets |
| --- | --- | --- | --- |
| Barrel | head (any metal) | cast as a blank in the smeltery, then forged and bored at the anvil (#141) | damage, bullet speed, durability |
| Lock | binding | forged small parts; later locks take Create's precision mechanism as a fitting | fire rate, reload, misfire |
| Stock | handle (wood or bone) | carved on the carving block (#403) | spread, recoil, handling |

**Forms.** Each part is forged or carved to a form, the lock's form is the gun's house, the gun is named and
coloured by its parts and grade, and parts (relics from bosses) are the gun loot: [gun-forms.md](gun-forms.md).

**Plans.** The assembly bench already lists the tools a set of laid parts makes, from Tinkers' recipes. Guns add a
second source: data files `data/<ns>/exile_tinkers/gun_plans/<gun>.json` naming the output gun, its parts and any
fittings (Create parts, an air tank, a clockwork component) and their act gate. The bench shows guns among the tools,
the same hammer blows seat them, and the same grade rule applies: (mean of part grades + fit grade) / 2.

**Stats.** The finished gun carries `exile_tinkers:gun_build` (each part's material and grade, and the fit). An adapter
per mod turns it into the gun's numbers:

- Iron's Arms: a `ComposeShotEvent` listener (its public API) scales damage, bullet speed, spread, fire rate and
  reload from the build. Per stack, so two guns never mix.
- CGS: the build is written into the stack's NTGL `weapon_component` `Gun` override (General damage, rate, spread,
  reload) when the gun is made or changed.

Material traits come along: the barrel's material trait is the gun's (a material's signature verb, per
[material roles](progression/material-roles.md)). Guns wear and are repaired at the vise with their barrel's metal (#491, `gunsmith/GunWear`, rules `GunWear`): a
built gun holds as many shots as its barrel's Tinkers head durability (at least 50) and shows it as a durability bar;
worn through, it jams on every pull until an ingot of the barrel's metal is laid on it in the vise and struck in, each
ingot mending a quarter. A Rough lock misfires 15% of pulls; Plain or better never does. A misfire clicks and smokes.

**The gunsmith's vise** is where a gun is modified. No menus: Iron's G-key menu is turned off (its packet is refused
server-side and its key unbound), and every CGS gun's `modules.attachmentScreen` is false.

- Use a gun on the vise to clamp it; it lies in the jaws.
- Use a modifier (Iron's) or an attachment (CGS) on the clamped gun to lay it in place, then strike with a hammer to
  seat it. A modifier takes one of the gun's slots (Iron's `GunContainer`; NTGL `WeaponStateHelper.setAttachments`).
- Sneak with an empty hand to take the last one off; use with an empty hand to unclamp.
- Seating trains Smithing; firing trains Archery (renamed in its text to bows, crossbows and firearms).

Reload (R) goes through contextual keys: it is reload only while holding a gun. Iron's modifiers are gated by act
through their recipes; its Illificer joins the raids and patrols as it ships, and Legends' invasions take it as a
gunner (follow-up).

## Brewing

The keg (Brewin' and Chewin') is the pack's fermenter for drinks, cheese and preserves:

- **Recipes** use pack ingredients; its keg is Act 1 (planks and copper bands, Construction), the heating cask moves to
  Act 4 (blaze heat), the ice crate stays Act 1.
- **Heat**: the keg counts `#farmersdelight:heat_sources` around it; Exile Core's lit campfires, forges and kilns join
  that tag, so a brewer's fire sets the temperature.
- **Food**: every drink and cheese gets a row in Exile Core's food tables (calories, group, spoilage). A filled keg is
  sealed storage (it keeps its contents when broken). Fermenting trains Cooking. Intoxication's saturation block is moot
  (the pack sets vanilla saturation to zero), and Tipsy stays as the small buff and balance cost the Alchemy tab gives ale.
- **The keg is used by hand, with no screen (#498).** Lay ingredients in one at a time (any held item goes to its
  four inputs), fill its base from a bucket, pour a drink from the tap into a held mug or bottle (the mod's own tap),
  and take finished goods, or the last ingredient back, with an empty hand. Exile Core's `world/HandFed` does it
  through the keg's own item and fluid capabilities (`KegHandUseMixin` replaces the call that opened the menu), so any
  other container can be used the same way.

## Beverages are fluids

Every drink is a fluid first and an item only when it is served. One table, `data/exile_core/exile/beverages/*.json`,
pairs each drink item with its fluid, its serving in mB and its container. From it come:

- Create filling (spout: fluid + empty container into the drink) and emptying (drink into fluid + container) recipes,
  so tanks, pipes, spouts and basins all move drinks.
- Keg pouring recipes, so a keg serves the same amount a spout fills.

Fluids that exist are reused: milk (`minecraft:milk`, Create's), Brewin' and Chewin's 16 drinks, Create Cafe's teas and
coffees, Dreams and Desires' milkshakes, Garnished's cider and sweet tea. Exile Core registers the three that have
none: melon juice, hot cocoa and herb tea. Farmer's Delight's apple cider fills from Garnished's cider fluid (one cider).
