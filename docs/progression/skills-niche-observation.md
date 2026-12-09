# Observation: what a look tells you

Ian, 2026-12-03: "reflavor Jade to show information with the proper informational skill (or Creative mode). Some
information should always show, with question marks in place of what's [not] known. Perhaps there should even be an
Observer skill?" By card: "add Observation to supplement other skills and to catch everything else".

The look-at panel (Jade) now reads what your character knows: each line belongs to the trade skill that would know it,
and Observation is a second road to most lines and the only road to lines no trade owns. The panel's rules, its line
table and its look are in [docs/look-at-panel.md](../look-at-panel.md).

Observation's unlocks are the panel lines it reads; they act now (`compat/jade/LookAtJade`). Its bonus acts now too:
it lowers the trade-skill level every line needs. The branch's perks act ([#2143](https://github.com/cybersicilian/exilecraft/issues/2143)):
Field Notes in `skills/ObservationPerks` and the Bestiary; Tells, Weak Spot and Appraiser on the panel
(`compat/jade/ObservationJade`), Long Look in its ray-trace (`ObservationClient`). Tells marks a creature that is after
you and in reach of its blow, drawing a bow at you, or a creeper swelling. Weak Spot reads Exile Frontier's parted
mobs and bosses (`boss/parts/Parted#weakSpot`): the unbroken part with the least health left once its hitzone
multiplies a blow.

### Observation

- **Line:** "New skill: Observation. You looked at a thing. Really looked. Gold star."
- **Trained by:** the first look at each kind of block, creature or plant on the look-at panel (the server's look-at
  request, `compat/jade/LookAtJade`), 20 XP a kind, up to 1,024 kinds a character (`NicheMakes.firstTime`, list
  "looks"): about level 33 from looks alone. Past that, watching a better artisan work a station
  ([docs/station-work.md](../station-work.md) § Watching teaches; `work/Watchers`, rule `work/Watching`): 1 XP a stroke,
  falling off with the same artisan through the day, and Observation doubles the craft XP watching gives by 99.
- **Unlocks:** 20 Sizing Up: a creature's health, armour and owner, a crop's growth and the right tool show on the
  look-at panel. 45 Glance: what a chest, furnace, tank or hive holds, and a creature's effects and growth, show on the
  panel. 70 Read the Works: a machine's progress, charge and redstone, and an animal's breeding and stats, show on the
  panel. 99 Eagle Eye: every line on the look-at panel shows, whatever your trades.
- **Branch, Keen Eye:** 15 Field Notes (a first look at a creature writes where you saw it into its Bestiary page) · 30
  Tells (a creature about to strike at you shows a red mark on the panel) · 50 Weak Spot (the panel names the part of a
  creature that breaks first) · 70 Appraiser (the panel shows what an item on display or in a frame would fetch in
  coin) · 90 Long Look (the look-at panel reaches twice as far).
- **Bonus:** −30% skill needed to read the look-at panel.
