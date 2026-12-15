package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Archaeology by region (#1478; docs/progression/design-calls-vanilla-systems.md, item 1): the suspicious sand and
 * gravel in the pack's own ruins hold their region's finds. Every such block rolls one table,
 * {@code exile_wilderness:archaeology/by_region}, which hands on to the table of the ring the block stands in
 * ({@code archaeology/wake}, {@code settling}, {@code frontier}, {@code hardlands}, {@code outlands}; the Wake's
 * where there are no rings). Each ring's table holds its own four pottery sherds, a collecting set the atlas names
 * in the region's entry, and that people's plain relics. Brushing a find out pays Exploration (Core's BrushFindMixin).
 */
final class Archaeology {
    /** The one table a landmark's suspicious block rolls; it picks the ring's own. */
    static final ResourceKey<LootTable> BY_REGION = ResourceKey.create(Registries.LOOT_TABLE,
            ExileWilderness.id("archaeology/by_region"));
    /** The rings that have a table, in order outward. */
    static final String[] RINGS = {"wake", "settling", "frontier", "hardlands", "outlands"};

    private Archaeology() {
    }

    static ResourceKey<LootTable> table(String ring) {
        return ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("archaeology/" + ring));
    }

    /** Sets a suspicious block (sand or gravel) at a landmark's local spot, holding its region's find. */
    static void brushable(Placer pl, LandmarkPiece piece, int x, int y, int z, Block block) {
        pl.set(x, y, z, block.defaultBlockState());
        BlockPos p = pl.world(x, y, z);
        if (pl.inside(p) && pl.level.getBlockEntity(p) instanceof BrushableBlockEntity be) {
            be.setLootTable(BY_REGION, piece.seed ^ p.asLong());
        }
    }
}
