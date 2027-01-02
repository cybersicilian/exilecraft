# Elements at hand: chemistry from Act 0, crossing into magic and alchemy

Ian, 2026-11-30: "I'd like the chemistry system to be more involved at lower levels and even maybe tie into the magic
and alchemy systems", and then, of the crossings offered: "I'm also referring primarily to the elemental system".
Umbrella: #34. This file is the proposal and the calls he made on it; the weave readers (#974-#987) stay as filed and
read the same elements.

## Ian's calls (2026-11-30, question cards)

| Question | Ruling |
| --- | --- |
| Magic crossings at Acts 0-2 | All four: ink from chemistry, silver by cupellation, the Shardglass acid bath, the salt-line ward. And the point is the **elements**, not only reagents |
| Alchemy crossings | Real hand-made reagents replace the vanilla stand-ins; first isolating an element clears brew-map fog. (Neutralising curdles with acid and alkali: not taken) |
| Who trains it | "Alchemy and Chemistry both, depending": a new **Chemistry** skill beside Alchemy, each action training the one (or both) it belongs to |
| Where | A **Chemist's bench**: one new station, not the existing surfaces |

## What is true before this

- The elements are a tooltip and a Chart. Act 0's row in the materials ladder is "copper and carbon, Chart only"; acids
  and lye arrive at Act 3 ([families/materials.md](families/materials.md), Act ladder). ChemLib's element items are
  hidden; the Chart (#34 hook 1) and element-first Arcana XP (#34 hook 2) are unbuilt.
- Alchemy's chemical reagents are vanilla stand-ins (`alchemy_ingredients/roster.json`): bone meal for bone ash,
  calcite for quicklime, a ghast tear for mercury, an iron nugget for magnetite, a poisonous potato for arsenic. Its four
  salts are `exile_core:sea_salt`, `rock_salt`, `alum` and saltpeter, which is ChemLib's potassium nitrate leached from
  night soil and potash in the lab (`lab/saltpeter`; Core's own saltpeter was merged into it, #1651). Alum is potash
  alum, KAl(SO₄)₂·12H₂O, leached in the lab from clay, sulfur and potash (`lab/alum`, #1404).
- Magic meets chemistry first at Resonium (Act 3). Common ink is black dye and redstone in a Create mixer
  (`datapacks/exile-progression/.../mixing/common_ink.json`). Act 2 silver has no source (magic-by-act finding 12).
  The makeup table already reads redstone ore as cinnabar, HgS (`tools/wiki/makeup.json`).

## The idea: every element has a flame

One fact runs through the whole thing. **Each element burns its own colour** (the flame test: copper blue-green,
sodium yellow, potassium lilac, calcium orange). That colour is how a player *finds* an element at the bench, how the
Chart fills in, and which **school of magic** the element tunes a focus crystal to. Alchemy reads the same element
through its property. So one verb (hold it to the flame) ties chemistry, magic and alchemy together from Act 0, and
nothing new has to be learned at Act 3: Resonium is just the first flame no element on the Chart explains.

## 1. The Chemist's bench (Act 0, grows to Act 2)

One station, skeuomorphic: tools sit on and around the bench and each does one verb; heat comes from a lit fire under
the hearth (the same `heat_sources` tag the keg and pit kiln read). No screen. Station data:
`exile/stations/chemists_bench.json`, skill `chemistry`. Create lines from Act 3 repeat its recipes faster (rule 1).

| Tool | Act | Verb | What goes in, what comes out |
| --- | --- | --- | --- |
| Leaching tub | 0 | Soak and drain | Wood ash to potash (K₂CO₃); bark strips to tannin; weathered pyrite to green vitriol (FeSO₄); manure and cave crust to saltpeter liquor. The liquor dries to crystals on the hearth |
| Hearth and roasting dish | 0 | Roast; flame test | Limestone and shell to quicklime (CaO); bones to bone ash; pyrite to sulfur and iron oxide (SO₂ to the pollution ledger). Hold any dust to the flame to read its element |
| Retort | 1 | Distil and sublime | Cinnabar (crushed from redstone ore, #1083) to quicksilver (Hg) and SO₂, Act 2; bone ash with sand and charcoal to phosphorus, Act 2; vinegar to strong vinegar |
| Cupel hearth | 2 | Cupel | Lead on a bone-ash cupel gives silver and litharge (PbO) |

The Chart (#34 hook 1) hangs on the wall behind the bench. Materials: wood, fired clay and stone at Act 0; the retort
is kiln glass and a copper still-head at Act 1; the cupel hearth takes fireclay at Act 2. Every product is ChemLib's
own item, unhidden (rule 7: one item per element and compound). New items are only the bench, its tools and the salt
line.

**As built (#1120, #1121, 2026-11-30).** The bench is a workshop table (docs/workshops.md), not a station file. Its
room is domain `lab`. The appliances are the leaching tub, roasting hearth, retort and cupel hearth, plus a lit fire
touching the room as the `heat` kind. Recipes are `exile/workshop_recipes/lab/hand_chemistry.json`: potash, tannin,
green vitriol, slaked lime, lye, quicklime, bone ash (ChemLib's hydroxylapatite), sulfur with iron oxide, quicksilver,
phosphorus, and silver with litharge. The retort and cupel hearth are gated by their materials (glass and copper; bone
ash and brick), not by skill level. Chemistry's recovery bonus and the first node of each branch (Quick Leach, Clean
Cupel, Draught Hood) are read by the table today. The flame test is built (#1122, §2); the other nodes and the saltpeter
liquor wait on #1123 and #986. GameTest: `workshop/LabGameTest` (every appliance with `-PwithChemLib`).

## 2. The elements you can isolate before Act 3

"Isolate" means first obtaining the element's canonical form (#34 hook 2), so salt counts for sodium and potash for
potassium. Each first isolation: the Chart square fills, the player gets Chemistry XP, and the brew-map fog clears
around where that element's salt lands (section 4). Fourteen of the Chart's 32 elements are reachable by hand.

| Element | Act | Canonical form, made at | Flame | School it tunes | Alchemy property | Other readers |
| --- | --- | --- | --- | --- | --- | --- |
| Carbon C | 0 | Charcoal (charcoal pit) | none (glows) | none | volatile | fuel, steel, black powder #986 |
| Copper Cu | 0 | Copper ingot | blue-green | **lightning** (Act 1) | catalytic | wiring, verdigris |
| Calcium Ca | 0 | Quicklime (hearth) | orange-red | **evocation** (Act 1): limelight | restorative | mortar, soil pH #979, cupels |
| Potassium K | 0 | Potash (tub) | lilac | **nature** (Act 2): the plant's own ash | stimulant | soil K #979, glass flux #984, lye #980 |
| Sodium Na | 0 | Salt (salt pan) | yellow | **holy** (Act 2): salt wards | restorative | food, brine base, salt line |
| Sulfur S | 0 | Sulfur (roasted pyrite) | blue | **fire** (Act 4): brimstone | volatile | black powder, rubber |
| Nitrogen N | 1 | Saltpeter (tub) | lilac (its K) | none | volatile | black powder, fertilizer |
| Iron Fe | 1 | Iron ingot | gold sparks | **blood** (Act 5): the iron in blood | restorative | infrastructure, ink |
| Tin Sn | 1 | Tin ingot (cassiterite) | pale blue | none | none | bronze |
| Silver Ag | 2 | Silver (cupel) | none (the button flashes) | **ice** (Act 2): silver seeds snow | restorative | ink, ward rings, film #987 |
| Mercury Hg | 2 | Quicksilver (retort) | none | **eldritch** (Act 6): the mad hatter | toxic, catalytic | Quick finish (C9's verb) |
| Lead Pb | 2 | Lead ingot | pale blue | none | toxic | cupel feed, shielding |
| Phosphorus P | 2 | Phosphorus (retort) | glows in the dark | none | volatile, stimulant | fertilizer, matches |
| Gold Au | 2 | Gold ingot | none | none | resonant | gilding, Gilded finish |

Every school that opens at Acts 1-2 (evocation, lightning, ice, nature, holy) has an element a player can make by then.
Later schools draft their element here and keep their existing foci: ender (Act 8) and the Reach foci (Act 10) tune
with fantasy elements, settled when those foci are built.

**Resonium is glimpsed at Act 1.** A Starglass shard held to the bench flame burns a colour no Chart element gives. The
Chart then shows row 8's first square as a question mark, "something in the starfall". It is isolated at Act 3 as
planned (Resonium salts to Liquid Resonance, magic-roots Draw), and the leach that frees those salts uses the bench's
own reagents (lye and strong vinegar). The other five fantasy elements are glimpsed the same way from their Reaches'
first drops. No new items.

**As built (#1122, 2026-11-30).** Data `exile/element_chart/chart.json` (canonical forms, flame dusts, colours, salts),
loaded by `chemistry/ElementChartData`; rules `libs/exile-rules/.../chemistry/ElementChart` (tested in
`ElementChartTest`); behaviour `chemistry/ChemistsChart`. Using a listed dust or crystal on an idle roasting hearth
with a lit fire touching it bursts the element's flame colour; the Chart's square tooltips say which colour is whose, so the flame is read
against the Chart (a cold hearth knocks and marks the spot under it; #1300). Holding an element's
canonical form for the first time fills its square and pays 50 XP once (firsts `element:<symbol>`). The Chart is the
Ledger's new Chart spread: every makeup element by atomic number in rows of six, the Starfall six on row 8, a "?" for
a glimpse. `exile_core:starglass_shard` is the glimpse item and waits for #948. Defaults in
`design-calls-sweep-1130.md`. GameTest `chemistry/ElementChartGameTest` (not yet run).

## 3. Magic crossings

1. **Tuning a focus (the shard bath).** Soak a Starglass shard (Act 1) or a Shardglass shard (Act 2) in vinegar with a
   pinch of one element's salt, in a vessel on the bench. The acid cleans the shard (that is Act 2's "purified
   Shardglass", magic-by-act finding 1); the salt dopes it with its element's colour and school (table above). The
   Arcana bench then cuts it into that school's focus, as now. A dope for a school that isn't open yet takes, but the
   focus can't be cut before its act (hook 4 already refuses early inscription). Trains Chemistry and Arcana. Needs
   #948 (Starglass and Shardglass registered).
   **As built (#1123, 2026-12-13; not yet compiled or booted).** The soak is a lab recipe in the leaching tub
   (`exile/workshop_recipes/lab/shard_bath.json`: the shard, vinegar and a salt from `#exile_core:shard_bath/<element>`),
   paying Chemistry. Its result carries `exile_core:doped` (`chemistry/ShardBath`). The crystal knapped from a doped
   shard keeps the dope and pays Arcana (`exile_core:shard_cut`); the knapping surface refuses the shard before its
   school's act. The wand or staff built on the crystal takes that one school (`vessel/Vessels.stats`).
   GameTest: Exile Tinkers `vessel/ShardBathGameTest`.
2. **Iron-gall ink.** Iron's common ink becomes iron-gall black: tannin (bark strips in the tub) with green vitriol,
   mixed at the bench, then vermilion (redstone, which is cinnabar) for the rubric. The Create mixer recipe stays as the
   faster repeat with the same inputs (rule 1); the black dye input is replaced. Uncommon ink keeps its silver (now
   cupelled) and rare ink its lapis (ultramarine). **Built (#1124):** `exile_core:lab/iron_gall_ink` at the leaching
   tub (tannin, green vitriol, redstone and a glass bottle give one bottle) and the mixer's `common_ink` with the same
   three solids and 250 mB of water.
3. **Silver by cupellation.** Act 2 silver comes from lead on a bone-ash cupel at the cupel hearth. That closes
   magic-by-act finding 12 (uncommon ink, the Field tome and the ward rings had no silver). Galena's silver from the
   Refine step (Act 3) is the faster route later. **Built (#1078, #1120, #1125):** the cupel hearth's `exile_core:lab/silver` (four lead ingots
   and a bone ash give two silver nuggets and three litharge) and the heated mixer's `create:mixing/silver_cupellation`;
   finding 12 is closed.
4. **The salt line.** Sprinkle salt on the ground as a thin line (placed like dust). Undead and spirits
   (`#exile_core:salt_warded`: zombies, skeletons, wraiths, Iron's ghosts) won't path across it; rain dissolves it, so a
   ward is upkeep, not a wall (rule 5: finite early). Trains Warding. It is sodium's holy school at Act 0, as folk magic.
   **Built (#1126):** `exile_core:salt_line` (`chemistry/SaltLine`, `SaltLineBlock`). Using sea salt or any
   `#c:dusts/salt` on the ground (after the clicked block's own use) sprinkles one, which joins the lines beside it;
   there is no item. `#exile_core:salt_warded` is `#minecraft:undead` and `#c:spirit`; those mobs get malus -1 for the
   line's path type, which also covers the blocks touching it. Rain falling on it and flowing water wash it away; it
   drops nothing. One Warding XP a line. GameTest `chemistry/SaltLineGameTest` (not yet run).

## 4. Alchemy crossings

1. **Real reagents.** The roster's chemical stand-ins become the bench's products: bone ash, quicklime, quicksilver,
   sulfur, potash, green vitriol, saltpeter (already registered), and magnetite (crushed lodestone). Arsenic waits for
   Act 5 with its ore. Herbs and critters keep their stand-ins until the flora and fauna species land (#58).
2. **Element salts on the map.** Each isolated element's salt is a cauldron ingredient whose path heads toward its
   property (table above), from the makeup (#976 derives the paths).
   **Built (#1127):** `alchemy_ingredients/roster.json` (generated by `gen_alchemy.py`) takes the lab's ChemLib items
   for bone ash, quicklime, mercury and magnetite (ChemLib's iron oxide; no lodestone before Act 5), the Quick finish is
   quicksilver, and new rows carry charcoal, sulfur, potash, green vitriol, litharge, phosphorus and verdigris. Paths are
   hand-set toward each property until #976. Sodium and nitrogen are the sea salt and saltpeter turns; tin has no row.
   Defaults in `design-calls-sweep-1130.md`. GameTest `alchemy/ChemistryReagentsGameTest` (not yet run).
3. **Fog clears by element.** First isolating an element clears a patch of fog on every base map the player has,
   around where that element's salt lands when fully ground. It sits beside the Alchemy rings (1, 20, 45, 70), which
   stay. The fantasy elements already clear their far regions on the Resonant base this way.
   **Built (#1122):** `AlchemyFog.visible` takes the patches; the cauldron reads its steersman's
   (`ChemistsChart.fogPatches`), radius 2.5 map units. Sodium and nitrogen (turning salts), tin, silver and gold clear
   no patch.

## 5. Two skills, by the action

Chemistry is a new skill (area `make`); Alchemy stays as it is. An action trains the skill whose verb it is, and both
when it is both (skills-asymmetry: actions may train several distinct skills).

| Action | Trains |
| --- | --- |
| Leach, roast, distil, cupel at the bench | Chemistry |
| Flame test that names an element; first isolation of a real element | Chemistry (big XP, once) |
| First glimpse or isolation of a fantasy element | Arcana (as #34 hook 2 planned) and Chemistry |
| Grinding reagents at the mortar, steering, finishing | Alchemy (unchanged) |
| Distilling tincture's ethanol at the still (#1082) | Chemistry and Alchemy |
| The shard bath | Chemistry and Arcana |
| Mixing iron-gall ink | Chemistry |
| Laying a salt line | Warding |

**Chemistry and Practice.** Fit the bath, hearth, retort or cupel beside the bench to run its recipes.
At level 1 a careful operator can separate a mixture and work a shard bath with the correct reagents.
Practice improves recovery up to a 40% chance of one more unit of the first product. At 10 the flame test
names compounds, at 45 it reads unassayed specimens and at 99 the Chart shows every reaction of each
isolated element. For two schools on one crystal, use a chip of another school on a small or medium bud.
Bichrome extends the window to a large bud. Branches: **Assayer** (flame and streak reading, rockhounding), **Refiner**
(yields, purer silver and quicksilver), **Pyrochemist** (black powder grade #986, safer roasting: less SO₂).

## What this changes in other files (when built)

- `families/materials.md` Act ladder: Acts 0-2 gain the hand elements above; #34 hook 2's XP becomes Chemistry for real
  elements and Arcana for fantasy ones.
- `magic-by-act.md`: findings 1 and 12 point here; the Act 1 and 2 rows read "tuned by the shard bath".
- `material-roles.md`: mercury's open row (C9) gets its source (cinnabar in the retort) and its verb (the Quick finish);
  calcium, potassium and sodium gain their school role.
- `alchemy_ingredients/roster.json`: the stand-in rows in 4.1.

## Issues

Filed 2026-11-30 under #34; each names its files and what done looks like.

- #1120 the Chemist's bench (four tools, first recipes)
- #1121 the Chemistry skill and the split table
- #1122 elements by flame: flame test, firsts, Chart fill-in, fog, Resonium glimpsed
- #1123 the shard bath (needs #948, #736)
- #1124 iron-gall ink
- #1125 silver by cupellation
- #1126 the salt line
- #1127 real reagents and element salts on the brew map (with #976, part of #86)

Order: #1120 and #1121 first (everything else happens at the bench or pays its XP), then #1122, then the rest in any
order.
