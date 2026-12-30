package com.cybersicilian.exile_core.loot;

import com.cybersicilian.exile_core.ExileCore;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FieldFindsGameTest {
    private FieldFindsGameTest() {}

    @GameTest(template = "empty")
    public static void theFindUsesJustOnePlainUnit(GameTestHelper helper) {
        var loot = new ObjectArrayList<ItemStack>();
        var named = new ItemStack(Items.BONE);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Specimen"));
        loot.add(named);
        loot.add(new ItemStack(Items.STRING, 3));
        loot.add(new ItemStack(Items.COAL));
        FieldFinds.exchange(loot, 0, new ItemStack(Items.FLINT));
        FieldFinds.exchange(loot, 1, ItemStack.EMPTY);
        helper.assertTrue(loot.get(0) == named && loot.get(1).getCount() == 3, "named or missing find replaced a drop");
        FieldFinds.exchange(loot, 1, new ItemStack(Items.FLINT));
        FieldFinds.exchange(loot, 2, new ItemStack(Items.CLAY_BALL));
        helper.assertTrue(loot.size() == 4 && loot.get(1).getCount() == 2 && loot.get(2).is(Items.CLAY_BALL)
                && loot.get(3).is(Items.FLINT) && loot.get(3).getCount() == 1, "one unit per replacement");
        helper.succeed();
    }
}
