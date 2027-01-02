package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercises actual saved stock, including recovery of a zero-count primary. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FormedStockRecoveryGameTest {
    private static final String STOCK = "stock";

    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="formed_stock_recovery")
    public static void zeroPrimaryPromotesComponentDistinctReserves(GameTestHelper h) {
        var reg = h.getLevel().registryAccess();
        var stale = named("stale");
        var first = named("first");
        var second = named("second");
        var output = new ItemStack(Items.IRON_INGOT, 5);
        var data = fixture(reg, stale, 0, first, 3, second, 7, output);
        var stock = FormedStock.read(data, STOCK, 2, reg);
        assertStock(h, stock, first, 3, second, 7, output);
        for (int i = 0; i < 2; i++) {
            var saved = new CompoundTag();
            stock.write(saved, STOCK, reg);
            stock = FormedStock.read(saved, STOCK, 2, reg);
            assertStock(h, stock, first, 3, second, 7, output);
        }
        var taken = stock.take(0);
        h.assertTrue(taken.getCount() == 3 && ItemStack.isSameItemSameComponents(taken, first),
                "Recovered primary could not be taken intact");
        h.assertTrue(stock.kinds() == 1 && stock.count() == 7
                && ItemStack.isSameItemSameComponents(stock.kind(), second), "Reserve did not advance");
        var saved = new CompoundTag();
        stock.write(saved, STOCK, reg);
        stock = FormedStock.read(saved, STOCK, 2, reg);
        h.assertTrue(stock.kinds() == 1 && stock.count() == 7 && stock.total() == 7
                && ItemStack.isSameItemSameComponents(stock.kind(), second)
                && stock.onTable(output) == 5, "Post-take save lost stock or table");
        h.succeed();
    }

    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="formed_stock_recovery")
    public static void positiveLegacyPrimaryAndOccupiedTableSurvive(GameTestHelper h) {
        var reg = h.getLevel().registryAccess();
        var primary = named("legacy");
        var reserve = named("reserve");
        var output = new ItemStack(Items.IRON_INGOT, 5);
        var data = fixture(reg, primary, 4, reserve, 6, null, 0, output);
        var stock = FormedStock.read(data, STOCK, 1, reg);
        assertStock(h, stock, primary, 4, reserve, 6, output);
        for (int i = 0; i < 2; i++) {
            var saved = new CompoundTag();
            stock.write(saved, STOCK, reg);
            stock = FormedStock.read(saved, STOCK, 1, reg);
            assertStock(h, stock, primary, 4, reserve, 6, output);
        }
        h.assertTrue(!stock.fits(java.util.List.of(new ItemStack(Items.GOLD_INGOT))),
                "Occupied table accepted an unrelated stack");
        h.succeed();
    }

    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="formed_stock_recovery")
    public static void legacyWithoutReservesSurvives(GameTestHelper h) {
        var reg = h.getLevel().registryAccess();
        var primary = named("legacy only");
        var output = new ItemStack(Items.IRON_INGOT, 5);
        var data = fixture(reg, primary, 4, named("unused"), 1, null, 0, output);
        data.getCompound(STOCK).remove("reserves");
        for (int i = 0; i < 3; i++) {
            var stock = FormedStock.read(data, STOCK, 1, reg);
            h.assertTrue(stock.kinds() == 1 && stock.count() == 4 && stock.total() == 4
                    && ItemStack.isSameItemSameComponents(stock.kind(), primary)
                    && stock.table().size() == 1 && stock.onTable(output) == 5,
                    "Legacy stock or occupied table changed");
            data = new CompoundTag();
            stock.write(data, STOCK, reg);
        }
        h.succeed();
    }

    private static ItemStack named(String name) {
        var stack = new ItemStack(Items.OAK_LOG);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    private static CompoundTag fixture(HolderLookup.Provider reg, ItemStack primary, int count,
            ItemStack first, int firstCount, ItemStack second, int secondCount, ItemStack output) {
        var body = new CompoundTag();
        body.put("kind", primary.save(reg));
        body.putInt("count", count);
        var reserves = new ListTag();
        reserves.add(row(reg, first, firstCount));
        if (second != null) reserves.add(row(reg, second, secondCount));
        body.put("reserves", reserves);
        var table = new ListTag();
        table.add(output.save(reg));
        body.put("table", table);
        var data = new CompoundTag();
        data.put(STOCK, body);
        return data;
    }

    private static CompoundTag row(HolderLookup.Provider reg, ItemStack stack, int count) {
        var row = new CompoundTag();
        row.put("kind", stack.save(reg));
        row.putInt("count", count);
        return row;
    }

    private static void assertStock(GameTestHelper h, FormedStock stock, ItemStack primary, int count,
            ItemStack reserve, int reserveCount, ItemStack output) {
        h.assertTrue(stock.kinds() == 2 && stock.count() == count && stock.count(1) == reserveCount
                && stock.total() == count + reserveCount
                && ItemStack.isSameItemSameComponents(stock.kind(), primary)
                && ItemStack.isSameItemSameComponents(stock.kind(1), reserve), "Bed changed on recovery");
        h.assertTrue(stock.table().size() == 1 && stock.onTable(output) == output.getCount()
                && ItemStack.isSameItemSameComponents(stock.table().getFirst(), output), "Table changed on recovery");
    }
}
