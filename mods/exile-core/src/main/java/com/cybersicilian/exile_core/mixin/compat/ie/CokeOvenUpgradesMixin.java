package com.cybersicilian.exile_core.mixin.compat.ie;

import blusunrize.immersiveengineering.api.multiblocks.blocks.env.IMultiblockContext;
import blusunrize.immersiveengineering.common.blocks.multiblocks.logic.CokeOvenLogic;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.compat.ie.IeUpgrades;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Immersive Engineering's coke oven reads machine upgrades (#2407). It has its own logic, not the blast furnaces'
 * {@code FurnaceHandler}: a batch counts {@code process} down from the recipe's time to zero, then IE takes the coke out
 * on the next tick. When a tick counted down, speed takes its extra steps off as well ({@link IeUpgrades#extraSteps}),
 * stopping at one so IE still ends the batch itself. Footprint: the oven's 3×3×3 from the template's origin, through
 * the {@code MachineUpgradeHost} seam at Act 4. The logic is shared by every coke oven, so the reading is kept against
 * each oven's state. Applied only with IE; {@code require = 0} so a changed IE only loses the upgrades.
 */
@Mixin(value = CokeOvenLogic.class, remap = false)
abstract class CokeOvenUpgradesMixin {
    /** The batch's ticks left at the head of this tick (the server ticks one oven at a time). */
    @Unique
    private int exile$before;

    @Inject(method = "tickServer", at = @At("HEAD"), require = 0)
    private void exile$before(IMultiblockContext<CokeOvenLogic.State> ctx, CallbackInfo ci) {
        exile$before = ((CokeOvenStateAccess) (Object) ctx.getState()).exile$process();
    }

    @Inject(method = "tickServer", at = @At("RETURN"), require = 0)
    private void exile$speed(IMultiblockContext<CokeOvenLogic.State> ctx, CallbackInfo ci) {
        if (!(ctx.getLevel().getRawLevel() instanceof ServerLevel level)) return;
        CokeOvenLogic.State state = ctx.getState();
        CokeOvenStateAccess access = (CokeOvenStateAccess) (Object) state;
        int now = access.exile$process();
        if (now <= 1 || now >= exile$before) return;   // no batch counting down this tick, or its last step: IE's own
        UpgradeStats s = IeUpgrades.read(state, level, ctx.getLevel(), 3, 3, 3, IeUpgrades.FURNACE_ACT);
        int extra = IeUpgrades.extraSteps(state, s, exile$before - now);
        if (extra <= 0) return;
        access.exile$setProcess(Math.max(1, now - extra));
        ctx.markMasterDirty();
    }
}
