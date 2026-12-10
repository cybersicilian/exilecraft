# Invasions and the Command Post

Ian, 2026-11-29: Terraria-style raid events (the Goblin Army and its kin) should appear and push players to defend
their base, and the pack should take the Reign of Nether RTS mod so a player can command their villagers from a
tactical view during a raid.

Two pieces, each plugged into what exists:

1. **Invasions** (Exile Legends, `raids/invasion/`): the raid system's big event, beside the nightly bands.
2. **The Command Post** (new mod Exile Command, `mods/exile-command/`): a raised town building from which a player
   directs townspeople and other commandable mobs anywhere in sight.

## 1. Invasions

Legends already sends one band at a town on some nights, led by a named raider who escapes and comes back
(`raids/RaidManager`). An invasion is the Terraria event at that scale's next step:

| Terraria | Here |
| --- | --- |
| Unlocked by a boss kill (Goblin Army after the Eye of Cthulhu or an orb) | Each invasion names a world flag (`boss/tolling_ring` first) |
| "A goblin army is approaching from the west!" | A herald the dusk before: a Chronicle line, a far horn and the direction, so there is a day to build |
| A progress bar that fills with kills | A boss bar for players near the town: points per kill against the invasion's total |
| Waves that get harder | Waves from the data file; each wave comes from a different side, so a wall on one side isn't enough |
| Goblin sappers and the army walking through your base | Breachers break doors and soft blocks (low blast resistance) in their way: stone holds, planks don't |
| The Goblin Tinkerer moves in afterwards | Victory sets `invasion/<id>`, which a resident's `arrival: flag` can name; it is also recorded in the Chronicle |
| The army leaves if nobody fights | It withdraws at the second dawn; the town loses Safety and the Chronicle records the loss |

Invasions are data: `data/<ns>/legends/invasions/<id>.json` (unlock flag, chance and cooldown, the waves with entity
ids, counts and roles, points). One ships: **the Hollowed Muster** (Act 1+, after the Tolling Ring). The Hollowed
are the pack's illagers (`docs/worldgen.md`), so pillagers, vindicators, evokers and a closing ravager are their own
mobs, not stand-ins. Vanilla's own raid (bad omen) is already cut (`exile_core/exile/progression/vanilla.json`).
`/legends invasion <id> <town>` starts one for testing.

Base defence is whatever the pack already has: walls whose blocks breachers can't break, light, Exile Core's arrow
turret (Act 1) and Create Big Cannons fire control (Act 3; `docs/ammo-and-turrets.md`), Create Guardian Beam Defense
turrets, Ars turrets once #384 lands, the townspeople themselves, and Commons' Safety reading walls and guards.
Invasions add no turret or wall of their own; turrets shoot invaders (tagged `exile_legends_invasion`) first.

## 2. The Command Post (Exile Command)

Ian, later the same day: in a town, a building block that has to stand high up makes a Command Post building, and
from the post the player directs their workers anywhere in their line of sight, turning any way.

Reign of Nether (SoLegendary, GPL-3.0, https://github.com/SoLegendary/reignofnether) turns Minecraft into an RTS:
148,000 lines on Forge 1.20.1, with its own factions, buildings, resources and match flow. That game mode doesn't fit
a survival pack and doesn't run on NeoForge 1.21.1, so Exile Command takes its tactical feel (free cursor, drag-box
selection, right-click orders, formation spread, health bars over units) and is written as our own code, credited in
its README. No Reign of Nether code is carried over, so the mod can link Commons, which is All Rights Reserved.

