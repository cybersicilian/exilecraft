package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Encore, Vohr Ym Terat's Dissonant drop (#2069): the wearer's shadow takes a killing blow once, leaving them standing;
 * a second killing blow inside the minute kills; a death nobody dealt that goes through invulnerability is never taken;
 * and a body without it dies to the first.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class EncoreGameTest {
    private EncoreGameTest() {
    }

    private static ItemStack helmet(GameTestHelper helper, boolean encore) {
        ItemStack stack = FightVerbsGameTest.build(helper, "tconstruct:plate_helmet", "tconstruct:iron", "tconstruct:iron");
        if (!encore) return stack;
        ToolStack tool = ToolStack.from(stack);
        tool.addModifier(Encore.ENCORE, 1);
        return tool.createStack();
    }

    @GameTest(template = "room7")
    public static void theShadowTakesOneKillingBlowAMinute(GameTestHelper helper) {
        Zombie striker = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 1, 4));
        Zombie plain = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(0, 1, 0));
        Zombie worn = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(2, 1, 0));
        plain.setItemSlot(EquipmentSlot.HEAD, helmet(helper, false));
        worn.setItemSlot(EquipmentSlot.HEAD, helmet(helper, true));
        plain.hurt(striker.damageSources().mobAttack(striker), 1000.0F);
        worn.hurt(striker.damageSources().mobAttack(striker), 1000.0F);
        helper.assertFalse(plain.isAlive(), "without Encore the blow kills");
        helper.assertTrue(worn.isAlive() && Math.abs(worn.getHealth() - Encore.LEFT) < 0.01F,
                "the shadow takes the blow and leaves them standing: " + worn.getHealth());
        helper.assertFalse(Encore.ready(worn), "its minute has begun");
        worn.invulnerableTime = 0;
        worn.hurt(striker.damageSources().mobAttack(striker), 1000.0F);
        helper.assertFalse(worn.isAlive(), "a second killing blow inside the minute kills");
        helper.succeed();
    }

    @GameTest(template = "room7")
    public static void theVoidIsNotABlow(GameTestHelper helper) {
        Zombie worn = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(2, 1, 2));
        worn.setItemSlot(EquipmentSlot.HEAD, helmet(helper, true));
        helper.assertFalse(Encore.takes(worn, worn.damageSources().fellOutOfWorld()), "the void is not taken");
        helper.assertFalse(Encore.takes(worn, worn.damageSources().genericKill()), "nor a death nobody dealt");
        helper.assertTrue(Encore.takes(worn, worn.damageSources().magic()), "a plain death is");
        helper.succeed();
    }
}
