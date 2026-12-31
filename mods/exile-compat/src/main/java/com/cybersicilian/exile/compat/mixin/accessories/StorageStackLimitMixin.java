package com.cybersicilian.exile.compat.mixin.accessories;

import com.cybersicilian.exile.rules.Accessories;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.wispforest.accessories.impl.AccessoriesContainerImpl;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The Accessories bridge treats an ordinary stack as one wearable. A menu has already taken the
 * whole stack from the hand when the container applies that limit. The same limit runs on load.
 * For dedicated storage keep the item and container limits and skip only the wearable limit.
 */
@Pseudo
@Mixin(targets = "io.wispforest.accessories.impl.ExpandedSimpleContainer", remap = false)
abstract class StorageStackLimitMixin {
    @Shadow @Final private AccessoriesContainerImpl container;
    @Shadow public abstract String name();

    @ModifyExpressionValue(method = "getMaxStackSize(Lnet/minecraft/world/item/ItemStack;)I",
            at = @At(value = "INVOKE", target = "Lio/wispforest/accessories/api/Accessory;maxStackSize(Lnet/minecraft/world/item/ItemStack;)I"))
    private int exile$storageLimit(int wornLimit, ItemStack stack) {
        if (!"accessories".equals(name())) return wornLimit;
        String kind = container.getSlotName();
        return Accessories.STORAGE_SLOTS.contains(kind) ? stack.getMaxStackSize() : wornLimit;
    }
}
