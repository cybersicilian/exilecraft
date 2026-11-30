package com.cybersicilian.exile_core.smelting;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The vanilla furnace and blast furnace are cut (docs/progression/vanilla-rework.md): the kiln and the Blast Furnace
 * hearth do their jobs. Ones already placed in villages and ruins stay as decor and job sites, but they never open
 * (this) and never cook ({@code mixin.RetiredFurnaceMixin}); using one says where the work went.
 */
public final class RetiredFurnaces {
    @SubscribeEvent
    public void onUse(PlayerInteractEvent.RightClickBlock e) {
        BlockState state = e.getLevel().getBlockState(e.getPos());
        if (!state.is(SmeltingRegistry.RETIRED)) return;
        if (e.getEntity().isShiftKeyDown() && !e.getItemStack().isEmpty()) return; // placing a block against it
        if (e.getEntity() instanceof ServerPlayer player) {
            Cue.want(player, e.getPos(), PotteryRegistry.KILN_HATCH.get(), SmeltingRegistry.BLAST_FURNACE.get());
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Whether a furnace block entity in this state may cook (the mixin's question). */
    public static boolean retired(BlockState state) {
        return state.is(SmeltingRegistry.RETIRED);
    }
}
