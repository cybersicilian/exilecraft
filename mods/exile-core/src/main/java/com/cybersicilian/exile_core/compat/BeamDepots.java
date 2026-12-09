package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.power.beam.BeamRecipes;
import com.cybersicilian.exile_core.power.beam.BeamWork;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour.TransportedResult;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Beam processing on Create's depot and belt (#1345): the items a press or a fan would reach there, through Create's
 * own {@link TransportedItemStackHandlerBehaviour}, so outputs land where Create puts a press's (the depot's output
 * buffer, or on the belt beside the rest). A belt segment offers only the items on it. Both blocks are in
 * {@code #oritech:laser_passthrough} (Core's data), so a beam crosses them instead of cutting them.
 */
final class BeamDepots {
    private BeamDepots() {}

    static void init() {
        BeamWork.holder(BeamDepots::work);
    }

    static long work(Level level, BlockPos at, long fe) {
        TransportedItemStackHandlerBehaviour held = BlockEntityBehaviour.get(level, at, TransportedItemStackHandlerBehaviour.TYPE);
        if (held == null) return 0;
        long[] took = {0};
        held.handleProcessingOnAllItems(item -> took[0] > 0 ? TransportedResult.doNothing() : work(level, item, fe, took));
        return took[0];
    }

    /** One item of {@code item}'s stack: the beam's FE goes in, and once it is a whole item's work, it is made. */
    private static TransportedResult work(Level level, TransportedItemStack item, long fe, long[] took) {
        ItemStack out = BeamRecipes.result(level, item.stack);
        if (out.isEmpty()) return TransportedResult.doNothing();
        took[0] = fe;
        if (!BeamWork.spend(item, fe)) return TransportedResult.doNothing();
        TransportedItemStack made = item.getSimilar();
        made.stack = out;
        if (item.stack.getCount() <= 1) return TransportedResult.convertTo(made);
        TransportedItemStack left = item.copy();
        left.stack = item.stack.copyWithCount(item.stack.getCount() - 1);
        return TransportedResult.convertToAndLeaveHeld(List.of(made), left);
    }
}
