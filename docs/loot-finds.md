# Finds: how loot sits in the world

Ian, 2026-12-11: "Let's make sure chests that are generated in the world are updated aesthetically, but also make sure
they don't provide an undue storage boon. I would actually strongly prefer it if you reworked how loot is stored and
presented throughout the world in all structures just because we've moved away from chests."

## The problem

The pack moved away from chests: storage is a premium (a basket holds 3, a crate 6), blocks go in stockpiles, and
chests hold non-placeables only (docs/progression/README.md, `storage/StorageRules`). Structures still placed vanilla
chests and barrels. Lootr made each one per-player (docs/structure-rewrites.md, "Loot holds"), which fixed the race
for loot but not the rest:

- A Lootr chest looks like a vanilla chest, in every mod's structures, in every culture.
- Broken, it drops a plain `minecraft:chest` (Lootr's `blocks/lootr_chest` table): 27 free slots per ruin.
- Its per-player inventory takes deposits, so every looted chest is also a private 27-slot locker.
- Empty and decorative containers (a chest with fixed items, a barrel as set dressing, a cupboard) were never touched.

## The rule

**Nothing a structure placed is storage.** What a structure keeps for a player is a **find**: something to search,
take from and leave. A find is never a container to carry home or to fill.
Carry On and Create leave the five kinds of find and Lootr's containers in place
(`#exile_core:finds/anchored`). Carry On also leaves a marked fixture where it stands. The same furniture
made by a player can still be lifted under the normal rules.

1. **Finds.** Every chest, barrel, shulker box and other loot container a structure places becomes a find, chosen by
   what it was and the building around it:

   | Find | Stands in for | Looks like |
   |---|---|---|
   | **Crate** | chests and barrels, by default | a battered, nailed-shut crate of weathered planks |
   | **Sack** | baskets and hide sacks (`#exile_core:finds/as_sack`), and a chest or barrel touching wool, carpet, hay or a bed (camps, tents, holds, stables) | a slumped, tied hide sack |
   | **Urn** | urns, amphorae and pots (`#exile_core:loot_holds/as_pot`) | a sealed clay urn |
   | **Coffer** | shulker boxes and Goety's crypt chests (`#exile_core:finds/as_coffer`), a chest touching dressed stone (`#exile_core:finds/vault_stone`: stone, deepslate, blackstone and nether bricks, prismarine, purpur, end stone bricks), ziggurat rewards and buried grave goods | a low iron-bound coffer |

   A find's loot is rolled per player from its table, like Lootr's (what one takes the others never lose). It is
   **take-only**: its slots refuse every item, by click, drag or shift-click, and hoppers, pipes and funnels see no
   slots at all. A template's fixed items become every player's share. An empty find is set dressing: searched, it
   knocks dully and shows nothing (`Cue.no`).
2. **Breaking a find never yields a container.** A find breaks only when sneaking (as Lootr's chests did), slowly,
   and comes apart: the breaker's own untaken share spills out, and the find leaves rubble (a crate and a coffer a
   stick or two, a sack a little string, an urn a brick). It never drops itself, and silk touch does nothing.
3. **Fixtures.** Storage furniture a structure places without loot (a Handcrafted cupboard, a drawer, a nightstand, a
   Let's Do cabinet) keeps its look, since it is the room's furniture, but it is a fixture: broken, it drops its
   contents and rubble, never itself. It can be used where it stands; it can't be carried home.
4. **Lootr is the backstop.** What still reaches Lootr (code-built pieces, chest minecarts, trapped chests kept for
   their traps, decorated pots) can't be broken (`disable_break`), and its block tables drop nothing but rubble.

What stays: suspicious sand and gravel (brushing is already the verb), decorated pots (one stack; smashing is the
verb), the loot-holds `kept` list (locked treasure chests, spawners, cannons), traps' dispensers and droppers, and
the looted corpses (`exile_frontier:looted_corpse`, a find of its own).

Which blocks: storage in `#exile_core:finds/from` (vanilla chests and barrels, `#c:chests/wooden`, `#c:barrels`, the
pack's own crates, baskets and hide sacks) always becomes a find, loot or not (an empty one is set dressing); any
other container with a loot table becomes a find; any other container placed empty becomes a fixture, unless it is in
`#exile_core:finds/not_fixtures` (furnaces, brewing stands and smokers the station rules rebuild, hoppers, dispensers
and droppers, jukeboxes, crafters, lecterns). Trapped chests stay trapped chests (with loot, Lootr's; empty, a
fixture).

## Loot laid out: the spread

Phase 2 ([#3324](https://github.com/cybersicilian/exilecraft/issues/3324); written 2026-12-13, not compiled or seen
in a game). A fifth look, the **spread** (`exile_core:find_spread`), is loot you can see: things lying on a table
top, a bench or the ground, with no box around them.

- **Rolled per player** (Ian, 2026-12-13, overruling the first build's one roll for the place). Each player's
  things are their own roll of the table, as at a crate: rolled the first time their client receives the chunk,
  seeded by the place and the player, with their luck and their loot modifiers (Rummaging's extra finds, Jackpot).
  Two players at one table may see different things lying there.
- **Taken per player.** The find keeps each player's roll and which of its things they have taken. Each client is
  sent only its own list of what is left (a block-entity data packet to that one player, when the chunk reaches them and
  when they take something), so two players at one table each see what is still theirs.
- **One thing a click.** No menu: a click takes the thing lying nearest where you aimed, into your hands. The first
  thing taken counts as a rummage. With nothing of yours left, clicks pass through to the table.
- **How it lies** (`loot/find/Spread`): nine spots, three by three, each nudged and turned by the block's position,
  so server and client agree and no two spreads match. More than nine things stack: a spot shows the next thing as
  the one on top is taken. Flat items lie flat; blocks stand small (`loot/find/client/SpreadRenderer`).
- **Breaking** is as any find's: sneaking, the breaker's untaken things spill, and the spread is gone for everyone.
  It has no collision and no rubble. It does not fall when the table under it goes.
- **Placed by hand** with `Placer.spread(x, y, z, table, rnd)`, which falls back to a crate when there is nothing
  under the spot to lie on. So far: the inkmaker's bench (Gall Oak Pasture), the workshop ruin's bench, and the cold
  camp (on the ground by the bed). Each took the place of that landmark's barrel, with the same table.

## Where it runs

One place covers every mod: the structure rewrite stage (`world/rewrite/StructureRewrites`, a return-value modifier on
`StructureTemplate.processBlockInfos`, docs/structure-rewrites.md). `LootHolds` now turns every generated container
into a find or a fixture; it ran only on containers Lootr could not take before. The pack's own builders
call the same rule: `LootHolds.forLoot` where they put loot (landmarks' `Placer.loot`, capitals, the Foundry's
chests and stores, the Wake Hall's supplies, ziggurat rewards, redwood hollows, wayside carts' cargo, raid lairs, the
Quiet Town), `LootHolds.place` where they set storage down as furniture (`Placer.set`, `decor`, `furnish`, the
Emporium's counter, deep camps), and their hand-filled chests (Einhar's lodge, the colliers' reckoning, delve grave
goods) are finds with fixed items (`FindBlockEntity.setFixed`), so each player finds their own. Loot
tables are not touched: the remap onto the acts (`tools/progression/structure_loot.py`) still decides what is inside.

Code: `exile_core/loot/find/` (`FindBlock`, `FindBlockEntity`, `FindMenu`, `Fixtures`), the look rule in
`world/rewrite/LootHolds`. Data: `#exile_core:finds/*` tags, the finds' block tables (rubble), and the Lootr block
tables and config in the pack.

Integrations kept: a first search counts as Rummaging, as Lootr's looted stat did (`NicheMods.rummaged`); Nose for It
rustles from finds the player hasn't searched (`SensePerks`); rolls go through global loot modifiers (Rummaging's
extra finds and Jackpot); a razed ziggurat's `clearContent` empties every share.

Status (2026-12-11): written, not compiled or seen in a game ([#3322](https://github.com/cybersicilian/exilecraft/issues/3322)).

## Later

- **More loot shown in the world.** The spread (above) is laid by hand in three wayside landmarks so far. Still to
  come: the structure rewrite turning a loot container that stands next to a table into a spread on it
  (`PieceView.near`), item frames and display stands, and bodies and caches placed by hand in our landmarks.
- **Find art.** The finds borrow the crate, hide sack and crock models for now; their own sprites by the style guide:
  [#3323](https://github.com/cybersicilian/exilecraft/issues/3323).
- **Code-built pieces' chests** (`StructurePiece.createChest`: vanilla's Nether fortress, any mod's piece that calls
  it) are finds since 2026-12-13 (Core `mixin/PieceChestFindMixin`, not compiled): once the chest is down it is
  swapped for the find `LootHolds.forLoot` gives, with the same table.
- **Chest minecarts** are ruled out for the pack's worlds: vanilla's mineshafts and Better Mineshafts are switched off
  (`structure_spread.py` SWITCHED_OFF, frequency 0), and none of the pack's own builders sets one down. A chest
  minecart saved in another mod's template would still be Lootr's entity; none is known (#3324).
