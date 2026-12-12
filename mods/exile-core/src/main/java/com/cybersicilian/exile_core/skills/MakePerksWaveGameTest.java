package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemyPerks;
import com.cybersicilian.exile_core.food.CookingPerks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Make perk verbs wired in #1819: Cooking, Smithing, Enchanting, and Alchemy helpers. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MakePerksWaveGameTest {
    private MakePerksWaveGameTest() {}

    @GameTest(template = "empty")
    public static void eternaSenseReadsBookshelfPower(GameTestHelper h) {
        BlockPos table = new BlockPos(3, 2, 3);
        h.setBlock(table, Blocks.ENCHANTING_TABLE);
        h.assertTrue(EnchantingPerks.scanPower(h.getLevel(), h.absolutePos(table), false) == 0f,
                "Bare enchanting table should read 0 shelf power");
        h.setBlock(table.offset(2, 0, 0), Blocks.BOOKSHELF);
        h.setBlock(table.offset(-2, 0, 0), Blocks.BOOKSHELF);
        float power = EnchantingPerks.scanPower(h.getLevel(), h.absolutePos(table), false);
        h.assertTrue(power >= 2.0f, "Two bookshelves should contribute at least 2.0 enchant power");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void smithingAndCookingMarkersRoundTrip(GameTestHelper h) {
        ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
        h.assertFalse(SmithingMakePerks.layered(chest), "Fresh armour should not be layered");
        CustomData.update(DataComponents.CUSTOM_DATA, chest, tag -> {
            tag.putBoolean(SmithingMakePerks.LAYERED_KEY, true);
            tag.putString(SmithingMakePerks.MAKER_NAME_KEY, "TestSmith");
        });
        h.assertTrue(SmithingMakePerks.layered(chest), "Layered flag should be read back");
        h.assertTrue("TestSmith".equals(SmithingMakePerks.makerName(chest)), "Maker's Mark name should be read back");

        ItemStack bread = new ItemStack(Items.BREAD);
        h.assertFalse(CookingPerks.seasoned(bread), "Fresh bread should not be seasoned");
        h.assertFalse(CookingPerks.canned(bread), "Fresh bread should not be canned");
        h.assertFalse(AlchemyPerks.isMotherLiquor(new ItemStack(Items.GLASS_BOTTLE)),
                "Plain glass bottle should not be mother liquor");
        h.succeed();
    }
}
