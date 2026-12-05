package com.cybersicilian.exile_wilderness.client.stream;

import com.cybersicilian.exile_wilderness.block.StreamWaterBlock;
import com.cybersicilian.exile_wilderness.particle.WildParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

/**
 * The life on running water, on the client: spray and foam where it falls, bubbles and froth riding the current, now
 * and then a leaf or a twig carried down, its murmur, and a fall's deeper roar. StreamWaterBlock.animateTick hands
 * every sample here (vanilla samples blocks at random around the player, most of them near), so nothing scans the
 * world: each effect is a low-odds roll on the sampled block, the lookups are a few neighbours, and a fall's column (at
 * most MAX_FALL blocks) is followed only when a foot roll passes. Every particle counts against its kind's cap
 * (StreamParticles). Particles follow the Particles setting, none on Minimal and half the odds on Decreased (where
 * vanilla drops a third more); sounds play whatever it is.
 */
public final class StreamEffects {
    /** The tallest fall it follows down to its foot; a taller one shows no foam or roar. */
    static final int MAX_FALL = 24;
    /** One in this many samples, at Particles: All. */
    private static final int BUBBLE_ODDS = 4;
    private static final int LIP_ODDS = 2;
    private static final int FOOT_ODDS = 3;
    private static final int DEBRIS_ODDS = 48;
    /** Away from trees, debris shows only one roll in this many. */
    private static final int OPEN_DEBRIS = 6;
    private static final int MURMUR_ODDS = 64;
    private static final int ROAR_ODDS = 3;
    /** How far above the water (and two blocks to a side) it looks for leaves that would drop debris. */
    private static final int LEAF_REACH = 12;

    /** Where a fall lands: the first block under its column, how many blocks it fell, and whether it lands in water. */
    record Fall(BlockPos foot, int height, boolean pool) {
    }

    private StreamEffects() {
    }

    /** Water that is falling: a fall's column. */
    static boolean falling(FluidState fluid) {
        return fluid.is(FluidTags.WATER) && fluid.hasProperty(FlowingFluid.FALLING) && fluid.getValue(FlowingFluid.FALLING);
    }

