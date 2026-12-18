package com.cybersicilian.exile_frontier;

import com.cybersicilian.exile_frontier.bestiary.BestiaryCheck;
import com.cybersicilian.exile_frontier.boss.FoundryKeeperEntity;
import com.cybersicilian.exile_frontier.boss.GaleOrreryEntity;
import com.cybersicilian.exile_frontier.boss.OrreryPlanetEntity;
import com.cybersicilian.exile_frontier.boss.TollingBellEntity;
import com.cybersicilian.exile_frontier.boss.TollingRingEntity;
import com.cybersicilian.exile_frontier.boss.Recurrence;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.foundry.CaretakerEntity;
import com.cybersicilian.exile_frontier.foundry.CryoWake;
import com.cybersicilian.exile_frontier.foundry.DescentDrop;
import com.cybersicilian.exile_frontier.foundry.FoundryClearing;
import com.cybersicilian.exile_frontier.foundry.FoundrySpawnTable;
import com.cybersicilian.exile_frontier.foundry.FoundrySpawns;
import com.cybersicilian.exile_frontier.foundry.FoundryStone;
import com.cybersicilian.exile_frontier.foundry.FoundryWorld;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_frontier.world.CutDrops;
import com.cybersicilian.exile_frontier.world.NetherPortalLockout;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import org.slf4j.Logger;

/**
 * Exile Frontier: the pack's Terraria-style track. Town folk who move into rooms you build, summonable
 * progression bosses, and Frontier biomes. See the pack plan's Frontier sections for the design.
 */
@Mod(ExileFrontier.MOD_ID)
public final class ExileFrontier {
    public static final String MOD_ID = "exile_frontier";
    public static final Logger LOG = LogUtils.getLogger();

