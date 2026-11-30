# Exile: SCP — Abiotic Factor's flora and fauna, 2026-11-29

Ian, 2026-11-29: "we'll want flora and fauna from Abiotic Factor in this modpack. Carbuncles are a specific request
from Jon." Then: they should be "a bit of a horror-esque element", in mutated forms, "as they would be from
anteverses", and the mod "should be called Exile: SCP".

The 2026-11-28 Abiotic Factor wave (#59) took the game's systems (backgrounds, teardown research, bench attachments,
hazards, raids). This wave takes its creatures and plants, and they get their own mod.

## The frame

**Exile: SCP** (`mods/exile-scp`, mod id `exile_scp`) holds the pack's anomalous specimens: creatures and plants
that came through from other worlds, the way Abiotic Factor's come through from its Anteverses into the GATE
facility.

**Where they come from, in the Starfall story.** Maps are already "echoes of the worlds the stars fell from". The old
artificer order opened those echoes before the map device was ever yours, and things came back through. The order
caught them, numbered them and kept them in containment cells in its workshops. When the order failed, the cells
failed with it. So:

- **Where they are found:** breached containment rooms in Artificer ruins and workshops (the facility of the game is
  our ruins), the dark caves under them that the specimens spread into, and later the echo maps themselves, where they
  are native.
- **Why it is horror, and not mystery for its own sake:** every specimen has a file. The order's specimen logs (lore
  books, #45, as brass recorder logs) say what it is, where it came from and how it was held. The horror is in
  meeting it in the dark before you have read the log; the log, when you find it, explains it.
- **Containment is the verb.** Each specimen is a problem with a counter the log teaches: look up, crouch, keep it
  lit, keep it fed. Caught specimens can be held in a cell and put to work, which is how the order used them.

**Mutated forms.** Abiotic Factor gives its species variants shaped by the world they came from: volatile (bursts),
electro (shocks), snow, magma, mushroom, tainted (poisoned). Exile: SCP does the same with one general mechanism: a
**mutation** is a data file (`data/exile_scp/mutation/<id>.json`) naming a texture overlay, an epithet for the
Systema subspecies, and one rule change from a short fixed list (bursts on death, shocks on contact, slows nearby,
poisons on hit, immune to fire, weak to fire). Any specimen can carry one; which ones appear where is spawn data
(an echo world's theme picks its mutations). The mechanism lives in a small module with no product names in it, so
another mod's mobs could take a mutation too.

**What we take is the creature, not the asset.** Models, textures and sounds are ours, drawn in vanilla's style (box
models, vanilla shading; the block art rule's spirit: our own designs by Mojang's rules, never recolours). Names are
plain words or real animals ("carbuncle" is an old word for a red gem and for a boil); names the game coined
(Antelight, Exor, Lamogi) get our own. Specimen numbers are our own scheme (working form `EX-001`). If we ever adapt an
actual SCP Foundation wiki entry, it is CC BY-SA 3.0: it needs attribution, and what we derive from it carries the
same licence. Nothing below does.

**The redundancy rule still holds.** A plain alien boar next to the pack's pigs and boars is a second animal for one
job. A specimen earns a place by doing something nothing else in the pack does.

Source: the Abiotic Factor wiki (abioticfactor.wiki.gg, CC BY-SA 4.0): Carbuncle, Mushroom Carbuncle, Tainted
Carbuncle, Raw Carbuncle, Entities, Allies, Category:Fish, Farming, Category:Farming.

## The roster

