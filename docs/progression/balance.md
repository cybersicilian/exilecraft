# Combat balance and the difficulty curve

Plan started 2026-12-06 (Ian: "let's start planning out game balance and progression balance especially as mobs get
more difficult"). This is the plan and its defaults. Ian's calls are in [DESIGN-CALLS.md](DESIGN-CALLS.md) § Combat balance; the open
work is on the issues in § Order of work.

## Where things stand today

What the pack already has, checked in code on 2026-12-06:

| Piece | Where | What it does | Gap |
|---|---|---|---|
| Mob level 1 to 100 | `exile_core/event/MobLevels`, `MobLevelTable`, `data/exile_core/exile/mob_levels/` | Stamps `exile_core:level` on spawn from bands (entity, structure, biome, dimension; most specific wins). 200 bands: about 195 by entity from the ledger, plus `aether.json` | **The level changes no stats.** It only scales skill XP (`SkillRules.levelGapFactor`, ±5% a level, 0.1x to 2x). Places have almost no bands: the Nether, Undergarden, Core, Welkin, Moon and Reaches are unbanded |
| Act bands | `Scaling.ACT_BANDS`, copied in `tools/progression/pacing.py` | Act 0 is 1-5, Act 5 is 36-45, Act 10 is 85-100 | Moves to 1-999 (Ian's card, 2026-12-06; § The level scale) |
| Monster growth | `Scaling.monsterMultiplier`, `RulesConfig.monsterGrowth = 1.045` | 1.045^(level-1): x1.5 an act, x78 at 100, for health and damage alike | **Never called.** And one factor for both is wrong (see the health/damage split below) |
| Boss party scaling | `PartyScaling`, `Scaling.partyHealthFactor` | Health x(1 + 0.75(n-1)): x3.25 for four | Bosses only; ordinary mobs don't scale with the party |
| Boss fairness | `boss/AttackDirector` | Tell cap, landing spacing, per-player grace | "Damage as a share of on-band health" is still owed: it needs the yardstick below |
| Boss telemetry | `/exile trial`, `exile-trials/fights/` | Ian plays bosses immortal and feeds fight JSON to an assistant | Bosses only |
| Elites | Apotheosis world tiers, `exile_tinkers/bridge/WorldTiers` | Tier follows the player's act (Haven 0-1 ... Pinnacle 9-11): affixed elites and loot | Tuned by Apotheosis defaults, not against our acts |
| Resistances | `Resists`, [resistances.md](../resistances.md) | DCSS pips on worn things | "First pass: no balancing". Few mobs deal typed harm yet, so pips rarely matter |
| Mob stats | each mod's own | Mowzie's, Alex's Mobs, Aether, Variants&Ventures, Enderman Overhaul, ... all ship their own numbers | Nothing ties a mod's numbers to the act it sits in. A level 60 mob from one mod can be weaker than a level 10 mob from another |

So the pack labels difficulty but doesn't make it. The plan below makes the label true, then makes difficulty rise
through what mobs *do*, not only their numbers.

## Done looks like

1. A table, generated from data, of every hostile mob's health and damage against the on-band player of its act, with
   no mob outside its role's target window (a check in `tools/progression/`, like `check_ladder.py`).
2. In game, a mob's level means something you can feel and see: on its look-at card, and in how many hits it takes and
   how hard it hits.
3. Every act brings at least two new threat verbs, each with two or more answers from that act's kit
   (rule 13, many roads).

## The level scale: 1 to 999

**Ian's card (2026-12-06): mob levels run 1 to 999**, the character level's scale (#1835). The globe's area rings
already use it (`ring_levels` in `exile_wilderness/geography/overworld.json`: Wake 1-50, settling 50-200, frontier
200-360, hardlands 360-550, outlands 550-850, beyond 850-999, each the act bands of the acts the ring holds, #1825), so a mob's level, a place's recommended level and the
character level become one number a player can compare at a glance.

Agent defaults (rule 10), changeable in one table:

| Act | 0 | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 |
|---|---|---|---|---|---|---|---|---|---|---|---|
| Mob levels | 1-50 | 50-120 | 120-200 | 200-280 | 280-360 | 360-450 | 450-550 | 550-650 | 650-750 | 750-850 | 850-999 |

- The old bands times ten, so every band, ledger row and rarity gate (5/20/36/55/75 become 50/200/360/550/750) moves
  by one rule, and the rings line up: the Wake is Acts 0-1, the frontier Acts 3-4, the outlands Acts 7-9.
- **The XP gap rule keeps working:** it compares a weapon skill (1-99) with the mob's level divided by ten, at the same
  ±5% a step and 0.1x to 2x clamp.
- `LevelBands.Band` accepts up to 999; `Scaling.ACT_BANDS` stays the one source and `pacing.py` reads it instead of a
  copy.
- Within a band, a level is a fine step (about 1% harder each level at the steep curve), so one level more never
  matters and fifty always does.

## The method: a yardstick, then budgets

Balance from first principles has one denominator: **the on-band player**, the kit a player of that act can be
expected to have. Every mob, elite and boss is then a budget in that player's units (hits to kill, hits to die), so
the numbers stay right when the player side changes.

### 1. The yardstick (one row per act)

Computed by a tool from the data the pack already holds, never typed by hand:

| Column | From |
|---|---|
| Damage per hit and per second, by archetype (melee, ranged, magic, summoning) | Tinkers material stats for the act's head/limb materials ([ladder.md](ladder.md)), plus the act's usual modifiers, plus the skill's flat bonus at the band's middle level ([passives.md](passives.md)) |
| Effective health | Hearts (base, species, passives), armour and toughness from the act's Tinkers armour materials, after vanilla's armour formula |
| Resistance pips | The act's armour materials and clothes (`material_resists`, `resistances.json`) |
| Healing per minute | Food, brews, Warding at the act |

Built 2026-12-06 (#2255): `python3 tools/progression/yardstick.py` writes
[balance/yardstick.json](balance/yardstick.json) and the table [balance/yardstick.md](balance/yardstick.md), from
[balance/budgets.json](balance/budgets.json) (role windows, the rise, aliases, the boss list); `--check` says whether
they are current. It needs no jars: what it reads from Neo Tinkers, Apotheosis and Modular Golems is recorded in
[balance/jar_values.json](balance/jar_values.json) (#2623, #2642), and
`python3 tools/progression/yardstick_owed.py --record` re-records it when a jar is bumped or a pick changes (a Tinkers
record that no longer matches `neotinkers_file` or the picks makes it read the jar instead). It counts the best sword and plate set the role table opens by each act, at the act's skill level, and
turns each role's budget into a mob's max health and raw damage. What it found:

- **The player's damage grows only about x2.4 from Act 0 to Act 10** (plain sword DPS 9 to 22), and almost all of it
  by Act 5: no Tinkers material opens after manyullyn until moonhorn in Act 9. Acts 6 to 8 add nothing to a sword.
- **Armour stops at Act 5** (fiery plate, 20 armour), and Act 9's moonhorn adds only toughness. Vanilla's formula
  then lets about 30% of a hit land, so mob damage from Act 5 on reaches you almost one-for-one.
- So, on the plain kit, mob health across the game spans about x7 (a common: 17-28 at Act 0, 115-200 at Act 10), and
  raw damage about x7. The steep curve has to come from modifiers, affixes and verbs, or from a gear ladder for
  Acts 6-8 and 10 (prefabs and the later metals are not Tinkers materials yet).
- **Every built boss is under its solo window** (3-6 minutes at 40% uptime): the Gale Orrery at a quarter of the
  low end, the Tolling Ring and Matriarch at a third, Kaplan just at it. Either early boss fights are meant to be
  shorter than 3 minutes, or they need more health: a call for Ian, checked by trials (#2077).

**Bosses raised (Ian, 2026-12-06: "Raise boss health").** Each built boss's solo health is now at or just above
the low end of today's window: Tolling Ring 1000, Splinter Matriarch 1150, Foundry Keeper 1650, Slag Regent 2400,
Gale Orrery 2100, Vohr Ym Terat 4100, Selenarch 4500, Kaplan 4850. Phases, splits and parts read shares of max
health, so their beats are unchanged. The Orrery's planets keep their 36.

**The weapon curve and the mobs, Acts 0 to 4 (Ian, 2026-12-15: "we do need to fix the weapon curve and mobs both").**
Uncompiled; the build and play check is [#3515](https://github.com/cybersicilian/exilecraft/issues/3515).

- **Blades step every act.** The best Act 2 and Act 3 sword was Act 1's slimesteel on pig iron. Now each act's core
  metal is its best head: flint 1.25, iron 2.0, silver 2.5, bronze 3.0, steel 3.5, manyullyn 4.0, with the act's
  sidegrades a quarter to a half under it (they bring a verb, not the number). The sword with its usual picks is
  1.21, 1.23, 1.00, 1.11 and 0.93 of the road in Acts 1 to 5. Most of the road's rise still comes from affix rarity
  by world tier, not from the metal (plain gap 0.87 falling to 0.52 by Act 4).
- **Guns sit on the road.** A built gun's damage follows its barrel's head attack (`GunStats`), which the yardstick
  now counts, and each gun plan carries a `damage` factor for its kind: blunderbuss 0.55, six-shooter 0.7, nailgun
  0.75, gatling 0.7, musket 1.5, arquebus 2.0. Best gun by act: 10.0, 18.5, 25.4, 33.9 (0.81 to 1.13 of the road)
  where the blunderbuss was at twice the road from Act 2.
- **Bows are not fixed.** Limbs step with the heads, so each act's best bow is its core metal, but the bow is 0.25
  to 0.5 of the road and Tinkers arrows' heads are not counted yet:
  [#3516](https://github.com/cybersicilian/exilecraft/issues/3516).
- **Mob and boss health are on the road at every act** (`budgets.json` `mobs_on_road`). A window's health is the
  target column's, so a common takes its role's hits from the kit the player really swings (an Act 4 common is
  89-148 health, was 41-69). Damage stays set against the act's real armour, which is ahead of the road in Acts 1
  to 3. Every act is on it because an act left off would have softer mobs than the act before.
- **Bosses raised again to the low end:** Splinter Matriarch 1500, Mossback Engine 2300 (now in the check), Foundry
  Keeper 3450. Tolling Ring stays 1000. Acts 5 to 10 read low against the road:
  [#3517](https://github.com/cybersicilian/exilecraft/issues/3517).

**Rising over the tiers, like Terraria (Ian, 2026-12-06).** Content and progression must span and increase over the
tiers. The yardstick's target road grows Act 0's kit by x1.35 damage and x1.2 effective health an act (about x20 and
x6 by Act 10; Terraria's road is about x30 and x5-8), and writes each role's budget against it. Today's kit falls off
the road from Act 2 (damage gap 0.75) to Act 10 (0.12). The gear ladder has to climb to it
([#2482](https://github.com/cybersicilian/exilecraft/issues/2482)); mobs and bosses move to the target column act by
act as each act's gear reaches its row, never before, so no fight is set for gear that doesn't exist yet.

**The owed columns, counted (#2480, 2026-12-07).** `tools/progression/yardstick_owed.py` adds, per act, the sword
with its usual modifiers and Apotheosis affixes, a longbow of the best limb and the best gun plan open, a reference
bolt (Iron's firebolt at the act's spell level), the usual constructs (Modular Golems), healing per fighting minute
(food, the Mending flask, the Warding heal) and hearts (species, implants, hearty accessories, the Vigor flask). The
picks a player makes are recorded in `budgets.json` "owed"; the rest is read from the mods' data and jars. The target
table now sets this all-in kit (the best single damage source plus constructs) against the road. What it found:

- **Modifiers and affixes are most of late melee.** Sharpness from Act 4 and the world tier's usual rarity (rare at
  Ascent, epic at Summit) take the sword from x1.3 of plain at Act 1 to x3.4 from Act 6: about 60 DPS against plain
  17. They roughly double late damage, as #2480 feared, and more.
- **With them, damage is on or above the road at every act** (all-in gap 1.3 to 2.4, against plain 0.12 at Act 10).
  The road's damage target is met by affixes and constructs, not by materials. Constructs are the biggest late
  source (two to three golems, 70-165 DPS from Act 6), so summoning is the archetype to watch in boss trials.
- **Guns jump early.** The blunderbuss (a gun plan at Act 2) gives about 29 DPS, twice the road at Act 2. Its 22 is
  the whole shot, settled from the code (#2623): 8 pellets share it and all of them land at point blank. From Act 4
  Create Gunsmithing's gatling is the best gun open (32 to 40 DPS); all four of its guns are read now. Bows lag
  every other source (6 to 23 DPS), so plain archery needs its verbs (the broadhead, Gale limb, Displace) or a limb
  ladder.
- **Health falls off the road late.** Hearts reach 33.5 by Act 8 (hearty accessories only: no species or implant
  adds health yet), 40 with the Vigor flask. With plate stopping at Act 5, all-in effective health is 0.93 of the
  road at Act 10 (plain 0.55). Late health needs armour after Act 5 (#2482) or health implants.
- **Healing grows about x20** (4 a minute at Act 0, about 75 by Act 10), mostly from the Mending flask and the Warding
  heal; food alone stays under 12 a minute.
- **Later gear:** starsteel is a Tinkers material (Act 7); platinum and tungsten are not yet. Prefab plans open in
  every act, fewest in Acts 7, 9 and 10 (four each).

Still not counted (the output's "still_owed"): Tinkers arrows' own heads, other spells
and schools, gems and enchanting, the verbs of trophy parts and Artefacts, and Paraglider's Heart Containers.

**Each class on the road (#2482, 2026-12-07).** Like Terraria's, the road is met by each class alone, not by the sum:
the yardstick's "Gap melee" is the sword with the act's usual picks against the road, and "Gap bow" the longbow. The
late heads now climb to it: starsteel 6 (Act 7), enderite 10.5 (Act 8) and moonhorn 18 (Acts 9 and 10, until a Reach
metal is a Tinkers material), against manyullyn's 3.5, so the melee gap is 0.81 to 1.06 from Act 2 to Act 10 (1.32 at
Act 1). Their limbs climb past knightmetal's too, so each act's best bow is its own material, but the bow alone stays
near 0.2 of the road until Tinkers arrows' heads are counted. Health all-in stays 0.93 to 1.23 from Act 7 without
new plate. Mobs and bosses still sit at today's windows: moving them to the target column is the next step, act by
act, and the all-in sum (best class plus constructs, 1.7 to 2.4) says constructs stack on top of a class.

### 2. Budgets by role, rising steeply

A mob's role is how it threatens you; its level picks the act's yardstick. The windows below are **Act 0's**.

**The curve rises steeply (Ian's card, 2026-12-06).** An on-band fight gets about 25% harder each act, split evenly:
hits to kill and the hit's share each grow x1.118 an act, so by Act 10 both are about x3. An Act 10 common takes 9-15
on-band hits and each of its hits takes a quarter to a third of you. Two caps keep it fair: a common's or skirmisher's
hit never passes 35% of on-band health, and a bruiser's 50%; past a cap, the rest of the rise goes into hits to kill.
**The caps hold only on band** (Ian, 2026-12-06: mobs "can absolutely deal more than 35% / 50% damage if they're
massively out of difficulty"). A mob above your band hits by its own level's numbers against your kit, so a mob two
or more acts up can take most of your health or kill you in one blow: that is the soft gate, and its red level mark
is the warning.
The late game asks for preparation (pips, the right weapon for the foe, broken limbs), which is where the verbs below
come in.

| Role | Hits to kill it (on-band melee, Act 0) | Its hit, as a share of on-band effective health (Act 0) | Notes |
|---|---|---|---|
| Swarm (rats, imps, slimes' children) | 1-2 | 3-5% | Danger is in numbers |
| Common (zombie cousins, biome creepers) | 3-5 | 8-12% | You survive about ten of its hits |
| Bruiser (fallen knights, mutants) | 8-12 | 15-20% | Slow, telegraphed |
| Skirmisher (fast, ranged) | 2-4 | 6-10% | Hard to pin, not to kill |
| Elite (Apotheosis affixed) | x2-3 its base role | x1.25 | Plus one affix verb |
| Mid-boss | 30-60 s solo | 20-30% big hits, telegraphed | Party-scaled like bosses |
| Boss | 3-6 min solo | 30-45% big hits, 5-10% chip | AttackDirector already holds the fairness rules |

A creeper's blast is its own row: up to 50% on band, never a one-shot at full health on band.

### 3. Split health from damage

One growth factor for both breaks the game: armour in vanilla's formula tops out at 80% reduction, and hearts barely
grow, so mob damage x78 at level 100 one-shots any kit. The budgets above fix this by construction: **health follows the
player's damage**, which grows a lot (Tinkers materials, modifiers, skill bonuses), and **damage follows the player's
effective health**, which grows little. Expect roughly x30-80 health and x4-8 damage across the whole game; the tool
reports the real figures. `monsterGrowth` becomes two values (or goes away, replaced by the yardstick).

### 4. Normalise each mob to its band, keeping its shape

On spawn, Exile Core already stamps the level (`MobLevels.onSpawn`). It then also sets the mob's max health, attack
damage and armour so they land in its role's window at that level. **The mob's own ratio stays**: a mod's glass cannon
stays a glass cannon, only its totals move. Per-entity data, generated, so no mob gets bespoke code:

```json
{ "entity": "variantsandventures:gelid", "role": "common", "damage_type": "cold" }
```

The generator reads each mob's native attributes (dumped once from a booted server, `/exile balance dump`) and writes
the multipliers; the spawn hook only applies them. Bosses keep their hand-tuned numbers and use the yardstick only for
the AttackDirector's "share of on-band health".

**Built (#2250, uncompiled and not booted).** Roles: `python3 tools/progression/mob_budgets.py --seed-roles` gave
each of the 373 bestiary monsters a role in [balance/mob_roles.json](balance/mob_roles.json), read from its behaviour
text (swarm words, then bruiser, then skirmisher, else common; a page's own `"role"` wins, hand edits stay); about
205 common, 110 skirmisher, 35 bruiser, 20 swarm, to be corrected by hand where the words mislead. `--write` puts the
yardstick's role windows per act and the roles into Exile Core's `data/exile_core/exile/mob_budgets/budgets.json`;
`MobBudgets` applies them when the level is written (`MobLevels`), or on the tick after a world-generated or
pre-#2250 creature joins. The arithmetic is `libs/exile-rules` `combat/RoleBudget` (same in the tool): an act's row
stands at its band's middle and levels between take the geometric step; the mob's own health over damage against
the role's at Act 0 tilts it inside the window (a glass cannon stays one, clamped); a mob with no melee attribute
counts as the role's middle damage. Health is a saved max-health modifier; damage is a factor on everything the mob
deals (arrows and spells too); a blast scales by the role's growth since Act 0 and never past half the struck one's
max health. Mobs use today's windows, not the target road, until each act's gear reaches its row (§ 1). Unbanded
creatures (no place or entity band) keep their native numbers, and armour stays native everywhere.

### 5. Where a level comes from: the place

A mob's level comes from **where it stands**, then from what it is: biome, structure and dimension bands first, the
entity band as a fallback. Never from the player's act: the world stays a map you read (soft gates, README rule 12),
and walking a level 20 kit into a level 50 cave should be a warning, not a matched fight. Bands owed:

- Dimensions: Undergarden, Nether, Core, Welkin, Moon, each Reach.
- Structures: every dungeon on the ledger already has an act; give each a band.
- The globe: distance from the Wake and latitude bands on the overworld (the poles and the far side harder), so
  wandering out is its own soft gate. Ties to [globe.md](../globe.md).

Within a band, depth or a structure's floor can add a few levels (the Ziggurat already runs Act 3 to past Act 10).

### 6. Show the level

The look-at card (Jade) and the bestiary show the level against yours: white on band, yellow a band above, red two or
more, grey below (icons before words: a skull pip count, not text). A red mob is the soft gate made visible.

## Content to fill the road

Ian, 2026-12-06: "we should of course need to expand mobs and weapon content substantially then to accommodate
this". `python3 tools/progression/content_census.py` counts what each act has and writes
[balance/census.md](balance/census.md) against [balance/census-targets.json](balance/census-targets.json). Today:
349 hostile mobs, almost none our own (5); 13 met in Act 0, 18-30 in Acts 6-8, **none in Acts 9 and 10**; no new
weapon material in Act 10 and no new armour material in Acts 6, 7 and 10; no Artefacts.

### Mobs: 400 and more, each spanning acts (Ian's cards)

- **About 400+ hostile mobs, and a mob is not one tier.** A mob is met across several acts, its level from the place
  (§ 5), so a page carries `"acts": [first, last]` and counts in each. Floor: 40 met in every act, every role present.
- **Families, plus ports.** Most new mobs come as our own *families*: one silhouette whose later forms add a
  behaviour (mobs-for-scaling P2; Terraria's slimes and zombies by biome), each form a PartedMob on GeckoLib, spanning
  the acts. Ported mods give breadth where a family would only repeat one (README's port rule: Ice and Fire,
  Whisperwoods, Sully's Mod and the like). The Moon (Act 9) and each Reach (Act 10) get rosters of our own.
- **Order:** Acts 9 and 10 (empty), Act 0 (13), Acts 6 to 8; then spans and roles on every page, so the census reads
  the real floor.
- **Spans and roles are on every page (2026-12-13).** `tools/progression/mob_spans.py` writes each monster's span from
  its places (first its page's act, last as far as its habitat reaches), and `mob_roles.json` holds a role for each.
  Acts 1 to 9 meet the floor with all four roles. Act 0 (13, no swarm) and Act 10 (22) are short: how to fill them is
  [#3468](https://github.com/cybersicilian/exilecraft/issues/3468), and building the planned families is
  [#3469](https://github.com/cybersicilian/exilecraft/issues/3469).

### Weapons: the road, a few forms, and Artefacts

- **Materials on the road** (#2482): each act's material reaches its target row; Acts 6, 7 and 10 need armour and
  Act 10 a weapon material first.
- **A few new forms, filling gaps** (Ian's card): a new Tinkers form only where an archetype has nothing new for
  several acts, each a new way to fight (a tethered chakram, a flail, a halberd, a repeater crossbow). The census
  (`balance/census.md` § New forms) lists each archetype's forms and trophy parts by act. It found melee and ranged
  with nothing new in Acts 6 to 8, so the **Flail** (whirls round you) and the **Repeater** (a magazine of bolts on
  one draw) open at Act 7 (#2488). No archetype now goes more than one act without a new form or trophy part; the
  chakram and halberd were not needed.
- **Artefacts: 3 or more per archetype an act (Ian's card), about 130.** An Artefact is a unique weapon (or piece) that
  exists **once per server**: once it is made, nobody else can have another.
  - **Sources (Ian):** each Artefact is craftable, findable or purchasable. Crafted, it is built like a prefab and
    takes the **quality system** (parts' grades and the fit, `ForgedTools`); found (a boss, a vault, a history site)
    or bought (a merchant or the Emporium sells it once), it rolls its grade like a legendary (`LegendaryLoot`).
  - It is a real Tinkers item (the prefab rule): born with its verb, modifiable, a name and a line in the Chronicle
    for each holder.
  - **Agent defaults:** the server keeps a registry of every Artefact and its stack's id; once made, its plan, loot
    entry or shop listing gives nothing more. A copy whose id is not the registry's is removed (duplicates, creative).
    It drops into a grave like anything else, so others may take it. Destroyed or lost (lava, the void, a despawn,
    a deleted character), it returns to its source after 7 in-game days, to be made, found or bought again: never a hole.
  - **Built (#2485, uncompiled):** Exile Core's `artefact` package holds the generic part: `ArtefactSpecs` reads
    `data/<ns>/exile/artefacts/<id>.json` (`item`, `act`, `archetype`, `source` craft/find/buy, `plan`, `seller`,
    `price`; name key `artefact.<ns>.<path>`); `ArtefactLedger` (SavedData) keeps each id's state from
    `libs/exile-rules` `ArtefactState` (unmade, held, lost; lost returns after 7 days); `Artefacts` marks the stack
    (component `exile_core:artefact`, id + token), claims, sweeps inventories every 2 s (claims pending stacks,
    removes copies) and loses one whose item entity is destroyed. Finds use the loot function
    `exile_core:artefact` (`{"artefact": "<id>"}`, after `exile_tinkers:legendary_grade`); Core's shop refuses a
    listing made since and Rhev's Emporium lists one unmade Artefact per visit (seller `exile_legends:emporium`).
    Exile Tinkers' `ArtefactPlans` puts a craft spec's prefab plan on the bench (graded by the fit, claimed as the
    joint locks, refused once made), builds and grades found/bought ones, and keeps the mark in tool persistent data
    so a Tinker Station rebuild keeps it. The ledger is keyed by id alone, so the history's generated artifacts
    (docs/realms.md R9, #1425) can share it. No specs exist yet: the catalogue is #2486.
  - The five prefab weapons there are today (athame, briar sickle, cinderhew, kelpweave blade, thornbow) stay prefabs
    anyone may build (the athame is herbcraft's knife).

## Rising difficulty: verbs, not numbers

Numbers keep an on-band fight steady. What makes the game harder as acts rise is what mobs **do**. Each act adds
threat verbs, and each threat has two or more answers in that act's kit (combat-classes ladder, resistances, tools).
First draft, to be filled against the bestiary:

| Act | New threat verbs | Answers in that act's kit |
|---|---|---|
| 0 | Melee rush; night; packs of wolves | Shield, spear reach, fire, walls |
| 1 | Ranged foes (Verdant skeletons); poison | Cover, shields, Poison pips, antidote brews |
| 2 | Undead that rise again; flyers | Silver (undead bane), sling and bow, roofs |
| 3 | Elemental harm (frost, shock) in its biomes; water foes | Resistance pips, bronze, the electric line's wards |
| 4 | Armour that shrugs blunt or edge (the mace dents, the pick pierces); breachers that dig | Weapon choice by foe, obsidian walls, turrets |
| 5 | Casters that buff and summon; heat zones | Weighted pommel breaks casts, Fire pips, cobalt |
| 6 | Hunters by sound; darkness | Hushed (echo), light, sneaking |
| 7 | Withering and decay; swarms that drain | Decay pips, silver wards, area weapons |
| 8 | Teleporters and displacers; void falls | Displace, anchors, slow fall |
| 9 | Siege: walkers and drills against your base | Siegecraft, turrets, Create defences |
| 10 | The Reaches: each one's own harm, stacked | Full pip sets, Reach foci |

The **limb system** (`PartedMob`, Monster Expansion parts) is the main lever here: a later mob's armoured part, its
weak spot, a limb you can break to stop one attack. It rewards skill over stats, which is the fairness rule the bosses
already follow.

**Apotheosis elites:** keep world tiers on the act, but tune each tier's elite chance and affix list so an elite's
affix is one of that act's verbs (no Act 2 elite that teleports). Since 2026-12-12 (Ian: "make sure mobs can have the
Apotheosis modifiers") every elite and invader takes a verb from the variant table's `apothic` row (climb, frenzy,
shard shot; a second verb in Dissonant and Hollow worlds), shown by the variant spark (Core `variant/ApothicVerbs`), and
every bestiary monster, ours and other mods', may become an elite (Core's `apothic_elites/hardened.json` over
`#exile_core:apothic_elite_hosts`, written by `tools/progression/apothic_hosts.py`). Affixed gear on any monster is
Apotheosis's own augment (12%), dressed as Tinkers builds. #3373 keys the row by act.

## Multiplayer

The pack is mostly played in groups. Bosses already scale health x(1 + 0.75(n-1)). **Ordinary mobs scale both ways
(Ian's card, 2026-12-06): more of them and tougher.** Per extra player within 48 blocks, counted at spawn and capped
at four players, defaults: spawn groups +35%, health +25% (x1.75 for four), elite chance +5 points. Damage is not
scaled: the on-band hit-share caps hold whatever the party size. Counted at spawn, so a solo player meeting a mob after the
party leaves still faces the party's mob; that is the price of the place being shared.

## Death and recovery

Felt difficulty is half the cost of losing. Today: full inventory and half the purse into a GraveStone grave. This plan
doesn't change it, but the budgets assume a death costs a trip back, not the kit. If deaths feel too cheap at high acts,
the lever is the grave's place (harder bands), not harsher penalties.

## Tools and checks

| Tool | What it does | Status |
|---|---|---|
| `/exile balance dump` | Writes every registered living entity's native attributes to `exile-balance/attributes.json`, once per mod change | built, uncompiled (#2250) |
| `tools/progression/yardstick.py` | The on-band player per act, from Tinkers, armour, passives and resistances data | to build |
| `tools/progression/mob_budgets.py` | `--seed-roles` a role per bestiary monster (`balance/mob_roles.json`); `--write`/`--check` the spawn data; `--dump` joins the dump and roles, writes the per-entity multipliers (`balance/mob_multipliers.json`) and fails on any mob outside its window. The hits matrix (player act x mob level) is still owed | built (#2250); `--dump` waits on one dump from a booted server |
| Field telemetry | `/exile trial` extended to ordinary fights: hits taken and dealt per mob, by act, into `exile-trials/fights/` | to build |

## Order of work

Ian's calls (2026-12-06): levels 1 to 999, steep rise, place-first levels, normalise every mob, party scales numbers and toughness.
The verb side (one affix table, later forms add a behaviour, armour bars, provocation) is proposed in
[mobs-for-scaling](../inspiration/2026-12-06-mobs-for-scaling.md) and waits on its calls (#2472); this doc owns the numbers.

| # | Step | Issue |
|---|---|---|
| 1 | The yardstick: the on-band player per act (the riskiest unknown: what the player side really grows by) | [#2255](https://github.com/cybersicilian/exilecraft/issues/2255) |
| 2 | Levels to 999: bands times ten, `LevelBands` to 999, XP gap on level / 10 | [#1835](https://github.com/cybersicilian/exilecraft/issues/1835) |
| 3 | Attribute dump, a role per hostile mob, the budget check, the spawn-time normaliser | [#2250](https://github.com/cybersicilian/exilecraft/issues/2250) |
| 4 | Place bands: dimensions, structures, globe rings | [#2474](https://github.com/cybersicilian/exilecraft/issues/2474) |
| 5 | The level shown on the look-at card and in the bestiary | [#2475](https://github.com/cybersicilian/exilecraft/issues/2475) |
| 6 | Party scaling for ordinary mobs | [#2476](https://github.com/cybersicilian/exilecraft/issues/2476) |
| 7 | Threat verbs per act and Apotheosis elite tuning | [#2472](https://github.com/cybersicilian/exilecraft/issues/2472) |
| 8 | Telemetry for ordinary fights, then a playtest | [#2477](https://github.com/cybersicilian/exilecraft/issues/2477) |
| 9 | The gear ladder up the target road | [#2482](https://github.com/cybersicilian/exilecraft/issues/2482) |
| 10 | Artefacts: the one-per-server system | [#2485](https://github.com/cybersicilian/exilecraft/issues/2485) |
| 11 | The Artefact catalogue, 3+ per archetype an act | [#2486](https://github.com/cybersicilian/exilecraft/issues/2486) |
| 12 | The mob roster to 400+, spans and roles on every page | [#2487](https://github.com/cybersicilian/exilecraft/issues/2487) |
| 13 | Weapon forms filling the gaps | [#2488](https://github.com/cybersicilian/exilecraft/issues/2488) |
| - | Resistances balanced once mobs deal typed harm | [#1800](https://github.com/cybersicilian/exilecraft/issues/1800) |

Nothing here has been booted yet; what is built says so where it stands.
