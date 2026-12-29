package com.cybersicilian.exile_core.mixin.compat.quark;

import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

/** Wait for Quark's field and all access sites to be merged before checking them together. */
@Mixin(value = ItemStack.class, priority = 1)
abstract class CompactTooltipMixin {}
