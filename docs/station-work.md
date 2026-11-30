# Station workers

Ian, 2026-11-29: "What I refer to as diegetic tasks - I would love to be able to assign townspeople to do for me, and
have input and output inventories that could be automated with hauler folk or other systems like Create, etc."

The diegetic tasks are the stations worked by hand in the world rather than through a menu (`vanilla-rework.md`,
`feedback.md`): load the kiln through its hatch, pump the blast furnace's bellows, crank the grindstone, set parts on
the fletching table, lay a recipe out on the stump. This design lets a townsperson do that work for you, paid a wage.
**Work Crates** beside the station hold what goes in and what comes out, so haulers and Create can keep it running.

## Ian's calls (2026-11-29)

| Question | Call |
| --- | --- |
| How a townsperson is assigned | **Only from the Command Post.** Select units in the view and right-click a station. |
| What they want for it | **A daily coin wage.** |
| Where inputs and outputs live | **A Work Crate chalked "in" or "out"**, fed and emptied by haulers and Create. |
| Stations in the first pass | **All four groups:** kilns (pit and built), the blast furnace, the grindstone and fletching table, and the crafting stations. |

Defaults applied (not Ian's calls, change freely): the wage goes into the town's treasury; three unpaid days in a row
and the worker quits; work trains the worker's skill, never the employer's; a crate serves the station it touches.

## The pieces

Each piece plugs into a system that already exists, with each mod keeping its own job:

| Piece | Mod | Built on |
| --- | --- | --- |
| **Workable stations**: one contract for a station's hand verbs, used by players and workers alike | Exile Core `work/` | The stations' own `useItemOn`/`useWithoutItem` handlers, `worktop/Worktop` |
| **Work Crate**: the input and output block | Exile Core `work/` | Item handler (Create funnels, chutes, hoppers), `Worktop` for the lid sample |
| **Worker role**: the autopilot that works a station | Exile Command `role/work/` | `RoleKind`, `Work`, `RoleGoal`, the post's orders and roster |
| **Employment and wages** | Exile Commons `town/` | `Duties` (leaving the job choice), `FolkDay` (the leash), `Coins`, the town treasury, profession levels |
| **Haulers stock and empty crates** | Exile Command `role/work/Hauler` | `CoreStores.put` and take |

### 1. Workable stations (Exile Core)

Every hand-worked station implements one contract. The player's clicks are rewritten to call it, so a worker and a
player run the same code and can't drift apart.

```java
public interface Workable {
    /** What the station wants next: an input, a stroke of work, a wait, or its output taken. */
    Step next(ServerLevel level, BlockPos pos);
    /** Offers an input (a piece, fuel, a charge, a part); returns what it didn't take. */
    ItemStack offer(ServerLevel level, BlockPos pos, ItemStack stack, Worker who);
    /** One stroke of hand work (crank, pump, fletch, light, craft). */
    StrokeResult stroke(ServerLevel level, BlockPos pos, Worker who);
    /** Takes finished output; empty when there is none. */
    ItemStack take(ServerLevel level, BlockPos pos, Worker who);
    /** The skill this station's work trains and is paced by. */
    Skill skill();
}

sealed interface Step { record Load(Ingredient wants) ...; record Stroke() ...; record Wait(int ticks) ...;
                        record Take() ...; record Idle() ... }
```

`Worker` wraps a `LivingEntity` with its skill level and what it holds, so a `ServerPlayer` and a townsperson both fit.
Implementations are registered by block or block tag (`Workables.register`), so another mod's station joins with a
compat class and no core branch. The brass automatons of Engineering's Clockmaker perk ("each does one taught task",
`automata.md`) should reuse this contract later.

The pure rules go in `libs/exile-rules/.../rules/work/` with unit tests: stroke pace by level and wage arithmetic.

**Stations in the first pass:**

