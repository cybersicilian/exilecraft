package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.EconomyData;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/** Exercise the item capability used by factory export buses and pipes. */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TradePostGameTest {
    private TradePostGameTest() {}

    @GameTest(template = "empty", batch = "supply_scroll")
    public static void scrollFacesThePlayerAndLoadsOnlyAnOrder(GameTestHelper h) {
        BlockPos pos = h.absolutePos(new BlockPos(1, 2, 1));
        var block = CommonsRegistries.TRADE_POST.get().defaultBlockState();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var state = block.setValue(com.cybersicilian.exile_core.part.FacingEntityBlock.FACING, side);
            h.assertTrue(part(state, pos, "orders", 12.5, 11, 3), "scroll on " + side);
            h.assertTrue(part(state, pos, "tray", 5, 9, 4), "tray on " + side);
            h.assertTrue(part(state, pos, "dish", 12, 9, 7), "dish on " + side);
        }
        h.getLevel().setBlockAndUpdate(pos, block);
        var post = (TradePostBlockEntity) h.getLevel().getBlockEntity(pos);
        var grain = new ItemStack(TownShop.goods("grain").orElseThrow(), 10);
        h.assertTrue(SupplyOrders.load(post, grain, 3) == 3 && grain.getCount() == 7, "keep the player's excess");
        h.assertTrue(post.items().getStackInSlot(0).getCount() == 3, "load only the three requested units");
        h.assertTrue(SupplyOrders.load(post, grain, 0) == 0 && grain.getCount() == 7, "a filled order takes nothing");
        for (int i = 1; i < post.items().getSlots(); i++)
            h.assertTrue(post.items().getStackInSlot(i).isEmpty(), "no payment until the actual sale");
        h.assertTrue(post.take(0).getCount() == 3, "the seller can still retract the goods");
        h.succeed();
    }

    private static boolean part(net.minecraft.world.level.block.state.BlockState state, BlockPos pos,
                                 String part, double x, double y, double z) {
        return com.cybersicilian.exile_core.part.Part.is(part, state, pos,
                com.cybersicilian.exile_core.part.Turned.spot(pos, state, x, y, z));
    }

    @GameTest(template = "empty", batch = "trade_post")
    public static void factoryOutputSellsToNearestTown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        SettlementData data = SettlementData.get(level.getServer());
        SettlementData.Town near = data.found(level, pos, "Export test");
        SettlementData.Town far = data.found(level, pos.offset(100, 0, 0), "Distant export test");
        near.settlement.market.addTreasury(5000);
        ItemStack grain = new ItemStack(TownShop.goods("grain").orElseThrow());
        Commodity commodity = EconomyData.commodityFor(grain).orElseThrow();
        // The near town's stock is its storage's, and other tests' chests may stand on its ground: compare before and
        // after. Alone in its batch, so no other test moves grain while this one waits.
        helper.setBlock(new BlockPos(1, 2, 3), Blocks.CHEST);
        TownStock.refresh(level, near);
        double nearStock = near.settlement.market.stock(commodity.id());
        double farStock = far.settlement.market.stock(commodity.id());
        long price = TradePostBlockEntity.bid(near.settlement, commodity);
        long treasury = near.settlement.market.treasury();
        level.setBlockAndUpdate(pos, CommonsRegistries.TRADE_POST.get().defaultBlockState());
        IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
        if (items == null || !items.insertItem(0, grain, false).isEmpty()) {
            helper.fail("Factory could not insert a commodity through the item capability");
            return;
        }
        helper.runAfterDelay(25, () -> {
            long proceeds = 0;
            for (int i = 0; i < Coins.Kind.values().length; i++) {
                ItemStack coins = items.extractItem(i + 1, 64, false);
                if (!coins.isEmpty() && !coins.is(CommonsRegistries.coin(Coins.Kind.values()[i]))) {
                    helper.fail("Unexpected item in coin output");
                    return;
                }
                proceeds += coins.getCount() * Coins.Kind.values()[i].value;
            }
            if (!items.getStackInSlot(0).isEmpty() || proceeds != price
                    || near.settlement.market.stock(commodity.id()) != nearStock + 1
                    || near.settlement.market.treasury() != treasury - price
                    || far.settlement.market.stock(commodity.id()) != farStock) {
                helper.fail("Export did not pay the nearest town's market price: proceeds=" + proceeds + ", price=" + price);
            } else helper.succeed();
        });
    }
}
