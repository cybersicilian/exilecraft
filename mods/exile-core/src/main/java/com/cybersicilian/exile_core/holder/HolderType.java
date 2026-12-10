package com.cybersicilian.exile_core.holder;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * One kind of holder, from data (docs/holders.md): {@code data/<ns>/exile_core/holder/<path>.json}, named like the
 * holder item it describes ({@code exile_genomics:seed_packet} is {@code data/exile_genomics/exile_core/holder/seed_packet.json}).
 * A datapack registry synced to clients, so names, tooltips and the fill bar read the same capacity the server keeps.
 *
 * @param takes          what it holds: an item tag
 * @param key            what makes one kind ({@link KindKeys}): {@code item} unless said
 * @param capacityStacks how many full stacks of its kind it holds
 * @param capacity       how many things it holds, whatever they stack to, in place of {@code capacityStacks} when
 *                       above 0 (a bandolier holds eight flasks, and flasks don't stack)
 * @param foldAt         how many loose stacks of one kind in your inventory fold into a new holder; 0 never folds
 *                       (the holder is then made, and filled by clicks or pickup)
 * @param pickup         whether things you pick up go into a holder of their kind
 * @param use            whether using the holder uses its selected item (plant, drink, release, read)
 */
public record HolderType(TagKey<Item> takes, String key, int capacityStacks, int capacity, int foldAt, boolean pickup, boolean use) {
    public static final ResourceKey<Registry<HolderType>> REGISTRY =
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath("exile_core", "holder"));

    public static final Codec<HolderType> CODEC = RecordCodecBuilder.create(i -> i.group(
            TagKey.hashedCodec(Registries.ITEM).fieldOf("takes").forGetter(HolderType::takes),
            Codec.STRING.optionalFieldOf("key", "item").forGetter(HolderType::key),
            Codec.intRange(1, 64).optionalFieldOf("capacity_stacks", 4).forGetter(HolderType::capacityStacks),
            Codec.intRange(0, 4096).optionalFieldOf("capacity", 0).forGetter(HolderType::capacity),
            Codec.intRange(0, 64).optionalFieldOf("fold_at", 2).forGetter(HolderType::foldAt),
            Codec.BOOL.optionalFieldOf("pickup", true).forGetter(HolderType::pickup),
            Codec.BOOL.optionalFieldOf("use", true).forGetter(HolderType::use)
    ).apply(i, HolderType::new));

    /** How many things like {@code stack} it holds. */
    public int capacityFor(ItemStack stack) {
        return capacity > 0 ? capacity : capacityStacks * stack.getMaxStackSize();
    }

    /** The kind of {@code stack} for this holder: empty when it isn't something this holder takes. */
    public String kindOf(ItemStack stack) {
        if (stack.isEmpty() || !stack.is(takes) || stack.getItem() instanceof HolderItem) return "";
        return KindKeys.of(key, stack);
    }

    /** The type of {@code holder}'s item, from the level's registries. */
    public static Optional<HolderType> of(RegistryAccess access, Item holder) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(holder);
        return access.registry(REGISTRY).flatMap(r -> Optional.ofNullable(r.get(id)));
    }
}
