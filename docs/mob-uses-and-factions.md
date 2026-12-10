# Mob uses and factions

Ian, 2026-11-30, on the purpose audit's mob list (#1192): "Mobs need drops or serve some functional purpose in the
world", then "give uses to all of those; even if it is just decorative pelts or something … doesn't have to be every
one of the 130 mobs, but I'd like a lot of them! Also, consider how we can have some of them be factions that tie into
base defense and the empire building side."

The list is the mob section of [purpose-audit.md](progression/purpose-audit.md): 130 live mobs with no drop the pack
uses and no job in the world (a bestiary page alone is not one). This doc gives most of them one, under the content
rules ([README.md](progression/README.md) § "Rules every family follows"): lean per piece, plugged into systems we
already have. Four new things in all: the **pelt** (one item and a rug block for every furred or scaled species),
**faction standing** on the invasion forces, one invasion (the Drowned Muster), and the drops in the table under § 2.
Everything else is tags, roster lines and `verb:` rows.

Status: Ian's calls taken (30 Nov, question cards; recorded in [DESIGN-CALLS.md](progression/DESIGN-CALLS.md) §
"Mob uses and factions"): standing by trade and gifts, not a truce step; all four friendly sides; the Drowned Muster
added; the big five get their own rug art. Next is building it (issues in the build plan).

## 1. Pelts: one mechanism for the big animals

