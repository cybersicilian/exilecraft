# January 2 Feature Checks and Backlog

## Feature Checks

**2027-01-02 · [#3859][3859] · Lab Bench.** Private notebooks for hand trials and crate batches. Legacy sharing records round-trip as inactive data. 30 material rule tests, three lab checks and four catalog checks passed. Verify character isolation and save reload in the combined pack.

**2027-01-02 · #3878 · [Biotic Gear](../../docs/genomics.md#biotic-weapons-and-armor).** Greenhouse spear and coat growth and repair. 19 genome tests and cached compilation passed.

**2027-01-02 · [#267](https://github.com/cybersicilian/exilecraft/issues/267) · [#3876](https://github.com/cybersicilian/exilecraft/issues/3876) · Quantum Illuminator.** The pack now stages the private Oritech 1.2.15 fork in shared overrides. The verified upstream pin is retired. Both builds and 19 staging tests passed. Two stock beams crossed the Overworld, Nether and End. Each receiver stored 96 FE. Readdressing, breakage and obstruction passed.

**2027-01-02 · [#3875](https://github.com/cybersicilian/exilecraft/issues/3875) · Fixed Multiblock Transport.** Direct Create belt input and output use fixed item faces. Source checks passed. Run three GameTests in the next combined build.

**2027-01-02 · [#3872](https://github.com/cybersicilian/exilecraft/issues/3872) · [The Recurrence](../../docs/progression/families/endgame.md#the-recurrence).** A woken empty Cannon charger accepts one Starseed by hand or item transfer. A machine starts the same fights without a party. Collect Infinite Potential at the last arena, melt it into 90 mB of Molten Infinity and cast an ingot. The source and recipe checks cover the chain. The combined pack still needs the live fight and casting check.

**2027-01-02 · [#3870](https://github.com/cybersicilian/exilecraft/issues/3870) · Emplacements, Piloting and the Asphalt Paver.** Hammer six frames into Superb Warfare entities. The drivable paver lays three tiles across a pass and stores 256 blocks. Pilot seats train Piloting and reduce engine draw. Source checks passed for 31 vehicles, six frames, 11 aircraft, 24 ammunition IDs and 35 road surfaces. See [Warfare](../../docs/warfare.md).

**2027-01-02 · [#3871](https://github.com/cybersicilian/exilecraft/issues/3871) · Factory Survey and Power.** Engineering 22 opens the Act 4 scanner. Mining 45 shows the selected ore’s base yield underfoot. Engineering 38 opens the Act 6 Grid Interface and Deep Prospectus teaches it. Scoped recipe, Ledger and research checks passed. Java and play checks await the integrated build.

**2027-01-01 · [#3865](https://github.com/cybersicilian/exilecraft/issues/3865) · [Shared Variant Data](../../docs/variant-data.md).** Public IDs and recipes are unchanged. Both profiles retained about 5.6 MiB less heap in the 266,869-file model index replay. All 32 mixed blockstate samples shrank per profile. All 74,903 recipe rule lookups matched. The 59 selected Java unit tests and offline compatibility checks passed. The full build and live save, crafting, reload and memory checks are pending with [#3838](https://github.com/cybersicilian/exilecraft/issues/3838).

**2027-01-01 · [#3866](https://github.com/cybersicilian/exilecraft/issues/3866) · Starfall Wiki.** Pages run 53241500292 deployed 87807b8e6. Checked 450 public heat routes against first-tick station behavior, 321 grid links across 237 pages, and 22,127 registered IDs. Another 180 bills come from station and kitchen data. The public snapshot uses previously published items only. Keep the private server capture outside the repository. Refresh the public projection on the next pack change.

**2027-01-01 · [#3864](https://github.com/cybersicilian/exilecraft/issues/3864) · Thermal Recipes.** Pages run 53233500137 published the furnace fix. The full server audit used N10-3838-F01-04 with all 363 manifest server jars, current datapacks and the updated Core classes. At first tick all 62,238 unique recipes passed 244 rule files and exact ledger cuts. Seven late bulb recipes were removed. Both fossil ID cuts held, the four iron inputs and glass passed, and the server shut down cleanly. Keep [#3866](https://github.com/cybersicilian/exilecraft/issues/3866) for 50 unmatched wiki heat recipe IDs.

**2027-01-01 · [Starfall Wiki](../../tools/wiki/wiki.json).** The eleven acts use distinct pack sprites across their infoboxes, index, progression table and home page. The offline player test checks rendered PNG uniqueness and image links. Local main.

**2027-01-01 · [Starfall Wiki](../../tools/wiki/article_reference.py) · [#3863](https://github.com/cybersicilian/exilecraft/issues/3863).** Recipe grids, article tables, room effects and disambiguation landed locally. The local preview passed links on 34,757 pages. Verify the managed pack replay before publication.

**2027-01-01 · [Joinery](../../docs/progression/manufacturing.md) · [#3819](https://github.com/cybersicilian/exilecraft/issues/3819).** Check paired metal fittings and the powered routes on the next authorized combined build.

**2027-01-01 · [Multiblock Operator Goals](../../docs/progression/advancements.md#operator-goals)** · [#3793](https://github.com/cybersicilian/exilecraft/issues/3793). The Ledger has 345 First Run entries for 70 plan families, 90 installations and the Act 2 Machine Core. All 161 have a success goal. Of the 140 new optional goals, 56 use a direct result, 19 accept a result or a delivered production route, and 65 require a delivered route. Keep shared use independent of building. The 77 advancement tests and 10 wiki tests passed. Java syntax checked only. Run the new operator and broken-route GameTests with the next authorised [#3838](https://github.com/cybersicilian/exilecraft/issues/3838) pass.

**2027-01-01 · [Live Wiki Plans](https://cybersicilian.github.io/exilecraft/multiblocks.html).** [Pages 53213979515](https://github.com/cybersicilian/exilecraft/actions/runs/53213979515) deployed `d364aa677` on `user/Ian`. All 32,659 pages passed. Verified 1,356 links on 528 live pages, 99 filtered links and search for 70 plans and 205 goals.

**2027-01-01 · Act 0 Soft Mallet** · [#3838](https://github.com/cybersicilian/exilecraft/issues/3838). Two whittled sticks supply the Hammer Head and Tool Handle. The Ledger points to the Crafting Stump. The Sledge Hammer retains Act 1 and Smithing 5. Run `python3 -B -m unittest discover -s tools/progression -p test_soft_mallet.py`. The Java carving and joint rules passed offline. Run `WhittleGameTest.softMalletFromTwoSticks` and cycle to the mallet on a fresh stump in the authorized combined check. The full stock audit separately hits a removed lead recipe ([#3861](https://github.com/cybersicilian/exilecraft/issues/3861)).

**2027-01-01 · [Field Guide Advancements](../../tools/wiki/multiblock_links.py).** Current plan IDs link 183 walkthroughs and 77 advancement pages; 13 fortifications match their controllers. Sifter round trip passed at 390 and 1366 px. Tests: `cd tools/wiki && python3 -B -m unittest test_multiblock_links test_construction_pages test_fieldguide test_map_roles`.

**2027-01-01 · Ore Processing · [#3861](https://github.com/cybersicilian/exilecraft/issues/3861).** The Arrastra and Rocker Box form on an empty Spalling Stone or box and run one ore per stroke through the shared stock and fitting system. Unformed hand batches still take up to four. The Sifter’s recoverable fibre, copper and iron controllers set 40/30/20 ticks and pan 6/7/8 of nine. Mining lists 24 main bands, regional Lead and three Moon bands. Recheck with `python3 -B tools/multiblocks/check_build_book.py` and `python3 -B -m unittest discover -s tools/wiki -p test_construction_pages.py`. Source checks cover 94 plans, 57 frame schematics and the five ore lessons. Unrelated Ponder text and progression outputs still drift. Compile and play through the private [#3838](https://github.com/cybersicilian/exilecraft/issues/3838) queue.

**2027-01-01 · [Multiblock Plans](../../docs/progression/advancements.md#multiblock-plans) · [#3793](https://github.com/cybersicilian/exilecraft/issues/3793).** Landfall teaches the Sifter in three steps. All 11 acts suggest a build. The Ledger links 85 entries to 57 families, with separate builder and operator credit. All 71 advancement tests passed. Java syntax checked only. Check the linked plans and return path in the next combined build.

**2027-01-01 · Inventory Recipes · [#3862](https://github.com/cybersicilian/exilecraft/issues/3862).** Recipes and Nearby open independently and remember choices until disconnect. Java 21 and 64 offline checks passed. Live checks await #3838.

**2027-01-01 · Tinkers [#3860](https://github.com/cybersicilian/exilecraft/issues/3860).** `1368ece9e` and `e15b0e32eb` bring the anvil to 86 outlines. [Hand Filing](../../tools/wiki/guides/06-forging.md#hand-filing) covers GTNH stock and fittings. Eight offline tests passed. No pack build or gameplay check. #3838 hold.

**2027-01-01 · [Single Panel Controls](../../docs/multiblock-look-and-panels.md#using-a-cabinet-in-the-world) · [#3821](https://github.com/cybersicilian/exilecraft/issues/3821).** Full-height fitted panels keep the active product, quantity, progress and timed countdown below Work, Resources, Automation and Diagnostics. Aim at the operating end of a joined wall for the same details. Public faces keep state and progress. Verified 80 focused JUnit cases and 18 private .10 M02 captures including two batches on the same furnace, service tabs and one operator across one, two and three panels. Capture record in 2027-01-01/thes/work/batch/session/verified-frames.json. Paired acceptance and release remain with #3821 and #3838.

**2027-01-01 · [Terramity Assets #3855](https://github.com/cybersicilian/exilecraft/issues/3855).** Restored 40 private textures and two sidecars. Offline checks passed. Verify blocks, lamps, key, fluid and bucket on the next authorized client.

**2027-01-01 · [Wiki Actions #3853](https://github.com/cybersicilian/exilecraft/issues/3853).** Direct Pages workflow actions target Node 24. `upload-pages-artifact@v4` still pins `upload-artifact@v4.6.2` (Node 20); monitor upstream and update when fixed. An authorized deployed run must verify both job annotations, search and recipe indexes, and a tagged recipe before closing #3853.

**2027-01-01 · [Chemistry #3852](https://github.com/cybersicilian/exilecraft/issues/3852).** The animal tether has an ID-specific C H O N S makeup; lead metal rows retain Pb. Solver and 69 wiki tests passed. Full table regeneration and rendered wiki verification remain open: the worktree lacks fetched pack jars and the generator reported missing chart elements. Regenerate with the verified pack inputs, compare all rows, and check the tether and metal pages before closing #3852.

**2027-01-01 · [.11 Lab Bench](../../docs/materials/lab-bench.md) · [#3859][3859].** Machines, Veil Series and private observations. Off on .10.

## Open Work

- [#3865](https://github.com/cybersicilian/exilecraft/issues/3865) — [Variant checks](../../docs/variant-data.md#live-checks-and-rollback) on the [#3838](https://github.com/cybersicilian/exilecraft/issues/3838) pair. Compare furniture, saved grids, exact and tagged crafting, XP, drops, rejoin, heap and reload time.

- [#3864](https://github.com/cybersicilian/exilecraft/issues/3864) — Run SmeltingGameTest.retiredFurnacesHaveNoRecipes and verify the managed wiki build and published recipe index for iron, glass and cut items.

- [#3863](https://github.com/cybersicilian/exilecraft/issues/3863) — Verify the managed wiki build and sparse item uses.
- [#3861](https://github.com/cybersicilian/exilecraft/issues/3861) — Run Dressing, Bloomery, Lab, Gas Wash and Dissolving Plant GameTests in the private #3838 queue. Confirm old stock recovery and physical handoffs using the issue checklist.

- [#3862](https://github.com/cybersicilian/exilecraft/issues/3862) — Check nameplate tabs on both inventories at different GUI scales, long names, narrow overlays, transfers, highlights, keyboard focus and filter persistence. Verify fresh-character methods, late JEI, hand autofill, station overflow and first-open performance.

- [#3860](https://github.com/cybersicilian/exilecraft/issues/3860) — Run `gearPoursUseOneRecipeAndNeedFinishing` and check live Create transfers. Compare vise and shop yields, reject soft steel, check iron Plate Shield assembly and bore a steel barrel.

- [#3859][3859] — [Coverage](../../docs/materials/README.md), gameplay, privacy, live Jev cost and rollback.

- [#3858](https://github.com/cybersicilian/exilecraft/issues/3858) — Run both worker GameTests and [program examples](../../docs/programmable-units.md). Check real launches, cargo, permissions, recovery and optional mod loading.

- [#3852](https://github.com/cybersicilian/exilecraft/issues/3852) · Verify Pb on the animal lead.
- [#3853](https://github.com/cybersicilian/exilecraft/issues/3853) · Update Pages actions for Node.js 24.

- [#3851](https://github.com/cybersicilian/exilecraft/issues/3851) — Run filterTiers, portableRules, mixedPartitions and depotsAreTheRobotsEnds.
- [#3845](https://github.com/cybersicilian/exilecraft/issues/3845) · [#3846–49](../../docs/multiblocks/machine-interfaces.md#remaining-work)
- [#3838](https://github.com/cybersicilian/exilecraft/issues/3838) — Verify .9 carryover and .10 source, dependencies and paired checks.
- [#3836](https://github.com/cybersicilian/exilecraft/issues/3836) — Verify the hot pool, basins and board instructions on both profiles.
- [#3833](https://github.com/cybersicilian/exilecraft/issues/3833) — Check empty founding, districts, worker priorities, drafts, paid construction, permissions, rooms, reload and away growth. See [Three Scales of Play](../../docs/plans/three-scales.md).
- [#3828](https://github.com/cybersicilian/exilecraft/issues/3828) — Verify a real Export Post delivery, local trade, paid shift, Council ruling and return to the player. See [Three Scales of Play](../../docs/plans/three-scales.md).

- [#3827](https://github.com/cybersicilian/exilecraft/issues/3827#issuecomment-8209638227) — Verify .10 pack and [settlements across dawn and reload](../../docs/progression/manufacturing.md#combined-settlement-verification).

- [#3830](https://github.com/cybersicilian/exilecraft/issues/3830) — Verify tool wear, stock identity, aluminium rods versus airframe sheet and the optional craft sequences on #3798. See [Hand Tools and Shared Stock](../../docs/progression/DESIGN-CALLS.md#hand-tools-and-shared-stock-3830).

- [#3832](https://github.com/cybersicilian/exilecraft/issues/3832) — Check Tofabbit and Tofacon at all three cooking stations after reload.

- [#3821](https://github.com/cybersicilian/exilecraft/issues/3821) — Check [transport](../../docs/multiblock-look-and-panels.md#tuning-a-connection), sound, redstone, Tinkers and two operators.

- [#3831](https://github.com/cybersicilian/exilecraft/issues/3831) — Verify [item tooltips](../../docs/feedback.md#the-look-of-a-screen-dusk) at GUI scale 3 and narrow widths, including Alt links, gear comparison and custom mod components.

- [#3822](https://github.com/cybersicilian/exilecraft/issues/3822) — Verify Emporium exchanges, literacy, The Fine Print, lab payments, graft reflexes, extra organs, charts, shared jars and multiplayer in the full pack.

- [#2274](https://github.com/cybersicilian/exilecraft/issues/2274) — Run `RhevSnapGameTest` in the next requested build. Confirm the victim and witnesses see the burst, the grave stays accessible and witnesses can still trade.

- [#3825](https://github.com/cybersicilian/exilecraft/issues/3825) — Run workshopProfiles on #3798. Check painted acacia, Skyroot stools, scaffolding, cast iron finishes, powered furniture, remelting and Ledger hints. See [Workshop Fabrication](../../docs/progression/DESIGN-CALLS.md#workshop-fabrication-3825).

- [#3829](https://github.com/cybersicilian/exilecraft/issues/3829) — In the full pack, compare an actual tray order, change and board volume with the displayed cargo quote after a shipment.

- [#3826](https://github.com/cybersicilian/exilecraft/issues/3826) — Compare two characters’ offers with the shop. At narrow GUI scales check food warnings, long recipes, gear comparisons, hidden minerals, local seasons, stolen goods and cart limits. See [Tooltip Pages](../../docs/progression/DESIGN-CALLS.md#tooltip-pages-3826-3829).

- [#3774](https://github.com/cybersicilian/exilecraft/issues/3774) — Recheck D280. G135 stays private.

- [#3789](https://github.com/cybersicilian/exilecraft/issues/3789) — Capture the Nightly workshops and Ritual Cairn in play and check the illustrated instructions.

- [#3755](https://github.com/cybersicilian/exilecraft/issues/3755) — Verify herb drops, pot exchange, loaders, portals and Patch in play.

- [#3820](https://github.com/cybersicilian/exilecraft/issues/3820) — [Living finance acceptance and follow-ups](../../docs/finance/implementation-3820.md).

- [#3824](https://github.com/cybersicilian/exilecraft/issues/3824) — Run BookcaseGameTest and check [Bookcase Storage](../../docs/progression/DESIGN-CALLS.md#bookcase-storage-3824) in a client.

- [#3834](https://github.com/cybersicilian/exilecraft/issues/3834) — [.10 City](../../docs/progression/DESIGN-CALLS.md#nightly-10-city-3834).
- [#3823](https://github.com/cybersicilian/exilecraft/issues/3823) — [House of Boul checks](../../docs/progression/DESIGN-CALLS.md#house-of-boul-3823).

- [#3819](https://github.com/cybersicilian/exilecraft/issues/3819) — Run handAndPoweredProfiles and check the stump, saw filters, Chipped and Every Compat in Survival. Compare oak and date wood on all five Macaw stair styles. [Patterns](../../docs/act0-first-hour.md#construction-and-joinery).

- [#3818](https://github.com/cybersicilian/exilecraft/issues/3818) — Check saves, shared credit, cost and Crown firing.

- [#3814](https://github.com/cybersicilian/exilecraft/issues/3814) — Follow [Paired Activation](../../server/README.md#paired-activation) for Minecraft Website Sign-In and verify a real online-mode session.

- [#3816](https://github.com/cybersicilian/exilecraft/issues/3816) — StockpileGameTest, release, X/Z, two skills at opposite posts, low roofs, private limits, take and search.

- [#3815](https://github.com/cybersicilian/exilecraft/issues/3815) — Compare exposed terrain, corners, covered edges, biome tint and chunk updates with tileBlending on/off in exile_core-motion.toml. Check shader lighting and frame time.

- [#3813](https://github.com/cybersicilian/exilecraft/issues/3813) — Record [creation trials](../../docs/creation-playtests.md#flaws) on v4 including earlier saves, reconnect, refused pairs, turnings, study credit and Iris.

- [#3812](https://github.com/cybersicilian/exilecraft/issues/3812) — Run HallSignsGameTest, CensusFixtureGameTest and TownLedgerGameTest. Check both sign faces, board adoption, blocked space, reload, removal, the roll beyond 60, both shortcuts, first farmer, food, mood and tiers.
- [#3811](https://github.com/cybersicilian/exilecraft/issues/3811) — Check late-act events and trial feedback in the combined game. Cover legacy saves, multiplayer, interrupted deliveries and ending gates.

- [#3810](https://github.com/cybersicilian/exilecraft/issues/3810) · Check herbal_medicine and paired rescue.

- [#3809](https://github.com/cybersicilian/exilecraft/issues/3809) — Verify milling by wind/water, loaded haul or horse mill, heated brass, steam under load, stocked warehouses and distant energy delivery. Check empty, stalled and simulated operations.

- [#3807](https://github.com/cybersicilian/exilecraft/issues/3807) — Run HomecraftGameTest and check both tiers, fitting orientation and fixture drops in new chunks. Offline audit with `python3 tools/progression/check_homecraft.py`.

- [#3808](https://github.com/cybersicilian/exilecraft/issues/3808) — Verify the names follow the selection in Jade and no text floats over the knapping, carving or forge grid.

- [#3805](https://github.com/cybersicilian/exilecraft/issues/3805) — Run the full-pack wearable GameTests and check [equipment](../../docs/accessories.md) in survival.

- [#3806](https://github.com/cybersicilian/exilecraft/issues/3806) — Check regional roads, sea lanes and partial paving with the matching economy module in the next combined build.

- [#3804](https://github.com/cybersicilian/exilecraft/issues/3804) · Food HUD, Meals and hover checks for #3798.

- [#3800](https://github.com/cybersicilian/exilecraft/issues/3800) · Two readers, court heat, desk and law in paired .9 play.

- [#3797](https://github.com/cybersicilian/exilecraft/issues/3797) · Check private quest marks and Waymark on paired .9 clients.

- [#3801](https://github.com/cybersicilian/exilecraft/issues/3801) · Verify trade consent, cancellation, disconnect, full inventories, discovery credit and private marks in paired play. The implementation and follow-up are already integrated; h-4c808a was finalized. Do not reapply them.

- [#3803](https://github.com/cybersicilian/exilecraft/issues/3803) — Run ContinenceGameTest.openGroundWorksAsSoonAsThePotAppears and check the gesture and Diary on the next combined build.

- [#3794](https://github.com/cybersicilian/exilecraft/issues/3794) — Run `python3 -I tools/progression/check_household.py` and play the household routes on the next combined build. Check nearby pouch draws, crude glass and powered batches.

- [#3799](https://github.com/cybersicilian/exilecraft/issues/3799) — [Atlas](../../docs/worldgen.md#maps-and-the-atlas) sharing and ping playtest.

- [#3796](https://github.com/cybersicilian/exilecraft/issues/3796) — Run the two disguise tests in VanityGameTest with Simple Hats and Species loaded. Verify the model, eye toggle, retrieval and imprint in survival.

- [#3802](https://github.com/cybersicilian/exilecraft/issues/3802) · Compare the rack slip, ghost, placement and world Ledger on partial stumps and benches through 6×6. Verify hand autofill on 2×2 and 3×3.

- [#3798](https://github.com/cybersicilian/exilecraft/issues/3798) — Complete Nightly .9 multiplayer, artwork and performance acceptance on the published pair.

- [#3790](https://github.com/cybersicilian/exilecraft/issues/3790) — Next combined build: run ShelterGameTest and WhittleGameTest, then check placement, sleep and recovery in Survival. See [first shelter](../../docs/act0-first-hour.md#first-shelter).

- [#3793](https://github.com/cybersicilian/exilecraft/issues/3793) · Playtest the Ledger in .9.

- [#3792](https://github.com/cybersicilian/exilecraft/issues/3792) — Check healing dial timing, readability and cancellation on a connected client.

- [#3795](https://github.com/cybersicilian/exilecraft/issues/3795) — Run herbal_medicine and paired play.
- [#3791](https://github.com/cybersicilian/exilecraft/issues/3791) — Verify Landfall first aid in play, including early actions, existing saves and Revenari.

- [#3788](https://github.com/cybersicilian/exilecraft/issues/3788) · Run StockpileGameTest and verify mixed piles in the combined client.

- [#3787](https://github.com/cybersicilian/exilecraft/issues/3787) — Verify the final .9 archive, run hand_work and recheck bead credit, split counts, remainders, timers and resyncs in both inventory hosts.

- [#1818](https://github.com/cybersicilian/exilecraft/issues/1818) · [#1819](https://github.com/cybersicilian/exilecraft/issues/1819) · [#1821](https://github.com/cybersicilian/exilecraft/issues/1821) — Run `perk_verbs` and existing wave GameTests on the next approved build. Verify controls with trained and untrained players, including two-player actions. Record only observed perks in `verified.json`. [#3461](https://github.com/cybersicilian/exilecraft/issues/3461) also tracks feats.

- [#3785](https://github.com/cybersicilian/exilecraft/issues/3785) — Run hand_work and verify drag placement, cancellation and inlay on the matching client and server.

- [#3786](https://github.com/cybersicilian/exilecraft/issues/3786) — Run GridInlayGameTest and verify live Survival feedback.

- [#3784](https://github.com/cybersicilian/exilecraft/issues/3784) — Test new and upgraded Windows AMD profiles with shaders enabled. Record driver, build and login results.

- [#3783](https://github.com/cybersicilian/exilecraft/issues/3783) — Verify final .9 manifest and Wake Hall movement with the built-in ExileLantern.zip and no optional .8 shader.

- [#3782](https://github.com/cybersicilian/exilecraft/issues/3782) — Check field guide discovery and shared forms with [#3572](https://github.com/cybersicilian/exilecraft/issues/3572).

- [#3781](https://github.com/cybersicilian/exilecraft/issues/3781) — Check the next combined client for material variation on tools and instruments, including after reload.

- [#3780](https://github.com/cybersicilian/exilecraft/issues/3780) — Check fresh and imported controls in the next authorized game run. Verify sprint gates, mounts, swimming and stopping.

- [#3769](https://github.com/cybersicilian/exilecraft/issues/3769) — Check thirteen expanded machines in play, including partial loads and dismantling.

- [#267](https://github.com/cybersicilian/exilecraft/issues/267) — The fork is bundled. Confirm foundry crafting and the converter tooltips in the private client.

- [#3756](https://github.com/cybersicilian/exilecraft/issues/3756) — Prove laser and pump behavior with stock loaded through removal and reload.
- [#3759](https://github.com/cybersicilian/exilecraft/issues/3759) — Live inspection, chutes, treatment, graphics and structure placement.
- [#3760](https://github.com/cybersicilian/exilecraft/issues/3760) — Review placement, new part grades and optional finishes from player height.
- [#3773](https://github.com/cybersicilian/exilecraft/issues/3773) — Reproduce the isolated flat-world decoration crash near chunk (609, −2).

- [#3757](https://github.com/cybersicilian/exilecraft/issues/3757) — [Source archive retention](../../tools/release_archives/README.md) runs at 03:40 America/Denver after approval. Confirm the first scheduled pass preserves all local releases.

- [#3750](https://github.com/cybersicilian/exilecraft/issues/3750) — Nightly .8 release and client comparisons.
- [#3751](https://github.com/cybersicilian/exilecraft/issues/3751) — Follow the content review through matched new and copied worlds. Check survivor routes, rescue_trial, rewards and client/server compatibility.

- [#3749](https://github.com/cybersicilian/exilecraft/issues/3749) — Verify combat timing, recovery, wound care and the [boon trials](../../docs/creation-playtests.md#boons). Include a two-player purse, pack revocation, sleep and character switch.

- [#3738](https://github.com/cybersicilian/exilecraft/issues/3738) · Next requested client only. Run the shop_counter kit and check the stock, then try the kitchen and apothecary.
- [#3739](https://github.com/cybersicilian/exilecraft/issues/3739) · Next requested client only. Play Ballast Breaker, Lumber Mill, Sintering Furnace and Sauna. Check the item links and client log.

- [#3737](https://github.com/cybersicilian/exilecraft/issues/3737) — Test [Live Player Positions](../../server/README.md#live-player-positions) on Nightly .9. Check profiles, skin, movement before save, dimension travel, logout, expiry, saved layer visits and fog. Check event jumps, playback and Live after succession, land transfers and peace. Verify invasion alerts, private marks and a road detour with the new walking survey. Check [location screenshots](../../docs/location-screenshots.md#verification) with Jev on and off, then review the remaining public pins.
- [#3733](https://github.com/cybersicilian/exilecraft/issues/3733) — VentilationGameTest and survival checks.
- [#3730](https://github.com/cybersicilian/exilecraft/issues/3730) — CombinedClimateGameTest and survival checks.
- [#3729](https://github.com/cybersicilian/exilecraft/issues/3729) — ThermalRoomsGameTest and survival checks.
- [#3728](https://github.com/cybersicilian/exilecraft/issues/3728) — Include the pack version helper in the installer backup test fixture.
- [#3746](https://github.com/cybersicilian/exilecraft/issues/3746) · Confirm account isolation, skin refresh and roster after rejoin.
- [#3745](https://github.com/cybersicilian/exilecraft/issues/3745) · Guide confirmed .7 crashes displaying the first saved blueprint in MultiblocksPage.detail.
- [#3744](https://github.com/cybersicilian/exilecraft/issues/3744) · Check and repair three Every Compat cured furniture textures in both profiles.

- [#3725](https://github.com/cybersicilian/exilecraft/issues/3725) — DryRoomsGameTest and survival fire checks.
- [#3723](https://github.com/cybersicilian/exilecraft/issues/3723) — Run room and rack GameTests plus survival checks.
- [#3719](https://github.com/cybersicilian/exilecraft/issues/3719) · Run DryingRackClimateGameTest, SaltPanGameTest, TextileRoomGameTest and PartBuilderByHandGameTest. Check armor layers and loom recipes in Survival.
- [#3724](https://github.com/cybersicilian/exilecraft/issues/3724) · Resolve pre-existing recipe clashes until check_duplicate_recipes.py passes.

- [#3720](https://github.com/cybersicilian/exilecraft/issues/3720) · Verify wet and dry cellars, Spawn decay, mushroom beds and survival oil handling after a save and reload.

- [#3722](https://github.com/cybersicilian/exilecraft/issues/3722) · [Released](http://exo/#/card/c-4b4446). Verify the remaining live player and device checks before any support claim.

- [#3721](https://github.com/cybersicilian/exilecraft/issues/3721) · 716553790 and gameplay fixes cleared the audit. Check interactive choices and the rest of CI.

- [#3709](https://github.com/cybersicilian/exilecraft/issues/3709) · Compare .8 with .7 in both profiles, check textures, animations and tooltips, reconnect in-process and measure 8 GB Windows play.
- [#3731](https://github.com/cybersicilian/exilecraft/issues/3731) · Verify NTGL projectile sync on login and rejoin.
- [#3732](https://github.com/cybersicilian/exilecraft/issues/3732) · Verify Sable UDP or fallback and vehicle physics on Nightly.

[Production, writer, altar, compass, crucible and .3 play checks](../../docs/handoff/earlier-play-checks-2026-12-29.md) · #3716, #3715, #3712, #3713, #3711, #3710, #3708.

[Earlier play, hosting and launcher checks](../../docs/handoff/earlier-play-and-delivery-2026-12-29.md#open-work) · #3700, #3702, #3707, #3706, #3704, #3705, #3506, #3497, #3505, #3574, #3703. Keep the receiver offline until requested. Preserve operator keys outside Git and follow the delivery checks before release.

[Play checks for deliveries, wake, delves, bosses and equipment](../../docs/handoff/older-play-checks-2026-12-29.md) · #3580, #3091, #3341, #3641, #3300, #3297, #3450, #2391, #3337, #3699, #3700, #3595, #3596, #3597, #3600, #3594.

[Earlier open issues by area, including room checks, pack tooling and performance](../../docs/handoff/earlier-open-work-2026-12-29.md)\n\n[gh3463]: https://github.com/cybersicilian/exilecraft/issues/3463

- Agents, M, #3573 — Check LocalMobCapMixin applies and mob limits hold across moving players. Compare matched saves and entity counts for tick CPU, scheduling gaps, tag lookups and the late entity spike.
- Agents, M, #3644 — Rank by the projected shrine start and recheck the installed seed with the original spread, links and biome gates.
- Agents, S, #1484 — All 21 boss tables loaded. Check painting, disc and comparator on each first kill and the repeat table on refight.
- Agents, M, #3636 — Resolve the frost and fed-tray checks, then verify natural digs, spell hits and gravity.
- Agents, M, [#3463][gh3463] — Verify host batch results and recovery against a live provider when authorized.
- Agents, M, #3638 — Trace the 17 intermittent Create Dragons Plus polishing IDs and continue the remaining pack audit.
- Blocked, S, #3637 — Verify the older 504/1200 generation on its own next connection or with an authorized owner read.

- Human, S, #3618 and #3613 — One client. Outline a smithy from the post, check its Works bill, bench worker and Jobs (O). File any faults.
- Agents, S, #3626 — Command volley and builder waiting for materials must pass five runs straight or have the cause named.
- Agents, S, [#3628][gh3628] — Ian’s Core and Wilderness build. Tick the sea creatures, eggs, traps, icons and worn wings table in one client.
- Agents, S, [#3630][gh3630] + [#3631][gh3631] — Ian’s Core, Command and Wilderness boot. Verify desert, coast, taiga, swamp towns and hub rails against both issues.
- Human, S, [#3629][gh3629] — Decide reuse of specialist outfits, job icons and Aviari blocks.

[gh3628]: https://github.com/cybersicilian/exilecraft/issues/3628

[gh3630]: https://github.com/cybersicilian/exilecraft/issues/3630

[gh3631]: https://github.com/cybersicilian/exilecraft/issues/3631

[gh3629]: https://github.com/cybersicilian/exilecraft/issues/3629

[3859]: https://github.com/cybersicilian/exilecraft/issues/3859
