[← Annal: the master plan and hand-off (index)](../README.md)

### U4 Cut-over; delete SpacetimeDB ([#3168](https://github.com/cybersicilian/exilecraft/issues/3168), H, 2 weeks)
- [x] The schedule function (`libs/annal/crates/annal-sim`, tier 3: `clock.rs`, `schedule.rs`): `due(attended, from, to)` gives the slices in order. For seven real days after the last attendance: the economy every in-game hour and a season every 42 in-game days, fine; after: seasons only, coarse (Ian: "Keep the switch"). Cutting the stretch anywhere gives the same slices. Draft laws S1-S3 in `laws/T3/LAWS.curve`.
- [x] [Local adapter](../../../../libs/annal/crates/annal-exile/README.md) for disposable worlds. The launcher selects a private per-save process with `-Dexile.annal=/absolute/path/to/annal-exile`. It runs the existing pure realm and economy rules, saves season pages and ledgers to the Annal log and commits the market sequence alongside the town balances. The game calendar owns time in this mode. Compatibility pipes and JSON are temporary until [#3189](https://github.com/cybersicilian/exilecraft/issues/3189).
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
([../../globe.md](../../../globe.md)). **Done when:** the plan builds in 5 minutes; mines sit on real ore.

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

