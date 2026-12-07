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
 * The in-world stove (#2561, the vessel rule; Farm & Charm keeps its stove for baking, DESIGN-CALLS Let's Do item 6):
 * the stove keeps everything it does before its screen (lighting, putting out, the grill on its top), and where it
 * would open the screen it is used by hand instead ({@link HandFed}, through the handler {@code WorldlyVessels} gives
 * it): fuel goes into its firebox through the side the player faces, ingredients into its three ingredient slots, an
 * empty hand takes the finished dish, or the last ingredient back. The stove opens its screen on both sides, so the
 * client only answers. The dish still pays its cook through {@link StoveMealMixin}. As {@link KegHandUseMixin}:
 * Pseudo, {@code require = 0}.
 */
@Pseudo
@Mixin(targets = "net.satisfy.farm_and_charm.core.block.StoveBlock")
abstract class StoveHandUseMixin {
    @Inject(method = "useWithoutItem", cancellable = true, require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;openMenu(Lnet/minecraft/world/MenuProvider;)Ljava/util/OptionalInt;"))
    private void exile$byHand(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit,
                              CallbackInfoReturnable<InteractionResult> cir) {
        if (!level.isClientSide()) {
            HandFed.use(level, pos, player, InteractionHand.MAIN_HAND, false,
                    HandFed.fuelFirst(player.getMainHandItem(), player.getDirection().getOpposite()));
        }
        cir.setReturnValue(InteractionResult.sidedSuccess(level.isClientSide()));
    }
}
