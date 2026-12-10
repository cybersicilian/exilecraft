[← 02-whats-in-the-pack (index)](../02-whats-in-the-pack.md)

## CelesTech evaluation

CelesTech fits as the endgame tech tier, with conditions. It's a NeoForge 1.21.1 space tech mod: you shoot stars down for energy, send mining rockets to asteroids, fit body implants, and run combat drones. Its multiblocks build themselves from holograms.

| Check | Result |
| --- | --- |
| 1.21.1 NeoForge | Yes, and only that (needs GeckoLib 4.9.3; Curios optional) |
| Maturity | 0.1.8 alpha, created about 9 days ago. The author calls the balance rough and the art placeholder |
| License | All Rights Reserved. Ian's call (28 Nov 2026): we fork it for the group's personal use only and never publish it. Since the license is ARR, we also message the author, RushOnly, to ask; the Discord is linked on the mod page |
| Cohesion risks | Unlimited asteroid ore undercuts the material ladder. Its crusher and arc furnace duplicate Oritech's ore processing. Implants add a second stat system. It says more tools and gear are coming, which the gear rule forbids |

How we'd make it fit:

- **Placement:** it's the tier after AE2. Star energy powers the late tier, and the top map device tiers need stellar matter or black hole parts.
- **Ore:** asteroid rockets only return materials that maps don't drop. Exotic materials stay map-only.
- **Processing:** pick one ore chain. Oritech keeps ore processing, and CelesTech's crusher and arc furnace are cut back with recipe edits.
- **Implants:** they read and write Exile Core stats, and some count as talent keystones. Plain stat-boost implants are removed so there's one stat system.
- **Gear:** any CelesTech tools or armor are removed, or turned into Tinkers materials and modifiers, as the gear rule says.

With a private fork, these changes go into CelesTech's own code instead of being worked around: asteroid loot tables, implants writing Exile Core stats, its gear removed, and its machines merged into the shared ore chain. Risk: the upstream alpha will keep changing, so the fork tracks it and we rebase on each release we want. Oritech stays the fallback late tier.

### One space spine: Ad Astra against CelesTech, Creating Space and Cosmonautics (#333)

Checked on Modrinth on 2026-11-29. There is one space spine, so one mod leads each job and the rest are routes into it or stay out.

| | Ad Astra | CelesTech | Creating Space | Create Cosmonautics |
| --- | --- | --- | --- | --- |
| NeoForge 1.21.1 | Yes, 1.16.26 (2026-09-13), stable; needs Resourceful Lib, Resourceful Config, Botarium | Yes, only that; 0.1.10 alpha | Yes, 1.7.23 (2026-10-21) | Yes, only that; 26.08.307 beta |
| License | Terrarium Licence: pack use only, no modified copies | All Rights Reserved; private fork, never published | MIT | GPL-3.0-or-later |
| Content | Four rocket tiers, a rover, space suits, oxygen distribution, fuel refining, its own generators, cables and machines, three metals (desh, ostrum, calorite), about 250 building blocks, five bodies (Moon, Mars, Venus, Mercury, Glacio) | Star power, uncrewed asteroid missions, implants, drones, the Stellar Cannon | Rockets built as Create contraptions, three planets | Crewed rockets on Sable physics, titanium, orbit and the Moon |
| Fit with Oritech FE | Botarium speaks FE, but its generators, cables and processing machines make Oritech's outputs a second way (rule 1) | FE; its crusher and arc furnace are already cut back to Oritech's chain | Create rotation only, no FE | Create kinetics; the weave hands CelesTech's titanium into its hull alloy |
| Acts 8-9 ladder | A whole second ladder: its metals collide with ours (rule 11), its space suits are gear outside Tinkers (rule 6) | Already placed: Act 8 star power, Act 9 space tier | Would duplicate Cosmonautics' rockets | Already placed: Act 9 rockets |
| Server cost | About ten more dimensions (each body and its orbit), each generated and ticked | No new dimension | Three planets and their orbits | Sable steps once per tick; one Moon |

