# Design calls: ingredient roles (2026-12-01)

Ian: "things like slime balls should also have a few corollary alternatives - congealed blood from blood magic, rice
balls, dough, glue made from horse hooves, etc.", then "I'd like you to identify more opportunities to have
alternative recipes for flavor, balance, and alternative accomplishment of routes." Umbrella
[#1631](https://github.com/cybersicilian/exilecraft/issues/1631). Each call took the sensible default (rule 10); Ian
can overturn any of them.

## The mechanism

An item often does more than one job. A slime ball glues a lead, sets a jello, bounces a slime block and is Tinkers'
earth slime. Only some of those jobs have honest stand-ins (dough glues; dough does not bounce). So the pack names the
**job**, not the item: an **ingredient role** is a tag holding the original and its alternatives, plus the list of
recipes where the item does that job.

- Data: `data/<ns>/exile/ingredient_roles/<role>.json` holds `role` (the tag), `stands_for` (items and `#tags` the
  role replaces), `recipes` (ids or globs, read as recipe rules read them, or `*`) and an optional `except`.
- Exile Core's `crafting/IngredientRoles` points each matching slot at the role tag after recipes load, in the same
  pass as the cut-part swaps (`IngredientSwaps`). A slot matches when it asks only for a `stands_for` item or is
  exactly a `stands_for` tag. EMI shows the role tag, so a player sees every road on the recipe.
- `tools/progression/check_roles.py` prints each role's members and how many slots each pattern takes, and
  `regen.sh --check` fails when a pattern re-points no live recipe, a recipe named by its exact id has no such slot (a
  mod renamed it) or only one ingredient (#1624), a covered recipe would turn a stand-in back into the original (add
  it to `except`), or the tag lacks what it stands for. Under a glob, one-ingredient recipes are printed as notes.
- The role tag always holds the original, so a role only adds roads; it never breaks a recipe.

**Call 1. Allowlist, not every slot.** A role lists its recipes instead of replacing the item everywhere (the swap
table's way for cut parts). Why: the same item does other jobs elsewhere, and a new mod's recipe should not silently
accept dough where it meant bounce. The cost is that a new mod's glue recipe needs its id added; the checker keeps the
list honest. The exception: when nearly every use of an item is the one job (string ties, honeycomb waxes, a feather
fletches), the role takes `*` and an `except` list names the other jobs instead, because a 267-line allowlist would
hide the eight recipes that matter.

**Call 2. Roads, not tiers.** Members of a role differ by where they come from (a lens: fight, kitchen, husbandry,
blood magic, forage), not by numbers. A material that exists only to be another road (hide glue, congealed blood) has
that road as its signature (material-roles.md, "Shared roles, on purpose").

## Workshop Materials

Check matching workshop IDs and compare independent machines by output. An envelope made by a deployer takes a different number of rods than one made by hand. Both accept the same wood.
See [Pack Materials and Progression](pack-materials.md) for the effective recipe check.

| Role | Fits | Keep Separate |
| --- | --- | --- |
| `#c:rods/wooden` | Signposts, rails, roofs, furniture, frames and instrument parts | Stick storage and fuel |
| `#c:leathers` | Bellows, gloves, pouches, book covers, instrument skins and frames | Drying and bonded leather production |
| `#exile_core:writing_surfaces` | Labels, plans, charts, seed catalogues and storehouse records | Wrappers, compressed paper and insulation |

Waxwing Pinions, Honey Bombs and Beenades take comb wax. `#exile_core:comb_wax` accepts pressed Beeswax and the Thrummother’s Amberwax.
Ordinary candle recipes still use their own wax rules.

## Binders and gelling agents (built, #1631)

| Role | Recipes (live) | Members |
| --- | --- | --- |
| `#exile_core:binders` | Leads (3), Create's sticker, super glue and sticky piston, the frogport (2), sealant except wheat dough, chalk box, packing tape, Tinkers' book, Tide's 33 bobbers, Garnished's 17 mastic resins, the plunger launcher | slime balls (`#c:slime_balls`, `#c:slimeballs`), dough (`#c:foods/dough`), both rice balls, steamed sticky rice, honey bottle, pewen sap, hide glue, congealed blood |
| `#exile_core:gelling_agents` | 35: Fruits Delight's 22 jellos, Twilight Delight's 8 jellies, Goety Delight's two jellies and pudding, hemolymph jelly, marshmallow | slime balls, hide glue |

Left slime-only: the slime block, bouncy cube, bounce glyph, grapple and tidal foci, Tinkers' earth slime (congealed
block, melting, material, overslime, embellishment), magma cream, slime drops and wafers, slime magic (Botania's rune
of summer and slime in a bottle, Goety's shackles and rituals), the lime dye from slime, and food that is slime
(slime ball meal, putrid stew).

**Call 3. Hide glue from hooves.** Horses, donkeys, mules, cattle, goats and the pack's deer, bison, buffalo, moose,
zebra, gazelle, reindeer and giraffe drop one or two hooves (`#exile_core:drops_hooves`, a `mantle:add_entry`
modifier like rawhide's). Two hooves and a bone boil to three hide glue in the cooking pot (Act 1). Hide glue is
gelatin, so it also sets jellies (calf's-foot jelly is the precedent). Why the pot: the carpenter's glue pot
([#1187](https://github.com/cybersicilian/exilecraft/issues/1187)) isn't built; when it is, it can take this recipe.

**Call 4. Congealed blood at the Ara Vitae.** Tier 1, 500 LP set on salt makes two (Act 5; blood tofu is blood set
with salt). Why the altar: Ian named blood magic, and it gives the blood mage a road to glue that costs life rather
than slime hunts.

**Call 5. Dough and rice from the kitchen.** The one dough (`#c:foods/dough`: Create's, and Cultural Delights' corn
masa) is the Act 0 road: wheat paste is the oldest glue. Rice balls and steamed sticky rice are the paddy's road (Act
2; sticky-rice mortar). Kaleidoscope's qingtuan (a slime ball steamed) stays slime: Core can't yet re-point a
one-ingredient recipe ([#1624](https://github.com/cybersicilian/exilecraft/issues/1624)), and the checker flags any role
that tries.

**Call 6. Pewen sap joins as a forage road** (Alex's Caves, Act 2). Resin glue is older than any of the others. Pine
resin stays cut (only turpentine used it).

**Call 7. Slime balls stay worth hunting.** Every binder recipe still takes slime, and slime keeps its own verbs
(bounce, overslime, slime magic, magma cream). Making glue cheaper at Act 0 changes nothing that gates: the Create
parts that take glue are gated by their andesite and brass, leads by husbandry.

**Call 7a. Honey is a binder too.** A honey bottle joins `#exile_core:binders` (Botania's lens glue and Chisels &
Bits' sealant already take honey and slime alike). The crafting grid hands the bottle back.

Sealant uses the same binder group with wheat dough removed. Honey and wheat dough already make a
sweet bun. Both lead patterns and the bound book keep their binder alternatives in the Mechanical Crafter.
See [Regional Supplies](variant-supplies.md) for the powered recipe and overlap checks.

## Cordage, wax and feathers (built, #1631)

These take `*` with an `except` list (Call 1). Counts are live recipes in the content index on 2026-12-01.

| Role | Re-points | Except (another job) | Members |
| --- | --- | --- | --- |
| `#exile_core:cordage` | 267 recipes, 280 string and `#c:strings` slots: leads, rope, nets, buntings, lights, bags, saddles, the candle's wick, mesh fences, bound cardboard, Goety's fabrics, MineTorio's wires | wool from string, cobwebs, Botania's mana string and rune of air, Tinkers' string material and the string tool binding, graphite fibre | string, plant cordage (`exile_tinkers:cordage`), twistytwig |
| `#c:wax` | 165 recipes: waxed copper, bronze, corundum and pantograph parts, candle holders, the keg, Tinkers' blunted, the cheese-wheel coat | hives, apiaries, the beeshelf, the robo-bee, the honeycomb block, honey agglomeratio, palm bars, Apothic's cobweb | honeycomb, tallow, beeswax, wicked wax |
| `#c:feathers` | 40 recipes: quills, books, brushes, cushions, lures, the arrow, air reagents (Ars glyphs, Botania's rune of air) | the feather block (it uncrafts to feathers) | feather, raven, emu, roadrunner, penguin and Ignathos feathers |

**Call 8. Cordage takes every string that ties.** `#exile_core:cordage` already held plant cordage for the bow drill,
stakes and basket; it now answers every string slot except where string is silk, wool or Tinkers' string material.
Steam 'n' Rails' 16 conductor caps stay string until #1624 (one-ingredient sequenced assembly).

**Call 9. One wax.** `#c:wax` is the wax tag (honeycomb, beeswax, tallow, wicked wax), and Immersive Weathering's
`#immersive_weathering:wax` includes it, so its 36 iron-waxing recipes take any wax too. Fat renders to tallow in a
furnace or over a campfire, so butchery (boar, mammoth, whale) reaches wax as well as pigs. Right-click waxing in the
world is code (`HoneycombItem`) and stays honeycomb.

**Call 10. Any bird's feather.** Emu, roadrunner, penguin and Ignathos feathers join `#c:feathers`. Two of them had no
use at all (rule 11). Tinkers' feather material stays chicken until #1624.

**Call 11. White phosphorus burns phosphorus.** Superb Warfare's WP mortar shell and WP warhead took blaze powder; they
take `#c:dusts/phosphorus` now ("element names are real chemistry"). Both stay Act 4 by their steel.

**Call 12. Maple syrup boils down to sugar,** two to a bottle (honey gives three). Autumnity's syrup had one topping
job; now the maple grove is a sugar road like the hive.

## The survey: where else an item does a job others could

Every high-demand ingredient was read for "does it do one job here, and does the pack have another honest road to it"
(2026-12-01). What it found and what became of each:

| Item, job | Call |
| --- | --- |
| Slime ball: glue, gel | Built (binders, gelling agents) |
| String: tie, bind | Built (cordage) |
| Honeycomb: wax | Built (wax) |
| Feather: fletch, quill | Built (feathers) |
| Blaze powder in WP rounds | Built (phosphorus) |
| Sugar: sweeten | Built (maple syrup to sugar; sweeteners, Ian) |
| Glowstone dust: light | Built (luminants, Ian); the lights ledger at Acts 1-3 ([#1675](https://github.com/cybersicilian/exilecraft/issues/1675)) |
| Blaze rod and powder, ghast tear, nether wart, echo shard | Built (Ian): fire rods, fire reagents, the Ara Vitae's tear, ergot, Goety's brazier |
| Shulker shell | Left: fix the end fluid cannon's act instead ([#1652](https://github.com/cybersicilian/exilecraft/issues/1652)) |
| Paper: write on | Built (parchment, Ian) |
| Book, bowl, glass bottle | Left: the second road is upstream (three bindings, clay), and returned containers would launder |
| Gunpowder | Left: creeper, zinc washing and the chemistry mixer already |
| Snowball, ice | Left: Act 0 and cheap; coolers should test temperature, not take a tag |
| Ender pearl, phantom membrane, prismarine | Left: second roads exist |
| Dragon's breath, nether star | Left: boss drops are the hard locks (rule 12) |

Found on the way, filed: cooking-oil tags and the two fish oils
([#1650](https://github.com/cybersicilian/exilecraft/issues/1650)), the two saltpeters
([#1651](https://github.com/cybersicilian/exilecraft/issues/1651)), and recipes ledgered before their reagent's act
([#1652](https://github.com/cybersicilian/exilecraft/issues/1652)).

The two saltpeters (#1651) took option (a): `exile_core:saltpeter` and its gunpowder-and-bone-meal recipe are gone,
and ChemLib's potassium nitrate dust is the one item in `#c:dusts/saltpeter`. Its Act 0 source is the Chemist's lab
nitre bed (`exile_core:lab/saltpeter`: two night soil and a potash in the leaching tub over a fire); TFMG's crushing of
dirt stays the Act 1 road. The cauldron's 45-degree turn, the element chart's nitrogen and Hexalia's air node read it.

## Ian's answers ([#1666](https://github.com/cybersicilian/exilecraft/issues/1666), 2026-12-01)

Ian took every road the survey offered, including those across a gate: lights without glowstone, a second road to
blaze rods and powder, ghast tears, nether wart and echo shards, and the three new roads (sweeteners, parchment, agar).

| Role | Re-points | Except | Members (road, act) |
| --- | --- | --- | --- |
| `#exile_core:luminants` | 85 lighting recipes (allowlist: Macaw's lights, string lights, Quark lamps, fairy lights, glimmering flowers, lumen paintballs, glow foci) | everything else: the glowstone block, AE2 parts, foci, food; Design n' Decor's frontlights already take glowstone, prismarine or a blaze rod in one slot, which Core leaves alone | glowstone dust (Nether, 4), phosphorus dust (the retort, 2), glow ink (glow squids, 1) |
| `#exile_core:fire_reagents` | 38 blaze-powder recipes: hellshelves, tomes, the heating cask, fire charges, magma cream, flares, fiery foods | eyes of ender (the Sealed Gate finder stays Act 4) | blaze powder (4), fire essence (Ars, mana pool over magma, 3) |
| `#exile_core:fire_rods` | 115 blaze-rod recipes: Rails' 68 boilers, Ars glyphs, Apothic tomes, Goety foci | grinding a rod to powder, the blaze trophy | blaze rod (Nether fortresses, 4), scorchsteel ingot (the Foundry Keeper, 4) |
| `#exile_core:brewing_fungi` | 17 recipes: Brewin's ferments, stews, Goety's rituals and warts | the wart block, red nether bricks, compressed sacks, nether agglomeratio | nether wart (fortress gardens, 4), ergot (ripe wheat, 0) |
| `#exile_core:sweeteners` | 364 sugar recipes | speed reagents, chemistry, sugar as material, brown sugar's own recipes | sugar, honey droplet (apiary, 2), brown sugar |
| `#exile_core:writing_surfaces` | 261 recipes: scrolls, maps, books, blueprints, charters, ID cards, filters, calendars | paper as material (lanterns, wrappers, walls) is outside the allowlist | paper, parchment (raw hide and slaked lime, 0) |
| `#exile_core:gelling_agents` | (above) | | adds agar (three kelp in the cooking pot, 1) |

**Call 13. Lights take any luminant.** Phosphorus is the chemistry road, glow ink the sea's. The glowstone block stays
glowstone (dust to block to dust would launder the Nether). The tooling applies roles and swaps as Core does
(`tools/progression/ingredient_rewrite.py`, read by `world.load` and `act_audit.py`,
[#1675](https://github.com/cybersicilian/exilecraft/issues/1675)), so the lights ledger at the act their earliest luminant
allows: Macaw's lights, string lights and garlands, fairy lights, Alpine Whispers' baubles and glimmering flowers at Act 1
(glow ink); glimmering livingwood, floating flowers, the illumination upgrade, Bits 'n Bobs' lightbulb and headlamp and
the tracer tip at Act 3, where their other inputs open. The Create Additions exit sign keeps Act 4: it runs on that
network. Design n' Decor's frontlights are off the list: their glowstone shares one slot with prismarine and a blaze rod,
which Core leaves alone ([#1652](https://github.com/cybersicilian/exilecraft/issues/1652) places them).

**Call 14. Two fire roads, split by job.** Powder kindles and heats; fire essence (Act 3, magic) stands in. Rods are
heating elements and focus cores; scorchsteel from the Foundry Keeper stands in, so the road is the overworld boss of
the same act, not an earlier one. Eyes of ender stay blaze powder: they find the Sealed Gate, Act 4's way forward.

**Call 15. The blood mage weeps ghast tears.** The Ara Vitae, tier 2, turns a phantom membrane into a ghast tear for
2,000 LP (Act 5). It makes the real item, so all 26 uses take it with no role.

**Call 16. Ergot for wart.** Ripe wheat drops ergot one harvest in 25 (`exile_core:ergot` loot modifier). It is the
brewing fungus of folk medicine and the poisoner's grain: it stands in wherever wart is brewed, fermented or cooked.

**Call 17. Goety's brazier makes echo shards from Act 5.** Its recipe took a sculk sensor (Act 6), which made it no
road at all; a goat horn (Act 3) carries the echo instead. Echo shards now open at Act 5 (Ian accepted that the
Warden's act loses some of its material).

**Call 18. Parchment and agar.** Parchment is a raw hide and slaked lime, three sheets (the lime road of the Chemist's
lab). Agar is three kelp boiled in the pot, two bars. Both are new Exile Core items with one role each.
