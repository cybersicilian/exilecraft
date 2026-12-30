# Accessories

Terraria-style accessories: many of them, worth hunting, worn in generic slots, rolling Apotheosis affixes, and
joined by combinations (Ian, 28 and 29 Nov 2026; design document, Accessories). This is how the pack does it and how
to add to it.

## Slots

| Slot | Holds | Size |
| --- | --- | --- |
| Accessory pool (`curio`) | any accessory of any mod but wings, packs, ammo and shields (Ian, 2026-11-30): rings, necklaces, belts, charms, hats, gloves, shoes, goggles, the atlas, Tide's gauges, the Aether's gloves and pendants | 3, growing to 6 (the Seal Harness adds 1, #3455; the implant frame adds 2, #2968; Mantlefolk have all 6) |
| Back (`back`) | one backpack, or wings (the elytra, or a pair from [the catalogue](accessories-catalogue.md)), or a jetpack: fly or carry. The Paraglider and grappling hooks are held, not worn | 1 |
| Spellbook (`spellbook`) | Iron's spell book (its casting reads only this slot) | 1 |
| Armour (head, chest, legs, feet) | any `ArmorItem` (including Tinkers' armour), wearable skulls and `#exile_core:worn_as_armor` | 4 |
| Arrows (`ammo`) | arrows and rockets, drawn by bows and crossbows after a hand and before the bag | 1, growing to 3 |
| Bullets (`bullets`) | rounds, drawn by guns | 1, growing to 3 |
| Shield (`shield`) | any item that blocks as a shield; raised as if held (below) | 1 |
| Ore bag (`ore_bag`) | ore and raw ore only (`#curios:ore_bag`) | 0; perks open it (Exploration's Core Samples: 1) |
| Hod (`hod`) | building blocks only (`#curios:hod`: planks, logs, stone, bricks, glass, slabs, stairs, walls...) | 0; perks open it (Construction's Rubble Fill and Dry Stone: 1 each) |

**Single-kind slots (#265).** The ore bag and the hod are carried slots outside the bag that take one kind of thing.
A perk opens them by a grant in its skill table, `"grants": {"kind_slot.<slot>": n}`; a player has as many as their
perks grant, up to a row (exile-rules `SingleKind`). Each slot type is size 0 in `data/exile_core/curios/slots/`, given
to players by `entities/kind_slots.json`, and takes only its `#curios:<slot>` tag. Picked-up items top up a kind slot
already holding the same item, as the ammo slots do; an empty one never fills itself. A new kind is its slot file, tag,
lang line and grants, plus its name in `SingleKind.SLOTS` (the only-these list below). Code: Exile Core
`inventory/KindSlots`, `compat/curios/CuriosKindSlots`.
The hod's tag (#2803) also takes Chipped's looks of every building block it takes (`#chipped:<group>`), the pack's
own Chipped groups (`#chipped:exile/stone/*`, paths, pavings, concrete), and the pack mods' stones, which each mod adds
in its own `data/curios/tags/item/hod.json` (exile_frontier's Foundry and forge stone, exile_wilderness's chalk and
petrified wood). A new stone group adds its line there. Shift-click from the bag puts a stack in an open kind slot
that takes it, before the bag's other rows, and back out again (`ExileInventoryMenu.equip`).

**Disguises (#3796).** Drag a Simple Hats hat to the head vanity slot or Shift-click it with that slot free.
Grandma Disguise, Disguise and Gnome Disguise all show over a helmet. Use the eye on the head row to hide or show
them. The hat tag feeds `#exile_core:vanity_head`, keeping bags, scraps and stands out. A hat takes no accessory slot.
The Wicked Mask from Species goes in the helmet slot itself. Its imprinted disguise works there and gives no armour.

**Other wearables (#3805).** Wear mob heads, carved pumpkins, the Dodo Translator and Pressure Goggles in
the helmet slot. The Life Preserver goes in the leggings slot and the Monarch Elytra in the chest slot.
Hover over special equipment to see its slot. Tiny Cactus and Dangling Date Leaves go in head vanity.
Right-click clothing to wear it and return the previous outfit piece to your hand.

Coins are not a slot: they live in the purse beside the slots.

**Only these (Ian, 2026-11-30).** A player has the slot kinds above and no others (`Accessories.PLAYER_SLOTS` in
exile-rules), whichever mod adds more: the Accessories mod's own twelve kinds (hat, face, necklace, ring, wrist, belt,
anklet, shoes, charm and the rest), the Aether's, Neo Vitae's sentient armour sockets, and any Curios kind its
compatibility layer carries over. Exile Compat filters the player's slot map as Accessories hands it out
(`accessories.PlayerSlots`, patch `ACCESSORIES_PLAYER_SLOTS`), so a new mod's kinds never reach the player. Mobs keep
theirs.

**The worn shield.** With nothing in the off hand, holding use raises the worn shield as if it were held, once the main
hand has passed on the use (eating, placing, drawing a bow and opening things come first). It is drawn into the off
hand for the block and goes back to its slot when the block ends; it is the same stack, so durability and axe
cooldowns are the held shield's (`gear/WornShield`, `compat/curios/CuriosShield`).

- An item fits the pool when any mod makes it for any slot kind except those kept apart (`Accessories.APART`: back,
  arrows, bullets, shield, spellbook, the hidden parts slot, Neo Vitae's armour sockets), and it
  doesn't block as a shield. Two sources say what an item is made for: its Curios tags (`compat/CuriosPool`), and
  Accessories' own rules for every kind it knows (Exile Compat's `accessories.PoolKinds`), which is how the Aether's
  gloves, pendants, rings, capes and shield of repulsion, and items tagged only for Accessories' kinds (Artifacts, Let's
  Do), reach the pool now their own slots are cut. No retagging is needed for a new mod.
  `#exile_core:accessories` adds an item; `#exile_core:not_accessories` keeps one out.
- Items whose mods find them in any worn slot work from the pool: the atlas (`world/atlas/AtlasCurios`, its own `atlas`
  slot cut) and Tide's informational gauges (its `informational` slot cut). The spellbook keeps its own slot because its mod
  reads only that one.
- The per-kind slots mods give the player are taken off by data that `tools/accessories/gen_slots.py` writes into
  `datapacks/exile-progression/data/<mod>/curios/entities/`. Mobs keep theirs (Artifacts' zombies still wear
  artifacts). Run `python3 tools/accessories/gen_slots.py --mods DIR --check` against a full set of
  hash-matched server pins before regenerating. A trimmed release omits some development providers.
  Check its retained overrides separately. Extra jars passed with `--jar` need independent verification.
- Some mods give an accessory's stats only in the slot it was made for (Iron's rings only in `ring`). In the pool it
  also gets what it would give in its own kind of slot (`compat/CuriosPool`), so nothing is lost by the move.
- Using Create's goggles puts them in a free pool slot. When an effect checks a particular armour slot,
  add the item to `#exile_core:worn_as_armor`. The item's own equip rule still decides which slot accepts it.
- With the full pack loaded, `CuriosAccessoryGameTest.obtainableWearablesHaveAWorkingSlot` checks enabled,
  uncut default stacks against the empty survival menu. `AccessoryGameTest` covers equipment shift-click
  and the clothing use event. Check component-specific variants and visible effects in play.

## Choosing movement accessories

| Situation | Wear | Effect |
| --- | --- | --- |
| Sprint on ordinary ground | Running Shoes | 15% sprint bonus and half a block more step height |
| Cross snow | Snowshoes | 30% more speed on snow and support on powder |
| Travel over ice | Ice Skates | 20% more speed on ice |
| Stop on ice | Steadfast Spikes | Grip on ice and resistance to knockback |
| Jump higher | Bunny Hoppers | 40% more jump strength |
| Change course in the air | Bottled Gust | A second jump and two extra blocks of safe fall distance. The drop so far counts at takeoff |
| Descend a cliff | Lucky Horseshoe | Prevents fall damage |

Skyhopper Boots combine both jumps in one slot. The jumping aids give the same landing allowance
together as Bottled Gust alone. An Upturn Globe reverses gravity. Taunting Knuckles draw attackers
and Carrion Musk helps shed their attention. The Wolf-Night Charm grants night bonuses and a wolf
appearance. Werewolf progression stays with the faction.

Check level and downhill jumps, deliberate late jumps, fusion, removal, login and old combinations.
Try a single pool slot first. Compare snow and ice while sprinting with and without a road bonus.

## Affixes

Accessories are an Apotheosis loot category, `exile_tinkers:accessory` (`mods/exile-tinkers/.../bridge/AccessoryCategory`):
every item that fits the pool, plus `#exile_tinkers:accessories`, minus `#exile_tinkers:no_affixes` (wireless terminals,
portable cells, Botania's cosmetics). They roll rarity and a small stat line, take gems and reforge like gear. Affixes
count only while worn, in the pool or as a combined accessory's part: the category's slot group is those two Curios
slots, registered with Apothic Attributes. Affixes: `data/exile_tinkers/affixes/accessory/attribute/` (hearty, swift,
lucky, steady, reaching, surefooted, deep breath, quarrying).

## Combinations

Two or more finished accessories and a cost become one accessory that fills one slot and does what all its parts did,
as in Terraria. Worked on the crafting stump's grid (it is a crafting recipe; a three-part combination needs a third
cell open). The first part is the host: the result is that accessory, keeping its affixes, gems and look, named for the
combination and listing its parts in the tooltip. Combinations chain: a part can be a combination's id.

```json
{"type": "exile_core:accessory_combo", "combo": "exile_core:combo/skyhopper_boots",
 "parts": ["artifacts:bunny_hoppers", "artifacts:cloud_in_a_bottle"],
 "cost": [{"item": "exile_commons:topaz_bead"}, {"tag": "c:ingots/electrum"}]}
```

The cost is the combining fee, one silver coin at every act (coins are not tied to the act, Ian 2026-12-01), and a part from the tier both came from (Act 1 brass plate, Act 2 electrum, Act 3
bronze, Act 4 Scorchsteel, Act 5 cobalt). The name goes in Exile Core's lang as `combo.exile_core.combo.<name>`.
Recipes: `datapacks/exile-progression/data/exile_core/recipe/combo/` (33 so far: 14 are Terra Curio's, #1298). Act 6
takes an echo shard, Act 7 nickel and Act 8 platinum. Every act from 1 to 8 has at least two, and two chains run three
deep (#420): the Guardian's Locket (Act 1) takes a crystal heart into the Heartward Locket (Act 5) and a chorus totem
into the Deathless Locket (Act 8); the Artificer's Codex (Act 6) takes the IFF into the Marshal's Codex (Act 7). Iron's
three ward rings make the Warding Band (Act 4). Botania's rings, Ars' belts and amulets and Twilight's charms were cut
before they could join; Frontier's own boss accessories come with the class accessories (#543).

How the parts keep working: each part of a worn combined accessory is worn as a mirror in a hidden Curios slot
(`fused`: no screen shows it, only mirrors fit it, and it is destroyed on death, never dropped). Every mod that looks
among worn accessories for its own finds the mirror and runs it. The combined accessory is the truth; whatever happens
to a mirror (wear, a part used up) is written back to it first (`libs/exile-rules/.../accessory/Mirrors`,
`compat/CuriosFusedMirrors`). A combination can't be taken apart, as in Terraria.

## Jewelry

Rings, pendants and circlets are accessories the player builds from Tinkers parts on the assembly bench. Their gems are set at the vise, and a jewel can be a part in a combination ([gemcutting-and-jewelry.md](gemcutting-and-jewelry.md), #684).

## Content

Artifacts (MIT) gives about 45 Terraria-style accessories found in loot, campsites and mimics; their acts, cuts and
gates are `docs/progression/ledger/accessories.csv`. Cut: Everlasting Beef and Eternal Steak (infinite food), Golden
Hook (vanilla XP), Pickaxe Heater (skips ore processing). Terra Curio (LGPL) adds Terraria's own: 24 kept for
its verbs, its duplicates of Artifacts and Tide merged, its stat-only ones cut and its workshop combinations made on the
stump (`accessories.csv`, `docs/progression/design-calls-sweep-1130.md`, #1296, #1298). The pack's other mods add about 120 more (Botania, Ars, Iron's,
Neo Vitae, Twilight, ParCool, Create).

**Names (#2181).** No accessory carries a Terraria name (Ian, 2026-12-04: verbs and shapes, never names). Our
combinations and the kept Terra Curio items are renamed for what they do in our world (the GPS is the Dead-Reckoning
Fob, the PDA the Artificer's Codex, the Paladin's Shield the Crownguard Shield, the Star Cloak the Starfall Mantle),
and so are the seven names Artifacts borrowed from Terraria (the Cloud in a Bottle is the Bottled Gust). Generic names
(lucky horseshoe, stopwatch, metal detector) stay. `tools/lang/terraria_names.py` holds the table and writes Core's
`assets/terra_curio/` and `assets/artifacts/` lang (Core loads after both); `--check` fails on any Terraria name in
the repository's lang files.

**Wings, jetpacks and grappling hooks (Ian, 2026-12-18).** Three families of Exile Core's own, seventeen pieces, one
verb each: [accessories-catalogue.md](accessories-catalogue.md), with the survey behind them and the pieces from other
games proposed next.

## Known limits

- Artifacts rolls any artifact in any chest it injects into; loot is not yet split by act (#418).
- A mod that reads its accessory from one named slot only, beyond stats, loses that behaviour in the pool. Checked by
  scanning every jar for Curios lookups by slot name: only Iron's spellbook (kept), TFMG's multimeter belt display and
  the Linked Typewriter's compat (cut with its slot, 2026-11-30).
- If a mod later adds the Accessories mod (with its Curios compatibility layer), Artifacts may switch to it; re-check.
