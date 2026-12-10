# Olsyippius, the citadel from sea to sky

Ian, 2026-12-04: "Olsyippius, the citadel that towers out of the sea from sea to sky".

Status: designed 2026-12-04; concept art in `tools/structures/models/olsyippius/`; nothing built. Ian's call of 2026-12-04 is in. Issue: [#2265](https://github.com/cybersicilian/exilecraft/issues/2265).

![concept](../../tools/structures/models/olsyippius/concept.jpg)

## What it is

One per world, a privileged location like the Grove of Einhar: a city on a single sea-stack that rises from the sea
floor of the Boundary Seas past the cloud layer. Its crown stands in the Welkin. It is the one **built road from
the sea to the sky**: a player can climb from its docks to the Welkin on foot, by its stairs and lifts, where every
other way up is flight or the crossing over a peak.

**Its verb: *ascend*.** Everything in Olsyippius serves the climb: the docks take you in, the tiers sell and house
you on the way, the lifts and stairs carry you, the crown lets you out into the Welkin. Many roads (README rule 13):
reaching the Welkin keeps its other ways; this is the one that is a city.

## Where it stands

- **The feature makes the site** ([lore-generation.md](../lore-generation.md)): the deepest-rooted, tallest
  sea-stack the geography offers in the Boundary Seas off the Frontier coast, a seamount whose top breaks the surface.
  The worldgen raises it as a feature of the land (a basalt and tuff column about 160 blocks across at the water,
  narrowing upward), then the citadel is laid on it.
- **Heights.** Sea floor about y 30, waterline 63, the harbour ring about 80, the terraces to about 200, the spire's
  shoulders about 260, the crown past the crossing at 293. The overworld half ends below 320; the crown is a piece
  laid in the Welkin at the same x and z, so the climb walks straight through the cloud (`SkyCrossing`).
- **Ring and act:** Frontier coast, Act 3 to 4 (default; earlier if the Welkin should open sooner). The
  docks and harbour ring are open from the first visit (soft gates); the upper lifts run on rotation and the crown's
  sky dock needs the Welkin's own act.

## The tiers, bottom to top

| Tier | y | What is there | What you do |
|---|---|---|---|
| **The Wrack** | 30 to 66 | The stack's foot: wave-cut basalt dark with weed (dark prismarine), boat tunnels into sea caves, the great sea-gate with its portcullis, drowned undercrofts | Come in by boat; the undercrofts are the dungeon of the place: drowned stores, old pumps, a way in for those the gate turns away |
| **The Harbour Ring** | 66 to 90 | Docks on piles, cranes, the customs house, shipwrights, the market under arcades, four lighthouses at the quarters | Trade (a Commons town's market), hire a boat, pay the gate toll or talk past it |
| **The Terraces** | 90 to 200 | Pale stone quarters stacked up the stack, verdigris roofs, gardens, the great water wheels that lift seawater from cisterns and spill it down the tiers as falls | Live and rest (inns), the climb's middle: switchback stairs, flying bridges between needle towers |
| **The Spire** | 200 to 290 | The ruling hall, the bell loft, the cloud-watch, the lift heads | The last lifts; the harbour council's hall |
| **The Crown** | 293 up, in the Welkin | A sky dock and gate on the stack's last pinnacle above the clouds | Step out into the Welkin |

**The lifts** are Create: the water wheels on the terraces turn the shafts that drive rope lifts up the stack, so the
city's machinery is the thing you ride. A lift that is stopped (a broken shaft, a faction's lockout) is something you
can fix or force. The stairs always go: the climb on foot is long, never blocked.

## Who built it and who holds it

- **Built by the Artificers** (default): the order raised it in the Brass Age as the sea end of their road to the
  Light, the stack's lifts as much a machine as the Foundry's bells. The name is in their clipped, Latinate voice.
  The order is dead; the city outlived it.
- **Held now: a free port** (Ian, 2026-12-04, by card). A council of harbour houses that answer to no faction, where
  every faction trades and none may garrison; neutral ground, as "join all freely" wants. The houses are Companies'
  realm houses (`docs/companies.md`), so a player's house can buy a seat on the council.

## How it is built

- **The stack and the city's massing** from the model workflow ([structures-from-models.md](../structures-from-models.md)):
  the stack from an image-to-3D model of `elevation.jpg` (rough rock is what it does well), sliced into pieces
  laid per chunk; the tiers' outlines from the same model.
- **The quarters on the terraces** from the capitals' planner, one plan per terrace ring (the terraced layout
  shared with Grand Aester, [#2264](https://github.com/cybersicilian/exilecraft/issues/2264)), so houses, inns and markets get rooms and furniture the way the capitals do.
- **The spire and crown** built in Blender from the kit (needle towers, buttresses, the bell loft) and converted.
- **Palette** `tools/structures/palettes/olsyippius.json`: cobbled deepslate and tuff for the stack, dark prismarine
  below the tide line, stone bricks and polished diorite for the tiers, oxidised and weathered copper for roofs, dark
  oak for docks and frames.
- **Water**: the falls are source blocks at the wheel heads feeding flowing water down channels; the cisterns
  are finite water (the drainage rules hold: it runs back to the sea).

## Lore hooks

- The Founding Record names the stack's founder and the year the first lift ran; the book in the customs house is
  its toll ledger.
- Rumours in every coastal town carry what the lifts are doing (running, stopped, seized).
- The sky dock is where the Welkin's summit cairns' parties set off from.
