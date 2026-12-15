# Hunt family: notes

Mod: Monster Expansion 1.20.1-v0.7.6 by Saksolm (`monsterexpansion`), textures by Cliosow. All Rights Reserved and closed
source, with no NeoForge 1.21.1 build. Ian chose a private port on 2026-12-01: the jar was decompiled (Vineflower
1.10.1), remapped from SRG to Mojang names and ported in `mods/monster-expansion` for this pack only. It is never
published. How it was ported, and what was dropped: `mods/monster-expansion/FORK.md`. Ledger:
`docs/progression/ledger/hunt.csv`. Calls: `DESIGN-CALLS.md` § Monster Expansion.

## What it brings

Monster Hunter-style large monsters, plus the systems for fighting them:

- **Hitzones and part breaks.** Each monster has separate HP pools for its parts (head, wings, tail and so on). Each
  part takes more damage from one damage type: BLUNT, SLASHING or PIERCING. A broken part drops its own materials,
  and a slashing weapon severs the tail, which shortens the monster's reach.
- **Elements.** Ice and fire, weak or resistant per part. Monster armor inherits its monster's resistances.
- **Telegraphed attacks, stagger and stun.** Heavy blows break or bypass shields. Repeated hits stun the player, and
  roars discombobulate. Bleeding, Flarevein (cleared by moving fast or rolling) and Frostvein (no remedy upstream;
  the Frostward draught here, #1473) all stack.
- **A dodge roll** on its own key.
- **Seven creatures:**

| Monster | Systema | Act | Where | Rare organ |
| --- | --- | --- | --- | --- |
| Skrythe, a sonic wyvern | *Sonodrakon fremens* | 2 | roost anchors from the Settling ring; roams most biomes | Vocal Resonance Fold |
| Ignathos, a flightless fire-eating bird | *Pyrornis xylophagus* | 3 | forests and windswept hills, from the Frontier ring | Catalytic Ignition Crop |
| Rakoth, a rock-shelled geovore | *Petroceras fodiens* | 4 | deserts and badlands, from the Frontier ring | Bedrock Core |
| Leivekilth, a winged walrus of the ice | *Cryodobenus alatus* | 5 | frozen oceans, held to the Hardlands ring | Deepfreeze Gland |
| Rhyza, a cloaking chimeran | *Chimaerofelis velata* | 8 | the End's highlands, midlands and barrens | Rhyza Gleam Core |
| Kobeko, a small hunting companion | *Venatorculus fidus* | 1 | wild in the Wake and Settling; tame it | — |
| Arborix, a running, leaping bird mount | *Cursoravis equestris* | 2 | wild in the Settling | — |

## How it is woven in

- **The rings.** The four overworld anchors are held to their rings by `exile_wilderness` `rings/structures.json`
  (`RingStructures`), which also holds the frozen-ocean anchor that the biome filter would let through. Level bands come
  from the ledger's gates (12-20 up to 65-75).
- **Tinkers into the hitzones.** The hitzones read a weapon's type from `weapon_data`, keyed by item id. Without an entry
  a weapon has no type, so `datapacks/exile-progression/data/monsterexpansion/weapon_data/exilecraft_tinkers.json`
  gives every live Tinkers and Exile Tinkers weapon one. Blades and axes are SLASHING. Hammers, the battlesign, the
  excavator and the plate shield are BLUNT. Picks, spears, javelins, shuriken and bows are PIERCING. Elements from
  Tinkers modifiers are #1471.
- **Loot.** Each monster keeps upstream's part drops, and pays a fixed count of topaz beads when a player makes the
  kill, named in its own table as a boss's are (3-6 for the Skrythe, 4-8 the Ignathos, 6-10 the Rakoth, 15-30 the
  Leivekilth, 50-100 the Rhyza; Ian, 2026-12-14, #3487: by-worth is out for mob loot). The five are in
  `#exile_commons:pays_own_beads`, so the hook that pays every ordinary mob leaves them alone
  (`loot_table/entities/*.json`).
- **Gear is prefabs** (rule 6). The five armor sets and five weapons each have a verb (listed in #1470), so they become
  Tinkers prefabs built from the monster's parts. Until then they stay live as `hook` rows, crafted at the Foundry.
  The Foundry is retired when they land. The vanilla-tier maces and spears are cut, replaced by Tinkers' warhammer
  and spear (recipe rule `exile_core/exile/recipe_rules/monsterexpansion.json`).
- **Pet gear stays.** The Kobeko gadgets (Flash Bundle, Taunt Shield, Whistlewind Horn, Vigor Belt), Kobeko armor and
  Arborix cosmetics are pet gear, not player gear, so rule 6 does not apply.
- **The guidebook is hidden** (rule 4). Monstereology pages go to the Ledger bestiary, and the hunt quests become
  bounties (#1472).
- **Organs** are prefab cores, and each keys one Alchemy brew against its own monster's trick (#1473,
  `alchemy_ingredients/monsterexpansion.json`, `mods/exile-core/tools/alchemy_organs.py`): the Stillear draught
  (fold: roars don't daze you), Flareward (crop: Flarevein clears and can't take hold), Stoneskin (core: blows don't
  stun you), Frostward (gland: the same for Frostvein) and the Cloaking draught (gleam core: Monster Expansion's own
  cloak). The four remedies are `wards` in the effect roster (`WardVerbs`).
- **The roll is the pack's one dodge** (Ian). Adrenaline's dash folds into it: a full meter makes the next roll an invulnerable burst. It trains Dodging (#1474).
- **Each anchor spawns its monster once**, persistently. Repeat hunts come from bounties (#1472).

## Open

#1469 boot, GameTests and regen (the ledger isn't built into the hidden tag and mob levels until the jar is in the
content index) · #1470 prefabs · #1471 elements · #1472 bounties and bestiary · #1473 Alchemy · #1474 roll.
