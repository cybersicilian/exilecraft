package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile.rules.boss.Draught;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Slag Regent's flues (#1130): the stacks it breathes through, each known by its vent, the cell on top of the
 * stack where its damper sits. <b>A flue is choked when its vent has no open air</b>: the vent cell or the one above it
 * is spanned by something solid ({@link Draught#blocksAir}). The stamped damper is a crimson trapdoor, shut by hand,
 * by redstone or by a contraption; a block, a slab or a sail laid over the stack chokes it just as well. The Regent
 * never asks which.
 *
 * <p>Until the Regent's Forge court is built ({@code docs/bosses/07-slag-regent.md}), {@link #build} stamps four
 * short stacks of forge pillar round the summon spot, on whatever floor it finds; corners with no floor get none.
 */
public final class RegentFlues {
    /** The Regent's own particles (boss_particles/slag_regent.json). */
    private static final BossParticles.Set FX = BossParticles.of("slag_regent");
    private static final String KEY = "Flues";
    private static final String STAMPED_KEY = "FluesStamped";
    /** How far out the stacks stand, on the diagonals, and how tall they are (the damper sits on top, in reach). */
    static final int OFFSET = 7;
    static final int HEIGHT = 3;
    /** Every flue of the crown lit. */
    public static final int ALL_OPEN = 0b1111;

    private final List<BlockPos> vents = new ArrayList<>();
    /** Whether {@link #build} stamped these stacks, so the Regent's death takes them down again. */
    private boolean stamped;

    public List<BlockPos> vents() {
        return List.copyOf(vents);
    }

    /** Sets the vents directly (a built court, or a test's own stacks). */
    public void set(List<BlockPos> newVents) {
        vents.clear();
        vents.addAll(newVents);
        stamped = false;
    }

    /** Stamps a stack at each diagonal corner round {@code centre} that has floor, each topped with an open damper. */
    public void build(ServerLevel level, BlockPos centre) {
        vents.clear();
        stamped = true;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                BlockPos corner = centre.offset(sx * OFFSET, 0, sz * OFFSET);
                BlockPos standing = standingVent(level, corner);
                if (standing != null) {
                    vents.add(standing); // a stack from an earlier fight here still stands: reuse it
                    continue;
                }
                BlockPos foot = floor(level, corner);
                if (foot == null) {
                    continue;
                }
                for (int h = 0; h < HEIGHT; h++) {
                    level.setBlock(foot.above(h), FrontierRegistries.FORGE_PILLAR.get().defaultBlockState(), Block.UPDATE_ALL);
                }
                BlockPos vent = foot.above(HEIGHT);
                level.setBlock(vent, damper(true), Block.UPDATE_ALL);
                vents.add(vent);
            }
        }
    }

    /** The stand-in damper: a crimson trapdoor lying on the stack (it won't burn), open or shut. */
    static BlockState damper(boolean open) {
        return Blocks.CRIMSON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.BOTTOM)
                .setValue(TrapDoorBlock.FACING, Direction.NORTH).setValue(TrapDoorBlock.OPEN, open);
    }

    /** How many flues draw now. */
    public int open(ServerLevel level) {
        return Integer.bitCount(openMask(level));
    }

    /**
     * Which flues draw now, bit {@code i} for vent {@code i}. The Regent wears the mask on its crown, a flue lit for each
     * open stack; one with no stacks at all (an egg's) breathes free, so every bit is set.
     */
    public int openMask(ServerLevel level) {
        if (vents.isEmpty()) {
            return ALL_OPEN;
        }
        int mask = 0;
        for (int i = 0; i < vents.size(); i++) {
            if (draws(level, vents.get(i))) {
                mask |= 1 << i;
            }
        }
        return mask;
    }

    /** Whether air rises through this vent: neither it nor the cell above is spanned by something solid. */
    public static boolean draws(ServerLevel level, BlockPos vent) {
        return !stops(level, vent) && !stops(level, vent.above());
    }

    private static boolean stops(ServerLevel level, BlockPos pos) {
        VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
        if (shape.isEmpty()) {
            return false;
        }
        return Draught.blocksAir(false, shape.min(Direction.Axis.X), shape.max(Direction.Axis.X),
                shape.min(Direction.Axis.Z), shape.max(Direction.Axis.Z));
    }

    /** The Regent wrenches a flue open: a damper flips up, anything else over the vent is blown off as an item. */
    public static void blowOpen(ServerLevel level, BlockPos vent) {
        for (BlockPos pos : List.of(vent, vent.above())) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof TrapDoorBlock && state.hasProperty(TrapDoorBlock.OPEN)) {
                level.setBlock(pos, state.setValue(TrapDoorBlock.OPEN, true), Block.UPDATE_ALL);
            } else if (stops(level, pos)) {
                level.destroyBlock(pos, true);
            }
        }
        level.sendParticles(FX.get("slagfire"), vent.getX() + 0.5, vent.getY() + 0.5, vent.getZ() + 0.5, 30, 0.3, 1.0, 0.3, 0.08);
        level.playSound(null, vent, SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 3.0F, 0.5F);
        BossImpact.shake(level, Vec3.atCenterOf(vent), 12.0, 0.3F, 8); // the damper bangs open
    }

    /** The stacks' tell, every few ticks: an open flue roars flame from its top, a choked one only smokes. */
    public void show(ServerLevel level, long gameTime) {
        for (BlockPos vent : vents) {
            boolean draws = draws(level, vent);
            double x = vent.getX() + 0.5;
            double y = vent.getY() + 1.0;
            double z = vent.getZ() + 0.5;
            if (draws) {
                level.sendParticles(FX.get("slagfire"), x, y, z, 6, 0.2, 0.6, 0.2, 0.03);
                if (gameTime % 40 == 0) {
                    level.playSound(null, vent, SoundEvents.FIRE_AMBIENT, SoundSource.HOSTILE, 2.0F, 0.6F);
                }
            } else {
                level.sendParticles(FX.get("fume"), x, y, z, 3, 0.2, 0.3, 0.2, 0.01);
            }
        }
    }

    /** The first flue that doesn't draw, or null. */
    public BlockPos firstChoked(ServerLevel level) {
        for (BlockPos vent : vents) {
            if (!draws(level, vent)) {
                return vent;
            }
        }
        return null;
    }

    /** The stamped stacks crumble with their Regent (a built court's stay). */
    public void crumble(ServerLevel level) {
        if (!stamped) {
            return;
        }
        for (BlockPos vent : vents) {
            if (level.getBlockState(vent).is(Blocks.CRIMSON_TRAPDOOR)) {
                level.setBlock(vent, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
            for (int h = 1; h <= HEIGHT; h++) {
                BlockPos pos = vent.below(h);
                if (level.getBlockState(pos).is(FrontierRegistries.FORGE_PILLAR.get())) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
            level.sendParticles(FX.get("soot"), vent.getX() + 0.5, vent.getY() - 1.0, vent.getZ() + 0.5, 20, 0.4, 1.0, 0.4, 0.02);
        }
        vents.clear();
    }

    public void save(CompoundTag tag) {
        tag.put(KEY, new LongArrayTag(vents.stream().mapToLong(BlockPos::asLong).toArray()));
        tag.putBoolean(STAMPED_KEY, stamped);
    }

    public void load(CompoundTag tag) {
        vents.clear();
        stamped = tag.getBoolean(STAMPED_KEY);
        if (tag.contains(KEY, Tag.TAG_LONG_ARRAY)) {
            for (long l : tag.getLongArray(KEY)) {
                vents.add(BlockPos.of(l));
            }
        }
    }

    /** A stamped stack's vent near {@code corner} (a crimson trapdoor on forge pillar), or null. */
    private static BlockPos standingVent(ServerLevel level, BlockPos corner) {
        for (int dy = 4 + HEIGHT; dy >= -6; dy--) {
            BlockPos pos = corner.above(dy);
            if (level.getBlockState(pos).is(Blocks.CRIMSON_TRAPDOOR)
                    && level.getBlockState(pos.below()).is(FrontierRegistries.FORGE_PILLAR.get())) {
                return pos;
            }
        }
        return null;
    }

    /** The first standing spot at or below a few blocks above {@code near}: air for the stack, solid floor under it. */
    private static BlockPos floor(ServerLevel level, BlockPos near) {
        for (int dy = 4; dy >= -6; dy--) {
            BlockPos pos = near.above(dy);
            if (level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP) && clear(level, pos)) {
                return pos;
            }
        }
        return null;
    }

    private static boolean clear(ServerLevel level, BlockPos foot) {
        for (int h = 0; h <= HEIGHT + 1; h++) {
            if (!level.getBlockState(foot.above(h)).canBeReplaced()) {
                return false;
            }
        }
        return true;
    }
}
