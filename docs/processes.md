# Diegetic processes: how each one works

The 46 things worked in the world that teach themselves with a process card (`exile/hints/*.json` with
`"tooltip": true`; how cards behave is in [feedback.md](feedback.md) § "How a process is taught"). For each one, this
page gives the steps as the code runs them (checked against the code on 2026-12-06), what the player sees at each step,
and where it is still unclear. The steps are written one verb each so that the step strips
([diegetic-tells.md](diegetic-tells.md) layer 3, #2542) can take them as their `steps` lines.

**Words on every card.** *Use* is the use key (right-click); *hit* is attack (left-click); *sneak-use* is use while
sneaking. A hammer blow is a hit or a use with a hammer; neither breaks the work (`forge/HammerHits`, #2551). *With both hands empty*:
vanilla skips a block's sneak-use when either hand holds anything, so a sneak-use with "an empty hand" needs the off
hand empty too.

## Act 0: the first hour

| Process | Steps | What the player sees | Still unclear |
|---|---|---|---|
| **Log to stump** (`first_log`) | 1. Use a knife (a bare knapped blade, any sword or dagger) on the top of a log, laid or standing. | Strip sound, bark strip pops out, the log turns into a stump facing you. | Sneaking does nothing. |
| **Knapping** (`first_knap_stone`) | 1. Sneak-use flint, basalt, andesite or granite on a block's top to lay it. 2. Sneak-use it to step through heads (pick, axe, shovel, knife, arrowhead). 3. Use a hammerstone on each chip outside the outline. | Outline per head; crack and flakes per chip; the head pops into the pack. | Soft stone crumbles with no warning. A third strike inside the outline breaks the stone with no build-up. |
| **Whittling** (`first_tool_head`) | 1. Sneak-use a stick on a block's top. 2. Hold use with a knife and sweep along it. | Wood hits and dust per cut; a high crack when the grain tears; a loud break on the third nick. | A plain use plants a stockpile post instead. |
| **Stump crafting** (`first_stump`, `board_rack`) | 1. Lay ingredients on the top's cells, or use the side for recipe cards and pick one. 2. Use the side to craft (sneak with an empty hand for a batch). | Cells hold the items; the stump's own craft burst. Cards are lit (makeable) or shaded (one short). | Picking a card only lays out the recipe, so the second use is easy to miss. Outer cells are bought (3 garnet coins); a use on one shows the coin. |
| **Campfire** (`first_campfire`) | 1. Hold use with a bow drill on an unlit campfire until it catches. 2. Use sticks, logs or charcoal to feed it. | Smoke builds over each 2.5 s draw; a fire-charge sound on success, a thunk on a miss. A fuel dial when it is used with an empty hand. | The odds (35 % at Cooking 1, up to 95 %) and the calorie cost per draw are never shown. |
| **Clay forming** (`first_clay`) | 1. Sneak-use clay on a block's top. 2. Use with both hands empty to pick the form. 3. Use clay to add; hit to pinch. | The form's ghost; mud sounds; a done cue when it matches. | Clay outside the outline must be pinched off, or the piece never finishes. |
| **Pit kiln** (`first_unfired`) | 1. Sneak-use up to four unfired pieces on a pit floor. 2. Add kindling, then fuel, until the dial fills. 3. Light it. 4. Wait 10–13 min. 5. Take the pieces out with an empty hand. | Four fill stages, fuel dial, kindling ghost, smoke marks at gaps in the lining. | The lining is checked only at lighting. A bow drill lights it by the campfire's draw and roll, as it does a kiln hatch and a charcoal pile (`pottery/KilnHearths`, #2551); flint and steel or a torch light at once. |
| **Crucible and mould** (`first_copper`, `crucible`) | 1. Set the crucible on a lit campfire or burning pit kiln. 2. Use metal on it (it takes the stack). 3. Use a raised grip with an empty hand to lift it. 4. Use it on a fired mould. 5. When the mould stops smoking, use it with an empty hand. | Lava pops per piece melted; fill dial; a mark under a cold crucible; a hot mould hisses. | Native copper melts to a ninth of raw copper, so "two pieces make a head" only holds for raw. The mould breaks to free the casting. |
| **Drying rack** (`first_raw_hide`) | 1. Craft a raw hide with two bark strips. 2. Hang it on a drying rack. | Only the hung item (Twilight Forest's rack). | No sign of drying speed: sun ×1.5, a fire below ×1.5, rain on an open rack ×0.2. |
| **Stockpile** (`first_stick_post`, `first_stockpile`, `board_tally`) | 1. Plant four posts, level, at a rectangle's corners. 2. Use cordage on each in turn and back on the first. 3. Place blocks inside. 4. Use a corner post with an empty hand for the tally. | A rope runs to the hand; a done cue, floor and slate. Tally pictures are lit (on top) or shaded (buried). | Side length is capped by Construction (8 at first): while roping, the span's side stands over the post against the cap ("9/8", red past it; #2677, not compiled). |

## Food, farm and brewing

| Process | Steps | What the player sees | Still unclear |
|---|---|---|---|
| **Prep table** (`prep_table`) | 1. Lay a recipe out and use the side, or 2. lay an ingredient and use a tool on its cell, one stroke per use. | Crumbs per stroke; progress dial; done cue. | Running out of calories on the last stroke loses that piece. |
| **Cook's table** (`cooks_table`) | 1. Use it to stand its cards up. 2. Pick a dish. 3. The dish comes out on top. | Smoke and the knife at work; a progress dial when used mid-cook. | The kitchen's appliances must touch the table, and a missing one is a bare knock (#2540 gives it a why-mark). |
| **Larder and curing chamber** (`larder`, `curing_chamber`) | 1. Salt a raw cut on the stump. 2. Use it on a hook or chain. 3. Wait three cool days. 4. Use it with an empty hand. | Chain sounds; the cut hangs. The look-at panel counts cool days. | An unsalted cut knocks with a ghost of salt; a cured one knocks with the done mark (#2549). The chamber does not chill its room. |
| **Pickling crock** (`pickling`) | 1. Pour vinegar into an empty crock. 2. Add one kind of produce. 3. The lid shuts itself, or use it with an empty hand. 4. After 3 days, use it with an empty hand. | Fill dial; a vinegar ghost when there is no brine; bubbles at the rim while sealed; a time dial. | Clear. |
| **Feeding trough** (`feeding_trough`) | 1. Stock it with breeding food. 2. Animals eat once a day. | A refused bucket makes the animal call, with a puff at its muzzle. | Young animals and ones bred in the last five minutes can't eat. |
| **Grow room** (`grow_room`) | 1. Wall and roof the field. 2. Light it with grow lights (one per 16 floor blocks). | A glowstone ghost over a stalled crop. | Only applies where the sky fails (sky light under 10, sunless dimensions, out of season). |
| **Salt pan** (`salt_pan`) | 1. Fill it with seawater, or set it beside water. 2. Let it dry (sun about a day, fire minutes). 3. Use it. | A bucket ghost when dry, a water dial when wet. | Only seawater gives salt reliably; fresh water leaves one salt in ten pans. |
| **Cauldrons** (`first_clay_cauldron`, `iron_cauldron`) | 1. Set it over a fire and fill it with water. 2. Add an ingredient (it sets a path). 3. Stir with a paddle to follow it; ladle draws to the middle, salt turns the path. 4. On a draught, pump the bellows three times. 5. Bottle it (glass bottle, or flask body for flasks). | Stir slosh; bubbles while heated; heat dial on the bellows; dark smoke when it curdles. | Fire is checked only by the bellows, so a cold pot looks fine until then. |
| **Brew stands** (`first_brew`) | 1. Sneak-use a brew on a block's top, up to four. | Glass clink. | Clear. |
| **Alchemy bench** (`alchemy_bench`) | 1. With an empty hand, use it for known brews. 2. Pick one for the room's cauldrons. 3. Holding a brew in the main hand, use it to finish the vial. | Dust puffs at each part of the room it found. | The cauldron must be heated, or the repeat is refused. |
| **Mortar and pestle** (`mortar`) | 1. Hold the mortar in one hand and an alchemy ingredient in the other. 2. Use it, once per grind, up to 100 %. 3. Add the ground ingredient to a heated cauldron. | Grindstone sound and a fill dial at your hands per use; the ingredient's tooltip shows how ground it is. A use with no ingredient in the other hand does nothing; one that isn't an alchemy ingredient knocks with the wrong-tool mark. | The card stands on the first use, before anything is ground. |

## Workshops and tools

| Process | Steps | What the player sees | Still unclear |
|---|---|---|---|
| **Benches** (`bench`) | As the stump, plus a shelf on the lower side. | As the stump. | The shelf is the front face under the top; the top's edge and the other three sides craft (#2549). |
| **Kiln hatch** (`kiln_hatch`) | 1. Build a closed box of kiln walls with the hatch in one face. 2. Use pieces, then fuel and kindling, then an igniter. 3. Take pieces out with an empty hand (sneak for all). | Smoke at gaps in the chamber; flames at the front while lit. | Fixed 2026-12-06: the missing-kindling ghost showed a stick, which isn't kindling. |
| **Chemist's bench and appliances** (`workshop_table`, `appliance`, `flame_test`) | 1. Use the bench and pick a recipe (sneak-pick up to 16). 2. The batch moves to an appliance it needs. 3. Use the appliance to speed it (paddle or bellows double). 4. Take the products, or let an out crate take them. | Brew sound at the appliance it went to; stroke sounds and dial; done burst. | A busy roasting hearth takes a flame test as a stroke. |
| **Tool assembly** (`tinker_station`, `assembly`) | 1. Sneak-use a part on a station's top. 2. Use the other parts on it. 3. With an empty hand, use it to pick the tool. 4. Hit with a hammer while the head hangs straight to seat it. 5. Hit the side it leans toward to drive it straight. | The head sways and leans; each drive rings higher; done cue. | Fixed 2026-12-07: a hit with a hammer is a blow and no longer breaks the work. |
| **Forging** (`workpiece`) | 1. Lay loose metal on the anvil. Tap with a hammer for a chalk outline or sneak-use it to cycle. A cast blank already has an outline. 2. Top up loose stock before striking. Lift with sneak-use, main hand empty and tongs in the other hand. 3. Hold Use over a fire until it flares, lay it back and hammer the crosses. | The frame follows the aimed cell. Dashes warn of cold metal. The first cold blow knocks back, the next can crack it. | Copper, silver and bronze also work cold. Iron needs heat. Steel temper depends on heat at the instant of quenching. |
| **Quenching** (`quench`) | 1. Take the steel part off the anvil (it comes off soft). 2. If it has cooled, hold use toward a fire to heat it again. 3. While it is hot, use it on water or brine, a water cauldron, oil or forge oil (scorchsteel only in lava). | Fire-out hiss and a cloud of steam; the done cue. In the wrong bath it stays soft and knocks with the wrong-tool mark. | The temper is read from the heat at the quench (hard near its working heat, tough cooler, soft below 727 °C); the cooler half of the straw band is safe even on the first attempt. Reading the colours widens the safe window. Above it, water can crack the part down a grade (15%), as can brine (5%). Oil or Differential Hardening prevents that shock. |
| **Gunsmith's vise** (`vise`) | 1. Use a tool, armour or gun on it. 2. Use a gem, sigil or gun part on it. 3. Hit it with a hammer to seat it. | Chain clamp sound; ring and done cue on seating. | Sneak-use the gap with an empty hand to pry the last gem out whole. |
| **Gem setting** (`socket`) | 1. Use a tool, armour or gun on the vise to clamp it. 2. Use a gem on it. 3. Hit it with a hammer to set it. 4. A Sigil of Socketing used and struck adds a socket (up to three); a Sigil of Withdrawal takes every gem out whole. | Chain clamp; ring and done cue on seating; the card stands the first time a gem is set. | Pry a gem first when full. Swap Setting replaces it in one strike. Socketwright opens the first two sockets on an empty piece with one sigil. |
| **Drawn vehicles** (`drawn_vehicle`) | 1. Use it to take hold. 2. Sneak-use to open the hold (or raise the plough's share). 3. Pushing a wheelbarrow, sneak-use it to tip it. | The load shows on the model and slows you. | Clear. |

## Town, trade and defence

| Process | Steps | What the player sees | Still unclear |
|---|---|---|---|
| **Market stall** (`market_stall`) | 1. With an empty hand, use a tray for the price. 2. Put beads on top of the stall. 3. Use the tray to buy one. 4. Use a good on it to sell the stack. | The merchant speaks the price; a ghost of the good. | Refusals knock with a mark (#2549): no merchant, an empty tray, sold out or a town with no coin to pay (empty); too few beads (a ghost of the bead); a good above the town's tier (place); no good the market deals in (wrong tool). |
| **Town ledger** (`town_ledger`) | 1. Use the book for the town's figures. 2. Use the drawer to draw your account. 3. Use beads on it to deposit them. | Drawer slides; parchment of the town. | The book's page ends with your account and standing here (#2677, not compiled). |
| **Toll post** (`toll_post`) | 1. Walk up carrying goods; the toll leaves your purse. 2. Pass for 30 s. | Chain sound; the bar lifts; the board shows the share. | Loose beads don't pay: the purse does. A shut road knocks with the owned mark on walking up, once every 3 s (#2549). |
| **Work crate** (`first_work_crate`) | 1. Set it against a station. 2. Use the arrow board to set in or out. 3. Use an item on the lid to set the sample. | Trapdoor sound on turning; item-frame sound on the sample. | Away from a station it takes nothing: opening it knocks with the place mark, and an empty one stays shut (#2549). |
| **Command post** (`first_command_post_work`) | 1. Use the post to open the view. 2. Select townsfolk, right-click a station. 3. Keep beads in the station's in crates. | A garnet ghost over an unpaid in crate. | The "too low" reason is worked out but never shown, only a knock (#2540). |
| **Listening shelf** (`listening_shelf`) | 1. Use it with an item. | A sculk pulse flies to each store holding it. | "None found" is a lower click and a knock with the empty mark (#2549). |
| **Defences** (`barbed_coping`, `listening_drum`, `bound_chest`) | Place them; they work alone. | Coping: a cut and a throw. Drum: skin, peas and needle, redstone signal. | The drum hears only raiders' sappers, so testing it by digging looks broken. |
| **Looted corpse** (`looted_corpse`) | 1. Use it. | A 9-slot menu, your own share. | Clear. |

## Not processes

`law_seen`, `watch_*`, `thief_*`, `stolen_refused` and `hunter_found` also carry `"tooltip": true`, but they are states
and story lines, which feedback.md keeps Diary-only. They are left as they are until Ian decides.
