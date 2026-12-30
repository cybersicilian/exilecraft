# Fishing family (Tide)

Notes, 29 Nov 2026 (#322). Ledger: `docs/progression/ledger/fishing.csv`. Tide 2.1.1 is forked in `mods/tide`
(`FORK.md`) as the pack's one fishing engine; Exile Frontier will ship the fish data per biome (#351).

## Fish and acts

Tide's 102 fish sit in five folders of its data (`mods/tide/src/generated-1.21.1/resources/data/tide/fishing/fish/`).
Each becomes a water of the Fishing skill (`FishingRules.Water`, `libs/exile-rules`), which opens it by level (Rule 4:
a level opens a kind of water, not a number):

| Water | Tag | Fish | Fishing | Act (default level) |
| --- | --- | --- | --- | --- |
| River and lake | none (Tide's freshwater, vanilla fish) | 22 + vanilla | 1 | 0 |
| Cave pools | `exile_core:fishing/cave` (Tide's underground fish, less the sky four; two are legendary) | 16 | 10 | 2 |
| Sky lakes | `exile_core:fishing/sky` (windbass, luminescent jellyfish, gilded minnow, lapis lanternfish: water on the Welkin's island biomes only) | 4 | 20 | 3 |
| Sea | `exile_core:fishing/sea` (saltwater) | 23 | 30 | 5 |
| Lava | `exile_core:fishing/lava` | 11 | 60, lavaproof hook, the Nether | 8 |
| Night and storm | `exile_core:fishing/night_storm` (night-only, rain or storm, moon-phase fish) | 10 | 75 | 10 |
| Void | `exile_core:fishing/void` | 26 | the Abyssal node (90), void hook, the End | 10 |
| Legendary | `exile_core:fishing/legendary` (Tide's `#tide:legendary_fish`) | 7 | 99 | 10 |

Where fresh-water fish bite (#351): Exile Frontier puts every land biome of the rings into one of eight regions
(temperate, boreal, frozen, upland, redwood, warm, arid, wet; biome tags `exile_frontier:fishing/<region>`), and 14 of
Tide's fish that bit everywhere now bite only in their regions (pike in boreal and frozen water, brook trout in the
uplands and boreal, rainbow trout in the uplands and the redwoods, sturgeon and mooneye in rivers, and so on). Tide's
own regional fish (desert, frozen, swamp, jungle, cherry, mushroom, coastal, deep ocean) keep Tide's tags; carp and
vanilla salmon stay everywhere, so no water is empty. Tide matches the nearest land biome, so a river takes its
banks' region. The table is `tools/fishing/frontier_waters.json`; `python3 tools/fishing/gen_frontier_fish.py`
writes the tags and Frontier's copies of the fish files and fails if a ring biome has no region.

Planned water (2026-12-09): Exile Wilderness's streams, rivers and lakes are carved through land biomes, not river
biomes, and a stream's water is its own running-water block, so no fish ever spawned in them. Now open water that the
sky reaches in a land biome borrows a river biome's water_ambient spawns (`world/drainage/WaterLife`, data
`exile_wilderness/exile/water_life/overworld.json`: frozen river at base temperature 0.15 or less, Terralith's warm
river at 1.0 or more, else the river), so every mod's river fish swims there: Tide's, vanilla salmon, Fish of Thieves'
pondies, Naturalist's bass, Critters and Companions' koi and the rest. Vanilla's surface-water rule, which most fish
use, and the Tide fork (FORK.md, change 16) both take running stream water overhead and surface water above sea level
(`SurfaceWaterFishMixin`, `SurfaceWater`). Each fish's own rule still decides which fish. "River" in the table means a river biome, surface water on a planned stream or river, or big water
(500 water blocks in the 13 x 13 x 5 round the hook: a wide river or a lake). Sturgeon and mooneye can therefore bite
in narrow planned streams as well as planned rivers and big lakes (#1582).

Other mods' fish (2026-12-09, Ian's card): Tide Extra Compatibility (MIT) makes other mods' fish catchable with Tide.
We ship ten of its 31 mods, so `python3 tools/fishing/port_tide_compat.py <its jar>` copies only those files into
Exile Core (`data/<mod>/fishing/`, list in `tools/fishing/tide_compat_ported.json`, MIT notice in Core's
`META-INF/licenses/`) and fits them to the pack; the jar is not shipped. In: Alex's Caves' abyssal, toxic and candy
cave fish; Alex's Mobs' blobfish, flying fish (warm seas and the barrier reef) and cosmic cod (End void); Aquamirae's
spinefish; Spawn's angler fish, bluefish (also the Boundary Seas) and herring; Crabber's Delight's clam, clawster and
shrimp; Critters and Companions' koi and river clam treasure (in the temperate, warm and wet regions too); the
Undergarden's gwibling (a cave fish here). Out: both squid mods' squid and Crabber's Delight's crab (hidden items),
Naturalist's catfish (deduped for Tide's) and bass (Tide's two basses are the catch). They join the Fishing gates by
folder like Tide's own; their food stays their own mod's.

Cave and sky waters (#2189; Ian's card, 2026-12-04, for the cave): the dark pools underground open at Fishing 10
instead of waiting for the sea. The Welkin's island lakes, fens and ponds have their own catch: four of Tide's
underground fish leave the caves and bite only there (Frontier copies with the place set to
`#exile_wilderness:sky_isles` in `exile_wilderness:welkin`; the list is `tools/fishing/frontier_waters.json` "sky"),
at Fishing 20, and a **sky crate** comes up there (`tide:chests/crates/sky`, act 2: Tide's fresh-water crate plus
cloudcotton and sunmelon, `tide_loot.py`). Cave fish are alchemy's fish reagents: the blind cave fish eye takes a cave
crawler or dripstone darter, eel slime a cave eel, lava eel fire oil a magma mackerel or ember koi, ahead of the old
stand-ins (`gen_alchemy.py`).

A fish in several tags counts as the hardest. The tags, the food rows (`exile/foods/tide.json`) and the kitchen rows
(`exile/kitchen_recipes/tide.json`) are generated by `python3 tools/fishing/gen_fishing_data.py` from Tide's data.

Fishing XP (`FishingRules`): a fish pays by its water (river 4, cave 6, sky 7, sea 8, lava 14, night and storm 18, void 20, legendary
60), a species' first catch five times; a crate 6; anything else 2. Through `ExileXp`, so meals x home and calories
apply, and machines train nothing.

Fishing bonuses on the hook (#353): at cast, Tide's hook takes `fishing.power` as luck (one level per 10 power, so
Luck of the Sea III at 99) and `fishing.bite_speed` as lure speed (0.3 at 99 is about one level, a wait some 30%
shorter), through the fork's `CatchGates` (FORK.md, change 4; `FishingRules.luck` and `lure`).

The Fishing table on Tide (#353):

| Unlock or node | State |
| --- | --- |
| 1 river and lake, 10 cave, 20 sky, 30 sea, 60 lava, 75 night and storm, 99 legendary; Abyssal (void) | Catch gates (#322) |
| 15 bait from Create mixers | Bait, lucky and magnetic bait are `create:mixing` recipes (data pack), ledger level 15 |
| 45 size on the line, release small fish | An undersized fish (under its species' legal length, Tide's typical low) says so on its tooltip; at 45, crouch and use it toward water to let it go (+3 Fishing XP); legal fish are kept (`skills/FishRelease`, data map `exile_core:legal_length`, #817) |
| Bonuses: power, bite speed | Luck and lure speed at cast |
| Tide Reader (Deepwater 30) | Best hours, weather and moon on the Ledger's Fishing page (#350) |
| Trophy Mounts (Angler 50) | Placing `tide:fish_display` needs the node (`exile/perk_uses/tide.json`, PerkUses `on: block`); placed, it is trophy furniture worth 6 (`exile/furniture/tide.json`) (#818) |
| Clean Gut (Netter 70) | Every fish also gives one of each item in `#exile_core:fishing/gut_yield`: bone meal (fish meal) and fish oil (`skills/FishingPerks`, #819) |
| Sea Legs (Deepwater 15) | Without it a line out from a boat under way snaps (`skills/FishingPerks`, #820) |
| Wreck Diver (Deepwater 70) | A crate on the line also brings up a roll of the shipwreck tables (`exile_core:gameplay/fishing/wreck_diver`, #820) |
| Salvage Hook (Netter 30) | A catch also brings up every dropped item lying in the water within 3 blocks of the hook, anyone's, your own included (`skills/FishingPerks`, #1062) |
| Cast Net (Netter 15) | Placing Create: Integrated Farming's fishing net needs the node (`exile/perk_uses/create_integrated_farming.json`, PerkUses `on: block`, #1062) |
| Fish Traps (Netter 65) | A net set by an angler with the node is their trap: on a contraption at rest it fishes unattended once per the net's catch delay, and each fish comes out of the chunk's trap stock (8, one back per quarter day; `FishingRules.trapStock`), so traps thin the local water (`compat/cif/FishTraps`, #1062) |
| Fly Casting, Lure Making, Night Lines, Legend Seeker | Not yet: #1150, #1151 (Tide fork changes; lures wear out, about 64 casts, mended at the bench), #1152 (a baited rod in a rod holder), #1153 (map decorations, #520). Fleetmaster is dropped (Ian, #1154): deeded outposts already keep traps working. Cold Water landed (#1063): the permafrost hook clips on only with the node |

## What the data pack and configs change

- `pack/config/tide/tide_server.json`: `giveJournal=false` (the journal is a screen). The Ledger's Fish ribbon
  (#350, `ledger/FishingPage`) lists every species caught (the `catch:<item>` firsts) with its water, and which waters
  are open; with the Tide Reader node each catch's tooltip gives its best hours, weather and moon from Tide's fish data.
- Recipes off (`datapacks/exile-progression/data/tide/recipe/`): the journal and fishy notes (#350), the fish satchel
  (backpacks are the one portable storage), the Starlight Bow and Dragonfin Boots (rule 6, gear is Tinkers), and the
  fish-to-material conversions (iron, gold, lapis, amethyst, ender eye, ender pearl, obsidian: rule 5, finite early;
  fishing is renewable).
- Loot (`datapacks/exile-progression/data/tide/loot_table/`, 16 tables, #354): Tide's crate, boat and treasure tables
  under the vanilla family's loot rules (`vanilla_loot.py`'s `fix_table`), each at the later of the act where it is
  fished and the act its medium's Fishing gate is the default for (lava and the Nether: act 8). Vanilla gear becomes
  Tinkers casts, enchanted books plain books, emeralds coins; crates and the fishing boat get the act's money pools (paid by worth);
  fishy notes leave the crates. Generated by `python3 tools/fishing/tide_loot.py`; rerun it after a Tide update.
  The surface fresh-water crate also rolls a pool for the fishing region it comes up in (#1182; a location check on
  `#exile_frontier:fishing/<region>`, `REGION_GOODS` in `tide_loot.py`): that region's crop seeds, tree seeds, a dye and,
  rarely, a wild bird's egg. A river or a biome in no region adds none.
- The Angler's ask (#1182): one fish a day from `exile_core:fishing/quest`, or `quest/<region>` where the town lies in a
  region (`gen_fishing_data.py`: the region's fresh fish, the river's, the fish of every fresh water and Tide's regional
  fish; never cave, sky, lava, night, void or legendary), and never one out of season at the town. The Ledger's Fish page
  shows the nearest town's ask (within 512 blocks) at the head of the list, with its hours, gold once brought.

- Names (#351, Tide FORK.md change 6): only names that clash are renamed: the five planet names (Moonless Koi,
  Crescent Snail, Halo Cuttlefish, Heavenfish, Rustilus), Red 40 (Void Skitter) and Angler Fish (Cave Anglerfish, so
  it is not Aquamirae's Anglerfish mob). The rest keep Tide's names. Frontier adds no new species (its files are
  regional copies of Tide's); a species added later gets its item art by #250's rule (an `exile_frontier:` texture
  from `tools/textures/palette.json`, never a vanilla placeholder).

## The rod

Ian, 2026-12-18: "I only want one generic type of Rod, but Tinkers based". There is one rod, Tinkers' own
`tconstruct:fishing_rod` (limb, bowstring, arrow head), built at the tool station. It casts Tide's hook
(`#tide:casts_tide_hook`) and takes Tide's hooks, lines, bobbers and bait. Four rod kinds (cane pole, jig rod, surf rod,
tandem rod) were built and cut the same day; their verbs went to bait and to the worn pieces below.

**The ladder.** The rod is born Angling: the limb's material sets Fishing power, 4 for each tier past the first, while
the rod is in a hand (`mods/exile-tinkers/.../fishing/AnglingModifier.java`; the born trait is in the pack's override of
the tool definition, `data/tconstruct/tinkering/tool_definitions/fishing_rod.json`). Wood, bamboo and bone add none; a
tier 4 limb adds 12. It is Core's `exile_core:skill_stat.fishing.power`, so it adds to the skill's own power and Core
turns the sum into hook luck, one level per 10. This is Terraria's better rod: one rod, graded by its material.

## Bait

Bait says what bites, not only how soon. A bait file (`data/exile_core/exile/bait/<id>.json`) may carry, beside
`speed`, `luck` and `lavaproof`: `draws` (a fish tag or item and the factor on its weight in the catch table), `crates`
(the factor on crate weight) and `keep` (the chance a fish leaves it on the hook). Core sends them to Tide as
`bait_weight`, `bait_crate_weight` and `bait_kept`. The Ledger's Fishing page lists each bait's lines.

| Bait | Made from | Effect |
|---|---|---|
| Dough Ball | 2 wheat (makes 4) | Bite speed +1; stays on the hook half the time |
| Cut Bait | any fish (makes 3) | Bite speed +1; sea fish x2 |
| Glow Bait | 2 dough balls, glow berries (makes 2) | Bite speed +1; cave fish x2, night and storm fish x2 |
| Cloud Fly | gold nugget, 2 feathers, string | Bite speed +1; sky fish x2; wears, 32 fish, never eaten |
| Prize Bait | 2 lucky bait, gold nugget, string (makes 2) | Luck +2; legendary fish x3 |
| Magnetic Bait (Tide) | as before | Crates x1.5 |
| Incandescent Bait (Tide) | as before | Lava fish x2 |
| Abyss Bait (Tide) | as before | Void fish x2 |
| Earthworm (critter) | netted | Now also stays on the hook a quarter of the time |
| Firefly, Glowworm, Lava Moth (critters) | netted | Now also draw night and storm x2, cave x2, lava x1.5 |

**Insects** (Ian, 2026-12-18: "Bait can also be insects"). Any insect caught in a net is bait, in Core's net or Bok's:
a critter page whose Systema class is Insecta (about 330 of them, 283 butterflies and moths). A bait file with
`"taxon"` in place of `entity` covers a whole order or the class; an insect takes its own file, then its order's, then
the class's (`CritterBait.ofCritter`, `SpecimenCase.insectTaxa`). The Ledger lists one row an order.

| Insects | Effect |
|---|---|
| Butterflies and moths (Lepidoptera) | Bite speed +1, luck +1 |
| Crickets and grasshoppers (Orthoptera) | Bite speed +2 |
| Flies and mosquitoes (Diptera) | Bite speed +3, the fastest live bait |
| Beetles (Coleoptera) | Bite speed +1; stays on the hook half the time |
| Dragonflies (Odonata) | Bite speed +1; sea fish x2 |
| Any other insect | Bite speed +1 |
| Firefly, glowworm, lava moth | Their own files, above |

A draw never opens a water: the Fishing skill's gates still decide which waters give fish. Draws on one rod multiply.

## Accessories

Ian, 2026-12-18: "I'd like fishing related content and accessories too". With one rod, what an angler adds is worn in
the accessory pool, one verb a piece (`mods/exile-core/.../fishing/AnglerGear.java`). Each is read by a tag
(`exile_core:angling/<verb>`), so another mod's piece can do the same job. None adds Fishing power: a stat-only piece
is a collision (the Angler Earring was cut for it).

| Piece | Made from | What it does |
|---|---|---|
| Tackle Belt | 2 Dry Leather, string, 2 iron nuggets | A fish leaves the bait on the hook half the time |
| Casting Glove | 2 Dry Leather, string, copper ingot | The cast goes 1.6 times as far |
| Tandem Rig | A Golden Line, steel wire and two Tide Fishing Hooks | A fish rolls a second catch in the same water, spending a second bait and another point of rod durability. This needs spare bait. Crates give no second catch. |

**Angler's Kit** (combination, `datapacks/exile-progression/.../recipe/combo/anglers_kit.json`): the three pieces, a
topaz bead and a bronze ingot at the crafting stump become one accessory in one slot that does all three.

Already in the pack and worn the same way: the Angler's Hat (Artifacts), Tide's climate gauge and depth meter, and the
Angler's Almanac combination (fish finder, weather radio and lunar calendar in one slot).

## Errands

Fishing errands start at 80% of the catch value in gem beads plus one or two rolls of tackle. Stars adjust
pay and regard, and the giver can pay only what they hold. The town accepts cod,
salmon, bluegill, brook trout, carp, mooneye, sturgeon, arapaima and frostbite flounder. Each distinct reward
table rolls once at hand-in. Each choice checks the recipient's act and the available suppliers.

| Errand | Who Can Take It | Delivery | Reward |
|---|---|---|---|
| Fish for the Table | Any town short of fish | Two days of fish in three days | 3 regard and one roll. Dough balls, cut bait and fishing line start the pool. Glow bait and lucky bait join at Act 1, and a lure at Act 5. |
| The Angler's Due | A prior fishing errand and at least 15 regard with the giver | Five days of fish in five days | 6 regard, a tackle roll and a bait roll. Copper line and dough balls are available from arrival. Hooks and a belt join at Act 1, a glove and golden line at 2, a cloud fly and magnetic bait at 3, the rig at 4, prize bait and lures at 5, and deep baits at 8. |

The town Angler also buys one daily catch per player. The sketch, Ledger and hand-in use the same selection.
The Angler asks for a seasonal, nonlegendary fish in waters the player can fish, preferring local species.
If the town cannot cover the gem beads, the player keeps the fish and the day's claim stays open.

## Traps

Ian, 2026-12-18: "I would like traps, for fishing and for ground critters too". Each trap has its own water or ground,
so none is a second copy of another. The fish traps share one stock a chunk (`TrapWater`, with Night Lines), so a
second trap in the same water thins the catch instead of doubling it.

| Trap | Where | Bait | What it takes |
|---|---|---|---|
| Fish Weir (multiblock) | Running water | None | River fish, every two minutes |
| Fish Pot (`exile_core:fish_pot`) | Still water, sunk in it | Any bait a hook takes, one piece a fish | The easy waters' fish; no crates. Holds 5 |
| Crab Trap (Crabber's Delight) | Open water, 3x3 | Fish or chum | Shellfish only |
| Fishing Net (Create: Integrated Farming) | On a contraption, or set with Fish Traps | None | Moving and resting nets share trap stock. A common catch yields one plain fish slice. Live creatures swim through. |
| Rod Holder | The bank | The rod's own | One haul a night, with Night Lines |
| Box Trap (`exile_core:box_trap`) | The ground | One piece of `#exile_core:trap_bait` | One small ground critter, alive |

**Fish Pot** (`mods/exile-core/.../fishing/trap/FishPotBlock.java`): a wooden frame and cordage over two woven panels. Use bait on it; an empty
hand lifts the catch, or the bait when there is none. A lift comes every two minutes, sooner on quicker bait (a fifth
off for each point of bite speed, to half at most), so a netted fly fills a pot fastest. A fish uses a piece of bait
unless the bait is one that stays on; a netted insect's empty net comes up with the fish. A float stands up on a pot
with a catch. It rolls as the weir does (a Fishing 1 hand, no rod), and running water is the weir's.

**Box Trap** (`.../fishing/trap/BoxTrapBlock.java`): a rope hinge and plank over a wooden frame and peg, set on solid ground.
Baited with seeds, grain, roots, fruit or scraps, it calls the ground critters within 8 blocks and drops on the first
to walk in. Ground critters are bestiary critters that walk, no wider than a block: no fliers, none in water, nobody's
pet. The critter is held alive: an empty net takes it as a netted critter (so a trapped beetle is bait, and a trapped
rabbit goes to a cage or terrarium), an empty hand or breaking the trap lets it go. Fliers stay the net's catch.

**Which bait calls which critter.** Bait is anything in `#exile_core:trap_bait` or anything edible. Any bait calls a
ground critter from 6 blocks. A bait the critter likes calls it from 12, and a trap takes a critter that likes its bait
before one that doesn't. What a critter likes is not a table of ours: it is the foods on its bestiary page
(`BestiaryNature.foods`, read from the creature's own breeding and following habits), so a carrot calls rabbits, and
learning a creature's foods in the bestiary tells the trapper what to set.

## Open

- The Tinkers rod casts Tide's hook (`#tide:casts_tide_hook`, FORK.md change 5; Exile Tinkers' `TideRodGameTest`).
  Interim: hooks, lines and bobbers still reach a rod only at Tide's angling table and on Tide's rods, so those stay
  until they become Tinkers rod parts or modifiers (#349); then they are cut and `overrideVanillaRod` goes off.
- The perk nodes in the last row of the table above, each under its own issue.

## Create: Integrated Farming, 2026-11-29 (weave pass, #352)

All 21 ids have rows (8 in `ledger/fishing.csv`; the five older rows rewritten).

- **Fishing net (Act 3)**: recipe rewritten from Farmer's Delight's safety net and andesite alloy to cordage on a
  bronze frame (bronze faces water; rule 7, no other mod's item), two per craft. With Tide loaded the jar fishes
  through Tide (`TideFishingNetCatchProvider`) as `FishingNetFakePlayer`, a `ServerPlayer`; Core's fish and medium
  gates treat it as a Fishing 1 angler, so the net should catch only river-and-lake fish and no lava, and `ExileXp`
  pays it nothing. Engineering 8 for building one (`exile/machine_xp/create_integrated_farming.json`).
- **Roost (Act 0)**: Farmer's Delight's canvas became hay (the mod's own fallback recipe). A roosted chicken lays
  into an item handler and eats `#minecraft:chicken_food` or plant oil (its data maps), so eggs need feed (rule 5).
  The fishing rows had it at Act 3 with the net; its materials are Act 0.
- **Cut**: the lava fishing net (Tide's lava fishing, Fishing 60) and the vacuum harvester (Create's harvester with a
  funnel); both recipes off.
- **Hidden**: 16 roosts for ducks, geese, turkeys and cold or warm chickens of mods not in the pack.

### #352 checklist

- [x] Mod added and roster row (earlier).
- [x] Hide everything but the net and roosts (lava net and vacuum harvester cut, foreign roosts hidden).
- [ ] The net catches common fish only in a dev world: expected through the fish gate above; not run (no game).
- [ ] Boot test with the mod: not run.

**Check (issue):** in a dev world, a net on a moving contraption in river water catches only fish with no
`exile_core:fishing/<water>` tag, in sea water catches none of the sea fish, and pays no Fishing XP. If the fake player
is not gated (Core's gate skips it, or Tide's net context passes no player), add a rule in `skills/Fishing.java`:
a `FakePlayer` may fish river and lake only.

## Purpose audit, 1 Dec 2026 (#1403)

The fishing rows the audit flagged were all Better Fish Tanks': its tank decor (made at the aquarist table in code and
set in a tank's decoration slots), the four fish food containers (a tank's food slot), the glass container the table
fills, and the fish bag. Each row now starts with `verb:`. No Tide or Fish of Thieves item was flagged. The guardian
fruit tree has a structure row: it is where guardian fruit grows.

## Look-alikes, 1 Dec 2026 (#1403, loose ends: the wild families)

- **Fish bones.** Tide's fish bone is the pack's: Alex's Mobs' fish bones merged into it (fauna's row), after
  Crabber's on 29 Nov. Wok and Bowl's fish bones (a `#c:bones` item) and Dusty Decorations' fossil block remain.
- **Not merges:** the fish bag (carries a live fish; Lili's is a sack of nine), the fish tank and fishing net (Deco
  Craft's are props), and the island fruit. Fish of Thieves' banana, coconut and pineapple rows are the food
  family's; its loot tables are this family's namespace, so the pineapple follow-up (DESIGN-CALLS 1201 call 3) needs
  both.
- **The banana, by Ian's card (1 Dec, #1403):** Fish of Thieves' banana merges into Alex's Mobs' (food.md, fauna.md).
  In this namespace: `loot_table/blocks/ripe_banana_cluster.json` and `ripe_banana_cluster_plant.json` give
  `alexsmobs:banana`, the seapost supply barrel rolls it, and `loot_modifiers/one_banana.json` swaps the banana in the
  pools the mod adds in code to shipwreck supply and jungle temple chests. Those pools also roll its mango (a merged
  id since #1314, and still rolled there), pineapple, pomegranate and coconut; no table file can reach them either,
  and a second `replace_item` modifier would do for the mango what this one does for the banana.
