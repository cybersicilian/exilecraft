package com.cybersicilian.exile_core.gear;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GearGameTest {
    private GearGameTest() {}

    @GameTest(template = "empty")
    public static void shieldSurvivesBreak(GameTestHelper helper) {
        ItemStack shield = new ItemStack(Items.SHIELD);
        shield.hurtAndBreak(shield.getMaxDamage(), helper.getLevel(), (ServerPlayer) null, item -> {});
        if (shield.isEmpty() || !BrokenGear.isBroken(shield) || !BrokenGear.isBroken(shield.copy())) {
            helper.fail("Shield did not retain its broken state");
            return;
        }
        int oldMax = shield.getMaxDamage();
        if (BrokenGear.repair(shield, new ItemStack(Items.DIAMOND), 1)
                || !BrokenGear.repair(shield, new ItemStack(Items.OAK_PLANKS), 1)
                || BrokenGear.isBroken(shield) || shield.getMaxDamage() >= oldMax
                || shield.getDamageValue() >= shield.getMaxDamage()) {
            helper.fail("Shield material repair failed");
            return;
        }
        helper.succeed();
    }

    /** #958: an item in #exile_core:no_armor keeps no armour stat; the jetpack is one when Create Jetpack is loaded. */
    @GameTest(template = "empty")
    public static void noArmorStripsArmourStats(GameTestHelper helper) {
        ItemStack plate = new ItemStack(Items.IRON_CHESTPLATE);
        helper.assertTrue(NoArmor.armor(plate) > 0, "an iron chestplate should count as armour");
        ItemAttributeModifierEvent event = new ItemAttributeModifierEvent(plate, plate.getItem().getDefaultAttributeModifiers(plate));
        NoArmor.strip(event);
        double left = event.build().modifiers().stream().filter(e -> NoArmor.STATS.contains(e.attribute()))
                .mapToDouble(e -> e.modifier().amount()).sum();
        helper.assertTrue(left == 0, "stripping left armour " + left);
        ResourceLocation jetpack = ResourceLocation.parse("create_jetpack:jetpack");
        if (BuiltInRegistries.ITEM.containsKey(jetpack)) {
            ItemStack pack = new ItemStack(BuiltInRegistries.ITEM.get(jetpack));
            helper.assertTrue(pack.is(NoArmor.TAG), "the jetpack is not in #exile_core:no_armor");
            helper.assertTrue(NoArmor.armor(pack) == 0, "the jetpack still gives armour " + NoArmor.armor(pack));
        }
        helper.succeed();
    }
}
