package com.cybersicilian.exile_core.food.kitchen;

import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.workshop.WorkshopScanner;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The Cook's Table's view of its kitchen (food tab: Building a kitchen), the {@link WorkshopScanner} with the
 * {@code kitchen/} prefix: a block is an appliance when it is in {@code exile_core:kitchen/appliances}; its kinds are
 * the {@code exile_core:kitchen/<kind>} tags it is in (oven, stove, pot, prep, storage, ...), so Farmer's Delight,
 * Create and our own blocks join by tag alone, when they touch the table, touch one that does, or stand in its room. An
 * appliance in no kind tag is a counter.
 */
public final class KitchenScanner {
    static final String PREFIX = "kitchen/";
    public static final TagKey<Block> APPLIANCES = WorkshopScanner.appliances(PREFIX);
    public static final String STORAGE = WorkshopScanner.STORAGE;
    public static final String COUNTER = WorkshopScanner.COUNTER;

    private KitchenScanner() {}

    public static Workshop.Layout scan(Level level, BlockPos table) {
        return WorkshopScanner.scan(level, table, PREFIX, s -> s.is(ExileFood.COOKS_TABLE.get()),
                ExileFood.CFG.maxKitchenBlocks(), false);
    }

    /**
     * Where ingredients come from: the cook's inventory first (none for a townsperson), then the <i>in</i> Work Crates
     * touching the table (#1233), then the kitchen's cupboards and larders.
     */
    public static List<IItemHandler> sources(Level level, Workshop.Layout kitchen, @Nullable Player cook, BlockPos table) {
        return WorkshopScanner.sources(level, kitchen, cook, table);
    }
}
