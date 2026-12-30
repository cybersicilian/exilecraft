package com.cybersicilian.exile_command;

import com.cybersicilian.exile_command.gametest.CommandGameTest;
import com.cybersicilian.exile_command.net.CommandNetwork;
import com.cybersicilian.exile_command.order.OrderGoal;
import com.cybersicilian.exile_command.post.Sessions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

/**
 * Exile Command: the Command Post. From a post high in a town, a player opens a tactical view and directs the
 * townspeople (any mob in {@code #exile_command:commandable}) anywhere in their line of sight. Design:
 * docs/invasions-and-command.md.
 */
@Mod(ExileCommand.MODID)
public final class ExileCommand {
    public static final String MODID = "exile_command";

    public ExileCommand(IEventBus modBus, ModContainer container) {
        CommandRegistries.register(modBus);
        if (net.neoforged.fml.loading.FMLEnvironment.dist == net.neoforged.api.distmarker.Dist.CLIENT) com.cybersicilian.exile_command.client.AlarmBellRenderer.init(modBus);
        container.registerConfig(ModConfig.Type.SERVER, CommandConfig.SPEC);
        modBus.addListener(CommandNetwork::register);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                e.accept(CommandRegistries.COMMAND_POST_ITEM.get());
                e.accept(CommandRegistries.ALARM_BELL_ITEM.get());
            }
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(CommandRegistries.SPOTTERS_GLASS.get());
        });
        modBus.addListener((RegisterGameTestsEvent e) -> {
            e.register(CommandGameTest.class);
            e.register(com.cybersicilian.exile_command.post.AlarmGameTest.class);
            e.register(com.cybersicilian.exile_command.post.SpotterGameTest.class);
            if (net.neoforged.fml.ModList.get().isLoaded("exile_commons")) e.register(com.cybersicilian.exile_command.post.ZoningGameTest.class);
            if (net.neoforged.fml.ModList.get().isLoaded("exile_commons")) e.register(com.cybersicilian.exile_command.post.TownReadoutGameTest.class);
            if (net.neoforged.fml.ModList.get().isLoaded("exile_commons")) e.register(com.cybersicilian.exile_command.delve.DelveGameTest.class);
        });
        NeoForge.EVENT_BUS.addListener(OrderGoal::onJoin);
        NeoForge.EVENT_BUS.addListener(OrderGoal::onShieldBlock);
        Sessions.registerEvents(NeoForge.EVENT_BUS);
        if (net.neoforged.fml.ModList.get().isLoaded("exile_commons"))
            com.cybersicilian.exile_command.compat.CharterPlanning.register(NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_command.post.Alarms::onTick);
        NeoForge.EVENT_BUS.addListener(com.cybersicilian.exile_command.post.Posts::onTick);
        com.cybersicilian.exile_command.role.RolesInit.init(modBus, NeoForge.EVENT_BUS);
        com.cybersicilian.exile_command.squad.SquadsInit.init(modBus, NeoForge.EVENT_BUS);
        // Stall points of the buildings towns raise from blueprints, for shopkeepers in towns with no Market Hall (#2519).
        if (net.neoforged.fml.ModList.get().isLoaded("exile_commons")) {
            com.cybersicilian.exile_command.compat.CommonsTowns.installStalls();
            com.cybersicilian.exile_command.compat.CommonsTowns.installBuildAsks();   // building goods on the notice board
            com.cybersicilian.exile_command.compat.CommonsDeeds.install();   // a commissioned building is its trade's work room
        }
        // The generated settlements' road tree: hamlets and steadings to their hub, hubs toward the Foundry (#2699).
        if (net.neoforged.fml.ModList.get().isLoaded("exile_commons")) com.cybersicilian.exile_command.compat.SettlementHubs.install();
        // The Annal pre-history's seats for worldgen and its roads for Commons (#3197): read as a world opens.
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerAboutToStartEvent e) ->
                com.cybersicilian.exile_command.role.growth.AnnalSeats.load(e.getServer()));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) ->
                com.cybersicilian.exile_command.role.growth.AnnalSeats.unload());
        if (net.neoforged.fml.ModList.get().isLoaded("exile_commons")) com.cybersicilian.exile_command.compat.HistoryRoads.install();
        // Cavern towns' delve (#2663): the cave's staples for the inverted market, and the guide who sells route slips.
        if (net.neoforged.fml.ModList.get().isLoaded("exile_commons")) {
            com.cybersicilian.exile_command.compat.CavernStaples.install();
            com.cybersicilian.exile_command.compat.DelveGuides.install();
            com.cybersicilian.exile_command.compat.HubLifts.install();   // a hub's lift to the seam (#2757)
        }
        // A worker's current work goal on its look-at card (#2517), through Core's LookLines.
        if (net.neoforged.fml.ModList.get().isLoaded("exile_core")) com.cybersicilian.exile_command.compat.CoreLook.register();
        // A machine panel's Crew band assigns and releases townsfolk through the post's WORK path (#2583).
        if (net.neoforged.fml.ModList.get().isLoaded("exile_core")) com.cybersicilian.exile_command.compat.CoreCrews.register();
        // A cavern town is marked on maps and in the Ledger at its mouth, with its depth (#2753), through Core's WayIn.
        if (net.neoforged.fml.ModList.get().isLoaded("exile_core")) com.cybersicilian.exile_command.role.growth.CavernWayIn.register();
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
