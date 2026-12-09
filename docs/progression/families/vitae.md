# Vitae family: Neo Vitae (Blood Magic) and Modonomicon

Audited 29 Nov 2026 against [../magic-roots.md](../magic-roots.md) ("The Resonant Art"), the rewrite that guts competing
and complex mechanics. Neo Vitae's job there: the blood **Draw** (pay in health, get Resonance) and the **held-toggle**
sigils. Everything else it does is cut or moved to the one station that owns the job. The ledger is
`docs/progression/ledger/vitae.csv` (269 rows; all 727 neovitae and 6 modonomicon ids covered). Both generators are in
`tools/progression/generators/vitae/` and re-run from the content index:

```
python3 -I tools/progression/generators/vitae/vitae_ledger.py --index <index>   # writes vitae.csv, prints uncovered ids
python3 -I tools/progression/generators/vitae/vitae_gen.py --index <index>      # rewrites data/neovitae/** from the csv
```

**For the lead:** README's Families table has no `vitae` row, so `build.py --coverage vitae` and
`check_holes.py --family vitae` find no namespaces. Add `| vitae | neovitae, modonomicon |`. Run with that row patched
in, coverage is complete and `check_holes` reports zero holes for vitae.

## What was checked

- Neo Vitae 1.21.1-1.1.54 (jar and content index): 718 items, 240 blocks (725 ids plus model variants), 771 recipes in
  31 types, 118 loot tables, 48 ritual layouts, 10 data maps (ritual stats, orb stats, sigil costs, rune stats,
  tranquility, sacrifice values), altar tier definitions (`neovitae/altar_tier/*`), the capstone tags, the Modonomicon
  guide, the dungeon dimension, and `ServerConfig` (read from the class file: no `.toml` ships in the jar).
- Neo Vitae has no sacrificial dagger. Blood comes from a bare altar drawing on players nearby, a blood orb's
  right-click, kills made with an orb in the off hand, and spikes.
- Tier numbering: the jar counts tiers from 0 (weak) to 5 (transcendent), and recipes' `minTier` uses those numbers.
  The ladder below uses the design's tiers 1 to 6.
- Ritual crystal levels are data (`ritual_stats`): 0 is the weak crystal, 1 awakened, 2 divinus.
- Formats for the moved recipes were read from the Botania (`mana_infusion`) and Ars Nouveau (`enchanting_apparatus`) jars.

## The act ladder

| Act | What opens |
| --- | --- |
| 0 | Scriptura Vitae (guide book), paths (decor) |
| 3 | Slates (Tabula Rasa, Robur, Animata) and spikes in the mana pool |
| 4 | Blood lantern (soul lantern in the pool), lava crystal |
| 5 | **Ara Vitae** (cobalt and Resonium), tiers 1 and 2 (8 blank runes); self-sacrifice through an arm; weak and apprentice orbs; Iron's blood vial on the altar; Sands of Vitae, Essentia bucket, bloodstone; sigils: divination, frost (water walking), magnetism, void |
| 6 | Tier 3 (blood-stained glass: Sands of Vitae and an echo shard at the apparatus); magician orb; elemental scribe tools, diviner, weak activation crystal |
| 7 | Tier 4 (bloodstone brick: deepslate and certus quartz); master orb (certus block); suppression sigil; master ritual stone (certus) and the Tenebrae tool, which open the **Demon Realm** (Antechamber and Endless Realm); simple and standard keys; demonite and hellforged metal |
| 8 | Tier 5 (platinum blocks as capstones); archmage orb (platinum block); Mine Entrance Key (platinum) and **the Mines**, the Foreman, Demonite Ore |
| 9 | Tier 6 (crystal cluster: nether star, prometheum, sculk); transcendent orb |

## What the data pack changes

`datapacks/exile-progression/data/neovitae/` (597 files, all written by `vitae_gen.py`):

- **535 jar recipes disabled**: every recipe of the cut stations (Tabula Vitae, arrays, Hellfire Forge, Athanor,
  flasks, meteors, downgrades, anointment, dye and tome recipes) and every recipe that makes or needs a cut item.
