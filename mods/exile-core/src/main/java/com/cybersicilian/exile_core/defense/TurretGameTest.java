package com.cybersicilian.exile_core.defense;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.storage.StorageBoxBlockEntity;
import com.cybersicilian.exile_core.storage.StorageRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Turrets ({@code docs/ammo-and-turrets.md}). Each in a batch of its own, so a turret's 16-block reach never meets
 * another test's mobs. The targets are spiders: hostile, and they don't burn in daylight, so only a hit can hurt them. Fire
 * control's work on a real cannon mount needs Create Big Cannons, which the dev run lacks; here it is shown to stay
 * idle and unpowered with no mount (the mount path is checked in the pack run).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class TurretGameTest {
    // Off the template's own column: the test framework roofs the 1x1x1 template with barriers, which would blind it.
    private static final BlockPos TURRET = new BlockPos(3, 1, 0), RACK = new BlockPos(4, 1, 0), TARGET = new BlockPos(3, 1, 6);

    private TurretGameTest() {}

    private static Spider target(GameTestHelper helper) {
        Spider s = helper.spawn(EntityType.SPIDER, TARGET);
        s.setNoAi(true);
        return s;
    }

    private static StorageBoxBlockEntity rack(GameTestHelper helper, int arrows) {
        helper.setBlock(RACK, StorageRegistry.ARROW_RACK.get());
        StorageBoxBlockEntity rack = (StorageBoxBlockEntity) helper.getBlockEntity(RACK);
        if (arrows > 0) rack.setItem(0, new ItemStack(Items.ARROW, arrows));
        return rack;
    }

    @GameTest(template = "empty", batch = "defense_shoot", timeoutTicks = 200)
    public static void arrowTurretShootsAHostileWithArrowsFromItsRack(GameTestHelper helper) {
        helper.setBlock(TURRET, DefenseRegistry.ARROW_TURRET.get());
        StorageBoxBlockEntity rack = rack(helper, 16);
        Spider spider = target(helper);
        helper.succeedWhen(() -> {
            helper.assertTrue(rack.getItem(0).getCount() < 16, "the turret drew no arrow from the rack: "
                    + TurretBlockEntity.explain(helper.getLevel(), helper.absolutePos(TURRET)));
            helper.assertTrue(spider.getHealth() < spider.getMaxHealth() || !spider.isAlive(), "the spider was not hit");
        });
    }

    @GameTest(template = "empty", batch = "defense_dry", timeoutTicks = 100)
    public static void arrowTurretWithNoAmmoHoldsFire(GameTestHelper helper) {
        helper.setBlock(TURRET, DefenseRegistry.ARROW_TURRET.get());
        rack(helper, 0);
        Spider spider = target(helper);
        helper.runAtTickTime(60, () -> {
            AABB around = new AABB(helper.absolutePos(TURRET)).inflate(16);
            if (!helper.getLevel().getEntitiesOfClass(AbstractArrow.class, around).isEmpty()) helper.fail("an empty turret fired");
            else if (spider.getHealth() < spider.getMaxHealth()) helper.fail("the spider was hurt with no ammo to hand");
            else helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "defense_cannon", timeoutTicks = 100)
    public static void fireControlWithNoCannonMountStaysIdle(GameTestHelper helper) {
        helper.setBlock(TURRET, DefenseRegistry.FIRE_CONTROL.get());
        Spider spider = target(helper);
        helper.runAtTickTime(40, () -> {
            if (helper.getBlockState(TURRET).getValue(TurretBlock.POWERED)) helper.fail("fire control powered with no cannon to fire");
            else if (spider.getHealth() < spider.getMaxHealth()) helper.fail("something hurt the spider");
            else helper.succeed();
        });
    }
}
