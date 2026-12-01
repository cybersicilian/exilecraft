package com.cybersicilian.exile_portals_spike;

import com.cybersicilian.exile_portals_spike.net.SpikePayloads;
import com.cybersicilian.exile_portals_spike.server.SpikeServer;
import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.slf4j.Logger;

/**
 * Throwaway spike for #1571 (docs/globe.md § Exile Portals): can one see-through window be drawn from a far box of
 * blocks, without a second client world, under Sodium and Iris; and can a crossing hide the loading screen?
 */
@Mod(ExilePortalsSpike.MODID)
public final class ExilePortalsSpike {
    public static final String MODID = "exile_portals_spike";
    public static final Logger LOG = LogUtils.getLogger();

    public ExilePortalsSpike(IEventBus modBus) {
        modBus.addListener(ExilePortalsSpike::payloads);
        NeoForge.EVENT_BUS.register(new SpikeServer());
        if (FMLEnvironment.dist == Dist.CLIENT) {
            com.cybersicilian.exile_portals_spike.client.SpikeClient.init(modBus);
        }
    }

    private static void payloads(RegisterPayloadHandlersEvent e) {
        PayloadRegistrar r = e.registrar("1");
        r.playToClient(SpikePayloads.Open.TYPE, SpikePayloads.Open.CODEC, (p, c) -> ClientBridge.open(p));
        r.playToClient(SpikePayloads.Section.TYPE, SpikePayloads.Section.CODEC, (p, c) -> ClientBridge.section(p));
        r.playToClient(SpikePayloads.Delta.TYPE, SpikePayloads.Delta.CODEC, (p, c) -> ClientBridge.delta(p));
        r.playToClient(SpikePayloads.Cross.TYPE, SpikePayloads.Cross.CODEC, (p, c) -> ClientBridge.cross(p));
    }

    /** Keeps client classes out of the common handler lambdas' constant pool. */
    private static final class ClientBridge {
        static void open(SpikePayloads.Open p) { com.cybersicilian.exile_portals_spike.client.FarBoxes.open(p); }
        static void section(SpikePayloads.Section p) { com.cybersicilian.exile_portals_spike.client.FarBoxes.section(p); }
        static void delta(SpikePayloads.Delta p) { com.cybersicilian.exile_portals_spike.client.FarBoxes.delta(p); }
        static void cross(SpikePayloads.Cross p) { com.cybersicilian.exile_portals_spike.client.Crossing.begin(p.id()); }
    }
}
