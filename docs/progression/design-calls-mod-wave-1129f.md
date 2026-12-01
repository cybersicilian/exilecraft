# Design calls: mod wave 1129f (eleven mods Ian listed, 29 Nov 2026)

Kept apart from [DESIGN-CALLS.md](DESIGN-CALLS.md), which is over its 60 KB budget. (Wave 1129e is another agent's:
Butchery, Compost and others.) Generator: `tools/progression/generators/_waves/fit_wave_1129f.py --index DIR` (recipe
rules, rewritten recipes, ledger rows, matrix entries and Farmer's Spell's food table). In-world checks: #895.

Ian answered one question card with three questions. Farmer's Spell keeps its school and its arcane kitchen. CC:C
Bridge keeps the Animatronic and the Target block. Of the four default cuts, he kept Async (on trial), AppleSkin and
Mystical Agradditions. The other calls below are defaults by the content rules, and each can be reversed by the line
that names it.

## Kept

1. **Create: Aeroworks: keep, Act 4.** Its verb is flying a ship from a cockpit. The gyroscope holds a Sable ship
   level on rotation, and an analog signal frees one axis so the ship can roll and pitch, then settle. Servos set
   angles for control surfaces. The control desk and stand take modules (lever, button, keypad, pedal, joystick,
   wheel, yoke, throttle quadrant) whose outputs ride Create's redstone links. Copper and dyed modules are looks. Its
   recipes are Engineering 22 at the engineering bench, as Aeronautics' are.
2. **Streams Reflowing: keep, world generation.** *Superseded 2026-12-01: cut; Exile Wilderness's drainage plan does
   its jobs (#1578, DESIGN-CALLS "Water drains to the Boundary Seas").* Streams follow the land downhill into rivers and the sea, lakes
   sit at their own heights, and rivers get a current to the ocean that carries boats. Named rivers and spring heads
   (#485) can key off the streams.
   - **Finite fluids hold.** Streams are plain water (`forceBakedFluid` off), and source conversion is off
     (worldgen.md), so a stream you bucket dry stays dry. Its "organic flow" only lets flowing water pass over
     sources.
   - **Springs.** Its data pack turns vanilla's `spring_water` and `spring_lava_*` features into no-ops. That fits
     the finite world, but check nothing of ours relies on them (#895).
   - Its baked stream fluid is hidden.
3. **CC:C Bridge: Animatronic and Target block (Ian), Act 3.** The Target block hands Lua whatever a Display Link
   shows, so any display source (stress, fluid levels, train times) becomes a number. The Animatronic is a puppet Lua
   poses: shop signs, greeters, jokes.
   - **Cut:** the Source block, because Create 6's Display Link peripheral already takes text from a computer. The
     RedRouter, because redstone from a computer has to cost power (#534) and a modem network already carries signals
     far. The Scroller Pane, which Ian's pick left out: Create's scroll value and the computer's own input do its job.
4. **Mystical Agradditions: keep (Ian), Act 9.**
   - **Insanium** is a sixth grist above pure grist: four pure grist around a Prometheum ingot (Act 9), Farming 65.
     Each grist has a verb (ledger notes), and Insanium's is the boss seeds. Nether Star, Dragon Egg and Gaia Spirit
     crops grow boss materials without the fight, at the end of the ladder. Star grit from the Act 7 Nether Star is
     still the way in.
   - **Paxels (Ian):** pick, axe and shovel in one, one per grist. Mystical Agriculture's own tools are cut, so a
     paxel is three blocks of its grist on two sticks. This goes against rule 6 (gear is Tinkers), by Ian's call.
   - **Cut:** the essence coals (rule 2: a coal that only burns longer), the apples (stronger effects), the Nether and
     End ores (grist is grown, as with Mystical Agriculture's own ores), the Insanium ingot, nugget, gemstone and their
     blocks, and the molten essence fluids that cast them into Tinkers (as Mystical Agriculture's essence ingots), and
     the awakened supremium paxel. The Draconium, Neutronium and Nitro crops are hidden, because their mods aren't in
     the pack.
5. **Farmer's Spell 'n Spell Book: the School of Gluttony and the arcane kitchen (Ian), Act 3.**
   - **The school** sits beside Iron's: goodberry, wicked apple, frying pan, seal coat, brining ward, butcher's fury,
     altar bloom and ubiquitous. Its reagent at the scroll forge is the Foodgeist's spice (`farmers_spell:gluttony_focus`).
     Whether the schools-by-act gate reaches the new school is a check (#895).
   - **The Arcane Cooking Pot** is the one magic pot. Its dishes take Iron's essences, vials and elixirs, and some need
     the player to know a school (`required_school`). Farmer's Delight's pot stays the plain one and pays Cooking XP.
     The foods are in `exile/foods/farmers_spell.json`. The Recipe Tome is Gluttony's spellbook, baked from dough.
     Its ember stone family is decor at Act 4, and the Wisdomwood cabinet is a Farmer's Delight cabinet in a new look.
   - **Cut:** seven knives and blades, the ladle and the fork, and the chef's armour (rule 6). Its upgrade orbs and
     affinity and Foodgeist rings (rule 2, as Iron's are). The Cindersoul stove (a second stove, as Goety's Delight's)
     and the tattered scrap only it used.
6. **AppleSkin: keep (Ian), both sides.** This reverses the earlier "the HUD is ours"
   ([games-and-mods](../inspiration/2026-11-29-games-and-mods.md)). Saturation and exhaustion now show on the hunger
   bar and in food tooltips. Check it draws beside our HUD (#895).
7. **Chat Notify: keep, client only.** It pings when your name is said in chat. No other mod does this, and it adds
   no content.
8. **Async: on trial (Ian), server only.** It ticks entities in parallel. Its only 1.21.1 build is an alpha, so it
   gets measured against MSPT and the log before it stays (#896). The two mods it declares incompatible (Open Parties
   and Claims, Moonrise) aren't in the pack.

## Left out

9. **Grappling Hook Mod: cut, one mod per job.** ParCool's grappling hook owns grappling at Agility 60, and Create
   SA's whisk is already merged into it.
10. **Trackwork: out.** Its builds are Forge 1.18.2 and 1.20.1 only, and it runs on Valkyrien Skies 2, which the pack
    doesn't use. Create Aeronautics bundles Offroad (wheels and suspension on Sable), which does the job.
11. **Convenient Name Tags: port into Exile Core (#897).** It is Fabric only and stops at 1.20.1. Renaming a name tag
    from the hand, with no anvil and no XP, is a small feature of our own. Other items still go to the anvil.
