package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.client.perf.GridJoin;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(targets = "net.minecraft.world.phys.shapes.IndexMerger", remap = false)
public interface AxisMixin extends GridJoin.Axis {}
