package com.cybersicilian.exile_core.process.hub;

import com.cybersicilian.exile.rules.ProcessJob;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/**
 * A process hub's courier (docs/process-command-centers.md, #2669): it carries a job's item from the hub (or the last
 * station) to the next station at walking pace ({@link ProcessJob#carryTicks}), and everyone near sees it go: the item
 * rides an arc across the room with a trail of dust, and lands with a soft set-down. Server side; no client code, so
 * any hub's carry looks the same. The carry adds time to a job and never takes any off a stage.
 */
public final class Courier {
    /** How often the carried item is drawn along its arc, in ticks. */
    private static final int EVERY = 2;

    private Courier() {}

    /** The ticks a carry from {@code from} to {@code to} takes. */
    public static int ticks(BlockPos from, BlockPos to) {
        return ProcessJob.carryTicks(Math.sqrt(from.distSqr(to)));
    }

    /**
     * Draws the item {@code share} of the way from {@code from} to {@code to} (0 to 1), on every other tick of
     * {@code tick}: over the blocks' tops, rising half a block at the middle of the arc.
     */
    public static void step(ServerLevel level, BlockPos from, BlockPos to, ItemStack item, double share, long tick) {
        if (tick % EVERY != 0 || item.isEmpty()) return;
        double t = Math.max(0, Math.min(1, share));
        double x = from.getX() + 0.5 + (to.getX() - from.getX()) * t;
        double z = from.getZ() + 0.5 + (to.getZ() - from.getZ()) * t;
        double y = from.getY() + 1.15 + (to.getY() - from.getY()) * t + Math.sin(Math.PI * t) * 0.5;
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, item.copyWithCount(1)), x, y, z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.WHITE_ASH, x, y - 0.15, z, 1, 0.05, 0.02, 0.05, 0);
    }

    /** The item set down at the station. */
    public static void arrive(ServerLevel level, BlockPos at) {
        level.playSound(null, at, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.5f, 0.9f + level.random.nextFloat() * 0.2f);
        level.sendParticles(ParticleTypes.POOF, at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5, 2, 0.15, 0.02, 0.15, 0.01);
    }
}
