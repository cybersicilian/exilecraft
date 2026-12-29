package com.cybersicilian.exile_core.mixin.compat.neoforge;

import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;

/** Marker for the guarded sparse cache pass after all three providers and LazyCullShapes. */
@Mixin(value = BlockBehaviour.BlockStateBase.class, priority = 2, remap = false)
abstract class StateSlotsMixin {}
