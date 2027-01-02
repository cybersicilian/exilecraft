# Combat, bosses, gear, mobs, defence, body

Part of the [master list](../README.md); the format is in its README. EF is
`mods/exile-frontier/src/main/java/com/cybersicilian/exile_frontier/`, EC is `mods/exile-core/.../exile_core/`, ET is
`mods/exile-tinkers/.../exile_tinkers/`, RULES is `libs/exile-rules/.../rules/`, RT is its test tree. Surveyed
2026-12-04; nothing booted.

## 0. Findings that cut across combat

1. **The monster-level health and damage curve is not applied.** `RULES/Scaling.monsterMultiplier` is
   `monsterGrowth^(level-1)` with 1.045 (`RulesConfig.DEFAULTS`, L33), and the design leans on it (about 7x at level
   45, 78x at level 100; `docs/handoff/design-doc/01-design/02-skeuomorphic-first-surfaces-in-the-world.md:185`).
   Only `Scaling.java`, `RulesConfig.java` and `ScalingTest` mention it (grep, 2026-12-04): no mod calls it. Mob levels
   (`EC/event/MobLevels.java`, `MobLevelTable.java`) feed only the combat-XP gap. Boss plans quote HP "before the level
   multiplier"; in game the numbers are raw. Every "on-band" claim is therefore unverified.
