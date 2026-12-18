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
- "(C*n* applied)": the call's default was applied on 2026-11-30 (#404), or for C12-C18 on 2026-12-01 (#1386); Ian
  can overrule it in `DESIGN-CALLS.md` § materials.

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
| Sand and glass | 0 | Holds and shows, by grade: crude holds (bottles, flask bodies), clear shows (lenses, instruments, flasks), crystal aims (mirrors, storm lens, laser turret, beacon; Act 4). Finer glass also makes a finer room (`furniture/windows.json`) | alchemy, building | ok (Ian, 2026-12-17) |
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
| Tin | 1 | Solder and plating: the join in the processing unit, computers' plates and the tin can; bronze's other half. Tin keeps rust off only as a coat on another metal, never as a part of its own (C16) | machine | ok (C10g, C16 applied) |
| Redstone | 1 | Carries signals, never power: every logic wire, comparator and contraption link | machine | ok |
| Starglass | 1 | The first star material: cut whole on the Arcana bench into Act 1 focus shards; holds Resonium only Act 3 can refine out | magic | ok |
| Bellbronze | 1 | Its hits ring and strike nearby enemies (Tolling) | gear | ok |
| Earth and sky slime, slimesteel | 0-1 | Overslime, each slime its own way: earth Overgrowth (grows it), sky Skyfall, slimesteel Overcast (holds more) | gear | ok (C3 applied) |
| Lead | 2 | Mass (Tinkers' Heavy), and what stands still: counterweights, the lead sheath on energy wire, lead lining against radiation, and the lead-acid battery, storage that stays where it is built (C15). Litharge in the glass batch makes lead glass, the dense glass that is the Beam Face's lens (Act 7, #984; Ian, 2026-12-13) | gear, world | ok (C1, C15 applied) |
| Silver | 2 | Bane of the undead; enchanting shelves; the Luck modifier (luck books become it, #1083) | gear | ok (its coin role is gone: coins can't be made) |
| Gold | 2 | Piglin barter; the noble half of rose gold and electrum | world | ok |
| Rose gold | 2 | Luck on drops: Tinkers' Luck is its trait; the Luck modifier is made with silver (#1083) | gear | ok (C4 applied) |
| Electrum | 2 | Carries Resonance: contacts in Resonance parts. The fuses left it for copper (C6) | magic | ok (C6 applied) |
| Shardglass | 2 | Soured Resonium: purified in the Harmonizer into Act 2 focus shards; the Dissonance's crystal | magic | ok |
| Amethyst | 2 | Tunes: the grit in amethyst bronze and the crystal in tuned instruments (calibrated sculk sensors, tuning forks); AE2's growth accelerator already speeds budding amethyst (Act 7) | machine, gear | ok |
| Mercury | 2 | Quickens: quicksilver is the Alchemy bench's quick finish (cinnabar from crushed redstone ore, roasted in the retort, #1083) | alchemy | ok (C9 applied) |
| Bronze | 3 | The Electric Age's core material ([ages.md](ages.md)). Never corrodes, in its own right: Weatherproof (no wear while wet) on gear, and the wet parts (fermenter, rain shield, press, net, watering can) | gear, machine | ok (C2, C16 applied) |
| Verdigris alloy | 3 | Sunfed: stronger in clear daylight, on blades and plating (the Mossback Engine's drop; built in #934) | gear | ok (C3 applied) |
| Verdigris (copper carbonate) | 3 | The blue-green pigment (cyan dye, #1288) and verdigris alloy's ingredient; only from crushing patina copper, the Verdigris Wilds' boulders (#427) | gear | ok |
| Amethyst bronze | 3 | The amethyst broadhead: crystal shards stay in a foe and the next hit bursts them (#541) | gear | ok (#541) |
| Resonium | 3 | The source of Resonance | magic | ok |
| Lapis | 3 | Ultramarine: the blue pigment of ink (rare ink, scribing); synthetic ultramarine from Act 7 (#1527). Glaze is cobalt's (C12) | magic | ok (C12 applied; its Luck modifier is re-cut in silver, C4 and #1083) |
| Neodymium | 3 | Polarity, Alex's Caves' own: its scarlet and azure magnets push and pull up to 27 metal blocks, maglev rails, the magnetic activator. And the Act 3 lodestone: two iron ingots stroked on a neodymium ingot become two magnets (`tfmg:magnet`), the poles of the alternator and electric motor, until nickel makes them cheaper at Act 7 (Ian, #1386, 2026-12-12) | machine, world | ok (#621; #1386 Ian 2026-12-11, 2026-12-12) |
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
| Cobalt | 5 | The Alloy Age's core material ([ages.md](ages.md)): the base metal of the Nether alloys (manyullyn, hepatizon). Light, fast heads. As an ingredient, cobalt blue: the glaze fired onto ceramics and stained glass, and light heat-proof parts. Ink is lapis's (C12) | gear, world | ok (C12 applied) |
| Cinderite | 5 | Slagcutter: cuts Foundry stone faster than any other head (cobalt and its alloys only pass the breaker line); the Slag Regent's metal, and its Ember fires cobalt into more (#65, #1337) | gear | ok |
| Pyrium (Iron's Spellbooks) | 5 | The trophy metal: proof of the Echo of Tyros, found only in his citadel's vault and drops, cast into his statue and the disc "Flame Still Burns". No gear, no crop, no nugget or block (DESIGN-CALLS, the mithril and pyrium call, #545); it melts and casts as ingots only | world | ok (#1386); excluded from the gear ledger's `mod_metals` hook (#1371) |
| Manyullyn | 5 | Insatiable: each hit in a fight hits harder than the last | gear | ok (C1 applied) |
| Hepatizon | 5 | Recurrent: a hit taken raises its protection for a while (armor); Momentum on tools (Tinkers' own) | gear | ok (C2 applied) |
| Netherite | 5 | The upgrade on a thing you already have: only the Tinkers netherite modifier, never a head or armor | gear | ok (C7 applied) |
| Queen's slime, cinderslime | 5 | Overslime variants: queen's Overlord (durability becomes overslime), cinder Overburn (fuel becomes overslime) | gear | ok (C3 applied); kept, Ian 2026-12-12 (#2482: the cap is a target) |
| Ichor slime | 4 | Overslime its own way, Godspeed (Tinkers' own, on the slime stat), and arrowheads that Rebound and Bounce. Its crystal is the reagent of Tinkers' force modifiers (Strength, Power, Bonking, Boundless) and the ichor staff. From the blood slime island on the Nether ceiling | gear | ok (C3 applied; checked against the NeoTinkers 3.12.1 jar, 2026-12-01); kept, Ian 2026-12-12 (#2482: the cap is a target) |
| Knightmetal (Twilight) | 5 | Valiant: more damage to armored targets; Stalwart armor (confirmed in Tinkers 3.12) | gear | ok |
| Fiery (Twilight) | 5 | Sets its targets alight (Tinkers' Fiery); its armor resists burning attackers | gear | ok (C5 applied); kept, Ian 2026-12-12 (#2482: the cap is a target) |
| Carminite (Twilight) | 6 | Matter that comes and goes: the Carminite Builder lays bridge blocks that vanish behind you, and a golem with the carminite upgrade phases out, unseen and unhurt, for a few seconds after a hit. Borer essence, redstone and a ghast tear, in the Dark Tower | machine, gear | ok (#1386) |
| Zanite (Aether) | 5 | Cling: a zanite tool used on a block while falling bites in and stops the fall, a piton (exile_tinkers:zanite, #633). Was Plunge, which is the warhammer's Smash | gear | ok |
| Ambrosium (Aether) | 5 | The light that burns in the Aether: ambrosium torches stay lit where every other flame is snuffed; fuels the Incubator (#634) | world | ok |
| Golden amber (Aether) | 5 | Seals: the sealed finish at the Alchemy bench, beside beeswax (#634); Ian kept it (C11) | magic | ok |
| Icestone (Aether) | 5 | Freezes the fluids beside it, water to ice and lava to obsidian, which no ice does; also a room_cold source (#634) | world | ok |
| Forgotten metal (Undergarden) | 5 | Homeground: more damage to the Undergarden's creatures (not its boss) and faster through its stone, as the forgotten tools did | gear | ok (#616); kept, Ian 2026-12-12 (#2482: the cap is a target) |
| Skyroot, holystone (Aether) | 5 | A wood species (the lightest handles) and a building stone | gear, world | ok |
| Swet ball (Aether) | 5 | Slime (`#c:slime_balls`), plus spreading grass on dirt | world | ok |
| Arsenic | 5 | Poison reagent | alchemy | ok |
| Gravitite (Aether) | 6 | Uplift: a full hit throws the target about three blocks up, less by knockback resistance; Galebrass's Ballast inverted (exile_tinkers:gravitite, #633). Vehicle lift stays levitite's | gear | ok |
| Echo shard | 6 | Hushed: kills and footsteps make no vibration (sculk, the Warden and listeners don't hear them) | gear | ok (#541) |
| Echo-bearing ore | 6 | Resonium bound in sculk: the echo resonators that open Apotheosis's deeper enchanting tiers | magic | ok |
| Heavyweight (Alex's Caves) | 3 | Wrecking: with a chain on a melee tool, a full hit shoves harder and a target slammed into a wall takes the impact. Lead holds you still, gravitite throws up; this makes the wall the weapon | gear | ok (#347) |
| Abyssal amethyst (Aquamirae) | 4 | Abyssal Sight: a helmet that sees under water as by day. Not amethyst's tuning nor amethyst bronze's broadhead | gear | ok (#347) |
| Corrodent teeth (Alex's Caves) | 6 | Burrowing: a bow's or crossbow's arrows bore up to five blocks (deepslate or softer) and drop nothing, so it opens holes, not mines | gear | ok (#347) |
| Shadow silk (Alex's Caves) | 6 | Shrouded: armour that hides you from mobs in the dark (a quarter of their range in light 7 or less). Hushed hides your sound; this hides your shape | gear | ok (#347); kept, Ian 2026-12-12 (#2482: the cap is a target) |
| Resonarium (Deeper and Darker) | 6 | Sonic Ward: armour plating that takes a fifth off the Warden's sonic boom per piece (`#exile_tinkers:sonic`) | gear | ok (#347) |
| Sculk bone (Deeper and Darker) | 6 | Echolocation: a helmet hears as the blind Shattered do, lighting moving creatures within 16 blocks before you strike (bellbronze's Tolling lights them when you hit); Hushed and sneaking ones stay dark | gear | ok (#347) |
| Soul crystal (Deeper and Darker) | 6 | Souls: Tinkers' Soulbound (the tool stays with you through death) takes it in place of the echo shard, which keeps only Hushed | gear | ok (#347) |
| Reinforced echo shard (Deeper and Darker) | 6 | None: the warden armour and Soul Elytra it made are cut, and the echo shard already has Hushed | - | cut for resonarium's Sonic Ward (#347) |
| Diamond | 6 | Precise cuts: the abrasive and cutting edge (gem cutting, silk touch, scrying lenses) and adamant's ingredient; synthetic by the freeze chain from Act 7. Bits are tungsten's (C14) | machine | ok (C9, C14 applied: the Bedrock Extractor's bit is carbide since 2026-12-13) |
| Emerald | 2 | The Tinkers emerald modifier and emerald reinforcement. Also the emerald block (building) and the Earth socket gem, cut from four emeralds ([gemstones.md](../gemstones.md)). Grown by flux from beryl and chromium from Act 7 (#1527). Never money (rule 8) | gear, world | ok (Ian, 2026-11-29) |
| Ruby (red corundum) | 2 | The gain medium: every laser emitter takes a ruby rod ground on the lapidary wheel (Act 7, #1516); synthetic ruby by flame fusion from Act 8, doped with chromium oxide (#1527; furnace and gating still needed). Also the Warlord socket gem | machine, gear | ok (Ian, 2026-12-01) |
| Sapphire (blue corundum) | 2 | The beam window: sapphire glass lets a laser beam through unburnt, so a beam can enter a sealed room (Act 7, #1516); the glass takes blue corundum (#1516). Also the Guardian socket gem | machine, gear | ok (Ian, 2026-12-01) |
| Chromium oxide | 7 | The dopant: a pinch turns grown corundum into ruby and grown beryl into emerald. Washed out of nickel ore's chromite (#1527) | machine | ok (Ian, 2026-12-01) |
| Alumina | 7 | The gem lab's feed: alum spun clean and calcined, grown into corundum, pressed into jade, fired into ultramarine (#1527). Not aluminium metal (Act 9) | machine | ok (Ian, 2026-12-01) |
| Corundum, the other seven colours | 2 | Socket gems only, one verb each (padparadscha, yellow, green, indigo, violet, white and black star sapphire, [gems.md](gems.md)); the crystal blocks, panes and lamps are decor | gear, world | ok (Ian, 2026-12-01) |
| Starsteel | 7 | Spends Resonance: the gear end of the Resonance chain | gear, magic | restated |
| Certus quartz | 7 | Stores Resonance charge: the pack's one magic charge (Ian, #1386). Ars' source gem stays Ars' own | magic | ok (#1386 Ian 2026-12-11) |
| Nickel | 7 | Magnets: permanent poles, magnetic coils and through them every Oritech motor and later machine (Ian, #1386). A nickel and an iron ingot make four magnets, the cheap way; before Act 7 a magnet is iron stroked on a neodymium lodestone (two for a neodymium ingot). In gear the magnet is swung, Disarming: a fully charged hit pulls what a mob holds out of its hand for 5 seconds (it has it back after, and before it dies; not bosses). Not Tinkers' Magnetic (gathers drops) or the Arc Wand's Magnetise (bends arrows) | machine, gear | ok (#1386 Ian 2026-12-11, 2026-12-12; gear #3511 Ian 2026-12-14) |
| Adamant | 7 | Hardbite: mines faster the more blast-resistant the block (obsidian, debris, deepslate); machine parts. The material lands with #934 | gear | ok (C7 applied) |
| Energite | 7 | Power cores: Oritech's generators, flux gates, the solar array, the advanced battery's core. In gear the core is turned by the arm, Dynamo: each block broken and each blow landed makes charge by the work done and puts it in the first thing you carry that takes charge. The only gear that makes charge; Manaborne spends Resonance to save wear | machine, gear | ok (C6 applied; gear #3511 Ian 2026-12-14) |
| Fluix | 7 | ME and data only (machine frames, condensers); the gem-step catalyst | machine | ok (C6 applied) |
| Silicon | 7 | Logic: processors | machine | ok |
| Plastic | 7 | Rigid housings and insulation | machine | ok |
| Rubber | 3 | Seals, belts, tires: latex tapped from rubber trees (#7) becomes the tires of the first built vehicles | machine | ok |
| Graphite | 1 | Contacts that wear: the brushes in Crafts & Additions' alternator and electric motor (#429), pantograph strips, arc electrodes (the foundry, the plasma arc furnace) | machine | ok (C6 a, C13 applied) |
| Refined radiance, shadow steel | 7, 8 | Create's light and dark casings | machine | ok (decor pair) |
| Biosteel | 7 | Merged into steel (late-tech, "one steel") | none | resolved |
| Platinum | 8 | Catalysts: the surface a reaction runs on and is not used up (electrolyzer cells, condensers, the atomic forge), and so the one metal a body tolerates (implants). Contacts that wear are graphite's (C13) | machine, alchemy | ok (C13 applied; its coin role is gone) |
| Osmium | 8 | Contacts and pivots that never wear: the Bedrock Extractor's drill string turns on an osmium pivot, and the laser receiver's beam contacts are osmium. The opposite of graphite's contacts, which wear (C13). Ingots since 2026-12-01 (Ian, #1494): washed out of crushed raw platinum, 1 in 4; melts and casts as Tinkers' molten osmium | machine | ok (#1507; default from the Mekanism audit, docs/multiblocks.md) |
| Draconium | 8 | Holds and throws charge: the Energy Core, the energy crystals and the fusion injectors (Draconic Evolution, End ore only, 2026-12-11). Awakened draconium (the Dragon's heart, Act 9) is the draconic tier's ingredient only. Catalysts stay platinum's, contacts graphite's and osmium's | machine | ok (endgame family) |
| Infinity | post | Endless: a Tinkers part that cannot break and never needs repair; the Recurrence's reward, one ingot per won run (Re:Avaritia, 2026-12-11) | gear | hook (#3246) |
| Uranium | 8 | Fission fuel | world | ok |
| Radon | 8 | Light from decay: the gas that glows in radon lamps and the siren light. Its world form is Alex's Caves' bottle of radon, filled over the Toxic Caves' geothermal vents; that bottle is radon's pack item, ChemLib's radon its square on the chart (element-name rule) | world | ok (#1371) |
| Fluorite | 1, 8 | Its gem (Act 1) fluoresces; crushed to fluorspar (CaF2) it is the one fluorine reagent: distilled with sulfuric acid to hydrogen fluoride, which fluorinates yellowcake to UF6 (#2523, docs/plans/hbm-port.md keep row 2) | alchemy (reagent) | ok |
| Depleted uranium | 8 | Fertile matrix for plutonium: the enrichment cascade's tails (#2523) are U-238, which becomes and carries plutonium fuel. The RBMK's U-238 breeder rod (2 depleted uranium) catches neutrons of any speed and comes out as a MOX rod; the MOX rod itself is plutonium in a depleted-uranium matrix; PUREX gives a spent MOX rod's depleted uranium back (#2775, #2805, #2763). Thorium breeds the other product (U-233, slow neutrons only); shielding stays lead's and casing steel's | machine | ok |
| Thorium | 8 | Breeding fuel: the RBMK's Th-232 breeder rod catches slow neutrons and comes out as an HEU-233 rod, the runaway fuel that never levels off (#2775, #2805). Not fission fuel itself, which is uranium's; the ThMEU rod stays as a mixed fuel | machine | kept (Ian's 2026-12-08 card: Nuclear Science's wet bench leaches thorium to thorianite; the Chemist's lab reduces it, #3360). Two sources (Ian, 2026-12-13, #2782): monazite ore, scattered seldom (one chunk in six, Act 8), and thorianite as a byproduct of the uranium leach at the Chemist's lab |
| Beryllium | 8-9 | Neutron reflector: it sends neutrons back into a core (the RBMK's reflector columns) and is the (alpha, n) target of the Ra-Be and Po-Be source rods that start a cold core or a pile (#2525, #2526). Its isolation from beryl is Act 9 (materials.csv) | machine | open: the reflector and sources need it at Act 8, before beryl is isolated; #2782 |
| Zirconium | 8 | Cladding: the tube that stands between fuel and water, transparent to neutrons (fuel rods). Not lead's shielding or steel's casing | machine | designed: no recipe takes it and no road makes it from zircon yet; #2782 |
| Duratium | 8 | Late machine frames only: no armor, no Tinkers row. Not an implant part and not the Bedrock Extractor's gate since 2026-12-13 (#1386) | machine | ok (C2 applied) |
| Overcharged crystal (Oritech) | 8 | The overcharge: more charge than a cell holds, in one crystal, spent whole to force a change (two make Prometheum at the atomic forge; one seeds a budding amethyst in the assembler; two crown the Ultimate addon). Collided from fluix and energite dust, or built from an advanced battery, amethyst and superconductor | machine | C18: 18 tier I implants and the Bedrock Extractor take it as Act 8's gate |
| Lithium | 5-9 | The light cell, power that is carried or worn: the advanced battery, the vehicles' battery pack, the holotablet, the robots (C15) | machine | ok (C6, C15 applied) |
| Oxygen | 6 | Washes ore: the gas-wash plant's drum scours raw ore with oxygen from the electrolysis cell for three of its metal (#2340). Not a fuel or an atmosphere here; breathing in space is the suits' | machine | default, Ian may overrule (#3390); designed (#2340) |
| Aluminium | 9 | Light airframes and rocket hulls. No Tinkers row: this is the one exception to rule 4 (its molten fluid, kept at Act 9 since #1494, casts ingots only, not parts) | machine | ok |
| Tungsten | 9 | Carbide: every bit that bites rock, drill and quarry alike. Drill carbide is its form (Superb Warfare's cemented carbide): the carbide drill head and the Bedrock Extractor's bit take it (C14) | machine | ok (C8, C14 applied) |
| Engine bronze, gunmetal, drill carbide | 9 | Folded: drill carbide is tungsten's form, gunmetal merged into nethersteel, engine bronze cut | none | resolved (C8) |
| Nethersteel (Big Cannons) | 5+ | Cannon barrels; gunmetal merged into it | machine | ok (C8 applied) |
| Prometheum | 9 | Non-locality: spatial IO, wireless, quantum ring, the portal frame, the top backpack and drawer upgrade. In gear the tool is in two places, Entangled: sneak and use it on a container to link them, and what it mines, and the drops of what it kills, arrive there from any distance while the container's chunk is loaded. Not Magnetic (pulls drops to you) or Displace (moves you) | machine, gear | ok (C7 applied; gear #3511 Ian 2026-12-14) |
| Dragon bone (Ice and Fire) | 5 | Dragonbane: extra damage against dragons (the Ice and Fire three and the Ender Dragon). A hunter's material: no other trait aims at one kind of foe except Rotbane (the Undergarden's rot) and Smite (the undead) | gear | ok (#2496); kept, Ian 2026-12-12 (#2482: the cap is a target) |
| Dragon scale (Ice and Fire) | 5 | Dragonhide: fire and magic turned aside, armour plating only. Fire protection alone is Tinkers' own and magic alone is silk's; the pair is the dragon's | gear | ok (#2496); kept, Ian 2026-12-12 (#2482: the cap is a target) |
| Sea serpent scale (Ice and Fire) | 5 | Light plating for the deep: breathe underwater and swim fast (Tinkers' respiration and depth strider together). Bronze faces water by being struck by it; this one lives in it | gear | ok (#2496) |
| Gravewax (Dread Lich) | 6 | Hush: a foe it strikes cannot heal for 4 seconds (regeneration, potions, lifesteal, its own mending). Not Necrotic (heals the wielder) or Withering (a wither effect); nothing else stops a struck foe's healing. The Dread Lich's drop (`docs/bosses/28-dread-lich.md`): head and binding, tier 4, trait `exile_tinkers:hush`, item `exile_frontier:gravewax`; its part sprites wait on the part-sprite generator | gear | built (#3201, #3455, not compiled) |
| Kithbone (the Lich Lord; planned, not built) | 6 | Kinship: armour of it is a tenth harder for each creature on your side within 5 blocks, to four. Not Lodestar (draws foes) or any pack bonus on a weapon; nothing else pays armour for company. The Lich Lord's drop (`docs/bosses/33-lich-lord.md`). |
| Gloamroot (the Mother) | 5 | Taproot: a foe it strikes is held to the ground for 2 seconds (it cannot jump, fly, climb or be knocked away; it can still walk and strike). Not Ironwood's Deciduous, the Heavy prefab's Immovable (which holds you) or Gravewax's Hush; nothing else pins a foe. The Mother's drop (`docs/bosses/31-mother.md`): head, handle and binding, tier 3, trait `exile_tinkers:taproot` | gear | built (#3161, not compiled) |
| Dreadvelvet (Dread Queen) | 6 | Heraldry: a foe you strike is marked for 6 seconds and the next blow an ally lands on it strikes a third harder, once. Nothing else rewards a team's focus. The Dread Queen's drop (`docs/bosses/29-dread-queen.md`): binding, maille and plating, tier 4, trait `exile_tinkers:heraldry` | gear | built (#3113, #3455, not compiled) |
| Warden carapace | 6 | Listening: sneak still for a second and every mob within 16 blocks that is hunting you glows through walls for 3 seconds. Not sculk bone's Echolocation (shows what moves) or a spyglass; nothing else tells you what has heard you. The Warden's drop (`docs/bosses/09-warden.md`): binding, maille and plating, tier 4, trait `exile_tinkers:listening` | gear | built (#3455, not compiled); default, Ian may overrule |
| Tithebone | 7 | Denying: what strikes the wearer cannot heal for 3 seconds. The worn half of Gravewax's Hush (which is the weapon's), so armour only: maille and plating, no binding. The Wither's drop (`docs/bosses/10-wither.md`), tier 4, trait `exile_tinkers:denying` | gear | built (#3455, not compiled); default, Ian may overrule |
| Drawsteel | 7 | Disjoint: a blow on a foe's breakable part (a limb, a plate, a coupling, a crown petal) counts half again toward breaking it; the body takes no more. The Hundredcar's drop, its lesson as a trait (`docs/bosses/30-hundredcar.md`). Not knightmetal's Valiant (armoured targets), Moonhorn's Unmoored (anything airborne), Feathergold's Weighing (the side struck) or adamant's Hardbite (blocks). A head material: never melted, forged at a seething blaze on the steel anvil | gear | ok (#3078) |
| Dragon membrane | 8 | Wingbeat: while gliding, jump once to beat up 6 blocks and 2 forward; regained on landing. The Gimbal's wings only glide and a rocket spends itself; this climbs for nothing. The Ender Dragon's drop (`docs/bosses/11-ender-dragon.md`): maille only (the lining of a worn piece), tier 4, trait `exile_tinkers:wingbeat`; two also strap the Seal Harness | gear | built (#3455, not compiled) |
| Starborn (the Starborn Plate) | 8 | Lodestar: while you sneak, every foe within 8 blocks that can see you is drawn toward you at a slow walk, to arm's length; a foe behind a wall is not, and a boss holds its ground. It gathers a fight onto the wearer and strikes nobody (Displace, the Gaff and Undertow move one foe on a blow). Off a part broken from a boss returned Starborn (`docs/bosses/05-mossback-engine.md` § Starborn): plating only, tier 4, Tithebone's armour, trait `exile_tinkers:lodestar`; the plate is also star matter for the Stellar Cannon | gear | built (#3509, Ian 2026-12-14; not compiled) |
| Chiavellite | 9 | Passkey: the key that fits every lock. The tool used on an iron door or trapdoor swings it, and on a Cast Lock or hangar lock opens it with no key spent (25 durability a lock). The Iron Harrier's drop (`docs/bosses/15-iron-harrier.md`), the order's key metal; two ingots press hot into a hangar key. Never melted: no smeltery fluid, forged at a seething blaze. Not cinderite's Slagcutter (cuts the stone round a lock) or Unbinding (cuts tethers) | gear | ok (#3002) |
| Moonhorn | 9 | Unmoored: a hit on anything off the ground (leaping, flying, knocked aloft, falling) strikes half again as hard. The Selenarch's drop, its lesson as a trait (`docs/bosses/26-selenarch.md`). Not Heavyweight's Wrecking (shove into a wall), gravitite's Uplift (the launch, which it pays off) or lead's mass; the boss's material, not Act 9's core (tungsten) | gear | ok (#2290) |
| Titanium | 9 | Takes rocket exhaust: nozzles. In gear the plate takes it for you, Ablative: fire and blast that would hurt you are taken by the plating instead, a quarter by each piece, and the plate pays in durability. Plating and maille only, no head. Not Dragonhide (a share off fire and magic for nothing) or Obsidian Faced (a raised shield stops a blast) | machine, gear | ok (C9 applied; gear #3511 Ian 2026-12-14) |
| Iridium | 9 | Iridium alloy contains stellar matter: containment cells, top tanks and pipes. In gear the vessel closes round what it strikes, Containment: a struck foe cannot teleport for 5 seconds, and a blast it sets off goes nowhere. The material is made from CelesTech's iridium alloy (the element has no source). Not Taproot (holds a foe to the ground), Hush (no healing) or Put Back | machine, gear | ok (C9 applied; gear #3511 Ian 2026-12-14) |
| Helium | 9 | What the condenser packs into star cores | machine | ok (C9 applied) |
| Starlight crystal (CelesTech) | 9 | Stardust's richest source: one collided with charged certus gives four stardust for the condenser (stellar slag gives one and presolar grain two: three finds of one job, so they have no rows). A space find, never made | machine | C18: 20 tier II and III implants take it as Act 9's gate |
| Pulsing crystal (CelesTech) | 9 | The pulse of a variable star: the condenser's seed for the Cepheid variable's nebula core, and nothing else. A space find, never made | machine | ok (#1386) |
| Tensium, Pyrrhium, Fulgurium, Prismium, Nullium | 10 | A stored strike; Starfire heat without fuel (Pyrrhium coils: a ring of them in a furnace shell gives Blazing or Starfire with an empty fuel input, `#exile_core:coils/*`, #448); energy weapons; the Stellar Cannon's lens; unmaking | gear, world | ok |
| Enderitium (Legendary Monsters) | 8 | None: a stat tier of End tools | - | cut for platinum (2026-11-29): ore feature off, recipes off, drops become platinum (bosses family) |
| Sky steel (MEGA Cells) | 8 | The cell alloy: the housing of MEGA's cells, which hold more than they should (charged certus, iron and sky stone in water). In gear it holds a blow, Holdover: what a killing blow did not need stays in the tool for 10 seconds and lands with the next blow, never more than the dead foe's whole health. Not Afterring, Resonant or Broadhead (each pays one hit twice on one foe) | machine, gear | ok (#3511 Ian 2026-12-14) |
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
item, from `tools/progression/material_uses.py`. The out-of-role moves (#1083) are done (2026-12-01). Rows touched by #1386
carry a count dated 2026-12-01, from that day's scan of 4,440 recipes (it counts every form, molten recipes included).

| Material | Ingredient for | Not for | Today |
| --- | --- | --- | --- |
| Iron | Frames, housings, containers, doors, hardware: everyday infrastructure | Anything that carries power, or a tier gate | 378, the default filler; now also the drawers' and backpacks' hardware (C10e, C10i), the apid library, Mystical Agriculture's machine frame and the magnetic stabilizer's base (C17) |
| Steel | Parts under load or pressure: bearings, pistons, pylons, drill stems, shells, pressure vessels, rails | Housings that iron can do; bits (tungsten's) | 147 (2026-12-01); took the track, railway casing, borehead bearing, rockcutting wheel and security console (C10f, C10j); left Mystical Agriculture's altar, pedestal, accelerator, can and frame and Ars' apparatus (C17) |
| Cast iron | Heavy cast bodies: engine blocks, cannon blanks and mounts, big pipes, stoves and cookware | Electrical parts | 18: stove, cooking pot, skillet, diesel engines, cannon mounts and carriage (C10h) |
| Copper | Whatever carries power or heat: wire, coils, switches, lamps, heat pipes, fuses | Structure | 165 (2026-12-01); every fuse now, and the transformer's windings (C10a); left the Act 0 workbench, the carpenter's and mason's tables and the saddle (C17) |
| Graphite | Contacts that wear: pantograph strips, brushes, arc electrodes, fuse contacts | Catalysts and anything a bath or a body must not eat (platinum's, C13) | 11 (2026-12-01): the pencil, the alternator's and motor's brushes (#429), the 63-250 A fuse contacts, the foundry's arc electrodes and now the plasma arc furnace's (C13) |
| Brass | Precision mechanisms: gears, gauges, instruments, keys, sensors, Create logistics, storage tiers | Electrical ratings | 137 (2026-12-01); left the fuses, took the mine entrance key, physics assembler, diamond backpack and storage upgrade II, and from gold the weighted ejector's launch plate and the stock ticker (C17) |
| Bronze | Parts that face water and weather: valves, pumps, fermenters, bells, rain shields, ship fittings | Electrical parts, tier gates | 8, all wet parts: hydroregulator, rain shield, fishing net, bulk fermenter, hydraulic press, refinery, the bio generator's digester and Oritech's fluid addon; now also Mystical Agriculture's watering can (C17). The gates moved (C10b, #1083) |
| Tin | Solder and plating: circuit boards, the processing unit, tin cans | | 5: bronze, computers' plates, the processing unit's solder (C10g) |
| Zinc | Brass's other half; Create's own decor | | 24, right |
| Lead | Weights, shielding, cable sheaths, and batteries that stand still (lead-acid) | Cells that are carried or worn (lithium's, C15) | 28 (2026-12-01): the lead-acid basic battery, energy wire sheaths, lead lining, bullets, the reactor controller (C10g), the ejector's counterweights and now the steam engine's governor weights (C17); the vehicles' battery pack left for lithium (C15) |
| Silver | Mirrors and wards: optics (microscope, scopes), warding rings, undead bane | Tier gates | 55 (2026-12-01); the iron spell book left it (C10c); the eyes of air and sandstorm sight their bosses through it (#1083), and now the End's three (C17); the apid library left it for iron; the apiary still takes it as Act 2's gate (C17) |
| Gold | Gilding and inscription: enchanting, scribing, spell books, sigils | Electrical parts, catalysts, machine plate | 87 (2026-12-01); every spell book, the enchanting table, golem charm and Gaia pylon (C10b-d), Mystical Agriculture's altar and pedestal (C17); left fuse_32a and the transformer, and Create's steam engine, weighted ejector and stock ticker (C17) |
| Electrum | Anything that moves Resonance | Ordinary electrical parts | 4: the resonance cell and theodolite, Iron's chronicle and portal frame. The eyes of air and sandstorm took silver, its electrical parts copper, lead or graphite (#1083) |
| Rose gold | Luck charms | | 0 |
| Nickel | Magnets, coils and motors; hot-working dies (extruders) | Backpack tiers | 37 (2026-12-01); left storage (C10e) and the End's eyes (C17). The magnets are its (Ian, #1386) |
| Cobalt | Cobalt blue glaze (ceramics, stained glass) and light heat-proof parts (burners, braziers) | Inks (lapis's, C12), rails, tier gates | 20 (2026-12-01): the ritual brazier, kindled crucible, storm lens, the Ara Vitae's base, cinderite and the defender capsule; left rails, the wrought iron bar and spell books (C10c, C10f) and epic ink (C12); the Eye of Soul still takes it as Act 5's gate (C17) |
| Platinum | Catalysts, and the inert metal a body tolerates: electrolyzers, condensers, the atomic forge, implants, neural visor | Tier gates; contacts that wear (graphite's, C13) | 19 (2026-12-01): catalysts and implants, the atomic forge and shrinker's catalysts. The laser receiver's electrodes, which were neither, went to osmium (C13, #1507). The plasma arc furnace's electrodes left for graphite (C13). The gates moved (#1083): big grids to steel and superconductors, flux gate to uranium, chip bank to iron, holotablet to lithium, belt Mk2 to rubber, bolted grist to chorus, obsidian path to bloodstone |
| Osmium | Contacts and pivots that never wear: the Bedrock Extractor's drill pivot, the laser receiver's beam contacts | Contacts that wear (graphite's); catalysts (platinum's); bearings under load (steel's) | 2 (2026-12-09, #1507): the extractor's pivot (an ingot) and the receiver's contacts (four nuggets) |
| Resonium | Resonance itself: where magic and machines meet; compacting | Plain storage | 29; drawers take iron, only compacting drawers and upgrades keep it (C10i); now also Mystical Agriculture's growth accelerator (C17) |
| Certus quartz | Stored Resonance: rituals, charging | | 15, right |
| Prometheum | Non-locality: spatial IO, wireless, quantum ring, the portal frame, the top backpack and drawer upgrade | | 17 (C7, C10d, C10e) |
| Diamond | Precise cuts: silk touch, gem cutting, scrying lenses | Bits (tungsten's, C14), tier gates | 12 (2026-12-01); left the quarry addon, five Goety foci, the lava crystal and the star fertilizer (C14, C17). The Bedrock Extractor's bit went to carbide (C14, Ian 2026-12-13); the focus of block shaping, Goety's budding amethyst and the beacon still take it as a gate (C17) |
| Plastic | Insulation and housings for electronics and engines | | 7, right |
| Rubber | Seals, belts, tires | | 4: tires, the lane belt Mk2 (#1083) |
| Silicon | Logic: processors | | |
| Fluix | ME and data only (C6) | Power parts | 8; its battery recipe is removed and Oritech's power parts take energite |
| Energite | Power cores: generators, flux gates, the solar array, battery cores (C6) | ME | 7 |
| Lithium | Cells that are carried or worn: the advanced battery (C6), the holotablet, the vehicles' battery pack (C15) | Storage that stands still (lead's) | 13 (2026-12-01): those, MineTorio's two robots and the spidertron |
| Obsidian | Blast-proof parts | | 2 |
| Netherite | The upgrade on a thing you already have | | 2 (bulk cell, sightshelf) |
| Tungsten | Bits: whatever bites rock (carbide) | | 2: the carbide drill head (three ingots) and the Bedrock Extractor's bit (one ingot; C14, Ian 2026-12-13) |
| Titanium | What takes rocket exhaust: nozzles | Hull plates, tier gates | 1: the titanium nozzle. The magnetic stabilizer keeps its own titanium casing; its two loose plates went to iron (C17) |
| Aluminium | Light airframes and rocket hulls: what flies | | 5: the spidertron, its remote and the sputnik; the Flügel Tiara and Goety's flight focus (C17) |

**Shared roles, on purpose (#1631).** A metal owns its part role alone. A few everyday jobs are the other way round:
several materials fill one job, each from a different road (rule 13's lens), so a player can do the job the way
their game is going. They are role tags that Exile Core's `IngredientRoles` points recipes at, only where the item
does that job ([design-calls-ingredient-roles.md](design-calls-ingredient-roles.md)). They pass the swap test because
the roads differ (where you get it, what you risk), not the numbers. A material that exists only to be one more road
to a shared role (hide glue, congealed blood) has the road as its signature.

| Role tag | Job | Members and their roads |
| --- | --- | --- |
| `#exile_core:binders` | Holds things together: leads, glue, tape, sealant, bobbers, book binding | Slime ball (fight slimes, Act 1), dough (kitchen, Act 0), rice balls and sticky rice (paddy and kitchen, Act 2), honey (the hive, Act 0), pewen sap (forage, Act 2), hide glue (husbandry: hooves in the pot, Act 1), congealed blood (blood magic: the Ara Vitae, Act 5) |
| `#exile_core:gelling_agents` | Sets a jelly: jellos, jellies, puddings, marshmallow | Slime ball, hide glue (gelatin), agar (kelp in the pot, Act 1) |
| `#exile_core:cordage` | Ties, binds, hangs: leads, rope, nets, lights, bags, saddles, wicks, bowstrings | String (spiders, Act 0), plant cordage (the crafting stump, Act 0), twistytwig (the Undergarden, Act 4) |
| `#c:wax` | Waxes and seals: waxed copper, bronze and iron, candle holders, the keg, cheese coats | Honeycomb (hives, Act 0), tallow (husbandry: pigs, or fat rendered, Act 0), beeswax (the apiary, Act 2), wicked wax (fight the Wicked, Act 1) |
| `#c:feathers` | Fletches, quills, stuffs: arrows, quills and books, brushes, cushions, lures, air reagents | Feather (chickens, Act 0), emu, roadrunner and penguin feathers (Act 0), Ignathos feather (the hunt, Act 3), raven feather (Twilight, Act 4) |
| `#exile_core:luminants` | Lights a lamp | Glowstone dust (the Nether, Act 4), phosphorus dust (the retort, Act 2), glow ink (glow squids, Act 1) |
| `#exile_core:fire_reagents` | Kindles and heats | Blaze powder (Act 4), fire essence (Ars, Act 3) |
| `#exile_core:fire_rods` | A heating element or focus core | Blaze rod (fortresses, Act 4), scorchsteel ingot (the Foundry Keeper, Act 4) |
| `#exile_core:brewing_fungi` | Brews, ferments, cures | Nether wart (fortress gardens, Act 4), ergot (ripe wheat, Act 0) |
| `#exile_core:sweeteners` | Sweetens | Sugar, honey droplet (the apiary, Act 2), brown sugar |
| `#exile_core:writing_surfaces` | Written on | Paper (reeds, bark, silk), parchment (hide and slaked lime, Act 0) |

## Collisions

Each call gives the options and a recommendation. **Every recommendation was applied as the default on 2026-11-30**
(#404; README rules 10 and 11), with the departures noted; Ian can overrule any of them in `DESIGN-CALLS.md`
§ materials, calls 9-18. Trait changes on Tinkers' own materials are overrides in `mods/exile-tinkers/src/main/resources/data/tconstruct/tinkering/materials/`. What is left is #1083 (data)
and #934 (the materials Tinkers still lacks). C12 to C18 came from the content-rules audit of 2026-12-01 (#1386) and were
applied the same day; the four calls it left to Ian are listed after them.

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
  corrodes"; makeup-wide corrosion is its own rule (#982, below C16). Hepatizon keeps Tinkers' Recurrent (a hit taken raises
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
  Enderdodging). Verdigris alloy's verb is Sunfed, stronger in daylight: a quarter more on a sunlit hit, a twentieth off hits taken per sunlit plate (#934).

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
    (`mods/exile-core/.../exile/alchemy_finishes/mercury.json`). Its source landed with #1083: cinnabar from crushed
    redstone ore, roasted in the retort (DESIGN-CALLS materials call 17 is resolved).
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
    is paper (the dielectric); the connectors' bronze is brick (the insulator). The alternator and electric motor wind
    two magnets as their poles (`tfmg:magnet`: iron on a neodymium lodestone at Act 3, cheaper from nickel at Act 7; #1386), with iron stator plates. Energy wire is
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

**C12. Two blue pigments: lapis and cobalt.**
- Options:
  - (a) Lapis keeps ink (rare ink, scribing). Cobalt keeps glaze (ceramics, stained glass) and its light heat-proof
    parts. Epic ink leaves cobalt.
  - (b) The inks stay a metal ladder (silver, lapis, cobalt, certus), and cobalt keeps the ink above rare.
- Recommend (a).
- **Applied (default, 2026-12-01, #1386):** (a). Epic ink is rare ink and a blood vial in the superheated mixer
  (`irons_spellbooks/recipe/mixing/epic_ink.json`). The blue stays the ultramarine in the rare ink beneath it. Its
  Act 5 now comes from the blood school's own reagent (the Ara Vitae fills a vial from a bottle), so the apprentice
  spell book, which needs epic ink at Act 5, keeps its act. Cobalt's glaze has no recipe yet: nothing in the pack
  glazes ceramics or stains glass with a named pigment, so that half of the role is recorded, not used.

**C13. Two electrode metals: graphite and platinum.**
- Options:
  - (a) Graphite is the contact that wears: brushes, pantograph strips, arc electrodes, fuse contacts. Platinum is
    the catalyst: the surface a reaction runs on without being used up, and for the same reason what a body
    tolerates.
  - (b) Merge the electrode role into one of them.
- Recommend (a): one is spent, the other never is.
- **Applied (default, 2026-12-01, #1386):** (a), in both tables. One recipe followed: the plasma arc furnace's arc
  electrodes are graphite (`big_recipes/celestech.json`). The laser receiver's four platinum "electrodes" were
  neither a catalyst nor a wearing contact, only its Act 8 gate; they are osmium contacts now, the third electrode
  role: the contact that never wears (#1507, 2026-12-09, `big_recipes/oritech.json`).

**C14. Two bits: diamond and tungsten.**
- Options:
  - (a) Tungsten owns every bit that bites rock. Diamond keeps precise cuts: gem cutting, silk touch, scrying lenses.
  - (b) Diamond tips the bits before Act 9 and carbide the ones after: the same part by act, which is the collision.
- Recommend (a).
- **Applied (default, 2026-12-01, #1386), in part:** (a) in both tables. The Enderic Laser's quarry addon gave up its
  diamond for a laser mirror: a laser quarry has no bit, and a motor sweeping a mirror is what aims it (Act 7,
  unchanged). **Not moved:** Oritech's Bedrock Extractor (`oritech:deep_drill_block`, Act 8) still ends in a diamond.
  Tungsten is Act 9 (hangar loot), so a carbide bit takes the extractor and its bedrock nodes from Act 8 to Act 9,
  after Ore Excavation's endless veins. That is a pacing call, left to Ian: a tungsten bit at Act 9, or a diamond
  on the one bit that comes before carbide.
- **Ian, 2026-12-13 (#1386, #3485):** tungsten carbide at Act 9, not diamond. The extractor's recipe ends in a
  cemented carbide ingot (`tools/progression/big_recipes/oritech.json`), and the extractor, its bedrock nodes and
  its core-route step ("Ore from the bedrock") are Act 9, Engineering 65, after the route's "Tungsten carbide" step.
  The agents' default (keep the diamond, 2026-12-13) is overruled. No recipe in the pack takes a diamond as a bit now.

**C15. Two battery metals: lead and lithium.** They differed only in capacity.
- Options:
  - (a) Lead is storage that stands still: the lead-acid basic battery, the modular accumulator, the high-voltage
    battery. Lithium is power that is carried or worn: the advanced battery, vehicle packs, the holotablet, robots.
  - (b) One battery metal, and the other loses the role.
- Recommend (a).
- **Applied (default, 2026-12-01, #1386):** (a). Superb Warfare's small battery pack, a vehicle's part, takes four
  lithium ingots at the assembling table (Act 5, where lithium first comes out of brine). Its second recipe packed
  four Act 3 hand batteries into the pack with no cell metal at all, and is removed
  (`recipe_rules/collapse_materials.json`).

**C16. Two metals that keep rust off: tin and bronze.** #982's corrosion trait listed both as resisting.
- Options:
  - (a) Tin is plating: it protects only as a coat on another metal (tinplate, the tin can), so tin in a tool's
    makeup gives nothing by itself. Bronze resists in its own right (Weatherproof, and the wet parts).
  - (b) Both resist as makeup, and the pair differ by a number.
- Recommend (a).
- **Applied (default, 2026-12-01, #1386):** (a), in the table. No recipe changes: nothing is tin-plated yet. #982
  reads tin as a plating: tin as makeup counts for nothing by itself.
- **Corrosion, built (2026-12-13, #982, not compiled):** the kind comes from the metal's makeup, main element first
  (`rules/chemistry/Corrosion`). Iron rusts (iron, cast iron, steel, pig iron): a tool made mostly of rusting metal
  wears twice as fast used in water or rain, unless it was oiled (sneak-use with fat in the off hand; an oiling lasts a
  day). Chromium or nickel in the iron (stainless) resists; copper with tin or zinc (bronze, brass) resists; copper
  alone patinas at no cost. The tool's tooltip says which. Nothing is assigned by hand: a new metal gets its kind from
  its `makeup.json` row. Bronze's Weatherproof stays, as the stronger half (no wear at all in the wet).

**C17. More ingredients picked for their act (the #1386 list).** The same fault as C10, in recipes we wrote later
or kept from the mods' defaults. Each move keeps the recipe's act on another ingredient that belongs there.
- **Moved (2026-12-01):**
  - Locator eyes of the End (chorus, shulker, annihilation): nickel to silver, the optics metal, as #1083 did for
    air and sandstorm. Their End token (chorus fruit, end stone) already put them at the End's act.
  - Mystical Agriculture: the infusion altar and pedestal are gilded (gold), the growth accelerator takes Resonium
    dust, the watering can is bronze, the machine frame iron. The Nether Star, star grit, fine grist and fluix hold
    Act 7.
  - Ars' enchanting apparatus: gold and sourcestone round a manasteel core. Mana's metal sits at the heart of the
    station Botania's chain is assembled on, and holds its Act 4.
  - The apid library: iron for silver. Propolis and wax, both bee products, hold Act 2.
  - Create: the steam engine's gold plate is two lead governor weights (Act 2 holds), the weighted ejector's launch
    plate is brass over its lead counterweights, the stock ticker's gold is brass (the stock link holds Act 4).
  - Goety's foci on the apparatus each take the Ars essence of what they cast, for the diamond: water for blizzard
    and frost nova, water and conjuration for frostborn, abjuration for banish, manipulation for telekinesis (which
    sat an act before its diamond). Neo Vitae's lava crystal takes fire essence and the star fertilizer earth
    essence.
  - Act 0: the workbench is lashed with cordage, the carpenter's table takes two flints (the first edge), the
    mason's table two cobblestones (the first hammers), the saddle a stick for its tree. Copper carries power; it
    is not structure.
  - The magnetic stabilizer's two loose titanium plates are iron: the quantum circuit and its own titanium casing
    hold Act 9.
- **Left, because no ingredient of the right role is live at the recipe's act:**
  - Eyes of moss and magma (scarlet neodymium, Act 3), frost (steel, Act 4), bones (Scorchsteel, Act 4) and soul
    (cobalt, Act 5). Silver and the biome's token would drop each to Act 2 or 4: jungle, snow and magma items are
    Act 0-1 and soul sand is Act 4. They need a token per ring, or a ruling that the ring is the gate.
  - The Flügel Tiara and Goety's flight focus (Prometheum, Act 9). Elementium or gaia with feathers puts free
    flight at Act 8. The Act 9 metal whose role is flight is aluminium. **Moved (2026-12-13):** both take aluminium
    ingots where they took Prometheum (`botania/recipe/flugel_tiara.json`,
    `goety/recipe/apparatus/focus/flying_focus.json`); Act 9 holds, and Prometheum keeps non-locality alone.
  - MineTorio's dimension gate (nickel, Act 7). Closed 2026-12-03: the gate is cut, and the biter dimension is
    reached down the Outlands' burrows (#1952).
  - The apiary (silver, Act 2). Its own Act 2 part is the Shardglass window or the Royal Comb, and neither has an
    item yet (DESIGN-CALLS, nature 3).
  - Satiscraftory's Mk3 lane belt is cut in the same pass (rule 2: a speed tier), so its titanium went with it.
  - Still gated by a material out of role, not on the list: the focus of block shaping, Goety's budding amethyst and
    the beacon (diamond); uncommon ink, the beacon and conduit (silver); the laser receiver (platinum); the Ara
    Vitae and defender capsule (cobalt, arguable as heat-proof and light parts).

**C18. Two crystals that gate implants: overcharged crystal and starlight crystal.** Both rows are new. Each has one
use of its own (the overcharge spent at the atomic forge; stardust), and each is also the stock part of a tier of
implants: 18 tier I recipes take an overcharged crystal, 20 tier II and III recipes a starlight crystal. In those 38
the two differ only by tier, so they fail the swap test there, and the Bedrock Extractor takes an overcharged crystal
as a part beside its duratium (Act 9 since its carbide bit, C14).
- Options:
  - (a) One of them is the implant's charge in every tier. Overcharged crystal fits (it holds charge); tier II and
    III then keep their act on the star parts they already take (technetium rods), and starlight crystal keeps
    stardust alone.
  - (b) Leave both as tier parts and record implants as a ladder.
- Recommend (a). Not applied: implants are also where duratium is the gate, which is one of Ian's calls below.
- **Applied (Ian took the default, 2026-12-13, #1386):** (a). Overcharged crystal is the implants' charge and the
  only crystal an implant takes: 19 tier I recipes hold one, and no tier II or III recipe takes a starlight crystal
  today (0 of 79 in `celestech/recipe/mesa_implantes`; they keep their acts on neutronium, plasma conduit and
  iridium alloy), so no recipe had to move. Starlight crystal keeps stardust alone. The Bedrock Extractor still
  spends one overcharged crystal, in role (the overcharge that drives the string).

**Ian's calls (asked 2026-12-01, #1386).** Four collisions were his to settle. Answered 2026-12-11 for the first two: "Magnets: nickel; charge: certus" (applied: the role rows above; the alternator's and motor's poles are copper field coils, DESIGN-CALLS § #1386 applied).
- **Nickel and neodymium, both magnets.** Nickel is an ingredient of 26 things we ship recipes for: Oritech's
  magnetic coil (and through it every motor), the AE2 charger and inscriber, CelesTech's magnetic rolling mill, nine
  tier I implants, the two extruders, Manifold's four parts, the pulverizer, the magnetic
  stabilizer, the vent cap, the pantograph and tensioner, the freeze base, energite. Neodymium is in seven: the
  alternator and electric motor (their poles), Alex's Caves' magnetic activator, Iron's Artifice's mechanical
  components, the eyes of moss and magma, a stew.
- **Ars' source gem and certus, both hold Resonance.** The source gem (Act 3) is in 31 recipes, all Ars' and its
  add-ons'.
  Certus (Act 7) is in 29, six of them Ars rituals and three more Ars items, with legendary ink, Neo Vitae's four,
  Mystical Agriculture's two and the stardust collisions.
- **Rose gold and silver, both Luck.** Rose gold's Tinkers trait is Luck and it is an ingredient in nothing. The
  Luck modifier's three recipes take silver.
- **Duratium's verb.** "Late machine frames" covers the condenser, atomic forge, accelerator controller and
  unstable container; 21 tier I implants take it as Act 8's gate, and the Bedrock Extractor (Act 9 since its
  carbide bit, C14) is framed in it.
- **Ian's answers, 2026-12-13 (the dashboard's "Your calls"; #1386, #3485).** The Bedrock Extractor's bit is tungsten
  carbide at Act 9 (C14, overruling the default). The other three took the defaults:
  - **Luck:** silver keeps the Luck modifier and rose gold keeps the trait. Nothing moved.
  - **Duratium is late machine frames only.** The 22 tier I implants that took a duratium ingot take a platinum
    ingot (`#c:ingots/platinum`: the inert metal a body tolerates, and Act 8 like the rest of the tier), and the
    Bedrock Extractor's derrick is steel. Duratium is left in the atomic forge, the accelerator's motor and
    controller, the unstable container, the ME condenser and the best uranium pellet.
  - **Implant crystals:** overcharged crystal (C18, applied above).
  - **The five locator eyes** (moss, magma, frost, bones, soul) keep their ring's metal: the ring is the gate, and
    no token item per ring is made.

## Keeping it true

A new material enters the pack with a row in this table. That row names its signature verb, and the swap test is run
against every row. A family that adds or cuts a material updates this file in the same change.

A recipe we write or rewrite takes each material for its ingredient role. To see what every material goes into
today, run `python3 tools/progression/material_uses.py`, or add `--material bronze` for one material's full list.
A material whose list reads like an act's shopping list, and not like a single kind of part, is being used as a gate.
