[← Annal: the master plan and hand-off (index)](../README.md)

## Pick it up cold (six steps)

1. Read [AGENTS.md](../../../../AGENTS.md) (machine rules: one game, a build queue, the monolith) and § Rules below.
2. Read [../../annal.md](../../../annal.md) whole, then paper §§ 3-6 for the tier you will touch.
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
   `LAWS.curve`: propose laws in it as drafts, never mark one accepted (he accepted K1 to K8 on 2026-12-13). Run `curve guide` first; run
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

The paper's 26 decisions ([annal.md § Decision register](../../../annal.md#decision-register)) are taken; Ian can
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
| `libs/annal/` (since 2026-12-10) | The engine's workspace: `annal-det`, `annal-store`, `annal-wasm`; `laws/T1`; `WAIST.md`; `tools/`; `jvm/` | Grows a crate per row of § Where Annal lives; see its [README](../../../../libs/annal/README.md) for how to run it |

Docs this replaces or touches: [../../spacetime.md](../../../spacetime.md) (marked replaced),
[../../spacetime-factory-1757.md](../../../spacetime-factory-1757.md), [../../simulation-engine.md](../../../simulation-engine.md),
[../../lore-generation.md](../../../lore-generation.md), [../../economy.md](../../../economy.md),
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
- [x] Draft laws K1-K8 in `laws/T1/LAWS.curve`; K2 (state is the fold) proven (`curve PROOF.curve`: ALL PROOFS CHECK). **Ian accepted K1 to K8 on 2026-12-13** (marked at the head of `LAWS.curve`; `laws/T1/receipt.json` pins the file's hash, so run `curve PROOF.curve` in `laws/T1` on a machine with Curve to renew it).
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
- **Recheck 2026-12-20**, build `c1f2383e773c37167486e4b6509558bb188e87f4`: `cargo test -p annal-store -- --nocapture` **passed** (34 tests). The 10,000 single-branch cases use stream seed `0xC4A5`, case seeds 0–9999; 3,000 branch cases use `0xB4A2C4`, case seeds 0–2999; 3,000 batch cases use `0xBA7C4`, case seeds 0–2999. The seed-77, 3,000-row in-memory re-roll restored the exact root; branch and checkout took 1.159 ms, excluding the subsequent fold and root verification. **World-size end-to-end timing: not run.**
- The T1 receipt had an outdated `LAWS.curve` digest; `curve PROOF.curve --verdict --receipt receipt.json` renewed it and `curve receipt verify receipt.json` **passed** (no seed; same build). It verifies the `fold_snoc` proof, not acceptance or independent proofs of every tagged law. K9–K16 remain drafts awaiting Ian; the waist is not frozen, so U1 does not ship yet.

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
- [x] Fluid and power links and a game-supplied adapter record landed in `link.rs` and `adapter.rs` ([#3187](https://github.com/cybersicilian/exilecraft/issues/3187), closed). The game-specific Create mapping and retirement of the old factory rules remain part of the U3 integration; do not retire the old rules before their callers move.
- [x] F1 measured (`Line::advance`) and F2 next-event (`Line::advance_by_events`), which lands on exactly F1's state: tested on 600 seeded lines and a blocked chain run for a game year. Conservation: a good that is only moved keeps its total through any step.
- [ ] F2 still needs exact acceleration for part-speed bottlenecks and a sub-second year benchmark: [#3186](https://github.com/cybersicilian/exilecraft/issues/3186). The corrected mixed-sample accounting reports 261,891 of 449,618 steps skipped (2026-12-20); this does not establish the bottleneck benchmark.
- [x] The hand-over (`handover.rs`): numbered offers, repeated until answered; old ones ignored; the giver stops before it offers and keeps the load until answered. 5,000 seeded runs over a channel that drops, repeats, delays and reorders: never two owners, nothing lost (110,992 hand-overs).
- [ ] Re-point `LineHandOff` and `ManifoldKeeper` at the daemon instead of SpacetimeDB (after U2); [../../spacetime-factory-1757.md](../../../spacetime-factory-1757.md) holds the requirements that carry over.
- [x] Shared vectors: fifty seeded lines before and after a run, as plain text (`vectors/lines.txt`, form at the top of `src/vectors.rs`); the Rust core reproduces them both ways.
- [ ] Java Manifold reproduces them, and fifty lines recorded from a real game join them (needs a Gradle build and a game: Ian's word): [#3185](https://github.com/cybersicilian/exilecraft/issues/3185).
- **Done when:** fifty recorded lines give the same stores in Java and Rust. **Not yet**: the Rust side holds its fifty; Java has not been run against them.

