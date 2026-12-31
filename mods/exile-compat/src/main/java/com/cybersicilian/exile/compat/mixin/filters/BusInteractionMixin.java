package com.cybersicilian.exile.compat.mixin.filters;

import appeng.parts.AEBasePart;
import com.cybersicilian.exile.compat.filters.BusSample;
import com.cybersicilian.exile.compat.filters.FilterMode;
import com.cybersicilian.exile.compat.filters.ItemRules;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = AEBasePart.class, remap = false)
public abstract class BusInteractionMixin {
    @Inject(method = "onUseItemOn", at = @At("HEAD"), cancellable = true)
    private void exile$apply(ItemStack held, Player player, InteractionHand hand, Vec3 hit,
                             CallbackInfoReturnable<Boolean> result) {
        if (!((Object) this instanceof BusSample.Port port) || !FilterMode.supported(held)) return;
        result.setReturnValue(true);
        if (player.level().isClientSide()) return;
        var part = (AEBasePart) (Object) this;
        if (!player.mayBuild() || !player.level().mayInteract(player, part.getBlockEntity().getBlockPos())
                || !ItemStack.isSameItemSameComponents(held, player.getItemInHand(hand))) return;
        port.exile$sample().set(held);
        part.getHost().markForSave();
        if ((Object) this instanceof StorageRefreshMixin storage) storage.exile$refreshPartition();
        player.displayClientMessage(ItemRules.configured(held)
                ? Component.translatable("exile_compat.filter.bus.set", held.getHoverName(), FilterMode.of(held).label())
                : Component.translatable("exile_compat.filter.bus.clear"), true);
    }
}
