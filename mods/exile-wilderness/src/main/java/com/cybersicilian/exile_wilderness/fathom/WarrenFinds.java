package com.cybersicilian.exile_wilderness.fathom;

import com.cybersicilian.exile_wilderness.block.WildBlocks;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/** Material recovered from the Deep One Warren. */
public final class WarrenFinds {
    public static final DeferredItem<Item> CHITIN = WildBlocks.ITEMS.registerSimpleItem("warren_chitin");

    public static void bootstrap() { }
    private WarrenFinds() { }
}
