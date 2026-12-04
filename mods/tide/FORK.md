# Tide 2, forked for Friendsgiving 2027

Upstream: https://github.com/Lightning-64/Tide-2, branch `main`, commit `876b95f` (Tide 2.1.1, released 2026-08-03;
Minecraft 1.21.1, NeoForge 21.1.233). Licence MPL-2.0 (`LICENSE.txt`): a fork is allowed, the files we change stay
MPL-2.0 and keep their notices, and the source of any build we hand out must be available. This fork is for the private
pack only and is never published.

The fork came in with `git subtree add --squash` (commits "Squashed 'mods/tide/' content from commit 876b95f3" and
"Fork Tide 2.1.1 ..."), so the base is recorded in history as `git-subtree-split: 876b95f...`.

Why a fork: Tide 2 is the pack's one fishing engine (issue #322, approved by Ian 2026-11-29; inspiration doc
`docs/inspiration/2026-11-29-games-and-mods.md`, Tide row). Its catch tables by biome, depth, weather, time and moon,
its lava and void fishing and its minigame are what the Fishing tab asks for. Exile Core's Fishing skill decides who
may catch what; the fork only adds the hooks for that.

## Build

Java 21. Tide is a Stonecutter multi-version build (Modstitch over ModDevGradle and Loom), so it is its own Gradle build
with its own wrapper (Gradle 8.12), not a member of the root composite.

    cd mods/tide
    ./gradlew "Set active project to 1.21.1-neoforge"   # Stonecutter compiles only the active version
    ./gradlew :1.21.1-neoforge:build
    ./gradlew "Reset active project"                    # back to 1.21.1-fabric before committing

The jar lands in `versions/1.21.1-neoforge/build/libs/tide-neoforge-1.21.1-2.1.1.jar`. Only the NeoForge 1.21.1 jar
ships; the Fabric and 1.20.1 targets are upstream's and are not built or kept working. It needs Cloth Config (already
in the pack). Building the NeoForge target without switching first makes an empty 261-byte jar. The committed sources
are in upstream's active version (`1.21.1-fabric`), so NeoForge-only code sits inside `//? if neoforge {` /
`/* ... *///?}` comment blocks: edit them in their commented form, or switch to NeoForge, edit, and reset. The reset
must leave `git status` showing only your own changes.

## Updating from upstream

    git subtree pull --prefix mods/tide https://github.com/Lightning-64/Tide-2.git main --squash

Then rebuild, rerun `python3 tools/fishing/gen_fishing_data.py` (Exile Core's water tags and food rows come from
Tide's fish data) and check the pack changes below still apply.

## Pack changes

Every pack change is marked `Friendsgiving fork (FORK.md, change N)` in the source.

1. **Catch gates.** `compat/CatchGates` (new) lets another mod veto, per player, which fish can bite and which mediums a
   hook works in. Mods send a `BiPredicate<Player, Item>` (`"fish_gate"`) and a `BiPredicate<Player, ResourceLocation>`
   (`"medium_gate"`) to `tide` over InterModComms; `NeoforgeEntrypoint` collects them on `InterModProcessEvent`.
   `FishData.shouldKeep` drops a vetoed fish from the bite pool before the weighted pick, so another fish or loot bites
   instead. `TideFishingHook` asks the medium gate once at cast (`tide:lava`, `tide:void`), never per tick; a hook the
   gate refuses works like a plain hook there. With no gate registered, Tide behaves as upstream. Exile Core
   (`skills/Fishing.java`) is the one sender: Fishing opens river, sea, lava, night and storm, void and legendary
   waters by level.
2. **Crates are catches.** Pulling up a loot crate posts NeoForge's `ItemFishedEvent` with the crate block as its one
   item, as a fish catch does, so skill mods train on it (Fishing XP for crates).

Configuration instead of code: `pack/config/tide/tide_server.json` turns off the fishing journal (`giveJournal=false`;
a screen, against the no-menus rule; the Ledger gets a Fishing page instead, #350). Recipe cuts (journal, fishy notes,
satchel, Starlight Bow, Dragonfin Boots, the fish-to-ore conversions) are in the progression data pack
(`datapacks/exile-progression/data/tide/recipe/`), from the ledger `docs/progression/ledger/fishing.csv`.

## Still to do (issues)

- #349: the Tinkers rod casts Tide's hook; hooks, lines and bait become Tinkers rod parts; then Tide's rods and the
  angling table are cut and `overrideVanillaRod` goes off.
- #350: the Ledger's Fishing page.
- #351: Frontier's per-biome fish data and renames.
- #352: Create: Integrated Farming's net as the trawler (river fish only).
- #353: the rest of the Fishing skill on Tide (bait from mixers, size and release, bonuses, perk nodes).
- #354: Tide's crate and treasure loot without vanilla gear and enchanted books.
