package com.cybersicilian.exile_command.role.work;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;

/**
 * One piece of district work a {@link DistrictHand} carries out stroke by stroke, standing at {@link #at()}: a tree to
 * fell, a round of a field. Each kind's planner makes them (D2 {@link Felling}, D3 {@link Farming}).
 */
abstract class DistrictJob {
    /** The work done, in the district's own units (a tree, a cell, a block, a head), for its yield tally (D10). */
    long units;
    @javax.annotation.Nullable Harvest harvest;
    /** The goods that work gave, by item id. */
    final java.util.Map<String, Long> made = new java.util.HashMap<>();

    /** Counts goods the work gave. */
    void made(net.minecraft.world.item.ItemStack stack) {
        if (!stack.isEmpty()) made.merge(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), (long) stack.getCount(), Long::sum);
    }

    /** What a stroke did: worked with more to do, worked and finished, found nothing left, or must walk on first. */
    enum Stroke { MORE, LAST, NONE, WALK }

    /** The job may clear soft material by hand before using the tool, for example soil above a stone face. */
    boolean wearsTool() { return true; }

    /** Forage with a cutting edge, even when this round came from a mine or a woodlot. */
    boolean cutsFibre() { return false; }

    /** Where the hand stands for the next stroke. */
    abstract BlockPos at();

    /** One stroke with the tool in hand; the hand's tool wears and its trade trains on MORE and LAST. */
    abstract Stroke stroke(ServerLevel level, PathfinderMob hand);

    /** Called when the hand takes the job up (a pasture's gate opens). */
    void begin(ServerLevel level, PathfinderMob hand) {
    }

    /** Called when the job ends for any reason (the gate shuts behind the hand). */
    void end(ServerLevel level, PathfinderMob hand) {
    }

    /** Something the job could not finish (a stump with no sapling yet); tried again later until it says true. */
    boolean settled(ServerLevel level) {
        return true;
    }
}
