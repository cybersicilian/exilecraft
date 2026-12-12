# System: combat and weapons (guns, Tinkers, explosives, accessories, implants)

Owner lane: s-combat (2026-12-11; continued 2026-12-12: about 72% -> 78%). Plan rows: `docs/progression/plan-100.csv`, Kind=System, this Item (52% when the
push began).

## What it is

How the player fights and what they fight with.

- **Archetypes** ([combat-classes.md](../progression/combat-classes.md)): melee, ranged, magic and summoning, with the
  Rogue, Healer, Bard and Sentinel roles; no class pick, you are what you hold. Fight skills: Warrior, Sentinel,
  Archery, Gunnery, Channeling, Throwing, Siegecraft.
- **Weapons are Tinkers** (Exile Tinkers, `mods/exile-tinkers`): the class tool types (sling, quarterstaff, mace,
  throwing knife, chakram, whips, flail, repeater), trophy parts per boss, prefabs and legendaries. Materials and the
  anvil belong to the forging lane ([forging.md](forging.md)).
- **Guns** ([guns-and-brewing.md](../guns-and-brewing.md), [gun-forms.md](../gun-forms.md)): Iron's Arms and Create:
  Gunsmithing guns put together from Tinkers barrel, lock and stock on the assembly bench; houses, forms and relics;
  modifiers at the vise. **Ammo and turrets** ([ammo-and-turrets.md](../ammo-and-turrets.md)): worn ammo slots, ammo
  stores, charge cells, the arrow turret and fire control on Create Big Cannons. Superb Warfare for base defence, its
  perks as vise modifiers (`docs/warfare.md`).
- **Explosives** ([explosives.md](../explosives.md)): thirteen thrown charges, casings, black powder by ratio,
  Siegecraft's Fuse Lore and Mines (Exile Core `explosive/`).
- **Accessories** ([accessories.md](../accessories.md)): one generic pool of 3 to 6 slots, back, spellbook, shield, ammo
  and kind slots; affixes, combinations, class accessories.
- **Implants** ([implants.md](../implants.md)): Core's per-part implant slots scaled by limb health, the frame, the
  mirror; CelesTech's implants read Core's body.
