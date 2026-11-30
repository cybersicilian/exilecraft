package com.cybersicilian.exile_core.accessory;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * What a combined accessory holds (design: Accessories, Combining): the combination it is and the plain accessories
 * joined into it, each a full stack with its own affixes, gems and wear. The stack carrying this is the host, the first
 * part of its combination; it keeps its own item, look and affixes. Parts are always plain (a combination of
 * combinations holds the accessories they were made from), so its parts are worn flat.
 *
 * <p>Immutable: {@link #parts} is a copy, and {@code equals} compares stacks by item, count and components, as data
 * components must for stacking and change checks.
 */
public final class Fused {
    public static final Codec<Fused> CODEC = RecordCodecBuilder.create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("combo").forGetter(Fused::combo),
            ItemStack.CODEC.listOf().fieldOf("parts").forGetter(Fused::parts)
    ).apply(i, Fused::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, Fused> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, Fused::combo, ItemStack.LIST_STREAM_CODEC, Fused::parts, Fused::new);

    private final ResourceLocation combo;
    private final List<ItemStack> parts;

    public Fused(ResourceLocation combo, List<ItemStack> parts) {
        this.combo = combo;
        List<ItemStack> copy = new ArrayList<>(parts.size());
        for (ItemStack p : parts) if (!p.isEmpty()) copy.add(p.copy());
        this.parts = List.copyOf(copy);
    }

    public ResourceLocation combo() { return combo; }

    /** The joined accessories (not the host); copies, so changing one changes nothing. */
    public List<ItemStack> parts() {
        return parts.stream().map(ItemStack::copy).toList();
    }

    public Fused withParts(List<ItemStack> next) { return new Fused(combo, next); }

    /** The name a combination gives its result: {@code combo.<namespace>.<path, slashes as dots>}. */
    public static Component name(ResourceLocation combo) {
        return Component.translatable("combo." + combo.getNamespace() + "." + combo.getPath().replace('/', '.'));
    }

    /** What a stack counts as in a combination: the combination it is, or else its item's id. */
    public static ResourceLocation identity(ItemStack stack) {
        Fused f = stack.get(AccessoryRegistry.FUSED.get());
        return f != null ? f.combo() : BuiltInRegistries.ITEM.getKey(stack.getItem());
    }

    /** The parts a stack brings to a combination: none for a plain accessory, else what it holds. */
    public static List<ItemStack> partsOf(ItemStack stack) {
        Fused f = stack.get(AccessoryRegistry.FUSED.get());
        return f == null ? List.of() : f.parts();
    }

    /** One of the stack as a plain accessory: what a combination left on it (its parts and its name) taken off. */
    public static ItemStack plain(ItemStack stack) {
        ItemStack out = stack.copyWithCount(1);
        if (out.remove(AccessoryRegistry.FUSED.get()) != null) out.remove(DataComponents.ITEM_NAME);
        return out;
    }

    @Override
    public boolean equals(Object o) {
        return this == o || o instanceof Fused f && combo.equals(f.combo) && ItemStack.listMatches(parts, f.parts);
    }

    @Override
    public int hashCode() {
        return Objects.hash(combo, ItemStack.hashStackList(parts));
    }

    @Override
    public String toString() {
        return "Fused[" + combo + ", " + parts + "]";
    }
}
