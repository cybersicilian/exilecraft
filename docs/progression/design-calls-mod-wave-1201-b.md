# Design calls: mod wave 1201-b (two mods Ian listed, 1 Dec 2026)

Kept apart from [DESIGN-CALLS.md](DESIGN-CALLS.md), which is over its 60 KB budget. Ian listed Goety: Awaken and Cosy
Critters & Creepy Crawlies. Every call below is a default by the content rules (README § "Rules every family
follows"), and each can be reversed by the line that names it. Generator:
`tools/progression/generators/_waves/fit_wave_1201_b.py` (no content index needed: the config, four fauna ledger rows,
the fauna matrix exclusion).

## Cosy Critters & Creepy Crawlies: the wild's tells (client only, Act 0)

Modrinth `cosy-critters` 0.3.3 (MIT, PigCart), client only. It adds **particles, not mobs**: nothing spawns on the
server, nothing has an entity, item or drop. That settles most of the fauna questions at once:

- **No overlap with the fauna mods.** No animal is added twice, because none is added at all. Critters you collect stay
  where they are: Bok's butterflies, Critters and Companions' dragonfly and jumping spider, Aquamirae's golden moth,
  Alex's Caves' gloomoth (jar_catchable, Better Fishtanks).
- **Nothing to catch.** A net or jar can't take a particle, so no `jar_catchable` or `betterfishtanks` tag applies.
- **No Systema name.** The Systema names mobs; these are not mobs. If one ever becomes an entity (a future version, or
  our own critter), it gets a name then.
- **No drops, no XP.** Particles drop nothing.

Its verb is **the tell**: each effect gives away something nearby, which is a road for the stealth, hunting and
exploring lenses without adding a system.

| Piece | Act | Call | Verb |
| --- | --- | --- | --- |
| Birds | 0 | Keep, capped at 32 (default 50) | Flocks over forest, taiga and jungle (its own biome list, `#c:is_forest`, `#c:is_taiga`, `#c:is_jungle`; Frontier's Verdigris Wilds and Redwood Grove carry those tags) land on leaves and scatter when a mob, player, vehicle or arrow comes within 10 blocks: a burst of birds gives away movement under the trees |
| Moths | 0 | Keep | Circle any light left open to the sky at night: a lit torch or window shows from afar |
| Tiny spiders | 0 | Keep | Crawl out of cobwebs over walls and ceilings: a web shows before you walk into it |
| The Hat Man | - | Cut (off: the mod's own default) | A sleep-paralysis jump scare with no verb. The pack's horror is Exile: SCP's |

1. **Config** (`pack/config/cosycritters.json`): only the top-level switches are written. The mod reads it with Gson
   into an object built by its no-arg constructor, so the flocking block and the biome and block lists keep the mod's
   defaults. Birds are capped at 32 for the look pass's particle budget (#36), as Particle Rain was capped at 1000.
2. **ROSTER section:** "Look, sound and feel (client only)", beside Particular Reforged (whose fireflies are a different
   particle at dusk) and Particle Rain; not "Fauna", which is for mobs.
3. **Ledger:** four `mechanic:cosycritters:*` rows in `fauna.csv`; the matrix lists the mod under fauna's `excluded`
   (client only, nothing made or taken).
4. **In-world checks** ([#1460](https://github.com/cybersicilian/exilecraft/issues/1460)): the partial config loads,
   the flocks show over Frontier forests, fps cost within budget, Iris and Flerovium render it.

## Goety: Awaken: cut (Ian, 2026-12-01: "ditch Goety: Awaken")

No port; [#1461](https://github.com/cybersicilian/exilecraft/issues/1461) closed as not planned. The notes below are kept as the record of why it could not load.

Modrinth `goety-awaken` (LGPL-2.1-only, kloati) has only Forge 1.20.1 builds (latest 26.11.1, 10 Nov 2026), and its
`mods.toml` asks for Goety `[2.5.60.0,)`, the 1.20.1 line. The pack pins Goety 3.2.3 on NeoForge 1.21.1, so it cannot
load. Not added; the port is [#1461](https://github.com/cybersicilian/exilecraft/issues/1461) (about 1,490 Java files,
290 recipes, 24 structures: weeks of work, so it waits for Ian's word).

How it fits if ported, the same way Goety was fitted ([families/goety.md](families/goety.md)):

| Piece | Act | Call | Verb or reason |
| --- | --- | --- | --- |
| Servant forms (about 60: vanilla, illager, Goety and Dungeons mobs bound as servants) | 5-8 | Keep | Bind the dead: more bodies for Goety's necromancy, each at its source mob's act; `#goety:servants` already joins the Command Post |
| Summon and convert rituals | 5-8 | Keep at the dark altar | Binding a living mob stays the altar's job (as Goety's 54) |
| New spell foci (death ray, seismic monolith, transfiguration, fang traps...) | 5-8 | Keep | Channeling's fourth cast mode, each at its ritual's craft-type act (`CRAFT_ACT`) |
| Its crafting rituals | 5-8 | Merge onto Ars' apparatus | One assemble-around-a-core station (#646) |
| Bosses (Nameless One, Giant Ghast, Rampart Captain, Dame Fortuna, Rosalyne, Prophet, Tower Witch, Arch Illusioner) | 5-8 | Keep, bosses family places them | Epic, fair fights beside rungs 5-8 |
| Its 24 structures (Ominous Castle, Absolute Citadel, Tidal Tomb, Boreal Spire...) | 3-8 | Keep, in the Frontier and Hardlands rings | Natural spawns off, as Goety's |
| Grimoires (iron to ruby) | - | Cut | Staff-like boosters: the Dark Wand is the one caster (rule 2) |
| Robes, turbans, weapons, the harp crossbow, arrows | - | Cut | Tinkers + Apotheosis (rule 6) |
| Ender storage books | - | Cut | Storage is AE2's and the backpacks' (rule 1) |
| Trial spawner and vault copies | - | Cut | Loot is Lootr's and the structures' |
| Enchanted books, emerald grimoire, emerald inputs | - | Cut or jade | No XP enchanting, emeralds are a gem (rule 8) |
| Taboo blocks, decor, music discs, paintings | 5 | Keep as looks | Decor sets |

Its `forge:` tags become `#c:` and its brewing pools stay as mob attacks (the witches' brews are not player brewing,
which Goety's fit cut).

## ROSTER rows (for the merge; this lane does not edit ROSTER.md)

Under "Look, sound and feel (client only)":

| Cosy Critters & Creepy Crawlies | `cosy-critters` | 0.3.3+1.21.1-neoforge | MIT | Client only (Ian, 2026-12-01). Ambient particles, not mobs: bird flocks over forests that scatter when something moves near, moths at lights open to the sky, tiny spiders out of cobwebs. Each is a tell; nothing to catch or name (the collectable critters stay the fauna mods'). Birds capped at 32 (default 50), the Hat Man off (`config/cosycritters.json`). Calls `design-calls-mod-wave-1201-b.md`; checks #1460 |

Under "No NeoForge 1.21.1 build found":

| Goety: Awaken | Forge 1.20.1 only (Modrinth, through 26.11.1), needs Goety 2.5.x; LGPL-2.1 | Cut, no port (Ian, 2026-12-01: "ditch Goety: Awaken"; #1461 closed) |
