# Workshops: a room is the machine

The kitchen's Cook's Table rule (Cooking for Blockheads), made general for every craft (#1120). A workshop is a table
plus the appliances, counters and storage that touch it, or touch one that does. The table reads the whole room, so
building the room is the progression. No screen.

## The rule

- **Appliance kinds come from block tags.** A block is in the workshop when it is in `exile_core:workshop/<domain>/appliances`
  (the kitchen keeps its older `exile_core:kitchen/...` prefix). Its kinds are the `exile_core:workshop/<domain>/<kind>`
  tags it is in, so any mod's block joins by tag alone. A joined block in no kind tag is a counter.
- **Heat is a kind.** In a domain with `"heat": true`, a lit block (a campfire, a furnace) or one the heat ladder calls
  hot adds the `heat` kind while it burns.
- **Storage is a kind.** Chests and shelves in `.../storage` lend their items, as does the worker's inventory.
- **A recipe lists the kinds it needs.** A room missing one cannot make it. Each kind beyond the first makes the work
  faster (`speed_per_kind`, floored at `min_time_factor`).
- **Bigger grids need skill.** A recipe's `ring` is the grid ring it needs; the worker's ring cap grows with the
  domain's skill (`SkillRules.ringCap`).
- **Use the table.** Right-click to step through what this room can make, shown as a ghost over the table (then what
  it lacks). Sneak-right-click with an empty hand to make the one shown. The work takes calories and time. The result
  and byproducts pop out on top, and the worker earns XP in the recipe's skills (or the domain's).

## Where it lives

| Piece | Path |
| --- | --- |
| Pure rules (flood fill, check, time) | `libs/exile-rules/.../rules/Workshop.java` (tested in `WorkshopTest`) |
| Domains | `exile/workshops/<domain>.json`: `skill`, `skills`, `heat`, `max_blocks`, `speed_per_kind`, `min_time_factor`, `yield_stat` |
| Recipes | `exile/workshop_recipes/<domain>/*.json`: `result`, `ingredients`, `needs`, `ring`, `seconds`, `calories`, `xp`, `first_xp`, `byproducts`, `smoke`, `perks`, `skills` |
| Tables and Core's own appliances | `workshop/Workshops.java`: a new workshop is one `table(...)` line |
| Table behaviour | `workshop/WorkshopTableBlockEntity.java`; scanning in `WorkshopScanner.java` |
| Recipe viewer | one EMI category per table (`ExileEmiPlugin.workshops`), with the kinds as tooltips (`exile_core.emi.workshop.<domain>.kind.<kind>`) |

A recipe whose result or byproduct item is missing is skipped, so a domain can name optional mods' items. `smoke` is
air pollution added to the chunk per batch. `perks` maps a skill node id to `half_time`, `half_smoke` or `one_more`,
applied when the worker holds that node. `yield_stat` is a skill bonus: the chance of one more of the first result.

## Workshops today

| Domain | Table | Kinds | Skill |
| --- | --- | --- | --- |
| kitchen | Cook's Table | the kitchen's appliances (docs/kitchen-by-hand.md) | Cooking |
| lab | Chemist's Bench | `tub` (leaching tub), `hearth` (roasting hearth), `retort`, `cupel` (cupel hearth), `heat`, `storage` | Chemistry (docs/progression/chemistry-early.md) |

The Arcana study, the smithy, the carpenter's shop and the textile room fit the same rule when they come.

## Reuse and limits

The rules class knows no domain, block or mod, so another project can lift `Workshop` and the scanner's contract (kinds
from tags, a flood fill capped at `max_blocks`). Project-specific: the tag prefix, the calorie cost, Exile's skills and
the pollution ledger. The kitchen keeps its own table entity for grades and stamps, on the same rules.
