# Act 0 node map: Landfall (2026-11-30)

The core steps through Act 0 as advancement nodes, ending on the act's **capstone**, and how the act hands over to
Act 1. Sources: `tools/advancements/tabs/landfall.json` (40 nodes), the first hour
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
| 2. Hand tools | an edge, a station cut with it, cordage, a hafted knife, a bound tool | first hour | edge, stump, twist, hafted, bound | spear, mortar |
| 3. Camp | fire, food, storage, a roof, a field, a glider | first day and night | fire, keep, hunt, table, roof, sown, petals, dry, glide | ride, dressed, furnished |
| 4. Kiln and casting | charcoal heat, fired clay, poured copper | days 2 to 3 | charcoal, clay, copper | bellows, shingles, salt, chemist |
| 5. First machine | the wheel turns | days 3 to 5 | **turning** (capstone) | flour, windmill |
| Anywhere | ranging out | | | camp, lore, hum, ruins |

Target times are pacing goals, not measurements (#164).

## In game: a sequence

The tab is `sequence: true` ([advancements.md](../advancements.md)): every node waits on its parent, so the tree fills
in strictly in order, and anything done early completes the moment its parent does. Each stage has a head node; the
stage's tasks hang from the head and stack in one column; the next head hangs from the stage's last task and waits on
all of them. In Better Advancements (key L) the columns read left to right:

| Column | Nodes (optional in italics) |
| --- | --- |
| 1 | awake |
| 2 | hands, first_night, *grave*, *camp* |
| 3 | edge (head: Hand tools), *first_kill*, *bandage*, *lore*, *hum* |
| 4 | stump |
| 5 | twist, hafted, bound, *spear*, *mortar* |
| 6 | fire (head: Camp) |
| 7 | keep, roof, hunt, table, sown, petals, *furnished* |
| 8 | charcoal (head: Kiln and casting), dry, *ride* |
| 9 | clay, copper, glide, *dressed*, *bellows* |
| 10 | *shingles*, *salt*, *chemist* (under clay) |
| 11 | **turning** (capstone) |
| 12 | *flour*, *windmill* |

```mermaid
flowchart LR
  awake([Awake]) --> hands[With bare hands]
  awake --> first_night[The first night]
  first_night --> edge{{An edge}}
  edge --> stump{{Somewhere to work}}
  stump --> twist[Twist]
  stump --> hafted[Hafted]
  stump --> bound[Bound]
  bound --> fire{{Fire}}
  fire --> keep{{A place to put things}}
  fire --> roof[A roof]
  fire --> hunt[The hunt]
  fire --> table[Eat well]
  table --> charcoal{{Charcoal}}
  fire --> sown[Something growing]
  fire --> petals[Petals that glow]
  sown --> charcoal
  petals --> charcoal
  charcoal --> clay{{Clay}}
  charcoal --> copper{{Copper}}
  copper --> turning((The wheel turns))
  turning ==> act1([Act 1 opens])

  first_night -.-> first_kill[It stopped moving]:::side
  first_night -.-> bandage[Patched up]:::side
  awake -.-> grave[Back for my things]:::side
  awake -.-> camp[A cold camp]:::side
  awake -.-> ruins[Someone was here first]:::side
  roof -.-> furnished[Somewhere to sit]:::side
  camp -.-> lore[Someone wrote it down]:::side
  camp -.-> hum[A shard that hums]:::side
  hunt --> dry[Hide to leather]
  dry --> glide[Off the edge]
  glide --> turning
  dry -.-> dressed[Dressed for the road]:::side
  hunt -.-> ride[In the saddle]:::side
  stump -.-> spear[A longer reach]:::side
  stump -.-> mortar[Ground fine]:::side
  charcoal -.-> bellows[More air]:::side
  clay -.-> shingles[Fired shingles]:::side
  clay -.-> salt[Salt from the sea]:::side
  clay -.-> chemist[What it's made of]:::side
  turning -.-> flour[Ground by the river]:::side
  turning -.-> windmill[Wind, too]:::side

  classDef side stroke-dasharray: 4 3,color:#888
```

## Nodes

Every node also waits on its parent (the sequence); "after" lists the rest it waits on.

| Node | Parent | After | Frame | Req | Criteria |
| --- | --- | --- | --- | --- | --- |
| awake | root | | task | yes | wake; hold flint |
| hands | awake | | task | yes | 3 logs, 3 plant fibre, a loose rock |
| first_night | awake | | task | yes | live through a night |
| edge | first_night | hands | goal | yes | a knapped blade (or a dagger) |
| stump | edge | | goal | yes | a crafting stump; 4 sticks |
| twist | stump | | task | yes | 2 cordage |
| hafted | stump | | task | yes | a tinker station; a dagger |
| bound | stump | twist, hafted | task | yes | a hand axe; 2 bark strips |
| fire | bound | twist, hafted | goal | yes | a bow drill; light a campfire |
| keep | fire | | goal | yes | rope a stockpile; a basket, crate, sack, crock or jar |
| roof | fire | keep | task | yes | a room the home score counts |
| hunt | fire | | task | yes | kill 2 grazers; 2 rawhide strips; a hide sack |
| table | fire | | task | yes | eat 3 times; a clay cooking pot |
| charcoal | table | keep, roof, hunt, sown, petals | goal | yes | place a charcoal pit or pile; hold charcoal |
| clay | charcoal | | goal | yes | clay, unfired ware, a pit kiln, a fired vessel |
| copper | charcoal | clay | goal | yes | copper ore, a crucible, a mould, a cast pickaxe |
| **turning** | copper | clay, glide | **challenge** | yes | andesite alloy; place a water wheel; place a millstone |
| first_kill | first_night | | task | no | kill a zombie, husk, skeleton, stray, spider or creeper |
| bandage | first_night | | task | no | treat a hurt limb |
| grave | awake | | task, hidden | no | recover your grave |
| camp | awake | | task, hidden | no | stand in a cold camp |
| lore | camp | | task, hidden | no | hold an Old Book |
| hum | camp | | task | no | hold an amethyst shard |
| dry | hunt | | goal | yes | a drying rack; leather |
| sown | fire | | task | yes | plant 4 crops |
| petals | fire | | task | yes | 4 mystical petals |
| furnished | roof | | task | no | place 3 Handcrafted furniture pieces |
| ruins | awake | | task, hidden | no | stand in a Create LTAB ruin |
| glide | dry | | task | yes | a paraglider |
| dressed | dry | | task | no | any piece of Travelers' armour |
| ride | hunt | | task, hidden | no | ride a horse; a copper horn |
| spear | stump | | task | no | a spear |
| mortar | stump | | task | no | a mortar and pestle |
| bellows | charcoal | | task | no | bellows |
| shingles | clay | | task | no | roof shingles |
| salt | clay | | task | no | place a salt pan |
| chemist | clay | | task | no | place a Chemist's bench |
| flour | turning | | task | no | wheat flour |
| windmill | turning | | task | no | place a windmill bearing |

21 required, 19 optional: every stage has at least one (#1331). Acts 0-3 got a node in every pillar on 2026-12-01: [acts-1-3.md](acts-1-3.md). `blood_moon` (live through a lunar event) waits on a lunar-event hint trigger.

## Act 1, rebuilt to end on the Ring

The Tolling Ring tab (`tolling_ring.json`): **A proper smeltery** (iron) and **Press and mixer** (brass) are required;
**Bells at night** is crafting the Cracked Tuning Fork (after both); **The Ring falls** (the kill, challenge) is the
last required node. The fork's recipe takes a brass ingot where it took andesite alloy (iron without Create), so it
can't be made before Act 1's work. Bellbronze moved to the head of the Act 2 tab (`shards_and_steam.json`). Act 1's
duplicate paraglider node went (the paraglider is Act 0's `glide`). Striking the fork still fires
`exile_frontier:fork_struck` for any node that wants it.

## Amethyst from Act 0: three roads ([#1321](https://github.com/cybersicilian/exilecraft/issues/1321))

Ian, 2026-11-30: cold camps and geodes both, and trade. One shard in every cold camp pack
(`exile_wilderness:chests/cold_camp`); geode shards and clusters at Act 0, Mining 1 (`ledger/vanilla.csv`; budding
amethyst and blocks stay Act 2); the Peddler sells one for 16 copper, two a day. The shard is the fork's resonator, so
a player can pick it up in Act 0 and carry it into Act 1. Amethyst still counts as Resonium (`#c:gems/resonium`) until
the Core's Resonium salts land.
