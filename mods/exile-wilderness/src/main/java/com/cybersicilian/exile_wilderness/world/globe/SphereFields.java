package com.cybersicilian.exile_wilderness.world.globe;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.mixin.RandomStateAccessor;
import com.cybersicilian.exile_wilderness.world.rings.RingInstaller;
import com.cybersicilian.exile_wilderness.world.sea.BoundarySea;
import com.cybersicilian.exile_wilderness.world.sea.SeaContinents;
import com.mojang.serialization.MapCodec;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunction.NoiseHolder;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.synth.BlendedNoise;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

/**
 * Generated on the sphere (docs/globe.md, #1612, rule 1; #1614): a layer's terrain with every noise read on its ball,
 * not the map. Ian (2026-12-01): no fallback, detail noise included, so the globe looks uniform. Every noise read in
 * the router and the climate sampler moves by {@link SphereField}'s one rule, 2D or 3D: {@code noise} and
 * {@code shifted_noise} become {@link SphereNoise}, the warp {@link SphereShift}, the spaghetti caves'
 * {@code weird_scaled_sampler} {@link SphereWeird}, the base 3D terrain's {@code old_blended_noise}
 * {@link SphereBlended}; the surface's noises move too ({@link SphereSurface}). Nothing is matched by id, so
 * vanilla's, Tectonic's, the Undergarden's and the Nether mods' routers all move the same way, and so does a function
 * reached through a spline's coordinate. What is wrapped round a field stays outside it, reading the map: the
 * Boundary Seas' coast (SeaContinents) and the Welkin's lift, both functions of the distance from the Foundry, which
 * the ball keeps. A density function type from another mod is left as it is and named in the log. What still lays
 * itself out on the map on purpose (the aquifer's cell grid, carvers, the blended noise's smear, the End) is listed in
 * docs/globe.md § Generated on the sphere (#1638).
 *
 * <p>The overworld moves in SeaWiring's pass, on the sphere of {@code boundary_sea.sphere_radius}. The layers below
 * (#1618) move as they load, each on its own sphere: the Undergarden 1:4 (797), the Nether 1:8 (399), the Core 1:16
 * (199). They still don't wrap (default f): only how their content is laid out changes, not their edges. Caches are
 * untouched (the moved functions are pure functions of the block), so a chunk's caches fill as before.
 */
public final class SphereFields {
    /** Each lower layer's sphere as a share of the crust's (docs/globe.md § The layers; rings/dimensions.json). */
    private static final Map<ResourceKey<Level>, Double> LAYERS = Map.of(
            GlobeLayers.UNDERGARDEN, 0.25, Level.NETHER, 0.125, GlobeLayers.CORE, GlobeLayers.CORE_SCALE);

