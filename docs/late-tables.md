# The late tables: cuisines for Acts 6-10

Issue: [#3500](https://github.com/cybersicilian/exilecraft/issues/3500).

Ian, 2026-12-14: "we need to expand and develop out systems", and by card: the life systems through Acts 6-10 first.
This page is the Cooking half. Status: **Acts 6 and 8 written, not compiled** (2026-12-14); Ian's calls are answered (§ Ian's calls); the Moon
Table and the Reach dishes are to build.

## The gap

The late acts each have a food *rule* (grow under lamps, grow clean, grow sealed: [food-late.md](food-late.md)) and the
Cooking tree runs to 99, but there was almost nothing new to cook: the ledger had 1 Cooking row in Act 7, 1 in Act 9
(the space ration) and 0 in Act 10, against 359 in Act 3. The twelve table effects
([kitchen-by-hand.md](kitchen-by-hand.md) § Table effects) all come from kitchens of Acts 0-5.

## The pattern

A **late table** is a small cuisine of our own for one late place:

- two or three dishes, cooked at the Cook's Table from what that place grows or drops, so the place's grow room
  (food-late.md) has something to feed;
- one new table effect that only those dishes carry, and that answers something about the place;
- **the verb is new** (Ian, 2026-12-14, by call): nothing else in the pack gives it. The first draft lent a knack's
  verb for the dish's minutes (Dark Eyes, Calm Gaze) and Ian overruled it. Before naming a verb, search the perk lines
  (`exile/skills/*.json`), the feats and knacks (`exile/feats/`), the brews (`exile/alchemy_effects/`) and the Java for
  it: the first two drafts were a knack, a draught and a Vampire perk already.

Late verbs are in `TableEffects.LATE`, not `ALL`, so a cook's signature can't put them on an early dish. Hosting,
Eating and Cooking perks that share or keep table effects (Spread, Feastmaker, Canner) work on them as on any other.

## Built (uncompiled)

The dish list gives Cooking practice ratings. A cook with the ingredients, equipment and learned pattern
can make the dish from their first level.

| Act | Table | Verb | What it does | Dishes |
| --- | --- | --- | --- | --- |
| 6 | The Deep Table (the Otherside) | Jaw Walk (`jaw_walk`) | The Otherside's sculk jaws don't close on you. Geysers and tendrils still act, so the floor is still read | Lamplit Chowder (cooked angler fish, bloom berries, potato, spice mix; pot and fire; Cooking 45), Bloom Berry Tart (3 bloom berries, dough, sugar; oven; Cooking 48) |
| 8 | The Void Table (the End) | Light Bones (`light_bones`) | When a shulker's lift lets go of you, you drift down for ten seconds instead of falling: a bullet becomes a way up an End city | Chorus Dumplings (2 chorus fruit, cooked meat, dough; pot and fire; Cooking 65), Chorus Brittle (3 popped chorus fruit, sugar; oven; Cooking 68; keeps as preserved food) |

Where: `food/TableEffects.java`, `food/TableVerbs.java` (`jaws`, `onLiftEnds`, `onLiftRemoved`), `food/ExileFood.java`
(the four items), `exile/foods/exile_core.json`, `exile/kitchen_recipes/exile_core.json`, ledger `food.csv`. Jaw Walk
is a third road on the `otherside-floor` problem. The four icons are vanilla stand-ins (rabbit stew, pumpkin pie,
suspicious stew, popped chorus fruit) until the art lands.

To check against the jar: Jaw Walk matches a damage type in the `deeperdarker` namespace whose id contains `jaw`
(the way Thorn Walk matches modded thorns); confirm the sculk jaw's damage type id in Deeper and Darker's jar.

Not done: a GameTest (eat a Deep Table dish, take a jaw's bite, expect none; eat a Void Table dish, let Levitation
run out, expect Slow Falling); the icons. The four kitchen research patterns are wired into Act 6 and Act 8 workshop technologies; `gen_research.py --check` passes. Full progression regeneration still needs a complete installed pack index.

## Ian's calls (2026-12-14, answered on the dashboard)

| # | Call | Answer |
| --- | --- | --- |
| 1 | Late tables lend a knack's verb? | **Overruled: new verbs of their own.** Dark Eyes and Calm Gaze redone as Jaw Walk and Light Bones |
| 2 | Act 7 table? | None: the clean greenhouse's untainted food is the payoff |
| 3 | The Moon Table's verb | Deep Lungs (pressure sickness doesn't build) |
| 4 | Moon fauna drop meat? | Yes, two of the seven |
| 5 | Act 10 | One dish per Reach, each answering its hazard |

Calls 3 and 5 were written before call 1's answer and name knacks. Read with call 1: the Moon Table answers
pressure and each Reach dish answers its hazard, **with a verb of its own**. Deep Lungs is a knack's name and effect
(`deep_lungs`), so the Moon Table's verb gets its own name and its own way of answering pressure (agent's reading; Ian
may overrule).

## To build

| Act | Table | Answers | Waits on |
| --- | --- | --- | --- |
| 9 | The Moon Table: the space ration and two dishes from Moon meat | Pressure, with a verb of its own | Meat drops on two of the seven Moon fauna (`exile_frontier/moon`), then the dishes |
| 10 | One dish per Reach, from its own herb (cogvine, ember pepper, copperleaf are alchemy herbs already) | Gusts (the Gearward), radiant heat (the Kiln), arcing current (the Stormwire), glare (the Prism), each with a verb of its own | The Reach builds (#3299-#3302) for the hazards' hooks |

## Next systems in this pass

Same survey, same method (what the late rule gives you to make), in order: Alchemy (no Act 7 effect, 3 in Act 10),
Tailoring (2 ledger rows from Act 7 on), homes and towns (no new subsystem after Act 5), Move (none in Acts 6-7).
