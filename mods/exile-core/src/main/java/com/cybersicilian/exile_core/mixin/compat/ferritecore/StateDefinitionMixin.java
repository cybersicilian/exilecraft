package com.cybersicilian.exile_core.mixin.compat.ferritecore;

import com.cybersicilian.exile_core.client.perf.StatePermutation;
import com.google.common.collect.ImmutableList;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = StateDefinition.class, remap = false)
abstract class StateDefinitionMixin {
    @Shadow @Final private ImmutableList<?> states;

    @Inject(method = "<init>", at = @At("RETURN"), require = 1, allow = 1)
    private void exile$packDefinition(CallbackInfo ci) {
        if (!states.isEmpty() && states.getFirst() instanceof BlockState) StatePermutation.bind(states);
    }
}
