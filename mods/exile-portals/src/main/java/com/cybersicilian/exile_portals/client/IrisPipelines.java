package com.cybersicilian.exile_portals.client;

import com.cybersicilian.exile_portals.ExilePortals;
import com.cybersicilian.exile_portals.window.Window;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

/**
 * Keeps Iris's compiled pipelines across a crossing through a window (#1611, Ian 2026-12-11: "Fix it with a mixin").
 *
 * <p>Iris destroys every pipeline whenever the client's dimension changes, then compiles the new dimension's from
 * nothing: two to four seconds with the render thread frozen, which the skipped loading screen turns into a hang.
 * Its {@code PipelineManager} already keeps a pipeline per dimension, so the fix is to leave that map alone for the
 * one level change a crossing makes ({@code mixin/IrisPipelineManagerMixin} asks {@link #keep}), and to compile the
 * far world's pipeline ahead of time, when its window opens ({@link #warm}). Any other dimension change, and every
 * shader reload, still destroys them all as Iris means to.
 *
 * <p>Iris is reached by reflection and a pseudo mixin, so the mod builds and runs without it; if a name here is wrong
 * for the Iris in the pack, this logs once and Iris behaves as it always did. {@code -Dexile_portals.iris.rebuild=true}
 * turns it off.
 */
public final class IrisPipelines {
    private static final boolean OFF = Boolean.getBoolean("exile_portals.iris.rebuild");
    /** The far world of the crossing under way, until the level change it makes has been let through. */
    @Nullable
    private static ResourceKey<Level> owed;
    private static boolean warned;

    private IrisPipelines() {
    }

    /** A crossing has begun: the next level change into the window's far world keeps the pipelines. */
    static void crossing(Window window) {
        owed = OFF || window.farLevel().equals(window.level()) ? null : window.farLevel();
    }

    /** The crossing is over, or timed out. */
    static void settle() {
        owed = null;
    }

    /**
     * Asked by the mixin at the head of {@code PipelineManager.destroyPipeline()}: true to skip it. True once a
     * crossing, and only when the client already stands in the far world (Iris destroys at the end of
     * {@code Minecraft.setLevel}), so a shader reload is never swallowed.
     */
    public static boolean keep(Object manager) {
        ResourceKey<Level> far = owed;
        if (far == null) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !mc.level.dimension().equals(far)) return false;
        owed = null;
        bumpTerrainPrograms(manager);
        ExilePortals.LOG.debug("exile_portals: Iris pipelines kept across the crossing into {}", far.location());
        return true;
    }

    /**
     * A window into another world has opened: compile that world's pipeline now, at a moment the player is standing
     * still in front of a door, so the first crossing is as smooth as the rest. Iris is left on the pipeline of the
     * world the player is in.
     */
    static void warm(Window window) {
        if (OFF || window.farLevel().equals(window.level()) || owed != null) return;
        if (!ModList.get().isLoaded("iris") || !PortalsClient.shadersOn()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !mc.level.dimension().equals(window.level())) return;
        try {
            Class<?> iris = Class.forName("net.irisshaders.iris.Iris");
            Object manager = iris.getMethod("getPipelineManager").invoke(null);
            Method prepare = prepare(manager.getClass());
            Class<?> idType = prepare.getParameterTypes()[0];
            Object farId = idType.getConstructor(String.class, String.class)
                    .newInstance(window.farLevel().location().getNamespace(), window.farLevel().location().getPath());
            Field cache = manager.getClass().getDeclaredField("pipelinesPerDimension");
            cache.setAccessible(true);
            if (((Map<?, ?>) cache.get(manager)).containsKey(farId)) return;
            Object here = iris.getMethod("getCurrentDimension").invoke(null);
            long start = System.nanoTime();
            prepare.invoke(manager, farId);
            prepare.invoke(manager, here);
            ExilePortals.LOG.info("exile_portals: Iris pipeline for {} compiled ahead of the crossing in {} ms",
                    window.farLevel().location(), (System.nanoTime() - start) / 1_000_000);
        } catch (ReflectiveOperationException | RuntimeException e) {
            warn("pre-warming a far world's pipeline", e);
        }
    }

    private static Method prepare(Class<?> manager) throws NoSuchMethodException {
        for (Method m : manager.getMethods()) {
            if (m.getName().equals("preparePipeline") && m.getParameterCount() == 1) return m;
        }
        throw new NoSuchMethodException(manager.getName() + ".preparePipeline");
    }

    /**
     * {@code destroyPipeline()} also counts up the number Iris's Sodium terrain programs are checked against, so they
     * are rebuilt for the pipeline that becomes current. A kept pipeline still needs that, so count it up here. A
     * manager without the counter keeps its terrain programs on the pipeline itself and needs nothing.
     */
    private static void bumpTerrainPrograms(Object manager) {
        try {
            Field counter = manager.getClass().getDeclaredField("versionCounterForSodiumShaderReload");
            counter.setAccessible(true);
            counter.setInt(manager, counter.getInt(manager) + 1);
        } catch (NoSuchFieldException e) {
            // Terrain programs live on the pipeline in this Iris.
        } catch (ReflectiveOperationException | RuntimeException e) {
            warn("counting up the terrain programs' version", e);
        }
    }

    private static void warn(String what, Throwable e) {
        if (warned) return;
        warned = true;
        ExilePortals.LOG.warn("exile_portals: Iris {} failed; crossings fall back to Iris's own rebuild", what, e);
    }
}
