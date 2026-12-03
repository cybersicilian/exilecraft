# Diegetics test kit

A data pack with one function per group of hand-worked stations. Each sets creative mode and gives everything that
group needs; `furnaces`, `forging` and `machines` also place blocks around you, so stand on open ground.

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
