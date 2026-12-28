package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.client.perf.ClientStateId;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BlockState.class)
abstract class StateIdMixin implements ClientStateId {
    @Unique private int exile$idPlusOne;

    @Override public int exile$stateId() { return exile$idPlusOne - 1; }
    @Override public void exile$setStateId(int id) { exile$idPlusOne = id + 1; }
}
