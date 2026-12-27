package com.cybersicilian.exile_wilderness.world.sea;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.noise.Bounded;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The terrain's continentalness eased toward the Boundary Seas' (BoundarySea.continents): the same everywhere inland,
 * falling through the shore band to deep ocean at the land's circle and past it, and lifted to inland round the
 * Foundry (BoundarySea.Home). SeaWiring puts it round the
 * overworld's continentalness function, so every spline that reads it (height, roughness, rivers, the biome climate)
 * sees the coast. Registered as a density function type, so a data pack may use it too.
 *
 * <p>{@code lift} is added to the terrain's own continentalness before the home land and the coast: globe/SeaShare
 * sets it so the ball holds {@code boundary_sea.sea_share} of sea on every seed (the same as raising Tectonic's
 * {@code ocean_offset}, so the coastlines stay the noise's own).
 */
public record SeaContinents(DensityFunction argument, BoundarySea sea, double lift) implements Bounded {
    public static final MapCodec<SeaContinents> DATA = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("argument").forGetter(SeaContinents::argument),
            Codec.INT.fieldOf("radius").forGetter(s -> s.sea.radius()),
            Codec.INT.optionalFieldOf("shore", 512).forGetter(s -> s.sea.shore()),
            Codec.DOUBLE.optionalFieldOf("continentalness", -0.47).forGetter(s -> s.sea.continentalness()),
            Codec.INT.optionalFieldOf("home_radius", 0).forGetter(s -> s.sea.home().radius()),
            Codec.INT.optionalFieldOf("home_shore", 0).forGetter(s -> s.sea.home().shore()),
            Codec.DOUBLE.optionalFieldOf("home_continentalness", 0.1).forGetter(s -> s.sea.home().continentalness()),
            Codec.DOUBLE.optionalFieldOf("lift", 0.0).forGetter(SeaContinents::lift)
    ).apply(i, (arg, radius, shore, value, homeRadius, homeShore, homeValue, lift) -> new SeaContinents(arg,
            new BoundarySea(radius, 0, shore, value, 0, List.of(), new BoundarySea.Home(homeRadius, homeShore, homeValue), 0),
            lift)));
    public static final KeyDispatchDataCodec<SeaContinents> CODEC = KeyDispatchDataCodec.of(DATA);

    private static final DeferredRegister<MapCodec<? extends DensityFunction>> TYPES =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, ExileWilderness.MODID);

    static {
        TYPES.register("boundary_sea", () -> DATA);
    }

    public SeaContinents(DensityFunction argument, BoundarySea sea) {
        this(argument, sea, 0);
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        Deepened.register(modBus);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(SeaCommands::register);
        // The Fathom, the deep sea's own dimension (docs/fathom.md): its generator, terrain on load, and the crossing.
        FathomGenerator.register(modBus);
        HoldRegistration.register(modBus);
        var bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, (net.neoforged.neoforge.event.level.LevelEvent.Load e) -> {
            if (e.getLevel() instanceof net.minecraft.server.level.ServerLevel level && Fathom.is(level)) {
                try {
                    FathomWiring.install(level);
                    HoldSites.install(level);
                } catch (RuntimeException ex) {
                    // Without its terrain the Fathom is solid rock (its settings' stand-in), and nothing crosses into it.
                    com.cybersicilian.exile_wilderness.ExileWilderness.LOGGER.error("The Fathom: could not take its "
                            + "terrain from the overworld; it stays solid rock.", ex);
                }
            }
        });
        bus.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> HoldSites.clear());
        bus.addListener(SeaCrossing::onPlayerTick);
        bus.addListener(SeaCrossing::onEntityTick);
        bus.addListener(SeaCrossing::onServerTick);
        bus.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> SeaCrossing.onServerStopped());
    }

    /** The same, its continentalness lifted by {@code by} (not added to any lift it had, so lifting twice is once). */
    public SeaContinents withLift(double by) {
        return new SeaContinents(argument, sea, by);
    }

    @Override
    public double compute(FunctionContext ctx) {
        return sea.continents(argument.compute(ctx) + lift, ctx.blockX(), ctx.blockZ());
    }

    @Override
    public void fillArray(double[] array, ContextProvider provider) {
        provider.fillAllDirectly(array, this);
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new SeaContinents(argument.mapAll(visitor), sea, lift));
    }

    @Override
    public double minValue() {
        return Math.min(argument.minValue() + lift, sea.continentalness());
    }

    @Override
    public double maxValue() {
        return Math.max(Math.max(argument.maxValue() + lift, sea.continentalness()),
                sea.home().on() ? sea.home().continentalness() : Double.NEGATIVE_INFINITY);
    }

    @Override
    public List<DensityFunction> reads() {
        return List.of(argument);
    }

    @Override
    public boolean heightFree() {
        return true;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}
