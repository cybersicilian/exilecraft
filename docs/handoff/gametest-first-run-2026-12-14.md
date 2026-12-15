# GameTest first run, 2026-12-14

The first full run of each mod's GameTests after the December sweep, which wrote several hundred that had never run.
They run one mod at a time on Ian's Mac, through `./gradlew :<mod>:runGameTestServer` with the game-slot init script,
which takes the GameTest slot and writes a log per run to `build/gametest-logs/`. No run starts while the machine is loaded.

Rules for this pass: a failing test is fixed where it is wrong (the code or the test), never skipped, disabled,
deleted or weakened. A test that cannot pass without art, a jar or a design call stays failing and is listed below
with the reason. Results meant for an issue are written here; the coordinator posts them.

Before the run: the three #3489 tests got batches of their own (`bestiary_diet_scan`, `others_beds`), so
`EXILE_GAMETEST_BATCHES=bestiary_diet_scan,others_beds` runs them alone.

| Mod | Ran | Passed | Failed | Fixed (commit) | Still failing |
|---|---|---|---|---|---|
| exile-core | 945 | 892 | 53 (run 4) | d2a75a6ff, 5662c0303, 016d9216d, b37ffcfc5 (12 tests + 3 harness) | run 5: 945 / 919 / 26, no stalls; 4 more fixed since (cee26922c, coffin) |
| exile-frontier | 395 | 326 | 69 (run 4) | Wilderness required; worldgen pins and other-world skips (2d77d5b9c..65b7aa545); mock players negotiate (d4bf035e0) | 69, see below |
| exile-commons | 77 | 63 | 14 | none yet | 14, see below |
| exile-legends | 121 | 86 | 35 (run 4) | Wilderness and pins (2d77d5b9c), Moonlight (b7a93192d), datapack dimensions (85f066f37) | 31 + 4 delve tests to recheck |
| exile-tinkers | 219 | 191 | 28 | none yet | 28, see below |
| exile-wilderness | 49 | 47 | 2 | none yet | 2, see below |

## Per mod

### exile-core

**Runs.** Run 1 hung at once: the game-slot init script's log tee wrapped Gradle 9's null `standardOutput`, threw at
the first line and the GameTest JVM blocked on a full stdout (fixed in `tools/game-slot/game-slot.init.gradle`,
d2a75a6ff). Run 2 hung for an hour in `defaultBatch:2`: the #3092 watchdog failed 41 stalled tests but cancelled
`GameTestInfo.tick` before vanilla tells the test's listeners, so the batch never ended (5662c0303). Run 3 crashed the
server: a `runAfterDelay` inside a `runAfterDelay` puts into vanilla's schedule map while it is being iterated
(fastutil NPE in `GameTestInfo.tickInternal`); `GameTestScheduleMixin` holds new actions until the pass ends
(016d9216d). Run 4 (log `build/gametest-logs/gametest-exilecraft-exile-core-20261213-194628.log`) ran all 945:
892 passed, 53 failed.

Run 5 (log `build/gametest-logs/gametest-exilecraft-exile-core-20261213-200717.log`): 945 ran, 919 passed, 26 failed,
and no test stalled. Every fix below that run 5 compiled passed. Since run 5: the three perk tests below log their
player in (cee26922c) and the Coffin Rest test waits for the roof's shadow; the next core run checks them.

**Fixed (the test was wrong):**
- `watereddesertfielddrinksitswater`, `parcheddesertfieldgrowsatathird`: wheat in a desert is out of its climate band,
  and CropBands (#3006) halves its chances as a roll of its own; the expected share now includes it (5662c0303).
- `anobservatoryformsundertheskyandrefusesthenightworkbyday`: `canSeeSky` reads sky light, which the threaded light
  engine settles a tick or more after `setBlock`; the test waits for the roof's shadow (5662c0303).
- `sealedseamgathersfiredamp`, `canaryfallsquiet`, `torchsetsfiredampoff`, `heldtorchisanakedflame`,
  `ventilationclearsgasabovedepthline`, `skyopeningsweepsgasout`: the same sky-light race (the sealed working read as
  open sky, so every pocket was empty); the torch tests also used a mock join, which Iron's Spellbooks' config
  payload refuses, and now use a FakePlayer (b37ffcfc5).
- `afullplundersackslowsitscarrier`: the sack's weight is read on `PlayerTickEvent`, and a mock player's connection is
  never ticked; the test ticks the player as its connection would (b37ffcfc5).
- `tradehagglerperksquoteanddiscount`: trade perks are for real players only (`NicheActs.real`) and the test made
  FakePlayers; they log in as mock players now (b37ffcfc5).
- `miningforagingandfarmingwavetwoperks`, `huntingtrophyscoreandcovercrops`, `logginghusbandryandfarmingwavethreeperks`:
  the same as the trade perks: Cover Crops, Smudge Pots and the logging perks count only real players in the level;
  the farmer and sawyer log in now (cee26922c).
- `coffinrestwantsadarkbedbyday`: the sky-light race again; the test waits until the bed's sky light is 0.
- `oldsavemigratestowarriorandsentinel`: since #3107 an offer keeps one card (`Draft.PICKS = 1`), so two refunded
  perks credit two offers; the test and `ProgressNbt`'s doc still said one (b37ffcfc5).

**Still failing, with what is known:**
- **17 stalls, #3092** (`racklaysarampoutfromachest`, `smokehidesthenclears`, `anunseenlifttakesthehelditemmarksitandtrainstheskill`,
  `magmacoolstostone`, `teakettletakesandgivesbyhand`, `aleveropensadoordownthewire`, `amagicrecipeisworkedonthetray`,
  `supplycartisnearbystorage`, `gildedcritterkeepsitsgold`, `abeamcrossessapphireglass`, `threeformshavefulltrees`,
  `asmashfromtheaironeshottingabigmob`, `ascrollwashestotheinkofitsrarity`, `burnitdowndropsthebanners`,
  `thegrandtableisamultiblock`, `openinganewbooktrainsreading`, `everyskillnestsunderonesuperskill`; one or two
  batches per run): each test's forced chunks report `canPositionTick=false` (entity sections never load) after
  600 ticks and a re-force. The watchdog now fails them cleanly instead of hanging. Cause still open under #3092;
  `donkeypacksarenearbystorage` ("chunk ... is still loading") is the same.
- `aformedbloomerychargespumpsandtaps` ("tapped 0 iron ingots at 1500 C"): heat, the kept hearth block, recipes and
  timing check out on paper; leads are `smeltOne` consuming ore when `KilnRecipes.metal` is empty, or ingots not
  reaching the fake player through `Worker.receive`. Needs a debug run.
- `anandgatelightsonlywhilebothinputsarelit` (lamp A at 3,3,2 never lit) and
  `anactuatedblockstepsasidewhileitswireislit` (actuated block not placed at 5,2,2): both wiring, likely one cause in
  `WireSignals` / `Actuators.litToward`. Needs a debug run.
- `asidesettoofftakesnotrigger` ("red takes the lever"), `commandundeadturnsthewilddead`,
  `asonginafighttrainsperformance` (no XP), `atownspersonworksitfromcratetocrate` (BLOCKED),
  `nulliumbinunmakeswithoutfilling`, `sculkcatalystspreadsonamobdeath`, `servoinstallsframesandremoves`,
  `apistonpushdropswhatliesontop`, `asplitterdiesintotwo`, `shiftclickwearsanaccessory`,
`nightworkingswaitfortheirsky` (likely the same),
  `furnacebakesamethystintocitrine` (furnace made air: the recipe is missing or not loaded),
`iodinetabletcutsradiationdosegain`,
  `standingonitdosesandscrapinglowersit` (radiation dose 0), `studiesadvancestagesandreveals` (stage table changed),
  `threeformshavefulltrees` ("werewolf: 22 nodes"), `aleveropensadoordownthewire` (door never opens: wiring, with
  the AND gate and actuated block), `lastpageinscribespartyonceandroundtrips` (no Ledger last page on the first
  Hollow Star kill), `followingthewayfinderfinisheseveryact` (route waits on unloaded nodes `landfall/hunt`, `foraging/mushrooms`,
  `fishing/rod`): not yet triaged.
