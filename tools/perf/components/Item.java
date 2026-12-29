package net.minecraft.world.item;

import io.wispforest.owo.ext.OwoItem;
import net.minecraft.world.level.ItemLike;

/** Registry-free item, using owo's actual default method. Only in the offline JVM. */
public class Item implements ItemLike, OwoItem {
    public Item asItem() { return this; }
    public void verifyComponentsAfterLoad(ItemStack stack) {}
}
