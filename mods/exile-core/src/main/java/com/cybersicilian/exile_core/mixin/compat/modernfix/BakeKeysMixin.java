package com.cybersicilian.exile_core.mixin.compat.modernfix;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Marker for the guarded allocation change in CompatMixinPlugin. */
@Pseudo
@Mixin(targets = "org.embeddedt.modernfix.neoforge.dynresources.ModelBakeEventHelper", priority = 1, remap = false)
abstract class BakeKeysMixin {}
