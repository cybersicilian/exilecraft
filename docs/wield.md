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
- you get one action bar message (`exile_core.wield.too_heavy` / `strained`).

Tinkers modifiers and Apotheosis affixes are not enchantments and are not switched off.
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
`WieldLevels.addSource(Function<ItemStack, OptionalInt>)` supplies a level for a stack (Exile Tinkers: the highest
material level among a tool's parts). Sources win over the table; earlier sources win over later ones. Exile Core has
no Tinkers dependency.
