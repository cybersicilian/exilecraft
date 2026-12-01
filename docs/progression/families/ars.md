# Ars family: Ars Nouveau (with Nuggets and Infiniverse)

Audited 29 Nov 2026 against [../magic-roots.md](../magic-roots.md) ("The Resonant Art", #382). Ars' job there is
**composed utility**: forms, utility effects and augments combined in the spell book, plus the Source jar (a vessel),
the enchanting apparatus (the one assembly station, Act 4), the scribe's table (glyphs) and the one ritual system
(brazier and tablets, Act 5). Fighting is Iron's Spells' job, summoning is Iron's summons and our constructs, and
infusing one item is Botania's mana pool. The ledger is `docs/progression/ledger/ars.csv` (361 rows; all 465
`ars_nouveau` item and block ids covered; Nuggets and Infiniverse register none). The ledger generator is the source of
the Ars Nouveau rows (#1292); the data pack generator is retired (#1293: the data pack and configs are hand-kept, and
`recipe_rules.py` folded many of its files):

```
python3 -I tools/progression/generators/ars/ars_ledger.py --index <content-index>   # ledger, with a coverage check
python3 -I tools/progression/generators/ars/ars_ledger.py --check                   # fails when ars.csv has drifted
```

`ars_data.py` holds the decisions both read (glyph table, pool infusions, recipes off, rewrites).

## What was checked

