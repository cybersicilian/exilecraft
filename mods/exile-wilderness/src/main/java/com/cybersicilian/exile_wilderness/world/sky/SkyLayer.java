package com.cybersicilian.exile_wilderness.world.sky;

import com.cybersicilian.exile_wilderness.world.wayworks.WayworksGenerator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Wires the Welkin in (docs/welkin.md): its types, the terrain on level load, the crossing, its weather and the commands. */
public final class SkyLayer {
    private SkyLayer() {
    }

    public static void register(IEventBus modBus) {
        Uplift.register(modBus);
        WelkinGenerator.register(modBus);
        WayworksGenerator.register(modBus);
        // After RingInstaller, whose Boundary Seas pass wires the lift in with the coast when the sea is on.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, SkyLayer::onLevelLoad);
        NeoForge.EVENT_BUS.addListener(SkyCrossing::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(SkyCrossing::onEntityTick);
        // The shared band settles first, so whoever crosses this tick finds what was built this tick.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, SkyBand::onServerTick);
        NeoForge.EVENT_BUS.addListener(SkyCrossing::onServerTick);
        NeoForge.EVENT_BUS.addListener(WelkinCommands::register);
        // Thunderheads over the cloud sea (#1608): the Welkin's own weather, which the overworld-only engine never makes.
        WelkinSky.register();
        // Rain starting and stopping over a player, for the client's rainbow and wet ground (#1784).
        RainSync.init();
        modBus.addListener(RainSync::register);
        // The weather the cloud sea shows from above: the Welkin's thunderheads and the overworld's storms underneath.
        SeaStorms.init();
        modBus.addListener(SeaStorms::register);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            SkyCrossing.onServerStopped();
            SkyBand.onServerStopped();
            SkyWiring.onServerStopped();
            WelkinSky.reset();
            CloudLine.reset();
        });
    }

    private static void onLevelLoad(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (level.dimension() == Level.OVERWORLD) {
            SkyWiring.installOverworld(level);
            com.cybersicilian.exile_wilderness.world.wayworks.SpanDensity.install(level);
            // Thanok's cavern is cut by the rings' load, before this one: cut it again if the wiring above replaced
            // the router it was cut into (#3460).
            com.cybersicilian.exile_wilderness.world.wonder.WonderSites.carve(level);
            if (SkyWiring.config().on()) {
                CloudLine.install(level); // the snow line is the cloud line (#1888)
            }
        } else if (level.dimension() == Level.NETHER || level.dimension() == Level.END) {
            com.cybersicilian.exile_wilderness.world.wayworks.SpanDensity.install(level);
        } else if (Welkin.is(level)) {
            SkyWiring.installWelkin(level);
        }
    }
}
