# Design calls: the 30 Nov issue sweep

Calls Ian made on question cards during the 30 Nov issue sweep, kept apart from `DESIGN-CALLS.md` while that file was
being edited elsewhere. Each names its issue.

## Goggles are an accessory (#918)
Create's Engineer's Goggles stay in the pack and are worn in the accessory pool, beside any Tinkers helmet. Create tags
them `curios:head`, which the pool takes, and Create's own Curios hook already counts goggles in any Curios slot as worn,
so the kinetic readouts and the wiring lens (#408) need no code. There is no Tinkers helmet modifier: the #6 "goggles
modifier" is dropped. Create Goggles' helmets and module stay cut.

## Netter on the fishing net: Cast Net and Fish Traps (#1062)

Ian set the split (30 Nov): Cast Net gates placing Create: Integrated Farming's net, Fish Traps is the net fishing
unattended on a stationary contraption. Defaults taken for the rest:

1. **Cast Net gates placing only** (`exile/perk_uses/create_integrated_farming.json`, `on: block`). The net is never
   used by hand (it fishes on a contraption), so placing it is the one use to gate.
2. **A trap is a net set by an angler with Fish Traps.** The setter is remembered per chunk when the net is placed and
   moves into the contraption's data at its first tick, so a net set before taking the node is no trap until set again.
3. **A trap fishes at rest, at CIF's own pace:** once per the net's catch delay (5 to 30 seconds times CIF's cooldown
   multiplier), in water a hook would fish. CIF's sweep chance (more water swept, more catches) is skipped at rest; the
   stock below is the limit instead.
4. **Traps thin the local stock** (rule 5, finite early): each chunk holds 8 fish for traps (`FishingRules.TRAP_STOCK`),
   one comes back every quarter day (`TRAP_REFILL_TICKS`, 6000). A moving net and rods take nothing from it. Fish
   ponds at Act 7 stay the endless source.
5. **A trap trains no one**, as the moving net and other machines.
6. **Fleetmaster (Netter 90) is split out** (#1154): a deeded outpost already keeps its chunks loaded for
   everyone, so traps there already work; the node needs a rule that traps elsewhere stop when no one is near first.