**Recommendation: Ad Astra stays out.** It would be the most finished space mod in the pack, but every job it does is already someone's: Cosmonautics flies the crew to orbit and the Moon, CelesTech owns star power and the late machines, Oritech owns ore processing and power, and Tinkers owns suits. Taking it would mean cutting most of it back to its planets, and its licence forbids the fork that would need. Nothing else changes: the late-tech call (Cosmonautics for crewed flight, CelesTech for the rest, Creating Space cut) stands. If the Moon alone ever feels thin, Ad Astra's planets are the one piece worth asking its authors about.

## Frontier track: Terraria-style bosses, biomes and town folk

This track brings Terraria's kind of play into the pack: summonable progression bosses, biomes you notice the moment you walk in, and town folk who move into houses you build (Ian, 28 Nov 2026). It starts at Terraria 1.1.2 scale, a handful of early bosses, and grows toward Calamity and Thorium scale over later waves.

What we take is the genre and its mechanics, not the game. Nothing uses Terraria's names, characters, art, music or boss designs. Every boss, biome and resident is our own, told through the Starfall story, and built to the pack rules:

- Loot is Tinkers materials and parts, Apotheosis gems, Exile Core currency and flasks. No boss drops a finished non-Tinkers weapon.
- Every boss drops a core that opens a tech tier, so fighting and building climb together (see the spine).
- Summons are crafted from the current tech tier's parts. You build the thing that calls the boss.
- Residents sell and repair through the pack's own systems: Tinkers parts, Apotheosis rerolls, flask refills, Create parts.

It lives in one new mod, Exile Frontier (working name), which depends on Exile Core and shares its room scanner with the Eco-style housing that sets skill XP multipliers.

## Boss roster

This is the detailed roster behind the spine's ladder; the spine diagram stays the one picture. Our first four bosses open the ladder, before the Slag Regent, the Gale Orrery and Mowzie's bosses. The vanilla Warden, Wither and Ender Dragon become real boss fights with fixed arenas, boss bars and guaranteed cores. Beating the Ender Dragon is the hardmode switch: in the story it breaks the seal on the sky and starts the Second Starfall.

