# Rule-1 cuts reviewed for roads (#1137, 30 Nov 2026)

Ian ruled that a second way to do a job stays when it comes from a different lens with its own verb (README rule 1's
exception, and § Principles, "Many roads, each distinct"; DESIGN-CALLS § "Many roads", calls 1 and 6). Before that,
families cut any second way. This review went through every cut and merge in `cuts.md` (6,626 rows) for cuts made
only for redundancy whose replacement is a different lens.

**Method.** Each cut row got a lens for the thing cut and for its `replaced_by`; rows cut for another rule (gear, XP,
emeralds, coins, infinite before Act 7, stat tiers, menus, loot) were set aside, and rows citing redundancy ("rule 1",
"second source", "one way", "repeats") were checked by hand. About 1,100 rows in 615 groups were cross-lens on paper;
nearly all were the same verb in another mod's skin (casings, lamps, cheeses, wires, a second gearbox). A cut came back
only when the player does something different on it (a verb, place, risk or rhythm), it keeps rules 2 to 12, and no
other restored road of the same lens already does that job (rule 1 still holds among the candidates themselves).

## Restored

| Thing | Act | Its road | Beside |
| --- | --- | --- | --- |
| Starbuncle, its charm, shards and filter scrolls (Ars) | 4 | Bind a creature to carry items between the containers you point it at | Create's belts, chutes and funnels |
| Ritual of Burrowing (Ars) | 5 | A one-off rite at the brazier digs a shaft to bedrock | The Create drill on a contraption |
| Ritual of Harvest (Ars) | 5 | A standing rite reaps and replants the crops around its brazier | The mechanical harvester |
| Slime ball from snail mucus (Spawn) | 1 | Keep snails and smelt their mucus | Hunting slimes in swamps and slime chunks |
| Wixie, its charm, shards and cauldron (Ars), with the Wixie's Enchanting Apparatus (Ars Additions) (#1155) | 4 | Bind a creature to a cauldron that crafts the item on a signalled pedestal from the containers around it | Create's mechanical crafter |
| Ritual of Locate Structure and its wayfinder (Ars Additions) (#1155) | 5 | Offer a token of a place at the brazier and take back a needle bound to the nearest one | The survey desk's maps, drawn by travelling |

How: the ledger rows are keep or recipe; the Ars recipe rules no longer remove them
(`tools/progression/generators/ars/ars_data.py`, folded into `recipe_rules/progression/ars_nouveau.json`); both rituals'
recipes swap the cut iron pickaxe and iron hoe for a Tinkers pick head and small blade (rule 6). The charm gets a new
apparatus recipe (a source gem and four gold, gold as gilding) so it needs no wild starbuncle; wild spawns stay off and
Ars' own shard recipe stays to remake a fallen starbuncle's charm. None of the four answers a problem in
`problems.json` (they are jobs at Acts 1 to 5), so the register is unchanged. They are known roads, not the expected answers:
the jobs stay open to any approach (README § Principles, "Open problems, not prescribed answers").

Settled in #1155. **The Wixie** comes back with its brewing off: Ars has no config key for the cauldron's potion
mode, so Exile Core's `WixieNoBrewMixin` makes the cauldron find no recipe when asked for a potion (effects stay Exile
Core flasks, #63). Ars' own road stays: dispel a witch below half health for wixie shards, then the charm at the
apparatus, its emerald (rule 8) and brewing stand (cut) dropped for gold (gilding) and nothing; the charm on a cauldron
makes the Wixie's cauldron, and on an apparatus the Wixie's Enchanting Apparatus, which now has a source. The wixie hat
and thread stay cut. **The locate ritual**, checked against the indexed jar (`ars_additions-1.21.1-21.3.0`): its tablet
took the cut wayfinder and a vanilla compass, now an amethyst shard (amethyst tunes) and the pack's brass compass; of
its fifteen places, the pillager outpost's emerald becomes a dark oak log (rule 8) and the arcane library, whose
structure is cut, stays off. It locates, so nothing infinite (rule 5), no gear (rule 6) and no XP (rule 8); the
brazier puts it at Act 5. Its output, the wayfinder, is kept; its own recipe (amethyst in gold) stays off, so the rite
is its only source. It is the one magic road to a place; the Wayfinder item, Goety's rituals and the Arca compass stay
cut below.

## Kept cut, and why

| Cut (family) | Why it stays cut |
| --- | --- |
| Bookwyrm, Storage Lectern, Repository, Warp Index (Ars); Corporea (Botania); Sigil of Bound Treasures (Neo Vitae) | One road: a terminal over many containers, the drawer controller's and AE2's verb in another skin |
| Botania's Open Crate, Daffomill, Red String, Force Relay; Neo Vitae's Teleposer | Same lens as the restored Starbuncle (magic moving items), or Iron's ender school |
| Botania's Crafty Crate and Manufactory Halo; Neo Vitae's Sanguine Crafter | Magic autocrafting is one road, and the Wixie is it (#1155) |
| Starbuncle Wheel (Ars Creo); Mana Fluxfield (Botania); honey and furnace generators (Complicated Bees); wind turbine (Weather 2) | Free power before Act 7 (rule 5), or the Resonance Bridge (#384) already is the magic road to current |
| Glyph: Fell (Ars) | Dynamic Trees already fells the whole tree from one cut: the same verb with range |
| Athanor, ore fragments and dusts (Neo Vitae) | The same verb (grind ore to multiply it) at a re-skinned station |
| The Wayfinder's own recipe (Ars Additions), Goety's locate rituals and Arca compass | Same lens as the restored locate ritual (#1155); one magic road to a place |
| Goety's witch brewing, Botania's brewery and incense, Neo Vitae's flasks, Herbal Brews' cauldron | Same lens and verb as Exile Core's cauldron (alchemy) |
| Soul Menderer and dark anvil (Goety), Aether's altar | Repair is Tinkers' and runs through the head material (rule 11); a mender makes materials moot |
| Spellbinding Cloth (Botania) | A second disenchanter: the same verb as the grindstone |
| Cocoon of Caprice, Dreadthorne, Pollidisiac (Botania); feeding trough and fodder (Quark, Supplementaries) | Mob farms and unattended breeding before Act 7 (rule 5) |
| Water and lava sigils (Neo Vitae) | Infinite fluids before Act 7 (rule 5) |
| Uncrafting table (Twilight) | Salvage, but a duplicator through mismatched recipes (rule 5) |
| Ore magnet (Twilight) | Pulls whole veins from range: effortless mining, no new verb |
| Create: Ultimate Factory's transmutations; Create filling glowstone, redstone and gunpowder | Make world-only or Act-gated materials from cheap ones (rules 5 and 12); recipes, not roads |
| Emerald resource node (Oritech) | The deep drill already is the tech road to renewables; emerald would be one more output on it, not a road |
| Synthetic leather and string (TFMG) | An Act 7 substitute for Act 0 materials: answers no problem at its act |
| Mob-drop recipes for bone meal, rotten flesh, chain, wool, TNT (Spawn, Species) | Acts 0 to 3 stay simple (DESIGN-CALLS § Many roads, call 2); a second recipe for a cheap item plays no differently |
| Scroll merging (Iron's) | An anvil combine that costs XP (rule 8) |
| Implanted pockets (CelesTech) | More slots is a number (rule 2) |
| Create Stats' electric kitchen | The same verb (cook) on another stove |
| IE's machines, hemp and fluids; TFMG's oil, electricity and engines; Create add-on casings, gearboxes, lamps, windows, sheet metal; food duplicates | Same lens, same verb |

Rule-1 cuts in families not listed here were same-lens on inspection and are unchanged.
