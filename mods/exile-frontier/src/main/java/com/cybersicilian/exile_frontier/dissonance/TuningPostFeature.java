package com.cybersicilian.exile_frontier.dissonance;

import com.cybersicilian.exile_frontier.world.FrontierBiomes;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * The order's last line (the Dissonance's look pass; docs/bosses/03-splinter-matriarch.md: "the order strung the heart
 * hollows with tuning lines"): a run of {@value #MIN_POSTS} to {@value #MAX_POSTS} tuning posts across the sour land,
 * stone shafts banded with bellbronze edging and capped with a spruce cross-arm, the tuning line (chain) still strung
 * between some of them and hanging broken from the rest. Each post still keeps its ground in tune: a ring of living
 * turf round its foot ({@link Harmonizers#TUNES_TO}), where a chime lily or two still grows. That ring is the story told
 * without a word: bellbronze and lilies hold the front ({@link SourGround#HOLDS_TUNE}), and a player who reads it can
 * pry the edging out of a post and dig the lilies up to hold their own.
 *
 * <p>Centred on the middle of the origin's chunk; the run is at most {@value #SPAN} blocks either way of it.
 */
public final class TuningPostFeature extends Feature<NoneFeatureConfiguration> {
    static final int MIN_POSTS = 2, MAX_POSTS = 4, GAP = 8, SPAN = 18, HELD = 3;

    public TuningPostFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource r = ctx.random();
        int cx = (ctx.origin().getX() & ~15) + 8, cz = (ctx.origin().getZ() & ~15) + 8;
        if (!level.getBiome(new BlockPos(cx, level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, cx, cz), cz))
                .is(FrontierBiomes.DISSONANCE)) return false;
        int posts = Mth.nextInt(r, MIN_POSTS, MAX_POSTS);
        double angle = r.nextDouble() * Math.PI;
        double ax = Math.cos(angle), az = Math.sin(angle);
        double start = -GAP * (posts - 1) / 2.0;
        List<BlockPos> tops = new ArrayList<>();
        for (int i = 0; i < posts; i++) {
            double t = Mth.clamp(start + i * GAP + (r.nextDouble() - 0.5) * 2, -SPAN, SPAN);
            int x = Mth.floor(cx + ax * t), z = Mth.floor(cz + az * t);
            int ground = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
            BlockPos foot = new BlockPos(x, ground, z);
            if (!level.getFluidState(foot).isEmpty() || !level.getFluidState(foot.below()).isEmpty()) {
                tops.add(null);
                continue;
            }
            tops.add(post(level, r, foot, i % 2 == 0 ? Direction.Axis.X : Direction.Axis.Z));
            heldGround(level, r, foot);
        }
        // The tuning line: strung between neighbouring posts that both stand whole, else a broken end hangs down.
        for (int i = 0; i + 1 < tops.size(); i++) {
            BlockPos a = tops.get(i), b = tops.get(i + 1);
            if (a == null || b == null) continue;
            if (a.getY() == b.getY() && r.nextInt(3) != 0) line(level, a, b);
            else {
                hang(level, a, 2 + r.nextInt(3));
                hang(level, b, 1 + r.nextInt(3));
            }
        }
        return tops.stream().anyMatch(java.util.Objects::nonNull);
    }

    /** A post on {@code foot}: a stone shaft {@code 5..8} tall banded with bellbronze; returns the block under its arm. */
    private static BlockPos post(WorldGenLevel level, RandomSource r, BlockPos foot, Direction.Axis arm) {
        BlockState edging = SourGround.BELLBRONZE_EDGING.get().defaultBlockState();
        int tall = Mth.nextInt(r, 5, 8);
        boolean broken = r.nextInt(4) == 0;  // snapped off: shorter, no arm, its top lying beside it
        if (broken) tall = Mth.nextInt(r, 2, 4);
        level.setBlock(foot.below(), Blocks.STONE_BRICKS.defaultBlockState(), 2);
        for (int y = 0; y < tall; y++) {
            BlockState s = y % 3 == 1 ? edging
                    : r.nextInt(4) == 0 ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState()
                    : Blocks.STONE_BRICKS.defaultBlockState();
            level.setBlock(foot.above(y), s, 2);
        }
        if (broken) {
            Direction fell = Direction.Plane.HORIZONTAL.getRandomDirection(r);
            for (int i = 1; i <= 3; i++) {
                BlockPos at = foot.relative(fell, i);
                at = new BlockPos(at.getX(), level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, at.getX(), at.getZ()), at.getZ());
                level.setBlock(at, i == 2 ? edging : Blocks.STONE_BRICK_WALL.defaultBlockState(), 2);
            }
            return null;
        }
        BlockPos top = foot.above(tall);
        BlockState wood = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, arm);
        level.setBlock(top, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(), 2);
        Direction a = Direction.fromAxisAndDirection(arm, Direction.AxisDirection.POSITIVE);
        level.setBlock(top.relative(a), wood, 2);
        level.setBlock(top.relative(a.getOpposite()), wood, 2);
        level.setBlock(top.above(), Blocks.SPRUCE_SLAB.defaultBlockState(), 2);
        return top;
    }

    /** The ring round a post's foot that the bellbronze still holds: turf, and a lily or two. */
    private static void heldGround(WorldGenLevel level, RandomSource r, BlockPos foot) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        BlockState lily = SourGround.CHIME_LILY_PLANT.get().defaultBlockState();
        int lilies = 1 + r.nextInt(2);
        for (int dx = -HELD; dx <= HELD; dx++) {
            for (int dz = -HELD; dz <= HELD; dz++) {
                if (dx * dx + dz * dz > HELD * HELD + 1) continue;
                int x = foot.getX() + dx, z = foot.getZ() + dz;
                int top = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
                for (int y = top; y > top - 3; y--) {
                    p.set(x, y, z);
                    Block back = level.getBlockState(p).getBlockHolder().getData(Harmonizers.TUNES_TO);
                    if (back == null) break;
                    level.setBlock(p, back.defaultBlockState(), 2);
                }
                p.set(x, top + 1, z);
                if ((dx != 0 || dz != 0) && lilies > 0 && r.nextInt(8) == 0 && level.getBlockState(p).isAir()
                        && lily.canSurvive(level, p)) {
                    level.setBlock(p, lily, 2);
                    lilies--;
                } else if (level.getBlockState(p).isAir() && level.getBlockState(p.below()).is(Blocks.GRASS_BLOCK)
                        && r.nextInt(3) == 0) {
                    level.setBlock(p, Blocks.SHORT_GRASS.defaultBlockState(), 2);
                }
            }
        }
    }

    /** A chain strung arm-tip to arm-tip, sagging a block in the middle of a long span. */
    private static void line(WorldGenLevel level, BlockPos a, BlockPos b) {
        int n = Math.max(Math.abs(b.getX() - a.getX()), Math.abs(b.getZ() - a.getZ()));
        Direction.Axis axis = Math.abs(b.getX() - a.getX()) >= Math.abs(b.getZ() - a.getZ()) ? Direction.Axis.X : Direction.Axis.Z;
        BlockState chain = Blocks.CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, axis);
        for (int i = 1; i < n; i++) {
            double f = (double) i / n;
            int x = Mth.floor(Mth.lerp(f, a.getX(), b.getX()) + 0.5), z = Mth.floor(Mth.lerp(f, a.getZ(), b.getZ()) + 0.5);
            int sag = n > 6 && f > 0.3 && f < 0.7 ? 1 : 0;
            BlockPos at = new BlockPos(x, a.getY() - sag, z);
            if (level.getBlockState(at).isAir()) level.setBlock(at, chain, 2);
        }
    }

    /** A broken end of the line hanging from a post's arm. */
    private static void hang(WorldGenLevel level, BlockPos top, int length) {
        BlockState chain = Blocks.CHAIN.defaultBlockState();
        BlockPos arm = level.getBlockState(top.east()).is(Blocks.STRIPPED_SPRUCE_LOG) ? top.east() : top.south();
        for (int i = 1; i <= length; i++) {
            BlockPos at = arm.below(i);
            if (!level.getBlockState(at).isAir()) break;
            level.setBlock(at, chain, 2);
        }
    }
}
