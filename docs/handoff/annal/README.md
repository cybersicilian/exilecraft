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

## Pick it up cold (six steps)

1. Read [AGENTS.md](../../../AGENTS.md) (machine rules: one game, a build queue, the monolith) and § Rules below.
2. Read [../../annal.md](../../annal.md) whole, then paper §§ 3-6 for the tier you will touch.
3. Read § Code that exists today: most of Annal starts from Rust already in `libs/exile-sim/`.
4. Take the top unclaimed line of § Triage. Claim it: `fork_handoff` (eng-journal MCP) with `claim=#N`, or
   `uv run --project ~/Documents/Projects/composite ej handoff fork --claim N` from the repo root, and comment on
   the issue that you have it.
5. Work its package in § Work packages. Write the code, then one `cargo test` on `libs/annal/` at the end (Rules 2).
6. Before you stop: tick the package's checklist, add a line to § Progress log, update the issue, re-rank § Triage,
   and `merge_handoff` (or `pass_handoff` with a resume note if unfinished).

## Rules (all binding)

1. **One checkout, on `main`.** No worktrees, no worktree subagents. Stage your own paths by name; land with
   `tools/git/land.py -m MSGFILE PATH...` (use `--compose FILE=SCRIPT` for shared files like `HANDOFF.md` and
   `docs/progression/DESIGN-CALLS.md`, so only your lines land). Never `git add -A`.
2. **No builds by default** (Ian, 2026-12-05): write the code, land it unbuilt, say it was not compiled. When Ian
   asks for a build, run one per task at the end. Gradle goes through `tools/game-slot/build.py`. **Exception
   (Ian, 2026-12-10: "Yes, allow it"): agents may run `cargo test` (and the `cargo build` it needs) on `libs/annal/`
   without asking**, at most one `cargo` run at a time on the machine, once per task at the end, not after each edit.
   It covers that workspace only: Gradle, `libs/exile-sim`, games and GameTests still need his word. Homebrew's `cargo`
   is first on PATH and has no WebAssembly target: for a `wasm32` build put rustup's toolchain `bin` first
   (`libs/annal/README.md`).
3. **Games:** one modded Minecraft plus one GameTest server per machine, launched through `tools/game-slot/`; never
   touch `~/.cache/exile-game-slot.hold`; stop what you start before your turn ends. Heap is hard-capped at 8 GB.
4. **Laws in Curve.** Each tier keeps a folder with its model, `LAWS.curve` and `PROOF.curve`. Ian owns every
   `LAWS.curve`: propose laws in it as drafts, never mark one accepted. Run `curve guide` first; run
   `curve PROOF.curve` before committing a proof. A tier ships only when every law in its block carries a tag
   (proven, conformed by vectors, or guarded by an audit) and its receipt verifies.
5. **The layering rule.** A crate imports only lower tiers and names nothing from a tier above (the kernel does not
   know what a person is; standard packs do not know what a Starwatch is; nothing below the adapters knows what a
   chunk is). Put a dependency check in CI from the first crate.
6. **Determinism.** Fixed point only in persisted state; counter-based RNG; sorted merge of proposals; same seed,
   snapshot and inputs give the same bits on every build, native and WebAssembly.
7. **Report every check** as passed, failed or not run, with seeds and build hash (paper § 8).
8. **Players never see mod names; no free text from generators** (renderers take handles only).
9. **Hand-off policy:** keep this file and the repo's `HANDOFF.md` current (full policy at the end).

## Ian's calls (binding; ask before changing)