The hunt already has hides: a mob whose table dropped leather drops `exile_core:raw_hide` (Exile Tinkers' loot
modifier), barked with two bark strips and dried on the rack into leather ([act0-first-hour.md](act0-first-hour.md)).
And it has trophies: every 50th kill of a species gives its head or a hunt banner drawn from its spawn egg
(`hunt/HuntTrophies`, `HuntBanners`, #299).

The **pelt** sits between the two:

- **What drops it.** Every mob in a new entity tag, `#exile_core:pelted`, drops one `exile_core:pelt` (a loot
  modifier on the tag, as the raw hide's is on leather). The pelt carries its species in a component, the way a trophy
  does, and its name says it ("Tiger pelt").
- **Two uses.** It is a raw hide (`#exile_core:raw_hides`), so it tans into leather like any other. Or, dried whole
  on the rack with salt, it becomes a **pelt rug**: one placeable block whose texture is drawn from the species'
  spawn-egg colours by the hunt banner's method, so one block covers every species. **Ian's call:** the big five
  (tiger, snow leopard, gorilla, elephant, rhinoceros) get rugs of their own, drawn by vanilla's rules (the block-art
  rule); the rest use the tinted rug. A rug scores on the furniture table's hunt row (`exile/furniture/hunt.json`) and
  is a museum donation like a trophy.
- **The Hunting perk** that gives "a trophy-grade hide" at 99 now means a pelt from every kill of a pelted species.

Pelted from this list (21): Alex's Mobs' anaconda, anteater, caiman, elephant, gelada, gorilla, komodo dragon, maned
wolf, rhinoceros, sea bear, seal, skunk, snow leopard, Tasmanian devil, tiger; Ender Zoology's dire wolf; Friends and
Foes' mauler; Meadow's wooly cow; Wildernature's lioness; Species' mammutilation; Mobs of Mythology's drake. Kin
already dropping a hide (Naturalist's, the kangaroo's) can join the tag later; the tag is the one list.

## 2. A drop into a system we have

Each is one drop, an existing item where the mod has one (checked against the jar before its loot table is written), feeding the alchemy roster (as group 1 of the
[purpose map](progression/purpose-map.md) does), Tinkers or the kitchen. Built in #1237: every drop is an item the pack already uses, so none of the four planned new items
was made; where the mod's code already drops it or the mob is a mount, the row says so (`verb:`) instead.

| Mob | Drop | Feeds |
| --- | --- | --- |
| `alexsmobs:hammerhead_shark` | `alexsmobs:shark_tooth`, shed in code as it bites | Tinkers Serrated (bleed) |
| `alexsmobs:cachalot_whale` | ambergris and its tooth (Alex's Mobs' code) | the echolocator |
| `alexsmobs:alligator_snapping_turtle` | `alexsmobs:spiked_scute`, sheared (Alex's Mobs' code) | Tinkers armour: Thorns |
| `alexsmobs:dropbear` | `alexsmobs:dropbear_claw` (already, flagged) | ambush reagent (group 1) |
| `alexsmobs:spectre` | phantom membrane | alchemy: slow fall, levity |
| `alexsmobs:endergrade` | none: a mount (saddle, chorus on a stick) | riding in the End |
| `friendsandfoes:crab`, `friendsandfoes:barnacle`, `friendsandfoes:penguin` | their claw, tooth and feather (already) | crab claw: reach reagent; barnacle tooth: Tinkers Barbed; feather: fletching |
| `mobs_of_mythology:basilisk` | none: a mount (a chested horse in its code) | riding and carrying |
| `deeperdarker:sludge`, `deeperdarker:stalker` | resonarium, soul crystal (already) | Tinkers' sonic ward and Soulbound (#347) |
| `eternalnether:warped_enderman` | ender pearl (its warped pearl merged into it) | the Gleaning's drop with ender kin (below) |
| `mowziesmobs:naga` | naga fang (already) | venom (#1133) |
| `species:cliff_hanger`, `species:leaf_hanger` | `species:coil` (Species' code) | Tinkers Grapple |
| `species:droul` | mosquito blood (`alexsmobs:blood_sac`) | alchemy: the leech flask (lifesteal) |
| `irons_spellbooks:catacombs_zombie` | `goety:grave_dust` | Goety's foci |
| `irons_spellbooks:dead_king_soul` | none: not a living mob (the Dead King's death effect) | the Dead King's tables pay |
| `twilightforest:rising_zombie`, `twilightforest:adherent` | rotten flesh (the zombie's table), ink sacs | the kitchen; alchemy's ink |
| `aquamirae:tortured_soul` | a soul bead (Aquamirae has no soul fragment) | alchemy: Soulsight |
| `goety:haunted_armor`, `legendary_monsters:fractured`, `aether:aerwhale` | Goety's ectoplasm; ambergris for the aerwhale | Goety's apparatus; the echolocator |

## 3. A job only code shows: mark its row

These have a job in their mod's code; each gets a `verb:` note on its `mob:` row (`tools/progression/mark_verb.py`),
checked against the mod first.

| Mobs | Verb |
| --- | --- |
| Goety's 24 summons and constructs (wargs, cubes, ministrosities, haunts, vines, the inferno, the sprite…; the tormentor, irk and inferno are its hostile casters' minions) | a necromancer's servant; may join the town's squads like a tamed mob (§ 4) |
| Ars Nouveau's amethyst golem, drygmy and four weald walkers | workers: the golem tends amethyst, the drygmy farms mob drops, weald walkers guard |
| Exile Legends' peddler, wayfarer | the road roles: trade and carry news ([townsfolk-and-merchants.md](townsfolk-and-merchants.md)) |
| Exile Legends' wanderer | a hunt: one named monster of the deep per lair, slain once and written in the Chronicle |
| Exile Legends' rat and shade | vermin (`#exile_core:vermin`) and the night's haunt |
| `alexscaves:vallumraptor`, `alexsmobs:capuchin_monkey`, `alexsmobs:mantis_shrimp`, `alexsmobs:sugar_glider`, `alexsmobs:elephant` | tamed: a raptor pack, a dart-throwing monkey, a shrimp that breaks blocks, a pet, a pack animal that carries a chest |
| `alexsmobs:orca`, `alexsmobs:sunbird`, `alexsmobs:hummingbird`, `crittersandcompanions:ladybug` | a buff to swimmers, a blessing of slow fall, a pollinator, a tamed companion with a healing aura |
| `alexsmobs:mungus`, `alexsmobs:underminer`, `alexsmobs:leafcutter_ant` | spreads mycelium, mines an ore it is shown, farms leaves into fungus |
| `mobs_of_mythology:pegasus` | a mount (a flying horse) |
| `friendsandfoes:rascal` | hide and seek: found three times, it gives a reward |
| Integrated Aether's four keepers, `legendary_monsters:ambusher` | the keepers are no entity type of their own but named vanilla and Aether mobs from the Meridian Observatory's trial spawners, which pay victory medals; the ambusher drops lead (a tag drop). Neither is a miniboss, so no `#c:bosses` |

Critters (`species:birt`, `flaminco`, `limpet`, `alexsmobs:jerboa`, `crittersandcompanions:stick_bug`, `species:fracture`)
go into `#exile_core:gildable` (Terraria's gold critters, #457): caught in a jar or cage, a collecting job. The
fracture stays out: it never spawns naturally (it appears where blocks break or things die), so gilding can't reach it;
its job is turning a music disc handed to it into the Fractured disc.

## 4. Factions: who fights the town, and who can join it

A faction is an invasion's **force** (the Legends roster and its nightly bands,
[invasions-and-defense.md](invasions-and-defense.md)) with a **standing** toward each town. Nothing else is new: war
banners, residents and squads stay as built.

**Standing (Ian's call: reputation by trade, no banner step).** Each town holds a standing with each faction, from
−100 to +100, starting at the faction file's `start` (most begin wary, at 0; the Hush, the Gleaning and the Cinder
Host are locked hostile). It rises when townsfolk or players trade with the faction (a barter, the resident's shop)
and when a player gives one of its members a gift from the faction's `wants` list; it falls when a member is killed
on or near the town's land, and further for a killed resident or recruit. The town's Chronicle notes each step.

| Standing | At this town |
| --- | --- |
| Hostile (below −25) | Its bands come as now, and its muster when unlocked |
| Wary (−25 to 25) | Its members ignore the town unless struck; bands still come, but a war banner stops them as built |
| Friendly (25 and up) | No bands and no muster at this town. **One member moves in** as a resident with a shop of the faction's goods |
| Allied (60 and up) | Its **fighters can be enlisted** into squads (Command Post, #1049), paid in the faction's wants from the squad's supply crate instead of the daily wage |

A town that has fallen to hostile keeps its resident only if one is already housed; its shop closes until the
standing climbs back. The co-op server shares towns, so one player's kill costs the whole town: the herald says so
when it happens ("The Deep Ones will remember this").

| Faction | Members (from the list, with kin) | Against the town (defence) | With the town (empire) |
| --- | --- | --- | --- |
| **The Deep Ones** (Alex's Caves) | deep one, knight, mage | **The Drowned Muster** (new, Act 4, a new-moon night at a town by the sea): they come up out of the water where the town has no sea wall. Verb: hold the water side. Answer: a sea wall and a harbour chain (Macaw's; built, #1240: the pack has no harbour chain, so Macaw's iron portcullis on the water gate, and the invaders leave abyssmarine for the wall) | Wants: pearls and fish. Their own barter (Alex's Caves) counts as trade. Resident: a Deep One envoy with abyssal goods. Recruits (allied): knights, who fight in water |
| **The Umvuthana** (Mowzie's Mobs) | umvuthana, crane, raptor; their chief Umvuthi | Their grove's guards, as the mod has them; no invasion | Start hostile; Umvuthi's fall lifts them to wary. Wants: gold and feathers. Resident: a crane, a healer who works as the town's second medic. Recruits (allied): raptors |
| **The Kobold warrens** (Mobs of Mythology) | kobold | A nightly band force in swamps and caves: kobold bands set snares around the town (the Trapper's snare, turned against it) | Wants: raw ore and shiny things. Resident: a kobold delver who works a Resource Node for the town. Recruits: none (they dig, not fight) |
| **The Hunters' Lodge** (Vampirism) | hunter, advanced hunter, hunter trainer, hunter representative | Their camps and outposts, as the mod has them; no invasion. Players can't join (config) | Start wary. Wants: a vampire's fang or soul, a werewolf's tooth. Resident: the Hunter Trainer, the Lodge's quartermaster and a guard (#3058) |
| **The Blood Courts** (Vampirism) | vampire, advanced vampire, baron, vampire representative | Their forests and castles, as the mod has them | Start hostile. Wants: blood and hearts. Kin: vampire characters. Resident: the Representative, the Courts' quartermaster (#3058) |
| **The Moon Packs** (Werewolves) | werewolf beast, survivalist, lycanthrope, alpha, werewolf representative | Their forests, as the mod has them | Start hostile. Wants: livers and raw meat. Kin: werewolf characters. Resident: the Representative, the Packs' quartermaster (#3058) |
| **The Cinder Host** (planned, Act 5) | adds Eternal Nether's wex and piglin prisoner | The wex joins the arsonists | Locked hostile. The **piglin prisoner** is the resident the Cinder Host leaves after its first win (a freed captive, as the Wallwright is), selling Nether goods (written, not compiled: `exile/townsfolk/piglin_prisoner.json`, on `invasion/cinder_host`: quartz, soul sand, magma cream, nether wart, crying obsidian; #2996) |
| **The Gleaning** (planned, Act 4) | adds Enderman Overhaul's scarab and spirit, Eternal Nether's warped enderman | Scarabs and spirits among the thieves | Locked hostile |
| **The Hush** (planned, Act 6) | Deeper Darker's stalker, shriek worm and sludge: its "blind listeners from the Otherside" | They are the force: the stalker hunts the loudest block, the shriek worm calls more | Locked hostile: not every force can be reasoned with |
| **The Hollowed** (built) | adds Iron's magehunter vindicator | A Muster fighter that shrugs off spells, so a mage-held wall needs steel too | The defector (already planned, Act 7) |
| **A necromancer's dead** (Goety) | the 25 summons | — | Not a faction: the player's own servants. They may join squads like tamed mobs (no upkeep), so a necromancer's town has an undead garrison |

## 5. Left as they are

Kept with no new job, as the audit's leads to decide later: Aether's whirlwind (a hazard), Botania's pink wither (an
event), CelesTech's stellar alien (spawns in code), Neo Vitae's slime, the Twilight Forest's two cubes, Mowzie's
elokosa howler and Integrated Aether's keepers if they turn out to be in their bosses' code, Artifacts' mimic (its
loot is the chest it sits in), and the non-mobs the audit should skip (`create_addon:potato_entity`,
`superbwarfare:dps_generator`, `enhancedcelestials:space_moss_bug`): their rows get a `verb:` or the audit's NOT_MOB.

## Build plan

| Piece | Where | Issue |
| --- | --- | --- |
| Pelt: item, component, loot modifier, rug block from egg colours, tag, furniture row | Exile Core `hunt/` | [#1236](https://github.com/cybersicilian/exilecraft/issues/1236) |
| Drops in § 2: loot tables and `verb:` rows, existing items only | data | [#1237](https://github.com/cybersicilian/exilecraft/issues/1237) |
| `verb:` rows and tags in § 3 | ledger, Core tags | [#1238](https://github.com/cybersicilian/exilecraft/issues/1238) |
| Faction standing per town (start, wants, thresholds), the resident at friendly, enlisting at allied with wants as upkeep; the factions in § 4 as data | Exile Legends, Commons, Exile Command | [#1239](https://github.com/cybersicilian/exilecraft/issues/1239): standing, data, gifts, kills, wary members, spared bands and Umvuthi's fall built; envoys built [#1281](https://github.com/cybersicilian/exilecraft/issues/1281), recruits built [#1282](https://github.com/cybersicilian/exilecraft/issues/1282) (as Command units fed from their squad's crate, else the stores; squads #1049), kobold delver built [#1283](https://github.com/cybersicilian/exilecraft/issues/1283) (the envoy digs the town's nearest Resource Node into its storage, 4 harvests a day), kobold bands [#1284](https://github.com/cybersicilian/exilecraft/issues/1284), Deep One barter as trade built [#1285](https://github.com/cybersicilian/exilecraft/issues/1285) (mixin on the altar payout, a trade step for the nearest town) |
| The Drowned Muster | Legends roster | [#1240](https://github.com/cybersicilian/exilecraft/issues/1240) |
