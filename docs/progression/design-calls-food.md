# Design calls: better food systems (2026-12-05)

Ian, 2026-12-05: "Better food systems." Gap list and proposal: [docs/food-systems.md](../food-systems.md). The first
slice, the larder, is built (#706). Calls made by default (README rule 10); Ian's choices are on question cards.

1. **No rebuild.** Calories, the stomach, tiers, spoilage, rooms, the kitchen and grades are kept as they are. Every
   piece of the proposal plugs into them: one verb each (cure, pickle, tend, forage, stir and serve, name a dish).
2. **The larder is the first slice.** It was the kitchen table's one Core gap, Ian picked curing as a hand verb
   (2026-11-29), autumn's calendar work is Salting, and the Curing Chamber perk had no verb. Options were tastes
   (#1791, a choice for Ian) or the trough (#316, larger).
3. **Curing reads the room, not a timer.** Only cool days count (cellar rate or colder), so the season and the place
   decide: a shed cures in winter, an earth cellar all year, a warm kitchen never. Draft: 3 cool days.
4. **A cured cut is the same item, marked** (`exile_core:cured`), as salting marks it (`exile_core:salted`). No new
   cured-meat items (rule 1; the food mods' hams and cuts stay the ingredients). Cured: shelf x8 (draft; salt x3,
   smoke or dry x4, pickle x6), safe to eat raw, and a campfire-tier dish for variety.
5. **Anyone cures; the Curing Chamber perk ages.** Soft gates: curing is open from the first salt; the Cooking 5 perk
   adds a grade per further 7 cool days, up to 2 (drafts). Perk text changed to say so, for cuts; cheese ageing is a
   follow-up.
6. **Only cuts that come down cured pay.** Taking a cut down early settles its batch day for the rooms it hung in and
   pays nothing, so hanging and unhanging can't farm Cooking XP; a cured cut can't be hung again.
7. **The larder doesn't store at its own rate.** The room is the store (rule 1): the larder only cures. It joins the
   kitchen as `storage` and the kitchen workroom.
8. **Recipe at the stump:** two logs over two bones (the hooks). Placeholder art from vanilla spruce and bone textures,
   like the Prep Table's, until the block-art pass.
9. **Ian's cards (2026-12-05):**
   - Diet tell: **XP multiplier only.** A lopsided diet shows nothing on the body.
   - Tastes: **by species** (DCSS-style relish and can't-stomach lists), no rolled tastes or cravings (#1791).
   - Late food: **add a late problem**: grow under lamps (Act 6), grow clean (Act 7), grow without soil (Acts 8-9),
     design pass first (#2359).
   - Husbandry: **trough first**: produce only on days the animal ate at a trough (#2357); the genome stays #316.
10. **Town food stays the towns session's.** Seam: a cured cut should count as the `stores` good and the preserver
    trade should work a larder (#2238).
11. **Strategy rulings (orchestration session, docs/plans/strategy.md, 2026-12-05):**
    - Build food for **Acts 4-9 first**; no food moves out of Acts 0-3 (Ian: "let's just add more content"). So #2359
      (late food) leads the food triage, ahead of the Act 0-1 pieces.
    - The larder's **formed** form, a curing chamber on the multiblocks form step (#2298), is its upper tier. The
      hand-built Act 0 larder stays (skeuomorphic first, finite early); the formed chamber cures more at once (#2374).
    - Foreign cuisines arrive with far towns through shops by place (#2281): Ribbits' swamp stalls and Fish of
      Thieves' rare variants (installed); Youkai's Feasts is a candidate, not installed. That is the towns session's.
    - Food calls live here, not in DESIGN-CALLS.md.
12. **Late food, Ian's answers (2026-12-05, docs/food-late.md):** one grow-room rule with three tests (LIT, SEALED,
    FILTERED). LIT applies wherever or whenever the sky fails a crop: sunless dimensions (Otherside, then the End),
    underground and low sun (sky light under 10, draft, from Act 0) and off seasons (a lit room is the greenhouse).
    Grow lights are bright fuelless lamps, one per 16 floor columns; torches and fires don't count. Act 8 gets no
    new rule (the End joins the sunless list); the Hydroponic Bay stays at Act 9.
13. **Tastes by species, built (#1791).** Each species has relish and can't-stomach lists in
    `data/exile_core/exile/tastes/species.json` (37 species); the most specific match wins and a dislike wins a tie.
    A relished food counts ×1.15 in the stomach, a disliked one ×0.7 (drafts, `Tastes`). The meal shows a mark in the
    Ledger's Meals page and a cue when eaten; no text in the actionbar.
14. **Trough first, built (#2357).** `Husbandry.FED_DAYS = 1` (draft): a cow, goat or sheep gives milk, a hen lays and a
    sheep regrows wool only on a day it ate, at a trough or from a hand. Eating is read at `Animal.setInLove`, the one
    hook both the trough and hand-feeding pass through, so only real meals count (a fed pen also breeds, as the trough
    already did). An unfed animal refuses the bucket with its own call and a puff, no text. Milk animals and pails are
    tags (`milked_when_fed`, `milking_pails`), so Meadow's wooden bucket, water buffalo and highland cattle join by
    data. Shearing stays vanilla; the gate is on regrowth.
15. **Forage in season, built (#2361).** Wild food plants carry Serene Seasons' season tags (greens spring, berries
    summer, nuts, roots and fruit autumn; defaults to adjust), checked by `tools/progression/check_forage.py`. A wild
    plant (tagged, not on farmland) stops outright out of season (`Seasons.onWildGrow`); farmed crops keep Serene
    Seasons' "grow slowly" until Ian decides otherwise (follow-up issue). Nut drops from nut-tree leaves follow Dynamic
    Trees' seasonal chance.
16. **Grow room LIT, built (#2382).** `GrowRoom` (rules) with one lamp per 16 floor columns and sky light under 10 as
    the sunless line (drafts). Grow lights are the `grow_lights` tag (glowstone, shroomlight, froglights, sea lantern,
    lit redstone lamp). A lit room is also Serene Seasons' greenhouse, so it grows out of season. Mushrooms, nether
    wart, fungi and cave vines (`crops/sunless`) never need lamps. Consequence, per Ian's "every place the sky fails":
    farmland crops in the Nether and Undergarden and under an opaque roof need a lit room. SEALED and FILTERED are
    written in the rule (they reuse the clean room) and wait for #2385.
17. **Grow clean, built (#2385).** A room that passes the clean room's SEALED and FILTERED tests
    (`GrowRoom.CLEAN_AIR`) is a clean greenhouse: smog neither slows its crops nor taints their food. Outside one, food
    dropped by a taintable crop (`#exile_core:crops/taintable`) where the chunk's pressure is past 0.25 carries a
    toxin load (`exile_core:toxins`): 6 mercury and 4 arsenic at full pressure, times the pressure, rounded up
    (drafts, in `loot_modifiers/grown_where.json`). Choices made: the load is whole units so few distinct stacks
    form; tainted stacks merge to the worse load and never into clean ones; seeds stay clean (only food drops are
    stamped); only a closed room that fails shows a ghost of what it lacks, so open fields in smog show nothing.
    Until #977 the metals split by these fixed amounts. The body, the tell and the cure stay #981's.
18. **Wild patches' harvest and farmed crops' seasons, built (#2390).** Out of its local season a static wild patch
    (seasonal tag, not year-round, and no random ticks: crops and bushes tick, so they stay `Seasons.onWildGrow`'s)
    drops no food. Food is what the pack's food table knows (`FoodStacks.food`) or `c:foods`; planting stock is
    `c:seeds` or any block item. Food that is not planting stock goes; food that is also planting stock (a wild carrot,
    an onion) is cut to one, so the patch still gives something to plant; seeds, straw and the patch itself stay.
    Farmed crops: most mods' jars already tag their crops; the pack adds where the jar is missing or disagrees with the
    real crop and the wild patch's season (in `datapacks/exile-progression`, with the other farmed crops): peanut
    summer and autumn (jar: spring only), sweet potato summer, ube autumn, garlic spring, lemongrass's base block spring
    and summer like its leaf and stalk; Cultural Delights' crops (its `#culturaldelights:seasons/*` tags no longer
    exist in its jar) cucumbers summer, eggplants summer and autumn, beans spring and summer; Trail and Tales' lantern
    fruit summer, crystal crabapple autumn; Goety Delight's ectoplasmic melon stem summer like the melon. Attached
    stems, kelp, End and Twilight Forest crops are on the check's seasonless list.
19. **Aged cheese and the larder's marks (#2362, #2363 item 3).** A wheel hangs on a larder hook in a net rather
    than a new shelf slot: one hook kind, one renderer, and the wheel's flat item sprite reads as a wheel in a net. It
    never gets Cured and pays no XP; with the Curing Chamber perk each 7 cool days from its first add a grade to its own
    stamp, up to two (the cut's numbers, no cure step: `Curing.agedCheeseGrades`). The tag
    `exile_core:ageable_cheese` holds Expanded Delight's two wheels and Brewin' and Chewin's scarlet wheel (kept at
    Act 4), all `required: false`. The readout is the look-at panel (Jade, `CuringJade`), icon first: each hook's cut
    icon and `days/next step`, green when cured; the swaying cut stays the in-world cue for "still curing".
20. **Curing chamber (#2374), Act 2.** A 5x5x4 room with a ceiling of nine chains, four hooks each (36 cuts, draft
    `Curing.CHAMBER_HOOKS_PER_CHAIN = 4`), the ridge-beam log as controller, the door kept. Act 2 because forming
    needs only a hammer (Act 0-1) and the issue's range starts at 2; the chains' iron sets it. No new climate: the
    chamber cures by the room it makes (read under the first chain), so a stone chamber in a cellar cures all year
    and a plank one in a summer field doesn't. Formed machines got a client hook, `FormedDressings`, to draw what
    they hold over their frame (the chamber's cuts; reusable for a kiln's glow).
21. **Pickling crock, built unbooted (#980).** No new block to craft: vinegar (`#exile_core:vinegar`, Cultural
    Delights' bottle from the keg) poured into an empty plain crock makes it a pickling crock, and breaking one gives
    the plain crock back. Brine is counted in pieces it covers: a bottle covers 4, a crock holds 16 of one kind (drafts,
    `Pickling.COVER`, `Pickling.CAPACITY`). The lid goes on by itself when the brine is used up or the crock is full,
    or with an empty hand; with the lid on, an empty hand takes the batch out once 3 sealed days have passed (draft
    `Pickling.DAYS`) or shows the time dial. Pickling works in any room (the vinegar keeps it, not the cold), which is
    its one job against the larder's cold cure. There is no lifting the lid early: breaking the crock gives the batch
    back as it went in, its batch day settled at a crock's rate. Out of the brine the batch is stamped through
    `Cooking.dishCooked` (Cooking XP, the cook's grade), keeps x6 (`Preservation.PICKLED`), is safe raw and at least
    a campfire-tier dish (`Pickling.pickled`, the cure's rule). Cucumbers come out as Cultural Delights' pickle and
    eggs as its pickled egg (`Pickling.BECOMES`); onions, cabbage and raw fish stay themselves, marked pickled
    (`#exile_core:picklable`). Consequences: the keg's pickle and pickled-egg recipes
    (`culturaldelights:aging/fermenting/{pickle,pickled_egg}`) become second routes; they stay as a `hook` (rule 9)
    until the crock is booted, then are cut by recipe rule. Vinegar's ledger row is Act 2 (paced: travel-cuisines)
    while the keg and its inputs (water, sugar, a brown mushroom) are Act 1; the default is to move vinegar to Act 1 so
    pickling is the Act 1 verb this document gives it.
22. **Saltpeter: the pink cure, proposed (#980).** Its one job: the longest keep, for meat only, on top of salt. A
    salted raw meat cut rubbed with saltpeter (`#c:dusts/saltpeter`) at the stump is marked `exile_core:nitre`; cured
    on the larder it keeps 16 times as long instead of 8 (draft `Curing.NITRE_KEEPS`). Fish takes no saltpeter.
    Built 2026-12-06 (#2455) as the default, still Ian's to cut: `hunt/pelt/NitreRecipe` (stump, recipe
    `nitre_curing`), the `exile_core:nitre` component, `Curing.curedShelf(raw, nitre)` read by `FoodStacks.shelf`, so
    the larder and the curing chamber both give it. Cutting it is one recipe file.
23. **Lye: no food job of its own.** Lye (potassium hydroxide, the leaching tub, #1120) keeps its job, soap. The
    pack has no olives, and the one pretzel is an Act 4 kitchen dish, so lye-cured olives and pretzels would be new
    content for no gap. Nixtamal is real chemistry with slaked lime (calcium hydroxide, also the leaching tub's, Act
    0), not lye: the lean form is one recipe change, Cultural Delights' corn dough taking slaked lime (masa). Built
    2026-12-06 as the default (#2457): `data/culturaldelights/recipe/corn_dough.json` in Exile Core adds
    `chemlib:calcium_hydroxide_dust` to the three corn and the water; deleting that file restores the plain dough. Neither preserves food, so #980's preserving verbs are salt, the cure and pickling (and
    saltpeter, if Ian takes 22).
24. **Farmed crops stop out of season (Ian's card, 2026-12-06, #2390 item 3).** Serene Seasons'
    `out_of_season_crop_behavior = 1` in `pack/config/sereneseasons/fertility.toml`: a farmed crop out of its season
    doesn't grow at all (it used to creep at 1/6). A lit grow room (#2382) or a glass greenhouse still grows it, so
    winter farming is a reason to build one. Wild plants already stopped (call 15).
