# Dragons family: notes

Mod: IceAndFire Community Edition 2.2.2 (`iceandfire`, IAFEnvoy), the NeoForge 1.21.1 continuation of Ice and Fire:
Dragons (the CurseForge page Ian linked is the original, Forge 1.20.1 only). Libraries: Jupiter, Uranus. Added
2026-12-06 (Ian: "let's also add this in", then "Yes, place it"). Ledger: `docs/progression/ledger/dragons.csv`.
Open work: [#2496](https://github.com/cybersicilian/exilecraft/issues/2496) (prefab gear and materials),
[#2497](https://github.com/cybersicilian/exilecraft/issues/2497) (config, growth by act, riding gate).

## What it brings

Three dragon elements (fire, ice, lightning) with eggs, nests, caves and roosts; hippogryphs, pixies, amphitheres,
cockatrices, stymphalian birds, death worms, hippocampi, sea serpents, sirens, cyclopes, gorgons, hydras, trolls and
ghosts; and the Dread Land (lich, queen, undead). Its gear is dragonsteel (made at a dragonforge), dragon bone, scale
and creature-part sets.

## Placement

| Act | What |
| --- | --- |
| 2 | Pixies, death worm (the sand-swimmer's grown form), hippocampus |
| 3 | Hippogryph mount, amphithere, cockatrice, stymphalian birds, trolls, ghosts and graveyards |
| 4 | Sirens |
| 5 | Young dragons in caves, sea serpent, cyclops, gorgon, hydra; dragon eggs and bone |
| 6 | The Dread Land, with the Dread Lich and Queen as optional fronts |
| 8 | Elder dragons, roosts, the dragonforge and dragonsteel; riding and the flute |

Dragons are optional hunts, never an act's required boss (the acts end on their own bosses). They use the growth
stages of mobs-for-scaling P3: one model, young first, elder two acts on, which is how the mod already ages them.

## Calls (defaults; each reversible by its ledger row)

1. **Silver, sapphire, amethyst, copper nuggets merge into the pack's** (Almost Unified; the gem roster owns
   sapphire). Its ore generation is off.
2. **Vanilla-material gear is cut:** copper and silver tools and armor, hippogryph and dragon barding of iron, gold,
   diamond and netherite, sheep armor, fishing spear.
3. **Gear with a verb is hidden until its prefab lands (#2496), every piece:** dragonsteel (three elements), dragon
   scale, dragon bone sword, sea serpent, death worm, troll leather, and the named weapons. Dragon bone, scales and
   sea serpent scales also become Tinkers materials.
4. **Dragonsteel is made only at the dragonforge** (Act 8), a room you stand in; its base metal reads pack tags.
5. **Joke items are cut** (blue album, cannoli, hippocampus slapper); dragon seekers and the guide book are hidden.
6. **Riding waits for Act 8** (flight; finite early). The hippogryph is the earlier mount road and glides.
7. **Its places start only in their act's ring** (Exile Wilderness `rings/structures.json`, #2497): the pixie
   village from the Settling; graveyard, mausoleum and siren island from the Frontier; the three dragon caves, the
   cyclops cave, gorgon temple and hydra cave from the Hardlands; the three roosts from the Outlands. The mod's own
   spawn-distance rule (`worldgen.dangerousDistanceLimit`, 1,000 blocks) is set to 0, so the rings alone decide.

## Not done

Applied under #2497, none of it compiled or booted yet: the config (griefing off, Dragon Seeker off, the spawn-distance
rule off), level bands, the ring holds above, wild dragons aged by level (`exile/mob_stages/iceandfire.json`) and the
Act 8 riding and flute gate (`exile/act_uses/iceandfire.json`). Left for a boot: how many caves and roosts start per
ring at the mod's chances (0.5 each, pixie village 0.2), and the density call on the issue.
