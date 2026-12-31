package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.wiring.Wiring;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class RuneInputGameTest {
    private RuneInputGameTest() {}

    @GameTest(template = "empty", batch = "rune_inputs")
    public static void countUsesTheWorkshopTimer(GameTestHelper h) {
        var timer = new ItemStack(Wiring.TIMER_1S_ITEM.get());
        var old = new ItemStack(Items.COMPARATOR);
        h.assertTrue(Mark.of(timer) == Mark.COUNT && Mark.installed(timer) == Mark.COUNT, "mount and reload Count");
        h.assertTrue(Mark.of(old) == Mark.BLANK && Mark.installed(old) == Mark.COUNT, "read existing sockets only");
        h.assertTrue(Mark.of(new ItemStack(Items.CLOCK)) == Mark.BLANK, "a clock controls the scan");
        h.assertTrue(Mark.of(new ItemStack(Items.LEVER)) == Mark.SWITCH, "Switch keeps its lever");
        h.succeed();
    }
}
