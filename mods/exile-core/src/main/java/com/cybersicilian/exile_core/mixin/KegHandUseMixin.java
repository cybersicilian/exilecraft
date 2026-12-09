package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.KegTemperature;
import com.cybersicilian.exile_core.world.HandFed;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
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
 * The in-world keg (#498): Brewin' and Chewin's keg first pours into a held mug or bottle from its tap, as it always
 * has; where it would then open its screen, the keg is used by hand instead ({@link HandFed}): lay ingredients in,
 * fill it from a bucket, take the finished goods or the last ingredient back; each use shows its warmth as a dial
 * ({@link KegTemperature}, the one thing its screen showed; #2561). The menu never opens. That call is
 * server side only (the keg answers the client earlier). Pseudo and {@code require = 0}: without the mod, or if the
 * call moves, the keg keeps its screen.
 */
@Pseudo
@Mixin(targets = "umpaz.brewinandchewin.common.block.KegBlock")
abstract class KegHandUseMixin {
    @Inject(method = "useItemOn", cancellable = true, require = 0, at = @At(value = "INVOKE",
            target = "Lumpaz/brewinandchewin/platform/BnCPlatformHelper;openKegMenu(Lnet/minecraft/world/entity/player/Player;Lumpaz/brewinandchewin/common/block/entity/KegBlockEntity;Lnet/minecraft/core/BlockPos;)V"))
    private void exile$byHand(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                              InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<ItemInteractionResult> cir) {
        HandFed.use(level, pos, player, hand);
        if (player instanceof ServerPlayer sp) KegTemperature.glance(sp, level.getBlockEntity(pos));
        cir.setReturnValue(ItemInteractionResult.SUCCESS);
    }
}
