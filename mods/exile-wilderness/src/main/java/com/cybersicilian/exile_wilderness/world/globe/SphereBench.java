package com.cybersicilian.exile_wilderness.world.globe;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.mixin.RandomStateAccessor;
import com.cybersicilian.exile_wilderness.world.rings.RingBiomeSource;
import com.cybersicilian.exile_wilderness.world.rings.RingLayout;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.pools.JigsawJunction;
import net.minecraft.world.level.levelgen.synth.BlendedNoise;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.jetbrains.annotations.Nullable;

/**
 * {@code /exile_wilderness sphere bench|survey} (op 2): the overworld on the ball (#1614) measured against the flat
 * map it replaces, in one running server, on the same seed and wiring, so load on the machine falls on both alike.
 * <ul>
 * <li>{@code bench [r] [chunks]}: noise fill and biomes per chunk, flat against ball, for fresh chunks round the
 * parallel r out (rounds alternate, median of six); noise reads per chunk, and the time per read. The ball's terrain
 * differs from the map's, and splines read some noises only on some ground, so the read count is part of the cost
 * (#1637).
 * <li>{@code survey [points]}: share of sea by ring and land heights, by ball area, flat against ball.
 * </ul>
 * Each runs on its own thread and reports to the caller and the log ({@code [sphere]}).
 */
public final class SphereBench {
    private static final int ROUNDS = 6;

    /** The overworld wired on the flat map (SeaWiring's state before the ball), the sphere and the land's circle. */
    private record Wiring(RandomState flat, double radius, int land) {
    }

    private static volatile @Nullable Wiring wiring;

    private SphereBench() {
    }

