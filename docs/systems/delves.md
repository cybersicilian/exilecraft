# System: delves, emergent dungeons, SCP and portals

What it is: the pack's dungeons come from the world's history. Every storied site the 300-year realm history leaves
(a razed town, a battlefield, a crypt, a beast's lair, a vault of lost heirlooms) is planned as a **delve**: a tree of
rooms whose every content cites an event, laid out by the world seed in its own dimension, entered from the site,
held by its own risen dead (trial chambers folded in), with Skyrim-style halls and a hoard. Beside it sit the
**Exile: SCP** specimens (the echo worlds' horrors in the ruins and the dark) and **Exile Portals**, the pack's own
see-through windows between dimensions that the delves, the factories, the ziggurat and the realm gates use.
Docs: [emergent-dungeons.md](../emergent-dungeons.md), [exile-scp.md](../exile-scp.md), [ziggurat.md](../ziggurat.md).
Code: `libs/exile-rules` `story/delve` (`Delves`, `Layouts`, `Halls`, `Rising`, `Anchors`); Exile Legends `delve/`;
`mods/exile-scp`; `mods/exile-portals` with Exile Core's `compat/portals/SeeThroughPortals`.

Status 2026-12-11: about 45% when this lane began, about 55% after its day (everything below is written and landed
unless it says otherwise; nothing in the delves or the 12-09 to 12-11 SCP batches has been compiled or seen in game).
The last 20% is Ian's build and play check.

## 100% means

| # | Outcome | Status |
| --- | --- | --- |
| 1 | Every storied site is planned as a delve from the history, laid out by seed, rules tested (`StoryDelvesTest`, `StoryLayoutTest`, `StoryHallsTest`, `StoryRisingTest`) | Done in code (f9d4f92b and after); tests run with Ian's build |
| 2 | Interiors stand in `exile_legends:delves`, built on first entry, with grave goods and the hoard (#2329) | Done in code; play check with #3155 |
| 3 | The way in at the site is an Exile Portals window (look in, walk in, walk back out), the hatch kept as the fallback | Done in code 2026-12-11 (`DelveWindows`, #2344); first look with Ian's build; the shell template above ground stays open on #2344 |
| 4 | A beastless delve is held by its own dead: the rising, Grave Keys and the strongbox (trial chambers folded in) | Written (#3155, #2346); build and run `DelveRisingGameTest`, Ian's build, #3155 / #2346 |
| 5 | A place that falls in play becomes its delve in place | Not built, #2328 (Claude lane, large) |
| 6 | The puzzle gate before the hoard | Ian's call, #3158 (is a gate wanted, or are traps, the lord and the way back enough?) |
| 7 | Haunts, set-piece vaults, haunt foes, each delve's story as a Skald quest | Antigravity: #3240, #3241, #3242, #2391 |
| 8 | All five SCP specimens Ian chose (#522) built: pest, power leech, gem crab, stalker, glowbulb | All five written: pest, leech, gem crab (#1056, #1057, #1060), stalker and glowbulb (#1058, #1059, 2026-12-11); build and art remain; art #3281 (after Dec 15) |
| 9 | Realm gates on Exile Portals, and crossing without the Iris freeze | Ziggurat Egress and the Twilight pool done (#1577, rest open); the freeze is Ian's call, #1611 |
| 10 | Compiled and seen in game: Legends delves, `DelveRisingGameTest`, `:exile-scp` with `GemCrabGameTest`, `StalkerGameTest`, `GlowbulbGameTest`, pest and leech tests | Ian's build: #3155, #2346, #1060 |

## Waiting on

- **Ian's calls:** #3158 (puzzle gate: yes or no), #1611 (keep the globe's Iris pipelines with a mixin, or keep portals
  overworld-only; the delve window crosses dimensions, so it freezes 2-3 s under shaders like the teleport it replaces).
- **Ian's build:** #3155, #2346, #1060 (and the delve window's first look, #2344).
- **Art (after Dec 15):** #3281 (gem crab, pest and power leech textures; the stalker's own model, it borrows the zombie frame with a dark placeholder skin).
- **Antigravity:** #3240, #3241, #3242, #2391.
- **Claude lane, next:** #2328 (live falls), glowbulbs beside overworld breaches (#1059 follow-up), #2344's shell template, #1577's other gates.
