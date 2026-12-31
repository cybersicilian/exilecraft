package com.cybersicilian.exile_core.multiblock.storehouse;

import com.cybersicilian.exile.rules.Stockpiles;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.multiblock.MultiblockControllerBlock;
import com.cybersicilian.exile_core.multiblock.MultiblockControllerBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.storage.StockpileData;
import com.cybersicilian.exile_core.storage.StockpileService;
import com.cybersicilian.exile_core.storage.StockpileSizeTable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The storehouse and the multiblock framework under it, in a running server ({@code ./gradlew runGameTestServer}).
 * Each test builds the storehouse from vanilla blocks with its own copy of the layout (the same shape as
 * {@code data/exile_core/exile/multiblocks/storehouse.json}), turned to a side, and reads what the framework made of
 * it. It gives each test a batch of its own so the buildings never overlap, and tears its building down at the end.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class StorehouseGameTest {
    private StorehouseGameTest() {}

    /** Layers bottom to top, rows back to front, columns left to right; the controller C is the one origin. */
    private static final String[][] LAYERS = {
            {"FFFFFFF", "FFFFFFF", "FFFFFFF", "FFFFFFF", "FFFFFFF"},
            {"WWWWWWW", "WIIIIIW", "WIIIIIW", "WIIIIIW", "WWCDWWW"},
            {"WWWWWWW", "WIIIIIW", "WIIIIIW", "WIIIIIW", "WWWDWWW"},
            {"RRRRRRR", "RRRRRRR", "RRRRRRR", "RRRRRRR", "RRRRRRR"}};
    private static final BlockPos ORIGIN = new BlockPos(7, 2, 7);   // the controller, in test coordinates
    private static final int[] CONTROLLER_AT = {2, 1, 4};           // column, layer, row of C in LAYERS
    private static final int SETTLE = 3;                            // ticks for the watcher to notice a change

    /** One building: where the controller stands and the interior's corners, in test coordinates. */
    private record Built(BlockPos controller, BlockPos interiorMin, BlockPos interiorMax, BlockPos wall) {}

    private static BlockPos offset(int col, int layer, int row, int rotation) {
        int dx = col - CONTROLLER_AT[0], dz = row - CONTROLLER_AT[2];
        for (int i = 0; i < rotation; i++) { int t = dx; dx = -dz; dz = t; }   // a quarter turn clockwise
        return ORIGIN.offset(dx, layer - CONTROLLER_AT[1], dz);
    }

    private static Built build(GameTestHelper h, int rotation) {
        BlockPos lo = null, hi = null;
        for (int y = 0; y < LAYERS.length; y++)
            for (int z = 0; z < LAYERS[y].length; z++)
                for (int x = 0; x < LAYERS[y][z].length(); x++) {
                    char c = LAYERS[y][z].charAt(x);
                    BlockPos p = offset(x, y, z, rotation);
                    switch (c) {
                        case 'F' -> h.setBlock(p, Blocks.COBBLESTONE);
                        case 'W' -> h.setBlock(p, Blocks.OAK_LOG);
                        case 'R' -> h.setBlock(p, Blocks.OAK_STAIRS);
                        case 'C' -> h.setBlock(p, StorehouseRegistry.CONTROLLER.get());
                        case 'I' -> {
                            lo = lo == null ? p : new BlockPos(Math.min(lo.getX(), p.getX()), Math.min(lo.getY(), p.getY()), Math.min(lo.getZ(), p.getZ()));
                            hi = hi == null ? p : new BlockPos(Math.max(hi.getX(), p.getX()), Math.max(hi.getY(), p.getY()), Math.max(hi.getZ(), p.getZ()));
                        }
                        default -> {}   // the doorway and the interior stay air
                    }
                }
        return new Built(ORIGIN, lo, hi, offset(0, 1, 0, rotation));
    }

    private static void tearDown(GameTestHelper h) {
        h.setBlock(ORIGIN, Blocks.AIR);   // the controller first, so the stockpile is forgotten before its blocks go
        for (int x = 0; x <= 14; x++)
            for (int y = 0; y <= 6; y++)
                for (int z = 0; z <= 14; z++) h.setBlock(new BlockPos(x, y, z), Blocks.AIR);
    }

    private static StorehouseControllerBlockEntity controller(GameTestHelper h, Built b) {
        if (h.getBlockEntity(b.controller()) instanceof StorehouseControllerBlockEntity be) return be;
        h.fail("no storehouse controller at " + b.controller());
        throw new IllegalStateException("no storehouse controller at " + b.controller());
    }

    private static Stockpiles.Area stockpileAt(GameTestHelper h, BlockPos interiorCell) {
        return StockpileData.get(h.getLevel()).containing(h.absolutePos(interiorCell));
    }

    // --- forming ------------------------------------------------------------------------------------------------

    private static void formsFacing(GameTestHelper h, int rotation, Direction expected) {
        Built b = build(h, rotation);
        h.runAfterDelay(SETTLE, () -> {
            StorehouseControllerBlockEntity be = controller(h, b);
            h.assertTrue(be.isFormed(), "the storehouse did not form at rotation " + rotation);
            h.assertTrue(be.facing() == expected, "faces " + be.facing() + ", expected " + expected);
            BlockState s = h.getBlockState(b.controller());
            h.assertTrue(s.getValue(MultiblockControllerBlock.FORMED) && s.getValue(MultiblockControllerBlock.FACING) == expected, "blockstate is " + s);
            Stockpiles.Area area = stockpileAt(h, b.interiorMin());
            h.assertTrue(area != null && stockpileAt(h, b.interiorMax()) == area, "the interior is not one stockpile");
            h.assertTrue(area.capacity() == 5 * 3 * 2 && area.height() == 2, "interior is " + area.capacity() + " cells, " + area.height() + " high");
            tearDown(h);
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = "exile_multiblock_south")
    public static void storehouseFormsFacingSouth(GameTestHelper h) { formsFacing(h, 0, Direction.SOUTH); }

    @GameTest(template = "empty", batch = "exile_multiblock_west")
    public static void storehouseFormsFacingWest(GameTestHelper h) { formsFacing(h, 1, Direction.WEST); }

    @GameTest(template = "empty", batch = "exile_multiblock_north")
    public static void storehouseFormsFacingNorth(GameTestHelper h) { formsFacing(h, 2, Direction.NORTH); }

    @GameTest(template = "empty", batch = "exile_multiblock_east")
    public static void storehouseFormsFacingEast(GameTestHelper h) { formsFacing(h, 3, Direction.EAST); }

    @GameTest(template = "empty", batch = "exile_multiblock_incomplete")
    public static void anIncompleteStorehouseDoesNotForm(GameTestHelper h) {
        Built b = build(h, 0);
        h.setBlock(b.wall(), Blocks.AIR);
        h.runAfterDelay(SETTLE, () -> {
            h.assertFalse(controller(h, b).isFormed(), "formed with a hole in the wall");
            h.assertTrue(stockpileAt(h, b.interiorMin()) == null, "an unformed storehouse is a stockpile");
            tearDown(h);
            h.succeed();
        });
    }

    @GameTest(template = "empty", batch = "exile_multiblock_orders")
    public static void sampleDrawIsLimitedAndCannotTakeClaimedStock(GameTestHelper h) {
        Built b = build(h, 0);
        h.setBlock(b.controller().above(), StorehouseRegistry.RACK.get());
        h.runAfterDelay(SETTLE, () -> {
            var level = h.getLevel();
            var desk = controller(h, b);
            var who = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
            var sample = new ItemStack(Items.COBBLESTONE, 1);
            var left = ExileServices.stockpiles().put(level, h.absolutePos(b.interiorMin()), h.absolutePos(b.interiorMax()),
                    new ItemStack(Items.COBBLESTONE, 20), false);
            h.assertTrue(left.isEmpty() && desk.order(who, sample) && sample.getCount() == 17, "one rack order");
            var data = StockpileData.get(level);
            var area = data.byStake(desk.controllerPos());
            var counter = level.getCapability(Capabilities.ItemHandler.BLOCK, desk.controllerPos(), Direction.NORTH);
            var panel = desk.machineHost().orElseThrow();
            h.assertTrue(counter != null && !panel.ports().isEmpty(), "no counter for an open order rack");
            int slot = 0;
            while (slot < counter.getSlots() && counter.getStackInSlot(slot).isEmpty()) slot++;
            h.assertTrue(slot < counter.getSlots() && counter.extractItem(slot, 1, true).is(Items.COBBLESTONE),
                    "counter cannot see its remaining order");
            desk.frameSite().close();
            for (int mode=0; mode<3; mode++) {
                MachineSettings.set(panel,MachineSettings.TRANSFER,mode);
                h.assertTrue(!MachineSettings.running(panel) && counter.extractItem(slot,1,true).isEmpty()
                        && counter.extractItem(slot,1,false).isEmpty()
                        && counter.insertItem(slot,sample,true).getCount()==sample.getCount()
                        && counter.insertItem(slot,sample,false).getCount()==sample.getCount(),
                        "an interrupted survey must block both directions even on inverse signal");
            }
            MachineSettings.set(panel,MachineSettings.TRANSFER,0);
            desk.recheck();
            counter=level.getCapability(Capabilities.ItemHandler.BLOCK,desk.controllerPos(),Direction.NORTH);
            h.assertTrue(counter!=null && counter.extractItem(slot,1,true).is(Items.COBBLESTONE),
                    "a complete legacy survey permits automation again");
            MachineSettings.set(panel, MachineSettings.TRANSFER, MachineSettings.powered(panel) ? 2 : 1);
            h.assertTrue(counter.extractItem(slot, 1, false).isEmpty(), "counter bypassed redstone stop");
            MachineSettings.set(panel, MachineSettings.TRANSFER, 0);
            data.setOwner(area, java.util.UUID.randomUUID());
            h.assertTrue(counter.extractItem(slot, 1, false).isEmpty()
                    && counter.insertItem(slot, sample, false).getCount() == sample.getCount(),
                    "a cached connection crossed the ownership change");
            h.assertFalse(desk.order(who, sample), "order crossed an ownership boundary");
            data.setOwner(area, null);
            h.assertTrue(desk.order(who, sample) && sample.getCount() == 21, "only four units should remain");
            counter = level.getCapability(Capabilities.ItemHandler.BLOCK, desk.controllerPos(), Direction.NORTH);
            var cargo = new ItemStack(Items.IRON_INGOT, 24);
            h.assertTrue(counter != null, "restoring public access did not restore the counter");
            // The cobblestone cell could have been above another pile. After withdrawal it may have no support.
            slot = 0;
            while (slot < counter.getSlots() && counter.insertItem(slot, cargo, true).getCount() == 24) slot++;
            h.assertTrue(slot < counter.getSlots() && counter.insertItem(slot, cargo, true).getCount() == 8
                    && counter.getStackInSlot(slot).isEmpty(), "one order per transfer, preview must not write");
            h.assertTrue(counter.insertItem(slot, cargo, false).getCount() == 8 && cargo.getCount() == 24
                    && counter.extractItem(slot, 24, false).getCount() == 16, "counter deposit and withdrawal");
            level.removeBlock(desk.controllerPos().above(), false);
            h.assertTrue(counter.insertItem(slot, cargo, false).getCount() == 24, "a removed rack accepted an order");
            tearDown(h);
            h.succeed();
        });
    }

    // --- unforming ----------------------------------------------------------------------------------------------

    @GameTest(template = "empty", batch = "exile_multiblock_break")
    public static void breakingAWallUnformsItAndKeepsTheBlocks(GameTestHelper h) {
        Built b = build(h, 0);
        h.runAfterDelay(SETTLE, () -> {
            h.assertTrue(controller(h, b).isFormed(), "did not form");
            ItemStack left = ExileServices.stockpiles().put(h.getLevel(), h.absolutePos(b.interiorMin()), h.absolutePos(b.interiorMax()), new ItemStack(Items.COBBLESTONE, 5), false);
            h.assertTrue(left.isEmpty(), "the storehouse refused cobblestone");
            h.setBlock(b.wall(), Blocks.AIR);
            h.runAfterDelay(SETTLE, () -> {
                StorehouseControllerBlockEntity be = controller(h, b);
                h.assertFalse(be.isFormed(), "still formed with a wall block gone");
                h.assertFalse(h.getBlockState(b.controller()).getValue(MultiblockControllerBlock.FORMED), "blockstate still formed");
                h.assertTrue(stockpileAt(h, b.interiorMin()) == null, "still a stockpile after unforming");
                long stones = 0;
                for (BlockPos p : BlockPos.betweenClosed(b.interiorMin(), b.interiorMax())) if (h.getBlockState(p).is(Blocks.COBBLESTONE)) stones++;
                h.assertTrue(stones == 5, "the piled blocks did not stay: " + stones + " of 5");
                // And it re-forms when the wall is mended.
                h.setBlock(b.wall(), Blocks.OAK_LOG);
                h.runAfterDelay(SETTLE, () -> {
                    h.assertTrue(controller(h, b).isFormed() && stockpileAt(h, b.interiorMin()) != null, "did not re-form when mended");
                    tearDown(h);
                    h.succeed();
                });
            });
        });
    }

    // --- addons -------------------------------------------------------------------------------------------------

    @GameTest(template = "empty", batch = "exile_multiblock_rack")
    public static void aRackRaisesCapacity(GameTestHelper h) {
        Built b = build(h, 0);
        h.runAfterDelay(SETTLE, () -> {
            h.assertTrue(controller(h, b).isFormed(), "did not form");
            StockpileData data = StockpileData.get(h.getLevel());
            int before = data.perCell(stockpileAt(h, b.interiorMin()));
            h.assertTrue(before == 16, "base density is " + before + ", the definition says 16");
            h.assertTrue(before > StockpileSizeTable.INSTANCE.perCell(), "no denser than a plain stockpile");
            h.setBlock(b.wall(), StorehouseRegistry.RACK.get());
            h.runAfterDelay(SETTLE, () -> {
                StorehouseControllerBlockEntity be = controller(h, b);
                h.assertTrue(be.isFormed() && be.addonCount("rack") == 1, "a rack in the wall did not count: " + be.addons());
                int after = data.perCell(stockpileAt(h, b.interiorMin()));
                h.assertTrue(after == before + 2, "density " + before + " became " + after + ", expected +2 per rack");
                tearDown(h);
                h.succeed();
            });
        });
    }

    // --- the stockpile system -----------------------------------------------------------------------------------

    @GameTest(template = "empty", batch = "exile_multiblock_stockpile")
    public static void aFormedStorehouseIsReportedByTheStockpileService(GameTestHelper h) {
        Built b = build(h, 2);
        h.runAfterDelay(SETTLE, () -> {
            ServerLevel level = h.getLevel();
            BlockPos abs = h.absolutePos(b.controller());
            MultiblockControllerBlockEntity be = controller(h, b);
            h.assertTrue(be.isFormed(), "did not form");
            h.assertTrue(ExileServices.multiblocks().formedAt(level, abs).map(f -> f.isFormed() && f.definitionId().equals(StorehouseControllerBlockEntity.DEFINITION)).orElse(false),
                    "MultiblockAccess does not report the controller");
            h.assertTrue(ExileServices.multiblocks().check(level, abs, StorehouseControllerBlockEntity.DEFINITION, null).isPresent(), "MultiblockAccess.check disagrees");
            BlockPos min = h.absolutePos(b.interiorMin()), max = h.absolutePos(b.interiorMax());
            h.assertTrue(ExileServices.stockpiles().put(level, min, max, new ItemStack(Items.COBBLESTONE, 30), false).isEmpty(), "could not store 30");
            // The second batch tops the single blocks up into piles: 16 a cell, where a plain stockpile holds 8.
            h.assertTrue(ExileServices.stockpiles().put(level, min, max, new ItemStack(Items.COBBLESTONE, 40), false).isEmpty(), "could not pile 40 more");
            long total = ExileServices.stockpiles().contents(level, min, max).getOrDefault(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(Items.COBBLESTONE), 0L);
            h.assertTrue(total == 70, "the service reports " + total + " cobblestone, expected 70");
            int deepest = 0;
            for (BlockPos p : BlockPos.betweenClosed(min, max)) {
                StockpileService.Held held = StockpileService.held(level, p, level.getBlockState(p));
                if (held != null) deepest = Math.max(deepest, held.count());
            }
            h.assertTrue(deepest == 16, "the fullest cell holds " + deepest + ", expected 16");
            h.assertTrue(ExileServices.stockpiles().take(level, min, max, s -> s.is(Items.COBBLESTONE), 10, false).getCount() == 10, "could not take 10 back");
            tearDown(h);
            h.succeed();
        });
    }
}
