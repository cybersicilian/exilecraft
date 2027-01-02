# ExileCraft Nightly .11 Agenda

## Save Compatibility From .10.2

**Release blocker for .11 and every future build.** Every candidate must open and continue any save created or last saved by .10.2 or any subsequent earlier build, including direct upgrades that skip versions. No world reset, mandatory intermediate install, manual data repair or silent loss is acceptable.

Keep persisted IDs, keys and meanings stable. When formats or content change, provide automatic, versioned migrations that tolerate missing legacy fields and are safe to repeat. Preserve existing terrain, dimensions, placed blocks, entities, player identities and progress, inventories, machine contents, networks, ownership and mod data. New features must initialize safely in existing worlds. Never discard unknown data to force a load.

Before release, test disposable copies of populated .10.2 and later saves on integrated and dedicated servers. Cover each persisted format, the previous build, direct skips and chained upgrades. Compare state before and after loading, playing, saving, restarting and rejoining. Verify no missing mappings, loss, duplication or repeated conversions. Retain untouched originals and record source and target builds, fixtures and results. Block release on failure or missing evidence. Fresh worlds alone cannot establish compatibility.

- [ ] Audit all 13 areas and the nine initial Exo runs for persisted changes. Record stable identities or migration tests per area, including disabled features and reactivation.
- [ ] Verify a populated .10.2 world on .11 with existing players, settlements, research, genetics, spells, loaded storage and active machinery. Record counts, ownership and working interactions across two loads.
- [ ] Carry these fixtures forward. Require .11.1 and every successor to pass upgrades from .10.2 and all later prior builds. Track failures here until resolved.

## Round Two and Save Review

January 2, 2027 · All nine initial sessions ended. Only Variants landed a commit, `0c7d11edb`, adding two test cases and no runtime changes. Both passed on rerun. Eight sessions made no implementation changes. No agenda area has combined acceptance from round one. Recheck all remaining scope in the tables below after these targeted tasks.

