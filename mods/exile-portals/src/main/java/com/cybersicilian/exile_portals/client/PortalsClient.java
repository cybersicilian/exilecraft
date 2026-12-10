package com.cybersicilian.exile_portals.client;

import com.cybersicilian.exile_portals.ExilePortals;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client wiring, and Iris through its public API by reflection (the mod builds without Iris on the classpath). */
public final class PortalsClient {
    private PortalsClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> {
            Minecraft.getInstance().getMainRenderTarget().enableStencil();
            ExilePortals.LOG.info("exile_portals: main target stencil {}", Minecraft.getInstance().getMainRenderTarget().isStencilEnabled());
        }));
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent e) -> WindowRenderer.onStage(e));
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Opening e) -> ClientCrossing.opening(e));
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post e) -> ClientCrossing.frame());
    }

    private static boolean iris(String method) {
        if (!ModList.get().isLoaded("iris")) return false;
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            return Boolean.TRUE.equals(api.getMethod(method).invoke(api.getMethod("getInstance").invoke(null)));
        } catch (ReflectiveOperationException e) {
            ExilePortals.LOG.warn("exile_portals: Iris {} failed", method, e);
            return false;
        }
    }

    static boolean shadersOn() {
        return iris("isShaderPackInUse");
    }

    static boolean shadowPass() {
        return iris("isRenderingShadowPass");
    }
}