- `loadedcartcostscalories`: `ClassNotFound`-style failure on `com.jusipat.astikorcartsredux.entity.AbstractCargoCart`
  (the Astikor Carts Redux jar is not on the GameTest classpath).
- `everyvarianthasitsmembersandtags` (`wood/nut/sapling` has no `exile_core:nut_seed` item) and
  `everyloadednodeshowsinthetree` (nodes such as `construction/stoneworks`, `husbandry/parlour` have no display icon):
  content gaps the tests rightly catch.

### exile-frontier

No test has run: the GameTest server fails at the datapack load, before the world exists.

- **Run 1** (`gametest-exilecraft-exile-frontier-20261213-201034.log`): twelve of Frontier's configured features
  (Glassmelt, Long Noon, Stillwork, the Reaches, #3392) use `exile_wilderness:landform`, and Frontier neither declared
  Wilderness nor loaded it. Fixed: Frontier requires `exile_wilderness` (ordering AFTER) and loads it at dev runtime.
- **Run 2** (`gametest-exilecraft-exile-frontier-20261213-201903.log`): Wilderness now loads, and 86 of its configured
  features (and Frontier's two Stillwork ones, which use `create:cogwheel`) name blocks of mods the dev run does not
  have: aether (46 ids), twilightforest (44), rocketnautics (44), the_sift (43), create (10), quark (6),
  immersive_weathering (3), alpinewhispers (3), expandeddelight, bloomingnature, alexsmobs (2 each), wildernature,
  fruitsdelight, burnt (1 each). The pack has them all, so the pack loads; a dev run has none.

**Settled 2026-12-14 (agent default, `docs/progression/DESIGN-CALLS.md`):** the 65 other-world chains take
`neoforge:mod_loaded` conditions, and the Overworld mods load in dev and GameTest runs from one pinned list,
`gradle/worldgen-dev-mods.gradle` (Lens's terrain stack moved there too). Landed 2d77d5b9c to 65b7aa545. Also
found: Frontier's Waxen Hollow names hive features `exile:waxen_hive` and `exile:verdigris_hive`, which nothing
defines (namespace `exile` is no mod's), so the Hollow places no hives; a content gap, not a load error.

**Run 3** (`gametest-exilecraft-exile-frontier-20261213-223023.log`): the world loaded; 395 ran, 323 passed, 72 failed.
26 failed before they began: vanilla's `makeMockServerPlayerInLevel` joins over a connection that never negotiated
NeoForge's channels, and Moonlight (now in dev runs) sends a fluid-sync payload to every joining player.
`GameTestMockPlayerMixin` sets the connection up as a NeoForge client first, as `MockPlayers.join` does, for every
mod's tests (d4bf035e0).

**Run 4** (`gametest-exilecraft-exile-frontier-20261213-225637.log`): 395 ran, 326 passed, 69 failed, no payload
errors. Six tests failed here that passed in run 3 (marked), so some are timing-sensitive. Not yet triaged; each
needs a debug run:

- `aplacedblockcloudsstopsonebeamandgoes`: a placed block clouds (true), stops the beam (STOPPED) and shatters (false)
- `lanetearsoutvines`: no vine was sown in the lane
- `wallskinkdropsonwhostandsbelow`: it fell on nobody
- `cogbouncestothewall`: it bounced 1 times
- `ashpickerstaysupoverthehale`: its stoop struck nobody
- `withnobodyintheroomhegoeshomeandheals`: with nobody in the room for 200 ticks he is home
- `hobbleholdsitsstride`: counted still 12 ticks into its hobble (latch 13 ticks, longest wait 11)
- `marelurkerburstsunderthestill`: its burst missed the still player
- `slagregentdropsemberandcinderite`: the boss dropped no exile_frontier:cinderite_ingot
- `snappedstrandlaysaridge`: a line down through the ridge does not meet it
- `thedeadignoreblowsriseandgoupwiththeshot`: the Vigil's dead could not be stationed
- `shardskipperblindsfromshort`: its cloud did not blind the prey 4.391648723743856 away
- `thefirstkillpaysmore`: first kill: nucleus []
- `fightblockcrumblesonitstime`: expected one Selenarch, found 0
- `thekilnburnsabayskeysuntilitsfiresarebeatenout`: bay 1 has 4 fires
- `slagburnsonlythosestandinginit`: the pig standing in the slag was never burned
- `thetollinghammerheadgoestomeleefighters`: every fighter still takes the material
- `keeperpastitsleashwalkshomeandheals` (new in run 4): a Keeper past its leash did not heal
- `asetblockthrowsthehorseandstoneonlystopsit`: a block set in its lane did not throw the horse
- `airleechdrinksuntilstruck`: it never latched on
- `therimrisesthegapglazesandallofitgoesback` (new in run 4): the rim never rose
- `atrespasseronthedaisturnshim` (new in run 4): he is KNEEL
- `thetriplelancealwaysleavesaclearpatch`: run 28: no clear 2 x 2 patch within 3 blocks of the target
- `quillcasterfanhasgaps`: the middle quill missed whoever stood still
- `apulledkeyishammeredbackandtheholdletsgo` (new in run 4): he is KNEEL
- `everyactnodeshowsinthetree`: Nodes loaded with no display (is the icon an item?): [exile_core:construction/stoneworks, exile_core:husbandry/parlour, exile_core:husbandry/
- `archivistwakeskeeperwhosedeathopensdescent`: the Keeper's Hall was not lit as a working forge before it cooled: Census[works=9, warmWorks=9, fires=5, litFires=0, molten=9
- `followingthewayfinderopensactsonetothree`: The Wayfinder keeps naming exile_core:landfall/route_food, which waits on [c0: landfall/hunt not loaded, c0: foraging/mushrooms
- `subsumeholdsthespentandanucleusblowspitsthemout`: the spent player was never gulped
- `stumpbruteheavesatthefarthest`: it dug in 0 ticks
- `ringhornstamplifts`: the stamp missed the player in its ring
- `aburstrollpassesthroughabeam`: a beam stops at a player standing in it: STOPPED
- `anoctavepartlyreturnedleavesbellsthatsolo`: the hoop breaks even when beams were missed
- `anoctavewhollyreturnedstunstheheart`: the cascade ran and the hoop broke: done false, heart free false
- `thepushedpacktriesdoors`: a shardling of a plain night opens doors
- `crankwakesitfromthemound`: the mound was never heaped
- `fanspareshoneyandcurtain`: the wind never reached the player beside the honey
- `hollowtakesabrokenpatternagain`: in Hollow, 40 ticks after the break, a fresh Take marks where the player then stands: null
- `syzygystrikesonlyinsideitslane`: still charging
- `bonebreakerstonelandsonitsshadow`: its stone missed whoever stood on the shadow
- `dustskipperpouncesonitsmark`: it landed 2.783297447487712 from its mark
- `thefarrimisinthefight`: the curtain sealed round null
- `warderplateturnsblowsfromthefront`: the blow it turned did not crack the plate
- `refightpaysonlytherepeattable`: the boss dropped no minecraft:copper_ingot
- `vinesfindthedugin`: no sprout at the bottom of the hole
- `thehoistreturnsafallenplayer`: the hoist never hooked them
- `gloomskinkreelsitsmarkin`: its throat swelled 10 ticks
- `spittergumsetsandburnsoff`: set gum did not hold whoever stood in it: null
- `thornbackballpricksitsstriker`: a blow on the ball did not prick its striker
- `brokenvanehasnolance` (new in run 4): no pose for the vane
- `moonramchargelaunches`: its charge never met its prey
- `mendermendsuntilitisstruck`: it bent to its bandmate 1 ticks
- `lastloosebellfallingstartsthefalter`: the last loose bell fell and it did not falter
- `pyrekitedrivesfiredownitslane`: the fire did not reach the player in its lane
- `stoppedtimehangsanarrowandletsitfly` (new in run 4): a released arrow did not fly on
- `thecoilsgapclosesasitgoes`: the gap is open when the coil lands
- `alousecrustsabaresegmentover`: the bare segment was not found
- `snappinganypegfreeshergrip`: a peg snapped and she still holds them
- `thekeeperoftidestakesnothinginwater`: the hall did not flood
- `eachbosspaysitsmodifieronlyindissonant`: tolling_ring: its first Dissonant kill did not pay one crystal
- `thewindingkeyclicksfivetimesandsweepsonce`: Didn't succeed or fail within 100 ticks
- `craterbreaksbygradeandawipemendsit`: Expected Air, got Forge Stone at 12975781,-59,7981081 (relative: 2,1,3) (t=0)
- `thecallyokesthreeenginesunderonebar`: a second wind-up was let through over the first
- `ridertellsthenstoops`: its stoop struck nobody standing still in the open
- `canyonleaperspringsontoitsmark`: it landed 3.094416106119752 from its mark
- `walkingoutoftheringissafe`: hit 1 times after walking out of the ring
- `splitcellpoursgrubsunlesssealed`: an open cell poured 0 grubs
- `vohrstringbranchesonthedodge`: her first string has not ended: []
- `nobodyfallstothevoid`: the void kept them

**Why runs 1 and 2 failed (the analysis that led to the decision):** the features for other worlds (Aether, Twilight Forest,
Rocketnautics' moon, The Sift) could take `neoforge:mod_loaded` conditions like Wilderness's 345 other guarded files,
but Wilderness's own Overworld biomes place features built from Create, Quark, Alpine Whispers and Immersive Weathering
blocks (`alpine_tundra`, `sinkwater_karst`, `loess_bluffs`, `tepui`, `saltcrust_flats` and others list them directly),
and Frontier's `stillwork` biome lists the Create cogwheel features. Those biomes need those mods. Two ways to give the
GameTest runs (Frontier's and Wilderness's) a world:
1. Pin the 14 mods and their libraries (Create with Flywheel and Ponder, Quark with Zeta, Immersive Weathering with
   Moonlight, The Aether with its libraries, ...) as `localRuntime` in both builds, as Lens pins its worldgen stack.
2. Run them against an installed instance's `mods/` (as Lens's `-PlensPack` / `lensJars` does), leaving out our own
   jars the projects already bring.
The scan that found the chains is reproducible: every configured feature naming another mod's ids, the placed features
on them, and the biomes and biome modifiers that use those.

### exile-commons

Run 1 (`gametest-exilecraft-exile-commons-20261213-203046.log`): 77 ran, 63 passed, 14 failed. Not yet triaged
(each needs a debug run); grouped by what they touch:
- **Yards and theft:** `takingfromtownstockpileyardwithwitnessreportstheftandmarksitem` and
  `takingfromownstockpileisnothing` ("could not rope ... yard": `Ropes.ropeYard` refused the posts, so a post could
  not stand or the area touched another yard), `breakingayardcartistheft`, `drawingayardcartoffthetownsgroundistheft`
  (town safety stays 50), `leadingatownscowoffitsgroundisrustling`.
- **Papers and tolls:** `aforgedpaperisshownatthestop`, `atollwritistakenorseenthrough`.
- **Trade:** `goodsatownisshortofbuymoreacrossthecounter` (16c either way), `animportisdearerthanatitssourceandnamesit`,
  `akeeplevelchangesthenextdaysflow`.
- **Towns and townsfolk:** `onlysettlersandvillagesfoundtowns`, `withnohallthemarkethourisspentathome` (leashed 7
  blocks off), `anunhappytownspersonmovestothehappiertown`, `scriptgreetingsmatchspeakerandcontext` (Blood Moon
  greeting).

### exile-legends

Run 1 (`gametest-exilecraft-exile-legends-20261213-203812.log`) stopped at mod loading: Legends runs Frontier, which
now requires Wilderness, and a project's `localRuntime` does not carry over (#1994). Legends and Tinkers now load
Wilderness and the pinned worldgen mods (2d77d5b9c). Note: Gradle reported that run as BUILD SUCCESSFUL; read the
log, not the exit code.

Run 2 could not download Spawn's jar (Modrinth's CDN timed out; it answered again minutes later). Run 3 stopped at
mod loading: Immersive Weathering's mods.toml requires Moonlight, which Modrinth does not list; pinned (b7a93192d),
and every other pinned jar's required mods, read from the jars themselves, are met.

Run 4 (`gametest-exilecraft-exile-legends-20261213-214702.log`, under load 120 from other work): 121 ran, 86 passed,
35 failed. The Frontier and Wilderness worldgen loaded with the pins.

**Fixed (the harness was wrong):** `acryptsdeadriseandthelastgiveskeys`, `bothroadsendwiththeirdeeds`,
`acryptthatgainsagravegrowsbyoneburial`, `thegateopensontheanswerandonnothingelse` ("no delves dimension"): vanilla's
GameTestServer bakes its dimensions against an empty registry, so no datapack dimension exists in a GameTest server.
`GameTestDimensionsMixin` passes the datapack's stems, as the real servers do (85f066f37; not yet compiled).

**Still failing, not yet triaged (each needs a debug run), grouped:**
- **Raids and sieges:** `aloudtollcallsthelongtollanditswavesclimb` (8 vindicators, not 5),
  `arepeatafterawincomesbiggerandfirewarded` (8 pillagers, not 5: likely the same wave count),
  `amusterfoughttotheendiswon` (still under way), `siegeheraldsplantsstandardandreportsoutcome` (no loaded ground to
  muster on), `arunningmachineisloud`, `wreckerscomeashorealongthewholeshore`, `alisteningdrummarksthestretchithears`,
  `bombardstandsoffcallsguardandfiresshell`.
- **Tolls and booms:** `goodsinariddenchestboatpayasloosegoodsdo` (995 vs 1000), `ashortpurseleavestheboomdown`,
  `aladentravellerpaystheshareandtheboomlifts`.
- **Thieves, snares and cells:** `asnareholdsatownspersonbutnotamonster`, `amemberlaysasnareatitsfeet`,
  `athiefpassesaboundchestby`, `athiefdropswhatittookwhenkilled`, `acellmeetsbynightandtellsakneeler`.
- **Beasts and bosses:** `theeldergoesforthebiggeststack`, `theeldercannotblinkwhileitcarriesthestack`,
  `thestackfedtakeshalfwhileitsstacksmokes`, `aleadercarriesitsbarandgivesgraceafterabighit`,
  `aleaderpulledpastitsleashwalkshomeandheals`, `rosterloadsandlivinglairspawnsnamedbeastwithhistory` (0 beasts),
  `atakenhuntspawnsafreshquarryandpaysbyact` (no place in the quarry's biome `exile_wilderness:boundary_sea`).
- **Relics and banners:** `chalicepurifycleansesharmfuleffects`, `crowncommandbuffsvassalsandslowsfoes`,
  `idolhallowsearsundeadandbannersteadiesallies`, `bookrecallilluminatesandhornrallies` (effects not applied).
- **Towns and places:** `aburnttownreadsasitsdelve`, `afallentownsrecordisrewritten`, `astonenamesbothlands`,
  `adeepcampkeepsalastingtrader`.

## exile-tinkers

Run 1 (`gametest-exilecraft-exile-tinkers-20261213-230902.log`): 219 ran, 191 passed, 28 failed. The run sat for an
hour before the server started, waiting on a slow Modrinth download under load 200; the tests took under a minute.
Not yet triaged. Leads worth a first look: `copperfoldedwithsilvershowsitsrings` says the pack has no silver ingot
(content gap or a tag); `benchseatsringwithgeminaccessorypool` hit NeoForge's "data components must implement equals
and hashCode" check (a real code bug in a component record); `fullbonesetfoolsskeletonsuntilhit` asks a skeleton for
`generic.attack_damage`, which it may not have; `everynewgemloads` finds 42 of 56 gems;
the two controller tests drop 2 items where 1 is expected.

- `anunhushedkillisheard`: the sensor hears the kill (phase inactive, last frequency 0)
- `anvilandheatgates`: cold iron should crack where it is struck: NONE null
- `mountwardshieldsmountandrider`: the wearer mounts
- `wetrawhidewearsslower`: wet, about half the wear: 44
- `outcomesapplyandlockirreversibly`: STRIP_AFFIX removes exactly one affix
- `resonanceneedselectrum`: an electrum build carries Resonance
- `ragingarmorhitsharderwhenhurt`: the blow took 4.375, expected 4.25
- `stormcallcallslightning`: a crit in a thunderstorm calls lightning
- `electrumcarriesresonanceandsilverwards`: electrum ring carries Resonance for spell gems
- `abrokensmelterycontrollerkeepsitsmetal`: one drop, the controller (got 2)
- `bydaylightturnswiththesun`: by night: armour up, attack damage as it was
- `starforgeliftsonetrophymodifierandrefusessecond`: plain vise does not accept cross-archetype trophy
- `fullbonesetfoolsskeletonsuntilhit`: Can't find attribute minecraft:generic.attack_damage
- `abrokenfoundrycontrollerkeepsitsmetal`: one drop, the controller (got 2)
- `theviserepairsmodifiesswapsandnames`: the wooden head comes back
- `twojobsshowasrowsandoneheadtakesthehandsheatsandblows`: the first head is not made yet
- `rawcoppermeltsandcastsapickhead`: Melted 0 mB of null
- `visesetsandpriesgems`: below 20 a pried gem cracks to gem dust, got 0 minecraft:air
- `copperfoldedwithsilvershowsitsrings`: no silver ingot in the pack
- `foundringcarriestwoaccessoryaffixes`: adapted heirloom ring carries Apotheosis affixes
- `benchseatsringwithgeminaccessorypool`: Data components must implement equals and hashCode. Keep in mind they must also be immutable. Problematic class: class net.minecraf
- `araisedplatedshieldstopsablast`: each bearer has its shield raised
- `aknifefromtheslotflies`: a thrown knife is in the air
- `foundcrowncarriescommonpassiveaffix`: adapted heirloom crown carries its passive affix
- `ironrustswetunlessoiledandbronzeresists`: bronze resists by its makeup
- `everynewgemloads`: 56 new gems load, got 42: [exile_tinkers:corundum/white_sapphire, exile_tinkers:iron/pyrite, exile_tinkers:single/lapis_lazuli, exile_tinkers:single/p
- `agelcutslimedoesnotsplit`: no little slimes
- `ahushedkillsendsnovibration`: the sensor still hears other deaths (phase inactive, last frequency 0)

## exile-wilderness

Run 1 (`gametest-exilecraft-exile-wilderness-20261214-003815.log`): 49 ran, 47 passed, 2 failed. Not yet triaged.

- `thebladestandsinitsstone`: the blade's stand should stand in the stone.
- `thecoreflooropensonitsfarside`: falling through the Core's floor at 300, 0 should come up at -325, 0 facing north;
  got (-326.5, -57.0, 0.5) with yaw 180 (off by 1.5 blocks and facing south).

Still to run first: exile-command, exile-compat, exile-genomics, exile-scp, exile-ramps, exile-portals, manifold,
hbm-ntm, celestisynth (the other projects in the build with GameTests).

## Reruns after the reading fixes (2026-12-14, origin/main 0f91c33f9 + 6dd2171d9)

Built once (core, frontier, legends, commons, tinkers compiled clean). Harness: mock players now log out when their test
ends (6dd2171d9); Frontier's dev runtime has Neo Tinkers and Mantle. The barrier-cage clearing the triage suggested is
not done (needs care; a candidate for the next harness pass). The six Legends and Commons files Ian approved landing
(5d71aa580e) were NOT in this Legends rerun: Legends and Commons need another run with them.

| mod | ran | passed | failed | was |
|---|---|---|---|---|
| exile-core | 945 | 939 | 6 | 26 |
| exile-frontier | 395 | 374 | 21 | 69 |
| exile-legends | 121 | 98 | 23 | 35 (without the six held files) |
| exile-commons | | | | 14; rerun pending |
| exile-tinkers | | | | 28; rerun pending |

### exile-core still failing (`gametest-exilecraft-exile-core-20261214-010112.log`)

- `abuiltshellopensaroomwithitsports`: four cobblestone put in at item_in should reach the room: 4 refused, 0 in the room's chest
- `coffinrestwantsadarkbedbyday`: the roof's shadow reaches the bed
- `logginghusbandryandfarmingwavethreeperks`: Wheat beside carrots should count as companion planting
- `everyloadednodeshowsinthetree`: Nodes loaded with no display (is the icon an item?): [exile_core:spellcraft/blood_cauldron]
- `shiftclickwearsanaccessory`: the accessory is worn in the column
- `sealedseamgathersfiredamp`: a coal face in still air lets out firedamp: Pocket[methane=0.0, blackdamp=0.0]

### exile-frontier still failing (`gametest-exilecraft-exile-frontier-20261214-010424.log`)

- `weaponsstopattheline`: a killing blow left him: 4850.0, not 3637.5
- `afallatthelineendsthephase`: a Fall at the line left him in phase 1
- `abayfallsafteritslastkey`: half a key's health: crack 0
- `cogbouncestothewall`: it bounced 1 times
- `jetlandswheretheplayerstood`: the Regent has not landed
- `hobbleholdsitsstride`: counted still 12 ticks into its hobble (latch 13 ticks, longest wait 11)
- `bothfeetsbayisafall`: both feet's bay fell and he is KNEEL
- `onefootsbaybringshimlow`: one foot's bay fell and he is KNEEL
- `thekilnburnsabayskeysuntilitsfiresarebeatenout`: no fire at BlockPos{x=14984101, y=-59, z=5928766}
- `thetollinghammerheadgoestomeleefighters`: every fighter still takes the material
- `airleechdrinksuntilstruck`: it hummed 14 ticks before latching
- `thetriplelancealwaysleavesaclearpatch`: run 28: no clear 2 x 2 patch within 3 blocks of the target
- `everyactnodeshowsinthetree`: Nodes loaded with no display (is the icon an item?): [exile_frontier:tolling_ring/casting]
- `subsumeholdsthespentandanucleusblowspitsthemout`: the spent player was never gulped
- `anoctavepartlyreturnedleavesbellsthatsolo`: the five bells whose beams came home burst, 0 did
- `anoctavewhollyreturnedstunstheheart`: all eight bells burst, 0 did
- `crankwakesitfromthemound`: the mound was never heaped
- `hollowtakesabrokenpatternagain`: in Hollow, 40 ticks after the break, a fresh Take marks where the player then stands: null
- `curtainturnsreversesandpeels`: the curtain turned 0.0 degrees in 40 ticks
- `lastloosebellfallingstartsthefalter`: the last loose bell fell and it did not falter
- `eachbosspaysitsmodifieronlyindissonant`: tolling_ring: its first Dissonant kill did not pay one crystal

### exile-legends still failing (`gametest-exilecraft-exile-legends-20261214-012404.log`)

- `aburnttownreadsasitsdelve`: an ancient ruin's lights are out
- `chalicepurifycleansesharmfuleffects`: chalice removes poison
- `acryptsdeadriseandthelastgiveskeys`: the strongbox stands in the deepest risen room
- `afallentownsrecordisrewritten`: after its spell it may be settled again
- `crowncommandbuffsvassalsandslowsfoes`: vassal answers crown with Resistance
- `idolhallowsearsundeadandbannersteadiesallies`: banner clears weakness from levies
- `goodsinariddenchestboatpayasloosegoodsdo`: the traveller rides the boat
- `asnareholdsatownspersonbutnotamonster`: the villager should be held
- `athiefpassesaboundchestby`: the thief should rob the chest
- `ashortpurseleavestheboomdown`: unpaid, the boom stays down: pay or go round
- `bookrecallilluminatesandhornrallies`: horn rallies nearby allies with speed
- `wreckerscomeashorealongthewholeshore`: a landing on the land side: BlockPos{x=-1387239, y=-60, z=-14076010}
- `aboomacrossthewaterclosesthelandingsbehindit`: a boom across the whole harbour should close every landing, got [BlockPos{x=-1387212, y=-54, z=-14076038}]
- `aloudtollcallsthelongtollanditswavesclimb`: wave six should bring the fifth's vindicators a step up: 8 of 5
- `arepeatafterawincomesbiggerandfirewarded`: wave one should bring 5 pillagers, not 8
- `aladentravellerpaystheshareandtheboomlifts`: a tolled boom stands down
- `amemberlaysasnareatitsfeet`: the first snare should be laid
- `arunningmachineisloud`: a loudest invasion first marches on the running machine
- `athiefdropswhatittookwhenkilled`: Expected Iron Ingot item at -1387249,-58,-14075995 (relative: -2,2,-2) (t=401)
- `amusterfoughttotheendiswon`: still under way
- `acellmeetsbynightandtellsakneeler`: the member should be at the meeting by night, but is leashed to BlockPos{x=-1387240, y=-58, z=-14075971}
- `aleadercarriesitsbarandgivesgraceafterabighit`: a player in grace takes no hit from the leader
- `aleaderpulledpastitsleashwalkshomeandheals`: walking home, it heals

## First runs of the other mods

- **exile-compat:** 26 ran, all 26 passed (`gametest-exilecraft-exile-compat-20261214-005938.log`).
- **exile-command:** 162 tests started; the server crashed with `IllegalStateException: Missing test structure:
  exile_command:empty` (a test names a template `exile_command:empty` that does not exist; the harness or the test's
  template name is wrong). 14 had failed before the crash (`gametest-exilecraft-exile-command-20261214-004623.log`):

- `atownspreptablekeepsitsfreeinlaywhenbrokenorcarriedoff`: the town's prep table should come inlaid for its order
- `atownlackingasmithyraisesoneinitsworkshopquarterandasmithworksit`: the workshop is still going up
- `atownlackingakitchenraisesonefittedwithapreptableandacookworksit`: the workshop is still going up
- `atownlackingafoodprephouseraisesonefittedwithapreptableandacookworksit`: the workshop is still going up
- `abuilderraisesaplannedwallfromthestores`: Expected Polished Diorite, got Air at 6464166,-59,8241191 (relative: 3,1,10) (t=601)
- `ahaulersetsdownabarrelonanemptystockpile`: the set-down barrel should hold the logs, has 0
- `aplanneddoorisraisedasbothhalvesfromoneitem`: Expected Birch Door, got Air at 6464218,-59,8241281 (relative: 4,1,10) (t=601)
- `aminerwithnopickwaitsandsaysso`: the miner should wait for a pick, is IDLE
- `ataggedturretisraisedwithitsblockentity`: Expected Musket Turret, got Air at 6464185,-59,8241371 (relative: 5,1,10) (t=601)
- `ahaulerfillsthestockpilesbarrelbeforethestores`: the logs should be in the stockpile's barrel, has 0
- `awoodlotpeggedtosprucereplantsanoakstumpwithspruce`: Expected Spruce Sapling, got Oak Log at 6464166,-59,8241352 (relative: 3,1,9) (t=1201)
- `afarmersowsgrowsandharvestsafieldintotheoutcrate`: Expected Wheat Crops, got Air at 6464198,-59,8241349 (relative: 1,1,6) (t=2401)
- `amasonpavesaroadoverarisewitharamp`: the road should be paved at x 1
- `aminerdigsapitwithitsrampandsealsthewater`: the pit should be dug out at BlockPos{x=6464233, y=-55, z=8241363}

- Not yet run: exile-genomics, exile-scp, exile-ramps, exile-portals, manifold, hbm-ntm, celestisynth.

## Reruns, pass 2 (2026-12-14 evening, main e38de1701: the six approved files and the Starborn Mossback Engine)

One compile of core, frontier, legends, commons and tinkers: clean (the Mossback Engine compiles).

| mod | ran | passed | failed | before |
|---|---|---|---|---|
| exile-core | 945 | 940 | 5 | 6 |
| exile-commons | 77 | 67 | 10 | 14 |
| exile-legends, exile-tinkers, exile-frontier | - | - | not run | blocked, see below |

**Blocked:** these three load Exile Wilderness, whose compile fails in this checkout:
`BiomeLandmarksGameTest` names `LandmarkKind.KELP_CUTTERS_RAFT`, but the working copy of `LandmarkKind.java` holds
another session's uncommitted edit made before 7226265b1 (the sea landmarks), so it lacks about 20 lines main has
(the eight sea landmarks, MOORING_SPIRE, STARWATCH_DOME, TRENCH_WHALE_CACHE). That session must bring main's lines
into its working copy; then rerun legends, tinkers and frontier (the Mossback Starborn tests are in frontier's).

### exile-core still failing (`gametest-exilecraft-exile-core-20261214-172025.log`)

- `abuiltshellopensaroomwithitsports`: four cobblestone put in at item_in should reach the room: 4 refused, 0 in the room's chest
- `coffinrestwantsadarkbedbyday`: the roof's shadow reaches the bed
- `logginghusbandryandfarmingwavethreeperks`: Wheat beside carrots should count as companion planting
- `everyloadednodeshowsinthetree`: Nodes loaded with no display (is the icon an item?): [exile_core:spellcraft/blood_cauldron]
- `shiftclickwearsanaccessory`: the accessory is worn in the column

### exile-commons still failing (`gametest-exilecraft-exile-commons-20261214-171848.log`)

- `takingfromtownstockpileyardwithwitnessreportstheftandmarksitem`: could not rope a town yard
- `takingfromownstockpileisnothing`: could not rope player's stockpile
- `aforgedpaperisshownatthestop`: a paper made out to this town was not offered
- `leadingatownscowoffitsgroundisrustling`: a cow leashed in town is the town's; one leashed out of town is the player's
- `goodsatownisshortofbuymoreacrossthecounter`: Grain should buy more where the town has none: 16c short, 16c with plenty
- `animportisdearerthanatitssourceandnamesit`: Out of grain, the importer offers none and says when more is due
- `onlysettlersandvillagesfoundtowns`: a lone villager should keep its post (home there, no bedroom in town)
- `ashopkeeperkeepsthemarkethourinthehall`: At work time the herder should be leashed to BlockPos{x=12837022, y=-58, z=-2540767} within 14, but is leashed to BlockPos{x=12837025, y=-58, z=-2540767} withi
- `akeeplevelchangesthenextdaysflow`: with the keep level cleared, the surplus should go: []
- `apostkeeperkeepsthemarkethourattheirpost`: at the market hour a post keeper should be leashed to their post BlockPos{x=12837010, y=-58, z=-2540751} within 7, but is leashed to BlockPos{x=12837010, y=-

## Reruns, pass 3 (2026-12-14 night, main 180621235; LandmarkKind.java set to main's copy on Ian's call)

| mod | ran | passed | failed | before |
|---|---|---|---|---|
| exile-frontier | 398 | 374 | 24 | 21 (395 ran; now with MossbackStarbornGameTest) |
| exile-legends | 121 | 107 | 14 | 23 |
| exile-tinkers | 219 | 209 | 10 | 28 |
| exile-command | 162 | 144 | 18 | crashed (missing `exile_command:empty`); now no crash |

### exile-frontier (`gametest-exilecraft-exile-frontier-20261214-180611.log`)

- `weaponsstopattheline`: a killing blow left him: 4850.0, not 3637.5
- `aresetgivestheforkbackandsinksthemirrors`: one Mended Fork lies by the stone, found 0
- `afallatthelineendsthephase`: a Fall at the line left him in phase 1
- `abayfallsafteritslastkey`: half a key's health: crack 0
- `dissonantclusterstandstwocurtains`: phase 1, curtains 0
- `cogbouncestothewall`: it bounced 1 times
- `withnobodyintheroomhegoeshomeandheals`: with nobody in the room for 200 ticks he is home
- `iterationoneisuntouchableandclearstheroom`: under 30% he is in phase 3, was 1
- `hobbleholdsitsstride`: counted still 12 ticks into its hobble (latch 13 ticks, longest wait 11)
- `bothfeetsbayisafall`: both feet's bay fell and he is KNEEL
- `onefootsbaybringshimlow`: one foot's bay fell and he is KNEEL
- `thekilnburnsabayskeysuntilitsfiresarebeatenout`: no fire at BlockPos{x=-1479847, y=-59, z=-3059665}
- `thetollinghammerheadgoestomeleefighters`: every fighter still takes the material
- `airleechdrinksuntilstruck`: it hummed 14 ticks before latching
- `thetriplelancealwaysleavesaclearpatch`: run 28: no clear 2 x 2 patch within 3 blocks of the target
- `everyactnodeshowsinthetree`: Nodes loaded with no display (is the icon an item?): [exile_frontier:tolling_ring/casting]
- `riftliftssurfaceblockanddropsonclose`: a surface stone block lifted around the open rift
- `anoctavepartlyreturnedleavesbellsthatsolo`: the five bells whose beams came home burst, 0 did
- `anoctavewhollyreturnedstunstheheart`: all eight bells burst, 0 did
- `crankwakesitfromthemound`: the mound was never heaped
- `hollowtakesabrokenpatternagain`: in Hollow, 40 ticks after the break, a fresh Take marks where the player then stands: null
- `halfhealthdrinksitunder`: half health never started the Drink
- `lastloosebellfallingstartsthefalter`: the last loose bell fell and it did not falter
- `eachbosspaysitsmodifieronlyindissonant`: tolling_ring: its first Dissonant kill did not pay one crystal

### exile-legends (`gametest-exilecraft-exile-legends-20261214-182730.log`)

- `acryptsdeadriseandthelastgiveskeys`: the strongbox stands in the deepest risen room
- `bothroadsendwiththeirdeeds`: rest road completes
- `afallentownsrecordisrewritten`: after its spell it may be settled again
- `goodsinariddenchestboatpayasloosegoodsdo`: the traveller rides the boat
- `aburnttownreadsasitsdelve`: an ancient ruin's lights are out
- `arunningmachineisloud`: a loudest invasion first marches on the running machine
- `athiefpassesaboundchestby`: the thief should rob the chest
- `ashortpurseleavestheboomdown`: unpaid, the boom stays down: pay or go round
- `aladentravellerpaystheshareandtheboomlifts`: a tolled boom stands down
- `athiefdropswhatittookwhenkilled`: Expected Iron Ingot item at -11781132,-58,7703004 (relative: -2,2,-2) (t=401)
- `aleadercarriesitsbarandgivesgraceafterabighit`: a player in grace takes no hit from the leader
- `aleaderpulledpastitsleashwalkshomeandheals`: walking home, it heals
- `rosterloadsandlivinglairspawnsnamedbeastwithhistory`: on-screen beast raid should spawn the raiding beast
- `wreckerscomeashorealongthewholeshore`: chunk [-736327, 481444] is still loading

### exile-tinkers (`gametest-exilecraft-exile-tinkers-20261214-190754.log`)

- `anunhushedkillisheard`: the sensor hears the kill (phase inactive, last frequency 0, death cry frequency 15, in #vibrations true, cancelled on the bus false, chunks ticking true)
- `mountwardshieldsmountandrider`: the wearer mounts (a mount event is cancelled: false, the horse is alive: true, in the level: true)
- `ragingarmorhitsharderwhenhurt`: the blow took 4.375, expected 4.25 (unplated 4.0, factor 1.0625 at 10.0 of 20.0)
- `starforgeliftsonetrophymodifierandrefusessecond`: plain vise does not accept cross-archetype trophy; taken by StationWork, station recipes [tconstruct:tools/modifiers/ability/throwing (input 0), tcons
- `theviserepairsmodifiesswapsandnames`: the pickaxe is named
- `twojobsshowasrowsandoneheadtakesthehandsheatsandblows`: the first head is not made yet
- `rawcoppermeltsandcastsapickhead`: Melted 0 mB of null [crucible in the world true, removed false, charge 2 minecraft:raw_copper, melt share 0.0, under it Block{minecraft:campfire}[burn=0,facing=
- `aknifefromtheslotflies`: a thrown knife is in the air (thrower at (1.26848875E7, -59.0, -1.28778825E7) in minecraft:overworld, thrown tools in the level [])
- `agelcutslimedoesnotsplit`: no little slimes, found [minecraft:slime size 2 (the one killed) at BlockPos{x=12684894, y=-58, z=-12877861} lived 40]; the killed one: health 1.0, removed fals
- `ahushedkillsendsnovibration`: the sensor still hears other deaths (phase inactive, last frequency 0, death cry frequency 15, in #vibrations true, cancelled on the bus false, chunks ticking t

### exile-command (`gametest-exilecraft-exile-command-20261214-191301.log`)

- `atownspreptablekeepsitsfreeinlaywhenbrokenorcarriedoff`: the town's prep table should come inlaid for its order
- `atownlackingasmithyraisesoneinitsworkshopquarterandasmithworksit`: the workshop is still going up
- `atownlackingakitchenraisesonefittedwithapreptableandacookworksit`: the workshop is still going up
- `atownlackingafoodprephouseraisesonefittedwithapreptableandacookworksit`: the workshop is still going up
- `ahaulersetsdownabarrelonanemptystockpile`: the set-down barrel should hold the logs, has 0
- `aplanneddoorisraisedasbothhalvesfromoneitem`: Expected Birch Door, got Air at 5345983,-59,14342936 (relative: 4,1,10) (t=601)
- `aminerwithnopickwaitsandsaysso`: the miner should wait for a pick, is IDLE
- `ahaulerfillsthestockpilesbarrelbeforethestores`: the logs should be in the stockpile's barrel, has 0
- `awoodlotpeggedtosprucereplantsanoakstumpwithspruce`: Expected Spruce Sapling, got Oak Log at 5345931,-59,14343007 (relative: 3,1,9) (t=1201)
- `afarmersowsgrowsandharvestsafieldintotheoutcrate`: Expected Wheat Crops, got Air at 5345963,-59,14343004 (relative: 1,1,6) (t=2401)
- `amasonpavesaroadoverarisewitharamp`: the road should be paved at x 1
- `aminerdigsapitwithitsrampandsealsthewater`: the pit should be dug out at BlockPos{x=5345998, y=-55, z=14343018}
- `crewedgunorderedfrompostfiresattarget`: Command Post VOLLEY order accepted by gun crew without a bow, got 0
- `astampedstorehouseisraisedfrombarrelsandtypedastorehouse`: exile_command:stamp/storehouse is still going up
- `astampedsmithyandmillreporttheirfeaturesandopenthetowntier`: the template exile_command:stamp/smithy should stand on flat town ground at BlockPos{x=5345997, y=-58, z=14343145}
- `atownraisesaconvertedbuildingonunevengroundwithitspointswired`: the building is still going up
- `acapturedroomisstampedandraisedalike`: the copy is still going up
- `atownshortabedroomraisesahouseinitsquarterandanewcomermovesin`: the raised house should give the room ledger a free bedroom on its lot

## Reruns, pass 4: the wave built to Ian's answers (2026-12-14 night, main 702f7ec15)

Merged origin/main through 4e7eb63a0. One build of every mod needed four compile fixes, landed: TownShop's lambda takes
a copy of the markup (78d1b8035); wardens use `canDrownInFluidType` since `canBreatheUnderwater` is final (702f7ec15);
Tinkers registers MetalTraits' modifiers on the mod bus in its constructor (e9e84cfe0); RoomCatalogTest counts 59 rooms
with the Quay House (dfcf80106). exile-rules: 2451 tests, 0 failed. Rust (libs/annal): all pass. Commons and Legends
unit tests pass.

| mod | ran | passed | failed | before | new failures |
|---|---|---|---|---|---|
| exile-core | 945 | 939 | 6 | 5 | `warmspringwarmsthesnowbesideit` |
| exile-commons | 84 | 76 | 8 | 10 | `acellsbedgivesashivanditslockgivesanescapeartistatdawn`, `aguardstopsawantedplayer` |
| exile-frontier | 410 | 390 | 20 | 24 | `globfiregoesoutafterareload`, `jetlandswheretheplayerstood`, `watchlampcountstartsoverwhenstruckorblind` |
| exile-legends | 127 | 114 | 13 | 14 | `aposterisheldaskedaboutanditsleaderbroughtinalive` |
| exile-tinkers | 226 | 215 | 11 | 10 | `anentangledtoolsendsitsdropstoitscontainer` |

### exile-core

- `warmspringwarmsthesnowbesideit`: chunk [178374, -104046] is still loading
- `abuiltshellopensaroomwithitsports`: four cobblestone put in at item_in should reach the room: 4 refused, 0 in the room's chest
- `coffinrestwantsadarkbedbyday`: the roof's shadow reaches the bed
- `logginghusbandryandfarmingwavethreeperks`: Wheat beside carrots should count as companion planting
- `everyloadednodeshowsinthetree`: Nodes loaded with no display (is the icon an item?): [exile_core:spellcraft/blood_cauldron]
- `shiftclickwearsanaccessory`: the accessory is worn in the column

### exile-commons

- `takingfromtownstockpileyardwithwitnessreportstheftandmarksitem`: could not rope a town yard
- `takingfromownstockpileisnothing`: could not rope player's stockpile
- `aforgedpaperisshownatthestop`: a paper made out to this town was not offered
- `leadingatownscowoffitsgroundisrustling`: a cow leashed in town is the town's; one leashed out of town is the player's
- `goodsatownisshortofbuymoreacrossthecounter`: Grain should buy more where the town has none: 32c short, 32c with plenty
- `aguardstopsawantedplayer`: the guard has not stopped the wanted player
- `acellsbedgivesashivanditslockgivesanescapeartistatdawn`: at the first dawn the lock gives
- `onlysettlersandvillagesfoundtowns`: a lone villager should keep its post (home there, no bedroom in town)

### exile-frontier

- `weaponsstopattheline`: a killing blow left him: 4850.0, not 3637.5
- `afallatthelineendsthephase`: a Fall at the line left him in phase 1
- `abayfallsafteritslastkey`: half a key's health: crack 0
- `cogbouncestothewall`: it bounced 1 times
- `jetlandswheretheplayerstood`: the Regent has not landed
- `withnobodyintheroomhegoeshomeandheals`: with nobody in the room for 200 ticks he is home
- `hobbleholdsitsstride`: counted still 12 ticks into its hobble (latch 13 ticks, longest wait 11)
- `bothfeetsbayisafall`: both feet's bay fell and he is KNEEL
- `onefootsbaybringshimlow`: one foot's bay fell and he is KNEEL
- `thekilnburnsabayskeysuntilitsfiresarebeatenout`: no fire at BlockPos{x=7753731, y=-59, z=3555262}
- `thetollinghammerheadgoestomeleefighters`: every fighter still takes the material
- `airleechdrinksuntilstruck`: it hummed 14 ticks before latching
- `everyactnodeshowsinthetree`: Nodes loaded with no display (is the icon an item?): [exile_frontier:tolling_ring/casting]
- `anoctavepartlyreturnedleavesbellsthatsolo`: the five bells whose beams came home burst, 0 did
- `anoctavewhollyreturnedstunstheheart`: all eight bells burst, 0 did
- `crankwakesitfromthemound`: the mound was never heaped
- `globfiregoesoutafterareload`: the Regent has not ticked
- `watchlampcountstartsoverwhenstruckorblind`: its last count ran 0 ticks
- `lastloosebellfallingstartsthefalter`: the last loose bell fell and it did not falter
- `eachbosspaysitsmodifieronlyindissonant`: tolling_ring: its first Dissonant kill did not pay one crystal

### exile-legends

- `aburnttownreadsasitsdelve`: an ancient ruin's lights are out
- `acryptsdeadriseandthelastgiveskeys`: the strongbox stands in the deepest risen room
- `afallentownsrecordisrewritten`: after its spell it may be settled again
- `bothroadsendwiththeirdeeds`: rest road completes
- `goodsinariddenchestboatpayasloosegoodsdo`: the traveller rides the boat
- `ashortpurseleavestheboomdown`: unpaid, the boom stays down: pay or go round
- `arunningmachineisloud`: a loudest invasion first marches on the running machine
- `aposterisheldaskedaboutanditsleaderbroughtinalive`: alive should pay 1200, paid 1362
- `aladentravellerpaystheshareandtheboomlifts`: a tolled boom stands down
- `athiefpassesaboundchestby`: the thief should rob the chest
- `aleadercarriesitsbarandgivesgraceafterabighit`: a player in grace takes no hit from the leader
- `aleaderpulledpastitsleashwalkshomeandheals`: walking home, it heals
- `rosterloadsandlivinglairspawnsnamedbeastwithhistory`: on-screen beast raid should spawn the raiding beast

### exile-tinkers

- `anunhushedkillisheard`: the sensor hears the kill (phase inactive, last frequency 0, death cry frequency 15, in #vibrations true, cancelled on the bus false, chunks ticking true)
- `anentangledtoolsendsitsdropstoitscontainer`: Expected stacks sent whole to be 2, but was 1
- `mountwardshieldsmountandrider`: the wearer mounts (a mount event is cancelled: false, the horse is alive: true, in the level: true)
- `ragingarmorhitsharderwhenhurt`: the blow took 4.375, expected 4.25 (unplated 4.0, factor 1.0625 at 10.0 of 20.0)
- `starforgeliftsonetrophymodifierandrefusessecond`: plain vise does not accept cross-archetype trophy; taken by StationWork, station recipes [tconstruct:tools/modifiers/ability/throwing (input 0), tcons
- `theviserepairsmodifiesswapsandnames`: the pickaxe is named
- `twojobsshowasrowsandoneheadtakesthehandsheatsandblows`: the first head is not made yet
- `rawcoppermeltsandcastsapickhead`: Melted 0 mB of null [crucible in the world true, removed false, charge 2 minecraft:raw_copper, melt share 0.0, under it Block{minecraft:campfire}[burn=0,facing=
- `aknifefromtheslotflies`: a thrown knife is in the air (thrower at (5650323.5, -59.0, 2025262.5) in minecraft:overworld, thrown tools in the level [])
- `agelcutslimedoesnotsplit`: no little slimes, found [minecraft:slime size 2 (the one killed) at BlockPos{x=5650282, y=-58, z=2025291} lived 40]; the killed one: health 1.0, removed false, 
- `ahushedkillsendsnovibration`: the sensor still hears other deaths (phase inactive, last frequency 0, death cry frequency 15, in #vibrations true, cancelled on the bus false, chunks ticking t

## Reruns, pass 5: reading pass 6 (2026-12-14 night, main f59c144f8)

Merged origin/main through reading pass 6 (5f738b8a8); one build of every mod was clean, no compile errors. Frontier
and Legends dev runtimes now load Exile Tinkers with Neo Tinkers, Neo Mantle, Apotheosis, Placebo and Apothic
Attributes (one shared list, `exileTinkersRuntimeMods` in gradle/worldgen-dev-mods.gradle; f59c144f8). It pulled in
nothing else and both mods loaded.

| mod | ran | passed | failed | before |
|---|---|---|---|---|
| exile-core | 945 | 943 | 2 | 6 |
| exile-commons | 84 | 79 | 5 | 8 |
| exile-frontier | 410 | 406 | 4 | 20 |
| exile-legends | 127 | 124 | 3 | 13 |
| exile-tinkers | 226 | 222 | 4 | 11 |
| exile-command | 162 | 148 | 14 | 18 |

Still failing, with the messages the new prints give:

### exile-core
- `asplitterdiesintotwo`: a splitter should die into two, got 0
- `skyopeningsweepsgasout`: the sealed working holds gas: Pocket[methane=0.0, blackdamp=0.0]

### exile-commons
- `ashopkeeperkeepsthemarkethourinthehall`: At the market hour the herder should be leashed to BlockPos{x=7548656, y=-58, z=14966016} within 2, but is leashed to BlockPos{x=7548653, y=-58, z=14966016} within 12.0
- `ashopkeeperkeepstheirshopwhileitissoldout`: The jobless keep no shop
- `withnohallthemarkethourisspentathome`: At the market hour the herder should keep to their spot 4 to 12 blocks from home BlockPos{x=7548683, y=-58, z=14966016} within 7, but is leashed to BlockPos{x=7548683, y=-58, z=14966016} within 12.0
- `akeeplevelchangesthenextdaysflow`: with the keep level cleared, the surplus should go: []
- `apostkeeperkeepsthemarkethourattheirpost`: at the market hour a post keeper should be leashed to their post BlockPos{x=7548653, y=-58, z=14966032} within 7, but is leashed to BlockPos{x=7548653, y=-58, z=14966032} within 12.0

### exile-frontier
- `thekilnburnsabayskeysuntilitsfiresarebeatenout`: no fire at BlockPos{x=-2572229, y=-59, z=-2341345}: [-9,0,-27 burnt:firestarter on minecraft:oak_planks can stand] [0,0,-28 burnt:firestarter on minecraft:oak_planks can stand] [9,0,-27 burnt:firestarter on mine
- `hollowtakesabrokenpatternagain`: in Hollow, 40 ticks after the break, a fresh Take marks where the player then stands: null
- `halfhealthdrinksitunder`: half health never started the Drink
- `watchlampcountstartsoverwhenstruckorblind`: behind a wall it gave up on tick 1 of 10 [count 0, over true; lamp tick 63, health 9.240475, cold false, still false, lamp level 15, broken true, sees its mark false, eye (-2572237.5, -55.40901594143772, -2341190.118

### exile-legends
- `athiefpassesaboundchestby`: the thief should rob the chest (the thief alive at BlockPos{x=-2, y=2, z=-2}, lived 401 ticks, its chunk ticks entities true, holds 0 minecraft:air, its role THIEF, path done false, its target null, the bound chest at BlockPos{x=3,
- `athiefdropswhatittookwhenkilled`: Expected Iron Ingot item at 11531542,-58,-13409669 (relative: -2,2,-2) (t=401)
- `formerselfneverduplicatesplayergear`: carries copied weapon

### exile-tinkers
- `asonicwardtakesafifthofftheboomperpiece`: one piece takes a fifth off: 15.0 vs 8.0
- `ragingarmorhitsharderwhenhurt`: the blow took 4.375, expected 4.25 (the same plate without Raging 4.0, no plate 4.0, factor 1.0625 at 10.0 of 20.0 before the blow and 10.0 of 20.0 after; the plate's materials [MaterialVariant{tconstruct:scorched_stone}, Materi
- `theviserepairsmodifiesswapsandnames`: the pickaxe is named (it reads 'Copper Pickaxe', its custom name null, in the jaws 1 tconstruct:pickaxe with modifiers [ModifierEntry{tconstruct:haste,level=1}, ModifierEntry{tconstruct:cultivated,level=2}, ModifierEntry{t
- `aknifefromtheslotflies`: a thrown knife is in the air (thrower at (5232813.5, 0.0, 974088.5) in minecraft:overworld, alive false, 101 ticks after the throw, the technique running on them null, thrown tools in the level [])

### exile-command
- `atownlackingasmithyraisesoneinitsworkshopquarterandasmithworksit`: the workshop is still going up (step 177 of 195, 89 spots waiting on builders, 44 skipped, plan book 1374/2048, origin loaded true, the stores lack {}; builders: [MENDER/BUILDING at -53, 1, -7,
- `atownlackingakitchenraisesonefittedwithapreptableandacookworksit`: the workshop is still going up (step 482 of 673, 192 spots waiting on builders, 167 skipped, plan book 1374/2048, origin loaded true, the stores lack {minecraft:oak_stairs=17, minecraft:oak_pla
- `atownlackingafoodprephouseraisesonefittedwithapreptableandacookworksit`: the workshop is still going up (step 0 of 123, ground not ready, 71 spots waiting on builders, 0 skipped, plan book 1374/2048, origin loaded true, the stores lack {}; builders: [MENDER/FE
- `abuilderraisesaplannedwallfromthestores`: Expected Polished Diorite, got Air at -1019908,-59,-3459373 (relative: 3,1,10) (t=601)
- `aplanneddoorisraisedasbothhalvesfromoneitem`: Expected Birch Door at 4, 1, 10, got Block{minecraft:air}: the plan book still plans its lower half and still plans its top, the stores hold 2 of 2 doors [MENDER/FETCHING at 0, 1, -3, holding 0 minecraft:air, hour
- `ataggedturretisraisedwithitsblockentity`: Expected Musket Turret, got Air at -1019889,-59,-3459193 (relative: 5,1,10) (t=601)
- `afarmersowsgrowsandharvestsafieldintotheoutcrate`: the harvest should be in the out crate, has 0 [DISTRICT/IDLE at -9, 1, -11, holding 0 minecraft:air, hour 4000, ticking chunk true]
- `aminerdigsapitwithitsrampandsealsthewater`: the pit should be dug out at -2, 5, -6 (layer 0), holds Block{minecraft:stone} [DISTRICT/VISITING at -30, 3, 0, holding 0 minecraft:air, hour 4000, ticking chunk true]
- `crewedgunorderedfrompostfiresattarget`: Command Post VOLLEY order accepted by gun crew without a bow, got 0 (the golem is in the world: true, a unit: true, the gun is in the world: true)
- `astampedstorehouseisraisedfrombarrelsandtypedastorehouse`: exile_command:stamp/storehouse is still going up (no work under way, the site not complete; builders: [MENDER/IDLE at -37, 0, -4, holding 0 minecraft:air, hour 10602, ticking chunk false] [MENDER/WAITI
- `astampedsmithyandmillreporttheirfeaturesandopenthetowntier`: the template exile_command:stamp/smithy should stand on flat town ground at BlockPos{x=-1019842, y=-58, z=-3459074} (footprint Rect[x0=-1019844, z0=-3459076, x1=-1019839, z1=-3459071]: 1 columns off
- `atownraisesaconvertedbuildingonunevengroundwithitspointswired`: the building is still going up (step 0 of 108, ground not ready, 120 spots waiting on builders, 0 skipped, plan book 1524/2048, origin loaded true, the stores lack {}; builders: [MENDER/FETCHING a
- `acapturedroomisstampedandraisedalike`: the copy is still going up (no work under way, the site not complete; builders: [MENDER/IDLE at 24, 0, -5, holding 0 minecraft:air, hour 7806, ticking chunk false] [MENDER/IDLE at -14, 0, 14, holding 0 minecraft:air, hour
- `atownshortabedroomraisesahouseinitsquarterandanewcomermovesin`: the raised house should give the room ledger a free bedroom on its lot: 1 free in town, the ledger whole true, lot Rect[x0=-1019914, z0=-3459052, x1=-1019904, z1=-3459042] of exile_command:seljuk/