| Specimen | From the game | Verdict | Its one job | Plugs into | Act |
| --- | --- | --- | --- | --- | --- |
| **EX-001 Carbuncle** | Carbuncle (IS-0171), with mushroom and tainted variants | **Take** (Jon's request, #521) | The thing on the ceiling: teaches looking up; caught, it guards a door | Bestiary, Systema, food, alchemy, cages, base defense | 1 to 4 |
| Pest | Pests, a rodent with volatile, electro, snow and magma variants | **Take** (#522) | A breach swarm in ruins. The volatile mutation bursts, so a pack of them is a minefield that runs at you. Not the settlement rat: it never enters towns | Ruins, mutations | 1 to 3 |
| Power leech | Power leeches | **Take** (#522) | Latches onto wires and machines and drains them; a base pest you hunt down by the dimming lights | Wiring and conduits, Create and Oritech power | 3+ |
| Stalker | Leyak (a hunter that stalks and vanishes) | **Take** (#522) | The horror centrepiece: something in the ruins that follows you and is only seen at the edge of light. Kept lit, it can't come close | Lighting, ruins, a lore log that explains it | 2 to 4 |
| Glowbulb | Antelight (a glowing plant, harvested once, grown again) | **Take** (#522) | A light grown, not crafted: picked bulbs glow without fuel and wilt after some days, so the bed is kept up. Found wild around breached cells and in echo maps | Farming, home light | 1+ |
| Gem crab | Gem crab, opal crab (fish list) | **Take** (#522) | A pool catch cleaned for a rough gem | Fishing (#351), rockhounding (#315) | 2+ |
| Peccaries, skinks | Herd animals and lizards | Drop | Pigs, boars, Naturalist's lizard and Farm & Charm (#330) do these jobs | | |
| Alien crops, rope plant, glow tulip | Wheat, rice, lettuce, tomato; cordage; a Core Keeper crossover | Drop | A second wheat is a second recipe for one output; rush makes cordage | | |
| The other fish | Radfish, portal koi, bettas, eels | Drop | Tide and #351 give per-biome fish | | |
| Exors, Krasue, Lamogi, larvae, Behemoth, yeti, bigfoot | Humanoids, folklore, bosses | Drop | The pack's own roster, bosses and Twilight's yeti fill these | | |
| Farming rules | Lit, temperature-steady plots, plant food, bees | Already done | Greenhouses, irrigation, compost and night soil, bees | | |

## EX-001 Carbuncle (#521)

A fist-sized lump of wet red flesh, a land anemone, that grips the ceiling of a dark room. You hear it first: a slow
wet clicking. When something walks beneath it, a sticky tentacle drops, catches it and hauls it up while the mouth
works. It came through in the order's first openings and bred in the dark of their cells; its file calls it a pest,
not a threat, and recommends looking up.

**In the game it is** a stationary grabber (25 health) that lashes a tentacle at players and at other hostile
creatures in range and pulls them in for small damage. Ranged attacks kill it easily, a sneaking player can stomp it,
and a net leaves it helpless. It drops raw carbuncle, a risky food and a chemistry reagent.

**In the pack:**

| | |
| --- | --- |
| Where | Breached containment rooms in Artificer ruins and workshops, and cave ceilings below them (below Y 40, light 7 or less). Never in water: Friends&Foes' barnacle owns the sea floor |
| Act and level | 1 to 2, level 10 to 20 (base form) |
| Body | Stationary: no movement goal, can't be pushed or leashed. Hitbox about 0.8 by 0.6. 20 health |
| The grab | One tentacle, reaching about 5 blocks down in a narrow cone. A caught mob is pulled up slowly and takes 1 damage a second. Hitting or shooting the carbuncle breaks the hold. It grabs hostile mobs too, so a zombie can be eaten before it reaches you. It ignores rats |
| Counter | Weak to ranged. It can't sense a crouching player, and a crouching melee hit kills it outright (the stomp) |
| Containment | Supplementaries cage (`supplementaries:cage_catchable`). Released, it grips the ceiling where it is let go and never grabs players again: a living ward over a door that eats raiders and needs no ammunition (pollution raids, Act 3+) |
| Drops | Raw carbuncle: little food, food poisoning raw, cooks to cooked carbuncle on a campfire or the cook's table. Also an alchemy ingredient (the binding grip: a slowness reagent). No tentacle drop: Alex's lost tentacle already feeds Tinkers' grapple |
| Systema | *Carbunculus pendens*, a new genus: Animalia, Anthozoa, Actiniaria, family Carbunculidae |

**Mutated forms** (mutation files, Systema subspecies):

| Form | Mutation | Where | Act | Difference |
| --- | --- | --- | --- | --- |
| Carbuncle, *C. pendens* | none | Ruins, caves | 1 to 2 | As above |
| Mushroom carbuncle, *C. pendens fungicola* | fungal: slows nearby, weak to fire | Fogwood, lush and mushroom caves, fungal echo maps | 1 to 2 | Sits on the floor among fungi and puffs a spore cloud when approached; also drops a shelf fungus |
| Tainted carbuncle, *C. pendens infectus* | tainted: poisons on hit, immune to fire | The Sunken Foundry's cells, ground fouled by mercury and arsenic | 4 | Level 40 |

**Built from:** Exile Legends' rat (`vermin/RatEntity`, `VerminInit`, `VerminClient`) is the pattern for a small mob of
our own. The carbuncle needs a box model with a tentacle of chained segments, a base texture and two mutation
overlays, sounds, a ceiling spawn placement, and the containment-room placement in ruins.

**Done when:** a GameTest shows a carbuncle catching and lifting a zombie and letting go when hit; a crouching player
passes under unseen; a caged and released one ignores players; both mutations load from data and change the rule
they name; a Lens tour shows the three forms in a ruin cell, a Fogwood floor and the Foundry; the bestiary pages,
Systema names, food rows and alchemy row are in, and `gen_systema.py --check` passes.

## Biomancy's ideas, folded in (#757)

Ian, 2026-11-29: Biomancy (biopunk flesh tech-magic, MIT, Forge 1.20.1 only) is **folded into Exile: SCP, not
ported**. We take three ideas and rebuild each as a small part of the specimen frame. No Biomancy asset, name, item id
or texture ships. Its words (decomposer, primordial cradle, bio-injector, serum) are not used either.

| Idea taken | Ours | Its one verb | Act | Plugs into | Matrix |
| --- | --- | --- | --- | --- | --- |
| Living flesh that digests organic matter into reagents (the decomposer) | **The gut**, a containment-cell fixture: a held flesh mass that eats what is dropped into its cell | **Digests** raw meat, rot, bones and specimen drops into **specimen reagents**, one per input family (sinew, bile, marrow), slowly, and only while it is fed and kept dark | 3 | Alchemy's ingredient roster (the reagents are cauldron ingredients with map paths), the garbage table (rot as its feed), Core rooms (it needs a scored containment room: dark, sealed) | `exile_scp:gut` |
| Bio-mutation (serums injected into creatures) | **Mutation by feeding**, inside the one mutation mechanism (`data/exile_scp/mutation/`) | **Breeds** a mutation into a held specimen: feed a caged specimen a reagent from the gut and, over a day, it takes the mutation that reagent names (bile: tainted; marrow: volatile). No injector, no gear (rule 6) | 3 | The mutation files, Supplementaries cages, the bestiary (the mutated form's page and Systema subspecies) | `exile_scp:mutation` |
| Flesh blocks | **Breach flesh**, decor that marks a failed cell, drawn by vanilla's rules | **Marks a breach**: placed by the ruin pieces around breached cells. A gut left unfed for days creeps one block onto a neighbouring wall, and fire burns it back | 1 | Artificer ruins (structure pieces), fire (`exile_core:fire`) | `exile_scp:breach_flesh` |

**Not taken:** its weapons, armour and tools (Tinkers owns gear, rule 6); its nutrient and power economy (Resonance
and the alchemy reagents already serve); its crafting machines (the digester, the bio-forge, the cradle as a
spawner), each a second station for a job a pack station does (rule 1); and its living-flesh mobs, because Exile:
SCP's roster is set by #522.

**Order.** These wait on #522's frame and on the first specimen (#521). The gut is built first, since mutation by
feeding needs its reagents.

## Ian's calls (#522)

Ian, 2026-11-29, each a yes:

1. **The frame: yes.** Specimens come from the echo worlds, are found in the order's breached cells, and are
   explained by its logs.
2. **The carbuncle as designed: yes**, the living ward included (built under #821, #822, #823).
3. **Which candidates join: all five.** Pest, power leech, stalker, glowbulb and gem crab join Exile: SCP inside the
   echo-world frame, alongside the carbuncle. Each has its own build issue (listed in `HANDOFF.md`'s open work).


Built since (#823): the ward is a fed carbuncle. Raw meat settles it; Supplementaries' cage keeps that when it is moved;
let go under a ceiling it climbs to it and grips, never grabs a player, and takes only monsters
(`docs/progression/DESIGN-CALLS.md`, "Exile: SCP and fishing").
