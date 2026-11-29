---
name: ledger-ui
description: Exile Core's Ledger (skills menu), contextual HUD ticker and nearby-storage sheet: where they live, keys, follow-up issues
metadata:
  type: project
  modified: 2026-11-29T04:32:16.370Z
---

Merged into user/Ian on 2026-11-29 (PR #222, thread "Build skills menu and Eco-style HUD"):
- **The Ledger** is the skills menu (#51). It lives in Exile Core `ledger/`. Pages are built on the server in `LedgerView` and choices go through `Ledger.Act`. The screen is `ledger/client/LedgerScreen`, a book drawn over the live world with these spreads: Self, Feats, Settle, Make, Fight (with constellations), Meals, Body.
- **Key J** opens the Ledger. K clashes with Iris's shader toggle. Pack default keybinds (Yosbr) are owned by the shader-pack thread; the keys are listed on #205.
- **HUD**: a gain ticker right of the hotbar, a reminder when a pick becomes free, and "No calories, no XP" when empty. The body figure shows only while the player is hurt, treated or sick.
- **Nearby storage** lives in `storage/nearby/`: a sheet on the inventory with a reach of 4 blocks. It supports take, search with in-world outlines, and stack to nearby.
- **Follow-ups**: #217 purse and Resonance on the Self page (waits on PR #206 and a player Resonance pool), #218 sprites (art), #219 playtest and reach growth.

Related: [[design-principles]], [[progression-ledger]]
