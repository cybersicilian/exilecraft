package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ambient.Bat;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Roosts that wake (#2184): a disturbed roost's hanging bats wake for a minute, and a far one sleeps on. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class RoostsGameTest {
    private RoostsGameTest() {}

    @GameTest(template = "empty", batch = "roosts")
    public static void disturbedRoostWakesItsBats(GameTestHelper h) {
        Bat near = h.spawn(EntityType.BAT, new BlockPos(2, 3, 2));
        Bat far = h.spawn(EntityType.BAT, new BlockPos(2, 3, 2).offset(0, 0, (int) Roosts.FLOCK + 4));
        near.setResting(true);
        far.setResting(true);
        int woke = Roosts.wake(h.getLevel(), h.absolutePos(new BlockPos(2, 4, 2)));
        h.assertTrue(woke >= 1, "no bat woke");
        h.assertFalse(near.isResting(), "the near bat still hangs");
        h.assertTrue(Roosts.woken(near), "the near bat is not marked awake");
        h.assertFalse(Roosts.woken(far), "a bat beyond the flock's reach woke");
        h.succeed();
    }
}
