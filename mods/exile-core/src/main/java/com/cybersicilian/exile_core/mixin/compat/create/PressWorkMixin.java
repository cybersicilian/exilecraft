package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.PressWork;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.press.MechanicalPressBlockEntity;
import java.util.List;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Stacks another mod presses its own way ({@link PressWork}, #303) under Create's mechanical press, in the world and
 * on a belt or depot. A claimed stack is pressed whole: on the ground the item becomes the first result and the rest
 * drop beside it; on a belt the stack is cut to one before Create's belt callback reads its count, so the callback
 * replaces all of it with the results (not one item of it, which is how a non-bulk press takes a stack). A refused
 * stack is not pressed at all, so Create's own recipes never see it.
 */
@Mixin(value = MechanicalPressBlockEntity.class, remap = false)
abstract class PressWorkMixin {
    @Inject(method = "tryProcessInWorld", at = @At("HEAD"), cancellable = true)
    private void exile$pressInWorld(ItemEntity entity, boolean simulate, CallbackInfoReturnable<Boolean> cir) {
        MechanicalPressBlockEntity press = (MechanicalPressBlockEntity) (Object) this;
        PressWork.Outcome o = PressWork.outcome(press, entity.getItem(), simulate);
        if (o == null) return;
        cir.setReturnValue(o.pressed());
        if (simulate || !o.pressed()) return;
        press.pressingBehaviour.particleItems.add(entity.getItem());
        List<ItemStack> made = o.made();
        if (made.isEmpty()) {
            entity.discard();
            return;
        }
        entity.setItem(made.get(0).copy());
        for (int i = 1; i < made.size(); i++) {
            ItemEntity more = new ItemEntity(entity.level(), entity.getX(), entity.getY(), entity.getZ(), made.get(i).copy());
            more.setDefaultPickUpDelay();
            entity.level().addFreshEntity(more);
        }
        press.onItemPressed(made.get(0));
    }

    @Inject(method = "tryProcessOnBelt", at = @At("HEAD"), cancellable = true)
    private void exile$pressOnBelt(TransportedItemStack input, List<ItemStack> outputList, boolean simulate,
                                   CallbackInfoReturnable<Boolean> cir) {
        MechanicalPressBlockEntity press = (MechanicalPressBlockEntity) (Object) this;
        PressWork.Outcome o = PressWork.outcome(press, input.stack, simulate);
        if (o == null) return;
        cir.setReturnValue(o.pressed());
        if (simulate || !o.pressed()) return;
        press.pressingBehaviour.particleItems.add(input.stack.copy());
        outputList.addAll(o.made());
        input.stack.setCount(1);   // the whole stack went in: BeltPressingCallbacks replaces a one-item stack whole
        if (!o.made().isEmpty()) press.onItemPressed(o.made().get(0));
    }
}
