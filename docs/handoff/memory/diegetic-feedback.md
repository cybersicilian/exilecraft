---
name: diegetic-feedback
description: Ian's rule (29 Nov 2026) that the pack never shows expository on-screen text; how Exile mods give feedback instead (the Cue kit)
metadata:
  type: feedback
---

Ian, 29 Nov 2026, while playtesting: action-bar text above the hotbar is "fucking ugly" and "a horribly expository way to share information". Rule: **no expository on-screen text; feedback is diegetic.** Remove the text, don't restyle it.

**How to apply (every Exile mod, every new feature):**
- Never call `displayClientMessage(..., true)` (action bar) in our mods. Use Exile Core's `cue.Cue` instead: `Cue.no` (dull pot-knock + dust: it won't), `Cue.want` (knock + a ghost of the needed item(s) bobbing over the block), `Cue.show` (ghost without the knock: what this is set to make), `Cue.glance` (small brass dial filled to a share, tinted by `Cue.Gauge`, the held item in its face; no numbers), `Cue.mark` (silent dust puff to point at a spot, e.g. a kiln's unlined side), `Cue.done`/`Cue.took`/`Cue.burst` (successes everyone near hears), `Cue.spent` (out of calories: calorie bar shudders).
- First-steps hints are written into the Ledger's **Notes** page (newest first); the HUD shows only a quill mark. Story lines that used to be chat (sealed doors, Recall learned) are hint data so they land in Notes too.
- HUD carries no words or numbers: skill ticker is icon + bar, a red bookmark flutters when picks wait, sickness is coloured drops, adrenaline-ready is a glint.
- Exact figures go in the Ledger or tooltips (e.g. summoning conditions are item lore lines). Readable things are drawn on the block (memorial/headstone text renderer).
- Implemented in PR from thread "Replace hotbar text with in-world cues" (branch claude/project-thread-vllzhc). Leftovers (chat dialogue, Town Ledger info, title cards, Oritech fork, third-party mods) are tracked as GitHub issues.

Related: [[design-principles]], [[ledger-ui]].
