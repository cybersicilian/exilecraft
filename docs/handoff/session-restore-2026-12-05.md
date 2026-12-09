# Session restore — 2026-12-05 (15:30 local)

Purpose: restore every live Claude Code session on Ian's Mac in a fresh, cheaper agent. Read this file, then `HANDOFF.md`, then `AGENTS.md`. Every session below can also be reopened in the Claude desktop app with its `claude://` link, or read with the session-management tools (`list_events`).

## Machine and repo state at capture

- **Load average ~445** (36+ live Claude sessions, 39 Java processes, a Minecraft client pid 58518, many Exo python engines). Before restarting work: stop the Minecraft client, let `tools/game-slot/build.py status` drain, and resume sessions **one or two at a time** (AGENTS.md: monolith, one rolling build, ~4 lanes max).
- `exilecraft` is the repo; `friendsgiving-mc-27` is a symlink to it. All exilecraft sessions share the **main checkout on `main`**.
- `main` at `b8ee11ef` ("Bosses: Moonhorn's role…"). Recent: `77e99348` Ages table, `d27be45d` formed multiblocks, `6223c609` strategy/Cyberspace→AE2, `e9f39cd0` emergent dungeons, `3a3f498b` ages core materials, `2c138381` act frame + mod audit.
- **~1,889 uncommitted paths** in the shared working tree, owned by the sessions below (docs/progression/**, docs/bosses/**, datapacks/exile-progression/**, libs/exile-rules/**, HANDOFF.md…). Some are staged by other sessions. Commit only your own paths by name through a temp index (AGENTS.md § Monolith). Never `git add -A`, never `git checkout NEW -- <paths>`.
- Rolling build: runner pid 9828, pass running `:exile-rules:test :exile-core:compileJava :exile-legends:compileJava`, 4 requests queued.
- Stale worktrees still listed (`.claude/worktrees/amazing-euclid-9ae870`, `boot-1640`, several `ej-2026112x/1202x-*`, one locked) plus `../exilecraft-wt-2256`, `../exilecraft-wt-2286`, `../exilecraft-wt-simcore`. Land or hand on, then remove clean merged ones only.

## Session tree

Parents and their children (child sessions were started from the parent with `start_session`).

- **Game design roadmap** `local_c154b9c4` (idle). Children: immersive-multiblocks `local_a342e1b8`, age-materials `local_10323863`, age-bosses `local_ac4dd1ad`, emergent-quests `local_0b3ff191`, food-systems `local_bd33ef88`, ck3-layer `local_0a9fa2f7`, processing-tiers `local_b182ff0a`, towns-trade-roads `local_58505748`, sim-core `local_1c715d05`, defence-rts `local_82f6d2aa`.
- **Chat orchestration and strategy refinement** `local_4b06de2e` (idle). Children: belt-spike-graded-create `local_2f278ba9`, chat orchestration fork `local_e3444958`, belt-power `local_e5b68ee2`.
- **Resume handoff h-9f9071** `local_bfd47db1` (idle). Child: its fork `local_64b5efe6`.
- **Liquid XP harvestable/producible good** `local_0b3e3198` (composite cwd). Child: liquid-xp `local_dcf61460` (exilecraft).
- Top-level exilecraft: Progression planning `local_b5606d64`, Furnace removal and multiblock upgrades `local_fbb487e7`, Eldritch ending aesthetic `local_d4a1582d`, Apothic modifiers skill level bonuses `local_d5b3d3cf`, PSI and Chromaticraft magic system `local_76a9fe10`.
- Composite repo (`~/Documents/Projects/composite`): Composite performance optimizations `local_e1b110ac`, Multiblock management blueprint viewer `local_2040ec3d`.

Older idle sessions (Nov 12–22: Composite UI/orchestrator work, roca-insight) are not live and are not covered here.

## How to resume (read first)

1. **Stop the old sessions** (archive them in the Claude app) so they stop editing the checkout. Then **calm the machine.** Close the Minecraft client, the VM and spare Exo/Codex processes. Let `tools/game-slot/build.py status` drain. Reopen **no more than 3–4 sessions at a time** (`agent-fanout-cap`).
2. **Verify `main`.** Run `git log --oneline -5 main` and `git reflog main | head`. The eldritch session ran a guarded `update-ref`, and the blueprint session reset two index entries to an orphan commit.
3. **Trim `HANDOFF.md` under 60 KB** (move Deltas and history to `docs/handoff/`) so `merge_handoff` works again. Then each session re-adds its own Current-state paragraph and triage line; all of those were lost at 15:29.
4. **After the snapshot, commit one session at a time.** Each takes a temp index on current `main` and adds only its own paths. Shared files (HANDOFF.md, DESIGN-CALLS.md, en_us.json, MultiblockRegistry, ExileCore.java, gear.csv) are composed as main's text plus only its own lines. Order:
   - (a) docs-only first: PSI, eldritch, belt-power, orchestration fork, then orchestration parent, blueprint viewer, ages-materials HANDOFF;
   - (b) then built-green code: processing tiers, sim core, defence/RTS, CK3, larder;
   - (c) then the rest after one combined `build.py` pass.
5. **Top priority (Ian):** the perks-implemented audit (`local_64b5efe6`).
6. **Questions owed to Ian** (ask in one card batch):
   - Furnace session: trims on the assembly bench or the steel anvil?
   - Liquid XP: options for the arcane material/reagent and the liquid-XP gun.
   - Sim core: should realm losses reach played towns (#2321)? Next migration? Republish Maincloud?
   - Cyberspace: overlap with Spatial IO?
   - Composite: pause new agent launches? The Jamf `du`?

## Per-session state

Each entry: Goal / Done / In progress & files / Waiting on Ian / Resume steps.


### Cross-cutting warnings (as of 15:38)

- **Snapshot commit (15:58, `f9d4f92b`):** Ian asked for everything to be committed, so every uncommitted path in the checkout (code, docs, icon drafts) was committed to `main` as one commit, `f9d4f92b` "Snapshot: every live session's uncommitted work" (1,148 files). **Much of it has not been compiled.** Before 16:00, the eldritch (`af5a59a8`), processing (`2559aa1f`), food larder (`db325f0e`) and defence/RTS (`cd19cf6a`) sessions had landed their own commits. For a session's resume steps, "commit its own paths" now means: check that its files are in the snapshot, then commit only what changed after it. Its first task is one combined `tools/game-slot/build.py buildMods` pass to find what the snapshot breaks.
- **The working-copy `HANDOFF.md` lost every session's uncommitted Current-state lines.** At 15:29 the liquid-XP session's script emptied it and restored from HEAD; at 14:37 the food session's script truncated it. Every session must re-add its own HANDOFF paragraph and triage line before committing.
- `merge_handoff` refuses: HANDOFF.md is 74 KB against a 60 KB limit. Trimming it (moving history to `docs/handoff/`) is a prerequisite.
- Composite issue numbers (#983, #1233, #1798, #2864, #2939) are in the composite repo; all other numbers are exilecraft issues.

### Towns: merchants, traders and roads — `local_58505748` (child of roadmap)
- **Goal:** merchants, traders travelling between towns, and roads between settlements, above all within a realm.
- **Ian's calls:**
  - Roads between realms: "by reach only".
  - Road gang: one hand per 8 townsfolk.
  - Via Romana gets a Skyrim-style cart (coaches), not sign fast-travel.
- **Done (uncommitted, not compiled):**
  - Commons `world/TownLinks.java` (GANG_PER 8), `town/Transport.java`, `world/RoadWorks.java`, `world/VillagerConversion.java` + `one_town` tag.
  - New `world/Coaches.java`, `client/CoachBoard.java`, `world/CoachYard.java`, `world/Caravans.java`.
  - `EconomyLink`/`EconomySync`.
  - Legends `MerchantRules` (MAX 64), `RoadsManager` caps, new `roads/CaravanRoads.java`, `Traveler`, `RoadsData`, `RoadsInit`, lang.
  - Compat Via Romana mixins.
  - Rust `econ_lose` in `libs/exile-sim/module/src/econ/mod.rs` + `life::lose`.
  - Docs: `docs/progression/design-calls-towns.md` (new), `townsfolk-and-merchants.md`, `economy.md`, `spacetime.md`, its own lines in `realms.md`, ledger/vehicles.json.
  - `MarketHourGameTest`.
  - Issues #2330, #2212, #677.
- **In progress:** a subagent for shut roads and player-charted coach stops (#2330 parts 2–3). Hand-off fork h-3ae9bf.
- **Waiting on Ian:** nothing.
- **Resume:**
  1. Collect the shut-roads report.
  2. Run one `tools/game-slot/build.py` build covering Commons, Legends, Compat and `:exile-rules:test` + roads tests, plus `cargo test econ`.
  3. Re-add the HANDOFF paragraph "Roads, merchants and coaches between towns".
  4. Commit its own paths.
  5. Close #677 and #2212.

### Improve simulation; sim core — `local_1c715d05` (child of roadmap)
- **Goal:** better simulation; move more into the sim core.
- **Ian's call:** time and seasons run while nobody plays (Pace::ECONOMY unattended; #2322 top of the sim lane).
- **Done (uncommitted, green):**
  - `libs/exile-sim/rules/src/simcore/{mod,clock,contract,harness,realm_towns,tests}.rs`, `lib.rs`.
  - `float_roundtrip` in both Cargo.toml.
  - Module `contract.rs`, `towns.rs`, `econ/mod.rs`, `lib.rs`, `sim.rs`.
  - Java `SimService`, `SimClient`, `FakeLedger`, `SimClientTest`, Legends `RealmSeasons`.
  - Docs: `docs/spacetime.md` "The sim core".
  - Checks: 60 Rust tests pass, wasm clean, Gradle passed.
  - Issues #2319–#2327, #2364.
- **Waiting on Ian (cards not yet asked):**
  - Should realm losses reach played towns (#2321)?
  - What is the next migration priority?
  - Should the Maincloud database be republished?
- **Resume:**
  1. Re-add the HANDOFF paragraph "The sim core: foundations and the first system moved" and the triage line for #2364.
  2. Commit, closing #1845 and referencing #1442.
  3. merge_handoff h-35d685.
  4. Tell the CK3 session that #2309 is theirs.

### Base defence and RTS — `local_82f6d2aa` (child of roadmap)
- **Goal:** close the loop of threat → defences → command → readout.
- **Done (uncommitted; build passed; GameTests written, unrun):**
  - Turret target priorities and settings.
  - Haulers stock fed turrets.
  - `TurretCard` + `SetTurret` packet.
  - `post/Battles.java` battle report + battle strip in PrepList.
  - `BandMuster` (nightly bands muster on the weakest side).
  - `WallSurvey` counts only turrets that can fire.
  - Docs `command-post-rts.md`, `tower-defence-deepening.md`, `ammo-and-turrets.md`.
  - #1336 closed.
- **Ian's answers:**
  - Freeform-drawn formations that snap to shapes (check that an issue was filed).
  - Blueprints back (done in 423b6599).
  - Next: #1923, then #1912, #1909, #1921.
- **Resume:**
  1. Re-add its HANDOFF lines.
  2. Commit, referencing #1924, #1911, #1946, #2307.
  3. Comment "built, GameTests unrun" on #1924 and #2307.
  4. File the Create-depot follow-up (#2369).
  5. Point #1662 at the battle report.

### Liquid XP harvestable and producible — `local_dcf61460` (child of `local_0b3e3198`)
- **Goal:** liquid XP (Liquid Resonance, CEI's experience fluid) becomes a harvestable, producible good. Ian accepts this "infinite" ahead of Act 7.
- **Done (uncommitted):**
  - CEI Experience Lantern back at Act 3: Core `compat/resonance/ExperienceLanterns.java` + GameTest, `event/VanillaXpRemoval.java`.
  - Datapack: CEI lantern and berry mixer recipes, `ledger_cuts.json`, `progression/create_enchantment_industry.json`, `hidden_from_recipe_viewers.json`, `resonance_goods.json`.
  - `magic_ledger.py`, `ledger/magic.csv`, `map/ledger.json`.
  - Docs: README rule 5, `magic-roots.md`, `cuts.md`, DESIGN-CALLS, `worldgen.md`.
  - Issue #2387. Exile-core compile queued.
- **Waiting on Ian:** 2–3 options with a recommendation are owed for "a chronomantic or otherwise superior arcane material" (maybe an alchemy reagent) and "a gun that fires liquid XP". Build nothing until he picks.
- **Resume:**
  1. Tell sessions whose HANDOFF lines were lost.
  2. Get the compile result.
  3. Commit its paths.
  4. Present the options.

### Liquid XP parent — `local_0b3e3198` (composite cwd)
Relay only. Ian said "move this to exilecraft". It owns no files. Resume: pass on the child's options when they arrive.

### Composite performance optimizations — `local_e1b110ac` (composite repo)
- **Goal:** system-wide performance, data handling, notifications, single pane of control.
- **Findings:**
  - `/api/checkpoints` takes 77–143 s and returns 6 MB (composite #1798).
  - `/api/orchestrator/git` takes over 90 s (#1233).
  - Machine load: 66 Codex `ej mcp` processes (#2864), orchestrator `claude -p` agents, swift builds, a VM, a Jamf `du`. Swap 14.3/15 GB.
- **Done:**
  - Stale-while-revalidate fix for #1798 (`Shared.behind` / `shared_result.py`, persisted git readings, 2 tests).
  - Saved as patch scripts in `~/Documents/Projects/.claude-work/perf-checkpoints-1798-patch/`; the dry run applies cleanly.
  - Not applied, not tested, no PR. Checkpoint h-540c56.
- **Waiting on Ian:**
  - Pause Composite's new agent launches?
  - The Jamf `du` (DeliverFund's management software).
- **Resume:**
  1. Check out branch `claude/checkpoints-behind-1798` off `user/Ian`.
  2. Apply the patches and run the checkpoint tests.
  3. Open a PR into `user/Ian`.
  4. Post the #983 summary.
  5. Then work #1233, #2939, #2864.

### Multiblock blueprint viewer — `local_2040ec3d` (composite cwd, work in exilecraft)
- **Goal:** a standard way to manage multiblocks with a blueprint viewer using MineTorio blueprints.
- **Design:**
  - `exile/multiblocks/*.json` stays the one source.
  - An `exile-compat` adapter turns each definition into a MineTorio Blueprint.
  - Each multiblock gets a read-only blueprint-book page with ghosts.
  - Ian chose "Plans from Act 1": a hand-built plan sheet from Act 1, robots at Act 6.
- **Done:** #2376 (blocked on #2298); design call in `docs/multiblocks.md` + `docs/progression/DESIGN-CALLS.md` (uncommitted). Fork h-b1cc89.
- **Caution:** the first commit's compare-and-swap failed, but the script still reset the shared index for its two files to an orphan commit. Verify the index.
- **Resume:**
  1. Confirm the commit holds only its own lines (DESIGN-CALLS.md is shared).
  2. merge_handoff h-b1cc89.

### Eldritch ending aesthetic — `local_d4a1582d`
- **Goal:** a dramatic, almost eldritch End: alien, bizarre, rifts erupting everywhere.
- **Ian's calls:**
  - Both ends, escalating: End at Act 8, overworld at Act 9, everywhere at Act 10.
  - The Starwake turns alien.
  - Rifts open anywhere, held off by the Magnum ward torch.
  - Reaches are entered through rifts held open by a rift stabilizer multiblock.
  - Act 10 gets all four: sky breaks, scars stay, gravity and shape go wrong, sound goes wrong.
- **Done:** issues #2377 (rift), #2378 (stabilizer), #2379 (Act 10 broken world), #2380 (End restyle); #2288 rewritten; comment on #2286.
- **Uncommitted:** new `docs/progression/eldritch-end.md`, a section in `docs/progression/design-calls-acts-5-10.md`, its HANDOFF lines (lost; re-add).
- **Caution:** it ran `git update-ref refs/heads/main b8ee11ef d27be45d` as a guarded swap. It is probably a no-op; verify `main`'s reflog.
- **Waiting on Ian:** nothing. Act 10 stays frozen until #2286 is approved.
- **Resume:** commit the two docs on current main through a temp index, with HANDOFF composed from main's text plus only its lines (anchor near "2026-12-05: **One boss per age**"). No build is needed.

### Better food systems — `local_bd33ef88` (child of roadmap)
- **Goal:** a gap list, a built slice, and the rest as issues. Town food belongs to the towns session.
- **Ian's cards:**
  - Diet tell: XP multiplier only.
  - Tastes: by species.
  - Husbandry: trough first.
  - Late problem: sunless places, answered by bright fuelless lamps.
- **Done (uncommitted):** larder curing slice. `libs/exile-rules/.../Curing.java` + `CuringTest` (9/9 pass); `food/larder/LarderBlock(Entity).java`, `food/client/LarderRenderer.java`; edits to `ExileFood`, `FoodStacks`, `FoodClient`, resources, ledger rows, gear.json. Core compile passed, not seen in game. Docs `docs/food-systems.md`, `docs/food-late.md`, `docs/progression/design-calls-food.md`. Issues #2357, #1791, #2361, #2382, #2385, #2374, #2359.
- **Written, not compiled:**
  - Tastes (#1791): `Tastes.java`, `TastesTest`, `tastes/species.json`, Cuisine overload, `FoodEvents`, `MealsPage`.
  - Husbandry (#2357): `Husbandry.java`, `HusbandryTest`, `food/husbandry/Livestock.java`, three mixins.
  - Grow room (#2382): `GrowRoom.java`, `Greenhouse.java`.
  - Forage (#2361).
- **Resume:**
  1. Check whether the larder commit landed; if not, redo it on current main.
  2. Wire `Livestock.init(modBus)` in `ExileFood.init`; add AnimalAteMixin, ChickenLayMixin, SheepRegrowMixin to `exile_core.mixins.json`; add the `feeding_trough` process hint + lang, the taste lang keys (`exile_core.ledger.taste.relish`/`.dislike`), and the grow room and forage lines.
  3. Run one build.py pass: rules tests (Curing, Tastes, Husbandry, GrowRoom) + `:exile-core:compileJava`.
  4. Commit only its own lines and update the issues.

### Apothic modifiers → skill level bonuses — `local_d5b3d3cf`
- **Goal:** Apothic affixes give flat skill-level bonuses (allowed past 99) that feed the passive scaling, and supplement Rhev Boul's content.
- **Done (uncommitted):**
  - `exile_core:skill_level.<skill>` attributes in `skills/SkillLevels.java`.
  - Edits to `FlatBonus`, `Progress` (+ `ProgressTest`), `ExileSkills`, `SkillTable`, `Agility`, `ExileCore` registration.
  - `tools/skills/skill_affixes.py` writes 30 affixes into `mods/exile-tinkers/.../affixes/skill_level/` (`--check` passes).
  - Rhev's knacks in Legends `emporium/` (Oddments, RhevStock, EmporiumSettings, `oddments.json`, `EmporiumRulesTest`).
  - Doc `docs/progression/skill-levels.md`. Defaults: feeds the flat bonus only, cap +50 per skill, affix weight 10.
  - A client-check issue filed, probably #2389.
- **In progress:** build queued: `:exile-rules:test --tests ProgressTest :exile-core:compileJava :exile-legends:test --tests EmporiumRulesTest`.
- **Resume:** once it is green, commit through a temp index, with only its own lines in the shared Tinkers/Legends lang and `ExileCore.java`. Re-add its HANDOFF lines.

### PSI and ChromatiCraft as magic inspirations — `local_76a9fe10` (small)
- **Done:** memory `magic-inspirations.md`; a line each in `docs/progression/spellcraft.md` and `magic-roots.md`; issue #2393.
- **Resume:** commit those two docs (only its own lines). No build is needed.

### CK3 realm layer — `local_0a9fa2f7` (child of roadmap)
- **Goal:** a player can join a house, hold a title and press a claim.
- **Done (uncommitted; Rust 58 lib + 9 golden tests pass; Java realm tests pass under javac):**
  - COURT step (ordinal 16) in `realm/step/Court.java` and the Rust twin `libs/exile-sim/rules/src/realm/step/court.rs`.
  - `Seat`, `CompanyHouse`, `CompanyView`, `@Tree.Sparse`, 4 events, FORGED claims, FABRICATE/SCHEME/STEAL orders, Wars/Vitals changes.
  - Golden `court_40`, `RealmPlayersTest`, `RealmLawsTest`/`Hand` fix.
  - Doc `docs/plans/ck3-layer.md`. Issues #2309–#2318 (C7 = #1927).
- **Ian's cards:** unpark the council (#1927) now; company only (players don't join NPC houses); plots go dice then mission; build opinions (#2314).
- **In progress:** a build.py pass (rules tests + Core/Legends compile). Commit script in its scratchpad (`…/435911194120/`).
- **Resume:**
  1. Once green, commit.
  2. Record the card answers in the plan doc and on #1927, #2313, #2314, #2316.
  3. Add a HANDOFF triage line ("#2309 medium … then #2311, #2313") and an Open work line.

### Skeuomorphic processing tiers + GregTech tools — `local_b182ff0a` (child of roadmap)
- **Goal:** processing grows skeuomorphic (saw → crank sawmill → sawmill factory), plus the GregTech tool suite.
- **Done (build green, uncommitted):**
  - Saw Tinkers tool, sawhorse, crank sawmill.
  - `work/Lumber.java`, `Rung.java`, `LumberTest`, Exile Core lumber package, Tinkers registry/modifiers.
  - `gear.csv` rows + `progression/build.py --write`.
  - Docs `docs/progression/processing-ladders.md`, `design-calls-processing.md`.
  - Issues #2331–#2338 (umbrella #2331).
- **Ian's cards:** grid stays 4 planks; add chisel, screwdriver, soft mallet; parts bin filed by form; metal stock next (#2337).
- **Multiblock contract recorded:** any hammer forms; `any`/air cells are interior; `keep` lets an old machine run inside the factory; definitions go in `exile/multiblocks/<ladder>_factory.json`.
- **Resume:**
  1. Its commit script (scratchpad `…/784745370137/commit.sh`) hung at `git apply --cached`. Check, then redo on current main with HANDOFF, DESIGN-CALLS, `en_us.json`, `gear.csv`, `gear.json` composed from main plus only its lines.
  2. merge the handoff.
  3. Next: #2337, then #2333.

### Immersive blocks → multiblocks (forming) — `local_a342e1b8` (child of roadmap)
- **Goal:** IE-style forming, with IF and Mekanism machines made into multiblocks, each with its own place in progression; a greenhouse multiblock. Ian: "just make it any hammer, and then get rid of the engineer's hammer".
- **Landed:**
  - `72166227`: `docs/multiblocks.md`; issues #2298–#2306, #2340–#2360; #2304 duped into #2305.
  - `d27be45d`: calls moved to `docs/progression/design-calls-multiblocks.md`; "All 17 stand".
  - #2381 greenhouse (Act 3).
- **Uncommitted, not compiled:**
  - Rules `multiblock/form/` (FormSpec, FormLayout, FormSearch, FormSearchTest).
  - Core `multiblock/form/*` (FormTable, FormService, FormedPart*/FormedMaster*, KeptUse, FormGameTest, client renderer); `compat/ie/AnyHammerForms`, `IeForming`; a compileOnly IE line in `mods/exile-core/build.gradle`.
  - Kiln/bloomery forms + JSONs + `tools/multiblocks/gen_kiln_bloomery.py`; scan hooks in KilnHatchBlock/BlastFurnaceBlock.
  - Tag `forming_hammers.json`; one `FormRegistry.init` line in MultiblockRegistry.
  - The trip-hammer forge and greenhouse lanes had not reported.
