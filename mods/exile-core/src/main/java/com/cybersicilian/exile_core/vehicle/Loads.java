package com.cybersicilian.exile_core.vehicle;

import com.cybersicilian.exile_core.holder.HolderItem;
import com.cybersicilian.exile_core.holder.HolderLines;
import com.cybersicilian.exile_core.storage.PackedContents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.SoundType;

/**
 * What a load weighs, Eco's way: a vehicle carries so many slots and so much weight, and heavy goods fill it before
 * its slots do (Ian, 2026-12-04: "keep storage balanced like in eco and limited"). The unit is one stone block. A
 * placeable block weighs by what it is made of (metal 2, stone and earth 1, wood ½, wool, leaves and plants ⅒); any
 * other item weighs 1/16, or ¼ when heavy (ingots, raw ore). The {@code #exile_core:load/*} item tags override the
 * guess, and since tags reach the client, both sides weigh alike and the screen predicts what the server allows.
 * Mod-neutral: anything with a {@link Container} and a capacity can use it.
 */
public final class Loads {
    public static final TagKey<Item> HEAVY = tag("heavy");
    public static final TagKey<Item> LIGHT = tag("light");
    public static final TagKey<Item> FEATHER = tag("featherweight");

    static final float METAL = 2.0F;
    static final float STONE = 1.0F;
    static final float WOOD = 0.5F;
    static final float SOFT = 0.1F;
    static final float ITEM = 1.0F / 16.0F;
    static final float HEAVY_ITEM = 0.25F;
    /** Floor on any weight, so nothing fits without end. */
    static final float LEAST = 1.0F / 64.0F;

    private Loads() {}

    /** A normal stone load is 1 kg, matching the physics material scale. Use the same
     * subdivisions as the fit calculation, so a small item never displays as zero. */
    public static String mass(float weight) {
        return java.math.BigDecimal.valueOf(LoadArithmetic.units(weight))
                .divide(java.math.BigDecimal.valueOf(LoadArithmetic.UNITS)).stripTrailingZeros().toPlainString() + " kg";
    }

    /** The weight of one of this item. */
    public static float each(ItemStack stack) {
        if (stack.isEmpty()) return 0.0F;
        // Read only synced data. Querying external inventories here can disagree with the client menu.
        float weight = shell(stack);
        if (HolderItem.is(stack)) {
            for (HolderLines.Line line : HolderItem.lines(stack).lines()) {
                weight += each(line.item()) * line.count();
            }
            return weight;
        }
        ItemContainerContents contents = PackedContents.parcel(stack);
        if (contents == null) contents = stack.get(DataComponents.CONTAINER);
        if (contents != null) {
            for (ItemStack item : contents.nonEmptyItems()) weight += of(item);
        } else {
            BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
            if (bundle != null) for (ItemStack item : bundle.items()) weight += of(item);
        }
        return weight;
    }

    private static float shell(ItemStack stack) {
        if (!(stack.getItem() instanceof BlockItem block)) return stack.is(HEAVY) ? HEAVY_ITEM : ITEM;
        if (stack.is(HEAVY)) return METAL;
        if (stack.is(LIGHT)) return WOOD;
        if (stack.is(FEATHER)) return SOFT;
        return Math.max(LEAST, bySound(block.getBlock().defaultBlockState().getSoundType()));
    }

    /** The weight of the whole stack. */
    public static float of(ItemStack stack) {
        return each(stack) * stack.getCount();
    }

    /** The weight in the first {@code slots} slots of a container. */
    public static float of(Container hold, int slots) {
        float sum = 0.0F;
        for (int i = 0, n = Math.min(slots, hold.getContainerSize()); i < n; i++) sum += of(hold.getItem(i));
        return sum;
    }

    /** How many more of this item fit under {@code capacity}, given the {@code slots} that count. */
    public static int room(Container hold, int slots, float capacity, ItemStack stack) {
        long used = 0;
        for (int i = 0, n = Math.min(slots, hold.getContainerSize()); i < n; i++) {
            ItemStack held = hold.getItem(i);
            used += (long) LoadArithmetic.units(each(held)) * held.getCount();
        }
        return LoadArithmetic.room(used, capacity, LoadArithmetic.units(each(stack)));
    }

    /** A guess from what the block sounds like, for blocks no tag names. */
    private static float bySound(SoundType sound) {
        if (sound == SoundType.METAL || sound == SoundType.ANVIL || sound == SoundType.NETHERITE_BLOCK
                || sound == SoundType.COPPER || sound == SoundType.LODESTONE || sound == SoundType.CHAIN
                || sound == SoundType.HEAVY_CORE) return METAL;
        if (sound == SoundType.WOOD || sound == SoundType.NETHER_WOOD || sound == SoundType.BAMBOO_WOOD
                || sound == SoundType.CHERRY_WOOD || sound == SoundType.BAMBOO || sound == SoundType.SCAFFOLDING
                || sound == SoundType.LADDER) return WOOD;
        if (sound == SoundType.WOOL || sound == SoundType.GRASS || sound == SoundType.CROP || sound == SoundType.AZALEA_LEAVES
                || sound == SoundType.CHERRY_LEAVES || sound == SoundType.MOSS || sound == SoundType.MOSS_CARPET
                || sound == SoundType.VINE || sound == SoundType.CAVE_VINES || sound == SoundType.SWEET_BERRY_BUSH
                || sound == SoundType.HANGING_ROOTS || sound == SoundType.SNOW || sound == SoundType.POWDER_SNOW
                || sound == SoundType.SPORE_BLOSSOM || sound == SoundType.FLOWERING_AZALEA || sound == SoundType.AZALEA
                || sound == SoundType.BIG_DRIPLEAF || sound == SoundType.SMALL_DRIPLEAF || sound == SoundType.PINK_PETALS
                || sound == SoundType.HARD_CROP || sound == SoundType.WET_GRASS || sound == SoundType.CANDLE) return SOFT;
        return STONE;
    }

    private static TagKey<Item> tag(String name) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("exile_core", "load/" + name));
    }
}
