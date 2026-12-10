# Contraband: banned goods and searches

Ian, 2026-12-07: "Yes, banned goods" ([#2645](https://github.com/cybersicilian/exilecraft/issues/2645), Phase 2 of
[#2629](https://github.com/cybersicilian/exilecraft/issues/2629)). Calls and defaults are in
[DESIGN-CALLS.md § Banned goods](../progression/DESIGN-CALLS.md).

## What is banned

| Grade | Goods | Banned in |
|---|---|---|
| Grave | `exile_commons:contraband/grave`: TNT and its minecart, dynamite, bore charges, magma bombs; and any brew with a harmful effect (poisons) | every holding whose charter counts Smuggling: strict, fair, lax |
| Vice | `exile_commons:contraband/vice`: strong drink (`#exile_core:drinks/alcoholic`) | strict holdings only |

Free ports and lawless holdings ban nothing. The rule is `ContrabandRules.bans` (exile-rules); the goods are the tags
plus `Contraband.poison` (Exile Commons `law/contraband/Contraband`).

## Searches

A search happens in two places, never at random:

- **A wanted stop.** When a guard's stop opens (`Challenge.open`), the guard searches you.
- **A toll post.** A paid post searches whoever it lets through half the time, for goods its keeping town bans
  (Legends `TollGate.search`). Smuggling's bonus lowers the chance.

A search reads your pack, plus the chested pack animals you ride or lead within 10 blocks. What it finds goes to the
town's storage. That adds Smuggling heat there (`Heat.of`, by the goods' worth), and the goods show over the
searcher. A guard says what it found, or that you're clean. Banned goods the search misses train Smuggling
(`exile_commons:smuggle`, act_xp `law.json`).

## Smuggling's perks and unlocks

| Node | Level | In play |
|---|---|---|
| Nothing to See | 5 | each banned stack is missed at 35% |
| Rum Run | 25 | at night aboard a boat, a town's guards don't stop or shadow you (`GuardWatch.look`) |
| Mule | 40 | pack animals aren't searched |
| Hidden Compartment (unlock) | 45 | the pack's last slot is never searched |
| Dead Drop | 65 | a barrel you place in a town with a fence: at the turn of the day its banned goods become coins at the fence's price |
| Smuggler's Cove | 90 | a barrel under cover in your own home works as a dead drop anywhere |
| Contraband atlas line (unlock) | 20 | the gazetteer lists under each town what it bans and what its fence pays |
| Night Market (unlock) | 70 | after dark the fence pays double for the banned good it wants this week, shown on its button |
| Smuggler's Road (unlock) | 99 | ten runs past a town's toll posts with its banned goods unfound, and its posts and guards stop searching you |

A town's fence buys the goods its town bans at 1.25 times their honest price; a sale trains Smuggling ([#2720](https://github.com/cybersicilian/exilecraft/issues/2720), `law/contraband/Smuggling`, `DeadDrops`).

Going round a toll post laden ([#1939](https://github.com/cybersicilian/exilecraft/issues/1939), Legends `realm/toll/TollDodge`): a post watches the players within 48 blocks either side of its road and 16 along it. Crossing the line through its boom off the boom, carrying goods a market buys, with no pass, is smuggling into the land entered, weighed by the toll owed (on a shut road at least half the load's worth, `TollPost.dodged`). Only a townsperson or guard of the entered realm who sees it (24 blocks) makes it a crime: it is reported against the town that keeps the toll and turns into heat as any witnessed crime, and through the realm's law into standing across its holdings. Unseen, paid or empty-handed, nothing happens.
