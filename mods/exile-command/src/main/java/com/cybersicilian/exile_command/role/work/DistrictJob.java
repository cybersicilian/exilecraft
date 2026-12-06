package com.cybersicilian.exile_command.role.work;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;

/**
 * One piece of district work a {@link DistrictHand} carries out stroke by stroke, standing at {@link #at()}: a tree to
 * fell, a round of a field. Each kind's planner makes them (D2 {@link Felling}, D3 {@link Farming}).
 */
abstract class DistrictJob {
    /** What a stroke did: worked with more to do, worked and finished, or found nothing left. */
    enum Stroke { MORE, LAST, NONE }

    /** Where the hand stands for the next stroke. */
    abstract BlockPos at();

    /** One stroke with the tool in hand; the hand's tool wears and its trade trains on MORE and LAST. */
    abstract Stroke stroke(ServerLevel level, PathfinderMob hand);

    /** Something the job could not finish (a stump with no sapling yet); tried again later until it says true. */
    boolean settled(ServerLevel level) {
        return true;
    }
}
