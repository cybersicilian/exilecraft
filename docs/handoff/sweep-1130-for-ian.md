# Issue sweep, 30 Nov night: what waits on Ian

The sweep ran compile-only under the test hold (`~/.cache/exile-game-slot.hold`). Every issue below has its code on
main and stays open only until its GameTest runs or Ian makes the call. Defaults taken are recorded in
[design-calls-sweep-1130.md](../progression/design-calls-sweep-1130.md); each issue's comment names its commit.

## GameTests to run

Run through the game slot (`-I tools/game-slot/game-slot.init.gradle`). An issue closes when its tests pass.

| Issue | Commit | Flags | Tests |
|---|---|---|---|
| #972 Soulsight | — | | `AlchemyVerbsGameTest.soulsightLightsTheHostileOnes` |
| #1169 ash air | — | | `AreaExposureGameTest.ashAirDosesInTheDeltasUnlessRoofedOrMasked` |
| #744 brew length | — | | `BrewLastingGameTest.brewStrengthLengthensTheDrink` |
| #1115 pollution | — | | `PollutionGameTest.forestClearsFasterThanStone` |
| spell bonus | — | `-PwithMagic` | `SpellBonusGameTest.channelingStrengthensSpellHits` |
| #1233, #1220, #1274, #1280 machine wrench | — | `-PwithIntegratedFarming` | batch `exile_machine_wrench` (8 tests), `DiagnoseGameTest.aWrenchDiagnosesFromEngineeringSixty` |
| #1239 faction standing | e1aa77b7 | | `FactionGameTest.giftsWinAFriendAndAKillLosesIt`, `aWaryMemberLeavesTheTownBeUntilStruck` |
| #1236 pelts | 22375e53 | | `PeltGameTest.aPeltedKillGivesItsPelt`, `aPeltTansAndDriesIntoARug` |
| #1126 salt line | af512cd0 | | `SaltLineGameTest.saltSprinklesAJoinedLine`, `zombieFindsNoPathAcrossTheLine`, `rainWashesTheLineAway` |
| #1284 kobold bands | c74182c4 | | `SnareGameTest.aSnareHoldsATownspersonButNotAMonster`, `aMemberLaysASnareAtItsFeet`; `/legends raid` at a swamp town |
| #1240 Drowned Muster | 7c0f1679 | | `InvasionGameTest.aMusterFromTheWaterRisesOnTheSeaSide`; a sea town in game |
| #1150-#1153 Angler nodes | 1b511511, 9501b44b, 94bcc34a, 8f05b99e | rebuild the Tide fork jar, `-PwithTide` | `TackleGameTest.aLureClipsOnOnlyWithLureMaking`, `aLureWearsInsteadOfBeingEaten`, `flyCastingAimsAtTheWaterInSight`, `flyCastingTargetsTheFishInHand`, `NightLinesGameTest.aRodHolderSetsALineOverWater`, `aBaitedLineHaulsOneFish`, `LegendSeekerGameTest.legendSeekerMarksAFilledMap`, `aWaterSignKeepsToItsDepth` |
| #1130 boss levers | 25ee986c | | `BossLeverGameTest.keeperQuenchedByPouredWater`, `keeperSteamedByIceBelowTheGlow`, `regentChokedByACappedStack`, `orreryGustBlockedByAWallOrABody` |
| #1166 invasion leaders | 5c19869b | | `InvasionLeaderGameTest.aLeaderCarriesItsBarAndGivesGraceAfterABigHit`, `aLeaderPulledPastItsLeashWalksHomeAndHeals`, `theStackfedTakesHalfWhileItsStackSmokes` |
| #1127 lab reagents | 132659b5 | `-PwithChemLib` | `ChemistryReagentsGameTest` (3) and the alchemy GameTests that read the roster |
| #1155 Wixie | e7392b32 | | `WixieGameTest.wixieCraftsButNeverBrews` |
| #1291 lodestone portal | aa2a3a51 | `-PwithMagic` | `LodestonePortalGameTest` (4; the Nether stands in for the Moon) |
| #1172 Wreckers, target block, sour rain | 042a21f3 | | `InvasionGameTest.wreckersComeAshoreAlongTheWholeShore`, `aTargetMachineCracksAndIsLost`, `AreaExposureGameTest.sourRainDosesUnderAnOpenStormOverSmog` |
| #1165 boss catch | 794435f8 | rebuild the Tide fork jar, `-PwithTide -PwithAquamirae` | `BossCatchGameTest.theMazeMotherComesUpAtTheBobber` |
| #1171 Long Toll | 420d3823 | | `InvasionTollGameTest.aLoudTollCallsTheLongTollAndItsWavesClimb` |
| #1295 harbour boom | 9fa1e7db | | `InvasionGameTest.aBoomAcrossTheWaterClosesTheLandingsBehindIt`; the shore lights on a heralded night |
| #1281 faction envoys | bdf7c35a | | `EnvoyGameTest.aFriendlyTownTakesInAnEnvoyWhoseShopClosesAtHostile`, `RoleGameTest.aHintedMobWorksAsAMedic` (exile_command) |
| #1282 faction recruits | 08779d7f | Alex's Caves, Exile Command | batch `exile_legends_recruits`: `RecruitGameTest.anAlliedTownEnlistsAFighterPaidInWants`, `aRecruitGoesHomeUnfedOrWhenTheTownFallsBelowAllied`, `aRecruitInASquadEatsFromItsSquadsCrate` |
| #1049 squads | 05cb0b6f | | `SquadGameTest.aSquadSoldierIsFedAndPaidFromItsCrate`, `aSoldierLeavesItsSquadAfterThreeDryDays`, `aGolemServesForNothing`, `squadsSurviveSavingAndTheirMembersUnloading`; the squads table in a client |
| #1170 the Deep | a5cb4a74 | | `DeepGameTest.aSealedRoomAtDepthHoldsAir`, `aLightBroughtDownLiftsTheDarkDeep`; the submarine on a tour |
| #1299 air tank, sounding | 8f16c261 | rebuild the Tide fork jar | `BreathingTankGameTest.aTankOfAirGivesBackLostBreath`, `aTankOfTheWrongFluidGivesNoBreath` (exile-tinkers), `DeepGameTest.aSoundingReadsTheBandFromADivingBell` |
| #1122 elements by flame | bc9aa6f8 | | `ElementChartGameTest.firstCopperIngotIsolatesCopperOnce`, `hearthFlameNamesCopperOnlyWhenLit`, `resoniumGlimpseShowsAQuestionMark`, `isolatingPotassiumClearsFogAtPotash` |
| #1184 apothecary | 5e020ed9 | `-PwithTwilight` for the rack test | `ApothecaryGameTest.theRoomJoinsByTagAroundTheCauldron`, `aRepeatTakesItsMakingsOffTheShelves`, `herbsDriedInTheRoomPayAlchemy` |
| #1301 wire socket modes | 14f655ab | | `WireGameTest.aSocketShowsItsSidesMode`; click a wired side's modes with a wrench in hand |
| #1303 overclock mark | 544539f1 | `-PwithIntegratedFarming` | `MachineWrenchGameTest.anOverclockedMachineShowsItsStrain`; a cog past 256 RPM, under, stopped |
| #1219 3D brew map | d58810c8 | | `AlchemyDepthGameTest` (5: `reagentsWalkOnlyVertically`, `everyNodeSitsAtItsReagentsDepthWithinItsMap`, `everyNodeCanStillBeBrewed`, `anOldRememberedRecipeIsReSolvedOnLogin`, `aLoneReagentRisesOverTheCentre`), `ChemistryReagentsGameTest.elementSaltsAlsoRiseOrSink`; screenshots of a raised node, a sunk node and an overlap |
| #1029 turnabout | 3d408202 | | `AlchemyVerbsGameTest.turnaboutReadiesARestingBreeder` (coax waits on #1310) |
| #1048 volley, shield wall | 97956279 | | `RtsGameTest.volleyRainsOnAnEmptySpot`, `shieldWallBlocksAnArrow`, `volleyRefusedOffTheTownsLand` |
| #1020 health ceiling | 2bb7f23a | | `HealthCeilingGameTest.regentAndScaledOrreryPassVanillaCeiling`; in a boot, `/attribute <regent> minecraft:generic.max_health get` prints 1400 |
| #1189 lab block art | 73e22220 | | look in a client: the retort's beak slopes down into the receiver; the checklist is on the issue (contact sheet `docs/art/chemists-lab.png`) |
| #1310 keystone herbs | a8a0e42c | | `KeystoneHerbGameTest.herbsBloomOnlyOnTheirMoment`, `coaxOpensAHerbWhateverTheHour` |
| also | | | `RememberedBrewsGameTest` (4), `CooksTableWorkGameTest.aTownspersonCooksFromCrateToCrate`, `AlchemyBaseFillGameTest`, `StumpWoodsGameTest`, `SkillsGameTest` |

