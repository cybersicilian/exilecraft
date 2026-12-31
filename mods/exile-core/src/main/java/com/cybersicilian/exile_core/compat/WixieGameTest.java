package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Wixie is back as a road to autocrafting with its brewing off (#1155, {@code mixin.compat.ars.WixieNoBrewMixin}).
 * Ars is in Core's dev run only with {@code -PwithMagic}; without it this passes as skipped and the body is never loaded.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class WixieGameTest {
    private WixieGameTest() {}

    @GameTest(template = "empty")
    public static void wixieCraftsButNeverBrews(GameTestHelper helper) {
        if (!ModList.get().isLoaded(ExileCompat.ARS)) { helper.succeed(); return; }
        com.cybersicilian.exile_core.compat.ars.WixieChecks.craftsButNeverBrews(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void wixieLearnsExpandedRecipes(GameTestHelper helper) {
        if (!ModList.get().isLoaded(ExileCompat.ARS)) { helper.succeed(); return; }
        com.cybersicilian.exile_core.compat.ars.WixieChecks.expanded(helper);
    }

    @GameTest(template = "empty", timeoutTicks = 1050)
    public static void torchWorkshop(GameTestHelper helper) {
        if (!ModList.get().isLoaded(ExileCompat.ARS)) { helper.succeed(); return; }
        com.cybersicilian.exile_core.compat.ars.WorkshopChecks.order(helper);
    }
}
