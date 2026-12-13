# The Mines of Thanok

Ian, 2026-12-04: "the Mines of Thanok, a massive, subterranean complex of forging and flowing magma with an
oppressed dwarf underclass".

Status: built in code 2026-12-13, not compiled and not seen in a world ([#2267](https://github.com/cybersicilian/exilecraft/issues/2267)); concept art in `tools/structures/models/mines_of_thanok/`. Ian's calls of 2026-12-04 are in.

**What is built and where** (Exile Wilderness `world/thanok`, `world/wonder`; Exile Legends `thanok`):

- **Where:** one per world, under the highest ground of the Hardlands the site search finds (`wonder/SiteSearch`, saved in `WonderSites`); `/locate structure exile_wilderness:thanok_forge_floor` finds it.
- **The cavern** is terrain, not blocks: `ThanokCavern` wraps the overworld's final density with the Hollow shape (radius 200, floor at y -50, up to 100 high, a spur against the north wall), a sound floor, and the magma channels cut below y -54, where the overworld fills open rock with lava. Its aquifers are read as dry.
- **Five structures** share one plan (`ThanokPlan`), because a structure start reaches only eight chunks: the Forge Floor (channels, bridges, four forge-halls with hearths, drop hammers, quench pools, aqueducts, the ore rail), the Gilded Hall on the spur, the Warrens, the Ore Galleries (three tiers of adits), and the Pithead on the mountain (a Create rope lift and a stair tower down to the floor).
- **The Warrens and the Gilded Hall are planned**, by the capitals' planner from `exile/quarters/thanok_warrens.json` and `thanok_hall.json` (rooms are data), laid through `Capitals.lay`.
- **Fee smithing:** each forge-hall's magma hearth (Exile Legends) gives blazing heat for a day for the overseers' fee from the purse; a Runehand character is turned away.
- **The rising** (`ThanokRising`, order line `legends/orders/thanok.json`): speak with a collared hand; break a gang's shackle post to unchain it (the gang fights, the overseers know you); with three gangs up, cut the winch over the Hearth shaft in the Gilded Hall. Thanok is then free: the overseers leave, the hearths open for nothing, and the freed go to the cavern towns (`Resettle.freed`).
- **Selling the rising** (the second ending, [#3460](https://github.com/cybersicilian/exilecraft/issues/3460)): a player who has heard a collared hand's plea, has broken no post and is no Runehand may ask an overseer, who names the hall's price (240 copper); asked again while sneaking, within a minute, the overseer pays it. Every gang is chained again, the rising is over, the hearths are free to the informer and the collared hands will not speak to them. Freeing the mines gives Crown standing +10 and selling them -10 (the order line's `rising` beat ends `free` or `sell`), and the townsfolk tell either as a rumour (`legends/chronicle/thanok.json`).
- **The overseers' factor** keeps the shop: one in the Pithead's weigh house and one in the Gilded Hall, selling raw iron, iron ingots and coal for coin at a quarter over the market's base worth (`legends/thanok/wares.json`, restocked daily). A Runehand is turned away.
- **Generation:** both wonders' structures skip the biome test and the dry-land rule, since their site is chosen by the site search; the cavern's cut is put back after the sky's layer rewires the overworld's densities.
- **Owed:** art for the hearth, shackle post, winch (vanilla models stand in) and the overseers', factors' and collared hands' clothes (guard, merchant and miner outfits stand in).
- **Ruled out** (DESIGN-CALLS.md, 2026-12-13): a gated tunnel road from the surface (the Pithead's lift and its never-shut stair are the way down), the Director's crisis beat (the choice between freeing and selling is the crisis) and a title (the overseers are no faction a player joins).

![concept](../../tools/structures/models/mines_of_thanok/concept.jpg)

## What it is

One per world: a forge-city in a cavern miles across under a volcanic range, lit only by magma. Rivers of it run in
stone aqueducts to the great forges; mine galleries and worker warrens line the cavern walls in tiers; chain lifts and
ore rails tie them together. On a fortified rock spur above it all stands the overseers' gilded black hall. The
labour is done by Runehands in iron collars.

**Its verb: *unchain*.** Thanok is the hottest forge an Act 4 player can reach (magma heat for Scorchsteel and the
Steel Age), and its forges are worked only by the overseers' leave: pay their fee and keep your standing, or rise with
the Runehands and take the forges for a free Thanok. The uprising is the place's order line (Exile AI: an authored beat
plus the Director's crisis), and freed Runehands become hireable hands and townsfolk.

## The Runehands

Ian, 2026-12-04, by card: "i suppose we're calling them all runehands, right, so runehand instead of dwarf". The
underclass are **Runehands**, the playable species already on the creation sheet ("Smiths of the deep halls",
Artificer culture, verb *Rune-hand*, price *Tomeless*; `species.json`). No new species, and realms rule 5 (no
dwarves) stands: the pack's word is Runehand.

- **Descent:** the default reading of their Artificer culture is that they are the order's smiths' line, left below
  when the order went down, and held to the forges ever since.
- **Prejudice** (faction races, #1681): in Thanok a Runehand character is read as escaped labour. Guards stop them,
  the overseers' shops refuse them, and the warrens trust them first.
- **Drawn** by the one character engine (`Wearer` + `FolkRenderer`) in the Runehand form and palette (anvil and
  ruddy tones), named from their people's voice (`docs/naming.md`).

## Who holds the collars

Ian, 2026-12-04, by card: **Kaplan's Core.** The overseers serve the keep in the Hearth: Thanok's iron and the
Runehands' work go down to Kaplan, Lieutenant of Einhar, who arms his garrison with it (#1944). The overseers are
his: they answer to the Core, not to any surface faction, and the Gilded Hall keeps the shaft that sends Thanok's iron
below. That ties the uprising to the Act 10 front: freeing Thanok starves the keep's forges, and the shaft is a way
down the Core's garrison will defend. What the overseers are (Kaplan's own people, or Runehands bought into his
service) is left to the boss and garrison work (#1944), which settles who stands in the keep.

## Where it stands

- **The feature makes the site:** the deepest magma chamber the geography offers under a volcanic range of the
  Hardlands. The cavern is carved by a density function in the manner of Kaplan's `exile_wilderness:hollow`: about 400
  blocks across and 150 high, from about y -60 to y 90 under the mountain, with the magma channels cut into its floor.
- **Ring and act:** Hardlands edge, Act 4 (Steel Age). The way down is the overseers' road: a gated tunnel and
  chain lift from a pithead town on the mountain's flank, and the miners' back ways through old galleries.

## The parts

| Part | What is there | What you do |
|---|---|---|
| **The Pithead** | A walled town at the tunnel mouth on the mountain: weigh house, lift head, guard post | Come down by the overseers' leave |
| **The Forge Floor** | Forge-halls under the magma aqueducts: drop hammers, bellows, anvils, quench pools; ore rails between them | Smith at magma heat (by fee, or freely after the rising) |
| **The Galleries** | Mine levels cut into the cavern walls, chain lifts, ore carts | Mine; the old galleries are the back way in and the dungeon |
| **The Warrens** | Tiers of cramped worker cells, a shared kitchen, a hidden shrine | Meet the underclass; the uprising starts here |
| **The Gilded Hall** | The overseers' black and gold hall on its spur: audience hall, counting house, collar forge, cells | Pay, plead, or storm it (the uprising's last beat); its shaft leads down toward the Hearth |

## How it is built

- **The cavern** by a density function (reuse the `hollow` carver) and the magma channels by a feature: lava in
  channels, magma blocks in their beds, basalt and blackstone walls.
- **The forge-halls** from the model workflow ([structures-from-models.md](../structures-from-models.md)): one hall
  from `elevation.jpg` (built in Blender from the kit or image-to-3D), placed several times with its own ruin and wear
  per copy; the aqueduct arches as a kit piece repeated along the channels.
- **The warrens and the Gilded Hall's rooms** from the capitals' planner and furnisher (rooms are data).
- **Palette** `tools/structures/palettes/mines_of_thanok.json`: polished blackstone and deepslate bricks, polished
  basalt, nether bricks for forges, magma and lava, gilded blackstone for the overseers.

## Rules it keeps

- **Fair heat:** magma channels are fenced or walled where paths cross them; a fall into one is always a choice, never
  a surprise at a doorway.
- **No vanilla gear in loot**, coins by the act's worth (the structure loot rules), as `site_loot.py` writes them.
- **Performance:** lava flows only in channels (no open lava falls loading the fluid ticker), light from the magma and
  lamps, not from thousands of lava sources.
