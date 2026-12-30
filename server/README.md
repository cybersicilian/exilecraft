# Exilecraft server

The [Linux VPS setup](#install-on-a-linux-vps) uses SSH for release delivery and private access.
The Linux supervisor follows the [launcher](../launcher/README.md) full-pack channel.
It starts one Java 21 NeoForge server at a time. No Gradle checkout, client launcher,
RCON password, public game port or scheduled agent is required on the host.

## What gets updated

Every 15 minutes the running service checks a trusted `release.json` and stages a changed
SHA-256 in a fresh directory. It checks the archive, verifies required Modrinth downloads
by size and SHA-512, reuses matching local files, and applies shared then server overrides.
It needs the complete Exilecraft or Exilecraft • Private Alpha export for Minecraft
1.21.1 and NeoForge 21.1.267, including Exile Core, host-only Writer and the four core
data packs. Nightly .10 also supplies `house-of-boul`. Update the supervisor before staging that
export. It validates the pack metadata and city marker together and installs the release's packs
under `world/datapacks`. The previous world's managed packs stay in its backup. Other player
packs carry forward. Four-pack releases continue to open on the original archive.
New loaders, pack names or data pack layouts need review. Update the supervisor itself
separately. Never point this at a client-only Cloudflare channel or a server ZIP.

The loopback entry port must be idle for five minutes. A pending connection, even a
server-list ping, resets the timer. The supervisor reconfirms the channel, checks
`list`, closes admission and checks again. Missing or nonzero counts defer the switch.
After a confirmed save and clean exit it copies the old world's data into the staged
game. The old directory is the backup. The candidate must report Done and answer
two empty console probes 30 seconds apart before the service switches its state file
atomically and opens admission. After Done, NeoForge can still be preparing
dimensions. The first console probe allows 180 seconds for that work. The second
probe and all live player checks time out after 20 seconds. Allow several minutes
of empty-server downtime.

A failed trial quarantines that digest and restarts the old game. An interrupted trial
leaves the old selection intact. The supervisor remembers deployed digests so a stale
channel cannot downgrade a world. Labels and pack version strings need not increase.
Only publish world-compatible updates. Automated readiness cannot detect gameplay or
migration mistakes. A later crash restarts the selected game to protect player progress.

## Install on a Linux VPS

The selected target is Contabo Cloud VPS 8 in US West with 8 vCPUs, 24 GB RAM,
150 GB NVMe and daily provider backups. These are planning values. Verify the
delivered host before installation. Keep the pack's 8 GiB heap for the first run.
The remaining memory covers native allocations, the OS and file cache. Measure
tick times with actual players before changing the heap or player limit.

* Confirm SSH key access and the host key with the VPS owner. Use a non-root
  operator with sudo. Limit SSH ingress to trusted sources or a VPN. Keep both
  TCP 25565 and 25566 closed externally on IPv4 and IPv6, including the provider
  firewall. The host may have a public IP. Only loopback accepts game traffic.
* Allow outbound DNS and HTTPS for Modrinth, NeoForge, Maven dependencies,
  Mojang libraries and authentication, plus Ubuntu package repositories.
  No Google account, service key, web server or public download link is needed.
* Reserve disk for three full games (active, previous and candidate), the loader,
  approved uploads and logs. The advertised capacity is about 140 GiB before
  filesystem and OS space. Staging requires 14 GiB free and checks again for a
  world and configuration copy plus 1 GiB before migration. Monitor
  `df -h /var/lib/exilecraft /srv/exilecraft` and keep independent off-host backups.
  Never use a live world for initial acceptance.

### 1. Check the image and separate administrator access

Contabo may provide an initial root login. Verify the host key through a trusted
channel before connecting. Use that login only for bootstrap. On any provider,
inspect the actual system and available space first.

```sh
cat /etc/os-release
uname -m
nproc
free -h
df -h / /var /srv
ps -p 1 -o comm=
```

These commands target Ubuntu Server 24.04 LTS, Python 3.12, OpenJDK 21 and
systemd. The supervisor requires Python 3.11 or newer. If another Ubuntu version
is installed, check package availability with `apt-cache policy python3 openjdk-21-jre-headless`
and verify the installed versions and unit before proceeding. If PID 1 is not
systemd or the image lacks supported packages, use a supported image first.

If a named sudo operator already exists, skip account creation. Otherwise use
the initial root session to create a named administrator. Supply the operator's
own public key in the editor, never a private key. Use a unique password for
sudo. On a minimal image install the Ubuntu `sudo` package first if needed.

```sh
adduser packadmin
usermod -aG sudo packadmin
install -d -o packadmin -g packadmin -m 0700 /home/packadmin/.ssh
install -o packadmin -g packadmin -m 0600 /dev/null /home/packadmin/.ssh/authorized_keys
editor /home/packadmin/.ssh/authorized_keys
```

Keep the bootstrap session open until a second connection succeeds with
`ssh -o PasswordAuthentication=no packadmin@YOUR_VPS_HOST` and `sudo -v`.
Confirm recovery console access before tightening SSH login policy. Use the
named operator for releases and setup. Never run the supervisor as root.

### 2. Install the supervisor without starting a game

From the repository root on the trusted operator's machine, copy only the small
server kit. Set `VPS` to a verified SSH destination. Use the same account for
installation and future uploads. Replace `packadmin` if the image uses another login.

```bash
VPS=packadmin@YOUR_VPS_HOST
ssh "$VPS" 'install -d -m 0700 "$HOME/exilecraft-kit"'
scp server/{manage,release,runtime,storage}.py server/exilecraft.service "$VPS:exilecraft-kit/"
ssh "$VPS"
```

On the **fresh VPS**, run the following in Bash as that non-root operator. The
operator owns the release directory. Its setgid bit gives new files the game
group. Only the game account owns the private game state. For later supervisor
upgrades, stop when empty, replace the code and unit, verify and reload systemd.
Skip user creation and init when restoring an existing installation.

```bash
cd "$HOME/exilecraft-kit"
sudo apt-get update
sudo apt-get install --no-install-recommends python3 openjdk-21-jre-headless ca-certificates
python3 --version
java -version
systemctl --version
sudo useradd --system --user-group --home-dir /var/lib/exilecraft --shell /usr/sbin/nologin exilecraft
sudo install -d /opt/exilecraft /etc/exilecraft /srv/exilecraft
sudo install -d -o "$(id -un)" -g exilecraft -m 2750 /srv/exilecraft/releases
sudo install -d -o exilecraft -g exilecraft -m 0700 /var/lib/exilecraft
sudo install -m 0644 manage.py release.py runtime.py storage.py /opt/exilecraft/
sudo install -m 0644 exilecraft.service /etc/systemd/system/
sudo systemd-analyze verify /etc/systemd/system/exilecraft.service
sudo systemctl daemon-reload
sudo -u exilecraft python3 /opt/exilecraft/manage.py init
sudo -u exilecraft python3 /opt/exilecraft/manage.py status
```

Check that `java -version` reports 21. If multiple JREs are installed, select
Java 21 for the service before starting. Init requires an empty state directory
and writes `eula=false`. No service starts during these steps.

### 3. Deliver approved full releases over SSH

The default service reads `/srv/exilecraft/releases/release.json`. No environment
file is required. On an existing host check `/etc/exilecraft/channel` for a
previous override first. A trusted release operator must approve each full export.
The player-only Cloudflare channel lacks server files.

A game-only SSH key cannot publish updates. If no permanent release key was
authorized, use a separate administrator session to run the same receiver as the
mirror owner (for example, `sudo -u packadmin python3 /opt/exilecraft/manage.py
receive "$sha" < "$pack"` on the VPS with a locally staged archive). Compare
the digest with the one calculated on the operator's machine. The service polls
the local feed even when the administrator is disconnected.

For the initial pack and each subsequent approved release, run the following on
the **operator's machine** in Bash from the repo root. Use the same `VPS` as above.
The last command changes the private feed, so use it only for an approved release.

```bash
pack=/path/to/approved.mrpack
sha=$(python3 server/manage.py manifest "$pack" | python3 -c 'import json,sys; print(json.load(sys.stdin)["sha256"])') &&
  ssh -T "$VPS" "python3 /opt/exilecraft/manage.py receive $sha" < "$pack"
```

The receiver checks the streamed bytes against the supplied SHA-256, checks the
pack layout, installs an immutable digest-named archive and replaces the pointer
last. Interrupted uploads leave the last pointer in place. Compare the returned
hash to the approved digest. SSH authenticates the operator and host. A hash alone
doesn't identify the publisher. The service checks for changes automatically.
No restart is needed for later releases. Only trusted operators should have write
access to the mirror because it supplies executable code. Uploaded archives are
retained separately from the game generations. Monitor space and archive older
exports off-host before removing any unreferenced copies.

On the VPS, check the first delivery as the service user before enabling the unit.
The verification downloads dependencies into disposable storage without running
Java. Use a temporary directory on disk with sufficient space.

```bash
sudo -u exilecraft test -r /srv/exilecraft/releases/release.json
sudo -u exilecraft test ! -w /srv/exilecraft/releases
sudo -u exilecraft env TMPDIR=/var/lib/exilecraft python3 /opt/exilecraft/manage.py verify /srv/exilecraft/releases/release.json
```

### 4. Approve and start

**The service refuses to start until the operator accepts the EULA.** Read the
[Minecraft EULA](https://www.minecraft.net/eula). Only if you accept it yourself,
edit `/var/lib/exilecraft/eula.txt` to contain the single line `eula=true`.
The supervisor copies this operator decision to each game. No release can supply it.

```sh
sudo systemctl enable --now exilecraft
sudo journalctl -fu exilecraft
```

Wait for `Serving` and the expected digest. On first run the supervisor installs the
pinned NeoForge runtime and creates a fresh world with an empty allowlist. For the
following admin commands run in Bash on the VPS.

```sh
exileadmin() { sudo -u exilecraft python3 /opt/exilecraft/manage.py "$@"; }
exileadmin status
sudo systemctl stop exilecraft
game=$(exileadmin where)
sudoedit "$game/whitelist.json"
sudo systemctl start exilecraft
```

Use a JSON array of objects with each approved player's actual online UUID and
`name`, for example `[{"uuid":"<hyphenated UUID>","name":"<Minecraft name>"}]`.
Keep ops empty unless specifically authorized. Edit the active game's settings only
while stopped. Defaults are eight players, view distance eight, simulation distance
six and survival. The supervisor reserves the loopback bind, game port, online
authentication, enforced allowlist, world name, command blocks, query, RCON and
e4mc host configuration. Both e4mc hosting modes are disabled at every boot.

## Private simulation on the Seattle server

The Seattle JVM talks to SpacetimeDB 2.4.1 on loopback port 3198. The game
names its database in `config/exile_core-sim.toml`. An empty URL or name turns
off the simulation. Avoid running `/exile sim setup` on a blank configuration.
It defaults to a new Maincloud database. Use `/exile sim` for status only.

The initial Seattle world already had local settlements and records. It had
no database identity or realm ledger. Commons sends its own snapshot on
first connection. RealmHistory leaves existing worlds' histories alone.
The player save, calendar and chronicle remain part of the Minecraft world.

### Operations and recovery

* Check `systemctl status exile-spacetime exilecraft`, the loopback-only listener
  with `ss -lnt 'sport = :3198'`, and `curl -fsS http://127.0.0.1:3198/v1/ping`.
  The game service waits for the database. The private unit runs from
  `/opt/exile-spacetime` as `exile-sim`. Keep its signing keys and data together
  in `/var/lib/exile-spacetime`. Keep the owner credential, gate and name in
  `/etc/exile-spacetime` readable only by root. Never publish them in a pack,
  paste tokens in logs or open a database port on the firewall.
* Before a paired backup, pause Nightly, check for zero players and pending
  connections, close the join socket and check again. Stop the game cleanly
  and confirm all dimensions saved, then stop the database. Preserve the
  selected generation including the whole world, `exile-sim.key`, configuration,
  supervisor state, database directory, owner directory and systemd units.
  Verify hashes and restore under a separate root. Keep backups private.
  Start the database first, check its contract and economy, then the game.
  Confirm the saved identity owns the same economy and that joins work before
  resuming updates. Keep an independent off-host backup.
* On a **managed** update, only the new generation's saved simulation home
  changes. The copied-save guard stays active for ordinary copies. Keep only
  one game writer. Verify the same token, town and resident identifiers before
  and after promotion. Recheck the bundled WASM against the deployed module
  when its contract changes. A pack update does not publish database code.
* A manual game rollback alone cannot rewind the database. Restore a verified
  matching pair with both services stopped. Stage separately, preserve the
  displaced pair, and check paths and ownership before activating. To return
  to pre-link operation use the complete unlinked generation and matching
  supervisor state from the stopped backup, with the simulation dependency
  removed. This loses later progress unless separately reconciled. Never pick
  a fresh ledger for an existing linked world or overwrite a live world.

## Paired Nightly and optional direct join

The current Contabo setup follows the [paired publisher](../launcher/delivery/README.md#pair-nightly-with-a-dedicated-server).
The private SSH mirror remains available for recovery. The remaining private setup
instructions describe the defaults. The public entry and account policy are independent.

* Set `FEED=https://YOUR-WORKER/v1/host/release.json` in /etc/exilecraft/channel.
  Install the publisher's **server-read.key only** as /etc/exilecraft/server-read.key,
  root-owned mode 0600. Install nightly.conf in /etc/systemd/system/exilecraft.service.d/.
  systemd supplies the credential to the supervisor. Verify the hash before switching.
  Remove this drop-in and the channel override to go back to the local feed.
* Direct join uses the supplied exilecraft-join@.socket and exilecraft-join@.service
  templates in /etc/systemd/system. After daemon-reload, enable and start
  `exilecraft-join@YOUR_PUBLIC_IPV4.socket` with the actual assigned IPv4 address.
  It forwards only TCP 25565 through the same admission gate. Keep 25566, query,
  RCON and UDP closed. Clients appear local to Java. Moderate by authenticated UUID.
  Disable and stop both the socket and its service to return to tunnels only.
* By default only allowlisted accounts can join. To admit every authenticated Java
  player, use a separate access.conf drop-in with a [Service] section and
  `Environment=EXILECRAFT_ACCESS=authenticated`. Anyone with a valid account and
  compatible pack can then alter the world. Preserve a clean backup before opening.
  Remove that setting to enforce the existing whitelist.json again. Apply service
  changes with daemon-reload and a clean restart when empty. Both modes force
  online-mode=true. Neither grants operator privileges.
* Check `systemctl is-enabled`, the Serving hash, game status over the real entry
  and the generated server.properties after each change. If a public server-list
  monitor repeatedly pings the gate it can defer updates. Use the service journal
  for ongoing checks. A pending switch waits for the quiet interval.

## Connect privately

Only forward **127.0.0.1 port 25565** through a trusted SSH tunnel or equivalent
private access layer. From a trusted player machine use the restricted SSH
login provided by the operator. Leave this session open while playing.

```sh
ssh -NT -o ExitOnForwardFailure=yes -L 127.0.0.1:25565:127.0.0.1:25565 PLAYER_LOGIN@YOUR_VPS_HOST
```

Join `127.0.0.1:25565` with the matching pack. On the VPS check
`sudo ss -ltnp | grep -E ':(25565|25566) '` after readiness. Both listeners must
be on 127.0.0.1 only. Test connections from outside the tunnel separately.

Keep backend port 25566 private even from player forwarding. Bypassing the gate
breaks admission control. Use a restricted forwarding account limited to port 25565
for players, never grant shell or cloud admin access merely to play. The proxy
makes clients appear local, so use authenticated player UUIDs for moderation.

For OpenSSH, give each player a separate key and forwarding-only account.
One option is a dedicated `exileplayers` group with the following block at the
end of `/etc/ssh/sshd_config`. Exclude administrators, the uploader and the game
account from this group. Keep a working admin session open, validate with
`sudo sshd -t` and review effective settings for a player before reloading SSH.

```text
Match Group exileplayers
    AuthenticationMethods publickey
    AllowTcpForwarding local
    PermitOpen 127.0.0.1:25565
    AllowStreamLocalForwarding no
    AllowAgentForwarding no
    X11Forwarding no
    PermitTunnel no
    MaxSessions 0
```

Confirm a player can forward the entry port, cannot forward the backend and
cannot start a shell. Keep Minecraft's allowlist enabled as a second check.

## Operate and recover

* `exileadmin pause` suspends automatic changes. `exileadmin resume` resumes polling.
  To tune the defaults use `--interval 900 --quiet 300` in ExecStart, in seconds.
  A stop or manual restart can disconnect players. Schedule it when empty.
* World data, allowlist, bans, ops, custom data packs and edited config files carry
  forward. Untouched pack defaults follow the publisher. The four managed data
  packs, mods, loader, generated caches, e4mc settings and logs are per generation.
  Keep custom mods in the release. Review configuration differences after upgrades.
* `exileadmin status` lists selections and rejected hashes. Inspect
  `journalctl -u exilecraft` for failures. An unconfirmed save pauses updates. Check disk and world
  health before resuming. A bad download retries without stopping the game.
  A different digest can replace a failed trial. After fixing the underlying cause,
  stop the unit and use `exileadmin retry` to clear all trial rejections.
* For a manual rollback, stop the unit and back up the whole state directory first.
  `exileadmin rollback` swaps active and previous and pauses updates. Start the unit
  again and verify the world. This restores the old save, including its old allowlist
  and ops. Review access before reconnecting. Later progress remains in the other
  generation until a new promotion. Repeat the swap to undo it. Resume when ready.
* Only the selected and previous copies survive cleanup. Never put other files in
  managed generation directories as a backup. Maintain separate protected off-disk
  backups of the stopped state directory and test restores on an isolated host.
  The local rollback copy cannot protect against disk loss. Confirm that the
  selected daily provider backups are enabled, that they cover the data disk,
  and how long they are retained. A running VM snapshot can capture an in-progress
  save. Keep a separate clean stopped backup and restore it on a disposable host
  before inviting players. Never restore over a live world.

## Alternate release feeds

The SSH workflow above needs no cloud credentials on the game server. Other
operators can instead use `launcher/build.py` or `manage.py manifest` to generate
the same pointer. Put the complete named archive beside the pointer first and
replace `release.json` last. Set a single `FEED=...` line in a root-managed
`/etc/exilecraft/channel`. A new source takes effect after a service restart when
the server is empty. Use one of the following options.

* An absolute local path readable by the service, such as `/srv/releases/release.json`.
* Private HTTPS without redirects, credentials in the URL or query strings.
  For bearer authentication set a root:exilecraft 0640 token file and use
  `sudo systemctl edit exilecraft` with the override below. The token is sent
  only to the channel. Use the same token-file argument with `verify`.
* On Compute Engine, `gs://BUCKET/approved/release.json` works with the Google
  Cloud CLI, GNU timeout and a read-only VM identity limited to release objects.
  Use simple object names without spaces, query strings or wildcards. This option
  is independent of the OVH setup.

```ini
[Service]
ExecStart=
ExecStart=/usr/bin/python3 -Bu /opt/exilecraft/manage.py run ${FEED} --token-file /etc/exilecraft/read-token
```

Remove the bearer override before switching back to SSH or Cloud Storage.

## Validation

Run `python3 -B -m unittest discover -s server -v` from the repository root. Tests use
temporary state, a console simulator and loopback sockets. On the shared Mac all
real game launches must pass the repository game slot. Follow
[#3707](https://github.com/cybersicilian/exilecraft/issues/3707) for authorized
Linux service, two-release world migration, signed-in join and recovery acceptance.

## Public World Almanac

The [World page](https://mc.iancaltabiano.com/world) and `/world/snapshot.json` are public on the existing Exilecraft website. A separate, read-only game service sends one projection every two minutes over outbound HTTPS. The page shows the last successful check and marks old reports stale after six minutes. It uses the JVM's loopback status port for the player count so ordinary web visits never reset the admission gate's quiet timer. A game save can lag behind the player count.

* The active generation comes from state.json on each pass. The service skips a report if the generation changes during a read. It never edits a save or asks the game to load a chunk.
* The calendar uses Reckonings.FALL. Place names require a matching first in Discoveries. Day numbers come from the overworld clock. The Chronicle uses dated events known in at least one active or sleeping character's Annals. Only event kinds with a public description in world_page.py appear. Personal notes, guesses, raw arguments, seeds, account UUIDs, character IDs and individual statistics stay out of the feed. The live map lists online players as described below. A new kind needs a reviewed description.
* Counts for mining, crafting and creatures defeated combine saved vanilla statistics. Distance sums walking, sprinting, crouching, swimming, boating and riding horses. Visible lists are bounded to 250 places, 250 history entries and 500 finds. The newest snapshot replaces the previous object in private R2.

<a id="overworld-map"></a>

### World Almanac Layers

The [map](https://mc.iancaltabiano.com/world#atlas) combines all characters’ exploration within each [globe layer](../docs/globe.md#the-layers). Step up or down through the Aether, Welkin, Overworld, Hive, Undergarden, Nether and Core. The layer menu also opens the Otherside, a parallel world. The initial view fits each map. After panning, zooming or choosing a place, switching layers keeps the same geographic centre using the layer’s scale. Home fits the selected layer. Drag or use the arrow keys to pan, and pinch, scroll or use +/− to zoom.

Select a place in Discoveries to open its layer and centre its marker. Positions are public only for listed discoveries with a matching found record. A region centre can be in fog. Charts, rumours and place names never reveal terrain. Finding a location on one layer reveals nothing at the same coordinates on another.

Choose **Layers** below the map to switch dimensions or highlight water, woodland, settlements, trade routes or political control. **Survey** returns to the ordinary terrain colours and shows all groups. Select the eye to hide or reveal a group, drag its slider to adjust opacity, use **Solo** twice to isolate and restore, or use **Fit** to frame its features. Picking a hidden discovery reveals its group.

Choose **Inspect** and tap a point or pin to read its coordinates, surveyed surface, territory and nearest visible features. **Add to Route** starts or extends a plan at that point. In **Route**, tap the map or pins to add stops, or focus the map and press Enter to use the centre. Use **Undo** to reverse an edit, including **Clear**. Escape closes the tool.

**Prefer Roads** favours surveyed paths, paved blocks and open land routes, with extra effort for climbs, woodland and rough ground. **Shortest Walk** minimises horizontal distance over the same walkable ground. Both avoid water, lava, unexplored cells, known low ceilings and height changes greater than one block. The plan shows the distance along each leg, the direction to the next stop and the share on roads and trails. **Fit** includes detours. A missing crossing leaves a gap. Move a stop onto surveyed ground or add a closer stop if the search reaches its limit.

The planner runs in the browser. It uses the mapped surface, so a roof or canopy can obscure a path. On paper maps and older surveys the shading can suggest relief, but exact steps and overhead clearance are unknown. These legs are marked as estimates. Distances are in map blocks and do not include vertical travel.

Layer settings and up to 100 route stops per dimension stay in this browser. To save a personal location, centre the map and select the pin with a plus. Name it in the strip above the map. Select a star to rename or remove it. Up to 100 marks stay in this browser across refreshes and server updates. Clearing site data removes these settings, plans and marks.

* Select a name or marker in Players to open the Player Profile and follow that player across layers. Pan to stop following. The profile shows the account name, character name, species, class, level, dimension, block X and Z and UTC observation time when available. The portrait uses the Minecraft account skin, with an initial as fallback. Custom character looks can differ from the account skin.
* Live positions come from the authenticated dedicated server every 20 ticks when a player moves. The map checks for updates once a second while occupied and every three seconds while empty. Offline players, spectators, fake players and players outside the eight layers have no marker. Turning off Players hides the overlay in this browser. A marker in fog reveals no terrain. Sleeping slots, inventory, account IDs and altitude stay private. Past surveys omit players.
* Until the first live frame, Last saved uses the latest save and a matching active character. The exporter reconciles logins and disconnects in latest.log with the JVM count. A rotated log, count mismatch or old save can leave players unplaced. Markers disappear on the next report after logout, after six minutes without a report or when the save is ten minutes old.
* Realms shows saved capital locations, seat banners in their two heraldic colours, boundary stones and toll posts. Regions shows discovery centres with the recommended levels when recorded. On the Overworld, a solid gold line marks a change of ruling house, including the frontier with unheld land. Dashed blue lines separate regions. When both switches are on, gold takes precedence along shared edges. Turn off Realms to see all regional outlines in blue. A recorded banner may have been taken down since it was hung.
* Realms shades explored Overworld territory with the ruling house’s banner colour. Hover to see the realm, shield, ruling house and region. Click or tap a block to open the realm panel. With the map focused, Enter opens the centre and Escape closes the details. Realms and Regions switch their details independently. Unclaimed land has no tint. Where simulation records are missing, a discovered region can still show with unknown rule. Player houses use the label “Player house” to keep personal names private.
* On the Overworld, use the slider below the map or step between recorded surveys with the arrows. Live returns to the latest report. Open a realm before moving the slider to follow the same block through time. Past views use that survey’s explored chunk terrain, borders, rulers and wars. Live pins and bound-map sheets are hidden there. Toggle gold hatching to locate explored war objectives. The date above the slider applies to the map and its realm panel. The page banner and Chronicle describe the latest report.
* Choose a timeline marker to pause playback and jump to the first survey showing a war starting or ending, a ruler changing or territory changing hands. The badge counts simultaneous changes. A cluster opens a list of dates. Events opens the full index. Each survey lists up to two examples per kind and counts any others. Escape closes the list.
* The Worker compares new public surveys within one world. It matches visible columns in the same named region and checks continuing titles for succession. It counts a war once across reports when a principal house has profiles in both surveys. Public names can coincide, and changes between polls or outside explored land may be missed. Earlier surveys without event summaries remain available by date. Check with `node test_map_events.mjs` in launcher/delivery.
* Press Play at Live to start with the oldest survey, or choose a date and press Play to continue from there. At 1× each survey stays on screen for two seconds. The other speeds are 0.5×, 2× and 4×. Elapsed game time between surveys varies. The next survey loads ahead and a slow connection can extend the interval. Pause holds the current view. Playback stops at Live, on manual navigation, on changing dimension or when the tab is hidden. Check with `node test_map_playback.mjs` in launcher/delivery.
* History begins with the first recorded territory survey. The slider enables once another dated view is available. The Worker keeps up to 128 surveys when the observed territory, borders or season change. It can miss events between completed saves or polls. Earlier Chronicle lines cannot supply exact territory maps. Each stop replays a complete recorded view without interpolating missing dates.
* Deploy with `atlas_style.mjs`, `map_players.mjs`, `territory.mjs` and `map_history.mjs` in the Worker module list. The exporter keeps a random continuity token in `$STATE_DIRECTORY/atlas-series.json` and sends it only as a private upload header. A normal managed promotion copies the world and retains the token. Replacement or rollback starts a fresh index. The public `timeline` in `/world/snapshot.json` lists dates and opaque survey IDs. `/world/map.json?id=…` only serves entries in the current index. R2 uses 129 rotating slots under `world/atlas/` including a spare for publication. Old slots become inaccessible when their entry expires. Verify by stepping from a later survey back to an earlier ruler, then returning to Live.
* The panel follows the selected block through report refreshes. It shows the independent title’s ruler, age, legitimacy, region count, ruling house, founding year and living membership. Direct vassal titles exclude vacant titles and land held personally by the ruler. Current wars include those joined as an ally. Each shows both principals, the selected house’s role, cause, objective when known, score leader and elapsed seasons. Realm profiles omit player names.
* Select a ruler to distinguish personal holdings from territory governed through vassals. Select the ruling house to see land under all its members’ titles, or a direct vassal for the land under that title alone. Select a war to show attacking and defending houses with their allies. Stripes distinguish defenders and gold hatching marks the objective. For nested titles, the nearest participating holder determines the side. Back to realm or Escape restores the previous view and panel position.
* The game links holdings by identity. The exporter remaps these references to zero-based indices in the visible area table, keeping even same-named regions distinct. No extra terrain is revealed. After the first new survey and save, verify `atlas.territory.profiles[].governed`, compare a direct vassal with its liege and check a war after peace. Older profiles retain their overview until the next report with links.
* Legends saves one profile per surveyed sovereign title. The exporter retains only profiles referenced by visible columns. The optional fifth area value indexes `atlas.territory.profiles` from zero. Earlier saves show basic details until a new survey saves. Each profile allows up to 256 vassal titles and 256 wars within a shared 350000-byte profile budget. Omitted profiles mark the report limited. Verify by opening a realm after a save and checking the same block again after succession or peace.
* `atlas.territory` contains a table of up to 1024 visible areas and up to 32768 runs grouped by tile. Each run starts at the column encoded in its low byte. The upper bits give a one-based area number, with zero for a gap. The shield packs field and charge dyes in the low and high nibbles, then the Arms division in the next byte. The Worker upload limit is 3.6 MB. Deploy with territory.mjs included, then check an interior block and both sides of a frontier after a save. A change of sovereign should update the title, banner and tint together.
* Wilderness and Legends supply `data/exile_legends_atlas_borders.dat`. On world start Legends rebuilds the survey from saved visits, including older Overworld visits. It traces the exact north and west edges of each block with `Regions.keyAt` in batches of 32 chunks on the existing geography pool. Every five seconds of play it checks for changed visits and a new `RealmTrade` index. Ownership follows `Index.realmHouse` up to the independent holding. Without simulation records the geographic outlines still work.
* The exporter clips lines to adjacent visible columns on both sides, within the 4096-chunk report limit. Ink from a bound map alone never authorizes a border. `atlas.borders` holds up to 32768 edges grouped by terrain tile index. The low eight bits select a column in row-major order. Bit 8 selects the north edge instead of the west one and bit 9 denotes a realm frontier. Regional keys stay local to the save and exporter. House IDs and banner seeds stay in the game. Older reports and areas with no crossings omit the field. To verify a deployment, explore both sides of a known border, allow the survey and a world save to finish, then check the next snapshot and both switches. A transfer within one house keeps the political line unchanged.
* Invasions marks the town chunk of a heralded assault, active invasion or siege in the last save. An alert never gives the machine target, route or troop positions. Only already rendered, inked chunk columns authorize these extra symbols. The report carries at most 256, with warnings first. The Worker checks kinds, fields, dimensions and matching terrain before accepting the report.
* On .8, Discoveries uses DimensionBorders.onGlobe for the listed discs that follow the Overworld. It keeps the .7 Overworld array in `visited` and stores each other dimension’s packed chunks and ceiling flag in `visitedLayers`. A change of dimension, centre or effective distance merges each eligible player’s inner ChunkTrackingView. Minecraft caps each client request at the server limit. Spectators, fake players and the preload ring are excluded. No names or timestamps accompany the cells.
* The exporter reads only evidenced Anvil chunks from fixed save paths. On open maps it shades the surface. In roofed dimensions it passes through the roof and draws the floor of the highest opening, leaving solid columns blank. The web snapshot keeps Overworld tiles and pins at the root of `atlas`. Optional `atlas.layers` holds each other map by dimension ID. When adding a globe layer, check the path in world_atlas.py and the name, order and scale in atlas.mjs against rings/dimensions.json.
* Older packs without this log do not save client view distance. Use only the two-chunk minimum guaranteed by Minecraft 1.21.1, a 5×5 inner view around each saved centre. Keep just those centres in generation-specific private systemd state. Expanding already visible cells would progressively leak terrain. The exporter samples active and sleeping character saves and the prior vanilla player save. Short trips between saves can be missed. Past travel without evidence stays hidden.
* Only inked pixels on sheets bound in character atlases and matching the dimension, centre and scale contribute. Blank pixels stay transparent. Maps take turns within a shared limit of 48 sheets and 4096 chunks across the 250 listed discoveries. A note appears when terrain is capped. The browser gets the masked result, even through the JSON route.

The optional `walk` rows pair a surveyed chunk index with one character per column for west and north height changes, path surfaces and low clearance. A single `A` means every flag is clear. The exporter adds rows within the snapshot budget after terrain and trade. Exact heights stay on the server. Deploy the matching Worker with `/world/routing.js` before enabling this exporter. The Worker also accepts older snapshots without these rows.

Run `python3 -B -m unittest test_world_page test_world_atlas test_world_walk` here and `python3 -B test_world.py` in launcher/delivery with its local test dependencies. Deploy the existing Worker with the pinned personal owner. Its separate world-write.key grants PUT access only to `/v1/world/snapshot`, `/v1/world/players` and `/v1/world/caravans`. Copy that key privately to /etc/exilecraft/world-write.key (root, mode 0600). Install world_page.py, world_atlas.py, world_economy.py, world_traffic.py and ../tools/structures/templates.py in /opt/exilecraft/world, root-owned and readable by exilecraft. Install exilecraft-world.service under /etc/systemd/system, daemon-reload and enable --now exilecraft-world. For an upgrade, deploy the Worker first and restart only exilecraft-world after installing the files and reloading systemd. Check the service journal and the public JSON and HTML after the next save. Never upload a test snapshot to production. To stop refreshes, disable --now exilecraft-world. The last report remains public until the Worker route is removed or its stored world/current.json is deleted.

### Economy Explorer

The public website links to `/economy`. Select a good to compare prices across markets. Open a trend for seven game days of prices. Prices and changes use the in-game bead denominations. Choose **Trade Routes** for a schematic of the reported links. Numbers identify markets within this report. Select a node to filter by market. Expand a connection for per-good price differences and recorded cargo. Direction in a price comparison runs from lower to higher. This does not predict profit. Daily shipments cover local trade only. Database caravans are absent from Commons’ lastHaul. Market boards update at dawn, while the page checks for a new report every two minutes. A market day behind the world day means the board is older. Shop offers can vary.

* The existing exporter reads Commons’ version 1 `world/exile/economy.json` and up to the last 2 MiB of `economy-history.jsonl`. Missing days are gaps. No database connection is needed. Never upload the files themselves. A missing or unreadable export leaves the world page working.
* Only markets whose centre is visible in a full-resolution atlas chunk qualify. A row references a public layer and tile, plus an optional matching village discovery within 96 blocks on that layer. The website uses the linked village or a village pinned in that chunk. Otherwise it shows a nearby named feature within 96 blocks on the same layer, then the layer and chunk centre. Duplicate names include the chunk centre. One board per chunk, up to 128 markets and 2,048 quotes. Include at most 512 same-layer links and 1,024 recorded shipments between listed boards. The schematic shows endpoints only. No settlement IDs, purses, people, treasuries or precise hall coordinates. The Worker checks the public shape before storage. Older snapshots show a waiting message.
* Run `python3 -B -m unittest test_world_economy test_world_page test_world_atlas` in server and `python3 -B test_world.py` in launcher/delivery. The latter checks the four PNGs against Commons’ item textures. Keep the embedded glyphs in economy.mjs in sync with the game.
* With #3798 deploy the matching Worker first, then install **world_economy.py** and **world_traffic.py** beside world_page.py with the other exporter files above. Restart only the exporter for saved market boards and paths. After dawn check a visible market, bead counts, history, trade links, gaps and the absence of hidden markets at `/economy` and `/world/snapshot.json`. Roll back the exporter before reverting the Worker, so old validation never rejects a new field.

### Trade Routes and Caravans

On `/world`, **Trade** shows saved paths on the current map. Pick a route to fit it on screen or select a wagon to highlight its journey. The arrow points along the current leg of the journey. The icon and amount show the cargo remaining after losses. Hover, focus or select the wagon for the name. The caravan menu lists the origin, destination and whole items available from fractional loads. For example, 10 units shipped with 15% loss leave 8.5 trade units. The cart can offer 8 whole items. If none are taken, the market receives all 8.5 units. The towns settle payment in whole beads at dispatch. **Prices** opens the comparisons. In **Economy Explorer**, expand a mapped trade route and choose **View on World Map** to go straight to it.

* The exporter joins open market links with the saved waypoints in `exile_commons_settlements.dat` on the host. Both markets must already be public on the same layer. Only continuous visible sections reach the map. Missing paths stay off the map. The Worker rechecks each crossed cell against full-resolution terrain. Limits are 1,024 sections and 12,000 points.
* With the Live Map opt-in below, Commons writes private `game/logs/exilecraft-caravans.json` observations every two seconds in transit or six seconds at rest. Keep this file on the host. Progress uses the game clock and the same departure and arrival times as the carter. Cargo reflects the latest economy database round. Local daily shipments have no live positions. After 65 seconds without a database read, the feed reports offline.
* The exporter posts up to 128 visible loads with temporary tags, visible section indices, direction and progress. No database keys or settlement UUIDs leave the host. The browser interpolates only between recent observations on the same section. Positions expire after 12 seconds. A changed survey requires the next matching map refresh. Check the exporter with `python3 -B -m unittest discover -p 'test_world*.py'` and the Worker with the command above.
* For #3798 and #3737, pair the Worker and exporter upgrade with Commons at the planned pack restart. Include `LiveCaravanMapTest` in the pack checks. After dawn, compare a cart with the game on a bend, inspect its load, confirm the gap at unexplored terrain and verify it disappears on arrival. Test with the link down and check that the saved paths remain. Revert the exporter before the Worker.

### Live Player Positions

Keep the saved map running until the next paired pack and planned restart (#3798, #3737). The terrain and Chronicle still refresh every two minutes.

1. Run the tests above and Wilderness’s `LivePlayerMapTest`. At release, deploy the matching Worker first and upgrade the read-only exporter as above. Before the planned service restart, merge `Environment=EXILECRAFT_LIVE_MAP=1` from nightly.conf into the existing game service drop-in under `[Service]`. Preserve the active feed and other settings. Reload systemd. The supervisor must inherit the flag when it starts the updated Wilderness jar.
2. Verify the active generation’s `game/logs/exilecraft-players.json` and the exporter journal. The game replaces one file asynchronously when public data changes, with a heartbeat every five seconds while occupied or 45 seconds while empty. No game-side network access or credentials are needed. The exporter checks every 250 ms and uploads only fresh, allowlisted fields from the active generation. The Worker replaces one private R2 object, `world/players.json`, independently of terrain and survey history.
3. Check `/world/players` and the map with a connected account. Move several blocks before a save, cross layers, pan, and log out. Check the profile and exact X/Z against the game. Confirm `observed` advances while `saved` stays fixed in `/world/snapshot.json`. A stalled feed clears occupied markers after 12 seconds. An empty status expires after 90 seconds. Older saves cannot revive a stale marker.
4. To revert to saved positions, restore the prior exporter and Worker together. Remove the opt-in from the game service for the next planned restart. The old Worker ignores the live object.

### Minecraft Website Sign-In

Join the server in Java Edition. Select **Website** in the pause menu. Your default browser opens the World Almanac signed in, with your marker selected when available. If another player is signed in, confirm the account switch. Browsers that cannot identify a direct launch ask for confirmation too.

For a manual link, type `/website` in chat. Open the private link and confirm your Minecraft name. Keep the link private. Requesting another invalidates the previous unused link. Open **Account** on the [player site](https://mc.iancaltabiano.com/world#account) to return. **Find Me** follows your latest public marker when available. **Sign Out** disconnects this browser. A browser stays signed in for seven days, including while you are away from the game.

Exile Core accepts the profile only from a connected player on the authenticated dedicated server. It sends the profile UUID and name to the fixed HTTPS issuer route on a background thread with redirects disabled. The host credential can attest any player, so only install it on a trusted server. Keep it outside the save, modpack, launcher, service environment values and logs. The command is absent without the systemd credential. Single-player and offline-mode servers cannot issue links.

The pause button creates a random 256-bit secret on the client. Only its digest crosses the optional website_request and website_ready channels. The authenticated host registers it with the Worker. The client opens the fixed site only after a matching acknowledgement within 12 seconds on the same connection and pause screen. Direct tickets expire after one minute. The manual command uses separate two-minute tickets. The browser removes the fragment and exchanges the ticket once for a secure, HTTP-only session cookie. Expiration is checked on access. New issuance prunes expired records. Use `websitePlayer` in `launcher/delivery/account.mjs` on the enabled host for private website features and key records by its verified UUID. The name only locates an already public map marker. Website sessions grant no pack access, operator rights, game admission or authority over a character. The anonymous map remains available.

#### Paired Activation

1. At [#3798](https://github.com/cybersicilian/exilecraft/issues/3798), use the updated operator kit with the pinned public host, launcher mode and Nightly server channel. Set `"website_sign_in": true` in private owner.json and deploy the Worker. This installs the D1 schema and creates a separate website-issuer.key alongside owner.json. Keep all other keys separate.
2. Transfer that file privately to `/etc/exilecraft/website-issuer.key` as root, mode 0600. Install [website.conf](website.conf) as `/etc/systemd/system/exilecraft.service.d/website.conf` alongside the existing Nightly drop-in. Run `systemctl daemon-reload` and use the scheduled game restart with matching Core. Do not restart for a website-only update.
3. For [#3814](https://github.com/cybersicilian/exilecraft/issues/3814), check two real players and separate browsers. Check that one click opens the default browser signed in with no chat step. Close the pause menu before a reply and verify the browser stays closed. Test a different signed-in account, manual links, marker focus, replay, expiry and sign-out across reloads. Check anonymous access separately. Run `python3 -B test_account.py`, `python3 -B test_world.py` and `python3 -B test_delivery.py` from launcher/delivery for local checks.
4. To disable, remove the opt-in and redeploy. Remove the drop-in at the next planned restart. To revoke all website access after a credential exposure, disable first, clear only the D1 website_access table, rotate the dedicated issuer key on both sides and repeat the checks.