| Order | Boss | Where and how it's called | Core it drops | What the core opens |
| --- | --- | --- | --- | --- |
| 1 | The Tolling Ring (ours) | Surface, at night, with a Cracked Tuning Fork | Tuned Core | Starfall craters begin; Create brass tier |
| 2 | The Splinter Matriarch (ours) | Deep in the Dissonance, after three Discord Hearts are broken | Splinter Core | The Harmonizer (purifier); Shardglass Tinkers material |
| 3 | The Mossback Engine (ours) | Verdigris Wilds shrine, by repairing its heart with Create parts | Gearwork Heart | First electricity (Crafts and Additions) |
| 4 | The Foundry Keeper (ours) | The Sunken Foundry dungeon, called by the bound Archivist | Keeper's Crucible | Tinkers foundry and alloying; opens the Descent, the first way down: into the Undergarden, and through its floor to the Nether |
| 5 | The Slag Regent and the Gale Orrery (ours), with Mowzie's bosses beside them | Regent: the Nether landing's cold great furnace, relit with Keeper's Crucible metal. Orrery: above a mountain peak in a thunderstorm, with a Storm Lens on a lightning rod. Mowzie's: their own structures | Regent's Ember, Orrery Gimbal (Mowzie's: their cores, spine thread) | Ember: Cinderite, the first Nether-side Tinkers metal, which cuts Foundry stone (#65), and Create's superheated tier. Gimbal: Exile Tinkers' first wings |
| 6 | The Warden, reworked | Ancient City arena, called with a Sculk Tuning Bell | Echo Heart (Deeper and Darker's Heart of the Deep, renamed; it also lights the Otherside portal) | Echo resonators: enchanting and Ars tier; the Otherside, the Warden's realm (#328) |
| 7 | The Wither, reworked | Nether fortress altar | Nether Star | AE2 and Oritech power |
| 8 | The Ender Dragon, reworked | The End | Seal Shard | Hardmode: the Second Starfall begins |
| 9 | Second wave (later): three war engines of the old artificer order: the Sapper Leviathan, the Crane Foreman and the Iron Harrier | Woken by the Second Starfall, each called at its buried hangar | One core each: Leviathan Core, Foreman Core, Harrier Core | Late tech, the CelesTech space tier |
| 10 | The Hollow Star | In the Dark Realm, opened by the four Reach keys | None: the end of the pack | The ending |
| 11 | Afterlight (optional): three Echoes of the fallen stars, then the Archon, the artificer who sealed the pods | Echoes in the emptied Dark Realm; the Archon in the twelfth cryopod, sealed under the Wake Hall floor until the Hollow Star falls | Echo Cores; the Archon's Key | The Starforge (top Tinkers tier) and the Recurrence |
| 12 | The Recurrence (boss rush) | The Wake Hall's pods, set with the Archon's Key: every boss in ladder order, back to back | None: a trophy | Recall: step back into your cryopod at will |

Later waves add bosses between rows 5 and 10 until the roster reaches Calamity and Thorium size. Each new boss must take a row with a core and a gate, or it doesn't go in.

## Calamity and Thorium scale (Ian, 29 Nov 2026)

The ladder, the fighting roles and the difficulty modes now take their structure from two Terraria mods, Calamity and Thorium (Ian, 29 Nov 2026). We borrow their shape, never their names, sprites or bosses. L\_Ender's Cataclysm, the Minecraft mod, is out of the pack: the word meant Calamity all along. Its rung-5 slot goes to two of our own bosses (table above).

| Idea | Where it comes from | Our version | Where it lives |
| --- | --- | --- | --- |
| A long post-finale tier | Calamity's bosses after the Moon Lord | Afterlight (after the Hollow Star, Act 10): three Echoes of fallen stars, then the Archon in the twelfth cryopod | Exile Frontier |
| Boss rush | Calamity's Boss Rush | The Recurrence (post-finale, Act 10): every boss in ladder order in the Wake Hall arena. Your Iteration counts deaths; three ends the run | Exile Frontier |
| Difficulty modes that change fights | Calamity's Revengeance and Death | Resonance modes: Standard, Dissonant, Hollow (below) | Exile Frontier, with Core for Adrenaline |
| Rogue class | Calamity's rogue | Rides Blades: thrown blades and Stealth | Exile Core and Exile Tinkers |
| Healer class | Thorium's healer | Rides Channeling: ward spells that mend allies limb by limb | Exile Core |
| Bard class | Thorium's bard | Rides Summoning: Tinkers instruments that play songs for the group | Exile Core and Exile Tinkers |
| More early and mid bosses | Thorium's early roster and Calamity's hardmode | Rung 5 gets two of ours; later waves fill rows 5 to 10, each with a core and a gate | Exile Frontier |

**Resonance modes.** The group picks one at the Wake Hall's control panel. It can be raised at any time, and lowered only while no boss has fallen since the last change. Each step changes how fights play, not just their numbers:

- **Standard:** the fights as written.
- **Dissonant:** every boss gains a third phase with new attacks: the Tolling Ring's bells ring in pairs, and the Keeper pours crossed lines. Players gain Adrenaline, a meter that fills while you stay in a boss fight without dying. Spend it on a burst dodge that passes through attacks. Dissonant bosses also drop one Tinkers modifier found nowhere else.
- **Hollow:** Dissonant, plus the arena seals until the fight ends, and each boss learns one counter per fight. Stand still and it pours where you stand; keep your distance and it closes in.

**Classes ride skills.** The Fight area keeps its seven skills, so there are still 21 skills in three areas. Each class is a branch of an existing skill, with its own verbs:

- **Rogue (Blades):** Tinkers throwing knives and chakrams. Staying unseen or unhit fills Stealth. A throw at full Stealth is a stealth strike, and each head material gives it its own effect.
- **Healer (Channeling):** ward spells that heal and shield allies, aimed at a limb, through the per-limb health system. Radiant bolts that hurt a target mend allies standing near it. Healing others trains Channeling.
- **Bard (Summoning):** instruments (horn, drum, lute) as a Tinkers tool type built from parts. Playing in rhythm with the beat fills Inspiration, and each song spends it on one effect for everyone in earshot: faster mining, a guard stance, sprint without stamina.

Each class also gets an accessory family of its own (quivers and sheaths, censers, reeds and strings) in the accessories system.

## First wave: four early bosses

The first wave is four bosses for the copper-to-brass era, each tied to one place and one tech gate. Each fight has two phases, a boss bar and an arena rule (it can't be cheesed from a hole). Each drops its core, a Tinkers material, a trophy part and Apotheosis gems.

**1. The Tolling Ring.** A floating ring of cracked bronze bells that wakes on cloudless nights, when Resonance is loudest. You call it with a Cracked Tuning Fork (copper, andesite alloy, a Resonant shard from ores). Phase one: it circles and drops shockwave rings you jump over. Phase two: the bells break off and hunt you one at a time while the ring hums. Drops: Bellbronze (a Tinkers head material whose hits ring nearby enemies), the Tolling trophy hammer head, a common Apotheosis gem, Tuned Core.

**2. The Splinter Matriarch.** A brood mother of crystal spiders who nests in the Dissonance, where Resonance went sour. Discord Hearts sit in the biome's chasms and chime as you get close. Breaking one drops loot and may spawn a meteor-like Starfall; breaking the third calls her. Phase one: she rides the chasm walls and spits shard volleys. Phase two: she shatters into a swarm and reforms. Drops: Shardglass (Tinkers binding and armor material), a Dissonant gem, Splinter Core.

**3. The Mossback Engine.** A walking artificer machine, overgrown and asleep in a Verdigris Wilds shrine. You wake it by repairing its heart: Create cogwheels, a shaft and a brass hand fitted into the shrine. Phase one: it slams and rolls, crushing vines that root you in place. Phase two: its moss burns off and it vents steam across the arena. Drops: Verdigris alloy (Tinkers material, grows back durability in sunlight), Gearwork Heart.

**4. The Foundry Keeper.** A grey cast-iron automaton with copper fittings and a fireclay crucible, bound to guard the Sunken Foundry, the old order's bell foundry; it glows only with its heat. The Archivist is chained to his ledgers in the Archive, the first hall under the Wake Hall. Talk to him at night and the Keeper comes for you. Phase one: it pours molten metal channels across the floor. Phase two: it casts copies of your own Tinkers tool and throws them. Drops: Keeper's Crucible, Scorchsteel (Tinkers material), a rare gem, and the lower halls open, with the Mechanist captive inside and the Descent at the bottom, down to the Undergarden.

Numbers like health, damage and timing get set in the first playtest, scaled for four players.

## The four Reaches and the Dark Realm

Before the Hollow Star come four pillar-style challenges (Ian, 28 Nov 2026): four whole dimensions, each the size of the Nether or the End, each ending in a boss that drops a key. The four keys together open the Dark Realm, where the Hollow Star waits. They sit on the ladder after the second wave and before the finale, and the four can be done in any order, by the whole group or split up.

In the story, Resonance answers to four forces: motion tunes it, heat refines it, current carries it, light shows it. When the stars fell, the four that carried each force most strongly fell through the world and out the other side, and each made a world of its own. These are the Reaches. The Hollow Star has drawn a little from each, and taking back all four keys is what lets you reach it.

| Reach | What it's like | Gate you build to get in | Boss and key | Tech it feeds |
| --- | --- | --- | --- | --- |
| The Gearward (motion) | Floating islands of giant stalled clockwork in a wind-torn sky; gears you ride, gusts that throw you | A Create kinetic gate driven by a huge stress load | The Escapement, a clock-giant who stops and starts time in its arena. Key of Motion | Create's top tier, Aeronautics, kinetic implants |
| The Kiln (heat) | A sea of molten glass under a black sky, with floating forges and slag reefs | A Tinkers foundry gate fed superheated alloy | The Crucible Wyrm, which swims the glass sea. Key of Heat | Top Tinkers alloys, Oritech's heat chain |
| The Stormwire (current) | Copper spires hundreds of blocks tall, lightning that arcs between them, storms that charge your gear | A power gate fed a huge FE draw through AE2 and Oritech | The Arc Tyrant, which rides the lightning between spires. Key of Current | AE2 and Oritech's top tier, energy weapons as Tinkers modifiers |
| The Prism (light) | A world of starlit crystal where light bends, shadows hide things, and mirrors open paths | A CelesTech optics gate aimed by star power | The Prism Choir, a crystal echo of the first boss. Key of Light | CelesTech's top tier, star implants |

Exotic materials, one per Reach, placed through the ore table: spring steel (the Gearward), kiln glass (the Kiln), charged copper (the Stormwire), starlit crystal (the Prism). Each Reach is built to Nether or End scale: three or four biomes, about eight to twelve mobs of its own, three or more structures (a stronghold-sized citadel among them), its own ores (through the ore table), fish, accessories, a resident who can be rescued there, and its own currency drop for Exile Core. Each also has a mid-boss guarding the citadel, so the Reach plays like a short act, not a single fight.

The Dark Realm. The four keys are set into the Stellar Cannon, and firing it tears a way into the Dark Realm: a starless void of drifting rubble lit only by the Hollow Star itself. It has no biomes to farm, only the approach and the arena, so the finale stays a single event the group does together. Beating the Hollow Star ends the Ledger.

The Reaches are big. Each one is planned as its own release after the first waves, built one at a time and playtested before the next.

## Frontier biomes

The track adds two biomes, one world event and one dungeon. They're placed with TerraBlender so they sit inside the Tectonic and Terralith world (terrain and ores are owned by "World and ore generation"). Any ore they need goes through that section's ore table, keyed to boss rungs.

| Place | What it is | Look | Why you go |
| --- | --- | --- | --- |
| The Dissonance | A spreading biome where Resonance went sour. It creeps slowly through stone and grass, faster after the Second Starfall | Ink-violet stone, chiming crystal spires, a low hum | Discord Hearts, Shardglass crystal clusters, the Splinter Matriarch |
| Verdigris Wilds | A hot, wet overgrowth on old artificer ruins, green with copper rot | Verdigris copper, cogvines, steam vents | Verdigris ore, ruin loot, the Mossback Engine shrine |
| Starfall craters (event) | After the Tolling Ring falls, a star may land at night. It leaves a hot crater for a few days | Glassed sand, starlight glow | Starglass, the first star-sourced material |
| The Sunken Foundry (dungeon) | One per world, at the world's center (0, 0). The old order's great bell foundry, sunk by its own hand as it cut its furnaces down after heat that isn't Resonance; the Descent at its bottom lands in the Undergarden, with the Nether one layer further down | Soot-black bellstone, cobalt-glazed tile, bronze bands, rust firebrick; Resonance-lit vents in the deep | The Foundry Keeper, the Archivist and Mechanist, dungeon loot |

The Sunken Foundry is the pack's great dungeon and the first way down (Ian, 28 Nov 2026). Normal Nether portals are disabled: portal frames won't light. The Foundry sits at the world's center, its upper halls open from day one, and the Keeper guards the way down. Past him the lower halls hold harder rooms, loot and the Mechanist, and at the bottom the Descent lands in the Undergarden at (0, 48, 0); the reworked Nether lies under the Undergarden's floor. In the story, the order sank the Foundry itself, cutting its furnaces down after heat that isn't Resonance, and the Descent is the shaft they cut (docs/lore/foundry.md). The Nether's own terrain rework belongs to "World and ore generation"; the Foundry, the Descent and the portal lockout are built in Exile Frontier.

**The Foundry's shape (Ian, 28 Nov 2026).** The Sunken Foundry is also the pack's opening. From the top down:

- **The Wake Hall** sits on the surface and is the world spawn. Every player first wakes in a sealed cryopod there, and the glass shatters as they come to. Eleven pods line the walls, and late arrivals share them.
- **The upper halls** follow, down a spiral stair: the Archive (with the bound Archivist) and the Keeper's Hall.
- **The Keeper's Seal** plugs the stair until the Keeper falls.
- **The labyrinth** lies beneath. It is an irregular 3D maze of up to four overlapping layers, joined by level corridors, ladder shafts and long stair galleries that cross over and under other rooms. It holds dead-end vaults behind Cast Locks, and the Descent is in the room farthest from the way in.

The dungeon is built of Foundry stone, the pack's answer to Terraria's dungeon brick. It is blast- and Wither-proof, no vanilla mob spawns on it, and without a strong enough tool it takes about an hour to mine one block. Only a tool from beyond the Foundry (a Nether-side Tinkers material, to be decided) cuts it at a normal rate. Its monsters come only from the Foundry's own spawner (issues #65, #66, #67, #56).

Purifying is tech, not ritual. The Harmonizer is a Create nozzle fed tuned solution through pipes, and it turns Dissonance blocks back as it sprays. Spread is a slow block-tick conversion with a game rule to tune or stop it, so the group can control it on the server.

## Town folk and housing

Town folk are the named specialists among the pack's townspeople: they move into rooms you build, then sell, repair and help. Villagers and town folk are one townsperson system in Exile Commons, with relationships and refused service (see the villages and economy section); Frontier supplies the specialists as data, with their arrival rules. Room validity and value come from Exile Core's room scanner (see Room scanner spec under "Skills, meals and homes"), the same one that sets the home XP multiplier. Exile Frontier only adds what residents need on top of it.

What residents add on top of a valid room:

- One resident per room. A room someone claimed as their own home can't be taken by a resident.
- Some residents want their work block in the room: the Tinker-Smith wants a Tinkers part builder, the Mender a Create basin. That ties homes to the tech they serve.
- Arrivals happen at dawn. Each morning at most one new resident arrives, chosen from those whose condition is met and who have a free valid room.
- A resident who dies returns after one full day. One whose room breaks waits nearby until it's fixed or reassigned.
- Prices and happiness come from the settlement's market and mood (the villages and economy section), so town folk and villagers are one population. Until that's built, residents sell at flat prices.
- The Housing page of the Artificer's Ledger checks a room, shows why it fails, and assigns residents.

The first nine residents:

| Resident | Arrives when | Offers |
| --- | --- | --- |
| Wayfinder | The first valid room exists | Advice: shows the next Ledger step and opens its recipes in the recipe viewer |
| Peddler | A player carries any coin (copper, silver, gold or a diamond chip) | Torches, rope, basic Create parts, Tinkers patterns |
| Mender | Any player owns a flask | Heals for coins, refills flasks, clears debuffs |
| Tinker-Smith | A Tinkers smeltery is built | Casts, patterns and repairs; buys spare materials |
| Sapper | A player holds an explosive | Mining charges and Create Big Cannons ammo |
| Verdant | The Tolling Ring is beaten | Tuned solution, saplings, and how far the Dissonance has spread |
| Gemcutter | Found bound in the Dissonance after the Matriarch falls | Rerolls Apotheosis affixes on Tinkers gear for coins and currency |
| Archivist | The Foundry Keeper is beaten | Lore pages, cosmetics, map fragments for Exile Core's echo maps |
| Mechanist | Rescued from the Sunken Foundry | Create logic parts, wrenches, contraption schematics |

Residents are data-driven: each is one JSON file with arrival condition, wanted work block, trades, liked neighbors and dialog lines. New residents in later waves are added as data.

## Accessories

Accessories get their own slots and are worth hunting, the way they are in Terraria (Ian, 28 Nov 2026). They're our own items, worn in Curios slots, and they follow the pack's rules:

- **Slots grow with progress.** Three slots at the start, a fourth from the Keeper's Crucible, a fifth after the Ender Dragon, and a sixth from a late CelesTech implant frame. Each extra slot is a physical harness you craft from that tier's parts.
- **Each boss and biome has signature accessories.** For example, the Tolling Ring drops the Clapper Charm (a second jump that rings nearby enemies). The Verdigris Wilds give the Cogvine Anklet (climb walls). The Dissonance gives the Hum Stone (see hidden ore and Discord Hearts).
- **Combining.** Two finished accessories merge into one at the Gemcutter's bench, so a combo fills one slot and keeps both effects. Combining costs currency and a part from the tier both came from.
- **Affixes.** Accessories roll Apotheosis affixes like gear (a small stat line, rerolled by the Gemcutter) and can hold one gem. Their stats are Exile Core stats, so there's still one stat system.
- **Tech makes them better, not just possible.** A machined version of an accessory, made with better tech, rolls higher affix tiers and adds a socket.

Accessories aren't weapons or armor, so the gear rule allows them. Anything that would be armor (boots that give armor points, shields) stays a Tinkers build.