    public ExileFrontier(IEventBus modBus, ModContainer container) {
        FrontierRegistries.register(modBus);
        com.cybersicilian.exile_frontier.boss.StarStreak.register(modBus);
        com.cybersicilian.exile_frontier.boss.thrummother.ThrumRegistry.register(modBus); // her curtain of bees
        com.cybersicilian.exile_frontier.foundry.BreakerLoot.register(modBus);
        com.cybersicilian.exile_frontier.boss.BossLoot.register(modBus); // first-kill and per-player boss loot (#2730)
        com.cybersicilian.exile_frontier.ziggurat.ZigguratRegistry.register(modBus);
        com.cybersicilian.exile_frontier.boss.mossback.MossbackRegistry.register(modBus);
        com.cybersicilian.exile_frontier.boss.Tempering.register(modBus); // the Starborn Plate, every returned boss's part (#3380)
        com.cybersicilian.exile_frontier.boss.dreadlich.DreadLichRegistry.register(modBus); // the Sepulchre's lids, lectern and Register (#3201)
        com.cybersicilian.exile_frontier.boss.lichlord.LichLordRegistry.register(modBus); // the Fortress of Solitude's throne, court and Signets
        com.cybersicilian.exile_frontier.boss.hollowstar.HollowRegistry.register(modBus); // the Hollow Star's Nullium and motes (#3200)
        com.cybersicilian.exile_frontier.boss.leviathan.LeviathanRegistry.register(modBus); // the Sapper Leviathan (#2999)
        com.cybersicilian.exile_frontier.boss.archon.ArchonRegistry.register(modBus); // the Archon's Key (#3223)
        com.cybersicilian.exile_frontier.boss.foreman.ForemanRegistry.register(modBus); // the Crane Foreman (#3000)
        com.cybersicilian.exile_frontier.boss.prism.PrismRegistry.register(modBus); // the Belfry's mirrors (#3101)
        com.cybersicilian.exile_frontier.boss.echoes.EchoRegistry.register(modBus); // the Echoes' shard stone (#3111)
        com.cybersicilian.exile_frontier.boss.harrier.HarrierRegistry.register(modBus); // the Iron Harrier (#3001)
        com.cybersicilian.exile_frontier.boss.anu.AnuRegistry.register(modBus); // the Weighing Hall and the Canopic Heart (#3099)
        com.cybersicilian.exile_frontier.boss.concord.ConcordRegistry.register(modBus); // the Concord Engine and its dais (#2074)
        com.cybersicilian.exile_frontier.boss.hundredcar.HundredcarRegistry.register(modBus); // the Hundredcar and its Sounding Charge (#3078)
        com.cybersicilian.exile_frontier.boss.escapement.EscapementRegistry.register(modBus); // the Winding Key and its keyhole (#3453)
        com.cybersicilian.exile_frontier.boss.tyrant.TyrantRegistry.register(modBus); // Fulgurium wire, for the breaker stands (#3453)
        com.cybersicilian.exile_frontier.boss.wyrm.WyrmRegistry.register(modBus); // the Starfire lure and its Casting Stone (#3459)
        com.cybersicilian.exile_frontier.boss.cannon.CannonRegistry.register(modBus); // the Stellar Cannon's frame, chargers and keys (#1962)
        com.cybersicilian.exile_frontier.boss.selenarch.SelenarchGuard.listen(); // the Shelf's fight blocks and dig rule (#2425)
        com.cybersicilian.exile_frontier.moon.MoonFauna.register(modBus);
        com.cybersicilian.exile_frontier.wilds.WildFauna.register(modBus); // wall skinks, rootlings, thornbacks, stonewasps, ash kites (#2487)
        com.cybersicilian.exile_frontier.wilds.LandfallFauna.register(modBus); // Act 0: tide scuttlers, ember moths, Knocker, Gleaner, Gloamhound (docs/plans/mob-rosters.md)
        com.cybersicilian.exile_frontier.wilds.RingFauna.register(modBus); // Acts 1-2: Pitfiller, birds, mirejaws, Reedmare, Hookburr, wights, Flitterfang, Dronehorn (docs/plans/mob-rosters.md wave 2)
        com.cybersicilian.exile_frontier.wilds.RimekinFauna.register(modBus); // Act 3: Rimeling, Whiteout, Icebreaker, Rime Mother (docs/plans/mob-rosters.md waves 3-4)
        com.cybersicilian.exile_frontier.wilds.CanopyFauna.register(modBus); // Act 3: Strangler, Thorn Piper, Coppermite (docs/plans/mob-rosters.md waves 3-4)
        com.cybersicilian.exile_frontier.wilds.CastingsFauna.register(modBus); // Act 4: Cast Husk, Pourer, Mouldmaker, Clinker, Drop Hammer (docs/plans/mob-rosters.md waves 3-4)
        com.cybersicilian.exile_frontier.wilds.CinderFauna.register(modBus); // Act 5: Emberling, Soot Chanter, Scoria Back, Fire Eater (docs/plans/mob-rosters.md waves 3-4)
        com.cybersicilian.exile_frontier.wilds.MothNight.register(); // Act 0's event: a moonless night and three campfires (#3521)
        com.cybersicilian.exile_frontier.reach.ReachFauna.register(modBus);   // Act 10 Reach mobs (#3299)
        com.cybersicilian.exile_frontier.wardens.Wardens.register(modBus); // the Artificer automata: Winder, Watchlamp, Usher, Doorward (#3486)
        com.cybersicilian.exile_frontier.galerider.GaleRiders.register(modBus); // storm-riding fliers (#2702)
        com.cybersicilian.exile_frontier.ampeel.AmpEels.register(modBus); // Act 3 electric-draining sea mob (#3377)
        com.cybersicilian.exile_frontier.boss.kaplan.KeepGarrison.register(modBus); // Kaplan's Keep's colliers (#1944)
        com.cybersicilian.exile_frontier.boss.cannon.VigilDead.register(modBus); // the Vigil's acolytes and revenants (#1961)
        com.cybersicilian.exile_frontier.boss.kaplan.KaplanDrops.register(modBus); // his parts' drops (#2835)
        com.cybersicilian.exile_frontier.sandswimmer.SandSwimmers.register(modBus); // the desert's sand-swimmer (#2183)
        com.cybersicilian.exile_frontier.dissonance.Shardlings.register(modBus); // the shardling and variant flags (#2182)
        com.cybersicilian.exile_frontier.dissonance.DiscordHearts.register(modBus); // the hearts and her call (#3004)
        com.cybersicilian.exile_frontier.dissonance.Harmonizers.register(modBus); // tunes sour ground back (#3005)
        com.cybersicilian.exile_frontier.dissonance.SourGround.register(modBus); // the sour ground and its spread (#3003)
        com.cybersicilian.exile_frontier.dissonance.SourWilds.register(modBus); // spires, glassed trees, rifts, swell vents, tuning posts
        com.cybersicilian.exile_frontier.dissonance.SourMoon.register(); // the Sour Moon's push and door-trying shardlings (#1172)
        com.cybersicilian.exile_frontier.dissonance.SourVeins.register(modBus); // the chasms' blood-ruby lining and the hive crust below
        com.cybersicilian.exile_frontier.dissonance.SourChasms.register(modBus); // the deep chasms and their arteries (structure)
        com.cybersicilian.exile_frontier.boss.dreadqueen.DreadHalls.register(modBus); // the Hall of Standards (structure, #3113)
        com.cybersicilian.exile_frontier.starwake.StarwakeGround.register(modBus); // Act 8's alien counter-biome (#2288)
        com.cybersicilian.exile_frontier.eldritch.OutsideStone.register(modBus); // the End's outside palette and restyle (#2380)
        com.cybersicilian.exile_frontier.boss.ooze.OozeRegistry.register(modBus); // the Ooze Regent's glob, corks, film, weight
        com.cybersicilian.exile_frontier.boss.layer.LayerRegistry.register(modBus); // fights laid over mobs not ours, and their shots (#2292)
        com.cybersicilian.exile_frontier.boss.warden.WardenRegistry.register(modBus); // the Warden rework: bell, buds, drops (#2292)
        com.cybersicilian.exile_frontier.boss.wither.WitherRegistry.register(modBus); // the Wither rework: the Tithe Court, brands, drops (#2293)
        com.cybersicilian.exile_frontier.boss.dragon.DragonRegistry.register(modBus); // the Ender Dragon rework: winches, the haul, drops (#2295)
        com.cybersicilian.exile_frontier.boss.aether.KeeperRegistry.register(modBus); // the four Meridian Keepers, laid over Integrated Aether's tagged mobs (#734)
        modBus.addListener(this::attributes);
        modBus.addListener(this::commonSetup);
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> {
            e.register(com.cybersicilian.exile_frontier.boss.TollingRingGameTest.class);
            e.register(com.cybersicilian.exile_frontier.boss.ArenaSealGameTest.class);
            e.register(com.cybersicilian.exile_frontier.world.PortalLockoutGameTest.class);
            e.register(com.cybersicilian.exile_frontier.foundry.FoundryGameTest.class);
            e.register(com.cybersicilian.exile_frontier.ziggurat.ZigguratGameTest.class);
            e.register(com.cybersicilian.exile_frontier.delver.DelverGameTest.class);
            e.register(com.cybersicilian.exile_frontier.boss.prism.PrismBeamGameTest.class); // the Prism's beam rules (#3101)
            e.register(com.cybersicilian.exile_frontier.boss.escapement.EscapementGameTest.class); // the Escapement's dial rules (#3144)
            e.register(com.cybersicilian.exile_frontier.boss.wyrm.CrucibleWyrmGameTest.class); // the Crucible Wyrm's ride and basin rules (#3145)
            e.register(com.cybersicilian.exile_frontier.boss.tyrant.ArcTyrantGameTest.class); // the Arc Tyrant's wheel and crown rules (#3146)
            e.register(com.cybersicilian.exile_frontier.boss.cannon.CannonGameTest.class); // the Cannon's chargers and shot (#1962)
            e.register(com.cybersicilian.exile_frontier.reach.StrikefieldsGameTest.class); // Strikefields Reach (#3299)
            e.register(com.cybersicilian.exile_frontier.reach.LongNoonGameTest.class); // Long Noon Reach (#3300)
            e.register(com.cybersicilian.exile_frontier.reach.GlassmeltGameTest.class); // Glassmelt Reach (#3301)
            e.register(com.cybersicilian.exile_frontier.reach.StillworkGameTest.class); // Stillwork Reach (#3302)
            e.register(com.cybersicilian.exile_frontier.reach.BrokenWorldGameTest.class); // Act 10 broken world (#2379)
            e.register(com.cybersicilian.exile_frontier.starwake.StarwakeSpreadGameTest.class); // Act 8 Starwake overwrite (#2288)
            e.register(com.cybersicilian.exile_frontier.eldritch.OutsideEndGameTest.class); // the End restyled (#2380)
            e.register(com.cybersicilian.exile_frontier.dissonance.SourMoonGameTest.class); // the Sour Moon's push (#1172)
            e.register(com.cybersicilian.exile_frontier.boss.RecurrenceRewardGameTest.class); // Recurrence Infinity Ingot drop (#3246)
            e.register(com.cybersicilian.exile_frontier.world.RoadEliteGameTest.class); // Via Romana night road elites (#3378)
        });

