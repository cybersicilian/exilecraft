package com.cybersicilian.exile_core.mixin.compat.ferritecore;

import com.cybersicilian.exile_core.client.perf.StatePermutation;
import com.google.common.collect.ImmutableList;
import java.util.List;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "malte0811.ferritecore.fastmap.FastMap", remap = false)
abstract class StateMatrixMixin implements StatePermutation.Matrix {
    @Shadow @Final @Mutable private List<?> valueMatrix;

    @Override public void exile$packStates(ImmutableList<?> states) {
        valueMatrix = StatePermutation.pack(states, valueMatrix);
    }
}
