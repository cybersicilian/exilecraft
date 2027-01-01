# Nightly .11 Material Interactions

Implementation and acceptance live in [#3859](https://github.com/cybersicilian/exilecraft/issues/3859). The pack integration builds on `db86c79160` and remains opt-in. Keep it disabled on .10 and on ordinary saves. The feature property is `-Dexile.materials11=true` on both sides of a disposable .11 environment. Missing profiles preserve native behavior and remain open findings. The world archive is server-only. Do not exercise the live judge without an authorized service budget.

For open experiments, equipment, sealed reports and recovery, see [Lab Bench](lab-bench.md).

## Reproduce the First Interactions

| Action | Observable Result | Control |
| --- | --- | --- |
| Look at a block and run `/exile materials inspect` | A structural class, pore band and conduction band | An unknown form stays unresolved |
| Hold a loose part or assembled tool and run `/exile materials parts` | Physical responses by slot, including the installed facing | A cosmetic change must leave the reading alone. No forge record, previous owner or research method appears |
| Run `/exile materials inspect` with engineer's goggles or a Goggle Lens | Also shows the ambient reading by the exposed face | Air temperature is separate from internal machine temperature |
| Run `/exile materials audit` as an operator after loading or reloading a world | Counts registered non-air blocks with bulk, complete, partial or unresolved chemistry | Filter with `/exile materials audit minecraft` or `/exile materials audit #minecraft:planks` to see up to six unresolved IDs. This counts default block types only. Exercise individual states and local overrides separately |
| Place a quartz pillar against bare copper with its long axis pointing at the copper. Aim at the copper with plain redstone and run `/exile materials pulse` | One redstone is spent for a valid contact. A spark appears immediately. Repeat after a verdict at the same whole degree and game humidity percentage | Rotate the pillar, introduce a gap or wax the copper. No paid contact |
| Land a lightning spell on a target standing on the contact | The existing hit and leap keep their owner. An eligible contact underneath the primary hit emits one excitation without a second redstone cost | Verify a secondary leap does not start another contact |
| Face a smithing table holding a built, unbroken metal-headed Tinkers tool and one plain brick, glass or terracotta in the off hand. Run `/exile materials bond` | Repeat after a stable verdict to attach the facing and consume one piece. The current head sets the backing. A new observation cannot modify a hand later | Try an incompatible head, a copper handle, an existing facing and an unavailable judge. No unauthorized consumption or output |
| Run `/exile materials notes` and hold plain paper for `/exile materials copy 1` | The latest 16 observations belong to the active character. One paper carries a deliberately released observation for physical exchange | Transfer only the tool, then only the paper. Reading a report cannot grant a verdict |
| As an operator run `/exile materials rollback` on a copied test world | The most recent active detector and its approval disappear. Old callbacks are invalidated | Prior paid actions and already manufactured parts remain unchanged |

The pulse accounts for 100 normalized units. It dissipates 60 at contact. The remaining 40 dissipate, scatter visibly or excite the crystal and emit a block activation event. No stored energy, new damage, harvest permission, spell school or specialist role is issued. The driver accepts the first supported aligned direction in native order. There is no free energy transfer to an FE network.

## Ownership and Extension

| Owner | Contract | Limits |
| --- | --- | --- |
| `MakeupData`, `Material` | Read existing ordered symbols and rough compound parts. Supplemental `forms` in `data/exile_core/exile/makeup/structures.json` require compatible chemistry. Use the same form and composition packs on server and client | Coefficients are provisional game scales. The first set covers specific solids. No measured material constants or physical relative humidity are implied |
| `RoomClimates`, `RoomClimate`, `Ventilation` | Existing shell scan aggregates insulation, mass and sorption. Mass buffers solar input, sorption pulls air toward equilibrium before ventilation. Construction and data changes invalidate cached scans | No retained water, condensation, phase changes or wall history. Hosted liquid and rain affect work separately |
| `MaterialBlocks`, `WallResistanceMixin` | Work modifies positive break speed. Resistance changes only at the unmodified, fluid-free native value. Gravel defense floor remains in place | Dynamo and Burrowing use the same work factor once and retain native eligibility. Facade protection, harvest tiers and drops keep their owners |
| `BlastFurnaceBlockEntity` | An existing validated shaft reuses the scan footprint and reads original blocks behind formed parts. Eligible walls reduce firing fuel at most 10% in aggregate | No shape, bill, upgrade, frame or recovery substitution. Pressure, seams and independent shell service remain open |
| `HeadFacings`, `PartGrades`, `Salvage` | Only the first actual head supplies the cutting effect. Slot data travels with the eligible recovered part. Matching the backing is required on reconstruction. Swapping the same base material also removes the old surface | Native quality, modifiers, specialist stores and damage keep existing owners. A broken head stays lost unless native recovery explicitly returns it. Verify eligible payouts in play |
| `Discovery`, `WorldWeights` | Server-thread acceptance uses a constrained Jev choice and a staged immutable detector. Only validated points execute. Consecutive approved points give a wider domain. The suggestion head can abstain and cannot activate effects | 1,024 detectors, four requests in flight and 128 outstanding trials per world. Passive observations do not retry or widen an established material pair's climate range. Deliberate repetitions can retry after an outage. Review exits stay blocked |
| `MaterialArchive` | Overworld SavedData `exile_material_research` stores world weights, evidence and character pages separately. Load validates version, checksum, detector order and exact correspondence. Invalid archives are quarantined | Restore a known-good backup with the server stopped. Do not delete research as an upgrade strategy |

## Pack Integration

Run `python3 -B tools/materials/catalog.py` and `python3 -B tools/materials/test_catalog.py` from the root. Use `--write` to regenerate after changing the curated `tools/materials/forms.json`, stock tags, element rows or working-part recipes. Then run `python3 -B tools/materials/audit.py --json`. The report joins each property to its cases and gives a source location or an open investigation for each case. Its separate pure-rule, server-wiring and gameplay fields remain unverified: they are not automatically promoted by a source match. The legacy `integration` label identifies a source lead to inspect; it does not prove that the actual recipient is reached or certify the scenario. Established tests described below are evidence for their specific scope, not automatic receipts for every linked property.

| Scope | Source Evidence | Boundary |
| --- | --- | --- |
| Bulk | 506 explicit form rows including 56 stock fallbacks, plus built-in controls | A form requires compatible chemistry. A tag with conflicting measured stock cannot choose the first entry. Sealed and oxidized copper retain their treatment on cuts, doors, grates, bulbs and stairs |
| Internals | 193 shaped bills. Three have candidates for every slot, 157 for some slots and 33 for none | A server reload checks the working-part recipes against the fixed inputs. Alternatives and tags earn no material contribution. Occupied slots weight the estimate, with no assumption about elemental proportions. Of 50 registered tunable internals, two have full candidate coverage, 45 have partial coverage and three have none |
| Construction | 81 direct candidates, 98 partial and 3 complete bill candidates. 26 bills have no matched material. 88 block IDs lack a form, 27 lack makeup and 19 tags require a live registry | Check actual choices, tuning, old forms and interrupted dismantling on the combined server |
| Coverage | 43 .11 source anchors, 36 existing owners and 17 open investigations across 64 scenarios and 32 Tinkers surfaces | All 96 still require gameplay evidence. Native examples include the tank's gas debit, actual socket withdrawal and protection checks. No absence implies an intentional omission |

### Controls for the Combined Run

1. Compare a knapped flint head with basalt and andesite variants. Inspect the limb, grip, plating and barrel separately. Swap the limb and repeat at equal tier. Keep equipment, wield requirements, fit, weather, oiling and charge fixed. A new material cannot grant a signature.
2. Run the enabled `material_interactions` batch. In the vise, repair a faced copper pick, replace its head with stamped iron, count the returned head and check corrosion and salvage after reload. Also test differential temper, duplicate slots, broken-head recovery, focus recuts and a plain swap at identical material. Repeat the native station, forge, Tide Rod, shard bath and corrosion suites with the switch off.
3. Compare equal-area dry, waterlogged and double slabs. A saturated porous block under freezing conditions and restraint on opposite faces takes less work. This applies during work only. It creates no permanent crack or free drop. These shape fractions and the 0 °C outdoor threshold are game approximations.
4. Repaint a wire with a copper pattern, then change its actual jacket. The paint is returned at crafting. Only paid material affects the sample. A fired binder supplies clay elements, a transparent jacket uses glass, and a hardened shell uses the obsidian surface. No hidden strand or magical continuity is inferred.
5. Compare tuned internals before and after replacing the weakest known material. The fixed-slot response can reduce the existing quarter bonus by up to one tenth of that bonus. It never changes a machine's required inputs, accepted grade or number of jobs. Remove the designated core and verify that the assembly still fails. The combined test separately checks the real electrum cell contacts and both charged Certus crystals in the coil recipe.
6. Start one discovery passively. Vary temperature and humidity independently after reload. Only a controlled trial may expand coverage. Compare copied notes, a second character and a fresh world. Restore a pre-test world backup to roll back inventory and machine changes. The research rollback command only withdraws a ruling.

The native tool stores versioned slot records for forge stamps and carving. Old tools with no record keep existing modifiers and receive no invented provenance. Preserve the entire world before enabling .11. Stop the server and restore the matching pre-test save and mod set before downgrading. Disabling the switch stops new logic and cannot undo an existing item or refund a paid action.

## Evidence and Release Checks

For the pack integration, all four catalog tests passed after the chemistry changes through `7679a3397`. The generated profiles, recipe counts, protected ingredients and coverage checks are reproducible without a game. Gameplay, live Jev, server costs and migration remain open on [#3859](https://github.com/cybersicilian/exilecraft/issues/3859).

At the initial checkpoint `db86c79160`, all changed Java sources passed targeted Java 21 compilation with cached dependencies and current sources for the furnace, salvage and spell hosts. All 11 JUnit tests in the matter package passed. The two standalone probes also ran. The game tests compiled but have not run. No Gradle build, game launch, paid call or live Jev acceptance was performed.

Run `python3 tools/materials/audit.py` for the matrix and control checks. Add `--json` for the namespace counts, exact unresolved construction references and Tinkers consumer paths. [Properties](properties.tsv), [interaction cases](interactions.tsv) and [Tinkers probes](tinkers.tsv) preserve the approved planning rows. A source lead can be a test or an API reference. It cannot certify an active hook.

| Stage | Current Evidence to Inspect | Next Acceptance Gate |
| --- | --- | --- |
| 1 · Inventory | 63 properties, 64 cases and 32 Tinkers paths. Compare glass, quartz, sandstone, clay, brick, terracotta and copper variants | Reconcile the live registry, shape states, facades, datapack overrides, optional mods and absent interactions |
| 2 · Model | `WorldWeightsTest` for 44. A raw fixture survives reload, disappears after removal, returns on restoration and is absent in a new world | Measure loaded-world latency and compare held-out, independently judged families against direct and shuffled controls |
| 3 · Shared Effects | 1, 3, 5, 6, 7. Retain ShardBath, Vessels, RuneMaterials and the single native leap. Compare the new contact with no contact | Run ShardBathGameTest, VesselTraitsGameTest and the rune floor controls. Verify no duplicate effect or inherited floor |
| 4 · Discovery | 41, 42, 44. `DiscoveryTest` covers the offline protocol, no late mutation, failed midpoint, simultaneous trials, negative evidence and rollback. `CompositionTest` compares a temporary activation edit with direct allocation | Verify actual authorized Jev answers, contradictory evidence, unsupported follow-up, stale requests and budget exhaustion. The activation experiment has no runtime authority |
| 5 · Transfer | 25, 43, 46 and T04–T09. `MaterialGameTest` and `StationGameTest.bondedPickHeadSurvivesSalvage` are in batch `material_interactions` | Require the enabled run, two players, repair and swap, real salvage, teaching, commerce, theft and copied old saves |
| 6 · Extend | 47–64. Compare dry and wet work, matched rooms, independent resistance and original shaft linings | Run the construction walkthrough including interrupted formation, adjacent unload and recovery. Reconcile remaining weather, ward, machinery, armor, transport, production, loot and addon paths |
| 7 · Release | Opt-in property defaults off. Keep the issue open | Verify a separately authorized combined build, disposable game, runtime costs, migrations, restart and disable path before any rollout |

### Raw Model Measurement

On January 1, 2027 the isolated Java 21 fixture ran on this Mac with one active processor and a 96 MiB heap. Reproduce against compiled rules with `java -Xmx96m -XX:ActiveProcessorCount=1 -cp "$RULES_CLASSES" tools/materials/Measure.java`. Each row uses one warm-up pass and the median of five passes of 10,000 positive queries. Each input was also tested one degree beyond its validated point. All 1,153 known and 1,153 changed-temperature checks passed.

| Detectors | Serialized Bytes | Direct Map ns/Query | Threshold Model ns/Query |
| ---: | ---: | ---: | ---: |
| 1 | 67 | 465 | 802 |
| 128 | 7,198 | 40 | 1,878 |
| 1,024 | 58,294 | 45 | 17,154 |

The exact path scans the detectors. The direct map was faster at all three sizes. Synthetic costs omit server work, suggestion scoring, persistence and network latency. The small first row is particularly sensitive to JVM warm-up. Measure real event frequency before raising capacity.

### Suggestion Controls

Run `tools/materials/Suggestions.java` with the same Java command and classpath. The 30 training and 18 held-out synthetic cases have disjoint identities. The fixture assigns labels by feature, so this verifies signal routing only. The updated weights and the nearest-example baseline both got 18 of 18. Shuffled labels produced six correct, nine incorrect and three abstentions. Blank weights and exact execution both abstained on all 18. No held-out case executed. There is no measured advantage over the nearest-example control or evidence of real scientific generalization yet.

The profile list, trial vocabulary, pulse budget, facing compatibility and deployment switch are initial implementation choices. Keep universal behavior independent of personal evidence. Extend operations only with a new version, bounded resource checks, repeatable controls and a matching client and server contract.
