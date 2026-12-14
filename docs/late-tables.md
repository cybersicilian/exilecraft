# The late tables: cuisines for Acts 6-10

Issue: [#3500](https://github.com/cybersicilian/exilecraft/issues/3500).

Ian, 2026-12-14: "we need to expand and develop out systems", and by card: the life systems through Acts 6-10 first.
This page is the Cooking half. Status: **Acts 6 and 8 written, not compiled** (2026-12-14); Acts 7, 9 and 10 are
proposals that wait on Ian's calls (§ Calls).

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
- the verb is one a knack gives for life (`exile/feats/knacks.json`), lent for the dish's minutes. This is how the
  cuisine verbs already work: Grave Blood is the Unwithering knack at the table. A player with the knack doesn't need
  the dish; everyone else cooks for the trip.

Late verbs are in `TableEffects.LATE`, not `ALL`, so a cook's signature can't put them on an early dish. Hosting,
Eating and Cooking perks that share or keep table effects (Spread, Feastmaker, Canner) work on them as on any other.

## Built (uncompiled)

| Act | Table | Verb | What it does | Dishes |
| --- | --- | --- | --- | --- |
| 6 | The Deep Table (the Otherside) | Dark Eyes (`dark_eyes`) | The Darkness of wardens and shriekers doesn't take hold | Lamplit Chowder (cooked angler fish, bloom berries, potato, spice mix; pot and fire; Cooking 45), Bloom Berry Tart (3 bloom berries, dough, sugar; oven; Cooking 48) |
| 8 | The Void Table (the End) | Calm Gaze (`calm_gaze`) | Endermen don't mind being looked at; striking one still angers it | Chorus Dumplings (2 chorus fruit, cooked meat, dough; pot and fire; Cooking 65), Chorus Brittle (3 popped chorus fruit, sugar; oven; Cooking 68; keeps as preserved food) |

Where: `food/TableEffects.java`, `food/TableVerbs.java` (`onEffect`, `onStare`), `food/ExileFood.java` (the four
items), `exile/foods/exile_core.json`, `exile/kitchen_recipes/exile_core.json`, ledger `food.csv`. The four icons are
vanilla stand-ins (rabbit stew, pumpkin pie, suspicious stew, popped chorus fruit) until the art lands.

Not done: a GameTest (eat the dish, apply Darkness, expect none; stare at an enderman, expect no anger); the kitchen
research patterns (`pattern` on the recipes and `gen_research.py`, which needs the jar index); the icons.

## Proposed (waits on calls)

| Act | Table | Proposed verb | Notes |
| --- | --- | --- | --- |
| 7 | none by default | | Act 7's food answer is already the clean greenhouse: untainted food is its payoff. A table here would be the third rule on one act. |
| 9 | The Moon Table | one for the space ration and two Moon dishes | The ration today carries Green Thumb, the fallback. Candidates: Deep Lungs (pressure sickness doesn't build, the knack) or a verb for low gravity. Needs a Moon ingredient: the seven fauna drop nothing to cook yet. |
| 10 | Four Reach tables, one dish each | the knack that answers each Reach's hazard | Gusts (the Gearward), radiant heat (the Kiln), arcing current (the Stormwire), glare (the Prism), each from the Reach's own herb (cogvine, ember pepper, copperleaf are alchemy herbs already). Waits on the Reach builds (#3299-#3302) for the hazards' hooks. |

## Calls

For Ian's "Your calls" table (file: `/mnt/project-files/systems-expansion/late-tables-calls-2026-12-14.md`):

1. Keep the pattern (a late table lends a knack's verb for the dish's minutes)? Default: yes, built for Acts 6 and 8.
2. Act 7: no table (default), or one for the clean greenhouse?
3. Act 9: which verb for the Moon Table, and should Moon fauna drop meat for it?
4. Act 10: four Reach dishes on the same pattern (default), or one Reach table?

## Next systems in this pass

Same survey, same method (what the late rule gives you to make), in order: Alchemy (no Act 7 effect, 3 in Act 10),
Tailoring (2 ledger rows from Act 7 on), homes and towns (no new subsystem after Act 5), Move (none in Acts 6-7).
