# Seasonal migrants

Ian, 2026-12-02: "Write up all 11" ([#1780](https://github.com/cybersicilian/exilecraft/issues/1780)). Animals arrive
and leave with the season where you stand ([sky.md](sky.md) § Seasons), so hunting and herding have seasons and a flock
overhead is a compass.

## On the ground

| Migrant | Summers round | Winters round | None past |
|---|---|---|---|
| Goose (*Anser anser*) | 60° | 25° | 30° from there |
| Reindeer | 75° | 45° | 30° from there |
| Bison | 55° | 30° | 30° from there |

- The middle of each range slides between its two latitudes with the hemisphere's year. All of a kind are within half
  its spread of the middle, thinning to none at the spread.
- Spawns keep the mods' own biomes and weights. An animal that spawns in the wild has its own lot, drawn from its id,
  and is here while its kind's share here is above it. It is asked when it spawns and when its chunk loads, so herds
  come and go out of sight.
- **Yours stay.** An animal a player has touched (fed, leashed, ridden) never leaves, nor one tamed, named or bred, nor
  any from before this. A wild herd fenced but never touched can still go.
- Off the globe nothing migrates.

**To add one:** a row in `exile_wilderness/data_maps/entity_type/migrant.json` (`summer`, `winter`, `spread`, degrees).

## Overhead

By day, in the dry, in autumn and spring, V's of geese cross the sky 150 to 200 up: toward the equator in the place's
own autumn, back toward its pole in its spring. None pass where autumn and spring never come (close to the equator).
Everyone in a place sees the same flock. They are drawn, not entities.

## Where the code lives

- `libs/exile-rules` `migration/Migration` (`MigrationTest`).
- Exile Wilderness `world/migrants/Migrants` (spawns) and `client/migrants/Flocks` (the sky).

## Calls made by default

1. **Seasons move animals, they don't kill them.** A leaving animal drops nothing and is simply gone from its chunk.
2. **A touch claims an animal**, with no new item or marker.
3. **The latitudes** above, wide enough that each kind has a summer and a winter country in both hemispheres.
