package com.cybersicilian.exile_core.mixin.compat.neoforge;

import org.spongepowered.asm.mixin.Mixin;

/** Pass the current reader to the pinned block field and position factories. */
@Mixin(targets = {"net.minecraft.nbt.CompoundTag$1", "net.minecraft.nbt.ListTag$1"}, priority = 500, remap = false)
abstract class TemplateMapMixin {}
