# The "everything" test build (2026-11-30)

Ian asked for everything in one place to test. Branch `integrate/test-all` (worktree `~/Documents/Projects/fg27-build/wt/test-all`) is `origin/main` plus local `main` plus every branch that still held work no other route had landed.

## How it was put together

- Scripts in `~/Documents/Projects/fg27-build/scripts/`: `integrate-merge.sh` merges a branch with `--no-ff`. It settles conflicts in prose and CSV by union, and in packwiz's `index.toml`/`pack.toml` by taking ours, then `packwiz refresh`. `integrate-pick.sh` cherry-picks a branch's commits that are absent from HEAD by patch-id and by subject. `json-merge.py` deep-merges conflicted JSON (lang files, matrix files).
- **Merged clean:** 28 session branches, `origin/main`, and the lanes `lane3/core-b`, `lane3/progression-data`, `lane3/tinkers-gear` and `lane3/weathering-paragliders`.
- **Left out as stale:** 30 conflicting branches whose commits were all already on main under other hashes (`lane/*`, the older `claude/*` and `worktree-agent-*` branches).
- **Left out on purpose:**
  - `wip/spellcraft-528`: does not compile, waiting on Ian.
  - `wip/lensclient-rename-old`.
  - `alchemy-scatter-wip`: fails, no room on the water map.
  - `backup/*`.
  - The two WIP agent branches: compression pair audit, and Immersive Armors gimmicks.
  - `lane3/commons-command`: live; it conflicts in `TownShop` and `TownspersonEntity` with the Commons picks below and lands through its own session.
- **Cherry-picked with hand resolution,** done by three helper agents:
  - Commons: town links and migration (#29), trading over shop counters (#26), gun forms.
  - #558 magic-meets-industry: seams 2, 5 and 6, plus the design-rule pass. AstikorCarts' carpentry calls.
  - World: emerald as a gem, the Nether landing clearing and the lens Nether tour (#41), the lore books' JSON and loot pools (#45), and the keeps_state docs.
  - Skipped because main already does it: action-bar cues (e448d6af; its few extra cues are [#973](https://github.com/cybersicilian/friendsgiving-mc-27/issues/973)), the Iron's dual-cast and scroll-wash tests, Integrated Farming.
  - Skipped because it contradicts main: Quark's crab shell and soul bead as alchemy keys (d1f27ac8). Wave 2 already has a `ward` flask, Steadfast owns no-knockback, and the water map is full. Ian picks new verbs for the two ([#972](https://github.com/cybersicilian/friendsgiving-mc-27/issues/972)).
- **Fix of my own:** `TransportTest` now uses a destination big enough that grain alone fills the trail. Main's smaller targets had let produce use up the leftover capacity.

## Checks at the end

`./gradlew buildMods` (every mod plus its unit tests) passes. The `libs/exile-rules` tests pass. `check_datapacks.py` passes (7,128 JSON files).

Known red, not fixed here:
- `recipe_rules.py check`: 143 Modular Golems removal files are unfolded.
- `docs/progression/ledger/late-tech.csv` holds the file twice, with mixed line endings. That came from an earlier merge.
- The union-merged prose (DESIGN-CALLS, ledgers) may repeat a paragraph where both sides edited it.

## The instance

`~/Documents/Projects/fg27-build/instances/fg27-test-all`. Its `VERSION.txt` names the commit. Launcher profile: "Friendsgiving 2027 · everything (test)", 8 GB, ZGC.

How it was built:
1. Copied from the 0.2.0 instance, so CurseForge's no-third-party jars came along.
2. Ran `packwiz-installer-bootstrap -g -s client file://<worktree>/pack/pack.toml`. Seven large downloads failed with HTTP/2 resets; they were fetched with `curl --http1.1` and checked against each `.pw.toml` hash.
3. Copied in `mods/*/dist/*.jar` (not Exile Lens) and the Tide fork jar.
4. Rsynced `datapacks/*` into `moonlight-global-datapacks/`.

The mods folder matches the pack index exactly, plus our 11 jars.

## Boots

- Client boot (`pack/tools/boot-client.sh` with the instance's mods): did not start. NeoForge's early window found no primary monitor because the Mac's display was asleep, so the client never got as far as loading mods. Ian's first launch is the client check.
- Server boot (`PACK_RUN=~/Documents/Projects/fg27-build/boot-test-all-srv`, cloned from `pack-run/server`, fresh world, `max-tick-time=-1` for #833): Done in 64.9 s, held 60 s, clean stop, no crash report. ERROR lines are other mods' data (#835): dndecor, railways, dtterralith and Immersive Weathering loot for items that don't exist, plus Every Compat tags and Immersive Weathering recipes. One error was ours: `c:hidden_from_recipe_viewers` held `species:whenEaten` and `species:spectralibur_[0-5]`, which made Minecraft drop the whole tag, so cut items showed in EMI. The bug is older than this build (main has it too). It is fixed here: the two ledger rows are gone, and `tools/progression/build.py` now writes only valid resource locations.
