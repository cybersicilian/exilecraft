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
| exile-frontier | | | | | |
| exile-commons | | | | | |
| exile-legends | | | | | |
| exile-tinkers | | | | | |
| exile-wilderness | | | | | |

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
