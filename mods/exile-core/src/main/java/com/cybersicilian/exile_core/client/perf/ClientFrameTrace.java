package com.cybersicilian.exile_core.client.perf;

import com.cybersicilian.exile_core.ExileCore;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/** Post-render timings on the same boundary as LensPerf. No player names, positions, server or chat. */
final class ClientFrameTrace {
    private static boolean unavailable;
    private static int visits;
    private static int visit;
    private static long sequence;
    private static long lastState;
    private static String mods;

    private ClientFrameTrace() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn e) -> visit = ++visits);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> visit = 0);
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post e) -> {
            if (unavailable) return;
            try {
                if (FrameEvents.enabled()) frame(Minecraft.getInstance());
            } catch (LinkageError | RuntimeException failed) {
                unavailable = true;
                ExileCore.LOGGER.warn("Frame timing unavailable ({})", failed.getClass().getSimpleName());
            }
        });
    }

    private static void frame(Minecraft mc) {
        long now = System.nanoTime();
        var f = new FrameEvents.Frame();
        f.sequence = ++sequence;
        f.clockNanos = now;
        f.visit = visit;
        f.scene = scene(mc);
        f.active = mc.isWindowActive();
        f.focused = GLFW.glfwGetWindowAttrib(mc.getWindow().getWindow(), GLFW.GLFW_FOCUSED) != 0;
        f.world = visit == 0 || mc.getConnection() == null || mc.level == null ? "none"
                : mc.hasSingleplayerServer() ? "integrated" : "remote";
        f.alive = mc.player != null && mc.player.isAlive() && !mc.player.isSpectator();
        f.moving = f.alive && mc.player.getDeltaMovement().horizontalDistanceSqr() > 1.0e-5;
        f.hud = !mc.options.hideGui;
        f.width = mc.getWindow().getWidth();
        f.height = mc.getWindow().getHeight();
        f.camera = mc.options.getCameraType().ordinal();
        f.distance = mc.options.getEffectiveRenderDistance();
        f.limit = CompactPacing.limit(mc.options.framerateLimit().get());
        f.vsync = mc.options.enableVsync().get();
        f.commit();
        if (FrameEvents.OCCUPANCY && !scanFailed && FrameEvents.states())
            occupancy(f.sequence, f.scene, f.visit);
        if ((lastState == 0 || now - lastState >= 1_000_000_000L) && FrameEvents.states()) {
            state(mc);
            lastState = now;
        }
    }

    private static StateOccupancy scan;
    private static boolean scanFailed;

    private static void occupancy(long sequence, String scene, int visit) {
        try {
            // Avoid touching block registries during startup.
            if (scan == null && !("title".equals(scene) || "game".equals(scene))) return;
            var registry = net.minecraft.world.level.block.Block.BLOCK_STATE_REGISTRY;
            if (scan == null) scan = new StateOccupancy(
                    net.minecraft.world.level.block.state.BlockBehaviour.BlockStateBase.class, registry::byId);
            scan.sample(sequence, scene, visit, registry.size());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failed) {
            scan = null;
            scanFailed = true;
            ExileCore.LOGGER.warn("State occupancy diagnostic unavailable ({})", failed.getClass().getSimpleName());
        }
    }

    static String scene(Minecraft mc) {
        if (mc.getOverlay() != null) return "overlay";
        if (mc.screen instanceof DeathScreen || mc.player != null && mc.player.isDeadOrDying()) return "death";
        if (mc.screen instanceof TitleScreen) return "title";
        if (mc.screen instanceof InventoryScreen) return "inventory";
        if (mc.screen instanceof AbstractContainerScreen<?>) return "container";
        if (mc.isPaused() || mc.screen != null) return "menu";
        return mc.player != null && mc.level != null ? "game" : "loading";
    }

    private static void state(Minecraft mc) {
        var s = new FrameEvents.State();
        s.sequence = sequence;
        s.sampleJvm();
        s.compact = PerfProfiles.compact();
        s.entities = mc.level == null ? 0 : mc.level.getEntityCount();
        s.sections = mc.level == null ? 0 : mc.levelRenderer.countRenderedSections();
        var server = mc.getSingleplayerServer();
        s.serverTickNanos = server == null ? -1 : server.getAverageTickTimeNanos();
        s.shaders = shaders();
        var o = mc.options;
        s.graphics = mc.getWindow().getGuiScale() + "," + o.simulationDistance().get() + ","
                + o.graphicsMode().get().name() + "," + o.particles().get().name() + ","
                + o.biomeBlendRadius().get() + "," + o.ambientOcclusion().get() + ","
                + o.entityDistanceScaling().get() + "," + o.entityShadows().get() + ","
                + o.mipmapLevels().get() + "," + o.cloudStatus().get().name() + "," + o.fov().get();
        if (mods == null) mods = ModList.get().getMods().stream().map(m -> m.getModId()).sorted()
                .collect(Collectors.joining(","));
        s.mods = mods;
        s.commit();
        if ((s.compact || Boolean.getBoolean("exilecraft.experiment.shared")) && !probeFailed) {
            try {
                String keys = System.getProperty("exilecraft.diagnostic.textureKeys");
                if (keys != null) {
                    if (probe == null) probe = new Probe(keys);
                    probe.record(s.sequence, id -> mc.getTextureManager().getTexture(id, null));
                }
            } catch (RuntimeException | LinkageError failed) {
                probeFailed = true;
                ExileCore.LOGGER.warn("Texture diagnostic unavailable ({})", failed.getClass().getSimpleName());
            }
        }
    }

    private static Probe probe;
    private static boolean probeFailed;

    /** A private diagnostic only. Never retain a texture, bind it, or request a missing upload. */
    static final class Probe {
        private final ResourceLocation[] ids;
        private final String signature;

        Probe(String keys) {
            if (keys.length() > 16384) throw new IllegalArgumentException();
            String[] entries = keys.split(",", -1);
            if (entries.length > 128) throw new IllegalArgumentException();
            ids = new ResourceLocation[entries.length];
            for (int i = 0; i < entries.length; i++) {
                String key = entries[i];
                if (key.length() > 192 || key.contains("..") || (i > 0 && entries[i - 1].compareTo(key) >= 0)
                        || !key.matches("(superbwarfare:textures/(overlay|crosshair)|exile_frontier:textures/entity)/[a-z0-9_./-]+[.]png"))
                    throw new IllegalArgumentException();
                ids[i] = ResourceLocation.parse(key);
            }
            signature = com.google.common.hash.Hashing.sha256().hashString(keys, java.nio.charset.StandardCharsets.UTF_8).toString();
        }

        void record(long sequence, java.util.function.Function<ResourceLocation, ?> lookup) {
            var event = new Textures();
            if (!event.isEnabled()) return;
            event.sequence = sequence;
            event.catalog = signature;
            event.status = snapshot(lookup, net.minecraft.client.renderer.texture.SimpleTexture.class);
            event.commit();
        }

        String snapshot(java.util.function.Function<ResourceLocation, ?> lookup, Class<?> simple) {
            var seen = new java.util.IdentityHashMap<Object, Boolean>();
            StringBuilder status = new StringBuilder(ids.length);
            for (ResourceLocation id : ids) {
                Object value = lookup.apply(id);
                if (value == null) status.append('-');
                else if (value.getClass() != simple) status.append('?');
                else status.append(seen.put(value, Boolean.TRUE) == null ? 'S' : '=');
            }
            return status.toString();
        }
    }

    // Instantiated only inside the explicit diagnostic and an already enabled frame/state recording.
    @jdk.jfr.Name("exilecraft.CompactTextures")
    @jdk.jfr.StackTrace(false)
    static final class Textures extends jdk.jfr.Event {
        long sequence;
        String catalog;
        String status;
    }

    static String shaders() {
        if (!ModList.get().isLoaded("iris")) return "absent";
        try {
            return ShaderState.active() ? "on" : "off";
        } catch (LinkageError | RuntimeException unknown) {
            return "unknown";
        }
    }

    // Never link the optional API when its mod is absent.
    private static final class ShaderState {
        static boolean active() {
            return net.irisshaders.iris.api.v0.IrisApi.getInstance().isShaderPackInUse();
        }
    }
}