Looks in game: the rod holder's tilt and the legend map icon (#1152, #1153); the grottol mix, Goety's Delight
feasts and Tide's Fishing 46 lock (#1134); AE2 spatial IO and an Outpost Deed on the Moon (#1132).

## Calls with no default

- #1278: Light Bulb Addon pylons (spool wire, 128-block spans) beside IE MV wire: keep both, cut the pylon line, or pylons as decor?
- #1274: Overclock's gesture (off-hand wrench, empty main hand?) and whether over-speed skips every pair that includes the marked block.
- #1280: what Jiggle becomes.
- #1285: Deep One barter as trade: give Exile Legends a compile-only Alex's Caves dependency and its own mixin, or an Exile Compat mixin that posts a Core event?
- #1164 call 3 and #1170 call 2 (world-and-events and bosses thin spots): #1170 is being built on the doc's default.
- Tide's info overlay puts depth numbers on the HUD ("-57 m, Deep band 4", #1299): a second exception beside the compass bar, or a wordless gauge?
- #1302: Twilight Delight's 13 ice creams stay hidden, or move onto Trail&Tales' ice bucket?
- #1296 Terra Curio: keep its 94 stat-only accessories cut, or bring some back as prefabs (you once asked for 150+ Terraria accessories)? Builder accessories: keep or cut? Trail&Tales' curd block as a second cheese? Ironwood: cut, or gate at Act 7?

