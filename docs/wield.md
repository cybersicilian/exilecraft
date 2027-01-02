# Weapon Handling

Every weapon carries all its effects from the first swing. Leave time for the attack indicator to refill before striking. A heavy weapon rings low when you take it up. The small dial by your hands shows how fast it recovers. Enchantments, affixes, socketed gems, tool materials and modifiers work in either hand and on projectiles.

## Recovery

For melee weapons, each point of handling above the wielder's Warrior skill and Wield Ease costs 2.5% of attack speed, up to 50%. A first iron sword (rating 15, Warrior 1, no bonuses) swings at 65% speed. A fully timed hit still uses the whole blade. Bows and guns use their own aim mechanics.

`Wielding` checks the main hand on change and once per second. It updates the player's transient `exile_core:wield_slow` attack speed modifier. The item stays intact. `WieldRules` applies the curve from `config/exile_core-combat.toml`. Under `wield`, `slow_per_level` defaults to 0.025 and `max_slow` to 0.5. Even custom settings leave at least a quarter of the original speed.

## Handling Ratings

`data/<ns>/exile/wield/*.json` uses the existing numeric `level` field as a handling rating. For example, `{"minecraft:iron_sword":{"level":15},"#c:tools/mace":{"level":30}}` gives iron swords a rating of 15 and the mace tag 30. An exact item beats a tag. The highest matching tag wins. Unrated weapons have full attack speed.

In the vanilla table, wood and gold have rating 1, stone 5, iron 15, diamond 35 and netherite 55 for swords and axes. A mace has rating 35 and a trident 30.

## Material Providers

`WieldLevels.addSource(Function<ItemStack, OptionalInt>)` registers a rating provider. The first value supplied takes precedence over the data table. Exile Tinkers looks up the latest Act among a tool's heads using `#exile_tinkers:wield/act_N`. Acts 0 through 10 have ratings 1, 5, 10, 15, 22, 30, 38, 46, 55, 65 and 75. The bridge lives in `compat/TinkersWield` so Core has no Tinkers dependency.

Every retained head material should be tagged. `tools/progression/trophies.py` assigns boss trophies to the boss's Act. The Tolling Bell (Act 1) and Dead King's Bone (Act 5) have hand-authored tags. Run `tools/progression/check_wield_acts.py` to check coverage.
