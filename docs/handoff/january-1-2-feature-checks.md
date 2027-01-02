# January 1–2 Feature Checks

**2027-01-02 · Station Feedback · [#3838](https://github.com/cybersicilian/exilecraft/issues/3838).** Anvil placement and strikes name the required hardness. Locked cells and tray recipes show the next upgrade. Awaiting combined build and playtest.

2027-01-02 — Third-person work clips mirror the player's main arm. [Offhand checks](../../tools/diegetics/README.md#offhand-and-placement-checks) cover both views and steel kits. In-game signoff awaits the next requested build ([#3838](https://github.com/cybersicilian/exilecraft/issues/3838)).

2027-01-02 — TrainingPace scales XP by activity and level with smooth diminishing returns across bursts, party payback and mastery overflow. JDK 21 `python3 tools/skills/check_pace.py` passed all 151 direct rates across 98 boundaries. Pack unbuilt by policy.

**2027-01-02 · NeoTinkers Tanks.** 786fda948 guards null still and flowing NeoTinkers tank textures client-side.

**2027-01-02 · Skip History · [#3887](https://github.com/cybersicilian/exilecraft/issues/3887).** New worlds can skip the pre-Wake survey and simulation via More → Game Rules → Miscellaneous. The default keeps history enabled. Source checks passed for the creation and retry guards. Uncompiled under the shared build policy.

**2027-01-02 · Nightly .10 Loot · [#3838](https://github.com/cybersicilian/exilecraft/issues/3838).** The private .10 server went from 82 loot parse errors to 20 after restoring 52 block drops and 10 flint entries, then to zero after guarding the 20 optional Seamless Ores drops. F01-16 passed the provider guard. Seattle still has the published .10 package. Continue the private gameplay checks under the single release queue and keep .11 separate.

**2027-01-02 · Open Production** through 460cbe4092. Offline rules passed 2,924 with four skipped. All 10,155 Java sources type-checked. Playtest pending.

**2027-01-02 · [#3884](https://github.com/cybersicilian/exilecraft/issues/3884) · Nightly .11 Syllabary.** [Platform, ink and editor](../../docs/syllabary.md) use `-Dexile.syllabary11=true` on both sides. A charged lever advanced the inner and exit counters to 1 in the isolated client. The `syllabary` GameTest passed with power interruption, recovery, range and frame checks. The Dusk editor compares Bound and Draft, gives ink and circle feedback, and supports keyboard editing. Focused Java and layout checks passed.

[January 1 Checks](../../docs/handoff/january-1-checks.md)

**2027-01-02 · [#3883](https://github.com/cybersicilian/exilecraft/issues/3883) · Nightly .11 Atom Machines.** [Chemvault, Atomizer and Fabricator](../../docs/materials/atom-machines.md) use the materials switch. Targeted Java compilation and isolated checks of 44 bills, 1,331 chamber sizes and all rotations passed. The two GameTests and the combined pack remain to be run.

**2027-01-02 · [#3869](https://github.com/cybersicilian/exilecraft/issues/3869) · [#3874](https://github.com/cybersicilian/exilecraft/issues/3874) · [#3877](https://github.com/cybersicilian/exilecraft/issues/3877) · Infinity and Production.** Act 6–9 fittings, the seven boss machines, eight World Engine wings, physical service routes, 86-part assembly, Recurrence challenges, six industrial builds and five Endless abilities are in source. See exile-core/infinity, exile-frontier/boss, exile-tinkers/infinity, libs/exile-rules/infinity and guide-automation.md. Seven recipe tests, 395 installation outputs, 14 frame layouts in four rotations, 256 service combinations, 15 catalytic routes and eight reward masks passed. The endgame map matches all 302 source rows. The seven supply contacts take separate operating stock and the ore line requires a retained die. The Manifold has a 3+2 socket pair and a Create rail throat. The mod changes await compilation and gameplay verification. [#3873](https://github.com/cybersicilian/exilecraft/issues/3873) tracks matrix drift.

**2027-01-02 · [#3879](https://github.com/cybersicilian/exilecraft/issues/3879) · Nightly .11 Laser Optics.** Silvered Glass, Runeglass, five devices, per-face spell snapshots and arrival redstone are in source. Focused Java checks, pulse arithmetic and recipe checks passed. The combined pack still needs the [optics checks](../../docs/handoff/nightly-11-agenda.md#laser-power).

**2027-01-02 · [#3880](https://github.com/cybersicilian/exilecraft/issues/3880) · Thaumatic Lenses.** 70a96fd943 adds the spell readers and scoped sentry casting in power/thaumic and compat. The #3879 optics own the injector, routing and bench. Isolated Java 21 compilation with the optics sources succeeded. Recipe and progression entries checked. Hunter and portable inputs compile against the transformed Oritech dependencies. In-game checks await the combined candidate.

**2027-01-02 · [Nightly .11 Agenda](../../docs/handoff/nightly-11-agenda.md).** Laser power, shared genetics and the Act 7 Gene Lab join material discovery. Verify the staged laser grid in the full pack. Build the Gene Lab and connect bee and tree breeding to the shared genome.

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

[3859]: https://github.com/cybersicilian/exilecraft/issues/3859
