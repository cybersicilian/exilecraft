package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.world.HandFed;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The in-world tea kettle (#2561, the vessel rule), both looks (HerbalBrews' copper kettle is the same block class):
 * where the kettle would open its screen it is used by hand instead ({@link HandFed}, through the handler
 * {@code WorldlyVessels} gives it). Leaves, water and heat items go in one at a time, each to the slot the kettle's own
 * rules give it; an empty hand takes the finished tea. The kettle's rules keep its leaves once laid in; breaking it
 * drops them. The kettle opens its screen on both sides, so the client only answers. As {@link KegHandUseMixin}:
 * Pseudo, {@code require = 0}.
 */
@Pseudo
@Mixin(targets = "net.satisfy.herbalbrews.core.blocks.TeaKettleBlock")
abstract class TeaKettleHandUseMixin {
    @Inject(method = "useWithoutItem", cancellable = true, require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;openMenu(Lnet/minecraft/world/MenuProvider;)Ljava/util/OptionalInt;"))
    private void exile$byHand(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit,
                              CallbackInfoReturnable<InteractionResult> cir) {
        if (!level.isClientSide()) HandFed.use(level, pos, player, InteractionHand.MAIN_HAND);
        cir.setReturnValue(InteractionResult.sidedSuccess(level.isClientSide()));
    }
}
