# Roads to the Moon (Act 9)

Reaching the Moon is problem `moon` in `problems.json` (#1132). This page records its roads under the many-roads
principle (`README.md` § Principles). The first landing stays the rocket's set piece. The other two roads open only
after someone has landed, because each needs something placed on the Moon. They make the return trips easier.

## The test

The test is **standing in the Moon dimension** (`rocketnautics:moon`). Cosmonautics already checks a condition here,
not a key. Every planet file in its jar (`data/rocketnautics/universe_planets/*.json`) has `"allowed_transfer":
"all"` and `"dimension_transfer_height": 20000`. That means **any entity** that climbs past Y 20,000 moves into deep
space, and any entity that falls into the Moon's sphere moves onto the Moon. Above Y 21,000 there is no air, so a
traveller needs the vacuum roads too (problem `vacuum`). Anything that can climb 20,000 blocks counts without new
code, including methods nobody planned.

## Road 1: launch a rocket (move, built)

A crewed Cosmonautics rocket (`rocketnautics:rockets`) with a titanium-alloy hull, built as an Aeronautics vehicle.
The register used to file this road under **move** rather than tech. A rocket is a vehicle, its matrix pillar is
`move`, and the airship road over the End void is filed under move too. It carries the crew, their cargo and the
vehicle itself. It is the only road that works before anyone has landed.

## Road 2: bind a portal to a Moon lodestone (magic, built, #1291)

- **Gate.** An Iron's portal frame (`irons_spellbooks:portals`, Act 8: prometheum, electrum and ender pearls, Arcana
  55 at the Arcana bench). It also needs a **lodestone on the Moon**, and only a rocket gets one there for the first
  trip.
- **Bind.** Use a lodestone compass on a frame to bind the frame to that lodestone. The frame then opens onto the
  spot beside the lodestone. This binding is vanilla's, so the anchor is a condition, not a key: any lodestone in
  another dimension works. The Moon is just the first place where that matters.
- **Cost.** Each crossing takes **100 R** from the traveller's own Resonance pool (the Iron's mana bar,
  `ResonancePool`). The rhythm is to wait for your bar to refill before you cross back.
- **Holds only what you carry.** Only players cross, with their inventory and worn gear. Mobs, dropped items,
  passengers and vehicles are refused, so the portal never replaces the rocket's hold or the AE2 supply line.
- **Fails without the anchor.** If the lodestone is broken or gone, the frame stays dark and nothing is spent.
  Whoever holds the Moon base also holds the way in.
- **The way back** follows the same rule: a frame on the Moon bound to a lodestone at home.

Built in Exile Core (#1291): `compat/irons/LodestonePortal` writes the binding as Iron's own portal link, so Iron's
frame glows and teleports as it does for a spell-linked pair, and one mixin (`mixin/compat/irons/PortalFrameCrossingMixin`)
asks it before each crossing. The far end is the first free spot beside the lodestone (its four sides, then its top).
A missing lodestone is noticed when someone tries to cross: the frame then goes dark. A frame bound to a lodestone in
its own dimension is refused, because Iron's Portal spell already links frames there. Binding rings the lodestone
compass's lock with a swirl of portal motes; a refusal knocks at the frame (a short pool also shows a dial of how much
of the toll you hold), and the Ledger's Diary says why once (`exile/hints/lodestone_portal.json`, #1300). `LodestonePortalGameTest` covers
the four cases (unrun while agent test runs are on hold).

## Road 3: ship yourself in a spatial cell (tech, built)

AE2's spatial IO (`ae2:spatial`, Act 9: prometheum in the port). A player standing inside a spatial pylon frame is
stored in the cell along with the room around them (AE2's "To boldly go"). The cell then travels to a Moon network
through a quantum ring, and a Moon-side spatial IO port of the same size sets the room down there, player included.
The verb is new: the player doesn't fly at all. They pack a sealed room and send it as cargo. The risk and rhythm are
new too:

- Both pylons must match in size. The Moon-side port must be fed and pulsed automatically (an export bus and a
  redstone pulse) or by a friend, and the Moon base must stay loaded with an **Outpost Deed** (`exile_commons:keeping`;
  AE2's spatial anchor is cut). A broken link leaves the traveller waiting in the dark of spatial storage.
- Spatial IO costs a lot of AE power (`spatialPowerMultiplier` 1250, exponent 1.35 in `ae2-common.toml`). Unlike
  the portal, it carries a whole room: animals, machines and a sealed airlock. That makes it the bulk road.

No code is needed: this is stock AE2 at its pack act. Nobody has checked it on the Moon in play yet, including the
Outpost Deed loading Moon chunks. Ian runs that check.

## Supply: AE2's quantum ring (not a player road)

A quantum ring pair (`ae2:quantum_ring`, Act 9, prometheum and a CelesTech quantum circuit) links a Moon base's ME
network to home across dimensions. Goods move without anyone travelling. This answers the question of supplying a
Moon base, not the question of reaching it, so it sits in the register's notes rather than in `roads`. It also feeds
road 3: the cell travels over the same link. Both ends must stay loaded (Outpost Deeds).

## Declined

- **A Starfall wreck's relaunchable pod** (#1132's example) would need a new structure and a one-shot launcher, which
  is new content and code. It would also be the rocket's verb on a rocket someone else built, so it isn't a distinct
  road. Spatial IO covers the third lens with nothing new.
- **Flying up on your own thrust** (Cosmonautics' jetpack and leg thrusters). The jetpack holds one lava bucket of fuel
  ("briefly", says its tooltip), which is far short of 20,000 blocks. A gear road strong enough to make the climb
  would also take the first landing away from the rocket. If a later gear piece can climb that far, the test above
  already lets it count.
