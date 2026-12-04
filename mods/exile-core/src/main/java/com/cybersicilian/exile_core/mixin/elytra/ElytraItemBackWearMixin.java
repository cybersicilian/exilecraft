package com.cybersicilian.exile_core.mixin.elytra;

import com.cybersicilian.exile_core.inventory.BackSlot;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Routes vanilla elytra use to an empty back slot and always prevents its chest-equipment swap. */
@Mixin(ElytraItem.class)
abstract class ElytraItemBackWearMixin {
    @Inject(method = "use(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResultHolder;",
            at = @At("HEAD"), cancellable = true)
    private void exile$wearOnBack(Level level, Player player, InteractionHand hand,
                                 CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(Items.ELYTRA)) return;
        if (BackSlot.wear(player, stack)) {
            if (!level.isClientSide) player.awardStat(Stats.ITEM_USED.get(Items.ELYTRA));
            cir.setReturnValue(InteractionResultHolder.sidedSuccess(stack, level.isClientSide));
        } else {
            cir.setReturnValue(InteractionResultHolder.fail(stack));
        }
    }
}