- **The building**: the Command Post block works only when it stands at least 12 blocks above the ground around it
  (the median ground on a ring 16 blocks out, so the tower itself doesn't count) and, with Commons present, inside a
  town in a room Commons types as a Command Post (the block is that room type's furniture). A failed rule says which
  one failed. Height is the cost: a post on a tower sees over walls and roofs, one on a hill sees the valley.
- **The view** (Ian, 2026-11-29): using the post gives a bird's-eye view. The camera hangs over the town looking
  down, pans anywhere within the post's range, turns all the way round, tilts and zooms. Everything the post can't
  see is covered: a dark cap over each patch of ground no ray from the post reaches, and mobs standing there aren't
  drawn. So the picture is the post's line of sight seen from above, and what is uncovered is what can be ordered.
  The player's body stays at the post; taking damage, Escape or walking away ends it. The commander looks
  over their own floor: the solid blocks at their floor level joined to the one under their feet (any shape of room,
  balcony or keep), and everything under them, don't block sight, but only within 6 blocks of the post (Ian,
  2026-11-29: measured from the post so a broad platform can't be abused to stretch it). Walls at eye height still
  block, and nothing is seen down through the floor itself. (Found in a forest test where the floor hid everything
  within 30 blocks of a 20-high tower.) A look passes up to three leaf blocks (`Sight.LEAVES`, #523): down through one
  tree's crown it reaches the townspeople beneath, across a forest it does not, and the same holds for clicking ground.
  The cover lies on the ground under leaves and down trunks, as one translucent sheet draped over the hidden cells
  (each corner at the highest hidden ground it touches), with skirts only where it drops 2 blocks or more onto seen
  land, so rough hillsides read as shaded ground rather than shards.
- **The town's land** (Ian, 2026-11-29): a post must stand in a settlement and acts only inside it. Its territory is
  Commons' town ground, a circle of 96 blocks round the hall (`SettlementData.TOWN_RADIUS`): units outside it can't
  be selected, and move and attack targets outside it are refused, on the server and with a line in the view. The
  view draws the edge as an optional layer, a gold band on the land above the fog (T toggles it). A view closes if
  its town is gone. The ground is a column, not a sphere, in Commons and Command alike (`town/TownGround`, #524): a
  hilltop post or a mine under the hall is still the town's. Held paper maps don't draw the edge (the post's view is
  the map the edge is for), and the circle grows with the town: 96 blocks for a hamlet and 32 more a tier, to 192 for a city (`TownGround.radius`, #2977).
- **Several commanders**: any number of players can use one post at once, each with their own camera and selection.
  A unit follows whoever ordered it last.
- **Everyone else plays normally**: the view belongs to the players using a post, only while they use it.
  Outside it, that player and everyone else play in ordinary first person; no key or item gives orders from there.
  Orders outlast the view, so a player can set the defenders, leave the post and fight alongside them.
- **Range is sight**: a unit can be selected and ordered only if a straight line from the post to it is clear (up
  to 160 blocks) and it stands on the town's land, and a move order must land somewhere in sight on that land. The server checks it.
- **Units**: any mob in `#exile_command:commandable`: Commons' townspeople and iron golems first; a tamed mob only for
  its owner. The tag is the contract, so other mods can add units with data.
- **Orders**: left drag selects, double click selects all of that kind in sight, right click on ground moves (spread
  in a formation), right click on a hostile attacks, H holds position, R releases them to their own routine. Orders
  are saved on the mob. A unit under orders doesn't flee and fights what reaches it.
- **Input**: the view is a screen, so it takes the mouse and keys while open and claims no keybinding (contextual
  keys rule).

Commons gives townspeople an attack attribute (fists), lists them in the tag and adds the Command Post room type.

### Autopilot roles

Station workers, hired from the post to work a hand-worked station for a daily coin wage with Work Crates beside it, are designed in [station-work.md](station-work.md) (#695).

Ian, the same day: different villagers should have different autopilot roles, such as taking things from
stockpiles to repair things, and the Command Post should be useful out of combat too.

Every commandable unit has a role, which is what it does whenever it has no standing order. A unit's job sets
its starting role (`data/<ns>/command_roles/*.json`). From the post, a commander can change any unit's role in
one click.

| Role | Starts as | Does | Takes from the stores |
| --- | --- | --- | --- |
| Mender | builder, mechanic | Puts back blocks that mobs and explosions took out of the town, as they were | The block itself, from the stores within 32 blocks of the gap |
| Hauler | farmer, herder, fisher, miner | Picks up loose items in town (a fight's drops, a blast's rubble) and carries them home into the stores | Stores, never takes |
| Guard | iron golems | Walks between home and the town's centre and fights what it sees within 16 blocks; never shelters | Nothing |
| Medic | scribe | Tends hurt townspeople and players (below 3/4 health): one food from the stores near the patient heals 6 | One food per tending |
| Worker | smith, cook, tailor, cartographer, cleric, fletcher, toolsmith, armorer, weaponsmith, salter, dyer, glassblower, brewer, preserver | In the work phase works a station of its town that trains its trade's skill (a smith at a forge), unpaid; while it does, its trade makes no abstract daily figure (#2467). With no such station it keeps its routine and the figure goes on | What the station takes, from the Work Crates beside it |
| Civilian | everyone else | Its own routine | Nothing |

Every role but the guard drops its work and goes home while hostiles are within 12 blocks. A standing order from
a post always comes first; release a unit and it goes back to its role.

**What gets mended.** The town keeps a ledger of the blocks mobs and explosions took from it: a breacher's door,
a creeper's hole, a zombie's broken door. Players' own breaking is never recorded, and a player placing a block on
a recorded spot strikes it off. Some things are left out: blocks with contents (a chest's items are gone), plants,
leaves, crops, snow and fire (`#exile_command:not_mended`). A mender with nothing in the stores to do a repair
waits, and the post says what the stores lack. So a town that keeps stone in its stockpiles repairs its own walls
after a raid.

**Fidelity rules (#466, 2026-11-29).** Ground that only silk touch keeps whole (grass, podzol, mycelium, rooted
dirt: `#exile_command:mended_with_dirt`) is mended with dirt, which greens again by itself. A unit's work hands
back whatever it was holding before. A gap a mender gave up on (a minute without reaching it) is left for five
minutes, so the next gap gets its turn. The post's town line counts units under orders or fighting as neither idle
nor working. Decided against for now: endermen lifting blocks are not losses (they are the Gleaning's thieves, and
what they carry drops when they die); fire burning blocks out should be a loss and waits on a hook (no NeoForge
event fires for it). Still open: menders walking to the store before carrying the block, and the panel counting
the same stores the menders use (both need Core's stores to say where an item lies).

### Out of combat, and the RTS conveniences

In peacetime the post is where the town is run from:

- **The roster.** Tab opens a table of every unit in sight with its name, role, task, health and distance. Click a
  row to look at that unit; click its role to change it (shift-select rows to change several at once). Above the
  table: how many units are idle, working or sheltering, how many repairs are waiting, and what the stores lack
  for them.
- **The plan table** (2026-12-02, [plans/command-post-rts.md](plans/command-post-rts.md)): C lays a tray of the
  blocks the stores near the post hold. Pick one and drag on the ground to plan a wall up to 6 high; shift-drag
  clears plans. The town's builders (menders) raise plans after repairs, each block fetched from the stores near
  it, and the roster shows them Building. Plans are saved with the world and shared by every commander, and they
  show as gold outlines in the view. A plan the stores can't meet waits, and the town line lists what it lacks.
- **The usual RTS controls**: squads (Ctrl+number to make or refill, the number to select, again to look; see
  "From Villager Recruits" below), shift to
  queue waypoints, attack-move, patrol, stances (aggressive, defensive, passive), select the next idle unit, select
  all in sight. Waypoints and paths are drawn, and a unit another commander ordered shows in another colour. When
  a unit is hurt, its commander gets an alert at the screen edge pointing to it.

### From Villager Recruits (Ian, 2026-11-30)

Ian: Villager Recruits (talhanation, https://www.curseforge.com/minecraft/mc-mods/recruits) "should provide the
inspiration for the RTS mode". Recruits hires villagers with emeralds into an army that follows its owner across the
world. Orders come from a command screen: move, follow, hold, protect, shields, a hail of arrows, upkeep. It also has
saved, editable groups, faction claims and sieges. It has a NeoForge 1.21.1 build, but it is All Rights Reserved and
would do Exile Command's job a second time (rule 1), so we take ideas, not the mod. As with Reign of Nether, none of
its code is used; the mod's README credits it.

Ian's calls:

| Recruits idea | Call |
| --- | --- |
| An army that leaves town with you and takes orders in first person | **No: town only.** Orders still come only from the post, on the town's land. |
| Volleys and shields | **Taken**: two new orders, below |
| Saved, editable groups and upkeep | **Taken**: squads, below |
| A unit's class set by what it is handed | Not taken |
| Sieges won by holding ground | Not taken |
| Emerald hiring, noble villagers, claims, factions, diplomacy | Not taken: emeralds are never money (rule 8), townspeople come from Commons, and the server is co-op |

**Two new orders** ([#1048](https://github.com/cybersicilian/exilecraft/issues/1048); `OrderKind` VOLLEY and SHIELD_WALL, added at the end of the enum):

- **Volley (F, then left click a spot).** Each selected unit holding a bow or crossbow fires at the spot in a high
  arc, once per shot cooldown, until it gets another order or is released. Arrows are paid for the same way
  `order/Combat`'s shots are. Units with no ranged weapon hold where they stand. The spot must be in sight and on
  the town's land, like any other target. This is the order for a crowd behind a wall, where no single mob can be
  picked.
- **Shield wall (B, then left click).** Each selected unit with a shield in its off hand moves into a line through
  the spot, square to the camera's facing, then raises its shield toward the way the camera looks, holds and doesn't
  chase. The others in the selection form up one block behind. A unit that drops its shield, or gets another order,
  breaks the wall.

**Squads** ([#1049](https://github.com/cybersicilian/exilecraft/issues/1049)) take the place of today's control groups, which live in the client and are lost when the view closes:

- A squad has a name and its members' UUIDs, and is saved with the town, so every commander of that town sees the
  same squads. Ctrl+1-9 makes or refills a squad and 1-9 selects it, as before. Membership holds while units are
  unloaded.
- In the roster: a squad column, plus rename, split (every second member leaves), merge into another squad, and
  disband.
- **Upkeep: joining a squad is enlisting.** A soldier eats once a day from the squad's supply, and is paid the daily
  coin wage that station workers get, through the same `Payroll` and `Wages` with a soldier's rate. The supply is
  a Work Crate chalked "in" that the commander assigns to the squad: right-click it with the squad selected.
  Haulers keep it stocked, as they stock any in crate. With no crate set, the soldier eats from the stores near
  home, as the medic does. After three unfed or unpaid days in a row, a soldier says so and leaves the squad.
  It goes back to its role, as a worker that quits does.
- Townspeople outside a squad keep their roles at no cost. Iron golems and tamed mobs can join squads, and they need
  no upkeep.
- **Built (#1049).** Ctrl+N with units selected refills squad N: the members in sight become the selection and those
  out of sight stay. A unit is in one squad at a time. Split names the new squad after the old ("Vanguard 3") and
  keeps its crate; a merged squad keeps its own name and crate, or takes the other's crate if it had none. An emptied
  squad keeps its name and crate until disbanded. With no crate set, the wage too comes from coins in the stores near
  home. The soldier's rate is `soldierRate` in `exile_command-server.toml` (default 1: a day at their trade). An
  allied faction's recruit (#1282) in a squad eats its faction's wants from the squad's crate instead of the stores.

## Open calls for Ian

- More invasions after the first, and who moves in after each: proposed in
  [invasions-and-defense.md](invasions-and-defense.md) (#554).

## Settled by default (#423, 2026-11-29)

Under the standing rule (sensible defaults, recorded in `docs/progression/DESIGN-CALLS.md` § "command post"):

- **Act and recipe.** The Command Post is an Act 1 block, so a town can be commanded from its first
  raid. The recipe stays planks, a map and two sheets of paper; a map is what you command from.
- **Height.** 12 blocks above the ground (`CommandConfig.minElevation`), sight 160 blocks (`sightRange`): a two-storey
  watchtower on a hill clears it, a hut does not. Both are config values, so a play-test can move them.
- **Art.** The placeholder model is replaced by an original design drawn by vanilla's rules (the block-art rule:
  never a recolour), a map table on a raised frame. That is the art lane's piece.
- **The building view** (Reign of Nether's: the town's stockpiles and rooms from the post) waits until the stockpile
  and room wiring (#27) reads the world; then it is a tab of the post's roster, not a new screen.
