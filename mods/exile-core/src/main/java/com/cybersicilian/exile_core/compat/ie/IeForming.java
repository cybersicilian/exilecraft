package com.cybersicilian.exile_core.compat.ie;

import blusunrize.immersiveengineering.api.multiblocks.MultiblockHandler;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** The IE side of {@link AnyHammerForms}: what IE's own hammer does on a use, for any hammer. Loaded only with IE. */
final class IeForming {
    private IeForming() {}

    static boolean tryForm(Level level, BlockPos pos, @Nullable Direction face, Player player, ItemStack hammer) {
        Direction side = face == null ? Direction.UP : face;
        BlockState state = level.getBlockState(pos);
        for (MultiblockHandler.IMultiblock mb : MultiblockHandler.getMultiblocks()) {
            if (!mb.isBlockTrigger(state, side, level)) continue;
            if (MultiblockHandler.postMultiblockFormationEvent(player, mb, pos, hammer).isCanceled()) continue;
            if (mb.createStructure(level, pos, side, player)) return true;
        }
        return false;
    }
}