| Areas | First Round Evidence and Remaining Gap | Second Round Assignment | Exo Run |
| --- | --- | --- | --- |
| 1–2 · Discovery | Inspected archive and specimen paths. World learning, notes and atom recovery remain unproved. | Test legacy evidence, rejected trials and a second load. | `20270102-115345-8961bc` |
| 3 · Optics | BeamRouter debits partial charges. OpticEntity expires them after 1,200 ticks and clears them on load. This concerns new .11 state. | Protect paid charge through interruption and re-engraving. | `20270102-115341-acf544` |
| 4 · Genomics | GeneSet supplies wild pairs for missing genes. BioticLine compares raw entries, so equivalent legacy stock can fail repair. | Normalize absent tissue safely and test both directions and genuine mismatches. | `20270102-115339-cafe33` |
| 5–6 · Spellcraft | Ordinary supplied high-circle casting already works at low skill. Nested circuits predate round one. | Test explicit overcasting without changing legacy casts. | `20270102-115350-5f319a` |
| 7, 9 · Logistics | Direct AE2 withdrawal lacks reservation state. Map freight is not authoritative stock. | Protect reserved stock, including old saves with no reservation data. | `20270102-115348-5f7cfb` |
| 8, 11 · Machinery | Reproduced the accumulator_bank signature failure and 18 missing service hosts under #3892. These are catalog failures. | Fix mappings and pass both instrument and service audits. | `20270102-115343-ab2c45` |
| 10 · Infinity | Existing assembly and interruption tests were read only. | Test old World Engine stock and repeated reload without duplicate payment. | `20270102-115352-0176b9` |
| 12 · Variants | Identity audit tests passed. No memory optimization landed. | Bound retained Ledger anvil data while preserving output and order. | `20270102-115354-388ec5` |
| 13 · Everyday | Prior kiln and crucible checklist located. No new coverage. | Add and run first-days progression checks. | `20270102-115357-d73424` |
| Cross-cutting · [#3897](https://github.com/cybersicilian/exilecraft/issues/3897) | Machinery IDs and saved types need reconciliation before release. | Compare .10.2 and main registry evidence with negative fixtures. | `20270102-115337-4c0cfd` |

**Save gate remains open.** Compared private .10.2 core jars from packs `278bbbf53b5b` and `346ddeda98a0` with current main sources using `tools/perf/variants/identity.py`. All 409 wood-family block names, 81 stump component-copy definitions and 328 recipe outputs matched. Both packs had 17 blockstate and 773 item model paths absent from core sources. These counts flag resource differences, not confirmed lost IDs. Patch registrations for placed beam faces, drive pulleys, mill runners and tiered tanks require explicit checks even where item IDs remain. Verify installed mappings, block entities, contents and recovery with the final .10.2 pack and the combined .11 build.

A read-only scan of a temporary copy of the qa2 Frontier fixture found 3,776 terrain chunks, two player files, 533 distinct block IDs and 31 item IDs. Only 21 block IDs and one item ID belonged to exile_core. All had matching source resource paths. Its core jar differed from both candidates. This establishes limited fixture coverage only. No live upgrade was performed.

### Second Round Checkpoint

- **Genomics** · `5466fc700` uses the existing wild defaults during lookup and repair. The worker reported three passing focused tests. Existing stored genomes remain unchanged.
- **Optics** · `d3bc10ebd` prevents a negative debit. Partial payments still need protection against expiry and reload (#3879).
- **Machinery** · `165e06f2d` filled profile gaps. The service audit now passes. The instrument audit now stops at a missing Folded Factory control plate (#3892).
- **Infinity** · `d12178ddd` guards interrupted service and adds GameTest assertions. Execute the tests and prove older saves retain stock (#3877).
- **Registry and Everyday** · `4213f7dc3` adds the resource comparator and `979d1abfa` checks first-days guidance. Both offline suites passed on rerun. Check the Keeper’s Crucible requirement against the alloy advancement.
- **Logistics and Spellcraft** · No change landed in these two runs. Resolve physical staging-bay protection and trace optional overcasting separately from ordinary supplied casts. The ten sessions finished with seven commits.
- **Discovery** · `79e30f846` adds a passing synthetic second-load test for accepted and rejected evidence, legacy fields and private notebooks. Live upgrades remain open.
- **Variants** · No optimization landed. Trace JEI anvil registration before Ledger indexing and preserve linked input and output examples (#3881).

## Release Scope

January 2, 2027 · All thirteen areas below are in .11, including the late-cycle musings. The [release tracker](https://github.com/cybersicilian/exilecraft/issues/3896) owns cross-system checks and any remaining work without a narrower issue. Keep the [January 2 checks](january-2-nightly-11-checks.md) as evidence of individual tests. Each row closes when its outcome works on the combined client and server in a disposable world.

**.11.1 only** · The entire Kingdoms Reborn direction stays together, including city building, regional specialization, local supply and trade, linked markets and four Regional Kitchens orders sharing cooks and seats ([#3895](https://github.com/cybersicilian/exilecraft/issues/3895)). Keep it out of .11 even where code is on main. Research espionage and voluntary notebook sharing remain excluded. Players can trade specimens.

### Exo Assignments

Launched January 2, 2027 on shared `main`. Check each run before reassigning. Keep changes in owned .11 sources or behind switches. Discovery owns research and atom logic, Spellcraft owns spell rules, Optics consumes both. Machinery owns general interfaces, Logistics owns orders, Infinity owns boss services. Everyday covers focused checks and guidance while release owners retain their files. Reserve shared registrations, generated outputs and combined acceptance for integration after the individual results.

No .10.2 patch edits, backports, release inputs, builds, packaging or deployments in these sessions. Keep .11.1 separate.

| Owner | Areas | Issues | Exo Run |
| --- | --- | --- | --- |
| Discovery | 1–2 | #3859 #3883 #3889 | `20270102-113730-17618b` |
| Optics | 3 | #267 #3876 #3879 #3880 #3868 | `20270102-113734-720d8c` |
| Genomics | 4 | #54 #810 #3878 | `20270102-113737-86d4ca` |
| Spellcraft | 5–6 | #3843 #3844 #3850 #3884 | `20270102-113741-0c831e` |
| Logistics | 7 and 9 | #3882 #3851 #3858 | `20270102-113744-082f64` |
| Machinery | 8 and 11 | #3845–3849 #3892 #3875 #3867–3871 | `20270102-113747-96790a` |
| Infinity | 10 | #3869 #3872 #3873 #3874 #3877 | `20270102-113750-3bb21c` |
| Variants | 12 | #3865 #3881 | `20270102-113755-91606f` |
| Everyday | 13 | #3856 #3893 #3890 #3838 | `20270102-113800-8d4afd` |

### What .10.2 Already Carries

Baseline · Private candidate at `patch/nightly-10.2` commit `05db29f73`, compared with `main` at `108391d1e`. The inspected 85 px welcome pack has SHA-256 `e6e47829c5246332f9daaa67b7f807409be5959fecd2e6032acd8d6cab06be42`. The entries below describe code and pack contents. Live acceptance and deployment remain separate under [#3838](https://github.com/cybersicilian/exilecraft/issues/3838) and [#3894](https://github.com/cybersicilian/exilecraft/issues/3894).

| Area | Baseline Evidence | .11 Outcome |
| --- | --- | --- |
| 1 · [Material Discovery](#material-discovery) | Item chemistry, generated profiles and tooltip tabs landed in `e04fe99f5`. Earlier experimental code (`db86c7916`, `6100a71c7`, `7a6135985`) was opt-in. | Reconcile the registry and atom bills (#3889). Demonstrate structural strength, porosity, conduction, heat, chemical and environmental responses across placed blocks, loose parts, Tinkers components, construction surfaces and spell contacts. Run the discovery sequence below. |
| 2 · [Atomic Industry](#atom-machines) | Item profiles supply the starting data. The three-machine line is separate work on main (`bc1e63364`). | Study by grade, automate disassembly and fabrication, conserve atoms across machines, resize and recover stock. |
| 3 · [Laser Power and Thaumic Optics](#laser-power) | The pack includes LaserOptics. The Quantum Illuminator, silvered grid and spell delivery have separate changes on main (`980dfff8f`, `2472bb3fa`, `5af635353`). | Route, split, recombine, pulse, store and convert beams. Distribute power through addressed triangular prisms at any distance. Prove the Resonance Injector pays for arbitrary per-face spells through mirrors, portable lenses and automated sentries (#3880). |
| 4 · [Genetics and Biotechnology](#genetics) | Genome, crops and livestock are the foundation. Bees still have separate chromosomes. | Unify bees and trees with existing lines, show dominance, recessives and mutations, grow and repair biotic gear, and deliver the [Act 7 Gene Lab](#act-7-gene-lab) in .11. |
| 5 · [Spellcrafting](#spellcrafting) | Target tests, spell cards, Flights, Rune circuits and Forge cost feedback already exist (`d63d42381`, `78d813ddc`, `e40815144`, `5726c748e`). | Verify conditions, single-action branches, order, costs and fixes (#3843, #3844, #3850). Complete all four spellcrafting ideas below. |
| 6 · [Syllabary](#syllabary) | Existing circuits precede the new desk and editor (`0773ab142`, `801d59d3e` on main). | Bind a 7 × 7 platform's Fork and Join circuit with Resonant Ink, invoke the Encoded Rune from another circle and edit it in Dusk. |
| 7 · [Storehouse Network](#storehouse-network) | The pack already has a Storehouse Controller. Barrel measures, fittings and the first AE2 order follow on main (`24d1b4e44`). | Complete the entire storage ladder below, including freight, reservations and Cyberspace. |
| 8 · Universal Machinery | Frames, rated faces, paid work and linked panels landed (`b98eacb22`, `54d5716ef`). FixedMachineOutputs and FormedItemFaces match the direct belt change `d919518df`. | Reconcile 112 active and three optional plans (#3892). Check six frame grades, adjustable footprints where suitable, independent queues, rated hatches, enlarged connected panels, numerical controls, instruments and conservation of FE, rotation, optics and materials. Exercise belts without funnels, funnels and tunnels. Verify models, motion, building instructions and Starfall Wiki coverage (#3845–3849, #3875). |
| 9 · Programmable Automation | CC Lua orders, native drone jobs and portable Filter and Routing Filter already exist (`d89ce2d5a`, `7690f30a0`, `8f51dccbd`). | Keep one or two consistent languages centered on CC Lua. Execute the same orders through shared machine APIs, controllers, units and vehicles. Carry filter rules across storage and logistics (#3858, #3851). |
| 10 · [Recurrence and Infinity](#recurrence-and-infinity) | Recurrence and its reward test are bundled. Live services and Endless abilities extend them on main (`e3d25778e`, `eb32db82c`). | Complete the World Engine, repeated challenges and every industrial and equipment idea below. |
| 11 · Late Industry | Ore dressing and unified casting are inherited (`9f198f522`, `1368ece9e`). The new Act 4–10 routes are tracked on main (`b10ad6e78`, `ee0aa3ccf`, `fe007a443`, `72d3b2aea`). | Survey resources in Act 4, commission grid power in Act 6 and connect all four Reach Works in Act 10. Manufacture boss-gated parts from Submarine Workshop to Bedrock Extractor, three upgradeable batteries, Superb Warfare equipment, six emplacements and a drivable three-wide Asphalt Paver (#3867–3871). |
| 12 · [Shared Variant Data](#shared-variant-data) | Existing IDs and saves are the compatibility baseline. Main adds shared data in `2009d0982`. | Measure heap and Ledger indexing in Standard and Compact. Preserve identities and state across reloads (#3865, #3881). |
| 13 · [Everyday Play](#everyday-play) | Open practice and station guidance (`93aa2c822`), offhand work (`aa62d0a74`), nearby supply (`dbdadb6f9`) and turret work (`67d3a9eb1`) are in the patch. | Run the practical checks below and close gaps without rebuilding these features. |

### Material Research and Jev

- [ ] Run the Lab Bench by hand and from Work Crates. Isolate Veil Trace in the End, vary the elemental seed and quantity, manufacture a new line, then have another player assay a traded specimen. Check world-local stock, the Chart and private notes after reload.
- [ ] Feed accepted Jev rulings into each world's WSP model. Compare a known contact, an unseen combination, a rejected trial and a second world. Show what generalizes and what remains uncertain. Preserve Jev's final authority, safe offline behavior and rollback. Existing validated points alone do not demonstrate generalization. Use fixtures unless live service spending is authorized.

### Spellcrafting

- [ ] **Shared Material Interactions** · Spellforging and ordinary tools should agree on the response of the same material and facing.
- [ ] **Discovery Through Play** · Start with the Focus Lens and Circle I experimentation. Demonstrate a principle before reading it, explain it through the Lens and record it once in the Ledger.
- [ ] **Distinct School Abilities** · Demonstrate distinctive actions in both paths of all ten schools, including sustained combustion, phase changes and routed charge.
- [ ] **Optional Overcasting** · Keep ordinary casts reliable. Show risk in the editor before deliberately casting one circle above Channeling. Keep two circles above unavailable. Check against open practice so ordinary supplied casts retain their existing behavior.

### Recurrence and Infinity

- [ ] Supply eight World Engine wings from seven boss machines. Each supplies an exclusive part and continuous service. Automate all 86 assembly parts, compress and fuse specialized singularities, interrupt one service and recover without duplicating stock (#3869, #3873, #3874, #3877).
- [ ] Demonstrate self-crossing trains, regional climate control, industrial superheat, persistent rotation, retained heat, Cyberspace factories and banked production. Check the six industrial builds and their connections.
- [ ] Repeat the challenges, recover Infinity Ingots, cast equipment and exercise all five Endless abilities. Verify Returning retraces the path with repeat damage and Afterimage attacks replay from their original positions (#3872, #3874).

### Everyday Play

- [ ] **Practice** · At low and high skill, compare bow preparation and aim, Gemcutting precision and ordinary crafting. Let player technique compensate. Identify remaining arbitrary rank locks across spells, workshops and settlements (#3856).
- [ ] **Tools and Supplies** · Test automatic offhand recognition with a new capability-bearing tool and contextual tools. Match Field Notes and animations. Craft and build from nearby stock without double spending (#3893). Accept equivalent ingredients such as Slime, Rice and Blood Balls where appropriate while preserving distinctive uses for Capybara Fur.
- [ ] **First Days** · Follow food and advancement guidance unaided. Perform a metal test, put stock on an anvil, place a crucible and fire pottery while melting copper above the same Pit Kiln. Check cooling and remelting (`1e44c9b90`). Trace the Tinkers Smeltery's role and the later Kiln and Blast Furnace lining route (`6e541941e` on main).
- [ ] **Combat and Town Feedback** · Verify Gunnery credit for all eleven plans and firearm hits, third-person reloads, turret tracking, elevation and recoil (#3890). Check Heat, Watch and other town symbols at their thresholds. These existing town readouts stay independent of .11.1 city building.

## Combined Pack Checks

Use a disposable .11 world with matching client and server settings. Record the build, enabled features, observed result and linked issue for failures. Recheck opt-in content with switches off before accepting compatibility.

## Shared Variant Data

[#3865](https://github.com/cybersicilian/exilecraft/issues/3865) · Include [shared variant data](../variant-data.md) on client and server. Keep the exact item and block IDs used by saves, recipes and drops.

- [ ] In the combined build, open a disposable furnished save in Standard and Compact. Check the occupied stump, a seat, a waterlogged chair and filled storage after breaking, replacing and rejoining.
- [ ] Craft with matching wood and alternate cordage. Check invalid inputs and expanded recipes. Check mastery ratings, visible outputs and the first and second Ledger opens. Track Compact first-use memory under [#3881](https://github.com/cybersicilian/exilecraft/issues/3881).
- [ ] Compare the matching multiplayer profiles separately from the integrated-server measurements. Keep the same view distance, world and route within each comparison.

## Material Discovery

Use the [Lab Bench](../materials/lab-bench.md) for experiments, Veil Series discovery and private observations. Verify specimen processing, crate batches, material properties, spell contacts and Tinkers facings under [#3859](https://github.com/cybersicilian/exilecraft/issues/3859). Check that each character sees only their own notes after reload.

## Atom Machines

[#3883](https://github.com/cybersicilian/exilecraft/issues/3883) · Use the [Chemvault, Atomizer and Fabricator guide](../materials/atom-machines.md) with the Material Discovery switch on both sides. Verify that the three blocks, recipes and previews are absent with the switch off.

- [ ] Craft and form the three controllers. Connect both routes. Feed sand and study eight glass, including a reload at seven. Check the stored silicon and oxygen, FE costs and one complete glass output.
- [ ] Expand the chamber with stock inside. Check a broken shell, a smaller overfull vault and a full output. Connect two Fabricators to one outlet and check that one bill pays for exactly one product. Reload with a queued order and interrupt the route.
- [ ] At Chemistry 1, feed the Atomizer, study glass and commission the Fabricator. Repeat at 99 with the same stock. Check both results and first-study XP. In Act 7, a gold sample stays in hand. In Act 8, a new chemist can study it.
- [ ] Verify each grade’s sample count, a second Fabricator with no studies, altered stacks, hopper faces, laser input and controller recovery in the combined pack.

## Storehouse Network

[#3882](https://github.com/cybersicilian/exilecraft/issues/3882) · Enable `-Dexile.storage11=true` on both sides of the disposable .11 world. The switch defaults to off. The [storage design](http://exo/office/o-36e8b59aedac) starts with physical stores and builds on AE2.

- [ ] **Barrel Measure.** Sneak-use eight wooden pegs on the top of a barrel. Tap the top with three to take five. Use a side to deposit. Sneak-use the top empty-handed to clear the measure. Check a short supply, named stacks, reload, hopper access and a .10 world with the switch off.
- [ ] **Drawers.** Verify the bronze screw and Resonium on the full and half drawers in the live recipe book, including Every Compat woods. Try the early and Act 3 crafting routes. Check that the Nether woods still need Act 4 materials.
- [ ] **Storehouse.** Enclose a stocked 5 × 3 floor. Count 240 ordinary blocks in a two-layer yard, 480 under the roof and 540 after fitting one rack. Check ownership, loaded cells, a storage bus on the counter with its order rack, and the drawer controller before adding a drive.
- [ ] **Project Order.** In Act 7, sneak-use a storehouse controller on a powered ME terminal to see the required, carried, available and missing blocks. With paper in the off hand, repeat to collect the balance in open inventory slots. The controller counts toward the 108 blocks. Test spruce and oak, a missing part, locked rows, a full inventory, loss of power and two builders ordering from the same supply. Check that a second request draws only the outstanding quantity.
- [ ] **Further Work.** Add the Listening Shelf, visible channel limits, single-meter cells and Teach and Make. Extend orders to protected stock, incoming freight, destination routing, saved kits and Cyberspace. The first order takes available blocks directly from the network into the builder's inventory. It has no reservations or freight tracking.

## Syllabary

- [ ] [#3884](https://github.com/cybersicilian/exilecraft/issues/3884) · Enable the [Syllabary](../syllabary.md) on both sides. Craft the desk and ink and test a two-platform circle in the combined pack. Check range and upgrades, broken frames, the drawing after reload and a fresh pulse after power recovers.

## Laser Power

The private Oritech 1.2.15 fork is staged. Both builds and 19 staging tests passed. The [Quantum Link fixture](../../tools/multiblocks/gametest/quantum/QuantumLinkTest.java) delivered 96 FE to each receiver across three dimensions and checked readdressing, breakage and obstruction.

- [ ] [#267](https://github.com/cybersicilian/exilecraft/issues/267) · Check the Act 7 Enderic Laser and mirrors, then the Act 8 receiver driving a 256 RPM motor. Verify the converter tooltips and measured 80% emission, 75% reception and 60% round trip before transmission losses. Check the fork's 4+4 foundry recipe in EMI and craft one ingot.
- [ ] [#3876](https://github.com/cybersicilian/exilecraft/issues/3876) · Build an Act 9 Quantum Illuminator network in the full pack. Set and clear addresses with paper, change prism roles, unload and reload an outlet, and check equal division of paid power across loaded outputs. Test mirrors, obstruction and loss of the last outlet.
- [ ] [#3868](https://github.com/cybersicilian/exilecraft/issues/3868) and [#3847](https://github.com/cybersicilian/exilecraft/issues/3847) · Check optical bank throughput, shared charge and discharge limits, extension removal and saved charge. Exercise mounted machine inputs on valid and invalid faces and reconcile source debit with delivered work and losses.

- [ ] [#3879](https://github.com/cybersicilian/exilecraft/issues/3879) · Craft Silvered Glass, Runeglass and all five optics. Check two- and three-way division, recombination, mirror routing and blocked paths. Engrave opposite faces with different spells and verify the replacement rule, injector spending, portable engravings and the receiver clock with a full store.

## Genetics

[Exile Genomics](../genomics.md) already supports crops and livestock. Bees still use Complicated Bees chromosomes. The shared rules and the installed breeding paths need to agree.

- [ ] [#54](https://github.com/cybersicilian/exilecraft/issues/54) and [#810](https://github.com/cybersicilian/exilecraft/issues/810) · Connect apiary crosses to the shared genome and preserve existing lines. Carry the same model through tree breeding. Verify a two-species bee cross against Ledger odds, including mutation conditions and persisted bad-luck progress. Check seed saving and livestock inheritance across reloads.
- [ ] [#810](https://github.com/cybersicilian/exilecraft/issues/810) · Check one-time Farming XP for discoveries and true-bred lines, explorer rewards, all eight apiary upgrades and direct and indirect loot from tribute and resurrection. Follow the [bee audit](../progression/families/nature.md#hooks-needed).
- [ ] [#3878](https://github.com/cybersicilian/exilecraft/issues/3878) · Run `greenhouse_breeding` with Exile Tinkers. Grow a spear and Rib Coat, verify trait-dependent combat, reload and repair each original with matching stock. Check grade, name and modifiers.

## Act 7 Gene Lab

- [ ] [#810](https://github.com/cybersicilian/exilecraft/issues/810) and [#54](https://github.com/cybersicilian/exilecraft/issues/54) · Implement the [sample and imprint machine](design-doc/01-design/04-climate-soil-and-living-things.md) in the Oritech fork. Define the compatible donor and recipient rules, costs and unlock. Add the recipe, controls, persistence and player guidance.
- [ ] Prove the complete loop in the pack. Sample an earned allele, imprint a compatible recipient, verify the result with the Breeder’s Loupe and breed the line. Check that incompatible inputs and interrupted runs preserve stock and that reloads preserve the result.