| Date | Call |
| --- | --- |
| 2026-12-10 | Agents may run `cargo test` on `libs/annal/` without asking (Rules 2) |
| 2026-12-10 | File the Annal paper; Annal replaces SpacetimeDB (DESIGN-CALLS § "Annal replaces SpacetimeDB") |
| 2026-12-10 | **Keep the seven-day switch:** past seven real days away, towns run in aggregate and factories at steady state (F3); within it, and while anyone plays, full fidelity |
| 2026-12-05 | Time and seasons go on while nobody plays (kept: catch-up honours it) |
| 2026-12-04 | Off-screen simulation authoritative and high fidelity; loaded chunks show its state and write back (still true inside the fine window) |
| 2026-12-02 | A live web view of the simulation outside the game (now Annal's viewer, `annal-view`) |
| 2026-11-30 | 8 GB heap is a hard cap; optimise memory, never raise `-Xmx` (decision 22) |
| standing | The pack is played multiplayer, two to eight players in one house; plots stay secret from players (decision 14) |

The paper's 26 decisions ([annal.md § Decision register](../../annal.md#decision-register)) are taken; Ian can
overturn any. Anything not listed is a default an agent may set and record in `docs/progression/DESIGN-CALLS.md`.

## Code that exists today

*Unverified* marks what this plan inferred from names without reading the code.

| Today | What it is | Becomes |
| --- | --- | --- |
| `libs/exile-sim/rules/src/simcore/` (`clock`, `calendar`, `contract`, `harness`, `realm_towns`, `tests`) | The simulation core the paper names | Seed of `annal-sim` (T3) |
| `libs/exile-sim/rules/src/codec.rs`, `dice.rs` | Encoding and dice | Candidates for `annal-det` (T1); check they are canonical and counter-based before reuse (*unverified*) |
| `libs/exile-sim/rules/src/realm/` (world, ledger, index, event, people, relations, step/{court,succession,plots,...}, history/genesis) | Realm politics and deep history, with golden tests | Split: setting-free parts to `annal-std-kin-polity`, `conflict`, `demography`; Exilecraft nouns to `exile-pack` (T8) |
| `libs/exile-sim/rules/src/econ/` (life, season, trade, steps, links, far, price_level) | The town economy, tested | `annal-std-economy` (T4); `far.rs` informs aggregate towns past the fine window |
| `libs/exile-sim/rules/src/story/` (director, arcs, hooks, legacies, model, adapt, variety) | Exile AI's story director, held to Java goldens in `rules/tests/` | `faith, tales` pack for the setting-free parts; the director stays in `exile-pack` |
| `libs/exile-sim/rules/src/factory.rs`, `factory_belt.rs` (+ tests) | Rust port of Manifold's line replay | Seed of `manifold-core` (T5) |
| `libs/exile-sim/module/` (reducers `run_slice`, `do_deed`, `turn`, `factory_hand`, `econ_*`, ...) | The SpacetimeDB module | Replaced by `annald` + `annal-proto`; **deleted at U4** |
| `libs/exile-sim/new-server.sh`, Exile Core `exile_core/sim/` (`SimSetup`, `SimCommand`, `SimData`, `SimEvents`), `api/ExileServices` | Publishing to Maincloud and the game's HTTP link | Replaced by `annal-jvm` and a socket client; `/exile sim` rewired to the daemon; deleted at U4 |
| Exile Commons `economy/EconomyView`, `town/Settlement` | Game side of the economy link | Talk to the daemon through `annal-jvm` (U2) |
| `libs/exile-sim/view/`, `libs/exile-sim/economy/web` | Web views of the simulation | Seed of `annal-view` (T6) reading sealed segments plus a live tail |
| Manifold (`mods/manifold`, also `~/Documents/Projects/manifold`): `rules/LineReplay`, `factory/LineHandOff`; Compat `manifold/ManifoldKeeper` | Live and measured factory engine; the #1757 hand-over, compiled, not played | Java stays authoritative for loaded lines (F0); hand-over re-pointed at the daemon (U3); shared test vectors with `manifold-core` |
| `~/Documents/Projects/curve` | The Curve language | Laws and proofs for every tier |
| `libs/annal/` (since 2026-12-10) | The engine's workspace: `annal-det`, `annal-store`, `annal-wasm`; `laws/T1`; `WAIST.md`; `tools/`; `jvm/` | Grows a crate per row of § Where Annal lives; see its [README](../../../libs/annal/README.md) for how to run it |

Docs this replaces or touches: [../../spacetime.md](../../spacetime.md) (marked replaced),
[../../spacetime-factory-1757.md](../../spacetime-factory-1757.md), [../../simulation-engine.md](../../simulation-engine.md),
[../../lore-generation.md](../../lore-generation.md), [../../economy.md](../../economy.md),
`libs/exile-sim/rules/README.md`.

## Where Annal lives (decision 23)

A separate Cargo workspace inside this repository, **`libs/annal/`** (agent default; the paper fixes only "a
separate workspace with a dependency check"). One crate per row of paper Table 2:

```
libs/annal/
  Cargo.toml                 workspace; members below
  laws/T0 .. laws/T7/        model, LAWS.curve (Ian's), PROOF.curve per tier
  crates/annal-det           T1  fixed point, counter RNG, canonical encoding, BLAKE3
  crates/annal-store         T1  segments, hash chain, WAL tail, manifest, prolly snapshots, branches, retention
  crates/annal-model         T2  entities, events, claims, LOD, indexes, handles
  crates/annal-lorelog       T2  the Datalog dialect: text, as-of, why, three-valued answers; standing aggregates
  crates/annal-sim           T3  Genesis, Chronicle, proposals and merge, spread kernel, pacing, schedule
  crates/annal-std-*         T4  geo, ecology, demography, culture, faith-tales, kin-polity, economy, conflict, artifacts, sifting
  crates/manifold-core       T5  MIT; depends on annal-det only
  crates/manifold-annal      T5  the factory-to-market coupling
  crates/annald, annal-proto, annal-view, annal-jvm   T6
  crates/annal-gm            T7  tabletop CLI and local page
  packs/exile-pack           T8  Exilecraft content
  tools/deps-check           CI: imports point down; no SpacetimeDB after U4
```

Licences per decision 24: engine crates MIT or Apache-2.0; Manifold MIT; Satiscraftory GPLv3 is read as data, never
copied in; setting text is Ian's. Moving the workspace to its own repository waits until the waist freezes (end of U1).

## Workstreams and critical path

Four workstreams. The fan-out cap is about four lanes; Ian prefers one agent working a list over a fan-out, so run
them as sessions in this checkout, each owning its own folders.

| Workstream | Phases | Owns |
| --- | --- | --- |
| **K. Kernel and waist** | U0, U1, then U5 | `libs/annal/crates/annal-det`, `annal-store`, `annal-model`, `laws/T1`, `laws/T2` |
| **H. Host and migration** | U2, U4 | `annald`, `annal-proto`, `annal-jvm`, `annal-view`, Exile Core `exile_core/sim/`, Commons economy link, `libs/exile-sim/module` (until deletion) |
| **F. Factory** | U3, then U9's coupling | `manifold-core`, `manifold-annal`, `mods/manifold` hand-over, Compat `manifold/` |
| **W. World and packs** | U6, U7, U8 (three lanes), U9, U10, U11, U12 | `annal-sim`, `annal-std-*`, `annal-lorelog`, `packs/exile-pack`, `annal-gm` |

```
U0 ──► U1 ─┐
   ├──► U2 ─┼──► U4 ──► U5 ──► U6 ─┐
   └──► U3 ─┘                U7 ─┴──► U8 ──► U9 ──► U10 ──► U11 ──► U12
```

Critical path U0 → U1 → U4 → U5 → U6 → U8 → U9 → U10 → U11 → U12: about 52 engineer-weeks of the 69 total (paper
estimates, one engineer). U2 and U3 run beside U1; U7 beside U6; U8 in three lanes.

## Work packages

Each package: the issue, what to write, what to reuse, the check that closes it (the paper's "done when"), the
laws it must tag. Tick boxes as you land work.

### U0 Determinism and the waist ([#3164](https://github.com/cybersicilian/exilecraft/issues/3164), K, 3 weeks) — **check passed 2026-12-10; stop rule not tripped (about 4-5x)**
- [x] `libs/annal/` workspace and `tools/deps_check.py` (a crate names its tier and the crates it may import).
- [x] `annal-det`: Q32.32 fixed point with exact share splitting and carried fractions; counter-based RNG; canonical encoding (injective both ways, tested); BLAKE3; a sorted merge. Written fresh: `rules/src/dice.rs` returns floats and `codec.rs` is JSON helpers, so neither was canonical.
- [x] `annal-store`: the event row, sealed columnar segments, hash chain, write-ahead tail with torn-frame recovery, the log.
- [x] The same code as WebAssembly inside the JVM through Chicory 1.7.5 (`libs/annal/jvm/`), and the benchmark.
- [x] Draft laws K1-K8 in `laws/T1/LAWS.curve`; K2 (state is the fold) proven (`curve PROOF.curve`: ALL PROOFS CHECK). Ian has not accepted any.
- **Done when:** native and in-JVM builds write the same bytes for a 10,000-event fixture. **Passed**: both give digest `bc36b207…ee34` (seed 2026, sealing every 512), pinned in `fixture::tests::same_seed_same_bytes`. A reader written from `WAIST.md` alone (`tools/annal_decode.py`) decodes the same rows.
- **Stop rule (in-JVM over 10x slower): not tripped on the best measurement so far.** Run back to back at load average ~20 on 18 cores (2026-12-10): best-of-seven append 378 ms native against 1,444 ms in-JVM (3.8x); merge 61 ms against 279 ms (4.6x). By CPU time, which load disturbs less: native 2.33 s for its whole run (about 0.33 s per append-and-merge pass), so even the JVM's contended wall time (1.72 s a pass) is about 5x. The three earlier runs at load up to 160 read 3x to 25x because the JVM's compiler threads were starved; they are on #3164. An idle-machine run is still worth having, but nothing measured supports over 10x, so decision 11 stands and U2 may proceed.
- **Also:** decision 17 retires the Java realm rules after U0: [#3182](https://github.com/cybersicilian/exilecraft/issues/3182).

### U1 Kernel ([#3165](https://github.com/cybersicilian/exilecraft/issues/3165), K, 4 weeks) — in progress
- [x] Manifest `annal-manifest-1` (atomic replace): named branches (canon first), each with its segments and snapshots.
- [x] Prolly-tree snapshots (`prolly.rs`): same entries, same root; a small change writes few chunks; `diff` opens only what differs. `apply` rewrites only the chunks along the paths its edits touch (3 edits: 59 chunk reads in 400,000 entries, 39 in 20,000) and gives the root `build` would: 400 seeded cases.
- [x] Branches and rollback: `branch(name, at_seq)` shares whole segments, `checkout`; a re-roll is the two together. Tested: the re-rolled rows fold to the very root the snapshot recorded; canon is untouched.
- [x] Seeded fault injection (`fault.rs`): 10,000 crashes on one branch and 3,000 across branches, snapshots and checkouts; every acknowledged row survives, every branch opens. A failed write poisons the log until reopened.
- [x] `WAIST.md` (the written description) and the Python reference reader.
- [x] Retention (`retain.rs`): hot tail, warm sealed, cold compacted (`Log::compact` merges a run of segments into one and keeps the chain through a `closes` id). Culling reduces a row to its place and time (kind 4294967295), never one a later row names as a cause. Other branches keep the segments they share.
- [x] `Log::audit` walks every branch (chain, tails, snapshots, chunks; reports rows citing culled rows and loose files); `Log::sweep` removes loose files.
- [x] Declared limits (2026-12-10): tail and segment rows and payload bytes, segments, snapshots and branches of a log, snapshot keys and values; table in `limits.rs` and `WAIST.md`.
- [x] The bundled decoder (2026-12-10): `segment::text` prints a sealed segment a line a row, losing nothing; `annal-wasm` exports it as `annal_decode`; `jvm/decode.sh` checks the module's text against the native decoder's on every segment of a fixture log.
- [x] Schema upcasters (2026-12-10, `annal-model/src/schema.rs`): a payload is `[version, body]`; a kind's upcasters are total functions run at read, oldest step first; reading changes no stored byte. The version lives in the payload by the model's convention (my default; Ian may still choose a row field before the waist is frozen, which would replace the convention).
- [ ] Still open on [#3184](https://github.com/cybersicilian/exilecraft/issues/3184): digest rows are the higher tier's to write (T2 schema, U5) and the kernel does not check one exists before a cull; an audit of a 3,000-year soak archive (needs U5).
- [x] Draft laws K9-K14 in `laws/T1/LAWS.curve` (atomic manifest, snapshot round trip, branch isolation, cull at zero references, compaction preserves results, sweep), each tagged with the test that holds it. None proven in Curve yet; none accepted.
- [ ] Freeze the waist (event row, segment file, canonical encoding) at the end; record the freeze on #3163.
- **Done when:** a re-roll restores the exact state root in a second; 10,000 crash runs clean. Crash runs: **passed**. Re-roll root: **passed** for exactness; the time is printed by `a_reroll_restores_the_exact_state_root` and not yet measured at world size.

### U2 Daemon, protocol, Java client; dual-run ([#3166](https://github.com/cybersicilian/exilecraft/issues/3166), H, 4 weeks)
- [x] `annal-proto` (`libs/annal/crates/annal-proto`): frames of canonical values with a 4-byte tag, 16 MiB limit refused before the body; calls, streamed parts in order, replies, cancel; a decoder for any cutting of the stream. It knows no socket.
- [ ] The sockets themselves (Unix-domain, loopback TCP fallback) belong to `annald` and the clients.
- [x] `annald` (`libs/annal/crates/annald`): one process per world, serving its log over a Unix socket (append, seal, head, streamed rows, snapshot, branch, checkout, audit, stop), a thread per connection, with a Rust client. Tested end to end: two clients, a re-roll over the wire, a restart.
- [x] Batched appends (`Log::append_batch`, `log.append_batch`): one write and one wait for the disk. 1,000 rows over the socket in 5.9 ms, against 27 s one at a time. A crash may keep a batch's first rows without its last (3,000 seeded cases), so a batch that must stand or fall together ends with a row saying it is whole: that row is the T2 schema's to define (U5).
- [ ] Still to come in the daemon ([#3189](https://github.com/cybersicilian/exilecraft/issues/3189)): the rules (`libs/exile-sim/rules`, needs Ian's word to build), sidecar start and stop, loopback TCP. `log.rows` now reads only the segments its range touches and sends each part as it is made.
- [x] The Java client (`libs/annal/jvm/AnnalClient.java`, plain Java 21, no libraries): canonical values, BLAKE3 for frame tags, frames, calls with streamed parts, over a Unix-domain socket. `jvm/client.sh` starts the real daemon and runs the client's check through it: 301 rows written and read back, then the Python reader reads the folder. Passed 2026-12-10.
- [ ] `annal-jvm` as a module the mods use: the client packaged into Exile Core's build, and the in-process engine (Chicory, `jvm/Bench.java`) behind the same calls as fallback. Needs a Gradle build: Ian's word.
- [x] Identity, first half (2026-12-10, `annald/src/identity.rs`): a key per world in `<LOG_FOLDER>.key` (32 random bytes, owner-readable only, made on first start); the owner's token is derived from it; over the socket every call but `hello` is refused until the connection has shown the token. The Java client derives the same token and is checked against the real daemon.
- [ ] Identity, second half: signed deed batches (needs a signature scheme chosen: nothing in the workspace does public-key signatures, and a hand-written one is not acceptable), and any view for a caller without the owner's token (the tiers above decide what; today it is nothing).
- [ ] Migration step 1: export every SpacetimeDB table to an import bundle; the import makes a branch whose first events assert the imported state, with provenance.
- [ ] Migration step 2: dual-run. The game sends every deed to both systems and compares a digest per pack each turn; compare only turns after the import (JSON-damaged values before it).
- **Done when:** per-turn digests agree with the hosted database for 14 days on a test world.
- **Needs Ian:** running the dual-run touches his Maincloud databases (reading them is fine; any publish needs his word).

### U3 Factory core ([#3167](https://github.com/cybersicilian/exilecraft/issues/3167), F, 4 weeks) — in progress; Rust half landed 2026-12-10
- [x] `manifold-core` (`libs/annal/crates/manifold-core`, depends on `annal-det` only): stores and stages in Q32.32. The rule differs from `rules/src/factory.rs` where doubles hid a flaw: everything rounds down, a give may hold under one unit made and waiting, and a stage may not name one store twice on a side (two flows into one store overfilled it).
- [x] Belts (the lane with gaps): `manifold-core/src/belt.rs`, a general conveyor in fixed point (length, speed, gap, lanes of stacks in transit, a draw on an energy store taken in whole ticks, a drop rule that counts what it drops). The cases of `factory_belt_tests.rs` are restated in it; 300 seeded belt lines stay sound and lose count of nothing; `vectors/belts.txt` holds twenty belt lines before and after. A line with belts runs by measured steps only (no next-event jump yet).
- [ ] Still on [#3187](https://github.com/cybersicilian/exilecraft/issues/3187): the adapter that turns Create's bodies and drives (`Body`, `Drive` in `factory_belt.rs`: speed caps, setpoints, reach, the Lumen's gap) into the belt's numbers; fluid segment and power network as records of their own (today a fluid rides a lane in millibuckets and a grid is an energy store); then retiring `libs/exile-sim/rules/src/factory*.rs`.
- [x] F1 measured (`Line::advance`) and F2 next-event (`Line::advance_by_events`), which lands on exactly F1's state: tested on 600 seeded lines and a blocked chain run for a game year. Conservation: a good that is only moved keeps its total through any step.
- [ ] F2 skips only stretches where every stage is flat out or still (8% of steps on the mixed samples); bottlenecked lines fall back to measured steps: [#3186](https://github.com/cybersicilian/exilecraft/issues/3186).
- [x] The hand-over (`handover.rs`): numbered offers, repeated until answered; old ones ignored; the giver stops before it offers and keeps the load until answered. 5,000 seeded runs over a channel that drops, repeats, delays and reorders: never two owners, nothing lost (110,992 hand-overs).
- [ ] Re-point `LineHandOff` and `ManifoldKeeper` at the daemon instead of SpacetimeDB (after U2); [../../spacetime-factory-1757.md](../../spacetime-factory-1757.md) holds the requirements that carry over.
- [x] Shared vectors: fifty seeded lines before and after a run, as plain text (`vectors/lines.txt`, form at the top of `src/vectors.rs`); the Rust core reproduces them both ways.
- [ ] Java Manifold reproduces them, and fifty lines recorded from a real game join them (needs a Gradle build and a game: Ian's word): [#3185](https://github.com/cybersicilian/exilecraft/issues/3185).
- **Done when:** fifty recorded lines give the same stores in Java and Rust. **Not yet**: the Rust side holds its fifty; Java has not been run against them.

### U4 Cut-over; delete SpacetimeDB ([#3168](https://github.com/cybersicilian/exilecraft/issues/3168), H, 2 weeks)
- [x] The schedule function (`libs/annal/crates/annal-sim`, tier 3: `clock.rs`, `schedule.rs`): `due(attended, from, to)` gives the slices in order. For seven real days after the last attendance: the economy every in-game hour and a season every 42 in-game days, fine; after: seasons only, coarse (Ian: "Keep the switch"). Cutting the stretch anywhere gives the same slices. Draft laws S1-S3 in `laws/T3/LAWS.curve`.
- [x] [Local adapter](../../../libs/annal/crates/annal-exile/README.md) for disposable worlds. The launcher selects a private per-save process with `-Dexile.annal=/absolute/path/to/annal-exile`. It runs the existing pure realm and economy rules, saves season pages and ledgers to the Annal log and commits the market sequence alongside the town balances. The game calendar owns time in this mode. Compatibility pipes and JSON are temporary until [#3189](https://github.com/cybersicilian/exilecraft/issues/3189).
- [ ] The runtime that runs the due slices (the realm from `libs/exile-sim/rules/src/simcore`, factory lines from `manifold-core`), and what coarse means for towns and factories (F3).
- [ ] Catch-up on open equals a daemon that ran live; checkpoint restore equals re-running.
- [ ] Migration step 3: the game's simulation service switches to the socket client; hosted side read-only 30 days.
- [ ] Migration step 4: delete `libs/exile-sim/module`, `new-server.sh`, the HTTP client and contract shims; rewrite `/exile sim`; CI fails if a SpacetimeDB dependency or endpoint returns. Close #1442 with the commit.
- [ ] Decision 17: retire Commons' offline economy once the in-process engine conforms.
- **Done when:** catch-up equals live on three worlds; the CI check passes.
- **Towards the stop rule (2026-12-10):** seven real days of one five-stage line take 207 ms by measured steps on a loaded machine, so about 145 such lines fit in 30 s on one thread before the economy is counted. Lines are independent, so they can run in parallel.
- **Stop rule:** a seven-day absence taking more than 30 s to catch up → shorten the fine window and say so on #3168.
- **Needs Ian:** deleting the Maincloud databases is his act.

### U5 Indexes, query, Genesis archive, viewer ([#3169](https://github.com/cybersicilian/exilecraft/issues/3169), K, 5 weeks)
Derived indexes (entity, kind, site, reverse reference, causal child, interval, kinship, tale lineage, position,
name); the Rust query interface with "as of", "believed by", "why" and three-valued answers; Genesis writes the
archive; `annal-view` reads sealed segments by range request and follows a live tail. **Done when:** a legends page
in 5 ms on a default world.

- [x] Started 2026-12-10, ahead of the cut-over because it needs nothing from it: `libs/annal/crates/annal-model` (tier 2) `index.rs`. Entity, kind, time and causal-child (reverse reference) indexes as one snapshot whose keys end in the event's sequence number, so "as of" is the same range with later numbers left out and an index built in batches is the very snapshot built at once. `why(log, seq)` follows causes back. `prolly::range` opens only the chunks a range can hold. One entity's 15 events out of 20,000 rows: 125 µs in memory.
- [x] The schema registry (`annal-model/src/schema.rs`): kinds with names and roles, `admit` for appends, `read` bringing any stored version to the current shape, culled rows read as culled.
- [x] Claims (`annal-model/src/claims.rs`, 2026-12-10): a claim is an event with a subject and, unless it is the record's own, a holder; ranks preferred, normal, deprecated; `believed` ("believed by" a holder or the record), `ask` with three answers (yes, no, unknown), all "as of" any point. A holder's claim never changes the record's answer. 200 seeded worlds match a plain replay at every point.
- [x] Pack-declared indexes (2026-12-10, `schema.rs` `Kind::indexed`, `index.rs` `extend_with`, `keyed`, `keyed_range`): a kind declares the keys its events are found by (a tag and bytes), stored in the same snapshot; exact and range lookups, as of any point. One mechanism covers name, kinship (child of), site, position (a box of cells is a key range) and tale lineage; a 3,000-row log matches a scan at three points.
- [x] The interval index (2026-12-10, `Kind::spanned`, `Index::spanning`): a span is entered at the lowest level where it touches at most two buckets of 2^level ticks; what overlaps a stretch of time is one key range a level. 300 seeded questions over 4,000 rows match a brute-force overlap scan.
- [x] The legends-page query (2026-12-10, `annal-model/src/legend.rs`, `Log::rows_at`): an entity's events with its roles, and the claims about it, as of any point; each segment the rows fall in is read once. Equal to a scan of every row.
- [x] The legends page inside 5 ms on the test log (2026-12-10): 2.2 ms, release build, from files, 60,003 rows in segments of 2,000, 36 events in 21 segments (was 5.8 ms). `segment::pick` steps over the rows not asked for without building them; no format change. `pick` reads only as far as the last row wanted, so it is for segments the audit vouches for; `open` stays the strict reader. Rerun: `cargo test --release -p annal-model -- --ignored --nocapture`.
- [x] The read-only view (2026-12-10, `Log::view`, `Log::follow`, `Followed`): a second reader on the folder the daemon writes. It writes nothing (a torn tail is read to its last whole row and left for the writer), refuses every write, and `follow` gives the rows since the last look, reading only segments it has not checked. A branch change, a shorter history or rewritten rows come back as `Changed`. This is the library half of `annal-view`; the T6 crate that serves it to a web page (range requests, a live tail over the wire) is not written.
- [x] `annal-view` (2026-12-13, `libs/annal/crates/annal-view`, tier 6): `annal-view FOLDER [ADDRESS]` serves a web page on a folder's record, loopback by default. It opens the folder as a view and keeps its indexes in memory, so it writes nothing there. `/status`, `/rows`, `/tail` (looks at the folder again; says when the history changed), `/legend` (as of any row), `/why`, and `/files` with `/file/NAME` whole or by `Range: bytes=`, for a reader that decodes sealed segments itself. Kinds and roles are named from `ARCHIVE-schema.txt` when the folder has one. Five tests: every answer equals a scan, the folder's bytes are the same after, ranges are exact, a name outside the folder is not found, and it answers over a socket. The page itself has not been opened in a browser.
- [x] **The check on a default world: PASSED, 2026-12-13** (`annal-history/tests/legend_page.rs`, `cargo test --release -p annal-history --test legend_page -- --ignored --nocapture`; db87af4c, arm64 macOS, load about 35). Seed 2027, ball of 3,189, 400 regions, Standard tier, packaged to a folder and read back from its files: 770,558 rows in 13 segments, 66,137 entities. Median page (2 events) 0.13 ms; ninety-ninth percentile (191 events) 1.41 ms (0.17 ms of it the index); busiest (3,515 events) 2.35 ms; slowest of 200 pages 3.31 ms. Four pages are compared with a scan and equal it; the 200 are timed only. The first run (x86_64 Linux, before marks) failed at 26.4 ms.
- [x] Row marks and reads of part of a file (2026-12-13, `annal-store/src/marks.rs`, `Dir::read_ranges`). A derived file `seg-….marks` beside each segment: every 64 rows, where each of the nine columns stands and the running time. A reader starts at the mark before the row it wants and reads only those stretches of the segment, nearby stretches joined into one read, by positioned reads on disk. The segment's bytes are unchanged (#3165 untouched). Marks name their segment's id and end in their own hash; missing, stale or damaged marks are ignored and the segment is read whole (tested), so marks can make a read slower but never wrong. Seal and compaction write them; `Log::mark` remakes missing ones for older folders; the audit counts them as used, so a sweep keeps them and an archive carries them; the fixture digest leaves them out. Draft law K16 in `laws/T1/LAWS.curve`. A view (read-only) never writes marks: on a folder without them it reads whole segments.
- [ ] The pack's own declarations for Exilecraft's kinds (`annal-exile` has no schema yet), and `annal-view`'s page opened in a browser: [#3472](https://github.com/cybersicilian/exilecraft/issues/3472).
- [x] Law receipts (2026-12-13): `libs/annal/laws/T1/receipt.json` kernel-verified (with draft K16), T2 and T3 checker-only (their laws are conformed by tests, not proven); `curve receipt verify receipt.json` in each folder.

### U6 Vertical slice on 30 regions ([#3170](https://github.com/cybersicilian/exilecraft/issues/3170), W, 6 weeks)
Cohorts with promotion and culling between levels of detail; claims and verification (a distortion is never a fact);
one faith, tales, one layered site, one work, end to end. **Done when:** a ruin's strata, its shrine, a wrong ballad
and a chronicle all trace to events.

- [x] **Check passed 2026-12-10** (`cargo test -p annal-slice`): seed 2027, 30 regions, 300 years, 4,805 rows; a ruin with 8 strata, a shrine in one, a ballad whose year is wrong and a chronicle of the site, each traced by `why` and `trace` to the settling, the faith's founding and the fire itself. Built and run.
- [x] Provenance (T2, `annal-model/src/provenance.rs`): a claim's first cause is its parent; `trace` follows parents to a fact or an authored anchor, marking each step witness, copy or distortion; `verify_record` refuses a record claim that rests on a distorted chain; a claim with no parent is refused as unsourced.
- [x] Proposals and the sorted merge (T3, `annal-sim/src/proposal.rs`): lanes per target, local causes resolved at commit, `run_lanes` on any number of threads; the log is the same for 1 to 50 threads.
- [x] The spread kernel (`annal-sim/src/spread.rs`) and levels of detail (`annal-sim/src/lod.rs`: promote, cull unless referenced, totals conserved).
- [x] Three standard packs, setting-free: `annal-std-demography` (settled, census, promoted, died, culled back), `annal-std-faith-tales` (founded, converted, told, work; distortion operators Shift and Swap; `record` goes through `verify_record`), `annal-std-artifacts` (site, laid, closed, made, destroyed, ruined; `dig` reports a site's strata as handles).
- [x] `annal-slice` composes them: a local phase per region on threads, then a spread phase for faith and tales; sealed each year. Every row is admitted by the schema before it is written.
- [x] Draft laws: T2 M1-M5 (`laws/T2/LAWS.curve`, new), T3 S4-S6.
- [x] Lazily generated relations (A11), alibi backstories and whole-cohort demotion (2026-12-13, [#3214](https://github.com/cybersicilian/exilecraft/issues/3214)). `annal-std-demography`: `relations` draws a figure's kin, friends and rivals from the seed when asked (nothing stored; the same every time and from both ends; two parents at most; `People::relate` records one as `demography.related` when something rests on it); `alibi` gives a late-promoted figure a past (`demography.backstory`: at home or away at a place the record holds for that year, never before their birth); `People::demote` folds a cohort's unreferenced figures into the count behind one `demography.demoted` digest row with the counts by calling (`annal_sim::lod::Pool::demote`). The slice gives singers and chroniclers a past, answers `World::relations`, and demotes cohorts in years older than `Config::fine_years` (off by default). The soak holds its bands with demotion on. Draft laws S5 (extended) and S7.

### U7 Planet plan, raster pages, deltas ([#3171](https://github.com/cybersicilian/exilecraft/issues/3171), W, 5 weeks)
The `geo` pack: region graph, plan raster, ore bodies, caves, terrain deltas, calendars as data; the Minecraft
adapter applies plan deltas at chunk generation and never deletes a player's block (T7 law). Reuse the globe work
([../../globe.md](../../globe.md)). **Done when:** the plan builds in 5 minutes; mines sit on real ore.

- [x] **Rust half of the check passed 2026-12-10** (`cargo test --release -p annal-std-geo -- --ignored --nocapture`): the overworld plan (ball of 3,189, cells of 16, 401 regions, 1,604 ore bodies, 332 pages, 1,231,788 cells on the disc) built in 0.57 s on 18 threads at load 77, against the 5-minute mark; every one of 1,604 mines sits on a raster cell of its own body, inside the body's reach. Built and run.
- [x] `annal-std-geo` (T4): `ball.rs` integer geometry (Q2.30 unit vectors, Taylor sine and cosine, integer square roots; the projection matches `GlobeMap.toSphere` to 5e-8), `noise.rs` value noise on the ball, `plan.rs` (regions as nearest centres of a jittered lattice near the sphere, ore bodies, caves, pages of 64 x 64 cells drawn on threads with exact pruning, the region graph, mines; pages written by hash with a manifest root, read back verified), `delta.rs` (a chunk's ore and cave edits as material handles; `apply` never touches a player's block, checked on 200 seeded chunks), `calendar.rs` (calendars as canonical values; the standard one turns its seasons where `annal_sim::schedule` does). Events `geo.planned` (the root) and `geo.calendar`.
- [ ] The Minecraft adapter (Java, Exile Wilderness): read the plan (through the daemon or the WebAssembly module), apply `chunk_delta` at chunk generation, place mines at `Plan::mines`. Needs a Gradle build and a game run, Ian's word: [#3194](https://github.com/cybersicilian/exilecraft/issues/3194). The region graph ignores the seam over the south pole (open water in the Boundary Seas).

### U8 Standard packs, three lanes ([#3173](https://github.com/cybersicilian/exilecraft/issues/3173), W, 10 weeks) — **check passed 2026-12-10**
Lane 1 demography and ecology; lane 2 culture and language (Exile Core's Peoples and the conlang seed feed
`exile-pack`, not the standard pack); lane 3 faith, tales and works. Each pack: schema, rules, generators,
renderers; emits only kinds its schema declares; passes its vectors natively and as WebAssembly. **Done when:** each
pack passes its vectors; a 3,000-year soak stays in band.

- [x] **Check passed 2026-12-10** (built and run). Each of the six packs passes its blessed vectors (`vectors.txt` in each crate; re-bless with `ANNAL_BLESS=1`), and `jvm/packs.sh` prints the same six digests from the WebAssembly module inside the JVM (Chicory) as natively. The soak (`cargo test -p annal-slice --test soak -- --nocapture`: 30 regions, 3,000 years, about 179,000 rows in 4 s) stays in band from year 300 on: living places 3 to 30, 10 to 2,500 people a living place, 1 to 30 cultures, mean fertility at least 100, pollution at most 1,000, tales at most 600, and every kind occurs.
- [x] Lane 1: `annal-std-ecology` (land shares of forest, field and waste; fertility and pollution; a year's harvest, clearing, abandoning, fallowing; land left empty recovers) and demography's migration (`demography.migrated`, proposed in the arrival lane) and epidemics (`demography.epidemic`).
- [x] Lane 2: `annal-std-culture` (six bounded traits that drift and meet; a culture splits when it has drifted far; naming from a grammar held as data, so no free text comes from the generator).
- [x] Lane 3: faith, tales and works were U6's; vectors added. Artifacts gained reoccupation of a ruin.
- [x] `annal-std-wasm`: the packs' vectors digests as a WebAssembly module (`annal_pack_digest`). The slice time unit is now the day (`YEAR_DAYS = 168`), since ticks overflowed u32 over millennia.
- [ ] Gaps carried on [#3196](https://github.com/cybersicilian/exilecraft/issues/3196): the soak drifts downward after year 1,500 (seed 2027: 28 living places at year 300, 13 at 2,000, 6 at 3,000), in band but not steady; lazily generated relations and alibi backstories, and demotion of cohorts past the fine window, still open from U6. Exile Core's Peoples and the conlang seed feeding `exile-pack` wait on Java (#3194's kind of work).

### U9 Economy, law, bodies; factory coupling; F3 ([#3174](https://github.com/cybersicilian/exilecraft/issues/3174), W + F, 6 weeks) — **check passed 2026-12-10 (Rust)**
Port `econ/` and `realm/` into `economy` and `kin-polity`; `manifold-annal` writes boundary flows as events
(goods to and from markets, energy and brownouts, worker-days and wages, pollution by cell, hand-overs), batched per
line per in-game day while attended, per season otherwise (decision 19); F3 steady-state by exact-rational LP
(decision 20: if 1,000 nodes can't be solved in 50 ms, next-event with a cap). **Done when:** factory goods are
priced in towns; a default causes a war in a soak.

- [x] **Check passed 2026-12-10** (built and run). *Factory goods are priced in towns:* `cargo test -p manifold-annal -- --nocapture`, seed 2,027, 30 regions, 150 years, tool works in five regions: 571 tools prices cite a factory supply whose source is the town's own line; tools cost 7 copper on average where the works stand against 119 elsewhere. *A default causes a war in a soak:* the 3,000-year soak (`cargo test -p annal-slice --test soak -- --nocapture`) has 82 loans (28 repaid, 48 defaulted), 40 wars, every one with a defaulted loan as its first cause, and 37 places conquered.
- [x] `annal-std-economy` (T4): Commons' curves in integers (`clamp((target/stock)^(3/5), 1/4, 4)` by an exact integer search; a need's share `price^(-1/7)` for Commons' 0.15, a want's `1/price` capped at 1.5); markets, `economy.supplied`, `economy.priced`; loans lent, repaid or defaulted. `annal-std-kin-polity` (T4): polities, war with a cause, conquest, peace, a polity falling. Both pass their vectors natively and in the JVM (`jvm/packs.sh`: 8 packs).
- [x] F3 (`manifold-core/src/steady.rs`): the steady state as a linear programme solved exactly in big rationals (Bland's rule). **Decision 20's measurement** (`cargo test --release -p manifold-core --test steady_budget -- --ignored --nocapture`, load ~70): chains of 10 stages 1.3 ms, 25 in 41 ms, 50 in 95 ms, 100 in 0.74 s, 400 in 21 s. A 1,000-node group cannot be solved in 50 ms, so per the decision long spans of big lines step by events (F2, `advance_by_events`); `manifold-annal` solves lines of up to 24 stages by F3 and steps the rest. 128-bit fractions were tried first and overflowed on 13 of 60 sample lines, hence `num-rational`.
- [x] `manifold-annal` (T5): a line's output to its sinks over a span (F3 or F2), handed to a world's markets through the slice's supply hook. The slice gains markets (grain from the harvest's surplus, tools), a supply hook, and a polity phase (taxes, relief, rebuilding, loans, wars).
- [ ] The game side of the coupling (the hand-over sending a line's sinks and its town, Market Hall Post routing) is Java with the U7 adapter: [#3194](https://github.com/cybersicilian/exilecraft/issues/3194). Porting the rest of `econ/` (caravans, links, price level) and `realm/` (courts, roads, tolls) into the packs is not needed for the check and is left to U10's campaigns, where it is used.

### U10 Lorelog, sifter, aggregates; campaigns ([#3175](https://github.com/cybersicilian/exilecraft/issues/3175), W, 7 weeks) — **check passed 2026-12-10 (Rust)**
Lorelog text; Winnow-style incremental sifting; standing aggregates by delta; `conflict` campaigns on the crossing
graph, intrigue, temperament presets. Quest conditions use the three-valued mode. **Done when:** incremental
patterns in 1 ms per slice; era metrics in band.

- [x] `annal-lorelog` (T2): rules and queries as text over `event`, `role`, `cause` and `believes`; recursion,
      negation by strata, kind names resolved by the schema; "as of" a sequence number; "why" as the rows an answer
      rests on; three-valued `ask` (unknown past the recorded horizon or for a holder with no view). Tests: answers
      independent of body order; an "as of" answer never reverses as the record grows; bad programs refused.
- [x] Standing aggregates (`annal_lorelog::standing`): counts by kind, era and entity kept by deltas; the soak checks
      they equal recomputation.
- [x] `annal-std-sifting` (T4): patterns as text (`STANDARD`: debt war, debt war won, betrayal, ruin and return,
      plague after war), matched incrementally; a finished partial match is spent, so each story is told once.
      Temperament presets (martial, elegiac, intrigue). Vectors native and in the JVM.
- [x] `annal-std-conflict` (T4): an army musters for a war, marches along the region graph toward the enemy's
      nearest place, fights its garrison, tires and runs out of supply away from home. The slice's coin-flip conquest
      is gone: every conquest is won in a battle and cites it. Secession (`Realm::secede`, `polity.seceded`) and
      border wars (`FOR_BORDER`) keep politics alive after the first centuries.
- [x] The check, in the 3,000-year soak: sifting 8-17 µs a year on average (worst year about 5 ms under machine
      load); every century from 300 has 3 to 22 wars; 345 wars, 536 battles, 337 conquests all won in battle;
      Lorelog over the whole record finds the same 84 debt wars the counts find.
- [x] Intrigue as a mechanic (2026-12-13, #3208): `annal-std-kin-polity::court`. Each polity has a ruler, crowned by
      an event; rulers die and heirs follow; a ruler who loses a place in war or defaults on a loan is plotted against
      for it (the plot cites that event), a long reign may draw a plot from ambition; a plot ripens, may be found out,
      and strikes: the plotter is crowned (the crowning cites the strike) or caught. Kinds 2106-2110
      (`polity.crowned`, `plotted`, `exposed`, `struck`, `ruler_died`). The slice runs a court a polity; patterns
      `coup`, `fall_after_defeat` and `foiled_plot` join `STANDARD` and the intrigue preset. Soak (seed 3000): 240
      coups out of 496 plots, 37 over a defeat and 62 over a debt, every one traced; the sifter and Lorelog find the
      same 240.
- [x] The Lorelog laws as drafts (2026-12-13, #3208): M6-M9 in `laws/T2/LAWS.curve`, with two new tests (every body
      order and rule order; every "as of" point on every longer record). Writing M7 found a hole and closed it: past
      the recorded horizon a question resting on a negation or a belief answered yes or no and could reverse; it is
      now unknown there.
- [ ] Quest conditions on Lorelog in Java (a quest condition as a Lorelog query text, Unknown shown as "not yet
      known"): needs the daemon's socket in the game (U2) and a Gradle build:
      [#3208](https://github.com/cybersicilian/exilecraft/issues/3208).

### U11 Full generation, compaction, archive ([#3176](https://github.com/cybersicilian/exilecraft/issues/3176), W, 4 weeks) — **check passed 2026-12-10 (Rust)**
Generation tiers (Standard default, Full by choice, Archive on dedicated servers; decision 25), compaction, archive
packaging, soak. **Done when:** a full world within 300 MB and 1.5 GB peak; the bundled decoder reads it.

- [x] `annal-archive` (T2): `digest_eras` (an `archive.era` row a century counting the bulk rows before they are
      culled), `compact_all` (runs of segments merged into cold segments of up to 65,536 rows, culling what a policy
      picks; rows a later row cites stay whole), `package` (the log's files, the schema as text, `WAIST.md`, the Python
      decoder and optionally the wasm decoder, and a fixity list) and `verify`.
- [x] Tiers in `annal-history::tier`: Standard 500 years, bulk detail (prices, supplies, census) older than the last
      century culled after its era digest; Full and Archive 1,000 years whole. `--example generate SEED TIER OUT`.
- [x] The check: the overworld (seed 2027, 401 regions), Full tier, 1,000 years: 1,515,955 rows, 334 segments
      compacted to 25, **53 MB on disk, 413 MB peak resident** (`/usr/bin/time -l`), fixity verified, and
      `tools/annal_decode.py` reads all 1,515,955 rows. 34 s of CPU, 769 s wall at load about 60.
- Gotcha: most census rows are cited by later rows, so Standard's cull is small (on the test world 1,896 culled,
  9,486 kept for a reference). A bigger saving needs the demotion of #3196.

### U12 Deeds to fame; import/export; tabletop ([#3177](https://github.com/cybersicilian/exilecraft/issues/3177), W, 5 weeks) — **check passed 2026-12-10 (Rust)**
Player deeds become tales and fame; vault import and export; `annal-gm` (advance a season, record a session's events
as deeds, ask what a village believes, export linked notes); public release. **Done when:** a demonstration
campaign runs with no Exilecraft content.

- [x] `annal-std-deeds` (T4): `Deed`, an `Outbox` that takes each id once, `deeds.done` rows, fame as the places
      that have heard of an actor's deeds. Vectors native and in the JVM.
- [x] The slice's deeds phase (`World::take_deed`, `fame`, `beliefs`): a deed is recorded in its place's lane and,
      where people live, witnessed and told as a tale that spreads like the rest. Tales now carry what they tell
      (`Heard.property`), so a deed's tale is not mistaken for a burning.
- [x] `annal-gm` (T7): `new`, `advance`, `deed`, `ask`, `fame`, `export` (a vault of linked notes: index, places,
      actors, deeds) and `import` (a vault's campaign plus `- deed ACTOR PLACE ACT` lines in `Session*.md`). The
      campaign file holds only the seed, size, year and deeds: the world is rebuilt by replay.
- [x] The check (`crates/annal-gm/tests/campaign.rs`): three sessions on a generic 24-place world, no Exilecraft
      content: the party's fame grows from 1 place to 11, a repeated deed id is taken once, the world is the same on
      one thread or four, and the vault exports, takes a new session's deed on import and plays on.
- [ ] Public release is Ian's call (licences, a repository of its own); not done.

## Seams with other work

- **Town-systems plan** ([../town-systems/README.md](../town-systems/README.md)): its sim lane
  ([lanes/sim.md](../town-systems/lanes/sim.md)) and W4 workstream target SpacetimeDB. New SpacetimeDB features stop;
  game-side work there keeps going against the rules crate, which moves into Annal. When U2 lands, update that lane's
  brief to point at the daemon. Settlement, economy and realm rules written meanwhile go in `libs/exile-sim/rules`
  so U9 ports them once.
- **Town growth** ([../../town-growth.md](../../town-growth.md)): away growth's rules are `annal-std-building`
  (kinds 2600-2604). Exile Command's `AwayGrowth` runs the same rules on its own books until U2; #3353 hands them to
  the daemon. The pack is in `annal-std-wasm` (pack 12, 2026-12-13).
- **Exile AI** ([../../exile-ai.md](../../exile-ai.md)): generated text must pass Tier 2 verification before it is
  shown; the writer reads handles, never writes facts.
- **Manifold** lives both in `mods/manifold` and `~/Documents/Projects/manifold`; check which is canonical before U3
  (*unverified*).
- **Satiscraftory** (GPLv3) binds to `manifold-core` as data read at run time; none of its code enters MIT crates.

## Open questions for Ian

1. ~~Cargo builds~~: answered 2026-12-10, yes for `libs/annal/` (Rules 2).
2. Accepting laws: each tier's `LAWS.curve` stays draft until he accepts it; how does he want them presented?
3. The SpacetimeDB dual-run (U2) and the deletion of his Maincloud databases (U4) need his word when they come.
4. In-JVM speed (U0's stop rule): measure on a quiet machine. If it stays over 10x slower than native, does the in-process engine stay as the always-present fallback (decision 11), slow as it is, or does the sidecar become required?

## Triage

- Agents [#3444](https://github.com/cybersicilian/exilecraft/issues/3444) (M) · Restore a saved realm branch and apply seasonal losses exactly once. The local game adapter can run independently of hosted migration.
- Agents: [#3165](https://github.com/cybersicilian/exilecraft/issues/3165) U1, the rest: the wasm decoder and upcasters ([#3184](https://github.com/cybersicilian/exilecraft/issues/3184)), then the waist freeze (Ian reads `libs/annal/WAIST.md` first: it is permanent). Small-medium.
- Agents: [#3167](https://github.com/cybersicilian/exilecraft/issues/3167) U3, the rest in Rust: the Create belt adapter, fluid and power records ([#3187](https://github.com/cybersicilian/exilecraft/issues/3187), small-medium; the belt itself landed), next-event stepping for bottlenecked lines ([#3186](https://github.com/cybersicilian/exilecraft/issues/3186), small-medium).
- Agents: [#3166](https://github.com/cybersicilian/exilecraft/issues/3166) U2, next in the daemon ([#3189](https://github.com/cybersicilian/exilecraft/issues/3189)): loopback TCP, sidecar start and stop, identity. Small-medium each. The rules (`libs/exile-sim/rules`) and the dual-run need Ian's word (cargo outside `libs/annal`, Maincloud).
- Human (Ian): a Gradle build and a game run so Java Manifold can be held to the shared vectors ([#3185](https://github.com/cybersicilian/exilecraft/issues/3185)).
- Human (Ian): Open questions 2 (how to present laws) and 4 (the in-JVM fallback, once measured).
- Agents: [#3169](https://github.com/cybersicilian/exilecraft/issues/3169) U5, the 5 ms page on a default world: row marks and part-file reads (medium), once Ian says where the marks live (in the segment, a derived file beside it, or memory only).
- Blocked: U4's cut-over on U2's dual-run (Ian); U5 onward on U4, by the plan's order. [#3208](https://github.com/cybersicilian/exilecraft/issues/3208)'s last item (quest conditions as Lorelog text in Java) and [#3353](https://github.com/cybersicilian/exilecraft/issues/3353) steps 2-5 (the town lane in the daemon) wait on U2's socket in the game.

## Progress log

Newest first. One line per landed piece: date, issue, what landed, whether it was built.

- 2026-12-13: #3169. `annal-view` (the T6 viewer: page, rows, live tail, legends, causes, files by range) and the default-world legends-page check, which **failed**: p99 26.4 ms against 5 ms on 770,558 rows in 13 segments (numbers under U5). Built and run on Linux: whole-workspace `cargo test` 174 passed, 0 failed, 5 ignored; `deps_check.py`: 29 crates, 0 findings. The page was not opened in a browser.
- 2026-12-13: #3208, #3214, #3353 step 1. Courts and plots (`annal-std-kin-polity::court`, wired into the slice, three sifting patterns); Lorelog draft laws M6-M9 and the fix that makes a past-the-horizon answer on a negation or belief unknown; lazy relations, alibis and whole-cohort demotion (`annal-std-demography`, `annal-sim::lod`, `Config::fine_years`); `annal-std-building` joins `annal-std-wasm` as pack 12 (`jvm/Packs.java` too). Built and run on Linux: whole-workspace `cargo test` 168 passed, 0 failed, 4 ignored; `deps_check.py`: 28 crates, 0 findings. Not run: the wasm build and `jvm/packs.sh` (no JVM jars or wasm target on that machine), so the 12 digests are native only.

- 2026-12-12 · #3168 Local game adapter built and tested. Rust release restart passed, Java 17/17 including seeds 27, 11, 2027. Seed 27 Wayworks Flight, 8 GiB, disposable Core/Commons overlays on the 74c9dcf1 pack, adapter SHA-256 `18456cfbc461cb0f183489ff2294979c7e4350a2181ef9aabc9be0a92786d589`. Generated 124 lands, 1,200 seasons, 845 realm lines, 575 sites. Reload preserved all 1,339 dated Chronicle lines, including 845 realm lines, and all 575 site accounts. Saved economy checkpoint 81 reopened with the same balances and advanced to 87. Audit passed on 88 rows across three segments. No hosted dual-run, wall-clock catch-up or Gradle build.

- 2026-12-10: #3184: the kernel's retention, limits and upcasters were in; added a 3,000-year soak archive test (`annal-history/tests/soak_archive.rs`: 291k rows compacted 61 to 5 segments, audit clean, fold over kept rows unchanged, fixity holds), the `annal-audit <folder>` command (fixity, chain, references, limits; fails on a changed byte), and archives from `--example generate` now carry `ARCHIVE-decode.wasm` when it is built. Draft laws K12, K13 and K15 cite them (drafts, for Ian).
- 2026-12-10: #3187: manifold-core gains links (fluid segments and power networks levelling by capacity, with a throughput cap) and the adapter record a game fills in by its own names (`Record::line`, `Record::read`); conservation tests for each, twenty link vectors (`vectors/links.txt`). Belts were already in. `libs/exile-sim/rules/src/factory*.rs` can now be retired.
- 2026-12-10: #3196: the soak's slow decline was singers and chroniclers never leaving the population (births are drawn on the count, not the figures). They now die after `FIGURE_YEARS` (30). Soak bands tightened (18 to 30 living, at least 150 people a place, the last five centuries at least four fifths of centuries 3 to 7) and pass on seeds 3000, 7 and 99. #3186 tried and not landed (see the issue).
- 2026-12-10: U11 (#3176) and U12 (#3177) in Rust: `annal-archive`, generation tiers, `annal-std-deeds`, the deeds phase, `annal-gm`. Full overworld 1,000 years: 53 MB, 413 MB peak, decoder reads it. Demonstration campaign passes. Whole-workspace `cargo test`, `deps_check.py`, `jvm/packs.sh` (11 packs).
- 2026-12-10: U10 (#3175) in Rust: `annal-lorelog`, `annal-std-sifting`, `annal-std-conflict`; campaigns, secession and border wars in the slice. Whole-workspace `cargo test`: all passed; `jvm/packs.sh`: 10 packs; `deps_check.py`: 23 crates, 0 findings. Soak: sifting 8-17 µs a year; wars in every century. Leftovers #3208.
- 2026-12-10: U9 (#3174) in Rust: economy and kin-polity packs, F3 by exact rationals, `manifold-annal`, markets and the polity phase in the slice. Whole-workspace `cargo test`: all passed; `jvm/packs.sh`: 8 packs; `deps_check.py`: 20 crates, 0 findings. Decision 20 measured: F3 misses 50 ms past about 25 stages.
- 2026-12-10: #3197's Annal half: `annal-history` (seats, fates and roads from the pre-history over the plan's graph; `annal-seats 1` text). The slice runs on any graph (`World::on`); tales now travel at most four places (`TALE_HOPS`) and each tale keeps the places that heard it. Overworld, seed 2027, 1,000 years: 401 regions, 1,422,260 rows, 352 living, 49 ruins, 919 roads; 29 s of CPU (477 s wall at load 70). `cargo test -p annal-slice -p annal-history` passed.
- 2026-12-10: U8 (#3173): ecology, culture, migration and epidemics, pack vectors, `annal-std-wasm`, the 3,000-year soak. Whole-workspace `cargo test`: all passed (slice 4, soak 1 in 16 s debug); `jvm/packs.sh`: 6 packs, same digests in the JVM as natively. `deps_check.py`: 16 crates, 0 findings. Soak drift filed as #3196.
- 2026-12-10: U7's Rust half (#3171): `annal-std-geo`. `cargo test -p annal-std-geo`: 7 passed; the release timing run: 0.57 s for the overworld plan. The Java adapter is not written.

- 2026-12-10: U6 (#3170) landed: provenance, proposals and merge, the spread kernel, levels of detail, three standard packs and the 30-region slice. `cargo test` on the six touched crates: model 14 passed (1 ignored), sim 10, demography 1, faith-tales 2, artifacts 1, slice 4. `deps_check.py`: 12 crates, 0 findings.

- 2026-12-10: the read-only view and follow landed in `annal-store`. Whole-workspace `cargo test`: 86 passed, 1 ignored (store 31).
- 2026-12-10: after the segment reader changed, the wasm module was rebuilt and the JVM checks re-run: `jvm/decode.sh` (3 segments, same text from module and native) and the pinned digest `bc36b207…14ee34` both hold.
- 2026-12-10: `segment::pick` landed; the legend from disk fell from 5.8 ms to 2.2 ms. Whole-workspace `cargo test`: 84 passed, 1 ignored.
- 2026-12-10: the legend query and `Log::rows_at` landed. Whole-workspace `cargo test`: 83 passed, 1 ignored (the release timing run). Legend from disk 5.8 ms against the 5 ms mark.
- 2026-12-10: the interval index landed. `cargo test -p annal-model`: 11 passed (the other crates unchanged since the 80-test run).
- 2026-12-10: pack-declared index keys landed in `annal-model`. Whole-workspace `cargo test`: 80 passed (model 10).
- 2026-12-10: claims landed in `annal-model` (ranks, believed by, three-valued answers). Whole-workspace `cargo test`: 79 passed (det 9, model 9, proto 4, sim 5, store 27, annald 4, manifold-core 21; commit b85be784's message says 76, a miscount).
- 2026-12-10: the tier-2 schema and upcasters landed (`annal-model/src/schema.rs`). `cargo test -p annal-model`: 5 passed.
- 2026-12-10: the daemon's identity landed (world key, owner's token, `hello`). `cargo test -p annald`: 4 passed; `jvm/client.sh` passed with the handshake.
- 2026-12-10: the bundled WebAssembly decoder landed (`jvm/decode.sh`: 3 segments of 512 rows, same text from the module in the JVM and from native). The wasm was rebuilt and the in-JVM fixture digest re-checked at this commit.
- 2026-12-10: declared limits for every kernel buffer (`annal-store/src/limits.rs`, `WAIST.md` § Limits): a write past one is refused with `StoreError::Limit` and changes nothing.
- 2026-12-10: one daemon per world: `annald` holds an operating-system lock on `<folder>.lock` for its life and refuses a socket another daemon answers on (`crates/annald/src/guard.rs`). Tried with two real daemons; `cargo test -p annald`: 2 passed; `jvm/client.sh` passed.
- 2026-12-10: belts landed in `manifold-core` (`belt.rs`, `vectors/belts.txt`). Whole-workspace `cargo test`: 65 passed (det 9, model 2, proto 4, sim 5, store 23, annald 1, manifold-core 21).
- 2026-12-10: `annal-model` landed with the first derived indexes and queries (U5 begun). `cargo test -p annal-store -p annal-model`: 23 and 2 passed.
- 2026-12-10: `annal-sim` landed with the clock and the schedule function (U4's first box). `cargo test -p annal-sim -p manifold-core`: 5 and 9 passed.
- 2026-12-10: snapshot `apply` in time proportional to the change (#3183 closed) and ranged reads by segment landed. `cargo test -p annal-store -p annald`: 22 and 1 passed; `jvm/client.sh` passed again.
- 2026-12-10: the plain-Java client landed and passed against the running daemon (`jvm/client.sh`).
- 2026-12-10: batched appends landed (store 19 tests, daemon 1 test pass).
- 2026-12-10: `annald` landed: the kernel over a Unix socket with a client; end-to-end test passes (1 test, 27 s: one disk sync per append).
- 2026-12-10: U0's speed measured back to back at load ~20: about 4x-5x, stop rule not tripped. `annal-proto` landed (4 tests pass).
- 2026-12-10: U1 retention landed: compaction with culling, audit, sweep, draft laws K9-K14. `cargo test -p annal-store`: 18 passed. The in-JVM digest was not re-run for this commit (the fixture's bytes are unchanged: its pinned digest still passes natively).
- 2026-12-10: U3's Rust half landed: `manifold-core` with the fixed-point step, next-event stepping, the hand-over and fifty shared vectors. `cargo test`: 32 passed across the workspace. Built and run.
- 2026-12-10: U1 slice landed: manifest v1 with branches and snapshots, prolly-tree snapshots, re-roll, crash fuzzing (13,000 seeded crashes), `WAIST.md`, the Python reader. `cargo test`: 24 passed. Built and run.
- 2026-12-10: U0 landed (`0e7b62f5`, `60b2162c`): `libs/annal/` with `annal-det`, `annal-store`, `annal-wasm`, T1 draft laws. Native and in-JVM bytes equal. In-JVM speed not settled (loaded machine).
- 2026-12-10: Ian allowed `cargo test` on `libs/annal/` without asking.
- 2026-12-10: plan written (this file); paper filed (`e60c506c`), "Keep the switch" recorded (`9de7a903`). Nothing built.

## Hand-off policy (copied whole so it survives)

Any repository you work in must stay in a state where another agent (Claude, Codex, Gemini, Antigravity, or a human)
can pick up the work cold, with no access to this conversation. Two things make that true, and you maintain both:

1. **`HANDOFF.md` at the repository root.** The single entry point for whoever comes next. It holds: what the
   project is and where its pieces live (code, data, services, deploy targets); the current state, under a dated
   stamp; how to set up, run, test and deploy; the open work, each item linked to its GitHub issue; a **triage** list
   ranking what to pick up next (lanes for agents, a human, and blocked; one issue per line with its size and what
   done looks like); known issues and gotchas; recent decisions and why; and this handoff policy itself, in full, so
   the instruction survives the handoff.
2. **GitHub issues for every open piece of work.** Anything unfinished, deferred, newly discovered, or decided
   against for now gets an issue with enough context to act on without this conversation: what, why, where in the
   code, and what done looks like. Close issues when the work lands and reference them from the commit or PR. The
   open-work list in `HANDOFF.md` points at issues; it never carries work that has no issue.

**When to update:** at the end of any session or turn that changed code, state, configuration, or plans, before the
final commit or push. Refresh the current-state stamp, add or close issues, and record decisions made.

**Fork and merge:** when you start, after `orient`, call the eng-journal MCP tool `fork_handoff` with the working
directory, what you set out to do and, when you take a triage item, `claim=#N`. When you finish, rewrite Current state
to what is true now, then call `merge_handoff` with the fork's id, a summary, next steps, decisions and the issues you
opened and closed. If the fork left nothing to hand on, call `discard_handoff`. Without those tools:
`uv run --project ~/Documents/Projects/composite ej handoff check|init|fork|merge|discard` from the repository.

**Triage:** take the top unclaimed item in the agents' lane unless you were given a task, and claim it. When you
finish, re-rank: drop what you closed, add what you found, move items between lanes when that changed.

**For this plan in particular:** keep § Work packages' boxes, § Triage and § Progress log true; a decision Ian makes
goes into § Ian's calls and `docs/progression/DESIGN-CALLS.md` § "Annal replaces SpacetimeDB".
