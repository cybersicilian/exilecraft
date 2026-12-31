package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.multiblock.form.KeptStores;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapability;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A null NeoForge provider falls through to the next provider, including
 * vanilla containers and Create tanks. Close only claimed work cells here.
 */
@Mixin(value=BlockCapability.class,remap=false)
abstract class KeptStoreMixin {
    @Inject(method="getCapability",at=@At("HEAD"),cancellable=true)
    private void exile$kept(Level level, BlockPos pos, BlockState state, BlockEntity be, Object side,
                             CallbackInfoReturnable<Object> callback) {
        if (level instanceof ServerLevel server && KeptStores.blocked(server,pos,(BlockCapability<?,?>)(Object)this))
            callback.setReturnValue(null);
    }
}
