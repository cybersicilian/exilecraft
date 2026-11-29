package com.cybersicilian.exile_core.combat;

import java.util.List;
import java.util.OptionalInt;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import net.minecraft.world.item.ItemStack;

/**
 * The level a weapon asks of its wielder (design bible: Combat skills). Other mods whose tools are one item with
 * materials (Exile Tinkers) register a source that reads the stack; sources win over the data table
 * ({@code data/<ns>/exile/wield/*.json}, see {@link WieldTable}). No level means no requirement.
 */
public final class WieldLevels {
    private static final List<Function<ItemStack, OptionalInt>> SOURCES = new CopyOnWriteArrayList<>();

    private WieldLevels() {}

    /** Registers a source: the required level for a stack, or empty when it has no opinion. Earlier sources win. */
    public static void addSource(Function<ItemStack, OptionalInt> source) { SOURCES.add(source); }

    public static int required(ItemStack stack) {
        for (Function<ItemStack, OptionalInt> source : SOURCES) {
            OptionalInt level = source.apply(stack);
            if (level.isPresent()) return level.getAsInt();
        }
        return WieldTable.INSTANCE.level(stack);
    }
}
