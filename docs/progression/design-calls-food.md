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
