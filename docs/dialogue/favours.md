# Stories & favours

Talk to a willing adult in their own town and choose **Stories & favours**. Ask about a custom, then follow the detail they mention. Ask for advice for your own people, too. Two Pipkin can swap childhood lessons. An Automari visiting a Pipkin might hear why a flour shelf hid a door, then get advice about crossing deep water in a brass body.

**What’s special about this place?** leads to local news. A charter household, a capital and a small hamlet have different answers. Listen again after dark, in a storm or in a different season. After you help that resident, use **Town news & our work** to hear how each job turned out.

## Finding work

Choose **What needs doing?** and select a title to hear the terms before promising. A character can hold one favour alongside ordinary errands. There is no time limit. Check **My favour** with a willing resident for your current step, including coordinates when you need a specific place. Choose **Give this up…** and confirm to clear a lost or unwanted route. You can start over.

| Renown | Favour | What to do |
| --- | --- | --- |
| 0 | Chalk on the lintel | Ask a different local adult for a custom. Their people determine the story. |
| 0 | Count the heads of grain | Harvest three ripe crops in Survival. Farmers and gardeners ask, as do towns with less than three days of food. |
| 0 | A name for the new arrival | Breed two animals in Survival. Ask a shepherd, butcher or someone in a town of fewer than five. |
| 0 | Two places at the table | Find a giver from another people. Harvest a ripe crop in Survival and ask another local adult about hosting your people. |
| 0 | A bite after the Fall | Reel in a fish with a rod. You keep it. |
| 0 | How far the bell carries | On town ground at night, walk at least 32 blocks horizontally from the centre under open sky. |
| 0 | The buried measure | Stand on solid ground under cover at least 12 blocks below the town centre, inside its boundary. |
| 2 | The ferryman’s test | Dive with water three blocks above your feet, then reel in a fish. |
| 2 | Two lights out | Walk the night circuit, then defeat two hostiles on town ground. Nearby party members on the same step share the kill. |
| 2 | The high window | Stand under open sky at least 12 blocks above the centre in town, then ask another local. |
| 2 | A road worth keeping | Speak to an adult at the named parent settlement and take the reply home. |
| 4 | Where the roof used to be | Take the low reading, then the high one. |
| 4 | The missing name | Ask another local about the missing name, then compare the roll with an adult in the parent town. |
| 4 | The last watch | Defeat three hostiles in town, then walk the night circuit. |

For work at 4 renown, ask someone friendly or a resident you have personally helped. Routes to a parent need a distinct seat. A realm takes precedence over generated hubs. Roads alone, nearby towns and trading partners confer no allegiance. A route to a seat is bound to that destination. If the seat changes, give up the outdated route and ask again.

## Claiming Credit

Return to the original giver in town and choose **Report back**. You earn personal regard for a completed work order. Take payment in gem beads and earn one local renown, or waive payment for two local renown. The giver can spend only the beads they haven’t pledged to other orders. A changed quote needs a fresh visit. Other residents gain the same number of regard points, and a distinct parent receives one renown and one point of regard per resident. Each title pays once per character per town.

**What do people say about me?** shows your standing. Renown is a lasting record of favours. Individual regard affects trade, can drift, and contributes to the existing town average. A capital can offer you harder work because of what you did in its villages.

## Authoring and verification

The ordered steps and thresholds are in Legends’ `talk/FavourBook.java`. Keep saved job names and active step order stable. `FavourData` stores the current promise and completed receipts by character. It reconstructs totals at load. `FavourTrail` adapts observations to the existing tracker and markers. `FavourTalk` and `FavourLore` use the normal conversation, speech and one-use offer systems. The English lines live in `assets/exile_favours/lang/en_us.json`. Add a story, follow-up question, answer and visitor tip to every new species. Unlisted peoples have a local fallback.

Run `python3 -B tools/dialogue/test_favours.py` and the Legends `FavourBookTest` suite. On the next requested build run `FavourGameTest.chalkAndCopper` in `legends_neighbours`.

For [#3702](https://github.com/cybersicilian/exilecraft/issues/3702), use two Survival characters in a hamlet with a parent. Take different payment choices for Chalk. Check purse deltas, rapport, different memories, parent credit and absence of a second payout after restart. Switch characters halfway through the missing name and confirm the right witness and coordinates survive. Check that cancelled harvests, crowded pens and kills outside the boundary give no progress. Try an independent settlement, a shared-species conversation and an interpreter, then verify shopping, everyday errands and the ordinary town menu remain reachable.
