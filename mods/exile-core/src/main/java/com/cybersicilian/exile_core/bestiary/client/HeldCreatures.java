package com.cybersicilian.exile_core.bestiary.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * What creature an item holds in its data: a Supplementaries jar or cage with a caught mob (#1404). The component is read
 * by its id and its own codec, so Core needs no compile-time tie to the mod: the encoded data is walked for {@code id}
 * strings, the held entity's own first (an entity's saved data names its type), then anything inside it, such as the
 * filled bucket a jar of fish was made from. Client only (tooltips).
 */
final class HeldCreatures {
    /** Item components that hold a creature. */
    private static final List<ResourceLocation> HOLDERS = List.of(
            ResourceLocation.fromNamespaceAndPath("supplementaries", "mob_holder_content"));

    private HeldCreatures() {}

    /** The ids (entity types, or items such as a filled bucket) named in the stack's creature-holding data, in order. */
    static List<String> ids(ItemStack stack) {
        List<String> out = new ArrayList<>();
        for (ResourceLocation id : HOLDERS) {
            DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(id);
            if (type != null && stack.has(type)) encode(type, stack).ifPresent(tag -> collect(tag, out));
        }
        return out;
    }

    private static <T> Optional<Tag> encode(DataComponentType<T> type, ItemStack stack) {
        T value = stack.get(type);
        Codec<T> codec = type.codec();
        if (value == null || codec == null) return Optional.empty();
        Minecraft mc = Minecraft.getInstance();
        DynamicOps<Tag> ops = mc.level == null ? NbtOps.INSTANCE : RegistryOps.create(NbtOps.INSTANCE, mc.level.registryAccess());
        return codec.encodeStart(ops, value).resultOrPartial(err -> { });
    }

    private static void collect(Tag tag, List<String> out) {
        if (tag instanceof CompoundTag c) {
            if (c.contains("id", Tag.TAG_STRING)) out.add(c.getString("id"));
            for (String key : c.getAllKeys()) {
                Tag child = c.get(key);
                if (child != null) collect(child, out);
            }
        } else if (tag instanceof ListTag list) {
            for (Tag child : list) collect(child, out);
        }
    }
}
