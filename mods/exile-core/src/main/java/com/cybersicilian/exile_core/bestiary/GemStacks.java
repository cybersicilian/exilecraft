package com.cybersicilian.exile_core.bestiary;

import java.util.Optional;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Apotheosis cuts every gem as one item, {@code apotheosis:gem}, whose component of the same name says which. Read and
 * written through that component's own codec, so nothing here needs Apotheosis at compile time.
 */
public final class GemStacks {
    public static final String APOTHEOSIS = "apotheosis";
    private static final ResourceLocation GEM = ResourceLocation.fromNamespaceAndPath(APOTHEOSIS, "gem");

    private GemStacks() {}

    /** Which gem a stack is cut as; empty for anything else. */
    public static Optional<String> gem(ItemStack stack) {
        if (!GEM.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) return Optional.empty();
        return BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(GEM).flatMap(type -> read(stack, type));
    }

    private static <T> Optional<String> read(ItemStack stack, DataComponentType<T> type) {
        T value = stack.get(type);
        if (value == null || type.codec() == null) return Optional.empty();
        return type.codec().encodeStart(NbtOps.INSTANCE, value).result().map(Tag::getAsString);
    }

    /** A cut gem; empty when the game has none. */
    public static ItemStack stack(String gem) {
        ItemStack out = BuiltInRegistries.ITEM.getOptional(GEM).map(ItemStack::new).orElse(ItemStack.EMPTY);
        if (!out.isEmpty()) BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(GEM).ifPresent(type -> write(out, type, gem));
        return out;
    }

    private static <T> void write(ItemStack stack, DataComponentType<T> type, String gem) {
        if (type.codec() != null) type.codec().parse(NbtOps.INSTANCE, StringTag.valueOf(gem)).result().ifPresent(v -> stack.set(type, v));
    }
}
