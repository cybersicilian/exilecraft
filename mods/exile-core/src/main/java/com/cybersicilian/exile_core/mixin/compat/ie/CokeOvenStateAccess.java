package com.cybersicilian.exile_core.mixin.compat.ie;

import blusunrize.immersiveengineering.common.blocks.multiblocks.logic.CokeOvenLogic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Immersive Engineering's coke oven keeps the ticks left on its batch in a private field, counted down to zero
 * ({@code CokeOvenUpgradesMixin} takes speed's extra steps off it, #2407). Applied only with IE.
 */
@Mixin(value = CokeOvenLogic.State.class, remap = false)
public interface CokeOvenStateAccess {
    @Accessor("process")
    int exile$process();

    @Accessor("process")
    void exile$setProcess(int process);
}
