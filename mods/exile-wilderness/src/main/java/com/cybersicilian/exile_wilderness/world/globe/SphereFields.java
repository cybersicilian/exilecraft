package com.cybersicilian.exile_wilderness.world.globe;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.mojang.serialization.MapCodec;
import java.lang.reflect.RecordComponent;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.LongAdder;
import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Fields on the ball (docs/globe.md § Generated on the sphere, rule 1; #1614): a wired noise router with every 2D
 * field read at the sphere point. Continentalness, erosion, ridges, temperature, vegetation, Tectonic's islands and
 * regions, the terrain's detail noises and the warp (shift_x, shift_z) all become {@link SphereNoise} or
 * {@link SphereShift}. 3D noises (caves, the 3D terrain, aquifers, ore veins) stay as they are: per-block, as rule 4
 * keeps decoration.
 *
 * <p>Runs on a router already wired for a seed (RandomState's), so every noise is bound and only the leaves change.
 * Every cache marker above them stays where it was, and the new leaves are pure functions of the column, so the
 * caches still key on the real column. Knows vanilla's 2D leaves ({@code shifted_noise} and {@code noise} with
 * y_scale 0, shift_a, shift_b) and Tectonic's {@code config_noise} (read by reflection: Tectonic is optional). A leaf of
 * another mod's type stays on the map, and {@link Sphering#census} names it.
 */
public final class SphereFields {
    private static final String TECTONIC_NOISE = "dev.worldgen.tectonic.worldgen.densityfunction.ConfigNoise";
    private static final DeferredRegister<MapCodec<? extends DensityFunction>> TYPES =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, ExileWilderness.MODID);

    static {
        TYPES.register("on_sphere", () -> SphereNoise.DATA);
        TYPES.register("sphere_shift", () -> SphereShift.DATA);
    }

    private SphereFields() {
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }

    /** A pass putting a wired router's 2D fields on a sphere of {@code radius}. */
    public static Sphering onSphere(double radius) {
        return new Sphering(radius, true, null);
    }

    /**
     * For measuring: a pass that leaves every field where it is ({@code convert} false) or puts it on the ball, and
     * counts each field-leaf evaluation (not the shifts) into {@code counter}.
     */
    public static Sphering counting(double radius, boolean convert, LongAdder counter) {
        return new Sphering(radius, convert, counter);
    }

    /** One pass over a router: memoized, so a function shared in the router stays shared. Not thread-safe. */
    public static final class Sphering implements DensityFunction.Visitor {
        private final double radius;
        private final boolean convert;
        private final @Nullable LongAdder counter;
        private final Map<DensityFunction, DensityFunction> memo = new HashMap<>();
        private final Map<String, Integer> onBall = new TreeMap<>();
        private final Map<String, Integer> kept = new TreeMap<>();

        private Sphering(double radius, boolean convert, @Nullable LongAdder counter) {
            this.radius = radius;
            this.convert = convert;
            this.counter = counter;
        }

        public NoiseRouter router(NoiseRouter router) {
            return router.mapAll(this);
        }

        public Climate.Sampler sampler(Climate.Sampler s) {
            return new Climate.Sampler(s.temperature().mapAll(this), s.humidity().mapAll(this),
                    s.continentalness().mapAll(this), s.erosion().mapAll(this), s.depth().mapAll(this),
                    s.weirdness().mapAll(this), s.spawnTarget());
        }

        public DensityFunction function(DensityFunction f) {
            return f.mapAll(this);
        }

        /** What the pass met: "on the ball" by leaf type, and "kept" for 3D noises and unknown custom types. */
        public String census() {
            return "on the ball " + onBall + ", kept " + kept;
        }

        @Override
        public DensityFunction apply(DensityFunction f) {
            DensityFunction done = memo.get(f);
            if (done == null) {
                done = convert(f);
                memo.put(f, done);
            }
            return done;
        }

        private DensityFunction convert(DensityFunction f) {
            if (f instanceof SphereNoise || f instanceof SphereShift || f instanceof Counted) {
                return f;
            }
            if (f instanceof DensityFunctions.ShiftA a) {
                return shift(f, "shift_a", a.offsetNoise(), false);
            }
            if (f instanceof DensityFunctions.ShiftB b) {
                return shift(f, "shift_b", b.offsetNoise(), true);
            }
            DensityFunction field = null;
            String kind = null;
            if (f instanceof DensityFunctions.ShiftedNoise s) {
                if (s.yScale() == 0 && zero(s.shiftY())) {
                    kind = "shifted_noise";
                    field = new SphereNoise(s.noise(), s.shiftX(), s.shiftZ(), s.xzScale(), 1, 0, false, radius);
                } else {
                    tally(kept, "shifted_noise 3D");
                }
            } else if (f instanceof DensityFunctions.Noise n) {
                if (n.yScale() == 0) {
                    kind = "noise";
                    field = new SphereNoise(n.noise(), SphereShift.ZERO, SphereShift.ZERO, n.xzScale(), 1, 0, false, radius);
                } else {
                    tally(kept, "noise 3D");
                }
            } else if (f.getClass().getName().equals(TECTONIC_NOISE)) {
                kind = "tectonic:config_noise";
                field = tectonic(f);
            } else if (!f.getClass().getName().startsWith("net.minecraft.")
                    && !f.getClass().getName().startsWith("com.cybersicilian.")) {
                tally(kept, f.getClass().getName()); // another mod's type: if it reads a 2D noise, it stays on the map
            }
            if (field == null) {
                return f;
            }
            tally(onBall, kind);
            DensityFunction out = convert ? field : f;
            return counter == null ? out : new Counted(out, counter);
        }

        private DensityFunction shift(DensityFunction f, String kind, DensityFunction.NoiseHolder offset, boolean z) {
            tally(onBall, kind);
            return convert ? new SphereShift(offset, z, radius) : f;
        }

        /** Tectonic's config_noise, read through its public record accessors; null if they've changed. */
        private @Nullable DensityFunction tectonic(DensityFunction f) {
            try {
                Map<String, Object> v = new HashMap<>();
                for (RecordComponent c : f.getClass().getRecordComponents()) {
                    v.put(c.getName(), c.getAccessor().invoke(f));
                }
                return new SphereNoise((DensityFunction.NoiseHolder) v.get("noise"), (DensityFunction) v.get("shiftX"),
                        (DensityFunction) v.get("shiftZ"), (double) v.get("scale"), (double) v.get("multiplier"),
                        (double) v.get("offset"), (boolean) v.get("smootherScaling"), radius);
            } catch (ReflectiveOperationException | RuntimeException e) {
                ExileWilderness.LOGGER.warn("Fields on the ball: can't read Tectonic's config_noise ({}); it stays on the map.",
                        e.toString());
                return null;
            }
        }

        private static boolean zero(DensityFunction f) {
            return f.minValue() == 0 && f.maxValue() == 0;
        }

        private static void tally(Map<String, Integer> m, String key) {
            m.merge(key, 1, Integer::sum);
        }
    }

    /** A field leaf that counts its evaluations: for measuring how often the router reaches the leaves. */
    record Counted(DensityFunction field, LongAdder counter) implements DensityFunction {
        @Override
        public double compute(FunctionContext ctx) {
            counter.increment();
            return field.compute(ctx);
        }

        @Override
        public void fillArray(double[] array, ContextProvider provider) {
            provider.fillAllDirectly(array, this);
        }

        @Override
        public DensityFunction mapAll(Visitor visitor) {
            return visitor.apply(new Counted(field.mapAll(visitor), counter));
        }

        @Override
        public double minValue() {
            return field.minValue();
        }

        @Override
        public double maxValue() {
            return field.maxValue();
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            return field.codec();
        }
    }
}
