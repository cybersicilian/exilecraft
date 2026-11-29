package com.cybersicilian.exile_tinkers.act0;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Stripping a log sheds a bark strip, for bark bindings. Any axe-strip of a block in {@code #minecraft:logs} counts:
 * vanilla axes, Tinkers tools with the stripping module (a bark binding has it), and modded logs such as Exile
 * Wilderness's, whose blocks answer {@code getToolModifiedState} themselves.
 *
 * <p>Listens at the lowest priority, after anything else that changes or cancels the strip. NeoForge fires the event
 * before asking the block, so when no listener set a result the block is asked here, simulated, whether it strips.
 */
public final class BarkStrips {
    private BarkStrips() {
    }

    public static void onToolModify(BlockEvent.BlockToolModificationEvent event) {
        if (event.isSimulated() || event.getItemAbility() != ItemAbilities.AXE_STRIP) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockState state = event.getState();
        if (!state.is(BlockTags.LOGS)) {
            return;
        }
        BlockState result = event.getFinalState();
        if (result == state) {
            result = state.getBlock().getToolModifiedState(state, event.getContext(), ItemAbilities.AXE_STRIP, true);
        }
        if (result == null || result == state) {
            return; // already stripped, or not strippable
        }
        Block.popResourceFromFace(level, event.getPos(), event.getContext().getClickedFace(),
                new ItemStack(Act0.BARK_STRIP.get()));
    }
}
