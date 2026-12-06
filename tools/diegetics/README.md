# Diegetics test kit

A data pack with one function per group of hand-worked stations. Each sets creative mode and gives everything that
group needs; `furnaces`, `forging`, `machines`, `apothecary` and `cooks_kitchen` also place blocks around you, so
stand on open ground.

| Command | What it sets up |
|---|---|
| `/function diegetics:cues` | The cue kit, a campfire and the clock stopped at noon |
| `/function diegetics:stump` | Stump, a knife and logs to cut one from, workbench and recipe cards |
| `/function diegetics:knapping` | Knapping, carving and putting a tool together on a stump |
| `/function diegetics:grindstone` | Grindstone and fletching table (put the pickaxe together first) |
| `/function diegetics:pottery` | Pinching clay, firing it, the bow drill and casting a mould |
| `/function diegetics:furnaces` | A brick kiln and a blast furnace, built beside you |
| `/function diegetics:forging` | Anvils and a sledge hammer, with lava and quenching water placed beside you |
| `/function diegetics:guns` | Gun parts, the vise, a sledge hammer and sockets (gems: the Apotheosis creative tab) |
| `/function diegetics:kitchen` | Prep table, pot, board, keg, hide rack and salt pan |
| `/function diegetics:lab` | The chemist's bench and its apparatus (light the campfire touching them) |
| `/function diegetics:alchemy` | Cauldrons, paddle, ladle, bellows and the alchemy bench |
| `/function diegetics:apothecary` | Alchemy's multiblock station, built 3 blocks south: the Alchemy bench (its hub), a drying rack, an iron and a clay cauldron over lit campfires, and a chest of reagents and finishers; with the paddle, ladle, bellows, mortar and water |
| `/function diegetics:cooks_kitchen` | Cooking's multiblock station, built 3 blocks north: the Cook's Table with a stove and pot, oven, lit campfire, smoker, ice, prep table, cutting board, keg, cheese cask and a chest of ingredients |
| `/function diegetics:storage` | Crates, posts, racks, the breaker and heater, and stone carving |
| `/function diegetics:machines` | Satiscraftory and Manifold machines, with an ore floor laid 6 below you |

It stands outside `datapacks/` on purpose: everything there ships to players. Install it in a test instance, then run
`/reload` in the world (a new world picks it up by itself):

```bash
rsync -a --delete tools/diegetics/pack/ "<instance>/moonlight-global-datapacks/diegetics/"
```

`install-instance.sh` mirrors only the packs in `datapacks/`, so it leaves this folder alone. One unknown item drops its
whole function: look for `Failed to load function` in `logs/latest.log`.

A hammer is anything in `#exile_tinkers:forging/hammers`: the sledge hammer, and every hammerstone (loose rocks and
flint) too.

**Trying the two rooms.** `apothecary`: fill each cauldron with a water bucket, then use the bench with an empty hand.
It puffs dust at each part it found and shows the parts it has (or what it still wants). Brew once by hand and bottle
it; from then on the bench's cards list that brew, and a pick brews it in a fresh cauldron of its base, taking the
makings off the chest. Hold a bottled brew at the bench with nothing in your off hand to pick a finish from the chest.
`cooks_kitchen`: use the Cook's Table to stand up the dishes the kitchen can make (bread, cookies, roasts, stews); a
pick cooks it from the chest. Break a part and use the hub again to see what changes.
