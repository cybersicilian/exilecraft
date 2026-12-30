package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gear.BrokenGear;
import com.cybersicilian.exile_core.pottery.CrucibleBlockEntity;
import com.cybersicilian.exile_core.pottery.Molten;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SmithingChoicesGameTest {
    private SmithingChoicesGameTest() {}

    @GameTest(template = "empty")
    public static void pourConservesTheMetal(GameTestHelper h) {
        var from = new ItemStack(PotteryRegistry.CRUCIBLE_ITEM.get());
        var to = from.copy();
        var copper = ResourceLocation.parse("tconstruct:molten_copper");
        var tin = ResourceLocation.parse("tconstruct:molten_tin");
        var key = PotteryRegistry.MOLTEN.get();
        from.set(key, new Molten(copper, 100));
        to.set(key, new Molten(tin, 20));
        h.assertFalse(SmithingFieldWork.transfer(from, to), "Different melts stay separate");
        h.assertValueEqual(100, from.get(key).amount(), "No debit on refusal");
        to.set(key, new Molten(copper, CrucibleBlockEntity.CAPACITY - 10));
        h.assertTrue(SmithingFieldWork.transfer(from, to), "Pour only what fits");
        h.assertValueEqual(90, from.get(key).amount(), "Remainder");
        h.assertValueEqual(CrucibleBlockEntity.CAPACITY, to.get(key).amount(), "Filled");
        h.assertFalse(SmithingFieldWork.transfer(from, to), "Full");
        to.remove(key);
        h.assertTrue(SmithingFieldWork.transfer(from, to) && !from.has(key), "Spend last ingot exactly");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void temperedArmourAndToolBodies(GameTestHelper h) {
        var plate = new ItemStack(Items.IRON_CHESTPLATE);
        CustomData.update(DataComponents.CUSTOM_DATA, plate, tag -> tag.putBoolean("exile_tempered_shell", true));
        h.assertTrue(SmithingMakePerks.saveShell(plate) && !BrokenGear.isBroken(plate), "First loss spends temper");
        h.assertValueEqual(plate.getMaxDamage() - 1, plate.getDamageValue(), "Final durability point");
        h.assertFalse(SmithingMakePerks.saveShell(plate), "No second save");
        var blade = new ItemStack(Items.IRON_SWORD);
        h.assertFalse(SmithingFieldWork.weldable(blade, new ItemStack(Items.IRON_INGOT)), "Same metal");
        h.assertTrue(SmithingFieldWork.weldable(blade, new ItemStack(Items.GOLD_INGOT)), "Different metal");
        h.assertValueEqual(1, SmithingMakePerks.remeltYield(new ItemStack(Items.IRON_SHOVEL)).getCount(), "One-ingot tool");
        h.succeed();
    }
}
