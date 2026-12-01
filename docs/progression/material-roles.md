# Material roles

**The rule (Ian, 2026-11-29):** every material has its own job in the pack's mechanics. No other material does that
job.

A material can appear in many recipes. Still, one thing is its **signature**: a verb only it brings. That verb can sit
in one of four places:

- **Gear:** a Tinkers trait.
- **Machine:** a part or job that only it makes.
- **Magic and alchemy:** a reagent role.
- **World:** a heat level, a fuel, shielding, or infrastructure.

**Ingredients too (Ian, 2026-11-29: "I also mean as crafting ingredients in non-tools as well for general use").**
The rule covers every recipe, not only gear. Each material is the ingredient for one kind of part. Copper is in
whatever carries power, and bronze in whatever faces water. When a recipe needs a metal, its author picks the one whose
part role matches what the recipe makes, not the one that happens to belong to the right act. If the act is wrong for
that material, the gate goes somewhere else in the recipe. See [Ingredient roles](#ingredient-roles).

**The swap test.** Suppose you could put B everywhere A is used, in every recipe and every tool. If a player would only
notice different numbers, the two collide. One of them is merged into the other, as black steel went into steel,
ancient metal into bronze, and biosteel into steel. Or one of them is given a verb of its own.

This extends two existing rules (README's "Rules every family follows"): rule 1, one mod, and rule 2, verbs not numbers.
Those two rules cover machines and tiers. This rule covers materials.

Sources: the material tables in `docs/handoff/design-doc/03-materials.txt`, the act ladder and canonical table in
`families/materials.md`, `families/gear.md`, `families/twilight.md` and `families/late-tech.md`. Tinkers' built-in
traits were checked against the NeoTinkers 3.12.1 jar on 2026-11-30 (`pack-run/server/mods`): most collisions were in
the design doc's descriptions ("heavy", "top tier"), not in Tinkers' own traits, which already differ.

## Role table

Status key:
- **ok:** the material has a unique role.
- **restated:** the role is unique, but the design doc gave it as a number ("top tier", "backbone").
- **C*n*:** it collides with another material; see call *n*.
- **open:** it has no verb yet; see the call named.
- **resolved:** the material folded into another (merged or cut); it has no role of its own.
- "(C*n* applied)": the call's default was applied on 2026-11-30 (#404); Ian can overrule it in `DESIGN-CALLS.md`
  § materials, calls 9-18.

Gems (Ian, 2026-12-01): every socket gem is a mineral, and its socket bonus is its verb, one per gem, unique across the
79 in [gems.json](gems.json) (checked by `tools/progression/check_gems.py`). Only minerals with a job beyond sockets
have a row here.

| Material | Act | Signature role | Where | Status |
| --- | --- | --- | --- | --- |
| Wood, each species | 0 | Handles. A species' density sets its trait | gear | ok |
| Stone (rock) | 0 | Blunt heads: the first picks and hammers | gear | ok |
| Flint | 0 | The first edge: knapped blades | gear | ok |
| Bone | 0 | Phosphorus and bone ash: fertilizer and the cupel for refining silver | alchemy | ok |
| Clay | 0 | Formed and fired: vessels, the pit kiln, seared bricks | world | ok |
| Sand and glass | 0 | Holds and shows: flask bodies, lenses | alchemy | ok |
| Hides and leather | 0 | Light armor that never slows you (Tinkers' Tanned: no double wear) | gear | ok (C2 applied) |
| Cordage, bark, rawhide | 0 | Bindings: Retwined, Stripping, Hydraulic (decided 2026-11-29) | gear | ok |
| Copper | 0 | Carries power: every wire, spool and cable, and the Tinkers lightning rod | machine | ok |
| Andesite alloy | 0 | Create's first kinetic tier | machine | ok |
| Charcoal | 0 | Fire heat from wood | world | ok |
| Iron | 1 | Vanilla's infrastructure metal: buckets, rails, chains, hoppers, anvils. Its tools are the plain baseline | world | restated |
| Cast iron | 1 | Casting: the heavy cast bodies (stove, cooking pot, skillet, diesel engine blocks, cannon mounts and carriage). As a Tinkers head it is Dense; it makes no armor | machine, world | ok (C1, C2 applied) |
| Coke | 1 | Hot heat, and the reducer that turns ore into iron | world | ok |
| Fireclay (refractory) | 1 | Holds heat: furnace and kiln linings | world | ok |
| Concrete | 1 | Poured structure: rebar concrete, cinder block | world | ok |
| Sulfur, saltpeter | 1 | Gunpowder; sulfur also makes the acids | alchemy | ok |
| Brass | 1 | Create's precision tier: fittings and mechanisms | machine | ok |
| Zinc | 1 | Brass's other half: no brass without it; Create's zinc parts and decor | machine | ok |
| Tin | 1 | Solder: the join in the processing unit, computers' plates and the tin can; bronze's other half | machine | ok (C10g applied) |
| Redstone | 1 | Carries signals, never power: every logic wire, comparator and contraption link | machine | ok |
| Starglass | 1 | The first star material: cut whole on the Arcana bench into Act 1 focus shards; holds Resonium only Act 3 can refine out | magic | ok |
| Bellbronze | 1 | Its hits ring and strike nearby enemies (Tolling) | gear | ok |
| Earth and sky slime, slimesteel | 0-1 | Overslime, each slime its own way: earth Overgrowth (grows it), sky Skyfall, slimesteel Overcast (holds more) | gear | ok (C3 applied) |
| Lead | 2 | Mass (Tinkers' Heavy). Seals: the lead sheath on energy wire, the lead-acid battery, lead lining against radiation | gear, world | ok (C1 applied) |
| Silver | 2 | Bane of the undead; enchanting shelves; the Luck modifier (luck books become it, #1083) | gear | ok (its coin role is gone: coins can't be made) |
| Gold | 2 | Piglin barter; the noble half of rose gold and electrum | world | ok |
| Rose gold | 2 | Luck on drops: Tinkers' Luck is its trait; the Luck modifier is made with silver (#1083) | gear | ok (C4 applied) |
| Electrum | 2 | Carries Resonance: contacts in Resonance parts. The fuses left it for copper (C6) | magic | ok (C6 applied) |
| Shardglass | 2 | Soured Resonium: purified in the Harmonizer into Act 2 focus shards; the Dissonance's crystal | magic | ok |
| Amethyst | 2 | Tunes: the grit in amethyst bronze and the crystal in tuned instruments (calibrated sculk sensors, tuning forks); AE2's growth accelerator already speeds budding amethyst (Act 7) | machine, gear | ok |
| Mercury | 2 | Quickens: quicksilver is the Alchemy bench's quick finish (cinnabar from crushed redstone ore, roasted in the retort, #1083) | alchemy | ok (C9 applied) |
| Bronze | 3 | Never corrodes: Weatherproof (no wear while wet) on gear, and the wet parts (fermenter, rain shield, press, net) | gear, machine | ok (C2 applied) |
| Verdigris alloy | 3 | Sunfed: stronger in daylight (the Mossback Engine's drop); the material lands with #934 | gear | ok (C3 applied) |
| Verdigris (copper carbonate) | 3 | The blue-green pigment (cyan dye, #1288) and verdigris alloy's ingredient; only from crushing patina copper, the Verdigris Wilds' boulders (#427) | gear | ok |
| Amethyst bronze | 3 | The amethyst broadhead: crystal shards stay in a foe and the next hit bursts them (#541) | gear | ok (#541) |
| Resonium | 3 | The source of Resonance | magic | ok |
| Lapis | 3 | Ultramarine: the blue pigment of rare ink and glazes; synthetic ultramarine from Act 7 (#1527) | magic | ok (its Luck modifier is re-cut in silver, C4 and #1083) |
| Neodymium | 3 | Polarity: magnets push or pull up to 27 metal blocks; the Magnetic Caves' crystals supply it (Alex's Caves, depths) | world | ok (#621) |
| Acids and lye | 1 | Reagents: leaching, tanning, soap | alchemy | ok |
| Steel | 4 | The one metal that quenches, tempers and folds (Damascus) | gear | restated |
| Scorchsteel | 4 | Harder on what burns (Scorching): pairs with fiery, which lights them | gear | ok (C5 applied) |
| Obsidian | 4 | Blast-proof plates | world | ok |
| Nether quartz | 4 | The oscillator: comparators, observers and timing parts; reduced to silicon from Act 7 | machine | ok |
| Blaze powder | 4 | Blazing heat | world | ok |
| Ironwood (Twilight) | 4 | Deciduous: shares its durability with the other tools you carry (Tinkers' own). Rooted would repeat the Heavy prefab's Immovable | gear | ok (C9 applied) |
| Steeleaf (Twilight) | 4 | The gardener's metal: Harvest, reaps ripe crops and replants them (Tinkers' Harvest as its trait; no XP, no looting arrows) | gear | ok (C4 applied) |
| Chromatic compound | 7 | The step into refined radiance and shadow steel | machine | ok |
| Froststeel (Undergarden) | 4 | Shatter: half again the damage on a frozen target (Tinkers' Freezing sets the frost; froststeel breaks it) | gear | ok (#616) |
| Utherium (Undergarden) | 4 | Rotbane: more damage to `#undergarden:rotspawn`; its block is the corrupting catalyst under a mana pool | gear | ok (#616) |
| Rogdorium (Undergarden) | 4 | The purifying catalyst: a rogdorium block under a mana pool (it was the infuser's fuel) | magic | ok |
| Cloggrum (Undergarden) | 4 | The way home: the Crumbling Catalyst. Otherwise Undergarden decor (bars, tiles, lanterns); not a Tinkers tier | world | ok (undergarden call 2) |
| Regalium (Undergarden) | 4 | The Stoneborn's barter crystal: what the Undergarden's one market pays in, never coin and never melted to coin (#617) | world | ok |
| Cobalt | 5 | Light, fast heads | gear | ok |
| Cinderite | 5 | Slagcutter: cuts Foundry stone faster than any other head (cobalt and its alloys only pass the breaker line); the Slag Regent's metal, and its Ember fires cobalt into more (#65, #1337) | gear | ok |
| Manyullyn | 5 | Insatiable: each hit in a fight hits harder than the last | gear | ok (C1 applied) |
| Hepatizon | 5 | Recurrent: a hit taken raises its protection for a while (armor); Momentum on tools (Tinkers' own) | gear | ok (C2 applied) |
| Netherite | 5 | The upgrade on a thing you already have: only the Tinkers netherite modifier, never a head or armor | gear | ok (C7 applied) |
| Queen's slime, cinderslime | 5 | Overslime variants: queen's Overlord (durability becomes overslime), cinder Overburn (fuel becomes overslime) | gear | ok (C3 applied) |
| Knightmetal (Twilight) | 5 | Valiant: more damage to armored targets; Stalwart armor (confirmed in Tinkers 3.12) | gear | ok |
| Fiery (Twilight) | 5 | Sets its targets alight (Tinkers' Fiery); its armor resists burning attackers | gear | ok (C5 applied) |
| Zanite (Aether) | 5 | Cling: a zanite tool used on a block while falling bites in and stops the fall, a piton (exile_tinkers:zanite, #633). Was Plunge, which is the warhammer's Smash | gear | ok |
| Ambrosium (Aether) | 5 | The light that burns in the Aether: ambrosium torches stay lit where every other flame is snuffed; fuels the Incubator (#634) | world | ok |
| Golden amber (Aether) | 5 | Seals: the sealed finish at the Alchemy bench, beside beeswax (#634); Ian kept it (C11) | magic | ok |
| Icestone (Aether) | 5 | Freezes the fluids beside it, water to ice and lava to obsidian, which no ice does; also a room_cold source (#634) | world | ok |
| Forgotten metal (Undergarden) | 5 | Homeground: more damage to the Undergarden's creatures (not its boss) and faster through its stone, as the forgotten tools did | gear | ok (#616) |
| Skyroot, holystone (Aether) | 5 | A wood species (the lightest handles) and a building stone | gear, world | ok |
| Swet ball (Aether) | 5 | Slime (`#c:slime_balls`), plus spreading grass on dirt | world | ok |
| Arsenic | 5 | Poison reagent | alchemy | ok |
| Gravitite (Aether) | 6 | Uplift: a full hit throws the target about three blocks up, less by knockback resistance; Galebrass's Ballast inverted (exile_tinkers:gravitite, #633). Vehicle lift stays levitite's | gear | ok |
| Echo shard | 6 | Hushed: kills and footsteps make no vibration (sculk, the Warden and listeners don't hear them) | gear | ok (#541) |
| Echo-bearing ore | 6 | Resonium bound in sculk: the echo resonators that open Apotheosis's deeper enchanting tiers | magic | ok |
| Heavyweight (Alex's Caves) | 3 | Wrecking: with a chain on a melee tool, a full hit shoves harder and a target slammed into a wall takes the impact. Lead holds you still, gravitite throws up; this makes the wall the weapon | gear | ok (#347) |
| Abyssal amethyst (Aquamirae) | 4 | Abyssal Sight: a helmet that sees under water as by day. Not amethyst's tuning nor amethyst bronze's broadhead | gear | ok (#347) |
| Corrodent teeth (Alex's Caves) | 6 | Burrowing: a bow's or crossbow's arrows bore up to five blocks (deepslate or softer) and drop nothing, so it opens holes, not mines | gear | ok (#347) |
| Shadow silk (Alex's Caves) | 6 | Shrouded: armour that hides you from mobs in the dark (a quarter of their range in light 7 or less). Hushed hides your sound; this hides your shape | gear | ok (#347) |
| Resonarium (Deeper and Darker) | 6 | Sonic Ward: armour plating that takes a fifth off the Warden's sonic boom per piece (`#exile_tinkers:sonic`) | gear | ok (#347) |
| Sculk bone (Deeper and Darker) | 6 | Echolocation: a helmet hears as the blind Shattered do, lighting moving creatures within 16 blocks before you strike (bellbronze's Tolling lights them when you hit); Hushed and sneaking ones stay dark | gear | ok (#347) |
| Soul crystal (Deeper and Darker) | 6 | Souls: Tinkers' Soulbound (the tool stays with you through death) takes it in place of the echo shard, which keeps only Hushed | gear | ok (#347) |
| Reinforced echo shard (Deeper and Darker) | 6 | None: the warden armour and Soul Elytra it made are cut, and the echo shard already has Hushed | - | cut for resonarium's Sonic Ward (#347) |
| Diamond | 6 | Precise cuts: the abrasive and cutting edge (gem cutting, quarry bits, silk touch, scrying lenses) and adamant's ingredient; synthetic by the freeze chain from Act 7 | machine | ok (C9 applied) |
| Emerald | 2 | The Tinkers emerald modifier and emerald reinforcement. Also the emerald block (building) and the Earth socket gem, cut from four emeralds ([gemstones.md](../gemstones.md)). Grown by flux from beryl and chromium from Act 7 (#1527). Never money (rule 8) | gear, world | ok (Ian, 2026-11-29) |
| Ruby (red corundum) | 2 | The gain medium: every laser emitter takes a ruby rod ground on the lapidary wheel (Act 7, #1516); synthetic ruby by flame fusion from Act 7, doped with chromium oxide from nickel ore (#1527). Also the Warlord socket gem | machine, gear | ok (Ian, 2026-12-01) |
| Sapphire (blue corundum) | 2 | The beam window: sapphire glass lets a laser beam through unburnt, so a beam can enter a sealed room (Act 7, #1516); the glass takes blue corundum or white corundum grown from alumina from Act 7 (#1527). Also the Guardian socket gem | machine, gear | ok (Ian, 2026-12-01) |
| Chromium oxide | 7 | The dopant: a pinch turns grown corundum into ruby and grown beryl into emerald. Washed out of nickel ore's chromite (#1527) | machine | ok (Ian, 2026-12-01) |
| Alumina | 7 | The gem lab's feed: alum spun clean and calcined, grown into corundum, pressed into jade, fired into ultramarine (#1527). Not aluminium metal (Act 9) | machine | ok (Ian, 2026-12-01) |
| Corundum, the other seven colours | 2 | Socket gems only, one verb each (padparadscha, yellow, green, indigo, violet, white and black star sapphire, [gems.md](gems.md)); the crystal blocks, panes and lamps are decor | gear, world | ok (Ian, 2026-12-01) |
| Starsteel | 7 | Spends Resonance: the gear end of the Resonance chain | gear, magic | restated |
| Certus quartz | 7 | Stores Resonance charge | magic | ok |
| Nickel | 7 | Magnetic coils, and through them every Oritech motor | machine | ok |
| Adamant | 7 | Hardbite: mines faster the more blast-resistant the block (obsidian, debris, deepslate); machine parts. The material lands with #934 | gear | ok (C7 applied) |
| Energite | 7 | Power cores: Oritech's generators, flux gates, the solar array, the advanced battery's core | machine | ok (C6 applied) |
| Fluix | 7 | ME and data only (machine frames, condensers); the gem-step catalyst | machine | ok (C6 applied) |
| Silicon | 7 | Logic: processors | machine | ok |
| Plastic | 7 | Rigid housings and insulation | machine | ok |
| Rubber | 3 | Seals, belts, tires: latex tapped from rubber trees (#7) becomes the tires of the first built vehicles | machine | ok |
| Graphite | 1 | Electrical contacts: the brushes in Crafts & Additions' alternator and electric motor (#429); pantograph contacts | machine | ok (C6 a) |
| Refined radiance, shadow steel | 7, 8 | Create's light and dark casings | machine | ok (decor pair) |
| Biosteel | 7 | Merged into steel (late-tech, "one steel") | none | resolved |
| Platinum | 8 | Catalysts | machine, alchemy | ok (its coin role is gone) |
| Osmium | 8 | Open (#1507). Ingots since 2026-12-01 (Ian, #1494): washed out of crushed raw platinum, 1 in 4; melts and casts as Tinkers' molten osmium | - | open: needs its verb |
| Uranium | 8 | Fission fuel | world | ok |
| Duratium | 8 | Late machine frames only: no armor, no Tinkers row | machine | ok (C2 applied) |
| Lithium | 5-9 | The light cell: the advanced battery (portable power) | machine | ok (C6 applied) |
| Aluminium | 9 | Light airframes and rocket hulls. No Tinkers row: this is the one exception to rule 4 (its molten fluid, kept at Act 9 since #1494, casts ingots only, not parts) | machine | ok |
| Tungsten | 9 | Carbide: drill bits. Drill carbide is its form (Superb Warfare's cemented carbide) | machine | ok (C8 applied) |
| Engine bronze, gunmetal, drill carbide | 9 | Folded: drill carbide is tungsten's form, gunmetal merged into nethersteel, engine bronze cut | none | resolved (C8) |
| Nethersteel (Big Cannons) | 5+ | Cannon barrels; gunmetal merged into it | machine | ok (C8 applied) |
| Prometheum | 9 | Non-locality: spatial IO, wireless, quantum ring, the portal frame, the top backpack and drawer upgrade | machine | ok (C7 applied) |
| Titanium, iridium, helium | 9 | Titanium takes rocket exhaust (nozzles); iridium alloy contains stellar matter (containment cells, top tanks and pipes); helium is what the condenser packs into star cores | machine | ok (C9 applied) |
| Tensium, Pyrrhium, Fulgurium, Prismium, Nullium | 10 | A stored strike; Starfire heat without fuel (Pyrrhium coils: a ring of them in a furnace shell gives Blazing or Starfire with an empty fuel input, `#exile_core:coils/*`, #448); energy weapons; the Stellar Cannon's lens; unmaking | gear, world | ok |
| Enderitium (Legendary Monsters) | 8 | None: a stat tier of End tools | - | cut for platinum (2026-11-29): ore feature off, recipes off, drops become platinum (bosses family) |
| Enderite (outer-End ore) | 8 | Displace: a melee lunge ends behind the target; an arrow pulls the target to you | gear | ok (#541) |
| Ender slime | 8 | Enderdodging: a hit you take may be dodged by blinking away (Tinkers' own; Enderite's Displace moves you to the foe) | gear | ok (C9 applied) |
| Manasteel, terrasteel, elementium (Botania) | 4-6 | Mana's metals inside Botania's chain; as Exile Tinkers materials (#766) manasteel's wear is paid from carried mana (Manaborne), a full terrasteel swing sends the Terra Blade's beam (Terra Beam), elementium raises the pixie chance (Pixie Kin) | magic, gear | ok |
| Invar (CelesTech) | 9 | Merged into steel: the security console takes steel (C10j) | none | resolved (C10j) |
| Jade (Goety) | 5 | The soul gem: Goety's foci and soul vessels, in emerald's place (rule 8); grown by melt and press from Act 7 (#1527) | magic | ok |
| Cursed metal (Goety) | 5 | Binds a servant: cursed cages, bars and golem cores | magic | ok |
| Dark alloy, pale steel (Goety) | 5-6 | None left: their gear, anvils and scythes are cut (rule 6), and the chains and shackles repeat cursed metal's binding | none | merged into cursed metal (default, 2026-11-30; data landed, #1083) |

## Ingredient roles

Each material is the ingredient for one kind of part. A recipe uses a material for its role. A housing or frame can
still be iron, because that is iron's role. What decides the act gate is the part that does the work.

The "today" column comes from a scan of the 3,484 recipes we ship (2026-11-30, after the #404 moves): the data pack plus
our mods' own recipes, not the base mods'. Counts are the times a recipe names the material's `#c:` tag or canonical
item, from `tools/progression/material_uses.py`. The out-of-role moves (#1083) are done (2026-12-01).

| Material | Ingredient for | Not for | Today |
| --- | --- | --- | --- |
| Iron | Frames, housings, containers, doors, hardware: everyday infrastructure | Anything that carries power, or a tier gate | 378, the default filler; now also the drawers' and backpacks' hardware (C10e, C10i) |
| Steel | Parts under load or pressure: bearings, pistons, pylons, drill heads, shells, pressure vessels, rails | Housings that iron can do | 125; took the track, railway casing, borehead bearing, rockcutting wheel and security console (C10f, C10j) |
| Cast iron | Heavy cast bodies: engine blocks, cannon blanks and mounts, big pipes, stoves and cookware | Electrical parts | 18: stove, cooking pot, skillet, diesel engines, cannon mounts and carriage (C10h) |
| Copper | Whatever carries power or heat: wire, coils, switches, lamps, heat pipes, fuses | Structure | 135; every fuse now, and the transformer's windings (C10a) |
| Graphite | Contacts and electrodes: pantograph strips, brushes, electrolysis, fuse contacts | | 7: the pencil, the alternator's and motor's brushes (#429), the 63-250 A fuse contacts |
| Brass | Precision mechanisms: gears, gauges, instruments, keys, sensors, Create logistics, storage tiers | Electrical ratings | 117; left the fuses, took the mine entrance key, physics assembler, diamond backpack and storage upgrade II |
| Bronze | Parts that face water and weather: valves, pumps, fermenters, bells, rain shields, ship fittings | Electrical parts, tier gates | 8, all wet parts: hydroregulator, rain shield, fishing net, bulk fermenter, hydraulic press, refinery, the bio generator's digester and Oritech's fluid addon. The gates moved (C10b, #1083) |
| Tin | Solder and plating: circuit boards, the processing unit, tin cans | | 5: bronze, computers' plates, the processing unit's solder (C10g) |
| Zinc | Brass's other half; Create's own decor | | 24, right |
| Lead | Seals, weights, shielding, lead-acid batteries, cable sheaths | | 23: the lead-acid basic battery, energy wire sheaths, lead lining, bullets, the reactor controller (C10g) |
| Silver | Mirrors and wards: optics (microscope, scopes), warding rings, undead bane | Tier gates | 35, right; the iron spell book left it (C10c); the eyes of air and sandstorm sight their bosses through it (#1083) |
| Gold | Gilding and inscription: enchanting, scribing, spell books, sigils | Electrical parts, catalysts | 62; every spell book, the enchanting table, golem charm and Gaia pylon (C10b-d); left fuse_32a and the transformer |
| Electrum | Anything that moves Resonance | Ordinary electrical parts | 4: the resonance cell and theodolite, Iron's chronicle and portal frame. The eyes of air and sandstorm took silver, its electrical parts copper, lead or graphite (#1083) |
| Rose gold | Luck charms | | 0 |
| Nickel | Magnets, coils and motors; hot-working dies (extruders) | Backpack tiers | 27; left storage (C10e) |
| Cobalt | Cobalt blue (inks, glazes) and light heat-proof parts (burners, braziers) | Rails, tier gates | 9; left rails, the wrought iron bar and spell books (C10c, C10f) |
| Platinum | Catalysts and body-safe electrodes: electrolyzers, condensers, plasma arc, implants, neural visor | Tier gates | 8: catalysts and implants, the atomic forge and shrinker's catalysts, the laser receiver's electrodes. The gates moved (#1083): big grids to steel and superconductors, flux gate to uranium, chip bank to iron, holotablet to lithium, belt Mk2 to rubber, bolted grist to chorus, obsidian path to bloodstone |
| Resonium | Resonance itself: where magic and machines meet; compacting | Plain storage | 29; drawers take iron, only compacting drawers and upgrades keep it (C10i) |
| Certus quartz | Stored Resonance: rituals, charging | | 15, right |
| Prometheum | Non-locality: spatial IO, wireless, quantum ring, the portal frame, the top backpack and drawer upgrade | | 17 (C7, C10d, C10e) |
| Diamond | Precise cuts: silk touch, quarry bits, gem cutting, scrying lenses | | 5, right |
| Plastic | Insulation and housings for electronics and engines | | 7, right |
| Rubber | Seals, belts, tires | | 4: tires, the lane belt Mk2 (#1083) |
| Silicon | Logic: processors | | |
| Fluix | ME and data only (C6) | Power parts | 8; its battery recipe is removed and Oritech's power parts take energite |
| Energite | Power cores: generators, flux gates, the solar array, battery cores (C6) | ME | 7 |
| Lithium | Light cells: the advanced battery (C6), the holotablet | | 2 |
| Obsidian | Blast-proof parts | | 2 |
| Netherite | The upgrade on a thing you already have | | 2 (bulk cell, sightshelf) |

## Collisions

Each call gives the options and a recommendation. **Every recommendation was applied as the default on 2026-11-30**
(#404; README rules 10 and 11), with the departures noted; Ian can overrule any of them in `DESIGN-CALLS.md`
§ materials, calls 9-18. Trait changes on Tinkers' own materials are overrides in `mods/exile-tinkers/src/main/resources/data/tconstruct/tinkering/materials/`. What is left is #1083 (data)
and #934 (the materials Tinkers still lacks).

**C1. Three heavy metals: lead, cast iron and manyullyn.**
- Options:
  - (a) Lead keeps mass (knockback, then shielding). Cast iron becomes the casting metal: the only one the basin pours
    into large parts (pipes, casings, cannon blanks), and the cheapest per block. Manyullyn becomes momentum: it hits
    harder each time it strikes the same target.
  - (b) Merge cast iron's gear row into iron, keeping cast iron only as a machine material.
- Recommend (a). Each metal keeps its act, and only the trait text changes.
- **Applied (default, 2026-11-30):** (a). Lead keeps Tinkers' Heavy (mass) and gains the seals (wire sheaths, the
  lead-acid battery). Cast iron (Tinkers' pig iron) trades Tasty for Dense and loses its plating, shield and maille
  stats; its role is the casting metal (C10h). Manyullyn trades Ambush for Insatiable, Tinkers' own "each hit hits
  harder" trait.

**C2. Five armor metals: bronze, cast iron, hepatizon, duratium and netherite.** Leather is the sixth.
- Options:
  - (a) Leather: light, no slowdown. Bronze: never corrodes. Hepatizon: projectiles glance off. Cast iron loses its
    armor role (C1a). Duratium becomes machine frames only. Netherite: see C7.
  - (b) Keep the stats ladder.
- Recommend (a). The stats ladder breaks rule 2.
- **Applied (default, 2026-11-30):** (a), with one departure. Leather keeps Tanned. Bronze trades Maintained for
  Weatherproof (`exile_tinkers:weatherproof`: no wear while you stand in water or rain), the gear side of "never
  corrodes"; #982's makeup-wide corrosion stays its own issue. Hepatizon keeps Tinkers' Recurrent (a hit taken raises
  protection) and Momentum instead of "projectiles glance off", because iron armor already carries Tinkers'
  projectile protection. Cast iron makes no armor (C1). Duratium is machine frames only and leaves hook 2. Netherite
  is C7.

**C3. Two ways to grow durability back: the slime metals and verdigris.**
- Options:
  - (a) The slimes keep regrowth through overslime, Tinkers' own system across four islands. Each slime metal is checked
    so it brings a different overslime verb. Verdigris becomes sun-fed: it is stronger in daylight, which fits the
    Mossback Engine's drop.
  - (b) Verdigris keeps regrowth in sunlight and the slimes are left as they are.
- Recommend (a).
- **Applied (default, 2026-11-30):** (a). The slimes keep Tinkers' own, already distinct overslime traits (earth
  Overgrowth, sky Skyfall, slimesteel Overcast, queen's Overlord, cinder Overburn, ichor Godspeed, ender
  Enderdodging). Verdigris alloy's verb is Sunfed, stronger in daylight; it is written with the material (#934).

**C4. Two ways to get more drops: rose gold, steeleaf, and Tinkers' lapis Luck modifier.**
- Options:
  - (a) Rose gold owns luck on drops, and the lapis Luck modifier is cut (one way to do each thing). Steeleaf becomes
    the gardener's metal: it clears leaves, crops and plants in an area and replants the crops.
  - (b) The Luck modifier stays and rose gold gets a new verb.
- Recommend (a).
- **Applied (default, 2026-11-30):** (a). Rose gold trades Enhanced for Tinkers' Luck as its trait. The three lapis
  Luck modifier recipes were removed (`exile_core/exile/recipe_rules/material_roles.json`). **Then Ian (30 Nov,
  #1083):** luck books (Fortune, Looting, Luck of the Sea, Scavenger, Boon of the Earth) become the Luck modifier, and
  its three recipes come back made with silver in place of lapis, copper, gold, rose gold and diamond. Steeleaf trades Experienced (XP, rule 8) and its looting arrows for Tinkers' Harvest: it reaps
  ripe crops and replants them. Clearing leaves in an area was left out: it would need code for a small gain.

**C5. Fire metals: fiery and scorchsteel** (Ignitium left with Cataclysm, #541).
- Options:
  - (a) Fiery sets targets alight. Scorchsteel hits harder on burning targets, so the two pair on one tool.
  - (b) Merge scorchsteel into fiery.
- Recommend (a). The two become a pair, and neither has to be cut.
- **Applied (default, 2026-11-30):** (a). Fiery trades Autosmelt for Tinkers' Fiery (ignites targets) and keeps
  Tempered Protection; scorchsteel keeps Scorching.

**C6. Who carries power: copper, energite, fluix, graphite, electrum and lithium.**
- Options:
  - (a) Copper carries power. Energite makes Oritech's power cores (generators and capacitors). Lithium makes portable
    batteries (backtanks, vehicles, jetpacks). Fluix is ME and data only, and stays the gem-step catalyst. Graphite makes
    electrical contacts and electrodes (pantographs, brushes, electrolysis). Electrum carries Resonance only.
  - (b) Fluix keeps the Oritech power parts and energite is merged into it.
- Recommend (a). Oritech's power recipes that read fluxite or fluix move to energite.
- **Applied (default, 2026-11-30):** (a). The flux gate, solar array and unstable container take energite; Oritech's
  fluix battery recipe is removed. The basic battery is lead-acid (lead and sulfur in the assembler and by hand; lead
  in sulfuric acid at the centrifuge). The advanced battery's cell is lithium over its energite core. Every fuse is
  copper, with graphite contacts from 63 A (C10a). Electrum's other electrical parts are #1083.

**C7. Top tiers that are only numbers: netherite, adamant and Prometheum.**
- Options:
  - (a) Netherite is only the Tinkers modifier that upgrades a tool you already have. It is no longer a head or armor
    material, which is what the gear family already ships. Adamant: its speed grows with how hard the block is (fast on
    obsidian, debris and deepslate). Prometheum gets a machine role with the late-tech fork, or is cut.
  - (b) Keep them as stat tops.
- Recommend (a).
- **Applied (default, 2026-11-30):** (a). Netherite was already only the modifier. Adamant's verb is Hardbite: it
  mines faster the higher the block's blast resistance (Tinkers' `tconstruct:blast_resistance` block variable), written
  with the material (#934). Prometheum keeps non-locality and now also holds the portal frame and the top drawer
  upgrade (C10d, C10e).

**C8. The war-engine metals.** Drill carbide is tungsten's carbide. Gunmetal does nethersteel's job (cannon barrels).
Engine bronze is an aluminium bronze.
- Options:
  - (a) Drill carbide becomes tungsten's form. Gunmetal merges into nethersteel. Engine bronze becomes aluminium's
    alloy, or is cut.
  - (b) Keep all three as loot-only Tinkers rows.
- Recommend (a): one material less, and no new verbs needed.
- **Applied (default, 2026-11-30):** (a). None of the three had data yet; they leave hook 2's list (gear ledger
  `mechanic:tconstruct:new_materials`). Drill carbide is tungsten's form (Superb Warfare's cemented carbide), gunmetal
  is nethersteel, and engine bronze is cut.

**C9. Materials that still need a verb.**
- Ironwood: proposed "rooted", so it can't be knocked back while you hold or wear it.
- Amethyst bronze: settled by the amethyst broadhead (#541, approved in #540): crystal shards stay in a foe and the
  next hit bursts them.
- Diamond: proposed adamant's ingredient plus the gem-cutting abrasive, or narrowed to adamant alone.
- Emerald: settled by Ian, 2026-11-29. Its Tinkers verb is the emerald modifier and the emerald reinforcement (cast
  from molten emerald again), and it is also a building block and a gem. It is never money. The reinforcement no
  longer needs amethyst bronze, which keeps its broadhead verb (#541).
- Mercury: give it one alchemy verb.
- Ender slime: one ender verb, chosen with the bosses family (Enderite's is Displace, #541). A third ender metal,
  Legendary Monsters' Enderitium, was cut for platinum rather than given a verb (bosses family, 2026-11-29).
- Titanium, iridium and helium: set with the CelesTech fork.
- **Applied (default, 2026-11-30):**
  - Ironwood keeps Tinkers' Deciduous (its durability is shared with the other tools you carry). Rooted was not used,
    because Ian gave the Heavy prefab set Immovable on 2026-11-30 (DESIGN-CALLS, gear 10).
  - Diamond: precise cuts (the abrasive and cutting edge) and adamant's ingredient.
  - Mercury: quicksilver is the quick finish at the Alchemy bench
    (`mods/exile-core/.../exile/alchemy_finishes/mercury.json`); it needs a source (#1083).
  - Ender slime keeps Tinkers' Enderdodging: you blink away from a hit. Enderite's Displace moves you to the foe.
  - Titanium takes rocket exhaust (Rocketnautics' nozzle); iridium alloy contains stellar matter (CelesTech's
    containment cells, tier 4 tanks and pipes); helium is what the condenser packs into star cores.

**C10. Ingredients picked for their act, not their role.** These are the recipe moves the scan turned up. Each one
swaps a material for the one whose role fits, and keeps the recipe's act by gating it somewhere else.
**Applied (default, 2026-11-30)** as listed under each move; the moves left are #1083.
- **a. Electrical parts.**
  - Problem: the fuses climb a metal ladder (copper 16 A, gold 32 A, electrum 63 and 125 A, iron 125 A, brass 250 and
    500 A). Breakers, the alternator and the electric motor use iron. The capacitor, conduit and connectors use bronze.
    The transformer uses gold.
  - Recommend: copper is the conductor in all of them. A higher rating takes more copper, or a graphite contact.
    Housings stay iron. Files: `light_bulb_addon_create_crafts_and__addions/recipe/fuse_*`, `breaker_*`, and the
    Create Crafts & Additions rewrites.
  - Applied: 16 A copper wire; 32 A a copper spool; 63 A copper wire with graphite contacts; 125-500 A copper spools,
    graphite and iron housing plates (brass left). The transformer's windings are copper. The capacitor's bronze plate
    is paper (the dielectric); the connectors' bronze is brick (the insulator). The alternator and electric motor keep
    the Act 3 gate in a scarlet and an azure neodymium magnet (the poles), with iron stator plates. Energy wire is
    copper in a lead sheath. Breakers keep their iron housings.
- **b. Bronze as the Act 3 gate.**
  - Problem: bronze is in the item vault, the cannon carriage and mounts, the compacting drawers, the obsidian storage
    upgrade, the novice spell book, the Apothic enchanting table, the golem charm and the physics assembler.
  - Recommend: bronze keeps the wet parts (bulk fermenter, hydroregulator, rain shield). The others move:
    - Item vault: iron.
    - Cannon mounts: cast iron (C10h).
    - Spell book and enchanting table: gold.
    - Storage upgrades: see e.
  - Applied: vault iron; cannon mount, fixed mount and carriage cast iron; enchanting table, novice book and amethyst
    golem charm gold; physics assembler brass; compacting drawers iron (Resonium stays). The other gates are #1083.
- **c. Spell-book tiers climb a metal ladder.**
  - Problem: novice is bronze, apprentice cobalt, iron silver, diamond cobalt, and archmage and netherite are platinum.
  - Recommend: every spell book is bound in leather and gilded with gold. The tier comes from the inks, which already
    climb (common, uncommon, epic, legendary).
  - Applied: novice common ink, iron uncommon, apprentice and diamond epic, archmage and netherite legendary; each
    with gold, and leather where the book had none. Acts are unchanged (the inks sit at the old metals' acts).
- **d. Platinum as the Act 8 gate.**
  - Problem: platinum is in the portal frame, the mine entrance key, the tracking antenna, the Gaia pylon, the machine
    frame and the spell books.
  - Recommend: platinum keeps the catalysts and implants (electrolyzer, condenser, plasma arc furnace, implant table,
    neural visor). Each of the others gates on the part that does its work: Prometheum for the portal frame, brass for
    the key, copper for the antenna. Gold's alchemy catalyst (Botania) stays gold, because it is Botania's own.
  - Applied: portal frame Prometheum (Act 9 now), mine entrance key brass, tracking antenna copper, Gaia pylon gold,
    extended machine frame fluix (Act 7, ME's own). The other gates are #1083.
- **e. Backpack and storage tiers climb a metal ladder.**
  - Problem: Sophisticated's iron, diamond and netherite tiers and the storage upgrades use nickel and Prometheum as
    gates.
  - Recommend: the ladder is iron hardware, then brass mechanisms, then Prometheum for the top tier (bigger on the
    inside). Nickel leaves storage. This goes with the storage family's worn-backpack call (#16, #95).
  - Applied: backpack and iron backpack iron, diamond backpack brass, netherite backpack Prometheum. Drawer upgrades:
    I iron and obsidian (Act 4), II brass and echo shards, III Prometheum and ender pearls (Act 9).
- **f. Cobalt in rails.**
  - Problem: cobalt is in the track, the railway casing and the wrought iron bar.
  - Recommend: the track and the casing take steel. The wrought iron bar takes iron.
  - Applied as recommended.
- **g. Lead and tin have no use.**
  - Problem: lead is in no recipe we ship, and tin only in bronze.
  - Recommend:
    - Lead: the basic battery becomes lead-acid (lead with sulfuric acid), seals, and the radiation shielding block.
    - Tin: solder on the processing unit and circuit boards, in place of electrum.
  - Applied: the lead-acid basic battery (C6), lead-sheathed energy wire (C10a); tin solder in Oritech's processing
    unit. Lead was already in lead lining, bullets and the reactor controller.
- **h. Cast iron is barely used.**
  - Problem: cast iron is only in two shells.
  - Recommend: the cooking pot, the stove, engine blocks and the cannon mounts take cast iron.
  - Applied: cooking pot, stove, skillet and cannon mounts; the diesel engines already did.
- **i. Resonium in every drawer.**
  - Problem: 73 resonium uses are in Storage Drawers recipes, so drawers sit at Act 3 behind the magic source.
  - Options:
    - (a) Drawers take iron hardware at Act 1, and only compacting drawers take resonium.
    - (b) Drawers keep resonium as "holds more than it should", and Prometheum's spatial role starts at Act 9 from there.
  - Recommend (a).
  - Applied: (a). Every full and half drawer takes an iron ingot (Act 1); the controllers take redstone (signals).
- **j. Strays.**
  - Invar (CelesTech, security console): merge it into steel, or give it a role (it barely expands with heat, so
    precision parts that get hot).
  - Industrial iron is still named in the borehead bearing and the rockcutting wheel. It folds into cast iron by tag,
    but both are steel's parts.
  - Applied: invar merged into steel (security console); the bearing and the wheel take a steel block.

**C11. Two seals: beeswax and golden amber.** Both make the Alchemy bench's sealed finish, and spoilage's SEALED
storage is beeswax's. Options: (a) amber stays as the Aether's wax, a second source of one job; (b) amber is cut
(hidden, and golden oak drops nothing when stripped). **Settled: (a)**, Ian, 2026-11-29 (DESIGN-CALLS, aether 3).

## Keeping it true

A new material enters the pack with a row in this table. That row names its signature verb, and the swap test is run
against every row. A family that adds or cuts a material updates this file in the same change.

A recipe we write or rewrite takes each material for its ingredient role. To see what every material goes into
today, run `python3 tools/progression/material_uses.py`, or add `--material bronze` for one material's full list.
A material whose list reads like an act's shopping list, and not like a single kind of part, is being used as a gate.
