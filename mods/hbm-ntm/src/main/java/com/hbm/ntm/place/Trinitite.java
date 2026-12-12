package com.hbm.ntm.place;

import com.hbm.ntm.api.ContaminationSink;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Trinitite (#2529): the green glass a test shot leaves on the sand, the atomic test range's ground. It keeps its chunk
 * at least {@link #FLOOR} contaminated (an old spill, long-lived), so the range reads hot on a Geiger counter before a
 * player has made any fallout. Worldgen places it without block updates, so the random tick does the seeding.
 */
public final class Trinitite extends Block {
    /** The contamination it keeps its chunk at. */
    public static final double FLOOR = 20;

    public Trinitite(Properties props) { super(props); }

    @Override
    protected boolean isRandomlyTicking(BlockState state) { return true; }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        ContaminationSink sink = ContaminationSink.get();
        double now = sink.levelAt(level, pos);
        if (now < FLOOR) sink.contaminate(level, pos, ContaminationSink.Kind.SPILL, FLOOR - now);
    }
}
