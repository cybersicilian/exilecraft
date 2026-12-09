package com.cybersicilian.exile_core.holder;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;

/**
 * What "one kind" means for a holder (docs/holders.md), named in its data ({@code "key"}). A key turns an item into a
 * string; a holder takes only items whose key matches its own, and an empty string means "not this holder's kind".
 * Built in:
 * <ul>
 *   <li>{@code item}: the item id (seeds, fish, gems). The default.</li>
 *   <li>{@code potion}: a potion-contents item's base potion, else its first custom effect (brews by family).</li>
 *   <li>{@code brew}: an alchemy brew's kind, base and effects, whatever their grade (one family of brews).</li>
 *   <li>{@code critter}: a netted critter's creature, else the item (bottled butterflies are one item a species).</li>
 *   <li>{@code specimen}: a gem's gem id (all gems are one item, {@code apotheosis:gem}), else the item.</li>
 *   <li>{@code book_author}: a written book's author: a letter's sender.</li>
 *   <li>{@code component:<id>}: the value of any data component, as text.</li>
 * </ul>
 * Other mods add their own with {@link #register} (Genomics' {@code bee_species}).
 */
public final class KindKeys {
    private static final Map<String, Function<ItemStack, String>> KEYS = new ConcurrentHashMap<>();

    static {
        register("item", s -> BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
        register("potion", KindKeys::potion);
        register("brew", KindKeys::brew);
        register("critter", KindKeys::critter);
        register("specimen", KindKeys::specimen);
        register("book_author", KindKeys::bookAuthor);
    }

    private KindKeys() {}

    public static void register(String name, Function<ItemStack, String> key) {
        KEYS.put(name, key);
    }

    /** The key of {@code stack} under {@code name}; empty when the stack has no such kind or the key is unknown. */
    public static String of(String name, ItemStack stack) {
        if (stack.isEmpty()) return "";
        if (name.startsWith("component:")) return component(name.substring("component:".length()), stack);
        Function<ItemStack, String> k = KEYS.get(name);
        String out = k == null ? "" : k.apply(stack);
        return out == null ? "" : out;
    }

    static String potion(ItemStack s) {
        PotionContents p = s.get(DataComponents.POTION_CONTENTS);
        if (p == null) return "";
        if (p.potion().isPresent()) return p.potion().get().getRegisteredName();
        return p.customEffects().isEmpty() ? "" : p.customEffects().getFirst().getEffect().getRegisteredName();
    }

    static String brew(ItemStack s) {
        com.cybersicilian.exile_core.alchemy.AlchemyComponents.Brew b = s.get(com.cybersicilian.exile_core.alchemy.AlchemyRegistry.BREW.get());
        if (b == null) return "";
        java.util.List<String> ids = new java.util.ArrayList<>();
        for (com.cybersicilian.exile_core.alchemy.AlchemyComponents.BrewEffect e : b.effects()) ids.add(e.id());
        java.util.Collections.sort(ids);
        return b.kind() + "/" + b.map() + "/" + String.join("+", ids);
    }

    static String critter(ItemStack s) {
        com.cybersicilian.exile_core.critters.NettedCritterItem.Netted n = s.get(com.cybersicilian.exile_core.critters.CritterNet.NETTED.get());
        if (n == null) return BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
        String id = n.entity().copyTag().getString("id");
        return id.isEmpty() ? "" : "critter:" + id;
    }

    static String specimen(ItemStack s) {
        String gem = component("apotheosis:gem", s);
        return gem.isEmpty() ? BuiltInRegistries.ITEM.getKey(s.getItem()).toString() : gem;
    }

    static String bookAuthor(ItemStack s) {
        net.minecraft.world.item.component.WrittenBookContent b = s.get(DataComponents.WRITTEN_BOOK_CONTENT);
        return b == null ? "" : "author:" + b.author();
    }

    static String component(String id, ItemStack s) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        DataComponentType<?> type = rl == null ? null : BuiltInRegistries.DATA_COMPONENT_TYPE.get(rl);
        if (type == null) return "";
        Object v = s.get(type);
        return v == null ? "" : BuiltInRegistries.ITEM.getKey(s.getItem()) + "#" + v;
    }
}
