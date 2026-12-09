package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * No XP orb ever joins a level (rule 8), so nothing can bank or pay vanilla XP: breeding, smelting and mob kills drop
 * none, and Animal Feeding Trough's orb gathering finds none to store or drop (#857).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class VanillaXpRemovalGameTest {
    private VanillaXpRemovalGameTest() {}

    @GameTest(template = "empty")
    public static void noXpOrbJoinsTheLevel(GameTestHelper helper) {
        Vec3 at = helper.absoluteVec(new Vec3(1.5, 2, 1.5));
        ExperienceOrb.award(helper.getLevel(), at, 50);
        helper.getLevel().addFreshEntity(new ExperienceOrb(helper.getLevel(), at.x, at.y, at.z, 7));
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(helper.getEntities(EntityType.EXPERIENCE_ORB).isEmpty(), "no XP orbs in the level");
            helper.succeed();
        });
    }

    /**
     * The Deep Dark still spreads (#1491): a sculk catalyst reads a dying mob's XP reward at its death game event and
     * turns it into sculk charge before any orb exists, so cancelling orbs (rule 8) takes nothing from it.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void sculkCatalystSpreadsOnAMobDeath(GameTestHelper helper) {
        for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        helper.setBlock(new BlockPos(2, 2, 2), Blocks.SCULK_CATALYST);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(3.5, 2, 2.5));
        helper.runAfterDelay(1, zombie::kill);
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getEntities(EntityType.EXPERIENCE_ORB).isEmpty(), "the catalyst took the XP, no orb");
            boolean spread = false;
            for (int x = 0; x < 5 && !spread; x++) for (int y = 1; y < 4 && !spread; y++) for (int z = 0; z < 5 && !spread; z++) {
                BlockState state = helper.getBlockState(new BlockPos(x, y, z));
                spread = state.is(Blocks.SCULK) || state.is(Blocks.SCULK_VEIN);
            }
            helper.assertTrue(spread, "sculk spread from the catalyst after the zombie died");
        });
    }
}
