# Mob rosters and scaling, Acts 0 to 5

Ian, 2026-12-15: "using Terraria as inspiration, but also drawing from other mods you can find, and other
mythological inspirations (provided you can model and design them and make them have AI, etc.), first come up with
a plan, and then execute on it on how you're going to fill out mobs in each act, especially to act 5. This also
includes mob scaling and how mobs scale as the game progresses."

This is the plan. It builds on [balance.md](../progression/balance.md) (role budgets, the yardstick, the road),
[mobs-for-scaling](../inspiration/2026-12-06-mobs-for-scaling.md) (patterns P1 to P16),
[terraria/enemies.md](../progression/terraria/enemies.md) (the row-by-row audit) and
[invasions-and-defense.md](../invasions-and-defense.md) (events). It changes no budget: windows, `rise_per_act`
and the road stay in `balance/budgets.json`, owned by the balance strategy. A new mob gets a role, a span and a
level band, never hand-tuned totals. Everything here is original: myths and other games give verbs and shapes,
never names, art or exact designs.

## Summary

The pack has 432 hostile mobs, and Acts 1 to 5 pass the floor of 40 on count. What they lack is shape. Only 3 to
21 mobs an act are ours, so most places borrow a roster instead of having one; swarms are 1 to 10 an act against
100 or more commons; and no act has a rare spawn worth a story. This plan adds 17 families of our own, 32 forms,
for Acts 0 to 5, each form with one verb and two answers in its act's kit, and fixes how mobs scale as six
layers that already exist in code or data. Wave 1 (Act 0: five families, 7 forms) and wave 2 (Acts 1 and 2: 12 forms) and waves 3 and 4 (Acts 3 to 5: 16 forms, written by four parallel workers) are built with this plan, written and not compiled. Where a built verb is simpler than a table row below, the bestiary page and the class's Javadoc are the truth.

## Where the roster stands

From `balance/census.md` and the bestiary pages, 2026-12-15.

| Act | Met | Ours | Swarm | Common | Skirmisher | Bruiser | Places with no family of ours |
|---|---|---|---|---|---|---|---|
| 0 | 16 | 3 | 1 | 10 | 4 | 1 | shore, camp at night, shallow caves, sown fields, the road at night |
| 1 | 53 | 9 | 3 | 34 | 14 | 2 | swamp, rivers, barrows and ruins |
| 2 | 90 | 15 | 4 | 59 | 22 | 5 | cave ceilings, the night sky, the Dissonance's heavy end |
| 3 | 167 | 20 | 7 | 105 | 42 | 13 | frozen sea and taiga, jungle, the wired town |
| 4 | 213 | 18 | 10 | 133 | 55 | 15 | the Sunken Foundry (all 18 are spans from earlier acts) |
| 5 | 271 | 21 | 8 | 159 | 82 | 22 | the Nether (the ash kites start at Act 6) |

