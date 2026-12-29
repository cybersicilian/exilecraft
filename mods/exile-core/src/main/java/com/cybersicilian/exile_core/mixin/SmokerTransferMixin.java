package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.event.NicheMakes;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Shift-click moves the real food before onCraftedBy sees a copy. Leave unclaimed portions untouched. */
@Mixin(AbstractFurnaceMenu.class)
abstract class SmokerTransferMixin {
    @WrapOperation(method = "quickMoveStack", require = 1, at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/world/inventory/AbstractFurnaceMenu;moveItemStackTo(Lnet/minecraft/world/item/ItemStack;IIZ)Z"))
    private boolean exile$smoked(AbstractFurnaceMenu menu, ItemStack output, int start, int end, boolean reverse,
            Operation<Boolean> move, Player player, int index) {
        if (index != 2 || !(player instanceof ServerPlayer cook) || !NicheMakes.smoking(cook))
            return move.call(menu, output, start, end, reverse);
        ItemStack taken = output.copy();
        FoodStacks.preserved(cook, taken);
        boolean moved = move.call(menu, taken, start, end, reverse);
        if (moved) output.setCount(taken.getCount());
        return moved;
    }
}
