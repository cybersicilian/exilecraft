# Current State Checks · December 29, 2026

**2026-12-29 · #3838 #3813** [Flaw trials](../../docs/creation-playtests.md#flaws) · 356 reviewed, 214 catalog entries revised. Stable IDs and prices. Five isolated tests passed. Paired creation and gameplay pending.

**2026-12-29** — [#3825](https://github.com/cybersicilian/exilecraft/issues/3825) adds workshop recipes across 14 families. [Both cast iron finishes](../../docs/progression/manufacturing.md#choosing-a-finish-with-shared-stock) use the same stock. The audit checks overlapping tags and regular recipes on the powered grid. Both pack replays passed. Verify in #3798.

**2026-12-29 · [Field Guide #3817](https://github.com/cybersicilian/exilecraft/issues/3817)** · [Player site](https://mc.iancaltabiano.com/wiki) and [Starfall Wiki](https://cybersicilian.github.io/exilecraft/field-guide.html) live. 20 sections, 411 walkthroughs. Edit `tools/wiki/field/`. Source `82b6f93f96`. Public search, 52 HTTP checks and 10 browser views passed.

**2026-12-29 · #3755** · [Field Guide](http://exo/office/o-75df57919f73) covers 92 builds. [Siegecraft](http://exo/office/o-2704646251d3) adds two offline trials. A098 lists 20 repeats and 116 open BC27 checks.

**2026-12-29 · Living Finance [#3820](https://github.com/cybersicilian/exilecraft/issues/3820)** · [Protect resident shop proceeds and require a priced personal receipt](../../docs/finance/implementation-3820.md). 144 focused Java groups, 58 exporter and 29+15 Worker checks passed. Hosted writes blocked. Verify paired play and migration with #3838.

**2026-12-29 · [Bookcase Storage #3824](https://github.com/cybersicilian/exilecraft/issues/3824)** · Titles appear above spines. Fully covered faces eject their books, including native slots. Offline checks passed. Java and play checks pending.

**2026-12-29 · House of Boul #3823** · Eleven assignments 6428b5b3a. City #3834 needs the .10 data pack in pack/tools/nightly-10/house-of-boul. Play pending.

**2026-12-29 · [Construction and Joinery #3819](https://github.com/cybersicilian/exilecraft/issues/3819)** · The [profile checks](../../docs/progression/manufacturing.md#stock-and-joinery-checks) passed for 291 sawn stairs, 231 assembled stairs, 140 slabs and 446 fences with generated woods. Verify loaded recipes in #3798.

**2026-12-29 · Corner Posts #3816** · Aim at any finished corner for a slate with footprint and live height (↕). Check all four with a low roof in #3798.

**2026-12-29 · [Open Progression #3818](https://github.com/cybersicilian/exilecraft/issues/3818)** · Acts 0–10 check working solutions. Survival pending (#3809, #3811).

**2026-12-29 · [Minecraft Website Sign-In](../../server/README.md#minecraft-website-sign-in) · [#3814](https://github.com/cybersicilian/exilecraft/issues/3814)** · Pause → Website opens the Almanac signed in. `/website` keeps manual confirmation. Java 21, simulated button, HTTPS Worker and Chrome passed. Enabled on the site and server. Player sign-in still needs a real account check.

**2026-12-29 · [Economy Explorer](../../server/README.md#trade-routes-and-caravans) · [#3798](https://github.com/cybersicilian/exilecraft/issues/3798)** · World Almanac wagons show route arrows and fractional trade units for [#3737](https://github.com/cybersicilian/exilecraft/issues/3737). The menu distinguishes whole items. Rust tests cover 8.5 units through delivery with one whole-bead payment. Local browser and Worker checks passed. Pair Worker, exporter (world_economy.py + world_traffic.py), Commons and Live Map. Check gem prices, visible routes, cart motion, cargo and arrival after dawn.

**2026-12-29 · Stockpiles #3816** · Sneak + Use releases rope. X/Z cues and private tally tiers. Pair Core v2 for #3798.

**2026-12-29 · [#3815](https://github.com/cybersicilian/exilecraft/issues/3815)** · Tile Blending defaults on for 18 natural surfaces in Core. Offline checks passed. Verify in #3798.

**2026-12-29 · Controls [#3780](https://github.com/cybersicilian/exilecraft/issues/3780)** · Existing .9 implementation reserves J/H, migrates twelve old shortcuts and supports directional sprinting. The recorded .8 replay covered 512 bindings; current 566-binding plan and Python checks pass. Default Options and Balm remain pinned. Fresh and carried controls, sprint directions, jumps and stop conditions await the next authorized game session.

**2026-12-29 · [#3798](https://github.com/cybersicilian/exilecraft/issues/3798)** · Pair company_marks v2. Test .9 Core and Commons shops, parties, Ledger, holding, workers and loot.

**2026-12-29 · [#3709](https://github.com/cybersicilian/exilecraft/issues/3709)** · Both profiles. Check [sound buffers](../../docs/native-pressure.md#sound-buffer-memory), [template memory](../../docs/world-load-heap.md#shared-template-blocks), [placement](../../docs/world-load-heap.md#structure-placement), [biome colors](../../docs/client-allocations.md#biome-colors), [armor inlays](../../docs/native-rendering.md#armor-reload-memory), [equipment scans](../../docs/mod-costs.md#equipment-scans), [Sky Weave](../../docs/cave-effects.md#sky-weave-depth) and [effects](../../docs/cave-effects.md) in play. Verify cold replay after a skipped visit, generation, reload, fades, icons, WATUT, Lodestone, caves, portals, Iris, RAM and frame times. Keep warmCaves off.

**2026-12-29 · [#3798](https://github.com/cybersicilian/exilecraft/issues/3798)** · Pair nearby, Ledger, trade, quotes, panels and company_houses v2 per interaction-lag receipt. Check Monster Lore, party hitbox counts, tell_refresh with mixed permissions, outfit changes and Bestiary tracking on paired Core. Run PartyMobsGameTest and compare matched frame and tick times. Test gas, pack swaps, builds, trophies, owned chests and affiliations alongside prior #3801 checks.

**2026-12-29 · #3709** · .8/.9 traits and lighting off. [Private trials](../../docs/state-memory.md#standalone-textures-and-atlas-headroom).

[Map, feats, traits, favicons, towns, storage, party trade and diary checks](../../docs/handoff/earlier-checks-2026-12-29-trade.md)

[Herbalism](../../docs/systems/body.md#herbalism) · 35 plants. Pair Core for #3810.

**2026-12-29 · Recipe hover [#3798](https://github.com/cybersicilian/exilecraft/issues/3798)** · PageSheet supplies hover colors. KitchenPages prints world conditions without block tag lookup. Recheck first Ledger recipe hover, Starfire and hidden items in paired .9.

**2026-12-29 · #3798** · Terrain `5e8f4760fd`, 28 mob skins `9a958d8fa8`. 25 tests passed. Check foliage, ores, reefs, traps and boss phase lighting in .9.

**2026-12-29 · [Nightly .9 production](https://github.com/cybersicilian/exilecraft/issues/3798)** · 213 routes, costs, 13 fortifications, portal access and pack supply together (#3760 #3755). The Q3 core guide follows the Steel Rod recipe, yielding two rods per ingot. Check formation, ammunition, permissions, output and progression in paired play.

