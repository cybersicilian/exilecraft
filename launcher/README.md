# Exilecraft launcher

[GTNH's installation guide](https://wiki.gtnewhorizons.com/wiki/Installing_and_Migrating#Updating) recommends Prism and migrating to a fresh instance. Exilecraft automates that workflow for Prism and the official Minecraft Java launcher. Keep the private pack and its forks within the group.

See [hardware Auto and individual optimizations](../docs/launcher-optimizations.md) for .8 settings, diagnostics and offline checks.

## Launcher access

Use the group's download page. **Windows x64** users can keep Exilecraft-Windows.exe anywhere and double-click it. On a **Mac**, choose Apple silicon for an M-series chip or Intel for an Intel processor. Check About This Mac if unsure. Unzip, drag Exilecraft.app to Applications and open it. The launcher includes its own Java 21 runtime on both platforms. These builds lack verified publisher signatures, so the OS may block first launch. Only open a trusted copy.

On Linux use the portable player ZIP and Java 21. The packaged JAR automatically checks Nightly on first use. Anyone with a copy can install and update. There is no Exilecraft login or separate configuration file. Minecraft or Prism handles game sign-in as usual. Keep the launcher within the group because a copy carries the same read access. Choose **Mark good** after playtesting to retain a **Roll back** target.

See the [Cloudflare operator guide](delivery/README.md) for publishing and rotating shared access. A plain development build can still use local archives and separately configured identity modes.

## Launcher updates and changelog

Anyone still using the earlier preview needs the new app once. Open the same app each time. The top bar shows the launcher version. **Modpack** shows the version available on the selected channel. **Instance** shows the installed version. **Changelog** shows the launcher version, update status and release history even when offline. Choose **All**, **Modpack** or **Launcher** to filter releases. Check **Before you play** for save and setup instructions above each release’s topics. Scroll to **Earlier Releases** for older versions. The circular arrow checks the selected modpack channel. Install and Update still create separate game instances.

At startup the distributed launcher checks for a newer signed build. It verifies both the ZIP and the JAR, stages the JAR under `~/.exilecraft/launcher`, then starts it without overwriting the original download. A verified cached version remains available offline. If the cache fails verification the launcher uses a previous copy or the original. This only updates the launcher JAR. Replacing a Java runtime, changing system start scripts or rotating group access may require a new download. Game licensing and installation are separate.

## Multiplayer

With the group launcher 1.1.1 or later, close Minecraft and its launcher, open
Exilecraft and select the matching installation. In Minecraft select **Multiplayer →
Exilecraft → Join Server**. This adds a saved server, never an automatic connection.
The launcher checks the current managed instance on startup, install and play.
Players can rename or remove the entry. Their choice carries forward with copied
settings. If the server was hidden by Direct Connection, it becomes visible.
Other profiles are left alone. If a server list needs editing, the original is
saved as a .servers-before-*.dat file in the instance folder. A malformed,
linked or oversized list is left untouched. Close the game and retry after repair.

## Play

1. Open Prism or the Minecraft Launcher once and sign in. For the official launcher, run Java Edition 1.21.1 once. Close Minecraft and its launcher before installing. The pack uses Java 21 with an 8 GiB heap by default in Standard mode. Allow at least 16 GB of system memory and enough free disk for both versions and the worlds you copy.
2. Open **Exilecraft** or run `java -jar Exilecraft.jar` on Linux. A local preview without bundled access can open an adjacent release.json. **Release…** also accepts a trusted private HTTPS release.json URL or a local .mrpack.
3. Choose **Install Exilecraft**. The detected launcher appears in the first selector. **Locate…** accepts a custom data folder containing prismlauncher.cfg or launcher_profiles.json. Prism manages its own loader. If required, the official launcher path offers a verified NeoForge 21.1.267 client installation. Official launcher profiles are backed up before editing.
4. **Play** opens the selected Prism instance. **Open Minecraft** opens the official launcher, where you select the named Exilecraft installation and press Play. Accounts, licensing and sign-in stay in Minecraft or Prism. Neither the CurseForge app nor a CurseForge API key is required.

On startup Exilecraft checks the last installed channel. **Check** refreshes it. **Update** creates a separate instance and copies saves, settings, screenshots, server lists, map data and additional resource and shader packs from the selected build. Uncheck **Keep saves** to start clean. To migrate an existing unmanaged instance, use **Import saves…** or **From folder…** and choose its game folder. Linked player files stop migration. New pack configs take precedence. Old mods, backups, server secrets and custom configs remain with the original. File reuse from existing profiles requires a matching SHA-512 and never imports worlds automatically from unrelated instances.

To roll back, select the earlier version. It still has its own worlds as they were when you updated. Progress does not move backwards. Never open an upgraded save in an older pack without a separate backup. **Files** opens the selected game directory. Each build uses its own folder under Prism's instance directory or Minecraft's exilecraft folder. After a successful new install the launcher keeps the new build, the previous active build, the selected migration source and your **Mark good** rollback ready to play. Put a file named `.keep` next to an instance’s `.exilecraft-release.json` to keep another one. Legacy standalone imports without a delivery manifest and custom Minecraft profiles stay in place.

Older managed builds move to `.exilecraft-offloaded` in that same directory. The launcher removes only duplicate mod JARs verified against the new build. It preserves each world's original progress, settings, screenshots, extra files and unique JARs. Select a **↓** version and click **Restore** with Minecraft and its launcher closed. The launcher checks shared JARs against their recorded SHA-256 hashes and copies them back before exposing the instance to Minecraft or Prism. Keep the whole instances folder together when backing it up. Manually removing newer builds or replacing their mods can remove the last local copy of a shared JAR.

**Diagnostics → Record & play** records one game locally on supported builds. On the official launcher, press Play on the same installation within 15 minutes. Prism starts it directly. Leave the reports folder open. Join the server, move around for a minute and, if possible, disconnect and rejoin. Quit the game and send the newest `Exilecraft-….jsonl.gz` file as-is to the person helping you. If the game crashes, send that same file if present. **Diagnostics → Open reports** reopens the folder for the selected instance. [What gets recorded](../docs/play-capture.md)

**Diagnostics → Log settings** shows whether automatic error reporting is active. Automatic reporting requires the separately provisioned [private receiver](receiver/README.md). Players can disable it there. The release channel cannot change the upload destination. No endpoint or credentials are distributed with the preview.

### Computer memory

On builds that include the memory selector, leave **Memory** on **Auto**. Exilecraft checks the computer's total system RAM before starting Minecraft. Video memory is separate.

| Selection | Supported pack | Earlier pack |
|---|---|---|
| Auto, up to 8 GiB system RAM | 8 GB PC · Experimental | Standard |
| Auto, more than 8 GiB | Standard | Standard |
| 8 GB PC · Experimental | 4 GiB maximum Java heap and compact graphics | Standard |
| Standard | 8 GiB maximum Java heap | Standard |

Compact (including Auto on a low-memory PC) moves the pack’s verified Distant Horizons JAR out of the mods folder before launch. Standard puts it back. Both modes share the same install, worlds, terrain data and mod settings. A modified JAR or conflicting copy stops the switch and stays untouched. Use Exilecraft to switch back before starting Minecraft directly.

Use **RAM · JAVA HEAP** to set the heap separately from graphics. The slider saves when you release it and applies on the next install or launch. It starts at 4 GiB and stops at 32 GiB or 2 GiB below detected whole GiB of system memory, whichever comes first. If memory detection fails, the slider stops at 8 GiB. **↺** restores the profile default in the table. Custom Java settings still take priority. Unsupported packs use the Standard default when Compact is requested.

If the reading is unavailable and the slider is at its default, Auto keeps existing settings. New profiles default to Standard. The Java heap is one part of the game's total memory use. **8 GB PC** is an experimental multiplayer setting. [Validation and limits](../docs/performance.md#multiplayer-on-an-8-gb-computer) cover the hardware check.

Close the game and its launcher before changing modes. Open **Exilecraft**, select the build, then choose **Open Minecraft** and select the same named installation before **Play**, or choose **Play** for Prism. You can return to **Standard** the same way. No pack download or new world is necessary.

Exilecraft updates only its own generated memory settings. Custom Java arguments or Prism memory settings take priority. With **Keep saves**, a new version carries those custom settings from the selected managed installation. An imported external directory supplies player files only. Review old overrides in the selected profile if you expected a different memory limit.

## Prepare a private release

Use JDK 21+, Python 3.11+ and the existing pack build tooling. Run from the repository root. The pack exporter bundles pack-only jars, including the Tide fork, and host-only files in the server layer. The player client reads required Modrinth files and client overrides. The publisher must check permissions for any bundled third-party files.

```sh
python3 launcher/build.py --test
python3 launcher/build.py --https
python3 launcher/build.py --pack dist/Exilecraft-BC27-0.1.0.mrpack --label 'BC27 preview 1'
dist/launcher/Exilecraft.command --detect
```

Use the full archive from `pack/tools/export.sh` for the pack argument. The build tool packages the repository's Dusk palette, title artwork, and checksum-pinned Gson 2.11.0 from the local cache or Maven Central. `--https` additionally needs OpenSSL, keytool and permission to bind a temporary loopback socket. For a full install test add `--smoke path/to/pack.mrpack --reuse path/to/game`. It builds a temporary launcher profile that points at the game's mod cache, verifies the client files in an isolated install, then removes the test directories. No Gradle builds or game boots are performed by the launcher tests.

Give each changed pack a new version in pack/pack.toml before exporting. The launcher reads the export’s versionId (for example 0.1.0-alpha.2). An optional label can describe the release. Checksums still identify the exact files, installation folders and rollback targets.

The deliverable is dist/launcher. Keep the JAR and start scripts together. For automatic pack checks, copy the immutable versioned archive to a trusted shared folder or private HTTPS directory and replace release.json last. The archive is resolved beside that file. No hosting is provisioned by the build. Use a trusted private channel because a hash protects integrity only relative to its manifest. Do not embed credentials in URLs. Pass a feed URL as the first argument to override the saved choice. Query-bearing URLs are not saved. Launcher binary updates require a new JAR. A Minecraft or NeoForge version change also requires updating Target, the verified installer digest and compatibility checks.

`MINECRAFT_HOME` and `PRISMLAUNCHER_HOME` add data folders to discovery. Use `java -jar Exilecraft.jar --detect` to inspect local targets without writing them. A nonstandard official data root must match the launcher you open. If the launcher command is unavailable, open your platform launcher manually. Signed-in acceptance is tracked in [#3703](https://github.com/cybersicilian/exilecraft/issues/3703).
