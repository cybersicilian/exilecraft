package com.cybersicilian.exile_wilderness.world.landform;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.geo.Seeded;
import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainagePlan;
import com.cybersicilian.exile_wilderness.geo.drainage.Watercourses;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

/**
 * The stream works (#1671): microbiomes the drainage pass builds on the plan's own streams, after it has carved a
 * chunk's water, so nothing carves over them. A beaver dam stands on a straight run, a cut bank on the outside of a
 * hard bend ({@link Watercourses#reaches}). Each reads its blocks from the landform configured feature of its name
 * ({@code exile_wilderness:beaver_dam}, {@code exile_wilderness:cut_bank}: shape {@code dam} or {@code cut_bank}),
 * stands at one in {@code one_in} of the eligible sites, and only where the biome at its node is in
 * {@code #exile_wilderness:has_microbiome/<name>}.
 *
 * <p>Like the carve, every column's answer comes from the plan and the seed alone (the pond's level, which columns it
 * covers, the dam line, the face's bands), and each chunk writes only its own columns, so a work that straddles a
 * chunk edge is built the same from both sides whichever generates first.
 */
public final class StreamWorks {
    /** Farthest a work reaches from its node, in blocks. */
    private static final int REACH = 14;
    private static final TagKey<Block> BUILT = TagKey.create(Registries.BLOCK, ExileWilderness.id("built"));
    private static final int DRY = DrainagePlan.DRY;

    private StreamWorks() {
    }

    /** Builds this chunk's share of every beaver dam and cut bank near it; how many it touched. */
    public static int chunk(WorldGenLevel level, ChunkPos chunk, Channel channel, Watercourses courses) {
        Registry<ConfiguredFeature<?, ?>> reg = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        return kind(level, chunk, channel, courses, reg, "beaver_dam", LandformConfig.Shape.DAM)
                + kind(level, chunk, channel, courses, reg, "cut_bank", LandformConfig.Shape.CUT_BANK);
    }

    /** A work's configured feature, or null when its data is missing or of another shape. */
    private static LandformConfig config(Registry<ConfiguredFeature<?, ?>> reg, String name, LandformConfig.Shape shape) {
        ConfiguredFeature<?, ?> cf = reg.get(ExileWilderness.id(name));
        return cf != null && cf.config() instanceof LandformConfig c && c.shape() == shape ? c : null;
    }

    private static LandformConfig.Shape shapeOf(String name) {
        return switch (name) {
            case "beaver_dam" -> LandformConfig.Shape.DAM;
            case "cut_bank" -> LandformConfig.Shape.CUT_BANK;
            default -> null;
        };
    }

    /** The seed of one site's choices; it carries the work when its unit falls under one in {@code one_in}. */
    private static long seedOf(WorldGenLevel level, String name, int cell) {
        return Seeded.hash(level.getSeed(), cell, name.hashCode(), 0x57E4);
    }

    private static TagKey<Biome> suits(String name) {
        return TagKey.create(Registries.BIOME, ExileWilderness.id("has_microbiome/" + name));
    }

