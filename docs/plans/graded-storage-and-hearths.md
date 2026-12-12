# Graded storage, the pack's own chests, and every furnace a multiblock

Ian, 2026-12-12, after the vanilla-block audit (thread "Check which vanilla blocks are still in the pack"):

- "and chests - have we remove them and fully overhauled them? have we made furnaces multiblocks? have we dispensed
  with all the shit vanilla blocks originally"
- "I am furthermore imagining chests and other storage blocks with quality that modifies how much storage space they
  have, etc." His card: **small size steps plus a trait** per grade (not size alone, not traits alone).
- "Chests should have a model, furnaces should be a multiblock, even basic ones, etc."

Status: design, defaults chosen by the agent where Ian gave no word (marked *default*). Nothing here is built yet.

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
The grade now rides on the container's item (a data component, `exile_core:grade`) and on its block entity, kept by
`KeepsState` when it is broken and placed again. Containers made by hand without a ladder (basket, hide sack, crate at
the stump) are Plain, or Rough when the maker's Construction is under the recipe's level.

Each grade adds a **small size step and one trait**, cumulative:

| Grade | Slots | Trait it adds | What the trait does |
| --- | --- | --- | --- |
| Rough | base | **Draughty** | Food inside spoils at the open-air rate, and rain through a gap reaches it. The only grade with a drawback. |
| Plain | base + 1 step | (none: the baseline) | Food keeps at the room's rate, as any container does today. |
| Fine | base + 2 steps | **Sealed** | Food inside keeps at the stored-room rate (`food/StoredRoom`) wherever the container stands. |
| Superior | base + 3 steps | **Faced** | The front shows what it holds most of (a display entity, `storage/ShownThings`), so a wall of them reads at a glance without opening. |
| Masterwork | base + 4 steps | **Carried** | Breaks into its item with its contents inside, as the hide sack does: the only way to move a full chest. |

A step is 1 slot for the small containers (basket, hide sack, crate) and 2 for the chest and barrel (*default*).
Locks are not a trait: any container already takes a lock (#1431).

The base sizes keep "storage is a premium": basket 3, hide sack 4, crate 6, the pack chest 9, the barrel 9. A
Masterwork crate is 10 and a Masterwork chest 17, still under a vanilla chest's 27. More room comes from stockpiles,
storehouses, drawers (Act 3) and cells (Act 7), as before.

**Verbs, not numbers.** The size steps are numbers on purpose (Ian's card), so they stay small and capped; each grade
that adds room also adds a trait you can see or use. That keeps the rule's spirit: a Masterwork chest is a chest you
can carry full, not only a bigger one.

The grade shows on the model (section 2) and in the tooltip, never as floating text.

## 2. The pack's own chest and barrel

`minecraft:chest`, `trapped_chest` and `barrel` are cut like the stations: recipes off, hidden, recipes that ask for
them take `#c:chests/wooden` / `#c:barrels/wooden` (our blocks join both tags). Placed ones in old worlds keep working
as items-only stores; structures already turn theirs into finds or fixtures.

- **Chest** (`exile_core:<wood>_chest`, every wood, logical completion). Act 1, carpentry bench, Construction 5. Its
  own model, not the vanilla box: a plank chest whose fittings show its grade: cordage lashing (Rough), pegged lid
  (Plain), copper corners (Fine), iron bands (Superior), brass fittings and a carved lid (Masterwork). The lid opens
  (a block-entity renderer, like the vanilla lid swing). Items only, 9 slots base.
- **Barrel** (`exile_core:<wood>_barrel`, every wood). Act 1, cooper's work at the carpentry bench. Its verb is
  **bulk of one kind** (*default*): it holds a single kind of item, and each slot holds twice the item's stack. A
  barrel of arrows, flour or nails, not a second chest. Hoops show the grade the same way.
- **Rigged chest** replaces the trapped chest: a tripwire hook sneak-used on any pack chest rigs it, and opening it
  sends the wire signal (the pack's Terraria-style wiring). One chest, one extra verb, no second block.
- Other mods' chests follow: `ars_nouveau:archwood_chest` becomes the archwood wood of our chest; `framedblocks:framed_chest`
  stays a framed look of it; Tinkers' part/cast chests keep their one-kind jobs. Listed in the ledger rows.

Art: block textures follow `tools/textures/README.md`; the item icons follow docs/sprite-style.md.

## 3. Every furnace is a multiblock

Ian: "even basic ones". The kiln hatch chamber and the bloomery shaft already are. What is still a single block:

| Block | Today | Becomes |
| --- | --- | --- |
| `exile_core:pit_kiln` (Act 0) | one block on the ground | **Dug pit kiln**: the same pieces, but it only lights set in a pit one block deep with earth or stone on all four sides below grade (a 3x3 dig). Nothing new to craft; the ground is the furnace. |
| Kitchen ovens: `farm_and_charm:stove` and its eleven Candlelight looks, `culturaldelights:oven`, `farmersdelight:stove` | single blocks | **Hearth**: the stove or oven is the mouth of a small masonry chamber (1x1x1 to 3x3x2 inside, `#exile_core:kiln_walls`) with a flue rising at least two blocks to open air. Formed the way the built kiln forms (`KilnForm`, generator `tools/multiblocks/gen_kiln_bloomery.py`); unformed, it never lights. Structures stamp the hearth where they now place a stove. |
| `smoker:smoking_station` | single block | **Smokehouse**: the station under a hood of two blocks of walls with a flue; the smoke must rise through the hood. |
| `twilightforest:cinder_furnace` | a furnace on the fuel table | Retired with `#exile_core:retired_furnaces` (an obvious leftover; done in this change). |
| `lilis_pottery:kiln` | glazed decor pottery | Retired into the built kiln, which already fires glazes (*default*; closes the open call on it). |

Exempt: the **campfire** (a fire, not a furnace; Act 0 cooking and the crucible's heat) and the **crucible**, which
already stands on a fire as a two-block stack. Powered machines (Oritech, Create, TFMG, IE, the Tinkers smeltery) are
machines and keep their own forms. Ian can overrule the campfire exemption.

"Etc.": the other vanilla stations are already replaced by modelled pack blocks or ladders of them (crafting stump,
benches, mason and loom tables, arcana and alchemy benches). Any new heat station follows this rule from now on.

## Work

- #3436 graded storage: the grade component, `StorageBoxBlock` slots by grade, the four traits, ladder for containers.
- #3437 the pack chest, barrel and rigged chest: blocks per wood, models, recipes, ledger rows, vanilla cuts and tag
  swaps.
- #3438 furnace multiblocks: dug pit kiln, hearth, smokehouse; structure stamps; retire the leftovers.

Issues are linked from HANDOFF.md.
