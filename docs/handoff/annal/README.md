# Annal: the master plan and hand-off

**The goal (Ian, 2026-12-10).** He wrote the Ten Point Data white paper *Annal: A Layered Worldbuilding Engine*
(Plan v1.0), had it filed ("Yes, file it"), ruled on its one open tension ("Keep the switch"), then: "let's make a
master plan based on this research with its own independent handoff document so I can pass this to a different
agent". So: build Annal, a deterministic nine-tier world-record engine, with Exilecraft as its top content pack;
take the world simulation off SpacetimeDB; make Manifold's off-game half a standalone Rust crate.

This file is the entry point and stands on its own: a cold agent needs nothing from the conversation that made it.
Read § Pick it up cold, then the phase you take in § Work packages, then work.

| File | Holds |
| --- | --- |
| this README | Goal, rules, Ian's calls, code map, workstreams, critical path, work packages, seams, open questions, triage, progress log |
| [../../annal.md](../../annal.md) | The paper's index: tiers, what changes for Exilecraft, the 26-decision register, roadmap, risks |
| [../../papers/annal-layered-worldbuilding-engine.pdf](../../papers/annal-layered-worldbuilding-engine.pdf) | The paper itself (17 pages). Where this plan and the paper differ, the paper wins unless Ian has ruled |
| GitHub | Epic [#3163](https://github.com/cybersicilian/exilecraft/issues/3163); phases U0-U12 are #3164-#3171 and #3173-#3177 |

> This file is an index: it was over the 60 KB a file budget, so its text lives in the parts below (`README/`), in their original order, each at most 24 KB and named by its first heading. Search them with `grep -rn <word> README/`. Add new text to the part where its topic is (a list kept newest first starts in part 1). When a part passes 24 KB, move its tail to a new file beside it, `NNa-<first heading>.md`, and list it here.

## Contents

1. [Pick it up cold (six steps)](README/01-pick-it-up-cold-six-steps.md)
   - [Rules (all binding)](README/01-pick-it-up-cold-six-steps.md#rules-all-binding)
   - [Ian's calls (binding; ask before changing)](README/01-pick-it-up-cold-six-steps.md#ians-calls-binding-ask-before-changing)
   - [Code that exists today](README/01-pick-it-up-cold-six-steps.md#code-that-exists-today)
   - [Where Annal lives (decision 23)](README/01-pick-it-up-cold-six-steps.md#where-annal-lives-decision-23)
   - [Workstreams and critical path](README/01-pick-it-up-cold-six-steps.md#workstreams-and-critical-path)
   - [Work packages](README/01-pick-it-up-cold-six-steps.md#work-packages)
     - [U0 Determinism and the waist ([#3164](https://github.com/cybersicilian/exilecraft/issues/3164), K, 3 weeks) — **check passed 2026-12-10; stop rule not tripped (about 4-5x)**](README/01-pick-it-up-cold-six-steps.md#u0-determinism-and-the-waist-3164-k-3-weeks--check-passed-2026-12-10-stop-rule-not-tripped-about-4-5x)
     - [U1 Kernel ([#3165](https://github.com/cybersicilian/exilecraft/issues/3165), K, 4 weeks) — in progress](README/01-pick-it-up-cold-six-steps.md#u1-kernel-3165-k-4-weeks--in-progress)
     - [U2 Daemon, protocol, Java client; dual-run ([#3166](https://github.com/cybersicilian/exilecraft/issues/3166), H, 4 weeks)](README/01-pick-it-up-cold-six-steps.md#u2-daemon-protocol-java-client-dual-run-3166-h-4-weeks)
     - [U3 Factory core ([#3167](https://github.com/cybersicilian/exilecraft/issues/3167), F, 4 weeks) — in progress; Rust half landed 2026-12-10](README/01-pick-it-up-cold-six-steps.md#u3-factory-core-3167-f-4-weeks--in-progress-rust-half-landed-2026-12-10)
2. [U4 Cut-over; delete SpacetimeDB ([#3168](https://github.com/cybersicilian/exilecraft/issues/3168), H, 2 weeks)](README/02-u4-cut-over-delete-spacetimedb-3168-h-2-weeks.md)
   - [U5 Indexes, query, Genesis archive, viewer ([#3169](https://github.com/cybersicilian/exilecraft/issues/3169), K, 5 weeks)](README/02-u4-cut-over-delete-spacetimedb-3168-h-2-weeks.md#u5-indexes-query-genesis-archive-viewer-3169-k-5-weeks)
   - [U6 Vertical slice on 30 regions ([#3170](https://github.com/cybersicilian/exilecraft/issues/3170), W, 6 weeks)](README/02-u4-cut-over-delete-spacetimedb-3168-h-2-weeks.md#u6-vertical-slice-on-30-regions-3170-w-6-weeks)
   - [U7 Planet plan, raster pages, deltas ([#3171](https://github.com/cybersicilian/exilecraft/issues/3171), W, 5 weeks)](README/02-u4-cut-over-delete-spacetimedb-3168-h-2-weeks.md#u7-planet-plan-raster-pages-deltas-3171-w-5-weeks)
   - [U8 Standard packs, three lanes ([#3173](https://github.com/cybersicilian/exilecraft/issues/3173), W, 10 weeks) — **check passed 2026-12-10**](README/02-u4-cut-over-delete-spacetimedb-3168-h-2-weeks.md#u8-standard-packs-three-lanes-3173-w-10-weeks--check-passed-2026-12-10)
   - [U9 Economy, law, bodies; factory coupling; F3 ([#3174](https://github.com/cybersicilian/exilecraft/issues/3174), W + F, 6 weeks) — **check passed 2026-12-10 (Rust)**](README/02-u4-cut-over-delete-spacetimedb-3168-h-2-weeks.md#u9-economy-law-bodies-factory-coupling-f3-3174-w--f-6-weeks--check-passed-2026-12-10-rust)
   - [U10 Lorelog, sifter, aggregates; campaigns ([#3175](https://github.com/cybersicilian/exilecraft/issues/3175), W, 7 weeks) — **check passed 2026-12-10 (Rust)**](README/02-u4-cut-over-delete-spacetimedb-3168-h-2-weeks.md#u10-lorelog-sifter-aggregates-campaigns-3175-w-7-weeks--check-passed-2026-12-10-rust)
   - [U11 Full generation, compaction, archive ([#3176](https://github.com/cybersicilian/exilecraft/issues/3176), W, 4 weeks) — **check passed 2026-12-10 (Rust)**](README/02-u4-cut-over-delete-spacetimedb-3168-h-2-weeks.md#u11-full-generation-compaction-archive-3176-w-4-weeks--check-passed-2026-12-10-rust)
3. [U12 Deeds to fame; import/export; tabletop ([#3177](https://github.com/cybersicilian/exilecraft/issues/3177), W, 5 weeks) — **check passed 2026-12-10 (Rust)**](README/03-u12-deeds-to-fame-importexport-tabletop-3177-w-5-weeks.md)
   - [Seams with other work](README/03-u12-deeds-to-fame-importexport-tabletop-3177-w-5-weeks.md#seams-with-other-work)
   - [Open questions for Ian](README/03-u12-deeds-to-fame-importexport-tabletop-3177-w-5-weeks.md#open-questions-for-ian)
   - [Triage](README/03-u12-deeds-to-fame-importexport-tabletop-3177-w-5-weeks.md#triage)
   - [Progress log](README/03-u12-deeds-to-fame-importexport-tabletop-3177-w-5-weeks.md#progress-log)
   - [Hand-off policy (copied whole so it survives)](README/03-u12-deeds-to-fame-importexport-tabletop-3177-w-5-weeks.md#hand-off-policy-copied-whole-so-it-survives)
