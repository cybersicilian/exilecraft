package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.CuratedFrames;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemFrame.class)
abstract class CuratedFrameMixin implements CuratedFrames.Mount {
    @Shadow private boolean fixed;
    public boolean exile$fixed() { return fixed; }
    public void exile$fix(boolean value) { fixed = value; }

    @Inject(method = "interact", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/world/entity/decoration/ItemFrame;setItem(Lnet/minecraft/world/item/ItemStack;)V"))
    private void exile$place(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> ci) {
        if (player instanceof ServerPlayer p) CuratedFrames.placed(p,(ItemFrame)(Object)this);
    }

    @Inject(method = "setItem(Lnet/minecraft/world/item/ItemStack;Z)V", at = @At("HEAD"))
    private void exile$remove(ItemStack stack, boolean update, CallbackInfo ci) {
        var frame = (ItemFrame)(Object)this;
        if (stack.isEmpty() && !frame.getItem().isEmpty() && !frame.level().isClientSide) CuratedFrames.cleared(frame);
    }

    @ModifyExpressionValue(method = "dropItem(Lnet/minecraft/world/entity/Entity;Z)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;copy()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack exile$withdraw(ItemStack piece) {
        CuratedFrames.withdrawn(piece);
        return piece;
    }
}
