# Inspiration wave, 2026-11-29: hostile mobs

Ian asked for more hostile mobs that feel like Minecraft and like this pack.

**Verdict (Ian, 2026-11-29):** all five proposed mods are in, plus Alex's Mobs (through its 1.21.1 continuation) and Naturalist.
Every mob in the pack also gets a scientific name for the bestiary (the Systema, `docs/bestiary.md`). A mod with no
NeoForge 1.21.1 build is not ruled out; it can be ported. The six mods are pinned and in `pack/ROSTER.md` under
"Hostile and wild". The rules are the same as the [games and mods wave](2026-11-29-games-and-mods.md): one system per job,
verbs not numbers, a place on the map, and every mod renamed and retextured to the style guide.

Every mod below was checked on Modrinth on 2026-11-29 for a NeoForge 1.21.1 build. Downloads are Modrinth totals.

## What a mob needs to join

- **Vanilla's silhouette.** The mob reads as a cousin of something Minecraft already has: a zombie from the cold, a
  creeper from the jungle, a lone illager in a cabin. This is the style guide's test, and it is why Born in Chaos
  stays out.
- **A reason to live where it lives.** Biome or structure spawns, so Exploration and the map have something to find,
  and the climate layer (cold, heat, wet) shows up in its weaknesses and resistances.
- **It plugs in, nothing new is built.** Each mob gets a bestiary page (`docs/bestiary.md`), an Exile level from its
  act, a hunt banner or head for the settlement ward, and drops that feed something that exists (brewing, Alchemy,
  Tinkers modifiers, Ars or Botania inputs).
- **The gear rule holds.** Weapons, armor and tools a mod drops or hands its mobs are cut or become Tinkers parts.
- **Bosses stay on the ladder.** A mod's big encounter becomes a mid-boss or is left out; only Frontier and the
  ladder add rungs.

## Proposed