    public static void animate(BlockState state, Level level, BlockPos pos, RandomSource random) {
        int thin = thinning();
        FluidState fluid = state.getFluidState();
        if (falling(fluid)) {
            if (random.nextInt(FOOT_ODDS) == 0) {
                Fall fall = fallFrom(level, pos);
                if (fall != null) {
                    splash(level, fall, random, thin);
                }
            }
            return;
        }
        BlockPos up = pos.above();
        BlockState above = level.getBlockState(up);
        if (falling(above.getFluidState())) {
            if (random.nextInt(FOOT_ODDS) == 0) {
                splash(level, new Fall(pos.immutable(), columnAbove(level, up), true), random, thin);
            }
            return;
        }
        if (!above.isAir()) {
            return;
        }
        if (fluid.isSource() && random.nextInt(MURMUR_ODDS) == 0) {
            // Flowing water murmurs by vanilla's own rule; a source does not, so a running-water source murmurs here.
            level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.WATER_AMBIENT,
                    SoundSource.BLOCKS, random.nextFloat() * 0.25F + 0.75F, random.nextFloat() + 0.5F, false);
        }
        Vec3 heading = StreamWaterBlock.flow(state);
        double surface = pos.getY() + fluid.getHeight(level, pos);
        if (random.nextInt(LIP_ODDS) == 0) {
            lip(level, pos, surface, heading, random, thin);
        }
        if (thin > 0 && random.nextInt(BUBBLE_ODDS * thin) == 0) {
            level.addParticle(WildParticles.STREAM_BUBBLE.get(), pos.getX() + random.nextDouble(), surface,
                    pos.getZ() + random.nextDouble(), heading.x * 0.05, 0, heading.z * 0.05);
        }
        if (thin > 0 && random.nextInt(DEBRIS_ODDS * thin) == 0) {
            debris(level, pos, surface, heading, random);
        }
    }

    /** 1 at Particles: All, 2 on Decreased, 0 (none) on Minimal. */
    private static int thinning() {
        return switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> 1;
            case DECREASED -> 2;
            case MINIMAL -> 0;
        };
    }

    /** Where the water runs over an edge just downstream: a little spray off the lip, and now and then its foot. */
    private static void lip(Level level, BlockPos pos, double surface, Vec3 heading, RandomSource random, int thin) {
        Direction downstream = Direction.getNearest(heading.x, 0, heading.z);
        BlockPos ahead = pos.relative(downstream);
        BlockState aheadState = level.getBlockState(ahead);
        BlockPos top;
        if (falling(aheadState.getFluidState())) {
            top = ahead;
        } else if ((aheadState.isAir() || aheadState.getFluidState().is(FluidTags.WATER))
                && falling(level.getFluidState(ahead.below()))) {
            top = ahead.below();
        } else {
            return;
        }
        if (thin > 0) {
            double across = random.nextDouble() - 0.5;
            double x = pos.getX() + 0.5 + downstream.getStepX() * 0.5 + downstream.getStepZ() * across;
            double z = pos.getZ() + 0.5 + downstream.getStepZ() * 0.5 + downstream.getStepX() * across;
            for (int i = 0; i < 2 / thin; i++) {
                level.addParticle(WildParticles.STREAM_SPRAY.get(), x, surface, z, heading.x * 0.06,
                        0.03 + random.nextDouble() * 0.05, heading.z * 0.06);
            }
        }
        if (random.nextInt(FOOT_ODDS) == 0) {
            Fall fall = fallFrom(level, top);
            if (fall != null) {
                splash(level, fall, random, thin);
            }
        }
    }

    /** Follows falling water down from top to where it lands; null if top is not falling, or the fall is too tall. */
    static Fall fallFrom(Level level, BlockPos top) {
        BlockPos.MutableBlockPos p = top.mutable();
        int height = 0;
        while (falling(level.getFluidState(p))) {
            if (++height > MAX_FALL) {
                return null;
            }
            p.move(Direction.DOWN);
        }
        return height == 0 ? null : new Fall(p.immutable(), height, level.getFluidState(p).is(FluidTags.WATER));
    }

    /** How many blocks of falling water stand over a pool, counting up from the lowest. */
    private static int columnAbove(Level level, BlockPos lowest) {
        BlockPos.MutableBlockPos p = lowest.mutable();
        int height = 0;
        while (height < MAX_FALL && falling(level.getFluidState(p))) {
            height++;
            p.move(Direction.UP);
        }
        return height;
    }

    /**
     * Where a fall lands: foam spreading on the pool (on dry ground, none) and spray thrown up, more of both for a
     * taller fall; and now and then its roar.
     */
    private static void splash(Level level, Fall fall, RandomSource random, int thin) {
        double cx = fall.foot().getX() + 0.5;
        double top = fall.foot().getY() + 1.0;
        double cz = fall.foot().getZ() + 0.5;
        if (random.nextInt(ROAR_ODDS) == 0) {
            roar(level, cx, top, cz, fall.height(), random);
        }
        if (thin == 0) {
            return;
        }
        int h = Math.min(fall.height(), 12);
        if (fall.pool()) {
            for (int i = Math.max(1, (1 + h / 3) / thin); i > 0; i--) {
                float a = random.nextFloat() * Mth.TWO_PI;
                double r = 0.25 + random.nextDouble() * 0.35;
                double push = (0.03 + random.nextDouble() * 0.04) * (1 + h / 12.0);
                level.addParticle(WildParticles.STREAM_FOAM.get(), cx + Mth.cos(a) * r, top, cz + Mth.sin(a) * r,
                        Mth.cos(a) * push, 0, Mth.sin(a) * push);
            }
        }
        for (int i = Math.max(1, (2 + h / 2) / thin); i > 0; i--) {
            double dx = random.nextDouble() - 0.5;
            double dz = random.nextDouble() - 0.5;
            level.addParticle(WildParticles.STREAM_SPRAY.get(), cx + dx * 0.8, top, cz + dz * 0.8, dx * 0.15,
                    0.08 + random.nextDouble() * 0.1 + h * 0.01, dz * 0.15);
        }
    }

    /**
     * A fall's roar: water's own ambient sound, deeper and carrying further the taller the fall (a volume over 1 is
     * range, 16 blocks for each 1, not loudness), with a lighter hiss of spray over it now and then.
     */
    private static void roar(Level level, double x, double y, double z, int height, RandomSource random) {
        int h = Math.min(height, 16);
        level.playLocalSound(x, y, z, SoundEvents.WATER_AMBIENT, SoundSource.BLOCKS, 1.0F + h * 0.15F,
                0.85F - h * 0.02F + random.nextFloat() * 0.15F, false);
        if (h >= 2 && random.nextBoolean()) {
            level.playLocalSound(x, y, z, SoundEvents.WATER_AMBIENT, SoundSource.BLOCKS, 0.6F + h * 0.05F,
                    1.3F + random.nextFloat() * 0.3F, false);
        }
    }

    /** Now and then a leaf or a twig set afloat: mostly leaves, and six times as often, under or beside trees. */
    private static void debris(Level level, BlockPos pos, double surface, Vec3 heading, RandomSource random) {
        boolean trees = underLeaves(level, pos, random);
        if (!trees && random.nextInt(OPEN_DEBRIS) != 0) {
            return;
        }
        SimpleParticleType type = random.nextInt(trees ? 4 : 2) == 0 ? WildParticles.STREAM_TWIG.get() : WildParticles.STREAM_LEAF.get();
        level.addParticle(type, pos.getX() + random.nextDouble(), surface, pos.getZ() + random.nextDouble(),
                heading.x * 0.04, 0, heading.z * 0.04);
    }

    /** Whether leaves hang over the water here or within two blocks to a side: one random column, LEAF_REACH up. */
    private static boolean underLeaves(Level level, BlockPos pos, RandomSource random) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(pos.getX() + random.nextInt(5) - 2, pos.getY() + 1,
                pos.getZ() + random.nextInt(5) - 2);
        for (int i = 0; i < LEAF_REACH; i++, p.move(Direction.UP)) {
            if (level.getBlockState(p).is(BlockTags.LEAVES)) {
                return true;
            }
        }
        return false;
    }
}