- **Altar crafting**: kept on the altar where the item is blood itself or a blood-network stand-in (the six orbs, the
  Essentia bucket, Sands of Vitae, the five scribe tools, the weak activation crystal), plus a new
  `recipe/resonant/altar/blood_vial.json` (glass bottle to `irons_spellbooks:blood_vial`, 500 LE, tier 1). Moved to
  `botania:mana_infusion` (`recipe/resonant/infusion/`, 1 LE = 100 mana, capped at a full pool): the three slates, blood
  lantern, spikes, the music disc. Cut: alchemy flask, awakened crystal, blood pearl, cobbled deepslate, Deus tool,
  teleposer foci, revenant plate, the two upper slates, vitae link.
- **Apparatus** (`recipe/resonant/apparatus/`, 9 recipes, `ars_nouveau:enchanting_apparatus`): the five sigils, each
  built straight from a slate and its old reagent's ingredients plus `#irons_spellbooks:blood_focus` (the frost sigil
  also takes `#irons_spellbooks:ice_focus`); blood-stained glass (echo shard); crystal cluster (prometheum); simple
  key (certus); Mine Entrance Key (platinum). Source cost equals the old EV cost.
- **Rewritten**: Ara Vitae (cobalt and `#c:dusts/resonium`), bloodstone brick (certus for the weak blood shard),
  master ritual stone (certus), master orb (certus block), archmage orb (platinum block).
- **Loot** (36 tables): Demon Realm chests and demons lose every cut item, vanilla tool, weapon and armour, the
  elytra and XP bottles; emeralds become gold coins (Act 7) or diamond chips (Mines, Act 8); mine entrance keys
  leave the Act 7 chests.
- **Data maps**: `ritual_stats` makes every ritual except Breaching the Edge and Highway to Hell unpayable
  (activation 2,147,483,647 EV, crystal level 2); `altar_rune_stats` gives the blank rune +0.2 capacity and +0.1
  sacrifice and self-sacrifice yield, so the altar's size sets its rate and tank.
- **Tags**: `neovitae:altar/t5_capstones` (block and item) replaced with `#c:storage_blocks/platinum`.
- **First Aid**: `firstaid/damage_distributions/self_sacrifice.json` sends `neovitae:self_sacrifice` to the arms.

Config: none. `neovitae-server.toml` only tunes Spiritus, the crafter and rituals, which are cut; every lever was data.

## Cuts and what replaces them (full list in the ledger)