- Ars Nouveau 5.13.5 (content index `ars-nouveau.json` and the jar): 447 items, 200 blocks, 709 recipes (21 types), 188
  loot tables, 39 worldgen entries (7 biome modifiers, the wilden den structures, archwood trees and forest biome, the
  planarium's jar dimension), 220 tags, the dungeon-loot global modifier, 3 enchantments.
- Glyph defaults read from the classes with `javap`: each glyph's tier (`defaultTier`, ONE unless overridden), starter
  flag (Break, Harm, Projectile, Self, Touch), Ars school and mana cost. Glyph ids are `glyph_<name>` (GlyphLib).
- Configs read from `setup/config/*.class`: common (`ars_nouveau-common.toml`), server, startup, client, and the
  per-glyph **server** configs that `GlyphRegistry.registerSpell` registers at `config/ars_nouveau/<glyph id>.toml`
  (`[general] enabled, cost, starter, per_spell_limit, glyph_tier`).
- `DungeonLootTables`: the global modifier adds source gems, critter shards, warp scrolls, mana potions, spell arrows,
  the three discs and caster tomes to 15 vanilla chests from Act 0.
- Botania's `mana_infusion` format (input, mana, output, optional `catalyst` block) from the Botania jar.

## The act ladder

| Act | What opens |
| --- | --- |
| 0 | Archwood (the wood set, trees and forest biome), sourceberries, archwood fruit pods; wilden dens' mobs can be met but drop only reagents |
| 1 | Item detector (glass, observer) |
| 3 | **Source gem** (Resonium infused in the mana pool); the seven **essences** and **magebloom** seeds (mana pool); **novice spell book** (book, two source gems, two bronze); **scribe's table** and **Source jar** (each needs a source gem); 35 tier I glyphs; sourcestone decor; turrets (basic, rotating); runic chalk, ring of potential, dowsing rod, worn notebook, annotated codex, parchment; **amethyst golem** (new charm recipe); **wilden dens** (hunter, stalker, defender: horn, wing, spike) |
| 4 | **Enchanting apparatus** (steel), arcane core; Ignite (the fire reagent); jump ring, enchanter's mirror and eye, jar of light, decor blossom, dominion wand, spell and timer turrets, spell prism, scryer's crystal, source lamp |
| 5 | **Apprentice book** (cobalt, obsidian, source blocks, blaze rods); 16 tier II glyphs; **ritual brazier** (cobalt) and tablets: awakening (weald walkers), cloudshaping, moonfall, sunrise, flowering, scrying, restoration, sanctuary, gravity; **Wilden Chimera** (ritual of wilden summon with spike, horn and wing): gold coins, a disc half the time, the wilden tribute |
| 6 | Scryer's oculus and scroll, spell sensor, focus of block shaping (diamond and sculk); Sense Magic (eldritch) |
| 7 | **Drygmy** (charm needs certus quartz); the infinite rituals (animal summon, conjure island x2, forestation, fertility, containment) and the containment jar, all with certus; Conjure Water (places water sources) |
| 8 | **Archmage book** (ender reagent, platinum, nether star, wilden tribute); 10 tier III glyphs and the ender glyphs (Blink, Ender Inventory, Intangible); **warp scroll** and the ritual of warping |

Glyph act = the latest of its book tier (I 3, II 5, III 8), its school's act and any late material. Each glyph's row
says which. Kept school glyphs and their reagent (`irons_spellbooks:<school>_focus`): fire (Ignite, Smelt, Firework),
ice (Freeze, Bubble, Conjure Water), nature (Grow, Snare), evocation (Gust, Wind Burst, Launch, Gravity, Wololo), holy
(Dispel), ender (Blink, Ender Inventory, Intangible), eldritch (Sense Magic, Rewind).

## What the data pack and configs change

Data pack `datapacks/exile-progression/data/ars_nouveau/` (467 files):

- **Recipes off (~350)**: all 96 apparatus enchanting recipes, 50 caster tomes, 26 crush recipes, the imbuement
  chamber and its 13 recipes, sourcelinks, relays, robes, weapons, threads, number accessories, potion items, cut
  workers and their charms, shards and cosmetics, filter scrolls, XP gems, budding conversion, alakarkinos sifting,
  the two dispel-for-loot recipes, the stable warp scroll and planarium, seven ritual tablets, essence conversions that
  duplicate Botania's alchemy catalyst or break an act (end stone, soul sand, magma, fire charge, water bucket), dye
  recipes for cut gear, the 21 cut glyphs, and four alternate recipes (rule 1: worn-notebook novice book, moonfall,
  sunrise and wilden-summon alternates).
- **Mana pool infusions (9, new)** in `recipe/mana_infusion/`, type `botania:mana_infusion`, each with `mod_loaded`
  conditions on both mods: source gem from `#c:dusts/resonium` (5,000 mana); seven essences from a source gem, the
  element chosen by the catalyst block under the pool (20,000 mana each: air over white wool, abjuration over calcite,
  conjuration over Botania's conjuration catalyst, earth over rooted dirt, fire over magma, manipulation over the
  alchemy catalyst, water over packed ice); magebloom seeds from a sourceberry (2,000).
- **Glyph recipes (64 rewritten)**: `exp` 0 (no vanilla XP), the school reagent added, cut items replaced (iron tools
  and armour, flint and steel, fishing rod, emeralds, the relay splitter, starbuncle shards); Conjure Water takes
  certus.
- **Other rewrites (17)**: novice book, scribe's table, Source jar, amethyst golem charm (new), enchanting apparatus
  (steel for the diamond), ritual brazier (cobalt), containment jar (certus), warp scroll (ender reagent), six Act 7
  ritual tablets (certus), the apprentice and archmage book upgrades, and the drygmy charm (certus). Spell writing
  (3000) and warp-scroll copying (1000) pay Ars' own Source costs again, since pipes fill jars (#509).
- **Loot**: the dungeon-loot modifier never fires (its conditions match no table); the Wilden Chimera drops 6-10 gold
  coins and, half the time, one of Ars' three discs.
- **Worldgen**: starbuncle, gift starbuncle, whirlisprig and alakarkinos spawns set to `neoforge:none`. Archwood,
  sourceberries, drygmy spawns and wilden dens are untouched.

Configs (`pack/config/`): `ars_nouveau-common.toml` (no book at login, Chimera dive bomb doesn't break blocks,
`drygmyManaCost = 1000`, Ars' own, #509; `spawnTomes = false`), `ars_nouveau-server.toml` (`enableWarpPortals = false`),
`ars_nouveau-startup.toml` (`shadyVillagerEnabled = false`), and `ars_nouveau/glyph_<id>.toml` for the 21 cut glyphs
(`enabled = false`, `starter = false`), so they can't be cast even from an old book or tome. Harm was a starter
glyph; the novice book now starts with Projectile, Touch, Self and Break.

## Cuts and what replaces them (each with its reason; the ledger has one row each)

- **Sourcelinks (5)**: the garden (Botania's generating flowers) owns Draw; the vitalic one, Neo Vitae's blood altar.
- **Source relays (6, with the brazier relay)**: Create pipes and Botania's spreaders are the one carrier.
- **Imbuement chamber**: the mana pool infuses one item. Its recipes moved there (above); the spell arrows it made are
  cut with the spell bow.
- **Damage glyphs (10)**: Harm, Flare, Fangs, Cold Snap, Wither, Hex, Explosion, Lightning, Crush, Wind Shear. Iron's
  Spells owns fighting.
- **Summon glyphs (5) and Animate Block**: Iron's summons and our constructs own Summoning. Their summon mobs are cut too.
- **Heal, Invisibility** (repeat Iron's holy Heal and evocation Invisibility), **Fell** (Dynamic Trees is the one
  felling system), **Craft** (a crafting grid anywhere skips the stations, #20), **Infuse** (brewed potions aren't made).
- **Familiars and the binding ritual**; the **Starbuncle** (Create logistics), **Whirlisprig** (the Agricarnation),
  **Wixie** (Create's mechanical crafter and Exile Core alchemy), **Bookwyrm**, storage lectern and repository (AE2,
  Storage Drawers), **Alakarkinos** (sifting sand into archaeology loot would mint coins). Their shards, charms, hats,
  shades, plush, beds and filter scrolls go with them.
- **Ars enchantments** (mana boost, mana regen, reactive) and every apparatus enchanting recipe: Apothic Enchanting.
- **Robes, weapons, tools, threads, the alteration table and armour upgrades**: Tinkers.
- **Number accessories**: mana amulets, discount rings, the amplify and extend-time rings, the summoner's focus, the
  amulet of environment, and the dull trinket and mundane belt they're built on. **Belt of levitation** (flight waits
  for Act 9), **belt of unstable gifts** and **alchemist's crown** (potions), **void jar** (the backpack's void upgrade).
- **Potion flasks, jars, melder, diffuser and flask cannons**: Exile Core alchemy (#63).
- **XP gems and the ritual of disintegration**: no vanilla XP.
- **Warp portals, the stable warp scroll and the planarium**: Iron's portal frames and pocket dimension (Act 8). The
  one-use warp scroll stays.
- **Rituals**: binding (familiars), burrowing (a drill's job), challenge (raids on demand), flight (Act 9 tiara),
  harvest (the mechanical harvester), overgrowth (Grow and the Agricarnation).
- **Caster tomes** and the dungeon-loot modifier: Iron's scrolls are the loot spells; no Ars item in Act 0 chests.

## Hooks needed (each ready to become an issue under #382)

1. **Ars mana bar becomes Iron's pool** (Resonance Bridge adapter 1)
   What: Ars' mana capability reads and writes Iron's pool. Why: one bar in the body. Where: Exile Core compat,
   `mechanic:ars_mana_bar`. Done when casting an Ars spell lowers Iron's bar and Ars draws no bar of its own.
2. **Source jars get a Liquid Resonance face** (adapter 2). **Landed 2026-11-29** (#384, Exile Core `compat/ars/SourceJars`); the costs below are restored (#509).
   What: jars expose Source as Liquid Resonance (1 Source = 1 mB) to Create pipes, pumps, spouts and drains. Why: with
   sourcelinks, the chamber and relays cut, pipes are the only way Source reaches a jar. With them, turrets, the
   rituals of restoration, sanctuary, gravity, fertility and containment, and anything else that drains Source run. Where: Exile Core compat; `mechanic:source_in_jars`,
   `bucket_of_source`. Done when a pump fills a jar from a Resonance tank and the sanctuary ritual runs on it (the
   pack-run check is #632). Restored (#509): spell writing 3000, warp copying 1000, `drygmyManaCost` 1000, all Ars'
   own values at 1 Source = 1 R. The Botania and Neo Vitae apparatus recipes already carry costs (50 to 10,000).
3. **Glyph price in Resonance**
   What: the scribe's table charges Resonance for a glyph (Ars' 27/55/160 XP points by tier) through XpBridge (#81).
   Why: no vanilla XP; `exp` is 0 now so glyphs can be made at all. Where: Core compat on the scribe's table,
   `mechanic:glyph_xp_cost`. Done when a tier I glyph costs Resonance and can't be crafted without it.
4. **Skill XP from Ars** (adapter 3, #99)
   What: casting an Ars spell trains Channeling; crafting at the scribe's table, apparatus and brazier trains Arcana.
   Where: Exile Core compat. Done when each action pays its skill.
5. **One name** (#32): the resource pack renames Source to Resonance and the Source jar to the Resonance jar.
6. **The Ledger takes the worn notebook** (#45).

## Requests to other families

- **botania**: our 9 infusions use the pool with these catalysts under it: white wool, calcite, rooted dirt, magma
  block, packed ice and both of Botania's catalysts, all on a source gem, plus a sourceberry and `#c:dusts/resonium`
  with no catalyst. Please don't add pool recipes on those inputs. **botania and vitae**: recipes you move onto the
  apparatus pay Source at 1 Source = 1 R (hook 2 landed, #384).
- **vanilla**: the Ars jar adds `ars_nouveau:mana_boost`, `mana_regen` and `reactive` to `#minecraft:non_treasure`
  and `#minecraft:tradeable` (enchantment tags); drop them there so no table or trade offers them.
- **gear**: verbs from cut Ars gear for Tinkers modifiers: reactive (cast a stored spell on hit), the spell bow (an
  arrow carries a spell), threads worth keeping as verbs (gliding, high step, depths, feather fall).
- **bosses**: the Wilden Chimera (Act 5, summoned at the brazier) has coins and discs; a core, trophy or Tinkers
  material is yours to add to `ars_nouveau:entities/wilden_boss`.
- **world generation** (#106): wilden dens in Act 3 land; the archwood forest (TerraBlender, weight 2) in a ring.
- **decor**: Ars' redstone relay (wireless redstone) and createaddition's redstone relay share a name (consolidate.py
  lookalike) but are different blocks; the wiring work (#22) decides whether Ars' stays.
- **magic**: magic-by-act.md's ladder can add the Ars rows above (Act 3 novice book and tier I glyphs, 5, 8).

## Design calls (default applied)

1. **Pool costs.** At the fixed rate (1 Source = 100 mana) an essence would cost 200,000 mana and a source gem
   50,000, which would stall Act 3 on an early garden. Default: one tenth (essence 20,000, source gem 5,000,
   magebloom 2,000). Tune in play.
2. **Glyphs cut beyond the list.** Heal and Invisibility repeat Iron's spells, Fell repeats Dynamic Trees, Craft skips
   stations, Infuse has no potions to use. Default: cut. Snare, Bubble, Gust, Launch and Wind Burst are crowd control
   kept as utility; cut them too if they read as fight spells.
3. **Pocket dimension and portals.** Default: the planarium and warp portals cut for Iron's (Act 8); the one-use warp
   scroll kept as an ender verb.
4. **Essence catalysts.** Picked to read as the element (wool for air, calcite for abjuration, rooted dirt for earth,
   magma for fire, packed ice for water, Botania's two catalysts for conjuration and manipulation). Magma under a pool
   makes fire essence before Act 4, harmless since every fire glyph also needs the fire reagent.
5. **Sources with nothing to fill them.** Settled by hook 2 (#384): pipes fill jars, so spell writing, warp copying
   and the Drygmy pay Ars' own costs again (#509), and the Source-draining rituals and turrets run on a pumped jar
   (confirmed in the pack run, #632).
6. **Infinite rituals** (animal summon, conjure island, forestation, fertility, containment) moved to Act 7 with
   certus, not cut.
7. **Two routes to the golem.** The new Act 3 charm recipe, and the ritual of awakening (Act 5) still awakens budding
   amethyst into golems. Data can't split the ritual. Default: both stand.

## Not verified (needs a dev instance)

- That NeoForge reads the per-glyph server configs from `config/ars_nouveau/` before a world's `serverconfig/`, and
  that `enabled = false` removes a glyph from the book and from casting.
- That the dungeon-loot modifier codec accepts zero rolls and chances (only its conditions should matter).
- That the mana pool honours a vanilla block (wool, calcite, rooted dirt, magma, packed ice) as `botania:block`
  catalyst the way it does its own catalysts.
- `check_holes.py --family ars` reports 31 `empty-tag` lines and nothing else. Each is a vanilla or NeoForge `c:` tag
  (`#c:ender_pearls`, `#c:rods/blaze`, `#c:nuggets/gold`, `#c:obsidians`, `#c:dyes`, `#minecraft:fishes`...) or an
  Iron's focus tag whose members are vanilla items; this content index has no vanilla or NeoForge jar, so they read as
  empty. The magic family shows the same lines on this index. Re-run on the full index to confirm zero.
- Where Ars's spell entities, Lily and Nook come from in play (they have no item); recorded as kept technical rows.
