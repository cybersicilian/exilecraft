[← Friendsgiving 2027 design bible (index)](../01-design.md)

## Style guide

Every piece of content, ours or a third party's, should look, read and sound like one world. Third-party content is brought in line with a pack resource pack (textures, models, names, item text) and, for forks, at the source.

### The world in one paragraph

Long ago the stars fell: the Starfall. Their power, Resonance, sank into the ground, and the old artificer order learned to draw it out with machines. Their works ruined and their order scattered, you arrive as an exile with nothing. Every power in this world, from a spell to an enchantment to a jetpack, is Resonance worked by a machine you built. One star never fell. The Hollow Star has hoarded the Resonance the others gave up, and everything you build points at it.

### Look

- **Physical and made by hand.** Machines show how they work: gears, belts, pistons, glass windows onto moving parts, glowing heat. Nothing is a featureless box with a GUI.
- **Materials tell the act.** Each act has a signature material and colour, so you can tell an item's act at a glance.

| Acts | Signature look |
| --- | --- |
| 0 to 1 | Wood, stone, rope, raw copper; warm browns |
| 1 to 3 | Brass, copper, riveted iron, leaded glass; Starglass's pale gold glow |
| 4 to 5 | Blackened iron, cobalt blue, molten orange; foundry soot |
| 6 | Sculk teal, echo crystal, bone white |
| 7 | Nether Star white-gold, obsidian, polished steel |
| 8 to 9 | Enamel white, chrome, deep-space violet, CelesTech's optics |
| 10 | One look per Reach: brass clockwork, kiln red, storm blue, prismatic white |
| 11 | Void black with the Hollow Star's cold, hungry light |

- **Resonance has one colour.** A soft blue-white glow, the same everywhere it appears: in an enchanted tool, a magic machine, a flask, a spell. If something glows that colour, it's Resonance.
- **Textures are 16×16,** vanilla-plus in shading, with no high-contrast outlines. Mods whose art clashes get retextured in the pack resource pack.

**The sky tells the story.** Act 0 has a sparse starfield, with dark gaps where stars fell. The Hollow Star is always visible, and it looks hungrier with each act. After the Tolling Ring falls, Starfall nights begin and shards come down. Those shards stay a curiosity until Act 3, when processing and Arcana can refine them into Resonium (see Chemistry). Later, the old artificers' constellations appear, shaped like machine signs. Each Reach and the Dark Realm has its own sky. The art thread's batch 10 draws these.

**Motion and depth.** Blocks and items may use animated textures, glow layers (emissive, so they read in the dark and under shaders) and 3D models where a flat sprite would undersell them. Entities use keyframe animation. All of it follows the look-by-act table and is checked at GUI scale 3 and under the default shader. The art thread's batch 11 draws these.

### Naming

- **Plain, physical words.** Name things for what they are or do: Tuned Core, Gearwork Heart, Keeper's Crucible, power hammer. No sci-fi jargon (no "quantum", "nano" or "omni"), no fantasy filler (no "mystic" or "arcane essence").
- **Bosses** take "The" plus a noun phrase that says what they are: The Tolling Ring, The Escapement, The Arc Tyrant.
- **Places** take "the" plus a plain noun: the Dissonance, the Kiln, the Descent.
- **Mods we write** are named "Exile" plus one word (Exile Core, Exile Tinkers, Exile Frontier, Exile Commons). Mod ids use underscores (exile\_core).
- **Renames.** Third-party items whose names break the voice are renamed in the pack's language files, and the old name goes in the tooltip's second line so wikis still help.
- **Sentence case** for every item and block name in lists and UI, except proper names.

### Lore voice

- The Artificer's Ledger is written by the old artificers to whoever comes after: practical, a little weary, proud of their work. Think of an engineer's notebook with marginal notes, not a prophecy.
- Short sentences. Concrete detail over adjectives. Humor is dry and rare.
- Lore never contradicts mechanics. If the Ledger says the Splinter Core hums, it hums in game.
- Town folk speak plainly and about their own lives and trades.

### Storytelling and lore books

The world tells the story by where things stand. Relay pylons point toward the Foundry. Survey posts, tuning towers, workshop ruins and sealed vaults mark the old artificers' work, act by act. The world generation thread places them (spec in the repo, `docs/worldgen.md`, #46), and every worldgen change is judged by eye first, with a screenshot tour.

Lore books are found in the world, in three kinds: journals, field notes and treatises. Each is written in the lore voice above.

