package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile_core.ExileCore;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

final class PlayCapture {
    private final PlayFrames frames = new PlayFrames();
    private final PlayRecorder recorder;
    private int visits, visit;
    private String gpu;

    static void init() {
        try {
            var request = PlayRequest.claim(FMLPaths.GAMEDIR.get());
            if (request != null && request.trial()) WindowsTrial.start(request);
            else if (request != null) new PlayCapture(request);
        } catch (IOException | RuntimeException | LinkageError unavailable) {
            ExileCore.LOGGER.warn("Local performance recording unavailable ({})",unavailable.getClass().getSimpleName());
        }
    }

    private PlayCapture(PlayRequest request) {
        recorder = new PlayRecorder(request,frames);
        recorder.start(PerfProfiles.compact());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn e) -> visit = ++visits);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> visit = 0);
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post e) -> {
            if (recorder.stopped || recorder.frameError) return;
            try { frame(Minecraft.getInstance()); }
            catch (RuntimeException | LinkageError unavailable) { recorder.frameError = true; }
        });
    }

    private void frame(Minecraft mc) {
        var window = mc.getWindow();
        boolean focused = mc.isWindowActive() && GLFW.glfwGetWindowAttrib(window.getWindow(), GLFW.GLFW_FOCUSED) != 0;
        boolean alive = mc.player != null && mc.player.isAlive() && !mc.player.isSpectator();
        String world = visit == 0 || mc.getConnection() == null || mc.level == null ? "none"
                : mc.hasSingleplayerServer() ? "integrated" : "remote";
        var o = mc.options;
        frames.frame(System.nanoTime(),System.currentTimeMillis(),visit,ClientFrameTrace.scene(mc),
                focused,alive,!o.hideGui,world,alive && mc.player.getDeltaMovement().horizontalDistanceSqr() > 1.0e-5);
        if (frames.needsSettings()) {
            if (gpu == null) gpu = gpuFamily(HardwareProbe.read().renderer());
            var player = mc.player == null || mc.getConnection() == null ? null
                    : mc.getConnection().getPlayerInfo(mc.player.getUUID());
            frames.settings(new PlayFrames.Settings(window.getWidth(),window.getHeight(),
                    o.getEffectiveRenderDistance(),o.simulationDistance().get(),CompactPacing.limit(o.framerateLimit().get()),
                    o.enableVsync().get(),PerfClient.tier().name(),ClientFrameTrace.shaders(),
                    mc.level == null ? 0 : mc.level.getEntityCount(),
                    mc.level == null ? 0 : mc.levelRenderer.countRenderedSections(),
                    player == null ? -1 : player.getLatency(),o.mipmapLevels().get(),o.getCameraType().ordinal(),gpu));
        }
    }

    private static String gpuFamily(String renderer) {
        String name = renderer.toLowerCase(java.util.Locale.ROOT);
        if (name.contains("rx 580")) return "RX580";
        if (name.contains("radeon") || name.contains("amd")) return "AMD";
        if (name.contains("nvidia") || name.contains("geforce")) return "NVIDIA";
        if (name.contains("intel")) return "Intel";
        if (name.contains("apple")) return "Apple";
        return "other";
    }
}
