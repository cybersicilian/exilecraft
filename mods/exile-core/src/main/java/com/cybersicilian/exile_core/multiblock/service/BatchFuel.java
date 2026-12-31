package com.cybersicilian.exile_core.multiblock.service;

import com.google.gson.JsonObject;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** A plain item buys one operation. A prepared item buys several, one operation at a time. */
public record BatchFuel(ResourceLocation single, ResourceLocation prepared, int uses) {
    public BatchFuel {
        if (single == null || single.equals(prepared) || (prepared == null ? uses != 1 : uses < 2 || uses > 64))
            throw new IllegalArgumentException("Invalid fuel batch");
    }

    /** Old plans name only a fuel. Optional providers need not be installed in a standalone world. */
    public static BatchFuel read(JsonObject plan) {
        if (!plan.has("fuel") && !plan.has("batch")) return null;
        var single = ResourceLocation.parse(GsonHelper.getAsString(plan, "fuel"));
        if (!plan.has("batch")) return new BatchFuel(single, null, 1);
        var batch = GsonHelper.getAsJsonObject(plan, "batch");
        var count = batch.getAsJsonPrimitive("uses");
        if (count == null || !count.isNumber()) throw new IllegalArgumentException("Expected a numeric batch size");
        return new BatchFuel(single, ResourceLocation.parse(GsonHelper.getAsString(batch, "item")),
                count.getAsBigDecimal().intValueExact());
    }

    public Component label() {
        var base = BuiltInRegistries.ITEM.get(single).getDescription();
        if (prepared == null) return base;
        return BuiltInRegistries.ITEM.getOptional(prepared)
                .<Component>map(item -> item.getDescription().copy().append(" ×" + uses + " / ").append(base))
                .orElse(base);
    }

    private int operations(ResourceLocation item) {
        if (item == null) return 0;
        return item.equals(prepared) ? uses : item.equals(single) ? 1 : 0;
    }

    public boolean accepts(ItemStack stack) {
        return !stack.isEmpty() && stack.getComponentsPatch().isEmpty() && !stack.hasCraftingRemainingItem()
                && operations(BuiltInRegistries.ITEM.getKey(stack.getItem()))>0;
    }

    /** Look in slot order. Never turn a marked item or a container into fuel. */
    private ResourceLocation withdraw(IItemHandler stock) {
        if (stock == null) return null;
        for (int slot = 0; slot < stock.getSlots(); slot++) {
            var sample = stock.extractItem(slot, 1, true);
            if (!accepts(sample)) continue;
            var item = BuiltInRegistries.ITEM.getKey(sample.getItem());
            var taken = stock.extractItem(slot, 1, false);
            if (taken.isEmpty()) continue;
            return taken.getCount() == 1 && ItemStack.isSameItemSameComponents(sample, taken) ? item : null;
        }
        return null;
    }

    /** Controller-owned credit. Never transfer it between plans or refund it as an item. */
    public static final class Reserve {
        private ResourceLocation source;
        private int left;

        public int left() { return left; }

        public boolean pay(BatchFuel fuel, IItemHandler stock) {
            return spend(fuel, () -> fuel.withdraw(stock));
        }

        /** Called only when work is ready, including when a group contains multiple targets. */
        public boolean spend(BatchFuel fuel, Supplier<ResourceLocation> withdrawOne) {
            reconcile(fuel);
            if (left == 0) {
                source = withdrawOne.get();
                left = fuel.operations(source);
                if (left == 0) {
                    source = null;
                    return false;
                }
            }
            if (--left == 0) source = null;
            return true;
        }

        public boolean reconcile(BatchFuel fuel) {
            if (left == 0 || (fuel != null && fuel.operations(source) > left)) return false;
            source = null;
            left = 0;
            return true;
        }

        public void save(CompoundTag tag) {
            if (left > 0) {
                tag.putString("batch_item", source.toString());
                tag.putInt("batch_left", left);
            }
        }

        public void load(CompoundTag tag) {
            source = ResourceLocation.tryParse(tag.getString("batch_item"));
            left = tag.getInt("batch_left");
            if (source == null || left < 1 || left >= 64) {
                source = null;
                left = 0;
            }
        }
    }
}
