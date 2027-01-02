# Gemcutting and jewelry

Ian, 2026-11-29: "Gemcutting and Jewelery should be tinkers inspired and diegetic." Gemcutting works the way
gunsmithing does ([guns-and-brewing.md](guns-and-brewing.md)). Stones are worked by hand on a block. Jewels are put
together on the assembly bench from Tinkers parts. Gems are set at the vise. No menu opens anywhere. Every step reuses
a station or a rule the pack already has; the one new block is the lapidary wheel.

What stays: Apotheosis owns gems. They keep their kinds, purities, bonuses, act-by-world-tier drops and upgrade costs.
Only the screens are replaced, as gunsmithing replaced Iron's and CGS's.

Since 2026-12-01 every gem is a mineral, and any stone of that mineral can be cut (Ian): Apotheosis's kinds carry
minerals' names, the catalogue holds 79, and a mined diamond or emerald goes on the wheel. Which gems exist, where
they form and what each does is [gemstones.md](gemstones.md); this page is how they are cut, set and worn.

## The pieces

| Step | Where | Reuses | Trains |
| --- | --- | --- | --- |
| Rough stone | Drops, mined bulk stones, specimens, geodes, Heartstone, rockhounding, gem pockets ([gemstones.md](gemstones.md) § Finds) | Apotheosis gem drops; the bulk items | - |
| Cut | Lapidary wheel (new block) | `PixelFace` and the forging draw grid; Worktop | Gemcutting |
| Upgrade purity | Lapidary wheel | Apotheosis's own upgrade costs | Gemcutting |
| Band, setting, chain | Anvil (forged small), or a clay mould (cast copper) | Forging rows; pottery moulds | Smithing |
| Jewel | Assembly bench | `PlanSource`, the hammer fit, `ToolGrade` | Gemcutting |
| Set or pry a gem | Gunsmith's vise | `ItemFitter` | Gemcutting |

## Rough stones

