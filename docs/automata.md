# Golem automata

Ian, 2026-11-29: flesh out the copper, iron and stone golems as one automata system that connects to the rest of the
pack, and "golems should have visible power cells on their back where you put in magical power cells to keep them
automated."

## The rule

A golem works only while a charged **Resonance cell** sits in the slot on its back. Each golem body brings **one verb,
taken from its material** (the material-roles rule). Without a cell, a golem keeps its own mod's behaviour. The cell is
the one upkeep all three share.

| Golem | Body (mod) | Act | Duty | What a charged cell makes it do | Plugs into |
| --- | --- | --- | --- | --- | --- |
| Tuff golem | tuff, pumpkin, wool (Friends&Foes) | 0 to build, works from 2 | **Carry** | Picks up loose stacks within 8 blocks of its post and stores them in the stockpile there, one stack a trip. Its post becomes its home, where it sleeps | Core stockpiles (`StockpileAccess`) |
| Copper golem | copper block, pumpkin, lightning rod (Friends&Foes) | 1 to build, works from 2 | **Press** | Its button presses carry power: the golem's cell is the power a `#exile_core:needs_power` switch needs, for 1 R a press. It doesn't weather while powered | Redstone on electricity (#405), Create |
| Iron golem | vanilla pattern | 1 to build, works from 2 | **Guard** | Each powered one in a town adds 5 Safety, 25 at most | Commons Safety; Command Post orders (any iron golem) |
| Nautilus golem | big nautilus lantern, dark oak planks, displayed oars (Dusty Decorations) | 1 | **Guard at sea** | It follows your boat and fights what attacks it (its own mod's behaviour); with a charged cell it is a guard like the iron golem, 5 Safety in the town it stands in, so a harbour can be guarded from the water | Commons Safety (`automata/guard` tag) |

Villagers never summon iron golems (`NoVillagerGolems`, progression hook #127): golems are built and powered.

Engineering's Clockmaker perk (level 90) is still the later, brass tier: clockwork automatons that each do one taught
task. Summoning's constructs fight and never work; these golems work and, apart from the iron guard, never fight.
Summoning's constructs are Modular Golems (metal, humanoid and dog golems built from parts at the Golem
Workbench, each part's metal its own trait; Ian, 2026-11-29). They take no cell and no duty; their wiring (Summoning XP,
whip marks, act gates, the pack's own metals) is #629. Golem-only weapons and armour are cut (rule 6): humanoid golems use your Tinkers gear,
metal and dog golems take armour as upgrades; the Golem Slicing Axe stays for its salvage verb (DESIGN-CALLS automata).

## The Resonance cell

- **Made** from a flask body (glass holds and shows) and two electrum nuggets (electrum carries Resonance) at the
  Workbench, Act 3 (electrum's act; #2251).
- **Holds** 100 R, one ordinary mana bar (1 R = 1 Iron's mana = 100 Botania mana; `magic-roots.md`).
- **Charged** by holding use to wind it from your own mana bar (Iron's Spells; `compat/irons/IronsMana`), or, from
  Act 3, by dropping an empty one in a mana pool (`resonance_cell_from_mana_pool`, 10,000 mana).
- **Spent** at 1 R per minute an awake golem works, so a full cell is about 100 minutes; a powered press costs 1 R
  more. A sleeping tuff golem, a glued one and a copper statue spend nothing.
- **Slotted** by using it on a golem; a cell already there comes back to you. Sneak-use with an empty hand takes it
  out. The cell sits in the golem's chest slot, so vanilla saves it, syncs it and always drops it when the golem dies.
- **Seen** on the golem's back, riding its body model. A charged cell glows Resonance blue (drawn full-bright); a flat
  one is dull glass.
- **Trains** Engineering once per kind of golem: the first time you slot a charged cell into a tuff, copper or iron
  golem (a first, 100 XP). Swapping cells afterwards trains nothing.

## Where the code is

| Piece | Where |
| --- | --- |
| Rules (capacity, winding, the work clock), tested | `libs/exile-rules/.../rules/automata/Automaton.java` |
| Registry and API: `duty`, `powered`, `spend`, the cell item and charge component | `mods/exile-core/.../automata/Automata.java` |
| Slot on the back, Engineering first | `automata/CellSlot.java` |
| Work step (once a second), carrier job | `automata/AutomataWork.java`, `automata/Porter.java` |
| Powered presses | `automata/GolemPresses.java`, asked by `power/PowerCells.unpowered` |
| No villager summons | `automata/NoVillagerGolems.java` |
| Cell on the back (render layer) and the item's charge model | `automata/client/` |
| Friends&Foes bodies (tuff: home, sleep, glue, held cargo; copper: weathering) | `compat/friendsandfoes/FriendsAndFoesGolems.java` |
| Iron's mana for winding | `compat/irons/IronsMana.java` |
| Guards toward Safety | Commons `town/Settlement.safetyWithGuards`, counted in `world/DailyTick.guards` |
| Duty tags (data: add any mob) | `data/exile_core/tags/entity_type/automata/{carry,press,guard}.json` |
| Ledger rows | `docs/progression/ledger/automata.csv`; iron golem rows in `vanilla.csv` |
| GameTests | `automata/AutomataGameTest.java` (cells drain, no villager summons, powered press lights a lamp, carrier fills a chest) |

## Extending it

A new golem from another mod needs only data to work: add its entity type to a duty tag. If its body has states
(sleep, statues, a held item), register a `GolemBody` for it in a compat class, as Friends&Foes does, and add its back
placement to `AutomataClient.BACKS` so the cell is drawn.

## Open

- Client look check: the cell's placement on each golem's back, the glow, the item model (#444; Lens tour
  `mods/exile-lens/tours/golems.json`).
- Drain tuning (the cell's act is settled at 3, #2251): the drain rate, a guard's Safety (#445).
- The nautilus golem is a GeckoLib model, so `AutomataClient.BACKS` can't hang its cell (only hierarchical models): it works, but the cell isn't drawn until a GeckoLib render layer exists (#676).
- Friends&Foes' other mobs (Iceologer, Wildfire, crab, glare and the rest) still need ledger rows (#446).

## The Artificers' wardens (#3486)

The golems above are built and kept by the player. The old order's own automata are another thing: hostile wardens
left standing in its halls, kingdom Automata, genus *Vigilator* (Ian, 2026-12-13). They share the golems' one idea,
that a machine is something you can switch off, and the same Resonance cell.

| Form | Role, acts | Verb | The part that ends it |
| --- | --- | --- | --- |
| Winder | swarm, 7-8 | **Wind**: runs for the nearest cold warden and winds it awake | the key in its back: broken, it runs down for good |
| Watchlamp | skirmisher, 7-8 | **Fix**: its lamp narrows on one target for two seconds, then burns | the lamp: struck, the count starts over; broken, it only walks at you |
| Usher | common, 7-8 | **Eject**: rings, takes hold of whoever is in its room and carries them out; never strikes | the gripping arm: struck, it lets go; broken, it carries nobody |
| Doorward | bruiser, 8 | **Bar**: holds a doorway behind plates that turn every blow from the front, and slams whoever stands before it | the cell on its back: broken, or pulled out from behind with an empty hand (sneak-use), it is cold for good |

**Cold until woken.** A warden stands cold where it was put and never despawns. Four things wake one: a charged
Resonance cell taken near it (lifted off the floor, or out of a chest), redstone power reaching the floor under it, a
blow, or a Winder's key. A taken cell or power wakes every warden within 12 blocks; a blow wakes the one struck and
the cluster's Winders, which then run to wind the rest. Every waking is two seconds of ticking first.

The cell pulled from a Doorward is a flat Resonance cell. They take lightning and turn blades (the kingdom's rule),
and verdigris oil strips them twice as fast (`exile_core:corrodes_double`). A kill pays beads by role, as every mob's.

Code: `mods/exile-frontier/.../wardens/` (`Wardens` registry and `stand`, `WardenEntity`, `WardenWakes`, one goal a
verb, `WardensGameTest`). **Nothing places them in the world yet**: `Wardens.stand(level, centre, door)` stands a
cluster for whatever builds an Act 7-8 Artificer hall, and that structure joins the tag
`exile_frontier:artificer_halls`, which is the pages' habitat. Each of the four has its own
model, clips and skin (`tools/textures/fauna/castings.py`, written by `tools/textures/mobs.py`; docs/creatures.md).
