# FastServerPings, NeoForge 1.21.1 port

**Upstream:** FastServerPings by vansen (https://github.com/vansencool/FastServerPings, `main` at `a6b10ad`,
2026-11-14, "Add support for 26.4", mod version 1.1.5). Fabric only, Minecraft 1.21.11 and 26.x; Modrinth:
https://modrinth.com/mod/fastserverpings. Tracking issue: cybersicilian/exilecraft#1467.

**License:** MIT. Upstream's repository has no LICENSE file; `fabric.mod.json` and the Modrinth page declare MIT, so
`LICENSE` here is the standard MIT text with vansen's copyright. Upstream's README allows modpacks and asks that the
mod not be merged into other clients or mods, so it stays its own mod (`fastserverpings`, package
`net.vansen.fastserverpings`) rather than a mixin inside exile-compat. Credit is in `neoforge.mods.toml`.

**What it does:** the multiplayer screen's pings bypass vanilla's `ServerStatusPinger`. Vanilla pings through a
five-thread pool, blocking on DNS, one full `Connection` per server, so a long list fills top to bottom. Here each
ping returns at once and runs on its own pool and Netty group with a raw status handshake: the entry fills in from
the status JSON before the pong arrives, a refresh within 15 s shows the last result while it re-pings
(stale-while-revalidate), pings to one address in flight are shared, and a failed ping retries up to three times.

## How it was ported

- **Build.** One ModDevGradle project in the house pattern of `mods/clay-soldiers`: ModDevGradle 2.0.148, Java 21,
  NeoForge 21.1.267, Parchment 2024.11.17. `build` copies the jar to `dist/fastserverpings.jar`; the root
  `./gradlew buildMods` builds it and `pack/tools/export.sh` bundles it like every other `mods/*/dist/*.jar`.
  Build it alone with `cd mods/fast-server-pings && ../../gradlew build`.
- **Client only.** `@Mod(dist = Dist.CLIENT)`, the mixin is in the config's `client` list, both dependencies are
  `side="CLIENT"` and `displayTest="IGNORE_ALL_VERSION"`: on a dedicated server the jar loads nothing, and clients
  with or without it can join any server.
- **Names.** Upstream is already on Mojang names (26.x ships unobfuscated). 1.21.1 differences: `pingServer` takes
  three arguments (no `EventLoopGroupHolder`), the player sample is `GameProfile` (not `NameAndId`).
- **Status parsing** uses vanilla's `ServerStatus.CODEC` instead of upstream's hand-written JSON reader, so the entry
  gets exactly what vanilla would (including NeoForge's `isModded`), and one `apply` writes it the way vanilla's
  `handleStatusResponse` does (it also saves the list when the icon changes, as vanilla does).
- **Resolution** uses vanilla's `ServerNameResolver.DEFAULT` (SRV records, Mojang's server blocklist, IPv6 literals)
  instead of upstream's JNDI SRV lookup and `host:port` split, on the mod's own pool. The handshake carries the
  address as typed, as vanilla's does, for proxies that route by hostname.
- **Fixes on the way:** the handshake host length is its UTF-8 byte count (upstream wrote the char count); an entry
  that joins an in-flight ping for the same address now gets its result too (upstream updated only the first entry,
  so a refresh during a ping left the new entries on "Pinging"); the dedupe map is cleaned outside
  `computeIfAbsent`; the read buffer is released.
- **Dropped:** the ViaFabricPlus bridge (`ViaUtils`; Fabric only), and the benchmarking pieces (`/fastping` command,
  `PingAvgMetrics`, `PresetServers`, the vanilla toggle), which need Fabric API and are developer tools.

## Not ported / known differences

- No legacy (pre-1.7) server ping fallback; neither does upstream.
- A failed ping leaves the entry on its "Can't connect to server" message with the pinging icon, as upstream does.

## Updating from upstream

Diff upstream's `pipeline/FastPing.java` and `mixin/ServerPingerMixin.java` against `pipeline/FastPing.java` and
`ServerListPing.java` here; the rest of upstream is either dropped or folded in.
