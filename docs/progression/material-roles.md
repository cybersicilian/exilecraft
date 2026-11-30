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
trait names were not checked against the jar, because no jar is installed here. Rows that cite a Tinkers default say
"to confirm".

## Role table

Status key:
- **ok:** the material has a unique role.
- **restated:** the role is unique, but the design doc gave it as a number ("top tier", "backbone").
- **C*n*:** it collides with another material; see call *n*.
- **open:** it has no verb yet; see the call named.

| Material | Act | Signature role | Where | Status |
| --- | --- | --- | --- | --- |
| Wood, each species | 0 | Handles. A species' density sets its trait | gear | ok |
| Stone (rock) | 0 | Blunt heads: the first picks and hammers | gear | ok |
| Flint | 0 | The first edge: knapped blades | gear | ok |
| Bone | 0 | Phosphorus and bone ash: fertilizer and the cupel for refining silver | alchemy | ok |
| Clay | 0 | Formed and fired: vessels, the pit kiln, seared bricks | world | ok |
| Sand and glass | 0 | Holds and shows: flask bodies, lenses | alchemy | ok |
| Hides and leather | 0 | Light armor that never slows you | gear | ok (and C2) |
| Cordage, bark, rawhide | 0 | Bindings: Retwined, Stripping, Hydraulic (decided 2026-11-29) | gear | ok |
| Copper | 0 | Carries power: every wire, spool and cable, and the Tinkers lightning rod | machine | ok |
| Andesite alloy | 0 | Create's first kinetic tier | machine | ok |
| Charcoal | 0 | Fire heat from wood | world | ok |
| Iron | 1 | Vanilla's infrastructure metal: buckets, rails, chains, hoppers, anvils. Its tools are the plain baseline | world | restated |
| Cast iron | 1 | Heavy and brittle; cheap armor | gear | C1, C2 |
| Coke | 1 | Hot heat, and the reducer that turns ore into iron | world | ok |
| Fireclay (refractory) | 1 | Holds heat: furnace and kiln linings | world | ok |
| Concrete | 1 | Poured structure: rebar concrete, cinder block | world | ok |
| Sulfur, saltpeter | 1 | Gunpowder; sulfur also makes the acids | alchemy | ok |
| Brass | 1 | Create's precision tier: fittings and mechanisms | machine | ok |
| Zinc | 1 | Brass's other half: no brass without it; Create's zinc parts and decor | machine | ok |
| Tin | 1 | Solder: the join in circuit boards, soldered pipe and the tin can; bronze's other half | machine | ok (C10g) |
| Redstone | 1 | Carries signals, never power: every logic wire, comparator and contraption link | machine | ok |
| Starglass | 1 | The first star material: cut whole on the Arcana bench into Act 1 focus shards; holds Resonium only Act 3 can refine out | magic | ok |
| Bellbronze | 1 | Its hits ring and strike nearby enemies (Tolling) | gear | ok |
| Earth and sky slime, slimesteel | 0-1 | Overslime: durability that grows back | gear | C3 |
| Lead | 2 | Mass: knockback heads, and later radiation shielding | gear, world | C1 |
| Silver | 2 | Bane of the undead; enchanting shelves | gear | ok (its coin role is gone: coins can't be made) |
| Gold | 2 | Piglin barter; the noble half of rose gold and electrum | world | ok |
| Rose gold | 2 | Luck on drops | gear | C4 |
| Electrum | 2 | Carries Resonance: contacts in Resonance parts | magic | ok, if call C6 gives graphite the electrical contacts |
| Shardglass | 2 | Soured Resonium: purified in the Harmonizer into Act 2 focus shards; the Dissonance's crystal | magic | ok |
| Amethyst | 2 | Tunes: the grit in amethyst bronze and the crystal in tuned instruments (calibrated sculk sensors, tuning forks) | machine, gear | ok |
| Mercury | 2 | Alchemy reagent | alchemy | open (C9) |
| Bronze | 3 | Never corrodes: rain, acid and toxins don't wear it | gear | ok (and C2) |
| Verdigris alloy | 3 | Grows back durability in sunlight | gear | C3 |
| Verdigris (copper carbonate) | 3 | Verdigris alloy's ingredient; only from crushing patina copper, the Verdigris Wilds' boulders (#427) | gear | ok |
| Amethyst bronze | 3 | The amethyst broadhead: crystal shards stay in a foe and the next hit bursts them (#541) | gear | ok (#541) |
| Resonium | 3 | The source of Resonance | magic | ok |
| Lapis | 3 | Ultramarine: the blue pigment of rare ink and glazes | magic | ok (its Luck modifier is C4) |
| Neodymium | 3 | Polarity: magnets push or pull up to 27 metal blocks; the Magnetic Caves' crystals supply it (Alex's Caves, depths) | world | ok (#621) |
| Acids and lye | 3 | Reagents: leaching, tanning, soap | alchemy | ok |
| Steel | 4 | The one metal that quenches, tempers and folds (Damascus) | gear | restated |
| Scorchsteel | 4 | Harder on what burns (Scorching) | gear | C5 |
| Obsidian | 4 | Blast-proof plates | world | ok |
| Nether quartz | 4 | The oscillator: comparators, observers and timing parts; reduced to silicon from Act 7 | machine | ok |
| Blaze powder | 4 | Blazing heat | world | ok |
| Ironwood (Twilight) | 4 | None given | gear | open (C9) |
| Steeleaf (Twilight) | 4 | None given (Twilight's own steeleaf gives fortune and looting) | gear | C4 |
| Chromatic compound | 4 | The step into refined radiance and shadow steel | machine | ok |
| Froststeel (Undergarden) | 4 | Shatter: half again the damage on a frozen target (Tinkers' Freezing sets the frost; froststeel breaks it) | gear | ok (#616) |
| Utherium (Undergarden) | 4 | Rotbane: more damage to `#undergarden:rotspawn`; its block is the corrupting catalyst under a mana pool | gear | ok (#616) |
| Rogdorium (Undergarden) | 4 | The purifying catalyst: a rogdorium block under a mana pool (it was the infuser's fuel) | magic | ok |
| Cloggrum (Undergarden) | 4 | The way home: the Crumbling Catalyst. Otherwise Undergarden decor (bars, tiles, lanterns); not a Tinkers tier | world | ok (undergarden call 2) |
| Regalium (Undergarden) | 4 | The Stoneborn's barter crystal | world | open (#617) |
| Cobalt | 5 | Light, fast heads | gear | ok |
| Manyullyn | 5 | Heavy hitters | gear | C1 |
| Hepatizon | 5 | Defensive heads and armor | gear | C2 |
| Netherite | 5 | "Top Overworld armor". The gear family has made it the Tinkers netherite modifier | gear | C7 |
| Queen's slime, cinderslime | 5 | Overslime variants | gear | C3 |
| Knightmetal (Twilight) | 5 | Extra damage to armored targets (Twilight's own behaviour; to confirm in Tinkers) | gear | ok |
| Fiery (Twilight) | 5 | Sets its targets alight | gear | C5 |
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
| Diamond | 6 | Adamant's ingredient; Diamond & Factory makes it | machine | open (C9) |
| Emerald | 2 | The Tinkers emerald modifier and emerald reinforcement. Also the emerald block (building) and a gem for Gemcutting and rockhounding. Never money (rule 8) | gear, world | ok (Ian, 2026-11-29) |
| Starsteel | 7 | Spends Resonance: the gear end of the Resonance chain | gear, magic | restated |
| Certus quartz | 7 | Stores Resonance charge | magic | ok |
| Nickel | 7 | Magnetic coils, and through them every Oritech motor | machine | ok |
| Adamant | 7 | "Very hard heads; machine parts" | gear | C7 |
| Energite | 7 | "Power parts only" | machine | C6 |
| Fluix | 7 | ME networks, and "Oritech power parts" | machine | C6 |
| Silicon | 7 | Logic: processors | machine | ok |
| Plastic | 7 | Rigid housings and insulation | machine | ok |
| Rubber | 7 | Seals, belts, tires | machine | ok |
| Graphite | 1 | Electrical contacts: the brushes in Crafts & Additions' alternator and electric motor (#429); pantograph contacts | machine | ok (C6 a) |
| Refined radiance, shadow steel | 7, 8 | Create's light and dark casings | machine | ok (decor pair) |
| Biosteel | 7 | Merged into steel (late-tech, "one steel") | none | resolved |
| Platinum | 8 | Catalysts | machine, alchemy | ok (its coin role is gone) |
| Uranium | 8 | Fission fuel | world | ok |
| Duratium | 8 | Late machine frames; armor plates | machine | C2 |
| Lithium | 8-9 | Made from brine; no use named | machine | C6 |
| Aluminium | 9 | Light airframes and rocket hulls. No Tinkers row: this is the one exception to rule 4 | machine | ok |
| Tungsten | 9 | Carbide: drill bits | machine | C8 |
| Engine bronze, gunmetal, drill carbide | 9 | The war engines' metals, loot only | gear | C8 |
| Nethersteel (Big Cannons) | 5+ | Cannon barrels | machine | C8 |
| Prometheum | 9 | "Oritech's top material" | machine | C7 |
| Titanium, iridium, helium | 9 | Set with the CelesTech fork | machine | open (C9) |
| Tensium, Pyrrhium, Fulgurium, Prismium, Nullium | 10 | A stored strike; Starfire heat without fuel (Pyrrhium coils: a ring of them in a furnace shell gives Blazing or Starfire with an empty fuel input, `#exile_core:coils/*`, #448); energy weapons; the Stellar Cannon's lens; unmaking | gear, world | ok |
| Enderitium (Legendary Monsters) | 8 | None: a stat tier of End tools | - | cut for platinum (2026-11-29): ore feature off, recipes off, drops become platinum (bosses family) |
| Enderite (outer-End ore) | 8 | Displace: a melee lunge ends behind the target; an arrow pulls the target to you | gear | ok (#541) |
| Ender slime | 8 | Ender-themed, no verb set | gear | open (C9) |
| Manasteel, terrasteel, elementium (Botania) | 4-6 | Mana's metals inside Botania's chain; as Exile Tinkers materials (#766) manasteel's wear is paid from carried mana (Manaborne), a full terrasteel swing sends the Terra Blade's beam (Terra Beam), elementium raises the pixie chance (Pixie Kin) | magic, gear | ok |
| Invar (CelesTech) | 9 | CelesTech's own Fe-Ni ingot (`c:ingots/invar`), in the security console | machine | open (C10) |
| Jade (Goety) | 5 | The soul gem: Goety's foci and soul vessels, in emerald's place (rule 8) | magic | ok |
| Cursed metal (Goety) | 5 | Binds a servant: cursed cages, bars and golem cores | magic | ok |
| Dark alloy, pale steel (Goety) | 5-6 | Goety's later metals, used only inside its chain | magic | open (gear family: Tinkers candidates, or merge into cursed metal; families/goety.md) |

## Ingredient roles

Each material is the ingredient for one kind of part. A recipe uses a material for its role. A housing or frame can
still be iron, because that is iron's role. What decides the act gate is the part that does the work.

The "today" column comes from a scan of the 1,947 recipes we ship: the data pack plus our mods' own recipes. The base
mods' recipes were not scanned, because the content index isn't on this machine. Counts are the times a recipe names the
material's `#c:` tag or canonical item, from `tools/progression/material_uses.py`.

| Material | Ingredient for | Not for | Today |
| --- | --- | --- | --- |
| Iron | Frames, housings, containers, doors, hardware: everyday infrastructure | Anything that carries power, or a tier gate | 134, the default filler; includes fuses, breakers and motors (C10a) |
| Steel | Parts under load or pressure: bearings, pistons, pylons, drill heads, shells, pressure vessels | Housings that iron can do | 54, mostly right |
| Cast iron | Heavy cast bodies: engine blocks, cannon blanks, big pipes, stoves and cookware | Electrical parts | 2, under-used; the cooking pot is iron (C10h) |
| Copper | Whatever carries power or heat: wire, coils, switches, lamps, heat pipes, fuses | Structure | 58, right; it should take the fuses (C10a) |
| Graphite | Contacts and electrodes: pantograph strips, brushes, electrolysis | | 3: the pencil, and the alternator's and electric motor's brushes (#429) |
| Brass | Precision mechanisms: gears, gauges, instruments, keys, sensors, Create logistics | Electrical ratings | 63, mostly right; it holds fuse_250a and fuse_500a (C10a) |
| Bronze | Parts that face water and weather: valves, pumps, fermenters, bells, rain shields, ship fittings | Electrical parts, tier gates | 40, often the Act 3 gate (C10b) |
| Tin | Solder and plating: circuit boards, tin cans | | 1 (bronze only); give it the circuit-board step (C10g) |
| Zinc | Brass's other half; Create's own decor | | 24, right |
| Lead | Seals, weights, shielding, lead-acid batteries | | 0 (C10g) |
| Silver | Mirrors and wards: optics (microscope, scopes), warding rings, undead bane | Tier gates | 14, right (rings, microscope, shelves); the iron spell book is the exception (C10c) |
| Gold | Gilding and inscription: enchanting, scribing, spell books, sigils | Electrical parts, catalysts | 20; it holds fuse_32a, the transformer and the alchemy catalyst (C10a, C10d) |
| Electrum | Anything that moves Resonance | Ordinary electrical parts | 12, mostly electrical: fuses, a battery, the processing unit (C10a) |
| Rose gold | Luck charms | | 0 |
| Nickel | Magnets, coils and motors; hot-working dies (extruders) | Backpack tiers | 16; the diamond backpack and the iron storage upgrade are tier gates (C10e) |
| Cobalt | Cobalt blue (inks, glazes) and light heat-proof parts (burners, braziers) | Rails, tier gates | 15; track, railway casing, wrought iron bar and spell books (C10c, C10f) |
| Platinum | Catalysts and body-safe electrodes: electrolyzers, condensers, plasma arc, implants, neural visor | Tier gates | 23; also the portal frame, keys, antenna, spell books, Gaia pylon and machine frame (C10d) |
| Resonium | Resonance itself: where magic and machines meet | Plain storage | 98, 73 of them in Storage Drawers (C10i) |
| Certus quartz | Stored Resonance: rituals, charging | | 15, right |
| Prometheum | Non-locality: spatial IO, wireless, quantum ring, the top backpack | | 7, consistent; this settles C7 for Prometheum |
| Diamond | Precise cuts: silk touch, quarry bits, gem cutting, scrying lenses | | 5, right |
| Plastic | Insulation and housings for electronics and engines | | 7, right |
| Rubber | Seals, belts, tires | | 3 |
| Silicon | Logic: processors | | |
| Fluix | Per C6 | | 9, all power (battery, solar, flux gate); this supports C6 option (b) |
| Obsidian | Blast-proof parts | | 2 |
| Netherite | The upgrade on a thing you already have | | 2 (bulk cell, sightshelf) |

## Collisions

Each call gives the options and a recommendation. No default has been applied yet: every fix touches the Exile Tinkers
material rows (#6 hook 2) or another family's data. Tracked in #404.

**C1. Three heavy metals: lead, cast iron and manyullyn.**
- Options:
  - (a) Lead keeps mass (knockback, then shielding). Cast iron becomes the casting metal: the only one the basin pours
    into large parts (pipes, casings, cannon blanks), and the cheapest per block. Manyullyn becomes momentum: it hits
    harder each time it strikes the same target.
  - (b) Merge cast iron's gear row into iron, keeping cast iron only as a machine material.
- Recommend (a). Each metal keeps its act, and only the trait text changes.

**C2. Five armor metals: bronze, cast iron, hepatizon, duratium and netherite.** Leather is the sixth.
- Options:
  - (a) Leather: light, no slowdown. Bronze: never corrodes. Hepatizon: projectiles glance off. Cast iron loses its
    armor role (C1a). Duratium becomes machine frames only. Netherite: see C7.
  - (b) Keep the stats ladder.
- Recommend (a). The stats ladder breaks rule 2.

**C3. Two ways to grow durability back: the slime metals and verdigris.**
- Options:
  - (a) The slimes keep regrowth through overslime, Tinkers' own system across four islands. Each slime metal is checked
    so it brings a different overslime verb. Verdigris becomes sun-fed: it is stronger in daylight, which fits the
    Mossback Engine's drop.
  - (b) Verdigris keeps regrowth in sunlight and the slimes are left as they are.
- Recommend (a).

**C4. Two ways to get more drops: rose gold, steeleaf, and Tinkers' lapis Luck modifier.**
- Options:
  - (a) Rose gold owns luck on drops, and the lapis Luck modifier is cut (one way to do each thing). Steeleaf becomes
    the gardener's metal: it clears leaves, crops and plants in an area and replants the crops.
  - (b) The Luck modifier stays and rose gold gets a new verb.
- Recommend (a).

**C5. Fire metals: fiery and scorchsteel** (Ignitium left with Cataclysm, #541).
- Options:
  - (a) Fiery sets targets alight. Scorchsteel hits harder on burning targets, so the two pair on one tool.
  - (b) Merge scorchsteel into fiery.
- Recommend (a). The two become a pair, and neither has to be cut.

**C6. Who carries power: copper, energite, fluix, graphite, electrum and lithium.**
- Options:
  - (a) Copper carries power. Energite makes Oritech's power cores (generators and capacitors). Lithium makes portable
    batteries (backtanks, vehicles, jetpacks). Fluix is ME and data only, and stays the gem-step catalyst. Graphite makes
    electrical contacts and electrodes (pantographs, brushes, electrolysis). Electrum carries Resonance only.
  - (b) Fluix keeps the Oritech power parts and energite is merged into it.
- Recommend (a). Oritech's power recipes that read fluxite or fluix move to energite.

**C7. Top tiers that are only numbers: netherite, adamant and Prometheum.**
- Options:
  - (a) Netherite is only the Tinkers modifier that upgrades a tool you already have. It is no longer a head or armor
    material, which is what the gear family already ships. Adamant: its speed grows with how hard the block is (fast on
    obsidian, debris and deepslate). Prometheum gets a machine role with the late-tech fork, or is cut.
  - (b) Keep them as stat tops.
- Recommend (a).

**C8. The war-engine metals.** Drill carbide is tungsten's carbide. Gunmetal does nethersteel's job (cannon barrels).
Engine bronze is an aluminium bronze.
- Options:
  - (a) Drill carbide becomes tungsten's form. Gunmetal merges into nethersteel. Engine bronze becomes aluminium's
    alloy, or is cut.
  - (b) Keep all three as loot-only Tinkers rows.
- Recommend (a): one material less, and no new verbs needed.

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

**C10. Ingredients picked for their act, not their role.** These are the recipe moves the scan turned up. Each one
swaps a material for the one whose role fits, and keeps the recipe's act by gating it somewhere else.
- **a. Electrical parts.**
  - Problem: the fuses climb a metal ladder (copper 16 A, gold 32 A, electrum 63 and 125 A, iron 125 A, brass 250 and
    500 A). Breakers, the alternator and the electric motor use iron. The capacitor, conduit and connectors use bronze.
    The transformer uses gold.
  - Recommend: copper is the conductor in all of them. A higher rating takes more copper, or a graphite contact.
    Housings stay iron. Files: `light_bulb_addon_create_crafts_and__addions/recipe/fuse_*`, `breaker_*`, and the
    Create Crafts & Additions rewrites.
- **b. Bronze as the Act 3 gate.**
  - Problem: bronze is in the item vault, the cannon carriage and mounts, the compacting drawers, the obsidian storage
    upgrade, the novice spell book, the Apothic enchanting table, the golem charm and the physics assembler.
  - Recommend: bronze keeps the wet parts (bulk fermenter, hydroregulator, rain shield). The others move:
    - Item vault: iron.
    - Cannon mounts: cast iron (C10h).
    - Spell book and enchanting table: gold.
    - Storage upgrades: see e.
- **c. Spell-book tiers climb a metal ladder.**
  - Problem: novice is bronze, apprentice cobalt, iron silver, diamond cobalt, and archmage and netherite are platinum.
  - Recommend: every spell book is bound in leather and gilded with gold. The tier comes from the inks, which already
    climb (common, uncommon, epic, legendary).
- **d. Platinum as the Act 8 gate.**
  - Problem: platinum is in the portal frame, the mine entrance key, the tracking antenna, the Gaia pylon, the machine
    frame and the spell books.
  - Recommend: platinum keeps the catalysts and implants (electrolyzer, condenser, plasma arc furnace, implant table,
    neural visor). Each of the others gates on the part that does its work: Prometheum for the portal frame, brass for
    the key, copper for the antenna. Gold's alchemy catalyst (Botania) stays gold, because it is Botania's own.
- **e. Backpack and storage tiers climb a metal ladder.**
  - Problem: Sophisticated's iron, diamond and netherite tiers and the storage upgrades use nickel and Prometheum as
    gates.
  - Recommend: the ladder is iron hardware, then brass mechanisms, then Prometheum for the top tier (bigger on the
    inside). Nickel leaves storage. This goes with the storage family's worn-backpack call (#16, #95).
- **f. Cobalt in rails.**
  - Problem: cobalt is in the track, the railway casing and the wrought iron bar.
  - Recommend: the track and the casing take steel. The wrought iron bar takes iron.
- **g. Lead and tin have no use.**
  - Problem: lead is in no recipe we ship, and tin only in bronze.
  - Recommend:
    - Lead: the basic battery becomes lead-acid (lead with sulfuric acid), seals, and the radiation shielding block.
    - Tin: solder on the processing unit and circuit boards, in place of electrum.
- **h. Cast iron is barely used.**
  - Problem: cast iron is only in two shells.
  - Recommend: the cooking pot, the stove, engine blocks and the cannon mounts take cast iron.
- **i. Resonium in every drawer.**
  - Problem: 73 resonium uses are in Storage Drawers recipes, so drawers sit at Act 3 behind the magic source.
  - Options:
    - (a) Drawers take iron hardware at Act 1, and only compacting drawers take resonium.
    - (b) Drawers keep resonium as "holds more than it should", and Prometheum's spatial role starts at Act 9 from there.
  - Recommend (a).
- **j. Strays.**
  - Invar (CelesTech, security console): merge it into steel, or give it a role (it barely expands with heat, so
    precision parts that get hot).
  - Industrial iron is still named in the borehead bearing and the rockcutting wheel. It folds into cast iron by tag,
    but both are steel's parts.

**C11. Two seals: beeswax and golden amber.** Both make the Alchemy bench's sealed finish, and spoilage's SEALED
storage is beeswax's. Options: (a) amber stays as the Aether's wax, a second source of one job; (b) amber is cut
(hidden, and golden oak drops nothing when stripped). **Settled: (a)**, Ian, 2026-11-29 (DESIGN-CALLS, aether 3).

## Keeping it true

A new material enters the pack with a row in this table. That row names its signature verb, and the swap test is run
against every row. A family that adds or cuts a material updates this file in the same change.

A recipe we write or rewrite takes each material for its ingredient role. To see what every material goes into
today, run `python3 tools/progression/material_uses.py`, or add `--material bronze` for one material's full list.
A material whose list reads like an act's shopping list, and not like a single kind of part, is being used as a gate.
