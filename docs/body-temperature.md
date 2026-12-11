# Body temperature

One need, from chilled to overheated ([#3304](https://github.com/cybersicilian/exilecraft/issues/3304)). It answers the
design's "heat and cold from the one climate system" (DESIGN-CALLS, Abiotic Factor ideas, #80) while keeping Ian's
seasons call: winter cold for players stays with storms (docs/seasons.md, 2026-12-04). So it bites only at extremes.

Rules: `libs/exile-rules/.../body/BodyHeat.java` (tested in `BodyHeatTest`). Wiring:
`mods/exile-core/.../body/BodyTemperature.java`. No pack mod does this: Cold Sweat and Tough As Nails are not in
`pack/mods`, and none is to be added.

## What you feel

Every two seconds the body reads:

| Input | Where it comes from | Effect |
|---|---|---|
| Air | `RoomClimates.nearby(...).tempC()`: biome, altitude, Serene Seasons, the room (heaters, ice, insulation, depth), warm springs, smog | the base |
| Layers | each worn armour slot, each clothes or cloak place | +3 °C against the cold, +1.5 °C toward the heat |
| Pips | `Resistances.lands(COLD)` and `lands(FIRE)` (clothes, armour, affinities) | scale the strain |
| Fire | a lit `#exile_core:room_heat` block (fire, campfire, furnace, forge) within 3 blocks | +20 °C, and you thaw three times faster |
| Warm inside | a Warm Belly dish, or a drink in `#exile_core:body/warming_drinks` (teas, coffees, hot cocoa, spiced ciders, broths across pack mods) for 3 minutes | +10 °C |
| Cool inside | a drink in `#exile_core:body/cooling_drinks` (juices, cocktails, iced coffee, milk tea, smoothies, milkshakes, popsicles, ice cream across pack mods) for 3 minutes | -10 °C |
| Wet | in water or rain, and for a minute after (drying three times faster at a fire) | -8 °C |

Felt air below **-10 °C** chills, above **34 °C** overheats. A temperate winter (about -4 °C) and shade anywhere ask
nothing; a snowy biome in winter, a high peak, the Nether (40 °C) or a forge in armour do. The strain drifts a twentieth
of the way to its target each step, so it takes a minute or two to get cold and as long to recover.

## How it shows

No meter and no HUD bar. Players with no bodily needs (the lich) feel none of it.

- **Cold:** vanilla's frost creeps in from the screen's edge, faint at first. Fully frozen you shake, slow and take
  vanilla's freezing harm. Leather (vanilla's freeze-immune wearables) keeps the frost off. Breath mists in freezing air
  whatever your strain, so others see the cold too.
- **Heat:** sweat drips and you hunger faster; then heatstroke slows and weakens you; at the worst it harms (vanilla's
  "dried out" damage).
- The Shedskin dye already reads the wearer's felt air (`WarmthSync`).

## Cures

A fire, shelter (a room pulls the air toward 10 °C), clothes, warm food and drink; for heat, shade, fewer layers, a swim
or a cool drink. The whiteout's chill (`WeatherHazards`) still stacks on top in a blizzard.

## Not yet

- The strain is kept in memory, not saved: it starts comfortable on login and respawn.
- No late-act cold source beyond the biome table (space, cryo rooms) feeds it yet; such a source only has to lower the
  room climate's air.
