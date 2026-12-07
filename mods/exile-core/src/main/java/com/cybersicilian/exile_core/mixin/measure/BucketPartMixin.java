package com.cybersicilian.exile_core.mixin.measure;

import com.cybersicilian.exile_core.measure.Measure;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A source block is a whole bucket, so a part-full bucket places none ({@link Measure}). This is the one place every
 * placing goes through with the bucket in hand: a player's use, a dispenser, a deployer.
 */
@Mixin(BucketItem.class)
abstract class BucketPartMixin {
    @Inject(method = "emptyContents(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At("HEAD"), cancellable = true)
    private void exile$wholeOnly(@Nullable Player player, Level level, BlockPos pos, @Nullable BlockHitResult hit,
                                 @Nullable ItemStack container, CallbackInfoReturnable<Boolean> cir) {
        if (container != null && Measure.part(container)) cir.setReturnValue(false);
    }
}
