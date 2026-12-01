package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.workshop.TextileRoom;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Amendments' cauldron hand-crafting: a use of an item on a cauldron's liquid that crafted something (dyeing wool or
 * leather in dyed water) returns true here. At a dye vat in a textile room it pays Tailoring
 * ({@link TextileRoom#dyed}, #1188). The method's last argument is a Moonlight type Core doesn't compile against, so
 * the arguments it needs are taken by type ({@code @Local}). Pseudo and {@code require = 0}, as
 * {@link DryingRackWeatherMixin}: skipped without Amendments, and a renamed method in a later Amendments only loses the XP.
 */
@Pseudo
@Mixin(targets = "net.mehvahdjukaar.amendments.common.block.CommonCauldronCode")
abstract class DyeVatMixin {
    @Inject(method = "attemptPlayerCrafting", at = @At("RETURN"), require = 0)
    private static void exile$dyed(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) BlockState state,
                                   @Local(argsOnly = true) Level level, @Local(argsOnly = true) BlockPos pos,
                                   @Local(argsOnly = true) Player player) {
        if (Boolean.TRUE.equals(cir.getReturnValue()) && player instanceof ServerPlayer sp) TextileRoom.dyed(sp, level, pos, state);
    }
}
