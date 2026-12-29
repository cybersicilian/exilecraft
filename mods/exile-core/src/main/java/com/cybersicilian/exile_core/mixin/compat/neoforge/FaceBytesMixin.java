package com.cybersicilian.exile_core.mixin.compat.neoforge;

import net.minecraft.client.renderer.block.model.BakedQuad;
import org.spongepowered.asm.mixin.Mixin;

/** Validate and pack both caches in postApply, after Sodium and More Culling. */
@Mixin(value = BakedQuad.class, priority = 2100, remap = false)
abstract class FaceBytesMixin {}
