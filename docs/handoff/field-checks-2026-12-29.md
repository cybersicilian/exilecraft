# Field Checks for December 29

**2026-12-29 · Amenities #3807** · Seven independent craft pairs in lodges, sheepfolds and settler capitals. Java 21 source probe and pack audit passed. Live verification pending.

**2026-12-29 · [Content Review #3751](https://github.com/cybersicilian/exilecraft/issues/3751)** · .9 source includes kitchens, fishing, gearing, molten metals, Horse Power and spell routes. Keep saves and item IDs. Check casting, stock, fish, food credit, crank clearance and prior [review trials](http://exo/office/o-ccf1884fa338) with #3798. No experimental jar cuts. Do not reapply either patch.

**2026-12-29 · [Skill guides #3798](https://github.com/cybersicilian/exilecraft/issues/3798)** · All 163 Ledger and wiki skill blurbs share the English language file. Check with `python3 -B tools/wiki/test_skill_blurbs.py`. All 33 outstanding bonuses across 31 skills now have gameplay hooks ([#2421](https://github.com/cybersicilian/exilecraft/issues/2421)). Run SkillGainsTest and tools/skills/passives.py --check. Verify the optional mod hooks, menus and synced actions in the combined client and server.

**2026-12-29 · [Diary #3702](../../docs/dialogue/neighbours.md) #3798** · Saved portraits, recognized languages, day groups and ink sketches. Check scrolling and reload on paired .9.

**2026-12-29 · Food #3804** · Include 96e0474695 (Precision and Meals) in #3798. Paired .9 check pending.

**2026-12-29 · [Nightly .9 server source](https://github.com/cybersicilian/exilecraft/issues/3798)** · Eight .8 ticket and generated-sign sources carried into main with Chunky backpressure. Compile paired jars from current source. Check busy settlements and fresh terrain before release.

**2026-12-29 · [Village shelter #3790](https://github.com/cybersicilian/exilecraft/issues/3790)** · Humble settlements use wattle doors and straw beds. Straw bed heads count as homes. Furniture remains recoverable. 12 locality tests and 187 layouts across 15 regions passed. Check resident claims and theft in Survival.

**2026-12-29 · [Bench recipes #3802](https://github.com/cybersicilian/exilecraft/issues/3802)** · The world Ledger uses the active cells of general benches up to 6×6. Bare wood marks locked cells. Targeted Java 21, 16 tests and an offline Ledger fixture passed. Combined client pending.

**2026-12-29 · [Wordless gestures](../../docs/townsfolk-talk.md#without-a-shared-language) · [#3798](https://github.com/cybersicilian/exilecraft/issues/3798)** · Crouch with a stick to ask a resident to step aside (feet) or demonstrate their trade (upper body). Use a bandage to treat wounds. Check `town_gestures` and cue placement in the combined Nightly run.

**2026-12-29 · [How-to cards](../../docs/feedback.md) #3798** · 0801508d01 adds a clickable × alongside H. Offline input, projection and reentry passed. Verify aim, chat cursor and two viewers in .9.

**2026-12-29 · [Nightly .9 integration](https://github.com/cybersicilian/exilecraft/issues/3798)** · Reconciled wheel carry, first-week perks and Starheath, profile and feud regressions. 15 tale tests and paired profile fixtures passed. Use night9/check.py and check_reviews.py at cut. Recheck active changes, overlays and paired game tests.

**2026-12-29 · [Player changelogs](../../launcher/delivery/README.md#player-changelog-style) · [#3798](https://github.com/cybersicilian/exilecraft/issues/3798)** · Use the .9 draft in launcher/changes.json and current operator kit including release_notes.py. Review the final build and save guidance before publishing. Date and pin the released entry for offline history. No Worker deploy required. Signed [Launcher 1.1.6 build 107](https://github.com/cybersicilian/exilecraft/tree/launcher-v1.1.6-b107) is live [#3706](https://github.com/cybersicilian/exilecraft/issues/3706). Changelog-only patch on 106 through Nightly .8. Use build 108 or higher for the next update, including any rollback.

**2026-12-29 · Work previews [#3808](https://github.com/cybersicilian/exilecraft/issues/3808)** · Knapping, carving and anvil names moved to the Jade panel to keep cells clear. Eight mock checks passed. No build or client run.

**2026-12-29 · [Worldgen](../../docs/worldgen.md#bridges) #3798 #3497** · Check fresh bridges and forests. DT redwoods 1/3, landmarks 5/7 (#71).

## Earlier Trials

- Human, S, #3715 — On Nightly .6 verify owner, OP, denied guest and live key changes.

- Human, M, #3712 — Verify paired v7, horn effects, allied aid, pipes and FE. Check Battle and Peace at each stack, timed → star, restart, neutral, damage and repair.

- Human, S, #3713 — On Nightly .6 follow Lead, Silver and Dissonance with two players and verify private arrows and one gift per player.

- Human, M, #3711 — On Nightly .6 lift a partial melt, pour and forge a blank unaided. Check aim and heat on two clients.

- Agents, M, #3710 — Validate container hover and rejoin on .5 through Exilecraft.

- Agents, M, #3708 — Verify entry and rejoin on the paired release, then check the running SHA and split packet ID.

- Human, M, #3705 — On .6 check cold and rotated landings, wrong-slot gear, 11/12-car splits, two last sellers, a stale character prompt and the .5 board, tracks, freight and fork cases.
