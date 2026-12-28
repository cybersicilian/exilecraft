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

## Older open work

- Buildings by outline (docs/commissions.md): [#3618](https://github.com/cybersicilian/exilecraft/issues/3618) client look; [#3620](https://github.com/cybersicilian/exilecraft/issues/3620) library without the planner; [#3622](https://github.com/cybersicilian/exilecraft/issues/3622) period glass.
- Townsfolk jobs: [#3613](https://github.com/cybersicilian/exilecraft/issues/3613) client look; [#3615](https://github.com/cybersicilian/exilecraft/issues/3615) mod plants in gardens; [#3616](https://github.com/cybersicilian/exilecraft/issues/3616) database twin. Command GameTests that fail on and off: [#3626](https://github.com/cybersicilian/exilecraft/issues/3626).
- Specialists: [#3611](https://github.com/cybersicilian/exilecraft/issues/3611) playtest the town move, the nineteen system specialists and their verbs in a booted pack (compiled; Commons GameTests pass).
- Townsfolk relations: [#3581](https://github.com/cybersicilian/exilecraft/issues/3581) playtest and tune; [#3582](https://github.com/cybersicilian/exilecraft/issues/3582) townsfolk act on their ties.
- [#3573](https://github.com/cybersicilian/exilecraft/issues/3573) covers remaining frame and tick costs, [#3340](https://github.com/cybersicilian/exilecraft/issues/3340) covers storehouse expansion, [#3644](https://github.com/cybersicilian/exilecraft/issues/3644) covers high shrine starts.
- [#3637](https://github.com/cybersicilian/exilecraft/issues/3637) tracks historical row 3, seen at 504/1200 before the upgrade. No association with the working save is established. Never substitute identities or open a stale copy to test it.
- [#3638](https://github.com/cybersicilian/exilecraft/issues/3638) tracks remaining loot, tag and rendering failures. Both final client reloads accepted the corrected recipes.
- [#3635](https://github.com/cybersicilian/exilecraft/issues/3635) belongs to the specialist dialogue session. Preserve its uncommitted trees and data.
- [#3636](https://github.com/cybersicilian/exilecraft/issues/3636) lists the verified local ports, evidence, remaining work and required play checks.
- [#1484](https://github.com/cybersicilian/exilecraft/issues/1484) needs painting and disc checks on first kills. [#3541](https://github.com/cybersicilian/exilecraft/issues/3541) needs a rerun of the globe arrival fixture.
- [#3632](https://github.com/cybersicilian/exilecraft/issues/3632) still needs the remaining code-built structures checked against local materials.
- [#3593](https://github.com/cybersicilian/exilecraft/issues/3593) still belongs to the Welkin handoff owner. The size constraint was addressed in the December 19 archive.
