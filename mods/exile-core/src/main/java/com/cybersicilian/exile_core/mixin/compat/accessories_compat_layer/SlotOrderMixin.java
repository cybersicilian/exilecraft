package com.cybersicilian.exile_core.mixin.compat.accessories_compat_layer;

import org.spongepowered.asm.mixin.Mixin;

/** Marker for CompatMixinPlugin's guarded sort of the three live accessory views. */
@Mixin(targets = "io.wispforest.accessories_compat.utils.ImmutableDelegatingMap", remap = false)
abstract class SlotOrderMixin {}
