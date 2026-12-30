package com.cybersicilian.exile_core.loot;

import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FieldSupplyGameTest {
    private FieldSupplyGameTest() {}

    @GameTest(template = "empty")
    public static void missingSupplierKeepsTheRoll(GameTestHelper helper) {
        ItemStack base = new ItemStack(Items.FLINT, 6);
        FieldSupply absent = new FieldSupply(List.of(), ResourceLocation.parse("absent:missing"), 2);
        FieldSupply present = new FieldSupply(List.of(), ResourceLocation.parse("minecraft:clay_ball"), 2);
        helper.assertTrue(absent.supply(base) == base && base.getCount() == 6, "a missing supplier consumed the roll");
        var small = present.supply(base);
        helper.assertTrue(small.is(Items.CLAY_BALL) && small.getCount() == 2, "replacement exceeded its limit");
        helper.assertTrue(present.supply(base.copyWithCount(1)).getCount() == 1, "the cap added extra units");
        base.set(DataComponents.CUSTOM_NAME, Component.literal("Specimen"));
        helper.assertTrue(present.supply(base) == base, "a named item was replaced");
        helper.succeed();
    }
}
