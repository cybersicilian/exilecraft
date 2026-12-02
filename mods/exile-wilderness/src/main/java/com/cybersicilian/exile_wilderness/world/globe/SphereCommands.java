package com.cybersicilian.exile_wilderness.world.globe;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.mixin.RandomStateAccessor;
import com.cybersicilian.exile_wilderness.world.rings.RingBiomeSource;
import com.cybersicilian.exile_wilderness.world.rings.RingLayout;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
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
import java.util.function.Function;
import java.util.stream.IntStream;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.pools.JigsawJunction;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /exile_wilderness sphere ...} (op 2): the fields on the ball (#1614) measured against the flat map they
 * replace, on the overworld's own wiring and seed. Each runs on its own thread and reports to the caller and the log.
 * <ul>
 * <li>{@code bench [r] [chunks]}: noise fill and biomes per chunk, flat against ball, for chunks round the parallel
 * r out; field-leaf evaluations per chunk (the same count means every cache above the leaves still hits); each
 * field's cost per sample.
 * <li>{@code check [r]}: how much each field changes over 16 blocks on the ball, round the parallel and out from the
 * Foundry. On the ball the two match; on the flat map the step round the parallel spans 1/k blocks.
 * <li>{@code survey [points]}: sea share by ring and land heights, by ball area, flat against ball.
 * <li>{@code use flat|ball}: swaps the live overworld's fields, for pregenerating one patch each way. A dev switch:
 * the Welkin keeps the fields it adopted at load.
 * </ul>
 */
public final class SphereCommands {
    private static final int ROUNDS = 6;
    private static final double GOLDEN = Math.PI * (3 - Math.sqrt(5));
    private static final String[] FIELDS = {"continents", "erosion", "ridges", "temperature", "vegetation"};
    private static final List<Function<NoiseRouter, DensityFunction>> GET = List.of(NoiseRouter::continents,
            NoiseRouter::erosion, NoiseRouter::ridges, NoiseRouter::temperature, NoiseRouter::vegetation);

    /** The overworld as wired on the flat map, the sphere's radius, the land's circle, and whether the ball is live. */
    private record Wiring(RandomState flat, double radius, int land, boolean on) {
    }

    private static volatile @Nullable Wiring wiring;

    private SphereCommands() {
    }

    /** For SeaWiring: the overworld's wiring before the fields go onto the ball. */
    public static void remember(RandomState flat, double radius, int land, boolean on) {
        wiring = new Wiring(flat, radius, land, on);
    }

    public static void register(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> sphere = Commands.literal("sphere")
                .then(Commands.literal("bench").executes(c -> run(c, (w, l, out) -> bench(l, w, 9000, 64, out)))
                        .then(Commands.argument("r", IntegerArgumentType.integer(0, 10000))
                                .executes(c -> run(c, (w, l, out) -> bench(l, w, r(c), 64, out)))
                                .then(Commands.argument("chunks", IntegerArgumentType.integer(4, 1024))
                                        .executes(c -> run(c, (w, l, out) -> bench(l, w, r(c),
                                                IntegerArgumentType.getInteger(c, "chunks"), out))))))
                .then(Commands.literal("check").executes(c -> run(c, (w, l, out) -> check(w, 9000, out)))
                        .then(Commands.argument("r", IntegerArgumentType.integer(32, 10000))
                                .executes(c -> run(c, (w, l, out) -> check(w, r(c), out)))))
                .then(Commands.literal("survey").executes(c -> run(c, (w, l, out) -> survey(l, w, 6000, out)))
                        .then(Commands.argument("points", IntegerArgumentType.integer(100, 100000))
                                .executes(c -> run(c, (w, l, out) -> survey(l, w,
                                        IntegerArgumentType.getInteger(c, "points"), out)))))
                .then(Commands.literal("use")
                        .then(Commands.literal("flat").executes(c -> use(c, false)))
                        .then(Commands.literal("ball").executes(c -> use(c, true))));
        event.getDispatcher().register(Commands.literal("exile_wilderness").requires(s -> s.hasPermission(2)).then(sphere));
    }

    private interface Task {
        void run(Wiring w, ServerLevel overworld, Consumer<String> out);
    }

    private static int r(CommandContext<CommandSourceStack> c) {
        return IntegerArgumentType.getInteger(c, "r");
    }

    private static int run(CommandContext<CommandSourceStack> c, Task task) {
        Wiring w = wiring;
        CommandSourceStack src = c.getSource();
        if (w == null) {
            src.sendFailure(Component.literal("The overworld isn't wired (the ring data has no boundary_sea)."));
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
        RandomState ball = with(level, flat, SphereFields.onSphere(w.radius()));
        List<ChunkPos> at = round(r, n);
        fill(level, gen, flat, at);
        fill(level, gen, ball, at);
        long[] f = new long[ROUNDS];
        long[] b = new long[ROUNDS];
        for (int i = 0; i < ROUNDS; i++) {
            if (i % 2 == 0) {
                f[i] = fill(level, gen, flat, at);
                b[i] = fill(level, gen, ball, at);
            } else {
                b[i] = fill(level, gen, ball, at);
                f[i] = fill(level, gen, flat, at);
            }
        }
        double mf = median(f) / at.size() / 1000.0;
        double mb = median(b) / at.size() / 1000.0;
        out.accept(String.format(Locale.ROOT, "Noise fill and biomes, %d chunks round r %d, median of %d: flat %.0f us, "
                + "ball %.0f us a chunk (%+.1f%%).", at.size(), r, ROUNDS, mf, mb, 100 * (mb - mf) / mf));
        LongAdder cf = new LongAdder();
        LongAdder cb = new LongAdder();
        fill(level, gen, with(level, flat, SphereFields.counting(w.radius(), false, cf)), at);
        fill(level, gen, with(level, flat, SphereFields.counting(w.radius(), true, cb)), at);
        out.accept(String.format(Locale.ROOT, "Field-leaf evaluations a chunk: flat %.1f, ball %.1f.",
                cf.sum() / (double) at.size(), cb.sum() / (double) at.size()));
        NoiseRouter fr = flat.router();
        NoiseRouter br = ball.router();
        StringBuilder cost = new StringBuilder("A field sample, flat/ball (ns):");
        for (int i = 0; i < FIELDS.length; i++) {
            double[] ns = perSample(GET.get(i).apply(fr), GET.get(i).apply(br), r);
            cost.append(String.format(Locale.ROOT, " %s %.0f/%.0f", FIELDS[i], ns[0], ns[1]));
        }
        out.accept(cost.toString());
        SphereFields.Sphering census = SphereFields.onSphere(w.radius());
        census.router(fr);
        out.accept("Leaves: " + census.census() + ".");
    }

    /** Nanoseconds a sample of each function, read at points round r, alternating so neither warms the other's cache. */
    private static double[] perSample(DensityFunction a, DensityFunction b, int r) {
        int m = 20000;
        double sink = 0;
        long ta = 0;
        long tb = 0;
        for (int round = 0; round < 4; round++) {
            long t0 = System.nanoTime();
            for (int i = 0; i < m; i++) {
                sink += a.compute(point(r, i, m, round));
            }
            long t1 = System.nanoTime();
            for (int i = 0; i < m; i++) {
                sink += b.compute(point(r, i, m, round));
            }
            long t2 = System.nanoTime();
            if (round > 0) {
                ta += t1 - t0;
                tb += t2 - t1;
            }
        }
        if (sink == 42.4242) {
            ExileWilderness.LOGGER.debug("[sphere] {}", sink);
        }
        return new double[] {ta / (3.0 * m), tb / (3.0 * m)};
    }

    private static DensityFunction.SinglePointContext point(int r, int i, int m, int round) {
        double a = 2 * Math.PI * (i + 0.25 * round) / m;
        double rr = r + (i % 7) * 3;
        return new DensityFunction.SinglePointContext((int) Math.floor(rr * Math.sin(a)), 0, (int) Math.floor(rr * Math.cos(a)));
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

    /** A RandomState for this level's settings and seed, with the flat wiring's fields put through a pass. */
    private static RandomState with(ServerLevel level, RandomState flat, SphereFields.Sphering pass) {
        NoiseBasedChunkGenerator gen = (NoiseBasedChunkGenerator) level.getChunkSource().getGenerator();
        RandomState s = RandomState.create(gen.generatorSettings().value(),
                level.registryAccess().lookupOrThrow(Registries.NOISE), level.getSeed());
        ((RandomStateAccessor) (Object) s).exile$setRouter(pass.router(flat.router()));
        ((RandomStateAccessor) (Object) s).exile$setSampler(pass.sampler(flat.sampler()));
        return s;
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

    private static void check(Wiring w, int r, Consumer<String> out) {
        double radius = w.radius();
        NoiseRouter flat = w.flat().router();
        NoiseRouter ball = SphereFields.onSphere(radius).router(flat);
        double step = 16;
        double ballTurn = step / (radius * Math.sin(r / radius)); // 16 blocks round the parallel on the ball
        double mapTurn = step / r;                                // 16 blocks round it on the map
        double[] a = {0, r};
        double[] b = {r * Math.sin(ballTurn), r * Math.cos(ballTurn)};
        out.accept(String.format(Locale.ROOT, "At r %d the map stretches the parallel %.2fx: 16 blocks round it on the ball "
                + "are %.0f on the map (arc %.2f).", r, 1 / GlobeMap.areaScale(r, radius), r * ballTurn,
                GlobeMap.arc(a[0], a[1], b[0], b[1], radius)));
        StringBuilder at = new StringBuilder(String.format(Locale.ROOT, "Ball fields at (0, %d) | (%.0f, %.0f) | (0, %d):",
                r, b[0], b[1], r + 16));
        for (int i = 0; i < FIELDS.length; i++) {
            DensityFunction f = GET.get(i).apply(ball);
            at.append(String.format(Locale.ROOT, " %s %.4f|%.4f|%.4f", FIELDS[i], f.compute(ctx(0, r)),
                    f.compute(ctx(b[0], b[1])), f.compute(ctx(0, r + 16))));
        }
        out.accept(at.toString());
        int m = 2880;
        for (int i = 0; i < FIELDS.length; i++) {
            DensityFunction fb = GET.get(i).apply(ball);
            DensityFunction ff = GET.get(i).apply(flat);
            double[] s = new double[5];
            for (int j = 0; j < m; j++) {
                double t = 2 * Math.PI * j / m;
                DensityFunction.SinglePointContext p = polar(r, t);
                DensityFunction.SinglePointContext out16 = polar(r + step, t);
                double vb = fb.compute(p);
                double vf = ff.compute(p);
                s[0] += Math.abs(fb.compute(polar(r, t + ballTurn)) - vb);
                s[1] += Math.abs(fb.compute(out16) - vb);
                s[2] += Math.abs(ff.compute(polar(r, t + ballTurn)) - vf);
                s[3] += Math.abs(ff.compute(polar(r, t + mapTurn)) - vf);
                s[4] += Math.abs(ff.compute(out16) - vf);
            }
            out.accept(String.format(Locale.ROOT, "%s, mean change over 16 ball blocks round/out: ball %.5f/%.5f (%.2f); "
                    + "flat %.5f/%.5f (%.2f), and over 16 map blocks round %.5f.", FIELDS[i], s[0] / m, s[1] / m,
                    s[0] / s[1], s[2] / m, s[4] / m, s[2] / s[4], s[3] / m));
        }
    }

    private static DensityFunction.SinglePointContext polar(double r, double t) {
        return ctx(r * Math.sin(t), r * Math.cos(t));
    }

    private static DensityFunction.SinglePointContext ctx(double x, double z) {
        return new DensityFunction.SinglePointContext((int) Math.floor(x), 0, (int) Math.floor(z));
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
        // Fibonacci points, spread evenly over the ball: each stands for the same area of it.
        List<double[]> pts = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            double y = 1 - 2 * (i + 0.5) / n;
            double rr = w.radius() * Math.acos(y);
            if (rr < w.land()) {
                double a = i * GOLDEN;
                pts.add(new double[] {rr * Math.sin(a), rr * Math.cos(a), rr});
            }
        }
        RandomState ball = with(level, w.flat(), SphereFields.onSphere(w.radius()));
        for (boolean onBall : new boolean[] {false, true}) {
            RandomState state = onBall ? ball : w.flat();
            int[] h = IntStream.range(0, pts.size()).parallel().map(i -> gen.getBaseHeight((int) pts.get(i)[0],
                    (int) pts.get(i)[1], Heightmap.Types.OCEAN_FLOOR_WG, level, state)).toArray();
            int[] sea = new int[bands.size()];
            int[] all = new int[bands.size()];
            List<Integer> land = new ArrayList<>();
            for (int i = 0; i < pts.size(); i++) {
                int k = 0;
                while (k < bands.size() - 1 && pts.get(i)[2] >= bands.get(k)) {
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
            int seaAll = Arrays.stream(sea).sum();
            StringBuilder byRing = new StringBuilder();
            for (int k = 0; k < bands.size(); k++) {
                byRing.append(k == 0 ? "" : ", ").append(Math.round(100.0 * sea[k] / Math.max(1, all[k])));
            }
            long high = land.stream().filter(y -> y >= 150).count();
            out.accept(String.format(Locale.ROOT, "%s: %.0f%% sea inside %d by ball area (rings %s%%); land Y median %d, "
                    + "90th %d, %.0f%% at 150 and over (%d points).", onBall ? "Ball" : "Flat",
                    100.0 * seaAll / Math.max(1, pts.size()), w.land(), byRing,
                    land.isEmpty() ? 0 : land.get(land.size() / 2), land.isEmpty() ? 0 : land.get(land.size() * 9 / 10),
                    land.isEmpty() ? 0 : 100.0 * high / land.size(), pts.size()));
        }
    }

    private static int use(CommandContext<CommandSourceStack> c, boolean onBall) {
        Wiring w = wiring;
        if (w == null) {
            c.getSource().sendFailure(Component.literal("The overworld isn't wired (the ring data has no boundary_sea)."));
            return 0;
        }
        RandomState live = c.getSource().getServer().overworld().getChunkSource().randomState();
        SphereFields.Sphering pass = SphereFields.onSphere(w.radius());
        ((RandomStateAccessor) (Object) live).exile$setRouter(onBall ? pass.router(w.flat().router()) : w.flat().router());
        ((RandomStateAccessor) (Object) live).exile$setSampler(onBall ? pass.sampler(w.flat().sampler()) : w.flat().sampler());
        c.getSource().sendSuccess(() -> Component.literal("The overworld's fields are now on the " + (onBall ? "ball" : "flat map")
                + " for chunks not yet generated."), true);
        return 1;
    }
}
