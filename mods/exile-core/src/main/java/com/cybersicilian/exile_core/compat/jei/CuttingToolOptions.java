package com.cybersicilian.exile_core.compat.jei;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.Nullable;

/** Shares the default-stack tool probes only while Farmer's Delight registers recipes with JEI (#2905). */
public final class CuttingToolOptions {
    private static final ThreadLocal<Map<ItemAbility, List<ItemStack>>> ACTIVE = new ThreadLocal<>();

    private CuttingToolOptions() {}

    public static void duringRegistration(Runnable register) {
        var previous = ACTIVE.get();
        ACTIVE.set(new HashMap<>());
        try {
            register.run();
        } finally {
            if (previous == null) ACTIVE.remove();
            else ACTIVE.set(previous);
        }
    }

    @Nullable
    public static Stream<ItemStack> get(ItemAbility ability) {
        var options = ACTIVE.get();
        if (options == null) return null;
        return options.computeIfAbsent(ability, key -> BuiltInRegistries.ITEM.stream()
                .map(ItemStack::new).filter(stack -> stack.canPerformAction(key)).toList()).stream().map(ItemStack::copy);
    }
}
