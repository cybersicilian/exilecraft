# Graded storage, the pack's own chests, and every furnace a multiblock

Ian, 2026-12-12, after the vanilla-block audit (thread "Check which vanilla blocks are still in the pack"):

- "and chests - have we remove them and fully overhauled them? have we made furnaces multiblocks? have we dispensed
  with all the shit vanilla blocks originally"
- "I am furthermore imagining chests and other storage blocks with quality that modifies how much storage space they
  have, etc." His card: **small size steps plus a trait** per grade (not size alone, not traits alone).
- "Chests should have a model, furnaces should be a multiblock, even basic ones, etc."

Status: written 2026-12-12 (Ian: "compile it all"), defaults chosen by the agent where Ian gave no word (marked *default*). Code: `storage/StorageGrade`, `storage/PackChestBlock`, `storage/PackBarrelBlock`, `world/Hearths`, `mods/exile-core/tools/gen_pack_chests.py`.

## Where the audit left things

Done: crafting table, furnace, blast furnace, smoker, anvils, smithing table, grindstone, fletching table, loom,
stonecutter, cartography table, enchanting table, brewing stand, dispenser, dropper, crafter (recipes off, hidden,
placed ones inert, structures swap in the pack's stations; `world/RetiredStations`, `structure_rewrites/stations.json`,
`docs/progression/vanilla-rework.md`). Structure chests are finds (#3322, unbuilt).

Not done: **`minecraft:chest`, `trapped_chest` and `barrel`** are still vanilla blocks with vanilla looks and 27 slots
at Act 0; only the items-only rule touches them. That breaks "storage is a premium" (the crate is 6 slots). And a
handful of **single-block furnaces** remain (section 3).

## 1. Storage has a grade

Every pack container is made at a bench, and the bench's station ladder already grades the work Rough, Plain, Fine,
Superior or Masterwork (`ForgeQuality`, `workshop/Batch.grade`, `crafting/tier/StationTiers`; docs/crafting-stations.md).
The grade now rides on the container's item (a data component, `exile_core:storage_grade`) and on its block entity, kept by
`KeepsState` when it is broken and placed again. Containers made by hand without a ladder (basket, hide sack, crate at
the stump) are Plain, or Rough when the maker's Construction is under the recipe's level. The levels are data:
the chest and barrel recipes ask Construction 5 (`exile/recipe_skills/pack_storage.json`, written by
`tools/gen_pack_chests.py`; soft, so below it a craft may also botch), and below a recipe's level the work is one grade
rougher (`StorageGrade.made`). At a bench the joinery ladder (`exile/station_ladders/joinery.json`: workbench Plain,
workroom Fine, engineering bench Superior, grand assembly Masterwork) sets the grade, one lower for each ten levels
short of the tier.

Each grade adds a **small size step and one trait**, cumulative:

| Grade | Slots | Trait it adds | What the trait does |
| --- | --- | --- | --- |
| Rough | base | **Draughty** | Food inside spoils at the open-air rate, and rain through a gap reaches it. The only grade with a drawback. |
| Plain | base + 1 step | (none: the baseline) | Food keeps at the room's rate, as any container does today. |
| Fine | base + 2 steps | **Sealed** | Food inside keeps at the stored-room rate (`food/StoredRoom`) wherever the container stands. |
| Superior | base + 3 steps | **Faced** | The front shows what it holds most of (a display entity, `storage/ShownThings`), so a wall of them reads at a glance without opening. |
| Masterwork | base + 4 steps | **Carried** | Breaks into its item with its contents inside, as the hide sack does: the only way to move a full chest. |

A step is 1 slot for the small containers (basket, hide sack, crate) and 2 for stores of nine or more (chest,
barrel, bound chest) (*default*). Locks are not a trait: any container already takes a lock (#1431).

A container's registered size is its **Plain** size, so every store made before this keeps its slots: basket 3, hide
sack 4, crate 6, bound chest 9, pack chest 11, barrel 13; Rough is one step less. A Masterwork crate is 9 and a
Masterwork chest 17, still under a vanilla chest's 27. More room comes from stockpiles,
storehouses, drawers (Act 3) and cells (Act 7), as before.

**Verbs, not numbers.** The size steps are numbers on purpose (Ian's card), so they stay small and capped; each grade
that adds room also adds a trait you can see or use. That keeps the rule's spirit: a Masterwork chest is a chest you
can carry full, not only a bigger one.

The grade shows on the model and in the tooltip, never as floating text. Chests and barrels show it in their
fittings (section 2); the crate wears the same fittings over its own cube (`GradedBoxBlock.GRADE`, a multipart
blockstate over `models/block/crate_fit_g*.json`): cordage lashing at Rough, bare at Plain, copper corners at Fine, iron
corners and a band at Superior, brass corners and two bands at Masterwork. The basket, hide sack and bound chest show
theirs the same way, each in its own make (#3441; `<store>_fit_g*.json`, written by `gen_pack_chests.py`): the basket
is mended with a cord lashing at Rough and gains a rolled rim, then a foot ring, then two handles; the sack wears a
sewn patch at Rough and gains a drawstring, then stitched seams, then a brass toggle; the bound chest has cord in
place of a band at Rough and gains a copper lid band, then iron round lid and body, then brass with capped corners.

## 2. The pack's own chest and barrel

`minecraft:chest`, `trapped_chest` and `barrel` are cut like the stations: recipes off, hidden, recipes that ask for
them take `#c:chests/wooden` / `#c:barrels/wooden` (our blocks join both tags). Placed ones in old worlds keep working
as items-only stores; structures already turn theirs into finds or fixtures.

- **Chest** (`exile_core:<wood>_chest`, every wood, logical completion). Act 1, carpentry bench, Construction 5. Its
  own model, not the vanilla box: a plank chest whose fittings show its grade: cordage lashing (Rough), pegged lid
  (Plain), copper corners (Fine), iron bands (Superior), brass fittings and a carved lid (Masterwork). The lid opens
  as you come near (a moving part, like the ammo crate's lid). Items only, Rough 9 to Masterwork 17.
- **Barrel** (`exile_core:<wood>_barrel`, every wood). Act 1, cooper's work at the carpentry bench. Its verb is
  **bulk of one kind** (*default*): it holds a single kind of item, and so a few more slots of it than a chest of its
  grade (Rough 11 to Masterwork 19). A barrel of arrows, flour or nails, not a second chest. (A slot can't hold past
  99 in 1.21, so "twice a stack per slot" was not possible.) Hoops show the grade the same way.
- **Rigged chest** replaces the trapped chest: a tripwire hook sneak-used on any pack chest rigs it, and opening it
  sends the wire signal (the pack's Terraria-style wiring). One chest, one extra verb, no second block.
- **In the world** nothing changes for loot: a chest a structure places is a find (#3322), the pack's chests too
  (`#exile_core:finds/from`). Builders and town work that placed a vanilla barrel as a working store (a yard's barrel,
  the built-in cupboard perk) place the pack's barrel, and perks that read a chest or barrel read `#c:chests/wooden`
  and `#c:barrels/wooden`. Rooms count the pack's chests and barrels as storage and a hearth as a stove.
- Other mods' chests (done, #3437): `ars_nouveau:archwood_chest` and the Twilight Forest's chests merge into their
  wood's pack chest (archwood, dreadwood and the seven TF woods joined the crate woods for it); Goety's, the Aether's,
  Quark's and Autumnity's chests point at the pack's. `framedblocks:framed_chest` and `framed_secret_storage` are cut
  (a 27-slot Act 0 chest undoes graded storage; a look is not a second job). Tinkers' part/cast chests and AE2's sky
  stone chest keep their one-kind jobs. Structures keep vanilla chests in templates so LootHolds makes them finds
  (tools/structures/gen_ledger_swaps.py `in_structures`). DESIGN-CALLS has the calls.

Art: block textures follow `tools/textures/README.md`; the item icons follow docs/sprite-style.md.

## 3. Every furnace is a multiblock

Ian: "even basic ones". The kiln hatch chamber and the bloomery shaft already are. What is still a single block:

| Block | Today | Becomes |
| --- | --- | --- |
| `exile_core:pit_kiln` (Act 0) | already a formed pit | It lights only lined on every side but its top with sturdy, unburnable blocks (`PitKilnBlock.lined`, #2677), and dust puffs where the lining is missing. Nothing to change. |
| Kitchen ovens and the smoking station: `farm_and_charm:stove` and its eleven Candlelight looks, `culturaldelights:oven`, `farmersdelight:stove`, `smoker:smoking_station` (`#exile_core:hearths`) | single blocks | **Hearth** (`world/Hearths`): the stove is the mouth, backed by a chimney breast of masonry (`#exile_core:hearth_masonry`: the kiln walls, dressed stone, walls): the block behind it and two more above. A stove against a brick or stone wall already has one. Unformed, using it does nothing but puff dust where the breast is missing; breaking a breast block puts out the stoves it served. Structures stamp a brick breast behind every stove and smoking station they place (`structure_rewrites/stations.json`). *Default*: a breast, not a closed chamber, so the tables beside a stove in the kitchen stamps keep their places. |
| `twilightforest:cinder_furnace` | a furnace on the fuel table | Retired with `#exile_core:retired_furnaces` (an obvious leftover; done in this change). |
| `lilis_pottery:kiln` | glazed decor pottery | Retired with `#exile_core:retired_furnaces` into the built kiln, which already fires glazes (*default*). |

Exempt: the **campfire** (a fire, not a furnace; Act 0 cooking and the crucible's heat) and the **crucible**, which
already stands on a fire as a two-block stack. Powered machines (Oritech, Create, TFMG, IE, the Tinkers smeltery) are
machines and keep their own forms. Ian can overrule the campfire exemption.

"Etc.": the other vanilla stations are already replaced by modelled pack blocks or ladders of them (crafting stump,
benches, mason and loom tables, arcana and alchemy benches). Any new heat station follows this rule from now on.

## Work

- #3436 graded storage: the grade component, `StorageBoxBlock` slots by grade, the four traits, ladder for containers.
- #3437 the pack chest, barrel and rigged chest: blocks per wood, models, recipes, ledger rows, vanilla cuts and tag
  swaps.
- #3438 furnace multiblocks: the hearth for stoves, ovens and the smoking station; structure stamps; retire the leftovers.

Issues are linked from HANDOFF.md.
