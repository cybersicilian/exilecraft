package com.cybersicilian.exile_core.mixin.compat.apothic;

import com.cybersicilian.exile_core.compat.apothic.ArcanaEnchanting;
import dev.shadowsoffire.apothic_enchanting.table.ApothEnchantmentMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Apothic's enchanting screen stays open at an Arcana bench (#2416): its stillValid names the enchanting table's
 * block, so a menu the bench opened would close at once. Within the same 4 blocks as a table.
 */
@Mixin(value = ApothEnchantmentMenu.class, remap = false)
abstract class ArcanaBenchMenuMixin {
    @Shadow @Final protected BlockPos pos;

    @Inject(method = "stillValid", at = @At("HEAD"), cancellable = true)
    private void exile$atBench(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (ArcanaEnchanting.isBench(player.level(), pos) && player.canInteractWithBlock(pos, 4.0)) cir.setReturnValue(true);
    }
}