An Apotheosis gem drops **rough**: the same item with no `exile_tinkers:cut` component. A rough stone has its own
model (one rough sprite per gem kind's colour, drawn by the vanilla rules), can't be socketed, and its tooltip names
only the gem kind and how big the stone is. That size is its purity, said in words. No new item is added for any gem
kind. Rockhounding crystals and Mining's Heartstone (Gemcutting Rockhound 90) give rough stones too.

**Parcels (cut any stone).** The wheel also takes a mineral's bulk item, specimen or block, the `rough` list in
[progression/gems.json](progression/gems.json): four bulk stones (a diamond, an emerald, an amethyst shard, a Quark
corundum cluster...) or one specimen or block make a parcel, and a parcel cuts one gem at the mineral's lowest purity.
A cut-from-parcel gem counts as the second gem in an upgrade, so bulk climbs the purity ladder by being cut and
joined.

## The lapidary wheel

A flat wheel on a bench, turned by a crank (Act 1, it takes over from the Gem Cutting Table at
the Arcana bench).

- **Set a stone.** Use a rough stone on the wheel and it lies on the lap, shown through the Worktop.
- **Choose nothing.** The pattern is the stone's purity, so the stone tells you what it can become. A cracked or
  chipped stone is a cabochon (a dome, few cells), flawed a table cut, normal a step cut, flawless a rose cut and
  perfect a brilliant (many small facets). A mineral cut `cabochon` in the roster (opaque, or with a play of light) is
  a dome at every purity, with more cells as it rises; a `whole` one (pearl) is drilled, not cut, in one use. The
  pattern is chalked over the stone's 16x16 face, like a part's sprite on the anvil (`forge/PixelFace`, the forging
  `DrawGrid`).
- **Grind.** Each use grinds the cell you aim at. A facet is done when every cell in it is ground. If you grind past
  a facet's line, the stone loses that cell, and the missing cells show on the cut gem the way carved parts show
  their tears (`forge/Carved`).
- **Finish.** When the last facet is ground, the gem pops off cut, with a grade made the way a forged part's grade
  is made: the cells kept against the pattern. A cut that loses too much drops one purity, so the stone is cut
  smaller. Grinding through the middle shatters it into gem dust. A stone not worth cutting goes under the millstone instead: two gem
  powders of its colour, each staining eight glass (`lapidary/GemPowder`, `gem_powder_gen.py`).
- **Sneak-use with an empty hand** lifts the stone back off, with its work kept on it.

Every cutter can follow the full pattern, including a brilliant. Sneak-use a loose stone on the wheel to
choose the bonus. Facet Choice also works at a grindstone or stonecutter. Use a normal click to lay the
stone. Aim for the waste outside the chalk line.
Gemcutting steadily widens the margin for a near miss, up to a third of a cell at 99. An exact hit
still wins, the heart always shatters, and the wheel ignores empty space.

**Upgrading purity** (the Gem Cutting Table's job) also happens on the wheel. Set a cut gem on the wheel, then use
the upgrade's materials on it: a second gem of the same kind and purity, the gem dust and the rarity material, read
from Apotheosis's own upgrade recipe so that its costs stay. They lie on the lap beside the gem. Then grind the next
purity's pattern over the gem. The Gem Cutting Table is hidden once the wheel lands, and its menu never opens.

The wheel also grinds the laser's **ruby rod** from red corundum (#1516).

**As built (#683, `mods/exile-tinkers` `lapidary/`, 2026-12-13; not yet compiled or booted).** The block is
`exile_tinkers:lapidary_wheel`. A cut gem carries `exile_tinkers:cut` (`GemCut`: its pattern, grade, lost cells and
cutter); a part-cut stone lifted off carries `exile_tinkers:lap_work`. Any use grinds, with no tool in hand. The
cut styles, parcels and upgrade costs are data under `data/exile_tinkers/exile/lapidary/`, written from
[progression/gems.json](progression/gems.json) by `tools/progression/gen_lapidary.py`. The upgrade costs are written
out there (gem dust 1, 3, 5, 7, 9 by step and three of the rarity material of the purity reached) and not read from
Apotheosis's recipe. A raise's materials come back if the gem is lifted before it is finished; a raise ground three
cells past its line leaves the gem at its old purity. A placed Gem Cutting Table never opens and points to the wheel
(`exile_core:retired_gem_cutting_tables`). The defaults are in
[progression/DESIGN-CALLS.md](progression/DESIGN-CALLS.md) § "The lapidary wheel (#683".

## Jewel parts

These are three new Tinkers parts on the existing stat types, so every Tinkers material works with no new stat data.
This is the gunsmithing rule.

| Part | Stats | Made by | Holds |
| --- | --- | --- | --- |
| Band | binding (any metal) | forged small at the anvil (forging row `jewel_band`), or cast in a clay mould from the crucible (copper, Act 0-1) | the jewel's material trait |
| Setting | head (any metal) | forged small (row `jewel_setting`) | one cut gem |
| Chain | binding (any metal) | forged small (row `jewel_chain`) | - |

## Jewels on the assembly bench

Jewels are a third `PlanSource` beside Tinkers' tools and the gun plans: `data/<ns>/exile_tinkers/jewel_plans/*.json`
names the jewel, its parts and its act gate. Lay the parts on a bench, the same as for a tool. The setting goes with a
cut gem already in it, and setting the gem is the vise's job. The ghost shows the jewel, and the same hammer blows
seat it. The grade is the same rule as before: the mean of the part grades (the gem's cut grade is one of them) and
the fit.

The preview shows the gems the finished jewel will carry. If a stone cannot go in the jewel, or two settings
contain the same unique stone, the bench keeps every part and offers no partial result.

| Jewel | Parts | Settings | Act |
| --- | --- | --- | --- |
| Ring | band, setting | 1 | 1 |
| Pendant | chain, setting | 1 | 2 |
| Circlet | band, three settings | 3 | 4 |

A jewel is an accessory in the pool (`#exile_core:accessories`) and in the `exile_tinkers:accessory` Apotheosis
category. Its settings are its sockets, and the gems in them are its socketed gems, so Apotheosis's own gem code gives
the effect. It rolls affixes like any accessory, and it can be a part of an accessory combination.

**Band traits** come from [material roles](progression/material-roles.md), where a metal's verb has a worn form. Two
metals have one today:

- Silver wards: undead that strike the wearer take its bane. Material roles already gives silver the warding rings.
- Electrum carries Resonance: Iron's spell gems (cast time, cooldown and the schools) work only in an electrum band or
  setting, the way Resonance parts need electrum contacts.

Any other metal makes a plain band: its grade counts and it has no verb. A metal gains a worn verb only through the
material-roles table (#404), never by a number alone.

## Setting and Prying at the Vise

Socketing (Apotheosis's smithing-table route) moves to the gunsmith's vise, as one `ItemFitter` for any item with
Apotheosis sockets: Tinkers gear, guns, accessories and jewels.

- **Clamp** the item, use a cut gem on it to lay the gem in an open socket, and strike it with a hammer to set it.
- **Pry.** Sneak-use the gap with an empty hand to lift the last gem out whole.
- **Sigils are fittings.** Strike in one Sigil of Socketing per socket, up to three. Socketwright opens
  the first two on an unsocketed item with one sigil. A Sigil of Withdrawal lifts every gem whole.
- **Replace a gem.** Pry first, then lay and strike the replacement. Swap Setting does both in one blow.
- **Make a loose setting.** Right-click a single cut gem with a gold nugget to keep the stone inside a
  setting. Test Fit previews a compatible socket on a separate piece of gear without consuming either.
- The vise uses `GemSetting` for both fitting and removal. The smithing table refuses gems.

## Left as they are

- **Salvaging Table**: it breaks affixed gear into rarity materials, which is a different job. It stays until the
  grindstone takes that job over (a separate call).
- **Gem Case**: storage.
- **Jewelry Box** (Candlelight): decor.
- The Gemcutter townsfolk and the Splinter Matriarch's cocoon.

## Work

- [#683](https://github.com/cybersicilian/exilecraft/issues/683): lapidary wheel, rough stones, cut patterns and rarity upgrades on the wheel.
- [#684](https://github.com/cybersicilian/exilecraft/issues/684): jewel parts, jewel plans, the ring, pendant and circlet, band traits, and gem bonuses for the accessory
  category.
- [#685](https://github.com/cybersicilian/exilecraft/issues/685): setting and prying at the vise, sigils as fittings, refusing the smithing-table route, and cutting the
  vials.
- [#1517](https://github.com/cybersicilian/exilecraft/issues/1517): gemstones, every gem a mineral (the roster, finds,
  parcels, gem staves on the jewel plans, the ruby rod); its pieces are listed in [gemstones.md](gemstones.md) § Work.
