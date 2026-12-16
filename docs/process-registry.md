# Processes: one registry, every surface

Ian, 2026-12-06: "The diegetics processes are cool, but I don't know what block does what, how to do anything, if I
have all the processes, what the steps are or the goals are – we really need to refine it because right now I'm not
even sure if everything I want is working."

Before this there was no list of processes anywhere: each lived only as a hint paragraph (and 19 had none), so nothing
in the game or the repo could say what exists, what it is for, or whether it works. Now one registry names every
diegetic process once, and every surface reads it.

## The registry

`mods/exile-core/src/main/resources/assets/exile_core/exile_processes/<family>.json`, one file per family (hand,
metal, food, science, storage, land, power, town, looks). Any mod may add its own file under its own namespace.

```json
"crucible": {
  "act": 0, "skill": "smithing",
  "blocks": ["exile_core:crucible", "exile_core:*_mould"],
  "hint": "exile_core.hint.process.crucible",
  "kit": "pottery",
  "in": ["minecraft:raw_copper"], "out": ["minecraft:copper_ingot"],
  "feeds": ["assembly"],
  "steps": 4,
  "tests": ["CrucibleGameTest", "CopperCastingGameTest"]
}
```

- `blocks`: ids, globs or `#tags` the process is worked at. `hint`: the text key of its how-to card. A process with no
  block of its own leaves `blocks` out: one worked with a tool in the hands (the mortar), on an item (the quench) or
  with a card fired by a craft or a strike (gem setting, which shares the vise with `vise`). It is listed and met like the
  rest, and its card stands where it fires; no block tooltip names it.
- `cards` (optional): the text keys of other cards that teach it, such as the one its own block stands on first look when
  `hint` fires on a pickup. They show the same steps, and meeting any of them counts. The audit faults a block's card
  that no process lists.
- `in`, `out`: item ids or `#tags`, drawn as icons. `feeds`: other process ids.
- Words are lang keys, so every surface says the same thing: `exile_core.process.<id>` (name), `.goal` (one plain
  sentence: what it is for), `.step.<n>` (one imperative line each).
- `lit` (optional): which step the card lights for the step a block says is next, by its key: `load:<what>` (`load:fuel`,
  `load:piece`), `stroke` (or a named one, `stroke:bellows`, which falls back to `stroke`), `take`, `wait`, `blocked`. `"lit": {"load:fuel": 2, "stroke": 3, "take": 4}`. Layer 3 of
  docs/diegetic-tells.md.
- `icons` (optional): one item id or `#tag` per step, the thing that step is done with or to. The card draws each beside
  its step in place of the number, and, with a step lit, folds the steps to a strip of these icons, the current one
  framed in gilt and the done ones veiled (icons before words; Ian, 2026-12-07, of the crucible's card: "the diegetic
  toolcards aren't helpful"). A step without one keeps its number. `"icons": ["minecraft:campfire", "minecraft:raw_copper", ...]`.
  Every process fills it (#2679); `tools/diegetics/audit.py` faults a list whose length differs from `steps` and
  counts a process without one as a gap.
- `kit`: the creative test kit in `tools/diegetics/pack`. `tests`: GameTest classes that cover it.
- Processes that had no card got one in `data/exile_core/exile/hints/process_steps.json`: the card's text is the goal.

## What reads it

| Surface | Answers | Code |
|---|---|---|
| Block item tooltip | "What does this block do?" In → out as icons (Alt for names), the goal, act and skill | `process/client/ProcessTooltip` |
| How-to card | "How do I do it?" The goal over numbered steps, instead of a paragraph | `hints/client/HintCards.stepped` |
| Ledger, Craft chapter, Processes page | "Do I have them all? What are the steps and goals?" Every process by act, ticked when met; searchable, filtered by family or met; the picked one's goal, in → out, blocks, steps, what it feeds | `ledger/client/ProcessesPage` |
| `tools/diegetics/audit.py` | "Is everything I want working?" Blocks registered, card, words, kit, GameTests, skill, feeds | writes `docs/process-audit.md`, `docs/process-checklist.md` |
| Playtest checklist | "Does it work in game?" Kit by kit, each step to tick | `docs/process-checklist.md` |
| Command centres | "Can a hub run it, to the Cooking for Blockheads bar?" Each process's hub (`"hub"`, or `"none"` with a `"standalone"` reason); each hub's manual, pick, moves, timing and stages checks | `tools/diegetics/hubs.json`, docs/process-command-centers.md |

A process counts as met when its card's text key is in the Diary (the card has stood once, or H stood it).

## Adding a process

1. Add its entry to the family file (or a new family file).
2. Add its English: name, goal, every step. Plain words, one action per step, figures where they matter
   (docs/feedback.md § Plain words).
3. If it has no card yet, add one to `process_steps.json` (trigger `look`, match its blocks, text its goal key).
4. Run `python3 tools/diegetics/audit.py`; fix every FAULT. It rewrites the audit and the checklist.

## Still to come

- **Live step lit**: landed for the blast furnace, kiln, pit kiln, cauldron, cook's table, crucible (through its
  moulds), crafting stump, salt pan, forge (the workpiece) and lab (`lit`, #2542). The others have no block that says
  a next step yet (no station, or a `Tell` with a dial only); a process gets its `lit` map once one does.
- **Why-marks** on refusals (layer 1, #2540) and the **next-step mark at rest** (layer 2, #2541) have landed.
- **Ponder scenes** (layer 5, #2544) should follow the registry's step order.
