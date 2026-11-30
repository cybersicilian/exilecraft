package com.cybersicilian.exile.compat.cctweaked;

import com.cybersicilian.exile.compat.ExileCompat;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * CC: Tweaked's creative-tab build moved from server start to the first item-groups query (#968), run with
 * {@code -PwithCC}: the server starts with the tabs unbuilt, and a computer's detailed item info still lists the tabs
 * an item is in. CC is reached by reflection, so the class loads without it; skipped without it.
 */
@GameTestHolder(ExileCompat.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TabsOnDemandGameTest {
    private TabsOnDemandGameTest() {
    }

    @GameTest(template = "empty")
    public static void computersStillSeeItemGroups(GameTestHelper helper) {
        if (!ModList.get().isLoaded("computercraft")) {
            helper.succeed();
            return;
        }
        if (CreativeModeTabs.searchTab().hasAnyItems()) {
            helper.fail("the creative tabs were built at server start");
            return;
        }
        Map<String, Object> details = new HashMap<>();
        try {
            Class.forName("dan200.computercraft.shared.details.ItemDetails")
                    .getMethod("fill", Map.class, ItemStack.class).invoke(null, details, new ItemStack(Items.STONE));
        } catch (ReflectiveOperationException e) {
            helper.fail("CC: Tweaked's ItemDetails.fill moved: " + e);
            return;
        }
        if (!(details.get("itemGroups") instanceof List<?> groups) || groups.isEmpty()) {
            helper.fail("stone lists no creative tabs: " + details.get("itemGroups"));
            return;
        }
        helper.succeed();
    }
}
