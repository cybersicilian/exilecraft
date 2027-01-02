package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.dressing.DressingRegistry;
import com.cybersicilian.exile_core.worktop.Worktop;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The strike (#2298): a forming tool used on a block that isn't formed yet tries to form the frame around it. A use
 * on a formed cell is the block's own ({@link FormedBlock#useItemOn}), so the tool reaches the machine like any item.
 * A block that belongs to no frame passes, so another mod's hammer still does its own work.
 */
public final class FormEvents {
    private FormEvents() {}

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !FormService.isTool(e.getItemStack())) return;
        var state=level.getBlockState(e.getPos());
        if (FormedParts.isFormed(state)) return;
        // A hammer on a loaded Spalling Stone advances the hand job.
        if (state.is(DressingRegistry.SPALLING_STONE.get()) && !Worktop.items(level, e.getPos()).isEmpty()) return;
        if (MachineFrame.staged(state) && e.getFace()!=null && level.getBlockEntity(e.getPos()) instanceof FormedPartBlockEntity part
                && part.fitted() && part.rack().role(e.getFace())!=FrameSocket.Role.FRAME) return;
        var outcome = FormService.strike(level, e.getPos(), e.getEntity(), e.getItemStack());
        if (outcome == FormService.Outcome.NONE) return;
        if (outcome == FormService.Outcome.FORMED) Beats.beat(e.getEntity(), WorkBeat.STRIKE, "smithy");
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }
}
