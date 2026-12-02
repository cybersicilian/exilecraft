package com.cybersicilian.exile_portals_spike.client;

import com.cybersicilian.exile_portals_spike.ExilePortalsSpike;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client wiring, and Iris through its public API by reflection (the spike builds without Iris on the classpath). */
public final class SpikeClient {
    static long cpuNanos;
    static String targetInfo = "";

    private SpikeClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> {
            Minecraft.getInstance().getMainRenderTarget().enableStencil();
            ExilePortalsSpike.LOG.info("portalspike: main target stencil {}", Minecraft.getInstance().getMainRenderTarget().isStencilEnabled());
        }));
        NeoForge.EVENT_BUS.addListener(WindowRenderer::onStage);
        NeoForge.EVENT_BUS.addListener(Crossing::opening);
        NeoForge.EVENT_BUS.addListener(Crossing::closing);
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Pre e) -> SpikeDriver.framePre());
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post e) -> {
            Crossing.frame();
            SpikeDriver.framePost();
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> SpikeDriver.tick());
        NeoForge.EVENT_BUS.addListener((RenderGuiEvent.Pre e) -> Overlay.paste());
    }

    private static Object iris(String method, Object... args) {
        if (!ModList.get().isLoaded("iris")) return null;
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object inst = api.getMethod("getInstance").invoke(null);
            if (method.equals("setShaders")) {
                Object cfg = api.getMethod("getConfig").invoke(inst);
                cfg.getClass().getMethod("setShadersEnabledAndApply", boolean.class).invoke(cfg, args[0]);
                return null;
            }
            return api.getMethod(method).invoke(inst);
        } catch (ReflectiveOperationException e) {
            ExilePortalsSpike.LOG.warn("portalspike: Iris {} failed", method, e);
            return null;
        }
    }

    static boolean shadersOn() { return Boolean.TRUE.equals(iris("isShaderPackInUse")); }

    static boolean shadowPass() { return Boolean.TRUE.equals(iris("isRenderingShadowPass")); }

    static void setShaders(boolean on) { iris("setShaders", on); }

    static boolean irisLoaded() { return ModList.get().isLoaded("iris"); }
}
