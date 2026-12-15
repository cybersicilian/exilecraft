package com.cybersicilian.exile_portals;

import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals;
import com.cybersicilian.exile_portals.cross.Crossings;
import com.cybersicilian.exile_portals.far.FarViewers;
import com.cybersicilian.exile_portals.net.Payloads;
import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.slf4j.Logger;

/**
 * Exile Portals (#1572, docs/globe.md § Exile Portals): see-through windows between places, constrained to what the
 * pack needs. It registers itself as Exile Core's {@link SeeThroughPortals}; callers keep their plain teleport when
 * this mod is absent. No global hooks: one mixin reads block changes, nothing touches raycasts or entity tracking.
 */
@Mod(ExilePortals.MODID)
public final class ExilePortals {
    public static final String MODID = "exile_portals";
    public static final Logger LOG = LogUtils.getLogger();

    public ExilePortals(IEventBus modBus) {
        SeeThroughPortals.register(new PortalsBridge());
        modBus.addListener(ExilePortals::payloads);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            Crossings.tick(e.getServer());
            FarViewers.tick(e.getServer());
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> FarViewers.clear());
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_portals.client.PortalsClient.init(modBus);
    }

    private static void payloads(RegisterPayloadHandlersEvent e) {
        PayloadRegistrar r = e.registrar("1");
        r.playToClient(Payloads.Open.TYPE, Payloads.Open.CODEC, (p, c) -> Client.open(p));
        r.playToClient(Payloads.Section.TYPE, Payloads.Section.CODEC, (p, c) -> Client.section(p));
        r.playToClient(Payloads.Delta.TYPE, Payloads.Delta.CODEC, (p, c) -> Client.delta(p));
        r.playToClient(Payloads.Light.TYPE, Payloads.Light.CODEC, (p, c) -> Client.light(p));
        r.playToClient(Payloads.Close.TYPE, Payloads.Close.CODEC, (p, c) -> Client.close(p));
        r.playToClient(Payloads.Cross.TYPE, Payloads.Cross.CODEC, (p, c) -> Client.cross(p));
    }

    /** Keeps client classes out of the common handler lambdas' constant pool. */
    private static final class Client {
        static void open(Payloads.Open p) { com.cybersicilian.exile_portals.client.ClientWindows.open(p); }
        static void section(Payloads.Section p) { com.cybersicilian.exile_portals.client.ClientWindows.section(p); }
        static void delta(Payloads.Delta p) { com.cybersicilian.exile_portals.client.ClientWindows.delta(p); }
        static void light(Payloads.Light p) { com.cybersicilian.exile_portals.client.ClientWindows.light(p); }
        static void close(Payloads.Close p) { com.cybersicilian.exile_portals.client.ClientWindows.close(p.id()); }
        static void cross(Payloads.Cross p) { com.cybersicilian.exile_portals.client.ClientCrossing.begin(p.id()); }
    }
}