2. **Boss HP in code is the solo figure.** `EF/boss/AttackDirector` calls `PartyScaling.scale(boss,
   Scaling.partyHealthFactor(players))` = 1 + 0.75(n-1): x3.25 at four, counted within 48 blocks, never lowered. Some
   plans stated four-player figures (Thrummother, Mossback, the Matriarch's "650 for four" against 360 solo in code).
   **Settled 2026-12-06 (#2254):** every plan states the solo base, with x3.25 for four as a read-out
   (`docs/bosses/README.md` § Boss health: one convention); those plans now lead with their solo figure.
3. **Boss data lags the roster.** The Act 9 ids were renamed to Sapper Leviathan, Crane Foreman and Iron Harrier in the
   boss ladder, tabs and advancements (#2080); the table in `docs/bosses/README.md` lists what each tag and share file
   holds and what it waits on.
   `#exile_core:boss_fights` lists the Ring, Keeper, Regent, Orrery, Matriarch and Vohr; Kaplan, the Wither and the
   Dragon wait (#2078). `boss_shares/` exists only for the Keeper, Orrery, Regent and Ring.
4. **No DPS or time-to-kill ladder exists.** The fight-length bands below are the only time targets; `/exile trial`
   records DPS but no fight has been recorded (#2077).
5. **CI runs no Java tests and not `tools/textures/boss_checks.py`.** Every JUnit and GameTest below runs only by hand
   (one GameTest slot).

## 1. Boss framework

### 1.1 FrontierBoss, AttackDirector, BossArena, Resonance
- **Verb:** every boss phases, telegraphs fairly, scales to the group, leashes and records.
- **Where:** `EF/boss/FrontierBoss.java` (phase sync, bar, reveal and music, `windup(ticks, GroundMark, land)`, phase
  beat reel 20 ticks and shake 32 blocks at L191-204, PRESENT 48, REVEAL_DELAY 3), `AttackDirector`, `BossArena`,
  `Resonance`, `ResonancePanelBlock`, `ArenaSeal`, `GroundMark/Arc/Lane/Path/Tell`, `BossCombo`, `FightBlocks`,
  `BossShot`, `BossImpact`, `fx/BossParticles`; docs `docs/bosses/BRIEF.md`, `docs/bosses/README.md` L114-141.
- **Checks:** GameTests `AttackDirectorGameTest.fourPlayersScaleAndTellsAreCapped`,
  `BossArenaGameTest.keeperPastItsLeashWalksHomeAndHeals`, `ArenaSealGameTest.hollowSealHoldsTheGroupIn`,
  `BossComboGameTest.stringsBranchStopAndNeverStrikeTwice`, `HealthCeilingGameTest.regentAndScaledOrreryPassVanillaCeiling`;
  JUnit `ScalingTest` (7).
- **Test criteria:** at most 2 tells in flight; no two landings on one player within 10 ticks; a hit of 20%+ max HP
  gives 40 ticks of grace; HP rises to x3.25 at four and never drops when one leaves; past the leash the boss drops
  target, walks home and heals 1%/s; max HP above 1,024 survives (ceiling 1,000,000); Dissonant adds phase 3 at 25%;
  the mode lowers only if no boss fell since the last change. **Gaps:** the way-out check (SafeCell) and damage as a
  share of band health are not built (README:123); no test that tell ticks match clip impact frames or that hitboxes
  follow bones (#890).
- **Balance criteria:** `AttackDirector` L30-34 CAP 2, SPACING 10, GRACE 40, BIG_HIT 0.2; group factor 0.75
  (`RulesConfig` L34); `PartyScaling.RADIUS` 48; leash heal 0.01 x max per second. Fight length (design doc :193-198,
  BRIEF:13-16): Acts 1-4 2-3 min, 1-2 phases; Acts 5-9 3-5 min, 2 phases; Reach 5-8 min, 3 phases; Hollow Star 12-15
  min, 3+. Rung 5+ has three phases (#181). Biggest single hit at most 50% of on-band HP (README:110).
- **Fairness rules (BRIEF:52-66):** an honest tell with a tick count; hitboxes match the drawing; no off-screen hit
  without sound; the same tell always means the same attack; no random one-shots, unavoidable damage or stun-lock;
  every combination leaves a stated way out; anti-cheese is a leash, anti-pillar, anti-dig and a placed-block policy,
  while creative answers (cannons, contraptions) stay allowed; an on-band group of four should usually lose its first
  attempt and win once it has learned the fight.
- **Resonance modes:** Standard; Dissonant (third phase at 25% plus one Dissonant-only Tinkers modifier); Hollow
  (Dissonant plus one learned counter per boss). Dissonant and Hollow turn on Adrenaline (`Resonance.java` L20-29).
- **Status:** built (#560, #891, #892).

### 1.2 Parts, limbs, cracks (PartedBoss, PartedMob)
- **Where:** `EF/boss/parts/` (`BossParts`, `PartedBoss`, `PartedMob`, `PartBlows`, `PartHooks`, `Limbs`, `Kneel`,
  `Cracks`, `CutBlend`, `BedrockRig`, `BossPartEntity`) on Monster Expansion's `MonsterPartEntity`
  (`mods/monster-expansion/FORK.md` L183-193); call `docs/progression/DESIGN-CALLS.md` L6436-6470; README L261-349.
- **Checks:** `tools/textures/boss_checks.py` (self-collision and destructibility; exits 1 for slag_regent,
  gale_orrery, tolling_ring, foundry_keeper, splinter_matriarch, splinterling, vohr_ym_terat), `geo_unclip.py`,
  `geo_zfight.py --check`, `anim.py --ground`; GameTests `MatriarchGameTest.fourLegsGoneDropHer`,
  `RegentPummelGameTest.brokenMaulCannotPummel`, `OrreryVaneGameTest.brokenVaneHasNoLance`,
  `OrreryRingsGameTest.everySegmentIsItsOwnPart`, `BossFinisherGameTest.breakingTheMaulFreesTheHeld`.
- **Balance criteria:** a weak spot breaks after a fifth of boss HP lands on it (`WEAK_SPAN`); up to 32 zones; limb
  loss reel 24 ticks (12 for a dropped tool); leg slows stack to 70%; lean 4° per leg to 14°; `Kneel.TELL` 20;
  `CutBlend` 0.25 s. Slag Regent zones: visor x1.25; plates x0.6 breaking at 6% (chest, back) and 4% (pauldrons); star
  coal x2.0; maul x0.8 breaks at 8%; ladle x1.0 at 5%. Keeper and Regent leg share 0.06, slow 0.4; Ring frame 0.06.
- **Gaps:** hitbox-on-bone test (#890), Orrery parts (#1953), drafted bosses' limb losses (#2094), unclip pairs (#2161).

### 1.3 Finishers
- **Where:** `EF/boss/BossFinisher.java`, `BossFinishers.java`; `docs/bosses/finishers.md`.
- **Checks:** `BossFinisherGameTest` (7: gripped then finished, a healthy player never marked, stepping out escapes,
  healing over the line frees, a hard hit frees, breaking the maul frees, its verb frees);
  `MatriarchGameTest.snappingAnyPegFreesHerGrip`.
- **Balance criteria:** spent at 25% max HP or less (a third in Dissonant, L67); tell 30/26/22 ticks at rungs 1-4,
  5-8, 9+; hold 60/50/40; a 3% max-HP hit flinches; stagger 40, spare 600 ticks, cooldown 400, heal-out 0.05 (L69-72);
  counts against the director's cap; never during a reveal, scene or stand-down.
- **Status:** five built (Rung Out, Spun Up, Cast in Place, Hammered, Apogee); bespoke clips #2056.

### 1.4 Deaths and wipes in a boss fight
- **Where:** `EC/bossfight/{BossFights,BossFight}.java`, `client/RespawnHoldClient`, `mixin/RespawnHoldMixin`;
  README L392-411.
- **Balance criteria:** respawn wait 15 + 10 x earlier deaths this fight (s); roster reach 32; the fight lapses after
  2 minutes with nobody within 32; on a wipe the boss despawns and its summon is spent.
- **Checks:** none. **Gap:** no GameTest.

### 1.5 Boss trials telemetry (`/exile trial`)
- **Where:** `EC/trial/` (`FightLog`, `FightRecord`, `FightReport`, `Loadouts`, `TrialCommands`, `Trials`, client),
  hooks in `FrontierBoss` L102-107 and `BossFinisher`; output `exile-trials/fights/<yyyyMMdd-HHmmss>-<boss>.json`,
  `index.jsonl`; `docs/bosses/trials.md`.
- **Fields:** outcome, duration_s, combat_s, boss_dps, damage_taken, deaths_averted, falls_per_10_min,
  closest_call_vital, time_low_s, biggest_hit; per attack started, landed, hit_rate, damage_per_hit, lethal, tell_s;
  per phase duration, dealt, taken, boss_dps; one sample a second.
- **Status:** built, unplayed (#2077); Curios slots missing from loadouts (#2076). This is the intended source of
  time-to-kill evidence: compare each fight file to the fight-length band and the 50% biggest-hit rule.

### 1.6 Reveals, intro bars, music, omens
- Scene files `data/exile_frontier/exile/scenes/{tolling_ring,foundry_keeper,slag_regent,gale_orrery,kaplan,vohr_ym_terat}_reveal.json`
  (the Matriarch has none); `docs/score-and-scenes.md` L58-99: reveal 6-10 s, Recurrence reveal 3 s, Borderlands bars
  12% each. Omens `EF/boss/omen/`: wake within 32, drawn from 96, step aside while the real boss is within 64.
- **Checks:** none. Omen unseen in a client (#2040); the Lens fails in the Welkin (#2044); Ring omen waits on tuning
  towers (#43).

### 1.7 Recurrence (boss rush) and the Reckoning Board
- `EF/boss/Recurrence.java`, `wake/BossLadder`: MAX_DEATHS 3, PAUSE 100 ticks, group reach 32, arena reach 96, abandon
  after 600 ticks, recall cooldown 10 min (L57-63); a Recurrence run drops nothing. **Checks:** none.

### 1.8 Boss tooling
`tools/textures/`: `bosses.py`, `boss_checks.py`, `geo_unclip.py`, `geo_collide.py`, `geo_zfight.py`, `geo_stumps.py`,
`geo_cracks.py`, `anim.py`, `anim_fx.py`, `boss_particles.py` (`check`, `swap`), `kneel.py`, `geo_rig.py`,
`geo_spine.py`, `shot_rig.py`, `geo_viewer/`. None in CI.

## 2. Bosses, one by one

HP is the code's solo base unless marked; x3.25 at four. "Shares" are the plan's damage per attack as a share of
on-band HP (the 50% rule applies).

| # | Boss | Act, level | HP, armour, attack | Lever and key numbers | Summon | Drops (what each opens) | Tests | Status |
|---|---|---|---|---|---|---|---|---|
| 01 | Tolling Ring | 1, L5-12 (bestiary 10), ~2.5 min | 320, 6, 8; bells 24 HP, 5 attack | tell 20, echo 13, summon 139, swoop tell 30; P2 at 50%, P3 at 25% (Dissonant); shares Toll 25% (first 12%), Hourstrike 30%, sortie 20%, Hush 25%; loose bells take 1/5 while any ring | Cracked Tuning Fork struck at night under open sky; fizzles in rain | Tuned Core (brass tier; one per player), Bellbronze 6-12 (Tolling), bell shards 3-6, hammer head (10% on repeat), Clapper Charm, common gem, 60/40 copper, Afterring (Dissonant) | `TollingRingGameTest` (2) | built; Hush, toll line, Last Hour not (#561) |
| 02 | Ooze Regent (side 1b) | 1, L5-12 | - | - | Sounding Weight on a slime-island pool | Regent's Nucleus, sky slime 6-10, crown shield face, Gummed | none | drafted (#55): model and clips only |
| 03 | Splinter Matriarch | 2, L12, ~2.5 min | 360, 4, 6; leash 18; splinterling 10 HP, 1.5, cap 6 | tells Volley 20, Drop 25, Bite 20, Pounce 22, Spit 21, Web 21, Lay 20; peg 6% max HP; Dropped 80 ticks at x1.5; each splinter killed costs her 0.5% (cap 12%); shares Drop-bite 30%, Converge 30%, Pluck 25% | the third Discord Heart broken | Splinter Core (Harmonizer, Shardglass), Shardglass 9 (Unbinding); frees the Gemcutter | `MatriarchGameTest` (5) | slice 1 built, unseen (#2046); #2047-#2050; arena #13; no reveal, no shares |
| 04 | Thrummother (side 2) | 2, L12-20 (fought at 18) | plan 520 "for four" | - | Uncapping Knife (40 ticks) on the Sealed Royal Comb | Royal Comb, Amberwax (Waggle: mark 8 s, seen within 32) | none | drafted (#53) |
| 05 | Mossback Engine | 3, L20-28 | plan 720 at four (222 solo, 1,385 at eight) | - | a shrine per Verdigris Wilds region | Gearwork Heart (Act 4), Verdigris 8-12, plating, Curl | none | model and clips; no fight code (#13) |
| 06 | Foundry Keeper | 4, L34 | 900, 10, 12, speed 0.26, leash 30 | pour period 110 (70 white-hot), throw 60, blowout 7x0.9, clap ring 2.0-3.5 at ±80°, torch 200, whirligig 220, vault 160, channel 240 (tell 30). ThermalShock (L18-29): white-hot at 100, quench at 80+, pour +25, steam -20, white-hot 300 ticks, blowout tell 40, stagger 30, brittle 200 at x1.6; white-hot takes x0.5. P2 50%, P3 25%. Shares Tong Clap 28%, Blowout 40%, Great Cast 30%, Pour 22% | talk to the bound Archivist at night | Keeper's Crucible (fourth harness slot, Tinkers alloying, the Descent), Scorchsteel 8-14 per player, tong jaws, rare gem, 40-60 silver; relic Quenchbore | `KeeperShapesGameTest` (5), `BossLeverGameTest` (2), `FoundryGameTest` | built; caster redraw #2045 |
| 07 | Slag Regent | 5, L44, 4 min (3:20 skilled, 6+ never choking) | 1,400, crust 18 (shed 4), toughness 6, 16, speed 0.2 (0.3 shed), leash 32 | wave 130 (100 shed), glob 50, leap 200, pummel 120, organ 200 (140 shed), slam radius 2.6, reach 2.9. Draught (L18-25): flues open take x0.35, then 0.5/0.7/0.9/1.0 as they choke; gutter 100 ticks at x2.0, backdraft tell 40, stoke every 300 (tell 20). Shares Maul Slam 35%, Backdraft 45%, Bellows 30%, Tap Surge 20%/s | Kindled Crucible at the great furnace (Undergarden/Nether landing) | Regent's Ember (Cinderite, superheated tier), Cinderite 8, maul head, epic gem, 3 gold, Smother; relic Damper | `RegentLeap` (3), `RegentOrgan` (2), `RegentPummel` (4), `BossLever`, `BossCore` (2), `HealthCeiling` | built |
| 08 | Gale Orrery | 5, L42 | 480, 8, 8; planets 36 HP | still 60, aimed tell 15, lance tell 25 every 200/150, syzygy every 420/320, pass tell 30, peri tell 30. Lee (L15-18): ray 3, braced x0.3, in lee x0.1, KB weight cap 0.8. Shares low pass 30%, planet swing 25%, Conjunction 10% per 10 ticks to 40% | Storm Lens on a lightning rod at y 140+ in a thunderstorm on a summit (60% of columns within 12 no more than 6 below) | Orrery Gimbal (first wings), Galebrass 4-6 (Ballast), vane axe head, epic gem, 3-5 gold; relic Leeward | `OrreryRings` (4), `OrreryVane` (3), `BossLever`, `BossCore` | built |
| 09 | Warden | 6, L52 | base 2,200 | - | vanilla | Heart of the Deep | none | plan; mixin spike first; not in boss_fights (#2078) |
| 10 | Wither | 7 | 800 solo, 2,600 at four | Tithe Court | vanilla | Nether Star (one per player, to 4), Tithebone (Denying, 60 ticks) | none | plan |
| 11 | Ender Dragon | 8, L72 | - | - | vanilla | Seal Shard (Hardmode, Second Starfall, fifth harness), membrane (Wingbeat: up 6, forward 2) | none | plan |
| 12 | Gleam Consort (side) | 9, L75-85 | - | - | - | prism core (Prism Reach) | none | drafted (#55) |
| 13 | Sapper Leviathan | 9, L80 | 650, armour 20 | teeth clusters 2% each, goad seat 4% | gorging cask behind a hangar Cast Lock | its Core (Act 10 tab), tungsten carbide teeth 10-14, 2 platinum per player, Dissonant modifier | none | models, clips, effects (#2079); no code |
| 14 | Crane Foreman | 9, L82 | 600, 20, toughness 10 | a limp head costs 6% | work order | its Core, nethersteel 14-18, 2 platinum | none | as above |
| 15 | Iron Harrier | 9, L80 | 600, 18 | - | lure | its Core, motes 8-12, 2 platinum | none | as above |
| 16 | Escapement | 10, L90, 5-8 min (target 6.5), 3 phases | - | lock damage x1.25, capped 2% per lock (4% in the Striking Hour) | Reach | Key of Motion | none | plan |
| 17 | Crucible Wyrm | 10, L92 | - | 18 beads of 5% each, head 10% | Reach | Key of Heat | none | plan |
| 18 | Arc Tyrant | 10 | about 18,500 at four | - | Reach | Key of Current | none | plan |
| 19 | Prism Choir | 10 | 3,600, armour 12 | - | Reach | Key of Light (the four keys load the Stellar Cannon) | none | plan |
| 20 | Hollow Star | 10, L100, 12-15 min (target 13.5), 3 phases (4 Dissonant) | - | only carried stars lower its bar; hoard round(12.3 x factor) | - | Nullium (Unmake), Ray blade, 40 platinum; no core | none | plan |
| 21-22 | Echoes, Archon (Afterlight) | L100 | - | Echoes 5-6 min each, 3 phases; Archon 8-10 min | - | Echo Cores (Starforge); Starforge Plate, Wakesteel | none | plans (#182) |
| 23 | Kaplan | 10 (Core), L95, 12-14 min, 4 phases + Last Fall | 4,800, 12, toughness 6, attack band 40; 10x38 blocks | phase lines every 25%; low costs 8%, a fall 15%; takes x1.5 while low | Kaplan's Keep at the Core's centre | Bellwood (Unpinning), Kaplan's Beard; relic Fellshot (x3 vs held things); no core | `KaplanGameTest` (6) | arena built (#1943), slice 1 (#1942), look #2067; not in boss_fights |
| 24 | Vohr Ym Terat (side) | 9, L84 | 2,400, 10, toughness 4, 20, speed 0.27 | P2 (lights) at 50%; unpaid hurt x1.5; tells Reap 30 (lock 10), Sweep 18, Sweep2 16, Backhand 12, Held 26, Pirouette 15, Feint 14, Bow 36; shares Reap 30%, Sweep 25% | Vigil | Charon's Obol (Vigil ferry) | none beyond BossCombo | slice 1 (#2069); placement Ian's (#2068) |
| 25 | Concord Engine | - | - | - | - | - | none | to re-plan (#2074) |
| - | Aether side bosses | - | Slider 400; Valkyrie Queen 500, 13.5; Sun Spirit 500; four Keepers | - | - | - | none | plan (#635) |

**Relics:** one gun part per boss (`mods/exile-tinkers/tools/gen_gun_forms.py` RELICS); four built (Last Toll,
Quenchbore, Damper, Leeward; #729); drop 35% at Superior or Masterwork. Epithets: `docs/bosses/epithets.md`.

**Per-boss test criteria (every boss):** its summon works only under its condition; its tells match their tick counts;
each attack's share of on-band HP stays under 50%; each lever (Thermal Shock, Draught, Lee, pegs, bays) changes the
damage taken by its stated factor; parts break at their shares and change the fight; drops open what the table says
(one core per player); a recorded trial lands in the fight-length band.

## 3. Combat skills, XP, wield, resistances

### 3.1 Archetypes (Melee, Ranged, Magic, Summoning; Throwing and Siegecraft shared)
- **Where:** `docs/progression/combat-classes.md`, `magic-by-act.md`, `spellcraft.md`, `skills-30.md`; class tools
  `ET/classtools/` (sling, mace, whip, horn, lute).
- **Checks:** `ClassToolsGameTest` (5), `FightVerbsGameTest` (6: broadhead, Hushed, Displace).
- **Balance criteria:** mace DENT_ARMOR 2.0, MAX_DENTS 4, DENT_TICKS 200; whip MARK_TICKS 100, call range 24; horn
  range 16, rally 200, cooldown 600; song range 12, bar 20, linger 60; earshot XP 2 + 3 per listener; sentries at Acts
  3/4/5/7 need Summoning 70; warband cap BASE 4 + PER 10 (by Summoning, inferred), range 128 (`EC/combat/Warband.java`
  L35-36).
- **Progression:** a trophy part per boss rotates archetype (combat-classes L143-159), going to the player's
  most-trained archetype; the Tinker-Smith swaps same-rung trophies. Magic schools: evocation and lightning 1; ice,
  nature, holy 2; fire 4; blood 5; eldritch 6; ender 8; mana implants 9; Reach foci 10.
- **Status:** class tools built; Rogue and Bard verbs #185; trophies #543; perk trees #547, #548; Cataclysm #541.

### 3.2 Combat XP by level gap; mob levels
- **Where:** `RULES/SkillRules.java` L17-19, L48-50; `EC/event/CombatEvents.java:90`, `SkillActs.java:92`,
  `MobLevels`, `MobLevelTable`; `data/exile_core/exile/mob_levels/{ledger,aether}.json` (ledger.json written by
  `build.py`); `RULES/LevelBands.java`.
- **Balance criteria:** gap factor `1 + 0.05 x (monster - skill)`, clamped 0.1-2.0; act bands as in
  [progression.md](progression.md) § 1; the most specific band wins (entity, structure, biome, dimension); a mob with
  no band counts as gap 1; bestiary default level act x 10.
- **Checks:** `MobLevelGameTest.aBandSetsTheLevelAndTheGap`; JUnit `LevelBandsTest` (4), `ScalingTest` (7).

### 3.3 Wield levels
See [progression.md](progression.md) § 8. Tinkers source = the highest part material level; enchantments read as none
at any gap; Tinkers modifiers and affixes untouched; bows not slowed. Gap: nothing registers Tinkers or gun levels.

### 3.4 Resistances (DCSS pips)
- **Where:** `docs/resistances.md`; `RULES/resist/{Resists,Resist}.java`; `EC/resist/`;
  `data/exile_core/data_maps/item/resistances.json`; `data/exile_tinkers/exile_tinkers/material_resists/pack.json`;
  damage tags `data/exile_core/tags/damage_type/resists/*.json` (10 kinds).
- **Balance criteria:** pips -3..+3 give multipliers 2, 1.75, 1.5, 1, 1/2, 1/3, 1/5 (`Resists.java:14`); one pip per
  piece in order chest, legs, head, feet; samples: lead radiation +3, poison -1; scorched stone fire +3, cold -1;
  electrum arcane +2, lightning -2; multiplies with affinity.
- **Checks:** `ResistsTest` (4), `LeadLiningGameTest` (a lining cuts a fission dose to a tenth).
- **Gaps:** "no balancing has been done"; unseen in a client (#1800); Frontier bosses ship no damage types of their
  own, so boss fire and slag may not meet fire pips (inferred).

### 3.5 Stealth, kill-cam, the dodge
Stealth (`RULES/stealth/`, `StealthGameTest` 3): fill 10 s, drain 4 s, sight 32, hearing 16. KillShot (`KillShotTest`
9, `KillCamGameTest` 4): threshold 60, long shot 40, headshot range 12. Dodge: Monster Expansion's roll is the only
dodge (3 i-frame ticks; `FORK.md` L174-181); Adrenaline burst; trains Dodging (#1474); no GameTest.

## 4. Gear

### 4.1 Tinkers and Apotheosis bridge
- **Where:** `mods/exile-tinkers/README.md`; `ET/bridge/` (`ApothBridge`, `BridgeTables`, `AccessoryCategory`,
  `GemSetting`, `ResonanceCosts`, `WorldTiers`); `data/exile_tinkers/exile_tinkers/bridge/{categories,rarities}.json`,
  `tinkering/modifiers/rarity_*.json`, `socket.json`, `affix_loot_entries`; `tools/gen_apotheosis_loot.py`.
- **Balance criteria:** rarity slots: uncommon +1 upgrade; rare +1 upgrade +1 ability; epic +2/+1; mythic +2/+2.
  Sockets up to 3, a sigil adds up to 2; a careful pry returns the last stone whole. Rarity floors by level
  (`Scaling.Rarity`): common 1, uncommon 5, rare 20, epic 36, mythic 55, ancient 75. World tiers: Haven Acts 0-1,
  Frontier 2-3, Ascent 4-5, Summit 6-8, Pinnacle 9-11; manual changes off (`gear.csv:595`). XP screens cost 1 Resonance
  per level.
- **Checks:** `BridgeGameTest` (2), `GemSettingGameTest` (2), `WorldTiersGameTest`, `AccessoryCategoryGameTest`,
  `ResonanceCostsGameTest`. Boot #632.

### 4.2 Forging grades, temper, prefabs, legendaries
- **Where:** `ET/forge/`, `RULES/forging/` (`DrawGrid`, `ForgeQuality`, `ForgeHeat`, `Temper`), `ET/prefab/`
  (`Prefabs`, `PrefabPlans`, `LegendaryLoot`), `ET/assembly/`, `tools/gen_tool_grades.py`, `gen_forging.py`,
  `gen_hexalia_prefabs.py`.
- **Balance criteria:** quality = minimum blows / blows struck: 0.9+ Superior, 0.7+ Fine, 0.45+ Plain, else Rough; one
  hole caps at Plain, thinning or a burr at Fine; Masterwork = an unmarked perfect plus Smithing 99's 25% chance.
  Cobalt, manyullyn and hepatizon need 1,500 °C. Steel stays workable about 10 s on wood, 25 s on lava. Temper below
  727 °C stays soft, then thirds blue, bronze, straw; the lower half of the straw band is safe even at Smithing 1. Fine and up add upgrade slots;
  Masterwork adds an ability slot and a socket. Smithing 8 XP per ingot (x5 first). Salvage grade weights Rough 30,
  Plain 40, Fine 20, Superior 9, Masterwork 1. Prefabs have fewer slots and a born set gimmick (DESIGN-CALLS gear call
  10, #1007).
- **Checks:** `ForgeGameTest` (7), `ForgeHeatGameTest`, `PrefabGameTest` (2), `SetGimmickGameTest` (4),
  `AssemblyGameTest`, `TrimGameTest`. Follow-ups #300-#305, #393.

### 4.3 Tinkers materials and boss traits
Role table `docs/progression/material-roles.md` L47-126 (the swap test). Boss materials: Bellbronze (Tolling),
Shardglass (Unbinding), Verdigris (Sunfed, still against regrow-in-sun), Scorchsteel (Scorching), Cinderite
(Slagcutter), Galebrass (Ballast), Warden carapace (Listening), Tithebone (Denying), Dragon membrane (Wingbeat), pallet
stone (Stopwork), Wyrmglass (Tether), Fulgurium (lossless), Prismium (Lit: +1% per light level, to +15%), Nullium
(Unmake), Wakesteel (Put Back), Bellwood (Unpinning). Foundry breakers (`#exile_tinkers:foundry_breakers`): Cinderite,
cobalt and its alloys; Scorchsteel deliberately not. Checks: `AetherTraitGameTest` (4), `DepthVerbsGameTest` (6),
`UndergardenTraitGameTest`, `BindingTraitGameTest`, `HardbiteGameTest`, `ThunderstrikeGameTest`, `ConductionGameTest`.

### 4.4 Sockets, jewelry, accessories
`docs/accessories.md`, `docs/gemcutting-and-jewelry.md`, `RULES/accessory/`, `EC/accessory/`, `compat/CuriosPool`.
Accessory pool 3 slots growing to 6; ammo 1 to 3; bullets 1 to 3; one shield slot. Combination: one silver plus the
act's metal (1 brass, 2 electrum, 3 bronze, 4 Scorchsteel, 5 cobalt; 6 and 8 echo shard and platinum); 27 combos;
eight accessory affixes. Checks: `AccessoryGameTest`, `CuriosAccessoryGameTest`, `AccessoryRulesTest`,
`AccessorySlotsTest`, `WornShieldGameTest`. Gaps: Artifacts loot not split by act (#418); Terraria-name check
`tools/lang/terraria_names.py --check` (#2181). Invalid items in accessory slots: handed-on fork h-ad18b9.

### 4.5 Guns, forms, relics
- **Where:** `docs/guns-and-brewing.md`, `docs/gun-forms.md`; `RULES/gunsmithing/{GunForm,GunStats,GunWear}.java`;
  `ET/gunsmith/`, `ET/vise/`, `compat/irons`, `compat/ntgl`; `data/exile_tinkers/exile_tinkers/gun_forms/`;
  `tools/gen_gun_forms.py`.
- **Balance criteria:** house conditions: Kickwell x1.6 airborne; Steadman spread x0.35 and recoil x0.5 after 4+ shots
  in 2 s; Harrow x1.5 rate sprinting; Lastwick x1.75 after 1.5 s; Spitefire free rounds at 50% HP or less; Redhand
  x1.4 within 5 s of a kill; Bracewright double shot sneaking; Endmark x3 on the last round. Effects clamp 0.25-4.0;
  stats 0.5-2.0, grade step 0.05, lock step 0.08. Wear at least 50 shots; Rough lock misfires 15%; 4 ingots to mend.
  Salvage 5% per raider; relic 35%. Ammo: copper ball (1), lead (2), steel core (4). Gun acts: flintlock, musket 1;
  blunderbuss, revolver 2; six-shooter, nailgun 3; arquebus, gatling, blazegun 4; clockwork rifle, launcher 5.
- **Checks:** JUnit `GunFormTest` (8), `GunStatsTest` (5), `GunWearTest` (4); GameTests `GunFormsGameTest`,
  `GunAssemblyGameTest` (2), `CgsGunGameTest` (4), `ViseGameTest` (3). Gaps: NTGL limits #727, sprites #728.

### 4.6 Ammo stores and turrets
`docs/ammo-and-turrets.md`; `RULES/{Turrets,Ammo,AmmoRefill}.java`; `EC/defense/`, `compat/cbc`. Arrow turret range 16,
interval 20, speed 3.0; cannon 48/5/4.0; coin 16/15/2.5 (`Turrets.java` L27-34); ammo slots 1 to 3; turret kills train
nothing. Checks: `TurretsTest` (10), `AmmoTest` (7), `AmmoRefillTest`, `TurretGameTest` (4), `AmmoStoreGameTest` (3),
`AmmoSlotGameTest` (4), `CoinTurretGameTest`. Gaps: gun turret #478, CBC pitch and muzzle speed #477, trap mode #1197.

### 4.7 Explosives
See [making.md](making.md) § Explosives for fuses and sizes. Acts: clay grenade, powder, fill, wet, smoke, popper 1;
bore, honey, dry, beenade 2; dynamite 3 (breaks hardness 5); magma 4. Smoke radius 4 for 10 s; honey slows within 4
for 6 s; bees 12 blocks, 20 s; bore 2x12; magma burns 8 s, lava cools in 10 s; mines trigger at 1.5 blocks.
`ExplosivesGameTest` (9-10). Sprites #1960.

### 4.8 Implants
`docs/implants.md`, `RULES/implant/`, `EC/implant/`, `config/exile_core-implants.toml`: strength floor 25%; 1 base slot
plus 1 from the frame; placeholder servo +0.5 attack (arms), +0.03 speed (legs); kept through death. `ImplantTest` (6),
`ImplantGameTest`. CelesTech and Oritech adapters, mirror block and art not built (#19).

### 4.9 Superb Warfare
`docs/warfare.md`, `ledger/warfare.csv`, `pack/config/superbwarfare-server.toml`: sandbags blast resistance 20, CIWS
1,200 rounds/min, Wave-Force 350 damage (untuned, #610); explosions break no blocks; friendly mines on. No checks.

## 5. Mobs, invasions, defence, command

- **Bestiary** (`docs/bestiary.md`, `RULES/bestiary/`, `EC/bestiary/`, `tools/bestiary/gen_systema.py`,
  `gen_accounts.py`, Frontier `BestiaryCheck.LIVING`): study stages monster 1/5/10/20/30, boss 1/2/3/5/8, creature
  1/3/5/10/15; stage XP 30 (x5 first); Exploration bonus up to +50%; sketching kit 64 uses. `BestiaryGameTest` (4),
  `CritterCatchGameTest`, 10 JUnit classes, `HuntTrophyGameTest` (trophy on the 50th kill).
- **Factions and mob uses** (`docs/mob-uses-and-factions.md`, Legends `factions/`, `RULES/FactionStanding.java`):
  standing -100..+100; hostile below -25, wary -25..25, friendly 25+ (a resident moves in), allied 60+ (enlist
  fighters); pelts for 21 species. `FactionGameTest` (3), `EnvoyGameTest`, `RecruitGameTest`, `FactionStandingTest`.
  #1236-#1240.
- **Invasions** (`docs/invasions-and-defense.md` roster L196-214, `invasions-and-command.md`; Legends
  `raids/invasion/`, `RaidForce`, `legends/invasions/*.json`, `raid_forces/*.json`; `RULES/defence/`): muster ring 48,
  hall 6, 8 bearings; core roles 40%+, each specialist up to 35%, floor 0.1; muster +0.5 per player to x3.0, +0.25 per
  step, 3 steps (`Muster.java` L26-36); wall height 1.5+; shield arc 60°; archers keep 6-14 off; sap resistance 6; rest
  5 days after an invasion (10 after two close); a sacked town loses 15%; leader x(1 + 0.75(n-1)) within 48, leash 80;
  eruption pollution 0.4, share 0.34, delay 30 s, warning 3 s; Smog Night pressure 0.25+; Long Toll line 4.5; snares
  hold 3 s; listening drum range 24, hold 100. Unlocks: Hollowed Muster after the Ring; Shard Brood after the
  Matriarch; Undermining after the Mossback; Gleaning, Drowned Muster, Wreckers after the Keeper; Cinder Host, Storm
  Night after Regent and Orrery; Hush after the Warden; Smog Night after the Wither; Starfall Muster, Eclipse after the
  Dragon; hangar crews at 9; Reach incursions at 10. Checks: JUnit `AssaultTest` (9), `EdgeWalkTest` (12), `MusterTest`
  (12), `ReadinessTest` (6), `ListeningTest` (3); Legends `WallSurvey`, `DefenceAnswers`, `Eruption`, `Snare`, `Toll`
  (6), `Relief`, `Hunter`; Core `ListeningDrumGameTest`. Waiting: Dissonance and Harmonizer (#13), roles #555-#557,
  playtest #421; failing GameTests #1995, #1938, #1947.
- **MineTorio biters** (`legends/raid_forces/biters.json`, DESIGN-CALLS L3565-3572): air pressure 0.1; small Act 3;
  medium and spitters 4; chargers and burrowers 5; big and bombardiers 6; behemoths and tankers 7; nests from 3,000
  blocks; Stackfed leader x3 HP; burrowers can't dig concrete. Death body vs GraveStone unresolved (#632).
- **Exile Command** (`mods/exile-command/`, `RULES/command/`): post 12+ above the median ground on a 16-block ring;
  town radius 96; sight 160; own floor seen within 6; squads 1-9; volley beat 30, reach 24; wall plan 1-6 high
  (default 3), up to 48 columns; alarm calm 1,200 ticks. GameTests Command (10), Rts (8), Role (11), Squad, Alarm,
  Mender, Commanding; JUnit `SquadsTest` (11), `VolleyAndWallTest` (8), `WallPlanTest` (5), `AlarmTest` (7).
- **Clay Soldiers warband** (`mods/clay-soldiers/FORK.md` L60-91, `EC/combat/Warband.java`): defend within 8, follow
  beyond 8, stop at 3; range 128. No tests.
- **Monster Expansion hunts** (`FORK.md`, DESIGN-CALLS L4707-4735): Skrythe Act 2, Ignathos 3, Rakoth 4, Leivekilth 5,
  Rhyza 8; coin worth 300-600, 400-800, 600-1,000, 1,500-3,000, 5,000-10,000; one anchor per 60x60-chunk cell, no
  respawn, repeats only by bounty (#1472). No tests; gear to prefabs #1470.
- **Exile SCP** (`mods/exile-scp/`; [docs/exile-scp.md](../../exile-scp.md)): carbuncle reach 5, grip 1.0, mouth x2, stun
  40, ranged x2, below y 40; Composer 40 HP, sight 40, gives up after 100 ticks. `MutationTriggerGameTest`,
  `CarbuncleGameTest`, `CarbuncleWardGameTest`, `MutationTest`, `CarbuncleRulesTest`.

## 6. Body, sickness, death

- **Per-limb body** (First Aid New 1.3.6, `pack/config/firstaid-server.toml`; `RULES/body/`; `EC/body/`): config
  causeDeathHead false, sleepHealPercentage 0, injury debuffs off, lowSuppression 0.24. `BodyConfig` L44-61: head 4,
  torso 6, arm 4, leg 8 (+1 per Vitality pick); hit lines head above 0.80 of height, torso above 0.45, arm share 0.30;
  penalties at zero: blur 0.6, study 0.5, stamina 0.5, healing 0.6, swing 0.5, work 0.5, leg speed 0.5; parkour stops
  at 0.25 injury; bandage 3, splint 1, rest 1/min after 30 s, a bed heals half the missing torso; wound line 75%;
  infection after 600 s untreated; sickness 1,200 s; sick factors healing 0.5, stamina 0.75, speed 0.9. Checks:
  `BodyTest`, `AreaTest`, `BodyCallersGameTest`, `DeepGameTest`, `AreaExposureGameTest`. Gap: no test of boss-hit part
  location or finishers "through armour".
- **Sicknesses** (`RULES/body/Sickness.java` L10-28): food poisoning (restorative flask), lung (good-home bed),
  infection (medicinal dish), Resonance (town healer), radiation (iodine draught), pressure (sealed-room bed); exposure
  decays 1/1800 a second. `RadiationTest`, `RadiationGameTest`, `GeigerCounterGameTest`, `MovementAndSicknessGameTest`
  (5), `GrimeGameTest`, `ContinenceGameTest`. Cures waiting on Ian: #80.
- **Death and graves:** GraveStone 1.0.40: the whole inventory and half the purse (rounded up) wait in the grave; ghost
  off; charms of keeping and Resolute Ivy cut. Soulbound takes a soul crystal (DESIGN-CALLS L886). One death message,
  body and grave (7ed7a90f). No tests; GraveStone vs MineTorio's body (#632).

## 7. GameTest inventory (combat, gear, mobs, defence)

- exile-frontier boss/: ArenaSeal 1, AttackDirector 1, BossArena 1, BossCombo 1, BossCore 3, BossFinisher 7, BossLever
  4, HealthCeiling 1, KeeperShapes 5, OrreryRings 4, OrreryVane 3, RegentLeap 3, RegentOrgan 2, RegentPummel 4,
  TollingRing 2, Kaplan 6, Matriarch 5.
- exile-core: Wield 2, MobLevel 1, Turret 4, ListeningDrum 1, Explosives 9, Implant 1, Accessory 1, AmmoSlot 4,
  AmmoStore 3, WornShield 1, Gear 2, KillCam 4, Stealth 3, Bestiary 4, HuntTrophy 2, Pelt. None for `bossfight/`,
  `trial/`, `Warband`.
- exile-tinkers: FightVerbs 6, Bridge 2, GemSetting 2, WorldTiers 1, AccessoryCategory 1, Prefab 2, SetGimmick 4,
  GunForms 1, GunAssembly 2, CgsGun 4, Vise 3, ClassTools 5, Forge 7, LeadLining 2 and the trait tests.
- exile-legends: Faction 3, Envoy, Recruit 4, Eruption, Snare 3, Toll 6, WallSurvey 3, PostSurvey 3, DefenceAnswers 4,
  Relief 4, Hunter 3. exile-command: Command 10, Rts 8, Role 11, Squad 5, Alarm 5, Mender 4, Commanding 6.
  exile-commons: CoinTurret 2, TrophyWard 5, Watch, Dungeon. monster-expansion, clay-soldiers: none.
