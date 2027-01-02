package com.cybersicilian.exile_core.mixin.compat.ubesdelight;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ube's baking mat owns the rolling recipe. Follow its successful player strokes only. */
@Pseudo
@Mixin(targets = "com.chefmooon.ubesdelight.common.block.entity.neoforge.BakingMatBlockEntityImpl", remap = false)
abstract class RollingPinMixin {
    @Inject(method = "processItemUsingTool", at = @At("RETURN"))
    private void exile$roll(ItemStack tool, Player player, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() && player instanceof ServerPlayer baker)
            Beats.beat(baker, WorkBeat.KNEAD, "kitchen");
    }
}
