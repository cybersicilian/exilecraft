# Acts 5 to 10: how it plays (2026-11-29)

The mechanics behind the [content plot](2026-11-29-acts-5-onward.md) and the [story](2026-11-29-story-acts-0-10.md),
for Ian's verdicts. Ian asked to "flesh out mechanics, especially in that portion", so this goes further than the
plot. Each mechanic still rides a system that exists, and each says where it lives. Numbers are starting values for the
first playtest (four players), not tuning.

## Fights

Every fight from rung 1 to the Archon now has its own plan in `docs/bosses/` (one file per boss, with a cross-boss
review in its README), written after this draft. Those plans own the fights: their signature verbs, phases, arenas and
Resonance modes. The boss sections this draft first carried are withdrawn so there is one source. Two rules from here
were taken into the Hollow Star's plan and stay here as the record:

**The Stellar Cannon fires only when the whole factory runs at once.** Each Reach gate (#461 to #464) becomes a
charger once its key sits in it: the Great Flywheel spins the shell, the Mega Foundry heats it, the Discharge Tower
charges it, and the Prism Array aims it. The Cannon fires when all four are at full output in the same minute. The
shot opens a rift above it for one night, and the group goes in together.

**The approach.** Rubble drifts slowly in the void. Nullium unmakes anything placed: a placed block crumbles after
5 s, so you cross by wings, gliders, jumps and grapples, never by bridging. Hollow motes drift between the rubble and
drain Resonance from anyone they touch (mana, spell charge, enchantment glow for a few seconds).

One suggestion for `docs/bosses/20-hollow-star.md`, not taken yet: in its arena the Hollow Star drinks Resonance (mana
and Resonance-powered gear work at a fraction), so the current, heat and motion built since Act 3 carry the finale,
which is the story's payoff.

## World systems

**The Starwake** (8). It spreads from Second Starfall craters by block tick, at half the Dissonance's rate, on the
Dissonance's code and game rule. Where the two meet, both stop on a seam of glassed stone. Crater glass sown by hand
starts a patch of Starwake, so a town can wall itself off from the Dissonance. Its mobs are Starborn variants of
the ring's mobs.

**Meteor seeding** (8). The Act 1 Starfall-crater event, rerun with an Act 8 table. After the Seal breaks, each
night has a chance of a meteor per loaded region (higher over the Dissonance). Each crater holds one small vein of an
Act 8 ore (8 to 24 blocks, from the ore table) and a meteor core with Resonant motes. The vein is finite; the next
meteor brings the next one. If Oh My Meteors is accepted (#451), it does the falling; otherwise the existing crater
event does.

**Resonant motes** (8 to 9). Drop from Starborn and Dissonant mobs after Act 8, and sit in meteor cores. They are
the shared ingredient of the three war-engine summons and the hangar keys.

**Cast Lock keys from biomes** (5 to 8). The Foundry's labyrinth already has Cast Lock vaults (keys come from
chests now). Each late place adds a key its mobs drop at 1 in 80: a cinder key (Nether, 5), an echo key (Otherside,
6), a soot key (fortresses, 7) and a star key (Starwake, 8). Each opens one vault with that act's loot (Tinkers
modifier materials, gems). No new structure.

