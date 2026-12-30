package com.cybersicilian.exile_core.skills;

import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(com.cybersicilian.exile_core.ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BarterChoiceGameTest {
    private BarterChoiceGameTest() {}

    @GameTest(template = "empty")
    public static void changeAndDeliberateOffers(GameTestHelper test) {
        for (var kind:com.cybersicilian.exile_core.purse.Purse.Kind.values()) {
            long value=com.cybersicilian.exile_core.purse.Purse.value(kind.tag);
            for (int count:new int[]{1,3,64})
                test.assertValueEqual(value*count,HandfulPerks.changeFor(value,count)+count,"Bead value less payment");
        }
        var tool=new ItemStack(Items.GOLDEN_AXE);
        test.assertFalse(HandVerbPerks.scrapGold(tool),"Fresh gear");
        tool.setDamageValue(1);
        test.assertTrue(HandVerbPerks.scrapGold(tool),"Worn gold");
        tool.set(DataComponents.CUSTOM_NAME, Component.literal("Keepsake"));
        test.assertFalse(HandVerbPerks.scrapGold(tool),"Named gear");
        test.assertFalse(HandVerbPerks.scrapGold(new ItemStack(Items.GILDED_BLACKSTONE)),"Gilt");
        test.succeed();
    }
}
