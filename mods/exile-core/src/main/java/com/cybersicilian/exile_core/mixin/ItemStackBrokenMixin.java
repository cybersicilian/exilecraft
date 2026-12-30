package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.gear.BrokenGear;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
abstract class ItemStackBrokenMixin {
    private ItemStack exile$self() { return (ItemStack) (Object) this; }

    @Redirect(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V"))
    private void exile$keepBroken(ItemStack stack, int amount, int wear, net.minecraft.server.level.ServerLevel level,
            LivingEntity user, java.util.function.Consumer<net.minecraft.world.item.Item> onBreak) {
        if (BrokenGear.managed(stack)) BrokenGear.breakItem(stack, user);
        else stack.shrink(amount);
    }

    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void exile$use(Level level, Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResultHolder<ItemStack>> ci) {
        if (BrokenGear.isBroken(exile$self())) ci.setReturnValue(InteractionResultHolder.fail(exile$self()));
    }
    @Inject(method = {"useOn", "onItemUseFirst"}, at = @At("HEAD"), cancellable = true)
    private void exile$useOn(UseOnContext context, CallbackInfoReturnable<InteractionResult> ci) {
        if (BrokenGear.isBroken(exile$self())) ci.setReturnValue(InteractionResult.FAIL);
    }
    @Inject(method = "interactLivingEntity", at = @At("HEAD"), cancellable = true)
    private void exile$interact(Player player, LivingEntity target, InteractionHand hand, CallbackInfoReturnable<InteractionResult> ci) {
        if (BrokenGear.isBroken(exile$self())) ci.setReturnValue(InteractionResult.FAIL);
    }
    @Inject(method = "getDestroySpeed", at = @At("HEAD"), cancellable = true)
    private void exile$speed(BlockState state, CallbackInfoReturnable<Float> ci) {
        if (BrokenGear.isBroken(exile$self())) ci.setReturnValue(1.0f);
    }
    @Inject(method = "isCorrectToolForDrops", at = @At("HEAD"), cancellable = true)
    private void exile$harvest(BlockState state, CallbackInfoReturnable<Boolean> ci) {
        if (BrokenGear.isBroken(exile$self())) ci.setReturnValue(false);
    }
    @Inject(method = {"forEachModifier(Lnet/minecraft/world/entity/EquipmentSlot;Ljava/util/function/BiConsumer;)V", "forEachModifier(Lnet/minecraft/world/entity/EquipmentSlotGroup;Ljava/util/function/BiConsumer;)V"}, at = @At("HEAD"), cancellable = true)
    private void exile$attributes(CallbackInfo ci) {
        if (BrokenGear.isBroken(exile$self())) ci.cancel();
    }
}