    /**
     * Whether a stream cell carries a work ({@code beaver_dam} or {@code cut_bank}): the run it needs, its one in
     * {@code one_in}, and its biome; the same answer the drainage pass builds by, for a command that finds one (#3428).
     * Whether the dam or bank then found room is the pass's (a cut bank needs land behind it).
     */
    public static boolean stands(WorldGenLevel level, Channel channel, Watercourses courses, String name, int cell) {
        LandformConfig.Shape shape = shapeOf(name);
        LandformConfig c = shape == null ? null
                : config(level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE), name, shape);
        double[][] ways = c == null ? null : courses.ways(cell);
        if (ways == null) {
            return false;
        }
        double cos = ways[0][0] * ways[1][0] + ways[0][1] * ways[1][1];
        if (shape == LandformConfig.Shape.CUT_BANK ? cos > Watercourses.BEND : cos < Watercourses.STRAIGHT) {
            return false;
        }
        if (Seeded.unit(seedOf(level, name, cell)) * c.oneIn() >= 1) {
            return false;
        }
        double[] node = channel.node(cell);
        return biome(level, (int) Math.floor(node[0]), channel.plan().level(cell), (int) Math.floor(node[1]))
                .is(suits(name));
    }

    /** One work's sites round the chunk, kept by chance and biome, each built in this chunk's columns. */
    private static int kind(WorldGenLevel level, ChunkPos chunk, Channel channel, Watercourses courses,
                            Registry<ConfiguredFeature<?, ?>> reg, String name, LandformConfig.Shape shape) {
        LandformConfig c = config(reg, name, shape);
        if (c == null) {
            return 0;
        }
        TagKey<Biome> suits = suits(name);
        List<int[]> sites = courses.reaches(chunk.getMinBlockX() - REACH, chunk.getMinBlockZ() - REACH, 16 + 2 * REACH,
                16 + 2 * REACH, shape == LandformConfig.Shape.CUT_BANK);
        int built = 0;
        for (int[] site : sites) {
            long h = seedOf(level, name, site[2]);
            if (Seeded.unit(h) * c.oneIn() >= 1) {
                continue;
            }
            Work w = Work.of(level, chunk, channel, courses, c, site, h);
            if (w == null || !biome(level, w.x, w.l, w.z).is(suits)) {
                continue;
            }
            boolean took = shape == LandformConfig.Shape.DAM ? dam(w) : cutBank(w);
            if (took && (w.x >> 4) == chunk.x && (w.z >> 4) == chunk.z) {
                c.site().ifPresent(kind -> LandformSite.record(level, kind, w.x, w.l, w.z, w.r));
            }
            built += took ? 1 : 0;
        }
        return built;
    }

    /** The biome the generator gives a column, read from the source, so a node in an ungenerated chunk answers too. */
    private static net.minecraft.core.Holder<Biome> biome(WorldGenLevel level, int x, int y, int z) {
        ServerLevel server = level.getLevel();
        return server.getChunkSource().getGenerator().getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x),
                QuartPos.fromBlock(y), QuartPos.fromBlock(z), server.getChunkSource().randomState().sampler());
    }

    /**
     * One site: its node ({@code x}, {@code z}) and water top {@code l} there, its radius and height, the stream's ways in
     * and out, the plan painted round it, and the seed every choice is drawn from.
     */
    record Work(WorldGenLevel level, ChunkPos chunk, Channel channel, LandformConfig c, Channel.Columns cols, int x,
                int z, int l, int r, int height, double[] in, double[] out, long h) {
        static Work of(WorldGenLevel level, ChunkPos chunk, Channel channel, Watercourses courses, LandformConfig c,
                       int[] site, long h) {
            double[][] ways = courses.ways(site[2]);
            if (ways == null) {
                return null;
            }
            RandomSource rnd = RandomSource.create(h);
            int r = Math.min(c.radius().sample(rnd), REACH - 2);
            int height = c.height().sample(rnd);
            int x = site[0];
            int z = site[1];
            Channel.Columns cols = channel.paint(x - REACH - 2, z - REACH - 2, 2 * REACH + 5, 2 * REACH + 5);
            int k = cols.index(x, z);
            if (k < 0 || cols.level[k] == DRY) {
                return null;
            }
            return new Work(level, chunk, channel, c, cols, x, z, cols.level[k], r, height, ways[0], ways[1], h);
        }

        boolean mine(int px, int pz) {
            return (px >> 4) == chunk.x && (pz >> 4) == chunk.z;
        }

        boolean stream(int px, int pz) {
            int k = cols.index(px, pz);
            return k >= 0 && cols.level[k] != DRY;
        }

        boolean dry(int px, int pz) {
            int k = cols.index(px, pz);
            return k >= 0 && cols.level[k] == DRY && cols.lake[k] == DRY;
        }

        /** The same chance at a spot whichever chunk asks. */
        double roll(int px, int py, int pz, int salt) {
            return Seeded.unit(Seeded.hash3(h, px, py, pz, salt));
        }

        BlockState pick(BlockStateProvider p, int px, int py, int pz, int salt) {
            return p.getState(RandomSource.create(Seeded.hash3(h, px, py, pz, salt)), new BlockPos(px, py, pz));
        }

        /** Top solid block of a column near the water, read from the world (this chunk's own, already carved). */
        int top(int px, int pz) {
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(px, l + 32, pz);
            while (m.getY() > l - 16 && !level.getBlockState(m).blocksMotion()) {
                m.move(0, -1, 0);
            }
            return m.getY();
        }

        void set(int px, int py, int pz, BlockState s) {
            BlockPos pos = new BlockPos(px, py, pz);
            if (!level.getBlockState(pos).is(BUILT)) {
                level.setBlock(pos, s, 2);
            }
        }

        /** Stream columns from the node out along {@code (ux, uz)} before the bank: the water's half width there. */
        int edge(double ux, double uz) {
            int k = 1;
            while (k < r && stream((int) Math.floor(x + 0.5 + ux * k), (int) Math.floor(z + 0.5 + uz * k))) {
                k++;
            }
            return k - 1;
        }
    }

    private static double[] unit(double ax, double az) {
        double len = Math.sqrt(ax * ax + az * az);
        return len < 1e-6 ? null : new double[] {ax / len, az / len};
    }

    /**
     * A beaver dam: a wall of {@code body} two blocks thick across the water at the node, {@code height} above it (one
     * more over the channel), keyed two blocks into each bank. Behind it every stream column within {@code radius}
     * upstream whose water stands lower is filled to the dam's level; a dry column beside the pond lower than that is
     * mudded up with {@code inner}; a lodge of {@code body} stands in the pond; gnawed stumps ({@code dressing}) on the
     * banks round it.
     */
    static boolean dam(Work w) {
        double[] f = unit(w.in[0] + w.out[0], w.in[1] + w.out[1]);
        if (f == null) {
            return false;
        }
        double[] n = {-f[1], f[0]};
        int half = Math.max(w.edge(n[0], n[1]), w.edge(-n[0], -n[1]));
        int span = half + 2;
        int pond = w.l + Math.max(1, w.height);
        double lx = w.x + 0.5 - f[0] * w.r * 0.55;
        double lz = w.z + 0.5 - f[1] * w.r * 0.55;
        int x0 = w.chunk.getMinBlockX();
        int z0 = w.chunk.getMinBlockZ();
        boolean any = false;
        for (int px = x0; px < x0 + 16; px++) {
            for (int pz = z0; pz < z0 + 16; pz++) {
                int dx = px - w.x;
                int dz = pz - w.z;
                if (dx * dx + dz * dz > (w.r + 2) * (w.r + 2)) {
                    continue;
                }
                double s = dx * f[0] + dz * f[1];
                double t = dx * n[0] + dz * n[1];
                if (s >= -0.5 && s < 1.5 && Math.abs(t) <= span) {
                    int crest = Math.abs(t) <= half + 0.5 ? pond + 1 : pond;
                    for (int y = w.top(px, pz) + 1; y <= crest; y++) {
                        w.set(px, y, pz, w.pick(w.c.body(), px, y, pz, 1));
                    }
                    any = true;
                    continue;
                }
                double ld = Math.hypot(px + 0.5 - lx, pz + 0.5 - lz);
                if (ld <= 2.5 && ponded(w, f, px, pz, pond)) {
                    int crown = pond + (ld < 1.5 ? 2 : 1);
                    for (int y = w.top(px, pz) + 1; y <= crown; y++) {
                        w.set(px, y, pz, w.pick(w.c.body(), px, y, pz, 2));
                    }
                    any = true;
                } else if (ponded(w, f, px, pz, pond)) {
                    for (int y = w.top(px, pz) + 1; y <= pond; y++) {
                        BlockState here = w.level.getBlockState(new BlockPos(px, y, pz));
                        if (here.canBeReplaced() || here.isAir()) {
                            w.set(px, y, pz, Blocks.WATER.defaultBlockState());
                        }
                    }
                    any = true;
                } else if (w.dry(px, pz) && s < -0.5 && besidePond(w, f, px, pz, pond)) {
                    for (int y = w.top(px, pz) + 1; y <= pond; y++) {
                        w.set(px, y, pz, w.pick(w.c.inner(), px, y, pz, 3));
                    }
                    any = true;
                } else if (w.dry(px, pz) && s < 0 && w.c.dressing().isPresent()
                        && w.cols.off[w.cols.index(px, pz)] <= 3
                        && w.roll(px, 0, pz, 4) < w.c.dressingChance() * 0.25) {
                    int y = w.top(px, pz) + 1;
                    if (w.level.isEmptyBlock(new BlockPos(px, y, pz))) {
                        w.set(px, y, pz, w.pick(w.c.dressing().get(), px, y, pz, 5));
                    }
                }
            }
        }
        return any;
    }

    /** A stream column upstream of the dam, within its radius, whose water stands below the pond's top. */
    private static boolean ponded(Work w, double[] f, int px, int pz, int pond) {
        int dx = px - w.x;
        int dz = pz - w.z;
        int k = w.cols.index(px, pz);
        return k >= 0 && w.cols.level[k] != DRY && w.cols.level[k] < pond && dx * f[0] + dz * f[1] < -0.5
                && dx * dx + dz * dz <= w.r * w.r;
    }

    private static boolean besidePond(Work w, double[] f, int px, int pz, int pond) {
        return ponded(w, f, px + 1, pz, pond) || ponded(w, f, px - 1, pz, pond) || ponded(w, f, px, pz + 1, pond)
                || ponded(w, f, px, pz - 1, pond);
    }

    /**
     * A cut bank: on the outside of the bend, the bank across {@code radius} either way stood up to {@code height} over
     * the water (no higher than the land behind it, so it is a cut and never a wall), in level bands of {@code body}
     * that show in its face; where it stands four or more, undercut at the waterline with {@code dressing} (roots)
     * hanging in the notch; burrows two deep in the face ({@code inner_chance} a block); a point bar of {@code inner} on
     * the inside of the bend where the ground lies low.
     */
    static boolean cutBank(Work w) {
        double[] o = unit(w.in[0] - w.out[0], w.in[1] - w.out[1]);
        double[] t = unit(w.in[0] + w.out[0], w.in[1] + w.out[1]);
        if (o == null || t == null) {
            return false;
        }
        int e = w.edge(o[0], o[1]);
        int e2 = w.edge(-o[0], -o[1]);
        int land = w.channel.groundNode((int) Math.floor(w.x + o[0] * (e + 6)), (int) Math.floor(w.z + o[1] * (e + 6)));
        int crest = Math.min(w.l + Math.max(3, w.height), land);
        if (crest - w.l < 3) {
            return false;
        }
        int ox = (int) Math.round(o[0]);
        int oz = (int) Math.round(o[1]);
        int x0 = w.chunk.getMinBlockX();
        int z0 = w.chunk.getMinBlockZ();
        boolean any = false;
        for (int px = x0; px < x0 + 16; px++) {
            for (int pz = z0; pz < z0 + 16; pz++) {
                int dx = px - w.x;
                int dz = pz - w.z;
                double s = dx * o[0] + dz * o[1];
                double a = Math.abs(dx * t[0] + dz * t[1]);
                if (a > w.r || !w.dry(px, pz)) {
                    continue;
                }
                if (s > 0 && s <= e + 6) {
                    int top = crest - (int) Math.max(0, Math.ceil(a - (w.r - 3)));
                    if (top - w.l < 2) {
                        continue;
                    }
                    boolean face = face(w, px, pz);
                    for (int y = face ? w.l + 1 : w.top(px, pz) + 1; y <= top; y++) {
                        w.set(px, y, pz, band(w, px, y, pz));
                    }
                    if (face && top - w.l >= 4) {
                        w.set(px, w.l, pz, Blocks.WATER.defaultBlockState());
                        boolean roots = w.c.dressing().isPresent() && w.roll(px, w.l + 1, pz, 6) < w.c.dressingChance();
                        w.set(px, w.l + 1, pz, roots ? w.pick(w.c.dressing().get(), px, w.l + 1, pz, 7)
                                : Blocks.AIR.defaultBlockState());
                    }
                    for (int y = w.l + 3; y < top; y++) {
                        if (face && burrow(w, px, y, pz) || face(w, px - ox, pz - oz) && burrow(w, px - ox, y, pz - oz)) {
                            w.set(px, y, pz, Blocks.AIR.defaultBlockState());
                        }
                    }
                    any = true;
                } else if (s < 0 && -s <= e2 + 3 && a <= w.r - 2) {
                    int top = w.top(px, pz);
                    if (top > w.l + 2 || top < w.l - 2) {
                        continue;
                    }
                    for (int y = w.l + 1; y <= top + 1; y++) {
                        w.set(px, y, pz, Blocks.AIR.defaultBlockState());
                    }
                    w.set(px, w.l, pz, w.pick(w.c.inner(), px, w.l, pz, 8));
                    w.set(px, w.l - 1, pz, w.pick(w.c.inner(), px, w.l - 1, pz, 9));
                    any = true;
                }
            }
        }
        return any;
    }

    /** A dry column of the outer bank with the stream beside it: the face. */
    private static boolean face(Work w, int px, int pz) {
        return w.dry(px, pz) && (w.stream(px + 1, pz) || w.stream(px - 1, pz) || w.stream(px, pz + 1)
                || w.stream(px, pz - 1));
    }

    private static boolean burrow(Work w, int px, int y, int pz) {
        return w.roll(px, y, pz, 10) < w.c.innerChance();
    }

    /** One block for each level of the bank, the same across the whole face, so it reads as laid down in layers. */
    private static BlockState band(Work w, int px, int y, int pz) {
        return w.c.body().getState(RandomSource.create(Seeded.hash3(w.h, 0, y, 0, 11)), new BlockPos(px, y, pz));
    }
}
