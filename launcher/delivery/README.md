# Private Exilecraft releases

This is the operator kit. Run commands from this directory. Keep it separate from the player download. No production identity, secret, bucket or domain is bundled. The distributed JAR includes a copyable read-only key. Keep the player ZIP within the group. Never post the full local preview, mod archive, forks, operator folder or build URLs publicly.

## Owner setup

Only Ian Caltabiano's personal Gmail Cloudflare account is authorized. Never use TPD. Use Python 3.11+, requests 2.32+, Node 22+ and the pinned tools in package.json. Install with `npm install` and `python3 -m pip install 'requests>=2.32,<3'` in a virtual environment. Sign into Wrangler with the personal login. Verify the email and account ID against the personal Cloudflare dashboard. Use a private directory outside the checkout to keep owner.json and operator-secrets.json safe. Set OWNER to the absolute path to owner.json. Set the verified owner and choose the initial channel.

```json
{
  "email": "personal-address@gmail.com",
  "account_id": "personal Cloudflare account ID, 32 lowercase hex characters",
  "client": null,
  "mode": "launcher",
  "channel": "nightly"
}
```

The CLI checks the current login, authenticated email, exact account ID and personal account name before any live operation. Wrangler's account environment and generated configuration use the same pinned ID. The operator command fails closed on a wrong login or an unrecognized account name. It also refuses public R2 domains or a storage class other than Standard. Worker and database names are dedicated to this project. Start with a registered workers.dev subdomain and R2 enabled on the personal account. Verify billing before activation.

If OAuth omits the verification flag, the CLI also requires an unsuspended user and an accepted membership with that exact account name and ID. An explicit false verification flag always blocks deployment.

Before Microsoft registration, set `mode` to `"locked"` and `client` to JSON `null` for a publisher-only deployment. Sign-in and friend administration are disabled and no player configuration is generated. Set the real client ID and appropriate identity mode and redeploy to enable sign-in. Rebuild the player distribution with the resulting delivery.json.

## Distribute launcher access

The launcher mode authorizes possession. A copied JAR or extracted key works until rotation. There is no individual tracking, ownership check or per-person revocation for downloads. Normal game authentication remains with Minecraft or Prism. The Worker refuses management and identity endpoints for launcher users. Channel, file, batch and manifest reads require the shared key. The private bucket and publishing keys stay separate.

Use an existing published channel. For a new installation deploy in locked mode and publish the first build before choosing launcher mode. From the repository root, with OWNER set to the private owner.json, run

```sh
python3 -B launcher/delivery/cloud.py --owner "$OWNER" deploy
python3 -B launcher/build.py --out dist/player --launcher-access "$(dirname "$OWNER")/launcher-access.json"
java -jar dist/player/Exilecraft.jar --check
```

Use the player ZIP for signed updates and portable installs. Distribute the native download page below for Mac and Windows. Do not put the operator directory in the ZIP. To invalidate all copies, move launcher-read.key to an operator-only backup, deploy again, rebuild and distribute a fresh JAR. To suspend all downloads immediately deploy locked mode. Downloaded files remain on player machines.

## Player website

