# Act 0 node map: Landfall (2026-11-30)

The core steps through Act 0, as advancement nodes, ending on the act's **capstone**: the one node that gathers the
act's threads and hands the player to Act 1. Act 0 has no boss (bosses/README.md), so the capstone stands where a boss
kill stands in later acts.

It builds on what is in the game: the Landfall tab (`tools/advancements/tabs/landfall.json`, 22 nodes), the first hour
([act0-first-hour.md](../../act0-first-hour.md)), the Act 0 ladder row of every pillar ([ladder.md](../ladder.md)) and
the plot ([leads-plot.md](../../leads-plot.md)). Advancements are record only (rule 12, [advancements.md](../advancements.md)):
no node gates anything; the required nodes only decide when the player's act turns to 1.

## Shape

Five beats, each a stretch of play with one job, then the capstone. The **spine** is the chain the capstone needs;
**camp** nodes are the survival basics beside it; **side** nodes are optional (`required: false`) and never lead back
into the spine. Trades that open during Act 0 (Kitchen from `table`, Fields, Botany, Critters, Fishing, Alchemy, the
Commons) run in their own tabs and are not drawn here.

| Beat | Job | Target time | Nodes |
| --- | --- | --- | --- |
| 1. Waking | get out of the pod, use bare hands | first 10 minutes | awake, hands, first_night |
| 2. Hand tools | a station, cordage, an edge, a bound tool | first hour | stump, twist, edge, bound |
| 3. Camp | fire, food, storage, hides | first day and night | fire, keep, hunt, table |
| 4. Kiln and casting | fired clay, then copper poured into it | days 2 to 3 | clay, copper |
| 5. First machine | andesite alloy and a turning wheel; a shard that hums | days 3 to 5 | turning, hum |
| Capstone | cast and tune the fork | end of Act 0 | **copper_sings** |

