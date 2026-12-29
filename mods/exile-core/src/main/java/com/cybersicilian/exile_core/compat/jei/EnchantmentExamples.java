package com.cybersicilian.exile_core.compat.jei;

import com.cybersicilian.exile_core.recipes.ItemThing;
import com.cybersicilian.exile_core.recipes.Known;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Only a Ledger layout projects discoveries. JEI needs the complete list when it indexes item uses. */
public final class EnchantmentExamples {
    static final ResourceLocation KIND = ResourceLocation.fromNamespaceAndPath("uei", "ench_info");
    private static final ThreadLocal<Boolean> PROJECT = new ThreadLocal<>();

    private EnchantmentExamples() {}

    static <T> T layout(Supplier<T> build) {
        if (!Known.on() || PROJECT.get() != null) return build.get();
        PROJECT.set(true);
        try {
            return build.get();
        } finally {
            PROJECT.remove();
        }
    }

    public static List<ItemStack> visible(List<ItemStack> examples) {
        if (PROJECT.get() == null) return examples;
        return examples.stream().filter(s -> !s.isEmpty() && Known.visible(ItemThing.of(s))).toList();
    }
}
