# Feedback is diegetic

One-mod rule (Ian, 2026-11-29): **no expository on-screen text; feedback is diegetic.** The world tells the player
what happened: sounds, particles, ghosts of what's needed, a small brass dial, block states, item wear. Detail goes in
the Ledger (key J) and in tooltips. Remove text, don't restyle it.

## Never

- `player.displayClientMessage(..., true)` (the action bar) in any Exile mod.
- `sendSystemMessage` (chat) for game information. Commands (and Exile Lens, a dev capture tool) are the exception.
- Words or numbers on the HUD. One exception, at Ian's request (2026-11-29: "a location tag at the top next to a compass bar"): Exile Wilderness's compass bar and the location tag under it (`client/CompassBar`, `docs/worldgen.md` "On screen"), shown only while you carry a compass.
- Vanilla's tutorial toasts: Exile Core sets the tutorial step to none on every start (`client/ExileClient.noTutorial`).
- Title cards (`ClientboundSetTitleTextPacket`): the cryopod wake is its fade, hiss and frost, and a landmark rings a low bell; names go to the Ledger (#247, #348).
- Action-bar text from any mod: Exile Core's client drops every overlay message (`mixin/ActionBarMixin`) and logs each distinct key once as `Dropped action-bar text: <key>` in `logs/latest.log`. Read that after a playthrough to find third-party messages that deserve a cue (#245).
- The Oritech fork reports through `rearth.oritech.util.Cues`, which calls this kit by reflection when Exile Core is loaded.

The `git grep -n 'displayClientMessage\|setOverlayMessage' mods/exile-*` audit has two deliberate matches:
`ActionBarMixin` intercepts and drops overlay messages, and the dev-only Exile Lens reports a missing tour in chat
with `displayClientMessage(..., false)`. Neither sends game feedback to the action bar. Oritech and other third-party
mods are tracked separately in #245.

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

## Words that belong to the world (`exile_core/cue/Words.java`, also `Cue.say` / `Cue.read`)

| Call | When | What the player sees |
|---|---|---|
| `Cue.say(speaker, line)` | someone speaks (townsfolk, captives, pilgrims, a relic read aloud) | a parchment bubble over the speaker's head for everyone within 16 blocks, a murmur; it follows them and fades |
| `Cue.read(player, lines)` | the player reads a document (Town Ledger, reeve's board, census, a calling's list) | a parchment page opens (vanilla book view), laid out into pages |
| `Words.letter(player, title, from, body)` | news from elsewhere (an outpost's upkeep) | a sealed letter in the pack, with a rustle |
| `Cue.no(player, entity)` | a creature won't (turns away, refuses service) | the knock and dust at its head |

Bubbles are dialogue only, never figures or instructions; lists and figures go on a page.

## Other homes for information

- **Quests are Leads** in the Ledger's Leads spread (`docs/leads.md`): a quill scratch and the HUD quill mark when
  one changes, a red wax dab when one closes, never a toast or tracker text.
- **First-steps hints** are written into the Ledger's **Notes** spread (`hints/ExileHints`, data in `exile/hints/*.json`).
  The HUD shows only a quill mark. Story lines (sealed doors, Recall learned) are hint data too.
- **The HUD** (`ledger/client/LedgerClient`): skill ticker is icon plus bar; a red bookmark flutters when picks wait;
  sickness is coloured drops by the body figure; the full adrenaline bar glints.
- **Readable things are drawn on the block**: memorial and headstone text (`exile_legends/memorial/client/CarvedTextRenderer`).
- **Conditions and figures** go in tooltips (boss summon items have a lore line) or the Ledger (table effects on Meals).
