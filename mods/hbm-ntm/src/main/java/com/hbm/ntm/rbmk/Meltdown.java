package com.hbm.ntm.rbmk;

import com.hbm.ntm.api.ContaminationSink;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A core meltdown (upstream {@code TileEntityRBMKBase.meltdown}, {@code standardMelt}, {@code spawnDebris}), kept a
 * local disaster (plan § 2.1, "Meltdown"; no world-sized blast): every lid is blown off as flying debris, every column
 * slumps into radiating debris (deeper toward the middle, burning at the heart), the console is wrecked (which unforms
 * the reactor), a blast throws whoever stands near without breaking blocks, and the core writes long-lived land
 * contamination ({@link ContaminationSink.Kind#SPILL}) on its chunk and the chunks around it.
 */
public final class Meltdown {
    /** Contamination on the core's chunk: a base, plus this much per column that held a rod. */
    static final double BASE = 60, PER_ROD = 25;
    /** Chunks out from the core that take a share (a half, then a quarter). */
    static final int SPREAD = 2;
    /** The blast's power (entities only; no blocks break). */
    static final float BLAST = 4f;

    private Meltdown() {}

    static void run(RbmkReactor r, int failed) {
        ServerLevel level = r.level;
        RandomSource rand = level.getRandom();
        int rods = r.rodded();
        BlockState debris = RbmkRegistry.DEBRIS.get().defaultBlockState();
        ColumnBlockEntity[] cols = r.columns();
        for (int i = 0; i < cols.length; i++) {
            if (cols[i] == null) continue;
            BlockPos at = r.posOf(i);
            int x = i % r.width, z = i / r.width;
            int edge = Math.min(Math.min(x, r.width - 1 - x), Math.min(z, r.depth - 1 - z));
            cols[i].lose();
            BlockPos lid = at.above();
            if (level.getBlockState(lid).is(RbmkRegistry.LID.get())) fling(level, lid, debris, rand);
            level.setBlock(at, debris, Block.UPDATE_ALL);
            if (edge >= 1 && rand.nextInt(3) == 0 && level.getBlockState(lid).isAir()) level.setBlock(lid, Blocks.FIRE.defaultBlockState(), Block.UPDATE_ALL);
        }
        BlockPos centre = r.centre();
        level.setBlock(r.console, debris, Block.UPDATE_ALL);   // the console is wrecked: the formed reactor comes apart

        double core = BASE + PER_ROD * rods;
        ContaminationSink sink = ContaminationSink.get();
        for (int cx = -SPREAD; cx <= SPREAD; cx++)
            for (int cz = -SPREAD; cz <= SPREAD; cz++) {
                int ring = Math.max(Math.abs(cx), Math.abs(cz));
                sink.contaminate(level, centre.offset(cx * 16, 0, cz * 16), ContaminationSink.Kind.SPILL, core / (1 << ring));
            }

        double cx = centre.getX() + 0.5, cy = centre.getY() + 1.5, cz = centre.getZ() + 0.5;
        level.explode(null, cx, cy, cz, BLAST, Level.ExplosionInteraction.NONE);
        level.playSound(null, centre, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 8f, 0.6f);
        level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, cx, cy, cz, 60, r.width / 2.0, 2, r.depth / 2.0, 0.05);
        level.sendParticles(ParticleTypes.LAVA, cx, cy, cz, 40, r.width / 3.0, 1, r.depth / 3.0, 0.2);
    }

    /** A lid blown off: it flies as a falling block of debris and lands where it lands (upstream's lid debris). */
    private static void fling(ServerLevel level, BlockPos lid, BlockState debris, RandomSource rand) {
        FallingBlockEntity flying = FallingBlockEntity.fall(level, lid, debris);
        flying.setDeltaMovement(rand.nextGaussian() * 0.25, 0.75 + rand.nextDouble() * 1.25, rand.nextGaussian() * 0.25);
        flying.hurtMarked = true;
    }
}