- **Resume:**
  1. Collect the forge and greenhouse lane output.
  2. Keep wooden hammers out of the kiln firebox.
  3. Run one build (rules, core, tinkers).
  4. Commit its own paths (MultiblockRegistry = main + its one line).
  5. Update #2298, #2299, #2305, #2306, #2381.
  6. Tell processing-tiers (#2332 waits on #2298).

### Each age: new process and core material — `local_10323863` (child of roadmap)
- **Landed:** `3a3f498b` (only HANDOFF lines, due to a zsh bug) and `77e99348` (`docs/progression/ages.json/.md`, `design-calls-ages.md`, `tools/progression/ages.py`, material-roles rows). #2294; Act 9 sintering #1080.
- **Rulings:** Act 10 provisional until #2286; Act 9 = cemented carbide by sintering; no appending to DESIGN-CALLS.md.
- **Uncommitted:** Act 3 electrolysis cell. `units/Electrolysis.java`, `ApplianceBlock(Entity)` (FE buffer), `WorkshopScanner`, `Workshops`, `LabGameTest`, assets + `workshop_recipes/lab/electrolysis.json`, tags, recipe, loot; `tools/progression/check_workshops.py`; `docs/workshops.md`.
- **Resume:**
  1. Read the queued build result and fix.
  2. Commit via temp index.
  3. Update #2294 and HANDOFF.
  4. #1080 waits on #2298.

### Each age gets its own boss — `local_ac4dd1ad` (child of roadmap)
- **Landed:**
  - `765a3315`: `docs/bosses/ages.md`, `26-selenarch.md`; #2290; build issues #2297 Mossback, #2292 Warden, #2293 Wither, #2295 Dragon, #2296 Hollow Star.
  - `b8ee11ef`: Moonhorn (Unmoored) role and ladder cell.
- **Ian's card:** Wither: Reincarnated and YUNG's Better End Island stay as bases (#2372).
- **Uncommitted:** Selenarch (#2290).
  - Lane B: `mods/exile-frontier` `boss/Heft.java`, `boss/selenarch/*`.
  - Lane C: registration (FrontierRegistries, ExileFrontier, FrontierClient, LoreItem, SelenarchGeoModel), lang, sounds, tags, models, data (scene, bestiary, loot, boss_shares, air_lure, sealed_air); 6 rows in `bosses.csv`.
  - BossFinishers row (Hoof-Pinned).
  - Lane A (GeckoLib model/art) and lane D (Tinkers Moonhorn + Rimshot relic) not reported. Missing 4 icons and 7 .ogg sounds.
- **Resume:**
  1. Collect lanes A and D.
  2. Run one build (frontier + tinkers).
  3. Commit.
  4. File issues for the icons, sounds and damage types.

### Emergent dungeons and questlines — `local_0b3ff191` (child of roadmap)
- **Ian's cards:** guardians are the site's own dead; storied sites become interiors in a special dimension; template shell with rooms built in code; Skald tells each dungeon's story (#2391).
- **Landed:** `8129a050`, `e9f39cd0` (`docs/emergent-dungeons.md`, DESIGN-CALLS section, lore docs). Fork h-2e0098 unmerged (HANDOFF over 60 KB).
- **Uncommitted:**
  - Rules `story/delve/` (DelveLayout, Layouts, Restless, Goods + 3 tests).
  - Legends `delve/` (DelvePlanned, DelvePlans, DelveData, DelvePlots, DelveMouths, DelveCommand, DelveInit, DelveBuilder 594 lines, DelvePalette).
  - Dimension JSONs; shared edits to ExileLegends.java, RealmLore.java, Legends en_us.json; `tools/skald/samples/delve.skald`.
- **Resume:**
  1. Read the build result (rules tests + `:exile-legends:compileJava`, the pass now running) and fix.
  2. Optionally stock chests from `goods()` and spawn restless dead as ShadeEntity.
  3. Commit.
  4. Comment on #2344, #2346, #2329, #1677.
  5. merge_handoff once HANDOFF is trimmed.

### Furnace removal and multiblock upgrades — `local_fbb487e7`
- **Goal:** remove the furnace and the vanilla crafting blocks; rebuild worldgen and schematics with multiblocks; "extend oritech's system comprehensively".
- **Ian's cards:** move the five verbs and cut all blocks; upgrades in grades per act, on all multiblocks; where a station won't fit, "rework the structure altogether".
- **Nothing committed, no issues filed yet.**
- **Uncommitted:**
  - Rules `multiblock/upgrade/` (Upgrade, UpgradeEffect, UpgradeStats, UpgradeSearch + test).
  - Core `multiblock/upgrade/` (UpgradeTable, MachineUpgrades); edits to MultiblockDefinition, MultiblockControllerBlockEntity, MultiblockRegistry, StorehouseControllerBlockEntity; `exile/machine_upgrades/oritech.json`.
  - Structure rework: `world/rewrite/Stamp.java`, BlockMatch, Piece, Rule, StructureRewrites, StructurePieceRewriteMixin, `structure_rewrites/guarded.json`; possibly `datapacks/exile-world/data/artifacts/`.
  - Docs `docs/plans/multiblock-upgrades.md`, `docs/progression/design-calls-upgrades.md`.
- **Finding:** nine blocks can't be cut until replacements exist: job sites for 13 town trades, the tier-1 iron anvil, loom, stonecutter, Apothic's enchanting table.
- **Waiting on Ian:** the default leaves trims on the assembly bench, against his card's "trims go to the steel anvil". Needs confirmation.
- **Resume:**
  1. Wait for or redo the template census.
  2. Write station multiblock shapes and work-site POIs.
  3. File issues and put their numbers in the plan.
  4. Run one build (rules + core).
  5. Commit, composing MultiblockRegistry with main's FormRegistry line.

### Belt spike: graded Create belt on the factory engine — `local_2f278ba9` (child of orchestration)
- **Goal:** Create's belts underpin Satiscraftory, MineTorio and item logistics. Spike for #2369 on `factory::Line`.
- **Design:**
  - Drive follows the power ladder: shaft at Act 0, wire pulley at Act 3, beam pulley at Act 7, the Lumen at Act 9 (`docs/plans/belt-power.md`).
  - Belt body axis (#2392): kelp, brass-laced, steel mesh, sealed.
  - 20 tests passed before the body field was added. #2388 filed.
- **Uncommitted:** `libs/exile-sim/rules/src/factory_belt.rs`, `factory_belt_tests.rs`, factory.rs and lib.rs edits, a simcore tests.rs addition (`simcore/` is owned by the sim-core session), `module/src/econ/factory.rs`, `docs/plans/one-belt.md`.
- **Resume:**
  1. Run module `cargo check`, then `cargo test` with the body field.
  2. Bump CONTRACT if the row shape changed.
  3. Commit only its own paths.
  4. Comment on #2369; file the Manifold game-seam issue.

### Game design roadmap — `local_c154b9c4` (parent; idle, owns no files)
- **Goal:** Ian's 12 bullets, each sent to a separate chat:
  - ages: a process and a core material each
  - a boss per age
  - towns with merchants, traders and roads
  - base defence and RTS
  - the CK3 layer
  - emergent dungeons and questlines
  - immersive blocks as multiblocks
  - skeuomorphic processing tiers
  - the GregTech tool suite and a parts bin
  - food
  - roads between settlements
  - the sim core
- **Done:** started the ten children listed in the session tree. Orchestration (`local_4b06de2e`) now merges their results.
- **Resume:** coordination only.

### Chat orchestration and strategy refinement — `local_4b06de2e` (parent)
- **Goal:** orchestrate the chats, refine the strategy, evaluate more mod capabilities.
- **Landed:**
  - `2c138381`: `docs/plans/strategy.md` and the mod audit (#2365, #2367–#2372).
  - `6223c609`: Cyberspace becomes an extension of AE2; Iron's pocket dimension cut; Wither: Reincarnated and YUNG's Better End Island are the bases for the reworks (#2372, #2375).
- **Cyberspace cards (on #2375):**
  - Tiny-block storage on the ME network.
  - Jack in at any terminal.
  - Recipe chain: pack carbon + AE2.
  - Inside: build freely and see the network.
- **In progress:** a retry loop committing `docs/progression/design-calls-strategy-1205.md` (#2375 calls). Not landed.
- **Waiting on Ian:** the overlap with Spatial IO was a "perhaps". Confirm it before building.
- **Resume:**
  1. Land the fork's commit first.
  2. Then commit this file's lines via temp index. Both sessions touch it, so neither may overwrite the other.
  3. Keep relaying rulings to the children.

### Chat orchestration (fork) — `local_e3444958`
- **Goal:** tiers of Create belts as the primary item transport, no pipes; AE2 more expensive.
- **Ian's cards:**
  - Four belt bodies: kelp (Act 0), brass-laced (Act 2), steel mesh (Act 4), sealed (Act 7), plus the hard-light conveyance.
  - AE2 cost levers: pricier parts, strict channels, a running cost.
- **Done:** filed #2392 (belt bodies) and #2394 (AE2 costs more). Briefed the belt sessions: two axes, and the body caps the drive's speed.
- **In progress:** commit "Strategy: belt bodies… AE2 costs more (#2392, #2394)" of `docs/plans/strategy.md` + `design-calls-strategy-1205.md`. Not landed.
- **Resume:**
  1. Land the commit.
  2. Make sure the per-act table in strategy.md shows the belt columns, not the old Mk1–3 at Acts 7–9.
  3. Then do the AE2 recipe and ledger work for #2394.

### Progression planning — `local_b5606d64` (idle)
- **Goal:** plan progression from the handoff. Then Ian said "Yes, start #736": Exile Tinkers wands and staves replace the test wand.
- **Landed:** `99dbc2d3` (`docs/plans/progression.md`, `design-calls-acts-5-10.md`; umbrella #2291; #2286 is the Act 10 Reaches redraft).
- **Issues:** #2398 and #2399 filed. Check whether the material-traits issue was filed too.
- **Uncommitted, not built (#736):**
  - Rules `spellcraft/Vessel.java`.
  - Core `spellcraft/deck/{DeckRuntime,SpellWand,DeckLaying}.java`, `SpellcraftGameTest`.
  - New `mods/exile-tinkers/.../vessel/`; `ExileTinkers.java`, `TinkersItems.java`, en_us.json.
  - Models wand, staff, wand_binding, focus_crystal; material stats JSONs; tconstruct modifiable tags.
  - Tools `gen_part_sprites.py`, `gen_material_parts.py`; Ars and Iron's compat burn code.
  - Act 1–2 magic ladder cells pointed at #1528.
- **Caution:** `mods/exile-tinkers` holds other sessions' files (`UnmooredModifier.java`, `saw.json`, `forge/trip/`). Don't stage them.
- **Resume:**
  1. Fit the wand and staff sprites per `docs/sprite-style.md` (a Codex draft was running).
  2. Run one build: `:exile-rules:build :exile-core:build :exile-tinkers:build`.
  3. Commit only its own paths.
  4. Close #736.

### Resume handoff h-9f9071 — `local_bfd47db1` (idle)
- **Goal:** #2247, all 1,194 perk icons drawn whole with ChatGPT.
- **Done:**
  - Six sheets redrawn (digging's brush had read as a drumstick).
  - `skill_icons.py --check` passes with 2,490 icons.
  - Filed #2384 (near-repeat objects).
- **Uncommitted:** commit "Perk icons drawn whole: sheets 02-41 (#2247)": `tools/skills/icons/whole_drafts/perks/objects.json`, `perks_{05,06,23,25,33,41}_prompt.txt`, raw PNGs, `whole/perk/*`, `sprites/perk/*`. The path list is in its scratchpad `mine.txt`.
- **Resume:**
  1. Redo the temp-index commit.
  2. Update HANDOFF.
  3. Close #2247.
  4. Merge hand-off h-60ba97/h-9f9071.

### Resume handoff (fork): perks implemented audit — `local_64b5efe6` (running; TOP PRIORITY per Ian)
- **Goal:** Ian: "go through all of the perks and make sure they are implemented. keep a running tally… top priority. also, I need to know what equipment I need… to use a perk, as well as how to engage it from the tooltip".
- **Research so far (no edits):**
  - 1,194 perk nodes.
  - `perk_status/deferred.json` defers 938 by whole skill, 117 by branch and 75 by node, so only about 64 are live.
  - 4 nodes carry `grants`.
  - Read so far: `SkillTable.java`, `Perks.Node` in `libs/exile-rules/.../Perks.java`, `FishingPerks.java` and `PerkUses.java` (the hook pattern).
- **Resume:**
  1. Build the tally: implemented / deferred / no hook.
  2. Add "needs" (equipment) and "how to use" to the node data and the tooltip.
  3. Wire the deferred perks skill by skill, keeping the tally current.

### Belt power tiers — `local_e5b68ee2` (child of orchestration)
- **Goal:** belts move from mechanical drive to electric to laser, with "hard light conveyances" on top.
- **Ian's cards:**
  - Grades follow the power ladder: Mk1 drive pulley at Act 3, Mk2 beam pulley at Act 7, Mk3 the Lumen at Act 9.
  - Mk1's verb is "speed control".
  - The Lumen carries items, creatures, fluids and gases.
- **Done:** filed #2383 (Mk1), #2386 (Mk2), #2388 (ledger moves).
- **Untracked:** `docs/plans/belt-power.md`, `docs/progression/design-calls-belt-power.md`.
- **Lumen issue NOT filed.** GitHub was failing. Its text is in `~/Library/Application Support/Claude/side-session-notes/local_4b06de2e…/belt-power.md`.
- **Resume:**
  1. File the Lumen issue and put its number in belt-power.md.
  2. Fold in the body axis (the drive is clamped to the body's cap, #2392).
  3. Commit both files.
- `docs/plans/one-belt.md` belongs to the belt spike.