- #1219 call 1 (reagents walk only vertically, the default): the six fantasy reagents no longer carry a brew 18 units out to their far regions, so herbs must steer there (7-10 additions); and quicklime, magnetite and mercury no longer move across the plan, so #1122's fog patches for calcium, iron and mercury clear only the already-clear centre. Keep it, or keep reagents' outward legs and add the vertical one (one function, `roster_path` in gen_alchemy.py)?

- #1186: is the smithy a room of its own, Tinkers-side appliances, or dropped (Tinkers owns smithing)?
- #1185: should the Arcana study's shelves fill a glyph when Ars's scribe's table already pulls makings from within 6 blocks?
- #1310: where gravebell grows until the Dissonance exists (`#c:is_spooky` stands in); rainleaf opens in deserts during rain weather; a coaxed flower stays open until picked.

## Defaults to confirm or change

- #1083 Luck's silver amounts; #1259 First Aid's knockdown notice kept once per world; #1266 Engineering spares parts.
- #1284: wary towns draw kobold bands; the snare holds 3 s and does no damage.
- #1240: 0.5 a night, 7-day cooldown; 2 abyssmarine per Deep One; Macaw's iron portcullis as the harbour gate; rivers aren't seaside.
- #1150-#1153: a lure lasts 64 fish; night lines roll 22000-23000 with the setter online and train no one; fly casts reach 24 blocks with a 4x bite for the fish in the off hand; legend signs at any hour.
- #1130: does a snowball count as cold? the stand-in damper is a trapdoor, not a held crank; the Warden's plan now lets wool and soundproof glass halve noise.
- #1166: Smog Night's leader is a behemoth biter (or a new soot-wraith); the Cinder Host is built before its Arsonist and cinder pitch; the stack's pollution line is 0.25.
- #1131: the Kiln opens on Blazing held a day (#462 had Starfire); add a "weather" lens to check_problems?; the Tower's magic road is slow (about 33M mana a pulse).
- #1127: magnetite dust is iron oxide; verdigris's path doubles back; tin, sodium and nitrogen get no salt row.
- #1132, #1291: 100 R a crossing from the traveller's pool; the rocket road's lens is move; AE2 spatial IO is the third road; a same-dimension lodestone is refused; anyone may bind a frame; creative pays.
- #1134: unholy fabric cut (a prefab unholy set would bring it back); sculk gates grottol into diamond at Act 6.
- #1288: verdigris makes cyan dye (green is the alternative).
- #1172: Wreckers drop gunpowder; their crews are drowned and tortured souls; sour rain doses 0.003/s at pollution 0.25; the Sour Moon waits on #13.
- #1165: lures esca, Ship Graveyard Echo, lanternfish; Cornelia on moon phases 7, 0, 1; no Fishing gate and no XP; the Hullbreaker is fished only from an air pocket in the Abyssal Chasm.
- #1171: keep the Long Toll (call 3, option a); loudness 4.5, 15% a wave to wave 15, coin pay, no leader, 3-day cooldown.
- #1295: shore lights stand in for the Lighthouse landmark; the vanilla chain counts as a boom.
- #1281: an envoy's shop reopens once standing leaves hostile; first-guess wares at 20-150 copper; envoys open their shop directly; a killed envoy returns after 3 days.
- #1282: enlist by a sneaking hand-over; 4 recruits per faction per town; Goety's summons left to squads.
- #1049: a crateless squad's wage comes from coin in the stores near home; the soldier rate is a 1.0 multiplier on the station wage; split and merge keep names and crates as described on the issue.
- #1170: call 2 option (a); inner-ring deep oceans dose at band 1 too (Core has no ring test); pressure sickness is a sixth sickness cured by sleeping in a sealed room, with no brew.
- #1122: 50 XP for isolating an element, 8 for its first flame; any way of getting it counts; which first drops glimpse the other five Starfall elements; Na, N, Sn, Ag and Au clear no fog.
- #1184: herbs still dry in 2 minutes (Act 0 tea); no apothecary table, the cauldron is the hub.
- #1301, #1303: copper-in, steel-out, brass-both sockets; a stopped overclocked machine shows nothing.
- #1029: turnabout readies a resting breeder (no animal sexes exist); keep, cut or rewrite?
- #1048: wall shields wear like a player's; the wall only blocks; facing snaps to the compass; ranks behind keep their stance; F and B only in the README, not on screen.
- #1020: the max-health ceiling is 1,000,000 (AttributeFix's), so boss coin drops grow with real health past 1024.
