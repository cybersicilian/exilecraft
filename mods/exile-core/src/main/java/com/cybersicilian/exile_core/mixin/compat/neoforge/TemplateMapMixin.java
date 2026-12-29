package com.cybersicilian.exile_core.mixin.compat.neoforge;

import org.spongepowered.asm.mixin.Mixin;

/** After Lithium installs its map factory, pass it the current reader for structure row sizing. */
@Mixin(targets = "net.minecraft.nbt.CompoundTag$1", priority = 500, remap = false)
abstract class TemplateMapMixin {}
