package com.cybersicilian.exile.compat.mixin.filters;

import com.cybersicilian.exile.compat.filters.ItemRules;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Pseudo
@Mixin(targets = "net.p3pp3rf1y.sophisticatedbackpacks.upgrades.refill.RefillUpgradeWrapper", remap = false)
public abstract class RefillRulesMixin {
    // The refill upgrade reads its samples directly instead of using FilterLogic.matchesFilter.
    // Resolve before its empty check. It still owns target slots, missing counts, simulation and transfer.
    @ModifyVariable(method = "lambda$refillItemFor$2", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private ItemStack exile$refill(ItemStack sample) {
        if (!ItemRules.configured(sample)) return sample;
        IItemHandler source = ((UpgradeStorageAccessMixin) this).exile$storage().getInventoryForUpgradeProcessing();
        FilterItemStack rule = ItemRules.compile(sample);
        Level level = ItemRules.context();
        for (int i = 0; i < source.getSlots(); i++) {
            ItemStack stack = source.getStackInSlot(i);
            if (!stack.isEmpty() && !ItemStack.isSameItemSameComponents(sample, stack) && rule.test(level, stack))
                return stack.copyWithCount(1);
        }
        return ItemStack.EMPTY;
    }
}
