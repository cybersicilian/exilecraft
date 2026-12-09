package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.world.HandFed;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
 * The in-world fermentation barrel (#2561, the vessel rule): Vinery's barrel keeps its sneak-to-drain, and where it
 * would open its screen it is used by hand instead ({@link HandFed}, through the handler {@code WorldlyVessels} gives
 * it): a held item goes in through the face the player uses, then the other (the barrel's own face rules: juice and
 * empty wine bottles through the top, the other ingredients and bottles through a side; apple juice is both, so it is
 * an ingredient used on a side and the juice used on the top), and an empty hand takes the finished wine. The
 * barrel's own rules keep its ingredients once laid in; breaking it drops them. Every use, item or none, reaches this call: the barrel has no
 * {@code useItemOn}. Server side only (the barrel answers the client earlier); the main hand, as vanilla calls
 * {@code useWithoutItem}. As {@link KegHandUseMixin}: Pseudo, {@code require = 0}.
 */
@Pseudo
@Mixin(targets = "net.satisfy.vinery.core.block.FermentationBarrelBlock")
abstract class FermentationBarrelHandUseMixin {
    @Inject(method = "useWithoutItem", cancellable = true, require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;openMenu(Lnet/minecraft/world/MenuProvider;)Ljava/util/OptionalInt;"))
    private void exile$byHand(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit,
                              CallbackInfoReturnable<InteractionResult> cir) {
        Direction face = hit.getDirection();
        Direction side = face.getAxis().isHorizontal() ? face : player.getDirection().getOpposite();
        boolean top = face == Direction.UP;
        HandFed.use(level, pos, player, InteractionHand.MAIN_HAND, false,
                top ? Direction.UP : side, top ? side : Direction.UP);
        cir.setReturnValue(InteractionResult.SUCCESS);
    }
}
