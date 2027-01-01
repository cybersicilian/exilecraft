package com.cybersicilian.exile_core.recipes;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

/** What one place on a recipe page takes or gives: any of its options, so many of it. */
public record Things(List<Thing> options, long amount) {
    public static final Things EMPTY = new Things(List.of(), 0);
    /** How long a place shows each of its options. */
    private static final long CYCLE_MS = 1000;

    public boolean isEmpty() { return options.isEmpty(); }

    /** Keep discovery requirements for planning and transfer. Browsing only excludes pack-hidden options. */
    public Things discovered() { return matching(Known::visible); }

    public Things displayed() { return matching(t -> !RecipeBook.hidden(t)); }

    private Things matching(java.util.function.Predicate<Thing> keep) {
        if (options.isEmpty()) return this;
        if (options.size() == 1) return keep.test(first()) ? this : EMPTY;
        List<Thing> visible = options.stream().filter(keep).toList();
        if (visible.size() == options.size()) return this;
        return visible.isEmpty() ? EMPTY : new Things(visible, amount);
    }

    /** The option showing now; held still while Shift is down. */
    public Thing shown() {
        if (options.isEmpty()) return null;
        if (!Screen.hasShiftDown()) still = Util.getMillis() / CYCLE_MS;
        return options.get((int) (still % options.size()));
    }

    private static long still;

    public Thing first() { return options.isEmpty() ? null : options.get(0); }

    /** Whether one of the options is the thing. */
    public boolean takes(Thing t) { return options.stream().anyMatch(o -> o.key().equals(t.key())); }

    // ---- making them -------------------------------------------------------------------------------------------

    public static Things of(Thing t) { return new Things(List.of(t), t.amount()); }

    public static Things of(ItemStack stack) { return stack.isEmpty() ? EMPTY : of(ItemThing.of(stack)); }

    public static Things of(ItemLike item) { return of(item, 1); }

    public static Things of(ItemLike item, long amount) {
        return item.asItem() == Items.AIR ? EMPTY : of(ItemThing.of(new ItemStack(item)).times(amount));
    }

    public static Things of(Fluid fluid, long amount) { return of(FluidThing.of(new FluidStack(fluid, 1)).times(amount)); }

    public static Things of(TagKey<Item> tag) { return of(tag, 1); }

    public static Things of(TagKey<Item> tag, long amount) {
        List<Thing> out = new ArrayList<>();
        for (Holder<Item> h : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) {
            if (h.value() != Items.AIR) out.add(ItemThing.of(new ItemStack(h)).times(amount));
        }
        return out.isEmpty() ? EMPTY : new Things(List.copyOf(out), amount);
    }

    public static Things ofFluid(TagKey<Fluid> tag, long amount) {
        List<Thing> out = new ArrayList<>();
        for (Holder<Fluid> h : BuiltInRegistries.FLUID.getTagOrEmpty(tag)) {
            if (h.value().isSource(h.value().defaultFluidState())) out.add(new FluidThing(new FluidStack(h, 1), amount));
        }
        return out.isEmpty() ? EMPTY : new Things(List.copyOf(out), amount);
    }

    public static Things of(Ingredient in) {
        List<Thing> out = Arrays.stream(in.getItems()).filter(s -> !s.isEmpty()).map(s -> (Thing) ItemThing.of(s)).toList();
        return out.isEmpty() ? EMPTY : new Things(out, out.get(0).amount());
    }

    /** Any of any of them, each thing once. */
    public static Things any(List<Things> parts) {
        Map<String, Thing> out = new LinkedHashMap<>();
        parts.forEach(p -> p.options.forEach(t -> out.putIfAbsent(t.key(), t)));
        return out.isEmpty() ? EMPTY : new Things(List.copyOf(out.values()), out.values().iterator().next().amount());
    }

    /** An item id or {@code #tag}, as the pack's tables write them; empty when the item is missing. */
    public static Things key(String key, long amount) {
        ResourceLocation id = ResourceLocation.tryParse(key.startsWith("#") ? key.substring(1) : key);
        if (id == null) return EMPTY;
        if (key.startsWith("#")) return of(TagKey.create(Registries.ITEM, id), amount);
        return BuiltInRegistries.ITEM.getOptional(id).map(i -> of(i, amount)).orElse(EMPTY);
    }

    /** Any of a list of ids and tags. */
    public static Things anyOf(List<String> keys) { return any(keys.stream().map(k -> key(k, 1)).toList()); }

    /** The items of the blocks in a block tag. */
    public static Things blocks(TagKey<Block> tag) {
        List<Things> out = new ArrayList<>();
        for (Holder<Block> h : BuiltInRegistries.BLOCK.getTagOrEmpty(tag)) out.add(of(h.value()));
        return any(out);
    }

    /** An item by id, or a stand-in when it is missing (a mod that is not installed). */
    public static Things item(ResourceLocation id, ItemLike fallback) { return of(BuiltInRegistries.ITEM.getOptional(id).orElse(fallback.asItem())); }
}
