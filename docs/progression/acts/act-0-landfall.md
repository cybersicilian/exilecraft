# Act 0 node map: Landfall (2026-11-30)

The core steps through Act 0 as advancement nodes, ending on the act's **capstone**, and how the act hands over to
Act 1. Sources: `tools/advancements/tabs/landfall.json` (25 nodes), the first hour
([act0-first-hour.md](../../act0-first-hour.md)), the Act 0 ladder row of every pillar ([ladder.md](../ladder.md)).
Advancements are record only (rule 12, [advancements.md](../advancements.md)): no node gates anything; the required
nodes decide when the player's act turns.

## The rule: an act ends on its boss

Ian, 2026-11-30: "The boss fight should be the culmination of the act, not the start of the next act." Each act tab
builds up to its boss; the kill is the tab's last required node (challenge frame), and the boss's drop opens the next
act's tab. So the Tolling Ring fight ends **Act 1**, and Act 2 opens on its Bellbronze.

**Act 0 has no boss** (bosses/README.md), so its capstone is the first machine: **The wheel turns**, a water wheel
driving a millstone (challenge frame, the low bell). It is the bridge to Act 1, whose press and mixer run off the same
shafts.

## Shape

| Beat | Job | Target time | Required | Optional |
| --- | --- | --- | --- | --- |
| 1. Waking | out of the pod, bare hands | first 10 minutes | awake, hands, first_night | grave, first_kill, bandage |
| 2. Hand tools | a station, cordage, an edge, a bound tool | first hour | stump, twist, edge, bound | |
| 3. Camp | fire, food, storage, a roof | first day and night | fire, keep, hunt, table, roof | dry, glide, ride |
| 4. Kiln and casting | charcoal heat, fired clay, poured copper | days 2 to 3 | charcoal, clay, copper | |
| 5. First machine | the wheel turns | days 3 to 5 | **turning** (capstone) | |
| Anywhere | ranging out | | | camp, lore, hum |

Target times are pacing goals, not measurements (#164).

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
  keep --> roof[A roof]
  edge --> hunt[The hunt]
  fire --> table[Eat well]
  fire --> charcoal{{Charcoal}}
  fire --> clay{{Clay}}
  clay --> copper{{Copper}}
  copper --> turning((The wheel turns))
  charcoal -.after.-> turning
  turning ==> act1([Act 1 opens])

  first_night -.-> first_kill[It stopped moving]:::side
  first_night -.-> bandage[Patched up]:::side
  awake -.-> grave[Back for my things]:::side
  awake -.-> camp[A cold camp]:::side
  camp -.-> lore[Someone wrote it down]:::side
  camp -.-> hum[A shard that hums]:::side
  hunt -.-> dry[Hide to leather]:::side
  dry -.-> glide[Off the edge]:::side
  hunt -.-> ride[In the saddle]:::side

  classDef side stroke-dasharray: 4 3,color:#888
```

## Nodes

| Node | Parent (after) | Frame | Req | Criteria |
| --- | --- | --- | --- | --- |
| awake | root | task | yes | wake; hold flint |
| hands | awake | task | yes | 3 logs, 3 plant fibre, a loose rock |
| first_night | awake | task | yes | live through a night |
| stump | hands | goal | yes | a crafting stump; 4 sticks |
| twist | stump | task | yes | 2 cordage |
| edge | stump | goal | yes | a knapped head; a tinker station; a dagger |
| bound | edge (twist) | task | yes | a hand axe; 2 bark strips |
| fire | twist | goal | yes | a bow drill; light a campfire |
| keep | twist | goal | yes | rope a stockpile; a basket, crate, sack, crock or jar |
| roof | keep | task | yes | a room the home score counts |
| hunt | edge | task | yes | kill 2 grazers; 2 rawhide strips; a hide sack |
| table | fire | task | yes | eat 3 times; a clay cooking pot |
| charcoal | fire | goal | yes | place a charcoal pit or pile; hold charcoal |
| clay | fire | goal | yes | clay, unfired ware, a pit kiln, a fired vessel |
| copper | clay | goal | yes | copper ore, a crucible, a mould, a cast pickaxe |
| **turning** | copper (charcoal) | **challenge** | yes | andesite alloy; place a water wheel; place a millstone |
| first_kill | first_night | task | no | kill a zombie, husk, skeleton, stray, spider or creeper |
| bandage | first_night | task | no | treat a hurt limb |
| grave | awake | task, hidden | no | recover your grave |
| camp | awake | task, hidden | no | stand in a cold camp |
| lore | camp | task, hidden | no | hold an Old Book |
| hum | camp | task | no | hold an amethyst shard |
| dry | hunt | goal | no | a drying rack; leather |
| glide | dry | task | no | a paraglider |
| ride | hunt | task, hidden | no | ride a horse; a copper horn |

16 required, 9 optional. `blood_moon` (live through a lunar event) waits on a lunar-event hint trigger.

## Act 1, rebuilt to end on the Ring

The Tolling Ring tab (`tolling_ring.json`): **A proper smeltery** (iron) and **Press and mixer** (brass) are required;
**Bells at night** is crafting the Cracked Tuning Fork (after both); **The Ring falls** (the kill, challenge) is the
last required node. The fork's recipe takes a brass ingot where it took andesite alloy (iron without Create), so it
can't be made before Act 1's work. Bellbronze moved to the head of the Act 2 tab (`shards_and_steam.json`). Act 1's
duplicate paraglider node went (the paraglider is Act 0's `glide`). Striking the fork still fires
`exile_frontier:fork_struck` for any node that wants it.

## Amethyst from Act 0: three roads ([#1321](https://github.com/cybersicilian/friendsgiving-mc-27/issues/1321))

Ian, 2026-11-30: cold camps and geodes both, and trade. One shard in every cold camp pack
(`exile_wilderness:chests/cold_camp`); geode shards and clusters at Act 0, Mining 1 (`ledger/vanilla.csv`; budding
amethyst and blocks stay Act 2); the Peddler sells one for 16 copper, two a day. The shard is the fork's resonator, so
a player can pick it up in Act 0 and carry it into Act 1. Amethyst still counts as Resonium (`#c:gems/resonium`) until
the Core's Resonium salts land.
