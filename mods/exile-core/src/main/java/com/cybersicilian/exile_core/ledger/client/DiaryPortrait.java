package com.cybersicilian.exile_core.ledger.client;

import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/** Decode a saved face once per displayed resident. Resolve its skin again as the look kit loads or reloads. */
public final class DiaryPortrait {
    private DiaryPortrait() {}
    private static Function<CompoundTag, Supplier<ResourceLocation>> reader = tag -> null;

    public static void register(Function<CompoundTag, Supplier<ResourceLocation>> decoder) {
        reader = decoder;
    }

    static Supplier<ResourceLocation> read(CompoundTag tag) {
        return tag == null ? null : reader.apply(tag);
    }
}
