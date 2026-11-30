package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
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
}
