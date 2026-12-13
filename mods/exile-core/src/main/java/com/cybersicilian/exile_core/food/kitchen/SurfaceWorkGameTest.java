package com.cybersicilian.exile_core.food.kitchen;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.character.Characters;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Hand work on a mod's kitchen surface (#708, {@link SurfaceWork}): food made while the work is open is stamped and
 * pays Cooking; a non-food piece, a piece made after the work closed and a second pass over a stamped piece pay
 * nothing. The mixins that open the work on Farmer's Delight's board, Ube's mat and Meadow's form need those mods,
 * so the surfaces themselves are checked in the pack (#632). A hot surface (#3327: Farmer's Delight's skillet and
 * stove) names no player: what it drops during its cooking pass is stamped and pays the last player to use it, and
 * the raw item handed back uncooked is left alone.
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

    @GameTest(template = "empty")
    public static void aHotSurfaceStampsItsDishAndPaysItsCook(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at, Blocks.BARREL);   // any block entity stands in for the skillet: the cook is kept on it
        BlockEntity surface = helper.getBlockEntity(at);
        ServerPlayer cook = MockPlayers.join(helper, "fry_cook");
        try {
            ItemStack raw = new ItemStack(Items.BEEF);
            // Nobody has used it: the dish is still stamped, and nobody is paid.
            long start = ExileXp.of(cook).xp(Skill.COOKING);
            SurfaceWork.beginHot(surface);
            SurfaceWork.cooking(raw);
            ItemStack unowned = new ItemStack(Items.COOKED_BEEF);
            SurfaceWork.made(unowned, helper.getLevel(), SurfaceWork.CUT_XP);
            SurfaceWork.endHot();
            helper.assertTrue(unowned.has(ExileFood.STAMP.get()), "a dish off a surface nobody used is stamped");
            helper.assertTrue(ExileXp.of(cook).xp(Skill.COOKING) == start, "and pays nobody");

            surface.setData(ExileFood.VESSEL_COOK, Characters.id(cook));
            SurfaceWork.beginHot(surface);
            SurfaceWork.cooking(raw);
            ItemStack steak = new ItemStack(Items.COOKED_BEEF);
            SurfaceWork.made(steak, helper.getLevel(), SurfaceWork.CUT_XP);
            long afterSteak = ExileXp.of(cook).xp(Skill.COOKING);
            helper.assertTrue(steak.has(ExileFood.STAMP.get()), "the fried dish is stamped");
            helper.assertTrue(afterSteak > start, "and pays the surface's cook: " + start + " -> " + afterSteak);
            // The stove hands back what has no recipe: the raw item itself, not a dish.
            ItemStack back = raw.copy();
            SurfaceWork.made(back, helper.getLevel(), SurfaceWork.CUT_XP);
            helper.assertFalse(back.has(ExileFood.STAMP.get()), "a raw item handed back is not stamped");
            helper.assertTrue(ExileXp.of(cook).xp(Skill.COOKING) == afterSteak, "and pays nothing");
            SurfaceWork.endHot();
            ItemStack late = new ItemStack(Items.COOKED_BEEF);
            SurfaceWork.made(late, helper.getLevel(), SurfaceWork.CUT_XP);
            helper.assertFalse(late.has(ExileFood.STAMP.get()), "after the pass ends a drop is no dish of the surface's");
            helper.succeed();
        } finally {
            SurfaceWork.endHot();
            MockPlayers.leave(cook);
        }
    }
}
