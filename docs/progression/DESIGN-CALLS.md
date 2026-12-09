# Design calls from the progression ledger

> 2026-11-29: L_Ender's Cataclysm left the pack; calls about it below are void.

Every real choice the 15 family audits made that changes the game (not balance numbers). Each has the options, the
recommendation and the default already applied in the ledger and data pack. Change a default by editing that family's
ledger and generator. Collected from `families/*.md` on 2026-11-29; the family notes stay the source.

Ruled by Ian, 2026-11-29: **fission** is Oritech's uranium reactor. New Age's thorium reactor, fuel and thorium ore are cut (create-power ledger), and its heat pipe stays for the solar heating plate. This overrides the create-power and late-tech defaults below.
Rulings R1-R12 that settled cross-family conflicts are in `WAVE2.md`.

## automata (Modular Golems, Summoning's constructs, #629)

1. **Golem gear is cut (rule 6).** Modular Golems adds golem-only swords, axes, spears, mecha bows, cannons and about
   60 armour pieces, most of them for mods not in the pack. Options: (a) cut them: humanoid golems wield and wear your
   Tinkers gear, metal and dog golems take armour as upgrades (diamond, netherite); (b) keep them, since no player
   can use them. Recommend (a): they only add numbers. Applied: (a), 143 recipes off
   (`tools/progression/generators/automata/gen_modulargolems.py`). **Kept:** the Golem Slicing Axe. Only a metal
   golem holds it, and its verb is salvage: an iron golem, Warden or Wroughtnaut it kills drops a golem part of that
   metal (the only source of sculk parts).
2. **The Golem Workbench is an allowed menu (rule 4),** like Tinkers' stations: it fits a metal into a part. Create's
   sequenced assembly makes the same parts on a belt, the in-world route and the faster machine (rule 1 allows that).
   Option: cut the workbench so parts come only off Create belts. Applied: both kept until a playtest says otherwise.
   **Which bench (#2513, 2026-12-07):** the simple bench (Act 1: a metal golem template with the cut vanilla work
   blocks swapped for crafting stumps, Tinker station and mason table) already crafts parts, assembles golems, sets upgrades and swaps parts, so it is the
   golems' station. The full bench only adds taking a golem apart, and stays at Act 6 as its recipe has it (Golem
   Slicing Axe, echo shards). Option not taken: drop the axe and shards from its recipe to open disassembly at Act 1.
3. **Upgrades: verbs, not numbers.** Speed Upgrade V and Attack Upgrade V are cut for Speed and Quartz (rule 2). The
   Emerald Upgrade is cut with emeralds (rule 8). Mending from XP is cut because XP orbs never spawn; golems mend from
   metal with the Mechanic Repair Arm. Creative items and items made only from mods not in the pack (Cataclysm, L2
   Hostility, L2 Complements, Allthemodium, Legendary Monsters) are hidden. (Ice and Fire joined the pack on 2026-12-06: families/dragons.md.)
4. **Golem material collisions (rule 11), open.** Iron brings no trait; andesite alloy and brass both resist magic and
   carry Create's mechanical modifiers; cardboard (a decoy) and chocolate are joke materials. Applied: unchanged; #629
   settles them along with the pack's own metals (electrum, bellbronze, Scorchsteel, starsteel), one trait each.
5. **Constructs take no Resonance cell.** The worker golems run on a cell (docs/automata.md); constructs cost their
   metal and their repairs instead, so the two kinds stay apart. Option: make every golem, constructs too, need a cell.
   Applied: no cell.

## bosses

1. **Reaches: dimensions or quadrants of the outer ring.** Settled by world generation (22df525): the Reaches are Act 10
   dimensions and the outer ring is the Outlands (Acts 7-9). Applied here: the Harbinger's factory is the Outlands' boss
   content; the four Reach gates may sit in its quadrants.
2. **Mowzie's boss gear: cut or keep as boss charms.** The ice crystal, Sol Visage, Earthrend Gauntlet and staves are each a
   unique verb. Options: (a) cut, carry each idea on as a Tinkers modifier (rule 6); (b) keep them as non-Tinkers boss
   trophies. Recommend (a). Default applied: cut, and the gear family is asked for the modifiers.
3. **Cataclysm accessories** (Belt of Beginner, Sticky Gloves, Blazing Grips, Berserker Soul Amulet, Ring of Grudged, Chain
   of Soul Binding, Vitality Ankh, Necklace of the Desert, Unbreakable Skull, Sandstorm in a Bottle, the Elokosa paws).
   They overlap the "our own accessories" plan. Options: (a) keep them as found accessories of their act in Curios slots;
   (b) cut them for ours. Recommend (a) until ours exist. Default applied: kept.
4. **Black steel and ancient metal.** Options: (a) merge into steel and bronze; (b) keep each as its own Tinkers material.
   Recommend (a): neither brings a verb. Default applied: merged (needs the materials family's tags).
5. **Terralith structures off.** #40 already says so; recorded here because it also drops Terralith's spires and glacial
   huts, which fit the look. Default applied: off; world generation may want a few back as our own ruins.
6. **Boss plans' open questions** (#566, `docs/bosses/`). Defaults applied, Ian to confirm: first-kill core and
   drops are one per player present; the Ooze Regent (1b), the Thrummother (2) and the Gleam Consort (9) are optional
   side rungs with a core and a gate; rung 5 and up have three phases (#181); the built slag wave is cut. Each plan's
   own questions take its recommended option, listed at the top of its Open questions; where it had none: the Foundry
   Keeper's Great Casting copies the current target, the Gale Orrery adds no material, the Drill Abbot's Recurrence
   stamps a one-floor Delving House, the Key of Motion is one per player, and the Crucible Wyrm's body crumbles.
7. **`mobGriefing` stays on (vanilla's default)** (#642). It governs Legendary Monsters' bosses breaking blocks, and
   also creepers, endermen and the invasions' door breaking (`InvasionSpawner`, which obeys it). Options: (a) on, and
   cut griefing per mod by its own config where it breaks a design (Iron's `spellGriefing`, Ars' Chimera dive, both
   already off); (b) off for the world, which also stops invasions breaking in and endermen moving blocks. Recommend
   (a): invasions need it, and a boss that tears its arena is a set piece the player can see. Default applied: on.
8. **Party-size health for bosses without their own** (#642). Exile Core's `combat/PartyScaling` scales everything
   in `#exile_core:party_scaled` (`#c:bosses` plus Legendary Monsters' bosses and minibosses) by
   1 + 0.75 x (players - 1), the brief's curve, counted within 48 blocks on each player hit and never lowered.
   A boss with its own scaling (AttackDirector, #892) is listed in `#exile_core:scales_itself`, which wins over the
   tag; the four built Frontier bosses are, and count their group every second instead of on each hit.
9. **Refights pay no second core** (#114, hook 6). A boss's core is paid once per player: each player present at a kill
   who has not had that boss's core gets one, as call 6's first-kill rule. A refight (Iron's phylactery, our
   Recurrence, a re-summon) pays only the repeat table (its material, coins, gems), so four players each get a core and
   none farms a second. Options were: (a) once per player; (b) every kill, as today. Default applied: (a). Built as
   Exile Core's boss shares (#889): a kill with no player present pays no core at all, and machine fake players
   are never present.
10. **Aether gems by purity, the Keepers' shared eject** (#739). Apotheosis 8 grades gems by purity, so the plans'
   "epic" is `normal` and "mythic" is `flawless`. The Slider and the Queen pay a normal gem per player, the Sun
   Spirit a flawless one, through boss shares. Integrated Aether's Keepers of Winds, Tides and Suns share one eject
   table, so all three pay a normal gem (and 3-5 gold coins) per player; the Meridian Keeper's own table pays a
   flawless one. Options were: (a) the shared table at the Act 6 grade, Suns' mythic gem with its own entity (#734);
   (b) flawless for all three. Default applied: (a), no gem above its act.
11. **The four Dissonant-only modifiers keep one verb each** (#888). The Keeper's plan gave it Thermal Shock (a hit
   on a burning enemy puts the fire out for bonus damage), the same verb as the Regent's Smother. The Regent keeps
   Smother: it is the fire boss. The Keeper's becomes **Brittle Cast**, from its own quench: a hit on a wet enemy (in
   water or rain, or doused in the last 3 seconds) leaves it brittle for 60 ticks, and the next hit on it deals +4
   and ends the mark. So the four are Afterring (the Ring: the same target rings again), Brittle Cast (the Keeper:
   water sets up the next hit), Smother (the Regent: fire becomes damage) and Updraft (the Orrery: a crouch-jump
   launch). Options were: (a) Brittle Cast; (b) drop the Keeper's modifier. Default applied: (a).
12. **The Foundry Keeper apart from the Slag Regent** (#2045; Ian, 2026-12-03: "The Foundry Keeper needs to be a
   bit more distinct from the Slag Regent"; docs/bosses/06 § Not the Regent). The Regent is the fire, a furnace that
   walks; the Keeper is the hand, the caster that worked the furnaces, made of the iron it pours. The Regent keeps
   everything furnace: the shell, flues, door, slag, breath, the molten channel and the trail. Calls made with
   defaults:
   - **Look:** a tall, upright, lean figure (4.1 x 2.1 blocks) in grey sand-cast iron with copper fittings, carrying an
     open fireclay crucible in a copper cradle, a smooth cast mask with a parting line and a snapped sprue. No chimney,
     door, grate, plates or cobalt bands. Options were: (a) this; (b) keep the furnace body and only recolour it.
   - **Its heat shows on its whole iron skin**, grey to white, and the five belt lamps go: the body is the meter, where
     the Regent's crown of lit flues is its own. The mask stays dark, so at white heat it has a dark face with burning
     eyes. Options were: (a) skin only; (b) skin and lamps.
   - **Melee is the Tong Clap** (an arc 2 to 3.5 blocks out; hug it or back off), not a slam ahead (the Maul Slam's
     sidestep). **The Blowout jets along six lines** you stand between, not a disc you run out of (the Backdraft's).
   - **Cut:** the Great Casting's molten moat (the Tapping owns the channel) and the Dissonant Leaking Trail (the
     Slag Trail). Kept: the quench verb, sluices, pours and ridges, grab, cast copies, the Great Casting.
   - **Two new moves** (Ian, 2026-12-03: "The Foundry Keeper should have sort of a helicopter firework attack too, and
     one arm should be able to turn into a flamethrower"). The flamethrower is the **Mould Torch**, the foundry's tool
     for drying moulds: its right jaws peel open and a nozzle slides out of the forearm, and it plays one aimed jet
     that turns after the target slower than a walk, so you circle it. That keeps it a hand's tool, apart from the
     Regent's fire, which comes off its whole body. The fireworks are **Whirligigs** (phase two on): cast rotors
     flung from the crucible that chase each player and burst on a fuse, a ring on the floor under each. Both feed
     on the crucible (heat +15 and +10), so neither runs while it is cold. Options were: (a) a torch that turns after
     you; (b) a fixed sweep across its front (too close to the clap's arc). Default applied: (a). Rotors are drawn in
     server particles, no entity or model, and cannot be shot down; a counter is Ian's call ([#2054](https://github.com/cybersicilian/exilecraft/issues/2054)).


## by hand, Act 0 (#168)

1. **Obsidian is no knapping stone.** Options: (a) an obsidian shard item to knap; (b) cut obsidian from knapping.
   Its heads used flint's material, so it brought no verb of its own (rule 11), and laying it as a stone stopped the
   block placing. Applied: (b); flint is the one sharp stone. Chert, when Frontier supplies the item, knaps as flint too.
2. **No grid binding.** The spec allowed binding a head to a handle on the crafting grid. Hand assembly on the bench
   (Ian, 29 Nov: "you have to put it all together") is the one way to put a tool together (rule 1). Applied: none.
3. **No native copper or malachite nuggets.** First copper is raw copper (ec33d2bb). Applied: none.

## computers

1. **Tool turtles take Tinkers tools.** CC makes its tool upgrades from vanilla diamond tools, which are cut (rule 6).
   **Decided (Ian, 29 Nov 2026): "work turtles; but genericized to tinkers tools".** Five pack upgrades (mining,
   felling, digging, farming, fighting) each take any Tinkers tool of that kind and keep the whole tool; a turtle hits
   with the tool's attack damage (TurtleToolDamageMixin). The crafting turtle stays cut with the crafting table
   (#170). #534
2. **The CC terminal is an allowed menu** (#38), like AE2's terminals; monitors are the in-world surface. Default applied.
3. **Tool turtles beside Create's machines (rule 1).** Create's drills, saws, harvesters and deployers already mine, fell,
   farm and fight. A turtle is kept because it brings a verb they lack, selective programmed work: it digs only the
   ore a program looks for, follows a vein, or harvests only ripe crops. Option: cut the mining and felling jobs and
   keep turtles for farming and fighting only. Default: keep all five. #534
4. **The fighting turtle and rule 5.** Any tool turtle attacks, so a turtle at Act 4 can kill mobs in a dark room.
   Rule 5 cuts what makes mobs (spawner cages, mob jars, cocoons), and a turtle makes none; Create's deployer already
   kills with a held weapon. Option: hold turtle attacks on mobs until Act 7, which needs a small Core mixin.
   Default: keep. #534
5. **CC's HTTP API.** Programs can fetch from the web (`wget`, `pastebin`). CC blocks private and local addresses by
   default. Options: keep it on (share programs between friends); or switch it off in `computercraft-server.toml`
   for a closed server. Default: on, with CC's default rules (no pack config). #534
6. **Turtle fuel stays on.** Turtles burn fuel to move, and CC reads an item's furnace burn time, the same base as the
   pack's fuel table (`exile/fuel/fuel.json`). Turning `need_fuel` off would be free power (rule 5). Default applied.
7. **Small overlaps kept.** These overlap with vanilla or Create, but each one is driven by a program, which theirs
   are not. Default: keep, because removing them would need code.
   - The disk drive also plays music discs, as a jukebox does.
   - The printed book is a second kind of written book.
   - The redstone relay carries redstone along a network, as Create's redstone link does without a program.

## create-core

1. **Heated without a blaze.** Options: (a) a crafted coal-fired burner (empty burner + coal block); (b) a Core
   mixin that makes the lit (fire-only) burner count as Heated, fuelled. Recommend (a): data only, burns coal, and
   Superheated still needs a blaze cake from the Nether. Applied: (a).
2. **Experience nuggets.** Options: strip them; or turn them into a Resonance nugget. Recommend strip (Resonance is
   made by Arcana machines, not by crushing). Applied: stripped.
3. **Robo bees (Mobile Packages).** Options: cut with Oritech's drones; keep as local delivery. Recommend keep, capped
   to 256 blocks, at Act 4: physical, and trains stay the long-haul. Applied: keep, capped.
4. **Petrol's pneumatic tubes.** Options: cut (one item transport); keep as a Create-family carrier. Recommend cut.
   Applied: cut by config.
5. **The four striated stones.** Options: world generation places them as decor layers in the Act 1 ring (their
   crushing gives zinc, iron, gold and copper, so either keep that as an ore source in the ore table or strip it);
   or leave them unobtainable with their decor sets. Recommend placing them with metal crushing kept, owned by the
   ore table. Applied: left as is (rows at Act 1, no source).
6. **Create's table-cloth shops.** Options: keep (stock ticker shops, Act 4) beside Commons' shop counters; switch
   the shop use off; have Commons read them as counters. Recommend Commons reads them. Applied: kept.
7. **Gold gates the precision mechanism.** Arms, steam engines and speed controllers land at Act 2, not 1.
   Recommend keep (a new verb at the gold act). Applied: kept.
8. **Power Loader is cut, not budgeted (#72, 2026-11-29).** Ian: keep it only if needed. Options: the brass loader
   draws from a town or Outpost Deed chunk budget (a Commons hook into Power Loader); trains only; cut both. Applied:
   cut both. Create trains already run through unloaded chunks on the rail graph and their stations sit in kept towns
   or under deeds, and a loader on a contraption that never moves is a stationary loader. The jar can be dropped at
   the next manifest pass.

## create-power

1. **Drop three jars.** Power Grid, Better Motors and Create: Stats & Power have nothing left in play. Options: drop
   them from the roster, or keep them loaded with everything cut. Recommend dropping. Default applied: everything
   cut by data, jars still ship. (Advanced Electricity also can't be fetched by packwiz, #108; if it is dropped, CA
   still works alone, without fuses, pylons and lamps.)
2. **Wires after Act 7.** Options: CA overhead wire and the Oritech fork's cables are two carriers on one FE network
   (wire spans between buildings, cables inside them); or CA connectors stop being craftable once Oritech arrives.
   Recommend the first. Default applied: both stay, one network. Since #407 the cables inside buildings are the energy wires (Ender IO
   conduits, Act 3, `docs/wiring-conduits.md`), not Oritech's energy pipe, which is cut: CA overhead wire between
   buildings, energy wires inside them, one FE network.
3. **One combustion engine.** Options: Diesel Generators' engines (small, then modular) or TFMG's engine line. Recommend
   Diesel's (scales by building it longer, Create-native, burns any fuel by tag). Default applied: Diesel's kept at Act
   7; TFMG's cut by materials.
4. **Fission.** Options: New Age's thorium reactor (heat into Create boilers, stays on the rotation path), Oritech's
   uranium reactor (FE direct), or both as two fuels. Recommend New Age's at Act 8 and Oritech's cut or moved later.
   Default applied: New Age's kept at Act 8.
5. **Solar.** Options: New Age's solar heating plate (sunlight heats a boiler) or an FE panel (Advanced Electricity,
   Power Grid, Stats). Recommend the plate: it keeps sunlight lossy through the alternator. Default applied: the plate,
   at Act 7 with free power.

6. **One liquid-fuel generator at Act 7.** Options: Diesel's engine (rotation, works on contraptions, feeds the CA
   alternator) or Oritech's fuel generator (FE direct, burns oil, diesel, heavy oil, naphtha). Recommend Diesel's: it
   keeps fuel on the rotation path, so the alternator's loss applies. Default applied here: Diesel's kept; Oritech's
   generator left to late-tech (request 2).
7. **Oil refining (R1).** Oritech's refinery turns crude into heavy oil and heavy oil into diesel, so it is the one
   refinery; Diesel's distillation stays cut and gasoline is cut (Oritech makes none). Asphalt is Diesel's, bound with
   Oritech heavy oil.
8. **JEI beside EMI for Create Horse Power (#338, 2026-11-29; EMI is out since 2 Dec, #1758).** Modrinth lists JEI as a required dependency of Create
   Horse Power; its `neoforge.mods.toml` requires only Create and it has no JEI plugin. JEI is in the pack anyway
   (`pack/ROSTER.md`, Core): EMI hides JEI's screens and reads its plugins, so ~30 JEI-only mods show in EMI. One mod
   per job holds: EMI is the one recipe viewer the player sees, and JEI is a plugin source, not a second viewer.
   Applied: no new mod, nothing to settle with Ian. The Horse Crank keeps its own verb among rotation sources: power
   with no water, wind or fuel, from a fed draft animal on a laid path (Act 1).

## decor

1. **One way to copy a block's look.** FramedBlocks, Copycats+ and Create's own copycat step and panel all do it
   (Create: Framed does not: it is coloured framed glass and cardboard). Options: (a) FramedBlocks for every
   decorative shape, made at the carpentry bench from planks (the design's "carpentry bench: frames"), and Copycats+
   kept only for what FramedBlocks can't do: copycat cogwheels, shaft and fluid pipes that still work as Create parts,
   and the walk-through ghost block; (b) Copycats+ only (Create's zinc look, Act 1), FramedBlocks cut, losing its
   slopes, corners and prisms; (c) Copycats+ first, FramedBlocks only for missing shapes (two items for one job in
   many shapes). Recommend and applied: (a).
2. **Dreams & Desires' superheated "seething" fan.** It turns crushed ore into 1.25 to 1.75 ingots: a second ore chain.
   Options: cut it (applied: one chain, Create's crush-wash-smelt then Oritech's later steps), or make it the Act 4
   Blazing tier of that one chain with the same yields as washing. Recommend cut.
3. **Interiors chairs beside Handcrafted chairs.** Kept because they are Create seats that ride contraptions and
   trains. Option: hide them and leave Create's plain seats for contraptions. Applied: keep.
4. **Macaw's Paths and Pavings beside Stoneworks' pavers (#594). Ruled by Ian, 2026-11-29: Stoneworks' pavers.**
   A Macaw's paving (block, slab and stairs, every pattern) of a stone Stoneworks paves (andesite, blackstone,
   deepslate, diorite, granite, sandstone, red sandstone, stone) is hidden for that stone's paver, slab or stairs
   (`PAVING` in `gen_macaws.py`). Applied by default: pavings of stones Stoneworks lacks (brick, mud brick, cobbled
   deepslate, mossy stone, cobblestone, mossy cobblestone, dark prismarine) and every path form stay, still looks of
   the flagstone at the Chipped mason table, since nothing else does their job.
5. **Macaw's metal candle holders and chandeliers beside Supplementaries' candle holders and rope chandeliers (#594).
   Ruled by Ian, 2026-11-29: Macaw's.** Supplementaries' candle holders (every colour, soul, ender, cupric, spectacle)
   are hidden for Macaw's iron candle holder, and its rope chandeliers for Macaw's iron chandelier; their recipes are
   off and their furniture rows gone. Read as the whole line: Ian named the candle holders, and the line paired the
   chandeliers with them.
6. **Macaw's one-way glass beside FramedBlocks' one-way window, and Macaw's street lamps and ceiling lights beside the
   Light Bulb addon's (#594). Ruled by Ian, 2026-11-29: Macaw's for both.** FramedBlocks' framed one-way window is
   hidden for Macaw's one-way glass. The addon's street lamp and ceiling light panel are hidden for Macaw's classic
   street lamp and ceiling lights; the rows that pointed at them (Create New Age's lamp post and street light, Create
   Stats' lights, Oritech's industrial and hanging lights) now point at Macaw's. The addon's industrial lamp stays the
   pack's powered lamp.
7. **Macaw's Holidays: seasonal or gated (#570).** Applied: gated like the rest, at the station of its material, by its
   inputs' act (most of it Act 0); nothing is limited to a season.
8. **Chiseled and Chipped decoration counts, with a cap (#921).** Furniture category `decoration` adds linearly up to
   4 points per room: a Chipped variant 0.25, a chiseled block 0.5 (they read as wall, so chiseled walls still close
   the room). Detail work helps a room but can't stand in for furniture. Default; the cap and values are tunable.

## fauna

Spawn and Species (wave 3, `families/fauna.md`). Defaults are applied; each can be reversed in `fauna_wave3.py`.

1. **Limpet ore shells.** Species' limpets grow coal, lapis, emerald and diamond shells: a renewable ore source from
   Act 1. Options: off for good; off until an Act 7 hook brings them back; keep. Ruled (#644): off for good, coal,
   amethyst and Alex's Caves uranium too. Ores are finite before Act 7, and from Act 7 the renewable ore is Mystical
   Agriculture's crops (one mod per job).
2. **Volcano minerals.** Unstable heliostone dropped raw ores and diamonds every eruption. Options: drop itself only;
   keep a small mineral drop. Default: itself only.
3. **Worn items kept as verbs.** The dodo translator (talk to dodos) and the wicked mask (a disguise) are worn but give
   no armour, so they stay. Options: keep; cut under the gear rule. Default: keep.
4. **Spectralibur.** Cut as a sword, but the Spectralibur Chamber hands it over in code and the spectres come from it.
   Options: a Core hook that swaps the reward; leave the chamber's reward as a cut item. Default: the chamber keeps
   handing it over (rule 9) until gear's summoning modifier exists (#623); the Core hook that swaps the reward lands
   with it.
5. **Spawn's fish meat beside Tide's fishing.** Bluefish, herring and tuna meat, rolls and cans join the food tables.
   Options: keep both; fold Spawn's fish into Tide's catches. Default: keep both.
6. **Two octopuses.** Alex's mimic octopus and Spawn's octopus are different animals with different verbs. Default:
   keep both.
7. **Second recipe routes.** Bone meal, slime, rotten flesh, TNT, arrows, chain, leather and wool from Spawn and
   Species items are off (one route per output). Options: keep any as flavour. Default: off.
8. **Quackling trades.** Duckling's quackling, a fisherman duck in swamps, trades in emeralds, which the pack cuts. Options: a general Core hook that turns any mod merchant's emerald trades into coins; cut the quackling. Default: keep it, with the hook pending (#640).

1. **Quackling trades.** Duckling's quackling, a fisherman duck in swamps, trades in emeralds, which the pack cuts. Options: a general Core hook that turns any mod merchant's emerald trades into coins; cut the quackling. Default: keep it, with the hook pending (#640).
2. **Locators (#426).** Alex's echolocator and endolocator and Ender Zoology's strange fish finder overlap the
   Exploration skill's job of finding places. Options: keep; cut (Exploration finds places); keep as Exploration's
   Act 4+ tools. Default applied: kept, each a different target (caves, End cities, fish).
3. **Which duplicate keeps its spawn (#426).** Ten animals in two mods keep one spawn (`fauna_table.py` DEDUPE:
   Alex's blobfish, catfish, elephant, komodo dragon and rhino over Naturalist's, Naturalist's tiger over Alex's).
   Default applied: the richer mob stays; swapping one is a one-line change.
4. **Wave-1 gear drops (#339).** Each of Naturalist's gear drops gets one verb in Tinkers' existing systems, no new
   material: antler = bone material (handles), tooth = Sharpness input, scorpion gland = venom (venombone's
   poison), fur = Tailoring hide, tortoise scute = vanilla's Turtle Shell input. Options for later: a Tinkers
   antler material of its own; a serrated modifier for teeth. Default applied: the reuse above.
5. **Fauna second wave (#339).** Options: Environmental (yak, reindeer; doubles deer and duck), none. Default applied:
   none now; Meadow (#582) and Spawn (fauna wave 3, #644) fill the open niches. Revisit only for a niche that is empty.

## fishing

1. **Tide's off-style names (#351).** Options: rename every Tide fish to a pack name; rename only names that clash;
   keep all. Default applied: rename only clashes. The planet names (Neptune Koi, Pluto Snail, Saturn Cuttlefish,
   Urania's Pisces, Marstilus) become Moonless Koi, Crescent Snail, Halo Cuttlefish, Heavenfish and Rustilus; Red 40
   (a real food dye) becomes Void Skitter; Angler Fish becomes Cave Anglerfish, apart from Aquamirae's Anglerfish mob.
   Sun Emblem, Flying Dutchman's Sock and the rest keep Tide's names. Change a name in Tide's `TideLanguageProvider`
   and the generated `en_us.json` (FORK.md change 6). New Frontier species: none; any later one takes #250's art rule.

## food

1. **Knives become Tinkers daggers.** Options: keep FD knives as kitchen tools (not weapons); cut to the dagger. Recommend
   cut (rule 6; a dagger is the knife). Default applied: cut, dagger tagged as a knife. Needs the gear family's tag.
2. **Dough is Create's.** Options: keep FD hand dough (wheat + water, Act 0); merge into Create dough (flour, millstone).
   Recommend merge (one dough; the millstone is cheap and hand-cranked). Default: merged; Act 0 bread is vanilla's.
   R11 keeps both bread routes (Create dough and three wheat) for now as a call for Ian.
3. **Zultanite generator.** Options: keep extruding as a decor generator; replace with finite compacting. Recommend keep
   (it is Create's cobblestone generator for a dye palette) and strip every resource it could become. Default: kept.
4. **Garnished's Create cider and hot chocolate as automation of FD drinks.** Options: two recipes per drink (kitchen
   pot and Create mixer) or one. Recommend both (the mixer is the Act 3 rung of the same drink, like a press for a
   crafting recipe). Default: both, bottling into the FD item.
5. **Cafe effects.** Options: config minimum now and strip later; keep caffeine as a stamina verb. Default: duration 1
   and the strip hook; caffeine-as-stamina left for Core.

## guns

1. **Wear and misfire numbers (#491).** Options for how long a gun lasts: a fixed count, or its barrel's Tinkers head
   durability. Applied: the barrel's durability in shots (at least 50), so a better barrel metal also lasts longer; an
   ingot of that metal mends a quarter at the vise. Misfire: only a Rough lock, 15% of pulls; a worn-through gun always
   jams. Change in `libs/exile-rules/.../gunsmithing/GunWear.java`.

## gear

1. **Slime-island materials.** HANDOFF (28 Nov) says "Tinkers slime metals cut"; the newer Materials tab says the islands
   and their materials stay. Options: keep, or cut slimesteel, queen's slime and cinderslime. Recommend keep (the slime
   bosses tie into them). Applied: kept.
2. **Twilight metals.** The tab cuts every unlisted material, but the roster says Twilight's metals become Tinkers
   materials. Recommend keep the four. Applied: ironwood, steeleaf, knightmetal, fiery kept at Act 5.
3. **Feather.** Not on the tab, but arrows need fletching. Recommend keep (or list leather fletching). Applied: kept.
4. **Area tools beside Ultimine.** Options: cut the vein hammer only, or also the sledge and excavator (3x3).
   Recommend cut only the vein hammer: veining is Ultimine's, and 3x3 is a tool trait. Applied: vein hammer cut.
5. **Smeltery alloying at Act 1.** The tab opens the alloy tank at Act 4, but Create's mixer makes brass at Act 1.
   Options: lock alloying (hook 4), or let the smeltery alloy the same recipes from Act 1 as a second machine.
   Recommend lock. **Decided (Ian, 30 Nov 2026, #930):** no unlock flag. "It shouldn't be a hard unlock, but just
   require the crucible. Skills and bosses are the only hard lock for content." The Keeper's Crucible (the Foundry
   Keeper's drop) is now a block. A smeltery alloys only while one sits in its shell (wall, floor or a block
   touching the structure); the alloyer only with one on a side (`exile_tinkers/alloy/AlloyCrucible`,
   `AlloyingModuleMixin`, `AlloyCrucibleGameTest`). Melting and casting need no crucible. The crucible comes back
   from a crafting grid like a bucket (`KeepersCrucibleItem`), so kindling it for the Slag Regent or fitting it to an
   iron backpack never costs the player alloying; that makes the Regent's summon cost magma cream only. Create's mixer keeps its own
   brass and bronze; whether other alloy routes need the crucible too is open in the report to Ian.
6. **ParCool's own tree until the Agility hook.** Options: keep it (a second progression for a while), or unlock all
   moves now. Recommend keep. Applied: kept.
7. **Lure modifier input (wave 2).** Cheese is cut. Options: spider eyes, a raw fish, or cut Lure. Applied: 3 spider eyes.
8. **Ender-geode knightmetal (wave 2).** Options: cut the cluster, or keep it as late knightmetal. Applied: kept at Act 8.
9. **Trims.** Tool Trims only trims vanilla tools (cut by the gear rule). **Decided (Ian, 29 Nov 2026):** leave it out
   and give Tinkers tools trims the way Tinkers armor takes them: a vanilla trim template and a trim material at the
   Tinker Station (#628). Armor trims already work on traveler's, plate and slime armor (`TrimGameTest`); the smithing
   table does not take Tinkers armor.
10. **Prefabs and legendaries: non-Tinkers gear may stay (Ian, 30 Nov 2026).** In his words: "I am fine with some
    gear not coming from tinkers - armor, tools, weapons, etc., but we'll call them prefabs or legendaries and have
    unique properties", "I'm good with gun mods as long as it fits into the rest of the systems", and "both prefabs and
    legendaries can be modified as well at tinkers, I just would like to be able to have immersive armors natively fit
    in, for example and expand out content that way". Rule 6 now reads "Tinkers, or a prefab or legendary".
    - **A prefab is a Tinkers item of one fixed design** (`exile_tinkers/prefab/`, built in #1007). It is a Tinkers
      armor piece or tool defined in data like Tinkers' own plate armor or war pick. So it has materials (the plating's
      trait, repair with that material, conduction, trims), the quality grade (`ForgedTools`, the parts' grades with
      the fit), modifier slots at the Tinker Station and the Apotheosis bridge, all without new code. What makes it a
      prefab: its set's gimmick is a trait it is born with, it has fewer slots than a free build, and it may wear
      another mod's model (a look, `look/Looks`).
    - **Built at the bench.** A prefab plan (`data/<ns>/exile_tinkers/prefab_plans/`) names the Tinkers parts that
      give its materials and the fittings that carry its act. It is put together on the assembly bench like any tool.
    - **A legendary** is a prefab that comes from a boss or structure with rolled materials (Tinkers'
      `default_materials`, as on the war pick). It needs no new code; a legendary needs only a loot entry.
    - **One verb of its own.** A set stays only for what no free build can do (rules 2 and 11).
    - **Guns are the exception.** Their own mods' firing code needs their own items, so a gun cannot be a Tinkers item.
      Guns carry `gun_build` (part materials and grades, fit, grade, wear and vise repair by the barrel's metal) and are
      modified at the gunsmith's vise, not the Tinker Station.
    Immersive Armors comes into the pack this way. Its ten sets become prefab sets drawn with its models. Its own
    pieces are hidden, and their recipes are removed (`recipe_rules/immersive_armors.json`). Divine (born with Aegis;
    plating, maille, a totem and two gold ingots, Act 2) is the first set. Earlier cuts made only because they weren't
    Tinkers (Mowzie's boss gear, Alex's Caves weapons and armor, golem weapons, Iron's Arms hats, the durian
    helmet) can be reopened as prefabs or legendaries. The remaining sets and those candidates are in #1007.
    **The nine other sets (Ian, 30 Nov 2026, question cards; every recommendation taken).** Each set is a prefab
    born with one verb:
    - **Wither:** Withering (the existing modifier). **Warrior:** more damage the more you're hurt (Raging, on
      armor). These were the defaults, since both modifiers already exist.
    - **Heavy: Immovable.** No knockback; it can't be shoved or pulled; you walk slower.
    - **Prismarine: Tideborn.** Faster swimming and longer breath, built with prismarine shards. Not its spikes, which
      Tinkers' thorns already does.
    - **Robe: Spellward.** Less magic damage, and attackers catch fire. The caster's armor, in dyeable cloth.
    - **Slime: merged.** It is a look for Tinkers' slime armor, not a second slime set.
    - **Wooden: Act 0 armor.** The first armor, before the smeltery, from wood plating and cordage. It catches arrows.
    - **Bone: Skeleton guise.** With the full set worn, skeletons and strays don't aim at you until you hit one.
    - **Steampunk: all four gadgets, one per piece, on steam.** A radar helmet, a clock chestplate, double-jump
      leggings and steam-jet boots that stop fall damage.
    - **Loot: legendaries.** The chests and mobs that carried Immersive Armors' pieces carry prefab pieces with
      rolled materials and grade. Until that lands, its loot and mob armor are off (`pack/config/immersive_armors.json`)
      so no hidden piece drops.
    **Fur (Ian, 1 Dec 2026, #1363): "fur armour returns as a prefab Tinkers piece with a cold-weather trait."**
    Meadow's cut fur set comes back as the fur prefab (`exile_tinkers:fur_*`): plating, maille and two furs
    (`#exile_tinkers:furs`: Naturalist fur, polar bear hide) on the assembly bench, Act 1, Tailoring. It is born with
    **Fur-lined**, whose one verb is keeping you warm in the cold: the wearer can't freeze (`LivingEntity.canFreeze`,
    as vanilla's leather), so powder snow never freezes them and Exile Core's whiteouts count them kept warm and build
    no frost. One piece is enough. It draws as Tinkers' plate armor; Meadow's fur model is not carried over.
11. **Ultimine reach from Mining (#932).** FTB Ultimine's own limit stays 3 blocks; the Mining skill adds to it
    through Ultimine's `max_blocks_modifier` attribute: 8 blocks at level 30, 16 at 45, 24 at 60, 32 at 70, 48 at 85,
    64 at 99 (`libs/exile-rules/.../skills/UltimineRange.java`). A sensible default; the steps are the numbers to tune.
12. **Withering (#928).** Tinkers modifier from a wither skeleton skull at the tinker station: hits wither the target,
    armor with it keeps wither off the wearer. Default: keep, the skull's one verb.
13. **The Act 8 mining tier (#929, #860; Ian, 30 Nov 2026).** Enderite is the tier-8 head
    (`exile_tinkers:tier_8_heads`). Blocks in `exile_tinkers:needs_tier_8_tool` drop and mine at speed only for a tool
    with an Enderite head (`compat/TierEight`, a harvest check; `TierEightGameTest`). Defaults applied for the tag:
    platinum, ilmenite, spodumene and Alex's Caves radrock uranium (Ian's list), plus titanium and the deepslate
    uranium and uranium crystal, which sit at the same act. Every entry is optional, so a missing mod is skipped.

## gemcutting and jewelry (Ian, 2026-11-29: "tinkers inspired and diegetic")

The agents' defaults under Ian's direction. Each is applied in `docs/gemcutting-and-jewelry.md`, and code follows in
#683-#685.

1. **Gems drop rough.** Options: (a) the same Apotheosis item, uncut until a component marks it cut; (b) a new rough
   item for every gem kind; (c) no rough stones, with cutting only upgrading rarity. Recommend (a): it adds no items,
   and the perk tree already cuts raw gems. Default applied: (a).
2. **The pattern comes from the rarity, not from a choice.** The stone shows what it can become (cabochon up to
   brilliant), so no menu or cycling is needed. The Lapidary 30 perk (Facet Choice) is the only choice. Default
   applied.
3. **A poor cut costs a rarity, not a number.** Grinding past the line drops one rarity, and grinding through the
   middle gives dust. The cut grade feeds the jewel's grade under the existing `ToolGrade` rule. Default applied.
4. **Jewels are Tinkers builds**: band, setting and chain are parts on the existing stat types, made at the anvil or in
   a clay mould and seated on the assembly bench. The settings are the sockets. Default applied.
5. **Only silver and electrum bands have a verb** (warding; Resonance for spell gems), taken from material roles. Other
   metals give plain bands until #404 gives them a worn verb. Default applied.
6. **Socketing moves to the vise.** Prying is free, but below Gemcutting 20 it cracks the gem. The Sigil of Withdrawal
   is the paid way to lift gems whole. The Vials of Extraction and Expulsion are cut (one job each). The smithing table
   refuses gems. Default applied.
   Built in #685 (`bridge/GemSetting`). Defaults it adds: a cracked gem leaves one gem dust; the Sigil of Socketing
   stops at two sockets, Apotheosis's own cap for it; Arcana stands in for Gemcutting until #548 adds the skill;
   Socketwright waits for #548's perks. Apotheosis 8.9 (1.21.1) has no vials at all, so their cut is ledger-only, and
   the Sigil of Unnaming does the unnaming.
7. **The Salvaging Table stays** for now. Breaking affixed gear into rarity materials is a different job; whether the
   grindstone takes it over is a separate call.

9. **Act 5-8 verbs after Cataclysm left (#541).** Ian approved Hushed, Displace and the amethyst broadhead (#540). Two
   source calls were left open. Withering: the Wither's drop is the Nether Star, which R3 keeps for the AE2 controller,
   so Withering takes a wither skeleton skull at the worktable (the row the gear ledger already had). Cursed: options
   (a) move it to the Dead King's necrotic bone, (b) cut it. Recommend (b): the necrotic bone already carries the
   necrotic modifier, and two verbs on one material break rule 11. Applied: Cursed and Ignitium cut; Enderite becomes an
   outer-End ore through the ore table (gear hook 2, `mechanic:exile_tinkers:displace`).

9. **One handle part: heavy single-grip tools (#209).** Tinkers' tough handle is merged into the tool handle (Ian,
   29 Nov). Options for the tools that had one tough handle (broad axe, sledge hammer, vein hammer, warhammer, spear):
   (a) stay at 1 tool handle; (b) take 2, as "a heavier grip is 2 handles" suggests (new slot, split part scales,
   station layout). Recommend (a): one handle part is the rule, and weight already shows in the head and plate.
   Applied: 1 handle (`tools/gen_one_handle.py`; `OneHandleGameTest` checks the slots). The cleaver, excavator and
   scythe keep 2. The EMI look (no tough handle or casts listed) is deferred to #632.

## late-tech

1. **Which mod owns space.** (a) Cosmonautics owns crewed rockets, orbit and the Moon; CelesTech owns uncrewed missions,
   star power, implants and the Cannon; Creating Space is cut. (b) Creating Space owns rockets and three planets; cut
   Cosmonautics. (c) Cosmonautics rockets fly to Creating Space's planets (fork work in both). **Recommend and applied:
   (a)**, since it keeps one vehicle family and the map's "Orbit and the Moon".
2. **When Oritech opens.** Act 7 (Materials tab, Audit, the family brief) or the Multiblocks table's Act 3 pulverizer
   and foundry. **Applied: Act 7**; Acts 3-6 processing is Create's, with Immersive Engineering filling Acts 4-6 (#329). The design
   document's Multiblocks table now says Act 7 (#396). Ian to confirm.
3. **One Stellar Cannon.** CelesTech already ships a Stellar Cannon that breaks stars for matter. Make it ours (the fork
   adds firing the four keys) or build ours and rename CelesTech's. **Applied: one cannon, CelesTech's.**
4. **When implants start.** With Oritech's augments cut, nothing fills the design's Act 7 implants, and CelesTech's
   tier I recipes need stellar parts (Act 9). Keep Act 9, or rewrite tier I to Act 8 materials. **Applied: Act 9;
   then (30 Nov 2026, pacing) the other option: tier I is rewritten to Oritech's Act 8 parts and opens at Act 8.**
5. **Breathing in vacuum.** CelesTech's hermetic seal implant or a Tinkers respirator helmet. **Applied: the implant**
   (Tinkers' respirator stays for toxins).
6. **Two endless-ore systems.** Oritech's deep drill (its recipe needs duratium, so Act 8) and Create: Ore Excavation
   (Hardmode). Keep both, make Oritech's nodes the Ore Excavation veins, or cut one. **Applied: both at Act 8**, with
   nodes free of surface ore; recommend one.
7. **The PEM electrolyzer.** CelesTech ships one (Act 8); the Materials tab planned one in the Oritech fork at Act 7.
   **Applied: CelesTech's is the PEM tier**; the fork need not build one.
8. **Fission: Oritech's uranium reactor or New Age's thorium reactor** (new in wave 2, with create-power).
   create-power recommends New Age's at Act 8 and Oritech's cut or moved later. The Materials tab and the Audit put
   Oritech's reactor at Act 8, and its uranium and particle accelerator hang on it. Options: (a) both, two fuels at Act
   8 (thorium heats boilers, uranium makes FE); (b) New Age only, cut Oritech's reactor and uranium; (c) Oritech's at
   Act 9. **Applied: (a), left as is**, so nothing is cut before the coordinator rules.
9. **Oritech's superconductor** (#407, open). With the energy pipe cut, the FE cables are the energy wires (Act 3,
   10,000 FE/t) and Oritech's superconductor (Act 8, 4,194,304 FE/t), which the accelerator ring, core 7, the particle
   collector and motor, the shrinker and the overcharged crystal also take as a part. Options: (a) keep it as Oritech's
   late cable; (b) make it a faster energy wire tier (a second conduit JSON per colour); (c) keep it only as a crafting
   part and give the late cable a new verb (rule 2 asks for a verb, not a number). **Ian, 2026-11-30: (c).** The late carrier is the
   laser beam ([design-calls-laser-power.md](design-calls-laser-power.md) call 7).
10. **Create's crushed ore into Oritech** (#396, weave). Letting Oritech's fragment forge take Create's `crushed_raw_*`
   would hand one tier to the next mid-chain, but it is a second recipe for one ore step (rule 1). **Applied: every tier
   starts from raw ore.** Ian to confirm.
11. **The weave is a design rule** (#396). Each tier's signature parts go into the next tier's; the design document's
   Integration pass says so, and `check_weave.py` keeps the hand-off list in `weave.md`. **Applied.** Ian to confirm.
12. **Ad Astra stays out** (#333). Compared with CelesTech, Creating Space and Cosmonautics in the design document's
   CelesTech evaluation: its rockets, machines, generators, metals and suits each duplicate a job another mod owns
   (rules 1, 6, 11), it adds about ten dimensions, and its Terrarium Licence rules out a fork. Call 1 (a) stands.
   **Applied: out.** Ian to confirm.
13. **The Oritech chain's yield** (#266). Upstream gave about 4 ingots per raw ore on the water wash (1 and 3/9 grit, 2
   concentrate per grit, 2 concentrate to 3 ingots) and 6 on the acid leach; the Materials tab asks for about 2.5.
   Options: (a) the foundry reduces 1:1 (2.67 per ore; the foundry is then no better than a furnace); (b) grind 1 and
   6/9 grit and wash 1 concentrate per grit (2.5 exactly; the foundry keeps its 2 to 3); (c) the acid leach keeps a
   bigger number. **Applied: (b)**, and the acid leach gives the same concentrate plus the side metal the cut dry spin
   gave (nickel from iron, gold from copper), so acid brings a verb, not a number (rule 2). Chains whose centrifuge
   makes the metal itself (Create zinc) keep upstream's numbers (about 2.33). Fork `MetalProcessingChainBuilder`,
   generator `late-tech/gen.py` `chain_yield`.
14. **CelesTech's displays at the top of the ladder** (Ian, 2026-11-29: "use CelesTech's in-game displays as
    appropriate at higher levels of technology"). CelesTech draws every machine's interface in the world: a monitor on
    the machine's front or a hologram above it, running an OS with apps, plus camera optics (Stellar Cannon, nebula
    condenser) and the Neural Visor's HUD. **Applied:** (a) these are the Act 8-9 surface style (the bible's surfaces
    table splits "electric" into lit amber for Acts 6-7 and CelesTech's monitors for Acts 8-9); (b) CelesTech's machines
    keep their monitors as their only interface; (c) Oritech's Act 8 machines and our Act 8+ blocks draw through the same
    style once Exile Core surfaces has a style extension point the CelesTech fork fills (#705, under #38); Acts 6-7
    and AE2 stay amber; (d) the Holotablet is no longer hidden as a guide: it is the Act 8 handheld display (telemetry,
    missions, atlas, the meteorite impact log the tracking antenna fills, which nothing else shows), crafted with
    platinum and a basic circuit, still not handed out on join; its Wiki and Blueprints apps are guide content the fork
    removes (#707). **Ruled by Ian, 2026-11-29: "Keep Jade on."** Jade's look-at readout stays on at every act, an
    out-of-character reference like EMI; it is not tied to the Neural Visor. *Superseded 2026-12-03:* the panel now reads your skills
    ("The look-at panel reads your skills", below; docs/look-at-panel.md).

## magic

1. **Spell levels.** Iron's spells have levels set by ink rarity, which is "a stronger copy" (the Magic tab says a later
   wand casts a different spell). Options: keep Iron's levels, gated by ink tier per act; or flatten every spell to one
   level and let ink tier decide which spells can be written. Recommend flattening once the spell id list exists.
   Default applied: levels kept, ink tiers on the act ladder, scroll merging off.
2. **Mithril.** Options: an Act 6 deep ore with a materials row; or cut and fold into silver now and Resonium later.
   Recommend cut (Resonium is already the root of Arcana). Default applied: cut, ore feature off, recipes to silver
   and platinum.
3. **Mechanical grindstone grinds mobs.** It disenchants into Liquid Resonance (a fair, finite loop) but also damages
   mobs, which is a mob grinder before Act 7. Options: Act 4 as is; Act 7; or a Core hook that stops grind damage on
   mobs before Act 7. Recommend the hook. Default applied: Act 4, no XP drops from kills.
4. **Iron's accessories as stand-ins.** Kept ward, visibility, expulsion and loot rings stand in for the Magic tab's verb
   accessories until ours exist; number rings are cut. Recommend reskinning the kept ones as Magic tab accessories rather
   than adding new items. Default applied: kept as is.
5. **Enchanted-book printing.** Off for the whole game (config is global). Option: allow from Act 7 through a hook.
   Default applied: off.
6. **The act-by-act pass** (2026-11-29, #368): early focus crystals, the school list, the Starmoss wand moved to
   Act 2, Ars Nouveau dropped from Act 6, a smaller completeness rule, the Hedge mage, Act 9 implants and Reach schools.
   Each is in [magic-by-act.md](magic-by-act.md). Default applied (2026-11-29): every recommended fix, and the Magic
   and Design tabs edited to match. Early foci are Starglass (Act 1) or purified Shardglass (Act 2) shards cut
   whole at the Arcana bench; the nine Iron's schools with their acts (evocation and lightning 1; ice, nature, holy 2;
   fire 4; blood 5; eldritch 6; ender 8; no earth) and each focus's school; the Starmoss wand at Act 2 (holy) and the
   Rainleaf staff nature; the Design tab's Act 6 row is the eldritch school (Ars Nouveau and Botania at 3, Neo Vitae at
   5); completeness is one focus per school at its act; the Hedge mage starts with three lightning scrolls until the
   Spark wand exists; Act 9's magic is CelesTech mana implants; Reach foci are Gearward evocation, Kiln fire, Stormwire
   lightning, Prism holy. Hook notes for #121: Iron's summon spells train Summoning until constructs exist, and Iron's
   base mana is the floor the stats add to.
7. **Mithril and pyrium in the congruency audit** (#545). Iron's mithril ore, raw mithril and pyrium ingot have no
   smelting, blasting or nugget/block recipes, which the audit flags against their `#c:` siblings. Options: (a) give
   them the shared paths by data (smelt raw mithril, storage blocks, pyrium nuggets); (b) classify them in the audit.
   Decided (b): mithril is cut (call 2), so adding paths would revive a cut material and a second silver; pyrium is the
   Echo of Tyros' loot-only trophy metal (materials: it stays an Iron's item and does not merge), and a nugget or block
   would only be a stat-free storage form with no verb (rule 11). Applied: two documented exceptions in
   `data/exile_core/exile/congruency/pack.json`. If pyrium ever gets a materials row, drop its exception and give it
   the paths.

Unverified: `priestHouseWeight = 0` (its allowed range isn't printed in the config); the effects of the kept loot-only
accessories (betrayer signet, wicked bone ring, lurker ring, warding amulet, resonance charm) are assumed to be verbs.

## ars, botania, vitae (the Resonant Art, #382)

The three families joined on 2026-11-29 under one design, [magic-roots.md](magic-roots.md). Each family's calls, with
the defaults applied, are in its notes:

- [ars.md](families/ars.md#design-calls-default-applied): infusion costs at one tenth of the fixed rate; six more
  glyphs cut; warp portals and the planarium cut; spell writing, warp copying and the Drygmy pay Ars' own Source again now pipes fill jars (#509);
  the infinite rituals moved to Act 7.
- [botania.md](families/botania.md#design-calls-each-with-the-default-applied): rune catalysts dropped on the
  apparatus; a terrasteel nugget is the Act 6 elven gate; the kept functional flowers and lenses; the Cirrus Amulet
  kept.
- [vitae.md](families/vitae.md#design-calls-default-applied): the Demon Realm reached through two stand-in rituals
  until Ars' brazier can open it; altar tiers 4 and 5 take certus and platinum, not dungeon drops; slates in the pool
  from Act 3; the kept sigil list.
- **Blood orbs cut (#767), default applied.** No orb fills a soul network any more: sigils pay from the body bar
  (#383), and a recipe that wanted an orb of tier N takes that altar tier's own piece, consumed: Sands of Vitae (tier 1:
  lava crystal, blank rune), a blank rune (tier 2: ritual stone, wood brick path), blood-stained glass (tier 3: master
  ritual stone, stone brick path), bloodstone brick (tier 4: worn stone brick path) and a platinum ingot (tier 5:
  obsidian brick path). The two Demon Realm rituals, which drew 80,000 and 150,000 LP from the network, cost nothing;
  the master ritual stone, Tenebrae stones and keys stay their gates. Alternative: pay those two rituals in Liquid
  Resonance from a jar (a Core hook), if a free entry feels cheap in play.

## magic-industry (#558, docs/progression/magic-industry.md)

1. **The Resonance Coil: keep.** Its one verb: the only way Resonance becomes power, and only that way. Copper carries
   the power (copper plates and casing) and charged certus holds the Resonance (rule 11). Its tooltip speaks in J and
   W (rule 7): 5 kJ a mB, up to 200 kW a coil. Applied: keep.
2. **Charged certus by Resonance: keep.** A Create spout fills certus quartz with 100 mB of Liquid Resonance. AE2's
   charger and Crafts & Additions' charging recipe are cut, so there is one way (rule 1), and the charge is Resonance
   rather than power (rule 8). Applied: keep. The charger recipe's ID is unverified: boot test deferred to #632.
3. **Accelerator stardust duplicated CelesTech's.** CelesTech's resonant pulverizer made stardust from stellar slag,
   starlight crystal and presolar grain (`celestech:triturador/escoria`, `polvo_estelar`, `polvo_estelar_grano`; 1, 4
   and 2 stardust), all Act 9 space finds, and stardust's only use is the condenser, also Act 9. The first seam 6
   recipe (Resonium + charged certus) was a fourth way to the same output from Act 3 materials (rule 1). Options: (a)
   cut seam 6, and stardust stays CelesTech's; (b) the accelerator is stardust's one source: each space find collides
   with charged certus into the same count, and the pulverizer's three are cut, so the trip to space stays and
   Resonance is the catalyst; (c) keep both. Recommend (b): it keeps seam 6, which Ian picked, under rule 1. Applied:
   (b), in `oritech/recipe/particle/stardust_from_*.json`; the Resonium recipe is gone.
4. **Amethyst counts as Resonium.** `#c:gems/resonium` holds `minecraft:amethyst_shard` beside the salts, so amethyst
   passes wherever Resonium is asked for: a material-role collision (rule 11) for the materials family. Applied:
   nothing yet; no #558 recipe uses the tag.

## materials

1. **Foundry overlap.**
   - Options:
     - (a) Tinkers smeltery and foundry plus the Create mixer as its Create tier.
     - (b) Create Metallurgy's foundry as the Create tier.
     - (c) Both.
   - Recommend (a): Metallurgy repeats both the melt-cast verb and the mixer's alloying, and brings a third steel and
     coke.
   - Default applied: Create Metallurgy cut wholesale.
2. **TFMG's scope.**
   - Options:
     - (a) Keep only concrete, coke, refractory, cast iron, lead, metal decor and smokestacks; cut oil, refining,
       engines, electricity and guns.
     - (b) Also keep the pumpjack and distillation tower as the Act 7 Create-tier oil line.
   - Recommend (a): Oritech owns oil at Act 7, Diesel owns engines, and Crafts & Additions owns electricity. (b) is the
     alternative if the Oritech fork drops oil.
   - Default applied: (a).
3. **Broken Bad and Mad Lab.**
   - Options:
     - (a) Cut every item and recipe, and drop both jars.
     - (b) Keep the reagents.
   - Recommend (a): ChemLib plus the Core flasks cover chemistry and effects.
   - Default applied: everything cut and every recipe removed.
   - The createbb jars: **4.1.0 survives** if either mod is kept, since Mad Lab is built for it. Remove 1.1.3 in either
     case.
4. **Chromatic Return.**
   - Options:
     - (a) Keep only refined radiance (Act 7) and shadow steel (Act 8), as Create's own items, made in the mixer.
     - (b) Cut entirely.
   - Recommend (a): they give Create's decor casings an act.
   - Default applied: (a).
5. **Aluminium act.**
   - Options:
     - (a) Act 9, from space ores.
     - (b) Act 5, from bauxite.
   - Recommend (a): the material table has no Earth bauxite, and the bauxite family is cut.
   - Default applied: Act 9.
6. **Cobalt ingot.**
   - Options:
     - (a) ChemLib's, by the one-element rule.
     - (b) Tinkers'.
   - Recommend (a). Tinkers recipes are unified by AU either way.
   - Default applied: ChemLib's ingot, with the ore and raw from Tinkers.
7. **Industrial iron.**
   - Options:
     - (a) Fold it into cast iron.
     - (b) Keep it separate.
   - Recommend (a): both are "iron, worked", and two would need two recipes.
   - Default applied: (a), by tag substitution.
8. **Elements only makeups hold (#371).** Rock, leaves, neon tubes, emerald, ruby and the radon lamps hold elements no
   ledger row isolated, so the Chemist's Chart drew them as undecided. Options: (a) give each an isolation act beside
   the elements its process already makes; (b) record each as a trace that never comes out. Recommend (a): the chart
   reads acts, and none needs an item of its own (each stays hidden, like hydrogen). Default applied in the materials
   ledger: magnesium Act 3 (salt electrolysis, with sodium and chlorine), neon Act 7 (air separation, with nitrogen),
   argon Act 8 (CelesTech's gases), chromium Act 8, radon Act 8 (uranium's decay), technetium Act 9 (the reactor
   rod), beryllium Act 9 (from emerald, beside aluminium). An element a new page brings in gets the same treatment.

**Material roles (#404, rule 11).** Calls 9-18 are `material-roles.md`'s C1-C10. Each recommendation was applied as the
default on 2026-11-30 (rule 10); the options and the details are in that file's Collisions section. What is left is
#1083 (data) and #934 (materials Tinkers still lacks).

9. **Heavy metals (C1).** Options: (a) lead mass, cast iron the casting metal, manyullyn hits harder each hit;
   (b) merge cast iron's gear row into iron. Default applied: (a). Lead keeps Tinkers' Heavy; cast iron (pig iron) is
   Dense and makes no armor; manyullyn trades Ambush for Insatiable.
10. **Armor metals (C2).** Options: (a) a verb each; (b) the stats ladder. Default applied: (a). Bronze is
    Weatherproof (`exile_tinkers:weatherproof`, no wear while wet); leather Tanned; duratium machine frames only;
    netherite the modifier. Departure: hepatizon keeps Tinkers' Recurrent instead of "projectiles glance off", which
    iron armor's projectile protection already does. Overrule by naming another verb for hepatizon.
11. **Regrowth (C3).** Options: (a) slimes keep overslime, verdigris is sun-fed; (b) verdigris keeps regrowth.
    Default applied: (a). Verdigris alloy lands with Sunfed (#934).
12. **Luck (C4).** Options: (a) rose gold owns luck, the lapis Luck modifier goes, steeleaf the gardener; (b) Luck
    stays and rose gold gets a new verb. Default applied: (a). Rose gold's trait is Luck; the lapis Luck recipes are
    removed (`recipe_rules/material_roles.json`); steeleaf's trait is Harvest (it lost Experienced, an XP trait).
    Books that map to Luck are open (#1083).
13. **Fire metals (C5).** Options: (a) fiery lights, scorchsteel hits the lit; (b) merge. Default applied: (a).
14. **Power (C6).** Options: (a) copper carries, energite power cores, lithium cells, fluix ME only, graphite
    contacts, electrum Resonance only; (b) fluix keeps power and energite merges into it. Default applied: (a). Flux
    gate, solar array and unstable container on energite; the fluix battery removed; the basic battery lead-acid; the
    advanced battery a lithium cell.
15. **Top tiers (C7).** Options: (a) netherite the modifier, adamant Hardbite, Prometheum a machine role; (b) stat
    tops. Default applied: (a). Prometheum is non-locality (portal frame, top backpack and drawer upgrade).
16. **War-engine metals (C8).** Options: (a) fold them; (b) three loot-only Tinkers rows. Default applied: (a). Drill
    carbide is tungsten's form, gunmetal nethersteel, engine bronze cut.
    **The engines replaced (Ian, 2026-12-03, by cards).** "The three mechanical bosses feel shit" and "I would
    also like a leviathan worm boss in there": a new trio from scratch; the worm takes the Siege Loom's place and is
    an armoured living worm; he ticked all three concepts, the **Sapper Leviathan** (make it overreach), the **Crane
    Foreman** (knot its booms) and the **Iron Harrier** (make it stall); the Concord Engine (his ask that the three
    combine) is re-planned for them later (#2074). This call still holds for their drops: the Leviathan's carbide
    teeth are tungsten's form, the Foreman's booms nethersteel, and the Harrier gives Resonant motes, no metal.
    Plans `docs/bosses/13` to `15`; fights #563.
17. **Verbs still missing (C9).** Defaults applied: ironwood keeps Deciduous (Rooted would repeat the Heavy prefab's
    Immovable, gear 10); diamond precise cuts; mercury the quick finish (needs a source, #1083); ender slime
    Enderdodging; titanium rocket exhaust, iridium alloy stellar containment, helium star cores. Options for each:
    the proposal in `material-roles.md` C9, or another single verb.
18. **Ingredient moves (C10 a-j).** Options per move: the recommendation, or leave the metal as the gate. Default
    applied: the recommendations, file by file (copper fuses with graphite contacts, neodymium magnets in the motor and
    alternator, lead-sheathed wire, gold-and-ink spell books, Prometheum portal frame, iron-brass-Prometheum storage,
    steel rails, cast iron cookware and cannon mounts, iron drawers, invar into steel). The moves still open are #1083.

19. **Goety's dark alloy and pale steel (material roles, rule 11).** Their uses are Goety's dark gear, anvil and
    scythes (all cut: rule 6, Tinkers repair) plus dungeon chains, ominous shackles, the saddle and the mandala, which
    repeat cursed metal's job (binding a servant). Options: (a) merge both into cursed metal: their kept recipes take a
    cursed ingot, the ingots and blocks are hidden; (b) make one a Tinkers material with its own verb. **Default
    applied: (a)** in material-roles.md; the recipe and hide moves are in #1083.
20. **Regalium's job (#617).** Applied: the Stoneborn's barter crystal, the Undergarden's one market currency, never
    coin and never melted to coin (rule: coins can't be made). Its row is `ok`.
21. **Lithium from brine (#946; Ian, 30 Nov 2026: brine earlier and slower, spodumene the later bulk source).**
    Default applied: Create superheated mixing, Act 5 (the Slag Regent's blaze tier), a bucket of water and 4 salt
    give back 2 salt and a 1 in 4 chance of a lithium dust (`chemlib/recipe/mixing/lithium_from_brine`). Spodumene
    stays Act 8 and gives lithium by the ore. The numbers are the ones to tune.

## nature

1. **Redwood and Dynamic Trees.** Our redwoods grow 1x1 to 7x7 trunks from GregTech-style squares, and elders are
   hollow with rooms and loot. Dynamic Trees tops out at 3x3 trunks. Options: (a) young and mature redwoods become a
   Dynamic Trees species (1x1 and 3x3), great and elder stay ours as landmark trees, with Core's per-tree felling for
   them only; (b) all redwoods stay ours, felled by Exile Wilderness' own code (a second felling system); (c) all
   redwoods become Dynamic Trees (elders lose their size and rooms). Recommend (a). Default applied: nothing changed;
   redwood stays as Exile Wilderness has it, listed as a gap.
2. **Ore bees.** Cut outright now (default applied), or keep the species in the data and gate them at Act 7 as the
   design's "few Resonant bees" allow. Recommend cutting now and adding one Resonant line in the fork.
3. **The apiary's act gate.** Silver (Act 2, applied) as a stand-in for the Royal Comb. Recommend the Royal Comb once
   Frontier ships the Thrummother.
4. **The Lepidopterist's Book** (Bok's Banging Butterflies, #314). Rule 4 hides guide books, but this one is the bug
   collection log: it fills in as you catch and study species at the microscope. Options: (a) keep it as the log;
   (b) hide it and log species in the bestiary. Recommend (a), since it needs no new Ledger page. Default applied: kept.
5. **Grist above Act 8** (#360). Bolted and pure grist stay Act 8 (platinum, dragon's breath); Agradditions'
   insanium is the Act 9 grade on Prometheum; no Act 10 grade, since resource crops of the Reach metals would make the
   last act's materials infinite. Options were (a) this; (b) bolted onto Prometheum at Act 9 and pure waiting for a
   Reach metal (Prometheum would then gate two grades, and insanium would have to move to Act 10). Default applied: (a).
6. **Jar critters and room climate** (#751). Bees read their room's temperature and humidity (a Complicated Bees hive
   or apiary in a closed room); critters in Supplementaries jars and cages do not, since a jar runs no process a
   climate could slow. Options: (a) jars stay display-only; (b) a jarred critter outside its range sulks (no idle
   animation, no Lepidopterist study). Default applied: (a).

## quark

1. **Quark's new stones without Quark's generation.** Options: (a) let Quark keep placing jasper, shale, permafrost and
   corundum as now; (b) switch it off and let world generation place them in the rings; (c) cut them. Recommend (b):
   world generation owns where stone goes and can put jasper in the arid ring and shale under cold villages. Default
   applied: (b), with hook rows; until world generation acts they are unobtainable in survival.
2. **Quark's crate as the Act 0 wooden crate.** Options: (a) cut it (Act 0 items in chests, the stockpile for blocks);
   (b) keep it with a small capacity (say 54 items) as the Act 0 crate and a later bigger one. Recommend (a) until the
   storage ladder's crate exists. Default applied: (a).
3. **Supplementaries' clock and wind vane** sit in its redstone section. Options: cut with the rest, or keep as decor.
   Default applied: keep as decor (they show time and wind; their redstone output is harmless until wiring).

## storage

1. **AE2 and MEGA cell tiers.** Options: keep every byte tier; or one cell per verb. Recommendation and default: one per
   verb. 1k item cell (networked items), 4k Resonium cell (also holds blocks), 1k fluid cell, MEGA bulk cell (one type,
   no limit, compression). 16k-256k and every MEGA sized cell merge; crafting CPUs grow by building more 1k blocks.
2. **Storage Drawers density tiers.** Options: keep seven multiplier tiers, cut all, or keep a few tied to Resonium
   products (Ian's #76 wording). Default: three (I Resonium salts at Act 3, II echo at Act 6, III certus at Act 7).
   Density earns its place because floor space is the cost of storing blocks.
3. **Backpack tiers and size.** Options: six vanilla tiers with Sophisticated's large slot counts; or four tiers on the
   design's inventory steps. Default: four (Act 1, 4, 7, 9) with 9/18/27/36 slots and 1/2/4/6 upgrade slots, so the
   player's 18 plus the backpack hits the design's 27/36/45/54. Stack upgrades cut as numbers only.
4. **One accessory pool.** Options: Curios' per-type slots from each mod (ring, necklace, spellbook...), or one generic
   pool of 3 growing to 6 plus the back slot. **Decided (Ian, 29 Nov 2026): the generic pool.** Every mod's accessory
   goes in the pool with no retagging (Exile Core's `exile_core:pool` validator), the per-kind slots are taken off the
   player by data (`tools/accessories/gen_slots.py`), packs and wings keep the back slot, Iron's spellbook keeps its
   own, and armour slots take armour only. See docs/accessories.md.
5. **ExtendedAE's bigger machines.** Options: cut them as stat tiers, or keep them as the Hardmode faster tier (the
   audit allows a second machine that runs the same recipe faster). Default: keep at Act 8, except the extended drive
   (density beats floor space) and the extended assembler (the Assembler Matrix is the one faster assembler).
6. **Portable stations in backpacks** (anvil, smithing, stonecutter, Chipped benches). Default: cut, so work happens at
   physical stations; only the crafting upgrade stays, sized by `CraftGrid` (#96).
7. **The backpack smelting upgrade after the furnace cut (#440).** Options: (a) cut the smelting and auto-smelting
   upgrades with the blasting ones; (b) keep them and accept that they smelt ore past the hearth; (c) a mixin so the
   upgrade fires pottery only (`KilnRecipes.firing`). Recommend (a) by rule 1: one smelter, the Blast Furnace hearth,
   and pottery fires in the kiln. Default applied: cut (storage ledger, recipes off, hidden in EMI). The smoking
   upgrades stay: they cook food as the smoker does.

7. **Nearby storage's reach grows by the storage you build, not by the player's act** (#219). Options: a per-player
   reach that rises with acts or skills; or a reach set by the storage block in the room. Default: the block. The base is
   the crafting stump's station reach (4); a Storage Drawers controller within that reach stretches both the inventory's
   nearby sheet and the stump's craft-from-nearby to 8 (`data/exile_core/exile/nearby_storage/ladder.json`, capped at
   16). AE2 doesn't join the box: it reaches through its own network and terminals.

## twilight

1. **Which act opens the portal, and with what.** Options: Act 3 (early side dimension); Act 4 after the Foundry Keeper;
   Act 5 beside the Overworld bosses. **Recommend and applied: Act 4.** Both gates are needed: the Keeper kill (advancement)
   and a Scorchsteel ingot in place of the diamond. TF's Naga and Lich are the Act 4 on-ramp, and its later bosses run beside Acts 5-7.
2. **Cross-locks with our bosses.** Options: TF's own chain only; plus the Warden for the Act 6 zones and the Wither for
   the Act 7 zones. **Applied: the cross-locks**, so that TF's late zones cannot outrun the main ladder.
   The cost: a group that loves TF waits on the Warden before it can go on in TF.
3. **The magic tree cores.** Options: keep them; off; off until Act 7 through a Core hook. **Applied: all four off.** Recommend
   leaving them off. If one comes back, the time core at Act 7 is the least harmful.
4. **The traveller's gear.** Options: keep it as an Act 5 accessory line; fold it into the magic accessories, draughts and perks.
   **Applied: kept as a hook**, with the XP-bottle repair removed. Recommend folding it in, since its verbs (double jump, glide,
   water walk, night vision) already belong to other pack systems.
5. **The charms of life against the totem of undying.** **Applied: the charms are cut** in favour of the totem. If the vanilla family cuts the
   totem, the charm of life is the better-themed one to keep.
6. **Hollow hill ore stalactites.** Options: remove them all, under a strict one ore table; keep them as finite structure treasure.
   **Applied: kept, without diamond and emerald.** They are TF's signature and finite.

Unverified: whether the questing ram places its reward-block table as blocks (if it does, the coin entries do nothing);
what the pocket watch and mystic crown do; and whether Every Compat's TF module covers every mod listed above. None of the files
have been loaded in a game yet.

## vanilla

1. **When trial chambers open.**
   - Options: Acts 1-2 (they're shallow and found early); Act 3 (breezes and wind charges as that act's verb); Act 5.
   - Recommended and applied: Act 3, ominous vaults Act 5.
2. **Respawn anchor.**
   - Options: keep at Act 5 as a Nether respawn point; or cut it, so only beds and cryopods set your respawn.
   - Applied: keep. Frontier already honours anchors, and Power Loader and Oritech recipes use it.
3. **Rails and minecarts.**
   - Options: keep at Act 1 as the track Create's cart contraptions run on; or cut them for one vehicle family (Exile
     carts, then Create trains at Act 5).
   - **Decided (Ian, 29 Nov 2026): keep.** A cut was made and undone the same day ("We like minecarts").
4. **Ender chest.**
   - Options: Act 8 with a shulker shell; or cut it, since dimensional storage is Act 9.
   - Applied: Act 8.
5. **Beacon.**
   - Options: keep its speed and haste buffs at Act 7; or cut them as stat buffs that break "verbs, not numbers".
   - Applied: keep. A built pyramid is an in-world verb. Revisit if the buffs read as stat padding.
6. **Vanilla cobblestone generator** (flowing lava meeting water).
   - Options: allowed; or blocked, so Create's is the one.
   - Applied: allowed. The lava source itself is finite.
7. **Stronghold loot act.**
   - Options: Act 4, when eyes of ender open; or Act 7, when the End path opens.
   - Applied: Act 4, since strongholds are found by accident early.
8. **Emerald: a gem, never money.**
   - **Decided (Ian, 29 Nov 2026):** emeralds are refactored from a currency to a Tinkers modifier, a building
     component and a gemstone. The coins stay the only money.
   - Applied defaults:
     - Mined at Act 2, as single crystals in mountains (`#c:is_mountain`, `gen_ores.py`), with Create's ore crushing.
     - The Tinkers emerald modifier is back at the tinker station. The emerald reinforcement is cast from molten
       emerald again, not amethyst bronze.
     - The emerald block recipe is back, and its twelve Chipped looks are on the alchemy bench.
     - The gem role plugs into systems that already exist: a rockhounding specimen (#315) and a Gemcutting material
       (#548). No new gem system was added.
     - Everything that paid or priced in emeralds stays on coins: loot, mob drops, villagers, wandering traders and
       mod merchants (#640). The Trade skill icon is a coin.
   - Kept off, each for its own rule: the Oritech emerald node and Ore Excavation's vein (rule 1: Mystical
     Agriculture's emerald seed is the one renewable, Act 8), CelesTech's emerald dust and Neo Vitae's fragments (one
     form, one ore multiplier), the emerald ethereal record and the drawer upgrade (rule 2), Iron's emerald ring
     (rule 2), the emerald Magnum Torch (the trophy ward), and Twilight's emerald stalactites.
   - Goety keeps jade as its soul gem. Emerald is not a magic reagent.

## vehicles

1. **Jetpack and glider against Tinkers wings.** Options: keep both with their own verbs; cut both (wings only);
   keep only the glider. Recommend and applied: keep both. The glider rides updrafts and can't climb (it is the
   Tailoring 70 perk "Glider"); the jetpack is a builder's hover pack capped at 8 blocks above ground (Act 4, steel);
   wings are true flight. The netherite jetpack is cut.
2. **Balloons before airships.** Options: hot-air balloons at Act 4 and levitite airships at Act 8; or all lift at
   Act 8 as the design's vehicle table says (and cut envelopes and the burner, since two lift systems at one act is
   one job done twice). Recommend and applied: balloons at Act 4 (fuelled, slow, polluting), levitite at Act 8
   (fuel-free, holds altitude); the steam vent is cut.
3. **Railways Untold.** It lays track from spawn (the Foundry's Wake Hall, inside the 512-block exclusion) across the
   act rings, clears 3 by 6 blocks along it and gives a free train at Act 0. Options: drop the mod; re-enable it as
   the old order's derelict lines (no train, starting outside the exclusion, stations at Commons villages, so the
   coach stops' rail links run on it, after a Lens tour); keep it off. Recommend: the derelict-lines version once
   world generation agrees. Applied: generation off.
4. **Track Map** serves a web map of the rail network on port 3876, outside the game, where maps are the Ledger's
   job. Options: drop the mod; keep it as a server-side dispatcher page. Recommend: drop. Applied: disabled.
5. **Artillery from Act 3, not Act 1.** Cast iron is an Act 1 metal, but every cannon now needs a bronze mount or
   carriage, so artillery opens with base defense and pollution raids at Act 3. Option: Act 1 log and cast-iron
   cannons for early defense. Applied: Act 3.
6. **Horseman's horn is the Herder's whistle (#337, 2026-11-29).** Options: leave the Copper Horn ungated; gate its
   recipe; gate binding a horse to it. Applied: binding needs Herder: Training (Farming 70), through Exile Core's
   generic `exile/perk_uses` table (an item use that needs a perk, refused with a puff of smoke); the recipe ships as
   it is, so anyone can carry and toot a horn but only a trained herder's horse answers.
7. **AstikorCarts' reaper is cut (#335).** Options: cut it (Create's harvester is the unattended rung,
   RightClickHarvest the hand rung); keep it with a hook so its swath harvest replants, pays Farming and depletes soil.
   Applied: cut, since its harvest skips RightClickHarvest's replant, XP and soil rules (#101). Copper left every cart
   (copper carries power); iron gates the Act 1 draft tier.
8. **Carts in the pack's woods (#335).** Options: write cart entity types for redwood, rubber, palm and the rest
   (Exile code; Every Compat has no Astikor module); vanilla woods only. Applied: vanilla woods only until asked.

## depths

1. **The Heart of the Deep is the Echo Heart.** Deeper and Darker adds the Heart of the Deep to the Warden's drops, and it
   lights the Otherside portal. Options: (a) it *is* rung 6's core, renamed in the style pass; (b) a separate Echo Heart
   core beside it. Recommend and applied: (a), so one item is both the core and the key.
2. **Captain Cornelia is an Act 5 Overworld boss, not a rung.** Act 5's rung is "the Overworld bosses", so she sits
   beside Frostmaw and the Dead King and is not on the Recurrence ladder. Option: give the oceans a rung of their own.
   Applied: not a rung.
3. **Aquamirae's names (licence).** The Obscuria Modding License forbids presenting the mod under another name. The
   pack's rename rule therefore applies to in-game item and mob names in our resource pack only, and the mod list and
   credits keep "Aquamirae". Applied: no rename yet; the style pass does it this way.
4. **The depth drops get modifiers, not materials** (#347, 2026-11-30). Ian's call was "do them now"; the shape is the
   default. Each drop is a worktable modifier, not a Tinkers material: a mob drop has one verb to give, and a material
   would need a full stat row and part art for a trait no tool head needs. Defaults applied, each reversible in
   `mods/exile-tinkers/src/main/resources/data/exile_tinkers/recipe/modifiers/`:
   - **Heavyweight: Wrecking** (melee, heavyweight and a chain). Not knockback alone: lead owns mass and Tinkers'
     knockback stays the piston's. The wall impact is the verb.
   - **Corrodent teeth: Burrowing** (bow or crossbow, three teeth): arrows bore five blocks up to deepslate's hardness and
     drop nothing, so it never mines; ores and blocks with contents hold.
   - **Shadow silk: Shrouded** (any armour, two silk): mobs see you at a quarter range in light 7 or less.
   - **Abyssal amethyst: Abyssal Sight** (helmet, one): night vision only while your head is under water.
   - **Resonarium: Sonic Ward** (armour defense slot, two): a fifth off `#exile_tinkers:sonic` per piece. Resonarium
     was given "sound"; Hushed already owns silence and bellbronze's Tolling owns the ring, so it blocks sound instead.
   - **Sculk bone: Echolocation** (helmet, three): the blind Shattered hear their prey; Hushed and sneaking defeat it.
   - **Soul crystal: Soulbound.** Tinkers' own keep-through-death modifier now takes a soul crystal; the echo shard,
     which it took before, keeps Hushed only (rule 11).
   - **Reinforced echo shard: cut.** Its uses (warden armour, Soul Elytra) are cut; the warden carapace keeps the
     ancient compass.

## bosses: Legendary Monsters

## undergarden

1. **The Forgotten Guardian is an Act 5 mini-boss, not a rung.** The Undergarden's core (the forgotten ingot) comes
   from it, in the catacombs. Options: (a) a mini-boss beside the Act 5 Overworld bosses; (b) a rung of its own on the
   Recurrence ladder, with a boss plan in `docs/bosses/`. Recommend and applied: (a). The ladder's rungs stay ours, and
   the layer stays small.
2. **Cloggrum is a building metal, not a Tinkers tier.** Its tools were plain iron-tier stats with no verb, and stat-only
   tiers are collisions. Options: (a) keep it for Undergarden building blocks and the Crumbling Catalyst only; (b) merge
   it into iron (its ore drops raw iron); (c) give it a Tinkers trait. Recommend and applied: (a). #616 can reopen it.
3. **The portal is built from deepslate masonry.** `undergarden:portal_frame_blocks` is replaced by deepslate and
   depthrock bricks and tiles, so the way down is built where the deep mine ends. Options: (a) as applied; (b) also
   require the frame to be below a depth line (an Exile Core hook on the Catalyst); (c) the mod's default, stone
   bricks anywhere. Recommend and applied: (a). (b) is worth doing once #321 sets the deep mine's depth line.
   **Superseded by #1573 (#1593):** the Descent lands in the Undergarden; the Catalysts and the frame are cut, so no portal is built.
4. **The infuser becomes mana infusions.** Its purifying and corrupting recipes duplicate Botania's pool, the one
   single-item infuser. Options: (a) cut it and run its four recipes in a mana pool, with a rogdorium block (purifying)
   or a utherium block (corrupting) as the catalyst; (b) keep it as an Undergarden-only machine with a menu. Applied:
   (a). It is in-world, it reuses the pool, and it keeps rogdorium's job.
5. **Regalium is the Stoneborn's currency.** They sell discs, seeds, shard torches and blisterbombs for it, and buy
   iron, gold, diamonds, utherium blocks and two discs with it, in code (11 offers, checked in the jar, #617).
   Applied (#617): kept as their barter crystal, its one verb, so the trades use an Act 4 material and no cut item;
   it is not money, and no market buys it, so selling metals to a Stoneborn never makes coins. Buying diamonds (Act 6)
   is a sink, not a source, so it stays. The other way: give `undergarden:regalium_crystal` a rate in
   `exile/merchant_coins/` (Exile Core's MerchantCoins then prices every Stoneborn offer in coins), and regalium needs a
   new job or becomes a market gem.
6. **Spawn gear is Tinkers builds, through Tinkers' own mob equipment.** Ian asked (2026-11-29) for the Forgotten's and
   Denizens' gear to become Tinkers equivalents. Tinkers already does this job: `tinkering/mob_equipment` runs on
   `FinalizeSpawnEvent`, after the mob's own `finalizeSpawn`, and replaces each slot whose item matches with a built
   tool. So it takes data only, no new code (rule 1). The swaps live in `SPAWN_GEAR` (the Undergarden generator).
   - **Forgotten** (Act 5, "armour and bone"): steel heads on bone handles, and steel plate armour with steel maille.
     The miner's forgotten pickaxe becomes a pickaxe, the champion's cloggrum battleaxe a broad axe, the cloggrum
     sword a sword and the cloggrum axe a hand axe. Ancient and cloggrum armour become plate helmet, chestplate and
     leggings. Steel is the Act 4 metal that cloggrum stood beside. Forgotten metal heads come once #616 makes it a
     Tinkers material.
   - **Denizens** (Act 4): their wooden sword and axe become wooden Tinkers ones, the same mapping the gear ledger
     uses for vanilla tools. Their spear becomes a stone-tipped Tinkers javelin (rock head, wood handle, limb and grip).
   - **The javelin is thrown.** `DenizenSpearAttackGoal` throws only while the Undergarden spear itself is held, so
     Exile Compat carries two mixins (`CompatPatch.UNDERGARDEN_DENIZEN_SPEARS`, active only with the Undergarden
     loaded). The goal also accepts `#exile_compat:denizen_spears` (the spear and `tconstruct:javelin`), and the
     thrown spear carries a copy of the held javelin, so it flies as one. The projectile keeps the mod's damage and
     can't be picked up, because a mob threw it. Ian chose the mixin over keeping the spear mob-only (2026-11-29).
   - Dropped gear: the mobs keep their default drop chances. At Act 5, a damaged steel tool is in act.
## food and camp: Rustic Delight, Healing Campfire, Crops Love Rain, Scholar (#605)

Added at Ian's request on 2026-11-29 and fitted under the wire-in pass (AGENTS.md, "Boot tests paused"). Defaults
applied by config; the boot check is deferred to #632.

1. **Rustic Delight keeps its bell peppers, pancakes and cheesecakes, and turns off its coffee, cotton and calamari**
   (rule 1). Create Cafe owns coffee, and HerbalBrews brews it too. Cotton only made string, paper and canvas, and
   each of those already has its own way. Squid already drop calamari through Alex's Mobs Continued Delight.
   Villager and wandering trader trades are off (rule 8), and so are its potions (no brewing stand).
   `pack/config/rusticdelight-common.toml`. Option: bring cotton back if a later system needs a farmed fibre with a
   verb of its own. The food ledger rows (calories, station, act) are still owed (#605).
2. **Healing Campfire is the camp's rest verb:** regeneration I within 6 blocks of a *lit* campfire (shipped: 16).
   It heals passive mobs as well. Exile Core's campfires burn their fuel down and go out in rain, so the fuel is
   what the healing costs. Soul campfires work the same way. `pack/config/serilum/healingcampfire.json`.
3. **Crops Love Rain is kept as shipped:** crops under open rain get extra growth ticks. It is the "wet" side of the
   planned per-crop rainfall bands (#21). Revisit when those bands land, so that rain growth and irrigation (#475)
   don't stack past the band.
4. **Scholar is kept as shipped.** It adds no items or recipes, only the book screens, book dyeing, and mobs that now
   and then carry or drop a book. Its verb is writing and reading books. The guide books are untouched (the Ledger
   replaces those).

## invasions and base defence

From the content-rules pass over `docs/invasions-and-defense.md` (2026-11-29). Each piece settled; defaults applied in
the doc and #556.

1. **Portcullis: merged** into Macaw's wooden portcullis (decor ledger, Act 1, #570) by rule 1. The Core portcullis is
   cut; the alarm bell's wired switch drops Macaw's shut. Option left open: a stone or iron portcullis if breachers
   make the wooden gate the whole fight (play-test call, not a default).
2. **Lure bell: cut** by rule 1. At Act 6 the Trapper's lure arrow (combat-classes) already draws listeners to a spot,
   and the alarm bell is loud enough to be a lure.
3. **Gleaner's cowl: cut.** "Unseen in the dark" is the Rogue's Stealth meter (#185) done a second way. The elder drops
   what Enderman Overhaul gives; the Gleaning's counter is the strongbox, which needs no drop.
4. **Strongbox: iron-banded, not steel** (rule 11: steel's role is gear, iron is the infrastructure metal). Verb: thieves
   pass it by. Gated Act 4 with the Gleaning.
5. **Storm lens: one verb.** Picks fliers first; the "arcs to one more" is dropped, since arcing is the Act 7 storm coil's.
6. **Wildfire crown** stays the vanity-only trophy the fauna ledger already made it (rule 6).
7. **Kept, with their verbs:** alarm bell (calls the town to arms), barbed coping (climbers fall), listening drum (reports
   digging to the Command Post; sculk sensors only signal locally and come at Act 6), pitch arrows (the arrow kind's
   fire round; the Incendiary Tip is the gun's), damper (silences machines to listeners), spotter's glass (marks a spot
   for every fire control), the weak points layer (shows where the wall fails each named role).
8. **Built 2026-12-03 (#1907, #556), defaults taken.** The strongbox block is the **bound chest**: the Plundering perk
   keeps the name (docs/plans/tower-defence-deepening.md, call 4 (a)). Barbed coping is barbed with iron nuggets, so it
   stands from Act 2 before the Shard Brood is built; brood barbs stay that invasion's drop, with no second recipe.
   Rumble sacs drop from cave and dripstone creepers a player kills until the Undermining brings its own. The drum
   warns where it stands (shiver, boom, needle, redstone); its mark in the Command Post's view is the weak points
   layer's (#1908).

## skills (30-skill perk draft, #547)

1. **Perks that redo another mod's job are rewritten** (rule 1). Grapeshot (Create Big Cannons has it), Book Binding
   (the worktable and Apotheosis), fossils from stone (Species' dig sites), mushrooms on logs (Farmer's Delight
   colonies), Dyeplants and Wool Colours (dyeing is the one colour route), Queen Rearing and Royal Jelly (Complicated
   Bees) and Taxidermy (Handcrafted trophies). Each now plugs into the mod that owns the job. Applied in
   [perk-trees-30.md](perk-trees-30.md) § Design-rule pass, which lists every swap.
2. **Grand Library raises no cap** (rule 2). Options: (a) +1 enchantment level above the table's cap; (b) choose one
   offer from your Catalogue. Applied: (b).
3. **Orchardist runs on Fruits Delight's fruit trees.** The pack had no grafting or fruit-tree mod. Options: (a) add one;
   (b) five nodes on Dynamic Trees apples and cocoa; (c) cut the branch. (b) was applied first; **decided (Ian, 29 Nov
   2026): (a), "fruit trees / grafting are a want".** Fruits Delight is added and the branch is rewritten on it; see
   "fruit trees and grafting" below.
4. **The butterfly net is a level 1 Foraging tool**, not a level 15 unlock, because it's already Act 0 at level 1. Its
   skill XP moves from Farming to Foraging in #548.

## skills: discovery and the level-up draft (Ian, 2026-11-29)

Ian: players don't see the skill tree or what skills exist; skills appear as they gain XP; each character level deals
the 3 stat boosts and up to 3 eligible perks or feats, the player keeps 2; bias toward perks nobody has picked, then
toward perks this player hasn't seen; perks need icons; skill level passively affects related actions. Defaults set:

1. **The 3 stat boosts are the 3 attributes**, dealt every time (picked at random if attributes ever outnumber 3).
   Any 2 cards may be kept, two attributes included.
2. **Bias is a weight, not a tier:** never kept in this world 4×, never dealt to you 2×, multiplied (8× both).
   Constants in `Draft`.
3. **Feats share the draft with perks** and are dealt while you hold fewer than one per ten character levels, so
   the old pace (about ten a game) holds.
4. **Perk roots are gone from play:** a branch's first node needs only the skill level. Old saves drop roots.
5. **Buying off the flaw costs one waiting draft** (both its picks), standing for the old three perk points.
6. **Legendary and a Scribe reset refund one draft per two perks**, rounded up.
7. **Old saves:** spent points become drafts already resolved (two picks a draft, rounded up); what they took counts
   as seen.
8. **The Ledger shows only what you know:** found skills, the unlocks reached ("More comes with practice" when one
   is left), perks and feats kept or glimpsed (dealt and passed over), and a ✧ on a card nobody here has kept.
   Since 2026-12-04 (Ian: "Locked perks should be silhouetted and show what level") a found skill's page shows all its
   perks, a row per branch; one not yet dealt is a silhouette over the level it needs, its name hidden.
9. **Icons:** stand-in vanilla items at first; since 2026-12-02 every skill, perk, unlock, bonus and boon has a drawn
   icon of its own (`tools/skills/skill_icons.py`, #740) and there are no stand-ins.
10. **Passive level effects** (`skills/SkillPassives`): a fractional bonus is a chance of one more, never a
    fraction of an item. Wired: crop, log and hand-ore yield, twins, bow draw, shield wear, villager prices, the Cook's
    Table and crafting stump sparing one ingredient (never for a recipe that crafts back into it), and furniture
    value. Note for Ian: furniture value raises the home score, so it lifts the XP multiplier for every skill a
    little. The 14 still unread are #744.

## skills: asymmetry is fine, more is better (Ian, 2026-11-29)

Ian: "With the new skill system hiding skills and perks, I'm ok with asymmetry now. We can have as many skills and
perks as we want, including niche ones - in fact, I'm ok with more than less, especially for more 'comedic' effect as
long as skills have meaningful progression, perks, and passive scaling bonuses and don't impact performance."

Players never see the full list (discovery first, above), so the list no longer has to look balanced. This lifts:

1. **No fixed count and no equal areas.** "An even 30" and "ten per area" were the shape of a visible tree. The 30
   in [skills-30.md](skills-30.md) are the core, not a cap. An area may hold more skills than another.
2. **No fixed constellation shape.** A skill may have one, two, three or more branches, and a branch may be shorter
   than five. Node levels stay on the 15/30/50/70/90 steps; a branch ends in a capstone at 90 if it reaches it.
3. **Niche and comedic skills are welcome.** A skill can be small and silly (it still has to clear the bar below).
4. **Backgrounds don't need to cover every skill.** A background gives a head start in the skills it names; a niche
   skill can have none.

What every skill still needs (Ian's bar), checked before it lands:

- **Meaningful progression:** trained by a named action, and fixed unlocks at levels from 1 to 99, at least one at
  each tier (20, 45, 70) and one at 99. An action may train several skills at once (Ian, 2026-11-29: "actions can
  train multiple skills simultaneously, as long as those two skills are distinct themselves"), so a niche skill can
  share an action with a core skill. Distinct means its own verbs, perks and bonus stat: no skill is another's
  subset or rename.
- **Perks:** at least one branch, every node a verb (the skills tab's rule), none repeating another skill's node or a
  feat.
- **A passive scaling bonus:** a flat bonus row (one or two stats at 99) that `skills/SkillPassives` reads.
- **No performance cost:** a skill is data (one `exile/skills/<id>.json`), its XP comes from an event the game
  already fires (no per-tick scan per skill or per player), and its passives are read at the moment of the action.
  Adding a skill must not add work to a tick.

Defaults set:

5. **The draft is unchanged.** It deals only perks of skills you have found, at levels you have reached, so more
   skills don't thin anyone's offers; one draft per character level stays (#547's recommendation).
6. **Character XP is unchanged.** Every skill level still pays its new level in character XP, so a niche skill is a
   real way to level. Character level still caps at 100.
7. **Code follows the data.** `Skill` in `libs/exile-rules` is a closed enum of the 21; #548 makes the skill set
   come from the skill JSON so a new skill is one file, not a code change.
8. **Comedic still means a verb.** A joke skill earns its laugh from what you can do, not from numbers or text alone.
9. **The touchstone is Dungeon Crawler Carl** (Ian, 2026-11-29): narrow skills trained by doing the thing, often
   absurd, each announced when found. Our names and lines are our own; nothing is lifted from the books.
10. **Every skill gets a discovery line.** The Ledger's toast when a skill first gains XP reads one dry line in an
    announcer's voice (`"discovered"` in the skill's JSON). It is text on the discovery that already happens, so it
    adds no system. Drafts: [skills-niche.md](skills-niche.md).
11. **Ian kept all sixteen of the first wave** on question cards: Falling, Running Away, Last Legs, Bomb Squad,
    Improvised Weapons, Trapfinding, Rummaging, Vandalism, Gossip, Carousing, Eating, Napping, Firemaking, Petting,
    Swimming and Riding. Building them is #836; Helm, Pest Control and Stargazing wait on the bench, #837.
12. **Wave 2: Ian kept all fifteen** ([skills-niche-2.md](skills-niche-2.md)): the bench's Helm, Pest Control and
    Stargazing, plus Digging, Spelunking, Storm Chasing, Gliding, Getting Lost, Disguise, Photography, Licking, Waste
    Management, Hugging, Freeloading and Coaching. That makes 31 niche skills beside the 30 core. Building them is #894.
    Two hooks are new: a "made by" mark on dishes and beds (Freeloading), and sneak-use with an empty hand split by
    target (animal pets, player hugs, block licks) through `exile_keys`.
13. **Wave 3: Ian kept all fifteen** ([skills-niche-3.md](skills-niche-3.md)): Hosting, Gift Giving, Hitchhiking,
    Middle Management, Pickpocketing, Cursed, Reading, Tidying, Undertaking, Pyrotechnics, Bartering, Dodging,
    Skating, Shivering and Fasting. That makes 46 niche skills. Building them is #903. Defaults set: Pickpocketing
    works on townsfolk and hostiles, never players; Middle Management trains the employer while work still trains
    the worker; Undertaking waits on GraveStone letting a friend open a grave.
14. **Wave 4: 100+ skills, with serious ones to deepen systems** (Ian: "I'd like 100+ skills please. Feel free to
    add some more serious ones out to deepen systems"). He kept all thirty: eighteen serious
    ([skills-niche-4.md](skills-niche-4.md), #904: Hydrology, Gardening, Bushcraft, Masonry, Logistics, Caravaneering,
    Salvage, Programming, Pottery, Fermentation, Preserving, Dyeing, Property, Curating, Watchkeeping, Musicianship,
    Teaching, Cybernetics) and twelve comedic ([skills-niche-5.md](skills-niche-5.md), #905). That makes 76 niche
    skills and 106 in all. Defaults set: Teaching never adds XP or levels; Cybernetics never writes levels; Salvage
    stays apart from research teardown; Allergies' sneeze is the one new effect, kept small.

## fruit trees and grafting (Fruits Delight, 2026-11-29)

Ian chose to add a fruit-tree mod (skills call 3 above). Applied by `tools/progression/generators/food/fit_fruits_delight.py`.

1. **The mod: Fruits Delight** (NeoForge 1.21.1, LGPL). It plugs into what the pack has: Farmer's Delight's kitchen,
   Serene Seasons (each tree sets fruit in one season) and Terralith biomes. Twelve trees, three bushes, hamimelon and
   pineapple. Pam's HarvestCraft 2 Trees was the other candidate: 50 trees, all rights reserved, its own food line
   beside Farmer's Delight (rule 1). No mod on Modrinth does grafting, so grafting is ours.
2. **Grafting is the way to a fruit tree.** A fruit tree drops its rootstock's seed, never its own (a grafted tree
   doesn't come true from seed). The tree's own seed is grafted at the workbench: the scion (the tree's leaves, taken
   with shears or Silk Touch), the Dynamic Trees seed of its rootstock (its own wood's wild stock or its kin's wood, item 8; was oak, birch,
   spruce or jungle)
   and straw to bind it. A wild tree is the first scion; your own orchard gives the rest.
   Chest finds and the sniffer's durian stay as rare finds. Verb: graft.
3. **Grafting opens at Act 2, Farming 10**, not the design doc's 45: on the act table 45 is Act 7, which would keep
   orchards out of most of the game. Wild fruit is picked from Act 0, and the Orchardist branch's early nodes work on wild
   trees. `docs/handoff/design-doc/04-skills-and-perks.md` moved to match.
4. **Ian, 30 Nov 2026: Dynamic Trees everywhere, orchards too.** (Was: fruit trees are the one tree Dynamic Trees
   doesn't grow.) Each fruit tree is a Dynamic Trees species of its rootstock's family with its own leaves
   (`tools/progression/generators/nature/dt_woods/fruitsdelight.json`, #812): it grows, fells and reseeds like any tree,
   and its fruit hangs under the leaves as a Dynamic Trees fruit block (`exile_core:<fruit>_fruit`, like the apple oak's
   apples) that ripens in the tree's Serene Seasons season (`seasonal_offsets`) and is picked for Farming XP. A graft
   (`fruitsdelight:graft/*`, same inputs, Farming 10, Farming XP) makes the species' seed, `exile_core:<fruit>_seed`;
   Fruits Delight's saplings are hidden, and one found in a chest plants as the Dynamic Trees tree. Wild fruit trees
   grow in the biomes Fruits Delight named for each (`trees/exile_core/world_gen/default.json`). The same holds for
   Cultural Delights' lemon (#661) and avocado, Expanded Delight's cinnamon (its bark: felled cinnamon logs cut to
   sticks), Garnished's nut trees (#1235: nuts drop from the leaves; a planted cracked nut grows its own nut's tree) and
   Fish of Thieves' mango. Two calls made with it: **Fish of Thieves' banana stays static** (a herb on a soft stem, not
   a tree; `exile_core:banana_plants_*` places it on its tropical island and in sparse jungle, and it is in
   `#dynamictrees:feature_canceller_exclusions`), and **its mango stays its own item** beside Fruits Delight's (whether
   they merge is a ledger call). Vinery's apple and dark cherry trees were already cut and hidden: nothing to do.
5. **Its apple tree is cut** (rule 1): Dynamic Trees' apple oak is the apple tree. Its sapling, pot and leaves are hidden
   and its worldgen is off. Its apple jam and jelly stay.
6. **The durian helmet is cut** (no non-Tinkers armour). Cutting a durian gives flesh and shell, no sapling.
7. **Create Cafe's teas come back** for durian, fig, kiwi, lemon, lychee, orange, peach, persimmon and pineapple. Their
   fruit tags (`c:fruits/<fruit>`, `c:foods/<fruit>`) now hold Fruits Delight's fruit. Its blueberries join
   `c:foods/blueberry` beside Twilight Forest's and Create Stats'.
8. **Ian, 1 Dec 2026: fruit trees synergize with other trunks; no vanilla trunks; and "make a new wood for each of
   them where necessary" (#1458).** A fruit tree grows on its rootstock's wood and is grafted on its rootstock's seed.
   Where the pack has the fruit's own genus, that wood is the stock: orange on lemon, persimmon on ebony. Kiwi, a vine
   with no timber, stays on maple. Every other fruit has its own Exile Wilderness wood, a whole family like the
   redwood's (log to chest boat, crate, crafting stump, Every Compat's sets): pear, peach, hawthorn (the hawberry),
   lychee, mango, mangosteen, durian, bayberry and fig. Each wood's Dynamic Trees family grows a wild stock ("Wild
   Pear": the fruit's leaves, no fruit) from its own seed; the fruit tree drops that seed, so a wild fruit tree gives
   both the scion and the stock, and an orchard is also a woodlot. Fish of Thieves' island mango grows on mango wood.
   The Twilight Forest's red and brown canopy mushrooms grow on the mushgloom's stem, not vanilla's. All the fruit trees
   take the orchard shape (Dynamic Trees' apple oak codes). Woods: `tools/wood/gen_woods.py` (WoodSet in Exile
   Wilderness); trees: `dt_woods/fruit_woods.json`; grafts: `fit_fruits_delight.py`'s TREES and the graft recipes.
8. **Orchardist branch** (`perk-trees-30.md`): Tree Sense, Shake the Tree, Smudge Pots, Topworking, Twin Graft. Windbreak
   is cut (no storm strips fruit), and so is Heritage Tree (grafting already grows true).
9. **Picking trains Farming; grafting is a Farming craft** (#696). Fruit picked from leaves and ripe bushes pays Farming
   XP the way breaking a ripe crop does: `"use"` entries in `exile/skill_xp/fruitsdelight.json`. A graft needs
   Farming 10 at the workbench and trains Farming, not Construction. This is Core's new opt-in table
   `exile/recipe_skills`. Ledger levels elsewhere stay descriptive; whether to enforce them pack-wide is Ian's call
   (#803).
10. **One cranberry** (rule 1, #696). Fruits Delight's cranberry, bush and crate merge into Expanded Delight's
    cranberries, cranberry plant and bag. Fruits Delight's cranberry dishes read `c:foods/fruits/cranberry`, which now
    holds Expanded Delight's berry, so they stay.
11. **Climate bands** (#21, #696). Each Fruits Delight plant's band is its own biome group (warm, hot-humid, cold,
    desert, beach) plus its season. It is noted on its ledger row for #21's crop-climate layer to read; no new format
    is invented before that layer exists.

## acts 5-9 kits (#533)

The Acts 5 to 9 kits (`docs/inspiration/2026-11-29-acts-5-9-in-full.md`) held to the rules on 2026-11-29. The full
call table is that doc's "Settled against the rules"; these are the ones that change a system. All are proposals not
yet built, so nothing in the ledger changes.

1. **Station steps per act are cut** (rule 11). An upgrade bought with the act's core uses a material as the act's
   gate. Acts gate by skill level and boss already. Default applied: no Cinderite anvil, star-fed Forge, platinum
   anvil or sealed Workbench.
2. **The lava exchanger is cut** (rules 1 and 5). Heated already comes from the coal-fired burner (create-core call 1),
   and fuel-free heat waits for Act 7. Hot-spring cooking is cut for the same reason.
3. **The echo relay is cut** (rule 1). Create's Redstone Link carries a signal without wire from Act 4. Echo keeps one
   verb: sensing at range (the sculk radar, the theodolite).
4. **Proposed mobs merge into what exists.** The six hangar-crew automatons become the Act 9 bosses' own adds (darning
   mites, spotter kites, lay-brothers), which also fill the hangar musters; cairn-keepers become Commons townsfolk of
   the Hollowed culture (coin trades only, rule 8); slaglings are cut (the Slag Regent has no adds on purpose).
5. **One structure per job.** Archive vaults merge into the Cast Lock vaults; cairn shrines into the Hollowed Hall;
   the two Starwatch observatories are one design; the Moon's relay masts are the relay pylon wayside kind.
6. **No second way to do a job.** Hydroponics merges into greenhouses that are sealed rooms; canning into the food
   family's space ration (a tin is `group: preserved`); the air bladder is cut (the space helmet); the meteor compass
   is cut (a fresh crater gets a map record); storm glass, its ring and cinder spurs are cut (no new verb).
7. **The two fish moves are withdrawn.** Tide's waters open by Fishing level, not by fish, so lava fish stay at the
   lava water's gate (Act 8) and void fish at the Abyssal node's (Act 10).

## towns and trade

1. **Fuzs' Trading Post: keep. Its one verb: trade with the whole square at once.** Ruled by Ian, 2026-11-29. It adds
   no prices or goods of its own. It reaches what already trades: Commons shopkeepers (`world/TownShop`) and Legends'
   road peddlers, paid in pack coins from the purse, with no XP and no emeralds (rule 8). Our own `exile_commons:trade_post`
   keeps its separate verb, selling piped-in goods to the town, and is shown as the **Export Post** (Ian) so the names
   don't collide.
2. **Shopkeepers deal in their trade's goods only.** A worker sells their trade's product and buys its inputs at the
   town market's prices. A town too small for a good doesn't trade it (finite early), and hostility or an unmet gate
   sells the shop out. Default applied. Lot sizes (about 32 copper, or ten silver for goods over a silver each) and the
   16-lot visit cap are balance numbers, not calls. Seven commodities have no item tag yet, so their trades sell nothing (#593).

1. **Rustic Delight keeps its bell peppers, pancakes and cheesecakes, and turns off its coffee, cotton and calamari**
   (rule 1). Create Cafe owns coffee, and HerbalBrews brews it too. Cotton only made string, paper and canvas, and
   each of those already has its own way. Squid already drop calamari through Alex's Mobs Continued Delight.
   Villager and wandering trader trades are off (rule 8), and so are its potions (no brewing stand).
   `pack/config/rusticdelight-common.toml`. Option: bring cotton back if a later system needs a farmed fibre with a
   verb of its own. Its ledger and food rows come from
   `tools/progression/generators/food/fit_rusticdelight.py` (#605).
2. **Healing Campfire is the camp's rest verb:** regeneration I within 6 blocks of a *lit* campfire (shipped: 16).
   It heals passive mobs as well. Exile Core's campfires burn their fuel down and go out in rain, so the fuel is
   what the healing costs. Soul campfires work the same way. `pack/config/serilum/healingcampfire.json`.
3. **Crops Love Rain is kept as shipped:** crops under open rain get extra growth ticks. It is the "wet" side of the
   planned per-crop rainfall bands (#21). Revisit when those bands land, so that rain growth and irrigation (#475)
   don't stack past the band.
4. **Scholar is kept as shipped.** It adds no items or recipes, only the book screens, book dyeing, and mobs that now
   and then carry or drop a book. Its verb is writing and reading books. The guide books are untouched (the Ledger
   replaces those).
5. **Rustic Delight sits at Act 1, in the kitchen, with Cooking 5** (10 for its placed feasts and stacks). Its wild
   peppers grow only in jungles (Settling and Frontier rings), so all three pepper crops get the climate band "hot and
   wet" until #21 gives crops a band in data. Each dish has its own numbers (no template rows, #747). The placed feasts
   carry a table effect: the medleys Warm Belly, the rice roll royale Taut Line, and each pancake stack and cheesecake
   its own. Defaults (rule 10).
6. **The cooking pot is the one way to make Rustic's pancake stacks and pepper soup** (rule 1). The crafting-grid
   copies of the five pancake stacks and the soup are off, and so is its fried egg from cooking oil (Farmer's Delight
   already fries eggs). Pepper dyes stay, like every other plant dye.

## mods added 2026-11-29 (WATUT, Macaw's, Cull Leaves, Crafting Tweaks, Double Doors, Immersive Melodies, Ocean's Delight, Explorify, MVS)

Ian asked for each of these by name; the calls below settle how they fit the rules. Defaults are applied.

1. **Connected textures are Athena's, not Continuity's.** Continuity has no native NeoForge build (its NeoForge jar is
   the Fabric mod wrapped for Sinytra Connector). Ian chose Athena, already in for Oritech and Chipped: our blocks get
   `athena:ctm` blockstates, and OptiFine-format resource packs won't connect.
2. **One leaf culler: Cull Leaves.** More Culling stays for item frames, paintings, signs, rain and beacon beams, with
   its leaves mode at `DEFAULT` (vanilla), so the two never cull the same faces (rule 1).
3. **One way to open double doors: Double Doors.** Quark's "Double Door Opening" tweak is off (`quark-common.toml`,
   quark ledger row).
4. **Immersive Melodies plays the Bard's songs; Tinkers still builds the instruments.** Rule 6 and combat-classes.md
   ("every instrument is a Tinkers build") hold. Its trumpet and lute are `hook` rows that stand in for the Exile
   Tinkers Brass horn and Lute (#542); the other nine instruments are gated voices of the same two verbs (calls,
   held songs). Nothing is Act 0: Ian cut the Hide drum so Performance starts at Act 1. Metals by role: brass for
   calls (brass is the instrument metal), steel strings for held songs. **Ian's call, open:** what the nine extra
   voices become once the horn and lute exist (#576).
5. **Ocean's Delight is the sea's kitchen.** Kept, verb: cooking the catch. Act 1 at the kitchen like Farmer's
   Delight; fugu needs Cooking 15 (a poisonous fish prepared); guardian dishes are Act 5 (guardians live only at ocean
   monuments) and the Elder Guardian's are its Act 5 trophy feast (Warm Belly). Nutrition in
   `exile/foods/oceansdelight.json`.
6. **Kept with one verb each:** WATUT (see what other players are doing), Crafting Tweaks (rearrange a crafting grid;
   bought cells must stay locked, #571), Explorify and Moog's Voyager Structures (places to find; spacing and overlap
   with the other structure mods is #569). The ten Macaw's mods are settled in the decor ledger (#570).

## mods added 2026-11-29: Magnum Torch, Additional Structures, Flerovium and the EMI plugins (#588, #589)

Ian asked for Magnum Torch, Additional Structures, Flerovium, EMI Discovery and the EMI plugins that suit the pack. Defaults are applied in `ledger/fauna.csv`, `ledger/bosses.csv`, `datapacks/exile-progression/data/magnumtorch/` and `pack/config/magnumtorch-server.toml`.

1. **Magnum Torch next to the hunt trophy's ward.** Both keep spawns out: the trophy (#299) wards one hunted species
   inside a town's 96 blocks, the torch every natural monster within 64 blocks anywhere. Options: (a) keep both, the
   torch for outposts, mines and homesteads, the trophy for towns and the wild a player has hunted; (b) the torch works
   only outside a settlement (a Commons hook), so towns stay the trophy's; (c) cut the torch, the trophy is the one
   ward. **Ruled by Ian, 2026-11-29: "The Magnum Torch should be very late tier".** Both stay; the torch comes at
   Act 9 (Second wave), long after trophies have warded the towns, as the late answer for a whole base.
2. **One torch, not three.** The emerald torch (animals) is cut: no emeralds (rule 8), and stopping animal spawns works
   against Husbandry and the wild. The amethyst torch (squid and fish) is cut: nothing needs it, and aquatic mobs feed
   Tide and the bestiary. Both name the trophy ward as their replacement.
3. **The ward torch's recipe and act.** Act 9 at the Arcana bench, Arcana 65 (Ian's ruling in 1). Prometheum crowns
   it (its role is non-locality: the ward acts across the whole area), over silver (mirrors and wards) and gold (the
   sigil) round a log. Diamond leaves the recipe (its role is precise cuts). The name stays Diamond Magnum Torch until a lang override is worth it.
4. **What the torch blocks.** Natural spawns only: patrols (the Hollowed) and structure spawns (portal piglins) are
   taken off its defaults, so the Hollow Star's servants still walk, as with the trophy ward. Our invasions, boss
   summons and Frontier events don't spawn as natural, so it can't stop them (to see in the boot after the wave, #632).
5. **EMI Discovery, as it comes** (reversed 2 Dec, #1758: the Ledger keeps what is met). EMI shows an item once a player has held it, and recipes made only from known items.
   No pre-discovered list and no advancement unlocks: what a player holds already follows the acts, and Act 0's
   knapping and stump recipes show as soon as a stick and a flint are picked up. Blackout mode off (unknown items stay
   hidden, not silhouetted). Options for later: silhouettes as a tease of what an act holds; act advancements
   unlocking a tier's items.
6. **The EMI plugins are views** (reversed 2 Dec, #1758: the Ledger shows these). EMI Loot, EMI Ores, EMIffect, Universal Enchantment Info, EMI Professions, Extra Mod
   Integrations, Let's Do EMI Compat, EMI: Create Schematics, EMI For Create Stock and EMI Patternizer add no content,
   so they need no ledger rows. Each shows one thing EMI didn't: drops, ore heights, effects, enchantments,
   workstations, other mods' recipes, Let's Do recipes, schematics, the Stock Keeper's requests, AE2 patterns. Left
   out: EMI Enchanting (UEI does it), JEI/REI/EMI WorldGen (EMI Ores does it), EMI++ and Reliable EMI (both rework
   EMI's screen), EMILink and EMI Trades Reborn (few users), Distraction Free Recipes.
7. **Additional Structures.** Kept as structures: it ships no loot tables of its own, so its chests roll the vanilla
   tables the progression pack already remaps. The Lens tour, spacing, adopted names and ring placement are #589.
8. **Flerovium.** Kept on trial, client only: a renderer, no content.

## mods added 2026-11-29: Vinery, Trek, Alex's Caves and the Alex's Delight bridges (#572-#575)

Ian chose each fit on a question card (lean Vinery, Trek on trial with villages off, Alex's Caves on the depths plan,
both Delight bridges). The calls below are the defaults applied; any of them can be reversed.

**Reconciled with origin's weave (2026-11-29, #746).** Two sessions fitted these mods in parallel. The merge keeps
origin's fit wherever both wrote one: Alex's Caves by depth (Primordial 2, Magnetic 3, Abyssal 4, Candy 5, Forlorn 6,
Toxic 8; `generators/depths/gen_alexscaves.py`), Vinery in the food family (`generators/food/build_food_delights.py`;
the brewing family's `gen_vinery.py` is retired), the two Delight bridges in the food family, and Species' rows
(the gear rulings of #643). From this list it keeps what origin lacked: wine ages only in storage
(`ageOnlyInStorage`), the barrel trains Cooking (`VineryBarrelMixin`, `kitchen/vessels`), and the straw hat's
tooltips show for everyone. Points 5 and 8 below are superseded by origin's acts where they differ.

1. **Vinery: one verb, aging.** Brewin' and Chewin's keg stays the one fermenter. Vinery's fermentation barrel makes
   only wine, and wine ages only in storage (`ageOnlyInStorage = true`): racks and the wine box, faster underground or
   roofed. That cellar is its signature. The barrel takes iron hoops like the keg (material roles), and when a wine
   finishes it trains its brewer's Cooking (`VineryBarrelMixin`, the `kitchen/vessels` tag). Stomping in the grapevine
   pot gives no XP of its own: the wine it leads to does.
2. **Vinery: one mod per job.** Mead merges into the keg's mead and cider into Garnished's cider. The apple press, apple
   juice and apple wine are cut. Vinery's apple and dark cherry trees are off (Dynamic Trees owns trees), so the dark
   cherry wood family, its furniture, cherries and the five wines made from cherries or apple wine are hidden. Winemaker armour and
   the straw hat are cut for Tinkers, and the tooltips the hat gated show for everyone. The wandering winemaker never
   spawns, and the winemaker villager becomes a Commons cook (with no emerald trades). Kept: grapes by biome (summer
   and autumn crops in Serene Seasons), stems and lattices, the pot, the barrel, 18 wines, racks, and decor in the
   furniture catalogue. Wines are bottles, not fluids, because the age is stored on the bottle. Chorus wine is Act 7
   and Cristel Act 4, by their inputs.
3. **Vinery's wine effects stay** for now. They are drink buffs that grow with age, not flasks. If the alchemy family
   finds an effect that a flask already gives, that wine merges into the flask.
4. **Trek: villages off, loot held to the acts.** exile-world's `minecraft:villages` structure set lists only vanilla's
   villages, and as a world data pack it loads above Trek's copy, so Trek's village/* structures never place (in dev,
   where Exile Lens carries exile-world as mod resources, the order is the mod order: check it on the tour). Trek's 100
   other chest tables go through the bosses loot rules: Act 1, rare Act 2, very rare Act 3, Nether Act 4, End Act 7.
   Its edits to outposts, strongholds, end cities and monster rooms stay for the trial. Check strongholds against
   YUNG's Better Strongholds and the monster rooms against Better Dungeons on the tour (#573).
5. **Alex's Caves: act by cave.** Magnetic, Primordial and Candy are Act 2, Abyssal Chasm Act 4, Toxic Caves Act 5 and
   Forlorn Hollows Act 6. Each cave's chests and mobs drop that act's materials (59 tables). Bosses sit at their
   cave's act: Luxtructosaurus 2, Hullbreaker 4, Tremorzilla 5, Forsaken 6. Their bands are the bosses family's (#574).
6. **Alex's Caves: gear is Tinkers.** Its 24 weapons and armour pieces are cut, each with the verb a Tinkers modifier
   could carry on, and diving gear goes to Create's. The hazmat suit is a `hook`: it stays until a Tinkers hazmat
   modifier lands, because the Toxic Caves need radiation protection today (never leave a hole).
7. **Alex's Caves: no craters.** Nukes and Tremorzilla's beam break no blocks and drop nothing. Loot has no
   enchantments (Apotheosis owns enchanting), and cabin maps aren't sold (townsfolk and merchants trade). There is one
   uranium already: Alex's Caves tags its uranium `c:`, and Almost Unified folds it onto the pack's item. The
   Toxic Caves' radrock uranium ore is the cave's own place, not a second ore table.
8. **The Delight bridges are kept.** Neither uses an item the ledger cuts. Their foods get rows by kind (raw cut,
   cooked, dish, jerky, sweet, fruit, set to the vanilla reference foods), not balanced one by one.

## mods added 2026-11-29: Woodworks, Stack Refill, Perception, Effect Timer Plus (#608)

Added at Ian's request on 2026-11-29 and fitted under the wire-in pass (AGENTS.md, "Boot tests paused"). Defaults
applied; the boot check is deferred to #632.

1. **Woodworks is dropped** (Ian, 2026-11-29). Fitted under rule 1 and the looks rule (#615), almost every piece
   duplicated one the pack already settled: the sawmill (the carpentry bench shapes wood), wooden chests (as Quark's
   variant chests, #16), ladders and bookshelves (Quark's), beehives (Friends & Foes'), leaf piles (Quark's leaf
   carpets). Only boards and wooden chiseled bookshelves were left, as Chipped looks, and Ian chose to drop the mod
   rather than keep two looks.
2. **Stack Refill is kept as shipped.** Its verb is refilling the hand from the inventory when the last item of a stack
   is used. Quark's Automatic Tool Restock is already off, so it is the one refill.
3. **Perception is kept for its trails and shake; its chromatic aberration is off** (client only; Ian, 2 Dec 2026, #1738:
   "Explosions appear to black out my screen"). It adds projectile and entity trails and a directional shake from loud
   sounds. It has no items. Its colour fringe ran through OctoLib's post chain, which blends with the framebuffer's
   alpha: the game clears that to 0, so the screen darkened to black for the half second an explosion's fringe lasts
   (dragon, warden, wither and sculk shrieker sounds too). `pack/config/perception.yaml` turns that module off
   (`enabledChromaticAberrationModule`); OctoLib's shader is not patched, as the pack kept Perception for the other two.
   Its fps cost goes into the #36 budget. The shake is at half strength for everyone (no setting of its own), and Bravery
   takes off more (below).
4. **Effect Timer Plus is kept as shipped** (client only). It adds a countdown and strength on status effect icons
   and nothing else. Its look against the UI kit is checked with the other HUD pieces (#592).

## mods added 2026-11-29: Expanded Delight, Kaleidoscope Cookery, Simple Hats, Ribbits, The Lost Castle, More Mob Variants, TrashSlot (#590-#592)

Added at Ian's request on 2026-11-29 and fitted under the wire-in pass. Generators:
`tools/progression/generators/food/fit_kitchen_mods.py` (food ledger rows and data pack) and
`tools/progression/generators/bosses/fit_structure_mods.py` (loot and placement). Boot check deferred to #632.

1. **Expanded Delight keeps its crops, cinnamon wood, juicer and casks.** The juicer is the juice verb (fruit and
   sugar pressed into a bottle; it already replaces Farmer's Delight's pot melon juice), and the casks are the cheese
   verb (milk ages into a wheel). Those fill the food family's gaps: berry juice and jam, goat milk, cheese. Its salt
   merges into ChemLib sodium chloride, so rock salt is the pack's first salt (crushed with a Tinkers pickaxe on the
   cutting board), before Garnished's Act 3 chain. Its crushing mallet is cut (rule 6), its sweet roll is Create's,
   and its salted hand dough is off (Create dough is the one dough).
2. **Kaleidoscope Cookery keeps its in-world cookware for its own dishes.** The wok (stir-fry with oil and the
   kitchen shovel), stockpot, steamer, teapot and rice bowls run on any Farmer's Delight heat source. Its stove,
   millstone and chopping board are cut for FD's stove, Create's millstone and FD's cutting board. Its 14 cuts move
   to the cutting board, and its flour and oil move to Create milling. Its rice, tomato, lettuce, chili, flour, dough,
   fried egg, cooked rice and straw bale merge into the pack's own versions, and the tags that only it filled now
   hold the pack's item. Its knives, sickle, farmer clothes and straw hats are cut (rule 6), its trash can goes for
   TrashSlot, its scarecrow for Farm & Charm's, and its kitchen shelf (it needs the cut dispenser) for Handcrafted's
   shelves. 269 station recipes are off: the ones that only repeat another
   station's job. That covers the wok cooking vanilla meat, the millstone grinding ores, gems, emeralds and dyes, and
   the drying tray turning mud into clay or dyeing concrete.
3. **One wok: Kaleidoscope's or Wok & Bowl's.** Both add a wok and a stir-fry cuisine. Options: (a) Kaleidoscope's
   in-world wok, with Wok & Bowl's dishes folded in or cut in #579; (b) Wok & Bowl's. Recommend (a): Kaleidoscope's
   wok is cooked in the world, not in a menu (rule 4), and has about 200 recipes. **Decided (Ian, 29 Nov 2026): (a),
   Kaleidoscope's wok.** Wok & Bowl's wok and stir-fry dishes are cut or folded in by its pass (#579).
4. **One cheese: Expanded Delight's casks, Meadow's wheels or Brewin' and Chewin's wheels.** Options: keep the cask
   (milk ages in a cask), keep Meadow's cheese forms, or keep Brewin' and Chewin's ripening wheels. Recommend the cask:
   it is the only one with no menu, and it already makes goat cheese. **Decided (Ian, 29 Nov 2026): the casks.** Meadow's
   and Brewin' and Chewin's cheeses merge into the cask's in their own passes (#579 for Meadow).
5. **The Lost Castle is the End's herald.** It stands only in the Outlands ring (Act 7): amethyst canyon (guaranteed
   there), cloud forest, haze mountain, mirage isles, glacial chasm and alpha islands. It spawns 160 chunks apart (the
   mod ships 300). Its chests lose vanilla gear and XP bottles, and the emerald becomes gold coins. Its throne and
   treasure chests gain Eyes of Ender and pearls. Option: give it an Act 8 key instead, if the End's opening should
   need one.
6. **Ribbits keep their swamp villages (Act 1).** Their chests are rewritten for Act 1. The Ribbit is *Ranidomus
   cantor*. Their trades are hard-coded in Java, for amethyst shards plus enchanted gear, so they need an Exile
   Commons hook to turn them into coin trades (the ledger row is `hook`, #591). Until the hook lands they trade as
   shipped.
7. **Simple Hats, More Mob Variants and TrashSlot are kept as shipped.** Hats are vanity in their own Curios slot,
   not the accessory pool. The variants are coats on vanilla mobs, with no new entities. TrashSlot does the delete
   job of the cut Trash Cans. More Mob Variants was then set aside (#631): it stops the dedicated server at load.

## goety and the 2026-11-29 adds: Goety, Eternal Nether, Weapon Master, Explosive Enhancement, Jump Over Fences (#645-#647, #669, #670)

Ruled by Ian, 2026-11-29 (question cards): calls 1, 3 and 9 below.

1. **Goety keeps its spells (Ian: "Keep its spells too").** All 127 foci stay. Goety is magic's fourth cast mode, a
   focus in the Dark Wand, beside Iron's named spells, Ars' composed spells and Neo Vitae's held sigils. Each focus
   opens at its ritual's act. The flight focus waits for Act 9. The 25 summon and command foci train Summoning, the
   rest Channeling. Still cut: staffs, robes, gear, accessories, witch brewing, enchanting and locating rituals, the
   broom (families/goety.md). Open: where Goety's spells and Iron's overlap (fireball, lightning, blizzard), the two
   are kept, one cast from a focus and one from a scroll or tome. Balance them in play.
2. **Iron's Raise Dead stays beside Goety.** It is a scroll that summons for one fight (Act 4, from the Lich), while
   Goety's servants stay. Default: keep both.
3. **The lich form is a reward (Ian: "it's a worthy reward ... food doesn't matter ... it should also remove other
   human needs too").** The Potion of Transformation stays at Act 8. A lich has no hunger, thirst, continence, sleep or
   temperature needs, and its multiplier comes from the home score alone (Exile Core hook #669).
4. **Villagers are never ritual fodder.** Goety's villager and trader conversions are cut, because villagers are
   Exile Commons townsfolk. Default applied.
5. **The Apostle comes after the Wither.** The sabbath ritual takes a Nether Star instead of a netherite ingot, so
   Goety's top boss is a rung-7 side boss. Default applied.
6. **The dark altar keeps living rituals only.** Its crafting rituals move to Ars' apparatus (#646). Default: hook.
7. **Goety's structures by ring.** The dark ones (crypts, graveyards, keeps, manors) are in the Hardlands (Acts 5-6)
   and the small ones (spider den, mangrove tower, blighted shack) in the Frontier. Natural spawns are off. Default
   applied; tuned in the #569 tour.
8. **Bygone Nether is Eternal Nether.** Bygone Nether has no 1.21.1 build, and Eternal Nether is its maintained
   continuation. Bygone's fortress (Bygone Fortress Plus) against YUNG's Better Nether Fortresses: Ian answered
   "intersect", then picked "Bygone mobs in YUNG's": Bygone Fortress Plus has no 1.21.1 build, so YUNG's keeps the
   fortress layout and Eternal Nether's Wither Skeleton Knights (weight 4) and Wex (3) join its monster pool, with
   wither skeletons thinned from 8 to 5 (`data/betterfortresses/worldgen/structure/fortress.json`).
9. **The fence hop is earned through Agility (Ian).** Jump Over Fences stays, and an Exile Core hook (#670) gates the
   hop by Agility level (default 10, `AgilityConfig.fenceHopLevel`; in, a client mixin on its `onJump`). Weapon Master and Explosive Enhancement are kept
   as shipped. Weapon Master's banner and back slots are checked at the boot (#647).
10. **Goety's crafting rituals are apparatus recipes; storm foci stay at the altar (#646, call 6 applied).** 130
    `goety:craft` rituals are enchanting apparatus recipes: the activation item is the reagent, the ingredients are
    the pedestal items, and souls become Source one for one (soul cost per second times the duration). The apparatus
    has no place rule, so for each craft type bound to a place: Nether and End rituals move, because their recipes
    already name something from there (the magma bomb focus takes a magma cream, the end walk focus a chorus fruit);
    deep rituals move, because they already name the sea; the five storm foci stay at the altar, because the
    thunderstorm is their ingredient. Sky, frost, overgrown and geoturgy accept blocks around the altar instead of a
    place, so they move as they are. The lich potion stays too (it sacrifices a mob). Goety's research no longer
    gates the 28 moved rituals that asked for it: their act and ingredients do, and the scrolls still gate the
    altar's summon and convert rituals. Defaults applied; the table is in families/goety.md.

## The 2026-11-29 wave: Paragliders, Immersive Weathering, Autumnity, Cultural Delights

Ruled by Ian, 2026-11-29: **Paragliders is the one glider** from Act 0; the Create Ornithopter Glider left the pack.
**Euphonium** is ported natively to replace AmbientSounds (#612), not run through Sinytra Connector. The family notes
(`families/vehicles.md`, `weathering.md`, `nature.md`, `food.md`) hold the reasoning; defaults applied:

1. **One stamina wheel** (vehicles). Exile Core's meter is the wheel; Paraglider and ParCool spend from it at a 0.1
   scale (a full bar glides about 16 s). Once empty, gliding waits for a full bar. Stamina Vessels, elixirs and
   the Horned Statue (emerald bargains, rule 8) are cut; Paraglider no longer charges running and swimming.
2. **Heart Containers kept** at Paraglider's cap of 10 extra hearts, from Spirit Orbs at Wayside Statues (#653).
   A second heart source beside Vitality and food variety; a cap of 5 is the alternative.
3. **Updrafts**: every heat source in the pack and any upward encased fan while it spins (#970); lava lifts 4 blocks so
   lava seas can't be flown. Spirit Orbs: YUNG's 25%, Dungeons and Taverns and Mowzie's 50%, the Sunken Foundry vault
   always, act and Twilight bosses 4 (one heart).
4. **Weathering reaches only one-state blocks** until #648; rates follow IW's own. IW's lava-and-water stone generators
   and lightning conversions are off (rule 5). The Exile Tinkers bark strip is the one bark (#652); mulch is Garnished's.
5. **Leaf piles**: IW's are the one fallen-leaf layer (Quark's leaf carpets off); Autumnity keeps its four coloured maple
   piles (Woodworks, briefly in the pack, left it on #608).
6. **Autumnity in the Settling ring** (Act 1), maple as a full wood family, maples kept out of vanilla forests.
   Its turkey, snail and pancake are cut for Hybrid Birds, Naturalist and Supplementaries; with the Let's Do mods and
   Spawn now in, all three get one owner in #657 (Autumnity's slice-by-slice roast turkey is Ian's call there).
   Settled (#657): the live turkey is Hybrid Birds' (WilderNature's and Naturalist's no longer spawn), Autumnity's
   placed roast is the dish (Ian); the snail is Spawn's (Autumnity's and Critters' cut for it, Naturalist's spawn
   off since the Spawn pass); the pancake is Supplementaries' (Let's Do Bakery's and Farm & Charm's oat pancake
   merge into it). Rustic Delight's flavoured pot pancakes stay their own dish.
7. **Cultural Delights**: a crop another mod grows goes to the copy with the most pack recipes (corn and butter to
   Farm & Charm, cheese to Brewin' and Chewin'); the Brewin' and Chewin' keg is the one fermenter (CD's vat cut, its
   14 aging recipes moved to the keg); CD's oven bakes only its own dishes (its copies of Farmer's Delight, Brewin' and
   Create bakes are off, and the seven FD recipes and vanilla's stews, fermented spider eye and squid loot it overrode
   are restored); its drinks stay bottles until #659.
8. **Foul Taste is half cosmetic** (#658). Eating when full works under Core's calories (nutrients and variety still
   land); the extra hunger it adds to the next meal is overwritten by Core's gauge. Default applied: no calorie bonus
   (lean). The other way: a Core hook adding half the next meal's calories again while Foul Taste is on. The autumn
   crocus is colchicine on the Alchemy map, a southward poison bending toward the oil map's bane.
9. **Glider gusts** (#654). A perked glider gets a gust every half second: a quarter of the wind's speed for each tick
   since the last, capped at 0.45 blocks a tick across the ground (a strong front carries you, a breeze nudges you).
   Tune `GliderGusts.SHARE` and `TOP_SPEED` in Exile Core's `compat/movement`.

## new mods, 2026-11-29: Abridged, Barbeque's Delight, Crabber's Delight, Dusty Decorations (#595, #596, #597, #600)

Ian asked for these four; the calls below were made against the rules and are applied in the ledger and data pack.

1. **Abridged replaces YUNG's Bridges** (Ian: "Yes, replace it"): one bridge family. Its two chests are rewritten to the
   act (pillager bridge Act 1, badlands mining bridge Act 3) by `tools/progression/rewrite_loot.py`. Tectonic placement
   is checked in the #632 boot.
2. **One grill: Barbeque's Delight's**, an Act 1 kitchen station (`exile:kitchen` = Farmer's Delight's stations, the
   Cook's Table and the grill). Verb: skewers grilled in the world. Let's Do Camping's grill folds into it (#584). Its
   six seasonings and sauces are hidden: no recipe ships, and their only job is a mob effect Core strips (#84).
3. **Crabber's crab is cut**: one animal, one mod. Its spawns are off by data and config; its crab item, legs, barrel and
   chum are cut, and its dishes take Quark's crab legs through the seafood tags. Quark against Friends & Foes for the
   crab itself is #515. The crab claw (reach) and coconut helmet are gear: cut (rule 6); reach is offered to the gear
   family as a Tinkers modifier.
4. **The crab trap keeps one job: shellfish by bait** (clawster, shrimp, clam), which Tide doesn't catch. An empty trap
   catches nothing; free copper, cans, rope and fish bones are out of its tables. Lures, fishing line, tackle box,
   worms and fishing spots are cut or off: Tide is the one fishing engine. Crabber's own fish cuts (cod, salmon,
   pufferfish) are off as Farmer's Delight's and Ocean's Delight's duplicates; squid tentacles and fugu stay Ocean's
   Delight's.
5. **Palm wood is Crabber's** (a new Act 0 wood on beaches; Every Compat gives it its sets). Let's Do Beachparty's palm,
   coconut and seashells are the duplicate (#583, #584). Crabber's notes, message bottles and conch are cut (the
   writable book; luck as text adds nothing); its fish plaque is cut for Tide's fish display. Its pearls are cut for
   Critters and Companions' (otters own pearls); its sea clam stays as food with no pearl.
6. **Dusty Decorations: one job, one recipe.** 94 pieces became Chipped looks of a base the pack already crafts
   (cushions of wool, large shelves of Handcrafted's shelf, banisters of Macaw's railing, paper lanterns of the paper
   lamp, produce barrels and baskets of the crop crate, wallpapers of the sailor wallpaper, and pairs such as rusted
   anchor of anchor). Groups are in `generators/decor/looks.json`. Its rope, books, honey jar, cutting boards, pans and
   pot are hidden for Supplementaries' and Farmer's Delight's. Its copper nugget merges into Create's.
7. **Dusty's gold coin piles are cut**: gold nuggets pressed into coin piles and back is a coin route (coins can't be
   made). Kept as its own verbs: corrugated metal that rusts, copper lamps that weather, seaglass beachcombing (the only
   glass found, not smelted), marine fossils, quoins, the cash register (a shop till) and the Nautilus Golem (a
   player-built sea guard, Act 1). Seastone has no recipe or worldgen upstream: hidden as creative-only.
8. **The Nautilus Golem joins the golem automata** (Ian: "Bring it into the functional golems pane"). Its verb is guard
   at sea: it follows boats as its mod has it, and a charged Resonance cell makes it a guard toward town Safety (the
   `automata/guard` tag), so a harbour can be guarded from the water. Its cell isn't drawn on its GeckoLib model yet (#676).
9. **Convenient Decor is left out** (Ian): Fabric only, All Rights Reserved, no port (#601).

## aether (#633-#636)

1. **Zanite's verb.** Drafted as Plunge (a falling hit), but the warhammer's Smash already is the falling hit. **Applied:
   Cling**, a piton: use a zanite tool on a block while falling and it bites in, stopping the fall. The Aether's hazard is
   falling off islands, and no other material catches you. **Ian kept Cling (2026-11-29).**
2. **Ambrosium's verb.** Drafted as Alchemy's healing salt, but salts turn the recipe map by an angle, so a healing salt
   would be a number. **Applied: the light that burns in the Aether** (its torches stay lit where every flame is snuffed)
   and the Incubator's fuel, both the Aether's own. No code.
3. **Golden amber.** Drafted as seals that stop spoilage, which is beeswax's job (Spoilage SEALED). **Applied: kept as
   the Aether's wax**, the sealed finish at the Alchemy bench beside beeswax (`alchemy_finishes/aether.json`). Its only
   other use, golden darts, is cut. **Ian kept it as the Aether's wax (2026-11-29)**, which settles C11.
4. **Icestone's verb.** Drafted as the placed cold source, which ice and packed ice already are (`room_cold`). **Applied:
   freezes the fluids beside it**, water to ice and lava to obsidian (the Aether's own, kept), and it joins `room_cold`.
5. **Boss plans** (`docs/bosses/aether-side-bosses.md`, #635). **Ian, 2026-11-29: all seven get the (b) rework**, the
   three dungeon bosses as mixins and the four Keepers as our own entities over vanilla rigs. Build order: the Valkyrie
   Queen with Core's `ParryWindow` (#731), the Slider (#732), the four Keepers (#734), the Sun Spirit last (#733). Drops:
   #739.
6. **The Keepers split** (Ian, 2026-11-29): Winds and Tides wake at Act 6, Suns and the Meridian at Act 7, each pair on
   its own Hours, instead of all four at once on one summit (a structure edit, #734).

## mods added 2026-11-29: Species and Animal Feeding Trough (#578)

1. **The one trough.** Animal Feeding Trough (Ian asked for it) met two earlier calls: Quark's trough and
   Supplementaries' fodder were cut as "a free farm", and Farm & Charm already has a feeding trough (rule 1).
   **Decided (Ian, 29 Nov 2026): keep it, gated by Husbandry.** It is the one trough: livestock feed themselves from a
   stocked trough, so a pen breeds while you work, and the feed is still finite crops. Applied: Act 1, carpentry bench,
   Farming 10 until the Husbandry skill lands (#540) and takes the gate; Farm & Charm's feeding trough recipe is off
   (its water trough stays). The Quark and Supplementaries cuts stand (one trough, not three).
2. **Species' gear and items** are settled in the fauna family's wave 3 (`tools/progression/generators/fauna/fauna_wave3.py`):
   Crankbow, Harpoon, Ricoshield and Spectralibur cut to Tinkers (their verbs carried by the quick-charge, grapple and
   reflecting modifiers), the Wicked Mask kept as a disguise, not armour. Its 20 mobs carry Systema names
   (`tools/bestiary/species.csv`).
## mods added 2026-11-29: Ube's Delight, Miner's Delight, Incubation (#598, #599)

Ian asked for all three ("Ube's Delight plz", "AND Miner's Delight", Incubation "extended to all birds"). Fitted under
the wire-in pass by `tools/progression/generators/food/fit_ube_miners_incubation.py`. Boot check deferred to #632.

1. **Ube's Delight keeps its crops, crates, dishes and the baking mat.** Verb: Filipino cooking, and rolling dough flat
   on a mat. One rolling pin, the wooden one: the iron, gold, diamond and netherite pins are stat tiers (rule 6). Its
   kalan is a second stove, cut for Farmer's Delight's (as Kaleidoscope's was). Baking-mat recipes for vanilla bread,
   cake, cookies, pies, pasta and dough repeat the crafting grid and are off. Let's Do Bakery's rolling pin still
   doubles the wooden one; settle which stays in #579.
2. **Miner's Delight keeps the cave larder.** Verb: cooking what caves give, meaning cave carrots, arthropods, bat
   wings, spider legs and silverfish eggs. Ocean's Delight owns squid (Crabber's tentacles went the same way), so
   Miner's whole squid and glow squid drops are off (7 loot modifiers). Its tentacles, stuffed squid and tentacle on a
   stick merge into Ocean's. Baked tentacles, takoyaki and the squid sandwich stay and take Ocean's tentacles through
   `c:foods/tentacles`.
3. **Miner's copper pot is cut** for Farmer's Delight's cooking pot. It was a second pot serving the same soups in
   copper cups, so the cups and the 15 cup soups merge into their bowls. Option: bring it back if a portable-meal verb
   (soup carried into the mine) is wanted.
4. **Gossypium (cotton) is off,** as Rustic Delight's was (#605). The wild cave carrot now yields carrots only. Its moss
   item only remade moss carpet and mossy blocks: cut.
5. **Incubation keeps its hay and twig nests** (verb: birds lay into them; every bird, #599), egg crates and scrambled
   eggs. Its fried egg is Farmer's Delight's. Farm & Charm's chicken nest is a second nest: settle it in #579.

## warfare

Superb Warfare, added 2026-11-29 for base defence (`docs/warfare.md`). Ruled by Ian the same day: every vehicle stays,
late (Acts 9-10); all four defence groups go in; every perk becomes a gun modifier at the vise (#609). The calls below
are the design-rule pass that followed (defaults applied in `ledger/warfare.csv` and `warfare_gen.py`).

1. **Laser tower cut for Guardian Beam.** Both are self-aiming beams that need no ammunition (rule 1). Options: (a) cut
   the laser tower; (b) cut Guardian Beam Defense's turrets. Applied: (a); Guardian Beam is Create-powered and already
   on the ladder at Acts 3 and 5.
2. **The CIWS is Act 7 and shoots down incoming fire.** Its verb is `superbwarfare:destroyable_projectile`: it
   intercepts missiles and bombs, and the pack adds ghast and blaze fireballs and wither skulls to the tag, so it answers
   the Cinder Host's fire and, once they exist, the Starfall bombards' shells (add their entity to the tag, #557).
   Fliers are the storm lens's at Act 5, so the CIWS waits for Act 7 (Oritech motor, the FE grid). Option: Act 5 as
   Storm Night's anti-air. Applied: Act 7.
3. **EDD cut for the claymore; FuMO25 radar cut for fire control.** Each repeats a kept piece (a tripwire charge; a
   fire-control system). Applied: cut.
4. **Sandbags and dragon teeth at Act 3, not 1.** Sandbags take blast resistance 20 (stone bricks 6) and dragon teeth
   500, for sand and paper or smooth stone. At Act 1 they would make the Undermining (Act 3) trivial before it comes.
   Applied: Act 3, the Undermining's act; barbed wire stays Act 1.
5. **Metals by role, not as act gates (rule 11).** The first pass added cobalt, titanium and prometheum to the
   assembling table's recipes as act gates. Now: motors are the pack's (Crafts and Additions' electric motor for the
   small one, Oritech's nickel motor for the large); battery packs are lead-acid (lead for iron); the Annihilator's
   and heavy armament's netherite is cemented carbide (tungsten: carbide armor); plastic before Act 7 is copper for
   the detonator (a switch) and brass for the monitor and drone (instruments). The acts are held by Engineering's
   level by act at the assembling table. #611 (an Act 10 metal) is moot.
6. **One battery pack.** The medium and large packs are the small pack ×9 and ×36 with bigger numbers (rule 2).
   Applied: cut, and recipes take 9 or 36 small packs.
7. **Explosions break no blocks.** `explosion_destroy` and projectile block damage off, and vehicles crush only soft
   blocks, so the pack's own mortars, mines and tanks never breach a wall. Option: keep block damage for C4 (demolition).
   Applied: off; C4's verb is a remote blast that spares the wall.
8. **The vehicle assembling table keeps its menu (rule 4).** It takes six to eight stacks of parts per build; no in-world
   bench in the pack does that. Option: build emplacements on Create's mechanical crafters. Applied: the menu stays.
9. **Vehicles beside Create Aeronautics.** Both make vehicles (rule 1). Ian kept every Superb Warfare vehicle; the split
   recorded is that Aeronautics builds transport from blocks, and Superb Warfare's are the armed, armored war machines
   of Acts 9-10.

## mods added 2026-11-29: Goety's Delight (#680)

Ian chose to add it (question card, 2026-11-29). Settled by `tools/progression/generators/food/fit_goetydelight.py`;
rows in `ledger/food.csv`, removals in the hand rule file `exile_core/exile/recipe_rules/goetydelight.json`.

1. **Keep the necromancer's kitchen** (verb: cooking Goety's larder). Its dishes cook on Farmer's Delight's pot and
   board from ectoplasm, corpse maggots, spider eggs and the ectoplasmic melon, so they open with necromancy at Act 5
   (Cooking 30). Ritual-made dishes and feasts stay at the dark altar and move with Goety's crafting rituals (#646).
   Nutrition by kind in `exile/foods/goetydelight.json`; drinks count as sweets until the beverage family takes them.
2. **Keep its five farming foci** (grass cutting, hoe, laowang, love and fertility, rich soil) as Goety spells at the
   dark altar, Channeling, like Goety's own foci.
3. **Cut, rule 6:** five knives and the Marble OP Sword (gear family); three brushes are the vanilla brush in metal.
4. **Cut, one mod per job:** the night and shade stoves (Farmer's Delight's stove), the cursed ingot pot (the cooking
   pot), the marble set, dripmarble and the marble focus (Goety owns marble), the 28 dolls (head cosmetics: Simple Hats).
5. **Cut, rules 1, 5 and 8:** smithing shortcuts to crying obsidian, dark metal and the pithos; the echo shard rituals;
   the soul affix, healing and mending enchant rituals; its potion amplifier and goety:brewing recipe go with Goety's
   brewing.
6. **Ectoplasmic melon fields** (its one structure) keep the mod's placement until the rings place it; checked with the
   other in-game checks (boot test deferred to #632).

## fauna: Mobs of Mythology (#604)

Wired through `tools/progression/generators/fauna/fauna_wave3.py` on 2026-11-29 (wire-in pass; boot check deferred to
#632). Defaults applied in the fauna ledger and data pack.

1. **Acts by danger and place.** Sporeling 0 (swamp, harmless), Chupacabra and Kobold 1, Kobold Warrior and Pegasus 2,
   Drake, Basilisk and Automaton 3. None is a boss: they are ordinary monsters of their act, so the bosses family is
   unchanged. Option: make the Automaton the guardian mini-boss of its ruin if a play-test finds it too easy.
2. **One bronze.** Its shapeless four-copper-four-iron bronze ingot is cut (rules 1 and 7). Its ingot and block stay as
   `#c:` bronze, which Almost Unified folds into the pack's bronze. Automatons, rare in mountain ruins, drop 3-5 ingots:
   a finite Act 3 find, not a second alloy route.
3. **Gear and coins.** The Kobold Spear is cut (rule 6; Tinkers spears). Kobold Warriors' emeralds become copper coins
   (rule 8). The mythical guide book is hidden (rule 4), and so is the unfinished Wendigo's spawn egg.
4. **Mounts stay.** The Pegasus can be ridden and the Drake and Basilisk can be tamed, as shipped. Check the Pegasus's
   flight against the travel acts (Aeronautics and the Gale Orrery's wings) in the boot after the wave (#632).
5. **Every mob meets the mob checklist** (`docs/bestiary.md`). Each of the eight has a Systema name, a bestiary page
   (act, level, habitat, drops where its loot table has any), lore and behaviour lines from what the mod's code does,
   and weaknesses from four new kingdom rules in `gen_fauna.py`: Fungi take fire (as Plantae do); Machinae take blunt
   and resist blades; Fae take blades (cold iron); Draconia take cold and resist fire. The rules also fill the empty
   pages of Friends&Foes' copper and tuff golems, glare and rascal, and Spawn's stranded. Hunt trophies need nothing:
   every 50th kill drops a hunt banner drawn from the mob's spawn egg (#299). The Sporeling goes in a Supplementaries
   cage through the Bug Collector's Bible. Chupacabra meat is a ledger food; the Mammalia (Chupacabra, Pegasus) keep no
   weakness, like the pack's other mammals.
6. **The Automaton Gear keeps one verb.** Offered gears, an Automaton may take you as its owner, and gears mend a tame
   one; nothing else uses them. Kept as the Automaton's drop with that verb.

## alchemy: brews in the world, the brew shelf and set-down bottles (#686)

Ian asked for placeable potions and a potion shelf that shows what it holds, with potions stackable on the shelf. The
pack's potions are Exile Core's brews (flasks, draughts and coatings, `BrewItem`), not vanilla potions.

1. **Built in Exile Core, on the armory racks.** No pack mod places our brews: Supplementaries' item shelf is cut
   (Handcrafted's shelves are the display shelf), Amendments places no bottles, Macaw's Holidays' potions are fixed
   decor, and Ars Nouveau's potion jar holds vanilla potion liquid. The shelf and the set-down group are two more kinds
   of `GearRackBlock` (`BREWS`, `SET_DOWN`), so they share the racks' storage box, client sync, renderer and the
   items-only and nearby-storage rules.
2. **Keep the brew shelf; its verb is keeping brews in sight, stacked.** Handcrafted's shelves stay the shelf for
   showing any one item. The brew shelf holds only `#exile_core:racks/brews`, and nearby storage and the recipe rack
   read it, as they read the weapon rack.
3. **A shelf holds 64 brews, as a drawer does (Ian: "like armory from drawers, where it can hold up to 64 potions").**
   Two boards of two places, 16 of one brew to a place: 16 is a draught's and a coating's own stack size, so a place is
   one stack and 4 × 16 = 64. Flasks stay one to a place because each carries its own charges (they stack to 1). The
   shelf is a 3D frame open at the front, and each place stands one to six small 3D bottles in the brew's colour,
   more as it fills (Ian: "more 3D model which shows potions on the shelf"), not one bottle per brew. Quick in and out,
   as a drawer: one use puts in the whole held stack, an empty hand takes one, a sneaking empty hand takes the place.
   Storage Drawers is in the pack and would store draughts, but its face shows a flat icon and a count, not bottles on
   boards, so it stays the bulk store and the brew shelf is the brew display.
4. **Setting down: sneak-use a brew on the top of a block,** up to four to a block, one to a corner. The group has no
   item or recipe; the bottles are its drops. It can be walked through and is knocked over when the block below goes.
   The tag is the extension point: vanilla potions stay out because there is no brewing stand.
5. **A brew's liquid is coloured by its brew, not its kind.** `BrewItem.tint` now picks one of 12 muted mid shades of
   palette ramps by the first effect. Sludge stays sludge green, and a brew with no effect is glass-coloured water. It
   was red for flasks, blue for draughts and amber for coatings, and that blue and amber sat inside the Resonance and
   ember colours the Cohesion rules keep for glow. The vessel's shape now shows the kind, both on the icon and on the
   shelf.
6. **No Chipped or per-wood variants.** Every rack is a single block in oak planks and stripped oak, and crates are the
   per-wood storage. If per-wood racks are wanted, they come for all the racks at once.
7. **Act 0**, from planks and sticks at the stump, as the weapon rack is: the clay cauldron makes draughts at Act 0.

## letsdo: the Let's Do set (#579-#584)

The 19 first-party satisfyu mods, added 2026-11-29 at Ian's request. Settled by
`tools/progression/generators/letsdo/gen_letsdo.py` (calls as data in `rules.py`); notes in `families/letsdo.md`.
Boot check deferred to #632.

Ian's calls (question cards, 2026-11-29; the wok and cheese as recorded in food items 3 and 4, 9f5b50f5):

1. **Kaleidoscope's wok is the one wok.** Wok & Bowl's wok and bamboo steamer are cut. Its 9 stir-fries become
   Kaleidoscope wok recipes, and its 6 dumplings, buns and rice dishes become Kaleidoscope steamer recipes, so its
   dishes stay.
2. **Brewery's beers and whiskeys are keg recipes.** All 16 ferment in Brewin' and Chewin's keg, each as an Exile
   Core fluid poured into the mug or a bottle. The three brewing stations (stat tiers, rule 2), brew events, the
   breathalyzer and the Beer Elemental are cut.
3. **Expanded Delight's casks are the one cheese.** Meadow's cheese form and rennet are cut. Its cheese wheels and
   slices merge into the cask's: goat cheese into goat cheese, and every other milk (cow, buffalo, sheep, grain,
   amethyst, warped) into plain cheese. Its cheese sandwich merges into Expanded Delight's. Its cheese dishes and
   cheese rack stay.
4. **Palms are Beachparty's.** Crabber's Delight's palm set merges into Beachparty's, and its palm trees are off.

Defaults (rule 10; say if any should change):

5. **One cooking pot and one board.** The pots, saucepans and roaster of Farm & Charm and Meadow are cut for Farmer's
   Delight's, and their recipes now cook in it. Plated assemblies are shapeless crafts.
6. **Farm & Charm keeps its new crops, husbandry, stove (baking), crafting bowl (mixing), mincer and silo (drying).**
   Its tomato, onion, rice, meat cuts, flour, dough, soil and compost merge into Farmer's Delight's and Create's.
   Its trough, plow, seeder, cart and fertilizer are cut for the mods that already do those jobs. The sprinkler is
   Act 3 (#475).
7. **HerbalBrews keeps steeping**: kettles and teas. Its coffee is Create Cafe's, and its cauldron and flasks are
   cut for the alchemy bench. Its stove is a hook: hide it once the kettle reads Farmer's Delight heat.
8. **WilderNature keeps only animals no other mod has.** The nine duplicates spawn at weight 0. Its bounty board,
   trophies, loot bags and banners are cut for Exile Commons' bounties and the Ledger (rules 4 and 8), and the
   blunderbuss is cut (rule 6).
9. **Gear goes, as rule 6 says.** Lucky Lures' rods, nets and dynamite, Camping's backpacks, multitool and grill,
   and Beachparty's floaties are cut. Sleeping bags and tents stay as loom crafts.
10. **Lili's Pottery keeps its wheel and kiln for glazed decor.** Whether its kiln should yield to Exile Core's kiln
    is open in #583. Smoker keeps its one block.
11. **The wandering gardener is cut.** It has no config, so a spawn hook removes it.

Let's Do gear, the rest (#584, 2026-12-01; defaults, rule 10):

12. **Lili's Lucky Lures keeps its fish dishes and the fish bag (nine fish packed as a block). Everything else yields to
    Tide.** Lucky Lures has no fish of its own. Its four floating pools (ocean, river, books, debris) hand out vanilla
    fish, enchanted books and junk to any rod, outside Tide's catch tables, so they never spawn
    (`#exile_core:never_spawns`; no config exists) and their spawn items are cut. The soaked bag (a loot bag only the
    cut net and pools gave) is cut. The fish trophy frame and hanging frame are cut for Tide's fish display, as the
    fish plaques were. The redstone coil, a tesla that zaps fish, players or monsters, is a turret and a fish farm
    outside Tide: cut. The elastic net and net fence are cut with the decor fish net that places them.
13. **Curios: nothing to do.** Camping's back slot is the back slot Sophisticated Backpacks already uses. Beachparty's
    feet slot and Candlelight's ring, necklace and head slots are taken off the player like every mod's per-kind slot
    (`tools/accessories/gen_slots.py`), and their items fit the generic pool. Every Let's Do wearable that would sit
    in an armour slot is cut (call 9).
14. **Sleep: the tent and sleeping bag are an outpost bed, not a ward.** Sleeping in a bag never sets the spawn (the
    home stays the house around your bed). Tents no longer keep monsters from spawning within 16 blocks (`tentSafeRange
    = 0`): the town ward is the hunt trophy's, earned per species (#299). Monsters nearby keep you awake in a tent as
    in a bed (`enableTentSleepNearMonsters = false`). The bag's Regeneration on lying down stays.
15. **Legacy is out of the pack.** Its journal of firsts and its server milestones are a second achievement record:
    the Ledger records (rule 4), and advancements, which its journeys trigger on, are gone (2026-11-30). Its titles
    have nothing left to award them and no other job.

**Ian's calls (2026-12-01), confirming 12 and 15.** Legacy stays removed ("Keep it removed"), titles included. The fish
display is Tide's alone ("Tide's display only"): Lucky Lures' hanging frame stays cut with its trophy frame, not kept
as an Act 0 rustic rack.

## decocraft: the ornament catalogue (#758)

Ian added Decocraft on 2026-11-29 ("aww yea"). These calls were made against the rules and applied.

1. **One job: the ornament catalogue.** Every piece is made at one Decobench from Raw Material and dye, and its price is
   in red, green and blue dye. No other mod sells looks for dye, and most of its 3,527 pieces (toys, food props,
   flags, signs, seasonal decor, shop fittings, clutter) have no counterpart in the pack. The bench is an allowed menu
   for the same reason Chipped's benches are: a catalogue of that size has no in-world surface. Its Deco Brush switches
   a placed piece between its looks.
2. **Its duplicate jobs stay. Ruled by Ian, 2026-11-29: "Keep it all".** The Decobench lists everything in its tabs
   from code, so its 405 seats, 392 beds (which set spawn), storage pieces and lamps keep their upstream behaviour
   beside Handcrafted, Macaw's and vanilla. The whole catalogue is one job, so no Exile Core hook filters the bench's
   list. Options that were weighed: a hook that filters the list by an item tag, or that hook for beds only.
3. **Act 1, at the bench's iron.** The Decobench and Decomposer take logs, planks and an iron ingot, now as
   `#minecraft:logs`, `#minecraft:planks` and `#c:ingots/iron` (rule 7). Iron is the hardware metal (material roles),
   so the catalogue opens at Act 1, after Handcrafted and Macaw's (Act 0). Every piece is Act 1, Construction 5.
4. **Raw Material is finite.** The Decomposer eats gathered dirt, podzol, stone, cobblestone and wooden blocks, and
   burns coal or charcoal (both on the fuel table; its fuel list is code). Nothing is made from nothing (rule 5).
5. **Furniture scores come from its own definitions** (`exile/furniture/decocraft.json`): beds 10, seats 3, lamps and
   surfaces 2, storage 2 where the piece holds items, sinks 5, toilets 3, everything else decor 1. Rooms follow its
   tabs (kitchen and food: kitchen; comfort and laundry: bedroom; hobby: workshop; tech: study; medieval: museum).
6. **Its Essential ad button is hidden.** Decocraft bundles Essential's partner button on the title screen, which offers
   to install Essential. `pack/config/essential-mod-partner/hide_buttons.txt` turns it off for every player.

## bestiary: only the creatures this world can hold

Ian (29 Nov 2026): a world's biomes are known when it is generated, so the bestiary omits anything that will never
spawn in it. Format and rules: `docs/bestiary.md` § "Which creatures a world shows".

1. **The book now lists the unstudied too, as locked rows.** It used to list only studied creatures, which left
   nothing to omit. Studied creatures come first, then one `???` row for each other creature this world can hold,
   and the header reads studied of total. Only the count crosses to the client, so the rows give nothing away.
   Terraria's bestiary is the model. If the rows are too long a scroll, the header count alone can replace them.
2. **Omit only what is certain.** A page goes only when no possible biome's spawn list or structure's spawn override
   names the creature and every habitat id is one the game knows but the world lacks. Unknown ids and dimension ids
   keep the page, so mobs that come from events, conversions, summons and spawners stay, as long as their habitat
   names their dimension or structure.
3. **Studied always shows.** A creature met through a spawn egg or a command keeps its page in a world that could
   not spawn it.

## townsfolk family life (#674)

Ian, 2026-11-29: MCA Reborn as the baseline. "Marriage, pregnancy, family trees - that's ok. plus all the stuff you're talking about as recommendations." MCA (GPL-3.0) is a design reference only; nothing is copied. Gifts, likes, traits, memories and couples already existed in Exile Legends `folk/`, so this adds only what was missing.

1. **The proposal token.** Options: (a) a new Betrothal Ring item; (b) flowers or another liked gift. Recommend (a): the ring is the one skeuomorphic verb for "ask", and nothing else in the pack is a ring. Ian, 2026-11-29: "rings should be part of gemcutting and jewelry making". Applied: any ring in `#exile_legends:proposal_rings` proposes. The jewel ring from #684 (band and set gem on the assembly bench) is already listed in the tag as optional. Until it exists, `exile_legends:betrothal_ring` (gold ingot and amethyst shard) stands in, and it goes when #684 lands.
2. **Pregnancy, kept PG.** Ian, 2026-11-29: "keep this PG rated (no body mechanics!)". Applied: the household is expecting for 3 days, then the child is born in the townsperson parent's home.
3. **Player children.** Options: (a) only when the player chooses "Shall we have a child?"; (b) on their own, like townsfolk couples. Recommend (a): players keep control. Default applied: (a). Townsfolk couples conceive on their own when the town could grow, at most 3 children per household.
4. **Growing up.** Default applied: 8 settlement days. A child doesn't work or stand guard, is drawn at half size, and shares a parent's room. Once grown, they take a free bedroom first or move out.
5. **Player-to-player marriage and children who follow orders.** Not built. Follow-up issue.
## XP costs paid in Resonance (#142, Exile Tinkers `bridge/ResonanceCosts`)

1. **The body's bar pays, not a tank.** A paid screen (`#exile_tinkers:resonance_paid`: the enchanting table, anvil,
   Apotheosis reforging and augmenting, Apothic Enchanting's table) lends the levels the player's Resonance pool
   (Core's `ResonancePool`, Iron's mana bar) buys while it is open, takes each charge from that pool and zeroes the bar
   on close. Options: the body's bar; or a nearby Liquid Resonance tank. Default applied: the bar, the one spender API
   Core already has; Liquid Resonance reaches enchanting through Create: Enchantment Industry's machines (R10).
2. **1 R per level** (`XpPrice.R_PER_LEVEL`, a tuning number): the levels a screen names are its price. Raw-point
   charges (Apothic Enchanting, Apotheosis) are priced as the levels they make from zero, rounded up, so holding more
   Resonance never makes a screen cheaper. A level-30 offer needs 30 R held; its three-level charge at Apothic's table
   costs 15 R. Option: a higher rate, which would make Focus capacity a second gate on top of Eterna.

## Exile Core HUD layout: hotbar wings (2026-11-30)

1. **The HUD is two wings beside the hotbar** (Ian, 2026-11-30, question cards): the bottom-right plate was hard to read
   at a glance and in the wrong place (it also covered the Wilderness minimap). Options were the corner plate restyled,
   a fading corner plate, or wings; Ian picked wings. Body readings (limbs, health, stamina, air, adrenaline,
   continence, armour) on the left, spent and learnt ones (skill, mana, calories, casts, accessories) on the right.
2. **Look stays brass and slate** (Ian, 2026-11-30), not the Friendsgiving harvest palette of the title screen, and not
   near-vanilla. The instrument faces (slate, dial glass, amber) stay.
3. **Default applied: continence is a body-wing gauge**, not its own bar over the hotbar, so every reading joins one
   instrument (`HudGauge`'s rule).

## Exile Core HUD faces (#306)

> Superseded 2026-12-02: the crown has no faces ("Dusk, the crown and cards").

1. **Dial glass is Create's Engineer's Goggles** (Ian, 2026-11-29): `hud_face/gauge` keeps `create:goggles`, the
   pack's mechanical instrument.
2. **The amber lamp face stays empty until an electric-era instrument exists.** Default applied: `hud_face/lamp` has
   no entries, so the face is dev-only (`-Dexile.hud.face=lamp`). Options were another mod's electric tool or our own
   lamp screen; no instrument in the pack today reads electricity the way the goggles read Create, and adding one only
   to light a face would be content for a number. When an electric-era instrument lands (an Oritech or CelesTech
   reader, or our own lamp screen with the Curios instrument slot, #281), add that one item to the tag.

## redstone on electricity (#405)

1. **A closed switch draws nothing.** Options: (a) a switch passes on power and draws none; (b) it draws a trickle of
   FE while closed. Default applied: (a). A trickle is a number with no new verb, and drawing it would need every
   closed switch to tick against its source. The cost of a circuit is its source: a cell that decays, or a generator.
2. **Cell sickness and lead lining.** The Block of Redstone's Hunger and Weakness I within 2 blocks applies to everyone
   for now. Default: when the late-tech hazard system lands (late-tech hook 4), cell sickness is one of its sources
   and Tinkers lead lining blocks it like any other radiation; until then there is no lining to check.
3. **Vanilla structure traps stay dead.** Jungle temple and other structure tripwires are switches in
   `#exile_core:needs_power`, so with no cell beside them they fire nothing, and their dispensers and pistons sit
   idle. Options: (a) leave them dead; (b) a structure processor that sets a decayed cell beside each trap. Default
   applied: (a). Those traps were a small hazard, an old ruin reads right with its traps run down, and (b) would be a
   worldgen hook for little play. Revisit if a playtest misses them.

## other mods' merchants (#640)

1. **An emerald on another mod's merchant is a silver coin.** Exile Core's `shop/MerchantCoins` rewrites every
   merchant's emerald prices and payouts into coins before you trade (`exile/merchant_coins/vanilla.json`: emerald
   100 copper, emerald block 900). Default applied: a silver coin per emerald, since vanilla prices a cheap good at one
   to a few emeralds and a silver coin is the town's price for a day's small goods. Tune the rate in that file.
2. **One hook for every merchant mod.** It applies to any `Merchant` entity not in `#exile_core:keeps_own_trades`
   (empty: townsfolk price in coins, so the rewrite never touches them). Ribbits (#591) and Stoneborn (#617) need only
   a rate for their own currency item. An emerald offer whose goods are a cut item (`c:hidden_from_recipe_viewers`) is
   dropped. Legendary Monsters' Stratling's emerald-block trades go that way once its gear is cut; its diamond and
   book trades are not money and stay its ledger row's business.
3. **A Ribbit's amethyst shard is 25 copper, on a Ribbit only (#591).** Ribbits trade in amethyst shards, which are
   a material everywhere else, so `exile/merchant_coins/ribbits.json` names its merchant (`merchants`, new): the rate
   applies to `ribbits:ribbit` alone. A quarter of an emerald's silver coin, since a geode gives shards by the dozen.
   Their enchanted gear for amethyst is vanilla gear (cut), so those offers go and the Ribbit keeps its goods trades.
   Tune the rate in that file.

## Enhanced Celestials (#613)

1. **A blood moon is more spawns, not an invasion.** Options: (a) the blood moon stays Enhanced Celestials' own night
   (monster spawns x2.25, no sleeping); (b) it becomes an invasion night for the Command Post (#422). Default applied:
   (a). Invasions are Frontier's and the Command Post's one system, raised by pollution and the town; a second
   trigger on a moon would make two systems decide when a town is attacked (rule 1). The blood moon stays a dangerous
   night to be indoors, which the sleep block already says.
2. **No notification text.** Enhanced Celestials offers `CHAT`, `HOT_BAR` (the action bar) or `NONE` for each event's
   rise and set lines. In EC2 those lines are each event's `text_components` modifier: the data pack's overrides of
   the seven moons' event files leave it out, and Core's three quiet nights never list one. The client already drops action-bar text (`ActionBarMixin`), so `HOT_BAR` would
   show nothing either. The moon's colour, the sky light and each event's sound track are the cue (feedback is
   diegetic).
3. **The harvest moon doesn't double-count.** It doubles drops of `#enhancedcelestials2defaultlunarevents:harvest_moon_crops`. Farming
   XP is paid per crop block broken (`exile/skill_xp`), not per item, so the XP stays the same. Serene Seasons
   decides growth, not drops. It stacks with Farming's yield bonus on purpose: a harvest moon is the good night.
4. **Sleep.** The blood moons block sleep (`corgilib:any`), and the harvest and blue moons don't. That sits with the
   pack's rules: a storm night still lets you sleep (`StormSleep`, #510), and nearby monsters still keep you awake.
   A blood moon is the one night you can't skip, so it costs the "rested" home bonus (#772) unless you drink a
   Vigil draught.
5. **No meteors.** Enhanced Celestials 2 registers no blocks or items, so there are no meteor or space moss rows.
6. **Enhanced Celestials 2 (2026-11-30).** 6.0.2.6 opened an "EC2 is now available" screen on every world join with
   no config to stop it; Ian was fine with updating. EC2 splits each event into an event (its modifier list),
   modifiers and a probability file. The blue moons' XP, anvil and enchanting modifiers are left out of their event
   lists (no vanilla XP); the quiet nights' odds carry over as weight = EC1 chance x 100 (EC2's moons use 10 and 5
   for EC1's 0.1 and 0.05). The 16 lucky chest appends moved to `enhancedcelestials2core` and stay emptied.

## command post (#423)

Calls 3 to 5 of #423 (calls 1 and 2, more invasions and who moves in, are #554's), settled by default; the full text
is in `docs/invasions-and-command.md` § "Settled by default".

1. **Act 1, the present recipe** (planks, a map, paper). Options: Act 1; or Act 2 with the second-act tools. Applied:
   Act 1, so a town can be commanded from its first raid.
2. **12 blocks up, 160 blocks of sight** (config). Options: lower (6, a rooftop) or higher (20, a real tower).
   Applied: 12; a play-test may move it.
3. **Art by the block-art rule:** an original map-table-on-a-frame design, no recolour. Applied: placeholder kept until
   the art lane draws it.
4. **Building view later:** the post's roster grows a stockpiles-and-rooms tab once #27 reads them from the world.
   Applied: not built now.

## command post: from Villager Recruits (Ian, 2026-11-30)

Ian named Villager Recruits as the RTS mode's inspiration. Full text in `docs/invasions-and-command.md` § "From
Villager Recruits". Built in #1048 (orders) and #1049 (squads).

1. **Orders stay town only** (Ian). There is no warband in the field and no first-person orders; the post's rule stands.
2. **Taken** (Ian): volley and shield wall orders, and squads with upkeep. **Not taken** (Ian): classes set by what a
   unit is handed, and sieges won by holding ground.
3. **Squads belong to the town, not the player.** Every commander of the town sees and orders the same squads,
   because the server is co-op. Applied by default.
4. **Upkeep is enlisting.** Only squad members eat and draw the station workers' daily coin wage (soldier's rate);
   townspeople outside a squad, golems and tamed mobs cost nothing. Three unfed or unpaid days and the soldier leaves
   the squad. Applied by default; the rate is a config value.
5. **Volley arrows are paid as `Combat`'s shots are today**, not drawn from the stores. Applied by default; revisit if
   arrows ever become a town supply.

## world generation: the rings (#106)

1. **Act per ring, confirmed against the ledger.** Wake 0, Settling 1 to 2, Frontier 3 to 4, Hardlands 5 to 6,
   Outlands 7 to 9 (`rings/overworld.json`, docs/worldgen.md "The world in rings"). Checked against the gate column
   of the content each ring's `guaranteed` biomes hold: the Lantern (dark forest, Settling) is Act 1, Foliaath and its
   seed (jungle, Frontier) Act 3, Frostmaw, the Bluff and the Monastery (snow, Hardlands) Act 5. None of these sits in
   a ring later than its act. Default applied; no change to the data.
2. **The Reaches take no quadrant.** Settled with the bosses call 1: the four Reaches are Act 10 pillar dimensions,
   reached from their gates, so the Outlands are one ring with no quadrant split, and nothing in `rings/overworld.json`
   reads a bearing. Where the Reach gates stand is the Reaches' own placement, not the ring layout's. Default applied.
3. **Tuning moves to #638.** `cell_size` (320), `warp` (96), the lists and the radii are tuned there and in the
   post-wave look (#632); the optional in-game ring map stays a want, not a gate (`tools/ring_map.py` draws it).
4. **The Wake guarantees only what gates (#638).** On seed 2027 no Wake cell had ground for Sedgemere, Chalk Downs or
   flower forest, so each was forced onto a misfit cell. None gates content: flint also comes from gravel, cordage
   from plant fibre, a torch outlights a rushlight, chalk is decor, and bees nest in plains and meadows and live in
   the wayside apiary. They leave the Wake's `guaranteed` list and appear where the climate map puts them (they stay
   in its `land` list). Birch forest (birch wood) and Hazel Coppice (withies) stay guaranteed. Default applied.

## leads

1. **Closing a lead gates no verb** (#261). Closing a lead sets learned flags (`ExileLeads.knows(player, flag)`), and
   nothing reads them to allow or refuse a verb: no pit kiln waits on the Clay lead, no station hides recipes until its
   lead closes. Why: a player who learned by doing it another way would be blocked, and running ahead already ticks
   the steps, so the gate would rarely bite. The flags stay data for town folk dialogue and Notes. Default applied;
   Ian to confirm.

## Abiotic Factor ideas (#59)

Ian's verdicts of 2026-11-28, each tracked to where it landed or the issue that owns it:

- [x] **Starting backgrounds** with good and bad traits: landed as Exile Core data (`data/exile_core/exile/backgrounds/`)
  and talent nodes (#57).
- [ ] **Bench attachments** that unlock recipe families on a station: #20 (crafting overhaul).
- [ ] **Hazards**: radiation from fission, heat and cold from the one climate system, toxins from Hg/As pollution, with
  Tinkers armour modifiers as protection: #80 (body and sickness).
- [x] **Sleep and fatigue**, folded into the home multiplier (#772). Owner: Exile Core (`house/Houses` keeps the
  bed, `data/PlayerData.homeMultiplier` the bonus). Lean design, no meter and no new penalty: the home multiplier counts
  only while you are **rested**, which means you slept a night in your own bed within the last two nights. Past that it
  falls back to x1.0 until you sleep at home again, and the Ledger's home line says "unrested". Sleeping elsewhere
  (camp, a storm night, an inn) rests you but gives no home bonus. The Vigil draught (#718) holds off one missed night.
  Why: fatigue overlapped the home score (bible, base-life needs), so being tired just means losing that bonus.
  Building it is its own issue.
- [x] **Hygiene** (soap, sickness, service refusal), kept lean (#773). Owner: Exile Core's body (`body/SicknessSources`),
  with the townsfolk's mood hook (`Townsperson.feel`) for refusal. There is no meter, only one state, **grimy**. You
  become grimy from dirty work: handling rot, dung, compost or a corpse, field-dressing, a sewer or swamp wade. Washing
  clears it: use the one soap (Supplementaries) on yourself, or stand in soapy water or rain. While grimy, eating raw
  or hand food adds to the food-poisoning chance Core already rolls, your clothes and skin look dirty (a tint on the
  skin layer, so the cue stays in the world), and townsfolk serve you at a worse price. They refuse service only
  when you are grimy and sick. No new item, since soap and lye exist (`quark.csv`). Building it is its own issue.
- [~] **Research by study and teardown**, one Ledger tech tree: research is #22; teardown's salvage landed (#37 broken
  items, #413 grindstone salvage).
- [ ] **Portal expeditions as themed maps** on the map device: no owner yet; issue to file (the atlas, #520, is the
  survey map, not this).
- [ ] **Base defence as pollution-drawn raids** with repairable breaches: #555 (invasion framework) and #556 (defence
  pieces).
- Dropped: continence. Folded: terminals and logs become phonograph logs in lore books (#45) at artificer ruins (#43).

## weave pass (#627)

The weave pass (c2eac840, every mod in the manifest woven into the ledger) made these calls. Each default is applied
in its family's ledger; the detail is in `families/<family>.md` under "Design calls". Ian to confirm all of them; his
playtest is the confirmation.

1. **Food and brewing.** Vinery's wine effects stay as ageing's payoff, minus Mojang Noir's experience effect (rule 8).
   Vinery's dark cherry cellar furniture stays, on vanilla cherry planks. Lilac stands in for lavender in Create Cafe's
   lavender tea.
2. **Fauna.** The feeding trough stays, with a breeding-cap hook. Species' limpets keep plain shells (#644). Tamed
   wolves still turn into bewereagers at full moon. The Wicked Mask stays as a disguise. Spectralibur stays as the
   chamber's prize until its Tinkers modifier exists.
3. **Nature.** The pig iron crop is hidden (pig iron is merged into cast iron). Moth silk and spider silk share a
   `c:silk` tag instead of merging. The blue moon keeps its Luck and loses its XP and enchanting discounts.
4. **Depths (Alex's Caves).** Subterranodon flight stays at Act 2. AC's limestone stays as the Primordial palette. The
   submarine stays as the chasm's own vehicle. The nuclear furnace sits at Act 8. The Candy Cavity sits at Act 5.
5. **Structures.** Dungeons and Taverns' birch, jungle and swamp villages are cut with Trek's, under "villages off".
   Only emeralds and XP bottles become coins in structure loot; no new coin pools. Mob equipment in D&T's shrines,
   citadel and keep is emptied (rule 6). Trek's snowy pieces stay at Act 0, pending the Lens survey.
6. **Vehicles.** The AstikorCarts reaper is cut: Create's harvester and RightClickHarvest do the job (rule 1). Carts
   come in vanilla woods only.
7. **Pastimes.** Immersive Melodies' other nine instruments are pastimes with no Bard effect; the trumpet and lute are
   the Bard's instruments for now (#576). Exposure's interplanar projector sits at Act 4.

## SevTech wave (#473)

Defaults applied, Ian to confirm; the row-by-row table is in `docs/inspiration/2026-11-29-sevtech.md` § Verdicts.

1. **Take:** the know-how fog, changed so EMI always shows your act and the next (visibility only, never a verb gate);
   the act title card on the kill cam's letterbox (#441); surface ore samples from the ore table; spawners that run dry
   (rule 5).
2. **Fold or drop:** unfamiliar things fold into research by study and teardown (#22); the group sharing an act folds
   into #262.
3. **Mods:** Create Horse Power and AstikorCarts Redux are in (#338, #335). Ceramics is on trial for its clay bucket
   and fired blocks, its armour cut. Cooking for Blockheads is out (rules 1 and 4).
4. **Ceramics, judged (#776).** Keep it for one verb: the **clay bucket carries water before iron**. Nothing else does
   that job. Vanilla's bucket is Act 1 at the forge, and Core's crocks, jars and clay cauldron hold liquid but don't move
   it. The unfired bucket is a Core clay-forming pattern, fired in the pit kiln, like the crock. It cracks on hot
   fluids, as Ceramics already does, which keeps the iron bucket's place at Act 1 for lava and molten metal.
   Cut under rule 1: its faucets, channels, cisterns and gauges (Tinkers' seared casting and Create's fluid pipes at
   Engineering 5 do those jobs), its kiln (the pit kiln and Core's kiln fire clay), its clay plate and its clay armour
   (rule 6). Its porcelain and coloured bricks are looks of the brick job, in one Chipped group, with their own recipes
   off. Ceramics is not in the manifest yet, so adding it with these rows is its own issue.
   **Superseded (#856, 30 Nov):** Ceramics stays out. Meadow's wooden bucket already carries water and milk at Act 0
   and breaks on lava (letsdo ledger), so the clay bucket would be a second way (rule 1); and Ceramics 1.9.0 needs
   Slime Knights' Mantle, which shares the mod id `mantle` with Neo Tinkers' Neo Mantle (27 Mantle classes it calls
   are missing there), so the two cannot load together. See "Mod verdicts, wave 3 mods-b" 12.

## Dungeons and Taverns: acts, rings and loot (#569)

Fitted under the wire-in pass by `tools/progression/generators/bosses/fit_dungeons_and_taverns.py` (namespace
`nova_structures`; ledger rows in `bosses.csv`). It takes the jar's 96 structures and 270 loot tables. Boot test and Lens
tour deferred to #632.

**Reconciled (2026-11-29, #746).** Origin's weave also fitted D&T, in `generators/bosses/structures/gen_structs.py`
(families/bosses.md, "structure mods"). This fit is the one kept for `nova_structures`: its ledger rows, worldgen
and tags; its loot is now rebuilt by place by `tools/progression/structure_loot.py`. `gen_structs.py` stays the
generator for Trek, Explorify and Moog's; don't rerun its D&T part over these files.

1. **A structure's act is its earliest ring.** That ring comes from the structure's own biomes in
   `rings/overworld.json`. The Nether gives Act 4, the End Act 8, and the keep and the piglin donjon Act 5. Each table
   takes the lowest act of the live structures that reach it: through their templates' chests and trial spawners, or
   through another table. Most of the remnant towns, ruin towns, wild ruins, taverns and firewatch towers stand in
   the Wake, so their chests are Act 0.
2. **Ring floors where the fight belongs farther out.** A floor is a biome tag, `nova_structures:exile_ring/<name>`,
   holding the structure's own biomes from that ring outward. Options considered: (a) floor the keyed and boss
   structures; (b) floor nothing and hold only the loot. Recommend (a), applied:
   - the five combat shrines climb a tier per act: tiers 1 and 2 from the Settling ring, 3 and 4 from the Frontier, 5
     from the Hardlands;
   - the shrine tower and the Hollowed's camp, hideout and manor start in the Settling ring; so do the witch villa and
     the creeping crypt (Act 2);
   - the toxic lair and the badlands outpost start in the Frontier (Act 3);
   - the stray fort and the lone citadel start in the Hardlands (Act 5), in its guaranteed snowy plains and snowy taiga.
3. **Under water and under ground, the act is set by hand.** Oceans, rivers and caves pass every ring, so a biome floor
   cannot hold them. The bunker, deepslate camp, underground house, undead crypt and conduit ruin are Act 1. The trident
   trial monument is Act 3: a deep-ocean trial (drowned, guardians, a boss key) that needs water breathing and a way
   down. Option: a Core hook that floors ocean and cave structures by distance (#618's "hook 2" lists the monument).
4. **Duplicates cut for ours, one structure per job.**
   - D&T's birch, jungle and swamp villages are cut: villages are Commons' (#44, #131), and vanilla's stay until
     settlements generate.
   - Its six wells go for the wayside Old Well, the mangrove witch hut for the Hedge House, and the remnant bee keeper
     for the wayside Apiary.
   - Its second set of vanilla mesa mineshafts beside the badlands outpost is off; YUNG's Better Mineshafts do that job.
   - Kept, because nothing of ours does their job yet: the taverns, firewatch towers, illager manor (it shares
     vanilla's mansion set) and End castle, lighthouse and ship.
5. **Two underground spreads thinned (finite early).** The deepslate camp (15/7 chunks) and the underground house
   (20/10) put an Act 1 chest under every few hundred blocks of every ring. Both are now 40/16.
6. **Loot by the place it stands in.** `tools/progression/structure_loot.py` writes every D&T chest, pot,
   archaeology and trial spawner table (228), graded by the ring each chest stands in. So the ring floors above are
   what put a fort's chests at its act. This generator writes only the 42 tables that writer leaves alone:
   - the seven mob equipment tables are emptied (no vanilla gear, rule 6), as the vanilla family does for trial
     chambers (2026-12-02, #145: no longer; both keep their tables and scrub_gear_loot.py rebuilds the gear as
     Tinkers builds, so these mobs are armed again);
   - keys, special items and mob drops are rewritten by gen_loot.py's rules. Only the three tipped-arrow tables
     changed: vanilla arrows give way to the act's materials, since Tinkers arrows replace them.
7. **D&T's `minecraft:` loot tables are new paths.** The 19 tables cover the manor, its fortress pieces, the jungle and
   swamp houses and the `archaelogy` ruins (D&T's spelling). None collides with the vanilla family's tables, and
   structure_loot.py grades them; its Nether glob takes `nether_fortress/*`. D&T's overrides of the
   `woodland_mansions` set (it adds the manor) and of `village_taiga`'s biomes are left as shipped. Its
   `eye_of_ender_located` tag gains the End castle, which only matters in the End.
8. **Still open:** the tavern and remnant villagers trade for emeralds (#619). Templates still place cut stations,
   emerald blocks and vanilla gear on display (#620). The Lens tour is deferred to #632.

## microbiomes (#503)

Ian's call: build all twelve, each lean. Defaults applied:

1. **One feature, twelve data files.** Every microbiome is `exile_wilderness:landform` (six shapes: cone, bowl, shaft,
   boulders, log, vents) configured in data by `mods/exile-wilderness/tools/gen_microbiomes.py`, placed by a biome tag
   `exile_wilderness:has_microbiome/<name>` and held to its ring by the new `exile_wilderness:ring` placement filter.
   A new landform is a table row, not Java. The deadfall has a redwood-grove variant (thirteen placed features).
2. **One new block only:** the fumarole vent. It scalds whoever stands on it without sneaking and breaks into 1 to 3
   sulphur, so the fumarole field is a sulphur source beside roasting. Everything else is vanilla or ours already
   (rush on the kettle pond's shore, redwood log in the grove's deadfall).
3. **What each gives today, through what exists:** the cinder cone's throat is magma, already an alchemy heat source;
   the salt lick's pale floor is calcite, which already grinds to rock salt; the dry basin keeps water two blocks under
   its low point (dig there); the sinkhole is open to the caves; the warm spring melts the snow round it and runs after
   vanilla's freeze pass, so its pool stays open. Grazers at the salt lick, specimens in the tor, the crater lake's fish,
   the warm spring read warm by Core's climate and names from the named geography wait on their systems (follow-ups).
4. **Rarity:** one in 30 (redwood deadfall) to one in 200 (crater lake) chunks; rings: cinder cone and warm spring from
   the Settling, crater lake and sinkhole from the Frontier, fumarole field from the Hardlands, the rest everywhere.

## rubber trees (#7)

Defaults applied: the rubber tree is a jungle log under vanilla jungle leaves (no new leaves, no wood set: the log is
in `#minecraft:jungle_logs`, so it saws to jungle planks); tapped with a bowl (Act 0, no tap block); no sapling, so
rubber is wild-only and finite early, as rule 5 asks. The latex-to-rubber recipe stays the materials hook (#54).

Dynamic Trees everywhere (Ian, 30 Nov 2026, #812): the rubber tree is a Dynamic Trees species, rubber log under jungle
leaves (`dt_woods/exile_wilderness.json`). It drops jungle seeds, not its own (its seed is hidden), so it stays
wild-only. A living tree is tapped at tap points: Dynamic Trees pods (`exile_core:latex_tap`, like cocoa on a jungle
trunk) on a trunk of radius 3 or more, which fill over their ages and show the latex drip when full. A bowl at a full
one takes a bowl of latex and empties it (`RubberTapping`, `#exile_wilderness:latex_taps`); nothing else harvests it.
Felled rubber logs, placed, weep and are tapped as before.

## Immersive Engineering (#329)

Ian approved IE on 2026-11-29 for Acts 4 to 6: its coke oven, blast furnace, excavator and core samples, and wire
coils. Every other IE job already has an owner in the pack, so the audit below keeps those four and the tools that
build them, and cuts the rest by data once the jar is in (`immersiveengineering` 12.4.2-194, Modrinth, NeoForge
1.21.1). Defaults applied in the ledger when the family lands; the calls marked **Ian** are his.

| IE job | Owner today | Call |
| --- | --- | --- |
| Coke oven (coal to coke, creosote) | TFMG's coke oven and the kiln, Act 1 | **Ian** (call 1) |
| Blast furnace, improved blast furnace (iron and coke to steel) | Alloyed's steel in a superheated mixer, Act 4 | **Ian** (call 2) |
| Excavator, bucket wheel, core sample drill, mineral veins | Create: Ore Excavation (Hardmode), Oritech deep drill (Act 8) | Keep at Act 6, veins finite (rule 5); call 3 |
| Wire coils, connectors, relays, transformers, capacitors | CA connectors and overhead wire between buildings, Act 3 (create-power call 2) | **Ian** (call 4). Energy wires stay inside buildings either way |
| Engineer's hammer, wire cutters, voltmeter | none (forming and wire tools) | Keep: they build and read the kept multiblocks and wires (not gear, rule 6) |
| Treated wood, creosote | none | Keep: the posts and poles wires hang on (one verb: weatherproof wood) |
| Kinetic dynamo, thermoelectric, windmill, watermill, diesel generator | CA alternator, Create's sails and wheels, Diesel's engines | Cut (rule 1) |
| Crusher, arc furnace, alloy kiln | Create crushing to Act 6, Oritech from Act 7, Create mixer and Tinkers alloys | Cut (rule 1; design call 10, every tier starts from raw ore) |
| Metal press, assembler, auto workbench, bottling machine, mixer, sawmill | Create press, mechanical crafter, spout, mixer, saw | Cut (rule 1) |
| Squeezer, fermenter, refinery | Diesel Generators' oils and ethanol, Biomass | Cut (rule 1) |
| Silo, tank, fluid pipes and pump, conveyors, chutes, sorter, router | Create vaults, tanks, pipes, belts, funnels | Cut (rule 1) |
| Garden cloche | none before Act 7 (a farm in a box) | Cut (rule 5) |
| Revolver, railgun, chemical thrower, drill, buzzsaw, skyhook, tools, steel and faraday armor, turrets | Tinkers, the guns family, Big Cannons | Cut (rule 6); the gear family may take the faraday idea as a Tinkers modifier |
| Aluminum, lead, silver, nickel, uranium, constantan, electrum, steel; bauxite and other ores | One item per element (Almost Unified); ores from `exile-ores` | Merge; IE ore placement off (#7). Constantan has no role once the thermoelectric generator is cut: cut |
| Hemp, hemp fabric, rope | Farmer's Delight rope and canvas | Cut (rule 1) |
| Concrete, sheet metal, scaffolding, posts | Create, Chipped, TFMG concrete | Looks of their jobs in Chipped groups (the looks rule) |
| Engineer's manual | the Ledger | Hidden (rule 4) |

1. **Coke: IE's coke oven or TFMG's.** Both turn coal into coke and creosote (rule 1: one). (a) IE's coke oven
   replaces TFMG's at Act 1, so IE enters at Act 1 with the hammer; (b) TFMG's stays at Act 1 and IE's is cut; (c) IE's
   at Act 4 as the larger, faster oven over the same recipe (allowed by rule 1), TFMG's stays at Act 1.
   **Recommend (c)**: it keeps Ian's list and the Act 4 entry. Default applied: (c).
2. **Steel: IE's blast furnace or Alloyed's mixer.** Steel is Act 4 and has one recipe today (iron and coke in a
   superheated mixer). (a) IE's blast furnace is the one steel recipe at Act 4 and Alloyed's mixing recipe is cut; (b)
   Alloyed's stays and IE's blast furnace is cut; (c) both, as two machines over the same inputs. **Recommend (a)**:
   a brick multiblock you build is the skeuomorphic route (rule 4), and Alloyed's steel item stays the one steel
   (`#c:ingots/steel`). Default applied: (a), the mixer recipe off when the IE family lands.
3. **Three vein systems.** IE's excavator (Act 6, after this call), Create: Ore Excavation (Hardmode) and Oritech's
   deep drill (Act 8) all mine ore that is not placed in the world (design call 6 above). **Recommend:** IE's core
   samples and excavator are the one vein system, with finite veins (`immersiveengineering-server.toml`, mineral vein
   depletion on), and Ore Excavation is cut; the deep drill stays as Act 8's endless nodes. Default applied: as
   recommended, Ian to confirm. Ore Excavation cut 2026-11-30 (#1043): every recipe removed, items hidden, its matrix
   entry and machine XP gone; the jar leaves the pack.
4. **Wire between buildings.** CA's connectors and overhead wire do it from Act 3; IE's coils do the same job (rule 1).
   (a) IE's coils are the one overhead wire from Act 3, made from the rolling mill's copper wire, and CA's connectors
   and overhead wire are cut (IE's first piece then opens at Act 3); (b) CA's stays and IE's coils, connectors and
   transformers are cut; (c) CA's at Act 3 and IE's from Act 4 for higher ratings (two systems for one job).
   **Recommend (a)**: Ian named the coils, and it leaves one overhead wire system across the acts. Default applied:
   (a) when the IE family lands. Applied 2026-11-30 (#1044): CA's connectors, festive spool and redstone relay are cut
   (recipes removed by rule, hidden); IE's LV connector, relay and coil open at Act 3, its redstone breaker comes back
   as the line's redstone switch, every row that named a CA connector names IE's, and CA's copper, gold and electrum
   spools stay as the coil part of CA's machines and Better Motors.
5. **IE's decor as looks (#996).** Sixteen Chipped groups (`tools/progression/generators/decor/looks.json`), each
   made from the piece the pack already crafts: IE's steel door, trapdoor, fence, catwalk, catwalk stairs, ladders and
   steel sheet metal (block and slab) are looks of Alloyed's steel set (tinkering table); IE's plain, brick, tile,
   chiseled, pillar and sprayed concrete and their slabs, stairs and walls are looks of TFMG's concrete, and IE's
   reinforced concrete of TFMG's rebar concrete (mason table); the sixteen painted sheet metals are looks of IE's iron
   sheet metal. Their own recipes are off (61 pieces, 103 recipes). **Kept apart**, each with its own job: steel
   scaffolding (the excavator's frame, Act 6), leaded concrete (it shields radiation, #938), each metal's sheet metal
   (that metal's cladding; no other mod makes it), the aluminium set (Act 9), and posts, wallmounts, slopes,
   windows, signs and concrete sheets and quarters (no other mod makes those shapes).

## table effects and flask verbs (#97)

Defaults applied 2026-11-29 (rule 2, verbs not numbers):

1. **Fury** is "your swings don't tire you": no stamina spent on melee while it lasts (`Stamina.freeSwings`). Nothing
   in the pack interrupts an attack, so "attacks can't be interrupted" had nothing to act on; the +10% damage row is gone.
2. **Taut line** is "a bite never gets away": the hook's bite holds until you reel. Vanilla's line never snaps and the
   pack has no fishing mod that breaks lines.
3. **Keen nose** shows forage (block tag `exile_core:scents`: mushrooms, wild crops, ripe berries) within ten blocks
   as scent motes only the diner sees, the six nearest every two seconds.
4. **Steady hands** was already wired (Exile Tinkers' assembly reads it: no wobble on a late strike).
5. **Sure foot** (and the Sure-Footed feat, same verb) waits: ice friction runs on the client, which doesn't know the
   diner's table effects or feats yet.

## gear lane, wave 2 (#765, #766, #779, #761)

Defaults applied, Ian to confirm.

1. **Thunderstrike (#765).** One ability slot on a melee weapon, for Legendary Monsters' air rune (the Cloud Golem's
   drop) and two copper ingots; a 10-second cooldown per wielder; the bolt is a real one (fire, charged creepers) but
   never strikes the wielder who called it. Option: a longer cooldown, or no fire.
2. **Botania's metals (#766).** Manasteel Act 4 (iron mining tier, 500 durability), elementium and terrasteel Act 6
   (diamond and netherite tiers, 720 and 1300). Verbs are Botania's own from its cut gear: Manaborne (60 mana a point
   of wear, Botania's rate), Terra Beam (100 mana a beam, on a full-charge hit only; no air swing), Pixie Kin (+0.15
   pixie chance held, about one elementium armour piece).
3. **CGS attachments (#779).** The steam engine takes Exile Core's blast furnace (vanilla's `replaced_by`); the
   launcher's auto-loader a Create fluid tank for the cut copper backtank.
4. **Foundry and forge shingles (#761).** Logical completion over making shingles optional: both stones get drawn
   shingles in their Chipped groups, no stairs or slabs of their own (andesite's Stoneworks shingles have none either).

## alchemy props (#762)

The five prop blocks drawn into `tools/wiki/art/pixellab-art.zip` (alembic, still, water jug, bellows, mortar and
pestle) are **cut as blocks**. None is registered, and none gets a recipe or a ledger row:

- **Bellows** and **mortar and pestle** stay as the tools they already are (`exile_core:bellows` pumps the cauldron and
  the blast furnace; `exile_core:mortar_and_pestle` grinds, and is Handwork's mortar). A placed copy would be a second
  object for the same job, so they keep their item sprites.
- **Alembic** and **still**: alchemy has no distilling verb. Brews are worked in the cauldron, oil is refined only in
  Oritech's refinery (R1), and spirits are fermented in the keg. A still would be either decor with no verb or a
  second way to make the same output (rule 1).
- **Water jug**: carrying water before iron is the clay bucket's job (#776), and holding it is the crock's and the
  clay cauldron's.

If alchemy later gains a distilling verb (for example, concentrating a brew past the cauldron's cap), the alembic is
the block to bring back, and its model is in the zip.

## greenhouses read room climate (#750)

- **Frost, not a crop table.** A crop on farmland doesn't grow where the air reads Freezing (0 °C or below). In the
  open that means the cold biomes, high ground and Serene Seasons' winters. Inside a scanned room the room's own
  climate counts, so a heated or sunlit glass room is a greenhouse. There are no per-crop temperature ranges yet.
- **No double "no" with Serene Seasons.** Seasons still own fertility. Their winter crops are in
  `#exile_core:crops/frost_hardy`, so a crop the season allows is never stopped by frost too. Serene Seasons'
  greenhouse glass keeps its own out-of-season job.
- Humidity stays irrigation's (#475): dry bands cost water and don't stop growth.

## late-game holes wave (#451)

Ian handed these to agents on 2026-11-29: each row of `docs/inspiration/2026-11-29-late-game-holes.md` settled under
the design rules, and each accepted row gets its own issue. The doc's "Proposed" column now carries these verdicts.

1. **In:** Ars Creo (Act 6; its Starbuncle Wheel cut, rule 1), Create Ars Nouveau (Act 7; Source as Create heat), Not
   Enough Glyphs (Acts 7-8, glyphs only; SpellBinder and Plow cut, contingencies behind the archmage book), Ars
   Additions (Act 8: the Ender Source Jar, Retaliate and the Wixie apparatus; Mark/Recall, the chunk-load ritual, the
   Warp Index and its structures cut), Schematic Energistics (Act 8), MES (Act 8, chests to Lootr's Act 8 loot).
   Weather, Storms & Tornadoes, Macaw's Lights and Lamps and Eternal Nether are already in the pack.
2. **Try:** Immersive Machinery (Act 6, the Copperfin submarine only: its Tunnel Digger does Create's drill's job),
   Wither: Reincarnated (the Act 7 rung's fight; bosses are the exception to lean), DnT Ancient City Overhaul (Act 6,
   beside Deeper and Darker, now that Dungeons and Taverns is in), Oh My Meteors with its AE2 addon (Act 9, the Second
   Starfall on `ae2:meteorites`; borrow the idea if the addon is unstable), Simple Greenhouses (Acts 5-7, under Core's
   crop climate), Better Fishtanks (Act 4, the terrarium's next size).
3. **Borrow:** Animus (three or four held sigil toggles into Exile Core) and Nuclear Radiation (the dose and shielding
   model and the Geiger counter into Core's hazards, protection as Tinkers lead lining).
4. **Hold:** Immersive Aircraft, the fallback if Sable's tick cost comes back. Echoes of the End, if MES leaves the End
   sparse.
5. **Out.** Ars Technica (rule 2: it runs Create recipes by hand at Act 7, which Create machines do from Act 3; CF
   only). Ars Controle (its warp portal breaks the no-teleport travel rule, #29, and the Scryer's Linkage is AE2 P2P;
   the prism alone is too little). Discerning the Eldritch (three spells for two extra libraries and a mod mostly cut).
   Ars 'n Spells and Starbunclemania with Ars-Botania (the Resonance Bridge already makes one bar and its fluid faces,
   #383, #384). Building Gadgets 2 (late building is tech, the schematicannon fed by AE2; Ars' place glyph stays the
   magic hand tool, so a gadget would be a second builder, rule 1). Create Configured (rule 2: a faster train is a
   bigger number). Dragon Mounts Remastered (rule 1: Aeronautics owns Act 8 flight, and one egg per Dragon kill is too
   tight for a group; husbandry is #316's). Repurposed Structures (MES fills the End; YUNG's and Eternal Nether fill the
   Nether). Hellish Trials (Act 7 Fight is the Catacombs and the Wither's rework). Smart Feeding Troughs (the pack keeps
   one trough).
6. **Matrix.** Act 9 Move takes the Flügel Tiara and CelesTech's asteroid missions; Act 9 Build stays empty. Each
   accepted row adds its subsystem to the matrix when its issue lands, not before (the matrix lists what is in).

## games-and-mods wave, the rows left open (#274)

Ian handed the rows still without his verdict to agents on 2026-11-29, under the design rules and his guidance for
this wave: lean additions over elaborate new systems. Settled rows in `docs/inspiration/2026-11-29-games-and-mods.md`
§ "Settled by agents". Rows Ian already called (Parts 3, 6 and 8, the six bundles of Part 5, the client performance
suite) and the mods already pinned are left as they are.

1. **Ideas (Part 1).** The deep mine (#321) and the museum (#365, #756) were already in, and the notes for friends are
   Chalk. **In:** thermals and lightning (idea 9): two small Core climate hooks, a thermal over a campfire, forge or
   lava lifts a glider, and a thunderstorm strikes a player carrying exposed metal unless a copper rod modifier draws
   it. **Folded into the Reaches (#434):** one building rule per Reach (idea 5), as the Reaches' own design, not an
   issue here. **Out (each a new system):** constellations from crater shrines (the skill draft replaced perk trees),
   the rumor map (a second Ledger record beside the Chronicle), crater digs (a second dungeon), town laws and winter
   heat (a law book beside mood), treasure trails (a step-chain system), and prosthetics before implants (a second
   body layer before #22's implants).
2. **In (small mods):** Chalk (Act 0, marks on any face from soft chalk), Fairy Lighting (festival decor), Snow Under
   Trees (server only, with Serene Seasons), Banner Flags (the hunt banners fly), Fast Item Frames (cut 2026-11-30: see call 10 below; museum labels and
   shop counters), Mouse Tweaks, Create: Train Perspective and Better Clouds (cut 2026-12-07, call 3 below) (client feel, each inside the fps budget,
   #36), Simple Backups (the server's world backups).
3. **Try:** Mannequins (a release candidate; armour on show and a training dummy that gives no XP) and Nyf's Spiders
   (behaviour only; spiders climb).
4. **Out.** Comforts (Let's Do Camping's sleeping bag and tent are the outpost bed, rule 1). Create: Sound of Steam
   (Create: Harmonics was the organ, rule 1; Harmonics was cut 2026-11-30, see below, and Sound of Steam stays out). Mutant Monsters (a year without a release; Dissonance elites are
   Frontier's). Shoulder Surfing, Camera Overhaul and Snow! Real Magic! (not in the approved look pass; the last changes
   blocks on the server). LambDynamicLights (Sodium Dynamic Lights is the one dynamic light, for the belt lantern).
   Simple Clouds (Better Clouds took its place). Spawn Animations (a custom licence for a look only). Dark Paintings
   (Macaw's Paintings is the painting set, rule 1). YUNG's Menu Tweaks (FancyMenu themes those screens).

## weave pass requests to the shared files (#621)

1. **Tags landed.** `c:silk` (moth and spider silk), `c:foods/grape` and `c:crops/grape` (both `#c:grapes`),
   `c:storage_blocks/grape` (the eight grape bags), the Delight jerkies, fish and meat cuts and bowls in
   `c:foods/jerky`, `raw_fish`, `cooked_fish`, `raw_meat`, `cooked_meat` and `soup`, and `#c:fruits/banana` in
   `c:foods/banana`. Radgill, irradiated cuts and fugu stay out of the raw tags: a recipe asking for raw fish or meat
   must not take a poison. Species' frozen meat is a raw hide (it smelted to leather), and the bewereager head joins
   `#neoforge:heads` with Species' other heads.
2. **Cherries come back.** Dynamic Trees' cherry leaves drop `vinery:cherry` (2% a leaf, 10% at Fortune III; vanilla
   apples drop at a quarter of that, because cherries are the only source), so the cherry, its bag and the four cherry
   wines are no longer hooks.
3. **Seasons.** Vinery's eight grape bushes and seeds grow in summer and autumn (Serene Seasons tags).
4. **Every Compat** makes nothing from `vinery:dark_cherry`, the cut wood.
5. **Neodymium** has its row in `material-roles.md` (Act 3, polarity). The Alex's Caves uranium merges are recorded in
   `families/materials.md`.
6. **`c:rubbers` stays empty** until the latex chain gives rubber its source (#54; `tfmg:rubber_sheet` is a hook). Then
   it takes `#c:ingots/rubber` and Mystical Agriculture's rubber crop opens at Act 7 (rule 9: no crop for a material
   with no first source).
7. **Waiting:** the radrock uranium ore joins the Act 8 mining tier tag when that tier exists
   (`mechanic:tconstruct:mining_tier_8`); the Exposure camera, film and lightroom station rows wait on the big-grid
   station files (#700, on main only); the steel wire item is its own issue. The lute strings keep `#c:nuggets/steel`.

## Rule 1 overlaps from the matrix (#432)

Each overlap the compatibility matrix found, ruled by its smallest fix. Applied rows are recipes off in the data pack and
cut or moved rows in the ledger; check_holes adds no hole.

1. **Fan sanding.** Dragons Plus' fan sanding is the one; D&D's sanding sail is cut (`fan_catalyst/sanding_sail` off).
2. **Heated basin.** Petrol's friction heater is cut (no verb past the blaze burner); the blaze burner (Act 1) and
   Diesel's liquid burner (Act 3) stay.
3. **Endless base ore.** The four ore-stone extruding recipes (asurine, crimsite, ochrum, veridium) are off. At Act 8
   Oritech's deep drill is the copper and iron source; Ore Excavation keeps its zinc, lead and water veins, and its
   copper and iron veins and drilling recipes are off. One endless source per ore. (Superseded 2026-11-30: Ore
   Excavation is cut, #1043; zinc and lead come from IE's finite veins and exile-ores.)
4. **Double jump.** Botania's Cirrus Amulet stays; Ars' jump ring is cut.
5. **Void a fluid.** Ars' Evaporate glyph (Act 3) is the one; Neo Vitae's void sigil is cut. The Sigil of Suppression
   takes the Evaporate glyph on its pedestal where the void sigil was.
6. **Traveller's gear.** Settled by twilight call 4 (fold its verbs into the magic accessories, draughts and perks);
   the ledger rows stay hooks until #126 does it.
7. **Item-vault skins.** Design n Decor's containers stay (many D&D recipes take them); Create Deco's 16 shipping
   containers are cut: their crafting, vault-dyeing, dye-blowing and wash recipes are off.
8. **Train-car pieces.** Windows: Train Parts' sliding window; Bells and Whistles' metro window is cut. Steps: Train
   Parts' steps (its slides are made from them); Bells and Whistles' door steps are cut. Grab rails, pilots and the
   rest of Bells and Whistles stay.
9. **D&D's faster machines.** The golden mixer (with its whisk), the industrial fan and the gatling breaker are cut
   under rule 2: each only ran Create's mixer, fan or drill recipes faster. The big-grid recipes (#700) that later brought the
   mixer and the fan back under `exile_core:big_grid/` ids are removed, and their ledger rows are cut (#994).
10. **Bees.** Settled by nature hook 8: vanilla bees fold into Complicated Bees' one genome. Recorded only.
11. **Nine-of-a-crop blocks.** Both stay: Farmer's Delight crates and Garnished nut sacks hold different crops, so no
    crop has two storage blocks.
12. **Chocolate.** `create:bar_of_chocolate` is the one plain bar (Confectionery has no second plain bar); Garnished's
    coated nuts and Confectionery's glazed goods are different dishes. Recorded only.
13. **Linked controls.** Create: Connected's 17 linked levers, buttons and the like move to Act 4 (engineering 22),
    beside the redstone links.
14. **Asphalt.** Diesel's crude-oil asphalt block is the one mix; D&D's mix is off and its colours take Diesel's block
    through `#dndesires:asphalts`. Plain `dndesires:asphalt` is cut for Diesel's block (#861): washing a coloured D&D
    asphalt gives Diesel's block, and the dye-blowing sets take it.
15. **Drying racks.** Already done: Petrolpark's rack is off; Twilight's stays.

## museum prestige (#756)

1. **A donation is a trophy hung inside a room the rules type as a museum** (`RoomsAt.typeNear`, one scan when it is
   hung). Hung anywhere else in town it still wards, but is no exhibit.
2. **Each species counts once, for good.** A second exhibit of a species adds nothing, and taking one down does not
   take the donation back (`Settlement.exhibited`, `prestige()`). Prestige has no reader yet; the inspiration doc's
   use (an arrival condition for some residents) comes with the first resident that asks for it.

## relief between towns (#511)

1. **Aid moves at once, between market stocks.** When a disaster strikes, each town linked by road with stock above
   its own target sends half its surplus toward each relief ask. No cart or merchant leg carries it yet; the road's
   traffic is the story. An escorted aid leg (counting as `DEFENDED_TOWN`) is a later slice.
2. **Neighbours fill at most half of an ask.** The rest is the players' to bring, so relief stays a player's verb,
   and aid alone never closes an ask. Aid counts toward "not abandoned".
3. **Standing is one number per pair of towns, the same both ways** (`relief/TownTies`), +10 per aid sent, -5 with
   every road neighbour when a town's relief lapses with the town abandoned (#901), so a neighbour that aided still
   ends ahead. Migrants and refugees weigh it: each point counts as half a point of mood among the towns that would
   take them (`Migration.STANDING_MOOD`); it never makes an unfit town fit. Circuits and road building don't read it yet.

## trophies hung before a town (#367)

**Trophies already hanging when a town is founded ward it.** Founding looks once at the block entities of the town's
loaded chunks (heads and banners are block entities, so no block-by-block scan; nothing ticks). They are not museum
donations: only hanging one in a museum is. A trophy in a chunk not loaded at the founding still needs re-hanging.

**A trophy held by a stand is mounted where the stand is.** Supplementaries' pedestal and statue and Mannequins'
mannequin and statue are `#exile_core:hunt/trophy_stands`; a trophy one of them holds wards and exhibits like a placed
head or banner, and counts at a founding. A stand is read without knowing its mod: a container directly, anything else
through its saved items (Exile Core `hunt/TrophyStands`). Stands take items by a right click or their own menu, so
using one looks at it again the tick after and when its menu closes (`TrophyWard.recheck`); breaking either half of a
mannequin takes its trophy down. A pelt rug on a pedestal still only exhibits. Adding a stand is one tag line.

## Commons and Command, wave 3 (#909, #754, #898, #899, #486, #682)

1. **Grime (#909) raises what townsfolk sell, not what they pay.** A grimy customer pays x1.2 for lots and
   specialist wares; the town still pays the market price for what it buys from them. Grimy and sick is refused like a
   hostile customer: no talk, no shop, sold out through a Trading Post.
2. **Menders fetch on foot (#898, #899).** A mender walks to the store that holds the block before carrying it to the
   gap. Menders and the post's panel look at the stores within 32 blocks of the centre of the gap's 8-block cell, one
   scan per cell; a store two cells share counts for both on the panel. Pack animals' packs aren't walked to (they move).
3. **Commission rewards sell for 400 copper, one a day (#486)** unless the commission file sets `copper` (0 never
   sells), at the seller's mood like wares.
4. **Feelings fade a point a day toward neutral (#682)**, Relationship's DAILY_DRIFT wired into the daily step; a
   townsperson's regard for the player they married never fades. A feeling faded to 0 is forgotten.

## Ian's calls, 29 Nov 2026 evening (#71, #741, #803, branches)

1. **Redwoods fell by size (#71).** Young and mature redwoods become Dynamic Trees species and pay Logging per tree
   like every DT tree. Great and elder redwoods stay ours (the 7x7 trunks, hollow elders with rooms and loot) and
   pay their own per-tree Logging when felled. Nature hook 9 (#812) covers the DT species half.
2. **The Starfall Wiki has two builds (#741).** The player build, the default and the one CI publishes, has no skill,
   perk or feat pages and no skill names in gate lines (discovery-first). A reference build keeps them, for us.
   The Compendium follows (#839, default call): its player build rewrites every skill, perk and branch mention in the
   design tabs as practice ("with practice", "practised farmers"), drops the Alchemy skill section and every table's
   Skill column, and `--reference` keeps the design text. The rewrites live in `tools/encyclopedia/book.json` → `player`.
   The wiki's player build also leaves out the Ledger notes guides (`docs/progression/families/*.md` and this file):
   they are our design notes and name skills about 110 times; the reference build keeps them (#741, default call).
3. **Ledger levels stay descriptive (#803).** Only crafts that need a gate get an `exile/recipe_skills` rule (grafting
   at Farming 10 is the first). `build.py` does not write gates from the ledger, so no balance pass blocks on it.
4. **Unmerged session branches merge now.** `claude/paragliders-weathering-wave` and `claude/undergarden` (PR #630)
   land on main, so their blocked issues can move.

## Core climate, rest and hygiene numbers (wave 3 core-a, 29 Nov 2026)

Draft numbers under rule 10 (don't block on balance); tune in playtest (#672).

- **Rested (#854):** a night in your own bed counts as two nights; a Vigil draught active on a day stands in for that day's night; a player seen for the first time starts rested.
- **Grimy (#855):** rotten flesh, night soil, Farm & Charm fertilizer, the composter and wading in swamps make you grimy; soap or rain washes it (plain water doesn't). Grimy hand food (raw and campfire tier) gets +0.15 poisoning chance; townsfolk prices x1.2 (#909).
- **Grappling hook (#824):** half the configured reach at Agility 1, full at 50, 1.5x at 99.
- **Thermals (#876):** +0.06 lift per tick right over the heat, fading to nothing over 24 blocks; wings only (Paragliders keeps its own updrafts).
- **Lightning (#876):** each metal piece adds 1.5% per 10-second check, capped at 12%; a rod makes the strike harmless (#911).
- **Lead lining (#828):** three lead ingots, one upgrade slot; one lined piece is enough.
- **Loom (#829):** 3 Tailoring per pattern woven. **Grape stomping (#853):** 3 Cooking per batch.
## structure loot by place (2026-11-29; #725, #726)

Ian asked to "rebuild loot tables across all structures accordingly", after every biome and dimension was given its
ring or act (docs/biomes.md, "The whole map"). Built by `tools/progression/structure_loot.py` from
`tools/progression/structure_loot.json`: 966 chest, archaeology, pot and spawner tables from the installed pack, 743
in the overworld (686 graded by ring), 80 in the Nether, 59 in the Aether, 44 in the Twilight Forest, 34 in the End,
6 in the Otherside. Defaults applied, all reversible in the JSON:

1. **Loot holds the act of where it stands.** Biomes are now spread through every ring, so a mod's structure can
   stand anywhere: the ring the chest stands in decides, not the structure. An overworld table holds one copy of its
   pools per act behind the new `exile_wilderness:ring` loot condition (rings whose copies match share one). Another
   dimension's table rolls that dimension's act. Ring acts: Wake 0, Settling 1-2, Frontier 3-4, Hardlands 5-6,
   Outlands 7-9; dimensions: Nether 4-6, Twilight Forest 4-7, Aether 5-7, Otherside 6, End 8.
2. **A structure's own tier sits inside its place's range.** The tiers the families set (Trek's rare 2 and very rare 3,
   Alex's Caves by cave, the Aether's bronze 5, silver 6, gold 7, Twilight Forest by boss, Incendium's castle 5,
   vanilla's stronghold 4) are raised to an outer ring's floor and lowered to an inner ring's ceiling: a very rare
   Trek find in the Wake is Act 0, and in the Settling Act 2. A table with no tier rolls its place's floor.
3. **The ledger decides an item's act and its cut.** The rules read Exile Core's progression data (44,854 rows), not
   the old hand list: a cut item's slot takes the act's materials, so a chest keeps its odds (rule 9). Contents inside
   containers (bundles) follow the rules too.
4. **Every structure chest gets the act's coin pools** (the vanilla family's: copper always, silver from Act 2, gold
   from 5, a diamond chip at 8), not only vanilla's. Coins enter the world through loot, so a mod's chest pays like a
   vanilla one. Archaeology, pots, spawners and pools injected into another chest get none (that chest has its own).
   The amounts are balance numbers, not calls.
5. **No brewed potions or vanilla arrows in any structure** (the vanilla and Aether families' rules, now everywhere:
   arrows are hidden because Tinkers arrows replace them); water bottles stay.
6. **Hand-made tables are kept.** An override someone wrote by hand (Apotheosis's gem dust and timeworn fabric, the
   vanilla family's Tinkers casts in place of gear, the Lost Castle's herald pool, the Aether's dungeon rewards: 66
   tables) is saved under `tools/progression/structure_loot_bases/` and graded instead of the mod's own table.
7. **A world without the ring layout rolls the innermost act** (the Wake's pools carry `"default": true`), and a chest
   beyond the last ring rolls the Outlands'.
8. **Not rebuilt:** our own landmarks (written for their ring), Creating Space's (unreachable), and the mods pack-run
   lacks: Goety, Eternal Nether, Goety's Delight, Superb Warfare, Weapon Master (#725). Older generators that still
   write single-act chest tables are #726. In-game check of the ring condition: boot test deferred to #632.

## gun forms (Ian, 2026-11-29: "go full borderlands" on gun components)

Design in `docs/gun-forms.md`; data from `mods/exile-tinkers/tools/gen_gun_forms.py`.

1. **Forms on the three parts, no new part items.** A form is the row a part was forged or carved from, carried as a
   component, so the bench, plans, vise and repairs need no change. Options: (a) forms on barrel, lock and stock;
   (b) new sight, magazine and muzzle parts. Applied: (a); Iron's modifiers already fill the sight, muzzle and
   magazine slots (scope, suppressor, bayonet, mechanical repeater) at the vise, and a second way would break rule 1.
2. **The lock is the house, and a house's signature is a condition.** Iron's modifiers already own the flat verbs
   (elements, explosions, seeking, ricochet, piercing, scatter, ammo saving), so a house turns one on only while
   something is true: airborne, braced, sprinting, hurt, after a kill, steady fire, a pause, the last round. Eight
   houses; barrels and stocks are trade-offs (rule 2: sidegrades, not tiers).
3. **Rarity is the grade, colour-coded; relic beats grade.** Worn grey, Common white, Fine green, Superior blue,
   Masterwork purple, Relic orange. No separate rarity roll: how well it was made is how rare it is.
4. **Guns never drop; parts do.** Raiders 5% (killed by a player), bosses 35% for their relic at Superior or better.
   Options: a relic on every boss kill, or once per player. Applied: 35% per kill, a sensible default to tune.
5. **Houses open at Act 1, with no act gate.** They are sidegrades; the guns' own plans and fittings keep the acts.
6. **Original names.** Kickwell, Steadman, Harrow, Lastwick, Spitefire, Redhand, Bracewright, Endmark; relics Last
   Toll, Quenchbore, Damper, Leeward, each echoing its boss's signature verb.
## gear lane, wave 3 (#841-#844, #849, #850)

Defaults applied, Ian to confirm.

1. **Cut vanilla gear in loot becomes Tinkers gear (#841-#843).** `tools/progression/scrub_gear_loot.py` (a post-pass
   in regen.sh) rebuilds every cut vanilla piece a loot table can roll as the gear ledger's `replaced_by` tool, with
   fixed materials by the tier it stood for: wood, rock, iron, rose gold for golden (gold has no head stats), cobalt
   for diamond and manyullyn for netherite (Tinkers' own tier ladder), copper over leather for leather, iron over
   leather for chainmail. Enchantments, damage and trims on the vanilla entry are dropped. Option: replace the piece
   with the act's material instead of a tool.
2. **Mob-equipment tables keep their bows, crossbows and tridents.** Skeletons, drowned, pillagers and piglins shoot
   only with the vanilla class (as with vanilla spawns, #145); Loonium sets every worn slot's drop chance to 0, so the
   player never gets them. Melee weapons and armour on those mobs are Tinkers builds.
3. **Thunderstrike's rune (#849).** The Cumulonimbus drops 1-2 air runes on a player kill; the rune is kept (Act 3).
4. **CGS's gunpowder (#850).** Its charcoal dust, its gunpowder-from-dust and its magma-block sulfur crushing are off
   with the dust and sulfur they make; gunpowder stays chemistry's (`tfmg:mixing/gunpowder`, docs/guns-and-brewing.md).

## Mod verdicts, wave 3 mods-a

The accepted late-game rows of #451, wired in by `tools/progression/generators/_waves/fit_wave3_mods_a.py` (retired 30 Nov,
#1293: its rows are hand-kept now; edit them in the ledger). One call per mod; each names the mod's one verb.

1. **Schematic Energistics (#866): keep.** Verb: the schematicannon prints from the ME network and autocrafts what is
   missing. Its recipe needs only AE2 parts (Act 7), so Act 8 is held by Engineering 55 at the engineering bench:
   copying a build stays Create's schematics, and mass printing from storage comes a step after the network opens.
2. **Ars Creo (#862): keep, Starbuncle Wheel cut.** Verb: a moving contraption casts (turrets, jars and braziers that
   ride). The wheel is a second rotation source (rule 1), cut by a recipe rule on its id, which also catches Create Ars
   Nouveau's copy of that recipe. The wave proposed Act 6, but the mod adds no item to gate: a turret on a contraption
   works from the first turret, so the ledger says Act 3. It fills no Act 6 cell.
3. **Create Ars Nouveau (#863): keep the Sorcerer Blaze Burner only.** Verb: Source as Create heat (Heated on Source,
   Superheated with four source tubes), on the heat ladder beside the blaze. Act 7 by recipe, as the wave asked: certus
   quartz (it stores Resonance charge) replaces the source gem step of the source engine that converts a burner. Cut:
   the four Source mechanical machines and the brass whisk (rule 2, the same machine faster), the Source tank (rule 1,
   the Source jar with the Resonance Bridge's fluid face), and its mixer recipes that make essences, pods and source
   gems a second way (rule 1). Kept: magebloom crushing (the same recipe on a faster machine), polished amethyst, the
   casing and encased shafts (a casing look). It also overrides seven Ars recipes, gold to brass; gold is the metal of
   inscription and brass of mechanisms (material-roles.md), so Ars' own recipes are restored at those ids. The
   recipes it ships for mods the pack lacks (Ars Technica, Create Ages, Starbunclemania) are removed to keep the log
   clean.
4. **Not Enough Glyphs (#864): glyphs only.** Verb: more glyphs for the same three books, the signature one the
   contingency (a stored spell that fires when its condition happens). Each glyph keeps its own tier, so its act is its
   book's (novice 3, apprentice 5, archmage 8), as Ars' glyphs are; the contingencies are held to the archmage book by
   dragon's breath in their recipe, as Linger and Wall are. Every glyph recipe costs no XP (rule 8). Its recipes'
   cut gear and emerald become an armour stand, an iron ingot and an item frame (rules 6 and 8). Cut: the Spell Binder
   (a second spell book), Plow (the hoe's and Harvest's job) and its armour threads (Ars' threads are cut). The wave
   placed it at Acts 7-8; most of its glyphs are tier I and II, so it fills Acts 3-5 as well as 8.
5. **Ars Additions (#865): three pieces.** The Ender Source Jar (verb: one Source pool reachable from every Ender jar;
   Act 8 by its popped chorus fruit), Retaliate (the spell lands on whoever last hurt you; tier III, its netherite
   sword becomes an ingot) and the Wixie Enchanting Apparatus (the apparatus automated). The apparatus is made in the
   world from a wixie charm, so it comes at Act 4 with the apparatus, not 8. Also kept under rule 3: the sourcestone
   and smooth sourcestone wall, button, door and trapdoor, which Ars' own family lacks. Cut by one `ars_additions:*`
   rule with a `keep` list: Mark, Recall, the reliquary, warp scrolls and the nexus (no teleport, #29), the warp index
   (AE2's wireless terminal), the chunk-load ritual (Outpost Deeds), the locate ritual and wayfinder (survey maps),
   the twelve charms (the accessory pool), the haversack, the XP jar (rule 8), the source spawner (rule 5), the
   advanced dominion wand (rule 2), the memory crystal, the imbued parchment, the reach thread, codex pages, its
   lanterns, chains, carpet and cracked stone (Immersive Weathering cracks stone). Its three structure sets are at
   frequency 0. Its Minecraft range is `[1.21,1.21.1)` in every release; others run it on 1.21.1, so the #632 boot
   confirms it loads.
6. **MES (#867): keep.** Verb: things to find on the outer End islands after the dragon. Its biome tag included
   `#minecraft:is_end`, the dragon's island too, so it is narrowed to the outer End's four biomes (and
   `#c:is_outer_end_island`). Its nine loot tables join the End place in `structure_loot.json` and are rebuilt to
   Act 8; `structure_loot.py` gained `--only GLOB` so one new mod's tables can be rebuilt without a full pack-run.
7. **Wither: Reincarnated (#869): try.** Verb: the Act 7 rung's fight made memorable and fair (bosses are the
   exception to lean). It adds no items: the Nether Star stays the Wither's own drop and feeds Act 7 (starsteel, the
   beacon, the AE2 controller); the vanilla entity table stays empty. Its config stays at defaults; its toggles
   (`disable_wither_laser_attack`, `vanilla_wither_phases`, `wither_changes_time` and others in
   `witherreincarnated-common.toml`) are the fallback if the playtest finds the first phase too rough on the arena.
8. **DnT Ancient City Overhaul (#870): try.** Verb: the Warden's city becomes a place to explore. It is a data pack
   in a jar that replaces `minecraft:ancient_city` and its pools; its city centres keep reinforced deepslate (the
   Otherside frame) in their palettes, and the frame's shape is the playtest's check. Its five new tables are tiered
   Act 6 in `structure_loot.json`, as vanilla's ancient city chests are, and rebuilt with `--only`. Its illager
   mansion tables duplicate Dungeons and Taverns' own, which the pack already rebuilds, so nothing changes there.
9. **Better Fishtanks (#873): try at Act 4.** Verb: keep live fish. The tank (workbench), aquarist table (carpentry
   bench) and fish bag are gated on Fishing 22; decor and fish food come from the table. Hooks: Tide's fish (not its
   sharks or boss fish) and the pack's small water critters join `betterfishtanks:catchable_fish`; its mini shrimp,
   added to the vanilla fish table, becomes a Tide catch through Tide's own auto fish data. Its egg drops are set in
   `betterfishtanks-common.toml` to sea things (no diamonds, emeralds, books or hearts of the sea), the emerald cave
   decor is cut, and the aquarist villager is a Commons fisher, so its random fish bag (a trade) is hidden. That the
   config's `[eggLoot]` section is kept on load is a boot check (#632).
10. **Immersive Engineering family (#796): the audit applied.** 715 ids: 241 gated, 64 merged into the pack's one
    item of each element, 390 cut, 19 hidden. Defaults beyond the audit: HV wire waits for aluminum (Act 9), since
    its connectors, coils and transformer are aluminum; capacitors are cut (CA's accumulator stores charge); the
    blueprint workbench is cut, so the electronic component (the transformers' part) is a plain recipe at the
    engineering bench. Four kept recipes took a cut input and are swapped at the same id: the radiator takes copper
    plates (not constantan), the preheater an LV coil (not the furnace heater and pipe), the survey tools leather
    (not hemp fabric). Treated wood (Act 3) takes TFMG's creosote. Sheet metal, metal posts and IE concrete are
    kept as looks; folding them into Chipped groups is a follow-up.

5. **The Undergarden's metals (#616).** Froststeel's verb is **Shatter** (half again the damage on a target with frost
   on it), not Chill, which was Tinkers' Freezing: Freezing sets the frost and froststeel breaks it. Utherium keeps
   **Rotbane** (+3 damage to rotspawn) and forgotten metal gets **Homeground** (+3 damage to the Undergarden's
   creatures outside `c:bosses`, +4 mining speed in its stone), which is what the forgotten tools did. Froststeel and
   forgotten metal are forged (Act 4 cold-quenched, Act 5 hot-worked at a seething blaze); utherium is a crystal like
   zanite. Cloggrum stays a building metal (undergarden call 2). The Forgotten's pickaxe and broad axe have
   forgotten-metal heads. Options: froststeel as an ice cutter (ice drops whole), or Chill kept and Freezing hidden.

## Core, wave 3 core-b (29-30 Nov 2026)

- **Monster levels (#671):** bands live in `exile_core/exile/mob_levels/*.json`; the most specific wins (the creature, then its structure, then the biome, then the dimension), and the level is rolled evenly in the band. The ledger's "level band A-B" mob rows become per-creature bands (`ledger.json`, generated by `build.py`); places are hand-written (`aether.json`: the Aether 36-45, bronze dungeon 36-45, silver 45-55, gold 55-65). Creatures placed by world generation take their level the first time one is asked for, since their spawn runs off the server thread. The Overworld has no place bands yet: its creatures with no ledger band still count as your level; ring bands are a follow-up.
- **Kitchen surfaces (#708):** Cooking XP per item made: 1 for a cut on Farmer's Delight's board, 2 for rolling on Ube's baking mat, 4 for a pressed wheel from Meadow's cheese form (it takes the longest). The board and mat pay only for food (in the food table or edible), so an axe stripping a log trains nothing. The cheese form pays its taker, the one who works the crank and lifts the wheel; a hopper's take pays no one.
- **The vessel rule (#704):** each vessel goes in-world by a small mixin just before its own screen opens, calling Core's `HandFed` (as the keg did for #498), not by a block tag that blocks the menu. Why: the mods do useful things before their screens (Farmer's Delight's pot serves a portion when you use the meal's container, and a sneaking empty hand sets its tray), and a tag-level cancel would swallow those. The pot keeps its own heat and timing; no stir verb (it would be a sound with no rule behind it).

## Ian's calls, 30 Nov 2026 (#902, #812, #868, #871, #616)

- **Game slots (#902):** GameTest servers get a second slot of their own: one game (client, server, boot, runData) plus one GameTest run at most.
- **Dynamic Trees for modded woods (#812, #656):** we write our own addon, maple first; the beta "Dynamic Trees: Universal Compat" mod is not used.
- **Immersive Machinery (#868):** not with Immersive Aircraft. Add a thematic replacement that fills its Act 6 role without needing Aircraft.
- **Oh My Meteors (#871):** meteors start when the Ender Dragon dies (the Second Starfall); Exile Core switches them on, and the mod waits for that hook. Its meteor cat stays as a rare critter with a bestiary entry and a Systema name.
- **Froststeel (#616):** its verb is Shatter (1.5x damage on a frozen target, paired with Tinkers' Freezing).

## nature: Mystical Agriculture for the pack's own materials (30 Nov 2026)

Ian: "make sure Mystic Ag is thoroughly supported throughout all the new content we're adding." Details in
`families/nature.md`, "The pack's own crops".

1. **Which materials get a crop.** Options: (a) every material with an item that is mined, grown, smelted or alloyed
   (35 crops: Undergarden, Aether, Exile Frontier, Alex's Caves, Goety, Oritech, Create, Tinkers, ChemLib, Big Cannons,
   Iron's Spells); (b) only metals. Recommend (a): rule 3 (logical completion), since MA already grows iron, tin and
   bronze. Applied: (a). Mob and boss drops, loot-only war metals, coins and processed forms get none.
2. **Act 9 metals (titanium, tungsten, prometheum).** Options: (a) Agradditions' insanium grade (Act 9); (b) pure grist
   with an act override. Recommend (a): the grade's act is the material's. Applied: (a).
3. **Seasons.** Options: (a) resource crops grow year-round; (b) a season per material. Recommend (a): an infinite
   source that stops in winter isn't one, and per-material seasons add numbers, not verbs. Applied: (a).
4. **Cast iron.** It now has its own crop; the pig iron crop stays hidden (nature design call 1 settled).
5. **Rubber.** `c:rubbers` holds the rubber sheet, so MA's rubber crop opens (Act 7). Applied.

## alchemy wave 2 verbs (#718, wave 3 magic lane, 30 Nov 2026)

Defaults under rules 2 and 10 (verbs, sensible numbers); tune in playtest (#672).

1. **Bulwark** is "your shield can't be knocked down" (axes and shatter oil don't stop your guard). Shield blocks cost
   no stamina in the pack, so "blocks cost no stamina" had nothing to waive; this pairs it with shatter oil.
2. **Numbers:** scholar's draught x1.25 skill XP; bloodrage up to +100% attack speed at the brink; starfire burns 5 s
   and relights in water; silver oil x1.5 on the undead; sapping oil 5 Resonance per grade; sleep oil's third hit
   slows a beast to a stop for 30 s; shatter oil downs a shield for 3 s; ashen sets you alight for 8 s at one heart;
   lodestar's stars sit 24 blocks out, 6 up; bloodhound trails last a minute; hive bees come from 16 blocks and grow
   a bee-growable crop you pass (15% a second).
3. **Thrown tonics act on the creature they hit:** broody (a hen lays now, then every one to two minutes for a day),
   molt (wool, a feather, a scute or a horn), bellwether (its kind follows it for a day), binding curse (no
   teleporting). Drunk, broody and molt act on animals around you and bellwether on the nearest one.
4. **Stormproof** stops lightning's harm and fire; "a strike charges your gear" waits for a gear charge to exist.
5. **Ruddle's banes** are nausea, blindness and weakness for 30 s, beside three random draughts outside tolerance.
6. **Wave 1 verbs wired with these (#86):** keen 10% a grade to turn a swing critical; thrift returns one arrow in
   five to the quiver as it leaves (that arrow can't be picked up); arcane +15% school power a grade; flow 2 Resonance
   a second a grade; magnet pulls loose items from 6 blocks plus 2 a grade; hush turns away half the natural spawns
   within 32 blocks; musk turns hostile creatures within 16 that can see you onto you; angler's +15 fishing power.
7. **Chum** baits the drinker's own line: for three minutes your bites come two lure levels faster (Tide's lure bonus),
   whether you drank it or were caught in its splash. Baiting a patch of water would need a place-bound bite rule
   Tide doesn't expose. Turnabout waits for animal sexes and coax for the keystone herbs' bloom (#58).
8. **The last wave-2 draughts (#1029, 30 Nov 2026).** Stillwing works on every creature that flees players through
   vanilla's avoid goal (rabbits, fish, cats, mods' critters that use it), not a critter list. Mothlight draws
   `#exile_core:drawn_to_light` (bats, the Butterflies mod's moths, fireflies, dragonflies, flies) from 24 blocks at
   night to the drinker; it is drunk, not a lingering cloud, since custom brews make no cloud. Saltblood (Ian's call):
   water breathing and half a heart every 4 s while in water in an ocean biome. Kindle: the drinker is a lit fire
   (`Heat` reads FIRE) for blocks within 4: alchemy cauldrons, a keg's heat count (+1), kilns and forges through
   `Heat.at`, and frost on crops. Overflow: refills past the bar (stars, mana flasks, flow) are held up to half the
   bar and pour back as you cast; the held Resonance is lost when the flask ends. Stride: a double-tapped direction
   key dashes 1.1 blocks a tick that way for 15 stamina, then rests a second (double-tapping forward also sprints, as
   in vanilla). Tailwind: the boat you steer gains about half again its top speed while you row ahead, and a
   paraglider is pushed the way it faces, up to the glider gust's top speed. Empath: the townsperson you look at
   within 8 blocks shows a mood dial with their lowest need's token (bread, bed, crafting table, torch, bell).

## Exile Genomics, crops first (#54, 30 Nov 2026)

Ian: "Can we extend genetics to crops so I can be monsanto?", then "Let's start implementing it. We can call this
'Exile Genomics'." Design and code map: docs/genomics.md.

- **Crops before bees.** The one genome lands with crops: they need only our own code, while bees need the Complicated
  Bees fork. Bees join the same genome later (#54 stays open for them).
- **Its own mod.** `mods/exile-genomics` holds every breeding hook (crops now; bees, trees and livestock later), and the
  genome is pure rules in `libs/exile-rules` (`genome` package). Core gets one small seam: `ExileServices.cropTraits()`,
  which its frost and dry-field rules ask.
- **Three crop genes, each a verb or a plain multiplier the design already named:** yield, growth, hardiness (grows
  through frost, or unwatered in a dry place). Improved alleles are dominant, so a cross of two true lines shows the
  best of both. Flavor waits until dish quality can read it (no gene without an effect).
- **The Monsanto loop is plain Mendel, not sterile seed.** Hybrid vigor (+40% yield, +25% growth at full
  heterozygosity) fades as saved seed breeds true, so buyers come back for hybrid seed. Deliberately sterile seed was
  turned down: it breaks the design's "lines don't die out".
- **Alleles come from places.** Gene-less seed is a landrace of its climate (frost hardiness in the cold, drought
  hardiness in the dry), so the first varieties come from travelling.
- **Crossing by neighbours.** Each seed's pollen donor is a same-species crop north, south, east or west of it, else
  itself, so a checkerboard of two lines gives all hybrids. Potatoes, carrots and onions are clones.
- **One harvest path.** A global loot modifier, so breaking a crop, RightClickHarvest (which replants from the first
  seed, so a hybrid can't be kept by replanting) and Create's harvesters all agree.
- **Resource crops carry no genes.** Mystical Agriculture and Agradditions are excluded in the crop kind's data, so
  genes never multiply ore essence (finite world).

## Mod verdicts, wave 3 mods-b

The small mods of #274 Parts 2, 4 and 5 (DESIGN-CALLS "Games and mods, 29 Nov") wired in, with Ceramics (#776). Content
rows are written by `tools/progression/generators/_waves/fit_wave3_mods_b.py` (retired 30 Nov, #1293: its rows are
hand-kept now; edit them in the ledger). One call per mod; each names the mod's one verb.

1. **Mouse Tweaks (#882): keep.** Verb: moving items by drag and scroll in the screens we keep. Client only, no
   content, defaults kept. Its one risk is the 1x1 inventory and pack frames; that look goes to the playtest (#672).
2. **Create: Train Perspective (#883): keep.** Verb: the camera leans with the train you ride. Client only, no
   content. Budget: one camera transform per frame while seated on a train, so no row of the #36 budget moves
   (`BOOT-TEST.md` fps table); measured with the rest in #344.
3. **Better Clouds (#884): cut 2026-12-07** (Ian, #2668: its band sat under the Welkin's cloud layer and its cubes showed on a Mac; the layer's underside and WS&T's storm fronts are the sky's clouds, vanilla's are off in the overworld). Was: **keep, in place of Simple Clouds.** Verb: clouds with volume, the weather you can see
   coming. Simple Clouds was never pinned, so nothing leaves. Client only. Budget: it replaces vanilla's cloud pass
   rather than adding one, and its distance follows view distance, so the 12-chunk budget holds (`BOOT-TEST.md` fps
   table). Under the pack shader it keeps drawing (Iris support on by default); its Complementary Reimagined preset is
   chosen at the playtest (#672), since its config file format is the mod's own and a wrong one resets.
4. **Simple Backups (#885): keep, server only.** Verb: the world backs itself up. Full backups every two hours, 12
   kept (one day back), 40 GB cap, one after the last player leaves, no chat line (feedback stays diegetic). Partial
   backup types are off: they need their full backup kept, and the keep count deletes oldest first. Retune the timer
   and cap once the host and the world's size are known.
5. **Snow Under Trees (#879): keep, defaults kept.** Verb: snow lies under the canopy as well as in the open, by the
   season. Checked against the jar: the generated half is a biome modifier (snowy biomes only); the live half runs on
   random ticks only while `level.isRaining()`, then asks Serene Seasons whether this spot is cold enough this
   sub-season and melts by its melt chance. Defaults fit, so no config file ships. The live half barely runs under
   Weather, Storms & Tornadoes (vanilla's world-wide rain is off most of the time, #510), so Core's
   `SnowUnderTreesSkyMixin` (#1034) lets its tick run under a local engine and keeps only the spots a storm is
   precipitating on now, as `Sky` says. Pinned on both sides, since it registers a biome modifier type.
6. **Nyf's Spiders (#887): try, behaviour only.** Verb: spiders climb walls and ceilings as spiders do. No content
   and no rows. Its mixin targets vanilla's `Spider` class, so cave spiders and any modded spider that extends it climb
   too; mobs with their own classes keep their own movement. Defaults kept. What would end the trial: its 3D path
   finder costing server ticks where spiders crowd (spawners, the Splinter Matriarch's brood), checked at #672.
7. **Chalk (#877): keep, Act 0.** Verb: marks on any block face, notes friends leave each other (idea 11). The stick
   comes from calcite or the Wake's chalk stone (`exile_wilderness:chalk`), one for one in the grid: our recipe takes
   both, so the Chalk Downs feed it as the inspiration wave asked. The chalk box stays (it carries eight sticks and
   draws from them); its Create-cardboard recipe is a second recipe for one output (rule 1) and is off. Chalk 2 dyes
   the one stick by component, so the sixteen coloured 1.x sticks and mark blocks are hidden (kept only so old worlds
   load). Its chest loot (a few sticks in villages and dungeons) stays: an Act 0 item. Supplementaries' blackboard
   is a different job (a drawn picture on one block), so both stay.
8. **Fairy Lighting (#878): keep, Act 1.** Verb: decor strung between two points (lights, bunting, letters,
   garlands). No other mod hangs a line between two blocks, so nothing merges. Each light and pennant is a look on
   the one string and is dyed in the grid. Its oil, candle and incandescent lanterns also place as lamps: those are
   looks of the lamp job Macaw's owns (decor 4-6), kept because they are the string's own lights. The ladder has no
   recipe (a creative reach helper) and is hidden. Act 1 from its iron and gold nuggets; glowstone is only the
   optional twinkle (Act 4), checked in its recipe code (`FLCraftingRecipes`: glowstone is an auxiliary ingredient).
9. **Banner Flags (#880): keep.** Verb: a banner flies from a pole as a waving flag; hunt banners fly over a town,
   as #299 planned. A data pack in a NeoForge jar: no items, one mechanic row. Its own hidden trigger advancements run
   its functions and stay; the visible "Gurkis Datapacks" tab of tips is hidden (rule 4: the Ledger explains), by
   overriding its nine `gurkis` advancements with no display and an impossible criterion. Cost: a tick function that
   runs every tick and walks the flag item displays every seventh; fine for a town's flags, checked at #672.
10. **Fast Item Frames (#881): cut (2026-11-30).** It was kept for dyed and invisible frames drawn as blocks, but
   Botania declares it incompatible: frames turned into blocks break Botania's item-frame filters (hopperhock,
   corporea funnels), and the loading screen warns about it at every launch. Botania's verbs outrank a cheaper
   frame; More Culling still culls frames and vanilla's item and glow frames stay. Mod, ledger rows, matrix
   entry, hidden tags and fit removed.
11. **Mannequins (#886): try, Act 0.** Verb: armour and held items shown in a pose you set, and a training dummy you
   strike to try a swing. The XP check passes from the jar: the mannequin is a block entity; its one entity type
   (`mannequins:dummy`) is built only on the client to draw it and is never added to a server level, so no
   `LivingIncomingDamageEvent` reaches Core's skills and no orb drops (Core cancels orbs anyway, `VanillaXpRemoval`).
   The bestiary and Systema checks ignore it (#1036, checked against the source): it is registered as
   `MobCategory.MISC`, which `BestiaryBook` skips, and has no spawn egg, which `gen_systema.py --coverage` needs.
   The statue is the mannequin's stone look, not a second job; Supplementaries' statue (a player figure holding an
   item) stays beside it. Rule 1 says one armour display: the vanilla armour stand keeps its row while Mannequins is a
   release candidate (never leave a hole); when the trial passes, the stand's recipe goes, replaced by the mannequin.
   Its pose editor is a screen, allowed as a tool's settings (rule 4), like the Chipped benches.
12. **Ceramics (#856): cut, not added.** The clay bucket's verb, water carried before iron, is already Meadow's
   wooden bucket (Act 0, planks, breaks on lava), which #776's call missed; one mod per job (rule 1). It also cannot
   load: Ceramics 1.9.0 (the only NeoForge 1.21.1 build) requires Slime Knights' Mantle, and the pack's Neo Mantle
   (Neo Tinkers' library) registers the same mod id `mantle` but lacks 27 of the Mantle classes Ceramics calls
   (`BlockEntityPacket`, the deferred-register holders and more), so pinning both is a duplicate-mod crash and
   pinning either alone breaks one. Its other pieces were already cut by #776. Reopen only if Neo Tinkers moves to
   upstream Mantle.
13. **Nuclear Radiation, borrowed (#875): the dose rule lands in Core's sickness, the Geiger counter is next.** The
   mod stays out (its HUD is a second meter); its model comes in. A fifth sickness, radiation sickness, from a new
   exposure trigger `radiating`: each source block entity in range gives `activity / distance²` a second, halved by
   every block on the line between (lead blocks, concrete and water three times), rule `body/Radiation` in
   exile-rules. Source: Oritech's reactor fuel ports (`#exile_core:exposure/radioactive`; Oritech is the one fission
   reactor, Act 8), activity 0.03: about 30 s on top of an unshielded port, 5 min at three blocks. Protection: worn
   `#exile_core:radiation_shielding`, which Tinkers lead lining counts as (one lined piece, a tenth of the dose), the
   same hook as Resonance shielding. Cure: a town healer, like Resonance sickness (another system than its source);
   effects: slower healing, less stamina, nausea. Draft numbers (rule 10). The Block of Redstone's cell sickness
   (Hunger and Weakness near a charged cell) now stops for a player wearing radiation shielding, as the earlier call
   "Cell sickness and lead lining" planned; it stays its own effect, since cells are plain blocks the scan never sees.

## Ian's calls, 30 Nov 2026 morning (#886, #875)

- **Armor stand (#886):** when the Mannequins trial ends as a keep, the vanilla armor stand recipe is cut.
- **Radiation sickness (#875):** cured by a dedicated alchemy brew (iodine / rad-away), not by the town healer (#1037).

## Wilderness, wave 3 (30 Nov 2026)

Draft numbers under rule 10; tune in playtest (#672).

1. **Specimens:** tors in granite give quartz point or beryl crystal; in andesite, pyrite cube. Erratics: diorite gives quartz point, tuff a geode nodule, deepslate a pyrite cube. 3% of top cells.
2. **Deadfall critters:** stag beetles (30%); redwood deadfalls banana slugs and stag beetles (35%); at most 2 per log, never despawn.
3. **Crater lake catch (#789):** rainbow trout 30, brook trout 20, crystalline carp 12, sturgeon 5, within 12 blocks of tuff above y 63.
4. **Warm springs (#786):** the outdoor reading is at least 15 C within 6 blocks sideways and 3 up or down of still water on calcite (`exile_core:warm_spring_bed`).
5. **Salt licks (#787):** wild grazers visit at dawn (22500-1000) and dusk (11500-13500) from up to 24 blocks and stay about 20 s; a lick is calcite or Expanded Delight / Meadow salt ore.
6. **Ribbits (#591):** an amethyst shard is 25 copper, scoped to Ribbits only (MerchantCoins `merchants`).
7. **Guide books** (Alex's Caves cave book, Book of Lore) are kept out of structure chests, like cut items.
8. **Surface ore samples (#792, #793, #777):** the sample block lives in Exile Core; Wilderness's feature places it (Wilderness can't depend on exile-tinkers).
9. **Blooming Nature trees (#581):** aspen, baobab, cypress and larch are switched off as static trees and come in as Dynamic Trees species through our addon (#812), per Ian's DT call.

## The 8 GB client budget (#1047, 30 Nov 2026)

The client must load into a world at `-Xmx8G`. At 30 Nov it held 4.6 M block states (vanilla has about 25 K) and ran
out of heap while the singleplayer server loaded the world. Exile Core's state census (`logs/exile-blockstates.tsv`,
written at every server start) names the cost per mod. Defaults applied; each is one line to undo.

1. **Diagonal Walls and Diagonal Windows cut** (Ian added them, #274; his veto stands). They registered 2,191 hidden
   blocks with 1.54 M states, a third of the game's states, for diagonal joins of walls, panes and bars. Diagonal
   Fences stays (446 blocks, 232 K states): pens and paddocks are where diagonals earn their place. Undo: restore the
   two `.pw.toml` files.
2. **No Every Compat blocks from Dynamic Trees' leaves or Chipped's own leaves.** Dynamic Trees' leaves are tree parts
   no player holds, and Chipped's leaves are already Chipped's variants (`everycomp-hazardous.toml`).
3. **No Every Compat Quark posts for modded woods.** A post has 4,374 states; Every Compat made two per modded wood,
   about 440 K states. Quark's posts for the vanilla woods stay. The `post = false` lines in `everycomp-entries.toml`
   never took effect (the playtest instance still had 100 of them, 437,400 states, 14% of the game), so the cut now
   sits in `everycomp-hazardous.toml`'s entry-set blacklist (`quark:post`, `quark:stripped_post`), which Every Compat
   honours.
4. **No Every Compat Chipped modules** (30 Nov, playtest "a ton of block lag, it's choppy", Ian: "it needs to run
   smoothly on 8 GB"). Every Compat copied Chipped's carvings, doors, glass and leaves onto every modded wood: 9,175
   blocks, half of what Every Compat made and a sixth of all blocks. Chipped's own variants of the vanilla woods stay,
   and Chipped stays the variants mod. Undo: empty `[module] blacklist` in `everycomp-hazardous.toml`.
5. **Every Compat caches its generated assets on disk** (`everycomp-client.toml`, `everycomp-common.toml`: `CACHED`, as
   Supplementaries already does), instead of holding every generated texture, model and recipe in the heap all session.
6. **Swinging doors wrap models on demand.** Exile Core's door swing wrapped the model of every state of every door,
   trapdoor and fence gate at load; under ModernFix's dynamic resources each of those lookups baked the model and pinned
   it for the session, a few hundred thousand models. It now wraps through ModernFix's `onBakedModelLoad` as models are
   baked (`client/motion/SwingModelsOnDemand`); without ModernFix it wraps eagerly as before.
7. **CoroUtil 1.3.9 (CurseForge only).** Weather2 2.8.7 calls `CoroUtilColor.getColors(BlockState)`, which the 1.3.8
   build on Modrinth lacks, so its client thread threw on every leaf particle (2,868 error lines in seven minutes of
   play). 1.3.9 only adds API.
8. **Gears n' Kinetics' runtime remapping is off** (Exile Compat `GNKINETICS_REMAPPING`). It swapped Dreams &
   Desires' cog cranks and creative gear motor for its own from inside `BlockState.getBlock`, `ItemStack.getItem`,
   `Block.defaultBlockState`, `Item.getDefaultInstance` and both `setBlock`s: a callback object and a map lookup on
   every block and item lookup in the game. In a 20-minute singleplayer run that was about 50 GB of garbage, the
   largest allocation site in the game. The pack already cuts D&D's two cog cranks for Gears n' Kinetics' and hides
   the gear motor (`cuts.md`, create-core wave 3), so the swap had nothing left to do. Gears n' Kinetics stays the
   gears mod; its creative-tab de-duplication stays. Undo: drop the enum entry.
9. **Create: Advanced Electricity's camera samples block textures lazily** (Exile Compat `ELECTRICITY_LAZY_TEXTURES`).
   After every join it baked the model of all 45 K blocks on the render thread in one tick, read their textures and
   uploaded the colours to the server for its camera: a freeze after joining and every block model pinned for the
   session. That sampler stays off; since #1265 the server asks a client for only the blocks its cameras see (at most
   4,096 per server run), and a block draws in its map colour until its colours arrive. Undo: drop the enum entry.
10. **Iris's resource-path rule without its injects** (Exile Compat `IRIS_RESOURCE_PATHS`): same rule (capitals allowed,
    `DUMMY` refused), no callback object per character of every path checked (22 GB of garbage in 20 minutes).
11. **More Culling fills cull shapes on first use** (Exile Compat `MORE_CULLING_LAZY_SHAPES`). Its reload pass asked
    all 2.27 million block states for their models, which made ModernFix bake every model (about 1.5 GB of quads) and
    pin each one softly to its state; joining a world then ran 84 to 104 back-to-back full collections. Each state now
    fills its six face shapes the first time something culls against it: same culling, two full collections at join.
12. **Structure templates expire and DataFixerUpper's caches are emptied** (Exile Core `TemplateExpiry`,
    `DfuCacheTrim`): templates go two minutes after their last use, and DFU's rewrite and memo caches are emptied
    once the server has started and then every minute (they refill at about 180,000 rewrites a minute while old
    templates are upgraded). Together they took the in-world live set from 7.40 GB to 5.95 GB.
13. **A dedicated server pregenerates around spawn through Chunky** (Exile Core `SpawnPregen`, #1317). World
    generation in 1.21.1 runs through one serial queue, so fast flight and teleports into new land outrun it and the
    server waits on each missing chunk. Of #1317's three roads, pregeneration needs nothing new (Chunky ships
    server-side) and fits the group's one shared world: the first start queues 1,536 blocks around spawn (about
    37,000 chunks), later starts resume it. Singleplayer is left alone. A parallel chunk system (Moonrise or a C2ME
    port) stays in #1317 for later, because it needs a compat pass over the pack's ChunkMap mixins. Undo: delete
    `exile_spawn_pregen` from the world folder to queue it again, or drop the `init` call.
14. **Create Cosmonautics' sun redraws five times a second** (Exile Compat `COSMONAUTICS_STAR_PLASMA`, FPS pass of
    30 Nov). It rebuilt its 64x64 star plasma texture every game tick from about 90,000 noise samples on the render
    thread, 22% of that thread in the 30 Nov smoothness run. It now reads the game time in 4-tick steps: same
    animation speed, coarser steps, on a texture already drawn in 12 flat bands. Undo: drop the enum entry.
15. **Resting butterflies look for a perch once a second** (Exile Compat `BUTTERFLY_REST_SEARCH`). Bok's Butterflies
    zeroed vanilla's search countdown on every call, so each resting butterfly scanned its whole block box every
    tick: 8% of the integrated server's tick (butterflies 16% in all). The countdown is capped at 20 ticks instead.
    Undo: drop the enum entry.
16. **Contextual keys compile each glob once** (`IdPattern`): the per-tick key arbitration compiled a regex per glob
    per binding, 1.6% of the render thread; the compiled patterns are now shared.
17. **EMI builds each tag's stacks once** (gone with EMI, 2 Dec, #1758) (Exile Compat `EMI_SHARED_TAG_STACKS`, #1358): every recipe ingredient that
    resolved to a tag got its own fresh copy of the tag's stacks, 6.26 million `ItemEmiStack`s (300 MB) in world. One
    list per tag is shared; EMI's damaged-tool remainders and world-interaction catalysts mark copies of their own.
    Undo: drop the enum entry.
18. **Launch flags for the heap** (#1358): `-XX:+UseStringDeduplication` and `-XX:SoftRefLRUPolicyMSPerMB=100` beside
    the code-cache flag, in the boot and client launch scripts and in `pack/README.md` for players. G1 then shares equal
    strings and drops soft caches unused for a minute or two on a full heap, instead of half an hour. Never `-Xmx`.
19. **Three block-state cuts, Ian's call** (1 Dec, #1360; his answers to the coordinator's question cards: "Diagonal
    Fences out", "Quark wood posts out", "More Every Compat trims", and the Bakery cooking pot left as it is).
    - Diagonal Fences cut: 433 hidden blocks, 225,280 states. Item 1's reason to keep it (pens and paddocks) gave way
      to the heap. A fence joined diagonally in an existing world was one of its blocks and is lost.
    - Quark's wooden posts cut: 28 blocks, about 122,000 states (4,374 each). The module is off, and Exile Compat's
      `QUARK_POSTS_OUT` keeps Quark from registering them (Quark registers a switched-off module's blocks anyway) and
      counts tag entries for them as present, so `minecraft:mineable/axe` and Quark's other tags still load. Hearth and
      Timber's beams are the wooden post. Undo: drop the enum entry and the config line.
    - ~~Every Compat makes no Handcrafted bench, couch, fancy bed or table for modded woods~~ (about 207,000 states).
      **Undone the same day** (Ian: "if we're going to gut handcrafted furniture like that, I don't want to. Either keep
      the consistency pass in, or remove handcrafted"; "Consistency and cohesion is a mandatory requirement"). Every
      wood has Handcrafted's whole set again. The rule for later heap trims: a family of pieces is whole for every
      material it covers, or the family goes; never some pieces for some woods.
20. **One mod per ambient particle** (rule 1; 1 Dec FPS pass, #1333). Falling leaves came from Particular, Blooming
    Nature and Weather2, fireflies from Particular and Blooming Nature (through Satisfy Foundation), needles from Alpine
    Whispers: Blooming Nature's and Satisfy's tickers scanned blocks around the player every client tick (1.6% of the
    render thread). Particular keeps leaves (every leaf block, spruce's needles included) and fireflies; Blooming
    Nature's `enableFallingLeaves`, `enableFireflies` and Alpine Whispers' `fallingNeedles` are off, and Blooming
    Nature's firefly blocks (wild vines, cattail, reed, flowering lily pad) are in Particular's `spawnBlocks`. Weather2's
    wind-blown leaves stay (storms are its verb). Undo: the four config lines.
21. **Wok and Bowl's look-at tooltip is off** (`showWokInfo = false`): it scanned the player's woks every client tick
    (0.9% of the render thread), and a floating HUD readout is what the diegetic rule replaces; the wok's state shows on
    the wok. Undo: the config line.
22. **Superb Warfare's client costs** (Exile Compat `SUPERB_WARFARE_CLIENT_COSTS`). Its camera trace (a 512-block
    block clip and two entity sweeps, every tick, 2% of the render thread) runs every fifth tick unless the player rides
    one of its vehicles, holds one of its items or is using an item (a spyglass or scope); only its own HUDs read it. Its
    "is the parachute open" check, which walked the Curios inventory from `isCrouching` and the parachute renderer many
    times a frame (1.6%), is kept for the tick on the client. Undo: drop the enum entry.
23. **Data fixers skip structure templates for two mods** (Exile Compat `RAILWAYS_TEMPLATE_FIX_SKIP`,
    `BREWIN_TEMPLATE_FIX_SKIP`). Steam 'n' Rails and Brewin' and Chewin' ran their own full fixer pass, from version 0,
    over every structure template loaded during worldgen (15% of the worldgen workers together in the 1 Dec perf tour),
    for renames of their own blocks in old saves. Templates skip both; chunks and entities keep them. Undo: drop the enum
    entries.
24. **Perf runs load the data packs a player has** (`pack/tools/boot-client.sh`): Exile Lens carries only exile-ores and
    exile-world, so test worlds lacked exile-progression and generated MineTorio's ore patches (5% of the worldgen
    workers) that the pack switches off. The client script now mirrors `datapacks/*` into Moonlight's global data packs.
25. **Perf tours measure the pack, not a throttle** (`pack/tools/boot-client.sh`, Exile Lens, #1333). 9 of 12 stops of
    the 1 Dec after-run sat at a flat ~14.8 fps median at any profile: the test window was unfocused. Tours write
    `dynamic_fps.json` `{"enabled": false}` (`CLIENT_DYNFPS=1` keeps it); since that alone left the ~14.9 fps stops,
    the cause was macOS App Nap, and Exile Lens now holds a latency-critical `NSProcessInfo` activity while it measures
    (no focus taken). Each `@perf` row ends in `unfocused_pct`; a row above 0 needs a second look. The client script
    also stops at once when NeoForge finds no display (two tours hung 45 minutes on its dialog).
26. **G1 flags: held, not landed** (#1450). The 1 Dec JFRs show a 5.0-6.3 GB live set and two 1.0-1.1 s full GCs
    a session after evacuation failures under G1's default 10% reserve. A set with a 15% reserve, a 50 ms goal and a
    fixed pre-touched heap removed the full GCs in the tour, but medians sat near 50 fps at every profile where main
    reached ~112, so players keep the current three flags until a flags-only A/B (#1450).
27. **Optimization-mod configs** (#1333). Spark's background profiler is off (the pack forces its thread-dump `java`
    engine, which stalls the JVM briefly all session; `/spark profiler` still works). ModernFix
    `mixin.perf.faster_item_rendering` is on (GUI item panels; #1361's boot checks it). Dynamic FPS gets a first-launch
    config (`defaultoptions/extra`): 10 fps unfocused instead of 1, 0 minimized, sound kept, no runtime native
    download. The rest (Sodium, EntityCulling, ImmediatelyFast, MoreCulling, Lithium) are already best at defaults.
    New mods to try are #1396; content-visible choices (Weather2 density, Clumps, Cull Leaves) are Ian's, #1397.
28. **Our client costs** (exile-core, exile-commons, #1333). Vanilla's ambient-particle roll skips its zoomed biome
    lookup where the chunk sections' biome palettes hold no biome with ambient particles (`QuietAmbientBiomeMixin`;
    6% of the render thread idle). Contextual keys run their arbiter only when a binding changes. Folk keep their look
    per entity. `Sky.precipitating` and the rain hook test storms before the biome. Same results everywhere. Auto
    graphics now waits for the title screen: applying it from the first screen of `Minecraft.<init>` reached
    FramedBlocks' model-cache hook before models were baked and crashed a fresh install's first launch.
29. **Third-party client costs** (Exile Compat `PARCOOL_X_SABLE_METHOD_CACHE`, `IRONS_CURIO_EQUIPPED_CACHE`). ParCool x
    Sable looked methods up by reflection, throwing on each miss, every tick (8% of the render thread idle): each
    lookup now happens once. Iron's Spells' invisibility-ring check walked Curios for every entity drawn: kept per
    tick on the client. Ars Nouveau's second sky pass is #1393. Undo: drop the enum entries.
30. **Landmark and pylon worldgen** (exile-wilderness). `LandmarkStructure.findGenerationPoint` reads a height only
    where it can change the pick (`SiteSearch`, 38% fewer scans; `SiteSearchTest` checks 4,000 terrains against the
    old search: identical picks). Relay pylon lines skip pylons outside the chunk being built. MineTorio's resource
    patches are the bigger worldgen cost (8-13%), #1392.
31. **Server tick, fourth pass** (4 Dec, #1333, #1290). `LocalSky.local`, asked on every entity and block-entity tick,
    no longer takes the sky cache's lock; darkness (spawning, burning, brightness) reads the sun once a second per
    chunk instead of redoing the globe's trig every tick, and each chunk's latitude and longitude are kept for the frame.
    Hotbar maps draw one a tick in turn, and only where you stand. Redstone signal reads skip the needs-power check
    unless the block gives a signal. Wire bundles with no extracting face skip the breaker's signal reads. River currents
    push every other tick at twice the push. Same results, or results a second late.
32. **Third-party tick costs** (Exile Compat `SNOW_UNDER_TREES_BATCHED`, `SNOW_UNDER_TREES_MELT_BATCHED`,
    `LUNAR_EVENT_MEMO`, `WITHER_AVOID_GATE`). Snow Under Trees walks the ticking chunks every 8th tick with 8x the odds
    (same snow per second); Enhanced Celestials' lunar event is kept for the tick on the server; Wither Reincarnated's
    flee goal on every mob searches only while the level holds a wither. Species' 10.6% and most of Sable's share were
    other work billed to wrapper frames, not their own; nothing to patch there. Undo: drop the enum entries.
33. **Client frame, fourth pass** (4 Dec, #1880). Townsfolk work out their look once per draw (it was 3-5 times) and
    draw their worn meshes through vanilla's fast vertex path; clothes, Immersive Armors and item-model looks keep their
    layers, ids and textures; benches keep their shelf list, cell offsets and cell art; what blocks hold is drawn within
    24 blocks (`PartRenderer.DETAIL`); the HUD stops re-reading its right rows, rebuilding skill-row text and level
    banners each frame; survey instruments are read once a tick on the client; the cloud deck rebuilds five times a
    second, not twenty. Curios builds each item's cache key once (`CURIOS_ITEM_KEY_CACHE`).

## Ship and rail mods (30 Nov 2026)

Ian's links: Create: Transcontinental, Aeronautics Player Tilt, ParcoolXSable. One call per mod; each names its verb.
In-world checks: #1055.

1. **Create: Transcontinental: keep.** Verb: the world comes with railway lines (no other mod lays track in the
   world; Steam 'n' Rails and the train addons make what runs on it). The lines are walkable from Act 0 and ridden
   once trains open at Act 5, so they tease the train act rather than open it. Its track breaks into `create:track`,
   which costs a cobalt nugget to make: that is finite salvage found in the world (rule: finite early), it saves a
   line's nuggets but can't open trains without the cobalt casing. Default `bondLength` 512 kept for now; it and the
   mod's minor version must be settled before the group's world is made, since either change breaks lines across
   old and new chunks. Risks to watch at the boot: v1.0.0's structure avoidance near the Foundry and towns, and
   chunk-gen cost.
2. **Aeronautics Player Tilt: keep, with Camera Sync as its other half.** Verb: you lean with a banking deck (body and
   hitbox; mobs and items too). Camera Sync turns the view and aim with the deck; Player Tilt requires it, so the two
   are one job (riding a tilting deck) and Camera Sync is excluded in the matrix as a no-content client half. It
   matches what Create: Train Perspective already does on trains.
3. **ParcoolXSable: keep.** Verb: parkour on a moving ship. A compat fix, not a new system: Sable keeps a ship's
   blocks far off the map, so ParCool saw hulls as air; this answers ParCool's checks against the ship. Every move
   should keep its Agility level and stamina cost (ParCool decides what you may do; this only fixes what it sees).
   Built for ParCool 4.0.0.2; we run 4.0.2.0, and the boot (#1055) checks its hooks still match.

## Exile: SCP and fishing, wave 3 scp-fishing (30 Nov 2026)

- **Tainted ground (#822):** the tainted carbuncle's trigger is ground fouled by mercury and arsenic, `#exile_scp:tainted_ground` (Core's mine tailings and garbage heaps), beside the Sunken Foundry's structure id. The Foundry is a ring landmark at (0, 0), not a structure, so its id alone never fired. Mutation files take a `ground` list (blocks or tags under a specimen or the ceiling it grips), so any specimen can be placed by what it stands on.
- **The living ward is a fed carbuncle (#823):** feeding raw meat settles it (it stays, never grabs a player), and a settled one takes only monsters (`Enemy`: raiders, zombies), so a ward over a door spares villagers, pets and stock. Supplementaries' cage keeps the settled state when it is moved, and a settled carbuncle let go under a ceiling within 4 blocks climbs to it and grips. The cage itself does not tame it: a released mob can't tell it was caged, and feeding is the counter the specimen log teaches. A doorway ward needs a lintel 3 blocks up (a 2-high door leaves the raider's head above the tentacle's mouth).
- **Clean Gut's yield (#819):** "fish meal and oil" is bone meal (the pack's fertiliser stands for fish meal; no mod in the pack makes fish meal) and Wilder Nature's fish oil, one each per fish, from the item tag `#exile_core:fishing/gut_yield`, so the yield is data. Junk and crates are not gutted.
- **Sea Legs and Wreck Diver (#820):** without Sea Legs a line cast from a boat under way (over 0.05 blocks a tick, measured between checks since a rowed boat moves on the client) snaps, any rod; a boat at rest is fine. Wreck Diver's "crates from shipwreck tables" is one roll of the shipwreck tables (supply 3 : treasure 1, `exile_core:gameplay/fishing/wreck_diver`) given with each crate a diver pulls, beside the crate's own loot; the shipwreck tables already carry the pack's loot rules. Cold Water ("fish through ice", Tide's permafrost hook, #1063): since #349 tackle clips onto the Tinkers rod by hand, so the permafrost hook clips on only for an angler with the node (`exile/perk_uses/tide.json`, `"on": "stack"`); without it nothing happens and a puff of smoke says why. The angling table and Tide's own rods are cut, so clipping by hand is the only way on.

## Data lane issue sweep (30 Nov 2026)

- **One melon juice fluid: ours (#1053).** `exile_core:melon_juice` stays the beverage table's fluid. Delightful
  Creators' filling and emptying of the bottle are removed by a recipe rule and its bucket is cut, as its cider and
  cocoa were; its mixer recipe (four slices and sugar) is kept as Create's bulk route but now makes 250 mB of ours, one
  bottle's serving, instead of 333 mB of its own.
- **Eat effects stripped mod by mod (#923).** Confectionery, Cafe, Farmer's Delight (Comfort and Nourishment), BBQ
  Delight's skewers and Garnished join Cultural Delights in `exile/food_effect_strip/`, none kept. Vinery's foods are
  stripped but its wines keep their effects (food family design call 1: aging is the payoff), so a few wines still
  give vanilla effects (glowing, night vision, invisibility...) from `vinery-common.toml`; whether those become Vinery's
  own effects or go is Ian's. Other food mods' effects are not stripped yet: each needs its own look (Herbal Brews'
  teas are their verb); `check_foods.py` fails while any ledger row still waits on the strip.
- **One iridium plate: CelesTech's (#963).** Iridium the element has no source in the pack (ChemLib's iridium items are
  hidden), so ChemLib's plate was the only member of `#c:plates/iridium` and CelesTech's tier-4 fluid and gas tanks and
  implant table, which ask for that tag, could not be made. CelesTech's plate (rolled from its iridium alloy) goes back
  in the tag, Almost Unified picks it (`c:plates/iridium` priority override) and ChemLib's merges into it. If an
  iridium element source is ever added (asteroid ore, Act 8-9), the plate can be split again. Tin oxide dust was never
  sourceless: tin stone's loot table drops it.
- **Hoppers keep their item, lose their job; the hopper cart and crafter are cut (#959).** 21 recipes take a hopper
  as a part, so the item stays (crafted at the engineering bench) and Exile Core's `RetiredHopperMixin` stops a placed
  hopper pushing, pulling or picking up. A cart of a hopper that does nothing has no use, so it is cut with the crafter
  (Create's mechanical crafter is the one pattern system). Default applied; the alternative, cutting the hopper item and
  repointing its 21 consumers, costs more for no player-facing gain.
- **Autumnity's roast is a Cook's Table feast of Hybrid Birds' turkey (#965).** Two Hybrid Birds turkeys and a syrup
  bottle (Autumnity's own maple glaze) in the oven make `autumnity:cooked_turkey`, the placed roast eaten slice by
  slice; its food row is a complex feast (warm belly). Autumnity's turkey pieces merge into Hybrid Birds' cooked turkey,
  so there is one cooked turkey item. Default applied; the other way, one turkey per roast, makes the feast no bigger
  than the bird.
- **Goety's Delight's ritual dishes stay at the dark altar (#927).** #646 moved Goety's crafting rituals onto Ars'
  apparatus unless they need a sacrifice. Of the 16 ritual dishes, 6 take a sacrifice and 4 more take 9 to 12
  ingredients (the apparatus has eight pedestals), so the other 6 stay with them: the necromancer's feasts have one
  station, the altar, and the rows read keep. False Proverbs, forged at the altar from the cut dark knife, is stat
  gear and is cut (rule 6). Default applied; the other way, moving the 6 small dishes to the apparatus, splits one
  menu across two stations.
- **Act 9's ration is a Core item that never spoils (#926).** No pack food fits (Creating Space left the pack), so
  `exile_core:space_ration` is new: two cooked meats, bread and a plastic sheet at a ring-6 Cook's Table with a cold
  store make two. Its verb is keeping: food group `never` (the canned-goods shelf), where every other cooked dish
  spoils, so it is the food a voyage carries. Default applied; the other way, a `preserved` row, would spoil in orbit.

## Pacing: spreading early content, soft gates (30 Nov 2026)

Ian: "spread out existing content to make progression smoother", then "I don't want *hard* progression gates to be so
blatant - like, yes, bosses should progress things, but I'd like there to be tangible flexibility". README rule 12
records the principle; `pacing.json` holds the moves; `tools/progression/pacing.py report` measures it. Then: "Eh,
hard locks are ok, but we need to smooth it out": soft stays the default, hard locks are allowed where they fit, and
the measure of success is the curve.

1. **Soft by default.** Skill levels asked by recipes are soft: below the level a grid craft may botch (the set
   is spent, the XP is still paid), 6% per level short, capped at 60%, so a novice lands two crafts in five and an
   early wok costs about 2.5 woks of iron. Station workers botch the same way. `"hard": true` is there where a lock is the
   point. Alternatives weighed: a refusal (what was there: the blatant wall), extra ingredients per level short
   (the grid can't show a hidden surcharge), a slower craft (grid crafts are instant). Default applied: botch.
2. **Grafting is soft too.** `fruitsdelight:graft/*` (Farming 10, #696) had the only hard level lock outside bosses;
   it now botches below 10 like the rest. Set `"hard": true` in `recipe_skills/fruitsdelight.json` to undo.
3. **The first moves** (Acts 0-1 held 40% of all live content; Act 2 was a valley at 417 rows): the wok and Wok &
   Bowl's dishes to Act 2; the stockpot, steamer and teapot to Act 3; Expanded Delight's juicer and casks to Act 2;
   Vinery's barrel, press and cellar to Act 2 (grapes and the stomping pot stay Act 0); Candlelight's plated dishes to
   Act 3 (its plates, clothes and letters stay); the bakery to Act 1; player shops (Numismatics vendor, andesite
   depositor) to Act 2 with silver coin; the cobblestone generator to Act 2; the gem cutting table to Act 2
   (Gemcutting's first tier, with Act 2 emeralds); factory readouts (display boards and links, nixie tubes, content
   observers, pulse timing, Create Connected's dashboard, inventory bridge, silo, kinetic battery and clutches) to
   Act 2; exotic gearing (planetary, differential, coaxial, worm, ring, magnet, industrial gears) to Act 2. About 400
   rows; Act 2 went from 417 to 573, Act 3 from 876 to 973. Each move's reason is in `pacing.json`.
4. **The second moves (#1084):** Create Connected's fan catalysts (dyeing, freezing, coating, haunting) to Act 2, a
   refinement of fan processing beside the factory readouts; Goety's frost, deep, adept-nether and necroturgy
   apparatus foci to Act 6, the eldritch act that had bosses and little to make; Iron's epic ink, the diamond spell
   book and the concentration amulet to Act 6 with them; CelesTech's grade-3 implants and chips (Engineering 65) to
   Act 10, the top grades waiting for the Reaches. Keys stay soft. After: Act 2 621 rows, Act 6 270, Act 9 554, Act
   10 166; no act 1-9 reports a valley or a crowd. Act 10 (the endgame, 25 levels wide) still reads thin per level;
   that is its span, not a hole.
5. **Smooth the curve; hard locks allowed** (Ian, the same day). Soft gates stay the default; a hard lock is fine
   where it fits. Rule 12 is restated around the curve (every act a fair share, no valley, no early wall).
6. **Goety's elemental schools to Act 6, in the generator.** Frost, overgrown, deep, geoturgy and adept Nether open at
   Act 6 (`CRAFT_ACT` in `gen_goety.py`, so the generator writes them there and item 4's move no longer needs to), and
   every Act 6 school's apparatus recipe takes an echo shard (44 recipes; where all eight pedestals were full, the
   shard takes the most repeated ingredient's place): a hard key, since the Warden's ancient cities are Act 6's whole
   theme. Necroturgy foci stay at Act 6 by item 4's move; the necroturgy rituals, magic, forge and divination stay Act 5.
7. **Fish tanks to Act 2.** Better Fishtanks (131 rows) moves from Act 4 to Act 2 with a soft Fishing 10 on all its
   grid recipes: keeping live fish is a collecting verb for the first settled home, and its parts are planks, glass
   and iron. Alternative weighed: Act 3 (with the storehouses). Default applied: Act 2, the thinner act.
8. **Implants tier I to Act 8** (late-tech call 4 flipped). The 44 tier I recipes swap CelesTech's star parts for
   Oritech's Act 8 ones: superconductor for superconductor, plasma conduit and starlight crystal for overcharged
   crystal, stellar diamond for platinum gem, moissanite lens for silicon wafer, solar alloy, iridium alloy and
   neutronium for duratium, technetium rod for uranium pellet. So implants climb a tier an act: I at 8, II at 9, III at
   10 (item 4). The hermetic seal (breathing in vacuum) comes with tier I, a step before crewed space.
9. **Rows the ledger placed before their materials.** `tools/progression/act_audit.py` finds them (a row's material
   act is its cheapest recipe's latest ingredient); the `material-acts` move sends 303 of them in the crafted-only
   families (Let's Do, food, decor, Create, Exile Core's stumps and crates) to that act. The rest (world, loot and boss
   items, where an odd recipe misleads the audit) are left for review in #1093.
10. **After both batches:** rows per act 1429, 1312, 757, 980, 801, 603, 283, 405, 651, 463, 166; no valley or crowd
    in Acts 1-9. Act 6 is still the thinnest per level (35 a level against 75 and 45 beside it): #1092.
11. **Open:** machine-cooked dishes have no soft gate yet, so fine dining's move is mostly its placement (#1085); wild
    hostiles crowd Acts 0-1 and need ring placement, not level bands (#1087); the in-world check is #1086.

## Create: Harmonics cut (30 Nov 2026)

1. **Cut** (Ian, 2026-11-30). On first launch Harmonics holds the game at a "Some libraries are missing" screen while
   it fetches yt-dlp and FFmpeg: outside binaries downloaded onto every player's machine, for a jukebox. Its kept
   pieces (the andesite jukebox, the brass ethereal record and its press) leave with it; music stays with vanilla's
   jukeboxes. Removed: the mod, its 18 decor ledger rows and their generated entries (hidden tag, decor progression,
   cuts, coverage, map), its matrix subsystem and the links to it, its data-pack recipes and recipe rules, its
   furniture scores, its Carry On entry and its section of the decor generator.

## Shared tags: edibility and the audit's new materials (#697, 30 Nov 2026)

1. **Edible means "in the food roster".** `audit_tags.py`'s `edible` rule puts every item with a row in Exile Core's
   food rosters (`data/*/exile/foods/*.json`) into `c:foods` (1,009 items joined). The food component is code, so
   the jars' data can't say what is edible; the roster is the diet's own list and already covers every food.
   The roster's `group` is a shelf (spoilage) class, not a kind (milk bottles spoil like raw meat), so it opens
   no `c:foods/*` subtag. Kind subtags stay with the sibling rule and the hand calls in #621 and #667.
2. **No new materials adopted.** Each `new-material` line names one mod's own material that no second mod makes,
   so a `c:` subtag would unify nothing: Alex's Caves' occult gem, Goety's cursed and dark ingots, Modular Golems'
   wroughtnaut, the Undergarden's forgotten ingot and nugget. Tinkers' debris nugget and fake ingot are its own
   casting and display items. Alex's Caves' dinosaur nugget is a food (it is in `c:foods` through the roster).
   Oritech's `*_gem` items are ore-processing steps and stay out. Default applied; add any of them to `ADOPT`
   if a second mod ever makes one.

## Recipes by output: cut items lose every recipe (#607, #922, 30 Nov 2026)

1. **`cut` only, never `merge` or `hide`.** build.py writes `recipe_rules/ledger_cuts.json`: every item whose ledger
   row is `cut` goes in `remove_outputs` (8,534 ids). That took 274 live recipes out, 228 of them Immersive
   Engineering's (steel armour and tools, capacitors, chutes, the alloy brick) plus Mystical Agradditions' imperium
   casting, Twilight Delight's ice gear and the Aether's skyroot crafting table and pistons. check_holes shows
   no new holes. A `merge` item's recipes are rewritten to its owner by Almost Unified at runtime. A `hide` item
   stays: 382 recipes make one, and nearly all of them are unreachable (milk teas of fruits the pack lacks,
   framed glass that needs Dye Depot), intermediates (sequenced assembly) or dummies (Goety's JEI rituals).
2. **The primary result decides.** Core reads `getResultItem`, the one result, so a recipe whose by-product is cut
   stays. The Python mirror (`recipe_rules.Rules.removes`) checked every result and now matches.
3. **check_datapacks refuses our own recipe for a cut item** (#922): Core would drop it silently. The two it found
   (Bits 'n' Bobs' brass lamp and Copycats' iron door, both off by the mod's config) are deleted.

## Distant Horizons cut (30 Nov 2026)

1. **Cut, both sides** (Ian: "Let's ditch distant horizons"). It was an optional client mod held to the fps budget
   (#36); it had already crashed singleplayer world creation through Chunky (#151) and needed its own config to stop
   it generating full terrain on the integrated server. Act staging's fog (`ActStaging`) and render distance now set
   how far a player sees. Chunky stays server-only for pre-generation; Noisium's seed check (#345) no longer covers it.
2. **Exile Lantern keeps its DH programs** (`gbuffers_dh.glsl`, behind Iris's `DISTANT_HORIZONS` macro): they compile
   out without DH and cost nothing, so a player who adds DH to their own instance still gets matching far terrain.

## Silver from galena (#1078, 30 Nov 2026)

1. **Cupellation in a heated mixer.** Crushed lead (`create:crushed_raw_lead`, from TFMG's lead ore) with bone meal in a
   heated Create mixer gives a lead ingot and three silver nuggets
   (`datapacks/exile-progression/data/create/recipe/mixing/silver_cupellation.json`). Bone meal is the bone ash
   (as alchemy's `bone_ash` ingredient already reads it), so no new item; bone keeps its one role ("the cupel for
   refining silver", material-roles.md). Three nuggets is a starting number (rule: don't block on balance).
2. **Washing crushed gold** keeps a 25% silver nugget byproduct, the second source.

## Radiation sickness: the iodine draught (#1037, 30 Nov 2026)

1. **Ian's call:** radiation sickness is cured by its own brew, not the town healer. `Sickness.Cure.IODINE_DRAUGHT`
   replaces `TOWN_HEALER` on `RADIATION_SICKNESS`; the healer still cures Resonance sickness.
2. **Default applied:** the iodine draught is kelp over bone ash (iodine is the sea's), Act 8 with Oritech's
   reactor, on the brine map where there was room (the tincture map was full). Its instant `purge_radiation`
   is in `AlchemyInstants`; `AlchemyVerbsGameTest.theIodineDraughtPurgesRadiationSickness` covers it.
## Wing membrane replaces the elytra (#936, 30 Nov 2026)

1. **The frame becomes a chest.** Lootr's default turns the End ship's elytra frame into a Lootr item frame that
   hard-codes an elytra, so the cut elytra was still the End's prize. `pack/config/lootr-common.toml` turns it into a
   Lootr chest instead (`convert_elytras_to_chests`), which rolls `lootr:chests/elytra`: one wing membrane per player
   (`exile_tinkers:wing_membrane`), with platinum and a shulker shell or phantom membranes beside it.
2. **The membrane takes the elytra's place everywhere.** Slime wings cast over it; Tinkers' dragon-scale copying
   copies it; Ars' Glide glyph and Goety's flying focus take it. The wings modifier takes one wing membrane between
   two phantom membranes and two cobalt (it was five phantom membranes and cobalt, Act 5): Tinkers wings are Act 8,
   as the gear ledger says, and the membrane is that act's one verb, flight. Ian to confirm Act 8 wings.

## Corundum placed for rockhounding (#949, 30 Nov 2026)

1. **Placed, not cut.** Nothing in the pack uses alumina, so corundum could have been cut; it is placed instead as a
   decor crystal to collect (Ian wants rockhounding). Small pockets in the stone layer (y 0-48, size 10, one a chunk),
   one colour per climate so the set takes travel: red badlands, orange savanna, yellow desert, green jungle, blue
   ocean, indigo forest, violet mountains, white snowy, black swamp. The blocks grow their clusters as Quark's do.

## The Geiger counter (#1033, 30 Nov 2026)

1. **Default applied:** `exile_core:geiger_counter` is a Core item whose one verb is hearing radiation: held in either
   hand it clicks at `Radiation.clicksPerSecond(dose)`, in proportion to `RadiationDose.at`'s dose up to one click a
   tick (a fuel port one block off). It counts the dose before worn shielding, so lead lining protects you without
   silencing it. The click is vanilla's note-block hat, pitched up; no new sound asset.
2. **Default applied:** made at the engineering bench (Act 8, Engineering 55, with the reactor) from brass (the
   precision case), a glass pane (the dial and tube), an Oritech processing unit (the counting circuit) and copper
   wire (the probe's cord); the recipe loads only with Oritech. The other way, an Act 7 counter, would arrive before
   anything radiates.

## Fight verbs built: broadhead, Hushed, Displace (#1073, 30 Nov 2026)

1. **The broadhead is an arrow head only.** Amethyst bronze gains Tinkers' `arrow_head` stat and the `broadhead` ammo
   trait; the arrow head is made at the part builder with the arrow cast, as Tinkers' own arrow heads are. Javelins,
   throwing axes and shuriken keep their head traits, so the verb sits on one part. A lodge is one set of shards
   (not a stack), they are the shooter's own, fall out after 30 s and burst for +4 damage on the next hit by arrow or
   blade. The hit that lodges them never bursts them, so a volley alternates lodge and burst. Starting numbers.
2. **Hushed is a modifier, not a material.** Two echo shards at the tinker station, one upgrade slot, on melee, ranged
   or worn armour. A material would need parts, stats and sprites for a stone that is no tool head; a modifier keeps
   one verb on the echo shard. On the weapon: its hits and kills send no `entity_damage`/`entity_die` vibration
   (and so feed no sculk catalyst). On armour: no `step`/`hit_ground` vibration.
3. **Displace's lunge is a sprinting, fully charged hit**, so ordinary swings never teleport you. It needs open ground
   behind the target. An arrow turns the hit's knockback toward the shooter (0.4 to 1.6, more for far targets),
   still reduced by knockback resistance.
4. **Enderite is Exile Wilderness's outer-End ore** (Ian, 30 Nov, #1073). `exile_wilderness:enderite_ore` (end stone,
   diamond tool) breaks into raw enderite, smelted or blasted to `exile_wilderness:enderite_ingot` (`#c:ingots/enderite`).
   The ore pack places it in the outer End only: size 4, 16 tries a chunk, half the air-exposed blocks discarded
   (platinum is size 5, 40 tries), so it is dug for. `exile_tinkers:enderite` is a tool-only material (head, handle,
   binding, grip, limb; no armour, since Displace is a blow), netherite mining tier, 1300 durability, 3.5 attack,
   8.0 speed, trait Displace; forged hot at 1500 °C on the steel anvil like cobalt. It is also the Act 8 head
   material that mines the tier-8 ores (#929). Starting numbers.

## Remaining mod metals (#934, 30 Nov 2026)

1. **Adamant is a mining head only** (head, handle, binding; no armour, limb or grip): Hardbite adds
   `min(8, resistance^0.33 - 1.8)` times the tool's speed multiplier, nothing on stone (6), about +8 on obsidian and
   ancient debris (1200). It is the mirror of Tinkers' Blasting (fast on soft blocks), so the two never overlap.
   Hot-worked at 1500 °C on the steel anvil, like cobalt. Loaded only with Oritech.
2. **Cast iron is Tinkers' pig iron, renamed and recoloured** to a graphite grey ramp (`cast_iron` in palette.json);
   its ingots are already merged into `#c:ingots/cast_iron`. Its trait (Dense) stays.
3. **Brass stays a machine metal** (material roles: Create's precision tier), not a Tinkers material.
4. **Verdigris alloy (Sunfed) and starsteel wait for their ingots**: neither has an item in the pack yet.
## Food rows read from recipes, not templates (#747, 30 Nov 2026)

1. **A dish is the sum of what goes in.** The template generators (`gen_alex_foods.KIND`, `letsdo/tables.food_row`
   and the wave scripts that borrow them) now only seed a file; `tools/progression/generators/food/refine_foods.py`
   then reads each dish from its recipe with the Kitchen estimator (`dish_stats.py`), and every template generator
   calls it after writing. 17 mods' files are refined (1 to 72 rows each); rows no recipe explains (a crop, a mob drop,
   a placed feast's serving, a ritual of reagents) keep their row, and a short hand table (`FIXED`) covers the listed
   tier and group errors and the feasts and ritual sweets of Goety's Delight and Farmer's Spell.
2. **A serving is at least a snack, and the floor lifts the whole serving.** A station dish is at least 100 kcal, a
   baked one at least 200 (vanilla's cookie): a mod that bakes four loaves from one dough sets its economy, not the
   loaf's size. When the floor lifts a dish, its nutrients rise with it, so two floored dishes still differ.
3. **Raw dough, raw buns and dumplings are tier raw, group bread**, and get no dish credit; baking them is the dish.
   Grains a recipe uses that are not food on their own (flour, oats, barley, yeast, pasta and dough) have plain
   staple numbers in `dish_stats.STAPLES`; sticks and seeds in a recipe are not eaten.
4. **Every complex dish carries a table effect**, chosen from what the dish is (its name first, then its parts).
   Teas of different leaves are one food (the variant rule); `refine_foods.py --check` fails on any other cluster of
   six or more dishes in one mod with identical numbers, or a complex dish with no effect. Defaults (rule 10).

## Core umbrellas, wave 3 core-a2 (30 Nov 2026)

1. **Food poisoning's cure is the purging draught (#80).** The cures proposal (food poisoning by a restorative
   flask, lung sickness by a bed in a good home, infection by a medicinal dish, Resonance sickness by a town
   healer) was half live already: the good-home bed and the Mender cure in code. Options for the restorative
   cure: (a) any healing flask; (b) the purging draught, whose one verb is already "purge what poisons you".
   Applied: (b), so the life flask keeps its one verb (heal the head or torso) and the draught gains a reason to
   brew at Act 1. Infection's medicinal dish waits on a dish property for it (Remedy Cook perk, #98).
2. **No flint-and-pyrite striker (#168).** Vanilla flint and steel is cut to Tinkers' flint and brick, so a pyrite
   striker would be a second fire starter (rule 1). Applied: the bow drill lights fires at Act 0 and Tinkers' flint
   and brick after; the brick now also lights pit kilns and charcoal pits (`#exile_core:pottery/igniters`), which it
   couldn't. Pyrite stays a rockhounding specimen (`exile_core:pyrite_cube`).
3. **No dry grass or firewood items (#168).** `#exile_core:pottery/kiln_kindling` already takes straw, wheat,
   plant fibre, dried kelp, short grass, ferns, dead bushes and leaf piles, so a kindling item would be a third name
   for plant matter. Applied: none; the optional `exile_core:dry_grass` entry stays for a later act if one appears.
4. **Thrown Tinkers tools train Polearms; the mattock trains Blades (#81 item 9).** `tconstruct:thrown_tool` is the
   javelin's entity and any tool thrown with the Throwing modifier; the mattock sits in `#minecraft:axes`. Options:
   split thrown tools by the tool thrown, or move the mattock to Blunt. Applied: keep both. A throw is a polearm's
   verb, and every axe already trains Blades, so the mattock follows its head rather than becoming the one odd axe.
5. **Player-placed blocks pay no work XP (#81 item 5).** Breaking a block a player (or a deployer) placed costs its
   calories but trains nothing, as long as it is still the state it was placed in; a crop that grew pays as usual.
   Only blocks the skill XP table pays for are remembered, per chunk (`event/PlacedBlocks`).
6. **Overreach's price (#341).** The feat sprints past an empty stamina bar "at the cost of limb strain". Applied
   (rule 10 draft): while overreaching the bar does not regenerate and each second hurts a random leg by half a
   heart (`Stamina.OVERREACH_STRAIN_PER_SECOND`), so a broken leg ends the sprint on its own. Tune in play (#672).
7. **Hunger still stops a sprint (#84 item 9).** The vanilla food level is Core's calorie gauge
   (`1 + fraction * 19`, `FoodEvents`), so vanilla's own rule (no sprinting at food level 6 or less) stops a sprint
   below about a third of full calories. Options: keep it, or let stamina alone decide. Applied: keep it. It is the
   one place hunger bites before starving, it costs no code, and stamina already decides everything above it.
8. **#84's draft numbers stand (rule 10).** Stomach size, density cap 100, spoilage days and the cuisine curve are
   drafts in `RulesConfig.DEFAULTS`; nothing waits on tuning them. Tune in play (#672, #673).

## Nature hooks: the meter, tree tonics, vanilla bees (#807, #809, #811, 30 Nov 2026)

1. **The meter folds into the Ledger.** The Home spread's last line reads °C and humidity where you stood when the book
   opened, from Core's room or outdoor climate; its tooltip says indoors or out and the bee bands Complicated Bees
   reads there. No item: the meter is cut. Default (rule 1, one climate source).
2. **Eight tree tonics.** Dynamic Trees 1.7.2 has four agents (burgeoning, mega, depletion, harvest), which the
   first four tonics hand it. Ian (30 Nov, #1128): build the other four in Core (`compat/TreeWork`): **dwarfing**
   (every branch one thinner, the thinnest tips gone), **grafting** (the tree becomes the species of the seed in the
   pourer's off hand, same family only, so the branches stay valid: oak to apple oak, not birch), **stunting** (the
   tree never grows again; its root is kept in a level list Dynamic Trees' soil update checks, so depletion slows a
   tree and stunting stops it) and **debarking** (every branch strips to its family's stripped branch). All eight
   sit on the tincture map at Act 2 (the old dendro row's act). Splashed, a tonic runs down a trunk to roots up to 12
   blocks below; drunk, it reaches every tree rooted within the instant's radius, eight at most. Defaults.
3. **A vanilla bee is the common species.** Scooped, it is a princess and drone of `complicated_bees:common`; the
   biome species come from the nests. Babies are left alone. Default; Ian may want biome species instead.

## Wild creatures by where they spawn (#1087, 30 Nov 2026)

1. **A creature's act is at least its habitat's ring act.** `gen_fauna.py` raises each creature to the act of the
   nearest ring any of its land biomes appears in (`tools/progression/rings.py`, shared with the Dungeons and Taverns
   fit): jungle, desert, badlands and mangrove creatures are Frontier (Act 3), mushroom fields Outlands (Act 7). Rivers
   and shores follow the land around them; caves, oceans and unlisted biomes prove nothing (Act 0). Only raises, so
   Wake and Settling creatures keep their acts. Fauna's live Act 0-1 rows went from 295 to 257.
2. **Roamers are held by ring floors, not walls.** Night hunters and other everywhere-spawners (Species' ghoul and
   quake, Ender Zoology's fallen knight, its mount and the dire wolf, Variants and Ventures' murk and thicket) are
   Act 3 and spawn naturally only from the Frontier ring outward (`fauna_table.RING_FLOORS`, the
   `exile_wilderness:ring_floor/<ring>` tags, Exile Wilderness `RingFloors`). Spawners, structures and eggs are
   untouched. Their drops (ghoul tongue and head, quake head, kinetic core, the Spawner disc, the deflector dummy)
   follow to Act 3.
3. **Enderman Overhaul's endermen sit at their biome's act, not all at 8.** The generator matched "end" inside every
   "enderman", so all twenty were Act 8 (level band 80). Now: by biome word, then the ring rule. Those whose pearls open
   later get a ring floor: dark oak (summoner pearl) Act 4 from the Frontier, coral (bubble pearl) Act 3 from the
   Frontier, snowy (icy pearl) Act 2 from the Settling.
4. **Fauna level bands stay labels.** The fauna rows write `level band N`, which `build.py` does not read (it takes
   `A-B`), so these creatures still level with the player outside banded places. Moving fauna onto real `A-B` bands
   is its own change.

## Soft Cooking gate in the pot (#1085, 30 Nov 2026)

1. **The pot pays the gate as the meal finishes.** Candlelight's fine dining is cooked in Farmer's Delight's pot (the
   Let's Do pot and roaster are cut into it), so the pacing keys now take the pot's recipes too: a move's keys may name
   `"machines"` (recipe types), and fine dining names `farmersdelight:cooking` (3 keys became 17). Below Cooking 15 a
   finished meal may botch (ReachRules, as at the grid): the meal is taken back from the pot, its ingredients spent,
   and the cook is told what steadies it. The brewer is the vessel's last user; a pot with no one online never botches.
2. **Not yet gated:** Farm & Charm's stove (two Candlelight dishes; its recipe class is the mod's own, so the hook needs
   its type) and Kaleidoscope's stockpot (whose own failed dish, the suspicious stew, is the natural botch).

## Ingredient moves after #404 (#1083, 30 Nov 2026)

Defaults (rule 10), each swap keeping the recipe's act by another part:
1. **Bronze left every gate.** Mellarium housings, skybox, temp unit and mutator take iron (the panels, base and
   Resonium hold Act 3); the mellarium energy cell and the defibrillator take a Crafts & Additions capacitor (the Act 3
   electrical gate); the bee sorter takes brass and a mellarium panel (the autolyzer is cut, #804); fire control takes brass (an
   instrument; it only works on an Act 3 cannon mount); Diesel's burner takes fireproof brick (its fuels are Act 3).
   The eyes of magma and moss and Iron's Artifice's mechanical components take a scarlet neodymium ingot (Act 3:
   the magnet seeks, or latches). The bio generator keeps bronze: its digester vats are a wet part.
2. **Electrum left ordinary electrical parts.** Copper in the accumulator, electronic component, reactor energy port,
   laser arm and powered furnace; graphite electrodes in the foundry; lead cells and copper wire in the high-voltage
   battery; iron housing on the treefeller; bronze on the fluid addon (a wet part).
3. **Platinum left the CelesTech big grids and the harvester.** The structure assembler, loader, rolling mill and
   pulverizer take steel and a superconductor (Act 8); the tachyon absorber a steel mount; the harvester steel (the
   bolted grist holds Act 8). The atomic forge and shrinker keep platinum as catalysts.
4. **Not moved yet (#1083 stays open):** the flux gate (Oritech's Act 8 root: the superconductor and duratium both
   descend from it), bolted grist, the chip bank, the holotablet, the Vitae obsidian path, the eyes of air and
   sandstorm (electrum), mercury's source, and enchanting books mapping to Luck.

## Forms: werewolf, vampire, lich (30 Nov 2026)

Ian, 2026-11-30: "Transformations like werewolfs, vampires and liches should exist and should have perk trees that
appear with their transforms." Design and trees in [forms.md](forms.md). Defaults applied:

1. **Native forms in Exile Core, not Vampirism or Werewolves: Become a Beast.** Those bring their own levels and skill
   trees, a second skill system (rule 1). A form is a row in `exile/forms` plus its skill file; Goety keeps the lich
   and registers its test (`Forms.source`).
2. **A form's tree shows only while the player has the form.** The Ledger and the level-up draft skip it otherwise; the
   first time the form is taken its skill is discovered. A cure keeps the XP and perks for a return.
3. **Werewolf: caught, Act 2-3.** A dire wolf's or hostile wolf's bite at night passes it one time in four; the full
   moon turns you; the Wolfsbane draught (Act 2) lifts it.
4. **Vampire: chosen, Act 5.** Drinking the Sanguine draught (gravewater) turns you; a thrown one turns nobody. No
   bodily needs; feed on living creatures, never players or the undead; the sun burns the bareheaded; the Dawn
   draught (Act 5) lifts it. Townsfolk are living creatures, so a vampire may feed on them: it hurts them, which
   Commons already answers.
5. **Lich: Goety's reward, Act 8** (#669), now with its own tree.
6. **Silver oil bites werewolves and vampires** as it bites the undead (rule 11: silver's verb is the bane).
7. **Form skills sit in the Odd area** for now; a Forms spread in the Ledger is a follow-up.

## Many roads to every problem (a principle, 30 Nov 2026)

Ian: "For each 'problem' - especially at later tiers - you should consider having multiple orthogonal ways to approach
solving that problem for players, and ideally facilitate emergent and creative gameplay." Calls made with it:

1. **Rule 13 overrides rule 1** (ruled by Ian, 2026-11-30: "Let 13 override 1"). Options were (a) split by kind, rule 1
   for recipes and rule 13 for problems and sources (the first default); (b) rule 13 only from Act 7; (c) rule 13
   overrides rule 1 everywhere. Ruled: (c). A second way to make an output or do a job stays when it comes from a
   different lens with its own verb (a brew, ritual, farm, trade or salvage beside a machine), even at the same act.
   Rule 1 still cuts same-lens, same-verb duplicates (two crushers, two copper-wire recipes), stat-only copies and
   mods repeating another's verb. Earlier rule-1 cuts with a cross-lens replacement are reviewed under #1137.
2. **Thresholds are aims.** Two lenses from Act 4, three from Act 7; Acts 0 to 3 stay simple. Since the principle
   ruling (call 6) a problem short of the aim is a note in `problems.md`, not a failure; a `gap` still names the issue
   that owns the fix.
3. **Lenses** are the twelve in `check_problems.py`. Melee and ranged are one lens (fight); magic and summoning are their
   own, as their systems are.
4. **Emergence by condition.** Gates, hazards and boss levers test a property, not an item (README § Principles). First
   applications: boss levers (#1130), Reach gates take their quantity from any source (#1131).
5. **First audit (14 problems, Acts 4 to 10).** Most already have three or four roads, thanks largely to the alchemy
   roster (ember-hide, thistledown, moonstep, iodine, stormproof). Single-road today: the Moon (rocket only, #1132)
   and the Reach gates (their own power line only, #1131). The boss levers are single-object in their plans (#1130).
6. **A principle, not a rule; methods feel distinct** (Ian, 2026-11-30: "The multiple solutions thing should be a
   principle, not a rule, and methods should feel distinct"). Rule 13 left the numbered rules for README § Principles,
   "Many roads, each distinct". Its thresholds are aims (call 2); its exception to rule 1 stands, now worded as roads
   that feel distinct. A road counts when the player does something different (a verb, a place, a risk, a rhythm or a
   skill); roads differing only in item, mod or number are one road. Each road in `problems.json` carries a `verb`,
   and `check_problems.py` reports roads sharing a lens and verb; it fails only on malformed entries.
7. **Open problems, not prescribed answers** (Ian, 2026-11-30: "Solutions to problems shouldn't be specific either,
   but allow creativity in their approach"). A problem is its test, a condition any system can meet; the register's
   roads are known examples, not the answers. Gates, hazards and boss levers never ask for one item, machine or
   sequence where a property would do, and an unplanned answer that is too cheap gets an honest cost, not a block.
8. **The old rule-1 cuts, reviewed (#1137).** Of the cuts made for redundancy alone with a replacement in another lens,
   four come back as roads: the Starbuncle (Act 4, a creature carries items), the Rituals of Burrowing and Harvest
   (Act 5, rites beside the drill and harvester) and slime from snail mucus (Act 1, kept snails beside slime hunting).
   The rest stay cut, nearly all being one verb in another mod's skin; each group's reason is in
   [rule1-review.md](rule1-review.md). Defaults taken: one road per lens and job among the candidates (rule 1 still holds
   among them), and Acts 0 to 3 restore nothing that is only a second recipe. The Wixie (Act 4, brewing off) and Ars
   Additions' locate ritual (Act 5) came back in #1155 ([design-calls-sweep-1130.md](design-calls-sweep-1130.md)).

## Content with no purpose (purpose audit, 30 Nov 2026)

`tools/progression/check_purpose.py` lists kept items nothing uses; the map is [purpose-map.md](purpose-map.md). Ian's calls:

1. **Orphaned mob drops are split by fit** (#1133): each of the 19 drops whose gear or vanilla-brew use was cut becomes a
   Core alchemy ingredient or a Tinkers modifier, whichever matches its one verb.
2. **Depth materials are done now, under #347**: the 8 "Tinkers material candidates" get a material or modifier each, or
   are cut; they don't wait as hooks.
3. **Unobtainable kept items: check each, cut if no source** (#1135): code-given ones keep a row naming the verb.
4. **The audit grows to blocks, mobs and structures** (#1136).

Defaults taken without asking: dev and test items shipped in jars are hidden (#1135); broken chains get their step back or
are cut, item by item (#1134).

Defaults taken in #1136 (blocks, mobs and structures; map groups 6 to 9):

- **A verified verb lives in the ledger, not in the audit's regexes.** A row whose notes start `verb: <what it does>` is
  skipped; `tools/progression/mark_verb.py` adds it (copying the winning glob row, so gates stay). About 330 code-driven
  false leads were marked this way.
- **Idle stations are cut** unless kept as decor (#1190): the Brewery kettle, Farm & Charm's cooking pan and Meadow's
  cooking frame lost every recipe to "one cooking pot" and the keg.
- **Ian's call (30 Nov): a mob needs a drop or a job in the world** (#1192): a boss, a mount, worker, trader or
  pollinator, a summon, a bucket, or a system that names it. A bestiary page alone is not a job. A mob with neither gets
  a pack-material drop (alchemy first, as in group 1), a `verb:` on its `mob:` row once its job is checked, or goes with
  its mod's cut job.
- **Ian's call (30 Nov): scenery is world dressing** (#1193). The 182 structures with no chest, spawner or job stay as
  they are; the audit lists them and judges nothing.

### How #1133 split the 19 drops (30 Nov 2026)

Defaults taken by the rule "one verb each", recorded in each item's ledger row:

- **Alchemy, where the verb is a brew.** Alex's Mobs registers its own mob effects; the drops that brewed them in vanilla
  stands now key the same effect on Core's cauldron, data-only: cockroach wing (and ootheca, folded into one Cockroach
  ingredient) to Bug Pheromones, dropbear claw to Clinging, bone serpent tooth to Lava Vision, blood sac to Soulsteal (Leech
  flask), tarantula hawk wing to Debilitating Sting (Sting oil), bear dust to Fear (Dread curse, gravewater). Warped muscle
  keys Strength (Brawn flask), withering dust a thrown Wither curse, gazelle horn a Pronking draught (safe fall distance;
  its AM speed potion would have been a second Hare's draught), the Enderman tooth a Blink draught (the one new Java verb,
  `AlchemyInstants.blink`).
- **Roads, where a brew for the verb exists.** Crab claw (reach), barnacle tooth (the sea), penguin feather (cold) and the
  Lich's exanimate essence (Arcana) are ingredients with paths of their own toward the brews that already do the job
  (rule 13), not new brews.
- **Tinkers, where the verb is a weapon's.** The Naga fang gives Tinkers' own Venom modifier (its venombone home was cut);
  two shark teeth give the new Serrated modifier (Exsanguination, a bleed). `shark_tooth` merges into the serrated tooth;
  sharks still shed it in code, so `#exile_tinkers:shark_teeth` holds both.
- **Code, where the mod already gives it a job.** The leafcutter pupa founds an anthill with a queen
  (`ItemLeafcutterPupa.useOn`); its ledger row starts `verb:`, the audit's mark for a job that lives in code (#1136).
- New brews go to the tincture map (Act 2) when the water map has no room, and brews added to an extra base later
  (`alchemy_more.LATE`) take free spots around its shipped nodes instead of nudging them.

## Mob uses and factions (30 Nov 2026)

Design: [docs/mob-uses-and-factions.md](../mob-uses-and-factions.md), from the purpose audit's 130 mobs (#1192). Ian:
"give uses to all of those; even if it is just decorative pelts … doesn't have to be every one … consider how we can
have some of them be factions that tie into base defense and the empire building side."

1. **Ian's call: factions turn friendly by reputation, not a truce.** Each town holds a standing with each invasion
   force, raised by trade and gifts of its wants, lowered by kills on the town's land. Friendly (25): no bands or
   muster there, and a member moves in. Allied (60): its fighters can join squads, paid in its wants ([#1239](https://github.com/cybersicilian/exilecraft/issues/1239)).
2. **Ian's call: all four friendly sides.** The Deep Ones, the Umvuthana, the kobolds, and the piglin prisoner as the
   Cinder Host's resident. The Hush, the Gleaning and the Cinder Host stay locked hostile (default).
3. **Ian's call: the Drowned Muster** is the 14th invasion: Deep Ones from the water at seaside towns, Act 4
   ([#1240](https://github.com/cybersicilian/exilecraft/issues/1240)).
4. **Ian's call: pelts tan to leather or dry into rugs**; one rug tinted from the spawn egg for every species, and
   own art for the big five (tiger, snow leopard, gorilla, elephant, rhinoceros) ([#1236](https://github.com/cybersicilian/exilecraft/issues/1236)).
5. **Defaults:** drops reuse the mod's own item where one exists, new items only where none does (four: snapper scute,
   basilisk eye, hanger silk, grave dust) ([#1237](https://github.com/cybersicilian/exilecraft/issues/1237)); jobs only code shows get a `verb:` row after a check,
   critters go to `#exile_core:gildable` ([#1238](https://github.com/cybersicilian/exilecraft/issues/1238)); a dozen odd ones are left as leads (doc § 5).

## Accessory slots: only the pack's kinds (30 Nov 2026)

1. **Ian's call:** a player has 3 to 6 generic accessory slots, the coin purse, 1 to 3 arrow slots, 1 to 3 bullet slots
   and a shield slot. The Accessories mod's own twelve per-kind slots, the Aether's and Neo Vitae's sentient armour
   sockets go; any kind a mod adds later is filtered off the player too (`Accessories.PLAYER_SLOTS`, Exile Compat's
   `accessories.PlayerSlots`). Mobs keep theirs.
2. **Ian's call:** the back slot (pack or wings), Iron's spellbook slot and the Linked Typewriter slot (cut on 30 Nov
   with its compat mod; Ian: no point to it) stay as their
   own slots, since their mods read only those.
3. **Ian's call:** a shield in the shield slot blocks as if held when the off hand is empty (drawn into the off hand
   for the block, back afterwards). Default applied: any item that can shield-block fits; the main hand's own use
   always comes first. See docs/accessories.md.
4. **Ian's call:** the generic slots take any accessory but wings, ammo and shields. Defaults applied: packs stay on
   the back with the wings (one worn pack); the spellbook and the Linked Typewriter stay in their own slots, since
   their mods read nothing else; items made only for cut kinds (the Aether's gloves, pendants, rings, capes and shield
   of repulsion; Accessories-only hats and belts) go in the pool, asked of Accessories' own rules
   (`accessories.PoolKinds`).
5. **Default, Ian asked:** no atlas slot. The atlas works from anywhere in the inventory, so a slot of its own adds
   nothing; it may go in a generic slot. Its old `atlas` slot (Exile Wilderness) is cut with the rest.

## On-screen text from the 30 Nov wave, made diegetic (#1112, 30 Nov 2026)

The action-bar audit (`tools/pack-audit/action_bar.py`, #518) failed on 22 calls. Every one became a Cue or Ledger
note; none was allow-listed. Defaults applied:

1. **The market stall's merchant quotes aloud.** "Bread, 3c apiece. I've 12 left." is a speech bubble over the merchant
   (`Cue.say`), and the selected good shows as a ghost over the counter. A spoken price is dialogue, not a HUD figure
   (`docs/feedback.md` now says so).
2. **Why a refusal happened goes into the Ledger once.** The knock (`Cue.no`) is the feedback every time; the rule
   behind it is a hint the first time: a craft below its skill (stump grid and cooking vessels, which also says what
   the old "Botched it" line said, that practice steadies it) and a Trading Post outside a Market Hall (what a hall
   needs). The skill and level a recipe wants are not shown at the moment of refusal; the Ledger's skill pages hold
   them.
3. **Flames in thin air fizzle** (hiss and smoke) when placed or relit in a flameless biome, instead of a line.
4. **The weatherglass draught shows the sky to come** within five minutes, only to the drinker: drips before rain,
   more as it nears; a far rumble too before a storm; glints of sun before the rain clears. Settled weather shows
   nothing. The minutes and the season turn are no longer read out.
5. **Plain knocks:** a full warband refusing a new member (at the member), a spell circle beyond the caster's or pen's
   reach, and a spent found card fizzling in a cast. The factory port's role shows on its face; the wrench adds a
   dust mark.
6. **Forms' lines are Ledger notes,** not purple chat: `exile/hints/forms.json` (triggers `exile_core:form_gained`,
   `form_cured`), so a form file no longer carries `gained` / `cured` text.
7. **Allowed as text:** `/graphics` answers through its command source (a command's reply), and the Breeder's Loupe
   reading opens as a parchment page (`Cue.read`), the home for lists and figures.

## Workshops in the world (30 Nov 2026)

1. **Ian's call:** all six shared changes go into the workshop mechanism: the batch sits in the appliance, a recipe
   rack on the table, one stroke verb per appliance, the world as conditions (water, heat rungs, light, chimney),
   townsfolk and Create work the appliances, done shows in the world. docs/workshops-in-the-world.md, #1156-#1161.
2. **Ian's call:** none of it may change progression, the early game above all. Applied as the guard in that doc:
   nothing new is required, the old way keeps working, strokes speed and never gate. Checked by
   `tools/progression/check_workshops.py` against `docs/progression/workshops-baseline.json`.
3. Defaults applied (not Ian's calls, change freely): order of work 2, 4, 1, 3, 6, 5 (cheapest and fewest-clicks
   first); only Core's appliances hold batches, another mod's leaves it at the table; bare hands always stroke, the
   alchemy paddle and bellows strike harder; the progress glance stays beside the done signals.

## Unloading what sits outside progression (#1105, 30 Nov 2026)

Ian: "go through and remove from the loading and storage anything that is outside of the progression of the modpack so
we can save on those resources (and then everything that in turn generates from those)".

1. **Nine jars leave the pack.** Every id each brings was already cut or merged in the ledger and no kept mod requires
   it: Create: Stats & Power (188 blocks, 78k block states, its berry worldgen and helmets), Power Grid, Better Motors
   with Better Library (its only user), Wooden Sails, Power Loader, Mixed Casing, Chromatic Return, Create: Metallurgy
   and Create: Better Material. Their merge targets (Create Encased gearboxes, Alloyed steel, ChemLib dusts and
   tungsten, Create's refined radiance and shadow steel) are other mods' items and stay. Chromatic Return's three
   recipe overrides stay: they are plain `create:mixing` recipes that make Create's refined radiance, shadow steel and
   chromatic compound, and need no jar.
2. **What a jar drop takes with it.** Its configs, keybind defaults and contextual-key rules, Almost Unified
   priorities and Paraglider wind sources naming its blocks (an unknown block can fail the whole wind file). Ledger
   rows, recipe rules and generated tables stay as history; family generators now read a missing jar as empty
   (`repo_paths.index_json`) instead of crashing.
3. **Every Compat follows the ledger.** Its blacklist now carries a generated section: Quark's variant and Lootr chests
   and leaf carpets (cut by Quark config, so their modded-wood copies are too), Ender IO's silent pressure plates,
   Railways' TFC tracks, and the Crabber's Delight palm and Twilight mangrove wood types (merged) beside Vinery's dark
   cherry. Default: an original counts as out when cut, or hidden with a `replaced_by`. A hide with no replacement
   stays: Dynamic Trees branches are hidden because they are world blocks, and blacklisting them would strip
   dynamic trees from modded woods; Iron's wisewood is structure-only but obtainable, so its furniture stays.
4. **Left for follow-ups** ([#1106](https://github.com/cybersicilian/exilecraft/issues/1106)): mods with a few live ids among many cut ones (Ender IO keeps its conduits,
   Create Stuff Additions its brass cube, New Age its solar plate); per-mod config switches that might unregister
   hidden blocks rather than hide them (each needs a boot to confirm). Macaw's classic trapdoor is blacklisted for
   modded woods by hand though the ledger now keeps it (`recipe`): a logical-completion gap for the decor family.
5. **Tier 2 (#1106).** Create Stuff Additions leaves the pack. Its nine kept recipes (coral revival, sponge filling and
   pressing, crying obsidian and name tags by haunting) use only Create's and vanilla's recipe types, so
   `datapacks/exile-progression/data/create_sa/recipe` serves them. Its brass cube merges into Create's brass block.
   Create: New Age leaves too. Ian asked, "given our working adding satisfactory and factorio; do we need anything
   from New Age?", and the answer is no: the engine grid's biomass burner (Act 6) and geothermal vents (Act 7), plus
   Oritech's big solar panel (Act 8), cover what its solar heating plate did. Neo Vitae reads
   `config/neovitae/materials.json` at mod construction, so its diamond, emerald, lapis, quartz and amethyst
   fragments, gravels and dusts (15 cut ids) are no longer registered. Its other materials stay, because its code
   holds them by name. Ender IO goes once Exile Core has its own wires: Ian chose "rebuild wires, drop it"
   ([#1230](https://github.com/cybersicilian/exilecraft/issues/1230)).
6. **What stays loaded, and why.** A code survey (javap) checked every other mod with a large cut set for a config
   switch that skips registration. None has one. Quark (Zeta registers disabled modules), Supplementaries and
   Amendments, Botania, Ars Nouveau, Copycats and Diesel Generators only hide content. Aether, Twilight Forest, TFMG,
   Immersive Engineering, Iron's Spells, Superb Warfare, Goety, Deeper Darker, Legendary Monsters, Oritech and Create
   Alloyed have no switch at all. Each also carries live progression content, so the jar stays, and their cut ids stay
   registered but hidden, with no recipe. The one code-only lever is a Mystical Agriculture plugin that stops
   registering cut crops ([#1231](https://github.com/cybersicilian/exilecraft/issues/1231)). Railways'
   compat tracks for absent mods are already unregistered (`registerMissingTracks = false`), so the census
   over-counts them. Macaw's classic trapdoor gap is now
   [#1232](https://github.com/cybersicilian/exilecraft/issues/1232).
7. **Cut ids in kept mods are not registered (Ian, 30 Nov 2026: "every kept mod", then "enable all 120 now").**
   Since no mod has a switch, Exile Compat refuses them itself (`UNLOAD_CUT_IDS`): a mixin on NeoForge's
   `RegisterEvent` skips every block and item the ledger cuts or merges in a namespace listed as enabled in
   `pack/config/exile_compat/unload.json`. Mystical Agriculture's 26 cut crops leave its crop map whole
   (`MYSTICAL_CUT_CROPS`), since MA holds its crops and would miss their items. `tools/progression/unload.py --write`
   generates the lists (6,208 ids in 120 namespaces); `enabled` is kept by hand. It is in Exile Compat, not Exile Core,
   because it patches other mods (Ian). Hidden ids stay registered: they can be intermediates or world blocks. All 120
   are on untested, under the test hold: Ian's boot settles which come back out
   ([#1231](https://github.com/cybersicilian/exilecraft/issues/1231)).

## Terraria and its mods (audit, 30 Nov 2026, #1183)

Ian: "Let's exhaustively audit Terraria (and its biggest mods) content, and figure out how we can fit that into our
progression and narrative." The audit is [terraria/README.md](terraria/README.md), with 399 rows in four slices. It
finds that the pack has most of Terraria already; the gaps are verbs no system teaches yet. Nothing is built yet.

**Ruled by Ian, 2026-11-30** (question cards; the record is on #1183):

1. **The Hollowed's boss** (#1163): **not kept.** The Wither stays their boss, and the defector arc from Act 7 stands
   as written. The Surveyor (#1164, Act 9 Moon chase) and the boss catch (#1165, the three water bosses fished up)
   **are kept**.
2. **Travel between towns** (#1180): **not kept.** #29's no-teleport rule stands; Recall stays a Recurrence reward.
3. **Charged weapons** (#1173): **kept** as charge cells, a third ammo kind for guns and turrets; the 28 Nov cut of
   powered tools and armour stands.
4. **The Dissonance** (#13): **kept**: spreads by contact, held by terrain and several lenses (`problems.json`
   `dissonance-front`).
5. **The Deep** (#1170): **kept**: breath, pressure and light by depth at Act 5, on Core's AREA trigger (#1169).
6. **Challenge nights and events** (#1171, #1172): **kept**: the Long Toll, the Wreckers, the Sour Moon in place of
   Enhanced Celestials' blood moon.
7. **Capstones and keepsakes**: Lineage (#1175) and Heart Containers fitted at the pod (#1176) **kept**; the Hollow
   relic (#1167) **not kept**.
8. **Town finds**: carried instruments (#1174) and rare-creature bounties (#1177) **kept**; **music disks for biomes**
   in place of cylinders (#1181, Ian's own option); sealed vaults (#1179) **not kept** (the Foundry's Cast Locks stay
   as designed in `docs/inspiration/2026-11-29-acts-5-onward.md`).

9. **Structures** (Ian's follow-up: a trap-filled pyramid, a dungeon that looks like one; `terraria/structures.md`).
   The pyramid (#1196): **YUNG's Better Desert Temples back on**, rethemed, with three pieces of ours and the
   Reliquary kept as the small tomb; **no guardian**, the traps and the star chart are the challenge. The Foundry
   (#1198): **dressing and layout** (long and sloping halls, an atrium), with per-player chests. Traps (#1197): Ian,
   "Use our turret system from base defence?": **a trap mode on the turret core**, which targets players in its cone
   after a tell and draws from a hidden ammo store, swapped in for the templates' dispensers. The dispenser stays cut.

Defaults with no call: invasion leaders become barred minibosses (#1166), the Thrummother gets Settling sites (#53),
the Occultor changes verb rather than the Meridian (#1168), mob statues stay decor, no tax dividend, nothing new in
Act 5.

## Terraria, wave 2: the content catalogue (4 Dec 2026, #2194)

Ian: "Let's go through all the content in Terraria and start seeing where we can fit it in, replicate it, or otherwise
adapt it in." Four item-level slices (enemies, building and tools, consumables and growing, gear and world modes),
355 rows; summary and build list in [terraria/README.md](terraria/README.md) § Wave 2.

**Ruled by Ian, 2026-12-04** (four multi-select cards; ticked took the recommendation):

1. **Enemies.** The Dissonance gets a trait rule plus one native mob, the shardling, sharing its table with Starborn
   (#2182), not a new roster. The sand-swimmer is the sand boss's young, one model at two sizes (#2183). **Not
   taken:** Sour Moon rabbits turning hostile (critters stay safe every night) and a gilded hostile (gilding stays a
   collecting thing).
2. **Building.** No new themed furniture sets (Chipped and Create Deco carry themes; the 8 GB heap). The first hook
   stays ParCool's at Agility 60. What burns where: plain flames drown under water and in the Deep (#2187).
   Effortless Building fitted with a Construction cap (#2186).
3. **Consumables.** Netted critters are live bait (#2188). Cave fishing opens at Fishing 10 (#2189). All ~13 new
   brews (#2190). Table effects grow to about twelve, by cuisine (#2191).
4. **Gear.** Rename every Terraria name, ours and the source mods' (#2181). Kit swap at an armour stand (#2192). A
   per-character one-life option (#2193). Fairies give light and one sense per colour (#1176).

Defaults with no call: the DPS meter is kept as a gauge row (#1174); the Hollowed outrider (#2185).

## MineTorio into the pack (factory-sim, #1146, 30 Nov 2026)

Defaults taken without asking (`families/factory-sim.md` § Applied); Ian can overrule any:

1. **Flyers open at Act 7.** MineTorio's guide puts them only in the biter dimension, so they come with the gate, not at
   Act 5 as the audit's act table had them. Chargers and burrowers are 5, bombardiers 6, tankers 7 and overminds 8,
   following its evolution order.
2. **Nests from the Frontier ring.** `nestMinDistanceFromSpawn=3000`, where the Settling ring ends, so small biters wake at Act 3.
3. **Its floors stay as paving.** Stone brick (0), concrete (1) and refined concrete (4) speed walkers and stop mob
   spawns, and burrowers can't dig under concrete. Its walls and gate are cut for vanilla walls and Superb Warfare.
4. **Recipes by material role.** The kept pieces' recipes are new. Redstone carries the signal wires, quartz the
   combinators, cobalt the defender, sculk sensors and amethyst the distractor, silicon and plastic the destroyer,
   nickel the gate, aluminium and lithium the spidertron, and Prometheum its remote. The key pieces are big grids (#700).
5. **Its death body is a hook, not a cut.** No config key turns it off. The #632 boot shows whether it or Gravestone
   takes a dead player's things.

## XP sources lane xp3: stations, wave two, vehicles, senses (#1030, #915, #956, #744, #1029, 30 Nov 2026)
1. **A station's craft pays its recipe type's row.** Any recipe a mod credits to a player through vanilla's
   `triggerRecipeCrafted` (the "recipe crafted" advancement hook) pays the `exile/act_xp` row named by its recipe type
   (`event/StationActs`). Botania reports this way, so the mana pool (3), petal apothecary (4), runic altar (6) and terra
   plate (12) train Arcana from `act_xp/botania.json` with no Botania code. The crafting table and furnace report too;
   their types have no row (crafting XP stays `recipe_skills`). Ars' apparatus (6, a craft started), scribe's table
   (8, a glyph set) and ritual brazier (8, a ritual lit) pay from compat mixins; the blood altar (4 + 2 per tier) pays
   the nearest survival player within 8 blocks, the one tending it, since the altar runs on its own.
2. **Wild plants are Foraging.** Every `skill_xp` row for a `wild_*` plant, and the wild bushes (hazelnut, foul berry,
   dry bush, wild sunflower and vines, Aether berry bush), pays Foraging instead of Farming (#915). Sown crops stay
   Farming.
3. **Second-wave acts (#915):** milking a cow or goat pays Husbandry 2, at most every 10 s (a cow milks without end);
   mounting a hunt trophy pays Hunting 15, the first of each species; healing another player with an Iron's spell pays
   Warding 3 + 1 per heart (up to ten); NTGL's rounds are Gunnery's (`projectiles/guns`). Create Big Cannons' shot
   stays Siegecraft's job, not Gunnery's.
4. **Driving a machine trains Exploration and Engineering (#956):** any vehicle that is no boat or mount (a minecart,
   a train or contraption, an Offroad car) pays both, 4 per 50 m, whether you steer it or it has no driver; riding while
   someone else steers is still Hitchhiking. A minecart passenger, Hitchhiking before, now drives.
5. **Farming's yield bonus covers animals (#744):** a farm animal a player kills (no pet) may drop one more of its
   first drop, at the same chance as a ripe crop.
6. **The senses draughts (#1029)** show what they sense as particles only the drinker sees, sampled once a second:
   dowsing marks groundwater on the ground above it, starwatch raises pillars over fallen stars within 96 blocks,
   clearsight makes invisible creatures shimmer, soulsight trails soul fire over the undead and the place you last died,
   the weatherglass reads the coming weather on the action bar every 30 s. Silvertongue takes a tenth off per grade, up
   to half, at villagers and Exile Commons' shops and market stalls.

## Performance defaults (30 Nov 2026)

Calls from the performance pass. Measurements are in `docs/memory-budget.md`.

1. **Simulation distance 8 by default** (`pack/config/defaultoptions/options.txt`, applied on a player's first launch).
   The group plays on one host's world over e4mc, and that host ticks the chunks around every player: vanilla's 12
   is 625 chunks a player, 8 is 289. Render distance stays 12, so the view is unchanged; farms, mobs and machines
   beyond 128 blocks of every player pause. Players can raise it in Video Settings.
2. **FerriteCore `compactFastMap` and ModernFix `deduplicate_location` on** (#1047). FerriteCore's
   `useSmallThreadingDetector` and ModernFix's `dynamic_entity_renderers`, `faster_item_rendering` and
   `clear_mixin_classinfo` stay off: each mod warns of crashes with other mods, and the pack has 559 mods.
   CC: Tweaked's start-up tab build, which passed the watchdog on the full pack (#833), is handled by #968's
   on-demand build (`CC_TABS_ON_DEMAND`).

## Food fluids keep their age (#1051, 30 Nov 2026)

Ian's call: fluids keep their age, it averages out naturally, and age matters only for fluids with spoilage.

1. **The batch rides on the fluid.** A spoiling bowl or bottle emptied by Create (item drain, or by hand into a tank)
   pours a fluid carrying `exile_core:fluid_batch`: its stamp's day, grade and cook level (an unstamped one counts as
   made today). A food that never spoils pours a fluid with no batch, which behaves exactly as before.
2. **Mixing averages by volume, never refuses.** Two batches of one fluid are one fluid to NeoForge's sameness test,
   so tanks, pipes, basins and drains mix them. NeoForge's `FluidTank` (under Create's tanks, basins, drains and
   spouts) sets the volume-weighted day as it fills; the day is kept as a fraction, so a trickle of fresh soup into a
   big tank still moves it. Grade and cook level take the lower, as stacking does. Fluid that a machine made (no
   batch) counts as today's when it meets a batch.
3. **Filling takes the day.** A spout's filling recipe, or filling by hand from a tank, stamps the bowl or bottle with
   the fluid's day rounded down to a whole day (never fresher than the average), the vessel's own shelf from the food
   table, and the batch's grade.
4. **Limits.** Another mod's tank that does not extend NeoForge's `FluidTank` keeps the day of what was there first
   (it still mixes, because sameness ignores the batch). Fluids carry no storage climate: a tank is not a cellar
   (Spoilage.Storage applies to items in rooms, not fluids), so a tank holds soup at room rate.

## Soft Cooking gate on the stove and the stockpot (#1085, 30 Nov 2026)

1. **Farm & Charm's stove** pays the gate as the dish leaves it, as the Farmer's Delight pot does: fine dining's keys
   now name the `farm_and_charm:stove` machine (Candlelight's seven stove dishes; 17 keys became 24). Below Cooking 15
   the finished dish may botch: it is taken back from the output slot, its ingredients spent.
2. **Kaleidoscope's stockpot** botches into its own failed dish: when the lid goes on and the pot settles a recipe its
   keys name, a cook below the level may get suspicious stew instead (the pot's no-match result). The stockpot move's
   keys now name the `kaleidoscope_cookery:stockpot` and `flex_stockpot` machines (6 keys became 130).
3. Both blocks joined `exile_core:kitchen/vessels`, so their last user is the cook the gate reads.

## The crafting stump comes from a mat, not a recipe (Ian, 30 Nov 2026)

> Superseded 2026-12-02: the mat is cut and the stump is cut from a log with a knife ("No crafting grid to start with").

The stump was one log in your own grid, and planks were one log on the stump: the same input for two results. Ian:
make the stump a tangible interaction instead.

1. **Peel a log bare-handed.** Use any log with an empty main hand (not sneaking, which is Carry On's lift): it strips
   as an axe strips it, through the same tool-modification event, and sheds one bark strip (`exile_tinkers`
   `act0/BarkStrips.onBareHand`). The axe keeps the verb too.
2. **A bark strip makes a crafting mat** in your own 1x1 grid (`exile_core:crafting_mat`, recipe
   `exile_core:crafting_mat` from `#exile_core:bark_strips`).
3. **Lay the mat on top of any log** (stripped ones included, so the peeled log serves): it becomes that wood's
   crafting stump where it stands, grid facing you, the mat used up (`crafting/CraftingMatItem`). It fires the `place`
   hint and lead step, as setting a stump down did.
4. **The twelve `exile_core:crafting_stump/<wood>` recipes are gone**, and the hand station names no recipes now, so
   a log in your own grid makes planks.

Consequence, accepted for now: bark strips (and so the bark binding) are bare-handed from minute one rather than after
the first axe. Bindings carry no stats; bark's traits are stripping and kindling. If that makes the bark binding beat
cordage too early, gate the bare-hand peel to one strip per log type or slow it, rather than bring the recipe back.

## No static trees in any overworld biome (#1235, 30 Nov 2026)

Ian: "Something is generating non-dynamic trees in the world. This is a failure of the continuity" (rule 1, Dynamic Trees owns trees).

1. **Every overworld biome cancels static trees.** Dynamic Trees' own canceller reaches only `minecraft:*` biomes and
   dtterralith's only `terralith:*`; Exile Core's tree pack (`trees/exile_core/world_gen/feature_cancellers.json`)
   cancels `minecraft:`-type tree features in every biome tagged `#minecraft:is_overworld` or `#c:is_overworld`. On main
   that left 55 static tree placements in 35 biomes (Blooming Nature's, ours, Ars', Spawn's). Left alone: the Twilight
   Forest (its own dimension, #812). Terralith's floating alpha islands, left alone until 2 Dec 2026, grow oaks now.
2. **Stand-in species until #812.** The biomes that lost their trees grow the nearest Dynamic Trees wood
   (`trees/exile_core/world_gen/default.json`): Blooming Nature's aspen as birch, larch, fir and cypress as spruce,
   baobab as acacia, fan palm and ebony as jungle, swamp cypress as swamp oak; the hazel coppice's standards as oak; the
   verdigris wilds' azalea grove as Dynamic Trees' azalea. Blooming Nature's own woods come back with their species.
3. **Kept static trees are a tag, each with a reason** (`#dynamictrees:feature_canceller_exclusions`): Ars Nouveau's
   archwood forest (its only archwood until #812) and Fish of Thieves' banana plants (a herb, not a tree). The fruit,
   lemon, cinnamon, nut and rubber trees it kept until 30 Nov 2026 are Dynamic Trees species now ("fruit trees and
   grafting", point 4).
4. **Checked twice:** `tools/pack-audit/static_trees.py` (offline, CI when a pack-run is present) and
   `StaticTreesGameTest` (`-PwithDynamicTrees`). Autumnity's maple has its own feature type and stays static in the
   maple forest until #1023; our redwoods are not tree features (#71).

## Worn tools don't place (30 Nov 2026)

Ruled by Ian: a stone or anything else that has no durability of its own but gains it in use (today: a loose rock,
flint or cobblestone worn as a hammerstone, Exile: Tinkers' `HammerWear`) cannot be placed as a block. Placing it and
mining it back would hand over a fresh stone and wipe the wear. Exile Core's `gear/WornPlacement` stops only the
place step, so using the block in front of you (striking the knapping surface) works as before. **Still placed:**
food (a cake is food first) and blocks with a block entity, which hold state of their own; a stack whose item has
durability by default was a tool all along and is untouched. Gap left as is: a worn food or block-entity item that is
placed and picked back up comes back fresh. No such item wears today; give it its own wear store if one ever does.

## Acts get Age names (30 Nov 2026)

1. **Ian's call:** each Act carries an Age that names its technology: 0 Copper, 1 Brass, 2 Silver, 3 Electric, 4 Steel,
   5 Alloy, 6 Echo, 7 Silicon, 8 Void, 9 Orbital, 10 Starfire. Drafted from each Act's materials, power, heat and
   storage tiers; "Orbital Age" rather than "Space Age", which is a Factorio expansion's name.
2. **Display form:** "Act 4: Foundry Keeper, the Steel Age", or the Age as a subtitle where a full line does not fit
   (the progression map's column heads, the Compendium's progression plate, the in-game act card's small line).
3. **One declaration:** the `Age` column of the Acts table in `docs/progression/README.md`. Tools read it through
   `tools/progression/acts.py` (the progression map, the wiki's Act pages, the Compendium plate, the ladder report);
   in game it is `exile_core.act.<n>.age`, and `python3 tools/progression/acts.py --check` fails when the two drift.

## The 30 Nov issue sweep's calls (#918, #930, #946, #1051, #1062, #1073, #929, #860)
Recorded in [design-calls-sweep-1130.md](design-calls-sweep-1130.md) while this file was being edited elsewhere:
goggles worn as an accessory; the Netter's net perks; Enderite and its Foundry breaking; the Act 8 mining tier; the
smeltery alloying only with the Keeper's Crucible (Create's mixer stays a road); brine lithium at Act 5; food-fluid
batches averaged by volume and kept slower in cold tanks; Legend Seeker's marks, lures and night lines.
## Energy wires without Ender IO (#1230, 30 Nov 2026)

Ian chose "Rebuild wires, drop it": the four wire colours and the facades are Exile Core's own blocks
(`docs/wiring-conduits.md`) and Ender IO left the pack. Defaults taken without asking; Ian can overrule any:

1. **The wrench configures a side in place; there is no screen.** Right-clicking a strand's arm cycles that colour's
   side both → insert → extract → off, and on a join to another wire turns it on or off; a click and sparks at the socket say which (#1300).
   Fewer clicks than Ender IO's screen, and nothing to learn but the wrench.
2. **No per-connection priority.** Ender IO let each connection carry a number; ours share round-robin, every insert
   end in turn. Rule 2 (verbs, not numbers): a player who wants one machine fed first wires it on its own colour.
3. **Redstone is a breaker.** A redstone signal into a wire tile stops it taking energy in; Ender IO's per-side
   redstone modes are gone. A lever cuts a circuit, which is the one job redstone had on the wires.
4. **Facades keep Ender IO's four kinds and their meaning.** Plain shows the wires only through a paint that lets light
   through (glass); transparent hides them even then; hardened takes obsidian's blast resistance and hardness. An
   unpainted facade can't be put on (it says to paint it at the bench first).
5. **Ids kept 1:1 in Exile Core's namespace** (`exile_core:conduit_binder`, `exile_core:conduit_facade`, ...); the
   four wires are `exile_core:<colour>_wire`, four items for one block, `exile_core:wire_bundle`. Recipes are the same
   shapes as before (5 binder, 2 copper wire, a dye and a lead plate make 8).
6. **Not checked in a client yet.** GameTests prove the colours, the flow, the rate and the facades; the look (strands,
   facade tint, reveal) waits for a client check, #1252.

## Score and scenes (#1245, #1255-#1257, 30 Nov 2026)

Ian: "choreograph the soundtracks and make sure we have cinematic cutscenes ... an emotional experience", then "we
also need ambient music and instructions on how to preserve consistency". Design in `docs/score-and-scenes.md`,
tracks in `docs/music.md`. Defaults taken; Ian can overrule any:

1. **Few, short scenes at the story's hinges only**: the Wake, act and arrival vistas, a reveal and a fall per boss,
   seven story scenes and the credits. Never while anyone can be hurt; group scenes hold the fight.
2. **Anyone can skip their own view, always** (hold Sneak); a seen scene plays short. Fewer clicks, and no one waits.
3. **Only names in the letterbox; speech is a world bubble.** Keeps `docs/feedback.md`'s rule; the kill cam and act
   card are the precedent.
4. **The Toll grows up**: three notes in Act 0, completed by the first boss's fall, one note per Reach, whole again at
   the end; the Draw is silenced when the Hollow Star falls.
5. **Silence is scored**: the first night, the breath after each fall, the night after the Warden.
6. **Ambient beds** (16, music.md group A) fill the gaps under the music, melody- and percussion-free, 10 LU below.
7. **Consistency by anchors, house tails, a take log and one mastering chain** (music.md "Keeping it consistent");
   no sound effects in music, since the world and Ambient Sounds make them.
8. **Tells beat the score**: music dips under every boss tell; everything tuned in the world rings in the Toll's notes.
9. **The credits tell the group's story first** (Iterations, first finds, last blows), then the makers and the mods.
10. **No Suno connector**: Suno has no public API, and the third-party MCP servers drive it with the user's session
    cookie, which agents won't install or handle. Generation goes through PixelLab's music tool or by hand in Suno
    (Ian's call, below).

## Progression on advancements; Leads and other advancements gone (30 Nov 2026)

Ian: "Let's ditch the quest book and all advancements, and then use the advancement system to rework the entire
progression system." Guide: [advancements.md](advancements.md).

1. **Tabs (Ian's card).** One tab per act plus the trade tabs leads-plot.md planned. The old Leads convert one lead
   to one node; their plot (leads-plot.md) is now the plan for the tree.
2. **Record only (Ian's card).** Advancements record and guide. The act moved onto them (an act tab's root); the
   readers that already used the act keep reading it. No new gate names an advancement, so README rule 12 (soft gates)
   is untouched. A node's `after` is a criterion, not a gate on any verb: steps still count from the first login, so a
   player who ran ahead earns the node the moment its `after` is met (the Leads' rule, kept).
3. **Bespoke toast (Ian's card).** A parchment slip, icon and title in ink; tasks are a quill scratch, goals add a red
   wax seal, challenges a gold seal and a low bell. Act roots show the act title card instead of a toast. Chat
   announces challenges and act openings only (default applied).
4. **Better Advancements (Ian's card)** draws the tree; the Ledger's old Leads ribbon opens it.
5. **What stays as an invisible switch** (default applied): advancements with no display that aren't recipe unlocks,
   and the `silent` list (Twilight Forest's progress locks, our boss switches under `twilightforest:exile/` and
   `aether:exile/`), loaded without display or parent. Recipe unlocks go: EMI is the recipe viewer.
6. **Town refusals** leave the Ledger with the Leads spread; the refusing resident and the Wayfinder's Help name
   them (default applied). The pinned-lead ribbon (#263) goes with the spread.
7. **Old flags** (`fire`, `pottery`, `exile_frontier:steam` …) map to their nodes in each tab's sidecar, so
   `Progress.knows` answers the old names; new readers name the advancement.
8. **Content built from the plot** (defaults applied, agents' choices kept): 22 tabs, 149 nodes. The 43 old leads
   converted one to one; 50 new act nodes, all `required: false` so only the old boss chain opens the next act; 58
   trade nodes in 12 tabs. The Aether's bosses follow the ledger's acts (the Slider at 5, the Valkyrie Queen at 6, the
   Sun Spirit at 7), not the plot's "all at 5". Steps whose trigger doesn't exist yet are approximated by the product
   (carry it, place it) and listed in #907; rows waiting on content (#13's Splinter Matriarch and Mossback Engine,
   residents, invasions #422) are left out until it lands. `ender_dragon/eyes` checks standing in a stronghold
   (vanilla's `follow_ender_eye` is stripped). An advancement the server doesn't know (its mod missing) never blocks
   an `after` or an act's opening, as a missing lead never blocked.
- **Tab grounds are ours, one family.** Ian, 30 Nov 2026: the advancement composition was "hideous color pairing"
   (vanilla block textures as tab backgrounds: honeycomb, redstone, purpur, prismarine, amethyst, bookshelf). Every tab
   now has a generated 16x16 ground at one lightness and low saturation (acts L 0.20 S 0.16 speckled stone, trades
   L 0.24 S 0.20 grained hide); the hue alone marks the tab. Palette in `tools/advancements/grounds.py`.

## Act 0's capstone; acts end on their bosses; amethyst from Act 0 (#1321, #1326, 30 Nov 2026)

Ian asked for a node map of Act 0 ending in a first capstone ([acts/act-0-landfall.md](acts/act-0-landfall.md)),
then: "The boss fight should be the culmination of the act, not the start of the next act."

1. **An act ends on its boss.** The kill is the act tab's last required node (challenge frame); the boss's drop heads
   the next tab. Applied to Acts 0-1 (Bellbronze now opens Act 2), then Acts 2-9 (#1326, [design-calls-sweep-1130.md](design-calls-sweep-1130.md)).
2. **Act 0's capstone is the first machine** (`turning`, "The wheel turns", challenge frame), since Act 0 has no boss.
   The Cracked Tuning Fork moved to Act 1: its recipe takes brass (iron without Create), so the Ring comes after the
   smeltery and the press, both now required.
3. **More Act 0 content** (Ian: "more optional content ... as well as some other mandatory nodes"). Required:
   `charcoal`, and `roof` now required. Optional: `first_kill`, `camp` (hidden), `lore` (hidden), `hum` (now optional),
   `glide`. Act 1's duplicate `glider` went.
4. **Amethyst shards from Act 0, by three roads** (Ian: fixes 1 and 2 "both, but I'd also like to be able to trade
   for it"): one in every cold camp pack, geode shards and clusters at Act 0 (Mining 1), and the Peddler's wares.
   Defaults applied: one shard per camp, 16 copper each, two a day; budding amethyst and blocks stay Act 2.
5. **Landfall is a sequence in game** (Ian: "make it a proper node sequence in Minecraft as well", then "Both": layout
   and order). New tab option `sequence: true` in `tools/advancements/gen.py`: every node also waits on its parent.
   Landfall's tree is one column per stage (head, then its tasks), ending on The wheel turns.

## The factory engine's performance, units, nodes and biters (#1143, #35, #1144, #1221, #1146; 30 Nov 2026)

Ian: "we'll need to figure out how to manage this though because I'm sure that these tech mods aren't optimized for
this". Defaults, built:

1. **Two clocks and a budget.** Loaded engine components tick every tick; unloaded ones step every 20 ticks,
   round-robin, inside 2 ms of each server tick (`ManifoldConfig`). A backlog past five steps is dropped as
   dilation: distant factories slow down, the server never does. `/manifold stats` shows the cost.
2. **Foreign machines never run unloaded.** An adapted Create, Oritech or IE machine is replayed from rates counted
   where items, fluids and energy cross the engine's own ports, never by polling the machine (#1144).
3. **Units.** The engine grid is in W; Satisfactory's MW is 10 kW (constructor 40 kW, miner 50 kW, biomass burner
   300 kW), beside the alternator's 144 kW. FE meets the grid at the grid interface, 1 FE/t = 2 kW.
4. **Power reservation.** An engine machine reserves its draw while it is placed and linked, not only while it
   crafts, so a grid never flickers between powered and unpowered. Revisit if play shows idle draw matters.
5. **Adapters group and never mint.** Foreign machines whose engine edges sit within 8 blocks of each other
   (`adapterLineRadius`) replay as one line. A line replays only what it was measured doing, limited by its inputs:
   one that gives the engine items must take items or FE from it, so a source with no engine input (a cobble
   generator, a farm) never replays unloaded (#1144).
6. **Nodes** (superseded 2026-11-30: Resource Nodes was cut; see "Resource Nodes cut; Satiscraftory miners read real ore" below). Each pack ore gets a Resource Nodes node in its act ring, one per ore at 1 in 256 chunks
   (`datapacks/exile-ores`); lead's node is in the Settling (Act 2) with tin and gold. Upstream's ore replacement is
   off. A Satiscraftory miner on a node runs at the node's refill rate, about 4 items a minute on a fresh normal node,
   so a node is a slow, endless trickle rather than a mine; the pressurizer and purer nodes are the way up. **Ian's
   call** if that feels too slow in play (#1221, #1141).
7. **Biters come through our raids, not MineTorio's.** MineTorio's biters are a raid force (`raid_forces/biters.json`):
   a town draws them at air pressure 0.1 or more once a nearby player reaches Act 3, and they march on the strongest
   polluter within 4 chunks. Band size stays the raid pressure's; evolution is not a second multiplier. Smog Night
   (after the Wither, pressure 0.25) is their invasion. Worms (stationary nests) and flyers (Storm Night's verb) are
   left out. Leaves wither at pressure 0.5, and withered leaves absorb 0.4 air a minute against living leaves' 1.5,
   so a dying forest stops cleaning the air. The three lines are defaults to tune in play (#1146).
8. **Engine buildings are crafted, not conjured** (Ian, 2026-11-30: "move the Factorio stuff into the normal
   crafting"). The build gun no longer turns raw materials into a building: each building has a bench recipe in its
   act's materials, and its building cost is one of itself (lane belts one a block). The gun stays as the reach and
   lane tool. Recipes are defaults by material role; the materials family may revise them (#1141).

## The overworld's wild woods are Dynamic Trees (#812, #581; 30 Nov 2026)

Ian: "dynamic trees EVERYWHERE". Defaults, built (species in `tools/progression/generators/nature/dt_woods/*.json`,
populators in `trees/exile_core/world_gen/default.json`):

1. **Every wild wood has its own species.** Blooming Nature's ten (aspen, baobab, chestnut, cypress, ebony, fan palm,
   fir, larch with a golden crown, swamp cypress, swamp oak) replace the stand-ins in its biomes and are spliced into
   the vanilla biomes it added trees to; Ars Nouveau's four archwoods (the archwood forest, and a rare splice for its
   rare mix, so its dense mix is no longer a kept static tree); Alpine Whispers' arolla pine (groves, snowy plains);
   Meadow's pines and alpine birch (the meadow); Goety's pine and windswept tree (hills and mountains), and its marsh
   and rotten trees for their saplings. Numbers start from Dynamic Trees' nearest vanilla wood (rule 10).
2. **Palms are Dynamic Trees' palm type, one per wood.** Beachparty's palm is the beach palm (Crabber's palm stays off,
   merged); Fish of Thieves' coconut palm is its own wood, on its tropical island and one beach palm in four; Spawn's
   date palm grows on its islands (its own feature type, removed by a biome modifier); Blooming Nature's fan palm in
   the desert oasis. Fronds are drawn from each mod's leaves texture until they get frond art.
3. **Fruit that grew on the trunk drops from the leaves**, 1 in 20 and from felled crowns: Ars' four pods, Crabber's
   coconut (from Beachparty's palm), Fish of Thieves' coconut, Spawn's dates. Each stays its tree's fruit.
4. **What stays out, with why.** Alex's Caves' pewen, ancient, thornwood and licoroot trees stay static: they grow on
   cave floors, which no Dynamic Trees populator reaches. Goety's haunted tree (leafless, sapling only) and its chorus
   woods (the End) get no species. Species' birted birch becomes Dynamic Trees' birch, so wild birches no longer carry
   birt dwellings (follow-up). Fish of Thieves' banana and mango are fruit plants, the orchard's. Blooming Nature's
   river trees are not replaced: Dynamic Trees leaves rivers bare.
5. **One chestnut tree** (rule 1). Blooming Nature's chestnut and Garnished's chestnut nut tree were two chestnut
   trees; Blooming Nature's is the one. Its leaves bear Garnished's chestnuts (one leaf in four, as Garnished's own
   per-nut trees), and Garnished's chestnut sapling (a planted cracked chestnut) grows it. Garnished's other eight nuts
   keep their own species on the nut wood.
6. **One in-game check for every world.** `StaticTreesGameTest` now covers the Twilight Forest, the Aether, the
   Undergarden and the Otherside beside the overworld, and nothing is tracked as waiting any more (Autumnity's maple
   is a species, #1023).

## Dynamic Trees in the other dimensions (#812, 30 Nov 2026)

Ian: "dynamic trees EVERYWHERE", the Twilight Forest, the Aether, the Undergarden and Tinkers' slime islands included.

1. **Every other dimension's woods are Exile Core species** (`tools/progression/generators/nature/dt_woods/`):
   Twilight oak (with rainbow oak, swamp oak, large and giant oak on its branches), canopy (giant canopy, the spooky
   forest's dead canopy), Twilight mangrove and darkwood; the Aether's skyroot and golden oak; the Undergarden's
   smogstem, wigglewood and grongle (and their bushes); the Otherside's echo tree. Their static trees are removed by
   `remove_static_trees/<mod>.json` biome modifiers (TF's giant trees are their own feature types, which no Dynamic
   Trees canceller sees) and the biomes grow them through `trees/exile_core/world_gen/default.json`. Modded ground
   is Dynamic Trees soil (Aether grass and dirt, deepturf and deepsoil, echo soil). Leaves without a sky need no light.
2. **Golden oak keeps the Aether's felling:** its branches drop skyroot logs and, felled with a golden amber
   harvester, 1-2 golden amber a log. The harvester tag holds only cut axes (#1307).
3. **Kept static, each with a reason:** the magic trees (never generate; each grows a core block a branch cannot
   host); the Aether's holiday tree (seasonal, presents), crystal island tree and gold dungeon golden oaks
   (built by their feature or dungeon); TF hollow stumps (a log decoration). The tree-typed ones are in
   `#dynamictrees:feature_canceller_exclusions`. No longer static (2026-12-01): Tinkers' slime and clay island trees
   (#1305) and the huge mushrooms of TF and the Undergarden (#1306), below.
4. **Checked by** `tools/pack-audit/static_trees.py`, which now audits the Twilight Forest, Aether, Undergarden and
   Otherside biomes too, counts trunk-provider giants as trees, and follows inline placed features to their configured
   trees (it had missed the Aether's skyroot that way). Playtest points (TF structures, the dark forest canopy,
   densities): #1308.
5. **A structure's or a mod's own tree feature can name a species** (#1305): Exile Core's feature type
   `exile_core:species` grows one named Dynamic Trees species from its JoCodes. The six Tinkers island structures
   are overridden to name them (greenheart, slimy skyroot, enderbark, bloodshroom; Dynamic Trees' oak, birch, spruce,
   acacia and jungle on the clay island); planted slime saplings turn into the species, ichor saplings into the
   ichorshroom. Enderbark is a plain tree on mangrove's branch codes (no aerial-roots system); sky slime vines are not
   hung. Lean: the island structures stay Tinkers', only their trees change.
6. **Huge mushrooms are Dynamic Trees+ mushrooms** (#1306): the Undergarden's blood, ink, puff, veil and indigo (a
   family per stem, a cap per cap block) and TF's mushgloom are Exile Core species; TF's red and brown canopy
   mushrooms are Exile Core species on Dynamic Trees+'s mushroom family and caps, rooting in grass and stone too.
   Their configured features are overridden to `exile_core:species` rather than removed, so each mod's own placement
   (cave layers, biomes, troll caves) stays; a `spacing` of 3 keeps eight-a-layer placements from growing into each
   other. The static growths: the engorged blood caps' blood globules move to felled blood caps (one cap in five,
   2-6, the static odds); seeping ink and the veil's drapes, decoration with no use, no longer generate.
7. **Found on the way:** none of Exile Core's earlier species shipped JoCodes, so Dynamic Trees' world generation
   grew none of them (#1370). `dt_species.py` now takes `jo_codes` per species.
8. **Every species has JoCodes, from the nearest-shaped donor** (#1370; 2026-12-01). Codes are branch shapes only;
   the species' own wood and leaves fill them. A species without `jo_codes` takes its shape's default
   (`default_jo_codes`): by type (swamp: swamp oak; fungus: crimson; palm: below), else growth kit (conifer: spruce;
   jungle: jungle; dark oak: dark oak), else the Dynamic Trees family it borrows, else oak. Small trees (signal energy
   10 or less: the orchard fruit and nut trees) take small donors: apple oak, cocoa (jungle) or Terralith's sparse
   spruce; bushes (2 or less) the oak undergrowth. Overrides where a better donor exists: aspen, alpine birch,
   canopy and dead canopy from tall birch (tall, high crown); baobab, Goety's windswept and wigglewood from acacia;
   cypress from Terralith's northern spruce (tall, narrow); the maples from Terralith's maple; smogstem from birch;
   giant canopy from mega jungle; giant twilight oak from Quark's ancient tree (broad, huge); Twilight mangrove from
   mangrove. No jar ships palm codes (Dynamic Trees has the palm type but no palm species), so the four palms grow
   plain trunks of radius + 4 to 6 blocks under their crowns. `dt_species.py --check` fails when a species has no
   codes. Shapes and heights are a playtest point (rule 10).
## MineTorio's bot network and base defence return (2026-11-30)

Ian kept MineTorio, narrowed: "keep the biter raids and nests, especially played up for horror, and parts of the
logistics systems and base defense systems" (#1146). Twenty-one ids came back from the cut list. Rows are in
`ledger/factory-sim.csv`. The audit is in `families/factory-sim.md` § "Bot network and base defence". In-game checks:
#1335. Ian's questions: #1336. Calls 1, 2, 4 and 9 below are those questions. Each default stands unless he
overrules it.

1. **No poles; FE goes straight into each machine.** Read from the jar: every MineTorio machine block (the radar,
   roboport, laser turret and dimension gate among them) registers NeoForge's energy capability, and it only takes FE
   in. So the energy wires power them directly. Poles and substations stay cut: a pole also gives FE out, which would
   make it a wireless FE carrier beside the wires (rule 1). `joulesPerFe = 100` puts MineTorio on the pack's unit
   (1 FE = 100 J, 1 FE/t = 2 kW). Its default of 50 would make every Factorio watt cost twice the pack's rate.
   **Ian's call** (#1336) if he wants the small and medium poles back as a MineTorio-only area feed.
2. **The radar's verb is finding nests.** It marks every biter nest within 7 chunks on MineTorio's map (its own help
   text). The worn radar (`terra_curio`) shows enemies near you. Create Things and Misc's radar tracks a contraption's
   targets. The cost: it reads one uncharted chunk every 10 s out to 7 chunks (`ServerLevel.getChunk`), which
   generates that terrain but keeps none of it loaded. Act 4, nether quartz as its pulse. **Ian's call** (#1336):
   keep it, or cut it as a third radar.
3. **The flamethrower burns oils the pack makes for it.** The jar hard-codes its fuel to MineTorio's crude, heavy and
   light oil (`FlamethrowerTurretBlockEntity.burns`), and nothing in the pack makes those, so two Create mixing
   recipes do. One is the farm road: biodiesel thickened with a slimeball in a heated mixer gives light oil (Act 5,
   `minetorio:mixing/light_oil_from_biodiesel`). The other is the well road: the pack's crude (`#c:crude_oil`, Act 7)
   gives MineTorio crude, `minetorio:mixing/crude_oil_from_oil`. Light oil is the strongest of its three fuels, so
   the farm road is a real choice, not a stopgap. Heavy oil has no road, since a third oil would add nothing new.
4. **Construction robots repair and build.** *(Ian, #1336: "Bring blueprints back".)* A construction robot flies repair
   packs to whatever biters cracked within 55 blocks of its roboport, and builds or takes down what a blueprint,
   deconstruction planner or copy/cut-paste tool marks (Act 6, workbench). The upgrade planner stays cut: what it
   upgrades (belts, inserters, assemblers) is cut.
5. **The robots' bodies are in their own recipes.** The flying robot frame stays cut. Each robot is propellers, a
   lithium cell (lithium's role: the light cell), a precision mechanism and its tool: a brass hand for the logistic
   robot, super glue for the construction robot. One intermediate fewer.
6. **Logistic chests are a chest, an electron tube and Factorio's dye.** Red is the passive provider, purple the
   active provider, yellow storage, blue the requester and green the buffer. Funnels and hoppers reach them too (item
   handler), so robots and Create lines can share a chest.
7. **The defences' acts follow the biters'.** Small biters come at Act 3, so walls, gates, the gun turret, firearm
   magazines, land mines and repair packs are Act 3. The radar is Act 4. The flamethrower turret and piercing
   magazines are Act 5, with the chargers and burrowers. The bot network and laser turret are Act 6, the thinnest act
   per level (39 rows a level). Artillery is Act 7, with the biter dimension and its nests. Engineering levels follow
   the act ladder (15, 22, 30, 38, 46); walls, gates and repair packs train Construction.
8. **One verb each beside the pack's defences.** The MineTorio wall is the one biters damage and robots mend (their
   structure damage lands only on MineTorio walls, gates and machines). The gun turret turns a magazine supply line
   into guns: beside the arrow turret (racks), the coin turret (money) and the guardian beam turrets (held beams). The
   land mine fires only under a hostile; the claymore is directional. The laser turret runs on the grid with no ammo.
   The artillery turret hunts nests on its own out to 224 blocks; Create Big Cannons are built and aimed by hand.
9. **Three magazines.** The firearm magazine is lead bullets (lead's role) in an iron case. The piercing magazine wraps
   it in steel, and its verb is getting through a big biter's flat armour. *(Ian, #1336: "Add uranium rounds".)* The
   uranium magazine (Act 8, two uranium ingots round a piercing magazine) is the round for behemoths.
10. **Turret XP is inert.** MineTorio turrets store their kills' XP and offer it to players. Exile Core's
    `VanillaXpRemoval` cancels the change, so the screen gives nothing (rule 8). No hook is needed, but #1335 checks it.

## Biters played for horror (2026-11-30)

Ian, 2026-11-30: "keep the biter raids and nests, especially played up for horror", with all four touches. Each is a
small addition on systems the pack already has (the raid framework, Exile Core's air and withering, the act gates);
nothing new to craft, no new art, MineTorio's own sounds. Hooks in
[factory-sim.md](families/factory-sim.md) § "Biters through the raids"; checks in #1327; Ian's open choices in #1328.

1. **Waves come at night; dread is heard and seen in the fog.** Bands already roll only at night and leave at first
   light; Smog Night is now `dark_only`, so its waves stop at first light and the wave then on the field is its last
   (the Long Toll's dawn rule, reused). The fog and the chittering are client-only, read from the biters the client
   already tracks (`#exile_legends:dread`): 3 biters within 48 blocks start the fog, 9 make it solid at 18 blocks, a
   dried red-brown; a pack 20 to 96 blocks off and out of sight chitters from its direction. Nest guards count, so a
   hive is felt before it is seen. No packets, no server cost.
2. **Nests creep toward the factory, and stop at its edge.** Exile Core's pollution step blights 3 columns a nest
   per 30 s (radius 10: withered crowns, coarse dirt, dead bushes) and creeps a new nest 20 blocks toward the
   strongest polluter within 8 chunks about once in 20 minutes. It halts 48 blocks short: nests besiege a factory and
   never found inside it, so the siege is a front a defence can meet, not a spawner in the yard (fair horror). Never
   within 3000 of spawn (the Frontier ring, as `nestMinDistanceFromSpawn`), 32 of a player, or past 6 nests within 48
   blocks. MineTorio's own random expansion stays on at its defaults (NORMAL, 30 minutes), pinned in the config.
3. **Burrowers erupt through earth, never through concrete.** Over heavy smoke (0.4) from Act 5, a third of a biter
   band, and Smog Night's wave-2 burrowers, come up 6 to 24 blocks from the polluter inside the town after a 3 s
   tremor (dust, knocking, chittering below): the tell is the fairness. Only through earth (`#exile_legends:burrowable`),
   so never onto a roof or through a built floor, and never through MineTorio's concrete even buried two blocks down.
   Concrete stays the verb that stops burrowers outright: open yards between machines, and the marching burrowers'
   own tunnels. Whether only concrete should stop eruptions is Ian's (#1328; one tag to empty).
4. **The biter dimension is a hive that hunts.** Its biomes are the Overworld's, so nothing is a biome
   override. Its day turns as the Overworld's (Ian, #1328: "Normal day cycle"; a midnight pin was tried and dropped,
   so MineTorio's solar panels work there), and the client gives its effects id (never registered by MineTorio) a hive sky: no clouds, fog solid at 40 blocks,
   the colour of old blood, biter and worm calls all round. After a 2-minute grace the hive hears the player: a Queen
   or Overmind with nothing to fight within 48 blocks (growing 8 a minute to 160) screeches and comes; crouching
   halves the range. The bosses' own fights are unchanged (fair: their tells and bars), and the screech says one is
   coming and from where. Leaving resets the grace.
5. **Lean by data.** Eruptions are an `eruption` block on a raid force or invasion (and an `erupter` group role),
   night-only is `dark_only`, the blight and creep are `nests`/`blights` rows beside the withering table, and every
   MineTorio id is a `required: false` tag entry or a row dropped when unregistered, so the pack runs the same without
   MineTorio. Erupters waiting to come up live in memory only (a restart drops them; the band fights on).
## Resource Nodes cut; Satiscraftory miners read real ore (2026-11-30)

Ian, 2026-11-30: "Universally, I don't like the ore system in the vision of the mod I have" (Resource Nodes and its
node pressurizer cut); of Satiscraftory, "I like that quite a bit and want to also preserve it, though the infinite
ore patches will have to be tweaked", with "resource scanners on [the buildings] (and also as a map filter) that
dictates throughput" and "some sort of world generation cue to indicate it far enough out". Defaults applied (#1271):

1. **No node blocks; a miner scans the real ground.** It counts ore by `#c:ores/<kind>` tag in a 13 by 13 column under
   its drill head, down to the bottom of the world, and mines the commonest kind (the ore block's own drop). Option:
   let the player pick the kind (the scanner's radial) instead of the commonest.
2. **Throughput is the count.** One item a minute per 3 ore blocks, at most 120 a minute (Satisfactory's Mk1 on a pure
   node); under 6 ore the miner can't be placed. Ordinary iron ground gives about 15 a minute, a deposit 60-120. Tuning
   numbers in `OreRichness`; don't block on balance.
3. **The vein does not drain (Ian's call to flip).** A miner removes no blocks and runs forever on its cached scan
   (rescanned once a day while loaded, so ground a player digs out counts). Its scarcity is that rich ground is far
   out. Option: **the vein drains** — an abstract reserve proportional to the ore count (say 50 items per ore block),
   kept per miner on the engine's run meter, so a deposit is a mine that ends (rule 5, finite early) and a miner must
   move. That needs a reserve account per miner (saved data, as the cut node strain had), about a hundred lines.
4. **One miner to a patch.** A miner whose column overlaps a loaded miner's column is refused, so two miners can't
   double one deposit.
5. **Deposits from the Frontier out, with a tell.** One chunk in 64 per ore (Ian: "Deposits commoner"; was 128) (11 ores), 4-6 veins of size 24 at the
   ore's own depths, held to the Frontier ring or the ore's own ring if farther (diamond: Hardlands; nickel: Outlands);
   the tell is a host-rock boulder with the ore showing through, sunk into the ground. All pack blocks (cobblestone,
   stone, cobbled deepslate, deepslate, the ore), so no new art. The Nether gets none (its heightmap is the roof).
6. **The map filter is the scanner's own HUD map** (per-chunk counts from loaded chunks only, 16 chunks each way, rich
   = at least twice the median and 24 blocks). No pack map has an overlay API; a filter on the Wilderness minimap is
   #1329. `/findnode` is gone with the nodes.
7. **Satiscraftory's own node blocks stay registered** (no items, not generated) for old dev worlds; nothing places
   them. They can go once no world needs them.

## Resource Nodes' late dependents, rehomed (2026-11-30)

Two pieces landed on main while Resource Nodes was being cut, and both read its nodes. Defaults, built (compiled, not run):

1. **The kobold delver digs real ore** (#1283, `exile_legends.factions.Delvers`). Once a day it digs up to four blocks
   of `#c:ores` from the town's ground (96 blocks of its centre, nearest columns first, loaded chunks only; sections
   whose palette holds no ore are skipped), puts their drops in the town's stores and leaves the host rock (stone,
   deepslate or netherrack). So a delver wears the ground down as a player would, finite like any hand mine; full
   stores stop it with the block left in place. Iron gives 4-8 raw iron a day, close to the node's 8.
2. **Act 3 drive shards come from real ore far out** (#1116). Any Overworld ore block (`gen_ores.py`'s ore table, lead
   included) broken in the Frontier ring or beyond, by hand or by a Create drill, adds a drive shard one time in 50
   (`exile_ores:drive_shard_from_ore`, a loot modifier gated by `exile_wilderness:ring`). Same odds as the node rule,
   same "mining is where the slugs hide"; a Satiscraftory miner rolls no loot table, so it finds none.

## Foxfire Hollows: the glowing mushroom caves (2026-11-30)

Ian: "a glowing mushroom biome a la Terraria". On his card: a deep cave biome; "this should be the replacement for
Mycelium Islands. Mooshrooms should be Spore Cows etc."; and all four verbs offered (Alchemy reagent, living light,
glowing critter, spore hazard). Built in Exile Wilderness (`docs/biomes.md`, "Foxfire Hollows").

1. **Where.** A cave biome from about y 0 down under mild, fairly wet inland ground, overlaid on vanilla's points in
   our TerraBlender region. Caves pass the rings, so depth and deepslate are the gate (as Alex's Caves).
2. **Mushroom fields retired.** The ring data gained `retired`: a retired biome is swapped for its climate stand-in in
   every ring. Mushroom fields left the Outlands' land and guaranteed lists; nothing gated on them but the mooshroom,
   which now lives in the hollows. The hollows carry `c:is_mushroom`, so mushroom-keyed content follows.
3. **One verb each.** Foxfire: a light that grows (spreads in the dark, huge caps from bone meal), and an Alchemy
   road east to the light and sight brews; it is not in `c:mushrooms`, so it never stands in for a food mushroom.
   Spore Cow: renewable foxfire (shearing). Glowworm: the jar critter and the best-luck Tide bait (luck 3). Spore air:
   lung sickness below y -24 (respirators, clearbreath), the hollows' teeth; no new sickness.
4. **Lean.** One block family (foxfire, its cap); stems are vanilla mushroom stems, floors vanilla mycelium, the cow
   vanilla's mooshroom renamed and retextured (two mixins put foxfire on its back and in its shear drops).
5. **Untested.** Compiled only; Ian boots. The climate box (how common the hollows are) and underground Spore Cow
   spawning are the things to watch.

## The flint knife works bare; work shows what it makes (2026-11-30)

Ian, playing Act 0: sticks wouldn't whittle and there was no way to a tool handle. Whittling needs a knife in the
other hand, the only knives were daggers and swords, and a dagger needs a handle: a loop. The walkthrough and four
hints still said "two sticks stacked make a handle", a recipe that no longer exists (#390 made handles whittled).
Ian: "I should be able to knap a flint knife by itself", and "knapping ... doesn't tell me what I'm knapping, just
shows an outline".

1. **A bare knapped blade is a knife.** `#exile_tinkers:bare_blades` (the small blade) sits in
   `#exile_tinkers:fibre_cutters`, and through it the carving knives: it cuts fibre 3 in 4 and whittles. Its one verb:
   the knife you have before any tool. It is not in `#c:tools/knife` (cutting board), which stays the dagger's.
2. **Finite early.** A bare blade wears through hammerstone wear (`HammerWear.wear`): the first cut splits one off the
   stack and gives it a durability bar, 96 cuts, then it snaps. Grass cutting doesn't wear it (vanilla only wears
   damageable tools). Balance is a default, not settled.
3. **Show, don't tell.** Knapping, carving and the forge's anvil draw the finished part, in the work's material, small
   and turning above the work (`act0/client/TargetGhost`, synced by `act0/WorkTarget`). No text: the diegetic rule.
   A Jade line naming the part would be the fallback if the ghost doesn't read.
4. **Guidance.** Walkthrough steps 8 to 9, the first-stump, knapping-stone and tool-head hints, survivalist guide 4 and
   the Landfall "edge" advancement now say how a handle is whittled. Compiled only; Ian boots.

## Oil springs show a tar seep, not a pillar (2026-11-30)

Ian: "oil spouts look like shit". Oritech's oil spring (`OilSpringFeature`, upstream jar and fork alike) stands a
column of still oil, 13 blocks or more, on the ground over each reservoir when `easyFindFeatures` is on.

1. **Skeuomorphic first.** The reservoir still reaches the surface, as a seep: a small pool (radius 1 or 2, ragged)
   sunk flush into the ground on the open shaft, ringed by grass dead to coarse dirt and a few dead bushes. Vanilla
   blocks only, no new art. A black pool in dead ground reads from a distance, so springs stay findable.
2. **Where.** `world/Seeps` (any feature that leaves a fluid column can call it) and
   `mixin/compat/oritech/OilSpringSeepMixin` (TAIL of `placeStructure`), gated on Oritech by `CompatMixinPlugin`.
   Exile Core, not the fork, because the fork doesn't ship yet (#267).
3. **Unchanged.** Oritech's reservoir and shaft, so a pump on the pool still drains the spring; `easyFindFeatures`
   stays on so bedrock ore nodes keep their boulders. New chunks only: springs already generated keep their pillar.
   Compiled only; Ian boots.

## One mango: Fish of Thieves' is Fruits Delight's (2026-12-01)

Two mango items hung from Dynamic Trees fruit trees: `fishofthieves:mango` under the island mango
(`exile_core:thieves_mango`, tropical island and sparse jungle) and `fruitsdelight:mango` under the grafted mango
(`exile_core:mango`). Rule 1, one item per job (#1314).

1. **Kept: Fruits Delight's.** Grafting, its crate, jam, tea and Create Cafe's mango tea already take it. The island
   mango species keeps its own leaves, seed and biomes but hangs the grafted mango's fruit block (`exile_core:mango`),
   so `exile_core:thieves_mango_fruit` and its models, loot and lang are gone (dt_woods/fishofthieves_orchard.json).
2. **Merged, not cut.** `fishofthieves:mango` is a merge row onto `fruitsdelight:mango` (hidden; `fishofthieves` joins
   gen_loot.py's `LOOT_MERGE_MODS`, so the seapost barrels roll Fruits Delight's). `fishofthieves:raw_mango` is hidden:
   only its own fruit block dropped it unripe, and no recipe takes either. No recipe lost an ingredient.
3. **Tags.** `#c:foods/mango` and `#c:fruits/mango` (Create Cafe's mango tea reads both) hold `fruitsdelight:mango`
   in exile-progression, so the tea's `tag_empty` condition no longer depends on Fish of Thieves. Compiled only;
   Ian boots.

## Ian's factory-sim calls (#1336, #1328, #1271; 2026-11-30)

Answered by question card; built where data, in lanes where code.

1. **One radar** (#1336): "Let's merge all the radars together please. Let's use Create Things and Misc's as the
   base." MineTorio's radar and Terra Curio's worn radar fold into Create Things and Misc's radar (its own section).
2. **Poles stay cut** (#1336): MineTorio's machines take FE from the pack's wires.
3. **Blueprints back** (#1336): blueprint, blueprint book, deconstruction planner, copy and cut-paste tools at Act 6
   (paper or a book, an electron tube and a dye each); construction robots build with them.
4. **Uranium rounds** (#1336): Act 8, Engineering 55.
5. **Any built floor stops an eruption** (#1328), as built.
6. **The biter dimension keeps a normal day** (#1328): the `fixed_time` override is removed; the hive sky, fog,
   sounds and hunt stay.
7. **Miners never drain** (#1271), as built. **The player picks the ore** (its own section). **Deposits commoner:**
   one chunk in 64 per ore (was 128).

## Satiscraftory miners: the player picks the ore (2026-11-30)

Ian, on the miners that read real ore (#1271): "Player picks the ore", not the commonest kind under the drill.

1. **What is offered.** The scan keeps every kind it counts under the drill; a kind with at least 6 blocks is offered,
   commonest first (`factory_component/miner/OreChoice`). Placing is refused only when no kind reaches 6.
2. **How the player picks.** Sneak-use on the miner with an empty hand moves to the next offered kind, wrapping round;
   the actionbar reads "<ore>: N ore, R/min (i of n)". Placing shows the same line, with a hint to switch when more
   than one kind is offered. No new screen: one click per kind.
3. **Defaults and memory.** A new miner mines the commonest, as before. The pick is saved on the miner, drives the
   unloaded producer, and survives the daily rescan; if the ground stops offering it, the miner falls back to the
   commonest (and returns to the pick if it comes back). Each kind's own count sets its pace. The ground still never
   drains, and one miner still reads a patch.

## One radar: Create Things and Misc's (2026-11-30)

The pack had three radars: Terra Curio's worn radar (`terra_curio:radar`, enemies near you, a bat drop at Act 1),
Create Things and Misc's handheld radar (`create_things_and_misc:radar`) and MineTorio's radar block
(`minetorio:radar`, brought back at Act 4 that morning to mark biter nests on its map; call 2 of "MineTorio's bot
network and base defence return" above). Asked whether to keep MineTorio's (#1336), Ian answered: "Let's merge all
the radars together please. Let's use Create Things and Misc's as the base."

1. **Create Things and Misc's radar is the one radar.** Read from the jar: it is a handheld item, not a contraption
   part. Used, it makes every living thing within 25 blocks glow for 3 s, on a 25 s cooldown. That already covers
   biters, raiders and the Warden. The ledger had two rows for it (Act 3 workbench and Act 6 engineering bench); they
   are one row now.
2. **It finds nests (MineTorio's verb).** Exile Core's `pollution/NestRadar` hooks the same use (NeoForge's
   `RightClickItem`, so no mixin and no fork). It points at the 3 nearest nests within 7 chunks, MineTorio's reach.
   Each nest gets a cue mark and a dial 4 blocks out in its direction, fuller the nearer, with the nest in its face.
   There is no text: the feedback is diegetic (`docs/feedback.md`). With MineTorio loaded, the pulse also charts the
   loaded chunks in that reach onto MineTorio's map (`MapData.chartAround`, by reflection, pinned to beta.112), so the
   artillery remote and turrets see the nests. It finds nests from the list the pollution step already keeps
   (`PollutionService.nests`, from `PollutionTable`'s `nests` rows): it never scans and never runs per tick. With
   pollution off, the radar still lights entities but finds no nests. The math is `exile-rules` `world/RadarSweep`,
   with a unit test.
3. **It comes at Act 4, on quartz.** Nests must be findable at Act 4, but the jar's recipe asked for an Act 6
   vibration mechanism (sculk). The radar now has MineTorio's parts in a 4x2 big-grid recipe at the workbench,
   Engineering 22: iron plates, nether quartz (the pulse), copper wire, an electron tube and a display board
   (`tools/progression/big_recipes/create_things_and_misc.json`). The vibration mechanism and brass speaker stay at
   Act 6. The warden tab's "Listening back" now asks you to craft the vibration mechanism, not the radar.
4. **The worn radar's verb folds in.** "Enemies near you" is what the handheld pulse does: on demand from Act 4,
   where the worn radar did it always from Act 1. That lean choice adds no worn readout or HUD panel. The worn radar
   merges into the handheld radar, and bats no longer drop it. The owner is Act 4 and made, not dropped, so it is not
   swapped into the bat's drop.
5. **The R.E.K. 3000 is two parts.** A combination joins worn accessories, and the handheld radar is not one. The
   combo is now the life form analyzer (the host) and the tally counter, the creature readout. It keeps its name,
   cost and place in the PDA chain.
6. **MineTorio's radar is cut** (merge into the handheld radar). Its recipe and big-grid spec are gone, and the
   removal rule lists it again. The artillery targeting remote takes Create Things and Misc's radar.
7. **Not merged: other jobs.** Weather2's forecast radar shows storms (weather, Act 3). CelesTech's star radar and
   surveillance radar find stars (space, Act 9). Neither finds creatures or nests, so they stay as they are.

In-game check: #1353.

## Content unification pass (2026-11-30, the cut-part swap table)

The pass (Ian: "make sure all the content coheres seamlessly with each other, and overall respects my content design
demands") walked all 34 families. Calls taken as defaults:

1. **Cut parts are swapped at load, not per recipe.** About fifteen kept recipes still asked for cut vanilla parts
   (Simulated's portable engine and Superb Warfare's charging station a blast furnace; Superb Warfare's cannon core,
   armament module, item interface and damage analyzer a piston, dispenser, dropper or observer; six Sophisticated
   Backpacks upgrades a piston or sticky piston; Lili's kiln a furnace; Meadow's camera a redstone lamp; our arrow
   turret a crossbow and fire control an observer; Candlelight's pot a wooden shovel; five Ars and Goety recipes an
   arrow). The generators that once rewrote them are retired (#1293), so new mods and new overrides kept bringing
   holes back. Exile Core's crafting-table swap (#170) became `IngredientSwaps`, read from
   `exile/ingredient_swaps/vanilla.json`: the crafting table to the stumps, the redstone machines to Create's
   (piston to mechanical piston, sticky piston to sticky mechanical piston, dispenser to deployer, dropper to andesite
   funnel, observer to content observer, lamp to glowstone), the furnace to the kiln hatch, the blast furnace to
   Exile Core's, the crossbow, bow and fishing rod to their Tinkers builds, the wooden shovel to a stick (it was only
   ever a handle) and the arrow to `#minecraft:arrows` (any arrow, Tinkers' included). Data, so a family adds a row
   when it cuts a part.
2. **Dead variants go with their wood.** Vinery's dark cherry wood is cut for cherry, so its planks never exist; the
   ten Let's Do Furniture and nine Hearth & Timber dark-cherry pieces (and our dark-cherry drying rack) could never be
   made. They are cut to their cherry siblings, the same look. Quark's deepslate and blackstone furnaces are cut to the
   kiln hatch: the vanilla furnace is cut (#410) and `#exile_core:retired_furnaces` kept them cold, so a crafted one
   never lit.
3. **Meat whose animal left goes with it.** WilderNature's deer and bison no longer spawn (Naturalist's and Alex's
   replace them) and nothing else drops their meat: its venison is cut to Naturalist's, the bison meat and horns are
   hidden (no source).
4. **One barbed wire.** Create Crafts & Additions' passive fence that hurts is cut for Superb Warfare's (Act 1), the
   same verb a tier earlier.
5. **No vanilla gear in our own loot either.** Terramity's catacomb, mud hut, fire lookout and snow fort chests rolled
   vanilla iron, chainmail and leather armour and iron tools (17 entries): they roll the Tinkers builds now, by the same
   tier table as `scrub_gear_loot.py`. The vanilla fishing rod left the seal's junk and the trash bag (junk, not gear
   worth rebuilding). Botania's Loonium keeps its bows by the standing #145 exception (mob AI, drop chance 0).
6. **No crop for a one-job metal.** Pyrium is the Echo of Tyros' loot-only trophy metal (materials call above), so
   Exile Core's pyrium crop gave a farm to a metal with one decorative use (rule 11). The crop leaves the crop table and
   its seeds, grist and crop are cut.
7. **Let's Do's wearables go** (rule 6; the family doc already said "every wearable is cut"): Candlelight's chef's
   boots, jacket and pants and Meadow's fur armour. A fur prefab with a cold-weather trait is the gear family's call
   (#1363).
8. **The checkers know the swap table.** `check_holes.py` no longer reports a recipe as a hole for asking for a part
   `IngredientSwaps` re-points.

## Gun forms on Create: Gunsmithing guns: damage and bullet speed per shot, the rest at build (#727; 2026-12-01)

1. **A form's conditional damage and bullet speed now reach NTGL guns, shot by shot.** NTGL has no per-shot stat
   event it reads back (`GunProjectileSpawnEvent` exists but is never posted), but each round joins the level before
   its first tick and before the shot spends its ammo. Exile Tinkers' `compat/ntgl/NtglGuns.perShot` hooks that
   (`EntityJoinLevelEvent`, no mixin): what the shooter's state adds over the build (`GunForm.beyondIdle`, read
   through `ShotMemory.beyondBuild`) goes on the round's own damage multiplier and its velocity. So a Kickwell-lock
   nailgun hits x1.6 in the air, a Patient barrel's first shot after a pause lands harder, and Endmark triples the
   last round. NTGL shots now feed `ShotMemory`, so Sustained, Patient and Blooded read NTGL fire too.
2. **The gap that stays: spread, fire rate, reload and added projectiles are build-time on NTGL guns.** NTGL reads
   them from the gun's config before any round exists, and rewriting the stack's config each shot would fight the
   client's own prediction of the shot. Their always-on parts are folded in at build, as before. The add-type stats
   with no NTGL counterpart (ricochet, piercing, seeking, auto, ammo save, knockback, blowback) still do nothing on
   a nailgun, gatling, blazegun or launcher; they are Iron's Arms components. The houses whose signature is one of
   these (Sustained's steadier spray, Running's quicker cycling, Hurt's faster reload) are Iron's-only signatures.
   Recorded in `docs/gun-forms.md`, Known limits.
3. **Damage effects stay multipliers.** A flat damage add on a form would be dropped on NTGL rounds (their damage
   multiplier scales the gun's own number); no form has one, and new forms should keep damage multiplicative.

Tests: `GunFormTest.beyondIdleIsOnlyWhatTheShotAddsOverTheBuild` (exile-rules). GameTest written, not run (agent
runs on hold): `CgsGunGameTest.kickwellNailgunHitsHarderInTheAir` (needs `-PwithGuns`).

## Ube's Delight, Miner's Delight and Incubation: crates are storage, nests are not furniture (#598; 2026-12-01)

1. **Crop and egg crates are storage furniture**, value 2, any room, at their unlock act, like Let's Do Bakery's
   bread crate: Ube's garlic, ginger, lemongrass and ube crates, Miner's cave carrot crate, Incubation's chicken
   and turtle egg crates (`exile/furniture/{ubesdelight,minersdelight,incubation}.json`).
2. **Incubation's eight nests get no furniture row.** They are livestock equipment (a hen lays and broods in one),
   set outside in a coop, so they score no room; Husbandry and the ledger already place them.
3. **Food effects need nothing per mod.** None of the three registers its own effect; their dishes apply Farmer's
   Delight's Comfort and Nourishment, which Exile Core's `FoodEvents.onEat` strips from every food it tables, and
   vanilla effects as Farmer's Delight's own dishes do.

## Jev judge: choices only, and a refused-images retry is a paid call (#79; 2026-12-01)

1. **Rooms ask Jev for choices only.** TypeSafe System One answers choice questions, so Commons' `RoomJudge` no
   longer lists the free-text `name` and `reason` fields it was never sent. A room's reason is the rules' (the
   fixture that typed it); rooms get no generated names. If a judge that answers free text returns them anyway,
   `RoomJudge.validate` still reads and trims them.
2. **The text-only retry after refused images stays on the budget.** When System One turns room pictures down
   (HTTP 400, 413, 415 or 422), `JevJudge` asks once more without them, and that second request takes a call from
   the daily budget like any other. The budget caps HTTP calls (what the key is billed for), not questions, and a
   free retry would let a misconfigured image path spend twice the cap.
3. **Left for a human with the server key:** the live check of image part names, rejection codes and compression
   against the endpoint (#79 item 5). Agents never handle the key.
4. **One budget, Core's (2026-12-02).** `RoomJudge` no longer has a daily cap (it was set to unlimited in
   `CommonsRoomTyper` and now is gone); Jev's `daily_budget` in `exile_core-server.toml` is the only count. To keep
   one close call from spending it scan after scan (each with fresh pictures, so a new cache key), a room the judge
   gave nothing usable rests on the rules for `RoomJudge.RETRY_MS` (6 hours) before it is asked again. A player's
   dispute is not held back by that rest.
5. **Contest re-asks reach Jev.** A dispute adds `"disputed":true` to the summary, so it is a different question and
   never answered from `AnswerCache` (tested in `RoomTest.aDisputeReachesTheJudgeEvenForAClearRoomAndSaysSo`). No
   skip-the-cache flag on `JudgeService.ask`.
6. **zstd is not required.** The 0.7.0 SDK compresses only when its runtime has zstd and sends plain bodies
   otherwise, and documents `compression: false` for APIs that refuse compressed requests. `JevJudge` sends plain
   bodies; the live check confirms the endpoint takes them. Image part names (`request`, then `asset-N` with
   `"assets": {ref: {"type": "image", "part": "asset-N"}}`) and the `TypeSafe-Danger-Zone-Images: true` opt-in match
   the SDK's code and README. The SDK documents 400 for a non-PNG/JPEG picture; 413, 415 and 422 stay in the retry set
   until the live check's `--probe-rejection` says otherwise.

## By-hand Act 0 leftovers settled without new pieces (#168; 2026-12-01)

The five items #168 still held after a023aba3, each decided lean (small, plugs into what exists):

1. **The crucible melts over any lit campfire or burning pit kiln** (`#exile_core:pottery/crucible_heat_sources`),
   not only a "charcoal fire". No charcoal-fire block exists, and a campfire burning logs or charcoal looks the same;
   a fuel check would be a hidden number, not a verb. Charcoal stays the pit kiln's and the charcoal pit's job.
2. **Molten metal stays molten in a lifted crucible.** Lifting is the pour's first half; a cooling timer would add a
   fail state with no verb to answer it. Unmelted pieces already come back when the crucible is picked up.
3. **No dry grass or firewood items.** Kiln kindling already takes straw, wheat, plant fibre, short grass, ferns,
   dead bushes, dried kelp and leaf piles, and logs are the firewood. The dead optional `exile_core:dry_grass` entry
   is dropped from `#exile_core:pottery/kiln_kindling`.
4. **No flint-and-pyrite striker.** The bow drill is Act 0's one fire-starting verb, and flint and steel follows; a
   third way to light the same campfire breaks "one mod per job". Pyrite stays a specimen and a chemistry input.
5. **First-steps hints for knapping, the bow drill and the pit kiln come from the generic triggers**, so they need no
   `ExileHints.fire` call of their own: picking up a knapping stone and a tool head (`first_knap_stone`,
   `first_tool_head`), placing a campfire (`first_campfire`, which the bow drill lights) and picking up unfired clay
   (`first_unfired`). Every id in `exile/hints/first_steps.json` matches a registered item, block or tag.

## Acts 0-3 deepened on the advancement tabs (2026-12-01)

Ian: "let's deepen Acts 0 - 3". Map: [acts/acts-1-3.md](acts/acts-1-3.md). Calls made with sensible defaults:

1. ~~**Act tabs carry the spine, trade tabs the trades.**~~ Superseded the same day (below). Required act nodes come from each act's ladder cells for
   Make, Power, Store, Move, Build, Explore and Fight; Survive, Settle and most of Magic stay in the Kitchen, Commons,
   Apiary, Spellcraft and Glyphcraft tabs, which already record them. One verb, one node, one toast.
2. **Required nodes are solo-doable.** Nothing required needs a one-per-town act (the charter), so a player joining a
   friend's town is never stuck on it.
3. **Acts 1-3 stay free-order strands**, not `sequence: true` like Landfall: from Act 1 the player works several
   strands at once, and the boss node's `after` lists every required node.
4. **New required work:** Act 1 the coke oven (`heat`), fireclay, crushed ore, drawn wire, a supply cart and poured
   concrete; Act 2 the precision mechanism, the mechanical arm and going down by a cave map; Act 3 the conduit facade,
   the computer and a physics-assembled vehicle. Each act turns on 8-10 required nodes now instead of 4-6.
5. **Side bosses are optional nodes** (Ancient Guardian, Cumulonimbus, Brood Mother): worth a node, never a gate
   (soft gates rule).

## Ian's calls on the content-pass questions (2026-12-01)

Ian answered the content pass's question cards on 1 Dec 2026.

1. **The Coin Die is cut, and forged coins with it (#1359).** Ian picked "cut the coin die entirely" over keeping
   forgery as the coin rule's one exception or making forged coins unspendable. README rule "Coins can't be made" now
   names it. Gone from Exile Commons: `CoinDieItem`, `economy/Forgery`, the `exile_commons:forged` data component,
   the Ledger's pass-or-catch, the server's forgery totals (`/commons economy` no longer prints them), the
   `forgery` block of `money.json`, the `COUNTERFEIT` relationship event, the recipe, model, texture and lang. Core's
   `Purse.refuse` stays as a general hook (no consumer today; its GameTest uses its own stand-in), so a later refused
   coin needs no new code. The ledger row goes, since the item no longer exists.
2. **One superconductor: CelesTech's merges into Oritech's (#1367, item 4).** Ian took the default. The old reason to
   keep both ("Oritech's is an energy cable block") went with #1104, which made Oritech's a crafting part. All 68
   CelesTech recipes that took `celestech:superconductor` take `oritech:superconductor` (`merge_item.py`), and the
   stellar foundry's two-copper route (`celestech:fundicion/superconductor`) is off, so Oritech's Act 8 recipe is the
   only way to make one: a second, cheaper route at Act 9 would be a second job for the same part.
3. **Sophisticated Backpacks' Advanced upgrades fold into the base ones (#1369).** Ian took the default. The twelve
   Advanced upgrades are cut to their base upgrade. Each base upgrade takes its twin's filter size in
   `pack/config/sophisticatedbackpacks-server.toml` (16 slots, refill 12), the magnet its range (5), and compacting
   also tries the full 3x3, so nothing the Advanced compacting did is lost. Three chest injects that rolled Advanced
   upgrades roll the base ones. What goes with the cut: the Advanced jukebox's twelve-disc playlist, the Advanced
   pump's placing and taking fluids in the world, and the Advanced tool swapper's filters; their base upgrades stay.
   Filter size growing with Tailoring (the issue's suggestion) is not built: a fixed size keeps the piece lean.
4. **Fur armour returns as a prefab (#1363).** Built as gear call 10's fur set above: Tinkers plate born with
   **Fur-lined** (the wearer can't freeze, which is also how Exile Core's whiteout tells who is kept warm), from
   `#exile_tinkers:furs` (Naturalist's fur, Garnished's polar bear hide) at the assembly bench, Act 1, Tailoring 5.
   Meadow's four fur pieces point at it.

## Every pillar moves in every act (2026-12-01, supersedes call 1 above)

Ian: "Acts shouldn't just be combat, but represent progression in most, if not all, of the pillars." Map and table:
[acts/acts-1-3.md](acts/acts-1-3.md) § Pillars by act.

1. **Each act tab gets a node for every pillar its ladder cells build**, even where a trade tab records the same
   craft: the act node asks for the act's step (Act 1 stove and pot, Act 2 feast, Act 3 machine kitchen), and the trade
   tab keeps its own depth.
2. **Required unless it's a long chain or shared.** Required: Act 0 sown crops, petals, leather and the paraglider;
   Act 1 stove, a market trade, a brew, a mineshaft or dungeon, pipes and tanks; Act 2 feast and quicksilver; Act 3
   machine kitchen and the novice spell book. Optional: Act 0 ruins, the outpost deed, the mellarium, subterranodon
   flight, the bit printer (long chains, or the first hour's free ranging).
3. **Structures by `location` on ids read from the mod jars**, so finding a mineshaft, tavern, ruin, island, mage
   tower or jungle temple can count. Acts 4-10 get the same pass in #1376.

## Every #minecraft:logs wood (#812 audit, 2026-12-01)

Each wood in `#minecraft:logs` (resolved across the pack's jars and our data) has a Dynamic Trees species or one of
the exceptions below. Species: Dynamic Trees itself (the vanilla woods and fungi), DT Quark (azalea, blossom,
ancient), DT Terralith, DT Plus, and Exile Core's species from `tools/progression/generators/nature/dt_woods/`.

1. **New species: Trail&Tales Delight's crystal crabapple** (`dt_woods/trailandtales_delight.json`). It never
   generates (the sniffer digs up its seeds; a planted crystal sapling grows it), so like Goety's marsh and rotten
   trees it gets a species to keep its sapling dynamic. Its crabapples hang as a Dynamic Trees fruit block; the tree
   drops its own pip (`exile_core:crystal_crabapple_seed`, Act 1).
2. **Not trees, so no species:** Hearth and Timber's beams (crafted from logs at the carpentry bench); Botania's
   livingwood, dreamwood and their glimmering forms (a Pure Daisy or the apparatus turns logs into them); Autumnity's
   sappy maple (a sap bottle on stripped maple); Cultural Delights' beanstalk (grown from magic beans, a crop, not a
   tree); Spawn's rotten log (fallen-log decoration and anthills); the Undergarden's ancient root and rogdoric ancient
   root (root features in the Forgotten Field, no sapling); Mowzie's clawed log (Umvuthana grove decor, no sapling);
   Fish of Thieves' small, medium, small-top and growable coconut logs (the trunk segments of its static palm, which
   the coconut palm species replaces) and banana stems (a herb, already kept static).
3. **Off or merged:** Crabber's Delight's palm (merged into Beachparty's), Vinery's apple and dark cherry (cut: Dynamic
   Trees' apple oak and cherry), Twilight Delight's ironwood (cut).
4. **Kept static, reasons already recorded:** the Twilight Forest's magic trees (each grows a core block, above),
   Alex's Caves' pewen and thornwood (cave floors, no populator), Goety's haunted tree (leafless, sapling only) and
   chorus woods (the End), great and elder redwoods (Ian's split by size, #71).
5. **The sepia fungus is a species (#1375, 2026-12-02).** The first Nether one: shaped like Dynamic Trees' crimson
   fungus, shroomlights and all, on the soul soil of soul sand valleys (`dt_woods/garnished.json`); Garnished's own
   feature is removed by `remove_static_trees/garnished.json`.
6. **Young and mature redwoods are species (#1374, 2026-12-01).** `exile_core:redwood` (spruce's numbers, a little
   taller) and `exile_core:mature_redwood` (mega spruce's thick trunk and JoCodes) on the redwood family and leaves.
   The grove's populator grows them two to one, as its static features did; a single redwood sapling or a 3x3 square
   grows them through `exile_core:species/redwood` and `species/mature_redwood` (5x5 and 7x7 still grow ours). Neither
   species has a seed or sapling: the squares stay the one way to plant a redwood, so their leaves drop redwood
   saplings and they do not claim the sapling as a primitive (Dynamic Trees would grow each sapling alone).

7. **What still grew static (Ian, 2 Dec 2026: "There are still trees generating that aren't dynamic").** Dynamic
   Trees' cancellers work in the vegetal decoration step alone unless they name stages, and see no tree inside a patch.
   Blooming Nature's aspen forest, forest edge, fen, baobab savanna, brushland, cypress fields, oasis, jungle river and
   glades (and Terralith's fractured savanna and siberian woods, unless dtterralith's fix pack is on) place their trees
   in other steps, so they kept them beside the dynamic ones. The canceller now names every stage. Also dynamic or gone:
   the cypress groves (a patch), the sky isles' and alpha islands' trees, the Wake Hall's grove, `trees_plains` in
   Alex's Caves' biomes, Incendium's crimson jungle trees in the crimson forest, the pillage's decor oak, the abandoned
   castle's dark oaks and the farmstead's oak. The glades' oak bushes are Dynamic Trees' oak undergrowth.
8. **Kept static, recorded with it:** Incendium's inverted forest (warped trees that hang from the ceiling; Dynamic
   Trees grows up only) and its castle's potted fungi; trees of basalt, granite, glowstone or water, which are shapes,
   not wood; fallen logs; and trees built into structure templates, which are building, not worldgen
   ([#1735](https://github.com/cybersicilian/exilecraft/issues/1735)). The list is `EXCEPTIONS` in
   `tools/pack-audit/static_trees.py`, which now reads vanilla's data, decoration steps, hidden trees, template pools and
   our Java, and covers every dimension.

## Ingredient moves, the rest (#1083, 2026-12-01)

Defaults (rule 10) for what "Ingredient moves after #404" left, each by the part's role in `material-roles.md`.
Ian's calls already landed: uranium holds the flux gate, cinnabar from crushed redstone ore roasts to mercury, luck
books map to Tinkers' Luck with silver in its recipes.

1. **Platinum keeps catalysts and electrodes only.** The CelesTech chip bank's frame is iron (a container); the
   holotablet takes a lithium cell (portable power) beside its basic circuit; the Satiscraftory lane belt Mk2 runs on
   rubber rollers (rubber's role: belts; the grand assembly table at Engineering 55 holds Act 8); bolted grist
   (`mysticalagriculture:imperium_essence`) takes popped chorus fruit in place of a platinum ingot, so the End holds
   grade 4 at Act 8 (a crafting table can't keep a catalyst, so platinum as one was not an option); the Vitae obsidian
   brick path takes a bloodstone brick, like the worn stone path (decor, no tier left to gate). The laser receiver keeps
   its platinum: #1104 put it there as electrodes, which is platinum's role.
2. **Electrum keeps Resonance only.** The eyes of air and sandstorm take a silver ingot: the eye sights its boss's lair
   (silver is the optics metal), and silver is Act 2 like the electrum it replaces, one act before their Act 3 bosses.
3. **Goety's dark alloy and pale steel merge into cursed metal** (materials 19). `merge_item.py` moved every live recipe
   that took them to `goety:cursed_ingot` (the chains, mandala, cross banner pattern, raiding chest and horn, soul
   healer, dark mold, ominous shackles); the sealer and reaping focus (apparatus) and the treasure pouch and vault
   loot follow by hand. Their own recipes are off, the four items are hidden, ledger rows `merge`. Copies of recipes
   Goety's rules already remove (its gear, anvil, scythes, ice axes) were not written.
4. **Bronze checked again:** the two bronze uses added since (Exile Core's sextant, a ship's instrument, and MineTorio's
   flamethrower turret, whose fuel pump and valves are wet parts) are in role, so `material_uses.py` shows bronze only
   in parts that face water and weather.

## Smoothing the ten acts (2026-12-01)

Ian: content was "way too packed towards the early game"; smooth it across the ten acts with soft gates. Twelve
pacing moves in `docs/progression/pacing.json` (`python3 tools/progression/pacing.py apply`) carry it out, by rule 12:
no new hard locks. A moved row gets its act and level in the ledger and, where it is crafted at an Exile station or a
cooking vessel, a soft recipe-skill key (`data/exile_core/exile/recipe_skills/pacing/<id>.json`): below the level the
craft can botch, never refuse. Structures move outward instead, through the ring holds that `pacing.py` now writes to
`exile_wilderness/rings/structures.json` (a move's `ring` field; exact ids only).

| Move | To act | How it is held |
|---|---|---|
| wayside-structures (Trek medium, MVS houses and towers, Nova remnants, taverns, firewatch towers) | 1 | settling ring |
| landmark-structures (Trek rare, MVS castle ruins and cathedral, Nova ruin town and taiga castle) | 3 | frontier ring |
| remnant-villages (Nova remnant villages) | 2 | settling ring |
| kinetic-refinements (Petrol's Parts, GN Kinetics, Create Connected, Create Things and Misc) | 1 | Engineering key |
| second-kitchen (Farm & Charm, Herbal Brews, Lili's Lucky Lures at the kitchen) | 1 | Cooking key, stove and cooking pot |
| travel-cuisines (Cultural, Rustic and Crabber's Delight) | 2 | Cooking key |
| second-cuisines (Kaleidoscope Cookery, Expanded Delight) | 2 | Cooking key |
| gunsmithing-mods (Iron's Artifice mods and modifiers) | 2 | Smithing key |
| copycats (Create Connected copycat blocks) | 2 | Construction key |
| beach-party (Beach Party, but coconut and mussel) | 2 | Construction key |
| pure-grist (Supremium tier and the pure seeds) | 9 | Farming key |
| insanium (Mystical Agradditions) | 10 | Farming key |

Rows per level, Acts 0-10: before 369, 261, 150, 147, 105, 86, 39, 43, 53, 32, 5; after 312, 247, 209, 148, 105, 86,
39, 43, 50, 33, 5. Acts 0-5 now taper. Left alone on purpose: the Let's Do furniture and Blooming Nature wood palettes
(cosmetic, and wood is Act 0's), and the dimension content already paced by its bosses and dungeons. Acts 6-10 are thin
because their content is not built yet, not because it sits early: #1092 (Act 6) and #1380 (Acts 7, 9, 10). The
Rustic Delight pepper colours are a merge candidate, #1381.

## ParCool moves train Agility (#1377; 2026-12-01)

Options were (a) pay only the moves that open above Agility 1, (b) pay every action with a cooldown, (c) a data table
keyed by action id. **Applied: (c) with a cooldown** (the issue's default). `act_xp/parcool.json` pays each action's
row when the server starts it (`compat/movement/ParCoolTraining`), at most once per action per player per 5 s. Rows
scale with the move's unlock level: 2-4 XP for Act 0 moves (breakfall, dodge, climb up, vault), 6 for wall runs,
slides and ziplines, 8 for wall and long jumps, 10 for the grapple. Toggles and holds (crawl, fast run, super sprint,
fast swim, hang on, hang down, hide in block) have no row, so sprinting or crawling never trains it. `Agility.moved`
and its flat `xpPerMove` stay for a movement mod without a table.

## First runs for the mechanical crafter and recipe-less machines (#1378; 2026-12-01)

The issue's default was to pay the crafter and drop the other `first_run` values. **Applied instead: every one pays**,
because each had a hook that costs nothing per tick once paid. The mechanical crafter pays its first run of each
recipe like the processing machines. The Oritech accelerator turned out to have recipes (particle collision), so it
pays per recipe too. The machines with no recipes pay one first run, the first time they do their job, under the
pseudo recipe `exile_core:first_run/<namespace>/<block>`: the arm's first drop-off, the blaze burner's first real fuel,
the large water wheel first turned by water, the steam engine's shaft first turning, the schematicannon's first shot,
the particle collector's first hit and the reactor's first power. A hook on a ticking path keeps a per-block-entity
flag, so after paying it is one boolean check; if the owner is offline it tries again later.

## Unledgered mods fitted (2026-12-01)

Coverage listed ten mods with ids and no ledger rows. `tools/progression/generators/_waves/fit_unplaced_1201.py`
(stdlib, `python3 -I ... <index dir>`) writes their rows through `ledger_rows.upsert`, so it can be re-run. Each call
below is the default taken (rule 10); the numbered follow-ups need issues.

1. **Fish of Thieves' plaques and fish bone are cut** (rule 1). The 60 plaques (12 woods, plain and copper, iron,
   golden and gilded frames) go to `tide:fish_display`, as Crabber's Delight's plaque did; the gilded frame also took an
   emerald (rule 8). Its fish bone block goes to `dustydecorations:fish_bones`, the pack's fish-skeleton block (a
   marine-fossil find). Follow-up: turn off its beach worldgen (biome modifier `add_fish_bone`) and the live-fish drop
   (`entities/fish_bone_drop`).
2. **Fish of Thieves' fish are kept, two roads.** The live fish swim in the world: a water bucket keeps one, colour
   variant and all, for a Better Fish Tanks tank or a pond (the collecting verb), and killing one drops it raw. Tide's
   rod catches them through the fork's `data/fishofthieves` fish data, and their baits (earthworms, grubs, leeches)
   are Tide baits. Acts follow where each lives: open water Act 0; devilfish (cave water), battlegill (monuments,
   outposts) and wrecker (shipwrecks) Act 1. The fish's colour-variant ids are item models, not items: hidden. Follow-up:
   `tools/fishing/gen_fishing_data.py` reads only `data/tide`, so the FoT fish carry no Exile Core water tag and bite at
   Fishing 1; giving them Tide's waters (salt water and caves to `fishing/sea`, Fishing 30; the stormfish to
   `night_storm`, Fishing 75) gates the rod road like Tide's own fish, and their food rows are still to write.
3. **One pineapple** (rule 1, as the mango, #1314). Fish of Thieves' pineapple, halves, crown, seeds and pineapple
   blocks are `hook` rows onto Fruits Delight's pineapple and sapling. Follow-up: the wild pineapple patches' loot
   drops Fruits Delight's fruit (or the patches go), then the rows become `merge`.
4. **Two bananas, left for the owner.** Fish of Thieves' banana (a herb plant, kept static, #812) is kept; Oritech's
   banana from jungle leaves is a second banana item. Default if asked: `oritech:banana` merges into
   `fishofthieves:banana` (a plant you grow beats a leaf drop). Not changed here: that row is the late-tech family's.
5. **Coconut palm wood is a pack wood**, placed like Blooming Nature's fan palm (Act 0 at the carpentry bench, hanging
   signs Act 1). The static palm's trunk segments, its sapling (the species plants from `exile_core:coconut_palm_seed`)
   and growth-stage blocks are hidden; its fronds and the island mango's leaves stay (the species' primitive leaves).
   Follow-up (rule 3): no `exile_core:coconut_crate` or `coconut_crafting_stump` yet (#1024, #1025 cover every pack wood).
   The pomegranate (the pack's only one), plumerias, monstera and red fern are kept; the guardian fruit and prismarized
   logs are Act 3 (beside ocean monuments).
6. **Display Delight keeps a plated dish at its dish's act.** 189 displays whose dish is in the pack and kept take that
   dish's act; 7 whose dish is cut, hidden or merged are hidden; the 13 prefixes for mods the pack lacks (Abnormals,
   Aquaculture, Alex's, Corn, Delightful, End's, Ender's, Festive, Farmer's Respite, Let's Do Meals, My Nether's,
   Nether's and Pineapple Delight) are hidden by one glob each. The plates are Act 0; the bowl and showcases have no
   recipe and are hidden.
7. **Cyberspace at Act 7** (Ian, 2026-11-29): every part at the engineering bench, Engineering 46. Fabricator, the
   formed Virtual Machine, its bounding box and the dimension's ground are hidden. Follow-ups: a recipe rule swapping
   the synthetic capsule's emerald (rule 8); its polymer is a second plastic (`#c:plates/plastic`) and its graphite
   should come from the pack's carbon (rule 7); its dimension behind Exile Core's dimension lock as the Aether's.
8. **Terramity's port**, by family: igneostone Act 2 (the Scorched Caves), moonstone Act 3 (structures until the
   Moondrill Cannon, #668 S1b), reinforced blackstone Act 4, stone tiles Act 0, fairy dust and fairystone Act 1 (kept
   fairies). The dungeon blocks are hidden: unbreakable Trial Spire walls, not a building set. Lamps, one-way stones,
   the chthonic crystal block and brimslag are kept at their structures' acts until #668 gives them recipes. The grate
   is cut to `quark:grate` (rule 1; its recipe also took plain iron, rule 7).
9. **Trading Post stays** (Ian's ruling of 2026-11-29 above: trade with the whole square at once, only inside a Market
   Hall). Its recipe has no emerald; the merchants it lists have their offers converted to coins before it shows them
   (`MarketHallPost.inHall`, 2026-12-01). The fit first cut it; that was reverted.
10. **ME Requester is kept**, Act 7 (wireless terminal Act 9). Verb: keep stocked, many items from one terminal,
    which AE2's level emitter and crafting card do only one item and one redstone line at a time.
11. **Library and compat-only ids are hidden:** Sauce Library's test items (inside Not Enough Glyphs), Teal Lib's
    mannequin (Mannequins' is the pack's), and ids that Deep Aether and Starbuncle Mania would own, named only by other
    mods' optional data (neither mod is installed).

## Content rules audit (2026-12-01)

A pass over every family against README § "Rules every family follows", in part (each piece) and in aggregate (the
curve, holes, roles). The mechanical checks (no vanilla gear, static trees, on-screen text, lang keys, ladder, problems
form, workshops, furniture) were already clean. Defaults applied, each reversible from its ledger row:

1. **One battery, one charger, one combustion engine (rule 1).** Oritech's small and large storage blocks, charger and
   basic, lava and bio generators slipped through the `oritech:*` catch-all. Cut to the modular accumulator, the tesla
   coil, Create's steam engine (lava is a fuel-table fuel) and Satiscraftory's biomass burner. CelesTech's energy bank
   and charger re-point there. `ingredient_swaps/oritech.json` keeps Oritech's own pole, unstable container and solar
   recipes whole.
2. **Numbers-only tiers merged (rule 2):** Oritech machine cores 4-7 into the Advanced core; CelesTech fluid and gas
   tanks 2-5 into tier 1 (which keeps its hook); ExtendedAE's pattern provider and interface into AE2's (as its drive
   was), with MEGA's re-pointed; the large mellarium housing into the mellarium housing; the auto-smoking upgrade cut
   (the last advanced backpack upgrade, #1369); the Sigil of Magnetism cut to the backpack magnet.
3. **Cut tools as ingredients take their Tinkers replacement** (`ingredient_swaps/holes.json`): shears and the iron hoe
   the kama, the shield the traveller's shield, the leather chestplate the traveller's chestplate, the iron knife the
   dagger, the arcane ingot `#c:ingots/electrum`, Fish of Thieves' fish bone Dusty Decorations' fish bones.
4. **Rule 8 leaks closed:** the treasure goblin and the galleon safe drop silver coins, IE's bulwark and fusilier copper
   coins, not emeralds; XP bottles left the galleon safe and the critters' digging table; 20 crushing recipes (emerald
   ore, Deeper Darker's ores, Create Propulsion's platinum) no longer make experience nuggets; the Trading Post converts
   every hall merchant's offers to coins before listing them, not only on a click.
5. **Rule 4/5:** Goety's apparatus no longer grows budding amethyst (geodes only); Modular Golems' and Twilight
   Delight's books no longer craft Patchouli guides; the Aether's Book of Lore entry loot is empty whatever its config
   key reads.
6. **Rule 7:** our recipes name `#c:` tags for platinum, duratium, adamant, prometheum, brass, gold and copper plates,
   source gem and scorchsteel; the alchemy roster's saltpeter reads `#c:dusts/saltpeter`, so unified saltpeter brews.
7. **Pacing:** train signs and tickets to Act 5 with the trains, rose quartz sheet and tiles to Act 4 with rose quartz,
   the blaze balloon and brass sticky launcher to Act 4 (pacing.json).
8. **The Trading Post stays** (Ian, 2026-11-29). The unledgered-mods fit first cut it; reverted.

Left as issues, with defaults written in each: one kitchen (#1384), late-tech tiers and third machines (#1385),
material-role collisions and metal gates (#1386), pack-material and element-name leftovers (#1387), blocked recipes
(#1388), the curve (#1389), problems short of roads (#1390), emeralds in treasure pools and chicken boxes (#1391).

## Spice mix, an Act 2 kitchen intermediate (#1373; 2026-12-01)

1. **A new Exile Core item, not Barbeque's Delight's powders.** Its cumin, pepper and chili powders only change a
   skewer's mob effect, which Core strips, and stay hidden. `exile_core:spice_mix` is one item. Its verb is
   **season**: the spiced dishes take it. The art is a heap of ground spice with pepper and seed flecks
   (`core_items_art.py`, new `spice` ramp in `palette.json`).
2. **One input, either route.** Handwork and the millstone each take one ingredient, so the recipe reads
   `#exile_core:spices` (chili pepper, cinnamon, ginger): 5 pestle strokes on the Prep Table make one, and Create's
   millstone makes one plus a 25% second. The design doc's "peppers, seeds, herbs" mix is one tag, not a three-slot
   recipe. The Ember pepper (design doc, Nether) does not exist yet. When it does, it joins the tag.
3. **The curries move to Act 5, the spice kitchen (design doc: spiced dishes are Act 5). Sausages and smoked meats
   stay as they are.** The spicy curry's blaze powder or ginger, and the cinnamon mint curry's corn, become spice mix;
   the tiger curry adds it. Cooking 30, like the other Act 5 kitchen rows. The sausages (bratwurst at Act 1, Cultural
   Delights' at Act 2) and the smoked ham (Act 0) feed the early kitchen. Making them wait for an Act 5 item would leave
   a hole, so they stay unspiced. The gate is soft (rule 12): the pestle works at any act, and the ledger's act and
   level are where the dish belongs.

## Every bird nests (#599; 2026-12-01)

Incubation's nests extended from chickens to every bird in the Systema (class Aves, 32 entities today) by
`compat/incubation/BirdNests`, from the plan `tools/bestiary/gen_bird_eggs.py` writes (`exile/nests/birds.json`).

1. **No Animal mixin.** The issue's sketch made every `Animal` a Blueprint `EggLayer`; that makes every animal an egg
   layer to any code that asks. Instead a bird gets Exile Core's own `NestGoal`, which does what Incubation's
   `LayEggInNestGoal` does through Incubation's public nest API. Chickens and Autumnity's turkey (already `EggLayer`s)
   keep Incubation's goal. Other animals get nothing.
2. **Which egg.** The bird's mod's own egg where it ships one (10: chicken, Autumnity turkey, Alex's emu, both ducks,
   Ender Zoology owl, Friends&Foes penguin, Naturalist ostrich, Spawn booby, Species birt); otherwise a kin's of the same
   binomial (Naturalist's turkey lays Autumnity's turkey egg); otherwise an Exile Core egg drawn for the species
   (Ian's card, 2026-11-29): 21 eggs, real shell colours and markings, invented birds by their lore (soul vulture
   soul-cyan, sunbird gold). Naturalist's bird is the cardinal, Twilight's tiny bird the sparrow, Alex's seagull the gull.
3. **Exile Core eggs are eggs.** Plain items in `#c:eggs`, so every egg recipe takes them; no throwing, no new food.
4. **Nests hatch when the bird is fed.** A bird in love that reaches a nest of its own eggs hatches one into a chick of
   its species and spends the feeding. Birds that take no food (the parrot) lay but don't hatch.
5. **Nests are block states,** as Incubation's are: `exile_core:{hay,twig}_<egg>_nest` have no item, drop the empty
   nest, and sit in `#incubation:hay_nests`/`twig_nests` (so hoes mine them). One ledger row covers them.

**Ian's answers (2026-12-01), replacing call 3.** *Spice mix earlier:* the spice mix and the three curries are Act 2,
Cooking 15 (spice mix Cooking 10 at the Prep Table), so no curry leaves its act. The chili, cinnamon and ginger it grinds
are Act 0 wild crops. The Prep Table's pestle stays the hand road and Create's millstone the later automation road.
*Spiced at the smokehouse:* the unspiced early sausages and smoked meats stay as they are; once the Act 5 smokehouse
exists, it adds spiced sausage and smoked-meat variants that take spice mix. The smokehouse doesn't exist yet: #1402.

## Finer advancements, Acts 2-10 and the trades (#1405; 2026-12-01)

Ian: "plan out the advancements to be more granular as well". Plan: [acts/granular-plan.md](acts/granular-plan.md).
His card answers: Acts 4-10 turn on 15+ required nodes each; trade tabs become full ladders (~130 nodes); nodes that
bundle two verbs are split; nine new trade tabs (Husbandry, Foraging, Hunting, Smithing, Gunsmithing, Gemcutting,
Mining, Engineering, Construction). Calls made with defaults:

1. **Acts 2 and 3 go to 15 too**, so the required count doesn't step down after Act 1.
2. ~~Misplaced nodes move to the ladder's act.~~ Withdrawn the same day (#1406): a ladder cell at act N is what the
   act-N boss opens, so its nodes belong in the next tab, and every candidate (Nether, Twilight, Aether, ME network,
   outer End) already sat there. A node goes in the tab where it is first doable.
3. **Apiary stays its own tab; Husbandry is livestock and genetics. Critters keeps kept critters; Foraging is wild
   plants.** One verb, one node, one tab.
4. **A skill level is never a node alone**: a trade capstone may pair a doing criterion with the act's skill band.

## Settings in the back of the Ledger (#1417; 2026-12-01)

Ian: "full skeumorphize the settings page in game as well - maybe make it an extension of the Journal?" Calls made with
defaults:

1. **The back of the book, not more bookmarks.** One Settings bookmark turns the Ledger over. The back has its own
   bookmarks (Sound, Sight, Keys, Chat, Comfort) and one back to the Ledger, so the front's fore-edge stays short.
2. **The game's own options, drawn in ink.** Each page writes the game's `OptionInstance`s through their vanilla
   buttons, which stay unseen. Nothing is re-implemented, so mods that change an option's behaviour still work.
3. **Cross-references for what a page can't hold:** Sodium's full video settings, shaders, language, skins, mods and
   the vanilla options screen (difficulty, online, resource packs, telemetry, credits). Each comes back to the book.
4. **The pause menu's Options opens the book and keeps the game paused.** The title screen keeps vanilla's options,
   because there is no world and no Ledger there yet.

## Stealth: who notices whom (#1429; 2026-12-01)

Exile Core installs the real `Sight` (`stealth/WorldSight`, maths in exile-rules `stealth/Notice`). Calls made with defaults:

1. **Armour noise is worn armour value**, not a Tinkers material weight: Neo Tinkers has no weight stat, and armour value
   already stands in for heft where Agility charges stamina for armour. Heavy plate clanks; a sprint in full plate is heard
   behind you, a crouch in it is not.
2. **Notice is the stronger of sight and hearing.** Sight needs light (block light, or the sky's by time of day, weather
   and the moon's phase), the target inside a 60-degree clear view (a dim periphery to about 100 degrees, nothing behind),
   and an open line (three lines to feet, middle and eyes; stone stops one, leaves and plants thin it, glass doesn't).
   Darkness never hides someone within 1.5 blocks in front. Standing still makes no sound.
3. **Watchers are hostiles, villagers and anything that talks** (Commons townsfolk). Animals don't tell on you.
4. **The Rogue's Stealth meter moved to Throwing** with the Rogue branch (`throwing.stealth`): 10 s unseen fills it, being
   seen drains it in 4 s, a hit empties it and holds it empty 5 s. The perk also muffles a crouch's footsteps further.
5. **Feedback is felt, not read:** the meter is shadow closing in round the edge of the view; the moment a watcher plainly
   sees a hider (crouched, or with the perk), only they hear their own heart jump. No gauge, no text.
6. **Stealth Strike and Vanish** have their API (`Stealth.full/spend/vanish`; a Vanish makes Sight report the player unseen
   for 3 s) but no throw code yet: #1446.

## Loot with no purpose goes; log straps for rails on logs (#1451; 2026-12-01)

Ian, 1 Dec: "loot that doesn't have a purpose or progression should go away", and where structures use a rail as a
strap on logs, a strap block takes its place so rails turn up only where the player wants them.

- **Loot with no purpose.** The purpose audit (`tools/progression/check_purpose.py`) already decides which live items
  have no job (no recipe takes them, no use tag, no system reads them, no `verb:` ledger note). It now writes that list
  to `tools/progression/purpose_flags.json`, and loot stops rolling those items: `scrub_purposeless_loot.py` (a
  regen.sh post-pass beside `scrub_gear_loot.py`) removes their entries from every effective chest, archaeology, mob and
  gameplay table, and `gen_loot`'s shared rules (so `structure_loot.py` and the boss generators) drop them on rebuild.
  The entry is removed, not emptied, so the pool's other entries take its share; an emptied pool goes. Kept on
  purpose: an item whose ledger row is an explicit `keep` (someone settled it: give the row a `verb:` note), block
  tables (a block breaking is not loot) and mob-equipment tables. A flagged item that should drop gets its use or a
  `verb:` note, and the next audit run puts it back.
- **Found-loot filler goes too.** The audit flagged nothing still in loot (its five loot-only items are explicit
  keeps), so the junk players actually meet is filler: things the world hands out anywhere. `tools/progression/loot_filler.json`
  lists them with a reason each (cobblestone, cobbled deepslate, stone, dirt, sand, red sand, gravel, netherrack, snow
  block, snowball, ice, dead bush, poppy, dandelion, vine, cobweb, stick, rotten flesh, poisonous potato), and they
  leave container tables only (chests, barrels, archaeology, pots, supply crates): 280 tables, four of them our own
  mods' (fixed at the source). Mob drops keep them. Books from stripped enchanted books, name tags, saddles, music discs
  and seeds stay: each has a use a player wants from a chest. Add an id to the list to cut more ([#1451](https://github.com/cybersicilian/exilecraft/issues/1451)).
- **Log Strap** (`exile_wilderness:log_strap`, Act 0, two cordage by hand, three straps). Two cords lashed flat over a
  sturdy top, along a horizontal axis. Every structure piece, from any mod, that lays a flat straight rail on a log
  (`#minecraft:logs`) gets a strap there instead (`LogStraps`, applied after the piece's processors by
  `StructureMotifsMixin`; since #1864 one of the structure motifs). A scan of the pack's structure NBT found 87 templates holding both rails and logs: Trek (43, its pillager-outpost log piles among
  them), Moog's Voyager Structures, Create: LTAB, Goety, Abridged, Alex's Caves, Explorify, Additional Structures,
  Integrated Aether, TLC, Incendium. Rails on anything else (planks, stone, gravel: real track) stay rails. Rails in
  loot tables are left alone: they are mining loot with a use.

## Monster Expansion: the hunt family (#1469-#1474; 2026-12-01)

Ian asked to add Monster Expansion "and add its systems seamlessly in". It is Forge 1.20.1 only, All Rights Reserved
and closed source. Notes: `families/hunt.md`; port: `mods/monster-expansion/FORK.md`.

1. **A private port (Ian's call).** The options were to build our own hitzone system, to ask the author, a private
   decompile port, or listing it only. Ian chose the port. It is for this pack only and is never published, like the
   other ARR forks (gotchas). Mod id and registry ids stay upstream's.
2. **Acts by monster (default).** Skrythe 2, Ignathos 3, Rakoth 4, Leivekilth 5, Rhyza 8 (the End). Each anchor is
   held to its ring, and each band follows the act table. They are side hunts beside the boss ladder: none drops an
   act-opening core.
3. **One dodge (Ian, 2026-12-01: "I also want a single dodge").** Monster Expansion's roll is the pack's one dodge,
   on one key. Adrenaline keeps its meter but loses its own dash: a full meter makes the next roll a longer,
   invulnerable burst. Rolling trains Dodging (#1474).
4. **Gear becomes prefabs; the Foundry goes with them.** Every monster weapon and armor set has a verb, so none is cut.
   They stay live (hook) until #1470. Vanilla-tier maces and spears are cut now.
5. **Damage types for Tinkers** (`weapon_data/exilecraft_tinkers.json`). The mattock and kama count as SLASHING,
   since their heads are axe and blade; picks and the war pick count as PIERCING.
6. **Pet gear is not rule 6.** Kobeko armor, including the iron, gold, diamond and netherite sets, stays as pet
   gear, gated by its metal's act.
7. **Kill money by worth, rising with danger** (#1500: no coin belongs to an act), only for player kills, as the bosses
   pay: `exile_commons:coins` worth 300-600 copper (Skrythe), 400-800 (Ignathos), 600-1,000 (Rakoth), 1,500-3,000
   (Leivekilth) and 5,000-10,000 (Rhyza). Starting numbers (don't block on balance).
8. **Each monster spawns once per anchor; bounties are the only repeat (Ian, 2026-12-01: "Bounties only").** An anchor spawns its monster when its chunk generates, and the
   monster is persistent. Nothing respawns it. There is at most one anchor per 60x60-chunk cell, where the biome and
   ring fit, so there are several of each species across the world. Anchors never respawn. Repeat hunts come only from bounties:
   upstream's slay quests already spawn a fresh target, and #1472 turns them into bounties.
## Via Romana is the road system; towns lay no rails (#1462; 2026-12-01)

Ian: "ditch the rail track paths, and use [Via Romana] as the general road system, and for the emergent road system
as well that traders follow." Calls made with defaults:

1. **Rails out, trains stay.** The town link kind `RAIL` (towns laying minecart track at Act 3) is cut. Create trains
   between cities with stations (`TRAIN`, Act 5) stay: they are a different system, and players build their own
   railways with Create. Old saves read a rail link as a road. Rails no longer count as road blocks for Via Romana.
2. **One road system for players and towns.** Players chart roads they built with Via Romana's charting map and
   fast-travel only between signposts a charted road joins. A town's finished road is charted onto the same network
   with a signpost at each town, so town roads are fast-travel roads too. A road a player charts between two towns
   becomes those towns' road at once: building the road for them is one way to link two towns (many roads).
   *Superseded 2026-12-05 (Ian): no fast travel by sign; a town road's signpost is a coach stop instead
   (design-calls-towns.md, call 3).*
3. **Roads are laid where you can see them.** Builders pave the link's route three blocks wide with Macaw's
   cobblestone paving (stone, which they already pay for), only over soil, sand and gravel, in loaded chunks; gaps
   fill when their chunks load. Routes are straight lines between town centres for now (#1463).
4. **Traders walk the road.** Peddlers, merchants and refugees follow the link's route, out of sight and as walkers,
   instead of the straight line.
5. **Charting map at the survey desk, Exploration 5, Act 1**, with the vanilla map it is made from. The warp block
   stays creative-only; Traveller's Fatigue is the cost of a fast travel.
   *Superseded 2026-12-05: with the sign warp off, Traveller's Fatigue goes unused; a coach costs a fare.*

## Starfire's second road: the firework star (#1415; 2026-12-01)

The resonant map's starfire node (x -16.33, y -10.94, z 5.0, in Pyrrhium's far region) could only be brewed with the
fire charge (Pyrrhium reagent), against #1219's rule that two different reagents can make the same brew. Ian's call:
"Add second reagent": starfire stays where it is and gets a second reagent road.

1. **The reagent is the firework star** (`minecraft:firework_star`, kept, Act 1, gunpowder and a dye at the Alchemy
   bench, Alchemy 5). A star shell is fire that climbs into the sky, so it fits starfire's name and fire quarter; its
   name implies no element, so the chemistry rule doesn't apply. Magnesium (the white star of real pyrotechnics) was
   passed over because the chemistry makes no magnesium item (every `chemlib:magnesium*` row is hidden); the fallen
   star was passed over because it is already the mana flask's plan ingredient, and a vertical leg would move it.
2. **Its verb: it carries the brew out toward the fire and up, a little at a time.** One leg of 4.9 units at bearing
   236 (toward starfire), then a 1.25 rise. Four stars, fully ground, land on starfire; kindle and ashen take the same
   road with an herb or two to finish. No other reagent both crosses the plan and rises in small, stackable steps: the
   element reagents make the trip in one Act 7 item, the element salts drift a unit or two.
3. **Kept out of the depth palette.** It is not offered to `gen_alchemy.py`'s auto-assigned depths (its heading would
   drag a brew sideways), so no node moved; `REAGENT_ACT` lists it at Act 1 for the route check only.

## Logic cards, not Hex Casting (#1477; 2026-12-01)

Ian asked how Hex Casting would fit the spell system. Its one verb nothing in the pack has is spells that decide:
branch, repeat, sense the world. Everything else repeats an owner: Ars' spell book composes, its glyphs already cover
Hex's blink, impulse, break, place, water and lightning, Resonance is the one mana (Hex runs on amethyst "media"), and
Flay Mind is villager-mind grinding. It is also only an alpha (`0.12.0-devel-pre`) on 1.21.1. Offered three roads
(logic cards in our decks, a trimmed late-game Hex, pass); Ian: "Logic cards in decks".

1. **Hex Casting is not adopted.** Don't propose it again for composition; a later addon or port is a new call.
2. **Three logic cards**: Branch (Act 6), Seek (Act 6), Repeat (Act 7), each with one yes-or-no test written at the
   Arcana bench. Spec in `spellcraft.md` § 2a. No variables or numbers: that depth stays CC: Tweaked's.
3. **Defaults taken:** tests are a short fixed list (Foe, Ally, Player, Undead, Arthropod, Wounded, Stained, Block
   tag), invertible; only cards that play are paid for; Repeat caps at 5 and pays each time; each logic card is +1
   circle. A deck you wrote that branches or repeats trains Programming as well as Channeling (skills may be
   asymmetric). A sentry with logic cards is the "spell circle"; no new block.
## Lockpicking (#1431; 2026-12-01)

Ian asked for lockpicking in its own session (realms § R10, epic #1418). Calls made with defaults:

1. **Locks are chunk records, not block variants.** A lock on any door, trapdoor, fence gate or container is a record
   on its chunk (`exile_core:locks` attachment), keyed by the door's lower half, so every wood and every modded
   container takes one alike (consistency is mandatory). No lock is drawn on the block yet.
2. **Three locks, one verb each, from metals whose role fits** (material-roles.md): iron, a warded lock (three pins,
   never oversets); brass, a tumbler lock, its precision mechanism (five tight pins that can overset); steel, a
   tempered lock with spool pins that give a false set and wear picks twice as fast. Recipes by `#c:` tag: a shackle of
   the metal's nuggets over its ingot. The lockpick is two iron nuggets on a wooden rod and lasts 24 pin drops.
3. **The pick is a pin-tumbler cross-section, played on the server.** One pin binds at a time; a lift that doesn't bind
   springs back, the binding pin rises a notch and clicks home; running out of tension (the wrench bends) or an
   overset drops every pin and wears the pick. The same lock always has the same pins (its seed), so practice pays.
   No progress bar: the wrench's bend and the sounds are the readout.
4. **A player's lock is never picked.** Only the owner and their scoreboard team get in, and only they can break it
   (they get the lock back). Townsfolk locks (no player owner) shut from dusk (13000) to dawn (23000) and can be picked;
   breaking a shut one reports `BREAK_IN`.
5. **Lockpicking is a niche skill** (none of the 76 fit: Trapfinding is traps, Pickpocketing is pockets). Bonuses:
   Steady Hand (+60% tension at 99) and Light Touch (-80% oversets). Unlocks: Bent Wire 20 (a broken pick leaves a
   nugget), Spool Sense 45 (a false set grinds), Careful Hands 70 (half wear), Locksmith 99 (a picked lock stays open
   until dawn). Nodes: Quiet Pick, Deft Wrench, Second Wind, Feather Touch, Slip Through. XP per opened lock, more for
   brass and steel (`exile/act_xp/lockpicking.json`).
6. **Crimes.** An opened owned lock reports `LOCKPICK` with `Sight` witnesses within 24 blocks; stepping through a picked
   door (to its far side, or where the law says the owner's room is) reports `TRESPASS` once.
7. **Breaking buildings is a crime** (Ian, 2026-12-01: "Breaking a building with a locked door you don't have access
   to is a crime (breaking a building in general is a crime in a town, etc.)"). Breaking a wall, floor, roof or
   furnishing of a building whose locked door keeps you out reports `BREAK_IN` against the lock's owner (the house
   `HouseScan` finds behind the door, scanned once while whole); breaking any other block the law says someone else
   owns (`CrimeAccess.ownerOf`, so a town's buildings once the law answers for them) reports `VANDALISM`. One report
   per breaker, victim and kind per minute (break-in) or ten seconds (vandalism), so a wall is one crime. A player's
   own locked door still can't be broken by a stranger, but their walls can: that is the break-in, and the law decides.
8. **Room ownership waits on the law.** Commons keeps no room-to-owner map, so town doors lock through
   `CrimeAccess.ownerOf` (the law's answer) or `Locks.fitTownLock` (the law fits them); noted on #1427.
## Pickpocketing (#1430; 2026-12-01)

Calls made with defaults while building the mechanic (Core `pickpocket/`, `PickpocketRules`):

1. **Bystanders roll too.** Everyone `Sight.witnesses` lists rolls the same catch odds as the mark; a catch by a
   bystander alone lets the lift through but is reported. Players never count as witnesses (co-op).
2. **Every noticed lift is reported**, hostiles' included; the law (#1427) decides which victims count. A plant takes
   nothing, so it is never reported, only grudged when the mark catches it.
3. **Grudges come from the mark only**, scaled by `grudge_caught`; Innocent Face waives the grudge and the report once
   a day.
4. **Pockets are finite**: four, filled from `<ns>:pickpocket/<entity>` loot tables and topped up a day after the last
   fill. Townsfolk carry a few copper coins among their things (coins enter from loot, rule 7); a boss's single
   Master Thief pocket is one roll of its own drops and never refills.
5. **Bump** lifts from any side at half the time; **Shadow** is ten seconds following a townsperson at 4-16 blocks,
   then a minute unseen by them; **Reverse Pickpocket** plants `#exile_core:pickpocket/bombs` (TNT) lit, riding the foe.
## Town trade with empty treasuries: the tab (#1422; 2026-12-01)

Every town starts with no coins (`SettlementData.found`), and coins only reach a town from players. Priced trade on
links (`economy.trade.TownTrade`) would then leave towns no player has spent in unable to feed each other, which the
old free surplus transfer (`Transport.trade`, removed) used to do. Coins can't be made (rule 8), so a founding purse
would need a coin source that doesn't exist yet.

1. **Food and staples go on the tab.** When the buyer can't pay a unit's price in coin and the good is food or a
   staple (`TownTrade.onCredit`), it still moves at the same price; the debt is written on the link
   (`Transport.Link.owed`, saved with the links) instead of coins moving. Other goods are for coin only.
2. **The debtor pays first.** Before each day's trade, the town that owes pays what its treasury can toward the tab,
   coin from its treasury to the creditor's. No coins are made, and a seller only ever spares stock above its own
   target, so the tab never starves the town that extends it.
3. **No ceiling yet.** A town that stays short runs up its tab for as long as it lacks coins. The realms layer
   (docs/realms.md R2 law, claims) may later read a large tab as a grievance or a claim; that is its call, not trade's.
4. **Emeralds are never a good.** The gems commodity lists gem subtags one by one (diamond, amethyst, lapis, quartz,
   ruby, sapphire) and leaves out `c:gems/emerald`; emerald ore is no source of the gems staple; and
   `EconomyData.commodityFor` refuses emeralds whatever tag a pack adds them to.
5. **Regional staples are rules only for now.** `RegionalStaples` (cheap staples from land, goods a town can't make)
   is not yet called in game; wiring it in (land sampling, daily gather, `canMake` on production) is #1459.

## No infinite railway; town roads meander (#1463; 2026-12-01)

Ian: "Let's get rid of the infinite railway too, and let's also have roads meander around the terrain." Calls made
with defaults:

1. **Create: Transcontinental is cut** (reverses "Ship and rail mods (30 Nov 2026)" call 1). World generation no
   longer lays Create track between nodes across the world. Roads are the world's travel network (Via Romana, #1462);
   players lay their own railways with Create at Act 5. Its ledger row is a cut, its loot table and loot base are
   gone, and it moves to the matrix's excluded list. Worlds generated with it keep the track already placed.
2. **Town roads are planned on the terrain** (`town/RoutePlanner`): A* over 8-block cells, where a climb costs the
   square of its rise (roads take valleys and go round hills) and a water cell costs about 50 blocks of road (roads
   skirt lakes and cross rivers where they are narrow). The planner reads the terrain generator's base heights off the
   server thread, so planning loads no chunks; player builds aren't seen, and paving skips what it can't pave.
3. **They meander on flat land too**: the planned line swings sideways in long bends (about 160 blocks per bend, at
   most 18 blocks or 5% of the road's length), fading to nothing at each town. A bend shrinks where it would reach
   water or climb more than 3 blocks off the planned line.
4. **Plank bridges where a road must cross water**: spruce planks at the water's surface, three wide. Via Romana
   counts planks as road, so the road stays charted across. Macaw's Bridges stays a player's choice.

## Coins are one money, not an act's tier (#1500; 2026-12-01)

Ian, 1 Dec: "coins should not be directly tied to the act." Copper, silver, gold and the diamond chip were each "the
act's coin" (copper 0-1, silver 2-4, gold 5-7, diamond chips 8+): a Coin column in the act table, loot that paid the
act's coin, combination fees in the act's coin, ledger rows that put silver at Act 2 and gold at 5. The purse already
held one amount and converted the coins on its own, so the tie said which coin, not how much. Applied (README rule
"Coins are one money, not an act's tier"):

1. **Loot pays a worth.** `exile_commons:coins` (Exile Commons' `CoinLoot`) is a loot entry with a `value` in copper
   that pays the fewest coins, the way mob drops already split their copper. `tools/progression/coin_worth.py` turned
   all 9,063 coin item entries in 1,096 tables into it at the same amount (a boss's "40-60 silver" is now
   4,000-6,000 copper, so a few copper come with the silver). `fixup_datapack.py` and `structure_loot.py` run it and
   `regen.sh --check` checks it, so no generator brings an act coin back. Coin piles' own block tables stay item drops.
2. **Amounts may still grow with danger.** A deeper ring's chest and a later boss pay more.
3. **An emerald in loot is 100 copper everywhere** (Ian, same day: "100 copper everywhere"), what a merchant pays for
   one (`exile/merchant_coins/vanilla.json`; a block is 900). It had paid its act's coin (one copper at Act 0, one gold
   at Act 5) or a family's own rate (ten copper, a gold coin). About 1,100 coin entries in about 290 tables that
   started as an emerald were repriced (found by lining each table up with the mod's original in the content index,
   and structure tables checked against a `structure_loot.py` rebuild, which merges ring groups that now pay the same,
   and its saved bases repriced too); 9 raw emeralds
   still left in loot (Terralith's barracks and fortified treasure, Furniture's trash bag, the Foundry vault, Terramity's
   catacombs) and six tables with no override (Terralith's igloo and mage extras, Beach Party's seashells, Lili's
   Lucky Lures' net, Wildernature's squirrel gifts, Deeper Darker's ancient vase) now pay coins. `coin_worth.py`
   turns any emerald in a loot table into coins at this rate (not a block's own drops: an ore drops its emerald), and
   the shared loot rules (`gen_loot.py`, `vanilla_loot.py`) use it. Apothic Enchanting's Boon of the Earth drops stay
   as mined emeralds.
4. **One combining fee.** Every accessory combination costs a silver coin plus its tier part (brass, electrum, bronze,
   Scorchsteel, echo shard, platinum); the part carries the act. Before: a copper coin at Act 1 up to a diamond chip
   at Act 8.
5. **No coin opens at an act.** The four coins and their piles are Act 0 in the ledger, the act tables (README,
   encyclopedia, progression map) lose their Coin column, `Coins.topCoinForAct` is gone (nothing called it), and the
   shop's pacing reason no longer leans on "silver coinage". Dated calls above that name an act's coin are history.

## The Arcana bench is the study's table (#1185, #1499; 2026-12-01)

Ian, offered three shapes for the Arcana bench (the station 91 ledger rows name, with no block behind it): "Study
table". Calls made with defaults:

1. **A 3x3 grid station that is the study's hub.** Its recipes are real crafting grids (Botania's spreader and pool,
   Apothic's tomes, Ars' books and charms, Neo Vitae's, Iron's rings and tables), so the bench is a grid station
   (`StationKind.ARCANA_BENCH`, not general: it never takes oversized recipes) rather than a workshop table with batch
   appliances. It owns them by recipe id in `exile/stations/arcana_bench.json`, which
   `tools/progression/station_recipes.py exile:arcana_bench` fills from the ledger's `station` column: 71 grid recipes
   for 63 rows. The other 28 rows are made by altars, rituals, the apparatus or a casting basin and keep those.
2. **Act 1, on the stump:** a book, a candle, three planks and two logs. Iron's inscription table and scroll forge
   (Act 1) are its earliest recipes. It trains Arcana per ingredient (1.0, as the engineering bench).
3. **The study is a room, the carpenter's shop's way.** Candles, the lectern, bookshelves, the writing desks (Iron's
   inscription table and scroll forge, Ars' scribe's table) and shared chests join by the tags `workshop/arcana/*`;
   the room's help is that the bench's rack reads every shelf in it. The rule is now general (`crafting/StationRooms`,
   a workshop file's `grid_hub`): the carpenter's shop uses it too. Nothing in the room is required.
4. **Later phases:** the bench's worktop writes logic-card tests and edits decks (#1499), then unravelling (#1028);
   the study's candlelight and moon conditions (#1185) wait on recipes that want them.

## No spawn guides; the Wake Hall's library keeps them (2026-12-01)

Ian, 1 Dec: "Get rid of ALL guidebooks I spawn with please. In the cryochamber; there should be an antechamber called
the "library" that has book piles with all the books (at least 4 copies of each)", then "let's make sure all books are
placeable_books". Calls made with defaults:

1. **Nothing is handed out on spawn.** Exile Core's Survivalist's Guide starter kit is gone (the kit mechanism stays,
   with no kits) and Alex's Mobs' Animal Dictionary is off (`pack/config/amc.json`, `giveBookOnStartup: false`).
2. **The library is the Wake Hall's antechamber**, in front of the south door: the crypt's skull portal is its inner
   door, and the backs of the two south pods stand in its north end. Bookcases on three walls, two shelves, 44 pile
   spots; each shelved book is one upright Supplementaries pile of four copies, so "at least four" is exactly four.
   (Its shelves and furniture: § The library reads as a library, below.)
   Order: the Survivalist's Guide, the Bug Collector's Bible, then the mods' guides (Tinkers' five and encyclopedia,
   Alex's, Wilder Nature, the fish guides, Lexica Botania, Ars' notebook, Neo Vitae, IE, AE2, MineTorio, Alex's Caves,
   Aether, ParCool, then ten Patchouli books). The list is data (`exile/library/*.json`), written by
   `tools/guides/gen_library.py`; the spare shelf space is the players'. New worlds only: an old hall isn't rebuilt,
   since the library would carve through whatever stands in front of its door.
3. **Every book is placeable** (59 Supplementaries book types: guides, records, tomes, grimoires, Iron's spell books),
   each with a fixed cover colour and no enchanting power. The pack's own and the mods' books set down only on a
   sneak-use, so a plain use still opens them (`compat/books/SneakPlacedBooks`, the way Supplementaries treats vanilla's
   written books). **Ars Nouveau's spell books are left out**: they cast on every use, sneaking too, so a sneak-cast at
   the floor would drop the book instead.
4. Rule 4's "guide books are hidden" still holds for recipes, loot and EMI; the library is where they turn up.

## Money is four gem beads (#1523; 2026-12-01)

Ian: "Let's have four currency tiers, each represented by gems rather than metal coins (thinking like Stormlight
archive)." Calls made with defaults:

1. **The four gems and their worths.** Garnet (1), topaz (100 garnets), sapphire (100 topaz), diamond (100
   sapphires): `exile_commons:garnet_bead`, `topaz_bead`, `sapphire_bead`, `diamond_bead`. They take the copper,
   silver and gold coins' and the diamond chip's places at the same worths, so no price, wage, fee or loot amount
   changes. Diamond stays on top (Ian picked the diamond chip, 2026-11-29); the rest climb from a common gem to a
   precious one, and each reads by colour (wine red, amber, blue, the pack's calm diamond). Emerald stays out (rule 8).
   The Stormlight Archive's own words (spheres, chips, marks, broams) and its gem order are not used.
2. **A gem sealed in a glass bead**, not a bare stone: the money is its own item, so a garnet mined or cut for a
   socket (the gem roster, #683-#685) is never money, as copper ore was never a coin (rule: coins can't be made). Art
   in `tools/textures/coins.py`: a cut gem in a pale glass shell with a glint; piles are heaped beads. New palette
   ramps `garnet`, `topaz`, `sapphire` (`tools/textures/palette.json`), from the gem roster's colours.
3. **Bead piles glow** (the Stormlight nod): light 2 for one bead up to 6 for a full pile of eight
   (`CoinPileBlock.light`), below a torch. Piles and placing sound like small amethyst, not chain. Other way, if Ian
   wants it plainer: no light.
4. **Old saves keep their money.** Registry aliases turn `copper_coin`, `silver_coin`, `gold_coin`, `diamond_chip`
   and `platinum_coin` (and their piles) into the beads of the same worth.
5. **The code keeps the old words.** Money is still "coins" in code and data (`Coins`, `CoinItem`, `CoinPileBlock`,
   the `exile_commons:coins` loot entry, `#exile_core:coins/<garnet|topaz|sapphire|diamond>`), and amounts are still
   counted in the smallest piece under the name `copper` (fields, data, the loot entry's value), so no data schema
   or other branch breaks. Player text says beads: the Bead Cannon and Bead Turret, the purse's short text "1s 20t 5g"
   (sapphire, topaz, garnet; "d" diamond), Numismatics' denominations read Garnet, Ten Garnets, Topaz, Ten Topaz,
   Sapphire, Ten Sapphires.
6. Dated calls above that price things in copper, silver or gold coins or diamond chips mean the bead of the same
   worth: copper is garnet, silver topaz, gold sapphire, the diamond chip the diamond bead.

## Place names show up, and the land's small places are named (#1038; 2026-12-01)

Ian: "Geographical locations should also have names; not just buildings, etc., and they aren't showing up either."
The regions, seas, rivers, lakes and peaks were already named and recorded (#485), but nothing a player sees showed
them unless they carried a vanilla compass. Calls:

1. **Replaced 2026-12-02: the bar needs a compass** (see *Instruments: F3, the compass bar and the map by technology*). **The compass bar always shows, no compass needed; the place name shows briefly on arriving.** The bar and its location tag showed only
   while you carried something tagged `exile_wilderness:shows_compass_bar`, which took only `#minecraft:compasses`, so
   the pack's own Act 1 compass (`exile_core:brass_compass`) showed nothing. **Ian, 2026-12-01, asked whether a new
   place's name should show briefly on arrival without a compass: first "Keep compass-only", then "it should show
   briefly, and we should have that compass top bar"; asked whether the bar should show all the time, even without a
   compass: "Yes, always show it"; on a compass keeping the name up: "nah, we don't need the compass at all".** So
   the bar (which way you face, pips for places you've found, the Foundry) is always up, and the location tag under
   it shows for about four seconds on arriving somewhere, then fades, each name at most once a minute. Carrying a
   compass changes nothing on the HUD; the gating item tag (`exile_wilderness:shows_compass_bar`) is deleted. Words
   on the HUD stay only on the compass bar (2026-11-29); no title card (#247).
2. **The Ledger's Places lists the land beside the buildings.** It read only the landmark record (landmarks, villages);
   it now reads `exile_wilderness:places` too, one log newest first, each place's kind ("Fells", "River", "Tor") and,
   in its tooltip, the region it lies in. A new region or river notes the Ledger like a new landmark. Kept one log
   rather than a second page: fewer clicks, and the log is when you found things.
3. **Landforms are named places** (#1038). Every microbiome but the deadfalls (a fallen log is not a place) records its
   site on its chunk as it generates and is found by walking onto it, like a peak: the bell, the record, the tag, the
   Ledger, the map. Names in the region's voice, a third on the region's stem ("Hazelwynd Tor") so the land reads as
   one place, else their own ("Bramley Tarn"). Settler forms for all eleven kinds; Starwatch and Artificer have their
   own for the few where their voice differs (the Eye of X, the X Caldera) and borrow the rest.
4. **A site is worth a fortieth of a region** in Exploration XP (weight 0.1 against 4; about 20 per km² estimated
   from rarities), so the many small places add up to about an eighth of the budget without crowding out the rest.
5. Only chunks generated from now on carry sites; nothing is back-filled into existing worlds.

## Names from many generators (#1540; 2026-12-01)

Ian: "Names should use a combination of racial, syllabic, phonetic, and other generators to ensure a massive
diversity of names." One engine names every person (docs/naming.md). Defaults applied:

1. **The races are the four cultures already in the lore** (Settler, Starwatch, Artificer, Hollowed), each naming in
   the syllables the land is named in. No new peoples were invented.
2. **Townsfolk are mostly Settlers; some families keep old-order names.** Population `townsfolk`: Settler 72,
   Starwatch 14, Artificer 14, and 22% draw their family name from a second culture. Merchants travel and mix more
   (Settler 55, Starwatch 20, Artificer 25, 30%). Hollowed names stay with the raiders. Ring-weighted heritage waits on
   #1542.
3. **Every culture's given names mix all four kinds** (curated list, syllables, phonemes, a Markov chain trained on the
   list). Family names add derived ones (patronyms, a place as a surname, trades for Settlers). The old fixed lists
   (traits.json `names`, raids/names.json, legends/names/record.json) moved into the cultures' corpora; nothing was
   dropped.
4. **The Founding Record speaks in its factions' tongues:** the order's people take Artificer (some Starwatch) names
   and its posts, towers and workshops Artificer place names; survivors and their villages are Settler.
5. **Coined words pass spelling rules and a deny list** (slurs and crude words) and are redrawn when they fail.

## The Scintillant Sands and the ziggurat (2026-12-01)

Ian, 1 Dec: a DCSS-like ziggurat in a twilight crystal desert, the **Scintillant Sands**; 27 floors, each smaller,
harder and richer; leave when a floor is cleared (never to return, and the ruin can be demolished) or climb on; a
death inside deletes everything carried and the ziggurat with it. Then: "it doesn't have to just be combat
challenges. It can be parkour, puzzles, etc." Calls made with defaults (full design: `docs/ziggurat.md`):

1. **The Sands are a Frontier-ring biome (Acts 3 to 4)**, guaranteed twice in the ring and taking some desert slots;
   floor 1 is a fair Act 3 fight and the apex runs past Act 10 (Exile level 20 to 100). One line of
   `rings/overworld.json` moves it.
2. **One ziggurat per Sands patch, built in place from code** at the patch's deepest point when it is first entered,
   not as a worldgen structure, so it sits at the true centre and works in old worlds.
3. **Settle each piece (rule 1, one verb each).** Scintillant sand *glitters*: a look of sand, tagged as sand, not a
   new material. Glimmer crystal *lights* the twilight (light 8, drops itself; no shard, so no material role to
   collide with). The ziggurat's own blocks (seal, Egress Stone, ward, glyph tile, sinking sand, trial plate) are
   structure-only: no loot, hidden from EMI, dragon- and wither-proof. The masonry is vanilla sandstone, so a spent
   ruin demolishes into nothing of worth.
4. **Three trials, from the seed**: combat (monsters and wards), parkour (stepping stones over sinking sand to a
   plate) and glyphs (a Lights Out panel in the north wall). Floor 1 and the champion floors (9, 18, 27) always
   fight; floors 2 to 4 show one of each; from 10 a floor stacks two, from 19 three; parkour only to floor 21, where
   the rooms still fit a course. A floor clears when all its trials are done.
5. **A parkour fall is a floor down, not a death**, since death costs everything: the player lands about six blocks
   below and climbs back. Harder is wider gaps (1 to 3 blocks) and raised stones from floor 5.
6. **Multiplayer**: the gate's ten seconds make the party; the Egress takes the whole party out; escaping another way
   forsakes it (abandoned just the same); one death collapses it for everyone, the others put out alive.
7. **Loot**: nine band tables (one a terrace) and an apex table of coins, crystals and the Frontier's metals; legendary
   prefabs are a follow-up (see HANDOFF.md).

## Crime skills: the five's unlocks and perks (#1501; 2026-12-01)

Calls made with defaults while building Looting, Plundering, Grave Robbing, Arson and Bounty Hunting's unlocks, perks
and bonuses (Core `crime/`; docs/progression/skills-niche-6.md carries the new wording):

1. **One set of pockets.** A body's search rolls Pickpocketing's pockets table for its kind (`<ns>:pickpocket/<path>`),
   else its own drops once more, and Turn Out Their Pockets (20) takes what its pockets still hold, so a foe you
   lifted from first has less to find. Rule 1: one mod per job; a separate `pockets/` table set is dropped.
2. **A search is held** for a second and a half (the client's repeated use, no tick), so `looting.search_time` and
   Quick Hands have something to cut. Strip the Fallen (45) is a second search of the same body, not an "instead",
   and never yields a cut item (`c:hidden_from_recipe_viewers`).
3. **Keys and Notes carries a map**, not a key: no camp keys exist, and a vanilla explorer map to the nearest
   `#exile_core:niche/hostile_camps` is the rumour made diegetic.
4. **Ammo Belt tops up** the quiver or pouch slot already holding that ammunition; an empty slot never fills itself
   (the ammo slots' own rule).
5. **No sack yet.** Grab and Go tips a camp's store into your pack when you open it with a foe near; Divide the
   Spoils splits plunder with groupmates within 16 blocks at the take, not "back at your seat". The Plunder Sack
   (45) and its slow bonus wait on a tailored sack (#1552).
6. **Plunder's bonus is more plunder in a store** (`plundering.plunder_store`, the chest-finds roll in a camp), not
   coin value at market: marking plunder to price it would stop it stacking. Weigh the Hoard is a rap (left click)
   that shows a dial of the store's worth, its loot rolled as opening would.
7. **Strongbox is any camp store.** No strongbox block exists: at Plundering 70 a camp's container lifts whole
   however heavy (Carry On), and the lift is the take.
8. **A robbed grave wakes its dead** one time in three, less the bonus: the mechanic the wake bonus, Hush Now and
   Restless Help all read. Hush Now keeps them down; Restless Help at night raises them on your side for a minute
   (they glow; when the glow ends they crumble), Hush Now or not. Quiet Spade cancels vibrations in a crypt; Let
   Them Lie stops a crypt's spawners while you're within 16 blocks.
9. **Slow Burn is sneak-lit** and judged at the flame: a smouldering wisp (an area-effect cloud of smoke) burns out
   in half a minute and sets the block alight, and the arson is reported then with whoever sees you then.
10. **Strike Anywhere takes any tool** (`c:tools`) with flint in the off hand; "metal" isn't a tag the pack keeps.
11. **Backdraft and Burn It Down never touch a player** (co-op). Pyromaniac checks every two seconds only for a
    player with fires set in the last five minutes.
12. **A named foe** is a hostile with a custom name (Legends' raid leaders). No Escape pins one for a minute after
    your hit, and Legends keeps a pinned leader from fleeing at dawn or when its band breaks.
13. **Gated, not cut:** the law-bound pieces stay on #1501 (Bounty Hunting's posters, Bring Them In, Manacles,
    Retainer and bounty coin; Fill It In; Not Me); new items on #1552 (Firebomb and its radius, Fuse Trail, Plunder
    Sack and its slow); Legends systems on #1553 (First Pick, Trophy, Dread Name, Heirloom, Barrow King,
    Description, Stakeout, Trail).

## Water drains to the Boundary Seas; Streams Reflowing replaced (#1578; 2026-12-01)

Ian, 1 Dec: "all bodies of water to ultimately connect and flow out into the boundary sea, though streams are allowed
to go underground", then "rework streams reflowing into this system". Calls made with defaults (design:
`docs/worldgen.md` § Water):

1. **One plan for the overworld's water, in Exile Wilderness.** Streams Reflowing planned streams per 768-block
   watershed, so its lakes and dead ends never had to reach the sea; it left the pack and its two ledger rows are cuts
   (`bosses.csv`). Its jobs (streams downhill, lakes at their own heights, a current to the sea, springs off) are the
   drainage plan's (`nature.csv`, `mechanic:drainage`). One verb: *drain*.
2. **Our own code, not a port.** Streams' jar is all rights reserved and forbids decompiling; it was written from its
   public description and textbook hydrology (priority-flood, flow accumulation). If its author sends the source, it
   may be read for ideas; the code stays ours.
3. **Every water reaches the sea, by construction.** Each cell drains to the sea over its lowest pass; a basin either
   holds a lake that spills over its brim or, when that would be deeper than 12 blocks or wider than 600 cells, a
   shallower lake that drains under its rim. Shut-in sea-level water keeps sea level and drains under the land. A
   stream more than 5 blocks under the ground runs in a tunnel with 2 blocks of air.
4. **Streams by catchment**: 160 cells (32-block cells) of rain make a stream, less rain in dry climates; widths from
   about 3 to 15 blocks. Tunable in `data/exile_wilderness/drainage/overworld.json` after the boot check (#1579).
5. **Currents carry what floats** (items, mobs, empty boats, swimmers), not fish, and not yet a boat a player rides
   (#1581). Lakes are still.
6. **Fluids stay finite.** Streams are plain water and vanilla's springs stay off (moved from Streams' data pack).
7. **Open:** microbiome pools join the plan (#1580); named streams, spring heads and river fish (#485, #1039,
   #1582); generated outputs to regenerate (#1583).

## The Welkin: mountains through the clouds, below the Aether (#1610; 2026-12-01)

Ian, 1 Dec: "I would like mountains of a certain size to peak through a cloud layer, so we can have them go much,
much taller than the world would typically allow - able to fly up there, and to get to the aether; you have to build
your portal up there", then "(so the "cloud layer" would be a separate dimension below the aether)". Calls made with
defaults (design: `docs/welkin.md`):

1. **A dimension of its own, the Welkin** (`exile_wilderness:welkin`, "Above the Clouds"), stacked over the overworld
   and under the Aether as the globe stacks the Undergarden, Nether and Core below (`docs/globe.md`). 1:1 x, y, z, so
   F3 shows true altitude; y 272 to 1,295.
2. **The same terrain, carried on.** The Welkin adopts the overworld's wired noise router and climate sampler, so a
   slope at y 275 is one slope in both and you walk up through the cloud. Tectonic's fade at the top of the world
   (290 to 310) is turned off; the deck hides the overworld's top.
3. **Only mountains of a certain size.** `exile_wilderness:uplift` lifts ground above 240 by
   780 × clamp((h - 240) / 128, 0, 1) ^ 1.6: 256 stays in the deck, 270 stands above it at about 345, the tallest
   ground reaches about 1,150. Valleys, lowland and the crags' detail are untouched. Numbers in
   `data/exile_wilderness/sky/welkin.json`, tuned after the boot survey (#1606).
4. **The cloud deck hides the seam.** Banks from 256 over chunks that reach them (not a global ceiling, so the sun
   stays out over the lowlands), a whiteout from 240 to 264, a cloud sea at 296 seen from above. Cross up at 280,
   down below 272; 8 blocks of hysteresis.
5. **Crossing keeps everything**: speed, heading, fall distance and riders. A player who crosses mid-build gets a
   packed-snow 3x3 pad copied from what they stood on, so towers go on. Snow is the deck's own block; it duplicates
   nothing of value.
6. **Aether portals light only in the Welkin** (Aether's own `portal_return_dimension_ID`, no code). The Gale
   Orrery's lock still holds. Falling out of the Aether lands in the Welkin's sky.
7. **Many roads, one test: altitude.** Climb, fly, or build to 280; no key, no unlock (README rule 13, soft gates).
8. **Bare for now, lean later.** One snow biome, no spawns, structures or ores (#1608). Airships and contraptions do
   not cross yet (#1607); the loading screen on crossing goes with Exile Portals' work (#1609, #1572).

## Streams run and have names (#1582, #1579; 2026-12-01)

Ian, 1 Dec, during the drainage boot check: "I need the streams to look like from the stream mod; and I want streams
and rivers to have names as well". Calls made with defaults (`docs/worldgen.md` § Water):

1. **Streams are running water.** One new block, `exile_wilderness:stream_water` ("Running Water"): plain water that
   keeps one of sixteen headings, so the flowing texture points downstream and vanilla's own push carries what floats
   (a dropped stick ran 41 blocks down a brook in 12 seconds on the boot). The look is Streams Reflowing's, judged
   from its gallery; no code of its was read. A source a bucket takes, plain water where it spreads: fluids stay
   finite. One verb: *carry*.
2. **Terraced banks.** The land beside an open stream steps down to it a block at a time, out to 5 blocks, so streams
   sit about a block below their banks in a small valley, never a slot.
3. **The plan reads the real ground.** The smooth density strayed 16 blocks on average from the pack's ground; the
   plan now reads the full density (plan cache version 2). Denser streams: 12 cells of rain make one (was 160).
4. **Every course and lake has a name.** A course runs from its source to where it ends; the bigger branch keeps it at
   a fork. Courses that gather 200 cells of rain are rivers, the rest streams (new `stream` forms in voices.json:
   the Ashbrook, Ash Beck, the Ash Burn); lakes as before. The place index asks the plan first, so toasts, map labels,
   the gazetteer and village names (a brook when no river is near) all use them. Settler river forms lose "brook" and
   "Beck" to streams.
5. **Discovery XP counts streams** at weight 0.25 (`stream`, 4.0 per km²); rivers and lakes' densities rise for the
   plan's (1.9 and 2.9 per km²), counted on seed 2027's real-ground plan: 1,273 courses, 65 of them rivers, and 739
   lakes. A planned body is only announced where there is water at hand, since some planned lakes in jagged peaks
   carve dry (#1620).
6. **Currents only for river biomes** now; the plan's streams carry by their water. A boat ridden on a river-biome
   river is still not pushed (#1581).
7. **Wider streams.** Ian, after the look boot: "streams should be wider too". Half-widths 1.6 at the head (was 0.8),
   1.4 more per square root of 160 cells carried (was 0.9), 8 at most (was 7): about 4 blocks at a headwater, 6 at 160
   cells, 16 at the widest, deep 2 to 4, so a boat has room on a brook (not yet seen afloat on one: the boot dropped
   it on the bank, and `nearest` now aims mid-channel).
   Width is laid at carving, so it is set before any world starts.

## Places shown as latitude, longitude and altitude (2026-12-01)

Ian, 1 Dec: "I want you to convert coordinates as far as display goes to latitude, longitude, altitude". Calls made
with defaults (design: `docs/globe.md` § Coordinates):

1. **Display only.** Blocks stay the game's coordinates: commands, `/tp`, operator command output, saved data and the
   F3 chunk lines keep x, y and z. Everything that shows a player where a place is reads latitude, longitude and
   altitude.
2. **Latitude is linear in map distance** (the map is azimuthal-equidistant): 90° N at the Foundry, the equator at
   5,009, 90° S at the rim; about 55.7 blocks a degree.
3. **The prime meridian runs due south (+z) of the Foundry, east positive.** On it the map's compass and the globe's
   agree (north toward the Foundry, east toward +x), and the Rising is drawn there. 180° runs due north (−z).
4. **Altitude is metres above the layer's sea level.** The Welkin reads from the overworld's (it shares the
   overworld's heights; `"heights": "overworld"` in `rings/dimensions.json`). Each lower layer reads from its own.
5. **Which dimensions:** every listed disc in `rings/dimensions.json` that follows the overworld's centre, at its
   scale. Dimensions centred on their own origin, unlisted ones and a world without the sphere keep x, y and z.
6. **Where:** vanilla's F3 and BetterF3 (the XYZ line becomes `Lat Long Alt` to 0.0001°, the Block line the block's
   centre to 0.001° and whole metres), the Gravestone obituary, the Ledger's places and library finds (0.01°), and both
   web maps, which keep the blocks beside it in grey because they are used to find places to teleport to.
7. **Directions keep the map's compass** (Ian, 1 Dec, #1630: "Keep map compass"). F3's Facing and the Ledger's "a way
   NE" call −z north, where the sun and the vanilla compass agree; only on the prime meridian is that the globe's north
   too. No true bearing on the globe. The in-game look is #1629.

## Lore and places, made together (#1632, #1633, #1634; 2026-12-01)

Ian, 1 Dec: "When doing lore generation, locations should emerge from the lore and lore from the locations. It should
be proper dwarf fortress lore generation." Calls made with defaults (contract: `docs/lore-generation.md`):

1. **One rule for every lore generator**: the deep history, the Founding Record, landmarks and the wayside, lore
   books, memorial stones, artifacts, rumours and the Archive.
2. **Lore from places.** The history runs on lands that carry features read from the world plan at seed time
   (rivers and fords, passes, peaks, coasts, ore bodies, caves, marshes, craters, other structures' potential
   starts). Seats, wars, floods, plagues and lairs follow them (#1632).
3. **Places from lore.** Every event with a place writes a site to one ledger, and structures generate from it:
   ruins in their builders' style, decayed by their years, furnished by how they fell; battlefields, tombs, mines,
   lairs, vaults and camps (#1633). The landmark roster becomes site kinds, founded where their feature is; the ring
   still sets era and act. `RecordSites`' after-the-fact binding is replaced.
4. **Text says only what happened.** Templates choose the words; names, years, counts and places come from the
   ledger or the geography. `LandmarkLore`'s random "winters" and invented founders go (#1634).
5. **The Starfall stays the authored spine.** The generator fills in who, where and when around it.
6. **Bosses with lairs are historical figures.** Their dens and razed towns are sites; fight and placement rules are
   unchanged.
7. **Method, not content.** Realms rule 5 holds: our peoples and our Starfall, nothing that reads as Dwarf Fortress.

## Floating islands: minor in the overworld, major in the Welkin (#1635; 2026-12-01)

Ian, 1 Dec: "Floating islands should come in Minor and Major varieties. Minor ones are accessible in the main surface
dimension, major ones are in the welkin", then "I'm thinking Terraria style floating islands as "major" with skylakes
etc." Calls made with defaults (design: `docs/welkin.md`, "Floating islands"):

1. **One mechanism, two kinds.** A structure type, `exile_wilderness:sky_island`, whose JSON is the kind (size, height,
   palette, lake, aerie, islets, biome). Minor and major differ only in data; a third kind is a JSON file.
2. **Minor: a clod of the land below.** The overworld's sky over dry land, radius 5 to 12, level 150 to 226: 24 clear of
   the ground and never into the cloud deck's fog. Its blocks follow the ground under it (grass, sand in deserts and on
   beaches, red sand and terracotta in badlands) and the biome's own plants, trees and ores dress it. Nothing else on
   it: its one verb is *reach* (climb, build, glide), the early taste of the sky. Worldgen rule 2 ("no floating junk")
   now names it as the one floating thing in the overworld.
3. **Minor islands stay dry.** Every overworld water joins the drainage plan, so no lakes or waterfalls on them.
4. **Major: Terraria's sky islands.** The Welkin over its cloud sea, radius 20 to 36, level 340 to 620 with the
   underside above 304, up to three islets round each. Every major island has **an aerie** (Terraria's every island has
   its house), the old artificer order's lookout in the bible's ruin palette, and 2 in 5 a pond. **Sky lakes** are their
   own kind (3 islands to 2 lakes): a lake about half the island across on a clay bed, no aerie. Every lake spills over
   the rim and falls through the cloud sea.
5. **The Sky Isle, painted.** Major islands carry their own biome, temperate and rainless under the Welkin's sky, so
   birch, oak, meadow flowers and grass grow and lakes don't freeze; the Welkin paints it over each island's box
   (`PaintedBiomeSource`). No spawns yet: a creature for the islands belongs to #1608.
6. **The sky chest is mobility and the way up.** One of the Lucky Horseshoe, Cloud in a Bottle, Bunny Hoppers or
   Helium Flamingo (Terraria's sky-chest job, items the ledger keeps), and 3 to 8 glowstone: a start on an Aether
   portal's frame without the Nether's (rule 13, many roads); 10 to 30 coins, as the elder redwoods' chambers. Our own
   tables are hand-written for where they stand (the structure-loot pass skips `exile_*:*`).
7. **The other floating things stay as they are.** Tinkers' sky slime islands (slime's source), Terralith's Outlands
   skylands and the Act 9 Skyland anchor are untouched; Moog's floating islands stay cut, now replaced by the minor
   islands (ledger `replaced_by`); Trek's floating farm stays cut.
8. **Numbers in data, tuned on sight** (#1635): spacing 24 chunks (minor) and 16 (major).
9. **Islands are rock, not plates** (2026-12-02). Ian, on seeing them: "Welkin structure generation is pretty shit."
   The first draw was a flat disc on an inverted cone with a hundred one-block spikes under it. Redrawn
   (`IslandShape`): an outline stretched up to 1.3 along a heading and bent into bays, one piece with no stray columns;
   a top that rolls on a dome off the centre and falls to the rim; an underside of a rounded mass and a few hanging
   lobes, rough in blobs, never spikes; rock in warped bands (stone, andesite, tuff; terracotta bands in badlands); a
   lake in a basin whose stream meanders down a valley to one lip; the aerie on a level pad: a hall under a hipped roof
   of copper stairs and a lookout tower climbed by ladder to a railed deck (2026-12-02); islets set just off the rim, a little lower. Grassy islands are *overgrown*: vine curtains down the
   rim, hanging roots under the soil, now and then glow berries under the rock (palette data, `overgrown`). Major
   islands float from level 350 (sky lakes 340), as the deeper undersides still clear 304.
10. **Waterfalls end in the air** (2026-12-02). Ian: "Waterfalls off of welkins should disappear after a set height so
    they don't fall infinitely into the cloud layer." A fall in the Welkin runs 48 blocks and never below 320 (where
    the sea's fog thins), then stops and breathes mist at its foot. Its foot spreads nowhere, so the column ends
    clean, not in a sheet. Any flowing fluid stops so; only water mists. Numbers in `sky/welkin.json` (`falls`).
    Options: end at a fixed height only (short falls off low islands, long ones off high); fade the column (blocks
    can't fade). Applied: the drop and a floor together.

## Characters: sleepers and the creation sheet (#1643; 2026-12-01)

Ian, 1 Dec: "I'd like players to have multiple character slots, please (we will also need a proper character creation
process - species / background / traits)". Calls made with defaults (design: `docs/characters.md`):

1. **Characters are sleepers in their pods.** The slots are diegetic: an account keeps up to `exileSleepers` (default
   3) bodies; one is awake, the others sleep where they lay down. Options: (a) per-world sleepers swapped in place;
   (b) a title-screen character picker before joining. Applied: (a), since a picker can't see the world the pods are
   in and a server needs no new login flow.
2. **Per character: the whole body, its claims and its standing** (Ian, by card: "Claims and standing per
   character"). Inventory, ender chest, effects, every attachment, advancements, spawn point, Frontier's pod and
   Iteration; homes, fitted locks, outpost deeds and upkeep, hired hands, town coin accounts, every townsperson's
   feelings, refusals, grudges, Legends' kin, marriages, merchants' goodwill, escorts and callings, and the law's
   crime records; names in the chronicle and townsfolk's memories are the character's. **Per account:**
   statistics, scoreboard teams (an account's other sleepers never pass its locks) and attachments marked
   `keepWithAccount` (hints seen). XP credit for built machines still goes by account (#1676).
3. **Switch only at the Wake Hall's pods** (Ian, by card). Using a pod that isn't mid-wake opens the register;
   refused more than 4.5 blocks from a pod, dead, asleep, in combat (ten seconds) or falling. A kept sleeper steps out
   of its own pod as in a recall (no new Iteration); a new one wakes with the first wake's scene. A world without the
   Wake Hall keeps the pause-menu button and switches anywhere.
4. **Ten species, each one verb and one price** (Ian, by card: all six kept, "More species"). Human (one more trait
   point), Smallfolk (half height / short reach), Wrought (no lung, pressure or wound sickness / heavy in water),
   Mosskin (sun-fed / fire ×1.5), Tidekin (gills / dries out), Starborn (light-bodied / Resonance ×2), and four added
   with defaults: Duskfolk, first called Delver (darksight with no sky overhead / weak in open daylight), Cinderborn (flame and magma never
   burn / weak and slow while wet), Graven (no knockback, steps up a block / can hardly jump), Shardborn (Resonance
   never sickens / falls ×2). No new art; they differ by what they do (#1647).
5. **Traits are point-buy on the tables we have.** A boon is a feat from the feats table (one point); a flaw gives one;
   Human +1; at most two of each; only flaws that act are offered (#1644). Boons don't use up the skill-point feat
   draft. Options: a separate traits table. Applied: reuse feats, so one table holds every perk.
6. **Players from before characters keep their self.** A save with a background, a character level above 1 or a
   minute of play skips the sheet; its first sleeper is its old body, a Human. The first character's id is the
   account UUID, so nothing keyed by UUID moves.
7. **The character's name is the name others see** (chat, nameplate); the tab list adds the account in grey.
8. **The factions' races are species, and prejudice is a first impression** (Ian, 1 Dec: "each factions races
   represented as options and how those affect prejudices and relationships"). Six added, one per faction that is a
   people: Deep One, Kobold, Umvuthana (open factions), Piglin (Cinder Host), Endling (Gleaning), Illager (Hollowed).
   Each one's verb is kinship with its faction plus one small body trait (underwater digging, dig speed, reach,
   knockback, block reach, sneak speed); its price is townsfolk's first impression (Ian, by card: "Stronger
   (doubled)": −20, −20, −30, −50, −50, −60; an Illager starts below wary, so shops refuse them until gifts, courting,
   relief or escorts win a person over). Kinship: the faction's members, raiders included,
   leave the character be until struck (30 s grudge after striking any of them), its envoy starts friendly (+25), and
   gifts to an open kin faction count double. Prejudice is where a feeling starts and where the daily drift returns
   it, so deeds still win a town over. Options: (a) a standing penalty applied once; (b) separate prejudice meters;
   (c) a first impression the drift returns to. Applied: (c), one number on the relationship scale we have, and no new
   state. Kin are spared even in raids (Ian, by card). **Not playable** (Ian, by card): the Hush and the Biters (not
   peoples). Older species got small likings: Tidekin, Mosskin,
   Duskfolk and Graven +10 with the Deep Ones', Umvuthana's and kobolds' envoys.
9. **Creation is laid out as a party-RPG creator** (Ian, 1 Dec: "character creation should be more baldur's gate 3
   esque", #1704): page tabs (Species, Background, Traits, Look), the choices on the left, the sleeper on its plinth
   in the middle (drag to turn), a character sheet on the right; Wake from any page, Next, Roll all. **A built look
   replaces the account skin on that character** (Ian, by card: "Built look, own skin optional"; options: own skin by
   default, or a preview only). Species get colour palettes now (#1647's colour half). Not taken (defaults, README
   rules 1-2 and lean): ability scores, a class step, premade origins.
10. **DCSS is the source for races and backgrounds** (Ian, 1 Dec: "DCSS is a major source of inspiration for races
   and backgrounds btw"). New and reworked species and backgrounds start from Crawl's roster and mechanics, under
   original names and the pack's levers (#1707).
11. **The DCSS pass** (#1707; Ian, 1 Dec, by card: **all sixteen new species, all four reworks, all twelve new
   backgrounds**). Species: Grimalkin, Aerieborn, Marshling, Aurochs, Coilkin, Drakekin, Mantlefolk, Myrmid, Barrowkin,
   Gravewoken, Smokeborn, Fellborn, Fenhulk, Torfolk, Scentfolk, Runehand. Reworks (were numbers or a doubled verb):
   Smallfolk's price is now *grazer* and it runs; Graven is stone-fleshed; Shardborn drinks magic; the Kobold goes
   unnoticed instead of digging faster. Applied with defaults:
   - **Kits replace traits.** The fifteen older backgrounds' traits were text no code read; each now has a kit of
     things it can use in Act 0, and the new twelve carry only flaws that act. Their missing flaws stay on #1644.
   - **Groups as Crawl's**, named for the pack: warriors, zealots, spellblades (Crawl's warrior-mages), mages,
     adventurers, and tradesfolk for our crafts.
   - **The Runehand's verb covers the screens that charge Resonance.** Tinkers' benches charge none, so "forging costs
     no Resonance" would have been empty. Its price is the spellbook only; scrolls, cards and imbued gear still cast.
   - **Armour that doesn't fit.** Where a species' price is a piece of armour, its slot refuses it and a worn piece comes
     off into the pack; a horn, wing or tail is the reason the player reads.
   - **Nine lives are spent for good**, counted on the character; a command kill or the void takes no life.
   - **Not taken from Crawl** (defaults, README rules): aptitude tables and stat gains (verbs, not numbers), gods and
     piety (the zealots are a chorister and an ember acolyte), and species whose whole difference is a stat.
   - **Features beyond colour** (wings, horns, tails) stay on #1647; the new species wear palettes.

12. **Classes, species and a background for the odd skills** (Ian, 4 Dec: "We need a new variety of classes and species
   to accommodate the new skills, as well as a background option"; by card: a BG3-style Background page, about twelve
   classes with two new groups, about eight species). Only 9 of the 120 odd skills had a head start before; now 54 do.
   - **The sheet has a Class page and a Background page.** Class is the data's background (Crawl's kit, boon, flaw),
     relabelled, not renamed: saves, `Progress.background` and the Ledger keep the id. Background is a new `Origin`
     (`exile/characters/origins.json`): two odd skills at level 5, a keepsake, dialogue tags; no boon or flaw, so
     trait points are untouched (lean). Options: (a) a pick-your-own-skills background; (b) BG3 page; (c) both. Applied (b).
   - **Twelve classes**: Rogues (Burglar, Smuggler, Con artist, Highwayman), Oddballs (Stuntman, Gourmand, Layabout,
     Ratcatcher), and one each for Warriors (Bounty hunter), Zealots (Penitent), Adventurers (Caravan guard) and
     Tradesfolk (Beekeeper). Each boon is new; six are levers only (Cat's Feet, Wader, Hard-headed, Ward of Faith,
     Road-hardened, Stingproof) and six have code (`OddVerbs`). Their flaws reuse the table's, which already pair off.
   - **Eight species**: Shellback, Sporeling, Floekin, Capran, Ursan, Gnawling, Possumkin, Ringtail. Each verb is new;
     each price reuses a lever or verb another species or flaw has (Plodding, Dries out, Bleater, Bottomless,
     Plague-bitten, Skittish, Night creature), except Overheats. A flaw a species already pays as its price spares it.
   - **Fifteen backgrounds**: Urchin, Convict, Gentry, Busker, Temple novice, Archivist, Veteran, Deserter, Hill-born,
     Guild clerk, Haunted, Local hero, Courier, Deckhand, Stablehand. Their skills never overlap a class's.
   - **Icons wait** for the sprite style's ChatGPT pass; until a sprite exists the sheet draws the dotted slot, not the
     missing-texture checks.
## The Welkin's summits and life (#1608, #1672; 2026-12-01)

Ian, 1 Dec: "let's flesh out the welkin some more, add some appropriate structures, etc." Calls made with defaults
(design: `docs/welkin.md`, "Summits"), held to the lore contract (sites come from the geography, text states only
what the geography holds):

1. **Every great peak is named, and its top is a landmark.** One per summit above the cloud sea, titled with the
   peak's name from the overworld's geography (the region's named peak, else a peak name in the region's voice), and
   recorded on discovery like any landmark. A landmark structure's `summit` field does the siting, so any kind can
   stand on summits.
2. **Summit cairn: verb *summit*.** Dry stone heaped in a cone (2026-12-02: stepped courses, not a box), a flag, a sign with the name and height, and the Summit Register (a
   writable book a party signs: the pack is played multiplayer). No loot beyond it: reaching the top is the reward.
3. **Storm-watch: verb *call*.** The Artificers' sky-reading post, only on summits broad enough for the Gale Orrery,
   with its rod up: the world shows where to hold the Storm Lens. Its pin footings, a fallen armillary ring and
   wind-breaks lay out the Orrery's arena (2026-12-02). No loot, no lore text. The Orrery's own rules are
   unchanged.
4. **Life from mobs we already have.** Goats, snow leopards and bald eagles on the peaks, pegasi and eagles on the
   Sky Isles: their mountain spawns carried up, no new mobs or materials.
5. **Not done here:** an airship wreck (a story placed at random), a climbers' refuge (no cold or thin air to shelter
   from yet), ores of the Welkin's own. Thin air and storms stay open in #1608.

## The site ledger: what the history leaves (#1633; 2026-12-01)

Places from lore, rules half (contract: `docs/lore-generation.md` § "What the history leaves in the world"). Calls
made with defaults:

1. **Sites are state, made by events.** `RealmState.sites`, folded from `SiteMade` and `SiteFell` like every other
   change; every event with a place names its site, by default the settlement on its land.
2. **One battlefield per crossing.** A second war at a ford returns to the first one's field, so its stone gathers the
   dead of every battle there.
3. **One tower per crossing, raised by holding it.** A pass or ford held against a siege gets its defenders' tower; a
   later holder garrisons the same tower rather than building another.
4. **A crypt per house per land.** Title-holders are buried in their house's crypt where they died, in a cave on that
   land when it has one; rivals never share a crypt.
5. **Orders live at their house.** The Starwatch's house is placed at genesis on the best peak no seat took, and its
   members are born and die there (plague there reaches them).
6. **In game later.** Structures from the ledger wait for the history at world creation (#1421, #1677); the kinds the
   history has no facts for yet (vault, shrine, camp, road, lair, names with eras) are #1678.

## Thin air and storms over the cloud sea (#1608; 2026-12-01)

Ian, 1 Dec: "Yes, do #1608." Calls made with defaults (design: `docs/welkin.md`, "Thin air" and "Storms over the cloud
sea"):

1. **Thin air is the Deep turned upward, a soft gate.** Pressure sickness, banded by altitude: from y 600 in the Welkin,
   one more band every hundred blocks (21 minutes to sickness at 600, 3.5 on the tallest summits). It slows and drains
   stamina, never kills, airs out below 600, and a sealed-room bed cures it. No new sickness, no new item: one more
   `area` exposure source on the system we have.
2. **Many roads, no key.** Worn air (Create's diving helmet on a charged backtank, spending one air a second; a
   Tinkers tank of oxygen, which holds only breath in the Deep but is what thin air lacks, 2 mB a second; any sealed
   helmet added to `#exile_core:air_supplies`), the clearbreath draught (it now also counts as worn air, so it
   answers thin air and leaves the Deep to its own roads), a built enclosed room, or simply coming down. Wrought bodies
   are immune and Pressure-shy ones twice as quick, as for the Deep (their texts now say so). Options: a new
   "altitude sickness"; an oxygen-mask item. Applied: reuse pressure sickness and gear the pack has.
3. **The Welkin has weather of its own: dry thunderheads.** WS&T runs only in the overworld, so nothing thundered
   above the clouds and the storm-watch could never call the Gale Orrery. `Sky` now takes a source per level; the
   Welkin's builds thunder cells near players, readiest over summits, drifting with the overworld's wind. No rain up
   here (the biome never rains). Flashes are light and sound; the hazard is the pack's existing lightning-seeks-metal
   rule, which a player sees coming (the flashes) and answers as below. Options: WS&T in the Welkin (its storms are
   overworld-shaped and cost particles); real strikes on peaks (fires, unfair hits). Applied: our own light cells.
4. **Not done here:** the feel and rates in a client (#1672). A climbers' refuge structure stays out: any built room
   is the refuge.
5. **The storms show on the sea, both ways** (#1679; 2026-12-02). Ian: "I would also like to be able to see rain and
   thunderstorms from the other side of the welkin." The server sends each Welkin player the weather within 1,024
   blocks every two seconds; the client's cloud sea darkens and swells under it. A Welkin thunderhead is a dark swell
   up to 16 blocks tall. The overworld's storms below (WS&T, same x and z) darken the sea's top: rain grey, thunder
   darker with lightning glowing inside the cloud and low thunder late by its distance, hail and funnels darkest.
   Sandstorms and dry fronts show nothing. No particles, no rain drawn above the clouds (rain falls under them).
   Options: lightning bolts drawn up out of the sea (bolts strike down, not up); real rain in the Welkin (it never
   rains above the clouds). Applied: the sea's own top, shaded point by point.

## More of what the history leaves: names, roads, vaults, shrines, camps (#1678; 2026-12-01)

Ian, 1 Dec: "Continue to deepen system", after the site ledger (#1633). Calls made with defaults (contract:
`docs/lore-generation.md` § "What the history leaves in the world"):

1. **Names are who and when, not strings.** The ledger records the people that named a place and the season; the
   spelling is drawn from the Peoples data by the world seed. Seats, hamlets, order houses and shrines are named;
   battlefields, towers, crypts, roads and camps are named for their place in the text.
2. **Only force renames.** A town taken in a siege by another people gets their name; an inheritance or a cession
   keeps the old one.
3. **Roads follow trade.** A tie of 45 or more (kin realms, allies) between towns on neighbouring lands wears a road
   over the crossing between them; a bridge where the crossing is one; no road over a sea lane. Roads don't fall yet.
4. **Vaults hold the heirless hoards.** A house that dies out with no heir seals its heirlooms where it last lived or
   buried its dead. Heirlooms of houses with neither are still lost nowhere.
5. **Shrines keep founding relics**, at the feature the people want most on the founded land.
6. **Camps only for houses driven from a town they built.** About 160 of 208 houses go landless in a 300-year
   history (cadet and reeve families), so a camp for each would bury the map; 15 camps on seed 1.
7. **Lairs wait for beasts** in the history (#1682, since built: "Beasts and their lairs" below).

## Beasts and their lairs (#1682; 2026-12-01)

Ian, 1 Dec: "Yes, start #1682", after the site ledger deepened (#1678). Calls made with defaults (contract:
`docs/lore-generation.md` § "Bosses and beasts are figures"):

1. **Beasts are figures, not houses.** A beast has no realm, no heirs and no claims; it has a lair, a name, the
   houses it wronged and, once killed, its slayer. Its kinds are a config roster like the peoples, so the pack's
   bosses become data (#1694), not code.
2. **The land decides where.** A kind wakes only at a den its kind takes (caves, craters, volcanic ground, marshes,
   floodplains, ruins). A den hosts one lair ever: a cleared lair is not re-taken, so its bones stay a place. A
   Starfall that strikes a crater wakes what dens there.
3. **Few at once.** One beast awake per 12 lands; the rest of the map is the realms' story.
4. **Raids wound and sometimes ruin.** A tenth of a raided town dies; only a hamlet left too few to stand is ravaged,
   and a chartered town never is. A raid may kill one untitled member of the house that held the town (titles still
   change hands only by succession).
5. **Only the wronged hunt.** Heroes come from houses a beast has raided, untitled adults, the boldest first; the
   contest is valour against might, and a hero who fails dies in the den. The slayer earns the kind's epithet and,
   if the house is rich, a blade.
6. **No raids on players here.** Players' towns and towns near players are skipped until a raid can be fought
   on-screen (#1694).
7. **Named by the first to suffer it.** The people of the land it woke on, else the first people it raided, name
   it; the ledger keeps the people, and the spelling comes from the Peoples data by the world seed.

## The director's questlines in places (#1680; 2026-12-01)

Ian, 1 Dec: "Yes, start #1680". Calls made with defaults (contract: `docs/exile-ai.md` § "Places in the story"):

1. **Pin, don't duplicate.** A lead the director already finds is pinned to the site its fact happened at, rather
   than adding a finder per site kind. Its arc's reversal goes there, so battlefields, tombs and vaults appear wherever
   the history put a story.
2. **Only storied places.** Ruins, battlefields, tombs, watchtowers, vaults, shrines, camps and lairs count. Standing
   towns, mines, order houses, roads and bridges do not, since a town is where every land's news already happens.
3. **A ruin is a board job, not a quest of its own.** The nearest town with a living lord took its survivors and asks
   for relief or a remitted tithe, and the sacker is the target. Rebuilding a ruin stays with Realms 3 (#1421).
4. **Bounty is a new archetype.** A beast that still raids is the wronged house's bounty, ended by slaying it, by
   relief for its prey, or by a petition. It is the only new archetype; everything else reuses the shapes.
5. **Ruins stay rare for now.** Histories raze almost no town because towns outgrow hamlets (#1700). The sack and
   raze rules were left as they are (they would delete live towns), and the fix is a realm call on #1700.

## Ruins in the history (#1700; 2026-12-01)

Featured 300-year histories left no ruins: towns grew past hamlets before any sack could raze one, and nothing ever
brought small places back. Calls made with defaults (contract: `docs/lore-generation.md` § "Built in the rules",
Ruins):

1. **Sackers burn strangers' places too small to hold.** A people that sacks (the Hollowed) burns another people's
   village or hamlet it sacks, not only a hamlet left under three. Its own people's places, and all towns and cities,
   are sacked and stand.
2. **Players' places never burn off-screen.** A player's town, a town near players and a chartered town are spared,
   as beasts already spare them.
3. **Survivors go back after a generation.** Twenty years after the fall, the realm that still holds the land
   resettles it, full or not, before reaching for new land, under the barony it kept.
4. **No one builds on a ruin within memory.** For 30 years (the director's memory) settlers take another free site,
   so a fresh ruin stays a place to find, and they never build where a living beast dens. A forgotten ruin is a site
   like any other, and the first a realm goes back to on its own land. The first cut, which never built on any ruin,
   kept 15 heirlooms on `RealmHistoryTest`'s seed 1 (47 with no #1700 rules; the test wants 20 to 80) and left featured
   seeds 1 to 3 no ruin under 30 years old.
5. **The target is a handful, on average.** A history leaves a handful of ruins and some world has one within the
   last 30 years (the director's memory), so ruin board jobs fire without a hand-made ruin.
6. **Few ruins is a reading of the history, not a fault (#1730; 2026-12-02).** Ruins come only from the sacking
   people's (the Hollowed's) won sieges against strangers' villages and hamlets; beasts ravage only a hamlet left
   under three, which no featured history did. Over featured seeds 1 to 16 (40 lands, 300 years) the ruins left were
   `6 3 10 0 3 1 3 5 12 0 10 1 1 11 6 3` (75, 4.7 a world), 6 worlds with one within 30 years. The Hollowed lived to
   the end or nearly on every seed; the low worlds are where their wars won little from strangers' small places. On
   seeds 4 and 10 they fought few wars against other peoples (10 and 4 wars; one razing, then none). On seeds 12 and 13
   their neighbours were towns and cities by the time they won (44 and 30 town or city sacks, one and two razings). On
   seed 6 two of the three hamlets they razed were built over once forgotten. Accepted, not fixed: a quiet frontier
   leaves few ruins, and a sacking people's border is where the ruins are. Raising the count would mean burning towns
   or making beasts ravage more, both of which would also flood the busy worlds (seed 3 had 34 beast raids on villages).
7. **Tests hold the count over sixteen worlds, not per seed.** Histories are chaotic: moving the memory cutoff by one
   season took seed 1 from 7 ruins to 18. `RealmSitesTest.sixteenHistoriesLeaveAHandfulOfRuinsEach` wants 2 to 10 a
   world over featured seeds 1 to 16, a ruin within memory in at least one, and some realm resettling its ruined land;
   seeds 1 to 3 still check every ruin's cause and that no one builds on a fresh one. `StorySitesTest` looks for a
   ruin board job past seed 3, up to 16, until it finds one.

## RimWorld in Exile AI: one pace, riches, breaks, pasts (#1718-#1721; 2026-12-01)

Ian, 1 Dec: "another major inspiration for narrative and story telling here is Rimworld btw". His cards: **one
storyteller for every world**; threats grow with **wealth too, eased by losses**; the storyteller times **all people's
doings**; townsfolk breaks **walk out, come to blows and drink the stores**. Calls made with defaults (contract:
`docs/exile-ai.md` § "RimWorld's part"):

1. **Wealth is what the town holds.** Its treasury, and its stock above its own four-day target. A player's pack,
   chests and bank never count, and a full larder is not riches. On a log curve, at most full smoke's weight.
2. **The storyteller only holds.** Pressure, chances and plots decide what wants to come; the pace says "not yet",
   and only before a herald or a sign. Weather, plague, Starfalls and beasts are read, never timed.
3. **Tension is per town, in seen days.** Everyone in a town shares it, a party on the road carries its own, and days
   nobody is near don't count.
4. **A rest of five days, ten after two blows; then the odds climb a tenth a day to half again.** Tuned in #1718.
5. **Hurt heals in 14 seen days, 7 with relief met**, so bringing relief is also what brings the town's nerve back.
6. **No break kills or breaks a block.** A fist fight wounds, drinking stops at half the stock, and nobody leaves
   without a word: walking out replaces Commons' silent move for folk Legends knows.
7. **A past is two real facts or none.** Nobody's history is invented, and a player's own past stays their background.
8. **No new art mechanic.** Memorials, the Calling's relics, storied gear and artifact engravings already show what
   happened; songs wait on the history's works (#1665).
9. **Raid leaders with kin in town wait on exile facts (#1665).** Until the ledger holds exiles, a leader is nobody's
   brother.
10. **A town just met rests first (#1718).** Its first five seen days bring no raid or herald, so a new base has a
    breath, and old worlds get it once when they update.
11. **One trouble counts once (#1718).** A herald, its night and its end are one blow, and the rest starts at the end.
    A toll the players ring is their own choice: counted, never held.
12. **Ten sapphires of riches weigh as full smoke (#1719).** Ten topaz draw about 6 of the 40, a sapphire about 21,
    so two sapphires hoarded bring a band on a hamlet of four. A raid names its biggest draw only.
13. **Talk is the talk parchment (#1720).** Using a townsperson says the sign; asking how they are keeping is what heads
    it off, so trading with someone never does it by accident.
14. **Anyone on Commons' clock may walk out, whatever their trait (#1720).** The trait picks what a black mood does; the
    clock's unhappiest says they may go and goes a day later. A player's spouse, parents expecting, hired hands,
    makers on a Calling, specialists and founders stay.
15. **Nobody walks out to nowhere (#1720).** With no linked bed and no rival's, they sulk. If the town they set out for
    is gone they turn back, and with no bed left they are taken in unhoused. Only a player can kill someone on that road.
16. **The watch sees much, not all (#1720).** Each guard is 15% on an unseen fight or an hour of drinking, to 60%.
17. **A season to answer (#1698).** A letter waits eight days; then silence is its last reply, always the declining
    one, and it names its price like any other.
18. **Only what happens once makes a tie (#1698).** Coming to a wedding, a funeral or a song held in their name warms
    the host; a feast or a court day is company, so nobody is befriended by turning up every season.
19. **Just and pious rivals never act in the dark (#1698).** They ask for a duel. Fighting it, won or lost, settles it;
    declining is taken as a wrong, and the letter says so.
20. **A rival moves in half the seasons, a nemesis in three of four, never the same way twice in a year (#1698).**
21. **Declining a friend costs nothing (#1698).** A friend's ask or gift turned down leaves the tie as it was. A lord
    the player is sworn to does mind a summons ignored.
22. **No new deed kinds (#1698).** Every reply lands as a deed the director already had, so the world turn needs
    nothing new to read them.

## The sky over the globe (2026-12-01)

Ian, 1 Dec: "properly model day and night and celestial bodies based on where you are on the sphere", calibrated to
vanilla's day. His cards: **Foundry pole, start at equinox** and **local sun drives the game**. Calls made with
defaults (design: `docs/sky.md`):

1. **The world clock is the prime meridian's sun.** Vanilla's day and darkness answer for the place being ticked;
   anything asked outside a tick gets the prime meridian's, so systems keep working until they move over (#1689).
2. **Sleep wakes as vanilla's does**: at the last sleeper's own morning, with the sun 12.4° up (vanilla's at 24,000),
   or at its highest if it climbs no higher; at most a day; a polar night sleeps one day round.
3. **The moon is no longer opposite the sun**: each phase is 45° of elongation, its lit limb toward the real sun. The
   moon's slot in shader packs stays opposite the sun, as packs expect for night shadows.
4. **The Hollow Star is the celestial pole** in Exile Lantern on the globe ("the other stars wheel round it"): toward
   the Foundry, as high as your latitude, under the horizon south of the equator. Off the globe it hangs in the north.
5. **New worlds wake on the 1st of Sowing**, in the Foundry's morning (call 7);
   the first Bellmorn rings a month before the first anniversary.
6. **Headings keep the map's compass** (Ian's card on #1690, "Keep map compass"): F3 Facing and the Ledger read north
   as −z, as #1630 set; the sun rises in true east, so the two agree only on the prime meridian.
7. **More day than night at every latitude** (Ian, 2 Dec: "more "natural" at all latitudes, regardless of hyper
   realism", "more daylight than night especially in the starting area"). Default: the sky's pole is turned off the
   Foundry (50° there, none on the equator), the sun shows half its seasonal climb and leans 20° toward you. The Foundry
   has the sky of 40° north, 53% to 64% day, and the sun rises in the map's east there. The still points go to the far
   side's meridian, 51° north and south. This replaces the Foundry-pole card's months of midnight sun and night.

## History and Linguistics (#1724; 2026-12-01)

Ian asked for both skills. Calls made with defaults (designs: `docs/history-skill.md`, `docs/languages.md`):

1. **The timeline reads Legends' Chronicle**, not the realm history, which doesn't run in game yet (#1726 puts it on the
   same page once #1421 lands).
2. **Standing somewhere gives a glimpse, not the story.** A source tells it whole, and the level turns the ground into a
   source. The Chronicle book teaches a few lines a day rather than everything at once.
3. **Towns speak the common tongue.** Only the faction peoples speak their own, so trade, quests and the order's captives
   (the Archivist, the Mechanist) stay readable. Options: (a) as applied; (b) townsfolk of Starwatch or artificer
   heritage speak theirs among themselves. Recommend (a) until realms have cultures of their own.
4. **A tongue is learned by living with it**, with no Linguistics at all; the skill only shortens the road.
5. **Three lore books are in other tongues**: A Reckoning of the Year (Vigil), Workshop Stoppage and A Measure of Bells
   (the Order's Cant). Books that point to a place stay in the common tongue.
6. **The lines people mutter are true** (gifts they want, plans, fears), so understanding them pays.

## A softer fight, and Bravery (2026-12-02)

Ian: "The screen shake and white border effect is intense. I would also like it to soften with a bravery skill perhaps".
The border, the wash and the sway are First Aid's adrenaline display; Perception shakes the view on loud sounds besides.
Calls made with defaults (design: [skills-niche-8.md](skills-niche-8.md)):

1. **Softer for everyone first.** First Aid's display shows at 30%, from 75% (`pack/config/firstaid-server.toml`);
   Perception's shake at half. What adrenaline does is untouched, so nothing is balanced on it.
2. **Bravery is a niche skill**, found by hitting what should scare you. Its bonus takes 70% of what is left by 99; the
   unlocks take whole parts away (the jolt, the muffling, the wash, then all of it).
3. **A great beast's roar keeps its full shake** until you are brave: it is a boss's cue.
4. **Pain is not fear.** Bravery doesn't touch the red edge, the blur or the narrowed view from wounds. They first stayed
   as they were; later that day Ian: "let's lighten up the first aid shaders please too", so the pain blur, the red edge
   and wash, and the medicines' colour shader show at 30% for everyone, adrenaline's share
   (`mixin/compat/firstaid/client/PainDisplayMixin`). The narrowed view is no shader and stays.

## Variety in Exile AI: a tone and a tenor for every questline (#1729; 2026-12-02)

Ian, 1 Dec: "each storyline and questline should be relatively unique at least in tone and tenor; so add protections to
minimize redundancy, though the same archetypes and flavors can show up, we do want regular variety." Calls made with
defaults (contract: `docs/quest-script.md` § Variety):

1. **Tenor changes what there is to do; tone only how it is told.** Every archetype now has roads only some tenors open,
   all from verbs and deeds the pack had, but one: `ARTIFACT_LAID`, an heirloom laid to rest out of every hand.
2. **The facts pick, not the dice.** Grief needs someone dead or a tomb, faith a pious hand, greed a greedy one or
   something to keep, revenge a wrong. Farce is never told over the dead, a war or a hunt.
3. **A plan's first four differ in both**, and no tone or tenor passes a quarter of a plan.
4. **An order line may pass to the next most powerful house** when none of a house's own crises can lead in a tenor no
   other storyline has. Every house is asked before any line shares one.
5. **Twelve told questlines a character, forty-eight a world**, an eight-season-old one weighing half.
6. **Repeats are the last thing taken, never refused**, and the plan lists them.

## Boons, flaws, species and backgrounds on one scale (2026-12-02)

Ian, 2 Dec: "Let's also have more unique and interesting boons and penalties. please that are more balanced. Same with races
and classes". Calls made with defaults (design and tables: `docs/characters.md` § Boons and flaws):

1. **One scale.** A boon, a flaw and a species' net worth are each one trait point, as the Human's is. No weighted costs: a
   thing that isn't worth one point is changed until it is.
2. **Behaviour, not numbers.** The flaws that were a percentage on one damage type or sickness (thin-skinned, pressure-shy,
   landsick, the old glass bones) are gone or act now. Twenty flaws, all acting (#1644); 29 boons, all acting (#98's feats).
3. **No free points.** A species a flaw would never bite is spared it (`spares`): Cinderborn and Mosskin can't be
   burn-scarred, a Myrmid can't limp, a Barrowkin can't be a picky eater.
4. **Every background has its own boon and flaw**, from the same tables everyone picks from, each boon with one background;
   the Unremembered draws two. It can't be bought twice, so a background is never strictly worse for its own theme.
5. **Cut boons**: Second Wind, Good Company, Ambidextrous and Quick Hands, all text that did nothing. Last Stand takes Second
   Wind's place: earn your life with a kill. It stops a death; First Aid's knockdown comes first and isn't touched.
6. **The factions' races have a move of their own** in place of a reach or speed number: the Umvuthana's sun dance, the
   Piglin's tusks, the Endling's blink, the Illager's finishing blow. Deep Ones and Kobolds keep what they had.
7. **Prices that were a percentage or never met are behaviour now**: Mosskin kindle, Shardborn glow, Starborn are thrown
   about, Scentfolk fear thunder, Torfolk can't ride. Smallfolk lost the speed a half-height body had on top of its gaps;
   Tidekin dry out in twenty minutes, not ten; a Myrmid's mandibles keep up with the picks of later acts.
8. **Three new backgrounds** for the thinnest groups: Blood-oathed and Vigilkeeper (Zealots), Threadwalker (Spellblades).

## The library reads as a library; no two bays of the hall alike (#1521; 2026-12-02)

Ian, 2 Dec: "books in the wake hall's library look too ordered and organized, and it doesn't feel much like a library.
also the wake hall in general could use more variety". Calls made with defaults:

1. **Still four of every guide, but shelved by readers.** 48 places; piles are uneven and mixed, some places are bare,
   and a title's copies are spread through its section (`exile-rules` `Shelving`). The list's order still holds, so the
   Survivalist's Guide and the Bug Collector's Bible are in the first stalls from the hall's door. A written guide also
   lies open on a lectern there, over the four.
2. **Guides stand upright; only plain books lie down.** Supplementaries draws a lying pile for a book typed as lying,
   and all 59 of ours are typed upright, so a lying guide would draw as a blank book. Loose stacks on tables and the floor
   are Handcrafted's decorative books, which nobody can read.
3. **The room**: bookcase presses make three stalls a side off an aisle, under an open roof with a truss, gable window
   and lanterns; four nooks (writing, reading, charts, relics) dealt by the world's seed, card drawers, one stall
   whose books were never put up, and a ladder to a loft with a desk. Cases are gapped, webbed or curious by place.
4. **Each cryopod has its own fate** from a deck dealt by the seed: tended, frozen, rooted, seeping, spent, mended,
   watched, the rest plain; its copper greens to its own age. Two of three scenes (a vigil, a camp, a fall of earth)
   stand in the north corners. A pod's mouth and the cell before it are never blocked.
5. **No work stations among the furniture** (no crafting, cartography or loom table, no campfire): the hall hands out
   no step of the progression. Furniture is data: `exile/decor_palettes/wake_hall.json`, pack mods' blocks each with a
   vanilla stand-in.
6. **The two supply barrels were walled in** behind the corner piers since the hall was built. They stand in the open now.
7. New worlds only, as for the library itself: a hall that stands isn't rebuilt.

## The Foundry's loot and dressing use the whole pack (#1198, #602; 2026-12-02)

Ian, 2 Dec: "Loot in the sunken foundry and decorations should leverage the full extent" (read as: of the pack's kept
content). Calls made with defaults:

1. **Acts by place.** The Archive, its stair and the Keeper's Hall are reached before the Keeper, so Act 1; the
   labyrinth's prison and forge layers are behind it, Act 4; the deep layer and the Cast Lock vaults Act 5. Nothing a
   later act owns is in a chest, and metals and nuggets keep to the last three acts so an Act 4 chest isn't copper.
2. **Every chest is a kind of place.** A layer's chests, stacks, graves, vaults, pots and the stores (barrel, crate,
   cask, cupboard) of each layer have their own table; a purpose the room has shows in what stands in it.
3. **Not in any of them**: vanilla gear, emeralds, bottles of enchanting, cut, hidden or merged items, what the purpose
   audit finds no use for, boss-eyes and boss components, the Tinkers legendary prefabs (they need a rolled tool).
   Money is coins, at the act's worth; a vault three times that, as before.
4. **Accessories turn up at the odd roll** (a fifth to under half of chests), one in every vault; hats and discs are
   common small finds.
5. **The Wake Hall is not touched** (its own pass, #1521), nor its supplies.
6. New worlds only, as for the dungeon itself.

## The Ledger as a journal (#1503; 2026-12-02)

Ian, 2 Dec: "I'd like the journal to be better organized, and to look more... journally"; then "Self / Growth / Body also
need some love", and "the body should change depending on what species you are". Calls made with defaults:

1. **Eight chapters in place of 24 sidebar rows**: Diary, Self, Home, Skills, World, Nature, Craft, Settings. A tab opens
   the chapter where something waits, else on the page it was left on; hovering a tab lists its pages, so any page is
   still one click away. It stays the full screen Ian chose in #1503; only the frame is a book again.
2. **The Diary replaces Notes** and opens first: the hints met and the places found, by day, newest first. Places keep
   their own page in World, where they are searched. Lines from before they were dated are under "Earlier".
3. **Growth shows the offer on the left and what you kept on the right**, a row of icons per skill, so a choice is made
   in sight of what it adds to. The two picks stand in mounts at the foot.
4. **Self is a table beside a portrait**: species, background, level, then traits (the species' verb and price, boons,
   flaws) and your best skills. The starting kit is on the background's hover.
5. **Body draws your species' own body**, 32 plates, from behind as the HUD's figure is (left is left). Each part keeps
   First Aid's six; a Coilkin's two legs are its upper and lower coils, a Mantlefolk's limbs its eight arms in fours.
   The HUD's small figure is the same for everyone.
6. **The effects on you stand on the Body page** as the inventory tray draws them.

## Superskills (2026-12-02)

Ian, 2 Dec: "There should be 'superskills' that nest smaller skills together logically that also gain XP and have perks.
Things like Combat, Magic, Naturalist, Collector, Architect, Criminal, etc.", then "skills should logically be grouped
together as well underneath these superskills". Built as [superskills.md](superskills.md). Calls made with defaults:

1. **Twelve**: Ian's six (Combat, Magic, Naturalist, Collector, Architect, Criminal), and Wayfarer, Survivor, Artisan,
   Industrialist, Scholar and Socialite for what those six can't hold. Each skill nests once, so a skill with two homes
   (Arcana, Hunting, Performance) sits where it is trained most. Option: let a skill feed two superskills, a sixth each.
2. **A superskill gains a third of what its skills gain, and nothing else trains it.** So one skill alone leads its
   superskill, and breadth carries it past any one of them. Option: a half, or only the skills' level-ups.
3. **It pays in learning, not power**: up to +25% XP under it, and a head start for a skill found late. A combat bonus on
   top of the weapon skills' own would make the superskill a second bar to fill. Option: the bonus as one verb instead.
4. **Three perks, at 15, 50 and 90**, where a skill has five to fifteen, because the draft already deals from 130 skills.
   Each needs two of its skills, or a friend, to pay off.
5. **Its level-ups feed the character level** like any skill's, so a broad character levels a little faster. Option: no
   character XP from superskills.
6. **The four areas are gone from the pages.** Skills is one page of the Ledger, by superskill and group.

## Levels to 999 (2026-12-02)

Ian, 2 Dec: "with a level cap of 999 globally ... the player is at level 999 when ALL skills and superskills are maxxed
out", "NO skill should go above level 99 individually", "Areas should have recommended levels", then "Superskills should
arrive at their maximum level when all of their subskills are at level 99". Built with these defaults:

1. **Character XP is read off the skills, not added up.** A skill is worth the sum of the levels it has reached (4,949 at
   99), the curve is Skyrim's shape scaled to skills x 4,949, and the count comes from the skills table, so a new skill
   can't unbalance it. Nothing else gives character XP. A Legendary skill counts as 99, so a reset adds nothing.
2. **A new character starts at level 1 and starting levels never count** (Ian, 2 Dec, through a side chat, confirmed
   there). Each character's total leaves out its own starting levels (a background's two skills at 5 are 28, a head start
   at 10 is 54), so 999 still lands exactly when everything is at 99. Finding a skill that starts high shrinks the total, which can only raise
   the level. A superskill a background opens above level 1 counts as starting there.
3. **A superskill's XP is the average of its skills' XP**, each counted to 99. It loses its Legendary, which would only
   have been undone by the next gain (call 2 of § Superskills, a fixed third, is superseded).
4. **Recommended levels are one band per ring**, in `ring_levels` (geography/overworld.json): Wake 1 to 60, Settling 60 to
   180, Frontier 180 to 350, Hardlands 350 to 550, Outlands 550 to 800, past the last ring 800 to 999. They say, they never
   lock. Option: a band per region by distance, and one for each dimension off the map.
5. **Up to 240 stat increases by 999 (Ian, 2 Dec; first "about 400", then "About 176").** 998 level-ups give 1,996 picks
   (1,998 is 999 x 2). There are 1,089 perks and 29 feats today, so 878 picks are left over. Default for the rest: every odd
   job and superskill to ten perks and four more feats, 638 in all, which leaves exactly 240 for stats.
   `tools/skills/perk_budget.py` prints the sum and what each superskill owes; `--check` fails until it closes. Perks land
   in waves, one superskill at a time, each with its verb in (#98's rule).
6. **Stats stop at 240, or at what the perks and feats leave if that is less**, and with that spent an offer waits, pending,
   until two cards are worth keeping (`Draft.STAT_CAP`, `Progress.deal`), so every perk can be taken by 999.

## Wave 9 skills: Resilience, affinities, footing, Recovery (2026-12-02)

Ian, 2 Dec: "Let's add Resilience (taking damage), and then skills for each environmental affinity as well, as well as
Swimming, Jumping, Sneaking, etc.", then "Maybe skills as well for regenerating health, eating food, etc." Fourteen new
skills ([skills-niche-9.md](skills-niche-9.md)). Defaults:

1. **The affinities are the ten harms of resistances.md**, on one ladder in one class. Cold stays Shivering's. Emberskin,
   Grounding, Antivenom, Corrosion, Rotproof, Spellshock, Deep Breaths, Afterglow and Under Pressure are new.
2. **Level 99 shrugs off a harm only when no foe is behind it**, so bosses' fire and spells still hurt.
3. **Swimming and Eating already exist** and are unchanged. Sprinting is the "etc."; no Medicine skill, since treating
   wounds trains nothing by an older call (`TreatmentItem`). Option: add it.
4. **Unlocks and bonuses act; the 70 perks wait** (#1837).
5. **Second branches close the perk sum**: every odd job and superskill to ten perks and four feats more.

## Rooms read by quality and aesthetics (2026-12-02)

Ian, 2 Dec: "We need a better UI for rooms; and quality and aesthetics", then "Aesthetics should be assessed by a
Realtor NPC (which invokes Jev)". Read as: show each room's quality and aesthetics on a better Home page; quality is
counted, aesthetics is the Realtor's verdict. Calls made with defaults:

1. **The two readings split the one score, they don't add to it.** Quality is the useful pieces, aesthetics the
   Realtor's grade (in town rooms, the pieces only looked at); together they are the room's score, so the home multiplier and the commissions that ask for
   a score keep their meaning.
2. **Walls count toward looks.** A room whose walls are all bare earth or natural rock has its aesthetics x 0.6
   (`RoomScore.BARE_FINISH`), in proportion (since the Realtor, what its decoration counts for); a wall with something
   hung on it isn't bare. Quality is untouched, so a dug first shelter loses next to nothing.
3. **Litter spoils the look first**, then the quality; the penalty per item is the same as before.
4. **Plants, pictures and hangings are kinds of their own** in the furniture table (246 rows that were `decor`), so
   variety in what decorates a room pays, as it does for furniture. `decor` stays for the other ornaments.
5. **A bed, or any piece of two blocks, counts once.** Beds counted twice before, so home scores drop slightly.
6. **The only new mechanic is the Realtor's visit.** The readings feed the home score, which already does the rest.
7. **A room nobody has assessed has no aesthetics.** Homes made before this lose that part of their score until the
   Realtor sees them; nothing is locked by it. Town rooms and commissions still use the count, since no one shows those.
8. **The Realtor comes for a painting, early (order 12, Act 0)**, charges 20 copper a room into the town's treasury, and
   follows you home rather than being met there, so there is nothing to book.
9. **The judge is bounded by blocks**: at most three grades over the counted one, because pictures come from a client.
10. **Adding decoration doesn't raise an assessment by itself** (the Realtor must look again); taking it away lowers it at
    once, so a room can't be dressed for the visit and stripped after.
11. **Storeys and part levels** (Ian: "make sure the Room UI supports multi floor and part level floors"): floors three
    blocks apart are storeys when they are large enough (four cells), the rest are part levels marked on their storey's sheet.
12. **Ladders and trapdoors join a house.** A ladder used to wall a room off and a trapdoor was a wall, so a loft or a
    cellar reached by one was no part of the home. Floor area counts every floor, so a loft makes its room larger.
13. **The cutaway is the room itself** (Ian: "3D cutaway sketches of each room too perhaps?"): its blocks at the last scan,
    in the Bestiary's pencil, with no new art; homes scanned before get theirs at their next scan.

## No crafting grid to start with (Ian, 2 Dec 2026)

Ian: "I don't want the player to start with a crafting grid at all; they can unlock it from a skill. The intended
progression would be to knap a knife and strip the top of a log to turn it into a crafting bench", and "breaking the
log should drop a crafting stump".

1. **Your own grid starts shut** (`CraftGrid.HAND_START` 0, `inventory/HandGrid`): nine cells and the result drawn
   blocked, as everything you don't have yet is. Vanilla's 2x2 is shut wherever a menu still shows it.
2. **Construction's Joinery (level 15) opens it, 2x2; Fine Work (70) makes it 3x3**, the two perks that grew it before.
   Default: no new perk and no 1x1 step, since one cell is not worth a perk. Option: an earlier perk of its own, or
   Bushcraft instead of Construction.
3. **The stump is cut from a log**: a knife (`#exile_tinkers:carving_knives`; a bare knapped blade is the first) used on
   the top of a log, not sneaking, turns it into that wood's crafting stump where it stands (`act0/StumpCut`,
   `crafting/LogStumps`). It costs the knife one cut, and a log in its bark sheds its strip. Broken, it drops the
   stump, cells kept.
4. **The crafting mat is cut** (item, recipe, art): its one verb was this.
5. **A bare hand still peels a log for bark.** It no longer leads to a bench; it stays for the bark binding and tanning.
   Option: make bark a knife's work too.
6. **Landfall's order follows**: An edge (knap a blade), then Somewhere to work (the stump), then Hafted (a Tinker
   Station and a dagger, which An edge asked for before). 21 required nodes.

## Dusk, the crown and cards (2026-12-02)

Ian, 2 Dec: "In general I'd like the UI to feel more RPG", "a simpler; more aesthetic UI in general", then "Nested tooltips,
gear comparisons, all of that is good shit". Picked by question card from mock-ups (`docs/media/gui/rpg/`): dusk panels,
the crown HUD, and all four touches. Calls made with defaults:

1. **One ink for every mod's screens.** Vanilla-grey GUI textures are re-inked as they load, in place of recoloured copies
   of chosen mods' files, so a new mod's screens match without work. Coloured art in a texture is left alone.
2. **Paper stays paper**: the Ledger, letters, registers and toasts keep their parchment; so do the world boards.
3. **The HUD's faces are gone** (slate, dial glass, amber) with the wings. The crown has no instrument to swap, and a
   carried instrument's reading belongs in that instrument. Option: an instrument that adds a row to the crown.
4. **A reading at rest is off the screen**, including armour at full repair and a healthy body figure.
5. **Rank is the game's rarity, or Apotheosis's when higher** (common to mythic is 0 to 4), always pips and colour both.
6. **Alt holds a card open** for nested cards, because Alt already showed a card's words; no new key. Letting go closes them.
7. **A word has a card when its language file describes it**; nothing is written for this. About 40 mod
   attributes have no description anywhere, so they have none yet.
8. **Comparison is automatic, in container screens only**, against what is worn in the same place, the held tool or weapon
   of the same kind, or the first of that kind on the hotbar. Weight, cost, cooldown, draw time, reload, recoil and spread
   count as better smaller.
9. **Quark keeps vanilla attribute icons**; the comparison covers what it doesn't (Tinkers figures, accessories).

## The Ledger's recipes (2026-12-02)

Ian, 2 Dec: "I'd like to actually remove EMI altogether and put it all inside of this skeumorphized journal / ledger while
maintaining the functionality and feature" ([#1758](https://github.com/cybersicilian/exilecraft/issues/1758)). EMI and its
eleven companions (and Fzzy Config, which only EMI Loot needed) are out. This reverses #338's "EMI is the one recipe
viewer" and the EMI calls of 29 Nov (8 above under processing; "EMI Discovery" and "The EMI plugins are views").

1. **The Ledger is the recipe viewer.** Three pages in the Craft chapter: the **Catalogue** (everything met, searched),
   **Recipes** (what makes a thing, what it makes) and the **Plan** (things wanted, worked out to what to gather).
2. **JEI stays, unseen**, as the reader of other mods' plugins (`compat/jei`): the Ledger draws their recipes. Its own
   list, overlay and search are never built, whether or not anything else is installed.
3. **Keys as they were**: over a thing on any screen, R for what makes it, U for what it makes, A to mark it; J there opens
   the Catalogue. A over a written list (a Create clipboard) puts what is unticked on the Plan.
4. **Met, not known**: the rule is EMI Discovery's (a recipe shows when its ingredients, its tools and something that does
   the work have been met), now kept per character on the server. What EMI Discovery recorded on each client is not carried
   over. No silhouettes, no advancement unlocks, as before.
5. **Marks, the Plan and chosen ways are the client's** (`config/exile_core/recipes.json`), as EMI's favourites were.
6. **What the addons showed is the Ledger's own**: drops, loot and ore heights (asked of the server per thing), effects,
   professions, AE2's and Immersive Weathering's work, AE2 pattern writing, clipboards. Enchantments stay with Universal
   Enchantment Info's JEI pages, the Stock Keeper's requests with Create's own. Alloyed's forge pages are not ported: the
   ledger cuts its forge.
7. **The biome pictures are ours**: EMI Ores drew the game's own biomes, which the Bestiary used; `tools/biome-icons` now
   draws all of them and Core registers the folder.

## Instruments: F3, the compass bar and the map by technology (2026-12-02)

Ian: "I want to skeumorphize F3 menu please", "position, direction, etc. to be based on technology level and actively
skeumorphized. Same thing with the map, btw", in conjunction with the natural-world list (moss on the shaded side
#1785, the cricket's chirp #1778). His answers by card: F3 is the **leather roll**; the bar "needs a compass, place
names do show up regardless, and a gps gets you coordinates"; the text F3 is for **nobody in survival**; "You need to
have an atlas to see your map at all." His word on art: "Remember to use ChatGPT to help generate art".

1. **F3 in survival and adventure unrolls the instruments you carry or wear** (`survey/client/InstrumentRoll`): loops for
   compass, watch, depth meter, sextant, theodolite, star chart and GPS, empty until you own one. Each reads on itself
   (a turning needle, two hands, a mercury column) with its figure on a brass plate. The debug text shows only in
   creative and spectator (`mixin/DebugInstrumentsMixin`); reduced debug info and F3+key shortcuts are vanilla's.
2. **What reads what** (pure, tested: `libs/exile-rules survey/Readings`): compass, the way you face (eight points;
   degrees once a theodolite reads); watch, the local hour by the place's sun; depth meter, altitude; sextant, latitude
   and longitude to a degree, with open sky, no rain and the sun up (or the stars, with a star chart); theodolite, the
   same to 0.01 degree; GPS, 0.01 degree anywhere on the globe, the combination of a pocket watch and a depth meter.
3. **The compass bar needs a compass carried or worn; place names always show on arriving; a GPS writes latitude and
   longitude under the bar** (replaces the 2026-12-01 "always show it").
4. **No map without an atlas** (already so). What it shows follows the survey ladder (`SurveyRules`, design bible):
   outline (coasts, water, path) from the atlas alone; a compass adds your arrow and north; a compass and chain with
   Exploration 15 add shading, contours and borders; the sextant with Exploration 30 adds found sites' names and icons.
   An outline pixel fills in when someone better equipped walks it. Theodolite ores and levels and the star chart's
   craters are not drawn yet.
5. **Defaults taken:** the atlas counts as charcoal and paper; a vanilla compass is not a compass here (the brass one
   is); sextant, theodolite and star chart give nothing under cover.

## Logical completion: the family audit (2026-12-02, #90)

The family manifest (`exile/families/pack.json`) now holds every family member as filled, cut with its reason, or open
on an issue, and `tools/pack-audit/check.py` (in CI) fails on any member with none of the three. `family_fill.py` fills
what the pack's content index proves; hidden items never count. Defaults taken, each a cut in the manifest:

1. **Rubber is not a wood variant**: it is a jungle log (rubber trees, #7), so jungle's family is its family. Its
   variant asks only for the log, the Tinkers handle (through `#minecraft:jungle_logs`) and the Dynamic Trees species.
2. **Nether woods get no boats** (vanilla makes none; there is no water in the Nether). Crimson's "leaves" is the
   nether wart block, warped's the warped wart block, and their saplings are the fungi.
3. **Bamboo**: the bamboo block and its stripped form are its log forms; it has no wood block, no leaves and no
   Dynamic Trees species (a grass, not a tree); its sapling is bamboo itself, its boat the raft.
4. **Alloys are made, not mined**: bronze, brass, steel and cast iron have no ore, raw, raw block or crushed form.
5. **Amethyst has no ore**: it grows in geodes from budding amethyst.
6. **Resonium is not a gem variant**: it is a tag over amethyst and the salts (above: amethyst counts as Resonium).
7. **Rye, ash wheat and starbarley are cut as grain variants**: no such crop is in the pack. A grain added later joins
   with its full family.
8. **Fluids**: the tank display and the AE2 cell are cut (every tank shows any fluid, and an AE2 fluid cell holds any
   fluid); the finite source rule is the `waterSourceConversion` and `lavaSourceConversion` gamerules in
   `exile-world`'s `load.mcfunction`.
9. **One item stands for a set**: Handcrafted's chair, Macaw's wardrobe (its pieces that duplicate Handcrafted are
   hidden), Macaw's roof, Farmer's Delight's cabinet, Create's window, Chipped's planks panel. A Tinkers handle is a log
   in `#tconstruct:wood_variants/logs`; a metal's Tinkers material is its material definition and its casts the ingot
   casting recipe; a Dynamic Trees species is its seed, or its species file when the seed is hidden.

Open, by issue: metal decor and forms #1826, Tinkers materials #1827, grain #1828, dairy #1829, fruit forms #1830,
the holy and blood schools #1831, decor leftovers #1832, meat, fish and brew inventory #1833, stumps and crates for
nine pack woods #1468, Create's palette stones #88, cut gems #683, other gem forms #1517.
## Body follow-ups, #80 (2026-12-02)

1. **Hit location stays First Aid's.** First Aid New 1.3.6 already places a melee hit at the point on your box nearest the
   attacker's eyes and an arrow where it lands (`PlayerSizeHelper`): the height picks head, torso or legs, the side
   picks the arm or leg. That is Core's `HitLocator` rule (`body/` in exile-rules), worked from the real hit point
   instead of a roll. Falls land on the feet and spill to the legs (Core's legs are First Aid's leg plus foot), and Core
   sends starving to the torso itself (`SicknessSources.onStarving`). Applied: no Core distribution registered; `HitLocator`
   places Core's own hurts. Option: a compat mixin on `EventHandler.getForcedDamageDistribution` if play shows the two
   disagree.
2. **First Aid's wounds screen is unbound** (`keybinds.show_wounds`, H, in `pack/tools/keybinds/keybinds.py`): the HUD
   figure and the Ledger's Body page show the wounds, and Core's bandage and splint treat from the hand (no menus). Its
   give-up key (Ctrl+G, while downed) stays. Its painkillers, morphine and injectors stay as Core hooks until Core's
   draughts treat pain (gear ledger rows, #1796).
3. **Bandage and splint are made at the stump, not the loom.** Both are Act 0 (ledger, #165), before a loom exists, and
   their art is drawn. The loom-and-tailoring recipes #80 proposed are dropped.
4. **Sprinting is blocked inside vanilla's own check** (`client/SprintGate`, `mixin/SprintGateMixin` on
   `LocalPlayer.hasEnoughFoodToStartSprinting`): a broken leg and an empty stamina well stop a sprint the way hunger
   does, so the flag no longer flips every tick and the player never gets a tick of sprint speed. Riding is exempt, as
   for hunger.
5. **Blurred vision stays a vignette.** A blur shader is polish with no rule asking for it. Option: a post shader later.

## Giant trees pay per tree (#71, 2026-12-02)

Carries out Ian's call of 29 Nov ("great and elder redwoods ... pay their own per-tree Logging when felled").

1. **Felled means the foot is cut through.** A great or elder redwood is felled when a player breaks the last log of its
   trunk's lowest layer. The rest of the trunk stays standing as wood to chop, as with any tree that has no physics.
2. **One payout, by size:** Logging XP worth a quarter of width times height in ordinary logs (an oak log's table award),
   at most 512 logs. That comes to about 119 logs for a great tree (5 wide, about 95 tall) and 245 for an elder (7 wide,
   about 140 tall). The Dynamic Trees cap is 128 branches.
3. **Redwood trunk blocks pay calories, not XP, one by one** (`skill_xp/exile_wilderness.json`). That covers the logs of
   the grove's deadfalls too.
4. **General mechanism:** `exile_core.event.GiantTrees.grown(level, base, footRadius, width, height)` records any giant
   tree a mod grows, from world generation or a sapling. Default call; tune the rate in playtest.

## More to find in the Welkin: sixteen structures (#1635, #1672; 2026-12-02)

Ian, 2 Dec: "We need more structure options please", then "We need at least a dozen options". Calls made with
defaults (design: `docs/welkin.md`, "What stands on the islands" and "Summits"):

1. **Thirteen new, sixteen in all.** Major islands draw one of six buildings: lookout aerie, fallen aerie, pegasus
   mews, glasshouse, airship wreck, Aether gate. Sky lakes get a boathouse or a drowned dome. Islets level enough get
   a plank bridge. Three minor islands in ten get a climbers' scaffold. Summits draw one of six: cairn, storm-watch,
   signal beacon, eyrie, trig station, last camp.
2. **One verb each, from systems we have:** keep watch, search, tame (Mythology's pegasi), gather, salvage (Create and
   Aeronautics parts), mend (the Aether's portal, which lights only in the Welkin), fish (Tide's tackle), dive, cross,
   climb, summit, call, signal (vanilla's signal fire), rob (Alex's Mobs' eagles), chart (Charting, as the survey
   note), recover. No new items, blocks or mechanics; six small loot tables.
3. **The sky chest on every building**, so Terraria's rule holds whatever stands on a major island. Sky lakes, bare
   until now, hold one too.
4. **The storm-watch keeps first claim** on summits (weight 6 of 17); a kind whose summit test fails passes the summit
   to the next, so the Orrery's posts stay common on broad summits and no summit is left bare.
5. **The last camp stands only at 600 and up**, in the thin air that is its story.
6. **The trig station charts as the survey post does**: the same verb on the summits, accepted rather than merged.
7. **Not taken:** a mooring mast (no mechanic to moor), a summit shrine (the wayside shrine's job), placing Create's
   kinetic blocks in world generation (the wreck's propeller is a casing and fences). A climbers' refuge stays out (1
   Dec: any built room is the refuge).
8. **Old islands keep their aerie** (the plan is saved whole); the new kinds appear in chunks generated from now on.
   Not yet seen in a client: #1635 (islands) and #1672 (summits).

## Wheelbarrows and carts in towns (2026-12-02)

Ian, 2 Dec: "add basic vehicles like carts and wheelbarrows please, especially in towns". Calls made with defaults
(`families/vehicles.md` § Wheelbarrows and town yards):

1. **The wheelbarrow is a vehicle, not a block**, on AstikorCarts' drawn-vehicle physics (one mod per job: Astikor
   already draws the carts), pushed ahead rather than pulled. Act 0, Construction 1, one wheel; eleven woods on one item.
2. **Its one verb is the tip**: it takes blocks, which chests refuse, and sneak-use at a stockpile shelves the load onto
   the piles and into their chests. The hand cart hauls more; only the barrow unloads itself.
3. **Nearby storage is an entity tag** (`#exile_core:mobile_storage`), so new carts join by data.
4. **Towns park a yard per tier, once**: 1 barrow and 1 hand cart in a hamlet up to 4, 2, 2 supply carts and an animal
   cart in a city, in the local wood, out of players' sight. Finite (rule 5): never refilled, a taken cart is gone.
5. **Six trades wheel barrows to work** (farmer, gardener, mason, miner, builder, woodcutter), from data
   (`workplaces` `"vehicle"`). The barrows carry nothing, so a yard is never a free load of goods.
6. **Not taken now:** townsfolk drawing hand and supply carts (#1859), a taken yard cart counting as theft (#1860),
   and cutting Meadow's static wheelbarrow block (#1861; its generated files were open in another session). Not yet
   seen in a client: #1858.

## Bench shelves (#1862, 2026-12-02)

Ian, 2 Dec: "Things like the workbench should have storage space underneath and show items on their shelves". Calls
made with defaults:

1. **Every grid bench has one**: the workbench, engineering bench, grand assembly table and Arcana bench share one
   model (`grid_bench`) and so one shelf. The crafting stump and the prep table have no room under a top: none.
2. **Six places, a crate's worth** (storage is a premium): three at the front of the bottom board and three on a new
   step behind it, so the back row shows over the front. Each place holds one stack, standing upright where it lies,
   with a copy or two behind it as it fills.
3. **The chest rule holds** (Ian, 2 Dec, asked whether a bench's shelf should take planks and logs: "Keep items
   only"): items only, blocks go to stockpiles. The benches join `#exile_core:items_only`, so nearby storage and
   stockpile counts read the shelf.
4. **Used by pointing, no screen** (#1838): under the top, on any side, is the shelf: what you hold goes on the place
   you point at, an empty hand takes the nearest stack. The top and its edge stay the grid's (work the recipe, open
   the rack); the outline shows which part you point at.
5. **The rack reads the bench's own shelf first**, after your inventory; hoppers and funnels reach it as any container.
6. **Reusable**: `storage/Shelf` and `storage/Places` (hand put and take, now shared with the ammo stores). Other
   tables with room underneath can take one: #1863. Not yet seen in a client: #1862.

## The Wake Road, its ruins and a spent geode (#1846, 2026-12-02)

Ian, 2 Dec: "orient a variety of ruins on cart friendly arrangements on the descent from the sunken foundry too, and
ideally an open facing geode of depleted resonance crystal", on the surface route from the Wake Hall. Calls made with
defaults:

1. **Cart friendly means AstikorCarts can take it.** The road runs 50 blocks straight on south from the library's apron:
   paving 3 wide with a verge each side, never more than a slab's step a block (`exile-rules` `CartWay`), cut into the
   land and built up over it half and half, so it neither tunnels nor stands on a causeway. Headroom under the arch is
   4.5 blocks. *Changed 2026-12-03 (Ian: "actually use the cart ramps (4 long x 1 down for gradients rather than
   stairs)"): the road is level between gradients and every gradient is an Exile Ramps cart ramp, four rows to a
   block, across the paving in the order's cobble stairs (`CartWay.ramped`, which picks the levels nearest the land,
   cut and fill alike). No ramp lies on the arch's row or beside a ruin's middle, so the pads stay level with it.
   Frontier now requires Exile Ramps.* *Changed 2026-12-04 (Ian: "The ramp from the sunken foundry should match up
   with the terrain; so it's not absurdly low"): holding the road level at each ruin's fixed rows left room for only
   seven ramps in fifty rows, so on rising land it ran far below it. The road is laid to the land first, with only the
   arch's row held level (up to twelve ramps), and each ruin then moves up to six rows to the nearest place the road
   already runs level (`CartWay.nearestLevel`); only a ruin that finds none holds the road level at its own rows.*
2. **Ruins stand beside the road, never on it**, on pads level with it and open to it: four, dealt by the world's seed
   from a waystation, a cart shed, a wayside shrine and a colonnade, with an arch over the road. They are dressing:
   one barrel each in the waystation and the shed, no loot tables, no work stations (the Wake Hall hands out no step
   of the progression).
3. **Depleted Resonance crystal is scenery.** `exile_frontier:depleted_resonance_crystal` and
   `depleted_resonance_cluster` mine to themselves and do nothing else: Resonance is the pack's one blue-white glow,
   and this crystal has given all of it up (slate `spent_resonance` ramp, no glow). The geode is open on the side
   facing the road: basalt, calcite, crystal, with clusters on the lining. *Changed 2026-12-03 (Ian: "the geode in
   the grove should be sunk into the ground"): sunk to its middle, so its shell rises about five blocks over the pad
   and its hollow dips two below it.*
4. **Earthworks are shared.** Banks and cuts beside the road and round the pads follow the land on a slope of a block
   a block (`Earthworks`, used by the Wake Hall's ground too).
5. New worlds only, as for the Wake Hall: a Foundry that stands isn't rebuilt.

## Structure motifs become real decor (#1864, 2026-12-02)

Ian, 2 Dec, of a tavern loft railed with open spruce trapdoors: "Motifs like this in all structures should use actual
decorative blocks. Trapdoors, rails, etc. which are frequently used for alternate aesthetic purposes - should be
reconfigured to the decorative blocks." Calls made with defaults (detail: `docs/worldgen.md`, "Structure motifs"):

1. **Every structure, as placed, no template edited**: one hook after each piece's own processors (the log strap's,
   now general), so other mods' jars stay as shipped (#602's "swap by processor").
2. **Five motifs, the clear ones**, picked from a scan of 3,064 templates: open trapdoor over a drop becomes Macaw's
   balcony rail, flat beside a window Macaw's shutter, a capped fence post Handcrafted's table, stairs with arms
   Handcrafted's chair or couch, a rail on a log the log strap. Targets are what the decor dedup kept (Handcrafted
   over Macaw's for seats and tables; Macaw's shutter as its group's base; the balcony, not the stair railing, since
   it rails a floor's edge).
3. **Same wood or nothing**: the piece is the source's own wood (Every Compat's copy for a modded wood); a block with
   no wooden piece (iron and copper trapdoors, stone stairs) keeps its look.
4. **Ambiguous uses stay** (panelling, awnings, ceiling trapdoors, armless stair chairs, piece-edge railings) until
   each gets its own call: #1865.
5. **A config off switch per motif** (`exile_wilderness-motifs.toml`), since no boot has looked at them yet.

## Trapdoor floors become slabs of their wood (#1987, 2026-12-03)

Ian, 3 Dec, of a spruce walkway of shut trapdoors over a mossy hall: "you're also using trapdoors as a motif here
that's not appropriate". Calls made with defaults (detail: `docs/worldgen.md`, "Structure motifs"):

1. **A sixth motif, `floor`**: shut trapdoors laid as a floor become slabs of their wood (Every Compat's for a modded
   wood), not planks throughout, so the walking surface keeps its height: a top slab for a top-half trapdoor; a
   bottom-half one sinks into the block below (a top slab over air, planks in a floor it covered).
2. **A floor is two-dimensional or a free bridge**: a group with a 2×2 square and more than four trapdoors, or a
   straight row of 3+ over a drop with nothing solid beside it. Hatches (four or fewer, or over a ladder or stair) stay
   trapdoors; lone rows beside a wall (shelves, awnings) and ceilings stay with #1865.
3. **Motifs run in turn over the whole piece**, so seats and tables claim their trapdoors before floors look.

## Removed blocks out of structures (#1866, 2026-12-02)

Ian, 2 Dec, after the trapdoor railings (#1864): "Furnaces and crafting benches as well (and other blocks we've removed
as well) should not appear in structures either and be more finetuned." Calls made with defaults (detail:
`docs/structure-rewrites.md`):

1. **Every structure, as placed, no template edited**: one more hook after each piece's processors, run before the
   decor motifs so they read the pack's blocks. This overrides vanilla-rework s1's "furnaces already placed in villages
   and ruins stay as job-site decor" and the merge notes that let Goety's buildings keep their pine.
2. **Cut and merged blocks become the ledger's replacement**, one for one, generated from the ledger (1,543 swaps, 61
   seen in templates). Kept out: blocks that work where they stand (temple-trap pistons, dispensers, observers;
   spawners; jigsaws; infested stone) and replacements that would break the spot (a sack's or knapsack's loot, a
   cannon as its mount). The traps stay working until traps of pack parts exist: swapped for Create parts they
   stopped firing, and Ian had them restored (2 Dec: "Restore working traps"; #1870, #1878).
3. **"Fine-tuned" means the building picks the station.** A crafting table is the stump of the building's own wood; a
   furnace in a smithy (anvil, grindstone, smithing table or lava within 4) is the Blast Furnace hearth, in any other
   room a Candlelight stove of the stone around it, or Farmer's Delight's stove in a plank house; a blast furnace is
   the hearth; a brewing stand the alchemy bench; cauldrons the Exile cauldron.
4. **Found stations are found loot** (soft gates): a village kitchen's stove (Act 1) or a smithy's hearth (Act 1) may
   come early, as vanilla villages' smithing tables did. Not seen in a game yet; code-built pieces wait: #1868.

## Sneak-use verbs win over Carry On ([#1867](https://github.com/cybersicilian/exilecraft/issues/1867), 2026-12-02)

Ian, 2 Dec: "I can't cycle through knapping options because it picks it up to move. I assume this will be the case
with pottery etc." Carry On lifts any block entity on sneak + use with both hands empty, and it saw the click first.
Calls made with defaults:

1. **A block's own sneak-use wins.** A block whose sneak-use is a verb of its own goes in the block tag
   `exile:sneak_use`, and Carry On never lifts it. Each mod lists its own blocks there. Core adds the tag to Carry
   On's own `carryon:block_blacklist`, so this needs no code and no config edit.
2. **In the tag now:** the knapping surface, carving, forge workpiece, assembly and gunsmith's vise (Tinkers); clay
   being formed, the crucible, both cauldrons and the chemist's bench (Core). The crucible and the workpiece lose
   nothing, since their own sneak-use is already a lift (the crucible's keeps the metal, to pour). The cauldrons were
   `exile:carry/medium` and can't be carried now: tipping out a brew matters more.
3. **Storage stays carryable** (Ian, 2 Dec, [#1871](https://github.com/cybersicilian/exilecraft/issues/1871): "Keep carrying"). Jars, crocks and racks had a
   sneak verb too, so each moved to a gesture Carry On doesn't use. A jar shows its fill dial (what it holds) on
   every put and take, so it needs no peek. A rack's row opens from an empty place, as before. A brew shelf takes
   one bottle a use, and a second take of the same place within 10 ticks (a double use, or use held down) takes the
   rest of it.

## The Welkin's cloud layer replaces the banks; the seam is see-through ([#1887](https://github.com/cybersicilian/exilecraft/issues/1887), 2026-12-02)

Ian, 2 Dec, on seeing the Welkin: "The top of tall mountains have a cloud skybox around them - I would ideally
actually like it to be the immersive portals type dimension". Offered a card (one tall overworld, recommended; or a
see-through seam drawing the Welkin over the overworld), he answered Other: "Just have a robust cloud layer, with a
see-through seam occluded by clouds". Read as: the Welkin stays a dimension (call 1 of "The Welkin" holds); the cloud
banks give way to one layer over the whole world; inside it you see through the crossing, and the cloud hides only
where each world stops. This supersedes call 4 of "The Welkin" (banks, whiteout, cross at 280 and 272). Calls made
with defaults (`docs/welkin.md` § The cloud layer):

1. **One layer over the whole sky.** The underside at 256, broken over the lowlands (about two thirds cloud, a quarter
   open, drifting east) so the sun and the local sky still show; closed over and round every mountain that reaches it,
   far enough that no line of sight from under it reaches the overworld's top (0.8 of the render distance plus a
   chunk). Options were a solid layer everywhere (the lowlands always overcast, the sun never seen) and a layer only
   over the ranges (the banks' look again, with softer edges).
2. **Inside the cloud you see 18 blocks**, never a whiteout, and the fog always ends short of where either world
   stops. No far-side rendering: Exile Portals' window renderer (#1572) is not needed for this seam.
3. **The crossing moves to the middle of the shared band**: up at 293, down below 290, both inside the cloud and under
   the sea's top, so the same slope is around you on both sides. The Welkin's floor stays at 272, so no world needs
   regenerating for it.
4. **Each face is seen only from its side.** The layer is broken from below and closed from above (the sea at 296), and
   each sheet fades over 6 blocks as you rise into or out of the cloud.
5. **Follow-up:** the two copies of the band (272 to 320) may differ in surface and decoration, now visible at the
   crossing (#1888).

## The Foundry, vibrant at every level (#1198; 2026-12-02)

Ian, 2 Dec: "I would also like the sunken foundry to feel more vibrant at every level". On 1 Dec he had said the top
should read as a dungeon, lit in pools by candles and cold flame with dark between (`FoundryBuilder`). Four research
lanes read each level as built, the pack's kept blocks and critters, the lore per level and the texture pipeline.
Calls made with defaults; the look (2) and the light (1) went to Ian on one card:

1. **Pools stay, and each pool gets a colour and a reason.** The dark between them stays on the top levels (the Wake
   Hall, the stair, the Archive, the prison). Vibrancy comes from what the light falls on (glazed tile, bronze, copper,
   growth), from what lives and moves there, and, below the Keeper, from the working Foundry being lit as it worked.
2. **The bell foundry is the Foundry's look.** The order cast the survey bells "tuned to the Foundry's note"
   (`docs/lore/history.md`), and Acts 4-5 are "blackened iron, cobalt blue, molten orange; foundry soot". Foundry stone
   is soot-black bellstone with cobalt-glazed tiles, bronze bands on its pillars and a bell carved on its chiseled face;
   forge stone is rust firebrick with ember seams, its chiseled face a bell being cast. Drawn from ChatGPT drafts
   (`tools/textures/foundry_drafts/`, concept art in `docs/art/foundry-theme/`) and fitted to 16 px by
   `tools/textures/designs_foundry.py`; the shingles and the chiseled bell are hand-drawn, since the fit lost their
   shapes. Bell metal is the pack's one `bellbronze` ramp (the Tolling Ring's), not a second. The glow set is
   unchanged (nine forge members, no Foundry stone), so no model changes.
3. **One identity a level**: a colour pair, a light, a living thing, a motion.
   - **Wake Hall, frost and fern.** Cold pod light on verdigris and moss; spore blossoms drift where the barrow's roots
     came through the roof, and the tended pod's azalea is in flower.
   - **The stair, wet to dry.** Vines hang down the damp top of the well; below it, soot. Light stays in pools.
   - **The Archive, cobalt and candle.** A cobalt-glazed runner down the nave between cut-stone kerbs, under the candle
     pools; the floors' tiles are cobalt too.
   - **The Keeper's Hall, the forge heart.** A course of cobalt tile round the walls at eye height (the Keeper's maker's
     band); three cracked bells on the beams, the score's three-note bell motif; a casting ladle of molten metal on
     each casting basin's chain; bell moulds cooling by the ingot stacks; steam from fires under grates beside the
     quench basins.
   - **The prison, iron and tallow.** Cobalt tile floors; a tallow candle pool in a corner of each room that has no lamp
     (the warders kept lamps only where they worked).
   - **The first forge layer, the pouring floor.** Ember vents behind copper grates along every room's walls, lava
     runnels under grates down its corridors' middles, a bell mould cooling in a corner of each room, and ladles hung
     in its smithies.
   - **The second forge layer, the cistern.** Water pours from bronze spouts in the walls into floor drains (the feed
     for the Keeper's sluices), moss creeps over the wet floor, vents are sparser; soul lanterns stay.
   - **The deep, let in.** One Resonance vent (sea light behind an oxidized grate) a room, where the Resonance was let
     in, and the deep's growth (Undergarden fungus and mogmoss) creeping up the floors.
   - **The Descent and the landing** are unchanged: already the one full blue-white room and the warm copper beacon.
4. **Glow means something holds.** Blue-white only where Resonance is (the pods, the deep's vents, the Descent); heat is
   ember; soul fire is the order's cold flame ("a different blue", `docs/worldgen.md`). Nothing new glows otherwise.
5. **Life is placed, since nothing spawns on Foundry stone.** Plants are set by the builder. A few harmless dwellers are
   topped up near players beside the guardians, out of sight: `foundry_spawns/<level>.json` takes an optional
   `dwellers` list, at most three about a player. Above the Keeper bats and cockroaches; below it bats, fire salamanders
   and newts. Every one has a bestiary page.
6. **Lean: no new mechanic or menu, and three modelled pieces.** Ian, mid-work: "feel free to add 3D models and such to
   flesh it out". Three blocks, each the thing it stands for, drawn with the working-block kit (#1838;
   `tools/textures/works_foundry.py`, Java in `FoundryWorks`): a **bell mould** (a loam cope bound in iron, its pouring
   cup still glowing), a **casting ladle** (iron, full of molten metal, hung on a chain as a lantern hangs) and a
   **bell spout** (bronze, set in a wall; fill it with water and it pours, as any waterlogged block spills where its
   shape is open). Scenery: each mines to itself for building, like the depleted Resonance crystal; the molten metal
   glows because it is hot. Left for later: the Keeper's Hall going cold when the Keeper falls ("the Foundry's heart
   is cold", [#1893](https://github.com/cybersicilian/exilecraft/issues/1893)), a Create water wheel turning in the
   cistern ([#1894](https://github.com/cybersicilian/exilecraft/issues/1894)), and the lore's contradictions about the
   Foundry found on the way ([#1892](https://github.com/cybersicilian/exilecraft/issues/1892)). Not yet seen in a
   client: [#1891](https://github.com/cybersicilian/exilecraft/issues/1891).
7. New worlds only, as for the dungeon itself: a Foundry that stands isn't rebuilt. The new textures show in old worlds.
8. **Molten metal and the automata.** Ian, after the pass: "Can we add some of the molten fluid and create
   animatronics?" Molten bell-bronze (Exile Tinkers' `molten_bellbronze`; lava where Exile Tinkers isn't installed)
   replaces lava as the Foundry's metal: the Keeper's Hall's channels, open casting pits along its south side, the
   pouring floor's runnels. Two automata on Exile Core's moving-part kit (#1838), run by the clock so every client sees
   the same motion and the server sends none (`FoundryWorksEntity`, `FoundryWorksClient`):
   - the **casting ladle**, over a pit of molten metal three blocks below it, tips on its bail every half minute, each
     on its own time, and pours a glowing stream into the pit; elsewhere it only hangs;
   - the **bell jack**, a bronze founder on a wall bracket after the jacks of old church clocks, swings his hammer and
     strikes his bell once for each hour of the day (a vanilla bell, heard; a stopped clock stays quiet). Jacks hang over
     the Wake Hall's door, the Archive's south door and the Keeper's Hall's shops, so the Foundry tells the time.

## Grove of Einhar: the Foundry's surroundings as a privileged place (2026-12-02)

Ian: "The area around the Sunken Foundry should have some lore and world design to really build it up, and it should
be it's own privileged location - "Grove of Einhar"". Design and lore: [docs/grove-of-einhar.md](../grove-of-einhar.md).
Defaults taken (README rule 10). Ian kept both of his (1 and 7) on 2 Dec: "Keep both".

1. **Who Einhar is** (*Ian's*, kept): the order's last woodward, who kept the coppice that fed the bell furnaces charcoal and
   planted oaks for bell frames not yet cast; buried under his first oak in the autumn of year 59, the wood named for
   him. *Changed 2026-12-03 (Ian, by card): the grave is empty. He went below, and Kaplan serves him (the Kaplan
   section below).* Chosen because a bell foundry runs on charcoal, the Wake Road already reads as a cart road, and it gives the
   Wake Hall's grass-and-trees door (#213) an in-world reason: he left the near cant uncut for whoever came out.
2. **"Privileged" means a fixed, authored place that outranks the generated geography**: name held in the register,
   shown where the region would be on the location tag, recorded and credited like a region, no Exploration XP (every
   character wakes there), its own biome over its land. General data (`geography/privileged.json`), so the Rising or a
   capital can be listed the same way. It doesn't (yet) keep realms' baronies or the history's houses out: the
   generated region still exists under it.
3. **Radius 64 blocks** (*Ian's*, 2026-12-03: "The Grove of Einhar should only really be a 64 block radius"; it was
   192). It holds the hall, the library, the Wake Grove's pad and all five pieces (the colliers' hearth moved in from
   58 to 52 blocks south so its ring ends inside); the Wake Road runs on out of it. Well inside the 300 the globe lifts
   to land round the Foundry, so it is land nearly everywhere; the Wake ring goes on round it to 1,200.
4. **Its own biome, palette-only** (`exile_wilderness:grove_of_einhar`), the Hazel Coppice's kin: stools thicker,
   standards of oak, chestnut and birch, apple oaks. Mountains, rivers, beaches and caves inside keep their own. Ferns
   were left out: vanilla's fern patch would close a feature-order cycle with the taigas.
5. **Lean pieces, each with one job**, by the road in the chunks the Foundry already loads: Einhar's Oak (orients),
   the grave (says who), the lodge (holds the first lore book, which also earns Landfall's hidden Lore step), the
   colliers' hearth (two finite charcoal piles; Landfall's Charcoal still needs a pit placed), the name stone. No new
   block, mechanic or menu.
6. **The Chronicle carries the burial** as a canon line on a fixed day (`record_einhar_buried`), drawn from no dice, so
   every seed's generated history is unchanged.
7. **No sanctuary** (*Ian's*, kept): hostile mobs spawn in the Grove as anywhere in the Wake; the first nights stay as they
   were.
8. New worlds only, as for the Foundry: an existing world keeps its centre (the name and tag work there at once, the
   biome only in chunks not yet generated).
9. **Leaving it plays a scene, once** (*Ian's*, 2026-12-03: "When a player leaves the Grove of Einhar for the first
   time, they should get a cutscene as they step into a new world with some sort of reflection on a beginning").
   `exile_frontier:grove_leaving`, 12.5 s: the camera rises from over the player's shoulder, looking away from the
   Foundry, until the land ahead opens, the order's bell sounds, and two lines stand in the letterbox: "Every wood
   begins with one tree." (under it "Beyond the Grove of Einhar"), then Einhar's own "Somebody has to plant it."
   ("Einhar's Tally"). It waits for a safe moment like every scene and plays once per player (`"seen": 0`). General:
   any privileged place may name a `leaving` scene. Defaults taken: the lines (Einhar's tally holds the second), and
   that this is the one scene allowed words beyond a name (Ian asked for a reflection; docs/score-and-scenes.md's
   "no narration" rule otherwise stands).

## The electron tube has an Act 2 road: glass, copper wire, an iron sheet ([#1896](https://github.com/cybersicilian/exilecraft/issues/1896), 2026-12-03)

1. **Glass pane over copper wire over an iron sheet** makes an electron tube at the Workbench (Engineering 10, Act 2, as
   the ledger already paced the tube): `datapacks/exile-progression/data/create/recipe/crafting/materials/electron_tube_from_glass.json`.
   Every part is made by Act 1 (copper wire from the rolling mill, sheets from the press).
2. **Why:** the tube's only recipe took polished rose quartz, which the ledger paces to Act 4 at Engineering 22, so three
   required Wayfinder steps could not be made in their act: Act 2's Precision Mechanism (its deployers), Mechanical Arm
   and Act 3's Computer. Precision Mechanism roots Act 2's Create strand, so making those nodes optional would have
   emptied the act.
3. **Rose quartz keeps its role** (Quick Cast spell gem, Act 4, [gems.md](gems.md)); Create's rose-quartz tube recipe
   stays as a second road for whoever has it. A vacuum tube is glass round a metal filament, so the new road reads true.
4. **Not changed:** the deployer and the mechanical crafter keep their ledger acts, so Act 1's crushing and concrete stay
   optional (the rest of #1896).

## Toll posts: the realms' law on the roads, in play ([#1914](https://github.com/cybersicilian/exilecraft/issues/1914), 2026-12-03)

1. **The realms raise the posts; players don't craft them.** A post stands where a town road (a Commons link's route)
   crosses from one realm into another, at the crossing nearest the route's middle, on the road surface. It has no recipe
   and no drop; a broken one is raised again a day later. A post is the realm's, as a town's market is the town's.
2. **One post serves both ways.** Its board shows, on each face, the arms of the realm you enter going that way and the
   share; the boom's side you stand on says which way you go (`TollPost.heading`).
3. **The toll is the law's share of what you carry, priced in the realm ahead,** and kept by the nearest town of that
   realm: the same share and the same keeper as the towns' own trade, so a player hauling across a border meets the same
   price gap merchants do. Only commodities count; empty-handed travellers pass free. A paid pass lasts 30 seconds.
4. **Walking up pays; using the post pays from beside it.** One rule each, no menu. Short of coin, the post asks for a
   coin (`Cue.want`) and the boom stays down.
5. **Going round is allowed and costs nothing yet.** Being caught smuggling (heat and standing in the entered realm) is the
   crime work's, by its witness rule: [#1939](https://github.com/cybersicilian/exilecraft/issues/1939).
6. **Goods in closed packs, carts and contraptions aren't counted yet** ([#1940](https://github.com/cybersicilian/exilecraft/issues/1940)).
7. **A shut road shows itself:** the boom chained with crossed planks under it, the coin on the board struck through. It
   never lifts and townsfolk path round it. Walkers and townsfolk lift an open boom; beasts don't.
8. **Merchants obey the same law:** never a shut road, a toll weighed against the gain, paid to the buyer town's market
   on selling.

## Kaplan, Lieutenant of Einhar, and his keep in the Core ([#1942](https://github.com/cybersicilian/exilecraft/issues/1942), 2026-12-03)

Ian: "The final boss that you fight in the Core is Kaplan, Lieutenant of Einhar. There should be a massive, imposing, Bowser-esque arena in the core." Plan: [docs/bosses/23-kaplan.md](../bosses/23-kaplan.md). Defaults taken (README rule 10); Ian settled
calls 5 to 7 by card the same day.

1. **Kaplan is the Core's final boss** (*Ian's*).
2. **His keep stands at the Core's centre** (0, 0), the world's heart under the Foundry's axis, facing south toward the
   Rising. It is one structure (`exile_wilderness:kaplans_keep`), cut into a piece per chunk, on a plinth in a cavern
   that the terrain itself carves and raises (`exile_wilderness:hollow`), so the cavern costs no block writes. New Core
   chunks only.
3. **Bowser-esque, in the pack's own terms:** a keep over lava at the end of a long causeway, colossi of its lord,
   spiked battlements, lavafalls and fire cages, and a bridge he can be dropped through. No Mario names, shapes or
   mechanics: the bridge is oak bays held by keys, and the group breaks the keys.
4. **Verb: drop the floor under him.** A bay with no key falls, and any lens can break a key. Checked against the Drill
   Abbot, the Keeper and the arena-device count (bosses README, "Checked and left alone").
5. **Einhar's grave is empty** (*Ian's*, by card, over the recommended "Einhar stays buried"). The woodward went below
   after his colliers, and Kaplan, his under-woodward and collier-master, serves him still. The order's burial line
   stands as what the order wrote. The grave was never given remains, so nothing in Act 0 contradicts it, and Act 10
   shows it. The throne in the keep is Einhar's: Kaplan stands before it and never sits. Where Einhar is now stays
   open. This changes the Grove's call 1 below.
6. **His place on the ladder** (*Ian's*, by card): a fifth Act 10 front beside the Reaches, optional to the Hollow
   Star, level 95.
7. **Repeat fights** (*Ian's*, by card): the fire relights seven days after a kill.
8. **Vanilla blocks only** for the keep: blackstone, basalt, magma and firelight, with oak for the Span and the throne
   (bell-frame oak from the Grove).

## The law above a town: courts, warrants, the dungeon, bounty hunters (#1427, 2026-12-03)

Ian: "do we have a GTA style crime system for settlements and parent settlements? also I suppose that there needs to be
a jail / dungeon as well". Settled by default, with the rules in [docs/crime/realm.md](../crime/realm.md):

1. **A court is a realm holding over the town:** its barony, the barony's liege, the crown, read from the realms'
   records through one Commons hook (`law/Courts`). No new map, no separate realm charter.
2. **Heat reaches the courts by halves** (lord ½, liege ¼, crown ⅛). Only serious crime crosses a barony; the watch acts
   on the hotter of a town's own heat and its courts' warrants, and settling in any of a court's towns clears its warrant.
3. **Stars, GTA style, on the location banner:** five, red for how wanted you are where you stand. Icons, no words.
4. **The dungeon is dug under the court's seat town** the first time it is needed, from vanilla blocks: no structure
   file, no new block. Outlaws and sentences of four minutes or more go there, for half again the town's time (three to
   fifteen minutes). Breaking out raises the court's warrant by the whole break-out heat.
5. **Bounty hunters ride only for a court's outlaw on open land**, one band at a time, one to four hunters by heat. A
   killing blow from one takes you alive to the dungeon; killing one adds 5 to the warrant; giving up is using one.
   Creative and spectating players aren't hunted.
6. **Locks keep people out, not machines** (#1449 item 3): a hopper or pipe under a locked chest still drains it. A lock is
   the law's answer to a person's hand; automation is the owner's own business.

## Kaplan, Lieutenant of Einhar, and his keep in the Core ([#1942](https://github.com/cybersicilian/exilecraft/issues/1942), 2026-12-03)

Ian: "The final boss that you fight in the Core is Kaplan, Lieutenant of Einhar. There should be a massive, imposing, Bowser-esque arena in the core." Plan: [docs/bosses/23-kaplan.md](../bosses/23-kaplan.md). Defaults taken (README rule 10); Ian settled
calls 5 to 7 by card the same day.

1. **Kaplan is the Core's final boss** (*Ian's*).
2. **His keep stands at the Core's centre** (0, 0), the world's heart under the Foundry's axis, facing south toward the
   Rising. It is one structure (`exile_wilderness:kaplans_keep`), cut into a piece per chunk, on a plinth in a cavern
   that the terrain itself carves and raises (`exile_wilderness:hollow`), so the cavern costs no block writes. New Core
   chunks only.
3. **Bowser-esque, in the pack's own terms:** a keep over lava at the end of a long causeway, colossi of its lord,
   spiked battlements, lavafalls and fire cages, and a bridge he can be dropped through. No Mario names, shapes or
   mechanics: the bridge is oak bays held by keys, and the group breaks the keys.
4. **Verb: drop the floor under him.** A bay with no key falls, and any lens can break a key. Checked against the Drill
   Abbot, the Keeper and the arena-device count (bosses README, "Checked and left alone").
5. **Einhar's grave is empty** (*Ian's*, by card, over the recommended "Einhar stays buried"). The woodward went below
   after his colliers, and Kaplan, his under-woodward and collier-master, serves him still. The order's burial line
   stands as what the order wrote. The grave was never given remains, so nothing in Act 0 contradicts it, and Act 10
   shows it. The throne in the keep is Einhar's: Kaplan stands before it and never sits. Where Einhar is now stays
   open. This changes the Grove's call 1 below.
6. **His place on the ladder** (*Ian's*, by card): a fifth Act 10 front beside the Reaches, optional to the Hollow
   Star, level 95.
7. **Repeat fights** (*Ian's*, by card): the fire relights seven days after a kill.
8. **Vanilla blocks only** for the keep: blackstone, basalt, magma and firelight, with oak for the Span and the throne
   (bell-frame oak from the Grove).
9. **Massive, in four phases, many things at once** (Ian, the same day: "Kaplan should be a multi-phase, complex,
   detailed, intricate boss to fight. He should be massive and challenge many things at once"). Defaults taken in the
   plan's redraw, the exception to lean that boss fights are:
   - **38 blocks tall, as big as his colossi** (*Ian's*: offered 24, which fit the keep as built, or his statues' size,
     he kept 24 and then chose the statues'). 20 across the shoulders, a 32-block axe. The keep is widened for him: the
     Span is 31 wide (`KeepPlan.SPAN_HALF` 15, seven bearers), leaving a 5-block gap between his feet and 8 blocks of
     deck beside each, and the fire cages hang at his hood (y 34, over the side gaps at x ±20). The hall's walls stay
     56, above his hood. The throne (seat 9, back 30) is now smaller than he is: he has outgrown his master's seat and
     still kneels to it.
   - **Four phases and the Last Fall**, lines at 75, 50, 25 and 0, 12 to 14 minutes. Only a Fall crosses a line.
   - **Three actors at once:** the Axe (and his stance), the Hand (free from phase 2) and the Clamp each hold one tell
     slot, with its own colour, sound and shape, and the AttackDirector caps any one player at two landings in 30
     ticks. The smoke's colour is the phase.
   - **The verb per foot:** a bay falling under one foot brings him low (a damage window, head on the deck); under both
     feet (planted, or the second bay while he is low) he Falls.
   - **The Bailey is a second front:** stokers carry charcoal from its four clamps and Flare him; a runner can break
     the clamps' hearts (open question 2). Peggers re-peg keys from the Pit Gate, and from the donjon from phase 3.
   - **Einhar's throne works on him:** a player on the dais is a trespasser and turns him; in phase 4 he kneels to it
     (the Summons), and nothing answers but the keep's chains.
   - **His rig is built at 19 blocks and drawn at scale 2** with the pipeline's 2x skin, so texels stay 1/16 block.
   Model: [#2067](https://github.com/cybersicilian/exilecraft/issues/2067).

## Realm roads: a realm's towns joined, feeding the capital above ([#1948](https://github.com/cybersicilian/exilecraft/issues/1948), 2026-12-03)

Ian: "Settlements in the same realm should be generally connected to each other, feeding in to the capital of the parent."

1. **A tree to the capital, not a web or spokes** (*Ian's* rule; the shape is a default). In each group (a barony's
   towns, a duchy's baronies, a kingdom's duchies) every member feeds the member nearer the capital that is cheapest
   to reach, counting half of how far that one still is from the capital (`FeederTree.LEAN` = 0.5). Neighbours join
   each other and one road runs on; a town out on its own goes straight in. One road fewer than towns, per realm.
2. **A realm road opens at any length and carries the whole way once it is a road.** Reach still limits trails, and
   still decides links between towns of two realms and towns on unheld land, so toll posts keep their crossings.
3. **The town nearer the capital builds it,** from its end, out of its own stone, like any road. The weaker town still
   limits the kind: a hamlet's realm road stays a trail until it grows to a village.
4. **The capital in play** is the holding's most-peopled town on its seat's land, else the capital of the vassal holding
   the seat, else its most-peopled town or vassal capital. A town is in the barony whose land it stands on.
5. **Roads follow the lieges.** The tree is read each day from the records; a realm road the realm stops wanting is
   dropped only if nothing was ever done on it (no road begun, no tab) and reach can't keep it.
6. **The history lays them too** ([#1949](https://github.com/cybersicilian/exilecraft/issues/1949)): step 14 runs the same
   tree over lands (hops on land, no sea lanes), a road or bridge site at every crossing on the way, built by the
   crossing's barony's people, else the realm's; old roads stay when lieges change.
7. **No road over open sea; boats carry it** ([#1950](https://github.com/cybersicilian/exilecraft/issues/1950); the
   numbers are defaults). Each link's route is read for open sea when it is planned (`RoutePlanner.crossesSea`): more
   than 48 blocks of water at a stretch, wider than a plank bridge spans a river. Such a link is a sea lane: builders
   stop, nothing is paved, and boats (`Kind.RIVER`) carry it from the day both towns could lay a road. A sea lane needs
   no dock, since no town reports one yet and a boat puts in at any shore; rivers still need docks. The feeder tree
   still counts the lane, so an island town stays joined. A road a player charts across the water is a road.
8. **Travellers row across** ([#1968](https://github.com/cybersicilian/exilecraft/issues/1968); the numbers are
   defaults). A walker shown near a player that reaches water with water 8 blocks on along its route puts a plain
   spruce boat in, rows the route at about a walker's pace and a half, and steps ashore where land is 3 blocks ahead.
   The boat goes when it lands or when the walker goes; one saved with a chunk is refused on load. Water narrower
   than about 8 blocks is still waded; wider rivers and lakes are rowed too. No new item or model.

## Commanding: the Command Post's skill ([#1951](https://github.com/cybersicilian/exilecraft/issues/1951), 2026-12-03)

Ian: "we should have a Commanding skill that affects Command Post, etc." The design is in
[skills-niche-10.md](skills-niche-10.md).

1. **One verb: directing units from the post.** The skill follows a unit's standing order to the player who gave it
   (`Order.by`), so it applies after they step off the post. Watchkeeping keeps the watch and the bell line, Coaching
   covers allies fighting beside you, and Middle Management covers paid station hands.
2. **Three things train it** (*Ian's* pick by card, 2026-12-03): hostiles felled by units under your orders (more for
   raiders), blocks raised from plans you drew, and battles you see out at the post (more for more felled). A bell
   rung for nothing, hired work and livestock train nothing.
3. **Hard locks come only from its unlocks** (soft-gates rule). Everything the post did before stays open at level 0.
   The unlocks add things: the raiders' aims on the layer (20), orders to units out of sight (45), the Rally Cry (70)
   and veterans (99).
4. **Under Combat's Warfare group,** with Siegecraft, Watchkeeping and Coaching.

## The hive: burrows into the biter world, a globe layer ([#1952](https://github.com/cybersicilian/exilecraft/issues/1952), 2026-12-03)

Ian: "I'd like Biter nests to be scattered around the world that are portals to the biter world rather than other
normal portals", then "It should be canonically between the undergarden and the underground, and you should be able
to access the undergarden from it". The design is in [globe.md](../globe.md) § Burrows.

1. **Burrows only in the Outlands** (*Ian's* card, Act 7; recommended was the Frontier ring, Act 3). The biter world
   stays the Act 7 expedition the ledger had, and no row moves act.
2. **The dimension gate is cut** (*Ian's* card), with its frame and the Biter Frame that only built it. The nest horn,
   worm resin and biter carapace keep a use as alchemy ingredients (Thorn, Sapping and Bane Oil), like the other biter
   parts. The gate also carried belts, pipes and trains across; nothing replaces that: the hive is a place you go to.
3. **The hive is the layer at 1:2** (default), between the crust (1:1) and the Undergarden (1:4), so every step down the
   globe halves: burrows lead to half the coordinates, and the hive's floor opens onto the Undergarden at half again.
   Border 5,009.
4. **One way down to the Undergarden** (default). The hive's floor is mantle seam (iron pick); the Undergarden's roof
   stays bedrock. A roof that opened up would let Act 4 players into the Act 7 hive and undo call 1.
5. **A burrow is a nest** (default): a 3x3 shaft nine deep under a mud-and-bone mound, three of MineTorio's spawners
   round it, about one per 1,500 chunks of ball on dry land. The far burrow in the hive is dug the first time
   someone comes through, unguarded. Players only cross.
6. **Left:** seen in a client (#1952); the Rising's hive mouth (#1576); a see-through shaft (#1572).

## Boss part hitboxes on Monster Expansion's parts, the Slag Regent first ([#890](https://github.com/cybersicilian/exilecraft/issues/890), 2026-12-03)

Ian: "I would also like the bosses to show physical damage, and in particular, use the monster parts system as well."

1. **Built on Monster Expansion's parts** (Ian's word), not on NeoForge's `PartEntity` as `docs/bosses/README.md`
   planned. Its part hitbox was lifted out as `MonsterPartEntity` so any mob that is a `MonsterPartHost` can own
   parts (`mods/monster-expansion/FORK.md`), and its server `AnimationPlayer` poses them. Exile Frontier now requires
   `monsterexpansion`. Frontier's side is `boss/parts`: `PartedBoss` (a layer between `FrontierBoss` and a boss with
   parts), `BossParts`, `BossPartEntity`, `BedrockRig`.
2. **One source for the look and the hitboxes:** the server reads the same GeckoLib `geo/entity/<boss>.geo.json` and
   `animations/entity/<boss>.animation.json` the client draws, so a hitbox swings with the maul through every clip.
   Molang wobble reads as 0 and keys as linear: a hitbox needs the big moves, not the idle twitch.
3. **Zones:** a hitbox lands on a zone. Its hitzone multiplies what the boss takes; a breakable zone has its own
   health (a share of the boss's), and the whole hit counts against it, so a plate breaks at its own pace however
   little it lets through. Wear shows at a third and two thirds taken, then broken, synced two bits a zone.
4. **The Regent's zones** (`docs/bosses/07-slag-regent.md`): visor 1.25; four slag plates 0.6, breaking at 6% (chest,
   back) and 4% (pauldrons); behind the chest plate the star coal, 2.0 once it shows; the maul 0.8, breaking at 8%;
   the ladle 1.0, breaking at 5%. The half-health shed breaks every plate left.
5. **A break is a verb or a find, not a number:** the chest plate's break opens the weak spot; the ladle's ends the
   fling (it pours out as three globs, and its hitbox goes); the maul's head breaks off and spills 2 Cinderite (a
   break reward, as Monster Expansion's monsters drop parts).
6. **Only blows land on parts:** fire, lava, falls and the boss's own globs and blasts stay on its own box.
7. **Damage numbers:** every hit on a parted boss shows Monster Expansion's number, bigger and brighter on a weak
   spot, mapped from our hitzones (0.5 hard, 1 plain, 2 weak) to its scale.
8. **Who draws it:** the model's owner hides a zone's bone at wear 3 and shows `<zone>_crack1`, `_crack2` and
   `_stump` bones ([#1954](https://github.com/cybersicilian/exilecraft/issues/1954)).
9. **Left:** a GameTest that the hitboxes follow the bones (#890); the Gale Orrery's parts once its redesign settles
   ([#1953](https://github.com/cybersicilian/exilecraft/issues/1953)); seen in play (Ian).

## Thrown charges after Terraria's spread ([#1956](https://github.com/cybersicilian/exilecraft/issues/1956), 2026-12-03)

Ian: "I want a diversity of explosives like Terraria has". He took every charge on three cards (blasts, payloads,
oddities). The calls made under that (`docs/explosives.md`):

1. **One grenade:** the clay grenade (Act 1, hurts and knocks back, breaks nothing) replaces CGS's frag grenade
   (cut) and stands for Superb Warfare's grenades, which were already cut to it.
2. **Rock by charge:** the powder bomb heaves up to stone (hardness 2) with full drops; dynamite (Act 3) takes hard
   rock and ore up to deepslate (hardness 5) and shatters some; the bore charge (Act 2) cuts a 1x2 tunnel 12 long.
   Each is its own verb, so none is a stat tier of another (material roles).
3. **Casings, not more items:** plain, sticky (any binder) and bouncy (rubber) ride on the stack as a component, so
   thirteen charges make 39 throws without 39 ids.
4. **Dynamite is real chemistry:** nitric acid enters the pack as the retort's aqua fortis (saltpeter and green
   vitriol, Chemistry, Act 2); fat gives the glycerol, clay the kieselguhr.
5. **Siegecraft gates Acts 2 to 4** at the ledger's levels (10, 15, 22); the Act 1 charges have no skill lock and
   train it (the `exile_core:charge` act).
6. **Placing is building:** a charge's dirt, lava or quenched rock is a block place by its thrower, cancelled in
   claims they can't build in; its blast is an explosion every protection hook sees.
7. **The skills on charges** ([#1958](https://github.com/cybersicilian/exilecraft/issues/1958)): anyone snuffs a lit
   charge with an empty hand or a water bucket and gets it back (it trains Bomb Squad); Return to Sender throws it
   back instead, sneak to snuff. Fuse Lore is the sneak-throw's half fuse (its wired trigger waits); Mines is a
   sneak-use on a block's top, tripping at 1.5 blocks. Siegecraft's charge strength scales every charge but the bees
   and the confetti.

## Boss looks on GeckoLib: the Slag Regent and the Gale Orrery ([#561](https://github.com/cybersicilian/exilecraft/issues/561), [#181](https://github.com/cybersicilian/exilecraft/issues/181), 2026-12-03)

Ian: "Bosses should be animated, high fidelity, dynamic, and imposing", "Remember, these still have to feel
Minecraftesque", then of the first pass "both of these are really rough", "Articulation, attack animations, etc.",
"The orrerry needs more gimbal, animation, and delicate filligree", and "The weather vane doesn't read clearly, and
the orbs need a better orbitting". The pipeline is in `docs/bosses/README.md` § Building a boss's look.

Defaults applied:

- a. **Minecraftesque HD:** box models only, skins painted from `palette.json` ramps at two texels a model pixel,
  shaded per model pixel with one-texel rims, so a boss is finer than a mob but never smooth.
- b. **Every blow is a wind-up you can read:** the Regent's melee is no longer an instant hit. Its maul slam lands
  0.95 s after the raise, on the spot 3.2 blocks ahead, hitting everyone near it (`FrontierBoss.windup`); the ladle
  lets go at 0.6 s. The server cues the clip and lands the blow on the clip's impact frame.
- c. **The Orrery's vane points where the gust will shove you**, not where it comes from as a real weathervane does:
  it is the fight's read, so the arrow means "this way". It turns as the tell starts and stays on the last gust.
- d. **The planets leave on the beat:** at half health the orbit whips and the planets fly loose 0.45 s later; a
  loose planet rises and shudders 1.25 s before every swing, and its first swing waits a whole cycle, so no swing is
  untold.
- e. **The reveal plays for every summoned boss:** the Regent, the Orrery and the Ring reveal when summoned, the
  Keeper on its first target (B06), each to its own scene.

## The Gale Orrery's parts, and hitboxes on the drawn pose (#1953, 2026-12-03)

Follows the Slag Regent's parts (#890) once the Orrery's GeckoLib bones settled (fb05f8b2).

1. **The gale ring's slabs are hitboxes and break,** replacing the plan's "the ring never has a hitbox" (08 § Model):
   the built model keeps the ring on the body, and a slab is the clearest thing to shoot off an armillary. Brass, 0.6;
   each breaks at 2.5% of its health taken and is gone.
2. **A break is a verb:** each slab broken takes its share of every gust, down to 40% with the ring bare (aimed
   Hollow gusts too), so stripping the ring calms the fight's main threat. A planet broken off its arm before half
   health is never released, so the planets' shield (a fifth of the damage) is shorter or skipped. The storm glass is
   a weak spot (1.5); the plumb bob is the plan's low, plain target.
3. **Loops run on the world clock:** a boss's idle and walk start at game time modulo their length, on the server's
   hitboxes (`BossParts`) and on every client (`WorldClockController`). A ring turning 30° a second, or a swinging
   maul, would otherwise stand somewhere other than where it is drawn, and clients aim at the server's hitboxes. A
   flying boss with no walk clip idles on the wing.
4. **A blow on the body box lands on the part its line meets:** the striker's aim for a blow in hand, a projectile's
   flight. Body boxes hold parts inside them (the Regent's star coal, the Orrery's glass), which no crosshair or arrow
   could otherwise reach. It lands after the boss's own rules, so they apply once.
5. **Drawn:** a broken slab or planet is no longer drawn (`BossWear`, a slab's glowing lip with it), and both bosses'
   walk and idle controllers run on the world clock. **Left:** a GameTest that hitboxes follow the bones (#890); seen
   in a client (#1966).

## The Gale Orrery's glass and planets break, its storm runs loose, its rings clear the planets (2026-12-03)

Ian: "The orrery's glass middle should be destructible as should the planets". Defaults applied:

- a. **The storm glass breaks:** still the weak spot (1.5), it cracks as it wears, the storm's light glowing through
  the cracks, and shatters at 6% of the Orrery's health taken, leaving jagged teeth at its two collars. Hits on the
  empty cage count 2.0, and the Orrery calls no lightning of its own after.
- b. **The planets break:** on the arms they crack and snap off (#1953); loose, a planet cracks under two thirds and a
  third of its health, and when knocked out it tumbles and bursts apart in its own metal (cobalt enamel, verdigris
  copper). It still dies at 36 health, as before.
- c. **The storm runs loose** (Ian, same day: "The storm should run loose when the glass is broken"): out of the glass
  it is a thundercloud about 4 blocks across (`loose_storm`) that drifts over the fight after one player and then
  another, at half a walk, and every 3.5 s (2.25 s Dissonant) marks a ring under itself, on a player beneath it if any,
  and brings real lightning down there 1.5 s later; one strike at a time, through the attack director. It cannot be
  hurt and blows apart with the Orrery or the thunderstorm. So the glass is a trade: a 2.0 weak spot early, for
  lightning from the first phase in every Resonance mode. Default: the Orrery's gusts keep their strength (no second
  cost), and the storm is not a target.
- d. **The rings clear the planets** (Ian, same day: "The orrery's rotating rings shouldn't cut through the planets"):
  the gimbal and the gale ring are grown (gimbal 32 px, ring 33 to 42.5; the armillary about 5.6 blocks across, as the
  first plan had it) rather than the planets shrunk; planet A rides out at 21.75 clear of the glass's waist, B's band is
  trimmed and its moon sits on a shorter crank, and each orbit's wire runs under its planet as a track. The summon's
  dead slabs hang slack outward and the dying slabs are thrown clear of the arms, so no clip passes a ring through a
  planet.
- e. **Every ring segment breaks on its own** (Ian, same day: "the orrery, each individual ring segment should be
  individually destructible"; `OrreryRings`): the gimbal hoop in eight gilt segments (0.6, 2% each) and each planet's
  wire track in four quarters (0.6, 1.5% each), 28 zones in all. Each break has a verb, not a number. A gap in the
  gimbal leaves a lane of still air in line with it that the sweeping gust can't reach; the lane turns with the gale
  ring, and the gust's tell streams no wind through anyone it will spare. A gap in a track derails its planet when the
  planet runs onto it in phase one, so the planet flies loose early and is fought while the Orrery takes full damage.
  Defaults: aimed gusts (Hollow) still reach the lane; after the release the tracks are bare and break for nothing.
- f. **The storm glass crackles** (#2003, Ian, same day: "The glass vial in the orrery should have animated
  electricity"). Six stepped bolts in the glass flick on for 2 or 3 frames and jump to a new place each strike,
  never more than two lit. Defaults: the cloud drawn in to 80% so the bolts cross clear glass; three bolts at full
  health to six under a quarter, the clip up to twice as fast, so the glass reads the Orrery's health; gone with the
  storm when the glass shatters; it replaces the old now-and-then flash of the big fork, which now shows only on a
  strike and the summon. No sound or sparks of its own yet: the strikes' thunder carries the storm.

## The Slag Regent's accordion fist ([#2042](https://github.com/cybersicilian/exilecraft/issues/2042), 2026-12-03)

Ian: "The slag regent should be able to "accordion pummel" its fist and extend it to do a ranged bonk". Defaults
applied (`RegentPummel`, `boss_drafts/slag_regent_arm.py`, `docs/bosses/07-slag-regent.md`):

- a. **Accordion means lazy tongs:** twelve pairs of crossed iron bars folded flat inside the right forearm, which
  open like a scissor gate and carry the maul out on their far end, 84 px (5.2 blocks) past the folded arm.
- b. **The pummel is two jabs and a bonk:** the maul shoots half way out and back twice (at 1.0 and 1.4 s), then all
  the way out at 2.0 s, the bonk, about 8 blocks from the Regent and dropping to body height. The jabs are 0.35× the
  slam's damage, the bonk 0.85× with a 1.6-block shove; no hit is bigger than the slam.
- c. **It answers the gap the slam leaves:** every 6 s, only when a player stands between 4.5 blocks and the bonk's
  reach with a clear line. Nearer, it slams.
- d. **Read and dodged like the slam:** it turns so the fist's line runs through its target and holds that facing.
  A flame lane marks the ground from the cue, and the lane's bar meets the far end as the bonk lands
  (`GroundLane`, a second kind of `GroundTell` beside `GroundMark`). Step out of the lane, close in, or put a block
  in it: the fist stops at the first wall.
- e. **The fist is the maul:** the extended fist is the maul's hitbox, so it can be struck while it is out, and a
  broken maul means no pummel. The waves and globs wait while it plays, so no other clip cuts it short.

## The Gale Orrery's turning hoop, loose storm and vane lance ([#2043](https://github.com/cybersicilian/exilecraft/issues/2043), 2026-12-03)

Ian: "I would like the outer gimbal of segments on the orrery to rotate as well, and the loose storm needs more rain
and lightning fluidity, and the compass pointer at the top should also freely move and have an attack". Defaults
applied (`gale_orrery_rig.py`, `gale_orrery_choreo.py`, `boss_drafts/loose_storm.py`, `OrreryLance`,
`docs/bosses/08-gale-orrery.md`):

- a. **The hoop turns in its own plane:** `gimbal_spin`, inside the rocking `gimbal`, carries the eight segments round
  through a collar on each pin, once every 24 s backwards. A tumble about the pins would sweep the hoop through the
  stem and the bob's axle; the in-plane turn keeps its 31–33 px shell. The idle clip went from 12 to 24 s so the
  hoop's period differs from the ring's (two sweeps a turn); every other spin keeps its speed. Hitboxes and the
  still-air lane of a broken segment (`OrreryRings`) follow the clip, so the lane now turns with ring and hoop.
- b. **More rain, finer lightning:** the loose storm has its own draft (`loose_storm.py`). Rain is 40 fixed 144 px
  streaks under the cloud's thick middle, scrolling down as a clip, so it never pokes out of the top; real rain and
  splash particles land on the ground under it (heightmap, within 9 blocks). Four anvil crawlers run along its belly
  a segment every 2 frames, and six short flicks snap from its flanks, all on step tracks; half play at rest, all of
  them twice as fast while a strike gathers. Its random whole-cloud flicker is gone: the crawlers are the flicker.
  The puffs roil on a 24 s churn. The strike itself is unchanged.
- c. **The vane swings free:** a damped spring on the client (stiffness 0.15, damping 0.3; locked on 0.3 and 0.7),
  swaying ±13° in the wind between gusts, a quarter of that in a gust's tell, still while aiming; each gust kicks it
  round 25° a tick as it lands. It still settles on the gust's bearing inside the 1 s tell, so the tell reads as
  before. Its dip is a second spring.
- d. **The vane lance:** every 200 ticks (150 in phase two) it locks on a random player in reach with a clear line,
  dips at them, lights its head (`vane_glow`) and whistles up for 25 ticks while a dotted wind line and a ring at
  their feet mark the line; then a 1-block bolt flies the line up to 40 blocks or the first block, ¾ of the
  Orrery's attack and a 1.6-block shove (times its gust share). The line is fixed at the lock, so a sidestep
  dodges. Through the attack director like every tell.
- e. **Never two bearings at once:** the lance only starts in the quiet after a gust lands with room for its whole
  tell, and a gust's tell waits while a lance aims.
- f. **The vane is a part:** 0.8 damage taken, worth 3% of the bar, and it breaks: the vane falls off and there is no
  more lance, and a gust's tell is the wind streams alone. A cheap, readable way to switch an attack off, like the
  Regent's maul.
- g. **No cups:** the plan's anemometer cups were not built; Ian didn't ask for them and the arrow carries the read.

## Boss damage cracks (#1986, 2026-12-03)

Ian: "I would also like damage cracks to spider across the models as well (shader effect perhaps?)"

1. **A crack map and a threshold shader, not stage textures.** Each parted boss's crack map (`geo_cracks.py`) holds
   every crack texel's damage in its alpha. A small core shader keeps a texel once its bone's damage, carried in the
   vertex alpha, reaches it. Growth is continuous, it costs one texture a boss, and vanilla's light, hurt flash and fog
   are kept. Vanilla's entity shaders alpha-test the texture alone, so they can't grow a crack. Under an Iris shader
   pack, which replaces core shaders, the same test runs through vanilla's dragon dissolve, lit by the pack.
2. **Cut in 3D.** The fracture network is cellular walls in model space, read onto each face, so cracks run across
   cube edges. It is fine near where a crack starts and sparse far off, where only a few long cracks run out.
3. **What drives it.** The body cracks with health, from 90% down to 10%, from a few start bones in turn. Each zone,
   weak spots too, cracks from its own start by its own hits alone (Ian, same day: "Parts should have individual cracks
   and crack effects"): a breakable zone by fifteenths of its share, a weak spot by fifteenths of a fifth of the boss's
   health, so a plate nobody struck stays whole on a boss near death. Every step chips that zone's own debris with a
   tick of crack sound, loud at a third and two thirds. Levels are four bits a zone in two synced longs, so a boss has up
   to 32 zones, room for the Orrery's every ring segment
   ([#1991](https://github.com/cybersicilian/exilecraft/issues/1991)). The client eases each level over about a
   second, so cracks visibly spider out instead of popping in.
4. **Look by material.** Slag and iron split into glowing fissures (the Regent is a furnace), metals into dark splits
   with a lit lip, glass into pale fractures; light, cloud and cloth don't crack. Glow is a per-texel flag (blue's lowest
   bit), so no boss code chooses it.
5. **Left:** seeing it in a client, with and without the shader pack (#1986).
6. **Full damage destroys the part** (Ian, same day: "When a piece is at full damage it should be destroyed"). Every
   zone breaks once its cracks are full, weak spots too: before, a weak spot (the Regent's visor and star coal, the
   Orrery's plumb bob, the Ring's bells 3 and 7) cracked to its last level and stayed. A weak spot's span is a fifth
   of the boss's health (`BossParts.WEAK_SPAN`), the same fifth its cracks were already counted in, so nothing it shows
   changes until the last step. Destroyed, it is drawn gone (`BossWear` now covers every zone of the spec, its
   `_stump` if the model has one), its hitbox goes once every zone on it is broken and none keeps a broken multiplier,
   and the boss's `onPartBroken` plays the break. Losing a weak spot loses its multiplier, so the group trades a soft
   target for damage already done, which is the price of the overkill. No fight step needs a weak spot to survive:
   the Regent's head and core, the Orrery's bob and the Ring's two whole bells only ever multiplied damage.

## Boss attack effects: on the clip's clock, at the bone ([#1988](https://github.com/cybersicilian/exilecraft/issues/1988), [#1989](https://github.com/cybersicilian/exilecraft/issues/1989), [#1992](https://github.com/cybersicilian/exilecraft/issues/1992), 2026-12-03)

Ian: "let's make sure attacks have particle effects, etc. as well"

1. **The motion's effects ride the clip; the blow's stay on the server.** Each attack clip's particles and sounds are
   authored beside its choreography (`boss_drafts/<model>.effects.json`) and baked into the clip as GeckoLib particle
   and sound keyframes (`anim_fx.py`), so they stay on the animation's beat however the clip is retimed: embers off the
   raised maul, the swing's trail, slag dripping off the ladle, the stacks roaring on the stoke and choking in the
   gutter. Each particle leaves its bone as the model drew it (`BossFxClient`, GeckoLib's tracked bone matrices), so it
   follows the swing, and a broken part throws nothing. What a blow does where it lands (the slam's debris and sound,
   the backdraft's blast ring) stays server-side, where everyone sees and hears it, on screen or not.
2. **Any vanilla particle, a few verbs.** A particle is a `/particle` argument, so block dust and coloured dust need
   no code. The settings are a count, scatter, drift, a lift, a ground ring thrown out or drawn in, and a jet
   direction in the bone's frame (the backdraft out of the door, globs out of the bowl). A keyframe the client reaches
   late (the boss came into view partway through) is skipped, not played in a burst.
3. **The slam's spot is marked till it lands.** `FrontierBoss.windup(ticks, GroundMark, land)`: a flame ring at the
   hit's edge and a second ring filling out to it as the wind-up runs down, in server particles. It is the first slice
   of the planned Telegraph + GroundMarks primitive (docs/bosses/README.md). The slam now hits inside that circle,
   not the square box around it, whose corners reached 3.7 blocks out.
4. **The viewer plays them.** `geo_viewer` simulates each clip's particles (seeded, so scrubbing repeats a burst)
   and lists the authored effects, so a clip and what it throws off can be judged together before a client run.
5. **Every boss fight (Ian, relayed the same day: "For all boss fights as well, you'll need to choreograph effects,
   etc.").** The Tolling Ring (and its loose bells) and the Gale Orrery (and its planets) got theirs the same day
   (#1988): charge in the bells' mouths and a shock ring along the ground at the stroke, bells snapping off at the yoke;
   air drawn in round the gale ring and burst off the sails, sparks on the storm glass and up the rod before a strike.
   Anything thrown from inside a closed part comes from its surface or an opening, since the part hides it in game
   too. The loose storm has none: its strike and rain are already the server's and the tick's. Every later boss gets
   its file as its model lands (#1992); seeing them in a client is #1989.
6. **Joints don't flicker (Ian, same day: "flickering on some of the joints ... z-clipping, probably").** Overlapping
   cubes with flush faces fight for the depth buffer, and a hinge's swing keeps them flush. The fix is in the model
   files, not the renderer: `geo_zfight.py` gives such cubes different `inflate` steps of 0.06 px, under a texel. The
   deeper bone stands over its parent (plates over arms); otherwise the steps alternate like map colours, so a ring of
   overlapping blocks never climbs past a few steps. `bosses.py` applies it on every write, so rebuilds keep it.

## The Tolling Ring on GeckoLib and boss parts ([#1967](https://github.com/cybersicilian/exilecraft/issues/1967), 2026-12-03)

Ian: "let's do the tolling bell." The Ring follows the Slag Regent and the Gale Orrery: a GeckoLib model from
`boss_drafts/tolling_ring_rig.py`, bells as Monster Expansion part hitboxes, damage cracks. Defaults applied:

1. **A hit on a bell is a hit on the Ring** (hitzone 1.0). The bells are most of what is drawn, so a plain hitbox on
   each makes the Ring as wide as it looks; no bell is a weak spot, since the fight's verb is the jump, not aiming.
2. **The six cracked bells break off early** at 7.5% of its health taken on them, and one broken off before its phase
   never rises as a loose bell, as the Orrery's planets never fly once knocked off. Stripping bells in phase 1 is the
   trade: damage spent now for fewer bells hunting you at the Breaking. Bells 3 and 7 are whole and never break.
3. **Only the clips for moves that exist:** idle, toll, the two breaks, death, the summon (on its reveal's beat, 16
   beats of B01) and the loose bell's idle and lunge. The Hush, the hourstrike, the low hang, the falter and the Last
   Hour's tenor links wait for those moves (#561).
4. **Sizes follow the plan:** the Ring's box 1.4 × 2.8 (hub and tenor), the loose bell's 0.9 × 1.5.
5. **Known mismatch:** during a toll the server's bell hitboxes carry the idle sway (±6°) on top of the swing, since
   the server sums clips and GeckoLib lets the later controller win. Under a block at the bell's lip; left as is.

## The Tolling Ring's bell sorties and breakable frame ([#2038](https://github.com/cybersicilian/exilecraft/issues/2038), 2026-12-03)

Ian, of the Ring: "the tolling_ring's frame should be damageable, but I'm still not sure how it becomes a 'boss'",
then "Maybe the bells detach and attack the player and then zoom back to the frame?" In phase 1 nothing came at the
player (the toll lands through the ground), so it read as a metronome. Defaults taken, change what doesn't fit:

1. **Sorties are the planned loose-bell lunge, brought into phase 1**, so phase 1 teaches phase 2. Every second bar
   in phase 1 and every bar after, it picks the next player in reach in turn, and the hooked bell nearest them hums
   15 ticks while sparks draw its line to their feet. It flies the line in 10 ticks, striking for 20% of health,
   rests 30 ticks (the planned phase-2 loose bell's rest; 20 was also suggested) and flies home. The hum
   starts on the beat after a toll, so the strike lands 25 ticks into the bar, before the next toll's 20-tick tell
   (the loose-bell rule: never sidestep and jump at once).
2. **A blow on a bell out on a sortie is a blow on that bell of the Ring.** It cracks that bell's zone and can knock
   it off, where it shatters. The flying bell is the loose bell's entity and model, so it doesn't show the cracks
   until it is home. A sortie isn't saved: a Ring loaded again has every bell on its hook.
3. **At the Breaking, a cracked bell out on a sortie hunts as a loose bell from where it is** instead of a new one
   rising from the hoop. Bells still on the hoop go on sortieing in phase 2; sortie bells don't count for the Ring's
   loose-bell shield.
4. **The frame is the eight hoop segments and four spokes**, plain iron, each destroyed at 6% of the Ring's health
   taken on it (the Slag Regent's plates' share), so a segment can be cut while its bell is out on one sortie. The
   hub and tenor are not parts: they are the Ring's own box, and a destroyed hub would leave the frame floating.
5. **Bell N hangs on hoop segment N**, from its corner to the next. Cutting the segment grounds the bell: on the hoop
   it falls off; out on a sortie it drops silent where it is. Either way it is knocked off, with no loose bell later.
   That is the frame's own verb. Spokes have none beyond cracking and falling away.
6. **Hitboxes stay the parts system's boxes**: square in plan, at least 0.4 blocks thick, so the bars are easy to hit
   but their boxes overlap the bells' at the corners. A blow there lands on whichever box the crosshair meets first.

## The Splinter Matriarch, slice 1 ([#2046](https://github.com/cybersicilian/exilecraft/issues/2046), 2026-12-03)

Ian: "let's start working on the splinter matriarch as well". Her plan (docs/bosses/03-splinter-matriarch.md) leaves
these open; defaults taken, change what doesn't fit:

1. **She hangs inverted**, as a spider under a line does: legs up to the strand, spires pointing at the floor, the
   Splinter Core facing the strand. The sketch drew the core under her; as built it is bared by dropping her (she lands
   on her back) or seen from a high terrace, which makes snapping her strand the way to her weak spot.
2. **Her spires are her volley's shards**: five spires, five shards, and each spire breaks at 4% of her health taken
   on it (the Ring's bell share, a little under), so breaking spires is a second, slower way to blunt the volley.
3. **Her chitin is one plain zone**; only the core (×2) and the spires are parts of their own. Her chitin cracks with
   her health along glowing Resonance lines (a `resonant` crack style beside the molten and glass ones).
4. **She works anywhere until #13**: her egg or `/summon` calls her, and she strings her web where she stands, pegs into
   whatever walls rays from her find and onto crystal posts where none are near (the plan's "if the walls are gone").
   Posts are part of the peg (drawn, not placed blocks), so she never leaves blocks behind.
5. **Health 360** before party and level scaling (the Ring is 320, rung 1); her shards 3.5, her drop-bite 8.5, her
   bite 6, by the plan's shares of an on-band player's health. Tuning is data later (#2049).
6. **Slice 1 is phase one without pluck, brood or restring**, and no phase change at half health: the rest is #2047
   and #2048. Her loot table is empty until her drops exist (#2050).

## Boss intros: Borderlands-style bars and card (2026-12-03)

Ian: "When doing a boss intro, I'd like cinematic bars kinda like a borderlands intro". Defaults taken, change what
doesn't fit (`scene/client/IntroCard`, docs/score-and-scenes.md):

1. **Only a boss's reveal (R) gets them.** Kill cams, act cards, vistas and story scenes keep the thin 5% bars of
   2 Dec; a scene opts in with `"style": "intro"` on its letterbox, so a named person's entrance can take them later.
2. **Bars 12% each**, about a 2.39:1 frame on a 16:9 screen, sliding in on the scene's own `in` time.
3. **The card stamps in rather than fading**: the name in capitals at three times the text size (shrunk to fit 80% of
   the width), tilted 4°, slams in from the left with a small overshoot on a band of dark rust ink, standing across the
   lower bar's edge; a faint warm flash as it lands; the epithet (docs/bosses/epithets.md) comes up in the bar under
   it; both slide off as the card ends. The pack's own gold on ink, no borrowed lettering or paint splashes.
4. **The picture freezes under the card** (Ian: "Yes, add freeze"): as the card comes up, the frame on screen is held
   (`scene/client/FreezeFrame` copies it aside and draws it back each frame) while sounds, the camera track and the
   world run on beneath; it lets go when the card starts to leave, or after 3 s, whichever is first, with a cut to
   wherever the camera has got to. The bars and card stay live over the held frame.
5. **No new sound.** The stamp lands silent unless the scene puts a hit on the card's beat, so each reveal's sounds
   stay on its music.

## Vohr Ym Terat, slice 1 ([#2069](https://github.com/cybersicilian/exilecraft/issues/2069), 2026-12-03)

Ian: "Let's add and animate another boss, Vohr Ym Terat, Harlequin of Charon" (docs/bosses/24-vohr-ym-terat.md).
Defaults taken, change what doesn't fit:

1. **Her shadow is the lever.** It falls straight away from the brightest light near her (light over distance squared):
   any block giving 12 or more within 16 blocks, or a light held at 10 or more. Each reap lands in that lane, 3 blocks
   wide and 12 long, shorter under a high light; in the dark she aims it at whoever she likes. The light's source is
   never asked (a torch, a campfire, a Create lamp, a spell's block).
2. **The fare.** A reap that takes someone heals her 2% of her health a head; one that takes no one leaves her
   **Unpaid** for 3 seconds, taking half again from every blow. Moving the light pays twice.
3. **Lights out at half health.** She puts out the lights within 14 blocks: lamps are switched off, other light
   blocks without a block entity are broken and dropped (so they can be picked up and set again); block entities and
   fluids are spared. Five seconds on, the **Great Reap** takes everyone within 12 blocks who is not in light or
   holding one, at 1.5 times a reap.
4. **Called by Charon's Obol** at night under the open sky anywhere in the overworld until her Masque Stage exists
   (#2068); she drops one again with 6-12 gold nuggets until her materials land. Her placement (an Act 9 side boss at
   level 84, the Gleam Consort's band) is Ian's to confirm (#2068).
5. **The spike is a spire, not a nail.** Ian of the first pass: "that nail driving the mask into her face just ain't
   right". The spike is driven down through the shadow from above, the mask hangs from it on a gold clasp, and the
   spire rises over her with a gold nimbus behind. Breaking it ends Pierce and leaves the mask crooked.
6. **Polished and ornate** (Ian: "Doesn't look polished, threatening, or ornate enough"): spiked pauldrons, gold
   claws, a gorget, a stomacher, dagged hems, larger harlequin lozenges with gold pips, a `gilt` rim finish on the
   ornament.
7. **Limbs apart** (Ian: "her limbs collide with each other"): her arms are set out past the ruff and rest 8° out from
   her sides, and the arms carry no hitbox so the six-block scythe never swells her box. `tools/textures/geo_collide.py`
   checks every clip for parts passing through each other; the clips' remaining crossings are #2072.
8. **Her own particles and stand-in sounds.** Nine particles of her own (#2061); vanilla sounds until her set and
   theme B23 (#2070); the obol borrows the gold nugget's sprite (#2071).

## Shared boss tells draw in whose particles ([#2061](https://github.com/cybersicilian/exilecraft/issues/2061), 2026-12-04)

Ian: "also particle effects should be bespoke for bosses too". #2061 left open whether the tells every boss shares
take each boss's particles or keep one pack-wide look. Settled by what each tell is about:

1. **A blow's tell is the boss's.** `GroundMark`, `GroundArc` and `GroundLane` already take the particle from the boss
   that winds up (the Regent's `slagfire`, the Matriarch's `glitter`, the Keeper's far-seen `mark`), and every new boss
   passes its own. Where a blow lands is part of that boss's body language.
2. **The arena seal is Hollow's, the same in every fight.** The seal is a Resonance wall and belongs to the mode, not
   to the boss. A player should know it at a glance whoever they are fighting. So it draws in one particle of its own,
   `exile_frontier:hollow/wall`: a pale note from the `resonance` ramp that hums up and fades, three high along the
   edge. It is set `far`, so it shows at every particle setting and nobody meets the wall unseen. It replaced vanilla's
   end rod. The set lives with the bosses' (`boss_particles/hollow.json`, `boss_drafts/hollow.particles.txt`) and no
   model throws it.

## Vohr Ym Terat's combos (2026-12-03)

Ian: "Vohr Ym Terat as a boss should really feel like she's executing detailed, dynamic, combos". Defaults taken,
change what doesn't fit (docs/bosses/24-vohr-ym-terat.md § Combos, `boss/BossCombo`, `boss/vohr/VohrCombos`):

1. **Strings branch on the dodge.** After each blow she reads where her partner went (behind, in front, in her shadow,
   backed off) and answers it, rather than playing a fixed string. The choreography is data, so it tunes without code.
2. **Three links in the first act, five in the second.** The reap always ends a string.
3. **No partner is struck twice in one string.** A hit turns the dance to the nearest other player not in grace, or
   ends it: solo, a string lands at most one blow. Each link keeps its own marked tell (12 ticks at the least).
4. **The feint lands nothing and has no floor mark**: the floor never lies.
5. **A string dodged clean ends in her bow**, her mask (the weak spot) at sword height for 36 ticks: reading her dance
   is how the group reaches her face. A string that drew blood ends with no opening.
6. **Five new link clips** (backhand, held sweep, pirouette, feint, bow); a link whose clip isn't baked is never danced.
7. **The runner is shared** (`boss/BossCombo`), so the next melee boss with strings uses it rather than a timer of its own.

Then: "she should feel like a lethal ballerina".

8. **She keeps count.** Two counts to each beat of her 90 bpm waltz (6⅔ ticks): after a string's first blow, every gap
   stretches (never shortens) until the next blow lands on a count. The count is the runner's, so any boss can dance
   to its own music.
9. **She glides between links**, on pointe at up to 0.4 blocks a tick: in to 3.5 blocks before a cut (at most 2 blocks,
   since cuts answer a partner in reach), back to 7 before the spike. The glide never strikes, and every mark is drawn
   where she stands when the move starts.
10. **The fouettés** (P2): three whipped turns on the spot, the pirouette's ring cut on each, two counts apart; one hit
    per player at most. A sixth link clip (event 85).
11. **Ballet names** for what a player reads: grand jeté (the long step), arabesque (the held sweep), port de bras (the
    feint), révérence (the bow). The code keeps its plain move names.

## The Act 9 hangar engines' looks and the Concord Engine ([#2074](https://github.com/cybersicilian/exilecraft/issues/2074), 2026-12-03)

Ian, 2026-12-03, of the Siege Loom, the Cannon Walker and the Drill Abbot: "These three bosses next", and "the three
mechanical bosses should be able to combine in a separate boss fight into one boss". All three are built on the
GeckoLib pipeline (docs/bosses/README.md § Building a boss's look; plans 13 to 15 § Model), and the combined boss is
plan 25, the Concord Engine (*Threefold Colossus*). Defaults applied, Ian to confirm the first two (plan 25 § Open
questions):

1. **An optional Act 9 capstone that opens nothing.** It summons once all three engines have fallen in the world, it
   gates nothing, and it opens nothing beyond its drops. It is a test of the three verbs together, not a step on the
   curve.
2. **Uncouple it: each coupling springs by its own engine's verb.** Stall the lance in a trench to spring the Abbot's
   collar. Empty the kingpin's pool from inside the dead zone to drop the Walker's kingpin. Plug a whole card to
   misread the jacquard and throw the Loom's clamps. No new verb: the Concord is the three fights' levers in one body.
3. **Built from the three rigs, not redrawn.** `concord_engine_rig.py` grafts the three engines' own bones under
   prefixes (`w_`, `a_`, `l_`; `geo_rig.subtree`, `graft`, `renamed`), so their skins and every clip written for them
   carry over, and a fix to an engine reaches the Concord.
4. **The Loom's shuttle boxes ride as sponsons** on the Walker's flanks between the hips, mouths outward. Their
   picking sticks stay behind (they would stand inside the hull); a sponson kicks back on its bracket when it throws.
5. **The Walker's gun runs in for the Lance, the coupling and the split**, so the barrel never passes through the
   floor or the Abbot's bit when the hull pitches down.
6. **The punched card rides up its chute whenever the Concord kneels**, so it never sinks into the floor. In the death
   it falls flat behind the hull, hinged on its back edge.
7. **The censer is carried 45 degrees up** while coupled, clear of the front left thigh in every clip.
8. **Three relock clips** (`relock_collar`, `relock_kingpin`, `relock_clamps`): a sprung coupling closes again with a
   readable 40-tick tell when its stagger ends, then stays cold for 600 ticks.
9. **Vanilla stand-in particles for now.** The four new models (the three engines and the Concord) use the pipeline's
   shared stand-ins until each gets its own set (#2061); their shuttle, shells and spoil need their own projectiles
   (#2065). The adds' models (the shuttle, the darning mite, the spotter kite) are #2075.

## Respawn waits and wipes in boss fights ([#2078](https://github.com/cybersicilian/exilecraft/issues/2078), 2026-12-03)

Ian: "When the player dies during a boss-fight, they have a 15 + (10 * how many times a player has died previously in
this fight) second timer to respawn. If all players are dead, then the boss despawns." Built in Exile Core
(`bossfight/BossFights`, docs/bosses/README.md § Deaths and wipes). Defaults taken where the ask left room:

1. **In the fight** means targeted by the boss, hurt by it or hurting it, or within 32 blocks of it while the fight is
   on. Spectators and creative players never count. Once in, a death counts wherever it happens.
2. **The count starts over** when the fight ends: the boss dies or unloads, a wipe, or two minutes with nobody of the
   roster within 32 blocks of it.
3. **"All dead"** means nobody of the roster standing: dead, logged out, spectating or in creative. A player who has
   respawned and is walking back from their pod stands, wherever they are.
4. **A wipe despawns the boss outright.** A summoned boss's item is spent; a hall boss is called as before (the
   Archivist wakes the Keeper again). Fighting alone, a death is a wipe, so the wait only matters in a group.
5. **The waits lift at once** when the fight ends, by a kill or a wipe, and a Respawn press during a wait is kept: the
   player respawns as it ends.
6. **Which bosses**: Frontier's six built ones, by the tag `#exile_core:boss_fights`. Not yet Kaplan (nothing calls him
   back after a despawn) or the vanilla Wither and Ender Dragon (their reworks decide; the Dragon's mid-fight respawn
   is its own open call): #2078.

## The Slag Regent's Flue Barrage: jets of fire from its organ ([#2081](https://github.com/cybersicilian/exilecraft/issues/2081), 2026-12-03)

Ian: "The slag regent should lob jets of fire from its pipe organ." The organ is its crown of five flue stacks, which
already breathes in a run (`slag_regent_organ.py`). The plan's Flue Barrage (docs/bosses/07) becomes that attack.
Defaults taken:

1. **From phase one, not only phase two.** It ties the fire to the verb you're learning in phase one: every damper
   shut is one jet fewer, and one shut while it draws breath takes that stack's jet out. Every 10 s, 7 s once shed.
2. **One jet per stack that draws, up to five.** The centre stack fires while any other draws. The plan's extra jet
   per player is dropped, so a big group meets the same organ.
3. **A flame, not clinker.** A jet leaves fire on its spot for 5 s through the Regent's existing fire bookkeeping. The
   plan's clinker blocks and crust rafts are not built.
4. **Rings dealt round the players.** The first jet on each player lands where they stand, the next ones 4.5 blocks off
   to either side, then behind, then in front, so a way out always runs on the diagonals. Each ring has radius 2,
   fills as its jet comes down (36 to 60 ticks), and goes if its stack never fires or cover stops its jet.
5. **It stands braced through the barrage**, which is the window to hit it, and the waves and globs wait their turn.
6. **About a fifth of on-band health** (0.55 of the slam) and 3 s of burning, as the plan's 20%.

## The core factions (2026-12-03)

Ian: "Let's talk who the core factions are in this world, perhaps, and perhaps they can inform questlines in addition
to other content." Proposed four, each an answer to the Hollow Star; his cards (docs/factions.md):

1. **The Artificers stay a dead order.** Ruins, logs, "A Measure of Bells" and the sealed Foundry; no living guild, no
   capital. Nobody living owns the tech ladder: the Woken rebuild what the order left.
2. **A living Vigil cult** is the fourth core faction, and a secret one: Maserrinth's successors hidden among
   townsfolk, working toward the Stellar Cannon firing, which they hold is the end of the world. Found by letter and
   rumour, never by a sign on the road.
3. **Join all freely.** One character may join, climb and lead every core faction; a line costs only standing
   elsewhere, by its own deeds.
4. **Order lines: one authored beat per act band, the rest from the world.** Five bands; the Director's crisis sits in
   the middle, cast from that world's ledger.

Defaults taken (README rule 10; Ian can overrule any): the core three are the Crown (Settlers, Ashford: *hold*), the
Starwatch (Aelaris: *chart*) and the Hollowed (Vrakgath: *take*), with the Vigil (*hide*); the draft beats and rank
names in docs/factions.md; standing per character beside the town standing; the Hollowed stay locked to towns, while a
character may swear to them by Illager kinship, the defector or a bargain; the cult took its name from the Starwatch's
night watch and its cells meet in the Watch's chapels. Build: #2111 (beats), #2112 (factions as data), #2113, #2115,
#2117 (the three lines), #2119 (the Vigil).

## MineTorio's minimap cut (2026-12-03)

Ian: "The Minetorio minimap has to go. We need to rely on our atlas system to provide mapping." Exile Compat stops its
HUD layer and the tile requests behind it (`minetorio.NoMinimapMixin`) and cuts its three keys with the hand-craft key
(`minetorio.CutKeysMixin`). The Wilderness atlas and its minimap are the pack's mapping (docs/worldgen.md § The
minimap). The full map screen went the next day: Ian, "The M key still shows a map." M was its only way in (no block
opens it), and it is cut with the others, so M no longer opens a map. The map data stays, since the radar charts nests
into it for the artillery. The screen's trains, pollution, map tags and spidertron orders have no view now; folding them
into the atlas as layers is [#2105](https://github.com/cybersicilian/exilecraft/issues/2105). Superb Warfare's tactical
map also sits on M but opens only with its Tactical Terminal worn, so it stays. M is now the atlas's key (Ian: "Yes,
atlas on M"): Exile Wilderness's `AtlasKey` opens the atlas you carry. Voice chat's mute moved to Ctrl+M and Goety's
lich night vision to Shift+M, each keeping its letter (`keybinds.py` REMAP).

## Skills ranked 1 to 5 by importance (2026-12-03)

Ian: "Not every skill should weight equally towards player progression... ranking from 1 - 5 in terms of importance
(1 being the highest and most impactful on the player level)." Every levelled skill's table now has an `"importance"`.
A skill's character XP, and its share of what 999 takes, is multiplied by its rank's weight: 4, 2, 1, 1/2, 1/4 for
ranks 1 to 5. **Default taken:** doubling per rank, so a pillar counts sixteen times a flavour skill and rank 3 weighs
what every skill did before; 999 is still every skill at 99. The ranks: pillars (rank 1) are Mining, Logging,
Smithing, Engineering, Construction, Arcana, Warrior, Sentinel, Channeling and the Combat, Magic, Artisan and
Industrialist superskills; flavour (rank 5) is the comic just-living skills. Rank 1 carries a third of the road to 999,
rank 5 about 6%. The full table and the criteria are in [skill-importance.md](skill-importance.md). To retune, change
`CharacterLevel.weight` or a file's rank.

## Skills built on foundations (2026-12-03)

Ian: "we should also make it so some skills, perhaps, are improved faster based on other skills or require other skills
to be effective". **By card:** one link, both ways; up to +25%; a soft brake. A skill names one foundation. It learns up
to 25% faster while the foundation leads (full at a 50-level lead). Once it runs more than 20 levels past the
foundation it slows 2.5% a level, to half speed 40 past and never below a quarter. The brake never stops the skill or
caps what it does. Thirteen first pairs, pillars founding the specialties built on them (Gunsmithing
on Smithing; Enchanting, Channeling and Summoning on Arcana; Siegecraft, Programming and Cybernetics on Engineering;
Gemcutting on Mining; Alchemy on Chemistry; Masonry on Construction; Cooking and Fermentation on Farming; Tailoring on
Husbandry). Ian kept all thirteen by card. [skill-importance.md](skill-importance.md) § Foundations; `Foundation.java`.

## Precision: how exactly figures read (2026-12-03)

Ian: "I'd like a 'Precision' skill. The higher your precision skill, the more precise of numbers you'll read in the UI.
At low levels, it'll say 'ish'." docs/progression/skills-niche-13.md; rules in `rules/sense/Figures`.

- **By default:** a third Sense skill beside Navigation and Self Awareness, nested under Scholar › Study, levelled
  (rank 4). One significant figure and "ish" below 20, two from 20, exact from 45; Fine Print (70) shows wear, Splitting
  Hairs (99) puts gear differences as shares. Figures round where they are drawn, never where they are kept, by plain
  rounding (no rolls, no flicker); names' numbers, clocks, ordinals, slot counts and instrument readings stay exact.
  Trained by reading a card with figures for an item you carry, once a kind a day; bonus +10% critical hit damage.
  Perk verbs and icons #2141; other screens' figures #2142.

## The economy's needs and wants (2026-12-03)

docs/economy.md. Townsfolk now want things, and what they want sets prices.

- **Ian's calls (question cards, 2026-12-03):** purses are each their own (wages from the treasury, needs bought first
  with the town covering the poor as alms, wants only as far as the purse reaches); haggling is a short haggle at the
  counter that Bartering widens (#2126); the web page reads the world live from Maincloud (#2127), the save file the
  fallback.
- **By default:** everyday use stays each good's `daily_use`, and trait baskets (`trade:`, `species:`, `tier:`,
  `climate:`, `child`) add to it from `exile/economy/appetites.json`; a need is bought at nearly any price, a want halves
  when its price doubles; target stock stays four days; a shop holds back a day of the town's need and none of a want;
  mood moves by `-12 × needs short + 6 × wants met`; a day's buy is paid to the whole copper; the off-screen trade is
  written in Rust (`econ::trade::season`) and shares the curves with Java by one fixture, not a port.

## Watching teaches (2026-12-03)

docs/station-work.md § Watching teaches. Ian: watching an NPC work an artisanal process should show the steps and teach,
"depending on THEIR skill". Defaults: the watching skill is the existing Observation (no new skill); a stroke pays 1
craft XP at a ten-level gap, scaling with the gap to 30 levels, times up to 2 from Observation, plus 1 Observation XP;
nothing until the artisan is 5 levels above the watcher (so never from an equal or worse, and never closer than 5
levels); the same artisan pays half from the 20th stroke of a day and nothing after 120; the watcher must be within 8
blocks, looking at the station with a line of sight, and have given some input in the last minute. Unhired townsfolk
working their own stations: #2155.

**Lessons (same day, Ian: "sufficiently skilled NPCs should also be able to teach you skills (for a price) too").**
Defaults: a townsperson teaches their trade's skill in a talk-box lesson when at least 5 levels above you; a lesson
gives 25 XP at a ten-level gap, scaling to 75 at 30; it costs 2 copper a level of the teacher times the price level,
paid into the teacher's own purse; one lesson a teacher a day for each player.

## The look-at panel reads your skills (2026-12-03)

docs/look-at-panel.md. Ian: "Let's reflavor Jade to show information with the proper informational skill (or Creative
mode). Some information should always show, with question marks in place of what's known." Replaces "Keep Jade on"
(2026-11-29, under UI).

- **Ian's calls (question cards, 2026-12-03):** add Observation "to supplement other skills and to catch everything
  else"; the name always shows; the mod's name is hidden in Survival and shown in Creative; an unread line shows its
  icon, a muted ? and the icon of the skill that would read it. The panel takes the Dusk look ("re-aestheticized to
  match with the rest of the game").
- **By default:** "supplement" is read as a second road on every line, at a higher level than the trade skills (20
  plain, 45 workings, 70 machines and magic), not a rough reading of lines the trade skill reads in full; any one listed
  skill reads a line; Observation reads unclaimed lines from 5 and every skill line at 99, and its bonus takes up to 30%
  off every level; it trains on the first look at each kind of block or creature (20 XP, 1,024 kinds); the server
  decides what is read and sends a bit per line, so skill levels stay on the server; the table ships in the jar, not as
  data a pack could override. Perk verbs and a second XP source are #2143.

## Buckets measure ([#2110](https://github.com/cybersicilian/exilecraft/issues/2110), 2026-12-03)

Ian, of the clay cauldron filled from a water bucket that came back empty: "that should've reduced the amount of fluid
in my bucket (buckets should now measure how much fluid is in them)". A bucket now holds what is in it, in mB (a bucket
is 1000), on the `exile_core:measure` component of a part-full one; a bucket without it is whole, so every old bucket
reads as before. Exile Core's `measure` package; the rules:

1. **Pour what fits, keep the rest.** Anything that moves fluid through the item capability takes what it has room for
   (Create's tanks and spouts, the keg, basins), and a vessel counting in parts pours whole parts: the cauldron counts
   thirds, so a full bucket into a pot two thirds full comes back at 667 mB, and a bucket poured a third at a time reads
   1000, 667, 333, 0. An empty bucket draws what is there (two thirds of plain water give 667 mB). A vessel that takes a
   bucket whole (the salt pan, a brew base other than water) takes only a full one and refuses a part.
2. **A part bucket is its fluid's bucket, never a whole one.** A water bucket at 667 mB is still a water bucket (it
   pours, drinks and is drawn as one), but it places no source (a source is a whole bucket), fills no recipe that names
   a bucket of something (or three part milk buckets would bake a cake), catches no fish (a catch is a whole bucket of
   water with the creature in it), and as fuel burns for its share (half a bucket of lava, half as long).
3. **Dip it to top it up.** A part bucket used on a source of its own fluid comes up full and takes the source, as an
   empty one would; the surplus spills (finite fluids: a source is never split). Used on anything else it knocks.
4. **Shown, not said.** A fill bar in the fluid's colour where a tool's wear bar sits, and a gauge with the figure on
   the tooltip; Alt gives "Holds 667 of 1000 mB". A whole bucket looks as it always has.

**Every kind measures** (consistency): the iron bucket and every plain bucket item a mod adds for its fluid (lava,
Core's brine, Create's and Oritech's fluids), milk, and Meadow's wooden bucket (water and milk, Act 0). It also gives
the wooden bucket the fluid handler it lacked, so it now pours into tanks and fills the cauldron. **Left out, and why:**
mob buckets (a fish or axolotl lives in a whole bucket of water); the powder snow bucket (snow, not a fluid);
Meadow's other milks (goat, buffalo, sheep, grain, warped, amethyst) and Expanded Delight's goat milk, which have no
fluid of their own, so they stay whole items a cauldron takes whole; and a mod's bucket subclass that brings its own
handler keeps it (it is only ever filled whole, never left part-full under a handler that would read it full).
**Default taken:** a part bucket doesn't draw from the cauldron (only an empty one does), so clicking a part bucket on
a pot always pours, as a filled bucket always has.

## Comprehensive vanity (2026-12-03)

Ian: "I want comprehensive and extensive vanity options, please." `mods/exile-core/README.md` § Vanity,
docs/characters.md § The Clothes page, docs/dyes.md § Dye slots.

- **By default:** four new vanity places, face, neck, waist and hands, each with its dye row, in a second pair of
  columns of the strip beside the armour rows (armour has no slot for them, so they draw over nothing). Spectacles,
  the eyepatch and the face scarf move to the face, the scarf to the neck; old saves move them there if that place is
  free. Vanilla's screen leaves the four out (no room); survival opens Exile's inventory, which shows them.
- **By default:** 109 more clothes (157 in all) across the eight places, drawn by the same box kit and dyeable like
  the first 48; a gloves, belt, blindfold and neckerchief recipe on the stump so each new place has a hand-made start;
  the rest restyle at Chipped's workbench as before. Each gives small resistances like the rest (no new stat).
- **By default:** every row can be hidden by the eye left of its place, armour included (Terraria's visibility
  toggle); hiding is looks only, the resistances stay.
- **By default:** shears recut a cloak through five cuts (cape, short, long, mantle, wide) instead of a cut per
  recipe; the shears are kept. A cut on the creation sheet is #2151.
- **By default:** most backgrounds wake with an accessory of their trade (`exile/characters/clothes.json`); Roll
  clothes rolls the new places at lower odds than the body (face 15%, neck and hands 25%, waist 40%).
- **Left for later:** a first look in a client #2150; whole-outfit presets #2152 (asked of Ian there).

## Home settlements on the creation sheet (2026-12-03)

Ian: "When you choose a race, it should also give you the option of 'home settlements' - 3 random ones in the world
that have a decent population of your species at random". His card: a home is the character's origin, and every
character still wakes at the Wake Hall (Act 0 stays whole, and a group starts together). Defaults taken
(docs/characters.md § Home settlements):

1. **Townsfolk get species.** Towns were all Humans, so "a decent population of your species" needed folk of many
   kinds: each town keeps a mix led by its builders' people (a faction's race never leads), and newcomers fill it.
2. **Decent is a fifth** of the folk. A world with too few such places tops the offer up with the places where most of
   that species live, so a sheet never offers nothing while any town has some of them.
3. **The history's settlements count.** A fresh world has few Commons towns loaded, so the history's standing seats
   and hamlets are offered too, and the one taken as a home is raised as a town (the world turn's hamlet raising) under
   its own name. Raising every history settlement stays #1677.
4. **What a home does:** its folk start friendly (+25) and it is written into the record of places the map, compass
   bar and Ledger read. No spawn, respawn or kit from it.
5. **Own kind starts friendly** (+25), whatever the townsfolk's prejudice, since towns now hold Kobolds and Illagers
   among others.

## Crafting stations: tiers, trays and workrooms ([#2136](https://github.com/cybersicilian/exilecraft/issues/2136), 2026-12-03)

Ian: "I don't want any system at that level to use a bland crafting grid; and I want every component to have a
handful of tiers to create a clear progression of improvement (that require a higher world tier and skill level to use
properly, and craft superior goods and have perhaps more slots to craft more advanced things). At sufficiently high
tiers, we can even start having multiblocks." Then: "all diegetic processes need their own dedicated workroom."
Knapping and clay forming stay as they are. Design and every family's ladder: [crafting-stations.md](../crafting-stations.md).
Built: the station-tier mechanism (`libs/exile-rules` `rules/station/`, `crafting/tier/`); the joinery's four tiers in
`exile/station_ladders/joinery.json` with the grand table a **multiblock** (a Create press and deployer touching it) and a
**dedicated workroom** from tier 2; and a **parts tray** read as a bill of materials and worked with strokes, kept for
the artisan families. Each of them has an issue: kitchen #2129, Arcana #2130, smithy #2132, lab #2133, apothecary
#2134, textile #2135.

Defaults taken (rule 10; Ian can overrule any):

1. **The stump keeps its grid.** It is Act 0, beside knapping and clay forming, which Ian left as they are.
2. **The workroom counts from tier 2.** Tier 1 works anywhere, so the early game needs nothing new; without its room a
   station works as tier 1.
3. **Every gate is soft.** A tier past the crafter's act counts as ten skill levels short per tier, and below a tier's
   level the grade drops one step per ten levels and its recipes may botch (`ReachRules`). Nothing is refused.
4. **Grade means less waste** for goods that carry no grade of their own: Fine, Superior and Masterwork give a 10, 20
   or 30% chance of one more of a stackable result. Grades on Tinkers parts and dishes come with the smithy and kitchen
   ladders.
5. **Tier 2 of the workbench is a grindstone at its side** in the joinery: a vanilla block every act has, the edge
   tools' whetstone. The grand table's parts are Create's press and deployer, the "Create-driven" parts #723 named.
6. **Chipped's carpenter's and mason's tables and Tinkers' stations keep their menus** (rule 4) until Ian says otherwise.

**Ian's card (2026-12-03):** the stump keeps its grid; the workroom counts from tier 2; Chipped's tables and Tinkers'
stations keep their menus (rule 4); the smithy is a room of its own (#1186), with the anvil, forge, quench trough and
grindstone as its parts (#2132).

**Then Ian:** "shit like the Loom from Vanilla should be subsumed into the modded stuff where possible." A vanilla
block's job moves onto the modded station that does it, and the vanilla block is hidden. The Tailoring loom
(`exile:loom`) becomes Chipped's loom table, with banner patterns as a step there (#2135); the other vanilla utility
blocks are swept by #2153. A vanilla block stays only where nothing modded does its job (the joinery's grindstone).

**Grids stay for general crafting (Ian, 2026-12-03):** "the crafting grid can still be used, it's just for these
artisinal processes, I want something else." The joinery benches (workbench, engineering bench, grand assembly table)
are general crafting, so they keep their grids, tiered: a tier sets the ring the bench works to (3x3, 4x4 with its
grindstone and joinery, 5x5, 6x6 with the press and arm), cells past it lie idle, coins and the ring skills of #723
still inlay them, and grade and the soft botch come from the tier (`crafting/TierWork`). This revives #700 and #723 on
the tier mechanism. Trays and hands-on steps are for the artisan families (#2129-#2135); real carpentry (furniture,
joinery as a craft) counts as one, under the carpenter's shop (#1187). The tray's upgrade in place goes with it.

## The Splinter Matriarch's shatter and phase two ([#2047](https://github.com/cybersicilian/exilecraft/issues/2047), 2026-12-03)

Ian: "continue" (after slice 1). The plan's § The shatter and § Phase two, built; these are the defaults it left open:

1. **Routes home are two speeds, chosen by distance to a peg**: a splinter within 8 blocks of a standing strand's low
   peg runs up its line and home along it (0.6 block/tick); the rest crawl straight home over floor and walls (0.15).
   No full rail graph yet: this keeps the plan's point (a web cut down sends the swarm crawling, so more break and more
   of her comes off) without one.
2. **With no strand standing she shatters and reforms on the floor at the centre**, not at the knot (there is nothing
   to hang from); a strand snapped under her mid-shatter does the same.
3. **Only a blow breaks a splinter**, or her calling the stragglers in: walls, water and falls never do, so no splinter
   takes her health without someone's doing.
4. **Her exposure (×1.25 for 30 ticks) follows every reform**, the converge's too, not only a shatter-run's: wait where
   she is going is the one lesson for both.
5. **A shatter-run goes to another strand, or to the floor 4 blocks short of her target** (30% of runs, or when no
   other strand stands); walls are not run destinations: she reaches them by her own scramble when no strand stands,
   and in phase two leaves them only by a run.
6. **Converge splinters can't be hit** (only a ridge on a line stops one, #2048), and the converge comes at most every
   15 s.
7. **Phase two keeps her floor bite and her phase-one strikes** (pounce, venom, web, brood): the plan's table lists
   brood; the abilities Ian asked for apply in every phase.
8. **The splinter is its own entity** (`exile_frontier:splinter`), drawn from the splinterling's model as the plan
   says, rather than a flag on the splinterling: it shares nothing of the splinterling's behaviour. No bestiary page:
   it is a piece of her.

## The Splinter Matriarch refined: stances, grip, a swarm of her own (2026-12-03)

Ian: "Let's start refining the Splinter Matriarch boss fight". Once her wall abilities were in, she could use all nine
of her phase-one moves from her web, a wall or the floor, so snapping her strands only took two moves away. Ian's cards:

- **Split by stance.** On her web: volley, drop-bite, brood (pluck with #2048). Off it: pounce, venom spit, web shot,
  brood, and her bite on the floor. Which strands a group leaves standing decides which of her moves it faces.
- **Legs are her grip.** Four legs gone and she can't hold a strand or a wall: she falls Dropped and fights from the
  floor. Melee gets its own road to her drop windows beside the pegs (rule 13, many roads). The shatter's reform
  regrows them. This replaces #2096's "no pounce on four".
- **Phase two is the swarm's own:** shatter-run, volley II, converge, pluck, brood, plus her bite.
- **Defaults confirmed:** the fixed heart-hollow arena, broken splinters costing her health (12% at most), and
  Shardglass's Unbinding.

The shared piece: `BossParts.mend` and `Limbs.regrow`, so any parted boss can heal a broken zone or regrow its limbs.

## Skill passives reworked (2026-12-03)

Ian: "each skills passive bonuses needs reworked and rebalanced to be better", then: "there may be overlap between
skills, and higher priority skills get more general passive bonuses, while lower priority skills get more specific
(but often times, more specialized and higher value) bonuses". docs/progression/passives.md, `tools/skills/passives.json`.

- **By default:** every bonus a skill's level raises is read by code. Most were text only (177 of 282); a data-read
  engine (`skills/passive/`, fourteen kinds: attribute, harm, damage, drops, dig speed, use speed, healing, noticed
  later, shot speed, stamina, wear, effect time, ingredient back, or a system's own) makes a new one data only. 42 rows
  still wait on their system (#1001, #916).
- **By default:** the figure follows the skill's importance rank: ranks 1 to 3 take the standard figure and reach
  widely (Mining every pick break, Hunting every beast, Construction's reach always on); rank 4 takes 1.5 times it and
  rank 5 about twice, each on one source or situation (Digging's shovel 75%, Doing Time bare-handed 100%, Pest
  Control 100% on vermin). `passives.py --check` holds every row to the ladder.
- **By default:** overlap is allowed and adds up; accidental copies were moved to their own skill (the chest find is
  Rummaging's, not Exploration's).
- **By default:** digging speed is an attribute now, so the client digs at the speed the server decides (the old
  server-only bonus was never felt); one or two bonuses per skill; #1485's attributes went where the verb is
  (Mining underwater, Construction reach, Swimming breath and speed, Agility safe fall and step height; Falling
  raises safe fall twice as far).
- **By default:** new small readers: Farming replants a ripe crop for a seed, Hugging heals the one you hug, a lick
  of salt gives stamina back, a night's sleep heals, a fed bird may drop a feather, a sneeze shoves what's in front.

## The economy runs live in SpacetimeDB, at full fidelity (2026-12-03, Ian's calls)

1. **Follow the simulation live.** Ian, of the economy page that read only the save file: "That's not what I
   specified; I specified that it should follow the simulation live using SpacetimeDB." The economy has its own
   database on Maincloud, `exilecraft-economy` (`libs/exile-sim/economy`). The page subscribes with the SpacetimeDB
   client SDK and redraws as rows change. The save file is a labelled fallback, and sample towns always sit under a
   "Sample data" banner.
2. **The simulation is the truth.** Ian: "When the chunks aren't loaded, the simulation should still continue; and when
   the chunks are loaded, it syncs to what the player sees, but the point is the simulation should be high fidelity to
   'reality'."
   - The database runs every person's day on the game's clock (`econ::life`): work in station steps paced by level and
     mood, wages, eating, buying from their own purse, caravans that take the road's time.
   - The game sends its shape, its clock and its players' changes, and reads stores, treasuries and purses back.
   - A town read back no longer runs its own economy (`Settlement.SIMULATED`).
   - docs/economy.md § What runs where has the details and the simplifications, each with an issue (#2206-#2208,
     #2210-#2212).
3. **Publishing to Maincloud stays Ian's word**, asked in his own session before the first publish (docs/spacetime.md).

Defaults:

- A separate database, so the world-history module stays off Maincloud until #1773.
- Every table is public to read and written only by reducers; a world is shaped only by its owner and run only by the
  clock.
- The clock runs a hundred ticks every five seconds. It runs on from the game's heartbeat for a minute, then stands
  still while the game is off.
- 60 days of prices are kept.
- The market and wages are first come, first served, person by person.

## Knapping forgives as whittling does (2026-12-04, Ian's call)

Ian: "Knapping should be as forgiving as whittling". A strike into the head used to ruin the stone on the first
wrong chip; a knife cut into a whittled piece only nicks it. Knapping now takes whittling's rule as it stands:

1. **A strike inside the head nicks it.** The chip is gone and the head stays on its way. The stone breaks at the
   third nick (`KnapGrid.BREAK_AT`), which is `CarveGrid.SPLIT_AT`, so the two can't drift apart.
2. **The finished head is graded by its nicks**, by whittling's own table (`CarveGrid.grade`): clean is Superior (a
   masterwork chance at high Smithing), one nick Plain, two Rough. Without the grade a careless knap would cost
   nothing and knapping would forgive more than whittling. The head reads "Plain, knapped by …" (`Craft.KNAPPED`);
   one stamp (`Medium.stamp`) grades knapped, whittled and carved parts alike.
3. **Cycling heads** offers any head with fewer than three of its chips knocked off, so a nicked stone can still
   turn to another head.

By default: a knapped head records no missing pixels the way a whittled one does (`Carved`), because the 8x8 chip
grid is not the item's sprite. The grade is its record.

## Sticks: sneak-use lays one to whittle, a plain use plants a post (2026-12-04, Ian's call)

Ian: "make it shift click to lay down, normal right click to place as a stockpile". Before, a sneak-use with a stick
did both: it laid the stick to whittle only with a knife in the other hand, and otherwise planted a stockpile post.

1. **Sneak-use** a stick (or a bone) on the top of a solid block lays it to whittle or carve, with no knife in the
   other hand. The knife is needed only for the cutting (Exile Tinkers `act0/knapping/KnapEvents`).
2. **Plain use** of a stick on the top of a solid block plants a stick post, once the block itself has had its say,
   so a chest still opens and a stump still takes the stick (Exile Core `storage/StockpileEvents`, phase
   `ITEM_AFTER_BLOCK`).

## Duplicate and clashing grid recipes (2026-12-04)

Ian: "Go through and identify duplicate crafting recipes and remedy", and "Polymorph won't work unfortunately because
of how we've reworked the crafting system": our stations pick the recipe themselves, so two recipes that take the
same items leave one item unmakeable. `tools/progression/check_duplicate_recipes.py` reads the live recipe set (jars,
our data over them, failed conditions and recipe rules dropped, Almost Unified's rewrite and the station each recipe
falls to applied) and finds the clashes. By default:

1. **The most specific match wins** (`StationAssignments.pick`, both the stations and your own grid). A station's own
   recipe still beats one it can also do; then the recipe whose ingredients accept the fewest items; then the id.
   Vanilla took the first match in the recipe manager's order, so a narrow recipe (acacia logs to an acacia beam)
   lost at random to a broad one (any log). Now the narrow one wins on its own items and the broad one makes from
   the rest. This alone settled 233 of the 331 clashes.
2. **A duplicate goes** (the same items make the same item): kept is our own recipe, then the item's own mod's, then
   vanilla's, then another mod's; our rewrite of a mod's recipe (what a merge left) goes first. **A subsumed recipe
   goes** when another makes the same item from those items and more. Both are listed, each with the recipe kept, in
   `exile_core/exile/recipe_rules/duplicates.json` in the progression data pack.
3. **Our own clashing recipes take a distinct shape**: the rod holder is three sticks and string (the splint keeps
   two); the coffin has slab ends (a ring of planks is the chest); the Artificer's bestiary adds a bone (book, ink
   and feather is the book and quill); the betrothal ring is four gold nuggets and an amethyst shard (gold and
   amethyst is Iron's divine pearl).
4. **Mod bugs are fixed in place**: Rocketnautics' three regolith slabs used the stairs pattern (now a row of three,
   six slabs); Mystical Agriculture's mirrored flower-essence pairs are `cucumber:shaped_no_mirror`.
5. The clashes left between two mods' recipes (furniture pouffes and Handcrafted sheets, Hearth & Timber boards and
   Macaw's plank paths, Create Casing shafts and Hearth & Timber beams, ...) are listed in `known_conflicts` against
   their issue (#2231); `regen.sh --check` fails on any new one.
6. **#2231, first pass**: Handcrafted's sheets are three carpets (the thin cloth; three wool stays the pouffe and
   the sleeping bag); Macaw's plank paths are two slabs side by side (one slab stays the Hearth & Timber board);
   Create Casing's wooden shafts are three stripped logs in a column for twelve (Ian; two stay the beam);
   Macaw's louvered shutters are three slabs with a stick beside the middle one (three slabs stay Quark's vertical
   slab); the monstrous tire takes a full ring of rubber, the AP shell a steel tip set in lead. Cut: Quark's easy sticks (two
   logs are the grapevine stem), Farm & Charm's cooked beef from minced beef (it cooks to the patty), vanilla's red
   dye from a rose bush (it gives Candlelight's roses). Replacements are `exile_core:dedupe/<ns>/<path>` recipes,
   the originals in `duplicates.json`'s `remove`.

## MineTorio's map screen folds into the atlas (2026-12-04)

Asked whether MineTorio's radar map screen should go too, with its layers moved into the atlas, or stay as the
factory's own instrument, Ian answered "Fold into atlas" (#2105). What it did, and where it went:

- **Layers in general:** Exile Core's `map/MapLayers` takes marks, chunk washes and right-click orders from any system;
  the atlas and its minimap draw them (Wilderness `client/AtlasLayers`).
- **Charted nests:** the radar's pulse now charts every nest in its reach for the atlas (`pollution/NestChart`, one
  chart per dimension shared by all, as a Factorio force's map), drawn as the nest's block in a red ring.
- **Pollution:** Exile Core's air, as a sooty wash per chunk (MineTorio's own pollution is off). The client asks for
  the ground in view once a second, 16 chunks each way at most (`pollution/AirMap`).
- **Map tags and display panels:** read from MineTorio's map while the atlas is open (`compat/client/MineTorioMapLayer`).
  New tags are not made any more; the atlas's banners and landmarks are its pins.
- **Spidertron orders:** right-click on the atlas with a connected remote in hand; Shift adds a stop.
- **Trains:** nothing to fold; MineTorio's trains are cut (Create's run the rails).

## Seasons for players and towns (2026-12-04)

Ian: "If seasonal gameplay is going to be part of the game, then we need ways to mitigate and support it both from the
player but from the simulative NPC layer too." The design is [docs/seasons.md](../seasons.md). Asked as cards the same
day:

1. **Lean months: famine can kill.** Hunger lowers mood, the unfed leave, a famine is reported to the realm, and a long
   famine kills the starving, elders first; specialists eat first, a player's spouse eats from the player's house
   (#2239).
2. **War season: soft.** Spring musters, levies go home for the harvest, winter campaigns allowed at a cost in men and
   stores (#2240).
3. **Winter cold for players: keep it to storms.** No body-temperature system; winter presses through food, migrants
   and blizzards.

Made by default: monthly yields average 1, so a year's output is unchanged and only its timing moves (#2237); yield
sits on the commodity and applies to production from the land; one preserved good, `stores`, and one preserver trade
(#2238); the same season-scaled spoilage for players' rooms and towns (#84, #2207); no granary cap at first; no new
player block.

## Settings wholly in the Ledger (2026-12-04)

Ian: "I want you to skeumorphize fully the settings page as part of my journal." Made by default, closing #1417's
items 2-5:

1. **Nothing leaves the book but a shader pack's own menus.** Sodium's every video page, shader packs, resource packs,
   difficulty and its lock, skin layers, online switches and language are drawn on Settings spreads (Video, Packs,
   Game). Each shader pack draws its own option menus, so "This pack's own settings" still opens Iris's screen.
2. **The Mods link is cut**, under the no-mod-names rule; the title screen keeps NeoForge's Mods button.
3. **The pack's client configs get an Extras spread**, read from every Exile client config, so a new one shows up
   without a page of its own (named by `exile_core.ledger.settings.config.<file>.<path>`).
4. **The title screen's Options opens the book too**, with only its Settings chapter, over the panorama.
5. **Resource packs apply on page turn or close** (one reload), or at once from "Put them in now"; sliders that rebuild
   (Sodium's, the configs') set on release.

## Streams fitted to the land, the way Streams Reflowing shows them (2026-12-01)

Ian, 1 Dec, after the running-water boot: "You REALLY need to be emulating the streams mod better". The gap, judged
from Streams Reflowing's public gallery and its config's descriptions (its code is still unread: its notice keeps it
to collaborators the author names): our streams sat in 3 to 5 block trenches on straight Bezier paths, as flat pools
with full-block steps, between stair-cut banks. Calls made with defaults (`docs/worldgen.md` § Water):

1. **Each stretch is fitted to the land** (`Reach`). The plan's 32-block cells say where water goes; the path between
   them takes the low ground (read on an 8-block lattice), winds within the valley floor, and its water follows the
   ground down: flush with the land, never rising. Trenches only where a ridge must be crossed. `bow` now scales the
   winding.
2. **Steps slope or fall** (`Spill`). A one-block step spills over the lower water as a sheet of flowing water (the
   surface slopes over seven blocks), two or more falls as a curtain into a plunge pool. Every block holds what
   vanilla's spreading would give it, so nothing moves when a chunk wakes: fluids stay finite and still at rest.
3. **Shores read as old water** (`Shores`): bars and islands on wide reaches, gravel and coarse dirt at the
   waterline, grass back over cut dirt, bankside grass, ferns and (warm) sugar cane, lily pads on slow water, seagrass
   in pools. Vanilla plants only; no new blocks or materials. Banks are cut only where ground is steeper than one to two
   blocks a block (the lean wanders), not stepped into a fixed stair.
4. **A denser network:** `stream_area` 8 (was 12), so most small valleys carry a stream as in the gallery. Widths
   stay as Ian set them (about 4 blocks at a head).
5. **Alive on the client** (`client/stream`): foam and spray at falls, bubbles and froth riding the current, leaves
   and twigs drifting down, a fall's roar, all from vanilla's block sampling on low odds with particle caps; our own
   sprites drawn by vanilla's rules.
6. **Not done:** a frozen stream's steps stay as ice terraces (a sheet over ice would run off); Sodium's look at the
   turned flow is still unchecked (#1579).

## Rivers in valleys: wider, cut banks and floodplains, gorges and true falls (2026-12-01)

Ian, 1 Dec, after the fitted-streams boot: "Those are still very unimpressive rivers compared to the streams mod",
then "Look at the bytecode of the river mod for its generation techniques and use that as inspiration". Streams
Reflowing is all rights reserved and its licence forbids reverse engineering, so its bytecode stays unread. The
techniques come from delvr's original Streams instead (MIT, github.com/delvr/Farseek-Mods, read as source and not
copied), and the targets from Streams Reflowing's public gallery: wide rivers whose whole surface runs, streams in
winding valleys with stone showing, tall waterfalls into pools. Calls made with defaults (`docs/worldgen.md` § Water):

1. **Wider:** about 5 blocks at a head, 9 at 100 cells, 11 for a river, 24 at the widest (`min_half_width` 2.2,
   `width_scale` 2.4, `width_area` 100, `max_half_width` 12); up to five deep.
2. **Valley sides by the bend** (`Reach.rise`): a straight run's side rises about a block a block; a bend's outside is
   a cut bank up to 2.5 a block, its inside a floodplain level with the water before it rises gently. This is Streams'
   meander cross-section. Cut at most `tunnel_cover` by the water, tapering to nothing 12 blocks out, so it never
   leaves a step where it stops.
3. **Gorges, not culverts:** `tunnel_cover` 8 (was 5), so a stream cuts open through more ground before it tunnels.
4. **True falls:** where the land falls steeply the profile reads the ground itself rather than the 8-block lattice,
   so a stream holds to a cliff's lip and falls from it (it used to cut a stepped notch). A fall of three or more digs
   its plunge pool half as wide again as the stream (Streams makes falls of three or more, with pools).
5. **Kept as they were:** running water's heading and the spill sheets (they already give the flowing, sloped surface
   the gallery shows); the particles; bars and islands.
6. **Not taken:** Streams' alternating meanders by cell parity and its fixed-level segments (our reaches follow the
   ground); its invisible air-flow blocks (our water block keeps its own heading).

## Streams branch meets main: widths and two kinds of shore (2026-12-04)

The streams branch (fitted reaches, valley sides, stream shores) and `main` (#1579's widths, #1581's flowing rivers,
#2243's lake shores) changed the same knobs apart. Calls made with defaults:

1. **Widths are #1579's** (Ian's later word, 2 Dec: "generally wider"; only creeks as narrow as 4): half-width
   0.4 + 1.7 a square root, 32 at the widest, a test holding it (`onlyHeadwatersAreNarrow`). The branch's 1 Dec
   widths (5 at a head, 24 widest) are dropped.
2. **The branch's denser network and deeper cuts stay**: `stream_area` 8 and `tunnel_cover` 8 (gorges). `width_area`
   follows `stream_area` to 8, so a headwater is still about 4 wide; a river (200 cells) comes out about 18.
3. **Two shores, two classes**: `Shores` dresses a stream's banks (bars, islands, grit, plants); `LakeShores` raises a
   rim of land round a lake standing over lower ground. Lakes are painted from `Channel.lakeAt` before the valley
   sides are shaped, so a lake's columns are never cut as a stream's bank.

## Carts like Eco: controls, weighed holds, visible loads (2026-12-04, Ian's call)

Ian: "vehicles like this really should work like eco"; "keep storage balanced like in eco and limited; and have it be
visual". Details in `families/vehicles.md` § "Carts work like Eco's"; check in a client: #2246.

1. **Use the vehicle, no hidden key.** Use takes hold or lets go (the horse you ride, if you ride one); sneak-use
   opens a goods cart's hold; a cart someone else draws seats you. Astikor's R stays as a shortcut. Driving from a seat
   with WASD (Eco's other half) declined: pulling on foot already steers it.
2. **Slots and weight, in stone blocks.** Barrow 9 / 48, hand cart 18 / 96, supply cart 27 / 256; metal 2, stone 1,
   wood ½, soft ⅒, items 1/16 (ingots ¼). Guessed from the block's sound, tags override. Defaults applied; tune in
   `VehicleKind` and `#exile_core:load/*`.
3. **A load drags**: up to 30% slower at full, 60% for a person pulling the animals' supply cart.
4. **The load is a pile as big as the weight**, layer by layer from the middle out, heaping over the boards when full.

## Unwired perks stay in the draft (2026-12-04, Ian's call)

Only 138 of the 1,194 skill perks act yet; the rest are deferred in `exile/perk_status/deferred.json` under #1818-#1821, #1837 and #2233. Asked whether the level-up draft should deal only perks that act until the rest land, Ian said "No, keep offering". The draft keeps dealing every eligible perk; each one's verb lands under its issue. Feats are all wired (38 of 38, `check_traits.py`).

## Structures from models; Olsyippius, Grand Aester, the Mines of Thanok (2026-12-04, Ian's calls)

Ian: "we need to build out more structures and structure diversity. could we do 3d modelling with chatgpt and then
convert those into structural analogues and create that into a workflow?", and three places to flesh out. Workflow in
`docs/structures-from-models.md`; places in `docs/places/`.

1. **The workflow** (default): ChatGPT draws the concept and an orthographic view (it makes no meshes); the mesh comes
   from image-to-3D (Blender MCP `generate_3d`) for rough masses or from a Blender kit for regular architecture;
   `tools/structures/mesh_to_blocks.py` turns it into a vanilla template with stairs, slabs and walls from half-block
   cells and materials from a per-site palette. Placing templates in worldgen: #2262; first real model: #2263.
2. **Olsyippius is a free port** (by card): harbour houses answering to no faction; Companies' realm houses can take
   a seat. Its verb is *ascend*: the one built road from the sea to the Welkin (#2265).
3. **The Adherents are the faith of the returning Light, a fifth core faction, and the Vigil hides inside it** (by
   card). Grand Aester's verb is *absolve*: pardons through the crime system's pardon (#2266).
4. **Thanok's underclass are Runehands**, the existing species (Ian: "runehand instead of dwarf"), so realms rule 5
   stands. **Their overseers serve Kaplan's Core** (by card): Thanok's iron goes down to the Hearth. Its verb is
   *unchain* (#2267).
5. **Terraced capitals** (default): Grand Aester and Olsyippius's tiers share one new `CityPlanner` layout (#2264).
6. **Claude models, ChatGPT draws** (Ian, 2026-12-04: "use ChatGPT and you start modelling it yourself"). No
   image-to-3D: ChatGPT draws the concept, elevation and an architect's sheet; Claude scripts the building in Blender
   from `tools/blender/kit.py`. The first piece, the Basilica of the Lens, closed #2263.

## Rhev Boul's Emporium (2026-12-04, Ian's calls)

Ian: "Rhev Boul's Emporium of Mystical Supplies and Sundries is a magical store that can appear through any door
randomly on occasion." Built in Exile Legends `emporium/`; [docs/emporium.md](../emporium.md).

1. **The door rules are Ian's** (his words): never behind the same door twice, never within 4 chunks of the last door,
   never two at once, never twice within an in-game week, and open until everyone has left the shop. In code
   (`DoorRules`), not data.
2. **The stock is random junk** (Ian: "a vast variety of random crap a la Terraria's Traveling Merchant ... imagine a
   dirt block with Infinity on it"): any obtainable item up to the shopper's act (one lot may be from the next act),
   with absurd enchantments, grand names and provenance lines. "Nothing strictly overtly useful."
3. **Curios kept** (by card): Lawn Flamingo (draws his door), Disco Ball (townsfolk dance; their town's mood +5 next
   day), Kazoo (farm animals follow you for 30 s). The other thirteen proposed were declined.
4. **An intro cutscene** (Ian: "rhev boul needs an intro cutscene"): once per player, first visit, boss-intro bars
   and a name card, "Rhev Boul, Purveyor of Sundries" (default: a Borderlands character card played for laughs).
5. **Defaults where Ian skipped the cards:** coins only (no odd bargains); a blow gets you thrown out and banned for 90
   days, he can't be hurt in his shop; first act 1; a 2% chance a door, ×4 within 32 blocks of a flamingo; markup ×3.

## Formed multiblocks (2026-12-05, Ian's cards)

Moved to `docs/progression/design-calls-multiblocks.md`.

## Emergent dungeons: delves from the history (2026-12-05, Ian's card)

Ian: "Emergent dungeons and questlines." Every storied site the history leaves is planned as a delve (`story/delve`,
[docs/emergent-dungeons.md](../emergent-dungeons.md)); his calls on how they are held and built:

1. **Who holds a delve with no beast: its own dead** (recommended). The named dead in its graves rise as restless dead,
   so the fight is the history's. Lairs keep their beast. Issue #2346.
2. **Which sites: every storied site, with interiors in a dimension of their own** (Other): "I'm cool with storied
   sites getting it, but I'd actually consider doing interiors in a special interior dimension that connects to rooms
   by immersive portals and is quasi procedurally generated." Read as: the shell stands at the site in the overworld;
   its doorway is an Exile Portals window (our constrained see-through portals, #1572; Immersive Portals stays out,
   #1228) into a plot in an interior dimension, as factory buildings do, where the rooms are laid from the delve's
   plan with seeded variation. Issue #2344.
3. **Builders: template shell, code rooms** (recommended). Shells are templates per shell and culture
   (`template_site`, structures from models); rooms are laid in code from the plan.

## Multiblock plans (2026-12-05, Ian's card)

Ian: "we do need a standard way to go ahead and actually start facilitating multiblock management - some sort of
blueprint viewer (ooh, can we use minetorio's blueprint system?)". The full text is in `docs/multiblocks.md` § "Plans:
one viewer for every multiblock". Issue #2376.

1. **MineTorio's blueprints are the viewer and the builder.** An adapter in `exile-compat` turns each definition in
   `exile/multiblocks/` (with #2298's sized templates) into a MineTorio blueprint. Players get its 3D preview, its list
   of blocks needed and its ghosts. Exile writes no viewer of its own, and MineTorio's jar is not changed.
2. **Plans from Act 1** (by card). A read-only plan book, one page per multiblock (and per size), made from paper and
   charcoal at the workbench (default). It places ghosts that the player builds by hand, so the Act 1 kiln and bloomery
   can be planned. Capturing and editing layouts and robot building stay at Act 6 with MineTorio's blueprint (#1336).
3. **Defaults:** each tag key becomes the tag member the player carries the most of, or the tag's first member if
   they carry none. A page copies out as a blueprint code for Act 6 books and the library. The cue kit's `want` ghosts
   still serve frames started without a plan.

## Liquid Resonance is harvested and made (2026-12-05, Ian)

Tracked in #2387.

Ian: "liquid xp should be a harvestable and producible good, and this is actually one form of 'infinite' I'm fine with
ahead of act 7". The pack's liquid XP is Liquid Resonance (CEI's `create_enchantment_industry:experience`, R7 and
R10). Until now it was made (the interim mixer recipe, the garden, the blood altar) but never harvested: no XP orb
spawns (rule 8) and the Experience Lantern was cut. Calls made, defaults applied:

1. **Rule 5 gets a second exception, for the fluid only.** Liquid Resonance may come from an endless source before
   Act 7, as the cobblestone generator does. Nothing else loosens: a kill room's drops, infinite water and lava, ore
   generators and duplicators keep their Act 7 gate. Later passes must not cut the lantern or the berry recipe as
   "infinite before Act 7" (README rule 5 names them).
2. **Harvest: the Experience Lantern, back at Act 3.** Options were (a) CEI's lantern fed by Core; (b) the mechanical
   grindstone as a mob grinder (CEI 2.4.2's grindstone only hurts a player who touches it, so it would be a new
   machine); (c) turn CEI's deployer and crushing-wheel XP back on (they drop experience nuggets, which are cut).
   Applied (a): no orb joins the level, and Exile Core (`compat/resonance/ExperienceLanterns`, from
   `event/VanillaXpRemoval`) pours what the orb carried into the nearest lantern within 8 blocks, 1 mB a point (CEI's
   rate), then the next lantern; with none in reach it is lost as before. Every XP event feeds it: a kill, a mined
   ore, a smelt, breeding, fishing. Players still never gain or spend vanilla XP. Recipe: resonium dust over glass over
   a copper casing (CEI's took an experience block and a sponge, both gone), Engineering 15. The Experience Hatch stays
   cut (it drained player XP). GameTest `ExperienceLanternGameTest`.
3. **Produce: Resonance Berries in the heated mixer.** 4 Resonance Berries (Ars' sourceberry, an Act 0 bush) make
   50 mB, with no water (water is finite, `docs/worldgen.md`). Options were berries, or making the amethyst + lapis
   recipe renewable; berries won because they are a crop the player already grows, so a berry patch is the endless
   source the exception allows.
   The amethyst + lapis recipe stays until Resonium refining replaces it (#81).
4. **A good.** The Liquid Resonance bucket joins the `resonance_goods` commodity, so towns buy and sell it.

## Vanilla work blocks out, every multiblock upgraded (2026-12-05, Ian's cards)

Recorded in [design-calls-upgrades.md](design-calls-upgrades.md): cut all 14 vanilla work blocks and move their
verbs; per-act upgrade grades with Oritech's addons as Act 7 (an exception to rule 2, for upgrades only); every
multiblock family on Oritech's model; rework a structure rather than shrink a multiblock.

## Vessel trait materials (2026-12-06, agent default, #2401)

spellcraft.md names an obsidian shaft for Heatsink and raw Resonium for Unstable; neither is a Tinkers material with
vessel stats. Defaults: **Heatsink** goes on the scorched stone shaft (the Foundry's fired stone, the nearest to
obsidian among shaft materials), **Unstable** on the shardglass crystal ("grown in shards"; it had no trait). Copper,
silver and starglass take theirs as written. Swap either by moving one perStat line in its material's traits file.

## Combat balance and the difficulty curve (2026-12-06, Ian's cards)

Plan in [balance.md](balance.md). Four cards:

1. **Curve: steep rise.** An on-band fight gets about 25% harder each act (hits to kill and hit share each x1.118 an
   act, about x3 by Act 10), on top of new threat verbs each act. Agent caps for fairness: a common's hit never passes
   35% of on-band health, a bruiser's 50%; past them the rise goes into hits to kill. The caps hold on band only (Ian,
   2026-12-06): a mob massively above your level may hit far harder, up to a one-shot. Options were gentle (~10%),
   steady, steep.
2. **A mob's level comes from the place first** (biome, structure, dimension, globe distance), the entity band as a
   fallback, never the player's act. Options were place first, mob type only, follow the player.
3. **Normalise every hostile mob** to its role's window at its level on spawn, keeping its own health/damage ratio.
   Options were normalise all, outliers only, a flat 1.045^level multiplier.
4. **Party scaling for ordinary mobs: more of them and tougher** (Ian's own answer; the options offered one or the
   other). Agent defaults: per extra player within 48 blocks, capped at four, groups +35%, health +25%, elite chance
   +5 points; damage unscaled.
5. **Mob levels run 1 to 999** (#1835, confirmed by card; the option was keeping 1-100). Agent defaults: act bands
   are the old ones times ten (Act 0 1-50 ... Act 10 850-999), lining up with the globe's `ring_levels`; rarity gates
   move with them; the XP gap compares a weapon skill with the mob's level divided by ten.
6. **Raise boss health** (Ian's card, over shortening the early windows). Every built boss goes to the low end of its
   act's solo window in yardstick.md: Tolling Ring 320 to 1000, Matriarch 360 to 1150, Keeper 900 to 1650, Regent
   1400 to 2400, Orrery 480 to 2100, Vohr 2400 to 4100, Selenarch 3000 to 4500, Kaplan 4800 to 4850.
7. **Progression rises over the tiers, like Terraria's** (Ian: "we need content and progression to span and increase
   over tiers, much like Terraria's"). README rule 2 now says numbers rise too; a tier that is only numbers is still
   cut. Agent defaults for the target road: x1.35 player damage and x1.2 effective health an act from Act 0's kit
   (`budgets.json` `target`). Mobs and bosses follow the target only as each act's gear reaches it (#2482).
8. **Expand mobs and weapons substantially** (Ian, to fill the road). By card: **about 400+ hostile mobs, each
   spanning several acts** (a page's `"acts"` span; floor 40 met per act, an agent default); **families plus ports**
   (our families add a behaviour per form; ports for breadth; Moon and Reach rosters ours); **3+ Artefacts per
   archetype an act**; **a few new weapon forms**, only where an archetype has a gap.
9. **Artefacts** (Ian: "unique weapons should truly be unique to the server. once a unique weapon is created, nobody
   else can have it. They should be classified as 'Artefacts'"; then: "craftable or findable or purchasable, and if
   they are craftable, are subject to the quality system"). Crafted Artefacts take the parts' grades and fit; found
   or bought ones roll a legendary grade. Agent defaults: a server registry with a stack id, duplicates removed, graves
   as usual, a lost Artefact returns to its source after 7 in-game days; today's five prefab weapons stay prefabs.

## Streamlining merges (2026-12-06, #2490; Ian: "Do all the merges")

Agent defaults made while merging systems; each can be overturned.

1. **One regard rule (M3).** Every standing moves by `Regard` (libs/exile-rules `regard`): a deed's delta, good deeds
   grown by warmth, a point a day back toward rest, the same levels and price factor. A townsperson's regard for a
   character stays on the townsperson; a town's standing with a faction stays Legends' `FactionStandings` (its tiers,
   gift allowance and locks are its own). Everything a character holds toward a faction, house or figure is a row of
   Core's `RegardLedger`: #2112 and #2314 build there. Crime heat is not regard.
2. **One ask model (M4, #1847).** Every quest giver's asks are `Ask` records through Core's `Asks`, which alone sets the
   "!" and "?" marks. Party credit, decided once: bounties, hunts and undertakings credit the whole party (Ian's card of
   2026-12-02: party shares "Questlines and bounties"); goods handed in (relief, deliveries, errands, commissions,
   callings) credit whoever handed them.
3. **One machine-upgrade reading (M2).** Every boost a machine takes is an `UpgradeEffect` read through
   `MachineUpgrades.stats`: the multiblock's neighbouring upgrades, Oritech's addons, a drive shard (+50% speed each)
   and echo core (+1 yield) in a slot, and Overclock (doubles the draw). Create's stress, Oritech's rate and output and
   pollution all read that one figure. CelesTech's chips are the same kinds at Acts 8-10
   (`machine_upgrades/celestech.json`: speed +75/100/125%, efficiency +75/100/125%, capacity +100/150/200%, yield
   +15/20/25%); its throughput, cadence, fleet and hold chips stay its own, as they do not boost a machine's work.

4. **World-update baseline is provisional (#1568, 2026-12-06).** `datapacks/tools/check_world_updates.py` subtracts a
   baseline of the placed features the first shared world was generated with. Ian has not cut that world, so the
   baseline (`datapacks/tools/world_update_baseline.json`, `"cut": false`) is today's 113 features and the check fails on
   any feature added after it without a world update. When the group keeps its first world, re-run
   `--write-baseline` then. `--warn-only` is there if the check must not block.
5. **Two systems per flora species is a ratchet (#1879, 2026-12-06).** 126 of 450 species fed fewer than two systems, and
   giving each a second use is 126 content pieces nobody has asked for. `tools/progression/species_exempt.json` lists
   those 126 with the reason; `check_foods.py --species` now fails only for a new species that is short and unlisted, and
   warns when a listed one has since gained a second use. `regen.sh --check` passes again. Shrink the list as families
   land; never add to it to pass a new species.

6. **Boss health convention (#2254, 2026-12-06).** Every boss plan states health as the solo base, before Exile Core's
   monster-level multiplier; the group factor 1 + 0.75(n - 1) (x3.25 at four) is code's, and a plan may bracket the
   four-player figure as a read-out. This matches `AttackDirector` and most plans; the Matriarch, Thrummother and
   Mossback plans were the ones that quoted four-player figures, and now lead with solo. Default taken; Ian can still
   rule the other way.

## HarvestCraft 2, deduplicated (2026-12-07, #2494; Ian: "take them all, deduplicate, and make it cohesive and coherent with all of the systems. But I also want a wild-garden foraging block, yeah.")

Agent defaults made fitting Pam's HarvestCraft 2; each can be overturned. Data: `tools/progression/generators/food/harvestcraft_table.py`; the fit: `fit_harvestcraft.py` (`--check` to verify; rerun with `--index` once a content index holds the HC2 jars, #2522).

1. **Four modules in, Fantasy out.** Crops, Trees, Food Core and Food Extended have NeoForge 1.21.1 builds and are in as packwiz metadata entries. Fantasy has only a 1.21.0 build: left out (#2520). ARR, modpack use with credit: credited in `pack/ROSTER.md`, never in game; no art reused or renamed.
2. **One crop each (rule 1).** 42 HC2 crops the pack lacked are kept (amaranth to zucchini, `CROP_KEEP`). 36 are merged into the crop the pack already had (`CROP_MERGE`: Farmer's Delight, Farm & Charm, Delights, Vinery, Fruits Delight, Create Cafe, Herbal Brews, Garnished). HC2's recipes still work: they read `c:crops/<stem>` and `c:seeds/<stem>`, which now hold the kept item. Cotton, jute, kenaf and sisal merge into flax, the pack's one fibre crop.
3. **Fruit trees settled per fruit (reopens "fruit trees and grafting").** 26 HC2 trees merge into a fruit the pack has (Fruits Delight's orchard, Garnished's nuts, Alex's Mobs' banana, Vinery's cherry, Autumnity's syrup for maple; durian into Fruits Delight's durian flesh). 21 are kept (`TREE_KEEP`, apricot to vanilla) as Dynamic Trees species on a stock wood that fruit in one season. They have no leaves of their own to take a scion from, so for now they come true from seed rather than by grafting; their own woods, leaves and grafting are #2521. Spiderweb and paperbark trees are cut (string and paper have their roads).
4. **No hole while the species wait.** The Dynamic Trees species need `dt_species.py` run against the HC2 jar (#2522). Until then HC2's own saplings stay visible and its tree worldgen stays on; the fit hides the saplings and switches HC2 tree worldgen off by itself once the species files exist.
5. **Dishes: the Delight's dish wins.** 96 HC2 dishes and pantry items that duplicate one the pack has are cut into it (`DISH`, `FORMS`), and every recipe that took them takes the kept one (`ingredient_swaps/harvestcraft.json`). The rest are kept at the prep table: Food Core at Act 1, Cooking 5; Food Extended at Act 2, Cooking 10. Nutrition, tiers and groups come from Exile Core's food data (`foods/pamhc2*.json`).
6. **Nine HC2 utensils kept as grid tools** (bakeware, cutting board, juicer, grinder, mixing bowl, pot, roller, saucepan, skillet). They are tools that stay in the grid while a prep-table recipe is made. They do not make a second kitchen beside Farmer's Delight's, so they don't break rule 1. Three HC2 shortcut recipes are off: bread from grain, string from fibre crops, and flour from any plant.
7. **Twilight Forest's raspberry and blackberry merge into HC2's** (`twilight.csv`), so there is one of each berry; the Twilight bushes drop the kept berry.
8. **The wild garden is ours (the leaner way).** `exile_wilderness:wild_garden` is one block whose `kind` (windy, shaded, soggy, frost, arid, tropical) follows the biome tags. It ripens in its kind's local seasons (`LocalSeasons`). You forage it with an empty hand when it is ripe. It rolls that garden's loot table (`gameplay/wild_garden/<kind>`: seeds, a few crops), gives Farming XP (`skill_xp/exile_wilderness.json`), and ripens again later. Gardens placed from the Frontier out are `rich` and roll a second pool of the rarer crops (soft gate, no lock). HC2's six gardens are break-only blocks on fixed climate categories, so they are hidden (merge rows) and HC2 crop worldgen is off through a new reusable biome modifier, `exile_wilderness:remove_namespace_features`. Building ours is leaner than adopting theirs plus a skill hook and a season hook: it's one block instead of six, it reads its data and seasons, and it is one verb: forage a wild garden. The six garden textures are vanilla berry-bush placeholders until they are drawn (#2522).
9. **No Mystical Agriculture seeds for HC2 crops.** The pack's MA crops are material crops only, so food crops get none.

## Settlements on the town layouts (2026-12-07, Ian's ask and agent defaults, #131, #2508)

Ian: "I'm not finding any settlements or anything?", then "Let's start building out all of this content on top of the Millenaire work". His world had 18 towns, all converted vanilla villages roughly 700 blocks apart; the 480 blocks to the nearest one was enough that he found none.

1. **One builder, the Millénaire one (Ian).** Settlements are town layouts started at generation as Kinniken's villages start (hall, then first buildings), then grown by the town. #131's own house kit and climate sets are not built: the converted plans already give each climate its look (layouts are drawn by biome, #2535).
2. **Sizes (agent default).** Options: (a) #131's steading/hamlet/hub as distinct builders; (b) one builder with a size. Applied: (b). A steading is one homestead (a start building with beds) and no hall; a hamlet is the hall and two start buildings; a hub is the hall, every start building and three core ones. Settlers at most 2, 5 and 10, never more than the beds.
3. **Density (agent default).** #131's per-ring counts (Wake 8/2/0 and so on) predate the globe and would give about one settlement per 1,500 blocks, sparser than today. Applied: globe spreads of 320 blocks (steadings), 576 (hamlets, 10 chunks from a hub) and 1,440 (hubs, between 1,200 and 7,800 from the Foundry); a candidate is kept only on dry, fairly level land. Change the three `settlement_*` structure sets to retune.
4. **Vanilla villages stay until ours are seen (agent default).** The code is unbuilt; switching vanilla villages off first could leave a world with no towns. #2698 switches them off after the boot check (#2697).
5. **Ledger on the sign point (agent default).** Commons' Town Ledger stands on the hall's first Millénaire sign point; a hall with no sign point has none (Commons founds the town anyway).

## Millénaire towns: pack data, pack blocks, Peoples cultures (2026-12-07, Ian's calls and an agent default, #2508)

1. **Converted plans are pack data (Ian).** `tools/millenaire/convert.py` writes into `datapacks/exile-world/data/exile_command/` by default (287 blueprints, 1,245 stages, 32 layouts; about 4.5 MB), where `role/growth/Blueprints` loads them; the data pack rides in the dev jar. His files are never committed, and neither is the name engine's text drawn from his namelists (it goes to `build/millenaire/`). Credit is in `pack/ROSTER.md` only.
2. **His blocks become pack blocks (Ian).** `tools/millenaire/block_map.json`: thatch is Quark's, timber frames and painted brick are Hearth & Timber's, dirt walls are Supplementaries' daub, paths are Macaw's and Stoneworks', beds are Let's Do Meadow's, and carved, ornamented, tiled and mosaic blocks are Chipped looks of the pack's mud brick, sandstone, terracotta, snow, ice, bone and glass. Vanilla blocks the pack cuts or holds late are mapped too: quartz (Act 4) to calcite, gold (Act 2) to a Chipped terracotta, the furnace to a campfire, the crafting table to the crafting stump, the anvil to the iron anvil, the cauldron to the clay one. Every target is a kept ledger row; each stage records the act its blocks need (`act`), Act 0 or 1 for all of them. Act 1 comes from the biome woods (spruce, dark oak, acacia, jungle) and mud brick.
3. **Menders raise the buildings (Ian).** No builder trade or role: `BuildWork` hands a stage to the `PlanBook`, and the town's menders (the builder trade's townsfolk role, `command_roles/townsperson.json`) raise it from the stores.
4. **Styles to Peoples cultures (agent default).** Options: (a) every style to Settler; (b) Settler for the farming styles, Starwatch for the Mayan (its observatory and pyramids); (c) one culture per style. The Peoples cultures are Settler (the survivors who keep towns), Starwatch (the astronomers), Artificer (a dead order) and Hollowed (raiders), so only Settler and Starwatch keep towns. Applied: (b), the `peoples` table in `tools/millenaire/trades.json` (Norman, Byzantine, Indian, Japanese, Seljuk and Inuit to Settler; Mayan to Starwatch); `--peoples` overrides a style. Every town names in Settler today (`CommonsTowns.culture`), so the Mayan layouts wait for a Starwatch town.
5. **Builders level and clear by hand (agent default, #2519).** Options: (a) skip uneven sites, as before; (b) port his terrain planner; (c) the town's builders cut and fill. Applied: (c). `Sites` takes ground rising and falling up to 5 blocks, at the footprint's median height; before a stage goes up, `BuildWork.groundwork` plans every block in the way (and, for a first stage, earth above the level) as a plan for air in the `PlanBook`, which a mender walks to and takes down into the stores, and fills hollows with dirt from the stores. Nothing is set or taken free. The growth purse does not count the dirt a fill needs; menders wait for it like any block.
6. **Plan points wired three ways (agent default, #2519).** `SitePoints` turns a standing stage's points into the world. Store points (his main and locked chests): their container counts among the town's stores wherever the building stands. Work and furnace points: the town's station search (`TradeStations`) also looks beside them, so stations far from the centre are worked. Stall points: in a town with no Market Hall, a shopkeeper whose trade the building houses stands at its stall at the market hour (`MarketHalls.stalls`, set by Exile Command); a hall still wins. Bed, door, sign, soil and the rest are read but not yet wired.
7. **His orientation codes are 0 north, 1 east, 2 south, 3 west (checked, #2519).** The door points (his path starts) of the converted plans lie on the side each code names (`test_convert.py` `Orientation`).

## Perk design calls (2026-12-06, Ian's cards, #2421)

Nine perks the perk sweep could not wire without a ruling. Each was put to Ian as a card; his answer is applied.

1. **Mining's Chalk Marks: cut (Ian).** The Chalk mod already draws arrows. Its Delver slot (level 5) went to **Way Back** (Ian's pick of three): underground, your own footsteps leave faint marks for ten minutes that only you see, as private particles, with no item (`skills/WayBack.java`).
2. **Farming's Cold Frames: cut (Ian).** Its Grower slot (level 40) went to **Seed Saving** (Ian's pick): a ripe crop harvested by hand gives one seed as an exact copy of the highest-yield plant in its row (Genomics' `CropPerks`). It takes a seed's place and never adds one, so it is distinct from the level-99 unlock that keeps a line's genes exactly.
3. **Engineering's Fuse Box: self-resetting (Ian).** A breaker laid by a holder closes itself again 40 ticks after the fault that tripped it clears; anyone else's breaker stays open until it is thrown by hand. The placer is remembered (`PlacerPerk`), so this holds while they are offline.
4. **Alchemy's Salt Sense: two salts ahead (Ian).** Everyone sees the ghost of one salt's turn from Alchemy 10. The perk adds a fainter second ghost for a second pinch of the same salt (`SchemeHand`).
5. **Gemcutting's Swap Setting: one-step swap (Ian).** Without it, a full set of sockets has to be unset first. With it, one hammer blow at the vise puts the new gem in the last gem's place and hands the old gem back whole (`GemSetting`).
6. **Exploration's Core Samples: read the drill (Ian).** Immersive Engineering's core sample shows each mineral's saturation and the loads left only to a holder (`CoresampleRichnessMixin`). Everyone else no longer sees IE's richness lines.
7. **Gunnery's Two Guns: no dual wielding without it (Ian).** "NTGL shouldn't allow dual wielding without the perk." The off-hand gun won't fire without `gunnery.two_guns` (`NtglPerks.onOffHand`).
8. **Gunnery's Hip Brace: add the restriction (Ian).** Heavy guns (`#exile_core:weapons/heavy_guns`: gatling, launchers, ballistazooka, blazegun) stray badly fired on the move (`AimSpread.ON_THE_MOVE`); Hip Brace lifts it.
9. **Warding's Soothe: add hallucinations (Ian).** Resonance sickness now brings hallucinations for everyone who has it: footsteps, calls and figures that only the sick player hears and sees, more often the sicker they are (`body/ResonanceVisions`). Soothe, cast or applied as a treatment, calms them (`SoothePerks`, `IronsSoothe`).

## Perk sweep defaults (2026-12-07, agent defaults, #2421)

Agent defaults made wiring the remaining importance 1-2 perks. Each changes play for more than the perk's holder and can be overturned.

1. **Wet flintlocks misfire (Percussion Lock).** A `cgs:flintlock` fired in rain or water misfires half the time, the same click and smoke as a worn gun; Gunsmithing's Percussion Lock exempts its holder (`compat/guns/NtglGunsmithing`). Options: (a) the misfire for everyone, perk exempts (applied); (b) no misfire, and the perk gets another verb. A perk that only removed nothing would be a hole.
2. **Sleeping bags need Bedroll.** Laying out a Camping sleeping bag needs Tailoring's Bedroll (level 5) through `perk_uses/camping.json`; the ledger had it at Tailoring 1. It sets no spawn.
3. **Lockout covers any block entity but plain stores.** A name tag hung by a holder on a machine bars everyone else from using or breaking it (`superskill/Lockout`). Chests, barrels and hoppers (`RandomizableContainerBlockEntity`) are left out; signs, beds and furnaces can be tagged.
4. **Calls and Lures and Whistle share the goat horn.** One blow may lure the nearest studied creature (Exploration) and command your constructs (Summoning) at once if you hold both perks; a horn blown for a song does the same.
5. **Triangulate and Cartographer Royal use vanilla filled maps.** The Wilderness atlas (#1818) has no pin or charting layer yet; if the atlas becomes the only map, the two move there.

## The Anvil: one block, named and tiered by its metal (2026-12-06, Ian's card, #2558)

1. **Tinkers' anvil is the anvil (Ian).** "Subsume Tinker's anvils into the anvil line; tinker's anvils just become 'Anvils' of a certain material." Of two shapes (retire Tinkers' anvils into the pack's Iron and Steel Anvils, or keep Tinkers' block as the one anvil), Ian chose the second. The block carries its metal as a Tinkers material and is named "Anvil" (one_name pack), so it reads "Iron Anvil", "Bronze Anvil", "Steel Anvil". It forges, it is an assembly bench, and it keeps Tinkers' broad-tool and part-swap menu.
2. **An anvil works no harder metal than its own (agent default).** Its forging tier is its metal's own forging-row `anvil`: copper, silver, lead, electrum and rose gold 0 (soft anvils, without the stone anvil's Plain cap), iron, bronze and the bronzes 1, steel and harder 2. A metal with no forging row, or none at all (a structure's anvil), counts as tier 1. No new table: the metal rows already say how hard each metal is.
3. **Every forging metal makes one (consistency).** Three blocks of one forging metal over seared stone; each metal arrives at the act of its blocks, so the first Anvil is iron at Act 1. The block-texture recipe (which carries no metal) is off.
4. **Cut into it:** the pack's Iron Anvil and Steel Anvil (#2410's) and Tinkers' Scorched Anvil (the same anvil on scorched stone). Recipes gone, hidden; placed ones still forge. Structures, Millénaire towns, the foundry palette and recipe swaps place or use the Anvil; a placed one there has no metal and forges at tier 1 with Tinkers' default look.

## Cosmonautics' overworld sky (2026-12-06, streamline plan M15, #1882)

1. **Hide, below space (applied in f0e2ab0e, the streamline plan's default; Ian can overturn).** Create Cosmonautics draws its stars and nebula only off the overworld or with the camera at or above the build limit (Exile Compat `COSMONAUTICS_GROUND_UNIVERSE`, `cosmonautics.GroundUniverseMixin`). On the ground, the local sky (CelesTech's star field, turned by the globe) is the only sky. Options were (a) keep both skies, (b) hide Cosmonautics' below space. (b) saves about 11% of the render thread and removes a second, disagreeing set of stars.

## Ice and Fire prefab forms (2026-12-07, agent defaults, #2496)

- **Death worm gauntlets** are fishing-rod prefabs: the tongue hooks a creature and drags it in (Tinkers' own hook). Other road: a melee prefab with a lash-and-pull verb (new Java).
- **Lich and dread queen staffs** are vessel staffs born **Blighted** (blood-school spell hits wither 4 s per level; queen's at II). Fittings: 3 dread shards; 2 dread shards + dread key. Swap in Gravewax or Dreadvelvet once they exist (#2536, #2537).
- **Dragonbone pickaxe, axe, shovel, hoe and bow** are prefabs, not cuts (every piece, #1497): tools born Sturdy, the longbow born Power with one slot; the three blooded swords are separate prefabs (Sturdy + fiery, freezing or shock).
- Fishing spear and hippocampus slapper stay cut (vanilla material; a joke).

## Small hook stand-ins settled (2026-12-07, agent defaults, #2506)

- **Endoflame smokes like the kiln's hatch:** 2 air a minute while it burns (its burn time read by `compat/botania/EndoflameSmoke`), floating Endoflames too. Other road: a lower rate for a flower.
- **Farmer's Delight's cutting-board salvage is the one teardown.** The ledger waited on a Core "teardown" (#37), but #37 became broken-not-gone and nothing else takes furniture apart. Other road: cut the salvage recipes and leave furniture permanent.
- **ChemLib's Periodic Table is hidden:** the Chemist's Chart (#1122) does its job and its recipe was already off.
- **Palette stones get Chipped groups** (`chipped:exile/stone/<stone>`, `gen_chipped_stones.py`): Create's seven, gabbro, dolomite and breccia, each block's full-block looks only; chalk joins our stones' groups in exile_wilderness. The stonecutter is cut, so without these a palette stone had no way between its looks.
- **Every Compat's drawers:** taken as copying the Resonium oak recipe (Moonlight reads the overridden one); `EveryCompDrawersGameTest` proves it in a full-pack run.
- **Mechanical crafter patterns** are a system of their own (#2570), and Things and Misc's sails for every wood are logical completion's (#88): moved there, not stand-ins.

## Vanilla teardown hooks settled (2026-12-07, agent defaults, #2504)

- **A trial spawner runs 3 trials, then rests for good** (`world/DryTrialSpawners`, `trial_spawners` in `finite_world/rules.json`): it pays its last trial's reward and stays in cooldown, smoking, with no reset and no Bad Omen re-trigger. Options: 1, 3, 5 trials, or unlimited (`enabled: false`); or break or empty it when spent.
- **Mob spawning stays a hook on #21** (regional populations) rather than being cut; levels by ring and the never-spawn list are built.

## Demon Realm from the brazier (2026-12-07, agent defaults, #2505)

- **Two Ars tablets keep both of Neo Vitae's dungeon rites:** Breaching the Edge (`exile_core:ritual_edge_breach`, the Antechamber: blood-stained glass, certus quartz, obsidian) and Highway to Hell (`exile_core:ritual_hell_highway`, the endless dungeon: bloodstone bricks, certus quartz, crying obsidian), both Act 7 at the brazier (`compat/vitae/DemonRealmRites`). The tablet is the cost; no Source drawn. Other roads: one tablet for both; a Source cost once #2499 settles draining rituals.
- **The way in is an inversion pillar 3 blocks north of the brazier** (bloodstone, caps), which needs those 4 blocks clear; the jar's carved ritual floor is not built. Other road: build Neo Vitae's ritual structure round the brazier.
- **Neo Vitae's ritual stones, inscription tools, diviner, weak activation crystal and lava crystal are cut;** its two dungeon rituals are unpayable in `ritual_stats`; the inverted master ritual stone is hidden (the Realm's rooms place it). The tablet icons are Ars' cut tablets as stand-ins until drawn to docs/sprite-style.md.

## Part Builder by hand, then retired (2026-12-07, agent defaults, #2574)

- **Soft stock is cut, a fourth medium** (`Medium.CUT`, Tailoring, "cut by"): leather, hide, string, cordage, vines, feathers, paper, wool, leaves and slime are laid and cut with a knife like a stick. Other road: a separate cutting board.
- **Stock rows read each item's own Tinkers material** (`"material": "*"`, `KnapTable.materialOf`), so crimson planks make crimson parts and one row covers every wood, bone, hide or fibre. Stock that is a block (planks, logs, wool, string, packed ice, end stone) is laid only with the medium's tool in the other hand, so sneak-placing still builds.
- **One laid piece makes one part**, as #2560's sticks do; the Part Builder's cost (a tough handle took 3 units) is not charged. Other road: take the rest of the cost from the pack when the part finishes, as the vise does.
- **Stone and glass knap the rest:** big heads, plates, rock handles and bindings, repair kits, shield cores, shells and focus crystals (shardglass, starglass), shrunk from the part's sprite to 8x8. The arrowhead's flint filter is dropped (slime crystals and prismarine knap arrowheads). Other road: drop stone handles and bindings (sticks and cordage do it).
- **Not given a hand path, by design:** the soft stones (stone, diorite, calcite) still crumble; dust arrowheads (glowstone and redstone dust, gunpowder) are made from the glowstone block only, redstone and gunpowder arrowheads have none; vanilla gear recycling goes with vanilla gear; Tinkers tools are salvaged on a bench (#2415). Sand casts are pressed on a casting table (Tinkers' molding) from sand on the stump; the plating dummies are laid on the stump in the armour's outline.

## Bosses to Act 4, slice 1 (2026-12-07, agent defaults, #2297, #2578-#2581)

- **Mossback Engine health 1400** (solo base), between the Matriarch (1150) and the Keeper (1650); the plan's 222 predates the yardstick. Attack damage 9, the burrow's blow (40%). **Ooze Regent 900**, damage 5 (the Settle, 25%). **Thrummother 1050**, damage 7 (a charge, 30%); the plan's 160 predates the yardstick.
- **A root is struggled free with three crouch presses, not jumps**: the server never sees a jump press from a rooted player. An ally's hit on the vine still frees you, and it lets go on its own after 3 seconds. Other road: a jump key packet.
- **Until each arena is built, the spawn egg wakes the boss anywhere and the arena's centre is where it woke.** The Mossback's piers are any column of `exile_frontier:mossback_footings`. The Thrummother's danced spoke is drawn on the floor in particles as she turns, standing in for the Royal Chamber's dial (#2580).
- **The Ooze's nucleus refuses a blow from anyone not inside**, so a lucky line through the gel from outside never reaches it (`OozeRegentEntity.hurtPart`).
- **The Thrummother's glow flashes by swelling her glow bones** until the renderer drives the glow layer's alpha (#2581).
- **The Ooze Regent drops no coins yet**: the plan's "30-40 copper" doesn't match the coin value the Mossback's table uses; to settle in #2579.

## Machine upgrade grades and the grade check (2026-12-07, agent defaults, #2404)

- **Grades at Acts 1, 3 and 5**, framed in each age's core metal: brass, bronze and cobalt. Oritech's addons stay the Act 7 grade and CelesTech's chips Acts 8-10. Each grade is crafted from the one before it plus that age's metal; the Act 1 grade uses a key part chosen by role: a cogwheel for speed, a copper plate for efficiency, a chest for capacity, cast iron for processing, a hopper for yield.
- **Figures stay under Oritech's Act 7 addon of the same kind**: speed +0.15/+0.25/+0.35 (fuel -0.1/-0.15/-0.2), efficiency +0.05/+0.1/+0.15, capacity +0.15/+0.25/+0.35, processing one extra chamber at a fuel cost of -0.9/-0.75/-0.6, and yield 3/5/8%. All are in `exile/machine_upgrades/grades.json`.
- **One extender, at Act 1.** An extender has no figure to grow, so three grades of it would be copies. How far extenders reach is set by the cores.
- **A machine's grade is its act, raised by its cores** (`UpgradeSearch.grade`). An upgrade above the grade stands unlit and counts for nothing. An Act 1 kiln takes brass upgrades, not bronze ones or Oritech's addons, until a core in its frame raises its grade. Pack cores are brass (Act 1, quality 2), bronze (Act 3, quality 3) and cobalt (Act 5, quality 4). Oritech's cores keep their own qualities and take their ledger acts (7, 8, 9) as their grade. This gives cores a verb of their own: they raise the grade and extend the reach.
- **The bloomery and kiln walls take no core**, because their walls must be brick or blast walls. These chamber machines stay at Act 1 grade unless a later change adds cores to their wall tags.

## Soil N-P-K (2026-12-07, agent defaults, #2501)

- **A slope, not a cliff (agent default, #2604).** A crop grows at full pace while every nutrient it draws holds the soil's comfort level (half its base by default, the soil entry's `comfort`). Below that, its odds each stage are what is left over the comfort level (`SoilNutrients.growthOdds`), and a spent nutrient stops it. Vanilla farmland (0.6 each) grows its first wheat harvest (0.04 N a stage, 7 stages) at full pace, the second at about half pace and slowing, and a third barely. Left fallow, a soil recovers toward its base by 0.05 a day, so about two weeks of rest restores a spent field. Figures are in `data/exile_core/exile/soil/default.json`. Dynamic Trees' rooty soil follows the same slope (#2633): each random tick's growth roll goes ahead at the soil's odds, and the old cliff (`growthFactor`) only caps its fertility level, so a spent rooty soil stops its tree.
- **Immersive Weathering's farmlands each have a role.** Loam is richest and recovers fastest. Silt is middling. Sand is poor in nitrogen and drains: an amendment's surplus above its base washes out at 2.5 times its recovery a day (`drainage`), so sand must be fed little and often. Silt holds a surplus a little longer (0.75), and clay holds it longest (0.5). Drainage only washes out a surplus; it never takes a soil below its base (#2604). Earthen clay is rich in phosphorus and potassium but slow to recover. Rooty soil under Dynamic Trees uses the same model, with a tree's draw per unit of fertility it spends.
- **Amendments:** night soil adds nitrogen and phosphorus and still does its half bone meal. Bone meal adds phosphorus and still grows the crop. Create: Biomass's mechanical fertilizer feeds the soil in a 3×3 and grows nothing, so it is the field-scale feed, not a second bone meal.
- **The bee rows are re-tracked, not built.** The Microscope, Apid Library, bee genetics and gene lab rows point at #810 and #54, the one-genome work. The Royal Comb apiary gate points at #53, since its boss is not built.

## The boiler's upgrades (2026-12-07, agent default, #2408)

- **A boiler's speed is heat, its efficiency is water.** Create's boiler works at a heat level, capped by its size and its water. A speed upgrade against the tank raises the heat its heaters give, by its share (`1 / workTime - 1`) and by at least one level while any heater burns. Fewer burners reach a level; the size and water caps still hold.
- **Efficiency lowers the water a level draws.** Each water sample counts as `1 / fuel` of itself, so a speed upgrade's own fuel cost raises the draw the same way. This covers both options the issue left open (one more heat level, or a lower water draw) with the kinds that already mean them.
- **The footprint is the tank's box grown by one, at Act 2** (the steam engine's act). It is read every few seconds (`UpgradeWatch`), and a changed reading makes the boiler work out its heat again. `mixin/compat/create/BoilerUpgradesMixin`.

## Fluid fuel table and engine burn (2026-12-07, agent defaults, #2502, #2601)

- **One fuel table for liquids and gases.** `exile/fuel/*.json` gains `fluids`, giving each fuel's megajoules per bucket by fluid id or `#c:` tag. Diesel Generators' engines burn at their power over that energy: one su is 10 W, so a 2048 su engine burns 20.48 kW (`FluidFuel`, `EngineBurnRateMixin`). The fuel_type files keep speed and strength, but their `burn_rate` no longer counts for a fuel the table names. Diesel 24, biodiesel 18, ethanol 12 and plant oil 10 MJ a bucket are the ledger's figures; a diesel engine (6144 su) burns a bucket of diesel in about 6.5 minutes.
- **Methane is 9 MJ a bucket**, the cheapest engine fuel, since it is the cheapest to make (rot in a tank). It gets its own Diesel Generators fuel type, an ethanol-like engine (96 rpm, 2048/3072/6144 su), and its burner multiplier is 1.0 because the gas burns clean. ChemLib's `methane_fluid` joins `#c:methane`.
- **Biomass solids:** pellets are 2.5 MJ and powder 0.5 MJ, as the ledger has them. The mod's `biomassEfficiency` setting is read by nothing, so it stays at 1.0.
- **The flare stack smokes 3 air a minute while it burns**, a step above the blaze burner's 2, because it wastes the gas outright.
- **Vehicles:** Exploration is earned from finds, never from distance travelled, so a long flight pays only for what it discovers. Two pieces remain open: the borehead's Mining (#2608), and power in W and fuel per km on tooltips (#2607).

## The Keeper's Whirligigs: cold quenches (2026-12-07, Ian, #2054)

- **Decided (Ian, in chat: "Yes, cold quenches"):** cold quenches a rotor. A snowball, a thrown bottle of water, a frost bolt (the `exile_frontier:quenching` entity type tag), or a cold fluid or block (the quenching fluid and block tags) within 1 block of a rotor puts it out with a hiss before it bursts. Cold on hot iron is the fight's lever, so the counter is the same verb.
- **Agent defaults:** rain does not quench a rotor, or a rainy fight would lose the attack. A projectile is spent on the rotor it quenches. The check is the general `ColdContact.near` (a point in the air), so other hot things without a body can use it.

## Husbandry machines and XP (2026-12-07, agent defaults, #2605)

- **A tended machine trains its tender; a machine left alone trains nobody.** The milking parlour and the abattoir pay Husbandry to the nearest player within 6 blocks of the post when a round takes something (`food/husbandry/Tending`, act rows `exile_core:tend_parlour` and `exile_core:tend_abattoir`). The parlour pays 1 for each pail, bowl, fleece or egg, and the abattoir 2 for each carcass, up to 8 a round. That is below the hand rate (a hand milking pays 2), so the machine saves work and the hand still trains faster. Not the player who formed it: a machine's owner earning XP while away would be a skill farm, and every machine follows the rule "fake players train nothing" (`ExileXp.award`). The abattoir gives Husbandry, not Hunting or Cooking, because raising the herd is the work it stands for. Option for Ian: pay nothing at all, as the fish weir pays nothing.
- **The abattoir's cuts depend on the species** (`properties.abattoir.species` in `abattoir.json`, on top of every carcass's 2 bone and 1 fat): a pig gives a raw hide and a second fat, and a goat gives a raw hide. Neither drops a hide when killed in the field. A cow's hide is already in its own loot, so the tables add none. The optional "penned for N days" rule is not made, since nothing needs it yet.
- **Mooshroom stew in the parlour:** a fed mooshroom gives one bowl of stew a day from a bowl in the rack, as a hand's bowl gives it (#2461). This is in addition to its pail of milk.

## Out-of-grade upgrades and cores in kiln and bloomery walls (2026-12-07, agent defaults, #2602)

- **An upgrade above the machine's grade shows why when touched.** An empty hand on an unlit upgrade that a machine reached but can't use shows the "missing" why-mark with a ghost of the core that lifts the machine to that upgrade's grade: the lowest-act core at or above the upgrade's act (`multiblock/upgrade/UpgradeGrades`, `UpgradeTable.coreFor`). For an Oritech addon, that is Oritech's first core. If no core reaches the grade, the mark is "too early". There is no tell at rest: the cue is the touch, as with other refusals.
- **Cores join the kiln and blast-furnace wall tags** through a new tag, `#exile_core:machine_cores`, which holds the pack's brass, bronze and cobalt cores and Oritech's cores. A core in the wall of a kiln or bloomery counts as wall, and it lifts that machine's grade and reach, as it does in any frame. Without one, both machines stay at the Act 1 grade. The alternative was to keep them at Act 1 for good, but that would leave the Act 1 heat machines as the only machines no core can raise.

## Stoneworks yard and biogas digester (2026-12-07, agent defaults, #2600)

- **The yard loads its drive while it has work, not only during a cut:** 8 stress units per RPM, held while a dressable stone is on the bed and the tables have room, and cleared when it rests or unforms. Holding the load keeps an overstressed drive stalled instead of flickering between cuts. The load is a general piece (`compat/FormedStress`): any formed machine can set one on the kept kinetic block that drives it.
- **Funnels and chutes reach the yard's bed and tables** by the hand's rules: the bed takes only stone it can dress in the form set, one kind at a time, and the tables only give. The faces are general too (`multiblock/form/FormedItemFaces`); the silo's own provider can move onto it later.
- **The digester's undigested load drops as rot when it unforms**, a rot for each whole unit, rather than refusing to unform, since the hammer's unform must always work.
- **Digestion follows warmth:** full pace at 30 °C or warmer, falling in a straight line to a tenth at 5 °C or colder, read from the room or the climate at the valve. A cold tank slows but never stops, so a winter digester still makes a little gas.

## Field gantry and reclaimer (2026-12-07, agent defaults, #2606)

- **The gantry works every crop kind with one rule each:** crops reaped and resown from their own seed; other aged crops (`#exile_core:gantry_crops`, nether wart) the same; picked plants (the right-click tag `#exile_core:harvest/on_use`) picked as a hand would, and they stay; stems give their fruit and stay. A cell beside a stem is not sown, to leave room for its fruit. The aged-crop tag also holds `#minecraft:crops` and `#c:crops`, so a mod's crop that is not a `CropBlock` (Pam's included; its jar was not on hand to check) is worked by its tag; stems and two-block crops (pitcher) keep their own rules. Picked plants come first, since tomatoes are `CropBlock`s that are picked. A pick gathers only items that were not already lying by the plant.
- **The gantry's frame carries no Act 6 material.** Its place in Act 6 is its upgrade grade, as with every multiblock; an echo material in the frame would be a gate with no verb of its own, against rule 11 (every material has its own role).
- **The reclaimer draws laser power, not FE:** Act 9 runs on the laser grid (power ladder). Each pressing spends a quarter of a laser over a base cycle from the charge a laser aimed at the valve keeps, four pressings held. Settling sewage needs no power, so waste keeps clearing while the press waits.
- **Water to the Hydroponic Bay needs no new code:** the hydroponic loop already reads any water tank in a sealed greenhouse's beds, so the reclaimer's tank is piped to one.
- **Toilets do not pipe sewage as a fluid:** night soil stays an item, and a hopper or chute under the toilet carries it to the reclaimer's inlet.

## Straight in the Bin and dug blocks (2026-12-07, agent default, #2538)

1. **Blocks bank where blocks are kept (agent default).** Options: (a) the chest under you takes the items and the stockpile you stand in takes the placeable blocks; (b) exempt this perk from the items-only chest rule; (c) shrink the perk to items only. Took (a): chests stay items-only, blocks go where the storage rule keeps them, and the perk's main case (dug dirt, stone, gravel) survives. Overturn to (b) or (c) by changing `WorkPerks.onBroken`.

## Pollution by compound and grow clean by metal (2026-12-07, agent defaults, #977, #2469)

- **The total air stays the one number every system reads; compounds ride beside it.** Each chunk keeps a sparse map per compound (sulphur dioxide, carbon dioxide, soot, mercury, arsenic), stepped with the same spread and decay. The land and scrubbers take from each compound by its share, so the compounds add up to the total and scrubbing never changes the mix. Air saved before #977 has no compound record until new smoke reaches it.
- **Smoke's makeup is data** (`exile/pollution/air_mixes.json`): an emitter block's row, else a default of wood-like smoke (70% carbon dioxide, 30% soot). A workshop recipe's smoke follows its first ingredient with an `inputs` row: roasting pyrite is sulphur dioxide with pyrite's arsenic, the retort's cinnabar is sulphur dioxide and mercury, limestone is carbon dioxide. Coal and coke carry trace mercury and arsenic; wood and charcoal carry none. The rows are drafts, listed by hand until the chemistry's server-side makeup (#974) can supply them.
- **The scrubber is the readout and the acid maker.** Looked at, it shows the air (full when clean) and each compound's icon and share, most first, plus any acid it holds. Every 10 air of sulphur dioxide it takes becomes one ChemLib sulphuric acid, up to a stack. A hopper or an empty hand takes the acid, and breaking the scrubber spills it.
- **Food's metals follow the chunk's own metals (#2469):** each metal's load is its full amount × pressure × its share of the air ÷ 5% (at most 1). A chunk polluted only by mercury stamps no arsenic, and wood smoke stamps nothing however thick. `metal_share_at_full` is a knob on `grown_where.json`'s modifier.
- **Since landed (#2639):** crops read the soot in the air, not the total (`PollutionService.cropGrowth` puts the chunk's soot through the same clean 20 / heavy 400 curve, so sulphurous or CO2-heavy air no longer slows them), and sulphur dioxide feeds acid rain: a crop growing in the rain under it draws up to 0.01 phosphorus and 0.03 potassium more from its soil that stage, scaled by the sulphur dioxide on that curve (`soil/SoilAcidRain`, `acid_rain` in the soil data). Agent defaults (rule 10). Not yet: acid rain on Dynamic Trees' rooty soil, and on soil nobody is growing on.

## HarvestCraft 2's new crops (2026-12-07, agent defaults, #2637)

HC2's 1.21.1 jars add 19 crops and an acorn tree that the 1.18.2 table lacked (#2522). HC2's gardens are off, so a crop left unsettled could not be got at all (rule 9). Each is settled in `harvestcraft_table.py` and placed in the wild-garden kind its own 1.21.1 garden loot names.

- **Kept, nine crops the pack lacks:** alfalfa and sunchoke (windy, Act 0), chia, wolfberry and yucca (arid, Act 1), cloudberry (frost, Act 1), and aloe, calabash and sorghum (tropical, Act 3, rich gardens from the Frontier, like the other tropical crops). Each is its own plant and nothing else in the pack is that food.
- **Merged, one plant or one job each (rule 1):**
  - bok choy into Garnished's;
  - cattail into Blooming Nature's reed;
  - nettles into Farm & Charm's wild nettle, and hot nettle tea into its nettle tea;
  - lotus into Hexalia's lotus flower, which gains food uses beside its alchemy;
  - barrel cactus and nopales into Garnished's prickly pear, the one desert cactus fruit. Nopales are the pads of cactusfruit's plant, so they plant from Blooming Nature's prickly pear cactus; the barrel cactus plants from Blooming Nature's barrel cactus.
- **Merged by role (every material has its own role):** canola into the sunflower and its seeds (the sunflower is the pack's one plant oil), guarana into Create Cafe's coffee (the one caffeine crop), and papyrus into sugar cane (the paper reed).
- **Truffle into Exile Wilderness's truffle, and kept out of every garden:** its verb is being found by pigs and boars (#1776), so it is never foraged or planted.
- **Acorn tree merged into Critters and Companions' acorn,** which falls from oak leaves. Its tags are `c:crops/acorn` and `c:nuts/acorn`. Roasted acorns stay as a dish with a roast food row, like roasted pine nuts.
- **Not done:** Create Cafe's aloe and yucca teas stay hidden, because their fruit tag is still empty. Bridging HC2's aloe and yucca into those tags, and showing the teas again, is a change to Create Cafe's rows that needs its own call.

## Law perks: Tall Tale, Word of Honour, Bankruptcy (2026-12-07, agent defaults, #2629)

The guard and law code already have what these three need, so each became a lean call instead of waiting for a new system. None of them compiled yet.

- **Tall Tale (Lying 25) is a stand-down started by talk, not a rumour system.** A townsperson who is not on the watch and does not dislike you (regard 0 or more) offers "Heard what happened down by the docks?" in a town where you have heat. Pressing it turns that town's watch the wrong way for two minutes (`Watch.lookAway`), once a day per town. Back Room stays the fence's local hiding place; Tall Tale is town-wide but needs heat and a friendly ear.
- **Word of Honour (Lying 90) is weighed when a crime is seen, because there are no court hearings.** If only one townsperson would tell of a crime, it is your word against theirs and yours holds: no report is made. The witness still feels the wrong and reacts. Two witnesses or more report as usual. Guards count as witnesses. "Before a hall's court" waits for hearings (none planned); the guide says what the perk does now.
- **Bankruptcy (Tax Evasion 90): once a calendar year, the town's slate is wiped and you are left a Suspect.** A guard offers "I can't pay. I've nothing left." in a stop or in plain talk when your heat there is above Suspect. Pressing it clears that town's heat and the warrants over it (`Law.clear`, as pardoned), ends the stop, and leaves 1 heat. That heat is "the mark", so the watch keeps an eye on you until it fades. The year is the world calendar's (`WorldCalendar.date`), kept per character in the player's persisted data.
- **Still deferred:**
  - Cash Only, Charitable Foundation and Cooked Books: markets take no fee, and there is no tithe or steward audit yet.
  - Smuggling's five Runner perks and its unlocks: they wait on the guard search, which needs Ian's calls on banned goods (options card on #2629).

## Moved air and burners' smoke (2026-12-07, agent defaults, #2640)

- **A factory's vent carries its room's makeup.** `PollutionService.move` takes the source chunk's shares with the air: the default mix where none is on record. Nothing new is emitted, so the cumulative total does not move, and evolution and raids don't count vented air twice. The factory controller vents with it.
- **A burner smokes by what it burns.** A block entity that implements `pollution.Burner` lists what it burns. Its smoke is that fuel's `inputs` rows, blended by the heat each gives (`FuelTable.energy` times the count). A fuel with no row counts as the block's own `mixes` row, so a kiln fired on logs still smokes like a kiln. Two burners implement it:
  - the kiln hatch, by the fuel packed in while it is lit;
  - the bloomery's hearth (`exile_core:blast_furnace`), which now remembers the kinds fed in, scaled down to the fuel it still banks, and forgets them when it runs dry.
- **The fuel's smoke replaces the block's, it does not add to it.** A coal-fired bloomery smokes like coal. The ore's own sulphur stays a later refinement: it would be the charge's `inputs` row, blended the same way.
- **Coke gets a row** (`#c:coal_coke`). Coking drives off most of coal's sulphur and soot but not its metals: carbon dioxide 0.75, soot 0.1, sulphur dioxide 0.1, mercury and arsenic 0.025 each. Draft weights.
- **What #974's makeup read needs.** `AirMixes.item` is the one place an input's mix is decided, so when the chemistry's server-side makeup lands, only that lookup changes. It would read the item's makeup first and turn it into compounds; the hand rows in `air_mixes.json` become the fallback and the override for fuels the chemistry doesn't describe (wood, charcoal). Three things need settling then:
  - a map from elements to compounds: S to sulphur dioxide, C to carbon dioxide and soot (split by the fuel's burn), Hg to mercury, As to arsenic;
  - a cache per item, since the scan reads the mix every step for every burner;
  - who wins when the makeup and a hand row disagree. The hand row should win, so a tuned draft can't be silently replaced.


## Enchanting gaps: Eterna and Quanta, crystals, Caster's Tea, Fire Ale (2026-12-07, agent defaults, #2613)

- **Eterna and Quanta stay Apothic's.** Eterna is the roll's power and Quanta its spread of levels, as Apothic Enchanting builds them. The ledger's old idea is dropped: Eterna setting the Tinkers modifier tier and Quanta adding a bonus slot or a curse. The bridge already turns enchantment levels into modifier levels, so a tier rule on top would be a second number for the same thing. The bench's shelves keep their one job, to raise and steady the roll. The bridge's ledger row says so.
- **Every enchantment in the pack makes a crystal or has its own row.** `tools/progression/check_enchant_crystals.py` checks all 194, against the snapshot `enchantments.json`, which it rebuilds from the pack's jars with `--refresh`.
  - **Ten new crystals** in Exile Tinkers' `enchantments_to_modifiers.json`. Each went to the Tinkers modifier that does the same job:
    - Berserker's Fury → Revenge;
    - Worker Exploitation, and LTAB's armour Luck → Luck;
    - Breach → Pierce;
    - Density → Dragonfall;
    - LTAB's Wanderer → Speedy;
    - Goety Delight's Frost Aspect → Freezing, and its Soul Drain → Necrotic;
    - Twilight's Chill Aura → Freezing (a counterattack), and its Fire React → Fiery.
  - **Twenty-five cut rows** (gear.csv):
    - Chromatic, Growth Serum and Shield Bash have no Tinkers twin.
    - Infusion is Apothic's internal mark.
    - Binding, Vanishing and Wind Burst go, because Tinkers gear has no curses and the mace is cut.
    - The four Ars armour-mana enchantments go, because Ars armour is cut and the mana bar is Resonance.
    - The rest belong to items already cut: Create's backtank and potato cannon, Goety's broom and Ring of Want, the kitchen knives and sickle, essence gear, and Twilight's scepters and block and chain. Goety Delight's soul healing and mending go too, because healing is the flasks' and there is no Mending.
    - Those still in the enchanting tags left them. The vanilla generator drops them too, so a regen doesn't bring them back.
  - **Two keep rows** cover enchantments that ride their own kept, non-Tinkers items: Goety's wand and focus enchantments, and Goety Delight's Soul Affix. They need no crystal.
- **Caster's Tea's 15% off cooldowns has no brew.** The flow flask, faster mana, is the caster's brew. Spell cooldowns stay with Iron's and Channeling, so a flask doesn't add a second cooldown lever.
- **The fire-ale chests and pots hold the ember-hide draught.** `loot_heirs.json` gains a `components` map, so an heir can be one item of many by its components: a draught is `exile_core:draught` with its brew. `scrub_purposeless_loot.py` writes those components when it renames, so a regen keeps the draught. The three pyromancer tables (fire-ale trove, fire-ale cask, pot) were rewritten by that same rename.

## Banned goods and guard searches (2026-12-07, Ian's card plus agent defaults, #2645)

- **Ian:** "Yes, banned goods" (the card on #2629). He didn't answer where searches happen, so the default holds: **a guard searches at a wanted stop and a toll post searches who it lets through, never at random.** A toll post searches half the time; Smuggling's bonus lowers that.
- **The pool (agent default):**
  - **Grave goods**, banned wherever smuggling is a crime: blasting charges (TNT and its minecart, dynamite, bore charges, magma bombs) and poisons. A poison is any brew with a harmful effect, so a new poison needs no list entry.
  - **Vice goods**, banned only under a strict charter: strong drink (`#exile_core:drinks/alcoholic`).
  - Charges that break no rock (grenades, smoke, wet, fill and honey bombs) are not banned.
  - Free ports and lawless holdings ban nothing, because their charters don't count Smuggling. Lax holdings ban grave goods at half weight.
- **Found goods go to the town's storage**, like confiscated stolen goods, and add Smuggling heat there by their worth. **Missed goods train Smuggling.** That is the skill's "selling banned goods past a town's guards".
- **The perks:**
  - Nothing to See: a 35% miss chance per stack.
  - Mule: chested pack animals you ride or lead aren't searched.
  - Hidden Compartment: the pack's last slot is never searched.
  - Rum Run: at night aboard a boat, a town's guards neither stop nor shadow you.

## The smuggler's trade: fence prices, Dead Drop, Smuggler's Cove, Night Market, Smuggler's Road, the Contraband line (2026-12-07, agent defaults, #2720)

- **A fence buys its town's banned goods** at 1.25 times their honest price (`ContrabandRules.FENCE_PAYS`). Before this, nobody paid a premium for contraband, so the smuggling perks had no market. A sale trains Smuggling, not Fencing. Honest shops still buy these goods at the plain price, and the fence still buys nothing else unmarked.
- **Dead Drop (65):** the "marked spot" is a barrel the smuggler places in a town that has a fence, with the perk held. At each turn of the day the fence's runner empties it of the goods that town bans and leaves coins at the fence's price. The goods leave with the runner. The runner comes only while the owner is online and the barrel's chunk is loaded; otherwise the goods wait for the next day. Breaking the barrel forgets the drop. Not taken: a sign or a marker item, which is one more thing to carry.
- **Smuggler's Cove (90):** the "cellar or sea cave" is a barrel placed under cover (no sky above) inside the smuggler's own home. It works as a dead drop with no town and no fence, paying the 1.25 premium on any good banned anywhere. Not taken: a new room type, which the house code doesn't have and which would be a second room system.
- **Night Market (70):** each week a town's fence wants one of the goods its town bans, the same for every player (`ContrabandRules.wanted`, picked by the town and the week). After dark it pays double for that good to a Night Market smuggler, and the fence's talk button shows the good as an icon. Not taken: a separate night stall or waking the fence, which would mean new NPC schedules.
- **Smuggler's Road (99):** a "route" is a town. Each paid pass at that town's toll posts while carrying its banned goods unfound counts a run. After 10 runs, neither the town's posts nor its guards' wanted-stop searches look at you. Runs are kept on the player through death.
- **The Contraband line (20)** is a line under each town in the atlas gazetteer, in red ink. It says what the town bans (blasting and poisons, strong drink) and what its fence pays, as a percent of the honest price.

## Mossback Engine, slice 2: shrine, plinth, cog toss, Gyre (#2578, agent defaults, 2026-12-07)

- **The crank is a held use.** The plan says "turn the frame with a Create hand crank for 3 seconds". Reading Create's
  kinetic API would make Exile Frontier depend on Create's code, so the plinth takes the hand crank item worked on it
  (held use repeats every 4 ticks) for 60 ticks. Its parts are named by item tags, so a pack without Create could name
  its own.
- **A reset puts it back to sleep.** An Engine woken at a shrine is removed by a reset, and the plinth heaps its mound
  again once nobody is within 30 blocks. A retry is a new wake from the crank, and the frame keeps its parts. A
  spawn-egg Engine still resets where it stands.
- **The empty-arena reset waits for a blow to finish.** It counts only while the Engine stands idle, so a burrow,
  flip, dock or Gyre in progress always finishes first.
- **The cog's tell is the clank plus its flight.** The clip gives 15 ticks before release. The cog only goes for
  players more than 8 blocks off, at 0.7 blocks a tick, so nobody it picks can be hit sooner than 26 ticks after the
  clank. Hops are low, about 0.6 blocks: two bounces, then it rolls to the wall or a block and falls flat.
- **The Gyre's pace.** The plan gives three laps at radius 15 and no speed. It tunnels at 1.5 blocks a tick, about
  9.5 seconds for the laps. Its first Gyre comes 80 ticks into phase 3, then one every 400 ticks. A player in its track
  takes the burrow's blow once a lap and is thrown inward. Vines over the track burn by the hot burrow's rule (60
  ticks), not the plan's 100.
- **The burrow runs under the plinth.** The 3×3 plinth stands a block proud of the floor. Any lane within 2 blocks of
  the centre ignores it, so it never acts as a wall.
- **The shrine's materials:**
  - floor: waxed oxidized cut copper;
  - vents: copper grates;
  - wall: tuff bricks, so a burrow into it comes up dazed;
  - piers: stone bricks with mossy patches and chiseled caps, all in `mossback_footings`;
  - plinth: oxidized copper textures, until the art follow-up draws the gear frame and the shrine tile.
- **Placement:** `exile_wilderness:globe_spread` in the Verdigris Wilds, spacing 40 and separation 12, placed only
  when Exile Wilderness is loaded.
- **The rest of slice 2's defaults (the same issue):**
  - **Placed blocks are the ones a player set in the fight.** Only those, noted by the place event while the Engine is awake, are crushed by a burrow (removed, no drop, as the plan says; the issue's "items returned" was not taken). Any other block in a lane is a wall, so a spawn-egg arena behaves as before.
  - **The arena guard covers the whole arena.** In a shrine arena with the Engine awake, nothing breaks except blocks placed in the fight and cogvines. It covers the space within 21.6 blocks of the plinth, from 5 below the floor to 12 above it. Creative players are exempt. Explosions are not guarded yet.
  - **The vents are found, not computed.** The vent cycle looks for copper grates on the ring at radius 16 (±2.5), so the shrine's rotation never matters. The plan doesn't say how much grows at a burst: the vines within 4 of a vent grow in at the stamp's share of tiles. Its first cycle comes 120 ticks into phase 2.
  - **Hollow's arch walls** are a new solid block, `mossback_vine_wall`, drawn in the grown cogvine texture until #2648. It goes up in each arch (3 wide, 4 high) once the Engine is awake in Hollow. It comes down when the fight is won, reset or unloaded, and goes up again when the Engine reloads.
  - **The Burn-off's approach** tunnels under everything to 2.5 blocks from the plinth, on the side it came from. Its lane is marked but hurts nobody and tears no vines.

## Hook leftovers (#2647)

Defaults settled while building the last hook rows; change any by editing the code or ledger row named.

- **Chipped benches train Construction.** Every Chipped bench pays Construction (`crafting/ChippedWork`): 1 XP per 8 blocks turned, at most 8 a craft, and the first craft of each variant pays the first-time bonus. The per-bench skill split (masonry, carpentry and so on) is not used: one menu serves every bench.
- **A placed backpack follows the chest rule.** A backpack set down as a block refuses placeable blocks, like any chest (`compat/pack/PlacedPacks`); a worn one still carries them.
- **Edible blocks feed by the bite.** A block eaten in bites (Alex's Caves dinosaur chop: 4 bites) feeds a 1/bites share of its item's calories and nutrients from the food table each bite (`food/FoodBites`).
- **Turrets: fixed damage.** Raiders are not scaled by level, so CreateGBD turret damage stays fixed; the advanced turret's ten targets is the late grade. Turret kills have no player behind them and train no skill.
- **Magnifying glass cut.** Create's goggles (worn, or set in a Tinkers helmet, #2503) already read what it reads.
- **Anchor boots are a Tinkers modifier.** `exile_tinkers:anchor` on Tinkers boots does what copper anchor boots do; it costs two copper ingots and a titanium-alloy plate, and only exists with Rocketnautics loaded.
- **Gem stand-ins.** Shardglass is real (Frontier registers it), so tinted glass left `c:gems/shardglass`. Resonium and Starglass keep their stand-ins until #948 adds the items.
- **Moon rams carry moonhorn.** Moonrams (1 in 5, player kills) and Ringhorns (1-2, always) drop moonhorn, a second road to the Act 9 material besides the Selenarch (#2654). Skippers give coins only. Moon fauna spawn in any light: the Moon's beasts are abroad by day.

## Cavern towns (2026-12-07, Ian's cards plus agent defaults, #2661-#2663)

Ian: "let's also maybe have underground / cavern cities too?" Design in `docs/cavern-towns.md`.

- **Ian's cards:** both layers (overworld deep-cave holdouts, Undergarden towns and hubs); the deep peoples by site (Runehands, Formici, Myconi, Kobolds, Skritchi, Lithari; no new species); the verb is *delve* (base camps for going down); the same three sizes, Thanok stays the one great city below.
- **A site kind, not a system.** `cavern` beside `surface` on the one settlement builder (#131): water, crossing and shelter are scored underground (lake or aquifer; passages meeting or a chasm; an Artificer delve-ruin).
- **No overworld hubs.** The overworld gets steadings and hamlets; the three hubs are in the Undergarden. Counts are a first guess (about 20, 8 and 3 there).
- **The town's day is the local surface sun** (the lamp-day): the lamplighter raises and dims the lamps.
- **The inverted market is data only:** production and needs in the site data; prices from stock do the rest.
- **The bunk is the existing bed claim, for a fee**, not a new inn system.

## Seed packets (2026-12-07, Ian's words plus agent defaults, #2684-#2687)

Ian: "we need a better way to manage seeds and saplings". The card named carrying, storing and telling them apart,
and that genetics keeps seeds from stacking. Then: "once you have multiple seeds of the same type, they
auto-consolidate into a 'seed packet' which acts as a storage just for that type of seed", "seed packets, of course,
should be conscientious of preserving genetics and other properties", "then we can have better seed-specific storage
later on" (#2684). Built in exile-genomics; docs/genomics.md § Seed packets.

1. **One verb: hold one kind of seed, line by line.** A line is same item, same components, so genome, line name
   and anything else survive in and out. No recipe; it forms by itself and an emptied one is gone.
2. **Trigger: two or more stacks of one kind** in your own 36 slots (seeds, saplings, Dynamic Trees seeds by
   `#exile_genomics:packetable`). One stack alone stays loose, since it already takes one slot. Picked-up seeds join
   a packet of their kind.
3. **Plants by handing the real seed to the hand for the use**, so every planting rule (genome hook, Dynamic Trees,
   saplings, creative) works unchanged; no per-mod planting code.
4. **Line choice: sneak-use in the air,** shown by the item name above the hotbar ("Packet of Wheat Seeds (2 of 5)").
   No actionbar text, no menu.
5. **Capacity: four stacks of its kind** (1,024 at x4 stacks), finite like the rest of the inventory; the next
   stacks wait loose and fold into a second packet.
6. **Reading:** the packet draws its selected seed and the count (icons before words); with a loupe carried, each
   tooltip line says what its genes show.
7. **Left for later:** a seed library (#2684); its sprite (#2685); composting, feeding, seed recipes and the worn
   backpack (#2686).

## Boss wreck and passives (2026-12-07, Ian's words plus agent defaults, docs/bosses/wreck-and-passives.md, #2717, #2718)

Ian: "Certain bosses, like the Slag Regent, should be more destructive. Also, bosses should have passive behavior as
well." Agent defaults:

1. **"Passive" means both stances.** What a boss does on its own at rest (its round, `Tend`) and in the fight (a wake,
   a field, wading), with no wind-up; Kaplan's Ember Wake was the precedent. Every passive is shown, never hidden damage.
2. **Scars stay after a kill, not after a wipe.** A wipe, reset or discard mends everything, so a second try meets the
   same ground; a kill mends only the arena's built stone (`#exile_frontier:arena_built`), so the wild ground keeps
   its craters. A block a player set in a scar since is left alone. Nothing broken drops.
3. **Mob griefing is obeyed.** Off, bosses break and scorch nothing.
4. **Destruction never takes the counterplay away.** The Regent's bonk breaks the wall that stops it, so a wall saves
   you once; craters are stepped; the flue stacks are spared.
5. **The Regent's grades:** slam and leap break to an iron block's hardness plus its own Forge stone; the bonk to
   deepslate's, never the court's wall; wading anything softer than stone.
6. **The roster is a proposal** for every other boss, folded into each plan as it is built (#2718).

## Holders (2026-12-07, Ian's words plus agent defaults, #2712-#2715)

Ian, after seed packets: "What other systems of this can we implement diegetically?". The answer proposed eight, and
he replied "Yeah, I like all of these suggestions". All are built on one core in Exile Core (docs/holders.md),
and the seed packet moved onto it.

1. **One core, data per holder.** One `HolderItem` class, one contents component (`exile_core:holder`), one
   datapack registry (`exile_core:holder`: tag, kind key, capacity, fold trigger, pickup, use). A new holder is a
   data file, a tag, two lang lines and a sprite.
2. **The map case is cut.** Exile Wilderness's atlas already gathers and opens maps; a case would be a second item
   for that job (rule 1).
3. **"One kind" is named in data** (`KindKeys`):
   - fish by species;
   - brews by family (base and effects, so grades and charges are separate lines in one bandolier);
   - critters by creature;
   - gems by gem id;
   - letters by sender;
   - bees by species, registered by Genomics.
4. **Capacities:**
   - seed packet: 4 stacks;
   - creel: 64 fish;
   - bandolier: 8 brews;
   - critter jar: 12;
   - specimen tray: 24;
   - letter bundle: 32;
   - bee box: 64.

   Finite like the rest of the inventory.
5. **Using a holder is the item's own use.** The selected item is handed to the hand for the moment of use. A timed
   use (drinking, eating) starts only when the item's own `use()` agrees, so brew tolerance and empty flasks still
   refuse. What a use leaves goes back into the holder when it is the same kind (a flask with one charge less).
6. **Letters aren't picked up into a bundle** (`pickup: false`); a letter on the ground is usually meant to be read.
   Bundles still fold from two letters by one sender.
7. **The bee box has no use**; bees go to the apiary by hand, out of the box. The loupe reads the selected bee.
8. **The creel takes the cut Tide fish satchel's job.** The critter jar is a carrying holder, not the Supplementaries
   display jar; a live terrarium is #2714.
9. **Holders on the belt have no slot.** The first three kinds you carry hang at the waist, hotbar first. The server
   sends which holder items (not their contents) to whoever sees you.
10. **Pinned packets:** sneak-use a seed packet on a fence post's top. It replants ripe crops of its kind within 4
    blocks from its line and pays one seed each time. Farmhands are #2713.
11. **Left for later:**
    - the in-game check (#2712);
    - sprites for every holder (#2685);
    - recipes, composting, feeding and the backpack (#2686);
    - bee discovery inside boxes (#2715).

## Sky life on the floating islands (2026-12-07, Ian's card plus agent defaults, docs/sky-life.md, #2701-#2705)

Ian: "let's flesh out floating islands. certain crops should only grow up there, we need certain mobs, etc." By card
he kept every piece offered: cloudcotton, starmoss, sunmelon and stormbloom; gale-riders, Skrythe roosts, sky birds
and catchable critters; rim updrafts, more island biomes, wild patches with a seed store. Agent defaults:

1. **"Only up there" is a place lock** (Ian, the same day: "we don't need aloft, do we? we can lock it to the welkin
   or y level"): sky crops grow in the Welkin or in the overworld from y 150, the lowest minor island's level;
   sunmelon in the Welkin only (`SkyGround`, data `exile/sky_ground/`). A first draft's open-air-under-the-soil test
   was dropped.
2. **Sky crops are mist-fed**: no watering, a watered crop's pace, `crops/dry`. Minor islands hold no water, so
   anything else would make them unfarmable.
3. **Cloudcloth's job is lift cloth**: 2 cloudcloth and 2 rods make 8 Aeronautics envelopes beside wool's 4 (a
   farmed road, rule 13). The paraglider keeps its wool canopy (Ian, 2026-11-29: "Paraglider early").
4. **Starmoss replaces alchemy's moss-carpet placeholder** for the starmoss ingredient (weatherglass, moonstep).
5. **Stormbloom is the eighth keystone herb**, moment STORM_ALOFT. Its brew is proposed, not built (#2704).
6. **Three new island biomes** (Gale Isle, Bloom Isle, Sky Fen) beside the Sky Isle, each its own structure in the
   one set; the Gale Isles are the biggest and hold the wyvern roosts.
7. **The Skrythe leaves the overworld**: `skrythe_biomes` names the Gale and Sky Isles, so its jigsaw lair no longer
   places and its quests point up there; one wyvern per roost, no respawn (finite).
8. **Minor islands' creatures come from `spawn_overrides`** (hummingbirds, crows), so the ground's cows don't spawn
   on them.
9. **Wild sky crops stand ripe on bare soil**; a sown seed still wants farmland.
10. **Art is stand-in** until #2701.

## Windmills (2026-12-07)

Ian, of a windmill bearing with wool glued on a stick: "ahem, actual windmills?" By card: **formed mill** (#2700;
docs/windmills.md).

1. **"Passive" means both stances.** What a boss does on its own at rest (its round, `Tend`) and in the fight (a wake,
   a field, wading), with no wind-up; Kaplan's Ember Wake was the precedent. Every passive is shown, never hidden damage.
2. **Scars stay after a kill, not after a wipe.** A wipe, reset or discard mends everything, so a second try meets the
   same ground; a kill mends only the arena's built stone (`#exile_frontier:arena_built`), so the wild ground keeps
   its craters. A block a player set in a scar since is left alone. Nothing broken drops.
3. **Mob griefing is obeyed.** Off, bosses break and scorch nothing.
4. **Destruction never takes the counterplay away.** The Regent's bonk breaks the wall that stops it, so a wall saves
   you once; craters are stepped; the flue stacks are spared.
5. **The Regent's grades:** slam and leap break to an iron block's hardness plus its own Forge stone; the bonk to
   deepslate's, never the court's wall; wading anything softer than stone.
6. **The roster is a proposal** for every other boss, folded into each plan as it is built (#2718).

## Ooze Regent slice 4 defaults (2026-12-08, agent defaults, docs/bosses/02-ooze-regent.md, #2655)

1. **The fight is counted from the pool, not the Regent.** A player is in it within the larger of 24 blocks and the
   leash (rim + 4) of the pool's centre, so the far rim always counts; the target goal uses the same test, and its
   follow range is 48 so a 20-block rim stays in reach across the pool.
2. **The Hollow curtain rings the pool.** It still seals when the Regent first takes a target, but round the pool's
   centre (`ArenaSeal.anchorAt`), not where the Regent stood.
3. **A glob hits the legs, half to each.** With Exile Core's body in play the Spit (and Spray) blow is split over both
   legs, so it lames rather than kills; it is a plain thrown hit when the body is off.
4. **The weight is an engineering bench recipe** by naming it in the bench's station file; its copper is any copper
   ingot (the doc's "cast in the first ingot cast" is flavour, not a gate).
5. **Gems: one chipped gem** (Apotheosis's second purity, read as the doc's "uncommon"); **coins: 30-40 copper.** The
   first-kill and repeat rates, per-player nucleus, the earth variant's slime, the slime binding and Gummed wait on a
   follow-up, since the loot tables have no first-kill condition yet.
6. **Corks go in a jar** through the critter table (Supplementaries' `jar_catchable`). The tag cannot tell a live
   cork from a quiet one, so a cork can be jarred mid-fight too; the bestiary line points at a fallen Regent's pool.

## Boss loot by kill (2026-12-08, agent defaults, boss/BossLoot.java, #2730)

1. **"First kill" is the world's first**, read from the boss's own flag (`boss/<id>` in FoundryData), which a boss sets
   after its loot drops. No boss had a first-kill table yet (the Splinter Matriarch drops repeat amounts for now), so
   this is the shared way: `exile_frontier:first_kill` for any boss's table.
2. **"Per player" means each player in the fight**: a pool rolled once per player (`exile_frontier:fighters`); a boss
   with an arena counts it from the arena's centre (`BossLoot.Fight`), others count players within 32 blocks. The
   drops land at the boss for the group to share out, not in each player's own loot. This answers the Tolling Ring's
   open question 3 as (a) for the Ooze Regent only; other bosses take it up as their drops are built.
3. **Apotheosis "uncommon" is chipped, "common" is cracked** (the purities in rarity order).

## Ooze Regent's Tinkers drops (2026-12-08, agent defaults, docs/bosses/02-ooze-regent.md, #2732)

1. **The slime binding upgrade is a Cured Slime Binding**, a Frontier item set in any Tinkers tool as `cured_binding`:
   one more upgrade slot, once a tool, no slot to set it. The doc left its form to Exile Tinkers; a slot is the
   smallest piece that adds no stat of its own, keeps slimesteel's overslime as the only slime verb, and plugs into
   the modifier system as it is. It drops on every kill, as the table says.
2. **Gummed is set from Clotted Gel** in a melee weapon (one upgrade slot, salvageable), the Queen's Pipe's pattern.
   Melee only; a projectile's hit does not count. Its count lives on the target, so a group's hits add up; a boss is
   anything in `c:bosses`.
3. **"1, then 10%" for Gummed counts Dissonant kills**: the first Dissonant kill drops it (its own flag,
   `boss/ooze_regent/dissonant`), every later Dissonant kill 10%, other modes never.
4. **Art is stand-in** (vanilla lead and slime ball) until a sprite pass.

## Lost legs change how bosses move (2026-12-08, agent defaults, boss/parts/Gait, #2735)

1. **Speeds come from the clips, not attributes.** The hobble and the crawl move the body by exactly the planted foot's
   or hand's travel each tick, so nothing slides. Regent: hobble 1.2 blocks/s, crawl 0.8. Keeper: 1.4 and 0.9. Vohr:
   hobble 1.6. Turning is capped at 7°/tick on a knee and 2.5°/tick fallen, halved for each arm lost. `LEG_SLOW` no
   longer does anything for these three (#2738).
2. **The fall is a tell and a punish window, not a free stun.** Every pending blow is called off and anyone held is
   let go. The landing strip is marked for 24 ticks, and whoever is still under it takes 0.6× the boss's attack and is
   shoved aside. It lies starting nothing for 112 ticks (5.6 s) in all: the window for the weak spots now at chest
   height.
3. **Fallen, one blow**: `prone_strike`, the striker arm raised off the floor and brought down 3-4 blocks ahead. It has
   a 20-tick tell, a 2.2-block ring (Regent) or 2.0 (Keeper), 0.8× attack, and reaches only targets within 35° of its
   facing. It then lies still for 40 ticks and rests 20. With the striker lost, the stump lands short (0.55 of the way,
   0.6 of the ring, 0.6× damage), as the Regent's standing slam does.
4. **What a fallen boss keeps**: the Regent its waves (each started by the same strike, rolling from where the maul
   lands) and its draught lever. The Keeper keeps its heat meter, blowouts and phase-two channel. Pummel, leap, organ,
   globs, pours, torch, rotors, casts, strings, vault and finishers all stop.
5. **Vohr doesn't fall** until her scythe-hook crawl is designed (#2736). Many-legged bosses sagging and rolling is
   #2737.

## Kegs and barrels on the cellar (2026-12-08, agent defaults, docs/process-command-centers.md, #2731)

1. **The courier never starts a ferment.** As with crocks, what a keg or barrel makes is the player's pick; the
   courier only carries out what is finished, so the cupboards' fruit and grain are not brewed unasked. Filling is a
   follow-up if wanted.
2. **Kegs and barrels run in every Cellar mode but By hand**; the setting keeps its four options.
3. **The clock is read, never driven**: each mod's own fermenting time; a vessel whose clock can't be read shows no
   row until it is ready. A keg's fluid ferment (poured into mugs) stays by hand.

## Stormbloom's soaring draught (2026-12-08, agent defaults, docs/sky-life.md, #2704)

1. **Keys: stormbloom and sugar** (the generator adds gold dust as its reagent). Of the core ten, sugar is the one
   whose node moves no shipped node; feather, egg and rabbit foot each nudged neighbours.
2. **The lift is a push, not a wind source**: every half second a glider under open sky is given a climb of 0.45
   blocks a tick (`GliderGusts.SOAR_LIFT`), about a rim updraft's. Nothing above it but sky is the only test; there is
   no height cap, so a long glide can climb toward the cloud layer. Tune after a client look.
3. **Three minutes, Act 4**, like the moonstep draught beside it.
4. **The generator is the source again**: starmoss's item (`exile_wilderness:starmoss`) and stormbloom's path were
   hand-edited into the ingredient roster; both are now in `gen_alchemy.py`, so a rerun keeps them.

## Vanilla villages off for the generated settlements (2026-12-08, agent defaults, docs/worldgen.md § Villages, #2698)

1. **Switched off now, before the settlement boot check (#2697) is seen.** The ticket was taken as the go-ahead. The
   switch is one table in `tools/worldgen/structure_spread.py` (`SWITCHED_OFF`): if #2697 finds settlements too thin
   or not generating, drop the two entries and rerun the script, and vanilla villages are back as they were.
2. **Terralith's fortified villages go too** (`terralith:rare_village`), not only vanilla's: they are villages of the
   same kind and would be the only unconverted towns left. Nova Structures' village sets were already cut (#569).
3. **Settlements are villages to the game's tag** (`#minecraft:village`), so discovery, the map's settlement layer
   and the town's name work as they did for vanilla villages. Anything else that reads the tag (a mod avoiding
   villages, a village loot or advancement check) now sees settlements as well.

## Villager-bearing structures after the villages went off (2026-12-08, agent defaults, docs/worldgen.md § Villages, #2743)

Read from the structures' own NBT: a set goes off only when its houses hold vanilla villagers, since each villager
founds a Commons town through `VillagerConversion`. Off sets are in `SWITCHED_OFF`, `tools/worldgen/structure_spread.py`.

1. **Off: `additionalstructures:villager_structures`.** Four villager houses (three with villagers, one with a
   zombie villager), a Nether villager house and two farms, overworld and Nether. Lone houses are towns of one.
2. **Off: `explorify:dark_forest_settlements`.** A small village with a bell and job blocks; nine of its 13 houses
   hold villagers. It was Act 2 Settling content in the master list; the settlements cover that role.
3. **Kept: `ribbits:ribbit_village`.** Ribbits are their own frog folk with their own trades; no vanilla villager in
   its 29 pieces, so no stray town.
4. **Kept: `alexscaves:gingerbread_town`.** Candy cavity's joke, peopled by gingerbread men; no villagers.
5. **Kept: `nova_structures:ruin_town`, `mvs:villager_statue`, `paraglider:tarrey_town_goddess_statue`.** A ruin and
   two statues: no villagers and no town to found.
6. **Not here: villagers in taverns, camps, forts and other mods' mob pieces** (Trek, Moog's, Aquamirae, Goety,
   Iron's evoker fort, Dungeons and Taverns, Friends and Foes' illusioner shack). Cutting those would cut good
   content; a lone villager founding a town is a `VillagerConversion` rule, fixed there (#2744).

## Paths between the generated settlements (2026-12-08, agent defaults, docs/townsfolk-and-merchants.md § Roads between towns, #2699)

Generated settlements are ordinary Commons towns. Outside a realm they linked by reach only: a hamlet-sized town reaches
320 blocks by trail, and a road needs two villages within 640. With hamlets on a 576 grid and hubs on 1,440, most
stayed unlinked.

1. **A tree, as #131's plan drew it (agent default; Ian's call).** Towns founded from generated settlements and in no
   realm feed toward the hub nearest them, and each hub feeds the next hub in toward the Foundry (`TownLinks.hubs`,
   Exile Command `compat/SettlementHubs`, on the realm roads' `FeederTree`). These links open whatever the distance.
   This is an exception to the 2026-12-05 card "By reach only", which predates the settlements. The other choice is
   to keep reach only and leave most hamlets with no path.
2. **Hamlet and steading links stay footpaths until both ends are villages (agent default; Ian's call).** The worn
   dirt path from 762b4938 marks the way at once. Hub to hub is a road from the start: paved, charted, with coach
   stops. #2699's "paved roads between a hub and its hamlets within a few days" is not met. Meeting it would mean the
   hub paving roads to hamlets, an exception to "a road wants a village at both ends".
3. **Steadings get a footpath, no signpost (agent default, the ticket's).** A steading within 96 blocks of a town
   joins that town. Otherwise it feeds the cheapest neighbour on the way to its hub: usually the nearest town toward
   the hub, not always the nearest town.
4. **Speed is not tuned (rule: don't block on balance).** A fresh hub's gang is 2 hands at 24 blocks a day, so a road
   to the next hub (about 1,700 blocks) takes weeks and stops when the market runs out of stone. Raise `GANG_PER`,
   `Kind.ROAD.blocksPerBuilderDay` or the hub's starting stone if Ian wants roads within days.
5. **Wake settlements walk far.** The Wake has no hubs, so its hamlets and steadings wear footpaths of a thousand
   blocks or more out to the nearest Settling hub.

## A lone villager founds no town (2026-12-08, agent defaults, docs/worldgen.md § Settlements on the town layouts, #2744)

1. **Who may found a town**: a settlement's settler (`VillagerConversion.settle`), and a villager standing inside a
   `#minecraft:village` structure (the generated settlements are in it) or an `#exile_commons:one_town` faction
   capital. Anyone else within a town's ground joins it as before. A meeting bell alone does not make a town site:
   player towns come from charters and deeds.
2. **Everyone else keeps their post**: a villager from a tavern, camp, fort, mob piece, cure or spawn egg away from
   any town goes on the nearest town's books in its dimension (any distance) as a hireling or trader, with no
   bedroom taken (`ownsBedroom` false), and their home is where they stood, so they stay at the tavern or camp.
   Being on the books is what makes them hireable (`Payroll`, `HireTalk`) and paid.
3. **With no town in the dimension** (a Nether villager house before any Nether town) they stand alone: a
   townsperson on nobody's books and not hireable. Nothing later puts them on a town's books; that waits on a need.
4. **Golems**: a wild iron golem follows the same rule; away from a town site it becomes a guard on the nearest town's
   books, keeping its post.

## Textile hub: which vat dyes a pick (2026-12-08, agent defaults, docs/process-command-centers.md § The textile room, as built, #2740)

1. **The pick names the colour; the vat follows.** For each colour a dye vat of the room holds, the loom's Recipe band
   shows a dyed card of each good the dye can dye (one click, no colour menu). The courier uses the first vat of the
   room holding that dye. A vat's colour counts as the nearest of the sixteen dyes, so a mixed vat offers its nearest.
2. **What can be dyed is what a dye dyes on a crafting grid**, the vat's own rule: the room's rack products after their
   drying, and dyeable goods on the shelves (`#minecraft:dyeable`, leather armour). Wool and other dyed blocks are left
   out to keep the band short. No rack product has a dye recipe yet, so a dyed rug or dyed leather waits on a recipe.
3. **Dyeing is the hand's use, done by the courier's hand.** The vat dyes through the game's own use of the item on it,
   with no time of its own; only the carry to the vat adds time. The picker gets the hand's Tailoring through
   `TextileRoom.dyed`, as the hand would, if on line.
4. **A vat that changed its dye on the way**: the good goes back on the shelf and the row waits (`no_vat`) for a vat of
   its colour. A vat of the colour that will not dye it: the good goes back as it was and the row ends.

## Residential districts raise houses (2026-12-08, agent defaults, docs/plans/districts.md § 6, #2450)

1. **"Newcomers take homes here first" needs no new code (agent default).** Commons hands out homes by bedroom, not
   by place: the room ledger counts every bedroom in town ground, and a newcomer arrives when one is free. A house
   raised in the quarter is the bedroom they take. Nobody is steered toward the quarter's houses over others.
2. **A lot in the quarter, not yet next to a road (agent default; follow-up #2748).** Houses go anywhere free inside
   the largest residential district, facing the hall. The plan's "next to a road" waits for #2748, since most towns
   have no drawn road yet.
3. **The GameTest raises the house the test picks (agent default).** Which building growth picks is random, weighted
   by need; the JUnit `needsWeighCandidates` covers the weighting. The GameTest checks the rest: the town reads as
   short, the house goes where growth would put it, builders raise it, its bedroom is counted free, and a newcomer
   takes it.

## Post keepers' day and their first town (2026-12-08, agent defaults, docs/worldgen.md § Settlements on the town layouts, #2746)

1. **The post is their home for good** (`TownspersonEntity.keepPost`, saved; `Townsperson.post` on the books). The
   day runs there: work sites and a bed searched within 24 blocks of it (`FolkDay.POST_REACH`, against 48 in town),
   the market hour at home, and no Market Hall, haunt or yard errand in town. A player's day hire still takes them
   along and a Command Post station still holds them; both are the player's doing.
2. **They don't migrate.** A post keeper the town's mood would send elsewhere stays at the post.
3. **The first town founded in a dimension takes on every post keeper held there** (`PostKeepers`, called from
   `SettlementData.found`, so charters, settlements and commands all count). Later towns don't re-sort them to the
   nearest; whichever town took them keeps them.
4. **A post keeper never placed** (their chunk was not loaded) is placed at the post by the daily tick, not at the
   town's centre, once the post's chunk is loaded.
5. **Not changed**: the job market and the watch draft may still give them another trade or a guard's duty; a
   guard post keeper walks the watch round the post. Revisit if they are drafted away from posts in play.

## Cavern site kind: scoring, column refusal and the mouth as gate (2026-12-08, agent defaults, docs/cavern-towns.md, #2661)

Defaults for the rest of the cavern site kind (`role/growth/CavernSite`); tune on the boot tour (#2697).

1. **A real cave or nothing.** A cavern settlement stands only on a real cave floor in its band (two open blocks over
   rock in the generator's noise, so noise caves and aquifers count, carvers do not). The seeded depth cut into solid
   rock is gone: steadings move into a cave, as the card says.
2. **The best of five spots.** The placement point and four spots 32 blocks round it are scored; the most needs met
   wins, ties to the middle. Steading one need, hamlet two, hub three with shelter (a hub always sits on a ruin).
3. **What counts.** Water: any water 6 under to 10 over the floor at the spot, 6 out each way or on the ring. Crossing:
   16 spokes at 12 blocks, three separate runs of walkable floor, or a spoke that falls 8 with floor again 12 beyond it
   (a chasm a bridge spans). Shelter: a mineshaft, ancient city, trial chamber or `create_ltab` cave ruin placed within
   4 chunks, until the Artificer delve-ruins exist (#2662 adds theirs to `cavern.shelter_from`).
4. **Columns read from placements, conservatively.** At generation a cavern start is dropped within 6 chunks of a
   potential surface steading, hamlet, hub or vanilla village (their spread and frequency by the seed, not their
   ground checks), so it errs toward refusing; a cavern steading also keeps clear of cavern hamlets. At founding a
   cavern hall inside a standing town's column is refused and its buildings stand empty, as a derelict holdout; a
   surface settlement whose hall is in a town's column (a cavern town's included) joins that town.
5. **Hamlets widen to 40.** A cavern hamlet's chamber is at least 40 blocks each way; a steading's is its buildings
   plus the margin. The hub's density-function cavern is #2662's.
6. **Paths end at the mouth.** A cavern town's roads and footpaths are planned to the ground just outside its stair
   (`TownBuilds.Town.mouth`, Commons `RoadWorks.gate`); routes planned before this keep their old end.
7. **Deep peoples moved to #2662.** The site's score is kept on the town (`TownBuilds.Town.cavernSite`: water,
   crossing, shelter bits) for #2662 to weigh the deep species by; overworld holdouts are settled as surface ones are
   until then.

## Workshop quarter: fitted smithies (2026-12-08, agent defaults, docs/plans/districts.md § 6 D9, #2451)

1. **"Where the chain readout shows a gap" is growth's `Needs.shortTrades` (agent default).** A trade whose goods ran
   short on the town's last day weighs up every stage housing that trade, and `Sites.find` puts a workshop in the
   largest workshop district. The post's readout tab (#753) shows the gap to the player; nothing waits on it.
2. **A raised workshop is fitted for its trade (agent default).** A station work goal may name a `fitting`; the builders
   raise that station by the first stage's work spot and an in and an out Work Crate against it, as the stage's last
   steps, paid from the stores like every other block (`role/growth/Fittings`). Nothing is set free.
3. **The smith's fitting is the bench vise, its in crate chalked for iron ingots (agent default).** It is Act 0-1, a
   single block, and trains Smithing, so the smith's goal (`tend_furnace`, place `smithing`) finds it. The blast furnace
   is a multiblock and too late. The sample is chalked free when the stage stands: it is a lid mark, and the town's
   haulers stock the crate from the stores.
4. **One fitting per trade per building, at its first stage only (agent default).** Spots are read from every stage of
   the variant, so a later upgrade never builds over the station. A workshop with no room for a station and two crates
   by its work spot (the Japanese forge) gets none, and its trade keeps the daily figure (never leave a hole). Other
   trades' fittings: #2749. Generated settlements: #2750.

## Greenhouse hub: picks, the best line and the reader (2026-12-08, agent defaults, docs/process-command-centers.md § The greenhouse, #2678)

1. **A pick is a pair of lines (agent default).** The panel's Recipe band takes one click per card, so each card is a
   pair of two lines of one crop already in the house's chests, at most 16, named for both. Seed packets are not read
   yet (#2751).
2. **The best line is the most yield times growth, a tenth more for each hardiness, true-bred first on a tie (agent
   default).** Hybrid vigour counts, so a fresh hybrid usually wins. Revisit if players want a "breed true" mode that
   prefers true-bred lines.
3. **One seed of the best is replanted, in the first bed (agent default).** The hub runs one cross per pick and does
   not keep selfing the replant; it grows on as a crop by hand. The rest of the harvest, produce included, goes to a
   chest.
4. **The gene reader is the plate with a Breeder's Loupe in the chests (agent default).** Reading by hand is instant
   through the loupe, so the read stage takes no time; with no loupe the cross waits (`loupe`). No new block.
5. **The crops' own clock (rule kept).** The hub never ages a crop: the grow stage ends when both parents are ripe from
   random ticks. Its time left is an estimate from the pace the two have kept since planting (vanilla's expected pace
   before they grow a stage), shown as a figure only.
6. **A parent taken by hand restarts the cross (agent default)** with two fresh seeds and two new beds; the picker's
   first true-line harvest pays Farming XP as by hand.

## Workshop fittings for every trade (2026-12-08, agent defaults, docs/plans/districts.md § 6 D9, #2749)

1. **The four smithing trades share the bench vise (agent default).** Toolsmith, armorer and weaponsmith join the
   smith on `tend_furnace` (place `smithing`), so their workshops are fitted with a bench vise and an in crate chalked
   for iron ingots, as the smithy is. Converted workshops with room: smith 4 of 7, toolsmith 1 of 2, armorer 1 of 1,
   weaponsmith 3 of 5; the rest (the Japanese forge, the Byzantine toolsmith) have no room or no work spot and keep the
   daily figure.
2. **The cook's fitting is the prep table: wheat in, bread ordered (agent default).** It is one block, trains Cooking and
   works from crates alone; the cook's table needs a whole kitchen of appliances. A station that makes what it is asked
   for needs an order, so a fitting may name one (`"order"`), chalked on the out crate's lid as the sample is on the in
   crate's. No converted kitchen has room for it yet (the Seljuk kitchen's work spot is boxed in; the Inuit food prep
   house has no work spot), so cooks keep the daily figure until one does (#2754).
3. **No fitting for trades that don't work a station (agent default).** The builder's default role is mender and the
   butcher's is hauler, so neither works a station unhired, and a fitting would stand idle. Farmers, fishers, gardeners,
   hunters, miners, woodcutters, shepherds and masons work their districts or the land.
4. **Tailor, cleric, dyer, glassblower and brewer wait for a station (agent default).** No Exile Core station trains
   tailoring, alchemy, dyeing, pottery or fermentation yet (the textile and apothecary workshops have no table block;
   kilns train nothing), so they keep the daily figure (#2755, with #2135 and #2134).

## Surface site scoring (2026-12-08, agent defaults, docs/worldgen.md, #2752)

1. **The surface reuses the cavern site's scorer, not a copy (agent default).** `role/growth/SurfaceSite` scores the
   same five spots with `CavernSite`'s `Score`, `Pick`, needs and ruin check (`near`): a steading needs one need, a
   hamlet two, a hub all three, the ruin always. The spot itself must be dry land (no water, beach, river or sea biome).
2. **Water is a stream, river, lake or shore within 20 blocks (agent default).** Read from the noise's standing water
   (named river, sea or lake by biome) and from the drainage plan through a new level-free Core hook, `WaterPlan`
   (Exile Wilderness's `Drainage` answers it; no plan yet, the noise alone). The old well isn't read.
3. **A crossing is a ford, river narrows or a pass (agent default).** A planned stream is fordable; a river is narrows
   where dry ground comes back 40 blocks out; a pass is level ground (within 3) two ways through and ground 8 or more
   higher on two sides, on a 20-block ring. Road crossings don't count: roads are laid after settlements. Sea straits
   and lake narrows don't count.
4. **Shelter is a ruin set that may place within 4 chunks, 6 for hubs (agent default).** Create's ruins, Explorify's
   ruins, trail ruins, Nova's ruin town, wild, desert and jungle ruins, and Goety's ruined monastery; Blooming Nature's
   swamp ruins are left out (spread 7, so nearly every site would read sheltered). Hubs read 6 chunks so a hub start
   meets its ruin about half the time instead of about a third: a start that fails leaves its 90-chunk region with no
   hub, so this is a balance call for the tour.

## Undergarden cavern towns: placement, the hub's hall, peoples by site and the lamp-day (2026-12-08, agent defaults, docs/cavern-towns.md, #2662)

Defaults for the Undergarden's towns; tune on the boot tour (#2697).

1. **The card's counts win over "a quarter of the surface spacing".** About 20 steadings, 8 hamlets and 3 hubs on the
   layer; a quarter of the surface grids would put thousands on its 77,000 chunks. Grids of 44, 56 and 90 chunks give
   about 40, 25 and 10 tries, which the site's needs thin to about the counts.
2. **The layer's roof is its own.** `cavern.ceiling`: the floor is read from y 110 down (the Undergarden runs y -64 to
   127), not 40 under the world's surface, which there is the roof; no stair is cut, and bedrock is never cut. Walls
   and floors are depthrock and polished depthrock.
3. **Shelter below is the catacombs and depleted mines**, not the forgotten vestiges (every few chunks, so every site
   would read sheltered). A hub carves its own ruin hall and counts as sheltered (`ruin_hall`) until the Artificer
   delve-ruins exist (#43); then the hall sits on one and `ruin_hall` goes.
4. **The hall is Thanok's shape at a tenth.** Superellipsoid, squareness 3, radius 72, 8 blocks of straight wall and a
   36-block dome, edge 6 with a crag noise of 0.6: open 116 to 122 across and 36 to 40 high over a flat floor across
   seeds. Restated in Exile Command (`HubHollow`), since Command does not depend on Wilderness; a third user moves
   `HollowShape` to a shared library.
5. **Heat is a draw, not a need.** Lava by the floor marks the site (`Score.HEAT`) for the Runehands and kobolds and
   sites nothing on its own.
6. **Weights: 1 each, +4 for a people's draw.** Runehands heat, Formici a crossing, Myconi water, Lithari a ruin;
   kobolds +2 with heat and never lead (a faction's race, as `Folk.mix` already rules); Skritchi 2, +1 a hamlet, +3 a
   hub; Myconi 0 where it is hot and dry. The mix is drawn once at founding (`Folk.weighted`), so overworld holdouts are
   peopled the same way.
7. **Lamps are light blocks the town turns.** Level 5 at night to 15 at noon on vanilla's daylight curve over the local
   surface sun, every 5 seconds in loaded chunks; on a deepslate post at the chamber's edge, on a chain under a hub's
   roof every 16 blocks. A visible lamp fixture, a lamplighter acting it out and schedules on the lamp-day are #2758.
8. **Split out:** the hub's chain lift (#2757), the cavern kit (#2759).

## HBM slice 1: the module, enrichment and Oritech's fuel (2026-12-08, agent defaults, docs/plans/hbm-port.md, #2523)

Defaults for the first slice of the HBM's Nuclear Tech port (`mods/hbm-ntm`, mod id `hbm`). Code uncompiled
(javac type-checked against NeoForge 21.1.267); sprites are placeholders (#2761).

1. **The cascade runs in Oritech's centrifuge, not CelesTech's** (Ian's call to confirm). The plan merged NTM's gas
   centrifuge into CelesTech's. CelesTech is All Rights Reserved, has no fork in the repo, and its separations are
   code-made into three fixed tanks (hydrogen, helium, deuterium), so a UF6 recipe there means an unasked fork or a
   mixin into a closed mod. Oritech's centrifuge does the same verb (separate by mass), is our CC0 fork, opens at Act
   7 and takes fluid recipes as data. Each pass is a `oritech:centrifuge_fluid` recipe in the port's jar behind a
   `mod_loaded` condition; a cascade is centrifuges with the fluid addon piped in a row. #2762 holds the CelesTech
   road if Ian wants it.
2. **Two passes, not three.** The grades are natural, reactor and weapons (plus depleted tails), one per pass, so
   natural reaches weapons grade in two passes. The issue's "three passes" would need an intermediate grade with no
   verb of its own (rule 2). The GameTest checks the pass count against the grade ladder.
3. **Grades are fluids while they spin, items once deconverted.** UF6 is three fluids (natural, reactor, weapons) so a
   centrifuge pipes into the next. Deconversion at the Chemist's lab (enriched UF6 and hydrogen in the retort) gives
   the solid and the HF back. Natural uranium is ChemLib's (one item per element); only the other grades are new.
4. **Yields:** 2 uranium dust and a bucket of sulfuric acid leach to 2 yellowcake; 2 fluorspar and acid to a bucket of
   HF; yellowcake and 2 HF to a bucket of UF6; a pass is 1000 mB in, 250 mB of reactor grade (or 100 mB of weapons
   grade from reactor grade) out with depleted uranium. Two pellets now cost 8 uranium dust instead of 4. Ring 6 and
   Chemistry 55 at the lab (Act 8).
5. **Fluorspar is crushed from the fluorite gem** (any purity, Create's crushing wheels, 4 to 6). The pack has no other
   fluorite item; the gem is Act 1, so fluorspar is easy by Act 8. A lead-ore byproduct (fluorite is the gangue of lead
   veins) is the other road if gems prove too scarce.
6. **Oritech's uranium gem is cut.** Its only job was pellet feed; the three pellet recipes take two reactor-grade
   uranium where they took two gems, and the atomic forge's gem recipes are removed (`recipe_rules/nuclear.json`).
7. **Carried radiation is a new exposure trigger** (`carried`, Exile Core `body/ExposureTable`): reactor-grade
   uranium and natural or reactor-grade UF6 at 0.0002 a second each, weapons grade at 0.001, counted to a stack; lead
   lining cuts it. Depleted uranium carries none. HF's lung hazard waits for spills (slice 2, #2524).
8. **Buckets are sealed.** HF and UF6 have no world block; their buckets fill and empty tanks and machines only.
9. **Depleted uranium has no use yet** (material-roles: open, #2763). Candidates for later slices: dense plate, shielding,
   penetrators.

## Shared site score (2026-12-08, agent defaults, role/growth/SiteScore, #2756)

1. **One scorer, two readers.** `role/growth/SiteScore` holds what both site kinds share: the five spots (the
   placement point and four 32 blocks out), `Score` with its `heat` mark and `marks()`, `Pick`, the needs per size
   (`needs`, `enough`, `count`), the pick itself (`choose`: the best spot meeting enough, ties to the nearer), the
   ring's `passages` and the ruin check `near`. `CavernSite` reads cave floors and `SurfaceSite` dry ground, and each
   hands `SiteScore.choose` a spot reader; neither reaches into the other. Behaviour is unchanged.
2. **`heat` stays on the shared `Score`.** It is a cavern draw (#2662) the surface never sets; one record with an unset
   mark is simpler than two score types for one packed `marks` field.
3. **`SHELTER_CHUNKS` (4) moves with the ruin check.** Caverns use it as before; a surface structure still overrides it
   with `surface.shelter_chunks`.
4. **Hub frequency on the tour stays open** (#2756 part 1): it needs a booted test world to count hubs per ring.

## Cavern towns on the map and Ledger (2026-12-08, agent defaults, docs/cavern-towns.md § Ties, #2753)

1. **Core asks where a place is entered; the builder answers.** `exile_core/world/structure/WayIn` (a list of answers,
   like `StructureVetoes`): Exile Command answers from a start's mouth piece (`CavernWayIn`: the gate by the top of the
   stair where the paths end, and `top - floor` blocks down). Wilderness's village discovery records the found town at
   that gate with `below`, so the map, the compass bar, the Ledger and its beam all point at the stair, not at rock.
2. **The record keeps its kind.** A cavern town is still `kind: "village"` with an extra `below`; everything that reads
   villages (the gazetteer, charting, homes, the compass bar) goes on working, and only the marks read `below`.
3. **Icons before words.** The map: a cave-mouth icon (8 px, hand-pixelled like the other map icons, the village
   icon's outline green) and the depth after the name, "Hollowmere ↓54". The atlas's Landmarks: one Villages filter
   holds towns on and below the ground (no extra chip); "Town below ground" on hover. The Ledger's Places: a cave-mouth
   glyph, the line led by "↓54", and "54 blocks below the ground, marked at its way in" on hover. The Town Ledger desk:
   a second line, "Below ground: 54 blocks down. Way in at x, z".
4. **The desk reads the town, not the structure.** Commons `SettlementData.Town.gate()` is `RoadWorks.gate` (the mouth
   Exile Command already gives the roads) and `below()` is the gate's height over the hall; a town on the ground reads 0
   and shows nothing new.
5. **Undergarden towns have no mouth: marked at their hall, no depth figure.** The whole layer is below ground, so a
   depth under its roof says nothing a player can use; the layer is reached the way the Undergarden is. They are not
   yet found or marked at all (the Places and the map are overworld-only): #2760.
6. **The world-map forecast keeps the hall.** `WorldMapPlaces` forecasts starts without assembling pieces, so the mouth
   (within a chamber's width of the hall, a pixel or two at the forecast's scale) is not known there; its settlement
   layer already names the cavern ids.

## Cavern delve: inverted market, guide, bunks, Thanok's migrants (2026-12-08, agent defaults, docs/cavern-towns.md, #2663)

1. **Cave goods are existing commodities.** Mushrooms and cave crops are `produce`, crystal is `gems`, lamp light is
   `fuel`; no new commodities. Keep: one verb each, no new items to draw.
2. **The lean is data.** A `site:cavern` appetites basket (grain 0.2, meat 0.1, timber 0.2, cloth 0.03, fuel 0.2 a
   head, all needs) and a daily cave gather through `RegionalStaples` (its first use in game, for cavern towns only;
   the surface gather stays #1459). Any `site:` feature is a folk trait.
3. **The guide is a specialist, not a trade.** A route slip is a service, not a stockpile good, so the guide is the
   Delve Guide specialist with a verb (like the Mender), arriving at cavern hamlets and hubs. Fee 40 copper.
4. **The slip is paper with the way in it**, as Core's letters are written books: no new item or sprite. It marks the
   map while carried and crumbles within 8 blocks of the way.
5. **Ways down known today:** only seamed floors, straight under the town. Overworld cavern hamlets have none to sell
   until burrows, poles and Thanok's lift register (#2764), as does hiring the guide to walk you.
6. **Bunks:** any town building with a free bed, no tavern needed, 3 days for 12 copper, through the inns' lettings.
7. **Freed Runehands** settle one by one into cavern towns with a free bedroom: Migration's pick, else the nearest.
   Same dimension only. Thanok's uprising (#2267) calls `Resettle.freed`.

## Places below: Undergarden towns found and marked (2026-12-08, agent defaults, docs/cavern-towns.md § Ties, #2760)

1. **Per dimension, not an Undergarden special case.** A place record (Wilderness's landmarks and places, Core's
   homes, Legends' rumour pins) out of the overworld carries `dim`, the dimension id, and that dimension's own x and z;
   no `dim` means the overworld, so every old record reads as before. Readers compare a record only with places in the
   same dimension: the compass marks, a map's lettering, the Ledger's way and beam, the gazetteer's towns. Nothing is
   converted between layers (the Undergarden's 1:4 is its own disc, `docs/globe.md`).
2. **Undergarden towns are villages.** The three `settlement_undergarden_*` structures join `#minecraft:village`, so
   the one village discovery finds them. A village's key out of the overworld is `village@<dim>@<chunk>`, so it never
   takes an overworld village's key in the same chunk; overworld keys are unchanged.
3. **Named by their town, marked at the hall.** Where the level has no geography to name a settlement, it takes the
   name its town really took, at the town's hall, through Core's `world/Towns` (Commons answers from
   `SettlementData.townAt`). It is recorded once the town is founded; a settlement refused as a town stands empty and
   unrecorded. No depth figure (the #2753 default: the whole layer is below ground). Overworld naming is unchanged.
4. **Discovery runs out of the overworld too.** Villages and landmarks there are found, the location tag names the
   one you stand in, and the compass bar marks that dimension's finds (the Foundry mark stays an overworld one).
5. **The Ledger.** A place out of the overworld with no region reads "in the Undergarden" (its dimension's name); its
   direction reads "another dimension" and its beam stands only while you are in it. The sketch map draws the places of
   the dimension you stand in, or the overworld's when none of them lie there.
6. **Maps.** A map of any dimension letters the finds made in that dimension; only overworld maps get the geography.

## HBM slice 2: land contamination (2026-12-08, agent defaults, docs/plans/hbm-port.md, #2524)

1. **One field, two kinds.** `exile_core/contamination/ContaminationData` sits beside `PollutionData` (a SavedData per
   dimension): per chunk a level and the tick of its last write, kept apart for fallout (halves every 8 in-game days)
   and spills and meltdowns (every 40), so a chunk hit by both decays right. Decay is lazy, worked out on read
   (rules `world/Contamination`). The clock is the game clock until the sim core's unattended clock installs itself
   (`LandContamination.installClock`, #2364).
2. **Units a Geiger counter reads.** One unit is one exposure band: the land row in `exile/exposure/nuclear.json`
   (`"min_contamination": 1`, 0.0001 a band, to 500 bands) sets radiation sickness in after about 2.8 hours at 1,
   17 minutes at 10 and under 2 at 100. The counter clicks for it as for a fuel port (1 unit is a click every 15 s,
   300 is the top rate). Draft numbers (rule 10).
3. **Scrape: each column once.** Digging a column's top layer of topsoil (`#exile_core:contamination/topsoil`, the top
   three blocks) takes a share of the chunk's level, sized so every one of the 256 columns takes 80% in all. A
   column counts once until fresh contamination lands. The share rides off on the dropped block as a data component
   (tooltip: the trefoil and the figure). Carried, it doses you. Placed at Y 0 or above, it contaminates that chunk
   again (as a spill). Below Y 0 it is buried and gone; in any container it is drummed.
4. **Wash: rain or a sprinkler.** Every 30 s each loaded contaminated chunk with rain on its middle column or a
   sprinkler block entity in it (`#exile_core:contamination/washers`: Create Things and Misc's running sprinkler,
   Farm & Charm's water sprinkler) loses a share: two in-game days of it halve the level. Snow counts as rain.
5. **A sealed room keeps the land off, not your pockets.** The land row has `"room": true`: inside an enclosed room
   the chunk's share is zero (the vault door's shelter, row 17), while scraped soil you carry still doses.
6. **No client sync.** The counter is server-side clicks and the soil's load is an item component (synced with the
   item), so the field never leaves the server. A dial face for the counter is a follow-up.
7. **The seam.** The port declares `com.hbm.ntm.api.ContaminationSink` (fallout or spill, plus a read); Exile Core's
   `compat/hbm/HbmContamination` answers it when `hbm` is loaded (`compileOnly project(':hbm-ntm')`, Core to port
   only, plan § 3 point 4). Nothing in Core names HBM beyond that adapter.
8. **Deferred:** contaminated crops and grazing (an item load on harvests from hot chunks), the hydroactive alkali
   metals rule, and the counter's dial face have their own issues (#2767, #2768, #2769).

## Cavern towns backfill and bunks (2026-12-08, agent defaults, docs/cavern-towns.md, #2765)

1. **Backfill at every server start, not a one-shot flag.** `CavernStaples.backfill` gives `site:cavern` and the
   `cavern:` features to any town whose book has a site score, a mouth or lamps; it only adds what is missing, so
   running it every start costs a pass over the books and changes nothing twice. No version flag to keep.
2. **A lapsed lease ends its spawn.** When a bunk's or inn room's lease runs out, a spawn at that bed is cleared and
   the player is told ("Your lease ran out: the rented bed is no longer where you wake."), at login and every ten
   seconds online (`Leases.lapse`); renting a different bed clears the old one's spawn too. The lapsed lease is
   dropped then, so lapsed leases are no longer pruned when someone else rents (an offline tenant's spawn is cleared
   when they return). If the building has since become theirs, the spawn stays. Ian may prefer the spawn to linger
   (it is a vanilla bed, after all): one line in `Leases.lapse`.
3. **Beds work in the Undergarden as shipped.** Its dimension type (Undergarden 0.9.6) has `bed_works` true, `natural`
   true and `fixed_time` 18000, so a bunk sets spawn and sleep is always allowed (the night never passes there). No
   respawn-anchor rule. Checked from the jar, not in play.

## Places below, loose ends (2026-12-08, agent defaults, docs/cavern-towns.md, #2766)

1. **Maps under a ceiling draw the floor.** The Undergarden's dimension type has `has_ceiling` true, so vanilla's map
   draws noise there. Every ceilinged level (Undergarden, Nether, Core) now inks a held map's pixel from the floor of
   the column's highest open space below the roof (scanned from the top of the logical height), in the floor block's
   map colour with the usual relief; solid rock is left blank. Same rule as the world map's sampler, so the two agree.
   Floors are kept for 20 ticks per column so a pixel's neighbours are read once. The survey-outline mode is
   unchanged (open floor is parchment, rock blank).
2. **Old dimensionless records are migrated where it is certain.** Before #2760 only walking into an adopted
   structure recorded a place out of the overworld; such a record (key `<structure>@<chunk>`) gets the one dimension
   whose generator can place that structure, once per player. Anything ambiguous stays overworld.
3. **`Charting.known` compares only places in the reading dimension.**
4. **A dimension mid-line is lowered:** a `dimension.<ns>.<path>.in` lang key if present, else a leading "The " becomes
   "the" ("in the Undergarden"); "Factory Halls" gets `.in` "the Factory Halls".

## HC2 fruit trees (2026-12-08, agent defaults, Ian may overturn, #2521)

1. **Kin is the order.** A grafted HC2 tree goes on a stock of the pack's that shares at least its order; with none, it
   gets a wood of its own (as fruit_woods.json does). That makes four new woods in Exile Wilderness, each with a wild
   stock species: **olive** (Lamiales), **pawpaw** (Magnoliales; nutmeg and soursop graft on it too), **guava**
   (Myrtales) and **star fruit** (Oxalidales; rather than going on rubber). Tamarind moves to acacia (Fabales).
   Gooseberry stays on hawthorn and papaya on mango: neither has timber worth a wood, the kiwi-on-maple precedent.
2. **Every kept tree has its own leaves**, the primitive of its Dynamic Trees leaves, so a sheared leaf is its scion.
   Graft = scion leaves + the stock's seed + straw at the workbench, Farming 10 (Fruits Delight's pattern, Act 2). A
   grafted tree drops its stock's seed (`seed_drop`), never its own.
3. **Wild trees by climate:** the grafted species' wild stands follow harvestcraft_table.CLIMATE_BIOMES, and HC2's own
   worldgen goes off once every species exists.
4. **Pepper, vanilla and passion fruit are trellis crops**, not trees: planted from a cutting, they climb a fence, wall
   or rope (`exile_wilderness:trellises`), and a ripe vine is picked by hand and fruits again. Cuttings come only from
   the tropical wild gardens (Act 3) and a broken ripe vine.
5. **Dragon fruit is a cactus**, a Dynamic Trees Plus pillar cactus on savanna sand; its fruit gives a cutting one time
   in four.
6. **Art is placeholder** (tools/textures/orchard_placeholders.py; the new woods copy fig, durian, mango and lychee)
   until #2770.

## Delve guide's walk and overworld ways down (2026-12-08, agent defaults, docs/cavern-towns.md, #2764)

1. **The walk is the guide's own line, not a day hire.** Specialists are not hireable for a day (`Payroll.hireable`),
   and a guide leads rather than follows, so *Walk me down* sits in their talk box beside *Route down* and runs on a
   new general mechanism, Commons `Escorts` (rule `work/Escort`), which any mod can use to send a townsperson ahead of
   a player. Verb: lead.
2. **Fee: 80 copper, twice the slip, slip included**, before the price level and the guide's mood; to the town's
   treasury as the slip's fee is. Offered only for a way more than 16 blocks off.
3. **States and numbers:** lead at a walk (speed 0.6); wait when you are 12 blocks behind, go on within 6; there when
   the guide is within 4 of the way and you within 8; stop after 20 seconds without a block of headway; home 10
   seconds after either, or after a minute with you over 64 blocks off or offline. One plain line per state with the
   blocks to go. No teleport catch-up (hired hands have one; a guide waiting for you is the readable version).
4. **Burrows are written down, not predicted.** A burrow is a placed feature with no locator, so `BurrowIndex` files
   each as it is dug (worldgen queues it, the server files it) or the first time someone drops through it; burrows in
   land generated before this join on first use. A guide knows those within 3,000 blocks.
5. **The Descent is sold before the Keeper falls**, named "shut until its Keeper falls": a soft gate, the slip only
   says where. The south pole's hatch and Thanok's lift register nothing: the Rising's crossing (#1576) and the Mines
   (#2267) are not built.
6. **The registry moved to Core** as `world/structure/Descents` (Exile Command's `WaysDown` reads it), as `WayIn` did,
   so Wilderness and Frontier never compile against Command.
7. **The guide's look** is a person entry by full id, generated from `tools/skins/folk.py` `OTHERS` into the owning
   mod's `exile_looks/residents.json`: the miner's outfit, lamp helmet, madder scarf; no new art.

## HBM slice 3: the RBMK (2026-12-08, agent defaults, docs/plans/hbm-port.md, #2525)

1. **A formed machine on Exile Core's system.** The definitions are the port's own data in Core's format
   (`data/hbm/exile/multiblocks/rbmk_3..19.json`, `tools/multiblocks/rbmk.py`): columns and lids are kept cells, the
   console is the controller and the control part (plate and Dusk panel), `"upgrades": {"slots": 6, "act": 8}`. The
   behaviour is Core's `compat/hbm/HbmRbmk`; the port never imports Core (seams `ReactorUpgrades`, `ReactorCrew`,
   `ContaminationSink`).
2. **Square grids, 3x3 to 19x19, one-block columns.** One template per size, all in group `rbmk`, so the largest that
   matches forms. Over 15 a side forms but runs only with chambers upgrades (+4 a side per chamber step, Boost.maxGrid).
   A column is one block under the lid layer, not several deep (the sim never needed depth); rectangular grids and
   deep columns are #2776.
3. **The sim runs only while formed.** A shield gap unforms the reactor, and unforming drops every rod (a fail-safe
   SCRAM). The plan's "keeps running unshielded and doses" is deferred to Ian (#2777).
4. **The world panel is separate blocks.** Lever (four notches: upper half of its face draws rods out 25%, lower half
   drives them in), AZ-5 (every rod in; holds until the lever moves), heat gauge (hottest column over the limit, on
   its face), keypad cut to four keys (the automatic rods' band, low and high ±50 °C; default 300 to 900 °C). Each
   serves the nearest reactor within 16 blocks. The Core plate's Hold or redstone rule is also an AZ-5.
5. **Boilers are a Create heater by heat.** A boiler column at 100, 400 and 700 °C gives Create heat level 1, 2 and 3
   (3 is a step over a superheated blaze), and draws 8 °C a tick per level (× capacity) while its tank holds water.
   The cooling tower pipes back 9 mB per level per tick (Create draws 10), so a closed loop still needs a little
   make-up water. Create is an optional dependency of the port.
6. **Upgrade mapping.** Speed = rod drive (crane later, #2774); efficiency = burnup per flux; capacity = the heat
   limit (1,500 °C × capacity) and the boiler draw (the steam store is not modelled); chambers = grid size; yield =
   outgasser output (breeders with #2775); extender as Oritech's rule. Core blocks may stand in the lid layer
   (`#hbm:rbmk_lid_layer`) so they set the quality.
7. **Meltdown is local.** A column over its limit: lids flung as debris, columns to debris, the console wrecked
   (which unforms it), an entity-only blast (no blocks broken), and land contamination (SPILL) of 60 + 25 per rodded
   column on the core chunk, halving per chunk ring out to two. A column with its lid off leaks a little contamination
   as it runs.
8. **Neutron sources start a core.** Ra-226Be and Po-210Be rods (upstream's) are needed in a cold core; polonium
   comes from the outgasser (bismuth in) or ChemLib. Lithium in the outgasser makes `hbm:tritium_cell`.
9. **Skill.** Forming needs Engineering 55 (a forming-tool use on any RBMK part below it is refused with the
   unskilled cue). Refuelling pays 4 Engineering XP, a control 1; building pays per Core's machine XP table.
10. **Recipes are plain crafting** with common tags (steel, lead, boron, graphite, beryllium, thorium, radium,
    polonium); MOX needs ChemLib's plutonium (`mod_loaded`). Draft, rule 10.

## Cavern hub chain lift (2026-12-08, agent defaults, docs/cavern-towns.md, #2757)

1. **Create's elevator, not a block of ours.** The issue asked to reuse a lift mechanism. The hub's lift is Create's
   own elevator pulley, cabin (glued with Create's super glue), redstone contacts (one column, two floors) and
   contraption controls, placed by worldgen from block ids (`role/growth/HubLift`, `HubLiftBlocks`). The verb is the
   car itself: use the pulley once to hang the car, pick the floor on board, press a landing's button to call it.
2. **To the floor seam.** The Undergarden's roof stays bedrock (the hive's floor is one-way), so the nearest seam is
   the floor's. The bottom landing's floor is the row over the seam band; the car stands on the top seam row.
3. **Power is a spring and a water wheel.** A source falls past a small water wheel into a drain, geared up twice by
   cogwheels to 32 rpm (about 2.5 blocks a second; half a minute to a minute for a hub's drop). No creative motor,
   no hand crank (you would be cranking from the wrong end of the shaft).
4. **Call buttons run on a cell.** Redstone runs on electricity, so each landing's button sits by a charged cell that
   decays like any other; once it is flat the car is called by riding it. Ian's call if the landing should call the car
   some lasting way.
5. **Without Create** the shaft keeps a ladder down its east wall and no car; the town still has its way down.
6. **Placement.** Beside the buildings' chamber (east, west, south, north in that order) on open hall floor, 2 blocks
   clear of it; no lift where nothing fits or the drop is under 8 blocks.
7. **Marks.** The Town Ledger desk says the drop and where to board (Commons `TownLedgerBlock.LINES`, a hook other mods
   add lines through); the delve guides know it as a way down (`WaysDown.register`, kind `hub_lift`).

## Lamplighter and the town clock (2026-12-08, agent defaults, docs/cavern-towns.md, #2758)

1. **A town clock, not an Undergarden case.** Commons' `world/TownClock` is the hours a town keeps: a content mod
   installs a `Source` that may give a town its own time of day; a town no source answers keeps the world clock, as
   every town did. FolkDay's day plan, shop hours (the market phase), work-goal hours (`Hand`), `CommonsRoles.workPhase`,
   the folk breaks' hours, the alarm's first light and the raid and invasion night all read it. Days are still counted
   on the world clock, so pay, stock and the daily step don't move.
2. **Cavern towns' source.** Exile Command's `CavernClock`: a town with lamps lives by `LampDay.timeOfDay` (the surface
   sun over its first lamp at its `sun_scale`), so the lamps and the folk keep one clock. Surface towns stay on the
   world clock for now (moving them to their local sun is its own change, filed as a follow-up).
3. **The lamplighter is a duty, like the guard.** Kept by the town's books, not chosen on the job market: one per 24
   lamps, none below four people (a steading's lamps turn on their own), never more than one in three people. Drafted
   as guards are (the jobless first). A lamplighter is not a guard (`Duties.watches`).
4. **Real work.** The `lamps` work goal (`light_lamps.json`, `LampRound`): lantern in hand, the lamplighter walks the
   lamps nearest first and stands a beat under each to turn it: full up past the daylight curve's middle (local
   sunrise), down below it (sunset). A lamp the walk cannot reach is turned from below with the pole.
5. **Called out of bed.** While their lamps are due the lamplighter is woken and kept up (`TownClock.CALLED_OUT`), so
   the dusk and dawn rounds happen even though they fall on the edges of the sleep hours.
6. **Never a hole.** With a lamplighter on the books and in the world, `LampDay` leaves the lamps to them; with none
   (unloaded, dead, a steading, no Commons) the lamps follow the daylight curve on their own as before.

## Ways down by preference, and the lift's card (2026-12-08, agent defaults, docs/cavern-towns.md, #2779, #2780)

1. **A way carries what it costs to reach, not a kind's rank.** `WaysDown.Way` gains `dig`, the blocks it leaves you
   to dig down by hand (0 for a made way: a hub's lift, a burrow, the Descent, Thanok's lift when it comes; the whole
   drop for a bare floor seam). The guide sells the way with the least `cost`: blocks walked across the ground plus
   `DIG_COST` (4) a block dug. No lift special case: any source can say how much digging its way leaves. Four because a
   stair down cuts two blocks and steps one forward per block of drop at a pick's pace. So a hub's lift 20 blocks off
   beats a 120-block dig under the hall, and the seam still wins over a lift more than about 480 blocks off. Route
   slips keep the dig (`RouteSlip` tag `dig`).
2. **The lift's card shows only at hub lifts, not at every elevator pulley.** Its text names the hub lift's own parts
   (the gate, the landing's button backed by a cell), which a player's own elevator need not have; Create's Ponder
   covers elevators in general. Scoping needed a small general mechanism in Core: hint places (`hints/HintPlaces`). A
   mod registers a source that names the place a block stands in; a hint matching `place:<name>` fires on `look` or
   `place` only there, and its card stands by the place's anchor. Like `formed:<definition>` for formed machines, and
   H recalls place cards too. Exile Command names a hub lift's top at the hall (the 9 by 9 footprint from the hall's
   floor to the spring's cap) `exile_command:hub_lift`, anchored at the pulley, and only while the pulley stands (no
   card for the ladder shaft without Create).
3. **Seen from anywhere on the lift's top.** A player meets the car and gate first; the pulley hangs 3 up over the
   car. Looking at any part shows the card, but it always stands by the pulley, so it reads "use this".
4. **Plain text, three steps, once.** "Lift to the seam. 1. Use the pulley once with an empty hand to hang the car.
   2. Step on through the gate; the controls on board pick the floor. 3. A landing's button calls the car." The ride
   time stays out (it is the Ledger line's job to give the drop).

## HBM slice 4: PUREX, waste, pile, RTG (2026-12-08, agent defaults, docs/plans/hbm-port.md, #2526)

Keep rows 5-7 and 11 of the port plan, in `mods/hbm-ntm/.../cycle/` (LGPL), unbuilt. Ian can overrule any of these.

1. **PUREX is one block on the FE grid, worked by hand.** Use a spent rod and nitric acid (ChemLib's, the retort's
   aqua fortis) on it; it draws 100 FE/t for 20 s (the alternator's grid, ladder Power 3); an empty hand or a hopper
   takes the products. Not a formed multiblock: it has no footprint to upgrade, and one block per verb is leaner.
2. **"Spent" is 75% burnt.** Upstream took only fully depleted rods; an RBMK rod takes most of a day to burn out, so
   a rod with a quarter or less left is reprocessed. Fresh rods are refused (no shortcut from enrichment to plutonium).
3. **Yields.** Spent MEU: 4 uranium (ChemLib's ingot, about natural grade, which the pile burns), 1 plutonium, 1
   neptunium, 2 waste. ThMEU: 2 thorium, 2 uranium, 2 waste. MOX: 1 depleted uranium, 3 waste (its plutonium is
   burnt, so no plutonium loop). Sources are refused.
4. **Plutonium is the merged `#c:dusts/plutonium`** (Oritech's dust, the member Almost Unified keeps; ChemLib's dust
   without Oritech). The MOX rod now takes the tag instead of ChemLib's hidden element item. ChemLib's `plutonium`
   stays hidden.
5. **Waste drums want a pond.** Upstream cooled drums by the water blocks around them; kept: one open water face per
   4 units of decay heat, a fresh waste bringing 1, halving every 20 in-game days (so a full drum needs 4 faces for
   about a month, then stands dry). Short of water it steams and hisses; dry 5 minutes, or broken, it spills 3
   contamination (SPILL) a waste into its chunk. Waste never comes back out: no vitrification or reprocessing of
   waste (lean). Drums and RTGs radiate at a third of a reactor port (`exposure/fuel_cycle.json`); waste, irradiated
   uranium, Pu-238 and pellets dose their carrier at the weapons-grade rate.
6. **The pile is channels, not a formed machine.** A drilled graphite channel (`hbm:pile_channel`) per slug, in a
   lattice of the pack's graphite blocks; no controller and no GUI (plan: "stacked block by block"). Rays run along
   the six axes, 5 blocks, must cross a graphite block, stop at the first fuel or an inserted control rod. A source
   sends 10 a second each way; fuel sends on a quarter of what it took in each way, so a slug that sees four others is
   critical and more runs away to a melt at 1,200 °C (debris, fire on top, 30 SPILL: Windscale). Deterministic, not
   upstream's random rays, so a built pile behaves the same every time.
7. **Control rods are in unless powered.** A redstone signal lifts a channel's rod; lose the power and it drops in
   (CP-1's ZIP rod). No sneak or toggle mode.
8. **Breeding: 3,000 flux turns a natural-uranium slug into irradiated uranium** (five minutes beside one source).
   Its plutonium is parted at the Chemist's lab (bismuth phosphate, the Hanford process before PUREX): 4 irradiated
   uranium, 2 nitric acid and a bismuth ingot give 1 plutonium, 3 uranium and a waste, Chemistry, no power. So the
   pile is the no-power plutonium road and PUREX the grid's: two roads (rule 13). NTM's breeding reactor merges into
   the pile; RBMK breeder rods stay #2775.
9. **The pile's source is the RBMK's Ra-226Be rod** (no new source item). The pile's lithium and detector rods are
   not ported: the outgasser makes tritium.
10. **Pu-238 comes from neptunium in the outgasser** (the real route: Np-237 from PUREX, irradiated). Three and a lead
    ingot make a pellet. Other RTG pellets (Po-210, Sr-90, Am-241, the invented ones) are cut.
11. **An RTG pellet gives 10 FE/t, halving every 2 in-game years** (a year is 168 days), reckoned from the game time
    it first met a world, whether or not it is in an RTG; it gives nothing after about six and a half years. An RTG
    holds 6 (60 FE/t fresh: a far post's lamps and radio, not a base) and pushes FE into every wire or machine against
    it. Game time, like land contamination's default clock; unattended catch-up is #2364's.
12. **Material roles.** Thorium: breeding fuel; beryllium: neutron reflector; zirconium: cladding. None has a road
    yet (thorium's ore was cut, beryllium isolates at Act 9, zirconium from zircon is unwritten): #2782, with the
    thorium road Ian's call.

## Cavern kit (2026-12-08, agent defaults, docs/cavern-towns.md, #2759)

1. **The lead is drawn at generation, and the founding follows it.** The kit has to be cut before anyone arrives, so
   `DeepPeoples.lead` draws the lead from the site's weights with the structure's seed (never kobolds), and the
   founding's mix is drawn round that lead (`Folk.weighted(seed, weights, lead)`). The rest of the mix is unchanged.
2. **People vary the dressing, the layer keeps its rock.** Rooms are cut in the layer's own rock (deepslate above,
   depthrock below); each people's kit only dresses them: door frames, floors, shelves and decks, lamps, rails, beds.
   Depthrock has no Chipped group, so varying the cut rock itself would have needed a new block family.
3. **A Chipped pick names its group; the group's base stands in.** Each kit block is a named variant (not "the n-th of
   the tag"), with the Chipped group beside it, so a GameTest checks it is in the group and the pack works without
   Chipped (the base block, `chipped:deepslate` is `minecraft:deepslate`). No variant picked is hidden or cut.
4. **Farms are keyed by dimension, not by people alone.** Overworld holdouts grow overworld cave crops (Farmer's
   Delight mushroom colonies on rich soil, glow berries); Undergarden crops (Act 4) never appear in an overworld town.
5. **Bridges only over a real chasm.** The site's crossing does not record where its chasm lay, and a chasm inside the
   chamber is floored over by the chamber itself, so a bridge is planned outward from each wall's middle and laid only
   where generation's rock shows a fall of 8 or more, 3 to 20 across, within 28 blocks. No chasm, no bridge.
6. **Counts by size, shapes shared.** Steading 1 room bay and 1 farm, hamlet 4 and 2, hub 8 and 4; a room bay is a
   room, and where the cave is 8 high a railed ledge with a second room over it. A part that finds no room is dropped,
   never forced into the buildings, the mouth, the lift or an edge lamp.
7. **Lanterns are Chipped variants placed by worldgen.** Chipped lanterns are gated to Act 1 at the bench; a town's
   few hung lanterns are found, finite loot, as the mouth's vanilla lantern already is.
8. **The kit's rooms are not town buildings yet.** Settlers, bunks and growth ignore them for now (#2784).

## Sky critters (2026-12-08, agent defaults, docs/sky-life.md, #2703)

Ian kept catchable sky critters by card (2026-12-07); these are the defaults taken building them.

1. **Exile Wilderness's own mobs, one class.** Beside its insects and birds: `SkyCritter` with two kinds, ambient
   fliers with no weight. Verb: catch. They drop nothing and feed no recipe; the bestiary page (kind critter) is what
   makes the net, the critter jar and `#supplementaries:jar_catchable` take them.
2. **Skyjelly by local day in every Welkin island biome** (`#exile_wilderness:sky_isles`, Gale Isles included), Act 4
   with the Welkin; it rises on an island's updraft. **Sky moth by local night on minor islands only** (their
   `spawn_overrides`, ambient), Act 1. The moth's override replaces the ground's ambient list (bats) in the island's
   box.
3. **"Drawn to light" is a pull, not a spawn rule.** A moth climbs block light to the brightest lamp near it and
   circles at light 12. Lanterns on a platform by an island draw that island's moths; a platform far from islands
   draws none (no overworld-wide moth spawns at y 150+).
4. **Never off over the void.** Spawn and wander both need ground (an island's top or its hanging rock) within 12
   blocks above or below.
5. **Systema names are invented in real families:** *Nephelomedusa diurna* (Scyphozoa, Semaeostomeae,
   Nephelomedusidae) and *Aerobiston lucipeta* (Lepidoptera, Geometridae).
6. **Placeholder look until the remodel drafts** (#2785): a box renderer with flat-fill skins, no spawn eggs (like the
   wild insects).

## Dyed rack goods (#2747)

(2026-12-08, agent defaults, docs/process-command-centers.md § The textile room, as built)

1. **Leather is the rack product that takes dye.** Leather and one plain dye on the grid (so at a dye vat, which
   crafts by the grid) make leather of that colour: the same `minecraft:leather` carrying the dye as `base_color`, as
   dyed clothes do, named "Red Leather" and the like. Why: one rule for all 16 colours, no new item, and dyed leather
   still counts as leather in every recipe (no hole). Re-dyeing takes the new colour.
2. **The pelt rug and rawhide strips stay undyed.** The rug is a species trophy with its own drawing or the species'
   egg colours; a dye over it would hide what it is. Rawhide strips are a Tinkers binding, where colour does nothing.
3. **Drawn as a tint over the leather sprite** (`vanity/dye/client/DyeClient`). Pale dyes read weakly over brown
   leather; a pale dyed-leather sprite fitted to the style guide would fix that.
4. **The colour stays on the leather for now.** Clothes cut from dyed leather (belt, shoes, gloves) come out in their
   own colour; carrying the leather's colour into them is a follow-up.

## Cavern rooms as buildings (#2784)

(2026-12-08, agent defaults, docs/cavern-towns.md § The kit as built, "Rooms as buildings")

1. **Each bay's floor room is a home, its ledge room a bunk.** The founding settles one townsperson per floor-room bed,
   besides the buildings' capped settlers; the ledge room is left free for the bunkhouse. Why: a bed a townsperson
   sleeps in keeps its room from being let, so settling every kit bed would leave no bunk below; a home below and a
   delver's bunk on the ledge is the delve verb in one bay. Low chambers (no ledge) have homes only; their bunks are
   the buildings' free beds.
2. **Cut rooms hang a door** (kit `door`, a vanilla door matching each people's planks; spruce by default). Why: a
   doorway open to the cave makes the room scan leak into the cavern, so the room is no room and can't be let.
3. **In a cavern town you rent the room you stand in.** Ask anyone of the town from inside a free room with a bed
   and that room is offered (Commons `Lettings`, cavern towns only). Why: the rooms stand apart off the cave, so
   nobody of the town is inside the free one to ask, and walking into the room you want is the fewest steps.
4. **A bed the world was made with is not "slept in" for that** (exile-rules `BedRights.slept`); the nights a
   townsperson sleeps in one are kept on the block over it (`OthersBeds.sleptIn`). Why: the world-made mark
   (`ALWAYS`) read as slept for ever, so no generated bed, an inn's included (#1793), could be let at all. The mark
   still keeps the building from ever being a player's home.
5. **Growth cuts rooms only while the town is short of bedrooms, one at a time,** reopening a derelict room (bed
   gone, or door's foot blocked) before digging a new bay, up to twice its size's room bays, at the next free face of
   its walls (a hub's hall every 8 blocks along each face). Paid as builders pay any stage: the rock dug into the
   stores, the dressing taken from them; it does not go through the layout's purse or the Asks hook. A face with water
   or lava in its box is passed over (a room is dug only into dry rock). Generation still lays every room whole.

## Gale-riders (#2702)

(2026-12-08, agent defaults, docs/sky-life.md "Sky mobs", docs/invasions-and-defense.md Storm Night)

1. **Verb: dive, answered by cover.** The rider circles 12 blocks over its target, stalls for a 20-tick tell (wings
   thrown up, a shriek, cloud off its wings), fixes the spot the target stands on at the tell's end, and stoops at it
   in a straight line. Why: a told, committed line is the fair dive (epic-fair rules); a step aside in the stoop's
   half-second dodges it. A missed stoop leaves it floundering on the ground 2 seconds, the archers' window.
2. **Roofs and canopies answer it by sight.** It targets only people who can see the sky (`Level.canSeeSky` at the
   eye), won't stoop at someone who took cover during the tell or whose line a block cuts, and lets go of a target
   that stays under cover for 10 seconds. "Above the treeline" falls out of this: leaves cut the sky. The storm lens
   answer is the turret's existing fliers-first priority (`TurretBlockEntity.flier`: it paths through the air); no new
   fitting.
3. **Drop: plain feathers and coins, no new material.** Why: the Act 5 plan says "the riders' drops; no new material",
   and a gale feather would be a feather with numbers (rule 11, material-roles.md). Feathers' job is fletching
   (`#c:feathers`), so Storm Night pays for the arrows that answer it. Paraglider feathers were weighed and declined:
   the glider is Act 0 wool and leather, and the sky's lift verb is already the soaring draught's (#2704).
4. **Parts: body and wings.** Broken wings keep it 4 blocks up instead of 12 and halve its stoop and throw (it can no
   longer climb high or stoop hard), the stump the fight answers. Lightning passes through it.
5. **Spawn rule 1 is code, not a biome modifier.** Every 10 seconds a player under a thunderstorm (`Sky.thunderingAt`)
   near floating ground may draw 1-2 riders 28 blocks off and 16 up, at most 3 near them. Near floating ground: the
   Welkin anywhere (WelkinSky is its Sky source), or the overworld from the sky crops' height
   (`SkyGround.skyward`, y 150) or under a minor island (`exile_wilderness:minor_sky_island` looked for over the
   player's column and 32 blocks round it). The issue's `AloftGround.floats` does not exist; `SkyGround.skyward` is
   the aloft test the pack has. These riders are wild: they climb away when the storm passes. The general
   `weather` key on spawn entries (terraria/enemies.md thin spot 8) stays Core's own work.
6. **`when: thunder` brings its storm.** An invasion heralded for a thunder night summons a thunderstorm over the town
   as it begins (`Sky.summonThunder`). Why: under local weather a storm over one given town on one given night is too
   rare to wait for, and Storm Night is "the Orrery's weather". Three waves of 3, 5 and 7 riders, every one a flier;
   no leader (lean; a named rider leader is a follow-up if wanted).
7. **Art is a placeholder.** A hand-made box model (body, head, beak, two-piece wings, tail, talons, wing stumps)
   and flat-shaded skin; vanilla cloud particles for the tell. The boss pipeline pass (ChatGPT draft, rig, materials,
   choreography, its own particles) is a follow-up.

## Dyed leather into clothes (#2787)

(2026-12-08, agent defaults; follows #2747's call 4)

1. **One general recipe type, not per-recipe code.** `exile_core:shaped_colour` (`crafting/ColourShapedRecipe`) is
   `exile_core:shaped`'s JSON whose result takes the `base_color` of what it is made from. Belt, shoes and gloves use
   it (`tools/skins/clothes.py` writes it for any piece keyed on leather); any recipe whose result reads `base_color`
   can. Why: the clothes already keep their colour as `base_color` (`ClothesItem`, as the dye recipe sets it), so
   copying the component needs no new data and no new drawing.
2. **The first dyed piece in grid order gives the colour** (left to right, top to bottom), as the clothes' dye recipe
   reads its dyes. Mixed leather is allowed; plain leather beside red still makes a red piece. Why: refusing the craft
   would hide the recipe, and a rule by count or blend is more than the verb needs.
3. **The belt carries the colour but does not show it yet.** Its table row has no cloth layer (`cloth: false`, trim
   only), so `base_color` sits on the stack (tooltip, re-crafts) while the leather strap draws in its own trim colour.
   Showing it needs the belt's strap redrawn as a cloth layer (tools/skins/clothes.py art), a follow-up.

## Dug rooms are the town's (#2789)

1. **A dug room's beds are marked the town's when the cut finishes**, with the same mark a generated bed has
   (`BedRights.ALWAYS`, Core `OthersBeds.townMade`), not when the dig starts. Why: the beds are laid last, and one
   mark means letting, homes and townsfolk's nights read a dug room exactly as a generated one; a night already kept
   on the bed's block moves above it, where generated beds keep theirs.
2. **The cavern fallback lets only the town's room.** Standing in a bedded room that is not the town's (`Leases.townsOwn`:
   no bed the world or the town laid, not a lived-in building), the bunkhouse offers nothing rather than a bunk
   elsewhere. Why: `Leases.someoneElses` is also true of another player's building, which must never be let; the
   player asked from inside a room, so a bunk somewhere else would be a surprise. A room a tenant or a sleeping
   townsperson holds stays unlettable through `Leases.free`, as before.

## Greenhouse offer lines in packets (#2751)

(2026-12-08, agent defaults; follows #2678's call 1)

1. **A hub reads holders through Core, not Genomics.** `HubStores.contents` opens every holder in the bins into its
   lines, and `HubStores.takeOrUnpack` takes from a holder's line when no loose stack answers (built on the new
   `HolderItem.take` and `HolderLines.Mutable.take(index, max)`). Why: any hub (cellar, kiln yard, a bee house with a
   bee box) can read and draw from a holder the same way; the greenhouse only swaps its two calls.
2. **Loose seed first, then a packet.** The courier takes a loose seed of the line when there is one and opens a
   packet only when there is not. Why: it leaves a breeder's packets as full as it can, and keeps the kiln yard's and
   cellar's `HubStores.take` unchanged.
3. **The packet stays in its slot; what comes back goes in loose.** The packet is lifted, one seed taken and the
   packet set back in the same slot (an emptied packet is used up, as by hand). A parent the hub could not plant and
   the stored harvest go into the chests loose (`HubStores.store`), not back into a packet. Why: putting things into
   a holder in a chest is a second verb (folding), and the player's own pickup folds them when they take them.

## Settlement workshop fittings (#2750)

(2026-12-08, agent defaults; follows #2451 and #2749)

1. **A generated workshop gets exactly the fittings a raised one would.** `SettlementPiece.postProcess` sets the
   `Fittings.plan` steps for the building's first stage (`Plan.raised`: the station where the building has none, then the
   in and out Work Crates) straight after its template, turned as the template is. Why: one plan, so a hamlet's smithy and
   a grown town's smithy are the same building; nothing is paid, as nothing in a generated settlement is.
2. **The lids are chalked when the town is founded, not at generation.** A crate's sample is an item display on its lid
   (Core `Worktop`), which needs the loaded world, so `SettlementFounding` makes the same `Fittings.chalk` call a finished
   stage makes, for every building it records. Why: no block-entity or entity writing in a world-generation region, and no
   second chalking path. A crate whose chunk is not loaded at founding is passed over, as a raised stage's is; it is
   chalked by hand like any crate.

## Contaminated crops and grazing (#2767)

Agent defaults, 2026-12-08 (docs/plans/hbm-port.md § 2.2; numbers are drafts in exile-rules `world/Contamination`, rule 10).

1. **A loot modifier, not a drops event.** `exile_core:hot_harvest` (`contamination/HotHarvest`) stamps the load where the
   crop's loot table rolls, as `grown_where` does for air toxins, so breaking a crop, right-click harvest, Exile Core's
   green-thumb harvest and Create's harvester all agree. Why: `BlockDropsEvent` misses the harvesters that call
   `Block.getDrops` themselves. The crop set is `#exile_core:crops/taintable` (the crop list air taint already uses), not
   a second tag.
2. **One load, the scraped soil's.** Food carries `ContaminationRegistry.LOAD` (a double per item, the tooltip's figure),
   not a new exposure row on food. Why: one component, one tooltip; a loaded item is a loaded item whether dug or grown.
3. **Each food item carries a twentieth of the chunk's level, from 1 unit up.** The line is the land's own dose line
   (`min_contamination` 1). A harvest does not lower the chunk: crops are not a decontaminate verb (scrape, wash, wait
   stay the three).
4. **The seed stays clean unless it is food.** Wheat carries it, wheat seeds do not; a potato does. An animal's food
   drops carry it, its hide and wool do not. Why: replanting should not be a hazard, and the dose is in what you eat.
5. **Eating doses 0.1 radiation exposure per unit, cut by nothing.** Lead lining and sealed rooms do not help; it is
   inside you. A field at 200 units gives food that sets radiation sickness in with one bite; at 10 units, about twenty.
6. **Crafting carries the load on** (the ingredients' loads summed, shared over the result): hot wheat makes hot bread,
   and a hay bale of hot wheat set down contaminates where it lands, as scraped soil does. Cooking stations
   (Cooking pot, furnace, smoker) do not carry it yet: a follow-up.
7. **Livestock sicken by slowness and poor breeding, not by their own dose record.** Animals on a chunk at 1 unit or more
   are slowed (amplifier 0, 1 from 10 units, 2 from 100), renewed every 30 s with the wash pass; a pairing there fails
   with chance level/100 (vanilla's failed-breeding cooldown). Meat takes its load at death from where the animal dies,
   not from where it grazed. Why: no per-mob saved state; an animal led off hot land before slaughter gives clean meat (a follow-up could keep a grazing record).

## Returns fold into packets (#2795)

Agent defaults, 2026-12-08 (follow-up of #2751; docs/genomics.md § Seed packets).

1. **Only onto a line the packet already holds.** What the greenhouse breeding hub sets back in its chests (a parent it
   could not plant, a cross's harvest) goes onto the matching line (same item, same components) of a holder in the bins,
   the bin it came from first; with no such line it goes in loose. It never opens a new line in a packet, even one of the
   same crop with room. Why: a seed goes back where it came from; a new line in someone's packet would be the hub
   sorting the player's storage for them, and a child line from a harvest is not the packet's yet.
2. **A sibling, not a change to `HubStores.store`.** `HubStores.storeFolding` (Exile Core) on `HolderItem.foldBack`
   (the holder's own fill, guarded to matching lines); the greenhouse uses it for every return. The kiln yard, cellar
   and apothecary keep plain `store`: none of their products is a line a holder in their stores keeps (bricks, crocks),
   and the apothecary's brews in a bandolier on a shelf is a separate call (folding them back would be right if a
   bandolier is shelved; not done until asked).
3. **The STORE step's room check stays loose.** The hub still waits with "chests full" when no bin has loose room for
   the harvest, even if a packet could take it: harvest seeds are mostly new child lines, which never fold.

## Cook's prep-table spot (#2754)

Agent defaults, 2026-12-08 (follow-up of #2749; `role/growth/Fittings`, `tools/millenaire/trades.json` `work_spots`).

1. **The Seljuk kitchen's work spot moves to open floor, (10, 1, 13) in plan coordinates.** His marker (13, 1, 12) sits in
   the one-block aisle between the hearth's campfires and the mud-brick counter, with room for no station and two
   crates. At the new spot the cook stands in the kitchen's south room, west of the stall; `Fittings.place` sets the
   prep table north of them at (10, 1, 12), the in crate at (10, 1, 11) and the out crate at (9, 1, 12), in the wide
   arch to the west room. Kept clear: the stall (11, 1, 11), the stage-2 leisure spot (9, 1, 11), the doorway at z 8 and
   the hearth aisle. Spots by the hearth itself were tried and refused: any fit there seals the aisle off.
2. **The re-mark lives in the converter's table, not only in the blueprint.** `trades.json` `work_spots`
   (`style/building/variant_stage`) is applied by `plans.work_spot` on every conversion, so a rerun of `convert.py` keeps
   it; `test_convert.py` checks the table against the converted plans. The kitchen's blueprint JSON is edited to match
   (the conversion needs his jar, which is never committed).
3. **The Inuit food prep house stays without a work spot.** Its 5 by 4 room holds two fire pits, four straw beds and a
   bed point; a prep table and two crates would stand on the bed point or block a fire pit. Its cook keeps the daily
   figure; the Seljuk kitchen is the fitted cook's workshop.

## Hydroactive alkali metals (#2768)

Agent defaults, 2026-12-08 (follow-up of #2524; docs/plans/hbm-port.md keep row 14; rules `chemistry/Hydroactive`,
Core `chemistry/HydroactiveMetals`, data `exile/hydroactive/alkali.json`).

1. **Vigour, the place down the alkali column, is the one number.** Lithium 1, sodium 2, potassium 3 (rubidium 4 and
   caesium 5 would join by a row). In water a dropped stack goes off with chance 0.5·vigour a second (sodium down:
   at once), in rain 0.05·vigour² (sodium about 5 s, lithium about 20 s). Lithium only burns; from sodium down the
   stack bursts with power 0.5·(vigour − 1)·√count, to TNT's 4 (one sodium ingot 0.5, sixteen 2). Why: real chemistry
   ranks them the same way, and one number keeps the data a row per metal.
2. **The whole dropped stack goes at once; bursts break no blocks.** It burns in its element's flame-test colour (the
   Chart's, so sodium yellow, potassium lilac; lithium plain), lights living things within 1 + 0.5·vigour blocks and,
   on dry ground, its own block. Why: sodium in a pond is a flash and a bang, not a crater; fire is the lasting harm.
3. **A pocket is wet only in water, never in rain.** Each second in water every hydroactive stack burns its carrier
   (0.5·vigour·√count, fire damage, at most 6 a second from all of them) and a quarter of it (at least one) is spent.
   Why: the issue's "swimming with them"; rain on a coat is not immersion, and a stack that burns away ends the harm.
4. **Tags and a data row, not item ids in Java.** `#exile_core:hydroactive/lithium|sodium|potassium` list ChemLib's
   metal in every form (element, ingot, nugget, dust, plate, block; `required: false`); salts, hydroxides and
   carbonates stay out, being already reacted. Any other hydroactive item joins by tag or by its own row.
5. **No act gate; the per-element act is the material's.** The rule holds from Act 0 whenever a metal exists.
   Per `exile/progression/materials.json`: potassium Act 1, sodium Act 3, lithium Act 3 (its dust and ingot kept from
   Act 5, the only forms a player can make today: Create's superheated brine mix and CelesTech spodumene). Metallic
   sodium and potassium are hidden with no recipe yet, so in play today the hazard is lithium's; problems.json row
   `hydroactive-metals` sits at Act 0 to say the rule is ungated.
6. **Not done here:** storing the metal under oil (a jar of kerosene that keeps it safe even in water), and a GameTest
   of the rain case (rain is a weather call in a shared GameTest level; the rule's rain chance is unit-tested).

## Single-kind perk slots (#265)

1. **Curios slot types, not an Exile Core attachment.** The ammo slots already are Curios slot types grown by a
   transient slot modifier from perks (`CuriosAmmo`), and the inventory's accessory column already shows every visible
   slot type with its own icon, so the ore bag and the hod reuse both: size 0 in data, opened by a modifier
   (`compat/curios/CuriosKindSlots`), shown beside the other worn slots, and filled only from `#curios:<slot>`.
2. **Counts from the existing perk grants.** A node opens slots with `"grants": {"kind_slot.<slot>": n}` in its skill
   table, the same mechanism as Tailoring's `inventory.rows` and Joinery's `hand_grid.ring`; at most a row (9) of one
   kind (exile-rules `SingleKind`).
3. **Which perks (Skills and perks tab's call, taken by sensible default).** Exploration's **Core Samples** (Surveyor,
   level 40) opens one ore bag slot: the surveyor who reads the veins carries samples. Construction's **Rubble Fill**
   (Mason, level 5) and **Dry Stone** (Mason, level 15) open one hod slot each: the mason carries stone. No new nodes,
   so the branches' seven-step ladder and perk budget are unchanged; each node's text and how-line name the slot.
4. **What each takes.** Ore bag: `#c:ores` and `#c:raw_materials`. Hod: planks, logs, stone and cobblestone, stone
   bricks, bricks and mud bricks, terracotta, glass, wool, sand, gravel, dirt, clay, concrete, sandstone, slabs, stairs
   and walls. Neither holds `#exile_core:storable_blocks` exceptions on purpose; carrying blocks is carried inventory,
   so the stockpile rule is untouched.
5. **On Ian's only-these slot list.** The two kinds join `Accessories.PLAYER_SLOTS` and `APART` (through
   `SingleKind.SLOTS`), so players keep them and the accessory pool never takes ore or blocks as accessories.
6. **Pickups top up, as ammo does.** Picked-up items go into a kind slot already holding the same item before the bag;
   an empty slot never fills itself (`Ammo.room`).
7. **Icons are placeholders:** vanilla's quartz (ore bag) and ingot (hod, a brick) empty-slot silhouettes until drawn
   ones follow docs/sprite-style.md.

## Cook's order and the Inuit prep house (#2800)

Agent defaults, 2026-12-08 (follow-up of #2749 and #2754; `role/growth/Fittings`, Exile Core `crafting/StumpWork`).

1. **Bread stays the cook's order; the oven was not the blocker.** `exile/kitchen_recipes/vanilla.json` (bread
   `"needs": ["oven"]`) is the Cook's Table workshop's list, not the prep table's. The prep table makes grid recipes
   (`exile/stations/prep_table.json` claims every `cooked`-tier dish, and bread is `cooked`), so vanilla's three-wheat
   bread is its own, as R11 keeps that route. What refused it is the grid: a fresh prep table owns the starting 2x2,
   and bread's row of three does not fit, so `StumpWork.next` answered `Blocked` and the cook never worked. Wheat to
   bread is the cook's one plain verb from one crate sample; no 2x2 single-ingredient dish exists to swap in.
2. **A town's fitted station comes ready for its order.** When `Fittings.chalk` chalks the order on the out crate (a
   raised stage, or a generated town's founding), `CoreWork.readyFor` asks a grid station to inlay, free, the fewest
   cells the order's recipe needs (`CraftingStumpBlockEntity.inlayFor`, `StumpWork.inlaidFor`): the shaped recipe's
   rectangle at the grid's corner, or cells nearest the corner for a shapeless one, never past the station's cap,
   preferring a recipe made from the in crate's sample alone. For bread that is one ring-3 cell. General: any later
   fitting with a grid station and an order gets the same. Why not order something else or add an oven: either
   changes the cook's verb to fit a gap the town itself would have filled (the builders paid for the kitchen).
3. **The inlaid cell travels with the block.** A player who breaks a town's prep table takes the one ring-3 cell
   (three garnet coins' worth) with it, as any inlaid stump does. Accepted as small; protecting town stations is
   separate.
4. **The Inuit food prep house gets a work spot at (4, 1, 5) in plan coordinates** (`trades.json` `work_spots`
   `inuits/foodprephouse/a_0`; his first stage marked none). The cook stands in the south of the 4 by 4 floor with the
   stage-1 fire pit (4, 1, 6) at their back; `Fittings.place` sets the prep table north of them at (4, 1, 4), the in
   crate at (4, 1, 3) and the out crate at (3, 1, 4). Kept clear: the bed point (3, 1, 2), the stores' side (2, 1, 3)
   and (2, 1, 4) in front of the two chests, both crafting stumps' fronts, and the door's way in at (6, 1, 3) and
   (6, 1, 4). This overrides #2754's call 3 (the house without a spot): the earlier spots tried sat on the bed point.
5. **The WorkshopGameTest kitchen cases take whichever kitchen is smallest**, now likely the Inuit house rather than the
   Seljuk kitchen; both assert the station takes its order (`CoreWork.takesOrder`: not a refusal), and the raised case
   still waits for real work (`workedToday`).

## Houses on road lots (#2748)

Districts D8, docs/plans/districts.md § 6: a quarter's houses line the roads the player draws. Built, not compiled
(2026-12-08): Exile Command `role/growth/Sites.roadside`, tried first by `Sites.find`; `ResidentialGameTest` draws a
road through the quarter and asserts the house stands beside it, facing it.

1. **Roadside first, spiral as the fallback.** When the town has any drawn road (`DistrictKind.crosses()`), every road
   cell with open ground on a side is a frontage; frontages are tried nearest the quarter's middle (else the hall), up
   to the spiral's `TRIES`. With no road, or no roadside lot that fits, today's spiral runs unchanged. All blueprints go
   through it, so workshops in a workshop quarter line its roads too (one placement rule, not one per kind).
2. **One cell of doorstep.** The footprint stands `Sites.GAP` = 1 cell back from the road's edge, centred on the
   frontage cell: inside `MARGIN` (2), so the widened lot touches the road as the issue asks, and the door does not open
   straight onto the paving the masons lay.
3. **Front to the road, no second choice.** The roadside lot takes the one turn that sets the plan's front (its
   Millénaire orientation, as `facing` reads it) toward the road; the other turns are not tried there, because a house
   turned away from its street is what the rule exists to stop. `Sites.faces` names the side a turned plan faces.
4. **Same tests as any lot.** Clearance from other buildings and the hall (`MARGIN`, `HALL_CLEAR`), the quarter-only
   ground (a road cell is never built on: `ground` refuses a cell another kind holds), and the level limit all apply.

## Derelict cavern rooms (#2790)

Agent defaults, 2026-12-08 (follow-up of #2784; `role/growth/CavernRooms.ruins`, `CavernKitPiece`; not compiled).

1. **Share: one room bay in four, at least one where a kit has three or more, never the first room bay.** A hamlet's
   three rooms give one ruin, a hub's six to eight give one or two. The first room bay stays whole so every cavern town
   founds with a home; kits with fewer than three rooms lay none. Drawn from the start's seed (salted, so it does not
   follow the lead people's draw). Farms and bridges are never ruined: the issue is about rooms to reopen.
2. **Derelict means bedless with rubble in the doorway, nothing more.** Every bed of the bay (floor room and ledge
   bunk) is left out and every door cell is filled with the chamber's paving (cobble by default) as rubble. These are
   exactly the two marks `CavernRooms.derelict` already reads, so growth needs no new rule to find them; no fallen
   ceiling or cracked trim (lean, and the builders' steps relay the whole room anyway).
3. **The ruin is recorded on the cut** (`Cut.derelict`, saved as `derelict`), so the founding counts it as no one's
   home; growth still finds rooms to reopen by the world, and marks the cut whole once the builders finish it.

## RBMK breeder columns (#2775)

Agent defaults, 2026-12-08 (follow-up of #2525 and #2526; `mods/hbm-ntm` `rbmk/sim/RodSpec`, `Rod`, `RbmkSim`).

1. **Breeders are rods, not a new column.** A breeder rod goes in the fuel column every core already has (one more
   item, no new block; the crane and autoloader of #2774 will move it like any rod). It burns nothing and gives off nothing: it is a
   neutron sink the core has to feed, so breeding costs power and reactivity, which is the trade.
2. **Two breeders, each with its own product.** U-238 (depleted uranium, 4 steel and 2 depleted uranium) breeds
   plutonium and comes out as a fresh MOX rod, skipping the plutonium dust. Th-232 (4 steel, 2 `#c:ingots/thorium`)
   breeds uranium-233 on slow neutrons only (it wants moderators) and comes out as an HEU-233 rod. The ThMEU rod
   would have been a pointless product (it is cheaper to craft than the breeder), so thorium's bred fuel is upstream's
   `rbmk_fuel_heu233`, kept bred-only: thorium's verb is "breed the runaway fuel", and HEU-233's linear burn never
   levels off, so it needs control rods where MEU self-limits.
3. **Dose 5e7, half a fuel rod's life; yield multiplies it.** A rod's out-flux is about 0.8 of its in-flux, so a
   fuel rod's life breeds a bit under two breeders on a full surround, fewer on a real lattice. Above one on paper,
   because the breeder rod itself costs steel and a fuel rod's worth of reactivity; balance is open (rule "don't
   block on balance"). The yield upgrade counts each neutron for more (Boost.yield, the same multiplier the
   outgasser uses), so it breeds faster, not more per rod.
4. **The change happens when the rod comes out.** A fully bred breeder stays a breeder in the column (still a sink,
   no surprise criticality in a running core) and turns into its fuel when taken out or dropped (`Rod.takenOut`),
   keeping its heat so a hot one still refuses a hand. A partly bred rod comes out as a breeder with its share
   bred, and goes back in to finish.
5. **PUREX:** breeders are not reprocessed (they come out as fuel); a spent HEU-233 rod gives 2 uranium and 2 waste.
   HEU-233 stats are after upstream (reactivity 27.5, heat 1.25, melts 2,865 °C), not checked line by line.

## Fittings for the waiting trades (#2755)

Agent defaults, 2026-12-08 (follow-up of #2749; `role/growth/Fittings`, `role/work/TradeStations`, `work_goals/*.json`).
A fitting only helps when the station it raises is a Core `Workable` that trains the skill its goal's `place` names
(`TradeStations.scan` matches `CoreWork.stationSkill`); a station that trains nothing, or another skill, stands idle while
the trade keeps its daily figure. The Workables today train smithing (vise, drawing bench, blast furnace), cooking (prep
table, cook's table), construction and engineering (grid benches), arcana, chemistry (Chemist's bench, which needs a
lab room), logging, mining and archery; kilns and the stone saw train nothing. So none of the five gets a fitting yet,
and no `work_goals` file is added. Room was checked against `Fittings.place`'s rule (a station beside the work spot and
two crates beside it) on each trade's converted blueprints, so the follow-ups know where a station would go:

1. **Tailor (tailoring): no fitting, waits for #2135's hand loom.** The textile room's hub is Chipped's loom table,
   which the textile hub's courier works (#2676, #2740, #2747); it is no `Workable`, and a fitting needs one block a
   tradesperson strokes from crates. The hand loom (#2135, tier 1) is that block: when it lands as a `Workable` training
   tailoring, the fitting is the loom, wool in, cloth or a banner ordered. Room: 3 of 6 (Byzantine dressmaker, Norman
   and Seljuk weavers); the Byzantine silk farm and Indian weaver house are boxed in, the Inuit tannery has no work spot.
2. **Dyer (dyeing): no fitting, shares the tailor's room.** Dyeing has no verb yet (#1821); dye at a vat pays
   Tailoring, and the textile hub's dye road (#2740, #2747) is the real work, a room's process, not a one-block station.
   The dyer's POI is the tailor's, so when #2135 lands the dyer's goal should name the loom or the dye-vat tier with
   place `tailoring`, not a station of its own. Room: 1 of 1 (Indian painter house).
3. **Cleric (alchemy): no fitting, waits for #2134.** The Alchemy bench's apothecary is a room (cauldrons, racks,
   shelves) and the bench is no `Workable`; the Arcana bench is magic's grid, not a cleric's flasks, so it is not used as
   a stand-in. Room: 1 of 18 (the Norman abbey); 16 cleric buildings mark no work spot and the Byzantine presbytery is
   boxed in, so the apothecary follow-up also needs work spots marked in `tools/millenaire/trades.json` `work_spots`.
4. **Glassblower (pottery): no fitting, no station planned.** Kilns fire and train nothing, a pit or built kiln is a
   multiblock that cannot stand as one fitting, and no ladder in docs/crafting-stations.md makes glass. Its POI is
   Chipped's glassblower table, a menu bench kept by rule 4. It keeps the figure until a glass station exists (an
   issue to open). Room: 1 of 1 (Norman glassblower).
5. **Brewer (fermentation): no fitting, no station planned.** The real work is the cellar's Brewin' kegs and Vinery
   barrels, which the larder's courier already carries out (#2731); a keg is no `Workable` and fermentation has no verb
   yet (#1821). A keg `Workable` training fermentation (loads from the in crate, waits, takes the brew to the out crate)
   would make the fitting the keg itself, grain in. Room: 2 of 2 (Japanese sake brewery, Norman large orchard).

## Room bays in the town's wants (#2791)

2026-12-08, agent call, not compiled. A cavern town's cut rooms (#2784) now pay from the stores as a layout stage does.

1. **The room is planned at once and waits to be begun.** Growth still picks the room the moment beds are short (a
   derelict one first, else a new bay), so it is a known, persisted plan; its work stays un-`grounded` (the existing
   `Work` flag, no new save field) and the builders hand over nothing, rock included, until the stores can dress it.
   Rejected: choosing only when affordable (like `VillageGrowth`'s purse), because then nothing names what the room
   needs and it never reaches `TownGrowth.wanted`; the plan is what the Asks hook reads.
2. **Owed is what does not already stand.** A cut's cost is its steps' items from the cursor on, skipping any block
   already standing there and the rock it cuts (air costs nothing), plus spots handed to menders. A reopened room owes
   only the bed or door it lost, not the whole room's planks again. Layout stages keep paying their full cost.
3. **The dressing is a claim.** `TownGrowth.claims` = the layout works' claims + the room's owing, so `wanted` shows it
   and a layout stage's fall-back purse treats it as reserved. The room's own check counts the stores after the layout
   works' claims only (`TownGrowth.workClaims`), so it never waits on itself.
4. **A plan is not dropped.** If beds stop being short before the room is begun, it stays planned and wanted, as a
   Millénaire pending project stays pending. A room begun before this rule (cursor past 0 or spots handed over) goes on.

## RBMK tall columns and rectangles (#2776)

2026-12-08, agent call, not compiled. The RBMK (#2525) forms square grids, 3x3 to 19x19, one template a size, with
one-block columns under a lid layer. Upstream's columns are several blocks deep and its grids any shape. Both are
declined; the templates and `tools/multiblocks/rbmk.py` stay as they are.

1. **Columns stay one block deep.** The sim is per column: a column's heat, rod, flux and boiler level are the same
   whether it is one block tall or four, so depth only adds blocks to place and break (a number, not a verb; rule
   "verbs, not numbers"). Upstream's depth was a frame for the rod animation, and the lid layer already reads as the
   reactor's top: you refuel through the lid, and a boiler's lid cell carries the Create tank. Rejected: a fixed depth
   of 3 or 4 (a third or quarter more parts for nothing that plays), and a choice of depths (a template per depth).
2. **Grids stay square; a rectangular core is a square padded with blank columns.** What a core's shape does to play
   is where its rods, moderators and control rods stand, and that is already free inside the square: a blank column
   carries heat and nothing else, and a stream that crosses it reaches no rod, so a 3x1 strip padded to 3x3 burns
   exactly the flux of the bare strip (`RbmkGameTest.blankPaddedStripBurnsLikeTheBareStrip`). Padding costs blanks,
   and the blanks run the core a little cooler (more columns to spread heat into), which is harmless. Rejected: an n x
   m template set. With the console on one long side, every ordered pair is its own template, 289 files against 17,
   and FormService tries every candidate on a strike: striking the shield of an unfinished frame goes from about 3
   million matcher checks to about 43 million, and the Plumb Line runs the same search. Also rejected for now: a
   Core-side variable-size matcher (a cuboid pattern that stretches, Mekanism-style). It is the right road if sized
   families ever need it, since it would also fold the bloomery, greenhouse, grain silo, field gantry and evaporation
   tower sets, but it is a FormSearch, FormLayout and formed-machine save change of its own, not an RBMK slice.
3. **The reactor itself is shape-blind.** `RbmkReactor` already opens over any cell set (width by depth from the
   cells' bounds, gaps as nulls) and the chambers limit reads the longer side, so a variable-size matcher, if Core
   gains one, needs no change on the port's side.

## Generated towns face their roads (#2804)

2026-12-08, agent call, not compiled. A grown town's houses take a lot beside a drawn road, front to it (#2748); a
settlement laid out at world generation (`TownPlan`) still ringed its hall, every building turned to face it.

1. **One street from the hall's door.** A hamlet or hub lays a single narrow road (3 wide, `Districts.NARROW`)
   straight out from the hall's front, a doorstep (`Sites.GAP`) clear of it, up to 56 blocks. The hall's turn is still
   drawn by the seed, so the street's heading is too. The other first buildings take lots on its two flanks, nearest
   the hall first, so houses pair off across it outward. Rejected: a crossroads or a grid (more road than a hamlet's
   two or three houses use; a hub that outgrows one street spills into the old spiral, and growth lines whatever
   roads the town draws later), and a street that bends with the ground (the lots already pass over steep or wet
   ground; a straight lane reads as planned and is what the road gang paves).
2. **The same lot rule as growth.** `Sites.edges` (a road cell's open sides, nearest a point first) and
   `Sites.beside` (the footprint a doorstep back, centred on the cell, front turned to it) are shared by growth's
   `Sites.roadside` and `TownPlan`, so a generated house and a grown one stand the same way. The street's cells come
   from `Districts.road`, the drawn road's own rasteriser, so planning and the founded road agree cell for cell.
3. **Cut back, then drawn as the town's road.** The street ends at its last house's door (at least 8 blocks), and
   `SettlementFounding` draws it as a road district on the founded town. Masons pave it like any drawn road (Via
   Romana chart once paved), and growth's next houses line it. Nothing is placed in the world at generation: the
   lane shows once paved. A cavern town keeps the layout but draws no road, because paving follows the heightmap,
   which in a cavern is the surface above.
4. **The spiral stays as the fallback**, facing the hall, now also kept off the street. A steading (one homestead, no
   hall) has no street.

## RBMK forming GameTest (#2778)

Agent defaults (rule 10), 2026-12-08, for `compat/hbm/HbmRbmkGameTest` (body in `HbmRbmkChecks`):

1. **Core's brass speed upgrade, not Oritech's addon.** The test must run wherever hbm runs, and Oritech is not
   always on the GameTest classpath. Brass (`exile_core:brass_speed_upgrade`, Act 1) sits under the RBMK's Act 8
   cap and goes through the same `MachineUpgrades.read` → `HbmReactorUpgrades` path, so it proves the wiring; the
   figure (+15 %) only needs to beat the bare drive.
2. **The Engineering 55 gate is not in this test.** The strike goes straight to `FormService.strike`, as every other
   forming GameTest does; the gate is a `RightClickBlock` listener (`HbmReactorCrew.gateForming`) and stays a play
   check.
3. **`hbm:rbmk_3` only.** Every size comes from one generator (`tools/multiblocks/rbmk.py`), so the smallest frame
   stands for them all; larger frames would only lengthen the run.

## The keg as the brewer's station (#2806)

Agent defaults, 2026-12-08 (follow-up of #2755 item 5; `food/larder/KegWork`, `KegBrews`, `work_goals/brew.json`):

1. **The skill is Fermentation** (`exile/skills/fermentation.json`, a data skill; the economy table already names it as
   the brewer's). The keg is a `Workable` by the block tag `exile_core:station_kegs` (Brewin' and Chewin's keg,
   `required: false`), so nothing matches without the mod. Its skill table's `stations` now says Keg.
2. **The pour is the stroke.** Station work trains only on a stroke, and a keg ferments on its own, so the hand work is
   tapping it: one serving a stroke, the drink's container (from the beverage table: a tankard for beer) set in the
   keg's tap from the in crate, the poured drink taken to the out crate. Laying inputs in and filling the base are
   loads (real work, no XP), the ferment is a wait. A player's keg is unchanged (`KegHandUseMixin`, `HandFed`); the
   player keeps Fermentation from finished batches (`Vessels.batchDone`).
3. **The batch is the out crate's order, else the keg's last batch.** The order (`brewinandchewin:beer`) picks the
   fermenting recipe that makes it; a hired hand at a player's keg with no out crate order repeats what it last
   brewed; with neither it stands idle. Recipes are read without a compile dependency: inputs and result through
   vanilla `Recipe`, the base fluid by encoding the recipe through its own codec. Each input goes in its own slot.
4. **The fitting is the keg, wheat in, beer ordered.** Grain is the sample the issue named and the one input a town
   is sure to hold. Beer also needs wheat seeds, a brown mushroom, a bucket of water and four tankards, which haulers
   do not stock (they keep only the lid sample), so a town brewer lays the wheat in (the day's real work) and then
   waits on the rest, shown as ghosts over the in crate, until a player or hauler supplies them. No grain-only keg
   recipe was added: it would undercut beer's own recipe. Haulers stocking what a fitted station is short of (any
   ghost the stores hold, not only the sample) is the general fix, left for a follow-up.
5. **Not built or run.** Type-checked with javac against the last build's classes; the WorkshopGameTest cases (raised
   and generated brewery) pass without Brewin' and Chewin' on the GameTest classpath, so they need it there to bite.

## Packet room counts for the store (#2799)

1. **Whole harvest stack or wait.** The greenhouse STORE step carries a harvest stack only when the room on seed
   packets holding its line plus the loose room in the chests takes all of it (`HubStores.foldingRoom`); a part-fit
   still waits with "chests full", so nothing the courier sets down spills onto the floor.
2. **Aim at the packet.** The carry goes to the first chest whose packet holds the line with room, else the first
   with loose room; `storeFolding` folds that chest first, then the others, then lays the rest loose.
3. **Read only, one rule.** `HolderItem.foldRoom` reads the same room `foldBack` fills (matching line, the holder's
   capacity), so the count and the fold cannot drift. Only the greenhouse uses it; the kiln yard, cellar and
   apothecary keep plain `roomFor`.
4. **Not built or run.** Type-checked with javac against the sources; the GameTest
   `aFullChestStillStoresIntoItsPacketsLine` needs a GameTest run.

## Cooking keeps the load (#2797)

1. **Made from it, carries it.** A cooked item carries what its ingredients carried (`ContaminationRegistry.LOAD`,
   per item): a furnace, smoker or blast furnace (`FurnaceLoadMixin`, every `AbstractFurnaceBlockEntity`, so other
   mods' furnaces too; the vanilla ones stay retired), a campfire (`CampfireLoadMixin`), a Farmer's Delight pot
   (`CookingPotMealMixin`, beside the toxin load), the Cook's table (kept on the block entity while it cooks), the
   crafting stump, board hand work (`Handwork`) and the pickling crock when it renames (a kept item keeps its own).
   Not only food: scraped soil smelted keeps its load as crafting does.
2. **The load pools, it never splits a stack.** A batch joining an output slot spreads the slot's whole load evenly over
   its items (`LandContamination.carryBatch`), and the furnace's and pot's "same as my output?" checks ignore the load
   (`LandContamination.unloaded`). Otherwise every harvest's slightly different load would stall the furnace or pot
   until emptied. Total contamination is conserved; a hot potato baked with clean ones dilutes, which reads as mixing.
3. **No cooking cleans it.** Heat does not take radioactivity out of food, so no station removes or reduces the total;
   washing the land is still the cure.
4. **Left out:** villagers' stump work (`StumpWork`), the Twilight Forest drying rack, Farm & Charm's stove, the
   stockpot and kegs are not wired (where they make a new stack the load is lost, as the toxin load is). Curing marks
   the same stack, so its load stays.
5. **Not built or run.** Type-checked with javac against the sources; the GameTests `hotPotatoBakesHot` (the furnace
   step called directly, since the vanilla furnace never ticks) and `hotPotatoCooksHotInAPot` (needs
   -PwithFarmersDelight) need a GameTest run.

## Geiger dial (#2769)

The Geiger counter shows its reading on a needle (follow-up of #2524), so the figure shows at a glance, not in text.

1. **The dial reads units of land contamination.** The server rounds the counter's whole dose (radiating blocks and the
   land with the soil carried) to units, one unit being the dose one unit of a chunk's level gives by the data's land row
   (`min_contamination` in `exile/exposure/nuclear.json`: 0.0001 a band, a band a unit). A fuel port reads on the same
   scale as fallout ground. Clicks stay the clicks; the units only drive the needle. Capped at 999.
2. **Four needle positions, at the rules' lines:** rest below 1; past the first mark from 1 (`Contamination.FOOD_LINE`,
   food carries a load); up-right from 10 (livestock slow further); pinned from 100 (`BARREN_LEVEL`). Item model
   overrides on `exile_core:reading` (`models/item/geiger_counter*.json`).
3. **The reading rides on the held stack** as `exile_core:geiger_reading`, synced but never saved, absent at rest, set
   every half second while held and cleared when the counter is put away (the needle falls back). The counter overrides
   `shouldCauseReequipAnimation`, so a moving needle never bobs the hand.
4. **Placeholder art.** `tools/textures/geiger_dial.py` redraws only the needle on the fitted `geiger_counter.png`, one
   pixel wide in its own brown; the models' `_comment` names them placeholders, so `missing_art.py` lists them until a
   ChatGPT-drafted dial per docs/sprite-style.md replaces them. The script fails if a refit moves the dial face.
5. **Not built or run.** Type-checked with javac; `GeigerCounterGameTest` (rest at 0, ten at 10 units, rest again when
   put away; its own batch `geiger_dial`) needs a GameTest run.

## Haulers stock a station's wants (#2809)

1. **The question lives on the step.** `Step.needs()` in Exile Core says what a station's next step takes from its
   supply, as `Step.Need`s (what takes it, a ghost, how many). A `Load` names its separate inputs as its `batch` when
   the station knows them (the keg's brew and base, a crafting grid's cells); a station that doesn't gets one need of
   anything its load takes, plus whatever its `orElse` fallback needs. A tool stroke needs its tool. No station had to
   change to be stocked; the keg and the grids changed only so they are stocked in one round, not one item a step.
2. **One batch, no hoarding.** `StationWork.shortOf` takes away what the in crates already hold (a held stack counts
   toward one need only), so a hauler brings the rest of the current batch and stops. Nothing for the next batch or
   the next step is brought ahead (the keg's tankards come when it asks to pour).
3. **Wants before the lid sample.** A station waiting on an input is idle; a sample top-up is a stock-keeping chore.
   The sample top-up stays as it was, after.
4. **Only the station's first in crate is asked**, so two haulers never stock two crates of one station with the same
   thing; the crate claim keeps two haulers off one crate.
5. **Not built or run.** Type-checked with javac against stale build classes. `CrateHaulGameTest`'s prep-table case
   and the strengthened brewery case in `WorkshopGameTest` (with Brewin' on the runtime the keg must turn out beer)
   need a GameTest run.

## Grazing dose and loaded stacks (#2798)

1. **The body load comes toward the land's, never past it.** `GrazeDose` (attachment `exile_core:graze_dose` on an
   `Animal`: a dose and the tick it was written) is built in `LandContamination.graze`, every 30 s for livestock on a
   chunk at 1 unit or more. It comes halfway to that land's `foodLoad` in `GRAZE_HALF_DAYS` (half a day); an animal
   hotter than its land clears toward it. Bounded by the hottest land it grazed, so a herd never outgrows its pasture.
2. **Off hot land it clears lazily.** Halves every `CLEAR_HALF_DAYS` (4 days), clean under `FLOOR`, reckoned from the
   stamp on `LandContamination.now` (the unattended clock), so nothing ticks the herd and an animal in an unloaded
   chunk clears too. A graze after a gap clears the gap first and builds only over the graze step.
3. **Meat takes the land's load or the body's, whichever is more** (`HotHarvest`). Killing on hot land behaves as in
   #2767; a herd led off hot land stays hot for days, and a day's grazing is not cleaned by walking two steps.
   Hide and wool stay clean as before.
4. **Loaded food stacks with the load averaged by count**, clean food included (load 0), in `FoodStacks.merge`, through
   `LandContamination.carryBatch`, the same pooling a furnace uses (#2797). Unlike the toxin load (worse wins, tainted
   never joins clean), the contamination load is a quantity, so pooling conserves it (to the hundredth). A food that
   never spoils (no stamp) merges by load alone.
5. **Not built or run.** Type-checked with javac. `ContaminationTest.grazingBuildsABodyLoadThatClearsOffTheLand` needs
   the exile-rules tests; `ContaminationGameTest.grazedMeatStaysHotOffTheLand` and `loadedFoodStacksAverage` need a
   GameTest run.

## Generated workshops chalked late (#2796)

1. **A site remembers it still needs chalking.** `Fittings.chalk` now answers false when any crate or station spot
   sat in a chunk not loaded; founding (`SettlementFounding`) and a finished stage (`TownGrowth.work`) set
   `TownBuilds.Site.unchalked` from it, saved with the site. No new store: the flag lives on the site that already
   names the blueprint, variant, origin and turn.
2. **Retried on the town's work pass, not on chunk load.** Each work pass (every second, while the hall is loaded)
   chalks the flagged sites again and clears the flag once every spot was loaded. Only flagged sites are touched, the
   plan is cached, and chalking is idempotent (a lid already chalked keeps its sample, a player's own chalk included),
   so the retry costs nothing once done. A chunk-load hook was passed over: it would need a position index of crates
   per chunk for a case that only arises at a settlement's edge.
3. **Raised stages get the same fix**: a stage whose crates straddle into an unloaded chunk when it stands is flagged
   and chalked later the same way.
4. **Not built or run.** `WorkshopGameTest.aGeneratedSmithyFoundedWithItsCratesUnloadedIsChalkedOnTheNextWorkPass`
   needs a GameTest run; it stands the site flagged with bare crates (as founding leaves it) and checks the work pass
   chalks it, since a GameTest cannot hold a chunk by its own structure unloaded.

## Toxin load pools like the contamination load (#2811)

- **Pooled, rounded up.** A tainted and a clean batch of one meal share an output slot (Farmer's Delight pot, Farm & Charm stove): the slot's whole toxin load is shared over its items (`Toxins.Load.pooled`), each metal rounded up, so cooking never washes metal out and the result is never worse than the old keep-the-worse rule. The pot's and stove's "same as my output?" checks ignore both loads (`GrownWhere.unloaded`), so neither stalls.
- **Levelled on the pot's own moves.** When the pot moves its meal into the output slot, both stacks take their joint load first (`GrownWhere.level`, `LandContamination.level`), so whatever share moves, nothing is lost or split.
- **Stockpot servings share the batch.** Kaleidoscope's stockpot stamps the settled result with its inputs' loads over its servings, botched (suspicious stew) or not; every bowl taken is a copy.
- **Grill and stump workers.** The stove's grill keeps the raw item's loads on the cooked one; a townsperson's craft at the stump carries both loads as a player's does.
- **Not yet:** Brewin' and Chewin' kegs (the drink is a fluid; the load must ride on the keg and stamp each pour) and the Twilight Forest drying rack stay open as follow-ups.

## Hydroactive alkali metals: storage, rubidium and caesium, rain, sodium and potassium (#2801)

Agent defaults, 2026-12-08 (follow-up of #2768; the four points of #2801 against § Hydroactive alkali metals above).

1. **No kerosene jar: a backpack is the storage under oil.** The rule reads only loose stacks in the pocket, so metal
   packed in a backpack (Act 1, worn or carried) is already safe in water, and a dropped backpack is not hydroactive.
   A jar would add an item, a recipe and a sprite with the same verb ("carry it wet"), and its oil has no home: TFMG's
   kerosene and oils are cut. Declined; problems.json `hydroactive-metals` now names the backpack. Reopen only if
   backpacks stop being sealed, or a pre-backpack metal appears.
2. **Rubidium 4 and caesium 5 have rows.** ChemLib has both (`chemlib:rubidium*`, `chemlib:cesium*`): tags
   `#exile_core:hydroactive/rubidium` and `#exile_core:hydroactive/caesium` (the pack's spelling; ChemLib's ids say
   cesium) list every metallic form, and `exile/hydroactive/alkali.json` gives them vigour 4 and 5. No `element`:
   neither is on the Chemist's Chart, so they burn with a plain flame until they join it. Both stay hidden with no
   source; the rows only make sure that whatever makes them later inherits the hazard.
3. **The rain case is a GameTest.** `HydroactiveGameTest.caesiumRainedOnGoesOffButAPocketStaysDry`: caesium (vigour 5,
   certain each second in rain) under open sky goes off, and a player in the same rain with caesium in a pocket is not
   burnt. Rain is set and cleared inside the one tick, as the salt line's test does, so no other test sees it; the
   stack's polls are run back to back rather than waiting out the weather. Without ChemLib a knowledge book stands in.
4. **Metallic sodium and potassium stay unmade for now.** The real route is plain (Castner: molten lye split at the
   electrolysis cell over a fire, 2 NaOH to 1 Na with the other half back as lye; Davy: the same with potash lye for
   potassium), and the cell, the heat need and both lyes exist. But README rule 11 says every material brings its
   own verb, and nothing in the pack consumes either metal: making them only to carry a hazard would add two
   purposeless items. Declined until a consumer is chosen (a reducing agent, e.g. Deville's sodium route to
   aluminium; NaK coolant for the HBM reactors), which is Ian's call; the source recipe lands with it. Until then the
   hazard in play is lithium's (Act 5).

## Generated streets: worn path and cross street (#2808)

Agent defaults, 2026-12-08 (follow-up of #2804).

1. **Worn at generation, not at founding.** The street is worn by its own structure piece (`StreetPiece`) as each
   chunk it crosses generates, rather than at `SettlementFounding`: founding runs when the start chunk loads, and a
   56-block street reaches chunks that may not be loaded yet. The piece also carries the lines founding draws as
   roads; a start saved before #2808 keeps its line on the hall's piece and is drawn from that.
2. **A trail's rule.** Grass and soil turn to a dirt path, a plant on it is trodden away; sand, stone, mud and water
   stay as they are (`RoadWorks.wearSegment`'s rule, #2699). No new block: paving lays the cobble over it later.
   Cavern towns still get no street worn or drawn.
3. **Hubs only, one cross street, T or cross.** A hub whose street has no lot left opens one cross street square
   across it at the first point past its last house that clears every building and its doorstep (within 24 of the
   street's end), up to 28 each way; the street runs on to meet it. Its later houses line it nearest the hall first;
   the spiral stays the fallback once both are full. Each arm is cut back to its last house (at least 8). Hamlets
   never fill one street, so they keep one. A third street, or Via Romana-style bends on generated streets, is not
   done: streets stay straight, as the road district draws them.

## A town's free inlay stays with the town; a case per fitted kitchen (#2802)

1. **Strip on break, not protect.** A town station's free inlay (#2800) is kept apart from cells a player paid for
   (`CraftingStumpBlockEntity.free`, saved as `free_cells`). Broken, the station's item carries only the paid cells
   (`collectImplicitComponents` writes `cells & ~free`); the free ones never reach the item. Town-block protection
   was not chosen: it is a claims question for every town block, and the station should stay breakable (a player
   who wrecks the kitchen loses the gift, the town keeps working from a rebuilt table at its fitting).
2. **The gift belongs to the spot.** The free cells record where they were given (`free_at`). A station loaded at
   another position (carried whole by Carry On, which moves the full block entity) sheds them on load. Chunk loads
   at the same spot keep them.
3. **Paid cells stay paid.** A player's own inlays on a town station travel on the item as before, even if one
   touches only a free cell (the grid then owns a cell not joined to the rest; it still works).
4. **A case per fitted kitchen.** `WorkshopGameTest` names the kitchen (`shop(..., only)`): the Seljuk kitchen keeps
   the original raised and generated cook cases, the Inuit food prep house gets its own pair, so the smallest
   kitchen never hides the other. A third case checks the prep table's item and a moved copy carry no free cells.

## Grazing dose: clean feed and calves (#2814)

Agent defaults, 2026-12-08 (follow-up of #2798).

1. **The way down is clean fodder, not a cure item.** Feeding an animal its own breeding food, when it will eat (an
   adult ready to pair, or a young one), clears `FED_CLEAR_DAYS` (1) more of its body load, but never more than the
   time since its last feeding (`GrazeDose.fed`, a new optional field, so #2798 saves load). Fed clean once a day an
   animal clears twice as fast (half in 2 days, not 4); feeding it more often adds nothing, so there is no wheat-spam
   cure. Loaded fodder clears nothing and brings the body up to the fodder's load, so a pen fed hot hay stays hot. No
   cure item: the pack has no animal (or player) radiation remedy to reuse, and a new item fails rule 1 when the
   verb already exists; one can call `GrazeDose.set` later.
2. **A newborn carries half its parents' average** (`INHERIT_SHARE` 0.5, `Contamination.inherited`), set at
   `BabyEntitySpawnEvent` when the pairing is not barren. Averaged because the game has no mother; halved so a herd
   bred off the land clears by generations as well as by time.
3. **Scraped soil merges loaded with loaded only.** The inventory pass (`FoodStacks.merge`) now joins two stacks of
   any non-food item that differ only by load, averaged by count; a clean stack never joins a loaded one, since
   averaging hot soil into 63 clean blocks would round each under the 0.01 floor and launder the load away. Food keeps
   #2798's rule (clean joins loaded).

## Want counts and ghosts on the station (#2813)

1. **A stroke names how many tools it spends.** `Step.Stroke` gained `uses` (default 1, kept tools). The keg's pour
   sets it to the servings left in the tank, so one haul brings every tankard the pour needs, not one a trip. A count
   on the stroke, not a separate batch list, since a stroke has one tool.
2. **Single-input stations name a batch with `Step.Load.batchOf`.** It reuses #2809's `batch` list (one `Need` with
   a count) rather than a new field. First users are the kiln hatch (capacity less what it holds) and the pit kiln
   (its free places); other single-input stations keep one a trip until they name a size.
3. **The ghost shows as the hauler sets off.** `CoreWork.showWant` shows the want's ghost over the station (no knock,
   `Cue.show`) to players near the hauler when it claims the want, once a trip. Not repeated every tick and not shown
   as a refusal, since nothing was refused.

## Single-kind slots: hod tag, quick-move, legacy skill tables (#2803)

1. **The hod takes Chipped's looks of what it already takes, by group tag.** `#chipped:<group>` for every Chipped 4.0.2
   group of a stone, brick, earth, plank, log, wool, terracotta, concrete or glass block, plus the pack's own
   `#chipped:exile/stone/*`, paths, pavings and concrete groups, all `required: false`. Doors, trapdoors, panes,
   carpets, furniture, metal and ore-like blocks stay out: fittings, not bulk building stock. A static list rather
   than a generator: the groups change rarely, and a new stone group adds one line.
2. **Each pack mod adds its own stones to the hod** in its own `data/curios/tags/item/hod.json` (exile_frontier:
   Foundry and forge stone groups plus cobbled and mossy; exile_wilderness: chalk and petrified wood groups plus
   flinty chalk, cobbled and mossy), so Exile Core names no other mod's blocks.
3. **Quick-move needed no new code.** `ExileInventoryMenu.equip` already moves a shift-clicked stack into any
   accessory slot that takes it before the bag's other rows, and Curios' tag validator keeps the kind slots to their
   kind; a GameTest (`shiftClickMovesBetweenTheBagAndAKindSlot`) now holds it. The Sophisticated pack menu goes through
   Sophisticated's own quick-move over the same slots, unchecked.
4. **`gen_skills_30.py` is retired, not fed.** It no longer ran (it carries 'Cold Frames', cut in #2421), and the live
   core tables hold the seven-perk ladder, perk rulings and grants that neither `legacy21/` nor perk-trees-30.md
   carry; folding the two `kind_slot.*` grants into `legacy21/` would not have made a rerun safe. The 30 core skill
   tables are edited by hand; `main()` refuses to write, and the helpers stay for `gen_skills_niche.py` and
   `passives.py`.

## Cavern bunk offer test, dug bays the town's from the start (#2794)

1. **A bay is marked the town's on every pass of its digging, from the first.** `CavernRooms.work` calls
   `townsBeds` before `BuildWork.advance` rather than once at the finish. The mark is by place
   (`OthersBeds.townMade`), so it holds before the bed stands, and a set mark makes later passes a map lookup. Marking
   at plan time (`CavernRooms.start`) was passed over: a planned room waits on the stores (#2791) and may never be dug;
   marking on the work pass also covers rooms already begun in old saves.
2. **The bunk offer is tested through `Lettings.option`**, the package-private entry the talk menu uses, in a new
   `LettingsGameTest` (exile-commons, beside `ShowingGameTest`): a cavern town, a room another player claimed (no
   option) and a room whose bed the town laid (an option). The test builds plain stone rooms rather than Exile
   Command's kit, since Commons does not depend on Command.

## Keg, drying rack, syrup and fire keep both loads (#2811, rest)

1. **A keg's drink batch waits in the tank as servings, each stamped as it is poured.** The inputs' toxin and
   contamination loads are read as `processFermenting` takes one of each, and shared over the batch's servings: the
   tank's amount over the drink's `Beverages` serving (250 mB when it has no row), each metal rounded up
   (`Toxins.Load.dish`). `TankLoads` keeps one serving's loads on the keg, saved with it, and `fluidExtract` stamps
   each drink at `assemble`, before the keg compares it with its output slot. Splitting the tank's remaining load by
   the share each pour draws was passed over: rounding would give a batch's drinks different loads, and drinks of
   unlike loads never stack, so the keg's own insert into its output slot would drop one. Stamped at `assemble`, a
   batch's drinks are alike; a batch of other loads waits until the output is taken, never lost.
2. **Drinks poured back into a keg pool with its servings** (`Toxins.Load.pooled`), one poured item a serving, so a
   loaded drink is never washed by pouring it in and out. Drawing off into a non-drink (a bucket) leaves the
   per-serving load as it was.
3. **An item ferment goes into the output slot with the slot's own loads**, so it merges (a clean result could not
   stack on a loaded stack and the keg ignores the insert's remainder), and the slot's loads are pooled after, as at
   the Farmer's Delight pot.
4. **A syrup's candied skewer carries one dip's share of the syrup's inputs plus the skewer's own loads.** A dip is a
   serving, the pot's own count: one per input, at most nine.
5. **Furnaces and the campfire carry the toxin load too**, pooled at the furnace's output as the contamination load
   is, and the furnace's output match ignores both loads (`GrownWhere.unloaded`). The drying rack keeps both loads of
   the raw item (`GrownWhere.carry`, `LandContamination.carryFrom`), on any product, so a hot pelt dries to a hot rug.

## Brewin' and Chewin' on the GameTest runtime (#2810)

Agent defaults, 2026-12-08 (`mods/exile-core/build.gradle`, `mods/exile-command/build.gradle`, `food/larder/KegWorkGameTest`):

1. **One flag, `-PwithBrewin`, in both builds.** It puts the pack-pinned Brewin' and Chewin' 4.5.0 (Modrinth
   `hIu9KJTT:MbcR48Ou`) and Farmer's Delight 1.3.4 (`R2OftAxM:XTVZDOol`), which it requires, on the run classpath; its
   Greenhouse Config comes in its own jar-in-jar. Exile Command's run does not inherit Exile Core's flags, so it has
   its own. Exile Core's congruency audit leaves the four mod ids out, as for the other opt-in flags.
2. **The KegWork test reads the batch from the mod's recipe** (`KegBrews.forOrder`) and the cup from the beverage
   table, so it follows the pack's beer recipe rather than restating it. Fermentation XP is checked as the station's
   contract: the keg's skill is Fermentation and each serving is one `STRUCK` pour, which is what the caller trains
   (`CoreWork`, `Watchers`).
3. **No hook shortens the ferment**: the test waits for the keg's own clock (timeout 30,000 ticks).

## RBMK breeder follow-up (#2805)

Agent defaults, 2026-12-08 (follow-up of § RBMK breeder columns, #2775; `RbmkReactor.breeding`, `HbmRbmk.bred`).

1. **Thorium's role row** (material-roles.md) names the Th-232 breeder rod and HEU-233 as thorium's breeding route;
   ThMEU stays as a mixed fuel. The ore road stays #2782.
2. **The panel shows breeding as outputs.** Each breeder kind in the core adds an output buffer: the rod it turns into,
   filled by the mean share bred, its hover "n breeders, x% bred; each becomes a ...". Hints: the console and lid
   hints name breeders, and crafting a breeder rod shows a how-to card (`rbmk_breeder`). No new gauge (lean).
3. **Carried radiation by kind, not by burnup.** Exposure tags cannot read a rod's state, so a rod doses by what it is:
   MEU, ThMEU and MOX at the enriched rate (0.0002), HEU-233 at the weapons-grade rate (0.001, it is uranium-233),
   the Ra-226Be and Po-210Be sources at the fission-products rate (0.001). Breeders stay out, like depleted uranium
   and thorium. A spent rod doses as its fresh kind; its hot hull is the spent-rod hazard. Declined for now: a
   state-aware dose (needs an item predicate in `ExposureTable`).
4. **Balance checked, dose kept at 5e7.** Every stream carries the rod's whole out-flux, so in a steady lattice where a
   fuel rod has k fuel neighbours its in-flux is k streams and it sends (4 - k)/k lives of flux into breeders:
   2(4 - k)/k bred rods per fuel rod burnt, whatever the fuel (2 in alternating fuel and breeder rows, 2/3 at k = 3;
   a fuel rod fully surrounded by breeders gets no flux and is a dead core, so #2775's "full surround" wording was
   wrong). Th-232 gets half without a moderator in between. Kept: breeding above one costs half the core's columns,
   and the yield upgrade scales it. Retune `RodSpec.BREED_DOSE` if bred fuel floods Act 8.
5. **HEU-233 against upstream, line by line:** yield 1e8, reactivity 27.5, linear burn, heat 1.25, melts 2,865 °C,
   diffusion 0.02, xenon 0.5/50, slow in, fast out all match; upstream sets no depletion function, so it takes the
   default gentle slope; the port had raising slope, now gentle slope.

## Contamination: no dilution, the Geiger reads animals, modded feeding (#2817)

Agent defaults, 2026-12-08 (follow-up of #2798 and #2814; rules in exile-rules `world/Contamination`).

1. **A merge that would lose the load is refused, not floored.** `FoodStacks` merges food of different loads only while
   the pooled load per item stays at or over 0.01 (`Contamination.poolKeeps`); otherwise the hot item keeps its own
   stack. Declined: a per-stack floor (it would invent load) and a partial move (more rules for an edge case).
   Stations that pool a batch (`carryBatch` in furnace, keg, pot) are unchanged and can still round a load away.
2. **The Geiger counter reads the animal it points at, on the same needle.** Within 4 blocks (`PROBE_REACH`, not
   through blocks) the animal's body load is added to the reading as the land that would put it on its food
   (`bodyUnits` = load / 0.05), so a cow off a 10-unit field reads 10 and clicks like that field. No text, no new
   dial: the needle and the clicks are the readout.
3. **Feeding the vanilla rule misses counts when the stack shrinks.** An offer of the animal's breeding food or any
   food outside vanilla's will-it-eat rule is held until the player's next tick; if the hand's stack shrank, the
   animal took it (`FeedWatch`). Non-food items (leads, saddles, name tags, buckets) never count. Creative players'
   stacks never shrink, so only vanilla's rule counts for them. Only `Animal` mobs carry a body load.
4. **No cure item yet** (issue part 4 is not in its done-when); `GrazeDose.set` stays the hook.

## Built ways down are marked once in Core (#2772)

1. **One index for ways fixed when built.** Thanok's lift and the Rising's hatch don't move once they exist, so
   neither gets its own `Descents.Source`: the placer calls `KnownWays.mark(new Descents.Way(kind, dim, at))` (Exile
   Core, `world/structure/KnownWays`, safe from worldgen threads), and `Descents` answers the marked ways as a
   built-in source. Ways that move or close on a state (the Descent's seal, burrows) keep their own sources.
   `KnownWays.forget` drops one that closes.
2. **Reach 3,000 blocks**, the burrows' reach: a guide knows a built way within about a ring's width, in its layer.
3. **The hatch is marked only when it first opens from above.** `RisingWay.openedFromAbove()` (Exile Wilderness,
   `world/cannon`) is the call the Rising's crossing (#1576) makes; the slip leads onto the tompion's dais at the
   bore's foot (0, y −55, 9,876). Until the crossing exists, nothing calls it and no guide sells the hatch.

## Depleted uranium's verb (#2763)

Agent defaults, 2026-12-08 (closes the open row from HBM slice 1, call 9; `material-roles.md`, `ledger/nuclear.csv`).

1. **Settled by the breeders, no new content.** Depleted uranium is U-238, and #2775/#2805 already gave it a job:
   the U-238 breeder rod (4 steel, 2 depleted uranium) catches neutrons in an RBMK fuel column and comes out as a MOX
   rod, and the crafted MOX rod is plutonium dust in a depleted-uranium matrix (1). PUREX hands a spent MOX rod's
   depleted uranium back. Its verb is "fertile matrix for plutonium": the tails become and carry plutonium fuel. Real
   chemistry: U-238 + n to U-239, beta-decaying through Np-239 to Pu-239.
2. **Not a collision with thorium.** Both are fertile, but each breeds its own fuel: depleted uranium makes plutonium
   (MOX) on neutrons of any speed; thorium makes U-233 (HEU-233, the runaway fuel) on slow neutrons only. The product
   and the neutron demand differ, so the two rows name different verbs.
3. **Plate, shielding and penetrators declined.** Shielding is lead's, casings are steel's, and penetrator rounds or
   dense armour would add items for a byproduct that now has a sink. Rule 11 (every material its own role) is met
   with what exists (lean).

## Counted wants at every single-input station (#2818)

Agent defaults, 2026-12-08 (follow-up of #2813).

1. **Crank stations want what their bed holds.** The crank sawmill, stamp mill, stone saw and drawing bench name their
   rung's `batch` (64) through `Step.Load.batchOf`; the stone saw's sand its slot (16). One haul fills the machine.
2. **One-place hand stations want an armload.** The sawhorse, spalling stone, rocker box, bench vise and mason table
   work one piece at a time (rung batch 1), but their in crate is stocked `Step.Load.ARMLOAD` (16, a quarter stack) a
   haul, so a trip feeds a stretch of work. One constant, not a per-station figure, since the hand rungs differ only
   by strokes.
3. **Furnaces want their room.** The blast furnace's ore wants its charge room left; its fuel the fuel room over the
   first blast fuel's energy. The crucible wants its room in pieces of what it melts (raw copper when empty). Kiln
   fuel wants `FireRules.kilnLoad`: the kindling it lacks once its energy is met, else enough of the ghost fuel to meet
   the firing's need.
4. **Single-trip buckets stay single.** Water buckets (stone saw, salt pan) and the mould's molten ladle stay one a
   trip: they don't stack, and the hauler takes one stack a trip.
5. **The fetch ghost carries its count.** `Cue.show(player, pos, ghost, count)` keeps the count, and the ghost draws it
   at its lower right as a slot does; the hauler's ghost shows what it brings, a stack at most. Other ghosts stay at
   one and draw no number.
6. **`StockpileService.take` already gathers a count across stacks.** One call takes from every matching stockpile
   cell and container slot until the count or one max stack is met, of the first match's kind (same item and
   components). No change; a mixed want (bowls and pots for one kiln) still comes a kind a trip.

## RBMK rods carry their burnup (#2821)

- **A spent rod doses by burnup, on top of its kind.** A carried `exile/exposure` source may name a `"state"`, an id a compat registers with `SicknessSources.carriedState` (a typed `ToDoubleFunction<ItemStack>` reading the stack's own state, clamped 0 to 1); each item counts by that weight. No parallel dose system: the kind rows of #2805 stay, and one new row in `fuel_cycle.json` (tag `exposure/rbmk_burnup`, state `exile_core:rbmk_burnup`, `compat/hbm/HbmRodDose`) adds the fission-products rate times `1 - enrichment` read off the rod's `RodData`. Fresh MEU stays at the enriched rate; a spent one is six times it.
- **A share, not a yes/no predicate.** A rod is pulled part-burnt as often as spent; a threshold would make one second in a core jump the dose sixfold. The same measure covers breeders: a half-bred U-238 rod carries half the waste rate (its plutonium), a fresh one nothing, matching depleted uranium.
- **Neutron sources stay out of the burnup tag**: they sit at the fission-products rate already.
- **A state nobody registered weighs nothing**, so the row sleeps without the port.
- **BREED_DOSE (5e7) stays** until play shows bred fuel flooding Act 8; the 2(4-k)/k ratio is the yardstick to retune by.

## Keg loads on the item and through pipes (#2820)

- **A broken keg keeps its drink's loads on its item.** `KegLoadsMixin` adds the tank's `exile_tank_loads` to `writeDrink`, the one tag Brewin' and Chewin's `copy_drink` loot function (block entity data) and the picked block (custom data) both write; the placed keg reads it back through the `loadAdditional` hook it already had. No new item component: the drink's loads ride with the drink.
- **Fluid moved through the tank capability is clean fluid.** A pipe or `FluidUtil` fill outside a pour or a ferment pools with the servings as clean ones (`TankLoads.piped`, rounded up per metal as every pool is), so watering beer down dilutes it and never launders it to zero; a drain leaves each remaining serving's share as it was; a tank run dry, or now holding another fluid, forgets its loads. Seen through the tank's own change callback (the `Runnable` the keg hands `createKegTank`, wrapped to run before the mod's auto-pour), with the keg's own ferment and pour counted out by a busy depth so they keep their own accounting.
- **Fluid piped out leaves its loads behind** (open: a follow-up). FluidStacks carry no load, so beer piped into another tank arrives clean. Closing it means loads on the FluidStack itself; out of scope here.
- **Station GameTests read optional mods by name.** `KegLoadsGameTest` (keg, `-PwithBrewin`) and `StationLoadsGameTest` (furnace and campfire always; drying rack `-PwithTwilight`; stockpot `-PwithKaleidoscope`, a new flag, by reflection as the Farmer's Delight pot case does) pass with a log when their mod is absent. The item-ferment case picks the first fermenting recipe at room temperature (3) with a food result, read through the recipe's own codec (`KegBrews.temperature`), so it follows the pack's recipes.

## Streets that bend, wear cavern floors and open with growth (#2816)

- **One wear rule, in Exile Core.** `exile_core.world.Trodden` holds the trail rule (soil to a dirt path; not a path, not mud, never under water; a plant on it trodden away). Commons' `RoadWorks.wearSegment` and Exile Command's `StreetPiece` both call it; Core, not Commons, because Commons is optional at worldgen and Command already leans on Core there (`WayIn`, `WaterPlan`). The shared rule also stops a trail from wearing under standing water, which the old inline copy let through.
- **A cavern floor wears smooth.** With `rock`, a bare rock wears to its own mod's `polished_<rock>` (`cobbled_` dropped; full blocks only): cobbled deepslate to polished deepslate. A name rule, not a table, so any layer's rock with a polished form works. A cavern street lies on the block under the chamber's floor and wears only where open floor is over it; it stays undrawn as a district (the road gang paves to the heightmap). The Undergarden's chambers are already paved in polished depthrock, so their street does not show (open: follow-up).
- **Streets bend like walked roads, cheaply.** `StreetLine` keeps a street to its side and swings it at a knot every 8 blocks, at most 2 a knot and 6 off the line, to the ground that climbs least (rise squared, water heavy, a small seeded wander: Commons' `RoutePlanner` costs scaled to a street). No A*: a street has no goal, only a direction, and must stay lineable. The cross street stays straight (short, and square to the street by design). `StreetPiece` saves full polylines (`lines`) and still reads #2808's two-point `runs`.
- **Growth opens a street only with its first house.** When a building finds no lot by any drawn road, `StreetGrowth` branches a narrow street (28, the cross street's arm) square off the road edge nearest the quarter's middle, bent by `StreetLine` over the live heightmap, inside the town, dry, loaded, off buildings, doorsteps, roads and districts other than the quarter it serves; it is drawn only when a lot beside it fits, so a town never paves a street nobody lines. A town with no drawn road opens none (its first street comes from founding or a player); cavern towns never have one drawn, so they open none.
- **The 14-farm overflow count** in `aHubsLaterHousesLineACrossStreet` stays unverified: no GameTest run here.

## Mixed-kind wants in one trip (#2824)

- **The hauler carries a stack a kind, nine at most.** One trip now brings every want of the station it stocks and each want across kinds (bowls and pots for one pit kiln), instead of one kind a trip. Nine stacks is a crate's worth; what is left comes next trip. `StockpileAccess.take` stays one kind a call; the hauler calls it until the want is met, so no store contract changed.
- **Buckets and the ladle stay one a trip.** A taken kind whose stack size is 1 ends that want's gathering for the trip, by design (the issue's call).
- **The greenhouse stove names its whole stoke.** Its tell's fuel load is `Greenhouse.fuelToFill` (room to four days over one charcoal's burn for the house's beds), a pure rule with a unit test.
- **The alchemist cauldron still asks for one ingredient.** It is a tell, not a hauled station, and a fresh pot knows no recipe, so it has no batch to name; water stays a bucket. Left as is.
- **The brewery case's budget is 48000 ticks:** the kitchens' 16000 for the raise plus KegWorkGameTest's 30000 for the ferment, rounded up. Not run here.

## Contamination: station batches, mod livestock, no cure (#2822)

- **A station keeps a hot input at the floor.** A furnace, pot, stove, keg, drying rack or crafting station has already made or merged its batch when the load is pooled, so it cannot refuse as a stack does (`poolKeeps`, #2817). `Contamination.batchShare` pools as before but gives each item at least 0.01 while the batch took 0.01 or more in all; `LandContamination.carry` (behind `carryBatch` and `carryFrom`), `LandContamination.level` and the keg's `TankLoads` (brew, pour-back, piped water) use it. One hot potato baked onto 63 clean ones leaves 64 at 0.01: clean food can't launder a load away, and the trace it leaves is the smallest the Geiger and tooltip show. Unit test in exile-rules, `StationLoadsGameTest.aHotInputNeverRoundsAway`.
- **Mod livestock carries a body load by the existing tags.** Livestock is any `Animal` or any mob in `#exile_core:livestock` (husbandry) or `#exile_core:grazers` (salt licks), `GrazeDose.bodied`. Grazing, butchering, the Geiger probe, feeding and inheritance all use it. No new tag; a mod creature outside `Animal` joins by being tagged where husbandry already wants it.
- **Feeding offers are held per hand.** Food in both hands no longer drops the main hand's offer (`FeedWatch`, `foodInBothHandsKeepsTheMainHandsFeeding`).
- **No cure item: declined.** Clean fodder already clears a body load a day faster per feeding (#2814), and time off hot land clears it; that is the verb. The iodine draught stays the player's cure; giving it to animals would be a second item for a job feeding already does (rule 1).

## One-kind batches and the whole load shown (#2827)

- **The flag is on the need, set from `Step.Load`.** `Step.Load.oneKind()` marks its batch's `Step.Need`s `oneKind`; `CoreWork.Want` carries it to the hauler. On the need rather than only the load, because the hauler sees wants, not steps, and one load can name several needs.
- **Which stations are one kind:** those whose batch is one item slot: crank sawmill, crank stamp mill, crank stone saw (bed and sand), drawing bench, crucible. The pit kiln, kiln hatch, blast furnace charge and the armload hand stations (sawhorse, spalling stone, rocker box, bench vise, mason table) take pieces singly or into several places, so mixed kinds still come together there.
- **The kind on hand wins.** A one-kind need is narrowed to the first kind its in crate already holds toward it, so the crate fills up the same wood rather than starting a second. With nothing on hand, the hauler takes whatever the stores give first and tops up only with that kind; it does not search the stores for the kind with the most. Short of the count, the rest waits a trip.
- **Showing the whole load:** the fetch ghost over the station cycles through every want, each with its count (`Cue.showLoad`, the renderer already cycles a ghost list). The hauler's hand turns over its carried kinds every 30 ticks on the way back; one hand, no new model or packet.
- **Brewery budget not tuned.** `WorkshopGameTest.aTownLackingABreweryRaisesOneFittedWithAKegAndABrewerWorksIt` stays at 48000 ticks until a measured run; whether Brewin's keg takes tankards through its top face (`aHaulerBringsAKegsWholePourOfTankardsInOneTrip`) likewise awaits a run. No guess made.

## The snow line is the cloud line (#1888)

- **The overworld takes the Welkin's ground, not the other way round.** From the layer's underside (256) up, the overworld's surface is built by the Welkin's own surface rule (snow, bare stone where steep, plain stone under it) put ahead of its own (`CloudLine`, `mixin/CloudLineMixin` on `SurfaceSystem.buildSurface`, matched to the overworld's `SurfaceSystem`). Same terrain, same seed and surface noise, so the band is the same block for block. The other road, the Welkin reading the overworld's biomes and rule under 320, was not taken: the Welkin is one biome by design, its painted islands depend on it, and peak biomes would bring their features and spawns into the cloud sea.
- **From 256, not 272.** The cut sits at the underside, inside the cloud, where docs/welkin.md already said "the snow line is the cloud line"; nobody stands where it shows.
- **Features stay each world's own.** Trees, boulders and snow layers on the overworld's side of the band still come from its peak biomes. Not mirrored blocks either (containers would duplicate). Look in a client first (#1606); if decoration shows at the crossing, a follow-up trims overworld features above 256.

## An empty stack reads as nothing, quietly (#1841)

- **Found in the save, not guessed.** Scanning `playtest-2026-12-02b`'s spawn chunks for item keys holding `{}`: 8 Create Big Cannons shot blocks (`Tracer`), 5 Deeper Darker gloomslate pots (`item`) and 3 Goety shade gravestones (`Item`), all Foundry decor from `decor_palettes/foundry_{forge,deep,prison}.json`. 8 + 5 + 3 = the 16 logged lines. Those mods write an empty stack as `{}` and read it back with `ItemStack.parse`; 21 Create placards hold `{}` too but read it quietly. Our own readers were not the cause: every writer skips empty stacks, and `ItemStack.save` throws on one, so none of ours can write `{}`.
- **One rule at the codec, not a patch per mod.** `mixin/stack/ItemStackEmptyParseMixin` returns no stack for an empty compound before `ItemStack.parse` logs. `{}` is vanilla's own encoding of the empty stack (`OPTIONAL_CODEC`), and parse already returned nothing for it, so only the log line changes; it covers any mod placed later. The palettes keep their blocks.

## Cavern streets drawn, the street-growth case, bent cross streets, Undergarden setts (#2826)

Agent defaults, 2026-12-08 (follow-up of #2816).

- **A town's ground is one reader, `LiveGround`.** Growth's lots (`Sites.find`, `roadside`, the spiral), `StreetGrowth`'s new streets and the road gang's paving read a standing town's ground through `TownPlan.Ground`, as generation does: the heightmap on the surface, the chamber's floor in a cavern town. No new state: a town is a cavern town when it keeps walls (`TownBuilds.Town.walls`, floor from there), else a mouth, a cavern site score or a kit (floor at its hall's level).
- **A cavern floor is read within the builders' reach.** Down from 5 (`Sites.MAX_LEVEL`) over the floor to 5 under it, the first solid block with open floor over it; a column whose top is rock (a wall) or with no floor in reach (a chasm) reads as wet, so no lot or street is laid there.
- **Cavern streets are drawn at founding.** The road gang paves them on the floor: `Paving.ground` reads down from no higher than 5 over the floor (`LiveGround.roof`, by the town whose column the road is in), and from the heightmap as before on the surface. A new building in a cavern town keeps clear of its kit's cut bays and its mouth and lift boxes (`Sites.cut`), not of the chamber itself.
- **The Undergarden's tell is bricks.** A polished floor cannot wear smoother, so a cavern street on one is laid in the rock's bricks by name (`polished_<rock>` to `<rock>_bricks`: polished depthrock to depthrock bricks), where open floor is over it. Kept in `StreetPiece`, not `Trodden`: it is laid, not worn. Rejected: the bare wall rock (reads as damage), a new block.
- **Cross streets bend.** Each arm of a hub's cross street is its own `StreetLine` from the junction (28 out, seeded per junction), so it bends round rises as the street does; cut back to its last house each way as before.
- **The 14-farm count is settled by the arithmetic.** Farms are 9 by 9 with 3 clear between (`MARGIN + 1`), so lots on one flank of a 56-long street fall 12 apart from about 5 along: at most 5 a flank, 10 on the street. The 4 or more left over open the cross street (past the last farm's doorstep, about 60 along, within the 80 allowed) and its far side alone holds 4 or more; so at least 2 front it on every seed. Not run here.
- **StreetGrowth's case calls it directly.** `StreetGrowthGameTest.aFullTownOpensANewStreetWithItsFirstHouse` builds a town whose road's flanks and ends are fields but for a 5-wide gap and calls `StreetGrowth.open`; `aCavernTownLinesItsStreetOnItsFloor` runs `Sites.find` under a stone roof and checks the house stands on the floor beside the drawn street. Each in its own batch (their ground runs past the template). Not run here.
- **Open (follow-ups):** `BuildWork.earthworks` still fills hollows only up from the heightmap, so a cavern lot on an uneven floor is cut but not filled; and a building's headroom under a low chamber roof is not checked.

## Last process cards: quench, mortar, gem setting (#1885)

- **Quench card fires when a steel part comes off the anvil** (`exile_tinkers:quench`, from `WorkpieceBlockEntity.finish`
  when the metal's treatment is quench), not on looking at water: water is everywhere, and the part is the thing that
  needs quenching. The card stands before the smith. Other metals have no temper, so they never see it.
- **Mortar card fires on its first use, with or without an ingredient** (`exile_core:mortar`, from `MortarItem.use`),
  not on craft or pickup: the Landfall background starts with one, so neither of those catches every player.
- **Gem setting card answers what comes after** (`exile_tinkers:socket`, already fired after a gem is set): adding a
  socket and taking gems out. Setting itself is on the vise's card.
- `first_copper` and `first_tool_head` now say the lift-and-pour and the bench assembly in their own words, since a
  pickup card is often read before the crucible's or the bench's own card.

## The Foundry on a world without land under it (#1889)

- **Superflat stays in scope; the Foundry is heaped into a hill there.** A superflat world's land is three blocks over
  bedrock, so the Foundry cannot sink into it. Where the centre is dry land more than `WakeGround.REACH` (24) under sea
  level, the Wake Hall now sinks to the land, but no lower than the floor that still fits all four labyrinth layers
  over the world's bottom (`FoundryBuilder.surface`: y 31 on a -64 world, so the labyrinth's base meets the land). When
  the hall still stands more than 24 over the land, `WakeGround.bury` runs the hall's bank out until it meets the land,
  roofs the labyrinth's stone block in four blocks of earth (grass on dirt), and banks its sides down to the land on a
  block-a-block slope. It reads as a barrow hill with the hall on top, walkable down any side.
- **Noise worlds are unchanged**: over water or land near sea level the hall stays at sea level or on the land, and the
  burial never runs (the land is within the usual 24-block grading).
- The burial writes past the chunks `FoundryWorld` loads ahead (out to roughly 150 blocks); a flat world's chunks
  generate at once, so the ticket was left as it is.

## Shelves under the station tables (#1863)

- **One shelf for every table with room under its top**: the cook's table, the Chemist's bench (every workshop table,
  as they share `WorkshopTableBlock`) and the Alchemy bench keep the grid benches' six-place `Shelf` (same feet and
  scale as `StationKind.BENCH_SHELF`), through `storage/TableShelf`: used by pointing under the top, saved, drawn by
  `PartRenderer`, an item-handler capability, and `#exile_core:items_only`, so nearby crafting borrows from it.
- **Faced tables use the front, unfaced ones every side.** The cook's table faces its placer, so its shelf is reached
  from the front only, as the benches' (`TableShelf.FRONT`). The Chemist's and Alchemy benches face nowhere, so their
  shelf part is the whole space under the top (`TableShelf.ROUND`) and any side reaches it; giving them a facing was
  more churn (blockstates, existing worlds) than the shelf needs.
- **The baked-on pots under the cook's table and the jars under the Chemist's bench are gone**, replaced by the
  benches' step board behind the bottom board: what stands there is now what the player keeps, and a baked pot would
  stand inside it. No new art: the step reuses each model's own board textures. The Alchemy bench gets the same step.
- **The angling table has no shelf**: it is cut (`recipe_rules/tide.json`, #349; the Tinkers rod takes Tide's tackle by
  hand), and it lives in the Tide fork, which does not depend on Exile Core.
- The grid benches' shelf use in `CraftingEvents` now goes through the same `TableShelf.use`.

## More structure motifs (#1865)

- **Planter boxes** become Supplementaries' flower box (kept; its duplicate recipe with `furniture:wooden_planter` is a known #2231 conflict, not a cut), hung on the wall the soil was against, with the soil's flower or sapling moved into the box. Soil over soil (a bed in the ground) and soil under leaves or a block stay.
- **Trapdoor shelves** become Dusty Decorations' `{wood}_large_shelf`, not Handcrafted's shelf: Handcrafted's is a full-height bookcase, and the Dusty board sits where a top-half trapdoor's did. It is in Handcrafted shelf's Chipped group, so a kept block. Only rows of one to four on an indoor wall with the wall going on below; lintels, awnings, cornices and eaves stay trapdoors.
- **Edge railings** become the balcony rail without seeing the neighbouring piece: a rail is an upright panel like the trapdoor, so it is never worse whatever the neighbour places. Panelling (two high, or a wall at its back) stays.
- **Armless chairs**: a lone stair drawn up to a Handcrafted table (made by the `table` motif or placed) becomes a Handcrafted chair; any other armless stair is a step.
- **Left as trapdoors**, with reasons in `docs/worldgen.md` "Left alone": wall panelling, square-swung shutters, ceiling/awning/lintel trapdoors, L-shaped and long stair couches, fence-gate counters, iron and copper railings.

## Cistern water wheels (#1894)

- **A Create small water wheel hangs on the wall beside a cistern fall, its axle into the stone through a Create shaft**
  (`foundry/FoundryWheel`, called from `FoundryAccents` after each fall). The fall's column is falling water against
  the wall, which Minecraft gives a straight-down flow; Create's small wheel reads its four rim neighbours across the
  axle, so a wheel one cell along the wall from the column, axle into the wall, has that flow on one side and turns. A
  wheel *under* the fall would need the water to land on it, which the drain design doesn't allow.
- **One cistern room in three with a fall** (`FoundryWheel.ONE_IN`), one wheel a room, under the first fall that takes
  one: "a few rooms", not every spout.
- **Passable by construction**: it hangs at r.f + 2 against the wall, never in a kept column (ways in, stairs, shafts),
  only where the cells above, below and beyond it are air (so nothing else on its rim fights the fall) and the stone
  round the shaft's cell is whole on every side but the room's.
- **Decor only, no network**: nothing reads its stress; the shaft ends in stone. Placed by id like the Foundry's other
  mods' blocks, skipped when Create is absent; not through a decor-palette role, since it is one fixed block pair.

## The Keeper's Hall goes cold (#1893)

- **Block states, no particles, no text** (`foundry/KeepersHallCools`, started from `FoundryKeeperEntity.die`). Over a
  minute from the fall, in four steps each heard once from the hall's middle: at 4 s the campfires under the quench
  basins go out (`lit=false`); at 15 s every molten source in the hall (channel and casting pits) crusts to magma, so the
  ladles have nothing to pour into and stop; at 30 s the ladles and bell moulds set (`cold=true`); at 60 s the magma goes
  to blackstone, so the open pits stop burning feet. The step times are `KeepersHallCools.Step`.
- **`cold` is a state on the existing ladle and mould, not new blocks** (`FoundryWorks.COLD`): light 0 when cold, a
  cold ladle never pours (`FoundryWorksEntity.pours`), and its renderer draws the metal part set, unlit, with no stream.
  No new art: `working_blocks.py` gained a general `Works.cold` face swap (here molten → the kit's own `bronze`, the
  box's full-bright data dropped), which writes `<block>_cold` models and the `cold=` blockstate keys.
- **What stays lit**: lanterns, vents and the bell jacks. The hall must stay readable to walk and loot; only the forge's
  heat goes.
- **Restart-safe and once only**: the steps run on the overworld clock in memory; a server stopped part way finishes them
  all on its next start (the Keeper's flag without the hall's `foundry/keepers_hall_cold`). The `keeper_fallen` demo
  state starts the same cooling, for a client check.
- **Left to the soundtrack session**: the music director's Keeper cue following the cold hall (FoundryMusic).

## World boards seen by others: watchers come and go (#1874)

- **A watcher who walks off or changes world loses the board and gets it back on return** (`ui/board/BoardRelay`). The
  server drops a watcher past `LOST` (24 + 8 blocks, so the edge doesn't flicker) or in another dimension, sends them
  the board's fold, and shows it whole again (`Seen`) once they are back within 24. Before this a watcher who left and
  came back never saw it again, and one who walked off kept a stale board standing after its owner folded it.
- **Logging out or changing dimension also forgets what that player watched**, so a quick relog is shown the boards
  around afresh.
- **Boards with more than 160 things still pass their reader's place on**: others hold the first 160 (`MOST_ENTRIES`),
  so a card past them is sent as nothing pointed at and the search's keeps are cut to those 160, instead of the
  board's search, scroll and slip not being passed on at all.

## One piece view for structure rewrites and motifs (#1869)

- **One hook, stages in order.** Exile Core's `world/structure/PieceStages` is the single `processBlockInfos` hook
  (`StructureRewriteMixin`); the structure rewrites (order 900) and Exile Wilderness's motifs (order 1000, registered
  from `StructureMotifs.register`) run as `PieceStage`s over one `PieceView`. Wilderness's own `StructureMotifsMixin`
  is gone. Another mod's hook on the same return now sees the piece after both, not between them.
- **Each stage sees the piece as the last one left it.** `PieceView.settle()` folds a stage's writes in exactly as
  the old rewritten list did (template facing, entity data by the rewrite's rules, void cells appended), so motifs
  read the same blocks as before; `discard()` drops a failed stage's writes, as the old hooks returned their input.
  `at()` reads the block as the stage found it (motifs), `world()`/`worldAt()` include the stage's own writes (rules).
- **One wood lookup, two readings.** `WoodPieces` owns both: `find` (stems, longest first) for motifs, and `woodOf`
  (the family ending, `stripped_` dropped) moved from `Rule` for `{wood}`. `Rule` was not switched to stems: stems
  would count `stone_bricks` as wood `stone` and `bamboo_mosaic` as `bamboo`, changing which stumps buildings get.
- **Station rules stay rewrites, not a motif.** The issue's optional "station rules as one more motif" is left: they
  are data-driven (`exile/structure_rewrites`), need void-filling stamps and keep loot, which motifs don't do.

## Sunken Foundry canon (#1892)

2026-12-08. The Foundry's lore disagreed with itself across the docs, the encyclopedia, the lang and comments. Each
fact is now settled once, in [docs/lore/foundry.md](../lore/foundry.md) § Canon, and the rest point there. Calls,
each with what settled it:

1. **The Descent opens onto the Undergarden** (built: `foundry/Below`, #1573, `docs/globe.md` § The poles). The
   order's furnaces go on through the Undergarden's floor to the Nether forges. Encyclopedia, worldgen, history and
   the Descent Gate's art note now say so; the Archivist already did. Ledger rows that say "Nether, through the
   Descent" stay: it is still the road, one layer further.
2. **Sunk on purpose by the order** (built: the letter `foundry_sinking`, "We sank the Foundry ourselves"; the story
   proposal; worldgen's lore table). Built on the surface (the masters watched the Starfall from its roof,
   `record_starfall`), sunk over the Sixty Years as the furnaces were cut down. The Archivist's line "The Foundry went
   down with the first Starfall" is changed (lang, held for landing by the caller).
3. **Sealed one season** (built: `FoundingRecord` puts the seal in the winter of year 60 and the Wake on the 1st of
   Thaw, year 61). The halls' decay is the Sixty Years of the order abandoning levels as it went deeper; no dressing
   changes.
4. **The Archivist is chained in the Archive's cell block** (built: `FoundryArchive`, his lang lines). The
   encyclopedia's "stands cursed at the door" is gone.
5. **The Keeper is grey cast iron with copper** (built: the #2045 caster model, spawn egg `0x5d6066`/`0xb87333`).
   Ember is its heat only. The encyclopedia's "rust-red automaton" is gone.
6. **Sea lanterns as Resonance** break the worldgen rule "never on vanilla light sources". The rule stands; the deep's
   vents (`FoundryBuilder` deep style) and the Descent chamber (`LabyrinthRooms.descentChamber`) need a lit Resonance
   block of their own. *Agent default* (nothing built settles which block): a lit counterpart of the depleted
   Resonance crystal; left as a follow-up, not code-changed here (no builds).
7. **Act: no contradiction.** The Archive and the Keeper's Hall are reached before the Keeper (Act 1 loot,
   `FoundryLoot`), the Keeper is fought in Act 4, and the bell-foundry look is the place's own. Recorded in the canon.

No call here needed Ian: every one but 6's block choice was settled by something built.

## Create: SchematicChecker ships with its whitelist notice off, whitelist kept (#1812)

`pack/config/CSC/config.toml` is the file CSC 3.30.63 generates, shipped whole with `core.ShowWhitelistModeNotice =
false` and its two per-install lines left out (`UUID` and `online.reportToken`; CSC writes them on first start, so no
two installs share a credential). Shipped whole rather than partial because CSC fills missing keys by appending them,
which would put a missing `[core]` key in the last table; `ConfigVersion` matches the jar, so it is not archived. On a
CSC update the version changes, CSC archives the file and migrates its values (`writeMigratedConfigValues`), so the
notice stays off; refresh this file from the new default then.

**Agent default: whitelist mode stays on with CSC's own list.** On a multiplayer pack the schematicannon is the known
exploit route, and the list is what keeps a crafted schematic from carrying block data. The pack's Create add-ons
outside the list (Create Connected, Enchantment Industry, Big Cannons, Bits 'n' Bobs, Dragons Plus and others) print
from a schematic without their block data, as plain blocks; Create's own, Diesel Generators, Create Addition,
Copycats and Aeronautics keep theirs. A mod is added to `WhiteListModList` when a player meets a schematic that prints
wrong because of it, not ahead of time.

**Ian's call, not changed:** `online.report = true` (CSC's default) uploads schematics it flags as cheating,
unreadable or whitelist-filtered to the mod author's server (`reportEndpoint`). Cloud rule updates
(`enableAutoUpdate`) are already off. Shipped as the default; set `report = false` here if uploads are unwanted.

## Kaplan's parts: per-layer hoops, scripted sheds, a burning slab (#2067)

The Parts table in docs/bosses/23-kaplan.md left four readings open; `boss/kaplan/KaplanParts` settles them as agent
defaults (keep, verb named):

- **"×0.5 while a hoop holds" is per layer.** Each clamp layer (base, middle, cap) has its own hoop; breaking that hoop
  bares only the earth it banded to full damage. Verb: *unband* a slab. A whole-clamp reading would make two hoops
  pointless once one is down.
- **The phase sheds are quiet.** Phase 3 drops the cap and middle, phase 4 the base, and their hoops go with them
  without a slab, sound or (later) billet: the Fall that ends the phase is the moment, and a free billet per shed
  layer would reward nothing. A hoop only pays out when it is broken by blows.
- **The slab burns players, it does not strike them.** The table gives the slab's key cut (50% within 3) and "burning
  100 ticks" but no blow: players under the marked 5 x 5 are set alight for 100 ticks after a 1 s fall, with no
  lingering patch. A lasting burning patch waits for the Cage Throw's coals, which can share it.
- **The fire is banked at ×0.5 until phase 4**, like the earth it sits in, then ×2 as the table says; the axe head
  takes no damage and clangs (the Unbowed spark).

## Forms get their own spread; the beast is a great wolf for now (#1110)

- **A Forms spread in the Skills chapter**, after Skills, shown only while the player is in a form (the view carries a
  form's skill only then, `Forms.visible`). Form skills leave the Skills list. Left page: each held form with level,
  how it trains and its bonuses; right page: the chosen form's perks. One click chooses, a second opens the full page.
  No `Skill.Area.FORMS`: a filter on `FormTable.ofSkill` (the `form` flag on `LedgerView.SkillPage`) does it without
  touching every switch over the areas.
- **The beast shape is drawn as vanilla's wolf, angry, at 1.6x**, in place of the player model, for everyone who can
  see them (`BeastSync` sends who is in beast shape; `forms/client/BeastLook`). It's a stand-in until the beast gets
  its own drawn GeckoLib model (creature remodels), which needs art. The vampire's pale-skin layer waits for the same.

## Small holes settled (#1368)

- **The enchanting table's place in other mods' recipes is the Arcana bench** (Apotheosis's augmenting and reforging
  tables, the Library, the Blaze Enchanter); chipped and damaged anvils are the Anvil; the IE hammer in the survey
  tools is any forming hammer (`ingredient_swaps/holes.json`).
- **The arcane kitchen's dishes that asked for Iron's cut elixirs take an Exile draught (Evasion Latte) or flask
  (Cleric's Heart, pumpkin juice and soup)**, any of them, as Goety's brew already does. Iron's cauldron and Create
  spout recipes that pour or bottle the cut elixirs are removed.
- **Mana tea is switched off**: mana berries have no source (Botania is in, but createcafe's mana-infusion recipe for
  them fails at boot). Lili's floating debris pool no longer rolls diamond horse armour (the pool never spawns anyway).
- **The bee staff stays**: it fires a pheromone bolt that sets nearby bees on what it hits. That is bee-herding, a verb
  no Tinkers build has, so rule 6 doesn't cut it. If Ian wants it as a prefab instead, that's the gear family's call.
- **A named ledger row under a cut or hidden wildcard is a deliberate exception** (the named row wins). The groups the
  issue listed (fan-dyeing catalysts, copycats, flagstone paths, knives) are already settled.

## Ranged and cast weapons keep their own use poses (#1813)

- **Only melee weapons get Better Combat swings.** Better Combat animates attacks, not use: a bow, crossbow, sling,
  gun, wand or focus is held and used, so it keeps the pose its item already has (Tinkers' bow and crossbow draw, the
  sling's raised-arm `UseAnim.SPEAR` in `SlingingModifier`, the guns' and spell mods' own aim and cast poses). No
  playerAnimator work is planned for them. If Ian wants bespoke draw, throw or cast animations, that is a new piece of
  art work, not a gap in this one.
- **`tools/progression/check_weapon_animations.py` reads the repo's Tinkers tags as well as the content index**, so a
  prefab added since the last index build is checked. A tool tagged ranged or harvest and not `melee/primary` or
  `melee/sword` (the prefab bows, crossbows, pickaxes, shovels, hoes and the deathworm gauntlets) is not held to a
  swing.
- **A prefab swings as its Tinkers base does** (`gen_iceandfire_prefabs.py` SWINGS): the cleaver-based troll column and
  trunk take the claymore, the javelin-based sea serpent tide trident the spear, as Tinkers' own cleaver and javelin do.

## Other mods' names: shown as the character, typed as either (#1799)

- **What a mod only shows, names the character.** NeoVitae's bindings (the binding is still matched by account id,
  so its name follows whichever character holds it), Botania's relic line, Jade's owner line and Monster Expansion's
  party and quest chat now read the chosen name. Jade falls back to the account's last known name for an owner who is
  offline: the server only knows online accounts' characters.
- **What a mod compares by a name a player types, matches either name.** A Supplementaries present, a Create Mobile
  Packages address and an Immersive Engineering turret list accept the character's name as well as the account's, so
  neither old saves nor players who type the account break. What those mods write down for themselves (a present's
  sender, a turret's owner) stays the account's, because they compare it later.
- **A grave's skull shows the face, not the look's boxes** (horns, ears): written off as a skull's limit for now;
  drawing the boxes needs a renderer of its own (follow-up issue if wanted).

## Tooltip lines at most 150 characters; bestiary behaviour is the tell and the answer (#1807)

Ian, 2026-12-02: "Tooltips are too verbose". A modifier's or item's description, a tooltip line and a bestiary
behaviour (whose whole text is the hover on the Ledger's three-line Habits box) are at most 150 characters, checked by
`tools/lang/tip_length.py` for every pack mod's lang and by `artefacts.py --check` for born traits. Agent default: a
boss's behaviour keeps only its tell and its answer (what warns, what to do, how it opens up); the full fight stays in
`docs/bosses/` and is learnt by fighting. Lore lines are not tooltips and keep their length. Lines already long elsewhere
(33 bestiary behaviours in Exile Core and Exile Legends) are listed in `tip_length_known.json` until shortened.

## Recommended levels: rings follow the act bands, dimensions read their mob band (#1825)

Agent default (rule 10), changeable in one table:

1. **Each ring's recommended band is the act bands of the acts it holds** (`Scaling.ACT_BANDS`; ring acts from
   `tools/globe/js/rings.js`): Wake (Act 0) 1 to 50, Settling (1-2) 50 to 200, Frontier (3-4) 200 to 360, Hardlands (5-6)
   360 to 550, Outlands (7-9) 550 to 850, past the last ring (10) 850 to 999. The first guesses (1-60, 60-180, 180-350,
   350-550, 550-800, 800-999) sat off the act scale the dimensions and structures use, so the Nether (Act 4, 280 to 360)
   and the Frontier disagreed at their edges. Overworld mob levels follow the rings (`mob_levels/rings.json`, regenerated
   by `tools/progression/gen_place_bands.py`), so what lives in a ring fits its band by construction.
2. **A dimension's recommended band is its mob band** (`exile_core/exile/mob_levels/places.json`, by its ledger act), not
   a second table. The Welkin reads the ring under it. `/exile_wilderness places` in a dimension with no regions now
   names that band.
3. **The world-map viewer (`tools/globe`) shows each region's band**: a Levels column in the Regions list and a
   Recommended row in the readout.

## Mineshafts and ruins need no new Acts 0-1 node (#1372)

#1372 asked for hidden optional nodes for YUNG's mineshafts and Create LTAB's ruins. Both are already found by
`location` on ids checked against the jars: Act 1's required `delve` (any of `#bettermineshafts:better_mineshafts` or
YUNG's four dungeons) and Landfall's hidden `ruins` (the fifteen `create_ltab` ruins). A second, hidden mineshaft node
beside a required one would record the same step twice (rule 1), so none is added. The Discord Heart node still waits
on #13: no Discord Heart block or item is registered yet.

## A bare potion in loot becomes a water bottle (#1466)

A loot entry naming `minecraft:potion`, `splash_potion` or `lingering_potion` with no `set_potion` gives an item with
no contents, which reads "Uncraftable Potion": a hole. The structure-loot rules (`gen_loot.py`) now give it
`set_potion` water, the one potion vanilla's rules let loot keep. Underground Bunkers' supply table was the case
found; other tables pick it up at their next `structure_loot.py` rebuild.

## A cavern lot is refused under a low roof, not dug into it (#2829)

Growth places a building in a cavern town only where the chamber's roof clears its whole height (`Sites.origin`, each
column's roof read up from its floor by `LiveGround`); it never plans the builders to cut the roof. Cutting would open
the chamber's ceiling over every house (cave-ins, light, the look of the hall) and would need new rules for how far up
they may dig; refusing costs only a lot (growth counts it as a failed placement and tries another
building later), and the town's cut rooms (`CavernRooms.grow`) still give it beds. Levelling on a cavern lot reads the chamber floor too, so a pit in the floor is filled from its
bottom and nothing over the building's top is cut. A building raised before this, standing into the roof, keeps what
its own steps cut.

## The Sealed Gate's frames are locked per gate; the Wither holds the lock until a guardian exists (#1543)

The End portal's frames had no lock at all: the ledger rows named Exile Frontier's hook ("frames take eyes only after
the Wither"), but no code refused an eye, so a Sealed Gate opened the End at Act 4. `SealedGateLock` (Exile Frontier)
now refuses an eye pressed into an empty frame, with the lock's "no" cue, while the gate is sealed. It is built to Ian's
2026-11-29 call, "the guardian is the lock, not a world flag": a creature in the entity tag
`#exile_frontier:sealed_gate_guardians` that dies inside a gate breaks that gate's seal only (a Commons world flag keyed
by the gate's start chunk). The tag is empty because no guardian is built, and an empty lock would be a hole, so until a
guardian is named every frame waits for the Act 7 boss (`killed/minecraft:wither`), the hook the ledger already named.
Naming the guardian in the tag switches every gate to its own lock with no code change. Who the guardian is stays
Ian's call: the 2026-12-05 roster (`docs/bosses/ages.md`) has one boss per age and no gate guardian.

## Hot metal: a dropped piece quenches as its thrower's; tongs and burns wait for Ian (#300)

A hot piece thrown into a quench bath (`ForgeTable.quenchAt`: water, a cauldron, forge oil) is quenched there
(`forge/HotMetal`). If the one who threw it is still on the server, it is their quench (`ForgeEvents.quench`: temper
by heat, Smithing's temper and crack rules, XP), so throwing is a way to quench, not a way round the skill; a piece
nobody threw, or whose thrower has left, only cools and keeps its temper (soft until a smith quenches it). Hot metal
also shows its heat: the anvil washes the metal's pixels in the smith's heat colours (dull red at 550 °C through cherry
and orange to yellow-white), and a hot stack glows the same colour in its slot (`forge/client/HeatGlow`), icon before
words. Burns from holding hot metal bare-handed and the tongs that prevent them are not built. The forge heats a piece
in the hand at the fire, so burns without tongs would punish the main loop, and tongs are a new Act 0 tool. Whether to
add them (one item, `#exile_tinkers:tongs`, worn in the off hand; burns above 550 °C without them) is Ian's call.

## Hidden results craft nowhere (#615)

Hook 7 of the decor family is in: `StationAssignments.allows` refuses any recipe whose result is in
`#c:hidden_from_recipe_viewers` (`CutItems`: cut, hidden or merged rows), at every station and in your own grid, since
the stump, the recipe rack, the Ledger's fill and vanilla's crafting menus all ask it. So Macaw's oak and stripped-oak
recipes kept live as Every Compat's templates give nothing when their shape is laid blind, and the templates stay in
the data for Every Compat to copy. A hidden item that must still craft goes in `#exile_core:crafts_while_hidden`
(empty; no file until a row needs it). Machines that craft by their own code (Create's mechanical crafter, AE2's
pattern providers) do not ask `allows` and are not covered.

## The Keeper's Hall goes quiet when the Keeper falls (#2832)

- **Silence, not a new cue.** Once `boss/foundry_keeper` is set, the Keeper's Hall's Place layer holds
  `ExileMusic.SILENCE` instead of S05 (`FoundryMusic.Floor.COLD_HALL`). The issue allowed "a quiet/cold cue (or
  silence)"; silence needs no new track, and S05 is written as "a great working hall waiting for its master", which is
  wrong once its master is dead. A composed cold cue (an S05 variant) stays Ian's call; if he wants one, it replaces the
  silence by giving `COLD_HALL` a track id.
- **From the fall, not from `foundry/keepers_hall_cold`.** The cooling starts at the fall and its four steps are each
  heard once (`KeepersHallCools.Step`); B06's hard cut lands in quiet and those sounds carry the minute. Waiting for the
  cold flag would bring S05 back for that minute and then cut it.
- **`SILENCE` is a general director track** (Exile Core `MusicDirector`): held like any track on its layer, it fades out
  what plays under it, starts nothing, and keeps vanilla's music off while held; popping it leaves the layer's breath as
  usual. Any place that should go quiet can push it.
- **Bell-metal face for the cold works**: not done; the cold ladles and moulds keep the kit's `bronze`. Optional polish,
  left to the sprite pass.

## Story structures inside the border, held to their rings (#158)

- **The border check is answered off-game.** `tools/worldgen/structure_spread.json` counts each story structure's
  placement attempts inside the disc: ancient cities about 856, trial chambers 426, vanilla monuments 481 and YUNG's
  197, woodland mansions 75, Mowzie's Monastery and Umvuthana Grove 789 each, Wrought Chamber 2,190; every one is
  thinned on the ball, none converted, and no required biome is missing from the rings. Strongholds are switched off
  and the Sealed Gate, a landmark placed in code, carries the End portal. Cataclysm is not in the pack, so its Acropolis
  and Sunken City need nothing.
- **Ocean and cave structures get a minimum ring** (`rings/structures.json`, RingStructures, #618), since the biome
  ring filter lets oceans and caves through: `minecraft:ancient_city` Hardlands (Act 6), `minecraft:monument` and
  `betteroceanmonuments:ocean_monument` Hardlands (Act 5, the Elder Guardian's act in bosses.csv), and
  `minecraft:trial_chambers` Frontier (Act 3, its ledger act; ominous vaults stay Act 5 by loot). Mansions and
  Mowzie's lairs stand on land biomes, so the rings already hold them. The vanilla ledger's monument row moves from
  Act 3 to Act 5 to agree with bosses.csv and the Elder Guardian.
- **The YUNG's jars stay until the tour.** Better Witch Huts and Better Desert Temples are switched off by data, but
  their ledger rows hold the jars until the Hedge House and Reliquary pass the look tour, so they are kept as the
  fallback until then.

## Keep-state: settings ride the mod's own copy tool (#207)

- **Contents that spill are not lost, so the spilling block is exempt.** A third-party block whose breaking spills
  every stack it holds (AE2's drives, interfaces and pattern providers; Create's depots, basins and vaults; Tinkers'
  casting tables, melter and alloyer) is listed as exempt in `exile/keeps_state/pack.json`, the same reading the
  Apotheosis tables and Iron's scroll forge got. Copying the whole save onto the item as well would dupe those stacks.
- **Configuration travels by the mod's own copy verb.** AE2's filters, priority and modes go with the Memory Card, and
  Create's scroll values and filters with the Clipboard; both are kept in the pack. That is one verb each mod already
  teaches, so no item-borne settings are added on top. Custom names already ride AE2's drops.
- **Creative only where the mod already keeps state in survival.** Create's toolbox and clipboard and Tinkers' tanks
  and seared lantern are listed with `drops_itself`, so creative breaking drops them too; a Tinkers tank leaves its
  link to a smeltery behind (`masterOffset`, `masterBlock`). Sophisticated Backpacks is exempt: the placed backpack is
  its own stack, its loot and sneak pick-up already return it whole, and the table's creative copy would be a bare
  item.
- **Two real losses stay open** as their own follow-ups: the Tinkers smeltery and foundry controllers lose their
  molten tank and melting slots, and Create's fluid tanks lose their fluid. Each needs code (a structure-free load, a
  per-block share of a connected tank), not a table row.

## Kaplan, the Wither and the Dragon in the boss-fight wipe rule (#2078)

Ian's rule (#2078, 2026-12-03): respawn waits in a boss fight, and a wipe despawns the boss. Three bosses were left
out because a despawn would strand them. Defaults taken:

1. **Kaplan joins, and a wipe resets him instead of despawning him.** Nothing places a new Kaplan (his seven-day
   return is not built, and the boss call only wakes one already kneeling within 256 blocks), so a despawn would leave
   the Core with no boss. A new tag, `#exile_core:boss_fights_reset`, marks a listed boss that answers a wipe with its
   own reset: the fight ends and its waits lift, but the boss stays. Kaplan's reset already exists: with nobody on the
   fight floor for 30 s he kneels again, healed to his phase's top, and the Span's bays are restored. So players get
   the respawn waits in his fight, and a wipe leaves the keep whole and him there to try again.
2. **The Wither stays out.** Its summon costs three wither skeleton skulls; a despawn on a wipe would burn them, and
   Wither: Reincarnated owns the fight (docs/bosses/10-wither.md). Revisit with its rework.
3. **The Ender Dragon stays out.** Its plan (docs/bosses/11-ender-dragon.md) answers a wipe with its own reset
   (re-coils, heals, rebuilds the arena), and vanilla would make a new dragon anyway; until that rework lands, a
   despawn adds nothing. When the rework is built it can join through `boss_fights_reset`, as Kaplan does.

## Turned away at the market, and the raid remembered (#1905)

- **"Refused at the market" is a thin market day.** Townsfolk buy their wants at the town's market each day (Commons
  `TownWants.use`); needs are covered by the town when they can't pay, so only wants can be refused. Someone who had
  wants and got under a third of them (`FolkRules.REFUSED_BELOW`), priced out or the stalls empty, takes a
  `refused_market` memory (-4, fades in 4 days), read in Legends' daily step. No new refusal glue in Commons.
- **A raid is remembered by the whole town when it ends**, however it ends (leader slain, escaped, band faded): `raid`
  at -6, fading over 10 days, from `RaidManager.finish`.

## What burns where, and sinks as water (#2187)

- **Sinks:** `exile_core:water_sources` holds Macaw's kitchen sinks (its own tag and each wood's sink, all optional);
  the workshop scanner reads a block in it as `@water`. Handcrafted has no sink block in this version, so nothing of
  it joins; a mod's sink joins by the tag alone.
- **Flames drown in water, not in the Deep's air.** A light in `exile_core:drowning_lights` (vanilla torches and
  lanterns) set waterlogged or in water fizzes out and stays in the hand, with the wet mark and a sea lantern's ghost
  (`world/DrowningLights`). The Deep is water, so this is the Deep's rule too; a sealed room at depth (the diving
  bell road) keeps a flame lit, since building the air pocket is that road's point. `exile_core:wet_lights` (sea
  lantern, glowstone, shroomlight, ambrosium torches) names the answers and is never drowned. No biome torches.

## Mushroom kin by depth, weather-keyed spawns, roosts that wake (#2184)

- **The Foxfire Hollows split by the spore air.** The mushroom kin moved from the retired mushroom fields (and the
  sporeling from swamps) to `#c:is_mushroom`, held by height with Exile Core spawn rules
  (`exile_wilderness/exile/spawn_rules/foxfire_hollows.json`): the sporeling and the mushroom-fields enderman in the
  upper hollows from y -24 up (Act 2), the bunfungus, mungus and flukeshroom in the spore air below it (Act 3), so the
  harder kin sit where the respirator is needed. The flukeshroom was not in the issue; the new check found it.
- **Spawn rules** (`data/<ns>/exile/spawn_rules/`, `world/SpawnRules`) hold a mob's natural spawns inside named biomes
  to a height band and a weather (clear, rain, thunder, sandstorm, snowstorm, by `Sky`); outside those biomes the mod's
  own spawns are untouched, and eggs, spawners and commands are never held.
- **Gusters come out only in a desert sandstorm.** The first weather key. "Drowned ashore in rain" is not built:
  vanilla's drowned spawn only with water under them, so it needs a land spawn of its own; Gale-riders and the
  sand-swimmer take the key when they are built.
- **Roosts are every cave biome.** `#exile_core:roosts` is `#c:is_cave` plus the Guano Caves (optional until #1669),
  so the lesson reaches Acts 1-3 caves now. A block broken or a light set within 6 blocks of a hanging bat wakes every
  bat within 10 for a minute: they swoop at the nearest player and bite for half a heart at most once a second
  (`world/Roosts`). Outside the roost biomes bats stay harmless; nothing bites on Peaceful.

## Dialogue tags on the sheet and the Self page (#2116)

- **A tag is drawn as the picture of the pick that gave it** (the species' head, the background's or origin's icon, the
  boon's or flaw's), in a row; its name and that pick show on hover (icons before words). No new art: a tag sprite can
  come later. Sheet order decides which pick a shared tag shows (species, then class group, background, origin, boon,
  flaw), so Stranger on a Kobold shows the Kobold's head (`DialogueTags.Tag.givenBy`).
- **The table travels with the creation view** (`CreationView.tags`), so the sheet works the draft's tags out as it
  changes, on a dedicated server too; the Self page gets the awake character's from the server (`CharacterTags.shown`).

## Cloak cut on the creation sheet (#2151)

- **The cut is a fifth field of `Garment`** ("" or `cape` for the plain cape), so a background's `clothes.json` can
  start one in a cut too; `Wardrobe.stack` sets `exile_core:cloak_cut`, so the figure and the sleeper wear it alike.
  The cut row draws each cut as the shape its cloth hangs in, in the cloak's colour. **Roll clothes** rolls a cut too.

## Precision on the other screens (#2142)

- **The trial screen stays exact.** `/exile trial` is the balance bench, read against the fight JSON it copies for an
  assistant; rounding it would make the two disagree.
- **The Bestiary rounds a creature's health, armour and blow as well as its drop chances**, as the look-at panel rounds
  health and armour: one rule for a creature's figures wherever they show. Its size caption stays as written.
- **Pictures stay pictures.** Hearts, armour icons and progress bars on the look-at panel are drawn, not written; a Jade
  progress bar's own label stays as Jade writes it (its figure isn't reachable through Jade's API).

## Live bait and earthworms (#2188)

- **The earthworm is Fish of Thieves' (rule 1).** The pack already had `fishofthieves:earthworms` dug from dirt and
  grass and baiting Tide, so no `exile_core:earthworm` was added: the same item also drops (30%) from grass, dirt,
  coarse or rooted dirt and farmland dug while it rains there (`loot_modifiers/earthworms_after_rain`, weather by
  `Sky`), is the Alchemy earthworm in place of wheat seeds, and is a sure compost layer (chance 1.0). A heat-giving
  compost heap waits for #2421.
- **Live bait is data by critter** (`data/<ns>/exile/bait/`, `fishing/CritterBait`): an `entity` entry baits that
  critter in Exile Core's net (one item for every critter), an `item` entry a critter that is an item (Bok's lava moth
  in its fireproof net, earthworms, the glowworm, the lanternfish boss lure). Levels: firefly +1 bite +1 luck, cricket
  and grasshopper +2 bite, dragonfly +1 bite, lava moth +1/+1 and lavaproof. A spent netted critter gives its net back;
  the lava moth its fireproof net.
- **Water kind is lava or not.** Only a lavaproof bait works on a hook in lava; any other critter bait burns there and
  its speed and luck come off (Tide FORK.md change 15). Tide's own baits are unchanged in every medium.
- **The Ledger's Fishing page lists every bait** (Tide's and the live ones) one click from the Waters header: icon,
  bite and luck as figures, a mark when it works in lava, the words on hover.

## Rough opal from the petrified heart (#2063)

- **The heart's 0.5 is split 0.35 nodule, 0.15 rough opal**, each row rolled on its own as every specimen row is, so a
  heart now and then gives both (about one in twenty). The opal's first find pays 60 Mining XP, the nodule's 30: it is
  the rarer and the Act 7 gem's only rough.
- **Rough opal is a specimen block like the others** (`rockhound/Specimens.IDS`), drawn as wood opal: petrified grain
  threaded with milky seams and flecks of play of colour (`tools/textures/specimens.py`, block-texture rules, not the
  item sprite guide, since a specimen is a placed lump). It is decor, sits on the specimen tray and in storage, and is
  the Lapidary opal page's find.

## Toll posts count packs, mounts and carts (#1940)

- **One rule for every load.** A toll post prices what a player brings through the same way wherever it is carried:
  loose in the inventory, one level into a backpack, shulker-like box or bundle (an item handler, else its container
  or bundle contents), and in what they ride, lead or draw: a chested mount, a chest boat or minecart, an Astikor cart,
  the stores of a contraption they ride. Same share, same price. Read by Exile Core `storage/Carried` and
  `PackAnimals.hauled`, so other systems can count "what someone has with them" the same way.
- **One level deep, not recursive.** A box inside a backpack is counted as a box; its contents are not opened. Deeper
  nesting is rare and costly to walk every few ticks at every post.

## Price slips are paper, copied at the stall (#2125)

- **A slip is a sheet of vanilla paper with Core's `exile_core:price_slip` component**, named for its town, so no new
  item or sprite. The component lives in Core so the Ledger can read it; Commons fills it.
- **Copied with a book and quill used on a market stall**, which takes one plain paper from the pack: paper alone
  can't be the trigger, since paper is a commodity the stall buys. The market board (#2123) will call the same
  `economy/PriceSlips.copy` when it stands.
- **The Plan page reads only slips carried on the person** (and one level into packs), not those in a cart: the page
  draws on the client, which sees only the player's own inventory. A town's newest slip stands for it; goods are
  ordered by the widest gap between the dearest and the cheapest town.

## Cave and sky fishing waters (#2189)

- **Two new waters in `FishingRules.Water`: cave at Fishing 10 (Act 2) and sky at Fishing 20 (Act 3).** Cave is
  Ian's card (2026-12-04). Sky sits a skill step past the Welkin's Act 2 opening, so reaching the islands is the first
  gate and the rod the second. XP climbs with them (river 4, cave 6, sky 7, sea 8).
- **The sky's fish are four of Tide's underground fish moved there, not shared.** A fish's water is the hardest of its
  tags, so a fish in both cave and sky would need Fishing 20 in a cave too. Windbass (a trial-chamber rarity), the
  luminescent jellyfish (it drifts like the skyjelly), the gilded minnow and the lapis lanternfish leave the caves and
  bite only in water on `#exile_wilderness:sky_isles` in the Welkin. The cave keeps the other 16, so no new species
  and no new art. The list is `tools/fishing/frontier_waters.json` "sky".
- **The sky crate is Tide's fresh-water crate at Act 2 plus the islands' crops** (cloudcotton boll and seeds, sunmelon
  slice and seeds). A crate is not a fish, so Fishing 20 doesn't gate it.
- **The fish reagents name Tide's fish first and keep the stand-ins after them.** The blind cave fish eye takes the cave
  crawler or dripstone darter, eel slime the cave eel, lava eel fire oil the magma mackerel or ember koi. Keeping the
  vanilla items means no brew is lost when Tide is absent.

## A heat sheet needs a heat to read (#2166)

- **`HeatSheet` draws a model's `_heat.png` only when its GeoModel is a `BossGeoRenderer.GlowStrength`.** Before,
  a model with no GlowStrength drew its sheet at full, so a boss baked with the `heat` finish would show white-hot
  iron through the whole fight. Now that boss shows cold metal until its model reads a heat. The Foundry Keeper, the
  only model with a sheet today, is a GlowStrength, so it looks the same.
- **The Cannon Walker, the Concord Engine and the Drill Abbot need no bake now.** The Crane Foreman and the Iron
  Harrier replaced the Walker and the Abbot (Ian's cards, 2026-12-03), and the Concord Engine waits on its re-plan
  (#2074). None of the three has an entity or renderer in code, so none is drawn. Whoever wires one bakes it then
  (`bosses.py` writes its `_heat.png`), and by the rule above it gets a GlowStrength or shows no heat.

## The Splinter Matriarch keeps to her pounce's reach (#2085)

- **A wall or ceiling perch counts only 4 to 14 blocks from her target's eyes, her pounce's reach**
  (`SurfaceCrawl.findPerch` takes the reach, `MatriarchWalls` passes `MatriarchStrikes.POUNCE_MIN/MAX`). On open
  ground a far corner post is no perch, so she fights from the floor. If her target leaves that reach while she
  clings, she looks for a new perch, and with none in reach she lets go and fights from the floor. The far-post dwell
  is gone without closing her off the walls in a real hollow.
- **The trailer stages her in a walled stand-in for her hollow** (`tools/lens/make_boss_trailer.py` stop 2): the
  floor is 31 blocks across, walled in calcite 14 high, and she is summoned at its centre. Her web's rays from the
  centre (16 blocks) meet the walls, the diagonals' posts stand on the floor, and her perches are close. Her own
  hollow (#2049) has no placeable structure yet, so the shoot builds this stand-in.

## Conlang coining: short words stay short before they keep their family (#2197)

- **A stuck short word drops its family's opening syllable before it grows a syllable** (`tools/conlang/words.py`
  `COIN_BANDS`). Pronouns and other closed-class words share a family root (`to-` for Hesk's pronouns and conjunctions), so in a
  small palette the root plus a coda ran out at once and each grew to two or three syllables. Now a stuck word tries,
  16 times each: its own length with the root, its own length without it, its own length in the closed shape (every
  syllable onset + vowel + coda), and only then one syllable more. Over the Studio's four palettes the short words'
  mean length fell from 3.5 to 2.7 letters (longest 7 to 5), and nothing needs the Studio's old longer-lemma fallback.
  Words already coined keep their forms: a list's `[coined]` section holds them.

## Alchemy scheme: the whole map stays, crowded icons give way to dots (#2109)

- **Default taken for Ian's open choice** (follow the bottle, a zoom key, or keep the whole map): keep the whole map
  and no new key, but no icon is ever hidden under another. Nearest the bottle first (the effect being steered for
  before all), each known effect gets its 16 px icon unless an icon already placed sits within 13 px; the ones crowded
  out show as ink dots on a speck of paper (`SchemeOverlay.icons`). The overview stays, the icons where you are working
  all read, and nothing costs a press. A follow-the-bottle view would need the baked sheet and its fog re-cut around a
  moving centre; it stays open as a later step if dots prove too little in play.

## Drained water: lakes never stand as walls over lower water; shores take their water's climate (#2218)

- **A lake beside lower planned water gets a levee of local ground** (`Carve.stepDown`): where a lake's still water
  meets a column whose planned water is lower (another lake, or a stream reach below), the open side is filled with
  ground down to the lower water, in whichever order the two chunks are carved. Streams keep stepping down by spills
  and falls; only still lake water is walled. An outlet stream a block below its lake is dammed at the top block, not
  spilled: with finite water a running lake edge would drain the lake.
- **Within two blocks of planned water a cactus stays only if the water's biome is dry, a snow layer only if it is
  cold enough to snow at the water** (`Shores.tidy`, read at the nearest water column's surface). Unconfirmed which
  pass put them on Ian's swamp shore; this removes them whatever placed them.

## No monster spawners in structures; Apothic Spawners dropped (Ian, 2026-12-08)

Ian: "get rid of all mob spawners in all structures (the specifically vanilla ones), and related content (apothic,
maybe?)".

- **World generation never places a `minecraft:spawner`**, in any structure or feature from any mod (YUNG's and
  Trek's dungeons, mineshafts, Nether fortresses, the stronghold's portal room, modded towers): every block placed
  during generation passes `WorldGenRegion#setBlock`, where `world/NeverGenerates` (`mixin/world/NeverGeneratesMixin`)
  turns a block in `#exile_core:never_generates` into air. Not the structure rewrites: YUNG's mineshaft rooms set
  their spawners with a raw `setBlock` the rewrites never see. Code that fills a spawner's mob afterwards checks
  `instanceof SpawnerBlockEntity` (vanilla, YUNG's) and skips it.
- **Vanilla's cave dungeons are removed** (`neoforge/biome_modifier/no_monster_rooms.json`): without the spawner they
  would be two chests in a mossy box.
- **Cave spiders keep a home**: they came only from mineshaft spawners (and the Tinkers cave spider head from them),
  so inside a mineshaft's pieces they join the monsters that already spawn there (`exile/structure_spawns/mineshafts.json`,
  `world/StructureSpawns`, NeoForge's potential-spawns event). Not a structure spawn override: that replaces the
  whole list, and Ian wants every other mob to keep spawning there.
- **Apothic Spawners is out of the pack** (an optional dependency of Apotheosis; its spawner was already
  unharvestable and its modifiers cut).
- **Kept:** trial spawners and their finite trials (#2504: "specifically vanilla" read as the monster spawner
  block), boss altars, mods' own spawner blocks, Oritech's Act 7 spawner. `DrySpawners` (#778) stays as a backstop
  for a spawner some mod's own feature code still places.

## Transmission towers; MineTorio circuits ride the poles; circuits never touch rotation (#1351, Ian, 2026-11-30)

Ian: "I would like powerpoles for long range electrical connections to help serve the satisfactory and factorio
components", "can they also support factorio-esque circuits?", and "circuits should not directly work with
rotational, absent things that take an electrical signal".

- **Steel transmission tower** (`satiscraftory:power_tower`, Act 6, Engineering 38 at the engineering bench: steel
  rods and plates, screws, copper wire). Eight blocks tall, two connections. A cable may run as far as the shorter of
  its two ends' spans (`PowerLinkable.getMaxCableSpan` in Manifold, default 32): 128 blocks tower to tower, 32 for any
  other span (tower to pole, tower to machine). Steel is the pylon material (design-calls-big-grids.md). The grid
  interface at the far end still feeds MineTorio's FE machines (radar, roboport, laser turret) on their own sides.
- **MineTorio's circuit wires ride the poles.** A block in `#exile_core:circuit_relays` (the Satiscraftory power pole
  and the tower) takes a red or green wire the way MineTorio's cut electric poles did: a relay (kind -1) that carries a
  net's signals and gives none, with no settings screen. A wire's reach from it is its power span (pole 32, tower 128),
  so a circuit runs along the power line. Exile Compat `minetorio.CircuitRelaysMixin` on MineTorio's `Circuit`; only
  with MineTorio and Manifold loaded. Breaking a pole cuts its wires (MineTorio drops a wire whose end stops being
  connectable).
- **Circuits never read or drive rotation directly.** No Create block is circuit-connectable: `CircuitRelays.is`
  refuses a `create:` block even if someone tags it. The bridge to rotation is a block that takes an electrical signal
  (MineTorio's power switch or an FE breaker feeding an electric motor; redstone on electricity, #405).
- **Defaults taken:** the tower reuses the pole's texture and item icon until it has its own sprite; MineTorio draws a
  circuit wire to the pole's base cell, not its head.
## Caravans feel the ground and the winter (#2206, seasons N4)

- **The ground's toll is the route's climb.** `Transport.relief` sums the height gained and lost along the route's
  points per block walked; travel is `1 + 4 x` that, at most 3x (a road rising one block in eight takes half as long
  again). Read from the terrain generator's heights when the route is surveyed (`RoadWorks.plan`), and from the laid
  road's own heights once it is charted. A river bed under a ford counts as a dip, so fords cost a little too; swamps
  are not read on their own (no second survey).
- **Only feet climb.** Trails and roads pay the ground; boats, sea lanes and rails don't (graded, or on water).
- **Winter flattens by swing, as the yields do.** In a town's winter (Frost to Hunger) a trail goes at `1 - 0.5 x
  swing` of its pace and a road at `1 - 0.25 x swing`; the slower end of the two sets the pace. A river freezes
  above swing 0.5 and sends no caravan; a sea lane never freezes; rails run all year.
- **A pass is any route with a point at or above the snow line (y 256, the cloud line, #1888).** It is shut all
  winter, whatever the swing: above the cloud line it snows everywhere.

## The notice board is a world board (#2146, #1365)

- **The Legends board is the one notice board.** `supplementaries:notice_board` was decor only (no code read it);
  it is cut with `replaced_by exile_legends:notice_board`, and the settler and Starwatch capital palettes place
  Legends' board.
- **Cards, not a page.** Using the board stands the town's asks up on it (the card rack's look): relief first, then
  the reeve's asks while the town has a reeve, then the watch's wanted notices (a paper card each, read only). A card
  is the goods' picture and how many are still wanted, lit while you carry some.
- **Pick takes, sneak-pick hands in.** Taking an ask puts it in the quest tracker (`Asks.Held`) until it is met or
  lapses; sneak-picking hands in everything you carry for that ask, stack by stack. Using the board with the goods in
  hand still delivers at once, as before (fewer clicks).
- **Not yet:** the census board stays a plain read; it becomes the fourth board once a townsperson has a picture
  (their trade's tool) to hang.

## Kit swap at an armour stand (#2192)

- **What swaps:** the four armour pieces (worn on the stand, where they show), every Curios slot but the hidden
  `fused` mirrors (pool, shield, back, ammo, spellbook, perk slots), and all vanity rows with their dyes. Hands and the
  bag stay yours.
- **The stand keeps its accessories and looks in its own data** (`exile_kit`), one kit per stand. A broken stand
  drops them with its armour; an unloaded one keeps them.
- **Nothing lost, nothing doubled.** A piece you can't wear where the stand keeps it (a barred vanity place, a pool
  slot you haven't opened, a cursed-on helmet of yours) stays where it is on both sides.
- **Any armour stand**, vanilla's or Tinkers' (if theirs is a vanilla stand underneath), but never the mirage brew's
  double.

## Verbs for Social, Overachiever, Precision and Photographic Memory (#2104, #2140, #2141)

- **Encore** keeps the highest-level branch perk you hold in the skill made Legendary (the first in table order on a
  tie); it is not refunded as an offer. No picker: one fewer click, and the perk worth most is the one you'd keep.
- **Warm Welcome** shares the host's map places (Exile Wilderness's landmark record) as *charted* entries, so the
  joiner still finds each place, with its bell and credit, when they walk in.
- **Measure Twice** reads "wastes 10% less" as a 10% chance each ingredient in a brew, or each unit a chemist's batch
  takes, is not used up; a dropped ingredient spared comes back to the hand, not into the pot.
- **Exact Change** rounds each copper, and each coin step, the customer's way at market stalls and shops.
- **Photographic Memory** keeps only books read after taking it, in the Ledger's library as kind "written"; the
  pages open as plain text there (the Ledger is UI, outside Reading's legibility).

## Mods asked for 2026-12-08 (Ian)

1. **Distant Horizons back, budgeted** (card: "budgeted client only but make it an option that can be configured").
   Client only; `config/DistantHorizons.toml` draws far terrain only from chunks that exist (`PRE_EXISTING_ONLY`) on 2
   threads at half duty. Every key is a normal DH setting a player can change in Video Settings. The 8 GB heap stays
   hard; the heap check is #2877. Reverses "Distant Horizons cut (30 Nov 2026)" above.
2. **Seamless Ores** is Ian's "Universal Ores" (card). Look only; it must never move ore off the globe's table (#2878).
3. **Vampirism and Werewolves are afflictions** (card): caught in play on top of any species, never a creation pick;
   their progress through our skills, their clans and hunters as factions, their looks through the one character
   engine (#2881).
4. **Punchy! and Punchy! Moves season every system** ("fan out and season the animation improvements across all
   systems"). Systems call Exile Core's `anim/Moves` (moment, condition, play) and never name an animation mod;
   clips live in Exile Core per lane (docs/animation.md, #2883-#2886). Fluid & Foolish is the base set, below our
   clips. Not Enough Animations' overlap is decided in #2883.
5. **The Roads More Travelled with Via Romana** ("interact this with via romana"): worn ground is a road block for
   Via Romana charting and for `exile_core:roads`, so desire lines become roads a player can chart. Charted roads
   keep their wear and traders wear their routes in (#2887).
6. **The Sift, Burnt, Confluence** added; each gets a verdict pass by the content rules (#2879, #2880, #2882).

## Nuclear Science: chemistry's radiochemistry branch (#2889)

1. **Added as one extension of chemistry** (Ian, 2026-12-08: "add this for nuclear stuff as one extension of the
   chemistry system"), and by card **the radiochemistry branch**: its chemistry machines join the Chemistry skill's
   nuclear end (Act 8, Chemistry 55-60; iodine at Chemistry 40); its reactors, accelerator, fusion, RTG, hazmat,
   radiation, antimatter and dark matter are cut or merged into the HBM port, Oritech and Exile Core. Design:
   [nuclear-science.md](nuclear-science.md).
2. **Kept verbs:** extract heavy water (a second, Earth-bound deuterium road beside CelesTech, rule 13); dissolve
   radioactive matter in acid (thorium to thorianite for #2782, contaminated soil and wood washed); block uptake
   (iodine tablet, before a dose, beside the cure brew after one); decontaminate by hand (foam) and on power (fallout
   scrubber), the tools HBM's land contamination lacked; shield a room you can see out of (lead-lined glass).
3. **Electrodynamics and Voltaic are hidden libraries.** Recipes that ran on Electrodynamics' machines move to the
   Chemist's lab and retort. Power stays FE: if Voltaic will not take FE, the answer is an adapter, never a second
   wire grid (power ladder).
4. **On the FE grid** (Ian, 2026-12-09: "bring it into FE"). Voltaic's FE component is opt-in and Nuclear Science
   never adds it, so Exile Core bridges it: `compat/voltaic/VoltaicFe` gives the blocks in `#exile_core:fe_bridged`
   (extractor, radioactive processor, fallout scrubber) an FE input face, one FE to one joule at the machine's own
   voltage. No Voltaic wire or generator is used. Voltaic's radiation system is off by config.

## One-pattern sleepers, outfit tabs and cuisine verbs (2026-12-08, agent defaults, #2193, #2152, #2191)

1. **A lost pattern makes a new sleeper at once (agent default, #2193).** Options: (a) on the respawn the body waits in
   the pod for the creation sheet, as at a first login; (b) open the register and let the account wake a kept sleeper
   instead. Took (a): it needs no swap from a body that has no sleeper left, and the sheet is where the box is. A kept
   sleeper is still woken from any pod afterwards. Overturn to (b) in `Sleepers.patternLost`.
2. **Outfits are three and only the vanity's (agent default, #2152).** Three tabs marked by pips; each outfit is the
   nine places, their dyes and hidden rows; armour and accessories stay with the armour-stand kit swap (`KitSwap`), which
   trades the worn outfit only. The townsfolk's wardrobe pages (folk.py) don't share the format: they dress whole folk,
   not a player's kept looks. Option: more tabs by raising `VanityItems.OUTFITS`.
3. **A kitchen's verb beats the dish's name (agent default, #2191).** Sixteen kitchens give one of six new verbs to all
   their complex dishes (`dish_stats.CUISINE_EFFECTS`); the rest keep the six name verbs. Each new verb was checked
   against the brew descriptions: the first drafts "no knockback in the surf" and "the undead don't notice you" were
   dropped for the Steadfast flask and Lich's draught, so Sea Legs is no nausea and Grave Blood is no wither. Bee
   Friend (bees never attack) sits beside the Hive draught (bees follow and pollinate) and Thorn Walk (no thorn damage)
   beside the Surefoot draught (full speed through bushes) as different verbs. Strong Gut sits beside the Iron Stomach
   boon without overlap (the boon stops a meal's hunger; the dish stops spoilage sickness); Grave Blood overlaps the
   Stone Flesh species verb on wither only. Pam's two food files still carry no table effects on their 409
   complex dishes (left for the Pam's lane; `refine_foods.py --effects` names them).


## Outriders, the sand-swimmer and mob variants: lane defaults (#2182, #2183, #2185, 2026-12-08)

- **Outriders (#2185).** A tailed outrider still counts as a report (the Muster comes sooner), but its camp is built and goes on the follower's atlas, and every herald after a report comes from the camp's side: knowledge for time. A kill holds the herald three days and cancels one report. Up to three reports raise the herald's chance by half each. Stand-in: a pillager on foot, its target goals removed.
- **Sand-swimmer (#2183).** Footfall (a moving player) draws it; standing still does not, the Mare Lurker's opposite. A breach on a cue (stone underfoot, a piston, a bass-drum note block) strands it 6 s with its maw open. Sandstorms let every spawn roll through, clear air one in three, set in its spawn placement rather than a `weather` spawn rule (which would forbid it outside storms).
- **Mob variants (#2182).** The Seal is `killed/minecraft:ender_dragon` (Commons' boss-kill flag). Starborn's table is shard shot, souring bolt, climb and frenzy (the turn-when-hurt trick); Dissonant's is shard shot, split, souring bolt, climb, two traits after the Seal. Only natural spawns of hostile, non-boss mobs roll. The shard and bolt fly as plain no-pickup arrows until they have their own projectiles.

## Market board: dawn prices, short first, glut in shade (2026-12-09, agent default, #2123)

The market board shows the prices the town posted at dawn (`economy/PriceBook`), not live ones, so it reads as "today's
prices" and its arrow compares two dawns; a slip copied at the board still takes the price of the moment. A good is
short below 70% of the stock the town wants (`ShortWord.BELOW`, the same line its people complain at) and glutted
above 1/0.7 of it. The board has two states per card, lit and shade, so short goods lead the board and glutted ones
hang in shade at its end; the hovered line names the mark in words. Read only: picking a card does nothing.

## Not Enough Animations cut (#2883, 2026-12-09)

1. **Cut, not trimmed.** Punchy! Moves poses the same third-person arms Not Enough Animations did (eating, drinking,
   maps, lanterns, climbing, crawling, riding, cold), and two mods writing one player model fight frame to frame.
   What NEA was kept for, "friends see you holding the Ledger or a map", Moves does from shared state on every
   client (maps by its `map_view`); the Ledger is a screen, which neither mod shows to others. Nothing it did is
   left without a home, so no trimmed config is kept. `pack/mods/not-enough-animations.pw.toml` removed.
2. **Punchy! adapter calls only the documented API** (version 3): moments, pushed conditions, first-person clips.
   Third-person clips come from Moves' compat files only, as Moves has no Java API.
3. **Clip names** are `exile.<lane>.<beat>` for the clip `Moves.play("<lane>/<beat>")` asks for (docs/animation.md).

## Not Enough Animations cut (#2883, 2026-12-09)

1. **Cut, not trimmed.** Punchy! Moves poses the same third-person arms Not Enough Animations did (eating, drinking,
   maps, lanterns, climbing, crawling, riding, cold), and two mods writing one player model fight frame to frame.
   What NEA was kept for, "friends see you holding the Ledger or a map", Moves does from shared state on every
   client (maps by its `map_view`); the Ledger is a screen, which neither mod shows to others. Nothing it did is
   left without a home, so no trimmed config is kept. `pack/mods/not-enough-animations.pw.toml` removed.
2. **Punchy! adapter calls only the documented API** (version 3): moments, pushed conditions, first-person clips.
   Third-person clips come from Moves' compat files only, as Moves has no Java API.
3. **Clip names** are `exile.<lane>.<beat>` for the clip `Moves.play("<lane>/<beat>")` asks for (docs/animation.md).

## Flowing Fluids cut (2026-12-09, Ian, #2894-#2896 closed)

Ian, of Flowing Fluids: "ooh we like this too", then, once its cost was laid out: "let's go ahead and ditch it". It can only exempt whole fluids, so holding our drainage streams took hooks into its internals; it also brought a second bucket measure (eighths beside our mB), stopped the Welkin's falls ending in the air, and multiplies every waterloggable block's states by eight against the 8 GB cap. Cut the same day, before any build. Water stays finite as before (docs/worldgen.md, "Fluids are finite"). Revisit only with a finite-water mod that can leave chosen blocks alone.
## Boss sounds: own events now, stand-ins behind them (#2070, #2163, #2200, 2026-12-09)

Every boss sound the code, clips and scenes play is the boss's own event (`exile_frontier:entity.<boss>.*`,
`boss.tolling_ring.*`, `boss.phase_roar`), played through `boss/fx/BossSound`. Each event stands in for one vanilla
sound in `sounds.json` (its `_doc` says "Stand-in until its own .ogg"), at the same volume and pitch as before, so the
fights sound as they did until the `.ogg` files are made; then only `sounds.json` changes. Why not the `.ogg` files
now: `tools/sounds/*.py` need `soundfile` or an ffmpeg with libvorbis, and this machine's ffmpeg has only the
experimental stereo-only Vorbis encoder (positional sounds must be mono). Themes B23 (Vohr Ym Terat) and B24 (Kaplan,
80 bpm) are pushed from each reveal's first frame and play nothing until Ian cuts them from Suno (`docs/music.md`).

## Specimen case and Effortless Building caps (2026-12-09, #2148, #2186)

- **An insect is a Systema class.** The specimen case takes a critter page whose Systema class is Insecta; its family
  is the Systema's family rank. Caterpillars and other forms pin as their species' page. Spiders and other
  non-insects are refused (why-mark: wrong thing).
- **A collection is one case.** A case holding every species of a family is a collection; a family larger than a case
  (Nymphalidae) completes with any six of its species. It pays `exile_core:insect_collection` (Curating, 10 + 5 per
  species counted) once per player and family. A first pin of a species pays the frame's `exile_core:curate` and one
  bestiary study. Collector rises through Curating, its skill.
- **Pins are for good.** A pinned insect is dead, so nothing unpins; the case keeps its pins on its item when broken
  (KeepsState). The dye and reagent uses of a collector's surplus (#2148 "Joins") stay with their own issues.
- **Oak first.** The case is registered in oak only; the per-wood set (rule 3) follows the crate list
  (`StorageRegistry.WOODS` + `PackWoodCrates.IDS`) once its models and recipes are generated.
- **Effortless Building is capped, not configured.** Its server config is per world, so the pack cannot ship it; Core
  lowers each survival getter to `BuildingCaps` by Construction level (0: 3 blocks, 3 per axis, reach 6; 99: 1024
  blocks, 48 per axis, reach 32), and the world's config stays the ceiling. Every mode (rulers, replace, mirror,
  array) is open from the start; only its size is earned. Creative is uncapped.

## Core-faction order lines and standings as data (#2111, #2112, 2026-12-09)

- **Beats around the crisis.** A core faction's order file (`legends/orders/<id>.json`) holds one beat per act band
  (I 0-2, II 3-4, III 5-6, IV 7-8, V 9-Afterlight). The Director's crisis goes before the beat of `crisis_band`
  (default IV); the Crown has no band-IV beat, so its crisis is that band. Roles are cast per world by named picks
  (`story/OrderCast`: seat, home, town, march, rival, neighbour, site:KIND, ruin, heirloom, beast, ring:N, far), nearest
  the house's seat first.
- **Choices inside a line.** A beat may end in a choice (`Undertaking.choice`). When beats follow the crisis, the
  crisis's endings become its last step's choice and the last beat's choice ends the line. Checks: authored beats do
  not count toward the seven undertakings; a step's choice needs two endings by different verbs.
- **Core factions are not peoples' files.** The core factions live in `legends/core_factions/`, not
  `legends/factions/`: that folder is the town's standing with an invasion force (members, wants, raids), and a
  Crown or Vigil there would become a raid side. `core_factions/hollowed.json` points at the peoples' file by `people`.
- **Rank by title, kept by standing.** Ranks 1-4 are earned by the line's titles (Friend 1, Warden or Envoy 2,
  Champion 3, lead 4) and never fall; a rank's power is used only while the character keeps its standing (defaults 0,
  20, 45, 70). Standing is per character (`Characters.id`), -100 to 100. The Hollowed are sworn to first (kinship,
  defector, bargain); the sworn are spared by their bands. The Vigil's mark shows only to its ranks or the law's inquiry.

## The Crown's and the Starwatch's order beats (#2113, #2115, 2026-12-09)

Defaults under README rule 10; Ian can overrule any.

- **The lead rank is the ask's yes.** A new R8 title `LEAD` (core rank 4: Hand of the Crown, the Provost's voice) is
  given only by the band-V ask's ending that sides with the faction. Declining the ask costs the house's standing and
  leaves the character at Champion or Keeper of the Charts.
- **The asks by each faction's verb.** The Crown's: hold its seat town at Afterlight (Defend) or decline by word
  (Deliver a warning). The Watch's: chart the stars in their places from the far ring (Read) or decline by word. Two
  verbs, two approaches each, as the Director's checks want.
- **The log moves core standing, not only deeds.** Publishing (Deliver the proof to a neighbouring or rival ruler,
  `BETRAYER_EXPOSED`) raises the Hollowed's standing 10 and lowers the Vigil's 10; burying it (Take it from the seat's
  archive, `PROOF_BURIED`) does the reverse. The Hollowed and the Vigil are no houses in the realm ledger, so an
  order ending carries a `standing` map by core faction id (`OrderBeats.End.standing`, looked up by ending key); the
  Legends standing wiring reads it.
- **The Crown's crisis stays the Director's.** Band IV is whatever crisis the Director chose for the Crown's house
  from its realm ledger (a succession or court faction when it has one); the order file does not narrow it.

## The Hollowed's and the Vigil's order beats, and the Vigil's cells (#2117, #2119, 2026-12-09)

Defaults under README rule 10; Ian can overrule any.

- **The Muster rides on another realm's town.** Band II's raid target is the most peopled town of a rival's realm
  (else the nearest other house's: the `foe` pick). Two roads, both costing Crown standing: ride with the band
  (Escort the levy on the town: Crown -15, the town's lord's house loses standing) or herald the muster at Hearthwatch
  (Deliver the warning to its lord: Crown -5), as the calendar's "a town at odds with them is heralded a muster".
- **The Wither moves core standing.** Freeing the bound star raises the Hollowed's 20 and lowers the Starwatch's 10;
  keeping it bound does the reverse for both and raises the Crown's 5. Leading the Hollowed home to a town or into the
  Dark Realm both make the character the Warlord's hand (`LEAD`); home raises the Crown's standing, the dark lowers it.
- **The Vigil's member is a cadet.** The letter's sender, and the cell whose secret band II keeps, is a living member
  of another house who is not its ruler (the `cadet` pick), so a member passes as anyone. Keeping the secret (Take the
  cell's papers before the reeve) makes the character Keeper of a cell; confessing it (Deliver the proof to the ruler)
  exposes the member, costs the Vigil 25 and gives no rank. The shot's charge makes the Ringer (`LEAD`); warning a
  ruler instead costs the Vigil 30.
- **Cells by seed, one town in three.** `order/VigilCells` plans a world's cells from its towns and a seed: hamlets
  hide none; of villages and larger, one in three holds a cell (at least one per world), with a member per 25
  residents, two to five, as resident slots. A letter's rumour chain runs from a gossip in the character's town, at
  most one more in a town nearer the cell, to the cell's first member. Nothing is saved but the seed.

## Fish in planned water, and other mods' fish on Tide (2026-12-09)

Ian asked to explore Tide Extra Compatibility and to make sure fish reach the expanded rivers; he chose by card to
port its files for our mods rather than ship the jar. Defaults under README rule 10; Ian can overrule any.

- **Stream and lake fish swim, not only bite.** The drainage plan's water lies in land biomes, so Tide's 20 river
  spawn entries are added to every land biome (Frontier's `fresh_spawns/`), and Tide fish may spawn above sea level in
  surface water (Tide fork change 16). Each fish's own conditions still decide which fish, so a temperate brook holds
  temperate fish.
- **"River" fish come up in big water.** Sturgeon and mooneye bite in a river biome or where the water round the hook
  is wide and deep (a planned river, a lake): lake sturgeon and mooneye are real lake fish too.
- **One catch per animal.** Only fish whose item the pack keeps are ported: both squid mods' squid and Crabber's
  Delight's crab are hidden; Naturalist's catfish was deduped for Tide's; Naturalist's bass stays a mob, and Tide's
  two basses are the catch (rule 1). The C&C clam's journal stub is dropped (the journal is off).
- **Placed by our world.** Koi and the C&C river clam also in the temperate, warm and wet regions (ponds and slow
  streams); flying fish in warm seas and the barrier reef; bluefish also in the Boundary Seas; the Undergarden's
  gwibling is a cave fish for the Fishing gates (Fishing 10), not open water.

## Inner Ear and Keen Eye verbs: what "about to strike" and "breaks first" mean (#2120, #2143; 2026-12-09)

Defaults under README rule 10; Ian can overrule any.

- **Pins and Needles takes the flicker from everyone else.** Vanilla flickers every status badge in its last ten
  seconds; with that left on, the perk would add nothing. Now a badge holds still to its end unless you hold Pins and
  Needles, which gives back the ten-second flicker (`mixin/EffectEndFlickerMixin`). The inventory's buff tray still
  shows each time.
- **Gut Feeling's minute is measured, not looked up.** The client times the calories bar's steps down and pulses it
  once the next drop into the red (under 10%, where stamina comes back at half speed) is under a minute away, so
  sprinting brings the warning on sooner. No new packet.
- **Body Clock reads the local sun:** gold at noon, amber at dawn and dusk, blue at night; nothing in a world with a
  fixed sky. A waiting level-up draft still turns the diamond red over it.
- **A Tell is a creature after you and ready:** its target is you and you are in its melee reach, or it is drawing a
  bow or the like at you, or it is a creeper swelling. Ordinary mobs have no wind-up of their own, so this is the
  honest signal; bosses keep their own telegraphs. The mark is a red crossed-swords glyph on the panel, no words.
- **Weak Spot is the unbroken part with the least health left once its hitzone multiplies a blow**, read from the
  synced crack levels of Exile Frontier's parted mobs and bosses. A creature with no breakable parts shows nothing.
  Part names are their model ids made plain ("left_shin": Left shin) until a lang key `exile_core.part.<id>` names one.

## Cant and Vigil scripts in their books (2026-12-09, #2209, #2213)

- **The Cant and Vigil each have a generated script**, from `tools/conlang/examples/cant.txt` and `vigil.txt`: sample
  words coined from the Artificer and Starwatch naming cultures' sounds, the same sounds the game coins their words
  from, so every word the game writes in either is in the script's letters. Kind and look are what the sounds chose
  (both abugidas, brushed); only the digraph is set (`qu` for the Cant, `th` for Vigil).
- **Scripts are for writing, not speech.** A tongue's file names its `script`; a book or letter in it writes the words
  the reader doesn't know in that script's half-size line font. Speech bubbles keep those words in our letters, so a
  heard word can still be learned by its sound. Words known or guessed stay in plain letters, as before.
- **Urun names no script.** It keeps its hand-made runes on its stones and posts (Ian's card, 2026-12-04); the
  generated Urun script stays installed and unused.

## Three mods asked for (2026-12-09): Jump Over Fences, Morpheus, Drippy Early Loading Module

1. **Jump Over Fences** is already in (1.6.1, the newest NeoForge 1.21.1 build), gated at Agility 10 (#670). No change.
2. **Morpheus: out, its job kept (Ian's card).** No 1.21.1 build (last 1.16.5, 2021, ARR). Vanilla's
   `playersSleepingPercentage` counts sleepers and shows "X/Y sleeping"; Local Sky's wake runs after that check. Exile
   Core's `sky/SleepShare` starts a new world at 50 (Morpheus's default); existing worlds keep theirs, and `/gamerule`
   still changes it.
3. **Drippy Early Loading Module: skipped (Ian's card, "Keep ours").** It is a second startup-window provider; the pack's
   own `mods/exile-earlywindow` (#2869) stays the one.


## Kitchen and Arcana ladders on the tray (#2129, #2130, 2026-12-09)

1. **Both are trays now, one block each.** The prep table and the Arcana bench are parts trays (4 wide, up to 16
   places), worked with strokes; every tier is the same block, and the room around it is the machine. No new desk or
   observatory block: Arcana tier 3 is a writing desk touching the bench (Iron's inscription table or scroll forge, Ars'
   scribe's table, by tag), tier 4 Ars' ritual brazier (the pack's one ritual system) as the observatory's circle.
   The observatory's open sky and night or moon-phase workings, and the wand's deck on the tray (#1518), wait.
2. **Kitchen tier 1 holds six places, not four.** The stuffed cod (Act 0) has six kinds; four places would push it to
   tier 2 at Act 1 and break the guard that Act 0 dishes stay where they are. The ladder is 6, 9, 12, 16.
3. **Kitchen tier 3 is the Cook's Table and a fire** in the kitchen, not "two appliance kinds": a cooking pot would
   bring the apothecary's cauldrons (in `kitchen/pot`) and spoil the room.
4. **Arcana tier 2 asks Arcana 15, not 25,** the novice spell book's level: its five kinds need six places, and 25
   would make it botch for a mage at the level the ledger gives it.
5. **The tier caps a dish's grade** at the prep table, by set or by hand tool: grade 1 at tier 1, 2, 3, no cap in the
   full kitchen (`StationTiers.Standing.gradeCap`).
6. **No step file for a tray.** A tray craft's steps follow from the recipe and the ladder (lay each unit, strike as
   many times as `units_per_stroke` gives, take), both plain data the simulation reads; the hand tools' strokes are
   `exile/handwork`.

## Scriptura Vitae: pruned to kept content, not hidden (#1366, 2026-12-09)

1. **The guide stays and loses what the pack cut.** `tools/progression/generators/vitae/vitae_guide.py` overrides the
   Modonomicon book from the ledger's cuts and the recipe rules: 217 of 229 entries and the Rituals, Spiritus and
   Tabula Vitae chapters go; 12 entries stay (altar, slates, sigils, Demon Realm, lantern, bucket, lexicon). Hiding the
   whole book like Mystical Agriculture's waits for the Ledger's lore books (#45), as the ledger row already said.
2. **A kept entry that mentions cut content in passing is rewritten, not dropped:** one_resonance's lang override
   now says slates and the lantern are steeped in a Mana Pool, the Divination Sigil is made at the Enchanting
   Apparatus, tier 4 capstones are platinum blocks, and the "Alchemy Arrays" chapter is called "Sigils".
