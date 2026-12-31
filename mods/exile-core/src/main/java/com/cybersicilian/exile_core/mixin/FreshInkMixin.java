package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.DocumentWork;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.WritableBookContent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Date the edit only when the server actually writes filtered pages into the unsigned book. */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class FreshInkMixin {
    @Shadow public ServerPlayer player;

    @WrapOperation(method = "updateBookContents", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;set(Lnet/minecraft/core/component/DataComponentType;Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object exile$datePage(ItemStack stack, DataComponentType<?> type, Object value, Operation<Object> write) {
        Object previous = write.call(stack, type, value);
        if (previous instanceof WritableBookContent book)
            DocumentWork.edited(stack, book, player.serverLevel().getGameTime());
        return previous;
    }
}
