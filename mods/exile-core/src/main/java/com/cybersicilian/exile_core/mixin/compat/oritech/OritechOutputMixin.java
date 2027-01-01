package com.cybersicilian.exile_core.mixin.compat.oritech;

import com.cybersicilian.exile.rules.factory.MachineBoost;
import com.cybersicilian.exile_core.boost.MachineBoosts;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * An echo core doubles an Oritech machine's output (#1116): {@code getCraftingResults} gives twice each stack, and an
 * output slot counts as free only with room for the doubled stack, so a craft never overfills a slot. Only vanilla
 * types are named; applied with Oritech.
 */
@Pseudo
@Mixin(targets = "rearth.oritech.block.base.entity.MachineBlockEntity", remap = false)
abstract class OritechOutputMixin {
    @Inject(method = "getCraftingResults", at = @At("RETURN"), cancellable = true, require = 0)
    private void exile$echoResults(CallbackInfoReturnable<List<ItemStack>> cir) {
        if (sure((BlockEntity) (Object) this)) cir.setReturnValue(MachineBoosts.doubled(cir.getReturnValue()));
    }

    @Inject(method = "canAddToSlot(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void exile$echoRoom(ItemStack input, ItemStack slot, CallbackInfoReturnable<Boolean> cir) {
        if (com.cybersicilian.exile_core.matter.SpecimenMachines.sample(input)) {
            cir.setReturnValue(slot.isEmpty() || ItemStack.isSameItemSameComponents(input,slot)
                    && slot.getCount()+input.getCount()<=slot.getMaxStackSize());
            return;
        }
        if (slot.isEmpty() || !sure((BlockEntity) (Object) this)) return;
        int out = input.getCount() * (int) MachineBoost.ECHO_OUTPUT;
        cir.setReturnValue(slot.is(input.getItem()) && slot.getCount() + out <= slot.getMaxStackSize());
    }

    /** A sure extra output (an echo core, read as one upgrade reading, #2490 M2) doubles every craft. */
    private static boolean sure(BlockEntity be) {
        return com.cybersicilian.exile_core.multiblock.upgrade.MachineUpgrades.stats(be).yield() >= 1;
    }
}
