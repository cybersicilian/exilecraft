# Earlier checks and decisions, archived 28 December 2026

## Earlier checks

[Landfall](http://exo/office/o-1bb1597d7059) · Act 1 reached in simulation only.

[22 December checks](../../docs/handoff/recent-work-2026-12-22.md) · Magnesium [#3536](https://github.com/cybersicilian/exilecraft/issues/3536), Lighthouse [#3503](https://github.com/cybersicilian/exilecraft/issues/3503), Afflicted garments [#3478](https://github.com/cybersicilian/exilecraft/issues/3478), Narwhal [#3648](https://github.com/cybersicilian/exilecraft/issues/3648)

**Long Noon [#3300](https://github.com/cybersicilian/exilecraft/issues/3300):** See [current state detail](../../docs/handoff/current-state-archive.md).

**December 20 client and economy check:** See [current state detail](../../docs/handoff/current-state-archive.md).

**Fathom pressure [#3689](https://github.com/cybersicilian/exilecraft/issues/3689):** Seam-matched pressure, an 800-block submarine rating and damage-state adapter are in source. Java and gameplay remain unverified. Test damage, repair, riders, crossing, air, recovery and old saves; see `docs/fathom.md` and h-614fe4. Keep the issue open.

Further open work and recent verification: [20 December current-state overflow](../../docs/handoff/current-state-2026-12-20-overflow.md).

Further work and its latest recorded status are in the [2026-12-20 status archive](../../docs/handoff/current-state-2026-12-20.md) and the linked issues.

Additional [earlier Nightly features and test results, mobs and Dynamic Trees](../../docs/handoff/current-state-2026-12-27-overflow.md).

[27 December releases, rendering, appearance, map, ventilation, tutorials and checkout checks](../../docs/handoff/current-state-2026-12-27-late.md).

## Earlier decisions

2026-12-27 · #3726 · Check the final JARs against each chat because .6 froze before later commits landed.

- 2026-12-27 · #3722 · Ian grouped all current Exo changes with the lower system requirements in .6. A 4 GiB heap trial alone cannot establish 8 GB PC support.

- 2026-12-27 · #3706 · Keep public build tags separate from local pipeline tags. Preserve exact .4 and .5 release trees outside main so newer gameplay edits never change a shipped build.

- 2026-12-27 · [#3716](https://github.com/cybersicilian/exilecraft/issues/3716) · Count a formed family once by namespace and group, regardless of size. The minimum is 2 + ceil(act / 2). Credit hand-fed jobs on success and keep their goals optional to preserve existing routes.

- [#3713](https://github.com/cybersicilian/exilecraft/issues/3713) · Use the existing Brass Compass and gold arrow. The atlas filters find suitable host rock in the right ring. Leave individual veins to prospecting and underground biomes to cave maps.

- [December 23–26 decisions](../../docs/handoff/decisions-archive.md#december-23-26)

- [December 18–20 decisions](../../docs/handoff/decisions-2026-12-18-20.md) include the earlier mob-cap, settlement, equipment and client choices.

- 13 December decisions (moved 2026-12-15, #958 hand-off): [docs/handoff/decisions-archive.md](../../docs/handoff/decisions-archive.md#13-december-moved-2026-12-15).
- 11–12 December decisions (moved 2026-12-15): [docs/handoff/decisions-archive.md](../../docs/handoff/decisions-archive.md#moved-2026-12-15).
- [December 10–11 decisions](../../docs/handoff/notes-2026-12-11.md#decisions) include settlement systems, biomes, gems, endgame mods, ore and fittings.
- Older long entries: [docs/handoff/decisions-moved-2026-12-10.md](../../docs/handoff/decisions-moved-2026-12-10.md).

- Older decisions: [docs/handoff/decisions-archive.md](../../docs/handoff/decisions-archive.md).

## Additional handoffs

- **2026-12-28 10:02 MST** · codex-mcp-client · `h-30da36` — Ritual Cairn replaces vanilla Beacons (#3712). **Next:** #3750 h-d65612 combined Nightly.
- **2026-12-28 09:30 MST** · codex-mcp-client · `h-b9d074` — #3709 .8 Compact 7c250f33cc adds opt-in stateMatrix, ichor and bc7. **Next:** #3750 h-d65612 verify combined jar and 102 controls.
