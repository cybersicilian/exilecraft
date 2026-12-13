# Grand Aester, the white city of the Adherents

Ian, 2026-12-04: "Grand Aester, the gleaming white city of the adherents".

Status: designed 2026-12-04; concept art in `tools/structures/models/grand_aester/`. 2026-12-11: the city is a capital style (`exile_wilderness/exile/capitals/adherent.json`, terraced; since 2026-12-13 its seat is the designed Basilica, placed from `structure/grand_aester/basilica.nbt`, #3415, not compiled), its decor palette, structure and placement (Settling to Frontier, 2400 to 3600, savanna plateaus first), act-2 loot, the Adherents as a core faction with an order line, and confession wired (`AdherentConfession`). Left: the Blender Basilica as a template, delta siting, Jev's room pass and the look in game (#2266). Ian's call of 2026-12-04 is in. Issue: [#2266](https://github.com/cybersicilian/exilecraft/issues/2266).

![concept](../../tools/structures/models/grand_aester/concept.jpg)

## What it is

The seat of the **Adherents**, a faith, and a fourth capital beside Ashford, Aelaris and Vrakgath: a walled city of
white stone on a plateau above a river delta, climbing in terraces to the Basilica of the Lens, a domed temple whose
lantern holds a great lens to the sky. Clean, orderly, beautiful and a little severe.

**Its verb: *absolve*.** The Adherents keep the one place where a wanted character can be made clean: confession,
a penance (a tithe, a task, a pilgrimage to a shrine the history placed) and a pardon, which the crime system already
honours (`docs/crime/watch.md`: "a pardon" ends a stop and clears heat). Grand Aester is where pardons come from.
It is lean: one office in a city, plugged into a system we have.

## The Adherents

Ian, 2026-12-04, by card: the faith of the Light, a fifth core faction, **and the Vigil hides inside it.**

- **Their answer to the Hollow Star: keep faith with it.** The Crown lives without it, the Starwatch measures it, the
  Hollowed would give it back. To the Adherents the Wandering Light was a gift and the Starfall a judgement, and the
  Light will come back for those who kept clean. The lens in the basilica's lantern watches for its return.
- **A fifth core faction**, joinable like the others (join all freely), with ranks by title, standing, a shop and an
  order line: one authored beat per act band plus the Director's crisis from the world's ledger.
- **The Vigil in white.** The secret Vigil cult, Maserrinth's successors working toward the Stellar Cannon firing,
  hides among the Adherents' clergy. To the Vigil, the Light's return *is* the Cannon's shot. Most Adherents believe
  plainly and know nothing; some of the clergy who hear confessions are the Vigil's. The white city's severity is
  partly a mask. A player who rises in the Adherents' order is the Vigil's best recruit and its most dangerous
  witness, and the two lines meet there (`docs/stellar-cannon.md`).

## Where it stands

- **The feature makes the site:** a plateau with cliffs on most sides above a delta (river mouths braided into the
  sea), the high, dry, defensible ground the founders chose. The worldgen's named geography already marks deltas.
- **Ring and act:** Settling to Frontier, Act 2 to 3 (default), so pardons are reachable when the crime system starts
  to bite, before the Hollowed's Hardlands.

## The city

| Part | What is there | What you do |
|---|---|---|
| **The Approach** | A white causeway over the delta's channels, banners on gilt posts, cypress and olive | Walk in; the gate's wardens read your heat |
| **The Wall and Gate** | A white curtain wall with gilt-capped towers; the golden gate | Enter, or be turned away if wanted (unless you come to confess) |
| **The Lower Terraces** | Pilgrims' hostels, almshouses, the market under colonnades, scribes, chandlers, gardens, canals with white bridges | Trade, rest, find penance tasks on the hostel board |
| **The Upper Terraces** | Clergy houses, the seminary and its library, the infirmary | Learn (the library's treatises), heal |
| **The Basilica of the Lens** | Nave, choir, the confessionals, the treasury, the dome, and the lantern with the lens | Confess and be absolved; see the lens turn at night |

**Gilding** is real gold (gold blocks): taking it is theft under the city's law, and the wardens know whose pick it
was (the crime system's witnesses).

## How it is built

- **The city** from the capitals' planner as a fourth style (`data/exile_wilderness/exile/capitals/adherent.json`)
  with a new **terraced** layout: concentric rings, each a step up the plateau, with processional stairs on the main
  axis ([#2264](https://github.com/cybersicilian/exilecraft/issues/2264), shared with Olsyippius). Rooms from the room templates and judged by Jev, like the other capitals.
- **The Basilica** from the model workflow ([structures-from-models.md](../structures-from-models.md)): built in Blender
  from the kit (colonnades, dome, lantern) to `elevation.jpg`, or from an image-to-3D model of it as the first test,
  then detailed inside by the furnisher.
- **Palette** `tools/structures/palettes/grand_aester.json`: smooth quartz and calcite, polished diorite courses, smooth
  stone in the shadows, gold for gilding, light blue glass, smooth sandstone for warm paving.
- **Decor palette** `capital_adherent.json` for rooms (pews, lecterns, censers, candles, white banners).

## Lore hooks

- The Founding Record: who led the first Adherents up the plateau and when; the basilica's founding stone.
- Pilgrim roads: Via Romana roads run to it from every town of the faithful; wayside shrines along them are the
  penance stops.
- Its people are townsfolk of a culture of their own (a new voice for names, [#2266](https://github.com/cybersicilian/exilecraft/issues/2266)).