Target times are pacing goals, not measurements (#164 has the first-hour playtest).

## The map

```mermaid
flowchart TD
  awake([Awake]) --> hands[With bare hands]
  awake --> first_night[The first night]
  hands --> stump{{Somewhere to work}}
  stump --> twist[Twist]
  stump --> edge{{An edge}}
  edge --> bound[Bound]
  twist -.after.-> bound
  twist --> fire{{Fire}}
  twist --> keep{{A place to put things}}
  edge --> hunt[The hunt]
  fire --> table[Eat well]
  fire --> clay{{Clay}}
  clay --> copper{{Copper}}
  copper --> turning{{Turning water}}
  awake --> hum[A shard that hums]
  copper -.after.-> sings
  turning --> sings((Copper sings))
  hum -.after.-> sings
  sings ==> act1([Act 1: Bells at night])

  first_night -.-> bandage[Patched up]:::side
  awake -.-> grave[Back for my things]:::side
  keep -.-> roof[A roof]:::side
  hunt -.-> dry[Hide to leather]:::side
  hunt -.-> ride[In the saddle]:::side
  dry -.-> glide[Off the edge]:::side

  classDef side stroke-dasharray: 4 3,color:#888
```

Shapes follow the frames: `{{ }}` goal, `[ ]` task, `(( ))` the capstone (challenge frame), dashed boxes side nodes.

## Nodes

Status: **have** = in `landfall.json` before this map; **changed** and **added** = by this map (#1321); **waits** = needs a trigger not built.

| Node | Beat | Parent (after) | Frame | Req | Criteria | Status |
| --- | --- | --- | --- | --- | --- | --- |
| awake | 1 | root | task | yes | wake; hold flint | have |
| hands | 1 | awake | task | yes | 3 logs, 3 plant fibre, a loose rock | have |
| first_night | 1 | awake | task | yes | live through a night | have |
| stump | 2 | hands | goal | yes | make a crafting stump; 4 sticks | have |
| twist | 2 | stump | task | yes | 2 cordage | have |
| edge | 2 | stump | goal | yes | a knapped head; place a tinker station; a dagger | have |
| bound | 2 | edge (twist) | task | yes | a hand axe; 2 bark strips | have |
| fire | 3 | twist | goal | yes | a bow drill; light a campfire | have |
| keep | 3 | twist | goal | yes | rope a stockpile; a basket, crate, sack, crock or jar | have |
| hunt | 3 | edge | task | yes | kill 2 grazers; 2 rawhide strips; a hide sack | have |
| table | 3 | fire | task | yes | eat 3 times; a clay cooking pot | have |
| clay | 4 | fire | goal | yes | 4 clay; unfired ware; a pit kiln; a crock, jar, crucible or pot | have |
| copper | 4 | clay | goal | yes | 2 copper ore; a crucible; a mould; a cast pickaxe | have |
| turning | 5 | copper | goal | **yes** | andesite alloy; place a water wheel; place a millstone | changed: now required |
| hum | 5 | awake | task | yes | an amethyst shard (any road: geode, cold camp, Peddler) | added |
| **copper_sings** | capstone | turning (copper, hum) | **challenge** | yes | hold the Cracked Tuning Fork | added |
| bandage | side | first_night | task | no | treat a hurt limb | have |
| blood_moon | side | first_night | task | no | live through a lunar event | waits: no lunar-event trigger yet (leads-plot) |
| grave | side | awake | task, hidden | no | recover your grave | have |
| roof | side | keep | task | no | a room the home score counts | have |
| dry | side | hunt | goal | no | place a drying rack; hold leather | have |
| ride | side | hunt | task, hidden | no | ride a horse; a copper horn | have |
| glide | side | dry | task | no | hold a paraglider (wool, rods, string, leather at the loom; Tailoring 5) | added |

16 required nodes (13 before, plus `turning`, `hum` and the capstone); 6 side nodes built, `blood_moon` waiting. Every Act 0 pillar of the
ladder has a node: Make (clay, copper), Power (turning), Store (keep), Survive (fire, table, first_night), Settle
(roof), Build (stump, roof), Fight (edge, bound, hunt), Explore (hum), Move (glide). Magic's Act 0 verb is
petals, which is the Botany tab's opener, so it gets no act node.

## The capstone: Copper sings

> *Every cold camp has one wrapped in cloth: a copper fork, cracked down the tine. Mine came out of the mould the same
> way. It still rings. Copper sings if you strike it right.*

- **Why the fork.** It is the item that opens Act 1 already (the Tolling Ring answers it at night), and its recipe is
  the act's three threads tied together: **copper** (the pottery and casting thread), **andesite alloy** (the first
  machine) and **a shard that hums** (going out into the world). One node that needs all three is the same shape as
  the endgame's Starseed, which needs every singularity.
- **Criteria**: `have exile_frontier:cracked_tuning_fork`; `after: [copper, hum]`, parent `turning`.
- **Frame**: `challenge`, so the toast rings the low bell (`exile_core:progress.challenge`) and it is announced in
  chat. advancements.md reserves challenge for bosses; this widens it to "a boss, or an act's capstone".
- **Act 1 then opens on it.** The Tolling Ring tab opens when every required Landfall node is earned, so the capstone
  is the last one in. Its first node, `night_bells` (after `copper_sings`), is the strike itself: the hint
  `exile_frontier:fork_struck`, fired by `CrackedTuningForkItem` when the fork calls the Ring down.

## Amethyst from Act 0: three roads ([#1321](https://github.com/cybersicilian/friendsgiving-mc-27/issues/1321))

The fork needs an amethyst shard, which the ledger had at Act 1 (Act 2 for the rest of the geode), so the Act 1 opener
couldn't be made in Act 0. Ian, 2026-11-30, took two of the three fixes and added a third road (README rule 13, many
roads):

1. **Cold camps.** Every cold camp's pack (`exile_wilderness:chests/cold_camp`) holds one shard, its own pool.
   Cold camps are the commonest landmark, in the Wake ring's biomes, within 3,000 blocks (worldgen.md), and the shard
   ties the fork to the earlier Iterations who camped and died there.
2. **Geodes.** `minecraft:amethyst_shard` and `amethyst_cluster` are Act 0 (Mining 1) in `ledger/vanilla.csv`. Budding
   amethyst and the blocks stay Act 2. Amethyst still counts as Resonium (`#c:gems/resonium`) until the Core's own
   Resonium salts land (`ledger/materials.csv`, the stand-in row), so a Resonium recipe can see a shard early; each
   such recipe has its own later-act gate.
3. **Trade.** The Peddler (Act 0, arrives when someone in town holds a coin) sells one shard for 16 copper, two a day
   (`exile_frontier/exile/townsfolk/peddler.json`, `wares`).

The fork's recipes now use `#c:ingots/copper` and `#c:gems/amethyst` (rule 7); andesite alloy stays an item, having
no common tag.
