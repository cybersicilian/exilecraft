# Oritech, forked for Exilecraft

Upstream: https://github.com/Rearth/oritech, branch `1.21`, commit `ffbbdde` (Oritech 1.2.15, Minecraft 1.21.1,
NeoForge 21.1.248). Code is CC0 (see `LICENSE.md`). Check the README for assets under other terms before changing
or shipping art; this fork is for the private pack only and is never published.

Why a fork: the design bible's Multiblocks section makes Oritech the pack's multiblock and electricity tier, reshaped
to the pack's rules (issue #8): its seven changes, the pack's units (J and W, 1 FE = 100 J, #35), chemistry
(#34), the UI kit (#32) and the art direction.

## Build

Java 21. This is its own Gradle build (Architectury-style common/fabric/neoforge with ModDevGradle and Loom), not a
member of the root composite, because its plugins and Gradle wrapper differ.

    cd mods/oritech && ./gradlew :neoforge:build

The jar lands in `neoforge/build/libs/`. Only the NeoForge jar ships.

## Updating from upstream

Every pack change is its own commit touching `mods/oritech/`. To take a new upstream release, copy the upstream tree
over this folder on a branch, keep this file, and re-apply the pack commits (`git log -- mods/oritech`).

## Pack changes so far

Recipe cuts and rewrites (electrum from gold and silver, fluxite to fluix, the cut gear, augments, pipes and stations,
worldgen) are not in the fork. They live in the progression data pack (`datapacks/exile-progression/data/oritech/`
for rewrites, Exile Core recipe rules in `data/exile_core/exile/recipe_rules/progression/oritech.json` for removals),
written by `tools/progression/generators/late-tech/gen.py` with the ledger `docs/progression/ledger/late-tech.csv`.

**Not shipped yet (#267).** The pack still pins upstream Oritech 1.2.14 (`pack/mods/oritech.pw.toml`;
`pack/tools/export.sh` bundles Tide but not this fork), so none of the changes below reach a player until it ships.

The fork only changes what data cannot:

1. **Ingredient counts (#8).** A recipe asks for N of an item by listing it N times. Matching and crafting already
   took one item per entry, but the EMI, JEI and REI displays put each entry in its own GUI slot, so a foundry recipe
   with more than two entries ran past the foundry's slots. `OritechRecipe.getCountedInputs()` merges equal
   ingredients for the viewers (4 scrap and 4 gold show as two slots). The foundry's netherite is now the pack's one
   recipe, 4 netherite scrap + 4 gold (`OritechRecipeGenerator`, generated `foundry/alloy/netherite.json`).
   The progression pack still removes `oritech:foundry/alloy/netherite` (upstream's 1 scrap + 1 gold) through
   `ORI_OFF_IDS` in the late-tech generator and the folded recipe rule; once this fork ships, drop that id, refold,
   and set the ledger row `mechanic:oritech:netherite_foundry` from `hook` to done (#267).
2. **Units (#35).** Every energy number a player sees is in joules and watts: 1 FE = 100 J, 1 FE/t = 2000 W
   (`util/EnergyUnits`, the one place the conversion lives). Stored values, configs and maths stay in FE.
3. **Cables carry any FE (late-tech hook 12).** Cables pull from pure sources (storages that can be drained but not
   filled, such as another mod's generator), and `NeoforgeEnergyApiImpl.NeoforgeStorageWrapper` reports a foreign
   storage's real `canReceive`/`canExtract`. Batteries (both) are never pulled from, so energy cannot bounce.
   Since #407 the pack cuts the energy pipe by data (the energy wires, Ender IO conduits, carry FE between mods), so
   this change now serves only the superconductor; the code stays so the superconductor keeps taking any FE.
4. **Ore chain names (#8, Materials tab).** Oritech's clump-and-gem chain is the third tier of the pack's chain:
   the pulverizer crushes (dust), the fragment forge washes ("Washed Iron Grit", was Iron Clump), the centrifuge
   refines ("Iron Concentrate", was Iron Gem), the foundry reduces. English names only; item ids are unchanged.
5. **Removed `lang/zh_TW.json`.** Upstream tracks both `zh_TW.json` and `zh_tw.json`; on a case-insensitive disk
   (macOS) they are one file and git always shows one of them modified. Minecraft loads only lowercase names, so
   `zh_tw.json` stays and the uppercase copy is gone.
6. **Diegetic feedback** (pack rule: no expository on-screen text, `docs/feedback.md`; issue #245). Every chat and
   action-bar message (39 sites) goes through `rearth.oritech.util.Cues`, which calls Exile Core's cue kit by
   reflection when it is loaded (soft dependency; the fork still builds and runs alone, falling back to a knock and
   a puff of dust). Unassembled machines ghost a Machine Core (or a Machine Frame) over the block; refusals knock;
   mode switches click at a pitch per mode; the spawner's souls, the solar panel's output and the reactor's cooldown
   show the glance dial; the pump's state is a glance, a knock or a chime. The `message.oritech.*` lang keys stay so
   upstream merges stay clean.
7. **Port cores (#449, the shell rule's ports).** A machine core has a port role (`util/PortRole`: plain, item in,
   item out, fluid in, fluid out, power), stepped with any `#c:tools/wrench` (a click per role, `Cues.stepped`) and
   saved as `port_role`. A plain core passes nothing, so the player designs where belts, pipes and wires meet the
   shell; the controller block itself still passes everything, as upstream. Item-in ports only insert, and only what
   one of the machine's recipes can use (`MachineBlockEntity.acceptsInput`); item-out ports only extract (the
   machine's storage already gives out only its output slots); fluid ports likewise; power ports carry energy. The
   one-way wrappers are `block/entity/PortStorages`. The role ids match Exile Core's shell rule
   (`libs/exile-rules` `Shell.Role`); the fork keeps its own enum so it still builds alone. Jade names a port core's
   role ("Port: items out", `OritechMachineCoreControllerProvider`). GameTests (`neoforge/.../test/PortRoleGameTest`,
   on a powered furnace): an item-out port gives only the output, an item-in port takes only what the machine can
   use, a plain core has no item face. Not yet: a mark on the core's model, and the in-game check (#632).
8. **Material blocks redrawn (aesthetic cohesion pass, 2026-11-29).** Upstream's storage, raw, dust and gem blocks,
   its ores and the eleven `resource_node_*` textures were smooth HD gradients (40-255 colours) that clashed with
   every other block in the pack. All 33 are redrawn as one family by `tools/textures/oritech_blocks.py` (run from
   the repository root; `--check` fails if any is stale, `--sheet` writes a vanilla / before / after review): metals
   as plated faces each with its own plate layout, raw blocks as clumped nuggets, dust as heaped grain, adamant,
   energite and fluxite faceted, ores as our clusters on vanilla's own stone, deepslate, end stone or (calmed)
   bedrock. Shades come from the shared ramps in `tools/textures/palette.json`. The originals were partly CC BY /
   CC BY-NC (README, Credits); the new textures are ours, and this fork stays private. Only the `common/` copies
   exist and ship; machine atlases, fluids and animated textures are untouched.
9. **Ore chain yield (#266).** A concentrate chain (iron, copper, gold, nickel, platinum) gives 2.5 ingots per raw
   ore: the fragment forge grinds 1 grit and 6 small grit (upstream 3), the water wash gives 1 concentrate per grit
   (upstream 2), and the foundry still reduces 2 concentrate to 3 ingots. The acid leach gives the same concentrate
   plus the side metal the cut dry spin gave (upstream 3 concentrate). Chains whose centrifuge makes the metal itself
   (Create zinc, Mekanism) keep upstream's numbers. `MetalProcessingChainBuilder`; the 15 generated files were edited
   to match (no `runData` while boot tests are paused), and the progression pack carries the same numbers
   (`tools/progression/generators/late-tech/gen.py`, `chain_yield`).
10. **Material items redrawn (#585).** `tools/textures/oritech_items.py` redraws the 40 material items (dusts and small
   dusts, clumps and small clumps, gems, ingots, nuggets, raw chunks, pellets) as our own shapes, one per kind, each
   coloured through its material's `palette.json` ramp (plutonium and prometheum ramps added there). `--check` fails
   if any is stale; `--sheet` writes before/after at 8x and hotbars. The style audit flags none of them. Every
   fluid's bucket (17) is one iron pail drawn by the same script, filled with the fluid's ramp (#799). The 23 shown
   components are drawn as shape families in `tools/textures/oritech_components.py` (#1065): cans (batteries, motor,
   resin tin, dubious container, weed killer, filament spool), chips, rounds, tubes, lumps and plates; their
   upstream animation `.mcmeta` files are removed, since every drawn item is one frame (ender, carbon, circuit and
   banana ramps added). Tools, armour and paints are hidden by the gear rule and keep upstream's art.
11. **Fluids redrawn (#800).** `tools/textures/oritech_fluids.py` redraws `molten_metal`, `molten_metal_flow`,
   `fluid_roiling_plasma` and `fluid_strange_mixture` as looping clumps cut by rank (no gradients), with the same frame
   counts so the `.mcmeta` files stay: the molten metals in neutral greys for their tints, Sheol fire on the `ember`
   ramp, strange matter on a new `strange_matter` ramp. `--check` fails if any is stale. Still upstream's:
   `fluid_molten` (heavy oil, naphtha), `fluid_steam` and `fluid_strange_pale_2` (32 colours each).
12. **Ghost icons (#277).** An empty machine slot that waits for one kind of item shows a faint picture of it, drawn
   by Exile Core's `GhostIcons` (the pack-wide rule). `util/Ghosts` registers a rule into it by reflection (Exile Core
   stays a soft dependency, as in `Cues`), and a machine names its slots' ghosts in `ScreenProvider.getGhostItems`:
   the basic generator's fuel (`Ghosts.fuel()`, the pack's solid fuel), the bio generator's and reactor fuel port's
   recipe inputs, the absorber port's coolant tag, the fertilizer's fertilizer tag, the catalyst's enchanted book, and
   the small tank's empty and full bucket, and the fluid generators' (fuel, lava) container slot, a filled bucket of
   each fluid they burn. A rule, not `getNoItemIcon` sprites, so fuel looks the same in every screen. The charger's and
   energy storages' slot shows Exile Core's `chargeable` silhouette from data (`exile_core/exile_ghosts/oritech.json`),
   and the armor slots beside a machine screen show vanilla's empty armor and shield icons (`OritechScreenHandler`).
   Not needed: Oritech has no augment or addon slots (augments are applied to the player at a station, addons are
   blocks beside a machine, and the Redstone Addon screen has no item slot). Still unchecked: a dev client look.
13. **Laser power, the third grid (#1104, `docs/progression/design-calls-laser-power.md`).** The Enderic Laser
   keeps `energyPerTick` and `maxEnergyInsertion` in beam units. The wire pays for them at `emitterPercent` (80%).
   A stock shot costs 160 FE, delivers 128 and leaves 96 on the far wire. Check with
   `LaserGridGameTest.aStockBeamPaysForBothConversions`. Refresh the power_words book overlay when switching
   to this fork (#267) so the pinned upstream laser guide cannot mask the new page. The Enderic Laser powers
   only blocks in `#oritech:laser_powered` (the atomic forge, bedrock extractor, arcane catalyst, Schrödinger's safe,
   the accelerator's motors and the new receiver; Exile Core adds AE2's quantum link and spatial IO port and the
   Stellar Cannon). Anything else it hits, energy store or not, it cuts, so a beam is never a wireless wire. Two new
   blocks: the **Laser Mirror** (`block/blocks/laser`, `#oritech:laser_mirrors`) sends a beam on out of its FACING
   side to the first block it can't pass (sapphire glass passes; see 16), up to `maxMirrorHops` bounces, and draws that segment
   (`LaserMirrorRenderer`); the **Laser Receiver** takes a beam on its side-less store, keeps `receiverPercent` (75%)
   of it, and pushes it out to wires on every side, which can never push back. The path logic is `api/laser/LaserBeams`;
   a beam burns any living thing crossing one of its segments, at the hunter laser's damage. The accelerator's motors
   hand their store only to a side-less query, so only a beam fills them. Other mods' laser blocks with no store of
   their own register a sink in `api/laser/BeamSinks` (JDK and Minecraft types only, so Exile Core does it by
   reflection). Numbers mirror exile-rules `units/LaserPower`. Textures: `tools/textures/laser_grid.py`. The tags and
   loot tables are written by hand into `common/src/main/generated` and also added to `BlockTagGenerator`, so a
   datagen run keeps them. Not yet: an in-world look (#632's boot).
   The mirror is also switched (#1346, design-calls-power-tiers call 4): a second face (`SWITCHED`) it uses while a
   redstone or wiring signal reaches it (`POWERED`, `LaserBeams.face`); the wrench turns the face in use, both start
   as the side clicked, and the blockstate is a multipart on whichever face is in use. One beam still goes to one
   target. GameTest `LaserGridGameTest.aSignalSwingsTheMirrorBetweenItsFaces`.
14. **The powered furnace answers the replacement rule (#1347).** Its own `serverTick` skipped `disabledViaRedstone`,
   so the Redstone Addon never stopped it; it now stops like every other machine. Its item-in port cores asked
   `acceptsInput` against the assembler's recipes (its `getOwnRecipeType` placeholder); it now accepts what a smelting
   recipe takes. The audit table is in `docs/progression/design-calls-power-tiers.md`.
15. **Beam processing (#1345, `docs/progression/design-calls-power-tiers.md` call 3).** Each tick an Enderic Laser
   fires at blocks, it offers its beam's path (`LaserBeams.points`: the head, the first block, each mirror's next
   block) and that tick's FE to the workers in `api/laser/BeamWork`. The first that works an item in the path takes
   the FE, and the target gets none that tick; the beam still shines, burns and goes on to its target, so items never
   stop it. The worker owns the recipes and the cost (Exile Core's `power/beam`: `exile_core:beam` recipes, then
   blasting and smelting, 5,000 FE an item; it adds Create's depot and belt to `#oritech:laser_passthrough` so a beam
   crosses them). JDK and Minecraft types only, so Exile Core registers through a `java.lang.reflect.Proxy`.
16. **Sapphire glass is the beam window (#1516).** `#oritech:laser_passthrough` no longer takes `#c:glass_blocks` or
   `#c:glass_panes` (generated tag and `BlockTagGenerator`), so a beam cuts ordinary glass like any block. Exile Core
   adds its sapphire glass and pane (`power/LaserOptics`), the one window a beam crosses into a sealed room; the
   exile-progression datapack replaces the tag with the same list, so the upstream jar the pack ships behaves alike.
17. **Machines repainted to the Foundry look (#268).** `tools/textures/oritech_machines.py` repaints the GeckoLib
   sheets of the Act 7 machines (pulverizer, fragment forge, foundry, centrifuge, assembler, refinery and its module)
   and the generators (basic, bio, fuel, lava, steam engine): brass casings, cast-iron frames, steel works, iron
   plates, glass windows, copper fittings and amber lamps, from `palette.json` ramps. Models, UVs and animations are
   untouched. Upstream's sheet (read from git at the pinned commit `UPSTREAM`) only decides which part a texel
   belongs to and whether it is raised or sunken; every face is painted afresh, so none of upstream's colours or
   shading survive, though the layout of its panels does. Lamps go on a `_glowmask.png`, and `ModRenderers` now
   registers those six machines glowing (the assembler and basic generator were `false`); the refinery's own
   renderer has no glow layer. The eight colour variants under `models/colored/` keep upstream's art, since the
   paints that select them are cut. `--check` fails if a sheet is stale; `--sheet DIR` writes before/after contact
   sheets with the working clip (`docs/media/oritech-machines/machines-268.png`). Not yet: a dev-client look, the
   other machines and the cables.

18. **Control Unit Readings (#3838).** The addon resolves its loaded controller for each sample. Input mode and
    a missing controller clear the dial. A wire on an Extract socket can then follow the reading down to zero.

19. **Optical Outlets (#3876).** BeamOutlet traces a paid pulse along a facing, following mirrors, working items and powering the same tagged targets as the Enderic Laser. The outlet has no electrical store or mining head.
