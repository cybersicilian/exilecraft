package com.cybersicilian.exile_core.hunt;

import com.cybersicilian.exile.rules.hunt.NearestColour;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

/**
 * A species' hunt banner, generated from its data rather than drawn per mob: a vanilla banner whose field is the
 * dye nearest its spawn egg's background colour, charged with the hunt trophy pattern in the dye nearest the egg's
 * spots, and named for the species. A vanilla banner hangs on walls, flies from Banner Flags' poles and goes on
 * Bedspreads' beds with no code of ours. A species with no egg gets grey and black.
 */
public final class HuntBanners {
    private HuntBanners() {}

    private static final int NO_EGG_FIELD = 0x9D9D97;
    private static final int NO_EGG_CHARGE = 0x1D1D21;

    public static ItemStack banner(RegistryAccess access, EntityType<?> type) {
        SpawnEggItem egg = SpawnEggItem.byId(type);
        DyeColor field = dye(egg == null ? NO_EGG_FIELD : egg.getColor(0), -1);
        DyeColor charge = dye(egg == null ? NO_EGG_CHARGE : egg.getColor(1), field.getId());
        ItemStack stack = new ItemStack(BannerBlock.byColor(field).asItem());
        stack.set(DataComponents.BANNER_PATTERNS, new BannerPatternLayers.Builder()
                .addIfRegistered(access.lookupOrThrow(Registries.BANNER_PATTERN), HuntTrophies.PATTERN, charge).build());
        stack.set(DataComponents.ITEM_NAME, Component.translatable("item.exile_core.hunt_banner", type.getDescription()));
        return stack;
    }

    /**
     * A species' spawn-egg colour, 0xAARRGGBB: {@code layer} 0 the background, 1 the spots; grey and black for a species
     * with no egg. Pelts and rugs are tinted with it, as the banner's dyes are picked from it.
     */
    public static int eggColour(EntityType<?> type, int layer) {
        SpawnEggItem egg = SpawnEggItem.byId(type);
        int rgb = egg != null ? egg.getColor(layer) : layer == 0 ? NO_EGG_FIELD : NO_EGG_CHARGE;
        return 0xFF000000 | rgb;
    }

    /** The dye nearest an RGB colour, never the one with id {@code skip} (so the charge stands out from the field). */
    static DyeColor dye(int rgb, int skip) {
        DyeColor[] dyes = DyeColor.values();
        int[] palette = new int[dyes.length];
        for (DyeColor d : dyes) palette[d.getId()] = d.getTextureDiffuseColor() & 0xFFFFFF;
        return DyeColor.byId(NearestColour.nearest(rgb & 0xFFFFFF, palette, skip));
    }
}
