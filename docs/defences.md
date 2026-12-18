# Defences of a hostile stronghold

Ian, 2026-12-18: "areas like the fortress should have base defenses too". One kit, so any place a builder lays from a
compiled site can be held against the player. It is used by the [Fortress of Solitude](places/fortress-of-solitude.md)
only, so far. Compiled and unit-tested; not yet seen in a world.

## The kit

| Part | What it is | Made of |
|---|---|---|
| `sentry` mark | an archer on a wall or tower | a skeleton in a helm that does not drop, so it stands in daylight |
| `roost` mark | bats that come down on whoever flies in | three blinding bats (Vampirism), plain bats without it |
| `trap` mark | a dart trap in a wall, facing as marked | Exile Core's dart trap, loaded with 6 arrows: players only, a click before it fires, spent when empty |
| barbed coping | throws a climber off a wall's outer top course | Exile Core's barbed coping (iron bars without it) |
| spikes | open ground beside a way | Supplementaries' bamboo spikes (pointed dripstone without it) |
| the alarm | a warden's garrison answers together | entity tags and one event handler; no block, nothing ticking |

**Wayworks side:** `site_defence.py` (`tower_posts`, `gate`, `coping`, `spikes`, `capped`). A site compiler calls
them on its finished canvas with its own towers, gates and wall columns. `CAPS` bounds one site: 40 sentries, 12
roosts, 16 traps; `capped` drops what is over.

**Game side:** `world/landmark/Defences` in Exile Wilderness. `Defences.place(placer, random, mark)` places any of
the three marks and returns false for a mark that is not the kit's, so a host calls it first in its mark loop.
`Defences.enlist(mob)` makes a posted mob one of the garrison; `Defences.warden(mob)` makes it the holder of the alarm.
A warden who lives apart from most of his garrison takes a post: `place(placer, random, mark, bell)`, `enlist(mob, bell)`
and `warden(mob, bell)` tell every defender where his bell is, and `SilencedBells` (saved with the world) remembers a
post whose warden has died.

## The alarm

When one of a garrison first targets a player, and a warden lives within 48 blocks, a bell sounds and up to 12 of
the nearest garrison in that reach with no target of their own turn on the player. A defender raises it at most
once a minute, and answering counts as having raised it. With no warden alive nobody is mustered. A garrison told its
warden's post (the Fortress of Solitude, whose Castellan lives in the Lockhouse, 104 blocks from the yard) musters
wherever it is until that warden has died, and never after; the muster is still the 12 nearest within 48 blocks of the
mob that raised it. No mob is ever
spawned by it, and it runs only when a garrison mob changes target.

## Rules

- Fair and readable: traps click first, are finite, and sit where the eye is led (a gate passage, behind a cache);
  coping and spikes are visible blocks; the alarm has a counter the place itself names (its warden).
- Bounded: every defender is posted once at generation from the template's marks. Nothing respawns.
- No work blocks, spawners or redstone clocks.

## Where it can go next

Not applied yet; each needs its own marks and a word from Ian.

| Place | Builder | What would suit |
|---|---|---|
| Kaplan's keep | `world/keep/KaplansKeep` (hand-built, has `KeepWards`) | sentries on the curtain, traps in the gate; needs `SiteTemplate` marks or direct calls |
| Wayworks keeps, towers, camps | `site/WayworksSiteStructure` (`wayworks_keep`, `wayworks_tower`, `wayworks_camp`) | the whole kit from `site_defence`, wardened by the site's captain |
| Hollowed watch posts | `hollowed_watch` | sentries and one warden |
| Wyvern roosts | `WyvernRoost` | roosts only |
| Thanok's sites | their own builders | traps and coping |
| Tainted isles | `MalignancePiece` | a warden on the larger graveyards |