| Mod | Version, date | License | Proposal | What it brings here | Act | Overlap and cuts |
| --- | --- | --- | --- | --- | --- | --- |
| [Variants&Ventures](https://modrinth.com/mod/variants-and-ventures) | neoforge-1.0.30, 2026-11-16 (1.9M) | CC-BY-NC-ND-4.0 | In | Four biome cousins of zombies and skeletons: Gelid (cold, freezes), Thicket (jungle, poisons), Verdant (jungle skeleton, poison arrows), Murk (sunken skeleton, warm oceans, sheared for coral). Also gives strays, husks and bogged proper spawns, and puts its mobs in dungeon and trial spawners. Every feature can be switched off | 0+ | None. Needs Resourceful Lib, already pinned. Licence forbids redistributing the jar, which packwiz doesn't do |
| [Creeper Overhaul](https://modrinth.com/mod/creeper-overhaul) | 4.0.6, 2025-01-04 (11M) | ARR | In | Replaces the creeper with biome creepers (desert, jungle, snowy, cave, mushroom and more), some of them passive. The most-loved vanilla-plus mob mod | 0+ | Its last release is old but stable. Needs Resourceful Config (new), Resourceful Lib and Geckolib (pinned) |
| [Enderman Overhaul](https://modrinth.com/mod/enderman-overhaul) | 2.0.3, 2026-02-22 (8.3M) | ARR | In | Over 20 biome endermen across all three dimensions, and 8 pearl variants that each do one thing (soul pearl binds a mob, bubble pearl floats, icy pearl freezes on landing). That fits the one-verb-per-material rule | 0, 4, 8 | Same artist and libraries as Creeper Overhaul, so the two look like one set. Check each pearl against the Descent gate and travel rules before keeping it |
| [Friends&Foes](https://modrinth.com/mod/friends-and-foes-forge) | neoforge-5.0.5, 2026-11-16 (5.3M) | CC-BY-NC-ND-4.0 | In | Mob-vote mobs. Hostile ones: the Iceologer in a spruce cabin in the snow, the Illusioner in a taiga shack, and the Wildfire (master of blazes, four shields) in its own Nether citadel. Also brings critters for the collecting rows: crab, glare, moobloom, rascal, mauler, tuff golem and a copper golem that presses copper buttons | 1 to 5 | Lone illagers in their own huts aren't raiders, so Frontier still owns raids. The Wildfire becomes an Act 5 mid-boss with no core, or is switched off. Needs Resourceful Lib, already pinned |
| [Ender Zoology](https://modrinth.com/mod/ender-zoology) | v21.1.4, 2025-09-22 (330k) | CC0-1.0 | In | Ender Zoo's remake (EnderIO's old companion, and EnderIO is in the pack): Concussion Creeper (teleports you, no block damage), Enderminy, Fallen Knight on a Fallen Mount, Wither Witch with Wither Cats, Infested Zombie, Dire Wolf, Owl. CC0, so it can be forked like Oritech | 1 to 4 | Cut its Hunting Bow and its Soulbound and Repellent enchantments. Needs Puzzles Lib, already pinned |

| [Alex's Mobs Continued](https://modrinth.com/mod/alexs-mobs-continued) | 2.3.0, 2026-11-07 (390k) | GPL-3.0 | In | The unofficial 1.21.1 continuation of Alex's Mobs, with the same 89 mobs: wild animals for husbandry and the critter rows, and hostiles (Bone Serpent, Crimson Mosquito, Soul Vulture, Skelewag, Guster, Farseer, Underminer, Murmur, Mimicube). Source is public (Codx-org/AlexsMobsContinued), so it can be forked | 0 to 8 | The Void Worm boss becomes a mid-boss or is switched off. Naturalist overlaps it on ten animals: Ian took both (2026-11-29) and one spawn of each pair is removed. Needs CodxLib (new) |

## Maybe

| Mod | Version, date | License | Why it waits |
| --- | --- | --- | --- |
| [LUMINOUS: Monsters](https://modrinth.com/mod/luminous-monsters) | 1.3.1, 2026-10-31 | Apache-2.0 | 16 zombie and skeleton variants (miner, icy, swamp, dark oak, cherry, savanna, crimson walker, revenant), and the author allows any pack. It overlaps Variants&Ventures, so take one. More biomes covered, rougher art. Its miners spawn holding vanilla pickaxes, which the gear rule cuts |
| [Eternal Nether](https://modrinth.com/mod/eternal-nether) | v21.1.3, 2025-07-10 | MIT | Bygone Nether's continuation: Piglin Hunters, Warped Endermen, Corpors, Wither Skeleton Knights, Wraithers, Wex, with three structures. Its structures crowd Incendium, Amplified Nether and YUNG's fortresses, and its cutlass and netherite shield are cut |
| [Enhanced AI](https://modrinth.com/mod/enhanced-ai) | 4.3.4.0, 2026-11-27 | ARR | Doesn't add new mobs: vanilla ones get smarter (zombies dig, creepers breach walls, skeletons snipe). It makes homes and walls matter, but it is a big jump in difficulty for a friends' pack. Try it on one server night before deciding |
| [Spooki's Unique Mobs](https://modrinth.com/mod/unique-mobs) | 0.9.1.1, 2026-08-14 | GPL-3.0 | 46 variants with their own AI, including spiders (spitting, magma, ice), which nothing else here covers. It only has 17k downloads, which is a risk |

Already in the queue from the games and mods wave: Mutant Monsters (Dissonance elites), Aquamirae (oceans, Acts 3 to 5),
Deeper and Darker (Frontier, Act 6), The Undergarden (the deep layer) and Spawn Animations.

## Checked and left out

- **Rotten Creatures:** zombie variants that overlap Variants&Ventures. It needs Platform API and hasn't been updated since 2025-06.
- **Undead Unleashed, Hominid, Zoniex, Grimoire of Gaia, Mobs of Mythology:** fantasy or horror looks, not vanilla's.
- **Legendary Monsters:** bosses, and the ladder owns bosses.
- **Born in Chaos, Illager Invasion, L_Ender's Cataclysm:** left out earlier (look, Frontier owns raiders, never re-add).
- **No NeoForge 1.21.1 build, so a port:** Alex's Caves, Ice and Fire, Whisperwoods, Sully's Mod. Ian is open to
  porting (2026-11-29); none is planned yet.

## Follow-ups

1. Done: pinned with `packwiz modrinth add` (with Resourceful Config and CodxLib), rows in `pack/ROSTER.md`, and a
   name for every mob in the Systema.
2. Boot test: see `pack/BOOT-TEST.md`.
3. Done: the fauna family (`docs/progression/families/fauna.md`) wires all seven mods into the pack's systems: a
   bestiary page per mob with weaknesses from its scientific name, ledger rows, gear cuts, Tinkers modifiers from the
   drops, foods, hides, Alchemy reagents, jars and cages, and one spawn per duplicate animal.
4. Still open (#426): lore lines for the pages, the Void Worm and Wildfire boss calls, hunt banners, a client check.
5. Retexture the outliers to the style guide through Entity Texture Features where needed.
