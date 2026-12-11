# Celestial family (Celestisynth)

Ian, 2026-12-01: "I want this mod, I want it fit into progression, all that fun jazz, but I also want to see about
leveraging the animations in other places as well."

Celestisynth adds eight weapons, each with right-click skills played as full-body player animations (playerAnimator)
over GeckoLib models and particle effects. This family brings the weapons in as Tinkers prefabs spread over Acts 5-8,
and turns its animations into something the rest of the pack can use.

## What was checked

- **Build:** none for NeoForge 1.21.1. Modrinth's newest is `1.20.1-1.3.4` (Forge, 2026-02-27). Upstream
  (`AquPalooza/Celestisynth`, linked as `AquexTheSeal/Celestisynth`) has a `neoforge-1.21.1` branch that is still the
  1.20.1 code at 1.3.4. It needs a port: [#1453](https://github.com/cybersicilian/exilecraft/issues/1453).
- **Size:** 347 classes in the 1.3.4 jar (about 280 source files); 26 player animations; integrations with Better
  Combat, Iron's Spells, Curios, JEI and Jade.
- **Licence:** every release shipped MIT (the jar's `mods.toml`; the repo `LICENSE` until `ab4f16a0`). On 2026-08-30
  upstream changed `LICENSE` to "The Celestial Workshop License": all rights reserved, ports and asset reuse only with
  permission. That cannot withdraw MIT from code and assets already published under it, so a port of the 1.3.4 tree
  with the MIT notice kept is allowed. Terramity came in with its author's permission; asking here as well is the
  courteous route, and Ian's call (below).

## Act ladder

Every weapon needs supernal netherite, and netherite opens at Act 5, so the family starts there. Each weapon's
material sits where upstream puts it, mapped to the act of that place.

| Act | Weapon | Archetype | Its verb (skills) | Material and where |
| --- | --- | --- | --- | --- |
| 5 | Solaris (flaming sword) | Melee | Spin and soul dash that set a burning trail; fire immunity while held | Solar crystal: solar craters, Nether |
| 5 | Aquaflora (flower blade) | Melee | Area control: blooms that pierce, bash and an assassinate blink | Flowers and froglights (overworld) |
| 5 | Frostbound (ice scythe) | Melee | Triple slash and Cryogenesis: freezes an area | Wintereis: spikes in cold caves below y 60 |
| 6 | Crescentia (moon sickle) | Melee | Barrage and Eye of the Dragon: drags foes along a projectile; resistance while held | Lunar scrap: lunar craters, deep caves |
| 6 | Breezebreaker (wind sword) | Melee | Galestorm wind slashes, jump attacks; huge jump and no fall damage while held | Zephyr deposit: high peaks |
| 7 | Keres (crimson greatblade) | Melee | Rend, charge and smash | Crimson piece: the Traverser, Nether fortress monoliths |
| 7 | Rainfall Serenity (laser bow) | Ranged | Piercing beam shots and the Rainfall turret | Starstruck scrap and feather, with Crescentia's lunar material |
| 8 | Poltergeist (eye-studded axe) | Melee | Massive burst smash and retreat | Eyebomination (eyes of ender and blaze powder) |

Five at Act 5 would crowd one act, so Crescentia and Breezebreaker sit at 6 with the deep caves and the peaks. These
are soft gates (the material's ring), never unlock flags.

## Keep, merge, cut

| Piece | Call | Why |
| --- | --- | --- |
| Eight weapons | **Keep as prefabs** (#1454) | Each has a verb no free Tinkers build has. Built on the assembly bench from plans; the skill set is the born trait; Celestisynth's model is the look (`Looks.wornAs`); grade, repair and modifiers like any Tinkers gear |
| Celestial core | Keep | The skill heart every prefab plan takes: amethyst around a crater material (solar crystal, lunar stone, zephyr deposit or wintereis; `#celestisynth:celestial_core_bases`, #3365) |
| Supernal netherite ingot | Keep | The one celestial blade metal: 90 mB of molten netherite cast over a ghast tear at the casting table (#3365), not a smithing template. No core in the ingot: every weapon's plan already takes one |
| Celestial netherite ingot | Merge into supernal netherite | A second netherite with no verb of its own (absent from the 1.21 port, so nothing to merge) |
| Crater materials, wintereis, zephyr, crimson piece, starstruck scrap and feather, eyebomination | Keep | Each is one weapon's key, found at its act's place |
| Starlit Factory, Celestial Workbench | Cut, `replaced_by` the assembly bench | One mod per job; a fuel menu with no in-world verb |
| Solar crystal and lunar stone armour | Cut, `replaced_by` Tinkers plate armour | Lunar stone is a damage-reduction chance (a number); the solar flame burst is fiery-on-armour |
| Celestial Genesis (Iron's spellbook) | Cut | Magic gear goes through foci |
| Pulsation enchantment | Cut | A chance for extra damage and knockback: a number |
| Hell Bane, Curse Bane effects | Keep | The skills apply them |
| Traverser | Keep (#1455) | Drops crimson piece; needs a Systema name |
| Star Monolith | Keep (#1455) | The Nether fortress encounter that spawns Traversers |
| Tempest, Veilguard (scrapped boss code), debugger | Leave out of the port | Unfinished upstream |

## The animations elsewhere

Celestisynth's 26 animations are playerAnimator files (`cs_solaris_spin`, `cs_poltergeist_smash`,
`cs_crescentia_throw`, `cs_breezebreaker_jump_attack`, `cs_rainfall_aim_left`, ...). The port moves them to
`assets/celestisynth/player_animations/`, the folder playerAnimator 2.x and Better Combat 2.4 read, so any mod can
name them as `celestisynth:cs_*`. Three uses:

1. **Better Combat finishers** (#1456). Better Combat is the pack's one melee feel, and its `weapon_attributes`
   name animations by id. Tinkers weapons get a celestial last hit: sledge `cs_poltergeist_smash`, broad axe
   `cs_solaris_spin`, scythe `cs_frostbound_triple_slash`, dagger the Aquaflora pierces, sword the Breezebreaker
   slashes. Data only; look and feel, no new verb. Ones that read badly at Better Combat's speed get dropped.
   **Mapped (2026-12-09):** `FINISHERS` in `tools/progression/generators/gear/gen_gear.py` writes the five
   `datapacks/exile-progression/data/tconstruct/weapon_attributes/` files. Each keeps its preset's hitboxes, angles
   and damage: the sledge's combo is slam, slam, `cs_poltergeist_smash`; the broad axe's spin is `cs_solaris_spin`;
   the scythe's right and left slashes end in `cs_frostbound_triple_slash`; the dagger's two slashes are the
   Aquaflora pierces (right, left), its dual-wield stab unchanged; the sword's two slashes are the Breezebreaker
   single and double, its stab unchanged. Not yet seen in a client: the Solaris spin (60 ticks) and the Frostbound
   triple slash (50) are the long ones most likely to look rushed; drop a row from `FINISHERS` to revert it.
   `tools/progression/check_weapon_animations.py` fails when a swing names an animation no mod of ours ships.
2. **Techniques in Exile Core** (#1457). A general primitive, not tied to Celestisynth: a technique file names any
   player animation, its layer and speed, and timing marks; `Techniques.play(player, id)` plays it for every viewer
   and fires the marks on the server, so a throw leaves the hand on the right frame. It gives the use-key actions
   that have no animation today one: the throwing knife and javelin (`cs_crescentia_throw`), the sling, the
   quarterstaff parry, the Rogue's stealth strike, the Sentinel's taunt, Displace's lunge, and the celestial prefab
   traits themselves.
3. **Our own animations** use the same format (Blockbench's animation plugin) under
   `assets/exile_core/player_animations/`, so the technique layer grows past Celestisynth's weapon-specific set.

Not a use: mobs and bosses. playerAnimator moves player models only; boss animation stays GeckoLib or
HierarchicalModel.

## Where the materials generate (#1455)

Each crater material sits in its act's ring as a soft gate (rule 9), placed by ring-held copies of upstream's placed
features (`data/celestisynth/worldgen/placed_feature/*_ring.json`, the `exile_wilderness:ring` filter). Upstream's
own biome modifiers stand only when Exile Wilderness is absent.

| Material | Where | Ring (act) |
| --- | --- | --- |
| Wintereis | Spikes in cold-biome caves, 60 blocks above the floor and down | Hardlands and out (5) |
| Lunar scrap | Lunar craters in deep caves, y 30 and down | Hardlands and out (6) |
| Zephyr | Zephyr deposits on peaks (`#c:is_mountain`), y 100 and up | Hardlands and out (6) |
| Solar crystal | Solar craters on every Nether layer | The Nether (4 to 5); no rings there, and supernal netherite (Act 5) gates the blade |
| Crimson piece | The Traverser, spawned by Star Monoliths in Nether fortresses | The Nether; the Traverser fights at Act 7 (bestiary level 580), Systema *Sanguiviator cautus* |

Upstream's chest loot (lunar stone in dungeons, solar crystal in Nether structures) is cut: the port carries no
`chests/` tables and injects nothing into other chests, so the craters and the Traverser are the only sources.

## Design calls

1. **Licence courtesy (Ian's).** MIT allows the port of 1.3.4. Upstream now says ports need permission. Options:
   (a) port now and ask the author (aqupalooza, Discord) in parallel; (b) ask first and wait. Default (a).
2. **Prefabs, not the mod's own items.** Rule 6 and #1007: the weapons are Tinkers prefabs. Guns stay the one
   exception.
3. **Acts 5-8**, as the table above.
4. **Armour cut**, both sets (numbers or a duplicate of a Tinkers modifier).

## Issues

[#1453](https://github.com/cybersicilian/exilecraft/issues/1453) port ·
[#1454](https://github.com/cybersicilian/exilecraft/issues/1454) prefabs ·
[#1455](https://github.com/cybersicilian/exilecraft/issues/1455) world and Traverser ·
[#1456](https://github.com/cybersicilian/exilecraft/issues/1456) Better Combat finishers ·
[#1457](https://github.com/cybersicilian/exilecraft/issues/1457) techniques