The [home page](https://mc.iancaltabiano.com/) opens on downloads and setup. The navigation links to four bookmarkable pages.
Share [/downloads](https://mc.iancaltabiano.com/downloads) for installers and setup,
[/requirements](https://mc.iancaltabiano.com/requirements) for compatibility,
[/wiki](https://mc.iancaltabiano.com/wiki) for the advancement map, guides and search,
or [/changelog](https://mc.iancaltabiano.com/changelog) for release notes.
The singular `/download` still serves the same HTML as home. Both keep the four
section IDs for old bookmarks. CSS shows the requested section or defaults to
downloads. Browsers without `:has()` show every section in document order.
Check both paths at phone and desktop widths, including `/download#changelog`,
and confirm that navigation scrolls away without covering content.
Files stay under `/download/`. Invitation pages keep their own path prefix and omit
the public server. Both use a no-referrer policy for links and wiki searches.

Edit the page layout in `page.mjs` and the release display in `releases.mjs`.
Use the current `cloud.py` to deploy both modules together. The Starfall Wiki
publishes separately through the repository’s GitHub Pages workflow.

The site and native launchers use `launcher/icons`. After changing the 1024 px
master or the hand-drawn 16 px sprite, run `(cd launcher && python3 -B -c 'from native.package import refresh_icons; refresh_icons()')`
on macOS and commit the generated sizes. Deploy the Worker, share the signed player ZIP,
then run `python3 -B launcher/delivery/cloud.py --owner "$OWNER" art "$PLAYER_ZIP"`
and republish the native packages. Signed JAR updates change the running icon.
Finder and Explorer use the icon inside the downloaded application.

## Git build tags

For the public host, run the operator from the Exilecraft Git checkout. Keep
`build_tags.py` and `release_notes.py` beside `cloud.py`. Capture the full commit SHA of the **actual
build inputs** before building. If the build included uncommitted edits, first
preserve that exact source tree in a release commit. Never infer the source
from the current branch tip at publication time.

For a new build, pass `--push-tag-from "$BUILD_COMMIT"` to `share` or `publish`
after reviewing the source and player notes for public release. This explicitly
pushes just the annotated build tag to cybersicilian/exilecraft. It records
the source, public notes, archive SHA-256 and, for packs, client manifest SHA-256.
The operator checks the remote tag object before switching the site. A failed
upload can leave a valid build tag. Retry with the same bytes and label.
For retries and promotions omit the flag to verify the existing tag. A changed
archive, including a server-only revision, needs a fresh version. Never move a tag.
Only a successful channel or ZIP write makes a new tag visible in the changelog.
Rollbacks reuse the saved release and tag.

The site links to `modpack-v<versionId>` and `launcher-v<version>-b<build>`.
The original preview and unsigned launcher 1.0.0 have historical publication
receipts only. The .4 and .5 tags point to reconstructed release commits
because neither build matched a single main commit. Local Composite pipeline
tags are independent of player releases.

## Automatic website releases

The download page reads the published channel pointers and signed ZIP metadata on each visit.
Use the current operator kit. No separate website deployment is needed for a release.

- `share` reads the matching `Launcher <version>` entry in the packaged JAR’s `changes.json`.
  Only its player-facing items, version, build and verified tag go to the website. The ZIP's conditional
  replacement also selects its release history. Native wrappers use the same signed update.
- Follow the [player changelog style](#player-changelog-style) for each pack and launcher release.
- `publish` automatically reads the matching modpack entry in `launcher/changes.json`
  by `versionId` and, when pinned, exact `manifest`. Use a unique version for a new
  release. The standalone operator can supply one or more `--note` arguments instead.
  Explicit notes replace the matching entry for that publish. The site rejects a
  new release with missing notes or only generated file counts before switching
  the channel. Correct the notes and retry the same build.
- Promotion reuses notes for a matching published manifest. Give server-only
  changes their own note even when the client is unchanged.
- Each successful channel switch records the release with the new pointer. Retrying the same
  publication leaves the history unchanged. Rollback selects the prior version and its notes.
  Each channel and the launcher retain up to ten entries on the page. Dates use UTC.

The editorial pass through Nightly .8 and launcher 1.1.5 lives in `changes.json`
and the matching public snapshot in `release_archive.mjs`. The Worker uses the
snapshot only for the original tag and SHA-256 of the published JSON item array
(excluding a leading rollback marker). Keep the original digest when correcting
copy. Update both sets of items and run `node test_releases.mjs` before deploying
the Worker. New releases use their published copy directly. Never republish a
build or move a tag to edit prose.

Check `/changelog` against the release receipt. The local `test_delivery.py`
exercises launcher replacement, promotion, rollback, rejected writes and older publishers.

## Player changelog style

Use the Nightly .8 and .9 entries in [changes.json](../changes.json) as the model for every channel and launcher update. The same lines appear in the launcher, on the website and in the release tag.

1. Compare the previous published tag with the actual build, including any client or server overrides. Cover what players can do, what they’ll see and which problems were fixed. Leave out work in progress, issue numbers, file counts and internal test results. Qualify experimental support. Never turn a proposed optimization into a measured gain.
2. Put required actions first under `Before you play — `. Name the setting to change and what happens to existing worlds. Check compatibility for this release before recommending a fresh world. Omit this section when there’s nothing to do.
3. Write short, complete sentences. Give the useful detail first, such as a key, menu path, location or ingredient. Use in-game names and keep related actions together. A fix should identify the symptom and when it happened.
4. Write up to 20 bullets, one per line. Use `Topic — Sentence.` throughout a longer release. Keep each topic together and spell it consistently. Up to four notes can be plain sentences. Use the same format for repeated `--note` arguments, which replace the saved list.

For example, `Party & atlas — Press M to open the atlas, then F to bring your party into view.` A short fix can stand alone, such as `Shift-clicking beads out of a chest now clears the slot immediately.`

Prepare the matching modpack entry with its `versionId` and `items`. Leave off `date` while drafting so the launcher omits it. At release, check the copy against the final build, add the publication date in the existing format and record the manifest and archive from the receipt. Launcher entries need a date and the exact `Launcher <version>` name. Keep historical snapshots unchanged.

Run from the repository root before publishing.

```sh
python3 -B launcher/delivery/release_notes.py
node launcher/delivery/test_releases.mjs
```

The public tag step checks the actual submitted lines, including overrides and the packaged launcher's notes. Review the wording and factual claims separately. After publication, compare the new entry, date and tag on `/changelog` and `/download#changelog` with the receipt and check both filters.

## Included multiplayer server

Keep server-address.txt beside the private launcher-access.json for this group.
The first line is the saved DNS name or IPv4 address, optionally with a port.
Additional lines are equivalent addresses already used by players. The builder
includes only these public game endpoints in the JAR. The updater signs the whole
JAR. Never put credentials there. Omit this file for a distribution without a
suggested server. Confirm the configured destination answers with the expected
pack before publishing. The one-time marker follows migrated player settings.
Changing this file alone will not rewrite existing saved entries.

## Signed launcher updates

Use Python 3.11+ with requests and cryptography 41+. The existing release key is **launcher-signing.key** next to the private owner.json. Preserve that key in secure backups. Never bundle or upload it. Its public verification key lives in launcher/update.pub. For a completely independent deployment only, generate a fresh pair with `python3 delivery/signing.py "$OWNER"` from the launcher folder and save the printed public key to update.pub. Changing the signing key breaks the trust chain for existing clients.

For each release, increment the integer build in launcher/changes.json and update its version and dated entries. The optional manifest field associates a pack entry with its full SHA-256. Build with --launcher-access as above. The build produces Exilecraft-Player.zip. Publish that exact ZIP with share below. The operator signs the build number and both SHA-256 digests locally with Ed25519. An R2 conditional write updates the ZIP and its signed metadata together. Existing clients check the authenticated updates/latest endpoint on startup. The Worker blocks older or conflicting builds. Reusing the same build number is allowed only for a byte-identical retry. To roll back a launcher change, publish the restored code under a higher build number. Pack channel rollback remains separate.

Run `java -jar Exilecraft.jar --version` to check the effective launcher and `java -jar Exilecraft.jar --check` to verify pack access. Users of the pre-1.1.0 ZIP must download once more. Keep release URLs and all private key files outside source control.

## Share the player ZIP

Deploy the Worker in launcher mode. From this folder run the following command with a ZIP containing exactly Exilecraft/Exilecraft.jar, Exilecraft/Exilecraft.command and Exilecraft/Exilecraft.bat.

```sh
python3 -B cloud.py --owner "$OWNER" share /absolute/path/Exilecraft-Player.zip --push-tag-from "$BUILD_COMMIT"
```

The command checks the bundled configuration against this service and downloads the uploaded ZIP without credentials before printing the link. A subsequent share replaces the ZIP at the same address. Anyone with the link can download the launcher and access the pack. Keep the link within the group. To invalidate the link, move launcher-link.key to a private backup and redeploy. That keeps existing launchers working. Rotating the read key also makes the old ZIP unavailable. Rebuild and share a new ZIP after rotation.

## Mac and Windows downloads

From the main checkout on macOS, use Python 3.11+, Xcode command line tools and Go 1.24+. Deploy the Worker and share the signed player ZIP first. Set JAR to the path of the exact Exilecraft.jar inside that ZIP. Use a private scratch directory for CACHE.

```sh
export GOBIN="$CACHE/tools"
go install github.com/akavel/rsrc@v0.10.2
export PATH="$GOBIN:$PATH"
(cd launcher/native/windows && go test .)
python3 launcher/native/package.py "$JAR" "$CACHE" dist/desktop
python3 -B launcher/delivery/cloud.py --owner "$OWNER" native dist/desktop
```

The last command checks all three builds against the signed live launcher, validates executable formats, permissions and Windows file hashes, streams to private R2, then downloads each build anonymously and checks every byte. Share the single page it prints. Keep the operator kit and keys private. After rotating the read key, republish the ZIP and rebuild all three downloads. Replacing a host executable or bundled runtime requires a fresh download. Ordinary signed launcher updates use the original bootstrap and its Java runtime.

The Mac app uses the official signed runtime under Contents/Resources. The outer app has an ad hoc signature only. The Windows GUI EXE includes an asInvoker manifest and an embedded ZIP. On first launch it extracts files into a staging directory under %LOCALAPPDATA%/Exilecraft/Launcher, verifies them and renames the folder. Reopening verifies the cache and isolates damaged copies before repair. The outer EXE is unsigned. Gatekeeper and SmartScreen can block these builds. Verify releases on clean target systems before wider distribution. Never apply someone else's signing identity.

Pinned [Eclipse Temurin 21 releases and sources](https://github.com/adoptium/temurin21-binaries/releases) ship with their legal directories. Refresh launcher/native/runtimes.json from Adoptium with the matching URLs and SHA-256 checksums for security updates. Smoke-test the extracted Mac app with Contents/MacOS/Exilecraft --version and --check and the EXE with a clean user profile. Check the first-run window, launcher detection, offline relaunch and a signed upgrade.

## Optional Microsoft application

Use a personal-account Microsoft Entra **public desktop client** named Exilecraft. Register the desktop loopback redirect `http://localhost`, enable public client flow and use the consumers tenant. There is no client secret. The desktop uses the system browser, a random port on loopback, a separate random state and S256 PKCE. The Worker redeems each code directly with Microsoft and never accepts a client-supplied player ID. No Microsoft credentials, tokens or game account files are read from an existing launcher.

- **microsoft** is a separately configured interim membership check for private downloads. Request delegated Graph User.Read. The Worker uses Microsoft's authenticated /me ID. An unlisted friend sees their own verified ID, which Ian can approve after confirming who they are. This proves no game ownership. Gameplay still requires a licensed account in Minecraft or Prism.
- **minecraft** requires an approved [Minecraft Services AppID](https://aka.ms/mce-reviewappid). Microsoft's form requests EULA and usage guideline acknowledgement, a contact matching Azure, app and tenant IDs, site and justification. Reviews are weekly. Request XboxLive.signin. The Worker exchanges through Xbox user authentication, XSTS and Minecraft Services, checks a Java entitlement and fetches the authenticated profile's permanent UUID. A denied, expired, missing or Bedrock-only entitlement cannot switch to Microsoft-only access.
- Switching modes requires an explicit redeploy and updated delivery.json. Allowlists are separate. Existing sessions in the other mode cannot access files. Do not auto-enroll or assume the same ID across modes. Review [Microsoft's PKCE guide](https://learn.microsoft.com/en-us/entra/identity-platform/v2-oauth2-auth-code-flow) and [loopback redirect rules](https://learn.microsoft.com/en-us/entra/identity-platform/reply-url).

## Deploy with individual Microsoft or Minecraft accounts

```sh
python3 cloud.py --owner "$OWNER" check
python3 cloud.py --owner "$OWNER" deploy
python3 cloud.py --owner "$OWNER" add-microsoft VERIFIED_GRAPH_ID
python3 cloud.py --owner "$OWNER" add-java PlayerName
python3 cloud.py --owner "$OWNER" list
python3 cloud.py --owner "$OWNER" revoke-java UUID
python3 cloud.py --owner "$OWNER" revoke-microsoft VERIFIED_GRAPH_ID
```

Use only the add command for the configured mode. The admin endpoint resolves a Java name to a UUID at admission. Revoke using the stable ID from list, even after a rename. D1 stores approved IDs, labels and digests of short-lived session tokens. An empty list denies everyone. Revoking deletes existing sessions. A separate administrator secret grants list management. A publishing credential handles releases. Keep these server and operator secrets out of the launcher. The operator CLI creates them on first deployment. Protect the files and rotate compromised keys before reuse.

For identity-based modes, distribute only the launcher scripts and JAR with the generated **delivery.json** next to the JAR or in the player's ~/.exilecraft. This file contains only the HTTPS endpoint, client ID and mode. Players use **Sign in with Microsoft** and select Stable, Beta or Nightly. One four-hour Exilecraft session stays in memory while the launcher is open. **Sign out** removes it from D1 and clears local memory. The browser's Microsoft SSO session is separate. Closing the launcher drops the local token. Network failures during sign-out leave the server record valid until expiry or revocation.

## Pair Nightly with a dedicated server

The personal publisher has `"server_channel": "nightly"` in the private owner.json.
Keep that setting and use the current operator kit for every deployment. Older
Workers lack the host route. The normal publish command below takes **one full
.mrpack** and advances both downloads in one conditional R2 write. Publishing
Nightly authorizes the server to run that build, including preview code. Exporting
locally, committing to Git, updating the launcher ZIP and publishing Beta or Stable
do not change the server.

In launcher mode, deploy generates a separate private server-read.key alongside
owner.json. Only that key can fetch the current full pack from
`/v1/host/release.json` and its sibling archive. Install it on the VPS using
[the server instructions](../../server/README.md#paired-nightly-and-optional-direct-join).
Never include it in the player ZIP or a URL. Neither read key can publish. The
launcher gets only its filtered manifest and files. Keep the operator kit private.

[Minecraft Website Sign-In](../../server/README.md#minecraft-website-sign-in) is a separate opt-in for the paired public Nightly host. Keep `website_sign_in` absent until the corresponding server activation. The Worker uses a separate issuer credential and D1 table. Browser sessions do not change download authorization or the launcher identity mode.

The publisher checks the same server layout as the VPS and stages up to 32
immutable 16 MiB chunks. Rerun the same command after an interruption. Chunks
deduplicate by digest and are retained, so monitor private R2 storage growth.
The operator ZIP must include a copy of server/release.py as delivery/server_release.py.
The repository uses that module directly.

A channel rollback requires a paired predecessor and changes the download pointer
only. The server refuses automatic downgrades to previously played saves. Coordinate
player rollback with a stopped, backed-up manual server rollback. If a boot fails,
the VPS quarantines the candidate while Nightly clients may still need to roll back.

## Publish, verify and roll back

```sh
python3 cloud.py --owner "$OWNER" publish nightly /absolute/path/to/full.mrpack "BC27 preview 1" --push-tag-from "$BUILD_COMMIT" --note "Builders can now sell a half load of construction supplies."
python3 cloud.py --owner "$OWNER" publish beta /absolute/path/to/full.mrpack "BC27 preview 1"
python3 cloud.py --owner "$OWNER" publish stable /absolute/path/to/full.mrpack "BC27 preview 1"
python3 cloud.py --owner "$OWNER" rollback stable
```

Use a distinct numeric versionId for each pack release, such as 0.1.0 or 0.1.0-alpha.2. Include pack_version.py with publish.py in the operator kit. The launcher displays versionId from the archive or channel, independently of the publisher’s descriptive label and the launcher version. Promotion and rollback carry the destination manifest’s version. For older packs, changes.json can associate a versionId with the full manifest and archive digests.

Use the same archive and label to promote an identical manifest. The publisher filters server layers, retains pinned Modrinth URLs and hashes, and groups small writes. SHA-256 keys identify immutable R2 files and versioned manifests. The Worker compares the previous digest and R2 ETag before changing a channel. A stale promotion fails. Only a successful upload and manifest readback advances the pointer. Rollback swaps it with its retained previous release. Unreferenced uploads are safe to reuse on retry. No automatic garbage collection is active.

The client checks D1 authorization on each private request. The Worker serves no bucket listing, public URL or pre-signed download. Responses are private and uncached. The client verifies the manifest, reuses local bytes by hash, checks downloads, migrates player data into a staged copy and records the active build. After a successful playtest choose **Mark good**. **Roll back** selects that retained instance and its own saves. Progress stays separate. Failed checks keep the current instance selected. Revocation stops future transfers and cannot retract files already copied.

## Acceptance and cost

Run `python3 -B -m unittest test_cloud test_build_tags` and `python3 -B test_delivery.py`. In the repository, `python3 launcher/build.py --delivery --https` adds the desktop callback, migrations, corrupt download and diagnostics tests. For a full pack test add `--smoke FILE.mrpack --reuse GAME_DIR` with the 445-mod preview. These use Miniflare, disposable TLS, an isolated D1 database, local R2 and simulated provider responses. The live setup needs a real browser authorization and one friend in each tested state. Verify a bare Worker request returns 401, direct r2.dev and custom domains are disabled, uploads and rollback read back correctly, and revocation blocks all subsequent checks. Never publish production credentials or user logs as test evidence.

The initial preview has about 397 MB of unique private blobs and 398 required Modrinth entries. Each clean install may consume about 13,000 R2 reads, grouped into hundreds of Worker requests. D1 is also queried per private request. The supplied $0–5 USD/month figure is a planning estimate excluding compute and domain. Monitor actual account usage, retained history, retries, D1 and free-tier limits. No charge or free-tier eligibility can be inferred from local tests.


## Windows playtest invitation

After release clearance, deploy the updated Worker and paired client and server, then share the signed launcher ZIP as usual. Verify that the launcher includes the Windows playtest notice and that both copies of Exile Core contain `net/TrialSample` and `net/TrialInbox`. The client also needs WindowsTrial, PlayRequest$Startup and the matching early window with GameStart.identifyTrial. Worker deployment applies schema.sql and creates a separate trial-write.key beside the private owner file. Only the playtest EXE includes this write-only capability. Keep operator credentials outside the repository. Use the same JAR, cache and tools as the regular native build. Run from the repository root.

```sh
python3 launcher/native/package.py "$JAR" "$CACHE" dist/playtest --playtest --owner "$OWNER"
python3 -B launcher/delivery/cloud.py --owner "$OWNER" native dist/playtest --playtest
```

This publishes just Exilecraft-Windows-Playtest.exe and verifies the invitation download byte for byte. It prints the direct invitation link. Keep it private and give testers the [disclosure](../../docs/play-capture.md#windows-playtest-invitation) first. Anyone with the private invitation can use it. The public route rejects this filename. The regular Windows EXE and macOS apps remain separate. Both editions use the same signed Java updates. The verified bootstrap ZIP comment selects the playtest, so renaming a normal EXE cannot activate it.

Run `node launcher/delivery/test_playtest.mjs` to test the download policy. Run `node launcher/delivery/test_startup.mjs` with Node 24 for the private receiver. Use `python3 -B launcher/delivery/cloud.py --owner "$OWNER" trials` to verify a pre-join report. Append the 16-digit trial ID to see all received checkpoints. Test the Windows bootstrap with Go, the launcher with its offline suite and the client and server packet with the play capture test. No public read route for performance data is added.
