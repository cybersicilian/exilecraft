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

**Containment by feeding (#823).** Feed a carbuncle raw meat and it settles. It stays put, never grabs a player
again, and takes only monsters. A settled carbuncle keeps that in a Supplementaries cage. Let it go anywhere and it
climbs to the nearest ceiling within `REGRIP`, becoming a living ward over a door.

## Mutations

A specimen carries the mutation of the place where it spawned. The mutation is synced, so the client draws the
mutated texture, and its rules run from the specimen's tick, hurt, hit and death (`specimen/Specimen`,
`mutation/*`). The data lives in `data/<namespace>/exile/mutations/<id>.json`:

- `fungal` (*fungicola*): spores slow whatever comes near, and it burns easily. Found in mushroom country, lush caves
  and the Fogwood.
- `tainted`: fouled by the order's last works. Its grip poisons, and fire does nothing to it. Found on
  `#exile_scp:tainted_ground` (mine tailings, garbage heaps) and in the Sunken Foundry's cells.

## The Quiet

The Quiet is the Composers' echo world: a fog-bound town at endless dusk, its people gone. The order's first
expedition broke through here, and the Composers came back the other way. You enter and leave it by a breach
(`quiet/BreachBlock`), and you land on the plaza at the town's heart, where a breach leads home. The town is built
in code, one chunk to a lot (`quiet/QuietTownFeature`). Houses have two-high doorways a Composer can't pass, and halls
have four-high ones it can. Every lot is drawn from the chunk's own random, so the town is the same each time.

## Tests

GameTests: `MutationTriggerGameTest`, `CarbuncleGameTest`, `CarbuncleWardGameTest`. JUnit: `MutationTest`,
`CarbuncleRulesTest`.
