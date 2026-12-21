# Campaign season implementation notes (#2240)

Status: investigation only, 2026-12-20. No campaign rule has been implemented.
The working directory is accessible; the previous EPERM is no longer reproduced.
The issue remains open.

## Done criteria

- A seeded 300-year history has most declarations in spring and summer, while
  winter campaigns are still possible. Explicit player orders retain agency.
- Autumn levy departures and winter cold losses persist across turns; winter
  siege losses appear in the event ledger. A starving realm cannot maintain an army.
- Winter supply actually debits held towns' food, including the live economy and
  synthetic history, and Java and Rust produce the same golden histories.

## Current contracts and work in dependency order

1. Model the army and its seasonal losses in the Java and Rust war records and
   event folds. `War` currently stores only starting levies; siege strength and
   exhaustion are recomputed from the towns each turn. A temporary multiplier
   alone would restore departed or dead soldiers on the next turn. Define how
   allied levies, casualties and harvest departures are attributed and restored.
   Check event replay, save compatibility, exhaustion and pending sieges.
2. Carry actual available food and deterministic debits through town-facing
   events. `TownView.stockDays` is an aggregate estimate, not a mutable stock;
   `module/src/towns.rs::held` derives it from market rows, while `bear` applies
   town losses back to those rows. Connect the debit to both live economy and
   game-side town handling, accounting for multiple campaigns drawing on the
   same towns in one turn. Check conservation and the no-food case.
3. Persist a comparable food supply in both `SyntheticTowns.java` and
   `realm/history/towns.rs`: today each synthesizes stock days from fed level
   on every turn, so a debit to the view alone would disappear. Check consecutive
   winters and food recovery rather than merely the first turn.
4. Add matching declaration preference, autumn departure and winter upkeep in
   both `Wars`/`Siege` paths. Distinguish a player-ordered declaration from an
   NPC preference and account for turn numbering, pending sieges and starvation.
   Verify each seasonal transition and ensure losses are represented in annals.
5. Regenerate Java realm goldens and any dependent story fixtures, then run the
   Rust golden comparison and a seeded 300-year season-distribution test. Check
   player orders, winter siege events, replay and live food debits separately.

The repository's standing instruction is to avoid Gradle builds unless Ian
requests one. Golden regeneration normally uses Gradle as documented in
`libs/exile-sim/rules/README.md`; arrange an approved verification route before
claiming parity. No build or game was run in this investigation.
