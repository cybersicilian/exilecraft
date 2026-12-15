# Annal

A layered worldbuilding engine: a deterministic world record, a simulation runtime, setting-free packs, a factory
module and a host with no hosted database. Exilecraft is one content pack on top. The plan and hand-off are
[docs/handoff/annal/README.md](../../docs/handoff/annal/README.md); the design is [docs/annal.md](../../docs/annal.md).

A crate imports only tiers at or below its own. `python3 tools/deps_check.py` checks it from each crate's
`[package.metadata.annal]` (`tier`, and `may`: the workspace crates it may name).

| Crate | Tier | Holds |
| --- | --- | --- |
| `annal-det` | T1 | Q32.32 fixed point, exact share splitting, counter-based randomness, a sorted merge, the canonical encoding, BLAKE3 |
| `annal-store` | T1 | The event row, sealed columnar segments on a hash chain, the write-ahead tail, the log, a seeded fixture |
| `annal-wasm` | T1 | The fixture and the bundled decoder (`annal_decode`: a sealed segment as text) as a WebAssembly module; `jvm/decode.sh` checks the decoder against native (empty on other targets) |
| `annal-model` | T2 | Derived indexes, the schema and upcasters, claims with ranks and three-valued answers, provenance (witness, copy, distortion), the legends query |
| `annal-sim` | T3 | Clock and schedule; proposals with a sorted merge independent of threads; the spread kernel; levels of detail for people |
| `annal-std-geo` | T4 | The planet plan on a ball in integers: regions, raster pages, ore bodies, caves, the region graph, mines; terrain deltas that keep players' blocks; calendars as data (`cargo test --release -p annal-std-geo -- --ignored --nocapture` times the overworld) |
| `annal-std-demography` | T4 | Cohorts and figures: settling, census, promotion, death, culling back; relations drawn from the seed when asked, alibis for late-promoted figures, whole-cohort demotion behind a digest row |
| `annal-std-faith-tales` | T4 | Faiths and conversions, tales as claims retold with distortion operators, works (ballads, chronicles) |
| `annal-std-artifacts` | T4 | Sites, strata, artifacts, destruction and ruin; `dig` reports |
| `annal-std-ecology` | T4 | Land shares, fertility and pollution; a year's harvest, clearing, abandoning and fallowing |
| `annal-std-culture` | T4 | Cultures as bounded traits that drift, meet and split; names from a grammar held as data |
| `annal-history` | T4 | A planet plan's pre-history: each region's seat and fate (living, ruin, never settled) and roads between living seats, as `annal-seats 1` text (`cargo run --release -p annal-history --example seats -- SEED [YEARS]`) |
| `annal-std-economy` | T4 | Markets priced by stock against want (Commons' curves in integers), supplies from outside, loans repaid or defaulted |
| `annal-std-kin-polity` | T4 | Polities: places and treasury, war for a cause, conquest, peace; courts (`court.rs`): rulers, heirs, and plots that change who rules |
| `annal-lorelog` | T2 | Lorelog: a Datalog over the record with as-of, why and three-valued answers; standing aggregates by deltas |
| `annal-archive` | T2 | Era digests, compaction into cold segments, and archives with fixity, schema, encoding and decoders |
| `annal-std-deeds` | T4 | Deeds taken once through an outbox, recorded with actor and place; fame |
| `annal-std-building` | T4 | A place's works laid step by step from its stores, planned by want, stalled by shortage, caught up exactly (town growth away, #3353) |
| `annal-view` | T6 | The viewer: `annal-view FOLDER [ADDRESS]` serves a read-only web page on a record (rows, live tail, legends pages, causes, the folder's files by range request) and writes nothing there |
| `annal-gm` | T7 | The tabletop adapter: advance, deeds, beliefs, fame, vault export and import |
| `annal-std-conflict` | T4 | Campaigns: muster, march along the region graph, battle, supply and exhaustion |
| `annal-std-sifting` | T4 | Story sifting: patterns matched incrementally as rows arrive; temperament presets |
| `manifold-annal` | T5 | The factory coupling: a line's output over a span (F3 steady state or F2 events) as supplies to a world's markets |
| `annal-std-wasm` | T4 | The packs' vectors digests as a WebAssembly module; `jvm/packs.sh` checks them inside the JVM |
| `annal-slice` | T4 | The world slice: every pack over 30 regions; `tests/slice.rs` runs 300 years, `tests/soak.rs` 3,000 (`cargo test -p annal-slice -- --nocapture`) |

`laws/T<n>/` holds each tier's Curve model, `LAWS.curve` (Ian's; agents add drafts only) and `PROOF.curve`.

## Run

```sh
cargo test                                   # every crate's tests
(cd laws/T1 && curve PROOF.curve)            # ALL PROOFS CHECK
python3 tools/deps_check.py                  # the layering rule
cargo run --release -p annal-store --example bench        # native: fixture digest, append and merge times
```

The in-JVM half of U0's check (the same fixture as WebAssembly inside the JVM, through Chicory):

```sh
PATH="$HOME/.rustup/toolchains/stable-aarch64-apple-darwin/bin:$PATH" \
  cargo build --release --target wasm32-unknown-unknown -p annal-wasm
jvm/run.sh compiled        # or: interp; add `2026 10000 512 digest-only` for the digest alone
```

Homebrew's `cargo` comes first on this machine's PATH and has no WebAssembly target; rustup's toolchain has it, so
the WebAssembly build puts rustup's `bin` first. `jvm/run.sh` fetches pinned Chicory and ASM jars from Maven Central
into `jvm/lib/` (not committed) on first use.

The two digests must be equal: the same seed writes the same bytes on every build. For seed 2026, 10,000 events,
sealing every 512: `bc36b20763403019f4d56e466178a134e975772d9894731c3c46371a2914ee34` (2026-12-10; it changes only
if the waist's byte format or the fixture changes, which before the U1 freeze is allowed and after it is not).

Run one `cargo` at a time on the machine, once per task at the end (Ian, 2026-12-10).

## The factory core

`crates/manifold-core` is tier 5's game-free half: production lines as stores and stages, stepped in fixed point
(`Line::advance`, and `Line::advance_by_events`, which reaches the same state in fewer steps), and the hand-over
that keeps one owner per line (`handover.rs`). A line may have belts (`belt.rs`): stacks in transit between two
stores, a gap apart, on a drive that may draw power and may drop its cargo in the dark; a line with belts runs by
measured steps only. `vectors/lines.txt` holds fifty lines before and after a run, and `vectors/belts.txt` twenty
with belts, for any other implementation to reproduce; after a deliberate change of rules, rewrite them with
`ANNAL_BLESS=1 cargo test -p manifold-core`.

## The daemon

`crates/annald` is one process per world: `annald LOG_FOLDER SOCKET_PATH` serves that world's log on a Unix socket
until a client calls `daemon.stop`. The calls are listed at the top of `crates/annald/src/lib.rs`; the wire is
`crates/annal-proto`. Keep the socket outside the log folder. A caller first shows the owner's token with `hello`; the token is derived from the world's key, 32 random bytes in `<LOG_FOLDER>.key` that the daemon makes on its first start and only the file's owner can read (`crates/annald/src/identity.rs`). Back the key up with the world: without it nobody can call the daemon on that folder until a new key is made. One daemon serves a world at a time: it holds a lock on `<LOG_FOLDER>.lock` while it lives, and a second one started on the same folder, or on a socket another daemon answers on, stops at once. The lock goes with the process, so a daemon that was killed leaves nothing to clear.

`jvm/AnnalClient.java` is the host's end in plain Java (no libraries). To check it against the real daemon:
`cargo build --release -p annald && jvm/client.sh`.
