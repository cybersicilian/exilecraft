package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Checks observation of a native-shaped handler; it does not exercise native production. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ForgeStockDiagnosticGameTest {
    private ForgeStockDiagnosticGameTest() {}

    @GameTest(template = "empty", batch = "forge_stock_diagnostic")
    public static void sidedStockReportsUnavailableAndChangesWithoutMutation(GameTestHelper h) {
        if (!ModList.get().isLoaded("celestech")) { h.succeed(); return; }
        h.assertTrue(ForgeCoreAccess.stockReading(null).contains("unavailable"), "Missing side looked empty");
        h.assertTrue(ForgeCoreAccess.stockReading(new ItemStackHandler(1)).contains("unavailable"),
                "Changed native slot count looked usable");
        var stock = new ItemStackHandler(2);
        String empty = ForgeCoreAccess.stockReading(stock);
        h.assertTrue(empty.contains("core slot empty") && empty.contains("cell slot empty"), "Empty slots not reported");
        stock.setStackInSlot(0, new ItemStack(Items.DIAMOND, 2));
        stock.setStackInSlot(1, new ItemStack(Items.DIRT));
        String occupied = ForgeCoreAccess.stockReading(stock);
        h.assertTrue(occupied.contains("occupied (2)") && occupied.contains("other item"), "Changed slots not reported");
        h.assertTrue(stock.getStackInSlot(0).getCount() == 2 && stock.getStackInSlot(1).is(Items.DIRT),
                "Reading mutated stock");
        h.succeed();
    }
}
