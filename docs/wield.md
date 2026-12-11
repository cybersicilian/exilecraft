# Gear asks for skill (wield levels)

Design bible: "a weapon above your skill level for its class works but swings slower and misses its special effects."
Code: `mods/exile-core/.../combat/` (game side), `libs/exile-rules/.../rules/combat/` (pure rules, tested).

## What happens
Each tick the main-hand item is checked when it changes, and once a second for skill levels gained since. Its class
is the skill it trains: `exile_core:weapons/blades|blunt|polearms` (see `CombatEvents.classOf`) or
`exile_core:weapons/archery` (bows, crossbows). Its required level comes from `WieldLevels`. If that is above your level
in the class:

- attack speed is cut by `slow_per_level` for every level short, never more than `max_slow` (a transient
  `exile_core:wield_slow` ATTACK_SPEED modifier, ADD_MULTIPLIED_TOTAL; not applied to bows, whose draw is not slowed);
- the stack's enchantments read as none (NeoForge `GetEnchantmentLevelEvent`), unless the gap is within `effects_grace`;
- once per weapon you feel it rather than read it: a knock when its enchantments are off, a dull clank when it is only
  slowed, and a dial at your hands (`Cue.glance`, PROGRESS, the weapon in its face) filled to the share of the need your
  skill meets. The tooltip and the Ledger say the level it needs.

A weapon in the offhand is checked the same way; it does not swing, so only its enchantments go (#241).
Tinkers modifiers and Apotheosis affixes go the same way (#2945): Exile Tinkers' mixins make the held stack's
`ToolStack.getModifiers`, `ModifierUtil.getModifierLevel(stack, id)` and `AffixHelper.getAffixes(stack)` read none while
`Wielding.effectsOff(stack)`, and a shot from it carries no affixes. Stats a modifier baked into a Tinkers tool stay
(numbers, not effects); socketed gems are untouched. The check runs at the start of the player's tick, before the hands'
attribute modifiers are collected, so the weapon's modifier and affix attributes are off from the moment it is taken
up; once the skill catches up they return the next time it changes hands.
A bow's draw is not slowed: an unskilled archer's shots stray instead (`RangedAim`).
Nothing is written to the item; leave the hand or level up and it is whole again.

## Config: `config/exile_core-combat.toml`
`slow_per_level` (0.025), `max_slow` (0.5), `effects_grace` (0).

## Data: `data/<ns>/exile/wield/*.json`
```json
{ "minecraft:iron_sword": { "level": 15 }, "#c:tools/mace": { "level": 30 } }
```
Keys are item ids or `#item_tags`; an id beats a tag, the highest tag wins. Shipped defaults
(`data/exile_core/exile/wield/vanilla.json`): wood and gold 1, stone 5, iron 15, diamond 35, netherite 55 (swords and
axes), mace 35, trident 30, bow 1, crossbow 15. A weapon with no level has no requirement.

## API for other mods
`WieldLevels.addSource(Function<ItemStack, OptionalInt>)` supplies a level for a stack. Exile Tinkers
(`compat/TinkersWield`) asks the default skill level of the latest act among a tool's head materials (README § Acts:
1, 5, 10, 15, 22, 30, 38, 46, 55, 65, 75 for Acts 0-10); a material's act is the Tinkers material tag
`#exile_tinkers:wield/act_N` it is in. A head in no such tag asks nothing, so every kept head material sits in one
(Act 0's wood, rock, flint, bone and copper too). The bosses' trophy heads take their boss's act: `tools/progression/trophies.py` writes them into the tags, and the Tolling Bell (Act 1) and Dead King's Bone (Act 5) are tagged by hand. `tools/progression/check_wield_acts.py` fails on one left out, and
lists the cut materials (no live material recipe) that need none. Sources win over the table; earlier sources win over later ones. Exile Core has
no Tinkers dependency.
