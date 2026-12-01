# The pack manifest (packwiz)

This folder is the modpack itself as a [packwiz](https://packwiz.infra.link/) manifest: one `.pw.toml` per third-party
mod (pinned version and hash), config overrides, and the pack's own jars and data packs.

- Add a mod: `cd pack && packwiz modrinth add <slug>` (or `packwiz curseforge add <slug>`). Check the roster in the
  plan first: every mod has to fit the pack's rules (no vanilla gear, magic rooted in tech, and so on).
- Refresh the index after a hand edit: `packwiz refresh`.
- Export for the launcher: `packwiz modrinth export` (a .mrpack for Prism Launcher or the Modrinth app).

The whole roster is in: 163 Modrinth mods pinned to NeoForge 1.21.1 builds, dependencies resolved (`ROSTER.md` lists
each with its version, license and notes). The CurseForge-only mods (Neo Tinkers', Twilight Forest, ChemLib, ExtendedAE,
FTB Ultimine, CelesTech, Chisels & Bits and two Create addons) are added by `tools/add-curseforge.sh`.

- Install and boot test: `pack/tools/boot-test.sh` installs the pack into `pack-run/server` (a NeoForge dedicated
  server) and `pack-run/client/mods`, boots the server once and writes `boot.log` and `boot-summary.txt`.
  `pack-run/` is gitignored.
- Memory: the pack is built to run with **8 GB given to Minecraft**, the host included (client and integrated server
  share it). A .mrpack carries no memory setting, so each player sets it once in the launcher (Prism: the instance's
  Settings, Java, Maximum memory allocation 8192 MiB; Modrinth app: the instance's Options, Java and memory). Set the
  minimum memory to 8192 MiB as well (or add `-Xms8G`), and add these JVM arguments:
  `-XX:+UseG1GC -XX:MaxGCPauseMillis=50 -XX:G1ReservePercent=15 -XX:+AlwaysPreTouch -XX:+ExplicitGCInvokesConcurrent -XX:MetaspaceSize=1G -XX:ReservedCodeCacheSize=512m -XX:+UseStringDeduplication -XX:SoftRefLRUPolicyMSPerMB=100`.
  The pack's live heap is 5 to 6 GB of the 8, so G1 runs close to full: the larger reserve and the 50 ms goal stop the
  one-second full collections that otherwise come about twice a session, and a fixed, pre-touched heap removes
  load-time resizing (#1333). The default 240 MB code cache fills in this pack and forces a collection every few
  seconds (#1332); string deduplication and the soft-reference policy hand back memory on a full heap (#1358). Do not
  paste community flag sets (Aikar's, Obydux's): their large young generation does not fit beside this live set, and
  some of Obydux's flags no longer exist in Java 21 and stop the game from starting. Do not switch to ZGC: without
  compressed pointers the live set grows past what 8 GB holds. On Linux, `-XX:+UseTransparentHugePages` is safe to add. The
  machine needs 16 GB in all: the client's process measured 8.7 GB in a world and peaked at 14.5 GB while loading
  textures, which live outside the heap. `boot-test.sh` boots inside
  the same budget (`BOOT_XMX`, default 8G). Measurements and levers: `docs/memory-budget.md`.
- Sides: server-only worldgen mods (YUNG's, Lithostitched and so on) are marked `both`, because the group hosts from a
  client over e4mc, where the integrated server needs them. Only rendering mods are `client`.
