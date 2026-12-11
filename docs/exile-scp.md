# Exile: SCP

The pack's anomalous specimens: creatures and plants from the echo worlds, the worlds the stars fell from. The old
artificer order caught and numbered them (EX-001, EX-002, ...), and they got loose when its containment cells failed.
Each one is a horror specimen in the spirit of Abiotic Factor's flora and fauna. The carbuncles were Jon's request
(#521, #522). Code: `mods/exile-scp/` (mod id `exile_scp`).

## Specimens

| No. | Name | What it does | Numbers |
|---|---|---|---|
| EX-001 | Carbuncle | A land anemone that grips a ceiling in the dark, below y 40. It drops a sticky tentacle on whatever walks underneath and hauls it up to its mouth. It never moves, and it grabs monsters as readily as people, but it ignores `#exile_scp:carbuncle_ignores` (rats). It can't sense a crouching player, and a crouching player's blow kills it (the stomp). | `CarbuncleRules`: reach 5, grip 1.0, mouth ×2, stun 40, ranged ×2 |
| EX-002 | Composer | A towering thing in a cracked porcelain shell that hums through the holes in its chest. It is deaf and hunts only what it sees. It can't fit through a two-high door, but its arms reach through one. Only a blast hurts it (×3); anything else only staggers it. Close in front of it, it winds up and grabs, and the grab kills. A little further off it smacks, and right behind it, it stomps. If you stay out of its sight long enough, it forgets you. | `ComposerRules`: 40 HP, sight 40, gives up after 100 ticks, grab 2.2 (12-tick wind-up), smack 3.6, stomp 2.0 |
| EX-003 | Pest (*Muristella ruderalis*, #1056) | A rodent that runs in packs of 3 to 5 through the dark below y 50, never in a village (it is not the settlement rat). It swarms: the moment one takes prey (it sees a player, or something hurts it), every pest within 12 blocks with no prey takes the same. The volatile form (*displodens*: dripstone caves and the badlands) bursts when it dies, a blast that breaks no blocks. | `PestRules`: 6 HP, bite 1.5, sight 20, rally 12 |
| EX-004 | Power leech (*Fulgurisuga sitiens*, #1057) | A slug that eats electricity. It smells a block that holds FE (any block offering NeoForge's energy capability: Oritech machines, Voltaic, powered Create belts) within 8 blocks, crawls to it, latches on and draws 40 FE a tick, mending 1 health per 400 FE, so the base goes dim until it is hunted down. It sparks and glows while feeding. A blow knocks it loose, and it lets go of a flat battery. It bites only what hurts it. | `LeechRules`: 8 HP, seek 8, drain 40 FE/t |
| EX-005 | Gem crab (*Gemmicancer insidians*, #1060) | A crab that lies on the floor of a dark, still pool (water the sky can't see, below y 50) with its crust of rough gem showing. Whatever wades within reach in the water is clamped: dragged down and toward it, and pinched every second, until it drowns or something strikes the crab (a blow prises the claw open). Ashore it can only crawl, so the safe way to take one is a fishing rod: reel it out and clean it for its gem, rock crystal (Exile Core's quartz point). The opaline form (*opalescens*, Stonewood Barrens) carries rough opal too. | `GemCrabRules`: 14 HP, reach 2, pinch 2.0 every 20 ticks, slips past 3.5 |
| EX-006 | Stalker (*Umbrasequax liminaris*, #1058) | The thing in the ruins that follows you and is only seen at the edge of the light. It follows its prey through the dark below y 40 at a distance and never stays on lit ground (block light 8 or more): light falling on it, or a second of being looked at squarely, sends it slipping to dark ground nearby, or out of the world when there is none. It strikes only prey standing in the dark with its back turned, one heavy blow, then hangs back five seconds. A torch kept lit around you keeps it off. No footfalls, no ambient sound, no drops. | `StalkerRules`: 26 HP, strike 6.0, keeps off 10, lit at 8, watched after 20 ticks, slips within 16 |

## Glowbulb (#1059)

A plant from the echo worlds, wild in the Quiet's soil: a light grown, not crafted (Abiotic Factor's antelight). The
plant ripens through four ages, glowing more as the bulb swells (light 0, 3, 6, 9), in the dark as in the sun. Its
verb is the harvest: use a ripe plant and one or two bulbs pop out, and it grows again from age 1. Set a bulb on soil
and it is planted; set it anywhere else and it is a light (14) with no fuel that wilts a stage about a day (11, 7, 3)
and is gone on the fourth, so a home lit by glowbulbs keeps a bed of them. Code: `glowbulb/` (`GlowbulbRules`,
`GlowbulbBushBlock`, `GlowbulbBlock`, `GlowbulbItem`); worldgen `glowbulb_patch` in `the_quiet`. Placeholder textures
until #3281.

**Containment by feeding (#823).** Feed a carbuncle raw meat and it settles. It stays put, never grabs a player
again, and takes only monsters. A settled carbuncle keeps that in a Supplementaries cage. Let it go anywhere and it
climbs to the nearest ceiling within `REGRIP`, becoming a living ward over a door.

## Mutations

A specimen carries the mutation of the place where it spawned. The mutation is synced, so the client draws the
mutated texture, and its rules run from the specimen's tick, hurt, hit and death (`specimen/Specimen`,
`mutation/*`). The data lives in `data/<namespace>/exile/mutations/<id>.json`:

- `volatile` (*displodens*, pests only): it bursts when it dies, a small blast that breaks no blocks. Found in
  dripstone caves and the badlands.
- `fungal` (*fungicola*): spores slow whatever comes near, and it burns easily. Found in mushroom country, lush caves
  and the Fogwood.
- `opaline` (*opalescens*, gem crabs only): no rule change; silica in its pool has opalised its crust, so it drops rough
  opal beside its rock crystal. Found in the Stonewood Barrens, opal's home.
- `tainted`: fouled by the order's last works. Its grip poisons, and fire does nothing to it. Found on
  `#exile_scp:tainted_ground` (mine tailings, garbage heaps) and in the Sunken Foundry's cells.

## The Quiet

The Quiet is the Composers' echo world: a fog-bound town at endless dusk, its people gone. The order's first
expedition broke through here, and the Composers came back the other way. You enter and leave it by a breach
(`quiet/BreachBlock`), and you land on the plaza at the town's heart, where a breach leads home. The town is built
in code, one chunk to a lot (`quiet/QuietTownFeature`). Houses have two-high doorways a Composer can't pass, and halls
have four-high ones it can. Every lot is drawn from the chunk's own random, so the town is the same each time.

## Tests

GameTests: `MutationTriggerGameTest`, `CarbuncleGameTest`, `CarbuncleWardGameTest`, `PestGameTest`,
`PowerLeechGameTest`, `GemCrabGameTest`, `StalkerGameTest`, `GlowbulbGameTest`. JUnit: `MutationTest`,
`CarbuncleRulesTest`, `StalkerRulesTest`.
