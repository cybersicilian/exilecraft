package com.cybersicilian.exile_core.compat.belt;

import com.cybersicilian.exile_core.multiblock.form.FormedItemFaces;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;

/** A moving segment collects from a touching fixed outlet, including machines with no ticking
 * controller. Match side dispatch's one item per second and leave spacing and tunnels to Create. */
public final class FixedMachineOutputs {
    private FixedMachineOutputs() {}

    public static void tick(BeltBlockEntity segment) {
        if (!(segment.getLevel() instanceof ServerLevel level) || segment.getSpeed() == 0 || segment.isRemoved()) return;
        var pos = segment.getBlockPos();
        if (Math.floorMod(level.getGameTime() + pos.asLong(), MachinePlates.REFRESH_TICKS) != 0) return;
        transfer(level, segment);
    }

    static void transfer(ServerLevel level, BeltBlockEntity segment) {
        var root = segment.getController();
        if (root == null || !level.isLoaded(root)) return;
        var controller = segment.getControllerBE();
        if (controller == null || BeltHolds.held(controller)) return;
        var input = segment.getBehaviour(DirectBeltInputBehaviour.TYPE);
        if (input == null) return;
        if (collect(level, segment, input, Direction.DOWN)) return;
        for (var side : Direction.Plane.HORIZONTAL)
            if (collect(level, segment, input, side)) return;
    }

    private static boolean collect(ServerLevel level, BeltBlockEntity segment, DirectBeltInputBehaviour input,
                                   Direction travel) {
        if (!input.canInsertFromSide(travel)) return false;
        var source = segment.getBlockPos().relative(travel.getOpposite());
        if (!level.isLoaded(source)) return false;
        var state = level.getBlockState(source);
        if (!state.hasBlockEntity() || state.getBlock() instanceof BeltBlock) return false;
        var output = FormedItemFaces.fixedOutput(level, source, travel);
        if (output == null || input.isOccupied(travel)) return false;
        for (int slot = 0; slot < output.getSlots(); slot++) {
            var preview = output.extractItem(slot, 1, true);
            if (preview.isEmpty() || !input.handleInsertion(preview.copy(), travel, true).isEmpty()) continue;
            var product = output.extractItem(slot, 1, false);
            if (product.isEmpty()) return false;
            var left = input.handleInsertion(product, travel, false);
            // As with a side chute, preserve a remainder if the destination changed during extraction.
            if (!left.isEmpty()) Block.popResource(level, source, left);
            return true;
        }
        return false;
    }
}
