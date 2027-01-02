# ExileCraft Nightly .11 Agenda

January 2, 2027. Ian added laser power, genetics and the Act 7 Gene Lab to the .11 agenda alongside [Material Discovery](../materials/README.md) ([#3859](https://github.com/cybersicilian/exilecraft/issues/3859)). Verify the combined client and server on a disposable .11 world.

## Shared Variant Data

[#3865](https://github.com/cybersicilian/exilecraft/issues/3865) · Include [shared variant data](../variant-data.md) on client and server. Keep the exact item and block IDs used by saves, recipes and drops.

- [ ] In the combined build, open a disposable furnished save in Standard and Compact. Check the occupied stump, a seat, a waterlogged chair and filled storage after breaking, replacing and rejoining.
- [ ] Craft with matching wood and alternate cordage. Check invalid inputs and expanded recipes. Check mastery ratings, visible outputs and the first and second Ledger opens. Track Compact first-use memory under [#3881](https://github.com/cybersicilian/exilecraft/issues/3881).
- [ ] Compare the matching multiplayer profiles separately from the integrated-server measurements. Keep the same view distance, world and route within each comparison.

## Material Discovery

Use the [Lab Bench](../materials/lab-bench.md) for experiments, Veil Series discovery and private observations. Verify specimen processing, crate batches, material properties, spell contacts and Tinkers facings under [#3859](https://github.com/cybersicilian/exilecraft/issues/3859). Check that each character sees only their own notes after reload.

## Atom Machines

[#3883](https://github.com/cybersicilian/exilecraft/issues/3883) · Use the [Chemvault, Atomizer and Fabricator guide](../materials/atom-machines.md) with the Material Discovery switch on both sides. Verify that the three blocks, recipes and previews are absent with the switch off.

- [ ] Craft and form the three controllers. Connect both routes. Feed sand and study eight glass, including a reload at seven. Check the stored silicon and oxygen, FE costs and one complete glass output.
- [ ] Expand the chamber with stock inside. Check a broken shell, a smaller overfull vault and a full output. Connect two Fabricators to one outlet and check that one bill pays for exactly one product. Reload with a queued order and interrupt the route.
- [ ] At Chemistry 1, feed the Atomizer, study glass and commission the Fabricator. Repeat at 99 with the same stock. Check both results and first-study XP. In Act 7, a gold sample stays in hand. In Act 8, a new chemist can study it.
- [ ] Verify each grade’s sample count, a second Fabricator with no studies, altered stacks, hopper faces, laser input and controller recovery in the combined pack.

## Storehouse Network

[#3882](https://github.com/cybersicilian/exilecraft/issues/3882) · Enable `-Dexile.storage11=true` on both sides of the disposable .11 world. The switch defaults to off. The [storage design](http://exo/office/o-36e8b59aedac) starts with physical stores and builds on AE2.

- [ ] **Barrel Measure.** Sneak-use eight wooden pegs on the top of a barrel. Tap the top with three to take five. Use a side to deposit. Sneak-use the top empty-handed to clear the measure. Check a short supply, named stacks, reload, hopper access and a .10 world with the switch off.
- [ ] **Drawers.** Verify the bronze screw and Resonium on the full and half drawers in the live recipe book, including Every Compat woods. Try the early and Act 3 crafting routes. Check that the Nether woods still need Act 4 materials.
- [ ] **Storehouse.** Enclose a stocked 5 × 3 floor. Count 240 ordinary blocks in a two-layer yard, 480 under the roof and 540 after fitting one rack. Check ownership, loaded cells, a storage bus on the counter with its order rack, and the drawer controller before adding a drive.
- [ ] **Project Order.** In Act 7, sneak-use a storehouse controller on a powered ME terminal to see the required, carried, available and missing blocks. With paper in the off hand, repeat to collect the balance in open inventory slots. The controller counts toward the 108 blocks. Test spruce and oak, a missing part, locked rows, a full inventory, loss of power and two builders ordering from the same supply. Check that a second request draws only the outstanding quantity.
- [ ] **Further Work.** Add the Listening Shelf, visible channel limits, single-meter cells and Teach and Make. Extend orders to protected stock, incoming freight, destination routing, saved kits and Cyberspace. The first order takes available blocks directly from the network into the builder's inventory. It has no reservations or freight tracking.

## Laser Power

The private Oritech 1.2.15 fork is staged. Both builds and 19 staging tests passed. The [Quantum Link fixture](../../tools/multiblocks/gametest/quantum/QuantumLinkTest.java) delivered 96 FE to each receiver across three dimensions and checked readdressing, breakage and obstruction.

- [ ] [#267](https://github.com/cybersicilian/exilecraft/issues/267) · Check the Act 7 Enderic Laser and mirrors, then the Act 8 receiver driving a 256 RPM motor. Verify the converter tooltips and measured 80% emission, 75% reception and 60% round trip before transmission losses. Check the fork's 4+4 foundry recipe in EMI and craft one ingot.
- [ ] [#3876](https://github.com/cybersicilian/exilecraft/issues/3876) · Build an Act 9 Quantum Illuminator network in the full pack. Set and clear addresses with paper, change prism roles, unload and reload an outlet, and check equal division of paid power across loaded outputs. Test mirrors, obstruction and loss of the last outlet.
- [ ] [#3868](https://github.com/cybersicilian/exilecraft/issues/3868) and [#3847](https://github.com/cybersicilian/exilecraft/issues/3847) · Check optical bank throughput, shared charge and discharge limits, extension removal and saved charge. Exercise mounted machine inputs on valid and invalid faces and reconcile source debit with delivered work and losses.

- [ ] [#3879](https://github.com/cybersicilian/exilecraft/issues/3879) · Craft Silvered Glass, Runeglass and all five optics. Check two- and three-way division, recombination, mirror routing and blocked paths. Engrave opposite faces with different spells and verify the replacement rule, injector spending, portable engravings and the receiver clock with a full store.

## Genetics

[Exile Genomics](../genomics.md) already supports crops and livestock. Bees still use Complicated Bees chromosomes. The shared rules and the installed breeding paths need to agree.

- [ ] [#54](https://github.com/cybersicilian/exilecraft/issues/54) and [#810](https://github.com/cybersicilian/exilecraft/issues/810) · Connect apiary crosses to the shared genome and preserve existing lines. Carry the same model through tree breeding. Verify a two-species bee cross against Ledger odds, including mutation conditions and persisted bad-luck progress. Check seed saving and livestock inheritance across reloads.
- [ ] [#810](https://github.com/cybersicilian/exilecraft/issues/810) · Check one-time Farming XP for discoveries and true-bred lines, explorer rewards, all eight apiary upgrades and direct and indirect loot from tribute and resurrection. Follow the [bee audit](../progression/families/nature.md#hooks-needed).
- [ ] [#3878](https://github.com/cybersicilian/exilecraft/issues/3878) · Run `greenhouse_breeding` with Exile Tinkers. Grow a spear and Rib Coat, verify trait-dependent combat, reload and repair each original with matching stock. Check grade, name and modifiers.

## Act 7 Gene Lab

- [ ] [#810](https://github.com/cybersicilian/exilecraft/issues/810) and [#54](https://github.com/cybersicilian/exilecraft/issues/54) · Implement the [sample and imprint machine](design-doc/01-design/04-climate-soil-and-living-things.md) in the Oritech fork. Define the compatible donor and recipient rules, costs and unlock. Add the recipe, controls, persistence and player guidance.
- [ ] Prove the complete loop in the pack. Sample an earned allele, imprint a compatible recipient, verify the result with the Breeder’s Loupe and breed the line. Check that incompatible inputs and interrupted runs preserve stock and that reloads preserve the result.
