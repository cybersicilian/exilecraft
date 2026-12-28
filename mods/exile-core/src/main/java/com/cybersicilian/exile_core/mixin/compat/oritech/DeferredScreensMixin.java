package com.cybersicilian.exile_core.mixin.compat.oritech;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Client marker for the version and shape guarded registration rewrite in CompatMixinPlugin. */
@Pseudo
@Mixin(targets = "rearth.oritech.client.init.ModScreens", priority = 1, remap = false)
abstract class DeferredScreensMixin {}
