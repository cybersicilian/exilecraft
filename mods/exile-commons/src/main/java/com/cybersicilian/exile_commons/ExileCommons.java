package com.cybersicilian.exile_commons;

import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_commons.world.VillagerConversion;
import com.cybersicilian.exile_commons.world.Workplaces;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_core.character.Characters;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import com.cybersicilian.exile_commons.world.CoinDrops;
import com.cybersicilian.exile_commons.world.CommonsCommands;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.Keeping;
import com.cybersicilian.exile_commons.world.RoomViewNetwork;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * Exile Commons: settlements, their market and people, the four coins, and chunk keeping paid by the economy.
 * The economy itself is plain Java in economy/, town/, keeping/ and room/; this class wires it into the game.
 */
@Mod(ExileCommons.MOD_ID)
public final class ExileCommons {
    public static final String MOD_ID = "exile_commons";
    public static final Logger LOG = LogUtils.getLogger();

    public ExileCommons(IEventBus modBus, ModContainer container) {
        CommonsRegistries.register(modBus);
        com.cybersicilian.exile_commons.world.WorkSitePois.register(modBus); // core trades' sites on Exile Core's blocks
        com.cybersicilian.exile_commons.town.MoodModifiers.register(com.cybersicilian.exile_commons.town.Affinities::offset);
        com.cybersicilian.exile_commons.world.TownTopics.register(new com.cybersicilian.exile_commons.world.TownLessons()); // paid lessons (docs/station-work.md)
        com.cybersicilian.exile_commons.world.TownTopics.register(new com.cybersicilian.exile_commons.world.HireTalk()); // hire for a day (#2508)
        com.cybersicilian.exile_commons.world.TownTopics.register(new com.cybersicilian.exile_commons.world.ScribeResets()); // a Scribe rewrites one skill's perks for coin (#1823)
        com.cybersicilian.exile_core.progress.ProgressGroups.register("town", p -> com.cybersicilian.exile_commons.world.SettlementData
                .get(p.getServer()).townAt(p.serverLevel(), p.blockPosition())
                .filter(t -> t.member(p) || t.accounts.containsKey(p.getUUID())) // a citizen: charter holder, housemate or account holder
                .map(t -> t.settlement.id.toString())); // shared nodes (#262)
        com.cybersicilian.exile_commons.world.Tenancies.init();
        com.cybersicilian.exile_commons.world.RefusalNotes.init(); // refusals as Ledger objectives (#26)
        com.cybersicilian.exile_commons.world.HiredHands.init();   // hired hands follow, fight and report their death (#2508)
        com.cybersicilian.exile_commons.world.Escorts.init();   // townsfolk hired to lead you somewhere and walk home (#2764)
        com.cybersicilian.exile_commons.world.TownShop.init();   // counter gifts and deals (#2508), everyday errands (#2279)
        com.cybersicilian.exile_commons.world.Humblebrag.init();   // townsfolk who see you work a skill at 99 (#2104)
        com.cybersicilian.exile_commons.world.NightWatch.init();   // Watchkeeping: a night on a town's walls or roofs (#1008)
        com.cybersicilian.exile_commons.world.Overhearing.init();   // Gossip: two townsfolk talking, overheard (#3017)
        modBus.addListener(Keeping::registerController);
        modBus.addListener(CommonsRegistries::creativeTab);
        modBus.addListener(CommonsRegistries::capabilities);
        modBus.addListener(RoomViewNetwork::register);
        modBus.addListener(com.cybersicilian.exile_commons.world.DeskNet::register);
        modBus.addListener(com.cybersicilian.exile_commons.world.TownBook::register);
        modBus.addListener(com.cybersicilian.exile_commons.world.MarketNews::register);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_commons.world.MarketNews::tick);
        modBus.addListener(com.cybersicilian.exile_commons.world.Coaches::register);   // coaches between towns
        modBus.addListener(com.cybersicilian.exile_commons.world.MarketBoard::register);   // the market board's prices (#2123)
        modBus.addListener(com.cybersicilian.exile_commons.resident.LodgingNetwork::register); // a lodger's board of towns
        com.cybersicilian.exile_commons.resident.Lodgings.init();   // rescued residents lodge until placed (2026-12-06)
        com.cybersicilian.exile_commons.world.FolkSwaps.init();   // two townsfolk swapping goods at the market hour (#2280)
        com.cybersicilian.exile_commons.world.Coaches.init();   // a town road's signpost is a coach stop (2026-12-05)
        com.cybersicilian.exile_commons.world.CoachYard.init();   // a carter and a hitched cart by each stop (#2330)
        com.cybersicilian.exile_commons.room.CommonsRoomTyper.install();   // Core names every room through Commons (#27)
        com.cybersicilian.exile_commons.resident.verbs.Verbs.installAnglers();   // the Ledger's Fish page shows the Angler's ask (#1182)
        com.cybersicilian.exile_commons.room.CommonsRoomFacts.init();      // what a town room opens, on the room card (#2454)
        modBus.addListener(com.cybersicilian.exile_commons.town.PlaceNamer::onImc); // town names from the world's geography
        modBus.addListener(com.cybersicilian.exile_commons.compat.RegionTowns::enqueue); // towns for the atlas's region entries (#1452)
        modBus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event) ->
                event.put(CommonsRegistries.TOWNSPERSON.get(), TownspersonEntity.createAttributes().build()));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.AddReloadListenerEvent event) ->
                event.addListener(new ResidentDefinitions()));
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) ->
                event.addListener(new com.cybersicilian.exile_commons.world.ProfessionWares()));   // the Scribe's stock (#549)

        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) -> event.addListener(EconomyData.INSTANCE));
        com.cybersicilian.exile_commons.world.TownPets.init();   // town pets (#1181)
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) -> event.addListener(Workplaces.INSTANCE));
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) ->
                event.addListener(com.cybersicilian.exile_commons.world.RoadSurfaces.INSTANCE)); // the shared road surface table (#1465)
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) ->
                event.addListener(com.cybersicilian.exile_commons.world.BeadDropTable.INSTANCE)); // what a monster's death pays (#3487)
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) -> event.addListener(com.cybersicilian.exile_commons.world.TaggedTalk.Table.INSTANCE));
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) ->
                event.addListener(new com.cybersicilian.exile_commons.commission.Commissions()));
        if (net.neoforged.fml.ModList.get().isLoaded("exposure")) com.cybersicilian.exile_commons.compat.ExposureSurveys.init();
        if (net.neoforged.fml.ModList.get().isLoaded("via_romana")) com.cybersicilian.exile_commons.compat.ViaRomanaRoads.init();
        NeoForge.EVENT_BUS.addListener(VillagerConversion::onJoin);
        NeoForge.EVENT_BUS.addListener(VillagerConversion::onServerTick);
        NeoForge.EVENT_BUS.register(DailyTick.class);
        com.cybersicilian.exile_commons.world.ResidentBodies.init(NeoForge.EVENT_BUS); // specialists in other mods' bodies (#1281)
        com.cybersicilian.exile_commons.world.TrophyWard.init();
        com.cybersicilian.exile_commons.world.TownMarks.init();   // quest and shop marks over townsfolk (#1811)
        com.cybersicilian.exile_commons.world.TownBuildings.init();   // whose building you stand in, for the location tag
        com.cybersicilian.exile_commons.pickpocket.PickpocketGrudge.init();   // a caught pickpocket is grudged (#1430)
        com.cybersicilian.exile_commons.law.LawInit.init(modBus);   // crime and law: heat, the watch, fences, talk (#1427)
        com.cybersicilian.exile_commons.world.EmpathSight.init();   // the empath draught reads townsfolk (#1029)
        com.cybersicilian.exile_commons.town.Relationship.warmth = ExileCommons::tradeWarmth;   // Trade warms folk faster (#1266)
        com.cybersicilian.exile_commons.town.Relationship.firstImpression = (person, player) -> Characters.regard(   // prejudice
                net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer(), player,
                com.cybersicilian.exile_commons.town.Relationship.people.apply(person));
        com.cybersicilian.exile_commons.world.TownFolk.init();   // townsfolk species, home settlements, own kind
        com.cybersicilian.exile_commons.world.TownTongues.init();   // locale tongues, dialects, foreign-born folk, interpreters (#2277)
        com.cybersicilian.exile_commons.world.TownVoices.init();   // per-person temperament, register, idioms, code-switching (#2278)
        com.cybersicilian.exile_commons.world.TownChatter.init();   // Blood Moon witness line (#3320)
        // Core's coin turret fires our coins as Coin Cannon shots (#505).
        com.cybersicilian.exile_core.defense.CoinLauncher.install((level, muzzle, coin) ->
                new com.cybersicilian.exile_commons.world.CoinShot(level, muzzle.x, muzzle.y, muzzle.z, coin));
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> {
            e.register(com.cybersicilian.exile_commons.world.PaverGameTest.class);
            e.register(com.cybersicilian.exile_commons.world.TrophyWardGameTest.class);
            e.register(com.cybersicilian.exile_commons.world.TownTonguesGameTest.class);
            e.register(com.cybersicilian.exile_commons.world.TownVoicesGameTest.class);
            e.register(com.cybersicilian.exile_commons.world.TownDialogueGameTest.class);
        });
        NeoForge.EVENT_BUS.register(CoinDrops.class);   // every hostile mob's bead drop (#3487)
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_commons.world.BossKills::onDeath); // killed/<mod> flags
        NeoForge.EVENT_BUS.addListener(CommonsCommands::register);
        com.cybersicilian.exile_core.shop.ShopValues.register(new com.cybersicilian.exile_commons.economy.MarketBuyer()); // market goods sell at any merchant

        if (FMLEnvironment.dist == Dist.CLIENT) {
            NeoForge.EVENT_BUS.register(com.cybersicilian.exile_commons.client.RoomViewCapture.class);
        }
    }

    /** Trade's {@code trade.relationships} bonus of an online player; 0 for anyone offline. */
    private static double tradeWarmth(java.util.UUID player) {
        net.minecraft.server.MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        net.minecraft.server.level.ServerPlayer p = server == null ? null : Characters.awake(server, player);
        return p == null ? 0 : com.cybersicilian.exile_core.skills.ExileSkills.bonus(p, "trade.relationships");
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
