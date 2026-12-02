package com.cybersicilian.exile_wilderness.world.sea;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.mixin.RandomStateAccessor;
import com.cybersicilian.exile_wilderness.world.globe.SphereCommands;
import com.cybersicilian.exile_wilderness.world.globe.SphereFields;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * Puts the Boundary Seas into the overworld's terrain: when the overworld loads (RingInstaller, before any chunk
 * generates), its noise is wired again from its settings with every reference to the continentalness function
 * wrapped in {@link SeaContinents}, and the level's RandomState takes the new router and climate sampler. Done in code
 * rather than a data pack override so Tectonic's built-in pack can't win the load order. Only this level's wiring is
 * touched: the Nether, the End and other worlds keep theirs. The wrap is done in SeaHolderMixin, on the one thread and
 * for the one call this sets it for.
 */
public final class SeaWiring {
    private record Wiring(BoundarySea sea, ResourceKey<DensityFunction> target) {
    }

    private static final ThreadLocal<Wiring> ACTIVE = new ThreadLocal<>();

    private SeaWiring() {
    }

    /**
     * @param onSphere read every 2D field at the sphere point (docs/globe.md § Generated on the sphere, #1614), on the
     *                 sphere the sea's pole makes; else the fields lie on the flat map
     */
    public static void install(ServerLevel level, BoundarySea sea, boolean onSphere) {
        if (!sea.on() || !(level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator noise)) {
            return;
        }
        Registry<DensityFunction> functions = level.registryAccess().registryOrThrow(Registries.DENSITY_FUNCTION);
        ResourceKey<DensityFunction> target = null;
        for (String id : sea.continents()) {
            ResourceKey<DensityFunction> k = ResourceKey.create(Registries.DENSITY_FUNCTION, ResourceLocation.parse(id));
            if (functions.containsKey(k)) {
                target = k;
                break;
            }
        }
        if (target == null) {
            ExileWilderness.LOGGER.error("Boundary Seas: none of {} is a density function here, so the land runs on past "
                    + "the circle (the sea's biome and the wrap still apply).", sea.continents());
            return;
        }
        RandomState state = level.getChunkSource().randomState();
        RandomState fresh;
        ACTIVE.set(new Wiring(sea, target));
        try {
            // The Welkin's lift wires in the same pass (docs/welkin.md), so the overworld is wired once.
            fresh = com.cybersicilian.exile_wilderness.world.noise.NoiseRewiring.during(
                    com.cybersicilian.exile_wilderness.world.sky.SkyWiring.overworldWraps(level),
                    () -> RandomState.create(noise.generatorSettings().value(),
                            level.registryAccess().lookupOrThrow(Registries.NOISE), level.getSeed()));
        } finally {
            ACTIVE.remove();
        }
        NoiseRouter router = fresh.router();
        Climate.Sampler sampler = fresh.sampler();
        if (onSphere) {
            SphereFields.Sphering ball = SphereFields.onSphere(sea.sphere());
            router = ball.router(router);
            sampler = ball.sampler(sampler);
            com.cybersicilian.exile_wilderness.world.sky.SkyWiring.reroute(ball::function);
            ExileWilderness.LOGGER.info("Fields on the ball (a sphere of radius {}): {}.", Math.round(sea.sphere()),
                    ball.census());
        }
        SphereCommands.remember(fresh, sea.sphere(), sea.radius(), onSphere);
        ((RandomStateAccessor) (Object) state).exile$setRouter(router);
        ((RandomStateAccessor) (Object) state).exile$setSampler(sampler);
        com.cybersicilian.exile_wilderness.world.sky.SkyWiring.logged();
        ExileWilderness.LOGGER.info("Boundary Seas: {} eased to the sea from {} out; open sea past {}, over the south"
                + " pole at {} (a sphere of radius {}).", target.location(), sea.radius() - sea.shore(), sea.radius(),
                sea.half(), Math.round(sea.sphere()));
    }

    /**
     * For SeaHolderMixin: while install is wiring, a reference to the continentalness function comes back wrapped,
     * mapped as HolderHolder.mapAll would map it; otherwise null and the reference maps as usual.
     */
    @Nullable
    public static DensityFunction wrap(Holder<DensityFunction> function, DensityFunction.Visitor visitor) {
        Wiring w = ACTIVE.get();
        if (w == null || !function.is(w.target)) {
            return null;
        }
        DensityFunction inner = function.value().mapAll(visitor);
        DensityFunction eased = visitor.apply(new SeaContinents(inner, w.sea));
        DensityFunction cached = visitor.apply(DensityFunctions.flatCache(eased));
        return visitor.apply(new DensityFunctions.HolderHolder(Holder.direct(cached)));
    }
}
