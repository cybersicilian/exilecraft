package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.CollectionBook;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemEntity.class)
abstract class FindPickupMixin {
    @WrapOperation(method = "playerTouch", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Inventory;add(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean exile$pickup(Inventory inv, ItemStack stack, Operation<Boolean> add) {
        if (!(inv.player instanceof ServerPlayer p)) return add.call(inv,stack);
        return CollectionBook.pickup(p,stack,((ItemEntity)(Object)this).blockPosition(),item -> add.call(inv,item));
    }
}
