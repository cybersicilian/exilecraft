package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.create.Freight;
import com.simibubi.create.content.logistics.box.PackageItem;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PackageItem.class, remap = false)
abstract class FreightPackageMixin {
    @Inject(method = "open", at = @At("HEAD"), cancellable = true, require = 1)
    private void exile$deliver(Level level, Player player, InteractionHand hand,
                               CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        var held = player.getItemInHand(hand);
        if (!Freight.sealed(held)) return;
        // Create replaces the item in hand before checking the side. Leave that to the server.
        if (level.isClientSide()) cir.setReturnValue(InteractionResultHolder.success(held));
        else if (!(player instanceof ServerPlayer recipient) || !Freight.mayOpen(held, recipient))
            cir.setReturnValue(InteractionResultHolder.fail(held));
    }

    @Inject(method = "appendHoverText", at = @At("HEAD"), cancellable = true, require = 1)
    private void exile$label(ItemStack item, Item.TooltipContext context, List<Component> lines, TooltipFlag flag,
                             CallbackInfo ci) {
        if (Freight.padded(item)) lines.add(Component.translatable("exile_core.freight.fragile"));
        if (!Freight.sealed(item)) return;
        if (!Freight.address(item).isBlank()) lines.add(Component.literal("→ " + Freight.address(item)));
        lines.add(Component.translatable("exile_core.freight.sealed"));
        ci.cancel();
    }
}
