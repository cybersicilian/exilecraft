package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.stat.ToolStats;

/**
 * The crossbow is the heavy, slow shot beside the longbow (Ian, 2026-12-17; #3565): its one limb carries a longbow's
 * whole Drawn (exile_tinkers:drawn's crossbow module), its definition multiplies the shot by 1.65 and halves the draw
 * speed. Built of the same limb, the crossbow's projectile damage is 1.65 times the longbow's and it loads at half speed.
 * tools/progression/yardstick.py holds the per-act gates.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class CrossbowTradeGameTest {
    private CrossbowTradeGameTest() {}

    static final float SHOT = 1.65F, DRAW = 0.5F;
    static final ModifierId DRAWN = new ModifierId(ExileTinkers.MODID, "drawn");

    @GameTest(template = "empty")
    public static void theCrossbowHitsHarderAndLoadsSlowerThanTheLongbow(GameTestHelper helper) {
        // silver limbs carry Drawn 3 (Act 2): a longbow's two limbs and a crossbow's one both add 3 x 1.1
        ToolStack bow = ToolStack.from(FightVerbsGameTest.build(helper, "tconstruct:longbow",
                "tconstruct:silver", "tconstruct:silver", "tconstruct:wood", "tconstruct:string"));
        ToolStack crossbow = ToolStack.from(FightVerbsGameTest.build(helper, "tconstruct:crossbow",
                "tconstruct:silver", "tconstruct:wood", "tconstruct:string"));
        float bowShot = bow.getStats().get(ToolStats.PROJECTILE_DAMAGE), crossShot = crossbow.getStats().get(ToolStats.PROJECTILE_DAMAGE);
        float bowDraw = bow.getStats().get(ToolStats.DRAW_SPEED), crossDraw = crossbow.getStats().get(ToolStats.DRAW_SPEED);
        helper.assertTrue(bow.getModifierLevel(DRAWN) > 0 && crossbow.getModifierLevel(DRAWN) > 0,
                "both carry Drawn: longbow " + bow.getModifierLevel(DRAWN) + ", crossbow " + crossbow.getModifierLevel(DRAWN));
        helper.assertTrue(Math.abs(crossShot - SHOT * bowShot) < 0.05F,
                "the crossbow's shot is " + SHOT + " x the longbow's: longbow " + bowShot + ", crossbow " + crossShot);
        helper.assertTrue(Math.abs(crossDraw - DRAW * bowDraw) < 0.05F,
                "the crossbow loads at " + DRAW + " x the longbow's draw speed: longbow " + bowDraw + ", crossbow " + crossDraw);
        helper.succeed();
    }
}
