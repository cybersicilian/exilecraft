package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.BuiltWork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.material.FluidState;
import java.util.Optional;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ExplosionDamageCalculator.class)
abstract class WallResistanceMixin {
    @Inject(method="getBlockExplosionResistance",at=@At("RETURN"),cancellable=true)
    private void exile$wall(Explosion blast,BlockGetter world,BlockPos b,BlockState state,FluidState fluid,
            CallbackInfoReturnable<Optional<Float>> ci) {
        if (com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED && fluid.isEmpty() && ci.getReturnValue().isPresent()) {
            float original = ci.getReturnValue().get();
            float adjusted = com.cybersicilian.exile_core.matter.MaterialBlocks.blast(state, original);
            if (adjusted != original) ci.setReturnValue(Optional.of(adjusted));
        }
        if(state.is(Blocks.GRAVEL) && world instanceof ServerLevel level && BuiltWork.core(level,b))
            ci.setReturnValue(Optional.of(Math.max(Blocks.STONE.getExplosionResistance(),ci.getReturnValue().orElse(0f))));
    }
}
