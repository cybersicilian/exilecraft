# Natural movement

Ian, 2026-12-07: "let's improve AI and movement for everything to be more natural". Issue
[#2722](https://github.com/cybersicilian/exilecraft/issues/2722).

Nearly every mob in the pack, vanilla's and the mods', walks by vanilla's move control, path follower, stroll goal and
panic goal. Those four make mobs look robotic, so they are changed in one place (Exile Core `motion/`, mixins in
`mixin/motion/`), and every mob that uses them moves better, whichever mod made it. The numbers are pure rules in
exile-rules (`motion/Gait`, `wild/Herd`, tested by `GaitTest`).

| What vanilla does | What happens now | Where |
|---|---|---|
| Swings the heading up to 90° a tick toward the next waypoint and goes full speed at once: mobs pivot on the spot and lurch | A body turns at a rate its size sets (rat 36°/tick, cow 24, horse 18, ravager 14, nothing under 8), slows into a turn by how far it faces from its way (cosine; a creep side-on), gathers pace over 5 ticks and sheds it over 3, and eases down in its last 1.5 blocks. A chaser turns twice as fast and keeps 60% of its pace through a turn, so fights stay as quick as vanilla's | `MoveControlGaitMixin`, `Gait` |
| Walks block centre to block centre: diagonal routes zigzag | Every 5 ticks a ground path is read 4 nodes ahead and the mob heads for the furthest node it can walk to straight, on its own level, over walkable ground all along. Bodies wider than a block keep vanilla's corner cutting | `PathStraighteningMixin`, `NaturalMotion.straight` |
| Strolls to any point within 10 blocks, day and night | A wild animal with kin of its kind within 16 blocks strolls back toward them once it has drifted 8 from their middle, and grazes on 6-block steps among them. Outside its waking hours (night by its own local sun, or day for `#exile_core:nocturnal`) it mostly stands and rests, strolling one time in five | `StrollHerdMixin`, `Herd` |
| Panics to any point within 5 blocks, often toward the attacker; only the one struck runs | A frightened animal runs up to 16 blocks away from what frightened it. A struck animal's kin within 12 blocks take fright for 5 seconds and flee with it, without turning on the attacker | `PanicFlightMixin`, `NaturalMotion.onStruck` |

Who is affected: the gait and straight paths reach every mob whose move control is vanilla's (or calls it), brain
mobs (goats, villagers, camels) and townsfolk included. Herds, rest and flight reach wild `Animal`s only: not pets,
not leashed animals, not monsters.

Opt-outs: `#exile_core:own_gait` keeps vanilla's motion for a mob whose movement is choreographed. It holds
`#c:bosses` (every Frontier boss). A mob carrying a rider is left alone too.

Hostiles notice players through the stealth senses (Ian, 2026-12-07: "Yes, use stealth"). Vanilla hunts anyone in
a clear line of sight within follow range. Now a hostile (`Enemy`) hunts a player only once it has spotted them by
what `Sight` notices (light, view cone, cover, crouching, footsteps): plainly seen is spotted at once, a faint notice
(a dim figure, steps in the dark) builds alertness over a few seconds, during which it turns to look. It gives up a
player it has not noticed for 5 seconds. A hostile the player struck still turns on them, and
`#exile_core:own_senses` (`#c:bosses`, the warden) keeps its own senses. Goals and brain sensors both come through
`TargetingNoticeMixin`; losing a quarry is `TargetLosingMixin`; the figures are `stealth/Alert` (tested by
`AlertTest`), the per-mob readings `motion/Wariness`, read at most every 5 ticks.

Tuning: the constants are in `Gait`, `Herd` and `Alert`, with what each does beside it. `GaitTest` pins the figures above.
