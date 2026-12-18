package com.cybersicilian.exile_wilderness.world.sky;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.mixin.RandomStateAccessor;
import com.cybersicilian.exile_wilderness.world.noise.NoiseRewiring;
import com.cybersicilian.exile_wilderness.world.sea.SeaDeeps;
import com.cybersicilian.exile_wilderness.world.wayworks.WayworksGenerator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.UnaryOperator;
import javax.annotation.Nullable;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * Puts the Welkin's mountains into the overworld's terrain and gives the Welkin the same terrain (docs/welkin.md).
 * When the overworld loads, its noise is wired once with the terrain's offset wrapped in {@link Uplift} and the
 * terrain's top fade read as 1, and under it the deep sea's floor sunk ({@link SeaDeeps}); the Boundary Seas' wiring
 * runs in the same pass (SeaWiring asks
 * {@link #overworldWraps}). When the Welkin loads, its RandomState adopts the overworld's router and climate sampler,
 * so the two dimensions agree block for block where they meet, and the Welkin carries the mountains on above 320.
 */
public final class SkyWiring {
    private static volatile SkyConfig config = SkyConfig.OFF;
    private static volatile boolean wired;
    /** The overworld's offset as lifted, and as it was: for the Welkin's generator and the survey. */
    private static volatile @Nullable DensityFunction lifted;
    private static volatile @Nullable DensityFunction natural;

    private SkyWiring() {
    }

    public static SkyConfig config() {
        return config;
    }

    /**
     * The wraps for the overworld's wiring: the offset lifted, the top fade off. Marks the overworld wired, so
     * {@link #installOverworld} doesn't wire it again. Wayworks relief runs before uplift, even with the Welkin off.
     */
    public static Map<ResourceKey<DensityFunction>, UnaryOperator<DensityFunction>> overworldWraps(ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD) {
            return Map.of();
        }
        SkyConfig cfg = SkyConfig.load(level.getServer().getResourceManager());
        config = cfg;
        wired = true;
        // The deep sea sinks the same offset the Welkin lifts (docs/oceans.md, Wave 3), in this one pass.
        SeaDeeps deeps = SeaDeeps.load(level.getServer().getResourceManager());
        Map<ResourceKey<DensityFunction>, UnaryOperator<DensityFunction>> wraps = new LinkedHashMap<>();
        var generator = level.getChunkSource().getGenerator();
        if (!cfg.on() && !deeps.on() && !(generator instanceof WayworksGenerator)) {
            return wraps;
        }
        Registry<DensityFunction> functions = level.registryAccess().registryOrThrow(Registries.DENSITY_FUNCTION);
        var targets = cfg.offset().isEmpty() ? SkyConfig.DEFAULT.offset() : cfg.offset();
        ResourceKey<DensityFunction> offset = NoiseRewiring.firstPresent(functions, targets);
        if (offset != null) {
            UnaryOperator<DensityFunction> relief = generator instanceof WayworksGenerator wayworks
                    ? wayworks.relief(level) : UnaryOperator.identity();
            wraps.put(offset, inner -> {
                DensityFunction ground = deeps.deepen(relief.apply(inner), level.getSeed());
                if (!cfg.on()) return ground;
                natural = ground;
                Uplift up = new Uplift(ground, cfg.uplift());
                lifted = up;
                return up;
            });
        } else if (generator instanceof WayworksGenerator || !cfg.on()) {
            ExileWilderness.LOGGER.error("No terrain offset found in {}. Wayworks relief, the deep sea and Welkin uplift are unavailable.", targets);
        } else {
            ExileWilderness.LOGGER.error("The Welkin: none of {} is a density function here, so no mountain reaches the "
                    + "clouds (the Welkin is an empty sea of cloud).", cfg.offset());
        }
        if (!cfg.on()) return wraps;
        ResourceKey<DensityFunction> ceiling = NoiseRewiring.firstPresent(functions, cfg.ceiling());
        if (ceiling != null) {
            wraps.put(ceiling, inner -> DensityFunctions.constant(1.0));
        }
        return wraps;
    }

    /** Wires the overworld for the Welkin when the Boundary Seas' wiring didn't (the sea off, or no noise). */
    public static void installOverworld(ServerLevel level) {
        if (wired || !(level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator noise)) {
            return;
        }
        Map<ResourceKey<DensityFunction>, UnaryOperator<DensityFunction>> wraps = overworldWraps(level);
        if (wraps.isEmpty()) {
            return;
        }
        RandomState fresh = NoiseRewiring.during(wraps, () -> RandomState.create(noise.generatorSettings().value(),
                level.registryAccess().lookupOrThrow(Registries.NOISE), level.getSeed()));
        adopt(level.getChunkSource().randomState(), fresh);
        logged();
    }

    /** The Welkin takes the overworld's terrain: same router, same climate sampler. */
    public static void installWelkin(ServerLevel welkin) {
        MinecraftServer server = welkin.getServer();
        ServerLevel overworld = server.overworld();
        installOverworld(overworld);
        adopt(welkin.getChunkSource().randomState(), overworld.getChunkSource().randomState());
        ExileWilderness.LOGGER.info("The Welkin: terrain adopted from the overworld; floor {}, cloud sea at {}.",
                Welkin.FLOOR, Welkin.SEA_TOP);
    }

    /** For SeaWiring, after its pass: says what the wiring did. */
    public static void logged() {
        Lift s = config.uplift();
        if (lifted != null) {
            ExileWilderness.LOGGER.info("The Welkin: ground over {} lifted by up to {} (span {}, power {}); the top fade is off.",
                    s.from(), s.rise(), s.span(), s.power());
        }
    }

    public static void onServerStopped() {
        wired = false;
        lifted = null;
        natural = null;
        config = SkyConfig.OFF;
        SeaDeeps.onServerStopped();
    }

    /** The lifted ground's height at (x, z), or NaN before the wiring. Excludes the crags (up to {@link #CRAGS}). */
    public static double ground(int x, int z) {
        DensityFunction f = lifted;
        return f == null ? Double.NaN : Lift.height(f.compute(new DensityFunction.SinglePointContext(x, 0, z)));
    }

    /** The ground's height at (x, z) before the lift, or NaN before the wiring. */
    public static double naturalGround(int x, int z) {
        DensityFunction f = natural;
        return f == null ? Double.NaN : Lift.height(f.compute(new DensityFunction.SinglePointContext(x, 0, z)));
    }

    /** How far the crags and plateaus may stand over the offset's ground. */
    public static final int CRAGS = 128;

    /**
     * Whether any ground in this chunk (or just past it) may reach {@code floor}. True when the wiring is unknown, so a
     * chunk is never left empty by mistake.
     */
    public static boolean mayReach(ChunkPos chunk, int floor) {
        if (lifted == null) {
            return true;
        }
        int x0 = chunk.getMinBlockX() - 8;
        int z0 = chunk.getMinBlockZ() - 8;
        for (int dx = 0; dx <= 32; dx += 8) {
            for (int dz = 0; dz <= 32; dz += 8) {
                if (ground(x0 + dx, z0 + dz) + CRAGS >= floor) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void adopt(RandomState into, RandomState from) {
        ((RandomStateAccessor) (Object) into).exile$setRouter(from.router());
        ((RandomStateAccessor) (Object) into).exile$setSampler(from.sampler());
    }
}
