package com.cybersicilian.exile.compat.mixin.critters;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Critters and Companions' grappling hook is mended at the anvil with the pack's one silk. Its silk is merged into
 * Butterflies' (ledger {@code fauna.csv}, rule 1, #1403), but {@code GrapplingHookItem.isValidRepairItem} names its own
 * {@code CACItems.SILK} in code, so the merged silk never repaired it (#1640 item 7).
 */
@Pseudo
@Mixin(targets = "io.github.bonsaistudi0s.crittersandcompanions.common.item.GrapplingHookItem", remap = false)
public abstract class GrapplingHookSilkMixin {
    private static final ResourceLocation PACK_SILK = ResourceLocation.fromNamespaceAndPath("butterflies", "silk");

    @Inject(method = "isValidRepairItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void exile_compat$packSilk(ItemStack hook, ItemStack repair, CallbackInfoReturnable<Boolean> cir) {
        if (PACK_SILK.equals(BuiltInRegistries.ITEM.getKey(repair.getItem()))) cir.setReturnValue(true);
    }
}
