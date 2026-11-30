package com.cybersicilian.exile_core.food.kitchen;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.food.ExileFood;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Hand work on a mod's kitchen surface (#708, {@link SurfaceWork}): food made while the work is open is stamped and
 * pays Cooking; a non-food piece, a piece made after the work closed and a second pass over a stamped piece pay
 * nothing. The mixins that open the work on Farmer's Delight's board, Ube's mat and Meadow's form need those mods,
 * so the surfaces themselves are checked in the pack (#632).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SurfaceWorkGameTest {
    private SurfaceWorkGameTest() {}

    @GameTest(template = "empty")
    public static void openWorkStampsFoodAndPaysCooking(GameTestHelper helper) {
        ServerPlayer cook = MockPlayers.join(helper, "prep_cook");
        try {
            long start = ExileXp.of(cook).xp(Skill.COOKING);
            SurfaceWork.begin(cook);
            ItemStack bread = new ItemStack(Items.BREAD, 2);
            SurfaceWork.made(bread, helper.getLevel(), SurfaceWork.CUT_XP);
            long afterBread = ExileXp.of(cook).xp(Skill.COOKING);
            helper.assertTrue(afterBread > start, "cut food pays Cooking: " + start + " -> " + afterBread);
            helper.assertTrue(bread.has(ExileFood.STAMP.get()), "cut food is stamped");
            SurfaceWork.made(bread, helper.getLevel(), SurfaceWork.CUT_XP);
            ItemStack bark = new ItemStack(Items.OAK_LOG);
            SurfaceWork.made(bark, helper.getLevel(), SurfaceWork.CUT_XP);
            helper.assertTrue(ExileXp.of(cook).xp(Skill.COOKING) == afterBread, "a stamped piece and a log pay nothing");
            helper.assertFalse(bark.has(ExileFood.STAMP.get()), "a log is not stamped");
            ItemStack wheel = new ItemStack(Items.CAKE);
            SurfaceWork.made(wheel, helper.getLevel(), SurfaceWork.PRESS_XP, true);
            helper.assertTrue(wheel.has(ExileFood.STAMP.get()), "the surface's own dish counts");
            SurfaceWork.end();
            long closed = ExileXp.of(cook).xp(Skill.COOKING);
            SurfaceWork.made(new ItemStack(Items.BREAD), helper.getLevel(), SurfaceWork.CUT_XP);
            helper.assertTrue(ExileXp.of(cook).xp(Skill.COOKING) == closed, "after the work closes nothing pays");
            helper.succeed();
        } finally {
            SurfaceWork.end();
            MockPlayers.leave(cook);
        }
    }
}
