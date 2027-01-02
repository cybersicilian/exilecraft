# The pack manifest (packwiz)

This folder is the modpack itself as a [packwiz](https://packwiz.infra.link/) manifest: one `.pw.toml` per third-party
mod (pinned version and hash), config overrides, and the pack's own jars and data packs.

- Add a mod: `cd pack && packwiz modrinth add <slug>` (or `packwiz curseforge add <slug>`). Check the roster in the
  plan first: every mod has to fit the pack's rules (no vanilla gear, magic rooted in tech, and so on).
- Refresh the index after a hand edit: `packwiz refresh`.
- Export for the launcher: run `pack/tools/export.sh` from the repository root. It builds the private Oritech and Tide forks and adds them to the shared overrides of the .mrpack for Prism Launcher or the Modrinth app.

The whole roster is in: 163 Modrinth mods pinned to NeoForge 1.21.1 builds, dependencies resolved (`ROSTER.md` lists
each with its version, license and notes). The CurseForge-only mods (Neo Tinkers', Twilight Forest, ChemLib, ExtendedAE,
FTB Ultimine, CelesTech, Chisels & Bits and two Create addons) are added by `tools/add-curseforge.sh`.

- Install and boot test: `pack/tools/boot-test.sh` installs the pack into `pack-run/server` (a NeoForge dedicated
  server) and `pack-run/client/mods`, boots the server once and writes `boot.log` and `boot-summary.txt`.
  `pack-run/` is gitignored.
- Memory: the pack is built to run with **8 GB given to Minecraft**, the host included (client and integrated server
  share it). A .mrpack carries no memory setting, so each player sets it once in the launcher (Prism: the instance's
  Settings, Java, Maximum memory allocation 8192 MiB; Modrinth app: the instance's Options, Java and memory). Add these
  JVM arguments there too: `-XX:ReservedCodeCacheSize=512m -XX:+UseStringDeduplication -XX:SoftRefLRUPolicyMSPerMB=100`.
  The default 240 MB code cache fills in this pack and forces a collection every few seconds (#1332); the other two
  share the bytes of equal strings and let soft caches go after a few minutes unused instead of holding them on a full
  heap (#1358). The
  machine needs 16 GB in all: the client's process measured 8.7 GB in a world and peaked at 14.5 GB while loading
  textures, which live outside the heap. `boot-test.sh` boots inside
  the same budget (`BOOT_XMX`, default 8G). Measurements and levers: `docs/memory-budget.md`.
- Slim packs: a few of the pack's mods alone, as a launcher instance with a profile of its own, for testing one part
  without the other 400 mods. `pack/slim/<name>.toml` names our mods by mod id and pinned mods by their `.pw.toml`;
  `python3 pack/tools/slim-pack.py <name>` makes `fg27-build/instances/<instance>` hold exactly those jars (`--check`
  first says what would change) and adds the launcher profile. It builds nothing: build the mods first with
  `tools/game-slot/build.py`. `bosses` is the Frontier bosses and what they need (profile "Exilecraft · bosses (test)").
- Sides: server-only worldgen mods (YUNG's, Lithostitched and so on) are marked `both`, because the group hosts from a
  client over e4mc, where the integrated server needs them. Only rendering mods are `client`.
