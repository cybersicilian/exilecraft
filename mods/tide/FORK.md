# Tide 2, forked for Exilecraft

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

- **Exact biome condition (#3686).** `tide:exact_biome` accepts the same `biomes` list as `tide:found_in`, but tests only the hook position. The existing nearby-biome behavior is unchanged. Deep-line sampling and zone catches are still unfinished.

Every pack change is marked `Exilecraft fork (FORK.md, change N)` in the source.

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

3. **Other mods' fish data wins.** Tide merges files at one id by pack and ranks its own lowest, but it knew its pack
   only as `tide` (Fabric); NeoForge names it `mod/tide`, so Tide's own file could beat another mod's.
   `LayeredDataLoader` now ranks `mod/tide` lowest too, so Exile Frontier's per-biome copies of Tide's fish
   (`data/tide/fishing/fish/`, #351) always replace Tide's.

4. **Cast bonuses.** `CatchGates` also takes `"luck_bonus"` and `"lure_bonus"` (`ToIntFunction<Player>`), summed into
   the hook's luck and lure speed when `TideFishingHook` is cast. Exile Core sends the Fishing skill's
   `fishing.power` and `fishing.bite_speed` bonuses (#353; `FishingRules.luck` and `lure`).

5. **Other mods' rods cast Tide's hook.** A rod in `#tide:casts_tide_hook` (Exile Tinkers puts the Tinkers rod there,
   #349) is handled by `compat/ForeignRods` on NeoForge's right-click-item event, before the rod's own `use`: it casts
   a `TideFishingHook` at once (no hold-to-cast charge; the foreign item owns its use duration), and while the hook is
   out the clicks drive Tide's minigame and reel in. The logic is borrowed from Tide's stone rod item; the hook keeps
   the foreign stack, so accessories, bait and durability are that stack's. `TideFishingHook.getRodItem` and
   `clearHookItem` accept a foreign rod.

6. **Off-style names.** Seven fish whose English names clash with the pack are renamed in `TideLanguageProvider` and
   the generated `en_us.json` (#351): the planet names Neptune Koi, Pluto Snail, Saturn Cuttlefish, Urania's Pisces
   and Marstilus become Moonless Koi, Crescent Snail, Halo Cuttlefish, Heavenfish and Rustilus (each still hints at
   its moon phase or look); Red 40, a food dye, becomes Void Skitter; Angler Fish, beside Aquamirae's Anglerfish mob,
   becomes Cave Anglerfish. Ids are unchanged. Other languages keep upstream's names.

7. **Tackle by hand on other mods' rods.** On NeoForge's item-stacked-on-other event, `compat/ForeignRods.stackOn`
   lets a hook, line or bobber right-clicked onto a `#tide:casts_tide_hook` rod in an inventory clip on (the one it
   had comes back to the cursor), and bait go in and out as on Tide's own rods (#349). So the Tinkers rod takes Tide's
   tackle without the angling table, and Tide's rods and the angling table are cut from the pack (recipe rule
   `exile_core/exile/recipe_rules/tide.json`, their chest loot off, `overrideVanillaRod=false`).

8. **Worn bait.** Bait that takes damage wears by one per fish instead of being eaten (`BaitContents.Mutable.shrinkStack`),
   and comes off the rod when worn out. Exile Core's lure (`exile_core:lure`, durability 64, Lure Making #1151) is the
   one such bait; its speed is ordinary bait data (`data/tide/bait/exile_core/lure.json` in Core).

9. **Aimed casts and targeted fish.** `CatchGates` also takes `"cast_aim"` (`Function<Player, Vec3>`: the point a
   player's cast should land, or null) and `"target_weight"` (`ToDoubleBiFunction<Player, Item>`: a factor on a fish's
   bite weight for that player's hook). An aimed cast's speed is worked out from the hook's own flight
   (`CatchGates.aimedVelocity`) in place of the charge; `FishData.weight` multiplies in the factor when a hook fishes.
   Exile Core's Fly Casting (#1150) sends both.

10. **Catches with no hook.** `compat/UnattendedCatch.roll` picks one fish for a line nobody holds (a rod in a holder):
    the caller passes Minecraft's `LootParams` (level, `ORIGIN` in the water, the baited rod as `TOOL`, the angler as
    `THIS_ENTITY`), and Tide picks from its fish tables for that spot and hour, through the angler's catch gates
    (`CatchGates.asAngler`; `FishData.shouldKeep` reads that angler when there is no hook), then uses the rod's bait.
    Another mod gets the roller by sending `"catch_roller"` a `Consumer<Function<LootParams, List<ItemStack>>>`.
    Exile Core's Night Lines (#1152) uses it.

11. **Creatures on the line.** `data/fishing/CreatureCatchData` (new, `data/<ns>/fishing/creatures/`) is a catch that
    spawns an entity at the bobber instead of an item (#1165): `entity`, `conditions`, `modifiers`, `weight`, `quality`,
    `associated_mods` as crates have them, and `surface_ticks` (default 60). It joins the weighted pick with fish, loot
    and crates. Two new conditions serve it and any fish: `tide:bait` (`items`: ids or `#tags` the rod's bait must hold,
    the lure that calls it) and `tide:fluid_volume` (`min` blocks of the bobber's fluid within `radius` (4) and `depth`
    (6) under the bobber). Fair by default: it bites only where its box fits in water at the bobber, and in at least
    `CreatureCatchData.DEFAULT_ROOM` (200 blocks in 9 x 9 x 6) unless its file names its own `tide:fluid_volume`.
    `TideFishingHook` gains a last `CatchType.CREATURE`: the bite is a heavy splash (let it go and the lure is kept);
    reeled in, `CreatureSurfacing` drags the bobber under and boils the water for `surface_ticks`, then the creature
    comes up at the bobber facing the angler and the lure is spent. `CreatureSurfacing.hook(Entity, ResourceLocation)`
    hooks a named creature on a hook for GameTests. Hookless rolls (change 10) never pick a creature. Exile Core ships
    the pack's three (the Maze Mother, Captain Cornelia, the Hullbreaker) and their lures' bait files.
12. **A depth hazard on the depth meter.** `CatchGates` also takes `"depth_band"` (`ToIntFunction<Player>`): the band of
    a depth hazard where the player stands, 0 for none. The depth meter's reading (`DepthMeterItem`, shown on Tide's
    info overlay while held) adds the highest band beside the depth, "-57 m, Deep band 4" (lang key
    `item.tide.depth_meter.band`). Exile Core sends the Deep's band by depth alone (#1299, the Deep's sounding road), so
    it reads the same in a diving bell as in the open water outside.

13. **The season by place.** `CatchGates` also takes `"season"` (`BiFunction<Level, BlockPos, String>`): the season at
    a place, or null for the seasons mod's own. `SeasonsCompat.getSeason(level, pos)` asks it first, for the hook, the
    unattended line and fish spawning. Exile Core sends the local season (docs/sky.md, #1786).

14. **Traps roll with no rod.** `UnattendedCatch.roll` with no `TOOL` in its `LootParams` is a trap's roll: no bait is
    needed or used and no bait luck is added, the rest as change 10 (the angler's gates, the spot's tables and season).
    Exile Core's fish weir (#2354, #2598) uses it; a rod's line without bait still catches nothing.

15. **Live bait from other mods.** `CatchGates` also takes `"bait"` (`Function<ItemStack, int[]>`: {speed, luck,
    lavaproof 0/1}, or null) and `"bait_left"` (`Function<ItemStack, ItemStack>`). `BaitUtils.getBaitData` asks the
    gate for a stack Tide's bait data doesn't know, so one item can bait by what it holds (Exile Core's netted critter,
    by its critter, #2188). In lava a gate bait that isn't lavaproof burns: its speed and luck come off the hook there
    (`TideFishingHook`). A spent bait gives back what `"bait_left"` returns (the empty net).

16. **Fish spawn in hill water.** Upstream's water fish spawned only at or below sea level, which left Exile
    Wilderness's planned streams and lakes in the hills empty. `TideFishEntity.checkWaterFishSpawnRules` now also
    takes a spot above sea level when it is surface water (`inSurfaceWater`: the water over it reaches open air that
    the sky lights, within 16 blocks), so a pool in a cave above sea level stays empty, and any water block overhead
    counts (a stream's running water is Exile Wilderness's own `StreamWaterBlock`, not `Blocks.WATER`; a waterlogged
    block still does not). Which fish come still follows each fish's conditions. Exile Wilderness's `WaterLife` lends
    the streams and lakes, which lie in land biomes, a river biome's spawn list.

17. **Crates and the echo by angler.** `CatchGates` also takes `"crate_weight"` (`ToDoubleFunction<Player>`), a factor
    on every crate's bite weight for that angler's hook (`CrateData.weight`), and `"sees_hook"` (`Predicate<Player>`):
    an angler it says yes to learns what bit, as the echo rod shows it (`TideFishingHook`). Exile Core sends both from
    alchemy's wrecker's and sounding draughts (#86).

18. **Readings drawn elsewhere.** `FishingInfoOverlay` leaves out the text line of any informational item tagged
    `#tide:gauged`. Exile Core fills the tag (pocket watch and depth meter, #1174; fish finder, climate gauge, weather
    radio and lunar calendar, #2949) and draws those readings as rows of its HUD plate whenever one is carried
    anywhere, so they are not shown twice. The depth meter's hazard band warning (`item.tide.depth_meter.band`, change
    12) keeps its line.

19. **The line leaves the rod's tip.** `TideFishingHookRenderer` knew a rod only as a `FishingRodItem`, so with another
    mod's rod in hand (the Tinkers rod, change 5) the line was drawn from the other, empty hand: from the left edge of
    the screen in first person. A rod is now also a `#tide:casts_tide_hook` item, the hand that holds one is used (main
    hand first), and `FOREIGN_OFFSETS` moves the line's start to each foreign rod's tip by item id, as upstream's
    `OFFSETS` does for Tide's own rods. Add a row there when a rod with another shape joins the tag.

20. **A slack line and a taut one.** Upstream drew the line in one fixed curve. `TideFishingHook` now keeps a client-side
    line tension, eased each tick: 1 while a fish bites or the minigame runs, 0 while the hook waits (#3433).
    `TideFishingHookRenderer` lerps upstream's curve toward a straight line by it, and a waiting line also hangs in a
    soft droop (3% of its length, at most 0.6 blocks), so the bite reads on the line itself.

21. **The fight on the water.** Upstream draws the catch minigame as a bar over the crosshair. With the client config's
    `minigame.worldCues` on (off upstream; on in `pack/config/tide/tide_client.json`), the bar is not drawn and the
    same game shows in the world (#3433, `client/FightCues`): the hooked fish runs the angler's bobber from side to
    side across the line (0.75 blocks each way at the marker's ends), the taut line following; a ring of ripples
    around the spot where the bobber sat is the catch window, so the strike is a right-click while the bobber is
    inside the ring; the bobber is pulled under as it nears the middle, deepest dead centre (the perfect catch); and
    the reel clicks each time it comes into the ring. `CatchMinigameOverlay` still keeps the marker, the window, the
    80-tick clock and the click, so difficulty and the server messages are unchanged. Only the angler sees the run;
    others see the taut line. Lava rings are small flames, void rings end-rod sparks.
    In first person the rod bows by the line's tension from the bite on (3.5° when taut), trembling while the fish
    fights (`mixin/ItemInHandRendererMixin`, `FightCues.rodBow`), and the line's start follows the bowed tip
    (`FightCues.bowLine`). `TideFishingHook.biteNow` sets a known bite for GameTests (Exile Tinkers'
    `TideRodGameTest.aFishOnTheTinkersRodStartsTheMinigame`, which checks that a fish on the Tinkers rod starts the
    minigame on the right-click).

23. **Planned river fishing (#1582).** `tide:planned_river` asks an optional `river_water`
    `BiPredicate<Level, BlockPos>` sent over InterModComms. It requires water at the hook; Core supplies
    the surface running-water plan. Without a provider it is false. Frontier combines it with biome and volume rules.

24. **Celsius Readings.** The Climate Gauge sends Celsius and the journal reads the same scale.
    Retain the old Fahrenheit preference in existing profiles, hidden and ignored. A dedicated
    server never reads a client preference to calculate a temperature.

Configuration instead of code: `pack/config/tide/tide_server.json` turns off the fishing journal (`giveJournal=false`;
a screen, against the no-menus rule; the Ledger gets a Fishing page instead, #350). `pack/config/tide/tide_client.json`
turns off the minigame's scoring words ("Perfect Catch!", "Good", "Miss"; `doFeedback=false`), against the no
expository text rule: the catch, the fail sound and the line say it. It also turns the bar into world cues
(`worldCues=true`, change 21). Recipe cuts (journal, fishy notes,
satchel, Starlight Bow, Dragonfin Boots, the fish-to-ore conversions) are in the progression data pack
(`datapacks/exile-progression/data/tide/recipe/`), from the ledger `docs/progression/ledger/fishing.csv`. Tide's crate and
treasure loot is overridden there too (`data/tide/loot_table/`, from `tools/fishing/tide_loot.py`; rerun after an update).

## Still to do (issues)

- #349: the Tinkers rod casts Tide's hook (change 5) and takes Tide's tackle and bait by hand (change 7); Tide's rods
  and the angling table are cut. Left: a dev-world look that a Tinkers rod catches a gated Tide fish (#672).
- #351: done (per-biome data in `tools/fishing/gen_frontier_fish.py`, renames in change 6).
- #352: Create: Integrated Farming's net as the trawler (river fish only).
- #353: bait from mixers and the bonuses are in; size and release and the perk nodes are still to do.

22. **Bait that draws, bait that stays, and a rod's reach.** `CatchGates` also takes `"bait_weight"`
    (`ToDoubleBiFunction<ItemStack, Item>`: a factor on a fish's bite weight for one bait on the rod),
    `"bait_crate_weight"` (`ToDoubleFunction<ItemStack>`: the same for every crate), `"bait_kept"`
    (`ToDoubleBiFunction<Player, ItemStack>`: the chance from 0 to 1 that a fish leaves a bait on that angler's hook;
    several senders' chances are independent saves; the angler is null for a line nobody holds) and `"cast_power"`
    (`ToDoubleFunction<Player>`: a factor on the speed of a foreign rod's cast, held between 0.25 and 2.5).
    `FishData.weight` and `CrateData.weight` multiply in the rod's baits (`CatchGates.baitWeight`, `baitCrateWeight`;
    the rod comes from the fishing context, so a set line counts too). `BaitContents.Mutable.shrinkEaten` replaces
    `shrinkAll` on the hook and in `UnattendedCatch`: a kept bait is not used and leaves nothing (`"bait_left"` is
    asked only for the baits that were eaten). `ForeignRods.use` casts at `CatchGates.castPower`. Exile Core sends the
    first three from its bait data (`exile/bait`: `draws`, `crates`, `keep`); nothing sends
    `cast_power` today: the four rod kinds it was made for were cut the same day (Ian: one generic rod).

23. **Bait on shared lines (#3751).** One bite uses one share of each bait before the catch event.
    A tandem hook can draw on what remains. Spent bait returns its container through the same rule
    on the rod and deep line. The optional IMC message `line_roller` hands a holder a
    `BiFunction<LootParams, Consumer<ItemStack>, List<ItemStack>>` so empty nets stay with the haul.
    Only fish enter the catch result. Rodless traps still use `catch_roller` without spending rod bait.
