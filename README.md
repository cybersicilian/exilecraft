# Exilecraft: BC27

*Iacta tenebris est* (into shadow we are cast).

A Minecraft modpack for a friend group's server (formerly "Friendsgiving 2027"), on **NeoForge 1.21.1** (NeoForge 21.1.267, Java 21).
Its heart is our own ARPG progression mod, Exile Core, tied into a physical, Create-first tech ladder that ends at an
original cosmic final boss. The living design lives in the
[design document](https://claude.ai/artifact/JQE1ytuzYsVpaN5YUYSwCm): a Design tab (acts, numbers, rules, style) and a What's in the pack tab (mods and glue).

This repository is private and for the group's personal use only. Forks of third-party mods made for the pack are never
published.

## Layout

| Path | What it is |
|---|---|
| `mods/exile-core/` | Exile Core: levels, stats, talents, skills, meals, the room scanner, flasks, maps |
| `mods/exile-tinkers/` | Exile Tinkers: the Apotheosis-Tinkers bridge, spear, hammer, wings, rod, hands-on forging |
| `mods/exile-ramps/` | Exile Ramps: Eco-style four-block ramps that mounts and carts ride up, from any stairs, with corners |
| `mods/exile-portals/` | Exile Portals: see-through windows between places (far box, stencil draw, crossing), the implementation of Core's `SeeThroughPortals` (#1572; the spike is `exile-portals-spike`) |
| `mods/exile-frontier/` | Reserved for Exile Frontier (bosses, biomes, town folk), owned by the Terraria-track work |
| `pack/` | The modpack as a packwiz manifest (third-party mods, configs) |
| `datapacks/exile-ores/` | The one ore data pack: all ore placement, keyed to the boss ladder |

Each mod is a ModDevGradle 2 project made from Composite Modlab's `neoforge-mod` template, and a subproject of the
one root build: the root `settings.gradle` includes them all (`:exile-core` is `mods/exile-core`, #1705).

## Build

Install Java 21, then from the root:

```sh
./gradlew buildMods                       # every mod; jars land in mods/<mod>/dist/<modid>.jar
./gradlew :exile_core:build               # one mod
cd mods/exile-core && ../../gradlew runClient   # a dev client with that mod
```

Install into a launcher instance with Modlab (Composite): add the instance as a folder, then Install each mod, which
links its built jar into the instance's `mods/`.

## Privacy

Town room judging may send a few in-game views of a room (game render only, never stored) to the server's judge.
