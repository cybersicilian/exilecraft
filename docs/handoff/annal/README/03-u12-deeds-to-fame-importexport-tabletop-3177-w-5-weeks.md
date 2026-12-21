[← Annal: the master plan and hand-off (index)](../README.md)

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

- **Town-systems plan** ([../town-systems/README.md](../../town-systems/README.md)): its sim lane
  ([lanes/sim.md](../../town-systems/lanes/sim.md)) and W4 workstream target SpacetimeDB. New SpacetimeDB features stop;
  game-side work there keeps going against the rules crate, which moves into Annal. When U2 lands, update that lane's
  brief to point at the daemon. Settlement, economy and realm rules written meanwhile go in `libs/exile-sim/rules`
  so U9 ports them once.
- **Town growth** ([../../town-growth.md](../../../town-growth.md)): away growth's rules are `annal-std-building`
  (kinds 2600-2604). Exile Command's `AwayGrowth` runs the same rules on its own books until U2; #3353 hands them to
  the daemon. The pack is in `annal-std-wasm` (pack 12, 2026-12-13).
- **Exile AI** ([../../exile-ai.md](../../../exile-ai.md)): generated text must pass Tier 2 verification before it is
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
- Agents: [#3167](https://github.com/cybersicilian/exilecraft/issues/3167) U3: complete the game-specific Create mapping and factory integration, plus next-event stepping and the bottleneck benchmark ([#3186](https://github.com/cybersicilian/exilecraft/issues/3186)). Fluid and power records and a generic adapter landed under closed #3187; Java parity and recorded lines remain at [#3185](https://github.com/cybersicilian/exilecraft/issues/3185).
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