    /** For SeaWiring: the overworld's state on the flat map, which the ball's was moved from. */
    public static void remember(RandomState flat, double radius, int land) {
        wiring = new Wiring(flat, radius, land);
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("exile_wilderness").requires(s -> s.hasPermission(2))
                .then(Commands.literal("sphere")
                        .then(Commands.literal("bench").executes(c -> run(c, (w, l, out) -> bench(l, w, 9000, 64, out)))
                                .then(Commands.argument("r", IntegerArgumentType.integer(0, 10000))
                                        .executes(c -> run(c, (w, l, out) -> bench(l, w, arg(c, "r"), 64, out)))
                                        .then(Commands.argument("chunks", IntegerArgumentType.integer(4, 1024))
                                                .executes(c -> run(c, (w, l, out) -> bench(l, w, arg(c, "r"),
                                                        arg(c, "chunks"), out))))))
                        .then(Commands.literal("survey").executes(c -> run(c, (w, l, out) -> survey(l, w, 6000, out)))
                                .then(Commands.argument("points", IntegerArgumentType.integer(100, 100000))
                                        .executes(c -> run(c, (w, l, out) -> survey(l, w, arg(c, "points"), out)))))));
    }

    private interface Task {
        void run(Wiring w, ServerLevel overworld, Consumer<String> out);
    }

    private static int arg(CommandContext<CommandSourceStack> c, String name) {
        return IntegerArgumentType.getInteger(c, name);
    }

    private static int run(CommandContext<CommandSourceStack> c, Task task) {
        Wiring w = wiring;
        CommandSourceStack src = c.getSource();
        if (w == null) {
            src.sendFailure(Component.literal("The overworld isn't on the ball (the ring data has no boundary_sea)."));
            return 0;
        }
        MinecraftServer server = src.getServer();
        Consumer<String> out = line -> {
            ExileWilderness.LOGGER.info("[sphere] {}", line);
            server.execute(() -> src.sendSuccess(() -> Component.literal(line), false));
        };
        Thread t = new Thread(() -> {
            try {
                task.run(w, server.overworld(), out);
            } catch (RuntimeException e) {
                ExileWilderness.LOGGER.error("[sphere] failed", e);
                out.accept("Failed: " + e);
            }
        }, "exile-sphere");
        t.setDaemon(true);
        t.start();
        return 1;
    }

    private static void bench(ServerLevel level, Wiring w, int r, int n, Consumer<String> out) {
        NoiseBasedChunkGenerator gen = (NoiseBasedChunkGenerator) level.getChunkSource().getGenerator();
        RandomState flat = w.flat();
        RandomState ball = level.getChunkSource().randomState();
        List<ChunkPos> at = round(r, n);
        fill(level, gen, flat, at);
        fill(level, gen, ball, at);
        long[] f = new long[ROUNDS];
        long[] b = new long[ROUNDS];
        for (int i = 0; i < ROUNDS; i++) {
            boolean flatFirst = i % 2 == 0;
            long first = fill(level, gen, flatFirst ? flat : ball, at);
            long second = fill(level, gen, flatFirst ? ball : flat, at);
            f[i] = flatFirst ? first : second;
            b[i] = flatFirst ? second : first;
        }
        double mf = median(f) / at.size() / 1000.0;
        double mb = median(b) / at.size() / 1000.0;
        LongAdder rf = new LongAdder();
        LongAdder rb = new LongAdder();
        fill(level, gen, counted(level, flat, rf), at);
        fill(level, gen, counted(level, ball, rb), at);
        double nf = rf.sum() / (double) at.size();
        double nb = rb.sum() / (double) at.size();
        out.accept(String.format(Locale.ROOT, "Noise fill and biomes, %d chunks round r %d, median of %d: flat %.0f us, "
                + "ball %.0f us a chunk (%+.1f%%).", at.size(), r, ROUNDS, mf, mb, 100 * (mb - mf) / mf));
        out.accept(String.format(Locale.ROOT, "Noise reads a chunk: flat %.0f, ball %.0f (%+.1f%%); a chunk's time per "
                + "read: flat %.0f ns, ball %.0f ns (%+.1f%%).", nf, nb, 100 * (nb - nf) / nf, 1000 * mf / nf,
                1000 * mb / nb, 100 * (mb / nb - mf / nf) / (mf / nf)));
    }

    /** Noise fill and biomes for fresh chunks at these positions; nanoseconds for all of them. */
    private static long fill(ServerLevel level, NoiseBasedChunkGenerator gen, RandomState state, List<ChunkPos> at) {
        NoiseGeneratorSettings settings = gen.generatorSettings().value();
        Registry<Biome> biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        Aquifer.FluidStatus lava = new Aquifer.FluidStatus(-54, Blocks.LAVA.defaultBlockState());
        Aquifer.FluidStatus sea = new Aquifer.FluidStatus(settings.seaLevel(), settings.defaultFluid());
        Aquifer.FluidPicker fluids = (x, y, z) -> y < Math.min(-54, settings.seaLevel()) ? lava : sea;
        long t0 = System.nanoTime();
        for (ChunkPos p : at) {
            ProtoChunk chunk = new ProtoChunk(p, UpgradeData.EMPTY, level, biomes, null);
            // Its own noise chunk with no structures near, so neither step asks the level for structure references.
            chunk.getOrCreateNoiseChunk(c -> NoiseChunk.forChunk(c, state,
                    new Beardifier(new ObjectArrayList<Beardifier.Rigid>().iterator(),
                            new ObjectArrayList<JigsawJunction>().iterator()), settings, fluids, Blender.empty()));
            gen.createBiomes(state, Blender.empty(), level.structureManager(), chunk).join();
            gen.fillFromNoise(Blender.empty(), state, level.structureManager(), chunk).join();
        }
        return System.nanoTime() - t0;
    }

    /** A state with this one's router and climate, each noise read counted. */
    private static RandomState counted(ServerLevel level, RandomState from, LongAdder reads) {
        NoiseBasedChunkGenerator gen = (NoiseBasedChunkGenerator) level.getChunkSource().getGenerator();
        RandomState s = RandomState.create(gen.generatorSettings().value(),
                level.registryAccess().lookupOrThrow(Registries.NOISE), level.getSeed());
        DensityFunction.Visitor count = f -> readsNoise(f) ? new Counted(f, reads) : f;
        Climate.Sampler c = from.sampler();
        ((RandomStateAccessor) (Object) s).exile$setRouter(from.router().mapAll(count));
        ((RandomStateAccessor) (Object) s).exile$setSampler(new Climate.Sampler(c.temperature().mapAll(count),
                c.humidity().mapAll(count), c.continentalness().mapAll(count), c.erosion().mapAll(count),
                c.depth().mapAll(count), c.weirdness().mapAll(count), c.spawnTarget()));
        return s;
    }

    /** The functions that read a noise themselves, on the map and on the ball. */
    private static boolean readsNoise(DensityFunction f) {
        return f instanceof DensityFunctions.Noise || f instanceof DensityFunctions.ShiftedNoise
                || f instanceof DensityFunctions.ShiftA || f instanceof DensityFunctions.ShiftB
                || f instanceof DensityFunctions.Shift || f instanceof DensityFunctions.WeirdScaledSampler
                || f instanceof BlendedNoise || f instanceof SphereNoise || f instanceof SphereShift
                || f instanceof SphereWeird || f instanceof SphereBlended;
    }

    /** n chunks spread round the parallel r out. */
    private static List<ChunkPos> round(int r, int n) {
        Set<ChunkPos> out = new LinkedHashSet<>();
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * (i + 0.5) / n;
            out.add(new ChunkPos(Math.floorDiv((int) Math.floor(r * Math.sin(a)), 16),
                    Math.floorDiv((int) Math.floor(r * Math.cos(a)), 16)));
        }
        return new ArrayList<>(out);
    }

    private static double median(long[] v) {
        long[] s = v.clone();
        Arrays.sort(s);
        return s.length % 2 == 1 ? s[s.length / 2] : (s[s.length / 2 - 1] + s[s.length / 2]) / 2.0;
    }

    private static void survey(ServerLevel level, Wiring w, int n, Consumer<String> out) {
        NoiseBasedChunkGenerator gen = (NoiseBasedChunkGenerator) level.getChunkSource().getGenerator();
        int seaLevel = gen.generatorSettings().value().seaLevel();
        List<Integer> bands = new ArrayList<>();
        if (gen.getBiomeSource() instanceof RingBiomeSource rings && rings.layout() != null) {
            for (RingLayout.Ring ring : rings.layout().rings()) {
                bands.add(Math.min(ring.outer(), w.land()));
            }
        }
        if (bands.isEmpty() || bands.get(bands.size() - 1) < w.land()) {
            bands.add(w.land());
        }
        double[][] pts = SphereField.evenOnBall(w.land(), w.radius(), n); // each stands for the same area of the ball
        for (RandomState state : List.of(w.flat(), level.getChunkSource().randomState())) {
            int[] h = IntStream.range(0, pts.length).parallel().map(i -> gen.getBaseHeight((int) Math.floor(pts[i][0]),
                    (int) Math.floor(pts[i][1]), Heightmap.Types.OCEAN_FLOOR_WG, level, state)).toArray();
            int[] sea = new int[bands.size()];
            int[] all = new int[bands.size()];
            List<Integer> land = new ArrayList<>();
            for (int i = 0; i < pts.length; i++) {
                double r = Math.hypot(pts[i][0], pts[i][1]);
                int k = 0;
                while (k < bands.size() - 1 && r >= bands.get(k)) {
                    k++;
                }
                all[k]++;
                if (h[i] <= seaLevel) {
                    sea[k]++;
                } else {
                    land.add(h[i] - 1);
                }
            }
            land.sort(Integer::compare);
            StringBuilder byRing = new StringBuilder();
            for (int k = 0; k < bands.size(); k++) {
                byRing.append(k == 0 ? "" : ", ").append(Math.round(100.0 * sea[k] / Math.max(1, all[k])));
            }
            long high = land.stream().filter(y -> y >= 150).count();
            out.accept(String.format(Locale.ROOT, "%s: %.0f%% sea inside %d by ball area (rings %s%%); land Y median %d, "
                    + "90th %d, %.0f%% at 150 and over (%d points).", state == w.flat() ? "Flat" : "Ball",
                    100.0 * Arrays.stream(sea).sum() / pts.length, w.land(), byRing,
                    land.isEmpty() ? 0 : land.get(land.size() / 2), land.isEmpty() ? 0 : land.get(land.size() * 9 / 10),
                    land.isEmpty() ? 0 : 100.0 * high / land.size(), pts.length));
        }
    }

    /** A noise-reading function that counts its reads; for the bench only, never serialized. */
    private record Counted(DensityFunction field, LongAdder reads) implements DensityFunction {
        @Override
        public double compute(FunctionContext ctx) {
            reads.increment();
            return field.compute(ctx);
        }

        @Override
        public void fillArray(double[] array, ContextProvider provider) {
            provider.fillAllDirectly(array, this);
        }

        @Override
        public DensityFunction mapAll(Visitor visitor) {
            return visitor.apply(new Counted(field.mapAll(visitor), reads));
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
