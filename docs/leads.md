# Leads: the pack's quests

Ian (2026-11-29): "maybe we do need a robust quest system to help guide the player through." Leads are that system,
built to the one-mod rules: no second quest book, no expository on-screen text, verbs not numbers.

## What the player sees

- **A Leads spread in the Ledger (key J)**, between Body and Notes. Notes are what you have learned; Leads are what
  you mean to do next, written in your own voice.
- **One chapter per act**: Landfall (Act 0), The Tolling Ring (1), Shards and Steam (2), First Spark (3), the
  Foundry Keeper (4), Heat and Storm (5), The Warden (6), The Wither (7), The Ender Dragon (8) and Above the Sky (9).
  Acts 2 and 3 hold their verb leads only until the Splinter Matriarch and the Mossback Engine exist; Act 10 (the Reaches and the Dark Realm)
  waits on its content (#260, #434). The left page lists the chapter's leads: open ones in ink, the pinned one with a red
  ribbon in the margin, closed ones struck through. Small arrows by the heading turn between chapters. A closed
  chapter gets a brass flourish and a closing line.
- **The right page is one lead**: its title, a few lines of entry, then each step as a small sketch (the item, a
  tag's members in turn, a spawn egg for a beast) with a caption, a tally (`2/3`) or an ink tick. Done steps fade
  and are struck through. A ribbon at the top right pins the lead.
- **The book only knows what you know.** A lead is written in when the leads it follows close, or earlier when you
  stumble on its subject (picking up native copper opens Copper). There are no `???` rows.
- **Nothing on screen.** A step ticked or a lead written in: a quiet quill scratch and the HUD's quill mark. A lead
  closed: the cartographer's pen, and the quill mark's slip carries a dab of red wax. A chapter closed: a soft
  resonant chime, then the next act's title card (#775): letterbox bars like the kill cam's, "Act 1 · the Brass Age" and the
  act's name ("The Tolling Ring"; lang `exile_core.act.<n>` and `exile_core.act.<n>.age`) in the lower bar, and a low bell. It waits for a kill cam to finish. The inventory bookmark keeps a quill dot until the Leads page is read.

## What closing a lead gives (verbs, never numbers)

- It **opens** the leads that follow it.
- It writes its **notes** (first-steps hint ids) into Notes, if they are not there yet.
- It sets **learned flags** that other systems may read to allow a verb: `ExileLeads.knows(player, "exile_core:fire")`.
  Flags set so far: `exile_core:stump`, `fire`, `stockpile`, `pottery`, `casting`; `exile_frontier:steam`,
  `electricity`, `resonance`, `me_network`, `hardmode`. **Closing a lead gates no verb** (#261, default
  applied, Ian to confirm): anyone who learned a verb by doing it some other way keeps it, and running ahead already
  ticks the steps, so a gate would rarely bite and could only block. The flags stay data for later readers such as
  town folk dialogue and Notes.
- Rarely, it **gives** an item (`give`: a key, a page). No lead gives XP or coins.

## Data

`data/<ns>/exile/leads/*.json`, text in the mod's `en_us.json`. A file may declare a chapter and any leads; a lead
may name another file's chapter (Frontier's `awake` lead opens Core's Landfall chapter).

```json
{
  "chapter": { "id": "landfall", "act": 0, "title": "exile_core.lead.chapter.landfall",
               "closing": "exile_core.lead.chapter.landfall.closing" },
  "leads": {
    "clay": {
      "order": 10, "title": "exile_core.lead.clay", "body": "exile_core.lead.clay.body",
      "closing": "exile_core.lead.clay.closing",
      "after": ["fire"],
      "early": { "kind": "trigger", "trigger": "pickup", "match": "minecraft:clay_ball" },
      "steps": [
        { "kind": "have", "match": "minecraft:clay_ball", "count": 4, "text": "exile_core.lead.clay.step0" },
        { "kind": "trigger", "trigger": "place", "match": "exile_core:pit_kiln" }
      ],
      "notes": ["exile_core:first_clay"], "learn": ["pottery"], "give": []
    }
  }
}
```

| Field | Meaning |
|---|---|
| `after` | leads that must close first (ids without a namespace take the file's). A missing lead (mod not loaded) never blocks |
| `early` | one step that writes the lead in ahead of `after`. A lead with `early` and no `after` stays hidden until found |
| `ordered` | steps count only in order (default: any order) |
| `steps[].kind` | `trigger` (with `trigger`), `have`, `kill`, `skill` (with `skill` and `level`), `biome`, `dimension`, `advancement` |
| `steps[].match` | an id, a glob with `*`, a `#tag`, alternatives joined with `\|` |
| `steps[].count` | events for `trigger`/`kill`, items carried for `have` |
| `steps[].icon` | the item to sketch when the match isn't one plain item id |
| `steps[].text` | caption key (gets the count as `%s`); without one the page words it from the kind |

Triggers are the hint triggers, so anything that fires a hint feeds Leads too (`ExileHints.fire` calls
`ExileLeads.trigger` for every trigger, whether hints are on or not): `pickup`, `place`, `craft` (crafting grids and the
crafting stump), `eat`, `stockpile`, `night`, `hungry`, `respawn`, and other mods' such as
`exile_frontier:wake`, `exile_frontier:sealed` (descent, cast_lock, keeper_seal) and `exile_frontier:recall`.
`advancement` steps cover structures, dimensions and anything vanilla criteria can say.

## Rules

- **Steps are counted for every lead that is not closed**, written in or not. A player who runs ahead (twists cordage
  before the cordage lead exists) finds that step ticked when the lead is written, and the lead may close the moment
  it opens. Nothing is stuck behind the order the book expected.
- **Every step is sticky.** A `have` step done stays done if the items are used or dropped.
- **Kills are shared** with every player within 48 blocks of the beast, so a boss fought together closes the lead for
  everyone there. Everything else is per player, until the quest party lands (#262): players in a party share one book.
- State steps (`have`, `skill`, `biome`, `dimension`, `advancement`) are read every two seconds, on login, on a
  dimension change and when an advancement is earned.

Code: rules in `libs/exile-rules/.../rules/leads/` (`LeadBook`, `LeadProgress`, tests in `LeadsTest`); game side in
`mods/exile-core/.../exile_core/leads/` (`ExileLeads`, `LeadTable`, `LeadEvents`, `LeadsSaved`); the page in
`ledger/client/LedgerScreen#leads`. Op commands: `/exile leads list|reset|close <id>|forget <id>`.

The plot of every chapter, Act 0 to Afterlight, with the trade chapters, is [leads-plot.md](leads-plot.md).
Open work: the chapters' data #260, the quest party #262, trade chapters #906, new triggers #907.
Check the data with `python3 tools/leads/check_leads.py`: chapters, `after`, notes and lang keys, and every item,
mob and dimension a step names (`tools/leads/ids.py`). An id must have a progression-ledger row or be named in one of
our mods' `en_us.json`, and must not be cut or merged; that fails the check. A step whose every alternative belongs to
a later act than its chapter is printed as a warning. Tags, biomes and advancements are not checked, and an id under a
mod's catch-all row (`oritech:*`) passes on the row alone.

## Writing a lead

- First person, past or present, a few lines. Say what you noticed and what you think it would take, not how the
  machine works: the how-to belongs in a Note (`notes`), which the lead writes when it closes.
- Name the subject so a sketch can show it. Prefer `have` for things made (robust whatever made them) and `place`
  for stations; use `craft` only when the made thing is consumed at once.
- Give the closing line the new verb or place it opens ("A bark-bound tool strips logs by itself").
