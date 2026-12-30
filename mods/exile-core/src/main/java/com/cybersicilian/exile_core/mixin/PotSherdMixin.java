package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.BuriedPots;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BrushableBlockEntity.class)
abstract class PotSherdMixin {
    @ModifyExpressionValue(method="dropContent",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/item/ItemStack;split(I)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack exile$excavated(ItemStack result, Player player) {
        if (player instanceof ServerPlayer p)
            BuriedPots.excavate(p,((BrushableBlockEntity)(Object)this).getBlockPos(),result);
        return result;
    }
}
