package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class TextileChoiceGameTest {
    private TextileChoiceGameTest() {}

    @GameTest(template = "empty")
    public static void aLiningKeepsBothShades(GameTestHelper test) {
        var coat = new ItemStack(Items.LEATHER_CHESTPLATE);
        int cold = 0xf0ffff, warm = 0xc06020;
        test.assertValueEqual(0x7f007f,DyePerks.blend(0xff0000,0x0000ff),"No colour channel carries");
        coat.set(DataComponents.DYED_COLOR,new DyedItemColor(cold,true));
        test.assertFalse(DyePerks.reverse(coat),"No spare face");
        CustomData.update(DataComponents.CUSTOM_DATA,coat,data -> data.putInt(DyePerks.LINING_RGB,warm));
        test.assertTrue(DyePerks.reverse(coat),"Turn coat");
        test.assertValueEqual(warm,coat.get(DataComponents.DYED_COLOR).rgb(),"Warm face");
        test.assertTrue(DyePerks.reverse(coat),"Return");
        test.assertValueEqual(cold,coat.get(DataComponents.DYED_COLOR).rgb(),"Original face");
        DyePerks.clearFinish(coat);
        test.assertFalse(DyePerks.isColourfast(coat) || DyePerks.reverse(coat),"No ghost finish");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void gradeUsesOriginalDurability(GameTestHelper test) {
        var coat = new ItemStack(Items.LEATHER_CHESTPLATE);
        int base = coat.getMaxDamage();
        for (int i = 1; i <= 3; i++) {
            TextileWork.reinforce(coat,i);
            TextileWork.reinforce(coat,i);
            test.assertValueEqual(base+base*i/10,coat.getMaxDamage(),"Grade does not multiply on refitting");
        }
        test.succeed();
    }
}
