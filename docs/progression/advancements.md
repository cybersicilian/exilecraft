# Progression on advancements

Ian, 2026-11-30: "Let's ditch the quest book and all advancements, and then use the advancement system to rework the
entire progression system." His calls (question cards, same day):

- **Tabs**: one tab per act (Landfall … The Hollow Star), each rooted at the act's opening and ending at its boss (the
  kill is the last required node and the boss's drop heads the next tab; Ian, 2026-11-30, #1326), plus
  **trade tabs** (Kitchen, Fields, Apiary, Critters, Fishing, Alchemy, Spellcraft, Glyphcraft, Botany, the Dark Arts,
  the Library, the Commons), as [leads-plot.md](../leads-plot.md) planned them, and one per skill that had none
  (Husbandry, Foraging, Hunting, Smithing, Gunsmithing, Gemcutting, Mining, Engineering, Construction; #1411): its
  verbs by act, with a node at its skill's fixed unlocks and a challenge at its top level.
- **Record only.** Advancements track and guide. The player's act now comes from them, and what already read the act
  (title card, fog, Tinkers world tiers, spell circles, dimension locks) reads it from them. Each required production goal must be achievable at skill level 1 through the work itself.
  Formation and operation can give alternate routes through the same milestone (README rule 12).
- **A bespoke toast**, top right, with thematic sounds (not vanilla's toast).
- **The tree lives in the Ledger, and only there** (J, Diary chapter; Ian 2026-12-11: "make sure that advancements are
  also in the journal", then 2026-12-12: "the advancement view should be reconfigured to be in the journal
  completely"). The advancements key (L) and the pause menu's Advancements button open the Ledger at its Advancements
  page (`LedgerClient.advancementsInBook`, which also turns any other mod's tree screen back into the book); L inside the
  book turns to the page, or shuts the book from it. Better Advancements left the pack the same day. The left edge holds
  the chapter tabs. The left page shows the selected step, its instructions and a checklist of its requirements.
  The right page draws the open tab as a tree in ink, laid out as the game lays it out
  (`ledger/client/AdvancementsPage`). Tab order comes from `assets/exile_core/progress/tabs.json`, which `gen.py`
  writes (`ProgressIndex`).
- **How and why from the other mods** (Ian 2026-12-11): each act tab carries optional nodes for the other mods' content
  met in that act (Create, Tinkers, Storage Drawers, AE2, Oritech, Big Cannons, CelesTech and the rest), each saying
  first why the thing is needed, then how to make or use it. They are `required: false`, so they never hold an act.

What went: the Leads quest book (the Ledger's Leads spread, its pinned-lead ribbon, `exile_core/leads`, the rules
library's `leads` package, `tools/leads`), and every advancement of vanilla and the other mods.

## What the player sees

- **The tree** (the Ledger's Advancements page; L opens it): one tab per act reached, one per trade begun. A tab appears when its root
  is earned, or when anything in it is earned early. Nodes show the vanilla way: earned ones, and the next two rows
  past them, unless a node is `hidden` (then it shows only once earned: the stumbled-on subjects). Earned steps are
  drawn in colour with a red check. Pencil silhouettes reveal their item on hover or selection. Goals have cut
  corners and challenges have a double gold frame. Drag anywhere on the chart to pan, even from a mark.
  Click a mark to centre it and write its instructions on the facing page. Click the entry heading to find it again.
- **Reading the route.** A filled diamond and heavy line mark the main path. A fork marks a choice
  that can satisfy a route step. A hollow square and dashed line mark a side quest. These marks also appear
  on the wiki map. They are independent of challenge frames and completion. A trade can contain a main step.
  The Ledger centers the next ready route marker when possible. Pick a node to keep reading it while panning.
  The compass below the chart names the suggested step. Click it to resume following the route.
  Scroll out or click **Whole map** to spread the chart over the recipe slip. Pick a distant mark to open it
  up close, or scroll in to return to the current entry and its recipes.

- **Switch chapters.** Click an item tab along the left edge of the journal. The red tab points to the open
  chapter. Hover for its name and progress. Use the wheel over the tabs or the arrows at their ends to see more.
  The tabs stay in place during a search and while you browse the queue.
  **Journal** shows the chapters you have begun. **Plan ahead** adds later chapters with a small lock on each unopened tab.
  Secrets stay hidden. A brass key marks each step needed to open the next act. The key below the map names
  that act and counts the requirements you have met. Click it for the full list. Trade chapters show their
  opening action instead.
- **Read an Entry.** The checklist follows the description on the same page. Indented steps belong to the
  requirement above them. Follow an arrow to a linked step and the back arrow to return. Click a partial
  progress count to hide completed requirements and click it again to show them. For a pinned goal,
  **Next Steps** lists the route below the requirements.

- **Find a step.** Search titles, chapter names, instructions and checklist lines. Title matches come first.
  The two books filter unfinished and earned steps. The compass, shears and feather filter main paths, choices
  and side quests. Combine a state with a route type. Ctrl/Cmd+F focuses search. Up and Down move through
  results and Enter opens one. Select a result to read the entry on the full page. Focus the search bar to
  return to the same results. Escape clears the search. Tab and Shift+Tab move between the edge tabs, chart
  and search. On the edge tabs, use Up and Down then Enter. On the chart, Left follows the parent, Right follows
  a child and Up and Down move between marks in a column. Page Up and Page Down scroll notes.
- **Follow a goal.** Pin now puts it first and keeps the other goals in order. + Queue adds it at the end.
  Open Queue to inspect, promote or remove a goal. The pinned entry lists the current path. Follow its arrow
  to the next action. When the book is closed a paper slip shows the goal, the next action and their progress.
  The route updates as you earn steps, including alternative solutions. Completed goals leave the queue
  automatically. The queue lasts until you leave the world.

  Scroll long notes and checklists with the wheel or the arrows at the foot of the page.
- **The grounds**: every tab sits on a quiet tile of our own, one family at one value and low chroma (acts a dark
  speckled stone, trades a lighter grained hide), the hue its only character, so the node frames stay the loudest thing
  on screen. Not vanilla block textures: honeycomb beside redstone beside purpur was a hideous pairing (Ian,
  2026-11-30). `tools/advancements/grounds.py` draws them (`--check` too); a new tab adds its hue there.
- **What to do, on hover.** A node's description says plainly what to do and how: where the thing is found, which tool
  or station makes it, with its numbers (Ian, 2026-12-02: "make sure they feel useful and guiding"; the plain-words
  rule of [feedback.md](../feedback.md#plain-words)). Under it, on the Ledger's left page, a node with two or more
  requirements lists its criteria as a checklist, a box inked in when done: each criterion's `say`, and
  `After: <title>` for the earlier steps it waits on. The lines keep the lang key the old tree screen read,
  `betteradvancements.criterion.<advancement>.<criterion>`.
- **Skill goals.** Start with the checklist line, e.g. “Reach Mining level 20.” Follow with a way to train it and
  any other actions that count. The public wiki hides that first sentence. For item goals, check the recipe,
  station assignments and actual skill rules before naming a requirement. Keep optional usage tips separate.
- **Run ahead freely.** Every criterion counts from the first login, whether its node shows yet or not; a node whose
  `after` was not yet earned completes the moment it is. Criteria are sticky.
- **The toast** (`client/progress/ExileToast`): a parchment slip top right, the node's icon and title in ink, a wax
  seal whose colour is the frame (task: none, goal: red, challenge: gold). Sounds, `assets/exile_core/sounds.json`:
  `exile_core:progress.task` a quill on paper, `progress.goal` the quill and a wax seal pressed, `progress.challenge` a
  low bell. A tab root that opens an act shows no toast: the act title card (#775) is its feedback.
- **Chat**: only challenges and act openings are announced (`announce_to_chat`); the rest stay quiet.

## Stripping other advancements

`AdvancementFilter` (Exile Core, a mixin at the head of `ServerAdvancementManager#apply`) filters the loaded JSON
before it is parsed, by the rules in `data/exile_core/exile/advancement_filter.json` (merged across data packs):

```json
{ "keep": ["exile_core:*", "exile_frontier:*", "exile_commons:*"],
  "silent": ["twilightforest:progress_*", "twilightforest:exile/*", "aether:exile/*"] }
```

- `keep`: loaded as written.
- `silent`: loaded without `display` and `parent` (an invisible switch: no tab, no toast, no chat), for advancements
  that code or other advancements read (Twilight Forest's progress locks, our dimension locks).
- An advancement with **no `display`** that isn't a recipe unlock is kept as is: it is already invisible, and mods use
  such advancements as switches.
- Everything else is dropped, recipe unlocks (`*:recipes/*`) included (the Ledger is the pack's recipe viewer). The log
  states how many were kept, silenced and dropped.

## Multiblock Plans

Use **Open Build Plan** or **Shift + Enter** on an advancement. The Ledger opens the first size
in the server's family list. Use **Esc** or the return arrow to resume the same advancement.
Ahead of the unlock act, the entry shows the act instead. The planner carries only a family
identifier, act and optional example title. Only the server supplies layouts.

For [#3793](https://github.com/cybersicilian/exilecraft/issues/3793), follow Cordage → Read a
Multiblock Plan → Set the Sifter in Place → Sifter. Check Materials, Grid, a blocked hologram,
a rebound Ledger key, formation and one paid batch. Try a shared Sifter without building it.
From Plan Ahead, check a future plan, then an unlocked multi-size plan with a saved folder
filter active. Verify the return arrow restores the selected step and search. In Act 6 with
blueprints enabled, check the page name and copying opposite corners.

### First Run

Read **First Run** below the checklist, including on earned goals and in **Plan Ahead**.
The checklist determines credit. A fort needs a complete empty-hand inspection. A hand-fed
machine credits its operator. A component goal asks for the item, even if you build later.
For production lines, follow **Working the Line** in Act 2. The last core shows the bill.
Use it again to finish. A preview, interrupted line or moved reserve earns no credit.

### Operator Goals

The build and the first successful use can belong to different players. A hand-fed frame
credits the stroke that makes a product or applies the effect. For an automatic machine,
use a formed part and stay within 16 blocks of its controller for the next result. Inspect
a complete post before it fires or acts. Repeat the interaction if you leave, the controller
unloads, or 20 minutes of game time pass. A visit alone gives no credit.

For installations with a route goal, use a Smart Observer facing the named station and put
a Machine Core behind it. Complete the order through that station. A core facing several
valid alternatives at the same step gives no station credit. Point it at just one. Some
controllers also credit a completed recipe or power delivery directly. Each checklist
specifies which actions count. Addons count when their connected host finishes a recipe.

The generator joins the plan family or the node’s explicit `operates` ID to
`tools/advancements/operations.json` and `installation_operations.json`. Hand-fed entries
supply only the purpose. Costs, doses and yields come from the machine definition.
Installations use their Shift tooltip notes. Keep construction and operating text separate
from rewards. The core book checks which production routes are available in the current pack.

## Ordering steps within an act

Keep material prerequisites in `tools/stages/needs.txt`. The advancement generator restores each route
marker’s display parent as a real prerequisite and anchors independent starts to their act. Edit
`tools/advancements/journeys.json` for additional narrative order. Each adjacent pair adds a prerequisite.
Use bare spine IDs in `route` and tab node IDs in `side`. A side path may branch from a main step.
Only the record waits. Early actions still count, alternative ways stay grouped and machine locks do not change.
The display tree follows the deepest ancestor whose resource conditions the child satisfies. The checklist shows
the full requirements even when the tree skips a conditional parent. Existing combined checklist keys stay
intact. Additional prerequisites can delay credit on existing saves until the chain catches up.

The planning chart reads `assets/exile_core/progress/routes.json`, generated from the final requirement groups,
criterion targets, item and mod conditions. Only public entries are indexed. Client projections never award
progress. Regenerate with `python3 -B tools/advancements/gen.py`. It writes the route order and roles to the client tab
index for the Ledger and map. Check with `python3 -B -m unittest discover -s tools/advancements` and
`python3 -B tools/wiki/test_map_roles.py`.

## Authoring a tab

Sources are `tools/advancements/tabs/<tab>.json`; `python3 tools/advancements/gen.py` writes the advancement JSON,
the tab's sidecar and the lang, and `--check` fails when anything is stale. Never edit generated files.

```json
{
  "tab": "landfall", "mod": "exile_core", "act": 0,
  "title": "Landfall", "description": "Washed up with nothing.",
  "icon": "minecraft:flint", "background": "exile_core:textures/gui/advancements/backgrounds/landfall.png",
  "opens": [ { "kind": "hint", "trigger": "exile_frontier:wake" } ],
  "nodes": {
    "clay": {
      "parent": "fire", "after": ["exile_core:landfall/stump"],
      "frame": "task", "icon": "minecraft:clay_ball",
      "title": "Clay", "description": "The riverbank is slick with it. Fired, it would hold water.",
      "criteria": [ { "kind": "have", "match": "minecraft:clay_ball", "count": 4 },
                    { "kind": "hint", "trigger": "place", "match": "exile_core:pit_kiln" } ],
      "notes": ["exile_core:first_clay"], "flags": ["pottery"], "give": []
    }
  }
}
```

| Field | Meaning |
|---|---|
| `tab`, `mod` | Ids are `<mod>:<tab>/<node>`; the root is `<mod>:<tab>/root`. Output goes to that mod's resources. |
| `act` | Act tabs only (0-10). The tab's root is the act's opening; it loads whatever mods are missing (no mod conditions), so its icon must be vanilla's or the tab mod's. |
| `opens` | The root's criteria. An act tab without `opens` opens when the previous act's root and every `required` node of its tab are earned (a node whose mod is missing is skipped; the root keeps acts in order). A trade tab needs `opens`. |
| `any`, `frame` (tab) | On the tab: `any` makes one of `opens` enough; `frame` is the root's frame (default `task`). |
| `sequence` (tab or node) | When true, the display parent joins `after`. Actions still count early. A node can override the tab default. In Landfall, using a shared Sifter counts even if another player built it. |
| `plan_step` (act tab) | Name a local step with a plan from this act. The opening entry offers that plan as a suggestion. Explain when it helps in the description. |
| `plan` (node) | Supply a layout ID for preparatory or controller objectives. Formation and work criteria resolve automatically by family, including size and mirror variants. |
| `parent` | The node it hangs from (default the root); a bare id is this tab's. One parent (vanilla's tree). |
| `after` | More nodes that must be earned first, as one extra criterion. Bare ids are this tab's. |
| `frame` | `task` (default), `goal` (a station, a material, a place), `challenge` (a boss, or Act 0's capstone, Landfall's `turning`). An act tab's boss kill is its last required node, after its summoner; the boss's drop heads the next tab. |
| `hidden` | Shown only once earned. Use it for nodes found by stumbling on their subject. |
| `any` | `true`: any one criterion completes the node (default: all). |
| `required` | Act tabs: counts toward opening the next act (default `true`). |
| `notes` | Hint ids written into the Ledger's Diary when earned. |
| `flags` | Old Lead flags other systems ask for (`Progress.knows(player, "fire")`). New readers name the advancement. |
| `exists` | Items that must be registered for the node to load (`neoforge:item_exists`): a node for content not built yet, such as an unbuilt boss's kill keyed on its core. Until then it is dropped, and a dropped `required` or `after` node counts as met, so it never blocks the act chain. Its children must carry the same `exists`; hang other nodes from it by `after`. |
| `pillar` | Act tabs: required on every node, one of the ten pillars. Source only (never written to the generated files); the coverage check reads it. A trade node may carry one. |
| `gaps` (tab) | `{"<pillar>" or "required": "why"}`: why an act tab has no node for a pillar whose ladder cell is built or wired that act, or fewer than 15 required nodes. An entry that no longer holds, or has no reason, fails the check. |
| `give` | `item` or `item*count`, given when earned (a generated function reward). Rare; never XP or coins. |
| `icon` | Required. Pick a different item for every step in a tab, including its root. The Ledger, toast and wiki use it. |
| `recipe_items` | Optional ordered list of output IDs, e.g. `["legendary_monsters:eye_of_air"]` for a boss locator. Overrides item criteria and linked route choices. Use `[]` to omit previews. Run `tools/advancements/gen.py` to update `assets/exile_core/progress/recipes.json`. The wiki and Ledger look up the actual ingredients and process independently. |
| `description` | What to do and how, in plain words with numbers: where it is found, what makes it, which key. No diary voice, aphorism or design note. Every tab keeps it within 220 characters (`labels.py`). |

For `route_*` milestones, set `icon` on the step in `tools/stages/spine.json` and run `tools/stages/route.py`
before regenerating advancements. The first way supplies the default icon. A different icon can show the tool,
ingredient or result that distinguishes the milestone from that way. Keep the first way’s mod condition
(`requires`, generated) and check the rendered art at 16 px. Different item IDs can share a model.

Criteria (`kind`), using the pack's **match grammar**: an id, a glob with `*`, a `#tag`, alternatives joined by `|`.
Every criterion may carry **`say`**, its checklist line (at most 40 characters: "3 logs", "Place a pit kiln", "Kill the
Tolling Ring"). Every trade tab, and act tabs up to `LABELLED_THROUGH_ACT` in `tools/advancements/labels.py` (Act 10,
so all of them, since #1895), must say every criterion; a missing `say` elsewhere gets a stopgap line from the kind and match. `gen.py` writes the lines as
Better Advancements' keys, `betteradvancements.criterion.<advancement id>.<criterion name>`, into the tab mod's lang.
A node's `after` stays one criterion named `after` unless it names more than three steps; then it is one criterion per
step (`after:<id>`), so the checklist shows which are missing. Criteria are named by position (`c0`, `c1`...):
adding, removing or reordering a node's criteria un-earns it on every save that had it, and earning it again replays
its toast, so change an earned node's criteria only to fix it. Text (`title`, `description`, `say`) changes freely.

| Kind | Fields | Trigger written | Counts |
|---|---|---|---|
| `have` | `match`, `count` | `exile_core:holding` | items carried across the inventory, read every 2 s |
| `hint` | `trigger`, `match`, `count` | `exile_core:hint` | hint-trigger events (`pickup`, `place`, `craft`, `eat`, `stockpile`, `night`, `hungry`, `respawn`, other mods' `ns:name`) |
| `kill` | `match`, `count` | `exile_core:slain` | kills by anyone within 48 blocks of the player (bosses are fought together) |
| `skill` | `skill`, `level` | `exile_core:skill` | the skill's level, read every 2 s |
| `biome` | `match` | `exile_core:where` | standing in a matching biome |
| `dimension` | `match` | `exile_core:where` | being in a matching dimension |
| `advancement` | `match` | `exile_core:earned` | having every named advancement (alternatives: any). A name whose node was dropped with its mod never blocks, and alternatives none of which loaded count as met |
| `raw` | `trigger`, `conditions` | as given | an escape hatch for a vanilla criterion |

Progression's own hint triggers (each an `ExileHints.fire` at the moment it names, #907):

| Trigger | Fires when | Subject |
|---|---|---|
| `exile_core:room` | a home is scanned, once per typed room, every scan (a state: never count it) | the room's type |
| `exile_core:stump_inlaid` | a cell of a crafting stump is inlaid (Garnet Beads) | none |
| `exile_core:limb_treated` | a bandage or splint goes on a hurt limb (credits the healer) | the item |
| `exile_core:grave_recovered` | a player breaks open their own grave (GraveStone) | `own` |
| `exile_core:brew` | a cauldron brew holds an effect this player never brewed before | the effect id |
| `exile_core:catch` | a fish comes off the hook | the item |
| `exile_core:formed` | a player forms a multiblock with a hammer (`FormService`, #2700) | the machine's id (`exile_core:windmill`) |
| `exile_tinkers:socket` | a gem is set in a tool at the lapidary | the gem |
| `exile_commons:trade` | a town stall trade settles | the ware key or commodity |
| `exile_commons:sell` | the town (or a buyer) completes a sale at a player's Salepoint (`TownSalepoints`, #3283; queued until login if away) | the sold item id |
| `exile_frontier:fork_struck` | the Cracked Tuning Fork calls the Tolling Ring down | `tolling_ring` |
| `exile_core:event_survived` | a player lives through an ordeal to its end (`Ordeals`: lunar events, storm nights, invasions won) | the ordeal's id |
| `exile_core:in_season` | a ripe crop is harvested in its Serene Seasons season | the crop block |
| `exile_core:replant` | a right-click harvest puts the seed back | the crop block |
| `exile_core:stomp` | grapes stomped in Vinery's grapevine pot turn to juice (`VineryStompMixin`) | the pot block |
| `exile_core:salted` | a raw cut is salted at the crafting grid | the salted item |
| `exile_core:cured` | a player takes a cured cut down from a larder hook or a curing chamber chain (`CuringRack.cure`) | the cured item |
| `exile_core:pickled` | a player takes a pickled batch out of a pickling crock (`PicklingCrockBlockEntity.pickle`) | the pickled item |
| `exile_core:cannon_fired` | a Create Big Cannons round leaves a cannon the player sits at (`CannonShots`; at most once a second) | the round's entity id |
| `exile_legends:ask_done` | the player's goods close an ask on the reeve's notice board (`ReeveHooks`) | the commodity |
| `exile_frontier:harmonized` | a running Harmonizer tunes sour ground back; fires for every player within its reach + 4 (`HarmonizerBlockEntity`; at most once in 5 s) | the Harmonizer block |
| `exile_core:rail_between_towns` | a train a player rides calls at a station in a town other than the last town station it called at with them aboard (`RailTowns`, `TrainTownRunMixin`) | the town's name |
| `exile_core:placed_aboard` | a player places a block where a Sable sub-level (a ship) holds the spot (Exile Compat `sable.PlacedAboard`) | the block |

Riding a train is vanilla's `started_riding` with the vehicle `create:carriage_contraption` (Slag Regent's Running a line).
Nodes that a mod's own advancement already proves name it with the `advancement` kind: Create's `create:packager`
(Foundry Keeper's Boxed and labelled) and Aeronautics' `aeronautics:head_in_the_clouds` (Hot air).

Blocks that code sets for the player fire `place` themselves, as if placed: a lit charcoal pit
(`exile_core:charcoal_pit`, `CharcoalPitBlockEntity.tryLight`) and a new pit kiln (`exile_core:pit_kiln`,
`PotteryEvents`).

Counted kinds keep a per-player tally keyed by trigger and match (the `exile_core:tallies` attachment), so two nodes
counting the same thing share it. Every file whose criteria name another mod's id gets a `neoforge:mod_loaded`
condition, so a missing mod drops the node instead of failing the load.

## Code

- `exile_core/progress/`: `ProgressTriggers` (the six triggers), `AdvancementFilter`, `ProgressTabs` (the sidecars in
  `data/<ns>/exile/tabs/<tab>.json`: root, act, required nodes, notes, flags), `Acts` (the act from the act tabs'
  roots; `Acts.of`, `Acts.listen`), `Progress` (`has`, `knows`, `next` for the Wayfinder), `ActCard` and the client's
  `ExileToast`, `ActCardClient`, `ActFogClient`.
- The Ledger keeps its other spreads; its Advancements page is the whole tree, and the only one.
- The Wayfinder's Help (`exile_commons` `Guide`) names the next node of the player's current act (`Progress.next`: a
  required node before an optional one, one whose earlier steps are earned before one still waiting, then the furthest
  along in its own steps (an `after` is readiness, not progress); ties go to tab order; hidden nodes never), reads out
  its description and sketches its icon. A required node must never wait on a hidden one: the Wayfinder would name it
  forever (`walk.py` below). Town refusals are spoken by the refusing resident and by the Wayfinder; they no longer sit in the Ledger.
- Op commands: vanilla's `/advancement grant|revoke`.

## Checks

Coverage (`gen.py`, on write and `--check`, #1410): every act tab has a node in each pillar its act's ladder cell
(`docs/progression/ladder/*.json`) marks built or wired, and 15 required nodes, or says why in its `gaps`. Marking a
ladder cell built or wired therefore asks its act's tab for a node.

`python3 tools/advancements/gen.py --check` (stale output, unknown parents or `after`, missing icons, lang, a written
tab's missing `say` or long description), and
`python3 tools/advancements/check_ids.py` (every item, mob and dimension a criterion names has a live ledger row or is
one of our mods', not cut or merged; an icon is an item, never one of our blocks with no item: NeoForge reads
advancements leniently and drops a display it can't read without a word, so the node loads unseen in the tree and
unnamed by the Wayfinder, as Landfall's Awake and Stockpile did until 2 Dec (a block with an item model but no
registered item, as the Foundry's descent gate, gets past it: the GameTest below catches those); an icon that is one
of our Dynamic Trees seeds needs `exists` on it, since it is registered only with Dynamic Trees; a criterion whose every alternative
belongs to a later act than its tab warns), and
`python3 tools/advancements/walk.py` (a new player who only does what the Wayfinder names, over the generated tabs:
it must finish every required node of the written acts, never be named a hidden node, and never be named one node over
and over; later acts' findings print as notes, #1895).
GameTests: `ProgressGameTest` (triggers, act from roots, filter), `WayfinderGameTest` (the same walk in game over
Exile Core's tabs; every loaded node has a display; a lit charcoal pit counts as placing it),
`FrontierWayfinderGameTest` (the walk and the display check again on Frontier's server, which adds Acts 1-3; nodes
needing mods that server lacks are dropped, as in a pack without them: a node whose icon comes from another mod's
content, such as the Fruit Graft's Dynamic Trees seed, carries `exists` on that icon), `ToastClientCheck` in the dev
client.