- **The Library.** Reading a book for the first time logs it in the Ledger's Library, with a mark on the map where you found it. The Ledger is a book held in first person, so there is no menu.
- **Treatises teach.** A treatise raises its skill by one level the first time each player reads it. There are five per skill, spread across the acts. The level is given directly, so it bypasses the meals × home multiplier and needs no calories.
- **Who does what.** Exile Core owns the book item (driven by book JSON), the Library and the treatise effect (#45). The world generation thread places the books and writes the first set.

### Item text

Every item has the same tooltip order:

1. Name, coloured by rarity (Apotheosis's colours).
2. Act and level: "Act 4 · item level 34".
3. What it does, in one line of plain words.
4. Stats and affixes (generated).
5. One line of lore in grey italics, at most twelve words, and only on items that earn it (cores, keys, boss drops, uniques).

The act line is the most important part: it tells players at a glance where an item belongs on the map.

**Units.** Every quantity uses SI units with a prefix, so a number shows at most three significant figures: 4 MJ, 90 kW, 1.6 MW, 250 mB, 165 °C, 600 Cal. There is a space between the number and the unit, and plurals are never used. Rates are per second, never per tick. No mod's own unit (FE, RF, su, burn ticks) appears on screen; see Units under What the pack removes.

### UI

- One pack theme across screens: dark parchment panels, brass trim, the Resonance blue-white for highlights.
- The Ledger (Exile Core's book and screen) holds every progression surface: skills, meals, home score, talents, the progression map, and objectives. There is no separate quest book.
- Numbers players need to plan with (multipliers, home score, pollution where you stand) are always one key away in the Ledger, never hidden in a debug screen.
- EMI is the one recipe viewer, and every recipe shows its act.

## Integration pass

Every system takes something from another and gives something back. This table is the check: a system with an empty column is a dead end.

| System | Takes | Gives | Owner |
| --- | --- | --- | --- |
| Skills and player level | XP from every action; the meals × home multiplier | Perks, talent points, perk-gated recipes | Exile Core |
| Meals | Crops, fish, animals; Create food machines | The meals half of the multiplier; garbage | Exile Core, food mods |
| Room scanner | Furniture value table, light, size, garbage in the home | The home half of the multiplier; town folk housing | Exile Core |
| Gear | Smeltery metals, boss cores, the forging step | Every tool, weapon and armor piece; tier gates | Exile Tinkers, Neo Tinkers' |
| Enchanting and affixes | Resonance from Arcana machines; gems | Tinkers modifiers through the bridge; accessory affixes | Exile Tinkers, Apotheosis |
| Create and addons | Ore, rotation | Processing, food, decor, the Gearward's gate | Create |
| Multiblocks | Rotation, then FE; ore | More output per ore; pollution; the Stellar Cannon | Oritech fork, Exile Core |
| Storage | Blocks in stockpiles, drawers and storehouses, or Act 7 Resonium AE2 cells; items in chests and AE2 | Autocrafting, logistics | AE2, Exile Core |
| Villages and economy | Coins, stockpiles, your relationships and objectives | Trades, services (or refusal), town folk | Exile Commons |
| Bosses, biomes, Reaches | Each act's tech | Cores, keys, exotic materials | Exile Frontier |
| Ore and worldgen | Nothing: it is the start | Every ore, by act | Ore data pack |
| Pollution and garbage | Machines, fuel, meals, broken parts | Pressure on crops, homes and village mood; recycling outputs | Exile Core |

**The weave: each tier's signature parts go into the next tier's.** A new tech tier is built from the one before it, never beside it: Oritech's first machine core is a ring of Create casing, AE2's inscriber starts on a Create press, CelesTech's structure assembler runs on an Oritech motor and an AE2 processor. Each tier still starts its ore chain from raw ore, so no step is done two ways (Create's crushed ore does not feed Oritech's fragment forge). The hand-off list is `docs/progression/weave.md`, written and checked by `tools/progression/check_weave.py` from `docs/progression/weave.json`.

### Gaps this pass found

Each gap has an owner and, where it's code, an issue in the pack repo.

1. **Second-wave keys.** The boss roster's row 9 says the three war engines each have "their own key". Keys now belong to the four Reaches, so the war engines should drop cores instead. Owner: the Terraria-track thread.
2. **Numismatics.** The plan's Create addon table kept Create: Numismatics as trade money. Coins replace it, so it leaves the roster. Fixed in the plan. (Its machines came back on the four coins on 29 Nov 2026, #507.)
3. **XP costs.** Apothic Enchanting, anvils and Create: Enchantment Industry all assume vanilla XP. The bridge in Exile Tinkers converts them to Resonance (pack issue #6).
4. **Stockpiles.** Both Exile Core and Exile Commons need them. Exile Core owns stockpiles and storehouses so they work without a village, and Exile Commons reads them.
5. **Pollution, garbage, inventory growth, farm limits and the mob-drop rule.** All are new Exile Core systems, filed as one pack issue.
6. **Fluids.** The water and lava source game rules and Create's infinite-fluid threshold are pack config, filed with the first wave of mods (pack issue #4).
7. **Ores for the Reaches and the second wave.** The ore table has no rows for them yet. Owner: this bible's ore table, once the Terraria-track thread names the materials.
8. **Coin minting.** Where coins first enter the world (boss and map drops, town folk wages, sales) isn't settled. Owner: the villages thread.

### Later: dynamic content hooks

Ian wants a hook system so AI-generated content (bosses, items, town folk, Ledger objectives) can be added later. It isn't built now. To keep the door open, everything we write is data-driven: registries load from data packs, value tables (furniture, materials, prices) are JSON, and Ledger objectives are data, not code. When the hook comes, it adds content through those same files, validated against this bible's numbers and style. Filed as a later milestone in the pack repo.

**One judge service in Exile Core.** Towns are freeform, so the villages thread asks a model (Jev, sparingly) to name a room's type from the room scanner's compact summary: size, furniture by category, top materials, work blocks, light, windows and doors. Exile Core hosts that as one shared service: a question type, the summary and an answer schema go in, and a cached, validated answer (or nothing) comes out. It runs on the server only, reads its key from the server's environment (set by the host's launch script from Ian's Secret Manager, never in the pack or the repo), shares one daily call cap across the pack, and always falls back to the rules. The dynamic content hooks will use the same service and the same budget. To feed it, the furniture table gains a room-type hint per piece, and room types grow to the twelve in the villages section.
