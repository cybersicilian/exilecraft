package com.cybersicilian.exile_core.gear;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
}
