package com.cybersicilian.exile_core.compat.ae2;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.StorageCells;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.ItemDefinition;
import com.cybersicilian.exile_core.storage.StorageConfig;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;

/**
 * The body of {@link Ae2BeamGameTest#onlyTheResoniumCellHoldsBlocks} (#950, {@link Ae2Cells},
 * {@code BasicCellRefusesBlocksMixin}); only loaded when AE2 is. Each cell is offered 64 cobblestone and 64 string,
 * simulated so nothing is written: the 1k cells (fixed and portable) refuse the cobblestone and take the string, the
 * 4k Resonium cells take both.
 */
final class Ae2CellChecks {
    private static final long OFFER = 64;

    private Ae2CellChecks() {}

    static void onlyTheResoniumCellHoldsBlocks(GameTestHelper helper) {
        if (!StorageConfig.itemsOnly()) { helper.succeed(); return; }
        expect(helper, AEItems.ITEM_CELL_1K, false);
        expect(helper, AEItems.PORTABLE_ITEM_CELL1K, false);
        expect(helper, AEItems.ITEM_CELL_4K, true);
        expect(helper, AEItems.PORTABLE_ITEM_CELL4K, true);
        helper.succeed();
    }

    private static void expect(GameTestHelper helper, ItemDefinition<?> cellItem, boolean holdsBlocks) {
        var cell = StorageCells.getCellInventory(cellItem.stack(), null);
        helper.assertTrue(cell != null, cellItem.id() + " has no cell inventory");
        IActionSource src = IActionSource.empty();
        long blocks = cell.insert(AEItemKey.of(Items.COBBLESTONE), OFFER, Actionable.SIMULATE, src);
        long items = cell.insert(AEItemKey.of(Items.STRING), OFFER, Actionable.SIMULATE, src);
        helper.assertTrue(blocks == (holdsBlocks ? OFFER : 0),
                cellItem.id() + " took " + blocks + " cobblestone; expected " + (holdsBlocks ? OFFER : 0));
        helper.assertTrue(items == OFFER, cellItem.id() + " took " + items + " string; expected " + OFFER);
    }
}
