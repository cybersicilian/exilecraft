package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.multiblock.form.KeptStores;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Exclude a claimed vessel from formation searches in either direction.
 * Leave normal controller discovery, splitting and maintenance untouched. */
@Pseudo
@Mixin(targets="com.simibubi.create.api.connectivity.ConnectivityHandler$SearchCache",remap=false)
abstract class CreateStoreJoinMixin {
    @Inject(method="getOrCache",at=@At("HEAD"),cancellable=true)
    private void exile$single(BlockEntityType<?> type, BlockGetter world, BlockPos at,
                              CallbackInfoReturnable<Optional<BlockEntity>> result) {
        if (world instanceof ServerLevel level && KeptStores.claimed(level,at))
            result.setReturnValue(Optional.empty());
    }
}
