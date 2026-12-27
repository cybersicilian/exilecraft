# Private Exilecraft server

A Linux supervisor follows the [launcher](../launcher/README.md) full-pack channel.
It starts one Java 21 NeoForge server at a time. No Gradle checkout, client launcher,
RCON password, public game port or scheduled agent is required on the host.

## What gets updated

Every 15 minutes the running service checks a trusted `release.json` and stages a changed
SHA-256 in a fresh directory. It checks the archive, verifies required Modrinth downloads
by size and SHA-512, reuses matching local files, and applies shared then server overrides.
It needs the complete Exilecraft or Exilecraft • Private Alpha export for Minecraft
1.21.1 and NeoForge 21.1.267, including Exile Core, host-only Writer and the four pack
data packs. It puts these under `world/datapacks` like the dedicated boot script.
New loaders, pack names or data pack layouts need review. Update the supervisor itself
separately. Never point this at a client-only Cloudflare channel or a server ZIP.

The loopback entry port must be idle for five minutes. A pending connection, even a
server-list ping, resets the timer. The supervisor reconfirms the channel, checks
`list`, closes admission and checks again. Missing or nonzero counts defer the switch.
After a confirmed save and clean exit it copies the old world's data into the staged
game. The old directory is the backup. The candidate must report Done and answer
two empty console probes 30 seconds apart before the service switches its state file
atomically and opens admission. Allow several minutes of empty-server downtime.

A failed trial quarantines that digest and restarts the old game. An interrupted trial
leaves the old selection intact. The supervisor remembers deployed digests so a stale
channel cannot downgrade a world. Labels and pack version strings need not increase.
Only publish world-compatible updates. Automated readiness cannot detect gameplay or
migration mistakes. A later crash restarts the selected game to protect player progress.

## Prepare the private channel

Use the full immutable archive and adjacent pointer from `launcher/build.py` or produce
the same pointer for an already approved full export, including the named private alpha.
On the publishing machine, from the repo root, in a new private staging folder, run

```sh
pack=/path/to/approved.mrpack
out=$(mktemp -d)
python3 server/manage.py manifest "$pack" > "$out/release.json"
name=$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["file"])' "$out/release.json")
cp "$pack" "$out/$name"
python3 server/manage.py verify "$out/release.json"
```

Verify installs into a temporary directory without starting Java. Optionally append
`--reuse /path/to/game` to check existing jars before downloading missing ones.
Use the existing authorized publication process to put the immutable named pack
in the chosen directory first and replace `release.json` last. Repeat for future
approved builds. Only trusted publishers may write either object. A checksum
doesn't authenticate the publisher. The channel supplies executable code.

Choose one source for `FEED` on the VM.

* On Compute Engine, use `gs://BUCKET/approved/release.json` with the Google Cloud
  CLI and GNU timeout on PATH. Give the attached identity read-only access to just
  the release objects and a compatible VM access scope. Use simple object names
  without spaces, query strings or wildcards. Keep the bucket private. No JSON key
  file is needed. Avoid other privileges on the VM identity since mods run there.
* Use a root-managed local mirror such as `/srv/releases/release.json` readable by
  the service account, or a private HTTPS URL without redirects, credentials or query.
  For authenticated HTTPS add `--token-file /etc/exilecraft/read-token` after the
  feed in ExecStart via a systemd override. Protect the file as root:exilecraft 0640.
  The bearer token goes only to that channel, never to Modrinth or NeoForge.

## Install on Linux

Use Python 3.11+, Java 21, systemd and CA certificates. The heap is 8 GiB, so leave
native and OS headroom. Keep `/var/lib/exilecraft` on persistent storage. Budget for
three complete generations (active, previous and candidate including world growth),
logs and backups. Staging requires at least 14 GiB free and checks for another
state copy plus 1 GiB before shutdown. Monitor disk space. Provide outbound access
for the chosen feed, Modrinth CDN, NeoForge installer and its Maven dependencies,
Mojang libraries and authentication. Use a dedicated VM, no inbound game firewall
rule and no public IP. A private VM still needs outbound connectivity.

From the checkout root on a fresh host with the dependencies installed, run

```sh
sudo useradd --system --user-group --home-dir /var/lib/exilecraft --shell /usr/sbin/nologin exilecraft
sudo install -d /opt/exilecraft /etc/exilecraft
sudo install -o exilecraft -g exilecraft -m 0700 -d /var/lib/exilecraft
sudo install -m 0644 server/{manage,release,runtime,storage}.py /opt/exilecraft/
sudo install -m 0644 server/exilecraft.service /etc/systemd/system/
sudo -u exilecraft python3 /opt/exilecraft/manage.py init
sudoedit /etc/exilecraft/channel
```

Use Bash for the brace expansion. Set one line such as
`FEED=gs://YOUR-PRIVATE-BUCKET/approved/release.json`. Use an empty data directory
on a new host. Skip init when restoring an existing state directory. If using a
separate filesystem with lost+found, put the data directory below the mount point.

**The server starts with EULA approval absent.** Read the
[Minecraft EULA](https://www.minecraft.net/eula). Only if you accept it yourself,
edit `/var/lib/exilecraft/eula.txt` to contain the single line `eula=true`.
The supervisor copies this operator decision to each game. No release can supply it.

```sh
sudo systemd-analyze verify /etc/systemd/system/exilecraft.service
sudo systemctl daemon-reload
sudo systemctl enable --now exilecraft
sudo journalctl -fu exilecraft
```

Wait for `Serving` and the expected digest. On first run the supervisor installs the
pinned NeoForge runtime and creates a fresh world with an empty allowlist. For the
following admin commands run in Bash on the VM.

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

## Connect privately

Only forward **127.0.0.1 port 25565** through a trusted SSH tunnel or equivalent
private access layer. On a GCE setup with IAP SSH already authorized, an operator
can run the following locally, then join `localhost:25565` on the matching pack.

```sh
gcloud compute ssh VM_NAME --project PROJECT_ID --zone ZONE --tunnel-through-iap -- -N -L 127.0.0.1:25565:127.0.0.1:25565
```

Keep backend port 25566 private even from player forwarding. Bypassing the gate
breaks admission control. Use a restricted forwarding account limited to port 25565
for players, never grant shell or cloud admin access merely to play. The proxy
makes clients appear local, so use authenticated player UUIDs for moderation.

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
  The local rollback copy cannot protect against disk loss.

## Validation

Run `python3 -B -m unittest discover -s server -v` from the repository root. Tests use
temporary state, a console simulator and loopback sockets. On the shared Mac all
real game launches must pass the repository game slot. Follow
[#3707](https://github.com/cybersicilian/exilecraft/issues/3707) for authorized
Linux service, two-release world migration, signed-in join and recovery acceptance.
