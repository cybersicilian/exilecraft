# Exile Command

The Command Post, for the Exilecraft pack (NeoForge 21.1, Minecraft 1.21.1). From a post high in a town, a
player opens a tactical view and directs their townspeople anywhere the post can see. Design:
[docs/invasions-and-command.md](../../docs/invasions-and-command.md).

## How it plays

- **The post** (`exile_command:command_post`, a map table; planks, a map and paper; Act 1). It works when it stands at
  least 12 blocks over the land (its height minus the median ground on a ring 16 blocks out, so the tower under it
  doesn't count; `minElevation` in `serverconfig/exile_command-server.toml`). With Exile Commons it must also be in a
  town, in a closed room Commons types as a **command post** (the post is that room's furniture). A failed rule says
  which on the action bar.
- **The view** is a screen over the world, per player; it claims no key binding and doesn't pause. It is a
  bird's-eye view: the camera leaves the player (who stays drawn at the post) and hangs over a point on the ground,
  32 blocks up at 60 degrees to start (`client/TacticalView`, moved by `mixin/CameraMixin`; geometry in
  `logic/BirdsEye`). Arrows, the screen edges or a middle drag pan it within the post's range; Q/E or a right drag
  turn; W/S tilt (35 to 90 degrees); scroll raises or lowers it (8 to 96 blocks). The HUD, hand and block outline
  are hidden while it is open; a compass strip runs along the top and hovering a unit shows its name, role, task and
  order.
- **Fog over what the post can't see** (`client/FogOfWar`, `logic/SightGrid`): the land round the post is a grid of
  2-block cells, 600 tested a tick nearest first with the server's own sight ray from the commander's eye to just
  above each cell's top. Hidden cells get a dark cap and skirts down to lower neighbours (one vertex buffer, rebuilt
  at most twice a second); mobs standing in them aren't drawn (`mixin/EntityRenderDispatcherMixin`).

  | Input | Does |
  |---|---|
  | Left drag / click | Select (shift adds); double click selects every unit of that kind on screen |
  | Right click | Move to the ground, or attack a hostile; **shift** queues the move after the current waypoints |
  | A, then left click | Attack-move: walk there, fighting hostiles met within 8 blocks, then carry on |
  | P, then left click | Patrol between where the unit stands and there, fighting what it meets |
  | F, then left click | Volley (#1048): units with a bow or crossbow loose together at the spot every 30 ticks in a high arc, walking nearer first if it is over 24 blocks off; the rest hold. Refused with none, or off the town's land |
  | B, then left click | Shield wall (#1048): units with an off-hand shield line up through the spot square to the camera's facing (shoulder to shoulder), raise shields that way and hold without chasing; the rest hold in ranks a block behind. Losing the shield or a new order breaks it |
  | V | Step the selection's stance: aggressive (chases within 16), defensive (6, the old hold), passive (never fights) |
  | H / R | Hold where it stands / release to its own routine |
  | Ctrl+1-9 / 1-9 | Make or refill the town's squad N from the selection / select squad N in sight (twice quickly: look at it) |
  | Right click an in crate | With one squad selected: that Work Crate (chalked "in") becomes the squad's supply |
  | . / Ctrl+A | Select the next idle unit and look at it / select every unit in sight |
  | Left click a turret | Its card (#1924), over the turret: rounds in reach, whom it shoots first (click steps on, right-click back: invaders, nearest, fliers, strongest), its lamp (click to hold fire) and the feed barrel (click: haulers keep its crate in rounds or leave it). Esc shuts it |
  | G, or the strategy bar | The guard posts layer (#1923). The bar, bottom left, also toggles the town edge (T) and weak points (L) and shows guards on watch / wanted, posts manned / set, and the town's safety |
  | The stand on the strategy bar | The posts tool: click the ground or a wall top to set a guard post, click a post to pick it, shift-click to lengthen its beat, right-click a post to take it up (the picked one with a beat: stand still), Esc to put the tool down |
  | Tab | The roster |
  | Esc | Cancel an armed A, P, F or B, else leave |

  Paths: each ordered unit's waypoints are drawn as a dotted line. A unit last ordered by another commander has an
  orange ring. A unit in sight that is hurt shows a pulsing red ring, or a red arrow at the screen's edge pointing
  round to it, with a soft bell at most every 1.5 s (the server sends one alert per unit per 3 s).
- **The roster (Tab)** is the post's use out of combat: a table of every unit in sight (name, role, task, health,
  distance). Click a header to sort (again reverses); click a row to select the unit and look at it (shift adds rows);
  click a role to step it (right click steps back), for every selected row when the clicked one is selected. Above
  it, the town line: idle, working and sheltering counts, repairs waiting around the post, and what the stores lack
  to make them. Role changes are checked on the server like orders (a session at a post, sight, ownership).
  A squad column names each unit's squad (click it to select the squad); a soldier short of today's food or wage
  shows **Unfed** or **Unpaid** in the task column.
- **Squads (#1049)** belong to the town, not the player (`squad/SquadData`, saved with the world, keyed by the Commons
  settlement or, without Commons, the dimension), so every commander of the town shares them and they outlast the
  view, a relog and their members unloading. The pure rules are `exile-rules` `command/Squads` and `SquadUpkeep`.
  Ctrl+digit makes or refills squad N: members in sight become the selection, members out of sight stay; a unit is in
  one squad at a time. The roster's squads table (above the units) selects a squad, renames it (click the name, type,
  Enter), splits it (every second member to a new squad under the first free number, same crate), merges it into
  another (Merge, then the other's row) and disbands it (twice). **Upkeep is enlisting** (`squad/Payday`): each day a
  townsperson in a squad eats one food from its squad's supply crate, or with no crate standing, from the stores
  within 24 blocks of its home; and draws the station wage of its trade at `soldierRate` (server config, default 1)
  through Commons' `Payroll.paySoldier`, from the same place, into the town's treasury. Three unfed or unpaid days in
  a row and it says so and leaves the squad, its order cleared, back to its role. Golems, tamed mobs and units another
  mod enlisted (`Roles.ENLISTED`, e.g. Legends' recruits, fed their faction's wants from the squad's crate) cost
  nothing here.
- **Sight is range, inside the town.** A unit can be selected and ordered, and a move target chosen, only if it is on
  the post's town's land (`logic/Territory`: Commons' 96-block town circle, or everywhere without Commons) and a block
  ray reaches it, up to 160 blocks (`sightRange`). One `order/Lookout` (eye, floor, range, territory) decides it on
  server and client. The ray starts at the commander's own eyes while they stand by the post, the same
  point the fog is drawn from, so what is uncovered is exactly what can be ordered; the post's eye is the fallback for a commander away from it. Glass,
  panes and bars (`#exile_command:see_through`) don't block it, so a post room can have windows. The commander's own
  floor doesn't block it either (`logic/Footprint`): the solid blocks at their floor level joined to the one under
  their feet, and everything beneath, within 6 blocks of the post, so any tower or keep sees past its floor to its
  foot; never down through the floor itself. The view draws the town's edge as a gold band (`client/TerritoryLayer`,
  T toggles it). The server decides;
  every 10 ticks it sends each open view the units it sees (role, task, health, order, waypoints, who gave it) and
  every 40 ticks the town line.
- **First person is normal everywhere else.** Nothing changes for a player who isn't using a post, and no key or item
  gives orders from first person. The view ends on Escape, damage, death, walking more than 4 blocks from the post,
  the post being broken, a dimension change or logging out, and every camera hook goes quiet with it.
- **Orders live on the unit** (a saved data attachment), so units keep holding or moving after the commander leaves to
  fight, and through a save. A unit under orders doesn't flee; how readily it fights is its stance, kept from order to
  order (defensive by default: hostiles within 6 blocks of its post, giving up a chase at 10). Old saves load as
  before: the queue, stance, patrol start and commander are optional fields. STANCE on a unit with no order holds it
  where it stands with that stance.
- **Several commanders** can share one post or use different posts in the same town; each has their own view and
  selection, and a unit follows whoever ordered it last.

## Autopilot roles

A unit with no order does its role's work (`role/`); an order always wins, and releasing it hands the unit back.

| Role | Default for | Work | From the stores |
| --- | --- | --- | --- |
| Mender | builder, mechanic | Puts back blocks a mob or an explosion took out of a town, as they were | The block |
| Hauler | farmer, butcher, fisher, miner | Carries loose items in town home into the stores | (stores them) |
| Guard | smith, iron golems | Walks between home and the town centre, fights what it sees | Nothing |
| Medic | scribe | Heals hurt units and players | One food each |
| Civilian | everyone else | Its own routine | Nothing |

- Defaults are data, `data/<ns>/command_roles/<entity>.json` (`entity`, `default`, `by_profession`); a commander
  changes a unit's role in the roster and it is saved on the unit.
- Every role but the guard goes home while hostiles are within 12 blocks.
- What gets mended is the damage ledger (`role/DamageLedger`, saved per level): blocks removed by a mob
  (`Level.destroyBlock`, door breaking) or an explosion a player didn't set off, inside a Commons town; not leaves,
  crops, block entities or `#exile_command:not_mended`. A player placing a block there strikes it off.
- Stores are Exile Core's stockpiles and containers (`compat/CoreStores`); without Core, menders and medics wait.
  A unit waiting for stock shows "Waiting for materials", and the town line lists what the stores lack.

## The contract

Any `PathfinderMob` in `#exile_command:commandable` is a unit: iron golems here, Commons' townspeople from Commons'
own data. A tamed mob is only its owner's. To fight, a unit needs the attack damage attribute (Commons gives
townspeople 2, fists); without it, an attack order only sets its target. Commons is optional and touched in one
place, `compat/CommonsPosts`, behind `ModList.isLoaded("exile_commons")`.

## Credit

The design follows SoLegendary's [Reign of Nether](https://github.com/SoLegendary/reignofnether) (GPL-3.0), which turns
Minecraft into an RTS: the feel of its camera controls, drag-box selection, and spreading a group's move into a square
formation with units matched to slots in order. No Reign of Nether code is carried over; this mod is our own code.
Ours, not theirs: the fog is the post's line of sight, not a match's explored map. Left out: its orthographic
camera (ours is perspective, since Sodium and Iris cull and shade from the projection), factions, buildings,
resources, the minimap, production and the match flow.

The volley and shield-wall orders and the town's squads with upkeep are ideas from talhanation's
[Villager Recruits](https://www.curseforge.com/minecraft/mc-mods/recruits) (All Rights Reserved), which Ian named as
the RTS mode's inspiration (docs/invasions-and-command.md § "From Villager Recruits"). None of its code is used; ours
gives the orders only from the post, on the town's land.

## Build and test

From the repo root: `./gradlew :exile-command:build` (JUnit: formation, selection box, elevation, double tap,
the waypoint queue, stances; the volley arc and beat and the wall's line are `exile-rules` `command/Volley` and
`ShieldWall`, tested there) and `./gradlew :exile-command:runGameTestServer` (the elevation rule, no orders through a
wall, move, attack, orders outlasting the session and a reload, two commanders on one post, release; `RtsGameTest`:
queued waypoints in order, attack-move fighting on the way, passive never striking, role changes needing a session,
a volley raining on an empty spot, a shield wall blocking a skeleton's arrows, a volley refused off the town's land;
plus the roles' own tests). Core and Commons are on the dev
runtime classpath.

## Gaps

- The view, roster and roles have not been seen in a client yet (#422).
- A commander sees which units another commander ordered (orange ring), not what they have selected.
- Ranged units only get a target set; sync cost unmeasured (#467). (Control groups forgotten on closing the view:
  replaced by squads saved with the town, #1049.)
- Roles: held items overwritten, stock taken at a distance, fire and endermen unrecorded, unreachable gaps retried
  (#466).
- `postNeedsHeight` depends on the terrain at the test's position (#468).
- Placeholder model from vanilla textures.
