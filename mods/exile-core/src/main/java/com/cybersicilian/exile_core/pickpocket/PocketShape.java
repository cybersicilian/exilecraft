package com.cybersicilian.exile_core.pickpocket;

import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The profile visible through cloth. Never send the stack, its name, count or components for this glimpse. */
public enum PocketShape {
    HIDDEN, EDGE, TOOL, FLASK, PAGE, BOX, ROUND, LONG, BOW, SOFT, FACET, BUNDLE;

    public static PocketShape of(ItemStack stack) {
        if (stack.isEmpty()) return HIDDEN;
        if (stack.is(ItemTags.SWORDS) || stack.is(Items.TRIDENT)) return EDGE;
        if (stack.is(ItemTags.ARROWS) || stack.is(Items.STICK) || stack.is(Items.BLAZE_ROD)) return LONG;
        if (stack.is(Items.BOW) || stack.is(Items.CROSSBOW)) return BOW;
        if (stack.has(DataComponents.POTION_CONTENTS) || stack.is(Items.GLASS_BOTTLE)) return FLASK;
        if (stack.has(DataComponents.WRITTEN_BOOK_CONTENT) || stack.has(DataComponents.WRITABLE_BOOK_CONTENT)
                || stack.is(Items.BOOK) || stack.is(Items.PAPER) || stack.has(DataComponents.MAP_ID)) return PAGE;
        if (stack.has(DataComponents.TOOL)) return TOOL;
        if (stack.is(net.neoforged.neoforge.common.Tags.Items.GEMS)) return FACET;
        if (stack.getItem() instanceof BlockItem) return BOX;
        if (stack.is(Items.LEATHER) || stack.is(Items.STRING) || stack.is(Items.FEATHER)) return SOFT;
        if (stack.has(DataComponents.FOOD) || stack.is(Items.SNOWBALL) || stack.is(Items.ENDER_PEARL)) return ROUND;
        return BUNDLE;
    }

    // Four pockets and two hands. Preserve the six low occupancy bits for untrained viewers.
    private static final PocketShape[] SHAPES=values();
    int put(int word,int slot) {
        if (slot<0 || slot>=6 || this==HIDDEN) return word;
        int shift=6+4*slot;
        return (word & ~(15<<shift)) | (ordinal()<<shift);
    }

    public static PocketShape read(int word,int slot) {
        if (slot<0 || slot>=6 || (word & 1<<slot)==0) return HIDDEN;
        int code=(word >>> (6+4*slot)) & 15;
        return code<SHAPES.length ? SHAPES[code] : HIDDEN;
    }
}
