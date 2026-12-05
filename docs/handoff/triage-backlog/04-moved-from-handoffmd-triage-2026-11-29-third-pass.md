[← Triage backlog (index)](../triage-backlog.md)

## Moved from HANDOFF.md Triage (2026-11-29, third pass)

- Agents: [#591](https://github.com/cybersicilian/exilecraft/issues/591) medium: an Exile Commons hook that turns Ribbit merchants' hard-coded amethyst trades into coin trades and drops their enchanted-gear trades; done when a GameTest shows a Ribbit's offers in coins.
- Agents: [#662](https://github.com/cybersicilian/exilecraft/issues/662) small: food-table rows for Expanded Delight and Kaleidoscope, one peanut, one cinnamon; done when both food files exist and the checks pass.
- Agents: [#560](https://github.com/cybersicilian/exilecraft/issues/560) medium: boss primitives, starting with a multipart-hitbox spike on the Tolling Ring after `claude/frontier-art-14` merges; done when a GameTest matches hitboxes to bones and the built four run on the shared core unchanged.
- Agents: [#520](https://github.com/cybersicilian/exilecraft/issues/520) medium (dev client): drawing maps by skill (per-pixel detail, Core `SurveyRules` over IMC), the atlas screen, merging maps at a cartography table; done when the issue's Done-when holds.
- Agents: [#610](https://github.com/cybersicilian/exilecraft/issues/610) small (at the #632 boot): Superb Warfare (docs/warfare.md) in a world: config holds, ores and chest loot gone, the CIWS shoots fireballs down and spares IFF carriers and townsfolk; done when the issue's points are shown and the numbers set in data.
- Agents: [#609](https://github.com/cybersicilian/exilecraft/issues/609) large: Superb Warfare's perks as gun modifiers at the vise (Exile Tinkers; the mapping is in docs/warfare.md); done when each new modifier seats on both gun mods with a GameTest.
- Agents: [#666](https://github.com/cybersicilian/exilecraft/issues/666) small (needs the content index): regenerate and check Abridged, Barbeque's, Crabber's and Dusty (build.py, gen_looks, matrix, merges, holes); done when they run clean and the outputs are committed.
- Agents: [#646](https://github.com/cybersicilian/exilecraft/issues/646) medium: Goety's crafting rituals onto Ars' apparatus (generator rewrite); done when every kept `goety:craft` ritual is an apparatus recipe or listed as staying, and `check_datapacks.py` is clean.
- Agents: [#645](https://github.com/cybersicilian/exilecraft/issues/645) medium: Resonance Bridge adapter for Goety's soul energy; done when foci and rituals draw on the body bar and the Totem of Souls is cut.
- Agents: [#669](https://github.com/cybersicilian/exilecraft/issues/669) medium: the lich form in Exile Core (no bodily needs, multiplier from the home alone); done when the rules test and each need's tick cover a lich.
- Agents: [#670](https://github.com/cybersicilian/exilecraft/issues/670) small: Jump Over Fences' hop gated by Agility; done when a test shows the hop below and at the level.

Agents:
- #77 then #78, #82, #83, #85, #87 (review and merge, Ian): the Exile Core slices; done when merged and a dev client plays each system once.

Human (Ian):
Moved 2026-11-29 15:50 (size limit):

- Human (Ian): [#473](https://github.com/cybersicilian/exilecraft/issues/473) small: verdicts on the SevTech wave (4 staging ideas, 6 mods); decide the shared act first (#262). Done when every row has a verdict.
- Human (Ian): [#423](https://github.com/cybersicilian/exilecraft/issues/423) small: invasion and Command Post calls (more invasions per rung, who moves in after a victory, post recipe, act, height, art); done when each is answered in the design document.
- Agents: [#234](https://github.com/cybersicilian/exilecraft/issues/234) small (needs the client slot free): launch the pack client once, run `keybinds.py --report <instance>/logs/exile-keys.tsv`, fix any CLASH, and try the checks on #234 (R with and without a chisel, falling, a Create seat); done when the report shows no pair outside the shared keys and each check passes.
- Agents: [#528](https://github.com/cybersicilian/exilecraft/issues/528) medium: Spellcraft's Core slices (Ian said yes 2026-11-29; slice 1, the ten damage glyphs, is on main). Next: finish Core's `spellcraft/` from `wip/spellcraft-528` (GlyphSchools, StainTicks, ArsSpellcraft, IronsSpellcraft), then concentration and dual-cast GameTests, fallen stars, loot and words; done when each slice's box on #528 is ticked.
Human (Ian), older:
- #3 small: make the Prism instance and register it in Modlab.
- #9 medium: Frontier's client playtest (seven checks listed on the issue; needs the Mac's client).
- #179 small (needs the client slot free): boot a separate client test instance to a singleplayer world with every mod and exile_compat; add BOOT_CLIENT=1 to boot-test.sh; done when BOOT-TEST.md records it.
- #178 medium: restore the Immersive Portals and Sable hooks a later overwrite discards (ChunkMap.getPlayers first); done when each is patched or recorded harmless.
- #150 small: play-test Immersive Portals with Sable ships and Create contraptions in the first-look client (exile_compat, Immersive Portals and the spark config in the instance); done when each check in the issue is noted in BOOT-TEST.md.
- #89 small: review the Magic tab (one magic system on Iron's Spells, foci, constructs, accessories).
- #58 small: review the flora, fauna and food draft.
- #63 small: review the Alchemy tab (roster, cauldron map, Alchemy as its own skill; flask and draught properties now verbs).

**Agents can pick up:**
1. [#243](https://github.com/cybersicilian/exilecraft/issues/243) — small — land the arrival GameTest from its patch on `user/Ian`, guard Core's `ledger_hud` login payload for mock players, and fix the stale resident docs. Done when `:exile-frontier:runGameTestServer` passes with the mock player.
2. [#1](https://github.com/cybersicilian/exilecraft/issues/1) — medium — establish Java 25, locate or install Minecraft, register Modlab, build and run the client.

## Moved from HANDOFF.md Triage (2026-11-30 night)

- Agents: [#1319](https://github.com/cybersicilian/exilecraft/issues/1319) small: stop Seamless Loading Screen crashing on world leave; done when leaving a world in a client doesn't crash. [#1320](https://github.com/cybersicilian/exilecraft/issues/1320) small: keep armour and heads out of `exile_tinkers:accessory` and cover every rarity it rolls; done when a 10-min idle logs no AffixLootRule errors. [#1317](https://github.com/cybersicilian/exilecraft/issues/1317) medium: world generation keeps up with fast flight.
- Human (Ian): [#1264](https://github.com/cybersicilian/exilecraft/issues/1264) small: Every Compat's Handcrafted furniture for every wood (287K states) or a short list.
- Agents: [#1263](https://github.com/cybersicilian/exilecraft/issues/1263) small: measure the heap with one recipe index (EMI is out); done when the histogram is in docs/memory-budget.md.
- Agents: [#1266](https://github.com/cybersicilian/exilecraft/issues/1266) medium: the skill passives still waiting on systems (Arcana resonance and crystals, machine speed, survey radius, tailoring quality); wire each when its system exists, or rewrite it as a verb.

## Moved from HANDOFF.md Triage (2026-12-02)

- Human (Ian): [#1611](https://github.com/cybersicilian/exilecraft/issues/1611) small: crossings with shaders on: an Iris mixin that keeps the globe's pipelines (VRAM), or accept a ~2-4 s freeze.
- Human (Ian): [#1522](https://github.com/cybersicilian/exilecraft/issues/1522) small: look at the redrawn Specimen Glass (verdigris reliquary on a deepslate plinth) and Reckoning Board (deepslate dial, ten studs) in a client.
- Human (Ian): [#1308](https://github.com/cybersicilian/exilecraft/issues/1308) small: playtest look at the Twilight Forest with Dynamic Trees (structures, dark forest canopy).
- Agents (one game slot): [#1736](https://github.com/cybersicilian/exilecraft/issues/1736) small: `StaticTreesGameTest` in the full pack and one look at the biomes whose static trees went; done when each line on the issue is seen or fixed.
- Blocked: [#1685](https://github.com/cybersicilian/exilecraft/issues/1685) medium: each capital at its faction's seat in the site ledger, after #1421.

## Moved from HANDOFF.md Triage (2026-12-04, size limit)

- Agents (GameTest slot): [#1945](https://github.com/cybersicilian/exilecraft/issues/1945) small: run `AlarmGameTest` and `PostSurveyGameTest`; done when both pass.
- Agents (one game slot): [#1891](https://github.com/cybersicilian/exilecraft/issues/1891) small: a new world's Foundry, every level and the three modelled blocks, by the issue's list; done when each is seen and the four Foundry GameTests pass.
- Agents: [#1970](https://github.com/cybersicilian/exilecraft/issues/1970) medium: Skald P1, vocabulary `exile.realm` from the Java enums and the `Tree` codec for IR; done when the parity test fails on a missing entry and the sample's IR round-trips through Java.
- Agents: [#2076](https://github.com/cybersicilian/exilecraft/issues/2076) small: Curios slots in trial loadouts, backups and the fight log (a `compat/curios` helper); done when a ring and ammo round-trip.
- Agents: [#2111](https://github.com/cybersicilian/exilecraft/issues/2111) medium: order lines carry authored beats (`story/OrderBeats`), then [#2112](https://github.com/cybersicilian/exilecraft/issues/2112) the core factions as data; done when seed 2027 prints each core faction's line, five beats round a cast crisis, `Checks` passing (docs/factions.md).
- Agents: [#2097](https://github.com/cybersicilian/exilecraft/issues/2097) small: rebake the Slag Regent through the stump and self-collision passes once its drafts land; done when `boss_checks.py --only slag_regent` reports no problems.
- Human (Ian): [#1897](https://github.com/cybersicilian/exilecraft/issues/1897) small: walk the Grove of Einhar on a new world (all mods built 3 Dec; `SKIP_BUILD=1` install, since the untracked law work's test fails); agents run `EinharsGroveGameTest` in the GameTest slot; done when the issue's boxes are ticked.
- Human (Ian): [#1890](https://github.com/cybersicilian/exilecraft/issues/1890) small: walk the Foundry from the Wake Hall to the Descent and wake the Keeper, listening; all eight tracks are in. Agents fix what he reports.

## Moved from HANDOFF.md Triage (2026-12-04, hand-off snapshot)

- Agents: [#1811](https://github.com/cybersicilian/exilecraft/issues/1811) small (boots as HANDOFF allows): see the marks (Angler, Builder, reeve, shops) change in a client, and the two-column talk box ([#1810](https://github.com/cybersicilian/exilecraft/issues/1810)); done when both are seen right.
- Agents (one game slot): [#1943](https://github.com/cybersicilian/exilecraft/issues/1943) small: see the Hearth and Kaplan's Keep in a new world's Core; done when the issue's boxes are ticked.
- Agents: [#1942](https://github.com/cybersicilian/exilecraft/issues/1942) large: Kaplan after slice 1 (the floor): Hand, Clamp, trespasser, hoist, adds, scenes, parts, the keep placing him; done when every GameTest in docs/bosses/23-kaplan.md passes.
- Agents (one game slot): [#2067](https://github.com/cybersicilian/exilecraft/issues/2067) medium: see Kaplan in a client (`/summon exile_frontier:kaplan`: the held axe, the leg solve's signs, the phase smokes), then `KaplanParts`; his remaining clips are [#2202](https://github.com/cybersicilian/exilecraft/issues/2202); done when he fights in a client on his own clips.

## Moved from HANDOFF.md Triage (2026-12-05, signatures pass)

- Agents: [#2268](https://github.com/cybersicilian/exilecraft/issues/2268) medium: sweep the ~59 stale worktrees and ~66 `ej/`/`claude/` branches; done when each is landed, filed as an issue or removed (clean, merged, idle only).
