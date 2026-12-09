package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.character.Garment;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.vanity.CloakItem;
import com.cybersicilian.exile_core.vanity.Clothes;
import com.cybersicilian.exile_core.vanity.ClothesItem;
import com.cybersicilian.exile_core.vanity.Vanity;
import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.StreamSupport;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

/**
 * What a new character may wear in its vanity places (docs/characters.md, The Clothes page): the items of
 * {@code exile_core:starting_clothes/<place>}, in any plain dye where they take one, and a cloak's designs, the banner
 * patterns of {@code exile_core:starting_designs}. Both sides read the same tags, so what the sheet offers is what is given.
 */
public final class Wardrobe {
    public static final TagKey<BannerPattern> DESIGNS =
            TagKey.create(Registries.BANNER_PATTERN, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "starting_designs"));

    private Wardrobe() {}

    /** A place's id on a sheet ({@link Garment#PLACES}). */
    public static String id(Place place) { return place.name().toLowerCase(Locale.ROOT); }

    private static TagKey<Item> tag(Place place) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "starting_clothes/" + id(place)));
    }

    /** The items a place may start with, in their tag's order. */
    public static List<Item> choices(Place place) {
        return StreamSupport.stream(BuiltInRegistries.ITEM.getTagOrEmpty(tag(place)).spliterator(), false).map(Holder::value).toList();
    }

    /** The designs a cloak may start with. */
    public static List<Holder<BannerPattern>> designs(HolderLookup.Provider registries) {
        return registries.lookupOrThrow(Registries.BANNER_PATTERN).get(DESIGNS).map(s -> s.stream().toList()).orElse(List.of());
    }

    /** Whether an item takes a plain dye. */
    public static boolean dyeable(Item item) { return item instanceof CloakItem || item instanceof ClothesItem c && c.piece().cloth(); }

    /** A garment as the item worn, or empty when that place can't start with it. */
    public static Optional<ItemStack> stack(Place place, Garment g, HolderLookup.Provider registries) {
        ResourceLocation id = g.isNone() ? null : ResourceLocation.tryParse(g.item());
        Item item = id == null ? null : BuiltInRegistries.ITEM.get(id);
        if (item == null || !new ItemStack(item).is(tag(place))) return Optional.empty();
        ItemStack out = new ItemStack(item);
        DyeColor colour = DyeColor.byName(g.colour(), null);
        if (colour != null && dyeable(item)) out.set(DataComponents.BASE_COLOR, colour);
        DyeColor second = DyeColor.byName(g.second(), null);
        if (second != null && item instanceof ClothesItem c && c.piece().second()) out.set(Clothes.SECOND_COLOUR.get(), second);
        if (item instanceof CloakItem) design(g, registries).ifPresent(d -> out.set(DataComponents.BANNER_PATTERNS,
                new BannerPatternLayers.Builder().add(d, contrast(CloakItem.color(out))).build()));
        if (item instanceof CloakItem) cut(g).ifPresent(c -> out.set(CloakItem.CUT.get(), c));
        return Optional.of(out);
    }

    /** A cloak garment's cut ({@link CloakItem.Cut} by name, #2151); empty for the plain cape or a name no cut has. */
    public static Optional<CloakItem.Cut> cut(Garment g) {
        return Arrays.stream(CloakItem.Cut.values()).filter(c -> c != CloakItem.Cut.CAPE && c.getSerializedName().equals(g.cut())).findFirst();
    }

    private static Optional<Holder<BannerPattern>> design(Garment g, HolderLookup.Provider registries) {
        ResourceLocation id = g.design().isEmpty() ? null : ResourceLocation.tryParse(g.design());
        if (id == null) return Optional.empty();
        return registries.lookupOrThrow(Registries.BANNER_PATTERN).get(ResourceKey.create(Registries.BANNER_PATTERN, id))
                .filter(d -> d.is(DESIGNS)).map(d -> d);
    }

    /** The colour a design is in on a cloak of {@code ground}: black on the light dyes, white on the dark. */
    public static DyeColor contrast(DyeColor ground) {
        int rgb = ground.getTextureDiffuseColor();
        return (rgb >> 16 & 0xFF) * 3 + (rgb >> 8 & 0xFF) * 6 + (rgb & 0xFF) > 1400 ? DyeColor.BLACK : DyeColor.WHITE;
    }

    /** The stacks a sheet's clothes come to, by place: those that can't be started with left out. */
    public static Map<Place, ItemStack> stacks(Map<String, Garment> clothes, HolderLookup.Provider registries) {
        Map<Place, ItemStack> out = new EnumMap<>(Place.class);
        for (Place place : Place.values()) {
            stack(place, clothes.getOrDefault(id(place), Garment.NONE), registries).ifPresent(s -> out.put(place, s));
        }
        return out;
    }

    /** Puts a sheet's clothes in the newborn's empty vanity places. */
    static void dress(ServerPlayer p, Map<String, Garment> clothes) {
        stacks(clothes, p.registryAccess()).forEach((place, stack) -> {
            if (p.getData(Vanity.ITEMS.get()).get(place).isEmpty() && Vanity.fits(place, stack, p)) Vanity.wear(p, place, stack);
        });
    }
}
