package com.cybersicilian.exile.compat.mixin.filters;

import com.cybersicilian.exile.compat.filters.FilterMode;
import com.simibubi.create.content.logistics.filter.AttributeFilterMenu;
import com.simibubi.create.content.logistics.filter.FilterItem;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import com.simibubi.create.content.logistics.filter.FilterMenu;
import com.simibubi.create.foundation.recipe.ItemCopyingRecipe.SupportsItemCopying;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = {"com.simibubi.create.content.logistics.filter.ListFilterItem",
        "com.simibubi.create.content.logistics.filter.PackageFilterItem"}, remap = false)
public abstract class TieredFilterMixin implements SupportsItemCopying {
    // Create's copy recipe normally checks just one component. Never overwrite another tab's saved rules.
    @Override
    public boolean canCopyFromItem(ItemStack stack) {
        return FilterMode.of(stack).configured(stack);
    }

    @Override
    public boolean canCopyToItem(ItemStack stack) {
        return FilterMode.of(stack) == FilterMode.original(stack) && !FilterMode.ITEMS.configured(stack)
                && !FilterMode.TRAITS.configured(stack) && !FilterMode.ADDRESS.configured(stack);
    }

    @Inject(method = "createMenu", at = @At("HEAD"), cancellable = true)
    private void exile$editor(int id, Inventory inventory, Player player,
                              CallbackInfoReturnable<AbstractContainerMenu> result) {
        ItemStack stack = player.getMainHandItem();
        FilterMode mode = FilterMode.of(stack);
        if (mode == FilterMode.original(stack)) return;
        result.setReturnValue(mode == FilterMode.TRAITS ? AttributeFilterMenu.create(id, inventory, stack)
                : FilterMenu.create(id, inventory, stack));
    }

    @Inject(method = "makeStackWrapper", at = @At("HEAD"), cancellable = true)
    private void exile$match(ItemStack stack, CallbackInfoReturnable<FilterItemStack> result) {
        FilterMode mode = FilterMode.of(stack);
        if (mode != FilterMode.original(stack)) result.setReturnValue(mode.wrap(stack));
    }

    @Inject(method = "makeSummary", at = @At("HEAD"), cancellable = true)
    private void exile$summary(ItemStack stack, CallbackInfoReturnable<List<Component>> result) {
        FilterMode mode = FilterMode.of(stack);
        if (mode == FilterMode.original(stack)) return;
        ItemStack view = mode.view(stack);
        result.setReturnValue(((FilterItem) view.getItem()).makeSummary(view));
    }

    @Inject(method = "getFilterItems", at = @At("HEAD"), cancellable = true)
    private void exile$examples(ItemStack stack, CallbackInfoReturnable<ItemStack[]> result) {
        FilterMode mode = FilterMode.of(stack);
        if (mode == FilterMode.original(stack)) return;
        ItemStack view = mode.view(stack);
        result.setReturnValue(((FilterItem) view.getItem()).getFilterItems(view));
    }
}
