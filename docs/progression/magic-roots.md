# The Resonant Art: one magic made of four mods

Ian, 2026-11-29: "Let's bring in Ars Nouveau, Botania, and Blood Magic, but root it in our magic systems". Then: "All
the magic systems should feel cohesive, so weave a bespoke magic system that ties them all together and guts competing
and complex mechanics."

This file is that system. It overrides the Magic tab's "Ars Nouveau is out" and the pack plan's "Botania: skip,
borrow". Everything else in the Magic tab stands: Iron's Spells is the combat engine, mana is Resonance your body holds,
schools open with places, gear is Tinkers, and nothing is infinite before Act 7 except Liquid Resonance itself (Ian,
2026-12-05: liquid XP is harvested and made from Act 3; README rule 5). Tracked in #382; the act-by-act pass of
Iron's Spells is [magic-by-act.md](magic-by-act.md) (#368). How a mage makes their own spells (Skyrim, Terraria and D&D
as sources, and Ars' damage glyphs coming back) is [spellcraft.md](spellcraft.md), a proposal waiting on Ian. Where magic meets the late industry mods (Acts 4-10) is [magic-industry.md](magic-industry.md) (#558). Psi and ChromatiCraft are further sources (Ian, 2026-12-05):
mechanics to borrow, not mods to add; what each lends is settled below (§ Borrowed from ChromatiCraft) and in
spellcraft.md § 2b (Psi), #2393.

## The idea in one paragraph

There is one magical substance, **Resonance**: the charge stored in Resonium, the star-metal that fell in the Starfall.
Every mod's energy is Resonance under one name and one unit. Ars Nouveau's Source, Botania's mana, Neo Vitae's Life
Essence and Create: Enchantment Industry's liquid are all Resonance. Magic has four verbs, and each verb has **one
owner**. You **Draw** Resonance from the world, **Hold** it in your body or in vessels, **Shape** it into things at one
of three stations, and **Cast** it in one of four ways. Anything in the four mods that does a verb its owner already
does is cut, and so is anything that needs its own currency, rune grammar or multiblock to learn.

```
   DRAW                    HOLD                       SHAPE                      CAST (from your body)
   refining (tech) ──┐     body: one mana bar   ──►   pool: infuse one item      Iron's named spells: fight
   the garden      ──┼──►  vessels: tanks, pools,     apparatus: assemble        Ars spells: compose effects
   blood           ──┘     jars, one fluid            inscription: write pages   blood sigils: held toggles
                           carried by pipe or light          Goety's foci: cast or command
```

## Draw: three sources, each with its own cost

| Source | Owner | Act | What it costs | What's cut because it duplicates this |
| --- | --- | --- | --- | --- |
| Refining | Exile Core and Create (Resonium salts → Liquid Resonance; Resonance Berries in the heated mixer) | 3 | Starfall ore, heat, pollution; or a berry patch | Iron's arcane essence (merged, #121 hook 8) |
| Harvest | CEI's Experience Lantern (Exile Core pours in what an XP orb would have carried) | 3 | A lantern within 8 blocks of the kill, the ore, the furnace or the pen | CEI's orb-pulling and the Experience Hatch (no orbs or player XP exist) |
| The garden | Botania's generating flowers | 3 | Fuel, water, leaves, food, lava: real things a finite world runs short of | Ars Nouveau's five sourcelinks; Botania's novelty flowers (see below) |
| Blood | Neo Vitae's blood altar | 5 | Your health, cut from a limb (First Aid), or a living mob | Ars' vitalic sourcelink; Neo Vitae's Demon Will (a second blood currency) |

The garden keeps five generating flowers, each eating a different thing. The Endoflame burns fuel (and adds pollution),
the Hydroangeas drinks water, the Munchdew eats leaves, the Gourmaryllis eats food, and the Thermalily drinks lava
(Act 4). The other generating flowers are cut: each one is a gimmick around one block or mob, or an endgame engine.

## Hold: one bar in the body, one fluid in the world

- **Body.** The mana bar is Iron's pool. Ars Nouveau's mana, Botania's mana-holding items (the mana tablet, mana
  rings, the mana mirror) and Neo Vitae's soul network and blood orbs all become that one bar, through the Resonance
  Bridge (below). Until the bridge lands, each one stays as its stand-in.
- **World.** Resonance is one fluid, Liquid Resonance. Create pipes and pumps carry it: magic rooted in tech. From
  Act 3, Botania's mana spreaders also carry it as bursts of light, which is the one wireless carrier. Three vessels
  hold it, each feeding its own mod's stations: Create fluid tanks, Botania mana pools and Ars Source jars. The bridge
  gives pools, jars and the blood altar's basin a fluid face, so a pipe can fill or drain any of them.
- **Cut because they duplicate the carrier:** Ars' Source relays, Botania's sparks and the corporea network (AE2 owns
  item networks), and Neo Vitae's routing nodes.

