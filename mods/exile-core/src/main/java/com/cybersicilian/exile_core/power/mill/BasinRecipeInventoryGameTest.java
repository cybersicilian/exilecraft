package com.cybersicilian.exile_core.power.mill;

import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import java.util.ArrayList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercises installed recipe data and the table's joint worst-case reservation. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BasinRecipeInventoryGameTest {
    private BasinRecipeInventoryGameTest() {}

    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="exile_basin_recipe", timeoutTicks=100)
    public static void registeredMineralAndChanceOutputsRespectCapacity(GameTestHelper h) {
        var mineral = BasinRecipes.get(h.getLevel(), new ItemStack(Items.COBBLESTONE));
        var wheat = BasinRecipes.get(h.getLevel(), new ItemStack(Items.WHEAT));
        h.assertTrue(mineral != null && mineral.id().toString().equals("create:milling/cobblestone"), "missing cobblestone recipe");
        h.assertTrue(wheat != null && wheat.id().toString().equals("create:milling/wheat"), "missing wheat recipe");
        h.assertTrue(mineral.primary().is(Items.GRAVEL) && mineral.ceiling().size() == 1, "mineral result changed");
        h.assertTrue(wheat.ceiling().size() == 3 && wheat.ceiling().get(1).getCount() == 2,
                "wheat chance outputs changed");
        var blocked = FormedStock.empty(2);
        blocked.lay(FormGameTest.fullStack(Items.STICK));
        h.assertTrue(!blocked.fits(wheat.ceiling()), "reserved only part of the chance outputs");
        h.assertTrue(blocked.onTable(new ItemStack(Items.STICK)) == new ItemStack(Items.STICK).getMaxStackSize()
                && blocked.made() == new ItemStack(Items.STICK).getMaxStackSize(),
                "capacity quote mutated stock");
        var open = FormedStock.empty(2);
        h.assertTrue(open.fits(wheat.ceiling()), "empty table rejected full wheat ceiling");
        for (int i = 0; i < 100; i++) {
            var table = FormedStock.empty(2);
            var rolled = new ArrayList<>(wheat.roll().apply(h.getLevel().random));
            for (var result : rolled) {
                h.assertTrue(wheat.ceiling().stream().anyMatch(limit ->
                        ItemStack.isSameItemSameComponents(limit, result)), "unexpected rolled item");
                h.assertTrue(table.lay(result.copy()) == 0, "rolled wheat exceeded reservation");
            }
        }
        h.succeed();
    }
}
