# Magic meets industry (Acts 4-10)

Ian, 2026-11-29: "later game down the magic line I'd like to explore industrialization intersected with magic". He
picked all eight of the seams below from a question card the same day.

**Why this is needed.** Magic and industry meet once, at Act 3: Resonium is refined into Liquid Resonance, and Create
pipes carry it into mana pools, Source jars and the blood altar ([magic-roots.md](magic-roots.md), the Resonance
Bridge). After that the two lines run side by side. The industry weave ([weave.md](weave.md)) hands parts from Create
to Oritech, AE2, CelesTech and the rockets, and lists no magic mod at all. The magic ladder
([magic-by-act.md](magic-by-act.md)) climbs through eldritch, legendary ink and the Codex without touching a machine.

**The rule for every seam.** Each one plugs into a system that already exists. None adds a new currency, station or
machine family. The one new block is the Resonance Coil (seam 2), which Ian asked for in place of a fuel. Each keeps magic-roots' rules: one owner per verb, one recipe per item, and nothing infinite before
Act 7. Seams go both ways. Magic does work that industry can't, and industry makes what magic needs.

## Magic doing industry's work

| # | Seam | Act | Plugs into | What's built | Check first |
| --- | --- | --- | --- | --- | --- |
| 1 | **Spell turrets on the pipe.** A Create line feeds a Source jar by pipe, and the jar feeds Ars spell turrets beside it. A turret then works as a step in a production line. | 4 | Ars turrets (ledger rows kept, Act 3-4); the jar's fluid face (landed) | Probably nothing: turrets already draw from nearby jars. The work is a GameTest that pipes Resonance into a jar and fires a turret, plus a weave row | Turrets may only do verbs no machine owns, by the one-owner rule: Freeze (water to ice), Grow, Light, Conjure Water and Ignite. Break, Harvest and Place belong to Create's drills, harvesters and deployers. Decided 2026-12-09 (DESIGN-CALLS magic-industry 5): turrets run any glyph, and Source per cast is the cost. The weave row is in (Liquid Resonance → Ars Nouveau); the turret on the pipe is checked in game |
| 2 | **The Resonance Coil.** Ian, 2026-11-29: "We'll need a specific converter for Resonance into Power. I do not like just plugging it into an engine." One Exile Core block: Liquid Resonance goes in by pipe on any face, and FE comes out of every face into Oritech cables, Crafts & Additions or AE2. It only goes one way: nothing turns FE back into Resonance. | 7 | Liquid Resonance (CEI's fluid); the Act 7 FE grid (weave: Oritech → AE2) | **Built 2026-11-29:** `power/ResonanceCoil`, `ResonanceCoilBlockEntity` and a GameTest in Exile Core; the rates are in exile-rules `units/ResonancePower` (50 FE per mB, up to 2 mB a tick, a 4,000 mB tank, a 10,000 FE buffer), with unit tests. The recipe is copper plates, a Create fluid pipe, two charged certus and an Oritech magnetic coil | `ResonanceCoilGameTest` passes (2026-11-29, `-PwithMagic`). Tune the rates in play: per hour of work, burning Resonance should give less than diesel |
| 3 | **Magic cleans pollution.** An Ars ritual tablet, *Ritual of Cleansing*, burns Resonance from nearby jars to take pollution out of its chunk. Less pollution means fewer raids. | 5 | Ars' ritual brazier (the one ritual system); Core's pollution (#16); raid pressure (`exile-legends` `ThreatPressure`, which is built to take a pollution source) | One ritual (a tablet item, an apparatus recipe, and a ritual class in Core's Ars compat) | Unblocked: Core's pollution exists (#16 closed; `PollutionAccess`). Industry pays for pollution in Resonance, so a polluting base needs a garden or an altar. A machine scrubber would be a second owner, so magic is the only cleanup |
| 4 | **AE2 runs the stations.** AE2 pattern providers and Create funnels feed the mana pool (items dropped in), the enchanting apparatus's pedestals and the blood altar, so late magic crafting can be automated like any other line. | 7 | AE2 (Act 7); the three Shape stations (magic-roots) | Mostly native. The work is a check of each station in game, plus weave rows. A small adapter is needed only where a station has no item face | Whether the apparatus starts a craft from pedestals that were filled by automation, and whether the pool takes items from a funnel or chute. The weave rows are in (AE2 → Botania, Ars Nouveau, Neo Vitae); the check is in game |

## Industry making magic

| # | Seam | Act | Plugs into | What's built | Check first |
| --- | --- | --- | --- | --- | --- |
| 5 | **Charged certus is Resonium.** The Materials tab already says Act 7 Resonium is "the charge in certus quartz". A Create spout fills certus with Liquid Resonance to make charged certus, and that recipe replaces the AE2 charger's (one recipe per item). Charged certus then feeds fluix, legendary ink and grown foci. | 7 | Create filling recipes; AE2's charged certus; legendary ink (certus) | One filling recipe; cut the charger's charged-certus recipe | What else the charger makes. If nothing is left, the charger is cut, and the weave's "Oritech coil → charger" row moves to whichever part AE2 needs next. The alternative is to keep the charger and make it take Resonance, which needs a mixin, so it is not recommended Built 2026-11-29: `ae2/recipe/exile/charged_certus_quartz_crystal_filling.json` (100 mB per crystal). The charger's recipe and the Crafts & Additions tesla coil's copy are cut, and the charger keeps the meteorite compass. The cut recipe ids were checked against the pack jars: `ae2:charger/charged_certus_quartz_crystal` (AE2 19.2.20) and `createaddition:compat/ae2/charged_certus_quartz` (C&A 1.7.2) |
| 6 | **Accelerator stardust.** Oritech's particle accelerator collides each of CelesTech's space finds (stellar slag, starlight crystal, presolar grain) with charged certus into stardust, the condenser's second input. It is stardust's one route: the resonant pulverizer's three stardust recipes are cut (rule 1). Stellar matter stays a harvest from a star in space, so the trip to space is never skipped: Ian's call, 2026-11-29. | 9 | Oritech particle collisions (kept); `celestech:stardust` | **Built 2026-11-29:** `oritech/recipe/particle/stardust_from_{stellar_slag,starlight_crystal,presolar_grain}.json` (the pulverizer's counts, at speed 3000; the overcharged crystal needs 5000) | The first version (Resonium + charged certus) was a fourth stardust route and was replaced (DESIGN-CALLS magic-industry 3) |
| 7 | **Mana implants.** CelesTech's implant table makes three implants: one that grows the bar, one for regeneration, and one for cast speed. They are Iron's attributes (`max_mana`, `mana_regen`, `cast_time_reduction`) added by the implant. | 9 | The one implant system (CelesTech's, #240; Core implant rules, #19); magic-by-act finding 8 | Three implant definitions in the CelesTech adapter | Core's implant table (`exile/implants/*.json`, #240 closed) grants attribute modifiers, Iron's included. CelesTech's own implants are its items, so the three need items of their own, with sprites, and go with the call on Core's implants beside CelesTech's (#2969). Each implant adds one attribute and has no tiers. A tier that only raises the number is a stat-only collision (material roles) |
| 8 | **Reach foci from Reach tech.** Each Act 10 Reach's focus is built from its own tech material and casts that Reach's school (magic-by-act finding 10). The part is made at the Engineering bench, and the focus is assembled on the enchanting apparatus, so a Reach focus needs both skills. | 10 | The Reaches' materials (Materials tab); the foci (not built yet, #121) | Four focus recipes, once foci exist | The table below. Foci don't exist yet, and the Reaches are frozen until they are redrafted (#2286): this waits on both |

| Reach | Tech material | Focus school | The focus's verb (one each) |
| --- | --- | --- | --- |
| The Gearward (motion) | Spring steel (Tensium) | Evocation | Stores a cast and releases it on the next swing, like spring steel stores a strike |
| The Kiln (heat) | Kiln glass (Pyrrhium) | Fire | Casts without any fuel or reagent: starfire heat |
| The Stormwire (current) | Charged copper (Fulgurium) | Lightning | Chains: each cast jumps on to one more target |
| The Prism (light) | Starlit crystal (Prismium) | Holy | Splits one beam into three, like the Stellar Cannon's lens |

The verbs are proposals that follow the Materials tab's smithing column. Ian picks or rewrites them when the foci
are built.

## Enforcing it

`weave.json` lists Iron's, Ars, Botania, Neo Vitae and CEI under `magic` (2026-12-09), and
`tools/progression/check_weave.py` writes a "Magic seams" table in `weave.md`: the industry mods each magic mod
takes parts from and gives parts to, its declared hand-offs, and ISLAND for one with none. Seams 2, 5 and 6 are
checked rows (a part and two products). Seams 1 and 4 are flows, checked in game. Seam 8's parts join once the foci
exist.

## Order to build

The data-only seams come first, and the blocked ones wait:

1. Seams 5 and 6: one recipe each, Act 7-8. Built.
2. Seam 2: the Resonance Coil. Built, and its GameTest passes.
3. Seams 1 and 4: weave rows in; in-game checks left.
4. Seam 7: three implant items, with #2969.
5. Seam 3: the ritual. Built (#2989): `compat/ars/CleansingRitual` (tablet `exile_core:ritual_cleansing` at the apparatus;
   20 R every 5 seconds from jars within 6 blocks, 0.5 air per R, until the chunk is clean or the jars are dry). Its
   GameTest (`compat/CleansingRitualGameTest`) has not run yet, and its tablet sprite is still to be drawn.
6. Seam 8, after the foci and the Reach redraft (#2286).

Tracked in #558.