- **Moves**: the one dodge (Monster Expansion's roll, Agility-gated, stamina cost, #325/#1474), parry windows.

Not this lane: bosses and their fights, the loot rework and heirloom stats (#3287), Avaritia/Draconic gear (#3244-#3246,
Antigravity), Tinkers materials, forging and gems (forging lane), skills' perk tally (skills lane).

## 100% means

| # | Outcome | Status |
| --- | --- | --- |
| 1 | Every archetype has a weapon form or trophy part every third act; class tool types, trophy parts and class accessories built (#542, #2488, #543, #2985) | Built (issues closed), not compiled or seen. Class accessories' 16 px sprites owed (**Art**, after Dec 15) |
| 2 | Guns: bench assembly from Tinkers parts, houses, forms, relics, form sprites (#727, #728) | Built, not seen. **Ian's build**: build a gun at the vise, fire each ammo kind and a turret in a client (#2489) |
| 3 | Superb Warfare perks as vise modifiers (#609) | All 25 kept perks built (44faaaf8, 65c6904a, 1136ad02, 8f58a846, 15fcb619 and the last slice), uncompiled; #609 closed. **Art**: 25 perk sprites queued (docs/art/queue.json `gun-perks`, after Dec 15). **Ian's build**: seat and fire them (#2489) |
| 4 | Ammo slots, ammo stores, charge cells, turrets, fire control, turret cards (#460, #1173, #1924) | Built, not seen. **Ian's build** (#2489) |
| 5 | Explosives: thirteen charges, casings, black powder, Fuse Lore, Mines, GameTests (#1956, #1957) | Built, not compiled. Left for later: Fuse Sight, Snip, Hot Potato, wired trigger, Defuse/Breaching/Undermine (need raiders' charges) |
| 6 | Accessories: one pool, kind slots, worn shield, affixes, combinations | Built. Boot log shows Curios "slot type not registered" errors for `curio` and the cut per-kind slots with the Accessories compat layer on (#3317): **Ian's client look** that the pool shows and takes a ring |
| 7 | Implants: Core slots, frame, mirror, CelesTech on Core's body (#240, #939, #2967) | Ian's call "CelesTech" done (995bff53): Core's placeholders cut; mana rides on three CelesTech families (#2990). Frame pool slots by the HUD lane (c2831026). Open: Core's per-part slots and the mirror now hold nothing (#3389, agent default: route them to CelesTech). Uncompiled |
| 8 | The one dodge: roll gated by Agility, costs stamina (#3259) | Landed, not compiled. **Ian's build**: three OneDodge GameTests (#3259) |
| 9 | Celestisynth's eight weapons as Tinkers prefabs (#1454) | Built, uncompiled (0317f4d5); supernal netherite cast at the foundry and the core from crater materials (#3365, b2d1ca96). **Ian's build**: use each prefab's skills, Rainfall's turret |
| 10 | Compiled and seen: Tinkers GameTests pass (#2920) | **Ian's build** (#3291 closed: Ian, "No, leave it") |

The last 20% of every coded outcome is Ian's build: compiled and seen in a game. All code in this lane is uncompiled.

## Questions for Ian

- #2969: Core's placeholder implants (optic lens, regulator, servo) overlap CelesTech: (a) cut, (b) keep each with its
  own verb, sprite and recipe, (c) cut and reuse core.json for #2990's mana implants.
- #2599: artefact verb overlaps (Ashen Sling, Mirror Bow, Count Staff, temporary summons).
- #3291: is rising beside a boss arena (or in the Recurrence) too strong for the Shallow Grave?

## Log

- 2026-12-11: system doc written. Fixed the 16 act 2-8 treatises naming retired skills (blades, blunt, polearms ->
  warrior; defense -> sentinel; #3312's third bullet). Read #3317's Curios errors: the cut per-kind slots are expected
  noise, but the pool slot `curio` itself is reported unregistered with the Accessories compat layer on; asked for a
  client look there. #2968 was taken by the HUD lane at the same time (c2831026).
- Open agent work left in this system: #609 (about 25 Superb Warfare perks as vise modifiers: each needs an Iron's Arms
  modifier item, a CGS hook and a ledger row) and #1454 (Celestisynth's eight weapons as Tinkers prefabs; the
  `technique` field on prefab plans is already in `PrefabPlans`). Both are multi-session builds, not started here.
- 2026-12-11: #1454 landed (0317f4d5): the eight Celestisynth weapons are LENT prefabs (Rainfall Serenity a
  LENT_BOW, `prefab/LentBowItem`), Celestisynth asks `api/item/CSWeapons.of(stack)` with the
  `celestisynth:wielded_as/<weapon>` tags, generator `mods/exile-tinkers/tools/gen_celestisynth_prefabs.py`. Not
  compiled. Follow-up #3365 (supernal netherite foundry alloy, core from crater materials).
- #609 surveyed, not started: Iron's Arms 1.2.0 modifiers are `ModifierItem(props, GunModifier)`; a `GunModifier`
  edits the `ShotComponentMap` (DAMAGE, PIERCING, LEECH, KNOCKBACK, ON_HIT / POST_HIT_EFFECTS...), so most perks are
  one small class each, seated by the existing `IronsArms` vise fitter. The CGS (NTGL) side and the headshot and
  kill-streak hit hooks are the open design work.
- 2026-12-11: #2969 done (995bff53, Ian's call "CelesTech"): Core's optic lens, regulator and servo cut,
  `ImplantGameTest` defines its fixture in code; #2990's mana stats ride on CelesTech's Intuición, Metabolismo and
  Reflejos (data overrides; why not new items: comment on #2990). Follow-up #3389 (Core's slots and the mirror act on
  nothing). #3365 done (b2d1ca96). #609's pattern, design and first three perks landed (44faaaf8).
- 2026-12-12: #609 third slice (see commit "Gun perks: eight more"): Riot Round, Aqua Round, Vorpal, Gutshot Straight,
  Killing Tally, Target Lock, Heal Clip, Subsistence. `GunPerk` gained `onHit` and `onKill`; the hit carries gut shots,
  the kill streak and the run of hits on one target. A third GameTest weighs the hits with no gun mod. Uncompiled,
  placeholder vanilla textures. #3389 was landed by Antigravity (a5badb1a).
- 2026-12-12: #609 fourth slice: the shot path. `GunPerk.shot` effects join `ShotMemory.effects(shooter, gun, build)`
  (Iron's `ComposeShotEvent` and NTGL's `perShot` both read it). Desperado, High Impact Reserves, Fair Means, Fourth
  Time's the Charm, Field Doctor. The GameTest covers Fair Means, Field Doctor's ally test and both shot perks.
- 2026-12-12: Firefly and Magnificent Howl (onHit and onKill), default readings recorded in DESIGN-CALLS.md.
- 2026-12-12: #609's last five: Brain Storm, Cast No Shadows, One-Two Punch (the bayonet path), Turbocharger and Powerful
  Cooler (`GunAdapter.perksChanged`, NTGL rewrite). Sprites queued as `gun-perks`. #609 closed.