    private static final DeferredRegister<MapCodec<? extends DensityFunction>> TYPES =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, ExileWilderness.MODID);

    static {
        TYPES.register("sphere_noise", () -> SphereNoise.DATA);
        TYPES.register("sphere_shift", () -> SphereShift.DATA);
        TYPES.register("sphere_weird_scaled_sampler", () -> SphereWeird.DATA);
        TYPES.register("sphere_blended_noise", () -> SphereBlended.DATA);
    }

    private SphereFields() {
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        NeoForge.EVENT_BUS.addListener(SphereFields::onLevelLoad);
    }

    /**
     * The overworld (SeaWiring's pass, on its freshly wired state): its noise on the sphere of the Boundary Seas'
     * radius, with the share of sea inside the shore band that the ring data asks for, or else that the flat map gave
     * this seed (SeaShare).
     */
    public static void putOverworld(RandomState into, RandomState from, BoundarySea sea, NoiseGeneratorSettings settings) {
        double radius = sea.sphere();
        put(into, from, radius, "the overworld", settings,
                SeaShare.keep(from.router(), radius, sea.radius() - sea.shore(), settings.seaLevel(), sea.seaShare()));
    }

    /**
     * Gives {@code into} the router and climate sampler of {@code from} with every noise read on a sphere of this
     * radius, the tuned noise (if any) scaled, and its surface's noises on the same ball. Moving a moved state again
     * changes nothing.
     */
    static void put(RandomState into, RandomState from, double radius, String layer, NoiseGeneratorSettings settings,
                    @Nullable Tuning tuning) {
        Mover mover = new Mover(radius, tuning);
        Climate.Sampler s = from.sampler();
        Climate.Sampler sampler = new Climate.Sampler(s.temperature().mapAll(mover), s.humidity().mapAll(mover),
                s.continentalness().mapAll(mover), s.erosion().mapAll(mover), s.depth().mapAll(mover),
                s.weirdness().mapAll(mover), s.spawnTarget());
        ((RandomStateAccessor) (Object) into).exile$setRouter(from.router().mapAll(mover));
        ((RandomStateAccessor) (Object) into).exile$setSampler(sampler);
        SphereSurface.put(into, radius, settings);
        ExileWilderness.LOGGER.info("Generated on the sphere: {} reads {} noises, and its surface's, on a ball of "
                + "radius {}: {}.", layer, mover.moved.size(), Math.round(radius), mover.moved);
        if (!mover.left.isEmpty()) {
            ExileWilderness.LOGGER.warn("Generated on the sphere: {} keeps {} as they are (density function types the "
                    + "globe doesn't know; any noise they read stays on the map).", layer, mover.left);
        }
        Map.of("temperature", sampler.temperature(), "humidity", sampler.humidity(), "continentalness",
                sampler.continentalness(), "erosion", sampler.erosion(), "weirdness", sampler.weirdness())
                .forEach((name, f) -> {
                    if (onMap(f)) {
                        ExileWilderness.LOGGER.warn("Generated on the sphere: {}'s {} is still read on the map.", layer, name);
                    }
                });
    }

    /** The layers below (#1618) move as they load, after the overworld, whose load reads the sea and its sphere. */
    static void onLevelLoad(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Double share = LAYERS.get(level.dimension());
        BoundarySea sea = RingInstaller.sea();
        if (share == null || !sea.on()
                || !(level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator noise)) {
            return;
        }
        RandomState state = level.getChunkSource().randomState();
        put(state, state, sea.sphere() * share, level.dimension().location().toString(),
                noise.generatorSettings().value(), null);
    }

    /** True when a function reads noise and none of it on the ball. */
    private static boolean onMap(DensityFunction f) {
        boolean[] reads = new boolean[2]; // any noise, noise on the ball
        f.mapAll(new DensityFunction.Visitor() {
            @Override
            public DensityFunction apply(DensityFunction g) {
                reads[0] |= g instanceof BlendedNoise;
                reads[1] |= g instanceof SphereNoise || g instanceof SphereWeird || g instanceof SphereBlended;
                return g;
            }

            @Override
            public NoiseHolder visitNoise(NoiseHolder noise) {
                reads[0] = true;
                return noise;
            }
        });
        return reads[0] && !reads[1];
    }

    /**
     * SeaShare's hold on the continents: a moved noise scaled by a factor (none when {@code noise} is null), and the
     * Boundary Seas' eased continentalness lifted by {@code lift} (SeaContinents.withLift).
     */
    record Tuning(@Nullable ResourceKey<NormalNoise.NoiseParameters> noise, double factor, double lift) {
        static Tuning scaled(ResourceKey<NormalNoise.NoiseParameters> noise, double factor) {
            return new Tuning(noise, factor, 0);
        }

        static Tuning lifted(double lift) {
            return new Tuning(null, 1, lift);
        }
    }

    /** Moves every noise read onto the ball (see the class comment); everything else maps to itself. */
    static final class Mover implements DensityFunction.Visitor {
        private final double radius;
        private final @Nullable Tuning tuning;
        /** The noises now read on the ball. */
        private final Set<String> moved = new TreeSet<>();
        /** Other mods' density function types, left as they are. */
        private final Set<String> left = new TreeSet<>();

        Mover(double radius, @Nullable Tuning tuning) {
            this.radius = radius;
            this.tuning = tuning;
        }

        @Override
        @SuppressWarnings("deprecation") // Noise.xzScale: vanilla marks it so only to steer data packs to shifted_noise
        public DensityFunction apply(DensityFunction f) {
            // mapAll maps a function's arguments first, so a noise's warp arrives here already on the ball
            return switch (f) {
                case DensityFunctions.ShiftedNoise s ->
                        onBall(s.noise(), s.xzScale(), s.yScale(), s.shiftX(), s.shiftY(), s.shiftZ());
                case DensityFunctions.Noise n -> onBall(n.noise(), n.xzScale(), n.yScale(), DensityFunctions.zero(),
                        DensityFunctions.zero(), DensityFunctions.zero());
                case DensityFunctions.ShiftA a -> new SphereShift(note(a.offsetNoise()), SphereField.SHIFT_X, false, radius);
                case DensityFunctions.ShiftB b -> new SphereShift(note(b.offsetNoise()), SphereField.SHIFT_Z, false, radius);
                case DensityFunctions.Shift s -> new SphereShift(note(s.offsetNoise()), SphereField.SHIFT_X, true, radius);
                case DensityFunctions.WeirdScaledSampler w ->
                        new SphereWeird(w.input(), note(w.noise()), w.rarityValueMapper(), radius);
                case BlendedNoise b -> {
                    moved.add("old_blended_noise");
                    yield new SphereBlended(b, radius);
                }
                case SeaContinents c when tuning != null && tuning.lift() != 0 -> c.withLift(tuning.lift());
                default -> unmoved(f);
            };
        }

        private DensityFunction onBall(NoiseHolder noise, double xzScale, double yScale, DensityFunction shiftX,
                                       DensityFunction shiftY, DensityFunction shiftZ) {
            DensityFunction sphere = new SphereNoise(note(noise), xzScale, yScale, shiftX, third(shiftX, shiftY),
                    shiftZ, radius);
            return tuning != null && tuning.noise() != null && noise.noiseData().is(tuning.noise())
                    ? DensityFunctions.mul(sphere, DensityFunctions.constant(tuning.factor())) : sphere;
        }

        /**
         * The warp's third component: on the map a constant (vanilla's 2D fields take none), on the ball shift_x's
         * warp turned once more, so the warp moves a read every way across the surface, at the equator as at the pole.
         */
        private static DensityFunction third(DensityFunction x, DensityFunction y) {
            if (y.minValue() != y.maxValue()) {
                return y;
            }
            DensityFunction turned = x.mapAll(f -> f instanceof SphereShift s ? s.turned() : f);
            if (turned.equals(x)) {
                return y;
            }
            return y.maxValue() == 0 ? turned : DensityFunctions.add(turned, y);
        }

        private NoiseHolder note(NoiseHolder noise) {
            noise.noiseData().unwrapKey().ifPresent(k -> moved.add(k.location().toString()));
            return noise;
        }

        /** Vanilla's other functions read no noise but the End's; ours are on the ball or read the map on purpose. */
        private DensityFunction unmoved(DensityFunction f) {
            String owner = f.getClass().getName();
            if (!owner.startsWith("net.minecraft.") && !owner.startsWith("com.cybersicilian.")) {
                ResourceLocation type = BuiltInRegistries.DENSITY_FUNCTION_TYPE.getKey(f.codec().codec());
                left.add(type != null ? type.toString() : owner);
            }
            return f;
        }
    }
}