## Shape: three stations, one job each

| Job | The one station | Receives the recipes of (each is rewritten to the owner's format, then cut) |
| --- | --- | --- |
| Infuse one item with Resonance | Botania's **mana pool**: drop the item in | Ars' imbuement chamber; Neo Vitae's blood-altar crafting |
| Assemble many items around a core | Ars' **enchanting apparatus** on its pedestals | Botania's runic altar, terrestrial agglomeration plate and elven trade; Neo Vitae's alchemy table, alchemy arrays and soul forge |
| Write a spell down | Iron's **inscription table** and scroll forge (pages); Ars' **scribe's table** (glyphs) | none |

The petal apothecary stays, because it is how a garden flower is grown from petals. The blood altar stays as a
generator: blood goes in and Resonance comes out, and its size (tier) sets the rate and its tank. Ritual stone
grammar, rune-type altar maths, Demon Will crucibles and Botania's brewing (Exile Core owns alchemy) are cut. There is
**one ritual system**: Ars' ritual brazier and tablets. Neo Vitae's ritual stones are cut.

Enchanting stays Apothic Enchanting's job. Ars' enchantments (mana boost, mana regen, reactive) and the apparatus's
enchanting recipes are cut, because the mana pool's size comes from gear traits, implants and Resonant Soul.

## Four Ways to Cast

All four draw on the same bar. Summon and command foci train Summoning. The other foci train Channeling.

| Mode | Owner | What it's for | Cut because a mode already owns it |
| --- | --- | --- | --- |
| Named spells | Iron's Spells, written whole onto cards, tome pages and scrolls | Set pieces by school and act: Fireball, Blizzard, the summons | Botania's combat rods |
| Composed spells | Ars Nouveau's grammar: sentences of forms, effects and augments, written onto cards and played from wands as decks ([spellcraft.md](spellcraft.md)) | Fighting and shaping the world: bolts, zones and traps of any school; break, place, harvest, grow, light, blink, leap | Botania's rods (the Lands, Skies, Bifrost, Terra Firma and others are glyphs already); Neo Vitae's one-shot sigils |
| Held toggles | Neo Vitae's sigils: switch one on, and it drains while it runs | Standing effects: magnetism, water walking, fire ward, projectile deflection, void-of-fluid | Sigils that repeat a glyph, a machine or a number: water, lava, blood light, green grove, phantom bridge, haste, holding |

**A fourth mode: Goety's foci** (Ian, 2026-11-29: "Keep its spells too"). A focus in Goety's Dark Wand casts one of its 125 spells. Its 23 summon foci are the necromancer's (servants that stay) and train Summoning; the rest train Channeling. Its soul energy becomes the one bar through the bridge (#645). Where a focus repeats an Iron's spell (fireball, lightning, blizzard), both stay: one is cast from a focus, the other from a scroll or tome (families/goety.md).

### Choosing a Spell

| Job | Ready to Use | Composed Spell or Focus |
| --- | --- | --- |
| Heal | Iron’s Heal and Greater Heal use the holy school. | Soul Heal also reaches nearby allies and owned creatures. The Ars Heal glyph stays disabled. |
| Light | Use a torch or lantern for a fixed light. | Ars Light takes a shape. Soul Light can become Glow Light, then Illuminate, or branch to Soul Bolt. |
| Strike at range | Iron’s Firebolt and Magic Missile are complete spells with their own damage and school. | Projectile, Missile and Homing are delivery methods. Add Harm for damage or another effect for utility. Magic Bolt uses a Soul Bolt Focus and can curse a target. |
| Raise the dead | Iron’s Raise Dead summons for a fight. | Goety servants can stay, level and take orders. |

Each Ars form still accepts effects, filters and propagation. Harm takes the evocation reagent.
Scribing a glyph spends Resonance at the table. The default base casting costs for Projectile, Missile and Homing are 10, 20 and 75 respectively, before an
effect such as Harm (15). Iron’s Firebolt and Magic Missile each have a base of 10 and a level
increment of 2. These are the mods’ starting values. The equipped spell, conversion and modifiers
determine what a particular cast spends. Source for assembling a focus is a separate crafting cost.

The censer uses two distinct plants from Dreamshroom, Ghost Fern, Siren Kelp, Spirit Bloom and
Witchweed. The ten pairs produce ten effects without a wand or a tome.

Since Spellcraft (2026-11-29, #528), Ars' ten damage glyphs are back, each under its Iron's school, and both kinds of
spell are cast from the same vessels. A glyph or sigil with a school (Ignite and Freeze, for example) takes that school's reagent, the scroll forge's
`irons_spellbooks:<school>_focus` tag, so it opens with its school. Ars' summon glyphs and familiars are cut:
Summoning includes Iron’s temporary summons, Goety’s lasting servants and our constructs.

## Workers, accessories and gear

- **Workers.** A worker is a road of its own beside the machine that does the same job (README § Principles; #1137
  reversed the old "only if no machine does its job yet"), but one worker per job. Ars' amethyst golem stays at Act 3,
  the Starbuncle at Act 4 (its charm made at the apparatus; it carries items where Create builds belts) and the Drygmy
  at Act 7 (mob drops without a kill counts as infinite). The Whirlisprig stays cut (the Agricarnation is the magic
  road to growing crops). The Wixie is back at Act 4 (#1155): it crafts from the containers round its cauldron where
  Create builds a mechanical crafter, and never brews (Exile Core switches its potion mode off). The Bookwyrm stays cut
  (`rule1-review.md`). Botania's functional
  flowers stay where each has a job of its own; the rest are cut.
- **Accessories** go in the trinket slots. Each one is a verb and does not repeat another mod's verb. Accessories that
  only add a number are cut. Flight (the Flügel Tiara) waits for Act 9.
- **Gear is Tinkers.** Every tool, weapon and armour piece from the three mods is cut: Ars' robes, Botania's manasteel,
  terrasteel and elementium sets, and Neo Vitae's sentient tools and living armour. Their metals stay as materials, and
  their verbs go to the gear family's list of Tinkers modifiers.

## One ladder

| Act | Draw | Hold | Shape | Cast |
| --- | --- | --- | --- | --- |
| 1 | none | the mana bar | inscription table, scroll forge, common ink | Iron's evocation and lightning; Spark wand, Gale staff |
| 2 | none | none | uncommon ink, Field tome | ice, nature, holy |
| 3 | Resonium refining; Resonance Berries; the Experience Lantern; the garden (Endoflame, Hydroangeas, Munchdew, Gourmaryllis) | tanks and pipes, mana spreader and pool, Source jar | mana pool infusion; petal apothecary; scribe's table; Ars novice book | Ars tier I glyphs |
| 4 | Thermalily (lava) | none | enchanting apparatus (manasteel, runes) | fire; Ars glyphs of fire |
| 5 | blood altar, tiers 1 and 2 | none | ritual brazier | blood; Ars apprentice book, tier II glyphs; first sigils |
| 6 | blood altar tier 3 | none | elementium, terrasteel and the Alfheim materials, on the apparatus | eldritch |
| 7 | blood altar tier 4; the Drygmy | none | infinite rituals | sigils that hold for a whole fight |
| 8 | blood altar tier 5 | none | Gaia Guardian (Botania's boss); Orechid and Loonium | ender; Ars archmage book, tier III glyphs |
| 9 | blood altar tier 6 | implants grow the bar | none | Flügel Tiara |
| 10 | none | none | Reach foci | Hollow seal |

## One name and one look

A resource pack lang override (the resource-pack work, #32) renames all four forms "Resonance": Ars' Source jar
becomes the Resonance jar, the mana pool and spreader become the Resonance pool and spreader, and the blood altar
"fills with Resonance". Every tooltip counts Resonance in one unit (R). Fixed rates, which are balance numbers to tune
in play: 1 R = 1 mB of Liquid Resonance = 1 Source = 100 Botania mana = 1 Life Essence. Iron's spells already cost
R on this scale.

The renamed terms (#385), as `tools/lang/one_resonance.py` applies them to each mod's own `en_us.json`. Its output is
Exile Core's built-in resource pack `resourcepacks/one_resonance`, which is always on and loads above every mod:

| Mod | Player-facing word | Reads as |
|---|---|---|
| Ars Nouveau | Source (Source jar, Source gem, ...) | Resonance |
| Ars Nouveau | Sourcelink, Sourcestone, Sourceberry | Resonance Link, Resonance Stone, Resonance Berry |
| Ars Nouveau | `%s Source` (counts) | `%s R` |
| Botania | mana (Mana Pool, Mana Spreader, ...) | Resonance |
| Iron's Spells | Mana (the bar label), `%s Mana` | Resonance, `%s R` |
| Neo Vitae | Essentia Vitae (its Life Essence), `%s EV`, EV | Resonance, `%s R`, R |

Material names that only contain the word (Manasteel, Manaweave) keep it; Mana Diamond reads Resonance Diamond. Left (#385): Botania
draws its numeric mana in code (100 mana = 1 R) rather than through lang, and a client check that the pack loads.

## The Resonance Bridge (Exile Core)

The one piece of code the system needs: an Exile Core compat module with one small adapter per mod. Each adapter is
optional, and loads only when its mod is present.

1. **Body bar.** Ars Nouveau's mana capability reads and writes Iron's pool. Botania's mana-item requests from a player
   draw from it. Neo Vitae's soul-network drains draw from it, and its blood orbs are then cut.
2. **Fluid faces.** Mana pools, Source jars and the blood altar's tank expose Liquid Resonance at the fixed rates, so
   Create pipes, pumps, spouts and drains reach all of them. Only whole mB cross a face, rounded down (a pool with
   250 mana gives 2 mB and keeps 50 for its spreaders), so a pump loop never makes or loses Resonance. The creative
   pool and creative jar get no face: they always read full. A full mana pool is 10,000 mB, a diluted one 100 mB, a
   Source jar 10,000 mB. The altar already pipes its own Essentia Vitae at 1 mB = 1 LP, so its face is Neo Vitae's
   own handler with the fluid renamed: Resonance in, Resonance out, Essentia Vitae still accepted. **Landed
   2026-11-29 for all three** (`mods/exile-core` `compat/resonance`, `compat/botania`, `compat/ars`, `compat/vitae`;
   rates in exile-rules `ResonanceUnit`). Restoring the Ars Source costs that waited on it is #509.
3. **XP.** Shaping trains Arcana, casting trains Channeling and summoning trains Summoning; growing garden flowers
   trains Farming. A Draw machine's first run pays Arcana once (#99).

Each adapter has its own issue under #382: the body bar is #383, the fluid faces are #384, and XP is #99. The one-name lang work is #385. Until it lands, the duplicate it replaces stays as a stand-in, and its
ledger row says `hook`.

## Borrowed from ChromatiCraft (#2393)

ChromatiCraft (Reika) is 1.7.10 only and All Rights Reserved, so it is never ported or shipped; only its mechanics are
read. Each one is settled by the README's rules: one owner per verb, finite early, verbs not numbers.

| ChromatiCraft mechanic | Call | Where it lands |
| --- | --- | --- |
| Sixteen colour-coded elemental energies | Merge | There is one substance, Resonance. Colour and element come from chemistry: the element a Shardglass crystal is doped with gives it its colour and school (chemistry-early.md, the element table; #1120-#1127). No second currency |
| Crystal pylons, found towers you draw energy from | Cut as a source | Draw keeps its owners above, each with a cost. A tower that refills for free breaks finite early (rule 5). Found places stay what opens a school (the tuning towers, Act 1, #43) |
| Repeater networks carrying energy over distance | Merge | Botania's mana spreader is the one wireless carrier: bursts of light along a line of sight, from Act 3 (§ Hold). No relay block of its own |
| Found structures that teach | Merge | Sanctums (spellcraft.md § 9) and the places that open each school |
| A lexicon gated by what you have seen | Merge | The Ledger's study rule (a page fills in when you first see or make its thing, as the Herbarium's Latin and the brew map's fog do). No second guide book; Ars' notebook stays only until the Ledger holds it (#45) |
| The casting table, tiered by the multiblock built round it | Merge | The Arcana bench's station ladder (`exile/station_ladders/arcana.json`) |
| Abilities bought with energy | Merge | Mastery ranks and Sanctum boons (spellcraft.md § 6, § 9) |
| Lumens and crystal lamps giving area effects | Cut | Botania's functional flowers and Core alchemy own standing area effects |
| Its own dimension | Cut | The pack's places are its own (Undergarden, Welkin, the Core) |

## Which builds

| Mod | Build | Source | Licence | Note |
| --- | --- | --- | --- | --- |
| Ars Nouveau | 5.13.5 | Modrinth `ars-nouveau` | ARR (modpack use allowed) | Bundles Nuggets, Infiniverse and the LambDynamicLights API; needs Curios and GeckoLib |
| Botania | 1.21.1-457-SNAPSHOT (2026-11-16) | BlameJared maven, `vazkii.botania:botania-neoforge-1.21.1` | Botania License: free to distribute in a pack that charges nothing, with credit to Vazkii | Upstream's 1.21.1 port is the open beta; no release exists past 1.20.1. Known beta issues: network and tick cost (upstream #5080). Needs Patchouli and Curios |
| Blood Magic | Neo Vitae 1.21.1-1.1.54 | Modrinth `neovitae` | MIT | Blood Magic has no 1.21.1 release. Neo Vitae is its NeoForge 1.21.1 rewrite. Needs GeckoLib and Modonomicon |

Guide books (the Botania lexicon, Ars' worn notebook, Neo Vitae's book) stay until the Ledger can hold them (#45).

## Where the audit lives

Each mod has a ledger family: `docs/progression/ledger/{ars,botania,vitae}.csv`,
`docs/progression/families/{ars,botania,vitae}.md`, and data under `datapacks/exile-progression/data/<namespace>/`.
A recipe moved to another mod's station lives in the source mod's folder, in the destination's recipe format, with a
`neoforge:mod_loaded` condition on both mods. Build with `python3 tools/progression/build.py --index DIR --write`, and check with
`tools/progression/check_holes.py --family <family>`.
