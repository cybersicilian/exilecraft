# Act 0 node map: Landfall (2026-11-30)

The core steps through Act 0 as advancement nodes, ending on the act's **capstone**, and how the act hands over to
Act 1. Sources: `tools/advancements/tabs/landfall.json` (72 nodes: 47 guide nodes and 25 core-route nodes, see
[Now: the core route](#now-the-core-route-2026-12-11)), the first hour
([act0-first-hour.md](../../act0-first-hour.md)), the Act 0 ladder row of every pillar ([ladder.md](../ladder.md)).
Advancements record progress (rule 12, [advancements.md](../advancements.md)); their dependencies control credit and the required route nodes decide when the player's act turns.

## The rule: an act ends on its boss

Ian, 2026-11-30: "The boss fight should be the culmination of the act, not the start of the next act." Each act tab
builds up to its boss; the kill is the tab's last required node (challenge frame), and the boss's drop opens the next
act's tab. So the Tolling Ring fight ends **Act 1**, and Act 2 opens on its Bellbronze.

**Act 0 has no boss** (bosses/README.md), so its capstone is the first machine: **The wheel turns**, a water wheel
driving a millstone (challenge frame, the low bell). It is the bridge to Act 1, whose press and mixer run off the same
shafts.

## Historical shape (before the core route)

| Beat | Job | Target time | Required | Optional |
| --- | --- | --- | --- | --- |
| 1. Waking | out of the pod, bare hands | first 10 minutes | awake, hands, first_night | grave, first_kill, basic_medicine, bandage, make_splint, field_medic |
| 2. Hand tools | an edge, a station cut with it, cordage, a hafted knife, a bound tool | first hour | edge, stump, twist, hafted, bound | spear |
| 3. Camp | fire, food, storage, the inlaid stump, a roof, a field, a glider | first day and night | fire, keep, inlay, hunt, table, roof, sown, petals, dry, glide | furnished |
| 4. Kiln and casting | charcoal heat, fired clay, poured copper | days 2 to 3 | charcoal, clay, copper | bellows, shingles, salt, chemist, mortar, ride, dressed |
| 5. First machine | the wheel turns | days 3 to 5 | **turning** (capstone) | flour, windmill |
| Anywhere | ranging out | | | camp, lore, hum, ruins |

Target times are pacing goals, not measurements (#164).

## Historical guide sequence

Before the core route, the tab was described as `sequence: true` ([advancements.md](../advancements.md)): every node waits on its parent, so the tree fills
in strictly in order, and anything done early completes the moment its parent does. Each stage has a head node; the
stage's tasks hang from the head and stack in one column; the next head hangs from the stage's last task and waits on
all of them. On the Ledger's Advancements page (key L) the columns read left to right:

| Column | Nodes (optional in italics) |
| --- | --- |
| 1 | awake |
| 2 | hands, first_night, *basic_medicine*, *grave*, *camp* |
| 3 | edge (head: Hand tools), *first_kill*, *bandage*, *lore*, *hum* |
| 4 | stump, *make_splint* |
| 5 | twist, hafted, bound, *spear*, *field_medic* |
| 6 | fire (head: Camp) |
| 7 | keep, inlay, roof, hunt, table, sown, petals, *furnished* |
| 8 | charcoal (head: Kiln and casting), dry |
| 9 | clay, copper, glide, *bellows* |
| 10 | *shingles*, *salt*, *chemist*, *mortar* (under clay); *ride*, *dressed* (under copper) |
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
  fire --> inlay[Inlay the stump]
  inlay --> charcoal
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
  turning --> flour_or_windmill[Flour or windmill]
  flour_or_windmill ==> act1([Act 1 opens])

  first_night -.-> first_kill[It stopped moving]:::side
  awake -.-> basic_medicine[Basic Medicine]:::side
  basic_medicine -.-> bandage[Patched Up]:::side
  bandage -.-> make_splint[Make a Splint]:::side
  make_splint -.-> field_medic[Field Medic]:::side
  awake -.-> grave[Back for my things]:::side
  awake -.-> camp[A cold camp]:::side
  awake -.-> ruins[Someone was here first]:::side
  roof -.-> furnished[Somewhere to sit]:::side
  camp -.-> lore[Someone wrote it down]:::side
  camp -.-> hum[A shard that hums]:::side
  hunt --> dry[Hide to leather]
  dry --> glide[Off the edge]
  glide --> turning
  copper -.-> dressed[Dressed for the road]:::side
  copper -.-> ride[In the saddle]:::side
  stump -.-> spear[A longer reach]:::side
  clay -.-> mortar[Ground fine]:::side
  charcoal -.-> bellows[More air]:::side
  clay -.-> shingles[Fired shingles]:::side
  clay -.-> salt[Salt from the sea]:::side
  clay -.-> chemist[What it's made of]:::side
  turning -.-> flour[Ground by the river]:::side
  turning -.-> windmill[Wind, too]:::side

  classDef side stroke-dasharray: 4 3,color:#888
```

## Private alpha route (2026-12-27)

The 25 route entries and the wheel challenge open The Tolling Ring. The act has 96 playable objectives including
48 new optional steps. The ordered choices below come from the route source. The earlier diagrams and the
original guide table below them are historical. Follow the in-game Ledger for current credit.

| Step | Objective | Choose one |
| --- | --- | --- |
| 1 | Wake in the pod | landfall/awake |
| 2 | Gather materials or wild herbs | landfall/hands or foraging/herbs |
| 3 | Knap an edge | landfall/edge |
| 4 | Cut a crafting stump | landfall/stump |
| 5 | Twist cordage | landfall/twist |
| 6 | A first tool: knife, hand axe or spear | landfall/hafted or landfall/bound or landfall/spear |
| 7 | Make fire | landfall/fire |
| 8 | See nightfall or kill a night monster | landfall/first_night or landfall/first_kill |
| 9 | Set up a stockpile | landfall/keep |
| 10 | Get food: hunt, forage or fish | landfall/hunt or foraging/mushrooms or fishing/rod |
| 11 | Eat well | landfall/table or kitchen/board |
| 12 | Dry leather or collect a pelt | landfall/dry or hunting/pelt |
| 13 | Inlay the stump | landfall/inlay |
| 14 | Claim a home | landfall/roof or construction/bedroom |
| 15 | Plant crops | landfall/sown or fields/sow |
| 16 | Burn charcoal | landfall/charcoal |
| 17 | Fire clay in a pit kiln | landfall/clay |
| 18 | Find copper | landfall/samples or mining/copper |
| 19 | Smelt copper in a crucible | landfall/copper |
| 20 | Cast copper in a clay mould | smithing/cast |
| 21 | Hotter fire: bellows | landfall/bellows |
| 22 | Dress for the road | landfall/dressed or landfall/glide |
| 23 | Andesite alloy | landfall/alloy |
| 24 | The Wheel Turns (signature) | landfall/turning |
| 25 | Mill flour or form a windmill | landfall/flour or landfall/windmill |

The tool, home, food, meal, crop, leather and travel choices carry forward. Fire accepts any first tool.
Charcoal follows camp milestones. Petals are a side project. A traveler’s piece or glider prepares you
for the wheel. Fit the wheel and millstone, then collect wheat flour or form a windmill. Placement alone
cannot finish Landfall. Empty barrels are recoverable with a loose hard stone. A disconnect during the
wake scene can be recovered at the next login. Run the Survival checks in #3337 and #3700 on a new seed.

## Historical guide nodes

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
| inlay | fire | | task | yes | inlay a stump cell (3 Garnet Beads; the bed, paraglider and water wheel need the outer ring) |
| roof | fire | keep, inlay | task | yes | a room the home score counts |
| hunt | fire | | task | yes | kill 2 grazers; 2 rawhide strips; a hide sack |
| table | fire | | task | yes | eat 3 times |
| charcoal | table | keep, roof, hunt, sown, petals, inlay | goal | yes | light a charcoal pit; hold charcoal |
| clay | charcoal | | goal | yes | clay, unfired ware, a pit kiln, a fired vessel |
| copper | charcoal | clay | goal | yes | copper ore, a crucible, a mould, a cast copper ingot |
| **turning** | copper | clay, glide | **challenge** | yes | andesite alloy; place a water wheel; place a millstone |
| first_kill | first_night | | task | no | kill a zombie, husk, skeleton, stray, spider or creeper |
| basic_medicine | awake | | task | no | carry a bandage or splint |
| bandage | basic_medicine | | task | no | apply either treatment to yourself or another player |
| make_splint | bandage | | task | no | craft a splint from 2 sticks and 1 string |
| field_medic | make_splint | | goal | no | successfully apply each treatment at least once, including earlier uses |
| grave | awake | | task, hidden | no | recover your grave |
| camp | awake | | task, hidden | no | stand in a cold camp |
| lore | camp | | task, hidden | no | hold an Old Book |
| hum | camp | | task | no | hold an amethyst shard |
| dry | hunt | | goal | yes | a drying rack; leather |
| sown | fire | | task | yes | plant 4 crops |
| petals | fire | | task | yes | 4 mystical petals |
| furnished | roof | | task | no | place 3 Handcrafted furniture pieces |
| ruins | awake | | task, hidden | no | stand in a Create LTAB ruin |
| glide | dry | inlay | task | yes | a paraglider |
| dressed | copper | | task | no | any piece of Travelers' armour |
| ride | copper | | task, hidden | no | ride a horse; a copper horn |
| spear | stump | | task | no | a spear |
| mortar | clay | | task | no | a mortar and pestle |
| bellows | charcoal | | task | no | bellows |
| shingles | clay | | task | no | roof shingles |
| salt | clay | | task | no | place a salt pan |
| chemist | clay | | task | no | place a Chemist's bench |
| flour | turning | | task | no | wheat flour |
| windmill | turning | | task | no | place a windmill bearing, the first step of a tower mill (docs/windmills.md) |

The preceding required/optional counts describe the original design, not the current 25-step route (#1331). Acts 0-3 got a node in every pillar on 2026-12-01: [acts-1-3.md](acts-1-3.md). `blood_moon` counts surviving a blood moon (`exile_core:event_survived`).

## Made guiding (2026-12-02)

Ian: "Make advancements for Acts 0 - 3 please, and make sure they feel useful and guiding." Every node's description
now says what to do and how, and every criterion has a checklist line (`say`, [advancements.md](../advancements.md)).
Three steps could not be earned and are fixed: lighting a charcoal pit and setting a pit kiln never fired the `place`
hint their nodes wait on (both are set by code; `CharcoalPitBlockEntity.tryLight` and `PotteryEvents` fire it now), so
Charcoal, and with it Clay, Copper and the capstone, never completed and Act 1 never opened. The stump's outer cells,
which the bed, the paraglider and the water wheel need, were taught nowhere: **inlay** (the `exile_core:stump_inlaid`
hint, fired by `CraftingStumpBlockEntity.buy`) is a required Camp step before the roof and the glider. `table` lost its
clay cooking pot (a kiln piece the tree teaches two stages later, used by nothing), `copper` asks for a cast ingot
(any pickaxe, the flint one included, met the old criterion), and `mortar`, `ride` and `dressed` hang where their parts
first exist.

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
