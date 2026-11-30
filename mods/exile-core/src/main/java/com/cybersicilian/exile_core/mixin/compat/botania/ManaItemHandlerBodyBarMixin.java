package com.cybersicilian.exile_core.mixin.compat.botania;

import com.cybersicilian.exile_core.compat.botania.ManaItemsBodyBar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Botania's mana requests pay from the body's one bar first ({@link ManaItemsBodyBar}, #383). Botania 1.21.1-457:
 * every item and tool request, discounted or not, ends in these two methods. Applied only with Botania loaded
 * ({@code CompatMixinPlugin}).
 */
@Mixin(targets = "vazkii.botania.common.impl.mana.ManaItemHandlerImpl", remap = false)
abstract class ManaItemHandlerBodyBarMixin {
    @Inject(method = "requestMana(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;IZ)I",
            at = @At("HEAD"), cancellable = true)
    private void exile$request(ItemStack stack, Player player, int mana, boolean remove,
            CallbackInfoReturnable<Integer> cir) {
        Integer paid = ManaItemsBodyBar.request(player, mana, remove);
        if (paid != null) cir.setReturnValue(paid);
    }

    @Inject(method = "requestManaExact(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;IZ)Z",
            at = @At("HEAD"), cancellable = true)
    private void exile$requestExact(ItemStack stack, Player player, int mana, boolean remove,
            CallbackInfoReturnable<Boolean> cir) {
        Boolean paid = ManaItemsBodyBar.requestExact(player, mana, remove);
        if (paid != null) cir.setReturnValue(paid);
    }
}
