# Magic family: Iron's Spells 'n Spellbooks, Iron's Lib, Create: Enchantment Industry, Patchouli, GuideME

Audited 29 Nov 2026 against the Magic tab (#89), design.md "What the pack removes" and "Magic is rooted in tech". The
ledger is `docs/progression/ledger/magic.csv` (328 rows; every id of the five namespaces covered). The generators are
re-runnable from the content index: the recipe, tag, loot and worldgen files were written by a script, so a mod update
can be re-audited the same way.

## What was checked

- Iron's Spells 3.16.4: 337 items, 29 blocks, 262 recipes, 120 loot tables, 9 structures, 2 biome modifiers, the
  school focus tags, the alchemist cauldron recipes, the loot modifiers that inject into vanilla chests and mobs, and
  `irons_spellbooks-server.toml`. Spell ids are not in the content index (only items, entities, effects, fluids).
- Create: Enchantment Industry 2.4.2: 30 items, 43 recipes, its four configs.
- Iron's Lib (2 Patreon blocks), Patchouli (9 book items), GuideME (the AE2 guide item).

## The act ladder

The act-by-act pass of design against build is [../magic-by-act.md](../magic-by-act.md) (#368).

| Act | What opens |
| --- | --- |
| 1 | Inscription table and scroll forge (brass, Arcana 5); scrolls (pages); common ink in a Create mixer; evocation (bell shard or brass sheet) and lightning (bottle o' lightning or redstone) schools; arcane cloth (loom) |
| 2 | Ironbound Tome (the Field tome stand-in, silver, Tailoring 10); uncommon ink (silver); ice, nature (spore blossom), holy (divine pearl) schools; ward rings in silver; evoker fort, ice spider den, icebreaker, mangrove hut, mountain tower |
| 3 | Rare ink (lapis); Liquid Resonance (interim: amethyst + lapis in a heated mixer); printer |
| 4 | Fire school (blaze rod); blaze enchanter, enchanting templates (spout), grindstone; pyromancer tower, ancient battleground |
| 5 | Grimoire stand-in (Enchanted Spell Book, cobalt); epic ink (cobalt, superheated); blood school; the Dead King (catacombs) and Tyros (Nether citadel); blaze forger, gem cutter |
| 6 | Eldritch school (echo shard, knowledge fragments) |
| 7 | Legendary ink (certus quartz); affix augmentor |
| 8 | Ender school (popped chorus, shulker shell); Codex stand-in (Ancient Codex, platinum); portal frames and the pocket dimension; brass bookshelf, infuser, ender woven bag |

Bosses and where they spawn: **the Dead King** (Act 5) in the Catacombs' throne room (overworld hills, forests, taiga,
plains; spacing 72), re-summoned with the phylactery; **Echo of Tyros** (Act 5) in the Citadel in the Nether (bastion
biomes), called with the Cinderous Soulcaller; the Ancient Knight guards the Citadel. Mages: archevoker and magehunters
(evoker fort, 2), cryomancer (mountain tower, 2), apothecarist (mangrove hut, 2), ice spiders (dens and snowfall
patrols, 2), pyromancer (tower, 4), necromancers and cultists (catacombs only, 5).

## What the data pack, configs and Core data change

Data pack `datapacks/exile-progression/data/{irons_spellbooks,create_enchantment_industry,irons_lib}/` (289 files, plus `data/c/tags/fluid/experience.json`):

- **188 recipes removed**: all Iron's armor, staves and weapons, the 11 loose spellbooks, runes, upgrade orbs, the
  arcane anvil, number rings, mithril, arcane ingot, pyrium-to-ancient-debris, wisewood shelves, the Patchouli book,
  the cauldron's ink brews; CEI's experience nugget/block/bottle/cake recipes, lantern, hatch, super experience and the
  classic enchanter; the two Iron's Lib Patreon blocks.
- **20 recipes rewritten or added**: inscription table and scroll forge (brass, glass, no crying obsidian), the three
  kept tomes (silver, cobalt, platinum; each rebinds the one before), five ward rings (silver), chronicle and portal
  frame (electrum, platinum), five inks as `create:mixing` (ink sac + redstone; then silver, lapis, cobalt, certus);
  CEI's enchanting template now spouted from a brass sheet and 250 mB, an interim Liquid Resonance mixer recipe, and
  the gem cutter on tags.
- **Tags**: the scroll forge's school reagents set by act (`irons_spellbooks:{evocation,lightning,nature,ender}_focus`;
  fire, ice, holy, blood, eldritch keep theirs, which already sit on their acts); `patchouli_drop` emptied.
- **Worldgen**: Iron's mithril ore feature and natural overworld necromancer spawns set to `neoforge:none`.
- **68 loot tables**: every tool, weapon and armor out (vanilla and Iron's); emeralds become coins at 100 copper an emerald, diamonds
  below Act 6 become coins; unfiltered scrolls split into one entry per school open at the table's act (weights kept so
  the scroll share is unchanged); school-filtered scrolls past their act fall back to evocation; scroll quality capped
  by act (0.3 / 0.55 / 0.75 / 0.9 / 1.0, matching the ink ladder); ink sub-tables re-pointed so no chest beats its act.
  The tables injected into vanilla mobs lose the blaze book, dragonskin, hogskin and evoker book.

Configs: `pack/config/irons_spellbooks-server.toml` (cauldron potion brewing off, wandering trader trades off,
scroll merging off, griefing off, priest house weight 0), `pack/config/create_enchantment_industry-server.toml`
(no deployer or crushing-wheel XP, no enchanted-book printing, no over-cap levels, no lightning super-XP),
`pack/config/create_enchantment_industry-common.toml` (classic enchanter pinned off).

Exile Core data: `machine_xp/create_enchantment_industry.json` (Engineering build XP for 9 machines),
`furniture/irons_spellbooks.json` (9 blocks), `foods/irons_spellbooks.json` (cooked ice spider egg).
`skill_xp/irons_spellbooks.json` still pays Mining for `#c:ores/mithril`; harmless now that mithril never generates,
left alone.

## Cuts and what replaces them (full list in the ledger)

- Iron's armor sets: Tinkers armor and modifiers. Iron's staves: Tinkers-built foci (graybeard staff = Gale staff,
  artificer's cane = Spark wand, ice staff = Frost needle, rod o' lightning = Stormwire rod, pyrium staff = Ember brazier,
  blood staff = Grave lantern, staff of the nines = Lodestone staff, hither-thither wand = Void staff); spellbooks cast
  until foci exist. A focus name is a name for one, not an item: a school's wand or staff is any Tinkers wand or staff whose
  crystal takes that school, and its pages are its spell cards (Ian, 2026-12-11, #1831). Iron's swords and crossbow: Tinkers weapons.
- 11 loose spellbooks and the slot upgrade: the three-tome ladder. Arcane anvil, upgrade orbs, runes, number rings and
  talismans: Channeling's flat bonus and the Magic tab's verb accessories.
- Mithril (ore, raw, ingot, scrap, weave), arcane ingot, arcane salvage: silver, electrum, platinum.
- Wisewood shelves: Apothic shelves and the brass bookshelf. Patchouli and GuideME books: the Ledger (#51).
- CEI lantern, hatch, XP cakes, super experience and its template, the classic enchanter and handbook: Liquid
  Resonance from machines, one Blaze Enchanter. Priest and priest house: Exile Commons townsfolk and pools.

## Hooks needed (each ready to become an issue)

Each: title line, then what, why, where, done when.

1. **Liquid Resonance: real source and look**
   What: CEI's `create_enchantment_industry:experience` is renamed and retextured Liquid Resonance, and its source becomes
   Resonium and the Resonance machines. Why: design.md "What the pack removes"; the amethyst + lapis mixer recipe is a
   stand-in. Where: resource pack (#32), `data/create_enchantment_industry/recipe/mixing/liquid_resonance.json`.
   Done when Resonium's machine makes it and the stand-in recipe is gone. **State** (#121 audit, 2026-12-09): reframed by
   Ian (2026-12-05, #2387): Experience Lanterns harvest it from what orbs would carry, and 4 Resonance Berries mix it;
   the name and look are #32. The amethyst + lapis mixer recipe stays as the interim source until Resonium is an item
   (#948). Ledger row flipped to keep (#2644).
2. **Blaze Enchanter and Forger through the Tinkers bridge**
   What: their enchantments land as Tinkers modifiers. Why: Apothic Enchanting is automated by CEI through the bridge.
   Where: Exile Tinkers (#81). Done when a belt-fed blaze enchanter applies a bridged modifier to a Tinkers tool.
   **Done** (#2499): their books become Tinkers modifier crystals at the vise (Exile Tinkers vise/WorktableWork).
3. **Iron's mana reads Exile Core stats**
   What: `max_mana` and `mana_regen` come from Core stats (gear traits, implants, Resonant Soul). Why: mana is Resonance
   the body holds (Magic tab). Where: Exile Core compat (#81, #19). Done when only Core changes the mana pool.
   **Done** (#2499): Exile Core compat/irons/IronsResonance; capacity from focus picks and any gear or implant naming it.
4. **Inscription refuses a school before its act**
   What: the inscription table won't bind a scroll whose school opens after the player's act. Why: loot boss scrolls
   (the Lich's blood spells at Act 4) can reach a player early; casting once is fine, binding is not. Where: Core hook on
   Iron's inscription (#89). Done when an early fire scroll casts but won't bind. **Done** (#121): `CircleGate.mayBind`
   reads the school's act against the player's act (the Ledger's leads); GameTest `ironsFireScrollWontBindBeforeItsAct`.
5. **Channeling and Arcana XP from Iron's Spells**
   What: casting trains Channeling; writing scrolls and inscribing trains Arcana. Why: nothing trains them yet
   (docs/wiring.md). Where: Exile Core compat on Iron's cast and inscribe events (#99). Done when each action pays XP.
   **Done** (#99): IronsSpellcraft.onCast and onInscribe pay through ActXpTable.
6. **Tomes and foci replace Iron's books and spell wheel**
   What: Field tome, Grimoire, Codex and the wands and staves become Exile Tinkers items (the Tinkers sky, earth, ichor
   and ender staffs are the focus bases, per gear); the three Iron's stand-in books are then cut. Why: Magic tab. Where:
   Exile Tinkers (#89, #38). Done when a tome turns pages by scroll wheel and the stand-ins are cut.
   **Settled** (#89, #2499): the three Iron's books stay as the tomes (recipes rewritten), the spell wheel is how a
   tome's pages turn (SpellWheelKitMixin, #340), and Iron's staves are cut for Tinkers foci.
7. **Retire Iron's alchemist and blood cauldrons**
   What: elixirs, fire ale, caster's tea, ice venom and blood vials become Exile Core draughts and coatings. Why: one
   brewing system. Where: Exile Core alchemy (#63, PR #87). Done when both cauldrons are cut and nothing needs them.
   **Settled** (#216, #2499, #2500): the alchemist cauldron is hidden (scroll washing is Core's cauldron); the elixirs,
   fire ale and caster's tea are cut for draughts and flasks; the blood cauldron stays, the blood vial's only source.
8. **Arcane essence becomes Resonium salts**
   What: merge `irons_spellbooks:arcane_essence` into Core's Resonium salts. Why: one Resonance reagent. Where: Core
   items (#81), magic ledger. Done when essence is a `merge` row with a working conversion.
   **Settled** (#2499): essence is kept as Iron's one reagent; folding it waits on Resonium salts as an item (#948).
9. **Per-spell config by act**
   What: dump Iron's spell ids and write `data/irons_spellbooks/irons_spellbooks_spell_config/<spell>.json` where a spell
   breaks a rule. Why: the content index has no spell ids; nothing was written blind. Where: a dev instance (#3).
   Done when every spell has a school and act, and rule-breakers are disabled. **Settled** (#2647): the 115 spell ids
   come from the jar's lang file. A spell keeps Iron's own school, and its act is its scroll's (scrolls come by act through
   the rebuilt loot tables), so no per-spell act file is needed. Teleport, Recall and Portal are off
   (`data/irons_spellbooks/irons_spellbooks_spell_config/`), by #29's no-teleport rule; the short blinks stay.
10. **Iron's lore books in the Ledger**
    What: chronicle, ruined, chained and unchained books and the archevoker logbook log as Ledger lore. Why: guide and
    lore books live in the Ledger. Where: Exile Core Ledger (#45). Done when reading one logs it. **Open**: #45 closed
    with the Ledger's own books. **Settled** (#2647): a book file may name another mod's item
    (`exile/books/irons_*.json`), and LoreBooks logs it when the item is picked up or used.

## Requests to other families

- **create-core**: cut or retexture `create:experience_nugget` and `create:experience_block` as Resonance; nothing in
  CEI makes or uses them now.
- **gear**: Tinkers foci (focus head, shaft, binding) and whips; armor traits that carry mana capacity (the job Iron's
  armor did) and school wards; a "spellbound" weapon modifier for the cut spell-on-hit swords; an autoloading crossbow
  modifier. The Apothic bridge (hook 2).
- **bosses**: give the Dead King and Tyros a core, a Tinkers material and a trophy part on the Act 5 row; their old
  unique drops (Necronomicon, blood staff, decrepit scythe, divine soulshard) are gone. Keep the Catacombs and Citadel
  under Lootr like other structures.
- **world generation** (ore data pack, #106): place no mithril; put Iron's structures in their act ring (evoker fort,
  ice spider den, icebreaker, mangrove hut, mountain tower in Act 2 land; pyromancer tower Act 4; catacombs Act 5).
- **vanilla**: `data/minecraft/recipe/alchemist_cauldron/soak_crying_obsidian.json` (an Iron's recipe in the minecraft
  namespace) makes crying obsidian from obsidian, a second source; remove it if crying obsidian stays a Nether find.
  Vanilla potions still appear in Iron's mangrove hut and end city loot.
- **materials**: confirm `#c:plates/brass`, `#c:ingots/silver`, `#c:ingots/electrum`, `#c:ingots/cobalt`,
  `#c:ingots/platinum`, `#c:gems/lapis`, `#c:gems/certus_quartz`, `#c:dyes/black`, `#c:ender_pearls` resolve. Decide
  whether pyrium (Tyros' trophy metal, kept only for the statue and disc) gets a row or merges into Scorchsteel.
- **storage**: GuideME's item is hidden; AE2's guide stays reachable by its key.

## Wave 2 (29 Nov 2026)

- Holes: `check_holes.py --family magic` is at zero. Disabled the timeless slurry fill/empty recipes (4), the
  invisibility elixir brew (needed the cut shriving stone) and hogskin to leather.
- R10: `data/c/tags/fluid/experience.json` adds CEI's experience fluid (still and flowing) to `#c:experience`;
  `experienceVaporizeOnPlacement = false` keeps it a placeable fluid for AE2's transforms. Sophisticated Core's
  `xp_still` is also in that tag (storage: it fills only from player XP, which no longer exists).
- R7 (create-core cuts Create's XP nugget and block) matches: nothing in CEI makes or uses them.
- Twilight's Lich scepters: the Lich drops two scrolls from `irons_spellbooks:entities/lich_scrolls` (Magic Missile, Ray
  of Siphoning, Raise Dead, Fortify; quality 0.3 to 0.75), one sub-table per spell so a wrong spell id only empties its
  own table (Magic Missile's id is verified from Iron's loot; the other three are Iron's ids from memory). **Twilight
  must add** `{"type": "minecraft:loot_table", "value": "irons_spellbooks:entities/lich_scrolls"}` to its
  `twilightforest:entities/lich` table: that file is twilight's partition, so I didn't edit it. The peacock feather fan
  and traveller's gear stay twilight's; the Magic tab accessories are ours and not built, so there's nothing to merge yet.
- Materials confirmed the tags resolve and that pyrium stays an Iron's item (as done). `soak_crying_obsidian` stays (vanilla).
- Generators saved in `tools/progression/generators/magic/` (`magic_gen.py`, `magic_ledger.py`; run with `python3 -I`).

## Wave 3: consolidation (29 Nov 2026)

Merges (4), cuts (2), folds (0):

- **Cinder essence into blaze powder** (merge). Both are the Act 4 blaze-drop fire reagent. The fireward ring, citadel
  map, cinderous soulcaller and alchemist cauldron recipes now take `minecraft:blaze_powder`, and the five loot tables
  that dropped essence (Tyros, Ancient Knight, citadel spawner, battleground burial) drop blaze powder.
- **Pedestal into `supplementaries:pedestal`** (merge). The same stone-brick display block. Iron's recipe is off and its
  block (still in Iron's structures) drops Supplementaries' pedestal.
- **Firefly jar into `twilightforest:firefly_jar`** (merge). Twilight owns fireflies, and its jar holds a caught one;
  Iron's was a crafted copy. Recipe off; the block drops Twilight's jar. The Act 1 decor light goes; plenty of lamps remain.
- **Book stack into `supplementaries:book_pile`** (merge). Placing books does the job. Recipe off; the block drops books.
- **Icy fang and ice venom vial** (cut). They only fed the cut boreal blade and Frostbranded book; coatings are Exile
  Core's (#63). Their five cauldron and Create fill/empty recipes are off; the ice spider and den no longer drop them.
- Furniture data drops the three merged blocks.

Kept, each with a different job:
- Brazier: Iron's is the craftable one (Act 1); `twilightforest:brazier` is a structure block with no recipe (Act 7).
- Disc fragment and the music discs: each makes or plays its own song.
- Infused dragon's breath: CEI's fluid is the liquid form of `apothic_enchanting:infused_breath`; the spout and drain
  convert between them.
- Enchanting template (listed as a dead end): it isn't a recipe input, but the Blaze Enchanter takes it in-world to
  set what it enchants.
- Beyond the script: the printer (written-book copying), mechanical grindstone (disenchanting) and blaze enchanter
  (Apothic table) each automate a by-hand job faster. Rule 1 allows a faster machine for the same recipe.

The bosses family's Dead King and Tyros pools (necrotic and blazing bone, gold coins) are kept in
`tools/progression/generators/magic/boss_pools.json`. The generator appends them, so a re-run no longer drops them.
Twilight wired `lich_scrolls` into the Lich.

## Design calls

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

Unverified: `priestHouseWeight = 0` (its allowed range isn't printed in the config); the effects of the kept loot-only
accessories (betrayer signet, wicked bone ring, lurker ring, warding amulet, resonance charm) are assumed to be verbs.

## Look-alikes, 1 Dec 2026 (#1403, phase 2: the Magic pillar)

Hexalia arrived on 1 Dec; its same-named pairs and Create Enchantment Industry's were read in the index and the jars.

- **Hexalia's candle skulls merge into Amendments' candle on a skull (rules 1 and 4).** `hexalia:candle_skull` and
  `wither_candle_skull` were a candle crafted over a skull; Amendments already puts any candle on any placed skull in
  the world. Nothing in Hexalia's code uses them (registration, render layer and datagen only). Recipes off; the
  Herbalist Hut's one drops a skull and a candle.
- **Hexalia's salt block merges into Cultural Delights'.** It was nine of the same unified salt packed, and its own
  loot table broke it into one salt. Cultural Delights' grows salt spikes and generates. `hexalia:salt` now has its
  own `merge` row to ChemLib's sodium chloride (Almost Unified, through `#c:salt`), as the other salts have.
- **Hexalia's ritual brazier is not Ars'.** It holds one offering and its salt for Hexalia's ritual table (each
  offering in its own brazier within 8 blocks; `verdant_grimoire` entries in the jar). No recipe makes it: the athame
  prefab's Ritual Edge trait carves it from a plank block (`RitualEdgeModifier`). It has its own row and verb now.
  Open for Ian: the ritual table is a second assemble-around-a-core station beside the apparatus (magic-roots,
  Shape); the default stays keep, because it is paid in grown crops and salt at Act 1, not in Source at Act 4.
- **The silk idol is covered.** `data/hexalia/recipe/silk_idol.json` takes four `butterflies:silk` in place of the
  cut `hexalia:silk_fiber` (and `cobweb_from_fiber.json` likewise).
- **Create Enchantment Industry.** The enchanting template is no dead end: the Blaze Enchanter writes enchantments
  onto a blank one and the Blaze Forger applies, merges or strips it (its row has the verb). Infused dragon's breath
  is the fluid form of Apothic's bottle (250 mB each way), not a second item. Its printer and ComputerCraft's, and
  Ars' redstone relay and ComputerCraft's, are different machines with one name.
- **Iron's brazier and Twilight's** are as recorded: Iron's is crafted (a campfire and iron nuggets), Twilight's has
  no recipe.
