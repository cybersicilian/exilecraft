# The Aether in the spine: a proposal (2026-11-29)

**Verdict (Ian, 2026-11-29): yes to all four calls as recommended, and 1.5.10 with Integrated Aether rather than a port of The Aether II.** Built as `docs/progression/families/aether.md`. Ian asked to add The Aether and fit it the way the other
dimensions are fitted. The 2026-11-29 mods wave had marked it "Out" (Twilight Forest took its slot, and the Gearward is
the sky world); this reverses that, so the Gearward has to stay distinct (below).

**Build.** Modrinth `aether` 1.21.1-1.5.10-neoforge (2025-09-28), custom licence (assets restricted; fine for a private
pack). Needs **owo-lib** (Modrinth `owo-lib`); embeds Accessories 1.1.0-beta.48 (Wispforest), Cumulus and Nitrogen.
621 item and block ids, 39 entities, 371 recipes, 191 loot tables, 3 dungeons plus Overworld ruined portals.

## Where it sits: Acts 5 to 7, opened by the Gale Orrery

The Aether is the open sky above the storm: eternal day, the islands the Starfall's dust never settled on. It sits
beside the ladder the way Twilight Forest does (Acts 4 to 7), one rung later, and fills the Act 6 and 7 holes (Move,
Settle, Fight) that the matrix shows.

| Act | Band | What opens | Lock |
| --- | --- | --- | --- |
| 5 | 36-45 | Portal; the surface (skyroot, holystone, zanite, ambrosium, aerclouds, moas); **bronze dungeon, the Slider** (level 40) | Gale Orrery slain (its Gimbal) |
| 6 | 45-55 | Gravitite (needs an Act 6 pick tier); **silver dungeon, the Valkyrie Queen** (level 50, still 10 Victory Medals) | Level band and harvest tier |
| 7 | 55-65 | **Gold dungeon, the Sun Spirit** (level 60, a fire fight) | Level band |

**The portal gate.** The frame stays glowstone (Act 4, Nether) lit with water, but the portal carries no one who has
not killed the Gale Orrery. Why not a different frame block: the Aether builds every return portal out of hard-coded
glowstone while it checks frames against the `aether:aether_portal_blocks` tag, so swapping the tag breaks the way
home. So the gate is a small reusable Exile Core hook, **dimension locks** (`exile/dimension_locks/<dim>.json`: a
dimension, the advancement it needs, a message), enforced on travel. It works for any later dimension too. Also: the
Overworld ruined portals and the "start with a portal frame" item are off, and the Aether Portal Frame item is hidden.

**Bosses.** All three are side bosses with level bands, like Mowzie's and Twilight's: Slider beside rung 5, Valkyrie
Queen beside rung 6, Sun Spirit beside rung 7. Their fights are the Aether's own, scaled for four players. They are thin
next to our plans (Slider slides, the Queen lunges and teleports, the Sun Spirit throws fire and crystals you bat
back), so a later pass could give each a plan to the BRIEF's bar. Drops: the dungeon keys and treasure chests stay; every
gear item leaves the loot and is replaced by Aether materials, Tinkers parts, an Apotheosis gem and coins.

## Gear: all of it goes

Every Aether tool, weapon, armour piece, glove (with all their trims), dart and dart shooter, bow, staff, lance, hammer
and parachute is cut. So are all 20 other accessories (rings, pendants, capes, the shield, the stone, the feather and the bubble):
accessories are ours (Curios, Artifacts, Exile Core's pool). Accessories' slots and the Aether's accessory tab are
hidden by config (`disable_accessory_button`). `tools_debuff` goes off, because otherwise every Tinkers tool would mine
Aether blocks slowly. The Slider stays hit-by-pickaxe (`#minecraft:pickaxes`; to check that Tinkers picks are in it).

## One role per material

| Material | Act | Signature role | Notes |
| --- | --- | --- | --- |
| Skyroot | 5 | A wood species: the lightest handles (wood rule) | Every Compat completes the set. Skyroot buckets hidden |
| Holystone | 5 | Building stone only (Chipped group) | Its tools cut |
| Zanite | 5 | **Plunge** (Tinkers): a hit made while falling deals more by the distance fallen and ends the fall | Free since the mace is cut. The Aether's own "stronger as it wears" is Tinkers' stone and flint traits, so it can't stay |
| Gravitite | 6 | **Uplift** (Tinkers): struck foes are thrown upward. The inverse of Galebrass's Ballast | Enchanted gravitite blocks keep their float-when-powered build trick. Lift for vehicles stays Aeronautics' levitite (Act 8) |
| Ambrosium | 5 | Alchemy's healing salt (mending and regeneration bases); the smokeless torch | Not edible by config. Its altar fuel role is gone |
| Golden amber | 5 | Seals: an amber-sealed jar or crock stops spoilage | Ties into the spoilage rules |
| Icestone | 5 | The placed cold source: cools a room's climate band and freezes water beside it | Room climate (#436) |
| Swet balls | 5 | Merged into `#c:slime_balls` | Slime already has the role |
| Aerogel, quicksoil, aerclouds | 5 | Blocks, not materials: blast-proof glass, the fast floor, cushion, bounce and brake clouds | Construction XP |

**Stations.** The Altar is cut: its repairs are a second repair route, and its few conversions (enchanted gravitite,
healing stone, enchanted berry) move to existing stations. The Freezer is cut: every output is ice, obsidian or
packed ice made the vanilla way (the same reasoning cut Dreams & Desires' freezing). The Incubator stays, as the only
way to hatch moas.

## Skills, food, decor

- **Skills.** Mining XP for holystone, zanite, ambrosium and gravitite; Logging for skyroot and golden oak; Farming for
  Aether farmland and berry bushes; Exploration XP on first entry and per dungeon; Construction for aerogel, holystone
  bricks and skyroot pieces at the masonry table and carpentry bench. **Husbandry:** moas (hatched in the Incubator,
  colour by egg) are the Act 5-6 mount, which glides and jumps several times in the air. Flying cows and phygs stay
  Aether mounts. Sheepuff wool counts for Tailoring.
- **Food** (Core food table: calories, spoilage). Blue berries and enchanted berries (fast spoil), white apples (cure
  the Aether's inebriation), gummy swets (preserved; `healing_gummy_swets` off, so they feed instead of heal), and the
  holiday foods in season. **Life shards** (Aether's max-health item) are cut in favour of Core's food-variety hearts.
- **Decor.** Skyroot furniture by Every Compat; holystone, mossy holystone, icestone and aerogel as Chipped groups;
  dungeon stone (angelic, hellfire, carved) as rare loot-only decor; ambrosium torches, the skyroot bookshelf, the
  Sun Altar (it sets the Aether's time) and music discs in `exile/furniture/aether.json`. The Book of Lore is hidden
  (no guide books).

## Keeping the Gearward distinct

The Gearward (Act 10) is clockwork and wind: stalled giant gears, gusts that throw you, a world where only rotation
works. The Aether is pastoral sky and stone, with no machines. The two share height, not a verb: the Aether teaches
falling (zanite) and lifting (gravitite) on foot; the Gearward teaches motion as power.

## Calls for Ian

1. The act: Acts 5 to 7 opened by the Gale Orrery (recommended), or all at Act 6 beside the Warden.
2. The portal gate: a dimension-lock hook on travel (recommended), or glowstone left as is.
3. The bosses: side bosses as they are, with a plan pass later as an issue (recommended), or plans for all three now.
4. Life shards: cut for Core's variety hearts (recommended), or kept as the gold dungeon's reward, capped.
