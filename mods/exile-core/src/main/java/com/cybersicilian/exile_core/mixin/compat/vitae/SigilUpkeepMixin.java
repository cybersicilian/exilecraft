package com.cybersicilian.exile_core.mixin.compat.vitae;

import com.breakinblocks.neovitae.api.sigil.SigilType;
import com.breakinblocks.neovitae.common.item.sigil.SigilItem;
import com.cybersicilian.exile_core.compat.vitae.SigilConcentration;
import com.cybersicilian.exile_core.compat.vitae.SigilUpkeep;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only Neo Vitae 1.1.54. Leave binding, particles, discounts, syphon and effects to SigilItem. */
@Mixin(value = SigilItem.class, remap = false)
abstract class SigilUpkeepMixin {
    @Inject(method = "use(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;"
            + "Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/InteractionResultHolder;",
            at = @At(value = "INVOKE", shift = At.Shift.AFTER,
                    target = "Lcom/breakinblocks/neovitae/common/item/sigil/SigilItem;setActivatedState("
                            + "Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/item/ItemStack;"))
    private void exile$toggle(Level level, Player player, InteractionHand hand, ItemStack stack,
                              CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        if (player instanceof ServerPlayer p) SigilConcentration.toggled(p, stack);
    }

    // Restored stacks can both be active before the periodic inventory check. Stop a second debit too.
    @Inject(method = "serverTickActive", at = @At(value = "INVOKE",
            target = "Lcom/breakinblocks/neovitae/common/item/sigil/SigilItem;getDrainInterval("
                    + "Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;)I"), cancellable = true)
    private void exile$single(ItemStack stack, Level level, Player player, int slot, boolean selected, CallbackInfo ci) {
        if (player instanceof ServerPlayer p && !SigilUpkeep.claim(p) && stack.getItem() instanceof SigilItem sigil) {
            sigil.setActivatedState(stack, false);
            ci.cancel();
        }
    }

    // Only the age used by the payment test is shifted. Effect cadence still uses the real clock.
    @ModifyExpressionValue(method = "serverTickActive", at = @At(value = "FIELD",
            target = "Lnet/minecraft/world/entity/player/Player;tickCount:I"))
    private int exile$paymentClock(int age, @Local(argsOnly = true) Player player,
                                   @Local(argsOnly = true) ItemStack stack) {
        if (!(player instanceof ServerPlayer p)) return age;
        return SigilUpkeep.paid(p, stack.getItem()) ? 1 : 0;
    }

    @ModifyExpressionValue(method = "serverTickActive", at = @At(value = "INVOKE",
            target = "Lcom/breakinblocks/neovitae/api/soul/SyphonResult;success()Z"))
    private boolean exile$payment(boolean success, @Local(argsOnly = true) Player player,
                                  @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true) Level level) {
        if (success && player instanceof ServerPlayer p && stack.getItem() instanceof SigilItem sigil) {
            if (!sigil.getActivated(stack)) return false;
            SigilUpkeep.accept(p, sigil, sigil.getDrainInterval(stack, level));
        }
        return success;
    }

    // A missing network skips the native debit. Never deliver a paid effect on that path.
    @Inject(method = "serverTickActive", at = @At(value = "INVOKE",
            target = "Lcom/breakinblocks/neovitae/common/item/sigil/SigilItem;getSigilEffect("
                    + "Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;)"
                    + "Lcom/breakinblocks/neovitae/api/sigil/ISigilEffect;"), cancellable = true)
    private void exile$effect(ItemStack stack, Level level, Player player, int slot, boolean selected, CallbackInfo ci) {
        if (!(player instanceof ServerPlayer p) || !(stack.getItem() instanceof SigilItem sigil)) return;
        boolean unpaid = !SigilUpkeep.paid(p, sigil) && sigil.getLpCost(stack, level, SigilType.UseContext.ACTIVE) > 0;
        if (unpaid) {
            sigil.setActivatedState(stack, false);
            ci.cancel();
        }
    }
}