        NeoForge.EVENT_BUS.addListener(this::reloadListeners);
        TownspersonEntity.setBoundInteraction(com.cybersicilian.exile_frontier.foundry.BoundCaptives::interact);
        com.cybersicilian.exile_commons.resident.verbs.Verbs.register("exile_frontier:chart", new com.cybersicilian.exile_frontier.delver.ChartDeep());
        com.cybersicilian.exile_frontier.reach.ReachRepairVerb.install();   // Reach residents repair Reach gear (#3299)
        com.cybersicilian.exile_core.music.GroundMusic.setCompletedToll(level ->
                com.cybersicilian.exile_frontier.foundry.FoundryData.get(level.getServer()).hasFlag(TollingRingEntity.FLAG));
        com.cybersicilian.exile_commons.world.DailyTick.setArrivalFlagPredicate(
                (level, flag) -> com.cybersicilian.exile_frontier.foundry.FoundryData.get(level.getServer()).hasFlag(flag));
        // Rescued residents lodge in the Wake Hall's lodge until the player gives them a town (#2483).
        com.cybersicilian.exile_commons.resident.Lodgings.setBeds(com.cybersicilian.exile_frontier.foundry.WakeLodge::beds);
        NeoForge.EVENT_BUS.register(NetherPortalLockout.class);
        NeoForge.EVENT_BUS.register(com.cybersicilian.exile_frontier.world.SealedGateLock.class); // End frames wait for the gate's guardian (#1543)
        NeoForge.EVENT_BUS.register(CutDrops.class);
        NeoForge.EVENT_BUS.register(com.cybersicilian.exile_frontier.world.VerdigrisScrape.class); // scrape verdigris off the Wilds' patina boulders (#3395)
        NeoForge.EVENT_BUS.register(com.cybersicilian.exile_frontier.world.RoadElitePatrols.class); // night elites on Via Romana (#3378)
        NeoForge.EVENT_BUS.register(FoundryWorld.class);
        NeoForge.EVENT_BUS.register(com.cybersicilian.exile_frontier.foundry.ColdRoom.class); // the hatch, the Archon's wake, his room's stone (#3221)
        NeoForge.EVENT_BUS.register(com.cybersicilian.exile_frontier.boss.archon.ArchonAttacks.class); // blocks placed in his room go back at the Count's zero (#3112)
        NeoForge.EVENT_BUS.register(com.cybersicilian.exile_frontier.boss.echoes.EchoArena.class); // Nullium unmakes blocks placed in an Echo's fight (#3111)
        NeoForge.EVENT_BUS.register(com.cybersicilian.exile_frontier.boss.RegentCourt.class); // the Regent's Forge on the Nether's axis (#1594)
        NeoForge.EVENT_BUS.register(com.cybersicilian.exile_frontier.delver.DelverCaptive.class);
        NeoForge.EVENT_BUS.register(DescentDrop.class);
        NeoForge.EVENT_BUS.register(com.cybersicilian.exile_frontier.foundry.AscentDoorway.class);
        NeoForge.EVENT_BUS.register(FoundrySpawns.class);
        NeoForge.EVENT_BUS.register(FoundryStone.class);
        NeoForge.EVENT_BUS.register(CryoWake.class);
        com.cybersicilian.exile_core.character.Characters.handOverAt(CryoWake.AT_POD);   // sleepers hand over at the pods
        NeoForge.EVENT_BUS.register(FoundryClearing.class);
        // The clearing refuses starts through Exile Core's one structure veto, which the world map asks too (#1683).
        com.cybersicilian.exile_core.world.structure.StructureVetoes.register(FoundryClearing::refuses);
        NeoForge.EVENT_BUS.register(Resonance.class);
        NeoForge.EVENT_BUS.register(Recurrence.class);
        com.cybersicilian.exile_frontier.boss.BossCallTable.register(); // /exile boss <id>, sky and all (#2695)
        com.cybersicilian.exile_frontier.boss.BossScenes.init(); // falls for kill cams, S2, the vistas' stars (#1257)
        com.cybersicilian.exile_frontier.boss.cannon.CannonScene.init(); // S4 The Cannon's world events (#3251)
        com.cybersicilian.exile_core.credits.Credits.about(CryoWake::credit); // each player's Iteration in the credits
        // Observation's Weak Spot reads which part of a parted mob or boss breaks first (#2143).
        com.cybersicilian.exile_core.skills.ObservationPerks.weakSpots(e -> e instanceof com.cybersicilian.exile_frontier.boss.parts.Parted parted
                ? java.util.Optional.ofNullable(parted.weakSpot()) : java.util.Optional.empty());
        NeoForge.EVENT_BUS.register(com.cybersicilian.exile_frontier.wake.BossLadder.class);
        NeoForge.EVENT_BUS.register(com.cybersicilian.exile_frontier.boss.AttackDirector.class);
        for (Class<?> zigguratEvents : com.cybersicilian.exile_frontier.ziggurat.ZigguratRegistry.EVENTS) {
            NeoForge.EVENT_BUS.register(zigguratEvents);
        }
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private void attributes(EntityAttributeCreationEvent event) {
        event.put(FrontierRegistries.TOLLING_RING.get(), TollingRingEntity.createAttributes().build());
        event.put(FrontierRegistries.TOLLING_BELL.get(), TollingBellEntity.createAttributes().build());
        event.put(FrontierRegistries.FOUNDRY_KEEPER.get(), FoundryKeeperEntity.createAttributes().build());
        event.put(FrontierRegistries.SLAG_REGENT.get(),
                com.cybersicilian.exile_frontier.boss.SlagRegentEntity.createAttributes().build());
        event.put(FrontierRegistries.GALE_ORRERY.get(), GaleOrreryEntity.createAttributes().build());
        event.put(FrontierRegistries.ORRERY_PLANET.get(), OrreryPlanetEntity.createAttributes().build());
        event.put(FrontierRegistries.SPLINTER_MATRIARCH.get(),
                com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity.createAttributes().build());
        event.put(FrontierRegistries.SPLINTERLING.get(),
                com.cybersicilian.exile_frontier.boss.matriarch.SplinterlingEntity.createAttributes().build());
        event.put(FrontierRegistries.SPLINTER.get(),
                com.cybersicilian.exile_frontier.boss.matriarch.SplinterEntity.createAttributes().build());
        event.put(FrontierRegistries.VOHR_YM_TERAT.get(),
                com.cybersicilian.exile_frontier.boss.vohr.VohrYmTeratEntity.createAttributes().build());
        event.put(FrontierRegistries.THRUMMOTHER.get(),
                com.cybersicilian.exile_frontier.boss.thrummother.ThrummotherEntity.createAttributes().build());
        event.put(FrontierRegistries.GUARD_DRONE.get(),
                com.cybersicilian.exile_frontier.boss.thrummother.GuardDroneEntity.createAttributes().build());
        event.put(FrontierRegistries.OOZE_REGENT.get(),
                com.cybersicilian.exile_frontier.boss.ooze.OozeRegentEntity.createAttributes().build());
        event.put(FrontierRegistries.MOSSBACK_ENGINE.get(),
                com.cybersicilian.exile_frontier.boss.mossback.MossbackEngineEntity.createAttributes().build());
        event.put(FrontierRegistries.SELENARCH.get(),
                com.cybersicilian.exile_frontier.boss.selenarch.SelenarchEntity.createAttributes().build());
        event.put(FrontierRegistries.ANU.get(), com.cybersicilian.exile_frontier.boss.anu.AnuEntity.createAttributes().build());
        event.put(FrontierRegistries.DREAD_LICH.get(),
                com.cybersicilian.exile_frontier.boss.dreadlich.DreadLichEntity.createAttributes().build());
        event.put(FrontierRegistries.DREAD_QUEEN.get(), com.cybersicilian.exile_frontier.boss.dreadqueen.DreadQueenEntity.createAttributes().build());
        event.put(FrontierRegistries.DREAD_RIDER.get(), com.cybersicilian.exile_frontier.boss.dreadqueen.DreadRiderEntity.createAttributes().build());
        event.put(FrontierRegistries.GLEAM_CONSORT.get(),
                com.cybersicilian.exile_frontier.boss.consort.GleamConsortEntity.createAttributes().build());
        event.put(FrontierRegistries.GLEAMLET.get(), com.cybersicilian.exile_frontier.boss.consort.GleamletEntity.createAttributes().build());
        event.put(FrontierRegistries.ESCAPEMENT.get(),
                com.cybersicilian.exile_frontier.boss.escapement.EscapementEntity.createAttributes().build());
        event.put(FrontierRegistries.CRUCIBLE_WYRM.get(),
                com.cybersicilian.exile_frontier.boss.wyrm.CrucibleWyrmEntity.createAttributes().build());
        event.put(FrontierRegistries.ARC_TYRANT.get(),
                com.cybersicilian.exile_frontier.boss.tyrant.ArcTyrantEntity.createAttributes().build());
        event.put(FrontierRegistries.PRISM_CHOIR.get(),
                com.cybersicilian.exile_frontier.boss.prism.PrismChoirEntity.createAttributes().build());
        event.put(FrontierRegistries.ECHO_BELL.get(),
                com.cybersicilian.exile_frontier.boss.prism.EchoBellEntity.createAttributes().build());
        event.put(FrontierRegistries.HOLLOW_STAR.get(),
                com.cybersicilian.exile_frontier.boss.hollowstar.HollowStarEntity.createAttributes().build());
        for (var echo : java.util.List.of(FrontierRegistries.REMEMBERED_FALL, FrontierRegistries.BROKEN_CHORD, FrontierRegistries.FIRST_VOICE)) {
            event.put(echo.get(), com.cybersicilian.exile_frontier.boss.echoes.EchoEntity.createAttributes().build());
        }
        event.put(FrontierRegistries.ARCHON.get(), com.cybersicilian.exile_frontier.boss.archon.ArchonEntity.createAttributes().build());
        event.put(FrontierRegistries.KAPLAN.get(),
                com.cybersicilian.exile_frontier.boss.kaplan.KaplanEntity.createAttributes().build());
        event.put(FrontierRegistries.CARETAKER.get(), CaretakerEntity.createAttributes().build());
        event.put(FrontierRegistries.BOSS_PART.get(),
                net.saksolm.monsterexpansion.entity.custom.MonsterPartEntity.createAttributes().build());
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        if (ModList.get().isLoaded("terrablender")) {
            // Kept in its own class so TerraBlender's types only load when TerraBlender is present.
            event.enqueueWork(com.cybersicilian.exile_frontier.world.TerraBlenderCompat::registerRegions);
        } else {
            LOG.warn("TerraBlender is not installed, so Frontier biomes will not generate.");
        }
    }

    private void reloadListeners(AddReloadListenerEvent event) {
        event.addListener(new FoundrySpawnTable());
        event.addListener(new BestiaryCheck());
        event.addListener(com.cybersicilian.exile_frontier.foundry.WakeLogText.INSTANCE);
        event.addListener(com.cybersicilian.exile_frontier.foundry.LibraryShelves.INSTANCE);
        event.addListener(com.cybersicilian.exile_frontier.wake.BossLadder.INSTANCE);
        event.addListener(com.cybersicilian.exile_frontier.ziggurat.ZigguratThemes.INSTANCE);
    }
}
