# Mod capabilities: what the pack has and what it could add (2026-12-05)

On 5 Dec Ian asked to "evaluate more mod capabilities". Two read-only audits looked at the current strategy's gaps ([strategy.md](strategy.md)):
- mods already installed, by their ledger rows, ROSTER notes, and the blocks, dimensions and structures in their jars that the ledger never names;
- mods not in the pack, through the Modrinth API, checked against `cuts.md`, ROSTER and the mod-wave design calls.

Nothing was booted. Claims marked *inferred* rest on class names, lang files or listings.

**Headline:** the pack is audited almost to the item, and truly unused capability is rare. The leverage is in three places:
- pointing kept-but-thin capabilities at the open cells, above all Act 6;
- fixing signature collisions, where an earlier act already teaches a later act's kind of problem;
- a few small new jars.

Act 10 and the bespoke bosses are our own code: no mod fits them.

## Installed mods, unused or thin

| Mod | Capability | Gap | Verdict |
|---|---|---|---|
| Deeper and Darker | Sculk Jaw (a trap), Gloomy Geyser, Sculk Tendrils; ledger only by catch-all | Act 6 survive (#1079) | adopt as the Otherside's hazards |
| Deeper and Darker | Sculk Transmitter (links to a block and uses it remotely); cut as "wireless redstone" | Act 6 store (#1589) | revisit the cut, trimmed: link and chime only; remote opening stays the Ender chest's Act 8 verb (*inferred*) |
| Sound Physics Remastered | client occlusion and reverb | Act 6 muffling feel (#1079) | adopt: Core's muffled state drives it through a client hook (*inferred*) |
| Alex's Caves | Beholder (a remote eye), Totem of Possession | Act 6 prospecting theme | adopt as an Act 6 node |
| DnT Ancient City Overhaul | bigger city, houses, rubble (on trial, #870) | Act 6 settle (#1074) | adopt as the Delver's rescue site |
| Enhanced Celestials 2 | lunar-event engine | Act 6; base-defence nights | adopt: a "hush" night on the existing engine (*inferred*) |
| Create Cosmonautics | `rocketnautics:moon` (7 biomes), `deep_space`; stage separators; Hologram Table | Act 9 explore (#943), signature depth | adopt: the shell is ours to fill with ores and sites; separators and the table get how-to nodes |
| Cosmonautics + CelesTech | helmet breathes from a pressurised source; CelesTech air intake, gas centrifuge | #942, #1075 | adopt, trimmed: the centrifuge's air feeds the sealed room; the seal check reuses WorkshopScanner's flood fill (*inferred*) |
| Superb Warfare | `cemented_carbide_ingot`, already Act 9 | #1080 | adopt: replace "blasted" with sintering |
| Weather2 | storms in any dimension its config lists (`Misc.toml:56-62`, overworld only) | Act 10 redraft input | input to #2286 |
| MineTorio | biter dimension with the Queen and Overmind | base defence; how a Reach paces | keep; it is the model for a dense, hostile, gated world |
| Create Big Cannons | casting, boring and built-up cannons | the Stellar Cannon's bore | adopt, trimmed (*inferred*) |
| Neo Vitae | Demon Realm, a dungeon dimension with procedural rooms | emergent dungeons | adopt as a delve target |
| Trek, MVS, Additional Structures, DnT | about 590 structures, mostly at Acts 0-3 | Acts 6-7 explore | ask Ian: re-ringing a share would move content, and he said add, not move |
| Ribbits, Fish of Thieves, AstikorCarts Redux | swamp village trades; rare fish variants; carts | food by travel, shops by place (#2281), road peddlers | adopt, trimmed, with the towns and food sessions |
| Satiscraftory | resource scanner at Act 1 | collides with Act 6 prospecting | presence at Act 1, richness at Act 6 (#2370) |
| Create 6 | Factory Gauge and Redstone Requester at Act 4 | collides with Act 8 recursion | Act 8, second road (Ian, #2368) |
| Mystical Agriculture | 338 rows at Acts 7-9 | pacing honesty | count as one family (#2371) |
| Cyberspace, Iron's Spells | two pocket worlds | rule 1 | Ian: keep Cyberspace as an extension of AE2, cut Iron's (#2375) |
| Wither: Reincarnated, YUNG's Better End Island | on trial beside our own reworks | Act 7-8 bosses | Ian: keep both as the bases of our reworks (#2293, #2295) |
| IE | Skyhook (cut as gear); sawmill (cut by rule 1) | move; processing | skyhook only if the move ladder needs a cell; sawmill stays cut, the form step owns it |
| Spawn | hamster pouches and wheel | none | skip |

## Mods not in the pack

| Mod | 1.21.1 NeoForge | Adds | Gap | Verdict |
|---|---|---|---|---|
| [Create: Deep Seas](https://modrinth.com/mod/create-deep-seas) | 3.4.8 beta | sealed, breathable submarines on Aeronautics/Sable | #1075, #868 | **trial** (Ian, #2367); its air rules unverified |
| [Cosmonautics: Deep Air](https://modrinth.com/mod/cosmonautics-deep-air) | 1.0.2 | Deep Seas air inside Cosmonautics ships | Act 9 | only with Deep Seas |
| [Sculk Muffler](https://modrinth.com/mod/sculk-muffler) | 1.2.0, 0.2 MB, MIT | a block that muffles an area | #1079 base-scale answer | strong |
| [Corrosive Sculk](https://modrinth.com/mod/corrosive-sculk) | 2.0.1 | sculk drains health; skylight heals | Act 6 survive | borrow the idea at most; pick one Act 6 hazard |
| [Sculk Transporting](https://modrinth.com/mod/sculk-transporting) | 2024 build | items sent as sculk signals | #1589 | consider, short range only; weaker than reviving the Transmitter |
| [Create: Deep Dark](https://modrinth.com/mod/create-deep-dark) | 3.0.2 | molten echo, echo ingots | Act 6 make rows | consider; gear cut by rule |
| [Attract to Sound](https://modrinth.com/mod/attract-to-sound) | 7.1.2 | mobs investigate sounds | listening | only as the hearing half of our Stealth; profile first |
| [Sculk Horde](https://modrinth.com/mod/sculk-horde) | Forge 1.20.x | an adaptive sculk invasion | Act 6-7 threat, the Hush | port candidate, or borrow into the Hush faction |
| [Bosses of Mass Destruction](https://modrinth.com/mod/bosses-of-mass-destruction-forge) | 1.3.3 | four telegraphed GeckoLib bosses | side bosses by ring | consider; check XP drops (*unverified*) |
| [Veil](https://modrinth.com/mod/veil) | 4.5.2 | dynamic lights, post-processing | Act 10 look | when a Reach about light starts |
| [Vintage Improvements port](https://modrinth.com/mod/create-vintage-unofficial-port) | 1.6.5 | kinetic helve hammer, lathe and more | factory rungs | consider the helve hammer and lathe only; port list unverified |
| [Doomlike Dungeons](https://modrinth.com/mod/doomlike-dungeons) | Forge 1.20.1, MIT | whole dungeons built at run time | building delves (#1677) | port candidate; default stays our template sites (#2262) |
| [Youkai's Feasts](https://modrinth.com/mod/gensokyo-delight-youkais-feasts) | 1.1.3 | a step-by-step cuisine board, 143 dishes | a far culture's kitchen (#2281) | consider, with its Touhou flavour stripped |
| Northstar Redux, Advanced Rocketry 3, Multiblocked2, Custom Machinery, Modular Machinery Reborn, PneumaticCraft, DimDoors, MCA Reborn, Photon | yes | second space spines, multiblock frameworks, pocket worlds, villager families | | skip: each would do a job we already own a second time (rule 1) |

## Gaps no mod fills (our own code)

- **The Act 10 Reaches:** every Reach dimension, its mobs, exotics, residents and bosses, after the redraft (#2286).
- **Bespoke bosses per age:** the existing pipeline (GeckoLib, PartedBoss, our particles).
- **Towns, caravans, dynasties and command:** Commons, Via Romana, Exile AI on SpacetimeDB, Exile Command.
- **Forming, hand → crank → factory tiers, and the parts bin:** the form step and station ladders. Mekanism and Industrial Foregoing are design references only (Ian).
- **Act 6's muffling, the ear-cups and the listening shelf:** small Core features, with the parts listed above.
- **Act 7's ruby laser rod (#1516) and the starsteel mana trait (#934):** nothing installed supplies a gain medium.