**Events.** Each is an invasion roster with a sky condition (#422's framework).

| Event | Act | When | What comes | What it leaves |
| --- | --- | --- | --- | --- |
| Storm night | 5 | A thunderstorm at night, after the Orrery falls | Gale-riders that hunt players above the treeline | Storm glass (the Storm Lens and lightning-rod upgrades) |
| Smog night | 7 | A region's pollution above the line | Soot wraiths that go for the most polluting machine | Soot (carbon black for rubber and ink) |
| The Eclipse | 8 | One day in ten after the Seal breaks | Starborn elites in daylight | Resonant motes |

**Invasions per rung** (5, 7, 8, 9). A new roster on the existing framework each time, aimed at a town: the
Cinder Host (Hollowed with Nether allies, 5), the Smog raid (7), the Starfall Muster (Hollowed and Starborn, 8) and
the hangar crews (9, once per hangar opened). From Act 7, a won invasion can leave one Hollowed defector who asks to
move in (the story's Hollowed arc, and Ian's open call on #423).

## Hazards

Each hazard uses Core's existing dose, sickness and climate rules, and each has one answer you build.

| Hazard | Act | Rule | Answer |
| --- | --- | --- | --- |
| Ash air | 5 | Toxin dose while breathing in basalt deltas and soul valleys; at a dose, stamina regenerates slower | Respirator modifier on the helmet |
| Muffling | 6 | Dose while within 16 blocks of sculk; at each step, game sound fades by category (hostile mobs first); it fades after 5 minutes away | Ear-cups (an accessory, echo shard and wool) |
| Smog | 7 | Chunks above the pollution line give a toxin dose to anyone in them | Respirator; scrubbers on the stacks lower the chunk's pollution |
| Radiation | 8 | Dose from the reactor and hot ores, by distance and shielding | Lead lining; a Geiger counter shows the dose |
| Vacuum | 9 | No air outside a sealed room or suit | Space helmet; sealed rooms |
| Reach hazards | 10 | Gusts, radiant heat, arcing, glare and shadow (the Reach cards) | Heavy armour, kiln-glaze lining, Grounding band, tinted lenses |

## Settling and making

- **Rail towns** (5). Two Commons towns whose stations are joined by a scheduled train that completes the trip within
  a day share one market: stock and prices pool. Stop the train and they split again.
- **Lava exchanger** (5). A Cinderite plate on a lava source heats a boiler above it to *heated* with no fuel. Every
  10 minutes of use cools one source block to basalt, starting with the plate's. Nether lava lakes are large, so it is
  long-lived but finite.
- **Echo relay** (6). A pair of relays carries one wire signal up to 64 blocks without wire, through anything
  (Terraria-style wiring, #22).
- **Sealed rooms** (9). The room scanner marks a room *sealed* when its shell has no gaps and its doors are an
  airlock (two doors with a space between). A sealed room holds air in a vacuum, counts as a home on the Moon, and
  a sealed greenhouse grows crops there.
- **A station step per act.** One upgrade at a station you already use, bought with the act's core: the Cinderite
  anvil (5), the echo resonator on the Arcana bench (6), the star-fed Forge (7), the sealed Workbench for space parts
  (9), and the Starforge after Afterlight.

## The Reaches as places

- **Getting in and out.** The gate opens on a landing with a return gate. Dying in a Reach wakes you in the Wake Hall
  as usual (the Iteration rule), with your grave left in the Reach.
- **The citadel shield.** The citadel's door holds until its mid-boss is dead and 60 Reach mobs have been killed
  within 128 blocks of it. The boss bar counts them. *(Terraria's pillar shields.)*
- **Reach tokens.** Each Reach drops its own token (a Gearward tooth, a Kiln bead, a Stormwire fuse, a Prism facet),
  spent only at that Reach's resident, for its accessories and the recipes for its exotic.
- **The four verbs, as rules.** Gear blocks turn and carry what stands on them, as Create belts do, so you ride them
  by timing jumps. Pyrrhium boots let you wade shallow molten glass, and a Pyrrhium rod fishes it. Lightning strikes the
  highest conductive block in range, so rods and Fulgurium wire steer strikes into accumulators and onto puzzle
  doors. Mirror blocks turn with a Create wrench, and a beam on a lens lock opens a door.

## Where it lives and what to open after the verdicts

| Piece | Lives in | Issue |
| --- | --- | --- |
| Every fight | Exile Frontier `boss/`, planned in `docs/bosses/` | #181, #182; the rest from `docs/bosses/README.md` |
| Hangars, Reach places | Exile Frontier | new; one per Reach under #434 |
| Stellar Cannon firing, the approach | Exile Frontier, the Oritech fork | under #434; #461 to #464 |
| Starwake, meteor seeding, motes, Cast Lock keys | Exile Frontier (crater event, Dissonance code) | new |
| Events and invasions per rung | Exile Command (invasions) | #422, #423 |
| Hazards | Exile Core | new (one for all five) |
| Rail towns, sealed rooms | Exile Commons, Exile Core room scanner | new |
| Lava exchanger, echo relay, station steps | Exile Core, Exile Frontier | new |

Verdicts go on [#533](https://github.com/cybersicilian/friendsgiving-mc-27/issues/533), with the content plot's.
