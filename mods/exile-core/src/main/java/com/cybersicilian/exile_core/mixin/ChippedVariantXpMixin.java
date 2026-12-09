package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.crafting.ChippedWork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Chipped's bench menu (4.0.2) turns the selected stack, or every matching stack, into the chosen variant in
 * {@code craft(ItemStack, boolean)}; the early returns are refusals, so only the tail is a real craft. The variants the
 * player holds before and after give the count turned, which {@link ChippedWork#made} pays as Construction (#2647).
 * Pseudo and {@code require = 0}, as {@link DyeVatMixin}: Core doesn't compile against Chipped, and a renamed method
 * in a later Chipped only loses the XP.
 */
@Pseudo
@Mixin(targets = "earth.terrarium.chipped.common.menus.WorkbenchMenu")
abstract class ChippedVariantXpMixin {
    @Shadow @Final protected Inventory inventory;
    @Unique private int exile$held;

    @Inject(method = "craft", at = @At("HEAD"), require = 0)
    private void exile$before(ItemStack variant, boolean all, CallbackInfo ci) {
        exile$held = inventory.countItem(variant.getItem());
    }

    @Inject(method = "craft", at = @At("TAIL"), require = 0)
    private void exile$after(ItemStack variant, boolean all, CallbackInfo ci) {
        if (inventory.player instanceof ServerPlayer sp) ChippedWork.made(sp, variant, inventory.countItem(variant.getItem()) - exile$held);
    }
}
