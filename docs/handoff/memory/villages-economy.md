---
name: villages-economy
description: Exile Commons (villages + economy) decisions, interfaces and status
metadata:
  type: project
  modified: 2026-11-28T19:43:32.446Z
---

Ian 2026-11-28: Eco/RuneScape-style village economy shaping villager behavior, tied to skills, meals, housing.

Design in plan doc section "Villages and the economy":
- New mod Exile Commons (working name), depends on Exile Core (skills, meals/nutrition, room scanner); see [[exilecraft]].
- One population: villagers + Exile Frontier town folk share one settlement ledger and mood ([[terraria-track]]).
- Agreed with Frontier thread 2026-11-28: Commons exposes settlement-for-room, register-resident, resident-terms (price multiplier + mood). Frontier dropped its own +/-20% price rule; flat prices until Commons ships.
- Prices = base x clamp((target/stock)^0.6, 0.25, 4), target 4 days of use.
- Five needs (food, home, work, safety, community) -> mood; professions picked by pay and level Core skills; growth/migration/carts; tiers hamlet->city gated by tech buildings; Trade Post, work orders, standing, Charter block.
- Vanilla trades and trading halls removed.

DECIDED by Ian 2026-11-28 (supersedes above where they differ):
- Stockpiles take physical space like Eco: chests/barrels/shulkers/backpacks can't hold placeable blocks; blocks go in stockpile areas or storehouse blocks; chests hold non-placeables.
- Villagers fully unified with town NPCs (one "townsperson" entity; named specialists are data with arrival rules). Per-player relationships; townspeople refuse service until objectives are met. AGREED with boss thread 2026-11-28: Exile Commons hosts townsperson entity, ledger, relationships, refusals, coins (ids exile_commons:copper_coin|silver_coin|gold_coin|diamond_chip); Frontier keeps bosses, biomes, specialist JSON + arrival rules, depends on Commons. Owed to Frontier: specialist JSON schema.
- Currency = Terraria-style copper/silver/gold coins and diamond chips, 100:1, replacing Create: Numismatics' coins. Its machines are back on the four coins (2026-11-29, #507): spur = 1 copper, purse payments, accounts on the Town Ledger.

Mod survey: donors Villager Potential (Apache), Villager Comfort Continued (MIT); mceco designs not read yet.

DECIDED Ian: chunk loading is economic: towns keep 3x3/5x5/7x7 chunks by tier while upkeep is paid; Outpost Deed item binds a remote chunk to a town for daily coin upkeep; unpaid = unloaded; cap ~100 chunks.
- Exile Core owns stockpiles+storehouses, Commons reads them. Coin tiers by act: copper Acts 0-1, silver 2-4, gold 5-7, diamond chips 8+. No coins from mobs killed with no player nearby.
- DECIDED Ian 2026-11-28: towns freeform; room type judged from furniture + composition, rules first, Jev sparingly. Jev = Ian's TypeSafe model (`jev-latest`), key TYPESAFE_API_KEY in his Google Secret Manager; server-only, read by host launch script, never in pack/repo; cached, ~50 calls/day, falls back to rules; judge service in Exile Core. Cloud has no gcloud creds. Room pictures (#60, PR #61 merged): automatic + invisible (Ian), client reads world render before HUD, ≤3 PNGs on close calls, never stored; choose only block-supported types; Jev accepts images (Ian); README has 1 privacy line.
- Implementation: mods/exile-commons, PR #33 MERGED into user/Ian 2026-11-28 (2d668e5); Mac build + 25 tests green; Mac builds via Terraria-track thread (cloud can't reach maven.neoforged.net). Commons compiles against libs/exile-rules (Core's pure rules: Coins, XpCurve) and requires exile_core at runtime. Follow-ups #25-#29.
- Ian 2026-11-28: towns build their own links: trail -> road (village) -> river boats (dock) -> Create train (city, act 5, stations); builders lay them block by block (town/Transport.java).
- Ian 2026-12-01: rail links cut; Via Romana is the road system. Town roads are laid along a route, charted with signposts (world/RoadWorks.java, compat/ViaRomanaRoads.java), traders walk the route, and a player-charted road between two towns is their road.
- Worldgen thread (#44) builds villages to Commons rules; town_ledger BE self-registers from NBT (tier,name,climate,gates). #49 audit (PR #50 merged): Commons uses Core's RoomSummary/JudgeService/StockpileAccess + furniture vocabulary; work blocks = block-entity blocks only; specialist schema mods/exile-commons/docs/specialists.md; shop counters not merchant screen; coach stops, no teleport.
- Ian 2026-11-29: inflation + counterfeiting. Server price level from coin census (treasuries, accounts, purses) vs demand (townsfolk spend x 30 days + 5s x charLevel^2 per player); forged coins via Coin Die (Smithing 30/50/70), refused by purse, passed or caught at Town Ledger (Trade helps); Coin Cannon is a coin sink. Issues #504-#507 (Numismatics machines proposed on the four coins).
