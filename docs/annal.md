# Annal: the layered worldbuilding engine

Ian, 2026-12-10: filed the Ten Point Data white paper *Annal: A Layered Worldbuilding Engine* (December 2026,
Internal, Plan v1.0) and said "Yes, file it". The paper is [papers/annal-layered-worldbuilding-engine.pdf](papers/annal-layered-worldbuilding-engine.pdf);
this page is its index in the repo. Where they differ, the paper wins.

Status: **implementation in progress; the phase acceptance gates remain open.** The original roadmap and its
issue descriptions predate substantial implementation; see the master hand-off for current progress and outstanding checks. Epic [#3163](https://github.com/cybersicilian/exilecraft/issues/3163). It
**replaces SpacetimeDB** ([spacetime.md](spacetime.md), [#1442](https://github.com/cybersicilian/exilecraft/issues/1442)):
the SpacetimeDB work stays live until the cut-over (U4) passes its check, then it is deleted. Sizes, runtimes and
costs in the paper are design targets, not measurements.

## The idea

One general engine, Annal, in nine tiers. A tier may depend only on tiers beneath it, and may name nothing that
belongs to a tier above (the kernel doesn't know what a person is; the standard packs don't know what a Starwatch
is; nothing below the adapters knows what a chunk is). Exilecraft is content at the top. A tabletop adapter is the
second consumer that proves the engine is general.

| Tier | Name | Holds | Crates |
| --- | --- | --- | --- |
| T0 | Axioms | Fifteen axioms of a world record (identity, time, place, event, causation, state is a fold, fact and claim, provenance, observation, level of detail, lazy generation, anchors, branches, retention, determinism) and the owner's law file | prose, `LAWS.curve` |
| T1 | Kernel | Fixed-point maths, counter-based RNG, canonical encoding, BLAKE3 hash chain, append-only segments, manifest, prolly-tree snapshots, branches, retention, audit | `annal-det`, `annal-store` |
| T2 | World-record model | Entities, events, claims (preferred, normal, deprecated), level of detail, indexes, Lorelog (a Datalog with "as of", "believed by", "why", three-valued answers), handles | `annal-model`, `annal-lorelog` |
| T3 | Simulation runtime | Genesis (staged, checkpointed, parallel) and Chronicle (slices of at most 16 ms, deeds from an outbox), proposals with a sorted merge, the spread kernel, pacing, the schedule | `annal-sim` (from `simcore`) |
| T4 | Standard library | Ten setting-free packs: geo, ecology, demography, culture, faith and tales, kin-polity, economy, conflict, artifacts, sifting | `annal-std-*` |
| T5 | Factory module | Manifold's off-game half as a standalone crate any automation game can use, plus the one crate that knows both a factory and a market | `manifold-core`, `manifold-annal` |
| T6 | Host and service | The daemon, its protocol, identity, backups, the live view; no hosted database | `annald`, `annal-proto`, `annal-view`, `annal-jvm` |
| T7 | Adapters | Minecraft and NeoForge (Exile Core, Commons, Legends, Manifold), tabletop and game master | `annal-gm` |
| T8 | Exilecraft pack | The peoples, the Starfall, the Wake, the Founding Record as anchors, the globe, rings and acts, tuned parameters, the Satiscraftory binding, quests, generated text | `exile-pack` |

**The waist** (frozen once, at the end of U1): the event row, the sealed segment file and the canonical encoding.
Everything above is versioned freely. Packs have four parts (schema, rules, generators, renderers); a renderer takes
handles to facts and claims, never free text. Third-party packs run as WebAssembly with no clock, randomness or I/O.

## What changes for Exilecraft

- **Time while nobody plays is catch-up.** Which slices are due is a pure function of the ledger at last attendance
  and the wall clock: for the first seven real days the economy steps once per in-game hour and seasons turn every 42
  in-game days; after that only seasons turn, towns in aggregate, factories at steady state. A daemon running live
  and a game catching up on open reach the same bits. 72 in-game days and 1.7 seasons per real day; a month away is
  about thirteen in-game years. This keeps Ian's ruling that time goes on (2026-12-05, [spacetime.md](spacetime.md) § Ian's calls);
  the pacing presets are where it is softened. **Ian, 2026-12-10: "Keep the switch"**: the move to aggregate towns and steady-state
  factories after seven days stays, overruling his 2026-12-04 call for full fidelity off-screen at any length of
  absence (DESIGN-CALLS § "Annal replaces SpacetimeDB" 6).
- **Where it runs:** a sidecar daemon for singleplayer (started and stopped with the game), a service beside a
  dedicated server, an optional rented machine, the engine as WebAssembly inside the JVM through Chicory as the
  fallback, and a static replica of sealed segments for sharing legends.
- **Transport:** Unix-domain socket (loopback TCP fallback), length-prefixed frames in the canonical encoding, fixed
  point, no 2 MB call limit, no JSON.
- **Identity and backups:** a signing key per world in its save; the owner's token sees everything, players see
  nothing by default (plots stay secret). The archive lives in the save, and an older save opens as a branch.
- **Factories:** four fidelities, F0 live (Java, loaded chunks), F1 measured (today's every-20-ticks replay), F2
  next-event, F3 steady-state (an exact-rational linear programme). Items and energy are conserved across them. A
  line has one owner at a time under the hand-over state machine (paper § 5). Java Manifold stays authoritative for
  loaded lines; the Rust core owns lines off-game; shared test vectors hold them together. Only flows across a
  factory's boundary become ledger events.
- **Unit of time:** a 32-bit count of *beats* of 20 game ticks with a precision tag, replacing the "world minute".

## Decision register

Taken in the paper (Table 8); the owner can overturn any at its tier's cost. 2, 4, 11, 12 and 19 change the
earlier papers.

| # | Decision | Taken |
| --- | --- | --- |
| 1 | Names | Annal for the engine; Manifold core for the factory module; the Exilecraft pack |
| 2 | Tier order | The factory module sits below the host |
| 3 | The waist | Event row, segment and canonical encoding, frozen at the end of U1 |
| 4 | Unit of time | 32-bit count of beats of 20 game ticks, with a precision tag |
| 5 | Numbers | Fixed point only in persistent state |
| 6 | Hash | BLAKE3 |
| 7 | Storage beneath segments | Plain immutable files; no embedded third-party store |
| 8 | Query surface | The Rust interface first; Lorelog text in U10; no SQL |
| 9 | Vector search | Outside the ledger, tooling only |
| 10 | History of awareness | Keyframes each decade, replayed by the spread kernel |
| 11 | Default host | Sidecar for singleplayer; service for a dedicated server; in-process engine always present as fallback |
| 12 | Unattended time | Seven-day fine window, then seasons only |
| 13 | Transport | Unix-domain socket, loopback TCP fallback, canonical frames |
| 14 | Identity | A key per world in the save; the owner's token sees all; players get no view by default |
| 15 | Backups | The archive lives in the save; an older save opens as a branch |
| 16 | Sync | Replay of inputs; no CRDTs |
| 17 | Java rules | Retire the Java realm rules after U0, and Commons' offline economy after U4 once the in-process engine conforms |
| 18 | Java Manifold | Stays for loaded lines; the Rust core owns off-game lines |
| 19 | Factory events | Batched per line per in-game day while attended, per season otherwise |
| 20 | Steady-state solver | Exact rationals; if 1,000 nodes can't be solved in 50 ms, long spans use next-event with a cap |
| 21 | Third-party packs | WebAssembly components only |
| 22 | Memory | Live daemon at most 300 MB; Genesis low-memory profile at most 512 MB under 12 GB machines; Full tier needs 16 GB or a second machine; the 8 GB heap is unchanged |
| 23 | Repository | A separate workspace inside this repository with a dependency check until the waist is frozen; its own repository after |
| 24 | Licences | Engine tiers MIT or Apache-2.0; Manifold MIT; Satiscraftory GPLv3 as content; setting text reserved |
| 25 | Generation tier | Standard by default; Full by choice; Archive on dedicated servers |
| 26 | First laws to prove | Injective encoding, exact share splitting, commuting proposals, the hand-over state machine, the schedule function |

Laws are written per tier in Curve (`LAWS.curve` is Ian's, proofs in `PROOF.curve`); all remain drafts until he
accepts them (paper Table 10). **Accepted so far: the kernel's K1 to K8** (Ian, 2026-12-13, #3164), marked at the
head of `libs/annal/laws/T1/LAWS.curve`; K9 to K16 and the other tiers' laws are still drafts. A tier ships only when every law in its block carries a tag and its receipt verifies.

## Roadmap

| Phase | Issue | Weeks | Done when |
| --- | --- | --- | --- |
| U0 Determinism and the waist | [#3164](https://github.com/cybersicilian/exilecraft/issues/3164) | 3 | Native and in-JVM builds write the same bytes for a 10,000-event fixture |
| U1 Kernel | [#3165](https://github.com/cybersicilian/exilecraft/issues/3165) | 4 | A re-roll restores the exact state root in a second; 10,000 crash runs clean |
| U2 Daemon, protocol, Java client; dual-run | [#3166](https://github.com/cybersicilian/exilecraft/issues/3166) | 4 | Per-turn digests agree with the hosted database for 14 days |
| U3 Factory core | [#3167](https://github.com/cybersicilian/exilecraft/issues/3167) | 4 | Fifty recorded lines give the same stores in Java and Rust |
| U4 Cut-over; delete SpacetimeDB | [#3168](https://github.com/cybersicilian/exilecraft/issues/3168) | 2 | Catch-up equals live on three worlds; the CI check passes |
| U5 Indexes, query, Genesis archive, viewer | [#3169](https://github.com/cybersicilian/exilecraft/issues/3169) | 5 | A legends page in 5 ms on a default world |
| U6 Vertical slice on 30 regions | [#3170](https://github.com/cybersicilian/exilecraft/issues/3170) | 6 | A ruin's strata, its shrine, a wrong ballad and a chronicle all trace to events |
| U7 Planet plan, raster pages, deltas | [#3171](https://github.com/cybersicilian/exilecraft/issues/3171) | 5 | The plan builds in 5 minutes; mines sit on real ore |
| U8 Standard packs (three lanes) | [#3173](https://github.com/cybersicilian/exilecraft/issues/3173) | 10 | Each pack passes its vectors; a 3,000-year soak stays in band |
| U9 Economy, law, bodies; factory coupling; F3 | [#3174](https://github.com/cybersicilian/exilecraft/issues/3174) | 6 | Factory goods are priced in towns; a default causes a war in a soak |
| U10 Lorelog, sifter, aggregates; campaigns | [#3175](https://github.com/cybersicilian/exilecraft/issues/3175) | 7 | Incremental patterns in 1 ms per slice; era metrics in band |
| U11 Full generation, compaction, archive | [#3176](https://github.com/cybersicilian/exilecraft/issues/3176) | 4 | A full world within 300 MB and 1.5 GB peak; the bundled decoder reads it |
| U12 Deeds to fame; import/export; tabletop | [#3177](https://github.com/cybersicilian/exilecraft/issues/3177) | 5 | A demonstration campaign runs with no Exilecraft content |

U1 to U3 and the lanes of U8 can run in parallel. The SpacetimeDB exit and the factory extraction come first
because they carry the most operational risk. **Stop rules:** if U0 shows the in-JVM engine more than ten times
slower than native on the append and merge loop, decision 11 is revisited before U2; if catching up a seven-day
absence exceeds 30 s in U4, the fine window shortens.

**Migration off SpacetimeDB:** export every hosted table into an import bundle (a branch whose first events assert
the imported state); dual-run with per-pack digests each turn, fourteen days of agreement on a test world as the gate;
cut over to the socket client with the hosted side read-only for 30 days; delete the databases, reducers, HTTP client
and shims, with a CI check that fails if any SpacetimeDB dependency or endpoint returns.

## Open risks (paper § 8)

- The in-JVM speed, catch-up time, steady-state cost and every size are estimates; U0 measures the fallback first.
- A native sidecar may be blocked by an OS or antivirus inside a modpack; the in-process engine is the answer, slower
  and without the Full generation tier (Table 9 marks Windows/macOS/Linux "at risk").
- The two factory implementations may drift; shared vectors and differential runs on recorded lines guard it.
- The dual-run may disagree where hosted values passed through JSON; only turns after the import are compared.
- The 8 GB heap is "at risk until measured" (decision 22 keeps the daemon outside the heap).
- Not built here before Ian asks: no Cargo or Gradle build runs by default (AGENTS.md, Monolith § 2).

## Related

**Master plan and hand-off for agents: [handoff/annal/README.md](handoff/annal/README.md).** [spacetime.md](spacetime.md) (replaced), [spacetime-factory-1757.md](spacetime-factory-1757.md) (its hand-over
carries into U3), [simulation-engine.md](simulation-engine.md) (Manifold), [lore-generation.md](lore-generation.md),
[economy.md](economy.md). The paper cites two earlier internal papers (*Deep History for a Living World*, and the
design records for realms, the world simulation, the economy, the factory engine, lore and the globe); their
simulation layers are the ten standard packs with the setting nouns removed.
