# Feedback is diegetic

One-mod rule (Ian, 2026-11-29): **no expository on-screen text; feedback is diegetic.** The world tells the player
what happened: sounds, particles, ghosts of what's needed, a small brass dial, block states, item wear. Detail goes in
the Ledger (key J) and in tooltips. Remove text, don't restyle it.

## Never

- `player.displayClientMessage(..., true)` (the action bar) in any Exile mod.
- `sendSystemMessage` (chat) for game information. Commands are the exception. Remaining chat uses are #244.
- Words or numbers on the HUD.

## Use the cue kit (`exile_core/cue/Cue.java`)

| Call | When | What the player sees |
|---|---|---|
| `Cue.no(player, pos)` | it won't | a dull "doesn't fit" knock (decorated pot) and a puff of dust |
| `Cue.no(player)` | an item used in the air won't | the same, at the player's hands |
| `Cue.want(player, pos, stacks...)` | it won't, and needs something | the knock, and a ghost of each needed item in turn over the block |
| `Cue.show(player, pos, stacks...)` | what this is set to make | the ghost without the knock (a clay form, a dish) |
| `Cue.glance(player, pos, Gauge, share, holds...)` | how far along | a brass dial over the block, filled to `share`, tinted by `Gauge` (HEAT, FILL, FUEL, WATER, PROGRESS...), the held item in its face |
| `Cue.mark(player, pos)` | point at a spot | a silent dust puff (a kiln's unlined side, the cold hearth under a crucible) |
| `Cue.done(level, pos)` / `Cue.took` / `Cue.burst` | it worked | shared sounds and motes for everyone near |
| `Cue.spent(player)` | out of calories | the calorie bar shudders |
| `Cue.of(tag)` | a ghost of "anything in this tag" | up to eight tag members, cycling |

Refusals and glances go only to the acting player; successes are heard by all nearby.

## Other homes for information

- **First-steps hints** are written into the Ledger's **Notes** spread (`hints/ExileHints`, data in `exile/hints/*.json`).
  The HUD shows only a quill mark. Story lines (sealed doors, Recall learned) are hint data too.
- **The HUD** (`ledger/client/LedgerClient`): skill ticker is icon plus bar; a red bookmark flutters when picks wait;
  sickness is coloured drops by the body figure; the full adrenaline bar glints.
- **Readable things are drawn on the block**: memorial and headstone text (`exile_legends/memorial/client/CarvedTextRenderer`).
- **Conditions and figures** go in tooltips (boss summon items have a lore line) or the Ledger (table effects on Meals).
