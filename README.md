# Exilecraft: BC27

*Iacta tenebris est* (into shadow we are cast).

A Minecraft modpack for a friend group's server (formerly "Friendsgiving 2027"), on **NeoForge 1.21.1** (NeoForge 21.1.267, Java 21).
Its heart is our own ARPG progression mod, Exile Core, tied into a physical, Create-first tech ladder that ends at an
original cosmic final boss. The living design lives in the
[design document](https://claude.ai/artifact/JQE1ytuzYsVpaN5YUYSwCm): a Design tab (acts, numbers, rules, style) and a What's in the pack tab (mods and glue).

This repository is private and for the group's personal use only. Forks of third-party mods made for the pack are never
published.

**[Install, update and play Exilecraft](launcher/README.md)** with Prism or the official Minecraft Launcher. The private launcher manages separate versions, saves and optional [diagnostic reports](launcher/receiver/README.md).

**[Run a private dedicated server](server/README.md)** on an Ubuntu VPS with private SSH delivery. Follow approved full releases, defer updates until empty and keep the previous world for rollback.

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
./gradlew :exile-core:build               # one mod
cd mods/exile-core && ../../gradlew runClient   # a dev client with that mod
```

Install into a launcher instance with Modlab (Composite): add the instance as a folder, then Install each mod, which
links its built jar into the instance's `mods/`.

### Pack staging and boot checks

Use `python3 pack/tools/pack-artifacts.py build` to build the pack JARs, including Tide, through the rolling build
queue and Tide's standalone wrapper. `pack/tools/export.sh` and `pack/tools/install-instance.sh` run this step unless
`SKIP_BUILD=1` is set. Tide returns to the target it was on before the build, even when the build exits with an error.

Export, install, play, and client and server boot checks stage the same local JARs and tracked datapacks.
`pack/tools/boot-test.sh` exits successfully when the server reaches readiness and shuts down cleanly. Set
`BOOT_CLIENT=1` with `BOOT_CLIENT_CMD` to check the client after a successful server run. Use
`BOOT_ALLOW_PARTIAL=1` for an intentionally incomplete local build, `BOOT_OURS=0` for pinned dependencies only,
and `BOOT_SKIP="name1 name2"` to omit JAR prefixes temporarily. Each boot writes a `boot-summary.txt`.

## Privacy

Town room judging may send a few in-game views of a room (game render only, never stored) to the server's judge.
