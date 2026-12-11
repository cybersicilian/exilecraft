package com.cybersicilian.exile_core.mixin.compat.draconicevolution;

import com.cybersicilian.exile_core.compat.EndgameMachines;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draconic Evolution's reactor hums while it runs and pays its owner's first run ({@link EndgameMachines#reactorTick}).
 * Its console stays DE's screen: a reactor's controls are a console by nature (rule 4's "with a reason", as HBM's
 * RBMK console). Named by string, vanilla types only; applied with DE.
 */
@Pseudo
@Mixin(targets = "com.brandon3055.draconicevolution.blocks.reactor.tileentity.TileReactorCore", remap = false)
abstract class ReactorCoreMixin {
    @Unique private boolean exile$paid;

    @Inject(method = "tick()V", at = @At("RETURN"), require = 0)
    private void exile$run(CallbackInfo ci) {
        exile$paid = EndgameMachines.reactorTick((BlockEntity) (Object) this, exile$paid);
    }
}
