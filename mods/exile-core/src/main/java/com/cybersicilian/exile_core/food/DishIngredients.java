package com.cybersicilian.exile_core.food;

import java.util.Collection;
import java.util.List;
import java.util.TreeSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/** Record distinct item ids, never copies of potentially nested stacks. Equal batches can stack. */
public final class DishIngredients {
    private DishIngredients() {}
    private static final String KEY = "exile_ingredients";

    public static ListTag collect(Collection<ItemStack> used) {
        var ids = new TreeSet<String>();
        for (var in : used) {
            if (in.isEmpty() || in.is(Items.BOWL) || in.is(Items.GLASS_BOTTLE) || in.is(Items.BUCKET)) continue;
            ids.add(BuiltInRegistries.ITEM.getKey(in.getItem()).toString());
        }
        var result = new ListTag();
        for (String id : ids) result.add(StringTag.valueOf(id));
        return result;
    }

    public static void record(ItemStack dish, ListTag ids) {
        if (dish.isEmpty() || ids.isEmpty()) return;
        CustomData.update(DataComponents.CUSTOM_DATA, dish, t -> t.put(KEY,ids.copy()));
    }

    public static void record(ItemStack dish, Collection<ItemStack> used) {
        record(dish,collect(used));
    }

    private static ListTag recipe(ItemStack dish) {
        return dish.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getList(KEY,8);
    }

    /** A pot compares the incoming recipe output with its finished meal before addition. */
    public static ItemStack withoutRecipe(ItemStack dish) {
        var custom = dish.get(DataComponents.CUSTOM_DATA);
        if (custom == null || !custom.contains(KEY)) return dish;
        ItemStack copy = dish.copy();
        CustomData.update(DataComponents.CUSTOM_DATA,copy,t -> t.remove(KEY));
        return copy;
    }

    /** A shared pot can hold several additions of the same dish with different vegetables. */
    public static void pool(ItemStack dish, ListTag added) {
        var ids = recipe(dish);
        for (var id : added) if (!ids.contains(id)) ids.add(id.copy());
        record(dish,ids);
    }

    /** Old stacks have no history. Name a unique fixed recipe or explicitly label alternatives. */
    private static boolean legacy(ServerPlayer player, ItemStack dish) {
        var candidates = new java.util.LinkedHashSet<ListTag>();
        boolean options = false;
        for (var entry : player.serverLevel().getRecipeManager().getRecipes()) {
            var r = entry.value();
            if (r.isSpecial() || !ItemStack.isSameItem(r.getResultItem(player.registryAccess()),dish)) continue;
            var items = new java.util.ArrayList<ItemStack>();
            for (var ingredient : r.getIngredients()) {
                var group = ingredient.getItems();
                if (group.length>1) options = true;
                java.util.Collections.addAll(items,group);
            }
            var ids = collect(items);
            if (!ids.isEmpty()) candidates.add(ids);
        }
        if (candidates.isEmpty()) {
            player.sendSystemMessage(dish.getHoverName().copy().append(" · Ingredients unknown"));
            return false;
        }
        var ids = new ListTag();
        for (var candidate : candidates)
            for (var id : candidate) if (!ids.contains(id)) ids.add(id);
        return name(player,dish,ids,options || candidates.size()!=1 ? " · Possible ingredients · " : " · Recipe · ");
    }

    public static boolean taste(ServerPlayer player, ItemStack dish) {
        var ids = recipe(dish);
        if (ids.isEmpty()) return legacy(player,dish);
        return name(player,dish,ids," · ");
    }

    private static boolean name(ServerPlayer player, ItemStack dish, ListTag ids, String caption) {
        var line = dish.getHoverName().copy().append(caption);
        boolean first = true;
        for (int i=0;i<ids.size();i++) {
            var key = ResourceLocation.tryParse(ids.getString(i));
            if (key == null) continue;
            if (!first) line.append(", ");
            first = false;
            line.append(BuiltInRegistries.ITEM.getOptional(key).map(item -> item.getDefaultInstance().getHoverName())
                    .orElseGet(() -> Component.literal(key.toString())));
        }
        if (!first) player.sendSystemMessage(line);
        return !first;
    }
}
