# Terraria audit: player power: classes, gear, accessories, consumables, movement

**Issues from this slice** (filed 2026-11-30; tracker #1183; summary in [README.md](README.md)): thin spot 1 #1173, 2 #1174, 3 #1175, 4 and 6 #542, 5/7/8 #1176, 11 #542 (9 and 10 left for later).

Audit of Terraria 1.4.4, Calamity, Thorium and the other big tModLoader mods against Exilecraft, 30 Nov 2026.
Read-only pass. Mechanics and shapes only: no Terraria or mod names, art or item designs go into the pack.

**Conventions.**
- *covered*: the pack gives the verb, built or designed with an issue (the Where column says which).
- *partial*: some of the verb is given, or the verb exists but through a narrower door.
- *gap*: nothing gives the verb.
- *skip*: deliberately not wanted, with a one-line reason.
- `Core/` = `mods/exile-core/src/main/java/com/cybersicilian/exile_core/`. `DC` = `docs/progression/DESIGN-CALLS.md`
  (section named). `CC` = `docs/progression/combat-classes.md`. `PT` = `docs/progression/perk-trees-30.md`.
- **Build state matters.** Many class verbs are designed, not built: a grep of `mods/exile-tinkers/src/main` finds no
  sling, quarterstaff, throwing knife, chakram, whip or brass horn yet (all #542). Prefabs exist only as the Divine set
  (`mods/exile-tinkers/src/main/resources/data/exile_tinkers/exile_tinkers/prefab_plans/divine_*.json`).

## 1. Inventory and mapping

### Terraria 1.4.4: classes and weapon forms

| Source | Thing | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Four classes (melee, ranged, magic, summoner), class = gear | Fight the way your held gear fights; mix freely | covered | `CC` § The four archetypes (no class pick; archetype = weapons held), `docs/progression/skills-30.md` (two skills per archetype, Throwing and Siegecraft shared) | none | skills (#547/#548) |
| Terraria | True-melee swords, axes, broadswords | Close swing with a shaped arc | covered | Better Combat swing patterns per Tinkers weapon (`docs/progression/families/gear.md` data pack, `tconstruct/weapon_attributes/`); Warrior moves by weapon (`PT` § Warrior) | none | gear |
| Terraria | Projectile ("beam") swords | Melee weapon that also hits at range | skip | Archetype is range (`CC` § archetypes); ranged melee belongs to Throwing's Rogue | Keeping melee short-ranged keeps the four archetypes distinct | n/a |
| Terraria | Spears | Long thrust, keep foes at bay | covered | Javelin (gear Act 0), Polearm branch Brace, Pin, Charge, Dragoon (`PT` § Warrior) | none | gear, skills |
| Terraria | Boomerangs | Throw out and back, hit twice | covered (designed) | Chakram, Act 2, "cuts on both passes"; Rogue's Throwing Edge returns blades (`CC` ranged table; `PT` § Throwing) | Build in #542 | gear |
| Terraria | Yoyos | A tethered blade you steer, held in the air while you hold the button | gap | Nearest: Javelin branch Tether (`PT` § Throwing, carried, effect not specified) | **Tether extends to the chakram:** hold use and a thrown chakram spins at the end of a cord where you aim, cutting what it touches, until you let go or stamina runs out. No new item. Act 2, lens fight | skills (Throwing), gear |
| Terraria | Flails | Whirl a weight around you (area denial), then hurl it and drag it back | gap | Blunt has a Spin move at 45 (`PT` § Warrior); the mace is a one-handed flanged head (`CC` melee table) | **Flail = mace head on the jewel chain part** (the chain already exists, `docs/gemcutting-and-jewelry.md` jewel parts): hold to whirl (hits all round you, Blunt trains), release to hurl and reel. One new tool definition, no new part. Act 2, lens fight | gear (#542) |
| Terraria | Ammo kinds (arrows, bullets, rockets, darts, special tips) | Change what a weapon does by what you load | covered | Worn ammo slots (`docs/ammo-and-turrets.md`), Tinkers arrows, bullet metals copper, lead, steel core (`docs/guns-and-brewing.md`), Amethyst broadhead, Lure arrow, Displace arrow (`CC`), fletch flask (`Core/alchemy/FlaskVerbs.java`) | none | gear, Core |
| Terraria | Bows and repeaters | Drawn ranged weapon | covered | Sling 0, longbow 1, crossbow 2 (`CC` ladder); bows not slowed by wield gap (`docs/wield.md`) | none | gear |
| Terraria | Guns | Fast ranged, ammo hungry | covered | Iron's Arms and CGS guns from Tinkers parts on the assembly bench; houses, forms, relics (`docs/gun-forms.md`, `docs/guns-and-brewing.md`); Gunnery skill (`PT`) | none | guns |
| Terraria | Launchers, grenades | Blast an area | covered | CGS launcher (5); thirteen thrown charges, Acts 1 to 4, each plain, sticky or bouncy (`docs/explosives.md`); Heavy branch Shell Shock, Backblast (`PT` § Gunnery) | none | guns |
| Terraria | Flamethrowers | Spray fire that burns over time | covered | CGS blazegun, Act 4, on blaze heat (`docs/guns-and-brewing.md`) | none | guns |
| Terraria | Mana bar and regeneration | Casting spends a regenerating pool | covered | Iron's mana read into the HUD plate's mana well (`docs/handoff/hud-and-inventory.md`); one bar for every card (`docs/progression/spellcraft.md` § 4) | none | magic |
| Terraria | Mana stars (pickups) | Refill mana by collecting | covered | Fallen stars: Resonium motes on clear nights refill the bar (`docs/progression/spellcraft.md` § 7); starwatch draught shows them (`Core/alchemy/SenseVerbs.java`) | none | magic, alchemy |
| Terraria | Mana sickness | Quick refills cost spell power for a while | covered | Mana flask brings mana sickness: "spells do less for a short while, so flasks can't be chained" (`docs/progression/spellcraft.md` § 7) | none | magic |
| Terraria | Wands, staves, tomes, spell kinds | Different casting shapes | covered | Wands, staves (Tinkers), tomes, scrolls, sentries, construct cores (`docs/progression/spellcraft.md` § 4); one focus per school per act (`docs/progression/magic-by-act.md`) | none | magic |
| Terraria | Minions and minion slots | Summons fight for you; slots cap them | covered | Constructs (Modular Golems), warband cap 4 + Summoning/10 (`Core/combat/Warband.java`); Goety servants (`pack/ROSTER.md`) | none | Core, automata |
| Terraria | Sentries | Place a stationary summon | covered (designed) | Spark post 3, Frost spire 4, Grave bell 5, Storm coil 7; Keeper branch (Pack Up, Relay, Standing Guard) (`CC`, `PT` § Summoning) | none | magic |
| Terraria | Whips and tag damage | Whip a foe so minions focus and hit it harder | covered (designed) | Rawhide lash, Act 1: "its crack tags a foe for your constructs; later lashes take later materials' traits" (`CC` summoning table) | Build in #542; the tag is the verb, no damage % | gear, Core |

### Terraria: armor, reforging, accessories

| Source | Thing | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Armor set bonuses | Wear the whole set for a gimmick | covered | Prefabs: Tinkers armor born with its set's gimmick as a trait (Divine/Aegis, Heavy/Immovable, Prismarine/Tideborn, Robe/Spellward, Bone/Skeleton guise, Steampunk gadgets) (`DC` § gear, call 10) | Finish the nine sets (#1007) | gear |
| Terraria | Class-swap headgear (one body, per-class helmets) | Pick a set's class by the helmet | skip | Archetype comes from the weapon, not armor (`CC`) | Stat swap with no verb (rule 2) | n/a |
| Terraria | Prefixes (random modifiers) | Gear rolls a quality you chase | covered | Apotheosis affixes on Tinkers gear and accessories (`docs/accessories.md` § Affixes); gun prefixes and rarity colour (`docs/gun-forms.md`); forged part grade | none | gear |
| Terraria | Reforging for coin | Reroll the modifier at a vendor | covered | Simple reforging Act 1, reforging table Act 4 (`docs/progression/families/gear.md` act ladder); costs Resonance (gear hook 8, built #142) | none | gear |
| Terraria | Tinkerer's Workshop combinations | Fuse accessories so one slot does both | covered | `exile_core:accessory_combo` on the crafting stump, chains, keeps host's affixes (`docs/accessories.md` § Combinations); 13 recipes in `datapacks/exile-progression/data/exile_core/recipe/combo/` | Add combos as new accessories land; cost per act already set | Core |
| Terraria | Extra accessory slots (Demon Heart, Master slot) | A boss win buys room | covered (designed) | Pool 3 growing to 6 (`docs/accessories.md`); milestones Keeper's Crucible, Ender Dragon, a CelesTech implant (`docs/progression/families/storage.md` hook 9); Ian's slot list (`DC` § Accessory slots: only the pack's kinds) | Build hook 9 (Exile Frontier) | Frontier |
| Terraria | Running boots and their upgrades | Run fast; build the boot up | covered | Artifacts running shoes (Act 1); combos wayfarers_treads, skyborne_boots (`docs/progression/ledger/accessories.csv`, combo folder) | none | Core |
| Terraria | Double jumps (bottles, balloons) | Jump again in the air | covered | Cloud in a Bottle, Helium Flamingo (Act 2, ledger); skyhopper_boots combo; Steampunk double-jump leggings (`DC` gear 10); Evocation Adept "a second jump" (`docs/progression/spellcraft.md` § 6) | none | Core, gear |
| Terraria | Wings and flight time | Sustained flight, limited by time | covered | Paraglider Act 0 on the stamina wheel (`DC` § Paragliders 1); jetpack hover pack Act 4, 8 blocks (`docs/progression/families/vehicles.md`); Gale Orrery's Gimbal gives the first wings, Act 5 (`CC` Gale limb row); Tinkers wings from the wing membrane, Act 8 (`DC` § Wing membrane); thermals give wings lift (`DC` § Core climate numbers) | none | gear, vehicles |
| Terraria | Dash accessories (shield dash, ninja dodge) | Burst sideways, dodge a hit | covered | the one dodge, Monster Expansion's roll, with Adrenaline's burst on a full meter (#1474; ParCool's dodge off); Vanguard Interpose (`PT`); Dodging niche skill (`docs/progression/skills-niche-3.md`); Ender slime Enderdodging (`docs/progression/material-roles.md`) | none | Core |
| Terraria | Climbing claws, shoe spikes | Cling to and climb walls | covered | ParCool climb, wall run, wall jump by Agility level (`docs/progression/families/gear.md` hook 10) | none | Core |
| Terraria | Grappling hooks | Hook terrain and pull yourself | covered | ParCool grappling hook at Agility 60, reach scales with Agility (`DC` § Core climate numbers; `docs/progression/cuts.md` folds parcool:hook and Create SA's whisk into it) | none | Core |
| Terraria | Flippers, diving gear, water walking | Move and breathe in water | covered | Artifacts flippers, snorkel, aqua-dashers (ledger); diving_kit and wavestrider combos; Prismarine prefab Tideborn (`DC` gear 10); Tinkers respiration (`docs/progression/families/gear.md` requests) | none | Core, gear |
| Terraria | Lava immunity, fire walking | Survive heat and lava contact | covered | Obsidian Skull, Strider Shoes, Fire Gauntlet (Act 4, ledger); molten_skull combo; `nether-heat` problem with alchemy, build, gear, move roads (`docs/progression/problems.json`) | none | Core |
| Terraria | Fall-damage negation | Fall safely | covered | Steampunk steam-jet boots stop fall damage (`DC` gear 10); glider; `aether-fall` roads (`docs/progression/problems.json`) | none | gear |
| Terraria | Info accessories (GPS, compass, depth, watch, weather radio, radar, lifeform analyzer, metal detector, fish finder, tally counter, sextant) and their fused "phone" | Carry a gadget, get a standing readout; fuse them | partial | Survey tools by Exploration: brass compass 1, sextant 3, theodolite 6, star chart 8 (`docs/handoff/design-doc/01-design/02-skeuomorphic-first-surfaces-in-the-world.md`); held Geiger counter (`DC` § The Geiger counter); locators kept (`DC` fauna 2); HUD face chosen by the carried instrument (`docs/handoff/hud-and-inventory.md`); Steampunk radar helmet (`DC` gear 10); sense draughts (`Core/alchemy/SenseVerbs.java`). Readouts need the item in hand or worn | **Carried instruments feed the HUD plate.** Any instrument tagged `#exile_core:instruments` anywhere in your inventory or pack adds its reading as a gauge row (`HudPlate.gauge`, already there for other mods' readings): compass heading, depth, clock, weather, Geiger clicks. An **instrument case** (accessory, Act 3, Tailoring) is an accessory combination host so several ride in one pool slot. Act 1-6, lens knowledge | Core (HUD), Core (accessories) |
| Terraria | DPS meter | Read your damage per second | skip | "No expository on-screen text" (`docs/HANDOFF-REBUILD.md` principle 6) | Numbers on screen break the diegetic rule | n/a |
| Terraria | Builder accessories (reach, placement speed, rulers, block swap) | Build faster and further | skip | Belongs to the Build slice and Construction's perks, not player combat power | Out of this slice | n/a |
| Terraria | Class emblems (+% class damage) | More damage | skip | Skill flat bonuses carry the numbers (`docs/progression/skills-30.md` § Knock-on changes) | Stat-only (rule 2) | n/a |
| Terraria | Immunity accessories and the shield chain (one item, many immunities) | Ignore a set of debuffs | covered | Antidote Vessel, Panic Necklace, Steadfast Spikes (ledger); guardian_locket combo; draughts bats (sight), anchor (no teleport), stormproof (`Core/alchemy/DraughtVerbs.java`) | none | Core, alchemy |
| Terraria | Knockback-immune shields | Stand your ground | covered | Shield slot blocks without the off hand (`DC` § Accessory slots); Heavy prefab Immovable (`DC` gear 10); steadfast flask (`Core/alchemy/FlaskVerbs.java`); Anchor perk (`PT` § Sentinel) | none | Core, gear |
| Terraria | Thorns and retaliation | Hurt what hurts you | covered | Thorn Pendant (ledger), pendant_of_retribution combo, Tinkers thorns (`DC` gear 10) | none | Core |
| Terraria | Life steal | Heal from damage dealt | covered | Vampiric Glove (ledger); Blood school pays and refills in health (`docs/progression/spellcraft.md` § 6) | none | Core, magic |
| Terraria | Summoner accessories (+minion slots) | More minions | skip | Summoning level raises the warband cap (`Core/combat/Warband.java`) | Stat-only (rule 2) | n/a |
| Terraria | Ranged accessories (ammo save quiver, scope) | Waste less, see further | covered | Fletcher's satchel, Knife bandolier (`CC`); thrift flask; Tailoring's Quivers perk (`CC` finding 2); Long gun Rest and Windage (`PT`) | none | Core |
| Terraria | Magic accessories (mana on hit, auto mana potion) | Keep casting without stopping | partial | Siphon locket, Resonance coil, Focus lens, Spellguard charm (`docs/progression/magic-by-act.md`); no auto-drink | **Worn flask:** a life or mana flask worn in the pool drinks one charge by itself at its trigger (bar empty; a limb below a quarter). Same flask, same charges (`mods/exile-core/src/main/resources/data/exile_core/exile/alchemy_effects/roster.json`), so it can't be chained. Fewer clicks. Act 2, lens alchemy | Core (alchemy, accessories) |
| Terraria | Shields of protection with dash (one item, dash + immunity) | Combine a movement verb with a defence | covered | Accessory combinations chain any two (`docs/accessories.md`) | none | Core |

### Terraria: mounts, pets, vanity

| Source | Thing | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Mounts (ground, flying) | Ride something faster or able to fly | covered | Horseman (riding fixes, `pack/ROSTER.md`); Pegasus ridden, Drake and Basilisk tamed (`DC` § Mobs of Mythology 4); Riding niche skill (`docs/progression/skills-niche.md`); Polearm Mounted perk (`PT`) | none | fauna, Core |
| Terraria | Minecarts and rails | Fast travel on laid track | covered | Core carts (hook #30), Steam 'n' Rails (`docs/progression/families/vehicles.md`) | none | vehicles |
| Terraria | Light pets | A companion that lights your way | gap | Fairies kept, jarred and following glow berries (`mods/terramity/FORK.md`); Lantern wisps are a summon (`docs/progression/magic-by-act.md`); Starglass's Bright trait lights blocks briefly (`docs/progression/spellcraft.md` § 4) | **A fed fairy follows its keeper** and the block it hovers over glows for a moment (Bright's momentary light, no dynamic-light mod). Feeding glow berries binds it; it leaves if unfed. Act 1, lens husbandry | Terramity port, Core critters |
| Terraria | Vanity pets | A cosmetic companion | skip | Jar critters, terrariums and Petting cover keeping animals (`docs/progression/skills-niche.md` Petting) | Folds into the light pet above; no second follower | n/a |
| Terraria | Vanity slots | Look like one thing, wear another | covered | Core Vanity: eight places plus a cloak place, drawn over armour, each row hideable (`Core/vanity/Vanity.java`) | none | Core |
| Terraria | Dyes on gear | Recolour what you wear | partial | Cloaks carry banner colour and pattern (`Core/vanity/CloakItem.java`); trims on Tinkers armor (`DC` gear 9); "16 dyes as crafted variants, no painting" (`docs/HANDOFF-REBUILD.md`) | none: trims and cloaks are the recolour roads; free dyeing of gear goes against the crafted-variant rule | n/a |
| Terraria | Hats (functional and vanity) | Wear a look or a small trick | covered | Simple Hats bags, Artifacts hats (`docs/progression/ledger/accessories.csv`) | none | Core |

### Terraria: permanent upgrades, consumables, defence

| Source | Thing | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Life Crystal, Life Fruit | Find something that permanently raises max health | covered | Life Crystals found whole on deep cave floors (the world only), 20 per character, +1 health on every limb each, or set into armour as Lifebound (`DC` § Pools from things, `vitals/PoolCrystal`); Heart Containers from Spirit Orbs at Wayside Statues, cap 10, counted the same (`compat/movement/ParagliderVessels`); the Vital armour affix (`exile_core:limb_health`); Crystal Heart accessory, Act 5 (ledger). Levels raise no stat (2026-12-09) | **Fit:** hearts are a number, not a verb, and don't touch Resonance. Lean fix: the container is fitted **at your cryopod** (the pod rebuilds you from a better pattern; Iteration story), not eaten anywhere. Same item, same cap. Act 0-10, lens knowledge | vehicles (Paragliders), Frontier (Wake Hall) |
| Terraria | Mana Crystal | Permanently raise max mana | covered | Mana Crystals found whole on open ground (the world only); used, +10 mana and 5 Resonance for good, at most 20 (`docs/progression/spellcraft.md` § 7, `DC` § Pools from things); the Attuned armour affix; mana implants Act 9 (`docs/progression/magic-by-act.md` fix 8) | none | magic |
| Terraria | Vital Crystal, Aegis Fruit, Arcane Crystal, Ambrosia, Gummy Worm, Galaxy Pearl | Small permanent stat boosts | skip | Heart Containers, Stamina Vessels, Mana Crystals and the Vital, Enduring, Attuned affixes carry the pool numbers; skill flat bonuses the rest (`docs/HANDOFF-REBUILD.md` principle 2) | Stat-only (rule 2) | n/a |
| Terraria | Artisan Loaf | Craft from further away | covered | Nearby storage reach grows by storage blocks, not the player (`DC` § storage 7) | none | storage |
| Terraria | Torch God's Favor | Torches match the biome | skip | Cosmetic swap | No verb (rule 2) | n/a |
| Terraria | Potions and buffs | Drink for a timed effect | covered | Core alchemy: flask and draught verbs (steadfast, fletch, heft, keen, thrift, fury; draw, second wind, adrenal, bloodrage, focus, ashen...) (`Core/alchemy/FlaskVerbs.java`, `Core/alchemy/DraughtVerbs.java`) | none | alchemy |
| Terraria | Weapon flasks (imbues) | Coat a weapon so hits apply an effect | covered | Weapon oils with verb on-hits: numbing, sapping, hooked (`Core/alchemy/OilVerbs.java`) | none | alchemy |
| Terraria | Healing potions and potion sickness | Burst heal, rationed by a cooldown | covered | Life flasks with 3 charges, Acts 0, 2, 5, 8 (`.../alchemy_effects/roster.json`); First Aid limbs and bandages (`docs/progression/families/gear.md`) | none (charges ration it; the worn flask above reuses them) | alchemy |
| Terraria | Well Fed tiers | Eat better for a better buff | covered | Four food tiers; meals set an XP multiplier (`docs/HANDOFF-REBUILD.md`); table effects are verbs (fury, taut line, keen nose, steady hands) (`DC` § table effects #97); food-sourced mob effects stripped (`docs/progression/families/food.md`) | none | food, Core |
| Terraria | Buff stations (ammo box, crystal ball, sharpening station, bewitching table) | Touch a furniture piece for a buff | partial | Healing Campfire: Regeneration near a lit campfire (`pack/ROSTER.md`); table effects from meals | none: the rest are stat-only (rule 2) | n/a |
| Terraria | Debuffs (burning, poisoned, bleeding, frostburn, confused) | Status effects with counters | covered | Bleed (`PT` Sharp), limb injuries, Resonance and lung sickness, radiation (`Core/alchemy/DraughtVerbs.java`, `DC` § Radiation sickness), Brittle Cast, Smother (`DC` bosses 11) | none | Core |
| Terraria | Defence and damage reduction | Take less damage | covered | Tinkers armor and materials, Sentinel's +30% armour efficiency (`PT`), First Aid limbs | none | gear, skills |
| Terraria | Zenith (capstone made from earlier weapons) | One weapon that remembers your whole journey | partial | Starforge transfer: lift one trophy part's modifier onto a tool of another archetype, once per tool, Act 10 Afterlight (`CC` § Starforge transfer; `docs/bosses/22-archon.md` Starforge Plate) | **Lineage** (second Starforge verb): a tool whose parts include trophy parts from three or more rungs fires a fading echo of each part's verb in turn on successive hits. No new item; Starforge only. Act 10 Afterlight, lens fight | gear, Frontier |
| Terraria | Expert/Master-only items | Harder modes pay unique gear | covered | Dissonant-only modifiers Afterring, Brittle Cast, Smother, Updraft (`DC` § bosses 11); Resonance modes Standard, Dissonant, Hollow (`docs/handoff/feature-state.md`) | Phase two (#183) | Frontier |
| Terraria | Per-player treasure bags | Everyone gets their own loot | covered | Trophy part per player by most-trained archetype; Tinker-Smith swaps (`CC` § Trophy parts, "Who gets which") | none | Frontier |
| Terraria | Magic Mirror, Recall | Go home instantly | covered | Recall to your pod, 10-minute cooldown (`docs/handoff/memory/terraria-track.md`); lodestar draught shows bed and death (`Core/alchemy/DraughtVerbs.java`) | none | Frontier |
| Terraria | Rod of Discord | Teleport where you point | covered | Ender school: Blink and blink-back (`docs/progression/spellcraft.md` § 6); Displace (`docs/progression/material-roles.md`) | none | magic |
| Terraria | Journey mode duplication | Copy any researched item | skip | "item duplicators ... wait for Act 7 or Hardmode, or are cut"; coins can't be made (`docs/progression/README.md` rules 5 and coins) | Breaks finite-early (rule 5) | n/a |
| Terraria | Endless quiver, endless musket pouch | Never run out of ammo | skip | Thrift flask returns one arrow in five; ammo stores refill (`docs/ammo-and-turrets.md`) | Infinite ammo breaks finite early (rule 5) | n/a |

### Calamity

| Source | Thing | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Calamity | Rogue class, stealth meter, stealth strikes | Build stealth by not attacking, cash it as a special throw | covered (designed) | Throwing's Rogue branch: Throwing Edge, Stealth, Stealth Strike, Poisoner, Vanish (`PT` § Throwing); thrown knife, chakram, bandolier, Keeper's mould (`CC`); #185 | Build #185 | skills, gear |
| Calamity | Rage meter | Fill rage by being hurt, cash it for damage | partial | Bloodrage draught: the lower your health, the faster you swing (`Core/alchemy/DraughtVerbs.java`); Warrior prefab "Raging" (`DC` gear 10); manyullyn Insatiable (`docs/progression/material-roles.md`) | none: one combat meter (Adrenaline) is enough; Rage lives in a brew and a set | n/a |
| Calamity | Adrenaline | Fill near bosses, spend on a burst | covered | Built: fills within 40 blocks of a boss, a full meter makes the next roll a burst (#1474), Dissonant and Hollow only (`Core/adrenaline/Adrenaline.java`); adrenal draught doubles fill | none | Core |
| Calamity | True melee bonus | Reward hitting in person | covered | Warrior's flat bonus (+50% melee damage, +20% attack speed) (`PT`); Better Combat | none | skills |
| Calamity | Draedon's arsenal: charged weapons, power cells, schematics from labs | Weapons that run on stored charge you refill from your base's grid; plans found in labs | gap | Powered gear was cut (Oritech chainsaw, electric mace, exo suit, jetpacks: "Gear rule (audit 2026-11-28: powered gear cut)", `docs/progression/cuts.md`); Fulgurium "energy weapons" only at Act 10 (`docs/progression/ladder.md`); the CGS nailgun's air tank filled at a compressor is the one grid-fed gun (`docs/guns-and-brewing.md`); Tyrant's coil charged under lightning (`CC`) | **Cells as a third ammo kind.** `Ammo.Kind.CELLS`: a rechargeable cell rides the bullets slot, a cell-fed weapon spends charge, an FE charger refills it (spent cells are kept, not consumed). Cells follow the power ladder: Act 3 electric cell (Crafts and Additions), Act 7 a beam-charged cell filled in a laser line. First consumers: a cell turret launcher (the turret core already takes a launcher per kind), then Fulgurium's energy weapons pulled forward to use cells. Lens tech | Core (ammo, defense), guns |
| Calamity | Crafting tiers (essences, Cosmilite, Auric, Shadowspec) | A material ladder that gates gear | covered | Acts table materials, Reach exotics and Nullium at Act 10 (`docs/progression/README.md` § Acts); Apotheosis rarity materials (`docs/progression/families/gear.md`) | none | materials |
| Calamity | Rarity colours | Read an item's worth at a glance | covered | Apotheosis rarities; gun grade colours Worn to Masterwork, Relic orange (`docs/gun-forms.md`) | none | gear, guns |
| Calamity | Calamitas enchantments (upgrade an item with a curse) | Take a downside for a strong upside | partial | Cursed niche skill: Tolerance, Hex, Curse Breaker (`docs/progression/skills-niche-3.md`); Unstable trait shuffles a deck for strong stats (`docs/progression/spellcraft.md` § 4) | **Bargain modifier at Goety's dark altar:** one per tool, a strong verb paired with a curse the altar picks; the Cursed skill makes it bearable. Act 5, lens magic | goety, gear |
| Calamity | Quivers and sheaths | Class accessory families | covered | Quivers is Tailoring's; Rogue's family is bandoliers, Healer's censers, Bard's reeds and strings (`CC` finding 2) | none | Core |
| Calamity | Flight time and its upgrades | Fly longer as you progress | covered | Stamina wheel for the glider; wings Act 8; thermals (`DC` § Paragliders, § Core climate numbers) | none | vehicles, gear |
| Calamity | Death-mode hazards needing gear | Survive the world's hazards with gear | covered | Hazards in the register with gear roads: nether-heat, aether-fall, deep-dark, end-void, vacuum, reach-hazards (`docs/progression/problems.json`); lead lining (`DC` § Core numbers); respirator modifier (gear hook 3) | none | all |
| Calamity | Boss rush | Fight them all again | covered | The Recurrence (`docs/handoff/feature-state.md`) | none (bosses slice) | Frontier |

### Thorium

| Source | Thing | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Thorium | Healer: radiant damage, heals, life recovery | Heal allies as your damage | covered (designed) | Warding: Mend a chosen limb; Radiance (bolts that hit a foe mend allies) (`PT` § Warding); Starmoss wand Act 2 (`docs/progression/magic-by-act.md`) | none | skills, magic |
| Thorium | Healer revive | Bring a downed ally back | covered (designed) | Rekindle (`PT` Mender 90); Holy Master: raise a downed ally (`docs/progression/spellcraft.md` § 6) | none | skills |
| Thorium | Bard: inspiration resource, empowerments on allies | Play to buff everyone in earshot | covered (designed) | Performance: notes on the beat fill Inspiration; horn calls, lute songs, Chorus (`PT` § Performance); Brass horn 1, Lute 4, Sculk tine 6 (`CC`); Immersive Melodies plays them | Build #542 instruments | skills, gear |
| Thorium | Thrower class | Thrown weapons as a class | covered | Throwing skill, shared (`docs/progression/skills-30.md`) | none | skills |
| Thorium | Cobbler (upgrades shoes) | Bring boots to someone to add a movement trick | partial | Boot combinations at the crafting stump (`docs/accessories.md`; skyhopper, skyborne, wayfarers, wavestrider) | none: the stump does it with no townsfolk trip (fewer clicks) | n/a |
| Thorium | Cook NPC food buffs | Food made by a specialist for a buff | covered | Cooking, table effects, Feastmaker (`docs/handoff/design-doc/04-skills-and-perks.md`) | none | food |
| Thorium | Nets and critter accessories | Catch critters | covered | Butterflies net; Foraging (`PT` Foraging) | none | nature |
| Thorium | Primordial-tier gear | Post-finale gear tier | covered | Reach exotics Act 10; Starforge (`CC`) | none | gear |

### Other mods

| Source | Thing | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Fargo's Souls | Souls: merge many accessories into one | Fuse a whole build into a slot | covered | Combinations chain: "a part can be a combination's id" (`docs/accessories.md`) | none | Core |
| Fargo's Souls | Masochist mode | The hardest mode | covered | Hollow Resonance mode (`docs/handoff/feature-state.md`) | none | Frontier |
| Exxo Avalon | Stamina for sprinting and climbing | A movement resource | covered | Exile Core stamina: sprint, jump, swing (`docs/handoff/hud-and-inventory.md`); ParCool and glider spend it (`DC` § Paragliders 1) | none | Core |
| Starlight River | Ability shrines (dash and others learned at places) | Earn a movement ability by reaching a place | partial | Movement unlocks come from Agility levels (`docs/progression/families/gear.md` hook 10); master spells learned by a trial at a place (`docs/progression/spellcraft.md` § 6) | none: Agility owns movement; a second unlock road would collide (rule 1) | n/a |
| Starlight River, Redemption | Barriers, guardian points (a regenerating shield over health) | Soak hits with a shield that refills | partial | Ally wards: Aegis Ward, Spell Ward, Sanctuary (`PT` § Warding); Spellguard charm (`docs/progression/magic-by-act.md`); Aegis prefab (`DC` gear 10) | none: wards are the Healer's group role; a personal barrier would undercut it | n/a |
| Redemption | Alignment | Choices shift how the world treats you | skip | People slice (townsfolk relationships, Hollowed who change sides, story doc) | Out of this slice | n/a |
| Redemption | Radiation suits | Gear against a radiation hazard | covered | Lead lining, Geiger counter, iodine draught (`DC` § Core numbers, § Geiger counter, § Radiation sickness) | none | gear, Core |
| Secrets of the Shadows | Void meter | A second resource a class spends | covered | Inspiration (Bard), Stealth (Rogue), Adrenaline, Blood paying in health (`PT`, `Core/adrenaline/Adrenaline.java`, `docs/progression/spellcraft.md`) | none | skills |
| Spirit | Glyphs (socket a glyph for an on-hit trick) | Add a verb to any item | covered | Apotheosis gems set at the vise (`docs/gemcutting-and-jewelry.md`); Tinkers modifiers | none | gear |
| Polarities | Its player kit | n/a | skip | Nothing in it that the rows above lack, to my knowledge | Nothing new | n/a |
| The Stars Above | Origin-based class | Your start shapes your kit | covered | Backgrounds (Hedge mage, Sellsword, Fisher) (`docs/progression/skills-30.md` § Knock-on; `docs/progression/magic-by-act.md` fix 7) | none | skills |
| Wing Slot | A slot just for wings | Wear wings without losing an accessory | covered | The back slot holds one backpack or wings: fly or carry (`docs/accessories.md` § Slots) | none | Core |
| Infernum | Boss AI overhaul | n/a | skip | Bosses slice | Out of this slice | n/a |
| (our own) | Forms: werewolf, vampire, lich | Become a different body with its own tree | covered | `Core/forms/Forms.java` | none (not a Terraria mechanic; noted so it isn't duplicated) | Core |
| (our own) | Implants | Body slots for permanent upgrades | covered | `docs/implants.md`; mana implants Act 9 | none | Core |

**Counts:** 107 rows. covered 79 (8 of them designed, not built), partial 10, gap 4, skip 14.

## 2. Thin spots (ranked)

1. **Grid-charged gear: cells as a third ammo kind.** Act 3 (electric cell) and Act 7 (beam-charged cell); Fulgurium's
   energy weapons pulled forward onto it. Original verb: a weapon that runs on charge you refill from your base's grid
   (Draedon's arsenal). Hook: Act 3's reveal is that "current from a turning shaft is the first power the Star can't
   take" (story doc, Act 3). Weapons fed by current are the first the Hollow Star can't drain, so this is the act
   where you start arming against it, not just working. Plugs into `Ammo`/`AmmoSlots`, the turret core's launcher per
   kind and the power ladder. Size M. Ian kept it (call 1, (b), 2026-11-30). Act 3 built 2026-12-09 (#1173): the
   charge cell (`exile_core:charge_cell`, rides the bullet slots) and the Coil barrel, whose gun loads from it
   (docs/ammo-and-turrets.md § Charge cells). The musket turret fires from cells too (#3237); the Act 7 beam-charged cell is cut (one cell, DESIGN-CALLS 2026-12-11).
2. **Carried instruments feed the HUD; an instrument case fuses them.** Acts 1 to 6, following the survey tools.
   Original verb: carry info gadgets for a standing readout, then combine them into one. Hook: the Starwatch's and the
   order's survey kits, found piecemeal in ruins and put back together. Reuses `HudPlate.gauge` and the combination
   recipe. Size S to M.
3. **Lineage, the capstone.** Act 10 Afterlight, at the Starforge. Original verb: one weapon built from the journey's
   weapons that echoes them all. Hook: the Echoes are "the stars remembering being rung"; a Lineage tool remembers
   every keeper you rang down. No new item, a second Starforge verb. Size M.
4. **Flail on the chain part.** Act 2. Original verb: whirl a weight around you, then hurl it. Hook: a bell's clapper
   swung on its chain, the order's first instrument turned into a weapon after the Tolling Ring. One tool definition,
   existing parts. Size S to M (rides #542).
5. **Worn flask (auto-quaff).** Act 2. Original verb: a mana flower or quick-heal that fires by itself. Hook: the cold
   camps of earlier wakers who "didn't last" (Act 0); the flask is what they lacked. Reuses flask charges, so no
   chaining. Fewer clicks. Size S.
6. **Yoyo through Tether on the chakram.** Act 2. Original verb: a tethered blade you steer and hold in the air.
   Hook: Splinter shards spun on a cord, the Dissonance's chiming spires. No item, one perk widened. Size S.
7. **A light pet: the fed fairy.** Act 1. Original verb: a companion that lights your way. Hook: Act 0's "Who left me
   here?" is a lonely question; the first thing that follows you home is a fairy you fed. Reuses Bright's brief light,
   so no dynamic-light cost. Size S.
8. **Hearts fitted at your pod.** Acts 0 to 10. Original verb: find a crystal that raises max health. Hook: the pod
   "rebuilds a person from a pattern each time they die"; a Heart Container fitted there makes the next pattern
   stronger, and the Iteration panel shows it. Same items and cap; gives the number a place and a story. Size S.
9. **Bargain modifiers.** Act 5, at Goety's dark altar. Original verb: upgrade an item and take a curse with it.
   Hook: the Hollowed made the Wither to unmake a star rather than let the order have it; the dark arts trade power for
   a price. Reuses the Cursed skill. Size M.
10. **Land the accessory-slot milestones.** Acts 4, 8, 9 (Keeper's Crucible, Ender Dragon, CelesTech implant).
    Original verb: a boss heart that opens a slot. Designed (storage hook 9), not built; until it is, the pool stays
    at 3 and the 13 combinations carry the load. Size S.
11. **Build the class tool types.** Acts 0 to 4. Sling, quarterstaff, mace, throwing knife, chakram, lash, brass horn,
    lute (#542) and the Rogue and Bard verbs (#185). Every Terraria class verb above that says "designed" waits on
    these; this is the largest real hole in player power today, though not a design gap. Size L.

## 3. Calls for Ian

1. **Powered gear.** Gear that runs on charge was cut on 28 Nov (Oritech's chainsaw, electric mace, exo suit).
   Options: (a) keep it cut and let Fulgurium's energy weapons stay the only charged gear, at Act 10; (b) bring charge
   back only as **cells**, a third ammo kind for guns and turrets, refilled at FE chargers and later in laser lines,
   with no powered armor or tools; (c) reopen powered tools and armor as prefabs. **Recommended: (b).** It gives the
   electricity and laser rungs a fight verb without reopening powered armor. **Ian: (b)** (2026-11-30, #1183).
2. **The capstone weapon.** Options: (a) keep the Starforge transfer only (one trophy modifier onto another
   archetype's tool); (b) add **Lineage** as the Starforge's second verb (a tool built with trophy parts from three or
   more rungs echoes each part's verb in turn); (c) a dedicated capstone item. **Recommended: (b).** It needs no new
   item, and the "made from everything" feeling comes from parts the player already earned.
3. **Flails and yoyos.** Options: (a) neither (Blunt's Spin and the chakram already cover them); (b) flail as a new
   Tinkers tool on the jewel chain part, and yoyo as Tether widened to the chakram; (c) only the yoyo, as a perk.
   **Recommended: (b).** Each is one definition or one perk, with no new part.
4. **Where Heart Containers are used.** Options: (a) as now, eaten anywhere (Paraglider's statues, cap 10); (b) fitted
   at your cryopod, same items and cap, shown on the Iteration panel; (c) the cap of 5 already listed as the
   alternative in DESIGN-CALLS. **Recommended: (b).** It gives a stat item a place and ties it to the pods' story.
5. **Info gadgets.** Options: (a) as now: instruments work only held or worn; (b) any instrument carried anywhere in
   your inventory or pack adds its HUD gauge row, and an instrument case lets several share one pool slot; (c) (b)
   without the case. **Recommended: (b).** It is Terraria's best quality-of-life verb, and the HUD plate already has
   the gauge rows for it.
