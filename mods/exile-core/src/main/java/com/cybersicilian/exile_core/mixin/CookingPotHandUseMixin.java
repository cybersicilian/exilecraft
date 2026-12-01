package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.Vessels;
import com.cybersicilian.exile_core.world.HandFed;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The in-world cooking pot (#704, the vessel rule): Farmer's Delight's pot keeps everything it does before its screen
 * (a sneaking empty hand sets the tray, the meal's container serves a portion), and where it would open the screen it
 * is used by hand instead ({@link HandFed}): ingredients are laid in one at a time, an empty hand takes the finished
 * meals, or the last ingredient back; on the fire it stirs instead ({@link Vessels#stirs}, #1097). Heat and timing
 * stay the pot's; the meal pays its cook through {@link CookingPotMealMixin}. As {@link KegHandUseMixin}: server side,
 * Pseudo, {@code require = 0}.
 */
@Pseudo
@Mixin(targets = "vectorwing.farmersdelight.common.block.CookingPotBlock")
abstract class CookingPotHandUseMixin {
    @Inject(method = "useItemOn", cancellable = true, require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;openMenu(Lnet/minecraft/world/MenuProvider;Lnet/minecraft/core/BlockPos;)Ljava/util/OptionalInt;"))
    private void exile$byHand(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                              InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<ItemInteractionResult> cir) {
        HandFed.use(level, pos, player, hand, Vessels.stirs(level, pos));
        cir.setReturnValue(ItemInteractionResult.SUCCESS);
    }
}