Three more facts set the order of work. Act 0 is 24 short of its floor. The normaliser that puts every mob in its
role window (#2250) is written and has never been booted, so today a ported mob keeps its own numbers. And Act 4
has not one mob that is new to it and ours, in the act whose centrepiece is our own dungeon.

## What every act gets

Terraria fills a tier with layers, not with a list. Each act here gets the same seven, and the census checks them.

| Layer | Rule | Where it lives |
|---|---|---|
| Place rosters | Each headline place of the act has one family of ours, with ported and vanilla mobs as its breadth | biome modifiers, Exile Core spawn rules |
| A time or weather layer | One mob that only comes at night, in rain, snow, a storm or a sandstorm | spawn rules' `weather` key, night checks |
| A provocation | One mob the player's own work brings (P4): goods on the sand, a fire, a felled stand, live wire | per-family wake code (`WildWakes`) |
| A swarm | At least four swarm forms met, one of them new to the act | role in `mob_roles.json` |
| A bruiser with a part to break | At least four bruisers met, one new, each a PartedMob whose broken part stops its verb | `PartedMob`, `WildParts` |
| A rare spawn | One named rare mob on the mid-boss budget (30 to 60 s solo), party-scaled, with its own drop | new `rare` flag on the bestiary page |
| An event | One invasion or night event (already designed for Acts 1 to 5; Act 0 gets the Moth Night below) | Legends `invasions/*.json` |

Two rules bind every form. **One verb, two answers:** a form does one thing no earlier form does, and the act's
kit already holds two ways to beat it (balance.md's "many roads"; each new threat gets its row in `problems.json`).
**Later forms add a behaviour, never only health** (README rule 2, #3374).

## Mobs feel like Minecraft

Ian, 2026-12-15: "mobs should really feel minecrafty". Terraria, other mods and myth give the ideas; the result has to
look and act as if Mojang had shipped it. Every form, built or planned, holds to these, and `tools/textures/minecrafty.py`
checks the ones a script can check.

| Rule | What it means | Checked by |
|---|---|---|
| Built of boxes | Whole-pixel boxes, no meshes, at most 84 of them: as many as the limbs, toes and tail need to bend, never to carve detail. A box may lean where the bone does. A silhouette you can name from 30 blocks away | `minecrafty.py` |
| One texel per pixel | Skins at 16 px density, at most 24 colours with hard edges, eyes of two or four pixels. Painted as one body, light above and dark below, in steps and never in smooth gradients | `minecrafty.py` (sheet, colours), eye |
| Moves like a vanilla mob | Legs swing, heads turn, wings flap. A verb gets one short tell and one act, each a single rigid move, never a hand-keyed performance | `minecrafty.py` (idle, walk, then a tell and an act per form) |
| One idea, said in a word | Creeper: it blows up. A form does one thing a player can describe after one meeting, and its name is one or two plain English words | plan review |
| It plays with blocks | The verb touches the world's own rules: light, fire, water, crops, falling blocks, doors, items on the ground. The answer is a block you place or a thing you craft | `problems.json` row |
| Plain drops | A mob drops ordinary goods (string, bone, clay, feathers) and its beads; no currencies or tokens of its own | loot tables |
| Not grim, not cute | Odd, a little funny, dangerous in numbers. No gore, no faces with expressions, no glowing runes | eye |
| Myth is turned blocky, not copied | A knocker, a strix or a wight is taken down to one habit and one shape; no lore is needed to read it | plan review |

The first numbers (16 boxes, a 64 x 64 sheet, flat colour) were an agent's reading of the ruling, and gave striped boxes.
Ian, 2026-12-17: "all the models need better skins", "Not just bosses, but the mobs, etc." So the limits above now match
the critters of docs/creatures.md, whose rat has 42 boxes and 22 colours (agent default, Ian may overrule).

What this changes: the rare spawns and bruisers keep breakable parts, but a part is a visible box that falls off, not
a health bar. PixelLab briefs for skins ask for a flat vanilla-style entity texture, never an illustration. Forms in
the tables below whose verb needs more than one tell and one act are cut down to fit when they are built.

## How mobs scale

Six layers, in the order a player feels them. Only the fourth is new; the rest are built and need booting or data.

| # | Layer | What rises | Source of truth | State |
|---|---|---|---|---|
| 1 | The place sets the level | A mob's level (1 to 999) comes from where it stands: ring, biome, structure, dimension, depth. Never from the player | `MobLevels`, `mob_levels/*.json`, `ring_levels` | Built; dimensions and structures still owe bands |
| 2 | The role sets the numbers | Health follows the player's damage road (x1.35 an act), damage follows effective health (x1.2 an act). An on-band fight gets about 25% harder an act: hits to kill and share of health each x1.118 | `budgets.json`, `MobBudgets`, `RoleBudget` | Written, never booted (#2250) |
| 3 | The family adds verbs | A family's next form does a new thing; a young form met early has a grown form two acts on (P2, P3) | `roster.json`, this plan | 5 families built, 17 planned here |
| 4 | The pack changes shape | What spawns together changes by act: singles in Act 0, a band with a healer in Act 1, a caller plus flyers in Act 2, armoured front and soft back by Act 4, buffing casters in Act 5 | new: `exile/spawn_packs/*.json` (below) | New, data only |
| 5 | Elites and affixes | Apotheosis elites sit on every host; each act opens one or two affix verbs from the one variant table; Dissonant and Starborn are rows of it | `apothic_elites`, `mob_variants/variants.json`, `ApothicVerbs` | Landed uncompiled (#3410, #3373) |
| 6 | The world answers progress | Each boss kill opens its invasion and adds forms to old places; rare spawns sit two acts up as a "not yet"; elites and rares take health per player in range | Legends invasions, `PartyScaling`, the `rare` flag | Invasions built; party scaling is bosses only today |

**Out of band stays dangerous.** The caps (35% of health a hit for a common, 50% for a bruiser) hold on band
only. A mob two acts up can kill in a blow, and its red level mark is the warning. That is the soft gate; nothing
here hard-locks a place.

**Spawn packs (layer 4).** One small data file per act names the groups a place may spawn and their weights, so
difficulty rises by composition as well as by numbers:

| Act | Typical group | What it teaches |
|---|---|---|
| 0 | One mob, or one band of 3 to 5 swarm | Count them; keep your fire |
| 1 | Two commons and a healer or a ranged | Kill order |
| 2 | A caller, two commons and a flyer | Look up; silence the caller |
| 3 | An elemental pair that sets up each other (slick ice and a charger) | Read the ground; wear the pips |
| 4 | Armoured front, soft back, one that rebuilds the front | Pick the weapon; break the part |
| 5 | A caster buffing a pack inside a heat zone | Interrupt; fight where you choose |

**Numbers never set by hand.** A form's entity carries native attributes only as a shape (a glass cannon stays
one). Its totals come from its role's window at its level, so a re-tune of the road moves every mob at once.

## New families, Acts 0 to 5

32 forms in 17 families. "Wave" is the build order. Each family is one model with a skin per form, on the wild
fauna's pattern (`exile_frontier.wilds`: a `WildBeast` on GeckoLib with breakable parts, a tell clip and an act
clip per verb).

### Act 0, Landfall: the shore, the camp, the first cave (wave 1)

| Family (root) | Form | Role, acts | Verb | Two answers |
|---|---|---|---|---|
| Tide scuttlers (shore crabs) | Shellpicker | swarm, 0-1 | **Snatch:** takes a stack left lying and runs for the sea; killed first, it drops it | Keep stores off the sand (crate, stockpile stake); a thrown javelin |
| | Mudback | bruiser, 0-2 | **Bury:** lies under sand and heaves up underfoot; a mound and bubbles give it away | Strike the mound to bring it up dazed; walk the grass line |
| Ember moths (moths to flame) | Cindermoth | swarm, 0-1 | **Smother:** settles on the nearest fire and beats it out | Swat it (one hit); a roofed or stone-ringed fire |
| | Duskwing | skirmisher, 0-2 | **Dive:** only at someone standing in the dark | Stand in firelight; a spear set against the dive |
| Knockers (Cornish mine spirits) | Knocker | common, 0-2 | **Knock:** raps three times on stone, then a loose stone drops from the roof above you | Move on the third knock; a shield overhead; prop the roof |
| | Pitfiller | bruiser, 1-3 | **Seal:** brings down loose gravel behind you to close the way out (natural cave stone only) | Break its hands (part); carry a shovel; keep a second way out |
| Gleaners (carrion and corn birds) | Gleaner | swarm, 0-2 | **Glean:** a flock comes by day for ripening crops, not for you | A scarecrow or a struck pan scatters them; one killed scatters the flock |
| | Gallows Bird | skirmisher, 1-3 | **Scavenge:** comes down on meat left lying and eats it | Pick up what you kill; strike it while it pecks |
| Gloamhound (Black Shuck) | Gloamhound | rare, 0-3 | **Stalk:** walks when you walk at the edge of the light, charges if you run or turn your back; will not enter firelight | Back away facing it to a fire; later, kill it for the drop |

Event: **Moth Night.** On a moonless night in Act 0 a camp with three or more fires draws a cloud of Cindermoths
and the Duskwings behind them. It is the first "hold the light" lesson and needs no wall.

### Act 1, the Tolling Ring: swamp, river, the first ruins (wave 2)

| Family (root) | Form | Role, acts | Verb | Two answers |
|---|---|---|---|---|
| Mirejaws (vodyanoy, kappa) | Tadshoal | swarm, 0-2 | **Shoal:** only bites what is in the water | Stay out, or build a plank walk; fire on the surface |
| | Gulpjaw | common, 1-2 | **Tongue:** gapes, then yanks you to it from up to eight blocks | Cut the tongue (part); a shield blocks the pull |
| | Sump Matron | bruiser, 2-3 | **Swallow:** gulps one creature whole and holds it; her belly is the weak part while full | Strike the belly to be spat out; feed her a decoy animal first |
| Reedmare (kelpie) | Reedmare | rare, 1-3 | **Drag:** stands at the bank like a calm horse; touched or ridden, it carries you into deep water | Leave it be; a spear from the bank; break its mane to be let go |
| Hookburrs (clinging seed heads) | Hookburr | swarm, 0-2 | **Cling:** latches on and slows you, more for each one | Stand in water to wash them off; fire |

### Act 2, Shards and Steam: caves, barrows, the Dissonance, the night sky (wave 2)

| Family (root) | Form | Role, acts | Verb | Two answers |
|---|---|---|---|---|
| Cairn wights (Norse mound-dwellers) | Barrow Thrall | common, 2-3 | **Rise again:** the killing blow only fells it, and it gets up once | Strike the fallen body; burn it (silver is owed, [#3522](https://github.com/cybersicilian/exilecraft/issues/3522)) |
| | Cairn Warden | rare, 2-4 | **Hoard:** sleeps until a block by its cairn is broken, then hunts whoever broke it, however far | Set a block back down by the cairn; fight it in a doorway |
| Strix (Roman night bird) | Strix | skirmisher, 2-4 | **Call:** its screech marks you, and every night mob in earshot comes | Shoot it first; a roof; the Hushed brew |
| Flitterfangs (roosting bats) | Flitterfang | swarm, 1-3 | **Flush:** a colony sleeps on the cave roof; light or a heavy tread drops all of it at once | Sneak under in the dark; wake them from the cave mouth |
| Dronehorn (a Dissonance stag) | Dronehorn | bruiser, 2-4 | **Resonate:** its hum builds until shards near it burst | Break an antler (part) to detune it; fight it away from shard ground |

### Act 3, First Spark: the frozen sea, the jungle, the wired town (wave 3)

| Family (root) | Form | Role, acts | Verb | Two answers |
|---|---|---|---|---|
| Rimekin (frost spirits) | Rimeling | swarm, 3-4 | **Glaze:** freezes the ground under you to slick ice | Spiked boots; fire or salt on the ice |
| | Whiteout | skirmisher, 3-5 | **Veil:** unseen in falling snow; its breath shows | Fight under a roof or a clear sky; a thrown torch lights it |
| | Icebreaker | bruiser, 3-5 | **Shatter:** charges and breaks the ice you stand on | Fight on stone; break a horn (part) to stop the charge |
| Stranglers (hanging vines) | Strangler | common, 3-4 | **Hoist:** hangs as a vine and lifts you by the ankle into the canopy | Cut the vine (part); look up, since it sways with no wind |
| | Thorn Piper | skirmisher, 3-4 | **Dart:** each dart slows more; the third makes you drop what you hold | Cover; Poison pips; a shield |
| Coppermites (wire lice) | Coppermite | swarm, 3-5 | **Gnaw:** chews live wire and shorts the line | Insulated or bronze-cased wire; a Spark post kills them on contact |

### Act 4, the Foundry Keeper: the Sunken Foundry's own (wave 3)

| Family (root) | Form | Role, acts | Verb | Two answers |
|---|---|---|---|---|
| Castings (things the Foundry poured) | Cast Husk | common, 4-5 | **Plate:** an edge glances off its shell | A mace dents it; a war pick pierces it |
| | Pourer | skirmisher, 4-5 | **Pour:** tips molten metal that cools into a puddle of harm, then into ore you can take | Quench it with water; break the ladle arm (part) |
| | Mouldmaker | bruiser, 4-6 | **Recast:** walks to fallen Husks and stands them up again | Break its mould (part); kill it first |
| | Clinker | swarm, 4-5 | **Scale:** gathers on a Husk to re-armour it, or on you to weigh down your plate | Area weapons; a quench bath |

### Act 5, Heat and Storm: the Nether (wave 4)

| Family (root) | Form | Role, acts | Verb | Two answers |
|---|---|---|---|---|
| Cinder court (salamanders of the fire) | Emberling | swarm, 5-6 | **Kindle:** sets alight whatever it dies on | Kill it over stone; water or a blunt blow puts it out first |
| | Soot Chanter | skirmisher, 5-7 | **Stoke:** its chant makes the mobs near it burn hotter and faster | A weighted pommel breaks the chant; kill it first |
| | Scoria Back | bruiser, 5-7 | **Vent:** turns its shell and vents a cone of heat that lingers | Cool a vent (part) with water or ice to stun it; fireproof planks underfoot |
| | The ash kites move down: Pyre Kite from Act 5 | skirmisher, 5-8 | (built) | |

### What the six acts come to

| Act | Met today | New forms met | Met after | Rare spawn |
|---|---|---|---|---|
| 0 | 16 | 9 | 25 | Gloamhound |
| 1 | 53 | 14 | 67 | Reedmare |
| 2 | 90 | 17 | 107 | Cairn Warden |
| 3 | 167 | 17 | 184 | Rime Mother |
| 4 | 213 | 15 | 228 | Drop Hammer |
| 5 | 271 | 13 | 284 | Fire Eater |

Act 0 reaches 25, not 40. The Wake is one small ring and the pack's rule is "finite early", so the plan asks
Ian to set Act 0's floor at 24 with all four roles rather than pad it (call 1).

## Acts 6 to 10 in brief

These acts pass the floor and already have families of ours built or designed, so this plan adds rules, not
forms. Each gets the same seven layers, checked by the census.

| Act | Threat verbs (balance.md) | Ours today | Owed |
|---|---|---|---|
| 6 | Hunters by sound; darkness | Stonewasps, gloom skink | A rare spawn; spawn packs |
| 7 | Withering; swarms that drain | Ash kites, Artificer automata (no hall places them yet) | A hall for the automata; a rare spawn |
| 8 | Displacers; void falls | Starborn variants | The ports (Ice and Fire, Whisperwoods, Sully's) once indexed |
| 9 | Siege against your base | Moon fauna (skippers, rams, drifters, the Mare Lurker) | Spawn packs |
| 10 | Each Reach's own harm | Reach rosters, capped until #2660's models | 18 short of the floor; waits on #2660 |

## Build order and what done means

| Wave | What | Forms | State |
|---|---|---|---|
| 1 | Act 0: tide scuttlers, ember moths, the Knocker, the Gleaner, the Gloamhound; the `rare` flag | 7 | Built with this plan, uncompiled |
| 2 | Acts 1 and 2: Pitfiller, Gallows Bird, mirejaws, Reedmare, Hookburr, cairn wights, Strix, Flitterfang, Dronehorn | 12 | Built, uncompiled ([#3522](https://github.com/cybersicilian/exilecraft/issues/3522)). Moth Night (`wilds/MothNight`) and the spawn packs are written, uncompiled ([#3521](https://github.com/cybersicilian/exilecraft/issues/3521)) |
| 3 | Acts 3 and 4: rimekin, Strangler, Thorn Piper, Coppermite, castings, and the rare Rime Mother and Drop Hammer | 12 | Built, uncompiled ([#3523](https://github.com/cybersicilian/exilecraft/issues/3523)) |
| 4 | Act 5: the cinder court and the rare Fire Eater | 4 | Built, uncompiled ([#3523](https://github.com/cybersicilian/exilecraft/issues/3523)). Spawn packs and rare spawns are written, uncompiled (Core `world/SpawnPacks`, data `exile/spawn_packs`, [#3521](https://github.com/cybersicilian/exilecraft/issues/3521)); the Pyre Kite's move to Act 5 waits on Ian's call |
| With a build | Boot the normaliser (#2250) and run the wild fauna GameTests through the game slot | | Needs Ian's go-ahead for a build |

A form is done when it has: a registered entity with its verb as one goal; breakable parts where its answers
name one; a bestiary page with role, span and habitat; a level band; a Systema species row; a spawn rule; bead
drops and its own drop with a use; an Apotheosis elite host tag; a ledger row and a place on the progression
map; a `problems.json` road for its threat; and a GameTest that drives the verb. Models, clips and skins land
first as generated stand-ins (`tools/textures/`), then as PixelLab art held to `docs/sprite-style.md`, one batch
per family so a family reads as one hand.

## Calls for Ian

Defaults are in force until answered.

1. **Act 0's floor.** Set it to 24 with all four roles (default), or keep 40 and design about 15 more Act 0 forms.
2. **Rare spawns.** One named rare mob per act on the mid-boss budget, sitting up to two acts above its place as a "not yet" (default yes).
3. **Knockers and falling stone.** May a mob drop loose stone and gravel in natural caves (never within a claimed home or on placed blocks)? Default yes.
4. **Gleaners eat crops.** May a daytime flock eat ripening crops unless scared off? Default yes, with a scarecrow as the plain answer.
5. **The kites' move.** Bring the Pyre Kite down to Act 5 so the Nether has a flyer of ours on arrival (default yes).
