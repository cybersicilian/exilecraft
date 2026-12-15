package com.hbm.ntm.rbmk;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.cycle.CycleRegistry;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * What the outgasser column irradiates (upstream {@code OutgasserRecipes}, trimmed to plan § 2.1): lithium into tritium,
 * bismuth into polonium, and (slice 4, #2526) neptunium-237 from PUREX into plutonium-238 for RTG pellets, one item per
 * batch. Inputs are item tags ({@code hbm:outgasser/lithium},
 * {@code hbm:outgasser/bismuth}), which name ChemLib's elements as optional entries; polonium is ChemLib's own
 * ({@code chemlib:polonium_ingot}, one item per element), so without ChemLib bismuth irradiates to nothing and is refused.
 */
public final class Outgassing {
    /** One irradiation: what it takes and what it gives. */
    public record Recipe(TagKey<Item> input, Supplier<ItemStack> output) {}

    public static final TagKey<Item> LITHIUM = TagKey.create(Registries.ITEM, HbmNtm.id("outgasser/lithium"));
    public static final TagKey<Item> BISMUTH = TagKey.create(Registries.ITEM, HbmNtm.id("outgasser/bismuth"));
    public static final TagKey<Item> NEPTUNIUM = TagKey.create(Registries.ITEM, HbmNtm.id("outgasser/neptunium"));
    private static final ResourceLocation POLONIUM = ResourceLocation.fromNamespaceAndPath("chemlib", "polonium_ingot");

    public static final List<Recipe> RECIPES = List.of(
            new Recipe(LITHIUM, () -> new ItemStack(RbmkRegistry.TRITIUM_CELL.get())),
            new Recipe(BISMUTH, () -> {
                Item polonium = BuiltInRegistries.ITEM.get(POLONIUM);
                return polonium == Items.AIR ? ItemStack.EMPTY : new ItemStack(polonium);
            }),
            new Recipe(NEPTUNIUM, () -> new ItemStack(CycleRegistry.PLUTONIUM_238.get())));

    private Outgassing() {}

    /** What one unit of {@code input} irradiates into; empty when the outgasser doesn't take it. */
    public static ItemStack result(ItemStack input) {
        if (input.isEmpty()) return ItemStack.EMPTY;
        for (Recipe r : RECIPES) if (input.is(r.input())) return r.output().get();
        return ItemStack.EMPTY;
    }
}
