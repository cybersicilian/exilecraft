# ExileCraft Nightly .11 Agenda

January 2, 2027. Ian added laser power, genetics and the Act 7 Gene Lab to the .11 agenda alongside [Material Discovery](../materials/README.md) ([#3859](https://github.com/cybersicilian/exilecraft/issues/3859)). Verify the combined client and server on a disposable .11 world.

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
