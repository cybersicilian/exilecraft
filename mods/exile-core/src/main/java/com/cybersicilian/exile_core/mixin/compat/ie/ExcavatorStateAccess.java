package com.cybersicilian.exile_core.mixin.compat.ie;

import blusunrize.immersiveengineering.common.blocks.multiblocks.logic.ExcavatorLogic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Immersive Engineering's excavator keeps whether it digs in a private field its client tick reads for the wheel's
 * sound; a panel hold (#2591, {@code compat/ie/IeExcavatorPanel}) skips IE's tick, so it clears the field itself.
 * Applied only with IE.
 */
@Mixin(value = ExcavatorLogic.State.class, remap = false)
public interface ExcavatorStateAccess {
    @Accessor("active")
    void exile$setActive(boolean active);
}