| Station | Load | Work | Take |
| --- | --- | --- | --- |
| Pit kiln | Four pieces, then fuel | Light it with an igniter from the in-crate, spent as a player's would be; then wait | Fired pieces |
| Built kiln (hatch) | Pieces up to the chamber's capacity, then fuel | Light, wait | Fired pieces |
| Blast furnace | Ore and coke into the shaft through the hearth's handler, as a chute would | Pump the bellows (from the in-crate) until white heat, and keep pumping while it smelts | Tap the metal |
| Grindstone | A Tinkers tool on the wheel | Crank until it comes apart | Its parts |
| Fletching table | Head, shaft and fletching | One fletch | The arrow |
| Crafting stations (stump, workbench, cook's table and others in `exile/stations`) | The recipe set by the out-crate's lid sample, laid out from the in-crates by the rack's planner (`RecipeRack` plan) | One craft per set | The result |

The kiln hatch and blast furnace already have item handlers. The grindstone and fletching table have no block entity,
so they get block capabilities over `Worktop` (NeoForge `registerBlock` with a null block entity).

### 2. The Work Crate (Exile Core)

- One block, 18 slots, made at the crafting stump from planks and rope. It is Act 1, beside the Command Post.
- **Chalked lid:** sneak-use with an empty hand cycles the lid between *in*, *out* and plain. The chalk is drawn on the
  lid by the carved-text renderer, not shown as text on screen.
- **Lid sample:** sneak-use while holding an item sets one of it on the lid (a `Worktop` slot); an empty hand takes
  it back. On an *in* crate the sample means "keep me stocked with this". On an *out* crate beside a crafting station
  it means "make this".
- **Which station:** a crate serves the station it touches. For multiblocks that is the kiln hatch or the
  blast-furnace hearth. A station with several *in* crates draws from all of them.
- **Automation:** an item handler on every side. *In* crates take from anything and give to the worker. *Out* crates
  take from the worker and give to anything. Create funnels, chutes and hoppers work unchanged.
- A plain-lidded crate is plain storage. It has no other use, so it isn't a second chest.

### 3. The Worker role (Exile Command)

- **Assigning, from the post only (Ian):** select units in the view and right-click a station. A new `OrderKind.WORK`
  is appended at the end, since the network form is the ordinal. The unit's role becomes `RoleKind.WORKER`, and the
  station's position is saved on it as an attachment. Release clears both and the unit goes back to its default role.
- **Who:** Commons townspeople of the post's town. Golems keep their own duties.
- **The job (`role/work/StationHand`, a `Work`):** loops `Workable.next`: fetch what the station wants from the
  *in* crates, offer it, stroke, wait, take, and put the output in an *out* crate. It works during the day plan's
  work phase, goes home in the evening, sleeps, and shelters from hostiles like every role but the guard.
- **Pace:** a stroke takes the station's base time divided by `Profession.levelFactor(level)`. The level counts when
  the station's skill is their trade's skill; otherwise they work at level 1. A smith cranks a grindstone quickly; a
  farmer is slow at it. The work trains that skill for them through Commons' profession XP.
- **The roster** gets a station column and new `Task` values (appended): `WORKING`, `WAITING_FOR_MATERIALS` (reused),
  `OUTPUT_FULL` and `UNPAID`.

### 4. Employment and wages (Exile Commons)

Commons can't depend on Command (Command links Commons), so Commons owns the bookkeeping and Command calls it:

- `Settlement.hire(person, station, employer)` / `release(person)`. A hired person is left out of the daily job
  choice, the way `Duties` leaves out guards, and `FolkDay`'s work-phase leash points at the station instead of a POI.
  Saved in `SettlementData`.
- **The wage (Ian: daily, in coins):** what their trade would earn in a day at their level, at the town market:
  `output × levelFactor × (product price − input cost)`, at least 1 copper. A skilled smith costs more than a new
  farmhand. The rule lives in `exile-rules`, beside `Coins`.
- **Payday:** the start of each work phase. The wage is taken from coins in the station's *in* crates, making change
  through `Coins`, and goes into the town's treasury.
- **Unpaid:** no work that day. A ghost copper coin bobs over the in-crate (`Cue.want`), and the roster shows `UNPAID`.
  After three unpaid days in a row they quit. Their role goes back to its default, and a line goes to the employer's
  Ledger Notes.
- Coins reach the crate by hand, by Create, or by haulers when a coin is the in-crate's lid sample.

### 5. Haulers stock and empty crates (Exile Command)

After loose items, a hauler has two more jobs:

1. **Empty *out* crates** into the stores near home or the town centre, as it does with drops.
2. **Stock *in* crates:** keep one stack of the lid sample in each sampled *in* crate, taken from the stores within
   `STORES` blocks. Beside a crafting station, the *out* crate's sample implies the *in* crate's needs: the recipe's
   ingredients for a stack of the result. Haulers bring those without a sample on the *in* crate.

The tuff golem's carry duty (`automata/Porter`) stays as it is in this pass.

## Feedback

Everything is shown in the world (`feedback.md`):

| Situation | Feedback |
| --- | --- |
| Assigned | The worker walks to the station, and `Cue.show` puts a ghost of what it makes over it |
| An input is short | `Cue.want` puts a ghost of the input over the *in* crate |
| The *out* crate is full | `Cue.no` knocks on it and the worker waits |
| Unpaid | A ghost copper coin over the *in* crate |

## Build order and issues

Tracking issue: [#695](https://github.com/cybersicilian/friendsgiving-mc-27/issues/695).

The riskiest step comes first: running the kiln's player path through the contract proves the contract fits.

| Issue | Piece | Done when |
| --- | --- | --- |
| [#687](https://github.com/cybersicilian/friendsgiving-mc-27/issues/687) | Core: `Workable` contract, registry, pace rules; kilns (pit and built) through it, the player's path included | Kiln GameTests still pass; a new GameTest has a mock worker fire a kiln |
| [#688](https://github.com/cybersicilian/friendsgiving-mc-27/issues/688) | Core: Work Crate (lid chalk, sample, item handlers, station binding) | A GameTest: a hopper fills an *in* crate, and the crate binds to the hatch it touches |
| [#689](https://github.com/cybersicilian/friendsgiving-mc-27/issues/689) | Command: `OrderKind.WORK`, `RoleKind.WORKER`, `StationHand`, roster columns | A GameTest: an assigned townsperson fires a kiln from *in* to *out* |
| [#690](https://github.com/cybersicilian/friendsgiving-mc-27/issues/690) | Commons: hire and release, leaving the job choice, the leash, the wage, payday, quitting | A rules test for wage arithmetic; a GameTest: an unpaid worker stops, and a paid one works |
| [#691](https://github.com/cybersicilian/friendsgiving-mc-27/issues/691) | Command: haulers empty *out* crates and stock sampled *in* crates | A GameTest: fired pieces reach a stockpile, and clay reaches the *in* crate |
| [#692](https://github.com/cybersicilian/friendsgiving-mc-27/issues/692) | Core: blast furnace, grindstone and fletching table as workables (worktop block capabilities) | A GameTest for each: a worker produces the output |
| [#693](https://github.com/cybersicilian/friendsgiving-mc-27/issues/693) | Core: crafting stations as workables (the out-crate sample sets the recipe; the rack's planner lays it out) | A GameTest: a worker crafts a stump recipe from an *in* crate |
| [#694](https://github.com/cybersicilian/friendsgiving-mc-27/issues/694) | Ledger and matrix rows (Work Crate, Act 1), the Ledger page for workers, Lens tour | Rows are in; `docs/progression` checks pass |

Boot test deferred to #632 (`AGENTS.md`).
