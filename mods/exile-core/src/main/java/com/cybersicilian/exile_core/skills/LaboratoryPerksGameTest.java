package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.explosive.BlackPowder;
import com.cybersicilian.exile_core.gear.BrokenGear;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LaboratoryPerksGameTest {
    private LaboratoryPerksGameTest() {}

    @GameTest(template = "empty")
    public static void assayRepairStillNeedsTheMatchingMaterial(GameTestHelper h) {
        ItemStack tool = new ItemStack(Items.IRON_PICKAXE);
        tool.setDamageValue(240);
        ItemStack metal = new ItemStack(Items.IRON_INGOT);
        ItemStack wrong = new ItemStack(Items.GOLD_INGOT);
        CustomData.update(DataComponents.CUSTOM_DATA, wrong, tag -> tag.putInt("exile_assay_grade", 3));
        h.assertFalse(BrokenGear.repair(tool, wrong, 1), "A grade must not bypass the repair material");
        int unit = tool.getMaxDamage() / 4;
        for (int grade = 0; grade <= 3; grade++) {
            int purity = grade;
            var sample = tool.copy();
            CustomData.update(DataComponents.CUSTOM_DATA, metal, tag -> tag.putInt("exile_assay_grade", purity));
            h.assertTrue(BrokenGear.repair(sample, metal, 1), "Matched repair failed");
            h.assertValueEqual(Math.max(0, 240 - (grade + 1) * unit), sample.getDamageValue(), "Restored wear");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void mortarPreviewRespectsInvalidBatches(GameTestHelper h) {
        var empty = BlackPowder.Mix.EMPTY;
        h.assertValueEqual(-1, BlackPowder.predictedGrade(empty, true), "No skill turns an invalid batch into output");
        h.assertValueEqual(0, BlackPowder.yieldCount(empty), "Invalid yield");
        var sample = new BlackPowder.Mix(1, 1, 1);
        h.assertValueEqual(sample.grade(), BlackPowder.predictedGrade(sample, false), "Untrained preview");
        h.assertValueEqual(Math.min(100, sample.grade() + 10), BlackPowder.predictedGrade(sample, true), "Trained preview");
        h.assertValueEqual(2, BlackPowder.yieldCount(sample), "Partial unit");
        h.succeed();
    }
}
