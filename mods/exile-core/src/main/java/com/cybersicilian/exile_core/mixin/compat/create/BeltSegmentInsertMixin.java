package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile.rules.belt.BeltBody;
import com.cybersicilian.exile_core.compat.belt.BeltBodies;
import com.simibubi.create.content.kinetics.belt.transport.BeltInventory;
import com.simibubi.create.content.kinetics.belt.transport.ItemHandlerBeltSegment;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Belt bodies (#2392): an inventory insertion into a belt segment (a chute, an arm, a hopper) puts one item in a slot
 * on a kelp or brass-laced belt, handing back the rest, as {@code BeltBodyMixin} does for side insertions. Applied
 * only with Create loaded.
 */
@Mixin(value = ItemHandlerBeltSegment.class, remap = false)
abstract class BeltSegmentInsertMixin {
    @Shadow @Final private BeltInventory beltInventory;

    @Shadow
    public abstract ItemStack insertItem(int slot, ItemStack stack, boolean simulate);

    @Inject(method = "insertItem", at = @At("HEAD"), cancellable = true)
    private void exile$oneItem(int slot, ItemStack stack, boolean simulate, CallbackInfoReturnable<ItemStack> cir) {
        int offered = stack.getCount();
        BeltBody body = BeltBodies.of(((BeltInventoryAccess) beltInventory).exile$belt());
        int takes = body.takes(offered);
        if (takes >= offered) return;
        ItemStack left = insertItem(slot, stack.copyWithCount(takes), simulate);
        cir.setReturnValue(stack.copyWithCount(offered - takes + left.getCount()));
    }
}
