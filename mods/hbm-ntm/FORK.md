# HBM's Nuclear Tech, ported to NeoForge 1.21.1 for Exilecraft

**Upstream:** HBM's Nuclear Tech Mod by HbMinecraft and contributors, https://github.com/HbmMods/Hbm-s-Nuclear-Tech-GIT,
branch `master` at `d45f58741d68ded0e52e318e28ae4dfe67004535` (2026-12-02, "Merge pull request #3535", the head when the
port plan read it on 2026-12-06). Forge 1.7.10 only. Tracking issue: cybersicilian/exilecraft#2492; the plan is
[docs/plans/hbm-port.md](../../docs/plans/hbm-port.md).

**Licence:** LGPL-3.0-only (the upstream README: "licensed under the GNU Lesser General Public License version 3", no
"or later"). `LICENSE` is the GPL-3.0 text and `LICENSE.LESSER` the LGPL-3.0 text, both copied unchanged from the
upstream commit above; the LGPL is written as extra permissions on the GPL, so the two travel together, and the jar
carries both (`LICENSE_hbm`, `LICENSE.LESSER_hbm`). Upstream's copyright and notices are kept. This is a modified
version (GPL-3.0 § 5a, which the LGPL carries): every change is listed below with its date, and the git history of
`mods/hbm-ntm/` holds each one. The source is public in this repository, which is how every player who gets the jar
can get it (plan § 3, point 3); if the exilecraft repository ever goes private, this folder moves to a public
repository first.

**The boundary (plan § 3, point 4).** The port is its own mod and its own jar. Exile Core may depend on it; it never
depends on Exile Core or any other pack code. It talks to the pack only through data: tags, recipes in other mods'
formats behind `mod_loaded` conditions, and Exile Core's own data files that name the port's items (which live in
Exile Core, not here). Later slices add small interfaces declared here that Exile Core implements at runtime
(`ContaminationSink`, `ReactorUpgrades`, `StrikeGuard`).

## What was ported

Nothing is translated line for line: upstream's 1.7.10 item, fluid and recipe systems have no 1.21.1 counterpart, so
each kept piece is rewritten on NeoForge, with the upstream class named as its reference.

### Slice 1 (2026-12-08, #2523): the module and enrichment

| Here | Upstream reference | Change |
| --- | --- | --- |
| `hbm:yellowcake` | `ModItems.powder_yellowcake` | one plain item |
| `hbm:fluorspar` | `ModItems.fluorite` | a powder; the fluorite mineral is the pack's gem (`exile_tinkers:single/fluorite`), crushed by Create |
| `hbm:reactor_grade_uranium`, `hbm:weapons_grade_uranium`, `hbm:depleted_uranium` | `billet_uranium_fuel`, `billet_u235`, `ingot_u238` and kin | three grades as plain items; natural uranium is ChemLib's (one item per element) |
| fluids `hbm:uranium_hexafluoride`, `hbm:reactor_grade_uranium_hexafluoride`, `hbm:weapons_grade_uranium_hexafluoride` | `inventory.fluid.Fluids.UF6` | NeoForge fluids, no world block, sealed buckets (`SealedBucketItem`); UF6 split by grade so a cascade pipes |
| fluid `hbm:hydrogen_fluoride` | none (upstream fluorinates with fluorite directly) | new for the pack's chemistry: the fluorine carrier, distilled from fluorspar and sulfuric acid and recovered at deconversion |
| `UraniumGrade` | the gas centrifuge's enrichment steps (`MachineGasCent`, `TileEntityMachineGasCent`) | the grade ladder only; the machine is not ported |
| `data/hbm/recipe/centrifuge/*` | `GasCentrifugeRecipes` | the cascade as `oritech:centrifuge_fluid` recipes for Oritech's centrifuge (DESIGN-CALLS § "HBM slice 1", call 1) |

**Not here, and where it is:** leaching, HF distillation, fluorination and deconversion are workshop recipes at the
Chemist's lab (`mods/exile-core/.../exile/workshop_recipes/lab/nuclear.json`); carried radiation is an Exile Core
exposure row (`exile/exposure/nuclear.json`, trigger `carried`); Oritech's pellets take reactor-grade uranium through
the progression data pack (`datapacks/exile-progression/data/oritech/recipe/assembler/uranpellet*.json`). Ledger
rows: `docs/progression/ledger/nuclear.csv`.

### Cut from upstream (plan § 2)

Everything outside the 26 kept pieces, including NTM's own gas centrifuge (merged into a centrifuge the pack has),
every ore block and its worldgen, invented materials, and NTM's own fluid, hazard and pollution systems.

## Placeholder art (#2761)

These sprites are flat swatches with a magenta-and-black checker in the top-left corner, made so the items render.
They are not art; each is redrawn to [docs/sprite-style.md](../../docs/sprite-style.md):

- `src/main/resources/assets/hbm/textures/item/yellowcake.png`
- `src/main/resources/assets/hbm/textures/item/fluorspar.png`
- `src/main/resources/assets/hbm/textures/item/reactor_grade_uranium.png`
- `src/main/resources/assets/hbm/textures/item/weapons_grade_uranium.png`
- `src/main/resources/assets/hbm/textures/item/depleted_uranium.png`

The buckets use NeoForge's fluid-container model and need no sprite.

## Build and test

One ModDevGradle project in the house pattern of `mods/clay-soldiers` (Java 21, NeoForge 21.1.267, Parchment
2024.11.17); a member of the root build (`settings.gradle`), so `./gradlew buildMods` builds it and `build` copies the
jar to `dist/hbm.jar` for `pack/tools/export.sh`. Under the monolith rule (AGENTS.md) build through
`tools/game-slot/build.py :hbm-ntm:build`, and only when Ian asks.

GameTest: `EnrichmentGameTest` walks the centrifuge cascade from natural to weapons grade. Without Oritech it checks
the grade ladder only; with `-PwithOritech=<path to mods/oritech/neoforge/build/libs/*.jar>` it walks the loaded
recipes. Run tasks go through the game slot (`tools/game-slot/`).

## Updating from upstream

Upstream is a different Minecraft version, so there is no merge: read the upstream class named in the table above
for a changed mechanic and carry the change over by hand, then record it here with its date and the upstream commit.
