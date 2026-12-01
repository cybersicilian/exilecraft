# Design calls: mod wave 1201-c (Drop the Meat and Hexalia, 1 Dec 2026)

Ian listed both mods and said "extend, of course": each is added and its system reaches the pack's own content. This
file is kept apart from [DESIGN-CALLS.md](DESIGN-CALLS.md). Every call below is a default under the content rules, and
the line that names it can reverse it. Nothing was booted. In-world checks: [#1495](https://github.com/cybersicilian/exilecraft/issues/1495)
(meat) and [#1496](https://github.com/cybersicilian/exilecraft/issues/1496) (Hexalia).

## Drop the Meat: every animal is meat (food family, Act 0)

Drop the Meat 1.7.2 (Modrinth `dropthemeat`, NeoForge 1.21.1, MIT code with All Rights Reserved art) gives vanilla's
meatless animals a raw and cooked meat. It does this through `neoforge:add_table` loot modifiers keyed on each mob's
loot table, so it extends with data alone. Generator: `tools/progression/generators/_waves/fit_wave_1201_c_meat.py
--index DIR` (58 food.csv rows, 5 loot modifiers, 20 new loot tables, 17 cutting recipes, Core food rows, the food
matrix entry). Config: `pack/config/dropthemeat-common.toml`.

Its verb is **every animal you kill feeds you**.

1. **Vanilla stays Drop the Meat's own.** Each vanilla animal keeps its own meat, which cooks on a campfire, smoker or
   furnace. Acts follow the mob's act in `fauna.csv`: horse and wolf 0; fox, llama and dolphin 1; goat, camel and
   parrot 3; panda (bear meat) 5; strider 4.
2. **One mod per animal.** These drops are off, because another mod already owns the meat:
   - squid and glow squid: Ocean's Delight's tentacles;
   - frog: Crabber's Delight's frog legs;
   - polar bear: Garnished's polar bear meat.

   Golems are constructs, not meat. A snow golem is built from snow, so its nugget would be endless food (rule 5).
   Its iron golem meat and both golem nuggets are cut.
3. **No emeralds.** Every butcher trade is off (rule 8).
4. **The generic meats merge.** Its red, white and monster meats have no source upstream. Red meat merges into Alex's
   Mobs Delight's game cut, white meat into the fowl cut, and monster meat into rotten flesh. Rule 2: one generic
   meat each.
5. **The extension: butchery for every pack animal.** A player kills an animal whose drops hold no meat, and it drops
   the Alex's Mobs Delight cut for its kind, cooked if it burned. The cut is chosen from the animal's Systema class and
   order in Exile Core's taxonomy, so new mobs fit by their names alone:
   - birds: fowl cut;
   - reptiles and amphibians: reptile cut;
   - Carnivora: predator cut;
   - rodents, rabbits, moles, bats and armadillos: small game cut;
   - other mammals: game cut.

   It covers 56 animals today, listed in the `mechanic:dropthemeat:pack_butchery` row. Animals with a loot table get
   the cut through five loot modifiers, one per cut. Animals with none get a table of their own.
6. **What the extension leaves alone:**
   - Alex's Mobs and Alex's Caves animals belong to their Delights' butchery (food call, #575).
   - Vanilla animals have Drop the Meat's own tables.
   - Exile's own mobs keep the drops they have.
   - People are never meat: the Primates (Iron's mages, illagers, yetis), the Ribbits, the summons and the Butterflies
     peacemakers.
   - Also left out: the Minoshroom (a boss with its own feast), the quest ram, Ender Zoology's undead wither cat, and
     Meadow's wooly cow (it drops beef).
   - Critters and Companions and Hybrid Birds have no Systema rows yet, so their six meatless animals are placed by
     hand ([#1498](https://github.com/cybersicilian/exilecraft/issues/1498)).
7. **Into Farmer's Delight.** On the cutting board with a dagger, each species meat breaks into the kitchen's cut of its
   kind: 1 to 3 minced beef from red meats (horse, camel, sniffer and others), 2 mutton chops from goat, and 1 to 2
   chicken cuts from white meats (parrot, turtle, axolotl and others). That reaches every Farmer's Delight dish that
   takes them. Upstream's piglin porkchop already gives three bacon. Alex's Mobs Delight's cuts already break into
   small game cuts and fat.
8. **Calories** (`exile/foods/dropthemeat.json`): raw meat is 80 kcal per hunger point, cooked adds 120. Bat, bee and
   villager meat carry a higher raw-poison chance.
9. **Kept as upstream's joke:** villager and wandering-trader meat, and the villager nose, which cooks into a slime
   ball. Cut them if the townsfolk tone disagrees.

## Hexalia: herbcraft (magic family, Acts 0-4), and its brews on the Alchemy map

Hexalia 1.3.8.3 (Modrinth `hexalia`, MIT, NeoForge 1.21.1) is folk witchcraft. Wild herbs are ground at a mortar and
pestle, burnt in pairs at a censer for an area effect, and offered at a ritual table. The table grows enchanted
plants, makes the four element nodes, and runs celestial infusions and summonings. A small cauldron brews nine
"brews". Its recipes are data (`hexalia:mortar_and_pestle`, `natures_ritual`, `mutation`, `small_cauldron`). Its
censer pairs and brew effects are code.

Generators:

- `tools/progression/generators/_waves/fit_wave_1201_c_hexalia.py` writes the rules, the rewritten recipes, two
  biome modifiers, 67 magic.csv and 8 food.csv rows, Core food rows and the magic matrix entry.
- `mods/exile-core/tools/alchemy_hexalia.py` is the Alchemy roster's third wave. Run it through `gen_alchemy.py`.

Its verb is **herbcraft**: grind, burn in pairs, offer.

| Piece | Act | Verb / call |
| --- | --- | --- |
| Wild herbs (mandrake, sunfire tomato, chillberries, witchweed, spirit bloom, ghost fern, dreamshroom, siren kelp, lotus, celestial bloom, saltsprout) | 0 | Forage. Each is an Alchemy ingredient with its own path |
| Mortar and pestle | 0 | Grind herbs to powders and pastes; saltsprout to salt, which Almost Unified makes ChemLib's sodium chloride |
| Athame | 0 | The ritual knife: bleeds resin from dark oak, cottonwood and willow, cuts lotus, carves the brazier. Now the Exile Tinkers athame prefab, with all of Hexalia's gear (call 6) |
| Censer | 1 | Burn two herbs for an area effect where it stands (ten pairs) |
| Ritual table, nature rituals, mutavis | 1 | Offer for enchanted plants and the element nodes; mutavis turns one block into its kin |
| Rabbage | 1 | From the ritual table |
| Celestial infusion (celestial crystal, galeberries) | 4 | Takes glowstone and quartz, so it opens at the Nether |
| Cacofey | 3 | A jungle familiar, summoned and tamed |
| Cottonwood and willow woods, decor (shelf, herb jar, salt lamp, candle skulls, dreamcatcher) | 0 | Kept; Every Compat gives the woods their families |

1. **One brewing job: the Alchemy bench.** The small cauldron, its nine brews, the ladle and the rustic bottle are cut
   (rule 1). The brews' effects move onto the Alchemy map, keyed by the herbs that brewed them:
   - Arachnid draught: climb walls, poison-proof (`hexalia:arachnid_grace`);
   - Daybloom draught: sun-fed healing and speed;
   - Gravebloom draught: kills burst into moss and herbs;
   - Hollow silence draught: sculk can't hear you;
   - Slimewalker draught: land in a bounce.

   Five brews are not brought over, because a brew already does each (rule 2): Bloodlust (Brawn and Leech flasks),
   Siphon (Quarry's and Magnet draughts), Spikeskin (Bramble and Iron flasks), Homestead (the Homing draught at Act 9),
   Overfed (Core's calories).
2. **The salves merge too.** Mender's salve is the Mending and Life flasks' job. Brambleguard salve's effect becomes the
   **Briarward flask**: shrug off spells as well as blows, and stop bleeding.
3. **New brews only Hexalia's herbs reach.** Each has one verb no existing brew has:
   - **Siren's draught** (brine, Act 2): mine underwater at full speed;
   - **Bracing draught** (Act 3): blasts don't throw you;
   - **Reaper flask** (Act 3): every foe your sweep touches takes your full hit;
   - **Witchlight curse** (gravewater, Act 5): struck creatures glow through walls;
   - **Thorn oil** (Act 2): hits make foes bleed, the undead and poison-proof too.

   Lotus, dreamshroom and galeberries key no brew of their own. They are roads to brews that exist (rule 13). The
   roster goes from 165 to 176 brews and from 98 to 111 ingredients. No shipped node moved: the generator now places
   every earlier node first, and the new wave settles around them (`SETTLED` in `gen_alchemy.py`).
4. **Chemistry feeds the element nodes.** Each of the ritual table's four element nodes takes the Chemist's lab salt of
   its element as an extra offering. All four salts are made at Act 0, so the nodes sit at Act 1, with the table.

   | Node | Salt | Element and source |
   | --- | --- | --- |
   | Fire | `chemlib:sulfur_dust` | Sulfur: brimstone, roasted from pyrite |
   | Water | `chemlib:sodium_chloride_dust` | Sodium: the salt pan's salt (`exile_core:sea_salt` is only the hidden fallback) |
   | Air | `exile_core:saltpeter` | Nitrogen: air is four-fifths nitrogen |
   | Earth | `chemlib:calcium_oxide_dust` | Calcium: quicklime |
5. **One mod per plant and animal.** Herbal Brews owns lavender, so Hexalia's lavender worldgen is off and its lavender
   is cut. Butterflies owns the silk moth, so Hexalia's silk moth spawning and summoning ritual are off. Its silk
   fiber, silkworm, nesting block, cocoon and bottled moth are cut. The cobweb and silk idol take `butterflies:silk`.
6. **Gear: all twenty pieces are Tinkers prefabs (Ian, 1 Dec 2026, [#1497](https://github.com/cybersicilian/exilecraft/issues/1497)).**
   Ian's word: every Hexalia piece becomes a Tinkers prefab, even where a free Tinkers build overlaps. That overrides
   the first pass, which kept only the athame and cut the rest to free builds. Each piece is a real Tinkers item
   (`exile_tinkers:<id>`, registered in `prefab/Prefabs`). It is graded, takes modifiers and is repaired with its
   materials. It has fewer slots than a free build:
   - tools: 2 upgrades and no ability;
   - the bow: 1 upgrade;
   - armour: 2 defence and 1 upgrade, as the fur prefab has.

   It is built on the assembly bench from a prefab plan: the base tool's parts, plus Hexalia's own inputs as fittings
   (nodes, herbs, Butterflies' silk). Its born traits carry Hexalia's gimmick. Tinkers' own modifiers are used where
   one fits; only four traits are new.

   Each piece draws as Hexalia drew it. Tools use Hexalia's item models. Armour wears Hexalia's GeckoLib models as a
   look (`Looks.wornAs` and `look/client/ItemModelLooks`, which draws any mod's armour item through its own client
   extensions) and falls back to Tinkers plate when Hexalia is absent. Hexalia's own pieces are hidden, their recipes
   removed, and their ledger rows merged into the prefabs. Data: `mods/exile-tinkers/tools/gen_hexalia_prefabs.py`.

   | Piece | Tinkers base | Born traits (gimmick) | Slots | Act | Built from |
   | --- | --- | --- | --- | --- | --- |
   | Athame | Dagger | **Ritual Edge** (new: bleed resin, cut lotus, sneak-carve the brazier); off-hand attack | 2 upgrades | 0 | Blade, handle, a wild herb |
   | Briar sickle | Kama | Tilling, shears, harvest, **Expanded** (a wider swathe) | 2 upgrades | 1 | Kama parts, earth node, rabbage |
   | Kelpweave blade | Sword | **Tide Lunge** (new: a riptide lunge in water or rain; mends while wet) | 2 upgrades | 1 | Sword parts, water node, siren paste, siren kelp |
   | Cinderhew | Hand axe | Stripping, **Fiery**, **Throwing** | 2 upgrades | 1 | Hand axe parts, fire node, sunfire tomato, tree resin |
   | Rootshaper pickaxe | Pickadze | Pathing, **Expanded** (pick and shovel, 3x3) | 2 upgrades | 1 | Pickadze parts, earth node, dream paste, tree resin |
   | Thornbow | Longbow | **Thornshot** (new, data: no arrows; shots bleed, `hexalia:bleeding` 6 s) | 1 upgrade | 1 | Longbow parts, earth node, rabbage, witchweed |
   | Bogshade boots | Plate boots | **Depth Strider**, **Soul Speed** | 2 defence, 1 upgrade | 1 | Plating, maille, water node, kelp, silk |
   | Ghostveil | Plate chestplate | **Veiled** (new: mobs notice you at 2/5 of their range in any light; `Shrouded`'s visibility hook) | 2 defence, 1 upgrade | 1 | Plating, maille, two ghost ferns, silk |
   | Bloomwrap hat, robes, leggings, boots | Plate armour | **Thorns**, **Knockback Resistance** | 2 defence, 1 upgrade | 1 | Plating, maille, earth node, moss, rabbage, silk |
   | Silkweave hood, mantle, bindings, footwraps | Plate armour | **Magic Protection** (the spellward cloth) | 2 defence, 1 upgrade | 1 | Plating, maille, two silk, wool |
   | Moonweave hood, mantle, bindings, footwraps | Plate armour | Magic Protection, **Moonwoven** (new: with all four worn, brews last 1.5 times as long) | 2 defence, 1 upgrade | 4 | Plating, maille, celestial crystal, phantom membrane, silk |

   Moonwoven is read by Exile Core: `AlchemyEffects.wornLasting` multiplies a brew's lasting when every armour slot
   holds an `#exile_core:lengthens_brews` piece. That tag holds the Moonweave prefabs. This answers
   [#1504](https://github.com/cybersicilian/exilecraft/issues/1504) on both counts: the Moonweave set is a prefab, and
   Hexalia's armour models are looks. Nothing used Hexalia's gear as an ingredient, so no recipe needed rewriting.
   In-world check: [#1505](https://github.com/cybersicilian/exilecraft/issues/1505).
7. **Open, for #1496:** the idols against Weather2, the accessories against the accessories family, and whether the
   mutations leak anything early.
8. **Systema:** the Cacofey and the silk moth need species rows (#1498).
