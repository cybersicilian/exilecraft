package com.cybersicilian.exile_core.mixin.compat.ferritecore;

import org.spongepowered.asm.mixin.Mixin;

/** Run after FerriteCore's postApply has changed the map field and calls to interface types. */
@Mixin(targets = {"net.minecraft.world.level.block.state.StateHolder",
        "net.minecraft.client.renderer.block.BlockModelShaper"}, priority = 2000, remap = false)
abstract class StateViewsMixin {}
