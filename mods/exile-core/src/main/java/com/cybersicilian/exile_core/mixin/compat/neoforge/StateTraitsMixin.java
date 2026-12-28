package com.cybersicilian.exile_core.mixin.compat.neoforge;

import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;

// Marker for the guarded final pass in CompatMixinPlugin. Run after other mixins on this target.
@Mixin(value = BlockBehaviour.BlockStateBase.class, priority = 1, remap = false)
abstract class StateTraitsMixin {}
