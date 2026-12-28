package com.cybersicilian.exile_core.mixin.compat.ferritecore;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Marker for the guarded new FastMapEntryMap site in FerriteCore's neighbor builder. */
@Pseudo
@Mixin(targets = "malte0811.ferritecore.impl.StateHolderImpl", remap = false)
abstract class ViewFactoryMixin {}
