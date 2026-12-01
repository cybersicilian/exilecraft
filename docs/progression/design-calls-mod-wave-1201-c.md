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
| Athame | 0 | The ritual knife: bleeds resin from dark oak, cottonwood and willow, cuts lotus, carves the brazier. Now the Exile Tinkers athame prefab (call 6) |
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
   | Water | `exile_core:sea_salt` | Sodium: from the salt pan |
   | Air | `exile_core:saltpeter` | Nitrogen: air is four-fifths nitrogen |
   | Earth | `chemlib:calcium_oxide_dust` | Calcium: quicklime |
5. **One mod per plant and animal.** Herbal Brews owns lavender, so Hexalia's lavender worldgen is off and its lavender
   is cut. Butterflies owns the silk moth, so Hexalia's silk moth spawning and summoning ritual are off. Its silk
   fiber, silkworm, nesting block, cocoon and bottled moth are cut. The cobweb and silk idol take `butterflies:silk`.
6. **Gear: Tinkers prefabs (Ian, 1 Dec 2026, [#1497](https://github.com/cybersicilian/exilecraft/issues/1497)).**
   Hexalia's weapons, tools and armour come in as prefabs (rule 6, DESIGN-CALLS gear call 10, #1007). A prefab stays only
   for a verb no free Tinkers build has. So each piece was held to the Tinkers modifiers that already exist, and only
   the athame passed. Every Hexalia piece is hidden and its recipe removed (`recipe_rules/hexalia.json`). Its ledger
   row names what replaces it.

   | Piece | Call | Tinkers base and born trait | Act | Verb, or why it went |
   | --- | --- | --- | --- | --- |
   | Athame | **Prefab** `exile_tinkers:athame` | Dagger form (small blade, tool handle), born with **Ritual Edge**; 2 upgrade slots, no ability slot; keeps the dagger's off-hand attack | 0 | Herbcraft's cutting: bleeds tree resin from dark oak, cottonwood and willow (the log is stripped), cuts lotus blossoms, and, sneaking, carves planks into the ritual brazier. 1 durability a cut. Built on the assembly bench (a crafting stump at Act 0) from a small blade, a tool handle and one wild herb (`#hexalia:herbs`), Smithing |
   | Briar sickle | Cut | Kama | - | Shears and clears plants in an area: the kama does it |
   | Kelpweave blade | Cut | Javelin with Riptide | - | Its riptide lunge in water or rain is the javelin's Riptide; mending when wet is a number |
   | Cinderhew | Cut | Throwing axe with Fiery | - | A thrown axe that burns: both exist |
   | Rootshaper pickaxe | Cut | Pickadze with Expanded, and FTB Ultimine | - | Pick and shovel in one with a 3x3 mode |
   | Thornbow | Cut | Longbow with Crystalshot and Serrated | - | Arrowless shots that bleed: amethyst's Crystalshot and the shark tooth's Serrated do both, on any bow |
   | Bogshade boots | Cut | Plate boots with Depth Strider and Soul Speed | - | Full stride through shallow water and soul sand |
   | Ghostveil | Cut | Exile Core's Sight and the Rogue's Stealth | - | Mobs lose you at range. Going unseen is the stealth system's job, the reason the gleaner's cowl was cut |
   | Bloomwrap set (4) | Cut | Plate armour with Thorns and Knockback Resistance | - | Reflects 15% of a blow, 20% less knockback: numbers |
   | Silkweave set (4) | Cut | The robe prefab's Spellward (#1007); Magic Protection | - | Magic resistance only |
   | Moonweave set (4) | Cut | The robe prefab's Spellward; the brewer's lasting (#744) | - | Magic resistance and full-set brews 1.5 times as long. Both are numbers: a skilled brewer already lengthens brews |

   The athame needs code: Ritual Edge is a static modifier (`modifier/RitualEdgeModifier`). Prefab tools register
   beside the armour sets (`prefab/Prefabs.TOOLS`). The athame has the same data files as any prefab: a tool
   definition, a prefab plan, Tinkers' dagger model and tags. Nothing used Hexalia's athame as an ingredient, so no
   recipe needed rewriting. It draws with Tinkers' dagger art, not Hexalia's athame sprite. In-world check: [#1505](https://github.com/cybersicilian/exilecraft/issues/1505).

   **Ian may reverse:** the Moonweave set is the closest case. Its full-set longer brews are the only gear that touches
   the Alchemy map. It was cut because it is a number. If he wants it as the alchemist's set, it would be a prefab
   born with a trait that lengthens brews drunk while it is worn ([#1504](https://github.com/cybersicilian/exilecraft/issues/1504)).
   Hexalia's armour models as looks for Tinkers armour are in the same issue.
7. **Open, for #1496:** the idols against Weather2, the accessories against the accessories family, and whether the
   mutations leak anything early.
8. **Systema:** the Cacofey and the silk moth need species rows (#1498).