| Cut | Why | Replaced by |
| --- | --- | --- |
| Tabula Vitae, alchemy arrays, arcane scribe tool, reagents, upper slates | A second assembly station | Ars' enchanting apparatus (kept crafts moved there) |
| Hellfire Forge and Spiritus: gems, crystals, catalysts, crucible, crystallarium, conduit, accumulator, cache, gauge, explosive charges, demon lantern, Deus items | Demon Will is a second blood currency | Life Essence as Resonance |
| Sentient tools and armour, Lex Vitae, upgrade tomes, training bracelet, throwing daggers, revenant plates | Gear is Tinkers; daggers harvested Spiritus | Tinkers tools, armour and modifiers |
| Ritual stones and grammar (all rituals but the two dungeon ones; Deus and imperfect stones; diviners past the first; configurator, ledger, anchor, designer; awakened and divinus crystals) | One ritual system | Ars' ritual brazier and tablets |
| Specialised and reinforced runes, hellforged parts, incense altar | Rune and tranquility maths | Blank runes: the altar's size |
| Sigils: water, lava, blood lamp, green grove, phantom bridge, fast miner, holding, air, bound treasures, necromancy, teleposition, seer, damned | Each repeats a glyph, a machine or a number | Create pumps, Ars Light, Grow, Place and Leap glyphs, Tinkers haste, AE2 wireless, Iron's summons and ender school, the divination sigil |
| Anointments (all tiers) | Coatings duplicated, mostly numbers | Tinkers modifiers, Exile Core coatings (#63) |
| Alchemy flasks, catalysts, filling agents | One brewing system | `exile_core:flask` |
| Athanor, cutting fluids, hydration cells, resonators, reverters; ore fragments, gravel, dusts; plant oil | Second ore multiplier and washer | Create crushing and washing |
| Routing nodes, conduit, router, upgrades; alternator | Duplicates the carrier | Create logistics, AE2 |
| Teleposer, foci, blood pearl; blood tank; vitae links; Sanguine Crafter and casings | Repeat a spell or a machine | Iron's ender school, Create tanks, pipes, mechanical crafters |
| Tome of Peritia, Liquified Experience | No vanilla XP | Liquid Resonance |
| Weak blood shard, tau, tau oil, demon trophies (flesh, fang, gut, marrow, cores, motes), vitae morsel, bottled spite, trim ingot | Fed only cut chains | Certus quartz (tier 4), coins and chest loot |
| Neo Vitae sulfur and saltpeter | One item per element | `#c:dusts/sulfur`, `#c:dusts/saltpeter` (merge) |

## Hooks needed (each ready to become an issue)

1. **Resonance Bridge: altar fluid face**
   What: the Ara Vitae's basin and the Essentia Vitae fluid become Liquid Resonance at 1 R = 1 LE, so pipes fill and
   drain it. Why: one fluid in the world (magic-roots.md Hold). Where: Exile Core compat, Neo Vitae adapter (#382).
   Done when a Create pump drains an altar into a tank of Liquid Resonance and the Essentia bucket is a merge row.
2. **Resonance Bridge: soul network on the body bar**
   What: sigil and altar-network drains draw from Iron's mana pool; then the six blood orbs are cut. Why: one bar in
   the body. Where: Exile Core compat (#382). Done when a toggled magnetism sigil drains Iron's mana with no orb.
   Status (#767): sigils pay from the bar (SigilBodyBar, #383); the six orbs and the soul network are cut, orb-tier
   keys moved to each tier's piece (vitae_gen.py `ORB_KEY`), and the two Demon Realm rituals cost no LP.
3. **Demon Realm entry on Ars' ritual brazier**
   What: an Ars ritual tablet (or Core block) opens the Antechamber and the Endless Realm; then the ritual stones,
   master ritual stone, scribe tools, diviner, weak crystal and lava crystal are cut. Why: one ritual system; they
   stay only because the dungeon has no other door. Where: Exile Core (an Ars ritual addon) calling Neo Vitae's
   dungeon rituals. Done when the dungeon opens from a brazier and `ritual_stats` disables the last two rituals.
4. **Arcana and Channeling XP from blood**
   What: altar generation, sacrifice and apparatus crafting train Arcana; switching a sigil on trains Channeling.
   Where: `exile/skill_xp/neovitae.json` and a Core event hook (#99). Done when each action pays XP.
5. **One name and one look**
   What: lang overrides so the altar "fills with Resonance" and EV reads as R. Where: resource pack (#32). Done when no
   tooltip says Essentia Vitae or EV.
6. **Scriptura Vitae chapters**
   What: drop the rituals, Spiritus, arrays, flask and Tabula Vitae chapters (Modonomicon category files are data and
   can be overridden) and point sigil pages at the apparatus. Why: the book teaches cut content. Where:
   `data/neovitae/modonomicon/books/guide/**`, later the Ledger (#45). Done when the book shows only kept content.
   Done 2026-12-09 (#1366): `tools/progression/generators/vitae/vitae_guide.py` writes the overrides from the ledger's
   cuts and recipe rules (regen.sh runs it); passing mentions in kept pages are rewritten in one_resonance's lang.

## Requests to other families

- **magic** (Iron's): the altar now makes `irons_spellbooks:blood_vial`, so the blood cauldron can be cut (your hook
  7); `irons_spellbooks:blood_focus` and `ice_focus` must keep holding the blood vial and frozen bone (sigil recipes).
- **gear**: carry these verbs to Tinkers modifiers: the Lex Vitae's ranged mining beam to inventory and tree felling,
  sentient growth with use, upgrade points traded for drawbacks (sentient downgrades), voiding drops (voiding
  anointment), blood siphon (damage to Life Essence). Consider hellforged metal (Act 7, Demon Realm demonite) as a
  Tinkers material; otherwise it has no use and should be cut. First Aid: the self-sacrifice distribution lives in
  `data/neovitae/firstaid/`; check it suits your body tuning.
- **materials**: confirm `#c:dusts/resonium`, `#c:ingots/cobalt`, `#c:gems/certus_quartz`,
  `#c:storage_blocks/certus_quartz`, `#c:storage_blocks/platinum` (block and item), `#c:ingots/platinum`,
  `#c:ingots/prometheum` resolve; drop `neovitae:sulfur` and `neovitae:saltpeter` as unify targets; Neo Vitae's ore
  dusts (iron, gold, copper, coal, netherite scrap) are cut, so keep them out of `#c:dusts/*` if they are tagged there.
- **botania**: six `botania:mana_infusion` recipes live in `data/neovitae/recipe/resonant/infusion/`; the mana pool
  must exist at Act 3.
- **ars**: nine `ars_nouveau:enchanting_apparatus` recipes live in `data/neovitae/recipe/resonant/apparatus/`; the
  apparatus opens at Act 4. Hook 3 needs an Ars ritual tablet.
- **bosses**: the Foreman (an empowered Daemonium Doloris in the Mines) is an Act 8 mini-boss; give it a trophy if
  bosses want one. The Demon Realm is a dimension of its own, so Lootr does not cover its chests.

## Design calls (default applied)

1. **The Demon Realm's door.** Options: keep the two dungeon rituals and their stones as stand-ins until hook 3; or
   cut the dungeon with the rituals. Recommend the stand-in (it is the blood school's place). Default: stand-in,
   every other ritual unpayable, the door at Act 7 (certus in the master ritual stone).
2. **Tier capstones off the dungeon.** The jar ties tier 4 to tau and tier 5 to demonite, both from the dungeon, and
   demons drop raw demonite at Act 7. Default: tier 4 takes certus quartz, tier 5 platinum blocks, so the altar
   ladder never waits on a stand-in.
3. **Slates in the mana pool from Act 3.** They are inert intermediates; act gates sit in the apparatus recipes
   (blood vial, echo shard, certus, platinum, prometheum). Alternative: keep them on the altar (Act 5). Default: pool.
4. **Blank runes carry the size bonus** (+0.2 capacity, +0.1 sacrifice yield each, in upgrade slots). Numbers to tune
   in play.
5. **Sigil list.** Kept: divination (the altar readout), frost (water walking), magnetism, void and suppression.
   Magnetism overlapped Botania's Ring of Magnetization; the Botania audit cut the ring (sigils own held effects). Fire ward and
   projectile deflection have no Neo Vitae sigil (deflection was an array).
6. **Blood lantern** kept (wards passive spawns, a verb no lamp has). **Spikes** kept as the mob-blood source now that
   the Well of Suffering is gone.

## Not verified (needs a dev instance)

- That a `ritual_stats` entry with an activation cost above any network's capacity refuses to start (the codec range
  is not printed); that the data map merges with the jar's file rather than replacing it.
- That `altar_rune_stats` accepts the blank rune and stacks several fields in one entry.
- That First Aid reads a damage distribution from the `neovitae` namespace and accepts a namespaced damage type.
- What Prismatic Demonite drops (no loot table in the jar: likely code-driven); hidden, left in the Mines.
- Where the Slime of Vitae spawns (placed at Act 7 with the demons).

## 2026-12-01: weave pass (#1403)

The Slime of Vitae (`SlimeVitaeEntity extends Slime`, met at spawners in the dungeon rooms) ships no loot table and
dropped nothing. `datapacks/exile-progression/data/neovitae/loot_table/entities/slime_vitae.json` is the vanilla
slime's table: slime balls from the smallest size. Not booted.
